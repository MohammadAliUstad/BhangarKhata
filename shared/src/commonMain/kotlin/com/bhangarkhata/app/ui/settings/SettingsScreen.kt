package com.bhangarkhata.app.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import com.bhangarkhata.app.ui.components.ButtonShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import com.bhangarkhata.app.ui.components.ChoicePill
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.action_remove
import bhangarkhata.shared.generated.resources.action_save
import bhangarkhata.shared.generated.resources.lang_english
import bhangarkhata.shared.generated.resources.lang_hindi
import bhangarkhata.shared.generated.resources.lang_urdu
import bhangarkhata.shared.generated.resources.settings_ai
import bhangarkhata.shared.generated.resources.settings_ai_configured
import bhangarkhata.shared.generated.resources.settings_ai_hint
import bhangarkhata.shared.generated.resources.settings_ai_not_configured
import bhangarkhata.shared.generated.resources.settings_app_language
import bhangarkhata.shared.generated.resources.settings_business_address
import bhangarkhata.shared.generated.resources.settings_business_name
import bhangarkhata.shared.generated.resources.settings_business_phone
import bhangarkhata.shared.generated.resources.settings_gst
import bhangarkhata.shared.generated.resources.settings_saved
import bhangarkhata.shared.generated.resources.settings_shop
import bhangarkhata.shared.generated.resources.settings_shop_photo_change
import bhangarkhata.shared.generated.resources.settings_shop_photo_hint
import bhangarkhata.shared.generated.resources.settings_shop_photo_pick
import bhangarkhata.shared.generated.resources.settings_tds
import bhangarkhata.shared.generated.resources.settings_title
import bhangarkhata.shared.generated.resources.settings_truck_target
import bhangarkhata.shared.generated.resources.settings_voice_language
import com.bhangarkhata.app.ai.AiConfig
import com.bhangarkhata.app.core.formatKgNumber
import com.bhangarkhata.app.core.parseKg
import com.bhangarkhata.app.data.AppSettings
import com.bhangarkhata.app.data.SettingsRepository
import com.bhangarkhata.app.platform.rememberPhotoPicker
import com.bhangarkhata.app.ui.account.FamilySection
import com.bhangarkhata.app.platform.rememberShareActions
import com.bhangarkhata.app.ui.components.AppTopBar
import com.bhangarkhata.app.ui.components.NumberField
import com.bhangarkhata.app.ui.components.SectionCard
import com.bhangarkhata.app.ui.components.TextInput
import com.bhangarkhata.app.ui.theme.Radius
import com.bhangarkhata.app.ui.theme.Space
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    aiConfig: AiConfig
) : ViewModel() {
    val aiConfigured: Boolean = aiConfig.isConfigured
    val settings: StateFlow<AppSettings?> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The shop photo printed on receipts. */
    val logo: StateFlow<ByteArray?> = settingsRepository.logo
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(settings: AppSettings) {
        viewModelScope.launch { settingsRepository.update(settings) }
    }

    fun setLogo(jpeg: ByteArray?) {
        viewModelScope.launch { settingsRepository.setLogo(jpeg) }
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val viewModel: SettingsViewModel = koinViewModel()
    val loaded by viewModel.settings.collectAsStateWithLifecycle()
    val share = rememberShareActions()
    val savedText = stringResource(Res.string.settings_saved)
    val logoBytes by viewModel.logo.collectAsStateWithLifecycle()
    val logo = remember(logoBytes) { logoBytes?.let { runCatching { it.decodeToImageBitmap() }.getOrNull() } }
    val pickLogo = rememberPhotoPicker(LOGO_SIDE) { picked -> picked?.let(viewModel::setLogo) }

    Scaffold(topBar = { AppTopBar(title = stringResource(Res.string.settings_title), onBack = onBack) }) { padding ->
        val initial = loaded ?: return@Scaffold
        var name by remember(initial) { mutableStateOf(initial.businessName) }
        var phone by remember(initial) { mutableStateOf(initial.businessPhone) }
        var address by remember(initial) { mutableStateOf(initial.businessAddress) }
        var tons by remember(initial) { mutableStateOf(formatKgNumber(initial.truckTargetKg / 1000.0)) }
        var voice by remember(initial) { mutableStateOf(initial.voiceLanguage) }
        var gst by remember(initial) { mutableStateOf(formatKgNumber(initial.gstPercent)) }
        var tds by remember(initial) { mutableStateOf(formatKgNumber(initial.tdsPercent)) }
        var aiOn by remember(initial) { mutableStateOf(initial.aiEnabled) }

        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.m)
        ) {
            FamilySection()

            SectionCard(title = stringResource(Res.string.settings_shop)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(88.dp)
                            .clip(RoundedCornerShape(Radius.m))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(Radius.m))
                            .clickable(onClick = pickLogo),
                        contentAlignment = Alignment.Center
                    ) {
                        if (logo != null) {
                            Image(logo, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(Icons.Rounded.AddAPhoto, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.width(Space.m))
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(Res.string.settings_shop_photo_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row {
                            TextButton(onClick = pickLogo) {
                                Text(stringResource(if (logo == null) Res.string.settings_shop_photo_pick else Res.string.settings_shop_photo_change))
                            }
                            if (logo != null) {
                                TextButton(onClick = { viewModel.setLogo(null) }) {
                                    Text(stringResource(Res.string.action_remove), color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
                TextInput(name, { name = it }, stringResource(Res.string.settings_business_name))
                TextInput(phone, { phone = it }, stringResource(Res.string.settings_business_phone), keyboardType = KeyboardType.Phone)
                TextInput(address, { address = it }, stringResource(Res.string.settings_business_address), singleLine = false)
            }

            SectionCard {
                NumberField(tons, { tons = it }, stringResource(Res.string.settings_truck_target), suffix = "t", modifier = Modifier.fillMaxWidth())
            }

            SectionCard(title = stringResource(Res.string.settings_voice_language)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    listOf(
                        "hi-IN" to stringResource(Res.string.lang_hindi),
                        "ur-IN" to stringResource(Res.string.lang_urdu),
                        "en-IN" to stringResource(Res.string.lang_english)
                    ).forEach { (tag, label) ->
                        ChoicePill(label = label, selected = voice == tag, onClick = { voice = tag })
                    }
                }
                OutlinedButton(shape = ButtonShape, onClick = share::openLanguageSettings, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(Res.string.settings_app_language))
                }
            }

            SectionCard {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    NumberField(gst, { gst = it }, stringResource(Res.string.settings_gst), suffix = "%", modifier = Modifier.weight(1f))
                    NumberField(tds, { tds = it }, stringResource(Res.string.settings_tds), suffix = "%", modifier = Modifier.weight(1f))
                }
            }

            SectionCard(title = stringResource(Res.string.settings_ai)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(Res.string.settings_ai_hint),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = aiOn, onCheckedChange = { aiOn = it })
                }
                Text(
                    stringResource(if (viewModel.aiConfigured) Res.string.settings_ai_configured else Res.string.settings_ai_not_configured),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (viewModel.aiConfigured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(shape = ButtonShape, 
                onClick = {
                    viewModel.save(
                        initial.copy(
                            businessName = name,
                            businessPhone = phone,
                            businessAddress = address,
                            truckTargetKg = ((parseKg(tons) ?: (initial.truckTargetKg / 1000.0)) * 1000.0).coerceAtLeast(500.0),
                            voiceLanguage = voice,
                            gstPercent = parseKg(gst) ?: initial.gstPercent,
                            tdsPercent = parseKg(tds) ?: initial.tdsPercent,
                            aiEnabled = aiOn
                        )
                    )
                    share.toast(savedText)
                },
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text(stringResource(Res.string.action_save)) }
        }
    }
}

/** Plenty for a 72 dp square on a receipt, small enough to keep in settings. */
private const val LOGO_SIDE = 512
