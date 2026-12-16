package com.tevish.telemetry

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks per-stage and end-to-end latency for the detection pipeline.
 *
 * Stages measured:
 *   capture → preprocess → inference → distance → priority → output
 *
 * Provides rolling-window statistics:
 *   - average
 *   - p50 (median)
 *   - p95
 *
 * Target: capture → first audible output < 300ms.
 */
class LatencyTracker {

    companion object {
        private const val TAG = "LatencyTracker"
        private const val WINDOW_SIZE = 100
    }

    /**
     * Represents timing data for one pipeline execution.
     */
    data class PipelineTimings(
        val captureMs: Long = 0,
        val preprocessMs: Long = 0,
        val inferenceMs: Long = 0,
        val distanceMs: Long = 0,
        val priorityMs: Long = 0,
        val outputMs: Long = 0,
        val totalMs: Long = 0
    )

    /**
     * Aggregated statistics over the measurement window.
     */
    data class LatencyStats(
        val avgMs: Long = 0,
        val p50Ms: Long = 0,
        val p95Ms: Long = 0,
        val avgInferenceMs: Long = 0,
        val fps: Float = 0f,
        val sampleCount: Int = 0
    )

    // Rolling window of total latencies
    private val totalLatencies = ArrayDeque<Long>(WINDOW_SIZE)
    private val inferenceLatencies = ArrayDeque<Long>(WINDOW_SIZE)
    private val frameTimestamps = ArrayDeque<Long>(WINDOW_SIZE)

    // Current pipeline timing (being built up)
    private var captureTimestamp: Long = 0
    private var preprocessTimestamp: Long = 0
    private var inferenceTimestamp: Long = 0
    private var distanceTimestamp: Long = 0
    private var priorityTimestamp: Long = 0

    // Observable stats
    private val _stats = MutableStateFlow(LatencyStats())
    val stats: StateFlow<LatencyStats> = _stats.asStateFlow()

    private val _lastTimings = MutableStateFlow(PipelineTimings())
    val lastTimings: StateFlow<PipelineTimings> = _lastTimings.asStateFlow()

    /**
     * Mark the capture stage timestamp.
     */
    fun markCapture() {
        captureTimestamp = System.nanoTime()
    }

    /**
     * Mark the preprocessing stage timestamp.
     */
    fun markPreprocess() {
        preprocessTimestamp = System.nanoTime()
    }

    /**
     * Mark the inference stage timestamp.
     */
    fun markInference() {
        inferenceTimestamp = System.nanoTime()
    }

    /**
     * Mark the distance estimation stage timestamp.
     */
    fun markDistance() {
        distanceTimestamp = System.nanoTime()
    }

    /**
     * Mark the priority engine stage timestamp.
     */
    fun markPriority() {
        priorityTimestamp = System.nanoTime()
    }

    /**
     * Mark the output (TTS/haptics trigger) stage and compute the full pipeline timing.
     */
    fun markOutputAndFinalize() {
        val outputTimestamp = System.nanoTime()
        val now = System.currentTimeMillis()

        val timings = PipelineTimings(
            captureMs = nsToMs(preprocessTimestamp - captureTimestamp),
            preprocessMs = nsToMs(inferenceTimestamp - preprocessTimestamp),
            inferenceMs = nsToMs(distanceTimestamp - inferenceTimestamp),
            distanceMs = nsToMs(priorityTimestamp - distanceTimestamp),
            priorityMs = nsToMs(outputTimestamp - priorityTimestamp),
            outputMs = 0, // Output is async (TTS queue)
            totalMs = nsToMs(outputTimestamp - captureTimestamp)
        )

        _lastTimings.value = timings

        // Add to rolling windows
        synchronized(this) {
            if (totalLatencies.size >= WINDOW_SIZE) totalLatencies.removeFirst()
            totalLatencies.addLast(timings.totalMs)

            if (inferenceLatencies.size >= WINDOW_SIZE) inferenceLatencies.removeFirst()
            inferenceLatencies.addLast(timings.inferenceMs)

            if (frameTimestamps.size >= WINDOW_SIZE) frameTimestamps.removeFirst()
            frameTimestamps.addLast(now)
        }

        // Update stats
        updateStats()

        // Log if exceeding target
        if (timings.totalMs > 300) {
            Log.w(TAG, "Pipeline exceeded 300ms target: ${timings.totalMs}ms " +
                    "[capture=${timings.captureMs}, preprocess=${timings.preprocessMs}, " +
                    "inference=${timings.inferenceMs}, distance=${timings.distanceMs}, " +
                    "priority=${timings.priorityMs}]")
        }
    }

    private fun updateStats() {
        synchronized(this) {
            if (totalLatencies.isEmpty()) return

            val sorted = totalLatencies.sorted()
            val count = sorted.size

            val avg = sorted.sum() / count
            val p50 = sorted[count / 2]
            val p95 = sorted[(count * 0.95).toInt().coerceAtMost(count - 1)]

            val avgInference = if (inferenceLatencies.isNotEmpty()) {
                inferenceLatencies.sum() / inferenceLatencies.size
            } else 0L

            // Calculate FPS from frame timestamps
            val fps = if (frameTimestamps.size >= 2) {
                val timeSpanMs = frameTimestamps.last() - frameTimestamps.first()
                if (timeSpanMs > 0) {
                    (frameTimestamps.size - 1) * 1000f / timeSpanMs
                } else 0f
            } else 0f

            _stats.value = LatencyStats(
                avgMs = avg,
                p50Ms = p50,
                p95Ms = p95,
                avgInferenceMs = avgInference,
                fps = fps,
                sampleCount = count
            )
        }
    }

    /**
     * Reset all tracked data.
     */
    fun reset() {
        synchronized(this) {
            totalLatencies.clear()
            inferenceLatencies.clear()
            frameTimestamps.clear()
        }
        _stats.value = LatencyStats()
        _lastTimings.value = PipelineTimings()
    }

    private fun nsToMs(nanos: Long): Long {
        return (nanos / 1_000_000).coerceAtLeast(0)
    }
}
