package com.personeltakip.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personeltakip.app.data.local.AttendanceDatabase
import com.personeltakip.app.data.local.AttendanceLogEntity
import com.personeltakip.app.data.local.AuditLogEntity
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.local.HolidayEntryEntity
import com.personeltakip.app.data.local.WorkScheduleEntity
import com.personeltakip.app.data.model.AiAssistantMode
import com.personeltakip.app.data.model.EventType
import com.personeltakip.app.data.model.HolidayType
import com.personeltakip.app.data.model.TabletUsageMode
import com.personeltakip.app.data.model.UserRole
import com.personeltakip.app.domain.AdminIntegrationConfig
import com.personeltakip.app.domain.AttendanceViewModel
import com.personeltakip.app.domain.ManagerAiAssistant
import com.personeltakip.app.domain.NfcTagReader
import com.personeltakip.app.domain.applyKioskScreenFlag
import com.personeltakip.app.ui.screens.KioskClockScreen
import com.personeltakip.app.ui.screens.ManagerAiScreen
import com.personeltakip.app.ui.screens.MonthlyReportScreen
import com.personeltakip.app.ui.screens.RolePortalScreen
import com.personeltakip.app.ui.theme.PersonelTakipTheme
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
            PersonelTakipTheme {
                val uiState by viewModel.uiState.collectAsState()
                val employees by viewModel.employees.collectAsState()
                val holidays by viewModel.holidays.collectAsState()
                val schedules by viewModel.schedules.collectAsState()
                val recentLogs by viewModel.recentLogs.collectAsState()
                val auditLogs by viewModel.auditLogs.collectAsState()
                val integrationConfig by viewModel.integrationConfig.collectAsState()
                val tabletUsageMode by viewModel.tabletUsageMode.collectAsState()
                val scope = rememberCoroutineScope()
                val snackbarHostState = remember { SnackbarHostState() }

                var currentRoute by remember { mutableStateOf(AppRoute.KIOSK) }
                var selectedCandidateId by remember { mutableStateOf<Long?>(null) }
                var reportYearMonth by remember { mutableStateOf(YearMonth.now()) }
                var aiMode by remember { mutableStateOf(AiAssistantMode.LOCAL_RULE_ENGINE) }
                var aiOutput by remember { mutableStateOf("") }
                var aiLoading by remember { mutableStateOf(false) }

                val defaultSchedule = remember(schedules) {
                    schedules.firstOrNull { it.isDefault } ?: schedules.firstOrNull()
                }
                val breakTrackingEnabled = defaultSchedule?.breakTrackingEnabled ?: false

                LaunchedEffect(currentRoute) {
                    isKioskScreenActive = (currentRoute == AppRoute.KIOSK)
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
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
                ) { innerPadding ->
                    when (currentRoute) {
                        AppRoute.KIOSK -> {
                            KioskClockScreen(
                                institutionName = integrationConfig.institutionName,
                                institutionLogoPath = integrationConfig.institutionLogoPath,
                                candidates = uiState.candidates,
                                selectedCandidateId = selectedCandidateId,
                                breakTrackingEnabled = breakTrackingEnabled,
                                statusMessage = uiState.statusMessage,
                                onSubmitTc4AndPin = { tc4, pin, explicitEvent ->
                                    selectedCandidateId = null
                                    viewModel.submitTc4AndPin(tc4, pin, explicitEvent)
                                },
                                onSubmitQrCode = { qrCode, explicitEvent ->
                                    selectedCandidateId = null
                                    viewModel.submitQrOrBarcode(qrCode, explicitEvent)
                                },
                                onSelectCandidate = { candidateId ->
                                    selectedCandidateId = candidateId
                                },
                                onConfirmSelectedCandidatePin = { candidateId, pin ->
                                    viewModel.selectCandidateAndVerifyPin(candidateId, pin)
                                    selectedCandidateId = null
                                },
                                onClearKiosk = {
                                    selectedCandidateId = null
                                    viewModel.clearKioskSelection()
                                },
                                onOpenRoleLogin = { currentRoute = AppRoute.ROLE_PORTAL },
                                modifier = Modifier.padding(innerPadding)
                            )
                        }

                        AppRoute.ROLE_PORTAL -> {
                            RolePortalContainer(
                                activeRole = uiState.activeRole,
                                tabletUsageMode = tabletUsageMode,
                                employees = employees,
                                holidays = holidays,
                                recentLogs = recentLogs,
                                auditLogs = auditLogs,
                                initialConfig = integrationConfig,
                                defaultSchedule = defaultSchedule,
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
                                modifier = Modifier.padding(innerPadding)
                            )
                        }

                        AppRoute.MONTHLY_REPORT -> {
                            val rows by viewModel.monthlyRows.collectAsState()
                            LaunchedEffect(employees, holidays, reportYearMonth) {
                                viewModel.refreshMonthlyRows(reportYearMonth)
                            }
                            MonthlyReportScreen(
                                yearMonth = reportYearMonth,
                                reportRows = rows,
                                onPreviousMonth = { reportYearMonth = reportYearMonth.minusMonths(1) },
                                onNextMonth = { reportYearMonth = reportYearMonth.plusMonths(1) },
                                onExportFormat = { fmt ->
                                    viewModel.exportMonthlyReports(this, fmt, reportYearMonth)
                                },
                                onBack = { currentRoute = AppRoute.ROLE_PORTAL },
                                modifier = Modifier.padding(innerPadding)
                            )
                        }

                        AppRoute.MANAGER_AI -> {
                            val rows by viewModel.monthlyRows.collectAsState()
                            LaunchedEffect(reportYearMonth) {
                                viewModel.refreshMonthlyRows(reportYearMonth)
                                aiMode = viewModel.getSavedAiConfig().first
                            }
                            ManagerAiScreen(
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
                                onBack = { currentRoute = AppRoute.ROLE_PORTAL },
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RolePortalContainer(
    activeRole: UserRole?,
    tabletUsageMode: TabletUsageMode,
    employees: List<EmployeeEntity>,
    holidays: List<HolidayEntryEntity>,
    recentLogs: List<AttendanceLogEntity>,
    auditLogs: List<AuditLogEntity>,
    initialConfig: AdminIntegrationConfig,
    defaultSchedule: WorkScheduleEntity?,
    onLoginRole: (UserRole, String) -> Unit,
    onLogoutRole: () -> Unit,
    onAddEmployee: (String, String, String, String, String?, String?, String?) -> Unit,
    onUpdateEmployee: (Long, String, String, String, String?, String?, String?, String?, Boolean) -> Unit,
    onAddManualLog: (Long, EventType, String, String, String) -> Unit,
    onUpdateSchedule: (Int, Int, Int, Int, Boolean) -> Unit,
    onAddBulkHolidays: (String, HolidayType) -> Unit,
    onDeleteHoliday: (Long) -> Unit,
    onSaveIntegrationConfig: (AdminIntegrationConfig) -> Unit,
    onChangeRolePin: (UserRole, String) -> Unit,
    onToggleKioskFlag: (Boolean) -> Unit,
    onOpenMonthlyReport: () -> Unit,
    onOpenManagerAi: () -> Unit,
    onSyncSheets: () -> Unit,
    onBackToKiosk: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        if (activeRole != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(onClick = onOpenMonthlyReport) {
                    Text("Aylık Rapor")
                }
                if (activeRole == UserRole.ADMIN) {
                    Button(onClick = onOpenManagerAi) {
                        Text("Yönetici AI")
                    }
                    OutlinedButton(onClick = onSyncSheets) {
                        Text("Sheets Senkron")
                    }
                    FilterChip(
                        selected = tabletUsageMode == TabletUsageMode.KIOSK,
                        onClick = { onToggleKioskFlag(true) },
                        label = { Text("Kiosk Modu") }
                    )
                    FilterChip(
                        selected = tabletUsageMode == TabletUsageMode.HANDHELD,
                        onClick = { onToggleKioskFlag(false) },
                        label = { Text("Elde Taşıma") }
                    )
                }
            }
        }

        RolePortalScreen(
            activeRole = activeRole,
            employees = employees,
            holidays = holidays,
            recentLogs = recentLogs,
            auditLogs = auditLogs,
            initialConfig = initialConfig,
            defaultSchedule = defaultSchedule,
            onLoginRole = onLoginRole,
            onLogoutRole = onLogoutRole,
            onAddEmployee = onAddEmployee,
            onUpdateEmployee = onUpdateEmployee,
            onAddManualLog = onAddManualLog,
            onUpdateSchedule = onUpdateSchedule,
            onAddBulkHolidays = onAddBulkHolidays,
            onDeleteHoliday = onDeleteHoliday,
            onSaveIntegrationConfig = onSaveIntegrationConfig,
            onChangeRolePin = onChangeRolePin,
            onBackToKiosk = onBackToKiosk,
            modifier = Modifier.weight(1f)
        )
    }
}
