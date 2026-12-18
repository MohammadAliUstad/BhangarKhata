package com.bhangarkhata.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

data class AppSettings(
    val businessName: String = "",
    val businessPhone: String = "",
    /** Printed under the name on receipts: the yard's address, GSTIN, anything else. */
    val businessAddress: String = "",
    /** A full Eicher load. The stock screen counts up to this. */
    val truckTargetKg: Double = 7000.0,
    /** Speech-recognition language: hi-IN, ur-IN or en-IN. */
    val voiceLanguage: String = "hi-IN",
    val gstPercent: Double = 18.0,
    val tdsPercent: Double = 2.0,
    val aiEnabled: Boolean = true
)

class SettingsRepository(private val dataStore: DataStore<Preferences>) {
    val settings: Flow<AppSettings> = dataStore.data.map { p ->
        val defaults = AppSettings()
        AppSettings(
            businessName = p[BUSINESS_NAME] ?: defaults.businessName,
            businessPhone = p[BUSINESS_PHONE] ?: defaults.businessPhone,
            businessAddress = p[BUSINESS_ADDRESS] ?: defaults.businessAddress,
            truckTargetKg = p[TRUCK_TARGET_KG] ?: defaults.truckTargetKg,
            // Marathi was dropped; anyone who had it set now hears Hindi.
            voiceLanguage = p[VOICE_LANGUAGE]?.takeIf { it in VOICE_LANGUAGES } ?: defaults.voiceLanguage,
            gstPercent = p[GST_PERCENT] ?: defaults.gstPercent,
            tdsPercent = p[TDS_PERCENT] ?: defaults.tdsPercent,
            aiEnabled = p[AI_ENABLED] ?: defaults.aiEnabled
        )
    }

    suspend fun update(settings: AppSettings) {
        dataStore.edit { p ->
            p[BUSINESS_NAME] = settings.businessName.trim()
            p[BUSINESS_PHONE] = settings.businessPhone.trim()
            p[BUSINESS_ADDRESS] = settings.businessAddress.trim()
            p[TRUCK_TARGET_KG] = settings.truckTargetKg
            p[VOICE_LANGUAGE] = settings.voiceLanguage
            p[GST_PERCENT] = settings.gstPercent
            p[TDS_PERCENT] = settings.tdsPercent
            p[AI_ENABLED] = settings.aiEnabled
        }
    }

    /** The shop or yard photo printed at the top of receipts, as JPEG bytes; null when none is set. */
    @OptIn(ExperimentalEncodingApi::class)
    val logo: Flow<ByteArray?> = dataStore.data
        .map { it[LOGO] }
        .distinctUntilChanged()
        .map { encoded -> encoded?.let { runCatching { Base64.decode(it) }.getOrNull() } }

    @OptIn(ExperimentalEncodingApi::class)
    suspend fun setLogo(jpeg: ByteArray?) {
        dataStore.edit { p -> if (jpeg == null) p.remove(LOGO) else p[LOGO] = Base64.encode(jpeg) }
    }

    /** The last market page from the server, kept for when there's no signal. */
    val marketJson: Flow<String?> = dataStore.data.map { it[MARKET_JSON] }.distinctUntilChanged()

    suspend fun saveMarket(json: String) {
        dataStore.edit { it[MARKET_JSON] = json }
    }

    /** The family business this phone's khata belongs to; null before signing in and choosing one. */
    val businessId: Flow<String?> = dataStore.data.map { it[BUSINESS_ID] }.distinctUntilChanged()

    suspend fun setBusinessId(id: String?) {
        dataStore.edit { p ->
            if (id == null) p.remove(BUSINESS_ID) else p[BUSINESS_ID] = id
            // A new business starts reading from the beginning.
            p.remove(SYNC_CURSOR)
        }
    }

    /** Server time of the last change pulled from the shared khata, in ms; 0 for none yet. */
    suspend fun syncCursor(): Long = dataStore.data.map { it[SYNC_CURSOR] ?: 0L }.first()

    suspend fun setSyncCursor(millis: Long) {
        dataStore.edit { p -> if (millis > (p[SYNC_CURSOR] ?: 0L)) p[SYNC_CURSOR] = millis }
    }

    suspend fun clearAccount() {
        dataStore.edit { p ->
            p.remove(BUSINESS_ID)
            p.remove(SYNC_CURSOR)
            // Left over from the morning brief, which is gone.
            p.remove(stringPreferencesKey("brief_day"))
            p.remove(stringPreferencesKey("brief_json"))
        }
    }

    private companion object {
        val BUSINESS_NAME = stringPreferencesKey("business_name")
        val BUSINESS_PHONE = stringPreferencesKey("business_phone")
        val BUSINESS_ADDRESS = stringPreferencesKey("business_address")
        val LOGO = stringPreferencesKey("logo_jpeg_base64")
        val MARKET_JSON = stringPreferencesKey("market_json")
        val BUSINESS_ID = stringPreferencesKey("business_id")
        val SYNC_CURSOR = longPreferencesKey("sync_cursor")
        val TRUCK_TARGET_KG = doublePreferencesKey("truck_target_kg")
        val VOICE_LANGUAGE = stringPreferencesKey("voice_language")
        val GST_PERCENT = doublePreferencesKey("gst_percent")
        val TDS_PERCENT = doublePreferencesKey("tds_percent")
        val AI_ENABLED = booleanPreferencesKey("ai_enabled")
        val VOICE_LANGUAGES = setOf("hi-IN", "ur-IN", "en-IN")
    }
}
