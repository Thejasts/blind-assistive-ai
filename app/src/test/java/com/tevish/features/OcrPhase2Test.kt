package com.tevish.features

import org.junit.Assert.*
import org.junit.Test

/**
 * Phase 2 Unit Tests for Intelligent OCR (Feature 7).
 * Tests text cleaning, unit expansions (medical, transit, room numbers),
 * truncation limits, and image quality assessment strings.
 */
class OcrPhase2Test {

    private val reader = OcrReader()

    @Test
    fun `cleanAndExpandText converts medicine dosage and units to natural speech`() {
        val input = "PARACETAMOL 500 MG, 1 TAB TWICE DAILY"
        val cleaned = reader.cleanAndExpandText(input)
        assertTrue(cleaned.contains("500 milligrams"))
        assertTrue(cleaned.contains("1 tablet"))
    }

    @Test
    fun `cleanAndExpandText expands liquid medicine millilitres and prescription symbols`() {
        val input = "RX COUGH SYRUP 100 ML"
        val cleaned = reader.cleanAndExpandText(input)
        assertTrue(cleaned.contains("Prescription"))
        assertTrue(cleaned.contains("100 milliliters"))
    }

    @Test
    fun `cleanAndExpandText formats room numbers naturally`() {
        val input1 = "Dr. Rao - RM 305"
        val cleaned1 = reader.cleanAndExpandText(input1)
        assertTrue(cleaned1.contains("Room 305"))

        val input2 = "MEETING ROOM RM. 12"
        val cleaned2 = reader.cleanAndExpandText(input2)
        assertTrue(cleaned2.contains("Room 12"))
    }

    @Test
    fun `cleanAndExpandText formats transit and bus routes`() {
        val input = "BMTC BUS NO. 500D TO ELECTRONIC CITY"
        val cleaned = reader.cleanAndExpandText(input)
        assertTrue(cleaned.contains("Number 500D"))
    }

    @Test
    fun `cleanAndExpandText strips noisy OCR artifact symbols and excessive spaces`() {
        val input = "[~SPECIAL MENU~] >> COFFEE...  TEA ^50"
        val cleaned = reader.cleanAndExpandText(input)
        assertFalse(cleaned.contains("~"))
        assertFalse(cleaned.contains("["))
        assertFalse(cleaned.contains("]"))
        assertFalse(cleaned.contains("^"))
        assertFalse(cleaned.contains("..."))
        assertEquals("SPECIAL MENU COFFEE. TEA 50", cleaned)
    }

    @Test
    fun `quality issue advice texts match user guidelines`() {
        assertEquals("Move to better light.", OcrReader.QualityIssue.TOO_DARK.advice)
        assertEquals("Too bright, move away from direct light.", OcrReader.QualityIssue.TOO_BRIGHT.advice)
        assertEquals("Hold steady.", OcrReader.QualityIssue.TOO_BLURRY.advice)
        assertEquals("Move closer.", OcrReader.QualityIssue.TOO_FAR.advice)
        assertEquals("", OcrReader.QualityIssue.NONE.advice)
    }

    @Test
    fun `ocr modes support quick read, full read, and continuous text`() {
        reader.currentMode = OcrReader.OcrMode.QUICK_READ
        assertEquals(OcrReader.OcrMode.QUICK_READ, reader.currentMode)

        reader.currentMode = OcrReader.OcrMode.FULL_READ
        assertEquals(OcrReader.OcrMode.FULL_READ, reader.currentMode)

        reader.currentMode = OcrReader.OcrMode.CONTINUOUS_TEXT
        assertEquals(OcrReader.OcrMode.CONTINUOUS_TEXT, reader.currentMode)
    }
}
