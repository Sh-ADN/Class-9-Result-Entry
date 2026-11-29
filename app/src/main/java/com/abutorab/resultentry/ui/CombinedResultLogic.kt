package com.abutorab.resultentry.ui

import com.abutorab.resultentry.data.CATEGORY_1ST_CONSIDERATION
import com.abutorab.resultentry.data.CATEGORY_2ND_CONSIDERATION
import com.abutorab.resultentry.data.CATEGORY_MERIT
import com.abutorab.resultentry.data.CATEGORY_NOT_PASSED
import com.abutorab.resultentry.data.CATEGORY_SPECIAL_CONSIDERATION
import com.abutorab.resultentry.data.GROUP_BUSINESS
import com.abutorab.resultentry.data.GROUP_HUMANITIES
import com.abutorab.resultentry.data.GROUP_SCIENCE
import com.abutorab.resultentry.data.GROUP_UNASSIGNED
import com.abutorab.resultentry.data.SummaryStudent
import java.math.BigDecimal
import java.util.Locale

private val BANGLA_DIGITS = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

val STANDARD_GROUPS: List<String> = listOf(
    GROUP_SCIENCE,
    GROUP_BUSINESS,
    GROUP_HUMANITIES
)

val GROUP_ORDER: Map<String, Int> = mapOf(
    GROUP_SCIENCE to 0,
    GROUP_BUSINESS to 1,
    GROUP_HUMANITIES to 2,
    GROUP_UNASSIGNED to 3
)

val CATEGORY_ORDER: Map<String, Int> = mapOf(
    CATEGORY_MERIT to 0,
    CATEGORY_1ST_CONSIDERATION to 1,
    CATEGORY_2ND_CONSIDERATION to 2,
    CATEGORY_SPECIAL_CONSIDERATION to 3,
    CATEGORY_NOT_PASSED to 4
)

enum class PassStatusFilter {
    ALL,
    PASS,
    FAIL
}

enum class ListCategoryFilter(val categoryKey: String?, val label: String) {
    ALL(null, "সব"),
    MERIT(CATEGORY_MERIT, "মেধাতালিকা"),
    FIRST_CONSIDERATION(CATEGORY_1ST_CONSIDERATION, "১ম বিবেচনা"),
    SECOND_CONSIDERATION(CATEGORY_2ND_CONSIDERATION, "২য় বিবেচনা"),
    SPECIAL_CONSIDERATION(CATEGORY_SPECIAL_CONSIDERATION, "বিশেষ বিবেচনা")
}

data class CombinedFilterState(
    val selectedGroup: String? = null,
    val selectedSection: String? = null,
    val selectedStatus: PassStatusFilter = PassStatusFilter.ALL,
    val selectedListCategory: ListCategoryFilter = ListCategoryFilter.ALL,
    val searchQuery: String = ""
) {
    val hasActiveFilters: Boolean
        get() = selectedGroup != null ||
            selectedSection != null ||
            selectedStatus != PassStatusFilter.ALL ||
            selectedListCategory != ListCategoryFilter.ALL ||
            searchQuery.isNotBlank()
}

data class GroupSummary(
    val group: String,
    val meritCount: Int,
    val firstCount: Int,
    val secondCount: Int,
    val specialCount: Int,
    val notPassedCount: Int,
    val totalCount: Int
)

data class StudentGroupSection(
    val group: String,
    val displayTitle: String,
    val students: List<SummaryStudent>
)

private fun normalizeBengaliYa(value: String): String =
    value.replace("\u09AF\u09BC", "\u09DF")

fun canonicalGroup(rawGroup: String?): String {
    val trimmed = rawGroup?.trim().orEmpty()
    if (trimmed.isEmpty()) return GROUP_UNASSIGNED
    return when (normalizeBengaliYa(trimmed)) {
        normalizeBengaliYa(GROUP_SCIENCE) -> GROUP_SCIENCE
        normalizeBengaliYa(GROUP_BUSINESS) -> GROUP_BUSINESS
        normalizeBengaliYa(GROUP_HUMANITIES) -> GROUP_HUMANITIES
        normalizeBengaliYa(GROUP_UNASSIGNED) -> GROUP_UNASSIGNED
        else -> trimmed
    }
}

fun groupHeaderTitle(group: String): String =
    if (canonicalGroup(group) == GROUP_UNASSIGNED) "অনির্ধারিত" else canonicalGroup(group)

fun isPassCategory(category: String): Boolean =
    category == CATEGORY_MERIT ||
        category == CATEGORY_1ST_CONSIDERATION ||
        category == CATEGORY_2ND_CONSIDERATION ||
        category == CATEGORY_SPECIAL_CONSIDERATION

fun isFailCategory(category: String): Boolean =
    category == CATEGORY_NOT_PASSED

fun String.toBengaliDigits(): String = buildString(length) {
    for (ch in this@toBengaliDigits) {
        if (ch in '0'..'9') append(BANGLA_DIGITS[ch - '0']) else append(ch)
    }
}

fun String.toAsciiDigits(): String = buildString(length) {
    for (ch in this@toAsciiDigits) {
        val idx = BANGLA_DIGITS.indexOf(ch)
        if (idx >= 0) append(('0'.code + idx).toChar()) else append(ch)
    }
}

fun Int.toBengali(): String = toString().toBengaliDigits()

fun formatRollSection(roll: Int, section: String): String {
    val rollStr = roll.toString().padStart(2, '0').toBengaliDigits()
    val secStr = when (section.uppercase(Locale.US)) {
        "A" -> "ক"
        "B" -> "খ"
        "C" -> "গ"
        else -> section
    }
    return "$rollStr$secStr"
}

fun formatGpa(gpa: Double?): String =
    if (gpa == null) "-" else String.format(Locale.US, "%.2f", gpa).toBengaliDigits()

fun formatFontSizeBengali(fontSize: Double): String {
    val formatted = BigDecimal.valueOf(fontSize)
        .stripTrailingZeros()
        .toPlainString()
        .toBengaliDigits()
    return "ফন্ট ${formatted}pt"
}

fun categoryLabel(category: String): String = when (category) {
    CATEGORY_MERIT -> "মেধাতালিকা"
    CATEGORY_1ST_CONSIDERATION -> "১ম বিবেচনা"
    CATEGORY_2ND_CONSIDERATION -> "২য় বিবেচনা"
    CATEGORY_SPECIAL_CONSIDERATION -> "বিশেষ বিবেচনা"
    CATEGORY_NOT_PASSED -> "অনুত্তীর্ণ"
    else -> category
}

fun countUnassignedGroup(students: List<SummaryStudent>): Int =
    students.count { canonicalGroup(it.group) == GROUP_UNASSIGNED }

fun availableGroupFilters(students: List<SummaryStudent>): List<String> =
    if (countUnassignedGroup(students) > 0) {
        STANDARD_GROUPS + GROUP_UNASSIGNED
    } else {
        STANDARD_GROUPS
    }

fun computeGroupSummaries(students: List<SummaryStudent>): List<GroupSummary> {
    val byGroup = students.groupBy { canonicalGroup(it.group) }
    return STANDARD_GROUPS.map { group ->
        val list = byGroup[group].orEmpty()
        GroupSummary(
            group = group,
            meritCount = list.count { it.category == CATEGORY_MERIT },
            firstCount = list.count { it.category == CATEGORY_1ST_CONSIDERATION },
            secondCount = list.count { it.category == CATEGORY_2ND_CONSIDERATION },
            specialCount = list.count { it.category == CATEGORY_SPECIAL_CONSIDERATION },
            notPassedCount = list.count { it.category == CATEGORY_NOT_PASSED },
            totalCount = list.size
        )
    }
}

fun matchesSearch(student: SummaryStudent, query: String): Boolean {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return true

    if (student.name.contains(trimmed, ignoreCase = true)) return true

    val asciiQuery = trimmed.toAsciiDigits().lowercase(Locale.US)
    val oldRollStr = student.oldRoll.toString()
    val oldRollPadded = oldRollStr.padStart(2, '0')
    val sectionLower = student.section.lowercase(Locale.US)

    if (oldRollStr.contains(asciiQuery) || oldRollPadded.contains(asciiQuery)) return true
    if ("$oldRollStr$sectionLower".contains(asciiQuery) || "$oldRollPadded$sectionLower".contains(asciiQuery)) return true
    if (formatRollSection(student.oldRoll, student.section).contains(trimmed, ignoreCase = true)) return true

    val newRoll = student.newRoll
    if (newRoll != null) {
        val newRollStr = newRoll.toString()
        val newRollPadded = newRollStr.padStart(2, '0')
        if (newRollStr.contains(asciiQuery) || newRollPadded.contains(asciiQuery)) return true
    }

    return false
}

fun filterStudents(
    students: List<SummaryStudent>,
    filter: CombinedFilterState
): List<SummaryStudent> {
    val targetGroup = filter.selectedGroup?.let { canonicalGroup(it) }
    val targetSection = filter.selectedSection?.uppercase(Locale.US)
    val targetCategory = filter.selectedListCategory.categoryKey

    return students.filter { student ->
        val groupMatches = targetGroup == null || canonicalGroup(student.group) == targetGroup
        val sectionMatches = targetSection == null || student.section.uppercase(Locale.US) == targetSection
        val statusMatches = when (filter.selectedStatus) {
            PassStatusFilter.ALL -> true
            PassStatusFilter.PASS -> isPassCategory(student.category)
            PassStatusFilter.FAIL -> isFailCategory(student.category)
        }
        val listMatches = targetCategory == null || student.category == targetCategory
        val searchMatches = matchesSearch(student, filter.searchQuery)

        groupMatches && sectionMatches && statusMatches && listMatches && searchMatches
    }
}

fun groupAndSortStudents(students: List<SummaryStudent>): List<StudentGroupSection> {
    if (students.isEmpty()) return emptyList()

    val grouped = students.groupBy { canonicalGroup(it.group) }
    val orderedGroups = grouped.keys.sortedWith(
        compareBy<String> { GROUP_ORDER[it] ?: Int.MAX_VALUE }
    )

    return orderedGroups.map { group ->
        val groupStudents = grouped[group].orEmpty()
        // Kotlin JVM sortedBy uses TimSort (stable), preserving server rank order within the same category.
        val sortedByCategory = groupStudents.sortedBy { CATEGORY_ORDER[it.category] ?: Int.MAX_VALUE }
        StudentGroupSection(
            group = group,
            displayTitle = groupHeaderTitle(group),
            students = sortedByCategory
        )
    }
}

private fun csvEscape(value: String): String {
    val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
    return if (needsQuotes) {
        "\"${value.replace("\"", "\"\"")}\""
    } else {
        value
    }
}

fun buildFilteredCsv(students: List<SummaryStudent>): String {
    val sb = StringBuilder()
    sb.append("Group,Section,OldRoll,NewRoll,Name,TotalMarks,FailedCount,GPA,Category")
    for (student in students) {
        sb.append('\n')
        val gpaStr = student.gpa?.let { String.format(Locale.US, "%.2f", it) }.orEmpty()
        val newRollStr = student.newRoll?.toString().orEmpty()
        val row = listOf(
            canonicalGroup(student.group),
            student.section,
            student.oldRoll.toString(),
            newRollStr,
            student.name,
            student.totalMarks.toString(),
            student.failedCount.toString(),
            gpaStr,
            student.category
        )
        sb.append(row.joinToString(",") { csvEscape(it) })
    }
    return sb.toString()
}
