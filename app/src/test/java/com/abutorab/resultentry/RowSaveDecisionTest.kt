package com.abutorab.resultentry

import com.abutorab.resultentry.data.Entry
import com.abutorab.resultentry.data.SyncState
import com.abutorab.resultentry.ui.RowSaveDecision
import com.abutorab.resultentry.ui.RowSaveInvalidReason
import com.abutorab.resultentry.ui.decideRowSave
import com.abutorab.resultentry.ui.isGpaDigitsInvalidForSave
import com.abutorab.resultentry.ui.isMarksInputInvalid
import com.abutorab.resultentry.ui.parseValidMarks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RowSaveDecisionTest {

    private fun savedEntry(
        marks: Int = 750,
        failed: Int = 0,
        gpa: Double? = 4.5
    ) = Entry(
        roll = 1,
        section = "A",
        totalMarks = marks,
        failedCount = failed,
        gpa = gpa,
        syncState = SyncState.SYNCED,
        localUpdatedAt = 100L
    )

    @Test
    fun marksValidation_supportsBoundsAndBengaliDigits() {
        assertEquals(0, parseValidMarks("0"))
        assertEquals(1150, parseValidMarks("1150"))
        assertEquals(789, parseValidMarks("৭৮৯"))
        assertNull(parseValidMarks(""))
        assertNull(parseValidMarks("-1"))
        assertNull(parseValidMarks("1151"))

        assertFalse(isMarksInputInvalid(""))
        assertFalse(isMarksInputInvalid("750"))
        assertTrue(isMarksInputInvalid("1151"))
        assertTrue(isMarksInputInvalid("abc"))
    }

    @Test
    fun gpaValidation_rejectsZeroAndAboveFive() {
        assertFalse(isGpaDigitsInvalidForSave(""))
        assertFalse(isGpaDigitsInvalidForSave("489"))
        assertFalse(isGpaDigitsInvalidForSave("৪৮৯"))
        assertFalse(isGpaDigitsInvalidForSave("500"))
        assertFalse(isGpaDigitsInvalidForSave("100"))
        assertTrue(isGpaDigitsInvalidForSave("0"))
        assertTrue(isGpaDigitsInvalidForSave("050"))
        assertTrue(isGpaDigitsInvalidForSave("০৫০"))
        assertTrue(isGpaDigitsInvalidForSave("501"))
        assertTrue(isGpaDigitsInvalidForSave("600"))
    }

    @Test
    fun decideRowSave_returnsReadyForValidPassAndFailEntries() {
        val pass = decideRowSave(null, "৭৫০", 0, "৪৮৯")
        assertEquals(RowSaveDecision.Ready(750, 0, 4.89), pass)

        val fail = decideRowSave(null, "500", 2, "489")
        assertEquals(RowSaveDecision.Ready(500, 2, null), fail)
    }

    @Test
    fun decideRowSave_returnsExactInvalidReason() {
        assertEquals(
            RowSaveDecision.Invalid(RowSaveInvalidReason.INVALID_MARKS),
            decideRowSave(null, "", 0, "450")
        )
        assertEquals(
            RowSaveDecision.Invalid(RowSaveInvalidReason.INVALID_MARKS),
            decideRowSave(null, "1200", 0, "450")
        )
        assertEquals(
            RowSaveDecision.Invalid(RowSaveInvalidReason.MISSING_FAILED_COUNT),
            decideRowSave(null, "700", null, "450")
        )
        assertEquals(
            RowSaveDecision.Invalid(RowSaveInvalidReason.INVALID_GPA),
            decideRowSave(null, "700", 0, "050")
        )
        assertEquals(
            RowSaveDecision.Invalid(RowSaveInvalidReason.INVALID_GPA),
            decideRowSave(null, "700", 0, "510")
        )
        assertEquals(
            RowSaveDecision.Invalid(RowSaveInvalidReason.INCOMPLETE_GPA),
            decideRowSave(null, "700", 0, "45")
        )
    }

    @Test
    fun decideRowSave_flagsRiskyChangesAndSuspiciousCombinations() {
        val bigFailedJump = decideRowSave(savedEntry(marks = 750, failed = 0, gpa = 4.5), "700", 8, "")
        assertTrue(bigFailedJump is RowSaveDecision.Risky)
        bigFailedJump as RowSaveDecision.Risky
        assertEquals(700, bigFailedJump.totalMarks)
        assertEquals(8, bigFailedJump.failedCount)
        assertNull(bigFailedJump.gpa)
        assertTrue(bigFailedJump.reasons.isNotEmpty())

        val bigMarksJump = decideRowSave(savedEntry(marks = 750, failed = 0, gpa = 4.5), "900", 0, "500")
        assertTrue(bigMarksJump is RowSaveDecision.Risky)

        val lowMarksPass = decideRowSave(null, "329", 0, "300")
        assertTrue(lowMarksPass is RowSaveDecision.Risky)

        val highMarksManyFails = decideRowSave(null, "600", 5, "")
        assertTrue(highMarksManyFails is RowSaveDecision.Risky)
    }
}
