package com.bhangarkhata.app.ui.slip

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bhangarkhata.app.ai.ParsedEntry
import com.bhangarkhata.app.ai.VoiceEntryService
import com.bhangarkhata.app.ai.VoiceMode
import com.bhangarkhata.app.core.lineAmountPaise
import com.bhangarkhata.app.core.newId
import com.bhangarkhata.app.core.paiseToInput
import com.bhangarkhata.app.core.parseKg
import com.bhangarkhata.app.core.parseRupeesToPaise
import com.bhangarkhata.app.core.today
import com.bhangarkhata.app.data.CatalogRepository
import com.bhangarkhata.app.data.LineInput
import com.bhangarkhata.app.data.PartyRepository
import com.bhangarkhata.app.data.RatePair
import com.bhangarkhata.app.data.SettingsRepository
import com.bhangarkhata.app.data.SlipDraft
import com.bhangarkhata.app.data.TradeRepository
import com.bhangarkhata.app.domain.EntrySource
import com.bhangarkhata.app.domain.PartyType
import com.bhangarkhata.app.domain.PaymentMode
import com.bhangarkhata.app.domain.SlipLine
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
import kotlin.math.roundToLong

/** Half a second of 16 kHz 16-bit audio: anything shorter was a mis-tap. */
private const val MIN_AUDIO_BYTES = 16_000

data class SlipForm(
    val loaded: Boolean = false,
    val partyId: String? = null,
    val partyName: String = "",
    val lines: List<SlipLine> = emptyList(),
    val paidText: String = "",
    /** Until someone types in "paid", it follows the total (walk-ins are paid on the spot). */
    val paidFollowsTotal: Boolean = true,
    val mode: PaymentMode = PaymentMode.CASH,
    val notes: String = "",
    val source: EntrySource = EntrySource.MANUAL,
    val voiceBusy: Boolean = false,
    val lastTranscript: String? = null,
    val voiceEngine: String? = null,
    val voiceFoundNothing: Boolean = false,
    val saving: Boolean = false,
    val showErrors: Boolean = false
)

data class SlipLineView(
    val line: SlipLine,
    val category: CategoryEntity?,
    val netKg: Double,
    val ratePaise: Long,
    val amountPaise: Long,
    val todayRatePaise: Long,
    val isValid: Boolean
)

data class SlipEditorUiState(
    val mode: VoiceMode,
    val isNew: Boolean,
    val form: SlipForm,
    val categories: List<CategoryEntity>,
    val parties: List<PartyEntity>,
    val lines: List<SlipLineView>,
    val totalPaise: Long,
    val totalKg: Double,
    val paidPaise: Long,
    val voiceLanguage: String,
    /** Record audio and send it to the server (Soniox + Gemini), instead of the phone's voice typing. */
    val serverVoice: Boolean,
    val canSave: Boolean
)

sealed interface SlipEvent {
    data class Saved(val id: String) : SlipEvent
    /** The server couldn't be reached: hear it again with the phone's own voice typing. */
    data object UsePhoneVoice : SlipEvent
}

class SlipEditorViewModel(
    private val mode: VoiceMode,
    private val slipId: String?,
    private val catalogRepository: CatalogRepository,
    private val partyRepository: PartyRepository,
    private val tradeRepository: TradeRepository,
    private val settingsRepository: SettingsRepository,
    private val voiceEntryService: VoiceEntryService
) : ViewModel() {

    private val day = today()
    private val form = MutableStateFlow(SlipForm(loaded = slipId == null))
    private val rates: StateFlow<Map<String, RatePair>> = catalogRepository.ratesForDay(day)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val _events = Channel<SlipEvent>(Channel.BUFFERED)
    val events: Flow<SlipEvent> = _events.receiveAsFlow()

    init {
        if (slipId != null) viewModelScope.launch { loadExisting(slipId) }
    }

    val uiState: StateFlow<SlipEditorUiState> = combine(
        form,
        catalogRepository.activeCategories,
        partyRepository.allParties,
        rates,
        settingsRepository.settings
    ) { f, categories, parties, rateMap, settings ->
        val byId = categories.associateBy { it.id }
        val views = f.lines.map { line ->
            val gross = parseKg(line.grossKgText) ?: 0.0
            val ded = parseKg(line.deductionKgText) ?: 0.0
            val net = (gross - ded).coerceAtLeast(0.0)
            val rate = parseRupeesToPaise(line.rateText) ?: 0L
            SlipLineView(
                line = line,
                category = byId[line.categoryId],
                netKg = net,
                ratePaise = rate,
                amountPaise = lineAmountPaise(net, rate),
                todayRatePaise = rateMap[line.categoryId]?.let { if (mode == VoiceMode.BUY) it.buyPaise else it.sellPaise } ?: 0L,
                isValid = gross > 0 && ded < gross && rate > 0
            )
        }
        val total = views.sumOf { it.amountPaise }
        val paid = when {
            f.mode == PaymentMode.CREDIT -> 0L
            f.paidFollowsTotal -> total
            else -> parseRupeesToPaise(f.paidText) ?: 0L
        }
        SlipEditorUiState(
            mode = mode,
            isNew = slipId == null,
            form = f,
            categories = categories,
            parties = parties,
            lines = views,
            totalPaise = total,
            totalKg = views.sumOf { it.netKg },
            paidPaise = paid,
            voiceLanguage = settings.voiceLanguage,
            serverVoice = voiceEntryService.usesServer(settings),
            canSave = f.loaded && !f.saving && views.isNotEmpty() && views.all { it.isValid } &&
                f.partyName.isNotBlank()
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyState())

    private fun emptyState() = SlipEditorUiState(
        mode = mode, isNew = slipId == null, form = form.value, categories = emptyList(), parties = emptyList(),
        lines = emptyList(), totalPaise = 0, totalKg = 0.0, paidPaise = 0, voiceLanguage = "hi-IN", serverVoice = false, canSave = false
    )

    private suspend fun loadExisting(id: String) {
        if (mode == VoiceMode.BUY) {
            val p = tradeRepository.getPurchase(id) ?: return
            form.value = SlipForm(
                loaded = true,
                partyId = p.purchase.partyId,
                partyName = p.purchase.partyName,
                lines = p.lines.map {
                    SlipLine(
                        key = newId(),
                        categoryId = it.categoryId,
                        grossKgText = kgText(it.grossKg),
                        deductionKgText = if (it.deductionKg > 0) kgText(it.deductionKg) else "",
                        rateText = paiseToInput(it.ratePaise)
                    )
                },
                paidText = paiseToInput(p.purchase.paidNowPaise),
                paidFollowsTotal = false,
                mode = PaymentMode.of(p.purchase.paymentMode),
                notes = p.purchase.notes,
                source = EntrySource.entries.firstOrNull { it.name == p.purchase.source } ?: EntrySource.MANUAL
            )
        } else {
            val s = tradeRepository.getSale(id) ?: return
            form.value = SlipForm(
                loaded = true,
                partyId = s.sale.partyId,
                partyName = s.sale.partyName,
                lines = s.lines.map {
                    SlipLine(
                        key = newId(),
                        categoryId = it.categoryId,
                        grossKgText = kgText(it.grossKg),
                        deductionKgText = if (it.deductionKg > 0) kgText(it.deductionKg) else "",
                        rateText = paiseToInput(it.ratePaise)
                    )
                },
                paidText = paiseToInput(s.sale.paidNowPaise),
                paidFollowsTotal = false,
                mode = PaymentMode.of(s.sale.paymentMode),
                notes = s.sale.notes
            )
        }
    }

    // ---- Party --------------------------------------------------------------------------------

    fun pickParty(party: PartyEntity) = form.update {
        it.copy(partyId = party.id, partyName = party.name)
    }

    fun walkIn(name: String) = form.update { it.copy(partyId = null, partyName = name.trim()) }

    fun createParty(name: String) {
        viewModelScope.launch {
            val type = if (mode == VoiceMode.BUY) PartyType.SELLER else PartyType.BUYER
            val party = partyRepository.findOrCreate(name, type)
            pickParty(party)
        }
    }

    // ---- Lines --------------------------------------------------------------------------------

    fun addLine(categoryId: String) = form.update {
        it.copy(lines = it.lines + SlipLine(key = newId(), categoryId = categoryId, rateText = todayRateText(categoryId)))
    }

    fun updateLine(key: String, transform: (SlipLine) -> SlipLine) = form.update { f ->
        f.copy(lines = f.lines.map { if (it.key == key) transform(it).copy(fromVoice = false) else it })
    }

    fun removeLine(key: String) = form.update { f -> f.copy(lines = f.lines.filterNot { it.key == key }) }

    // ---- Payment ------------------------------------------------------------------------------

    fun setPaid(text: String) = form.update { it.copy(paidText = text, paidFollowsTotal = false) }

    fun payFull() = form.update { it.copy(paidFollowsTotal = true, paidText = "", mode = if (it.mode == PaymentMode.CREDIT) PaymentMode.CASH else it.mode) }

    fun setMode(mode: PaymentMode) = form.update { it.copy(mode = mode) }

    fun setNotes(notes: String) = form.update { it.copy(notes = notes) }

    // ---- Voice --------------------------------------------------------------------------------

    fun onTranscript(text: String?) {
        if (text.isNullOrBlank()) return
        form.update { it.copy(voiceBusy = true, lastTranscript = text, voiceFoundNothing = false) }
        viewModelScope.launch {
            val parsed = runCatching { voiceEntryService.parse(text, mode, rates.value) }.getOrNull()
            applyParsed(parsed)
        }
    }

    /** Recorded audio from the phone's mic: the server hears it and reads it into the slip. */
    fun onAudio(pcm: ByteArray) {
        if (pcm.size < MIN_AUDIO_BYTES) return
        form.update { it.copy(voiceBusy = true, lastTranscript = null, voiceFoundNothing = false) }
        viewModelScope.launch {
            val parsed = runCatching { voiceEntryService.parseAudio(pcm, mode, rates.value) }.getOrNull()
            if (parsed == null) {
                form.update { it.copy(voiceBusy = false) }
                _events.send(SlipEvent.UsePhoneVoice)
                return@launch
            }
            form.update { it.copy(lastTranscript = parsed.transcript?.takeIf { t -> t.isNotBlank() }) }
            applyParsed(parsed)
        }
    }

    private suspend fun applyParsed(parsed: ParsedEntry?) {
        if (parsed == null || (parsed.lines.isEmpty() && parsed.partyName.isNullOrBlank())) {
            form.update { it.copy(voiceBusy = false, voiceFoundNothing = true) }
            return
        }
        // Match the spoken name to a known party; otherwise keep it as a walk-in name.
        val known = parsed.partyName?.let { name ->
            partyRepository.getAll().firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
        }
        val newLines = parsed.lines.map { l ->
            SlipLine(
                key = newId(),
                categoryId = l.categoryId,
                grossKgText = kgText(l.grossKg),
                deductionKgText = if (l.deductionKg > 0) kgText(l.deductionKg) else "",
                rateText = l.ratePerKg?.let { paiseToInput((it * 100).roundToLong()) } ?: todayRateText(l.categoryId),
                fromVoice = true
            )
        }
        val spokenMode = parsed.paymentMode?.let { m -> PaymentMode.entries.firstOrNull { it.name == m } }
        form.update { f ->
            f.copy(
                voiceBusy = false,
                voiceEngine = parsed.engine,
                voiceFoundNothing = newLines.isEmpty(),
                source = EntrySource.VOICE,
                partyId = if (f.partyName.isBlank()) known?.id else f.partyId,
                partyName = if (f.partyName.isBlank()) (known?.name ?: parsed.partyName?.trim().orEmpty()) else f.partyName,
                lines = f.lines + newLines,
                mode = spokenMode ?: f.mode,
                paidText = parsed.paidAmount?.let { paiseToInput((it * 100).roundToLong()) } ?: f.paidText,
                paidFollowsTotal = if (parsed.paidAmount != null) false else f.paidFollowsTotal
            )
        }
    }

    fun dismissVoiceNotice() = form.update { it.copy(voiceFoundNothing = false, lastTranscript = null, voiceEngine = null) }

    // ---- Save ---------------------------------------------------------------------------------

    fun save() {
        val state = uiState.value
        if (!state.canSave) {
            form.update { it.copy(showErrors = true) }
            return
        }
        form.update { it.copy(saving = true) }
        viewModelScope.launch {
            val f = form.value
            val draft = SlipDraft(
                id = slipId,
                day = day,
                partyId = f.partyId,
                partyName = f.partyName,
                lines = state.lines.map {
                    LineInput(
                        categoryId = it.line.categoryId,
                        grossKg = parseKg(it.line.grossKgText) ?: 0.0,
                        deductionKg = parseKg(it.line.deductionKgText) ?: 0.0,
                        ratePaise = it.ratePaise
                    )
                },
                paidNowPaise = state.paidPaise.coerceAtLeast(0),
                mode = f.mode,
                notes = f.notes,
                source = f.source
            )
            val id = if (mode == VoiceMode.BUY) tradeRepository.savePurchase(draft) else tradeRepository.saveCounterSale(draft)
            form.update { it.copy(saving = false) }
            _events.send(SlipEvent.Saved(id))
        }
    }

    private fun todayRateText(categoryId: String): String {
        val pair = rates.value[categoryId] ?: return ""
        return paiseToInput(if (mode == VoiceMode.BUY) pair.buyPaise else pair.sellPaise)
    }

    private fun kgText(kg: Double): String {
        val tenths = (kg * 10).roundToLong()
        return if (tenths % 10 == 0L) (tenths / 10).toString() else "${tenths / 10}.${tenths % 10}"
    }
}
