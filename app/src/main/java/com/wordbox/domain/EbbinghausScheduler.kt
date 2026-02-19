package com.wordbox.domain

import java.time.Instant
import java.time.ZoneId

class EbbinghausScheduler(
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val intervalDays: List<Long> = DEFAULT_INTERVAL_DAYS
) {
    fun initialDueAt(createdAtMillis: Long): Long = createdAtMillis

    fun nextReview(currentStep: Int, reviewedAtMillis: Long): Pair<Int, Long> {
        val nextStep = (currentStep + 1).coerceAtMost(intervalDays.lastIndex)
        val daysToAdd = intervalDays[nextStep]
        val dueAtMillis = if (daysToAdd == 0L) {
            reviewedAtMillis
        } else {
            Instant.ofEpochMilli(reviewedAtMillis)
                .atZone(zoneId)
                .toLocalDate()
                .plusDays(daysToAdd)
                .atStartOfDay(zoneId)
                .toInstant()
                .toEpochMilli()
        }
        return nextStep to dueAtMillis
    }

    companion object {
        val DEFAULT_INTERVAL_DAYS = listOf(0L, 1L, 2L, 4L, 7L, 15L, 30L, 60L)
    }
}
