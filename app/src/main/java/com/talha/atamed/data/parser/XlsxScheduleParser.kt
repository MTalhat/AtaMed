package com.talha.atamed.data.parser

import com.talha.atamed.data.model.ClassInfoDto
import com.talha.atamed.data.model.CommitteeDto
import com.talha.atamed.data.model.ScheduleBundle
import com.talha.atamed.data.model.SlotDto
import com.talha.atamed.domain.GroupMatcher
import com.talha.atamed.domain.NonLectureRules
import com.talha.atamed.domain.SlotKeyFactory
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipFile
import kotlin.math.abs
import kotlin.math.round

class XlsxScheduleParser(
    private val pullParserFactory: () -> XmlPullParser = { android.util.Xml.newPullParser() },
) {
    companion object {
        const val SCHEMA_VERSION = 1
        private val CLASS_CODE_MAP = mapOf(
            "TIP101" to "1TR",
            "TIP201" to "2TR",
            "TIP301" to "3TR",
            "MED101" to "1EN",
            "MED201" to "2EN",
            "MED301" to "3EN",
        )
    }

    fun parse(file: File, sourceDisplayName: String = file.name): ScheduleBundle {
        val sha256 = sha256Hex(file)
        ZipFile(file).use { zip ->
            val workbookInfo = readWorkbookInfo(zip)
            val rels = readRelationships(zip)
            val sharedStrings = readSharedStringsIfPresent(zip)

            val sheetPaths = workbookInfo.sheets.mapNotNull { sheet ->
                val target = rels[sheet.relId] ?: return@mapNotNull null
                val normalized = normalizeZipPath(target)
                if (zip.getEntry(normalized) != null) sheet.name to normalized else null
            }

            var schedulePath: String? = null
            var examsPath: String? = null
            var committeePath: String? = null

            for ((_, path) in sheetPaths) {
                val preview = readTopRows(zip, path, sharedStrings, maxRows = 4)
                    .joinToString(" | ") { row ->
                        row.values.joinToString(" ") { SlotKeyFactory.keyLower(it) }
                    }
                if (schedulePath == null &&
                    ("tarih" in preview || "date" in preview) &&
                    ("bölüm" in preview || "dep." in preview) &&
                    ("saat" in preview || "hour" in preview)
                ) {
                    schedulePath = path
                } else if (examsPath == null &&
                    ("sınıf-class" in preview || ("sınav" in preview && "tarih-date" in preview))
                ) {
                    examsPath = path
                } else if (committeePath == null &&
                    "kurul adı" in preview && "akts" in preview
                ) {
                    committeePath = path
                }
            }

            requireNotNull(schedulePath) { "Could not detect schedule sheet in ${file.name}" }
            requireNotNull(examsPath) { "Could not detect exams sheet in ${file.name}" }
            requireNotNull(committeePath) { "Could not detect committee sheet in ${file.name}" }

            val committees = parseCommittees(zip, committeePath, sharedStrings)
            val (classes, slots, minDate, maxDate) = parseSchedule(
                zip = zip,
                sheetPath = schedulePath,
                sharedStrings = sharedStrings,
                isDate1904 = workbookInfo.isDate1904,
            )
            val rawExams = parseRawExams(
                zip = zip,
                sheetPath = examsPath,
                sharedStrings = sharedStrings,
                isDate1904 = workbookInfo.isDate1904,
            )

            val (exams, conflicts) = ExamConflictDetector.detect(
                classes = classes,
                slots = slots,
                committees = committees,
                rawExams = rawExams,
                minScheduleDate = minDate,
                maxScheduleDate = maxDate,
            )

            // Multi-year safeguard: derive academicYear dynamically from parsed slot dates (never KAPAK).
            val academicYear = "${minDate.substring(0, 4)}-${maxDate.substring(0, 4)}"
            val generatedAt = DateTimeFormatter.ISO_OFFSET_DATE_TIME
                .withZone(ZoneId.of("Europe/Istanbul"))
                .format(Instant.now())

            return ScheduleBundle(
                schemaVersion = SCHEMA_VERSION,
                academicYear = academicYear,
                sourceFileName = sourceDisplayName,
                sourceSha256 = sha256,
                generatedAt = generatedAt,
                classes = classes,
                committees = committees,
                slots = slots,
                exams = exams,
                conflicts = conflicts,
            )
        }
    }

    private data class SheetRef(val name: String, val relId: String)
    private data class WorkbookInfo(val isDate1904: Boolean, val sheets: List<SheetRef>)

    private data class ParsedSchedule(
        val classes: List<ClassInfoDto>,
        val slots: List<SlotDto>,
        val minDate: String,
        val maxDate: String,
    )

    private fun readWorkbookInfo(zip: ZipFile): WorkbookInfo {
        val entry = zip.getEntry("xl/workbook.xml")
            ?: throw IllegalArgumentException("Missing xl/workbook.xml in xlsx")
        var isDate1904 = false
        val sheets = mutableListOf<SheetRef>()

        zip.getInputStream(entry).use { stream ->
            val parser = newConfiguredParser(stream)
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (SharedStrings.localTag(parser.name)) {
                        "workbookPr" -> {
                            val attr = parser.getAttributeValue(null, "date1904")
                            if (attr == "1" || attr.equals("true", ignoreCase = true)) {
                                isDate1904 = true
                            }
                        }
                        "sheet" -> {
                            val name = parser.getAttributeValue(null, "name").orEmpty()
                            val relId = parser.getAttributeValue(null, "r:id")
                                ?: findAttributeEndingWith(parser, "id").orEmpty()
                            if (name.isNotEmpty() && relId.isNotEmpty()) {
                                sheets.add(SheetRef(name, relId))
                            }
                        }
                    }
                }
                event = parser.next()
            }
        }
        return WorkbookInfo(isDate1904, sheets)
    }

    private fun readRelationships(zip: ZipFile): Map<String, String> {
        val entry = zip.getEntry("xl/_rels/workbook.xml.rels")
            ?: throw IllegalArgumentException("Missing xl/_rels/workbook.xml.rels in xlsx")
        val map = mutableMapOf<String, String>()
        zip.getInputStream(entry).use { stream ->
            val parser = newConfiguredParser(stream)
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && SharedStrings.localTag(parser.name) == "Relationship") {
                    val id = parser.getAttributeValue(null, "Id").orEmpty()
                    val target = parser.getAttributeValue(null, "Target").orEmpty()
                    if (id.isNotEmpty() && target.isNotEmpty()) {
                        map[id] = target
                    }
                }
                event = parser.next()
            }
        }
        return map
    }

    private fun readSharedStringsIfPresent(zip: ZipFile): List<String> {
        val entry = zip.getEntry("xl/sharedStrings.xml") ?: return emptyList()
        return zip.getInputStream(entry).use { stream ->
            SharedStrings.parse(stream, pullParserFactory)
        }
    }

    private fun readTopRows(
        zip: ZipFile,
        sheetPath: String,
        sharedStrings: List<String>,
        maxRows: Int,
    ): List<Map<Int, String>> {
        val rows = mutableListOf<Map<Int, String>>()
        streamSheetRows(zip, sheetPath, sharedStrings) { rowNum, cells ->
            if (rowNum <= maxRows) {
                rows.add(cells)
                true
            } else {
                false
            }
        }
        return rows
    }

    private fun streamSheetRows(
        zip: ZipFile,
        sheetPath: String,
        sharedStrings: List<String>,
        onRow: (rowNum: Int, cells: Map<Int, String>) -> Boolean,
    ) {
        val entry = zip.getEntry(sheetPath) ?: return
        zip.getInputStream(entry).use { stream ->
            val parser = newConfiguredParser(stream)
            var event = parser.eventType
            var currentRowNum = 0
            var currentCells = HashMap<Int, String>(16)
            var currentCol = -1
            var currentType: String? = null
            var inValue = false
            val valueBuf = StringBuilder()

            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        when (SharedStrings.localTag(parser.name)) {
                            "row" -> {
                                currentRowNum = parser.getAttributeValue(null, "r")?.toIntOrNull()
                                    ?: (currentRowNum + 1)
                                currentCells = HashMap(16)
                            }
                            "c" -> {
                                val ref = parser.getAttributeValue(null, "r").orEmpty()
                                currentCol = if (ref.isNotEmpty()) ExcelDateUtils.columnRefToIndex(ref) else (currentCol + 1)
                                currentType = parser.getAttributeValue(null, "t")
                                valueBuf.setLength(0)
                            }
                            "v" -> {
                                inValue = true
                                valueBuf.setLength(0)
                            }
                            "is" -> {
                                if (currentCol >= 0) {
                                    currentCells[currentCol] = SharedStrings.readInlineString(parser)
                                }
                            }
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (inValue && parser.text != null) {
                            valueBuf.append(parser.text)
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        when (SharedStrings.localTag(parser.name)) {
                            "v" -> {
                                inValue = false
                                if (currentCol >= 0) {
                                    val rawVal = valueBuf.toString()
                                    val decoded = when (currentType) {
                                        "s" -> {
                                            val idx = rawVal.trim().toIntOrNull()
                                            if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                                        }
                                        "b" -> if (rawVal.trim() == "1") "TRUE" else "FALSE"
                                        else -> rawVal
                                    }
                                    currentCells[currentCol] = decoded
                                }
                            }
                            "c" -> {
                                currentType = null
                            }
                            "row" -> {
                                if (!onRow(currentRowNum, currentCells)) return
                            }
                        }
                    }
                }
                event = parser.next()
            }
        }
    }

    /**
     * Multi-year safeguard: resolves columns by header text first, falling back to `0..12`.
     */
    private fun resolveScheduleColumns(header: Map<Int, String>): Map<String, Int> {
        val fallback = mapOf(
            "class" to 1,
            "committee" to 2,
            "week" to 3,
            "date" to 4,
            "day" to 5,
            "hour" to 6,
            "department" to 7,
            "topic" to 8,
            "lecturer" to 9,
            "room" to 10,
            "group" to 11,
            "type" to 12,
        )
        val resolved = fallback.toMutableMap()
        for ((colIdx, rawHeader) in header) {
            val h = SlotKeyFactory.keyLower(rawHeader)
            when {
                "sınıf" in h || "class" in h -> resolved["class"] = colIdx
                "kurul" in h || "comm" in h -> resolved["committee"] = colIdx
                "hafta" in h || "week" in h -> resolved["week"] = colIdx
                "tarih" in h || "date" in h -> resolved["date"] = colIdx
                "gün" in h || "day" in h -> resolved["day"] = colIdx
                "saat" in h || "hour" in h -> resolved["hour"] = colIdx
                "bölüm" in h || "dep" in h -> resolved["department"] = colIdx
                "konu" in h || "topic" in h -> resolved["topic"] = colIdx
                "eğitici" in h || "lecturer" in h -> resolved["lecturer"] = colIdx
                "yer" in h || "place" in h || "room" in h -> resolved["room"] = colIdx
                h == "gr" || "grup" in h || "group" in h -> resolved["group"] = colIdx
                "tür" in h || "type" in h -> resolved["type"] = colIdx
            }
        }
        return resolved
    }

    private fun resolveExamColumns(header: Map<Int, String>): Map<String, Int> {
        val resolved = mutableMapOf(
            "class" to 0,
            "committee" to 1,
            "title" to 2,
            "date" to 3,
            "hour" to 4,
            "room" to 5,
        )
        for ((colIdx, rawHeader) in header) {
            val h = SlotKeyFactory.keyLower(rawHeader)
            when {
                "sınıf" in h || "class" in h -> resolved["class"] = colIdx
                "kurul" in h || "comm" in h -> resolved["committee"] = colIdx
                "sınav" in h || "exam" in h -> resolved["title"] = colIdx
                "tarih" in h || "date" in h -> resolved["date"] = colIdx
                "saat" in h || "hour" in h -> resolved["hour"] = colIdx
                "yer" in h || "place" in h || "room" in h -> resolved["room"] = colIdx
            }
        }
        return resolved
    }

    private fun resolveCommitteeColumns(header: Map<Int, String>): Map<String, Int> {
        val resolved = mutableMapOf(
            "class" to 0,
            "committee" to 1,
            "title" to 2,
            "practical" to 3,
            "theoretical" to 4,
            "total" to 5,
            "ects" to 6,
            "pct20" to 7,
        )
        for ((colIdx, rawHeader) in header) {
            val h = SlotKeyFactory.keyLower(rawHeader)
            when {
                "sınıf" in h || "class" in h -> resolved["class"] = colIdx
                h == "kurul" || "kurul no" in h -> resolved["committee"] = colIdx
                "kurul adı" in h || "name" in h -> resolved["title"] = colIdx
                "pratik" in h || "practical" in h -> resolved["practical"] = colIdx
                "teorik" in h || "theoretical" in h -> resolved["theoretical"] = colIdx
                "toplam" in h || "total" in h -> resolved["total"] = colIdx
                "akts" in h || "ects" in h -> resolved["ects"] = colIdx
                "% 20" in h || "%20" in h -> resolved["pct20"] = colIdx
            }
        }
        return resolved
    }

    private data class RawSlot(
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
        val rawType: String,
    )

    private fun parseSchedule(
        zip: ZipFile,
        sheetPath: String,
        sharedStrings: List<String>,
        isDate1904: Boolean,
    ): ParsedSchedule {
        var headerRowNum = -1
        var colMap = resolveScheduleColumns(emptyMap())
        val rawRows = mutableListOf<RawSlot>()
        val rawGroupsByClass = linkedMapOf<String, MutableSet<String>>()
        var minDate: String? = null
        var maxDate: String? = null

        streamSheetRows(zip, sheetPath, sharedStrings) { rowNum, cells ->
            if (headerRowNum < 0) {
                val joined = cells.values.joinToString(" ") { SlotKeyFactory.keyLower(it) }
                if (rowNum <= 5 && "tarih" in joined && "saat" in joined && "bölüm" in joined) {
                    headerRowNum = rowNum
                    colMap = resolveScheduleColumns(cells)
                }
                return@streamSheetRows true
            }
            if (rowNum <= headerRowNum) return@streamSheetRows true

            val classCode = SlotKeyFactory.normalizeText(cells[colMap.getValue("class")])
            if (classCode.isEmpty()) return@streamSheetRows true

            val rawDate = cells[colMap.getValue("date")].orEmpty()
            val isoDate = ExcelDateUtils.parseExcelDate(rawDate, isDate1904)
            if (minDate == null || isoDate < minDate!!) minDate = isoDate
            if (maxDate == null || isoDate > maxDate!!) maxDate = isoDate

            val dept = SlotKeyFactory.normalizeText(cells[colMap.getValue("department")])
            if (dept.isEmpty()) return@streamSheetRows true

            val comm = ExcelDateUtils.normalizeNumericString(cells[colMap.getValue("committee")].orEmpty())
            val weekNum = ExcelDateUtils.normalizeNumericString(cells[colMap.getValue("week")].orEmpty()).toIntOrNull()
            val dayLabel = SlotKeyFactory.normalizeText(cells[colMap.getValue("day")])
            val (startMin, endMin) = SlotKeyFactory.parseTimeRange(cells[colMap.getValue("hour")].orEmpty())
            val topic = SlotKeyFactory.normalizeText(cells[colMap.getValue("topic")])
            val lecturer = SlotKeyFactory.normalizeText(cells[colMap.getValue("lecturer")])
            val room = SlotKeyFactory.normalizeText(cells[colMap.getValue("room")])
            val rawGroup = SlotKeyFactory.normalizeText(cells[colMap.getValue("group")])
            val rawType = SlotKeyFactory.normalizeText(cells[colMap.getValue("type")])

            val groupSet = rawGroupsByClass.getOrPut(classCode) { mutableSetOf() }
            if (rawGroup.isNotEmpty()) groupSet.add(rawGroup)

            rawRows.add(
                RawSlot(
                    classCode = classCode,
                    committeeCode = comm,
                    weekNumber = weekNum,
                    date = isoDate,
                    dayLabel = dayLabel,
                    startMinutes = startMin,
                    endMinutes = endMin,
                    department = dept,
                    topic = topic,
                    lecturer = lecturer,
                    room = room,
                    rawGroup = rawGroup,
                    rawType = rawType,
                )
            )
            true
        }

        val derivedClasses = GroupMatcher.deriveClassGroups(rawGroupsByClass)
        val classInfoByCode = derivedClasses.associateBy { it.classCode }
        val seenKeys = HashSet<String>(rawRows.size * 2)
        val slots = ArrayList<SlotDto>(rawRows.size)

        for (rr in rawRows) {
            val collapsed = GroupMatcher.collapseGroup(rr.rawGroup, classInfoByCode[rr.classCode])
            val slotType = NonLectureRules.classifySlotType(rr.committeeCode, rr.rawType, rr.department)
            val key = SlotKeyFactory.buildSlotKey(
                classCode = rr.classCode,
                date = rr.date,
                startMinutes = rr.startMinutes,
                endMinutes = rr.endMinutes,
                department = rr.department,
                collapsedGroup = collapsed,
            )
            check(seenKeys.add(key)) { "Duplicate slotKey detected: $key" }

            slots.add(
                SlotDto(
                    slotKey = key,
                    classCode = rr.classCode,
                    committeeCode = rr.committeeCode,
                    weekNumber = rr.weekNumber,
                    date = rr.date,
                    dayLabel = rr.dayLabel,
                    startMinutes = rr.startMinutes,
                    endMinutes = rr.endMinutes,
                    department = rr.department,
                    topic = rr.topic,
                    lecturer = rr.lecturer,
                    room = rr.room,
                    rawGroup = rr.rawGroup,
                    collapsedGroup = collapsed,
                    rawType = rr.rawType,
                    slotType = slotType.name,
                )
            )
        }

        val classesDto = derivedClasses.map {
            ClassInfoDto(
                classCode = it.classCode,
                language = it.language,
                allGroups = it.allGroups,
                leafGroups = it.leafGroups,
                requiresSubGroup = it.requiresSubGroup,
            )
        }

        return ParsedSchedule(
            classes = classesDto,
            slots = slots,
            minDate = minDate ?: throw IllegalArgumentException("No dated rows found in schedule sheet"),
            maxDate = maxDate ?: throw IllegalArgumentException("No dated rows found in schedule sheet"),
        )
    }

    private fun parseCommittees(
        zip: ZipFile,
        sheetPath: String,
        sharedStrings: List<String>,
    ): List<CommitteeDto> {
        var headerRowNum = -1
        var colMap = resolveCommitteeColumns(emptyMap())
        var currentClass: String? = null
        val committees = mutableListOf<CommitteeDto>()

        streamSheetRows(zip, sheetPath, sharedStrings) { rowNum, cells ->
            if (headerRowNum < 0) {
                val joined = cells.values.joinToString(" ") { SlotKeyFactory.keyLower(it) }
                if (rowNum <= 5 && "kurul adı" in joined && "akts" in joined) {
                    headerRowNum = rowNum
                    colMap = resolveCommitteeColumns(cells)
                }
                return@streamSheetRows true
            }
            if (rowNum <= headerRowNum) return@streamSheetRows true

            val colA = SlotKeyFactory.normalizeText(cells[colMap.getValue("class")]).uppercase(Locale.ROOT)
            for ((code, cls) in CLASS_CODE_MAP) {
                if (code in colA) {
                    currentClass = cls
                    break
                }
            }
            val activeClass = currentClass ?: return@streamSheetRows true

            // Check Kurul column on the SAME row (MED201 and MED301 place Kurul=1 inline)
            val kNum = ExcelDateUtils.normalizeNumericString(cells[colMap.getValue("committee")].orEmpty()).toIntOrNull()
            if (kNum == null || kNum !in 1..7) return@streamSheetRows true

            val title = SlotKeyFactory.normalizeText(cells[colMap.getValue("title")])
            val pracH = cells[colMap.getValue("practical")]?.trim()?.toDoubleOrNull() ?: 0.0
            val theoH = cells[colMap.getValue("theoretical")]?.trim()?.toDoubleOrNull() ?: 0.0
            val totalH = cells[colMap.getValue("total")]?.trim()?.toDoubleOrNull() ?: (pracH + theoH)
            val ects = cells[colMap.getValue("ects")]?.trim()?.toDoubleOrNull() ?: 0.0
            val reportedPct = cells[colMap.getValue("pct20")]?.trim()?.toDoubleOrNull()
            val computedPct = round(theoH * 20.0) / 100.0
            val hasAnomaly = reportedPct != null && abs(reportedPct - computedPct) > 0.01

            committees.add(
                CommitteeDto(
                    classCode = activeClass,
                    committeeCode = kNum.toString(),
                    title = title,
                    practicalHours = pracH,
                    theoreticalHours = theoH,
                    totalHours = totalH,
                    ects = ects,
                    excelReported20Pct = reportedPct,
                    computedTheoretical20Pct = computedPct,
                    hasPctAnomaly = hasAnomaly,
                )
            )
            true
        }
        return committees
    }

    private fun parseRawExams(
        zip: ZipFile,
        sheetPath: String,
        sharedStrings: List<String>,
        isDate1904: Boolean,
    ): List<ExamConflictDetector.RawExamRow> {
        var headerRowNum = -1
        var colMap = resolveExamColumns(emptyMap())
        val out = mutableListOf<ExamConflictDetector.RawExamRow>()

        streamSheetRows(zip, sheetPath, sharedStrings) { rowNum, cells ->
            if (headerRowNum < 0) {
                val joined = cells.values.joinToString(" ") { SlotKeyFactory.keyLower(it) }
                if (rowNum <= 5 && "sınıf-class" in joined && "sınav" in joined && "tarih-date" in joined) {
                    headerRowNum = rowNum
                    colMap = resolveExamColumns(cells)
                }
                return@streamSheetRows true
            }
            if (rowNum <= headerRowNum) return@streamSheetRows true

            val classCode = SlotKeyFactory.normalizeText(cells[colMap.getValue("class")])
            val title = SlotKeyFactory.normalizeText(cells[colMap.getValue("title")])
            if (classCode.isEmpty() && title.isEmpty()) return@streamSheetRows true

            val comm = ExcelDateUtils.normalizeNumericString(cells[colMap.getValue("committee")].orEmpty())
            val date = ExcelDateUtils.parseExcelDate(cells[colMap.getValue("date")].orEmpty(), isDate1904)
            val (startMin, endMin) = SlotKeyFactory.parseTimeRange(cells[colMap.getValue("hour")].orEmpty())
            val room = SlotKeyFactory.normalizeText(cells[colMap.getValue("room")])

            out.add(
                ExamConflictDetector.RawExamRow(
                    classCode = classCode,
                    committeeCode = comm,
                    title = title,
                    date = date,
                    startMinutes = startMin,
                    endMinutes = endMin,
                    room = room,
                )
            )
            true
        }
        return out
    }

    private fun newConfiguredParser(stream: java.io.InputStream): XmlPullParser {
        val parser = pullParserFactory()
        try {
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        } catch (_: Exception) {
            // Safe fallback
        }
        parser.setInput(stream, "UTF-8")
        return parser
    }

    private fun findAttributeEndingWith(parser: XmlPullParser, suffix: String): String? {
        for (i in 0 until parser.attributeCount) {
            val name = parser.getAttributeName(i)
            if (name == suffix || name.endsWith(":$suffix")) {
                return parser.getAttributeValue(i)
            }
        }
        return null
    }

    private fun normalizeZipPath(target: String): String {
        val cleaned = target.trimStart('/')
        return if (cleaned.startsWith("xl/")) cleaned else "xl/$cleaned"
    }

    private fun sha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                md.update(buf, 0, read)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
