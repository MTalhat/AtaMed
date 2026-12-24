package com.talha.atamed.domain

import java.util.Locale

object NonLectureRules {
    val HOLIDAY_DEPT_KEYS: Set<String> = setOf(
        "yarıyıl tatili",
        "semester holiday",
        "tıp bayramı",
        "feast of medicine",
    )

    val CANONICAL_HOLIDAY_NAMES: Map<String, String> = mapOf(
        "cumhuriyet bayramı" to "REPUBLIC_DAY",
        "day of republic" to "REPUBLIC_DAY",
        "yılbaşı tatili" to "NEW_YEARS_DAY",
        "new year's day" to "NEW_YEARS_DAY",
        "ramazan bayramı (arefe)" to "RAMADAN_EVE",
        "feast of ramadan (arefe)" to "RAMADAN_EVE",
        "ramazan bayramı" to "RAMADAN",
        "feast of ramadan" to "RAMADAN",
        "ulusal egemenlik ve çocuk bayramı" to "APR23_SOVEREIGNTY",
        "national sovereignty and children's day" to "APR23_SOVEREIGNTY",
        "emek ve dayanışma günü" to "LABOR_DAY",
        "labor and solidarity day" to "LABOR_DAY",
        "kurban bayramı (arefe)" to "SACRIFICE_EVE",
        "feast of sacrifice (arefe)" to "SACRIFICE_EVE",
        "kurban bayramı" to "SACRIFICE",
        "feast of sacrifice" to "SACRIFICE",
    )

    /**
     * Never defaults blank `Tür` to `THEORETIC`: blank `Tür` on `Yarıyıl Tatili` /
     * `Semester Holiday` / `Tıp Bayramı` / `Feast of Medicine` is strictly `HOLIDAY`.
     */
    fun classifySlotType(
        committeeCode: String,
        rawType: String,
        department: String,
    ): SlotType {
        val comm = SlotKeyFactory.normalizeText(committeeCode).uppercase(Locale.ROOT)
        val t = SlotKeyFactory.normalizeText(rawType).uppercase(Locale.ROOT)
        val deptKey = SlotKeyFactory.keyLower(department)

        if (comm == "T" || t == "RT" || t.isEmpty() || deptKey in HOLIDAY_DEPT_KEYS) {
            return SlotType.HOLIDAY
        }
        return when (t) {
            "T", "T1" -> SlotType.THEORETIC
            "P" -> SlotType.PRACTICAL
            "SAHA" -> SlotType.FIELD
            "BC" -> SlotType.INDEPENDENT_STUDY
            "S", "OZS" -> SlotType.EXAM
            "PRJ" -> SlotType.PROJECT
            "KNG" -> SlotType.CONGRESS
            else -> SlotType.OTHER
        }
    }

    /**
     * Returns true when a slot must be skipped by automatic alarm presets.
     * Manual per-card toggling remains available for non-holiday blocks.
     */
    fun isAutoArmBlocked(
        slot: ScheduleSlot,
        isCanceled: Boolean,
        preset: AutoArmPreset,
    ): Boolean {
        if (isCanceled) return true
        if (slot.committeeCode.equals("T", ignoreCase = true)) return true
        val rawUpper = slot.rawType.uppercase(Locale.ROOT)
        if (rawUpper == "RT" || rawUpper == "BC" || rawUpper.isEmpty()) return true
        if (slot.slotType == SlotType.HOLIDAY || slot.slotType == SlotType.INDEPENDENT_STUDY) return true

        // D and KNG are kept off in auto-arm presets by default.
        if (rawUpper == "D" || rawUpper == "KNG" || slot.slotType == SlotType.OTHER || slot.slotType == SlotType.CONGRESS) {
            return true
        }

        return when (preset) {
            AutoArmPreset.MANUAL_ONLY -> true
            AutoArmPreset.PRACTICALS_AND_EXAMS ->
                slot.slotType != SlotType.PRACTICAL &&
                    slot.slotType != SlotType.FIELD &&
                    slot.slotType != SlotType.EXAM
            AutoArmPreset.FIRST_LECTURE_OF_DAY -> false
        }
    }
}
