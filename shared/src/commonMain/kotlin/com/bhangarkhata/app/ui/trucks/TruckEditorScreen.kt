package com.bhangarkhata.app.ui.trucks

import androidx.compose.foundation.clickable
import com.bhangarkhata.app.ui.components.ButtonShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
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
import bhangarkhata.shared.generated.resources.action_save
import bhangarkhata.shared.generated.resources.slip_add_grade
import bhangarkhata.shared.generated.resources.slip_notes
import bhangarkhata.shared.generated.resources.truck_choose_mill
import bhangarkhata.shared.generated.resources.truck_driver
import bhangarkhata.shared.generated.resources.truck_edit
import bhangarkhata.shared.generated.resources.truck_freight
import bhangarkhata.shared.generated.resources.truck_in_yard
import bhangarkhata.shared.generated.resources.truck_load
import bhangarkhata.shared.generated.resources.truck_load_all
import bhangarkhata.shared.generated.resources.truck_mill
import bhangarkhata.shared.generated.resources.truck_new
import bhangarkhata.shared.generated.resources.truck_other_cost
import bhangarkhata.shared.generated.resources.truck_vehicle
import bhangarkhata.shared.generated.resources.unit_kg
import com.bhangarkhata.app.core.formatKg
import com.bhangarkhata.app.core.formatTons
import com.bhangarkhata.app.domain.PartyType
import com.bhangarkhata.app.domain.displayName
import com.bhangarkhata.app.ui.components.AppTopBar
import com.bhangarkhata.app.ui.components.NumberField
import com.bhangarkhata.app.ui.components.PartyPickerSheet
import com.bhangarkhata.app.ui.components.SectionCard
import com.bhangarkhata.app.ui.components.TextInput
import com.bhangarkhata.app.ui.components.currentLanguage
import com.bhangarkhata.app.ui.theme.Space
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun TruckEditorScreen(truckId: String?, onBack: () -> Unit, onSaved: (String) -> Unit) {
    val viewModel: TruckEditorViewModel = koinViewModel(key = "truck-edit-$truckId") { parametersOf(truckId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = currentLanguage()
    var showMillPicker by remember { mutableStateOf(false) }
    val kg = stringResource(Res.string.unit_kg)
    val stockById = state.stock.associateBy { it.category.id }

    LaunchedEffect(viewModel) { viewModel.saved.collect(onSaved) }

    Scaffold(
        topBar = {
            AppTopBar(title = stringResource(if (state.isNew) Res.string.truck_new else Res.string.truck_edit), onBack = onBack)
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(Space.l),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(formatTons(state.totalKg), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Button(shape = ButtonShape, onClick = viewModel::save, enabled = state.canSave, modifier = Modifier.height(52.dp)) {
                        Text(stringResource(Res.string.action_save))
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.m)
        ) {
            item {
                SectionCard(title = stringResource(Res.string.truck_mill)) {
                    Row(
                        Modifier.fillMaxWidth().clickable { showMillPicker = true }.padding(vertical = Space.s),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Factory, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(Space.m))
                        Text(
                            state.form.millName.ifBlank { stringResource(Res.string.truck_choose_mill) },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (state.form.millName.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        TextInput(
                            state.form.vehicleNo, { v -> viewModel.update { it.copy(vehicleNo = v) } },
                            stringResource(Res.string.truck_vehicle), modifier = Modifier.weight(1f)
                        )
                        TextInput(
                            state.form.driverName, { v -> viewModel.update { it.copy(driverName = v) } },
                            stringResource(Res.string.truck_driver), modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                SectionCard(
                    title = stringResource(Res.string.truck_load),
                    trailing = { TextButton(onClick = viewModel::loadAllFerrous) { Text(stringResource(Res.string.truck_load_all)) } }
                ) {
                    state.form.lines.forEach { line ->
                        val stockRow = stockById[line.categoryId]
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            NumberField(
                                value = line.kgText,
                                onValueChange = { viewModel.setLineKg(line.key, it) },
                                label = stockRow?.category?.displayName(language) ?: line.categoryId,
                                suffix = kg,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.removeLine(line.key) }) { Icon(Icons.Filled.Close, null) }
                        }
                        if (stockRow != null) {
                            Text(
                                stringResource(Res.string.truck_in_yard, formatKg(stockRow.kg)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(stringResource(Res.string.slip_add_grade), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        state.categories.forEach { c ->
                            AssistChip(
                                onClick = { viewModel.addLine(c.id) },
                                label = { Text(c.displayName(language)) },
                                leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(AssistChipDefaults.IconSize)) }
                            )
                        }
                    }
                }
            }

            item {
                SectionCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        NumberField(
                            state.form.freightText, { v -> viewModel.update { it.copy(freightText = v) } },
                            stringResource(Res.string.truck_freight), suffix = "₹", modifier = Modifier.weight(1f)
                        )
                        NumberField(
                            state.form.otherText, { v -> viewModel.update { it.copy(otherText = v) } },
                            stringResource(Res.string.truck_other_cost), suffix = "₹", modifier = Modifier.weight(1f)
                        )
                    }
                    TextInput(
                        state.form.notes, { v -> viewModel.update { it.copy(notes = v) } },
                        stringResource(Res.string.slip_notes), singleLine = false
                    )
                }
            }
        }
    }

    if (showMillPicker) {
        PartyPickerSheet(
            parties = state.parties,
            preferredTypes = setOf(PartyType.MILL),
            allowWalkIn = false,
            onPick = { viewModel.pickMill(it); showMillPicker = false },
            onWalkIn = {},
            onCreate = { viewModel.createMill(it); showMillPicker = false },
            onDismiss = { showMillPicker = false }
        )
    }
}
