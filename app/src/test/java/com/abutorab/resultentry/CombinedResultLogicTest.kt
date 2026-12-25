package com.abutorab.resultentry

import com.abutorab.resultentry.data.CATEGORY_1ST_CONSIDERATION
import com.abutorab.resultentry.data.CATEGORY_2ND_CONSIDERATION
import com.abutorab.resultentry.data.CATEGORY_MERIT
import com.abutorab.resultentry.data.CATEGORY_NOT_PASSED
import com.abutorab.resultentry.data.CATEGORY_SPECIAL_CONSIDERATION
import com.abutorab.resultentry.data.GROUP_BUSINESS
import com.abutorab.resultentry.data.GROUP_HUMANITIES
import com.abutorab.resultentry.data.GROUP_SCIENCE
import com.abutorab.resultentry.data.GROUP_UNASSIGNED
import com.abutorab.resultentry.data.BadRowWarning
import com.abutorab.resultentry.data.Entry
import com.abutorab.resultentry.data.MissingStudentWarning
import com.abutorab.resultentry.data.ResultWarnings
import com.abutorab.resultentry.data.SummaryStudent
import com.abutorab.resultentry.data.SyncState
import com.abutorab.resultentry.ui.CombinedFilterState
import com.abutorab.resultentry.ui.ListCategoryFilter
import com.abutorab.resultentry.ui.PassStatusFilter
import com.abutorab.resultentry.ui.availableGroupFilters
import com.abutorab.resultentry.ui.buildFilteredCsv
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
import com.abutorab.resultentry.ui.studentKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CombinedResultLogicTest {

    private val sampleStudents = listOf(
        // Intentionally out of roll order to verify server order is preserved inside same group + category
        SummaryStudent(15, "B", "তানভীর আহমেদ", 820, 0, 5.0, CATEGORY_MERIT, 1, GROUP_SCIENCE),
        SummaryStudent(4, "A", "নুসরাত জাহান", 805, 0, 4.92, CATEGORY_MERIT, 2, GROUP_SCIENCE),
        SummaryStudent(2, "B", "রাকিব হাসান", 610, 1, null, CATEGORY_1ST_CONSIDERATION, null, GROUP_SCIENCE),
        SummaryStudent(11, "A", "সাদিয়া ইসলাম", 420, 4, null, CATEGORY_NOT_PASSED, null, GROUP_SCIENCE),
        SummaryStudent(9, "B", "মেহেদী হাসান", 760, 0, 4.5, CATEGORY_MERIT, 1, GROUP_BUSINESS),
        SummaryStudent(3, "A", "আরিফ, রহমান", 540, 2, null, CATEGORY_2ND_CONSIDERATION, null, GROUP_BUSINESS),
        SummaryStudent(7, "A", "সুমাইয়া আক্তার", 510, 3, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_HUMANITIES),
        SummaryStudent(21, "B", "অজানা শিক্ষার্থী", 390, 5, null, CATEGORY_NOT_PASSED, null, GROUP_UNASSIGNED)
    )

    @Test
    fun computeGroupSummaries_countsFromStudentsListOnly() {
        val summaries = computeGroupSummaries(sampleStudents)
        assertEquals(
            listOf(GROUP_SCIENCE, GROUP_BUSINESS, GROUP_HUMANITIES, GROUP_UNASSIGNED),
            summaries.map { it.group }
        )

        val science = summaries[0]
        assertEquals(2, science.meritCount)
        assertEquals(1, science.specialCount)
        assertEquals(1, science.notPassedCount)
        assertEquals(4, science.totalCount)

        val business = summaries[1]
        assertEquals(1, business.meritCount)
        assertEquals(1, business.specialCount)
        assertEquals(0, business.notPassedCount)
        assertEquals(2, business.totalCount)

        val humanities = summaries[2]
        assertEquals(0, humanities.meritCount)
        assertEquals(1, humanities.specialCount)
        assertEquals(0, humanities.notPassedCount)
        assertEquals(1, humanities.totalCount)

        val unassigned = summaries[3]
        assertEquals(0, unassigned.meritCount)
        assertEquals(0, unassigned.specialCount)
        assertEquals(1, unassigned.notPassedCount)
        assertEquals(1, unassigned.totalCount)

        val withoutUnassigned = sampleStudents.filterNot { it.group == GROUP_UNASSIGNED }
        assertEquals(
            listOf(GROUP_SCIENCE, GROUP_BUSINESS, GROUP_HUMANITIES),
            computeGroupSummaries(withoutUnassigned).map { it.group }
        )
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
                selectedListCategory = ListCategoryFilter.MERIT,
                searchQuery = "০৪"
            )
        )
        assertEquals(1, filtered.size)
        assertEquals("নুসরাত জাহান", filtered.first().name)
    }

    @Test
    fun filterStudents_passAndFailDefinitionsMatchSpec() {
        val passed = filterStudents(sampleStudents, CombinedFilterState(selectedStatus = PassStatusFilter.PASS))
        assertEquals(6, passed.size)
        assertTrue(passed.none { it.category == CATEGORY_NOT_PASSED })

        val failed = filterStudents(sampleStudents, CombinedFilterState(selectedStatus = PassStatusFilter.FAIL))
        assertEquals(2, failed.size)
        assertTrue(failed.all { it.category == CATEGORY_NOT_PASSED })

        // AND between FAIL and MERIT yields empty
        val impossible = filterStudents(
            sampleStudents,
            CombinedFilterState(
                selectedStatus = PassStatusFilter.FAIL,
                selectedListCategory = ListCategoryFilter.MERIT
            )
        )
        assertTrue(impossible.isEmpty())

        // Legacy 1ST/2ND entries match SPECIAL_CONSIDERATION filter
        val special = filterStudents(
            sampleStudents,
            CombinedFilterState(selectedListCategory = ListCategoryFilter.SPECIAL_CONSIDERATION)
        )
        assertEquals(3, special.size)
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
    fun groupAndSortStudents_ranksSpecialExactUserExample_A6_A2_A3_A1_A4_A5() {
        val example = listOf(
            SummaryStudent(1, "A", "A1", 900, 3, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_SCIENCE),
            SummaryStudent(2, "A", "A2", 500, 1, null, CATEGORY_1ST_CONSIDERATION, null, GROUP_SCIENCE),
            SummaryStudent(3, "A", "A3", 700, 2, null, CATEGORY_2ND_CONSIDERATION, null, GROUP_SCIENCE),
            SummaryStudent(4, "A", "A4", 800, 4, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_SCIENCE),
            SummaryStudent(5, "A", "A5", 600, 6, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_SCIENCE),
            SummaryStudent(6, "A", "A6", 650, 1, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_SCIENCE)
        )

        val sections = groupAndSortStudents(example)
        assertEquals(1, sections.size)
        assertEquals(
            listOf("A6", "A2", "A3", "A1", "A4", "A5"),
            sections[0].students.map { it.name }
        )
    }

    @Test
    fun groupAndSortStudents_applies4PlusTieBreakers_lessFailedThenLowerRoll() {
        val tied = listOf(
            SummaryStudent(2, "A", "5F-R2", 600, 5, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_SCIENCE),
            SummaryStudent(10, "A", "4F-R10", 600, 4, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_SCIENCE),
            SummaryStudent(5, "A", "4F-R5", 600, 4, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_SCIENCE),
            SummaryStudent(1, "A", "6F-High", 650, 6, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_SCIENCE)
        )

        val sections = groupAndSortStudents(tied)
        assertEquals(
            listOf("6F-High", "4F-R5", "4F-R10", "5F-R2"),
            sections[0].students.map { it.name }
        )
    }

    @Test
    fun groupAndSortStudents_ordersGroupsAndCategoriesAndPreservesMeritServerOrder() {
        val shuffledCategories = listOf(
            SummaryStudent(11, "A", "ফেল ১", 400, 4, null, CATEGORY_NOT_PASSED, null, GROUP_SCIENCE),
            SummaryStudent(21, "B", "অজানা", 390, 5, null, CATEGORY_NOT_PASSED, null, GROUP_UNASSIGNED),
            SummaryStudent(30, "B", "মেধা র‍্যাংক ১", 850, 0, 5.0, CATEGORY_MERIT, 1, GROUP_SCIENCE),
            SummaryStudent(5, "A", "মেধা র‍্যাংক ২", 840, 0, 5.0, CATEGORY_MERIT, 2, GROUP_SCIENCE),
            SummaryStudent(18, "A", "বিশেষ ১", 620, 1, null, CATEGORY_1ST_CONSIDERATION, null, GROUP_SCIENCE),
            SummaryStudent(1, "B", "বিশেষ ২", 615, 1, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_SCIENCE),
            SummaryStudent(8, "A", "মানবিক ১", 700, 0, 4.2, CATEGORY_MERIT, 1, GROUP_HUMANITIES),
            SummaryStudent(9, "B", "ব্যবসায় ১", 750, 0, 4.6, CATEGORY_MERIT, 1, GROUP_BUSINESS)
        )

        val sections = groupAndSortStudents(shuffledCategories)
        assertEquals(
            listOf(GROUP_SCIENCE, GROUP_BUSINESS, GROUP_HUMANITIES, GROUP_UNASSIGNED),
            sections.map { it.group }
        )
        assertEquals(
            listOf("বিজ্ঞান", "ব্যবসায় শিক্ষা", "মানবিক", "অনির্ধারিত"),
            sections.map { it.displayTitle }
        )

        // Inside বিজ্ঞান: MERIT (30 then 5 - NOT re-sorted by roll!), then SPECIAL (18 then 1), then NOT_PASSED (11)
        val scienceRolls = sections[0].students.map { it.oldRoll }
        assertEquals(listOf(30, 5, 18, 1, 11), scienceRolls)
    }

    @Test
    fun computeGroupRollTags_numbersContinuouslyPerGroupAndExcludesNotPassedAndUnassigned() {
        val tags = computeGroupRollTags(sampleStudents)

        // বিজ্ঞান: merit (15B -> S-১, 4A -> S-২), special (2B -> S-৩), not passed (11A -> none)
        assertEquals("S-১", tags["B_15"])
        assertEquals("S-২", tags["A_4"])
        assertEquals("S-৩", tags["B_2"])
        assertNull(tags["A_11"])

        // ব্যবসায় শিক্ষা: merit (9B -> C-১), special (3A -> C-২)
        assertEquals("C-১", tags["B_9"])
        assertEquals("C-২", tags["A_3"])

        // মানবিক: special (7A -> A-১)
        assertEquals("A-১", tags["A_7"])

        // গ্রুপ অনির্ধারিত: none
        assertNull(tags["B_21"])
    }

    @Test
    fun computeGroupRollTags_preservesNumberingAndRespectsSpecialRankingOrder() {
        val groupStudents = listOf(
            SummaryStudent(10, "A", "Merit 1", 950, 0, 5.0, CATEGORY_MERIT, 1, GROUP_SCIENCE),
            SummaryStudent(1, "A", "Special 3F", 900, 3, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_SCIENCE),
            SummaryStudent(2, "A", "Special 1F Low", 500, 1, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_SCIENCE),
            SummaryStudent(6, "A", "Special 1F High", 650, 1, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_SCIENCE),
            SummaryStudent(9, "A", "Fail", 300, 7, null, CATEGORY_NOT_PASSED, null, GROUP_SCIENCE)
        )
        val tags = computeGroupRollTags(groupStudents)
        assertEquals("S-১", tags["A_10"])
        assertEquals("S-২", tags["A_6"])
        assertEquals("S-৩", tags["A_2"])
        assertEquals("S-৪", tags["A_1"])
        assertNull(tags["A_9"])

        // Filtering down to SPECIAL_CONSIDERATION keeps S-২/S-৩/S-৪ intact
        val specialOnly = filterStudents(
            groupStudents,
            CombinedFilterState(selectedListCategory = ListCategoryFilter.SPECIAL_CONSIDERATION),
            tags
        )
        val csv = buildFilteredCsv(specialOnly, tags)
        assertTrue(csv.contains("বিজ্ঞান,A,6,S-২,Special 1F High"))
        assertTrue(csv.contains("বিজ্ঞান,A,2,S-৩,Special 1F Low"))
        assertTrue(csv.contains("বিজ্ঞান,A,1,S-৪,Special 3F"))
    }

    @Test
    fun filterStudents_searchMatchesGroupRollTagsInBengaliEnglishCaseAndNoHyphen() {
        val extended = sampleStudents + (1..8).map { i ->
            SummaryStudent(100 + i, "A", "Extra $i", 700 - i, 0, 4.0, CATEGORY_MERIT, null, GROUP_SCIENCE)
        }
        val tags = computeGroupRollTags(extended)
        // Sanity check: S-1 and S-10 both exist
        assertEquals("S-১", tags["B_15"])
        assertEquals("S-১০", tags["A_108"])

        assertEquals(
            listOf(15),
            filterStudents(extended, CombinedFilterState(searchQuery = "S-১"), tags).map { it.oldRoll }
        )
        assertEquals(
            listOf(15),
            filterStudents(extended, CombinedFilterState(searchQuery = "S-1"), tags).map { it.oldRoll }
        )
        assertEquals(
            listOf(15),
            filterStudents(extended, CombinedFilterState(searchQuery = "s1"), tags).map { it.oldRoll }
        )
        assertEquals(
            listOf(15),
            filterStudents(extended, CombinedFilterState(searchQuery = "s-01"), tags).map { it.oldRoll }
        )
        assertEquals(
            listOf(108),
            filterStudents(extended, CombinedFilterState(searchQuery = "S-10"), tags).map { it.oldRoll }
        )
        assertEquals(
            listOf(3),
            filterStudents(extended, CombinedFilterState(searchQuery = "c-২"), tags).map { it.oldRoll }
        )
        assertEquals(
            listOf(7),
            filterStudents(extended, CombinedFilterState(searchQuery = "A1"), tags).map { it.oldRoll }
        )
        assertEquals(
            listOf(9, 3),
            filterStudents(extended, CombinedFilterState(searchQuery = "C-"), tags).map { it.oldRoll }
        )
    }

    @Test
    fun buildFilteredCsv_includesExactColumnsAndEscapesCommas() {
        val allTags = computeGroupRollTags(sampleStudents)
        val business = filterStudents(sampleStudents, CombinedFilterState(selectedGroup = GROUP_BUSINESS), allTags)
        val csv = buildFilteredCsv(business, allTags)
        val lines = csv.lines()

        assertEquals(
            "Group,Section,OldRoll,NewRoll,Name,TotalMarks,FailedCount,GPA,Category",
            lines[0]
        )
        assertEquals(
            "ব্যবসায় শিক্ষা,B,9,C-১,মেহেদী হাসান,760,0,4.50,MERIT",
            lines[1]
        )
        assertEquals(
            "ব্যবসায় শিক্ষা,A,3,C-২,\"আরিফ, রহমান\",540,2,,SPECIAL_CONSIDERATION",
            lines[2]
        )

        val failedCsv = buildFilteredCsv(
            filterStudents(sampleStudents, CombinedFilterState(selectedStatus = PassStatusFilter.FAIL), allTags),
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
