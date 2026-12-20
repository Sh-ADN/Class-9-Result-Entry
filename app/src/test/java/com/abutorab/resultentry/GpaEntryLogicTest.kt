package com.abutorab.resultentry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GpaEntryLogicTest {

    @Test
    fun formatGpaDigits_alwaysFormatsToThreeDigits() {
        assertEquals("", formatGpaDigits(null))
        assertEquals("489", formatGpaDigits(4.89))
        assertEquals("480", formatGpaDigits(4.8))
        assertEquals("500", formatGpaDigits(5.0))
        assertEquals("000", formatGpaDigits(0.0))
        assertEquals("305", formatGpaDigits(3.05))
    }

    @Test
    fun isGpaComplete_requiresExactlyThreeDigits() {
        assertFalse(isGpaComplete(""))
        assertFalse(isGpaComplete("4"))
        assertFalse(isGpaComplete("46"))
        assertFalse(isGpaComplete("4 9"))
        assertFalse(isGpaComplete(" 89"))
        assertFalse(isGpaComplete("4890"))
        assertTrue(isGpaComplete("480"))
        assertTrue(isGpaComplete("489"))
        assertTrue(isGpaComplete("500"))
    }

    @Test
    fun parseCompleteGpa_returnsExactValueOnlyForThreeDigits() {
        assertNull(parseCompleteGpa(""))
        assertNull(parseCompleteGpa("4"))
        assertNull(parseCompleteGpa("46"))
        assertNull(parseCompleteGpa("4 9"))
        assertEquals(4.89, parseCompleteGpa("489")!!, 0.0001)
        assertEquals(4.80, parseCompleteGpa("480")!!, 0.0001)
        assertEquals(5.00, parseCompleteGpa("500")!!, 0.0001)
        assertEquals(0.00, parseCompleteGpa("000")!!, 0.0001)
    }

    @Test
    fun isGpaDigitsInvalid_allowsIncompleteInRangeAndRejectsOutOfRange() {
        assertFalse(isGpaDigitsInvalid(""))
        assertFalse(isGpaDigitsInvalid("4"))
        assertFalse(isGpaDigitsInvalid("46"))
        assertFalse(isGpaDigitsInvalid("480"))
        assertFalse(isGpaDigitsInvalid("489"))
        assertFalse(isGpaDigitsInvalid("5"))
        assertFalse(isGpaDigitsInvalid("50"))
        assertFalse(isGpaDigitsInvalid("500"))
        assertTrue(isGpaDigitsInvalid("51"))
        assertTrue(isGpaDigitsInvalid("501"))
        assertTrue(isGpaDigitsInvalid("6"))
    }
}
