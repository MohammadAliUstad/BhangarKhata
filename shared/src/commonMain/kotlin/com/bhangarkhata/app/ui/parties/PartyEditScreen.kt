package com.bhangarkhata.app.ui.parties

import androidx.compose.foundation.layout.Arrangement
import com.bhangarkhata.app.ui.components.ButtonShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.action_save
import bhangarkhata.shared.generated.resources.party_city
import bhangarkhata.shared.generated.resources.party_edit
import bhangarkhata.shared.generated.resources.party_gstin
import bhangarkhata.shared.generated.resources.party_name
import bhangarkhata.shared.generated.resources.party_new
import bhangarkhata.shared.generated.resources.party_notes
import bhangarkhata.shared.generated.resources.party_phone
import bhangarkhata.shared.generated.resources.party_type
import com.bhangarkhata.app.data.PartyRepository
import com.bhangarkhata.app.domain.PartyType
import com.bhangarkhata.app.ui.components.AppTopBar
import com.bhangarkhata.app.ui.components.TextInput
import com.bhangarkhata.app.ui.components.partyTypeLabel
import com.bhangarkhata.app.ui.theme.Space
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

data class PartyForm(
    val loaded: Boolean = false,
    val name: String = "",
    val phone: String = "",
    val type: PartyType = PartyType.MERCHANT,
    val city: String = "",
    val gstin: String = "",
    val notes: String = ""
)

class PartyEditViewModel(
    private val partyId: String?,
    initialType: PartyType?,
    private val partyRepository: PartyRepository
) : ViewModel() {
    private val _form = MutableStateFlow(PartyForm(loaded = partyId == null, type = initialType ?: PartyType.MERCHANT))
    val form: StateFlow<PartyForm> = _form.asStateFlow()

    private val _saved = Channel<String>(Channel.BUFFERED)
    val saved: Flow<String> = _saved.receiveAsFlow()

    init {
        if (partyId != null) {
            viewModelScope.launch {
                partyRepository.get(partyId)?.let { p ->
                    _form.value = PartyForm(
                        loaded = true, name = p.name, phone = p.phone, type = PartyType.of(p.type),
                        city = p.city, gstin = p.gstin, notes = p.notes
                    )
                }
            }
        }
    }

    fun update(transform: (PartyForm) -> PartyForm) = _form.update(transform)

    fun save() {
        val f = _form.value
        if (f.name.isBlank() || !f.loaded) return
        viewModelScope.launch {
            val saved = partyRepository.save(partyId, f.name, f.phone, f.type, f.city, f.gstin, f.notes)
            _saved.send(saved.id)
        }
    }
}

@Composable
fun PartyEditScreen(
    partyId: String?,
    initialType: PartyType?,
    onBack: () -> Unit,
    onSaved: (String) -> Unit
) {
    val viewModel: PartyEditViewModel = koinViewModel(key = "party-edit-$partyId") { parametersOf(partyId, initialType) }
    val form by viewModel.form.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) { viewModel.saved.collect(onSaved) }

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(if (partyId == null) Res.string.party_new else Res.string.party_edit),
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.m)
        ) {
            TextInput(form.name, { v -> viewModel.update { it.copy(name = v) } }, stringResource(Res.string.party_name))
            TextInput(
                form.phone, { v -> viewModel.update { it.copy(phone = v) } }, stringResource(Res.string.party_phone),
                keyboardType = KeyboardType.Phone
            )
            Text(stringResource(Res.string.party_type), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                PartyType.entries.forEach { t ->
                    ChoicePill(
                        label = partyTypeLabel(t),
                        selected = form.type == t,
                        onClick = { viewModel.update { it.copy(type = t) } }
                    )
                }
            }
            TextInput(form.city, { v -> viewModel.update { it.copy(city = v) } }, stringResource(Res.string.party_city))
            TextInput(form.gstin, { v -> viewModel.update { it.copy(gstin = v) } }, stringResource(Res.string.party_gstin))
            TextInput(
                form.notes, { v -> viewModel.update { it.copy(notes = v) } }, stringResource(Res.string.party_notes),
                singleLine = false
            )
            Button(shape = ButtonShape, 
                onClick = viewModel::save,
                enabled = form.name.isNotBlank() && form.loaded,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text(stringResource(Res.string.action_save)) }
        }
    }
}
