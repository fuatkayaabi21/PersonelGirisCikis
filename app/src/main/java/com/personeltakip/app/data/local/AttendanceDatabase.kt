package com.personeltakip.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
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
        RoleCredentialEntity::class,
        AppSettingEntity::class,
        AuditLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AttendanceDatabase : RoomDatabase() {
    abstract fun employeeDao(): EmployeeDao
    abstract fun attendanceLogDao(): AttendanceLogDao
    abstract fun workScheduleDao(): WorkScheduleDao
    abstract fun holidayDao(): HolidayDao
    abstract fun roleCredentialDao(): RoleCredentialDao
    abstract fun appSettingDao(): AppSettingDao
    abstract fun auditLogDao(): AuditLogDao

    companion object {
        @Volatile
        private var INSTANCE: AttendanceDatabase? = null

        fun getInstance(context: Context): AttendanceDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AttendanceDatabase::class.java,
                    "personel_takip.db"
                ).addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        Executors.newSingleThreadExecutor().execute {
                            // Varsayılan mesai: Pazartesi-Cuma (mask=31), 08:00 (480 dk) - 17:00 (1020 dk), 10 dk tolerans
                            db.execSQL(
                                """
                                INSERT OR IGNORE INTO work_schedules
                                (name, workDaysMask, shiftStartMinutes, shiftEndMinutes, graceMinutes, breakTrackingEnabled, defaultBreakMinutes, isDefault)
                                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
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
                                    (holidayDate, holidayType, label, isHalfDay, source, isSample)
                                    VALUES (?, ?, ?, 0, ?, 1)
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
