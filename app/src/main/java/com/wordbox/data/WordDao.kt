package com.wordbox.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WordDao {
    @Query("SELECT * FROM words ORDER BY createdAtEpochMillis DESC")
    fun observeAllWords(): Flow<List<WordEntity>>

    @Insert
    suspend fun insertWord(word: WordEntity)

    @Update
    suspend fun updateWord(word: WordEntity)

    @Query("SELECT COUNT(*) FROM words WHERE nextReviewAtEpochMillis <= :nowMillis")
    suspend fun countDueWords(nowMillis: Long): Int
}
