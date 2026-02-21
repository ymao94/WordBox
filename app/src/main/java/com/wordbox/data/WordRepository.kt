package com.wordbox.data

import com.wordbox.domain.EbbinghausScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

class WordRepository(
    private val dao: WordDao,
    private val scheduler: EbbinghausScheduler = EbbinghausScheduler()
) {
    fun observeAllWords(): Flow<List<WordEntity>> = dao.observeAllWords()

    fun observeDueWords(refreshIntervalMillis: Long = 60_000L): Flow<List<WordEntity>> {
        return combine(
            dao.observeAllWords(),
            tickerFlow(refreshIntervalMillis)
        ) { words, _ ->
            val now = System.currentTimeMillis()
            words
                .filter { it.nextReviewAtEpochMillis <= now }
                .sortedBy { it.nextReviewAtEpochMillis }
        }.distinctUntilChanged()
    }

    suspend fun addWord(rawText: String) {
        val text = rawText.trim()
        if (text.isBlank()) return

        val now = System.currentTimeMillis()
        dao.insertWord(
            WordEntity(
                text = text,
                createdAtEpochMillis = now,
                reviewCount = 0,
                lastReviewedAtEpochMillis = null,
                nextReviewAtEpochMillis = scheduler.initialDueAt(now)
            )
        )
    }

    suspend fun markReviewed(word: WordEntity) {
        val reviewedAt = System.currentTimeMillis()
        val (nextStep, nextDueAt) = scheduler.nextReview(
            currentStep = word.reviewCount,
            reviewedAtMillis = reviewedAt
        )

        dao.updateWord(
            word.copy(
                reviewCount = nextStep,
                lastReviewedAtEpochMillis = reviewedAt,
                nextReviewAtEpochMillis = nextDueAt
            )
        )
    }

    suspend fun snapshotWords(): List<WordEntity> = dao.getAllWords()

    suspend fun replaceAllWords(words: List<WordEntity>) {
        dao.deleteAllWords()
        if (words.isNotEmpty()) {
            dao.insertWords(words)
        }
    }

    suspend fun dueWordCount(nowMillis: Long): Int = dao.countDueWords(nowMillis)

    private fun tickerFlow(intervalMillis: Long): Flow<Unit> = flow {
        emit(Unit)
        while (true) {
            delay(intervalMillis)
            emit(Unit)
        }
    }
}
