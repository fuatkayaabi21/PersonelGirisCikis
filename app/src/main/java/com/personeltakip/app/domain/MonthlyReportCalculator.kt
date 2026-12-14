package com.personeltakip.app.domain

import com.personeltakip.app.data.local.AttendanceLogEntity
import com.personeltakip.app.data.local.WorkScheduleEntity
import com.personeltakip.app.data.model.EventType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

data class MonthlyEmployeeMetrics(
    val employeeId: Long,
    val presentDaysCount: Int,
    val missingCheckoutCount: Int,
    val lateArrivalCount: Int,
    val lateArrivalRatePercent: Double,
    val averageCheckInMinutes: Int?,
    val averageEarlyCheckOutMinutes: Int?,
    val earlyCheckOutCount: Int,
    val averageWorkMinutes: Int?
)

object MonthlyReportCalculator {

    private const val MAX_SHIFT_SPAN_MS = 18L * 60 * 60 * 1000

    fun calculate(
        employeeId: Long,
        logs: List<AttendanceLogEntity>,
        schedule: WorkScheduleEntity,
        holidayDates: Set<LocalDate>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        targetYearMonth: YearMonth? = null
    ): MonthlyEmployeeMetrics {
        val sortedLogs = logs.sortedBy { it.timestampEpoch }
        val isOvernightShift = schedule.shiftEndMinutes < schedule.shiftStartMinutes

        val checkInMinutesList = mutableListOf<Int>()
        val earlyCheckOutMinutesList = mutableListOf<Int>()
        val completedWorkMinutesList = mutableListOf<Int>()

        var presentDaysCount = 0
        var missingCheckoutCount = 0
        var lateArrivalCount = 0

        val usedOutUuids = mutableSetOf<String>()
        val processedDays = mutableSetOf<LocalDate>()

        for (i in sortedLogs.indices) {
            val current = sortedLogs[i]
            if (current.eventType != EventType.IN) continue

            val inZdt = Instant.ofEpochMilli(current.timestampEpoch).atZone(zoneId)
            val inDate = inZdt.toLocalDate()
            if (targetYearMonth != null && YearMonth.from(inDate) != targetYearMonth) continue
            if (holidayDates.contains(inDate) || !processedDays.add(inDate)) continue

            presentDaysCount++
            val inMinutes = inZdt.hour * 60 + inZdt.minute
            checkInMinutesList.add(inMinutes)

            if (inMinutes > schedule.shiftStartMinutes + schedule.graceMinutes) {
                lateArrivalCount++
            }

            val matchedOut = sortedLogs.drop(i + 1).firstOrNull { candidate ->
                candidate.eventType == EventType.OUT &&
                    candidate.logUuid !in usedOutUuids &&
                    (candidate.timestampEpoch - current.timestampEpoch) in 0..MAX_SHIFT_SPAN_MS &&
                    (isOvernightShift || Instant.ofEpochMilli(candidate.timestampEpoch).atZone(zoneId).toLocalDate() == inDate)
            }

            if (matchedOut != null) {
                usedOutUuids.add(matchedOut.logUuid)
                val outZdt = Instant.ofEpochMilli(matchedOut.timestampEpoch).atZone(zoneId)
                val outMinutes = outZdt.hour * 60 + outZdt.minute

                val normalizedOutMinutes = if (isOvernightShift && outZdt.toLocalDate() > inDate) {
                    outMinutes + 1440
                } else {
                    outMinutes
                }
                val normalizedShiftEnd = if (isOvernightShift) {
                    schedule.shiftEndMinutes + 1440
                } else {
                    schedule.shiftEndMinutes
                }

                if (normalizedOutMinutes < normalizedShiftEnd) {
                    earlyCheckOutMinutesList.add(normalizedOutMinutes)
                }

                val sessionLogs = sortedLogs.filter {
                    it.timestampEpoch in current.timestampEpoch..matchedOut.timestampEpoch
                }
                val breakMinutes = if (schedule.breakTrackingEnabled) {
                    calculateBreakMinutes(sessionLogs)
                } else {
                    0
                }

                val rawSpanMinutes = ((matchedOut.timestampEpoch - current.timestampEpoch) / 60_000L).toInt()
                completedWorkMinutesList.add((rawSpanMinutes - breakMinutes).coerceAtLeast(0))
            } else {
                missingCheckoutCount++
            }
        }

        val lateRate = if (presentDaysCount > 0) {
            (lateArrivalCount.toDouble() / presentDaysCount.toDouble()) * 100.0
        } else {
            0.0
        }

        return MonthlyEmployeeMetrics(
            employeeId = employeeId,
            presentDaysCount = presentDaysCount,
            missingCheckoutCount = missingCheckoutCount,
            lateArrivalCount = lateArrivalCount,
            lateArrivalRatePercent = lateRate,
            averageCheckInMinutes = checkInMinutesList.averageOrNull(),
            averageEarlyCheckOutMinutes = earlyCheckOutMinutesList.averageOrNull(),
            earlyCheckOutCount = earlyCheckOutMinutesList.size,
            averageWorkMinutes = completedWorkMinutesList.averageOrNull()
        )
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
}
