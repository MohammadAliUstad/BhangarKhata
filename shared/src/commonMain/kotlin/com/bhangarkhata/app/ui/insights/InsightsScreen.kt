package com.bhangarkhata.app.ui.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Factory
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Public
import bhangarkhata.shared.generated.resources.home_market_hint
import bhangarkhata.shared.generated.resources.market_title
import androidx.compose.material.icons.rounded.PriceChange
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.insight_best_grade
import bhangarkhata.shared.generated.resources.insight_best_mill
import bhangarkhata.shared.generated.resources.insight_big_supplier
import bhangarkhata.shared.generated.resources.insight_buy_near_mill
import bhangarkhata.shared.generated.resources.insight_buying_above_selling
import bhangarkhata.shared.generated.resources.insight_expenses
import bhangarkhata.shared.generated.resources.insight_mill_pays_more
import bhangarkhata.shared.generated.resources.insight_they_owe
import bhangarkhata.shared.generated.resources.insight_market_above_selling
import bhangarkhata.shared.generated.resources.insight_auctions_closing
import bhangarkhata.shared.generated.resources.insight_leads_due
import bhangarkhata.shared.generated.resources.insight_thin_margin
import bhangarkhata.shared.generated.resources.insight_truck_pace
import bhangarkhata.shared.generated.resources.insight_truck_ready
import bhangarkhata.shared.generated.resources.insight_truck_waiting
import bhangarkhata.shared.generated.resources.insight_volume_down
import bhangarkhata.shared.generated.resources.insight_volume_up
import bhangarkhata.shared.generated.resources.insight_weight_loss
import bhangarkhata.shared.generated.resources.insights_analysis
import bhangarkhata.shared.generated.resources.insights_avg_rate
import bhangarkhata.shared.generated.resources.insights_best_mill
import bhangarkhata.shared.generated.resources.insights_bought
import bhangarkhata.shared.generated.resources.insights_col_buy
import bhangarkhata.shared.generated.resources.insights_col_grade
import bhangarkhata.shared.generated.resources.insights_col_margin
import bhangarkhata.shared.generated.resources.insights_col_sell
import bhangarkhata.shared.generated.resources.insights_daily
import bhangarkhata.shared.generated.resources.insights_days
import bhangarkhata.shared.generated.resources.insights_edit_rates
import bhangarkhata.shared.generated.resources.insights_expenses
import bhangarkhata.shared.generated.resources.insights_grades
import bhangarkhata.shared.generated.resources.insights_margin_total
import bhangarkhata.shared.generated.resources.insights_market
import bhangarkhata.shared.generated.resources.insights_market_empty
import bhangarkhata.shared.generated.resources.insights_mill_line
import bhangarkhata.shared.generated.resources.insights_mills
import bhangarkhata.shared.generated.resources.insights_net_per_kg
import bhangarkhata.shared.generated.resources.insights_none
import bhangarkhata.shared.generated.resources.insights_nothing_bought
import bhangarkhata.shared.generated.resources.insights_rates
import bhangarkhata.shared.generated.resources.insights_rates_none
import bhangarkhata.shared.generated.resources.insights_read_card
import bhangarkhata.shared.generated.resources.insights_section
import bhangarkhata.shared.generated.resources.insights_slips
import bhangarkhata.shared.generated.resources.insights_sold
import bhangarkhata.shared.generated.resources.insights_supplier_line
import bhangarkhata.shared.generated.resources.insights_suppliers
import bhangarkhata.shared.generated.resources.insights_title
import bhangarkhata.shared.generated.resources.insights_truck_profit
import bhangarkhata.shared.generated.resources.insights_vs_before
import com.bhangarkhata.app.core.formatDay
import com.bhangarkhata.app.core.formatKg
import com.bhangarkhata.app.core.formatPercent
import com.bhangarkhata.app.core.formatRate
import com.bhangarkhata.app.core.formatRupees
import com.bhangarkhata.app.core.formatTons
import com.bhangarkhata.app.data.DayBought
import com.bhangarkhata.app.data.GradeRate
import com.bhangarkhata.app.data.Insight
import com.bhangarkhata.app.data.InsightArg
import com.bhangarkhata.app.data.InsightKind
import com.bhangarkhata.app.data.InsightTone
import com.bhangarkhata.app.data.InsightsReport
import com.bhangarkhata.app.domain.displayName
import com.bhangarkhata.app.ui.components.AnimatedBar
import com.bhangarkhata.app.ui.components.AppTopBar
import com.bhangarkhata.app.ui.components.SectionCard
import com.bhangarkhata.app.ui.components.SegmentedSwitch
import com.bhangarkhata.app.ui.components.ValueRow
import com.bhangarkhata.app.ui.components.currentLanguage
import com.bhangarkhata.app.ui.theme.BrandColors
import com.bhangarkhata.app.ui.theme.Paper
import com.bhangarkhata.app.ui.theme.Space
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Rates and insights: what stands out first, today's rates with their margins and the mills'
 * quotes, then the analysis of the last 7, 30 or 90 days. All worked out on the phone.
 */
@Composable
fun InsightsScreen(
    onBack: () -> Unit,
    onEditRates: () -> Unit,
    onOpenMarket: () -> Unit,
    onReadRateCard: () -> Unit,
    onOpenParty: (String) -> Unit
) {
    val viewModel: InsightsViewModel = koinViewModel()
    val report by viewModel.report.collectAsStateWithLifecycle()
    val days by viewModel.days.collectAsStateWithLifecycle()
    val language = currentLanguage()

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(Res.string.insights_title),
                subtitle = report?.let { "${formatDay(it.fromDay)} – ${formatDay(it.day)}" },
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.m)
        ) {
            SegmentedSwitch(
                options = INSIGHT_PERIODS.map { stringResource(Res.string.insights_days, it.toString()) },
                selected = INSIGHT_PERIODS.indexOf(days).coerceAtLeast(0),
                onSelect = { viewModel.setDays(INSIGHT_PERIODS[it]) }
            )
            val r = report
            if (r == null) {
                Box(Modifier.fillMaxWidth().padding(Space.xl), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                return@Column
            }
            InsightsCard(r.insights, language)
            SectionCard(title = stringResource(Res.string.market_title), icon = Icons.Rounded.Public, onClick = onOpenMarket) {
                Text(
                    stringResource(Res.string.home_market_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            RatesCard(r.rates, language, onEditRates)
            MarketCard(r, onReadRateCard)
            SummaryCard(r)
            if (r.totals.slips > 0) {
                DailyCard(r.daily)
                GradesCard(r, language)
                SuppliersCard(r, onOpenParty)
            }
            if (r.mills.isNotEmpty()) MillsCard(r)
        }
    }
}

@Composable
private fun InsightsCard(insights: List<Insight>, language: String) {
    SectionCard(title = stringResource(Res.string.insights_section), icon = Icons.Rounded.Lightbulb) {
        if (insights.isEmpty()) {
            Muted(stringResource(Res.string.insights_none))
        }
        insights.forEach { insight ->
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.padding(top = 7.dp).size(8.dp).background(toneColor(insight.tone), CircleShape)
                )
                Spacer(Modifier.width(Space.m))
                Text(insightText(insight, language), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun RatesCard(rates: List<GradeRate>, language: String, onEditRates: () -> Unit) {
    SectionCard(
        title = stringResource(Res.string.insights_rates),
        icon = Icons.Rounded.PriceChange,
        trailing = { TextButton(onClick = onEditRates) { Text(stringResource(Res.string.insights_edit_rates)) } }
    ) {
        if (rates.isEmpty()) {
            Muted(stringResource(Res.string.insights_rates_none))
            return@SectionCard
        }
        Row {
            Header(stringResource(Res.string.insights_col_grade), Modifier.weight(1.6f), TextAlign.Start)
            Header(stringResource(Res.string.insights_col_buy), Modifier.weight(1f))
            Header(stringResource(Res.string.insights_col_sell), Modifier.weight(1f))
            Header(stringResource(Res.string.insights_col_margin), Modifier.weight(1f))
        }
        rates.forEach { rate ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1.6f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            rate.category.displayName(language),
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (rate.sellTrend.size >= 2) {
                            Spacer(Modifier.width(Space.xs))
                            Sparkline(rate.sellTrend, Modifier.width(36.dp).height(14.dp))
                        }
                    }
                    rate.bestMill?.let { m ->
                        Text(
                            stringResource(Res.string.insights_best_mill, m.source, formatRate(m.ratePaise)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                RateCell(rate.buyPaise, rate.buyWeekAgoPaise, Modifier.weight(1f))
                RateCell(rate.sellPaise, rate.sellWeekAgoPaise, Modifier.weight(1f))
                Text(
                    formatRate(rate.marginPaise),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (rate.marginPaise > 0) BrandColors.Due else Paper.KhataRed,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** A rate, with how far it moved since a week ago underneath. */
@Composable
private fun RateCell(paise: Long, weekAgo: Long?, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.End) {
        Text(formatRate(paise), style = MaterialTheme.typography.bodyMedium)
        val change = weekAgo?.let { paise - it } ?: 0
        if (change != 0L) {
            Text(
                (if (change > 0) "▲ " else "▼ ") + formatRate(abs(change)),
                style = MaterialTheme.typography.labelSmall,
                color = if (change > 0) BrandColors.Due else Paper.KhataRed
            )
        }
    }
}

@Composable
private fun MarketCard(r: InsightsReport, onReadRateCard: () -> Unit) {
    SectionCard(
        title = stringResource(Res.string.insights_market),
        icon = Icons.Rounded.Factory,
        trailing = { TextButton(onClick = onReadRateCard) { Text(stringResource(Res.string.insights_read_card)) } }
    ) {
        if (r.market.isEmpty()) Muted(stringResource(Res.string.insights_market_empty))
        r.market.forEach { m ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(m.label, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        listOf(m.source, formatDay(m.day)).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(formatRate(m.ratePaise), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
private fun SummaryCard(r: InsightsReport) {
    val t = r.totals
    val p = r.previous
    SectionCard(
        title = stringResource(Res.string.insights_analysis),
        icon = Icons.Rounded.Analytics,
        trailing = {
            change(t.boughtKg, p.boughtKg)?.let { pct ->
                Text(
                    stringResource(Res.string.insights_vs_before, (if (pct >= 0) "+" else "") + formatPercent(pct), r.days.toString()),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (pct >= 0) BrandColors.Due else Paper.KhataRed
                )
            }
        }
    ) {
        if (t.slips == 0) {
            Muted(stringResource(Res.string.insights_nothing_bought))
        } else {
            ValueRow(stringResource(Res.string.insights_bought), "${weight(t.boughtKg)} · ${formatRupees(t.boughtPaise)}", bold = true)
            ValueRow(stringResource(Res.string.insights_avg_rate), formatRate(t.avgBuyPaise))
            ValueRow(stringResource(Res.string.insights_slips), t.slips.toString())
        }
        if (t.soldPaise > 0) ValueRow(stringResource(Res.string.insights_sold), "${weight(t.soldKg)} · ${formatRupees(t.soldPaise)}")
        if (t.expensesPaise > 0) ValueRow(stringResource(Res.string.insights_expenses), formatRupees(t.expensesPaise), valueColor = Paper.KhataRed)
        if (r.trucksWeighed > 0) {
            ValueRow(
                stringResource(Res.string.insights_truck_profit, r.trucksWeighed.toString()),
                formatRupees(r.truckProfitPaise),
                bold = true,
                valueColor = if (r.truckProfitPaise >= 0) BrandColors.Due else Paper.KhataRed
            )
        }
    }
}

@Composable
private fun DailyCard(daily: List<DayBought>) {
    val peak = daily.maxOfOrNull { it.kg } ?: 0.0
    SectionCard(
        title = stringResource(Res.string.insights_daily),
        icon = Icons.Rounded.BarChart,
        trailing = { Text(weight(peak), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    ) {
        Bars(daily.map { it.kg }, MaterialTheme.colorScheme.primary, Modifier.fillMaxWidth().height(96.dp))
        Row {
            Text(formatDay(daily.first().day), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(formatDay(daily.last().day), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun GradesCard(r: InsightsReport, language: String) {
    val total = r.totals.boughtKg.coerceAtLeast(1.0)
    SectionCard(title = stringResource(Res.string.insights_grades), icon = Icons.Rounded.Category) {
        r.grades.forEach { g ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(g.category.displayName(language), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    g.marginPaise?.let { m ->
                        Text(
                            (if (m >= 0) "+" else "") + formatRate(m) + "/kg",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (m > 0) BrandColors.Due else Paper.KhataRed
                        )
                    }
                }
                AnimatedBar((g.kg / total).toFloat(), BrandColors.Rust.copy(alpha = 0.75f), Modifier.fillMaxWidth(), height = 6.dp)
                Row {
                    Text(
                        "${weight(g.kg)} × ${formatRate(g.avgBuyPaise)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    g.marginTotalPaise?.let {
                        Text(
                            stringResource(Res.string.insights_margin_total, formatRupees(it)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SuppliersCard(r: InsightsReport, onOpenParty: (String) -> Unit) {
    val total = r.totals.boughtKg.coerceAtLeast(1.0)
    SectionCard(title = stringResource(Res.string.insights_suppliers), icon = Icons.Rounded.Groups) {
        r.suppliers.forEach { s ->
            Column(
                Modifier.fillMaxWidth().let { m -> s.partyId?.let { id -> m.clickable { onOpenParty(id) } } ?: m },
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(formatPercent(s.kg / total * 100), style = MaterialTheme.typography.titleSmall)
                }
                AnimatedBar((s.kg / total).toFloat(), Paper.StampBlue.copy(alpha = 0.7f), Modifier.fillMaxWidth(), height = 6.dp)
                Text(
                    stringResource(Res.string.insights_supplier_line, s.slips.toString(), weight(s.kg), formatRupees(s.paise)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MillsCard(r: InsightsReport) {
    SectionCard(title = stringResource(Res.string.insights_mills), icon = Icons.Rounded.Storefront) {
        r.mills.forEachIndexed { i, m ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(m.millName, style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(
                            Res.string.insights_mill_line,
                            m.trucks.toString(),
                            formatPercent(m.avgWeightLossPercent),
                            formatPercent(m.avgDeductionPercent)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    stringResource(Res.string.insights_net_per_kg, formatRate(m.netPerYardKgPaise)),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (i == 0 && r.mills.size > 1) BrandColors.Due else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/** A bar for each day; empty days show as a hairline so the gaps read as gaps. */
@Composable
private fun Bars(values: List<Double>, color: Color, modifier: Modifier) {
    val empty = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        if (values.isEmpty()) return@Canvas
        val peak = values.max().coerceAtLeast(1.0)
        val slot = size.width / values.size
        val gap = (slot * 0.25f).coerceAtMost(4.dp.toPx())
        val bar = (slot - gap).coerceAtLeast(1f)
        values.forEachIndexed { i, v ->
            val x = i * slot + gap / 2
            if (v <= 0) {
                drawRect(empty, Offset(x, size.height - 1.dp.toPx()), Size(bar, 1.dp.toPx()))
            } else {
                val h = (v / peak * size.height).toFloat().coerceAtLeast(2.dp.toPx())
                drawRoundRect(color, Offset(x, size.height - h), Size(bar, h), CornerRadius(2.dp.toPx()))
            }
        }
    }
}

/** A rate's last few weeks as a small line, green if it ended higher than it began. */
@Composable
private fun Sparkline(values: List<Long>, modifier: Modifier) {
    val color = when {
        values.last() > values.first() -> BrandColors.Due
        values.last() < values.first() -> Paper.KhataRed
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Canvas(modifier) {
        val min = values.min()
        val span = (values.max() - min).coerceAtLeast(1)
        val step = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = i * step
            val y = size.height - (v - min).toFloat() / span * size.height
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun Header(text: String, modifier: Modifier, align: TextAlign = TextAlign.End) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
        modifier = modifier
    )
}

@Composable
private fun Muted(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun insightText(insight: Insight, language: String): String {
    val args = insight.args.map { arg ->
        when (arg) {
            is InsightArg.Text -> arg.value
            is InsightArg.Grade -> arg.category.displayName(language)
            is InsightArg.Paise -> formatRupees(arg.value)
            is InsightArg.Rate -> formatRate(arg.value)
            is InsightArg.Kg -> weight(arg.value)
            is InsightArg.Percent -> "${arg.value.roundToInt()}%"
            is InsightArg.Count -> arg.value.toString()
            is InsightArg.Day -> formatDay(arg.value)
        }
    }
    return stringResource(insightString(insight.kind), *args.toTypedArray())
}

private fun insightString(kind: InsightKind): StringResource = when (kind) {
    InsightKind.BUYING_ABOVE_SELLING -> Res.string.insight_buying_above_selling
    InsightKind.THIN_MARGIN -> Res.string.insight_thin_margin
    InsightKind.BEST_GRADE -> Res.string.insight_best_grade
    InsightKind.BUY_NEAR_MILL -> Res.string.insight_buy_near_mill
    InsightKind.MILL_PAYS_MORE -> Res.string.insight_mill_pays_more
    InsightKind.VOLUME_UP -> Res.string.insight_volume_up
    InsightKind.VOLUME_DOWN -> Res.string.insight_volume_down
    InsightKind.BIG_SUPPLIER -> Res.string.insight_big_supplier
    InsightKind.TRUCK_READY -> Res.string.insight_truck_ready
    InsightKind.TRUCK_PACE -> Res.string.insight_truck_pace
    InsightKind.TRUCK_WAITING -> Res.string.insight_truck_waiting
    InsightKind.BEST_MILL -> Res.string.insight_best_mill
    InsightKind.WEIGHT_LOSS -> Res.string.insight_weight_loss
    InsightKind.EXPENSES -> Res.string.insight_expenses
    InsightKind.THEY_OWE -> Res.string.insight_they_owe
    InsightKind.MARKET_ABOVE_SELLING -> Res.string.insight_market_above_selling
    InsightKind.AUCTIONS_CLOSING -> Res.string.insight_auctions_closing
    InsightKind.LEADS_DUE -> Res.string.insight_leads_due
}

private fun toneColor(tone: InsightTone): Color = when (tone) {
    InsightTone.WATCH -> Paper.KhataRed
    InsightTone.GOOD -> BrandColors.Due
    InsightTone.INFO -> Paper.StampBlue
}

/** Tonnes once it's a tonne or more, kg below. */
private fun weight(kg: Double): String = if (abs(kg) >= 1000) formatTons(kg) else formatKg(kg)

/** Percent change from [before] to [now], or null when there's nothing to compare with. */
private fun change(now: Double, before: Double): Double? =
    if (before > 0 && now > 0) (now - before) / before * 100 else null
