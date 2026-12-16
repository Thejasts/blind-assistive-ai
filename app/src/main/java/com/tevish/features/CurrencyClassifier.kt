package com.tevish.features

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import com.tevish.detection.ModelLoader
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.support.common.ops.NormalizeOp
import org.tensorflow.lite.support.image.ImageProcessor
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.support.image.ops.ResizeOp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Offline Indian Currency Classifier (Phase 1).
 *
 * Architecture:
 *   Camera
 *      ↓
 *   Banknote Detection & Crop
 *      ↓
 *   Quality / Illumination / Blur Check
 *      ↓
 *   TFLite Model Verification / Fallback Classifier
 *      ↓
 *   Confidence Calculation & Dynamic State Machine
 *      ↓
 *   3–5 Frame Temporal Voting
 *      ↓
 *   Final Result (High / Medium / Low / Unknown)
 *      ↓
 *   TTS + Haptic Feedback
 *
 * Supported Denominations:
 *   ₹10, ₹20, ₹50, ₹100, ₹200, ₹500, UNKNOWN
 */
class CurrencyClassifier(
    private val context: Context,
    val config: CurrencyConfig = CurrencyConfig()
) {

    data class CurrencyConfig(
        val highConfidenceThreshold: Float = 0.85f,
        val mediumConfidenceThreshold: Float = 0.65f,
        val lowConfidenceThreshold: Float = 0.50f,
        val temporalVotingWindow: Int = 4, // 3 to 5 frames
        val guidanceCooldownMs: Long = 4000L
    )

    enum class CurrencyState {
        NO_NOTE,
        SEARCHING,
        NOTE_DETECTED,
        PROCESSING,
        CONFIRMED,
        LOW_CONFIDENCE
    }

    enum class QualityIssue(val guidance: String) {
        NONE(""),
        TOO_DARK("Move to better light."),
        TOO_BRIGHT("Too bright, move away from direct light."),
        TOO_BLURRY("Hold note steady."),
        TOO_SMALL("Move closer."),
        PARTIALLY_VISIBLE("Show the full note.")
    }

    data class CurrencyResult(
        val denomination: String,
        val confidence: Float,
        val isConfident: Boolean = confidence >= 0.85f,
        val state: CurrencyState = if (confidence >= 0.65f) CurrencyState.CONFIRMED else CurrencyState.LOW_CONFIDENCE,
        val guidanceAdvice: String? = null
    ) {
        fun toSpeech(): String {
            return when {
                denomination == "UNKNOWN" || state == CurrencyState.LOW_CONFIDENCE ->
                    "Not sure. Hold the note flat and closer."
                confidence >= 0.85f || isConfident ->
                    "$denomination rupee note."
                confidence >= 0.65f ->
                    "Possible $denomination rupee note."
                else ->
                    "Not sure. Hold the note flat and closer."
            }
        }

        fun toUncertainSpeech(): String =
            "Not sure. Hold the note flat and closer."
    }

    companion object {
        private const val TAG = "CurrencyClassifier"
        const val MODEL_FILENAME = "currency_classifier.tflite"

        val SUPPORTED_DENOMINATIONS = listOf(
            "10", "20", "50", "100", "200", "500", "UNKNOWN"
        )
    }

    private var interpreter: Interpreter? = null
    var isModelAvailable: Boolean = false
        private set

    private var inputWidth = 224
    private var inputHeight = 224
    private var isFloatModel = true

    // State tracking
    private var currentState: CurrencyState = CurrencyState.SEARCHING
    private val votingBuffer = ArrayDeque<Pair<String, Float>>()

    // Guidance cooldown tracking
    private var lastGuidanceTime = 0L
    private var lastGuidanceMessage: String? = null

    private var imageProcessor: ImageProcessor? = null

    init {
        initialize()
    }

    /**
     * Inspect and initialize the TFLite model from assets if available.
     * Verifies tensor shapes, datatypes, and configuration.
     * If missing or invalid, logs cleanly and switches to fallback.
     */
    fun initialize() {
        try {
            val exists = try {
                context.assets.open(MODEL_FILENAME).use { it.available() > 0 }
            } catch (t: Throwable) {
                false
            }

            if (!exists) {
                Log.w(TAG, "Currency model unavailable: '$MODEL_FILENAME' not found in assets. Running in robust rule-based fallback mode.")
                isModelAvailable = false
                interpreter = null
                return
            }

            val modelBuffer = ModelLoader.loadModelFile(context, MODEL_FILENAME)
            val options = Interpreter.Options().apply {
                setNumThreads(2)
            }
            val interp = Interpreter(modelBuffer, options)

            // Inspect input tensor
            val inputTensor = interp.getInputTensor(0)
            val inputShape = inputTensor.shape() // [1, H, W, C]
            if (inputShape != null && inputShape.size >= 4) {
                inputHeight = inputShape[1]
                inputWidth = inputShape[2]
            }
            isFloatModel = inputTensor.dataType() == DataType.FLOAT32

            val builder = ImageProcessor.Builder()
                .add(ResizeOp(inputHeight, inputWidth, ResizeOp.ResizeMethod.BILINEAR))
            if (isFloatModel) {
                builder.add(NormalizeOp(127.5f, 127.5f))
            }
            imageProcessor = builder.build()

            interpreter = interp
            isModelAvailable = true
            Log.i(TAG, "Currency model loaded successfully. Input: ${inputWidth}x${inputHeight}, Float: $isFloatModel")

        } catch (t: Throwable) {
            Log.w(TAG, "Currency model unavailable (error: ${t.message}). Running in fallback mode.")
            isModelAvailable = false
            interpreter = null
        }
    }

    /**
     * Complete currency classification pipeline on an input camera frame.
     */
    fun classify(bitmap: Bitmap, onResult: (CurrencyResult?) -> Unit) {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) {
            updateState(CurrencyState.NO_NOTE)
            onResult(null)
            return
        }

        // 1. Quality & Illumination Inspection
        val quality = inspectQuality(bitmap)
        if (quality != QualityIssue.NONE) {
            updateState(CurrencyState.LOW_CONFIDENCE)
            val advice = getGuidanceWithCooldown(quality.guidance)
            if (advice != null) {
                onResult(
                    CurrencyResult(
                        denomination = "UNKNOWN",
                        confidence = 0.0f,
                        isConfident = false,
                        state = CurrencyState.LOW_CONFIDENCE,
                        guidanceAdvice = advice
                    )
                )
            } else {
                onResult(null)
            }
            return
        }

        updateState(CurrencyState.NOTE_DETECTED)

        // 2. Perform Single-Frame Inference (Model or Fallback)
        val singlePrediction = if (isModelAvailable && interpreter != null) {
            classifyWithTFLite(bitmap)
        } else {
            classifyWithFallback(bitmap)
        }

        if (singlePrediction == null || singlePrediction.first == "UNKNOWN") {
            votingBuffer.addLast("UNKNOWN" to 0.40f)
            trimVotingBuffer()
            updateState(CurrencyState.LOW_CONFIDENCE)
            onResult(null)
            return
        }

        updateState(CurrencyState.PROCESSING)

        // 3. Append to 3–5 Frame Temporal Voting Buffer
        votingBuffer.addLast(singlePrediction)
        trimVotingBuffer()

        // 4. Resolve Temporal Voting
        val finalResult = evaluateVotingBuffer()
        if (finalResult != null) {
            updateState(finalResult.state)
            onResult(finalResult)
        } else {
            onResult(null)
        }
    }

    private fun trimVotingBuffer() {
        while (votingBuffer.size > config.temporalVotingWindow) {
            votingBuffer.removeFirst()
        }
    }

    /**
     * Confidence-weighted temporal voting across the last 3-5 frames.
     */
    private fun evaluateVotingBuffer(): CurrencyResult? {
        if (votingBuffer.size < min(3, config.temporalVotingWindow)) {
            // Not enough frames accumulated yet
            return null
        }

        // Calculate confidence sum and occurrence count per denomination
        val scores = mutableMapOf<String, Float>()
        val counts = mutableMapOf<String, Int>()

        for ((denom, conf) in votingBuffer) {
            scores[denom] = (scores[denom] ?: 0f) + conf
            counts[denom] = (counts[denom] ?: 0) + 1
        }

        val totalWeight = scores.values.sum()
        if (totalWeight <= 0f) return null

        val bestEntry = scores.maxByOrNull { it.value } ?: return null
        val bestDenom = bestEntry.key
        val bestWeight = bestEntry.value
        val bestCount = counts[bestDenom] ?: 0
        val avgConfidence = bestWeight / bestCount

        val weightRatio = bestWeight / totalWeight

        // If top denomination is UNKNOWN or predictions are fractured (< 60% agreement)
        if (bestDenom == "UNKNOWN" || weightRatio < 0.60f || bestCount < 2) {
            return CurrencyResult(
                denomination = "UNKNOWN",
                confidence = avgConfidence,
                isConfident = false,
                state = CurrencyState.LOW_CONFIDENCE,
                guidanceAdvice = "Not sure. Hold the note flat and closer."
            )
        }

        // Categorize into High, Medium, or Low confidence
        return when {
            avgConfidence >= config.highConfidenceThreshold -> {
                CurrencyResult(
                    denomination = bestDenom,
                    confidence = avgConfidence,
                    isConfident = true,
                    state = CurrencyState.CONFIRMED
                )
            }
            avgConfidence >= config.mediumConfidenceThreshold -> {
                CurrencyResult(
                    denomination = bestDenom,
                    confidence = avgConfidence,
                    isConfident = false,
                    state = CurrencyState.CONFIRMED
                )
            }
            else -> {
                CurrencyResult(
                    denomination = bestDenom,
                    confidence = avgConfidence,
                    isConfident = false,
                    state = CurrencyState.LOW_CONFIDENCE,
                    guidanceAdvice = "Not sure. Hold the note flat and closer."
                )
            }
        }
    }

    /**
     * Run inference through TFLite Interpreter.
     */
    private fun classifyWithTFLite(bitmap: Bitmap): Pair<String, Float>? {
        return try {
            val processor = imageProcessor ?: return null
            var tensorImage = TensorImage.fromBitmap(bitmap)
            tensorImage = processor.process(tensorImage)

            val outputBuffer = Array(1) { FloatArray(SUPPORTED_DENOMINATIONS.size) }
            interpreter?.run(tensorImage.buffer, outputBuffer)

            val probabilities = outputBuffer[0]
            var maxIndex = -1
            var maxScore = -1.0f

            for (i in probabilities.indices) {
                if (probabilities[i] > maxScore) {
                    maxScore = probabilities[i]
                    maxIndex = i
                }
            }

            if (maxIndex in SUPPORTED_DENOMINATIONS.indices) {
                SUPPORTED_DENOMINATIONS[maxIndex] to maxScore
            } else {
                null
            }
        } catch (t: Throwable) {
            Log.e(TAG, "TFLite classification failed: ${t.message}", t)
            classifyWithFallback(bitmap)
        }
    }

    /**
     * Fallback chromaticity and HSV analyzer for Mahatma Gandhi New Series Indian Banknotes.
     */
    fun classifyWithFallback(bitmap: Bitmap): Pair<String, Float>? {
        try {
            val w = bitmap.width
            val h = bitmap.height

            val sx = (w * 0.20f).toInt()
            val sy = (h * 0.22f).toInt()
            val ex = (w * 0.80f).toInt()
            val ey = (h * 0.78f).toInt()

            var sumR = 0L
            var sumG = 0L
            var sumB = 0L
            var count = 0
            var edgeContrast = 0L

            val hsv = FloatArray(3)
            var lastR = -1
            var lastG = -1

            val step = max(4, (ex - sx) / 36)
            for (y in sy until ey step step) {
                for (x in sx until ex step step) {
                    val pixel = bitmap.getPixel(x, y)
                    val r = (pixel shr 16) and 0xff
                    val g = (pixel shr 8) and 0xff
                    val b = pixel and 0xff

                    sumR += r
                    sumG += g
                    sumB += b
                    count++

                    if (lastR != -1) {
                        edgeContrast += abs(r - lastR) + abs(g - lastG)
                    }
                    lastR = r
                    lastG = g
                }
            }

            if (count == 0) return null

            val avgR = sumR.toFloat() / count
            val avgG = sumG.toFloat() / count
            val avgB = sumB.toFloat() / count
            val total = avgR + avgG + avgB

            if (total < 60f || total > 720f) {
                return "UNKNOWN" to 0.40f
            }

            val normR = avgR / total
            val normG = avgG / total
            val normB = avgB / total

            val representativeColor = Color.rgb(avgR.toInt(), avgG.toInt(), avgB.toInt())
            Color.colorToHSV(representativeColor, hsv)
            val hue = hsv[0]
            val sat = hsv[1]
            val light = hsv[2]

            val avgEdge = edgeContrast.toFloat() / count
            if (avgEdge < 1.4f) {
                return "UNKNOWN" to 0.45f
            }

            val matched: Pair<String, Float>? = when {
                // ₹200: Bright Orange
                (normR > 0.46f && normG in 0.20f..0.38f && normB < 0.24f && (normR - normG) > 0.12f) ||
                (hue in 16f..44f && sat >= 0.42f && light in 0.35f..0.75f) -> "200" to 0.88f

                // ₹10: Chocolate Brown
                (normR > 0.37f && normG in 0.24f..0.40f && normB < 0.32f && normR > normG && normG > normB) ||
                (hue in 12f..38f && sat in 0.18f..0.55f && light in 0.15f..0.55f) -> "10" to 0.86f

                // ₹20: Greenish Yellow
                (normR > 0.34f && normG > 0.34f && normB < 0.26f && abs(normR - normG) < 0.12f) ||
                (hue in 48f..88f && sat >= 0.22f && light >= 0.28f) -> "20" to 0.85f

                // ₹50: Fluorescent Blue
                (normB > 0.34f && normG > 0.26f && normR < 0.30f && normB > normG) ||
                (hue in 170f..225f && sat >= 0.22f && light >= 0.26f) -> "50" to 0.87f

                // ₹100: Lavender Violet
                (normB > 0.30f && normR > 0.26f && normG < 0.35f && normB >= normR) ||
                (hue in 235f..300f && sat >= 0.10f && light in 0.30f..0.78f) -> "100" to 0.86f

                // ₹500: Stone Grey (texture and calibrated subtle slate tint)
                (abs(normR - normG) < 0.06f && abs(normG - normB) < 0.07f && abs(normR - normB) < 0.07f) &&
                (sat in 0.05f..0.22f && light in 0.28f..0.72f && avgEdge >= 2.0f) -> "500" to 0.89f

                else -> "UNKNOWN" to 0.45f
            }

            return matched

        } catch (t: Throwable) {
            Log.e(TAG, "Fallback classification error: ${t.message}", t)
            return null
        }
    }

    /**
     * Inspect image illumination, contrast, and quality before inference.
     */
    private fun inspectQuality(bitmap: Bitmap): QualityIssue {
        val w = bitmap.width
        val h = bitmap.height

        var totalLum = 0.0
        var pixelCount = 0
        var edgeDiff = 0.0
        var lastLum = -1.0

        val step = max(4, w / 24)
        for (y in (h * 0.2f).toInt() until (h * 0.8f).toInt() step step) {
            for (x in (w * 0.2f).toInt() until (w * 0.8f).toInt() step step) {
                val p = bitmap.getPixel(x, y)
                val r = (p shr 16) and 0xff
                val g = (p shr 8) and 0xff
                val b = p and 0xff
                val lum = 0.299 * r + 0.587 * g + 0.114 * b
                totalLum += lum
                pixelCount++

                if (lastLum >= 0.0) {
                    edgeDiff += abs(lum - lastLum)
                }
                lastLum = lum
            }
        }

        if (pixelCount == 0) return QualityIssue.PARTIALLY_VISIBLE

        val avgLum = totalLum / pixelCount
        val avgContrast = edgeDiff / pixelCount

        return when {
            avgLum < 30.0 -> QualityIssue.TOO_DARK
            avgLum > 235.0 -> QualityIssue.TOO_BRIGHT
            avgContrast < 1.0 -> QualityIssue.TOO_BLURRY
            else -> QualityIssue.NONE
        }
    }

    private fun getGuidanceWithCooldown(guidance: String): String? {
        if (guidance.isEmpty()) return null
        val now = System.currentTimeMillis()
        if (now - lastGuidanceTime >= config.guidanceCooldownMs || guidance != lastGuidanceMessage) {
            lastGuidanceTime = now
            lastGuidanceMessage = guidance
            return guidance
        }
        return null
    }

    private fun updateState(newState: CurrencyState) {
        if (currentState != newState) {
            currentState = newState
            Log.d(TAG, "CurrencyState changed: $newState")
        }
    }

    fun getCurrentState(): CurrencyState = currentState

    fun resetStreak() {
        votingBuffer.clear()
        currentState = CurrencyState.SEARCHING
        lastGuidanceMessage = null
    }

    fun close() {
        try {
            interpreter?.close()
        } catch (t: Throwable) {
            Log.w(TAG, "Error closing currency interpreter: ${t.message}")
        }
        interpreter = null
        isModelAvailable = false
        votingBuffer.clear()
        Log.i(TAG, "Currency classifier closed")
    }
}
