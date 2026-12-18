package com.bhangarkhata.app.ai

import com.bhangarkhata.app.core.today
import com.bhangarkhata.app.data.CatalogRepository
import com.bhangarkhata.app.data.SettingsRepository
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlin.coroutines.cancellation.CancellationException
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@Serializable
data class RateCardRequest(
    val text: String? = null,
    val imageBase64: String? = null,
    val imageMime: String? = null,
    val today: String,
    val categories: List<CategoryHint>
)

@Serializable
data class RateCardItem(
    val label: String,
    val categoryId: String? = null,
    /** As written on the card, in [unit]. */
    val rate: Double,
    val unit: String = "KG",
    val ratePerKg: Double,
    val note: String = ""
)

@Serializable
data class RateCardResponse(
    val source: String = "",
    val day: String = "",
    val items: List<RateCardItem> = emptyList()
)

sealed interface RateCardOutcome {
    data class Read(val card: RateCardResponse) : RateCardOutcome

    /** AI is off in Settings, or the server isn't set up. */
    data object NotReady : RateCardOutcome

    data object Offline : RateCardOutcome

    data object Failed : RateCardOutcome
}

/** Sends a forwarded rate message or rate card photo to POST /rateCard and gets its rates per kg. */
class RateCardService(
    private val config: AiConfig,
    private val catalogRepository: CatalogRepository,
    private val settingsRepository: SettingsRepository
) {
    private val client: HttpClient by lazy { aiHttpClient(requestTimeoutMillis = 60_000) }

    @OptIn(ExperimentalEncodingApi::class)
    suspend fun read(text: String?, imageJpeg: ByteArray?): RateCardOutcome {
        if (!config.isConfigured || !settingsRepository.settings.first().aiEnabled) return RateCardOutcome.NotReady
        val categories = catalogRepository.getAllCategories().filter { it.isActive }.map { c ->
            CategoryHint(
                id = c.id,
                names = (listOf(c.nameEn, c.nameHi, c.nameUr, c.nameMr) + c.keywords.split(","))
                    .map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            )
        }
        val request = RateCardRequest(
            text = text?.trim()?.takeIf { it.isNotEmpty() }?.take(6000),
            imageBase64 = imageJpeg?.let { Base64.encode(it) },
            imageMime = imageJpeg?.let { "image/jpeg" },
            today = today(),
            categories = categories
        )
        return try {
            val response = client.post(config.baseUrl.trimEnd('/') + "/rateCard") {
                contentType(ContentType.Application.Json)
                header("x-app-key", config.appKey)
                setBody(request)
            }
            if (response.status.isSuccess()) RateCardOutcome.Read(response.body()) else RateCardOutcome.Failed
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            RateCardOutcome.Offline
        }
    }
}
