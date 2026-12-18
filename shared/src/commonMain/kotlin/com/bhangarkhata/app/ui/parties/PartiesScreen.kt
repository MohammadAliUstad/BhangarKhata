package com.bhangarkhata.app.ui.parties

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.bhangarkhata.app.ui.components.ChoicePill
import com.bhangarkhata.app.ui.components.InitialsAvatar
import com.bhangarkhata.app.ui.components.ListRow
import com.bhangarkhata.app.ui.components.enter
import com.bhangarkhata.app.ui.components.rememberAppearances
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextField
import com.bhangarkhata.app.ui.components.fieldColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.parties_all
import bhangarkhata.shared.generated.resources.parties_empty
import bhangarkhata.shared.generated.resources.parties_they_owe
import bhangarkhata.shared.generated.resources.parties_we_owe
import bhangarkhata.shared.generated.resources.party_search
import bhangarkhata.shared.generated.resources.party_settled
import com.bhangarkhata.app.core.formatDay
import com.bhangarkhata.app.core.formatRupees
import com.bhangarkhata.app.core.localDateOf
import com.bhangarkhata.app.data.PartyRepository
import com.bhangarkhata.app.domain.PartyType
import com.bhangarkhata.app.ui.components.EmptyState
import com.bhangarkhata.app.ui.components.StatTile
import com.bhangarkhata.app.ui.components.partyTypeLabel
import com.bhangarkhata.app.ui.theme.BrandColors
import com.bhangarkhata.app.ui.theme.Space
import com.bhangarkhata.app.ui.theme.balanceColor
import com.bhangarkhata.database.model.PartyWithBalance
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.abs

class PartiesViewModel(partyRepository: PartyRepository) : ViewModel() {
    val parties: StateFlow<List<PartyWithBalance>> = partyRepository.partiesWithBalance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

@Composable
fun PartiesScreen(contentPadding: PaddingValues, onOpenParty: (String) -> Unit) {
    val viewModel: PartiesViewModel = koinViewModel()
    val parties by viewModel.parties.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var typeFilter by rememberSaveable { mutableStateOf<String?>(null) }

    val weOwe = parties.filter { it.balancePaise > 0 }.sumOf { it.balancePaise }
    val theyOwe = parties.filter { it.balancePaise < 0 }.sumOf { -it.balancePaise }
    val filtered = parties.filter { p ->
        (typeFilter == null || p.party.type == typeFilter) &&
            (query.isBlank() || p.party.name.contains(query.trim(), ignoreCase = true) || p.party.phone.contains(query.trim()))
    }

    val appearances = rememberAppearances()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Space.l, end = Space.l,
            top = contentPadding.calculateTopPadding() + Space.s,
            bottom = contentPadding.calculateBottomPadding() + 88.dp
        ),
        verticalArrangement = Arrangement.spacedBy(Space.s)
    ) {
        item(key = "totals") {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s), modifier = Modifier.enter(0, appearances, "totals")) {
                StatTile(
                    label = stringResource(Res.string.parties_we_owe),
                    value = formatRupees(weOwe),
                    number = weOwe.toDouble(),
                    valueColor = BrandColors.Owed,
                    icon = Icons.Rounded.ArrowUpward,
                    tint = BrandColors.Owed,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = stringResource(Res.string.parties_they_owe),
                    value = formatRupees(theyOwe),
                    number = theyOwe.toDouble(),
                    valueColor = BrandColors.Due,
                    icon = Icons.Rounded.ArrowDownward,
                    tint = BrandColors.Due,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item(key = "search") {
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(Res.string.party_search)) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    AnimatedVisibility(query.isNotEmpty(), enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                        IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, null) }
                    }
                },
                singleLine = true,
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth().padding(top = Space.xs).enter(1, appearances, "search")
            )
        }
        item(key = "filters") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Space.s),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).enter(2, appearances, "filters")
            ) {
                ChoicePill(
                    label = stringResource(Res.string.parties_all),
                    selected = typeFilter == null,
                    onClick = { typeFilter = null }
                )
                PartyType.entries.forEach { t ->
                    ChoicePill(
                        label = partyTypeLabel(t),
                        selected = typeFilter == t.name,
                        onClick = { typeFilter = if (typeFilter == t.name) null else t.name }
                    )
                }
            }
        }
        if (filtered.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    stringResource(Res.string.parties_empty),
                    Modifier.padding(top = Space.xl).animateItem(),
                    icon = Icons.Rounded.Groups
                )
            }
        }
        itemsIndexed(filtered, key = { _, row -> row.party.id }) { index, row ->
            ListRow(
                title = row.party.name,
                subtitle = listOfNotNull(
                    partyTypeLabel(PartyType.of(row.party.type)),
                    row.party.city.takeIf { it.isNotBlank() },
                    row.lastActivityAt?.takeIf { it > 0 }?.let { formatDay(localDateOf(it).toString()) }
                ).joinToString(" · "),
                onClick = { onOpenParty(row.party.id) },
                leading = { InitialsAvatar(row.party.name) },
                trailingTop = if (row.balancePaise == 0L) stringResource(Res.string.party_settled) else formatRupees(abs(row.balancePaise)),
                trailingTopColor = balanceColor(row.balancePaise),
                modifier = Modifier.animateItem().enter(3 + index, appearances, row.party.id)
            )
        }
    }
}
