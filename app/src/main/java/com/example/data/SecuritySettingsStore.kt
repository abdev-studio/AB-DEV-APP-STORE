package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.SecuritySettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.securityDataStore: DataStore<Preferences> by preferencesDataStore(name = "ab_store_security_prefs")

class SecuritySettingsStore(private val context: Context) {
    private object Keys {
        val STRICT_SHA256 = booleanPreferencesKey("strict_sha256")
        val HTTPS_ONLY = booleanPreferencesKey("https_only")
        val REQUIRE_SIGNING_KEY_MATCH = booleanPreferencesKey("require_signing_key_match")
        val CUSTOM_HOSTING_ENDPOINT = stringPreferencesKey("custom_hosting_endpoint")
    }

    val settingsFlow: Flow<SecuritySettings> = context.securityDataStore.data.map { prefs ->
        SecuritySettings(
            strictSha256Verification = prefs[Keys.STRICT_SHA256] ?: true,
            httpsOnlyDownloads = prefs[Keys.HTTPS_ONLY] ?: true,
            requireSigningKeyMatch = prefs[Keys.REQUIRE_SIGNING_KEY_MATCH] ?: true,
            customHostingEndpoint = prefs[Keys.CUSTOM_HOSTING_ENDPOINT] ?: ""
        )
    }

    suspend fun setStrictSha256(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.STRICT_SHA256] = enabled }
    }

    suspend fun setHttpsOnly(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.HTTPS_ONLY] = enabled }
    }

    suspend fun setRequireSigningKeyMatch(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.REQUIRE_SIGNING_KEY_MATCH] = enabled }
    }

    suspend fun setCustomHostingEndpoint(endpoint: String) {
        context.securityDataStore.edit { it[Keys.CUSTOM_HOSTING_ENDPOINT] = endpoint.trim() }
    }
}
