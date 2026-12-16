package com.tevish.camera

import android.content.Context
import android.util.Log
import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * CameraX module for managing camera lifecycle and frame delivery.
 *
 * Configuration:
 *   - Back camera
 *   - ~320×320 target resolution for ImageAnalysis
 *   - STRATEGY_KEEP_ONLY_LATEST (drops frames if inference is busy)
 *   - RGBA_8888 output format (avoids manual YUV→RGB conversion)
 */
class CameraModule(private val context: Context) {

    companion object {
        private const val TAG = "CameraModule"
        private val TARGET_RESOLUTION = Size(320, 320)
    }

    private var cameraProvider: ProcessCameraProvider? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var preview: Preview? = null
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    // Camera focal length for distance estimation
    var focalLengthMm: Float = 0f
        private set
    var sensorHeightMm: Float = 0f
        private set

    /**
     * Start the camera and bind preview + analysis use cases.
     *
     * @param lifecycleOwner Activity/Fragment lifecycle owner
     * @param previewView PreviewView to show camera feed
     * @param analyzer Callback that receives each camera frame
     * @param onError Called if camera initialization fails
     */
    fun start(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        analyzer: ImageAnalysis.Analyzer,
        onError: (String) -> Unit
    ) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

        cameraProviderFuture.addListener({
            try {
                cameraProvider = cameraProviderFuture.get()

                // Build preview
                preview = Preview.Builder()
                    .build()
                    .also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }

                // Build image analysis
                imageAnalysis = ImageAnalysis.Builder()
                    .setTargetResolution(TARGET_RESOLUTION)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()
                    .also {
                        it.setAnalyzer(cameraExecutor, analyzer)
                    }

                // Select back camera
                val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                // Unbind any existing use cases
                cameraProvider?.unbindAll()

                // Bind use cases to camera
                val camera = cameraProvider?.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    imageAnalysis
                )

                // Extract camera intrinsics and attempt wide-angle zoom
                camera?.let { cam ->
                    tryWideAngleZoom(cam)
                    try {
                        Log.i(TAG, "Camera bound successfully")
                    } catch (e: Exception) {
                        Log.w(TAG, "Could not read camera intrinsics: ${e.message}")
                    }
                }

                Log.i(TAG, "Camera started: resolution=${TARGET_RESOLUTION}, " +
                        "format=RGBA_8888, strategy=KEEP_ONLY_LATEST")

            } catch (e: Exception) {
                val errorMsg = "Camera initialization failed: ${e.message}"
                Log.e(TAG, errorMsg, e)
                onError(errorMsg)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    /**
     * Attempt to engage the ultra-wide lens by setting zoom ratio to 0.5x.
     *
     * Not every Android device has a wide-angle lens; the minimum supported
     * zoom ratio is checked first:
     *   - If minRatio ≤ 0.6  → set 0.5x (wide-angle mode, ~2× wider FOV)
     *   - Otherwise           → keep 1.0x (standard lens, no ultra-wide)
     *
     * This dramatically improves obstacle detection range without requiring
     * the user to step back.
     */
    private fun tryWideAngleZoom(camera: Camera) {
        try {
            val zoomState = camera.cameraInfo.zoomState.value
            if (zoomState == null) {
                Log.d(TAG, "ZoomState not yet available, skipping wide-angle setup")
                return
            }

            val minRatio = zoomState.minZoomRatio
            // Target 0.6x — wide enough for assistive FOV on most Android devices.
            // If the device's minimum zoom is higher than 0.6, fall back to the minimum supported.
            val targetRatio = when {
                minRatio <= 0.6f -> {
                    Log.i(TAG, "Wide-angle mode available (minZoom=$minRatio). Setting 0.6x.")
                    0.6f
                }
                minRatio <= 0.8f -> {
                    Log.i(TAG, "Partial wide-angle (minZoom=$minRatio). Setting ${minRatio}x.")
                    minRatio
                }
                else -> {
                    Log.i(TAG, "No wide-angle lens (minZoom=$minRatio). Using 1.0x.")
                    1.0f
                }
            }

            camera.cameraControl.setZoomRatio(targetRatio)
        } catch (e: Exception) {
            Log.w(TAG, "Wide-angle zoom setup failed: ${e.message}")
        }
    }

    /**
     * Stop the camera and release resources.
     */
    fun stop() {
        cameraProvider?.unbindAll()
        Log.i(TAG, "Camera stopped")
    }

    fun isCameraReady(): Boolean = cameraProvider != null

    /**
     * Shutdown the camera executor.
     * Call this when the camera is no longer needed (e.g., Activity onDestroy).
     */
    fun shutdown() {
        stop()
        cameraExecutor.shutdown()
        Log.i(TAG, "Camera executor shut down")
    }
}
