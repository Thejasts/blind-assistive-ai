package com.tevish.features

import android.graphics.RectF
import android.util.Log
import com.tevish.camera.FrameProcessor.DetectionResult
import com.tevish.distance.DistanceBucket
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Intelligent Target Object Finder for TEVISH (Phase 2).
 *
 * Supported Objects:
 *   Bottle, Chair, Backpack, Cell Phone, Person, Cup, Book, Laptop, Umbrella, Door
 *
 * Features:
 *   - Fine-grained 5-zone horizontal directional guidance (STRONG_LEFT, LEFT, CENTER, RIGHT, STRONG_RIGHT)
 *   - Target Lock tracking to avoid hopping between multiple objects of the same class
 *   - Rate-limited speech guidance with distance integration
 *   - Search timeout alert ("Object not found.")
 */
class ObjectFinder {

    companion object {
        private const val TAG = "ObjectFinder"

        val SUPPORTED_TARGETS = listOf(
            "bottle", "chair", "backpack", "cell phone", "person",
            "cup", "book", "laptop", "umbrella", "door"
        )

        // Horizontal guidance thresholds relative to center (0.50)
        private const val OFFSET_CENTER_TOLERANCE = 0.08f
        private const val OFFSET_STRONG_TOLERANCE = 0.25f

        private const val SPEECH_COOLDOWN_MS = 2500L
        private const val SEARCH_TIMEOUT_MS = 12000L
    }

    enum class FindState {
        INACTIVE,
        SEARCHING,
        FOUND,
        TARGET_LOCKED,
        NOT_FOUND
    }

    enum class GuidanceDirection(val speechCue: String) {
        STRONG_LEFT("Turn left."),
        LEFT("Move left."),
        CENTER("Straight ahead."),
        RIGHT("Move right."),
        STRONG_RIGHT("Turn right.")
    }

    data class FinderGuidance(
        val targetLabel: String,
        val direction: GuidanceDirection,
        val distanceBucket: DistanceBucket,
        val isCentered: Boolean,
        val speechText: String?,
        val shouldPlayConfirmationTone: Boolean
    )

    private val _state = MutableStateFlow(FindState.INACTIVE)
    val state: StateFlow<FindState> = _state.asStateFlow()

    private val _targetObject = MutableStateFlow("")
    val targetObject: StateFlow<String> = _targetObject.asStateFlow()

    // Tracking lock state
    private var lockedBox: RectF? = null
    private var lastLockTimestamp: Long = 0L

    // Search timeout and speech timing
    private var searchStartTime: Long = 0L
    private var lastSpokenTime: Long = 0L
    private var lastSpokenCue: String = ""

    /**
     * Start search for a target object.
     */
    fun startSearch(objectName: String) {
        val normalized = objectName.lowercase().trim()
        _targetObject.value = normalized
        _state.value = FindState.SEARCHING
        searchStartTime = System.currentTimeMillis()
        lockedBox = null
        lastSpokenTime = 0L
        lastSpokenCue = ""
        Log.i(TAG, "ObjectFinder activated: searching for '$normalized'")
    }

    /**
     * Stop search.
     */
    fun stopSearch() {
        _state.value = FindState.INACTIVE
        _targetObject.value = ""
        lockedBox = null
        Log.i(TAG, "ObjectFinder stopped")
    }

    /**
     * Process current frame detections and generate guidance toward target.
     */
    fun evaluate(detections: List<DetectionResult>): FinderGuidance? {
        if (!isActive()) return null

        val target = _targetObject.value
        val now = System.currentTimeMillis()

        // 1. Filter matching candidates
        val candidates = detections.filter {
            it.detection.label.equals(target, ignoreCase = true) ||
            it.detection.label.contains(target) ||
            (target == "phone" && it.detection.label.equals("cell phone", ignoreCase = true)) ||
            (target == "bag" && it.detection.label.equals("backpack", ignoreCase = true))
        }

        // 2. Handle Target Lock / Selection
        val selectedDetection = if (candidates.isEmpty()) {
            null
        } else if (lockedBox != null && (now - lastLockTimestamp) < 1500L) {
            // Find candidate closest to previously locked bounding box
            candidates.minByOrNull { cand ->
                hypot(
                    cand.detection.centerX - lockedBox!!.centerX(),
                    cand.detection.centerY - lockedBox!!.centerY()
                )
            } ?: candidates.first()
        } else {
            // Lock onto closest / highest confidence candidate
            candidates.maxByOrNull { it.detection.confidence }
        }

        // 3. Handle No-Detection / Search Timeout
        if (selectedDetection == null) {
            lockedBox = null

            if (_state.value == FindState.TARGET_LOCKED) {
                _state.value = FindState.SEARCHING
            }

            if ((now - searchStartTime) > SEARCH_TIMEOUT_MS && _state.value == FindState.SEARCHING) {
                _state.value = FindState.NOT_FOUND
                val speech = if (now - lastSpokenTime >= SPEECH_COOLDOWN_MS) {
                    lastSpokenTime = now
                    "Object not found."
                } else null

                return FinderGuidance(
                    targetLabel = target,
                    direction = GuidanceDirection.CENTER,
                    distanceBucket = DistanceBucket.FAR,
                    isCentered = false,
                    speechText = speech,
                    shouldPlayConfirmationTone = false
                )
            }
            return null
        }

        // 4. Update Target Lock
        _state.value = FindState.TARGET_LOCKED
        lockedBox = selectedDetection.detection.boundingBox
        lastLockTimestamp = now

        // 5. Calculate Horizontal Offset from Screen Center (0.50)
        val offset = selectedDetection.detection.centerX - 0.50f
        val guidanceDirection = when {
            offset < -OFFSET_STRONG_TOLERANCE -> GuidanceDirection.STRONG_LEFT
            offset < -OFFSET_CENTER_TOLERANCE -> GuidanceDirection.LEFT
            offset > OFFSET_STRONG_TOLERANCE -> GuidanceDirection.STRONG_RIGHT
            offset > OFFSET_CENTER_TOLERANCE -> GuidanceDirection.RIGHT
            else -> GuidanceDirection.CENTER
        }

        val isCentered = guidanceDirection == GuidanceDirection.CENTER
        val isNearOrImmediate = selectedDetection.distanceBucket <= DistanceBucket.NEAR

        // 6. Formulate Concise Spoken Guidance with Cooldown
        var speech: String? = null
        val cueText = if (isCentered && isNearOrImmediate) {
            "${selectedDetection.detection.label} ahead, near."
        } else if (isCentered) {
            "${selectedDetection.detection.label}, straight ahead."
        } else {
            "${guidanceDirection.speechCue} ${selectedDetection.detection.label}."
        }

        if (cueText != lastSpokenCue || (now - lastSpokenTime) >= SPEECH_COOLDOWN_MS) {
            speech = cueText
            lastSpokenCue = cueText
            lastSpokenTime = now
        }

        return FinderGuidance(
            targetLabel = selectedDetection.detection.label,
            direction = guidanceDirection,
            distanceBucket = selectedDetection.distanceBucket,
            isCentered = isCentered,
            speechText = speech,
            shouldPlayConfirmationTone = isCentered
        )
    }

    /**
     * Backward-compatible check for Phase 1 callers.
     */
    fun checkResults(results: List<DetectionResult>): DetectionResult? {
        if (!isActive()) return null
        val target = _targetObject.value
        val match = results.find { it.detection.label.contains(target, ignoreCase = true) }
        if (match != null) {
            _state.value = FindState.FOUND
        }
        return match
    }

    fun isActive(): Boolean = _state.value == FindState.SEARCHING ||
            _state.value == FindState.TARGET_LOCKED ||
            _state.value == FindState.FOUND
}
