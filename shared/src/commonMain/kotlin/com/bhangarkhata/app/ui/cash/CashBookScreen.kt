package com.bhangarkhata.app.ui.cash

import androidx.compose.foundation.layout.Arrangement
import com.bhangarkhata.app.ui.components.ButtonShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import com.bhangarkhata.app.ui.components.ChoicePill
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.cash_add_expense
import bhangarkhata.shared.generated.resources.cash_close_day
import bhangarkhata.shared.generated.resources.cash_counted
import bhangarkhata.shared.generated.resources.cash_difference
import bhangarkhata.shared.generated.resources.cash_expected
import bhangarkhata.shared.generated.resources.cash_expense_kind
import bhangarkhata.shared.generated.resources.cash_expenses
import bhangarkhata.shared.generated.resources.cash_in
import bhangarkhata.shared.generated.resources.cash_movements
import bhangarkhata.shared.generated.resources.cash_opening
import bhangarkhata.shared.generated.resources.cash_out
import bhangarkhata.shared.generated.resources.cash_set_opening
import bhangarkhata.shared.generated.resources.cash_title
import bhangarkhata.shared.generated.resources.cash_tallies
import com.bhangarkhata.app.core.formatDay
import com.bhangarkhata.app.core.formatRupees
import com.bhangarkhata.app.core.formatTime
import com.bhangarkhata.app.core.paiseToInput
import com.bhangarkhata.app.domain.Direction
import com.bhangarkhata.app.domain.ExpenseKind
import com.bhangarkhata.app.domain.PaymentMode
import com.bhangarkhata.app.ui.components.AppTopBar
import com.bhangarkhata.app.ui.components.SectionCard
import com.bhangarkhata.app.ui.components.ValueRow
import com.bhangarkhata.app.ui.components.expenseKindLabel
import com.bhangarkhata.app.ui.components.paymentModeLabel
import com.bhangarkhata.app.ui.parties.AmountDialog
import com.bhangarkhata.app.ui.theme.BrandColors
import com.bhangarkhata.app.ui.theme.Space
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun CashBookScreen(onBack: () -> Unit) {
    val viewModel: CashBookViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showExpense by remember { mutableStateOf(false) }
    var showOpening by remember { mutableStateOf(false) }
    var showCount by remember { mutableStateOf(false) }
    val book = state.book

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(Res.string.cash_title),
                onBack = onBack,
                actions = {
                    IconButton(onClick = viewModel::previousDay) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null) }
                    Text(formatDay(state.day), style = MaterialTheme.typography.titleSmall)
                    IconButton(onClick = viewModel::nextDay, enabled = !state.isToday) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                    }
                }
            )
        }
    ) { padding ->
        if (book == null) return@Scaffold
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.m)
        ) {
            item {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            ValueRow(stringResource(Res.string.cash_opening), formatRupees(book.openingPaise))
                        }
                        TextButton(onClick = { showOpening = true }) { Text(stringResource(Res.string.cash_set_opening)) }
                    }
                    ValueRow(stringResource(Res.string.cash_in), "+" + formatRupees(book.cashInPaise), valueColor = BrandColors.Due)
                    ValueRow(stringResource(Res.string.cash_out), "−" + formatRupees(book.cashOutPaise), valueColor = BrandColors.Owed)
                    HorizontalDivider()
                    ValueRow(stringResource(Res.string.cash_expected), formatRupees(book.expectedCashPaise), bold = true)
                    book.countedPaise?.let { counted ->
                        ValueRow(stringResource(Res.string.cash_counted), formatRupees(counted))
                        val diff = book.differencePaise ?: 0L
                        ValueRow(
                            stringResource(Res.string.cash_difference),
                            if (diff == 0L) stringResource(Res.string.cash_tallies) else formatRupees(diff),
                            bold = true,
                            valueColor = if (diff == 0L) BrandColors.Due else BrandColors.Owed
                        )
                    }
                    Button(shape = ButtonShape, onClick = { showCount = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(Res.string.cash_close_day))
                    }
                }
            }

            item {
                SectionCard(
                    title = stringResource(Res.string.cash_expenses) + " · " + formatRupees(book.expensesPaise),
                    trailing = { TextButton(onClick = { showExpense = true }) { Text(stringResource(Res.string.cash_add_expense)) } }
                ) {
                    book.expenses.forEach { e ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(expenseKindLabel(ExpenseKind.of(e.kind)), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    listOf(paymentModeLabel(PaymentMode.of(e.mode)), e.note).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(formatRupees(e.amountPaise), style = MaterialTheme.typography.titleSmall)
                            IconButton(onClick = { viewModel.deleteExpense(e.id) }) { Icon(Icons.Filled.Delete, null) }
                        }
                    }
                }
            }

            item {
                Text(stringResource(Res.string.cash_movements), style = MaterialTheme.typography.titleMedium)
            }
            items(book.payments, key = { it.id }) { p ->
                val incoming = p.direction == Direction.IN.name
                Row(Modifier.fillMaxWidth().padding(vertical = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.partyName.ifBlank { "—" }, style = MaterialTheme.typography.titleSmall)
                        Text(
                            listOf(formatTime(p.createdAt), paymentModeLabel(PaymentMode.of(p.mode)), p.note).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        (if (incoming) "+" else "−") + formatRupees(p.amountPaise),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (incoming) BrandColors.Due else BrandColors.Owed
                    )
                }
            }
        }
    }

    if (showExpense) {
        var kind by remember { mutableStateOf(ExpenseKind.LABOUR) }
        AmountDialog(
            title = stringResource(Res.string.cash_add_expense),
            extraContent = {
                Text(stringResource(Res.string.cash_expense_kind), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    ExpenseKind.entries.forEach { k ->
                        ChoicePill(label = expenseKindLabel(k), selected = kind == k, onClick = { kind = k })
                    }
                }
            },
            onSave = { amount, mode, note -> viewModel.addExpense(kind, amount, mode, note) },
            onDismiss = { showExpense = false }
        )
    }

    if (showOpening && book != null) {
        AmountDialog(
            title = stringResource(Res.string.cash_set_opening),
            initialAmountText = paiseToInput(book.openingPaise),
            onSave = { amount, _, _ -> viewModel.setOpening(amount) },
            onDismiss = { showOpening = false }
        )
    }

    if (showCount && book != null) {
        AmountDialog(
            title = stringResource(Res.string.cash_counted),
            initialAmountText = paiseToInput(book.countedPaise ?: book.expectedCashPaise),
            onSave = { amount, _, _ -> viewModel.closeDay(amount) },
            onDismiss = { showCount = false }
        )
    }
}
