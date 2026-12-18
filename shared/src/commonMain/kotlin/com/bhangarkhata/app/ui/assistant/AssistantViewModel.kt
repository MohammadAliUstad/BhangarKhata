package com.bhangarkhata.app.ui.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bhangarkhata.app.ai.AiAction
import com.bhangarkhata.app.ai.AiQuestion
import com.bhangarkhata.app.ai.AssistantDraft
import com.bhangarkhata.app.ai.AssistantDraftFactory
import com.bhangarkhata.app.ai.AssistantOutcome
import com.bhangarkhata.app.ai.AssistantSaver
import com.bhangarkhata.app.ai.AssistantService
import com.bhangarkhata.app.ai.AssistantTurn
import com.bhangarkhata.app.ai.TruckHint
import com.bhangarkhata.app.ai.problem
import com.bhangarkhata.app.core.today
import com.bhangarkhata.app.data.PartyRepository
import com.bhangarkhata.app.data.SettingsRepository
import com.bhangarkhata.database.entity.CategoryEntity
import com.bhangarkhata.database.entity.PartyEntity
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the assistant's card shows. Listening is the recorder's own state, shown over any of these. */
enum class AssistantPhase {
    /** Ready: "Tell me what happened". */
    IDLE,
    THINKING,
    /** Cards to check and save. */
    RESULTS,
    /** A question back, with quick answers. */
    ASKING,
    /** A reply with nothing to log (small talk, a balance asked about). */
    REPLY,
    SAVED,
    ERROR
}

enum class AssistantError {
    /** No internet or the server is down. */
    OFFLINE,
    /** Nothing was heard. */
    NOT_HEARD,
    /** Words were heard but there was nothing to log in them. */
    NOTHING_FOUND
}

data class AssistantUiState(
    val phase: AssistantPhase = AssistantPhase.IDLE,
    val drafts: List<AssistantDraft> = emptyList(),
    val question: AiQuestion? = null,
    val reply: String? = null,
    val error: AssistantError? = null,
    /** What the assistant heard last, shown small under the cards so a mishearing is easy to spot. */
    val heard: String = "",
    val savedCount: Int = 0,
    val saving: Boolean = false,
    val serverReady: Boolean = true,
    /** Speech language for the phone's own recogniser, used when there's no server. */
    val voiceLanguage: String = "hi-IN",
    val categories: Map<String, CategoryEntity> = emptyMap(),
    val parties: List<PartyEntity> = emptyList(),
    val openTrucks: List<TruckHint> = emptyList()
) {
    val canSave: Boolean get() = drafts.isNotEmpty() && drafts.all { it.problem() == null } && !saving
}

/**
 * Mynt's June, for the yard: tap the mic, say everything that happened, check the cards, save.
 * The recording itself happens in the overlay (it needs the mic permission); this gets the audio.
 */
class AssistantViewModel(
    private val service: AssistantService,
    private val saver: AssistantSaver,
    private val partyRepository: PartyRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AssistantUiState())
    val state: StateFlow<AssistantUiState> = _state.asStateFlow()

    /** The request so far while the assistant waits for an answer to its question. */
    private var turns: List<AssistantTurn> = emptyList()

    /** The last thing sent, so Try again resends it instead of asking to speak again. */
    private var lastAudio: ByteArray? = null
    private var lastText: String? = null
    private var lastLanguage: String = "en"

    private var job: Job? = null

    init {
        refresh()
    }

    /** Fresh context each time the assistant opens: new parties, trucks and settings since last time. */
    fun refresh() {
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            _state.update {
                it.copy(
                    serverReady = service.serverReady(),
                    voiceLanguage = settings.voiceLanguage,
                    categories = service.activeCategories().associateBy { c -> c.id },
                    parties = partyRepository.getAll(),
                    openTrucks = service.openTrucks()
                )
            }
        }
    }

    fun onAudio(pcm: ByteArray, language: String) {
        if (pcm.size < MIN_AUDIO_BYTES) {
            fail(AssistantError.NOT_HEARD)
            return
        }
        send(audio = pcm, text = null, language = language)
    }

    /** Typed text, a tapped quick answer, or what the phone's recogniser heard. */
    fun onText(text: String, language: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        send(audio = null, text = trimmed, language = language)
    }

    fun onNothingHeard() = fail(AssistantError.NOT_HEARD)

    fun retry() {
        val audio = lastAudio
        val text = lastText
        when {
            audio != null -> send(audio, null, lastLanguage)
            text != null -> send(null, text, lastLanguage)
            else -> _state.update { it.copy(phase = AssistantPhase.IDLE, error = null) }
        }
    }

    fun stop() {
        job?.cancel()
        _state.update { it.copy(phase = settledPhase(it), error = null) }
    }

    private fun send(audio: ByteArray?, text: String?, language: String) {
        lastAudio = audio
        lastText = text
        lastLanguage = language
        val answering = _state.value.phase == AssistantPhase.ASKING
        val conversation = if (answering) turns else emptyList()
        _state.update { it.copy(phase = AssistantPhase.THINKING, error = null, reply = null) }
        job?.cancel()
        job = viewModelScope.launch {
            if (!service.serverReady()) {
                // Only text gets here without a server: the phone heard it.
                handleOffline(text.orEmpty())
                return@launch
            }
            when (val outcome = service.ask(audio, text, conversation, language)) {
                is AssistantOutcome.Replied -> handle(outcome, conversation)
                AssistantOutcome.Offline -> {
                    if (audio == null && text != null) handleOffline(text) else fail(AssistantError.OFFLINE)
                }
                is AssistantOutcome.Failed -> {
                    val heard = outcome.transcript?.takeIf { it.isNotBlank() } ?: text
                    if (heard != null) handleOffline(heard) else fail(AssistantError.OFFLINE)
                }
            }
        }
    }

    private suspend fun handle(outcome: AssistantOutcome.Replied, conversation: List<AssistantTurn>) {
        val r = outcome.response
        val heard = r.transcript.orEmpty()
        when (r.status) {
            "DONE" -> {
                turns = emptyList()
                addDrafts(r.actions, heard)
            }
            "QUESTION" -> {
                val question = r.question ?: return fail(AssistantError.NOTHING_FOUND)
                val asked = if (conversation.isEmpty()) listOf(AssistantTurn("user", heard)) else conversation + AssistantTurn("user", heard)
                turns = asked + AssistantTurn("assistant", question.text)
                _state.update { it.copy(phase = AssistantPhase.ASKING, question = question, heard = heard) }
            }
            "CHAT" -> {
                turns = emptyList()
                _state.update {
                    it.copy(
                        phase = if (it.drafts.isNotEmpty()) AssistantPhase.RESULTS else AssistantPhase.REPLY,
                        reply = r.reply,
                        question = null,
                        heard = heard
                    )
                }
            }
            else -> {
                turns = emptyList()
                _state.update { it.copy(heard = heard, question = null) }
                fail(if (heard.isBlank()) AssistantError.NOT_HEARD else AssistantError.NOTHING_FOUND)
            }
        }
    }

    /** No server, or it failed after hearing: the phone's parser reads the words as a purchase. */
    private suspend fun handleOffline(text: String) {
        val actions = service.parseOffline(text)
        if (actions.isEmpty()) {
            _state.update { it.copy(heard = text) }
            fail(if (service.serverReady()) AssistantError.OFFLINE else AssistantError.NOTHING_FOUND)
        } else {
            turns = emptyList()
            addDrafts(actions, text)
        }
    }

    private suspend fun addDrafts(actions: List<AiAction>, heard: String) {
        val settings = settingsRepository.settings.first()
        val rates = service.rates()
        val factory = AssistantDraftFactory(
            today = today(),
            buyRates = rates.mapValues { it.value.buyPaise },
            sellRates = rates.mapValues { it.value.sellPaise },
            gstPercent = settings.gstPercent,
            tdsPercent = settings.tdsPercent
        )
        val drafts = factory.from(actions)
        if (drafts.isEmpty()) {
            _state.update { it.copy(heard = heard) }
            fail(AssistantError.NOTHING_FOUND)
            return
        }
        _state.update {
            it.copy(
                phase = AssistantPhase.RESULTS,
                // Said one after another, the cards add up until saved.
                drafts = it.drafts + drafts,
                question = null,
                reply = null,
                error = null,
                heard = heard
            )
        }
    }

    private fun fail(error: AssistantError) {
        _state.update {
            // With cards still waiting, a miss keeps them on screen and says so above them.
            if (it.drafts.isNotEmpty()) it.copy(phase = AssistantPhase.RESULTS, error = error)
            else it.copy(phase = AssistantPhase.ERROR, error = error)
        }
    }

    private fun settledPhase(s: AssistantUiState): AssistantPhase =
        if (s.drafts.isNotEmpty()) AssistantPhase.RESULTS else AssistantPhase.IDLE

    // ---- Cards -----------------------------------------------------------------------------

    fun update(key: String, draft: AssistantDraft) = _state.update { s ->
        s.copy(drafts = s.drafts.map { if (it.key == key) draft else it })
    }

    fun remove(key: String) = _state.update { s ->
        val left = s.drafts.filterNot { it.key == key }
        s.copy(drafts = left, phase = if (left.isEmpty() && s.phase == AssistantPhase.RESULTS) AssistantPhase.IDLE else s.phase)
    }

    fun clear() {
        job?.cancel()
        turns = emptyList()
        lastAudio = null
        lastText = null
        _state.update {
            it.copy(phase = AssistantPhase.IDLE, drafts = emptyList(), question = null, reply = null, error = null, heard = "")
        }
    }

    fun save() {
        val drafts = _state.value.drafts
        if (!_state.value.canSave) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val count = saver.saveAll(drafts)
            lastAudio = null
            lastText = null
            _state.update {
                it.copy(
                    saving = false,
                    phase = AssistantPhase.SAVED,
                    drafts = emptyList(),
                    savedCount = count,
                    reply = null,
                    error = null,
                    heard = ""
                )
            }
            // New parties and trucks are now in the books for the next request.
            refresh()
        }
    }

    private companion object {
        /** Under about half a second of audio is a mis-tap, not speech. */
        const val MIN_AUDIO_BYTES = 16_000
    }
}
