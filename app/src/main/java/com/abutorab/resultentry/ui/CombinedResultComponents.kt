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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abutorab.resultentry.data.CATEGORY_MERIT
import com.abutorab.resultentry.data.CATEGORY_NOT_PASSED
import com.abutorab.resultentry.data.CATEGORY_SPECIAL_CONSIDERATION
import com.abutorab.resultentry.data.GROUP_BUSINESS
import com.abutorab.resultentry.data.GROUP_HUMANITIES
import com.abutorab.resultentry.data.GROUP_SCIENCE
import com.abutorab.resultentry.data.GROUP_UNASSIGNED
import com.abutorab.resultentry.data.SummaryStudent

private data class CategoryColors(
    val container: Color,
    val content: Color
)

@Composable
private fun categoryColors(category: String): CategoryColors {
    val isDark = isSystemInDarkTheme()
    return when (canonicalCategory(category)) {
        CATEGORY_MERIT -> if (isDark) {
            CategoryColors(Color(0xFF163622), Color(0xFF81C784))
        } else {
            CategoryColors(Color(0xFFE8F5E9), Color(0xFF1B5E20))
        }

        CATEGORY_SPECIAL_CONSIDERATION -> if (isDark) {
            CategoryColors(Color(0xFF2E163B), Color(0xFFCE93D8))
        } else {
            CategoryColors(Color(0xFFF3E5F5), Color(0xFF6A1B9A))
        }

        CATEGORY_NOT_PASSED -> if (isDark) {
            CategoryColors(Color(0xFF3B181A), Color(0xFFEF9A9A))
        } else {
            CategoryColors(Color(0xFFFFEBEE), Color(0xFFB71C1C))
        }

        else -> CategoryColors(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun groupAccentColor(group: String): Color {
    val isDark = isSystemInDarkTheme()
    return when (canonicalGroup(group)) {
        GROUP_SCIENCE -> MaterialTheme.colorScheme.primary
        GROUP_BUSINESS -> MaterialTheme.colorScheme.secondary
        GROUP_HUMANITIES -> if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
        GROUP_UNASSIGNED -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.tertiary
    }
}

@Composable
private fun groupRollTagColors(group: String): CategoryColors {
    val isDark = isSystemInDarkTheme()
    return when (canonicalGroup(group)) {
        GROUP_SCIENCE -> CategoryColors(
            container = MaterialTheme.colorScheme.primary,
            content = MaterialTheme.colorScheme.onPrimary
        )

        GROUP_BUSINESS -> CategoryColors(
            container = MaterialTheme.colorScheme.secondary,
            content = MaterialTheme.colorScheme.onSecondary
        )

        GROUP_HUMANITIES -> if (isDark) {
            CategoryColors(Color(0xFFFBBF24), Color(0xFF1F1600))
        } else {
            CategoryColors(Color(0xFFB45309), Color.White)
        }

        else -> CategoryColors(
            container = groupAccentColor(group),
            content = MaterialTheme.colorScheme.onPrimary
        )
    }
}

@Composable
fun CombinedActionsBar(
    isCompiling: Boolean,
    isGenerating: Boolean,
    docUrl: String?,
    docFontSize: Double?,
    onCompile: () -> Unit,
    onGenerateDoc: () -> Unit,
    onOpenDoc: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilledTonalButton(
                onClick = onCompile,
                enabled = !isCompiling && !isGenerating,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("compile_results_button")
            ) {
                if (isCompiling) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                } else {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Compile Results", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            Button(
                onClick = onGenerateDoc,
                enabled = !isGenerating && !isCompiling,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("generate_doc_button")
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                } else {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Generate Result Doc", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (docUrl != null) {
            OutlinedButton(
                onClick = { onOpenDoc(docUrl) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("view_doc_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("View Result Doc")
                if (docFontSize != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = formatFontSizeBengali(docFontSize),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SyncStatusWarningsStrip(
    unsentCount: Int,
    missingCount: Int?,
    badRowCount: Int?
) {
    val hasWarning = unsentCount > 0 || (missingCount ?: 0) > 0 || (badRowCount ?: 0) > 0
    val isDark = isSystemInDarkTheme()
    val bgColor = if (hasWarning) {
        if (isDark) Color(0xFF3E2723) else Color(0xFFFFF3E0)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val borderColor = if (hasWarning) {
        if (isDark) Color(0xFFFFB74D).copy(alpha = 0.6f) else Color(0xFFE65100).copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    }
    val contentColor = if (hasWarning) {
        if (isDark) Color(0xFFFFE0B2) else Color(0xFFBF360C)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val parts = buildList {
        add("এই ফোনে আনসেন্ট: ${unsentCount.toBengali()}")
        if (missingCount != null) add("এন্ট্রি নেই: ${missingCount.toBengali()}")
        if (badRowCount != null) add("সন্দেহজনক সারি: ${badRowCount.toBengali()}")
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .testTag("combined_warnings_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (hasWarning) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "সতর্কতা",
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = parts.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (hasWarning) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = contentColor
            )
        }
    }
}

@Composable
fun MissingGroupWarningBanner(
    unassignedCount: Int,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .testTag("missing_group_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "সতর্কতা",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "${unassignedCount.toBengali()} জনের গ্রুপ দেওয়া নেই — শিটের Roster-এর Group কলামে দিন",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "ফিল্টার করুন",
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun GroupSummarySection(
    groupSummaries: List<GroupSummary>,
    totalStudents: Int,
    totalPassed: Int,
    totalFailed: Int,
    isExpanded: Boolean,
    currentFilter: CombinedFilterState,
    onToggleExpanded: () -> Unit,
    onApplySummaryFilter: (String, PassStatusFilter, ListCategoryFilter) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        Surface(
            onClick = onToggleExpanded,
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("summary_toggle_header")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Assessment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "গ্রুপভিত্তিক সারসংক্ষেপ",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!isExpanded && totalStudents > 0) {
                        Text(
                            text = "· মোট ${totalStudents.toBengali()} (পাস ${totalPassed.toBengali()}, ফেল ${totalFailed.toBengali()})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isExpanded) "সারসংক্ষেপ লুকান" else "সারসংক্ষেপ দেখান",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Column(
                modifier = Modifier.padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                groupSummaries.forEach { summary ->
                    GroupSummaryCard(
                        summary = summary,
                        currentFilter = currentFilter,
                        onApplyFilter = onApplySummaryFilter
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupSummaryCard(
    summary: GroupSummary,
    currentFilter: CombinedFilterState,
    onApplyFilter: (String, PassStatusFilter, ListCategoryFilter) -> Unit
) {
    val accent = groupAccentColor(summary.group)
    val isThisGroup = currentFilter.selectedGroup == summary.group && currentFilter.selectedSection == null
    val isTotalSelected = isThisGroup &&
        currentFilter.selectedStatus == PassStatusFilter.ALL &&
        currentFilter.selectedListCategory == ListCategoryFilter.ALL

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Text(
                        text = summary.group,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isTotalSelected) accent else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable {
                            onApplyFilter(summary.group, PassStatusFilter.ALL, ListCategoryFilter.ALL)
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "মোট ${summary.totalCount.toBengali()}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isTotalSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SummaryCountCell(
                    label = "মেধা",
                    count = summary.meritCount,
                    colors = categoryColors(CATEGORY_MERIT),
                    isSelected = isThisGroup && currentFilter.selectedListCategory == ListCategoryFilter.MERIT,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onApplyFilter(summary.group, PassStatusFilter.ALL, ListCategoryFilter.MERIT)
                    }
                )
                SummaryCountCell(
                    label = "বিশেষ",
                    count = summary.specialCount,
                    colors = categoryColors(CATEGORY_SPECIAL_CONSIDERATION),
                    isSelected = isThisGroup && currentFilter.selectedListCategory == ListCategoryFilter.SPECIAL_CONSIDERATION,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onApplyFilter(summary.group, PassStatusFilter.ALL, ListCategoryFilter.SPECIAL_CONSIDERATION)
                    }
                )
                SummaryCountCell(
                    label = "অনুত্তীর্ণ",
                    count = summary.notPassedCount,
                    colors = categoryColors(CATEGORY_NOT_PASSED),
                    isSelected = isThisGroup &&
                        currentFilter.selectedStatus == PassStatusFilter.FAIL &&
                        currentFilter.selectedListCategory == ListCategoryFilter.ALL,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onApplyFilter(summary.group, PassStatusFilter.FAIL, ListCategoryFilter.ALL)
                    }
                )
            }
        }
    }
}

@Composable
private fun SummaryCountCell(
    label: String,
    count: Int,
    colors: CategoryColors,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (isSelected) colors.content else colors.container
    val fg = if (isSelected) MaterialTheme.colorScheme.surface else colors.content
    val borderColor = if (isSelected) colors.content else colors.content.copy(alpha = 0.25f)

    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = count.toBengali(),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun CombinedFilterPanel(
    filter: CombinedFilterState,
    availableGroups: List<String>,
    filteredCount: Int,
    totalStudents: Int,
    onSearchChange: (String) -> Unit,
    onGroupSelect: (String?) -> Unit,
    onSectionSelect: (String?) -> Unit,
    onStatusSelect: (PassStatusFilter) -> Unit,
    onListCategorySelect: (ListCategoryFilter) -> Unit,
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
            ListCategoryFilter.entries.forEach { entry ->
                SingleSelectFilterChip(
                    label = entry.label,
                    selected = filter.selectedListCategory == entry,
                    onClick = { onListCategorySelect(entry) }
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

@Composable
fun GroupStickyHeader(
    group: String,
    title: String,
    count: Int
) {
    val accent = groupAccentColor(group)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(18.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(accent)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "${count.toBengali()} জন",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentSummaryRow(
    student: SummaryStudent,
    groupRollTag: String? = null
) {
    val colors = categoryColors(student.category)
    val categoryText = categoryLabel(student.category)
    val tagColors = groupRollTagColors(student.group)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (groupRollTag != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = tagColors.container,
                            modifier = Modifier.testTag("student_roll_tag_${student.section}_${student.oldRoll}")
                        ) {
                            Text(
                                text = groupRollTag,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = tagColors.content,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = formatRollSection(student.oldRoll, student.section),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = colors.container
                    ) {
                        Text(
                            text = categoryText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.content,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = student.name,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "নম্বর ${student.totalMarks.toBengali()}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "ফেল ${student.failedCount.toBengali()} · GPA ${formatGpa(student.gpa)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (student.failedCount > 0) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

@Composable
fun EmptyCombinedResultState(
    hasActiveFilters: Boolean,
    onClearFilters: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 40.dp)
            .testTag("empty_result_state"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.SearchOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(44.dp)
        )
        Text(
            text = "কেউ নেই",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = if (hasActiveFilters) {
                "নির্বাচিত ফিল্টার বা অনুসন্ধানের সাথে কোনো শিক্ষার্থী মেলেনি।"
            } else {
                "এখনো কোনো ফলাফল পাওয়া যায়নি।"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (hasActiveFilters) {
            Spacer(modifier = Modifier.height(4.dp))
            FilledTonalButton(
                onClick = onClearFilters,
                modifier = Modifier.testTag("empty_clear_filters_button")
            ) {
                Icon(
                    imageVector = Icons.Default.FilterAltOff,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("ফিল্টার মুছুন")
            }
        }
    }
}

@Composable
fun GenerateConfirmAlertDialog(
    state: GenerateConfirmDialogState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = "রেজাল্ট ডক তৈরি করবেন?",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "নিচের বিষয়গুলো এখনো বাকি বা সন্দেহজনক আছে:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "• এই ফোনে আনসেন্ট: ${state.unsentCount.toBengali()}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (state.unsentCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (state.missingCount != null) {
                        Text(
                            text = "• এন্ট্রি নেই: ${state.missingCount.toBengali()}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (state.missingCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (state.badRowCount != null) {
                        Text(
                            text = "• সন্দেহজনক সারি: ${state.badRowCount.toBengali()}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (state.badRowCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (state.sampleRolls.isNotEmpty()) {
                    val moreText = if (state.overflowCount > 0) " ... আরও ${state.overflowCount.toBengali()} টি" else ""
                    Text(
                        text = "রোল: ${state.sampleRolls.joinToString(", ")}$moreText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_generate_doc_button")
            ) {
                Text("তবুও তৈরি করুন")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_generate_doc_button")
            ) {
                Text("ফিরে যান")
            }
        }
    )
}

@Composable
fun DocWarningAlertDialog(
    state: DocWarningDialogState,
    onOpenDoc: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = "রেজাল্ট ডক তৈরি হয়েছে",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.fontSize != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = formatFontSizeBengali(state.fontSize),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                SelectionContainer {
                    Text(
                        text = state.warning,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onOpenDoc(state.docUrl)
                }
            ) {
                Text("View Result Doc")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("ঠিক আছে")
            }
        }
    )
}

@Composable
fun SelectableErrorAlertDialog(
    state: ErrorDialogState,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = state.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                SelectionContainer {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("ঠিক আছে")
            }
        }
    )
}
