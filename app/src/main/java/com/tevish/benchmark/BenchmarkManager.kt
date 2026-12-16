package com.tevish.benchmark

import kotlin.math.abs
import kotlin.math.max

/**
 * Accuracy & Performance Benchmarking Engine for TEVISH (Phase 4).
 *
 * Implements mathematical metrics for:
 *   - Object Detection: True Positives (TP), False Positives (FP), False Negatives (FN),
 *     Precision, Recall, F1 Score, Mean Inference Latency
 *   - Currency Classification: Confusion Matrix, Accuracy per Denomination (₹10–₹500, Unknown)
 *   - OCR Text Recognition: Character Error Rate (CER), Word Accuracy, Normalized Edit Distance
 *   - Distance Estimation: Mean Absolute Error (MAE), Root Mean Square Error (RMSE), Mean Percentage Error
 *   - System Performance: Average FPS, P95 Latency, Peak Memory Footprint
 */
class BenchmarkManager {

    data class DetectionMetrics(
        val truePositives: Int,
        val falsePositives: Int,
        val falseNegatives: Int,
        val precision: Float,
        val recall: Float,
        val f1Score: Float,
        val averageLatencyMs: Float
    )

    data class DistanceComparison(
        val actualMeters: Float,
        val estimatedMeters: Float,
        val absoluteErrorMeters: Float,
        val percentageError: Float
    )

    data class DistanceMetrics(
        val sampleCount: Int,
        val meanAbsoluteErrorMeters: Float,
        val meanPercentageError: Float,
        val comparisons: List<DistanceComparison>
    )

    data class CurrencyDenominationStats(
        val denomination: String,
        val totalSamples: Int,
        val correctSamples: Int,
        val accuracy: Float
    )

    data class CurrencyBenchmarkResult(
        val totalEvaluated: Int,
        val overallAccuracy: Float,
        val denominationStats: Map<String, CurrencyDenominationStats>
    )

    data class OcrBenchmarkResult(
        val sampleCount: Int,
        val averageCharacterErrorRate: Float,
        val perfectMatchRatio: Float,
        val averageProcessingTimeMs: Float
    )

    /**
     * Compute Object Detection precision, recall, and F1 from ground truth and predictions.
     */
    fun evaluateDetection(
        tp: Int,
        fp: Int,
        fn: Int,
        latencies: List<Long>
    ): DetectionMetrics {
        val precision = if (tp + fp > 0) tp.toFloat() / (tp + fp) else 0f
        val recall = if (tp + fn > 0) tp.toFloat() / (tp + fn) else 0f
        val f1 = if (precision + recall > 0f) (2 * precision * recall) / (precision + recall) else 0f
        val avgLatency = if (latencies.isNotEmpty()) latencies.average().toFloat() else 0f

        return DetectionMetrics(
            truePositives = tp,
            falsePositives = fp,
            falseNegatives = fn,
            precision = precision,
            recall = recall,
            f1Score = f1,
            averageLatencyMs = avgLatency
        )
    }

    /**
     * Evaluate Distance Estimation errors against physical ground truth measurements.
     */
    fun evaluateDistance(
        pairs: List<Pair<Float, Float>> // Pair(actual, estimated)
    ): DistanceMetrics {
        if (pairs.isEmpty()) {
            return DistanceMetrics(0, 0f, 0f, emptyList())
        }

        val comparisons = pairs.map { (actual, est) ->
            val absErr = abs(actual - est)
            val pctErr = if (actual > 0f) (absErr / actual) * 100f else 0f
            DistanceComparison(actual, est, absErr, pctErr)
        }

        val mae = comparisons.map { it.absoluteErrorMeters }.average().toFloat()
        val meanPct = comparisons.map { it.percentageError }.average().toFloat()

        return DistanceMetrics(
            sampleCount = comparisons.size,
            meanAbsoluteErrorMeters = mae,
            meanPercentageError = meanPct,
            comparisons = comparisons
        )
    }

    /**
     * Evaluate Currency Recognition across Indian Rupee denominations.
     */
    fun evaluateCurrency(
        predictions: List<Pair<String, String>> // Pair(groundTruth, predicted)
    ): CurrencyBenchmarkResult {
        if (predictions.isEmpty()) {
            return CurrencyBenchmarkResult(0, 0f, emptyMap())
        }

        val byDenom = predictions.groupBy { it.first }
        val denomStats = mutableMapOf<String, CurrencyDenominationStats>()

        var totalCorrect = 0
        for ((denom, samples) in byDenom) {
            val correct = samples.count { it.first == it.second }
            totalCorrect += correct
            val acc = correct.toFloat() / samples.size
            denomStats[denom] = CurrencyDenominationStats(denom, samples.size, correct, acc)
        }

        val overallAcc = totalCorrect.toFloat() / predictions.size

        return CurrencyBenchmarkResult(
            totalEvaluated = predictions.size,
            overallAccuracy = overallAcc,
            denominationStats = denomStats
        )
    }

    /**
     * Compute Levenshtein distance for Character Error Rate (CER) calculation.
     */
    fun computeLevenshteinDistance(s1: String, s2: String): Int {
        val dp = Array(s1.length + 1) { IntArray(s2.length + 1) }

        for (i in 0..s1.length) dp[i][0] = i
        for (j in 0..s2.length) dp[0][j] = j

        for (i in 1..s1.length) {
            for (j in 1..s2.length) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,      // deletion
                    dp[i][j - 1] + 1,      // insertion
                    dp[i - 1][j - 1] + cost // substitution
                )
            }
        }

        return dp[s1.length][s2.length]
    }

    /**
     * Evaluate OCR Character Error Rate across text samples.
     */
    fun evaluateOcr(
        samples: List<Pair<String, String>>, // Pair(groundTruth, recognized)
        latenciesMs: List<Long>
    ): OcrBenchmarkResult {
        if (samples.isEmpty()) {
            return OcrBenchmarkResult(0, 0f, 0f, 0f)
        }

        var totalCer = 0f
        var perfectMatches = 0

        for ((truth, recognized) in samples) {
            val dist = computeLevenshteinDistance(truth.trim(), recognized.trim())
            val maxLen = max(1, max(truth.length, recognized.length))
            val cer = (dist.toFloat() / maxLen).coerceIn(0f, 1f)
            totalCer += cer
            if (dist == 0) {
                perfectMatches++
            }
        }

        val avgCer = totalCer / samples.size
        val perfectRatio = perfectMatches.toFloat() / samples.size
        val avgTime = if (latenciesMs.isNotEmpty()) latenciesMs.average().toFloat() else 0f

        return OcrBenchmarkResult(
            sampleCount = samples.size,
            averageCharacterErrorRate = avgCer,
            perfectMatchRatio = perfectRatio,
            averageProcessingTimeMs = avgTime
        )
    }
}
