package com.personeltakip.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personeltakip.app.data.local.AttendanceLogEntity
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.model.EventType
import com.personeltakip.app.data.model.TabletUsageMode
import com.personeltakip.app.domain.KioskSoundFeedback
import com.personeltakip.app.ui.components.BrandHeaderBlock
import com.personeltakip.app.ui.components.EmployeeAvatar
import com.personeltakip.app.ui.components.StatusPill
import com.personeltakip.app.ui.components.eventDisplayLabelAndColor
import com.personeltakip.app.ui.theme.AppColors
import com.personeltakip.app.ui.theme.darkFieldColors
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class CandidatePreview(
    val id: Long,
    val fullName: String,
    val department: String,
    val photoPath: String?
)

private enum class FocusedKioskField {
    TC4,
    PIN
}

@Composable
fun KioskClockScreen(
    institutionName: String,
    institutionLogoPath: String,
    tabletUsageMode: TabletUsageMode,
    candidates: List<CandidatePreview>,
    selectedCandidateId: Long?,
    employees: List<EmployeeEntity>,
    recentLogs: List<AttendanceLogEntity>,
    breakTrackingEnabled: Boolean,
    statusMessage: String?,
    statusMessageId: Long,
    lastActionSuccess: Boolean?,
    onSubmitTc4AndPin: (tcLast4: String, pin: String, explicitEvent: EventType?) -> Unit,
    onSubmitQrCode: (qrCode: String, explicitEvent: EventType?) -> Unit,
    onSelectCandidate: (employeeId: Long) -> Unit,
    onConfirmSelectedCandidatePin: (employeeId: Long, pin: String) -> Unit,
    onClearKiosk: () -> Unit,
    onOpenRoleLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    var tcLast4 by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var focusedField by remember { mutableStateOf(FocusedKioskField.TC4) }
    var qrInput by remember { mutableStateOf("") }
    var candidatePin by remember { mutableStateOf("") }
    var selectedEvent by remember { mutableStateOf<EventType?>(EventType.IN) }

    var nowTime by remember { mutableStateOf(LocalTime.now()) }
    var nowDate by remember { mutableStateOf(LocalDate.now()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowTime = LocalTime.now()
            nowDate = LocalDate.now()
            delay(1000L)
        }
    }

    LaunchedEffect(statusMessageId) {
        if (statusMessageId > 0L && !statusMessage.isNullOrBlank()) {
            when (lastActionSuccess) {
                true -> KioskSoundFeedback.playSuccess()
                false -> KioskSoundFeedback.playError()
                null -> Unit
            }
            delay(6500L)
            onClearKiosk()
        }
    }

    val trLocale = remember { Locale("tr", "TR") }
    val clockFormatter = remember { DateTimeFormatter.ofPattern("HH:mm:ss") }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE", trLocale) }
    val logTimeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val employeesById = remember(employees) { employees.associateBy { it.id } }

    val todayInsideCount = remember(recentLogs, nowDate) {
        val zone = ZoneId.systemDefault()
        val latestByEmpToday = mutableMapOf<Long, EventType>()
        recentLogs.forEach { log ->
            val logDate = Instant.ofEpochMilli(log.timestampEpoch).atZone(zone).toLocalDate()
            if (logDate == nowDate && !latestByEmpToday.containsKey(log.employeeId)) {
                latestByEmpToday[log.employeeId] = log.eventType
            }
        }
        latestByEmpToday.values.count { it == EventType.IN || it == EventType.BREAK_END || it == EventType.TASK_IN }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.Background)
    ) {
        // TOP CORPORATE HEADER BAR
        Surface(
            color = AppColors.TopBar,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BrandHeaderBlock(
                    institutionName = institutionName,
                    institutionLogoPath = institutionLogoPath,
                    subtitle = "PERSONEL DEVAM KONTROL SİSTEMİ (PDKS)"
                )

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = nowTime.format(clockFormatter),
                        color = AppColors.TextPrimary,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = nowDate.format(dateFormatter).uppercase(trLocale),
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(
                                text = if (tabletUsageMode == TabletUsageMode.KIOSK) "● KİOSK MODU" else "● ELDE TAŞIMA",
                                color = AppColors.Blue
                            )
                            StatusPill(text = "● QR HAZIR", color = AppColors.Purple)
                        }
                        StatusPill(text = "● NFC OKUYUCU AKTİF", color = AppColors.Cyan)
                    }

                    OutlinedButton(
                        onClick = onOpenRoleLogin,
                        border = BorderStroke(1.dp, AppColors.Border),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = AppColors.InputSurface,
                            contentColor = AppColors.TextPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("İK / YÖNETİCİ GİRİŞİ", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }
        }
        HorizontalDivider(color = AppColors.Border, thickness = 1.dp)

        // MAIN TWO-COLUMN CONTENT
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // LEFT PANEL: AUTH & ACTION & NUMPAD
            Card(
                modifier = Modifier
                    .weight(0.56f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
                border = BorderStroke(1.dp, AppColors.Border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "KİMLİK DOĞRULAMA & İŞLEM SEÇİMİ",
                            color = AppColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            letterSpacing = 0.6.sp
                        )

                        // TC4 & PIN DISPLAY BOXES
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            KioskDisplayBox(
                                label = "T.C. Kimlik Son 4 Hane",
                                value = if (tcLast4.isEmpty()) "----" else tcLast4,
                                isFocused = focusedField == FocusedKioskField.TC4,
                                onClick = { focusedField = FocusedKioskField.TC4 },
                                modifier = Modifier.weight(1f)
                            )
                            KioskDisplayBox(
                                label = "PIN Kodu",
                                value = if (pin.isEmpty()) "••••" else "•".repeat(pin.length),
                                isFocused = focusedField == FocusedKioskField.PIN,
                                onClick = { focusedField = FocusedKioskField.PIN },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // ACTION BUTTONS + TOUCH NUMPAD
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // COLORED ACTION BUTTONS
                        Column(
                            modifier = Modifier
                                .weight(0.52f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1.2f),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                KioskActionTile(
                                    label = "GİRİŞ YAP",
                                    color = AppColors.Green,
                                    selected = selectedEvent == EventType.IN,
                                    onClick = {
                                        selectedEvent = EventType.IN
                                        if (tcLast4.length == 4 && pin.isNotEmpty()) {
                                            onSubmitTc4AndPin(tcLast4, pin, EventType.IN)
                                            tcLast4 = ""
                                            pin = ""
                                            focusedField = FocusedKioskField.TC4
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                                KioskActionTile(
                                    label = "ÇIKIŞ YAP",
                                    color = AppColors.Red,
                                    selected = selectedEvent == EventType.OUT,
                                    onClick = {
                                        selectedEvent = EventType.OUT
                                        if (tcLast4.length == 4 && pin.isNotEmpty()) {
                                            onSubmitTc4AndPin(tcLast4, pin, EventType.OUT)
                                            tcLast4 = ""
                                            pin = ""
                                            focusedField = FocusedKioskField.TC4
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }

                            if (breakTrackingEnabled) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(0.85f),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    KioskActionTile(
                                        label = "MOLA BAŞLAT",
                                        color = AppColors.Amber,
                                        selected = selectedEvent == EventType.BREAK_START,
                                        onClick = { selectedEvent = EventType.BREAK_START },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                    KioskActionTile(
                                        label = "MOLA BİTİR",
                                        color = AppColors.Blue,
                                        selected = selectedEvent == EventType.BREAK_END,
                                        onClick = { selectedEvent = EventType.BREAK_END },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(0.85f),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                KioskActionTile(
                                    label = "GÖREVLİ ÇIKIŞ",
                                    color = AppColors.Purple,
                                    selected = selectedEvent == EventType.TASK_OUT,
                                    onClick = { selectedEvent = EventType.TASK_OUT },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                                KioskActionTile(
                                    label = "OTOMATİK",
                                    color = AppColors.Cyan,
                                    selected = selectedEvent == null,
                                    onClick = { selectedEvent = null },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                        }

                        // TOUCH NUMPAD
                        Column(
                            modifier = Modifier
                                .weight(0.48f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val padRows = listOf(
                                listOf("1", "2", "3"),
                                listOf("4", "5", "6"),
                                listOf("7", "8", "9"),
                                listOf("TEMİZLE", "0", "TAMAM")
                            )
                            padRows.forEach { rowKeys ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowKeys.forEach { key ->
                                        val btnColor = when (key) {
                                            "TEMİZLE" -> AppColors.Red
                                            "TAMAM" -> AppColors.Teal
                                            else -> AppColors.InputSurface
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    when (key) {
                                                        "TEMİZLE" -> {
                                                            tcLast4 = ""
                                                            pin = ""
                                                            candidatePin = ""
                                                            focusedField = FocusedKioskField.TC4
                                                            onClearKiosk()
                                                        }
                                                        "TAMAM" -> {
                                                            if (tcLast4.length == 4 && pin.isNotEmpty()) {
                                                                onSubmitTc4AndPin(tcLast4, pin, selectedEvent)
                                                                tcLast4 = ""
                                                                pin = ""
                                                                focusedField = FocusedKioskField.TC4
                                                            }
                                                        }
                                                        else -> {
                                                            if (focusedField == FocusedKioskField.TC4) {
                                                                if (tcLast4.length < 4) {
                                                                    tcLast4 += key
                                                                    if (tcLast4.length == 4) {
                                                                        focusedField = FocusedKioskField.PIN
                                                                    }
                                                                }
                                                            } else {
                                                                if (pin.length < 8) {
                                                                    pin += key
                                                                }
                                                            }
                                                        }
                                                    }
                                                },
                                            shape = RoundedCornerShape(10.dp),
                                            color = btnColor,
                                            border = BorderStroke(
                                                1.dp,
                                                if (key == "TEMİZLE" || key == "TAMAM") btnColor else AppColors.Border
                                            )
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = key,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = if (key.length > 1) 12.sp else 20.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // QR / BARCODE BOTTOM INPUT BAR
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = qrInput,
                            onValueChange = { qrInput = it },
                            label = { Text("QR / Barkod Okutun veya Giriş Yapın") },
                            singleLine = true,
                            colors = darkFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                onSubmitQrCode(qrInput, selectedEvent)
                                qrInput = ""
                            },
                            enabled = qrInput.isNotBlank(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.Cyan)
                        ) {
                            Text("QR KAYDET", color = Color(0xFF042F2E), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // RIGHT PANEL: MATCHING CANDIDATES + LIVE FEED
            Column(
                modifier = Modifier
                    .weight(0.44f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // MATCHING CANDIDATES CARD
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.50f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
                    border = BorderStroke(1.dp, AppColors.Border)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "EŞLEŞEN PERSONEL (Aynı T.C. Son 4)",
                            color = AppColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            letterSpacing = 0.5.sp
                        )

                        if (selectedCandidateId != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = candidatePin,
                                    onValueChange = { candidatePin = it.filter { ch -> ch.isDigit() }.take(8) },
                                    label = { Text("Seçilen Personel PIN") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    colors = darkFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        onConfirmSelectedCandidatePin(selectedCandidateId, candidatePin)
                                        candidatePin = ""
                                    },
                                    enabled = candidatePin.isNotEmpty(),
                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green)
                                ) {
                                    Text("ONAYLA", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (candidates.isNotEmpty()) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(candidates, key = { it.id }) { candidate ->
                                    Card(
                                        modifier = Modifier.width(150.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = AppColors.InputSurface),
                                        border = BorderStroke(
                                            1.dp,
                                            if (selectedCandidateId == candidate.id) AppColors.Green else AppColors.Border
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            EmployeeAvatar(
                                                fullName = candidate.fullName,
                                                photoPath = candidate.photoPath,
                                                size = 54.dp
                                            )
                                            Text(
                                                text = candidate.fullName,
                                                color = AppColors.TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${candidate.department} • ID: ${candidate.id}",
                                                color = AppColors.TextSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Button(
                                                onClick = { onSelectCandidate(candidate.id) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(34.dp),
                                                shape = RoundedCornerShape(8.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green),
                                                contentPadding = PaddingValues(0.dp)
                                            ) {
                                                Text("SEÇ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AppColors.InputSurface.copy(alpha = 0.5f))
                                    .padding(14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Aynı T.C. son 4 hanesine sahip birden fazla personel eşleştiğinde profil fotoğraflarıyla burada listelenir.",
                                    color = AppColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                // LIVE ACTIVITY FEED CARD
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.50f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
                    border = BorderStroke(1.dp, AppColors.Border)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "SON HAREKETLER (CANLI AKIŞ)",
                            color = AppColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            letterSpacing = 0.5.sp
                        )

                        if (recentLogs.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Henüz giriş-çıkış hareketi kaydedilmedi.",
                                    color = AppColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(recentLogs.take(12), key = { "live_${it.id}" }) { log ->
                                    val emp = employeesById[log.employeeId]
                                    val timeStr = Instant.ofEpochMilli(log.timestampEpoch)
                                        .atZone(ZoneId.systemDefault())
                                        .format(logTimeFormatter)
                                    val (evtLabel, evtColor) = eventDisplayLabelAndColor(log.eventType)

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = timeStr,
                                            color = AppColors.TextSecondary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            text = emp?.fullName ?: "ID:${log.employeeId}",
                                            color = AppColors.TextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusPill(text = evtLabel, color = evtColor)
                                        Text(
                                            text = emp?.department?.take(12) ?: "",
                                            color = AppColors.TextMuted,
                                            fontSize = 11.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // BOTTOM STATUS BAR
        HorizontalDivider(color = AppColors.Border, thickness = 1.dp)
        Surface(
            color = AppColors.TopBar,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AppColors.InputSurface,
                    border = BorderStroke(1.dp, if (!statusMessage.isNullOrBlank()) AppColors.Cyan else AppColors.Border)
                ) {
                    Text(
                        text = statusMessage ?: "Lütfen kartınızı okutun ya da T.C. kimlik son 4 hanesini ve PIN kodunuzu girin.",
                        color = AppColors.TextPrimary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Text(
                    text = "Bugün İçeride: $todayInsideCount Personel  •  Aktif Personel: ${employees.count { it.isActive }}  •  Çevrimdışı Room DB",
                    color = AppColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun KioskDisplayBox(
    label: String,
    value: String,
    isFocused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            color = if (isFocused) AppColors.Cyan else AppColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(AppColors.InputSurface)
                .border(
                    width = if (isFocused) 2.dp else 1.dp,
                    color = if (isFocused) AppColors.Cyan else AppColors.Border,
                    shape = RoundedCornerShape(10.dp)
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "[ $value ]",
                color = AppColors.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp
            )
        }
    }
}

@Composable
private fun KioskActionTile(
    label: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) color else color.copy(alpha = 0.25f),
        border = BorderStroke(if (selected) 2.dp else 1.dp, color)
    ) {
        Box(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                letterSpacing = 0.5.sp
            )
        }
    }
}
