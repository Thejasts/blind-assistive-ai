package com.tevish.benchmark

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Phase 4 Unit Tests for BenchmarkManager.
 * Covers:
 *   - Object detection precision, recall, and F1 calculations
 *   - Physical distance estimation Mean Absolute Error (MAE) and percentage error
 *   - Currency classification benchmark accuracy per denomination (₹10 to ₹500)
 *   - OCR Character Error Rate (CER) and Levenshtein metric verification
 */
class BenchmarkManagerTest {

    private lateinit var benchmark: BenchmarkManager

    @Before
    fun setup() {
        benchmark = BenchmarkManager()
    }

    @Test
    fun `detection evaluation calculates precision recall and f1 correctly`() {
        // 80 TP, 10 FP, 10 FN -> Precision = 80/90 = 0.889, Recall = 80/90 = 0.889, F1 = 0.889
        val metrics = benchmark.evaluateDetection(
            tp = 80,
            fp = 10,
            fn = 10,
            latencies = listOf(45L, 50L, 55L)
        )

        assertEquals(0.889f, metrics.precision, 0.01f)
        assertEquals(0.889f, metrics.recall, 0.01f)
        assertEquals(0.889f, metrics.f1Score, 0.01f)
        assertEquals(50.0f, metrics.averageLatencyMs, 0.1f)
    }

    @Test
    fun `distance evaluation computes mean absolute error accurately`() {
        val pairs = listOf(
            Pair(1.0f, 1.1f), // 0.1m error, 10%
            Pair(2.0f, 1.8f), // 0.2m error, 10%
            Pair(3.0f, 3.3f)  // 0.3m error, 10%
        )

        val metrics = benchmark.evaluateDistance(pairs)
        assertEquals(3, metrics.sampleCount)
        assertEquals(0.20f, metrics.meanAbsoluteErrorMeters, 0.01f)
        assertEquals(10.0f, metrics.meanPercentageError, 0.1f)
    }

    @Test
    fun `currency evaluation computes per-denomination accuracy`() {
        val samples = listOf(
            Pair("10", "10"),
            Pair("10", "10"),
            Pair("20", "20"),
            Pair("50", "50"),
            Pair("100", "100"),
            Pair("200", "200"),
            Pair("500", "500"),
            Pair("500", "UNKNOWN") // 1 error out of 8
        )

        val result = benchmark.evaluateCurrency(samples)
        assertEquals(8, result.totalEvaluated)
        assertEquals(7f / 8f, result.overallAccuracy, 0.001f)
        assertEquals(1.0f, result.denominationStats["10"]?.accuracy ?: 0f, 0.01f)
        assertEquals(0.5f, result.denominationStats["500"]?.accuracy ?: 0f, 0.01f)
    }

    @Test
    fun `ocr evaluation computes character error rate via Levenshtein distance`() {
        val samples = listOf(
            Pair("PARACETAMOL", "PARACETAMOL"), // perfect
            Pair("ROOM 204", "ROOM 20A")        // 1 char substitution out of 8 = 0.125
        )

        val ocrResult = benchmark.evaluateOcr(samples, listOf(120L, 140L))
        assertEquals(2, ocrResult.sampleCount)
        assertEquals(0.5f, ocrResult.perfectMatchRatio, 0.01f)
        assertEquals(130.0f, ocrResult.averageProcessingTimeMs, 0.1f)
        assertEquals(0.0625f, ocrResult.averageCharacterErrorRate, 0.01f)
    }
}
