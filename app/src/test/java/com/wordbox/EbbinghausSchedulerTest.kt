package com.wordbox

import com.wordbox.domain.EbbinghausScheduler
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class EbbinghausSchedulerTest {

    @Test
    fun `new review advances to next stage with next day schedule`() {
        val scheduler = EbbinghausScheduler(zoneId = ZoneId.of("UTC"))
        val reviewedAt = Instant.parse("2026-02-19T13:40:00Z").toEpochMilli()

        val (nextStep, nextDueAt) = scheduler.nextReview(currentStep = 0, reviewedAtMillis = reviewedAt)

        assertEquals(1, nextStep)
        assertEquals(Instant.parse("2026-02-20T00:00:00Z").toEpochMilli(), nextDueAt)
    }

    @Test
    fun `review step saturates at the last interval`() {
        val scheduler = EbbinghausScheduler(zoneId = ZoneId.of("UTC"))
        val reviewedAt = Instant.parse("2026-02-19T13:40:00Z").toEpochMilli()

        val (nextStep, _) = scheduler.nextReview(currentStep = 100, reviewedAtMillis = reviewedAt)

        assertEquals(EbbinghausScheduler.DEFAULT_INTERVAL_DAYS.lastIndex, nextStep)
    }
}
