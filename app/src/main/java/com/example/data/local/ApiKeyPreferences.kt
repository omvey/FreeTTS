package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.network.ApiKeyConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.apiKeysDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "kelamsuara_api_keys"
)

data class StoredApiKeys(
    val geminiKey: String = "",
    val openRouterKey: String = ""
)

class ApiKeyPreferences(private val context: Context) {

    private object Keys {
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val OPENROUTER_API_KEY = stringPreferencesKey("openrouter_api_key")
    }

    val keysFlow: Flow<StoredApiKeys> = context.apiKeysDataStore.data.map { prefs ->
        val gemini = prefs[Keys.GEMINI_API_KEY].orEmpty().trim()
        val openRouter = prefs[Keys.OPENROUTER_API_KEY].orEmpty().trim()
        ApiKeyConfig.updateManualKeys(gemini, openRouter)
        StoredApiKeys(geminiKey = gemini, openRouterKey = openRouter)
    }

    suspend fun saveKeys(geminiKey: String, openRouterKey: String) {
        val cleanGemini = geminiKey.trim()
        val cleanOpenRouter = openRouterKey.trim()
        ApiKeyConfig.updateManualKeys(cleanGemini, cleanOpenRouter)
        context.apiKeysDataStore.edit { prefs ->
            if (cleanGemini.isEmpty()) {
                prefs.remove(Keys.GEMINI_API_KEY)
            } else {
                prefs[Keys.GEMINI_API_KEY] = cleanGemini
            }
            if (cleanOpenRouter.isEmpty()) {
                prefs.remove(Keys.OPENROUTER_API_KEY)
            } else {
                prefs[Keys.OPENROUTER_API_KEY] = cleanOpenRouter
            }
        }
    }

    suspend fun clearKeys() {
        ApiKeyConfig.updateManualKeys("", "")
        context.apiKeysDataStore.edit { prefs ->
            prefs.remove(Keys.GEMINI_API_KEY)
            prefs.remove(Keys.OPENROUTER_API_KEY)
        }
    }
}
