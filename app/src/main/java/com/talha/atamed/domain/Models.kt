package com.talha.atamed.domain

enum class SlotType {
    THEORETIC,
    PRACTICAL,
    FIELD,
    INDEPENDENT_STUDY,
    EXAM,
    PROJECT,
    CONGRESS,
    HOLIDAY,
    OTHER,
    ;

    companion object {
        fun fromNameOrOther(raw: String): SlotType =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class ExamKind {
    PRACTICAL,
    THEORETIC,
    YOK_OR_OTHER,
    ;

    companion object {
        fun fromNameOrOther(raw: String): ExamKind =
            entries.firstOrNull { it.name == raw } ?: YOK_OR_OTHER
    }
}

enum class ConflictSeverity {
    HIGH,
    MEDIUM,
    MINOR,
}

enum class AutoArmPreset {
    MANUAL_ONLY,
    PRACTICALS_AND_EXAMS,
    FIRST_LECTURE_OF_DAY,
}

data class ScheduleSlot(
    val slotKey: String,
    val classCode: String,
    val committeeCode: String,
    val weekNumber: Int?,
    val date: String,
    val dayLabel: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val department: String,
    val topic: String,
    val lecturer: String,
    val room: String,
    val rawGroup: String,
    val collapsedGroup: String,
    val rawType: String,
    val slotType: SlotType,
)

sealed interface DayTimelineItem {
    data class LessonCard(
        val alarmSlotKey: String,
        val slotKeys: List<String>,
        val slotCount: Int,
        val startMinutes: Int,
        val endMinutes: Int,
        val department: String,
        val topic: String,
        val lecturer: String,
        val room: String,
        val committeeCode: String,
        val rawGroup: String,
        val slotType: SlotType,
        val isCanceled: Boolean,
    ) : DayTimelineItem

    data class BreakDivider(
        val startMinutes: Int,
        val endMinutes: Int,
        val gapMinutes: Int,
    ) : DayTimelineItem
}

data class DaySchedule(
    val date: String,
    val items: List<DayTimelineItem>,
    val totalSlotCount: Int,
    val firstStartMinutes: Int?,
    val lastEndMinutes: Int?,
)
