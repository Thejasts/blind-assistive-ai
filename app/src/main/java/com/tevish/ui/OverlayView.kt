package com.tevish.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.tevish.camera.FrameProcessor.DetectionResult
import com.tevish.distance.DistanceBucket

/**
 * OverlayView drawn directly on top of the camera preview.
 * Displays real-time:
 *   - Object detection bounding boxes with class label, confidence, and distance (m)
 *   - 3-zone walking corridor boundary lines (Left / Center / Right)
 *   - Active safe-route navigation banner ("STEP LEFT", "STEP RIGHT", "STOP")
 *   - Currency note detection banner
 */
class OverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var detections: List<DetectionResult> = emptyList()
    private var routeInstruction: String? = null
    private var currencyText: String? = null

    // Paints
    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }

    private val textBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#CC0F172A")
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 36f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }

    private val zoneLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4D38BDF8")
        strokeWidth = 3f
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(20f, 15f), 0f)
    }

    private val bannerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#E60F172A")
    }

    private val bannerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FDE047")
        textSize = 44f
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }

    fun setResults(
        results: List<DetectionResult>,
        instruction: String?,
        currency: String? = null
    ) {
        this.detections = results
        this.routeInstruction = instruction
        this.currencyText = currency
        postInvalidate()
    }

    fun clear() {
        this.detections = emptyList()
        this.routeInstruction = null
        this.currencyText = null
        postInvalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return

        // 1. Draw 3-Zone Corridor Boundary Lines
        val leftX = w * 0.33f
        val rightX = w * 0.67f
        canvas.drawLine(leftX, 0f, leftX, h, zoneLinePaint)
        canvas.drawLine(rightX, 0f, rightX, h, zoneLinePaint)

        // 2. Draw Object Detection Bounding Boxes with Precision Reticles
        for (dr in detections) {
            val d = dr.detection
            val rect = d.boundingBox

            // Map normalized coordinates [0, 1] to view pixels
            val left = (rect.left * w).coerceAtLeast(0f)
            val top = (rect.top * h).coerceAtLeast(0f)
            val right = (rect.right * w).coerceAtMost(w)
            val bottom = (rect.bottom * h).coerceAtMost(h)
            val cx = (left + right) / 2f
            val cy = (top + bottom) / 2f

            // Select color based on distance bucket
            val color = when (dr.distanceBucket) {
                DistanceBucket.IMMEDIATE -> Color.parseColor("#EF4444") // Red
                DistanceBucket.NEAR -> Color.parseColor("#F97316")      // Orange
                DistanceBucket.MID -> Color.parseColor("#EAB308")       // Yellow
                DistanceBucket.FAR -> Color.parseColor("#38BDF8")       // Blue
            }

            // A. Dark contrasting outer border for visibility on any background
            boxPaint.color = Color.parseColor("#99000000")
            boxPaint.strokeWidth = 10f
            canvas.drawRoundRect(left, top, right, bottom, 14f, 14f, boxPaint)

            // B. Primary colored bounding rectangle
            boxPaint.color = color
            boxPaint.strokeWidth = 6f
            canvas.drawRoundRect(left, top, right, bottom, 14f, 14f, boxPaint)

            // C. High-Precision Corner Reticles
            val cornerLen = ((right - left).coerceAtMost(bottom - top) * 0.22f).coerceIn(18f, 50f)
            boxPaint.strokeWidth = 8f
            // Top-Left
            canvas.drawLine(left, top, left + cornerLen, top, boxPaint)
            canvas.drawLine(left, top, left, top + cornerLen, boxPaint)
            // Top-Right
            canvas.drawLine(right - cornerLen, top, right, top, boxPaint)
            canvas.drawLine(right, top, right, top + cornerLen, boxPaint)
            // Bottom-Left
            canvas.drawLine(left, bottom - cornerLen, left, bottom, boxPaint)
            canvas.drawLine(left, bottom, left + cornerLen, bottom, boxPaint)
            // Bottom-Right
            canvas.drawLine(right - cornerLen, bottom, right, bottom, boxPaint)
            canvas.drawLine(right, bottom - cornerLen, right, bottom, boxPaint)

            // D. Centroid Target Crosshair
            val crosshairLen = 14f
            boxPaint.strokeWidth = 3f
            canvas.drawLine(cx - crosshairLen, cy, cx + crosshairLen, cy, boxPaint)
            canvas.drawLine(cx, cy - crosshairLen, cx, cy + crosshairLen, boxPaint)

            // E. Accuracy & Distance Tag: "[LABEL] • [BUCKET] • [CONF%]"
            val confPct = (d.confidence * 100).toInt()
            val labelStr = "${d.label.uppercase()} • ${dr.distanceBucket.label} (${confPct}%)"
            val textWidth = textPaint.measureText(labelStr)
            val textHeight = 44f
            val tagTop = (top - textHeight - 10f).coerceAtLeast(0f)
            val tagBottom = tagTop + textHeight + 10f

            // Tag background pill
            textBgPaint.color = Color.parseColor("#E60F172A")
            canvas.drawRoundRect(left, tagTop, left + textWidth + 28f, tagBottom, 8f, 8f, textBgPaint)

            // Tag accent indicator dot
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
            canvas.drawCircle(left + 16f, (tagTop + tagBottom) / 2f, 6f, dotPaint)

            // Tag text
            canvas.drawText(labelStr, left + 28f, tagBottom - 14f, textPaint)
        }

        // 3. Draw Route Guidance / Currency Banner at Top if active
        val activeBanner = when {
            !currencyText.isNullOrBlank() -> currencyText
            !routeInstruction.isNullOrBlank() -> routeInstruction
            else -> null
        }

        if (activeBanner != null) {
            val bannerRect = RectF(w * 0.08f, 140f, w * 0.92f, 230f)
            canvas.drawRoundRect(bannerRect, 28f, 28f, bannerBgPaint)

            // Draw yellow border on banner
            boxPaint.color = Color.parseColor("#FDE047")
            boxPaint.strokeWidth = 4f
            canvas.drawRoundRect(bannerRect, 28f, 28f, boxPaint)

            canvas.drawText(activeBanner, w / 2f, 198f, bannerTextPaint)
        }
    }
}
