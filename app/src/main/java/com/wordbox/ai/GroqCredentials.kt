package com.wordbox.ai

data class GroqCredentials(
    val apiKey: String,
    val baseUrl: String,
    val model: String
) {
    val isConfigured: Boolean
        get() = apiKey.isNotBlank()
}
