package com.wordbox.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object DailyReviewScheduler {
    private const val UNIQUE_WORK_NAME = "wordbox_daily_review"

    fun schedule(context: Context) {
        val now = ZonedDateTime.now()
        val nextRun = now
            .withHour(8)
            .withMinute(0)
            .withSecond(0)
            .withNano(0)
            .let { scheduled -> if (scheduled.isAfter(now)) scheduled else scheduled.plusDays(1) }

        val initialDelayMillis = Duration.between(now, nextRun).toMillis()

        val workRequest = PeriodicWorkRequestBuilder<DailyReviewWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            workRequest
        )
    }
}
