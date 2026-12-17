package com.personeltakip.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.personeltakip.app.data.model.HolidaySource
import com.personeltakip.app.data.model.HolidayType
import java.util.concurrent.Executors

@Database(
    entities = [
        WorkScheduleEntity::class,
        EmployeeEntity::class,
        AttendanceLogEntity::class,
        HolidayEntryEntity::class,
        LeaveEntryEntity::class,
        RoleCredentialEntity::class,
        AppSettingEntity::class,
        AuditLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AttendanceDatabase : RoomDatabase() {
    abstract fun employeeDao(): EmployeeDao
    abstract fun attendanceLogDao(): AttendanceLogDao
    abstract fun workScheduleDao(): WorkScheduleDao
    abstract fun holidayDao(): HolidayDao
    abstract fun leaveDao(): LeaveDao
    abstract fun roleCredentialDao(): RoleCredentialDao
    abstract fun appSettingDao(): AppSettingDao
    abstract fun auditLogDao(): AuditLogDao

    fun forceWalCheckpoint() {
        runCatching {
            openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").close()
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: AttendanceDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE work_schedules ADD COLUMN isFlexibleShift INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE work_schedules ADD COLUMN targetDailyMinutes INTEGER NOT NULL DEFAULT 480")
                db.execSQL("ALTER TABLE work_schedules ADD COLUMN fixedBreakMinutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE work_schedules ADD COLUMN autoCloseMinutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE work_schedules ADD COLUMN updatedAtEpoch INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE work_schedules ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE employees ADD COLUMN annualLeaveAllowanceDays INTEGER NOT NULL DEFAULT 14")
                db.execSQL("ALTER TABLE employees ADD COLUMN customRestDay INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE employees ADD COLUMN assignmentEndDate TEXT")
                db.execSQL("ALTER TABLE employees ADD COLUMN updatedAtEpoch INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE employees ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")

                // v0.6.0'da shiftId=0L olarak kaydedilmiş personelleri varsayılan vardiyaya onar
                db.execSQL(
                    """
                    UPDATE employees
                    SET shiftId = COALESCE((SELECT id FROM work_schedules WHERE isDefault = 1 LIMIT 1), 1)
                    WHERE shiftId <= 0
                    """.trimIndent()
                )

                db.execSQL("ALTER TABLE attendance_logs ADD COLUMN gateLabel TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE attendance_logs ADD COLUMN isAutoClosed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE attendance_logs ADD COLUMN autoCloseApproved INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE holiday_entries ADD COLUMN halfDayEndMinutes INTEGER NOT NULL DEFAULT 780")
                db.execSQL("ALTER TABLE holiday_entries ADD COLUMN updatedAtEpoch INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE holiday_entries ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `leave_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `leaveUuid` TEXT NOT NULL,
                        `employeeId` INTEGER NOT NULL,
                        `leaveType` TEXT NOT NULL,
                        `startDate` TEXT NOT NULL,
                        `endDate` TEXT NOT NULL,
                        `startMinutes` INTEGER NOT NULL DEFAULT 0,
                        `endMinutes` INTEGER NOT NULL DEFAULT 0,
                        `note` TEXT NOT NULL DEFAULT '',
                        `createdByRole` TEXT NOT NULL DEFAULT 'HR',
                        `updatedAtEpoch` INTEGER NOT NULL DEFAULT 0,
                        `isDeleted` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_leave_entries_leaveUuid` ON `leave_entries` (`leaveUuid`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_leave_entries_employeeId_startDate` ON `leave_entries` (`employeeId`, `startDate`)")
            }
        }

        fun getInstance(context: Context): AttendanceDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AttendanceDatabase::class.java,
                    "personel_takip.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            Executors.newSingleThreadExecutor().execute {
                                db.execSQL(
                                    """
                                    INSERT OR IGNORE INTO work_schedules
                                    (name, workDaysMask, shiftStartMinutes, shiftEndMinutes, graceMinutes, breakTrackingEnabled, defaultBreakMinutes, isDefault, isFlexibleShift, targetDailyMinutes, fixedBreakMinutes, autoCloseMinutes, updatedAtEpoch, isDeleted)
                                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0, 480, 0, 0, 0, 0)
                                    """.trimIndent(),
                                    arrayOf("Standart Mesai", 31, 480, 1020, 10, 1, 0, 1)
                                )
                                val fallbackSamples = listOf(
                                    Triple("2026-01-01", HolidayType.OFFICIAL.name, "Yılbaşı"),
                                    Triple("2026-04-23", HolidayType.OFFICIAL.name, "Ulusal Egemenlik ve Çocuk Bayramı"),
                                    Triple("2026-05-01", HolidayType.OFFICIAL.name, "Emek ve Dayanışma Günü"),
                                    Triple("2026-05-19", HolidayType.OFFICIAL.name, "Atatürk'ü Anma, Gençlik ve Spor Bayramı"),
                                    Triple("2026-07-15", HolidayType.OFFICIAL.name, "Demokrasi ve Millî Birlik Günü"),
                                    Triple("2026-08-30", HolidayType.OFFICIAL.name, "Zafer Bayramı"),
                                    Triple("2026-10-29", HolidayType.OFFICIAL.name, "Cumhuriyet Bayramı")
                                )
                                fallbackSamples.forEach { (date, type, label) ->
                                    db.execSQL(
                                        """
                                        INSERT OR IGNORE INTO holiday_entries
                                        (holidayDate, holidayType, label, isHalfDay, source, isSample, halfDayEndMinutes, updatedAtEpoch, isDeleted)
                                        VALUES (?, ?, ?, 0, ?, 1, 780, 0, 0)
                                        """.trimIndent(),
                                        arrayOf(date, type, label, HolidaySource.BUNDLED_FALLBACK.name)
                                    )
                                }
                            }
                        }
                    }).build().also { INSTANCE = it }
            }
        }
    }
}
