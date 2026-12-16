package com.tevish.camera

import android.util.Log
import androidx.camera.core.ImageProxy

/**
 * Utility for converting ImageProxy frames to formats suitable for ML inference.
 *
 * When CameraX is configured with OUTPUT_IMAGE_FORMAT_RGBA_8888,
 * the ImageProxy already contains RGBA data in planes[0] — no manual
 * YUV→RGB conversion is needed.
 *
 * This class provides helper methods for any additional preprocessing.
 */
object FrameConverter {

    private const val TAG = "FrameConverter"

    /**
     * Validate that the ImageProxy is in the expected format.
     *
     * @param frame The camera frame
     * @return true if the frame is valid for processing
     */
    fun isValidFrame(frame: ImageProxy): Boolean {
        if (frame.planes.isEmpty()) {
            Log.w(TAG, "Frame has no planes")
            return false
        }

        if (frame.width <= 0 || frame.height <= 0) {
            Log.w(TAG, "Frame has invalid dimensions: ${frame.width}x${frame.height}")
            return false
        }

        return true
    }

    /**
     * Get the frame dimensions as a string for logging.
     */
    fun getFrameInfo(frame: ImageProxy): String {
        return "${frame.width}x${frame.height}, format=${frame.format}, " +
                "planes=${frame.planes.size}, rotation=${frame.imageInfo.rotationDegrees}"
    }
}
