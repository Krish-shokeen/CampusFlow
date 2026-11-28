package com.example.campusflow.data.preferences

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.campusflow.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

val Context.erpDataStore: DataStore<Preferences> by preferencesDataStore(name = "erp_prefs")

data class ErpConnectionConfig(
    val baseUrl: String = defaultBaseUrl(),
    val bearerToken: String = BuildConfig.DEV_MOCK_ERP_TOKEN,
    val lastSuccessfulSyncMillis: Long = 0L,
    val lastSuccessfulEndpoint: String = ""
) {
    companion object {
        const val DEFAULT_EMULATOR_BASE_URL = "http://10.0.2.2:8000/"
        const val DEFAULT_LOCALHOST_BASE_URL = "http://127.0.0.1:8000/"

        fun isLikelyEmulator(): Boolean {
            val fingerprint = runCatching { Build.FINGERPRINT }.getOrNull().orEmpty()
            val model = runCatching { Build.MODEL }.getOrNull().orEmpty()
            val product = runCatching { Build.PRODUCT }.getOrNull().orEmpty()
            val hardware = runCatching { Build.HARDWARE }.getOrNull().orEmpty()
            return fingerprint.startsWith("generic", ignoreCase = true) ||
                fingerprint.startsWith("unknown", ignoreCase = true) ||
                model.contains("google_sdk", ignoreCase = true) ||
                model.contains("Emulator", ignoreCase = true) ||
                model.contains("Android SDK built for", ignoreCase = true) ||
                product.contains("sdk", ignoreCase = true) ||
                hardware.contains("ranchu", ignoreCase = true) ||
                hardware.contains("goldfish", ignoreCase = true)
        }

        fun defaultBaseUrl(): String =
            if (isLikelyEmulator()) DEFAULT_EMULATOR_BASE_URL else DEFAULT_LOCALHOST_BASE_URL
    }
}

class ErpPreferencesRepository(private val dataStore: DataStore<Preferences>) {

    private object Keys {
        val BASE_URL = stringPreferencesKey("erp_base_url")
        val BEARER_TOKEN = stringPreferencesKey("erp_dev_bearer_token")
        val LAST_SUCCESS_MILLIS = longPreferencesKey("erp_last_success_millis")
        val LAST_SUCCESS_ENDPOINT = stringPreferencesKey("erp_last_success_endpoint")
    }

    val configFlow: Flow<ErpConnectionConfig> = dataStore.data.map { prefs ->
        ErpConnectionConfig(
            baseUrl = normalizeBaseUrl(prefs[Keys.BASE_URL] ?: ErpConnectionConfig.defaultBaseUrl()),
            bearerToken = prefs[Keys.BEARER_TOKEN] ?: BuildConfig.DEV_MOCK_ERP_TOKEN,
            lastSuccessfulSyncMillis = prefs[Keys.LAST_SUCCESS_MILLIS] ?: 0L,
            lastSuccessfulEndpoint = prefs[Keys.LAST_SUCCESS_ENDPOINT] ?: ""
        )
    }

    suspend fun getCurrentConfig(): ErpConnectionConfig = configFlow.first()

    suspend fun updateEndpointConfig(baseUrl: String, bearerToken: String) {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        dataStore.edit { prefs ->
            prefs[Keys.BASE_URL] = cleanUrl
            prefs[Keys.BEARER_TOKEN] = bearerToken.trim()
        }
    }

    suspend fun recordSuccessfulRequest(endpointLabel: String, timestampMillis: Long = System.currentTimeMillis()) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_SUCCESS_MILLIS] = timestampMillis
            prefs[Keys.LAST_SUCCESS_ENDPOINT] = endpointLabel
        }
    }

    companion object {
        fun normalizeBaseUrl(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ErpConnectionConfig.DEFAULT_EMULATOR_BASE_URL
            val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "http://$trimmed"
            }
            return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
        }
    }
}
