package com.abutorab.resultentry.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abutorab.resultentry.R
import com.abutorab.resultentry.data.CATEGORY_MERIT
import com.abutorab.resultentry.data.CATEGORY_NOT_PASSED
import com.abutorab.resultentry.data.CATEGORY_SPECIAL_CONSIDERATION
import com.abutorab.resultentry.data.GROUP_BUSINESS
import com.abutorab.resultentry.data.GROUP_HUMANITIES
import com.abutorab.resultentry.data.GROUP_SCIENCE
import com.abutorab.resultentry.data.GROUP_UNASSIGNED
import com.abutorab.resultentry.data.ResultCategory
import com.abutorab.resultentry.data.SummaryStudent


@Composable
fun CombinedFilterPanel(
    filter: CombinedFilterState,
    availableGroups: List<String>,
    categories: List<ResultCategory>,
    filteredCount: Int,
    totalStudents: Int,
    onSearchChange: (String) -> Unit,
    onGroupSelect: (String?) -> Unit,
    onSectionSelect: (String?) -> Unit,
    onStatusSelect: (PassStatusFilter) -> Unit,
    onCategorySelect: (String?) -> Unit,
    onClearFilters: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Search bar
        BasicTextField(
            value = filter.searchQuery,
            onValueChange = onSearchChange,
            singleLine = true,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .testTag("combined_search_input"),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                            RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "অনুসন্ধান",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (filter.searchQuery.isEmpty()) {
                                Text(
                                    text = "নাম, পুরাতন রোল বা S-১/C-১/A-১ খুঁজুন...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                        if (filter.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchChange("") },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("clear_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "অনুসন্ধান মুছুন",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        )

        // Row 1: গ্রুপ
        FilterChipRow(label = "গ্রুপ") {
            SingleSelectFilterChip(
                label = "সব",
                selected = filter.selectedGroup == null,
                onClick = { onGroupSelect(null) }
            )
            availableGroups.forEach { group ->
                SingleSelectFilterChip(
                    label = group,
                    selected = filter.selectedGroup == group,
                    onClick = { onGroupSelect(group) }
                )
            }
        }

        // Row 2: শাখা
        FilterChipRow(label = "শাখা") {
            SingleSelectFilterChip(
                label = "সব",
                selected = filter.selectedSection == null,
                onClick = { onSectionSelect(null) }
            )
            SingleSelectFilterChip(
                label = "ক",
                selected = filter.selectedSection == "A",
                onClick = { onSectionSelect("A") }
            )
            SingleSelectFilterChip(
                label = "খ",
                selected = filter.selectedSection == "B",
                onClick = { onSectionSelect("B") }
            )
        }

        // Row 3: অবস্থা
        FilterChipRow(label = "অবস্থা") {
            SingleSelectFilterChip(
                label = "সব",
                selected = filter.selectedStatus == PassStatusFilter.ALL,
                onClick = { onStatusSelect(PassStatusFilter.ALL) }
            )
            SingleSelectFilterChip(
                label = "পাস",
                selected = filter.selectedStatus == PassStatusFilter.PASS,
                onClick = { onStatusSelect(PassStatusFilter.PASS) }
            )
            SingleSelectFilterChip(
                label = "ফেল",
                selected = filter.selectedStatus == PassStatusFilter.FAIL,
                onClick = { onStatusSelect(PassStatusFilter.FAIL) }
            )
        }

        // Row 4: তালিকা
        FilterChipRow(label = "তালিকা") {
            SingleSelectFilterChip(
                label = "সব",
                selected = filter.selectedCategoryKey == null,
                onClick = { onCategorySelect(null) }
            )
            categories.forEach { category ->
                SingleSelectFilterChip(
                    label = category.label,
                    selected = filter.selectedCategoryKey == category.key,
                    onClick = { onCategorySelect(category.key) }
                )
            }
        }

        // Count & Clear bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "দেখাচ্ছে ${filteredCount.toBengali()} / মোট ${totalStudents.toBengali()}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("result_count_text")
            )

            TextButton(
                onClick = onClearFilters,
                enabled = filter.hasActiveFilters,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier.testTag("clear_filters_button")
            ) {
                Icon(
                    imageVector = Icons.Default.FilterAltOff,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("ফিল্টার মুছুন")
            }
        }
    }
}

@Composable
private fun FilterChipRow(
    label: String,
    chips: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(44.dp)
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            chips()
        }
    }
}

@Composable
private fun SingleSelectFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    )
}

