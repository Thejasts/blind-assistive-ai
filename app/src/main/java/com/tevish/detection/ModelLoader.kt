package com.tevish.detection

import android.content.Context
import android.util.Log
import java.io.File
import java.io.FileOutputStream

/**
 * Loads TFLite model files from the assets directory.
 *
 * The model file must be placed at:
 *   app/src/main/assets/efficientdet_lite0.tflite
 *
 * ModelLoader copies the model from assets to internal storage on first use,
 * which is required by some TFLite APIs that need a file path.
 */
object ModelLoader {

    private const val TAG = "ModelLoader"
    const val EFFICIENTDET_FILENAME = "efficientdet_lite0.tflite"
    const val YOLO_FILENAME = "yolov8n.tflite"
    const val YOLO_ALT_FILENAME = "yolo.tflite"
    var MODEL_FILENAME = EFFICIENTDET_FILENAME

    /**
     * Determines whether YOLO or EfficientDet should be loaded.
     * If yolov8n.tflite or yolo.tflite is placed in assets, TEVISH prioritizes YOLO.
     */
    fun resolveActiveModel(context: Context): String {
        return when {
            isAssetAvailable(context, YOLO_FILENAME) -> {
                Log.i(TAG, "YOLO model detected ($YOLO_FILENAME). Activating YOLO object detection.")
                YOLO_FILENAME
            }
            isAssetAvailable(context, YOLO_ALT_FILENAME) -> {
                Log.i(TAG, "YOLO model detected ($YOLO_ALT_FILENAME). Activating YOLO object detection.")
                YOLO_ALT_FILENAME
            }
            else -> {
                Log.i(TAG, "Using default mobile perception model: $EFFICIENTDET_FILENAME")
                EFFICIENTDET_FILENAME
            }
        }.also { MODEL_FILENAME = it }
    }

    /**
     * Check if a specific asset file exists.
     */
    fun isAssetAvailable(context: Context, filename: String): Boolean {
        return try {
            context.assets.open(filename).use { it.available() > 0 }
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Get the model file path, copying from assets if needed.
     *
     * @param context Application context
     * @param filename Model asset filename
     * @return File path to the model, or null if loading failed
     */
    fun getModelFile(context: Context, filename: String = MODEL_FILENAME): File? {
        return try {
            val modelFile = File(context.filesDir, filename)

            if (!modelFile.exists()) {
                Log.i(TAG, "Copying model $filename from assets to internal storage...")
                context.assets.open(filename).use { input ->
                    FileOutputStream(modelFile).use { output ->
                        input.copyTo(output)
                    }
                }
                Log.i(TAG, "Model copied successfully: ${modelFile.length()} bytes")
            }

            modelFile
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load model $filename: ${e.message}", e)
            null
        }
    }

    /**
     * Check if the active model file exists in assets.
     *
     * @param context Application context
     * @param filename Model asset filename to check
     * @return true if the model file is available
     */
    fun isModelAvailable(context: Context, filename: String = MODEL_FILENAME): Boolean {
        return isAssetAvailable(context, filename)
    }

    /**
     * Loads a TFLite model file directly from assets into a mapped ByteBuffer.
     */
    fun loadModelFile(context: Context, filename: String): java.nio.ByteBuffer {
        val fileDescriptor = context.assets.openFd(filename)
        val inputStream = java.io.FileInputStream(fileDescriptor.fileDescriptor)
        val fileChannel = inputStream.channel
        val startOffset = fileDescriptor.startOffset
        val declaredLength = fileDescriptor.declaredLength
        return fileChannel.map(java.nio.channels.FileChannel.MapMode.READ_ONLY, startOffset, declaredLength)
    }
}
