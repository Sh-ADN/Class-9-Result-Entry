package com.abutorab.resultentry.ui

import com.abutorab.resultentry.data.Entry

internal enum class RowSaveInvalidReason {
    INVALID_MARKS,
    MISSING_FAILED_COUNT,
    INVALID_GPA,
    INCOMPLETE_GPA
}

internal sealed class RowSaveDecision {
    data class Ready(
        val totalMarks: Int,
        val failedCount: Int,
        val gpa: Double?
    ) : RowSaveDecision()

    data class Risky(
        val totalMarks: Int,
        val failedCount: Int,
        val gpa: Double?,
        val reasons: List<String>
    ) : RowSaveDecision()

    data class Invalid(
        val reason: RowSaveInvalidReason
    ) : RowSaveDecision()
}

internal fun parseValidMarks(totalMarks: String): Int? {
    val tm = totalMarks.toAsciiDigits().toIntOrNull() ?: return null
    return tm.takeIf { it in EntrySafetyThresholds.MIN_MARKS..EntrySafetyThresholds.MAX_MARKS }
}

internal fun isMarksInputInvalid(totalMarks: String): Boolean =
    totalMarks.isNotEmpty() && parseValidMarks(totalMarks) == null

internal fun isGpaDigitsInvalidForSave(digits: String): Boolean {
    val normalized = digits.toAsciiDigits()
    if (normalized.isEmpty()) return false
    val firstDigit = normalized.getOrNull(0)?.takeIf { it in '0'..'9' }?.digitToIntOrNull()
    if (firstDigit != null && (firstDigit == 0 || firstDigit > 5)) return true
    if (firstDigit == 5) {
        val d1 = normalized.getOrNull(1)?.takeIf { it in '0'..'9' }?.digitToIntOrNull()
        val d2 = normalized.getOrNull(2)?.takeIf { it in '0'..'9' }?.digitToIntOrNull()
        if ((d1 != null && d1 > 0) || (d2 != null && d2 > 0)) return true
    }
    if (normalized.length == 3 && normalized.all { it in '0'..'9' }) {
        val gpa = "${normalized[0]}.${normalized.substring(1, 3)}".toDoubleOrNull() ?: return true
        return gpa !in EntrySafetyThresholds.MIN_GPA..EntrySafetyThresholds.MAX_GPA
    }
    return false
}

internal fun decideRowSave(
    existingEntry: Entry?,
    totalMarks: String,
    failedCount: Int?,
    gpaDigits: String
): RowSaveDecision {
    val tm = parseValidMarks(totalMarks)
        ?: return RowSaveDecision.Invalid(RowSaveInvalidReason.INVALID_MARKS)

    val fc = failedCount
        ?: return RowSaveDecision.Invalid(RowSaveInvalidReason.MISSING_FAILED_COUNT)

    val resolvedGpa: Double? = if (fc > 0) {
        null
    } else {
        val normalized = gpaDigits.toAsciiDigits()
        if (isGpaDigitsInvalidForSave(normalized)) {
            return RowSaveDecision.Invalid(RowSaveInvalidReason.INVALID_GPA)
        }
        if (normalized.length != 3 || !normalized.all { it in '0'..'9' }) {
            return RowSaveDecision.Invalid(RowSaveInvalidReason.INCOMPLETE_GPA)
        }
        val parsed = "${normalized[0]}.${normalized.substring(1, 3)}".toDoubleOrNull()
        if (parsed == null || parsed !in EntrySafetyThresholds.MIN_GPA..EntrySafetyThresholds.MAX_GPA) {
            return RowSaveDecision.Invalid(RowSaveInvalidReason.INVALID_GPA)
        }
        parsed
    }

    val riskCheck = evaluateEntrySaveRisk(existingEntry, tm, fc)
    return if (riskCheck.isRisky) {
        RowSaveDecision.Risky(tm, fc, resolvedGpa, riskCheck.reasons)
    } else {
        RowSaveDecision.Ready(tm, fc, resolvedGpa)
    }
}
