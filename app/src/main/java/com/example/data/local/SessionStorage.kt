package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.nearSevaLocalityPrefs by preferencesDataStore(name = "nearseva_locality_store")

class SessionStorage(private val context: Context) {
    private val keyLocalityId = stringPreferencesKey("selected_locality_id")

    suspend fun saveSelectedLocality(localityId: String) {
        context.nearSevaLocalityPrefs.edit { prefs -> prefs[keyLocalityId] = localityId }
    }

    suspend fun loadSelectedLocality(): String? {
        return context.nearSevaLocalityPrefs.data.map { it[keyLocalityId] }.first()
    }
}
