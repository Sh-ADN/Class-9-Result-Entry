package com.abutorab.resultentry

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.abutorab.resultentry.data.CATEGORY_MERIT
import com.abutorab.resultentry.data.CATEGORY_NOT_PASSED
import com.abutorab.resultentry.data.CATEGORY_SPECIAL_CONSIDERATION
import com.abutorab.resultentry.data.GROUP_SCIENCE
import com.abutorab.resultentry.data.ResultCategory
import com.abutorab.resultentry.data.SummaryStudent
import com.abutorab.resultentry.ui.CombinedFilterPanel
import com.abutorab.resultentry.ui.CombinedFilterState
import com.abutorab.resultentry.ui.GroupSummarySection
import com.abutorab.resultentry.ui.PassStatusFilter
import com.abutorab.resultentry.ui.computeGroupSummaries
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-mdpi")
class CombinedResultCategoriesUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val fourCategories = listOf(
        ResultCategory(CATEGORY_MERIT, "মেধাতালিকা", "মেধা", true),
        ResultCategory("HONOURS", "সম্মানসূচক", "সম্মান", true),
        ResultCategory(CATEGORY_SPECIAL_CONSIDERATION, "বিশেষ বিবেচনা", "বিশেষ", true),
        ResultCategory(CATEGORY_NOT_PASSED, "অনুত্তীর্ণ", "অনুত্তীর্ণ", false)
    )

    private val fourCategoryStudents = listOf(
        SummaryStudent(1, "A", "Student 1", 900, 0, 5.0, CATEGORY_MERIT, null, GROUP_SCIENCE),
        SummaryStudent(2, "A", "Student 2", 820, 0, 4.75, "HONOURS", null, GROUP_SCIENCE),
        SummaryStudent(3, "B", "Student 3", 600, 1, null, CATEGORY_SPECIAL_CONSIDERATION, null, GROUP_SCIENCE),
        SummaryStudent(4, "B", "Student 4", 350, 5, null, CATEGORY_NOT_PASSED, null, GROUP_SCIENCE)
    )

    @Test
    fun fourthCategory_rendersSummaryCardCellAndDispatchesKey() {
        val summaries = computeGroupSummaries(fourCategoryStudents, fourCategories)
        var appliedCategoryFromCard: String? = null

        composeTestRule.setContent {
            MaterialTheme {
                GroupSummarySection(
                    groupSummaries = summaries,
                    categories = fourCategories,
                    totalStudents = fourCategoryStudents.size,
                    totalPassed = 3,
                    totalFailed = 1,
                    isExpanded = true,
                    currentFilter = CombinedFilterState(),
                    onToggleExpanded = {},
                    onApplySummaryFilter = { _, status, categoryKey ->
                        assertEquals(PassStatusFilter.ALL, status)
                        appliedCategoryFromCard = categoryKey
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("summary_cell_${GROUP_SCIENCE}_HONOURS")
            .assertIsDisplayed()
            .performClick()
        assertEquals("HONOURS", appliedCategoryFromCard)
    }

    @Test
    fun fourthCategory_rendersFilterChipAndDispatchesKey() {
        var selectedCategoryFromChip: String? = null

        composeTestRule.setContent {
            MaterialTheme {
                CombinedFilterPanel(
                    filter = CombinedFilterState(),
                    availableGroups = listOf(GROUP_SCIENCE),
                    categories = fourCategories,
                    filteredCount = fourCategoryStudents.size,
                    totalStudents = fourCategoryStudents.size,
                    onSearchChange = {},
                    onGroupSelect = {},
                    onSectionSelect = {},
                    onStatusSelect = {},
                    onCategorySelect = { selectedCategoryFromChip = it },
                    onClearFilters = {}
                )
            }
        }

        composeTestRule.onNodeWithText("সম্মানসূচক")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertEquals("HONOURS", selectedCategoryFromChip)
    }

    @Test
    fun sixCategories_allRenderInSummaryCardOnSmallPhone() {
        val categories = listOf(
            ResultCategory(CATEGORY_MERIT, "মেধাতালিকা", "মেধা", true),
            ResultCategory("DISTINCTION", "বিশিষ্ট", "বিশিষ্ট", true),
            ResultCategory("CAT_3", "ক্যাটাগরি ৩", "ক্যাটা৩", true),
            ResultCategory("CAT_4", "ক্যাটাগরি ৪", "ক্যাটা৪", true),
            ResultCategory("CAT_5", "ক্যাটাগরি ৫", "ক্যাটা৫", false),
            ResultCategory(CATEGORY_NOT_PASSED, "অনুত্তীর্ণ", "ফেল", false)
        )
        val summaries = computeGroupSummaries(
            listOf(SummaryStudent(1, "A", "S1", 800, 0, 5.0, CATEGORY_MERIT, null, GROUP_SCIENCE)),
            categories
        )

        composeTestRule.setContent {
            MaterialTheme {
                GroupSummarySection(
                    groupSummaries = summaries,
                    categories = categories,
                    totalStudents = 1,
                    totalPassed = 1,
                    totalFailed = 0,
                    isExpanded = true,
                    currentFilter = CombinedFilterState(),
                    onToggleExpanded = {},
                    onApplySummaryFilter = { _, _, _ -> }
                )
            }
        }

        categories.forEach { category ->
            composeTestRule.onNodeWithTag("summary_cell_${GROUP_SCIENCE}_${category.key}")
                .assertIsDisplayed()
        }
    }
}
