package com.talha.atamed.data.model

import kotlinx.serialization.Serializable

@Serializable
data class ScheduleBundle(
    val schemaVersion: Int,
    val academicYear: String,
    val sourceFileName: String,
    val sourceSha256: String,
    val generatedAt: String,
    val classes: List<ClassInfoDto>,
    val committees: List<CommitteeDto>,
    val slots: List<SlotDto>,
    val exams: List<ExamDto>,
    val conflicts: List<ConflictDto>,
)

@Serializable
data class ClassInfoDto(
    val classCode: String,
    val language: String,
    val allGroups: List<String>,
    val leafGroups: List<String>,
    val requiresSubGroup: Boolean,
)

@Serializable
data class CommitteeDto(
    val classCode: String,
    val committeeCode: String,
    val title: String,
    val practicalHours: Double,
    val theoreticalHours: Double,
    val totalHours: Double,
    val ects: Double,
    val excelReported20Pct: Double? = null,
    val computedTheoretical20Pct: Double,
    val hasPctAnomaly: Boolean,
)

@Serializable
data class SlotDto(
    val slotKey: String,
    val classCode: String,
    val committeeCode: String,
    val weekNumber: Int? = null,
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

@Serializable
data class ExamDto(
    val examKey: String,
    val classCode: String,
    val committeeCode: String,
    val title: String,
    val date: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val room: String,
    val kind: String,
    val conflictIds: List<String> = emptyList(),
)

@Serializable
data class ConflictDto(
    val id: String,
    val classCode: String,
    val date: String,
    val severity: String,
    val category: String,
    val summaryTr: String,
    val summaryEn: String,
    val examScheduleValue: String,
    val timetableValue: String,
)
