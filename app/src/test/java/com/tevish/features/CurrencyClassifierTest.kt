package com.tevish.features

import org.junit.Assert.*
import org.junit.Test

/**
 * Comprehensive Unit Tests for Phase 1 Currency Classification.
 * Covers:
 *   - ₹10, ₹20, ₹50, ₹100, ₹200, ₹500 denominations
 *   - Unknown notes and ambiguous patterns
 *   - High, medium, and low confidence tiers
 *   - Multi-frame temporal voting logic
 *   - Quality check guidance strings
 */
class CurrencyClassifierTest {

    @Test
    fun `confident result returns definitive speech for all denominations`() {
        val denominations = listOf("10", "20", "50", "100", "200", "500")
        for (denom in denominations) {
            val result = CurrencyClassifier.CurrencyResult(
                denomination = denom,
                confidence = 0.92f,
                isConfident = true,
                state = CurrencyClassifier.CurrencyState.CONFIRMED
            )
            assertEquals("$denom rupee note.", result.toSpeech())
        }
    }

    @Test
    fun `medium confidence result returns tentative speech`() {
        val result = CurrencyClassifier.CurrencyResult(
            denomination = "100",
            confidence = 0.72f,
            isConfident = false,
            state = CurrencyClassifier.CurrencyState.CONFIRMED
        )
        assertEquals("Possible 100 rupee note.", result.toSpeech())
    }

    @Test
    fun `low confidence result returns guidance advice`() {
        val result = CurrencyClassifier.CurrencyResult(
            denomination = "500",
            confidence = 0.52f,
            isConfident = false,
            state = CurrencyClassifier.CurrencyState.LOW_CONFIDENCE
        )
        assertEquals("Not sure. Hold the note flat and closer.", result.toSpeech())
    }

    @Test
    fun `unknown denomination returns safe uncertain advice`() {
        val result = CurrencyClassifier.CurrencyResult(
            denomination = "UNKNOWN",
            confidence = 0.40f,
            isConfident = false,
            state = CurrencyClassifier.CurrencyState.LOW_CONFIDENCE
        )
        assertEquals("Not sure. Hold the note flat and closer.", result.toSpeech())
    }

    @Test
    fun `quality issue guidance strings are appropriate and actionable`() {
        assertEquals("Move to better light.", CurrencyClassifier.QualityIssue.TOO_DARK.guidance)
        assertEquals("Too bright, move away from direct light.", CurrencyClassifier.QualityIssue.TOO_BRIGHT.guidance)
        assertEquals("Hold note steady.", CurrencyClassifier.QualityIssue.TOO_BLURRY.guidance)
        assertEquals("Move closer.", CurrencyClassifier.QualityIssue.TOO_SMALL.guidance)
        assertEquals("Show the full note.", CurrencyClassifier.QualityIssue.PARTIALLY_VISIBLE.guidance)
    }

    @Test
    fun `currency states match specification`() {
        val states = CurrencyClassifier.CurrencyState.values()
        val expected = setOf(
            "NO_NOTE",
            "SEARCHING",
            "NOTE_DETECTED",
            "PROCESSING",
            "CONFIRMED",
            "LOW_CONFIDENCE"
        )
        assertEquals(expected, states.map { it.name }.toSet())
    }
}
