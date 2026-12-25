package com.abutorab.resultentry.ui

import com.abutorab.resultentry.data.CATEGORY_1ST_CONSIDERATION
import com.abutorab.resultentry.data.CATEGORY_2ND_CONSIDERATION
import com.abutorab.resultentry.data.CATEGORY_MERIT
import com.abutorab.resultentry.data.CATEGORY_NOT_PASSED
import com.abutorab.resultentry.data.CATEGORY_SPECIAL_CONSIDERATION
import com.abutorab.resultentry.data.Entry
import com.abutorab.resultentry.data.GROUP_BUSINESS
import com.abutorab.resultentry.data.GROUP_HUMANITIES
import com.abutorab.resultentry.data.GROUP_SCIENCE
import com.abutorab.resultentry.data.GROUP_UNASSIGNED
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

val CATEGORY_ORDER: Map<String, Int> = mapOf(
    CATEGORY_MERIT to 0,
    CATEGORY_SPECIAL_CONSIDERATION to 1,
    CATEGORY_NOT_PASSED to 2
)

enum class PassStatusFilter {
    ALL,
    PASS,
    FAIL
}

enum class ListCategoryFilter(val categoryKey: String?, val label: String) {
    ALL(null, "সব"),
    MERIT(CATEGORY_MERIT, "মেধাতালিকা"),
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

fun canonicalCategory(category: String): String = when (category) {
    CATEGORY_1ST_CONSIDERATION, CATEGORY_2ND_CONSIDERATION -> CATEGORY_SPECIAL_CONSIDERATION
    else -> category
}

fun specialRankBucket(failedCount: Int): Int =
    if (failedCount >= 4) 4 else failedCount

fun studentKey(student: SummaryStudent): String =
    "${student.section.uppercase(Locale.US)}_${student.oldRoll}"

fun groupRollPrefix(group: String): String? = when (canonicalGroup(group)) {
    GROUP_SCIENCE -> "S"
    GROUP_BUSINESS -> "C"
    GROUP_HUMANITIES -> "A"
    else -> null
}

private val ROLL_TAG_QUERY_REGEX = Regex("^([a-zA-Z])-?(\\d+)$")

fun computeGroupRollTags(students: List<SummaryStudent>): Map<String, String> {
    if (students.isEmpty()) return emptyMap()
    val tags = mutableMapOf<String, String>()
    val byGroup = students.groupBy { canonicalGroup(it.group) }

    for ((group, groupStudents) in byGroup) {
        val prefix = groupRollPrefix(group) ?: continue
        val merit = groupStudents.filter { canonicalCategory(it.category) == CATEGORY_MERIT }
        val special = groupStudents
            .filter { canonicalCategory(it.category) == CATEGORY_SPECIAL_CONSIDERATION }
            .sortedWith(::compareSpecialStudents)
        val orderedEligible = merit + special

        orderedEligible.forEachIndexed { index, student ->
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

fun compareSpecialStudents(a: SummaryStudent, b: SummaryStudent): Int {
    val bucketDiff = specialRankBucket(a.failedCount) - specialRankBucket(b.failedCount)
    if (bucketDiff != 0) return bucketDiff
    if (b.totalMarks != a.totalMarks) return b.totalMarks - a.totalMarks
    if (a.failedCount != b.failedCount) return a.failedCount - b.failedCount
    return a.oldRoll - b.oldRoll
}

fun groupHeaderTitle(group: String): String =
    if (canonicalGroup(group) == GROUP_UNASSIGNED) "অনির্ধারিত" else canonicalGroup(group)

fun isPassCategory(category: String): Boolean {
    val canonical = canonicalCategory(category)
    return canonical == CATEGORY_MERIT || canonical == CATEGORY_SPECIAL_CONSIDERATION
}

fun isFailCategory(category: String): Boolean =
    canonicalCategory(category) == CATEGORY_NOT_PASSED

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

fun categoryLabel(category: String): String = when (canonicalCategory(category)) {
    CATEGORY_MERIT -> "মেধাতালিকা"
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
    return availableGroupFilters(students).map { group ->
        val list = byGroup[group].orEmpty()
        GroupSummary(
            group = group,
            meritCount = list.count { canonicalCategory(it.category) == CATEGORY_MERIT },
            specialCount = list.count { canonicalCategory(it.category) == CATEGORY_SPECIAL_CONSIDERATION },
            notPassedCount = list.count { canonicalCategory(it.category) == CATEGORY_NOT_PASSED },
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
    groupRollTags: Map<String, String> = computeGroupRollTags(students)
): List<SummaryStudent> {
    val targetGroup = filter.selectedGroup?.let { canonicalGroup(it) }
    val targetSection = filter.selectedSection?.uppercase(Locale.US)
    val targetCategory = filter.selectedListCategory.categoryKey

    return students.filter { student ->
        val category = canonicalCategory(student.category)
        val groupMatches = targetGroup == null || canonicalGroup(student.group) == targetGroup
        val sectionMatches = targetSection == null || student.section.uppercase(Locale.US) == targetSection
        val statusMatches = when (filter.selectedStatus) {
            PassStatusFilter.ALL -> true
            PassStatusFilter.PASS -> isPassCategory(category)
            PassStatusFilter.FAIL -> isFailCategory(category)
        }
        val listMatches = targetCategory == null || category == targetCategory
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
        val groupStudents = grouped[group].orEmpty()
        val merit = groupStudents.filter { canonicalCategory(it.category) == CATEGORY_MERIT }
        val special = groupStudents
            .filter { canonicalCategory(it.category) == CATEGORY_SPECIAL_CONSIDERATION }
            .sortedWith(::compareSpecialStudents)
        val notPassed = groupStudents.filter { canonicalCategory(it.category) == CATEGORY_NOT_PASSED }
        val other = groupStudents.filter {
            val c = canonicalCategory(it.category)
            c != CATEGORY_MERIT && c != CATEGORY_SPECIAL_CONSIDERATION && c != CATEGORY_NOT_PASSED
        }
        StudentGroupSection(
            group = group,
            displayTitle = groupHeaderTitle(group),
            students = merit + special + notPassed + other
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
    groupRollTags: Map<String, String> = computeGroupRollTags(students)
): String {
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
            canonicalCategory(student.category)
        )
        sb.append(row.joinToString(",") { csvEscape(it) })
    }
    return sb.toString()
}
