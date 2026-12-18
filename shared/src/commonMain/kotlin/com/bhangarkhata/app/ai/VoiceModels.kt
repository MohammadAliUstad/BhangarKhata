package com.bhangarkhata.app.ai

import kotlinx.serialization.Serializable

/** Where the AI server lives. Blank baseUrl means "no server": only the on-device parser runs. */
data class AiConfig(val baseUrl: String, val appKey: String) {
    val isConfigured: Boolean get() = baseUrl.isNotBlank()
}

@Serializable
data class CategoryHint(
    val id: String,
    val names: List<String>
)

/** Sent to POST /voiceEntry: recorded audio (Soniox hears it) or text the phone already heard. */
@Serializable
data class VoiceEntryRequest(
    /** 16 kHz mono 16-bit PCM, base64. */
    val audioBase64: String? = null,
    val transcript: String? = null,
    /** BUY for a purchase slip, SELL for a counter sale. */
    val mode: String,
    val categories: List<CategoryHint>,
    val parties: List<String>,
    /** Today's rate per kg in rupees, by category id, so the model can tell a rate from a weight. */
    val rates: Map<String, Double>
)

/** The server's answer when it heard the audio but could not parse it: the words alone. */
@Serializable
data class VoiceEntryError(val error: String? = null, val transcript: String? = null)

@Serializable
data class ParsedLine(
    val categoryId: String,
    val grossKg: Double,
    val deductionKg: Double = 0.0,
    val ratePerKg: Double? = null
)

@Serializable
data class ParsedEntry(
    val partyName: String? = null,
    val lines: List<ParsedLine> = emptyList(),
    val paidAmount: Double? = null,
    /** CASH, UPI, BANK, CHEQUE or CREDIT. */
    val paymentMode: String? = null,
    val notes: String? = null,
    /** What Soniox heard, when the server transcribed recorded audio. */
    val transcript: String? = null,
    /** "ai" when the server parsed it, "local" when the on-device parser did. */
    val engine: String = "local"
)
