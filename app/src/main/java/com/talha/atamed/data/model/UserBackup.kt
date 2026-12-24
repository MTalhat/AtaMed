package com.talha.atamed.data.model

import kotlinx.serialization.Serializable

@Serializable
data class UserBackup(
    val schemaVersion: Int = 1,
    val exportedAtEpochMillis: Long,
    val selectedClass: String = "",
    val selectedGroup: String = "",
    val leadMinutes: Int = 45,
    val snoozeMinutes: Int = 10,
    val autoArmPreset: String = "MANUAL_ONLY",
    val useDeviceTimezone: Boolean = false,
    val languageTag: String = "",
    val themeMode: String = "SYSTEM",
    val useDynamicColor: Boolean? = null,
    val alarms: List<BackupAlarmDto> = emptyList(),
    val overrides: List<BackupOverrideDto> = emptyList(),
    val departmentPrefs: List<BackupDepartmentPrefDto> = emptyList(),
    val absenceLogs: List<BackupAbsenceLogDto> = emptyList(),
    val absenceLimits: List<BackupAbsenceLimitDto> = emptyList(),
)

@Serializable
data class BackupAlarmDto(
    val slotKey: String,
    val enabled: Boolean,
    val leadMinutes: Int,
    val exactOverrideMinutes: Int? = null,
    val customLabel: String = "",
    val updatedAtEpochMillis: Long,
)

@Serializable
data class BackupOverrideDto(
    val slotKey: String,
    val isCanceled: Boolean = false,
    val roomOverride: String? = null,
    val startOverride: Int? = null,
    val endOverride: Int? = null,
    val note: String = "",
    val source: String = "USER",
)

@Serializable
data class BackupDepartmentPrefDto(
    val deptKey: String,
    val colorArgb: Long? = null,
)

@Serializable
data class BackupAbsenceLogDto(
    val classCode: String,
    val committeeCode: String,
    val slotKey: String,
    val category: String,
    val hours: Double,
    val note: String = "",
    val loggedAtEpochMillis: Long,
)

@Serializable
data class BackupAbsenceLimitDto(
    val classCode: String,
    val committeeCode: String,
    val category: String,
    val maxAbsentHours: Double,
)
