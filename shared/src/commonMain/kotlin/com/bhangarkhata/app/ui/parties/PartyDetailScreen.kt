package com.bhangarkhata.app.ui.parties

import androidx.compose.foundation.background
import com.bhangarkhata.app.ui.components.ButtonShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.action_call
import bhangarkhata.shared.generated.resources.action_edit
import bhangarkhata.shared.generated.resources.delete_party_message
import bhangarkhata.shared.generated.resources.delete_party_title
import bhangarkhata.shared.generated.resources.delete_payment_message
import bhangarkhata.shared.generated.resources.delete_payment_title
import bhangarkhata.shared.generated.resources.ledger_empty
import bhangarkhata.shared.generated.resources.ledger_paid
import bhangarkhata.shared.generated.resources.ledger_purchase
import bhangarkhata.shared.generated.resources.ledger_received
import bhangarkhata.shared.generated.resources.ledger_sale
import bhangarkhata.shared.generated.resources.party_balance_they_owe
import bhangarkhata.shared.generated.resources.party_balance_we_owe
import bhangarkhata.shared.generated.resources.party_delete_blocked
import bhangarkhata.shared.generated.resources.party_got
import bhangarkhata.shared.generated.resources.party_gave
import bhangarkhata.shared.generated.resources.party_settled
import bhangarkhata.shared.generated.resources.party_statement
import bhangarkhata.shared.generated.resources.statement_balance_they_owe
import bhangarkhata.shared.generated.resources.statement_balance_we_owe
import bhangarkhata.shared.generated.resources.statement_settled
import bhangarkhata.shared.generated.resources.statement_title
import com.bhangarkhata.app.core.formatDay
import com.bhangarkhata.app.core.formatRupees
import com.bhangarkhata.app.data.LedgerEntry
import com.bhangarkhata.app.domain.Direction
import com.bhangarkhata.app.domain.PartyType
import com.bhangarkhata.app.domain.PaymentMode
import com.bhangarkhata.app.platform.rememberShareActions
import com.bhangarkhata.app.ui.components.AppTopBar
import com.bhangarkhata.app.ui.components.ConfirmDeleteDialog
import com.bhangarkhata.app.ui.components.EmptyState
import com.bhangarkhata.app.ui.components.AppCard
import com.bhangarkhata.app.ui.components.IconBadge
import com.bhangarkhata.app.ui.components.InitialsAvatar
import com.bhangarkhata.app.ui.components.ListRow
import com.bhangarkhata.app.ui.components.RollingText
import com.bhangarkhata.app.ui.components.RoundIconButton
import com.bhangarkhata.app.ui.components.SectionHeader
import com.bhangarkhata.app.ui.components.enter
import com.bhangarkhata.app.ui.components.pressClickable
import com.bhangarkhata.app.ui.components.pressScale
import com.bhangarkhata.app.ui.components.rememberAppearances
import com.bhangarkhata.app.ui.theme.Radius
import com.bhangarkhata.app.ui.components.partyTypeLabel
import com.bhangarkhata.app.ui.components.paymentModeLabel
import com.bhangarkhata.app.ui.theme.BrandColors
import com.bhangarkhata.app.ui.theme.Space
import com.bhangarkhata.app.ui.theme.balanceColor
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.math.abs

@Composable
fun PartyDetailScreen(
    partyId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onOpenPurchase: (String) -> Unit,
    onOpenSale: (String) -> Unit,
    onOpenTruck: (String) -> Unit
) {
    val viewModel: PartyDetailViewModel = koinViewModel(key = "party-$partyId") { parametersOf(partyId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val share = rememberShareActions()
    var paymentDirection by remember { mutableStateOf<Direction?>(null) }
    var confirmDeleteParty by remember { mutableStateOf(false) }
    var deletePaymentId by remember { mutableStateOf<String?>(null) }
    val blockedText = stringResource(Res.string.party_delete_blocked)
    val party = state.party
    val balance = state.balancePaise

    val statement = party?.let { p ->
        buildString {
            if (state.settings.businessName.isNotBlank()) appendLine("*${state.settings.businessName}*")
            appendLine(stringResource(Res.string.statement_title, p.name))
            appendLine("------------------------")
            state.ledger.take(STATEMENT_ROWS).forEach { e ->
                appendLine("${formatDay(e.day)}  ${ledgerTitle(e)}  ${signed(e.effectPaise)}")
            }
            appendLine("------------------------")
            append(
                when {
                    balance > 0 -> stringResource(Res.string.statement_balance_we_owe, formatRupees(balance))
                    balance < 0 -> stringResource(Res.string.statement_balance_they_owe, formatRupees(-balance))
                    else -> stringResource(Res.string.statement_settled)
                }
            )
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = party?.name.orEmpty(),
                subtitle = party?.let { listOf(partyTypeLabel(PartyType.of(it.type)), it.phone, it.city).filter { s -> s.isNotBlank() }.joinToString(" · ") },
                onBack = onBack,
                actions = {
                    RoundIconButton(Icons.Rounded.Edit, stringResource(Res.string.action_edit), onEdit)
                    Spacer(Modifier.width(Space.s))
                    RoundIconButton(
                        Icons.Rounded.DeleteOutline, null,
                        { if (state.ledger.isEmpty()) confirmDeleteParty = true else share.toast(blockedText) },
                        Modifier,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            )
        }
    ) { padding ->
        if (party == null) return@Scaffold
        val appearances = rememberAppearances()
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = Space.l, end = Space.l, top = Space.s, bottom = Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.s)
        ) {
            item(key = "balance") {
                AppCard(modifier = Modifier.fillMaxWidth().enter(0, appearances, "balance")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        InitialsAvatar(party.name, size = 52.dp)
                        Spacer(Modifier.width(Space.m))
                        Column(Modifier.weight(1f)) {
                            Text(
                                when {
                                    balance > 0 -> stringResource(Res.string.party_balance_we_owe)
                                    balance < 0 -> stringResource(Res.string.party_balance_they_owe)
                                    else -> stringResource(Res.string.party_settled)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            RollingText(
                                formatRupees(abs(balance)),
                                style = MaterialTheme.typography.headlineLarge,
                                color = balanceColor(balance),
                                value = abs(balance).toDouble()
                            )
                        }
                    }
                    Spacer(Modifier.height(Space.l))
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        MoneyButton(
                            label = stringResource(Res.string.party_gave),
                            icon = Icons.Rounded.ArrowUpward,
                            color = BrandColors.Owed,
                            onClick = { paymentDirection = Direction.OUT },
                            modifier = Modifier.weight(1f)
                        )
                        MoneyButton(
                            label = stringResource(Res.string.party_got),
                            icon = Icons.Rounded.ArrowDownward,
                            color = BrandColors.Due,
                            onClick = { paymentDirection = Direction.IN },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(Space.s))
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
                        val whatsSource = remember { MutableInteractionSource() }
                        Button(shape = ButtonShape, 
                            onClick = { statement?.let { share.whatsApp(party.phone, it) } },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandColors.WhatsApp, contentColor = Color.White),
                            interactionSource = whatsSource,
                            modifier = Modifier.weight(1f).height(48.dp).pressScale(whatsSource)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(Space.s))
                            Text(stringResource(Res.string.party_statement))
                        }
                        if (party.phone.isNotBlank()) {
                            RoundIconButton(
                                Icons.Rounded.Call,
                                stringResource(Res.string.action_call),
                                { share.call(party.phone) },
                                Modifier.size(48.dp),
                                tint = BrandColors.Due,
                                container = BrandColors.Due.copy(alpha = 0.12f)
                            )
                        }
                    }
                }
            }

            if (state.ledger.isEmpty()) {
                item(key = "empty") {
                    EmptyState(stringResource(Res.string.ledger_empty), Modifier.padding(top = Space.xl), icon = Icons.AutoMirrored.Rounded.MenuBook)
                }
            } else {
                item(key = "ledger-h") { SectionHeader(stringResource(Res.string.party_statement), Modifier.enter(1, appearances, "ledger-h")) }
            }

            itemsIndexed(state.ledger, key = { _, e -> e.id }) { index, entry ->
                val icon = when (entry.kind) {
                    LedgerEntry.Kind.PURCHASE -> Icons.AutoMirrored.Rounded.ReceiptLong
                    LedgerEntry.Kind.SALE -> if (entry.isTruck) Icons.Rounded.LocalShipping else Icons.Rounded.Sell
                    LedgerEntry.Kind.PAID_OUT -> Icons.Rounded.ArrowUpward
                    LedgerEntry.Kind.RECEIVED -> Icons.Rounded.ArrowDownward
                }
                ListRow(
                    title = ledgerTitle(entry),
                    subtitle = listOf(formatDay(entry.day), entry.note).filter { it.isNotBlank() }.joinToString(" · "),
                    onClick = {
                        when (entry.kind) {
                            LedgerEntry.Kind.PURCHASE -> entry.refId?.let(onOpenPurchase)
                            LedgerEntry.Kind.SALE -> entry.refId?.let { if (entry.isTruck) onOpenTruck(it) else onOpenSale(it) }
                            else -> if (!entry.linked) deletePaymentId = entry.refId
                        }
                    },
                    leading = { IconBadge(icon, balanceColor(entry.effectPaise).takeIf { entry.effectPaise != 0L } ?: MaterialTheme.colorScheme.primary, size = 40.dp) },
                    trailingTop = signed(entry.effectPaise),
                    trailingTopColor = balanceColor(entry.effectPaise),
                    modifier = Modifier.animateItem().enter(2 + index, appearances, entry.id)
                )
            }
        }
    }

    paymentDirection?.let { direction ->
        AmountDialog(
            title = stringResource(if (direction == Direction.OUT) Res.string.party_gave else Res.string.party_got),
            onSave = { amount, mode, note -> viewModel.addPayment(direction, amount, mode, note) },
            onDismiss = { paymentDirection = null }
        )
    }

    if (confirmDeleteParty) {
        ConfirmDeleteDialog(
            title = stringResource(Res.string.delete_party_title),
            message = stringResource(Res.string.delete_party_message),
            onConfirm = { viewModel.deleteParty(onBack) },
            onDismiss = { confirmDeleteParty = false }
        )
    }

    deletePaymentId?.let { id ->
        ConfirmDeleteDialog(
            title = stringResource(Res.string.delete_payment_title),
            message = stringResource(Res.string.delete_payment_message),
            onConfirm = { viewModel.deletePayment(id) },
            onDismiss = { deletePaymentId = null }
        )
    }
}

/** A big, soft, coloured button for money moving one way or the other. */
@Composable
private fun MoneyButton(label: String, icon: ImageVector, color: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .height(52.dp)
            .pressClickable(RoundedCornerShape(Radius.m), onClick = onClick)
            .background(color.copy(alpha = 0.10f), RoundedCornerShape(Radius.m)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(Space.s))
        Text(label, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

@Composable
private fun ledgerTitle(entry: LedgerEntry): String = when (entry.kind) {
    LedgerEntry.Kind.PURCHASE -> stringResource(Res.string.ledger_purchase, entry.title)
    LedgerEntry.Kind.SALE -> stringResource(Res.string.ledger_sale, entry.title)
    LedgerEntry.Kind.PAID_OUT -> stringResource(Res.string.ledger_paid) + " · " + paymentModeLabel(PaymentMode.of(entry.mode))
    LedgerEntry.Kind.RECEIVED -> stringResource(Res.string.ledger_received) + " · " + paymentModeLabel(PaymentMode.of(entry.mode))
}

private fun signed(paise: Long): String = if (paise >= 0) "+" + formatRupees(paise) else "−" + formatRupees(-paise)

private const val STATEMENT_ROWS = 15
