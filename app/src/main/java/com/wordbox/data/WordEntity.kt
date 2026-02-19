package com.wordbox.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "words",
    indices = [Index(value = ["nextReviewAtEpochMillis"])]
)
data class WordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val text: String,
    val createdAtEpochMillis: Long,
    val reviewCount: Int,
    val lastReviewedAtEpochMillis: Long?,
    val nextReviewAtEpochMillis: Long
)
