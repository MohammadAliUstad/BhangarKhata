package com.bhangarkhata.app.ai

import com.bhangarkhata.app.core.lineAmountPaise
import com.bhangarkhata.app.core.newId
import com.bhangarkhata.app.domain.ExpenseKind
import com.bhangarkhata.app.domain.PaymentMode
import kotlinx.datetime.LocalDate
import kotlin.math.roundToLong

/**
 * Something the assistant understood, as a card the person checks before saving. Every kind can
 * be edited; nothing reaches the books until Save.
 */
sealed interface AssistantDraft {
    val key: String
    val day: String
}

data class DraftLine(
    val categoryId: String,
    val grossKg: Double,
    val deductionKg: Double = 0.0,
    val ratePaise: Long = 0
) {
    val netKg: Double get() = (grossKg - deductionKg).coerceAtLeast(0.0)
    val amountPaise: Long get() = lineAmountPaise(netKg, ratePaise)
}

/** A purchase slip, or a counter sale when [isSale]. */
data class TradeDraft(
    override val key: String,
    override val day: String,
    val isSale: Boolean,
    val partyName: String,
    val lines: List<DraftLine>,
    /** Paid now; null means paid in full (unless [mode] is credit). */
    val paidPaise: Long?,
    val mode: PaymentMode,
    val note: String
) : AssistantDraft {
    val totalPaise: Long get() = lines.sumOf { it.amountPaise }
    val totalKg: Double get() = lines.sumOf { it.netKg }
    val paidNowPaise: Long get() = when {
        mode == PaymentMode.CREDIT -> 0L
        else -> (paidPaise ?: totalPaise).coerceAtMost(totalPaise)
    }
    val balancePaise: Long get() = totalPaise - paidNowPaise
}

data class PaymentDraft(
    override val key: String,
    override val day: String,
    val partyName: String,
    /** True: money came in to the yard. False: the yard paid out. */
    val received: Boolean,
    val amountPaise: Long,
    val mode: PaymentMode,
    val note: String,
    /** A mill's payment for this truck. */
    val truckId: String? = null
) : AssistantDraft

data class ExpenseDraft(
    override val key: String,
    override val day: String,
    val kind: ExpenseKind,
    val amountPaise: Long,
    val mode: PaymentMode,
    val note: String
) : AssistantDraft

data class TruckLoadDraft(
    override val key: String,
    override val day: String,
    val millName: String,
    val vehicleNo: String,
    val driver: String,
    /** Grade and our kata weight; rates come when the mill weighs. */
    val lines: List<DraftLine>,
    val freightPaise: Long,
    val note: String
) : AssistantDraft {
    val totalKg: Double get() = lines.sumOf { it.grossKg }
}

data class WeighingDraft(
    override val key: String,
    override val day: String,
    val truckId: String?,
    val millGrossKg: Double,
    val millDeductionKg: Double,
    val ratePaise: Long,
    val gstPercent: Double,
    val tdsPercent: Double
) : AssistantDraft {
    val netKg: Double get() = (millGrossKg - millDeductionKg).coerceAtLeast(0.0)
    val taxablePaise: Long get() = lineAmountPaise(netKg, ratePaise)
}

data class RateChange(val categoryId: String, val buyPaise: Long?, val sellPaise: Long?)

data class RateDraft(
    override val key: String,
    override val day: String,
    val changes: List<RateChange>
) : AssistantDraft

/** Why a card can't be saved yet. The card shows it in red; tapping the card fixes it. */
enum class DraftProblem { NEEDS_WEIGHT, NEEDS_RATE, NEEDS_AMOUNT, NEEDS_PARTY, NEEDS_TRUCK }

fun AssistantDraft.problem(): DraftProblem? = when (this) {
    is TradeDraft -> when {
        lines.isEmpty() || lines.any { it.grossKg <= 0 } -> DraftProblem.NEEDS_WEIGHT
        lines.any { it.ratePaise <= 0 } -> DraftProblem.NEEDS_RATE
        else -> null
    }
    is PaymentDraft -> when {
        amountPaise <= 0 -> DraftProblem.NEEDS_AMOUNT
        partyName.isBlank() && truckId == null -> DraftProblem.NEEDS_PARTY
        else -> null
    }
    is ExpenseDraft -> if (amountPaise <= 0) DraftProblem.NEEDS_AMOUNT else null
    is TruckLoadDraft -> when {
        millName.isBlank() -> DraftProblem.NEEDS_PARTY
        lines.isEmpty() || lines.any { it.grossKg <= 0 } -> DraftProblem.NEEDS_WEIGHT
        else -> null
    }
    is WeighingDraft -> when {
        truckId == null -> DraftProblem.NEEDS_TRUCK
        millGrossKg <= 0 -> DraftProblem.NEEDS_WEIGHT
        ratePaise <= 0 -> DraftProblem.NEEDS_RATE
        else -> null
    }
    is RateDraft -> if (changes.isEmpty()) DraftProblem.NEEDS_RATE else null
}

/** Rupees as spoken (31.5) to paise. */
internal fun rupeesToPaise(rupees: Double?): Long = rupees?.let { (it * 100).roundToLong() } ?: 0L

/**
 * Turns the server's actions into cards, filling what wasn't said from today's board: a slip line
 * with no rate gets today's buy (or sell) rate, a weighing gets the GST and TDS from Settings.
 */
class AssistantDraftFactory(
    private val today: String,
    private val buyRates: Map<String, Long>,
    private val sellRates: Map<String, Long>,
    private val gstPercent: Double,
    private val tdsPercent: Double
) {
    fun from(actions: List<AiAction>): List<AssistantDraft> = actions.mapNotNull(::from)

    private fun from(a: AiAction): AssistantDraft? {
        val day = a.day?.takeIf { isPastOrToday(it) } ?: today
        val mode = a.paymentMode?.let { m -> PaymentMode.entries.firstOrNull { it.name == m } }
        val note = a.note.orEmpty()
        return when (a.type) {
            "PURCHASE", "COUNTER_SALE" -> {
                val sale = a.type == "COUNTER_SALE"
                val board = if (sale) sellRates else buyRates
                TradeDraft(
                    key = newId(),
                    day = day,
                    isSale = sale,
                    partyName = a.party.orEmpty(),
                    lines = a.lines.map {
                        DraftLine(
                            categoryId = it.categoryId,
                            grossKg = it.grossKg,
                            deductionKg = it.deductionKg,
                            ratePaise = it.ratePerKg?.let(::rupeesToPaise) ?: (board[it.categoryId] ?: 0L)
                        )
                    },
                    paidPaise = a.paidNow?.let(::rupeesToPaise),
                    mode = mode ?: PaymentMode.CASH,
                    note = note
                ).takeIf { it.lines.isNotEmpty() }
            }
            "PAYMENT" -> PaymentDraft(
                key = newId(),
                day = day,
                partyName = a.party.orEmpty(),
                received = a.direction == "RECEIVED",
                amountPaise = rupeesToPaise(a.amount),
                mode = mode?.takeIf { it != PaymentMode.CREDIT } ?: PaymentMode.CASH,
                note = note,
                truckId = a.truckId
            )
            "EXPENSE" -> ExpenseDraft(
                key = newId(),
                day = day,
                kind = ExpenseKind.of(a.expenseKind.orEmpty()),
                amountPaise = rupeesToPaise(a.amount),
                mode = mode?.takeIf { it != PaymentMode.CREDIT } ?: PaymentMode.CASH,
                note = note
            )
            "TRUCK_LOAD" -> TruckLoadDraft(
                key = newId(),
                day = day,
                millName = a.party.orEmpty(),
                vehicleNo = a.vehicleNo.orEmpty().uppercase(),
                driver = a.driver.orEmpty(),
                lines = a.lines.map { DraftLine(categoryId = it.categoryId, grossKg = it.grossKg) },
                freightPaise = rupeesToPaise(a.freight),
                note = note
            ).takeIf { it.lines.isNotEmpty() }
            "MILL_WEIGHING" -> WeighingDraft(
                key = newId(),
                day = day,
                truckId = a.truckId,
                millGrossKg = a.millGrossKg ?: 0.0,
                millDeductionKg = a.millDeductionKg ?: 0.0,
                ratePaise = rupeesToPaise(a.ratePerKg),
                gstPercent = a.gstPercent ?: gstPercent,
                tdsPercent = a.tdsPercent ?: tdsPercent
            )
            "RATE_UPDATE" -> RateDraft(
                key = newId(),
                // Rates are today's board whatever day was said.
                day = today,
                changes = a.rates.map {
                    RateChange(it.categoryId, it.buy?.let(::rupeesToPaise), it.sell?.let(::rupeesToPaise))
                }
            ).takeIf { it.changes.isNotEmpty() }
            else -> null
        }
    }

    /** A spoken day is kept only when it's a real date no later than today. */
    private fun isPastOrToday(day: String): Boolean {
        val date = runCatching { LocalDate.parse(day) }.getOrNull() ?: return false
        return date <= LocalDate.parse(today)
    }
}
