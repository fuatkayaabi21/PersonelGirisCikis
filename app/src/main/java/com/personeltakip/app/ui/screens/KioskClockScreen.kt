package com.personeltakip.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personeltakip.app.data.local.AttendanceLogEntity
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.model.EventType
import com.personeltakip.app.data.model.IntegrationConfig
import com.personeltakip.app.data.model.TabletUsageMode
import com.personeltakip.app.domain.DoubleTapConfirmRequest
import com.personeltakip.app.domain.HardwareHealthStatus
import com.personeltakip.app.domain.KioskStatusQueryResult
import com.personeltakip.app.domain.LivePresenceRow
import com.personeltakip.app.domain.ProminentConfirmBanner
import com.personeltakip.app.ui.components.BrandHeaderBlock
import com.personeltakip.app.ui.components.EmployeeAvatar
import com.personeltakip.app.ui.components.StatusPill
import com.personeltakip.app.ui.components.appFieldColors
import com.personeltakip.app.ui.components.eventDisplayLabelAndColor
import com.personeltakip.app.ui.components.trackUserActivity
import com.personeltakip.app.ui.theme.AppColors
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class FocusedKioskField {
    TC4,
    PIN
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KioskClockScreen(
    config: IntegrationConfig,
    tabletUsageMode: TabletUsageMode,
    hardwareHealth: HardwareHealthStatus,
    candidates: List<EmployeeEntity>,
    employees: List<EmployeeEntity>,
    recentLogs: List<AttendanceLogEntity>,
    breakTrackingEnabled: Boolean,
    statusMessage: String,
    statusMessageId: Long,
    lastActionSuccess: Boolean,
    prominentConfirm: ProminentConfirmBanner?,
    doubleTapPrompt: DoubleTapConfirmRequest?,
    kioskQueryCandidates: List<EmployeeEntity>,
    kioskQueryResult: KioskStatusQueryResult?,
    sideKeyWarningId: Long,
    onDismissProminentConfirm: () -> Unit,
    onConfirmDoubleTap: () -> Unit,
    onDismissDoubleTap: () -> Unit,
    onQueryStatus: (tc4: String, pin: String, selectedEmpId: Long?) -> Unit,
    onDismissQueryResult: () -> Unit,
    onSubmitTc4AndPin: (tc4: String, pin: String, explicitEvent: EventType?) -> Unit,
    onSubmitQrCode: (qrCode: String, explicitEvent: EventType?) -> Unit,
    onConfirmCandidateDirect: (candidateId: Long) -> Unit,
    onClearKiosk: () -> Unit,
    onExportEmergencyRollCall: (inside: List<LivePresenceRow>, onBreak: List<LivePresenceRow>, taskOut: List<LivePresenceRow>) -> Unit,
    onOpenRoleLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    var tc4Input by remember { mutableStateOf("") }
    var pinInput by remember { mutableStateOf("") }
    var qrInput by remember { mutableStateOf("") }
    var focusedField by remember { mutableStateOf(FocusedKioskField.TC4) }
    var selectedExplicitEvent by remember { mutableStateOf<EventType?>(null) }
    var showLivePresenceDialog by remember { mutableStateOf(false) }

    // Harici USB/Bluetooth barkod okuyucu tamponu
    var scannerBuffer by remember { mutableStateOf("") }
    var lastScannerKeyEpoch by remember { mutableLongStateOf(0L) }

    // Yan tuş uyarı şeridi zamanlayıcısı
    var showSideKeyBanner by remember { mutableStateOf(false) }
    LaunchedEffect(sideKeyWarningId) {
        if (sideKeyWarningId > 0L) {
            showSideKeyBanner = true
            delay(3_000L)
            showSideKeyBanner = false
        }
    }

    // Ekran yanma koruması (Burn-in saver)
    var lastTouchEpoch by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isBurnInDimmed by remember { mutableStateOf(false) }
    var burnInOffsetIdx by remember { mutableIntStateOf(0) }

    val hasActiveModal = candidates.isNotEmpty() ||
        doubleTapPrompt != null ||
        kioskQueryCandidates.isNotEmpty() ||
        kioskQueryResult != null ||
        showLivePresenceDialog

    LaunchedEffect(config.burnInSaverEnabled, config.burnInIdleSeconds, hasActiveModal, statusMessageId) {
        if (!config.burnInSaverEnabled || hasActiveModal) {
            isBurnInDimmed = false
            return@LaunchedEffect
        }
        isBurnInDimmed = false
        lastTouchEpoch = System.currentTimeMillis()
        while (true) {
            delay(2_000L)
            val idleSec = (System.currentTimeMillis() - lastTouchEpoch) / 1000L
            if (idleSec >= config.burnInIdleSeconds.coerceAtLeast(30)) {
                isBurnInDimmed = true
                burnInOffsetIdx = (burnInOffsetIdx + 1) % 6
            } else {
                isBurnInDimmed = false
            }
        }
    }

    // Başarılı işlem sonrasında alanları temizle
    LaunchedEffect(statusMessageId) {
        if (statusMessageId > 0L && lastActionSuccess && candidates.isEmpty()) {
            tc4Input = ""
            pinInput = ""
            qrInput = ""
            focusedField = FocusedKioskField.TC4
            selectedExplicitEvent = null
        }
    }

    // Belirgin onay kartı 2.8 saniye sonra otomatik kapanır
    LaunchedEffect(prominentConfirm?.id) {
        if (prominentConfirm != null) {
            delay(2_800L)
            onDismissProminentConfirm()
        }
    }

    // Bakiye / Devam durumu sorgu sonucu 5 saniye sonra otomatik kapanır
    LaunchedEffect(kioskQueryResult?.id) {
        if (kioskQueryResult != null) {
            delay(5_000L)
            onDismissQueryResult()
        }
    }

    val zoneId = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zoneId) }
    val employeesById = remember(employees) { employees.associateBy { it.id } }

    val todayInsideCount = remember(employees, recentLogs) {
        val activeEmps = employees.filter { it.isActive && !it.isDeleted }
        val todayLogs = recentLogs
            .filter { Instant.ofEpochMilli(it.timestampEpoch).atZone(zoneId).toLocalDate() == today }
            .sortedBy { it.timestampEpoch }
            .groupBy { it.employeeId }
        activeEmps.count { emp ->
            val last = todayLogs[emp.id]?.lastOrNull()?.eventType
            last == EventType.IN || last == EventType.BREAK_END || last == EventType.TASK_IN || last == EventType.BREAK_START
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .trackUserActivity {
                lastTouchEpoch = System.currentTimeMillis()
                isBurnInDimmed = false
            }
            .onPreviewKeyEvent { keyEvent ->
                if (config.externalScannerModeEnabled && !hasActiveModal && keyEvent.type == KeyEventType.KeyUp) {
                    val now = System.currentTimeMillis()
                    if (now - lastScannerKeyEpoch > 350L) {
                        scannerBuffer = ""
                    }
                    lastScannerKeyEpoch = now
                    if (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter) {
                        val scanned = scannerBuffer.trim()
                        scannerBuffer = ""
                        if (scanned.length >= 4) {
                            onSubmitQrCode(scanned, selectedExplicitEvent)
                            return@onPreviewKeyEvent true
                        }
                    } else {
                        val ch = keyEvent.nativeKeyEvent.unicodeChar.toChar()
                        if (ch.isLetterOrDigit() || ch == '-' || ch == '_' || ch == '.') {
                            scannerBuffer += ch
                        }
                    }
                }
                false
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ÜST BAR
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = AppColors.TopBar,
                border = BorderStroke(1.dp, AppColors.Border)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    BrandHeaderBlock(
                        institutionName = config.institutionName,
                        institutionLogoPath = config.institutionLogoPath,
                        subtitle = "PERSONEL DEVAM KONTROL KİOSK TERMİNALİ",
                        modifier = Modifier.weight(1f)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (config.gateLabel.isNotBlank()) {
                            StatusPill(text = "Kapı: ${config.gateLabel}", color = AppColors.Teal)
                        }
                        StatusPill(
                            text = if (tabletUsageMode == TabletUsageMode.KIOSK) "KIOSK MODU" else "ELDE TAŞIMA",
                            color = if (tabletUsageMode == TabletUsageMode.KIOSK) AppColors.Cyan else AppColors.Amber
                        )
                        if (hardwareHealth.warningMessage != null) {
                            StatusPill(text = "Güç/Isı Uyarısı", color = AppColors.Red)
                        }
                        Button(
                            onClick = onOpenRoleLogin,
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.InputSurface),
                            border = BorderStroke(1.dp, AppColors.Border),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text("Yetkili Girişi", color = AppColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                    }
                }
            }

            // DONANIM GÜÇ / ISINMA UYARI ŞERİDİ
            if (hardwareHealth.warningMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = AppColors.Red.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, AppColors.Red)
                ) {
                    Text(
                        text = "⚠ ${hardwareHealth.warningMessage}",
                        color = AppColors.Red,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // KİOSK DUYURU BANDI (Seçenekli)
            if (config.kioskAnnouncementEnabled && config.kioskAnnouncementText.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = AppColors.Amber.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, AppColors.Amber.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "📢 DUYURU: ${config.kioskAnnouncementText}",
                        color = AppColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }

            // ANA İÇERİK (SOL: DOĞRULAMA & TUŞ TAKIMI | SAĞ: SAAT, QR & SON HAREKETLER)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // SOL PANEL
                Surface(
                    modifier = Modifier
                        .weight(1.12f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(12.dp),
                    color = AppColors.CardSurface,
                    border = BorderStroke(1.dp, AppColors.Border)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // İŞLEM TÜRÜ SEÇİMİ
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = selectedExplicitEvent == null,
                                onClick = { selectedExplicitEvent = null },
                                label = { Text("Otomatik", fontSize = 11.5.sp) }
                            )
                            FilterChip(
                                selected = selectedExplicitEvent == EventType.IN,
                                onClick = { selectedExplicitEvent = EventType.IN },
                                label = { Text("Giriş", fontSize = 11.5.sp) }
                            )
                            FilterChip(
                                selected = selectedExplicitEvent == EventType.OUT,
                                onClick = { selectedExplicitEvent = EventType.OUT },
                                label = { Text("Çıkış", fontSize = 11.5.sp) }
                            )
                            if (breakTrackingEnabled) {
                                FilterChip(
                                    selected = selectedExplicitEvent == EventType.BREAK_START,
                                    onClick = { selectedExplicitEvent = EventType.BREAK_START },
                                    label = { Text("Mola Başlat", fontSize = 11.5.sp) }
                                )
                                FilterChip(
                                    selected = selectedExplicitEvent == EventType.BREAK_END,
                                    onClick = { selectedExplicitEvent = EventType.BREAK_END },
                                    label = { Text("Mola Bitir", fontSize = 11.5.sp) }
                                )
                            }
                            FilterChip(
                                selected = selectedExplicitEvent == EventType.TASK_OUT,
                                onClick = { selectedExplicitEvent = EventType.TASK_OUT },
                                label = { Text("Görevli Çıkış", fontSize = 11.5.sp) }
                            )
                            FilterChip(
                                selected = selectedExplicitEvent == EventType.TASK_IN,
                                onClick = { selectedExplicitEvent = EventType.TASK_IN },
                                label = { Text("Görev Dönüş", fontSize = 11.5.sp) }
                            )
                        }

                        // TC SON 4 & PIN GİRİŞ KUTULARI
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KioskCodeBox(
                                label = "T.C. SON 4 HANE",
                                value = tc4Input,
                                placeholder = "••••",
                                isFocused = focusedField == FocusedKioskField.TC4,
                                maskDots = false,
                                onClick = { focusedField = FocusedKioskField.TC4 },
                                modifier = Modifier.weight(1f)
                            )
                            KioskCodeBox(
                                label = "KİŞİSEL PIN",
                                value = pinInput,
                                placeholder = "••••",
                                isFocused = focusedField == FocusedKioskField.PIN,
                                maskDots = true,
                                onClick = { focusedField = FocusedKioskField.PIN },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // AYNI SON 4 + PIN EŞLEŞMESİNDE FOTOĞRAFLI KART SEÇİMİ
                        if (candidates.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(AppColors.Cyan.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                                    .border(1.dp, AppColors.Cyan, RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Kendi Kartınıza Dokunun:",
                                        color = AppColors.Cyan,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp
                                    )
                                    TextButton(onClick = onClearKiosk) {
                                        Text("İptal", color = AppColors.Red, fontSize = 11.5.sp)
                                    }
                                }
                                candidates.forEach { cand ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(AppColors.CardSurface)
                                            .border(1.dp, AppColors.BorderAccent, RoundedCornerShape(8.dp))
                                            .clickable { onConfirmCandidateDirect(cand.id) }
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        EmployeeAvatar(fullName = cand.fullName, photoPath = cand.photoPath, size = 40.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(cand.fullName, color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                            Text("${cand.department} • Son 4: ${cand.tcLast4}", color = AppColors.TextSecondary, fontSize = 11.sp)
                                        }
                                        StatusPill(text = "SEÇ", color = AppColors.Green)
                                    }
                                }
                            }
                        }

                        // SAYISAL TUŞ TAKIMI
                        val keypadRows = listOf(
                            listOf("1", "2", "3"),
                            listOf("4", "5", "6"),
                            listOf("7", "8", "9"),
                            listOf("Temizle", "0", "⌫")
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            keypadRows.forEach { rowKeys ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowKeys.forEach { keyLabel ->
                                        Button(
                                            onClick = {
                                                when (keyLabel) {
                                                    "Temizle" -> {
                                                        tc4Input = ""
                                                        pinInput = ""
                                                        focusedField = FocusedKioskField.TC4
                                                        onClearKiosk()
                                                    }
                                                    "⌫" -> {
                                                        if (focusedField == FocusedKioskField.PIN) {
                                                            if (pinInput.isNotEmpty()) {
                                                                pinInput = pinInput.dropLast(1)
                                                            } else {
                                                                focusedField = FocusedKioskField.TC4
                                                            }
                                                        } else if (tc4Input.isNotEmpty()) {
                                                            tc4Input = tc4Input.dropLast(1)
                                                        }
                                                    }
                                                    else -> {
                                                        if (focusedField == FocusedKioskField.TC4) {
                                                            if (tc4Input.length < 4) {
                                                                tc4Input += keyLabel
                                                                if (tc4Input.length == 4) {
                                                                    focusedField = FocusedKioskField.PIN
                                                                }
                                                            }
                                                        } else if (pinInput.length < 8) {
                                                            pinInput += keyLabel
                                                        }
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (keyLabel == "Temizle") AppColors.Red.copy(alpha = 0.2f) else AppColors.InputSurface
                                            ),
                                            border = BorderStroke(1.dp, AppColors.Border)
                                        ) {
                                            Text(
                                                text = keyLabel,
                                                color = if (keyLabel == "Temizle") AppColors.Red else AppColors.TextPrimary,
                                                fontSize = if (keyLabel == "Temizle") 12.sp else 17.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // ANA KAYIT VE SEÇENEKLİ DURUM SORGULAMA BUTONLARI
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onSubmitTc4AndPin(tc4Input, pinInput, selectedExplicitEvent) },
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green)
                            ) {
                                Text(
                                    text = "GİRİŞ / ÇIKIŞ KAYDET",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }

                            if (config.kioskLeaveBalanceQueryEnabled || config.kioskAttendanceStatusQueryEnabled) {
                                OutlinedButton(
                                    onClick = { onQueryStatus(tc4Input, pinInput, null) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, AppColors.Cyan)
                                ) {
                                    Text(
                                        text = "DURUM SORGULA",
                                        color = AppColors.Cyan,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // SAĞ PANEL (İZOLASYONLU CANLI SAAT, QR & SON HAREKETLER)
                Column(
                    modifier = Modifier
                        .weight(0.88f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiveClockCard()

                    // QR / BARKOD & NFC ALANI
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = AppColors.CardSurface,
                        border = BorderStroke(1.dp, AppColors.Border)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "NFC KART & QR / BARKOD GEÇİŞİ",
                                    color = AppColors.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp
                                )
                                StatusPill(text = "NFC Hazır", color = AppColors.Cyan)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = qrInput,
                                    onValueChange = { qrInput = it },
                                    label = { Text("QR veya Barkod Kodu", fontSize = 11.5.sp) },
                                    singleLine = true,
                                    colors = appFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { onSubmitQrCode(qrInput, selectedExplicitEvent) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Cyan),
                                    modifier = Modifier.height(52.dp)
                                ) {
                                    Text("Okut", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // SON HAREKETLER
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = AppColors.CardSurface,
                        border = BorderStroke(1.dp, AppColors.Border)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "SON HAREKETLER",
                                color = AppColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                recentLogs.take(8).forEach { log ->
                                    val emp = employeesById[log.employeeId]
                                    val timeStr = Instant.ofEpochMilli(log.timestampEpoch)
                                        .atZone(zoneId)
                                        .toLocalTime()
                                        .format(DateTimeFormatter.ofPattern("HH:mm"))
                                    val (evLabel, evColor) = eventDisplayLabelAndColor(log.eventType)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(AppColors.InputSurface, RoundedCornerShape(8.dp))
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        EmployeeAvatar(
                                            fullName = emp?.fullName ?: "Personel",
                                            photoPath = emp?.photoPath,
                                            size = 30.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = emp?.fullName ?: "Bilinmeyen",
                                                color = AppColors.TextPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val gateTag = if (log.gateLabel.isNotBlank()) " • ${log.gateLabel}" else ""
                                            Text(
                                                text = "$timeStr$gateTag",
                                                color = AppColors.TextSecondary,
                                                fontSize = 10.5.sp
                                            )
                                        }
                                        StatusPill(text = evLabel, color = evColor)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ALT DURUM ÇUBUĞU & CANLI "KİM İÇERİDE?" SAYACI
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = if (lastActionSuccess) AppColors.CardSurface else AppColors.Red.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, if (lastActionSuccess) AppColors.Border else AppColors.Red)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = statusMessage,
                        color = if (lastActionSuccess) AppColors.TextPrimary else AppColors.Red,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = AppColors.Green.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, AppColors.Green),
                        modifier = Modifier.clickable { showLivePresenceDialog = true }
                    ) {
                        Text(
                            text = "Bugün İçeride: $todayInsideCount (Detay)",
                            color = AppColors.Green,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // 1. BELİRGİN GİRİŞ / ÇIKIŞ BAŞARILI ONAY KARTI (Seçenekli)
        AnimatedVisibility(
            visible = prominentConfirm != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            prominentConfirm?.let { banner ->
                val isEntry = banner.eventType == EventType.IN ||
                    banner.eventType == EventType.BREAK_END ||
                    banner.eventType == EventType.TASK_IN
                val accent = if (isEntry) AppColors.Green else AppColors.Red
                val headline = when (banner.eventType) {
                    EventType.IN -> "GİRİŞ BAŞARILI"
                    EventType.OUT -> "ÇIKIŞ BAŞARILI"
                    EventType.BREAK_START -> "MOLA BAŞLATILDI"
                    EventType.BREAK_END -> "MOLA BİTİRİLDİ"
                    EventType.TASK_OUT -> "GÖREVLİ ÇIKIŞ BAŞARILI"
                    EventType.TASK_IN -> "GÖREV DÖNÜŞ BAŞARILI"
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .clickable { onDismissProminentConfirm() },
                    shape = RoundedCornerShape(20.dp),
                    color = AppColors.CardSurface,
                    border = BorderStroke(3.dp, accent),
                    shadowElevation = 16.dp
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = accent.copy(alpha = 0.2f),
                            border = BorderStroke(1.5.dp, accent)
                        ) {
                            Text(
                                text = headline,
                                color = accent,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                            )
                        }
                        Text(
                            text = banner.fullName,
                            color = AppColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        val gateInfo = if (banner.gateLabel.isNotBlank()) " • ${banner.gateLabel}" else ""
                        Text(
                            text = "${banner.department} • Saat: ${banner.timeText}$gateInfo",
                            color = AppColors.TextSecondary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // 2. YAN TUŞ / KİOSK KİLİT UYARI ŞERİDİ (~3 sn)
        AnimatedVisibility(
            visible = showSideKeyBanner,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 66.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF991B1B),
                border = BorderStroke(2.dp, Color(0xFFFCA5A5)),
                shadowElevation = 12.dp
            ) {
                Text(
                    text = "Bu cihaz Kiosk modunda kilitlidir. Çıkış için Yönetici girişi yapın.",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                )
            }
        }

        // 3. EKRAN YANMA KORUMASI & GECE PARLAKLIK TASARRUFSU (Seçenekli)
        if (isBurnInDimmed) {
            val offsets = listOf(
                IntOffset(-60, -40),
                IntOffset(50, -30),
                IntOffset(-30, 50),
                IntOffset(70, 40),
                IntOffset(0, -60),
                IntOffset(-50, 20)
            )
            val shiftOffset = offsets[burnInOffsetIdx % offsets.size]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF2030712))
                    .clickable {
                        lastTouchEpoch = System.currentTimeMillis()
                        isBurnInDimmed = false
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.offset { shiftOffset },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = config.institutionName.uppercase(),
                        color = Color(0xFF38BDF8).copy(alpha = 0.7f),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    BurnInClockText()
                    Text(
                        text = "Devam etmek için ekrana dokunun veya kartınızı okutun",
                        color = Color(0xFF94A3B8).copy(alpha = 0.65f),
                        fontSize = 12.sp
                    )
                }
            }
        }
    }

    // MİNİMUM GEÇİŞ ARALIĞI / ÇİFT OKUTMA ONAY PENCERESİ
    doubleTapPrompt?.let { req ->
        AlertDialog(
            onDismissRequest = onDismissDoubleTap,
            title = { Text("Çıkış İşlemini Onaylayın") },
            text = {
                Text("${req.employee.fullName}, ${req.minutesSinceLastLog} dakika önce giriş yaptınız. Şimdi ÇIKIŞ yapmak istediğinize emin misiniz?")
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDoubleTap,
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Red)
                ) {
                    Text("Evet, Çıkış Yap")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = onDismissDoubleTap) {
                    Text("Vazgeç")
                }
            }
        )
    }

    // DURUM SORGULAMA ÇOKLU ADAY SEÇİMİ
    if (kioskQueryCandidates.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = onDismissQueryResult,
            title = { Text("Sorgulanacak Personeli Seçin") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    kioskQueryCandidates.forEach { cand ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(AppColors.InputSurface)
                                .clickable { onQueryStatus(tc4Input, pinInput, cand.id) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            EmployeeAvatar(fullName = cand.fullName, photoPath = cand.photoPath, size = 36.dp)
                            Column {
                                Text(cand.fullName, fontWeight = FontWeight.Bold)
                                Text(cand.department, fontSize = 12.sp, color = AppColors.TextSecondary)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onDismissQueryResult) { Text("Kapat") }
            }
        )
    }

    // İZİN BAKİYESİ & AYLIK DEVAM DURUMU SONUÇ KARTI (5 sn)
    kioskQueryResult?.let { res ->
        AlertDialog(
            onDismissRequest = onDismissQueryResult,
            title = { Text("${res.employeeName} — Durum Özeti") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Birim: ${res.department}", color = AppColors.TextSecondary, fontSize = 12.5.sp)
                    res.totalWorkText?.let {
                        Text("• Bu Ay Toplam Çalışma: $it", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    res.lateCountText?.let {
                        Text("• Bu Ay Geç Kalma: $it", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                    res.remainingLeaveText?.let {
                        Text("• Kalan Yıllık İzin Bakiyesi: $it", fontWeight = FontWeight.Bold, color = AppColors.Green, fontSize = 14.sp)
                    }
                }
            },
            confirmButton = {
                Button(onClick = onDismissQueryResult) { Text("Tamam") }
            }
        )
    }

    // CANLI "KİM İÇERİDE?" PANOSU
    if (showLivePresenceDialog) {
        LivePresenceDialog(
            employees = employees,
            recentLogs = recentLogs,
            onExportEmergencyPdf = onExportEmergencyRollCall,
            onDismiss = { showLivePresenceDialog = false }
        )
    }
}

@Composable
private fun LiveClockCard() {
    var nowTime by remember { mutableStateOf(LocalTime.now()) }
    var nowDate by remember { mutableStateOf(LocalDate.now()) }
    val trLocale = remember { Locale("tr", "TR") }

    LaunchedEffect(Unit) {
        while (true) {
            nowTime = LocalTime.now()
            nowDate = LocalDate.now()
            delay(1_000L)
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = AppColors.CardSurface,
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = nowTime.format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                color = AppColors.Cyan,
                fontSize = 36.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.5.sp
            )
            Text(
                text = nowDate.format(DateTimeFormatter.ofPattern("dd MMMM yyyy, EEEE", trLocale)),
                color = AppColors.TextSecondary,
                fontSize = 12.5.sp
            )
        }
    }
}

@Composable
private fun BurnInClockText() {
    var nowTime by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowTime = LocalTime.now()
            delay(1_000L)
        }
    }
    Text(
        text = nowTime.format(DateTimeFormatter.ofPattern("HH:mm")),
        color = Color(0xFFF8FAFC).copy(alpha = 0.65f),
        fontSize = 54.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun KioskCodeBox(
    label: String,
    value: String,
    placeholder: String,
    isFocused: Boolean,
    maskDots: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(AppColors.InputSurface)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) AppColors.Cyan else AppColors.Border,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            color = if (isFocused) AppColors.Cyan else AppColors.TextSecondary,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold
        )
        val display = when {
            value.isEmpty() -> placeholder
            maskDots -> "•".repeat(value.length)
            else -> value
        }
        Text(
            text = display,
            color = if (value.isEmpty()) AppColors.TextMuted else AppColors.TextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 3.sp
        )
    }
}
