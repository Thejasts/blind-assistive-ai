package com.tevish.camera

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.camera.core.ImageProxy
import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner

/**
 * RealCameraInput adapts the physical device CameraX pipeline to CameraInputSource.
 */
class RealCameraInput(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val previewView: PreviewView,
    private val cameraModule: CameraModule = CameraModule(context)
) : CameraInputSource {

    companion object {
        private const val TAG = "RealCameraInput"
    }

    override val sourceType: CameraInputSource.SourceType = CameraInputSource.SourceType.REAL_CAMERA
    private var running = false

    override val isRunning: Boolean
        get() = running

    override fun start(onFrame: (Bitmap, Long) -> Unit) {
        if (running) return
        running = true

        cameraModule.start(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            analyzer = { imageProxy: ImageProxy ->
                // If FrameProcessor is hooked via direct bitmap callbacks:
                try {
                    // Frame analysis can be converted to bitmap if needed by caller
                    onFrame(Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888), System.currentTimeMillis())
                } catch (e: Exception) {
                    Log.w(TAG, "Error in RealCameraInput frame callback: ${e.message}")
                } finally {
                    imageProxy.close()
                }
            },
            onError = { error ->
                Log.e(TAG, "CameraModule start error: $error")
                running = false
            }
        )
    }

    override fun stop() {
        if (!running) return
        cameraModule.stop()
        running = false
    }
}
