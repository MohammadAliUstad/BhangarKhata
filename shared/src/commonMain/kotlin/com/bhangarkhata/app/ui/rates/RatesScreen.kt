package com.bhangarkhata.app.ui.rates

import androidx.compose.material.icons.rounded.DocumentScanner
import bhangarkhata.shared.generated.resources.ratecard_title
import androidx.compose.foundation.layout.width
import com.bhangarkhata.app.ui.components.ButtonShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import com.bhangarkhata.app.ui.components.ChoicePill
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.action_add
import bhangarkhata.shared.generated.resources.action_cancel
import bhangarkhata.shared.generated.resources.action_save
import bhangarkhata.shared.generated.resources.grade_kind
import bhangarkhata.shared.generated.resources.grade_name_en
import bhangarkhata.shared.generated.resources.grade_name_hi
import bhangarkhata.shared.generated.resources.grade_name_ur
import bhangarkhata.shared.generated.resources.kind_ferrous
import bhangarkhata.shared.generated.resources.kind_non_ferrous
import bhangarkhata.shared.generated.resources.kind_part
import bhangarkhata.shared.generated.resources.rates_add_grade
import bhangarkhata.shared.generated.resources.rates_buy
import bhangarkhata.shared.generated.resources.rates_margin
import bhangarkhata.shared.generated.resources.rates_saved
import bhangarkhata.shared.generated.resources.rates_sell
import bhangarkhata.shared.generated.resources.rates_title
import com.bhangarkhata.app.core.formatDay
import com.bhangarkhata.app.core.formatRate
import com.bhangarkhata.app.core.parseRupeesToPaise
import com.bhangarkhata.app.domain.CategoryKind
import com.bhangarkhata.app.domain.displayName
import com.bhangarkhata.app.platform.rememberShareActions
import com.bhangarkhata.app.ui.components.AppTopBar
import com.bhangarkhata.app.ui.components.RoundIconButton
import com.bhangarkhata.app.ui.components.NumberField
import com.bhangarkhata.app.ui.components.SectionCard
import com.bhangarkhata.app.ui.components.TextInput
import com.bhangarkhata.app.ui.components.currentLanguage
import com.bhangarkhata.app.ui.theme.Space
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun RatesScreen(onBack: () -> Unit, onReadRateCard: () -> Unit) {
    val viewModel: RatesViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = currentLanguage()
    val share = rememberShareActions()
    val savedText = stringResource(Res.string.rates_saved)
    var showAdd by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.saved.collect { share.toast(savedText) }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(Res.string.rates_title),
                subtitle = formatDay(state.day),
                onBack = onBack,
                actions = {
                    RoundIconButton(Icons.Rounded.DocumentScanner, stringResource(Res.string.ratecard_title), onReadRateCard)
                    Spacer(Modifier.width(Space.s))
                    RoundIconButton(
                        Icons.Filled.Add, stringResource(Res.string.rates_add_grade), { showAdd = true },
                        Modifier,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        container = MaterialTheme.colorScheme.primary
                    )
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Button(shape = ButtonShape, 
                    onClick = viewModel::save,
                    enabled = state.dirty,
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(Space.l).height(52.dp)
                ) { Text(stringResource(Res.string.action_save)) }
            }
        }
    ) { padding ->
        val buyLabel = stringResource(Res.string.rates_buy)
        val sellLabel = stringResource(Res.string.rates_sell)
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.s)
        ) {
            items(state.categories, key = { it.id }) { category ->
                val edit = state.edits[category.id]
                val buy = parseRupeesToPaise(edit?.buyText.orEmpty()) ?: 0L
                val sell = parseRupeesToPaise(edit?.sellText.orEmpty()) ?: 0L
                SectionCard(title = category.displayName(language)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        NumberField(
                            value = edit?.buyText.orEmpty(),
                            onValueChange = { viewModel.setBuy(category.id, it) },
                            label = buyLabel,
                            suffix = "₹/kg",
                            modifier = Modifier.weight(1f)
                        )
                        NumberField(
                            value = edit?.sellText.orEmpty(),
                            onValueChange = { viewModel.setSell(category.id, it) },
                            label = sellLabel,
                            suffix = "₹/kg",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (buy > 0 && sell > 0) {
                        Text(
                            stringResource(Res.string.rates_margin, formatRate(sell - buy)),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (sell > buy) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddGradeDialog(
            onAdd = { en, hi, ur, kind -> viewModel.addCategory(en, hi, ur, kind); showAdd = false },
            onDismiss = { showAdd = false }
        )
    }
}

@Composable
private fun AddGradeDialog(onAdd: (String, String, String, CategoryKind) -> Unit, onDismiss: () -> Unit) {
    var en by remember { mutableStateOf("") }
    var hi by remember { mutableStateOf("") }
    var ur by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(CategoryKind.FERROUS) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.rates_add_grade)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                TextInput(en, { en = it }, stringResource(Res.string.grade_name_en))
                TextInput(hi, { hi = it }, stringResource(Res.string.grade_name_hi))
                TextInput(ur, { ur = it }, stringResource(Res.string.grade_name_ur))
                Text(stringResource(Res.string.grade_kind), style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    CategoryKind.entries.forEach { k ->
                        ChoicePill(
                            label = stringResource(
                                when (k) {
                                    CategoryKind.FERROUS -> Res.string.kind_ferrous
                                    CategoryKind.PART -> Res.string.kind_part
                                    CategoryKind.NON_FERROUS -> Res.string.kind_non_ferrous
                                }
                            ),
                            selected = kind == k,
                            onClick = { kind = k }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(en, hi, ur, kind) }, enabled = en.isNotBlank() || hi.isNotBlank() || ur.isNotBlank()) {
                Text(stringResource(Res.string.action_add))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } }
    )
}
