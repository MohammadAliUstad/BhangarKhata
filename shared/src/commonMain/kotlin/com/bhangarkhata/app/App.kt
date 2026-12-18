package com.bhangarkhata.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import com.bhangarkhata.app.account.AccountManager
import com.bhangarkhata.app.account.AccountState
import com.bhangarkhata.app.data.CatalogRepository
import com.bhangarkhata.app.navigation.AppNavHost
import com.bhangarkhata.app.ui.account.BusinessSetupScreen
import com.bhangarkhata.app.ui.account.SignInScreen
import com.bhangarkhata.app.ui.theme.BhangarTheme
import org.koin.compose.koinInject

@Composable
fun App() {
    val catalogRepository: CatalogRepository = koinInject()
    val account: AccountManager = koinInject()
    val accountState by account.state.collectAsStateWithLifecycle()

    BhangarTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when (accountState) {
                AccountState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                AccountState.SignedOut -> SignInScreen()
                is AccountState.NeedsBusiness -> BusinessSetupScreen()
                // Signed in with a business, or a build without accounts: the khata itself.
                AccountState.LocalOnly, is AccountState.Ready -> {
                    // Runs again after each sign-in, since signing out empties the tables.
                    LaunchedEffect(accountState::class) {
                        catalogRepository.ensureSeeded()
                        catalogRepository.carryRatesForwardIfNeeded()
                    }
                    AppNavHost(navController = rememberNavController())
                }
            }
        }
    }
}
