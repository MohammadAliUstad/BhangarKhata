package com.bhangarkhata.app.ui.slips

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Mic
import com.bhangarkhata.app.ui.components.EmphasizedEasing
import com.bhangarkhata.app.ui.components.InitialsAvatar
import com.bhangarkhata.app.ui.components.ListRow
import com.bhangarkhata.app.ui.components.Stamp
import com.bhangarkhata.app.ui.components.paymentModeLabel
import com.bhangarkhata.app.domain.PaymentMode
import com.bhangarkhata.app.ui.theme.Paper
import bhangarkhata.shared.generated.resources.ledger_paid
import com.bhangarkhata.app.ui.components.SectionHeader
import com.bhangarkhata.app.ui.components.SegmentedSwitch
import com.bhangarkhata.app.ui.components.enter
import com.bhangarkhata.app.ui.components.rememberAppearances
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.slips_day_total
import bhangarkhata.shared.generated.resources.slips_empty
import bhangarkhata.shared.generated.resources.slips_purchases
import bhangarkhata.shared.generated.resources.slips_sales
import com.bhangarkhata.app.core.formatDay
import com.bhangarkhata.app.core.formatKg
import com.bhangarkhata.app.core.formatRupees
import com.bhangarkhata.app.core.formatTime
import com.bhangarkhata.app.data.CatalogRepository
import com.bhangarkhata.app.data.TradeRepository
import com.bhangarkhata.app.domain.SaleKind
import com.bhangarkhata.app.domain.displayName
import com.bhangarkhata.app.ui.components.EmptyState
import com.bhangarkhata.app.ui.components.currentLanguage
import com.bhangarkhata.app.ui.theme.BrandColors
import com.bhangarkhata.app.ui.theme.Space
import com.bhangarkhata.database.entity.CategoryEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** One row in the slips list, the same shape for purchases and counter sales. */
data class SlipRow(
    val id: String,
    val slipNo: Long,
    val day: String,
    val at: Long,
    val partyName: String,
    val grades: List<String>,
    val kg: Double,
    val totalPaise: Long,
    val duePaise: Long,
    val byVoice: Boolean
)

data class SlipsUiState(
    val purchases: List<SlipRow> = emptyList(),
    val sales: List<SlipRow> = emptyList(),
    val categories: Map<String, CategoryEntity> = emptyMap()
)

class SlipsViewModel(tradeRepository: TradeRepository, catalogRepository: CatalogRepository) : ViewModel() {
    val uiState: StateFlow<SlipsUiState> = combine(
        tradeRepository.recentPurchases(),
        tradeRepository.recentSales(),
        catalogRepository.allCategories
    ) { purchases, sales, categories ->
        SlipsUiState(
            purchases = purchases.map { p ->
                SlipRow(
                    id = p.purchase.id, slipNo = p.purchase.slipNo, day = p.purchase.day, at = p.purchase.createdAt,
                    partyName = p.purchase.partyName, grades = p.lines.map { it.categoryId },
                    kg = p.lines.sumOf { it.netKg }, totalPaise = p.purchase.totalPaise,
                    duePaise = p.purchase.totalPaise - p.purchase.paidNowPaise, byVoice = p.purchase.source == "VOICE"
                )
            },
            sales = sales.filter { it.sale.kind == SaleKind.COUNTER.name }.map { s ->
                SlipRow(
                    id = s.sale.id, slipNo = s.sale.slipNo, day = s.sale.day, at = s.sale.createdAt,
                    partyName = s.sale.partyName, grades = s.lines.map { it.categoryId },
                    kg = s.lines.sumOf { it.netKg }, totalPaise = s.sale.totalPaise,
                    duePaise = s.sale.totalPaise - s.sale.paidNowPaise, byVoice = false
                )
            },
            categories = categories.associateBy { it.id }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SlipsUiState())
}

@Composable
fun SlipsScreen(
    contentPadding: PaddingValues,
    onOpenPurchase: (String) -> Unit,
    onOpenSale: (String) -> Unit
) {
    val viewModel: SlipsViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = currentLanguage()
    var showSales by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding())) {
        SegmentedSwitch(
            options = listOf(stringResource(Res.string.slips_purchases), stringResource(Res.string.slips_sales)),
            selected = if (showSales) 1 else 0,
            onSelect = { showSales = it == 1 },
            modifier = Modifier.padding(horizontal = Space.l, vertical = Space.s)
        )
        AnimatedContent(
            targetState = showSales,
            transitionSpec = {
                val forward = targetState
                (slideInHorizontally(tween(320, easing = EmphasizedEasing)) { w -> if (forward) w / 6 else -w / 6 } + fadeIn(tween(220, 80))) togetherWith
                    (slideOutHorizontally(tween(320, easing = EmphasizedEasing)) { w -> if (forward) -w / 6 else w / 6 } + fadeOut(tween(120)))
            },
            label = "slipsKind"
        ) { sales ->
            val rows = if (sales) state.sales else state.purchases
            if (rows.isEmpty()) {
                EmptyState(stringResource(Res.string.slips_empty), icon = Icons.AutoMirrored.Rounded.ReceiptLong)
                return@AnimatedContent
            }
            val byDay = rows.groupBy { it.day }
            val appearances = rememberAppearances()
            var index = 0
            LazyColumn(
                contentPadding = PaddingValues(
                    start = Space.l, end = Space.l, top = Space.xs,
                    bottom = contentPadding.calculateBottomPadding() + Space.xl
                ),
                verticalArrangement = Arrangement.spacedBy(Space.s)
            ) {
                byDay.forEach { (day, dayRows) ->
                    val headerIndex = index++
                    item(key = "h-$day") {
                        SectionHeader(
                            title = formatDay(day),
                            trailing = stringResource(
                                Res.string.slips_day_total,
                                formatKg(dayRows.sumOf { it.kg }),
                                formatRupees(dayRows.sumOf { it.totalPaise })
                            ),
                            modifier = Modifier.animateItem().enter(headerIndex, appearances, "h-$day")
                        )
                    }
                    dayRows.forEach { row ->
                        val rowIndex = index++
                        item(key = row.id) {
                            ListRow(
                                title = "#${row.slipNo}  ${row.partyName}",
                                subtitle = row.grades.joinToString(", ") { state.categories[it]?.displayName(language) ?: it } +
                                    " · " + formatKg(row.kg),
                                onClick = { if (sales) onOpenSale(row.id) else onOpenPurchase(row.id) },
                                leading = { InitialsAvatar(row.partyName) },
                                titleBadge = if (row.byVoice) {
                                    { Icon(Icons.Rounded.Mic, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp)) }
                                } else null,
                                trailingContent = {
                                    if (row.duePaise == 0L) Stamp(stringResource(Res.string.ledger_paid), BrandColors.Due, Modifier.padding(bottom = 4.dp))
                                    else Stamp(paymentModeLabel(PaymentMode.CREDIT), Paper.KhataRed, Modifier.padding(bottom = 4.dp), tilt = 3f)
                                },
                                trailingTop = formatRupees(row.totalPaise),
                                trailingBottom = if (row.duePaise != 0L) formatRupees(row.duePaise) else formatTime(row.at),
                                trailingBottomColor = if (row.duePaise != 0L) BrandColors.Warning else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.animateItem().enter(rowIndex, appearances, row.id)
                            )
                        }
                    }
                }
            }
        }
    }
}
