package com.wordbox.ai

data class GroqAppSettings(
    val credentials: GroqCredentials,
    val languagePreferences: LanguagePreferences
)
