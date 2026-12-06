package com.nicolastorreio.logme.reminder

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime

class ReminderSchedulerTest {
    private val eightPm = 20 * 60

    @Test
    fun `a time later today is today`() {
        val now = LocalDateTime.of(2026, 12, 5, 18, 30)
        assertEquals(Duration.ofMinutes(90), ReminderScheduler.delayUntilNext(eightPm, now))
    }

    @Test
    fun `a time already passed is tomorrow`() {
        val now = LocalDateTime.of(2026, 12, 5, 21, 0)
        assertEquals(Duration.ofHours(23), ReminderScheduler.delayUntilNext(eightPm, now))
    }

    @Test
    fun `the exact time is tomorrow, not now`() {
        val now = LocalDateTime.of(2026, 12, 5, 20, 0)
        assertEquals(Duration.ofHours(24), ReminderScheduler.delayUntilNext(eightPm, now))
    }
}
