package com.talha.atamed

import com.talha.atamed.alarm.AlarmPreferenceInput
import com.talha.atamed.alarm.AlarmTriggerSelector
import com.talha.atamed.alarm.SlotOverrideInput
import com.talha.atamed.alarm.SnoozeInput
import com.talha.atamed.domain.AutoArmPreset
import com.talha.atamed.domain.ScheduleSlot
import com.talha.atamed.domain.SlotType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class BlockAlarmSchedulerTest {
    private val istanbul = ZoneId.of("Europe/Istanbul")

    private fun slot(
        slotKey: String,
        classCode: String = "1TR",
        committeeCode: String = "4",
        date: String = "2026-12-24",
        startMinutes: Int = 490,
        endMinutes: Int = 540,
        department: String = "Anatomi",
        topic: String = "Eklemler",
        room: String = "Amfi 1",
        rawGroup: String = "",
        collapsedGroup: String = "ALL",
        rawType: String = "T",
        slotType: SlotType = SlotType.THEORETIC,
    ) = ScheduleSlot(
        slotKey = slotKey,
        classCode = classCode,
        committeeCode = committeeCode,
        weekNumber = 14,
        date = date,
        dayLabel = "Perşembe",
        startMinutes = startMinutes,
        endMinutes = endMinutes,
        department = department,
        topic = topic,
        lecturer = "Hoca",
        room = room,
        rawGroup = rawGroup,
        collapsedGroup = collapsedGroup,
        rawType = rawType,
        slotType = slotType,
    )

    private fun istanbulMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, istanbul).toInstant().toEpochMilli()

    @Test
    fun selectsEarliestFutureArmedClassTrigger() {
        val now = istanbulMillis(2026, 12, 24, 6, 0)
        val earlier = slot("s1", startMinutes = 490, endMinutes = 540, department = "Anatomi") // 08:10 -> 07:25
        val later = slot("s2", startMinutes = 610, endMinutes = 660, department = "Fizyoloji") // 10:10 -> 09:25
        val past = slot("s0", date = "2026-12-23", startMinutes = 490, endMinutes = 540)

        val result = AlarmTriggerSelector.selectNextTrigger(
            nowEpochMillis = now,
            selectedClass = "1TR",
            selectedGroup = "D",
            defaultLeadMinutes = 45,
            preset = AutoArmPreset.MANUAL_ONLY,
            useDeviceTimezone = false,
            deviceZoneId = ZoneId.of("UTC"),
            snooze = null,
            slots = listOf(later, past, earlier),
            overridesBySlotKey = emptyMap(),
            alarmsBySlotKey = mapOf(
                "s0" to AlarmPreferenceInput(enabled = true, leadMinutes = 45),
                "s1" to AlarmPreferenceInput(enabled = true, leadMinutes = 45),
                "s2" to AlarmPreferenceInput(enabled = true, leadMinutes = 45),
            ),
        )

        assertNotNull(result)
        assertFalse(result!!.isSnooze)
        assertEquals("s1", result.slotKey)
        assertEquals(istanbulMillis(2026, 12, 24, 7, 25), result.triggerMillis)
    }

    @Test
    fun snoozeWinsWhenEarlierThanNextClassAndClassWinsWhenEarlierThanSnooze() {
        val now = istanbulMillis(2026, 12, 24, 7, 0)
        val classSlot = slot("s1", startMinutes = 490, endMinutes = 540) // 08:10 - 45m = 07:25
        val alarms = mapOf("s1" to AlarmPreferenceInput(enabled = true, leadMinutes = 45))

        // Snooze at 07:10 beats class at 07:25
        val snoozeFirst = AlarmTriggerSelector.selectNextTrigger(
            nowEpochMillis = now,
            selectedClass = "1TR",
            selectedGroup = "D",
            defaultLeadMinutes = 45,
            preset = AutoArmPreset.MANUAL_ONLY,
            useDeviceTimezone = false,
            deviceZoneId = istanbul,
            snooze = SnoozeInput(
                triggerMillis = istanbulMillis(2026, 12, 24, 7, 10),
                slotKey = "snoozed_slot",
                title = "Eski Ders",
                room = "Lab 3",
                typeHint = "PRACTICAL",
            ),
            slots = listOf(classSlot),
            overridesBySlotKey = emptyMap(),
            alarmsBySlotKey = alarms,
        )
        assertNotNull(snoozeFirst)
        assertTrue(snoozeFirst!!.isSnooze)
        assertEquals("snoozed_slot", snoozeFirst.slotKey)
        assertEquals(istanbulMillis(2026, 12, 24, 7, 10), snoozeFirst.triggerMillis)

        // Snooze at 07:40 loses to class at 07:25
        val classFirst = AlarmTriggerSelector.selectNextTrigger(
            nowEpochMillis = now,
            selectedClass = "1TR",
            selectedGroup = "D",
            defaultLeadMinutes = 45,
            preset = AutoArmPreset.MANUAL_ONLY,
            useDeviceTimezone = false,
            deviceZoneId = istanbul,
            snooze = SnoozeInput(
                triggerMillis = istanbulMillis(2026, 12, 24, 7, 40),
                slotKey = "snoozed_slot",
                title = "Eski Ders",
                room = "Lab 3",
                typeHint = "PRACTICAL",
            ),
            slots = listOf(classSlot),
            overridesBySlotKey = emptyMap(),
            alarmsBySlotKey = alarms,
        )
        assertNotNull(classFirst)
        assertFalse(classFirst!!.isSnooze)
        assertEquals("s1", classFirst.slotKey)

        // Past snooze is ignored
        val pastSnooze = AlarmTriggerSelector.selectNextTrigger(
            nowEpochMillis = now,
            selectedClass = "1TR",
            selectedGroup = "D",
            defaultLeadMinutes = 45,
            preset = AutoArmPreset.MANUAL_ONLY,
            useDeviceTimezone = false,
            deviceZoneId = istanbul,
            snooze = SnoozeInput(
                triggerMillis = istanbulMillis(2026, 12, 24, 6, 59),
                slotKey = "stale",
                title = "Stale",
                room = "",
                typeHint = "",
            ),
            slots = listOf(classSlot),
            overridesBySlotKey = emptyMap(),
            alarmsBySlotKey = alarms,
        )
        assertNotNull(pastSnooze)
        assertFalse(pastSnooze!!.isSnooze)
        assertEquals("s1", pastSnooze.slotKey)
    }

    @Test
    fun ignoresCanceledHolidayAndIndependentStudyEvenWhenExplicitlyEnabled() {
        val now = istanbulMillis(2026, 12, 24, 6, 0)
        val canceled = slot("canceled", startMinutes = 490, endMinutes = 540)
        val holidayBlank = slot(
            "holiday_blank",
            committeeCode = "T",
            startMinutes = 550,
            endMinutes = 600,
            department = "Yarıyıl Tatili",
            rawType = "",
            slotType = SlotType.HOLIDAY,
        )
        val holidayRt = slot(
            "holiday_rt",
            committeeCode = "T",
            startMinutes = 610,
            endMinutes = 660,
            department = "Cumhuriyet Bayramı",
            rawType = "RT",
            slotType = SlotType.HOLIDAY,
        )
        val bc = slot(
            "bc",
            startMinutes = 670,
            endMinutes = 720,
            department = "Bağımsız Çalışma Saati",
            rawType = "BC",
            slotType = SlotType.INDEPENDENT_STUDY,
        )
        val valid = slot(
            "valid",
            startMinutes = 780,
            endMinutes = 830,
            department = "Biyofizik",
            room = "Amfi 1",
        )

        val result = AlarmTriggerSelector.selectNextTrigger(
            nowEpochMillis = now,
            selectedClass = "1TR",
            selectedGroup = "D",
            defaultLeadMinutes = 45,
            preset = AutoArmPreset.MANUAL_ONLY,
            useDeviceTimezone = false,
            deviceZoneId = istanbul,
            snooze = null,
            slots = listOf(canceled, holidayBlank, holidayRt, bc, valid),
            overridesBySlotKey = mapOf(
                "canceled" to SlotOverrideInput(isCanceled = true),
                "valid" to SlotOverrideInput(roomOverride = "Amfi 2"),
            ),
            alarmsBySlotKey = mapOf(
                "canceled" to AlarmPreferenceInput(enabled = true, leadMinutes = 45),
                "holiday_blank" to AlarmPreferenceInput(enabled = true, leadMinutes = 45),
                "holiday_rt" to AlarmPreferenceInput(enabled = true, leadMinutes = 45),
                "bc" to AlarmPreferenceInput(enabled = true, leadMinutes = 45),
                "valid" to AlarmPreferenceInput(enabled = true, leadMinutes = 30),
            ),
        )

        assertNotNull(result)
        assertEquals("valid", result!!.slotKey)
        assertEquals("Amfi 2", result.room)
        assertEquals(istanbulMillis(2026, 12, 24, 12, 30), result.triggerMillis)
    }

    @Test
    fun anchorsInIstanbulByDefaultOrDeviceTimezoneWhenToggled() {
        val classSlot = slot("s1", date = "2026-12-24", startMinutes = 490, endMinutes = 540) // 08:10
        val alarms = mapOf("s1" to AlarmPreferenceInput(enabled = true, leadMinutes = 45))
        val utc = ZoneId.of("UTC")
        val now = Instant.parse("2026-12-24T00:00:00Z").toEpochMilli()

        val anchoredIstanbul = AlarmTriggerSelector.selectNextTrigger(
            nowEpochMillis = now,
            selectedClass = "1TR",
            selectedGroup = "D",
            defaultLeadMinutes = 45,
            preset = AutoArmPreset.MANUAL_ONLY,
            useDeviceTimezone = false,
            deviceZoneId = utc,
            snooze = null,
            slots = listOf(classSlot),
            overridesBySlotKey = emptyMap(),
            alarmsBySlotKey = alarms,
        )
        // 08:10 Europe/Istanbul (UTC+3) - 45 min = 07:25 TRT = 04:25 UTC
        assertEquals(
            Instant.parse("2026-12-24T04:25:00Z").toEpochMilli(),
            anchoredIstanbul!!.triggerMillis,
        )

        val anchoredDevice = AlarmTriggerSelector.selectNextTrigger(
            nowEpochMillis = now,
            selectedClass = "1TR",
            selectedGroup = "D",
            defaultLeadMinutes = 45,
            preset = AutoArmPreset.MANUAL_ONLY,
            useDeviceTimezone = true,
            deviceZoneId = utc,
            snooze = null,
            slots = listOf(classSlot),
            overridesBySlotKey = emptyMap(),
            alarmsBySlotKey = alarms,
        )
        // 08:10 UTC - 45 min = 07:25 UTC
        assertEquals(
            Instant.parse("2026-12-24T07:25:00Z").toEpochMilli(),
            anchoredDevice!!.triggerMillis,
        )
    }

    @Test
    fun exactOverrideAndMidnightLeadWrapWork() {
        val now = istanbulMillis(2026, 12, 23, 22, 0)
        val earlySlot = slot("early", date = "2026-12-24", startMinutes = 15, endMinutes = 60) // 00:15 - 45m = Dec 23 23:30
        val exactSlot = slot("exact", date = "2026-12-24", startMinutes = 490, endMinutes = 540)

        val wrapped = AlarmTriggerSelector.selectNextTrigger(
            nowEpochMillis = now,
            selectedClass = "1TR",
            selectedGroup = "D",
            defaultLeadMinutes = 45,
            preset = AutoArmPreset.MANUAL_ONLY,
            useDeviceTimezone = false,
            deviceZoneId = istanbul,
            snooze = null,
            slots = listOf(earlySlot),
            overridesBySlotKey = emptyMap(),
            alarmsBySlotKey = mapOf("early" to AlarmPreferenceInput(enabled = true, leadMinutes = 45)),
        )
        assertEquals(istanbulMillis(2026, 12, 23, 23, 30), wrapped!!.triggerMillis)

        val overridden = AlarmTriggerSelector.selectNextTrigger(
            nowEpochMillis = now,
            selectedClass = "1TR",
            selectedGroup = "D",
            defaultLeadMinutes = 45,
            preset = AutoArmPreset.MANUAL_ONLY,
            useDeviceTimezone = false,
            deviceZoneId = istanbul,
            snooze = null,
            slots = listOf(exactSlot),
            overridesBySlotKey = emptyMap(),
            alarmsBySlotKey = mapOf(
                "exact" to AlarmPreferenceInput(
                    enabled = true,
                    leadMinutes = 45,
                    exactOverrideMinutes = 6 * 60 + 45, // 06:45
                    customLabel = "Erken kalk",
                ),
            ),
        )
        assertEquals(istanbulMillis(2026, 12, 24, 6, 45), overridden!!.triggerMillis)
        assertEquals("Erken kalk", overridden.title)
    }

    @Test
    fun practicalsAndExamsPresetArmsOnlyMergedStartAndRespectsManualDisable() {
        val now = istanbulMillis(2026, 12, 24, 6, 0)
        val theory = slot("t1", startMinutes = 490, endMinutes = 540, rawType = "T", slotType = SlotType.THEORETIC)
        val prac1 = slot(
            "p1",
            startMinutes = 610,
            endMinutes = 660,
            department = "Anatomi",
            topic = "Lab",
            room = "Lab 3",
            rawGroup = "D",
            collapsedGroup = "D",
            rawType = "P",
            slotType = SlotType.PRACTICAL,
        )
        val prac2 = slot(
            "p2",
            startMinutes = 670,
            endMinutes = 720,
            department = "Anatomi",
            topic = "Lab",
            room = "Lab 3",
            rawGroup = "D",
            collapsedGroup = "D",
            rawType = "P",
            slotType = SlotType.PRACTICAL,
        )
        val exam = slot(
            "ex1",
            startMinutes = 900,
            endMinutes = 960,
            department = "Kurul Sonu Sınavı",
            room = "Amfi 1",
            rawType = "S",
            slotType = SlotType.EXAM,
        )

        // Default auto-arm selects p1
        val autoPicked = AlarmTriggerSelector.selectNextTrigger(
            nowEpochMillis = now,
            selectedClass = "1TR",
            selectedGroup = "D",
            defaultLeadMinutes = 45,
            preset = AutoArmPreset.PRACTICALS_AND_EXAMS,
            useDeviceTimezone = false,
            deviceZoneId = istanbul,
            snooze = null,
            slots = listOf(theory, prac1, prac2, exam),
            overridesBySlotKey = emptyMap(),
            alarmsBySlotKey = emptyMap(),
        )
        assertEquals("p1", autoPicked!!.slotKey)

        // Manual disable on p1 MUST silence the whole merged practical card (p2 must NOT fire) and advance to exam
        val afterManualDisable = AlarmTriggerSelector.selectNextTrigger(
            nowEpochMillis = now,
            selectedClass = "1TR",
            selectedGroup = "D",
            defaultLeadMinutes = 45,
            preset = AutoArmPreset.PRACTICALS_AND_EXAMS,
            useDeviceTimezone = false,
            deviceZoneId = istanbul,
            snooze = null,
            slots = listOf(theory, prac1, prac2, exam),
            overridesBySlotKey = emptyMap(),
            alarmsBySlotKey = mapOf("p1" to AlarmPreferenceInput(enabled = false, leadMinutes = 45)),
        )
        assertEquals("ex1", afterManualDisable!!.slotKey)
    }

    @Test
    fun firstClassOfDayPresetExcludesNonLecturesAndCanceledAndRespectsManualOverride() {
        val now = istanbulMillis(2026, 12, 24, 6, 0)
        val dSlot = slot("d_slot", startMinutes = 490, endMinutes = 540, department = "Koordinatör", rawType = "D", slotType = SlotType.OTHER)
        val kngSlot = slot("kng_slot", startMinutes = 550, endMinutes = 600, department = "Kongre", rawType = "KNG", slotType = SlotType.CONGRESS)
        val bcSlot = slot("bc_slot", startMinutes = 610, endMinutes = 660, department = "Bağımsız", rawType = "BC", slotType = SlotType.INDEPENDENT_STUDY)
        val firstReal = slot("first_real", startMinutes = 670, endMinutes = 720, department = "Fizyoloji")
        val secondReal = slot("second_real", startMinutes = 780, endMinutes = 830, department = "Biyofizik")

        val picked = AlarmTriggerSelector.selectNextTrigger(
            nowEpochMillis = now,
            selectedClass = "1TR",
            selectedGroup = "D",
            defaultLeadMinutes = 45,
            preset = AutoArmPreset.FIRST_LECTURE_OF_DAY,
            useDeviceTimezone = false,
            deviceZoneId = istanbul,
            snooze = null,
            slots = listOf(dSlot, kngSlot, bcSlot, firstReal, secondReal),
            overridesBySlotKey = emptyMap(),
            alarmsBySlotKey = emptyMap(),
        )
        assertEquals("first_real", picked!!.slotKey)

        // If firstReal is canceled, auto-arm advances to secondReal
        val afterCancel = AlarmTriggerSelector.selectNextTrigger(
            nowEpochMillis = now,
            selectedClass = "1TR",
            selectedGroup = "D",
            defaultLeadMinutes = 45,
            preset = AutoArmPreset.FIRST_LECTURE_OF_DAY,
            useDeviceTimezone = false,
            deviceZoneId = istanbul,
            snooze = null,
            slots = listOf(dSlot, kngSlot, bcSlot, firstReal, secondReal),
            overridesBySlotKey = mapOf("first_real" to SlotOverrideInput(isCanceled = true)),
            alarmsBySlotKey = emptyMap(),
        )
        assertEquals("second_real", afterCancel!!.slotKey)

        // If user explicitly turned OFF firstReal, do NOT silently overwrite or shift auto-arm to secondReal
        val afterManualOff = AlarmTriggerSelector.selectNextTrigger(
            nowEpochMillis = now,
            selectedClass = "1TR",
            selectedGroup = "D",
            defaultLeadMinutes = 45,
            preset = AutoArmPreset.FIRST_LECTURE_OF_DAY,
            useDeviceTimezone = false,
            deviceZoneId = istanbul,
            snooze = null,
            slots = listOf(dSlot, kngSlot, bcSlot, firstReal, secondReal),
            overridesBySlotKey = emptyMap(),
            alarmsBySlotKey = mapOf("first_real" to AlarmPreferenceInput(enabled = false, leadMinutes = 45)),
        )
        assertNull(afterManualOff)
    }

    @Test
    fun filtersSubGroupsProperlyFor3trLeafSelection() {
        val now = istanbulMillis(2026, 12, 24, 6, 0)
        val siblingD2 = slot(
            "d2",
            classCode = "3TR",
            startMinutes = 490,
            endMinutes = 540,
            rawGroup = "D2",
            collapsedGroup = "D2",
            rawType = "P",
            slotType = SlotType.PRACTICAL,
        )
        val parentD = slot(
            "parent_d",
            classCode = "3TR",
            startMinutes = 610,
            endMinutes = 660,
            rawGroup = "D",
            collapsedGroup = "D",
            rawType = "P",
            slotType = SlotType.PRACTICAL,
        )

        val picked = AlarmTriggerSelector.selectNextTrigger(
            nowEpochMillis = now,
            selectedClass = "3TR",
            selectedGroup = "D1",
            defaultLeadMinutes = 45,
            preset = AutoArmPreset.PRACTICALS_AND_EXAMS,
            useDeviceTimezone = false,
            deviceZoneId = istanbul,
            snooze = null,
            slots = listOf(siblingD2, parentD),
            overridesBySlotKey = emptyMap(),
            alarmsBySlotKey = emptyMap(),
        )
        assertEquals("parent_d", picked!!.slotKey)
    }

    @Test
    fun manualOnlyIgnoresUnarmedPracticalsButHonorsExplicitManualOn() {
        val now = istanbulMillis(2026, 12, 24, 6, 0)
        val prac = slot("p1", startMinutes = 490, endMinutes = 540, rawType = "P", slotType = SlotType.PRACTICAL)
        val manualD = slot("d1", startMinutes = 610, endMinutes = 660, rawType = "D", slotType = SlotType.OTHER)

        val none = AlarmTriggerSelector.selectNextTrigger(
            nowEpochMillis = now,
            selectedClass = "1TR",
            selectedGroup = "D",
            defaultLeadMinutes = 45,
            preset = AutoArmPreset.MANUAL_ONLY,
            useDeviceTimezone = false,
            deviceZoneId = istanbul,
            snooze = null,
            slots = listOf(prac, manualD),
            overridesBySlotKey = emptyMap(),
            alarmsBySlotKey = emptyMap(),
        )
        assertNull(none)

        val explicit = AlarmTriggerSelector.selectNextTrigger(
            nowEpochMillis = now,
            selectedClass = "1TR",
            selectedGroup = "D",
            defaultLeadMinutes = 45,
            preset = AutoArmPreset.MANUAL_ONLY,
            useDeviceTimezone = false,
            deviceZoneId = istanbul,
            snooze = null,
            slots = listOf(prac, manualD),
            overridesBySlotKey = emptyMap(),
            alarmsBySlotKey = mapOf("d1" to AlarmPreferenceInput(enabled = true, leadMinutes = 30)),
        )
        assertEquals("d1", explicit!!.slotKey)
    }
}
