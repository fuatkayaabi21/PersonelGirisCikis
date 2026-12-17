package com.personeltakip.app

import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.domain.BackupManager
import com.personeltakip.app.domain.ClockSkewGuard
import com.personeltakip.app.domain.ManagerAiAssistant
import com.personeltakip.app.domain.MonthlyEmployeeMetrics
import com.personeltakip.app.domain.NfcTagReader
import com.personeltakip.app.domain.PinHasher
import com.personeltakip.app.domain.QrMatrixGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class V070CoreLogicTest {

    @Test
    fun pinHasherAndEmergencyPukWorkDeterministically() {
        val hash = PinHasher.hash("9999")
        assertTrue(PinHasher.verify("9999", hash))
        assertFalse(PinHasher.verify("1111", hash))

        val puk = PinHasher.generateEmergencyPuk()
        assertEquals(8, puk.length)
        assertTrue(puk.all { it.isDigit() })
    }

    @Test
    fun dynamicPhoneNfcUidIsRejected() {
        assertTrue(NfcTagReader.isDynamicPhoneUid("08A1B2C3"))
        assertFalse(NfcTagReader.isDynamicPhoneUid("04E291FA"))
        assertFalse(NfcTagReader.isDynamicPhoneUid("1234567890ABCD"))
    }

    @Test
    fun clockSkewDetectsBackwardTimeAndServerOffset() {
        assertTrue(ClockSkewGuard.evaluate(100_000L, 500_000L).isSuspicious)
        assertFalse(ClockSkewGuard.evaluate(500_000L, 100_000L).isSuspicious)

        assertTrue(ClockSkewGuard.evaluateServerOffset(1_000_000L, 1_300_000L).isSuspicious)
        assertFalse(ClockSkewGuard.evaluateServerOffset(1_000_000L, 1_030_000L).isSuspicious)
    }

    @Test
    fun qrMatrixGeneratorProducesValidGrid() {
        val grid = QrMatrixGenerator.generateMatrix("PER-1234-99", 25)
        assertEquals(25, grid.size)
        assertEquals(25, grid[0].size)
        assertTrue(grid[0][0]) // Top-left finder corner
    }

    @Test
    fun turkishDepartmentNormalizationCapitalizesProperly() {
        assertEquals("İdare Ve İnsan Kaynakları", BackupManager.normalizeDepartmentName("  idare   ve insan kaynakları "))
    }

    @Test
    fun localAiAssistantIncludesOvertimeAndLeaveSummary() {
        val emp = EmployeeEntity(
            id = 1L,
            tcLast4 = "4455",
            pinHash = "x",
            fullName = "Mehmet Demir",
            department = "Güvenlik",
            shiftId = 1L,
            createdAtEpoch = 0L
        )
        val metrics = MonthlyEmployeeMetrics(
            employeeId = 1L,
            presentDaysCount = 20,
            missingCheckoutCount = 1,
            autoClosedCount = 1,
            lateArrivalCount = 2,
            lateArrivalRatePercent = 10.0,
            averageCheckInMinutes = 485,
            averageEarlyCheckOutMinutes = null,
            earlyCheckOutCount = 0,
            averageWorkMinutes = 510,
            totalNetWorkMinutes = 10200,
            weeklyOvertimeMinutes = 180,
            holidayWorkMinutes = 240,
            annualLeaveDaysUsed = 2,
            medicalReportDays = 1,
            otherLeaveDays = 0,
            remainingAnnualLeaveDays = 12,
            expectedWorkDays = 23,
            absentDaysCount = 0
        )
        val summary = ManagerAiAssistant.generateLocalSummary("2026-09", listOf(emp to metrics), "")
        assertTrue(summary.contains("Fazla Mesai"))
        assertTrue(summary.contains("Mehmet Demir"))
    }

    @Test
    fun embeddedPdfManualsExistInAssets() {
        val userManual = File("src/main/assets/KULLANIM_KILAVUZU.pdf")
        val featureGuide = File("src/main/assets/OZELLIK_TANITIMI.pdf")
        assertTrue("KULLANIM_KILAVUZU.pdf assets içinde bulunmalı", userManual.exists() && userManual.length() > 1024L)
        assertTrue("OZELLIK_TANITIMI.pdf assets içinde bulunmalı", featureGuide.exists() && featureGuide.length() > 1024L)
    }
}
