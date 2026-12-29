package com.sanzenkai.mangatracker.core.domain.model

import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuietHoursTest {
    private val overnight = QuietHours(
        isEnabled = true,
        startMinuteOfDay = 22 * QuietHours.MINUTES_PER_HOUR,
        endMinuteOfDay = 8 * QuietHours.MINUTES_PER_HOUR,
    )

    @Test
    fun overnightRangeIncludesStartAndExcludesEnd() {
        assertTrue(overnight.isQuietAt(LocalTime.of(22, 0)))
        assertTrue(overnight.isQuietAt(LocalTime.of(7, 59)))
        assertFalse(overnight.isQuietAt(LocalTime.of(8, 0)))
        assertFalse(overnight.isQuietAt(LocalTime.of(14, 0)))
        assertFalse(QuietHours.DISABLED.isQuietAt(LocalTime.of(23, 0)))
    }

    @Test
    fun delayUntilEndUsesNextDayWhenQuietPeriodCrossesMidnight() {
        val lateNight = ZonedDateTime.of(
            2026,
            12,
            29,
            23,
            30,
            0,
            0,
            ZoneId.of("UTC"),
        )
        val earlyMorning = lateNight.withHour(6).withMinute(30)

        assertEquals(8.5 * 60 * 60 * 1000, overnight.delayUntilEndMillis(lateNight).toDouble(), 0.0)
        assertEquals(1.5 * 60 * 60 * 1000, overnight.delayUntilEndMillis(earlyMorning).toDouble(), 0.0)
        assertEquals(0L, overnight.delayUntilEndMillis(lateNight.withHour(12)))
    }
}
