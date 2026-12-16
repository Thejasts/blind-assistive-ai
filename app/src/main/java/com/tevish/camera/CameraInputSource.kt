package com.tevish.camera

import android.graphics.Bitmap

/**
 * Development-only abstraction allowing TEVISH to receive frames from:
 * 1. Real physical camera (RealCameraInput)
 * 2. 3D Unity Simulation (SimulationInput)
 * 3. Recorded video / frame sequence file (VideoFileInput)
 *
 * Ensures perception logic is 100% reused without modification or code duplication.
 */
interface CameraInputSource {

    enum class SourceType {
        REAL_CAMERA,
        SIMULATION,
        VIDEO_FILE
    }

    /** Type of this input source */
    val sourceType: SourceType

    /** Current running status */
    val isRunning: Boolean

    /**
     * Start producing frames.
     * @param onFrame Callback invoked on each incoming frame with (bitmap, timestampMs)
     */
    fun start(onFrame: (Bitmap, Long) -> Unit)

    /**
     * Stop producing frames and release resources.
     */
    fun stop()
}
