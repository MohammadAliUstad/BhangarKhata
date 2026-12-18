package com.bhangarkhata.app.ui.assistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PriceChange
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.action_remove
import bhangarkhata.shared.generated.resources.asst_kind_expense
import bhangarkhata.shared.generated.resources.asst_kind_paid
import bhangarkhata.shared.generated.resources.asst_kind_purchase
import bhangarkhata.shared.generated.resources.asst_kind_rates
import bhangarkhata.shared.generated.resources.asst_kind_received
import bhangarkhata.shared.generated.resources.asst_kind_sale
import bhangarkhata.shared.generated.resources.asst_kind_truck
import bhangarkhata.shared.generated.resources.asst_kind_weighing
import bhangarkhata.shared.generated.resources.asst_needs_amount
import bhangarkhata.shared.generated.resources.asst_needs_party
import bhangarkhata.shared.generated.resources.asst_needs_rate
import bhangarkhata.shared.generated.resources.asst_needs_truck
import bhangarkhata.shared.generated.resources.asst_needs_weight
import bhangarkhata.shared.generated.resources.asst_paid_part
import bhangarkhata.shared.generated.resources.asst_rate_buy_short
import bhangarkhata.shared.generated.resources.asst_rate_sell_short
import bhangarkhata.shared.generated.resources.asst_truck_unknown
import bhangarkhata.shared.generated.resources.party_walk_in
import bhangarkhata.shared.generated.resources.truck_freight
import com.bhangarkhata.app.ai.AssistantDraft
import com.bhangarkhata.app.ai.DraftLine
import com.bhangarkhata.app.ai.DraftProblem
import com.bhangarkhata.app.ai.ExpenseDraft
import com.bhangarkhata.app.ai.PaymentDraft
import com.bhangarkhata.app.ai.RateDraft
import com.bhangarkhata.app.ai.TradeDraft
import com.bhangarkhata.app.ai.TruckHint
import com.bhangarkhata.app.ai.TruckLoadDraft
import com.bhangarkhata.app.ai.WeighingDraft
import com.bhangarkhata.app.ai.problem
import com.bhangarkhata.app.core.formatDay
import com.bhangarkhata.app.core.formatKg
import com.bhangarkhata.app.core.formatRate
import com.bhangarkhata.app.core.formatRupees
import com.bhangarkhata.app.core.today
import com.bhangarkhata.app.domain.PaymentMode
import com.bhangarkhata.app.domain.displayName
import com.bhangarkhata.app.ui.components.currentLanguage
import com.bhangarkhata.app.ui.components.expenseKindLabel
import com.bhangarkhata.app.ui.components.paymentModeLabel
import com.bhangarkhata.app.ui.theme.BrandColors
import com.bhangarkhata.database.entity.CategoryEntity
import org.jetbrains.compose.resources.stringResource

/** What a card shows: its icon and colour, title, detail lines and the amount on the right. */
private class CardFace(
    val icon: ImageVector,
    val tint: Color,
    val title: String,
    val details: List<String>,
    val amount: String?,
    val amountColor: Color
)

/**
 * One thing the assistant understood. Tap to change it; ✕ to drop it. A card that can't be
 * saved yet says what's missing in red.
 */
@Composable
fun DraftCard(
    draft: AssistantDraft,
    categories: Map<String, CategoryEntity>,
    trucks: List<TruckHint>,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val face = faceOf(draft, categories, trucks)
    val problem = draft.problem()
    val shape = RoundedCornerShape(22.dp)
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(
            1.dp,
            if (problem != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.fillMaxWidth().clip(shape).clickable(onClick = onClick)
    ) {
        Row(Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(40.dp).background(face.tint.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(face.icon, null, tint = face.tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    face.title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                face.details.forEach {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (problem != null) {
                    Text(
                        problemLabel(problem),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            if (face.amount != null) {
                Text(
                    face.amount,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = face.amountColor,
                    modifier = Modifier.padding(start = 8.dp, top = 2.dp)
                )
            }
            IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Filled.Close, stringResource(Res.string.action_remove), modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun problemLabel(problem: DraftProblem): String = stringResource(
    when (problem) {
        DraftProblem.NEEDS_WEIGHT -> Res.string.asst_needs_weight
        DraftProblem.NEEDS_RATE -> Res.string.asst_needs_rate
        DraftProblem.NEEDS_AMOUNT -> Res.string.asst_needs_amount
        DraftProblem.NEEDS_PARTY -> Res.string.asst_needs_party
        DraftProblem.NEEDS_TRUCK -> Res.string.asst_needs_truck
    }
)

@Composable
fun categoryName(categories: Map<String, CategoryEntity>, id: String): String =
    categories[id]?.displayName(currentLanguage()) ?: id

@Composable
private fun lineText(line: DraftLine, categories: Map<String, CategoryEntity>, withRate: Boolean): String = buildString {
    append(categoryName(categories, line.categoryId))
    append(" ")
    append(formatKg(line.grossKg))
    if (line.deductionKg > 0) append(" − ${formatKg(line.deductionKg)}")
    if (withRate && line.ratePaise > 0) append(" @ ${formatRate(line.ratePaise)}")
}

/** "· 12 Dec" when the card is for another day. */
private fun dayNote(day: String): String = if (day == today()) "" else " · ${formatDay(day)}"

@Composable
private fun faceOf(draft: AssistantDraft, categories: Map<String, CategoryEntity>, trucks: List<TruckHint>): CardFace {
    val muted = MaterialTheme.colorScheme.onSurface
    return when (draft) {
        is TradeDraft -> {
            val party = draft.partyName.ifBlank { stringResource(Res.string.party_walk_in) }
            val kind = stringResource(if (draft.isSale) Res.string.asst_kind_sale else Res.string.asst_kind_purchase)
            val payment = when {
                draft.mode == PaymentMode.CREDIT -> paymentModeLabel(PaymentMode.CREDIT)
                draft.paidNowPaise < draft.totalPaise ->
                    stringResource(Res.string.asst_paid_part, formatRupees(draft.paidNowPaise), paymentModeLabel(draft.mode))
                else -> paymentModeLabel(draft.mode)
            }
            CardFace(
                icon = if (draft.isSale) Icons.AutoMirrored.Filled.ReceiptLong else Icons.Filled.ShoppingCart,
                tint = if (draft.isSale) BrandColors.Due else MaterialTheme.colorScheme.primary,
                title = "$kind · $party",
                details = draft.lines.map { lineText(it, categories, withRate = true) } +
                    listOf(payment + dayNote(draft.day)) +
                    listOfNotNull(draft.note.takeIf { it.isNotBlank() }),
                amount = formatRupees(draft.totalPaise),
                amountColor = muted
            )
        }
        is PaymentDraft -> {
            val truck = draft.truckId?.let { id -> trucks.firstOrNull { it.id == id } }
            val party = draft.partyName.ifBlank { truck?.mill.orEmpty() }
            CardFace(
                icon = if (draft.received) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                tint = if (draft.received) BrandColors.Due else BrandColors.Owed,
                title = stringResource(if (draft.received) Res.string.asst_kind_received else Res.string.asst_kind_paid) +
                    (if (party.isNotBlank()) " · $party" else ""),
                details = listOfNotNull(
                    paymentModeLabel(draft.mode) + dayNote(draft.day),
                    truck?.let { "${it.vehicleNo.ifBlank { it.mill }} · ${formatDay(it.day)}" },
                    draft.note.takeIf { it.isNotBlank() }
                ),
                amount = formatRupees(draft.amountPaise),
                amountColor = if (draft.received) BrandColors.Due else BrandColors.Owed
            )
        }
        is ExpenseDraft -> CardFace(
            icon = Icons.Filled.Payments,
            tint = BrandColors.Warning,
            title = stringResource(Res.string.asst_kind_expense) + " · " + expenseKindLabel(draft.kind),
            details = listOfNotNull(
                paymentModeLabel(draft.mode) + dayNote(draft.day),
                draft.note.takeIf { it.isNotBlank() }
            ),
            amount = formatRupees(draft.amountPaise),
            amountColor = BrandColors.Owed
        )
        is TruckLoadDraft -> CardFace(
            icon = Icons.Filled.LocalShipping,
            tint = MaterialTheme.colorScheme.tertiary,
            title = stringResource(Res.string.asst_kind_truck) + " · " + draft.millName,
            details = listOfNotNull(
                listOf(draft.vehicleNo, draft.driver).filter { it.isNotBlank() }.joinToString(" · ").takeIf { it.isNotBlank() },
            ) + draft.lines.map { lineText(it, categories, withRate = false) } +
                listOfNotNull(
                    draft.freightPaise.takeIf { it > 0 }?.let { "${stringResource(Res.string.truck_freight)} ${formatRupees(it)}" },
                    dayNote(draft.day).removePrefix(" · ").takeIf { it.isNotBlank() },
                    draft.note.takeIf { it.isNotBlank() }
                ),
            amount = formatKg(draft.totalKg),
            amountColor = muted
        )
        is WeighingDraft -> {
            val truck = draft.truckId?.let { id -> trucks.firstOrNull { it.id == id } }
            CardFace(
                icon = Icons.Filled.Scale,
                tint = MaterialTheme.colorScheme.tertiary,
                title = stringResource(Res.string.asst_kind_weighing) + " · " +
                    (truck?.mill ?: stringResource(Res.string.asst_truck_unknown)),
                details = listOfNotNull(
                    truck?.let { "${it.vehicleNo.ifBlank { "—" }} · ${formatDay(it.day)} · ${formatKg(it.yardKg)}" },
                    buildString {
                        append(formatKg(draft.millGrossKg))
                        if (draft.millDeductionKg > 0) append(" − ${formatKg(draft.millDeductionKg)}")
                        if (draft.ratePaise > 0) append(" @ ${formatRate(draft.ratePaise)}")
                    }
                ),
                amount = draft.taxablePaise.takeIf { it > 0 }?.let(::formatRupees),
                amountColor = BrandColors.Due
            )
        }
        is RateDraft -> CardFace(
            icon = Icons.Filled.PriceChange,
            tint = MaterialTheme.colorScheme.primary,
            title = stringResource(Res.string.asst_kind_rates),
            details = draft.changes.map { c ->
                buildString {
                    append(categoryName(categories, c.categoryId))
                    c.buyPaise?.let { append(" · ${stringResource(Res.string.asst_rate_buy_short)} ${formatRate(it)}") }
                    c.sellPaise?.let { append(" · ${stringResource(Res.string.asst_rate_sell_short)} ${formatRate(it)}") }
                }
            },
            amount = null,
            amountColor = muted
        )
    }
}

/** The cards, one under another. */
@Composable
fun DraftList(
    drafts: List<AssistantDraft>,
    categories: Map<String, CategoryEntity>,
    trucks: List<TruckHint>,
    onEdit: (AssistantDraft) -> Unit,
    onRemove: (AssistantDraft) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        drafts.forEach { draft ->
            DraftCard(
                draft = draft,
                categories = categories,
                trucks = trucks,
                onClick = { onEdit(draft) },
                onRemove = { onRemove(draft) }
            )
        }
    }
}
