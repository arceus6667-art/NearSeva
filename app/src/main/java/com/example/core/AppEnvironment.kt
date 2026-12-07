package com.example.core

import android.content.Context
import com.example.BuildConfig
import com.example.R
import com.google.firebase.FirebaseApp

enum class EnvironmentMode(val raw: String, val isNonProductionBannerVisible: Boolean) {
    DEVELOPMENT("development", true),
    STAGING("staging", true),
    PRODUCTION("production", false);

    companion object {
        fun fromRaw(value: String?): EnvironmentMode {
            return when (value?.trim()?.lowercase()) {
                "staging" -> STAGING
                "production", "prod" -> PRODUCTION
                else -> DEVELOPMENT
            }
        }
    }
}

data class AppEnvironmentConfig(
    val mode: EnvironmentMode,
    val isFirebaseReady: Boolean = true,
) {
    companion object {
        fun fromBuildConfig(context: Context): AppEnvironmentConfig {
            val firebaseConfigured = runCatching {
                FirebaseApp.getApps(context).isNotEmpty() ||
                    context.getString(R.string.firestore_database_id).isNotBlank()
            }.getOrDefault(false)
            return AppEnvironmentConfig(
                mode = EnvironmentMode.fromRaw(BuildConfig.APP_ENV),
                isFirebaseReady = firebaseConfigured,
            )
        }
    }
}
