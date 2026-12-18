package com.bhangarkhata.app.platform

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.bhangarkhata.app.account.AndroidAuthGateway
import com.bhangarkhata.app.account.AndroidCloudGateway
import com.bhangarkhata.app.account.AuthGateway
import com.bhangarkhata.app.account.CloudGateway
import com.bhangarkhata.database.platformDatabaseModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

actual val platformModule: Module = module {
    includes(platformDatabaseModule)
    single<AuthGateway> { AndroidAuthGateway(androidContext()) }
    single<CloudGateway> { AndroidCloudGateway() }
    single<DataStore<Preferences>> {
        PreferenceDataStoreFactory.create {
            androidContext().preferencesDataStoreFile("settings")
        }
    }
}

@Composable
actual fun rememberVoiceInput(onResult: (String?) -> Unit): (languageTag: String, prompt: String) -> Unit {
    val context = LocalContext.current
    val callback by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val text = if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        } else null
        callback(text?.takeIf { it.isNotBlank() })
    }
    return remember(launcher) {
        { languageTag: String, prompt: String ->
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            try {
                launcher.launch(intent)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, "Voice typing is not available on this phone", Toast.LENGTH_LONG).show()
                callback(null)
            }
        }
    }
}

@Composable
actual fun rememberAudioRecorder(onDenied: () -> Unit): AudioRecorder {
    val context = LocalContext.current
    val denied by rememberUpdatedState(onDenied)
    val recorder = remember(context) { AndroidAudioRecorder(context) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) recorder.begin() else denied()
    }
    DisposableEffect(recorder) { onDispose { recorder.cancel() } }
    return remember(recorder, permission) {
        object : AudioRecorder {
            override val isRecording: Boolean get() = recorder.recording
            override val level: Float get() = recorder.level
            override fun start() {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
                ) {
                    recorder.begin()
                } else {
                    permission.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
            override suspend fun stop(): ByteArray? = recorder.finish()
        }
    }
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}

/** AudioRecord on its own thread, collecting PCM until stopped (same settings as Mynt). */
private class AndroidAudioRecorder(private val context: Context) {
    var recording by mutableStateOf(false)
        private set

    /** Loudness of the latest chunk, 0..1. Written from the recording thread. */
    var level by mutableFloatStateOf(0f)
        private set

    private var audioRecord: AudioRecord? = null
    private var thread: Thread? = null
    private var buffer = ByteArrayOutputStream()
    @Volatile private var keepReading = false

    @SuppressLint("MissingPermission")
    fun begin() {
        if (recording) return
        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val bufferSize = (minBuf * 2).coerceAtLeast(3200)
        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )
        } catch (_: Exception) {
            Toast.makeText(context, "Microphone is not available", Toast.LENGTH_SHORT).show()
            return
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            Toast.makeText(context, "Microphone is not available", Toast.LENGTH_SHORT).show()
            return
        }
        buffer = ByteArrayOutputStream()
        audioRecord = record
        keepReading = true
        record.startRecording()
        recording = true
        thread = Thread {
            val chunk = ByteArray(bufferSize / 2)
            while (keepReading && buffer.size() < MAX_BYTES) {
                val read = record.read(chunk, 0, chunk.size)
                if (read > 0) {
                    buffer.write(chunk, 0, read)
                    level = loudness(chunk, read)
                } else if (read < 0) break
            }
        }.apply { start() }
    }

    suspend fun finish(): ByteArray? = withContext(Dispatchers.IO) {
        if (audioRecord == null) return@withContext null
        keepReading = false
        thread?.join(2_000)
        release()
        buffer.toByteArray().takeIf { it.isNotEmpty() }
    }

    fun cancel() {
        keepReading = false
        release()
    }

    private fun release() {
        audioRecord?.let {
            try {
                if (it.recordingState == AudioRecord.RECORDSTATE_RECORDING) it.stop()
            } catch (_: Exception) {
            } finally {
                it.release()
            }
        }
        audioRecord = null
        thread = null
        recording = false
        level = 0f
    }

    /** RMS of 16-bit little-endian samples, scaled so normal speech sits around 0.3–0.8. */
    private fun loudness(bytes: ByteArray, length: Int): Float {
        var sum = 0.0
        var count = 0
        var i = 0
        while (i + 1 < length) {
            val sample = (bytes[i].toInt() and 0xFF) or (bytes[i + 1].toInt() shl 8)
            sum += sample.toDouble() * sample
            count++
            i += 2
        }
        if (count == 0) return 0f
        val rms = kotlin.math.sqrt(sum / count)
        return (rms / 6000.0).toFloat().coerceIn(0f, 1f)
    }

    private companion object {
        const val SAMPLE_RATE = 16_000
        /** 90 seconds; the server refuses anything longer. */
        const val MAX_BYTES = 90 * SAMPLE_RATE * 2
    }
}

@Composable
actual fun rememberShareActions(): ShareActions {
    val context = LocalContext.current
    return remember(context) { AndroidShareActions(context) }
}

private class AndroidShareActions(private val context: Context) : ShareActions {

    override fun whatsApp(phone: String?, text: String) {
        val digits = phone?.let(::indianWhatsAppNumber)
        val intent = if (digits != null) {
            Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits?text=${Uri.encode(text)}"))
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                setPackage("com.whatsapp")
            }
        }
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            share(text)
        }
    }

    override fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun call(phone: String) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            toast(phone)
        }
    }

    override fun openLanguageSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.fromParts("package", context.packageName, null))
        } else {
            Intent(Settings.ACTION_LOCALE_SETTINGS)
        }
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    override fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    override fun shareImage(png: ByteArray, caption: String, toWhatsApp: Boolean, phone: String?) {
        // A fixed name in the cache: each share overwrites the last, so receipts don't pile up.
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "receipt.png")
        file.writeBytes(png)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (caption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, caption)
            clipData = ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (toWhatsApp) {
            // WhatsApp opens this chat directly; without it, it asks who to send to.
            phone?.let(::indianWhatsAppNumber)?.let { send.putExtra("jid", "$it@s.whatsapp.net") }
            for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
                try {
                    context.startActivity(Intent(send).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    return
                } catch (_: ActivityNotFoundException) {
                }
            }
        }
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** 98xxxxxxxx / 098xxxxxxxx / +91 98xxxxxxxx -> 9198xxxxxxxx. */
    private fun indianWhatsAppNumber(phone: String): String? {
        val digits = phone.filter { it.isDigit() }.trimStart('0')
        return when {
            digits.length == 10 -> "91$digits"
            digits.length == 12 && digits.startsWith("91") -> digits
            digits.length > 10 -> digits
            else -> null
        }
    }
}

@Composable
actual fun rememberPhotoPicker(maxSide: Int, onPicked: (ByteArray?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val callback by rememberUpdatedState(onPicked)
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) {
            callback(null)
        } else {
            scope.launch { callback(withContext(Dispatchers.IO) { readScaledJpeg(context, uri, maxSide) }) }
        }
    }
    return remember(launcher) {
        { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    }
}

actual fun ImageBitmap.toPngBytes(): ByteArray {
    val out = ByteArrayOutputStream()
    asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, out)
    return out.toByteArray()
}

/**
 * Reads a photo as an upright JPEG whose longer side is at most [maxSide] pixels. ImageDecoder
 * applies the camera's rotation and decodes straight to the smaller size. Null if it can't be read.
 */
fun readScaledJpeg(context: Context, uri: Uri, maxSide: Int): ByteArray? = try {
    val source = ImageDecoder.createSource(context.contentResolver, uri)
    val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val longer = max(info.size.width, info.size.height)
        if (longer > maxSide) {
            val scale = maxSide.toFloat() / longer
            decoder.setTargetSize(
                (info.size.width * scale).roundToInt().coerceAtLeast(1),
                (info.size.height * scale).roundToInt().coerceAtLeast(1)
            )
        }
        // Software memory, so the bitmap can be compressed.
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
    bitmap.recycle()
    out.toByteArray()
} catch (_: Exception) {
    null
}

/**
 * What another app shared to Bhangar Khata (a rate message from WhatsApp, a photo of a rate card),
 * or null when [intent] isn't a share. It reads the photo, so call it off the main thread.
 */
fun readSharedIntent(context: Context, intent: Intent?): SharedIntake? {
    if (intent?.action != Intent.ACTION_SEND) return null
    val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }
    val uri = if (intent.type?.startsWith("image/") == true) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
        }
    } else null
    val image = uri?.let { readScaledJpeg(context, it, RATE_CARD_PHOTO_SIDE) }
    if (text == null && image == null) return null
    return SharedIntake(text = text, image = image)
}
