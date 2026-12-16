package com.tevish.distance

/**
 * Calibration and reference height table for distance estimation.
 *
 * Each supported class defines:
 *   - [referenceHeightMeters]: Real-world metric height
 *   - [calibrationFactor]: Camera / model scaling correction multiplier
 *   - [minValidBboxHeight]: Minimum normalized bounding box height to be considered valid
 */
data class ObjectCalibration(
    val label: String,
    val referenceHeightMeters: Float,
    val calibrationFactor: Float = 1.0f,
    val minValidBboxHeight: Float = 0.02f
)

object HeightTable {

    private val calibrations = mutableMapOf(
        // People
        "person" to ObjectCalibration("person", 1.70f, 1.0f, 0.03f),

        // Vehicles
        "car" to ObjectCalibration("car", 1.50f, 1.0f, 0.02f),
        "bus" to ObjectCalibration("bus", 3.00f, 1.0f, 0.02f),
        "truck" to ObjectCalibration("truck", 3.20f, 1.0f, 0.02f),
        "motorcycle" to ObjectCalibration("motorcycle", 1.10f, 1.0f, 0.02f),
        "bicycle" to ObjectCalibration("bicycle", 1.10f, 1.0f, 0.02f),

        // Furniture
        "chair" to ObjectCalibration("chair", 0.90f, 1.0f, 0.02f),
        "couch" to ObjectCalibration("couch", 0.85f, 1.0f, 0.02f),
        "bed" to ObjectCalibration("bed", 0.60f, 1.0f, 0.02f),
        "dining table" to ObjectCalibration("dining table", 0.75f, 1.0f, 0.02f),
        "bench" to ObjectCalibration("bench", 0.45f, 1.0f, 0.02f),
        "toilet" to ObjectCalibration("toilet", 0.40f, 1.0f, 0.02f),

        // Everyday Objects
        "bottle" to ObjectCalibration("bottle", 0.25f, 1.0f, 0.02f),
        "cup" to ObjectCalibration("cup", 0.12f, 1.0f, 0.015f),
        "laptop" to ObjectCalibration("laptop", 0.25f, 1.0f, 0.02f),
        "cell phone" to ObjectCalibration("cell phone", 0.15f, 1.0f, 0.015f),
        "backpack" to ObjectCalibration("backpack", 0.50f, 1.0f, 0.02f),
        "suitcase" to ObjectCalibration("suitcase", 0.60f, 1.0f, 0.02f),

        // Architectural / Street
        "door" to ObjectCalibration("door", 2.00f, 1.0f, 0.03f),
        "stairs" to ObjectCalibration("stairs", 0.80f, 1.0f, 0.03f),
        "traffic light" to ObjectCalibration("traffic light", 0.90f, 1.0f, 0.02f),
        "stop sign" to ObjectCalibration("stop sign", 0.75f, 1.0f, 0.02f),
        "pole" to ObjectCalibration("pole", 2.50f, 1.0f, 0.03f),
        "fire hydrant" to ObjectCalibration("fire hydrant", 0.60f, 1.0f, 0.02f),
        "obstacle" to ObjectCalibration("obstacle", 0.70f, 1.0f, 0.03f)
    )

    private val DEFAULT_CALIBRATION = ObjectCalibration("default", 0.50f, 1.0f, 0.02f)

    /**
     * Retrieve calibration profile for a given label.
     */
    fun getCalibration(label: String): ObjectCalibration {
        return calibrations[label.lowercase()] ?: DEFAULT_CALIBRATION
    }

    /**
     * Get reference height for backward compatibility.
     */
    fun getHeight(label: String): Float {
        return getCalibration(label).referenceHeightMeters
    }

    /**
     * Check if a known calibration entry exists for this label.
     */
    fun hasHeight(label: String): Boolean {
        return calibrations.containsKey(label.lowercase())
    }

    /**
     * Allows runtime update or user calibration.
     */
    fun setCalibration(calibration: ObjectCalibration) {
        calibrations[calibration.label.lowercase()] = calibration
    }
}
