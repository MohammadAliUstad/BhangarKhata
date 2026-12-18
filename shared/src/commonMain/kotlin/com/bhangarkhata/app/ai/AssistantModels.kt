package com.bhangarkhata.app.ai

import kotlinx.serialization.Serializable

/** Sent to POST /assistant: the recording (or typed text) and what the yard's books look like now. */
@Serializable
data class AssistantRequest(
    val audioBase64: String? = null,
    val text: String? = null,
    val today: String,
    val language: String,
    val categories: List<CategoryHint>,
    val rates: Map<String, RateHint>,
    val parties: List<PartyHint>,
    val openTrucks: List<TruckHint>,
    val todayTotals: Map<String, Double>,
    /** The request so far when answering the assistant's question; empty for a new request. */
    val conversation: List<AssistantTurn> = emptyList()
)

@Serializable
data class RateHint(val buy: Double, val sell: Double)

/** balance in rupees: > 0 the yard owes them, < 0 they owe the yard. */
@Serializable
data class PartyHint(val name: String, val type: String, val balance: Double)

@Serializable
data class TruckHint(
    val id: String,
    val mill: String,
    val vehicleNo: String,
    val day: String,
    val yardKg: Double,
    val status: String
)

@Serializable
data class AssistantTurn(val role: String, val text: String)

@Serializable
data class AssistantResponse(
    /** DONE, QUESTION, CHAT or NOTHING. */
    val status: String,
    val transcript: String? = null,
    val actions: List<AiAction> = emptyList(),
    val question: AiQuestion? = null,
    val reply: String? = null
)

@Serializable
data class AiQuestion(val text: String, val options: List<String> = emptyList())

@Serializable
data class AiLine(
    val categoryId: String,
    val grossKg: Double,
    val deductionKg: Double = 0.0,
    val ratePerKg: Double? = null
)

@Serializable
data class AiRate(val categoryId: String, val buy: Double? = null, val sell: Double? = null)

/** One thing the assistant understood. Which fields are set depends on [type]. */
@Serializable
data class AiAction(
    /** PURCHASE, COUNTER_SALE, PAYMENT, EXPENSE, TRUCK_LOAD, MILL_WEIGHING or RATE_UPDATE. */
    val type: String,
    val day: String? = null,
    val party: String? = null,
    val lines: List<AiLine> = emptyList(),
    val paidNow: Double? = null,
    val amount: Double? = null,
    val paymentMode: String? = null,
    /** PAID or RECEIVED. */
    val direction: String? = null,
    val expenseKind: String? = null,
    val truckId: String? = null,
    val vehicleNo: String? = null,
    val driver: String? = null,
    val freight: Double? = null,
    val millGrossKg: Double? = null,
    val millDeductionKg: Double? = null,
    val ratePerKg: Double? = null,
    val gstPercent: Double? = null,
    val tdsPercent: Double? = null,
    val rates: List<AiRate> = emptyList(),
    val note: String? = null
)
