package com.bhangarkhata.app.account

import com.bhangarkhata.app.data.SettingsRepository
import com.bhangarkhata.app.sync.LocalTables
import com.bhangarkhata.app.sync.SyncEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

sealed interface AccountState {
    data object Loading : AccountState

    /** This build has no Firebase set up: the app runs on this phone alone, as before. */
    data object LocalOnly : AccountState

    data object SignedOut : AccountState

    /** Signed in, but not part of a business yet: start one, or join one they're invited to. */
    data class NeedsBusiness(val user: AuthUser) : AccountState

    data class Ready(val user: AuthUser, val businessId: String) : AccountState
}

/**
 * Who is signed in and which family business their khata belongs to. Starts and stops the sync
 * as that changes, and empties the phone's khata on signing out.
 */
class AccountManager(
    private val auth: AuthGateway,
    private val cloud: CloudGateway,
    private val settings: SettingsRepository,
    private val sync: SyncEngine,
    private val local: LocalTables,
    private val scope: CoroutineScope
) {
    private val current = MutableStateFlow<AccountState>(AccountState.Loading)
    val state: StateFlow<AccountState> = current.asStateFlow()

    private val business = MutableStateFlow<Business?>(null)
    /** The signed-in person's business, live; null until it's loaded. */
    val currentBusiness: StateFlow<Business?> = business.asStateFlow()

    val syncStatus = sync.status

    private var watchJob: Job? = null

    init {
        if (!auth.available) {
            current.value = AccountState.LocalOnly
        } else {
            scope.launch {
                combine(auth.user, settings.businessId) { user, id -> user to id }.collect { (user, id) ->
                    when {
                        user == null -> {
                            stopWatching()
                            current.value = AccountState.SignedOut
                        }
                        id == null -> {
                            stopWatching()
                            current.value = AccountState.NeedsBusiness(user)
                        }
                        else -> {
                            current.value = AccountState.Ready(user, id)
                            sync.start(id)
                            watch(id, user)
                        }
                    }
                }
            }
        }
    }

    /** Businesses this person is in or invited to. A business they're already in is picked at once. */
    suspend fun findBusinesses(): Result<List<Business>> = attempt {
        val user = auth.user.value ?: return@attempt emptyList()
        val found = cloud.findBusinesses(user)
        found.firstOrNull { user.uid in it.members }?.let { choose(it) }
        found
    }

    /** Starts the family's shared khata, with whatever is already on this phone in it. */
    suspend fun createBusiness(name: String): Result<Unit> = attempt {
        val user = auth.user.value ?: error("signed out")
        val created = cloud.createBusiness(name.ifBlank { user.label }, user)
        choose(created)
    }

    suspend fun join(business: Business): Result<Unit> = attempt {
        val user = auth.user.value ?: error("signed out")
        if (user.uid !in business.members) cloud.join(business.id, user)
        choose(business)
    }

    suspend fun setInvites(phones: List<String>, emails: List<String>): Result<Unit> = attempt {
        val id = (current.value as? AccountState.Ready)?.businessId ?: error("no business")
        cloud.setInvites(id, phones, emails)
    }

    suspend fun removeMember(uid: String): Result<Unit> = attempt {
        val id = (current.value as? AccountState.Ready)?.businessId ?: error("no business")
        cloud.removeMember(id, uid)
    }

    /** Signs out and empties the khata on this phone. It stays safe in the family's shared khata. */
    suspend fun signOut() {
        stopWatching()
        sync.stop()
        local.clearAll()
        settings.clearAccount()
        auth.signOut()
    }

    private suspend fun choose(chosen: Business) {
        business.value = chosen
        // The shop name on receipts starts as the business's name on a phone that has none.
        val now = settings.settings.first()
        if (now.businessName.isBlank() && chosen.name.isNotBlank()) settings.update(now.copy(businessName = chosen.name))
        settings.setBusinessId(chosen.id)
    }

    private fun watch(id: String, user: AuthUser) {
        if (watchJob?.isActive == true && business.value?.id == id) return
        watchJob?.cancel()
        watchJob = scope.launch {
            cloud.observeBusiness(id).collect { latest ->
                // Only the server's word counts: a cached copy may predate this person joining.
                if (latest == null || (latest.confirmed && user.uid !in latest.members)) {
                    // The owner removed this person: the family's khata leaves this phone.
                    removedFromBusiness()
                } else {
                    business.value = latest
                }
            }
        }
    }

    private suspend fun removedFromBusiness() {
        sync.stop()
        business.value = null
        local.clearAll()
        settings.setBusinessId(null)
    }

    private fun stopWatching() {
        watchJob?.cancel()
        watchJob = null
        business.value = null
    }

    private suspend fun <T> attempt(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
