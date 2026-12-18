package com.bhangarkhata.app.ui.trucks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bhangarkhata.app.core.today
import com.bhangarkhata.app.data.AppSettings
import com.bhangarkhata.app.data.CashRepository
import com.bhangarkhata.app.data.CatalogRepository
import com.bhangarkhata.app.data.MillWeighing
import com.bhangarkhata.app.data.ReportRepository
import com.bhangarkhata.app.data.SettingsRepository
import com.bhangarkhata.app.data.TradeRepository
import com.bhangarkhata.app.data.TruckResult
import com.bhangarkhata.app.domain.Direction
import com.bhangarkhata.app.domain.PaymentMode
import com.bhangarkhata.app.domain.TruckStatus
import com.bhangarkhata.database.entity.CategoryEntity
import com.bhangarkhata.database.entity.PaymentEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TruckDetailUiState(
    val loading: Boolean = true,
    val result: TruckResult? = null,
    val payments: List<PaymentEntity> = emptyList(),
    val categories: Map<String, CategoryEntity> = emptyMap(),
    val settings: AppSettings = AppSettings()
) {
    val receivedPaise: Long get() = payments.filter { it.direction == Direction.IN.name }.sumOf { it.amountPaise }
    val pendingPaise: Long get() = (result?.truck?.sale?.totalPaise ?: 0L) - receivedPaise
}

class TruckDetailViewModel(
    private val truckId: String,
    private val tradeRepository: TradeRepository,
    private val cashRepository: CashRepository,
    reportRepository: ReportRepository,
    catalogRepository: CatalogRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    val uiState: StateFlow<TruckDetailUiState> = combine(
        reportRepository.truckResult(truckId),
        cashRepository.paymentsForSale(truckId),
        catalogRepository.allCategories,
        settingsRepository.settings
    ) { result, payments, categories, settings ->
        TruckDetailUiState(
            loading = false,
            result = result,
            payments = payments,
            categories = categories.associateBy { it.id },
            settings = settings
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TruckDetailUiState())

    fun saveWeighing(weighing: MillWeighing) {
        viewModelScope.launch {
            tradeRepository.recordMillWeighing(truckId, weighing)
            settleIfPaid()
        }
    }

    fun addReceipt(amountPaise: Long, mode: PaymentMode, note: String) {
        val sale = uiState.value.result?.truck?.sale ?: return
        viewModelScope.launch {
            cashRepository.addPayment(
                partyId = sale.partyId,
                partyName = sale.partyName,
                day = today(),
                amountPaise = amountPaise,
                direction = Direction.IN,
                mode = mode,
                note = note,
                saleId = sale.id
            )
            settleIfPaid()
        }
    }

    fun deleteReceipt(paymentId: String) {
        viewModelScope.launch {
            cashRepository.deletePayment(paymentId)
            settleIfPaid()
        }
    }

    /** A weighed truck whose money has all come in is PAID; if a receipt is removed it goes back. */
    private suspend fun settleIfPaid() {
        val sale = tradeRepository.getSale(truckId)?.sale ?: return
        if (sale.truckStatus == TruckStatus.LOADED.name) return
        val received = cashRepository.paymentsForSale(truckId).first()
            .filter { it.direction == Direction.IN.name }.sumOf { it.amountPaise }
        val target = if (received >= sale.totalPaise && sale.totalPaise > 0) TruckStatus.PAID else TruckStatus.WEIGHED
        if (sale.truckStatus != target.name) tradeRepository.setTruckStatus(truckId, target)
    }

    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            tradeRepository.deleteSale(truckId)
            onDone()
        }
    }
}
