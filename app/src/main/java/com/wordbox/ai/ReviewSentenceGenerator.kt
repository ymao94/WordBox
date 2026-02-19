package com.wordbox.ai

interface ReviewSentenceGenerator {
    suspend fun generateSentences(
        words: List<String>,
        credentials: GroqCredentials,
        languagePreferences: LanguagePreferences
    ): List<ReviewSentence>
}
