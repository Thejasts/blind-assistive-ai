package com.tevish.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import kotlinx.coroutines.*
import java.io.File

/**
 * VideoFileInput reads recorded frame sequences (.jpg / .png) from a local directory
 * and feeds them to TEVISH's FrameProcessor at a controlled frame rate (e.g. 15 FPS).
 *
 * This provides fully offline, deterministic, and reproducible playback of simulation runs.
 */
class VideoFileInput(
    private val frameDirectory: File,
    private val playbackFps: Int = 15,
    private val loopPlayback: Boolean = true,
    private val coroutineScope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
) : CameraInputSource {

    companion object {
        private const val TAG = "VideoFileInput"
    }

    override val sourceType: CameraInputSource.SourceType = CameraInputSource.SourceType.VIDEO_FILE

    @Volatile
    private var running = false
    private var playbackJob: Job? = null

    override val isRunning: Boolean
        get() = running

    override fun start(onFrame: (Bitmap, Long) -> Unit) {
        if (running) return
        running = true

        val intervalMs = (1000L / playbackFps.coerceIn(1, 60))

        playbackJob = coroutineScope.launch {
            Log.i(TAG, "Starting VideoFileInput playback from ${frameDirectory.absolutePath}")

            do {
                val frameFiles = frameDirectory.listFiles { file ->
                    file.isFile && (file.extension.equals("jpg", true) || file.extension.equals("png", true))
                }?.sortedBy { it.name } ?: emptyList()

                if (frameFiles.isEmpty()) {
                    Log.w(TAG, "No frame images found in ${frameDirectory.absolutePath}")
                    break
                }

                for (frameFile in frameFiles) {
                    if (!running || !isActive) break

                    val frameStart = System.currentTimeMillis()
                    val bitmap = BitmapFactory.decodeFile(frameFile.absolutePath)
                    if (bitmap != null) {
                        onFrame(bitmap, System.currentTimeMillis())
                    }

                    val elapsed = System.currentTimeMillis() - frameStart
                    val sleepMs = (intervalMs - elapsed).coerceAtLeast(5L)
                    delay(sleepMs)
                }
            } while (loopPlayback && running && isActive)

            running = false
            Log.i(TAG, "VideoFileInput playback completed")
        }
    }

    override fun stop() {
        running = false
        playbackJob?.cancel()
        playbackJob = null
    }
}
