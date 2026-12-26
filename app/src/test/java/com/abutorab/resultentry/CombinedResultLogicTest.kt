package com.abutorab.resultentry

import com.abutorab.resultentry.data.BadRowWarning
import com.abutorab.resultentry.data.CATEGORY_MERIT
import com.abutorab.resultentry.data.CATEGORY_NOT_PASSED
import com.abutorab.resultentry.data.CATEGORY_SPECIAL_CONSIDERATION
import com.abutorab.resultentry.data.DEFAULT_RESULT_CATEGORIES
import com.abutorab.resultentry.data.Entry
import com.abutorab.resultentry.data.GROUP_BUSINESS
import com.abutorab.resultentry.data.GROUP_HUMANITIES
import com.abutorab.resultentry.data.GROUP_SCIENCE
import com.abutorab.resultentry.data.GROUP_UNASSIGNED
import com.abutorab.resultentry.data.MissingStudentWarning
import com.abutorab.resultentry.data.ResultCategory
import com.abutorab.resultentry.data.ResultWarnings
import com.abutorab.resultentry.data.SummaryStudent
import com.abutorab.resultentry.data.SyncState
import com.abutorab.resultentry.ui.CombinedFilterState
import com.abutorab.resultentry.ui.PassStatusFilter
import com.abutorab.resultentry.ui.availableGroupFilters
import com.abutorab.resultentry.ui.buildFilteredCsv
import com.abutorab.resultentry.ui.categoryLabel
import com.abutorab.resultentry.ui.collectWarningRollSample
import com.abutorab.resultentry.ui.computeGroupRollTags
import com.abutorab.resultentry.ui.computeGroupSummaries
import com.abutorab.resultentry.ui.countUnassignedGroup
import com.abutorab.resultentry.ui.filterStudents
import com.abutorab.resultentry.ui.formatDocWarningMessage
import com.abutorab.resultentry.ui.formatFontSizeBengali
import com.abutorab.resultentry.ui.formatGpa
import com.abutorab.resultentry.ui.formatRollSection
import com.abutorab.resultentry.ui.groupAndSortStudents
import com.abutorab.resultentry.ui.isFailCategory
import com.abutorab.resultentry.ui.isPassCategory
import com.abutorab.resultentry.ui.studentKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CombinedResultLogicTest {

    private val sampleStudents = listOf(
        // Intentionally out of roll order to verify exact server order is preserved inside each group
        SummaryStudent(15, "B", "তানভীর আহমেদ", 820, 0, 5.0, CATEGORY_MERIT, 1, GROUP_SCIENCE),
        SummaryStudent(4, "A", "নুসরাত জাহান", 805, 0, 4.92, CATEGORY_MERIT, 2, GROUP_SCIENCE),
        SummaryStudent(2, "B", "রাকিব হাসান", 610, 1, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_SCIENCE),
        SummaryStudent(11, "A", "সাদিয়া ইসলাম", 420, 4, null, CATEGORY_NOT_PASSED, null, GROUP_SCIENCE),
        SummaryStudent(9, "B", "মেহেদী হাসান", 760, 0, 4.5, CATEGORY_MERIT, 1, GROUP_BUSINESS),
        SummaryStudent(3, "A", "আরিফ, রহমান", 540, 2, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_BUSINESS),
        SummaryStudent(7, "A", "সুমাইয়া আক্তার", 510, 3, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_HUMANITIES),
        SummaryStudent(21, "B", "অজানা শিক্ষার্থী", 390, 5, null, CATEGORY_NOT_PASSED, null, GROUP_UNASSIGNED)
    )

    @Test
    fun computeGroupSummaries_countsFromStudentsListAndSupportsFourCategories() {
        val fourCategories = DEFAULT_RESULT_CATEGORIES.take(2) +
            ResultCategory("PROBATION", "পর্যবেক্ষণ", "পর্য.", true) +
            DEFAULT_RESULT_CATEGORIES.last()

        val students = sampleStudents + listOf(
            SummaryStudent(40, "A", "নতুন ক্যাটাগরি", 560, 1, null, "PROBATION", null, GROUP_SCIENCE)
        )

        val summaries = computeGroupSummaries(students, fourCategories)
        assertEquals(
            listOf(GROUP_SCIENCE, GROUP_BUSINESS, GROUP_HUMANITIES, GROUP_UNASSIGNED),
            summaries.map { it.group }
        )

        val science = summaries[0]
        assertEquals(2, science.categoryCounts[CATEGORY_MERIT])
        assertEquals(1, science.categoryCounts[CATEGORY_SPECIAL_CONSIDERATION])
        assertEquals(1, science.categoryCounts["PROBATION"])
        assertEquals(1, science.categoryCounts[CATEGORY_NOT_PASSED])
        assertEquals(5, science.totalCount)

        val withoutUnassigned = sampleStudents.filterNot { it.group == GROUP_UNASSIGNED }
        assertEquals(
            listOf(GROUP_SCIENCE, GROUP_BUSINESS, GROUP_HUMANITIES),
            computeGroupSummaries(withoutUnassigned).map { it.group }
        )
    }

    @Test
    fun fourthCategory_filtersLabelsRollTagsAndCsvWithoutCodeChanges() {
        val fourthCategory = ResultCategory("HONOURS", "সম্মানসূচক", "সম্মান", true)
        val categories = listOf(
            ResultCategory(CATEGORY_MERIT, "মেধাতালিকা", "মেধা", true),
            fourthCategory,
            ResultCategory(CATEGORY_SPECIAL_CONSIDERATION, "বিশেষ বিবেচনা", "বিশেষ", true),
            ResultCategory(CATEGORY_NOT_PASSED, "অনুত্তীর্ণ", "অনুত্তীর্ণ", false)
        )

        val students = listOf(
            SummaryStudent(10, "A", "মাসুদ", 900, 0, 5.0, CATEGORY_MERIT, null, GROUP_SCIENCE),
            SummaryStudent(12, "B", "সুমনা", 820, 0, 4.75, "HONOURS", null, GROUP_SCIENCE),
            SummaryStudent(15, "A", "রনি", 410, 4, null, CATEGORY_NOT_PASSED, null, GROUP_SCIENCE)
        )

        val tags = computeGroupRollTags(students, categories)
        assertEquals("S-১", tags["A_10"])
        assertEquals("S-২", tags["B_12"])
        assertNull(tags["A_15"])

        val filtered = filterStudents(
            students,
            CombinedFilterState(selectedCategoryKey = "HONOURS"),
            categories,
            tags
        )
        assertEquals(listOf("সুমনা"), filtered.map { it.name })
        assertEquals("সম্মানসূচক", categoryLabel("HONOURS", categories))

        val csv = buildFilteredCsv(filtered, categories, tags)
        assertTrue(csv.contains("বিজ্ঞান,B,12,S-২,সুমনা,820,0,4.75,সম্মানসূচক"))
    }

    @Test
    fun unlistedStudentCategory_showsRawKeyAndCountsAsPassedUnlessNotPassed() {
        val categories = listOf(
            ResultCategory(CATEGORY_MERIT, "মেধাতালিকা", "মেধা", true)
        )
        val students = listOf(
            SummaryStudent(1, "A", "অচেনা", 700, 1, null, "CUSTOM_WAITLIST", null, GROUP_SCIENCE),
            SummaryStudent(2, "A", "অকৃতকার্য", 300, 6, null, CATEGORY_NOT_PASSED, null, GROUP_SCIENCE)
        )

        assertEquals("CUSTOM_WAITLIST", categoryLabel("CUSTOM_WAITLIST", categories))
        assertTrue(isPassCategory("CUSTOM_WAITLIST", categories))
        assertFalse(isFailCategory("CUSTOM_WAITLIST", categories))

        assertFalse(isPassCategory(CATEGORY_NOT_PASSED, categories))
        assertTrue(isFailCategory(CATEGORY_NOT_PASSED, categories))

        val tags = computeGroupRollTags(students, categories)
        assertEquals("S-১", tags["A_1"])
        assertNull(tags["A_2"])
    }

    @Test
    fun groupAndSortStudents_preservesExactServerOrderInsideEachGroup() {
        // Deliberately mix categories, failed counts, marks, and rolls in server order
        val serverOrdered = listOf(
            SummaryStudent(1, "A", "First-3F", 900, 3, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_SCIENCE),
            SummaryStudent(11, "A", "Second-Fail", 400, 4, null, CATEGORY_NOT_PASSED, null, GROUP_SCIENCE),
            SummaryStudent(21, "B", "Unassigned-1", 390, 5, null, CATEGORY_NOT_PASSED, null, GROUP_UNASSIGNED),
            SummaryStudent(30, "B", "Third-Merit", 850, 0, 5.0, CATEGORY_MERIT, 1, GROUP_SCIENCE),
            SummaryStudent(2, "A", "Fourth-1F", 500, 1, null, "1ST_CONSIDERATION", null, GROUP_SCIENCE),
            SummaryStudent(8, "A", "Humanities-1", 700, 0, 4.2, CATEGORY_MERIT, 1, GROUP_HUMANITIES),
            SummaryStudent(9, "B", "Business-1", 750, 0, 4.6, CATEGORY_MERIT, 1, GROUP_BUSINESS),
            SummaryStudent(6, "A", "Fifth-2F", 650, 2, null, "2ND_CONSIDERATION", null, GROUP_SCIENCE)
        )

        val sections = groupAndSortStudents(serverOrdered)
        assertEquals(
            listOf(GROUP_SCIENCE, GROUP_BUSINESS, GROUP_HUMANITIES, GROUP_UNASSIGNED),
            sections.map { it.group }
        )
        assertEquals(
            listOf("বিজ্ঞান", "ব্যবসায় শিক্ষা", "মানবিক", "অনির্ধারিত"),
            sections.map { it.displayTitle }
        )

        // App must NOT merge 1ST/2ND into SPECIAL or reorder students inside বিজ্ঞান
        assertEquals(
            listOf("First-3F", "Second-Fail", "Third-Merit", "Fourth-1F", "Fifth-2F"),
            sections[0].students.map { it.name }
        )
    }

    @Test
    fun computeGroupRollTags_numbersPassedStudentsInServerOrder() {
        val groupStudents = listOf(
            SummaryStudent(1, "A", "First Server Special", 900, 3, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_SCIENCE),
            SummaryStudent(9, "A", "Fail", 300, 7, null, CATEGORY_NOT_PASSED, null, GROUP_SCIENCE),
            SummaryStudent(10, "A", "Second Server Merit", 950, 0, 5.0, CATEGORY_MERIT, 1, GROUP_SCIENCE),
            SummaryStudent(6, "A", "Third Server Special", 650, 1, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_SCIENCE)
        )
        val tags = computeGroupRollTags(groupStudents)
        assertEquals("S-১", tags["A_1"])
        assertNull(tags["A_9"])
        assertEquals("S-২", tags["A_10"])
        assertEquals("S-৩", tags["A_6"])

        val specialOnly = filterStudents(
            groupStudents,
            CombinedFilterState(selectedCategoryKey = CATEGORY_SPECIAL_CONSIDERATION),
            DEFAULT_RESULT_CATEGORIES,
            tags
        )
        val csv = buildFilteredCsv(specialOnly, DEFAULT_RESULT_CATEGORIES, tags)
        assertTrue(csv.contains("বিজ্ঞান,A,1,S-১,First Server Special"))
        assertTrue(csv.contains("বিজ্ঞান,A,6,S-৩,Third Server Special"))
    }

    @Test
    fun availableGroupFilters_includesUnassignedOnlyWhenPresent() {
        val withoutUnassigned = sampleStudents.filterNot { it.group == GROUP_UNASSIGNED }
        assertFalse(availableGroupFilters(withoutUnassigned).contains(GROUP_UNASSIGNED))
        assertEquals(0, countUnassignedGroup(withoutUnassigned))

        assertTrue(availableGroupFilters(sampleStudents).contains(GROUP_UNASSIGNED))
        assertEquals(1, countUnassignedGroup(sampleStudents))
    }

    @Test
    fun filterStudents_combinesAllFourFiltersAndSearchWithAnd() {
        val filtered = filterStudents(
            sampleStudents,
            CombinedFilterState(
                selectedGroup = GROUP_SCIENCE,
                selectedSection = "A",
                selectedStatus = PassStatusFilter.PASS,
                selectedCategoryKey = CATEGORY_MERIT,
                searchQuery = "০৪"
            )
        )
        assertEquals(1, filtered.size)
        assertEquals("নুসরাত জাহান", filtered.first().name)
    }

    @Test
    fun filterStudents_passAndFailDefinitionsRespectServerPassedFlag() {
        val passed = filterStudents(sampleStudents, CombinedFilterState(selectedStatus = PassStatusFilter.PASS))
        assertEquals(6, passed.size)
        assertTrue(passed.none { it.category == CATEGORY_NOT_PASSED })

        val failed = filterStudents(sampleStudents, CombinedFilterState(selectedStatus = PassStatusFilter.FAIL))
        assertEquals(2, failed.size)
        assertTrue(failed.all { it.category == CATEGORY_NOT_PASSED })

        val impossible = filterStudents(
            sampleStudents,
            CombinedFilterState(
                selectedStatus = PassStatusFilter.FAIL,
                selectedCategoryKey = CATEGORY_MERIT
            )
        )
        assertTrue(impossible.isEmpty())

        // If server marks SPECIAL_CONSIDERATION as passed=false, pass/fail follows it automatically
        val customCategories = listOf(
            ResultCategory(CATEGORY_MERIT, "মেধাতালিকা", "মেধা", true),
            ResultCategory(CATEGORY_SPECIAL_CONSIDERATION, "বিশেষ বিবেচনা", "বিশেষ", false),
            ResultCategory(CATEGORY_NOT_PASSED, "অনুত্তীর্ণ", "অনুত্তীর্ণ", false)
        )
        assertEquals(
            3,
            filterStudents(sampleStudents, CombinedFilterState(selectedStatus = PassStatusFilter.PASS), customCategories).size
        )
        assertEquals(
            5,
            filterStudents(sampleStudents, CombinedFilterState(selectedStatus = PassStatusFilter.FAIL), customCategories).size
        )
    }

    @Test
    fun filterStudents_searchMatchesNameOldRollAndNewRollInEnglishOrBengali() {
        assertEquals(
            listOf(15),
            filterStudents(sampleStudents, CombinedFilterState(searchQuery = "তানভীর")).map { it.oldRoll }
        )
        assertEquals(
            listOf(4),
            filterStudents(sampleStudents, CombinedFilterState(searchQuery = "০৪ক")).map { it.oldRoll }
        )
        val byNewRoll = filterStudents(sampleStudents, CombinedFilterState(searchQuery = "২"))
        assertTrue(byNewRoll.any { it.name == "নুসরাত জাহান" && it.newRoll == 2 })
    }

    @Test
    fun filterStudents_searchMatchesGroupRollTagsInBengaliEnglishCaseAndNoHyphen() {
        val extended = sampleStudents + (1..8).map { i ->
            SummaryStudent(100 + i, "A", "Extra $i", 700 - i, 0, 4.0, CATEGORY_MERIT, null, GROUP_SCIENCE)
        }
        val tags = computeGroupRollTags(extended)
        // Server order for বিজ্ঞান passed: B_15(1), A_4(2), B_2(3), A_101..A_107(4..10), A_108(11)
        assertEquals("S-১", tags["B_15"])
        assertEquals("S-১০", tags["A_107"])
        assertEquals("S-১১", tags["A_108"])

        assertEquals(
            listOf(15),
            filterStudents(extended, CombinedFilterState(searchQuery = "S-১"), groupRollTags = tags).map { it.oldRoll }
        )
        assertEquals(
            listOf(15),
            filterStudents(extended, CombinedFilterState(searchQuery = "S-1"), groupRollTags = tags).map { it.oldRoll }
        )
        assertEquals(
            listOf(15),
            filterStudents(extended, CombinedFilterState(searchQuery = "s1"), groupRollTags = tags).map { it.oldRoll }
        )
        assertEquals(
            listOf(15),
            filterStudents(extended, CombinedFilterState(searchQuery = "s-01"), groupRollTags = tags).map { it.oldRoll }
        )
        assertEquals(
            listOf(107),
            filterStudents(extended, CombinedFilterState(searchQuery = "S-10"), groupRollTags = tags).map { it.oldRoll }
        )
        assertEquals(
            listOf(3),
            filterStudents(extended, CombinedFilterState(searchQuery = "c-২"), groupRollTags = tags).map { it.oldRoll }
        )
        assertEquals(
            listOf(7),
            filterStudents(extended, CombinedFilterState(searchQuery = "A1"), groupRollTags = tags).map { it.oldRoll }
        )
        assertEquals(
            listOf(9, 3),
            filterStudents(extended, CombinedFilterState(searchQuery = "C-"), groupRollTags = tags).map { it.oldRoll }
        )
    }

    @Test
    fun buildFilteredCsv_includesCategoryLabelsAndEscapesCommas() {
        val allTags = computeGroupRollTags(sampleStudents)
        val business = filterStudents(
            sampleStudents,
            CombinedFilterState(selectedGroup = GROUP_BUSINESS),
            groupRollTags = allTags
        )
        val csv = buildFilteredCsv(business, DEFAULT_RESULT_CATEGORIES, allTags)
        val lines = csv.lines()

        assertEquals(
            "Group,Section,OldRoll,NewRoll,Name,TotalMarks,FailedCount,GPA,Category",
            lines[0]
        )
        assertEquals(
            "ব্যবসায় শিক্ষা,B,9,C-১,মেহেদী হাসান,760,0,4.50,মেধাতালিকা",
            lines[1]
        )
        assertEquals(
            "ব্যবসায় শিক্ষা,A,3,C-২,\"আরিফ, রহমান\",540,2,,বিশেষ বিবেচনা",
            lines[2]
        )

        val failedCsv = buildFilteredCsv(
            filterStudents(sampleStudents, CombinedFilterState(selectedStatus = PassStatusFilter.FAIL), groupRollTags = allTags),
            DEFAULT_RESULT_CATEGORIES,
            allTags
        )
        assertTrue(failedCsv.contains("বিজ্ঞান,A,11,,সাদিয়া ইসলাম"))
        assertTrue(failedCsv.contains("গ্রুপ অনির্ধারিত,B,21,,অজানা শিক্ষার্থী"))
        assertEquals("A_15", studentKey(SummaryStudent(15, "a", "x", 0, 0, null, CATEGORY_MERIT, null)))
    }

    @Test
    fun warningFormatting_capsRollsAt15AndHandlesAbsentWarningsLeniently() {
        val unsent = (1..10).map { roll ->
            Entry(roll, "A", 700, 0, 4.5, SyncState.DRAFT, 100L)
        }
        val missing = (1..8).map { roll ->
            MissingStudentWarning("B", roll, roll.toString(), "Student $roll")
        }
        val warnings = ResultWarnings(
            missingStudents = missing,
            badRows = listOf(BadRowWarning("A", 1, "1", "Duplicate roll"))
        )

        val (sample, overflow) = collectWarningRollSample(unsent, warnings, limit = 15)
        assertEquals(15, sample.size)
        // A_1 appears in both unsent and badRows so distinct total is 10 + 8 = 18
        assertEquals(3, overflow)

        assertEquals("", formatDocWarningMessage("", null))
        val docMsg = formatDocWarningMessage("এক পাতায় ঢোকেনি", warnings)
        assertTrue(docMsg.contains("এক পাতায় ঢোকেনি"))
        assertTrue(docMsg.contains("এন্ট্রি নেই (৮ জন)"))
        assertTrue(docMsg.contains("সন্দেহজনক সারি (১ টি)"))
        assertTrue(docMsg.contains("০১ক (Duplicate roll)"))
    }

    @Test
    fun formattingHelpers_produceExpectedBengaliOutput() {
        assertEquals("০৪খ", formatRollSection(4, "B"))
        assertEquals("১২ক", formatRollSection(12, "A"))
        assertEquals("-", formatGpa(null))
        assertEquals("৪.৯২", formatGpa(4.92))
        assertEquals("ফন্ট ১০.৫pt", formatFontSizeBengali(10.5))
        assertEquals("ফন্ট ১০pt", formatFontSizeBengali(10.0))
    }
}
