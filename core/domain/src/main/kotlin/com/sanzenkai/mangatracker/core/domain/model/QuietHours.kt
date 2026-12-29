package com.sanzenkai.mangatracker.core.domain.model

import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime

data class QuietHours(
    val isEnabled: Boolean = false,
    val startMinuteOfDay: Int = DEFAULT_START_MINUTE,
    val endMinuteOfDay: Int = DEFAULT_END_MINUTE,
) {
    init {
        require(startMinuteOfDay in 0 until MINUTES_PER_DAY)
        require(endMinuteOfDay in 0 until MINUTES_PER_DAY)
    }

    fun isQuietAt(time: LocalTime): Boolean {
        if (!isEnabled || startMinuteOfDay == endMinuteOfDay) return false

        val minuteOfDay = time.hour * MINUTES_PER_HOUR + time.minute
        return if (startMinuteOfDay < endMinuteOfDay) {
            minuteOfDay >= startMinuteOfDay && minuteOfDay < endMinuteOfDay
        } else {
            minuteOfDay >= startMinuteOfDay || minuteOfDay < endMinuteOfDay
        }
    }

    fun delayUntilEndMillis(now: ZonedDateTime): Long {
        if (!isQuietAt(now.toLocalTime())) return 0L

        val nowMinuteOfDay = now.hour * MINUTES_PER_HOUR + now.minute
        val endDate = if (
            startMinuteOfDay > endMinuteOfDay &&
            nowMinuteOfDay >= startMinuteOfDay
        ) {
            now.toLocalDate().plusDays(1)
        } else {
            now.toLocalDate()
        }
        val endTime = LocalTime.of(
            endMinuteOfDay / MINUTES_PER_HOUR,
            endMinuteOfDay % MINUTES_PER_HOUR,
        )
        val end = LocalDateTime.of(endDate, endTime).atZone(now.zone)
        return Duration.between(now, end).toMillis().coerceAtLeast(0L)
    }

    companion object {
        const val MINUTES_PER_HOUR = 60
        const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR
        const val DEFAULT_START_MINUTE = 22 * MINUTES_PER_HOUR
        const val DEFAULT_END_MINUTE = 8 * MINUTES_PER_HOUR

        val DISABLED = QuietHours()
    }
}
