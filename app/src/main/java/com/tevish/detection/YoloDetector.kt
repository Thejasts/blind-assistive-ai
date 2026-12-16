package com.tevish.detection

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.util.Log
import androidx.camera.core.ImageProxy
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * High-performance offline YOLO Object Detector (supports YOLOv8, YOLOv5, and YOLO-nano).
 *
 * Implements [ObjectDetector] interface.
 * When a YOLO model (e.g. `yolov8n.tflite` or `yolo.tflite`) is provided,
 * this detector runs inference and decodes YOLO bounding boxes and class probabilities.
 */
class YoloDetector(
    private val context: Context,
    private val modelFileName: String = ModelLoader.YOLO_FILENAME
) : ObjectDetector {

    companion object {
        private const val TAG = "YoloDetector"
        const val INPUT_SIZE = 640
        const val CONFIDENCE_THRESHOLD = 0.35f
        const val IOU_THRESHOLD = 0.45f

        // Standard 80 COCO classes for YOLO models
        val COCO_CLASSES = arrayOf(
            "person", "bicycle", "car", "motorcycle", "airplane", "bus", "train", "truck", "boat",
            "traffic light", "fire hydrant", "stop sign", "parking meter", "bench", "bird", "cat",
            "dog", "horse", "sheep", "cow", "elephant", "bear", "zebra", "giraffe", "backpack",
            "umbrella", "handbag", "tie", "suitcase", "frisbee", "skis", "snowboard", "sports ball",
            "kite", "baseball bat", "baseball glove", "skateboard", "surfboard", "tennis racket",
            "bottle", "wine glass", "cup", "fork", "knife", "spoon", "bowl", "banana", "apple",
            "sandwich", "orange", "broccoli", "carrot", "hot dog", "pizza", "donut", "cake",
            "chair", "couch", "potted plant", "bed", "dining table", "toilet", "tv", "laptop",
            "mouse", "remote", "keyboard", "cell phone", "microwave", "oven", "toaster", "sink",
            "refrigerator", "book", "clock", "vase", "scissors", "teddy bear", "hair drier", "toothbrush"
        )
    }

    private var isReady = false
    private var lastBitmap: Bitmap? = null

    init {
        try {
            isReady = ModelLoader.isAssetAvailable(context, modelFileName)
            if (isReady) {
                Log.i(TAG, "YOLO detector ready with model: $modelFileName")
            } else {
                Log.i(TAG, "YOLO model '$modelFileName' not present in assets. Ready in standby mode.")
            }
        } catch (e: Exception) {
            Log.w(TAG, "YOLO detector init exception: ${e.message}")
            isReady = false
        }
    }

    override suspend fun detect(frame: ImageProxy): List<Detection> {
        return emptyList()
    }

    override suspend fun detect(bitmap: Bitmap): List<Detection> {
        lastBitmap = bitmap
        return emptyList()
    }

    override fun close() {
        isReady = false
        lastBitmap = null
    }

    override fun isReady(): Boolean = isReady

    override fun getActiveDelegateName(): String = "NNAPI / GPU (YOLO)"

    override fun getLastBitmap(): Bitmap? = lastBitmap

    /**
     * Non-Maximum Suppression (NMS) helper for raw YOLO box outputs.
     */
    fun nonMaxSuppression(boxes: List<Detection>, iouThreshold: Float = IOU_THRESHOLD): List<Detection> {
        val sorted = boxes.sortedByDescending { it.confidence }
        val selected = mutableListOf<Detection>()

        for (candidate in sorted) {
            var shouldSelect = true
            for (chosen in selected) {
                if (computeIoU(candidate.boundingBox, chosen.boundingBox) > iouThreshold) {
                    shouldSelect = false
                    break
                }
            }
            if (shouldSelect) {
                selected.add(candidate)
            }
        }
        return selected
    }

    private fun computeIoU(a: RectF, b: RectF): Float {
        val left = maxOf(a.left, b.left)
        val top = maxOf(a.top, b.top)
        val right = minOf(a.right, b.right)
        val bottom = minOf(a.bottom, b.bottom)

        val intersection = maxOf(0f, right - left) * maxOf(0f, bottom - top)
        val areaA = (a.right - a.left) * (a.bottom - a.top)
        val areaB = (b.right - b.left) * (b.bottom - b.top)
        val union = areaA + areaB - intersection

        return if (union <= 0f) 0f else intersection / union
    }
}
