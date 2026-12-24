package com.talha.atamed

import com.talha.atamed.domain.DayTimelineItem
import com.talha.atamed.domain.ScheduleMergeEngine
import com.talha.atamed.domain.ScheduleSlot
import com.talha.atamed.domain.SlotType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleMergeEngineTest {
    private fun makeSlot(
        key: String,
        start: Int,
        end: Int,
        dept: String,
        topic: String,
        lecturer: String = "Doc",
        room: String = "Amfi 1",
    ) = ScheduleSlot(
        slotKey = key,
        classCode = "1TR",
        committeeCode = "4",
        weekNumber = 14,
        date = "2026-12-24",
        dayLabel = "Perşembe",
        startMinutes = start,
        endMinutes = end,
        department = dept,
        topic = topic,
        lecturer = lecturer,
        room = room,
        rawGroup = "",
        collapsedGroup = "ALL",
        rawType = "T",
        slotType = SlotType.THEORETIC,
    )

    @Test
    fun dec24MergesFizyolojiKeepsGenetikSplitCountsEightSlotsAndInsertsLunchBreak() {
        val slots = listOf(
            makeSlot("s1", 490, 540, "Tıbbi Genetik", "Tıbbi Genetiğe giriş"),
            makeSlot("s2", 550, 600, "Tıbbi Genetik", "Mendel genetiği"),
            makeSlot("s3", 610, 660, "Fizyoloji", "Hücrede sinyal iletimi"),
            makeSlot("s4", 670, 720, "Fizyoloji", "Hücrede sinyal iletimi"),
            makeSlot("s5", 780, 830, "Tıbbi Biyokimya", "Subselüler organellerin biyokimyası"),
            makeSlot("s6", 840, 890, "Tıbbi Biyokimya", "Subselüler organellerin biyokimyası"),
            makeSlot("s7", 900, 950, "Biyofizik", "Vücut sıvı hacimleri"),
            makeSlot("s8", 960, 1010, "Biyofizik", "Yarıgeçirgen zarlarda denge potansiyeli"),
        )

        val day = ScheduleMergeEngine.buildDaySchedule("2026-12-24", slots)
        assertEquals(8, day.totalSlotCount)
        assertEquals(490, day.firstStartMinutes)
        assertEquals(1010, day.lastEndMinutes)

        val cards = day.items.filterIsInstance<DayTimelineItem.LessonCard>()
        val breaks = day.items.filterIsInstance<DayTimelineItem.BreakDivider>()

        assertEquals(6, cards.size)
        assertEquals(1, breaks.size)
        assertEquals(60, breaks[0].gapMinutes)

        // Merged Fizyoloji alarm binds strictly to first slot key ("s3")
        val phys = cards[2]
        assertEquals("Fizyoloji", phys.department)
        assertEquals(610, phys.startMinutes)
        assertEquals(720, phys.endMinutes)
        assertEquals("s3", phys.alarmSlotKey)
        assertEquals(listOf("s3", "s4"), phys.slotKeys)
        assertEquals(2, phys.slotCount)
    }

    @Test
    fun thirtyMinuteFridayGapInsertsBreakInsteadOfMerging() {
        val slots = listOf(
            makeSlot("f1", 490, 540, "Anatomi", "Same Topic"),
            makeSlot("f2", 570, 600, "Anatomi", "Same Topic"),
        )
        val day = ScheduleMergeEngine.buildDaySchedule("2027-03-12", slots)
        assertEquals(2, day.totalSlotCount)
        assertEquals(3, day.items.size)
        assertTrue(day.items[1] is DayTimelineItem.BreakDivider)
        assertEquals(30, (day.items[1] as DayTimelineItem.BreakDivider).gapMinutes)
    }
}
