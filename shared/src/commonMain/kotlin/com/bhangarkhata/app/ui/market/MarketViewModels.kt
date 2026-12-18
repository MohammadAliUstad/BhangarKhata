package com.bhangarkhata.app.ui.market

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bhangarkhata.app.ai.Auction
import com.bhangarkhata.app.ai.MarketDay
import com.bhangarkhata.app.ai.MarketLead
import com.bhangarkhata.app.ai.MarketOutcome
import com.bhangarkhata.app.ai.MarketService
import com.bhangarkhata.app.data.LeadKind
import com.bhangarkhata.app.data.LeadRepository
import com.bhangarkhata.app.data.LeadStatus
import com.bhangarkhata.database.entity.LeadEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MarketProblem { NOT_READY, OFFLINE, FAILED }

data class MarketUiState(
    val market: MarketDay? = null,
    val loading: Boolean = false,
    val problem: MarketProblem? = null,
    /** Links already on the follow-up list. */
    val saved: Set<String> = emptySet()
)

class MarketViewModel(
    private val service: MarketService,
    private val leads: LeadRepository
) : ViewModel() {
    private val loading = MutableStateFlow(false)
    private val problem = MutableStateFlow<MarketProblem?>(null)

    val uiState: StateFlow<MarketUiState> = combine(
        service.cached, loading, problem, leads.savedUrls
    ) { market, l, p, saved -> MarketUiState(market, l, p, saved) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MarketUiState())

    init {
        // The page kept on the phone shows at once; the server's latest replaces it when it comes.
        load(refresh = false)
    }

    /** [refresh] asks the server to gather again if its page is a few hours old. */
    fun load(refresh: Boolean) {
        if (loading.value) return
        loading.value = true
        problem.value = null
        viewModelScope.launch {
            problem.value = when (service.load(refresh)) {
                is MarketOutcome.Loaded -> null
                MarketOutcome.NotReady -> MarketProblem.NOT_READY
                MarketOutcome.Offline -> MarketProblem.OFFLINE
                MarketOutcome.Failed -> MarketProblem.FAILED
            }
            loading.value = false
        }
    }

    fun saveAuction(auction: Auction, language: String) {
        viewModelScope.launch { leads.saveAuction(auction, language) }
    }

    fun saveLead(lead: MarketLead, language: String) {
        viewModelScope.launch { leads.saveMarketLead(lead, language) }
    }
}

class LeadsViewModel(private val repository: LeadRepository) : ViewModel() {
    val leads: StateFlow<List<LeadEntity>> = repository.leads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(
        id: String?, title: String, kind: LeadKind, place: String, contact: String,
        note: String, url: String, dueDay: String, status: LeadStatus
    ) {
        if (title.isBlank()) return
        viewModelScope.launch { repository.save(id, title, kind, place, contact, note, url, dueDay, status) }
    }

    fun setStatus(lead: LeadEntity, status: LeadStatus) {
        viewModelScope.launch { repository.setStatus(lead, status) }
    }

    fun delete(id: String) {
        viewModelScope.launch { repository.delete(id) }
    }
}
