package com.talha.atamed.data.parser

import com.talha.atamed.domain.SlotKeyFactory
import java.time.LocalDate
import kotlin.math.round

object ExcelDateUtils {
    // 1899-12-30 accounts for Excel's Lotus 1-2-3 fake 1900-02-29 leap day.
    private val EXCEL_1900_EPOCH: LocalDate = LocalDate.of(1899, 12, 30)
    private val EXCEL_1904_EPOCH: LocalDate = LocalDate.of(1904, 1, 1)
    private val ISO_DATE_PREFIX = Regex("^(\\d{4}-\\d{2}-\\d{2})")

    /**
     * Rounds the serial via [round] before converting to Long so floating-point
     * representations like 46380.9999999 never truncate to the previous day.
     */
    fun excelSerialToIsoDate(serial: Double, isDate1904: Boolean = false): String {
        val days = round(serial).toLong()
        val epoch = if (isDate1904) EXCEL_1904_EPOCH else EXCEL_1900_EPOCH
        return epoch.plusDays(days).toString()
    }

    fun parseExcelDate(raw: String, isDate1904: Boolean = false): String {
        val cleaned = SlotKeyFactory.normalizeText(raw)
        val isoMatch = ISO_DATE_PREFIX.find(cleaned)
        if (isoMatch != null) return isoMatch.groupValues[1]

        val serial = cleaned.toDoubleOrNull()
            ?: throw IllegalArgumentException("Unrecognized Excel date value: '$raw'")
        return excelSerialToIsoDate(serial, isDate1904)
    }

    /**
     * Converts an OOXML cell reference (`A1`, `M13920`, `AA4`) to a 0-based column index.
     */
    fun columnRefToIndex(cellRef: String): Int {
        var idx = 0
        var sawLetter = false
        for (ch in cellRef) {
            if (ch in 'A'..'Z') {
                idx = idx * 26 + (ch - 'A' + 1)
                sawLetter = true
            } else if (ch in 'a'..'z') {
                idx = idx * 26 + (ch - 'a' + 1)
                sawLetter = true
            } else {
                break
            }
        }
        return if (sawLetter) idx - 1 else -1
    }

    fun normalizeNumericString(raw: String): String {
        val cleaned = SlotKeyFactory.normalizeText(raw)
        val asDouble = cleaned.toDoubleOrNull() ?: return cleaned
        return if (asDouble.isFinite() && asDouble % 1.0 == 0.0) {
            asDouble.toLong().toString()
        } else {
            cleaned
        }
    }
}
