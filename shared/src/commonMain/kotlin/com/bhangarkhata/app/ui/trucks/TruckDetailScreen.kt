package com.bhangarkhata.app.ui.trucks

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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import bhangarkhata.shared.generated.resources.action_cancel
import bhangarkhata.shared.generated.resources.action_save
import bhangarkhata.shared.generated.resources.delete_payment_message
import bhangarkhata.shared.generated.resources.delete_payment_title
import bhangarkhata.shared.generated.resources.delete_truck_message
import bhangarkhata.shared.generated.resources.delete_truck_title
import bhangarkhata.shared.generated.resources.truck_add_receipt
import bhangarkhata.shared.generated.resources.truck_apply_tds
import bhangarkhata.shared.generated.resources.truck_deduction_pct
import bhangarkhata.shared.generated.resources.truck_enter_weighing
import bhangarkhata.shared.generated.resources.truck_freight
import bhangarkhata.shared.generated.resources.truck_gst
import bhangarkhata.shared.generated.resources.truck_gst_bill
import bhangarkhata.shared.generated.resources.truck_load
import bhangarkhata.shared.generated.resources.truck_mill_deduction
import bhangarkhata.shared.generated.resources.truck_mill_gross
import bhangarkhata.shared.generated.resources.truck_mill_rate
import bhangarkhata.shared.generated.resources.truck_net_per_kg
import bhangarkhata.shared.generated.resources.truck_net_weight
import bhangarkhata.shared.generated.resources.truck_other_cost
import bhangarkhata.shared.generated.resources.truck_pending
import bhangarkhata.shared.generated.resources.truck_profit
import bhangarkhata.shared.generated.resources.truck_receivable
import bhangarkhata.shared.generated.resources.truck_received
import bhangarkhata.shared.generated.resources.truck_result
import bhangarkhata.shared.generated.resources.truck_scrap_cost
import bhangarkhata.shared.generated.resources.truck_share_summary
import bhangarkhata.shared.generated.resources.truck_taxable
import bhangarkhata.shared.generated.resources.truck_tds
import bhangarkhata.shared.generated.resources.truck_title
import bhangarkhata.shared.generated.resources.truck_weigh_title
import bhangarkhata.shared.generated.resources.truck_weight_loss
import bhangarkhata.shared.generated.resources.truck_yard_weight
import bhangarkhata.shared.generated.resources.unit_kg
import com.bhangarkhata.app.core.formatDay
import com.bhangarkhata.app.core.formatKg
import com.bhangarkhata.app.core.formatKgNumber
import com.bhangarkhata.app.core.formatPercent
import com.bhangarkhata.app.core.formatRate
import com.bhangarkhata.app.core.formatRupees
import com.bhangarkhata.app.core.paiseToInput
import com.bhangarkhata.app.core.parseKg
import com.bhangarkhata.app.core.parseRupeesToPaise
import com.bhangarkhata.app.data.MillWeighing
import com.bhangarkhata.app.domain.PaymentMode
import com.bhangarkhata.app.domain.TruckStatus
import com.bhangarkhata.app.domain.displayName
import com.bhangarkhata.app.platform.rememberShareActions
import com.bhangarkhata.app.ui.components.AppTopBar
import com.bhangarkhata.app.ui.components.RoundIconButton
import com.bhangarkhata.app.ui.components.ConfirmDeleteDialog
import com.bhangarkhata.app.ui.components.NumberField
import com.bhangarkhata.app.ui.components.SectionCard
import com.bhangarkhata.app.ui.components.ValueRow
import com.bhangarkhata.app.ui.components.currentLanguage
import com.bhangarkhata.app.ui.components.paymentModeLabel
import com.bhangarkhata.app.ui.components.truckStatusLabel
import com.bhangarkhata.app.ui.parties.AmountDialog
import com.bhangarkhata.app.ui.theme.BrandColors
import com.bhangarkhata.app.ui.theme.Space
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun TruckDetailScreen(truckId: String, onBack: () -> Unit, onEdit: () -> Unit) {
    val viewModel: TruckDetailViewModel = koinViewModel(key = "truck-$truckId") { parametersOf(truckId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val share = rememberShareActions()
    val language = currentLanguage()
    var showWeighing by remember { mutableStateOf(false) }
    var showReceipt by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var deleteReceiptId by remember { mutableStateOf<String?>(null) }

    val result = state.result
    val sale = result?.truck?.sale

    val summary = if (result != null && sale != null) {
        buildString {
            appendLine("*" + stringResource(Res.string.truck_title, sale.slipNo.toString()) + "* · " + formatDay(sale.day))
            appendLine("${sale.partyName} · ${sale.vehicleNo}")
            result.truck.lines.forEach { l ->
                appendLine("${state.categories[l.categoryId]?.displayName(language) ?: l.categoryId}: ${formatKg(l.netKg)}")
            }
            appendLine(stringResource(Res.string.truck_yard_weight) + ": " + formatKg(result.yardKg))
            if (result.isWeighed) {
                appendLine(stringResource(Res.string.truck_mill_gross) + ": " + formatKg(sale.millGrossKg))
                appendLine(stringResource(Res.string.truck_mill_deduction) + ": " + formatKg(sale.millDeductionKg))
                appendLine(stringResource(Res.string.truck_mill_rate) + ": " + formatRate(sale.millRatePaise))
                appendLine(stringResource(Res.string.truck_receivable) + ": " + formatRupees(sale.totalPaise))
                result.profitPaise?.let { appendLine(stringResource(Res.string.truck_profit) + ": " + formatRupees(it)) }
            }
        }
    } else null

    Scaffold(
        topBar = {
            AppTopBar(
                title = sale?.let { stringResource(Res.string.truck_title, it.slipNo.toString()) }.orEmpty(),
                subtitle = sale?.let { listOf(it.partyName, it.vehicleNo, formatDay(it.day)).filter { s -> s.isNotBlank() }.joinToString(" · ") },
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
        if (result == null || sale == null) return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.m)
        ) {
            SectionCard(
                title = stringResource(Res.string.truck_load),
                trailing = { AssistChip(onClick = {}, label = { Text(truckStatusLabel(TruckStatus.of(sale.truckStatus))) }) }
            ) {
                result.truck.lines.forEach { l ->
                    ValueRow(state.categories[l.categoryId]?.displayName(language) ?: l.categoryId, formatKg(l.netKg))
                }
                HorizontalDivider()
                ValueRow(stringResource(Res.string.truck_yard_weight), formatKg(result.yardKg), bold = true)
            }

            if (!result.isWeighed) {
                Button(shape = ButtonShape, onClick = { showWeighing = true }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    Icon(Icons.Filled.Scale, null)
                    Spacer(Modifier.width(Space.s))
                    Text(stringResource(Res.string.truck_enter_weighing))
                }
            } else {
                SectionCard(
                    title = stringResource(Res.string.truck_result),
                    trailing = { TextButton(onClick = { showWeighing = true }) { Text(stringResource(Res.string.truck_weigh_title)) } }
                ) {
                    ValueRow(stringResource(Res.string.truck_mill_gross), formatKg(sale.millGrossKg))
                    ValueRow(
                        stringResource(Res.string.truck_weight_loss),
                        formatPercent(result.weightLossPercent),
                        valueColor = if (result.weightLossPercent > 1.0) BrandColors.Owed else Color.Unspecified
                    )
                    ValueRow(
                        stringResource(Res.string.truck_mill_deduction),
                        "${formatKg(sale.millDeductionKg)} · ${formatPercent(result.deductionPercent)}"
                    )
                    ValueRow(stringResource(Res.string.truck_net_weight), formatKg(result.millNetKg))
                    ValueRow(stringResource(Res.string.truck_mill_rate), formatRate(sale.millRatePaise))
                    HorizontalDivider()
                    ValueRow(stringResource(Res.string.truck_taxable), formatRupees(sale.taxablePaise))
                    if (sale.gstPaise > 0) ValueRow(stringResource(Res.string.truck_gst), "+" + formatRupees(sale.gstPaise))
                    if (sale.tdsPaise > 0) ValueRow(stringResource(Res.string.truck_tds), "−" + formatRupees(sale.tdsPaise))
                    ValueRow(stringResource(Res.string.truck_receivable), formatRupees(sale.totalPaise), bold = true)
                    HorizontalDivider()
                    ValueRow(stringResource(Res.string.truck_scrap_cost), "−" + formatRupees(result.costPaise))
                    if (sale.freightPaise > 0) ValueRow(stringResource(Res.string.truck_freight), "−" + formatRupees(sale.freightPaise))
                    if (sale.otherCostPaise > 0) ValueRow(stringResource(Res.string.truck_other_cost), "−" + formatRupees(sale.otherCostPaise))
                    result.profitPaise?.let { profit ->
                        ValueRow(
                            stringResource(Res.string.truck_profit),
                            formatRupees(profit),
                            bold = true,
                            valueColor = if (profit >= 0) BrandColors.Due else BrandColors.Owed
                        )
                    }
                    result.netPerKgPaise?.let { ValueRow(stringResource(Res.string.truck_net_per_kg), formatRate(it)) }
                }

                SectionCard(
                    title = stringResource(Res.string.truck_received),
                    trailing = { TextButton(onClick = { showReceipt = true }) { Text(stringResource(Res.string.truck_add_receipt)) } }
                ) {
                    state.payments.forEach { p ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(formatRupees(p.amountPaise), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    listOf(formatDay(p.day), paymentModeLabel(PaymentMode.of(p.mode)), p.note).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { deleteReceiptId = p.id }) { Icon(Icons.Filled.Delete, null) }
                        }
                    }
                    ValueRow(
                        stringResource(Res.string.truck_pending),
                        formatRupees(state.pendingPaise.coerceAtLeast(0)),
                        bold = true,
                        valueColor = if (state.pendingPaise > 0) BrandColors.Warning else BrandColors.Due
                    )
                }
            }

            summary?.let { text ->
                OutlinedButton(shape = ButtonShape, onClick = { share.whatsApp(null, text) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.AutoMirrored.Filled.Send, null, tint = BrandColors.WhatsApp)
                    Spacer(Modifier.width(Space.s))
                    Text(stringResource(Res.string.truck_share_summary))
                }
            }
        }
    }

    if (showWeighing && sale != null && result != null) {
        WeighingDialog(
            initialGrossKg = if (sale.millGrossKg > 0) sale.millGrossKg else result.yardKg,
            initialDeductionKg = sale.millDeductionKg,
            initialRatePaise = sale.millRatePaise,
            gstPercent = state.settings.gstPercent,
            tdsPercent = state.settings.tdsPercent,
            gstOn = sale.weighedAt == null || sale.gstPaise > 0,
            tdsOn = sale.weighedAt == null || sale.tdsPaise > 0,
            freightPaise = sale.freightPaise,
            otherPaise = sale.otherCostPaise,
            onSave = { viewModel.saveWeighing(it); showWeighing = false },
            onDismiss = { showWeighing = false }
        )
    }

    if (showReceipt) {
        AmountDialog(
            title = stringResource(Res.string.truck_add_receipt),
            initialMode = PaymentMode.BANK,
            initialAmountText = paiseToInput(state.pendingPaise.coerceAtLeast(0)),
            onSave = { amount, mode, note -> viewModel.addReceipt(amount, mode, note) },
            onDismiss = { showReceipt = false }
        )
    }

    if (confirmDelete) {
        ConfirmDeleteDialog(
            title = stringResource(Res.string.delete_truck_title),
            message = stringResource(Res.string.delete_truck_message),
            onConfirm = { viewModel.delete(onBack) },
            onDismiss = { confirmDelete = false }
        )
    }

    deleteReceiptId?.let { id ->
        ConfirmDeleteDialog(
            title = stringResource(Res.string.delete_payment_title),
            message = stringResource(Res.string.delete_payment_message),
            onConfirm = { viewModel.deleteReceipt(id) },
            onDismiss = { deleteReceiptId = null }
        )
    }
}

@Composable
private fun WeighingDialog(
    initialGrossKg: Double,
    initialDeductionKg: Double,
    initialRatePaise: Long,
    gstPercent: Double,
    tdsPercent: Double,
    gstOn: Boolean,
    tdsOn: Boolean,
    freightPaise: Long,
    otherPaise: Long,
    onSave: (MillWeighing) -> Unit,
    onDismiss: () -> Unit
) {
    var gross by remember { mutableStateOf(formatKgNumber(initialGrossKg).replace(",", "")) }
    var deduction by remember { mutableStateOf(if (initialDeductionKg > 0) formatKgNumber(initialDeductionKg).replace(",", "") else "") }
    var rate by remember { mutableStateOf(paiseToInput(initialRatePaise)) }
    var freight by remember { mutableStateOf(paiseToInput(freightPaise)) }
    var other by remember { mutableStateOf(paiseToInput(otherPaise)) }
    var applyGst by remember { mutableStateOf(gstOn) }
    var applyTds by remember { mutableStateOf(tdsOn) }
    val kg = stringResource(Res.string.unit_kg)

    val weighing = MillWeighing(
        millGrossKg = parseKg(gross) ?: 0.0,
        millDeductionKg = parseKg(deduction) ?: 0.0,
        ratePaise = parseRupeesToPaise(rate) ?: 0L,
        gstPercent = if (applyGst) gstPercent else 0.0,
        tdsPercent = if (applyTds) tdsPercent else 0.0,
        freightPaise = parseRupeesToPaise(freight) ?: 0L,
        otherCostPaise = parseRupeesToPaise(other) ?: 0L
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.truck_weigh_title)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Space.s)
            ) {
                NumberField(gross, { gross = it }, stringResource(Res.string.truck_mill_gross), suffix = kg)
                NumberField(deduction, { deduction = it }, stringResource(Res.string.truck_mill_deduction), suffix = kg)
                NumberField(rate, { rate = it }, stringResource(Res.string.truck_mill_rate), suffix = "₹/$kg")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(Res.string.truck_gst_bill) + " (${formatKgNumber(gstPercent)}%)", Modifier.weight(1f))
                    Switch(checked = applyGst, onCheckedChange = { applyGst = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(Res.string.truck_apply_tds) + " (${formatKgNumber(tdsPercent)}%)", Modifier.weight(1f))
                    Switch(checked = applyTds, onCheckedChange = { applyTds = it })
                }
                NumberField(freight, { freight = it }, stringResource(Res.string.truck_freight), suffix = "₹")
                NumberField(other, { other = it }, stringResource(Res.string.truck_other_cost), suffix = "₹")
                ValueRow(stringResource(Res.string.truck_net_weight), formatKg(weighing.netKg))
                ValueRow(stringResource(Res.string.truck_receivable), formatRupees(weighing.receivablePaise), bold = true)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(weighing) },
                enabled = weighing.millGrossKg > 0 && weighing.ratePaise > 0
            ) { Text(stringResource(Res.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } }
    )
}
