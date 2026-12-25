package com.abutorab.resultentry.data

const val GROUP_SCIENCE = "বিজ্ঞান"
const val GROUP_BUSINESS = "ব্যবসায় শিক্ষা"
const val GROUP_HUMANITIES = "মানবিক"
const val GROUP_UNASSIGNED = "গ্রুপ অনির্ধারিত"

const val CATEGORY_MERIT = "MERIT"
const val CATEGORY_1ST_CONSIDERATION = "1ST_CONSIDERATION"
const val CATEGORY_2ND_CONSIDERATION = "2ND_CONSIDERATION"
const val CATEGORY_SPECIAL_CONSIDERATION = "SPECIAL_CONSIDERATION"
const val CATEGORY_NOT_PASSED = "NOT_PASSED"

data class SummaryStudent(
    val oldRoll: Int,
    val section: String,
    val name: String,
    val totalMarks: Int,
    val failedCount: Int,
    val gpa: Double?,
    val category: String,
    val newRoll: Int?,
    val group: String = GROUP_UNASSIGNED
)

data class SummaryCounts(
    val meritCount: Int,
    val tier1Count: Int = 0,
    val tier2Count: Int = 0,
    val tier3Count: Int = 0,
    val notPassedCount: Int,
    val passCount: Int,
    val totalStudents: Int,
    val specialCount: Int = tier1Count + tier2Count + tier3Count
)

data class MissingStudentWarning(
    val section: String,
    val roll: Int?,
    val rollLabel: String,
    val name: String
)

data class BadRowWarning(
    val section: String,
    val roll: Int?,
    val rollLabel: String,
    val reason: String
)

data class ResultWarnings(
    val missingStudents: List<MissingStudentWarning> = emptyList(),
    val badRows: List<BadRowWarning> = emptyList()
) {
    val hasAny: Boolean
        get() = missingStudents.isNotEmpty() || badRows.isNotEmpty()
}

data class SummaryResponse(
    val students: List<SummaryStudent>,
    val counts: SummaryCounts,
    val warnings: ResultWarnings? = null
)

data class GenerateDocResponse(
    val docUrl: String,
    val fontSize: Double? = null,
    val warning: String = "",
    val warnings: ResultWarnings? = null
)
