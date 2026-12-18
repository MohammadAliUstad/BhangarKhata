package com.bhangarkhata.app.ui.main

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.app_name
import bhangarkhata.shared.generated.resources.fab_add_party
import bhangarkhata.shared.generated.resources.fab_new_purchase
import bhangarkhata.shared.generated.resources.home_new_truck
import bhangarkhata.shared.generated.resources.settings_title
import bhangarkhata.shared.generated.resources.tab_home
import bhangarkhata.shared.generated.resources.tab_khata
import bhangarkhata.shared.generated.resources.tab_slips
import bhangarkhata.shared.generated.resources.tab_market
import bhangarkhata.shared.generated.resources.tab_trucks
import com.bhangarkhata.app.core.formatDay
import com.bhangarkhata.app.core.today
import com.bhangarkhata.app.data.SettingsRepository
import com.bhangarkhata.app.navigation.MainTab
import com.bhangarkhata.app.ui.assistant.AssistantOverlay
import com.bhangarkhata.app.ui.components.RoundIconButton
import com.bhangarkhata.app.ui.components.ButtonShape
import com.bhangarkhata.app.ui.components.DoubleRule
import com.bhangarkhata.app.ui.components.pressClickable
import com.bhangarkhata.app.ui.theme.Paper
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.sp
import bhangarkhata.shared.generated.resources.asst_name
import com.bhangarkhata.app.ui.components.pressScale
import com.bhangarkhata.app.ui.components.sharedAxisIn
import com.bhangarkhata.app.ui.components.sharedAxisOut
import com.bhangarkhata.app.ui.home.HomeScreen
import com.bhangarkhata.app.ui.parties.PartiesScreen
import com.bhangarkhata.app.ui.slips.SlipsScreen
import com.bhangarkhata.app.ui.market.MarketScreen
import com.bhangarkhata.app.ui.theme.Space
import com.bhangarkhata.app.ui.theme.isDark
import com.bhangarkhata.app.ui.trucks.TrucksScreen
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

class MainViewModel(settingsRepository: SettingsRepository) : ViewModel() {
    val businessName: StateFlow<String> = settingsRepository.settings.map { it.businessName }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")
}

/** Everything the tabs can ask the app to open. */
class MainActions(
    val onVoicePurchase: () -> Unit,
    val onNewPurchase: () -> Unit,
    val onCounterSale: () -> Unit,
    val onNewTruck: () -> Unit,
    val onRates: () -> Unit,
    val onCashBook: () -> Unit,
    val onSettings: () -> Unit,
    val onOpenPurchase: (String) -> Unit,
    val onOpenSale: (String) -> Unit,
    val onOpenTruck: (String) -> Unit,
    val onOpenParty: (String) -> Unit,
    val onAddParty: () -> Unit,
    val onInsights: () -> Unit,
    val onOpenStock: () -> Unit,
    val onOpenLeads: () -> Unit,
    val onRateCard: () -> Unit
)

private data class TabSpec(val tab: MainTab, val label: StringResource, val icon: ImageVector)

private val tabs = listOf(
    TabSpec(MainTab.HOME, Res.string.tab_home, Icons.Rounded.Home),
    TabSpec(MainTab.SLIPS, Res.string.tab_slips, Icons.AutoMirrored.Rounded.ReceiptLong),
    TabSpec(MainTab.KHATA, Res.string.tab_khata, Icons.AutoMirrored.Rounded.MenuBook),
    TabSpec(MainTab.MARKET, Res.string.tab_market, Icons.Rounded.Public),
    TabSpec(MainTab.TRUCKS, Res.string.tab_trucks, Icons.Rounded.LocalShipping)
)

private val DockHeight = 60.dp

@Composable
fun MainScreen(tab: MainTab, onTabChange: (MainTab) -> Unit, actions: MainActions) {
    val viewModel: MainViewModel = koinViewModel()
    val businessName by viewModel.businessName.collectAsStateWithLifecycle()
    var assistantOpen by rememberSaveable { mutableStateOf(false) }
    val openAssistant = { assistantOpen = true }
    val slide = with(LocalDensity.current) { 30.dp.roundToPx() }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                MainHeader(
                    title = businessName.ifBlank { stringResource(Res.string.app_name) },
                    onSettings = actions.onSettings
                )
            },
            bottomBar = {
                Dock(current = tab, onSelect = onTabChange, onAssistant = openAssistant)
            },
            floatingActionButton = { TabFab(tab, actions) }
        ) { padding ->
            // The dock floats over the lists, so they scroll on under it.
            val listPadding = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + Space.l
            )
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    sharedAxisIn(forward, slide) togetherWith sharedAxisOut(forward, slide)
                },
                label = "tab"
            ) { shown ->
                when (shown) {
                    MainTab.HOME -> HomeScreen(
                        contentPadding = listPadding,
                        onVoicePurchase = openAssistant,
                        onNewPurchase = actions.onNewPurchase,
                        onCounterSale = actions.onCounterSale,
                        onNewTruck = actions.onNewTruck,
                        onRates = actions.onRates,
                        onCashBook = actions.onCashBook,
                        onOpenPurchase = actions.onOpenPurchase,
                        onOpenStock = actions.onOpenStock,
                        onOpenTrucks = { onTabChange(MainTab.TRUCKS) },
                        onInsights = actions.onInsights
                    )
                    MainTab.SLIPS -> SlipsScreen(listPadding, actions.onOpenPurchase, actions.onOpenSale)
                    MainTab.KHATA -> PartiesScreen(listPadding, actions.onOpenParty)
                    MainTab.MARKET -> MarketScreen(listPadding, actions.onOpenLeads)
                    MainTab.TRUCKS -> TrucksScreen(listPadding, actions.onOpenTruck)
                }
            }
        }
        AssistantOverlay(open = assistantOpen, onClose = { assistantOpen = false })
    }
}

@Composable
private fun MainHeader(title: String, onSettings: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(top = Space.m, bottom = Space.xs)
    ) {
        Row(Modifier.padding(horizontal = Space.l), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(
                    formatDay(today()).uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.6.sp),
                    color = Paper.KhataRed
                )
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            RoundIconButton(Icons.Rounded.Settings, stringResource(Res.string.settings_title), onSettings)
        }
        DoubleRule(Modifier.padding(top = Space.s))
    }
}

/** The tab's own action, swapping with a pop as tabs change. */
@Composable
private fun TabFab(tab: MainTab, actions: MainActions) {
    AnimatedContent(
        targetState = tab,
        transitionSpec = {
            (scaleIn(spring(dampingRatio = 0.6f, stiffness = 500f), initialScale = 0.6f) + fadeIn(tween(150))) togetherWith
                (scaleOut(tween(120), targetScale = 0.6f) + fadeOut(tween(120)))
        },
        contentAlignment = Alignment.BottomEnd,
        label = "fab"
    ) { shown ->
        val spec: Triple<ImageVector, StringResource, () -> Unit>? = when (shown) {
            MainTab.SLIPS -> Triple(Icons.Rounded.Add, Res.string.fab_new_purchase, actions.onNewPurchase)
            MainTab.KHATA -> Triple(Icons.Rounded.PersonAdd, Res.string.fab_add_party, actions.onAddParty)
            MainTab.TRUCKS -> Triple(Icons.Rounded.LocalShipping, Res.string.home_new_truck, actions.onNewTruck)
            else -> null
        }
        if (spec != null) {
            val source = remember { MutableInteractionSource() }
            ExtendedFloatingActionButton(
                onClick = spec.third,
                icon = { Icon(spec.first, null) },
                text = { Text(stringResource(spec.second)) },
                shape = ButtonShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                interactionSource = source,
                modifier = Modifier.pressScale(source)
            )
        } else {
            Spacer(Modifier.size(0.dp))
        }
    }
}

/**
 * The register's index strip: flat on the page under a ruled edge, the tabs in a row with a red
 * underline that stretches over to the chosen tab (leading edge quick, trailing edge lazy), and
 * Munim's mic as a red seal at the end.
 */
@Composable
private fun Dock(current: MainTab, onSelect: (MainTab) -> Unit, onAssistant: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .navigationBarsPadding()
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.onSurface))
        Spacer(Modifier.height(2.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outlineVariant))
        Row(
            Modifier.fillMaxWidth().height(DockHeight).padding(start = Space.xs, end = Space.m),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IndexTabs(current, onSelect, Modifier.weight(1f))
            Spacer(Modifier.width(Space.s))
            SealButton(onClick = onAssistant)
        }
    }
}

@Composable
private fun IndexTabs(current: MainTab, onSelect: (MainTab) -> Unit, modifier: Modifier) {
    val bounds = remember { mutableStateMapOf<MainTab, Rect>() }
    val left = remember { Animatable(Float.NaN) }
    val right = remember { Animatable(Float.NaN) }
    val target = bounds[current]
    LaunchedEffect(current, target) {
        val to = target ?: return@LaunchedEffect
        if (left.value.isNaN()) {
            left.snapTo(to.left)
            right.snapTo(to.right)
            return@LaunchedEffect
        }
        val movingRight = to.left > left.value
        val lead = spring<Float>(dampingRatio = 0.72f, stiffness = 900f)
        val trail = spring<Float>(dampingRatio = 0.8f, stiffness = 220f)
        launch { left.animateTo(to.left, if (movingRight) trail else lead) }
        launch { right.animateTo(to.right, if (movingRight) lead else trail) }
    }
    val ink = Paper.KhataRed
    val inset = with(LocalDensity.current) { 14.dp.toPx() }
    val thick = with(LocalDensity.current) { 3.dp.toPx() }

    Row(
        modifier
            .fillMaxHeight()
            .drawBehind {
                if (left.value.isNaN()) return@drawBehind
                val w = (right.value - left.value - 2 * inset).coerceAtLeast(0f)
                drawRect(
                    color = ink,
                    topLeft = Offset(left.value + inset, size.height - thick - 6.dp.toPx()),
                    size = Size(w, thick)
                )
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { spec ->
            DockTab(
                spec = spec,
                selected = current == spec.tab,
                onClick = { if (current != spec.tab) onSelect(spec.tab) },
                modifier = Modifier
                    .weight(1f)
                    .onGloballyPositioned { bounds[spec.tab] = it.boundsInParent() }
            )
        }
    }
}

/** Munim's mic as a red wax seal: a ringed disc, tilted a touch, that presses in. */
@Composable
private fun SealButton(onClick: () -> Unit) {
    val name = stringResource(Res.string.asst_name)
    Box(
        Modifier
            .size(54.dp)
            .graphicsLayer { rotationZ = -8f }
            .pressClickable(CircleShape, pressedScale = 0.88f, onClickLabel = name, onClick = onClick)
            .background(Paper.KhataRed, CircleShape)
            .padding(4.dp)
            .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Rounded.Mic, name, tint = Color.White, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun DockTab(spec: TabSpec, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val tint by animateColorAsState(
        if (selected) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.75f),
        tween(220),
        label = "dockTint"
    )
    val source = remember { MutableInteractionSource() }
    Column(
        modifier
            .fillMaxHeight()
            .pressScale(source, 0.9f)
            .selectable(
                selected = selected,
                role = Role.Tab,
                interactionSource = source,
                indication = null,
                onClick = onClick
            )
            .padding(bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(spec.icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(2.dp))
        Text(
            stringResource(spec.label).uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
