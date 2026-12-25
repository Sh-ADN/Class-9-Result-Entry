package com.abutorab.resultentry

import com.abutorab.resultentry.data.Entry
import com.abutorab.resultentry.data.SyncState
import com.abutorab.resultentry.ui.PendingRowDraft
import com.abutorab.resultentry.ui.decodeRowDrafts
import com.abutorab.resultentry.ui.encodeRowDrafts
import com.abutorab.resultentry.ui.evaluateEntrySaveRisk
import com.abutorab.resultentry.ui.isRowDraftIncomplete
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GpaEntryLogicTest {

    @Test
    fun formatGpaDigits_alwaysFormatsValidGpaAndNeverPrefillsZero() {
        assertEquals("", formatGpaDigits(null))
        assertEquals("", formatGpaDigits(0.0))
        assertEquals("489", formatGpaDigits(4.89))
        assertEquals("480", formatGpaDigits(4.8))
        assertEquals("500", formatGpaDigits(5.0))
        assertEquals("305", formatGpaDigits(3.05))
    }

    @Test
    fun isGpaComplete_requiresExactlyThreeDigitsAndSupportsBengali() {
        assertFalse(isGpaComplete(""))
        assertFalse(isGpaComplete("4"))
        assertFalse(isGpaComplete("46"))
        assertFalse(isGpaComplete("4 9"))
        assertFalse(isGpaComplete(" 89"))
        assertFalse(isGpaComplete("4890"))
        assertTrue(isGpaComplete("480"))
        assertTrue(isGpaComplete("489"))
        assertTrue(isGpaComplete("৪৮৯"))
        assertTrue(isGpaComplete("500"))
    }

    @Test
    fun parseCompleteGpa_returnsExactValueForEnglishAndBengaliDigits() {
        assertNull(parseCompleteGpa(""))
        assertNull(parseCompleteGpa("4"))
        assertNull(parseCompleteGpa("46"))
        assertNull(parseCompleteGpa("4 9"))
        assertEquals(4.89, parseCompleteGpa("489")!!, 0.0001)
        assertEquals(4.89, parseCompleteGpa("৪৮৯")!!, 0.0001)
        assertEquals(4.80, parseCompleteGpa("480")!!, 0.0001)
        assertEquals(5.00, parseCompleteGpa("500")!!, 0.0001)
        assertEquals(0.50, parseCompleteGpa("050")!!, 0.0001)
    }

    @Test
    fun isGpaDigitsInvalid_rejectsZeroPrefixAndOutOfRange() {
        assertFalse(isGpaDigitsInvalid(""))
        assertFalse(isGpaDigitsInvalid("4"))
        assertFalse(isGpaDigitsInvalid("46"))
        assertFalse(isGpaDigitsInvalid("480"))
        assertFalse(isGpaDigitsInvalid("489"))
        assertFalse(isGpaDigitsInvalid("৪৮৯"))
        assertFalse(isGpaDigitsInvalid("100"))
        assertFalse(isGpaDigitsInvalid("5"))
        assertFalse(isGpaDigitsInvalid("50"))
        assertFalse(isGpaDigitsInvalid("500"))
        assertTrue(isGpaDigitsInvalid("0"))
        assertTrue(isGpaDigitsInvalid("05"))
        assertTrue(isGpaDigitsInvalid("050"))
        assertTrue(isGpaDigitsInvalid("০৫০"))
        assertTrue(isGpaDigitsInvalid("000"))
        assertTrue(isGpaDigitsInvalid("51"))
        assertTrue(isGpaDigitsInvalid("501"))
        assertTrue(isGpaDigitsInvalid("6"))
    }

    @Test
    fun evaluateEntrySaveRisk_detectsAllRiskyThresholds() {
        val savedPass = Entry(1, "A", 800, 0, 4.5, SyncState.SYNCED, 100L)
        assertFalse(evaluateEntrySaveRisk(savedPass, 750, 1).isRisky)
        assertTrue(evaluateEntrySaveRisk(savedPass, 800, 3).isRisky) // failed delta == 3
        assertTrue(evaluateEntrySaveRisk(savedPass, 650, 0).isRisky) // marks delta == 150
        assertTrue(evaluateEntrySaveRisk(savedPass, 800, 8).isRisky) // failed 0 -> 8
        assertTrue(evaluateEntrySaveRisk(null, 329, 0).isRisky)      // pass with marks < 330
        assertFalse(evaluateEntrySaveRisk(null, 330, 0).isRisky)
        assertTrue(evaluateEntrySaveRisk(null, 600, 5).isRisky)      // 5+ failed with marks >= 600
        assertFalse(evaluateEntrySaveRisk(null, 599, 5).isRisky)
    }

    @Test
    fun draftPersistenceAndIncompleteDetection_workRoundTrip() {
        assertFalse(isRowDraftIncomplete(PendingRowDraft("", null, "")))
        assertTrue(isRowDraftIncomplete(PendingRowDraft("750", null, "")))
        assertTrue(isRowDraftIncomplete(PendingRowDraft("৭৫০", null, "")))
        assertTrue(isRowDraftIncomplete(PendingRowDraft("800", 0, "46")))
        assertTrue(isRowDraftIncomplete(PendingRowDraft("800", 0, "050")))
        assertFalse(isRowDraftIncomplete(PendingRowDraft("800", 0, "৪৮৯")))
        assertFalse(isRowDraftIncomplete(PendingRowDraft("500", 2, "")))

        val drafts = mapOf(
            "A_12" to PendingRowDraft("750", null, ""),
            "B_5" to PendingRowDraft("820", 0, "48")
        )
        assertEquals(drafts, decodeRowDrafts(encodeRowDrafts(drafts)))
    }
}
