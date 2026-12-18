package com.bhangarkhata.app.ui.market

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.action_cancel
import bhangarkhata.shared.generated.resources.action_delete
import bhangarkhata.shared.generated.resources.action_save
import bhangarkhata.shared.generated.resources.lead_add
import bhangarkhata.shared.generated.resources.lead_contact
import bhangarkhata.shared.generated.resources.lead_delete_message
import bhangarkhata.shared.generated.resources.lead_due
import bhangarkhata.shared.generated.resources.lead_due_none
import bhangarkhata.shared.generated.resources.lead_due_today
import bhangarkhata.shared.generated.resources.lead_due_week
import bhangarkhata.shared.generated.resources.lead_due_3days
import bhangarkhata.shared.generated.resources.lead_edit
import bhangarkhata.shared.generated.resources.lead_kind_auction
import bhangarkhata.shared.generated.resources.lead_link
import bhangarkhata.shared.generated.resources.lead_note
import bhangarkhata.shared.generated.resources.lead_place
import bhangarkhata.shared.generated.resources.lead_status_dropped
import bhangarkhata.shared.generated.resources.lead_status_lost
import bhangarkhata.shared.generated.resources.lead_status_open
import bhangarkhata.shared.generated.resources.lead_status_won
import bhangarkhata.shared.generated.resources.lead_title
import bhangarkhata.shared.generated.resources.leads_closed
import bhangarkhata.shared.generated.resources.leads_empty
import bhangarkhata.shared.generated.resources.leads_hint
import bhangarkhata.shared.generated.resources.leads_open
import bhangarkhata.shared.generated.resources.leads_title
import bhangarkhata.shared.generated.resources.market_auction_closes
import bhangarkhata.shared.generated.resources.market_auction_closes_in
import bhangarkhata.shared.generated.resources.market_auction_closes_today
import bhangarkhata.shared.generated.resources.market_open
import com.bhangarkhata.app.core.dayMinus
import com.bhangarkhata.app.core.formatDay
import com.bhangarkhata.app.core.today
import com.bhangarkhata.app.data.LeadKind
import com.bhangarkhata.app.data.LeadStatus
import com.bhangarkhata.app.ui.components.AppTopBar
import com.bhangarkhata.app.ui.components.ChoicePill
import com.bhangarkhata.app.ui.components.ConfirmDeleteDialog
import com.bhangarkhata.app.ui.components.EmptyState
import com.bhangarkhata.app.ui.components.RoundIconButton
import com.bhangarkhata.app.ui.components.SectionCard
import com.bhangarkhata.app.ui.components.SegmentedSwitch
import com.bhangarkhata.app.ui.components.TextInput
import com.bhangarkhata.app.ui.theme.BrandColors
import com.bhangarkhata.app.ui.theme.Paper
import com.bhangarkhata.app.ui.theme.Space
import com.bhangarkhata.database.entity.LeadEntity
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** The family's follow-up list: auctions to bid in, factories to call, buyers to visit. */
@Composable
fun LeadsScreen(onBack: () -> Unit) {
    val viewModel: LeadsViewModel = koinViewModel()
    val leads by viewModel.leads.collectAsStateWithLifecycle()
    var showClosed by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LeadEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    val uri = LocalUriHandler.current

    val shown = leads.filter { (it.status == LeadStatus.OPEN.name) != showClosed }

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(Res.string.leads_title),
                onBack = onBack,
                actions = { RoundIconButton(Icons.Rounded.Add, stringResource(Res.string.lead_add), { adding = true }) }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.m)
        ) {
            SegmentedSwitch(
                options = listOf(stringResource(Res.string.leads_open), stringResource(Res.string.leads_closed)),
                selected = if (showClosed) 1 else 0,
                onSelect = { showClosed = it == 1 }
            )
            if (shown.isEmpty()) {
                EmptyState(stringResource(Res.string.leads_empty), icon = Icons.Rounded.Checklist)
                Text(
                    stringResource(Res.string.leads_hint),
                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            shown.forEach { lead ->
                SectionCard(onClick = { editing = lead }) {
                    Text(lead.title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        listOf(kindLabel(lead.kind), lead.place, lead.contact).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium,
                        color = Paper.StampBlue
                    )
                    if (lead.note.isNotBlank()) Text(lead.note, style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            dueText(lead)?.let { (text, soon) ->
                                Text(text, style = MaterialTheme.typography.labelMedium, color = if (soon) Paper.KhataRed else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (lead.status != LeadStatus.OPEN.name) {
                                Text(
                                    stringResource(statusString(LeadStatus.of(lead.status))),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (lead.status == LeadStatus.WON.name) BrandColors.Due else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (lead.url.isNotBlank()) {
                            RoundIconButton(Icons.AutoMirrored.Rounded.OpenInNew, stringResource(Res.string.market_open), { runCatching { uri.openUri(lead.url) } })
                        }
                    }
                    if (lead.status == LeadStatus.OPEN.name) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                            listOf(LeadStatus.WON, LeadStatus.LOST, LeadStatus.DROPPED).forEach { s ->
                                ChoicePill(stringResource(statusString(s)), false, { viewModel.setStatus(lead, s) })
                            }
                        }
                    } else {
                        TextButton(onClick = { viewModel.setStatus(lead, LeadStatus.OPEN) }) {
                            Text(stringResource(Res.string.lead_status_open))
                        }
                    }
                }
            }
        }
    }

    if (adding || editing != null) {
        LeadDialog(
            lead = editing,
            onDismiss = { adding = false; editing = null },
            onSave = { title, kind, place, contact, note, url, due, status ->
                viewModel.save(editing?.id, title, kind, place, contact, note, url, due, status)
                adding = false
                editing = null
            },
            onDelete = editing?.let { e -> { viewModel.delete(e.id); editing = null } }
        )
    }
}

@Composable
private fun LeadDialog(
    lead: LeadEntity?,
    onDismiss: () -> Unit,
    onSave: (String, LeadKind, String, String, String, String, String, LeadStatus) -> Unit,
    onDelete: (() -> Unit)?
) {
    var title by remember { mutableStateOf(lead?.title.orEmpty()) }
    var kind by remember { mutableStateOf(LeadKind.of(lead?.kind ?: LeadKind.OTHER.name)) }
    var place by remember { mutableStateOf(lead?.place.orEmpty()) }
    var contact by remember { mutableStateOf(lead?.contact.orEmpty()) }
    var note by remember { mutableStateOf(lead?.note.orEmpty()) }
    var url by remember { mutableStateOf(lead?.url.orEmpty()) }
    var due by remember { mutableStateOf(lead?.dueDay.orEmpty()) }
    var confirmDelete by remember { mutableStateOf(false) }
    val status = LeadStatus.of(lead?.status ?: LeadStatus.OPEN.name)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (lead == null) Res.string.lead_add else Res.string.lead_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                TextInput(title, { title = it }, stringResource(Res.string.lead_title), Modifier.fillMaxWidth())
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    LeadKind.entries.forEach { k -> ChoicePill(kindLabel(k.name), kind == k, { kind = k }) }
                }
                TextInput(place, { place = it }, stringResource(Res.string.lead_place), Modifier.fillMaxWidth())
                TextInput(contact, { contact = it }, stringResource(Res.string.lead_contact), Modifier.fillMaxWidth())
                TextInput(note, { note = it }, stringResource(Res.string.lead_note), Modifier.fillMaxWidth(), singleLine = false)
                TextInput(url, { url = it }, stringResource(Res.string.lead_link), Modifier.fillMaxWidth(), keyboardType = KeyboardType.Uri)
                Text(
                    stringResource(Res.string.lead_due) + if (due.isNotBlank()) ": " + formatDay(due) else "",
                    style = MaterialTheme.typography.labelMedium
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    val now = today()
                    ChoicePill(stringResource(Res.string.lead_due_none), due.isBlank(), { due = "" })
                    ChoicePill(stringResource(Res.string.lead_due_today), due == now, { due = now })
                    dayMinus(now, -3).let { d -> ChoicePill(stringResource(Res.string.lead_due_3days), due == d, { due = d }) }
                    dayMinus(now, -7).let { d -> ChoicePill(stringResource(Res.string.lead_due_week), due == d, { due = d }) }
                }
                if (onDelete != null) {
                    Spacer(Modifier.padding(top = 4.dp))
                    TextButton(onClick = { confirmDelete = true }) {
                        Text(stringResource(Res.string.action_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(title, kind, place, contact, note, url, due, status) }, enabled = title.isNotBlank()) {
                Text(stringResource(Res.string.action_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } }
    )

    if (confirmDelete && onDelete != null) {
        ConfirmDeleteDialog(
            title = stringResource(Res.string.action_delete),
            message = stringResource(Res.string.lead_delete_message),
            onConfirm = onDelete,
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
private fun kindLabel(kind: String): String =
    if (kind == LeadKind.AUCTION.name) stringResource(Res.string.lead_kind_auction) else leadKindLabel(kind)

private fun statusString(status: LeadStatus): StringResource = when (status) {
    LeadStatus.OPEN -> Res.string.lead_status_open
    LeadStatus.WON -> Res.string.lead_status_won
    LeadStatus.LOST -> Res.string.lead_status_lost
    LeadStatus.DROPPED -> Res.string.lead_status_dropped
}

@Composable
private fun dueText(lead: LeadEntity): Pair<String, Boolean>? {
    if (lead.dueDay.isBlank() || lead.status != LeadStatus.OPEN.name) return null
    val days = runCatching { LocalDate.parse(today()).daysUntil(LocalDate.parse(lead.dueDay)) }.getOrNull() ?: return null
    return when {
        days <= 0 -> stringResource(Res.string.market_auction_closes_today) to true
        days <= 3 -> stringResource(Res.string.market_auction_closes_in, days.toString()) to true
        else -> stringResource(Res.string.market_auction_closes, formatDay(lead.dueDay)) to false
    }
}
