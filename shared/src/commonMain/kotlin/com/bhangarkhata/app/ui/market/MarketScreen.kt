package com.bhangarkhata.app.ui.market

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.market_auction_closes
import bhangarkhata.shared.generated.resources.market_auction_closes_in
import bhangarkhata.shared.generated.resources.market_auction_closes_today
import bhangarkhata.shared.generated.resources.market_auction_emd
import bhangarkhata.shared.generated.resources.market_auction_id
import bhangarkhata.shared.generated.resources.market_call
import bhangarkhata.shared.generated.resources.market_email
import bhangarkhata.shared.generated.resources.market_inspection
import bhangarkhata.shared.generated.resources.market_material
import bhangarkhata.shared.generated.resources.market_quantity
import bhangarkhata.shared.generated.resources.market_reserve_price
import bhangarkhata.shared.generated.resources.market_size
import bhangarkhata.shared.generated.resources.market_size_estimated
import bhangarkhata.shared.generated.resources.market_size_estimated_basis
import bhangarkhata.shared.generated.resources.market_value
import bhangarkhata.shared.generated.resources.market_auctions
import bhangarkhata.shared.generated.resources.market_auctions_empty
import bhangarkhata.shared.generated.resources.market_auctions_note
import bhangarkhata.shared.generated.resources.market_empty
import bhangarkhata.shared.generated.resources.market_lead_kind_buyer
import bhangarkhata.shared.generated.resources.market_lead_kind_factory
import bhangarkhata.shared.generated.resources.market_lead_kind_other
import bhangarkhata.shared.generated.resources.market_lead_kind_policy
import bhangarkhata.shared.generated.resources.market_lead_kind_project
import bhangarkhata.shared.generated.resources.market_lead_kind_vehicle
import bhangarkhata.shared.generated.resources.market_leads
import bhangarkhata.shared.generated.resources.market_leads_empty
import bhangarkhata.shared.generated.resources.market_my_leads
import bhangarkhata.shared.generated.resources.market_news
import bhangarkhata.shared.generated.resources.market_open
import bhangarkhata.shared.generated.resources.market_problem_failed
import bhangarkhata.shared.generated.resources.market_problem_not_ready
import bhangarkhata.shared.generated.resources.market_problem_offline
import bhangarkhata.shared.generated.resources.market_rates
import bhangarkhata.shared.generated.resources.market_rates_note
import bhangarkhata.shared.generated.resources.market_refresh
import bhangarkhata.shared.generated.resources.market_save
import bhangarkhata.shared.generated.resources.market_saved
import bhangarkhata.shared.generated.resources.market_title
import bhangarkhata.shared.generated.resources.market_updated
import com.bhangarkhata.app.ai.Auction
import com.bhangarkhata.app.ai.MarketDay
import com.bhangarkhata.app.ai.MarketLead
import com.bhangarkhata.app.ai.ScrapSize
import com.bhangarkhata.app.ai.MarketContact
import com.bhangarkhata.app.core.formatDay
import com.bhangarkhata.app.core.formatDayTime
import com.bhangarkhata.app.core.formatRate
import com.bhangarkhata.app.core.formatRupees
import com.bhangarkhata.app.core.today
import com.bhangarkhata.app.ui.components.RoundIconButton
import com.bhangarkhata.app.ui.components.SectionCard
import com.bhangarkhata.app.ui.components.currentLanguage
import com.bhangarkhata.app.ui.theme.Paper
import com.bhangarkhata.app.ui.theme.Space
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToLong

/**
 * Market today, the fourth tab: scrap rates from the big markets, scrap auctions nearby, business leads and the news that matters.
 * Gathered by the server each morning; auctions and leads save to the family's follow-up list.
 */
@Composable
fun MarketScreen(contentPadding: PaddingValues, onOpenLeads: () -> Unit) {
    val viewModel: MarketViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = currentLanguage()
    val market = state.market

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = Space.l, end = Space.l,
                top = contentPadding.calculateTopPadding() + Space.s,
                bottom = contentPadding.calculateBottomPadding() + Space.xl
            ),
        verticalArrangement = Arrangement.spacedBy(Space.m)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.market_title), style = MaterialTheme.typography.titleLarge)
                market?.takeIf { it.updatedAt > 0 }?.let {
                    Text(
                        stringResource(Res.string.market_updated, formatDayTime(it.updatedAt)),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            RoundIconButton(Icons.Rounded.Checklist, stringResource(Res.string.market_my_leads), onOpenLeads)
            if (state.loading) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            } else {
                RoundIconButton(Icons.Rounded.Refresh, stringResource(Res.string.market_refresh), { viewModel.load(refresh = true) })
            }
        }
        state.problem?.let { problem ->
            Text(
                stringResource(
                    when (problem) {
                        MarketProblem.NOT_READY -> Res.string.market_problem_not_ready
                        MarketProblem.OFFLINE -> Res.string.market_problem_offline
                        MarketProblem.FAILED -> Res.string.market_problem_failed
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
        if (market == null) {
            if (state.loading) {
                Box(Modifier.fillMaxWidth().padding(Space.xl), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                Muted(stringResource(Res.string.market_empty))
            }
            return@Column
        }
        if (market.scrapRates.isNotEmpty()) RatesCard(market)
        AuctionsCard(market.auctions, state.saved, language, viewModel::saveAuction)
        LeadsCard(market.leads, state.saved, language, viewModel::saveLead)
        if (market.news.isNotEmpty()) NewsCard(market, language)
    }
}

@Composable
private fun RatesCard(market: MarketDay) {
    SectionCard(title = stringResource(Res.string.market_rates), icon = Icons.AutoMirrored.Rounded.TrendingUp) {
        market.scrapRates.forEach { r ->
            LinkRow(r.url) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${r.market} · ${r.grade}", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            listOf(r.source, r.day.takeIf { it.isNotBlank() }?.let { formatDay(it) }).filterNotNull().joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(formatRupees(r.perTon * 100) + "/t", style = MaterialTheme.typography.titleSmall)
                        Text(formatRate(r.perTon / 10) + "/kg", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Note(stringResource(Res.string.market_rates_note))
    }
}

@Composable
private fun AuctionsCard(auctions: List<Auction>, saved: Set<String>, language: String, onSave: (Auction, String) -> Unit) {
    SectionCard(title = stringResource(Res.string.market_auctions), icon = Icons.Rounded.Gavel) {
        if (auctions.isEmpty()) Muted(stringResource(Res.string.market_auctions_empty))
        auctions.forEachIndexed { i, a ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(a.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    listOf(a.seller, a.place).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                a.what.pick(language).takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                Details(
                    listOf(
                        a.quantity.takeIf { it.isNotBlank() }?.let { stringResource(Res.string.market_quantity, it) },
                        a.price.takeIf { it.isNotBlank() }?.let { stringResource(Res.string.market_reserve_price, it) },
                        sizeText(a.size, a.quantity),
                        a.auctionId.takeIf { it.isNotBlank() }?.let { stringResource(Res.string.market_auction_id, it) },
                        a.inspection.takeIf { it.isNotBlank() }?.let { stringResource(Res.string.market_inspection, it) }
                    )
                )
                ContactRow(a.contact)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        closingText(a.closes)?.let { (text, soon) ->
                            Text(text, style = MaterialTheme.typography.labelMedium, color = if (soon) Paper.KhataRed else MaterialTheme.colorScheme.onSurface)
                        }
                        if (a.emd.isNotBlank()) {
                            Text(stringResource(Res.string.market_auction_emd, a.emd), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    SaveButton(a.url in saved) { onSave(a, language) }
                    OpenButton(a.url)
                }
            }
        }
        Note(stringResource(Res.string.market_auctions_note))
    }
}

@Composable
private fun LeadsCard(leads: List<MarketLead>, saved: Set<String>, language: String, onSave: (MarketLead, String) -> Unit) {
    SectionCard(title = stringResource(Res.string.market_leads), icon = Icons.Rounded.Storefront) {
        if (leads.isEmpty()) Muted(stringResource(Res.string.market_leads_empty))
        leads.forEachIndexed { i, l ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(l.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    listOf(leadKindLabel(l.kind), l.place).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = Paper.StampBlue
                )
                Text(l.why.pick(language), style = MaterialTheme.typography.bodyMedium)
                Details(
                    listOf(
                        l.quantity.takeIf { it.isNotBlank() }?.let { stringResource(Res.string.market_material, it) },
                        l.value.takeIf { it.isNotBlank() }?.let { stringResource(Res.string.market_value, it) },
                        sizeText(l.size, "")
                    )
                )
                ContactRow(l.contact)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(l.source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    SaveButton(l.url in saved) { onSave(l, language) }
                    OpenButton(l.url)
                }
            }
        }
    }
}

@Composable
private fun NewsCard(market: MarketDay, language: String) {
    SectionCard(title = stringResource(Res.string.market_news), icon = Icons.Rounded.Newspaper) {
        market.news.forEachIndexed { i, n ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            LinkRow(n.url) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(n.summary.pick(language).ifBlank { n.title }, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        listOf(n.source, n.day.takeIf { it.isNotBlank() }?.let { formatDay(it) }).filterNotNull().joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** The facts a notice gave (lot, price, inspection), one to a line; nothing when there are none. */
@Composable
private fun Details(lines: List<String?>) {
    val shown = lines.filterNotNull().filter { it.isNotBlank() }
    if (shown.isEmpty()) return
    Column(Modifier.padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        shown.forEach { Text(it, style = MaterialTheme.typography.labelMedium) }
    }
}

/** Roughly how much scrap, saying when it's a guess; left out when the lot already says it in tonnes. */
@Composable
private fun sizeText(size: ScrapSize, quantity: String): String? {
    if (size.tons <= 0.0) return null
    val tons = if (size.tons >= 10 || size.tons % 1.0 == 0.0) size.tons.roundToLong().toString()
    else ((size.tons * 10).roundToLong() / 10.0).toString()
    return if (size.estimated) {
        if (size.basis.isBlank()) stringResource(Res.string.market_size_estimated, tons)
        else stringResource(Res.string.market_size_estimated_basis, tons, size.basis)
    } else if (quantity.isBlank()) {
        stringResource(Res.string.market_size, tons)
    } else null
}

/** Who to call: the name, then Call and Email buttons when the notice gave a number or an address. */
@Composable
private fun ContactRow(contact: MarketContact) {
    if (contact.isEmpty) return
    val uri = LocalUriHandler.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
        Column(Modifier.weight(1f)) {
            Text(
                listOf(contact.name, contact.phone).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.labelLarge,
                color = Paper.StampBlue
            )
            if (contact.email.isNotBlank()) {
                Text(contact.email, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (contact.phone.isNotBlank()) {
            RoundIconButton(Icons.Rounded.Call, stringResource(Res.string.market_call), {
                runCatching { uri.openUri("tel:" + contact.phone.filter { it.isDigit() || it == '+' }) }
            })
        }
        if (contact.email.isNotBlank()) {
            RoundIconButton(Icons.Rounded.Email, stringResource(Res.string.market_email), {
                runCatching { uri.openUri("mailto:" + contact.email) }
            })
        }
    }
}

/** A row that opens its page in the browser when tapped. */
@Composable
private fun LinkRow(url: String, content: @Composable () -> Unit) {
    val uri = LocalUriHandler.current
    Box(Modifier.fillMaxWidth().clickable(enabled = url.isNotBlank()) { runCatching { uri.openUri(url) } }.padding(vertical = 2.dp)) {
        content()
    }
}

@Composable
private fun OpenButton(url: String) {
    val uri = LocalUriHandler.current
    RoundIconButton(Icons.AutoMirrored.Rounded.OpenInNew, stringResource(Res.string.market_open), { runCatching { uri.openUri(url) } })
}

@Composable
private fun SaveButton(saved: Boolean, onSave: () -> Unit) {
    TextButton(onClick = onSave, enabled = !saved) {
        androidx.compose.material3.Icon(
            if (saved) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkAdd, null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(stringResource(if (saved) Res.string.market_saved else Res.string.market_save))
    }
}

/** "Closes today", "Closes in 3 days" or "Closes 23 Dec", and whether that's soon. */
@Composable
private fun closingText(closes: String): Pair<String, Boolean>? {
    if (closes.isBlank()) return null
    val days = runCatching { LocalDate.parse(today()).daysUntil(LocalDate.parse(closes)) }.getOrNull() ?: return null
    return when {
        days <= 0 -> stringResource(Res.string.market_auction_closes_today) to true
        days <= SOON_DAYS -> stringResource(Res.string.market_auction_closes_in, days.toString()) to true
        else -> stringResource(Res.string.market_auction_closes, formatDay(closes)) to false
    }
}

@Composable
fun leadKindLabel(kind: String): String = stringResource(leadKindString(kind))

private fun leadKindString(kind: String): StringResource = when (kind) {
    "VEHICLE_SCRAPPING" -> Res.string.market_lead_kind_vehicle
    "FACTORY" -> Res.string.market_lead_kind_factory
    "BUYER" -> Res.string.market_lead_kind_buyer
    "PROJECT" -> Res.string.market_lead_kind_project
    "POLICY" -> Res.string.market_lead_kind_policy
    else -> Res.string.market_lead_kind_other
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Muted(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.onSurfaceVariant)
}


private const val SOON_DAYS = 3
