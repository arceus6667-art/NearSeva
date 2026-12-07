package com.example

import android.app.Application
import android.content.Context
import com.example.core.AppEnvironmentConfig
import com.example.core.LocalizationManager
import com.example.data.local.SessionStorage
import com.example.data.repository.NearSevaRepository
import com.google.firebase.FirebaseApp

class AppContainer(context: Context) {
    val envConfig: AppEnvironmentConfig = AppEnvironmentConfig.fromBuildConfig(context)
    val localizationManager = LocalizationManager(context)
    val sessionStorage = SessionStorage(context)
    val repository = NearSevaRepository(
        context = context,
        env = envConfig,
        storage = sessionStorage,
    )
}

class NearSevaApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        runCatching { FirebaseApp.initializeApp(this) }
        container = AppContainer(applicationContext)
    }
}
