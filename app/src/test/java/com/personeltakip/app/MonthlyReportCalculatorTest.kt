package com.personeltakip.app

import com.personeltakip.app.data.local.AttendanceLogEntity
import com.personeltakip.app.data.local.WorkScheduleEntity
import com.personeltakip.app.data.model.AuthMethod
import com.personeltakip.app.data.model.EventType
import com.personeltakip.app.domain.MonthlyReportCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

class MonthlyReportCalculatorTest {

    private val zoneId = ZoneId.of("Europe/Istanbul")

    private fun epochOf(date: LocalDate, time: LocalTime): Long {
        return date.atTime(time).atZone(zoneId).toInstant().toEpochMilli()
    }

    private fun log(
        employeeId: Long,
        event: EventType,
        date: LocalDate,
        time: LocalTime
    ): AttendanceLogEntity {
        return AttendanceLogEntity(
            logUuid = UUID.randomUUID().toString(),
            employeeId = employeeId,
            eventType = event,
            timestampEpoch = epochOf(date, time),
            authMethod = AuthMethod.TC4_PIN
        )
    }

    @Test
    fun calculatesMetricsAndIsolatesMissingCheckout() {
        val schedule = WorkScheduleEntity(
            id = 1L,
            name = "Standart",
            workDaysMask = 31,
            shiftStartMinutes = 8 * 60 + 30,
            shiftEndMinutes = 17 * 60 + 30,
            graceMinutes = 10,
            breakTrackingEnabled = false,
            defaultBreakMinutes = 0,
            isDefault = true
        )

        val d1 = LocalDate.of(2026, 12, 1)
        val d2 = LocalDate.of(2026, 12, 2)
        val d3 = LocalDate.of(2026, 12, 3)

        val logs = listOf(
            log(1L, EventType.IN, d1, LocalTime.of(8, 30)),
            log(1L, EventType.OUT, d1, LocalTime.of(17, 30)),
            log(1L, EventType.IN, d2, LocalTime.of(8, 50)),
            log(1L, EventType.OUT, d2, LocalTime.of(17, 0)),
            log(1L, EventType.IN, d3, LocalTime.of(8, 35))
        )

        val metrics = MonthlyReportCalculator.calculate(
            employeeId = 1L,
            logs = logs,
            schedule = schedule,
            holidayDates = emptySet(),
            zoneId = zoneId
        )

        assertEquals(3, metrics.presentDaysCount)
        assertEquals(1, metrics.missingCheckoutCount)
        assertEquals(1, metrics.lateArrivalCount)
        assertEquals(33.33, metrics.lateArrivalRatePercent, 0.1)
        assertEquals(8 * 60 + 38, metrics.averageCheckInMinutes)
        assertEquals(17 * 60, metrics.averageEarlyCheckOutMinutes)
        assertEquals(515, metrics.averageWorkMinutes)
    }
}
