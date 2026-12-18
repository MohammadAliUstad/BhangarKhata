package com.bhangarkhata.app.ui.home

import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Inventory2
import bhangarkhata.shared.generated.resources.home_stock_hint
import bhangarkhata.shared.generated.resources.tab_stock
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import bhangarkhata.shared.generated.resources.home_insights_hint
import bhangarkhata.shared.generated.resources.insights_title
import androidx.compose.ui.unit.sp
import com.bhangarkhata.app.ui.theme.Paper
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PriceChange
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.action_check
import bhangarkhata.shared.generated.resources.home_bought_today
import bhangarkhata.shared.generated.resources.home_cash_in_hand
import bhangarkhata.shared.generated.resources.home_cashbook
import bhangarkhata.shared.generated.resources.home_counter_sale
import bhangarkhata.shared.generated.resources.home_new_purchase
import bhangarkhata.shared.generated.resources.home_new_truck
import bhangarkhata.shared.generated.resources.home_rates
import bhangarkhata.shared.generated.resources.home_rates_carried
import bhangarkhata.shared.generated.resources.home_rates_missing
import bhangarkhata.shared.generated.resources.home_recent
import bhangarkhata.shared.generated.resources.home_slips_count
import bhangarkhata.shared.generated.resources.home_sold_today
import bhangarkhata.shared.generated.resources.home_truck_ready
import bhangarkhata.shared.generated.resources.home_trucks_awaiting
import bhangarkhata.shared.generated.resources.home_yard_stock
import com.bhangarkhata.app.core.formatDay
import com.bhangarkhata.app.core.formatKg
import com.bhangarkhata.app.core.formatRupees
import com.bhangarkhata.app.core.formatTime
import com.bhangarkhata.app.core.formatTons
import com.bhangarkhata.app.domain.displayName
import com.bhangarkhata.app.ui.components.AnimatedBar
import com.bhangarkhata.app.ui.components.AppCard
import com.bhangarkhata.app.ui.components.IconBadge
import com.bhangarkhata.app.ui.components.InitialsAvatar
import com.bhangarkhata.app.ui.components.ListRow
import com.bhangarkhata.app.ui.components.RollingText
import com.bhangarkhata.app.ui.components.SectionHeader
import com.bhangarkhata.app.ui.components.StatTile
import com.bhangarkhata.app.ui.components.currentLanguage
import com.bhangarkhata.app.ui.components.enter
import com.bhangarkhata.app.ui.components.pressClickable
import com.bhangarkhata.app.ui.components.rememberAppearances
import com.bhangarkhata.app.ui.theme.BrandColors
import com.bhangarkhata.app.ui.theme.Radius
import com.bhangarkhata.app.ui.theme.Space
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun HomeScreen(
    contentPadding: PaddingValues,
    onVoicePurchase: () -> Unit,
    onNewPurchase: () -> Unit,
    onCounterSale: () -> Unit,
    onNewTruck: () -> Unit,
    onRates: () -> Unit,
    onCashBook: () -> Unit,
    onOpenPurchase: (String) -> Unit,
    onOpenStock: () -> Unit,
    onOpenTrucks: () -> Unit,
    onInsights: () -> Unit
) {
    val viewModel: HomeViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = currentLanguage()
    val appearances = rememberAppearances()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Space.l, end = Space.l,
            top = contentPadding.calculateTopPadding() + Space.s,
            bottom = contentPadding.calculateBottomPadding() + Space.xl
        ),
        verticalArrangement = Arrangement.spacedBy(Space.m)
    ) {
        if (state.ratesMissing || state.carriedFromDay != null) {
            item(key = "rates-banner") {
                RatesBanner(
                    text = if (state.ratesMissing) stringResource(Res.string.home_rates_missing)
                    else stringResource(Res.string.home_rates_carried, formatDay(state.carriedFromDay.orEmpty())),
                    onClick = onRates,
                    modifier = Modifier.animateItem().enter(0, appearances, "rates-banner")
                )
            }
        }

        item(key = "hero") {
            TodayHero(
                boughtPaise = state.bought.amountPaise,
                boughtSub = formatKg(state.bought.kg) + " · " + stringResource(Res.string.home_slips_count, state.purchaseCount),
                soldPaise = state.sold.amountPaise,
                soldSub = formatKg(state.sold.kg),
                modifier = Modifier.enter(1, appearances, "hero")
            )
        }

        item(key = "insights") {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s), modifier = Modifier.enter(2, appearances, "insights")) {
                LinkCard(Icons.Rounded.Insights, BrandColors.Teal, stringResource(Res.string.insights_title), stringResource(Res.string.home_insights_hint), onInsights)
                LinkCard(Icons.Rounded.Inventory2, BrandColors.Rust, stringResource(Res.string.tab_stock), stringResource(Res.string.home_stock_hint), onOpenStock)
            }
        }

        item(key = "actions") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Space.s),
                modifier = Modifier.enter(2, appearances, "actions")
            ) {
                QuickAction(Icons.AutoMirrored.Rounded.ReceiptLong, stringResource(Res.string.home_new_purchase), BrandColors.Rust, onNewPurchase, Modifier.weight(1f))
                QuickAction(Icons.Rounded.Sell, stringResource(Res.string.home_counter_sale), BrandColors.Due, onCounterSale, Modifier.weight(1f))
                QuickAction(Icons.Rounded.LocalShipping, stringResource(Res.string.home_new_truck), BrandColors.Teal, onNewTruck, Modifier.weight(1f))
            }
        }

        item(key = "tiles") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Space.s),
                modifier = Modifier.enter(3, appearances, "tiles")
            ) {
                StatTile(
                    label = stringResource(Res.string.home_cash_in_hand),
                    value = formatRupees(state.expectedCashPaise),
                    number = state.expectedCashPaise.toDouble(),
                    sub = stringResource(Res.string.home_cashbook),
                    icon = Icons.Rounded.AccountBalanceWallet,
                    tint = BrandColors.Due,
                    onClick = onCashBook,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = stringResource(Res.string.home_rates),
                    value = formatDay(state.day),
                    sub = stringResource(Res.string.action_check),
                    icon = Icons.Rounded.PriceChange,
                    tint = BrandColors.Amber,
                    onClick = onRates,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item(key = "yard") {
            val target = state.settings.truckTargetKg.coerceAtLeast(1.0)
            val progress = (state.ferrousStockKg / target).toFloat().coerceIn(0f, 1f)
            AppCard(
                onClick = onOpenStock,
                modifier = Modifier.fillMaxWidth().enter(4, appearances, "yard")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Rounded.LocalShipping, MaterialTheme.colorScheme.primary, size = 36.dp)
                    Spacer(Modifier.width(Space.m))
                    Text(
                        stringResource(Res.string.home_yard_stock),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (progress >= 1f) BrandColors.Due else MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(Space.m))
                AnimatedBar(
                    progress = progress,
                    color = if (progress >= 1f) BrandColors.Due else MaterialTheme.colorScheme.primary,
                    height = 12.dp
                )
                Spacer(Modifier.height(Space.s))
                Text(
                    stringResource(Res.string.home_truck_ready, formatTons(state.ferrousStockKg), formatTons(target)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (state.trucksAwaitingMill > 0) {
                    Spacer(Modifier.height(Space.s))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .pressClickable(RoundedCornerShape(Radius.s), onClick = onOpenTrucks)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f), RoundedCornerShape(Radius.s))
                            .padding(horizontal = Space.m, vertical = Space.s),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(Res.string.home_trucks_awaiting, state.trucksAwaitingMill, formatRupees(state.millDuePaise)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward, null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (state.recentPurchases.isNotEmpty()) {
            item(key = "recent-h") {
                SectionHeader(stringResource(Res.string.home_recent), Modifier.enter(5, appearances, "recent-h"))
            }
            itemsIndexed(state.recentPurchases, key = { _, p -> p.purchase.id }) { index, p ->
                ListRow(
                    title = p.purchase.partyName,
                    subtitle = p.lines.joinToString(", ") { state.categories[it.categoryId]?.displayName(language) ?: it.categoryId },
                    onClick = { onOpenPurchase(p.purchase.id) },
                    leading = { InitialsAvatar(p.purchase.partyName) },
                    trailingTop = formatRupees(p.purchase.totalPaise),
                    trailingBottom = formatTime(p.purchase.createdAt),
                    modifier = Modifier.animateItem().enter(6 + index, appearances, p.purchase.id)
                )
            }
        }
    }
}

/**
 * Today's page of the khata: a ruled sheet with the red margin, what was bought and sold written
 * in big serif figures.
 */
@Composable
private fun TodayHero(
    boughtPaise: Long,
    boughtSub: String,
    soldPaise: Long,
    soldSub: String,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val rule = colors.outlineVariant
    val margin = Paper.KhataRed.copy(alpha = 0.55f)
    val shape = RoundedCornerShape(Radius.s)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.outline, shape)
            .drawBehind {
                val hair = 1.dp.toPx()
                val step = 28.dp.toPx()
                var y = 44.dp.toPx()
                while (y < size.height) {
                    drawLine(rule, Offset(0f, y), Offset(size.width, y), hair)
                    y += step
                }
                val x = 28.dp.toPx()
                drawLine(margin, Offset(x, 0f), Offset(x, size.height), hair)
                drawLine(margin, Offset(x + 3.dp.toPx(), 0f), Offset(x + 3.dp.toPx(), size.height), hair)
            }
            .padding(start = 44.dp, end = Space.l, top = Space.l, bottom = Space.l)
    ) {
        Row {
            HeroFigure(stringResource(Res.string.home_bought_today), boughtPaise, boughtSub, Modifier.weight(1f))
            Box(
                Modifier
                    .padding(horizontal = Space.m)
                    .width(1.dp)
                    .height(72.dp)
                    .background(colors.outline)
            )
            HeroFigure(stringResource(Res.string.home_sold_today), soldPaise, soldSub, Modifier.weight(1f))
        }
    }
}

@Composable
private fun HeroFigure(label: String, paise: Long, sub: String, modifier: Modifier) {
    Column(modifier) {
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        RollingText(
            formatRupees(paise),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            value = paise.toDouble()
        )
        Text(
            sub,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RatesBanner(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AppCard(
        onClick = onClick,
        containerColor = BrandColors.Warning.copy(alpha = 0.10f),
        border = null,
        shape = RoundedCornerShape(Radius.m),
        contentPadding = Space.m,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.WarningAmber, BrandColors.Warning, size = 36.dp)
            Spacer(Modifier.width(Space.m))
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Text(
                stringResource(Res.string.action_check),
                style = MaterialTheme.typography.labelLarge,
                color = BrandColors.Warning
            )
        }
    }
}

/** A card that opens a page: Rates & insights, Market today. */
@Composable
private fun LinkCard(icon: ImageVector, tint: Color, title: String, hint: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AppCard(
        onClick = onClick,
        shape = RoundedCornerShape(Radius.m),
        contentPadding = Space.m,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, tint, size = 36.dp)
            Spacer(Modifier.width(Space.m))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AppCard(onClick = onClick, modifier = modifier, contentPadding = Space.m, shape = RoundedCornerShape(Radius.m)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            IconBadge(icon, tint, size = 44.dp)
            Spacer(Modifier.height(Space.s))
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 2,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
