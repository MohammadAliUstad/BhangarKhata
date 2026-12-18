package com.bhangarkhata.app.ui.ratecard

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.action_save
import bhangarkhata.shared.generated.resources.ratecard_as_written
import bhangarkhata.shared.generated.resources.ratecard_discard
import bhangarkhata.shared.generated.resources.ratecard_history
import bhangarkhata.shared.generated.resources.ratecard_history_empty
import bhangarkhata.shared.generated.resources.ratecard_no_grade
import bhangarkhata.shared.generated.resources.ratecard_paste
import bhangarkhata.shared.generated.resources.ratecard_per_kg
import bhangarkhata.shared.generated.resources.ratecard_photo
import bhangarkhata.shared.generated.resources.ratecard_problem_failed
import bhangarkhata.shared.generated.resources.ratecard_problem_nothing
import bhangarkhata.shared.generated.resources.ratecard_problem_not_ready
import bhangarkhata.shared.generated.resources.ratecard_problem_offline
import bhangarkhata.shared.generated.resources.ratecard_read
import bhangarkhata.shared.generated.resources.ratecard_reading
import bhangarkhata.shared.generated.resources.ratecard_review
import bhangarkhata.shared.generated.resources.ratecard_saved
import bhangarkhata.shared.generated.resources.ratecard_set_sell
import bhangarkhata.shared.generated.resources.ratecard_source
import bhangarkhata.shared.generated.resources.ratecard_subtitle
import bhangarkhata.shared.generated.resources.ratecard_tip
import bhangarkhata.shared.generated.resources.ratecard_title
import bhangarkhata.shared.generated.resources.ratecard_unknown_source
import com.bhangarkhata.app.core.formatDay
import com.bhangarkhata.app.core.formatRate
import com.bhangarkhata.app.domain.displayName
import com.bhangarkhata.app.platform.RATE_CARD_PHOTO_SIDE
import com.bhangarkhata.app.platform.rememberPhotoPicker
import com.bhangarkhata.app.ui.components.AppTopBar
import com.bhangarkhata.app.ui.components.ButtonShape
import com.bhangarkhata.app.ui.components.ChoicePill
import com.bhangarkhata.app.ui.components.NumberField
import com.bhangarkhata.app.ui.components.SectionCard
import com.bhangarkhata.app.ui.components.SectionHeader
import com.bhangarkhata.app.ui.components.TextInput
import com.bhangarkhata.app.ui.components.currentLanguage
import com.bhangarkhata.app.ui.theme.BrandColors
import com.bhangarkhata.app.ui.theme.Radius
import com.bhangarkhata.app.ui.theme.Space
import com.bhangarkhata.database.entity.CategoryEntity
import com.bhangarkhata.database.entity.MarketRateEntity
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * Reads a mill's or broker's rate card: pasted or forwarded WhatsApp text, or a photo. Munim pulls
 * out each grade and rate (per ton cards become per kg), the person checks them, and they're kept
 * as market rates; matched ones can also go on today's board as the selling rate.
 */
@Composable
fun RateCardScreen(onBack: () -> Unit) {
    val viewModel: RateCardViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = currentLanguage()
    val pickPhoto = rememberPhotoPicker(RATE_CARD_PHOTO_SIDE) { viewModel.setImage(it) }

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(Res.string.ratecard_title),
                subtitle = stringResource(Res.string.ratecard_subtitle),
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
            contentPadding = PaddingValues(Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.m)
        ) {
            if (!state.reviewing) {
                item(key = "intake") {
                    Intake(
                        state = state,
                        onText = viewModel::setText,
                        onPhoto = pickPhoto,
                        onClearPhoto = viewModel::clearImage,
                        onRead = viewModel::read
                    )
                }
            } else {
                item(key = "review") {
                    Review(
                        state = state,
                        language = language,
                        onSource = viewModel::setSource,
                        onEdit = viewModel::editRow,
                        onSetSell = viewModel::setSellRates,
                        onSave = viewModel::save,
                        onDiscard = viewModel::discard
                    )
                }
            }

            state.problem?.let { problem ->
                item(key = "problem") {
                    Text(
                        stringResource(
                            when (problem) {
                                RateCardProblem.NOT_READY -> Res.string.ratecard_problem_not_ready
                                RateCardProblem.OFFLINE -> Res.string.ratecard_problem_offline
                                RateCardProblem.FAILED -> Res.string.ratecard_problem_failed
                                RateCardProblem.NOTHING_FOUND -> Res.string.ratecard_problem_nothing
                            }
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            state.savedCount?.let { count ->
                item(key = "saved") {
                    Text(
                        stringResource(Res.string.ratecard_saved, count.toString()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrandColors.Due
                    )
                }
            }

            item(key = "history-header") {
                SectionHeader(stringResource(Res.string.ratecard_history), Modifier.padding(top = Space.s))
            }
            val groups = state.history.groupBy { it.day to it.source }.entries.take(MAX_GROUPS)
            if (groups.isEmpty()) {
                item(key = "history-empty") {
                    Text(
                        stringResource(Res.string.ratecard_history_empty),
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(groups, key = { "${it.key.first}|${it.key.second}" }) { (key, rates) ->
                SavedCard(
                    day = key.first,
                    source = key.second,
                    rates = rates,
                    categories = state.categories,
                    language = language,
                    onDelete = viewModel::deleteSaved
                )
            }
        }
    }
}

@Composable
private fun Intake(
    state: RateCardUiState,
    onText: (String) -> Unit,
    onPhoto: () -> Unit,
    onClearPhoto: () -> Unit,
    onRead: () -> Unit
) {
    SectionCard {
        TextInput(
            value = state.text,
            onValueChange = onText,
            label = stringResource(Res.string.ratecard_paste),
            singleLine = false,
            modifier = Modifier.fillMaxWidth()
        )
        state.image?.let { bytes ->
            val bitmap = remember(bytes) { runCatching { bytes.decodeToImageBitmap() }.getOrNull() }
            if (bitmap != null) {
                Box {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(Radius.m))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(Radius.m))
                    )
                    IconButton(onClick = onClearPhoto, modifier = Modifier.align(Alignment.TopEnd)) {
                        Icon(Icons.Filled.Close, null, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            OutlinedButton(shape = ButtonShape, onClick = onPhoto, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Image, null)
                Spacer(Modifier.width(Space.s))
                Text(stringResource(Res.string.ratecard_photo))
            }
            Button(shape = ButtonShape, onClick = onRead, enabled = state.canRead, modifier = Modifier.weight(1f)) {
                if (state.reading) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(Space.s))
                    Text(stringResource(Res.string.ratecard_reading))
                } else {
                    Icon(Icons.Rounded.AutoAwesome, null)
                    Spacer(Modifier.width(Space.s))
                    Text(stringResource(Res.string.ratecard_read))
                }
            }
        }
        Text(
            stringResource(Res.string.ratecard_tip),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun Review(
    state: RateCardUiState,
    language: String,
    onSource: (String) -> Unit,
    onEdit: (Int, (RateRow) -> RateRow) -> Unit,
    onSetSell: (Boolean) -> Unit,
    onSave: () -> Unit,
    onDiscard: () -> Unit
) {
    SectionCard(title = stringResource(Res.string.ratecard_review), trailing = {
        Text(formatDay(state.day), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }) {
        TextInput(state.source, onSource, stringResource(Res.string.ratecard_source), Modifier.fillMaxWidth())
        state.rows.forEach { row ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = row.include, onCheckedChange = { on -> onEdit(row.key) { it.copy(include = on) } })
                Column(Modifier.weight(1f)) {
                    Text(row.label, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(Res.string.ratecard_as_written, row.asWritten) +
                            if (row.note.isNotBlank()) " · ${row.note}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    GradePicker(row.categoryId, state.categories, language) { id -> onEdit(row.key) { it.copy(categoryId = id) } }
                }
                Spacer(Modifier.width(Space.s))
                NumberField(
                    value = row.rateText,
                    onValueChange = { text -> onEdit(row.key) { it.copy(rateText = text) } },
                    label = stringResource(Res.string.ratecard_per_kg),
                    isError = row.include && row.ratePaise == null,
                    modifier = Modifier.width(104.dp)
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.ratecard_set_sell),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Switch(checked = state.setSellRates, onCheckedChange = onSetSell)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            OutlinedButton(shape = ButtonShape, onClick = onDiscard, modifier = Modifier.weight(1f)) {
                Text(stringResource(Res.string.ratecard_discard))
            }
            Button(
                shape = ButtonShape,
                onClick = onSave,
                enabled = !state.saving && state.rows.any { it.include && it.ratePaise != null },
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(Res.string.action_save)) }
        }
    }
}

@Composable
private fun GradePicker(
    categoryId: String?,
    categories: List<CategoryEntity>,
    language: String,
    onPick: (String?) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val name = categories.firstOrNull { it.id == categoryId }?.displayName(language)
    Box(Modifier.padding(top = Space.xs)) {
        ChoicePill(
            label = name ?: stringResource(Res.string.ratecard_no_grade),
            selected = name != null,
            onClick = { open = true }
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.ratecard_no_grade)) },
                onClick = { onPick(null); open = false }
            )
            categories.forEach { c ->
                DropdownMenuItem(
                    text = { Text(c.displayName(language)) },
                    onClick = { onPick(c.id); open = false }
                )
            }
        }
    }
}

@Composable
private fun SavedCard(
    day: String,
    source: String,
    rates: List<MarketRateEntity>,
    categories: List<CategoryEntity>,
    language: String,
    onDelete: (String) -> Unit
) {
    var editing by remember { mutableStateOf(false) }
    SectionCard(
        title = source.ifBlank { stringResource(Res.string.ratecard_unknown_source) },
        trailing = {
            TextButton(onClick = { editing = !editing }) {
                Text(formatDay(day), style = MaterialTheme.typography.labelLarge)
            }
        }
    ) {
        rates.forEach { r ->
            val grade = categories.firstOrNull { it.id == r.categoryId }?.displayName(language)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(r.label, style = MaterialTheme.typography.bodyMedium)
                    if (grade != null || r.note.isNotBlank()) {
                        Text(
                            listOfNotNull(grade, r.note.takeIf { it.isNotBlank() }).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(formatRate(r.ratePaise), style = MaterialTheme.typography.titleSmall)
                if (editing) {
                    IconButton(onClick = { onDelete(r.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

private const val MAX_GROUPS = 12
