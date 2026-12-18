package com.bhangarkhata.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.bhangarkhata.app.account.CurrentActivity
import com.bhangarkhata.app.platform.IncomingShare
import com.bhangarkhata.app.platform.readSharedIntent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        CurrentActivity.set(this)
        enableEdgeToEdge()
        // Only a fresh launch carries a new share; after rotation the same intent would repeat it.
        if (savedInstanceState == null) takeShare(intent)
        setContent {
            App()
        }
    }

    override fun onDestroy() {
        CurrentActivity.clear(this)
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        takeShare(intent)
    }

    /** A rate message or rate card forwarded from WhatsApp goes to the rate card reader. */
    private fun takeShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val context = applicationContext
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { readSharedIntent(context, intent) }?.let(IncomingShare::offer)
        }
    }
}
