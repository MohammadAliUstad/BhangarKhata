package com.bhangarkhata.app.ui.assistant

import androidx.compose.animation.AnimatedContent
import com.bhangarkhata.app.ui.components.ButtonShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.asst_answer_hint
import bhangarkhata.shared.generated.resources.asst_clear
import bhangarkhata.shared.generated.resources.asst_error_not_heard
import bhangarkhata.shared.generated.resources.asst_error_nothing
import bhangarkhata.shared.generated.resources.asst_error_offline
import bhangarkhata.shared.generated.resources.asst_example_1
import bhangarkhata.shared.generated.resources.asst_example_2
import bhangarkhata.shared.generated.resources.asst_example_3
import bhangarkhata.shared.generated.resources.asst_example_4
import bhangarkhata.shared.generated.resources.asst_example_5
import bhangarkhata.shared.generated.resources.asst_fix_first
import bhangarkhata.shared.generated.resources.asst_idle_hint
import bhangarkhata.shared.generated.resources.asst_idle_title
import bhangarkhata.shared.generated.resources.asst_listening_hint
import bhangarkhata.shared.generated.resources.asst_name
import bhangarkhata.shared.generated.resources.asst_placeholder
import bhangarkhata.shared.generated.resources.asst_placeholder_answer
import bhangarkhata.shared.generated.resources.asst_placeholder_more
import bhangarkhata.shared.generated.resources.asst_results
import bhangarkhata.shared.generated.resources.asst_save_all
import bhangarkhata.shared.generated.resources.asst_saved
import bhangarkhata.shared.generated.resources.asst_saved_hint
import bhangarkhata.shared.generated.resources.asst_send
import bhangarkhata.shared.generated.resources.asst_talk
import bhangarkhata.shared.generated.resources.asst_thinking_1
import bhangarkhata.shared.generated.resources.asst_thinking_2
import bhangarkhata.shared.generated.resources.asst_thinking_3
import bhangarkhata.shared.generated.resources.asst_try_again
import bhangarkhata.shared.generated.resources.action_cancel
import bhangarkhata.shared.generated.resources.voice_heard
import bhangarkhata.shared.generated.resources.voice_listening
import bhangarkhata.shared.generated.resources.voice_mic_denied
import bhangarkhata.shared.generated.resources.voice_prompt
import com.bhangarkhata.app.ai.AssistantDraft
import com.bhangarkhata.app.platform.PlatformBackHandler
import com.bhangarkhata.app.platform.rememberAudioRecorder
import com.bhangarkhata.app.platform.rememberVoiceInput
import com.bhangarkhata.app.ui.components.currentLanguage
import com.bhangarkhata.app.ui.components.pressClickable
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** What the card's middle shows: the recorder's state first, then the assistant's. */
private enum class CardBody { IDLE, LISTENING, THINKING, RESULTS, ASKING, REPLY, SAVED, ERROR }

private val Examples = listOf(
    Res.string.asst_example_1, Res.string.asst_example_2, Res.string.asst_example_3,
    Res.string.asst_example_4, Res.string.asst_example_5
)
private val ThinkingLines = listOf(Res.string.asst_thinking_1, Res.string.asst_thinking_2, Res.string.asst_thinking_3)

/** Recordings stop on their own after a minute, as in Mynt. */
private const val MAX_RECORDING_MILLIS = 60_000L

/**
 * The yard's assistant, as a card over the bottom of the screen (Mynt's June card). It opens
 * listening: say everything that happened, tap ↑, check the cards, Save. It asks back when
 * something essential is missing, and you can type instead of talking.
 */
@Composable
fun AssistantOverlay(open: Boolean, onClose: () -> Unit) {
    val viewModel: AssistantViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val language = currentLanguage()
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current

    var micDenied by remember { mutableStateOf(false) }
    val recorder = rememberAudioRecorder(onDenied = { micDenied = true })
    val phoneVoice = rememberVoiceInput { text -> if (text != null) viewModel.onText(text, language) }
    val voicePrompt = stringResource(Res.string.voice_prompt)
    var typed by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<AssistantDraft?>(null) }

    val startTalking: () -> Unit = {
        micDenied = false
        keyboard?.hide()
        if (state.serverReady) recorder.start() else phoneVoice(state.voiceLanguage, voicePrompt)
    }
    val finishTalking: () -> Unit = {
        scope.launch {
            val pcm = recorder.stop()
            if (pcm == null) viewModel.onNothingHeard() else viewModel.onAudio(pcm, language)
        }
    }
    val cancelTalking: () -> Unit = { scope.launch { recorder.stop() } }
    val sendTyped: () -> Unit = {
        if (typed.isNotBlank()) {
            viewModel.onText(typed, language)
            typed = ""
            keyboard?.hide()
        }
    }

    // Opens listening, as June does, unless there are cards or a reply to read first.
    LaunchedEffect(open) {
        if (open) {
            viewModel.refresh()
            val phase = viewModel.state.value.phase
            if (viewModel.state.value.serverReady &&
                phase in setOf(AssistantPhase.IDLE, AssistantPhase.SAVED, AssistantPhase.ERROR)
            ) recorder.start()
        } else if (recorder.isRecording) {
            recorder.stop()
        }
    }
    // A question back: she listens for the answer straight away.
    LaunchedEffect(state.phase) {
        if (open && state.phase == AssistantPhase.ASKING && state.serverReady && !recorder.isRecording) recorder.start()
    }
    LaunchedEffect(recorder.isRecording) {
        if (recorder.isRecording) {
            delay(MAX_RECORDING_MILLIS)
            if (recorder.isRecording) finishTalking()
        }
    }

    PlatformBackHandler(enabled = open) { onClose() }

    val body = when {
        recorder.isRecording -> CardBody.LISTENING
        else -> when (state.phase) {
            AssistantPhase.IDLE -> CardBody.IDLE
            AssistantPhase.THINKING -> CardBody.THINKING
            AssistantPhase.RESULTS -> CardBody.RESULTS
            AssistantPhase.ASKING -> CardBody.ASKING
            AssistantPhase.REPLY -> CardBody.REPLY
            AssistantPhase.SAVED -> CardBody.SAVED
            AssistantPhase.ERROR -> CardBody.ERROR
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val maxCardHeight = maxHeight * 0.88f
        val scrim by animateFloatAsState(if (open) 0.42f else 0f, tween(260), label = "scrim")
        if (scrim > 0.01f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrim))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
            )
        }

        AnimatedVisibility(
            visible = open,
            enter = slideInVertically(tween(320)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(260)) { it } + fadeOut(tween(200)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val density = LocalDensity.current
            var swiped by remember { mutableFloatStateOf(0f) }
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 16.dp,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                    .heightIn(max = maxCardHeight)
                    // Taps on the card stay on it.
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    // A swipe down closes it.
                    .draggable(
                        orientation = Orientation.Vertical,
                        state = rememberDraggableState { swiped += it },
                        onDragStarted = { swiped = 0f },
                        onDragStopped = { velocity ->
                            if (swiped > with(density) { 80.dp.toPx() } || velocity > with(density) { 900.dp.toPx() }) onClose()
                            swiped = 0f
                        }
                    )
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 10.dp, bottom = 14.dp).animateContentSize()
                ) {
                    // Handle, name, and the corner buttons.
                    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                        Box(
                            Modifier
                                .align(Alignment.TopCenter)
                                .size(width = 36.dp, height = 4.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        )
                        if (state.drafts.isNotEmpty() && body != CardBody.THINKING) {
                            IconButton(onClick = viewModel::clear, modifier = Modifier.align(Alignment.TopStart)) {
                                Icon(Icons.Filled.DeleteSweep, stringResource(Res.string.asst_clear))
                            }
                        }
                        IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd)) {
                            Icon(Icons.Filled.Close, stringResource(Res.string.action_cancel))
                        }
                    }

                    AssistantOrb(
                        mode = when (body) {
                            CardBody.LISTENING -> OrbMode.LISTENING
                            CardBody.THINKING -> OrbMode.THINKING
                            else -> OrbMode.IDLE
                        },
                        level = recorder.level,
                        modifier = Modifier
                            .size(if (body == CardBody.RESULTS) 64.dp else 96.dp)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                when {
                                    recorder.isRecording -> finishTalking()
                                    body != CardBody.THINKING -> startTalking()
                                }
                            }
                    )
                    Spacer(Modifier.height(8.dp))

                    AnimatedContent(
                        targetState = body,
                        transitionSpec = { fadeIn(tween(220, delayMillis = 60)) togetherWith fadeOut(tween(120)) },
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier.weight(1f, fill = false).fillMaxWidth(),
                        label = "assistantBody"
                    ) { shown ->
                        Middle(
                            body = shown,
                            state = state,
                            micDenied = micDenied,
                            onEdit = { editing = it },
                            onRemove = { viewModel.remove(it.key) },
                            onSave = viewModel::save,
                            onClear = viewModel::clear,
                            onRetry = viewModel::retry,
                            onAnswer = { option ->
                                if (recorder.isRecording) cancelTalking()
                                viewModel.onText(option, language)
                            }
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    InputBar(
                        text = typed,
                        onTextChange = {
                            typed = it
                            if (it.isNotBlank() && recorder.isRecording) cancelTalking()
                        },
                        placeholder = stringResource(
                            when (body) {
                                CardBody.LISTENING -> Res.string.voice_listening
                                CardBody.ASKING -> Res.string.asst_placeholder_answer
                                CardBody.RESULTS -> Res.string.asst_placeholder_more
                                else -> Res.string.asst_placeholder
                            }
                        ),
                        recording = recorder.isRecording,
                        thinking = body == CardBody.THINKING,
                        onMic = startTalking,
                        onCancelListening = cancelTalking,
                        onFinishListening = finishTalking,
                        onSend = sendTyped,
                        onStop = viewModel::stop
                    )
                }
            }
        }
    }

    editing?.let { draft ->
        DraftEditSheet(
            draft = draft,
            categories = state.categories,
            parties = state.parties,
            trucks = state.openTrucks,
            onDismiss = { editing = null },
            onSave = {
                viewModel.update(draft.key, it)
                editing = null
            }
        )
    }
}

@Composable
private fun Middle(
    body: CardBody,
    state: AssistantUiState,
    micDenied: Boolean,
    onEdit: (AssistantDraft) -> Unit,
    onRemove: (AssistantDraft) -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit,
    onRetry: () -> Unit,
    onAnswer: (String) -> Unit
) {
    when (body) {
        CardBody.IDLE -> Centered {
            Title(stringResource(Res.string.asst_idle_title))
            Hint(stringResource(if (micDenied) Res.string.voice_mic_denied else Res.string.asst_idle_hint))
        }
        CardBody.LISTENING -> Centered {
            Title(stringResource(Res.string.voice_listening))
            Spacer(Modifier.height(10.dp))
            RollingText(Examples, periodMillis = 2800, italic = true)
            Hint(stringResource(Res.string.asst_listening_hint))
        }
        CardBody.THINKING -> Centered {
            RollingText(ThinkingLines, periodMillis = 1600, italic = false)
        }
        CardBody.RESULTS -> Scrolling {
            state.error?.let { Note(errorText(it), MaterialTheme.colorScheme.error) }
            state.reply?.let { Note(it, MaterialTheme.colorScheme.onSurface) }
            Text(
                stringResource(Res.string.asst_results, state.drafts.size),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            DraftList(state.drafts, state.categories, state.openTrucks, onEdit, onRemove)
            if (state.heard.isNotBlank()) {
                Text(
                    stringResource(Res.string.voice_heard, state.heard),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            if (!state.canSave && state.drafts.isNotEmpty() && !state.saving) {
                Text(
                    stringResource(Res.string.asst_fix_first),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                FilledTonalButton(shape = ButtonShape, onClick = onClear, modifier = Modifier.weight(1f).height(52.dp)) {
                    Text(stringResource(Res.string.asst_clear), maxLines = 1)
                }
                Button(shape = ButtonShape, 
                    onClick = onSave,
                    enabled = state.canSave,
                    modifier = Modifier.weight(1.5f).height(52.dp)
                ) {
                    Icon(Icons.Filled.Check, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(Res.string.asst_save_all, state.drafts.size),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
        CardBody.ASKING -> Scrolling {
            state.question?.let { q ->
                Text(q.text, style = MaterialTheme.typography.titleMedium)
                if (q.options.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        q.options.forEach { option ->
                            SuggestionChip(onClick = { onAnswer(option) }, label = { Text(option) })
                        }
                    }
                }
                Text(
                    stringResource(Res.string.asst_answer_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
        CardBody.REPLY -> Scrolling {
            Text(state.reply.orEmpty(), style = MaterialTheme.typography.bodyLarge)
        }
        CardBody.SAVED -> Centered {
            Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
            Spacer(Modifier.height(6.dp))
            Title(stringResource(Res.string.asst_saved, state.savedCount))
            Hint(stringResource(Res.string.asst_saved_hint))
        }
        CardBody.ERROR -> Centered {
            Title(state.error?.let { errorText(it) } ?: stringResource(Res.string.asst_error_nothing))
            if (state.heard.isNotBlank()) Hint(stringResource(Res.string.voice_heard, state.heard))
            Spacer(Modifier.height(10.dp))
            FilledTonalButton(onClick = onRetry, shape = CircleShape) {
                Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(Res.string.asst_try_again))
            }
        }
    }
}

@Composable
private fun errorText(error: AssistantError): String = stringResource(
    when (error) {
        AssistantError.OFFLINE -> Res.string.asst_error_offline
        AssistantError.NOT_HEARD -> Res.string.asst_error_not_heard
        AssistantError.NOTHING_FOUND -> Res.string.asst_error_nothing
    }
)

/** Lines that roll over one another, so a wait never looks stuck. */
@Composable
private fun RollingText(lines: List<StringResource>, periodMillis: Long, italic: Boolean) {
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(lines) {
        while (true) {
            delay(periodMillis)
            index = (index + 1) % lines.size
        }
    }
    AnimatedContent(
        targetState = index,
        transitionSpec = {
            (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut())
        },
        label = "rolling"
    ) { i ->
        Text(
            stringResource(lines[i]),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontStyle = if (italic) androidx.compose.ui.text.font.FontStyle.Italic else null
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth().heightIn(min = 130.dp).padding(horizontal = 24.dp)
    ) { content() }
}

@Composable
private fun Scrolling(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) { content() }
}

@Composable
private fun Title(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
        textAlign = TextAlign.Center
    )
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 6.dp)
    )
}

@Composable
private fun Note(text: String, color: Color) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color, modifier = Modifier.padding(bottom = 8.dp))
}

/**
 * The message box with the mic in it, as on June's card: the mic with nothing typed, ✕ and ↑
 * while listening, send once there's text, stop while thinking.
 */
@Composable
private fun InputBar(
    text: String,
    onTextChange: (String) -> Unit,
    placeholder: String,
    recording: Boolean,
    thinking: Boolean,
    onMic: () -> Unit,
    onCancelListening: () -> Unit,
    onFinishListening: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
    ) {
        TextField(
            value = text,
            onValueChange = onTextChange,
            enabled = !thinking,
            placeholder = { Text(placeholder, maxLines = 1) },
            shape = RoundedCornerShape(28.dp),
            maxLines = 4,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent
            ),
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        when {
            recording -> {
                IconButton(onClick = onCancelListening) {
                    Icon(Icons.Filled.Close, stringResource(Res.string.action_cancel))
                }
                FilledIconButton(onClick = onFinishListening, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Filled.ArrowUpward, stringResource(Res.string.asst_send))
                }
            }
            thinking -> FilledTonalIconButton(onClick = onStop, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Filled.Stop, stringResource(Res.string.action_cancel))
            }
            text.isNotBlank() -> FilledIconButton(onClick = onSend, modifier = Modifier.size(52.dp)) {
                Icon(Icons.AutoMirrored.Filled.Send, stringResource(Res.string.asst_send))
            }
            else -> FilledIconButton(onClick = onMic, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Filled.Mic, stringResource(Res.string.asst_talk))
            }
        }
    }
}

/** The assistant's button on the main screen: a small orb that opens the card. */
@Composable
fun AssistantButton(onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 68.dp) {
    val name = stringResource(Res.string.asst_name)
    Surface(
        shape = CircleShape,
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .size(size)
            .pressClickable(CircleShape, pressedScale = 0.9f, onClickLabel = name, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            AssistantOrb(mode = OrbMode.IDLE, level = 0f, modifier = Modifier.size(size - 8.dp))
            Icon(Icons.Filled.Mic, name, tint = Color.White, modifier = Modifier.size(size * 0.38f))
        }
    }
}
