package com.personeltakip.app.domain

import com.personeltakip.app.data.local.AttendanceLogEntity
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.local.HolidayEntryEntity
import com.personeltakip.app.data.local.LeaveEntryEntity
import com.personeltakip.app.data.local.WorkScheduleEntity
import com.personeltakip.app.data.model.DailyMatrixCode
import com.personeltakip.app.data.model.EventType
import com.personeltakip.app.data.model.LeaveType
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

data class MonthlyEmployeeMetrics(
    val employeeId: Long,
    val presentDaysCount: Int,
    val missingCheckoutCount: Int,
    val autoClosedCount: Int,
    val lateArrivalCount: Int,
    val lateArrivalRatePercent: Double,
    val averageCheckInMinutes: Int?,
    val averageEarlyCheckOutMinutes: Int?,
    val earlyCheckOutCount: Int,
    val averageWorkMinutes: Int?,
    val totalNetWorkMinutes: Int,
    val weeklyOvertimeMinutes: Int,
    val holidayWorkMinutes: Int,
    val annualLeaveDaysUsed: Int,
    val medicalReportDays: Int,
    val otherLeaveDays: Int,
    val remainingAnnualLeaveDays: Int,
    val expectedWorkDays: Int,
    val absentDaysCount: Int
)

object MonthlyReportCalculator {

    private const val MAX_SHIFT_SPAN_MS = 16L * 60 * 60 * 1000
    private const val WEEKLY_OVERTIME_THRESHOLD_MINUTES = 45 * 60

    fun isWorkDayForEmployee(
        date: LocalDate,
        schedule: WorkScheduleEntity,
        employee: EmployeeEntity?,
        customRestDayEnabled: Boolean
    ): Boolean {
        val dowValue = date.dayOfWeek.value // 1=Mon .. 7=Sun
        if (customRestDayEnabled && employee != null && employee.customRestDay in 1..7) {
            return dowValue != employee.customRestDay
        }
        val bit = 1 shl (dowValue - 1)
        return (schedule.workDaysMask and bit) != 0
    }

    fun calculate(
        employeeId: Long,
        logs: List<AttendanceLogEntity>,
        schedule: WorkScheduleEntity,
        holidayDates: Set<LocalDate>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        targetYearMonth: YearMonth? = null,
        employee: EmployeeEntity? = null,
        holidayEntries: List<HolidayEntryEntity> = emptyList(),
        leaves: List<LeaveEntryEntity> = emptyList(),
        fixedBreakFeatureEnabled: Boolean = false,
        flexibleShiftFeatureEnabled: Boolean = false,
        customRestDayEnabled: Boolean = false,
        assignmentEndDateEnabled: Boolean = false
    ): MonthlyEmployeeMetrics {
        val sortedLogs = logs.sortedBy { it.timestampEpoch }
        val isOvernightShift = schedule.shiftEndMinutes < schedule.shiftStartMinutes
        val isFlexible = flexibleShiftFeatureEnabled && schedule.isFlexibleShift

        val holidaysByDate: Map<LocalDate, HolidayEntryEntity> = holidayEntries.associateByNotNull {
            runCatching { LocalDate.parse(it.holidayDate) }.getOrNull()
        }
        val effectiveHolidayDates: Set<LocalDate> = holidayDates + holidaysByDate.keys

        val activeLeaves = leaves.filter { !it.isDeleted && it.employeeId == employeeId }
        val assignmentEnd: LocalDate? = if (assignmentEndDateEnabled && !employee?.assignmentEndDate.isNullOrBlank()) {
            runCatching { LocalDate.parse(employee!!.assignmentEndDate!!.trim()) }.getOrNull()
        } else {
            null
        }

        val checkInMinutesList = mutableListOf<Int>()
        val earlyCheckOutMinutesList = mutableListOf<Int>()
        val completedWorkMinutesList = mutableListOf<Int>()
        val dailyNetMinutesByDate = mutableMapOf<LocalDate, Int>()

        var presentDaysCount = 0
        var missingCheckoutCount = 0
        var autoClosedCount = 0
        var lateArrivalCount = 0
        var totalNetWorkMinutes = 0
        var holidayWorkMinutes = 0

        val usedOutUuids = mutableSetOf<String>()
        val processedDays = mutableSetOf<LocalDate>()

        for (i in sortedLogs.indices) {
            val current = sortedLogs[i]
            if (current.eventType != EventType.IN) continue

            val inZdt = Instant.ofEpochMilli(current.timestampEpoch).atZone(zoneId)
            val inDate = inZdt.toLocalDate()
            if (targetYearMonth != null && YearMonth.from(inDate) != targetYearMonth) continue
            if (assignmentEnd != null && inDate.isAfter(assignmentEnd)) continue

            val holidayEntry = holidaysByDate[inDate]
            val isFullHoliday = effectiveHolidayDates.contains(inDate) && (holidayEntry == null || !holidayEntry.isHalfDay)
            val isHalfDayHoliday = holidayEntry?.isHalfDay == true
            val isRestDay = !isWorkDayForEmployee(inDate, schedule, employee, customRestDayEnabled)

            val matchedOut = sortedLogs.drop(i + 1).firstOrNull { candidate ->
                candidate.eventType == EventType.OUT &&
                    candidate.logUuid !in usedOutUuids &&
                    (candidate.timestampEpoch - current.timestampEpoch) in 0..MAX_SHIFT_SPAN_MS
            }

            if (isFullHoliday || isRestDay) {
                if (matchedOut != null) {
                    usedOutUuids.add(matchedOut.logUuid)
                    val rawSpan = ((matchedOut.timestampEpoch - current.timestampEpoch) / 60_000L).toInt().coerceAtLeast(0)
                    holidayWorkMinutes += rawSpan
                }
                continue
            }

            if (!processedDays.add(inDate)) continue

            presentDaysCount++
            val inMinutes = inZdt.hour * 60 + inZdt.minute
            checkInMinutesList.add(inMinutes)

            val hourlyExcuse = activeLeaves.firstOrNull { lv ->
                lv.leaveType == LeaveType.HOURLY_EXCUSE && isDateInLeave(inDate, lv)
            }

            if (!isFlexible) {
                val effectiveShiftStart = if (hourlyExcuse != null && hourlyExcuse.startMinutes <= schedule.shiftStartMinutes + schedule.graceMinutes) {
                    maxOf(schedule.shiftStartMinutes, hourlyExcuse.endMinutes)
                } else {
                    schedule.shiftStartMinutes
                }
                if (inMinutes > effectiveShiftStart + schedule.graceMinutes) {
                    lateArrivalCount++
                }
            }

            if (matchedOut != null) {
                usedOutUuids.add(matchedOut.logUuid)
                if (matchedOut.isAutoClosed) {
                    autoClosedCount++
                }

                val outZdt = Instant.ofEpochMilli(matchedOut.timestampEpoch).atZone(zoneId)
                val outMinutes = outZdt.hour * 60 + outZdt.minute

                val normalizedOutMinutes = if (outZdt.toLocalDate() > inDate) {
                    outMinutes + 1440
                } else {
                    outMinutes
                }

                val baseShiftEnd = when {
                    isHalfDayHoliday -> holidayEntry?.halfDayEndMinutes ?: 780
                    isOvernightShift -> schedule.shiftEndMinutes + 1440
                    else -> schedule.shiftEndMinutes
                }

                val effectiveShiftEnd = if (hourlyExcuse != null && hourlyExcuse.endMinutes >= baseShiftEnd) {
                    minOf(baseShiftEnd, hourlyExcuse.startMinutes)
                } else {
                    baseShiftEnd
                }

                if (!isFlexible && normalizedOutMinutes < effectiveShiftEnd) {
                    earlyCheckOutMinutesList.add(normalizedOutMinutes)
                }

                val sessionLogs = sortedLogs.filter {
                    it.timestampEpoch in current.timestampEpoch..matchedOut.timestampEpoch
                }
                val rawSpanMinutes = ((matchedOut.timestampEpoch - current.timestampEpoch) / 60_000L).toInt().coerceAtLeast(0)

                val manualBreakMinutes = if (schedule.breakTrackingEnabled) {
                    calculateBreakMinutes(sessionLogs)
                } else {
                    0
                }

                val appliedBreakMinutes = when {
                    manualBreakMinutes > 0 -> manualBreakMinutes
                    fixedBreakFeatureEnabled && schedule.fixedBreakMinutes > 0 && rawSpanMinutes > 270 && hourlyExcuse == null ->
                        schedule.fixedBreakMinutes
                    else -> 0
                }

                val netWork = (rawSpanMinutes - appliedBreakMinutes).coerceAtLeast(0)
                completedWorkMinutesList.add(netWork)
                totalNetWorkMinutes += netWork
                dailyNetMinutesByDate[inDate] = (dailyNetMinutesByDate[inDate] ?: 0) + netWork

                if (isHalfDayHoliday && normalizedOutMinutes > effectiveShiftEnd) {
                    holidayWorkMinutes += (normalizedOutMinutes - effectiveShiftEnd).coerceAtLeast(0)
                }
            } else {
                missingCheckoutCount++
            }
        }

        // Haftalık 45 saat (2700 dk) aşımı hesabı (ISO Pazartesi–Pazar haftası bazında)
        var weeklyOvertimeMinutes = 0
        val weekGroups = dailyNetMinutesByDate.entries.groupBy { (date, _) ->
            date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        }
        weekGroups.forEach { (_, entries) ->
            val weekTotal = entries.sumOf { it.value }
            if (weekTotal > WEEKLY_OVERTIME_THRESHOLD_MINUTES) {
                weeklyOvertimeMinutes += (weekTotal - WEEKLY_OVERTIME_THRESHOLD_MINUTES)
            }
        }

        // Dönem içi izin & devamsızlık günleri (günlük öncelik hiyerarşisiyle)
        var annualLeaveDaysUsed = 0
        var medicalReportDays = 0
        var otherLeaveDays = 0
        var expectedWorkDays = 0
        var absentDaysCount = 0

        if (targetYearMonth != null) {
            for (day in 1..targetYearMonth.lengthOfMonth()) {
                val d = targetYearMonth.atDay(day)
                if (assignmentEnd != null && d.isAfter(assignmentEnd)) continue
                val hEntry = holidaysByDate[d]
                val isFullHol = effectiveHolidayDates.contains(d) && (hEntry == null || !hEntry.isHalfDay)
                val isRest = !isWorkDayForEmployee(d, schedule, employee, customRestDayEnabled)
                if (isFullHol || isRest) continue

                expectedWorkDays++
                if (processedDays.contains(d)) continue

                val dayLeave = resolveDominantLeaveForDate(d, activeLeaves)
                when (dayLeave?.leaveType) {
                    LeaveType.MEDICAL_REPORT -> medicalReportDays++
                    LeaveType.ANNUAL -> annualLeaveDaysUsed++
                    LeaveType.UNPAID, LeaveType.ADMINISTRATIVE -> otherLeaveDays++
                    else -> {
                        if (!d.isAfter(LocalDate.now(zoneId))) {
                            absentDaysCount++
                        }
                    }
                }
            }
        }

        // Yıllık izin bakiyesi (tüm yıl boyunca kullanılan yıllık izinler üzerinden)
        val referenceYear = targetYearMonth?.year ?: LocalDate.now(zoneId).year
        var yearlyAnnualUsedTotal = 0
        val yearStart = LocalDate.of(referenceYear, 1, 1)
        val yearEnd = LocalDate.of(referenceYear, 12, 31)
        var cursor = yearStart
        while (!cursor.isAfter(yearEnd)) {
            val hEntry = holidaysByDate[cursor]
            val isFullHol = effectiveHolidayDates.contains(cursor) && (hEntry == null || !hEntry.isHalfDay)
            val isRest = !isWorkDayForEmployee(cursor, schedule, employee, customRestDayEnabled)
            if (!isFullHol && !isRest) {
                val dom = resolveDominantLeaveForDate(cursor, activeLeaves)
                if (dom?.leaveType == LeaveType.ANNUAL) {
                    yearlyAnnualUsedTotal++
                }
            }
            cursor = cursor.plusDays(1)
        }
        val allowance = employee?.annualLeaveAllowanceDays ?: 14
        val remainingAnnual = (allowance - yearlyAnnualUsedTotal).coerceAtLeast(0)

        val lateRate = if (presentDaysCount > 0) {
            (lateArrivalCount.toDouble() / presentDaysCount.toDouble()) * 100.0
        } else {
            0.0
        }

        return MonthlyEmployeeMetrics(
            employeeId = employeeId,
            presentDaysCount = presentDaysCount,
            missingCheckoutCount = missingCheckoutCount,
            autoClosedCount = autoClosedCount,
            lateArrivalCount = lateArrivalCount,
            lateArrivalRatePercent = lateRate,
            averageCheckInMinutes = checkInMinutesList.averageOrNull(),
            averageEarlyCheckOutMinutes = earlyCheckOutMinutesList.averageOrNull(),
            earlyCheckOutCount = earlyCheckOutMinutesList.size,
            averageWorkMinutes = completedWorkMinutesList.averageOrNull(),
            totalNetWorkMinutes = totalNetWorkMinutes,
            weeklyOvertimeMinutes = weeklyOvertimeMinutes,
            holidayWorkMinutes = holidayWorkMinutes,
            annualLeaveDaysUsed = annualLeaveDaysUsed,
            medicalReportDays = medicalReportDays,
            otherLeaveDays = otherLeaveDays,
            remainingAnnualLeaveDays = remainingAnnual,
            expectedWorkDays = expectedWorkDays,
            absentDaysCount = absentDaysCount
        )
    }

    fun buildMonthlyMatrix(
        employee: EmployeeEntity,
        logs: List<AttendanceLogEntity>,
        schedule: WorkScheduleEntity,
        holidayEntries: List<HolidayEntryEntity>,
        leaves: List<LeaveEntryEntity>,
        yearMonth: YearMonth,
        zoneId: ZoneId = ZoneId.systemDefault(),
        customRestDayEnabled: Boolean = false,
        assignmentEndDateEnabled: Boolean = false
    ): List<DailyMatrixCode> {
        val holidaysByDate = holidayEntries.associateByNotNull {
            runCatching { LocalDate.parse(it.holidayDate) }.getOrNull()
        }
        val activeLeaves = leaves.filter { !it.isDeleted && it.employeeId == employee.id }
        val assignmentEnd = if (assignmentEndDateEnabled && !employee.assignmentEndDate.isNullOrBlank()) {
            runCatching { LocalDate.parse(employee.assignmentEndDate.trim()) }.getOrNull()
        } else {
            null
        }

        val sortedLogs = logs.sortedBy { it.timestampEpoch }
        val workMinutesByDay = mutableMapOf<LocalDate, Int>()
        val usedOut = mutableSetOf<String>()

        for (i in sortedLogs.indices) {
            val cur = sortedLogs[i]
            if (cur.eventType != EventType.IN) continue
            val inDate = Instant.ofEpochMilli(cur.timestampEpoch).atZone(zoneId).toLocalDate()
            if (YearMonth.from(inDate) != yearMonth) continue
            val out = sortedLogs.drop(i + 1).firstOrNull {
                it.eventType == EventType.OUT &&
                    it.logUuid !in usedOut &&
                    (it.timestampEpoch - cur.timestampEpoch) in 0..MAX_SHIFT_SPAN_MS
            }
            val mins = if (out != null) {
                usedOut.add(out.logUuid)
                ((out.timestampEpoch - cur.timestampEpoch) / 60_000L).toInt().coerceAtLeast(1)
            } else {
                1
            }
            workMinutesByDay[inDate] = (workMinutesByDay[inDate] ?: 0) + mins
        }

        val today = LocalDate.now(zoneId)
        val expectedDaily = if (schedule.isFlexibleShift) {
            schedule.targetDailyMinutes
        } else {
            val raw = schedule.shiftEndMinutes - schedule.shiftStartMinutes
            if (raw <= 0) raw + 1440 else raw
        }

        return (1..yearMonth.lengthOfMonth()).map { day ->
            val date = yearMonth.atDay(day)
            if (assignmentEnd != null && date.isAfter(assignmentEnd)) {
                return@map DailyMatrixCode.OFF_ASSIGNMENT
            }
            val hol = holidaysByDate[date]
            val isFullHol = hol != null && !hol.isHalfDay
            val isRest = !isWorkDayForEmployee(date, schedule, employee, customRestDayEnabled)
            val workedMins = workMinutesByDay[date] ?: 0

            if (workedMins > 0) {
                if (isFullHol || isRest || workedMins > expectedDaily + 60) {
                    DailyMatrixCode.OVERTIME
                } else {
                    DailyMatrixCode.PRESENT
                }
            } else if (isFullHol) {
                DailyMatrixCode.HOLIDAY
            } else if (isRest) {
                DailyMatrixCode.REST_DAY
            } else {
                val domLeave = resolveDominantLeaveForDate(date, activeLeaves)
                when (domLeave?.leaveType) {
                    LeaveType.MEDICAL_REPORT -> DailyMatrixCode.REPORT
                    LeaveType.ANNUAL, LeaveType.UNPAID, LeaveType.ADMINISTRATIVE -> DailyMatrixCode.LEAVE
                    else -> if (date.isAfter(today)) DailyMatrixCode.OFF_ASSIGNMENT else DailyMatrixCode.ABSENT
                }
            }
        }
    }

    private fun resolveDominantLeaveForDate(date: LocalDate, leaves: List<LeaveEntryEntity>): LeaveEntryEntity? {
        val matching = leaves.filter { it.leaveType != LeaveType.HOURLY_EXCUSE && isDateInLeave(date, it) }
        if (matching.isEmpty()) return null
        return matching.minByOrNull {
            when (it.leaveType) {
                LeaveType.MEDICAL_REPORT -> 1
                LeaveType.ANNUAL -> 2
                LeaveType.ADMINISTRATIVE -> 3
                LeaveType.UNPAID -> 4
                LeaveType.HOURLY_EXCUSE -> 5
            }
        }
    }

    private fun isDateInLeave(date: LocalDate, leave: LeaveEntryEntity): Boolean {
        val s = runCatching { LocalDate.parse(leave.startDate) }.getOrNull() ?: return false
        val e = runCatching { LocalDate.parse(leave.endDate) }.getOrNull() ?: s
        return !date.isBefore(s) && !date.isAfter(e)
    }

    private fun calculateBreakMinutes(sessionLogs: List<AttendanceLogEntity>): Int {
        var breakStartEpoch: Long? = null
        var totalBreakMs = 0L

        for (log in sessionLogs) {
            when (log.eventType) {
                EventType.BREAK_START -> breakStartEpoch = log.timestampEpoch
                EventType.BREAK_END -> {
                    val start = breakStartEpoch
                    if (start != null && log.timestampEpoch >= start) {
                        totalBreakMs += (log.timestampEpoch - start)
                        breakStartEpoch = null
                    }
                }
                else -> Unit
            }
        }
        return (totalBreakMs / 60_000L).toInt().coerceAtLeast(0)
    }

    private inline fun <T, K> Iterable<T>.associateByNotNull(keySelector: (T) -> K?): Map<K, T> {
        val map = LinkedHashMap<K, T>()
        for (item in this) {
            val k = keySelector(item)
            if (k != null) map[k] = item
        }
        return map
    }

    private fun List<Int>.averageOrNull(): Int? = if (isEmpty()) null else average().roundToInt()

    fun formatMinutesAsTime(minutes: Int?): String {
        if (minutes == null) return "-"
        val h = (minutes / 60) % 24
        val m = minutes % 60
        return "%02d:%02d".format(h, m)
    }

    fun formatDurationHoursMinutes(minutes: Int?): String {
        if (minutes == null) return "-"
        return "${minutes / 60} sa ${minutes % 60} dk"
    }

    fun formatDecimalHours(minutes: Int): String {
        val hours = minutes / 60.0
        return "%.2f".format(hours)
    }
}
