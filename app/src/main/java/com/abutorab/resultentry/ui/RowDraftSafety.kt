package com.abutorab.resultentry.ui

import com.abutorab.resultentry.data.Entry
import kotlin.math.abs

/**
 * Single source of truth for marks/GPA validation and risky-save confirmation thresholds.
 * Adjust any constant here to tune entry safety warnings without touching UI logic.
 */
internal object EntrySafetyThresholds {
    const val MIN_MARKS = 0
    const val MAX_MARKS = 1150
    const val MIN_GPA = 1.0
    const val MAX_GPA = 5.0

    // Already-saved entry delta thresholds
    const val RISKY_FAILED_DELTA = 3
    const val RISKY_MARKS_DELTA = 150

    // Suspicious absolute combinations (for both new and already-saved entries)
    const val LOW_MARKS_FOR_PASS = 330
    const val MANY_FAILS_THRESHOLD = 5
    const val HIGH_MARKS_FOR_MANY_FAILS = 600
}

internal data class PendingRowDraft(
    val totalMarks: String,
    val failedCount: Int?,
    val gpaDigits: String
)

internal data class EntryRiskCheck(
    val reasons: List<String>
) {
    val isRisky: Boolean
        get() = reasons.isNotEmpty()
}

internal fun draftKey(section: String, roll: Int): String = "${section.trim().uppercase()}_$roll"

internal fun evaluateEntrySaveRisk(
    existingEntry: Entry?,
    newTotalMarks: Int,
    newFailedCount: Int
): EntryRiskCheck {
    val reasons = mutableListOf<String>()

    if (existingEntry != null) {
        val failedDelta = abs(newFailedCount - existingEntry.failedCount)
        if (failedDelta >= EntrySafetyThresholds.RISKY_FAILED_DELTA) {
            reasons.add("ফেল বিষয় ${existingEntry.failedCount} → $newFailedCount (পরিবর্তন $failedDelta)")
        }
        val marksDelta = abs(newTotalMarks - existingEntry.totalMarks)
        if (marksDelta >= EntrySafetyThresholds.RISKY_MARKS_DELTA) {
            reasons.add("মোট নম্বর ${existingEntry.totalMarks} → $newTotalMarks (পরিবর্তন $marksDelta)")
        }
    }

    if (newFailedCount == 0 && newTotalMarks < EntrySafetyThresholds.LOW_MARKS_FOR_PASS) {
        reasons.add("০ ফেল কিন্তু মোট নম্বর ${EntrySafetyThresholds.LOW_MARKS_FOR_PASS} এর নিচে ($newTotalMarks)")
    }
    if (newFailedCount >= EntrySafetyThresholds.MANY_FAILS_THRESHOLD &&
        newTotalMarks >= EntrySafetyThresholds.HIGH_MARKS_FOR_MANY_FAILS
    ) {
        reasons.add("$newFailedCount ফেল কিন্তু মোট নম্বর ${EntrySafetyThresholds.HIGH_MARKS_FOR_MANY_FAILS} বা বেশি ($newTotalMarks)")
    }

    return EntryRiskCheck(reasons)
}

internal fun isRowDraftIncomplete(draft: PendingRowDraft): Boolean {
    val tmStr = draft.totalMarks.trim().toAsciiDigits()
    val gpaNorm = draft.gpaDigits.toAsciiDigits()
    val fc = draft.failedCount
    val hasAnyInput = tmStr.isNotEmpty() || fc != null || gpaNorm.isNotEmpty()
    if (!hasAnyInput) return false

    val tm = tmStr.toIntOrNull()
    val marksValid = tm != null && tm in EntrySafetyThresholds.MIN_MARKS..EntrySafetyThresholds.MAX_MARKS
    if (!marksValid) return true
    if (fc == null) return true
    if (fc == 0) {
        if (gpaNorm.length != 3 || !gpaNorm.all { it in '0'..'9' }) return true
        val gpa = "${gpaNorm[0]}.${gpaNorm.substring(1, 3)}".toDoubleOrNull() ?: return true
        return gpa !in EntrySafetyThresholds.MIN_GPA..EntrySafetyThresholds.MAX_GPA
    }
    return false
}

internal fun encodeRowDrafts(drafts: Map<String, PendingRowDraft>): String {
    if (drafts.isEmpty()) return ""
    return drafts.entries.joinToString("\n") { (key, draft) ->
        val safeMarks = draft.totalMarks.replace("\t", "").replace("\n", "")
        val safeFailed = draft.failedCount?.toString().orEmpty()
        val safeGpa = draft.gpaDigits.replace("\t", "").replace("\n", "")
        "$key\t$safeMarks\t$safeFailed\t$safeGpa"
    }
}

internal fun decodeRowDrafts(encoded: String?): Map<String, PendingRowDraft> {
    if (encoded.isNullOrBlank()) return emptyMap()
    val result = linkedMapOf<String, PendingRowDraft>()
    encoded.lineSequence().forEach { line ->
        if (line.isBlank()) return@forEach
        val parts = line.split('\t')
        if (parts.size < 4) return@forEach
        val key = parts[0]
        if (key.isBlank()) return@forEach
        result[key] = PendingRowDraft(
            totalMarks = parts[1],
            failedCount = parts[2].toIntOrNull(),
            gpaDigits = parts[3]
        )
    }
    return result
}
