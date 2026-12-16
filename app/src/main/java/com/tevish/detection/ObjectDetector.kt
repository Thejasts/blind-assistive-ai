package com.tevish.detection

import androidx.camera.core.ImageProxy

/**
 * Interface for object detection implementations.
 *
 * Implementations must be replaceable — the system should not depend
 * on a specific detector (TFLite, ONNX, etc.).
 *
 * All implementations must work offline.
 */
interface ObjectDetector {

    /**
     * Run object detection on a camera frame.
     *
     * @param frame The camera frame to analyze
     * @return List of detections found in the frame, sorted by confidence descending
     */
    suspend fun detect(frame: ImageProxy): List<Detection>

    /**
     * Run object detection directly on a Bitmap (used for simulation and benchmark testing).
     *
     * @param bitmap The frame bitmap to analyze
     * @return List of detections found in the frame, sorted by confidence descending
     */
    suspend fun detect(bitmap: android.graphics.Bitmap): List<Detection> = emptyList()

    /**
     * Release resources held by the detector.
     * Must be called when the detector is no longer needed.
     */
    fun close()

    /**
     * @return true if the detector is ready to process frames
     */
    fun isReady(): Boolean

    /**
     * @return The name of the active hardware delegate (e.g., "NNAPI", "GPU", "CPU")
     */
    fun getActiveDelegateName(): String

    /**
     * @return The last converted bitmap from the camera stream, if available.
     */
    fun getLastBitmap(): android.graphics.Bitmap? = null
}
