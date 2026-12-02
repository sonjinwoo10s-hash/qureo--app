package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.util.UUID

private val Context.qureoDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "qureo_eg_prefs",
)

class LocalPrefsRepository(private val context: Context) {

    private object Keys {
        val DEVICE_ID = stringPreferencesKey("device_id")
        val SAVED_ACCESS_CODE = stringPreferencesKey("saved_access_code")
        val USE_PROXY_ROUTING = booleanPreferencesKey("use_proxy_routing")
    }

    suspend fun getOrCreateDeviceId(): String {
        val prefs = context.qureoDataStore.data.first()
        val existing = prefs[Keys.DEVICE_ID]
        if (!existing.isNullOrBlank()) return existing
        val generated = UUID.randomUUID().toString()
        context.qureoDataStore.edit { it[Keys.DEVICE_ID] = generated }
        return generated
    }

    suspend fun getSavedAccessCode(): String? {
        val prefs = context.qureoDataStore.data.first()
        return prefs[Keys.SAVED_ACCESS_CODE]?.takeIf { it.isNotBlank() }
    }

    suspend fun saveAccessCode(code: String) {
        context.qureoDataStore.edit { it[Keys.SAVED_ACCESS_CODE] = code.trim() }
    }

    suspend fun clearAccessCode() {
        context.qureoDataStore.edit { it.remove(Keys.SAVED_ACCESS_CODE) }
    }

    suspend fun getUseProxyRouting(): Boolean {
        val prefs = context.qureoDataStore.data.first()
        return prefs[Keys.USE_PROXY_ROUTING] ?: false
    }

    suspend fun setUseProxyRouting(enabled: Boolean) {
        context.qureoDataStore.edit { it[Keys.USE_PROXY_ROUTING] = enabled }
    }
}
