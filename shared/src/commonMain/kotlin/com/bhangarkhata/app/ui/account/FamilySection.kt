package com.bhangarkhata.app.ui.account

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.action_add
import bhangarkhata.shared.generated.resources.action_cancel
import bhangarkhata.shared.generated.resources.family_bad_invite
import bhangarkhata.shared.generated.resources.family_failed
import bhangarkhata.shared.generated.resources.family_invite
import bhangarkhata.shared.generated.resources.family_invite_hint
import bhangarkhata.shared.generated.resources.family_invited
import bhangarkhata.shared.generated.resources.family_members
import bhangarkhata.shared.generated.resources.family_owner
import bhangarkhata.shared.generated.resources.family_sign_out
import bhangarkhata.shared.generated.resources.family_sign_out_message
import bhangarkhata.shared.generated.resources.family_sync_connecting
import bhangarkhata.shared.generated.resources.family_sync_off
import bhangarkhata.shared.generated.resources.family_sync_retrying
import bhangarkhata.shared.generated.resources.family_sync_synced
import bhangarkhata.shared.generated.resources.family_title
import bhangarkhata.shared.generated.resources.family_you
import com.bhangarkhata.app.sync.SyncStatus
import com.bhangarkhata.app.ui.components.ButtonShape
import com.bhangarkhata.app.ui.components.SectionCard
import com.bhangarkhata.app.ui.components.TextInput
import com.bhangarkhata.app.ui.theme.BrandColors
import com.bhangarkhata.app.ui.theme.Paper
import com.bhangarkhata.app.ui.theme.Space
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * Settings → Family: the business everyone on the khata shares, who is in it, and (for the owner)
 * which numbers and emails may join. Shown only when this build has accounts.
 */
@Composable
fun FamilySection() {
    val viewModel: FamilyViewModel = koinViewModel()
    if (!viewModel.available) return
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sync by viewModel.syncStatus.collectAsStateWithLifecycle()
    var invite by remember { mutableStateOf("") }
    var badInvite by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    val business = state.business

    SectionCard(
        title = business?.name?.ifBlank { null } ?: stringResource(Res.string.family_title),
        icon = Icons.Rounded.Groups,
        trailing = {
            Text(
                stringResource(
                    when (sync) {
                        SyncStatus.SYNCED -> Res.string.family_sync_synced
                        SyncStatus.CONNECTING -> Res.string.family_sync_connecting
                        SyncStatus.RETRYING -> Res.string.family_sync_retrying
                        SyncStatus.OFF -> Res.string.family_sync_off
                    }
                ),
                style = MaterialTheme.typography.labelMedium,
                color = if (sync == SyncStatus.SYNCED) BrandColors.Due else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    ) {
        if (business != null) {
            Text(stringResource(Res.string.family_members).uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            business.members.forEach { uid ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val label = business.memberLabels[uid] ?: uid.take(6)
                    val tags = listOfNotNull(
                        if (uid == business.ownerUid) stringResource(Res.string.family_owner) else null,
                        if (uid == state.myUid) stringResource(Res.string.family_you) else null
                    )
                    Text(
                        label + if (tags.isNotEmpty()) "  · " + tags.joinToString(" · ") else "",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.isOwner && uid != business.ownerUid) {
                        IconButton(onClick = { viewModel.removeMember(uid) }) {
                            Icon(Icons.Rounded.Close, null, tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            val invites = business.phones + business.emails
            if (invites.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(stringResource(Res.string.family_invited).uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                invites.forEach { entry ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(entry, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        if (state.isOwner) {
                            IconButton(onClick = { viewModel.uninvite(entry) }) {
                                Icon(Icons.Rounded.Close, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            if (state.isOwner) {
                Text(
                    stringResource(Res.string.family_invite_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextInput(
                        value = invite,
                        onValueChange = { invite = it; badInvite = false },
                        label = stringResource(Res.string.family_invite),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(Space.s))
                    TextButton(onClick = {
                        if (viewModel.invite(invite)) invite = "" else badInvite = true
                    }, enabled = invite.isNotBlank()) { Text(stringResource(Res.string.action_add)) }
                }
                if (badInvite) {
                    Text(stringResource(Res.string.family_bad_invite), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
            if (state.failed) {
                Text(stringResource(Res.string.family_failed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }

        OutlinedButton(shape = ButtonShape, onClick = { confirmSignOut = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.family_sign_out), color = Paper.KhataRed)
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text(stringResource(Res.string.family_sign_out)) },
            text = { Text(stringResource(Res.string.family_sign_out_message)) },
            confirmButton = {
                TextButton(onClick = { confirmSignOut = false; viewModel.signOut() }) {
                    Text(stringResource(Res.string.family_sign_out), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text(stringResource(Res.string.action_cancel)) } }
        )
    }
}
