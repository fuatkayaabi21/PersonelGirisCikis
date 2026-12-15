package com.personeltakip.app.domain

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.personeltakip.app.data.local.AppSettingEntity
import com.personeltakip.app.data.local.AttendanceDatabase
import com.personeltakip.app.data.local.AttendanceLogEntity
import com.personeltakip.app.data.local.AuditLogEntity
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.local.HolidayEntryEntity
import com.personeltakip.app.data.local.RoleCredentialEntity
import com.personeltakip.app.data.local.WorkScheduleEntity
import com.personeltakip.app.data.model.AiAssistantMode
import com.personeltakip.app.data.model.AuthMethod
import com.personeltakip.app.data.model.EventType
import com.personeltakip.app.data.model.HolidaySource
import com.personeltakip.app.data.model.HolidayType
import com.personeltakip.app.data.model.SyncStatus
import com.personeltakip.app.data.model.TabletUsageMode
import com.personeltakip.app.data.model.UserRole
import com.personeltakip.app.data.sync.GoogleSheetsSyncClient
import com.personeltakip.app.ui.screens.CandidatePreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID

data class AdminIntegrationConfig(
    val institutionName: String = "",
    val institutionLogoPath: String = "",
    val adminReportEmail: String = "",
    val sheetsWebhookUrl: String = "",
    val aiMode: AiAssistantMode = AiAssistantMode.LOCAL_RULE_ENGINE,
    val aiEndpointUrl: String = "",
    val aiApiKey: String = ""
)

data class KioskUiState(
    val candidates: List<CandidatePreview> = emptyList(),
    val pendingPinForCandidateId: Long? = null,
    val selectedEventType: EventType? = null,
    val statusMessage: String? = null,
    val statusMessageId: Long = 0L,
    val lastActionSuccess: Boolean? = null,
    val activeRole: UserRole? = null,
    val roleMessage: String? = null,
    val roleMessageId: Long = 0L
)

class AttendanceViewModel(
    private val db: AttendanceDatabase
) : ViewModel() {

    private val employeeDao = db.employeeDao()
    private val logDao = db.attendanceLogDao()
    private val scheduleDao = db.workScheduleDao()
    private val holidayDao = db.holidayDao()
    private val roleDao = db.roleCredentialDao()
    private val settingDao = db.appSettingDao()
    private val auditDao = db.auditLogDao()

    private val debounceWindowMs = 60_000L
    private var failedPinAttempts = 0
    private var pinLockoutUntilEpoch = 0L
    private var isSyncing = false

    private val _uiState = MutableStateFlow(KioskUiState())
    val uiState: StateFlow<KioskUiState> = _uiState.asStateFlow()

    private val _monthlyRows = MutableStateFlow<List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>>>(emptyList())
    val monthlyRows: StateFlow<List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>>> = _monthlyRows.asStateFlow()

    private val _integrationConfig = MutableStateFlow(AdminIntegrationConfig())
    val integrationConfig: StateFlow<AdminIntegrationConfig> = _integrationConfig.asStateFlow()

    private val _tabletUsageMode = MutableStateFlow(TabletUsageMode.KIOSK)
    val tabletUsageMode: StateFlow<TabletUsageMode> = _tabletUsageMode.asStateFlow()

    private val _pendingNfcAssignUid = MutableStateFlow<String?>(null)
    val pendingNfcAssignUid: StateFlow<String?> = _pendingNfcAssignUid.asStateFlow()

    val employees: StateFlow<List<EmployeeEntity>> = employeeDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val schedules: StateFlow<List<WorkScheduleEntity>> = scheduleDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val holidays: StateFlow<List<HolidayEntryEntity>> = holidayDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentLogs: StateFlow<List<AttendanceLogEntity>> = logDao.observeRecentLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = auditDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            ensureDefaultRolePins()
            loadIntegrationConfigInternal()

            val savedMode = settingDao.getValue("tablet_usage_mode")
            _tabletUsageMode.value = runCatching { TabletUsageMode.valueOf(savedMode.orEmpty()) }
                .getOrDefault(TabletUsageMode.KIOSK)

            val alreadySeeded = settingDao.getValue("holidays_seeded_once") == "1"
            if (!alreadySeeded) {
                val endpoint = settingDao.getValue("holidays_remote_url").orEmpty()
                if (HolidaySeeder.fetchFromRemoteIfAvailable(holidayDao, endpoint)) {
                    settingDao.upsert(AppSettingEntity("holidays_seeded_once", "1"))
                }
            }
        }
    }

    private fun postRoleMessage(msg: String) {
        _uiState.value = _uiState.value.copy(
            roleMessage = msg,
            roleMessageId = System.currentTimeMillis()
        )
    }

    private fun postKioskStatus(msg: String, success: Boolean?) {
        _uiState.value = _uiState.value.copy(
            statusMessage = msg,
            statusMessageId = System.currentTimeMillis(),
            lastActionSuccess = success
        )
    }

    fun onNfcTagScannedInPortal(tagId: String) {
        val clean = tagId.trim().uppercase()
        if (clean.isNotEmpty()) {
            _pendingNfcAssignUid.value = clean
            postRoleMessage("NFC kart okutuldu: $clean")
        }
    }

    fun consumePendingNfcAssignUid() {
        _pendingNfcAssignUid.value = null
    }

    private suspend fun ensureDefaultRolePins() {
        val now = System.currentTimeMillis()
        if (roleDao.getByRole(UserRole.ADMIN.name) == null) {
            roleDao.upsert(
                RoleCredentialEntity(
                    role = UserRole.ADMIN.name,
                    pinHash = PinHasher.hash("9999"),
                    updatedAtEpoch = now
                )
            )
        }
        if (roleDao.getByRole(UserRole.HR.name) == null) {
            roleDao.upsert(
                RoleCredentialEntity(
                    role = UserRole.HR.name,
                    pinHash = PinHasher.hash("1111"),
                    updatedAtEpoch = now
                )
            )
        }
    }

    private suspend fun loadIntegrationConfigInternal() {
        val modeStr = settingDao.getValue("ai_mode")
        val mode = runCatching { AiAssistantMode.valueOf(modeStr.orEmpty()) }
            .getOrDefault(AiAssistantMode.LOCAL_RULE_ENGINE)
        _integrationConfig.value = AdminIntegrationConfig(
            institutionName = settingDao.getValue("institution_name").orEmpty(),
            institutionLogoPath = settingDao.getValue("institution_logo_path").orEmpty(),
            adminReportEmail = settingDao.getValue("admin_report_email").orEmpty(),
            sheetsWebhookUrl = settingDao.getValue("sheets_webhook_url").orEmpty(),
            aiMode = mode,
            aiEndpointUrl = settingDao.getValue("ai_endpoint_url").orEmpty(),
            aiApiKey = settingDao.getValue("ai_api_key").orEmpty()
        )
    }

    suspend fun getSavedAiConfig(): Triple<AiAssistantMode, String, String> {
        loadIntegrationConfigInternal()
        val cfg = _integrationConfig.value
        return Triple(cfg.aiMode, cfg.aiEndpointUrl, cfg.aiApiKey)
    }

    private fun checkPinLockout(): Boolean {
        val now = System.currentTimeMillis()
        if (now < pinLockoutUntilEpoch) {
            val remainingSec = ((pinLockoutUntilEpoch - now) / 1000L).coerceAtLeast(1)
            _uiState.value = _uiState.value.copy(
                statusMessage = "Çok fazla hatalı deneme. Lütfen $remainingSec saniye bekleyin."
            )
            return true
        }
        return false
    }

    private fun registerFailedPin() {
        failedPinAttempts++
        if (failedPinAttempts >= 5) {
            pinLockoutUntilEpoch = System.currentTimeMillis() + 30_000L
            failedPinAttempts = 0
        }
    }

    private fun resetPinFailures() {
        failedPinAttempts = 0
        pinLockoutUntilEpoch = 0L
    }

    fun clearKioskSelection() {
        _uiState.value = _uiState.value.copy(
            candidates = emptyList(),
            pendingPinForCandidateId = null,
            selectedEventType = null,
            statusMessage = null
        )
    }

    private suspend fun isWithinDebounce(employeeId: Long, nowEpoch: Long): Boolean {
        val last = logDao.getLastLogForEmployee(employeeId) ?: return false
        return (nowEpoch - last.timestampEpoch) in 0 until debounceWindowMs
    }

    fun submitTc4AndPin(tcLast4: String, pin: String, explicitEvent: EventType? = null) {
        viewModelScope.launch {
            if (checkPinLockout()) return@launch

            val matches = employeeDao.findActiveByTcLast4(tcLast4.trim())
            if (matches.isEmpty()) {
                registerFailedPin()
                _uiState.value = _uiState.value.copy(
                    candidates = emptyList(),
                    pendingPinForCandidateId = null,
                    selectedEventType = null,
                    statusMessage = "Bilgiler doğrulanamadı."
                )
                return@launch
            }

            if (matches.size > 1) {
                val previews = matches.map { emp ->
                    CandidatePreview(
                        id = emp.id,
                        fullName = emp.fullName,
                        department = emp.department,
                        photoPath = emp.photoPath
                    )
                }
                _uiState.value = _uiState.value.copy(
                    candidates = previews,
                    pendingPinForCandidateId = null,
                    selectedEventType = explicitEvent,
                    statusMessage = "Aynı son 4 haneye sahip ${matches.size} personel bulundu. Sağ panelden kartınızı seçin."
                )
                return@launch
            }

            val singleEmployee = matches.first()
            if (!PinHasher.verify(pin, singleEmployee.pinHash)) {
                registerFailedPin()
                _uiState.value = _uiState.value.copy(
                    statusMessage = "Bilgiler doğrulanamadı (PIN hatalı)."
                )
                return@launch
            }

            resetPinFailures()
            recordAttendanceForEmployee(
                employee = singleEmployee,
                authMethod = AuthMethod.TC4_PIN,
                explicitEvent = explicitEvent
            )
        }
    }

    fun selectCandidateAndVerifyPin(employeeId: Long, pin: String) {
        viewModelScope.launch {
            if (checkPinLockout()) return@launch

            val target = employeeDao.findActiveById(employeeId)
            if (target == null) {
                _uiState.value = _uiState.value.copy(statusMessage = "Personel kaydı bulunamadı.")
                return@launch
            }
            if (!PinHasher.verify(pin, target.pinHash)) {
                registerFailedPin()
                _uiState.value = _uiState.value.copy(statusMessage = "Bilgiler doğrulanamadı (PIN hatalı).")
                return@launch
            }
            resetPinFailures()
            recordAttendanceForEmployee(
                employee = target,
                authMethod = AuthMethod.TC4_PIN,
                explicitEvent = _uiState.value.selectedEventType
            )
        }
    }

    fun recordAttendanceForEmployee(
        employee: EmployeeEntity,
        authMethod: AuthMethod,
        explicitEvent: EventType? = null,
        photoPath: String? = null
    ) {
        viewModelScope.launch {
            val nowEpoch = System.currentTimeMillis()

            if (isWithinDebounce(employee.id, nowEpoch)) {
                _uiState.value = _uiState.value.copy(
                    statusMessage = "${employee.fullName} için kısa süre önce işlem yapıldı; mükerrer kayıt engellendi."
                )
                return@launch
            }

            val lastLog = logDao.getLastLogForEmployee(employee.id)
            val skewResult = ClockSkewGuard.evaluate(nowEpoch, lastLog?.timestampEpoch)

            val resolvedEvent = explicitEvent ?: when (lastLog?.eventType) {
                EventType.IN, EventType.BREAK_END, EventType.TASK_IN -> EventType.OUT
                else -> EventType.IN
            }

            val entry = AttendanceLogEntity(
                logUuid = UUID.randomUUID().toString(),
                employeeId = employee.id,
                eventType = resolvedEvent,
                timestampEpoch = nowEpoch,
                authMethod = authMethod,
                photoPath = photoPath ?: employee.photoPath,
                syncStatus = SyncStatus.PENDING,
                report1hSent = false,
                notes = skewResult.reason
            )

            val insertedId = logDao.insertIgnoreDuplicate(entry)
            val eventLabel = when (resolvedEvent) {
                EventType.IN -> "GİRİŞ YAPILDI"
                EventType.OUT -> "ÇIKIŞ YAPILDI"
                EventType.BREAK_START -> "MOLA BAŞLADI"
                EventType.BREAK_END -> "MOLA BİTTİ"
                EventType.TASK_OUT -> "GÖREVLİ ÇIKIŞ"
                EventType.TASK_IN -> "GÖREV DÖNÜŞ"
            }

            val baseMsg = if (insertedId > 0) {
                "${employee.fullName} — $eventLabel (${authMethod.name}) kaydedildi."
            } else {
                "Mükerrer kayıt engellendi."
            }

            val finalMsg = if (skewResult.isSuspicious && skewResult.reason != null) {
                "$baseMsg Uyarı: ${skewResult.reason}"
            } else {
                baseMsg
            }

            _uiState.value = _uiState.value.copy(
                candidates = emptyList(),
                pendingPinForCandidateId = null,
                selectedEventType = null,
                statusMessage = finalMsg,
                statusMessageId = System.currentTimeMillis(),
                lastActionSuccess = insertedId > 0
            )
        }
    }

    fun submitNfcTag(tagId: String, explicitEvent: EventType? = null) {
        viewModelScope.launch {
            val employee = employeeDao.findActiveByNfcTag(tagId.trim().uppercase())
            if (employee == null) {
                _uiState.value = _uiState.value.copy(statusMessage = "Tanımlı NFC kart/etiket bulunamadı.")
                return@launch
            }
            recordAttendanceForEmployee(employee, AuthMethod.NFC, explicitEvent)
        }
    }

    fun submitQrOrBarcode(rawCode: String, explicitEvent: EventType? = null) {
        viewModelScope.launch {
            val employee = QrBarcodeLookup.resolveEmployee(employeeDao, rawCode)
            if (employee == null) {
                _uiState.value = _uiState.value.copy(statusMessage = "Tanımlı QR/Barkod kaydı bulunamadı.")
                return@launch
            }
            recordAttendanceForEmployee(employee, AuthMethod.QR, explicitEvent)
        }
    }

    fun loginRole(role: UserRole, pin: String) {
        viewModelScope.launch {
            val credential = roleDao.getByRole(role.name)
            if (credential != null && PinHasher.verify(pin, credential.pinHash)) {
                _uiState.value = _uiState.value.copy(activeRole = role)
                postRoleMessage("${if (role == UserRole.ADMIN) "Yönetici" else "İK Yetkilisi"} oturumu açıldı.")
            } else {
                postRoleMessage("Yetkili PIN hatalı.")
            }
        }
    }

    fun logoutRole() {
        _uiState.value = _uiState.value.copy(activeRole = null, roleMessage = null)
    }

    fun changeRolePin(targetRole: UserRole, newPin: String) {
        if (_uiState.value.activeRole != UserRole.ADMIN) {
            postRoleMessage("Yetkili PIN değiştirme yalnızca Yönetici yetkisindedir.")
            return
        }
        val cleanPin = newPin.filter { it.isDigit() }
        if (cleanPin.length < 4) {
            postRoleMessage("Yeni PIN en az 4 rakam olmalıdır.")
            return
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            roleDao.upsert(
                RoleCredentialEntity(
                    role = targetRole.name,
                    pinHash = PinHasher.hash(cleanPin),
                    updatedAtEpoch = now
                )
            )
            auditDao.insert(
                AuditLogEntity(
                    actorRole = UserRole.ADMIN.name,
                    targetTable = "role_credentials",
                    targetId = targetRole.name,
                    action = "CHANGE_ROLE_PIN",
                    beforeSummary = null,
                    afterSummary = "role=${targetRole.name} PIN güncellendi",
                    createdAtEpoch = now
                )
            )
            postRoleMessage("${if (targetRole == UserRole.ADMIN) "Yönetici" else "İK"} PIN kodu güncellendi.")
        }
    }

    fun addEmployeeWithPhoto(
        tcLast4: String,
        pin: String,
        fullName: String,
        department: String,
        shiftId: Long,
        photoPath: String?,
        nfcTagId: String? = null,
        qrCode: String? = null
    ) {
        val role = _uiState.value.activeRole
        if (role != UserRole.ADMIN && role != UserRole.HR) {
            postRoleMessage("Personel eklemek için İK veya Yönetici yetkisi gerekir.")
            return
        }

        viewModelScope.launch {
            val cleanTc4 = tcLast4.filter { it.isDigit() }.take(4)
            if (cleanTc4.length != 4 || fullName.isBlank() || pin.length < 4) {
                postRoleMessage("Ad soyad, 4 haneli T.C. son 4 ve en az 4 haneli PIN zorunludur.")
                return@launch
            }

            val scheduleId = if (shiftId > 0) shiftId else (scheduleDao.getDefault()?.id ?: 1L)
            val now = System.currentTimeMillis()
            val insertResult = runCatching {
                employeeDao.insert(
                    EmployeeEntity(
                        tcLast4 = cleanTc4,
                        pinHash = PinHasher.hash(pin),
                        fullName = fullName.trim(),
                        department = department.trim().ifEmpty { "Genel" },
                        shiftId = scheduleId,
                        photoPath = photoPath?.takeIf { it.isNotBlank() },
                        nfcTagId = nfcTagId?.trim()?.uppercase()?.takeIf { it.isNotEmpty() },
                        qrCode = qrCode?.trim()?.takeIf { it.isNotEmpty() },
                        isActive = true,
                        createdAtEpoch = now
                    )
                )
            }

            insertResult.onFailure {
                postRoleMessage("Kayıt başarısız: NFC veya QR kodu başka bir personele tanımlı olabilir.")
                return@launch
            }

            val newId = insertResult.getOrThrow()
            auditDao.insert(
                AuditLogEntity(
                    actorRole = role.name,
                    targetTable = "employees",
                    targetId = newId.toString(),
                    action = "CREATE_EMPLOYEE",
                    beforeSummary = null,
                    afterSummary = "fullName=${fullName.trim()}, tcLast4=$cleanTc4",
                    createdAtEpoch = now
                )
            )
            postRoleMessage("${fullName.trim()} başarıyla eklendi (ID: $newId).")
        }
    }

    fun updateEmployee(
        employeeId: Long,
        fullName: String,
        tcLast4: String,
        department: String,
        newPin: String?,
        photoPath: String?,
        nfcTagId: String?,
        qrCode: String?,
        isActive: Boolean
    ) {
        val role = _uiState.value.activeRole
        if (role != UserRole.ADMIN && role != UserRole.HR) {
            postRoleMessage("Personel düzenlemek için İK veya Yönetici yetkisi gerekir.")
            return
        }

        viewModelScope.launch {
            val existing = employeeDao.findById(employeeId)
            if (existing == null) {
                postRoleMessage("Düzenlenecek personel bulunamadı.")
                return@launch
            }
            val cleanTc4 = tcLast4.filter { it.isDigit() }.take(4)
            if (cleanTc4.length != 4 || fullName.isBlank()) {
                postRoleMessage("Ad soyad ve 4 haneli T.C. son 4 zorunludur.")
                return@launch
            }
            val updatedPinHash = if (!newPin.isNullOrBlank()) {
                if (newPin.length < 4) {
                    postRoleMessage("Yeni PIN en az 4 haneli olmalıdır.")
                    return@launch
                }
                PinHasher.hash(newPin)
            } else {
                existing.pinHash
            }

            val updated = existing.copy(
                fullName = fullName.trim(),
                tcLast4 = cleanTc4,
                department = department.trim().ifEmpty { "Genel" },
                pinHash = updatedPinHash,
                photoPath = photoPath?.takeIf { it.isNotBlank() },
                nfcTagId = nfcTagId?.trim()?.uppercase()?.takeIf { it.isNotEmpty() },
                qrCode = qrCode?.trim()?.takeIf { it.isNotEmpty() },
                isActive = isActive
            )

            val updateResult = runCatching { employeeDao.update(updated) }
            updateResult.onFailure {
                postRoleMessage("Güncelleme başarısız: NFC veya QR kodu başka bir personele tanımlı olabilir.")
                return@launch
            }

            auditDao.insert(
                AuditLogEntity(
                    actorRole = role.name,
                    targetTable = "employees",
                    targetId = existing.id.toString(),
                    action = "UPDATE_EMPLOYEE",
                    beforeSummary = "name=${existing.fullName}, active=${existing.isActive}",
                    afterSummary = "name=${updated.fullName}, active=${updated.isActive}",
                    createdAtEpoch = System.currentTimeMillis()
                )
            )
            postRoleMessage("${updated.fullName} personeli başarıyla güncellendi. Değişiklik denetim kaydına işlendi.")
        }
    }

    fun addManualAttendanceLog(
        employeeId: Long,
        eventType: EventType,
        dateIso: String,
        timeHm: String,
        note: String
    ) {
        val role = _uiState.value.activeRole
        if (role != UserRole.ADMIN && role != UserRole.HR) {
            postRoleMessage("Manuel kayıt eklemek için İK veya Yönetici yetkisi gerekir.")
            return
        }

        viewModelScope.launch {
            val parsedDate = runCatching { LocalDate.parse(dateIso.trim()) }.getOrNull()
            val parsedTime = runCatching { LocalTime.parse(timeHm.trim()) }.getOrNull()
            if (parsedDate == null || parsedTime == null) {
                postRoleMessage("Tarih (YYYY-MM-DD) ve Saat (SS:DD) formatı geçersiz.")
                return@launch
            }
            val epoch = parsedDate.atTime(parsedTime).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val entry = AttendanceLogEntity(
                logUuid = UUID.randomUUID().toString(),
                employeeId = employeeId,
                eventType = eventType,
                timestampEpoch = epoch,
                authMethod = AuthMethod.TC4_PIN,
                syncStatus = SyncStatus.PENDING,
                isManualOverride = true,
                notes = note.trim().ifEmpty { "Manuel düzeltme (${role.name})" }
            )
            logDao.insertIgnoreDuplicate(entry)
            auditDao.insert(
                AuditLogEntity(
                    actorRole = role.name,
                    targetTable = "attendance_logs",
                    targetId = entry.logUuid,
                    action = "MANUAL_LOG_ADD",
                    beforeSummary = null,
                    afterSummary = "empId=$employeeId, type=${eventType.name}, at=$dateIso $timeHm",
                    createdAtEpoch = System.currentTimeMillis()
                )
            )
            postRoleMessage("Manuel ${eventType.name} kaydı eklendi ($dateIso $timeHm).")
        }
    }

    fun updateDefaultSchedule(
        workDaysMask: Int,
        shiftStartMinutes: Int,
        shiftEndMinutes: Int,
        graceMinutes: Int,
        breakTrackingEnabled: Boolean
    ) {
        val role = _uiState.value.activeRole
        if (role != UserRole.ADMIN && role != UserRole.HR) {
            postRoleMessage("Mesai ve çalışma günü ayarı için İK veya Yönetici yetkisi gerekir.")
            return
        }

        viewModelScope.launch {
            val current = scheduleDao.getDefault() ?: WorkScheduleEntity(
                name = "Standart Mesai",
                workDaysMask = workDaysMask,
                shiftStartMinutes = shiftStartMinutes,
                shiftEndMinutes = shiftEndMinutes,
                graceMinutes = graceMinutes,
                breakTrackingEnabled = breakTrackingEnabled,
                isDefault = true
            )

            val updated = current.copy(
                workDaysMask = workDaysMask,
                shiftStartMinutes = shiftStartMinutes,
                shiftEndMinutes = shiftEndMinutes,
                graceMinutes = graceMinutes,
                breakTrackingEnabled = breakTrackingEnabled
            )

            scheduleDao.insert(updated)
            auditDao.insert(
                AuditLogEntity(
                    actorRole = role.name,
                    targetTable = "work_schedules",
                    targetId = updated.id.toString(),
                    action = "UPDATE_SCHEDULE",
                    beforeSummary = "start=${current.shiftStartMinutes}, end=${current.shiftEndMinutes}, break=${current.breakTrackingEnabled}",
                    afterSummary = "start=${updated.shiftStartMinutes}, end=${updated.shiftEndMinutes}, break=${updated.breakTrackingEnabled}",
                    createdAtEpoch = System.currentTimeMillis()
                )
            )
            postRoleMessage("Çalışma günleri ve mesai saatleri güncellendi.")
        }
    }

    fun addBulkHolidays(
        rawLines: String,
        holidayType: HolidayType,
        isHalfDay: Boolean
    ) {
        if (_uiState.value.activeRole != UserRole.ADMIN) {
            postRoleMessage("Tatil listesi güncelleme yalnızca Yönetici yetkisindedir.")
            return
        }

        viewModelScope.launch {
            val entries = mutableListOf<HolidayEntryEntity>()
            rawLines.lines().forEach { line ->
                val cleaned = line.trim()
                if (cleaned.isEmpty()) return@forEach
                val parts = cleaned.split("|", ";").map { it.trim() }
                val dateToken = parts.firstOrNull().orEmpty()
                val labelToken = parts.getOrNull(1)?.ifEmpty { "Tatil" } ?: "Tatil"

                if (dateToken.length == 10 && runCatching { LocalDate.parse(dateToken) }.isSuccess) {
                    entries.add(
                        HolidayEntryEntity(
                            holidayDate = dateToken,
                            holidayType = holidayType,
                            label = labelToken,
                            isHalfDay = isHalfDay,
                            source = HolidaySource.MANUAL_BULK,
                            isSample = false
                        )
                    )
                }
            }

            if (entries.isNotEmpty()) {
                holidayDao.insertAll(entries)
                auditDao.insert(
                    AuditLogEntity(
                        actorRole = UserRole.ADMIN.name,
                        targetTable = "holiday_entries",
                        targetId = "BULK_${entries.size}",
                        action = "BULK_UPSERT_HOLIDAYS",
                        beforeSummary = null,
                        afterSummary = "count=${entries.size}, type=${holidayType.name}",
                        createdAtEpoch = System.currentTimeMillis()
                    )
                )
                postRoleMessage("${entries.size} tatil kaydı eklendi/güncellendi.")
            } else {
                postRoleMessage("Geçerli YYYY-MM-DD | Açıklama satırı bulunamadı.")
            }
        }
    }

    fun deleteHoliday(holidayId: Long) {
        if (_uiState.value.activeRole != UserRole.ADMIN) {
            postRoleMessage("Tatil silme yalnızca Yönetici yetkisindedir.")
            return
        }
        viewModelScope.launch {
            holidayDao.deleteById(holidayId)
            auditDao.insert(
                AuditLogEntity(
                    actorRole = UserRole.ADMIN.name,
                    targetTable = "holiday_entries",
                    targetId = holidayId.toString(),
                    action = "DELETE_HOLIDAY",
                    beforeSummary = null,
                    afterSummary = "deletedId=$holidayId",
                    createdAtEpoch = System.currentTimeMillis()
                )
            )
            postRoleMessage("Tatil kaydı silindi.")
        }
    }

    fun setTabletUsageMode(mode: TabletUsageMode) {
        if (_uiState.value.activeRole != UserRole.ADMIN) {
            postRoleMessage("Kullanım modu yalnızca Yönetici tarafından değiştirilebilir.")
            return
        }
        viewModelScope.launch {
            settingDao.upsert(AppSettingEntity("tablet_usage_mode", mode.name))
            _tabletUsageMode.value = mode
            auditDao.insert(
                AuditLogEntity(
                    actorRole = UserRole.ADMIN.name,
                    targetTable = "app_settings",
                    targetId = "tablet_usage_mode",
                    action = "UPDATE_USAGE_MODE",
                    beforeSummary = null,
                    afterSummary = mode.name,
                    createdAtEpoch = System.currentTimeMillis()
                )
            )
            val label = if (mode == TabletUsageMode.KIOSK) "Kiosk Modu (Ekran Sürekli Açık)" else "Elde Taşıma Modu"
            postRoleMessage("Tablet kullanım modu güncellendi: $label")
        }
    }

    fun saveAdminIntegrationConfig(config: AdminIntegrationConfig) {
        if (_uiState.value.activeRole != UserRole.ADMIN) {
            postRoleMessage("Kurum ve entegrasyon ayarları yalnızca Yönetici yetkisindedir.")
            return
        }

        viewModelScope.launch {
            settingDao.upsert(AppSettingEntity("institution_name", config.institutionName.trim()))
            settingDao.upsert(AppSettingEntity("institution_logo_path", config.institutionLogoPath.trim()))
            settingDao.upsert(AppSettingEntity("admin_report_email", config.adminReportEmail.trim()))
            settingDao.upsert(AppSettingEntity("sheets_webhook_url", config.sheetsWebhookUrl.trim()))
            settingDao.upsert(AppSettingEntity("ai_mode", config.aiMode.name))
            settingDao.upsert(AppSettingEntity("ai_endpoint_url", config.aiEndpointUrl.trim()))
            settingDao.upsert(AppSettingEntity("ai_api_key", config.aiApiKey.trim()))
            _integrationConfig.value = config

            auditDao.insert(
                AuditLogEntity(
                    actorRole = UserRole.ADMIN.name,
                    targetTable = "app_settings",
                    targetId = "integration_config",
                    action = "UPDATE_INTEGRATION_CONFIG",
                    beforeSummary = null,
                    afterSummary = "kurum=${config.institutionName.trim()}, sheets=${config.sheetsWebhookUrl.isNotBlank()}, ai=${config.aiMode.name}",
                    createdAtEpoch = System.currentTimeMillis()
                )
            )
            postRoleMessage("Kurum, e-posta, Google Sheets ve AI ayarları kaydedildi.")
        }
    }

    fun syncToGoogleSheets() {
        if (isSyncing) {
            postRoleMessage("Senkronizasyon zaten devam ediyor...")
            return
        }
        viewModelScope.launch {
            isSyncing = true
            try {
                val webhookUrl = settingDao.getValue("sheets_webhook_url").orEmpty()
                if (webhookUrl.isBlank()) {
                    postRoleMessage("Google Sheets Web App URL tanımlı değil. Sistem Ayarları sekmesinden ekleyin.")
                    return@launch
                }
                val adminEmail = settingDao.getValue("admin_report_email").orEmpty()
                val empMap = employees.value.associateBy { it.id }
                val count = GoogleSheetsSyncClient.syncPendingLogs(
                    webhookUrl = webhookUrl,
                    adminEmail = adminEmail,
                    logDao = logDao,
                    employeesById = empMap
                )
                postRoleMessage(
                    if (count > 0) "$count kayıt Google Sheets'e aktarıldı."
                    else "Aktarılacak yeni kayıt yok veya Google Sheets bağlantısı doğrulanamadı."
                )
            } finally {
                isSyncing = false
            }
        }
    }

    private suspend fun computeMonthlyRowsSuspend(
        yearMonth: YearMonth,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>> {
        val startEpoch = yearMonth.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endEpoch = yearMonth.atEndOfMonth().atTime(23, 59, 59).atZone(zoneId).toInstant().toEpochMilli()
        val queryEndEpoch = endEpoch + 18L * 60 * 60 * 1000L
        val holidaySet = holidays.value
            .mapNotNull { runCatching { LocalDate.parse(it.holidayDate) }.getOrNull() }
            .toSet()
        val scheduleById = schedules.value.associateBy { it.id }
        val fallbackSchedule = schedules.value.firstOrNull { it.isDefault }
            ?: schedules.value.firstOrNull()
            ?: WorkScheduleEntity(
                name = "Standart Mesai",
                workDaysMask = 31,
                shiftStartMinutes = 510,
                shiftEndMinutes = 1050,
                graceMinutes = 10
            )

        return employees.value.map { emp ->
            val targetSchedule = scheduleById[emp.shiftId] ?: fallbackSchedule
            val empLogs = logDao.getEmployeeLogsBetween(emp.id, startEpoch, queryEndEpoch)
            val metrics = MonthlyReportCalculator.calculate(
                employeeId = emp.id,
                logs = empLogs,
                schedule = targetSchedule,
                holidayDates = holidaySet,
                zoneId = zoneId,
                targetYearMonth = yearMonth
            )
            emp to metrics
        }
    }

    fun refreshMonthlyRows(yearMonth: YearMonth, zoneId: ZoneId = ZoneId.systemDefault()) {
        viewModelScope.launch {
            _monthlyRows.value = computeMonthlyRowsSuspend(yearMonth, zoneId)
        }
    }

    fun exportFullBackup(context: Context) {
        if (_uiState.value.activeRole != UserRole.ADMIN) {
            postRoleMessage("Tam yedekleme yalnızca Yönetici yetkisindedir.")
            return
        }
        viewModelScope.launch {
            val file = BackupManager.exportJsonBackup(
                context = context,
                employees = employees.value,
                schedules = schedules.value,
                holidays = holidays.value,
                logs = recentLogs.value
            )
            val shared = ReportExporter.shareReportFile(context, file, "application/json")
            postRoleMessage(
                if (shared) "Tam yedek oluşturuldu ve paylaşıma hazır: ${file.name}"
                else "Tam yedek kaydedildi: ${file.name}"
            )
        }
    }

    fun exportMonthlyReports(
        context: Context,
        format: String,
        yearMonth: YearMonth
    ) {
        viewModelScope.launch {
            val rows = computeMonthlyRowsSuspend(yearMonth)
            val (file, mimeType) = when (format.uppercase()) {
                "CSV" -> ReportExporter.exportCsv(context, "rapor_${yearMonth}", rows) to "text/csv"
                "EXCEL" -> ReportExporter.exportExcelCompatibleCsv(context, "rapor_${yearMonth}", rows) to "text/csv"
                else -> ReportExporter.exportPdf(context, "rapor_${yearMonth}", "Aylık Personel Raporu ($yearMonth)", rows) to "application/pdf"
            }
            val shared = ReportExporter.shareReportFile(context, file, mimeType)
            postRoleMessage(
                if (shared) "Rapor oluşturuldu ve paylaşıma hazır: ${file.name}"
                else "Rapor kaydedildi (paylaşım uygulaması bulunamadı): ${file.name}"
            )
        }
    }

    companion object {
        fun factory(db: AttendanceDatabase): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AttendanceViewModel(db) as T
                }
            }
    }
}
