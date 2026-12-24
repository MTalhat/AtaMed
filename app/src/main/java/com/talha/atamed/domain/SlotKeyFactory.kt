package com.talha.atamed.domain

import java.util.Locale

object SlotKeyFactory {
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val TIME_RANGE_REGEX = Regex("^(\\d{2})[.:](\\d{2})\\s*-\\s*(\\d{2})[.:](\\d{2})$")

    val TURKISH_LOCALE: Locale = Locale.forLanguageTag("tr-TR")

    fun normalizeText(raw: String?): String =
        raw?.replace(WHITESPACE_REGEX, " ")?.trim().orEmpty()

    /**
     * Deterministic lowercase matching Python's:
     * `norm(value).replace("\u0130", "i").lower()`
     * Avoids Turkish dotted-capital I producing combining dot `\u0307`.
     */
    fun keyLower(raw: String?): String =
        normalizeText(raw).replace('\u0130', 'i').lowercase(Locale.ROOT)

    fun buildSlotKey(
        classCode: String,
        date: String,
        startMinutes: Int,
        endMinutes: Int,
        department: String,
        collapsedGroup: String,
    ): String = "$classCode|$date|$startMinutes|$endMinutes|${keyLower(department)}|$collapsedGroup"

    fun parseTimeRange(raw: String): Pair<Int, Int> {
        val cleaned = normalizeText(raw)
        val match = TIME_RANGE_REGEX.matchEntire(cleaned)
            ?: throw IllegalArgumentException("Unrecognized time range: '$raw'")
        val startMin = match.groupValues[1].toInt() * 60 + match.groupValues[2].toInt()
        val endMin = match.groupValues[3].toInt() * 60 + match.groupValues[4].toInt()
        require(startMin < endMin) { "Invalid time range (start >= end): '$raw'" }
        return startMin to endMin
    }

    fun formatMinutes(minutes: Int): String =
        String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60)

    fun formatRangeCompact(startMinutes: Int, endMinutes: Int): String =
        "${formatMinutes(startMinutes)}-${formatMinutes(endMinutes)}"
}
