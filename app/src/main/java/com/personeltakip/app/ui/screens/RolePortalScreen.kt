package com.personeltakip.app.ui.screens

import android.graphics.Bitmap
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
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.local.HolidayEntryEntity
import com.personeltakip.app.data.local.WorkScheduleEntity
import com.personeltakip.app.data.model.AiAssistantMode
import com.personeltakip.app.data.model.HolidayType
import com.personeltakip.app.data.model.UserRole
import com.personeltakip.app.domain.AdminIntegrationConfig
import com.personeltakip.app.domain.EmployeePhotoCapture
import com.personeltakip.app.domain.MonthlyReportCalculator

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

@Composable
fun RolePortalScreen(
    activeRole: UserRole?,
    roleMessage: String?,
    employees: List<EmployeeEntity>,
    holidays: List<HolidayEntryEntity>,
    initialConfig: AdminIntegrationConfig,
    defaultSchedule: WorkScheduleEntity?,
    onLoginRole: (UserRole, String) -> Unit,
    onLogoutRole: () -> Unit,
    onAddEmployee: (tcLast4: String, pin: String, fullName: String, department: String, photoPath: String?) -> Unit,
    onUpdateSchedule: (workDaysMask: Int, startMinutes: Int, endMinutes: Int, graceMinutes: Int, breakTracking: Boolean) -> Unit,
    onAddBulkHolidays: (rawText: String, type: HolidayType) -> Unit,
    onSaveIntegrationConfig: (AdminIntegrationConfig) -> Unit,
    onBackToKiosk: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var pinInput by remember { mutableStateOf("") }
    var empName by remember { mutableStateOf("") }
    var empTc4 by remember { mutableStateOf("") }
    var empPin by remember { mutableStateOf("") }
    var empDept by remember { mutableStateOf("") }
    var empPhotoPath by remember { mutableStateOf("") }

    var workDaysMask by remember(defaultSchedule) {
        mutableIntStateOf(defaultSchedule?.workDaysMask ?: 31)
    }
    var shiftStartText by remember(defaultSchedule) {
        mutableStateOf(
            MonthlyReportCalculator.formatMinutesAsTime(defaultSchedule?.shiftStartMinutes ?: 510)
        )
    }
    var shiftEndText by remember(defaultSchedule) {
        mutableStateOf(
            MonthlyReportCalculator.formatMinutesAsTime(defaultSchedule?.shiftEndMinutes ?: 1050)
        )
    }
    var graceText by remember(defaultSchedule) {
        mutableStateOf((defaultSchedule?.graceMinutes ?: 10).toString())
    }
    var breakTrackingEnabled by remember(defaultSchedule) {
        mutableStateOf(defaultSchedule?.breakTrackingEnabled ?: false)
    }

    var holidayBulkText by remember { mutableStateOf("") }
    var adminEmail by remember(initialConfig) { mutableStateOf(initialConfig.adminReportEmail) }
    var sheetsWebhook by remember(initialConfig) { mutableStateOf(initialConfig.sheetsWebhookUrl) }
    var aiEndpoint by remember(initialConfig) { mutableStateOf(initialConfig.aiEndpointUrl) }
    var aiApiKey by remember(initialConfig) { mutableStateOf(initialConfig.aiApiKey) }
    var aiMode by remember(initialConfig) { mutableStateOf(initialConfig.aiMode) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            val savedPath = EmployeePhotoCapture.saveBitmapToInternalStorage(
                context = context,
                tcLast4 = empTc4.ifBlank { "0000" },
                bitmap = bitmap
            )
            empPhotoPath = savedPath
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Personel Ekle ve Fotoğraf Kaydet", style = MaterialTheme.typography.titleMedium)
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
                                label = { Text("Personel PIN") },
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
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = empPhotoPath,
                                onValueChange = { empPhotoPath = it },
                                label = { Text("Profil Fotoğrafı Yolu") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(onClick = { cameraLauncher.launch(null) }) {
                                Text("Kamera")
                            }
                        }
                        Button(
                            onClick = {
                                onAddEmployee(
                                    empTc4,
                                    empPin,
                                    empName,
                                    empDept,
                                    empPhotoPath.ifBlank { null }
                                )
                                empName = ""
                                empTc4 = ""
                                empPin = ""
                                empDept = ""
                                empPhotoPath = ""
                            }
                        ) {
                            Text("Personeli Kaydet")
                        }
                    }
                }
            }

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

                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Yönetici E-Posta (+1 Saat), Google Sheets ve AI Ayarları",
                                style = MaterialTheme.typography.titleMedium
                            )
                            OutlinedTextField(
                                value = adminEmail,
                                onValueChange = { adminEmail = it },
                                label = { Text("Rapor E-Posta Adresi") },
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
                                            adminReportEmail = adminEmail,
                                            sheetsWebhookUrl = sheetsWebhook,
                                            aiMode = aiMode,
                                            aiEndpointUrl = aiEndpoint,
                                            aiApiKey = aiApiKey
                                        )
                                    )
                                }
                            ) {
                                Text("Entegrasyon Ayarlarını Kaydet")
                            }
                        }
                    }
                }
            }

            items(employees, key = { "emp_${it.id}" }) { emp ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "${emp.fullName} (Son 4: ${emp.tcLast4} | Birim: ${emp.department})",
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            items(holidays, key = { "hol_${it.id}" }) { hol ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Tatil: ${hol.holidayDate} — ${hol.label} (${hol.holidayType.name})",
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        if (!roleMessage.isNullOrBlank()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = roleMessage,
                        modifier = Modifier.padding(14.dp)
                    )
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
