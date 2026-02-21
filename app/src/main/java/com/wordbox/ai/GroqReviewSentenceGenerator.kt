package com.wordbox.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

class GroqReviewSentenceGenerator(
    private val client: OkHttpClient = OkHttpClient()
) : ReviewSentenceGenerator {

    override suspend fun generateSentences(
        words: List<String>,
        credentials: GroqCredentials,
        languagePreferences: LanguagePreferences
    ): List<ReviewSentence> {
        if (!credentials.isConfigured) {
            throw IllegalStateException("Groq API key is missing.")
        }

        val dedupedWords = words
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        if (dedupedWords.isEmpty()) return emptyList()

        val messages = buildMessages(
            words = dedupedWords,
            languagePreferences = languagePreferences
        )
        val requestBodyJson = JSONObject()
            .put("model", credentials.model)
            .put("temperature", 0.4)
            .put("messages", messages)

        val endpointUrl = "${credentials.baseUrl.trimEnd('/')}/chat/completions"

        val request = Request.Builder()
            .url(endpointUrl)
            .header("Authorization", "Bearer ${credentials.apiKey}")
            .header("Content-Type", "application/json")
            .post(requestBodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val content = withContext(Dispatchers.IO) {
            client.newCall(request).execute().use { response ->
                val bodyText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val detail = parseGroqError(bodyText)
                    val hint = when (response.code) {
                        401 -> " Check that this is a valid Groq API key."
                        429 -> " Rate limit or quota reached. Retry later or reduce request size."
                        else -> ""
                    }
                    throw IOException("Groq request failed (${response.code}): $detail$hint")
                }

                val root = JSONObject(bodyText)
                root.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim()
                    .orEmpty()
            }
        }

        if (content.isBlank()) {
            throw IOException("Groq response text was empty.")
        }

        return parseSentences(
            rawContent = content,
            requestedWords = dedupedWords,
            languagePreferences = languagePreferences
        )
    }

    private fun buildMessages(
        words: List<String>,
        languagePreferences: LanguagePreferences
    ): JSONArray {
        val targetLanguage = languagePreferences.targetLanguage.trim()
        val homeLanguage = languagePreferences.homeLanguage.trim()

        val systemPrompt = """
            You are a vocabulary tutor.
            Treat each review word as a $targetLanguage word.
            Never reinterpret the word as English unless target language is English.
        """.trimIndent()

        val userPrompt = buildString {
            appendLine("Target language: $targetLanguage")
            appendLine("Home language: $homeLanguage")
            appendLine()
            appendLine("Generate results for these words:")
            words.forEach { appendLine("- $it") }
            appendLine()
            appendLine("Return strict JSON only, with this shape:")
            appendLine("{\"items\":[{\"word\":\"...\",\"sentence\":\"...\",\"translation\":\"...\"}]}")
            appendLine()
            appendLine("Rules:")
            appendLine("- sentence must be in $targetLanguage and should be 8-18 words.")
            appendLine("- translation must be in $homeLanguage and should explain the word meaning/nuance.")
            appendLine("- translation should be in the form as in a dictionary.")
            appendLine("- Do not output markdown or extra text.")
        }

        return JSONArray()
            .put(
                JSONObject()
                    .put("role", "system")
                    .put("content", systemPrompt)
            )
            .put(
                JSONObject()
                    .put("role", "user")
                    .put("content", userPrompt)
            )
    }

    private fun parseSentences(
        rawContent: String,
        requestedWords: List<String>,
        languagePreferences: LanguagePreferences
    ): List<ReviewSentence> {
        val json = extractJson(rawContent)
        val root = JSONObject(json)
        val items = root.optJSONArray("items") ?: JSONArray()

        val parsedByWord = buildMap {
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                val word = item.optString("word").trim()
                val sentence = item.optString("sentence").trim()
                val hint = item.optString("translation").trim()
                    .ifBlank { item.optString("hint").trim() }
                if (word.isBlank() || sentence.isBlank()) continue
                put(word.lowercase(), ReviewSentence(word = word, sentence = sentence, hint = hint))
            }
        }

        return requestedWords.map { inputWord ->
            parsedByWord[inputWord.lowercase()] ?: ReviewSentence(
                word = inputWord,
                sentence = "Practice \"$inputWord\" in ${languagePreferences.targetLanguage}.",
                hint = "Explain this word in ${languagePreferences.homeLanguage}."
            )
        }
    }

    private fun extractJson(content: String): String {
        val fenced = Regex("""```(?:json)?\s*(\{[\s\S]*\})\s*```""")
            .find(content)
            ?.groupValues
            ?.getOrNull(1)
        if (!fenced.isNullOrBlank()) return fenced

        val start = content.indexOf('{')
        val end = content.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return content.substring(start, end + 1)
        }
        throw IllegalStateException("Model output was not valid JSON.")
    }

    private fun parseGroqError(bodyText: String): String {
        if (bodyText.isBlank()) return "Empty error body."
        return runCatching {
            val root = JSONObject(bodyText)
            val error = root.optJSONObject("error")
            if (error != null) {
                val message = error.optString("message")
                val status = error.optString("type")
                when {
                    message.isNotBlank() && status.isNotBlank() -> "$status: $message"
                    message.isNotBlank() -> message
                    else -> bodyText
                }
            } else {
                bodyText
            }
        }.getOrDefault(bodyText)
    }
}
