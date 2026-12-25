package com.abutorab.resultentry.ui

import android.content.SharedPreferences
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.abutorab.resultentry.MyApplication
import com.abutorab.resultentry.data.Entry
import com.abutorab.resultentry.data.ResultRepository
import com.abutorab.resultentry.data.StudentResult
import com.abutorab.resultentry.data.SyncState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: ResultRepository,
    private val sharedPrefs: SharedPreferences,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _section = MutableStateFlow<String?>(sharedPrefs.getString("section", null))
    val section: StateFlow<String?> = _section.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _rowDrafts = MutableStateFlow(
        decodeRowDrafts(savedStateHandle.get<String>(KEY_ROW_DRAFTS))
    )
    internal val rowDrafts: StateFlow<Map<String, PendingRowDraft>> = _rowDrafts.asStateFlow()

    val incompleteCount: StateFlow<Int> = _rowDrafts
        .map { drafts -> drafts.values.count(::isRowDraftIncomplete) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    internal fun updateRowDraft(section: String, roll: Int, draft: PendingRowDraft) {
        val key = draftKey(section, roll)
        val next = LinkedHashMap(_rowDrafts.value)
        next[key] = draft
        _rowDrafts.value = next
        savedStateHandle[KEY_ROW_DRAFTS] = encodeRowDrafts(next)
    }

    internal fun clearRowDraft(section: String, roll: Int) {
        val key = draftKey(section, roll)
        if (!_rowDrafts.value.containsKey(key)) return
        val next = LinkedHashMap(_rowDrafts.value)
        next.remove(key)
        _rowDrafts.value = next
        savedStateHandle[KEY_ROW_DRAFTS] = encodeRowDrafts(next)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val sectionResults: StateFlow<List<StudentResult>> = _section
        .flatMapLatest { sec ->
            if (sec == null) {
                flowOf(emptyList())
            } else {
                repository.getStudentResults(sec)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val studentResults: StateFlow<List<StudentResult>> = combine(
        sectionResults,
        _searchQuery
    ) { list, query ->
        if (query.isBlank()) {
            list
        } else {
            val qRaw = query.trim().lowercase()
            val qDigits = query.trim().toAsciiDigits().lowercase()
            list.filter {
                it.roster.roll.toString().contains(qDigits) ||
                    it.roster.name.lowercase().contains(qRaw)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    val isSyncing: StateFlow<Boolean> = repository.isSyncing

    val unsentCount: StateFlow<Int> = repository.getUnsentEntriesFlow()
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _refreshError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = combine(
        _refreshError,
        repository.lastSyncError
    ) { refreshErr, repoSyncErr ->
        repoSyncErr ?: refreshErr
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _lastSuccessfulSyncAt = MutableStateFlow<Long?>(
        sharedPrefs.getLong(KEY_LAST_SUCCESSFUL_SYNC_AT, -1L).takeIf { it > 0L }
    )
    val lastSuccessfulSyncAt: StateFlow<Long?> = _lastSuccessfulSyncAt.asStateFlow()

    private val _offRosterRolls = MutableStateFlow<Set<Int>>(
        loadOffRosterRolls(_section.value)
    )
    val offRosterRolls: StateFlow<Set<Int>> = _offRosterRolls.asStateFlow()

    init {
        viewModelScope.launch {
            repository.lastSuccessfulSyncAt.collect { timestamp ->
                if (timestamp != null && timestamp > 0L) {
                    sharedPrefs.edit().putLong(KEY_LAST_SUCCESSFUL_SYNC_AT, timestamp).apply()
                    _lastSuccessfulSyncAt.value = timestamp
                }
            }
        }
        viewModelScope.launch {
            repository.offRosterRollsBySection.collect { map ->
                if (map.isEmpty()) return@collect
                val editor = sharedPrefs.edit()
                map.forEach { (sec, rolls) ->
                    editor.putStringSet(
                        KEY_OFF_ROSTER_PREFIX + sec,
                        rolls.map { it.toString() }.toSet()
                    )
                }
                editor.apply()
                val currentSec = _section.value
                if (currentSec != null && map.containsKey(currentSec)) {
                    _offRosterRolls.value = map[currentSec].orEmpty()
                }
            }
        }
        if (_section.value != null) {
            refreshData()
            syncNow()
        }
    }

    private fun loadOffRosterRolls(section: String?): Set<Int> {
        if (section == null) return emptySet()
        return sharedPrefs.getStringSet(KEY_OFF_ROSTER_PREFIX + section, emptySet())
            .orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .toSet()
    }

    fun setSection(newSection: String) {
        sharedPrefs.edit().putString("section", newSection).apply()
        _section.value = newSection
        _offRosterRolls.value = loadOffRosterRolls(newSection)
        refreshData()
    }

    fun refreshRoster(sectionOverride: String? = null) {
        val sec = sectionOverride ?: _section.value ?: return
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                repository.refreshRoster(sec)
                _refreshError.value = null
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _refreshError.value = e.message?.takeIf { it.isNotBlank() } ?: "Roster refresh failed"
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun refreshData() {
        val sec = _section.value ?: return
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                repository.refreshRoster(sec)
                repository.refreshEntries(sec)
                _refreshError.value = null
                repository.syncDrafts()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _refreshError.value = e.message?.takeIf { it.isNotBlank() } ?: "Sync failed"
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            try {
                repository.syncDrafts()
                if (repository.lastSyncError.value == null) {
                    _refreshError.value = null
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _refreshError.value = e.message?.takeIf { it.isNotBlank() } ?: "Sync failed"
            }
        }
    }

    fun retrySync() {
        val sec = _section.value
        if (sec != null) {
            refreshData()
        } else {
            syncNow()
        }
    }

    fun saveEntry(section: String, roll: Int, totalMarks: Int, failedCount: Int, gpa: Double?) {
        viewModelScope.launch {
            val entry = Entry(
                roll = roll,
                section = section,
                totalMarks = totalMarks,
                failedCount = failedCount,
                gpa = gpa,
                syncState = SyncState.DRAFT,
                localUpdatedAt = System.currentTimeMillis()
            )
            repository.saveEntryLocally(entry)
            syncNow()
        }
    }

    companion object {
        private const val KEY_LAST_SUCCESSFUL_SYNC_AT = "last_successful_sync_at"
        private const val KEY_ROW_DRAFTS = "row_drafts"
        private const val KEY_OFF_ROSTER_PREFIX = "off_roster_rolls_"
    }
}

val MainViewModelFactory = object : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        val application = (extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as? MyApplication)
            ?: MyApplication.instance
        val prefs = application.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
        val savedStateHandle = extras.createSavedStateHandle()
        return MainViewModel(application.container.resultRepository, prefs, savedStateHandle) as T
    }
}
