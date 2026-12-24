package com.talha.atamed.data.parser

import com.talha.atamed.data.model.ClassInfoDto
import com.talha.atamed.data.model.CommitteeDto
import com.talha.atamed.data.model.ConflictDto
import com.talha.atamed.data.model.ExamDto
import com.talha.atamed.data.model.SlotDto
import com.talha.atamed.domain.ExamKind
import com.talha.atamed.domain.NonLectureRules
import com.talha.atamed.domain.SlotKeyFactory
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

object ExamConflictDetector {
    private val SLUG_NON_ALNUM = Regex("[^a-z0-9]+")

    fun classifyExamKind(title: String): ExamKind {
        val tk = SlotKeyFactory.keyLower(title)
        return when {
            "prati" in tk -> ExamKind.PRACTICAL
            "teori" in tk || "theor" in tk -> ExamKind.THEORETIC
            else -> ExamKind.YOK_OR_OTHER
        }
    }

    /**
     * Mutually exclusive (subjectTag, ordinalTag) for YÖK exams.
     * - HISTORY checked before TURKISH_LANG ("History of Turkish Revolution" contains "turkish").
     * - II_MID checked before I_MID ("i. vize" is a substring of "ii. vize").
     */
    fun classifyYokIdentity(title: String): Pair<String?, String?> {
        val tk = SlotKeyFactory.keyLower(title)
        val subj = when {
            "atatürk" in tk || "history" in tk || "ink." in tk || "inkılap" in tk -> "HISTORY"
            "yabancı dil" in tk || "foreign language" in tk || "english" in tk -> "FOREIGN_LANG"
            "türk dili" in tk || "turkish language" in tk || tk == "turkish" -> "TURKISH_LANG"
            else -> null
        }
        val ordinal = when {
            "ii. vize" in tk || "midterm exam-ii" in tk || "midterm ii" in tk -> "II_MID"
            "i. vize" in tk || "midterm exam-i" in tk || "midterm i" in tk -> "I_MID"
            "yıl sonu" in tk || "final" in tk -> "FINAL"
            "muafiyet" in tk || "exemption" in tk -> "EXEMPTION"
            else -> null
        }
        return subj to ordinal
    }

    fun makeSlug(text: String): String {
        val translit = buildString {
            for (ch in SlotKeyFactory.keyLower(text)) {
                when (ch) {
                    'ı' -> append('i')
                    'ğ' -> append('g')
                    'ü' -> append('u')
                    'ş' -> append('s')
                    'ö' -> append('o')
                    'ç' -> append('c')
                    else -> append(ch)
                }
            }
        }
        return translit.replace(SLUG_NON_ALNUM, "_").trim('_').take(24)
    }

    data class RawExamRow(
        val classCode: String,
        val committeeCode: String,
        val title: String,
        val date: String,
        val startMinutes: Int,
        val endMinutes: Int,
        val room: String,
    )

    fun detect(
        classes: List<ClassInfoDto>,
        slots: List<SlotDto>,
        committees: List<CommitteeDto>,
        rawExams: List<RawExamRow>,
        minScheduleDate: String,
        maxScheduleDate: String,
    ): Pair<List<ExamDto>, List<ConflictDto>> {
        val conflicts = mutableListOf<ConflictDto>()
        val seqCounter = mutableMapOf<String, Int>()

        fun addConflict(
            classCode: String,
            date: String,
            severity: String,
            category: String,
            slug: String,
            summaryTr: String,
            summaryEn: String,
            examVal: String,
            timetableVal: String,
        ): String {
            val baseId = "CONFLICT_${classCode}_${date}_${category}_${slug}"
            val n = (seqCounter[baseId] ?: 0) + 1
            seqCounter[baseId] = n
            val id = if (n == 1) baseId else "${baseId}_$n"
            conflicts.add(
                ConflictDto(
                    id = id,
                    classCode = classCode,
                    date = date,
                    severity = severity,
                    category = category,
                    summaryTr = summaryTr,
                    summaryEn = summaryEn,
                    examScheduleValue = examVal,
                    timetableValue = timetableVal,
                )
            )
            return id
        }

        val examSlotsByClassDate = mutableMapOf<Pair<String, String>, MutableList<SlotDto>>()
        val examSlotsByClass = mutableMapOf<String, MutableList<SlotDto>>()
        val holidaysByTagDate = mutableMapOf<String, MutableMap<String, MutableSet<String>>>()

        for (slot in slots) {
            val rawUpper = slot.rawType.uppercase(Locale.ROOT)
            if (rawUpper == "S" || rawUpper == "OZS") {
                examSlotsByClassDate.getOrPut(slot.classCode to slot.date) { mutableListOf() }.add(slot)
                examSlotsByClass.getOrPut(slot.classCode) { mutableListOf() }.add(slot)
            }
            if (rawUpper == "RT") {
                val tag = NonLectureRules.CANONICAL_HOLIDAY_NAMES[SlotKeyFactory.keyLower(slot.department)]
                if (tag != null) {
                    holidaysByTagDate
                        .getOrPut(tag) { mutableMapOf() }
                        .getOrPut(slot.date) { mutableSetOf() }
                        .add(slot.classCode)
                }
            }
        }

        val minBound = LocalDate.parse(minScheduleDate).minusDays(7)
        val maxBound = LocalDate.parse(maxScheduleDate).plusDays(7)
        val examsOut = mutableListOf<ExamDto>()

        for (ex in rawExams) {
            val kind = classifyExamKind(ex.title)
            val slug = makeSlug(ex.title)
            val commPart = ex.committeeCode.ifEmpty { "GEN" }
            val examKey = "${ex.classCode}|$commPart|${kind.name}|${ex.date}|$slug"
            val rangeStr = SlotKeyFactory.formatRangeCompact(ex.startMinutes, ex.endMinutes)
            val examVal = if (ex.room.isNotEmpty()) "$rangeStr @ ${ex.room}" else rangeStr
            val cIds = mutableListOf<String>()

            val exDate = LocalDate.parse(ex.date)
            if (exDate < minBound || exDate > maxBound) {
                cIds.add(
                    addConflict(
                        classCode = ex.classCode,
                        date = ex.date,
                        severity = "HIGH",
                        category = "WRONG_YEAR",
                        slug = slug,
                        summaryTr = "Sınav Takvimi tarihi (${ex.date}) akademik yıl aralığı dışında.",
                        summaryEn = "Exam Schedule date (${ex.date}) is outside the academic year range.",
                        examVal = "${ex.date} $examVal",
                        timetableVal = "Not found in academic year",
                    )
                )
            } else {
                val matches = examSlotsByClassDate[ex.classCode to ex.date].orEmpty()
                val yokId = classifyYokIdentity(ex.title)
                val filtered: List<SlotDto> = if (matches.isNotEmpty()) {
                    when {
                        kind == ExamKind.PRACTICAL -> {
                            matches.filter { "prati" in SlotKeyFactory.keyLower("${it.department} ${it.topic}") }
                                .ifEmpty { matches }
                        }
                        kind == ExamKind.THEORETIC -> {
                            matches.filter {
                                val text = SlotKeyFactory.keyLower("${it.department} ${it.topic}")
                                "teori" in text || "theor" in text || "yıl sonu" in text ||
                                    "final" in text || "bütünleme" in text || "make up" in text
                            }.ifEmpty { matches }
                        }
                        yokId.first != null -> {
                            matches.filter {
                                classifyYokIdentity("${it.department} ${it.topic}") == yokId
                            }
                        }
                        else -> emptyList()
                    }
                } else {
                    emptyList()
                }

                if (filtered.isEmpty()) {
                    val altMatches = if (
                        yokId.first != null &&
                        yokId.second in setOf("I_MID", "II_MID", "FINAL")
                    ) {
                        examSlotsByClass[ex.classCode].orEmpty().filter {
                            classifyYokIdentity("${it.department} ${it.topic}") == yokId
                        }
                    } else {
                        emptyList()
                    }

                    if (altMatches.isNotEmpty()) {
                        val altDate = altMatches.map { it.date }.min()
                        val altSlots = altMatches.filter { it.date == altDate }
                        val altS = altSlots.minOf { it.startMinutes }
                        val altE = altSlots.maxOf { it.endMinutes }
                        val altPlaces = altSlots.map { it.room }.filter { it.isNotEmpty() }.toSortedSet().joinToString(", ")
                        val altRange = SlotKeyFactory.formatRangeCompact(altS, altE)
                        val dpVal = if (altPlaces.isNotEmpty()) "$altDate $altRange @ $altPlaces" else "$altDate $altRange"
                        cIds.add(
                            addConflict(
                                classCode = ex.classCode,
                                date = ex.date,
                                severity = "HIGH",
                                category = "DATE_MISMATCH",
                                slug = slug,
                                summaryTr = "Sınav Takvimi: ${ex.date} · Ders Programı: $altDate",
                                summaryEn = "Exam Schedule: ${ex.date} · Timetable: $altDate",
                                examVal = "${ex.date} $examVal",
                                timetableVal = dpVal,
                            )
                        )
                    } else {
                        cIds.add(
                            addConflict(
                                classCode = ex.classCode,
                                date = ex.date,
                                severity = "MEDIUM",
                                category = "MISSING_IN_TIMETABLE",
                                slug = slug,
                                summaryTr = "Sınav Takvimi'nde var, Ders Programı'nda karşılığı yok.",
                                summaryEn = "Listed in Exam Schedule, missing from Timetable.",
                                examVal = examVal,
                                timetableVal = "—",
                            )
                        )
                    }
                } else {
                    val dpS = filtered.minOf { it.startMinutes }
                    val dpE = filtered.maxOf { it.endMinutes }
                    val dpPlaces = filtered.map { it.room }.filter { it.isNotEmpty() }.toSortedSet()
                    val dpPlaceStr = dpPlaces.joinToString(", ")
                    val dpRange = SlotKeyFactory.formatRangeCompact(dpS, dpE)
                    val dpVal = if (dpPlaceStr.isNotEmpty()) "$dpRange @ $dpPlaceStr" else dpRange

                    if (dpS != ex.startMinutes || dpE != ex.endMinutes) {
                        val delta = maxOf(abs(ex.startMinutes - dpS), abs(ex.endMinutes - dpE))
                        val severity = if (delta >= 60) "HIGH" else "MINOR"
                        val exFmt = "${SlotKeyFactory.formatMinutes(ex.startMinutes)}–${SlotKeyFactory.formatMinutes(ex.endMinutes)}"
                        val dpFmt = "${SlotKeyFactory.formatMinutes(dpS)}–${SlotKeyFactory.formatMinutes(dpE)}"
                        cIds.add(
                            addConflict(
                                classCode = ex.classCode,
                                date = ex.date,
                                severity = severity,
                                category = "TIME_MISMATCH",
                                slug = slug,
                                summaryTr = "Sınav Takvimi: $exFmt · Ders Programı: $dpFmt",
                                summaryEn = "Exam Schedule: $exFmt · Timetable: $dpFmt",
                                examVal = examVal,
                                timetableVal = dpVal,
                            )
                        )
                    }

                    if (ex.room.isNotEmpty() && ex.room !in dpPlaces) {
                        val shownPlace = dpPlaceStr.ifEmpty { "—" }
                        cIds.add(
                            addConflict(
                                classCode = ex.classCode,
                                date = ex.date,
                                severity = "MINOR",
                                category = "ROOM_MISMATCH",
                                slug = slug,
                                summaryTr = "Salon farkı — Sınav Takvimi: ${ex.room} · Ders Programı: $shownPlace",
                                summaryEn = "Room mismatch — Exam Schedule: ${ex.room} · Timetable: $shownPlace",
                                examVal = examVal,
                                timetableVal = dpVal,
                            )
                        )
                    }
                }
            }

            examsOut.add(
                ExamDto(
                    examKey = examKey,
                    classCode = ex.classCode,
                    committeeCode = ex.committeeCode,
                    title = ex.title,
                    date = ex.date,
                    startMinutes = ex.startMinutes,
                    endMinutes = ex.endMinutes,
                    room = ex.room,
                    kind = kind.name,
                    conflictIds = cIds,
                )
            )
        }

        // Cross-class holiday day-shift check (catches 3EN Apr 23/24)
        val allClasses = classes.map { it.classCode }.toSortedSet()
        for ((tag, byDate) in holidaysByTagDate) {
            val majorityDates = byDate.filterValues { it.size >= 4 }.keys
            for (majD in majorityDates) {
                val majClasses = byDate[majD].orEmpty()
                val majDt = LocalDate.parse(majD)
                val missing = allClasses.filter { it !in majClasses }
                for (mc in missing) {
                    addConflict(
                        classCode = mc,
                        date = majD,
                        severity = "HIGH",
                        category = "HOLIDAY_DAY_SHIFT",
                        slug = tag.lowercase(Locale.ROOT),
                        summaryTr = "Diğer sınıflar bu günü resmi tatil ($tag) gösterirken $mc programında ders görünüyor.",
                        summaryEn = "Other classes mark this date as a holiday ($tag), while $mc lists regular sessions.",
                        examVal = "Other classes: $majD (RT)",
                        timetableVal = "$mc: missing holiday on $majD",
                    )
                    for ((otherD, otherCs) in byDate) {
                        if (otherD != majD && mc in otherCs &&
                            abs(ChronoUnit.DAYS.between(LocalDate.parse(otherD), majDt)) <= 3
                        ) {
                            addConflict(
                                classCode = mc,
                                date = otherD,
                                severity = "HIGH",
                                category = "HOLIDAY_DAY_SHIFT",
                                slug = "${tag.lowercase(Locale.ROOT)}_shifted",
                                summaryTr = "$mc bu tatili ($tag) $majD yerine $otherD gününe yazmış.",
                                summaryEn = "$mc lists this holiday ($tag) on $otherD instead of $majD.",
                                examVal = "Other classes: $majD (RT)",
                                timetableVal = "$mc: $otherD (RT)",
                            )
                        }
                    }
                }
            }
        }

        // Committee %20 formula anomaly warnings
        for (c in committees) {
            if (c.hasPctAnomaly) {
                val repStr = trimZero(c.excelReported20Pct ?: 0.0)
                val compStr = trimZero(c.computedTheoretical20Pct)
                val theoStr = trimZero(c.theoreticalHours)
                addConflict(
                    classCode = c.classCode,
                    date = minScheduleDate,
                    severity = "MINOR",
                    category = "PCT_ANOMALY",
                    slug = "k${c.committeeCode}_pct20",
                    summaryTr = "${c.committeeCode}. kurul %20 teorik sınırı Excel'de $repStr, hesaplanan $compStr saat.",
                    summaryEn = "Committee ${c.committeeCode} 20% theoretical limit is ${repStr}h in Excel vs ${compStr}h computed.",
                    examVal = "Excel %20: ${repStr}h",
                    timetableVal = "20% of ${theoStr}h = ${compStr}h",
                )
            }
        }

        return examsOut to conflicts
    }

    private fun trimZero(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
}
