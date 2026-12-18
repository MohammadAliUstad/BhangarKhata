package com.bhangarkhata.app.ui.trucks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bhangarkhata.app.core.formatKgNumber
import com.bhangarkhata.app.core.newId
import com.bhangarkhata.app.core.paiseToInput
import com.bhangarkhata.app.core.parseKg
import com.bhangarkhata.app.core.parseRupeesToPaise
import com.bhangarkhata.app.core.today
import com.bhangarkhata.app.data.PartyRepository
import com.bhangarkhata.app.data.ReportRepository
import com.bhangarkhata.app.data.StockRow
import com.bhangarkhata.app.data.TradeRepository
import com.bhangarkhata.app.data.TruckDraft
import com.bhangarkhata.app.domain.CategoryKind
import com.bhangarkhata.app.domain.PartyType
import com.bhangarkhata.database.entity.CategoryEntity
import com.bhangarkhata.database.entity.PartyEntity
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TruckLineForm(val key: String, val categoryId: String, val kgText: String)

data class TruckForm(
    val loaded: Boolean = false,
    val millId: String? = null,
    val millName: String = "",
    val vehicleNo: String = "",
    val driverName: String = "",
    val lines: List<TruckLineForm> = emptyList(),
    val freightText: String = "",
    val otherText: String = "",
    val notes: String = "",
    val saving: Boolean = false
)

data class TruckEditorUiState(
    val isNew: Boolean,
    val form: TruckForm,
    val stock: List<StockRow>,
    val parties: List<PartyEntity>,
    val totalKg: Double,
    val canSave: Boolean
) {
    val categories: List<CategoryEntity> get() = stock.map { it.category }
}

class TruckEditorViewModel(
    private val truckId: String?,
    private val tradeRepository: TradeRepository,
    private val partyRepository: PartyRepository,
    reportRepository: ReportRepository
) : ViewModel() {
    private val form = MutableStateFlow(TruckForm(loaded = truckId == null))

    private val _saved = Channel<String>(Channel.BUFFERED)
    val saved: Flow<String> = _saved.receiveAsFlow()

    init {
        if (truckId != null) {
            viewModelScope.launch {
                val t = tradeRepository.getSale(truckId) ?: return@launch
                form.value = TruckForm(
                    loaded = true,
                    millId = t.sale.partyId,
                    millName = t.sale.partyName,
                    vehicleNo = t.sale.vehicleNo,
                    driverName = t.sale.driverName,
                    lines = t.lines.map { TruckLineForm(newId(), it.categoryId, formatKgNumber(it.netKg).replace(",", "")) },
                    freightText = paiseToInput(t.sale.freightPaise),
                    otherText = paiseToInput(t.sale.otherCostPaise),
                    notes = t.sale.notes
                )
            }
        }
    }

    val uiState: StateFlow<TruckEditorUiState> = combine(
        form,
        reportRepository.stock(today()),
        partyRepository.allParties
    ) { f, stock, parties ->
        val total = f.lines.sumOf { parseKg(it.kgText) ?: 0.0 }
        TruckEditorUiState(
            isNew = truckId == null,
            form = f,
            stock = stock.filter { it.category.isActive },
            parties = parties,
            totalKg = total,
            canSave = f.loaded && !f.saving && f.millName.isNotBlank() && f.lines.isNotEmpty() &&
                f.lines.all { (parseKg(it.kgText) ?: 0.0) > 0 }
        )
    }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000),
        TruckEditorUiState(truckId == null, TruckForm(), emptyList(), emptyList(), 0.0, false)
    )

    fun update(transform: (TruckForm) -> TruckForm) = form.update(transform)

    fun pickMill(party: PartyEntity) = form.update { it.copy(millId = party.id, millName = party.name) }

    fun createMill(name: String) {
        viewModelScope.launch { pickMill(partyRepository.findOrCreate(name, PartyType.MILL)) }
    }

    fun addLine(categoryId: String) = form.update {
        it.copy(lines = it.lines + TruckLineForm(newId(), categoryId, ""))
    }

    fun setLineKg(key: String, text: String) = form.update { f ->
        f.copy(lines = f.lines.map { if (it.key == key) it.copy(kgText = text) else it })
    }

    fun removeLine(key: String) = form.update { f -> f.copy(lines = f.lines.filterNot { it.key == key }) }

    /** Fills the load with every ferrous grade currently in the yard. */
    fun loadAllFerrous() {
        val stock = uiState.value.stock
        form.update { f ->
            f.copy(
                lines = stock
                    .filter { CategoryKind.of(it.category.kind) == CategoryKind.FERROUS && it.kg > 0.5 }
                    .map { TruckLineForm(newId(), it.category.id, formatKgNumber(it.kg).replace(",", "")) }
            )
        }
    }

    fun save() {
        val state = uiState.value
        if (!state.canSave) return
        form.update { it.copy(saving = true) }
        viewModelScope.launch {
            val f = form.value
            val id = tradeRepository.saveTruck(
                TruckDraft(
                    id = truckId,
                    day = today(),
                    millId = f.millId,
                    millName = f.millName,
                    vehicleNo = f.vehicleNo,
                    driverName = f.driverName,
                    lines = f.lines.map { it.categoryId to (parseKg(it.kgText) ?: 0.0) },
                    freightPaise = parseRupeesToPaise(f.freightText) ?: 0L,
                    otherCostPaise = parseRupeesToPaise(f.otherText) ?: 0L,
                    notes = f.notes
                )
            )
            form.update { it.copy(saving = false) }
            _saved.send(id)
        }
    }
}
