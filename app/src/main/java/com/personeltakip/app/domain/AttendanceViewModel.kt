package com.personeltakip.app.domain

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.personeltakip.app.data.local.AppSettingEntity
import com.personeltakip.app.data.local.AttendanceDatabase
import com.personeltakip.app.data.local.AttendanceLogEntity
import com.personeltakip.app.data.local.AuditLogEntity
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.local.HolidayEntryEntity
import com.personeltakip.app.data.local.LeaveEntryEntity
import com.personeltakip.app.data.local.RoleCredentialEntity
import com.personeltakip.app.data.local.WorkScheduleEntity
import com.personeltakip.app.data.model.AiAssistantMode
import com.personeltakip.app.data.model.AuthMethod
import com.personeltakip.app.data.model.DailyMatrixCode
import com.personeltakip.app.data.model.EventType
import com.personeltakip.app.data.model.HolidaySource
import com.personeltakip.app.data.model.HolidayType
import com.personeltakip.app.data.model.IntegrationConfig
import com.personeltakip.app.data.model.LeaveType
import com.personeltakip.app.data.model.SyncStatus
import com.personeltakip.app.data.model.TabletUsageMode
import com.personeltakip.app.data.model.UserRole
import com.personeltakip.app.data.sync.GoogleSheetsSyncClient
import com.personeltakip.app.data.sync.SyncDiagnosticResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

data class ProminentConfirmBanner(
    val id: Long,
    val fullName: String,
    val department: String,
    val eventType: EventType,
    val timeText: String,
    val gateLabel: String
)

data class DoubleTapConfirmRequest(
    val employee: EmployeeEntity,
    val authMethod: AuthMethod,
    val proposedEventType: EventType,
    val minutesSinceLastLog: Long
)

data class KioskStatusQueryResult(
    val id: Long,
    val employeeName: String,
    val department: String,
    val totalWorkText: String?,
    val lateCountText: String?,
    val remainingLeaveText: String?
)

data class KioskUiState(
    val statusMessage: String = "T.C. Son 4 Hane + PIN girin veya kart / QR okutun",
    val statusMessageId: Long = 0L,
    val lastActionSuccess: Boolean = true,
    val candidates: List<EmployeeEntity> = emptyList(),
    val pendingExplicitEvent: EventType? = null,
    val activeRole: UserRole? = null,
    val roleMessage: String? = null,
    val roleMessageId: Long = 0L,
    val prominentConfirm: ProminentConfirmBanner? = null,
    val doubleTapPrompt: DoubleTapConfirmRequest? = null,
    val kioskQueryCandidates: List<EmployeeEntity> = emptyList(),
    val kioskQueryResult: KioskStatusQueryResult? = null,
    val adminFailedAttempts: Int = 0
)

class AttendanceViewModel(
    application: Application,
    private val database: AttendanceDatabase
) : AndroidViewModel(application) {

    private val employeeDao = database.employeeDao()
    private val logDao = database.attendanceLogDao()
    private val scheduleDao = database.workScheduleDao()
    private val holidayDao = database.holidayDao()
    private val leaveDao = database.leaveDao()
    private val credentialDao = database.roleCredentialDao()
    private val settingDao = database.appSettingDao()
    private val auditDao = database.auditLogDao()

    private val eventMutex = Mutex()
    private val backgroundScope = kotlinx.coroutines.CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _uiState = MutableStateFlow(KioskUiState())
    val uiState: StateFlow<KioskUiState> = _uiState.asStateFlow()

    private val _integrationConfig = MutableStateFlow(IntegrationConfig())
    val integrationConfig: StateFlow<IntegrationConfig> = _integrationConfig.asStateFlow()

    private val _tabletUsageMode = MutableStateFlow(TabletUsageMode.KIOSK)
    val tabletUsageMode: StateFlow<TabletUsageMode> = _tabletUsageMode.asStateFlow()

    private val _isLightTheme = MutableStateFlow(false)
    val isLightTheme: StateFlow<Boolean> = _isLightTheme.asStateFlow()

    private val _departments = MutableStateFlow(listOf("Genel", "İdare", "Güvenlik", "Temizlik", "Teknik"))
    val departments: StateFlow<List<String>> = _departments.asStateFlow()

    private val _pendingNfcAssignUid = MutableStateFlow<String?>(null)
    val pendingNfcAssignUid: StateFlow<String?> = _pendingNfcAssignUid.asStateFlow()

    private val _syncDiagnostic = MutableStateFlow(SyncDiagnosticResult(success = true))
    val syncDiagnostic: StateFlow<SyncDiagnosticResult> = _syncDiagnostic.asStateFlow()

    private val _serverClockWarning = MutableStateFlow<String?>(null)
    val serverClockWarning: StateFlow<String?> = _serverClockWarning.asStateFlow()

    private val _monthlyRows = MutableStateFlow<List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>>>(emptyList())
    val monthlyRows: StateFlow<List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>>> = _monthlyRows.asStateFlow()

    private val _monthlyMatrixRows = MutableStateFlow<List<Pair<EmployeeEntity, List<DailyMatrixCode>>>>(emptyList())
    val monthlyMatrixRows: StateFlow<List<Pair<EmployeeEntity, List<DailyMatrixCode>>>> = _monthlyMatrixRows.asStateFlow()

    val employees: StateFlow<List<EmployeeEntity>> = employeeDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val schedules: StateFlow<List<WorkScheduleEntity>> = scheduleDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val holidays: StateFlow<List<HolidayEntryEntity>> = holidayDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val leaves: StateFlow<List<LeaveEntryEntity>> = leaveDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentLogs: StateFlow<List<AttendanceLogEntity>> = logDao.observeRecentLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = auditDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val failedAttemptsByTc4 = mutableMapOf<String, Int>()
    private val lockoutUntilByTc4 = mutableMapOf<String, Long>()
    private var globalFailedAttempts = 0
    private var globalLockoutUntilEpoch = 0L
    private var lastSubmittedKey = ""
    private var lastSubmittedEpoch = 0L
    private var periodicJob: Job? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            seedDefaultCredentialsIfMissing()
            loadPersistedSettings()
            expirePastAssignmentEmployees()
            runAutoShiftCloseCheck()
            EmployeePhotoCapture.cleanupOldProofPhotos(getApplication(), logDao, retentionDays = 30)
            val holUrl = _integrationConfig.value.holidayApiUrl
            if (holUrl.isNotBlank()) {
                HolidaySeeder.fetchFromRemoteIfAvailable(holidayDao, holUrl)
            }
        }
        startBackgroundMaintenanceLoop()
    }

    private fun startBackgroundMaintenanceLoop() {
        periodicJob?.cancel()
        periodicJob = viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                delay(120_000L) // 2 dakikada bir çoklu kapı senkronu, otomatik kapatma ve gece yedek kontrolü
                runCatching {
                    expirePastAssignmentEmployees()
                    runAutoShiftCloseCheck()
                    checkAndRunNightlyBackup()
                    val cfg = _integrationConfig.value
                    if (cfg.webhookUrl.isNotBlank() && cfg.multiGateSheetsSyncEnabled) {
                        performSyncInternal(silent = true)
                    }
                }
            }
        }
    }

    private suspend fun seedDefaultCredentialsIfMissing() {
        val now = System.currentTimeMillis()
        if (credentialDao.getByRole(UserRole.ADMIN.name) == null) {
            credentialDao.upsert(RoleCredentialEntity(UserRole.ADMIN.name, PinHasher.hash("9999"), now))
        }
        if (credentialDao.getByRole(UserRole.HR.name) == null) {
            credentialDao.upsert(RoleCredentialEntity(UserRole.HR.name, PinHasher.hash("1111"), now))
        }
    }

    private suspend fun loadPersistedSettings() {
        val existingPuk = settingDao.getValue("emergency_puk_code")
        val pukCode = if (existingPuk.isNullOrBlank()) {
            val generated = PinHasher.generateEmergencyPuk()
            settingDao.upsert(AppSettingEntity("emergency_puk_code", generated))
            generated
        } else {
            existingPuk
        }

        val cfg = IntegrationConfig(
            institutionName = settingDao.getValue("institution_name") ?: "KURUMSAL PDKS",
            institutionLogoPath = settingDao.getValue("institution_logo_path") ?: "",
            webhookUrl = settingDao.getValue("sheets_webhook_url") ?: "",
            adminEmail = settingDao.getValue("admin_email") ?: "",
            holidayApiUrl = settingDao.getValue("holiday_api_url") ?: "",
            aiMode = runCatching {
                AiAssistantMode.valueOf(settingDao.getValue("ai_mode") ?: AiAssistantMode.LOCAL_RULE_ENGINE.name)
            }.getOrDefault(AiAssistantMode.LOCAL_RULE_ENGINE),
            externalAiEndpoint = settingDao.getValue("external_ai_endpoint") ?: "",
            externalAiApiKey = settingDao.getValue("external_ai_api_key") ?: "",
            gateLabel = settingDao.getValue("gate_label") ?: "Ana Kapı",
            multiGateSheetsSyncEnabled = settingDao.getValue("multi_gate_sheets_sync_enabled")?.toBooleanStrictOrNull() ?: false,
            multiShiftEnabled = settingDao.getValue("multi_shift_enabled")?.toBooleanStrictOrNull() ?: false,
            flexibleShiftFeatureEnabled = settingDao.getValue("flexible_shift_feature_enabled")?.toBooleanStrictOrNull() ?: false,
            fixedBreakDeductionEnabled = settingDao.getValue("fixed_break_deduction_enabled")?.toBooleanStrictOrNull() ?: false,
            autoShiftCloseEnabled = settingDao.getValue("auto_shift_close_enabled")?.toBooleanStrictOrNull() ?: false,
            autoShiftCloseHours = settingDao.getValue("auto_shift_close_hours")?.toIntOrNull() ?: 14,
            customRestDayEnabled = settingDao.getValue("custom_rest_day_enabled")?.toBooleanStrictOrNull() ?: false,
            assignmentEndDateEnabled = settingDao.getValue("assignment_end_date_enabled")?.toBooleanStrictOrNull() ?: false,
            ttsGreetingEnabled = settingDao.getValue("tts_greeting_enabled")?.toBooleanStrictOrNull() ?: false,
            kioskAnnouncementEnabled = settingDao.getValue("kiosk_announcement_enabled")?.toBooleanStrictOrNull() ?: false,
            kioskAnnouncementText = settingDao.getValue("kiosk_announcement_text") ?: "",
            frontCameraProofEnabled = settingDao.getValue("front_camera_proof_enabled")?.toBooleanStrictOrNull() ?: false,
            kioskLockTaskEnabled = settingDao.getValue("kiosk_lock_task_enabled")?.toBooleanStrictOrNull() ?: false,
            prominentConfirmCardEnabled = settingDao.getValue("prominent_confirm_card_enabled")?.toBooleanStrictOrNull() ?: true,
            kioskLeaveBalanceQueryEnabled = settingDao.getValue("kiosk_leave_balance_query_enabled")?.toBooleanStrictOrNull() ?: false,
            kioskAttendanceStatusQueryEnabled = settingDao.getValue("kiosk_attendance_status_query_enabled")?.toBooleanStrictOrNull() ?: false,
            burnInSaverEnabled = settingDao.getValue("burn_in_saver_enabled")?.toBooleanStrictOrNull() ?: false,
            burnInIdleSeconds = settingDao.getValue("burn_in_idle_seconds")?.toIntOrNull() ?: 180,
            doubleTapGuardEnabled = settingDao.getValue("double_tap_guard_enabled")?.toBooleanStrictOrNull() ?: true,
            doubleTapGuardMinutes = settingDao.getValue("double_tap_guard_minutes")?.toIntOrNull() ?: 15,
            handheldGeofenceEnabled = settingDao.getValue("handheld_geofence_enabled")?.toBooleanStrictOrNull() ?: false,
            allowedWifiSsid = settingDao.getValue("allowed_wifi_ssid") ?: "",
            geofenceLat = settingDao.getValue("geofence_lat")?.toDoubleOrNull() ?: 0.0,
            geofenceLon = settingDao.getValue("geofence_lon")?.toDoubleOrNull() ?: 0.0,
            geofenceRadiusMeters = settingDao.getValue("geofence_radius_meters")?.toIntOrNull() ?: 150,
            externalScannerModeEnabled = settingDao.getValue("external_scanner_mode_enabled")?.toBooleanStrictOrNull() ?: true,
            autoNightBackupEnabled = settingDao.getValue("auto_night_backup_enabled")?.toBooleanStrictOrNull() ?: false,
            autoNightBackupHour = settingDao.getValue("auto_night_backup_hour")?.toIntOrNull() ?: 2,
            bootAutoStartEnabled = settingDao.getValue("boot_auto_start_enabled")?.toBooleanStrictOrNull() ?: false,
            powerThermalMonitorEnabled = settingDao.getValue("power_thermal_monitor_enabled")?.toBooleanStrictOrNull() ?: true,
            emergencyPukCode = pukCode
        )
        _integrationConfig.value = cfg

        val modeRaw = settingDao.getValue("tablet_usage_mode") ?: TabletUsageMode.KIOSK.name
        _tabletUsageMode.value = runCatching { TabletUsageMode.valueOf(modeRaw) }.getOrDefault(TabletUsageMode.KIOSK)
        _isLightTheme.value = settingDao.getValue("ui_light_theme")?.toBooleanStrictOrNull() ?: false

        val savedDepts = settingDao.getValue("departments_list")
        if (!savedDepts.isNullOrBlank()) {
            val list = savedDepts.split("|").map { BackupManager.normalizeDepartmentName(it) }.filter { it.isNotEmpty() }.distinct()
            if (list.isNotEmpty()) _departments.value = list
        }
    }

    private fun requireAdminRole(actionName: String): Boolean {
        val role = _uiState.value.activeRole
        if (role == UserRole.ADMIN) return true
        viewModelScope.launch(Dispatchers.IO) {
            auditDao.insert(
                AuditLogEntity(
                    actorRole = role?.name ?: "ANON",
                    targetTable = "security_guard",
                    targetId = actionName,
                    action = "UNAUTHORIZED_ADMIN_ATTEMPT",
                    beforeSummary = null,
                    afterSummary = "Yetkisiz erişim engellendi",
                    createdAtEpoch = System.currentTimeMillis()
                )
            )
        }
        postRoleMessage("Bu ayar yalnızca Sistem Yöneticisi (ADMIN) yetkisiyle değiştirilebilir.")
        return false
    }

    private fun postKioskStatus(message: String, success: Boolean, clearCandidates: Boolean = true) {
        _uiState.update { cur ->
            cur.copy(
                statusMessage = message,
                statusMessageId = cur.statusMessageId + 1L,
                lastActionSuccess = success,
                candidates = if (clearCandidates) emptyList() else cur.candidates,
                pendingExplicitEvent = if (clearCandidates) null else cur.pendingExplicitEvent
            )
        }
    }

    private fun postRoleMessage(message: String) {
        _uiState.update { cur ->
            cur.copy(
                roleMessage = message,
                roleMessageId = cur.roleMessageId + 1L
            )
        }
    }

    fun clearKioskSelection() {
        _uiState.update {
            it.copy(
                candidates = emptyList(),
                pendingExplicitEvent = null,
                doubleTapPrompt = null,
                kioskQueryCandidates = emptyList(),
                kioskQueryResult = null
            )
        }
    }

    fun dismissProminentConfirm() {
        _uiState.update { it.copy(prominentConfirm = null) }
    }

    fun dismissDoubleTapPrompt() {
        _uiState.update { it.copy(doubleTapPrompt = null) }
    }

    fun dismissKioskQueryResult() {
        _uiState.update { it.copy(kioskQueryResult = null, kioskQueryCandidates = emptyList()) }
    }

    fun submitTc4AndPin(tcLast4: String, pin: String, explicitEvent: EventType?) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleanTc = tcLast4.filter { it.isDigit() }.take(4)
            val cleanPin = pin.trim()
            if (cleanTc.length != 4 || cleanPin.length < 4) {
                KioskSoundFeedback.playError()
                postKioskStatus("T.C. Son 4 hane ve en az 4 haneli PIN girin.", success = false)
                return@launch
            }

            val now = System.currentTimeMillis()
            if (now < globalLockoutUntilEpoch) {
                val remSec = ((globalLockoutUntilEpoch - now) / 1000L).coerceAtLeast(1L)
                KioskSoundFeedback.playError()
                postKioskStatus("Çok fazla hatalı deneme. $remSec sn bekleyin.", success = false)
                return@launch
            }

            val tcLockUntil = lockoutUntilByTc4[cleanTc] ?: 0L
            if (now < tcLockUntil) {
                val remSec = ((tcLockUntil - now) / 1000L).coerceAtLeast(1L)
                KioskSoundFeedback.playError()
                postKioskStatus("Bu kayıt için güvenlik kilidi aktif ($remSec sn).", success = false)
                return@launch
            }

            val byTc = employeeDao.findActiveByTcLast4(cleanTc)
            val matched = byTc.filter { PinHasher.verify(cleanPin, it.pinHash) }

            if (matched.isEmpty()) {
                globalFailedAttempts++
                val tcAttempts = (failedAttemptsByTc4[cleanTc] ?: 0) + 1
                failedAttemptsByTc4[cleanTc] = tcAttempts
                if (tcAttempts >= 5) {
                    lockoutUntilByTc4[cleanTc] = now + 30_000L
                    failedAttemptsByTc4[cleanTc] = 0
                }
                if (globalFailedAttempts >= 15) {
                    globalLockoutUntilEpoch = now + 30_000L
                    globalFailedAttempts = 0
                }
                KioskSoundFeedback.playError()
                postKioskStatus("T.C. Son 4 veya PIN hatalı.", success = false)
                return@launch
            }

            failedAttemptsByTc4.remove(cleanTc)
            globalFailedAttempts = 0

            if (matched.size > 1) {
                _uiState.update { cur ->
                    cur.copy(
                        candidates = matched,
                        pendingExplicitEvent = explicitEvent,
                        statusMessage = "Aynı T.C. son 4 ve PIN eşleşti — Lütfen kartınıza dokunun",
                        statusMessageId = cur.statusMessageId + 1L,
                        lastActionSuccess = true
                    )
                }
                return@launch
            }

            recordEmployeeEvent(
                employee = matched.first(),
                authMethod = AuthMethod.TC4_PIN,
                explicitEvent = explicitEvent,
                bypassDoubleTapConfirm = false
            )
        }
    }

    fun confirmCandidateDirectly(employeeId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val emp = employeeDao.findActiveById(employeeId) ?: return@launch
            val explicit = _uiState.value.pendingExplicitEvent
            recordEmployeeEvent(
                employee = emp,
                authMethod = AuthMethod.TC4_PIN,
                explicitEvent = explicit,
                bypassDoubleTapConfirm = false
            )
        }
    }

    fun confirmDoubleTapOverride() {
        val req = _uiState.value.doubleTapPrompt ?: return
        _uiState.update { it.copy(doubleTapPrompt = null) }
        viewModelScope.launch(Dispatchers.IO) {
            recordEmployeeEvent(
                employee = req.employee,
                authMethod = req.authMethod,
                explicitEvent = req.proposedEventType,
                bypassDoubleTapConfirm = true
            )
        }
    }

    fun submitNfcTag(rawUid: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleanUid = rawUid.trim().uppercase()
            if (cleanUid.isEmpty()) return@launch

            if (NfcTagReader.isDynamicPhoneUid(cleanUid)) {
                KioskSoundFeedback.playError()
                postKioskStatus("Telefon NFC dinamik kimlik üretiyor; fiziksel kart okutun.", success = false)
                return@launch
            }

            val emp = employeeDao.findAnyByNfcTag(cleanUid)
            if (emp == null) {
                KioskSoundFeedback.playError()
                postKioskStatus("Tanımsız NFC kart ($cleanUid).", success = false)
                return@launch
            }
            if (!emp.isActive || emp.isDeleted) {
                KioskSoundFeedback.playError()
                auditDao.insert(
                    AuditLogEntity(
                        actorRole = "KIOSK",
                        targetTable = "employees",
                        targetId = emp.id.toString(),
                        action = "PASSIVE_CARD_ATTEMPT",
                        beforeSummary = null,
                        afterSummary = "Pasif personel NFC denemesi: ${emp.fullName} ($cleanUid)",
                        createdAtEpoch = System.currentTimeMillis()
                    )
                )
                postKioskStatus("Pasif personel kaydı (${emp.fullName}) — Geçiş yetkisi yok.", success = false)
                return@launch
            }

            recordEmployeeEvent(
                employee = emp,
                authMethod = AuthMethod.NFC,
                explicitEvent = null,
                bypassDoubleTapConfirm = false
            )
        }
    }

    fun submitQrOrBarcode(rawCode: String, explicitEvent: EventType?) {
        viewModelScope.launch(Dispatchers.IO) {
            val clean = QrBarcodeLookup.normalize(rawCode)
            if (clean.isEmpty()) return@launch

            val emp = QrBarcodeLookup.resolveAnyEmployee(employeeDao, clean)
            if (emp == null) {
                KioskSoundFeedback.playError()
                postKioskStatus("Geçersiz veya tanımsız QR / Barkod.", success = false)
                return@launch
            }
            if (!emp.isActive || emp.isDeleted) {
                KioskSoundFeedback.playError()
                auditDao.insert(
                    AuditLogEntity(
                        actorRole = "KIOSK",
                        targetTable = "employees",
                        targetId = emp.id.toString(),
                        action = "PASSIVE_QR_ATTEMPT",
                        beforeSummary = null,
                        afterSummary = "Pasif personel QR denemesi: ${emp.fullName}",
                        createdAtEpoch = System.currentTimeMillis()
                    )
                )
                postKioskStatus("Pasif personel kaydı (${emp.fullName}) — Geçiş yetkisi yok.", success = false)
                return@launch
            }

            recordEmployeeEvent(
                employee = emp,
                authMethod = AuthMethod.QR,
                explicitEvent = explicitEvent,
                bypassDoubleTapConfirm = false
            )
        }
    }

    fun queryKioskPersonalStatus(tcLast4: String, pin: String, selectedEmployeeId: Long? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val cfg = _integrationConfig.value
            if (!cfg.kioskLeaveBalanceQueryEnabled && !cfg.kioskAttendanceStatusQueryEnabled) {
                return@launch
            }
            val cleanTc = tcLast4.filter { it.isDigit() }.take(4)
            val cleanPin = pin.trim()
            if (cleanTc.length != 4 || cleanPin.length < 4) {
                KioskSoundFeedback.playError()
                postKioskStatus("Sorgulama için T.C. Son 4 ve PIN girin.", success = false)
                return@launch
            }
            val matched = employeeDao.findActiveByTcLast4(cleanTc).filter { PinHasher.verify(cleanPin, it.pinHash) }
            if (matched.isEmpty()) {
                KioskSoundFeedback.playError()
                postKioskStatus("T.C. Son 4 veya PIN hatalı.", success = false)
                return@launch
            }
            if (matched.size > 1 && selectedEmployeeId == null) {
                _uiState.update { it.copy(kioskQueryCandidates = matched) }
                return@launch
            }
            val emp = matched.firstOrNull { it.id == selectedEmployeeId } ?: matched.first()
            val ym = YearMonth.now()
            val startEpoch = ym.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val endEpoch = ym.atEndOfMonth().atTime(23, 59, 59).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val logs = logDao.getEmployeeLogsBetween(emp.id, startEpoch, endEpoch)
            val allSchedules = scheduleDao.getAllList()
            val schedule = allSchedules.firstOrNull { it.id == emp.shiftId }
                ?: allSchedules.firstOrNull { it.isDefault }
                ?: return@launch
            val allHols = holidayDao.getAllList()
            val empLeaves = leaveDao.getForEmployee(emp.id)

            val metrics = MonthlyReportCalculator.calculate(
                employeeId = emp.id,
                logs = logs,
                schedule = schedule,
                holidayDates = emptySet(),
                targetYearMonth = ym,
                employee = emp,
                holidayEntries = allHols,
                leaves = empLeaves,
                fixedBreakFeatureEnabled = cfg.fixedBreakDeductionEnabled,
                flexibleShiftFeatureEnabled = cfg.flexibleShiftFeatureEnabled,
                customRestDayEnabled = cfg.customRestDayEnabled,
                assignmentEndDateEnabled = cfg.assignmentEndDateEnabled
            )

            val workText = if (cfg.kioskAttendanceStatusQueryEnabled) {
                "${MonthlyReportCalculator.formatDurationHoursMinutes(metrics.totalNetWorkMinutes)} (${metrics.presentDaysCount} gün)"
            } else null
            val lateText = if (cfg.kioskAttendanceStatusQueryEnabled) {
                "${metrics.lateArrivalCount} kez"
            } else null
            val leaveText = if (cfg.kioskLeaveBalanceQueryEnabled) {
                "${metrics.remainingAnnualLeaveDays} gün"
            } else null

            _uiState.update { cur ->
                cur.copy(
                    kioskQueryCandidates = emptyList(),
                    kioskQueryResult = KioskStatusQueryResult(
                        id = System.currentTimeMillis(),
                        employeeName = emp.fullName,
                        department = emp.department,
                        totalWorkText = workText,
                        lateCountText = lateText,
                        remainingLeaveText = leaveText
                    )
                )
            }
        }
    }

    private suspend fun recordEmployeeEvent(
        employee: EmployeeEntity,
        authMethod: AuthMethod,
        explicitEvent: EventType?,
        bypassDoubleTapConfirm: Boolean
    ) = eventMutex.withLock {
        val ctx = getApplication<Application>()
        val cfg = _integrationConfig.value

        // Görev bitiş tarihi dolmuşsa pasife al
        if (cfg.assignmentEndDateEnabled && !employee.assignmentEndDate.isNullOrBlank()) {
            val endDate = runCatching { LocalDate.parse(employee.assignmentEndDate.trim()) }.getOrNull()
            if (endDate != null && LocalDate.now().isAfter(endDate)) {
                employeeDao.update(employee.copy(isActive = false, updatedAtEpoch = System.currentTimeMillis()))
                KioskSoundFeedback.playError()
                postKioskStatus("${employee.fullName} görev süresi dolduğu için pasif duruma alındı.", success = false)
                return@withLock
            }
        }

        // Elde Taşıma Modu Wi-Fi / GPS konum çiti kontrolü
        val geoCheck = KioskHardwareGuard.verifyHandheldLocation(ctx, _tabletUsageMode.value, cfg)
        if (!geoCheck.allowed) {
            KioskSoundFeedback.playError()
            postKioskStatus(geoCheck.message ?: "Kurum konumu doğrulanamadı.", success = false)
            return@withLock
        }

        val now = System.currentTimeMillis()
        val dedupKey = "${employee.id}_${explicitEvent?.name ?: "AUTO"}"
        if (dedupKey == lastSubmittedKey && (now - lastSubmittedEpoch) < 60_000L) {
            KioskSoundFeedback.playError()
            postKioskStatus("${employee.fullName}: 60 saniye içinde mükerrer kayıt engellendi.", success = false)
            return@withLock
        }

        // Son 16 saatteki açık oturumu çoklu kapı verisi dahil kontrol et
        val recentLast = logDao.getLastLogForEmployeeSince(employee.id, now - 16L * 60 * 60 * 1000L)
        val clockCheck = ClockSkewGuard.evaluate(now, recentLast?.timestampEpoch)
        if (clockCheck.isSuspicious) {
            KioskSoundFeedback.playError()
            postKioskStatus(clockCheck.reason ?: "Sistem saati hatası.", success = false)
            return@withLock
        }

        val resolvedEvent = explicitEvent ?: when (recentLast?.eventType) {
            EventType.IN -> EventType.OUT
            EventType.BREAK_START -> EventType.BREAK_END
            EventType.TASK_OUT -> EventType.TASK_IN
            EventType.BREAK_END, EventType.TASK_IN -> EventType.OUT
            EventType.OUT, null -> EventType.IN
        }

        // Minimum geçiş aralığı / bilinçsiz çift okutma koruması
        if (!bypassDoubleTapConfirm && explicitEvent == null && cfg.doubleTapGuardEnabled && recentLast != null) {
            val diffMins = (now - recentLast.timestampEpoch) / 60_000L
            val minGuard = cfg.doubleTapGuardMinutes.coerceAtLeast(1)
            if (recentLast.eventType == EventType.IN && resolvedEvent == EventType.OUT && diffMins < minGuard) {
                _uiState.update {
                    it.copy(
                        doubleTapPrompt = DoubleTapConfirmRequest(
                            employee = employee,
                            authMethod = authMethod,
                            proposedEventType = EventType.OUT,
                            minutesSinceLastLog = diffMins.coerceAtLeast(1L)
                        ),
                        candidates = emptyList(),
                        pendingExplicitEvent = null
                    )
                }
                return@withLock
            }
        }

        val newUuid = UUID.randomUUID().toString()
        val entry = AttendanceLogEntity(
            logUuid = newUuid,
            employeeId = employee.id,
            eventType = resolvedEvent,
            timestampEpoch = now,
            authMethod = authMethod,
            syncStatus = SyncStatus.PENDING,
            gateLabel = cfg.gateLabel.trim()
        )
        val rowId = logDao.insertIgnoreDuplicate(entry)
        if (rowId <= 0L) return@withLock

        database.forceWalCheckpoint()
        lastSubmittedKey = dedupKey
        lastSubmittedEpoch = now

        val timeText = Instant.ofEpochMilli(now)
            .atZone(ZoneId.systemDefault())
            .toLocalTime()
            .format(DateTimeFormatter.ofPattern("HH:mm"))

        val actionLabel = when (resolvedEvent) {
            EventType.IN -> "GİRİŞ"
            EventType.OUT -> "ÇIKIŞ"
            EventType.BREAK_START -> "MOLA BAŞLANGIÇ"
            EventType.BREAK_END -> "MOLA BİTİŞ"
            EventType.TASK_OUT -> "GÖREVLİ ÇIKIŞ"
            EventType.TASK_IN -> "GÖREV DÖNÜŞ"
        }

        KioskSoundFeedback.speakGreetingOrBeep(ctx, cfg.ttsGreetingEnabled, employee.fullName, resolvedEvent)

        val banner = if (cfg.prominentConfirmCardEnabled) {
            ProminentConfirmBanner(
                id = now,
                fullName = employee.fullName,
                department = employee.department,
                eventType = resolvedEvent,
                timeText = timeText,
                gateLabel = cfg.gateLabel.trim()
            )
        } else null

        val extraWarn = geoCheck.message?.let { " ($it)" } ?: ""
        _uiState.update { cur ->
            cur.copy(
                statusMessage = "${employee.fullName} — $actionLabel ($timeText)$extraWarn",
                statusMessageId = cur.statusMessageId + 1L,
                lastActionSuccess = true,
                candidates = emptyList(),
                pendingExplicitEvent = null,
                prominentConfirm = banner
            )
        }

        // Ön kamera kanıt fotoğrafı ve arka plan Google Sheets aktarımı
        backgroundScope.launch {
            if (cfg.frontCameraProofEnabled && (authMethod == AuthMethod.TC4_PIN || authMethod == AuthMethod.QR)) {
                val proofPath = EmployeePhotoCapture.captureSilentFrontProof(ctx, employee.id)
                if (!proofPath.isNullOrBlank()) {
                    val savedLog = logDao.findByUuid(newUuid)
                    if (savedLog != null) {
                        logDao.update(savedLog.copy(photoPath = proofPath))
                    }
                }
            }
            if (cfg.webhookUrl.isNotBlank()) {
                performSyncInternal(silent = true)
            }
        }
    }

    fun loginRole(role: UserRole, pin: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleanPin = pin.trim()
            val cred = credentialDao.getByRole(role.name)
            if (cred != null && PinHasher.verify(cleanPin, cred.pinHash)) {
                _uiState.update {
                    it.copy(
                        activeRole = role,
                        adminFailedAttempts = 0
                    )
                }
                postRoleMessage("${if (role == UserRole.ADMIN) "Yönetici" else "İK Yetkilisi"} oturumu açıldı.")
            } else {
                val nextFails = if (role == UserRole.ADMIN) _uiState.value.adminFailedAttempts + 1 else _uiState.value.adminFailedAttempts
                _uiState.update { it.copy(adminFailedAttempts = nextFails) }
                postRoleMessage("Hatalı yetkili PIN kodu.")
            }
        }
    }

    fun recoverAdminPinWithPuk(pukInput: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val savedPuk = _integrationConfig.value.emergencyPukCode
            if (savedPuk.isNotBlank() && pukInput.trim() == savedPuk) {
                val now = System.currentTimeMillis()
                credentialDao.upsert(RoleCredentialEntity(UserRole.ADMIN.name, PinHasher.hash("9999"), now))
                auditDao.insert(
                    AuditLogEntity(
                        actorRole = "PUK_RECOVERY",
                        targetTable = "role_credentials",
                        targetId = "ADMIN",
                        action = "ADMIN_PIN_RESET",
                        beforeSummary = null,
                        afterSummary = "Acil durum PUK kodu ile Yönetici PIN sıfırlandı",
                        createdAtEpoch = now
                    )
                )
                _uiState.update { it.copy(adminFailedAttempts = 0) }
                postRoleMessage("Yönetici PIN kodu 9999 olarak sıfırlandı. Şimdi giriş yapabilirsiniz.")
            } else {
                postRoleMessage("Geçersiz Acil Durum Kurtarma Kodu (PUK).")
            }
        }
    }

    fun logoutRole() {
        _uiState.update { it.copy(activeRole = null) }
    }

    fun logoutDueToInactivity() {
        _uiState.update {
            it.copy(
                activeRole = null,
                statusMessage = "Yetkili oturumu 3 dakika hareketsizlik nedeniyle kapatıldı.",
                statusMessageId = it.statusMessageId + 1L,
                lastActionSuccess = true
            )
        }
    }

    fun onNfcTagScannedInPortal(uidHex: String) {
        val clean = uidHex.trim().uppercase()
        if (NfcTagReader.isDynamicPhoneUid(clean)) {
            postRoleMessage("Telefon NFC dinamik kimlik ($clean) üretiyor; fiziksel NFC kart okutun.")
            return
        }
        _pendingNfcAssignUid.value = clean
        postRoleMessage("NFC Kart Okundu: $clean")
    }

    fun consumePendingNfcAssignUid() {
        _pendingNfcAssignUid.value = null
    }

    fun addDepartment(rawName: String) {
        val norm = BackupManager.normalizeDepartmentName(rawName)
        if (norm.isEmpty()) return
        val updated = (_departments.value + norm).distinct()
        _departments.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            settingDao.upsert(AppSettingEntity("departments_list", updated.joinToString("|")))
            postRoleMessage("Birim eklendi: $norm")
        }
    }

    fun removeDepartment(name: String) {
        if (_departments.value.size <= 1) {
            postRoleMessage("En az bir birim tanımlı kalmalıdır.")
            return
        }
        val updated = _departments.value.filterNot { it.equals(name, ignoreCase = true) }
        _departments.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            settingDao.upsert(AppSettingEntity("departments_list", updated.joinToString("|")))
            postRoleMessage("Birim silindi: $name")
        }
    }

    fun addEmployeeWithPhoto(
        tcLast4: String,
        pin: String,
        fullName: String,
        department: String,
        shiftId: Long,
        photoPath: String?,
        nfcTagId: String?,
        qrCode: String?,
        annualLeaveAllowanceDays: Int = 14,
        customRestDay: Int = 0,
        assignmentEndDate: String? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleanTc = tcLast4.filter { it.isDigit() }.take(4)
            val cleanPin = pin.trim()
            val cleanName = fullName.trim()
            val cleanDept = BackupManager.normalizeDepartmentName(department).ifEmpty { "Genel" }
            val cleanNfc = nfcTagId?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
            val cleanQr = qrCode?.trim()?.takeIf { it.isNotEmpty() }
            val cleanEndDate = assignmentEndDate?.trim()?.takeIf {
                it.isNotEmpty() && runCatching { LocalDate.parse(it) }.isSuccess
            }

            if (cleanName.isEmpty() || cleanTc.length != 4 || cleanPin.length < 4) {
                postRoleMessage("Ad Soyad, 4 haneli T.C. Son 4 ve en az 4 haneli PIN zorunludur.")
                return@launch
            }
            if (cleanNfc != null && NfcTagReader.isDynamicPhoneUid(cleanNfc)) {
                postRoleMessage("Telefon NFC dinamik kimliği kaydedilemez; fiziksel kart kullanın.")
                return@launch
            }

            val defaultShift = scheduleDao.getDefault()?.id ?: 1L
            val resolvedShiftId = if (shiftId > 0L) shiftId else defaultShift
            val now = System.currentTimeMillis()
            val actor = _uiState.value.activeRole?.name ?: "HR"

            val res = runCatching {
                employeeDao.insert(
                    EmployeeEntity(
                        tcLast4 = cleanTc,
                        pinHash = PinHasher.hash(cleanPin),
                        fullName = cleanName,
                        department = cleanDept,
                        shiftId = resolvedShiftId,
                        photoPath = photoPath,
                        nfcTagId = cleanNfc,
                        qrCode = cleanQr,
                        isActive = true,
                        createdAtEpoch = now,
                        annualLeaveAllowanceDays = annualLeaveAllowanceDays.coerceIn(0, 90),
                        customRestDay = customRestDay.coerceIn(0, 7),
                        assignmentEndDate = cleanEndDate,
                        updatedAtEpoch = now
                    )
                )
            }
            if (res.isSuccess) {
                auditDao.insert(
                    AuditLogEntity(
                        actorRole = actor,
                        targetTable = "employees",
                        targetId = res.getOrDefault(0L).toString(),
                        action = "CREATE_EMPLOYEE",
                        beforeSummary = null,
                        afterSummary = "$cleanName ($cleanDept)",
                        createdAtEpoch = now
                    )
                )
                postRoleMessage("Personel kaydedildi: $cleanName")
            } else {
                postRoleMessage("Kayıt hatası: NFC kart veya QR kodu başka bir personelde kayıtlı olabilir.")
            }
        }
    }

    fun updateEmployee(
        id: Long,
        fullName: String,
        tcLast4: String,
        department: String,
        newPin: String?,
        photoPath: String?,
        nfcTagId: String?,
        qrCode: String?,
        isActive: Boolean,
        shiftId: Long? = null,
        annualLeaveAllowanceDays: Int? = null,
        customRestDay: Int? = null,
        assignmentEndDate: String? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = employeeDao.findById(id) ?: return@launch
            val cleanTc = tcLast4.filter { it.isDigit() }.take(4)
            val cleanName = fullName.trim()
            if (cleanName.isEmpty() || cleanTc.length != 4) {
                postRoleMessage("Ad Soyad ve 4 haneli T.C. Son 4 zorunludur.")
                return@launch
            }
            val cleanNfc = nfcTagId?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
            if (cleanNfc != null && NfcTagReader.isDynamicPhoneUid(cleanNfc)) {
                postRoleMessage("Telefon NFC dinamik kimliği kaydedilemez.")
                return@launch
            }

            // NFC başka personelde ise uyarı ver
            if (cleanNfc != null) {
                val holder = employeeDao.findAnyByNfcTag(cleanNfc)
                if (holder != null && holder.id != id) {
                    postRoleMessage("Bu NFC kart (${cleanNfc}) şu an '${holder.fullName}' üzerinde kayıtlı. Devretmek için 'Kartı Devret' butonunu kullanın.")
                    return@launch
                }
            }

            val cleanQr = qrCode?.trim()?.takeIf { it.isNotEmpty() }
            val updatedPinHash = if (!newPin.isNullOrBlank() && newPin.trim().length >= 4) {
                PinHasher.hash(newPin.trim())
            } else {
                existing.pinHash
            }
            val cleanEndDate = assignmentEndDate?.trim()?.takeIf {
                it.isNotEmpty() && runCatching { LocalDate.parse(it) }.isSuccess
            }
            val now = System.currentTimeMillis()
            val actor = _uiState.value.activeRole?.name ?: "HR"

            val res = runCatching {
                employeeDao.update(
                    existing.copy(
                        fullName = cleanName,
                        tcLast4 = cleanTc,
                        department = BackupManager.normalizeDepartmentName(department).ifEmpty { existing.department },
                        pinHash = updatedPinHash,
                        photoPath = photoPath ?: existing.photoPath,
                        nfcTagId = cleanNfc,
                        qrCode = cleanQr,
                        isActive = isActive,
                        shiftId = shiftId?.takeIf { it > 0L } ?: existing.shiftId,
                        annualLeaveAllowanceDays = annualLeaveAllowanceDays ?: existing.annualLeaveAllowanceDays,
                        customRestDay = customRestDay ?: existing.customRestDay,
                        assignmentEndDate = cleanEndDate,
                        updatedAtEpoch = now
                    )
                )
            }
            if (res.isSuccess) {
                auditDao.insert(
                    AuditLogEntity(
                        actorRole = actor,
                        targetTable = "employees",
                        targetId = id.toString(),
                        action = "UPDATE_EMPLOYEE",
                        beforeSummary = existing.fullName,
                        afterSummary = "$cleanName (Aktif: $isActive)",
                        createdAtEpoch = now
                    )
                )
                postRoleMessage("Personel güncellendi: $cleanName")
            } else {
                postRoleMessage("Güncelleme başarısız: QR kodu başka bir personelde kullanılıyor olabilir.")
            }
        }
    }

    fun transferNfcTagToEmployee(targetEmployeeId: Long, uidHex: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val clean = uidHex.trim().uppercase()
            if (clean.isEmpty() || NfcTagReader.isDynamicPhoneUid(clean)) {
                postRoleMessage("Geçerli bir fiziksel NFC kart UID okutun.")
                return@launch
            }
            val now = System.currentTimeMillis()
            val ok = employeeDao.transferNfcTag(targetEmployeeId, clean, now)
            if (ok) {
                val target = employeeDao.findById(targetEmployeeId)
                auditDao.insert(
                    AuditLogEntity(
                        actorRole = _uiState.value.activeRole?.name ?: "HR",
                        targetTable = "employees",
                        targetId = targetEmployeeId.toString(),
                        action = "TRANSFER_NFC_TAG",
                        beforeSummary = null,
                        afterSummary = "NFC $clean -> ${target?.fullName}",
                        createdAtEpoch = now
                    )
                )
                postRoleMessage("NFC kart (${clean}) ${target?.fullName} üzerine devredildi.")
            } else {
                postRoleMessage("NFC kart devri tamamlanamadı.")
            }
        }
    }

    fun addManualAttendanceLog(
        employeeId: Long,
        eventType: EventType,
        dateIso: String,
        timeHm: String,
        note: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val date = runCatching { LocalDate.parse(dateIso.trim()) }.getOrNull()
            val normTime = com.personeltakip.app.ui.components.normalizeClockTime(timeHm)
            val time = normTime?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
            if (date == null || time == null) {
                postRoleMessage("Tarih (YYYY-AA-GG) ve Saat (SS:DD) formatını kontrol edin.")
                return@launch
            }
            val epoch = LocalDateTime.of(date, time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val now = System.currentTimeMillis()
            val actor = _uiState.value.activeRole?.name ?: "HR"

            logDao.insertIgnoreDuplicate(
                AttendanceLogEntity(
                    logUuid = UUID.randomUUID().toString(),
                    employeeId = employeeId,
                    eventType = eventType,
                    timestampEpoch = epoch,
                    authMethod = AuthMethod.MANUAL,
                    syncStatus = SyncStatus.PENDING,
                    isManualOverride = true,
                    notes = note.trim().ifEmpty { "Manuel kayıt ($actor)" },
                    gateLabel = _integrationConfig.value.gateLabel
                )
            )
            database.forceWalCheckpoint()
            auditDao.insert(
                AuditLogEntity(
                    actorRole = actor,
                    targetTable = "attendance_logs",
                    targetId = employeeId.toString(),
                    action = "MANUAL_LOG_${eventType.name}",
                    beforeSummary = null,
                    afterSummary = "$dateIso $normTime (${note.trim()})",
                    createdAtEpoch = now
                )
            )
            postRoleMessage("Manuel hareket kaydedildi ($dateIso $normTime).")
        }
    }

    fun approveAutoClosedLog(logId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val target = recentLogs.value.firstOrNull { it.id == logId } ?: return@launch
            logDao.update(target.copy(autoCloseApproved = true))
            auditDao.insert(
                AuditLogEntity(
                    actorRole = _uiState.value.activeRole?.name ?: "HR",
                    targetTable = "attendance_logs",
                    targetId = logId.toString(),
                    action = "APPROVE_AUTO_CLOSE",
                    beforeSummary = "Otomatik kapanan çıkış",
                    afterSummary = "Onaylandı",
                    createdAtEpoch = System.currentTimeMillis()
                )
            )
            postRoleMessage("Otomatik kapatılan vardiya kaydı onaylandı.")
        }
    }

    fun updateDefaultSchedule(
        workDaysMask: Int,
        shiftStartMinutes: Int,
        shiftEndMinutes: Int,
        graceMinutes: Int,
        breakTrackingEnabled: Boolean,
        isFlexibleShift: Boolean = false,
        targetDailyMinutes: Int = 480,
        fixedBreakMinutes: Int = 0,
        autoCloseMinutes: Int = 0
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            if (!isFlexibleShift && shiftStartMinutes == shiftEndMinutes) {
                postRoleMessage("Vardiya başlangıç ve bitiş saati aynı olamaz.")
                return@launch
            }
            val now = System.currentTimeMillis()
            val existing = scheduleDao.getDefault()
            if (existing != null) {
                scheduleDao.update(
                    existing.copy(
                        workDaysMask = workDaysMask,
                        shiftStartMinutes = shiftStartMinutes,
                        shiftEndMinutes = shiftEndMinutes,
                        graceMinutes = graceMinutes.coerceIn(0, 120),
                        breakTrackingEnabled = breakTrackingEnabled,
                        isFlexibleShift = isFlexibleShift,
                        targetDailyMinutes = targetDailyMinutes.coerceIn(60, 960),
                        fixedBreakMinutes = fixedBreakMinutes.coerceIn(0, 180),
                        autoCloseMinutes = autoCloseMinutes.coerceIn(0, 1440),
                        updatedAtEpoch = now
                    )
                )
            } else {
                scheduleDao.insert(
                    WorkScheduleEntity(
                        name = "Standart Mesai",
                        workDaysMask = workDaysMask,
                        shiftStartMinutes = shiftStartMinutes,
                        shiftEndMinutes = shiftEndMinutes,
                        graceMinutes = graceMinutes,
                        breakTrackingEnabled = breakTrackingEnabled,
                        isDefault = true,
                        isFlexibleShift = isFlexibleShift,
                        targetDailyMinutes = targetDailyMinutes,
                        fixedBreakMinutes = fixedBreakMinutes,
                        autoCloseMinutes = autoCloseMinutes,
                        updatedAtEpoch = now
                    )
                )
            }
            postRoleMessage("Mesai ve vardiya kuralları kaydedildi.")
        }
    }

    fun saveCustomSchedule(
        id: Long = 0L,
        name: String,
        workDaysMask: Int,
        shiftStartMinutes: Int,
        shiftEndMinutes: Int,
        graceMinutes: Int,
        breakTrackingEnabled: Boolean,
        isFlexibleShift: Boolean,
        targetDailyMinutes: Int,
        fixedBreakMinutes: Int,
        autoCloseMinutes: Int
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleanName = name.trim()
            if (cleanName.isEmpty()) {
                postRoleMessage("Vardiya adı boş bırakılamaz.")
                return@launch
            }
            if (!isFlexibleShift && shiftStartMinutes == shiftEndMinutes) {
                postRoleMessage("Vardiya başlangıç ve bitiş saati aynı olamaz.")
                return@launch
            }
            val now = System.currentTimeMillis()
            val existing = if (id > 0L) scheduleDao.getById(id) else null
            if (existing != null) {
                scheduleDao.update(
                    existing.copy(
                        name = cleanName,
                        workDaysMask = workDaysMask,
                        shiftStartMinutes = shiftStartMinutes,
                        shiftEndMinutes = shiftEndMinutes,
                        graceMinutes = graceMinutes.coerceIn(0, 120),
                        breakTrackingEnabled = breakTrackingEnabled,
                        isFlexibleShift = isFlexibleShift,
                        targetDailyMinutes = targetDailyMinutes.coerceIn(60, 960),
                        fixedBreakMinutes = fixedBreakMinutes.coerceIn(0, 180),
                        autoCloseMinutes = autoCloseMinutes.coerceIn(0, 1440),
                        updatedAtEpoch = now
                    )
                )
                postRoleMessage("Vardiya güncellendi: $cleanName")
            } else {
                scheduleDao.insert(
                    WorkScheduleEntity(
                        name = cleanName,
                        workDaysMask = workDaysMask,
                        shiftStartMinutes = shiftStartMinutes,
                        shiftEndMinutes = shiftEndMinutes,
                        graceMinutes = graceMinutes.coerceIn(0, 120),
                        breakTrackingEnabled = breakTrackingEnabled,
                        isDefault = false,
                        isFlexibleShift = isFlexibleShift,
                        targetDailyMinutes = targetDailyMinutes.coerceIn(60, 960),
                        fixedBreakMinutes = fixedBreakMinutes.coerceIn(0, 180),
                        autoCloseMinutes = autoCloseMinutes.coerceIn(0, 1440),
                        updatedAtEpoch = now
                    )
                )
                postRoleMessage("Yeni vardiya eklendi: $cleanName")
            }
        }
    }

    fun deleteCustomSchedule(scheduleId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val target = scheduleDao.getById(scheduleId) ?: return@launch
            if (target.isDefault) {
                postRoleMessage("Varsayılan ana vardiya silinemez.")
                return@launch
            }
            val assignedCount = employeeDao.countActiveByShiftId(scheduleId)
            if (assignedCount > 0) {
                postRoleMessage("Bu vardiyaya atanmış $assignedCount aktif personel var; önce personellerin vardiyasını değiştirin.")
                return@launch
            }
            scheduleDao.update(target.copy(isDeleted = true, updatedAtEpoch = System.currentTimeMillis()))
            postRoleMessage("Vardiya silindi: ${target.name}")
        }
    }

    fun addBulkHolidays(rawText: String, type: HolidayType, isHalfDay: Boolean = false, halfDayEndMinutes: Int = 780) {
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val entries = rawText.lines().mapNotNull { line ->
                val clean = line.trim()
                if (clean.isEmpty()) return@mapNotNull null
                val parts = clean.split(Regex("\\s+"), limit = 2)
                val date = runCatching { LocalDate.parse(parts[0].trim()) }.getOrNull() ?: return@mapNotNull null
                val label = parts.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() } ?: "Resmi Tatil"
                HolidayEntryEntity(
                    holidayDate = date.toString(),
                    holidayType = type,
                    label = label,
                    isHalfDay = isHalfDay,
                    source = HolidaySource.MANUAL_BULK,
                    isSample = false,
                    halfDayEndMinutes = halfDayEndMinutes,
                    updatedAtEpoch = now
                )
            }
            if (entries.isEmpty()) {
                postRoleMessage("Geçerli tarih bulunamadı (Örnek: 2026-10-28 Cumhuriyet Bayramı Arifesi).")
                return@launch
            }
            holidayDao.insertAll(entries)
            postRoleMessage("${entries.size} adet tatil kaydı eklendi.")
        }
    }

    fun deleteHoliday(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            holidayDao.deleteById(id)
            postRoleMessage("Tatil kaydı silindi.")
        }
    }

    fun addLeaveEntry(
        employeeId: Long,
        leaveType: LeaveType,
        startDateIso: String,
        endDateIso: String,
        startMinutes: Int = 0,
        endMinutes: Int = 0,
        note: String = ""
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val sDate = runCatching { LocalDate.parse(startDateIso.trim()) }.getOrNull()
            val eDate = runCatching { LocalDate.parse(endDateIso.trim()) }.getOrNull() ?: sDate
            if (sDate == null || eDate == null || eDate.isBefore(sDate)) {
                postRoleMessage("Geçerli başlangıç ve bitiş tarihi girin (YYYY-AA-GG).")
                return@launch
            }
            if (leaveType == LeaveType.HOURLY_EXCUSE && startMinutes == endMinutes) {
                postRoleMessage("Saatlik mazeret izninde başlangıç ve bitiş saati farklı olmalıdır.")
                return@launch
            }
            val now = System.currentTimeMillis()
            val actor = _uiState.value.activeRole?.name ?: "HR"
            leaveDao.insert(
                LeaveEntryEntity(
                    leaveUuid = UUID.randomUUID().toString(),
                    employeeId = employeeId,
                    leaveType = leaveType,
                    startDate = sDate.toString(),
                    endDate = if (leaveType == LeaveType.HOURLY_EXCUSE) sDate.toString() else eDate.toString(),
                    startMinutes = startMinutes,
                    endMinutes = endMinutes,
                    note = note.trim(),
                    createdByRole = actor,
                    updatedAtEpoch = now
                )
            )
            auditDao.insert(
                AuditLogEntity(
                    actorRole = actor,
                    targetTable = "leave_entries",
                    targetId = employeeId.toString(),
                    action = "CREATE_LEAVE_${leaveType.name}",
                    beforeSummary = null,
                    afterSummary = "${leaveType.displayLabel}: $sDate - $eDate",
                    createdAtEpoch = now
                )
            )
            postRoleMessage("${leaveType.displayLabel} kaydedildi.")
        }
    }

    fun deleteLeaveEntry(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            leaveDao.softDeleteById(id, System.currentTimeMillis())
            postRoleMessage("İzin / rapor kaydı silindi.")
        }
    }

    /**
     * İK + Yönetici ortak ayarlanabilen modüller (Çoklu vardiya, esnek mesai, sabit mola, otomatik kapatma,
     * özel hafta tatili, görev bitiş tarihi, sesli karşılama ve Kiosk duyuru bandı).
     */
    fun saveHrOperationalFeatureToggles(
        multiShiftEnabled: Boolean,
        flexibleShiftFeatureEnabled: Boolean,
        fixedBreakDeductionEnabled: Boolean,
        autoShiftCloseEnabled: Boolean,
        autoShiftCloseHours: Int,
        customRestDayEnabled: Boolean,
        assignmentEndDateEnabled: Boolean,
        ttsGreetingEnabled: Boolean,
        kioskAnnouncementEnabled: Boolean,
        kioskAnnouncementText: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = _integrationConfig.value.copy(
                multiShiftEnabled = multiShiftEnabled,
                flexibleShiftFeatureEnabled = flexibleShiftFeatureEnabled,
                fixedBreakDeductionEnabled = fixedBreakDeductionEnabled,
                autoShiftCloseEnabled = autoShiftCloseEnabled,
                autoShiftCloseHours = autoShiftCloseHours.coerceIn(6, 24),
                customRestDayEnabled = customRestDayEnabled,
                assignmentEndDateEnabled = assignmentEndDateEnabled,
                ttsGreetingEnabled = ttsGreetingEnabled,
                kioskAnnouncementEnabled = kioskAnnouncementEnabled,
                kioskAnnouncementText = kioskAnnouncementText.trim()
            )
            persistIntegrationConfig(updated)
            _integrationConfig.value = updated
            auditDao.insert(
                AuditLogEntity(
                    actorRole = _uiState.value.activeRole?.name ?: "HR",
                    targetTable = "app_settings",
                    targetId = "HR_MODULES",
                    action = "UPDATE_HR_FEATURES",
                    beforeSummary = null,
                    afterSummary = "Vardiya=${multiShiftEnabled}, Duyuru=${kioskAnnouncementEnabled}",
                    createdAtEpoch = System.currentTimeMillis()
                )
            )
            postRoleMessage("İK modül ve duyuru ayarları kaydedildi.")
        }
    }

    /**
     * Tüm sistem ayarları (Yalnızca ADMIN yetkisiyle çalışır).
     */
    fun saveAdminIntegrationConfig(cfg: IntegrationConfig) {
        if (!requireAdminRole("SAVE_ADMIN_CONFIG")) return
        viewModelScope.launch(Dispatchers.IO) {
            val safeCfg = cfg.copy(
                emergencyPukCode = cfg.emergencyPukCode.ifBlank { _integrationConfig.value.emergencyPukCode }
            )
            persistIntegrationConfig(safeCfg)
            _integrationConfig.value = safeCfg
            auditDao.insert(
                AuditLogEntity(
                    actorRole = UserRole.ADMIN.name,
                    targetTable = "app_settings",
                    targetId = "ADMIN_CONFIG",
                    action = "UPDATE_ALL_SETTINGS",
                    beforeSummary = null,
                    afterSummary = "Kapı: ${safeCfg.gateLabel}, Kilit: ${safeCfg.kioskLockTaskEnabled}",
                    createdAtEpoch = System.currentTimeMillis()
                )
            )
            postRoleMessage("Tüm sistem ayarları kaydedildi.")
        }
    }

    private suspend fun persistIntegrationConfig(cfg: IntegrationConfig) {
        val pairs = listOf(
            "institution_name" to cfg.institutionName.trim().ifEmpty { "KURUMSAL PDKS" },
            "institution_logo_path" to cfg.institutionLogoPath.trim(),
            "sheets_webhook_url" to cfg.webhookUrl.trim(),
            "admin_email" to cfg.adminEmail.trim(),
            "holiday_api_url" to cfg.holidayApiUrl.trim(),
            "ai_mode" to cfg.aiMode.name,
            "external_ai_endpoint" to cfg.externalAiEndpoint.trim(),
            "external_ai_api_key" to cfg.externalAiApiKey.trim(),
            "gate_label" to cfg.gateLabel.trim().ifEmpty { "Ana Kapı" },
            "multi_gate_sheets_sync_enabled" to cfg.multiGateSheetsSyncEnabled.toString(),
            "multi_shift_enabled" to cfg.multiShiftEnabled.toString(),
            "flexible_shift_feature_enabled" to cfg.flexibleShiftFeatureEnabled.toString(),
            "fixed_break_deduction_enabled" to cfg.fixedBreakDeductionEnabled.toString(),
            "auto_shift_close_enabled" to cfg.autoShiftCloseEnabled.toString(),
            "auto_shift_close_hours" to cfg.autoShiftCloseHours.toString(),
            "custom_rest_day_enabled" to cfg.customRestDayEnabled.toString(),
            "assignment_end_date_enabled" to cfg.assignmentEndDateEnabled.toString(),
            "tts_greeting_enabled" to cfg.ttsGreetingEnabled.toString(),
            "kiosk_announcement_enabled" to cfg.kioskAnnouncementEnabled.toString(),
            "kiosk_announcement_text" to cfg.kioskAnnouncementText.trim(),
            "front_camera_proof_enabled" to cfg.frontCameraProofEnabled.toString(),
            "kiosk_lock_task_enabled" to cfg.kioskLockTaskEnabled.toString(),
            "prominent_confirm_card_enabled" to cfg.prominentConfirmCardEnabled.toString(),
            "kiosk_leave_balance_query_enabled" to cfg.kioskLeaveBalanceQueryEnabled.toString(),
            "kiosk_attendance_status_query_enabled" to cfg.kioskAttendanceStatusQueryEnabled.toString(),
            "burn_in_saver_enabled" to cfg.burnInSaverEnabled.toString(),
            "burn_in_idle_seconds" to cfg.burnInIdleSeconds.toString(),
            "double_tap_guard_enabled" to cfg.doubleTapGuardEnabled.toString(),
            "double_tap_guard_minutes" to cfg.doubleTapGuardMinutes.toString(),
            "handheld_geofence_enabled" to cfg.handheldGeofenceEnabled.toString(),
            "allowed_wifi_ssid" to cfg.allowedWifiSsid.trim(),
            "geofence_lat" to cfg.geofenceLat.toString(),
            "geofence_lon" to cfg.geofenceLon.toString(),
            "geofence_radius_meters" to cfg.geofenceRadiusMeters.toString(),
            "external_scanner_mode_enabled" to cfg.externalScannerModeEnabled.toString(),
            "auto_night_backup_enabled" to cfg.autoNightBackupEnabled.toString(),
            "auto_night_backup_hour" to cfg.autoNightBackupHour.toString(),
            "boot_auto_start_enabled" to cfg.bootAutoStartEnabled.toString(),
            "power_thermal_monitor_enabled" to cfg.powerThermalMonitorEnabled.toString()
        )
        pairs.forEach { (k, v) -> settingDao.upsert(AppSettingEntity(k, v)) }
    }

    fun changeRolePin(role: UserRole, newPin: String) {
        if (!requireAdminRole("CHANGE_ROLE_PIN")) return
        viewModelScope.launch(Dispatchers.IO) {
            val clean = newPin.trim()
            if (clean.length < 4) {
                postRoleMessage("Yeni PIN en az 4 haneli olmalıdır.")
                return@launch
            }
            val now = System.currentTimeMillis()
            credentialDao.upsert(RoleCredentialEntity(role.name, PinHasher.hash(clean), now))
            auditDao.insert(
                AuditLogEntity(
                    actorRole = UserRole.ADMIN.name,
                    targetTable = "role_credentials",
                    targetId = role.name,
                    action = "CHANGE_PIN",
                    beforeSummary = null,
                    afterSummary = "${role.name} şifresi güncellendi",
                    createdAtEpoch = now
                )
            )
            postRoleMessage("${if (role == UserRole.ADMIN) "Yönetici" else "İK Yetkilisi"} PIN kodu güncellendi.")
        }
    }

    fun setTabletUsageMode(mode: TabletUsageMode) {
        if (!requireAdminRole("SET_TABLET_MODE")) return
        _tabletUsageMode.value = mode
        viewModelScope.launch(Dispatchers.IO) {
            settingDao.upsert(AppSettingEntity("tablet_usage_mode", mode.name))
        }
    }

    fun setLightTheme(light: Boolean) {
        _isLightTheme.value = light
        viewModelScope.launch(Dispatchers.IO) {
            settingDao.upsert(AppSettingEntity("ui_light_theme", light.toString()))
        }
    }

    fun syncToGoogleSheets() {
        viewModelScope.launch(Dispatchers.IO) {
            performSyncInternal(silent = false)
        }
    }

    private suspend fun performSyncInternal(silent: Boolean) {
        val cfg = _integrationConfig.value
        val empMap = employeeDao.getAllIncludingDeleted().associateBy { it.id }
        val result = GoogleSheetsSyncClient.syncPendingLogs(
            webhookUrl = cfg.webhookUrl,
            adminEmail = cfg.adminEmail,
            logDao = logDao,
            employeesById = empMap,
            gateLabel = cfg.gateLabel,
            multiGateEnabled = cfg.multiGateSheetsSyncEnabled,
            employeeDao = employeeDao,
            scheduleDao = scheduleDao,
            holidayDao = holidayDao,
            leaveDao = leaveDao,
            settingDao = settingDao
        )
        _syncDiagnostic.value = result
        if (result.serverTimestampEpoch > 0L) {
            val skew = ClockSkewGuard.evaluateServerOffset(System.currentTimeMillis(), result.serverTimestampEpoch)
            _serverClockWarning.value = if (skew.isSuspicious) skew.reason else null
        }
        if (!silent) {
            postRoleMessage(result.statusSummary)
        }
    }

    fun refreshMonthlyRows(yearMonth: YearMonth) {
        viewModelScope.launch(Dispatchers.IO) {
            val cfg = _integrationConfig.value
            val allEmps = employeeDao.getAllList()
            val allSchedules = scheduleDao.getAllList()
            val defaultSched = allSchedules.firstOrNull { it.isDefault } ?: allSchedules.firstOrNull() ?: return@launch
            val schedMap = allSchedules.associateBy { it.id }
            val allHols = holidayDao.getAllList()
            val allLeaves = leaveDao.getAllList()

            val startEpoch = yearMonth.atDay(1).minusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val endEpoch = yearMonth.atEndOfMonth().plusDays(1).atTime(23, 59, 59).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val periodLogs = logDao.getAllLogsBetween(startEpoch, endEpoch)
            val logsByEmp = periodLogs.groupBy { it.employeeId }

            val rows = allEmps.map { emp ->
                val empSched = if (cfg.multiShiftEnabled) (schedMap[emp.shiftId] ?: defaultSched) else defaultSched
                val metrics = MonthlyReportCalculator.calculate(
                    employeeId = emp.id,
                    logs = logsByEmp[emp.id].orEmpty(),
                    schedule = empSched,
                    holidayDates = emptySet(),
                    targetYearMonth = yearMonth,
                    employee = emp,
                    holidayEntries = allHols,
                    leaves = allLeaves,
                    fixedBreakFeatureEnabled = cfg.fixedBreakDeductionEnabled,
                    flexibleShiftFeatureEnabled = cfg.flexibleShiftFeatureEnabled,
                    customRestDayEnabled = cfg.customRestDayEnabled,
                    assignmentEndDateEnabled = cfg.assignmentEndDateEnabled
                )
                emp to metrics
            }
            _monthlyRows.value = rows

            val matrixRows = allEmps.map { emp ->
                val empSched = if (cfg.multiShiftEnabled) (schedMap[emp.shiftId] ?: defaultSched) else defaultSched
                val codes = MonthlyReportCalculator.buildMonthlyMatrix(
                    employee = emp,
                    logs = logsByEmp[emp.id].orEmpty(),
                    schedule = empSched,
                    holidayEntries = allHols,
                    leaves = allLeaves,
                    yearMonth = yearMonth,
                    customRestDayEnabled = cfg.customRestDayEnabled,
                    assignmentEndDateEnabled = cfg.assignmentEndDateEnabled
                )
                emp to codes
            }
            _monthlyMatrixRows.value = matrixRows
        }
    }

    fun exportMonthlyReports(context: android.content.Context, format: String, yearMonth: YearMonth) {
        viewModelScope.launch(Dispatchers.IO) {
            val rows = _monthlyRows.value
            val inst = _integrationConfig.value.institutionName
            when (format.uppercase()) {
                "EXCEL" -> {
                    val file = ReportExporter.exportExcelCompatibleCsv(context, "aylik_rapor_$yearMonth", rows)
                    withContext(Dispatchers.Main) {
                        ReportExporter.shareReportFile(context, file, "text/csv")
                    }
                }
                "MUHASEBE" -> {
                    val file = ReportExporter.exportMuhasebePuantajCsv(context, "aylik_rapor_$yearMonth", rows)
                    withContext(Dispatchers.Main) {
                        ReportExporter.shareReportFile(context, file, "text/csv")
                    }
                }
                "PDF" -> {
                    val file = ReportExporter.exportPdf(
                        context,
                        "aylik_rapor_$yearMonth",
                        "$inst — $yearMonth Aylık Devam ve Puantaj Raporu",
                        rows
                    )
                    withContext(Dispatchers.Main) {
                        ReportExporter.shareReportFile(context, file, "application/pdf")
                    }
                }
                "MATRIX_PDF" -> {
                    val file = ReportExporter.exportPuantajMatrixPdf(
                        context,
                        inst,
                        yearMonth,
                        _monthlyMatrixRows.value
                    )
                    withContext(Dispatchers.Main) {
                        ReportExporter.shareReportFile(context, file, "application/pdf")
                    }
                }
                else -> {
                    val file = ReportExporter.exportCsv(context, "aylik_rapor_$yearMonth", rows)
                    withContext(Dispatchers.Main) {
                        ReportExporter.shareReportFile(context, file, "text/csv")
                    }
                }
            }
        }
    }

    fun exportAllQrBadgesPdf(context: android.content.Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val activeEmps = employeeDao.getAllList().filter { it.isActive }
            if (activeEmps.isEmpty()) {
                postRoleMessage("Yaka kartı üretilecek aktif personel bulunmuyor.")
                return@launch
            }
            val file = ReportExporter.exportEmployeeBadgesPdf(
                context,
                _integrationConfig.value.institutionName,
                activeEmps
            )
            withContext(Dispatchers.Main) {
                ReportExporter.shareReportFile(context, file, "application/pdf")
            }
        }
    }

    fun exportEmergencyRollCall(
        context: android.content.Context,
        inside: List<LivePresenceRow>,
        onBreak: List<LivePresenceRow>,
        taskOut: List<LivePresenceRow>
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val file = ReportExporter.exportEmergencyRollCallPdf(
                context,
                _integrationConfig.value.institutionName,
                inside,
                onBreak,
                taskOut
            )
            withContext(Dispatchers.Main) {
                ReportExporter.shareReportFile(context, file, "application/pdf")
            }
        }
    }

    fun exportFullBackup(context: android.content.Context) {
        if (!requireAdminRole("EXPORT_BACKUP")) return
        viewModelScope.launch(Dispatchers.IO) {
            val file = BackupManager.exportJsonBackup(
                context = context,
                departments = _departments.value,
                employees = employeeDao.getAllList(),
                schedules = scheduleDao.getAllList(),
                holidays = holidayDao.getAllList(),
                leaves = leaveDao.getAllList(),
                logs = logDao.getAllLogsForBackup(),
                settings = settingDao.getAll(),
                institutionLogoPath = _integrationConfig.value.institutionLogoPath
            )
            withContext(Dispatchers.Main) {
                ReportExporter.shareReportFile(context, file, "application/json")
            }
        }
    }

    fun importFullBackup(context: android.content.Context, uri: Uri) {
        if (!requireAdminRole("IMPORT_BACKUP")) return
        viewModelScope.launch(Dispatchers.IO) {
            val summary = BackupManager.importJsonBackup(
                context = context,
                uri = uri,
                existingEmployees = employeeDao.getAllList(),
                employeeDao = employeeDao,
                scheduleDao = scheduleDao,
                holidayDao = holidayDao,
                leaveDao = leaveDao,
                logDao = logDao,
                settingDao = settingDao
            )
            if (summary == null) {
                postRoleMessage("Yedek dosyası okunamadı veya geçersiz JSON formatı.")
                return@launch
            }
            if (summary.departmentsRestored.isNotEmpty()) {
                val merged = (_departments.value + summary.departmentsRestored).distinct()
                _departments.value = merged
                settingDao.upsert(AppSettingEntity("departments_list", merged.joinToString("|")))
            }
            if (!summary.restoredLogoPath.isNullOrBlank()) {
                settingDao.upsert(AppSettingEntity("institution_logo_path", summary.restoredLogoPath))
            }
            loadPersistedSettings()
            postRoleMessage(
                "Yedek yüklendi: ${summary.employeesRestored} personel, ${summary.schedulesRestored} vardiya, ${summary.leavesRestored} izin, ${summary.logsRestored} hareket."
            )
        }
    }

    fun exportEmployeeCsvTemplate(context: android.content.Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val file = BackupManager.exportEmployeeCsvTemplate(context)
            withContext(Dispatchers.Main) {
                ReportExporter.shareReportFile(context, file, "text/csv")
            }
        }
    }

    fun importEmployeesCsv(context: android.content.Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val defShiftId = scheduleDao.getDefault()?.id ?: 1L
            val summary = BackupManager.importEmployeesFromCsv(
                context = context,
                uri = uri,
                existingEmployees = employeeDao.getAllList(),
                defaultShiftId = defShiftId,
                employeeDao = employeeDao
            )
            if (summary.discoveredDepartments.isNotEmpty()) {
                val merged = (_departments.value + summary.discoveredDepartments).distinct()
                _departments.value = merged
                settingDao.upsert(AppSettingEntity("departments_list", merged.joinToString("|")))
            }
            postRoleMessage("CSV aktarımı tamamlandı: ${summary.importedCount} eklendi, ${summary.skippedCount} atlandı.")
        }
    }

    suspend fun getSavedAiConfig(): Triple<AiAssistantMode, String, String> = withContext(Dispatchers.IO) {
        val cfg = _integrationConfig.value
        Triple(cfg.aiMode, cfg.externalAiEndpoint, cfg.externalAiApiKey)
    }

    private suspend fun expirePastAssignmentEmployees() {
        val cfg = _integrationConfig.value
        if (!cfg.assignmentEndDateEnabled) return
        val today = LocalDate.now()
        val now = System.currentTimeMillis()
        employeeDao.getAllList().filter { it.isActive && !it.assignmentEndDate.isNullOrBlank() }.forEach { emp ->
            val endDate = runCatching { LocalDate.parse(emp.assignmentEndDate!!.trim()) }.getOrNull()
            if (endDate != null && today.isAfter(endDate)) {
                employeeDao.update(emp.copy(isActive = false, updatedAtEpoch = now))
            }
        }
    }

    private suspend fun runAutoShiftCloseCheck() {
        val cfg = _integrationConfig.value
        if (!cfg.autoShiftCloseEnabled) return
        val allEmps = employeeDao.getAllList().filter { it.isActive }
        val schedMap = scheduleDao.getAllList().associateBy { it.id }
        val defSched = scheduleDao.getDefault()
        val now = System.currentTimeMillis()

        allEmps.forEach { emp ->
            val last = logDao.getLastLogForEmployee(emp.id) ?: return@forEach
            if (last.eventType == EventType.IN || last.eventType == EventType.BREAK_END || last.eventType == EventType.TASK_IN) {
                val empSched = schedMap[emp.shiftId] ?: defSched
                val limitHours = if (empSched != null && empSched.autoCloseMinutes > 0) {
                    empSched.autoCloseMinutes / 60.0
                } else {
                    cfg.autoShiftCloseHours.coerceIn(6, 24).toDouble()
                }
                val elapsedMs = now - last.timestampEpoch
                val limitMs = (limitHours * 3600_000.0).toLong()
                if (elapsedMs in limitMs..(36L * 3600_000L)) {
                    val autoOutEpoch = last.timestampEpoch + limitMs
                    logDao.insertIgnoreDuplicate(
                        AttendanceLogEntity(
                            logUuid = UUID.randomUUID().toString(),
                            employeeId = emp.id,
                            eventType = EventType.OUT,
                            timestampEpoch = autoOutEpoch,
                            authMethod = AuthMethod.MANUAL,
                            syncStatus = SyncStatus.PENDING,
                            isManualOverride = true,
                            isAutoClosed = true,
                            autoCloseApproved = false,
                            notes = "Otomatik kapatma (${limitHours.toInt()} sa aşımı)",
                            gateLabel = cfg.gateLabel
                        )
                    )
                }
            }
        }
    }

    private suspend fun checkAndRunNightlyBackup() {
        val cfg = _integrationConfig.value
        if (!cfg.autoNightBackupEnabled) return
        val nowZdt = LocalDateTime.now()
        if (nowZdt.hour != cfg.autoNightBackupHour.coerceIn(0, 23)) return
        val todayStr = nowZdt.toLocalDate().toString()
        val lastRun = settingDao.getValue("last_nightly_backup_date")
        if (lastRun == todayStr) return

        val ctx = getApplication<Application>()
        val jsonFile = BackupManager.exportJsonBackup(
            context = ctx,
            departments = _departments.value,
            employees = employeeDao.getAllList(),
            schedules = scheduleDao.getAllList(),
            holidays = holidayDao.getAllList(),
            leaves = leaveDao.getAllList(),
            logs = logDao.getAllLogsForBackup(),
            settings = settingDao.getAll(),
            institutionLogoPath = cfg.institutionLogoPath
        )
        if (BackupManager.saveNightlyAutoBackup(ctx, jsonFile)) {
            settingDao.upsert(AppSettingEntity("last_nightly_backup_date", todayStr))
        }
    }

    companion object {
        fun factory(application: Application, database: AttendanceDatabase): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AttendanceViewModel(application, database) as T
                }
            }
    }
}
