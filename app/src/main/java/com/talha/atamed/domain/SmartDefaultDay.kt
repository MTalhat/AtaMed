package com.talha.atamed.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

object SmartDefaultDay {
    const val EVENING_ROLLOVER_HOUR = 17

    /**
     * - Mon–Thu before 17:00 -> Today
     * - Mon–Thu at/after 17:00 -> Tomorrow
     * - Fri before 17:00 -> Today
     * - Fri at/after 17:00, Saturday, Sunday -> Next Monday
     */
    fun chooseDefaultDate(now: LocalDateTime): LocalDate {
        val today = now.toLocalDate()
        val afterCutoff = now.hour >= EVENING_ROLLOVER_HOUR
        return when (today.dayOfWeek) {
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY -> if (afterCutoff) today.plusDays(1) else today
            DayOfWeek.FRIDAY -> if (afterCutoff) today.plusDays(3) else today
            DayOfWeek.SATURDAY -> today.plusDays(2)
            DayOfWeek.SUNDAY -> today.plusDays(1)
        }
    }

    fun clampToBounds(date: LocalDate, minDate: LocalDate?, maxDate: LocalDate?): LocalDate {
        if (minDate != null && date < minDate) return minDate
        if (maxDate != null && date > maxDate) return maxDate
        return date
    }
}
