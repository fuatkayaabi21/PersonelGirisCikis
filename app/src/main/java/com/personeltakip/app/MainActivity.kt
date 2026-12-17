package com.personeltakip.app

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.personeltakip.app.data.local.AttendanceDatabase
import com.personeltakip.app.data.model.AiAssistantMode
import com.personeltakip.app.data.model.TabletUsageMode
import com.personeltakip.app.domain.AttendanceViewModel
import com.personeltakip.app.domain.HardwareHealthStatus
import com.personeltakip.app.domain.KioskHardwareGuard
import com.personeltakip.app.domain.KioskSoundFeedback
import com.personeltakip.app.domain.ManagerAiAssistant
import com.personeltakip.app.domain.NfcTagReader
import com.personeltakip.app.domain.applyKioskScreenFlag
import com.personeltakip.app.ui.components.trackUserActivity
import com.personeltakip.app.ui.screens.KioskClockScreen
import com.personeltakip.app.ui.screens.ManagerAiScreen
import com.personeltakip.app.ui.screens.MonthlyReportScreen
import com.personeltakip.app.ui.screens.RolePortalScreen
import com.personeltakip.app.ui.theme.AppColors
import com.personeltakip.app.ui.theme.PersonelTakipTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.YearMonth

private enum class AppRoute {
    KIOSK,
    ROLE_PORTAL,
    MONTHLY_REPORT,
    MANAGER_AI
}

class MainActivity : ComponentActivity() {

    private val database by lazy { AttendanceDatabase.getInstance(applicationContext) }
    private val viewModel: AttendanceViewModel by viewModels {
        AttendanceViewModel.factory(application, database)
    }

    @Volatile
    private var isKioskScreenActive: Boolean = true

    @Volatile
    private var isLockTaskGuardEnabled: Boolean = false

    private val sideKeyWarningCounter = mutableLongStateOf(0L)
    private val lastActivityEpochHolder = mutableLongStateOf(System.currentTimeMillis())

    override fun onResume() {
        super.onResume()
        lastActivityEpochHolder.longValue = System.currentTimeMillis()
        if (NfcTagReader.isNfcAvailable(this)) {
            NfcTagReader.enableReaderMode(this) { uidHex ->
                if (isKioskScreenActive) {
                    viewModel.submitNfcTag(uidHex)
                } else {
                    viewModel.onNfcTagScannedInPortal(uidHex)
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        NfcTagReader.disableReaderMode(this)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (isKioskScreenActive && isLockTaskGuardEnabled) {
            val blockedKeys = setOf(
                KeyEvent.KEYCODE_VOLUME_UP,
                KeyEvent.KEYCODE_VOLUME_DOWN,
                KeyEvent.KEYCODE_VOLUME_MUTE,
                KeyEvent.KEYCODE_BACK,
                KeyEvent.KEYCODE_APP_SWITCH
            )
            if (keyCode in blockedKeys) {
                sideKeyWarningCounter.longValue += 1L
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        KioskSoundFeedback.initTts(applicationContext)

        setContent {
            val isLightTheme by viewModel.isLightTheme.collectAsState()

            PersonelTakipTheme(isLightTheme = isLightTheme) {
                val uiState by viewModel.uiState.collectAsState()
                val employees by viewModel.employees.collectAsState()
                val departments by viewModel.departments.collectAsState()
                val holidays by viewModel.holidays.collectAsState()
                val schedules by viewModel.schedules.collectAsState()
                val leaves by viewModel.leaves.collectAsState()
                val recentLogs by viewModel.recentLogs.collectAsState()
                val auditLogs by viewModel.auditLogs.collectAsState()
                val integrationConfig by viewModel.integrationConfig.collectAsState()
                val tabletUsageMode by viewModel.tabletUsageMode.collectAsState()
                val pendingNfcAssignUid by viewModel.pendingNfcAssignUid.collectAsState()
                val syncDiagnostic by viewModel.syncDiagnostic.collectAsState()
                val serverClockWarning by viewModel.serverClockWarning.collectAsState()
                val scope = rememberCoroutineScope()
                val snackbarHostState = remember { SnackbarHostState() }

                var currentRoute by remember { mutableStateOf(AppRoute.KIOSK) }
                var reportYearMonth by remember { mutableStateOf(YearMonth.now()) }
                var aiMode by remember { mutableStateOf(AiAssistantMode.LOCAL_RULE_ENGINE) }
                var aiOutput by remember { mutableStateOf("") }
                var aiLoading by remember { mutableStateOf(false) }
                var hardwareHealth by remember { mutableStateOf(HardwareHealthStatus()) }

                val defaultSchedule = remember(schedules) {
                    schedules.firstOrNull { it.isDefault } ?: schedules.firstOrNull()
                }
                val breakTrackingEnabled = remember(schedules, defaultSchedule, integrationConfig.multiShiftEnabled) {
                    if (integrationConfig.multiShiftEnabled) {
                        schedules.any { it.breakTrackingEnabled }
                    } else {
                        defaultSchedule?.breakTrackingEnabled ?: true
                    }
                }

                LaunchedEffect(currentRoute) {
                    isKioskScreenActive = (currentRoute == AppRoute.KIOSK)
                    lastActivityEpochHolder.longValue = System.currentTimeMillis()
                }

                // Ekran sabitleme (LockTask) ve KeepScreenOn bayrağı yönetimi
                LaunchedEffect(tabletUsageMode, integrationConfig.kioskLockTaskEnabled, currentRoute) {
                    applyKioskScreenFlag(this@MainActivity, tabletUsageMode)
                    val shouldPin = (tabletUsageMode == TabletUsageMode.KIOSK && integrationConfig.kioskLockTaskEnabled)
                    isLockTaskGuardEnabled = shouldPin
                    KioskHardwareGuard.applyScreenPinning(this@MainActivity, shouldPin)
                }

                // Pil ve ısı durumu periyodik kontrolü
                LaunchedEffect(integrationConfig.powerThermalMonitorEnabled) {
                    while (true) {
                        hardwareHealth = KioskHardwareGuard.readBatteryAndThermalStatus(
                            this@MainActivity,
                            integrationConfig.powerThermalMonitorEnabled
                        )
                        delay(30_000L)
                    }
                }

                // Yetkili oturumu 3 dakika (180 sn) hareketsizlikte otomatik kapatılır
                LaunchedEffect(uiState.activeRole, currentRoute) {
                    if (uiState.activeRole != null && currentRoute != AppRoute.KIOSK) {
                        lastActivityEpochHolder.longValue = System.currentTimeMillis()
                        while (true) {
                            delay(5_000L)
                            val idleMs = System.currentTimeMillis() - lastActivityEpochHolder.longValue
                            if (idleMs >= 180_000L) {
                                viewModel.logoutDueToInactivity()
                                currentRoute = AppRoute.KIOSK
                                break
                            }
                        }
                    }
                }

                LaunchedEffect(uiState.roleMessageId) {
                    val msg = uiState.roleMessage
                    if (!msg.isNullOrBlank()) {
                        snackbarHostState.showSnackbar(msg)
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = AppColors.Background,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
                ) { innerPadding ->
                    when (currentRoute) {
                        AppRoute.KIOSK -> {
                            KioskClockScreen(
                                config = integrationConfig,
                                tabletUsageMode = tabletUsageMode,
                                hardwareHealth = hardwareHealth,
                                candidates = uiState.candidates,
                                employees = employees,
                                recentLogs = recentLogs,
                                breakTrackingEnabled = breakTrackingEnabled,
                                statusMessage = uiState.statusMessage,
                                statusMessageId = uiState.statusMessageId,
                                lastActionSuccess = uiState.lastActionSuccess,
                                prominentConfirm = uiState.prominentConfirm,
                                doubleTapPrompt = uiState.doubleTapPrompt,
                                kioskQueryCandidates = uiState.kioskQueryCandidates,
                                kioskQueryResult = uiState.kioskQueryResult,
                                sideKeyWarningId = sideKeyWarningCounter.longValue,
                                onDismissProminentConfirm = { viewModel.dismissProminentConfirm() },
                                onConfirmDoubleTap = { viewModel.confirmDoubleTapOverride() },
                                onDismissDoubleTap = { viewModel.dismissDoubleTapPrompt() },
                                onQueryStatus = { tc4, pin, empId ->
                                    viewModel.queryKioskPersonalStatus(tc4, pin, empId)
                                },
                                onDismissQueryResult = { viewModel.dismissKioskQueryResult() },
                                onSubmitTc4AndPin = { tc4, pin, explicitEvent ->
                                    viewModel.submitTc4AndPin(tc4, pin, explicitEvent)
                                },
                                onSubmitQrCode = { qrCode, explicitEvent ->
                                    viewModel.submitQrOrBarcode(qrCode, explicitEvent)
                                },
                                onConfirmCandidateDirect = { candidateId ->
                                    viewModel.confirmCandidateDirectly(candidateId)
                                },
                                onClearKiosk = {
                                    viewModel.clearKioskSelection()
                                },
                                onExportEmergencyRollCall = { inside, onBreak, taskOut ->
                                    viewModel.exportEmergencyRollCall(this, inside, onBreak, taskOut)
                                },
                                onOpenRoleLogin = { currentRoute = AppRoute.ROLE_PORTAL },
                                modifier = Modifier.padding(innerPadding)
                            )
                        }

                        AppRoute.ROLE_PORTAL -> {
                            RolePortalScreen(
                                activeRole = uiState.activeRole,
                                tabletUsageMode = tabletUsageMode,
                                isLightTheme = isLightTheme,
                                departments = departments,
                                employees = employees,
                                holidays = holidays,
                                schedules = schedules,
                                leaves = leaves,
                                recentLogs = recentLogs,
                                auditLogs = auditLogs,
                                initialConfig = integrationConfig,
                                defaultSchedule = defaultSchedule,
                                pendingNfcAssignUid = pendingNfcAssignUid,
                                syncDiagnostic = syncDiagnostic,
                                serverClockWarning = serverClockWarning,
                                adminFailedAttempts = uiState.adminFailedAttempts,
                                onConsumePendingNfcUid = { viewModel.consumePendingNfcAssignUid() },
                                onAddDepartment = { viewModel.addDepartment(it) },
                                onRemoveDepartment = { viewModel.removeDepartment(it) },
                                onSetLightTheme = { viewModel.setLightTheme(it) },
                                onExportBackup = { viewModel.exportFullBackup(this) },
                                onImportBackup = { uri -> viewModel.importFullBackup(this, uri) },
                                onDownloadCsvTemplate = { viewModel.exportEmployeeCsvTemplate(this) },
                                onImportEmployeesCsv = { uri -> viewModel.importEmployeesCsv(this, uri) },
                                onExportAllQrBadgesPdf = { viewModel.exportAllQrBadgesPdf(this) },
                                onExportEmergencyRollCall = { inside, onBreak, taskOut ->
                                    viewModel.exportEmergencyRollCall(this, inside, onBreak, taskOut)
                                },
                                onLoginRole = { role, pin -> viewModel.loginRole(role, pin) },
                                onRecoverAdminWithPuk = { puk -> viewModel.recoverAdminPinWithPuk(puk) },
                                onLogoutRole = { viewModel.logoutRole() },
                                onAddEmployee = { tc4, pin, name, dept, shiftId, photo, nfc, qr, leaveDays, restDay, endDate ->
                                    viewModel.addEmployeeWithPhoto(
                                        tcLast4 = tc4,
                                        pin = pin,
                                        fullName = name,
                                        department = dept,
                                        shiftId = shiftId,
                                        photoPath = photo,
                                        nfcTagId = nfc,
                                        qrCode = qr,
                                        annualLeaveAllowanceDays = leaveDays,
                                        customRestDay = restDay,
                                        assignmentEndDate = endDate
                                    )
                                },
                                onUpdateEmployee = { id, name, tc4, dept, newPin, photo, nfc, qr, active, shiftId, leaveDays, restDay, endDate ->
                                    viewModel.updateEmployee(
                                        id = id,
                                        fullName = name,
                                        tcLast4 = tc4,
                                        department = dept,
                                        newPin = newPin,
                                        photoPath = photo,
                                        nfcTagId = nfc,
                                        qrCode = qr,
                                        isActive = active,
                                        shiftId = shiftId,
                                        annualLeaveAllowanceDays = leaveDays,
                                        customRestDay = restDay,
                                        assignmentEndDate = endDate
                                    )
                                },
                                onTransferNfcTag = { targetId, uidHex ->
                                    viewModel.transferNfcTagToEmployee(targetId, uidHex)
                                },
                                onAddManualLog = { empId, eventType, dateIso, timeHm, note ->
                                    viewModel.addManualAttendanceLog(empId, eventType, dateIso, timeHm, note)
                                },
                                onApproveAutoClosedLog = { logId ->
                                    viewModel.approveAutoClosedLog(logId)
                                },
                                onSaveHrOperationalToggles = { multiShift, flexShift, fixedBreak, autoClose, autoCloseHrs, customRest, assignEnd, tts, annOn, annText ->
                                    viewModel.saveHrOperationalFeatureToggles(
                                        multiShiftEnabled = multiShift,
                                        flexibleShiftFeatureEnabled = flexShift,
                                        fixedBreakDeductionEnabled = fixedBreak,
                                        autoShiftCloseEnabled = autoClose,
                                        autoShiftCloseHours = autoCloseHrs,
                                        customRestDayEnabled = customRest,
                                        assignmentEndDateEnabled = assignEnd,
                                        ttsGreetingEnabled = tts,
                                        kioskAnnouncementEnabled = annOn,
                                        kioskAnnouncementText = annText
                                    )
                                },
                                onUpdateSchedule = { mask, startMin, endMin, graceMin, breakEnabled, isFlex, targetMin, fixedBreakMin, autoCloseMin ->
                                    viewModel.updateDefaultSchedule(
                                        workDaysMask = mask,
                                        shiftStartMinutes = startMin,
                                        shiftEndMinutes = endMin,
                                        graceMinutes = graceMin,
                                        breakTrackingEnabled = breakEnabled,
                                        isFlexibleShift = isFlex,
                                        targetDailyMinutes = targetMin,
                                        fixedBreakMinutes = fixedBreakMin,
                                        autoCloseMinutes = autoCloseMin
                                    )
                                },
                                onSaveCustomSchedule = { id, name, mask, startMin, endMin, graceMin, breakEnabled, isFlex, targetMin, fixedBreakMin, autoCloseMin ->
                                    viewModel.saveCustomSchedule(
                                        id = id,
                                        name = name,
                                        workDaysMask = mask,
                                        shiftStartMinutes = startMin,
                                        shiftEndMinutes = endMin,
                                        graceMinutes = graceMin,
                                        breakTrackingEnabled = breakEnabled,
                                        isFlexibleShift = isFlex,
                                        targetDailyMinutes = targetMin,
                                        fixedBreakMinutes = fixedBreakMin,
                                        autoCloseMinutes = autoCloseMin
                                    )
                                },
                                onDeleteCustomSchedule = { viewModel.deleteCustomSchedule(it) },
                                onAddLeaveEntry = { empId, lType, sDate, eDate, sMin, eMin, note ->
                                    viewModel.addLeaveEntry(empId, lType, sDate, eDate, sMin, eMin, note)
                                },
                                onDeleteLeaveEntry = { viewModel.deleteLeaveEntry(it) },
                                onAddBulkHolidays = { raw, type, isHalf, halfEndMin ->
                                    viewModel.addBulkHolidays(raw, type, isHalf, halfEndMin)
                                },
                                onDeleteHoliday = { holId ->
                                    viewModel.deleteHoliday(holId)
                                },
                                onSaveIntegrationConfig = { cfg ->
                                    aiMode = cfg.aiMode
                                    viewModel.saveAdminIntegrationConfig(cfg)
                                },
                                onChangeRolePin = { role, newPin ->
                                    viewModel.changeRolePin(role, newPin)
                                },
                                onToggleKioskFlag = { kiosk ->
                                    val mode = if (kiosk) TabletUsageMode.KIOSK else TabletUsageMode.HANDHELD
                                    applyKioskScreenFlag(this, mode)
                                    viewModel.setTabletUsageMode(mode)
                                },
                                onOpenMonthlyReport = { currentRoute = AppRoute.MONTHLY_REPORT },
                                onOpenManagerAi = { currentRoute = AppRoute.MANAGER_AI },
                                onSyncSheets = { viewModel.syncToGoogleSheets() },
                                onBackToKiosk = {
                                    viewModel.logoutRole()
                                    currentRoute = AppRoute.KIOSK
                                },
                                modifier = Modifier
                                    .padding(innerPadding)
                                    .trackUserActivity { lastActivityEpochHolder.longValue = System.currentTimeMillis() }
                            )
                        }

                        AppRoute.MONTHLY_REPORT -> {
                            val rows by viewModel.monthlyRows.collectAsState()
                            val matrixRows by viewModel.monthlyMatrixRows.collectAsState()
                            LaunchedEffect(employees, holidays, leaves, schedules, reportYearMonth) {
                                viewModel.refreshMonthlyRows(reportYearMonth)
                            }
                            MonthlyReportScreen(
                                institutionName = integrationConfig.institutionName,
                                institutionLogoPath = integrationConfig.institutionLogoPath,
                                yearMonth = reportYearMonth,
                                reportRows = rows,
                                matrixRows = matrixRows,
                                onPreviousMonth = { reportYearMonth = reportYearMonth.minusMonths(1) },
                                onNextMonth = { reportYearMonth = reportYearMonth.plusMonths(1) },
                                onExportFormat = { fmt ->
                                    viewModel.exportMonthlyReports(this, fmt, reportYearMonth)
                                },
                                onAddManualLog = { empId, eventType, dateIso, timeHm, note ->
                                    viewModel.addManualAttendanceLog(empId, eventType, dateIso, timeHm, note)
                                    viewModel.refreshMonthlyRows(reportYearMonth)
                                },
                                onBack = { currentRoute = AppRoute.ROLE_PORTAL },
                                modifier = Modifier
                                    .padding(innerPadding)
                                    .trackUserActivity { lastActivityEpochHolder.longValue = System.currentTimeMillis() }
                            )
                        }

                        AppRoute.MANAGER_AI -> {
                            val rows by viewModel.monthlyRows.collectAsState()
                            LaunchedEffect(reportYearMonth) {
                                viewModel.refreshMonthlyRows(reportYearMonth)
                                aiMode = viewModel.getSavedAiConfig().first
                            }
                            ManagerAiScreen(
                                institutionName = integrationConfig.institutionName,
                                institutionLogoPath = integrationConfig.institutionLogoPath,
                                periodLabel = reportYearMonth.toString(),
                                reportRows = rows,
                                mode = aiMode,
                                assistantOutput = aiOutput,
                                isLoading = aiLoading,
                                onSelectMode = { aiMode = it },
                                onAskQuestion = { question ->
                                    scope.launch {
                                        aiLoading = true
                                        val (_, savedEndpoint, savedKey) = viewModel.getSavedAiConfig()
                                        aiOutput = ManagerAiAssistant.askAssistant(
                                            mode = aiMode,
                                            endpointUrl = savedEndpoint,
                                            apiKey = savedKey,
                                            periodLabel = reportYearMonth.toString(),
                                            rows = rows,
                                            question = question
                                        )
                                        aiLoading = false
                                    }
                                },
                                onExportPdf = {
                                    viewModel.exportMonthlyReports(this, "PDF", reportYearMonth)
                                },
                                onSyncSheets = { viewModel.syncToGoogleSheets() },
                                onBack = { currentRoute = AppRoute.ROLE_PORTAL },
                                modifier = Modifier
                                    .padding(innerPadding)
                                    .trackUserActivity { lastActivityEpochHolder.longValue = System.currentTimeMillis() }
                            )
                        }
                    }
                }
            }
        }
    }
}
