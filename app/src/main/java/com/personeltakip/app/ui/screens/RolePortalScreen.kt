package com.personeltakip.app.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.personeltakip.app.data.local.WorkScheduleEntity
import com.personeltakip.app.data.model.AiAssistantMode
import com.personeltakip.app.data.model.EventType
import com.personeltakip.app.data.model.HolidayType
import com.personeltakip.app.data.model.TabletUsageMode
import com.personeltakip.app.data.model.UserRole
import com.personeltakip.app.domain.AdminIntegrationConfig
import com.personeltakip.app.domain.EmployeePhotoCapture
import com.personeltakip.app.domain.MonthlyReportCalculator
import com.personeltakip.app.ui.components.BrandHeaderBlock
import com.personeltakip.app.ui.components.EmployeeAvatar
import com.personeltakip.app.ui.components.SmartTimeInputField
import com.personeltakip.app.ui.components.StatusPill
import com.personeltakip.app.ui.components.eventDisplayLabelAndColor
import com.personeltakip.app.ui.components.normalizeClockTime
import com.personeltakip.app.ui.theme.AppColors
import com.personeltakip.app.ui.theme.appFieldColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private data class DayOption(val label: String, val bit: Int)

private val weekDays = listOf(
    DayOption("Pzt", 1),
    DayOption("Sal", 2),
    DayOption("Çar", 4),
    DayOption("Per", 8),
    DayOption("Cum", 16),
    DayOption("Cmt", 32),
    DayOption("Paz", 64)
)

private enum class PortalTab(val title: String, val icon: ImageVector) {
    EMPLOYEES("Personel Yönetimi", Icons.Default.Person),
    LOGS("Hareketler & Manuel", Icons.Default.Refresh),
    SCHEDULE_HOLIDAY("Mesai & Tatil", Icons.Default.DateRange),
    SETTINGS("Sistem Ayarları", Icons.Default.Settings),
    AUDIT("Denetim Kayıtları", Icons.Default.Info)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RolePortalScreen(
    activeRole: UserRole?,
    tabletUsageMode: TabletUsageMode,
    isLightTheme: Boolean,
    departments: List<String>,
    employees: List<EmployeeEntity>,
    holidays: List<HolidayEntryEntity>,
    recentLogs: List<AttendanceLogEntity>,
    auditLogs: List<AuditLogEntity>,
    initialConfig: AdminIntegrationConfig,
    defaultSchedule: WorkScheduleEntity?,
    pendingNfcAssignUid: String?,
    onConsumePendingNfcUid: () -> Unit,
    onAddDepartment: (String) -> Unit,
    onRemoveDepartment: (String) -> Unit,
    onSetLightTheme: (Boolean) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: (Uri) -> Unit,
    onDownloadCsvTemplate: () -> Unit,
    onImportEmployeesCsv: (Uri) -> Unit,
    onLoginRole: (UserRole, String) -> Unit,
    onLogoutRole: () -> Unit,
    onAddEmployee: (tcLast4: String, pin: String, fullName: String, department: String, photoPath: String?, nfcTagId: String?, qrCode: String?) -> Unit,
    onUpdateEmployee: (id: Long, fullName: String, tcLast4: String, department: String, newPin: String?, photoPath: String?, nfcTagId: String?, qrCode: String?, isActive: Boolean) -> Unit,
    onAddManualLog: (employeeId: Long, eventType: EventType, dateIso: String, timeHm: String, note: String) -> Unit,
    onUpdateSchedule: (workDaysMask: Int, startMinutes: Int, endMinutes: Int, graceMinutes: Int, breakTracking: Boolean) -> Unit,
    onAddBulkHolidays: (rawText: String, type: HolidayType) -> Unit,
    onDeleteHoliday: (holidayId: Long) -> Unit,
    onSaveIntegrationConfig: (AdminIntegrationConfig) -> Unit,
    onChangeRolePin: (UserRole, String) -> Unit,
    onToggleKioskFlag: (Boolean) -> Unit,
    onOpenMonthlyReport: () -> Unit,
    onOpenManagerAi: () -> Unit,
    onSyncSheets: () -> Unit,
    onBackToKiosk: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(PortalTab.EMPLOYEES) }
    var pinInput by remember { mutableStateOf("") }

    // Personel form state
    var searchQuery by remember { mutableStateOf("") }
    var editingEmployeeId by remember { mutableStateOf<Long?>(null) }
    var empName by remember { mutableStateOf("") }
    var empTc4 by remember { mutableStateOf("") }
    var empPin by remember { mutableStateOf("") }
    var empDept by remember { mutableStateOf("") }
    var empPhotoPath by remember { mutableStateOf("") }
    var empNfcTag by remember { mutableStateOf("") }
    var empQrCode by remember { mutableStateOf("") }
    var empIsActive by remember { mutableStateOf(true) }

    LaunchedEffect(departments, editingEmployeeId) {
        if (editingEmployeeId == null) {
            if (departments.isEmpty()) {
                empDept = ""
            } else if (empDept.isBlank() || departments.none { it.equals(empDept, ignoreCase = true) }) {
                empDept = departments.first()
            }
        }
    }

    // Manuel hareket state
    val activeEmployees = remember(employees) { employees.filter { it.isActive } }
    var manualEmpId by remember { mutableStateOf<Long?>(null) }
    var manualEventType by remember { mutableStateOf(EventType.OUT) }
    var manualDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var manualTime by remember { mutableStateOf("17:00") }
    var manualNote by remember { mutableStateOf("") }

    LaunchedEffect(activeEmployees) {
        if (activeEmployees.size == 1) {
            manualEmpId = activeEmployees.first().id
        } else if (manualEmpId != null && activeEmployees.none { it.id == manualEmpId }) {
            manualEmpId = null
        }
    }

    // Mesai & Tatil state (Varsayılan 08:00 - 17:00 -> 480 - 1020 dk)
    var workDaysMask by remember(defaultSchedule) { mutableIntStateOf(defaultSchedule?.workDaysMask ?: 31) }
    var shiftStartText by remember(defaultSchedule) {
        mutableStateOf(MonthlyReportCalculator.formatMinutesAsTime(defaultSchedule?.shiftStartMinutes ?: 480))
    }
    var shiftEndText by remember(defaultSchedule) {
        mutableStateOf(MonthlyReportCalculator.formatMinutesAsTime(defaultSchedule?.shiftEndMinutes ?: 1020))
    }
    var graceText by remember(defaultSchedule) { mutableStateOf((defaultSchedule?.graceMinutes ?: 10).toString()) }
    var breakTrackingEnabled by remember(defaultSchedule) { mutableStateOf(defaultSchedule?.breakTrackingEnabled ?: true) }
    var holidayBulkText by remember { mutableStateOf("") }

    // Ayarlar & Birim state
    var institutionName by remember(initialConfig) { mutableStateOf(initialConfig.institutionName) }
    var institutionLogoPath by remember(initialConfig) { mutableStateOf(initialConfig.institutionLogoPath) }
    var adminEmail by remember(initialConfig) { mutableStateOf(initialConfig.adminReportEmail) }
    var sheetsWebhook by remember(initialConfig) { mutableStateOf(initialConfig.sheetsWebhookUrl) }
    var aiEndpoint by remember(initialConfig) { mutableStateOf(initialConfig.aiEndpointUrl) }
    var aiApiKey by remember(initialConfig) { mutableStateOf(initialConfig.aiApiKey) }
    var aiMode by remember(initialConfig) { mutableStateOf(initialConfig.aiMode) }
    var newAdminPin by remember { mutableStateOf("") }
    var newHrPin by remember { mutableStateOf("") }
    var newDeptInput by remember { mutableStateOf("") }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            empPhotoPath = EmployeePhotoCapture.saveBitmapToInternalStorage(
                context = context,
                prefix = "emp_${empTc4.ifBlank { "0000" }}",
                bitmap = bitmap
            )
            Toast.makeText(context, "Fotoğraf kaydedildi.", Toast.LENGTH_SHORT).show()
        }
    }

    val empGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val saved = EmployeePhotoCapture.saveUriToInternalStorage(
                context = context,
                prefix = "emp_${empTc4.ifBlank { "0000" }}",
                uri = uri
            )
            if (saved != null) {
                empPhotoPath = saved
                Toast.makeText(context, "Fotoğraf galeriden seçildi.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val logoGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val saved = EmployeePhotoCapture.saveUriToInternalStorage(
                context = context,
                prefix = "institution_logo",
                uri = uri,
                folderName = "branding"
            )
            if (saved != null) {
                institutionLogoPath = saved
                Toast.makeText(context, "Kurum logosu seçildi. Kaydet butonuna basın.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportBackup(uri)
        }
    }

    val csvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportEmployeesCsv(uri)
        }
    }

    LaunchedEffect(pendingNfcAssignUid) {
        if (!pendingNfcAssignUid.isNullOrBlank() && selectedTab == PortalTab.EMPLOYEES) {
            empNfcTag = pendingNfcAssignUid
            onConsumePendingNfcUid()
        }
    }

    val employeesById = remember(employees) { employees.associateBy { it.id } }
    val filteredEmployees = remember(employees, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) employees
        else employees.filter {
            it.fullName.lowercase().contains(q) ||
                it.department.lowercase().contains(q) ||
                it.tcLast4.contains(q)
        }
    }
    val logTimeFormatter = remember { DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm") }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.Background)
    ) {
        val isCompact = maxWidth < 840.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // TOP HEADER BAR
            Surface(color = AppColors.TopBar, modifier = Modifier.fillMaxWidth()) {
                if (isCompact) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BrandHeaderBlock(
                                institutionName = initialConfig.institutionName,
                                institutionLogoPath = initialConfig.institutionLogoPath,
                                subtitle = "YÖNETİM PORTALI",
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = onBackToKiosk,
                                    border = BorderStroke(1.dp, AppColors.Border),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Text("← KİOSK", color = AppColors.TextPrimary, fontSize = 11.sp)
                                }
                                if (activeRole != null) {
                                    OutlinedButton(
                                        onClick = onLogoutRole,
                                        border = BorderStroke(1.dp, AppColors.Red.copy(alpha = 0.6f)),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Text("ÇIKIŞ", color = AppColors.Red, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                        if (activeRole != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(text = "Toplam: ${employees.size}", color = AppColors.Blue)
                                StatusPill(text = "Aktif: ${employees.count { it.isActive }}", color = AppColors.Green)
                                StatusPill(
                                    text = if (activeRole == UserRole.ADMIN) "YÖNETİCİ" else "İK",
                                    color = AppColors.Cyan
                                )
                                OutlinedButton(
                                    onClick = onSyncSheets,
                                    border = BorderStroke(1.dp, AppColors.Teal),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("Sheets Senkron", color = AppColors.Teal, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BrandHeaderBlock(
                            institutionName = initialConfig.institutionName,
                            institutionLogoPath = initialConfig.institutionLogoPath,
                            subtitle = "İK & YÖNETİCİ YÖNETİM PORTALI"
                        )

                        if (activeRole != null) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(text = "Toplam: ${employees.size}", color = AppColors.Blue)
                                StatusPill(text = "Aktif: ${employees.count { it.isActive }}", color = AppColors.Green)
                                StatusPill(
                                    text = if (activeRole == UserRole.ADMIN) "YÖNETİCİ (TAM YETKİ)" else "İK YETKİLİSİ",
                                    color = AppColors.Cyan
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (activeRole != null) {
                                OutlinedButton(
                                    onClick = onSyncSheets,
                                    border = BorderStroke(1.dp, AppColors.Teal),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AppColors.Teal)
                                ) {
                                    Text("Sheets Senkron", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            OutlinedButton(
                                onClick = onBackToKiosk,
                                border = BorderStroke(1.dp, AppColors.Border),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = AppColors.InputSurface,
                                    contentColor = AppColors.TextPrimary
                                )
                            ) {
                                Text("← GİRİŞ-ÇIKIŞ EKRANI", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (activeRole != null) {
                                OutlinedButton(
                                    onClick = onLogoutRole,
                                    border = BorderStroke(1.dp, AppColors.Red.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AppColors.Red)
                                ) {
                                    Text("ÇIKIŞ", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = AppColors.Border, thickness = 1.dp)

            if (activeRole == null) {
                // LOGIN SCREEN
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier.width(440.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
                        border = BorderStroke(1.dp, AppColors.Border)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = null,
                                tint = AppColors.Cyan
                            )
                            Text(
                                text = "YETKİLİ OTURUM GİRİŞİ",
                                color = AppColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "Varsayılan İK PIN: 1111  •  Varsayılan Yönetici PIN: 9999",
                                color = AppColors.TextSecondary,
                                fontSize = 12.sp
                            )
                            OutlinedTextField(
                                value = pinInput,
                                onValueChange = { pinInput = it.filter { ch -> ch.isDigit() }.take(8) },
                                label = { Text("Yetkili PIN Kodu") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                colors = appFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = {
                                        onLoginRole(UserRole.HR, pinInput)
                                        pinInput = ""
                                    },
                                    enabled = pinInput.isNotEmpty(),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Blue)
                                ) {
                                    Text("İK Girişi", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = {
                                        onLoginRole(UserRole.ADMIN, pinInput)
                                        pinInput = ""
                                    },
                                    enabled = pinInput.isNotEmpty(),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Cyan)
                                ) {
                                    Text(
                                        "Yönetici Girişi",
                                        color = if (AppColors.isLight) Color.White else Color(0xFF042F2E),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val visibleTabs = if (activeRole == UserRole.ADMIN) {
                    PortalTab.entries
                } else {
                    listOf(PortalTab.EMPLOYEES, PortalTab.LOGS, PortalTab.SCHEDULE_HOLIDAY)
                }

                if (isCompact) {
                    // COMPACT HORIZONTAL TAB STRIP
                    Surface(color = AppColors.TopBar, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            visibleTabs.forEach { tab ->
                                FilterChip(
                                    selected = selectedTab == tab,
                                    onClick = { selectedTab = tab },
                                    label = { Text(tab.title, fontSize = 12.sp) }
                                )
                            }
                            Button(
                                onClick = onOpenMonthlyReport,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green)
                            ) {
                                Text("Raporlar", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            if (activeRole == UserRole.ADMIN) {
                                Button(
                                    onClick = onOpenManagerAi,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Purple)
                                ) {
                                    Text("AI Asistan", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = AppColors.Border)
                }

                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (!isCompact) {
                        // LEFT SIDEBAR (TABLET)
                        Surface(
                            color = AppColors.TopBar,
                            modifier = Modifier
                                .width(215.dp)
                                .fillMaxHeight()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                visibleTabs.forEach { tab ->
                                    val isSelected = selectedTab == tab
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { selectedTab = tab },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) AppColors.Cyan.copy(alpha = 0.18f) else Color.Transparent,
                                        border = if (isSelected) BorderStroke(1.dp, AppColors.Cyan.copy(alpha = 0.6f)) else null
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = tab.icon,
                                                contentDescription = null,
                                                tint = if (isSelected) AppColors.Cyan else AppColors.TextSecondary
                                            )
                                            Text(
                                                text = tab.title,
                                                color = if (isSelected) AppColors.TextPrimary else AppColors.TextSecondary,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 13.sp
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                HorizontalDivider(color = AppColors.Border)
                                Spacer(modifier = Modifier.height(6.dp))

                                Button(
                                    onClick = onOpenMonthlyReport,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green)
                                ) {
                                    Text("Aylık Raporlar", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }

                                if (activeRole == UserRole.ADMIN) {
                                    Button(
                                        onClick = onOpenManagerAi,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Purple)
                                    ) {
                                        Text("Yönetici AI Asistanı", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(AppColors.Border)
                        )
                    }

                    // MAIN WORKSPACE
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(if (isCompact) 12.dp else 16.dp)
                    ) {
                        when (selectedTab) {
                            PortalTab.EMPLOYEES -> {
                                val empContent: @Composable (Modifier, Modifier) -> Unit = { leftMod, rightMod ->
                                    // EMPLOYEE LIST COLUMN
                                    Column(
                                        modifier = leftMod,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "PERSONEL (${filteredEmployees.size})",
                                                color = AppColors.TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            Button(
                                                onClick = {
                                                    editingEmployeeId = null
                                                    empName = ""
                                                    empTc4 = ""
                                                    empPin = ""
                                                    empDept = departments.firstOrNull().orEmpty()
                                                    empPhotoPath = ""
                                                    empNfcTag = ""
                                                    empQrCode = ""
                                                    empIsActive = true
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Cyan),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Add,
                                                    contentDescription = null,
                                                    tint = if (AppColors.isLight) Color.White else Color(0xFF042F2E)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    "YENİ",
                                                    color = if (AppColors.isLight) Color.White else Color(0xFF042F2E),
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = onDownloadCsvTemplate,
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(1.dp, AppColors.Border),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                            ) {
                                                Text("CSV Şablon", color = AppColors.TextPrimary, fontSize = 11.sp)
                                            }
                                            OutlinedButton(
                                                onClick = { csvImportLauncher.launch("*/*") },
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(1.dp, AppColors.Purple),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                            ) {
                                                Text("Toplu CSV", color = AppColors.Purple, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }

                                        OutlinedTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AppColors.TextSecondary) },
                                            label = { Text("Personel Ara (Ad, Birim, T.C. son 4...)") },
                                            singleLine = true,
                                            colors = appFieldColors(),
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        val listItemsContent: @Composable (EmployeeEntity) -> Unit = { emp ->
                                            val isBeingEdited = editingEmployeeId == emp.id
                                            Card(
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(12.dp),
                                                colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isBeingEdited) AppColors.Cyan else AppColors.Border
                                                )
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    EmployeeAvatar(
                                                        fullName = emp.fullName,
                                                        photoPath = emp.photoPath,
                                                        size = 42.dp
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = emp.fullName,
                                                            color = AppColors.TextPrimary,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 14.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "T.C. Son 4: ${emp.tcLast4} • ${emp.department}",
                                                            color = AppColors.TextSecondary,
                                                            fontSize = 12.sp
                                                        )
                                                        Text(
                                                            text = "NFC: ${emp.nfcTagId ?: "Tanımsız"} • QR: ${emp.qrCode ?: "Tanımsız"}",
                                                            color = AppColors.TextMuted,
                                                            fontSize = 11.sp
                                                        )
                                                    }
                                                    StatusPill(
                                                        text = if (emp.isActive) "AKTİF" else "PASİF",
                                                        color = if (emp.isActive) AppColors.Green else AppColors.TextMuted
                                                    )
                                                    OutlinedButton(
                                                        onClick = {
                                                            editingEmployeeId = emp.id
                                                            empName = emp.fullName
                                                            empTc4 = emp.tcLast4
                                                            empPin = ""
                                                            empDept = emp.department
                                                            empPhotoPath = emp.photoPath.orEmpty()
                                                            empNfcTag = emp.nfcTagId.orEmpty()
                                                            empQrCode = emp.qrCode.orEmpty()
                                                            empIsActive = emp.isActive
                                                        },
                                                        shape = RoundedCornerShape(8.dp),
                                                        border = BorderStroke(1.dp, AppColors.Cyan.copy(alpha = 0.6f)),
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                                    ) {
                                                        Icon(Icons.Default.Edit, contentDescription = null, tint = AppColors.Cyan)
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Düzenle", color = AppColors.TextPrimary, fontSize = 11.sp)
                                                    }
                                                }
                                            }
                                        }

                                        if (isCompact) {
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                filteredEmployees.forEach { listItemsContent(it) }
                                            }
                                        } else {
                                            LazyColumn(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                items(filteredEmployees, key = { "emp_${it.id}" }) { emp ->
                                                    listItemsContent(emp)
                                                }
                                            }
                                        }
                                    }

                                    // EMPLOYEE EDIT / CREATE FORM COLUMN
                                    Card(
                                        modifier = rightMod,
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
                                        border = BorderStroke(1.dp, AppColors.Border)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .let { if (isCompact) it else it.verticalScroll(rememberScrollState()) }
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = if (editingEmployeeId == null) "YENİ PERSONEL KAYDI" else "PERSONEL BİLGİLERİNİ DÜZENLE (ID: $editingEmployeeId)",
                                                color = AppColors.TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                EmployeeAvatar(
                                                    fullName = empName.ifBlank { "Yeni" },
                                                    photoPath = empPhotoPath.ifBlank { null },
                                                    size = 54.dp
                                                )
                                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Text("Profil Fotoğrafı", color = AppColors.TextSecondary, fontSize = 12.sp)
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        OutlinedButton(
                                                            onClick = {
                                                                runCatching { cameraLauncher.launch(null) }.onFailure {
                                                                    Toast.makeText(context, "Bu cihazda kamera uygulaması bulunamadı.", Toast.LENGTH_SHORT).show()
                                                                }
                                                            },
                                                            shape = RoundedCornerShape(8.dp),
                                                            border = BorderStroke(1.dp, AppColors.Border)
                                                        ) {
                                                            Text("Kamera ile Çek", color = AppColors.TextPrimary, fontSize = 11.sp)
                                                        }
                                                        OutlinedButton(
                                                            onClick = { empGalleryLauncher.launch("image/*") },
                                                            shape = RoundedCornerShape(8.dp),
                                                            border = BorderStroke(1.dp, AppColors.Border)
                                                        ) {
                                                            Text("Galeriden Seç", color = AppColors.TextPrimary, fontSize = 11.sp)
                                                        }
                                                    }
                                                }
                                            }

                                            OutlinedTextField(
                                                value = empName,
                                                onValueChange = { empName = it },
                                                label = { Text("Adı Soyadı") },
                                                singleLine = true,
                                                colors = appFieldColors(),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedTextField(
                                                    value = empTc4,
                                                    onValueChange = { empTc4 = it.filter { ch -> ch.isDigit() }.take(4) },
                                                    label = { Text("T.C. Kimlik Son 4") },
                                                    singleLine = true,
                                                    colors = appFieldColors(),
                                                    modifier = Modifier.weight(1f)
                                                )
                                                OutlinedTextField(
                                                    value = empPin,
                                                    onValueChange = { empPin = it.filter { ch -> ch.isDigit() }.take(8) },
                                                    label = { Text(if (editingEmployeeId == null) "PIN Kodu" else "Yeni PIN (Ops.)") },
                                                    visualTransformation = PasswordVisualTransformation(),
                                                    singleLine = true,
                                                    colors = appFieldColors(),
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }

                                            // MERKEZİ BİRİM SEÇİMİ VEYA TEK SATIR KOMPAKT UYARI
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text("Birim / Departman", color = AppColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                                if (departments.isEmpty()) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(AppColors.Amber.copy(alpha = 0.14f))
                                                            .border(1.dp, AppColors.Amber.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = "⚠ Tanımlı birim yok — Sistem Ayarları'ndan ekleyin",
                                                            color = AppColors.Amber,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        if (activeRole == UserRole.ADMIN) {
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            OutlinedButton(
                                                                onClick = { selectedTab = PortalTab.SETTINGS },
                                                                border = BorderStroke(1.dp, AppColors.Amber),
                                                                shape = RoundedCornerShape(6.dp),
                                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                                modifier = Modifier.height(28.dp)
                                                            ) {
                                                                Text("+ Ekle", color = AppColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .horizontalScroll(rememberScrollState()),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        departments.forEach { dept ->
                                                            FilterChip(
                                                                selected = empDept.equals(dept, ignoreCase = true),
                                                                onClick = { empDept = dept },
                                                                label = { Text(dept, fontSize = 12.sp) }
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                OutlinedTextField(
                                                    value = empNfcTag,
                                                    onValueChange = { empNfcTag = it },
                                                    label = { Text("NFC Kart UID") },
                                                    singleLine = true,
                                                    colors = appFieldColors(),
                                                    modifier = Modifier.weight(1f)
                                                )
                                                OutlinedButton(
                                                    onClick = {
                                                        Toast.makeText(context, "NFC kartı tabletin arkasına yaklaştırın; UID otomatik dolacaktır.", Toast.LENGTH_SHORT).show()
                                                    },
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(1.dp, AppColors.Cyan)
                                                ) {
                                                    Text("Kart Okut", color = AppColors.Cyan, fontSize = 11.sp)
                                                }
                                            }
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                OutlinedTextField(
                                                    value = empQrCode,
                                                    onValueChange = { empQrCode = it },
                                                    label = { Text("QR / Barkod Kodu") },
                                                    singleLine = true,
                                                    colors = appFieldColors(),
                                                    modifier = Modifier.weight(1f)
                                                )
                                                OutlinedButton(
                                                    onClick = {
                                                        val prefix = initialConfig.institutionName.trim().take(4).uppercase().ifEmpty { "PER" }
                                                        val suffix = empTc4.ifBlank { (1000..9999).random().toString() }
                                                        empQrCode = "$prefix-$suffix-${(10..99).random()}"
                                                    },
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(1.dp, AppColors.Purple)
                                                ) {
                                                    Text("Barkod Üret", color = AppColors.Purple, fontSize = 11.sp)
                                                }
                                            }

                                            if (editingEmployeeId != null) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "Personel Durumu: ${if (empIsActive) "AKTİF" else "PASİF"}",
                                                        color = if (empIsActive) AppColors.Green else AppColors.TextMuted,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    Switch(checked = empIsActive, onCheckedChange = { empIsActive = it })
                                                }
                                            }

                                            val canSaveEmployee = departments.isNotEmpty() || editingEmployeeId != null

                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clickable(enabled = !canSaveEmployee) {
                                                            Toast.makeText(
                                                                context,
                                                                "Tanımlı birim bulunmuyor. Personel kaydı yapabilmek için lütfen Yönetici > Sistem Ayarları bölümünden birim ekleyin.",
                                                                Toast.LENGTH_LONG
                                                            ).show()
                                                        }
                                                ) {
                                                    Button(
                                                        onClick = {
                                                            val editId = editingEmployeeId
                                                            val resolvedDept = empDept.ifBlank { departments.firstOrNull().orEmpty() }
                                                            if (editId == null) {
                                                                onAddEmployee(
                                                                    empTc4, empPin, empName, resolvedDept,
                                                                    empPhotoPath.ifBlank { null },
                                                                    empNfcTag.ifBlank { null },
                                                                    empQrCode.ifBlank { null }
                                                                )
                                                            } else {
                                                                onUpdateEmployee(
                                                                    editId, empName, empTc4, resolvedDept,
                                                                    empPin.ifBlank { null },
                                                                    empPhotoPath.ifBlank { null },
                                                                    empNfcTag.ifBlank { null },
                                                                    empQrCode.ifBlank { null },
                                                                    empIsActive
                                                                )
                                                            }
                                                            editingEmployeeId = null
                                                            empName = ""
                                                            empTc4 = ""
                                                            empPin = ""
                                                            empDept = departments.firstOrNull().orEmpty()
                                                            empPhotoPath = ""
                                                            empNfcTag = ""
                                                            empQrCode = ""
                                                            empIsActive = true
                                                        },
                                                        enabled = canSaveEmployee,
                                                        shape = RoundedCornerShape(10.dp),
                                                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Text(
                                                            text = if (editingEmployeeId == null) "PERSONELİ KAYDET" else "DEĞİŞİKLİKLERİ KAYDET",
                                                            color = Color.White,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 12.sp
                                                        )
                                                    }
                                                }
                                                if (editingEmployeeId != null) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            editingEmployeeId = null
                                                            empName = ""
                                                            empTc4 = ""
                                                            empPin = ""
                                                            empDept = departments.firstOrNull().orEmpty()
                                                            empPhotoPath = ""
                                                            empNfcTag = ""
                                                            empQrCode = ""
                                                            empIsActive = true
                                                        },
                                                        shape = RoundedCornerShape(10.dp),
                                                        border = BorderStroke(1.dp, AppColors.Border)
                                                    ) {
                                                        Text("İPTAL", color = AppColors.TextPrimary, fontSize = 12.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (isCompact) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        empContent(Modifier.fillMaxWidth(), Modifier.fillMaxWidth())
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        empContent(
                                            Modifier.weight(0.54f).fillMaxHeight(),
                                            Modifier.weight(0.46f).fillMaxHeight()
                                        )
                                    }
                                }
                            }

                            PortalTab.LOGS -> {
                                val logsContent: @Composable (Modifier, Modifier) -> Unit = { leftMod, rightMod ->
                                    if (isCompact) {
                                        Column(modifier = leftMod, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = "SON GİRİŞ-ÇIKIŞ HAREKETLERİ (${recentLogs.size})",
                                                color = AppColors.TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            recentLogs.take(25).forEach { log ->
                                                ManualLogRowCard(log, employeesById[log.employeeId]?.fullName ?: "ID:${log.employeeId}", logTimeFormatter)
                                            }
                                        }
                                    } else {
                                        LazyColumn(
                                            modifier = leftMod,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            item {
                                                Text(
                                                    text = "SON GİRİŞ-ÇIKIŞ HAREKETLERİ (${recentLogs.size})",
                                                    color = AppColors.TextPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp
                                                )
                                            }
                                            items(recentLogs, key = { "log_${it.id}" }) { log ->
                                                ManualLogRowCard(log, employeesById[log.employeeId]?.fullName ?: "ID:${log.employeeId}", logTimeFormatter)
                                            }
                                        }
                                    }

                                    Card(
                                        modifier = rightMod,
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
                                        border = BorderStroke(1.dp, AppColors.Border)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .let { if (isCompact) it else it.verticalScroll(rememberScrollState()) }
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = "MANUEL HAREKET / EKSİK ÇIKIŞ DÜZELTME",
                                                color = AppColors.TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            Text(
                                                text = "Personel Seçin",
                                                color = AppColors.TextSecondary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            if (activeEmployees.isEmpty()) {
                                                Text(
                                                    text = "Aktif personel kaydı bulunmuyor.",
                                                    color = AppColors.TextMuted,
                                                    fontSize = 12.sp
                                                )
                                            } else {
                                                Row(
                                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    activeEmployees.forEach { emp ->
                                                        FilterChip(
                                                            selected = manualEmpId == emp.id,
                                                            onClick = { manualEmpId = emp.id },
                                                            label = { Text("${emp.fullName} (${emp.tcLast4})") }
                                                        )
                                                    }
                                                }
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                FilterChip(
                                                    selected = manualEventType == EventType.IN,
                                                    onClick = { manualEventType = EventType.IN },
                                                    label = { Text("Giriş") }
                                                )
                                                FilterChip(
                                                    selected = manualEventType == EventType.OUT,
                                                    onClick = { manualEventType = EventType.OUT },
                                                    label = { Text("Çıkış") }
                                                )
                                            }
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.Bottom
                                            ) {
                                                OutlinedTextField(
                                                    value = manualDate,
                                                    onValueChange = { manualDate = it },
                                                    label = { Text("Tarih (YYYY-MM-DD)") },
                                                    singleLine = true,
                                                    colors = appFieldColors(),
                                                    modifier = Modifier.weight(1f)
                                                )
                                                SmartTimeInputField(
                                                    label = "Saat (SS:DD)",
                                                    value = manualTime,
                                                    onValueChange = { manualTime = it },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            OutlinedTextField(
                                                value = manualNote,
                                                onValueChange = { manualNote = it },
                                                label = { Text("Açıklama / Gerekçe") },
                                                singleLine = true,
                                                colors = appFieldColors(),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Button(
                                                onClick = {
                                                    val targetId = manualEmpId
                                                    if (targetId != null) {
                                                        onAddManualLog(targetId, manualEventType, manualDate, manualTime, manualNote)
                                                        manualNote = ""
                                                    }
                                                },
                                                enabled = manualEmpId != null,
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Amber),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text("MANUEL KAYIT EKLE", color = Color(0xFF1F1300), fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }

                                if (isCompact) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        logsContent(Modifier.fillMaxWidth(), Modifier.fillMaxWidth())
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        logsContent(
                                            Modifier.weight(0.56f).fillMaxHeight(),
                                            Modifier.weight(0.44f).fillMaxHeight()
                                        )
                                    }
                                }
                            }

                            PortalTab.SCHEDULE_HOLIDAY -> {
                                val scheduleContent: @Composable (Modifier, Modifier) -> Unit = { leftMod, rightMod ->
                                    Card(
                                        modifier = leftMod,
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
                                        border = BorderStroke(1.dp, AppColors.Border)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .let { if (isCompact) it else it.verticalScroll(rememberScrollState()) }
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Text("ÇALIŞMA GÜNLERİ & MESAİ SAATLERİ", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)

                                            // 7 GÜN TEK SATIRDA EŞİT GENİŞLİKTE
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                weekDays.forEach { day ->
                                                    val selected = (workDaysMask and day.bit) != 0
                                                    Surface(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .clickable {
                                                                workDaysMask = if (selected) workDaysMask and day.bit.inv() else workDaysMask or day.bit
                                                            },
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = if (selected) AppColors.Cyan else AppColors.InputSurface,
                                                        border = BorderStroke(1.dp, if (selected) AppColors.Cyan else AppColors.Border)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier.padding(vertical = 8.dp),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = day.label,
                                                                color = if (selected) (if (AppColors.isLight) Color.White else Color(0xFF042F2E)) else AppColors.TextPrimary,
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 11.sp,
                                                                maxLines = 1,
                                                                softWrap = false
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.Bottom
                                            ) {
                                                SmartTimeInputField(
                                                    label = "Başlangıç (SS:DD)",
                                                    value = shiftStartText,
                                                    onValueChange = { shiftStartText = it },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                SmartTimeInputField(
                                                    label = "Bitiş (SS:DD)",
                                                    value = shiftEndText,
                                                    onValueChange = { shiftEndText = it },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                OutlinedTextField(
                                                    value = graceText,
                                                    onValueChange = { graceText = it.filter { ch -> ch.isDigit() } },
                                                    label = { Text("Tolerans (dk)") },
                                                    singleLine = true,
                                                    colors = appFieldColors(),
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("Mola Takibi (Kiosk Mola Butonları)", color = AppColors.TextPrimary, fontSize = 13.sp)
                                                Switch(checked = breakTrackingEnabled, onCheckedChange = { breakTrackingEnabled = it })
                                            }
                                            Button(
                                                onClick = {
                                                    onUpdateSchedule(
                                                        workDaysMask,
                                                        parseClockToMinutes(shiftStartText, 480),
                                                        parseClockToMinutes(shiftEndText, 1020),
                                                        graceText.toIntOrNull() ?: 10,
                                                        breakTrackingEnabled
                                                    )
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text("MESAİ DÜZENİNİ KAYDET", color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    Card(
                                        modifier = rightMod,
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
                                        border = BorderStroke(1.dp, AppColors.Border)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text("RESMİ VE İDARİ TATİL LİSTESİ", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            if (activeRole == UserRole.ADMIN) {
                                                OutlinedTextField(
                                                    value = holidayBulkText,
                                                    onValueChange = { holidayBulkText = it },
                                                    label = { Text("Toplu Ekle (YYYY-MM-DD | Açıklama)") },
                                                    colors = appFieldColors(),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                Button(
                                                    onClick = {
                                                        onAddBulkHolidays(holidayBulkText, HolidayType.OFFICIAL)
                                                        holidayBulkText = ""
                                                    },
                                                    shape = RoundedCornerShape(8.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Cyan)
                                                ) {
                                                    Text(
                                                        "TATİLLERİ KAYDET",
                                                        color = if (AppColors.isLight) Color.White else Color(0xFF042F2E),
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                            }
                                            if (isCompact) {
                                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    holidays.forEach { hol ->
                                                        HolidayRowItem(hol, activeRole == UserRole.ADMIN) { onDeleteHoliday(hol.id) }
                                                    }
                                                }
                                            } else {
                                                LazyColumn(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    items(holidays, key = { "hol_${it.id}" }) { hol ->
                                                        HolidayRowItem(hol, activeRole == UserRole.ADMIN) { onDeleteHoliday(hol.id) }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (isCompact) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        scheduleContent(Modifier.fillMaxWidth(), Modifier.fillMaxWidth())
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        scheduleContent(
                                            Modifier.weight(0.50f).fillMaxHeight(),
                                            Modifier.weight(0.50f).fillMaxHeight()
                                        )
                                    }
                                }
                            }

                            PortalTab.SETTINGS -> {
                                if (activeRole == UserRole.ADMIN) {
                                    val settingsContent: @Composable (Modifier, Modifier) -> Unit = { leftMod, rightMod ->
                                        Card(
                                            modifier = leftMod,
                                            shape = RoundedCornerShape(16.dp),
                                            colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
                                            border = BorderStroke(1.dp, AppColors.Border)
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .let { if (isCompact) it else it.verticalScroll(rememberScrollState()) }
                                                    .padding(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Text("KURUM MARKALAMA, TEMA & BİRİMLER", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                                OutlinedTextField(
                                                    value = institutionName,
                                                    onValueChange = { institutionName = it },
                                                    label = { Text("Kurum / İşletme Adı") },
                                                    singleLine = true,
                                                    colors = appFieldColors(),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    OutlinedTextField(
                                                        value = institutionLogoPath,
                                                        onValueChange = { institutionLogoPath = it },
                                                        label = { Text("Kurum Logosu Dosya Yolu") },
                                                        singleLine = true,
                                                        colors = appFieldColors(),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    OutlinedButton(
                                                        onClick = { logoGalleryLauncher.launch("image/*") },
                                                        border = BorderStroke(1.dp, AppColors.Cyan)
                                                    ) {
                                                        Text("Logo Seç", color = AppColors.Cyan)
                                                    }
                                                }

                                                // TEMA SEÇİMİ (KOYU / AYDINLIK)
                                                Text("Arayüz Teması", color = AppColors.TextSecondary, fontSize = 12.sp)
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                                }

                                                Text("Tablet Kullanım Modu", color = AppColors.TextSecondary, fontSize = 12.sp)
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    FilterChip(
                                                        selected = tabletUsageMode == TabletUsageMode.KIOSK,
                                                        onClick = { onToggleKioskFlag(true) },
                                                        label = { Text("Kiosk Modu (Ekran Açık)") }
                                                    )
                                                    FilterChip(
                                                        selected = tabletUsageMode == TabletUsageMode.HANDHELD,
                                                        onClick = { onToggleKioskFlag(false) },
                                                        label = { Text("Elde Taşıma") }
                                                    )
                                                }

                                                HorizontalDivider(color = AppColors.Border)
                                                // MERKEZİ BİRİM / DEPARTMAN YÖNETİMİ
                                                Text("Birim / Departman Yönetimi (${departments.size})", color = AppColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    OutlinedTextField(
                                                        value = newDeptInput,
                                                        onValueChange = { newDeptInput = it },
                                                        label = { Text("Yeni Birim Adı (ör. İdare, Temizlik)") },
                                                        singleLine = true,
                                                        colors = appFieldColors(),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Button(
                                                        onClick = {
                                                            onAddDepartment(newDeptInput)
                                                            newDeptInput = ""
                                                        },
                                                        enabled = newDeptInput.isNotBlank(),
                                                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Cyan)
                                                    ) {
                                                        Text(
                                                            "Ekle",
                                                            color = if (AppColors.isLight) Color.White else Color(0xFF042F2E),
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                                if (departments.isEmpty()) {
                                                    Text(
                                                        text = "Henüz tanımlı birim yok. Personel kaydı için en az bir birim ekleyin.",
                                                        color = AppColors.Amber,
                                                        fontSize = 11.sp
                                                    )
                                                } else {
                                                    FlowRow(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        departments.forEach { dept ->
                                                            Surface(
                                                                shape = RoundedCornerShape(16.dp),
                                                                color = AppColors.InputSurface,
                                                                border = BorderStroke(1.dp, AppColors.Border)
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                                ) {
                                                                    Text(dept, color = AppColors.TextPrimary, fontSize = 12.sp)
                                                                    Icon(
                                                                        imageVector = Icons.Default.Close,
                                                                        contentDescription = "Sil",
                                                                        tint = AppColors.Red,
                                                                        modifier = Modifier
                                                                            .height(14.dp)
                                                                            .clickable { onRemoveDepartment(dept) }
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }

                                                HorizontalDivider(color = AppColors.Border)
                                                OutlinedTextField(
                                                    value = adminEmail,
                                                    onValueChange = { adminEmail = it },
                                                    label = { Text("Rapor E-Posta Adresi (+1 Saat)") },
                                                    singleLine = true,
                                                    colors = appFieldColors(),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                OutlinedTextField(
                                                    value = sheetsWebhook,
                                                    onValueChange = { sheetsWebhook = it },
                                                    label = { Text("Google Sheets Apps Script Web App URL") },
                                                    singleLine = true,
                                                    colors = appFieldColors(),
                                                    modifier = Modifier.fillMaxWidth()
                                                )

                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    OutlinedButton(
                                                        onClick = onExportBackup,
                                                        shape = RoundedCornerShape(10.dp),
                                                        border = BorderStroke(1.dp, AppColors.Cyan),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Text("YEDEK AL (JSON)", color = AppColors.Cyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                    }
                                                    OutlinedButton(
                                                        onClick = { backupImportLauncher.launch("*/*") },
                                                        shape = RoundedCornerShape(10.dp),
                                                        border = BorderStroke(1.dp, AppColors.Purple),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Text("YEDEKTEN YÜKLE", color = AppColors.Purple, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                    }
                                                }

                                                Button(
                                                    onClick = {
                                                        onSaveIntegrationConfig(
                                                            AdminIntegrationConfig(
                                                                institutionName = institutionName,
                                                                institutionLogoPath = institutionLogoPath,
                                                                adminReportEmail = adminEmail,
                                                                sheetsWebhookUrl = sheetsWebhook,
                                                                aiMode = aiMode,
                                                                aiEndpointUrl = aiEndpoint,
                                                                aiApiKey = aiApiKey
                                                            )
                                                        )
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text("TÜM AYARLARI KAYDET", color = Color.White, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }

                                        Card(
                                            modifier = rightMod,
                                            shape = RoundedCornerShape(16.dp),
                                            colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
                                            border = BorderStroke(1.dp, AppColors.Border)
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .let { if (isCompact) it else it.verticalScroll(rememberScrollState()) }
                                                    .padding(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Text("AI ENTEGRASYONU & YETKİLİ PIN GÜVENLİĞİ", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    FilterChip(
                                                        selected = aiMode == AiAssistantMode.LOCAL_RULE_ENGINE,
                                                        onClick = { aiMode = AiAssistantMode.LOCAL_RULE_ENGINE },
                                                        label = { Text("Yerel AI") }
                                                    )
                                                    FilterChip(
                                                        selected = aiMode == AiAssistantMode.EXTERNAL_LLM,
                                                        onClick = { aiMode = AiAssistantMode.EXTERNAL_LLM },
                                                        label = { Text("Harici AI") }
                                                    )
                                                }
                                                OutlinedTextField(
                                                    value = aiEndpoint,
                                                    onValueChange = { aiEndpoint = it },
                                                    label = { Text("Harici AI Endpoint URL (Opsiyonel)") },
                                                    singleLine = true,
                                                    colors = appFieldColors(),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                OutlinedTextField(
                                                    value = aiApiKey,
                                                    onValueChange = { aiApiKey = it },
                                                    label = { Text("Harici AI API Anahtarı (Opsiyonel)") },
                                                    visualTransformation = PasswordVisualTransformation(),
                                                    singleLine = true,
                                                    colors = appFieldColors(),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                HorizontalDivider(color = AppColors.Border)
                                                Text("Yetkili PIN Kodlarını Güncelle", color = AppColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    OutlinedTextField(
                                                        value = newAdminPin,
                                                        onValueChange = { newAdminPin = it.filter { ch -> ch.isDigit() }.take(8) },
                                                        label = { Text("Yeni Yönetici PIN") },
                                                        visualTransformation = PasswordVisualTransformation(),
                                                        singleLine = true,
                                                        colors = appFieldColors(),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Button(
                                                        onClick = {
                                                            onChangeRolePin(UserRole.ADMIN, newAdminPin)
                                                            newAdminPin = ""
                                                        },
                                                        enabled = newAdminPin.length >= 4,
                                                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Cyan)
                                                    ) {
                                                        Text(
                                                            "Güncelle",
                                                            color = if (AppColors.isLight) Color.White else Color(0xFF042F2E),
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    OutlinedTextField(
                                                        value = newHrPin,
                                                        onValueChange = { newHrPin = it.filter { ch -> ch.isDigit() }.take(8) },
                                                        label = { Text("Yeni İK PIN") },
                                                        visualTransformation = PasswordVisualTransformation(),
                                                        singleLine = true,
                                                        colors = appFieldColors(),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Button(
                                                        onClick = {
                                                            onChangeRolePin(UserRole.HR, newHrPin)
                                                            newHrPin = ""
                                                        },
                                                        enabled = newHrPin.length >= 4,
                                                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Cyan)
                                                    ) {
                                                        Text(
                                                            "Güncelle",
                                                            color = if (AppColors.isLight) Color.White else Color(0xFF042F2E),
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }

                                                HorizontalDivider(color = AppColors.Border)
                                                // UYGULAMA HAKKINDA MENÜSÜ / KARTI
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = AppColors.InputSurface,
                                                    border = BorderStroke(1.dp, AppColors.Border),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(12.dp),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Text(
                                                            text = "UYGULAMA HAKKINDA",
                                                            color = AppColors.Cyan,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 12.sp
                                                        )
                                                        Text(
                                                            text = "Uygulama Adı: Personel Takip Sistemi (PDKS)",
                                                            color = AppColors.TextPrimary,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                        Text(
                                                            text = "Sürüm: v${BuildConfig.VERSION_NAME} (Derleme Kodu: ${BuildConfig.VERSION_CODE})",
                                                            color = AppColors.TextSecondary,
                                                            fontSize = 12.sp
                                                        )
                                                        Text(
                                                            text = "Paket: ${BuildConfig.APPLICATION_ID} • Çevrimdışı Room DB",
                                                            color = AppColors.TextMuted,
                                                            fontSize = 11.sp
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (isCompact) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .verticalScroll(rememberScrollState()),
                                            verticalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            settingsContent(Modifier.fillMaxWidth(), Modifier.fillMaxWidth())
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                                        ) {
                                            settingsContent(
                                                Modifier.weight(0.52f).fillMaxHeight(),
                                                Modifier.weight(0.48f).fillMaxHeight()
                                            )
                                        }
                                    }
                                }
                            }

                            PortalTab.AUDIT -> {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        Text(
                                            text = "DENETİM KAYITLARI (AUDIT LOGS - ${auditLogs.size})",
                                            color = AppColors.TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                    }
                                    items(auditLogs, key = { "audit_${it.id}" }) { audit ->
                                        val timeStr = Instant.ofEpochMilli(audit.createdAtEpoch)
                                            .atZone(ZoneId.systemDefault())
                                            .format(logTimeFormatter)
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
                                            border = BorderStroke(1.dp, AppColors.Border)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "${audit.action} • Tablo: ${audit.targetTable} (#${audit.targetId})",
                                                        color = AppColors.TextPrimary,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 13.sp
                                                    )
                                                    Text(
                                                        text = audit.afterSummary.orEmpty(),
                                                        color = AppColors.TextSecondary,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    StatusPill(text = audit.actorRole, color = AppColors.Cyan)
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(timeStr, color = AppColors.TextMuted, fontSize = 11.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualLogRowCard(
    log: AttendanceLogEntity,
    empNameStr: String,
    logTimeFormatter: DateTimeFormatter
) {
    val timeStr = Instant.ofEpochMilli(log.timestampEpoch)
        .atZone(ZoneId.systemDefault())
        .format(logTimeFormatter)
    val (evtLabel, evtColor) = eventDisplayLabelAndColor(log.eventType)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(empNameStr, color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(
                    text = "$timeStr • ${log.authMethod.name} • Senkron: ${log.syncStatus.name}${if (log.isManualOverride) " • MANUEL" else ""}",
                    color = AppColors.TextSecondary,
                    fontSize = 11.sp
                )
                if (!log.notes.isNullOrBlank()) {
                    Text(log.notes, color = AppColors.Amber, fontSize = 11.sp)
                }
            }
            StatusPill(text = evtLabel, color = evtColor)
        }
    }
}

@Composable
private fun HolidayRowItem(
    hol: HolidayEntryEntity,
    canDelete: Boolean,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = AppColors.InputSurface,
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${hol.holidayDate} — ${hol.label}",
                color = AppColors.TextPrimary,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            if (canDelete) {
                OutlinedButton(
                    onClick = onDelete,
                    border = BorderStroke(1.dp, AppColors.Red.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = AppColors.Red)
                }
            }
        }
    }
}

private fun parseClockToMinutes(raw: String, fallback: Int): Int {
    val norm = normalizeClockTime(raw) ?: return fallback
    val parts = norm.split(":")
    val h = parts[0].toIntOrNull() ?: return fallback
    val m = parts[1].toIntOrNull() ?: return fallback
    return h * 60 + m
}
