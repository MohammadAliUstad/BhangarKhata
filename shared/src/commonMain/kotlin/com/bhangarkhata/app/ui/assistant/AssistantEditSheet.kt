package com.bhangarkhata.app.ui.assistant

import androidx.compose.foundation.clickable
import com.bhangarkhata.app.ui.components.ButtonShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import com.bhangarkhata.app.ui.components.ChoicePill
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextField
import com.bhangarkhata.app.ui.components.fieldColors
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.action_save
import bhangarkhata.shared.generated.resources.asst_direction_paid
import bhangarkhata.shared.generated.resources.asst_direction_received
import bhangarkhata.shared.generated.resources.asst_edit_title
import bhangarkhata.shared.generated.resources.asst_rate_buy_short
import bhangarkhata.shared.generated.resources.asst_rate_sell_short
import bhangarkhata.shared.generated.resources.asst_truck_choose
import bhangarkhata.shared.generated.resources.cash_expense_kind
import bhangarkhata.shared.generated.resources.line_deduction
import bhangarkhata.shared.generated.resources.line_gross
import bhangarkhata.shared.generated.resources.line_rate
import bhangarkhata.shared.generated.resources.party_name
import bhangarkhata.shared.generated.resources.payment_amount
import bhangarkhata.shared.generated.resources.payment_note
import bhangarkhata.shared.generated.resources.slip_add_grade
import bhangarkhata.shared.generated.resources.slip_paid_now
import bhangarkhata.shared.generated.resources.slip_pay_full
import bhangarkhata.shared.generated.resources.slip_received_now
import bhangarkhata.shared.generated.resources.truck_tds
import bhangarkhata.shared.generated.resources.truck_driver
import bhangarkhata.shared.generated.resources.truck_freight
import bhangarkhata.shared.generated.resources.truck_gst
import bhangarkhata.shared.generated.resources.truck_mill
import bhangarkhata.shared.generated.resources.truck_mill_deduction
import bhangarkhata.shared.generated.resources.truck_mill_gross
import bhangarkhata.shared.generated.resources.truck_mill_rate
import bhangarkhata.shared.generated.resources.truck_vehicle
import bhangarkhata.shared.generated.resources.truck_yard_weight
import bhangarkhata.shared.generated.resources.unit_kg
import com.bhangarkhata.app.ai.AssistantDraft
import com.bhangarkhata.app.ai.DraftLine
import com.bhangarkhata.app.ai.ExpenseDraft
import com.bhangarkhata.app.ai.PaymentDraft
import com.bhangarkhata.app.ai.RateChange
import com.bhangarkhata.app.ai.RateDraft
import com.bhangarkhata.app.ai.TradeDraft
import com.bhangarkhata.app.ai.TruckHint
import com.bhangarkhata.app.ai.TruckLoadDraft
import com.bhangarkhata.app.ai.WeighingDraft
import com.bhangarkhata.app.core.formatDay
import com.bhangarkhata.app.core.formatKg
import com.bhangarkhata.app.core.formatKgNumber
import com.bhangarkhata.app.core.paiseToInput
import com.bhangarkhata.app.core.parseKg
import com.bhangarkhata.app.core.parseRupeesToPaise
import com.bhangarkhata.app.domain.ExpenseKind
import com.bhangarkhata.app.domain.PaymentMode
import com.bhangarkhata.app.ui.components.NumberField
import com.bhangarkhata.app.ui.components.PaymentModeChips
import com.bhangarkhata.app.ui.components.TextInput
import com.bhangarkhata.app.ui.components.expenseKindLabel
import com.bhangarkhata.database.entity.CategoryEntity
import com.bhangarkhata.database.entity.PartyEntity
import org.jetbrains.compose.resources.stringResource

/** Changing a card: the same fields as its own screen, short enough for a bottom sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DraftEditSheet(
    draft: AssistantDraft,
    categories: Map<String, CategoryEntity>,
    parties: List<PartyEntity>,
    trucks: List<TruckHint>,
    onDismiss: () -> Unit,
    onSave: (AssistantDraft) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .imePadding()
                .navigationBarsPadding()
        ) {
            Text(stringResource(Res.string.asst_edit_title), style = MaterialTheme.typography.titleLarge)
            when (draft) {
                is TradeDraft -> TradeEditor(draft, categories, parties, onSave)
                is PaymentDraft -> PaymentEditor(draft, parties, trucks, onSave)
                is ExpenseDraft -> ExpenseEditor(draft, onSave)
                is TruckLoadDraft -> TruckEditor(draft, categories, parties, onSave)
                is WeighingDraft -> WeighingEditor(draft, trucks, onSave)
                is RateDraft -> RateEditor(draft, categories, onSave)
            }
        }
    }
}

/** An editable grade line, as text so half-typed numbers are kept. */
private class LineForm(categoryId: String, gross: String, deduction: String, rate: String) {
    var categoryId by mutableStateOf(categoryId)
    var gross by mutableStateOf(gross)
    var deduction by mutableStateOf(deduction)
    var rate by mutableStateOf(rate)

    fun toLine() = DraftLine(
        categoryId = categoryId,
        grossKg = parseKg(gross) ?: 0.0,
        deductionKg = parseKg(deduction) ?: 0.0,
        ratePaise = parseRupeesToPaise(rate) ?: 0L
    )
}

private fun kgText(kg: Double): String = if (kg <= 0) "" else formatKgNumber(kg).replace(",", "")

private fun formsOf(lines: List<DraftLine>) = lines.map {
    LineForm(it.categoryId, kgText(it.grossKg), kgText(it.deductionKg), paiseToInput(it.ratePaise))
}.toMutableStateList()

@Composable
private fun TradeEditor(
    draft: TradeDraft,
    categories: Map<String, CategoryEntity>,
    parties: List<PartyEntity>,
    onSave: (AssistantDraft) -> Unit
) {
    var party by remember { mutableStateOf(draft.partyName) }
    val lines = remember { formsOf(draft.lines) }
    var paidFull by remember { mutableStateOf(draft.paidPaise == null) }
    var paid by remember { mutableStateOf(paiseToInput(draft.paidPaise ?: 0L)) }
    var mode by remember { mutableStateOf(draft.mode) }
    var note by remember { mutableStateOf(draft.note) }

    PartyField(party, { party = it }, parties)
    LinesEditor(lines, categories, withDeduction = true, withRate = true)
    PaymentModeChips(selected = mode, onSelect = { mode = it })
    if (mode != PaymentMode.CREDIT) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoicePill(label = stringResource(Res.string.slip_pay_full), selected = paidFull, onClick = { paidFull = !paidFull })
            if (!paidFull) {
                NumberField(
                    paid, { paid = it },
                    stringResource(if (draft.isSale) Res.string.slip_received_now else Res.string.slip_paid_now),
                    Modifier.weight(1f), suffix = "₹"
                )
            }
        }
    }
    TextInput(note, { note = it }, stringResource(Res.string.payment_note))
    SaveButton {
        onSave(
            draft.copy(
                partyName = party.trim(),
                lines = lines.map { it.toLine() },
                paidPaise = if (paidFull) null else parseRupeesToPaise(paid) ?: 0L,
                mode = mode,
                note = note.trim()
            )
        )
    }
}

@Composable
private fun PaymentEditor(
    draft: PaymentDraft,
    parties: List<PartyEntity>,
    trucks: List<TruckHint>,
    onSave: (AssistantDraft) -> Unit
) {
    var party by remember { mutableStateOf(draft.partyName) }
    var received by remember { mutableStateOf(draft.received) }
    var amount by remember { mutableStateOf(paiseToInput(draft.amountPaise)) }
    var mode by remember { mutableStateOf(draft.mode) }
    var note by remember { mutableStateOf(draft.note) }
    var truckId by remember { mutableStateOf(draft.truckId) }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChoicePill(label = stringResource(Res.string.asst_direction_paid), selected = !received, onClick = { received = false })
        ChoicePill(label = stringResource(Res.string.asst_direction_received), selected = received, onClick = { received = true })
    }
    PartyField(party, { party = it }, parties)
    NumberField(amount, { amount = it }, stringResource(Res.string.payment_amount), Modifier.fillMaxWidth(), suffix = "₹")
    PaymentModeChips(
        selected = mode, onSelect = { mode = it },
        modes = listOf(PaymentMode.CASH, PaymentMode.UPI, PaymentMode.BANK, PaymentMode.CHEQUE)
    )
    if (received && trucks.isNotEmpty()) {
        TruckDropdown(truckId, trucks, optional = true) { truckId = it }
    }
    TextInput(note, { note = it }, stringResource(Res.string.payment_note))
    SaveButton {
        onSave(
            draft.copy(
                partyName = party.trim(),
                received = received,
                amountPaise = parseRupeesToPaise(amount) ?: 0L,
                mode = mode,
                note = note.trim(),
                truckId = truckId.takeIf { received }
            )
        )
    }
}

@Composable
private fun ExpenseEditor(draft: ExpenseDraft, onSave: (AssistantDraft) -> Unit) {
    var kind by remember { mutableStateOf(draft.kind) }
    var amount by remember { mutableStateOf(paiseToInput(draft.amountPaise)) }
    var mode by remember { mutableStateOf(draft.mode) }
    var note by remember { mutableStateOf(draft.note) }

    Text(stringResource(Res.string.cash_expense_kind), style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ExpenseKind.entries.forEach { k ->
            ChoicePill(label = expenseKindLabel(k), selected = k == kind, onClick = { kind = k })
        }
    }
    NumberField(amount, { amount = it }, stringResource(Res.string.payment_amount), Modifier.fillMaxWidth(), suffix = "₹")
    PaymentModeChips(
        selected = mode, onSelect = { mode = it },
        modes = listOf(PaymentMode.CASH, PaymentMode.UPI, PaymentMode.BANK)
    )
    TextInput(note, { note = it }, stringResource(Res.string.payment_note))
    SaveButton {
        onSave(draft.copy(kind = kind, amountPaise = parseRupeesToPaise(amount) ?: 0L, mode = mode, note = note.trim()))
    }
}

@Composable
private fun TruckEditor(
    draft: TruckLoadDraft,
    categories: Map<String, CategoryEntity>,
    parties: List<PartyEntity>,
    onSave: (AssistantDraft) -> Unit
) {
    var mill by remember { mutableStateOf(draft.millName) }
    var vehicle by remember { mutableStateOf(draft.vehicleNo) }
    var driver by remember { mutableStateOf(draft.driver) }
    val lines = remember { formsOf(draft.lines) }
    var freight by remember { mutableStateOf(paiseToInput(draft.freightPaise)) }
    var note by remember { mutableStateOf(draft.note) }

    PartyField(mill, { mill = it }, parties.filter { it.type == "MILL" }, label = stringResource(Res.string.truck_mill))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextField(vehicle, { vehicle = it.uppercase() }, label = { Text(stringResource(Res.string.truck_vehicle)) }, singleLine = true, colors = fieldColors(), modifier = Modifier.weight(1f))
        TextField(driver, { driver = it }, label = { Text(stringResource(Res.string.truck_driver)) }, singleLine = true, colors = fieldColors(), modifier = Modifier.weight(1f))
    }
    LinesEditor(lines, categories, withDeduction = false, withRate = false)
    NumberField(freight, { freight = it }, stringResource(Res.string.truck_freight), Modifier.fillMaxWidth(), suffix = "₹")
    TextInput(note, { note = it }, stringResource(Res.string.payment_note))
    SaveButton {
        onSave(
            draft.copy(
                millName = mill.trim(),
                vehicleNo = vehicle.trim(),
                driver = driver.trim(),
                lines = lines.map { it.toLine().copy(deductionKg = 0.0, ratePaise = 0) },
                freightPaise = parseRupeesToPaise(freight) ?: 0L,
                note = note.trim()
            )
        )
    }
}

@Composable
private fun WeighingEditor(draft: WeighingDraft, trucks: List<TruckHint>, onSave: (AssistantDraft) -> Unit) {
    var truckId by remember { mutableStateOf(draft.truckId) }
    var gross by remember { mutableStateOf(kgText(draft.millGrossKg)) }
    var deduction by remember { mutableStateOf(kgText(draft.millDeductionKg)) }
    var rate by remember { mutableStateOf(paiseToInput(draft.ratePaise)) }
    var gst by remember { mutableStateOf(formatKgNumber(draft.gstPercent)) }
    var tds by remember { mutableStateOf(formatKgNumber(draft.tdsPercent)) }

    TruckDropdown(truckId, trucks, optional = false) { truckId = it }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField(gross, { gross = it }, stringResource(Res.string.truck_mill_gross), Modifier.weight(1f), suffix = stringResource(Res.string.unit_kg))
        NumberField(deduction, { deduction = it }, stringResource(Res.string.truck_mill_deduction), Modifier.weight(1f), suffix = stringResource(Res.string.unit_kg))
    }
    NumberField(rate, { rate = it }, stringResource(Res.string.truck_mill_rate), Modifier.fillMaxWidth(), suffix = "₹")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField(gst, { gst = it }, stringResource(Res.string.truck_gst), Modifier.weight(1f), suffix = "%")
        NumberField(tds, { tds = it }, stringResource(Res.string.truck_tds), Modifier.weight(1f), suffix = "%")
    }
    SaveButton {
        onSave(
            draft.copy(
                truckId = truckId,
                millGrossKg = parseKg(gross) ?: 0.0,
                millDeductionKg = parseKg(deduction) ?: 0.0,
                ratePaise = parseRupeesToPaise(rate) ?: 0L,
                gstPercent = parseKg(gst) ?: draft.gstPercent,
                tdsPercent = parseKg(tds) ?: draft.tdsPercent
            )
        )
    }
}

@Composable
private fun RateEditor(draft: RateDraft, categories: Map<String, CategoryEntity>, onSave: (AssistantDraft) -> Unit) {
    val buys = remember { draft.changes.map { paiseToInput(it.buyPaise ?: 0L) }.toMutableStateList() }
    val sells = remember { draft.changes.map { paiseToInput(it.sellPaise ?: 0L) }.toMutableStateList() }
    draft.changes.forEachIndexed { i, change ->
        Text(categoryName(categories, change.categoryId), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField(buys[i], { buys[i] = it }, stringResource(Res.string.asst_rate_buy_short), Modifier.weight(1f), suffix = "₹")
            NumberField(sells[i], { sells[i] = it }, stringResource(Res.string.asst_rate_sell_short), Modifier.weight(1f), suffix = "₹")
        }
    }
    SaveButton {
        onSave(
            draft.copy(
                changes = draft.changes.mapIndexed { i, c ->
                    RateChange(
                        c.categoryId,
                        parseRupeesToPaise(buys[i])?.takeIf { it > 0 },
                        parseRupeesToPaise(sells[i])?.takeIf { it > 0 }
                    )
                }.filter { it.buyPaise != null || it.sellPaise != null }
            )
        )
    }
}

// ---- Pieces ------------------------------------------------------------------------------------

@Composable
private fun SaveButton(onClick: () -> Unit) {
    Spacer(Modifier.height(4.dp))
    Button(shape = ButtonShape, onClick = onClick, modifier = Modifier.fillMaxWidth().height(52.dp)) {
        Text(stringResource(Res.string.action_save))
    }
}

/** A name field with the closest known parties under it, one tap to take the exact spelling. */
@Composable
private fun PartyField(
    value: String,
    onChange: (String) -> Unit,
    parties: List<PartyEntity>,
    label: String = stringResource(Res.string.party_name)
) {
    TextInput(value, onChange, label)
    val q = value.trim().lowercase()
    val matches = if (q.isEmpty()) emptyList() else parties
        .filter { it.name.lowercase().contains(q) && !it.name.equals(value.trim(), ignoreCase = true) }
        .take(4)
    if (matches.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            matches.forEach { p -> SuggestionChip(onClick = { onChange(p.name) }, label = { Text(p.name) }) }
        }
    }
}

@Composable
private fun LinesEditor(
    lines: MutableList<LineForm>,
    categories: Map<String, CategoryEntity>,
    withDeduction: Boolean,
    withRate: Boolean
) {
    val kg = stringResource(Res.string.unit_kg)
    lines.forEachIndexed { index, line ->
        HorizontalDivider()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                CategoryDropdown(line.categoryId, categories) { line.categoryId = it }
            }
            IconButton(onClick = { lines.removeAt(index) }) { Icon(Icons.Filled.Delete, null) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField(
                line.gross, { line.gross = it },
                stringResource(if (withRate) Res.string.line_gross else Res.string.truck_yard_weight),
                Modifier.weight(1f), suffix = kg
            )
            if (withDeduction) {
                NumberField(line.deduction, { line.deduction = it }, stringResource(Res.string.line_deduction), Modifier.weight(1f), suffix = kg)
            }
            if (withRate) {
                NumberField(line.rate, { line.rate = it }, stringResource(Res.string.line_rate), Modifier.weight(1f), suffix = "₹")
            }
        }
    }
    val first = categories.keys.firstOrNull()
    if (first != null) {
        TextButton(onClick = { lines.add(LineForm(lines.lastOrNull()?.categoryId ?: first, "", "", "")) }) {
            Icon(Icons.Filled.Add, null)
            Text(stringResource(Res.string.slip_add_grade))
        }
    }
}

@Composable
private fun CategoryDropdown(selected: String, categories: Map<String, CategoryEntity>, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable { open = true }.padding(vertical = 8.dp)
        ) {
            Text(categoryName(categories, selected), style = MaterialTheme.typography.titleMedium)
            Icon(Icons.Filled.ArrowDropDown, null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            categories.values.sortedBy { it.sortOrder }.forEach { c ->
                DropdownMenuItem(
                    text = { Text(categoryName(categories, c.id)) },
                    onClick = { onSelect(c.id); open = false }
                )
            }
        }
    }
}

@Composable
private fun TruckDropdown(selected: String?, trucks: List<TruckHint>, optional: Boolean, onSelect: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val chosen = trucks.firstOrNull { it.id == selected }
    fun label(t: TruckHint) = "${t.mill} · ${t.vehicleNo.ifBlank { "—" }} · ${formatDay(t.day)} · ${formatKg(t.yardKg)}"
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clickable { open = true }.padding(vertical = 8.dp)
        ) {
            Text(
                chosen?.let(::label) ?: stringResource(Res.string.asst_truck_choose),
                style = MaterialTheme.typography.titleSmall,
                color = if (chosen == null && !optional) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.Filled.ArrowDropDown, null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (optional) {
                DropdownMenuItem(text = { Text("—") }, onClick = { onSelect(null); open = false })
            }
            trucks.forEach { t ->
                DropdownMenuItem(text = { Text(label(t)) }, onClick = { onSelect(t.id); open = false })
            }
        }
    }
}
