package com.talha.atamed.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "official_slots",
    indices = [
        Index(value = ["classCode", "date"]),
        Index(value = ["classCode", "committeeCode"]),
    ],
)
data class OfficialSlotEntity(
    @PrimaryKey val slotKey: String,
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
    val slotType: String,
)

@Entity(
    tableName = "official_exams",
    indices = [Index(value = ["classCode", "date"])],
)
data class OfficialExamEntity(
    @PrimaryKey val examKey: String,
    val classCode: String,
    val committeeCode: String,
    val title: String,
    val date: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val room: String,
    val kind: String,
    /** Comma-separated conflict IDs referencing schedule_conflicts.id */
    val conflictIdsCsv: String,
)

@Entity(
    tableName = "official_committees",
    primaryKeys = ["classCode", "committeeCode"],
)
data class OfficialCommitteeEntity(
    val classCode: String,
    val committeeCode: String,
    val title: String,
    val practicalHours: Double,
    val theoreticalHours: Double,
    val totalHours: Double,
    val ects: Double,
    val excelReported20Pct: Double?,
    val computedTheoretical20Pct: Double,
    val hasPctAnomaly: Boolean,
)

@Entity(
    tableName = "schedule_conflicts",
    indices = [Index(value = ["classCode", "date"])],
)
data class ScheduleConflictEntity(
    @PrimaryKey val id: String,
    val classCode: String,
    val date: String,
    val severity: String,
    val category: String,
    val summaryTr: String,
    val summaryEn: String,
    val examScheduleValue: String,
    val timetableValue: String,
)

@Entity(tableName = "schedule_meta")
data class ScheduleMetaEntity(
    @PrimaryKey val id: Int = 1,
    val schemaVersion: Int,
    val academicYear: String,
    val sourceFileName: String,
    val sourceSha256: String,
    val importedAtEpochMillis: Long,
    /** JSON-encoded List<ClassInfoDto> derived from the latest import */
    val classesJson: String,
)

// --- Preserved mutable user-state tables (NEVER wiped on .xlsx re-import) ---

@Entity(tableName = "user_alarms")
data class UserAlarmEntity(
    @PrimaryKey val slotKey: String,
    val enabled: Boolean,
    val leadMinutes: Int,
    val exactOverrideMinutes: Int? = null,
    val customLabel: String = "",
    val updatedAtEpochMillis: Long,
)

@Entity(tableName = "block_overrides")
data class BlockOverrideEntity(
    @PrimaryKey val slotKey: String,
    val isCanceled: Boolean = false,
    val roomOverride: String? = null,
    val startOverride: Int? = null,
    val endOverride: Int? = null,
    val note: String = "",
    val source: String = "USER", // USER | PATCH
)

@Entity(tableName = "department_prefs")
data class DepartmentPrefEntity(
    @PrimaryKey val deptKey: String,
    val colorArgb: Long? = null,
)

@Entity(
    tableName = "absence_logs",
    indices = [Index(value = ["slotKey"], unique = true)],
)
data class AbsenceLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val classCode: String,
    val committeeCode: String,
    val slotKey: String,
    val category: String, // THEORETIC | PRACTICAL
    val hours: Double,
    val note: String = "",
    val loggedAtEpochMillis: Long,
)

@Entity(
    tableName = "absence_limits",
    primaryKeys = ["classCode", "committeeCode", "category"],
)
data class AbsenceLimitEntity(
    val classCode: String,
    val committeeCode: String,
    val category: String, // THEORETIC | PRACTICAL
    val maxAbsentHours: Double,
)

@Entity(tableName = "applied_patches")
data class AppliedPatchEntity(
    @PrimaryKey val patchId: String,
    val description: String,
    val appliedAtEpochMillis: Long,
    val rawPayloadJson: String,
)
