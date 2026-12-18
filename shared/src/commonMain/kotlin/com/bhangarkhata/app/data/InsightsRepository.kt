package com.bhangarkhata.app.data

import com.bhangarkhata.app.ai.MarketDay
import com.bhangarkhata.app.ai.MarketService
import com.bhangarkhata.app.core.dayMinus
import com.bhangarkhata.database.entity.LeadEntity
import com.bhangarkhata.app.domain.CategoryKind
import com.bhangarkhata.app.domain.SaleKind
import com.bhangarkhata.app.domain.TruckStatus
import com.bhangarkhata.database.entity.CategoryEntity
import com.bhangarkhata.database.entity.DailyRateEntity
import com.bhangarkhata.database.entity.MarketRateEntity
import com.bhangarkhata.database.model.PurchaseWithLines
import com.bhangarkhata.database.model.SaleWithLines
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlin.math.abs
import kotlin.math.roundToLong

/** One grade's rates today, how they moved, and the best a mill has quoted for it lately. */
data class GradeRate(
    val category: CategoryEntity,
    val buyPaise: Long,
    val sellPaise: Long,
    /** Rates a week ago, when there were any. */
    val buyWeekAgoPaise: Long?,
    val sellWeekAgoPaise: Long?,
    /** Selling rate day by day, oldest first, for the little trend line. */
    val sellTrend: List<Long>,
    val bestMill: MarketRateEntity?
) {
    val marginPaise: Long get() = sellPaise - buyPaise
}

/** What the yard did over a stretch of days. */
data class PeriodTotals(
    val slips: Int,
    val boughtKg: Double,
    val boughtPaise: Long,
    val soldKg: Double,
    val soldPaise: Long,
    val expensesPaise: Long
) {
    val avgBuyPaise: Long get() = if (boughtKg > 0) (boughtPaise / boughtKg).roundToLong() else 0
}

data class DayBought(val day: String, val kg: Double, val paise: Long)

/** One grade's buying over the period, against today's selling rate. */
data class GradeStat(
    val category: CategoryEntity,
    val kg: Double,
    val paise: Long,
    val sellPaise: Long
) {
    val avgBuyPaise: Long get() = if (kg > 0) (paise / kg).roundToLong() else 0
    /** Per kg, or null without a selling rate. */
    val marginPaise: Long? get() = if (sellPaise > 0 && kg > 0) sellPaise - avgBuyPaise else null
    /** What this material is worth over its cost, sold at today's rate. */
    val marginTotalPaise: Long? get() = marginPaise?.let { (it * kg).roundToLong() }
}

data class SupplierStat(val partyId: String?, val name: String, val slips: Int, val kg: Double, val paise: Long)

enum class InsightTone { GOOD, WATCH, INFO }

/** One finding, in words the screen picks by [kind]; [args] are already formatted where they're numbers. */
data class Insight(val kind: InsightKind, val tone: InsightTone, val args: List<InsightArg>, val categoryId: String? = null)

enum class InsightKind {
    BUYING_ABOVE_SELLING, THIN_MARGIN, BEST_GRADE, BUY_NEAR_MILL, MILL_PAYS_MORE,
    VOLUME_UP, VOLUME_DOWN, BIG_SUPPLIER, TRUCK_READY, TRUCK_PACE, TRUCK_WAITING,
    BEST_MILL, WEIGHT_LOSS, EXPENSES, THEY_OWE,
    MARKET_ABOVE_SELLING, AUCTIONS_CLOSING, LEADS_DUE
}

/** A value to slot into an insight's sentence. Grades carry their category, so the screen can name them in its language. */
sealed interface InsightArg {
    data class Text(val value: String) : InsightArg
    data class Grade(val category: CategoryEntity) : InsightArg
    data class Paise(val value: Long) : InsightArg
    data class Rate(val value: Long) : InsightArg
    data class Kg(val value: Double) : InsightArg
    data class Percent(val value: Double) : InsightArg
    data class Count(val value: Int) : InsightArg
    data class Day(val value: String) : InsightArg
}

data class InsightsReport(
    val day: String,
    val fromDay: String,
    val days: Int,
    val insights: List<Insight>,
    val rates: List<GradeRate>,
    val market: List<MarketRateEntity>,
    val totals: PeriodTotals,
    val previous: PeriodTotals,
    val daily: List<DayBought>,
    val grades: List<GradeStat>,
    val suppliers: List<SupplierStat>,
    val mills: List<MillScore>,
    val truckProfitPaise: Long,
    val trucksWeighed: Int,
    val stockKg: Double,
    val truckTargetKg: Double
)

/**
 * Rates, analysis and insights, all worked out on the phone from the khata itself: nothing is
 * sent anywhere. Updates by itself as slips, rates and trucks change.
 */
class InsightsRepository(
    private val catalogRepository: CatalogRepository,
    private val tradeRepository: TradeRepository,
    private val reportRepository: ReportRepository,
    private val partyRepository: PartyRepository,
    private val cashRepository: CashRepository,
    private val marketRateRepository: MarketRateRepository,
    private val settingsRepository: SettingsRepository,
    private val marketService: MarketService,
    private val leadRepository: LeadRepository
) {
    fun report(day: String, days: Int): Flow<InsightsReport> {
        val from = dayMinus(day, days - 1)
        val prevFrom = dayMinus(day, days * 2 - 1)
        val prevTo = dayMinus(day, days)
        val rateFrom = dayMinus(day, maxOf(days, TREND_DAYS))

        val books = combine(
            tradeRepository.purchasesBetween(prevFrom, day),
            tradeRepository.salesBetween(from, day),
            cashRepository.expensesBetween(from, day),
            cashRepository.expensesBetween(prevFrom, prevTo),
            tradeRepository.salesBetween(prevFrom, prevTo)
        ) { purchases, sales, expenses, prevExpenses, prevSales -> Books(purchases, sales, expenses, prevExpenses, prevSales) }

        val catalog = combine(
            catalogRepository.allCategories,
            catalogRepository.ratesSince(rateFrom),
            marketRateRepository.recent(MARKET_LIMIT),
            settingsRepository.settings
        ) { categories, rates, market, settings -> Catalog(categories, rates, market, settings.truckTargetKg) }

        val yard = combine(
            reportRepository.stock(day),
            reportRepository.truckResults(),
            reportRepository.millScores(),
            partyRepository.partiesWithBalance
        ) { stock, trucks, mills, parties ->
            Yard(
                stockKg = stock.filter { CategoryKind.of(it.category.kind) == CategoryKind.FERROUS }.sumOf { it.kg.coerceAtLeast(0.0) },
                trucks = trucks,
                mills = mills,
                theyOwe = parties.filter { it.balancePaise < 0 }.sortedBy { it.balancePaise }.map { it.party.name to -it.balancePaise }
            )
        }

        return combine(books, catalog, yard, marketService.cached, leadRepository.leads) { b, c, y, market, leads ->
            build(day, from, prevFrom, prevTo, days, b, c, y).let { report ->
                val outside = outsideInsights(day, report.rates, market, leads)
                report.copy(insights = sortByTone(outside + report.insights))
            }
        }
    }

    private fun build(
        day: String, from: String, prevFrom: String, prevTo: String, days: Int,
        b: Books, c: Catalog, y: Yard
    ): InsightsReport {
        val byId = c.categories.associateBy { it.id }
        val now = b.purchases.filter { it.purchase.day >= from }
        val before = b.purchases.filter { it.purchase.day in prevFrom..prevTo }

        // Rates: today's (or the latest before today), a week back, and the trend.
        val ratesByGrade = c.rates.groupBy { it.categoryId }
        val weekAgo = dayMinus(day, 7)
        val market = c.market.filter { it.day >= dayMinus(day, MARKET_DAYS) }
            .distinctBy { it.source.lowercase() to (it.categoryId ?: it.label.lowercase()) }
        val rates = c.categories.filter { it.isActive }.mapNotNull { cat ->
            val history = ratesByGrade[cat.id].orEmpty().filter { it.day <= day }
            val latest = history.lastOrNull() ?: return@mapNotNull null
            val old = history.lastOrNull { it.day <= weekAgo }
            GradeRate(
                category = cat,
                buyPaise = latest.buyRatePaise,
                sellPaise = latest.sellRatePaise,
                buyWeekAgoPaise = old?.buyRatePaise,
                sellWeekAgoPaise = old?.sellRatePaise,
                sellTrend = history.filter { it.day >= dayMinus(day, TREND_DAYS) }.map { it.sellRatePaise },
                bestMill = market.filter { it.categoryId == cat.id }.maxByOrNull { it.ratePaise }
            )
        }
        val sellToday = rates.associate { it.category.id to it.sellPaise }

        val grades = now.flatMap { it.lines }.groupBy { it.categoryId }.mapNotNull { (id, lines) ->
            val cat = byId[id] ?: return@mapNotNull null
            GradeStat(cat, lines.sumOf { it.netKg }, lines.sumOf { it.amountPaise }, sellToday[id] ?: 0)
        }.sortedByDescending { it.kg }

        val suppliers = now.groupBy { it.purchase.partyId ?: it.purchase.partyName.trim().lowercase() }
            .map { (_, group) ->
                SupplierStat(
                    partyId = group.first().purchase.partyId,
                    name = group.first().purchase.partyName,
                    slips = group.size,
                    kg = group.sumOf { p -> p.lines.sumOf { it.netKg } },
                    paise = group.sumOf { it.purchase.totalPaise }
                )
            }
            .sortedByDescending { it.kg }

        val daily = allDays(from, day).map { d ->
            val list = now.filter { it.purchase.day == d }
            DayBought(d, list.sumOf { p -> p.lines.sumOf { it.netKg } }, list.sumOf { it.purchase.totalPaise })
        }

        val totals = totals(now, b.sales, b.expenses)
        val previous = totals(before, b.prevSales, b.prevExpenses)

        val periodTrucks = y.trucks.filter { it.truck.sale.day >= from && it.isWeighed }

        val ferrousBoughtKg = now.flatMap { it.lines }
            .filter { byId[it.categoryId]?.let { c -> CategoryKind.of(c.kind) == CategoryKind.FERROUS } == true }
            .sumOf { it.netKg }

        val insights = insights(
            day = day, days = days, rates = rates, grades = grades, market = market,
            totals = totals, previous = previous, suppliers = suppliers, yard = y,
            truckTargetKg = c.truckTargetKg, ferrousPerDayKg = ferrousBoughtKg / days
        )

        return InsightsReport(
            day = day,
            fromDay = from,
            days = days,
            insights = insights,
            rates = rates,
            market = market.take(MARKET_SHOWN),
            totals = totals,
            previous = previous,
            daily = daily,
            grades = grades,
            suppliers = suppliers.take(SUPPLIERS_SHOWN),
            mills = y.mills,
            truckProfitPaise = periodTrucks.sumOf { it.profitPaise ?: 0 },
            trucksWeighed = periodTrucks.size,
            stockKg = y.stockKg,
            truckTargetKg = c.truckTargetKg
        )
    }

    private fun insights(
        day: String,
        days: Int,
        rates: List<GradeRate>,
        grades: List<GradeStat>,
        market: List<MarketRateEntity>,
        totals: PeriodTotals,
        previous: PeriodTotals,
        suppliers: List<SupplierStat>,
        yard: Yard,
        truckTargetKg: Double,
        ferrousPerDayKg: Double
    ): List<Insight> {
        val out = mutableListOf<Insight>()
        fun add(kind: InsightKind, tone: InsightTone, vararg args: InsightArg, categoryId: String? = null) {
            out += Insight(kind, tone, args.toList(), categoryId)
        }

        // Margins on what was actually bought, against today's selling rate.
        grades.filter { it.kg >= MIN_GRADE_KG }.forEach { g ->
            val m = g.marginPaise ?: return@forEach
            when {
                m < 0 -> add(InsightKind.BUYING_ABOVE_SELLING, InsightTone.WATCH,
                    InsightArg.Grade(g.category), InsightArg.Rate(g.avgBuyPaise), InsightArg.Rate(g.sellPaise), categoryId = g.category.id)
                m < THIN_MARGIN_PAISE -> add(InsightKind.THIN_MARGIN, InsightTone.WATCH,
                    InsightArg.Grade(g.category), InsightArg.Rate(g.avgBuyPaise), InsightArg.Rate(g.sellPaise), InsightArg.Rate(m), categoryId = g.category.id)
            }
        }
        grades.filter { (it.marginTotalPaise ?: 0) > 0 }.maxByOrNull { it.marginTotalPaise ?: 0 }?.let { g ->
            add(InsightKind.BEST_GRADE, InsightTone.GOOD,
                InsightArg.Grade(g.category), InsightArg.Paise(g.marginTotalPaise ?: 0), InsightArg.Kg(g.kg), categoryId = g.category.id)
        }

        // Today's rates against what the mills are quoting.
        rates.forEach { r ->
            val mill = r.bestMill ?: return@forEach
            if (r.buyPaise > 0 && mill.ratePaise - r.buyPaise < THIN_MARGIN_PAISE) {
                add(InsightKind.BUY_NEAR_MILL, InsightTone.WATCH,
                    InsightArg.Grade(r.category), InsightArg.Rate(r.buyPaise), InsightArg.Text(mill.source), InsightArg.Rate(mill.ratePaise),
                    categoryId = r.category.id)
            } else if (r.sellPaise > 0 && mill.ratePaise - r.sellPaise >= MILL_GAP_PAISE) {
                add(InsightKind.MILL_PAYS_MORE, InsightTone.INFO,
                    InsightArg.Text(mill.source), InsightArg.Rate(mill.ratePaise), InsightArg.Grade(r.category), InsightArg.Rate(mill.ratePaise - r.sellPaise),
                    categoryId = r.category.id)
            }
        }

        // Buying against the period before.
        if (previous.boughtKg > 0 && totals.boughtKg > 0) {
            val change = (totals.boughtKg - previous.boughtKg) / previous.boughtKg * 100
            if (abs(change) >= VOLUME_CHANGE_PERCENT) {
                add(if (change > 0) InsightKind.VOLUME_UP else InsightKind.VOLUME_DOWN,
                    if (change > 0) InsightTone.GOOD else InsightTone.WATCH,
                    InsightArg.Percent(abs(change)), InsightArg.Kg(totals.boughtKg), InsightArg.Count(days))
            }
        }

        suppliers.firstOrNull()?.let { s ->
            val share = if (totals.boughtKg > 0) s.kg / totals.boughtKg * 100 else 0.0
            if (suppliers.size >= 3 && share >= BIG_SUPPLIER_PERCENT) {
                add(InsightKind.BIG_SUPPLIER, InsightTone.INFO, InsightArg.Text(s.name), InsightArg.Percent(share))
            }
        }

        // The yard and the next truck.
        if (truckTargetKg > 0) {
            val left = truckTargetKg - yard.stockKg
            if (left <= 0) {
                add(InsightKind.TRUCK_READY, InsightTone.GOOD, InsightArg.Kg(yard.stockKg))
            } else if (ferrousPerDayKg > 0) {
                val daysToFill = kotlin.math.ceil(left / ferrousPerDayKg).toInt()
                add(InsightKind.TRUCK_PACE, InsightTone.INFO, InsightArg.Kg(left), InsightArg.Kg(ferrousPerDayKg), InsightArg.Count(daysToFill))
            }
        }

        val today = LocalDate.parse(day)
        yard.trucks.filter { it.truck.sale.truckStatus != TruckStatus.PAID.name }
            .map { it to runCatching { LocalDate.parse(it.truck.sale.day).daysUntil(today) }.getOrDefault(0) }
            .filter { it.second >= LATE_TRUCK_DAYS }
            .sortedByDescending { it.second }
            .take(MAX_LATE_TRUCKS)
            .forEach { (t, waited) ->
                add(InsightKind.TRUCK_WAITING, InsightTone.WATCH,
                    InsightArg.Text(t.truck.sale.partyName), InsightArg.Text(t.truck.sale.vehicleNo.ifBlank { "#" + t.truck.sale.slipNo }),
                    InsightArg.Count(waited), InsightArg.Paise(t.truck.sale.totalPaise))
            }

        // Which mill really pays best once weight loss and cuts are counted.
        val mills = yard.mills.filter { it.trucks >= 1 && it.netPerYardKgPaise > 0 }
        if (mills.size >= 2) {
            val best = mills.first()
            val next = mills[1]
            val gap = best.netPerYardKgPaise - next.netPerYardKgPaise
            if (gap > 0) {
                add(InsightKind.BEST_MILL, InsightTone.GOOD,
                    InsightArg.Text(best.millName), InsightArg.Rate(gap), InsightArg.Text(next.millName))
            }
        }
        yard.mills.filter { it.avgWeightLossPercent >= WEIGHT_LOSS_PERCENT }.forEach { m ->
            add(InsightKind.WEIGHT_LOSS, InsightTone.WATCH, InsightArg.Text(m.millName), InsightArg.Percent(m.avgWeightLossPercent))
        }

        if (totals.expensesPaise > 0 && totals.boughtKg > 0) {
            add(InsightKind.EXPENSES, InsightTone.INFO,
                InsightArg.Paise(totals.expensesPaise), InsightArg.Rate((totals.expensesPaise / totals.boughtKg).roundToLong()))
        }

        val owed = yard.theyOwe.sumOf { it.second }
        yard.theyOwe.firstOrNull()?.let { (name, paise) ->
            if (owed >= BIG_DUES_PAISE) {
                add(InsightKind.THEY_OWE, InsightTone.INFO,
                    InsightArg.Paise(owed), InsightArg.Count(yard.theyOwe.size), InsightArg.Text(name), InsightArg.Paise(paise))
            }
        }

        // Things to act on first, then the good news, then the rest.
        return sortByTone(out)
    }

    /** Things to act on first, then the good news, then the rest. */
    private fun sortByTone(list: List<Insight>): List<Insight> = list.sortedBy {
        when (it.tone) {
            InsightTone.WATCH -> 0
            InsightTone.GOOD -> 1
            InsightTone.INFO -> 2
        }
    }

    /** What the market page and the follow-up list add: mill rates, auctions. */
    private fun outsideInsights(
        day: String,
        rates: List<GradeRate>,
        market: MarketDay?,
        leads: List<LeadEntity>
    ): List<Insight> {
        val out = mutableListOf<Insight>()
        val today = LocalDate.parse(day)
        fun daysTo(d: String): Int? = runCatching { today.daysUntil(LocalDate.parse(d)) }.getOrNull()

        val due = leads.filter { it.status == LeadStatus.OPEN.name && it.dueDay.isNotBlank() }
            .filter { (daysTo(it.dueDay) ?: 99) in 0..LEAD_DUE_DAYS }
        if (due.isNotEmpty()) {
            out += Insight(InsightKind.LEADS_DUE, InsightTone.WATCH, listOf(InsightArg.Count(due.size), InsightArg.Text(due.first().title)))
        }
        if (market == null) return out

        // Jalna's melting/HMS price from the web, against what the yard sells its heavy scrap for.
        val jalna = market.scrapRates.filter {
            it.market.contains("jalna", ignoreCase = true) &&
                listOf("melting", "hms", "heavy").any { g -> it.grade.contains(g, ignoreCase = true) }
        }
        val heavy = rates.firstOrNull { it.category.id == HEAVY_GRADE && it.sellPaise > 0 }
        if (jalna.isNotEmpty() && heavy != null) {
            val perKgPaise = jalna.map { it.perTon / 10 }.average().roundToLong()
            if (perKgPaise - heavy.sellPaise >= MARKET_GAP_PAISE) {
                out += Insight(
                    InsightKind.MARKET_ABOVE_SELLING, InsightTone.INFO,
                    listOf(InsightArg.Rate(perKgPaise), InsightArg.Grade(heavy.category), InsightArg.Rate(heavy.sellPaise)),
                    categoryId = heavy.category.id
                )
            }
        }

        val closing = market.auctions.filter { it.closes.isNotBlank() && (daysTo(it.closes) ?: 99) in 0..AUCTION_SOON_DAYS }
        if (closing.isNotEmpty()) {
            out += Insight(InsightKind.AUCTIONS_CLOSING, InsightTone.WATCH, listOf(InsightArg.Count(closing.size), InsightArg.Text(closing.first().title)))
        }
        return out
    }

    private fun totals(purchases: List<PurchaseWithLines>, sales: List<SaleWithLines>, expensesPaise: Long) = PeriodTotals(
        slips = purchases.size,
        boughtKg = purchases.sumOf { p -> p.lines.sumOf { it.netKg } },
        boughtPaise = purchases.sumOf { it.purchase.totalPaise },
        soldKg = sales.sumOf { s -> s.lines.sumOf { it.netKg } },
        // A weighed truck earned its taxable value (GST isn't ours); anything else, what the slip says.
        soldPaise = sales.sumOf { s ->
            val weighedTruck = s.sale.kind == SaleKind.TRUCK.name && s.sale.truckStatus != TruckStatus.LOADED.name
            if (weighedTruck) s.sale.taxablePaise else s.lines.sumOf { it.amountPaise }
        },
        expensesPaise = expensesPaise
    )

    private fun allDays(from: String, to: String): List<String> {
        val start = LocalDate.parse(from)
        val count = start.daysUntil(LocalDate.parse(to))
        return (count downTo 0).map { dayMinus(to, it) }
    }

    private class Books(
        val purchases: List<PurchaseWithLines>,
        val sales: List<SaleWithLines>,
        val expenses: Long,
        val prevExpenses: Long,
        val prevSales: List<SaleWithLines>
    )

    private class Catalog(
        val categories: List<CategoryEntity>,
        val rates: List<DailyRateEntity>,
        val market: List<MarketRateEntity>,
        val truckTargetKg: Double
    )

    private class Yard(
        val stockKg: Double,
        val trucks: List<TruckResult>,
        val mills: List<MillScore>,
        val theyOwe: List<Pair<String, Long>>
    )

    private companion object {
        const val TREND_DAYS = 30
        const val MARKET_DAYS = 14
        const val MARKET_LIMIT = 300
        const val MARKET_SHOWN = 12
        const val SUPPLIERS_SHOWN = 5
        const val MIN_GRADE_KG = 100.0
        const val THIN_MARGIN_PAISE = 100L
        const val MILL_GAP_PAISE = 50L
        const val VOLUME_CHANGE_PERCENT = 15.0
        const val BIG_SUPPLIER_PERCENT = 35.0
        const val LATE_TRUCK_DAYS = 10
        const val MAX_LATE_TRUCKS = 3
        const val WEIGHT_LOSS_PERCENT = 2.0
        const val BIG_DUES_PAISE = 10_000_00L
        const val LEAD_DUE_DAYS = 2
        const val HEAVY_GRADE = "jada"
        const val MARKET_GAP_PAISE = 100L
        const val AUCTION_SOON_DAYS = 3
    }
}
