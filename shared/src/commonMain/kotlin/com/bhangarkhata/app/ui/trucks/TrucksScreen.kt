package com.bhangarkhata.app.ui.trucks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalShipping
import com.bhangarkhata.app.ui.components.IconBadge
import com.bhangarkhata.app.ui.components.ListRow
import com.bhangarkhata.app.ui.components.Pill
import com.bhangarkhata.app.ui.components.enter
import com.bhangarkhata.app.ui.components.rememberAppearances
import com.bhangarkhata.app.ui.theme.Radius
import com.bhangarkhata.app.ui.theme.Tabular
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.mills_scorecard
import bhangarkhata.shared.generated.resources.mills_scorecard_hint
import bhangarkhata.shared.generated.resources.mills_trucks
import bhangarkhata.shared.generated.resources.truck_deduction_pct
import bhangarkhata.shared.generated.resources.truck_net_per_kg
import bhangarkhata.shared.generated.resources.truck_profit
import bhangarkhata.shared.generated.resources.truck_weight_loss
import bhangarkhata.shared.generated.resources.trucks_empty
import com.bhangarkhata.app.core.formatDay
import com.bhangarkhata.app.core.formatPercent
import com.bhangarkhata.app.core.formatRate
import com.bhangarkhata.app.core.formatRupees
import com.bhangarkhata.app.core.formatTons
import com.bhangarkhata.app.data.MillScore
import com.bhangarkhata.app.data.ReportRepository
import com.bhangarkhata.app.data.TruckResult
import com.bhangarkhata.app.domain.TruckStatus
import com.bhangarkhata.app.ui.components.EmptyState
import com.bhangarkhata.app.ui.components.SectionCard
import com.bhangarkhata.app.ui.components.ValueRow
import com.bhangarkhata.app.ui.components.truckStatusLabel
import com.bhangarkhata.app.ui.theme.BrandColors
import com.bhangarkhata.app.ui.theme.Space
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

data class TrucksUiState(val trucks: List<TruckResult> = emptyList(), val mills: List<MillScore> = emptyList())

class TrucksViewModel(reportRepository: ReportRepository) : ViewModel() {
    val uiState: StateFlow<TrucksUiState> = combine(
        reportRepository.truckResults(),
        reportRepository.millScores()
    ) { trucks, mills -> TrucksUiState(trucks, mills) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrucksUiState())
}

@Composable
fun TrucksScreen(contentPadding: PaddingValues, onOpenTruck: (String) -> Unit) {
    val viewModel: TrucksViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val appearances = rememberAppearances()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Space.l, end = Space.l,
            top = contentPadding.calculateTopPadding() + Space.s,
            bottom = contentPadding.calculateBottomPadding() + 88.dp
        ),
        verticalArrangement = Arrangement.spacedBy(Space.s)
    ) {
        if (state.mills.isNotEmpty()) {
            item(key = "mills") {
                SectionCard(
                    title = stringResource(Res.string.mills_scorecard),
                    icon = Icons.Rounded.EmojiEvents,
                    modifier = Modifier.enter(0, appearances, "mills")
                ) {
                    Text(
                        stringResource(Res.string.mills_scorecard_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    state.mills.forEachIndexed { index, mill ->
                        val best = index == 0 && state.mills.size > 1
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .background(
                                    if (best) BrandColors.Due.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceContainer,
                                    RoundedCornerShape(Radius.s)
                                )
                                .padding(Space.m)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    mill.millName,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (best) {
                                    Spacer(Modifier.width(Space.s))
                                    Pill("★", BrandColors.Due)
                                }
                                Spacer(Modifier.weight(1f))
                                Text(
                                    formatRate(mill.netPerYardKgPaise) + "/kg",
                                    style = MaterialTheme.typography.titleSmall.merge(Tabular),
                                    color = if (index == 0) BrandColors.Due else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                stringResource(Res.string.mills_trucks, mill.trucks, formatTons(mill.totalYardKg)) + " · " +
                                    stringResource(Res.string.truck_weight_loss) + " " + formatPercent(mill.avgWeightLossPercent) + " · " +
                                    stringResource(Res.string.truck_deduction_pct) + " " + formatPercent(mill.avgDeductionPercent),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            ValueRow(stringResource(Res.string.truck_profit), formatRupees(mill.totalProfitPaise))
                        }
                    }
                }
            }
        }

        if (state.trucks.isEmpty()) {
            item(key = "empty") {
                EmptyState(stringResource(Res.string.trucks_empty), Modifier.padding(top = Space.xl), icon = Icons.Rounded.LocalShipping)
            }
        }

        itemsIndexed(state.trucks, key = { _, t -> t.truck.sale.id }) { index, result ->
            val sale = result.truck.sale
            val status = TruckStatus.of(sale.truckStatus)
            val statusColor = when (status) {
                TruckStatus.LOADED -> BrandColors.Warning
                TruckStatus.WEIGHED -> MaterialTheme.colorScheme.primary
                TruckStatus.PAID -> BrandColors.Due
            }
            ListRow(
                title = "#${sale.slipNo}  ${sale.partyName}",
                subtitle = listOf(formatDay(sale.day), sale.vehicleNo, formatTons(result.yardKg)).filter { it.isNotBlank() }.joinToString(" · "),
                onClick = { onOpenTruck(sale.id) },
                leading = { IconBadge(Icons.Rounded.LocalShipping, statusColor) },
                trailingContent = { Pill(truckStatusLabel(status), statusColor) },
                trailingTop = result.profitPaise?.let { formatRupees(it) },
                trailingTopColor = if ((result.profitPaise ?: 0L) >= 0L) BrandColors.Due else BrandColors.Owed,
                trailingBottom = result.netPerKgPaise?.let { stringResource(Res.string.truck_net_per_kg) + " " + formatRate(it) },
                modifier = Modifier.animateItem().enter(1 + index, appearances, sale.id)
            )
        }
    }
}
