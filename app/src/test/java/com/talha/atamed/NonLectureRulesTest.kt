package com.talha.atamed

import com.talha.atamed.domain.AutoArmPreset
import com.talha.atamed.domain.NonLectureRules
import com.talha.atamed.domain.ScheduleSlot
import com.talha.atamed.domain.SlotType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NonLectureRulesTest {
    private fun slot(
        committee: String = "4",
        rawType: String = "T",
        dept: String = "Fizyoloji",
        type: SlotType = SlotType.THEORETIC,
    ) = ScheduleSlot(
        slotKey = "k",
        classCode = "1TR",
        committeeCode = committee,
        weekNumber = 14,
        date = "2026-12-24",
        dayLabel = "Perşembe",
        startMinutes = 490,
        endMinutes = 540,
        department = dept,
        topic = "",
        lecturer = "",
        room = "",
        rawGroup = "",
        collapsedGroup = "ALL",
        rawType = rawType,
        slotType = type,
    )

    @Test
    fun blankTypeAndHolidaysNeverBecomeTheoretic() {
        assertEquals(SlotType.HOLIDAY, NonLectureRules.classifySlotType("T", "", "Yarıyıl Tatili"))
        assertEquals(SlotType.HOLIDAY, NonLectureRules.classifySlotType("T", "", "Semester Holiday"))
        assertEquals(SlotType.HOLIDAY, NonLectureRules.classifySlotType("T", "", "Tıp Bayramı"))
        assertEquals(SlotType.HOLIDAY, NonLectureRules.classifySlotType("T", "", "Feast of Medicine"))
        assertEquals(SlotType.HOLIDAY, NonLectureRules.classifySlotType("6", "RT", "Ulusal Egemenlik ve Çocuk Bayramı"))
        assertEquals(SlotType.INDEPENDENT_STUDY, NonLectureRules.classifySlotType("4", "BC", "Bağımsız Çalışma Saati"))
        assertEquals(SlotType.OTHER, NonLectureRules.classifySlotType("1", "UNKNOWN_CODE", "X"))
    }

    @Test
    fun autoArmBlocklistRespectsPresetAndNonLectureRules() {
        val holiday = slot(committee = "T", rawType = "", dept = "Yarıyıl Tatili", type = SlotType.HOLIDAY)
        val bc = slot(rawType = "BC", dept = "Bağımsız Çalışma Saati", type = SlotType.INDEPENDENT_STUDY)
        val dSlot = slot(rawType = "D", dept = "Yabancı Dil - I", type = SlotType.OTHER)
        val kng = slot(rawType = "KNG", dept = "Kongre", type = SlotType.CONGRESS)
        val prac = slot(rawType = "P", dept = "Anatomi", type = SlotType.PRACTICAL)
        val theo = slot(rawType = "T", dept = "Fizyoloji", type = SlotType.THEORETIC)
        val exam = slot(rawType = "S", dept = "Kurul Sonu Sınavı", type = SlotType.EXAM)

        assertTrue(NonLectureRules.isAutoArmBlocked(prac, isCanceled = false, AutoArmPreset.MANUAL_ONLY))
        assertTrue(NonLectureRules.isAutoArmBlocked(prac, isCanceled = true, AutoArmPreset.PRACTICALS_AND_EXAMS))

        assertTrue(NonLectureRules.isAutoArmBlocked(holiday, false, AutoArmPreset.FIRST_LECTURE_OF_DAY))
        assertTrue(NonLectureRules.isAutoArmBlocked(bc, false, AutoArmPreset.FIRST_LECTURE_OF_DAY))
        assertTrue(NonLectureRules.isAutoArmBlocked(dSlot, false, AutoArmPreset.FIRST_LECTURE_OF_DAY))
        assertTrue(NonLectureRules.isAutoArmBlocked(kng, false, AutoArmPreset.FIRST_LECTURE_OF_DAY))

        assertFalse(NonLectureRules.isAutoArmBlocked(prac, false, AutoArmPreset.PRACTICALS_AND_EXAMS))
        assertFalse(NonLectureRules.isAutoArmBlocked(exam, false, AutoArmPreset.PRACTICALS_AND_EXAMS))
        assertTrue(NonLectureRules.isAutoArmBlocked(theo, false, AutoArmPreset.PRACTICALS_AND_EXAMS))
        assertFalse(NonLectureRules.isAutoArmBlocked(theo, false, AutoArmPreset.FIRST_LECTURE_OF_DAY))
    }
}
