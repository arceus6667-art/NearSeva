package com.example.core

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import androidx.datastore.preferences.core.booleanPreferencesKey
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

data class StoredOnboardingPrefs(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val languageSelected: Boolean = false,
    val preferredRole: Role? = null,
)

class LocalizationManager(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("preferred_language")
    private val keyLanguageSelected = booleanPreferencesKey("language_selected")
    private val keyPreferredRole = stringPreferencesKey("preferred_role")

    val languageFlow: Flow<AppLanguage> = context.nearSevaPrefs.data.map { prefs ->
        AppLanguage.fromCode(prefs[keyLanguage])
    }

    val onboardingPrefsFlow: Flow<StoredOnboardingPrefs> = context.nearSevaPrefs.data.map { prefs ->
        StoredOnboardingPrefs(
            language = AppLanguage.fromCode(prefs[keyLanguage]),
            languageSelected = prefs[keyLanguageSelected] == true,
            preferredRole = prefs[keyPreferredRole]?.let { Role.fromKey(it) },
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.nearSevaPrefs.edit { prefs ->
            prefs[keyLanguage] = language.code
            prefs[keyLanguageSelected] = true
        }
    }

    suspend fun savePreferredRole(role: Role) {
        context.nearSevaPrefs.edit { prefs ->
            prefs[keyPreferredRole] = role.key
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
