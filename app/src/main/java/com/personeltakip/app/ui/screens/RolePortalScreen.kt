package com.personeltakip.app.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.personeltakip.app.data.local.AttendanceLogEntity
import com.personeltakip.app.data.local.AuditLogEntity
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.local.HolidayEntryEntity
import com.personeltakip.app.data.local.WorkScheduleEntity
import com.personeltakip.app.data.model.AiAssistantMode
import com.personeltakip.app.data.model.EventType
import com.personeltakip.app.data.model.HolidayType
import com.personeltakip.app.data.model.UserRole
import com.personeltakip.app.domain.AdminIntegrationConfig
import com.personeltakip.app.domain.EmployeePhotoCapture
import com.personeltakip.app.domain.MonthlyReportCalculator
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

private enum class PortalTab(val title: String) {
    EMPLOYEES("Personeller"),
    LOGS("Hareketler"),
    SCHEDULE_HOLIDAY("Mesai & Tatil"),
    SETTINGS("Ayarlar"),
    AUDIT("Denetim")
}

@Composable
fun RolePortalScreen(
    activeRole: UserRole?,
    employees: List<EmployeeEntity>,
    holidays: List<HolidayEntryEntity>,
    recentLogs: List<AttendanceLogEntity>,
    auditLogs: List<AuditLogEntity>,
    initialConfig: AdminIntegrationConfig,
    defaultSchedule: WorkScheduleEntity?,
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
    onBackToKiosk: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(PortalTab.EMPLOYEES) }

    var pinInput by remember { mutableStateOf("") }

    // Personel ekleme / düzenleme state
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

    // Manuel hareket state
    var manualEmpId by remember { mutableStateOf<Long?>(null) }
    var manualEventType by remember { mutableStateOf(EventType.OUT) }
    var manualDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var manualTime by remember { mutableStateOf("17:30") }
    var manualNote by remember { mutableStateOf("") }

    // Mesai & Tatil state
    var workDaysMask by remember(defaultSchedule) { mutableIntStateOf(defaultSchedule?.workDaysMask ?: 31) }
    var shiftStartText by remember(defaultSchedule) {
        mutableStateOf(MonthlyReportCalculator.formatMinutesAsTime(defaultSchedule?.shiftStartMinutes ?: 510))
    }
    var shiftEndText by remember(defaultSchedule) {
        mutableStateOf(MonthlyReportCalculator.formatMinutesAsTime(defaultSchedule?.shiftEndMinutes ?: 1050))
    }
    var graceText by remember(defaultSchedule) { mutableStateOf((defaultSchedule?.graceMinutes ?: 10).toString()) }
    var breakTrackingEnabled by remember(defaultSchedule) { mutableStateOf(defaultSchedule?.breakTrackingEnabled ?: false) }
    var holidayBulkText by remember { mutableStateOf("") }

    // Ayarlar state
    var institutionName by remember(initialConfig) { mutableStateOf(initialConfig.institutionName) }
    var institutionLogoPath by remember(initialConfig) { mutableStateOf(initialConfig.institutionLogoPath) }
    var adminEmail by remember(initialConfig) { mutableStateOf(initialConfig.adminReportEmail) }
    var sheetsWebhook by remember(initialConfig) { mutableStateOf(initialConfig.sheetsWebhookUrl) }
    var aiEndpoint by remember(initialConfig) { mutableStateOf(initialConfig.aiEndpointUrl) }
    var aiApiKey by remember(initialConfig) { mutableStateOf(initialConfig.aiApiKey) }
    var aiMode by remember(initialConfig) { mutableStateOf(initialConfig.aiMode) }
    var newAdminPin by remember { mutableStateOf("") }
    var newHrPin by remember { mutableStateOf("") }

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
                Toast.makeText(context, "Kurum logosu seçildi. Ayarları kaydetmeyi unutmayın.", Toast.LENGTH_SHORT).show()
            }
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

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "İK & Yönetici Paneli",
                    style = MaterialTheme.typography.headlineMedium
                )
                OutlinedButton(onClick = onBackToKiosk) {
                    Text("Giriş-Çıkış Ekranına Dön")
                }
            }
        }

        if (activeRole == null) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Yetkili Girişi (Varsayılan İK: 1111 | Yönetici: 9999)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { pinInput = it.filter { ch -> ch.isDigit() }.take(8) },
                            label = { Text("Yetkili PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = {
                                    onLoginRole(UserRole.HR, pinInput)
                                    pinInput = ""
                                },
                                enabled = pinInput.isNotEmpty()
                            ) {
                                Text("İK Yetkilisi Girişi")
                            }
                            Button(
                                onClick = {
                                    onLoginRole(UserRole.ADMIN, pinInput)
                                    pinInput = ""
                                },
                                enabled = pinInput.isNotEmpty()
                            ) {
                                Text("Yönetici Girişi")
                            }
                        }
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Aktif Rol: ${if (activeRole == UserRole.ADMIN) "Yönetici (Tam Yetki)" else "İK Yetkilisi"}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedButton(onClick = onLogoutRole) {
                        Text("Oturumu Kapat")
                    }
                }
            }

            item {
                val visibleTabs = if (activeRole == UserRole.ADMIN) {
                    PortalTab.entries
                } else {
                    listOf(PortalTab.EMPLOYEES, PortalTab.LOGS, PortalTab.SCHEDULE_HOLIDAY)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    visibleTabs.forEach { tab ->
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            label = { Text(tab.title) }
                        )
                    }
                }
            }

            when (selectedTab) {
                PortalTab.EMPLOYEES -> {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (editingEmployeeId == null) "Yeni Personel Ekle" else "Personel Düzenle (ID: $editingEmployeeId)",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                OutlinedTextField(
                                    value = empName,
                                    onValueChange = { empName = it },
                                    label = { Text("Ad Soyad") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = empTc4,
                                        onValueChange = { empTc4 = it.filter { ch -> ch.isDigit() }.take(4) },
                                        label = { Text("T.C. Son 4") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = empPin,
                                        onValueChange = { empPin = it.filter { ch -> ch.isDigit() }.take(8) },
                                        label = { Text(if (editingEmployeeId == null) "Personel PIN" else "Yeni PIN (Opsiyonel)") },
                                        visualTransformation = PasswordVisualTransformation(),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                OutlinedTextField(
                                    value = empDept,
                                    onValueChange = { empDept = it },
                                    label = { Text("Birim / Görev") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = empNfcTag,
                                        onValueChange = { empNfcTag = it },
                                        label = { Text("NFC Kart UID (Opsiyonel)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = empQrCode,
                                        onValueChange = { empQrCode = it },
                                        label = { Text("QR / Barkod (Opsiyonel)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = empPhotoPath,
                                        onValueChange = { empPhotoPath = it },
                                        label = { Text("Profil Fotoğrafı") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            runCatching { cameraLauncher.launch(null) }.onFailure {
                                                Toast.makeText(context, "Bu cihazda kamera uygulaması bulunamadı.", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    ) {
                                        Text("Kamera")
                                    }
                                    OutlinedButton(onClick = { empGalleryLauncher.launch("image/*") }) {
                                        Text("Galeri")
                                    }
                                }
                                if (editingEmployeeId != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Personel Aktif")
                                        Switch(checked = empIsActive, onCheckedChange = { empIsActive = it })
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {
                                            val editId = editingEmployeeId
                                            if (editId == null) {
                                                onAddEmployee(
                                                    empTc4,
                                                    empPin,
                                                    empName,
                                                    empDept,
                                                    empPhotoPath.ifBlank { null },
                                                    empNfcTag.ifBlank { null },
                                                    empQrCode.ifBlank { null }
                                                )
                                            } else {
                                                onUpdateEmployee(
                                                    editId,
                                                    empName,
                                                    empTc4,
                                                    empDept,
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
                                            empDept = ""
                                            empPhotoPath = ""
                                            empNfcTag = ""
                                            empQrCode = ""
                                            empIsActive = true
                                        }
                                    ) {
                                        Text(if (editingEmployeeId == null) "Personeli Kaydet" else "Değişiklikleri Kaydet")
                                    }
                                    if (editingEmployeeId != null) {
                                        OutlinedButton(
                                            onClick = {
                                                editingEmployeeId = null
                                                empName = ""
                                                empTc4 = ""
                                                empPin = ""
                                                empDept = ""
                                                empPhotoPath = ""
                                                empNfcTag = ""
                                                empQrCode = ""
                                                empIsActive = true
                                            }
                                        ) {
                                            Text("İptal")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Personel Ara (Ad, Birim veya T.C. Son 4)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    items(filteredEmployees, key = { "emp_${it.id}" }) { emp ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${emp.fullName} ${if (!emp.isActive) "(PASİF)" else ""}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Son 4: ${emp.tcLast4} | Birim: ${emp.department} | NFC: ${emp.nfcTagId ?: "-"} | QR: ${emp.qrCode ?: "-"}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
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
                                    }
                                ) {
                                    Text("Düzenle")
                                }
                            }
                        }
                    }
                }

                PortalTab.LOGS -> {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Manuel Hareket / Eksik Çıkış Düzeltme", style = MaterialTheme.typography.titleMedium)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    employees.filter { it.isActive }.forEach { emp ->
                                        FilterChip(
                                            selected = manualEmpId == emp.id,
                                            onClick = { manualEmpId = emp.id },
                                            label = { Text("${emp.fullName} (${emp.tcLast4})") }
                                        )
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
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = manualDate,
                                        onValueChange = { manualDate = it },
                                        label = { Text("Tarih (YYYY-MM-DD)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = manualTime,
                                        onValueChange = { manualTime = it },
                                        label = { Text("Saat (SS:DD)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                OutlinedTextField(
                                    value = manualNote,
                                    onValueChange = { manualNote = it },
                                    label = { Text("Açıklama / Gerekçe") },
                                    singleLine = true,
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
                                    enabled = manualEmpId != null
                                ) {
                                    Text("Manuel Kayıt Ekle")
                                }
                            }
                        }
                    }

                    items(recentLogs, key = { "log_${it.id}" }) { log ->
                        val empNameStr = employeesById[log.employeeId]?.fullName ?: "ID:${log.employeeId}"
                        val timeStr = Instant.ofEpochMilli(log.timestampEpoch)
                            .atZone(ZoneId.systemDefault())
                            .format(logTimeFormatter)
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "$empNameStr — ${log.eventType.name} ($timeStr)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Yöntem: ${log.authMethod.name} | Senkron: ${log.syncStatus.name}${if (log.isManualOverride) " | MANUEL" else ""}${if (!log.notes.isNullOrBlank()) " | ${log.notes}" else ""}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                PortalTab.SCHEDULE_HOLIDAY -> {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Çalışma Günleri, Mesai Saatleri ve Mola", style = MaterialTheme.typography.titleMedium)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    weekDays.forEach { day ->
                                        val selected = (workDaysMask and day.bit) != 0
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                workDaysMask = if (selected) {
                                                    workDaysMask and day.bit.inv()
                                                } else {
                                                    workDaysMask or day.bit
                                                }
                                            },
                                            label = { Text(day.label) }
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = shiftStartText,
                                        onValueChange = { shiftStartText = it },
                                        label = { Text("Başlangıç (SS:DD)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = shiftEndText,
                                        onValueChange = { shiftEndText = it },
                                        label = { Text("Bitiş (SS:DD)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = graceText,
                                        onValueChange = { graceText = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("Tolerans (dk)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Mola Takibi Aktif")
                                    Switch(
                                        checked = breakTrackingEnabled,
                                        onCheckedChange = { breakTrackingEnabled = it }
                                    )
                                }
                                Button(
                                    onClick = {
                                        val startMin = parseClockToMinutes(shiftStartText, 510)
                                        val endMin = parseClockToMinutes(shiftEndText, 1050)
                                        val graceMin = graceText.toIntOrNull() ?: 10
                                        onUpdateSchedule(workDaysMask, startMin, endMin, graceMin, breakTrackingEnabled)
                                    }
                                ) {
                                    Text("Mesai Düzenini Kaydet")
                                }
                            }
                        }
                    }

                    if (activeRole == UserRole.ADMIN) {
                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Toplu Tatil Girişi (Her satır: YYYY-MM-DD | Açıklama)",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    OutlinedTextField(
                                        value = holidayBulkText,
                                        onValueChange = { holidayBulkText = it },
                                        label = { Text("Örn: 2026-04-23 | 23 Nisan") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Button(
                                        onClick = {
                                            onAddBulkHolidays(holidayBulkText, HolidayType.OFFICIAL)
                                            holidayBulkText = ""
                                        }
                                    ) {
                                        Text("Tatilleri Kaydet")
                                    }
                                }
                            }
                        }
                    }

                    items(holidays, key = { "hol_${it.id}" }) { hol ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${hol.holidayDate} — ${hol.label} (${hol.holidayType.name})",
                                    modifier = Modifier.weight(1f)
                                )
                                if (activeRole == UserRole.ADMIN) {
                                    OutlinedButton(onClick = { onDeleteHoliday(hol.id) }) {
                                        Text("Sil")
                                    }
                                }
                            }
                        }
                    }
                }

                PortalTab.SETTINGS -> {
                    if (activeRole == UserRole.ADMIN) {
                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Kurum Bilgileri, Google Sheets ve AI Ayarları", style = MaterialTheme.typography.titleMedium)
                                    OutlinedTextField(
                                        value = institutionName,
                                        onValueChange = { institutionName = it },
                                        label = { Text("Kurum / İşletme Adı") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = institutionLogoPath,
                                            onValueChange = { institutionLogoPath = it },
                                            label = { Text("Kurum Logosu") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedButton(onClick = { logoGalleryLauncher.launch("image/*") }) {
                                            Text("Logo Seç")
                                        }
                                    }
                                    OutlinedTextField(
                                        value = adminEmail,
                                        onValueChange = { adminEmail = it },
                                        label = { Text("Rapor E-Posta Adresi (+1 Saat)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = sheetsWebhook,
                                        onValueChange = { sheetsWebhook = it },
                                        label = { Text("Google Sheets Apps Script Web App URL") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = aiEndpoint,
                                        onValueChange = { aiEndpoint = it },
                                        label = { Text("Harici AI Endpoint URL (Opsiyonel)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = aiApiKey,
                                        onValueChange = { aiApiKey = it },
                                        label = { Text("Harici AI API Anahtarı (Opsiyonel)") },
                                        visualTransformation = PasswordVisualTransformation(),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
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
                                        }
                                    ) {
                                        Text("Tüm Ayarları Kaydet")
                                    }
                                }
                            }
                        }

                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Yetkili PIN Kodlarını Değiştir", style = MaterialTheme.typography.titleMedium)
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = newAdminPin,
                                            onValueChange = { newAdminPin = it.filter { ch -> ch.isDigit() }.take(8) },
                                            label = { Text("Yeni Yönetici PIN") },
                                            visualTransformation = PasswordVisualTransformation(),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = {
                                                onChangeRolePin(UserRole.ADMIN, newAdminPin)
                                                newAdminPin = ""
                                            },
                                            enabled = newAdminPin.length >= 4
                                        ) {
                                            Text("Güncelle")
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = newHrPin,
                                            onValueChange = { newHrPin = it.filter { ch -> ch.isDigit() }.take(8) },
                                            label = { Text("Yeni İK PIN") },
                                            visualTransformation = PasswordVisualTransformation(),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = {
                                                onChangeRolePin(UserRole.HR, newHrPin)
                                                newHrPin = ""
                                            },
                                            enabled = newHrPin.length >= 4
                                        ) {
                                            Text("Güncelle")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                PortalTab.AUDIT -> {
                    items(auditLogs, key = { "audit_${it.id}" }) { audit ->
                        val timeStr = Instant.ofEpochMilli(audit.createdAtEpoch)
                            .atZone(ZoneId.systemDefault())
                            .format(logTimeFormatter)
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "[${audit.actorRole}] ${audit.action} — $timeStr",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Tablo: ${audit.targetTable} (#${audit.targetId}) | ${audit.afterSummary.orEmpty()}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun parseClockToMinutes(raw: String, fallback: Int): Int {
    val parts = raw.trim().split(":")
    if (parts.size != 2) return fallback
    val h = parts[0].toIntOrNull() ?: return fallback
    val m = parts[1].toIntOrNull() ?: return fallback
    if (h !in 0..23 || m !in 0..59) return fallback
    return h * 60 + m
}
