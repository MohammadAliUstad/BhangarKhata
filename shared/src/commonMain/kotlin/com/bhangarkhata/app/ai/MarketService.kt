package com.bhangarkhata.app.ai

import com.bhangarkhata.app.data.SettingsRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlin.coroutines.cancellation.CancellationException

/** Text in the three languages the app speaks. */
@Serializable
data class Localised(val en: String = "", val hi: String = "", val ur: String = "") {
    fun pick(language: String): String = when (language) {
        "hi" -> hi
        "ur" -> ur
        else -> en
    }.ifBlank { en }
}

@Serializable
data class ScrapRate(
    val market: String = "",
    val grade: String = "",
    val perTon: Long = 0,
    val day: String = "",
    val url: String = "",
    val source: String = ""
)

/** Who to call; only what the notice or the company's own listing gave. */
@Serializable
data class MarketContact(val name: String = "", val phone: String = "", val email: String = "") {
    val isEmpty: Boolean get() = name.isBlank() && phone.isBlank() && email.isBlank()
}

/** Roughly how many tonnes of scrap; [estimated] when worked out from counts or sizes, as [basis] says. */
@Serializable
data class ScrapSize(val tons: Double = 0.0, val estimated: Boolean = false, val basis: String = "")

@Serializable
data class Auction(
    val title: String = "",
    val seller: String = "",
    val place: String = "",
    /** YYYY-MM-DD, or "" when the listing didn't say. */
    val closes: String = "",
    val emd: String = "",
    val material: String = "",
    val what: Localised = Localised(),
    /** The lot as the notice gives it ("25 MT", "14 buses"). */
    val quantity: String = "",
    /** Reserve, upset or starting price as written. */
    val price: String = "",
    val auctionId: String = "",
    val inspection: String = "",
    val size: ScrapSize = ScrapSize(),
    val contact: MarketContact = MarketContact(),
    val url: String = "",
    val source: String = ""
)

@Serializable
data class MarketLead(
    val title: String = "",
    val place: String = "",
    val kind: String = "OTHER",
    val why: Localised = Localised(),
    /** Scrap or material named, as written. */
    val quantity: String = "",
    /** A price, budget or deal value named, as written. */
    val value: String = "",
    val size: ScrapSize = ScrapSize(),
    val contact: MarketContact = MarketContact(),
    val url: String = "",
    val source: String = ""
)

@Serializable
data class NewsItem(
    val title: String = "",
    val summary: Localised = Localised(),
    val url: String = "",
    val source: String = "",
    val day: String = ""
)

/** The market page the server gathers every morning. */
@Serializable
data class MarketDay(
    val day: String = "",
    val updatedAt: Long = 0,
    val scrapRates: List<ScrapRate> = emptyList(),
    val auctions: List<Auction> = emptyList(),
    val leads: List<MarketLead> = emptyList(),
    val news: List<NewsItem> = emptyList()
)

sealed interface MarketOutcome {
    data class Loaded(val market: MarketDay) : MarketOutcome
    data object NotReady : MarketOutcome
    data object Offline : MarketOutcome
    data object Failed : MarketOutcome
}

/**
 * The market page: what the server gathered this morning (GET /market), kept on the phone so it
 * still shows with no signal. Asking for a refresh makes the server gather again if its page is a
 * few hours old.
 */
class MarketService(
    private val config: AiConfig,
    private val settingsRepository: SettingsRepository
) {
    private val client: HttpClient by lazy { aiHttpClient(requestTimeoutMillis = 300_000) }

    /** The last page this phone got, or null before the first. */
    val cached: Flow<MarketDay?> = settingsRepository.marketJson.map { json ->
        json?.let { runCatching { aiJson.decodeFromString(MarketDay.serializer(), it) }.getOrNull() }
    }

    suspend fun load(refresh: Boolean): MarketOutcome {
        if (!config.isConfigured) return MarketOutcome.NotReady
        return try {
            val response = client.get(config.baseUrl.trimEnd('/') + "/market") {
                header("x-app-key", config.appKey)
                if (refresh) parameter("refresh", "1")
            }
            if (!response.status.isSuccess()) return MarketOutcome.Failed
            val text = response.bodyAsText()
            val market = aiJson.decodeFromString(MarketDay.serializer(), text)
            settingsRepository.saveMarket(text)
            MarketOutcome.Loaded(market)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            MarketOutcome.Offline
        }
    }
}
