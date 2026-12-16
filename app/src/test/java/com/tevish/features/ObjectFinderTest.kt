package com.tevish.features

import android.graphics.RectF
import com.tevish.camera.FrameProcessor.DetectionResult
import com.tevish.detection.Detection
import com.tevish.detection.Direction
import com.tevish.distance.DistanceBucket
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class ObjectFinderTest {

    private lateinit var finder: ObjectFinder

    @Before
    fun setup() {
        finder = ObjectFinder()
    }

    @Test
    fun `finder is inactive by default`() {
        assertEquals(ObjectFinder.FindState.INACTIVE, finder.state.value)
        assertFalse(finder.isActive())
    }

    @Test
    fun `starting search updates state to SEARCHING`() {
        finder.startSearch("bottle")
        assertEquals(ObjectFinder.FindState.SEARCHING, finder.state.value)
        assertEquals("bottle", finder.targetObject.value)
        assertTrue(finder.isActive())
    }

    @Test
    fun `finding target in detections changes state to FOUND`() {
        finder.startSearch("bottle")

        val detections = listOf(
            DetectionResult(
                Detection("person", 0.9f, RectF(0f, 0f, 1f, 1f), 100L),
                Direction.AHEAD,
                DistanceBucket.NEAR
            ),
            DetectionResult(
                Detection("water bottle", 0.85f, RectF(0.2f, 0.2f, 0.4f, 0.6f), 100L),
                Direction.RIGHT,
                DistanceBucket.IMMEDIATE
            )
        )

        val found = finder.checkResults(detections)
        assertNotNull(found)
        assertEquals("water bottle", found?.detection?.label)
        assertEquals(ObjectFinder.FindState.FOUND, finder.state.value)
    }

    @Test
    fun `stopping search resets to INACTIVE`() {
        finder.startSearch("chair")
        finder.stopSearch()
        assertEquals(ObjectFinder.FindState.INACTIVE, finder.state.value)
        assertEquals("", finder.targetObject.value)
    }
}
