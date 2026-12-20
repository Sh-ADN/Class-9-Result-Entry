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
        resultDao.insertRoster(remoteRoster)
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

        for (entry in toSync) {
            val success = try {
                networkManager.saveEntry(entry)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            markUploadResult(entry, success)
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
