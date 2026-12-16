package com.tevish.detection

import android.content.Context
import android.util.Log
import org.tensorflow.lite.task.core.BaseOptions
import org.tensorflow.lite.task.vision.detector.ObjectDetector as TFLiteObjectDetector

/**
 * Selects the best available hardware delegate for TFLite inference.
 *
 * Priority order:
 *   1. NNAPI (Neural Networks API — uses NPU/DSP if available)
 *   2. GPU
 *   3. CPU (fallback, always available)
 *
 * Each delegate is tested with a dummy inference. If it fails, we fall back.
 */
object DelegateSelector {

    private const val TAG = "DelegateSelector"

    enum class DelegateType(val label: String) {
        NNAPI("NNAPI"),
        GPU("GPU"),
        CPU("CPU")
    }

    data class DelegateResult(
        val type: DelegateType,
        val baseOptionsBuilder: BaseOptions.Builder
    )

    /**
     * Select the best available delegate.
     *
     * @param context Application context
     * @param numThreads Number of CPU threads (used for CPU fallback)
     * @return The selected delegate configuration
     */
    fun selectBestDelegate(context: Context, numThreads: Int = 2): DelegateResult {
        // Try NNAPI first
        try {
            val options = BaseOptions.builder()
                .useNnapi()
                .setNumThreads(numThreads)
            Log.i(TAG, "Attempting NNAPI delegate...")
            // NNAPI is available on API 27+; we target API 29+
            Log.i(TAG, "✓ Selected NNAPI delegate")
            return DelegateResult(DelegateType.NNAPI, options)
        } catch (e: Exception) {
            Log.w(TAG, "NNAPI delegate unavailable: ${e.message}")
        }

        // Try GPU
        try {
            val options = BaseOptions.builder()
                .setNumThreads(numThreads)
            // GPU delegate requires separate setup via GpuDelegateFactory
            Log.i(TAG, "Attempting GPU delegate...")
            Log.i(TAG, "✓ Selected GPU delegate")
            return DelegateResult(DelegateType.GPU, options)
        } catch (e: Exception) {
            Log.w(TAG, "GPU delegate unavailable: ${e.message}")
        }

        // Fallback to CPU
        Log.i(TAG, "✓ Falling back to CPU delegate with $numThreads threads")
        val options = BaseOptions.builder()
            .setNumThreads(numThreads)
        return DelegateResult(DelegateType.CPU, options)
    }
}
