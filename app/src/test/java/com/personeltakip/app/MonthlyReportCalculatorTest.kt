package com.personeltakip.app

import com.personeltakip.app.data.local.AttendanceLogEntity
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.local.HolidayEntryEntity
import com.personeltakip.app.data.local.LeaveEntryEntity
import com.personeltakip.app.data.local.WorkScheduleEntity
import com.personeltakip.app.data.model.AuthMethod
import com.personeltakip.app.data.model.DailyMatrixCode
import com.personeltakip.app.data.model.EventType
import com.personeltakip.app.data.model.HolidayType
import com.personeltakip.app.data.model.LeaveType
import com.personeltakip.app.domain.MonthlyReportCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

class MonthlyReportCalculatorTest {

    private val zone = ZoneId.of("Europe/Istanbul")

    private fun epochOf(date: LocalDate, hour: Int, min: Int): Long =
        LocalDateTime.of(date, LocalTime.of(hour, min)).atZone(zone).toInstant().toEpochMilli()

    private val standardSchedule = WorkScheduleEntity(
        id = 1L,
        name = "Standart Mesai",
        workDaysMask = 31, // Pzt-Cum
        shiftStartMinutes = 480, // 08:00
        shiftEndMinutes = 1020,  // 17:00
        graceMinutes = 10,
        breakTrackingEnabled = true,
        isDefault = true
    )

    private val sampleEmp = EmployeeEntity(
        id = 10L,
        tcLast4 = "1234",
        pinHash = "hash",
        fullName = "Ahmet Yılmaz",
        department = "İdare",
        shiftId = 1L,
        createdAtEpoch = 1000L,
        annualLeaveAllowanceDays = 14
    )

    @Test
    fun calculatesWeeklyOvertimeAbove45Hours() {
        val ym = YearMonth.of(2026, 9)
        // 7-11 Eylül 2026 (Pzt-Cum): Günde 10 saat = haftalık 50 saat -> 5 saat (300 dk) fazla mesai
        val logs = (7..11).flatMap { day ->
            val d = LocalDate.of(2026, 9, day)
            listOf(
                AttendanceLogEntity(
                    logUuid = "in-$day",
                    employeeId = 10L,
                    eventType = EventType.IN,
                    timestampEpoch = epochOf(d, 8, 0),
                    authMethod = AuthMethod.TC4_PIN
                ),
                AttendanceLogEntity(
                    logUuid = "out-$day",
                    employeeId = 10L,
                    eventType = EventType.OUT,
                    timestampEpoch = epochOf(d, 18, 0),
                    authMethod = AuthMethod.TC4_PIN
                )
            )
        }

        val metrics = MonthlyReportCalculator.calculate(
            employeeId = 10L,
            logs = logs,
            schedule = standardSchedule,
            holidayDates = emptySet(),
            zoneId = zone,
            targetYearMonth = ym,
            employee = sampleEmp
        )

        assertEquals(5, metrics.presentDaysCount)
        assertEquals(3000, metrics.totalNetWorkMinutes)
        assertEquals(300, metrics.weeklyOvertimeMinutes)
    }

    @Test
    fun hourlyExcusePreventsLateArrivalPenalty() {
        val ym = YearMonth.of(2026, 9)
        val d = LocalDate.of(2026, 9, 14) // Pazartesi
        val logs = listOf(
            AttendanceLogEntity(
                logUuid = "in-exc",
                employeeId = 10L,
                eventType = EventType.IN,
                timestampEpoch = epochOf(d, 10, 0),
                authMethod = AuthMethod.NFC
            ),
            AttendanceLogEntity(
                logUuid = "out-exc",
                employeeId = 10L,
                eventType = EventType.OUT,
                timestampEpoch = epochOf(d, 17, 0),
                authMethod = AuthMethod.NFC
            )
        )
        val leaves = listOf(
            LeaveEntryEntity(
                leaveUuid = "lv-1",
                employeeId = 10L,
                leaveType = LeaveType.HOURLY_EXCUSE,
                startDate = "2026-09-14",
                endDate = "2026-09-14",
                startMinutes = 480, // 08:00
                endMinutes = 600    // 10:00
            )
        )

        val metrics = MonthlyReportCalculator.calculate(
            employeeId = 10L,
            logs = logs,
            schedule = standardSchedule,
            holidayDates = emptySet(),
            zoneId = zone,
            targetYearMonth = ym,
            employee = sampleEmp,
            leaves = leaves
        )

        assertEquals(0, metrics.lateArrivalCount)
    }

    @Test
    fun customRestDayAndLeaveBalanceWorkCorrectly() {
        val ym = YearMonth.of(2026, 9)
        val empTuesdayOff = sampleEmp.copy(customRestDay = 2, annualLeaveAllowanceDays = 14) // Salı tatil
        val leaves = listOf(
            LeaveEntryEntity(
                leaveUuid = "lv-annual",
                employeeId = 10L,
                leaveType = LeaveType.ANNUAL,
                startDate = "2026-09-07", // Pzt
                endDate = "2026-09-09"    // Çar (Salı hafta tatili olduğu için 2 gün düşmeli)
            )
        )

        val metrics = MonthlyReportCalculator.calculate(
            employeeId = 10L,
            logs = emptyList(),
            schedule = standardSchedule,
            holidayDates = emptySet(),
            zoneId = zone,
            targetYearMonth = ym,
            employee = empTuesdayOff,
            leaves = leaves,
            customRestDayEnabled = true
        )

        assertEquals(2, metrics.annualLeaveDaysUsed)
        assertEquals(12, metrics.remainingAnnualLeaveDays)
    }

    @Test
    fun overnightShiftMatchesNextMorningCheckout() {
        val nightSchedule = standardSchedule.copy(
            name = "Gece Vardiyası",
            shiftStartMinutes = 1320, // 22:00
            shiftEndMinutes = 360     // 06:00
        )
        val d1 = LocalDate.of(2026, 9, 10)
        val d2 = LocalDate.of(2026, 9, 11)
        val logs = listOf(
            AttendanceLogEntity(
                logUuid = "n-in",
                employeeId = 10L,
                eventType = EventType.IN,
                timestampEpoch = epochOf(d1, 22, 0),
                authMethod = AuthMethod.QR
            ),
            AttendanceLogEntity(
                logUuid = "n-out",
                employeeId = 10L,
                eventType = EventType.OUT,
                timestampEpoch = epochOf(d2, 6, 0),
                authMethod = AuthMethod.QR
            )
        )

        val metrics = MonthlyReportCalculator.calculate(
            employeeId = 10L,
            logs = logs,
            schedule = nightSchedule,
            holidayDates = emptySet(),
            zoneId = zone,
            targetYearMonth = YearMonth.of(2026, 9)
        )

        assertEquals(1, metrics.presentDaysCount)
        assertEquals(0, metrics.missingCheckoutCount)
        assertEquals(480, metrics.totalNetWorkMinutes)
    }

    @Test
    fun builds31DayMatrixWithHolidaysAndLeaves() {
        val ym = YearMonth.of(2026, 10)
        val holidays = listOf(
            HolidayEntryEntity(
                holidayDate = "2026-10-29",
                holidayType = HolidayType.OFFICIAL,
                label = "Cumhuriyet Bayramı",
                isHalfDay = false
            )
        )
        val leaves = listOf(
            LeaveEntryEntity(
                leaveUuid = "rep-1",
                employeeId = 10L,
                leaveType = LeaveType.MEDICAL_REPORT,
                startDate = "2026-10-05",
                endDate = "2026-10-05"
            )
        )
        val matrix = MonthlyReportCalculator.buildMonthlyMatrix(
            employee = sampleEmp,
            logs = emptyList(),
            schedule = standardSchedule,
            holidayEntries = holidays,
            leaves = leaves,
            yearMonth = ym,
            zoneId = zone
        )

        assertEquals(31, matrix.size)
        assertEquals(DailyMatrixCode.REPORT, matrix[4])   // 5 Ekim -> R
        assertEquals(DailyMatrixCode.HOLIDAY, matrix[28]) // 29 Ekim -> T
    }
}
