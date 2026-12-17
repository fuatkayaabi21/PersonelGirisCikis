package com.personeltakip.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EmployeeDao {
    @Query("SELECT * FROM employees WHERE id = :id AND isActive = 1 AND isDeleted = 0 LIMIT 1")
    suspend fun findActiveById(id: Long): EmployeeEntity?

    @Query("SELECT * FROM employees WHERE id = :id AND isDeleted = 0 LIMIT 1")
    suspend fun findById(id: Long): EmployeeEntity?

    @Query("SELECT * FROM employees WHERE isActive = 1 AND isDeleted = 0 AND tcLast4 = :tcLast4")
    suspend fun findActiveByTcLast4(tcLast4: String): List<EmployeeEntity>

    @Query("SELECT * FROM employees WHERE isActive = 1 AND isDeleted = 0 AND nfcTagId = :tagId LIMIT 1")
    suspend fun findActiveByNfcTag(tagId: String): EmployeeEntity?

    @Query("SELECT * FROM employees WHERE isDeleted = 0 AND nfcTagId = :tagId LIMIT 1")
    suspend fun findAnyByNfcTag(tagId: String): EmployeeEntity?

    @Query("SELECT * FROM employees WHERE isActive = 1 AND isDeleted = 0 AND qrCode = :code LIMIT 1")
    suspend fun findActiveByQrCode(code: String): EmployeeEntity?

    @Query("SELECT * FROM employees WHERE isDeleted = 0 AND qrCode = :code LIMIT 1")
    suspend fun findAnyByQrCode(code: String): EmployeeEntity?

    @Query("SELECT * FROM employees WHERE isDeleted = 0 ORDER BY isActive DESC, fullName ASC")
    fun observeAll(): Flow<List<EmployeeEntity>>

    @Query("SELECT * FROM employees WHERE isDeleted = 0 ORDER BY isActive DESC, fullName ASC")
    suspend fun getAllList(): List<EmployeeEntity>

    @Query("SELECT * FROM employees ORDER BY id ASC")
    suspend fun getAllIncludingDeleted(): List<EmployeeEntity>

    @Query("SELECT COUNT(*) FROM employees WHERE isDeleted = 0 AND isActive = 1 AND shiftId = :shiftId")
    suspend fun countActiveByShiftId(shiftId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(employee: EmployeeEntity): Long

    @Update
    suspend fun update(employee: EmployeeEntity)

    @Transaction
    suspend fun transferNfcTag(targetEmployeeId: Long, uidHex: String, nowEpoch: Long): Boolean {
        val cleanUid = uidHex.trim().uppercase()
        if (cleanUid.isEmpty()) return false
        val previousHolder = findAnyByNfcTag(cleanUid)
        if (previousHolder != null && previousHolder.id != targetEmployeeId) {
            update(previousHolder.copy(nfcTagId = null, updatedAtEpoch = nowEpoch))
        }
        val target = findById(targetEmployeeId) ?: return false
        update(target.copy(nfcTagId = cleanUid, updatedAtEpoch = nowEpoch))
        return true
    }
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

    @Query(
        """
        SELECT * FROM attendance_logs
        WHERE employeeId = :employeeId AND timestampEpoch >= :sinceEpoch
        ORDER BY timestampEpoch DESC
        LIMIT 1
        """
    )
    suspend fun getLastLogForEmployeeSince(employeeId: Long, sinceEpoch: Long): AttendanceLogEntity?

    @Query("SELECT * FROM attendance_logs ORDER BY timestampEpoch DESC LIMIT 300")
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

    @Query(
        """
        SELECT * FROM attendance_logs
        WHERE timestampEpoch BETWEEN :startEpoch AND :endEpoch
        ORDER BY timestampEpoch ASC
        """
    )
    suspend fun getAllLogsBetween(startEpoch: Long, endEpoch: Long): List<AttendanceLogEntity>

    @Query("SELECT * FROM attendance_logs ORDER BY timestampEpoch DESC LIMIT 2000")
    suspend fun getAllLogsForBackup(): List<AttendanceLogEntity>

    @Query("SELECT * FROM attendance_logs WHERE syncStatus = 'PENDING' ORDER BY timestampEpoch ASC")
    suspend fun getPendingSyncLogs(): List<AttendanceLogEntity>

    @Query("SELECT * FROM attendance_logs WHERE logUuid = :uuid LIMIT 1")
    suspend fun findByUuid(uuid: String): AttendanceLogEntity?

    @Query("SELECT * FROM attendance_logs WHERE photoPath IS NOT NULL AND timestampEpoch < :cutoffEpoch")
    suspend fun getLogsWithProofBefore(cutoffEpoch: Long): List<AttendanceLogEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreDuplicate(log: AttendanceLogEntity): Long

    @Update
    suspend fun update(log: AttendanceLogEntity)
}

@Dao
interface WorkScheduleDao {
    @Query("SELECT * FROM work_schedules WHERE isDeleted = 0 ORDER BY isDefault DESC, id ASC")
    fun observeAll(): Flow<List<WorkScheduleEntity>>

    @Query("SELECT * FROM work_schedules WHERE isDeleted = 0 ORDER BY isDefault DESC, id ASC")
    suspend fun getAllList(): List<WorkScheduleEntity>

    @Query("SELECT * FROM work_schedules WHERE id = :id AND isDeleted = 0 LIMIT 1")
    suspend fun getById(id: Long): WorkScheduleEntity?

    @Query("SELECT * FROM work_schedules WHERE isDefault = 1 AND isDeleted = 0 LIMIT 1")
    suspend fun getDefault(): WorkScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(schedule: WorkScheduleEntity): Long

    @Update
    suspend fun update(schedule: WorkScheduleEntity)
}

@Dao
interface HolidayDao {
    @Query("SELECT * FROM holiday_entries WHERE isDeleted = 0 ORDER BY holidayDate ASC")
    fun observeAll(): Flow<List<HolidayEntryEntity>>

    @Query("SELECT * FROM holiday_entries WHERE isDeleted = 0 ORDER BY holidayDate ASC")
    suspend fun getAllList(): List<HolidayEntryEntity>

    @Query("SELECT * FROM holiday_entries WHERE holidayDate = :isoDate AND isDeleted = 0 LIMIT 1")
    suspend fun findByDate(isoDate: String): HolidayEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(holidays: List<HolidayEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreAll(holidays: List<HolidayEntryEntity>)

    @Query("DELETE FROM holiday_entries WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface LeaveDao {
    @Query("SELECT * FROM leave_entries WHERE isDeleted = 0 ORDER BY startDate DESC, id DESC")
    fun observeAll(): Flow<List<LeaveEntryEntity>>

    @Query("SELECT * FROM leave_entries WHERE isDeleted = 0 ORDER BY startDate DESC, id DESC")
    suspend fun getAllList(): List<LeaveEntryEntity>

    @Query("SELECT * FROM leave_entries WHERE employeeId = :employeeId AND isDeleted = 0 ORDER BY startDate ASC")
    suspend fun getForEmployee(employeeId: Long): List<LeaveEntryEntity>

    @Query("SELECT * FROM leave_entries WHERE leaveUuid = :uuid LIMIT 1")
    suspend fun findByUuid(uuid: String): LeaveEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: LeaveEntryEntity): Long

    @Update
    suspend fun update(entry: LeaveEntryEntity)

    @Query("UPDATE leave_entries SET isDeleted = 1, updatedAtEpoch = :nowEpoch WHERE id = :id")
    suspend fun softDeleteById(id: Long, nowEpoch: Long)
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

    @Query("SELECT * FROM app_settings")
    suspend fun getAll(): List<AppSettingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(setting: AppSettingEntity)
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY createdAtEpoch DESC LIMIT 300")
    fun observeAll(): Flow<List<AuditLogEntity>>

    @Insert
    suspend fun insert(entry: AuditLogEntity): Long
}
