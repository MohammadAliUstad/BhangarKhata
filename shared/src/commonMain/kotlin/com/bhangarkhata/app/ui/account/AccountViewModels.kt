package com.bhangarkhata.app.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bhangarkhata.app.account.AccountManager
import com.bhangarkhata.app.account.AccountState
import com.bhangarkhata.app.account.AuthException
import com.bhangarkhata.app.account.AuthGateway
import com.bhangarkhata.app.account.AuthProblem
import com.bhangarkhata.app.account.Business
import com.bhangarkhata.app.account.PhoneCodeResult
import com.bhangarkhata.app.account.normalizeIndianPhone
import com.bhangarkhata.app.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SignInUiState(
    val phone: String = "",
    val code: String = "",
    val codeSent: Boolean = false,
    val busy: Boolean = false,
    val problem: AuthProblem? = null
)

class SignInViewModel(private val auth: AuthGateway) : ViewModel() {
    private val state = MutableStateFlow(SignInUiState())
    val uiState: StateFlow<SignInUiState> = state.asStateFlow()

    fun setPhone(text: String) = state.update { it.copy(phone = text.filter { c -> c.isDigit() || c == '+' || c == ' ' }.take(16), problem = null) }

    fun setCode(text: String) {
        val digits = text.filter { it.isDigit() }.take(6)
        state.update { it.copy(code = digits, problem = null) }
        if (digits.length == 6) verify()
    }

    fun sendCode() {
        val s = state.value
        if (s.busy) return
        if (normalizeIndianPhone(s.phone) == null) {
            state.update { it.copy(problem = AuthProblem.BAD_NUMBER) }
            return
        }
        state.update { it.copy(busy = true, problem = null) }
        viewModelScope.launch {
            when (val result = auth.sendPhoneCode(s.phone)) {
                PhoneCodeResult.CodeSent -> state.update { it.copy(busy = false, codeSent = true, code = "") }
                // Signed in already; the app moves on by itself.
                PhoneCodeResult.SignedIn -> state.update { it.copy(busy = false) }
                is PhoneCodeResult.Failed -> state.update { it.copy(busy = false, problem = result.reason) }
            }
        }
    }

    fun verify() {
        val s = state.value
        if (s.busy || s.code.length < 6) return
        state.update { it.copy(busy = true, problem = null) }
        viewModelScope.launch {
            val result = auth.verifyPhoneCode(s.code)
            state.update { it.copy(busy = false, problem = result.problem()) }
        }
    }

    fun changeNumber() = state.update { it.copy(codeSent = false, code = "", problem = null) }

    fun google() {
        if (state.value.busy) return
        state.update { it.copy(busy = true, problem = null) }
        viewModelScope.launch {
            val result = auth.signInWithGoogle()
            state.update { it.copy(busy = false, problem = result.problem()?.takeIf { p -> p != AuthProblem.CANCELLED }) }
        }
    }

    private fun Result<*>.problem(): AuthProblem? =
        exceptionOrNull()?.let { (it as? AuthException)?.problem ?: AuthProblem.OTHER }
}

data class BusinessSetupUiState(
    val checking: Boolean = true,
    val busy: Boolean = false,
    val invites: List<Business> = emptyList(),
    val name: String = "",
    val failed: Boolean = false
)

class BusinessSetupViewModel(
    private val account: AccountManager,
    private val settings: SettingsRepository
) : ViewModel() {
    private val state = MutableStateFlow(BusinessSetupUiState())
    val uiState: StateFlow<BusinessSetupUiState> = state.asStateFlow()

    val user = (account.state.value as? AccountState.NeedsBusiness)?.user

    init {
        viewModelScope.launch {
            state.update { it.copy(name = settings.settings.first().businessName) }
            check()
        }
    }

    fun setName(name: String) = state.update { it.copy(name = name) }

    /** Looks for a business this person is in or invited to (in one already, the app opens it). */
    fun check() {
        state.update { it.copy(checking = true, failed = false) }
        viewModelScope.launch {
            val result = account.findBusinesses()
            state.update { it.copy(checking = false, invites = result.getOrDefault(emptyList()), failed = result.isFailure) }
        }
    }

    fun create() = act { account.createBusiness(state.value.name) }

    fun join(business: Business) = act { account.join(business) }

    fun signOut() {
        viewModelScope.launch { account.signOut() }
    }

    private fun act(block: suspend () -> Result<Unit>) {
        if (state.value.busy) return
        state.update { it.copy(busy = true, failed = false) }
        viewModelScope.launch {
            val result = block()
            state.update { it.copy(busy = false, failed = result.isFailure) }
        }
    }
}

data class FamilyUiState(
    val business: Business? = null,
    val myUid: String? = null,
    val failed: Boolean = false
) {
    val isOwner: Boolean get() = business != null && business.ownerUid == myUid
}

/** Settings → Family: who shares the khata, who may join, and signing out. */
class FamilyViewModel(private val account: AccountManager) : ViewModel() {
    private val failed = MutableStateFlow(false)

    val available: Boolean = account.state.value != AccountState.LocalOnly
    val syncStatus = account.syncStatus

    val uiState: StateFlow<FamilyUiState> = combine(account.currentBusiness, account.state, failed) { business, st, f ->
        FamilyUiState(business = business, myUid = (st as? AccountState.Ready)?.user?.uid, failed = f)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FamilyUiState())

    /** A mobile number or an email: whoever signs in with it may join. False when it's neither. */
    fun invite(text: String): Boolean {
        val business = uiState.value.business ?: return false
        val trimmed = text.trim()
        val phones = business.phones.toMutableList()
        val emails = business.emails.toMutableList()
        if ("@" in trimmed) {
            if (!EMAIL.matches(trimmed)) return false
            emails += trimmed.lowercase()
        } else {
            phones += normalizeIndianPhone(trimmed) ?: return false
        }
        save { account.setInvites(phones.distinct(), emails.distinct()) }
        return true
    }

    fun uninvite(entry: String) {
        val business = uiState.value.business ?: return
        save { account.setInvites(business.phones - entry, business.emails - entry) }
    }

    fun removeMember(uid: String) = save { account.removeMember(uid) }

    fun signOut() {
        viewModelScope.launch { account.signOut() }
    }

    private fun save(block: suspend () -> Result<Unit>) {
        viewModelScope.launch { failed.value = block().isFailure }
    }

    private companion object {
        val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    }
}
