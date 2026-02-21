package com.wordbox.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WordDao {
    @Query("SELECT * FROM words ORDER BY createdAtEpochMillis DESC")
    fun observeAllWords(): Flow<List<WordEntity>>

    @Insert
    suspend fun insertWord(word: WordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWords(words: List<WordEntity>)

    @Update
    suspend fun updateWord(word: WordEntity)

    @Query("SELECT * FROM words ORDER BY createdAtEpochMillis DESC")
    suspend fun getAllWords(): List<WordEntity>

    @Query("DELETE FROM words")
    suspend fun deleteAllWords()

    @Query("SELECT COUNT(*) FROM words WHERE nextReviewAtEpochMillis <= :nowMillis")
    suspend fun countDueWords(nowMillis: Long): Int
}
