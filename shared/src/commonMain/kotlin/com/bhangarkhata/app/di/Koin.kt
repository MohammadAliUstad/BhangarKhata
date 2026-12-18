package com.bhangarkhata.app.di

import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.bhangarkhata.app.account.AccountManager
import com.bhangarkhata.app.ai.AiConfig
import com.bhangarkhata.app.ai.AssistantSaver
import com.bhangarkhata.app.ai.AssistantService
import com.bhangarkhata.app.ai.RateCardService
import com.bhangarkhata.app.ui.assistant.AssistantViewModel
import com.bhangarkhata.app.ai.LocalVoiceParser
import com.bhangarkhata.app.ai.VoiceEntryService
import com.bhangarkhata.app.ai.VoiceMode
import com.bhangarkhata.app.data.CashRepository
import com.bhangarkhata.app.data.CatalogRepository
import com.bhangarkhata.app.data.InsightsRepository
import com.bhangarkhata.app.data.LeadRepository
import com.bhangarkhata.app.ai.MarketService
import com.bhangarkhata.app.ui.market.LeadsViewModel
import com.bhangarkhata.app.ui.market.MarketViewModel
import com.bhangarkhata.app.data.MarketRateRepository
import com.bhangarkhata.app.data.PartyRepository
import com.bhangarkhata.app.data.ReportRepository
import com.bhangarkhata.app.data.SettingsRepository
import com.bhangarkhata.app.data.TradeRepository
import com.bhangarkhata.app.domain.PartyType
import com.bhangarkhata.app.platform.platformModule
import com.bhangarkhata.app.sync.LocalTables
import com.bhangarkhata.app.sync.SyncEngine
import com.bhangarkhata.app.ui.account.BusinessSetupViewModel
import com.bhangarkhata.app.ui.account.FamilyViewModel
import com.bhangarkhata.app.ui.account.SignInViewModel
import com.bhangarkhata.app.ui.insights.InsightsViewModel
import com.bhangarkhata.app.ui.cash.CashBookViewModel
import com.bhangarkhata.app.ui.ratecard.RateCardViewModel
import com.bhangarkhata.app.ui.home.HomeViewModel
import com.bhangarkhata.app.ui.main.MainViewModel
import com.bhangarkhata.app.ui.parties.PartiesViewModel
import com.bhangarkhata.app.ui.parties.PartyDetailViewModel
import com.bhangarkhata.app.ui.parties.PartyEditViewModel
import com.bhangarkhata.app.ui.rates.RatesViewModel
import com.bhangarkhata.app.ui.settings.SettingsViewModel
import com.bhangarkhata.app.ui.slip.SlipDetailViewModel
import com.bhangarkhata.app.ui.slip.SlipEditorViewModel
import com.bhangarkhata.app.ui.slips.SlipsViewModel
import com.bhangarkhata.app.ui.stock.StockViewModel
import com.bhangarkhata.app.ui.trucks.TruckDetailViewModel
import com.bhangarkhata.app.ui.trucks.TruckEditorViewModel
import com.bhangarkhata.app.ui.trucks.TrucksViewModel
import com.bhangarkhata.database.BhangarDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.IO
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module

fun initKoin(
    aiBaseUrl: String,
    aiAppKey: String,
    appDeclaration: KoinAppDeclaration = {}
) = startKoin {
    appDeclaration()
    modules(
        platformModule,
        module { single { AiConfig(baseUrl = aiBaseUrl, appKey = aiAppKey) } },
        databaseModule,
        repositoryModule,
        viewModelModule
    )
}

private val databaseModule = module {
    single<BhangarDatabase> {
        get<RoomDatabase.Builder<BhangarDatabase>>()
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
    }
    single { get<BhangarDatabase>().categoryDao() }
    single { get<BhangarDatabase>().rateDao() }
    single { get<BhangarDatabase>().partyDao() }
    single { get<BhangarDatabase>().stockDao() }
    single { get<BhangarDatabase>().purchaseDao() }
    single { get<BhangarDatabase>().saleDao() }
    single { get<BhangarDatabase>().paymentDao() }
    single { get<BhangarDatabase>().expenseDao() }
    single { get<BhangarDatabase>().dayCloseDao() }
    single { get<BhangarDatabase>().marketRateDao() }
    single { get<BhangarDatabase>().syncRowDao() }
    single { get<BhangarDatabase>().leadDao() }
}

private val repositoryModule = module {
    single { CatalogRepository(categoryDao = get(), rateDao = get()) }
    single { PartyRepository(partyDao = get(), purchaseDao = get(), saleDao = get(), paymentDao = get()) }
    single { TradeRepository(purchaseDao = get(), saleDao = get()) }
    single { CashRepository(paymentDao = get(), expenseDao = get(), dayCloseDao = get()) }
    single { ReportRepository(stockDao = get(), catalogRepository = get(), tradeRepository = get()) }
    single { SettingsRepository(dataStore = get()) }
    single { MarketRateRepository(dao = get()) }
    single {
        InsightsRepository(
            catalogRepository = get(),
            tradeRepository = get(),
            reportRepository = get(),
            partyRepository = get(),
            cashRepository = get(),
            marketRateRepository = get(),
            settingsRepository = get(),
            marketService = get(),
            leadRepository = get()
        )
    }
    single { LeadRepository(dao = get()) }
    single { MarketService(config = get(), settingsRepository = get()) }
    // Sign-in and the family's shared khata live as long as the app.
    single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single { LocalTables(db = get()) }
    single {
        SyncEngine(db = get(), local = get(), syncRows = get(), cloud = get(), settings = get(), scope = get())
    }
    single {
        AccountManager(auth = get(), cloud = get(), settings = get(), sync = get(), local = get(), scope = get())
    }
    single { RateCardService(config = get(), catalogRepository = get(), settingsRepository = get()) }
    single { LocalVoiceParser() }
    single {
        VoiceEntryService(
            config = get(),
            catalogRepository = get(),
            partyRepository = get(),
            settingsRepository = get(),
            localParser = get()
        )
    }
    single {
        AssistantService(
            config = get(),
            catalogRepository = get(),
            partyRepository = get(),
            tradeRepository = get(),
            reportRepository = get(),
            settingsRepository = get(),
            localParser = get()
        )
    }
    single {
        AssistantSaver(tradeRepository = get(), cashRepository = get(), partyRepository = get(), catalogRepository = get())
    }
}

private val viewModelModule = module {
    viewModel { MainViewModel(settingsRepository = get()) }
    viewModel {
        AssistantViewModel(service = get(), saver = get(), partyRepository = get(), settingsRepository = get())
    }
    viewModel {
        HomeViewModel(
            tradeRepository = get(),
            catalogRepository = get(),
            cashRepository = get(),
            reportRepository = get(),
            settingsRepository = get()
        )
    }
    viewModel { (mode: VoiceMode, id: String?) ->
        SlipEditorViewModel(
            mode = mode,
            slipId = id,
            catalogRepository = get(),
            partyRepository = get(),
            tradeRepository = get(),
            settingsRepository = get(),
            voiceEntryService = get()
        )
    }
    viewModel { (mode: VoiceMode, id: String) ->
        SlipDetailViewModel(
            mode = mode,
            slipId = id,
            tradeRepository = get(),
            catalogRepository = get(),
            partyRepository = get(),
            settingsRepository = get()
        )
    }
    viewModel { SlipsViewModel(tradeRepository = get(), catalogRepository = get()) }
    viewModel { RatesViewModel(catalogRepository = get()) }
    viewModel { PartiesViewModel(partyRepository = get()) }
    viewModel { (id: String) ->
        PartyDetailViewModel(partyId = id, partyRepository = get(), cashRepository = get(), settingsRepository = get())
    }
    viewModel { (id: String?, type: PartyType?) ->
        PartyEditViewModel(partyId = id, initialType = type, partyRepository = get())
    }
    viewModel { StockViewModel(reportRepository = get(), settingsRepository = get()) }
    viewModel { TrucksViewModel(reportRepository = get()) }
    viewModel { (id: String?) ->
        TruckEditorViewModel(truckId = id, tradeRepository = get(), partyRepository = get(), reportRepository = get())
    }
    viewModel { (id: String) ->
        TruckDetailViewModel(
            truckId = id,
            tradeRepository = get(),
            cashRepository = get(),
            reportRepository = get(),
            catalogRepository = get(),
            settingsRepository = get()
        )
    }
    viewModel { CashBookViewModel(cashRepository = get()) }
    viewModel { SettingsViewModel(settingsRepository = get(), aiConfig = get()) }
    viewModel { RateCardViewModel(service = get(), marketRateRepository = get(), catalogRepository = get()) }
    viewModel { InsightsViewModel(repository = get()) }
    viewModel { MarketViewModel(service = get(), leads = get()) }
    viewModel { LeadsViewModel(repository = get()) }
    viewModel { SignInViewModel(auth = get()) }
    viewModel { BusinessSetupViewModel(account = get(), settings = get()) }
    viewModel { FamilyViewModel(account = get()) }
}
