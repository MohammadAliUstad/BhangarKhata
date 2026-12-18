package com.bhangarkhata.app.ui.slip

import androidx.compose.foundation.layout.Arrangement
import com.bhangarkhata.app.ui.components.ButtonShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.action_edit
import bhangarkhata.shared.generated.resources.action_next_slip
import bhangarkhata.shared.generated.resources.action_share
import bhangarkhata.shared.generated.resources.action_whatsapp
import bhangarkhata.shared.generated.resources.delete_slip_message
import bhangarkhata.shared.generated.resources.delete_slip_title
import bhangarkhata.shared.generated.resources.detail_purchase_title
import bhangarkhata.shared.generated.resources.detail_sale_title
import bhangarkhata.shared.generated.resources.detail_voice_entry
import bhangarkhata.shared.generated.resources.receipt_balance
import bhangarkhata.shared.generated.resources.receipt_make_picture
import bhangarkhata.shared.generated.resources.receipt_paid
import bhangarkhata.shared.generated.resources.receipt_party
import bhangarkhata.shared.generated.resources.receipt_purchase_title
import bhangarkhata.shared.generated.resources.receipt_received
import bhangarkhata.shared.generated.resources.receipt_sale_title
import bhangarkhata.shared.generated.resources.receipt_thanks
import bhangarkhata.shared.generated.resources.receipt_total
import bhangarkhata.shared.generated.resources.slip_balance
import bhangarkhata.shared.generated.resources.slip_paid_now
import bhangarkhata.shared.generated.resources.slip_received_now
import bhangarkhata.shared.generated.resources.slip_total
import com.bhangarkhata.app.ai.VoiceMode
import com.bhangarkhata.app.core.formatDayTime
import com.bhangarkhata.app.core.formatKg
import com.bhangarkhata.app.core.formatKgNumber
import com.bhangarkhata.app.core.formatRate
import com.bhangarkhata.app.core.formatRupees
import com.bhangarkhata.app.domain.PaymentMode
import com.bhangarkhata.app.domain.displayName
import com.bhangarkhata.app.platform.rememberShareActions
import com.bhangarkhata.app.ui.components.AppTopBar
import com.bhangarkhata.app.ui.components.RoundIconButton
import com.bhangarkhata.app.ui.components.ConfirmDeleteDialog
import com.bhangarkhata.app.ui.components.SectionCard
import com.bhangarkhata.app.ui.components.ValueRow
import com.bhangarkhata.app.ui.components.currentLanguage
import com.bhangarkhata.app.ui.components.paymentModeLabel
import com.bhangarkhata.app.ui.theme.BrandColors
import com.bhangarkhata.app.ui.theme.Space
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun SlipDetailScreen(
    mode: VoiceMode,
    slipId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onNextSlip: () -> Unit,
    onReceipt: () -> Unit
) {
    val viewModel: SlipDetailViewModel = koinViewModel(key = "slip-detail-$mode-$slipId") { parametersOf(mode, slipId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val share = rememberShareActions()
    val language = currentLanguage()
    var confirmDelete by remember { mutableStateOf(false) }
    val slip = state.slip

    val title = slip?.let {
        stringResource(if (mode == VoiceMode.BUY) Res.string.detail_purchase_title else Res.string.detail_sale_title, it.slipNo.toString())
    }.orEmpty()

    val receipt = slip?.let { s ->
        val modeLabel = paymentModeLabel(PaymentMode.of(s.mode))
        val lines = s.lines.joinToString("\n") { l ->
            val name = state.categories[l.categoryId]?.displayName(language) ?: l.categoryId
            val weight = if (l.deductionKg > 0) {
                "${formatKgNumber(l.grossKg)} − ${formatKgNumber(l.deductionKg)} = ${formatKg(l.netKg)}"
            } else formatKg(l.netKg)
            "$name: $weight × ${formatRate(l.ratePaise)} = ${formatRupees(l.amountPaise)}"
        }
        buildString {
            if (state.settings.businessName.isNotBlank()) appendLine("*${state.settings.businessName}*")
            appendLine(
                stringResource(
                    if (mode == VoiceMode.BUY) Res.string.receipt_purchase_title else Res.string.receipt_sale_title,
                    s.slipNo.toString()
                ) + " · " + formatDayTime(s.createdAt)
            )
            appendLine(stringResource(Res.string.receipt_party, s.partyName))
            appendLine("------------------------")
            appendLine(lines)
            appendLine("------------------------")
            appendLine(stringResource(Res.string.receipt_total, formatKg(s.lines.sumOf { it.netKg }), formatRupees(s.totalPaise)))
            appendLine(
                stringResource(
                    if (mode == VoiceMode.BUY) Res.string.receipt_paid else Res.string.receipt_received,
                    modeLabel,
                    formatRupees(s.paidNowPaise)
                )
            )
            val due = s.totalPaise - s.paidNowPaise
            if (due != 0L) appendLine(stringResource(Res.string.receipt_balance, formatRupees(due)))
            if (s.notes.isNotBlank()) appendLine(s.notes)
            append(stringResource(Res.string.receipt_thanks))
            if (state.settings.businessPhone.isNotBlank()) append(" · ${state.settings.businessPhone}")
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = title,
                subtitle = slip?.let { formatDayTime(it.createdAt) },
                onBack = onBack,
                actions = {
                    RoundIconButton(Icons.Filled.Edit, stringResource(Res.string.action_edit), onEdit)
                    Spacer(Modifier.width(Space.s))
                    RoundIconButton(
                        Icons.Filled.Delete, null, { confirmDelete = true },
                        Modifier,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            )
        }
    ) { padding ->
        if (slip == null) return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.m)
        ) {
            SectionCard(title = slip.partyName) {
                if (slip.source == "VOICE") {
                    Text(
                        stringResource(Res.string.detail_voice_entry),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                slip.lines.forEach { l ->
                    val name = state.categories[l.categoryId]?.displayName(language) ?: l.categoryId
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.titleSmall)
                            val weight = if (l.deductionKg > 0) {
                                "${formatKgNumber(l.grossKg)} − ${formatKgNumber(l.deductionKg)} = ${formatKg(l.netKg)}"
                            } else formatKg(l.netKg)
                            Text(
                                "$weight × ${formatRate(l.ratePaise)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(formatRupees(l.amountPaise), style = MaterialTheme.typography.titleSmall)
                    }
                }
                HorizontalDivider()
                ValueRow(stringResource(Res.string.slip_total), formatRupees(slip.totalPaise), bold = true)
                ValueRow(
                    stringResource(if (mode == VoiceMode.BUY) Res.string.slip_paid_now else Res.string.slip_received_now) +
                        " · " + paymentModeLabel(PaymentMode.of(slip.mode)),
                    formatRupees(slip.paidNowPaise)
                )
                val due = slip.totalPaise - slip.paidNowPaise
                if (due != 0L) {
                    ValueRow(stringResource(Res.string.slip_balance), formatRupees(due), valueColor = BrandColors.Warning)
                }
                if (slip.notes.isNotBlank()) {
                    Text(slip.notes, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Button(shape = ButtonShape, 
                onClick = { receipt?.let { share.whatsApp(state.party?.phone, it) } },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandColors.WhatsApp, contentColor = Color.White)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, null)
                Spacer(Modifier.width(Space.s))
                Text(stringResource(Res.string.action_whatsapp))
            }
            OutlinedButton(shape = ButtonShape, onClick = onReceipt, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Icons.Filled.Receipt, null)
                Spacer(Modifier.width(Space.s))
                Text(stringResource(Res.string.receipt_make_picture))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                OutlinedButton(shape = ButtonShape, onClick = { receipt?.let(share::share) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Share, null)
                    Spacer(Modifier.width(Space.s))
                    Text(stringResource(Res.string.action_share))
                }
                OutlinedButton(shape = ButtonShape, onClick = onNextSlip, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Add, null)
                    Spacer(Modifier.width(Space.s))
                    Text(stringResource(Res.string.action_next_slip))
                }
            }
        }
    }

    if (confirmDelete) {
        ConfirmDeleteDialog(
            title = stringResource(Res.string.delete_slip_title),
            message = stringResource(Res.string.delete_slip_message),
            onConfirm = { viewModel.delete(onBack) },
            onDismiss = { confirmDelete = false }
        )
    }
}
