package com.tevish.priority

import android.graphics.RectF
import com.tevish.camera.FrameProcessor.DetectionResult
import com.tevish.detection.Detection
import com.tevish.detection.Direction
import com.tevish.distance.DistanceBucket
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class PriorityEngineTest {

    private lateinit var cooldownTracker: CooldownTracker
    private lateinit var approachTracker: ApproachTracker
    private lateinit var priorityEngine: PriorityEngine

    @Before
    fun setup() {
        cooldownTracker = CooldownTracker(cooldownMs = 4000L)
        approachTracker = ApproachTracker()
        priorityEngine = PriorityEngine(cooldownTracker, approachTracker)
    }

    private fun createResult(
        label: String,
        confidence: Float,
        centerX: Float,
        boxHeight: Float,
        direction: Direction,
        distanceBucket: DistanceBucket
    ): DetectionResult {
        val left = (centerX - 0.1f).coerceAtLeast(0f)
        val right = (centerX + 0.1f).coerceAtMost(1f)
        val bbox = RectF(left, 0.2f, right, 0.2f + boxHeight)

        return DetectionResult(
            detection = Detection(label, confidence, bbox, System.currentTimeMillis()),
            direction = direction,
            distanceBucket = distanceBucket
        )
    }

    @Test
    fun `empty input returns empty list`() {
        val results = priorityEngine.process(emptyList())
        assertTrue(results.isEmpty())
    }

    @Test
    fun `max announcements capped at 2`() {
        val detections = listOf(
            createResult("person", 0.9f, 0.5f, 0.6f, Direction.AHEAD, DistanceBucket.NEAR),
            createResult("chair", 0.8f, 0.4f, 0.4f, Direction.AHEAD, DistanceBucket.MID),
            createResult("bottle", 0.7f, 0.5f, 0.1f, Direction.AHEAD, DistanceBucket.FAR),
            createResult("dog", 0.85f, 0.6f, 0.3f, Direction.AHEAD, DistanceBucket.NEAR)
        )

        val announcements = priorityEngine.process(detections)
        assertTrue(announcements.size <= 2)
    }

    @Test
    fun `closer obstacle has higher priority than far obstacle`() {
        val nearObj = createResult("chair", 0.8f, 0.5f, 0.4f, Direction.AHEAD, DistanceBucket.NEAR)
        val immediateObj = createResult("person", 0.8f, 0.5f, 0.8f, Direction.AHEAD, DistanceBucket.IMMEDIATE)

        val announcements = priorityEngine.process(listOf(nearObj, immediateObj))
        assertEquals("person", announcements.first().result.detection.label)
        assertEquals(DistanceBucket.IMMEDIATE, announcements.first().result.distanceBucket)
    }

    @Test
    fun `approaching vehicle receives urgent score boost`() {
        val carResult = createResult("car", 0.9f, 0.5f, 0.5f, Direction.AHEAD, DistanceBucket.NEAR)
        val personResult = createResult("person", 0.9f, 0.5f, 0.3f, Direction.AHEAD, DistanceBucket.MID)

        val announcements = priorityEngine.process(listOf(personResult, carResult))
        assertEquals("car", announcements.first().result.detection.label)
    }
}
