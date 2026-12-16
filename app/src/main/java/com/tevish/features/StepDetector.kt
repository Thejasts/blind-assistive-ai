package com.tevish.features

import android.graphics.Bitmap
import android.graphics.RectF
import android.util.Log
import com.tevish.distance.DistanceBucket
import kotlin.math.abs
import kotlin.math.max

/**
 * Stair, Step, and Curb Detector for TEVISH (Phase 2).
 *
 * Distinguishes:
 *   - UP_STAIRS: Multiple ascending horizontal tread edges
 *   - DOWN_STAIRS: Multiple descending drop-off horizontal edges
 *   - POSSIBLE_STEP: Single isolated step
 *   - CURB: Pavement/sidewalk transition edge
 *
 * CRITICAL SAFETY NOTICE:
 *   This is strictly a secondary visual warning aid. It must NEVER replace a
 *   primary physical mobility tool (white cane, guide dog).
 */
class StepDetector {

    companion object {
        private const val TAG = "StepDetector"
        const val LOWER_VIEWPORT_START = 0.60f
        const val LOWER_VIEWPORT_END = 0.98f

        private const val REQUIRED_TEMPORAL_VOTES = 2
        private const val ANNOUNCEMENT_COOLDOWN_MS = 4000L
    }

    enum class StairType(val label: String) {
        UP_STAIRS("Stairs up"),
        DOWN_STAIRS("Stairs down"),
        POSSIBLE_STEP("Step"),
        CURB("Curb"),
        NONE("Clear")
    }

    enum class StairConfidence {
        HIGH,
        MEDIUM,
        LOW
    }

    data class StairResult(
        val type: StairType,
        val confidence: StairConfidence,
        val confidenceScore: Float,
        val distanceBucket: DistanceBucket,
        val boundingBox: RectF,
        val timestamp: Long = System.currentTimeMillis()
    ) {
        fun toSpeech(): String {
            return when (confidence) {
                StairConfidence.HIGH -> {
                    when (type) {
                        StairType.UP_STAIRS -> "Stairs up ahead."
                        StairType.DOWN_STAIRS -> "Stairs down ahead."
                        StairType.POSSIBLE_STEP -> "Step ahead."
                        StairType.CURB -> "Curb ahead."
                        StairType.NONE -> ""
                    }
                }
                StairConfidence.MEDIUM -> {
                    when (type) {
                        StairType.UP_STAIRS, StairType.DOWN_STAIRS -> "Possible stairs ahead."
                        StairType.POSSIBLE_STEP -> "Possible step ahead."
                        StairType.CURB -> "Possible curb ahead."
                        StairType.NONE -> ""
                    }
                }
                StairConfidence.LOW -> "Caution."
            }
        }
    }

    // Temporal smoothing
    private var lastObservedType: StairType = StairType.NONE
    private var temporalStreak = 0
    private var lastAnnouncementTime = 0L

    /**
     * Backward-compatible result for Phase 1 code.
     */
    data class StepDetectionResult(
        val hasStepOrCurb: Boolean,
        val confidence: Float,
        val description: String,
        val boundingRegion: RectF
    )

    /**
     * Legacy evaluation method preserved for compatibility with existing tests.
     */
    fun evaluateLowerPath(
        horizontalGradientIntensity: Float,
        luminanceDisparity: Float
    ): StepDetectionResult {
        val confidence = (horizontalGradientIntensity * 0.6f + luminanceDisparity * 0.4f).coerceIn(0f, 1f)
        val hasStep = confidence > 0.65f

        val description = if (hasStep) {
            "Caution: Possible step or curb ahead"
        } else {
            "Path clear of major drop-offs"
        }

        return StepDetectionResult(
            hasStepOrCurb = hasStep,
            confidence = confidence,
            description = description,
            boundingRegion = RectF(0.1f, LOWER_VIEWPORT_START, 0.9f, 1.0f)
        )
    }

    /**
     * Comprehensive visual frame analyzer for multi-step structures and curbs.
     */
    fun analyzeFrame(bitmap: Bitmap): StairResult? {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return null

        val startY = (h * LOWER_VIEWPORT_START).toInt()
        val endY = (h * LOWER_VIEWPORT_END).toInt()
        val startX = (w * 0.20f).toInt()
        val endX = (w * 0.80f).toInt()

        val horizontalEdges = mutableListOf<Int>()
        var upwardGradients = 0
        var downwardGradients = 0

        val yStep = 3
        val xStep = max(6, (endX - startX) / 16)

        // Scan vertical slices for horizontal line transitions
        for (y in (startY + yStep) until (endY - yStep) step yStep) {
            var rowEdgeEnergy = 0.0f
            var rowGradientDirection = 0

            for (x in startX until endX step xStep) {
                val pAbove = bitmap.getPixel(x, y - yStep)
                val pBelow = bitmap.getPixel(x, y + yStep)

                val lumAbove = getLuminance(pAbove)
                val lumBelow = getLuminance(pBelow)

                val diff = lumBelow - lumAbove
                val absDiff = abs(diff)

                if (absDiff > 22f) { // Significant horizontal edge
                    rowEdgeEnergy += absDiff
                    if (diff > 0) rowGradientDirection++ else rowGradientDirection--
                }
            }

            // If a substantial portion of the row has coherent horizontal edge energy
            if (rowEdgeEnergy > 160f) {
                // Avoid grouping adjacent pixel rows of the same line
                if (horizontalEdges.isEmpty() || abs(y - horizontalEdges.last()) > 10) {
                    horizontalEdges.add(y)
                    if (rowGradientDirection > 0) upwardGradients++ else downwardGradients++
                }
            }
        }

        val edgeCount = horizontalEdges.size
        if (edgeCount == 0) {
            temporalStreak = 0
            lastObservedType = StairType.NONE
            return null
        }

        // Determine detected structural type
        val detectedType = when {
            edgeCount >= 3 -> {
                // Repeated parallel lines -> Flight of stairs
                if (upwardGradients > downwardGradients) {
                    StairType.UP_STAIRS
                } else if (downwardGradients > upwardGradients) {
                    StairType.DOWN_STAIRS
                } else {
                    StairType.UP_STAIRS // Default to stairs when direction ambiguous
                }
            }
            edgeCount == 2 -> StairType.POSSIBLE_STEP
            edgeCount == 1 -> StairType.CURB
            else -> StairType.NONE
        }

        // Temporal streak confirmation
        if (detectedType == lastObservedType && detectedType != StairType.NONE) {
            temporalStreak++
        } else {
            lastObservedType = detectedType
            temporalStreak = 1
        }

        if (temporalStreak < REQUIRED_TEMPORAL_VOTES) {
            return null
        }

        val confidence = when {
            edgeCount >= 3 && temporalStreak >= 3 -> StairConfidence.HIGH
            edgeCount >= 2 -> StairConfidence.MEDIUM
            else -> StairConfidence.LOW
        }

        val score = (edgeCount * 0.25f + temporalStreak * 0.15f).coerceIn(0.5f, 0.95f)

        // Closest edge determines proximity bucket
        val closestEdgeY = horizontalEdges.maxOrNull() ?: endY
        val normY = closestEdgeY.toFloat() / h
        val bucket = when {
            normY >= 0.85f -> DistanceBucket.IMMEDIATE
            normY >= 0.70f -> DistanceBucket.NEAR
            else -> DistanceBucket.MID
        }

        val now = System.currentTimeMillis()
        if (now - lastAnnouncementTime < ANNOUNCEMENT_COOLDOWN_MS) {
            return null
        }
        lastAnnouncementTime = now

        Log.d(TAG, "StairResult -> Type: $detectedType, Conf: $confidence, Edges: $edgeCount, Bucket: $bucket")

        return StairResult(
            type = detectedType,
            confidence = confidence,
            confidenceScore = score,
            distanceBucket = bucket,
            boundingBox = RectF(0.15f, LOWER_VIEWPORT_START, 0.85f, 0.98f),
            timestamp = now
        )
    }

    private fun getLuminance(pixel: Int): Float {
        val r = (pixel shr 16) and 0xff
        val g = (pixel shr 8) and 0xff
        val b = pixel and 0xff
        return 0.299f * r + 0.587f * g + 0.114f * b
    }

    fun reset() {
        temporalStreak = 0
        lastObservedType = StairType.NONE
    }
}
