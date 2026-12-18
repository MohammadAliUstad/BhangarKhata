package com.bhangarkhata.app

import android.app.Application
import com.bhangarkhata.app.di.initKoin
import org.koin.android.ext.koin.androidContext

class BhangarKhataApp : Application() {
    override fun onCreate() {
        super.onCreate()

        initKoin(
            aiBaseUrl = BuildConfig.AI_BASE_URL,
            aiAppKey = BuildConfig.AI_APP_KEY,
            appDeclaration = {
                androidContext(this@BhangarKhataApp)
            }
        )
    }
}
