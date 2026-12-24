package com.talha.atamed

import com.talha.atamed.data.db.OfficialCommitteeEntity
import com.talha.atamed.data.db.OfficialExamEntity
import com.talha.atamed.domain.ScheduleSlot
import com.talha.atamed.domain.SlotType
import com.talha.atamed.ui.DayStateCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class DayStateCacheTest {
    @Test
    fun rollingWindowCoversTwentyOneDaysAroundWeek() {
        val thursday = LocalDate.of(2026, 12, 24)
        val (start, end) = DayStateCache.rollingWindowBounds(thursday)
        assertEquals(DayOfWeek.MONDAY, start.dayOfWeek)
        assertEquals(DayOfWeek.SUNDAY, end.dayOfWeek)
        assertEquals(21L, ChronoUnit.DAYS.between(start, end) + 1)
        assertTrue(ChronoUnit.DAYS.between(start, thursday) >= 7)
        assertTrue(ChronoUnit.DAYS.between(thursday, end) >= 7)
    }

    @Test
    fun resolvesCommitteePerDateWithoutGlobalBleed() {
        val c1 = OfficialCommitteeEntity("1TR", "1", "Kurul 1", 10.0, 40.0, 50.0, 6.0, 8.0, 8.0, false)
        val c2 = OfficialCommitteeEntity("1TR", "2", "Kurul 2", 12.0, 50.0, 62.0, 7.0, 10.0, 10.0, false)
        val slotDayA = ScheduleSlot(
            slotKey = "k1", classCode = "1TR", committeeCode = "1", weekNumber = 1,
            date = "2026-12-24", dayLabel = "Perşembe", startMinutes = 490, endMinutes = 540,
            department = "Anatomi", topic = "Kemikler", lecturer = "", room = "Amfi 1",
            rawGroup = "T", collapsedGroup = "T", rawType = "T", slotType = SlotType.THEORETIC,
        )
        val slotDayB = slotDayA.copy(slotKey = "k2", committeeCode = "2", date = "2026-12-25")
        val examC2 = OfficialExamEntity("e1", "1TR", "2", "Kurul 2 Sınavı", "2027-01-15", 570, 690, "Amfi 1", "THEORETIC", "")

        assertEquals(
            "1",
            DayStateCache.resolveCommitteeForDate(LocalDate.of(2026, 12, 24), listOf(slotDayA), listOf(examC2), listOf(c1, c2))?.committeeCode,
        )
        assertEquals(
            "2",
            DayStateCache.resolveCommitteeForDate(LocalDate.of(2026, 12, 25), listOf(slotDayB), listOf(examC2), listOf(c1, c2))?.committeeCode,
        )
        // Empty day falls back to upcoming exam committee on or after that date
        assertEquals(
            "2",
            DayStateCache.resolveCommitteeForDate(LocalDate.of(2026, 12, 26), emptyList(), listOf(examC2), listOf(c1, c2))?.committeeCode,
        )
    }

    @Test
    fun mergeAndPruneKeepsNearestDaysAndResetsOnSignatureChange() {
        val anchor = LocalDate.of(2026, 12, 24)
        val oldEntries = (-10L..10L).associate { anchor.plusDays(it) to "old_$it" }
        val freshEntries = mapOf(anchor to "new_0", anchor.plusDays(1) to "new_1")

        val merged = DayStateCache.mergeAndPrune(oldEntries, freshEntries, sameSignature = true, anchorDate = anchor, maxEntries = 5)
        assertEquals(5, merged.size)
        assertEquals("new_0", merged[anchor])
        assertEquals("new_1", merged[anchor.plusDays(1)])
        assertFalse(merged.containsKey(anchor.minusDays(10)))

        val reset = DayStateCache.mergeAndPrune(oldEntries, freshEntries, sameSignature = false, anchorDate = anchor, maxEntries = 5)
        assertEquals(2, reset.size)
        assertFalse(reset.containsKey(anchor.minusDays(1)))
    }
}
