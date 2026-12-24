package com.talha.atamed

import com.talha.atamed.domain.SmartDefaultDay
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class SmartDefaultDayTest {
    @Test
    fun choosesTodayBefore17TomorrowAfter17AndMondayFromFridayEveningOrWeekend() {
        assertEquals(
            LocalDate.of(2026, 12, 23), // Wednesday 16:59
            SmartDefaultDay.chooseDefaultDate(LocalDateTime.of(2026, 12, 23, 16, 59)),
        )
        assertEquals(
            LocalDate.of(2026, 12, 24), // Wednesday 17:00 -> Thursday
            SmartDefaultDay.chooseDefaultDate(LocalDateTime.of(2026, 12, 23, 17, 0)),
        )
        assertEquals(
            LocalDate.of(2026, 12, 25), // Friday 16:30 -> Friday
            SmartDefaultDay.chooseDefaultDate(LocalDateTime.of(2026, 12, 25, 16, 30)),
        )
        assertEquals(
            LocalDate.of(2026, 12, 28), // Friday 18:00 -> Monday
            SmartDefaultDay.chooseDefaultDate(LocalDateTime.of(2026, 12, 25, 18, 0)),
        )
        assertEquals(
            LocalDate.of(2026, 12, 28), // Saturday -> Monday
            SmartDefaultDay.chooseDefaultDate(LocalDateTime.of(2026, 12, 26, 10, 0)),
        )
        assertEquals(
            LocalDate.of(2026, 12, 28), // Sunday -> Monday
            SmartDefaultDay.chooseDefaultDate(LocalDateTime.of(2026, 12, 27, 22, 0)),
        )
    }
}
