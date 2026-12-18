package com.bhangarkhata.app.ui.slip

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bhangarkhata.app.ai.VoiceMode
import com.bhangarkhata.app.data.AppSettings
import com.bhangarkhata.app.data.CatalogRepository
import com.bhangarkhata.app.data.PartyRepository
import com.bhangarkhata.app.data.SettingsRepository
import com.bhangarkhata.app.data.TradeRepository
import com.bhangarkhata.database.entity.CategoryEntity
import com.bhangarkhata.database.entity.PartyEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SlipDetailLine(
    val categoryId: String,
    val grossKg: Double,
    val deductionKg: Double,
    val netKg: Double,
    val ratePaise: Long,
    val amountPaise: Long
)

data class SlipDetail(
    val id: String,
    val slipNo: Long,
    val day: String,
    val createdAt: Long,
    val partyId: String?,
    val partyName: String,
    val lines: List<SlipDetailLine>,
    val totalPaise: Long,
    val paidNowPaise: Long,
    val mode: String,
    val notes: String,
    val source: String
)

data class SlipDetailUiState(
    val loading: Boolean = true,
    val mode: VoiceMode = VoiceMode.BUY,
    val slip: SlipDetail? = null,
    val party: PartyEntity? = null,
    val categories: Map<String, CategoryEntity> = emptyMap(),
    val settings: AppSettings = AppSettings()
)

class SlipDetailViewModel(
    private val mode: VoiceMode,
    private val slipId: String,
    private val tradeRepository: TradeRepository,
    catalogRepository: CatalogRepository,
    partyRepository: PartyRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val slip: Flow<SlipDetail?> = if (mode == VoiceMode.BUY) {
        tradeRepository.purchase(slipId).map { p ->
            p?.let {
                SlipDetail(
                    id = it.purchase.id, slipNo = it.purchase.slipNo, day = it.purchase.day,
                    createdAt = it.purchase.createdAt, partyId = it.purchase.partyId,
                    partyName = it.purchase.partyName,
                    lines = it.lines.map { l -> SlipDetailLine(l.categoryId, l.grossKg, l.deductionKg, l.netKg, l.ratePaise, l.amountPaise) },
                    totalPaise = it.purchase.totalPaise, paidNowPaise = it.purchase.paidNowPaise,
                    mode = it.purchase.paymentMode, notes = it.purchase.notes, source = it.purchase.source
                )
            }
        }
    } else {
        tradeRepository.sale(slipId).map { s ->
            s?.let {
                SlipDetail(
                    id = it.sale.id, slipNo = it.sale.slipNo, day = it.sale.day,
                    createdAt = it.sale.createdAt, partyId = it.sale.partyId,
                    partyName = it.sale.partyName,
                    lines = it.lines.map { l -> SlipDetailLine(l.categoryId, l.grossKg, l.deductionKg, l.netKg, l.ratePaise, l.amountPaise) },
                    totalPaise = it.sale.totalPaise, paidNowPaise = it.sale.paidNowPaise,
                    mode = it.sale.paymentMode, notes = it.sale.notes, source = "MANUAL"
                )
            }
        }
    }

    private val party: Flow<PartyEntity?> = slip.flatMapLatest { s ->
        s?.partyId?.let { partyRepository.party(it) } ?: flowOf(null)
    }

    val uiState: StateFlow<SlipDetailUiState> = combine(
        slip,
        party,
        catalogRepository.allCategories,
        settingsRepository.settings
    ) { s, p, categories, settings ->
        SlipDetailUiState(
            loading = false,
            mode = mode,
            slip = s,
            party = p,
            categories = categories.associateBy { it.id },
            settings = settings
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SlipDetailUiState(mode = mode))

    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            if (mode == VoiceMode.BUY) tradeRepository.deletePurchase(slipId) else tradeRepository.deleteSale(slipId)
            onDone()
        }
    }
}
