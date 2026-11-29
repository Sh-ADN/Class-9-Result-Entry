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
import com.abutorab.resultentry.data.SummaryStudent
import com.abutorab.resultentry.ui.CombinedFilterState
import com.abutorab.resultentry.ui.ListCategoryFilter
import com.abutorab.resultentry.ui.PassStatusFilter
import com.abutorab.resultentry.ui.availableGroupFilters
import com.abutorab.resultentry.ui.buildFilteredCsv
import com.abutorab.resultentry.ui.computeGroupSummaries
import com.abutorab.resultentry.ui.countUnassignedGroup
import com.abutorab.resultentry.ui.filterStudents
import com.abutorab.resultentry.ui.formatFontSizeBengali
import com.abutorab.resultentry.ui.formatGpa
import com.abutorab.resultentry.ui.formatRollSection
import com.abutorab.resultentry.ui.groupAndSortStudents
import org.junit.Assert.assertEquals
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
        assertEquals(listOf(GROUP_SCIENCE, GROUP_BUSINESS, GROUP_HUMANITIES), summaries.map { it.group })

        val science = summaries[0]
        assertEquals(2, science.meritCount)
        assertEquals(1, science.firstCount)
        assertEquals(0, science.secondCount)
        assertEquals(0, science.specialCount)
        assertEquals(1, science.notPassedCount)
        assertEquals(4, science.totalCount)

        val business = summaries[1]
        assertEquals(1, business.meritCount)
        assertEquals(0, business.firstCount)
        assertEquals(1, business.secondCount)
        assertEquals(0, business.specialCount)
        assertEquals(0, business.notPassedCount)
        assertEquals(2, business.totalCount)

        val humanities = summaries[2]
        assertEquals(0, humanities.meritCount)
        assertEquals(0, humanities.firstCount)
        assertEquals(0, humanities.secondCount)
        assertEquals(1, humanities.specialCount)
        assertEquals(0, humanities.notPassedCount)
        assertEquals(1, humanities.totalCount)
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
        // New roll 2 matches Nusrat (oldRoll 4, newRoll 2) plus oldRolls containing 2 (2, 21)
        val byNewRoll = filterStudents(sampleStudents, CombinedFilterState(searchQuery = "২"))
        assertTrue(byNewRoll.any { it.name == "নুসরাত জাহান" && it.newRoll == 2 })
    }

    @Test
    fun groupAndSortStudents_ordersGroupsAndCategoriesAndPreservesServerOrderWithinCategory() {
        val shuffledCategories = listOf(
            SummaryStudent(11, "A", "ফেল ১", 400, 4, null, CATEGORY_NOT_PASSED, null, GROUP_SCIENCE),
            SummaryStudent(21, "B", "অজানা", 390, 5, null, CATEGORY_NOT_PASSED, null, GROUP_UNASSIGNED),
            SummaryStudent(30, "B", "মেধা র‍্যাংক ১", 850, 0, 5.0, CATEGORY_MERIT, 1, GROUP_SCIENCE),
            SummaryStudent(5, "A", "মেধা র‍্যাংক ২", 840, 0, 5.0, CATEGORY_MERIT, 2, GROUP_SCIENCE),
            SummaryStudent(18, "A", "১ম বিবেচনা ১", 620, 1, null, CATEGORY_1ST_CONSIDERATION, null, GROUP_SCIENCE),
            SummaryStudent(1, "B", "১ম বিবেচনা ২", 615, 1, null, CATEGORY_1ST_CONSIDERATION, null, GROUP_SCIENCE),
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

        // Inside বিজ্ঞান: MERIT (30 then 5 - NOT re-sorted by roll!), then 1ST (18 then 1), then NOT_PASSED (11)
        val scienceRolls = sections[0].students.map { it.oldRoll }
        assertEquals(listOf(30, 5, 18, 1, 11), scienceRolls)
    }

    @Test
    fun buildFilteredCsv_includesExactColumnsAndEscapesCommas() {
        val business = filterStudents(sampleStudents, CombinedFilterState(selectedGroup = GROUP_BUSINESS))
        val csv = buildFilteredCsv(business)
        val lines = csv.lines()

        assertEquals(
            "Group,Section,OldRoll,NewRoll,Name,TotalMarks,FailedCount,GPA,Category",
            lines[0]
        )
        assertEquals(
            "ব্যবসায় শিক্ষা,B,9,1,মেহেদী হাসান,760,0,4.50,MERIT",
            lines[1]
        )
        assertEquals(
            "ব্যবসায় শিক্ষা,A,3,,\"আরিফ, রহমান\",540,2,,2ND_CONSIDERATION",
            lines[2]
        )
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
