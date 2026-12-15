package com.personeltakip.app

import android.os.Bundle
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
        AttendanceViewModel.factory(database)
    }

    @Volatile
    private var isKioskScreenActive: Boolean = true

    override fun onResume() {
        super.onResume()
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val isLightTheme by viewModel.isLightTheme.collectAsState()

            PersonelTakipTheme(isLightTheme = isLightTheme) {
                val uiState by viewModel.uiState.collectAsState()
                val employees by viewModel.employees.collectAsState()
                val departments by viewModel.departments.collectAsState()
                val holidays by viewModel.holidays.collectAsState()
                val schedules by viewModel.schedules.collectAsState()
                val recentLogs by viewModel.recentLogs.collectAsState()
                val auditLogs by viewModel.auditLogs.collectAsState()
                val integrationConfig by viewModel.integrationConfig.collectAsState()
                val tabletUsageMode by viewModel.tabletUsageMode.collectAsState()
                val pendingNfcAssignUid by viewModel.pendingNfcAssignUid.collectAsState()
                val scope = rememberCoroutineScope()
                val snackbarHostState = remember { SnackbarHostState() }

                var currentRoute by remember { mutableStateOf(AppRoute.KIOSK) }
                var reportYearMonth by remember { mutableStateOf(YearMonth.now()) }
                var aiMode by remember { mutableStateOf(AiAssistantMode.LOCAL_RULE_ENGINE) }
                var aiOutput by remember { mutableStateOf("") }
                var aiLoading by remember { mutableStateOf(false) }
                var lastPortalActivityEpoch by remember { mutableLongStateOf(System.currentTimeMillis()) }

                val defaultSchedule = remember(schedules) {
                    schedules.firstOrNull { it.isDefault } ?: schedules.firstOrNull()
                }
                val breakTrackingEnabled = defaultSchedule?.breakTrackingEnabled ?: true

                LaunchedEffect(currentRoute) {
                    isKioskScreenActive = (currentRoute == AppRoute.KIOSK)
                    lastPortalActivityEpoch = System.currentTimeMillis()
                }

                // Yetkili oturumu 3 dakika (180 sn) hareketsizlikte otomatik kapatılır
                LaunchedEffect(uiState.activeRole, currentRoute) {
                    if (uiState.activeRole != null && currentRoute != AppRoute.KIOSK) {
                        lastPortalActivityEpoch = System.currentTimeMillis()
                        while (true) {
                            delay(5_000L)
                            val idleMs = System.currentTimeMillis() - lastPortalActivityEpoch
                            if (idleMs >= 180_000L) {
                                viewModel.logoutDueToInactivity()
                                currentRoute = AppRoute.KIOSK
                                break
                            }
                        }
                    }
                }

                LaunchedEffect(tabletUsageMode) {
                    applyKioskScreenFlag(this@MainActivity, tabletUsageMode)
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
                                institutionName = integrationConfig.institutionName,
                                institutionLogoPath = integrationConfig.institutionLogoPath,
                                tabletUsageMode = tabletUsageMode,
                                candidates = uiState.candidates,
                                employees = employees,
                                recentLogs = recentLogs,
                                breakTrackingEnabled = breakTrackingEnabled,
                                statusMessage = uiState.statusMessage,
                                statusMessageId = uiState.statusMessageId,
                                lastActionSuccess = uiState.lastActionSuccess,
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
                                recentLogs = recentLogs,
                                auditLogs = auditLogs,
                                initialConfig = integrationConfig,
                                defaultSchedule = defaultSchedule,
                                pendingNfcAssignUid = pendingNfcAssignUid,
                                onConsumePendingNfcUid = { viewModel.consumePendingNfcAssignUid() },
                                onAddDepartment = { viewModel.addDepartment(it) },
                                onRemoveDepartment = { viewModel.removeDepartment(it) },
                                onSetLightTheme = { viewModel.setLightTheme(it) },
                                onExportBackup = { viewModel.exportFullBackup(this) },
                                onImportBackup = { uri -> viewModel.importFullBackup(this, uri) },
                                onDownloadCsvTemplate = { viewModel.exportEmployeeCsvTemplate(this) },
                                onImportEmployeesCsv = { uri -> viewModel.importEmployeesCsv(this, uri) },
                                onLoginRole = { role, pin -> viewModel.loginRole(role, pin) },
                                onLogoutRole = { viewModel.logoutRole() },
                                onAddEmployee = { tc4, pin, name, dept, photo, nfc, qr ->
                                    viewModel.addEmployeeWithPhoto(
                                        tcLast4 = tc4,
                                        pin = pin,
                                        fullName = name,
                                        department = dept,
                                        shiftId = 0L,
                                        photoPath = photo,
                                        nfcTagId = nfc,
                                        qrCode = qr
                                    )
                                },
                                onUpdateEmployee = { id, name, tc4, dept, newPin, photo, nfc, qr, active ->
                                    viewModel.updateEmployee(id, name, tc4, dept, newPin, photo, nfc, qr, active)
                                },
                                onAddManualLog = { empId, eventType, dateIso, timeHm, note ->
                                    viewModel.addManualAttendanceLog(empId, eventType, dateIso, timeHm, note)
                                },
                                onUpdateSchedule = { mask, startMin, endMin, graceMin, breakEnabled ->
                                    viewModel.updateDefaultSchedule(
                                        workDaysMask = mask,
                                        shiftStartMinutes = startMin,
                                        shiftEndMinutes = endMin,
                                        graceMinutes = graceMin,
                                        breakTrackingEnabled = breakEnabled
                                    )
                                },
                                onAddBulkHolidays = { raw, type ->
                                    viewModel.addBulkHolidays(raw, type, isHalfDay = false)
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
                                    .trackUserActivity { lastPortalActivityEpoch = System.currentTimeMillis() }
                            )
                        }

                        AppRoute.MONTHLY_REPORT -> {
                            val rows by viewModel.monthlyRows.collectAsState()
                            LaunchedEffect(employees, holidays, reportYearMonth) {
                                viewModel.refreshMonthlyRows(reportYearMonth)
                            }
                            MonthlyReportScreen(
                                institutionName = integrationConfig.institutionName,
                                institutionLogoPath = integrationConfig.institutionLogoPath,
                                yearMonth = reportYearMonth,
                                reportRows = rows,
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
                                    .trackUserActivity { lastPortalActivityEpoch = System.currentTimeMillis() }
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
                                    .trackUserActivity { lastPortalActivityEpoch = System.currentTimeMillis() }
                            )
                        }
                    }
                }
            }
        }
    }
}
