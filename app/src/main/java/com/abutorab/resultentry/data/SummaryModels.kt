package com.abutorab.resultentry.data

const val GROUP_SCIENCE = "বিজ্ঞান"
const val GROUP_BUSINESS = "ব্যবসায় শিক্ষা"
const val GROUP_HUMANITIES = "মানবিক"
const val GROUP_UNASSIGNED = "গ্রুপ অনির্ধারিত"

const val CATEGORY_MERIT = "MERIT"
const val CATEGORY_SPECIAL_CONSIDERATION = "SPECIAL_CONSIDERATION"
const val CATEGORY_NOT_PASSED = "NOT_PASSED"

data class ResultCategory(
    val key: String,
    val label: String,
    val shortLabel: String,
    val passed: Boolean
)

val DEFAULT_RESULT_CATEGORIES: List<ResultCategory> = listOf(
    ResultCategory(
        key = CATEGORY_MERIT,
        label = "মেধাতালিকা",
        shortLabel = "মেধা",
        passed = true
    ),
    ResultCategory(
        key = CATEGORY_SPECIAL_CONSIDERATION,
        label = "বিশেষ বিবেচনা",
        shortLabel = "বিশেষ",
        passed = true
    ),
    ResultCategory(
        key = CATEGORY_NOT_PASSED,
        label = "অনুত্তীর্ণ",
        shortLabel = "অনুত্তীর্ণ",
        passed = false
    )
)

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
    val warnings: ResultWarnings? = null,
    val categories: List<ResultCategory> = DEFAULT_RESULT_CATEGORIES
)

data class GenerateDocResponse(
    val docUrl: String,
    val fontSize: Double? = null,
    val warning: String = "",
    val warnings: ResultWarnings? = null
)
