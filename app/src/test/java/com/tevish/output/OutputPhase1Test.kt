package com.tevish.output

import com.tevish.detection.Direction
import com.tevish.distance.DistanceBucket
import org.junit.Assert.*
import org.junit.Test

/**
 * Phase 1 TTS, Audio Coordination, and Phrase Multilingual Tests.
 */
class OutputPhase1Test {

    @Test
    fun `tts priority tiers are ordered correctly`() {
        val priorities = TtsEngine.TtsPriority.values()
        assertEquals(4, priorities.size)
        assertTrue(TtsEngine.TtsPriority.IMMEDIATE < TtsEngine.TtsPriority.HIGH)
        assertTrue(TtsEngine.TtsPriority.HIGH < TtsEngine.TtsPriority.NORMAL)
        assertTrue(TtsEngine.TtsPriority.NORMAL < TtsEngine.TtsPriority.LOW)
    }

    @Test
    fun `multilingual phrase support includes English Kannada and Hindi`() {
        val languages = Phrases.SupportedLanguage.values()
        val codes = languages.map { it.code }.toSet()
        assertTrue("Must support English (en)", codes.contains("en"))
        assertTrue("Must support Kannada (kn)", codes.contains("kn"))
        assertTrue("Must support Hindi (hi)", codes.contains("hi"))
    }

    @Test
    fun `localized phrases exist for core directions across all languages`() {
        for (lang in Phrases.SupportedLanguage.values()) {
            for (dir in Direction.values()) {
                val phrase = Phrases.getDirection(dir, lang)
                assertNotNull("Direction $dir should be localized for ${lang.displayName}", phrase)
                assertTrue(phrase.isNotEmpty())
            }
        }
    }

    @Test
    fun `localized phrases exist for distance buckets across all languages`() {
        for (lang in Phrases.SupportedLanguage.values()) {
            for (bucket in DistanceBucket.values()) {
                val phrase = Phrases.getDistance(bucket, lang)
                assertNotNull("Bucket $bucket should be localized for ${lang.displayName}", phrase)
                assertTrue(phrase.isNotEmpty())
            }
        }
    }

    @Test
    fun `localized phrases exist for core navigation objects across all languages`() {
        val objects = listOf("person", "car", "bicycle", "chair", "door")
        for (lang in Phrases.SupportedLanguage.values()) {
            for (obj in objects) {
                val phrase = Phrases.getObject(obj, lang)
                assertNotNull("Object $obj should be localized for ${lang.displayName}", phrase)
                assertTrue(phrase.isNotEmpty())
            }
        }
    }
}
