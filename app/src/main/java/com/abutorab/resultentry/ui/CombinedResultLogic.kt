package com.abutorab.resultentry.ui

import com.abutorab.resultentry.data.CATEGORY_NOT_PASSED
import com.abutorab.resultentry.data.DEFAULT_RESULT_CATEGORIES
import com.abutorab.resultentry.data.Entry
import com.abutorab.resultentry.data.GROUP_BUSINESS
import com.abutorab.resultentry.data.GROUP_HUMANITIES
import com.abutorab.resultentry.data.GROUP_SCIENCE
import com.abutorab.resultentry.data.GROUP_UNASSIGNED
import com.abutorab.resultentry.data.ResultCategory
import com.abutorab.resultentry.data.ResultWarnings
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

enum class PassStatusFilter {
    ALL,
    PASS,
    FAIL
}

data class CombinedFilterState(
    val selectedGroup: String? = null,
    val selectedSection: String? = null,
    val selectedStatus: PassStatusFilter = PassStatusFilter.ALL,
    val selectedCategoryKey: String? = null,
    val searchQuery: String = ""
) {
    val hasActiveFilters: Boolean
        get() = selectedGroup != null ||
            selectedSection != null ||
            selectedStatus != PassStatusFilter.ALL ||
            selectedCategoryKey != null ||
            searchQuery.isNotBlank()
}

data class GroupSummary(
    val group: String,
    val categoryCounts: Map<String, Int>,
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

fun resolveCategories(categories: List<ResultCategory>): List<ResultCategory> =
    categories.ifEmpty { DEFAULT_RESULT_CATEGORIES }

fun findCategory(categoryKey: String, categories: List<ResultCategory>): ResultCategory? =
    categories.firstOrNull { it.key == categoryKey }

fun studentKey(student: SummaryStudent): String =
    "${student.section.uppercase(Locale.US)}_${student.oldRoll}"

fun groupRollPrefix(group: String): String? = when (canonicalGroup(group)) {
    GROUP_SCIENCE -> "S"
    GROUP_BUSINESS -> "C"
    GROUP_HUMANITIES -> "A"
    else -> null
}

private val ROLL_TAG_QUERY_REGEX = Regex("^([a-zA-Z])-?(\\d+)$")

fun computeGroupRollTags(
    students: List<SummaryStudent>,
    categories: List<ResultCategory> = DEFAULT_RESULT_CATEGORIES
): Map<String, String> {
    if (students.isEmpty()) return emptyMap()
    val resolved = resolveCategories(categories)
    val tags = mutableMapOf<String, String>()
    val byGroup = students.groupBy { canonicalGroup(it.group) }

    for ((group, groupStudents) in byGroup) {
        val prefix = groupRollPrefix(group) ?: continue
        groupStudents
            .filter { isPassCategory(it.category, resolved) }
            .forEachIndexed { index, student ->
                tags[studentKey(student)] = "$prefix-${(index + 1).toBengali()}"
            }
    }
    return tags
}

private fun matchesRollTag(rollTag: String, rawQuery: String): Boolean {
    val trimmed = rawQuery.trim()
    if (trimmed.isEmpty()) return false

    val asciiQuery = trimmed.toAsciiDigits()
    val asciiTag = rollTag.toAsciiDigits()
    val tagMatch = ROLL_TAG_QUERY_REGEX.matchEntire(asciiTag)
    val queryMatch = ROLL_TAG_QUERY_REGEX.matchEntire(asciiQuery)

    if (tagMatch != null && queryMatch != null) {
        val tagPrefix = tagMatch.groupValues[1]
        val tagNum = tagMatch.groupValues[2].toIntOrNull()
        val queryPrefix = queryMatch.groupValues[1]
        val queryNum = queryMatch.groupValues[2].toIntOrNull()
        return tagPrefix.equals(queryPrefix, ignoreCase = true) &&
            tagNum != null && tagNum == queryNum
    }

    return rollTag.contains(trimmed, ignoreCase = true) ||
        asciiTag.contains(asciiQuery, ignoreCase = true)
}

fun groupHeaderTitle(group: String): String =
    if (canonicalGroup(group) == GROUP_UNASSIGNED) "অনির্ধারিত" else canonicalGroup(group)

fun isPassCategory(
    categoryKey: String,
    categories: List<ResultCategory> = DEFAULT_RESULT_CATEGORIES
): Boolean = findCategory(categoryKey, resolveCategories(categories))?.passed
    ?: (categoryKey != CATEGORY_NOT_PASSED)

fun isFailCategory(
    categoryKey: String,
    categories: List<ResultCategory> = DEFAULT_RESULT_CATEGORIES
): Boolean = !isPassCategory(categoryKey, categories)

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

fun formatWarningRollCode(roll: Int?, rollLabel: String, section: String): String {
    if (roll != null) return formatRollSection(roll, section)
    val secStr = when (section.uppercase(Locale.US)) {
        "A" -> "ক"
        "B" -> "খ"
        "C" -> "গ"
        else -> section
    }
    return "${rollLabel.toBengaliDigits()}$secStr"
}

fun collectWarningRollSample(
    unsentEntries: List<Entry>,
    serverWarnings: ResultWarnings?,
    limit: Int = 15
): Pair<List<String>, Int> {
    val allCodes = linkedSetOf<String>()
    unsentEntries.forEach { entry ->
        allCodes.add(formatRollSection(entry.roll, entry.section))
    }
    serverWarnings?.missingStudents?.forEach { missing ->
        allCodes.add(formatWarningRollCode(missing.roll, missing.rollLabel, missing.section))
    }
    serverWarnings?.badRows?.forEach { bad ->
        allCodes.add(formatWarningRollCode(bad.roll, bad.rollLabel, bad.section))
    }
    val list = allCodes.toList()
    val sample = list.take(limit)
    val overflow = (list.size - sample.size).coerceAtLeast(0)
    return sample to overflow
}

fun formatDocWarningMessage(baseWarning: String, warnings: ResultWarnings?): String {
    val parts = mutableListOf<String>()
    if (baseWarning.isNotBlank()) {
        parts.add(baseWarning.trim())
    }
    if (warnings != null) {
        if (warnings.missingStudents.isNotEmpty()) {
            val missingCodes = warnings.missingStudents.take(15).map {
                formatWarningRollCode(it.roll, it.rollLabel, it.section)
            }
            val more = warnings.missingStudents.size - missingCodes.size
            val suffix = if (more > 0) " ... আরও ${more.toBengali()} জন" else ""
            parts.add(
                "এন্ট্রি নেই (${warnings.missingStudents.size.toBengali()} জন): ${missingCodes.joinToString(", ")}$suffix"
            )
        }
        if (warnings.badRows.isNotEmpty()) {
            val badLines = warnings.badRows.take(15).map {
                val code = formatWarningRollCode(it.roll, it.rollLabel, it.section)
                if (it.reason.isNotBlank()) "$code (${it.reason})" else code
            }
            val more = warnings.badRows.size - badLines.size
            val suffix = if (more > 0) "\n... আরও ${more.toBengali()} টি" else ""
            parts.add(
                "সন্দেহজনক সারি (${warnings.badRows.size.toBengali()} টি):\n${badLines.joinToString("\n")}$suffix"
            )
        }
    }
    return parts.joinToString("\n\n")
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

fun categoryLabel(
    categoryKey: String,
    categories: List<ResultCategory> = DEFAULT_RESULT_CATEGORIES
): String = findCategory(categoryKey, resolveCategories(categories))?.label ?: categoryKey

fun countUnassignedGroup(students: List<SummaryStudent>): Int =
    students.count { canonicalGroup(it.group) == GROUP_UNASSIGNED }

fun availableGroupFilters(students: List<SummaryStudent>): List<String> =
    if (countUnassignedGroup(students) > 0) {
        STANDARD_GROUPS + GROUP_UNASSIGNED
    } else {
        STANDARD_GROUPS
    }

fun computeGroupSummaries(
    students: List<SummaryStudent>,
    categories: List<ResultCategory> = DEFAULT_RESULT_CATEGORIES
): List<GroupSummary> {
    val resolved = resolveCategories(categories)
    val byGroup = students.groupBy { canonicalGroup(it.group) }
    return availableGroupFilters(students).map { group ->
        val list = byGroup[group].orEmpty()
        GroupSummary(
            group = group,
            categoryCounts = resolved.associate { cat ->
                cat.key to list.count { it.category == cat.key }
            },
            totalCount = list.size
        )
    }
}

fun matchesSearch(
    student: SummaryStudent,
    query: String,
    groupRollTags: Map<String, String> = emptyMap()
): Boolean {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return true

    if (student.name.contains(trimmed, ignoreCase = true)) return true

    val rollTag = groupRollTags[studentKey(student)]
    if (rollTag != null && matchesRollTag(rollTag, trimmed)) return true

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
    filter: CombinedFilterState,
    categories: List<ResultCategory> = DEFAULT_RESULT_CATEGORIES,
    groupRollTags: Map<String, String> = computeGroupRollTags(students, categories)
): List<SummaryStudent> {
    val resolved = resolveCategories(categories)
    val targetGroup = filter.selectedGroup?.let { canonicalGroup(it) }
    val targetSection = filter.selectedSection?.uppercase(Locale.US)
    val targetCategory = filter.selectedCategoryKey

    return students.filter { student ->
        val groupMatches = targetGroup == null || canonicalGroup(student.group) == targetGroup
        val sectionMatches = targetSection == null || student.section.uppercase(Locale.US) == targetSection
        val statusMatches = when (filter.selectedStatus) {
            PassStatusFilter.ALL -> true
            PassStatusFilter.PASS -> isPassCategory(student.category, resolved)
            PassStatusFilter.FAIL -> isFailCategory(student.category, resolved)
        }
        val listMatches = targetCategory == null || student.category == targetCategory
        val searchMatches = matchesSearch(student, filter.searchQuery, groupRollTags)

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
        StudentGroupSection(
            group = group,
            displayTitle = groupHeaderTitle(group),
            students = grouped[group].orEmpty()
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

fun buildFilteredCsv(
    students: List<SummaryStudent>,
    categories: List<ResultCategory> = DEFAULT_RESULT_CATEGORIES,
    groupRollTags: Map<String, String> = computeGroupRollTags(students, categories)
): String {
    val resolved = resolveCategories(categories)
    val sb = StringBuilder()
    sb.append("Group,Section,OldRoll,NewRoll,Name,TotalMarks,FailedCount,GPA,Category")
    for (student in students) {
        sb.append('\n')
        val gpaStr = student.gpa?.let { String.format(Locale.US, "%.2f", it) }.orEmpty()
        val rollTagStr = groupRollTags[studentKey(student)].orEmpty()
        val row = listOf(
            canonicalGroup(student.group),
            student.section,
            student.oldRoll.toString(),
            rollTagStr,
            student.name,
            student.totalMarks.toString(),
            student.failedCount.toString(),
            gpaStr,
            categoryLabel(student.category, resolved)
        )
        sb.append(row.joinToString(",") { csvEscape(it) })
    }
    return sb.toString()
}
