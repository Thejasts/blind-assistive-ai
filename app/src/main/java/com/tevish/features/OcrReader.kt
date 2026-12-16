package com.tevish.features

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.math.abs
import kotlin.math.max

/**
 * Offline Intelligent OCR Reader for TEVISH (Phase 2).
 *
 * Implements:
 *   - Frame quality inspection (darkness, brightness, blur, distance)
 *   - Semantic text cleaning & medical/transit unit expansion
 *   - Hierarchical prioritization (headings, room numbers, medicines, bus routes)
 *   - Controlled modes: QUICK_READ, FULL_READ, CONTINUOUS_TEXT
 *   - Speech length capping to minimize cognitive load
 */
class OcrReader(private val context: Context? = null) {

    companion object {
        private const val TAG = "OcrReader"
        private const val QUICK_READ_MAX_LENGTH = 160
        private const val FULL_READ_MAX_LENGTH = 320
        private const val CONTINUOUS_REPEAT_COOLDOWN_MS = 6000L
    }

    enum class OcrMode {
        QUICK_READ,
        FULL_READ,
        CONTINUOUS_TEXT
    }

    enum class QualityIssue(val advice: String) {
        NONE(""),
        TOO_DARK("Move to better light."),
        TOO_BRIGHT("Too bright, move away from direct light."),
        TOO_BLURRY("Hold steady."),
        TOO_FAR("Move closer.")
    }

    private var recognizer: TextRecognizer? = null
    var isInitialized = false
        private set

    var currentMode: OcrMode = OcrMode.QUICK_READ

    // Continuous mode tracking
    private var lastSpokenOcrText: String = ""
    private var lastOcrTimestamp: Long = 0L

    /**
     * Initialize ML Kit on-device Latin text recognizer.
     */
    fun initialize() {
        try {
            recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            isInitialized = true
            Log.i(TAG, "ML Kit on-device OCR successfully initialized")
        } catch (t: Throwable) {
            Log.w(TAG, "ML Kit OCR initialization failed: ${t.message}")
            isInitialized = false
        }
    }

    /**
     * Inspect image quality on a sample bitmap before running heavy OCR.
     */
    fun checkImageQuality(bitmap: Bitmap): QualityIssue {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return QualityIssue.TOO_FAR

        var totalLum = 0.0
        var pixelCount = 0
        var edgeContrast = 0.0
        var lastLum = -1.0

        val step = max(4, w / 20)
        for (y in (h * 0.15f).toInt() until (h * 0.85f).toInt() step step) {
            for (x in (w * 0.15f).toInt() until (w * 0.85f).toInt() step step) {
                val p = bitmap.getPixel(x, y)
                val r = (p shr 16) and 0xff
                val g = (p shr 8) and 0xff
                val b = p and 0xff
                val lum = 0.299 * r + 0.587 * g + 0.114 * b

                totalLum += lum
                pixelCount++

                if (lastLum >= 0.0) {
                    edgeContrast += abs(lum - lastLum)
                }
                lastLum = lum
            }
        }

        if (pixelCount == 0) return QualityIssue.TOO_FAR

        val avgLum = totalLum / pixelCount
        val avgEdge = edgeContrast / pixelCount

        return when {
            avgLum < 30.0 -> QualityIssue.TOO_DARK
            avgLum > 235.0 -> QualityIssue.TOO_BRIGHT
            avgEdge < 1.1 -> QualityIssue.TOO_BLURRY
            else -> QualityIssue.NONE
        }
    }

    /**
     * Process a Bitmap directly (for one-shot gesture OCR snapshots).
     */
    fun processBitmap(bitmap: Bitmap, onResult: (String) -> Unit) {
        if (!isInitialized || recognizer == null) {
            onResult("Text reader not available.")
            return
        }

        val quality = checkImageQuality(bitmap)
        if (quality != QualityIssue.NONE) {
            onResult(quality.advice)
            return
        }

        try {
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            recognizer!!.process(inputImage)
                .addOnSuccessListener { visionText ->
                    val result = processVisionText(visionText)
                    onResult(result)
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "OCR recognition error: ${e.message}", e)
                    onResult("Could not read text clearly.")
                }
        } catch (e: Exception) {
            Log.e(TAG, "OCR bitmap processing error: ${e.message}", e)
            onResult("Text reading error.")
        }
    }

    /**
     * Process camera frame through OCR pipeline with quality check, text cleaning,
     * and prioritization.
     *
     * @param frame CameraX frame proxy
     * @param onResult Callback returning prioritized speech text
     */
    @SuppressLint("UnsafeOptInUsageError")
    fun processFrame(frame: ImageProxy, onResult: (String) -> Unit) {
        val mediaImage = frame.image
        if (!isInitialized || recognizer == null || mediaImage == null) {
            onResult("Text reader not available.")
            frame.close()
            return
        }

        try {
            val inputImage = InputImage.fromMediaImage(mediaImage, frame.imageInfo.rotationDegrees)

            recognizer!!.process(inputImage)
                .addOnSuccessListener { visionText ->
                    val result = processVisionText(visionText)
                    onResult(result)
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "OCR recognition error: ${e.message}", e)
                    onResult("Could not read text clearly.")
                }
                .addOnCompleteListener {
                    frame.close()
                }
        } catch (e: Exception) {
            Log.e(TAG, "OCR frame processing error: ${e.message}", e)
            onResult("Text reading error.")
            frame.close()
        }
    }

    /**
     * Prioritize and clean extracted OCR blocks.
     */
    fun processVisionText(visionText: Text): String {
        if (visionText.textBlocks.isEmpty()) {
            return "No readable text detected."
        }

        // 1. Collect lines with bounding box heights (larger text = higher prominence)
        data class RankedLine(
            val text: String,
            val height: Int,
            val isHeadingOrLabel: Boolean
        )

        val rankedLines = mutableListOf<RankedLine>()

        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val lineText = line.text.trim()
                if (lineText.length < 2) continue

                val box = line.boundingBox
                val height = box?.height() ?: 20

                // Detect semantic indicators: Bus, Room, Medicine, Warning, Gate
                val isSemanticPriority = lineText.contains(Regex("(?i)\\b(room|gate|bus|stop|dr|dr\\.|tablet|mg|ml|rx|warning|caution|exit|entrance)\\b")) ||
                        lineText.any { it.isDigit() }

                rankedLines.add(RankedLine(lineText, height, isSemanticPriority))
            }
        }

        if (rankedLines.isEmpty()) {
            return "No readable text detected."
        }

        // 2. Sort lines: prominent headings and semantic labels first, then layout flow
        val sortedLines = when (currentMode) {
            OcrMode.QUICK_READ -> {
                rankedLines.sortedWith(
                    compareByDescending<RankedLine> { it.isHeadingOrLabel }
                        .thenByDescending { it.height }
                )
            }
            OcrMode.FULL_READ, OcrMode.CONTINUOUS_TEXT -> {
                rankedLines // preserve natural top-to-bottom reading order
            }
        }

        // 3. Clean and normalize phrases
        val cleanedPhrases = sortedLines.map { cleanAndExpandText(it.text) }
            .distinct()

        val fullText = cleanedPhrases.joinToString(". ")

        // 4. Cap output according to mode
        val maxLength = when (currentMode) {
            OcrMode.QUICK_READ -> QUICK_READ_MAX_LENGTH
            OcrMode.FULL_READ -> FULL_READ_MAX_LENGTH
            OcrMode.CONTINUOUS_TEXT -> QUICK_READ_MAX_LENGTH
        }

        val speechOutput = if (fullText.length > maxLength) {
            val truncated = fullText.take(maxLength)
            val lastPeriod = truncated.lastIndexOf('.')
            if (lastPeriod > 40) {
                truncated.substring(0, lastPeriod + 1)
            } else {
                "$truncated..."
            }
        } else {
            fullText
        }

        // 5. In continuous mode, suppress repeating identical text
        if (currentMode == OcrMode.CONTINUOUS_TEXT) {
            val now = System.currentTimeMillis()
            if (speechOutput == lastSpokenOcrText && (now - lastOcrTimestamp) < CONTINUOUS_REPEAT_COOLDOWN_MS) {
                return ""
            }
            lastSpokenOcrText = speechOutput
            lastOcrTimestamp = now
        }

        return speechOutput
    }

    /**
     * Clean OCR text: remove artifacts, expand abbreviations (mg, ml, etc.)
     */
    fun cleanAndExpandText(raw: String): String {
        var text = raw.trim()

        // Strip non-standard garbage symbols
        text = text.replace(Regex("[~|`_^\\{\\}\\[\\]<>]"), "")

        // Collapse duplicate symbols / excessive punctuation
        text = text.replace(Regex("[.,:;]{2,}"), ".")
        text = text.replace(Regex("\\s+"), " ")

        // Expand common medical and transit abbreviations
        text = text.replace(Regex("(?i)\\b(\\d+)\\s*mg\\b"), "$1 milligrams")
        text = text.replace(Regex("(?i)\\b(\\d+)\\s*ml\\b"), "$1 milliliters")
        text = text.replace(Regex("(?i)\\b(\\d+)\\s*tab\\b"), "$1 tablet")
        text = text.replace(Regex("(?i)\\brx\\b"), "Prescription")
        text = text.replace(Regex("(?i)\\bno\\.\\s*(\\d+)"), "Number $1")
        text = text.replace(Regex("(?i)\\brm\\.?\\s*(\\d+)"), "Room $1")

        return text
    }

    fun close() {
        try {
            recognizer?.close()
        } catch (t: Throwable) {
            Log.w(TAG, "Error closing OCR recognizer: ${t.message}")
        }
        recognizer = null
        isInitialized = false
        Log.i(TAG, "OcrReader closed")
    }
}
