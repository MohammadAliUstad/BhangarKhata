package com.bhangarkhata.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bhangarkhata.app.core.today
import com.bhangarkhata.app.data.AppSettings
import com.bhangarkhata.app.data.CashRepository
import com.bhangarkhata.app.data.CatalogRepository
import com.bhangarkhata.app.data.ReportRepository
import com.bhangarkhata.app.data.SettingsRepository
import com.bhangarkhata.app.data.TradeRepository
import com.bhangarkhata.app.domain.CategoryKind
import com.bhangarkhata.app.domain.TruckStatus
import com.bhangarkhata.database.entity.CategoryEntity
import com.bhangarkhata.database.model.KgAndAmount
import com.bhangarkhata.database.model.PurchaseWithLines
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val day: String = today(),
    val settings: AppSettings = AppSettings(),
    val bought: KgAndAmount = KgAndAmount(0.0, 0),
    val purchaseCount: Int = 0,
    val sold: KgAndAmount = KgAndAmount(0.0, 0),
    val expectedCashPaise: Long = 0,
    val ferrousStockKg: Double = 0.0,
    val trucksAwaitingMill: Int = 0,
    val millDuePaise: Long = 0,
    val ratesMissing: Boolean = false,
    val carriedFromDay: String? = null,
    val recentPurchases: List<PurchaseWithLines> = emptyList(),
    val categories: Map<String, CategoryEntity> = emptyMap()
)

class HomeViewModel(
    tradeRepository: TradeRepository,
    catalogRepository: CatalogRepository,
    cashRepository: CashRepository,
    reportRepository: ReportRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {
    private val day = today()

    private val todayTrade = combine(
        tradeRepository.purchaseDayTotals(day),
        tradeRepository.purchaseDayCount(day),
        tradeRepository.saleDayTotals(day),
        tradeRepository.purchasesForDay(day)
    ) { bought, count, sold, purchases -> Quad(bought, count, sold, purchases) }

    private val yard = combine(
        reportRepository.stock(day),
        reportRepository.truckResults(),
        catalogRepository.ratesForDay(day),
        catalogRepository.carriedFromDay,
        catalogRepository.allCategories
    ) { stock, trucks, rates, carried, categories ->
        val ferrous = stock.filter { CategoryKind.of(it.category.kind) == CategoryKind.FERROUS }
        val awaiting = trucks.filter { it.truck.sale.truckStatus != TruckStatus.PAID.name }
        YardSnapshot(
            ferrousKg = ferrous.sumOf { it.kg.coerceAtLeast(0.0) },
            trucksAwaiting = awaiting.size,
            millDuePaise = awaiting.sumOf { it.truck.sale.totalPaise },
            ratesMissing = rates.isEmpty(),
            carriedFrom = carried,
            categories = categories.associateBy { it.id }
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        todayTrade,
        yard,
        cashRepository.dayBook(day).map { it.expectedCashPaise },
        settingsRepository.settings
    ) { trade, yard, cash, settings ->
        HomeUiState(
            day = day,
            settings = settings,
            bought = trade.a,
            purchaseCount = trade.b,
            sold = trade.c,
            expectedCashPaise = cash,
            ferrousStockKg = yard.ferrousKg,
            trucksAwaitingMill = yard.trucksAwaiting,
            millDuePaise = yard.millDuePaise,
            ratesMissing = yard.ratesMissing,
            carriedFromDay = yard.carriedFrom,
            recentPurchases = trade.d.take(5),
            categories = yard.categories
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    private data class Quad(val a: KgAndAmount, val b: Int, val c: KgAndAmount, val d: List<PurchaseWithLines>)

    private data class YardSnapshot(
        val ferrousKg: Double,
        val trucksAwaiting: Int,
        val millDuePaise: Long,
        val ratesMissing: Boolean,
        val carriedFrom: String?,
        val categories: Map<String, CategoryEntity>
    )
}
