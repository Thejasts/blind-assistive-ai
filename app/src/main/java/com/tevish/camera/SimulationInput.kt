package com.tevish.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import kotlinx.coroutines.*
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * SimulationInput consumes rendered camera frames streamed over local HTTP
 * from the TEVISH Unity Virtual Lab (FrameStreamer.cs).
 *
 * Default endpoint: http://10.0.2.2:8088/frame (Standard Android emulator host loopback)
 * Or http://127.0.0.1:8088/frame (On-device reverse proxy)
 */
class SimulationInput(
    private val serverUrl: String = "http://10.0.2.2:8088/frame",
    private val targetFps: Int = 15,
    private val coroutineScope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
) : CameraInputSource {

    companion object {
        private const val TAG = "SimulationInput"
    }

    override val sourceType: CameraInputSource.SourceType = CameraInputSource.SourceType.SIMULATION

    @Volatile
    private var running = false
    private var job: Job? = null

    override val isRunning: Boolean
        get() = running

    override fun start(onFrame: (Bitmap, Long) -> Unit) {
        if (running) return
        running = true

        val frameIntervalMs = (1000L / targetFps.coerceIn(1, 60))

        job = coroutineScope.launch {
            Log.i(TAG, "Starting SimulationInput stream from $serverUrl at $targetFps FPS")

            while (isActive && running) {
                val frameStartMs = System.currentTimeMillis()

                try {
                    val bitmap = fetchFrame(serverUrl)
                    if (bitmap != null) {
                        onFrame(bitmap, System.currentTimeMillis())
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Simulation frame fetch failed: ${e.message}")
                    delay(500) // Backoff on connection error
                }

                val elapsed = System.currentTimeMillis() - frameStartMs
                val sleepTime = (frameIntervalMs - elapsed).coerceAtLeast(5L)
                delay(sleepTime)
            }
        }
    }

    override fun stop() {
        running = false
        job?.cancel()
        job = null
        Log.i(TAG, "SimulationInput stopped")
    }

    private fun fetchFrame(urlString: String): Bitmap? {
        var connection: HttpURLConnection? = null
        var inputStream: InputStream? = null
        return try {
            val url = URL(urlString)
            connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 800
                readTimeout = 800
                requestMethod = "GET"
                useCaches = false
            }

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                inputStream = connection.inputStream
                BitmapFactory.decodeStream(inputStream)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        } finally {
            try { inputStream?.close() } catch (_: Exception) {}
            try { connection?.disconnect() } catch (_: Exception) {}
        }
    }
}
