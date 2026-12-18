package com.bhangarkhata.app.ui.rates

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bhangarkhata.app.core.paiseToInput
import com.bhangarkhata.app.core.parseRupeesToPaise
import com.bhangarkhata.app.core.today
import com.bhangarkhata.app.data.CatalogRepository
import com.bhangarkhata.app.data.RatePair
import com.bhangarkhata.app.domain.CategoryKind
import com.bhangarkhata.database.entity.CategoryEntity
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RateEdit(val buyText: String, val sellText: String)

data class RatesUiState(
    val day: String,
    val categories: List<CategoryEntity> = emptyList(),
    val edits: Map<String, RateEdit> = emptyMap(),
    val dirty: Boolean = false
)

class RatesViewModel(private val catalogRepository: CatalogRepository) : ViewModel() {
    private val day = today()
    private val edits = MutableStateFlow<Map<String, RateEdit>?>(null)
    private val dirty = MutableStateFlow(false)

    private val _saved = Channel<Unit>(Channel.BUFFERED)
    val saved: Flow<Unit> = _saved.receiveAsFlow()

    init {
        viewModelScope.launch {
            val current = catalogRepository.ratesForDay(day).first()
            edits.value = current.mapValues { (_, pair) ->
                RateEdit(paiseToInput(pair.buyPaise), paiseToInput(pair.sellPaise))
            }
        }
    }

    val uiState: StateFlow<RatesUiState> = combine(
        catalogRepository.activeCategories,
        edits,
        dirty
    ) { categories, e, d ->
        RatesUiState(day = day, categories = categories, edits = e.orEmpty(), dirty = d)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RatesUiState(day = day))

    fun setBuy(categoryId: String, text: String) = edit(categoryId) { it.copy(buyText = text) }
    fun setSell(categoryId: String, text: String) = edit(categoryId) { it.copy(sellText = text) }

    private fun edit(categoryId: String, transform: (RateEdit) -> RateEdit) {
        edits.update { map ->
            val m = map.orEmpty()
            m + (categoryId to transform(m[categoryId] ?: RateEdit("", "")))
        }
        dirty.value = true
    }

    fun save() {
        viewModelScope.launch {
            val rates = edits.value.orEmpty().mapNotNull { (id, e) ->
                val buy = parseRupeesToPaise(e.buyText) ?: 0L
                val sell = parseRupeesToPaise(e.sellText) ?: 0L
                if (buy == 0L && sell == 0L) null else id to RatePair(buy, sell)
            }.toMap()
            catalogRepository.saveRates(day, rates)
            dirty.value = false
            _saved.send(Unit)
        }
    }

    fun addCategory(nameEn: String, nameHi: String, nameUr: String, kind: CategoryKind) {
        viewModelScope.launch { catalogRepository.addCategory(nameEn, nameHi, nameUr, kind) }
    }
}
