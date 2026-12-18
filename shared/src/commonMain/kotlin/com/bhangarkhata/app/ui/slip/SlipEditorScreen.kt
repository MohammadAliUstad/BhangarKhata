package com.bhangarkhata.app.ui.slip

import androidx.compose.animation.core.RepeatMode
import com.bhangarkhata.app.ui.components.ButtonShape
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.graphics.graphicsLayer
import com.bhangarkhata.app.ui.components.IconBadge
import com.bhangarkhata.app.ui.components.InitialsAvatar
import com.bhangarkhata.app.ui.components.Pill
import com.bhangarkhata.app.ui.components.RollingText
import com.bhangarkhata.app.ui.components.pressClickable
import com.bhangarkhata.app.ui.components.pressScale
import com.bhangarkhata.app.ui.theme.Radius
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.action_remove
import bhangarkhata.shared.generated.resources.action_save
import bhangarkhata.shared.generated.resources.line_amount
import bhangarkhata.shared.generated.resources.line_deduction
import bhangarkhata.shared.generated.resources.line_from_voice
import bhangarkhata.shared.generated.resources.line_gross
import bhangarkhata.shared.generated.resources.line_rate
import bhangarkhata.shared.generated.resources.line_today_rate
import bhangarkhata.shared.generated.resources.slip_add_grade
import bhangarkhata.shared.generated.resources.slip_balance_due
import bhangarkhata.shared.generated.resources.slip_buyer
import bhangarkhata.shared.generated.resources.slip_choose_buyer
import bhangarkhata.shared.generated.resources.slip_choose_seller
import bhangarkhata.shared.generated.resources.slip_edit_purchase
import bhangarkhata.shared.generated.resources.slip_edit_sale
import bhangarkhata.shared.generated.resources.slip_fix_errors
import bhangarkhata.shared.generated.resources.slip_new_purchase
import bhangarkhata.shared.generated.resources.slip_new_sale
import bhangarkhata.shared.generated.resources.slip_notes
import bhangarkhata.shared.generated.resources.slip_paid_now
import bhangarkhata.shared.generated.resources.slip_pay_full
import bhangarkhata.shared.generated.resources.slip_received_now
import bhangarkhata.shared.generated.resources.slip_seller
import bhangarkhata.shared.generated.resources.slip_total
import bhangarkhata.shared.generated.resources.slip_total_kg
import bhangarkhata.shared.generated.resources.unit_kg
import bhangarkhata.shared.generated.resources.voice_engine_ai
import bhangarkhata.shared.generated.resources.voice_engine_local
import bhangarkhata.shared.generated.resources.voice_heard
import bhangarkhata.shared.generated.resources.voice_hint_buy
import bhangarkhata.shared.generated.resources.voice_hint_sell
import bhangarkhata.shared.generated.resources.voice_nothing_found
import bhangarkhata.shared.generated.resources.voice_prompt
import bhangarkhata.shared.generated.resources.voice_speak
import bhangarkhata.shared.generated.resources.voice_working
import bhangarkhata.shared.generated.resources.voice_listening
import bhangarkhata.shared.generated.resources.voice_mic_denied
import bhangarkhata.shared.generated.resources.voice_offline_fallback
import bhangarkhata.shared.generated.resources.voice_tap_to_finish
import com.bhangarkhata.app.ai.VoiceMode
import com.bhangarkhata.app.core.formatKg
import com.bhangarkhata.app.core.formatRate
import com.bhangarkhata.app.core.formatRupees
import com.bhangarkhata.app.domain.PartyType
import com.bhangarkhata.app.domain.PaymentMode
import com.bhangarkhata.app.domain.displayName
import com.bhangarkhata.app.platform.rememberAudioRecorder
import com.bhangarkhata.app.platform.rememberShareActions
import com.bhangarkhata.app.platform.rememberVoiceInput
import com.bhangarkhata.app.ui.components.AppTopBar
import com.bhangarkhata.app.ui.components.NumberField
import com.bhangarkhata.app.ui.components.PartyPickerSheet
import com.bhangarkhata.app.ui.components.PaymentModeChips
import com.bhangarkhata.app.ui.components.SectionCard
import com.bhangarkhata.app.ui.components.TextInput
import com.bhangarkhata.app.ui.components.ValueRow
import com.bhangarkhata.app.ui.components.currentLanguage
import com.bhangarkhata.app.ui.theme.BrandColors
import com.bhangarkhata.app.ui.theme.Space
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun SlipEditorScreen(
    mode: VoiceMode,
    slipId: String?,
    startWithVoice: Boolean,
    onBack: () -> Unit,
    onSaved: (String) -> Unit
) {
    val viewModel: SlipEditorViewModel = koinViewModel(key = "slip-$mode-$slipId") { parametersOf(mode, slipId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = currentLanguage()
    var showPartyPicker by remember { mutableStateOf(false) }

    val voicePrompt = stringResource(Res.string.voice_prompt)
    val micDenied = stringResource(Res.string.voice_mic_denied)
    val offlineText = stringResource(Res.string.voice_offline_fallback)
    val share = rememberShareActions()
    val scope = rememberCoroutineScope()
    val listen = rememberVoiceInput { viewModel.onTranscript(it) }
    val recorder = rememberAudioRecorder(onDenied = { share.toast(micDenied) })

    // With the AI server: record here, Soniox hears it. Without: the phone's own voice typing.
    val onSpeak: () -> Unit = {
        when {
            recorder.isRecording -> scope.launch { recorder.stop()?.let(viewModel::onAudio) }
            state.serverVoice -> recorder.start()
            else -> listen(state.voiceLanguage, voicePrompt)
        }
    }

    // A forgotten recording stops itself after a minute.
    LaunchedEffect(recorder.isRecording) {
        if (recorder.isRecording) {
            delay(60_000)
            recorder.stop()?.let(viewModel::onAudio)
        }
    }

    var voiceStarted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(startWithVoice, state.form.loaded) {
        // Wait one frame of settings so serverVoice is known before choosing how to listen.
        if (startWithVoice && !voiceStarted && state.form.loaded) {
            delay(300)
            voiceStarted = true
            onSpeak()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SlipEvent.UsePhoneVoice -> {
                    share.toast(offlineText)
                    listen(state.voiceLanguage, voicePrompt)
                }
                is SlipEvent.Saved -> onSaved(event.id)
            }
        }
    }

    val title = stringResource(
        when {
            mode == VoiceMode.BUY && state.isNew -> Res.string.slip_new_purchase
            mode == VoiceMode.BUY -> Res.string.slip_edit_purchase
            state.isNew -> Res.string.slip_new_sale
            else -> Res.string.slip_edit_sale
        }
    )

    Scaffold(
        topBar = { AppTopBar(title = title, onBack = onBack) },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = Radius.l, topEnd = Radius.l),
                shadowElevation = 12.dp
            ) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(Space.l)) {
                    if (state.form.showErrors && !state.canSave) {
                        Text(
                            stringResource(Res.string.slip_fix_errors),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = Space.s)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            RollingText(
                                formatRupees(state.totalPaise),
                                style = MaterialTheme.typography.headlineSmall,
                                value = state.totalPaise.toDouble()
                            )
                            Text(
                                formatKg(state.totalKg),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val saveSource = remember { MutableInteractionSource() }
                        Button(shape = ButtonShape, 
                            onClick = viewModel::save,
                            enabled = !state.form.saving,
                            interactionSource = saveSource,
                            contentPadding = PaddingValues(horizontal = Space.xl),
                            modifier = Modifier.height(52.dp).pressScale(saveSource)
                        ) {
                            Icon(Icons.Filled.Check, null, Modifier.size(20.dp))
                            Spacer(Modifier.width(Space.s))
                            Text(stringResource(Res.string.action_save), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.m)
        ) {
            item {
                VoiceCard(
                    mode = mode,
                    busy = state.form.voiceBusy,
                    recording = recorder.isRecording,
                    transcript = state.form.lastTranscript,
                    engine = state.form.voiceEngine,
                    foundNothing = state.form.voiceFoundNothing,
                    onSpeak = onSpeak,
                    onDismiss = viewModel::dismissVoiceNotice
                )
            }

            item {
                val label = stringResource(if (mode == VoiceMode.BUY) Res.string.slip_seller else Res.string.slip_buyer)
                val placeholder = stringResource(if (mode == VoiceMode.BUY) Res.string.slip_choose_seller else Res.string.slip_choose_buyer)
                val missing = state.form.showErrors && state.form.partyName.isBlank()
                SectionCard(title = label) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .pressClickable(RoundedCornerShape(Radius.s)) { showPartyPicker = true }
                            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(Radius.s))
                            .padding(Space.m),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.form.partyName.isBlank()) {
                            IconBadge(Icons.Filled.Person, MaterialTheme.colorScheme.primary, size = 40.dp)
                        } else {
                            InitialsAvatar(state.form.partyName, size = 40.dp)
                        }
                        Spacer(Modifier.width(Space.m))
                        Text(
                            state.form.partyName.ifBlank { placeholder },
                            style = MaterialTheme.typography.titleMedium,
                            color = when {
                                missing -> MaterialTheme.colorScheme.error
                                state.form.partyName.isBlank() -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }

            items(state.lines, key = { it.line.key }) { view ->
                LineCard(
                    modifier = Modifier.animateItem(),
                    view = view,
                    language = language,
                    showErrors = state.form.showErrors,
                    onGross = { text -> viewModel.updateLine(view.line.key) { it.copy(grossKgText = text) } },
                    onDeduction = { text -> viewModel.updateLine(view.line.key) { it.copy(deductionKgText = text) } },
                    onRate = { text -> viewModel.updateLine(view.line.key) { it.copy(rateText = text) } },
                    onRemove = { viewModel.removeLine(view.line.key) }
                )
            }

            item {
                SectionCard(title = stringResource(Res.string.slip_add_grade)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        state.categories.forEach { category ->
                            Row(
                                Modifier
                                    .padding(bottom = Space.s)
                                    .pressClickable(CircleShape, pressedScale = 0.92f) { viewModel.addLine(category.id) }
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f), CircleShape)
                                    .padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Add, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(category.displayName(language), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            item {
                SectionCard {
                    ValueRow(stringResource(Res.string.slip_total_kg), formatKg(state.totalKg))
                    ValueRow(stringResource(Res.string.slip_total), formatRupees(state.totalPaise), bold = true)
                    Spacer(Modifier.height(Space.s))
                    PaymentModeChips(selected = state.form.mode, onSelect = viewModel::setMode)
                    if (state.form.mode != PaymentMode.CREDIT) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            NumberField(
                                value = if (state.form.paidFollowsTotal) "" else state.form.paidText,
                                onValueChange = viewModel::setPaid,
                                label = stringResource(if (mode == VoiceMode.BUY) Res.string.slip_paid_now else Res.string.slip_received_now) +
                                    if (state.form.paidFollowsTotal) " · ${formatRupees(state.totalPaise)}" else "",
                                suffix = "₹",
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(Space.s))
                            TextButton(onClick = viewModel::payFull) { Text(stringResource(Res.string.slip_pay_full)) }
                        }
                    }
                    val due = state.totalPaise - state.paidPaise
                    if (due != 0L) {
                        Text(
                            stringResource(Res.string.slip_balance_due, formatRupees(due)),
                            color = BrandColors.Warning,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            item {
                TextInput(
                    value = state.form.notes,
                    onValueChange = viewModel::setNotes,
                    label = stringResource(Res.string.slip_notes),
                    singleLine = false
                )
            }
        }
    }

    if (showPartyPicker) {
        PartyPickerSheet(
            parties = state.parties,
            preferredTypes = if (mode == VoiceMode.BUY) setOf(PartyType.SELLER, PartyType.MERCHANT) else setOf(PartyType.BUYER),
            allowWalkIn = true,
            onPick = { viewModel.pickParty(it); showPartyPicker = false },
            onWalkIn = { viewModel.walkIn(it); showPartyPicker = false },
            onCreate = { viewModel.createParty(it); showPartyPicker = false },
            onDismiss = { showPartyPicker = false }
        )
    }
}

@Composable
private fun VoiceCard(
    mode: VoiceMode,
    busy: Boolean,
    recording: Boolean,
    transcript: String?,
    engine: String?,
    foundNothing: Boolean,
    onSpeak: () -> Unit,
    onDismiss: () -> Unit
) {
    SectionCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(if (recording) Res.string.voice_listening else Res.string.voice_speak),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    stringResource(
                        when {
                            recording -> Res.string.voice_tap_to_finish
                            mode == VoiceMode.BUY -> Res.string.voice_hint_buy
                            else -> Res.string.voice_hint_sell
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.width(Space.m))
            if (busy) {
                CircularProgressIndicator(Modifier.size(48.dp))
            } else {
                val pulse = rememberInfiniteTransition(label = "recPulse")
                val ring by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(1200), RepeatMode.Restart), label = "recRing")
                Box(contentAlignment = Alignment.Center) {
                if (recording) {
                    Box(
                        Modifier
                            .size(64.dp)
                            .graphicsLayer {
                                val sc = 1f + 0.45f * ring
                                scaleX = sc
                                scaleY = sc
                                alpha = (1f - ring) * 0.6f
                            }
                            .background(MaterialTheme.colorScheme.error, CircleShape)
                    )
                }
                val micSource = remember { MutableInteractionSource() }
                FilledTonalButton(shape = ButtonShape, 
                    onClick = onSpeak,
                    interactionSource = micSource,
                    modifier = Modifier.size(64.dp).pressScale(micSource, 0.9f),
                    contentPadding = PaddingValues(0.dp),
                    colors = if (recording) {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    } else {
                        ButtonDefaults.filledTonalButtonColors()
                    }
                ) {
                    Icon(
                        if (recording) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = stringResource(if (recording) Res.string.voice_listening else Res.string.voice_speak),
                        modifier = Modifier.size(32.dp)
                    )
                }
                }
            }
        }
        if (busy) {
            Text(stringResource(Res.string.voice_working), style = MaterialTheme.typography.bodySmall)
        }
        if (transcript != null && !busy) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(Res.string.voice_heard, transcript),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (engine != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.AutoAwesome, null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(Space.xs))
                            Text(
                                stringResource(if (engine == "ai") Res.string.voice_engine_ai else Res.string.voice_engine_local),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (foundNothing) {
                        Text(
                            stringResource(Res.string.voice_nothing_found),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, null) }
            }
        }
    }
}

@Composable
private fun LineCard(
    modifier: Modifier = Modifier,
    view: SlipLineView,
    language: String,
    showErrors: Boolean,
    onGross: (String) -> Unit,
    onDeduction: (String) -> Unit,
    onRate: (String) -> Unit,
    onRemove: () -> Unit
) {
    val kg = stringResource(Res.string.unit_kg)
    SectionCard(
        modifier = modifier,
        title = view.category?.displayName(language) ?: view.line.categoryId,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (view.line.fromVoice) {
                    Pill(stringResource(Res.string.line_from_voice), MaterialTheme.colorScheme.primary, icon = Icons.Filled.Mic)
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(Res.string.action_remove))
                }
            }
        }
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            NumberField(
                value = view.line.grossKgText,
                onValueChange = onGross,
                label = stringResource(Res.string.line_gross),
                suffix = kg,
                isError = showErrors && view.line.grossKgText.isBlank(),
                modifier = Modifier.weight(1f)
            )
            NumberField(
                value = view.line.deductionKgText,
                onValueChange = onDeduction,
                label = stringResource(Res.string.line_deduction),
                suffix = kg,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
            NumberField(
                value = view.line.rateText,
                onValueChange = onRate,
                label = stringResource(Res.string.line_rate),
                suffix = "₹/$kg",
                isError = showErrors && view.ratePaise <= 0,
                modifier = Modifier.weight(1f)
            )
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text(
                    stringResource(Res.string.line_amount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                RollingText(
                    formatRupees(view.amountPaise),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    value = view.amountPaise.toDouble()
                )
                Text(
                    formatKg(view.netKg),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (view.todayRatePaise > 0 && view.todayRatePaise != view.ratePaise) {
            Text(
                stringResource(Res.string.line_today_rate, formatRate(view.todayRatePaise)),
                style = MaterialTheme.typography.bodySmall,
                color = BrandColors.Warning
            )
        }
    }
}
