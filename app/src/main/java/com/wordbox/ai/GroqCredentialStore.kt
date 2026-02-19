package com.wordbox.ai

import android.content.Context

class GroqCredentialStore(
    context: Context,
    private val defaultApiKey: String,
    private val defaultBaseUrl: String,
    private val defaultModel: String,
    private val defaultHomeLanguage: String,
    private val defaultTargetLanguage: String
) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val geminiLegacyPreferences =
        context.getSharedPreferences(LEGACY_GEMINI_PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val qwenLegacyPreferences =
        context.getSharedPreferences(LEGACY_QWEN_PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): GroqAppSettings {
        val apiKey = if (preferences.contains(KEY_API_KEY)) {
            preferences.getString(KEY_API_KEY, "").orEmpty()
        } else {
            defaultApiKey
        }
        val baseUrl = if (preferences.contains(KEY_BASE_URL)) {
            sanitizeBaseUrl(preferences.getString(KEY_BASE_URL, "").orEmpty())
        } else {
            sanitizeBaseUrl(firstNonBlankLegacy(KEY_BASE_URL).orEmpty())
        }
        val model = if (preferences.contains(KEY_MODEL)) {
            sanitizeModel(preferences.getString(KEY_MODEL, "").orEmpty())
        } else {
            sanitizeModel(firstNonBlankLegacy(KEY_MODEL).orEmpty())
        }
        val homeLanguage = preferences
            .getString(KEY_HOME_LANGUAGE, defaultHomeLanguage)
            .orEmpty()
            .trim()
            .ifBlank { defaultHomeLanguage }
        val targetLanguage = preferences
            .getString(KEY_TARGET_LANGUAGE, defaultTargetLanguage)
            .orEmpty()
            .trim()
            .ifBlank { defaultTargetLanguage }

        return GroqAppSettings(
            credentials = GroqCredentials(
                apiKey = apiKey,
                baseUrl = baseUrl,
                model = model
            ),
            languagePreferences = LanguagePreferences(
                homeLanguage = homeLanguage,
                targetLanguage = targetLanguage
            )
        )
    }

    fun save(settings: GroqAppSettings) {
        preferences.edit()
            .putString(KEY_API_KEY, settings.credentials.apiKey.trim())
            .putString(KEY_BASE_URL, sanitizeBaseUrl(settings.credentials.baseUrl))
            .putString(KEY_MODEL, sanitizeModel(settings.credentials.model))
            .putString(
                KEY_HOME_LANGUAGE,
                settings.languagePreferences.homeLanguage.trim().ifBlank { defaultHomeLanguage }
            )
            .putString(
                KEY_TARGET_LANGUAGE,
                settings.languagePreferences.targetLanguage.trim().ifBlank { defaultTargetLanguage }
            )
            .apply()
    }

    private fun sanitizeBaseUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return defaultBaseUrl
        // Avoid carrying old non-Groq endpoints into Groq mode.
        if (trimmed.contains("dashscope.aliyuncs.com", ignoreCase = true)) return defaultBaseUrl
        if (trimmed.contains("generativelanguage.googleapis.com", ignoreCase = true)) {
            return defaultBaseUrl
        }
        return trimmed
    }

    private fun sanitizeModel(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return defaultModel
        // Avoid carrying old provider model names into Groq mode.
        if (trimmed.startsWith("qwen", ignoreCase = true)) return defaultModel
        if (trimmed.startsWith("gemini", ignoreCase = true)) return defaultModel
        return trimmed
    }

    private fun firstNonBlankLegacy(key: String): String? {
        val gemini = geminiLegacyPreferences.getString(key, "").orEmpty().trim()
        if (gemini.isNotBlank()) return gemini
        val qwen = qwenLegacyPreferences.getString(key, "").orEmpty().trim()
        if (qwen.isNotBlank()) return qwen
        return null
    }

    companion object {
        private const val PREFERENCES_NAME = "groq_credentials"
        private const val LEGACY_GEMINI_PREFERENCES_NAME = "gemini_credentials"
        private const val LEGACY_QWEN_PREFERENCES_NAME = "qwen_credentials"
        private const val KEY_API_KEY = "api_key"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_MODEL = "model"
        private const val KEY_HOME_LANGUAGE = "home_language"
        private const val KEY_TARGET_LANGUAGE = "target_language"
    }
}
