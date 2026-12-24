package com.talha.atamed.ui

import com.talha.atamed.data.db.OfficialCommitteeEntity
import com.talha.atamed.data.db.OfficialExamEntity
import com.talha.atamed.domain.ScheduleSlot
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * Pure helper for sliding-window range bounds, bounded in-memory day cache retention,
 * and deterministic per-day committee resolution so HorizontalPager swipes never flicker.
 */
object DayStateCache {
    const val MAX_CACHED_DAYS = 63

    /**
     * Returns a 21-day rolling window centered around the selected date's week:
     * [weekStart - 7 days, weekStart + 13 days].
     * Always guarantees >= 7 days cached around any day, including Monday/Sunday week edges.
     */
    fun rollingWindowBounds(selectedDate: LocalDate): Pair<LocalDate, LocalDate> {
        val weekStart = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return weekStart.minusDays(7) to weekStart.plusDays(13)
    }

    /**
     * Resolves the committee for a specific day independently of global selectedDate,
     * preventing subtitle flashes during horizontal day swipes.
     */
    fun resolveCommitteeForDate(
        date: LocalDate,
        daySlots: List<ScheduleSlot>,
        exams: List<OfficialExamEntity>,
        committees: List<OfficialCommitteeEntity>,
    ): OfficialCommitteeEntity? {
        val dateStr = date.toString()
        val code = daySlots
            .firstOrNull { it.committeeCode.isNotBlank() && !it.committeeCode.equals("T", ignoreCase = true) }
            ?.committeeCode
            ?: exams.firstOrNull { it.date >= dateStr && it.committeeCode.isNotBlank() }?.committeeCode
            ?: committees.firstOrNull()?.committeeCode
        return committees.firstOrNull { it.committeeCode == code }
    }

    /**
     * Merges freshly built window entries into the existing session cache when the data
     * signature has not changed, pruning entries farthest from anchorDate to cap RAM use.
     */
    fun <T> mergeAndPrune(
        existing: Map<LocalDate, T>,
        fresh: Map<LocalDate, T>,
        sameSignature: Boolean,
        anchorDate: LocalDate,
        maxEntries: Int = MAX_CACHED_DAYS,
    ): Map<LocalDate, T> {
        val combined = if (sameSignature) {
            LinkedHashMap<LocalDate, T>(existing.size + fresh.size).apply {
                putAll(existing)
                putAll(fresh)
            }
        } else {
            LinkedHashMap(fresh)
        }
        if (combined.size <= maxEntries) return combined
        val keepKeys = combined.keys
            .sortedBy { kotlin.math.abs(java.time.temporal.ChronoUnit.DAYS.between(anchorDate, it)) }
            .take(maxEntries)
            .toHashSet()
        return combined.filterKeys { it in keepKeys }
    }

    /**
     * Determines the visible week days (Mon–Fri, plus Sat/Sun when scheduled or selected).
     */
    fun buildWeekDays(
        weekStart: LocalDate,
        selectedDate: LocalDate,
        hasSlotsForDate: (LocalDate) -> Boolean,
    ): List<LocalDate> = buildList {
        for (i in 0..4) add(weekStart.plusDays(i.toLong()))
        val sat = weekStart.plusDays(5)
        val sun = weekStart.plusDays(6)
        if (hasSlotsForDate(sat) || selectedDate == sat) add(sat)
        if (hasSlotsForDate(sun) || selectedDate == sun) add(sun)
    }
}
