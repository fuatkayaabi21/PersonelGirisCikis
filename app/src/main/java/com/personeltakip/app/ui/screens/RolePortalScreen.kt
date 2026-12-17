package com.personeltakip.app.ui.screens

import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personeltakip.app.BuildConfig
import com.personeltakip.app.data.local.AttendanceLogEntity
import com.personeltakip.app.data.local.AuditLogEntity
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.local.HolidayEntryEntity
import com.personeltakip.app.data.local.LeaveEntryEntity
import com.personeltakip.app.data.local.WorkScheduleEntity
import com.personeltakip.app.data.model.AiAssistantMode
import com.personeltakip.app.data.model.EventType
import com.personeltakip.app.data.model.HolidayType
import com.personeltakip.app.data.model.IntegrationConfig
import com.personeltakip.app.data.model.LeaveType
import com.personeltakip.app.data.model.TabletUsageMode
import com.personeltakip.app.data.model.UserRole
import com.personeltakip.app.data.sync.SyncDiagnosticResult
import com.personeltakip.app.domain.EmployeePhotoCapture
import com.personeltakip.app.domain.LivePresenceRow
import com.personeltakip.app.domain.PdfAssetHelper
import com.personeltakip.app.ui.components.BrandHeaderBlock
import com.personeltakip.app.ui.components.EmployeeAvatar
import com.personeltakip.app.ui.components.FeatureToggleRow
import com.personeltakip.app.ui.components.QrPreviewBox
import com.personeltakip.app.ui.components.SmartTimeInputField
import com.personeltakip.app.ui.components.StatusPill
import com.personeltakip.app.ui.theme.appFieldColors
import com.personeltakip.app.ui.components.eventDisplayLabelAndColor
import com.personeltakip.app.ui.theme.AppColors
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private enum class PortalTab(val title: String, val icon: ImageVector, val adminOnly: Boolean = false) {
    EMPLOYEES("Personel", Icons.Default.Groups, false),
    SHIFT_LEAVE("Mesai & İzin", Icons.Default.EventAvailable, false),
    LOGS("Hareketler", Icons.Default.History, false),
    AUDIT("Denetim", Icons.Default.Security, false),
    SYSTEM("Sistem Ayarları", Icons.Default.Settings, true)
}

private val REST_DAY_LABELS = listOf(
    0 to "Genel Takvim",
    1 to "Pazartesi",
    2 to "Salı",
    3 to "Çarşamba",
    4 to "Perşembe",
    5 to "Cuma",
    6 to "Cumartesi",
    7 to "Pazar"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RolePortalScreen(
    activeRole: UserRole?,
    tabletUsageMode: TabletUsageMode,
    isLightTheme: Boolean,
    departments: List<String>,
    employees: List<EmployeeEntity>,
    holidays: List<HolidayEntryEntity>,
    schedules: List<WorkScheduleEntity>,
    leaves: List<LeaveEntryEntity>,
    recentLogs: List<AttendanceLogEntity>,
    auditLogs: List<AuditLogEntity>,
    initialConfig: IntegrationConfig,
    defaultSchedule: WorkScheduleEntity?,
    pendingNfcAssignUid: String?,
    syncDiagnostic: SyncDiagnosticResult,
    serverClockWarning: String?,
    adminFailedAttempts: Int,
    onConsumePendingNfcUid: () -> Unit,
    onAddDepartment: (String) -> Unit,
    onRemoveDepartment: (String) -> Unit,
    onSetLightTheme: (Boolean) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: (Uri) -> Unit,
    onDownloadCsvTemplate: () -> Unit,
    onImportEmployeesCsv: (Uri) -> Unit,
    onExportAllQrBadgesPdf: () -> Unit,
    onExportEmergencyRollCall: (inside: List<LivePresenceRow>, onBreak: List<LivePresenceRow>, taskOut: List<LivePresenceRow>) -> Unit,
    onLoginRole: (UserRole, String) -> Unit,
    onRecoverAdminWithPuk: (String) -> Unit,
    onLogoutRole: () -> Unit,
    onAddEmployee: (
        tc4: String,
        pin: String,
        name: String,
        dept: String,
        shiftId: Long,
        photo: String?,
        nfc: String?,
        qr: String?,
        leaveAllowance: Int,
        customRestDay: Int,
        assignmentEndDate: String?
    ) -> Unit,
    onUpdateEmployee: (
        id: Long,
        name: String,
        tc4: String,
        dept: String,
        newPin: String?,
        photo: String?,
        nfc: String?,
        qr: String?,
        active: Boolean,
        shiftId: Long?,
        leaveAllowance: Int?,
        customRestDay: Int?,
        assignmentEndDate: String?
    ) -> Unit,
    onTransferNfcTag: (targetEmployeeId: Long, uidHex: String) -> Unit,
    onAddManualLog: (empId: Long, eventType: EventType, dateIso: String, timeHm: String, note: String) -> Unit,
    onApproveAutoClosedLog: (logId: Long) -> Unit,
    onSaveHrOperationalToggles: (
        multiShift: Boolean,
        flexibleShift: Boolean,
        fixedBreak: Boolean,
        autoClose: Boolean,
        autoCloseHours: Int,
        customRestDay: Boolean,
        assignmentEnd: Boolean,
        ttsGreeting: Boolean,
        announcementEnabled: Boolean,
        announcementText: String
    ) -> Unit,
    onUpdateSchedule: (
        mask: Int,
        startMin: Int,
        endMin: Int,
        graceMin: Int,
        breakEnabled: Boolean,
        isFlexible: Boolean,
        targetDailyMin: Int,
        fixedBreakMin: Int,
        autoCloseMin: Int
    ) -> Unit,
    onSaveCustomSchedule: (
        id: Long,
        name: String,
        mask: Int,
        startMin: Int,
        endMin: Int,
        graceMin: Int,
        breakEnabled: Boolean,
        isFlexible: Boolean,
        targetDailyMin: Int,
        fixedBreakMin: Int,
        autoCloseMin: Int
    ) -> Unit,
    onDeleteCustomSchedule: (Long) -> Unit,
    onAddLeaveEntry: (
        employeeId: Long,
        leaveType: LeaveType,
        startDate: String,
        endDate: String,
        startMinutes: Int,
        endMinutes: Int,
        note: String
    ) -> Unit,
    onDeleteLeaveEntry: (Long) -> Unit,
    onAddBulkHolidays: (raw: String, type: HolidayType, isHalfDay: Boolean, halfDayEndMinutes: Int) -> Unit,
    onDeleteHoliday: (Long) -> Unit,
    onSaveIntegrationConfig: (IntegrationConfig) -> Unit,
    onChangeRolePin: (UserRole, String) -> Unit,
    onToggleKioskFlag: (Boolean) -> Unit,
    onOpenMonthlyReport: () -> Unit,
    onOpenManagerAi: () -> Unit,
    onSyncSheets: () -> Unit,
    onBackToKiosk: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedPdfDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showLivePresenceDialog by remember { mutableStateOf(false) }

    // GİRİŞ EKRANI (OTURUM KAPALIYKEN)
    if (activeRole == null) {
        var loginRole by remember { mutableStateOf(UserRole.HR) }
        var pinInput by remember { mutableStateOf("") }
        var pukInput by remember { mutableStateOf("") }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(AppColors.Background)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(0.58f),
                shape = RoundedCornerShape(16.dp),
                color = AppColors.CardSurface,
                border = BorderStroke(1.dp, AppColors.Border)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "YETKİLİ YÖNETİM GİRİŞİ",
                            color = AppColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                        TextButton(onClick = onBackToKiosk) {
                            Text("← Kiosk Ekranı", color = AppColors.Cyan)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = loginRole == UserRole.HR,
                            onClick = { loginRole = UserRole.HR },
                            label = { Text("İK Yetkilisi (Varsayılan: 1111)") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = loginRole == UserRole.ADMIN,
                            onClick = { loginRole = UserRole.ADMIN },
                            label = { Text("Yönetici (Varsayılan: 9999)") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it.filter { c -> c.isDigit() }.take(8) },
                        label = { Text("Yetkili PIN Kodu") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        colors = appFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            onLoginRole(loginRole, pinInput)
                            pinInput = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("PORTALA GİRİŞ YAP", fontWeight = FontWeight.Bold)
                    }

                    // 5 hatalı yönetici denemesinden sonra Acil Durum PUK Kurtarma alanı açılır
                    if (loginRole == UserRole.ADMIN && adminFailedAttempts >= 5) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(AppColors.Red.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                .border(1.dp, AppColors.Red, RoundedCornerShape(10.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Acil Durum PIN Sıfırlama (PUK Kodu)",
                                color = AppColors.Red,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            OutlinedTextField(
                                value = pukInput,
                                onValueChange = { pukInput = it.filter { c -> c.isDigit() }.take(8) },
                                label = { Text("8 Haneli Kurtarma (PUK) Kodu") },
                                singleLine = true,
                                colors = appFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    onRecoverAdminWithPuk(pukInput)
                                    pukInput = ""
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Red),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("PUK İLE YÖNETİCİ PIN KODUNU SIFIRLA")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                selectedPdfDialog = "Kullanım Kılavuzu (v0.7.0)" to PdfAssetHelper.ASSET_USER_MANUAL
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Kullanım Kılavuzu (PDF)", fontSize = 11.5.sp, color = AppColors.Cyan)
                        }
                        OutlinedButton(
                            onClick = {
                                selectedPdfDialog = "Sistem Özellikleri (v0.7.0)" to PdfAssetHelper.ASSET_FEATURE_GUIDE
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Sistem Özellikleri (PDF)", fontSize = 11.5.sp, color = AppColors.Teal)
                        }
                    }
                }
            }
        }

        selectedPdfDialog?.let { (docTitle, assetName) ->
            InAppPdfViewerDialog(
                title = docTitle,
                assetFileName = assetName,
                onDismiss = { selectedPdfDialog = null }
            )
        }
        return
    }

    // YETKİLİ PORTALI ANA EKRANI
    var activeTab by remember(activeRole) { mutableStateOf(PortalTab.EMPLOYEES) }
    val visibleTabs = remember(activeRole) {
        PortalTab.entries.filter { !it.adminOnly || activeRole == UserRole.ADMIN }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ÜST ÇUBUK
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = AppColors.TopBar,
            border = BorderStroke(1.dp, AppColors.Border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                BrandHeaderBlock(
                    institutionName = initialConfig.institutionName,
                    institutionLogoPath = initialConfig.institutionLogoPath,
                    subtitle = if (activeRole == UserRole.ADMIN) "SİSTEM YÖNETİCİSİ PORTALI" else "İK YETKİLİSİ OPERASYON PORTALI",
                    modifier = Modifier.weight(1f)
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OutlinedButton(onClick = { showLivePresenceDialog = true }) {
                        Text("Kim İçeride?", fontSize = 11.5.sp, color = AppColors.Green)
                    }
                    OutlinedButton(onClick = onOpenMonthlyReport) {
                        Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Aylık Raporlar", fontSize = 11.5.sp)
                    }
                    OutlinedButton(onClick = onOpenManagerAi) {
                        Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("AI Asistan", fontSize = 11.5.sp)
                    }
                    OutlinedButton(onClick = {
                        selectedPdfDialog = "Kullanım Kılavuzu (v0.7.0)" to PdfAssetHelper.ASSET_USER_MANUAL
                    }) {
                        Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Kılavuz", fontSize = 11.5.sp, color = AppColors.Cyan)
                    }
                    Button(
                        onClick = onBackToKiosk,
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Red)
                    ) {
                        Text("Kiosk'a Dön", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // SUNUCU SAAT SAPMA UYARISI
        if (!serverClockWarning.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = AppColors.Amber.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, AppColors.Amber)
            ) {
                Text(
                    text = "⏰ Saat Uyumsuzluğu: $serverClockWarning",
                    color = AppColors.Amber,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // SEKME ÇUBUĞU
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            visibleTabs.forEach { tab ->
                val selected = activeTab == tab
                Button(
                    onClick = { activeTab = tab },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selected) AppColors.Cyan else AppColors.CardSurface
                    ),
                    border = BorderStroke(1.dp, if (selected) AppColors.Cyan else AppColors.Border)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.title,
                        tint = if (selected) Color.White else AppColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = tab.title,
                        color = if (selected) Color.White else AppColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // SEKME İÇERİKLERİ
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                PortalTab.EMPLOYEES -> {
                    EmployeesManagementTab(
                        config = initialConfig,
                        departments = departments,
                        employees = employees,
                        schedules = schedules,
                        pendingNfcAssignUid = pendingNfcAssignUid,
                        onConsumePendingNfcUid = onConsumePendingNfcUid,
                        onDownloadCsvTemplate = onDownloadCsvTemplate,
                        onImportEmployeesCsv = onImportEmployeesCsv,
                        onExportAllQrBadgesPdf = onExportAllQrBadgesPdf,
                        onAddEmployee = onAddEmployee,
                        onUpdateEmployee = onUpdateEmployee,
                        onTransferNfcTag = onTransferNfcTag
                    )
                }

                PortalTab.SHIFT_LEAVE -> {
                    ShiftLeaveSection(
                        config = initialConfig,
                        defaultSchedule = defaultSchedule,
                        schedules = schedules,
                        employees = employees,
                        holidays = holidays,
                        leaves = leaves,
                        onSaveHrOperationalToggles = onSaveHrOperationalToggles,
                        onUpdateDefaultSchedule = onUpdateSchedule,
                        onSaveCustomSchedule = onSaveCustomSchedule,
                        onDeleteCustomSchedule = onDeleteCustomSchedule,
                        onAddLeaveEntry = onAddLeaveEntry,
                        onDeleteLeaveEntry = onDeleteLeaveEntry,
                        onAddBulkHolidays = onAddBulkHolidays,
                        onDeleteHoliday = onDeleteHoliday
                    )
                }

                PortalTab.LOGS -> {
                    LogsAndManualTab(
                        employees = employees,
                        recentLogs = recentLogs,
                        onAddManualLog = onAddManualLog,
                        onApproveAutoClosedLog = onApproveAutoClosedLog
                    )
                }

                PortalTab.AUDIT -> {
                    AuditLogsTab(auditLogs = auditLogs)
                }

                PortalTab.SYSTEM -> {
                    if (activeRole == UserRole.ADMIN) {
                        AdminSystemSettingsTab(
                            initialConfig = initialConfig,
                            tabletUsageMode = tabletUsageMode,
                            isLightTheme = isLightTheme,
                            departments = departments,
                            syncDiagnostic = syncDiagnostic,
                            onAddDepartment = onAddDepartment,
                            onRemoveDepartment = onRemoveDepartment,
                            onSetLightTheme = onSetLightTheme,
                            onSaveConfig = onSaveIntegrationConfig,
                            onChangeRolePin = onChangeRolePin,
                            onToggleKioskFlag = onToggleKioskFlag,
                            onSyncSheets = onSyncSheets,
                            onExportBackup = onExportBackup,
                            onImportBackup = onImportBackup,
                            onOpenPdfManual = { title, asset ->
                                selectedPdfDialog = title to asset
                            }
                        )
                    }
                }
            }
        }
    }

    selectedPdfDialog?.let { (docTitle, assetName) ->
        InAppPdfViewerDialog(
            title = docTitle,
            assetFileName = assetName,
            onDismiss = { selectedPdfDialog = null }
        )
    }

    if (showLivePresenceDialog) {
        LivePresenceDialog(
            employees = employees,
            recentLogs = recentLogs,
            onExportEmergencyPdf = onExportEmergencyRollCall,
            onDismiss = { showLivePresenceDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmployeesManagementTab(
    config: IntegrationConfig,
    departments: List<String>,
    employees: List<EmployeeEntity>,
    schedules: List<WorkScheduleEntity>,
    pendingNfcAssignUid: String?,
    onConsumePendingNfcUid: () -> Unit,
    onDownloadCsvTemplate: () -> Unit,
    onImportEmployeesCsv: (Uri) -> Unit,
    onExportAllQrBadgesPdf: () -> Unit,
    onAddEmployee: (String, String, String, String, Long, String?, String?, String?, Int, Int, String?) -> Unit,
    onUpdateEmployee: (Long, String, String, String, String?, String?, String?, String?, Boolean, Long?, Int?, Int?, String?) -> Unit,
    onTransferNfcTag: (Long, String) -> Unit
) {
    val context = LocalContext.current
    var fullName by remember { mutableStateOf("") }
    var tc4 by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var selectedDept by remember(departments) { mutableStateOf(departments.firstOrNull() ?: "Genel") }
    var selectedShiftId by remember(schedules) { mutableStateOf(schedules.firstOrNull { it.isDefault }?.id ?: 1L) }
    var nfcUid by remember { mutableStateOf("") }
    var qrCode by remember { mutableStateOf("") }
    var photoPath by remember { mutableStateOf<String?>(null) }
    var leaveAllowanceStr by remember { mutableStateOf("14") }
    var customRestDay by remember { mutableIntStateOf(0) }
    var assignmentEndDate by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var editingEmployee by remember { mutableStateOf<EmployeeEntity?>(null) }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onImportEmployeesCsv(uri)
    }
    val photoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            photoPath = EmployeePhotoCapture.saveUriToInternalStorage(context, "emp", uri)
        }
    }

    LaunchedEffect(pendingNfcAssignUid) {
        if (!pendingNfcAssignUid.isNullOrBlank()) {
            if (editingEmployee == null) {
                nfcUid = pendingNfcAssignUid
                onConsumePendingNfcUid()
            }
        }
    }

    // ÜST ARAÇ ÇUBUĞU: TOPLU CSV & QR YAKA KARTLARI PDF
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = AppColors.CardSurface,
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(onClick = onDownloadCsvTemplate) {
                Text("CSV Şablon İndir", fontSize = 12.sp)
            }
            OutlinedButton(onClick = { csvLauncher.launch("*/*") }) {
                Text("CSV'den Toplu Yükle", fontSize = 12.sp, color = AppColors.Cyan)
            }
            Button(
                onClick = onExportAllQrBadgesPdf,
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Purple)
            ) {
                Icon(Icons.Default.Badge, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Tüm Personel QR Yaka Kartları (PDF)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    // YENİ PERSONEL EKLEME FORMU
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = AppColors.CardSurface,
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("YENİ PERSONEL KAYDI", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Ad Soyad") },
                    singleLine = true,
                    colors = appFieldColors(),
                    modifier = Modifier.weight(1.5f)
                )
                OutlinedTextField(
                    value = tc4,
                    onValueChange = { tc4 = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("T.C. Son 4") },
                    singleLine = true,
                    colors = appFieldColors(),
                    modifier = Modifier.weight(0.8f)
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter { c -> c.isDigit() }.take(8) },
                    label = { Text("PIN (4-8)") },
                    singleLine = true,
                    colors = appFieldColors(),
                    modifier = Modifier.weight(0.8f)
                )
            }

            Text("Birim / Departman Seçimi:", color = AppColors.TextSecondary, fontSize = 12.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                departments.forEach { dept ->
                    FilterChip(
                        selected = selectedDept.equals(dept, ignoreCase = true),
                        onClick = { selectedDept = dept },
                        label = { Text(dept, fontSize = 11.5.sp) }
                    )
                }
            }

            if (config.multiShiftEnabled && schedules.isNotEmpty()) {
                Text("Atanan Vardiya:", color = AppColors.TextSecondary, fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    schedules.forEach { sc ->
                        FilterChip(
                            selected = selectedShiftId == sc.id,
                            onClick = { selectedShiftId = sc.id },
                            label = { Text(sc.name, fontSize = 11.5.sp) }
                        )
                    }
                }
            }

            if (config.customRestDayEnabled) {
                Text("Kişiye Özel Hafta Tatili Günü:", color = AppColors.TextSecondary, fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    REST_DAY_LABELS.forEach { (dayVal, dayName) ->
                        FilterChip(
                            selected = customRestDay == dayVal,
                            onClick = { customRestDay = dayVal },
                            label = { Text(dayName, fontSize = 11.sp) }
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = leaveAllowanceStr,
                    onValueChange = { leaveAllowanceStr = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text("Yıllık İzin Hakkı (Gün)") },
                    singleLine = true,
                    colors = appFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                if (config.assignmentEndDateEnabled) {
                    OutlinedTextField(
                        value = assignmentEndDate,
                        onValueChange = { assignmentEndDate = it },
                        label = { Text("Görev Bitiş (YYYY-AA-GG)") },
                        singleLine = true,
                        colors = appFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = nfcUid,
                    onValueChange = { nfcUid = it.uppercase() },
                    label = { Text("NFC UID (Kart okutun)") },
                    singleLine = true,
                    colors = appFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = qrCode,
                    onValueChange = { qrCode = it },
                    label = { Text("QR / Barkod Kodu") },
                    singleLine = true,
                    colors = appFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        val suffix = (10..99).random()
                        qrCode = "PER-${tc4.ifEmpty { "0000" }}-$suffix"
                    }
                ) {
                    Text("QR Üret", fontSize = 11.5.sp)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(onClick = { photoPickerLauncher.launch("image/*") }) {
                    Text(if (photoPath != null) "Fotoğraf Seçildi ✓" else "Vesikalık Fotoğraf Seç")
                }
                if (qrCode.isNotBlank()) {
                    QrPreviewBox(qrContent = qrCode, size = 56.dp)
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        onAddEmployee(
                            tc4,
                            pin,
                            fullName,
                            selectedDept,
                            selectedShiftId,
                            photoPath,
                            nfcUid.ifBlank { null },
                            qrCode.ifBlank { null },
                            leaveAllowanceStr.toIntOrNull() ?: 14,
                            customRestDay,
                            assignmentEndDate.ifBlank { null }
                        )
                        fullName = ""
                        tc4 = ""
                        pin = ""
                        nfcUid = ""
                        qrCode = ""
                        photoPath = null
                        assignmentEndDate = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green)
                ) {
                    Text("PERSONELİ KAYDET", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // KAYITLI PERSONEL LİSTESİ
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = AppColors.CardSurface,
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("KAYITLI PERSONELLER (${employees.size})", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("İsim / Birim / Son 4 Ara", fontSize = 11.sp) },
                    singleLine = true,
                    colors = appFieldColors(),
                    modifier = Modifier.width(240.dp)
                )
            }

            val schedMap = remember(schedules) { schedules.associateBy { it.id } }
            val filtered = remember(employees, searchQuery) {
                val q = searchQuery.trim().lowercase()
                if (q.isEmpty()) employees
                else employees.filter {
                    it.fullName.lowercase().contains(q) ||
                        it.department.lowercase().contains(q) ||
                        it.tcLast4.contains(q)
                }
            }

            filtered.forEach { emp ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AppColors.InputSurface, RoundedCornerShape(10.dp))
                        .border(1.dp, AppColors.Border, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EmployeeAvatar(fullName = emp.fullName, photoPath = emp.photoPath, size = 42.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(emp.fullName, color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        val shiftTag = if (config.multiShiftEnabled) " • Vardiya: ${schedMap[emp.shiftId]?.name ?: "Standart"}" else ""
                        val endTag = if (!emp.assignmentEndDate.isNullOrBlank()) " • Bitiş: ${emp.assignmentEndDate}" else ""
                        Text(
                            text = "${emp.department} • Son 4: ${emp.tcLast4} • İzin: ${emp.annualLeaveAllowanceDays}g$shiftTag$endTag",
                            color = AppColors.TextSecondary,
                            fontSize = 11.5.sp
                        )
                        Text(
                            text = "NFC: ${emp.nfcTagId ?: "-"} | QR: ${emp.qrCode ?: "-"}",
                            color = AppColors.TextMuted,
                            fontSize = 10.5.sp
                        )
                    }
                    StatusPill(
                        text = if (emp.isActive) "Aktif" else "Pasif",
                        color = if (emp.isActive) AppColors.Green else AppColors.Red
                    )
                    OutlinedButton(onClick = { editingEmployee = emp }) {
                        Text("Düzenle", fontSize = 11.5.sp)
                    }
                }
            }
        }
    }

    // PERSONEL DÜZENLEME & KAYIP NFC KART DEVRİ PENCERESİ
    editingEmployee?.let { target ->
        var editName by remember(target) { mutableStateOf(target.fullName) }
        var editTc4 by remember(target) { mutableStateOf(target.tcLast4) }
        var editDept by remember(target) { mutableStateOf(target.department) }
        var editNewPin by remember(target) { mutableStateOf("") }
        var editNfc by remember(target) { mutableStateOf(target.nfcTagId ?: "") }
        var editQr by remember(target) { mutableStateOf(target.qrCode ?: "") }
        var editActive by remember(target) { mutableStateOf(target.isActive) }
        var editShiftId by remember(target) { mutableStateOf(target.shiftId) }
        var editLeaveStr by remember(target) { mutableStateOf(target.annualLeaveAllowanceDays.toString()) }
        var editRestDay by remember(target) { mutableIntStateOf(target.customRestDay) }
        var editEndDate by remember(target) { mutableStateOf(target.assignmentEndDate ?: "") }

        LaunchedEffect(pendingNfcAssignUid) {
            if (!pendingNfcAssignUid.isNullOrBlank()) {
                editNfc = pendingNfcAssignUid
                onConsumePendingNfcUid()
            }
        }

        val existingNfcHolder = remember(editNfc, employees) {
            val clean = editNfc.trim().uppercase()
            if (clean.isEmpty()) null
            else employees.firstOrNull { it.id != target.id && it.nfcTagId.equals(clean, ignoreCase = true) }
        }

        AlertDialog(
            onDismissRequest = { editingEmployee = null },
            title = { Text("Personel Düzenle: ${target.fullName}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Ad Soyad") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editTc4,
                            onValueChange = { editTc4 = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text("T.C. Son 4") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = editNewPin,
                            onValueChange = { editNewPin = it.filter { c -> c.isDigit() }.take(8) },
                            label = { Text("Yeni PIN (Boş=Aynı)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        departments.forEach { d ->
                            FilterChip(selected = editDept.equals(d, true), onClick = { editDept = d }, label = { Text(d, fontSize = 11.sp) })
                        }
                    }
                    if (config.multiShiftEnabled) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            schedules.forEach { sc ->
                                FilterChip(selected = editShiftId == sc.id, onClick = { editShiftId = sc.id }, label = { Text(sc.name, fontSize = 11.sp) })
                            }
                        }
                    }
                    if (config.customRestDayEnabled) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            REST_DAY_LABELS.forEach { (dv, dn) ->
                                FilterChip(selected = editRestDay == dv, onClick = { editRestDay = dv }, label = { Text(dn, fontSize = 10.5.sp) })
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editLeaveStr,
                            onValueChange = { editLeaveStr = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Yıllık İzin (Gün)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (config.assignmentEndDateEnabled) {
                            OutlinedTextField(
                                value = editEndDate,
                                onValueChange = { editEndDate = it },
                                label = { Text("Bitiş (YYYY-AA-GG)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = editNfc,
                        onValueChange = { editNfc = it.uppercase() },
                        label = { Text("NFC Kart UID (Yeni kart okutun)") },
                        singleLine = true
                    )
                    if (existingNfcHolder != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AppColors.Amber.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, AppColors.Amber)
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Bu NFC kart şu an '${existingNfcHolder.fullName}' üzerinde kayıtlı.",
                                    color = AppColors.Amber,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Button(
                                    onClick = {
                                        onTransferNfcTag(target.id, editNfc)
                                        editingEmployee = null
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Amber)
                                ) {
                                    Text("KARTI BU PERSONELE DEVRET", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editQr,
                            onValueChange = { editQr = it },
                            label = { Text("QR / Barkod") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (editQr.isNotBlank()) {
                            QrPreviewBox(qrContent = editQr, size = 56.dp)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Personel Aktif Durumda")
                        Switch(checked = editActive, onCheckedChange = { editActive = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateEmployee(
                            target.id,
                            editName,
                            editTc4,
                            editDept,
                            editNewPin.ifBlank { null },
                            null,
                            editNfc.ifBlank { null },
                            editQr.ifBlank { null },
                            editActive,
                            editShiftId,
                            editLeaveStr.toIntOrNull(),
                            editRestDay,
                            editEndDate.ifBlank { null }
                        )
                        editingEmployee = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green)
                ) {
                    Text("Kaydet")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingEmployee = null }) { Text("İptal") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LogsAndManualTab(
    employees: List<EmployeeEntity>,
    recentLogs: List<AttendanceLogEntity>,
    onAddManualLog: (Long, EventType, String, String, String) -> Unit,
    onApproveAutoClosedLog: (Long) -> Unit
) {
    val activeEmps = remember(employees) { employees.filter { it.isActive && !it.isDeleted } }
    var selectedEmpId by remember(activeEmps) { mutableStateOf(activeEmps.firstOrNull()?.id ?: 0L) }
    var selectedEvent by remember { mutableStateOf(EventType.OUT) }
    var dateStr by remember { mutableStateOf(LocalDate.now().toString()) }
    var timeStr by remember { mutableStateOf("17:00") }
    var noteStr by remember { mutableStateOf("") }
    var proofPhotoViewerPath by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(activeEmps) {
        if (selectedEmpId == 0L && activeEmps.isNotEmpty()) selectedEmpId = activeEmps.first().id
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = AppColors.CardSurface,
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("MANUEL HAREKET / EKSİK ÇIKIŞ EKLE", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                activeEmps.forEach { emp ->
                    FilterChip(
                        selected = selectedEmpId == emp.id,
                        onClick = { selectedEmpId = emp.id },
                        label = { Text("${emp.fullName} (${emp.tcLast4})", fontSize = 11.5.sp) }
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(EventType.IN, EventType.OUT, EventType.BREAK_START, EventType.BREAK_END, EventType.TASK_OUT, EventType.TASK_IN).forEach { ev ->
                    val lbl = when (ev) {
                        EventType.IN -> "Giriş"
                        EventType.OUT -> "Çıkış"
                        EventType.BREAK_START -> "Mola Başlat"
                        EventType.BREAK_END -> "Mola Bitir"
                        EventType.TASK_OUT -> "Görevli Çıkış"
                        EventType.TASK_IN -> "Görev Dönüş"
                    }
                    FilterChip(selected = selectedEvent == ev, onClick = { selectedEvent = ev }, label = { Text(lbl, fontSize = 11.5.sp) })
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = dateStr,
                    onValueChange = { dateStr = it },
                    label = { Text("Tarih (YYYY-AA-GG)") },
                    singleLine = true,
                    colors = appFieldColors(),
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                )
                Box(modifier = Modifier.weight(1f).padding(top = 6.dp)) {
                    SmartTimeInputField("Saat", timeStr, { timeStr = it }, Modifier.fillMaxWidth())
                }
                OutlinedTextField(
                    value = noteStr,
                    onValueChange = { noteStr = it },
                    label = { Text("Açıklama") },
                    singleLine = true,
                    colors = appFieldColors(),
                    modifier = Modifier.weight(1.2f).heightIn(min = 56.dp)
                )
            }
            Button(
                onClick = {
                    if (selectedEmpId > 0L) {
                        onAddManualLog(selectedEmpId, selectedEvent, dateStr, timeStr, noteStr)
                        noteStr = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("MANUEL HAREKETİ KAYDET", fontWeight = FontWeight.Bold)
            }
        }
    }

    val empMap = remember(employees) { employees.associateBy { it.id } }
    val zoneId = remember { ZoneId.systemDefault() }
    val fmt = remember { DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm") }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = AppColors.CardSurface,
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("SON GİRİŞ-ÇIKIŞ HAREKETLERİ", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            recentLogs.take(40).forEach { log ->
                val emp = empMap[log.employeeId]
                val dt = Instant.ofEpochMilli(log.timestampEpoch).atZone(zoneId).format(fmt)
                val (evLabel, evColor) = eventDisplayLabelAndColor(log.eventType)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AppColors.InputSurface, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(emp?.fullName ?: "Bilinmeyen", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        val gateStr = if (log.gateLabel.isNotBlank()) " • Kapı: ${log.gateLabel}" else ""
                        Text("$dt • Yöntem: ${log.authMethod.name}$gateStr", color = AppColors.TextSecondary, fontSize = 11.sp)
                        if (log.isAutoClosed) {
                            Text(
                                text = if (log.autoCloseApproved) "✓ Otomatik Kapatıldı (Onaylandı)" else "⚠ Otomatik Kapatıldı (Onay Bekliyor)",
                                color = if (log.autoCloseApproved) AppColors.Green else AppColors.Amber,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (!log.photoPath.isNullOrBlank() && File(log.photoPath).exists()) {
                        OutlinedButton(onClick = { proofPhotoViewerPath = log.photoPath }) {
                            Text("Kanıt Foto", fontSize = 11.sp)
                        }
                    }
                    if (log.isAutoClosed && !log.autoCloseApproved) {
                        Button(
                            onClick = { onApproveAutoClosedLog(log.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.Amber)
                        ) {
                            Text("Onayla", fontSize = 11.sp)
                        }
                    }
                    StatusPill(text = evLabel, color = evColor)
                }
            }
        }
    }

    proofPhotoViewerPath?.let { p ->
        val bmp = remember(p) { BitmapFactory.decodeFile(p)?.asImageBitmap() }
        AlertDialog(
            onDismissRequest = { proofPhotoViewerPath = null },
            title = { Text("Geçiş Doğrulama Fotoğrafı") },
            text = {
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "Kanıt Fotoğrafı",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                    )
                } else {
                    Text("Fotoğraf dosyası bulunamadı.")
                }
            },
            confirmButton = {
                Button(onClick = { proofPhotoViewerPath = null }) { Text("Kapat") }
            }
        )
    }
}

@Composable
private fun AuditLogsTab(auditLogs: List<AuditLogEntity>) {
    val zoneId = remember { ZoneId.systemDefault() }
    val fmt = remember { DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss") }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = AppColors.CardSurface,
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("DENETİM VE GÜVENLİK KAYITLARI (${auditLogs.size})", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            auditLogs.take(60).forEach { item ->
                val dt = Instant.ofEpochMilli(item.createdAtEpoch).atZone(zoneId).format(fmt)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AppColors.InputSurface, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${item.action} (${item.actorRole})", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        Text(item.afterSummary ?: "-", color = AppColors.TextSecondary, fontSize = 11.5.sp)
                    }
                    Text(dt, color = AppColors.TextMuted, fontSize = 10.5.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminSystemSettingsTab(
    initialConfig: IntegrationConfig,
    tabletUsageMode: TabletUsageMode,
    isLightTheme: Boolean,
    departments: List<String>,
    syncDiagnostic: SyncDiagnosticResult,
    onAddDepartment: (String) -> Unit,
    onRemoveDepartment: (String) -> Unit,
    onSetLightTheme: (Boolean) -> Unit,
    onSaveConfig: (IntegrationConfig) -> Unit,
    onChangeRolePin: (UserRole, String) -> Unit,
    onToggleKioskFlag: (Boolean) -> Unit,
    onSyncSheets: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: (Uri) -> Unit,
    onOpenPdfManual: (title: String, assetFileName: String) -> Unit
) {
    val context = LocalContext.current
    var instName by remember(initialConfig) { mutableStateOf(initialConfig.institutionName) }
    var logoPath by remember(initialConfig) { mutableStateOf(initialConfig.institutionLogoPath) }
    var gateLabel by remember(initialConfig) { mutableStateOf(initialConfig.gateLabel) }
    var webhookUrl by remember(initialConfig) { mutableStateOf(initialConfig.webhookUrl) }
    var adminEmail by remember(initialConfig) { mutableStateOf(initialConfig.adminEmail) }
    var multiGateSync by remember(initialConfig) { mutableStateOf(initialConfig.multiGateSheetsSyncEnabled) }
    var aiMode by remember(initialConfig) { mutableStateOf(initialConfig.aiMode) }
    var aiEndpoint by remember(initialConfig) { mutableStateOf(initialConfig.externalAiEndpoint) }
    var aiKey by remember(initialConfig) { mutableStateOf(initialConfig.externalAiApiKey) }

    // Yönetici güvenlik & donanım anahtarları
    var camProof by remember(initialConfig) { mutableStateOf(initialConfig.frontCameraProofEnabled) }
    var lockTask by remember(initialConfig) { mutableStateOf(initialConfig.kioskLockTaskEnabled) }
    var prominentConfirm by remember(initialConfig) { mutableStateOf(initialConfig.prominentConfirmCardEnabled) }
    var leaveQueryOn by remember(initialConfig) { mutableStateOf(initialConfig.kioskLeaveBalanceQueryEnabled) }
    var statusQueryOn by remember(initialConfig) { mutableStateOf(initialConfig.kioskAttendanceStatusQueryEnabled) }
    var burnInOn by remember(initialConfig) { mutableStateOf(initialConfig.burnInSaverEnabled) }
    var burnInSecStr by remember(initialConfig) { mutableStateOf(initialConfig.burnInIdleSeconds.toString()) }
    var doubleTapOn by remember(initialConfig) { mutableStateOf(initialConfig.doubleTapGuardEnabled) }
    var doubleTapMinStr by remember(initialConfig) { mutableStateOf(initialConfig.doubleTapGuardMinutes.toString()) }
    var geofenceOn by remember(initialConfig) { mutableStateOf(initialConfig.handheldGeofenceEnabled) }
    var allowedSsid by remember(initialConfig) { mutableStateOf(initialConfig.allowedWifiSsid) }
    var geoLatStr by remember(initialConfig) { mutableStateOf(if (initialConfig.geofenceLat != 0.0) initialConfig.geofenceLat.toString() else "") }
    var geoLonStr by remember(initialConfig) { mutableStateOf(if (initialConfig.geofenceLon != 0.0) initialConfig.geofenceLon.toString() else "") }
    var geoRadStr by remember(initialConfig) { mutableStateOf(initialConfig.geofenceRadiusMeters.toString()) }
    var extScannerOn by remember(initialConfig) { mutableStateOf(initialConfig.externalScannerModeEnabled) }
    var nightBackupOn by remember(initialConfig) { mutableStateOf(initialConfig.autoNightBackupEnabled) }
    var nightBackupHourStr by remember(initialConfig) { mutableStateOf(initialConfig.autoNightBackupHour.toString()) }
    var bootStartOn by remember(initialConfig) { mutableStateOf(initialConfig.bootAutoStartEnabled) }
    var powerMonitorOn by remember(initialConfig) { mutableStateOf(initialConfig.powerThermalMonitorEnabled) }

    var newDeptName by remember { mutableStateOf("") }
    var newAdminPin by remember { mutableStateOf("") }
    var newHrPin by remember { mutableStateOf("") }

    val logoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val saved = EmployeePhotoCapture.saveUriToInternalStorage(context, "logo", uri)
            if (saved != null) logoPath = saved
        }
    }
    val backupRestoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onImportBackup(uri)
    }

    // 1. KURUM KİMLİĞİ & ÇOKLU KAPI AYARLARI
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = AppColors.CardSurface,
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("1. KURUM KİMLİĞİ, TEMA VE ÇOKLU KAPI ETİKETİ", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = instName,
                    onValueChange = { instName = it },
                    label = { Text("Kurum / İşletme Adı") },
                    singleLine = true,
                    colors = appFieldColors(),
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = gateLabel,
                    onValueChange = { gateLabel = it },
                    label = { Text("Bu Tabletin Kapı Etiketi") },
                    singleLine = true,
                    colors = appFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { logoLauncher.launch("image/*") }) {
                    Text(if (logoPath.isNotBlank()) "Logo Yüklendi ✓" else "Kurum Logosu Seç")
                }
                FilterChip(
                    selected = !isLightTheme,
                    onClick = { onSetLightTheme(false) },
                    label = { Text("Kurumsal Koyu Tema") }
                )
                FilterChip(
                    selected = isLightTheme,
                    onClick = { onSetLightTheme(true) },
                    label = { Text("Aydınlık Tema") }
                )
                FilterChip(
                    selected = tabletUsageMode == TabletUsageMode.KIOSK,
                    onClick = { onToggleKioskFlag(true) },
                    label = { Text("Sabit Kiosk") }
                )
                FilterChip(
                    selected = tabletUsageMode == TabletUsageMode.HANDHELD,
                    onClick = { onToggleKioskFlag(false) },
                    label = { Text("Elde Taşıma") }
                )
            }
        }
    }

    // 2. GOOGLE SHEETS ÇOKLU KAPI SENKRONİZASYONU & TANI GÜNLÜĞÜ
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = AppColors.CardSurface,
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("2. GOOGLE SHEETS ÇOKLU KAPI SENKRONİZASYONU & TANI GÜNLÜĞÜ", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            OutlinedTextField(
                value = webhookUrl,
                onValueChange = { webhookUrl = it },
                label = { Text("Google Apps Script Web App URL (/exec)") },
                singleLine = true,
                colors = appFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            val assetsCtx = LocalContext.current
            val clipboardMgr = LocalClipboardManager.current
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            assetsCtx.assets.open("Code.gs").bufferedReader().use { it.readText() }
                        }.onSuccess { scriptText ->
                            clipboardMgr.setText(AnnotatedString(scriptText))
                            android.widget.Toast.makeText(assetsCtx, "Code.gs panoya kopyalandı.", android.widget.Toast.LENGTH_SHORT).show()
                        }.onFailure {
                            android.widget.Toast.makeText(assetsCtx, "Gömülü Code.gs bulunamadı.", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Code.gs Kopyala", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        runCatching {
                            assetsCtx.assets.open("Code.gs").bufferedReader().use { it.readText() }
                        }.onSuccess { scriptText ->
                            val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_SUBJECT, "PDKS Google Apps Script (Code.gs)")
                                putExtra(android.content.Intent.EXTRA_TEXT, scriptText)
                            }
                            assetsCtx.startActivity(android.content.Intent.createChooser(shareIntent, "Code.gs Paylaş"))
                        }.onFailure {
                            android.widget.Toast.makeText(assetsCtx, "Gömülü Code.gs bulunamadı.", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Code.gs Paylaş", fontSize = 12.sp)
                }
            }
            OutlinedTextField(
                value = adminEmail,
                onValueChange = { adminEmail = it },
                label = { Text("Yönetici Bildirim E-Postası (+1 Saat Raporu)") },
                singleLine = true,
                colors = appFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            FeatureToggleRow(
                title = "Çoklu Kapı Çift Yönlü Eşitleme (Google Sheets)",
                subtitle = "Birden fazla kapı tableti arasında hareketleri, personelleri, vardiyaları ve izinleri otomatik eşitler.",
                checked = multiGateSync,
                onCheckedChange = { multiGateSync = it },
                badgeText = "Çoklu Kapı",
                badgeColor = AppColors.Teal
            )

            // TANI GÜNLÜĞÜ KUTUSU
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppColors.InputSurface, RoundedCornerShape(8.dp))
                    .border(1.dp, if (syncDiagnostic.success) AppColors.Green.copy(alpha = 0.5f) else AppColors.Red, RoundedCornerShape(8.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Senkronizasyon Tanı Günlüğü (Son Kontrol: ${syncDiagnostic.syncedAtFormatted})",
                    color = AppColors.TextSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = syncDiagnostic.statusSummary,
                    color = if (syncDiagnostic.success) AppColors.Green else AppColors.Red,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            OutlinedButton(onClick = onSyncSheets, modifier = Modifier.fillMaxWidth()) {
                Text("ŞİMDİ SENKRONİZE ET VE BAĞLANTIYI TEST ET", color = AppColors.Cyan, fontWeight = FontWeight.Bold)
            }
        }
    }

    // 3. YÖNETİCİ GÜVENLİK, DONANIM VE KİOSK SEÇENEKLERİ
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = AppColors.CardSurface,
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("3. KİOSK GÜVENLİK VE DONANIM MODÜLLERİ", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                StatusPill(text = "Sadece Yönetici", color = AppColors.Red)
            }

            FeatureToggleRow(
                title = "Tam Ekran Kiosk Sabitleme (LockTask) & Yan Tuş Koruması",
                subtitle = "Uygulamadan çıkışı ve ses tuşlarını kilitler; yan tuşlara basıldığında 3 saniyelik uyarı şeridi gösterir.",
                checked = lockTask,
                onCheckedChange = { lockTask = it }
            )
            FeatureToggleRow(
                title = "Giriş-Çıkışta Ön Kamera Kanıt Fotoğrafı",
                subtitle = "PIN ve QR geçişlerinde sessiz olay fotoğrafı çeker; 30 günden eski kayıtları otomatik temizler.",
                checked = camProof,
                onCheckedChange = { camProof = it }
            )
            FeatureToggleRow(
                title = "Belirgin 'GİRİŞ / ÇIKIŞ BAŞARILI' Onay Kartı",
                subtitle = "İşlem tamamlandığında ekran ortasında büyük puntolu onay kartı gösterir.",
                checked = prominentConfirm,
                onCheckedChange = { prominentConfirm = it }
            )
            FeatureToggleRow(
                title = "Kiosk Ekranında Kalan Yıllık İzin Bakiyesi Sorgulama",
                subtitle = "Personelin T.C. Son 4 + PIN ile kalan yıllık izin gününü sorgulamasına izin verir.",
                checked = leaveQueryOn,
                onCheckedChange = { leaveQueryOn = it }
            )
            FeatureToggleRow(
                title = "Kiosk Ekranında Aylık Devam Durumu Sorgulama",
                subtitle = "İzin bakiyesinden bağımsız olarak personelin o ayki çalışma saati ve geç kalma sayısını gösterir.",
                checked = statusQueryOn,
                onCheckedChange = { statusQueryOn = it }
            )
            FeatureToggleRow(
                title = "Minimum Geçiş Aralığı Koruması (Çift Okutma Onayı)",
                subtitle = "Kısa süre içinde yapılan ikinci okutmada doğrudan çıkış yerine onay penceresi açar.",
                checked = doubleTapOn,
                onCheckedChange = { doubleTapOn = it }
            )
            if (doubleTapOn) {
                OutlinedTextField(
                    value = doubleTapMinStr,
                    onValueChange = { doubleTapMinStr = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("Çift Okutma Koruma Süresi (Dakika, örn: 15)") },
                    singleLine = true,
                    colors = appFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            FeatureToggleRow(
                title = "Ekran Yanma Koruması & Gece Parlaklık Tasarrufu",
                subtitle = "Hareketsizlik süresi dolduğunda ekranı karartıp saati yavaşça kaydırır.",
                checked = burnInOn,
                onCheckedChange = { burnInOn = it }
            )
            if (burnInOn) {
                OutlinedTextField(
                    value = burnInSecStr,
                    onValueChange = { burnInSecStr = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("Bekleme Süresi (Saniye, örn: 180)") },
                    singleLine = true,
                    colors = appFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            FeatureToggleRow(
                title = "Elde Taşıma Modu Kurum Wi-Fi (SSID) / GPS Konum Çiti",
                subtitle = "Tablet elde taşınırken yalnızca belirlenen kurum Wi-Fi ağında veya konum yarıçapında geçişe izin verir.",
                checked = geofenceOn,
                onCheckedChange = { geofenceOn = it }
            )
            if (geofenceOn) {
                OutlinedTextField(
                    value = allowedSsid,
                    onValueChange = { allowedSsid = it },
                    label = { Text("İzinli Kurum Wi-Fi Adı (SSID)") },
                    singleLine = true,
                    colors = appFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = geoLatStr,
                        onValueChange = { geoLatStr = it },
                        label = { Text("Enlem (Lat)") },
                        singleLine = true,
                        colors = appFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = geoLonStr,
                        onValueChange = { geoLonStr = it },
                        label = { Text("Boylam (Lon)") },
                        singleLine = true,
                        colors = appFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = geoRadStr,
                        onValueChange = { geoRadStr = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Yarıçap (m)") },
                        singleLine = true,
                        colors = appFieldColors(),
                        modifier = Modifier.weight(0.9f)
                    )
                }
            }
            FeatureToggleRow(
                title = "Harici USB / Bluetooth Barkod Okuyucu Dinleyicisi",
                subtitle = "Metin kutusuna tıklamaya gerek kalmadan harici okuyucudan gelen QR/barkodları yakalar.",
                checked = extScannerOn,
                onCheckedChange = { extScannerOn = it }
            )
            FeatureToggleRow(
                title = "Otomatik Gece Yerel Yedekleme Planlayıcısı",
                subtitle = "Her gece belirlenen saatte Download/PersonelTakipYedek klasörüne son 7 günü koruyarak JSON yedeği alır.",
                checked = nightBackupOn,
                onCheckedChange = { nightBackupOn = it }
            )
            if (nightBackupOn) {
                OutlinedTextField(
                    value = nightBackupHourStr,
                    onValueChange = { nightBackupHourStr = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text("Gece Yedekleme Saati (0-23, örn: 2)") },
                    singleLine = true,
                    colors = appFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            FeatureToggleRow(
                title = "Cihaz Açılışında Otomatik Başlatma (BOOT_COMPLETED)",
                subtitle = "Elektrik kesintisi veya yeniden başlatma sonrasında uygulamayı otomatik açar.",
                checked = bootStartOn,
                onCheckedChange = { bootStartOn = it }
            )
            FeatureToggleRow(
                title = "Güç Kesintisi & Aşırı Isınma İzleme (45°C / %20 Pil)",
                subtitle = "Şarj kesildiğinde veya tablet aşırı ısındığında Kiosk üst çubuğunda uyarı verir.",
                checked = powerMonitorOn,
                onCheckedChange = { powerMonitorOn = it }
            )

            // AI ASİSTAN MODU
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = aiMode == AiAssistantMode.LOCAL_RULE_ENGINE,
                    onClick = { aiMode = AiAssistantMode.LOCAL_RULE_ENGINE },
                    label = { Text("Çevrimdışı Yerel AI") }
                )
                FilterChip(
                    selected = aiMode == AiAssistantMode.EXTERNAL_LLM,
                    onClick = { aiMode = AiAssistantMode.EXTERNAL_LLM },
                    label = { Text("Harici AI Endpoint") }
                )
            }
            if (aiMode == AiAssistantMode.EXTERNAL_LLM) {
                OutlinedTextField(value = aiEndpoint, onValueChange = { aiEndpoint = it }, label = { Text("Harici AI Endpoint URL") }, singleLine = true, colors = appFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = aiKey, onValueChange = { aiKey = it }, label = { Text("Harici AI API Anahtarı") }, singleLine = true, colors = appFieldColors(), modifier = Modifier.fillMaxWidth())
            }

            Button(
                onClick = {
                    onSaveConfig(
                        initialConfig.copy(
                            institutionName = instName,
                            institutionLogoPath = logoPath,
                            gateLabel = gateLabel,
                            webhookUrl = webhookUrl,
                            adminEmail = adminEmail,
                            multiGateSheetsSyncEnabled = multiGateSync,
                            aiMode = aiMode,
                            externalAiEndpoint = aiEndpoint,
                            externalAiApiKey = aiKey,
                            frontCameraProofEnabled = camProof,
                            kioskLockTaskEnabled = lockTask,
                            prominentConfirmCardEnabled = prominentConfirm,
                            kioskLeaveBalanceQueryEnabled = leaveQueryOn,
                            kioskAttendanceStatusQueryEnabled = statusQueryOn,
                            burnInSaverEnabled = burnInOn,
                            burnInIdleSeconds = burnInSecStr.toIntOrNull() ?: 180,
                            doubleTapGuardEnabled = doubleTapOn,
                            doubleTapGuardMinutes = doubleTapMinStr.toIntOrNull() ?: 15,
                            handheldGeofenceEnabled = geofenceOn,
                            allowedWifiSsid = allowedSsid,
                            geofenceLat = geoLatStr.toDoubleOrNull() ?: 0.0,
                            geofenceLon = geoLonStr.toDoubleOrNull() ?: 0.0,
                            geofenceRadiusMeters = geoRadStr.toIntOrNull() ?: 150,
                            externalScannerModeEnabled = extScannerOn,
                            autoNightBackupEnabled = nightBackupOn,
                            autoNightBackupHour = nightBackupHourStr.toIntOrNull() ?: 2,
                            bootAutoStartEnabled = bootStartOn,
                            powerThermalMonitorEnabled = powerMonitorOn
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("TÜM SİSTEM AYARLARINI KAYDET", fontWeight = FontWeight.Bold)
            }
        }
    }

    // 4. BİRİM YÖNETİMİ, ŞİFRE / PUK & YEDEKLEME
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = AppColors.CardSurface,
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("4. BİRİMLER, YETKİLİ ŞİFRELERİ, PUK KODU VE YEDEKLEME", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newDeptName,
                    onValueChange = { newDeptName = it },
                    label = { Text("Yeni Birim Adı") },
                    singleLine = true,
                    colors = appFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        onAddDepartment(newDeptName)
                        newDeptName = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Cyan)
                ) {
                    Text("Birim Ekle")
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                departments.forEach { d ->
                    FilterChip(
                        selected = true,
                        onClick = { onRemoveDepartment(d) },
                        label = { Text("$d  ✕", fontSize = 11.5.sp) }
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newAdminPin,
                    onValueChange = { newAdminPin = it.filter { c -> c.isDigit() }.take(8) },
                    label = { Text("Yeni Yönetici PIN") },
                    singleLine = true,
                    colors = appFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { onChangeRolePin(UserRole.ADMIN, newAdminPin); newAdminPin = "" }) {
                    Text("Değiştir")
                }
                OutlinedTextField(
                    value = newHrPin,
                    onValueChange = { newHrPin = it.filter { c -> c.isDigit() }.take(8) },
                    label = { Text("Yeni İK PIN") },
                    singleLine = true,
                    colors = appFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { onChangeRolePin(UserRole.HR, newHrPin); newHrPin = "" }) {
                    Text("Değiştir")
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = AppColors.Amber.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, AppColors.Amber)
            ) {
                Text(
                    text = "Acil Durum Kurtarma Kodu (PUK): ${initialConfig.emergencyPukCode}  (Yönetici PIN unutulursa 5 hatalı girişten sonra kullanılır)",
                    color = AppColors.Amber,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onExportBackup,
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Blue),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Tam Yedek Al (JSON + Görseller)", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { backupRestoreLauncher.launch("application/json") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Yedekten Geri Yükle (JSON)", fontSize = 12.sp)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onOpenPdfManual("Kullanım Kılavuzu (v0.7.0)", PdfAssetHelper.ASSET_USER_MANUAL) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Kullanım Kılavuzu (PDF Aç)", color = AppColors.Cyan, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { onOpenPdfManual("Sistem Özellikleri (v0.7.0)", PdfAssetHelper.ASSET_FEATURE_GUIDE) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Sistem Özellikleri (PDF Aç)", color = AppColors.Teal, fontSize = 12.sp)
                }
            }

            Text(
                text = "Sürüm: v${BuildConfig.VERSION_NAME} (Derleme ${BuildConfig.VERSION_CODE}) • KVKK 2026/921 Uyumlu Çevrimdışı PDKS",
                color = AppColors.TextMuted,
                fontSize = 11.sp
            )
        }
    }
}
