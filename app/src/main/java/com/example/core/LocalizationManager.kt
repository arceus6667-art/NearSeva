package com.example.core

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

private val Context.nearSevaPrefs by preferencesDataStore(name = "nearseva_preferences")

enum class AppLanguage(val code: String, val nativeLabel: String) {
    ENGLISH("en", "English"),
    MARATHI("mr", "मराठी"),
    HINDI("hi", "हिन्दी");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

class LocalizationManager(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("preferred_language")

    val languageFlow: Flow<AppLanguage> = context.nearSevaPrefs.data.map { prefs ->
        AppLanguage.fromCode(prefs[keyLanguage])
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.nearSevaPrefs.edit { prefs ->
            prefs[keyLanguage] = language.code
        }
    }

    companion object {
        fun wrapContext(base: Context, languageCode: String): Context {
            val locale = Locale(languageCode)
            Locale.setDefault(locale)
            val config = Configuration(base.resources.configuration)
            config.setLocale(locale)
            config.setLayoutDirection(locale)
            return base.createConfigurationContext(config)
        }

        fun wrapContextForCompose(base: Context, languageCode: String): Context {
            val localizedResources = wrapContext(base, languageCode).resources
            return object : ContextWrapper(base) {
                override fun getResources(): Resources = localizedResources
                override fun getAssets(): AssetManager = localizedResources.assets
            }
        }

        fun localizedText(
            language: AppLanguage,
            en: String,
            mr: String,
            hi: String,
        ): String {
            return when (language) {
                AppLanguage.ENGLISH -> en
                AppLanguage.MARATHI -> mr.ifBlank { en }
                AppLanguage.HINDI -> hi.ifBlank { en }
            }
        }
    }
}
