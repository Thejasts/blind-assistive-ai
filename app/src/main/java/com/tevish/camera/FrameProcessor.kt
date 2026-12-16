package com.tevish.camera

import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.tevish.detection.Detection
import com.tevish.detection.Direction
import com.tevish.detection.ObjectDetector
import com.tevish.distance.DistanceBucket
import com.tevish.distance.DistanceModule
import com.tevish.telemetry.LatencyTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Processes camera frames through the detection pipeline.
 *
 * Pipeline:
 *   Frame → Validate → Detect → Direction → Distance → Emit results
 *
 * Implements ImageAnalysis.Analyzer for direct CameraX integration.
 *
 * Frame dropping:
 *   If inference is still running when a new frame arrives,
 *   the new frame is discarded (STRATEGY_KEEP_ONLY_LATEST handles this
 *   at the CameraX level, and we add an additional busy guard here).
 */
class FrameProcessor(
    private val detector: ObjectDetector,
    private val distanceModule: DistanceModule,
    private val latencyTracker: LatencyTracker,
    private val scope: CoroutineScope,
    private val currencyClassifier: com.tevish.features.CurrencyClassifier? = null
) : ImageAnalysis.Analyzer {

    companion object {
        private const val TAG = "FrameProcessor"
    }

    /**
     * Result of processing one frame.
     */
    data class FrameResult(
        val detections: List<DetectionResult>,
        val frameTimestamp: Long,
        val inferenceTimeMs: Long,
        val currencyResult: com.tevish.features.CurrencyClassifier.CurrencyResult? = null
    )

    /**
     * A detection enriched with direction and distance.
     */
    data class DetectionResult(
        val detection: Detection,
        val direction: Direction,
        val distanceBucket: DistanceBucket
    ) {
        /**
         * Natural assistive speech: e.g. "person on left", "car ahead", "chair on right"
         */
        fun toSpeech(): String {
            val dirStr = when (direction) {
                Direction.LEFT -> "on left"
                Direction.RIGHT -> "on right"
                Direction.FAR_LEFT -> "on far left"
                Direction.FAR_RIGHT -> "on far right"
                Direction.AHEAD -> "ahead"
            }
            return "${detection.label} $dirStr"
        }
    }

    private val isBusy = AtomicBoolean(false)
    private var isActive = true

    // Emits processed frame results
    private val _results = MutableSharedFlow<FrameResult>(
        replay = 0,
        extraBufferCapacity = 1
    )
    val results: SharedFlow<FrameResult> = _results.asSharedFlow()

    // Frame counter for logging
    private var frameCount = 0L
    private var droppedFrames = 0L

    override fun analyze(image: ImageProxy) {
        if (!isActive) {
            image.close()
            return
        }

        // Drop frame if inference is still busy
        if (!isBusy.compareAndSet(false, true)) {
            droppedFrames++
            image.close()
            return
        }

        latencyTracker.markCapture()

        scope.launch(Dispatchers.Default) {
            try {
                // Validate frame
                if (!FrameConverter.isValidFrame(image)) {
                    return@launch
                }

                latencyTracker.markPreprocess()

                // Run detection
                val detections = detector.detect(image)

                latencyTracker.markInference()

                // Compute direction and distance for each detection
                val enrichedDetections = detections.map { detection ->
                    val direction = Direction.fromCenterX(detection.centerX)
                    val distanceBucket = distanceModule.estimateBucket(
                        detection.label,
                        detection.boxHeight
                    )
                    DetectionResult(detection, direction, distanceBucket)
                }

                latencyTracker.markDistance()

                // Priority engine will be called externally (Phase 2)
                latencyTracker.markPriority()

                var currencyRes: com.tevish.features.CurrencyClassifier.CurrencyResult? = null
                if (currencyClassifier != null) {
                    detector.getLastBitmap()?.let { bmp ->
                        currencyClassifier.classify(bmp) { cr ->
                            currencyRes = cr
                        }
                    }
                }

                val result = FrameResult(
                    detections = enrichedDetections,
                    frameTimestamp = System.currentTimeMillis(),
                    inferenceTimeMs = latencyTracker.lastTimings.value.inferenceMs,
                    currencyResult = currencyRes
                )

                // Emit results
                _results.tryEmit(result)

                latencyTracker.markOutputAndFinalize()

                frameCount++
                if (frameCount % 100 == 0L) {
                    val stats = latencyTracker.stats.value
                    Log.i(TAG, "Processed $frameCount frames (dropped: $droppedFrames), " +
                            "FPS: ${"%.1f".format(stats.fps)}, " +
                            "avg: ${stats.avgMs}ms, p95: ${stats.p95Ms}ms")
                }

            } catch (e: Exception) {
                Log.e(TAG, "Frame processing error: ${e.message}", e)
            } finally {
                image.close()
                isBusy.set(false)
            }
        }
    }

    /**
     * Process a Bitmap frame directly (used by SimulationInput, VideoFileInput, and benchmarks).
     */
    fun processFrame(bitmap: android.graphics.Bitmap, timestampMs: Long = System.currentTimeMillis()) {
        if (!isActive) return

        if (!isBusy.compareAndSet(false, true)) {
            droppedFrames++
            return
        }

        latencyTracker.markCapture()

        scope.launch(Dispatchers.Default) {
            try {
                latencyTracker.markPreprocess()

                val detections = detector.detect(bitmap)

                latencyTracker.markInference()

                val enrichedDetections = detections.map { detection ->
                    val direction = Direction.fromCenterX(detection.centerX)
                    val distanceBucket = distanceModule.estimateBucket(
                        detection.label,
                        detection.boxHeight
                    )
                    DetectionResult(detection, direction, distanceBucket)
                }

                latencyTracker.markDistance()
                latencyTracker.markPriority()

                var currencyRes: com.tevish.features.CurrencyClassifier.CurrencyResult? = null
                if (currencyClassifier != null) {
                    currencyClassifier.classify(bitmap) { cr ->
                        currencyRes = cr
                    }
                }

                val result = FrameResult(
                    detections = enrichedDetections,
                    frameTimestamp = timestampMs,
                    inferenceTimeMs = latencyTracker.lastTimings.value.inferenceMs,
                    currencyResult = currencyRes
                )

                _results.tryEmit(result)
                latencyTracker.markOutputAndFinalize()

                frameCount++
                if (frameCount % 100 == 0L) {
                    val stats = latencyTracker.stats.value
                    Log.i(TAG, "Processed $frameCount frames (dropped: $droppedFrames), " +
                            "FPS: ${"%.1f".format(stats.fps)}, " +
                            "avg: ${stats.avgMs}ms, p95: ${stats.p95Ms}ms")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Frame processing error on bitmap: ${e.message}", e)
            } finally {
                isBusy.set(false)
            }
        }
    }

    /**
     * Pause frame processing.
     */
    fun pause() {
        isActive = false
        Log.i(TAG, "Frame processing paused")
    }

    /**
     * Resume frame processing.
     */
    fun resume() {
        isActive = true
        Log.i(TAG, "Frame processing resumed")
    }

    /**
     * Check if the processor is currently active.
     */
    fun isProcessing(): Boolean = isActive
}
