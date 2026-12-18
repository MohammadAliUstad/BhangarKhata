package com.bhangarkhata.app.ui.receipt

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.action_share
import bhangarkhata.shared.generated.resources.action_whatsapp
import bhangarkhata.shared.generated.resources.receipt_col_amount
import bhangarkhata.shared.generated.resources.receipt_col_grade
import bhangarkhata.shared.generated.resources.receipt_col_kg
import bhangarkhata.shared.generated.resources.receipt_col_rate
import bhangarkhata.shared.generated.resources.receipt_from
import bhangarkhata.shared.generated.resources.receipt_image_title
import bhangarkhata.shared.generated.resources.receipt_paid_label
import bhangarkhata.shared.generated.resources.receipt_paid_stamp
import bhangarkhata.shared.generated.resources.receipt_purchase_heading
import bhangarkhata.shared.generated.resources.receipt_received_label
import bhangarkhata.shared.generated.resources.receipt_sale_heading
import bhangarkhata.shared.generated.resources.receipt_setup_action
import bhangarkhata.shared.generated.resources.receipt_setup_hint
import bhangarkhata.shared.generated.resources.receipt_slip_no
import bhangarkhata.shared.generated.resources.receipt_thanks
import bhangarkhata.shared.generated.resources.receipt_to
import bhangarkhata.shared.generated.resources.receipt_udhaar_stamp
import bhangarkhata.shared.generated.resources.slip_balance
import bhangarkhata.shared.generated.resources.slip_total
import com.bhangarkhata.app.ai.VoiceMode
import com.bhangarkhata.app.core.formatDayTime
import com.bhangarkhata.app.core.formatKgNumber
import com.bhangarkhata.app.core.formatRate
import com.bhangarkhata.app.core.formatRupees
import com.bhangarkhata.app.data.SettingsRepository
import com.bhangarkhata.app.domain.PaymentMode
import com.bhangarkhata.app.domain.displayName
import com.bhangarkhata.app.platform.rememberShareActions
import com.bhangarkhata.app.platform.toPngBytes
import com.bhangarkhata.app.ui.components.AppCard
import com.bhangarkhata.app.ui.components.AppTopBar
import com.bhangarkhata.app.ui.components.ButtonShape
import com.bhangarkhata.app.ui.components.IconBadge
import com.bhangarkhata.app.ui.components.Stamp
import com.bhangarkhata.app.ui.components.currentLanguage
import com.bhangarkhata.app.ui.components.paymentModeLabel
import com.bhangarkhata.app.ui.slip.SlipDetail
import com.bhangarkhata.app.ui.slip.SlipDetailViewModel
import com.bhangarkhata.app.ui.theme.BrandColors
import com.bhangarkhata.app.ui.theme.Paper
import com.bhangarkhata.app.ui.theme.Radius
import com.bhangarkhata.app.ui.theme.Space
import com.bhangarkhata.app.ui.theme.monoFamily
import com.bhangarkhata.app.ui.theme.serifFamily
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * The slip as a picture to send on WhatsApp: the yard's photo and name on top, the lines like a
 * hand-ruled parchi, and a stamp for paid or udhaar.
 */
@Composable
fun ReceiptScreen(
    mode: VoiceMode,
    slipId: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val viewModel: SlipDetailViewModel = koinViewModel(key = "receipt-$mode-$slipId") { parametersOf(mode, slipId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settingsRepository: SettingsRepository = koinInject()
    val logoBytes by settingsRepository.logo.collectAsState(initial = null)
    val logo = remember(logoBytes) { logoBytes?.let { runCatching { it.decodeToImageBitmap() }.getOrNull() } }
    val share = rememberShareActions()
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    var sharing by remember { mutableStateOf(false) }
    val language = currentLanguage()
    val slip = state.slip

    val caption = slip?.let {
        listOfNotNull(
            state.settings.businessName.takeIf { n -> n.isNotBlank() },
            stringResource(
                if (mode == VoiceMode.BUY) Res.string.receipt_purchase_heading else Res.string.receipt_sale_heading
            ) + " " + stringResource(Res.string.receipt_slip_no, it.slipNo.toString()),
            formatRupees(it.totalPaise)
        ).joinToString(" · ")
    }.orEmpty()

    fun send(toWhatsApp: Boolean) {
        if (sharing) return
        sharing = true
        scope.launch {
            try {
                val png = layer.toImageBitmap().toPngBytes()
                share.shareImage(png, caption, toWhatsApp, state.party?.phone)
            } finally {
                sharing = false
            }
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(Res.string.receipt_image_title),
                subtitle = slip?.let { formatDayTime(it.createdAt) },
                onBack = onBack
            )
        }
    ) { padding ->
        if (slip == null) return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.m),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (logo == null || state.settings.businessName.isBlank()) {
                AppCard(onClick = onOpenSettings, contentPadding = Space.m, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.Storefront, BrandColors.Rust, size = 36.dp)
                        Spacer(Modifier.width(Space.m))
                        Text(
                            stringResource(Res.string.receipt_setup_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onOpenSettings) { Text(stringResource(Res.string.receipt_setup_action)) }
                    }
                }
            }

            Box(
                Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .drawWithContent {
                        layer.record { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    }
            ) {
                ReceiptSheet(
                    mode = mode,
                    slip = slip,
                    businessName = state.settings.businessName,
                    businessPhone = state.settings.businessPhone,
                    businessAddress = state.settings.businessAddress,
                    logo = logo,
                    gradeName = { id -> state.categories[id]?.displayName(language) ?: id }
                )
            }

            Button(
                shape = ButtonShape,
                enabled = !sharing,
                onClick = { send(toWhatsApp = true) },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandColors.WhatsApp, contentColor = Color.White)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, null)
                Spacer(Modifier.width(Space.s))
                Text(stringResource(Res.string.action_whatsapp))
            }
            OutlinedButton(
                shape = ButtonShape,
                enabled = !sharing,
                onClick = { send(toWhatsApp = false) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Share, null)
                Spacer(Modifier.width(Space.s))
                Text(stringResource(Res.string.action_share))
            }
        }
    }
}

/** Always cream paper and ink, even in the dark theme: it's a picture that leaves the phone. */
@Composable
private fun ReceiptSheet(
    mode: VoiceMode,
    slip: SlipDetail,
    businessName: String,
    businessPhone: String,
    businessAddress: String,
    logo: ImageBitmap?,
    gradeName: (String) -> String
) {
    val serif = serifFamily()
    val mono = monoFamily()
    val ink = Paper.Ink
    val soft = Paper.InkSoft
    val red = Paper.KhataRed
    val due = slip.totalPaise - slip.paidNowPaise
    val label = TextStyle(fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Medium, color = soft)
    val figure = TextStyle(fontFamily = mono, fontSize = 13.sp, color = ink)

    Column(
        Modifier
            .fillMaxWidth()
            .background(Paper.Sheet)
            .border(1.dp, Paper.Rule)
            .padding(horizontal = 20.dp, vertical = 22.dp)
    ) {
        // The yard: photo and name.
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (logo != null) {
                Image(
                    bitmap = logo,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(Radius.m))
                        .border(1.dp, Paper.Rule, RoundedCornerShape(Radius.m))
                )
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    businessName.ifBlank { "—" },
                    style = TextStyle(fontFamily = serif, fontSize = 24.sp, lineHeight = 28.sp, color = ink),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (businessAddress.isNotBlank()) {
                    Text(businessAddress, style = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, color = soft))
                }
                if (businessPhone.isNotBlank()) {
                    Text(businessPhone, style = figure.copy(fontSize = 12.sp, color = soft))
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(thickness = 1.5.dp, color = ink)
        Spacer(Modifier.height(2.dp))
        HorizontalDivider(thickness = 0.75.dp, color = ink)
        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                stringResource(
                    if (mode == VoiceMode.BUY) Res.string.receipt_purchase_heading else Res.string.receipt_sale_heading
                ).uppercase(),
                style = label.copy(fontSize = 12.sp, color = red),
                modifier = Modifier.weight(1f)
            )
            Text(stringResource(Res.string.receipt_slip_no, slip.slipNo.toString()), style = figure)
        }
        Spacer(Modifier.height(4.dp))
        Text(formatDayTime(slip.createdAt), style = figure.copy(fontSize = 12.sp, color = soft))
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(if (mode == VoiceMode.BUY) Res.string.receipt_from else Res.string.receipt_to, slip.partyName),
            style = TextStyle(fontFamily = serif, fontSize = 18.sp, color = ink)
        )

        Spacer(Modifier.height(14.dp))
        Row {
            Text(stringResource(Res.string.receipt_col_grade).uppercase(), style = label, modifier = Modifier.weight(1.5f))
            Text(stringResource(Res.string.receipt_col_kg).uppercase(), style = label, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
            Text(stringResource(Res.string.receipt_col_rate).uppercase(), style = label, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
            Text(stringResource(Res.string.receipt_col_amount).uppercase(), style = label, textAlign = TextAlign.End, modifier = Modifier.weight(1.3f))
        }
        Spacer(Modifier.height(4.dp))
        HorizontalDivider(thickness = 0.75.dp, color = Paper.Rule)

        slip.lines.forEach { l ->
            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1.5f)) {
                    Text(gradeName(l.categoryId), style = TextStyle(fontSize = 14.sp, color = ink), maxLines = 2)
                    if (l.deductionKg > 0) {
                        Text(
                            "${formatKgNumber(l.grossKg)} − ${formatKgNumber(l.deductionKg)}",
                            style = figure.copy(fontSize = 10.sp, color = soft)
                        )
                    }
                }
                Text(formatKgNumber(l.netKg), style = figure, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                Text(formatRate(l.ratePaise), style = figure, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
                Text(formatRupees(l.amountPaise), style = figure, textAlign = TextAlign.End, modifier = Modifier.weight(1.3f))
            }
            HorizontalDivider(thickness = 0.5.dp, color = Paper.Rule)
        }

        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.slip_total), style = TextStyle(fontFamily = serif, fontSize = 20.sp, color = ink), modifier = Modifier.weight(1f))
            Text(
                formatKgNumber(slip.lines.sumOf { it.netKg }) + " kg",
                style = figure.copy(color = soft),
                modifier = Modifier.padding(end = 12.dp)
            )
            Text(formatRupees(slip.totalPaise), style = TextStyle(fontFamily = serif, fontSize = 22.sp, color = ink))
        }
        Spacer(Modifier.height(6.dp))
        SheetRow(
            stringResource(
                if (mode == VoiceMode.BUY) Res.string.receipt_paid_label else Res.string.receipt_received_label,
                paymentModeLabel(PaymentMode.of(slip.mode))
            ),
            formatRupees(slip.paidNowPaise),
            ink, figure
        )
        if (due != 0L) {
            SheetRow(stringResource(Res.string.slip_balance), formatRupees(due), red, figure.copy(color = red))
        }
        if (slip.notes.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(slip.notes, style = TextStyle(fontSize = 12.sp, fontStyle = FontStyle.Italic, color = soft))
        }

        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.receipt_thanks),
                style = TextStyle(fontFamily = serif, fontStyle = FontStyle.Italic, fontSize = 16.sp, color = soft),
                modifier = Modifier.weight(1f)
            )
            Stamp(
                text = if (due == 0L) stringResource(Res.string.receipt_paid_stamp)
                else stringResource(Res.string.receipt_udhaar_stamp),
                color = if (due == 0L) Paper.StampBlue else red
            )
        }
    }
}

@Composable
private fun SheetRow(label: String, value: String, color: Color, figure: TextStyle) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, style = TextStyle(fontSize = 13.sp, color = color), modifier = Modifier.weight(1f))
        Text(value, style = figure)
    }
}
