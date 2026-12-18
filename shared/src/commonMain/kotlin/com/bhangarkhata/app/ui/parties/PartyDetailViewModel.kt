package com.bhangarkhata.app.ui.parties

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bhangarkhata.app.core.today
import com.bhangarkhata.app.data.AppSettings
import com.bhangarkhata.app.data.CashRepository
import com.bhangarkhata.app.data.LedgerEntry
import com.bhangarkhata.app.data.PartyRepository
import com.bhangarkhata.app.data.SettingsRepository
import com.bhangarkhata.app.domain.Direction
import com.bhangarkhata.app.domain.PaymentMode
import com.bhangarkhata.database.entity.PartyEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PartyDetailUiState(
    val loading: Boolean = true,
    val party: PartyEntity? = null,
    val ledger: List<LedgerEntry> = emptyList(),
    val settings: AppSettings = AppSettings()
) {
    /** > 0: the yard owes the party. < 0: the party owes the yard. */
    val balancePaise: Long get() = ledger.sumOf { it.effectPaise }
}

class PartyDetailViewModel(
    private val partyId: String,
    private val partyRepository: PartyRepository,
    private val cashRepository: CashRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    val uiState: StateFlow<PartyDetailUiState> = combine(
        partyRepository.party(partyId),
        partyRepository.ledger(partyId),
        settingsRepository.settings
    ) { party, ledger, settings ->
        PartyDetailUiState(loading = false, party = party, ledger = ledger, settings = settings)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PartyDetailUiState())

    fun addPayment(direction: Direction, amountPaise: Long, mode: PaymentMode, note: String) {
        val party = uiState.value.party ?: return
        if (amountPaise <= 0) return
        viewModelScope.launch {
            cashRepository.addPayment(
                partyId = party.id,
                partyName = party.name,
                day = today(),
                amountPaise = amountPaise,
                direction = direction,
                mode = mode,
                note = note
            )
        }
    }

    fun deletePayment(paymentId: String) {
        viewModelScope.launch { cashRepository.deletePayment(paymentId) }
    }

    /** Only a party with no slips or payments can be deleted, so no history is orphaned. */
    fun deleteParty(onDone: () -> Unit): Boolean {
        if (uiState.value.ledger.isNotEmpty()) return false
        viewModelScope.launch {
            partyRepository.delete(partyId)
            onDone()
        }
        return true
    }
}
