package com.abutorab.resultentry.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.abutorab.resultentry.MyApplication
import com.abutorab.resultentry.data.DEFAULT_RESULT_CATEGORIES
import com.abutorab.resultentry.data.Entry
import com.abutorab.resultentry.data.GROUP_UNASSIGNED
import com.abutorab.resultentry.data.NetworkManager
import com.abutorab.resultentry.data.ResultCategory
import com.abutorab.resultentry.data.ResultRepository
import com.abutorab.resultentry.data.ResultWarnings
import com.abutorab.resultentry.data.SummaryResponse
import com.abutorab.resultentry.data.SummaryStudent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ErrorDialogState(
    val title: String,
    val message: String
)

data class DocWarningDialogState(
    val warning: String,
    val fontSize: Double?,
    val docUrl: String
)

data class GenerateConfirmDialogState(
    val unsentCount: Int,
    val missingCount: Int?,
    val badRowCount: Int?,
    val sampleRolls: List<String>,
    val overflowCount: Int
)

data class CombinedResultUiState(
    val isLoaded: Boolean = false,
    val isLoading: Boolean = false,
    val isCompiling: Boolean = false,
    val isGenerating: Boolean = false,
    val docUrl: String? = null,
    val docFontSize: Double? = null,
    val filter: CombinedFilterState = CombinedFilterState(),
    val isSummaryExpanded: Boolean = true,
    val categories: List<ResultCategory> = DEFAULT_RESULT_CATEGORIES,
    val groupSummaries: List<GroupSummary> = STANDARD_GROUPS.map {
        GroupSummary(it, emptyMap(), 0)
    },
    val availableGroups: List<String> = STANDARD_GROUPS,
    val unassignedGroupCount: Int = 0,
    val totalStudents: Int = 0,
    val totalPassed: Int = 0,
    val totalFailed: Int = 0,
    val groupedStudents: List<StudentGroupSection> = emptyList(),
    val orderedFilteredStudents: List<SummaryStudent> = emptyList(),
    val groupRollTags: Map<String, String> = emptyMap(),
    val unsentEntries: List<Entry> = emptyList(),
    val serverWarnings: ResultWarnings? = null,
    val generateConfirmDialog: GenerateConfirmDialogState? = null,
    val errorDialog: ErrorDialogState? = null,
    val docWarningDialog: DocWarningDialogState? = null,
    val snackbarMessage: String? = null
) {
    val filteredCount: Int
        get() = orderedFilteredStudents.size

    val unsentCount: Int
        get() = unsentEntries.size

    val missingCount: Int?
        get() = serverWarnings?.missingStudents?.size

    val badRowCount: Int?
        get() = serverWarnings?.badRows?.size

    val hasPreGenerateWarnings: Boolean
        get() = unsentCount > 0 || (missingCount ?: 0) > 0 || (badRowCount ?: 0) > 0
}

private data class OperationState(
    val isLoading: Boolean = false,
    val isCompiling: Boolean = false,
    val isGenerating: Boolean = false,
    val docUrl: String? = null,
    val docFontSize: Double? = null
)

private data class DialogState(
    val generateConfirmDialog: GenerateConfirmDialogState? = null,
    val errorDialog: ErrorDialogState? = null,
    val docWarningDialog: DocWarningDialogState? = null,
    val snackbarMessage: String? = null
)

class CombinedResultViewModel(
    private val networkManager: NetworkManager,
    private val repository: ResultRepository
) : ViewModel() {

    private val _summary = MutableStateFlow<SummaryResponse?>(null)
    private val _filter = MutableStateFlow(CombinedFilterState())
    private val _isSummaryExpanded = MutableStateFlow(true)
    private val _operation = MutableStateFlow(OperationState())
    private val _dialogs = MutableStateFlow(DialogState())
    private val _unsentEntries: StateFlow<List<Entry>> = repository.getUnsentEntriesFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val uiState: StateFlow<CombinedResultUiState> = combine(
        combine(_summary, _unsentEntries) { summary, unsent -> summary to unsent },
        _filter,
        _isSummaryExpanded,
        _operation,
        _dialogs
    ) { (summary, unsentEntries), filter, isSummaryExpanded, operation, dialogs ->
        val students = summary?.students.orEmpty()
        val categories = resolveCategories(summary?.categories ?: DEFAULT_RESULT_CATEGORIES)
        val unassignedCount = countUnassignedGroup(students)
        val availableGroups = availableGroupFilters(students)
        // Reset group/category filters if a refresh removed them.
        val effectiveFilter = filter.copy(
            selectedGroup = if (filter.selectedGroup == GROUP_UNASSIGNED && unassignedCount == 0) {
                null
            } else {
                filter.selectedGroup
            },
            selectedCategoryKey = if (
                filter.selectedCategoryKey != null &&
                categories.none { it.key == filter.selectedCategoryKey }
            ) {
                null
            } else {
                filter.selectedCategoryKey
            }
        )
        val groupRollTags = computeGroupRollTags(students, categories)
        val filtered = filterStudents(students, effectiveFilter, categories, groupRollTags)
        val grouped = groupAndSortStudents(filtered)
        val orderedFiltered = grouped.flatMap { it.students }

        CombinedResultUiState(
            isLoaded = summary != null,
            isLoading = operation.isLoading,
            isCompiling = operation.isCompiling,
            isGenerating = operation.isGenerating,
            docUrl = operation.docUrl,
            docFontSize = operation.docFontSize,
            filter = effectiveFilter,
            isSummaryExpanded = isSummaryExpanded,
            categories = categories,
            groupSummaries = computeGroupSummaries(students, categories),
            availableGroups = availableGroups,
            unassignedGroupCount = unassignedCount,
            totalStudents = students.size,
            totalPassed = students.count { isPassCategory(it.category, categories) },
            totalFailed = students.count { isFailCategory(it.category, categories) },
            groupedStudents = grouped,
            orderedFilteredStudents = orderedFiltered,
            groupRollTags = groupRollTags,
            unsentEntries = unsentEntries,
            serverWarnings = summary?.warnings,
            generateConfirmDialog = dialogs.generateConfirmDialog,
            errorDialog = dialogs.errorDialog,
            docWarningDialog = dialogs.docWarningDialog,
            snackbarMessage = dialogs.snackbarMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CombinedResultUiState(isLoading = true)
    )

    init {
        fetchSummary()
    }

    fun fetchSummary() {
        viewModelScope.launch {
            _operation.update { it.copy(isLoading = true) }
            try {
                _summary.value = networkManager.getSummary()
            } catch (e: Exception) {
                _dialogs.update {
                    it.copy(
                        errorDialog = ErrorDialogState(
                            title = "ফলাফল লোড করা যায়নি",
                            message = e.message ?: "Failed to fetch summary"
                        )
                    )
                }
            } finally {
                _operation.update { it.copy(isLoading = false) }
            }
        }
    }

    fun compileResults() {
        viewModelScope.launch {
            _operation.update { it.copy(isCompiling = true) }
            try {
                networkManager.compileResults()
                _summary.value = networkManager.getSummary()
                _dialogs.update { it.copy(snackbarMessage = "ফলাফল সফলভাবে কম্পাইল হয়েছে") }
            } catch (e: Exception) {
                _dialogs.update {
                    it.copy(
                        errorDialog = ErrorDialogState(
                            title = "কম্পাইল ব্যর্থ হয়েছে",
                            message = e.message ?: "Failed to compile results"
                        )
                    )
                }
            } finally {
                _operation.update { it.copy(isCompiling = false) }
            }
        }
    }

    fun requestGenerateDoc() {
        val state = uiState.value
        val warnings = state.serverWarnings
        val unsent = state.unsentEntries
        if (state.hasPreGenerateWarnings) {
            val (sampleRolls, overflowCount) = collectWarningRollSample(unsent, warnings, limit = 15)
            _dialogs.update {
                it.copy(
                    generateConfirmDialog = GenerateConfirmDialogState(
                        unsentCount = unsent.size,
                        missingCount = warnings?.missingStudents?.size,
                        badRowCount = warnings?.badRows?.size,
                        sampleRolls = sampleRolls,
                        overflowCount = overflowCount
                    )
                )
            }
        } else {
            generateDoc()
        }
    }

    fun confirmGenerateDoc() {
        _dialogs.update { it.copy(generateConfirmDialog = null) }
        generateDoc()
    }

    fun dismissGenerateConfirmDialog() {
        _dialogs.update { it.copy(generateConfirmDialog = null) }
    }

    fun generateDoc() {
        viewModelScope.launch {
            _operation.update { it.copy(isGenerating = true) }
            try {
                networkManager.compileResults()
                val response = networkManager.generateDoc()
                _operation.update {
                    it.copy(
                        docUrl = response.docUrl,
                        docFontSize = response.fontSize
                    )
                }
                val combinedWarning = formatDocWarningMessage(response.warning, response.warnings)
                if (combinedWarning.isNotBlank()) {
                    _dialogs.update {
                        it.copy(
                            docWarningDialog = DocWarningDialogState(
                                warning = combinedWarning,
                                fontSize = response.fontSize,
                                docUrl = response.docUrl
                            )
                        )
                    }
                } else {
                    val fontInfo = response.fontSize?.let { " (${formatFontSizeBengali(it)})" }.orEmpty()
                    _dialogs.update {
                        it.copy(snackbarMessage = "রেজাল্ট ডক তৈরি হয়েছে$fontInfo")
                    }
                }
                runCatching { networkManager.getSummary() }.onSuccess { updated ->
                    _summary.value = updated
                }
            } catch (e: Exception) {
                _dialogs.update {
                    it.copy(
                        errorDialog = ErrorDialogState(
                            title = "রেজাল্ট ডক তৈরি ব্যর্থ হয়েছে",
                            message = e.message ?: "Failed to generate document"
                        )
                    )
                }
            } finally {
                _operation.update { it.copy(isGenerating = false) }
            }
        }
    }

    fun setSelectedGroup(group: String?) {
        _filter.update { it.copy(selectedGroup = group) }
    }

    fun setSelectedSection(section: String?) {
        _filter.update { it.copy(selectedSection = section) }
    }

    fun setSelectedStatus(status: PassStatusFilter) {
        _filter.update { it.copy(selectedStatus = status) }
    }

    fun setSelectedCategoryKey(categoryKey: String?) {
        _filter.update { it.copy(selectedCategoryKey = categoryKey) }
    }

    fun setSearchQuery(query: String) {
        _filter.update { it.copy(searchQuery = query) }
    }

    fun clearFilters() {
        _filter.value = CombinedFilterState()
    }

    fun applyGroupSummaryFilter(
        group: String,
        status: PassStatusFilter = PassStatusFilter.ALL,
        categoryKey: String? = null
    ) {
        _filter.update {
            it.copy(
                selectedGroup = group,
                selectedSection = null,
                selectedStatus = status,
                selectedCategoryKey = categoryKey
            )
        }
    }

    fun filterToUnassignedGroup() {
        _filter.value = CombinedFilterState(selectedGroup = GROUP_UNASSIGNED)
    }

    fun toggleSummaryExpanded() {
        _isSummaryExpanded.update { !it }
    }

    fun buildCurrentCsv(): String = buildFilteredCsv(
        students = uiState.value.orderedFilteredStudents,
        categories = uiState.value.categories,
        groupRollTags = uiState.value.groupRollTags
    )

    fun dismissErrorDialog() {
        _dialogs.update { it.copy(errorDialog = null) }
    }

    fun dismissDocWarningDialog() {
        _dialogs.update { it.copy(docWarningDialog = null) }
    }

    fun clearSnackbarMessage() {
        _dialogs.update { it.copy(snackbarMessage = null) }
    }
}

val CombinedResultViewModelFactory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        val application = (extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as? MyApplication)
            ?: MyApplication.instance
        return CombinedResultViewModel(
            networkManager = application.container.networkManager,
            repository = application.container.resultRepository
        ) as T
    }
}
