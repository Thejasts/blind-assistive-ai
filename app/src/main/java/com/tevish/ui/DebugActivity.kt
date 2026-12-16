package com.tevish.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.tevish.R
import com.tevish.databinding.ActivityDebugBinding
import com.tevish.telemetry.LatencyTracker
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Developer debug screen showing real-time subsystem status and telemetry.
 *
 * Displays:
 *   - Subsystem Status (Camera, TFLite, Delegate, Currency, TTS, Haptics)
 *   - FPS & Pipeline Latency Metrics
 *   - Primary Tracked Object Details (Label, Confidence, Direction, Distance, Bucket, Approaching)
 *   - Raw Timing Breakdown
 */
class DebugActivity : AppCompatActivity() {

    companion object {
        var sharedLatencyTracker: LatencyTracker? = null
        var sharedDelegateName: String = "unknown"
        var sharedCameraStatus: String = "READY"
        var sharedTfLiteStatus: String = "READY"
        var sharedCurrencyStatus: String = "FALLBACK"
        var sharedTtsStatus: String = "READY"
        var sharedHapticsStatus: String = "READY"
        var sharedCurrentObjectText: String = "None"

        // Feature Subsystem Status
        var sharedOcrStatus: String = "READY"
        var sharedStairStatus: String = "READY"
        var sharedObjectFinderStatus: String = "READY"

        // Phase 4 Subsystem Status
        var sharedSmartRouteStatus: String = "ACTIVE"
        var sharedIndoorNavStatus: String = "STANDBY"
        var sharedBatteryOptimization: String = "15 FPS (NORMAL)"
        var sharedThermalStatus: String = "NORMAL"
        var sharedRecoveryStatus: String = "HEALTHY"
    }

    private lateinit var binding: ActivityDebugBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDebugBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener {
            finish()
        }

        binding.textDelegate.text = getString(R.string.debug_delegate, sharedDelegateName)

        observeStats()
    }

    private fun observeStats() {
        val tracker = sharedLatencyTracker

        // Status block
        val statusSummary = buildString {
            appendLine("=== TEVISH PHASE 1 STATUS ===")
            appendLine("Camera:   $sharedCameraStatus")
            appendLine("TFLite:   $sharedTfLiteStatus")
            appendLine("Delegate: $sharedDelegateName")
            appendLine("Currency: $sharedCurrencyStatus")
            appendLine("TTS:      $sharedTtsStatus")
            appendLine("Haptics:  $sharedHapticsStatus")
            appendLine()
            appendLine("=== TEVISH ASSISTIVE STATUS ===")
            appendLine("OCR:           $sharedOcrStatus")
            appendLine("Stair:         $sharedStairStatus")
            appendLine("Object Finder: $sharedObjectFinderStatus")
            appendLine()
            appendLine("=== TEVISH PHASE 4 STATUS ===")
            appendLine("Smart Route:   $sharedSmartRouteStatus")
            appendLine("Indoor Nav:    $sharedIndoorNavStatus")
            appendLine("Battery Mode:  $sharedBatteryOptimization")
            appendLine("Thermal:       $sharedThermalStatus")
            appendLine("Recovery:      $sharedRecoveryStatus")
            appendLine()
            appendLine("=== CURRENT PRIMARY OBJECT ===")
            appendLine(sharedCurrentObjectText)
        }
        binding.textDetectionsCount.text = statusSummary

        if (tracker == null) return

        // Observe aggregated stats
        lifecycleScope.launch {
            tracker.stats.collectLatest { stats ->
                binding.textFps.text = getString(R.string.debug_fps, stats.fps)
                binding.textInference.text = getString(R.string.debug_inference, stats.avgInferenceMs)
                binding.textLatencyAvg.text = getString(R.string.debug_latency_avg, stats.avgMs)
                binding.textLatencyP50.text = getString(R.string.debug_latency_p50, stats.p50Ms)
                binding.textLatencyP95.text = getString(R.string.debug_latency_p95, stats.p95Ms)
            }
        }

        // Observe last timing breakdown
        lifecycleScope.launch {
            tracker.lastTimings.collectLatest { timings ->
                binding.textRawLog.text = buildString {
                    appendLine("capture:    ${timings.captureMs} ms")
                    appendLine("preprocess: ${timings.preprocessMs} ms")
                    appendLine("inference:  ${timings.inferenceMs} ms")
                    appendLine("distance:   ${timings.distanceMs} ms")
                    appendLine("priority:   ${timings.priorityMs} ms")
                    appendLine("─────────────────────")
                    appendLine("total:      ${timings.totalMs} ms")
                    appendLine()
                    appendLine("budget target: <= 100ms")
                    if (timings.totalMs > 100) {
                        appendLine("⚠ EXCEEDS TARGET")
                    } else if (timings.totalMs > 0) {
                        appendLine("✓ SUB-100MS REALTIME")
                    }
                }
            }
        }
    }
}
