package com.bhangarkhata.app.ai

import com.bhangarkhata.app.core.today
import com.bhangarkhata.app.data.CashRepository
import com.bhangarkhata.app.data.CatalogRepository
import com.bhangarkhata.app.data.MillWeighing
import com.bhangarkhata.app.data.PartyRepository
import com.bhangarkhata.app.data.RatePair
import com.bhangarkhata.app.data.ReportRepository
import com.bhangarkhata.app.data.SettingsRepository
import com.bhangarkhata.app.data.SlipDraft
import com.bhangarkhata.app.data.TradeRepository
import com.bhangarkhata.app.data.TruckDraft
import com.bhangarkhata.app.data.LineInput
import com.bhangarkhata.app.domain.Direction
import com.bhangarkhata.app.domain.EntrySource
import com.bhangarkhata.app.domain.PartyType
import com.bhangarkhata.app.domain.TruckStatus
import com.bhangarkhata.database.entity.CategoryEntity
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlin.coroutines.cancellation.CancellationException
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** How a request to the assistant went. */
sealed interface AssistantOutcome {
    data class Replied(val response: AssistantResponse) : AssistantOutcome

    /** The server couldn't be reached (no signal at the yard, server down). */
    data object Offline : AssistantOutcome

    /** The server heard the words but couldn't read them; [transcript] may still be useful. */
    data class Failed(val transcript: String?) : AssistantOutcome
}

/**
 * Talks to POST /assistant. Each request carries what the assistant needs to read the books
 * right: the grades, today's rates, party names with balances, the trucks still at mills, and
 * today's totals.
 */
class AssistantService(
    private val config: AiConfig,
    private val catalogRepository: CatalogRepository,
    private val partyRepository: PartyRepository,
    private val tradeRepository: TradeRepository,
    private val reportRepository: ReportRepository,
    private val settingsRepository: SettingsRepository,
    private val localParser: LocalVoiceParser
) {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    private val client: HttpClient by lazy {
        HttpClient {
            install(ContentNegotiation) { json(json) }
            install(HttpTimeout) {
                connectTimeoutMillis = 10_000
                requestTimeoutMillis = 90_000
            }
            expectSuccess = false
        }
    }

    /** True when the assistant can use the server (set up, and AI on in Settings). */
    suspend fun serverReady(): Boolean = config.isConfigured && settingsRepository.settings.first().aiEnabled

    suspend fun activeCategories(): List<CategoryEntity> = catalogRepository.getAllCategories().filter { it.isActive }

    suspend fun rates(): Map<String, RatePair> = catalogRepository.ratesForDay(today()).first()

    /** Trucks that left the yard and aren't fully paid: what a weighing or mill payment can be for. */
    suspend fun openTrucks(): List<TruckHint> = reportRepository.truckResults().first()
        .filter { it.truck.sale.truckStatus != TruckStatus.PAID.name }
        .sortedByDescending { it.truck.sale.createdAt }
        .take(MAX_TRUCKS)
        .map {
            val sale = it.truck.sale
            TruckHint(
                id = sale.id,
                mill = sale.partyName,
                vehicleNo = sale.vehicleNo,
                day = sale.day,
                yardKg = it.yardKg,
                status = sale.truckStatus
            )
        }

    @OptIn(ExperimentalEncodingApi::class)
    suspend fun ask(
        audio: ByteArray?,
        text: String?,
        conversation: List<AssistantTurn>,
        language: String
    ): AssistantOutcome {
        val day = today()
        val categories = activeCategories()
        val rates = rates()
        val purchases = tradeRepository.purchaseDayTotals(day).first()
        val sales = tradeRepository.saleDayTotals(day).first()
        val request = AssistantRequest(
            audioBase64 = audio?.let { Base64.encode(it) },
            text = text,
            today = day,
            language = language,
            categories = categories.map { c ->
                CategoryHint(
                    id = c.id,
                    names = (listOf(c.nameEn, c.nameMr, c.nameHi, c.nameUr) + c.keywords.split(","))
                        .map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                )
            },
            rates = rates.filterValues { it.buyPaise > 0 || it.sellPaise > 0 }
                .mapValues { (_, r) -> RateHint(buy = r.buyPaise / 100.0, sell = r.sellPaise / 100.0) },
            parties = partyRepository.partiesWithBalance.first()
                .sortedByDescending { it.lastActivityAt ?: it.party.createdAt }
                .take(MAX_PARTIES)
                .map { PartyHint(it.party.name, it.party.type, it.balancePaise / 100.0) },
            openTrucks = openTrucks(),
            todayTotals = mapOf(
                "purchasedKg" to purchases.kg,
                "purchasedRupees" to purchases.amountPaise / 100.0,
                "soldKg" to sales.kg,
                "soldRupees" to sales.amountPaise / 100.0
            ),
            conversation = conversation
        )
        return try {
            val response = client.post(config.baseUrl.trimEnd('/') + "/assistant") {
                contentType(ContentType.Application.Json)
                header("x-app-key", config.appKey)
                setBody(request)
            }
            if (response.status.isSuccess()) {
                AssistantOutcome.Replied(response.body())
            } else {
                AssistantOutcome.Failed(runCatching { response.body<VoiceEntryError>().transcript }.getOrNull())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            AssistantOutcome.Offline
        }
    }

    /**
     * Without the server: the phone's own parser reads [text] as a purchase slip, the commonest
     * thing said at the kata.
     */
    suspend fun parseOffline(text: String): List<AiAction> {
        val parsed = localParser.parse(text, activeCategories(), partyRepository.getAll())
        if (parsed.lines.isEmpty()) return emptyList()
        return listOf(
            AiAction(
                type = "PURCHASE",
                party = parsed.partyName,
                lines = parsed.lines.map { AiLine(it.categoryId, it.grossKg, it.deductionKg, it.ratePerKg) },
                paidNow = parsed.paidAmount,
                paymentMode = parsed.paymentMode,
                note = parsed.notes
            )
        )
    }

    private companion object {
        const val MAX_PARTIES = 300
        const val MAX_TRUCKS = 30
    }
}

/** Writes checked cards into the books, each through the same repository its own screen uses. */
class AssistantSaver(
    private val tradeRepository: TradeRepository,
    private val cashRepository: CashRepository,
    private val partyRepository: PartyRepository,
    private val catalogRepository: CatalogRepository
) {
    /** Saves every card and returns how many were saved. Cards with a problem are skipped. */
    suspend fun saveAll(drafts: List<AssistantDraft>): Int {
        var saved = 0
        for (draft in drafts) {
            if (draft.problem() != null) continue
            save(draft)
            saved++
        }
        return saved
    }

    private suspend fun save(draft: AssistantDraft) {
        when (draft) {
            is TradeDraft -> {
                val party = draft.partyName.takeIf { it.isNotBlank() }
                    ?.let { partyRepository.findOrCreate(it, if (draft.isSale) PartyType.BUYER else PartyType.SELLER) }
                val slip = SlipDraft(
                    id = null,
                    day = draft.day,
                    partyId = party?.id,
                    partyName = party?.name ?: "",
                    lines = draft.lines.map { LineInput(it.categoryId, it.grossKg, it.deductionKg, it.ratePaise) },
                    paidNowPaise = draft.paidNowPaise,
                    mode = draft.mode,
                    notes = draft.note,
                    source = EntrySource.VOICE
                )
                if (draft.isSale) tradeRepository.saveCounterSale(slip) else tradeRepository.savePurchase(slip)
            }
            is PaymentDraft -> {
                val truck = draft.truckId?.let { tradeRepository.getSale(it)?.sale }
                val party = when {
                    truck != null && draft.partyName.isBlank() -> null
                    else -> partyRepository.findOrCreate(
                        draft.partyName,
                        if (draft.received) PartyType.BUYER else PartyType.SELLER
                    )
                }
                cashRepository.addPayment(
                    partyId = party?.id ?: truck?.partyId,
                    partyName = party?.name ?: truck?.partyName.orEmpty(),
                    day = draft.day,
                    amountPaise = draft.amountPaise,
                    direction = if (draft.received) Direction.IN else Direction.OUT,
                    mode = draft.mode,
                    note = draft.note,
                    saleId = truck?.takeIf { draft.received }?.id
                )
                if (truck != null && draft.received) settleTruck(truck.id)
            }
            is ExpenseDraft -> cashRepository.addExpense(draft.day, draft.kind, draft.amountPaise, draft.mode, draft.note)
            is TruckLoadDraft -> {
                val mill = partyRepository.findOrCreate(draft.millName, PartyType.MILL)
                tradeRepository.saveTruck(
                    TruckDraft(
                        id = null,
                        day = draft.day,
                        millId = mill.id,
                        millName = mill.name,
                        vehicleNo = draft.vehicleNo,
                        driverName = draft.driver,
                        lines = draft.lines.map { it.categoryId to it.grossKg },
                        freightPaise = draft.freightPaise,
                        otherCostPaise = 0,
                        notes = draft.note
                    )
                )
            }
            is WeighingDraft -> {
                val truckId = draft.truckId ?: return
                val sale = tradeRepository.getSale(truckId)?.sale ?: return
                tradeRepository.recordMillWeighing(
                    truckId,
                    MillWeighing(
                        millGrossKg = draft.millGrossKg,
                        millDeductionKg = draft.millDeductionKg,
                        ratePaise = draft.ratePaise,
                        gstPercent = draft.gstPercent,
                        tdsPercent = draft.tdsPercent,
                        freightPaise = sale.freightPaise,
                        otherCostPaise = sale.otherCostPaise
                    )
                )
                settleTruck(truckId)
            }
            is RateDraft -> {
                val current = catalogRepository.ratesForDay(draft.day).first()
                val merged = current.toMutableMap()
                draft.changes.forEach { c ->
                    val old = merged[c.categoryId] ?: RatePair(0, 0)
                    merged[c.categoryId] = RatePair(c.buyPaise ?: old.buyPaise, c.sellPaise ?: old.sellPaise)
                }
                catalogRepository.saveRates(draft.day, merged)
            }
        }
    }

    /** As on the truck screen: a weighed truck whose money has all come in is PAID. */
    private suspend fun settleTruck(truckId: String) {
        val sale = tradeRepository.getSale(truckId)?.sale ?: return
        if (sale.truckStatus == TruckStatus.LOADED.name) return
        val received = cashRepository.paymentsForSale(truckId).first()
            .filter { it.direction == Direction.IN.name }.sumOf { it.amountPaise }
        val target = if (received >= sale.totalPaise && sale.totalPaise > 0) TruckStatus.PAID else TruckStatus.WEIGHED
        if (sale.truckStatus != target.name) tradeRepository.setTruckStatus(truckId, target)
    }
}
