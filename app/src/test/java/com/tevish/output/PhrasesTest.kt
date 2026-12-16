package com.tevish.output

import com.tevish.detection.Direction
import com.tevish.distance.DistanceBucket
import org.junit.Assert.*
import org.junit.Test

class PhrasesTest {

    @Test
    fun `formats English detection correctly`() {
        val speech = Phrases.formatDetection(
            label = "person",
            direction = Direction.AHEAD,
            distance = DistanceBucket.IMMEDIATE,
            isApproaching = false,
            lang = Phrases.SupportedLanguage.ENGLISH
        )
        assertEquals("person, ahead, immediate", speech)
    }

    @Test
    fun `formats Kannada detection correctly`() {
        val speech = Phrases.formatDetection(
            label = "person",
            direction = Direction.AHEAD,
            distance = DistanceBucket.NEAR,
            isApproaching = false,
            lang = Phrases.SupportedLanguage.KANNADA
        )
        assertEquals("ವ್ಯಕ್ತಿ, ಮುಂದೆ, ಹತ್ತಿರ", speech)
    }

    @Test
    fun `formats Hindi detection correctly`() {
        val speech = Phrases.formatDetection(
            label = "car",
            direction = Direction.LEFT,
            distance = DistanceBucket.IMMEDIATE,
            isApproaching = true,
            lang = Phrases.SupportedLanguage.HINDI
        )
        assertEquals("गाड़ी, बाईं ओर, पास आ रहा है", speech)
    }

    @Test
    fun `handles unknown label by falling back cleanly`() {
        val phrase = Phrases.getObjectPhrase("umbrella", Phrases.SupportedLanguage.ENGLISH)
        assertEquals("umbrella", phrase)
    }
}
