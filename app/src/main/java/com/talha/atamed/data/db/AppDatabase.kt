package com.talha.atamed.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        OfficialSlotEntity::class,
        OfficialExamEntity::class,
        OfficialCommitteeEntity::class,
        ScheduleConflictEntity::class,
        ScheduleMetaEntity::class,
        UserAlarmEntity::class,
        BlockOverrideEntity::class,
        DepartmentPrefEntity::class,
        AbsenceLogEntity::class,
        AbsenceLimitEntity::class,
        AppliedPatchEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun officialScheduleDao(): OfficialScheduleDao
    abstract fun userStateDao(): UserStateDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "atamed.db",
                ).build().also { instance = it }
            }
    }
}
