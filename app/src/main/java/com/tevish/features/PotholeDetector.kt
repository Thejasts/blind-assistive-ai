package com.tevish.features

import android.graphics.Bitmap
import android.graphics.RectF
import android.util.Log
import com.tevish.distance.DistanceBucket
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Pothole & Road Surface Depression Detector for TEVISH (Phase 2).
 *
 * NOTE: This is an experimental assistive warning system. It does NOT guarantee
 * 100% hazard detection and must NEVER replace a physical white cane.
 *
 * Architecture:
 *   Camera Frame
 *       ↓
 *   Road Region Restriction (Lower 45% of viewport)
 *       ↓
 *   Road Surface Texture & Luminance Analysis
 *       ↓
 *   Pothole Depression Candidate Detection
 *       ↓
 *   Temporal Confirmation (3-Frame Streak)
 *       ↓
 *   Metric Proximity Mapping
 *       ↓
 *   Dispatched to PriorityEngine / AudioManager
 */
class PotholeDetector {

    companion object {
        private const val TAG = "PotholeDetector"

        // Road region bounds (focus strictly on ground in walking path)
        const val ROAD_REGION_TOP = 0.52f
        const val ROAD_REGION_BOTTOM = 0.95f
        const val ROAD_REGION_LEFT = 0.20f
        const val ROAD_REGION_RIGHT = 0.80f

        private const val REQUIRED_CONFIRMATION_STREAK = 3
        private const val CANDIDATE_EXPIRY_MS = 800L
    }

    data class PotholeCandidate(
        val boundingBox: RectF,
        val confidence: Float,
        val distanceBucket: DistanceBucket,
        val timestamp: Long
    ) {
        fun toWarningSpeech(): String {
            return when (distanceBucket) {
                DistanceBucket.IMMEDIATE -> "Caution, pothole immediate."
                DistanceBucket.NEAR -> "Possible pothole ahead."
                DistanceBucket.MID -> "Surface depression ahead."
                DistanceBucket.FAR -> ""
            }
        }
    }

    // Temporal verification streak tracking
    private var candidateStreak = 0
    private var lastCandidateTime = 0L
    private var lastCandidateBox: RectF? = null

    /**
     * Inspects lower road region of a camera frame for surface depression candidates.
     *
     * @param bitmap Downscaled/sampled camera frame
     * @return Confirmed PotholeCandidate after 3-frame temporal voting, or null if road is clear
     */
    fun analyzeFrame(bitmap: Bitmap): PotholeCandidate? {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return null

        val startX = (w * ROAD_REGION_LEFT).toInt()
        val endX = (w * ROAD_REGION_RIGHT).toInt()
        val startY = (h * ROAD_REGION_TOP).toInt()
        val endY = (h * ROAD_REGION_BOTTOM).toInt()

        // 1. Calculate baseline road luminance and texture
        var roadLumSum = 0L
        var sampleCount = 0
        val step = max(4, (endX - startX) / 24)

        for (y in startY until endY step step) {
            for (x in startX until endX step step) {
                val p = bitmap.getPixel(x, y)
                val r = (p shr 16) and 0xff
                val g = (p shr 8) and 0xff
                val b = p and 0xff
                roadLumSum += (0.299 * r + 0.587 * g + 0.114 * b).toLong()
                sampleCount++
            }
        }

        if (sampleCount == 0) return null
        val avgRoadLum = roadLumSum.toFloat() / sampleCount

        // If scene is completely dark or washed out, surface analysis cannot be performed reliably
        if (avgRoadLum < 35f || avgRoadLum > 235f) {
            resetStreak()
            return null
        }

        // 2. Scan for dark localized depression with sharp rim contrast
        var darkestVal = 255f
        var darkX = -1
        var darkY = -1
        var depressionEdgeStrength = 0f

        val depressionThreshold = avgRoadLum * 0.60f // At least 40% darker than surrounding road

        for (y in startY until endY step step) {
            for (x in startX until endX step step) {
                val p = bitmap.getPixel(x, y)
                val r = (p shr 16) and 0xff
                val g = (p shr 8) and 0xff
                val b = p and 0xff
                val lum = 0.299f * r + 0.587f * g + 0.114f * b

                if (lum < darkestVal && lum <= depressionThreshold) {
                    // Check edge contrast against immediate neighbor
                    val neighborX = min(w - 1, x + step)
                    val np = bitmap.getPixel(neighborX, y)
                    val nr = (np shr 16) and 0xff
                    val ng = (np shr 8) and 0xff
                    val nb = np and 0xff
                    val nLum = 0.299f * nr + 0.587f * ng + 0.114f * nb

                    val edge = abs(lum - nLum)
                    if (edge > 18f) { // Distinct sharp drop, not a smooth gradient shadow
                        darkestVal = lum
                        darkX = x
                        darkY = y
                        depressionEdgeStrength = edge
                    }
                }
            }
        }

        val now = System.currentTimeMillis()

        // 3. Evaluate Candidate Presence
        if (darkX != -1 && darkY != -1) {
            val normX = darkX.toFloat() / w
            val normY = darkY.toFloat() / h

            // Approximate bounding box of the depression
            val boxWidth = 0.22f
            val boxHeight = 0.14f
            val candidateBox = RectF(
                (normX - boxWidth / 2f).coerceIn(0f, 1f),
                (normY - boxHeight / 2f).coerceIn(0f, 1f),
                (normX + boxWidth / 2f).coerceIn(0f, 1f),
                (normY + boxHeight / 2f).coerceIn(0f, 1f)
            )

            // Determine distance bucket by vertical camera projection
            val bucket = when {
                normY >= 0.82f -> DistanceBucket.IMMEDIATE
                normY >= 0.66f -> DistanceBucket.NEAR
                else -> DistanceBucket.MID
            }

            // Check spatial continuity with previous candidate
            val isSpatiotemporallyConsistent = lastCandidateBox != null &&
                    (now - lastCandidateTime) <= CANDIDATE_EXPIRY_MS &&
                    abs(candidateBox.centerX() - lastCandidateBox!!.centerX()) < 0.20f &&
                    abs(candidateBox.centerY() - lastCandidateBox!!.centerY()) < 0.20f

            if (isSpatiotemporallyConsistent || candidateStreak == 0) {
                candidateStreak++
            } else {
                candidateStreak = 1
            }

            lastCandidateTime = now
            lastCandidateBox = candidateBox

            // 4. Confirm candidate only after 3 consecutive frames
            if (candidateStreak >= REQUIRED_CONFIRMATION_STREAK) {
                val contrastScore = ((avgRoadLum - darkestVal) / avgRoadLum).coerceIn(0f, 1f)
                val edgeScore = (depressionEdgeStrength / 60f).coerceIn(0f, 1f)
                val confidence = (contrastScore * 0.55f + edgeScore * 0.45f).coerceIn(0.50f, 0.90f)

                Log.d(TAG, "Confirmed pothole: bucket=$bucket, conf=${"%.2f".format(confidence)}, streak=$candidateStreak")

                return PotholeCandidate(
                    boundingBox = candidateBox,
                    confidence = confidence,
                    distanceBucket = bucket,
                    timestamp = now
                )
            }
        } else {
            // Decay streak if no depression observed in this frame
            if ((now - lastCandidateTime) > CANDIDATE_EXPIRY_MS) {
                resetStreak()
            }
        }

        return null
    }

    fun resetStreak() {
        candidateStreak = 0
        lastCandidateBox = null
    }
}
