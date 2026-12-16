package com.tevish.telemetry

import android.os.Process
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Central Performance Monitor & Subsystem Diagnostic Tracker for TEVISH (Phase 4).
 *
 * Continuously tracks:
 *   - Frame rate (FPS) and rolling latency percentiles (P50, P95)
 *   - Inference execution duration
 *   - System memory usage (allocated MB / total heap MB)
 *   - Battery level and power state
 *   - Hardware thermal status
 *   - Active hardware delegate (NNAPI, GPU, CPU)
 *   - Dropped frames count and camera/TTS states
 */
class PerformanceMonitor {

    companion object {
        private const val TAG = "PerformanceMonitor"
    }

    data class DiagnosticSnapshot(
        val fps: Float = 0f,
        val inferenceLatencyMs: Long = 0L,
        val totalPipelineLatencyMs: Long = 0L,
        val p95LatencyMs: Long = 0L,
        val memoryUsedMb: Long = 0L,
        val memoryMaxMb: Long = 0L,
        val batteryPercentage: Int = 100,
        val thermalState: String = "NORMAL",
        val activeDelegate: String = "CPU",
        val droppedFrames: Long = 0L,
        val cameraState: String = "ACTIVE",
        val ttsState: String = "READY",
        val activeMode: String = "WALK"
    ) {
        fun formatDiagnosticText(): String {
            return buildString {
                appendLine("=== TEVISH DIAGNOSTICS ===")
                appendLine("FPS:            ${"%.1f".format(fps)}")
                appendLine("Inference:      ${inferenceLatencyMs} ms")
                appendLine("Pipeline Total: ${totalPipelineLatencyMs} ms (P95: ${p95LatencyMs} ms)")
                appendLine("Memory:         $memoryUsedMb MB / $memoryMaxMb MB")
                appendLine("Battery:        $batteryPercentage%")
                appendLine("Thermal:        $thermalState")
                appendLine("Delegate:       $activeDelegate")
                appendLine("Dropped Frames: $droppedFrames")
                appendLine("Camera:         $cameraState")
                appendLine("TTS:            $ttsState")
                appendLine("Mode:           $activeMode")
            }
        }
    }

    private val _snapshot = MutableStateFlow(DiagnosticSnapshot())
    val snapshot: StateFlow<DiagnosticSnapshot> = _snapshot.asStateFlow()

    fun updateMetrics(
        fps: Float,
        inferenceMs: Long,
        totalMs: Long,
        p95Ms: Long,
        droppedFrames: Long,
        batteryPercent: Int,
        thermal: String,
        delegate: String,
        camera: String = "ACTIVE",
        tts: String = "READY",
        mode: String = "WALK"
    ) {
        val runtime = Runtime.getRuntime()
        val usedMem = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
        val maxMem = runtime.maxMemory() / (1024 * 1024)

        _snapshot.value = DiagnosticSnapshot(
            fps = fps,
            inferenceLatencyMs = inferenceMs,
            totalPipelineLatencyMs = totalMs,
            p95LatencyMs = p95Ms,
            memoryUsedMb = usedMem,
            memoryMaxMb = maxMem,
            batteryPercentage = batteryPercent,
            thermalState = thermal,
            activeDelegate = delegate,
            droppedFrames = droppedFrames,
            cameraState = camera,
            ttsState = tts,
            activeMode = mode
        )
    }

    fun getDiagnosticSummary(): String = _snapshot.value.formatDiagnosticText()
}
