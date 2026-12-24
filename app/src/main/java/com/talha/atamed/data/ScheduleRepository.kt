package com.talha.atamed.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.talha.atamed.data.db.AbsenceLimitEntity
import com.talha.atamed.data.db.AbsenceLogEntity
import com.talha.atamed.data.db.BlockOverrideEntity
import com.talha.atamed.data.db.DateBounds
import com.talha.atamed.data.db.DepartmentPrefEntity
import com.talha.atamed.data.db.OfficialCommitteeEntity
import com.talha.atamed.data.db.OfficialExamEntity
import com.talha.atamed.data.db.OfficialScheduleDao
import com.talha.atamed.data.db.OfficialSlotEntity
import com.talha.atamed.data.db.ScheduleConflictEntity
import com.talha.atamed.data.db.ScheduleMetaEntity
import com.talha.atamed.data.db.UserAlarmEntity
import com.talha.atamed.data.db.UserStateDao
import com.talha.atamed.data.model.BackupAbsenceLimitDto
import com.talha.atamed.data.model.BackupAbsenceLogDto
import com.talha.atamed.data.model.BackupAlarmDto
import com.talha.atamed.data.model.BackupDepartmentPrefDto
import com.talha.atamed.data.model.BackupOverrideDto
import com.talha.atamed.data.model.ClassInfoDto
import com.talha.atamed.data.model.ScheduleBundle
import com.talha.atamed.data.model.UserBackup
import com.talha.atamed.data.parser.XlsxScheduleParser
import com.talha.atamed.data.prefs.ThemeMode
import com.talha.atamed.data.prefs.UserPrefs
import com.talha.atamed.domain.AutoArmPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ImportResult(
    val academicYear: String,
    val slotCount: Int,
    val examCount: Int,
    val conflictCount: Int,
    val orphanedEnabledAlarms: List<UserAlarmEntity>,
)

sealed interface IncomingFilePreview {
    data class Xlsx(val bundle: ScheduleBundle) : IncomingFilePreview
    data class Backup(val backup: UserBackup, val fileName: String) : IncomingFilePreview
}

class ScheduleRepository(
    private val officialDao: OfficialScheduleDao,
    private val userDao: UserStateDao,
    private val xlsxParser: XlsxScheduleParser = XlsxScheduleParser(),
    private val json: Json = Json { ignoreUnknownKeys = true; prettyPrint = true },
) {
    suspend fun seedFromAssetsIfEmpty(context: Context): Boolean = withContext(Dispatchers.IO) {
        if (officialDao.getMeta() != null) return@withContext false
        val raw = context.assets.open("default_schedule.json").bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
        val bundle = json.decodeFromString<ScheduleBundle>(raw)
        importBundle(bundle)
        true
    }

    fun decodeClasses(meta: ScheduleMetaEntity?): List<ClassInfoDto> {
        if (meta == null || meta.classesJson.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<ClassInfoDto>>(meta.classesJson) }
            .getOrDefault(emptyList())
    }

    /**
     * Immediately copies the content:// URI bytes to cacheDir so temporary WhatsApp grants
     * cannot expire mid-parse, inspects magic bytes/extension, and parses into a preview object.
     */
    suspend fun inspectIncomingUri(
        context: Context,
        uri: Uri,
    ): IncomingFilePreview = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(context, uri)
        val tempFile = File(context.cacheDir, "incoming_temp.bin")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException("Cannot open URI stream")

            val header = ByteArray(4)
            val bytesRead = tempFile.inputStream().use { it.read(header) }
            val isZip = bytesRead >= 4 &&
                header[0] == 0x50.toByte() &&
                header[1] == 0x4B.toByte() &&
                header[2] == 0x03.toByte() &&
                header[3] == 0x04.toByte()

            val mime = context.contentResolver.getType(uri).orEmpty().lowercase(Locale.ROOT)
            val nameLower = displayName.lowercase(Locale.ROOT)

            if (isZip || nameLower.endsWith(".xlsx") || mime.contains("spreadsheetml")) {
                val bundle = xlsxParser.parse(tempFile, displayName.ifBlank { "imported.xlsx" })
                IncomingFilePreview.Xlsx(bundle)
            } else {
                val text = tempFile.readText(Charsets.UTF_8).trimStart()
                if (!text.startsWith("{")) {
                    throw IllegalArgumentException("Unsupported file format: $displayName")
                }
                val backup = json.decodeFromString<UserBackup>(text)
                IncomingFilePreview.Backup(backup, displayName.ifBlank { "backup.json" })
            }
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }

    suspend fun importFromXlsxUri(
        context: Context,
        uri: Uri,
        displayName: String = "imported.xlsx",
    ): ImportResult = withContext(Dispatchers.IO) {
        val tempFile = File(context.cacheDir, "import_temp.xlsx")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException("Cannot open URI stream: $uri")
            importFromXlsxFile(tempFile, displayName)
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }

    suspend fun importFromXlsxFile(
        file: File,
        displayName: String = file.name,
    ): ImportResult = withContext(Dispatchers.IO) {
        val bundle = xlsxParser.parse(file, displayName)
        importBundle(bundle)
    }

    suspend fun importBundle(bundle: ScheduleBundle): ImportResult = withContext(Dispatchers.IO) {
        val slotEntities = bundle.slots.map { s ->
            OfficialSlotEntity(
                slotKey = s.slotKey,
                classCode = s.classCode,
                committeeCode = s.committeeCode,
                weekNumber = s.weekNumber,
                date = s.date,
                dayLabel = s.dayLabel,
                startMinutes = s.startMinutes,
                endMinutes = s.endMinutes,
                department = s.department,
                topic = s.topic,
                lecturer = s.lecturer,
                room = s.room,
                rawGroup = s.rawGroup,
                collapsedGroup = s.collapsedGroup,
                rawType = s.rawType,
                slotType = s.slotType,
            )
        }
        val examEntities = bundle.exams.map { e ->
            OfficialExamEntity(
                examKey = e.examKey,
                classCode = e.classCode,
                committeeCode = e.committeeCode,
                title = e.title,
                date = e.date,
                startMinutes = e.startMinutes,
                endMinutes = e.endMinutes,
                room = e.room,
                kind = e.kind,
                conflictIdsCsv = e.conflictIds.joinToString(","),
            )
        }
        val committeeEntities = bundle.committees.map { c ->
            OfficialCommitteeEntity(
                classCode = c.classCode,
                committeeCode = c.committeeCode,
                title = c.title,
                practicalHours = c.practicalHours,
                theoreticalHours = c.theoreticalHours,
                totalHours = c.totalHours,
                ects = c.ects,
                excelReported20Pct = c.excelReported20Pct,
                computedTheoretical20Pct = c.computedTheoretical20Pct,
                hasPctAnomaly = c.hasPctAnomaly,
            )
        }
        val conflictEntities = bundle.conflicts.map { cf ->
            ScheduleConflictEntity(
                id = cf.id,
                classCode = cf.classCode,
                date = cf.date,
                severity = cf.severity,
                category = cf.category,
                summaryTr = cf.summaryTr,
                summaryEn = cf.summaryEn,
                examScheduleValue = cf.examScheduleValue,
                timetableValue = cf.timetableValue,
            )
        }

        // Multi-year safeguard: derive academicYear from actual slot date bounds (never hardcoded / KAPAK).
        val minDate = bundle.slots.minOfOrNull { it.date }
        val maxDate = bundle.slots.maxOfOrNull { it.date }
        val derivedYear = if (minDate != null && maxDate != null) {
            "${minDate.substring(0, 4)}-${maxDate.substring(0, 4)}"
        } else {
            bundle.academicYear
        }

        val meta = ScheduleMetaEntity(
            id = 1,
            schemaVersion = bundle.schemaVersion,
            academicYear = derivedYear,
            sourceFileName = bundle.sourceFileName,
            sourceSha256 = bundle.sourceSha256,
            importedAtEpochMillis = System.currentTimeMillis(),
            classesJson = json.encodeToString(bundle.classes),
        )

        officialDao.replaceOfficialData(
            slots = slotEntities,
            exams = examEntities,
            committees = committeeEntities,
            conflicts = conflictEntities,
            meta = meta,
        )

        val validKeys = slotEntities.asSequence().map { it.slotKey }.toHashSet()
        val orphans = userDao.getEnabledAlarms().filter { it.slotKey !in validKeys }

        ImportResult(
            academicYear = derivedYear,
            slotCount = slotEntities.size,
            examCount = examEntities.size,
            conflictCount = conflictEntities.size,
            orphanedEnabledAlarms = orphans,
        )
    }

    suspend fun exportUserBackup(
        context: Context,
        userPrefs: UserPrefs,
    ): File = withContext(Dispatchers.IO) {
        val settings = userPrefs.settings.first()
        val backup = UserBackup(
            schemaVersion = 1,
            exportedAtEpochMillis = System.currentTimeMillis(),
            selectedClass = settings.selectedClass,
            selectedGroup = settings.selectedGroup,
            leadMinutes = settings.leadMinutes,
            snoozeMinutes = settings.snoozeMinutes,
            autoArmPreset = settings.autoArmPreset.name,
            useDeviceTimezone = settings.useDeviceTimezone,
            languageTag = settings.languageTag,
            themeMode = settings.themeMode.name,
            useDynamicColor = settings.useDynamicColor,
            alarms = userDao.getAllAlarms().map {
                BackupAlarmDto(
                    slotKey = it.slotKey,
                    enabled = it.enabled,
                    leadMinutes = it.leadMinutes,
                    exactOverrideMinutes = it.exactOverrideMinutes,
                    customLabel = it.customLabel,
                    updatedAtEpochMillis = it.updatedAtEpochMillis,
                )
            },
            overrides = userDao.getAllOverrides().map {
                BackupOverrideDto(
                    slotKey = it.slotKey,
                    isCanceled = it.isCanceled,
                    roomOverride = it.roomOverride,
                    startOverride = it.startOverride,
                    endOverride = it.endOverride,
                    note = it.note,
                    source = it.source,
                )
            },
            departmentPrefs = userDao.getAllDepartmentPrefs().map {
                BackupDepartmentPrefDto(deptKey = it.deptKey, colorArgb = it.colorArgb)
            },
            absenceLogs = userDao.getAllAbsenceLogs().map {
                BackupAbsenceLogDto(
                    classCode = it.classCode,
                    committeeCode = it.committeeCode,
                    slotKey = it.slotKey,
                    category = it.category,
                    hours = it.hours,
                    note = it.note,
                    loggedAtEpochMillis = it.loggedAtEpochMillis,
                )
            },
            absenceLimits = userDao.getAllAbsenceLimits().map {
                BackupAbsenceLimitDto(
                    classCode = it.classCode,
                    committeeCode = it.committeeCode,
                    category = it.category,
                    maxAbsentHours = it.maxAbsentHours,
                )
            },
        )

        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm", Locale.ROOT))
        val outFile = File(exportsDir, "atamed-backup-$stamp.json")
        outFile.writeText(json.encodeToString(backup), Charsets.UTF_8)
        outFile
    }

    suspend fun restoreUserBackup(
        backup: UserBackup,
        userPrefs: UserPrefs,
    ): List<UserAlarmEntity> = withContext(Dispatchers.IO) {
        val alarmEntities = backup.alarms.map {
            UserAlarmEntity(
                slotKey = it.slotKey,
                enabled = it.enabled,
                leadMinutes = it.leadMinutes,
                exactOverrideMinutes = it.exactOverrideMinutes,
                customLabel = it.customLabel,
                updatedAtEpochMillis = it.updatedAtEpochMillis,
            )
        }
        val overrideEntities = backup.overrides.map {
            BlockOverrideEntity(
                slotKey = it.slotKey,
                isCanceled = it.isCanceled,
                roomOverride = it.roomOverride,
                startOverride = it.startOverride,
                endOverride = it.endOverride,
                note = it.note,
                source = it.source,
            )
        }
        val prefEntities = backup.departmentPrefs.map {
            DepartmentPrefEntity(deptKey = it.deptKey, colorArgb = it.colorArgb)
        }
        val logEntities = backup.absenceLogs.map {
            AbsenceLogEntity(
                classCode = it.classCode,
                committeeCode = it.committeeCode,
                slotKey = it.slotKey,
                category = it.category,
                hours = it.hours,
                note = it.note,
                loggedAtEpochMillis = it.loggedAtEpochMillis,
            )
        }
        val limitEntities = backup.absenceLimits.map {
            AbsenceLimitEntity(
                classCode = it.classCode,
                committeeCode = it.committeeCode,
                category = it.category,
                maxAbsentHours = it.maxAbsentHours,
            )
        }

        userDao.restoreUserBackup(
            alarms = alarmEntities,
            overrides = overrideEntities,
            departmentPrefs = prefEntities,
            absenceLogs = logEntities,
            absenceLimits = limitEntities,
        )

        if (backup.selectedClass.isNotBlank() && backup.selectedGroup.isNotBlank()) {
            userPrefs.setClassAndGroup(backup.selectedClass, backup.selectedGroup)
        }
        userPrefs.setLeadMinutes(backup.leadMinutes.coerceIn(5, 180))
        userPrefs.setSnoozeMinutes(backup.snoozeMinutes.coerceIn(1, 60))
        val preset = AutoArmPreset.entries.firstOrNull { it.name == backup.autoArmPreset }
            ?: AutoArmPreset.MANUAL_ONLY
        userPrefs.setAutoArmPreset(preset)
        userPrefs.setUseDeviceTimezone(backup.useDeviceTimezone)
        userPrefs.setLanguageTag(backup.languageTag)
        val restoredTheme = ThemeMode.entries.firstOrNull { it.name == backup.themeMode } ?: ThemeMode.SYSTEM
        userPrefs.setThemeMode(restoredTheme)
        backup.useDynamicColor?.let { userPrefs.setUseDynamicColor(it) }

        val validKeys = officialDao.getAllSlotKeys().toHashSet()
        alarmEntities.filter { it.enabled && it.slotKey !in validKeys }
    }

    suspend fun getDateBounds(): DateBounds? = officialDao.getDateBounds()

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        if (uri.scheme == "file") {
            return uri.lastPathSegment?.substringAfterLast('/').orEmpty()
        }
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull().orEmpty().ifBlank { uri.lastPathSegment?.substringAfterLast('/').orEmpty() }
    }
}
