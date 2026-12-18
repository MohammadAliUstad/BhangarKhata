package com.bhangarkhata.app.ai

import com.bhangarkhata.app.data.AppSettings
import com.bhangarkhata.app.data.CatalogRepository
import com.bhangarkhata.app.data.PartyRepository
import com.bhangarkhata.app.data.RatePair
import com.bhangarkhata.app.data.SettingsRepository
import com.bhangarkhata.database.entity.CategoryEntity
import com.bhangarkhata.database.entity.PartyEntity
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlin.coroutines.cancellation.CancellationException
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

enum class VoiceMode { BUY, SELL }

/**
 * Turns what was said at the kata into slip lines.
 *
 * With the AI server set up and switched on, the phone records the audio itself and the server
 * does the rest: Soniox hears it, Gemini reads it into a slip (the same pair Mynt uses). Without
 * the server, the phone's own speech recogniser gives text and [LocalVoiceParser] reads it.
 */
class VoiceEntryService(
    private val config: AiConfig,
    private val catalogRepository: CatalogRepository,
    private val partyRepository: PartyRepository,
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

    /** True when slips should be recorded and sent to the server rather than heard by the phone. */
    fun usesServer(settings: AppSettings): Boolean = settings.aiEnabled && config.isConfigured

    /** Reads text the phone already heard. Tries the server's Gemini step, then the local parser. */
    suspend fun parse(transcript: String, mode: VoiceMode, rates: Map<String, RatePair>): ParsedEntry {
        val categories = activeCategories()
        val parties = partyRepository.getAll()
        if (usesServer(settingsRepository.settings.first())) {
            try {
                val remote = callServer(request(mode, categories, parties, rates, transcript = transcript), categories)
                if (remote is ServerResult.Parsed && remote.entry.lines.isNotEmpty()) return remote.entry
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // No signal at the yard, server down, bad key: the local parser still gives an answer.
            }
        }
        return localParser.parse(transcript, categories, parties)
    }

    /**
     * Sends recorded audio (16 kHz mono 16-bit PCM) to the server. Returns null when the server
     * couldn't be reached or couldn't hear anything; the screen then falls back to the phone's
     * own voice typing. When Soniox heard the words but Gemini failed, the local parser reads them.
     */
    @OptIn(ExperimentalEncodingApi::class)
    suspend fun parseAudio(pcm: ByteArray, mode: VoiceMode, rates: Map<String, RatePair>): ParsedEntry? {
        val categories = activeCategories()
        val parties = partyRepository.getAll()
        val result = try {
            callServer(request(mode, categories, parties, rates, audioBase64 = Base64.encode(pcm)), categories)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        return when (result) {
            is ServerResult.Parsed -> result.entry
            is ServerResult.HeardOnly -> localParser.parse(result.transcript, categories, parties)
                .copy(transcript = result.transcript)
            null -> null
        }
    }

    private suspend fun activeCategories(): List<CategoryEntity> =
        catalogRepository.getAllCategories().filter { it.isActive }

    private fun request(
        mode: VoiceMode,
        categories: List<CategoryEntity>,
        parties: List<PartyEntity>,
        rates: Map<String, RatePair>,
        transcript: String? = null,
        audioBase64: String? = null
    ) = VoiceEntryRequest(
        audioBase64 = audioBase64,
        transcript = transcript,
        mode = mode.name,
        categories = categories.map { c ->
            CategoryHint(
                id = c.id,
                names = (listOf(c.nameEn, c.nameMr, c.nameHi, c.nameUr) + c.keywords.split(","))
                    .map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            )
        },
        parties = parties.map { it.name }.take(MAX_PARTY_HINTS),
        rates = rates.mapValues { (_, pair) ->
            (if (mode == VoiceMode.BUY) pair.buyPaise else pair.sellPaise) / 100.0
        }.filterValues { it > 0 }
    )

    private sealed interface ServerResult {
        data class Parsed(val entry: ParsedEntry) : ServerResult
        data class HeardOnly(val transcript: String) : ServerResult
    }

    private suspend fun callServer(request: VoiceEntryRequest, categories: List<CategoryEntity>): ServerResult? {
        val response: HttpResponse = client.post(config.baseUrl.trimEnd('/') + "/voiceEntry") {
            contentType(ContentType.Application.Json)
            header("x-app-key", config.appKey)
            timeout { requestTimeoutMillis = 90_000 }
            setBody(request)
        }
        if (!response.status.isSuccess()) {
            val heard = runCatching { response.body<VoiceEntryError>().transcript }.getOrNull()
            return heard?.takeIf { it.isNotBlank() }?.let { ServerResult.HeardOnly(it) }
        }
        val parsed: ParsedEntry = response.body()
        val validIds = categories.map { it.id }.toSet()
        return ServerResult.Parsed(
            parsed.copy(
                lines = parsed.lines.filter { it.categoryId in validIds && it.grossKg > 0 },
                engine = "ai"
            )
        )
    }

    private companion object {
        const val MAX_PARTY_HINTS = 300
    }
}
