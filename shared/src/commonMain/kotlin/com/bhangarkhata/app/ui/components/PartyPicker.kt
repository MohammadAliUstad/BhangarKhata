package com.bhangarkhata.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.party_add_new
import bhangarkhata.shared.generated.resources.party_search
import bhangarkhata.shared.generated.resources.party_walk_in
import bhangarkhata.shared.generated.resources.party_walk_in_hint
import com.bhangarkhata.app.domain.PartyType
import com.bhangarkhata.app.ui.theme.Space
import com.bhangarkhata.database.entity.PartyEntity
import org.jetbrains.compose.resources.stringResource

/**
 * Pick who the slip is for. Typing a name that doesn't exist offers to add it; "walk-in" keeps a
 * one-off seller off the party list but still prints their name on the slip.
 */
@Composable
fun PartyPickerSheet(
    parties: List<PartyEntity>,
    preferredTypes: Set<PartyType>,
    allowWalkIn: Boolean,
    onPick: (PartyEntity) -> Unit,
    onWalkIn: (String) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val filtered = parties
        .filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) || it.phone.contains(q) }
        .sortedWith(compareByDescending<PartyEntity> { PartyType.of(it.type) in preferredTypes }.thenBy { it.name.lowercase() })
    val exact = parties.any { it.name.equals(q, ignoreCase = true) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            TextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(Res.string.party_search)) },
                singleLine = true,
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.l)
            )
            LazyColumn(Modifier.heightIn(max = 480.dp).padding(top = Space.s)) {
                if (q.isNotEmpty() && !exact) {
                    item {
                        ListItem(
                            headlineContent = { Text(stringResource(Res.string.party_add_new, q)) },
                            leadingContent = { Icon(Icons.Filled.PersonAdd, null, tint = MaterialTheme.colorScheme.primary) },
                            modifier = Modifier.clickable { onCreate(q) }
                        )
                    }
                    if (allowWalkIn) {
                        item {
                            ListItem(
                                headlineContent = { Text(stringResource(Res.string.party_walk_in, q)) },
                                supportingContent = { Text(stringResource(Res.string.party_walk_in_hint)) },
                                leadingContent = { Icon(Icons.Filled.PersonOutline, null) },
                                modifier = Modifier.clickable { onWalkIn(q) }
                            )
                        }
                    }
                    item { HorizontalDivider() }
                }
                items(filtered, key = { it.id }) { party ->
                    ListItem(
                        headlineContent = { Text(party.name) },
                        supportingContent = {
                            Text(
                                listOf(partyTypeLabel(PartyType.of(party.type)), party.phone, party.city)
                                    .filter { it.isNotBlank() }.joinToString(" · ")
                            )
                        },
                        modifier = Modifier.clickable { onPick(party) }
                    )
                }
            }
        }
    }
}
