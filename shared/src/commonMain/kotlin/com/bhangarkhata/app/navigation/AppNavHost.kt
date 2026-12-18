package com.bhangarkhata.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import com.bhangarkhata.app.ui.insights.InsightsScreen
import com.bhangarkhata.app.ui.market.LeadsScreen
import com.bhangarkhata.app.ui.stock.StockPage
import com.bhangarkhata.app.ui.components.StaggeredEntrance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.bhangarkhata.app.ui.components.sharedAxisIn
import com.bhangarkhata.app.ui.components.sharedAxisOut
import com.bhangarkhata.app.ai.VoiceMode
import com.bhangarkhata.app.domain.PartyType
import com.bhangarkhata.app.platform.IncomingShare
import com.bhangarkhata.app.ui.ratecard.RateCardScreen
import com.bhangarkhata.app.ui.receipt.ReceiptScreen
import com.bhangarkhata.app.ui.cash.CashBookScreen
import com.bhangarkhata.app.ui.main.MainActions
import com.bhangarkhata.app.ui.main.MainScreen
import com.bhangarkhata.app.ui.parties.PartyDetailScreen
import com.bhangarkhata.app.ui.parties.PartyEditScreen
import com.bhangarkhata.app.ui.rates.RatesScreen
import com.bhangarkhata.app.ui.settings.SettingsScreen
import com.bhangarkhata.app.ui.slip.SlipDetailScreen
import com.bhangarkhata.app.ui.slip.SlipEditorScreen
import com.bhangarkhata.app.ui.trucks.TruckDetailScreen
import com.bhangarkhata.app.ui.trucks.TruckEditorScreen

@Composable
fun AppNavHost(navController: NavHostController) {
    var tab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    val back: () -> Unit = { navController.popBackStack() }

    // Mynt's shared-axis: a new screen slides in a little from the right as the old one fades away.
    val slide = with(LocalDensity.current) { 30.dp.roundToPx() }

    // A rate card forwarded from WhatsApp opens the reader, which takes it from there.
    val incoming by IncomingShare.intake.collectAsState()
    LaunchedEffect(incoming) {
        if (incoming != null) navController.navigate(Route.RateCard) { launchSingleTop = true }
    }

    NavHost(
        navController = navController,
        startDestination = Route.Main,
        enterTransition = { sharedAxisIn(forward = true, slide) },
        exitTransition = { sharedAxisOut(forward = true, slide) },
        popEnterTransition = { sharedAxisIn(forward = false, slide) },
        popExitTransition = { sharedAxisOut(forward = false, slide) }
    ) {
        composable<Route.Main> {
            MainScreen(
                tab = tab,
                onTabChange = { tab = it },
                actions = MainActions(
                    onVoicePurchase = { navController.navigate(Route.PurchaseEdit(voice = true)) },
                    onNewPurchase = { navController.navigate(Route.PurchaseEdit()) },
                    onCounterSale = { navController.navigate(Route.SaleEdit()) },
                    onNewTruck = { navController.navigate(Route.TruckEdit()) },
                    onRates = { navController.navigate(Route.Rates) },
                    onCashBook = { navController.navigate(Route.CashBook) },
                    onSettings = { navController.navigate(Route.Settings) },
                    onOpenPurchase = { navController.navigate(Route.PurchaseDetail(it)) },
                    onOpenSale = { navController.navigate(Route.SaleDetail(it)) },
                    onOpenTruck = { navController.navigate(Route.TruckDetail(it)) },
                    onOpenParty = { navController.navigate(Route.PartyDetail(it)) },
                    onAddParty = { navController.navigate(Route.PartyEdit()) },
                    onInsights = { navController.navigate(Route.Insights) },
                    onOpenStock = { navController.navigate(Route.Stock) },
                    onOpenLeads = { navController.navigate(Route.Leads) },
                    onRateCard = { navController.navigate(Route.RateCard) }
                )
            )
        }

        screen<Route.PurchaseEdit> { entry ->
            val route = entry.toRoute<Route.PurchaseEdit>()
            SlipEditorScreen(
                mode = VoiceMode.BUY,
                slipId = route.id,
                startWithVoice = route.voice,
                onBack = back,
                onSaved = { id ->
                    if (route.id != null) {
                        navController.popBackStack()
                    } else {
                        navController.navigate(Route.PurchaseDetail(id)) {
                            popUpTo<Route.PurchaseEdit> { inclusive = true }
                        }
                    }
                }
            )
        }

        screen<Route.PurchaseDetail> { entry ->
            val id = entry.toRoute<Route.PurchaseDetail>().id
            SlipDetailScreen(
                mode = VoiceMode.BUY,
                slipId = id,
                onBack = back,
                onEdit = { navController.navigate(Route.PurchaseEdit(id = id)) },
                onNextSlip = {
                    navController.navigate(Route.PurchaseEdit()) {
                        popUpTo<Route.PurchaseDetail> { inclusive = true }
                    }
                },
                onReceipt = { navController.navigate(Route.Receipt(VoiceMode.BUY.name, id)) }
            )
        }

        screen<Route.SaleEdit> { entry ->
            val route = entry.toRoute<Route.SaleEdit>()
            SlipEditorScreen(
                mode = VoiceMode.SELL,
                slipId = route.id,
                startWithVoice = route.voice,
                onBack = back,
                onSaved = { id ->
                    if (route.id != null) {
                        navController.popBackStack()
                    } else {
                        navController.navigate(Route.SaleDetail(id)) {
                            popUpTo<Route.SaleEdit> { inclusive = true }
                        }
                    }
                }
            )
        }

        screen<Route.SaleDetail> { entry ->
            val id = entry.toRoute<Route.SaleDetail>().id
            SlipDetailScreen(
                mode = VoiceMode.SELL,
                slipId = id,
                onBack = back,
                onEdit = { navController.navigate(Route.SaleEdit(id = id)) },
                onNextSlip = {
                    navController.navigate(Route.SaleEdit()) {
                        popUpTo<Route.SaleDetail> { inclusive = true }
                    }
                },
                onReceipt = { navController.navigate(Route.Receipt(VoiceMode.SELL.name, id)) }
            )
        }

        screen<Route.TruckEdit> { entry ->
            val route = entry.toRoute<Route.TruckEdit>()
            TruckEditorScreen(
                truckId = route.id,
                onBack = back,
                onSaved = { id ->
                    if (route.id != null) {
                        navController.popBackStack()
                    } else {
                        tab = MainTab.TRUCKS
                        navController.navigate(Route.TruckDetail(id)) {
                            popUpTo<Route.TruckEdit> { inclusive = true }
                        }
                    }
                }
            )
        }

        screen<Route.TruckDetail> { entry ->
            val id = entry.toRoute<Route.TruckDetail>().id
            TruckDetailScreen(
                truckId = id,
                onBack = back,
                onEdit = { navController.navigate(Route.TruckEdit(id = id)) }
            )
        }

        screen<Route.PartyDetail> { entry ->
            val id = entry.toRoute<Route.PartyDetail>().id
            PartyDetailScreen(
                partyId = id,
                onBack = back,
                onEdit = { navController.navigate(Route.PartyEdit(id = id)) },
                onOpenPurchase = { navController.navigate(Route.PurchaseDetail(it)) },
                onOpenSale = { navController.navigate(Route.SaleDetail(it)) },
                onOpenTruck = { navController.navigate(Route.TruckDetail(it)) }
            )
        }

        screen<Route.PartyEdit> { entry ->
            val route = entry.toRoute<Route.PartyEdit>()
            PartyEditScreen(
                partyId = route.id,
                initialType = route.type?.let { PartyType.of(it) },
                onBack = back,
                onSaved = { id ->
                    if (route.id != null) {
                        navController.popBackStack()
                    } else {
                        navController.navigate(Route.PartyDetail(id)) {
                            popUpTo<Route.PartyEdit> { inclusive = true }
                        }
                    }
                }
            )
        }

        screen<Route.Rates> { RatesScreen(onBack = back, onReadRateCard = { navController.navigate(Route.RateCard) }) }
        screen<Route.Receipt> { entry ->
            val route = entry.toRoute<Route.Receipt>()
            ReceiptScreen(
                mode = if (route.mode == VoiceMode.SELL.name) VoiceMode.SELL else VoiceMode.BUY,
                slipId = route.id,
                onBack = back,
                onOpenSettings = { navController.navigate(Route.Settings) }
            )
        }
        screen<Route.RateCard> { RateCardScreen(onBack = back) }
        screen<Route.Insights> {
            InsightsScreen(
                onBack = back,
                onEditRates = { navController.navigate(Route.Rates) },
                onOpenMarket = {
                    tab = MainTab.MARKET
                    navController.popBackStack(Route.Main, inclusive = false)
                },
                onReadRateCard = { navController.navigate(Route.RateCard) },
                onOpenParty = { navController.navigate(Route.PartyDetail(it)) }
            )
        }
        screen<Route.Stock> { StockPage(onBack = back, onNewTruck = { navController.navigate(Route.TruckEdit()) }) }
        screen<Route.Leads> { LeadsScreen(onBack = back) }
        screen<Route.CashBook> { CashBookScreen(onBack = back) }
        screen<Route.Settings> { SettingsScreen(onBack = back) }
    }
}

/** A pushed screen: its cards rise in one after another as it opens. */
private inline fun <reified T : Any> NavGraphBuilder.screen(
    noinline content: @Composable (NavBackStackEntry) -> Unit
) {
    composable<T> { entry -> StaggeredEntrance { content(entry) } }
}
