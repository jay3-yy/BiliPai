package com.android.purebilibili.feature.home

import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeSleepReminderPolicyTest {
    @Test
    fun countdownTracksVisibleTimeAndStopsAtZero() {
        val duration = SLEEP_REMINDER_AUTO_DISMISS_DELAY_MS
        assertEquals(1f, sleepReminderRemainingFraction(0L, duration))
        assertEquals(0.5f, sleepReminderRemainingFraction(2_500L, duration))
        assertEquals(0f, sleepReminderRemainingFraction(5_000L, duration))
        assertEquals(0f, sleepReminderRemainingFraction(5_100L, duration))
        assertEquals(0.5f, sleepReminderRemainingFraction(5_000L, 10_000L))
    }


    @Test
    fun `default bedtime window runs from 22_30 until 05_00`() {
        val config = SleepReminderConfig(enabled = true, bedtimeMinutesOfDay = -1)
        assertFalse(isWithinSleepReminderWindow(config, LocalTime.of(22, 29)))
        assertTrue(isWithinSleepReminderWindow(config, LocalTime.of(22, 30)))
        assertTrue(isWithinSleepReminderWindow(config, LocalTime.of(0, 3)))
        assertTrue(isWithinSleepReminderWindow(config, LocalTime.of(4, 59)))
        assertFalse(isWithinSleepReminderWindow(config, LocalTime.of(5, 0)))
        assertFalse(isWithinSleepReminderWindow(config, LocalTime.of(14, 0)))
    }

    @Test
    fun `post midnight bedtime stays inside same night until 05_00`() {
        val config = SleepReminderConfig(enabled = true, bedtimeMinutesOfDay = 30) // 00:30
        assertFalse(isWithinSleepReminderWindow(config, LocalTime.of(23, 59)))
        assertFalse(isWithinSleepReminderWindow(config, LocalTime.of(0, 29)))
        assertTrue(isWithinSleepReminderWindow(config, LocalTime.of(0, 30)))
        assertTrue(isWithinSleepReminderWindow(config, LocalTime.of(3, 15)))
        assertFalse(isWithinSleepReminderWindow(config, LocalTime.of(5, 0)))
    }

    @Test
    fun `logical night key groups post midnight dismissal with previous evening`() {
        val beforeMidnight = LocalDateTime.of(2026, 12, 8, 23, 45)
        val afterMidnight = LocalDateTime.of(2026, 12, 9, 0, 10)
        val nextNight = LocalDateTime.of(2026, 12, 9, 23, 0)

        assertEquals("2026-12-08", resolveSleepReminderNightKey(beforeMidnight))
        assertEquals("2026-12-08", resolveSleepReminderNightKey(afterMidnight))
        assertEquals("2026-12-09", resolveSleepReminderNightKey(nextNight))

        val dismissedTonight = SleepReminderConfig(
            enabled = true,
            bedtimeMinutesOfDay = -1,
            dismissedNightKey = "2026-12-08",
        )
        assertFalse(shouldShowHomeSleepReminderBanner(dismissedTonight, afterMidnight))
        assertTrue(shouldShowHomeSleepReminderBanner(dismissedTonight, nextNight))
    }

    @Test
    fun `disabled reminder never shows banner`() {
        val config = SleepReminderConfig(enabled = false, bedtimeMinutesOfDay = -1)
        assertFalse(shouldShowHomeSleepReminderBanner(config, LocalDateTime.of(2026, 12, 9, 0, 3)))
    }
}
