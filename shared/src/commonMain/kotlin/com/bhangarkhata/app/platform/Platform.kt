package com.bhangarkhata.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import org.koin.core.module.Module

/** Koin bindings that need the platform (DataStore file location, database file). */
expect val platformModule: Module

/**
 * Launches the phone's speech recogniser in the given language ("hi-IN", "ur-IN", "en-IN").
 * [onResult] gets the transcript, or null when nothing was heard or no recogniser exists.
 */
@Composable
expect fun rememberVoiceInput(onResult: (String?) -> Unit): (languageTag: String, prompt: String) -> Unit

/**
 * Records from the mic as 16 kHz mono 16-bit PCM (what Soniox gets, as in Mynt).
 * [isRecording] is Compose state, so the mic button redraws when it changes.
 */
interface AudioRecorder {
    val isRecording: Boolean

    /** How loud the voice is right now, 0 to 1 (Compose state, for the assistant's orb). */
    val level: Float

    /** Asks for the mic permission the first time, then starts recording. */
    fun start()

    /** Stops and returns what was recorded, or null when nothing was. */
    suspend fun stop(): ByteArray?
}

/** [onDenied] runs when the person refuses the mic permission. */
@Composable
expect fun rememberAudioRecorder(onDenied: () -> Unit): AudioRecorder

/** The system back button, while [enabled]. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

interface ShareActions {
    /** Opens WhatsApp with the text, addressed to [phone] when one is known. */
    fun whatsApp(phone: String?, text: String)

    /** Opens the share sheet with the text. */
    fun share(text: String)

    fun call(phone: String)

    /** Opens the system screen where the app's language is chosen (Android 13+). */
    fun openLanguageSettings()

    fun toast(message: String)

    /**
     * Shares a picture (a receipt) with a caption. With [toWhatsApp] it goes straight to WhatsApp,
     * into [phone]'s chat when the number is known.
     */
    fun shareImage(png: ByteArray, caption: String, toWhatsApp: Boolean, phone: String? = null)
}

@Composable
expect fun rememberShareActions(): ShareActions

/**
 * Opens the phone's photo picker. [onPicked] gets the photo as a JPEG whose longer side is at most
 * [maxSide] pixels, turned upright, or null when nothing was picked.
 */
@Composable
expect fun rememberPhotoPicker(maxSide: Int, onPicked: (ByteArray?) -> Unit): () -> Unit

/** The picture as PNG bytes, for sharing. */
expect fun ImageBitmap.toPngBytes(): ByteArray
