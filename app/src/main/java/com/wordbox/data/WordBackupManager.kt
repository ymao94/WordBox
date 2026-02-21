package com.wordbox.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

class WordBackupManager(
    context: Context,
    private val repository: WordRepository
) {
    private val contentResolver: ContentResolver = context.contentResolver

    suspend fun exportToUri(uri: Uri): Int {
        val words = repository.snapshotWords()
        val payload = JSONObject()
            .put("format", "wordbox_backup")
            .put("version", 1)
            .put("exportedAtEpochMillis", System.currentTimeMillis())
            .put("words", words.toJsonArray())

        contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
            writer.write(payload.toString(2))
        } ?: throw IOException("Could not open destination file for writing.")

        return words.size
    }

    suspend fun importFromUri(uri: Uri): Int {
        val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
            reader.readText()
        } ?: throw IOException("Could not open source file for reading.")

        val words = parseWords(text)
        repository.replaceAllWords(words)
        return words.size
    }

    private fun parseWords(rawText: String): List<WordEntity> {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) {
            throw IllegalArgumentException("Backup file is empty.")
        }

        val wordsArray = runCatching {
            val root = JSONObject(trimmed)
            root.optJSONArray("words") ?: JSONArray()
        }.getOrElse {
            throw IllegalArgumentException("Backup file is not valid JSON.")
        }

        val parsed = mutableListOf<WordEntity>()
        for (index in 0 until wordsArray.length()) {
            val item = wordsArray.optJSONObject(index) ?: continue
            val text = item.optString("text").trim()
            if (text.isBlank()) continue

            val createdAt = item.optLong("createdAtEpochMillis", System.currentTimeMillis())
            val reviewCount = item.optInt("reviewCount", 0).coerceAtLeast(0)
            val nextReviewAt = item.optLong("nextReviewAtEpochMillis", createdAt)
            val lastReviewedAt = if (
                item.has("lastReviewedAtEpochMillis") &&
                !item.isNull("lastReviewedAtEpochMillis")
            ) {
                item.optLong("lastReviewedAtEpochMillis")
            } else {
                null
            }

            parsed += WordEntity(
                id = item.optLong("id", 0L),
                text = text,
                createdAtEpochMillis = createdAt,
                reviewCount = reviewCount,
                lastReviewedAtEpochMillis = lastReviewedAt,
                nextReviewAtEpochMillis = nextReviewAt
            )
        }

        return parsed
    }

    private fun List<WordEntity>.toJsonArray(): JSONArray {
        return JSONArray().also { array ->
            forEach { word ->
                array.put(
                    JSONObject()
                        .put("id", word.id)
                        .put("text", word.text)
                        .put("createdAtEpochMillis", word.createdAtEpochMillis)
                        .put("reviewCount", word.reviewCount)
                        .put("lastReviewedAtEpochMillis", word.lastReviewedAtEpochMillis)
                        .put("nextReviewAtEpochMillis", word.nextReviewAtEpochMillis)
                )
            }
        }
    }
}
