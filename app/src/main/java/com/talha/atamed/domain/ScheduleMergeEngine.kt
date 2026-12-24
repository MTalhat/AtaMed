package com.talha.atamed.domain

object ScheduleMergeEngine {
    const val MAX_MERGE_GAP_MINUTES = 15

    fun buildDaySchedule(
        date: String,
        slots: List<ScheduleSlot>,
        canceledSlotKeys: Set<String> = emptySet(),
    ): DaySchedule {
        if (slots.isEmpty()) {
            return DaySchedule(
                date = date,
                items = emptyList(),
                totalSlotCount = 0,
                firstStartMinutes = null,
                lastEndMinutes = null,
            )
        }

        val sorted = slots.sortedWith(compareBy({ it.startMinutes }, { it.endMinutes }, { it.slotKey }))
        val items = mutableListOf<DayTimelineItem>()

        var activeGroup = mutableListOf(sorted.first())

        fun flushActive() {
            val first = activeGroup.first()
            val last = activeGroup.last()
            items.add(
                DayTimelineItem.LessonCard(
                    alarmSlotKey = first.slotKey,
                    slotKeys = activeGroup.map { it.slotKey },
                    slotCount = activeGroup.size,
                    startMinutes = first.startMinutes,
                    endMinutes = last.endMinutes,
                    department = first.department,
                    topic = first.topic,
                    lecturer = first.lecturer,
                    room = first.room,
                    committeeCode = first.committeeCode,
                    rawGroup = first.rawGroup,
                    slotType = first.slotType,
                    isCanceled = first.slotKey in canceledSlotKeys,
                )
            )
        }

        for (i in 1 until sorted.size) {
            val prev = activeGroup.last()
            val next = sorted[i]
            val gap = next.startMinutes - prev.endMinutes

            val canMerge = gap in 0..MAX_MERGE_GAP_MINUTES &&
                prev.department == next.department &&
                prev.topic == next.topic &&
                prev.lecturer == next.lecturer &&
                prev.room == next.room &&
                prev.slotType == next.slotType &&
                (prev.slotKey in canceledSlotKeys) == (next.slotKey in canceledSlotKeys)

            if (canMerge) {
                activeGroup.add(next)
            } else {
                flushActive()
                if (gap > MAX_MERGE_GAP_MINUTES) {
                    items.add(
                        DayTimelineItem.BreakDivider(
                            startMinutes = prev.endMinutes,
                            endMinutes = next.startMinutes,
                            gapMinutes = gap,
                        )
                    )
                }
                activeGroup = mutableListOf(next)
            }
        }
        flushActive()

        return DaySchedule(
            date = date,
            items = items,
            totalSlotCount = sorted.size,
            firstStartMinutes = sorted.first().startMinutes,
            lastEndMinutes = sorted.last().endMinutes,
        )
    }
}
