package com.aiscreen.assistant.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aiscreen.assistant.domain.AiConfig
import com.aiscreen.assistant.domain.AiProviderType
import com.aiscreen.assistant.domain.OcrLanguageMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "assistant_settings")

class SettingsRepository(private val context: Context) {

    val configFlow: Flow<AiConfig> = context.dataStore.data.map { p ->
        val provider = runCatching {
            AiProviderType.valueOf(p[PROVIDER] ?: AiProviderType.GEMINI.name)
        }.getOrDefault(AiProviderType.GEMINI)

        val language = runCatching {
            OcrLanguageMode.valueOf(p[LANGUAGE_MODE] ?: OcrLanguageMode.BILINGUAL.name)
        }.getOrDefault(OcrLanguageMode.BILINGUAL)

        AiConfig(
            provider = provider,
            model = p[MODEL] ?: provider.defaultModel,
            baseUrl = p[BASE_URL] ?: provider.defaultBaseUrl,
            temperature = p[TEMPERATURE] ?: 0.1f,
            maxTokens = p[MAX_TOKENS] ?: 512,
            timeoutMs = p[TIMEOUT_MS] ?: 20_000L,
            captureIntervalMs = p[CAPTURE_INTERVAL_MS] ?: 1_200L,
            frameDiffThresholdPct = p[FRAME_DIFF_PCT] ?: 4.0f,
            languageMode = language,
            confidenceThreshold = p[CONFIDENCE_THRESHOLD] ?: 0.65,
            autoMinimizeWhenIdle = p[AUTO_MINIMIZE] ?: true,
            retentionLimit = p[RETENTION_LIMIT] ?: 50,
            enableCache = p[ENABLE_CACHE] ?: true,
            saveHistory = p[SAVE_HISTORY] ?: true
        )
    }

    suspend fun saveConfig(config: AiConfig) {
        context.dataStore.edit { p ->
            p[PROVIDER] = config.provider.name
            p[MODEL] = config.model.trim()
            p[BASE_URL] = config.baseUrl.trim()
            p[TEMPERATURE] = config.temperature.coerceIn(0f, 1f)
            p[MAX_TOKENS] = config.maxTokens.coerceIn(128, 2048)
            p[TIMEOUT_MS] = config.timeoutMs.coerceIn(3_000L, 45_000L)
            p[CAPTURE_INTERVAL_MS] = config.captureIntervalMs.coerceIn(1_000L, 10_000L)
            p[FRAME_DIFF_PCT] = config.frameDiffThresholdPct.coerceIn(1f, 30f)
            p[LANGUAGE_MODE] = config.languageMode.name
            p[CONFIDENCE_THRESHOLD] = config.confidenceThreshold.coerceIn(0.3, 0.95)
            p[AUTO_MINIMIZE] = config.autoMinimizeWhenIdle
            p[RETENTION_LIMIT] = config.retentionLimit.coerceIn(5, 250)
            p[ENABLE_CACHE] = config.enableCache
            p[SAVE_HISTORY] = config.saveHistory
        }
    }

    companion object {
        private val PROVIDER = stringPreferencesKey("provider")
        private val MODEL = stringPreferencesKey("model")
        private val BASE_URL = stringPreferencesKey("base_url")
        private val TEMPERATURE = floatPreferencesKey("temperature")
        private val MAX_TOKENS = intPreferencesKey("max_tokens")
        private val TIMEOUT_MS = longPreferencesKey("timeout_ms")
        private val CAPTURE_INTERVAL_MS = longPreferencesKey("capture_interval_ms")
        private val FRAME_DIFF_PCT = floatPreferencesKey("frame_diff_pct")
        private val LANGUAGE_MODE = stringPreferencesKey("language_mode")
        private val CONFIDENCE_THRESHOLD = doublePreferencesKey("confidence_threshold")
        private val AUTO_MINIMIZE = booleanPreferencesKey("auto_minimize")
        private val RETENTION_LIMIT = intPreferencesKey("retention_limit")
        private val ENABLE_CACHE = booleanPreferencesKey("enable_cache")
        private val SAVE_HISTORY = booleanPreferencesKey("save_history")
    }
}