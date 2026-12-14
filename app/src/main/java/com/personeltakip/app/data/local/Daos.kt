package com.personeltakip.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EmployeeDao {
    @Query("SELECT * FROM employees WHERE id = :id AND isActive = 1 LIMIT 1")
    suspend fun findActiveById(id: Long): EmployeeEntity?

    @Query("SELECT * FROM employees WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): EmployeeEntity?

    @Query("SELECT * FROM employees WHERE isActive = 1 AND tcLast4 = :tcLast4")
    suspend fun findActiveByTcLast4(tcLast4: String): List<EmployeeEntity>

    @Query("SELECT * FROM employees WHERE isActive = 1 AND nfcTagId = :tagId LIMIT 1")
    suspend fun findActiveByNfcTag(tagId: String): EmployeeEntity?

    @Query("SELECT * FROM employees WHERE isActive = 1 AND qrCode = :code LIMIT 1")
    suspend fun findActiveByQrCode(code: String): EmployeeEntity?

    @Query("SELECT * FROM employees ORDER BY isActive DESC, fullName ASC")
    fun observeAll(): Flow<List<EmployeeEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(employee: EmployeeEntity): Long

    @Update
    suspend fun update(employee: EmployeeEntity)
}

@Dao
interface AttendanceLogDao {
    @Query(
        """
        SELECT * FROM attendance_logs
        WHERE employeeId = :employeeId
        ORDER BY timestampEpoch DESC
        LIMIT 1
        """
    )
    suspend fun getLastLogForEmployee(employeeId: Long): AttendanceLogEntity?

    @Query("SELECT * FROM attendance_logs ORDER BY timestampEpoch DESC LIMIT 200")
    fun observeRecentLogs(): Flow<List<AttendanceLogEntity>>

    @Query(
        """
        SELECT * FROM attendance_logs
        WHERE employeeId = :employeeId AND timestampEpoch BETWEEN :startEpoch AND :endEpoch
        ORDER BY timestampEpoch ASC
        """
    )
    suspend fun getEmployeeLogsBetween(
        employeeId: Long,
        startEpoch: Long,
        endEpoch: Long
    ): List<AttendanceLogEntity>

    @Query("SELECT * FROM attendance_logs WHERE syncStatus = 'PENDING' ORDER BY timestampEpoch ASC")
    suspend fun getPendingSyncLogs(): List<AttendanceLogEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreDuplicate(log: AttendanceLogEntity): Long

    @Update
    suspend fun update(log: AttendanceLogEntity)
}

@Dao
interface WorkScheduleDao {
    @Query("SELECT * FROM work_schedules ORDER BY id ASC")
    fun observeAll(): Flow<List<WorkScheduleEntity>>

    @Query("SELECT * FROM work_schedules WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): WorkScheduleEntity?

    @Query("SELECT * FROM work_schedules WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefault(): WorkScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(schedule: WorkScheduleEntity): Long
}

@Dao
interface HolidayDao {
    @Query("SELECT * FROM holiday_entries ORDER BY holidayDate ASC")
    fun observeAll(): Flow<List<HolidayEntryEntity>>

    @Query("SELECT * FROM holiday_entries WHERE holidayDate = :isoDate LIMIT 1")
    suspend fun findByDate(isoDate: String): HolidayEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(holidays: List<HolidayEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreAll(holidays: List<HolidayEntryEntity>)

    @Query("DELETE FROM holiday_entries WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface RoleCredentialDao {
    @Query("SELECT * FROM role_credentials WHERE role = :role LIMIT 1")
    suspend fun getByRole(role: String): RoleCredentialEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(credential: RoleCredentialEntity)
}

@Dao
interface AppSettingDao {
    @Query("SELECT value FROM app_settings WHERE `key` = :key LIMIT 1")
    suspend fun getValue(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(setting: AppSettingEntity)
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY createdAtEpoch DESC LIMIT 200")
    fun observeAll(): Flow<List<AuditLogEntity>>

    @Insert
    suspend fun insert(entry: AuditLogEntity): Long
}
