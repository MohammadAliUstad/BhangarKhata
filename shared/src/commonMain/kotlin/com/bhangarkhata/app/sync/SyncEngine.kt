package com.bhangarkhata.app.sync

import com.bhangarkhata.app.account.CloudChange
import com.bhangarkhata.app.account.CloudGateway
import com.bhangarkhata.app.account.CloudRow
import com.bhangarkhata.app.data.SettingsRepository
import com.bhangarkhata.database.BhangarDatabase
import com.bhangarkhata.database.dao.SyncRowDao
import com.bhangarkhata.database.entity.SyncRowEntity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.cancellation.CancellationException

enum class SyncStatus { OFF, CONNECTING, SYNCED, RETRYING }

/**
 * Keeps this phone's tables and the family's shared khata the same.
 *
 * Up: whenever a khata table changes, every row is compared with the hash it had when it last
 * synced; changed rows go up, rows that vanished go up as deletions. No screen or repository has
 * to remember to sync anything.
 *
 * Down: one Firestore listener brings every other phone's changes, which are written straight
 * into the tables (with their hashes, so they don't bounce back up).
 *
 * A phone that has never synced pulls the whole khata first, so its own default grades don't
 * overwrite the family's. Last write wins for a row changed on two phones at once.
 */
class SyncEngine(
    private val db: BhangarDatabase,
    private val local: LocalTables,
    private val syncRows: SyncRowDao,
    private val cloud: CloudGateway,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope
) {
    private val lock = Mutex()
    private var job: Job? = null
    private var businessId: String? = null

    private val state = MutableStateFlow(SyncStatus.OFF)
    val status: StateFlow<SyncStatus> = state.asStateFlow()

    fun start(businessId: String) {
        if (this.businessId == businessId && job?.isActive == true) return
        job?.cancel()
        this.businessId = businessId
        state.value = SyncStatus.CONNECTING
        val caughtUp = CompletableDeferred<Unit>()
        job = scope.launch {
            launch { pullLoop(businessId, caughtUp) }
            launch {
                caughtUp.await()
                pushLoop(businessId)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        businessId = null
        state.value = SyncStatus.OFF
    }

    @OptIn(FlowPreview::class)
    private suspend fun pushLoop(businessId: String) {
        // The first emission is every table: anything changed while the app was closed goes up.
        db.invalidationTracker.createFlow(*SYNCED_TABLES.toTypedArray(), emitInitialState = true)
            .debounce(PUSH_DEBOUNCE_MS)
            .collect { changed ->
                try {
                    lock.withLock { pushTables(businessId, SYNCED_TABLES.filter { it in changed }) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // A bad row shouldn't stop syncing; the next change tries again.
                }
            }
    }

    private suspend fun pushTables(businessId: String, tables: List<String>) {
        for (table in tables) {
            val rows = local.readAll(table)
            val known = syncRows.forTable(table).associate { it.rowId to it.hash }
            val upload = mutableListOf<CloudRow>()
            val hashes = mutableListOf<SyncRowEntity>()
            rows.forEach { (id, values) ->
                val hash = rowHash(values)
                if (known[id] != hash) {
                    upload += CloudRow(table, id, values)
                    hashes += SyncRowEntity(table, id, hash)
                }
            }
            val gone = known.keys - rows.keys
            gone.forEach { upload += CloudRow(table, it, null) }
            if (upload.isEmpty()) continue
            cloud.push(businessId, upload)
            hashes.chunked(SQL_CHUNK).forEach { syncRows.upsertAll(it) }
            gone.chunked(SQL_CHUNK).forEach { syncRows.delete(table, it) }
        }
    }

    private suspend fun pullLoop(businessId: String, caughtUp: CompletableDeferred<Unit>) {
        var waitMs = RETRY_START_MS
        var pending = emptyList<CloudChange>()
        while (scope.isActive) {
            val cursor = settings.syncCursor()
            // A phone that has synced before can start pushing at once; a new one waits for the server.
            if (cursor > 0) caughtUp.complete(Unit)
            try {
                cloud.observeChanges(businessId, cursor).collect { batch ->
                    lock.withLock {
                        val known = SYNCED_TABLES.associateWith { t -> syncRows.forTable(t).associate { it.rowId to it.hash } }
                        pending = local.apply(pending + batch.changes, known)
                    }
                    batch.changes.maxOfOrNull { it.atMillis }?.let { settings.setSyncCursor(it) }
                    if (batch.fromServer) {
                        caughtUp.complete(Unit)
                        state.value = SyncStatus.SYNCED
                    }
                    waitMs = RETRY_START_MS
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state.value = SyncStatus.RETRYING
            }
            delay(waitMs)
            waitMs = (waitMs * 2).coerceAtMost(RETRY_MAX_MS)
        }
    }

    private companion object {
        const val PUSH_DEBOUNCE_MS = 800L
        const val RETRY_START_MS = 2_000L
        const val RETRY_MAX_MS = 60_000L
        /** SQLite's limit on "?" in one statement is 999. */
        const val SQL_CHUNK = 400
    }
}
