package com.bhangarkhata.app.ui.ratecard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bhangarkhata.app.ai.RateCardOutcome
import com.bhangarkhata.app.ai.RateCardService
import com.bhangarkhata.app.core.formatKgNumber
import com.bhangarkhata.app.core.parseRupeesToPaise
import com.bhangarkhata.app.core.paiseToInput
import com.bhangarkhata.app.core.today
import com.bhangarkhata.app.data.CatalogRepository
import com.bhangarkhata.app.data.MarketRateInput
import com.bhangarkhata.app.data.MarketRateRepository
import com.bhangarkhata.app.data.RatePair
import com.bhangarkhata.app.platform.IncomingShare
import com.bhangarkhata.app.platform.SharedIntake
import com.bhangarkhata.database.entity.CategoryEntity
import com.bhangarkhata.database.entity.MarketRateEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

enum class RateCardProblem { NOT_READY, OFFLINE, FAILED, NOTHING_FOUND }

/** One rate read off the card, as the person checks it before saving. */
data class RateRow(
    val key: Int,
    val label: String,
    val categoryId: String?,
    /** Rupees per kg, as typed. */
    val rateText: String,
    /** What the card actually said, e.g. "33500 / ton", to check the conversion against. */
    val asWritten: String,
    val note: String,
    val include: Boolean = true
) {
    val ratePaise: Long? get() = parseRupeesToPaise(rateText)?.takeIf { it > 0 }
}

data class RateCardUiState(
    val text: String = "",
    val image: ByteArray? = null,
    val reading: Boolean = false,
    val saving: Boolean = false,
    val problem: RateCardProblem? = null,
    val source: String = "",
    val day: String = today(),
    val rows: List<RateRow> = emptyList(),
    /** Also put matched rates on today's board as the yard's selling rate. */
    val setSellRates: Boolean = false,
    val categories: List<CategoryEntity> = emptyList(),
    val history: List<MarketRateEntity> = emptyList(),
    /** How many rates the last save kept; shown once. */
    val savedCount: Int? = null
) {
    val canRead: Boolean get() = !reading && (text.isNotBlank() || image != null)
    val reviewing: Boolean get() = rows.isNotEmpty()
}

class RateCardViewModel(
    private val service: RateCardService,
    private val marketRateRepository: MarketRateRepository,
    private val catalogRepository: CatalogRepository
) : ViewModel() {
    private val state = MutableStateFlow(RateCardUiState())
    val uiState: StateFlow<RateCardUiState> = state.asStateFlow()

    init {
        viewModelScope.launch {
            catalogRepository.allCategories.collect { all -> state.update { it.copy(categories = all.filter { c -> c.isActive }) } }
        }
        viewModelScope.launch {
            marketRateRepository.recent().collect { list -> state.update { it.copy(history = list) } }
        }
        // Something forwarded from WhatsApp, now or while this screen is open: read it straight away.
        viewModelScope.launch {
            IncomingShare.intake.collect { if (it != null) IncomingShare.take()?.let(::takeShared) }
        }
    }

    private fun takeShared(intake: SharedIntake) {
        state.update {
            RateCardUiState(
                text = intake.text.orEmpty(),
                image = intake.image,
                categories = it.categories,
                history = it.history
            )
        }
        read()
    }

    fun setText(text: String) = state.update { it.copy(text = text, problem = null, savedCount = null) }

    fun setImage(jpeg: ByteArray?) {
        if (jpeg != null) state.update { it.copy(image = jpeg, problem = null, savedCount = null) }
    }

    fun clearImage() = state.update { it.copy(image = null) }

    fun read() {
        val current = state.value
        if (!current.canRead) return
        state.update { it.copy(reading = true, problem = null, savedCount = null) }
        viewModelScope.launch {
            when (val outcome = service.read(current.text, current.image)) {
                is RateCardOutcome.Read -> {
                    val card = outcome.card
                    val rows = card.items.mapIndexed { i, item ->
                        RateRow(
                            key = i,
                            label = item.label,
                            categoryId = item.categoryId,
                            rateText = paiseToInput((item.ratePerKg * 100).roundToLong()),
                            asWritten = "${formatKgNumber(item.rate)} / ${unitLabel(item.unit)}",
                            note = item.note
                        )
                    }
                    state.update {
                        it.copy(
                            reading = false,
                            rows = rows,
                            source = card.source,
                            day = card.day.ifBlank { today() },
                            problem = if (rows.isEmpty()) RateCardProblem.NOTHING_FOUND else null
                        )
                    }
                }
                RateCardOutcome.NotReady -> state.update { it.copy(reading = false, problem = RateCardProblem.NOT_READY) }
                RateCardOutcome.Offline -> state.update { it.copy(reading = false, problem = RateCardProblem.OFFLINE) }
                RateCardOutcome.Failed -> state.update { it.copy(reading = false, problem = RateCardProblem.FAILED) }
            }
        }
    }

    fun setSource(source: String) = state.update { it.copy(source = source) }

    fun setSellRates(on: Boolean) = state.update { it.copy(setSellRates = on) }

    fun editRow(key: Int, change: (RateRow) -> RateRow) = state.update { s ->
        s.copy(rows = s.rows.map { if (it.key == key) change(it) else it })
    }

    /** Back to an empty card, keeping nothing that was read. */
    fun discard() = state.update { RateCardUiState(categories = it.categories, history = it.history) }

    fun save() {
        val current = state.value
        val keep = current.rows.filter { it.include && it.ratePaise != null }
        if (keep.isEmpty() || current.saving) return
        state.update { it.copy(saving = true) }
        viewModelScope.launch {
            marketRateRepository.save(
                day = current.day,
                source = current.source,
                rates = keep.map { MarketRateInput(it.label, it.categoryId, it.ratePaise!!, it.note) }
            )
            if (current.setSellRates) {
                val day = today()
                val board = catalogRepository.ratesForDay(day).first()
                val changed = keep.filter { it.categoryId != null }.associate { row ->
                    val id = row.categoryId!!
                    id to RatePair(buyPaise = board[id]?.buyPaise ?: 0, sellPaise = row.ratePaise!!)
                }
                if (changed.isNotEmpty()) catalogRepository.saveRates(day, changed)
            }
            state.update {
                RateCardUiState(categories = it.categories, history = it.history, savedCount = keep.size)
            }
        }
    }

    fun deleteSaved(id: String) {
        viewModelScope.launch { marketRateRepository.delete(id) }
    }

    private fun unitLabel(unit: String): String = when (unit) {
        "TON" -> "ton"
        "QUINTAL" -> "quintal"
        else -> "kg"
    }
}
