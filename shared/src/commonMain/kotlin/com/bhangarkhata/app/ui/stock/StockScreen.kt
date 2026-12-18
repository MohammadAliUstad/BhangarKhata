package com.bhangarkhata.app.ui.stock

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import com.bhangarkhata.app.ui.components.AnimatedBar
import com.bhangarkhata.app.ui.components.AppCard
import com.bhangarkhata.app.ui.components.Pill
import com.bhangarkhata.app.ui.components.RollingText
import com.bhangarkhata.app.ui.components.SectionHeader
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.bhangarkhata.app.ui.components.AppTopBar
import bhangarkhata.shared.generated.resources.tab_stock
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.home_new_truck
import bhangarkhata.shared.generated.resources.kind_ferrous
import bhangarkhata.shared.generated.resources.kind_non_ferrous
import bhangarkhata.shared.generated.resources.kind_part
import bhangarkhata.shared.generated.resources.stock_avg_cost
import bhangarkhata.shared.generated.resources.stock_negative
import bhangarkhata.shared.generated.resources.stock_ready_to_load
import bhangarkhata.shared.generated.resources.stock_total_value
import bhangarkhata.shared.generated.resources.stock_truck_progress
import bhangarkhata.shared.generated.resources.stock_value
import com.bhangarkhata.app.core.formatKg
import com.bhangarkhata.app.core.formatRate
import com.bhangarkhata.app.core.formatRupees
import com.bhangarkhata.app.core.formatTons
import com.bhangarkhata.app.core.today
import com.bhangarkhata.app.data.AppSettings
import com.bhangarkhata.app.data.ReportRepository
import com.bhangarkhata.app.data.SettingsRepository
import com.bhangarkhata.app.data.StockRow
import com.bhangarkhata.app.domain.CategoryKind
import com.bhangarkhata.app.domain.displayName
import com.bhangarkhata.app.ui.components.currentLanguage
import com.bhangarkhata.app.ui.theme.BrandColors
import com.bhangarkhata.app.ui.theme.Space
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

data class StockUiState(val rows: List<StockRow> = emptyList(), val settings: AppSettings = AppSettings())

class StockViewModel(reportRepository: ReportRepository, settingsRepository: SettingsRepository) : ViewModel() {
    val uiState: StateFlow<StockUiState> = combine(
        reportRepository.stock(today()),
        settingsRepository.settings
    ) { rows, settings -> StockUiState(rows, settings) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StockUiState())
}

/** Stock as its own page, opened from the Today screen. */
@Composable
fun StockPage(onBack: () -> Unit, onNewTruck: () -> Unit) {
    Scaffold(
        topBar = { AppTopBar(title = stringResource(Res.string.tab_stock), onBack = onBack) }
    ) { padding ->
        StockScreen(padding, onNewTruck)
    }
}

@Composable
fun StockScreen(contentPadding: PaddingValues, onNewTruck: () -> Unit) {
    val viewModel: StockViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = currentLanguage()
    val ferrousKg = state.rows.filter { CategoryKind.of(it.category.kind) == CategoryKind.FERROUS }.sumOf { it.kg.coerceAtLeast(0.0) }
    val target = state.settings.truckTargetKg.coerceAtLeast(1.0)
    val progress = (ferrousKg / target).toFloat().coerceIn(0f, 1f)
    val grouped = state.rows.groupBy { CategoryKind.of(it.category.kind) }

    val appearances = rememberAppearances()
    val maxKg = state.rows.maxOfOrNull { it.kg }?.coerceAtLeast(1.0) ?: 1.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Space.l, end = Space.l,
            top = contentPadding.calculateTopPadding() + Space.s,
            bottom = contentPadding.calculateBottomPadding() + Space.xl
        ),
        verticalArrangement = Arrangement.spacedBy(Space.s)
    ) {
        item(key = "truck") {
            val ready = progress >= 1f
            AppCard(modifier = Modifier.fillMaxWidth().enter(0, appearances, "truck")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        RollingText(
                            formatTons(ferrousKg),
                            style = MaterialTheme.typography.displaySmall,
                            value = ferrousKg
                        )
                        Text(
                            stringResource(Res.string.stock_truck_progress, formatTons(target)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ProgressRing(
                        progress = progress,
                        color = if (ready) BrandColors.Due else MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(Space.m))
                Text(
                    stringResource(
                        Res.string.stock_total_value,
                        formatRupees(state.rows.sumOf { it.costValuePaise }),
                        formatRupees(state.rows.sumOf { it.saleValuePaise })
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AnimatedVisibility(ready, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Button(
                        onClick = onNewTruck,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = BrandColors.Due),
                        modifier = Modifier.fillMaxWidth().padding(top = Space.m).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.LocalShipping, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(Space.s))
                        Text(stringResource(Res.string.stock_ready_to_load) + " · " + stringResource(Res.string.home_new_truck))
                    }
                }
            }
        }

        var index = 1
        listOf(CategoryKind.FERROUS, CategoryKind.PART, CategoryKind.NON_FERROUS).forEach { kind ->
            val rows = grouped[kind].orEmpty()
            if (rows.isEmpty()) return@forEach
            val headerIndex = index++
            item(key = "h-$kind") {
                SectionHeader(
                    stringResource(
                        when (kind) {
                            CategoryKind.FERROUS -> Res.string.kind_ferrous
                            CategoryKind.PART -> Res.string.kind_part
                            CategoryKind.NON_FERROUS -> Res.string.kind_non_ferrous
                        }
                    ),
                    Modifier.enter(headerIndex, appearances, "h-$kind")
                )
            }
            rows.forEach { row ->
                val rowIndex = index++
                item(key = row.category.id) {
                    val tint = when (kind) {
                        CategoryKind.FERROUS -> MaterialTheme.colorScheme.primary
                        CategoryKind.PART -> BrandColors.Teal
                        CategoryKind.NON_FERROUS -> BrandColors.Amber
                    }
                    AppCard(
                        contentPadding = 14.dp,
                        shape = RoundedCornerShape(Radius.m),
                        modifier = Modifier.fillMaxWidth().animateItem().enter(rowIndex, appearances, row.category.id)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(row.category.displayName(language), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    stringResource(Res.string.stock_avg_cost, formatRate(row.avgCostPaise)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    formatKg(row.kg),
                                    style = MaterialTheme.typography.titleMedium.merge(Tabular),
                                    color = if (row.kg < -0.05) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                )
                                if (row.sellRatePaise > 0 && row.kg > 0) {
                                    Text(
                                        stringResource(Res.string.stock_value, formatRupees(row.saleValuePaise)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(Space.s))
                        AnimatedBar(
                            progress = (row.kg.coerceAtLeast(0.0) / maxKg).toFloat(),
                            color = tint,
                            height = 6.dp
                        )
                        if (row.kg < -0.05) {
                            Spacer(Modifier.height(Space.xs))
                            Pill(stringResource(Res.string.stock_negative), MaterialTheme.colorScheme.error, icon = Icons.Rounded.WarningAmber)
                        }
                    }
                }
            }
        }
    }
}

/** A ring that sweeps round to the truck's fill, springing to each new value. */
@Composable
private fun ProgressRing(progress: Float, color: Color, size: Dp = 76.dp) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val sweep by animateFloatAsState(
        if (shown) progress.coerceIn(0f, 1f) else 0f,
        spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessVeryLow),
        label = "ring"
    )
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 8.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(color, -90f, 360f * sweep, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Text(
            "${(sweep * 100).toInt()}%",
            style = MaterialTheme.typography.titleSmall.merge(Tabular),
            color = color
        )
    }
}
