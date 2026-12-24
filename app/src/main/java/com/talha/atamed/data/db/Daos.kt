package com.talha.atamed.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

data class DateBounds(
    val minDate: String?,
    val maxDate: String?,
)

@Dao
interface OfficialScheduleDao {
    @Query("SELECT * FROM schedule_meta WHERE id = 1")
    suspend fun getMeta(): ScheduleMetaEntity?

    @Query("SELECT * FROM schedule_meta WHERE id = 1")
    fun observeMeta(): Flow<ScheduleMetaEntity?>

    @Query("SELECT MIN(date) AS minDate, MAX(date) AS maxDate FROM official_slots")
    suspend fun getDateBounds(): DateBounds?

    @Query("SELECT MIN(date) AS minDate, MAX(date) AS maxDate FROM official_slots")
    fun observeDateBounds(): Flow<DateBounds?>

    @Query("SELECT slotKey FROM official_slots")
    suspend fun getAllSlotKeys(): List<String>

    @Query("SELECT * FROM official_slots WHERE classCode = :classCode AND date = :date ORDER BY startMinutes ASC")
    fun observeSlotsForDay(classCode: String, date: String): Flow<List<OfficialSlotEntity>>

    @Query("SELECT * FROM official_slots WHERE classCode = :classCode AND date BETWEEN :startDate AND :endDate ORDER BY date ASC, startMinutes ASC")
    fun observeSlotsInRange(classCode: String, startDate: String, endDate: String): Flow<List<OfficialSlotEntity>>

    @Query("SELECT * FROM official_exams WHERE classCode = :classCode ORDER BY date ASC, startMinutes ASC")
    fun observeExamsForClass(classCode: String): Flow<List<OfficialExamEntity>>

    @Query("SELECT * FROM official_committees WHERE classCode = :classCode ORDER BY committeeCode ASC")
    fun observeCommitteesForClass(classCode: String): Flow<List<OfficialCommitteeEntity>>

    @Query("SELECT * FROM schedule_conflicts WHERE classCode = :classCode ORDER BY date ASC")
    fun observeConflictsForClass(classCode: String): Flow<List<ScheduleConflictEntity>>

    @Query("SELECT * FROM official_slots WHERE classCode = :classCode AND date >= :fromDate ORDER BY date ASC, startMinutes ASC")
    suspend fun getSlotsFromDate(classCode: String, fromDate: String): List<OfficialSlotEntity>

    @Query("SELECT * FROM official_slots WHERE slotKey IN (:slotKeys)")
    suspend fun getSlotsByKeys(slotKeys: List<String>): List<OfficialSlotEntity>

    @Query("DELETE FROM official_slots")
    suspend fun clearSlots()

    @Query("DELETE FROM official_exams")
    suspend fun clearExams()

    @Query("DELETE FROM official_committees")
    suspend fun clearCommittees()

    @Query("DELETE FROM schedule_conflicts")
    suspend fun clearConflicts()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSlots(slots: List<OfficialSlotEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExams(exams: List<OfficialExamEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCommittees(committees: List<OfficialCommitteeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConflicts(conflicts: List<ScheduleConflictEntity>)

    @Upsert
    suspend fun upsertMeta(meta: ScheduleMetaEntity)

    /**
     * Atomically swaps ONLY disposable official tables.
     * User alarms, overrides, colors, absence logs/limits, and patches are never touched.
     */
    @Transaction
    suspend fun replaceOfficialData(
        slots: List<OfficialSlotEntity>,
        exams: List<OfficialExamEntity>,
        committees: List<OfficialCommitteeEntity>,
        conflicts: List<ScheduleConflictEntity>,
        meta: ScheduleMetaEntity,
    ) {
        clearSlots()
        clearExams()
        clearCommittees()
        clearConflicts()
        insertSlots(slots)
        insertExams(exams)
        insertCommittees(committees)
        insertConflicts(conflicts)
        upsertMeta(meta)
    }
}

@Dao
interface UserStateDao {
    @Query("SELECT * FROM user_alarms WHERE enabled = 1")
    suspend fun getEnabledAlarms(): List<UserAlarmEntity>

    @Query("SELECT * FROM user_alarms")
    suspend fun getAllAlarms(): List<UserAlarmEntity>

    @Query("SELECT * FROM user_alarms")
    fun observeAllAlarms(): Flow<List<UserAlarmEntity>>

    @Upsert
    suspend fun upsertAlarm(alarm: UserAlarmEntity)

    @Query("DELETE FROM user_alarms WHERE slotKey = :slotKey")
    suspend fun deleteAlarm(slotKey: String)

    @Query("UPDATE user_alarms SET enabled = 0 WHERE slotKey IN (:slotKeys)")
    suspend fun disableAlarms(slotKeys: List<String>)

    @Query("SELECT * FROM block_overrides")
    fun observeOverrides(): Flow<List<BlockOverrideEntity>>

    @Query("SELECT * FROM block_overrides")
    suspend fun getAllOverrides(): List<BlockOverrideEntity>

    @Upsert
    suspend fun upsertOverride(override: BlockOverrideEntity)

    @Query("DELETE FROM block_overrides WHERE slotKey = :slotKey")
    suspend fun deleteOverride(slotKey: String)

    @Query("SELECT * FROM department_prefs")
    fun observeDepartmentPrefs(): Flow<List<DepartmentPrefEntity>>

    @Query("SELECT * FROM department_prefs")
    suspend fun getAllDepartmentPrefs(): List<DepartmentPrefEntity>

    @Upsert
    suspend fun upsertDepartmentPref(pref: DepartmentPrefEntity)

    @Query("SELECT * FROM absence_logs WHERE classCode = :classCode ORDER BY loggedAtEpochMillis DESC")
    fun observeAbsenceLogs(classCode: String): Flow<List<AbsenceLogEntity>>

    @Query("SELECT * FROM absence_logs")
    suspend fun getAllAbsenceLogs(): List<AbsenceLogEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAbsenceLog(log: AbsenceLogEntity): Long

    @Query("DELETE FROM absence_logs WHERE slotKey = :slotKey")
    suspend fun deleteAbsenceBySlotKey(slotKey: String)

    @Query("SELECT * FROM absence_limits WHERE classCode = :classCode")
    fun observeAbsenceLimits(classCode: String): Flow<List<AbsenceLimitEntity>>

    @Query("SELECT * FROM absence_limits")
    suspend fun getAllAbsenceLimits(): List<AbsenceLimitEntity>

    @Upsert
    suspend fun upsertAbsenceLimit(limit: AbsenceLimitEntity)

    @Query("DELETE FROM user_alarms")
    suspend fun clearAlarms()

    @Query("DELETE FROM block_overrides")
    suspend fun clearOverrides()

    @Query("DELETE FROM department_prefs")
    suspend fun clearDepartmentPrefs()

    @Query("DELETE FROM absence_logs")
    suspend fun clearAbsenceLogs()

    @Query("DELETE FROM absence_limits")
    suspend fun clearAbsenceLimits()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlarms(alarms: List<UserAlarmEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOverrides(overrides: List<BlockOverrideEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDepartmentPrefs(prefs: List<DepartmentPrefEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAbsenceLogs(logs: List<AbsenceLogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAbsenceLimits(limits: List<AbsenceLimitEntity>)

    @Transaction
    suspend fun restoreUserBackup(
        alarms: List<UserAlarmEntity>,
        overrides: List<BlockOverrideEntity>,
        departmentPrefs: List<DepartmentPrefEntity>,
        absenceLogs: List<AbsenceLogEntity>,
        absenceLimits: List<AbsenceLimitEntity>,
    ) {
        clearAlarms()
        clearOverrides()
        clearDepartmentPrefs()
        clearAbsenceLogs()
        clearAbsenceLimits()
        insertAlarms(alarms)
        insertOverrides(overrides)
        insertDepartmentPrefs(departmentPrefs)
        insertAbsenceLogs(absenceLogs)
        insertAbsenceLimits(absenceLimits)
    }
}
