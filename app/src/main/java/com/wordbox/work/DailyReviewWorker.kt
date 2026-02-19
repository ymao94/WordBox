package com.wordbox.work

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.wordbox.WordBoxApp
import com.wordbox.notifications.NotificationHelper

class DailyReviewWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val app = applicationContext as WordBoxApp
            val dueCount = app.repository.dueWordCount(System.currentTimeMillis())

            if (dueCount > 0 && hasNotificationPermission(applicationContext)) {
                NotificationHelper.showDueWordsNotification(applicationContext, dueCount)
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    private fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }
}
