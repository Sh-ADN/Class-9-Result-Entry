package com.abutorab.resultentry.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.abutorab.resultentry.R

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CombinedResultScreen(
    onNavigateBack: () -> Unit,
    viewModel: CombinedResultViewModel = viewModel(factory = CombinedResultViewModelFactory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.clearSnackbarMessage()
        }
    }

    val openDoc: (String) -> Unit = { url ->
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    }

    val shareFilteredCsv: () -> Unit = {
        val csv = viewModel.buildCurrentCsv()
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Combined Result CSV")
            putExtra(Intent.EXTRA_TEXT, csv)
        }
        context.startActivity(Intent.createChooser(sendIntent, "CSV শেয়ার করুন"))
    }

    uiState.errorDialog?.let { error ->
        SelectableErrorAlertDialog(
            state = error,
            onDismiss = { viewModel.dismissErrorDialog() }
        )
    }

    uiState.generateConfirmDialog?.let { confirmState ->
        GenerateConfirmAlertDialog(
            state = confirmState,
            onConfirm = { viewModel.confirmGenerateDoc() },
            onDismiss = { viewModel.dismissGenerateConfirmDialog() }
        )
    }

    uiState.docWarningDialog?.let { warningState ->
        DocWarningAlertDialog(
            state = warningState,
            onOpenDoc = openDoc,
            onDismiss = { viewModel.dismissDocWarningDialog() }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.label_combined_result)) },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("combined_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = shareFilteredCsv,
                        enabled = uiState.orderedFilteredStudents.isNotEmpty(),
                        modifier = Modifier.testTag("share_csv_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "CSV শেয়ার করুন"
                        )
                    }
                    IconButton(
                        onClick = { viewModel.fetchSummary() },
                        enabled = !uiState.isLoading,
                        modifier = Modifier.testTag("refresh_summary_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "রিফ্রেশ"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (uiState.isLoading && !uiState.isLoaded) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            PullToRefreshBox(
                isRefreshing = uiState.isLoading,
                onRefresh = { viewModel.fetchSummary() },
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    item(key = "actions_bar") {
                        CombinedActionsBar(
                            isCompiling = uiState.isCompiling,
                            isGenerating = uiState.isGenerating,
                            docUrl = uiState.docUrl,
                            docFontSize = uiState.docFontSize,
                            onCompile = { viewModel.compileResults() },
                            onGenerateDoc = { viewModel.requestGenerateDoc() },
                            onOpenDoc = openDoc
                        )
                    }

                    item(key = "sync_status_warnings_strip") {
                        SyncStatusWarningsStrip(
                            unsentCount = uiState.unsentCount,
                            missingCount = uiState.missingCount,
                            badRowCount = uiState.badRowCount
                        )
                    }

                    if (uiState.unassignedGroupCount > 0) {
                        item(key = "missing_group_banner") {
                            MissingGroupWarningBanner(
                                unassignedCount = uiState.unassignedGroupCount,
                                onClick = { viewModel.filterToUnassignedGroup() }
                            )
                        }
                    }

                    if (uiState.isLoaded) {
                        item(key = "group_summary_section") {
                            GroupSummarySection(
                                groupSummaries = uiState.groupSummaries,
                                categories = uiState.categories,
                                totalStudents = uiState.totalStudents,
                                totalPassed = uiState.totalPassed,
                                totalFailed = uiState.totalFailed,
                                isExpanded = uiState.isSummaryExpanded,
                                currentFilter = uiState.filter,
                                onToggleExpanded = { viewModel.toggleSummaryExpanded() },
                                onApplySummaryFilter = { group, status, categoryKey ->
                                    viewModel.applyGroupSummaryFilter(group, status, categoryKey)
                                }
                            )
                        }

                        item(key = "filter_panel") {
                            CombinedFilterPanel(
                                filter = uiState.filter,
                                availableGroups = uiState.availableGroups,
                                categories = uiState.categories,
                                filteredCount = uiState.filteredCount,
                                totalStudents = uiState.totalStudents,
                                onSearchChange = { viewModel.setSearchQuery(it) },
                                onGroupSelect = { viewModel.setSelectedGroup(it) },
                                onSectionSelect = { viewModel.setSelectedSection(it) },
                                onStatusSelect = { viewModel.setSelectedStatus(it) },
                                onCategorySelect = { viewModel.setSelectedCategoryKey(it) },
                                onClearFilters = { viewModel.clearFilters() }
                            )
                            HorizontalDivider()
                        }

                        if (uiState.groupedStudents.isEmpty()) {
                            item(key = "empty_state") {
                                EmptyCombinedResultState(
                                    hasActiveFilters = uiState.filter.hasActiveFilters,
                                    onClearFilters = { viewModel.clearFilters() }
                                )
                            }
                        } else {
                            uiState.groupedStudents.forEach { section ->
                                stickyHeader(key = "group_header_${section.group}") {
                                    GroupStickyHeader(
                                        group = section.group,
                                        title = section.displayTitle,
                                        count = section.students.size
                                    )
                                }
                                itemsIndexed(
                                    items = section.students,
                                    key = { idx, student ->
                                        "${section.group}_${student.section}_${student.oldRoll}_$idx"
                                    }
                                ) { _, student ->
                                    StudentSummaryRow(
                                        student = student,
                                        categories = uiState.categories,
                                        groupRollTag = uiState.groupRollTags[studentKey(student)]
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
