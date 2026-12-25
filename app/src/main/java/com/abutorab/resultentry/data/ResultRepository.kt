package com.abutorab.resultentry.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicBoolean

class ResultRepository(
    private val resultDao: ResultDao,
    private val networkManager: NetworkManager
) {
    private val dbMutex = Mutex()
    private val syncMutex = Mutex()
    private val syncRequested = AtomicBoolean(false)
    private var changeSeq = 0L
    private val entrySeq = mutableMapOf<Pair<String, Int>, Long>()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastSyncError = MutableStateFlow<String?>(null)
    val lastSyncError: StateFlow<String?> = _lastSyncError.asStateFlow()

    private val _lastSuccessfulSyncAt = MutableStateFlow<Long?>(null)
    val lastSuccessfulSyncAt: StateFlow<Long?> = _lastSuccessfulSyncAt.asStateFlow()

    private val _offRosterRollsBySection = MutableStateFlow<Map<String, Set<Int>>>(emptyMap())
    val offRosterRollsBySection: StateFlow<Map<String, Set<Int>>> = _offRosterRollsBySection.asStateFlow()

    fun getUnsentEntriesFlow(): Flow<List<Entry>> = resultDao.getUnsentEntriesFlow()

    fun getStudentResults(section: String): Flow<List<StudentResult>> {
        return combine(
            resultDao.getRosterFlow(section),
            resultDao.getEntriesFlow(section)
        ) { rosterList, entryList ->
            val entryMap = entryList.associateBy { it.roll }
            rosterList.map { roster ->
                StudentResult(roster, entryMap[roster.roll])
            }
        }
    }

    suspend fun refreshRoster(section: String) {
        val remoteRoster = networkManager.getRoster(section)
        if (remoteRoster.isEmpty()) return
        val remoteRolls = remoteRoster.map { it.roll }.toSet()
        dbMutex.withLock {
            val localRoster = resultDao.getRoster(section)
            val entryRolls = resultDao.getEntries(section).map { it.roll }.toSet()
            val toDelete = localRoster.filter { it.roll !in remoteRolls && it.roll !in entryRolls }
            val removedWithEntry = localRoster
                .filter { it.roll !in remoteRolls && it.roll in entryRolls }
                .map { it.roll }
                .toSet()

            resultDao.insertRoster(remoteRoster)
            if (toDelete.isNotEmpty()) {
                resultDao.deleteRosterRows(toDelete)
            }
            val nextOffRoster = LinkedHashMap(_offRosterRollsBySection.value)
            nextOffRoster[section] = removedWithEntry
            _offRosterRollsBySection.value = nextOffRoster
        }
    }

    suspend fun refreshEntries(section: String) {
        val fetchSeq = dbMutex.withLock { ++changeSeq }
        val remoteEntries = networkManager.getEntries(section)
        dbMutex.withLock {
            val localByRoll = resultDao.getEntries(section).associateBy { it.roll }
            val toInsert = remoteEntries.filter { remote ->
                val local = localByRoll[remote.roll]
                val isUnsynced = local != null &&
                    (local.syncState == SyncState.DRAFT || local.syncState == SyncState.ERROR)
                val modifiedSinceFetch = (entrySeq[remote.section to remote.roll] ?: 0L) > fetchSeq
                !isUnsynced && !modifiedSinceFetch
            }
            if (toInsert.isNotEmpty()) {
                resultDao.insertEntries(toInsert)
            }
        }
    }

    suspend fun saveEntryLocally(entry: Entry) {
        dbMutex.withLock {
            val existing = resultDao.getEntry(entry.section, entry.roll)
            val safeTimestamp = if (existing != null && entry.localUpdatedAt <= existing.localUpdatedAt) {
                existing.localUpdatedAt + 1
            } else {
                entry.localUpdatedAt
            }
            val draftEntry = entry.copy(
                syncState = SyncState.DRAFT,
                localUpdatedAt = safeTimestamp
            )
            resultDao.insertEntry(draftEntry)
            entrySeq[draftEntry.section to draftEntry.roll] = ++changeSeq
        }
    }

    suspend fun syncDrafts() {
        syncRequested.set(true)
        while (true) {
            if (!syncMutex.tryLock()) return
            _isSyncing.value = true
            try {
                while (syncRequested.getAndSet(false)) {
                    performSyncPass()
                }
            } finally {
                _isSyncing.value = false
                syncMutex.unlock()
            }
            if (!syncRequested.get()) return
        }
    }

    private suspend fun performSyncPass() {
        val toSync = dbMutex.withLock {
            val drafts = resultDao.getEntriesBySyncState(SyncState.DRAFT)
            val errors = resultDao.getEntriesBySyncState(SyncState.ERROR)
            (drafts + errors).distinctBy { it.section to it.roll }
        }

        var firstError: String? = null
        var stoppedOnNetworkFailure = false

        for (entry in toSync) {
            val outcome = try {
                networkManager.saveEntryWithOutcome(entry)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SaveEntryOutcome.NetworkFailure(e.message ?: "Network error")
            }

            when (outcome) {
                is SaveEntryOutcome.Success -> {
                    markUploadResult(entry, true)
                }

                is SaveEntryOutcome.ServerRejected -> {
                    markUploadResult(entry, false)
                    if (firstError == null) {
                        firstError = outcome.message
                    }
                }

                is SaveEntryOutcome.NetworkFailure -> {
                    markUploadResult(entry, false)
                    firstError = outcome.message
                    stoppedOnNetworkFailure = true
                    break
                }
            }
        }

        if (stoppedOnNetworkFailure || firstError != null) {
            _lastSyncError.value = firstError
        } else {
            _lastSyncError.value = null
            _lastSuccessfulSyncAt.value = System.currentTimeMillis()
        }
    }

    private suspend fun markUploadResult(uploadedEntry: Entry, success: Boolean) {
        dbMutex.withLock {
            val current = resultDao.getEntry(uploadedEntry.section, uploadedEntry.roll)
                ?: return@withLock
            if (current.localUpdatedAt != uploadedEntry.localUpdatedAt) {
                // A newer local edit occurred while this upload was in flight.
                // Never overwrite it; ensure another sync pass uploads the newer edit.
                if (current.syncState == SyncState.DRAFT) {
                    syncRequested.set(true)
                }
                return@withLock
            }
            val nextState = if (success) SyncState.SYNCED else SyncState.ERROR
            resultDao.insertEntry(current.copy(syncState = nextState))
            if (success) {
                entrySeq[current.section to current.roll] = ++changeSeq
            }
        }
    }
}
