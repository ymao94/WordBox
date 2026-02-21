package com.wordbox

import android.app.Application
import androidx.room.Room
import com.wordbox.ai.GroqCredentialStore
import com.wordbox.ai.GroqReviewSentenceGenerator
import com.wordbox.ai.ReviewSentenceGenerator
import com.wordbox.data.WordBackupManager
import com.wordbox.data.WordBoxDatabase
import com.wordbox.data.WordRepository
import com.wordbox.notifications.NotificationHelper
import com.wordbox.work.DailyReviewScheduler

class WordBoxApp : Application() {
    private val database: WordBoxDatabase by lazy {
        Room.databaseBuilder(
            this,
            WordBoxDatabase::class.java,
            WordBoxDatabase.DATABASE_NAME
        ).build()
    }

    val repository: WordRepository by lazy {
        WordRepository(database.wordDao())
    }

    val wordBackupManager: WordBackupManager by lazy {
        WordBackupManager(
            context = this,
            repository = repository
        )
    }

    val groqCredentialStore: GroqCredentialStore by lazy {
        GroqCredentialStore(
            context = this,
            defaultApiKey = BuildConfig.GROQ_API_KEY,
            defaultBaseUrl = BuildConfig.GROQ_BASE_URL,
            defaultModel = BuildConfig.GROQ_MODEL,
            defaultHomeLanguage = "English",
            defaultTargetLanguage = "English"
        )
    }

    val reviewSentenceGenerator: ReviewSentenceGenerator by lazy {
        GroqReviewSentenceGenerator()
    }

    override fun onCreate() {
        super.onCreate()
        runCatching { NotificationHelper.ensureChannel(this) }
        runCatching { DailyReviewScheduler.schedule(this) }
    }
}
