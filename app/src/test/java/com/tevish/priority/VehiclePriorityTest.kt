package com.tevish.priority

import android.graphics.RectF
import com.tevish.camera.FrameProcessor.DetectionResult
import com.tevish.detection.Detection
import com.tevish.detection.Direction
import com.tevish.distance.DistanceBucket
import org.junit.Assert.*
import org.junit.Test

class VehiclePriorityTest {

    @Test
    fun `isVehicle returns true for known road vehicles`() {
        assertTrue(VehiclePriority.isVehicle("car"))
        assertTrue(VehiclePriority.isVehicle("bus"))
        assertTrue(VehiclePriority.isVehicle("truck"))
        assertTrue(VehiclePriority.isVehicle("motorcycle"))
        assertTrue(VehiclePriority.isVehicle("bicycle"))
    }

    @Test
    fun `isVehicle returns false for non-vehicles`() {
        assertFalse(VehiclePriority.isVehicle("person"))
        assertFalse(VehiclePriority.isVehicle("chair"))
        assertFalse(VehiclePriority.isVehicle("bottle"))
    }

    @Test
    fun `urgent warning triggers for approaching vehicle ahead`() {
        val result = DetectionResult(
            detection = Detection("car", 0.9f, RectF(0.4f, 0.2f, 0.6f, 0.8f), 1000L),
            direction = Direction.AHEAD,
            distanceBucket = DistanceBucket.IMMEDIATE
        )
        assertTrue(VehiclePriority.isUrgent(result, isApproaching = true))
    }

    @Test
    fun `urgent warning does not trigger for distant receding vehicle`() {
        val result = DetectionResult(
            detection = Detection("car", 0.9f, RectF(0.4f, 0.2f, 0.6f, 0.8f), 1000L),
            direction = Direction.FAR_LEFT,
            distanceBucket = DistanceBucket.FAR
        )
        assertFalse(VehiclePriority.isUrgent(result, isApproaching = false))
    }
}
