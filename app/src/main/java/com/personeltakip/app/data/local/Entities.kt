package com.personeltakip.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.personeltakip.app.data.model.AuthMethod
import com.personeltakip.app.data.model.EventType
import com.personeltakip.app.data.model.HolidaySource
import com.personeltakip.app.data.model.HolidayType
import com.personeltakip.app.data.model.LeaveType
import com.personeltakip.app.data.model.SyncStatus

@Entity(tableName = "work_schedules")
data class WorkScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val workDaysMask: Int,
    val shiftStartMinutes: Int,
    val shiftEndMinutes: Int,
    val graceMinutes: Int = 10,
    val breakTrackingEnabled: Boolean = false,
    val defaultBreakMinutes: Int = 0,
    val isDefault: Boolean = false,
    val isFlexibleShift: Boolean = false,
    val targetDailyMinutes: Int = 480,
    val fixedBreakMinutes: Int = 0,
    val autoCloseMinutes: Int = 0,
    val updatedAtEpoch: Long = 0L,
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "employees",
    indices = [
        Index(value = ["tcLast4"]),
        Index(value = ["nfcTagId"], unique = true),
        Index(value = ["qrCode"], unique = true)
    ]
)
data class EmployeeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tcLast4: String,
    val pinHash: String,
    val fullName: String,
    val department: String,
    val shiftId: Long,
    val photoPath: String? = null,
    val nfcTagId: String? = null,
    val qrCode: String? = null,
    val isActive: Boolean = true,
    val createdAtEpoch: Long,
    val annualLeaveAllowanceDays: Int = 14,
    val customRestDay: Int = 0,
    val assignmentEndDate: String? = null,
    val updatedAtEpoch: Long = 0L,
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "attendance_logs",
    indices = [
        Index(value = ["logUuid"], unique = true),
        Index(value = ["employeeId", "timestampEpoch"]),
        Index(value = ["syncStatus"])
    ]
)
data class AttendanceLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val logUuid: String,
    val employeeId: Long,
    val eventType: EventType,
    val timestampEpoch: Long,
    val authMethod: AuthMethod,
    val photoPath: String? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val report1hSent: Boolean = false,
    val isManualOverride: Boolean = false,
    val notes: String? = null,
    val gateLabel: String = "",
    val isAutoClosed: Boolean = false,
    val autoCloseApproved: Boolean = false
)

@Entity(
    tableName = "holiday_entries",
    indices = [Index(value = ["holidayDate"], unique = true)]
)
data class HolidayEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val holidayDate: String,
    val holidayType: HolidayType,
    val label: String,
    val isHalfDay: Boolean = false,
    val source: HolidaySource = HolidaySource.MANUAL_BULK,
    val isSample: Boolean = false,
    val halfDayEndMinutes: Int = 780,
    val updatedAtEpoch: Long = 0L,
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "leave_entries",
    indices = [
        Index(value = ["leaveUuid"], unique = true),
        Index(value = ["employeeId", "startDate"])
    ]
)
data class LeaveEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val leaveUuid: String,
    val employeeId: Long,
    val leaveType: LeaveType,
    val startDate: String,
    val endDate: String,
    val startMinutes: Int = 0,
    val endMinutes: Int = 0,
    val note: String = "",
    val createdByRole: String = "HR",
    val updatedAtEpoch: Long = 0L,
    val isDeleted: Boolean = false
)

@Entity(tableName = "role_credentials")
data class RoleCredentialEntity(
    @PrimaryKey val role: String,
    val pinHash: String,
    val updatedAtEpoch: Long
)

@Entity(tableName = "app_settings")
data class AppSettingEntity(
    @PrimaryKey val key: String,
    val value: String
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val actorRole: String,
    val targetTable: String,
    val targetId: String,
    val action: String,
    val beforeSummary: String?,
    val afterSummary: String?,
    val createdAtEpoch: Long
)
