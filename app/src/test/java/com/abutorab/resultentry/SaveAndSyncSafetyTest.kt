package com.abutorab.resultentry

import com.abutorab.resultentry.data.Entry
import com.abutorab.resultentry.data.NetworkManager
import com.abutorab.resultentry.data.ResultDao
import com.abutorab.resultentry.data.ResultRepository
import com.abutorab.resultentry.data.Roster
import com.abutorab.resultentry.data.SaveEntryOutcome
import com.abutorab.resultentry.data.SyncState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

class SaveAndSyncSafetyTest {

    private class FakeResultDao : ResultDao {
        private val rosters = MutableStateFlow<Map<Pair<String, Int>, Roster>>(emptyMap())
        private val entries = MutableStateFlow<Map<Pair<String, Int>, Entry>>(emptyMap())

        override fun getRosterFlow(section: String): Flow<List<Roster>> =
            rosters.map { map -> map.values.filter { it.section == section }.sortedBy { it.roll } }

        override suspend fun getRoster(section: String): List<Roster> =
            rosters.value.values.filter { it.section == section }.sortedBy { it.roll }

        override suspend fun insertRoster(roster: List<Roster>) {
            rosters.value = rosters.value + roster.associateBy { it.section to it.roll }
        }

        override suspend fun deleteRosterRows(rows: List<Roster>) {
            val keysToRemove = rows.map { it.section to it.roll }.toSet()
            rosters.value = rosters.value.filterKeys { it !in keysToRemove }
        }

        override fun getEntriesFlow(section: String): Flow<List<Entry>> =
            entries.map { map -> map.values.filter { it.section == section } }

        override suspend fun getEntries(section: String): List<Entry> =
            entries.value.values.filter { it.section == section }

        override suspend fun insertEntries(entries: List<Entry>) {
            this.entries.value = this.entries.value + entries.associateBy { it.section to it.roll }
        }

        override suspend fun insertEntry(entry: Entry) {
            entries.value = entries.value + ((entry.section to entry.roll) to entry)
        }

        override suspend fun getEntry(section: String, roll: Int): Entry? =
            entries.value[section to roll]

        override suspend fun getEntriesBySyncState(syncState: SyncState): List<Entry> =
            entries.value.values.filter { it.syncState == syncState }

        override fun getUnsentEntriesFlow(): Flow<List<Entry>> =
            entries.map { map ->
                map.values
                    .filter { it.syncState == SyncState.DRAFT || it.syncState == SyncState.ERROR }
                    .sortedWith(compareBy({ it.section }, { it.roll }))
            }
    }

    private class FakeNetworkManager(
        private val getRosterHandler: suspend (String) -> List<Roster> = { emptyList() },
        private val getEntriesHandler: suspend (String) -> List<Entry> = { emptyList() },
        private val saveEntryHandler: suspend (Entry) -> Boolean = { true },
        private val saveOutcomeHandler: (suspend (Entry) -> SaveEntryOutcome)? = null
    ) : NetworkManager() {
        override suspend fun getRoster(section: String): List<Roster> = getRosterHandler(section)
        override suspend fun getEntries(section: String): List<Entry> = getEntriesHandler(section)
        override suspend fun saveEntryWithOutcome(entry: Entry): SaveEntryOutcome {
            if (saveOutcomeHandler != null) return saveOutcomeHandler.invoke(entry)
            return try {
                if (saveEntryHandler(entry)) {
                    SaveEntryOutcome.Success
                } else {
                    SaveEntryOutcome.ServerRejected("Rejected")
                }
            } catch (e: IOException) {
                SaveEntryOutcome.NetworkFailure(e.message ?: "Network error")
            }
        }
        override suspend fun saveEntry(entry: Entry): Boolean =
            saveEntryWithOutcome(entry) is SaveEntryOutcome.Success
    }

    private fun entry(
        roll: Int = 1,
        section: String = "A",
        marks: Int = 700,
        failed: Int = 0,
        gpa: Double? = 4.5,
        state: SyncState = SyncState.DRAFT,
        updatedAt: Long = 100L
    ) = Entry(roll, section, marks, failed, gpa, state, updatedAt)

    @Test
    fun refreshEntries_neverOverwritesDraftOrError() = runTest {
        val dao = FakeResultDao()
        dao.insertEntries(
            listOf(
                entry(roll = 1, marks = 750, state = SyncState.DRAFT, updatedAt = 200L),
                entry(roll = 2, marks = 680, state = SyncState.ERROR, updatedAt = 200L),
                entry(roll = 3, marks = 600, state = SyncState.SYNCED, updatedAt = 100L)
            )
        )
        val network = FakeNetworkManager(
            getEntriesHandler = {
                listOf(
                    entry(roll = 1, marks = 500, state = SyncState.SYNCED, updatedAt = 300L),
                    entry(roll = 2, marks = 510, state = SyncState.SYNCED, updatedAt = 300L),
                    entry(roll = 3, marks = 610, state = SyncState.SYNCED, updatedAt = 300L),
                    entry(roll = 4, marks = 720, state = SyncState.SYNCED, updatedAt = 300L)
                )
            }
        )
        val repo = ResultRepository(dao, network)

        repo.refreshEntries("A")

        // DRAFT and ERROR preserved
        assertEquals(750, dao.getEntry("A", 1)?.totalMarks)
        assertEquals(SyncState.DRAFT, dao.getEntry("A", 1)?.syncState)
        assertEquals(680, dao.getEntry("A", 2)?.totalMarks)
        assertEquals(SyncState.ERROR, dao.getEntry("A", 2)?.syncState)
        // SYNCED updated, missing added
        assertEquals(610, dao.getEntry("A", 3)?.totalMarks)
        assertEquals(SyncState.SYNCED, dao.getEntry("A", 3)?.syncState)
        assertEquals(720, dao.getEntry("A", 4)?.totalMarks)
        assertEquals(SyncState.SYNCED, dao.getEntry("A", 4)?.syncState)
    }

    @Test
    fun refreshEntries_doesNotOverwriteEntryUploadedDuringFetch() = runTest {
        val dao = FakeResultDao()
        dao.insertEntry(entry(roll = 1, marks = 900, state = SyncState.DRAFT, updatedAt = 100L))
        val getStarted = CompletableDeferred<Unit>()
        val allowGetFinish = CompletableDeferred<Unit>()

        val network = FakeNetworkManager(
            getEntriesHandler = {
                getStarted.complete(Unit)
                allowGetFinish.await()
                // Stale snapshot from server before upload of 900 completed
                listOf(entry(roll = 1, marks = 800, state = SyncState.SYNCED, updatedAt = 500L))
            },
            saveEntryHandler = { true }
        )
        val repo = ResultRepository(dao, network)

        val refreshJob = launch { repo.refreshEntries("A") }
        getStarted.await()

        // Upload finishes and marks 900 as SYNCED while GET is still in flight
        repo.syncDrafts()
        assertEquals(SyncState.SYNCED, dao.getEntry("A", 1)?.syncState)
        assertEquals(900, dao.getEntry("A", 1)?.totalMarks)

        allowGetFinish.complete(Unit)
        refreshJob.join()

        // Stale GET response must NOT overwrite 900 with 800
        assertEquals(900, dao.getEntry("A", 1)?.totalMarks)
        assertEquals(SyncState.SYNCED, dao.getEntry("A", 1)?.syncState)
    }

    @Test
    fun syncDrafts_falseOrExceptionLeavesEntryAsError() = runTest {
        val dao = FakeResultDao()
        dao.insertEntries(
            listOf(
                entry(roll = 1, marks = 700, state = SyncState.DRAFT, updatedAt = 100L),
                entry(roll = 2, marks = 710, state = SyncState.DRAFT, updatedAt = 100L)
            )
        )
        val network = FakeNetworkManager(
            saveEntryHandler = { e ->
                if (e.roll == 1) false else throw IOException("timeout")
            }
        )
        val repo = ResultRepository(dao, network)

        repo.syncDrafts()

        assertEquals(SyncState.ERROR, dao.getEntry("A", 1)?.syncState)
        assertEquals(SyncState.ERROR, dao.getEntry("A", 2)?.syncState)
    }

    @Test
    fun editDuringInFlightUpload_staysDraftThenUploadsNewerValue_whenFirstSucceeds() = runTest {
        val dao = FakeResultDao()
        val firstUploadStarted = CompletableDeferred<Unit>()
        val releaseFirstUpload = CompletableDeferred<Unit>()
        val uploadedMarks = mutableListOf<Int>()

        val network = FakeNetworkManager(
            saveEntryHandler = { e ->
                uploadedMarks.add(e.totalMarks)
                if (e.totalMarks == 700) {
                    firstUploadStarted.complete(Unit)
                    releaseFirstUpload.await()
                }
                true
            }
        )
        val repo = ResultRepository(dao, network)

        repo.saveEntryLocally(entry(roll = 1, marks = 700, updatedAt = 1000L))
        val syncJob = launch { repo.syncDrafts() }
        firstUploadStarted.await()

        // Teacher edits same student to 750 with the SAME clock tick ms while 700 is uploading
        repo.saveEntryLocally(entry(roll = 1, marks = 750, updatedAt = 1000L))
        assertEquals(SyncState.DRAFT, dao.getEntry("A", 1)?.syncState)
        assertTrue((dao.getEntry("A", 1)?.localUpdatedAt ?: 0L) > 1000L)

        // Trigger overlapping sync while first upload is still running
        repo.syncDrafts()

        // Finish first upload; newer edit must remain DRAFT and be uploaded in the follow-up pass
        releaseFirstUpload.complete(Unit)
        syncJob.join()

        assertEquals(listOf(700, 750), uploadedMarks)
        assertEquals(750, dao.getEntry("A", 1)?.totalMarks)
        assertEquals(SyncState.SYNCED, dao.getEntry("A", 1)?.syncState)
    }

    @Test
    fun editDuringInFlightUpload_isNotMarkedError_whenFirstFails() = runTest {
        val dao = FakeResultDao()
        val firstUploadStarted = CompletableDeferred<Unit>()
        val releaseFirstUpload = CompletableDeferred<Unit>()
        val uploadedMarks = mutableListOf<Int>()

        val network = FakeNetworkManager(
            saveEntryHandler = { e ->
                uploadedMarks.add(e.totalMarks)
                if (e.totalMarks == 700) {
                    firstUploadStarted.complete(Unit)
                    releaseFirstUpload.await()
                    false
                } else {
                    true
                }
            }
        )
        val repo = ResultRepository(dao, network)

        repo.saveEntryLocally(entry(roll = 1, marks = 700, updatedAt = 1000L))
        val syncJob = launch { repo.syncDrafts() }
        firstUploadStarted.await()

        // Newer edit while first upload is running (even without an explicit second syncDrafts call)
        repo.saveEntryLocally(entry(roll = 1, marks = 800, updatedAt = 1005L))

        // First upload fails; must NOT mark 800 as ERROR and must re-run to upload 800
        releaseFirstUpload.complete(Unit)
        syncJob.join()

        assertEquals(listOf(700, 800), uploadedMarks)
        assertEquals(800, dao.getEntry("A", 1)?.totalMarks)
        assertEquals(SyncState.SYNCED, dao.getEntry("A", 1)?.syncState)
    }

    @Test
    fun overlappingSyncTriggers_neverRunUploadsInParallel() = runTest {
        val dao = FakeResultDao()
        dao.insertEntries(
            listOf(
                entry(roll = 1, marks = 700, state = SyncState.DRAFT, updatedAt = 100L),
                entry(roll = 2, marks = 710, state = SyncState.DRAFT, updatedAt = 100L)
            )
        )
        val activeUploads = AtomicInteger(0)
        val maxConcurrentUploads = AtomicInteger(0)
        val firstStarted = CompletableDeferred<Unit>()
        val releaseFirst = CompletableDeferred<Unit>()

        val network = FakeNetworkManager(
            saveEntryHandler = { e ->
                val current = activeUploads.incrementAndGet()
                maxConcurrentUploads.accumulateAndGet(current, ::maxOf)
                if (e.roll == 1 && !firstStarted.isCompleted) {
                    firstStarted.complete(Unit)
                    releaseFirst.await()
                }
                activeUploads.decrementAndGet()
                true
            }
        )
        val repo = ResultRepository(dao, network)

        val job1 = async { repo.syncDrafts() }
        firstStarted.await()

        // Fire multiple overlapping sync triggers
        val job2 = async { repo.syncDrafts() }
        val job3 = async { repo.syncDrafts() }
        job2.await()
        job3.await()

        releaseFirst.complete(Unit)
        job1.await()

        assertEquals(1, maxConcurrentUploads.get())
        assertEquals(SyncState.SYNCED, dao.getEntry("A", 1)?.syncState)
        assertEquals(SyncState.SYNCED, dao.getEntry("A", 2)?.syncState)
    }

    @Test
    fun syncDrafts_stopsAtFirstNetworkFailureAndLeavesRemainingEntriesUntouched() = runTest {
        val dao = FakeResultDao()
        dao.insertEntries(
            (1..5).map { roll ->
                entry(roll = roll, marks = 600 + roll, state = SyncState.DRAFT, updatedAt = 100L)
            }
        )
        val attemptedRolls = mutableListOf<Int>()
        val network = FakeNetworkManager(
            saveOutcomeHandler = { e ->
                attemptedRolls.add(e.roll)
                SaveEntryOutcome.NetworkFailure("No internet")
            }
        )
        val repo = ResultRepository(dao, network)

        repo.syncDrafts()

        // Only first entry attempted; remaining 4 stay untouched as DRAFT
        assertEquals(listOf(1), attemptedRolls)
        assertEquals(SyncState.ERROR, dao.getEntry("A", 1)?.syncState)
        for (roll in 2..5) {
            assertEquals(SyncState.DRAFT, dao.getEntry("A", roll)?.syncState)
        }
        assertEquals("No internet", repo.lastSyncError.value)
        assertNull(repo.lastSuccessfulSyncAt.value)
    }

    @Test
    fun syncDrafts_serverRejectionMarksOnlyThatEntryErrorAndContinues() = runTest {
        val dao = FakeResultDao()
        dao.insertEntries(
            (1..4).map { roll ->
                entry(roll = roll, marks = 700 + roll, state = SyncState.DRAFT, updatedAt = 100L)
            }
        )
        val attemptedRolls = mutableListOf<Int>()
        val network = FakeNetworkManager(
            saveOutcomeHandler = { e ->
                attemptedRolls.add(e.roll)
                if (e.roll == 2) {
                    SaveEntryOutcome.ServerRejected("Total marks must be between 0 and 1150")
                } else {
                    SaveEntryOutcome.Success
                }
            }
        )
        val repo = ResultRepository(dao, network)

        repo.syncDrafts()

        assertEquals(listOf(1, 2, 3, 4), attemptedRolls)
        assertEquals(SyncState.SYNCED, dao.getEntry("A", 1)?.syncState)
        assertEquals(SyncState.ERROR, dao.getEntry("A", 2)?.syncState)
        assertEquals(SyncState.SYNCED, dao.getEntry("A", 3)?.syncState)
        assertEquals(SyncState.SYNCED, dao.getEntry("A", 4)?.syncState)
        assertNotNull(repo.lastSyncError.value)
        assertNull(repo.lastSuccessfulSyncAt.value)
    }

    @Test
    fun syncDrafts_clearsErrorAndUpdatesLastSuccessfulSyncAtAfterRecovery() = runTest {
        val dao = FakeResultDao()
        dao.insertEntry(entry(roll = 1, marks = 750, state = SyncState.DRAFT, updatedAt = 100L))
        var online = false
        val network = FakeNetworkManager(
            saveOutcomeHandler = {
                if (online) SaveEntryOutcome.Success else SaveEntryOutcome.NetworkFailure("Offline")
            }
        )
        val repo = ResultRepository(dao, network)

        repo.syncDrafts()
        assertNotNull(repo.lastSyncError.value)
        assertNull(repo.lastSuccessfulSyncAt.value)
        assertEquals(SyncState.ERROR, dao.getEntry("A", 1)?.syncState)

        online = true
        repo.syncDrafts()
        assertNull(repo.lastSyncError.value)
        assertNotNull(repo.lastSuccessfulSyncAt.value)
        assertEquals(SyncState.SYNCED, dao.getEntry("A", 1)?.syncState)
    }

    @Test
    fun networkTimeoutConstants_matchSpecification() {
        assertEquals(15_000, NetworkManager.CONNECT_TIMEOUT_MS)
        assertEquals(60_000, NetworkManager.DEFAULT_READ_TIMEOUT_MS)
        assertEquals(180_000, NetworkManager.LONG_READ_TIMEOUT_MS)
    }

    @Test
    fun refreshRoster_removesOnlyStudentsWithoutEntriesAndMarksRetainedOffRoster() = runTest {
        val dao = FakeResultDao()
        dao.insertRoster(
            listOf(
                Roster(roll = 1, section = "A", name = "On Roster"),
                Roster(roll = 2, section = "A", name = "Removed With Entry"),
                Roster(roll = 3, section = "A", name = "Removed Without Entry"),
                Roster(roll = 1, section = "B", name = "Other Section")
            )
        )
        dao.insertEntry(entry(roll = 2, section = "A", marks = 720, state = SyncState.DRAFT))

        val network = FakeNetworkManager(
            getRosterHandler = {
                listOf(
                    Roster(roll = 1, section = "A", name = "On Roster Updated"),
                    Roster(roll = 4, section = "A", name = "New Student")
                )
            }
        )
        val repo = ResultRepository(dao, network)

        repo.refreshRoster("A")

        val remainingA = dao.getRoster("A").map { it.roll }
        assertEquals(listOf(1, 2, 4), remainingA)
        assertEquals("On Roster Updated", dao.getRoster("A").first { it.roll == 1 }.name)
        assertEquals(720, dao.getEntry("A", 2)?.totalMarks)
        assertEquals(setOf(2), repo.offRosterRollsBySection.value["A"])
        assertEquals(listOf(1), dao.getRoster("B").map { it.roll })
    }

    @Test
    fun refreshRoster_ignoresEmptyServerRoster() = runTest {
        val dao = FakeResultDao()
        dao.insertRoster(listOf(Roster(roll = 1, section = "A", name = "Existing")))
        val repo = ResultRepository(dao, FakeNetworkManager(getRosterHandler = { emptyList() }))

        repo.refreshRoster("A")

        assertEquals(listOf(1), dao.getRoster("A").map { it.roll })
        assertTrue(repo.offRosterRollsBySection.value["A"].isNullOrEmpty())
    }
}
