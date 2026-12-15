package com.personeltakip.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.personeltakip.app.ui.theme.appFieldColors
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
    employees: List<EmployeeEntity>,
    recentLogs: List<AttendanceLogEntity>,
    breakTrackingEnabled: Boolean,
    statusMessage: String?,
    statusMessageId: Long,
    lastActionSuccess: Boolean?,
    onSubmitTc4AndPin: (tcLast4: String, pin: String, explicitEvent: EventType?) -> Unit,
    onSubmitQrCode: (qrCode: String, explicitEvent: EventType?) -> Unit,
    onConfirmCandidateDirect: (employeeId: Long) -> Unit,
    onClearKiosk: () -> Unit,
    onOpenRoleLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    var tcLast4 by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var focusedField by remember { mutableStateOf(FocusedKioskField.TC4) }
    var qrInput by remember { mutableStateOf("") }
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

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.Background)
    ) {
        val isCompact = maxWidth < 840.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // RESPONSIVE TOP HEADER BAR
            Surface(
                color = AppColors.TopBar,
                modifier = Modifier.fillMaxWidth()
            ) {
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
                                institutionName = institutionName,
                                institutionLogoPath = institutionLogoPath,
                                subtitle = "PDKS KİOSK",
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = onOpenRoleLogin,
                                border = BorderStroke(1.dp, AppColors.Border),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = AppColors.InputSurface,
                                    contentColor = AppColors.TextPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("YÖNETİCİ", fontWeight = FontWeight.SemiBold, fontSize = 11.sp, maxLines = 1, softWrap = false)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = nowTime.format(clockFormatter),
                                    color = AppColors.TextPrimary,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = nowDate.format(dateFormatter).uppercase(trLocale),
                                    color = AppColors.TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                StatusPill(
                                    text = if (tabletUsageMode == TabletUsageMode.KIOSK) "KİOSK" else "MOBİL",
                                    color = AppColors.Blue
                                )
                                StatusPill(text = "QR", color = AppColors.Purple)
                                StatusPill(text = "NFC", color = AppColors.Cyan)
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
                                Text("İK / YÖNETİCİ GİRİŞİ", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = AppColors.Border, thickness = 1.dp)

            if (isCompact) {
                // COMPACT PHONE SCROLLABLE LAYOUT
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (candidates.isNotEmpty()) {
                        CandidateSelectionCard(
                            candidates = candidates,
                            onConfirmCandidateDirect = onConfirmCandidateDirect,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    KioskAuthCard(
                        tcLast4 = tcLast4,
                        pin = pin,
                        focusedField = focusedField,
                        qrInput = qrInput,
                        selectedEvent = selectedEvent,
                        breakTrackingEnabled = breakTrackingEnabled,
                        onFocusField = { focusedField = it },
                        onSelectEvent = { evt ->
                            selectedEvent = evt
                            if (evt != null && tcLast4.length == 4 && pin.isNotEmpty()) {
                                onSubmitTc4AndPin(tcLast4, pin, evt)
                                tcLast4 = ""
                                pin = ""
                                focusedField = FocusedKioskField.TC4
                            }
                        },
                        onDigitPress = { key ->
                            if (focusedField == FocusedKioskField.TC4) {
                                if (tcLast4.length < 4) {
                                    tcLast4 += key
                                    if (tcLast4.length == 4) focusedField = FocusedKioskField.PIN
                                }
                            } else if (pin.length < 8) {
                                pin += key
                            }
                        },
                        onClearPress = {
                            tcLast4 = ""
                            pin = ""
                            focusedField = FocusedKioskField.TC4
                            onClearKiosk()
                        },
                        onConfirmPress = {
                            if (tcLast4.length == 4 && pin.isNotEmpty()) {
                                onSubmitTc4AndPin(tcLast4, pin, selectedEvent)
                                tcLast4 = ""
                                pin = ""
                                focusedField = FocusedKioskField.TC4
                            }
                        },
                        onQrChange = { qrInput = it },
                        onQrSubmit = {
                            onSubmitQrCode(qrInput, selectedEvent)
                            qrInput = ""
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(430.dp)
                    )

                    LiveLogsCard(
                        recentLogs = recentLogs,
                        employeesById = employeesById,
                        logTimeFormatter = logTimeFormatter,
                        isScrollableColumn = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                // WIDE TABLET / DESKTOP TWO-COLUMN LAYOUT
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    KioskAuthCard(
                        tcLast4 = tcLast4,
                        pin = pin,
                        focusedField = focusedField,
                        qrInput = qrInput,
                        selectedEvent = selectedEvent,
                        breakTrackingEnabled = breakTrackingEnabled,
                        onFocusField = { focusedField = it },
                        onSelectEvent = { evt ->
                            selectedEvent = evt
                            if (evt != null && tcLast4.length == 4 && pin.isNotEmpty()) {
                                onSubmitTc4AndPin(tcLast4, pin, evt)
                                tcLast4 = ""
                                pin = ""
                                focusedField = FocusedKioskField.TC4
                            }
                        },
                        onDigitPress = { key ->
                            if (focusedField == FocusedKioskField.TC4) {
                                if (tcLast4.length < 4) {
                                    tcLast4 += key
                                    if (tcLast4.length == 4) focusedField = FocusedKioskField.PIN
                                }
                            } else if (pin.length < 8) {
                                pin += key
                            }
                        },
                        onClearPress = {
                            tcLast4 = ""
                            pin = ""
                            focusedField = FocusedKioskField.TC4
                            onClearKiosk()
                        },
                        onConfirmPress = {
                            if (tcLast4.length == 4 && pin.isNotEmpty()) {
                                onSubmitTc4AndPin(tcLast4, pin, selectedEvent)
                                tcLast4 = ""
                                pin = ""
                                focusedField = FocusedKioskField.TC4
                            }
                        },
                        onQrChange = { qrInput = it },
                        onQrSubmit = {
                            onSubmitQrCode(qrInput, selectedEvent)
                            qrInput = ""
                        },
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight()
                    )

                    Column(
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CandidateSelectionCard(
                            candidates = candidates,
                            onConfirmCandidateDirect = onConfirmCandidateDirect,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(if (candidates.isNotEmpty()) 0.56f else 0.44f)
                        )

                        LiveLogsCard(
                            recentLogs = recentLogs,
                            employeesById = employeesById,
                            logTimeFormatter = logTimeFormatter,
                            isScrollableColumn = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(if (candidates.isNotEmpty()) 0.44f else 0.56f)
                        )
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
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AppColors.InputSurface,
                        border = BorderStroke(1.dp, if (!statusMessage.isNullOrBlank()) AppColors.Cyan else AppColors.Border),
                        modifier = if (isCompact) Modifier.fillMaxWidth() else Modifier
                    ) {
                        Text(
                            text = statusMessage ?: "Lütfen kartınızı okutun ya da T.C. kimlik son 4 hanesini ve PIN kodunuzu girin.",
                            color = AppColors.TextPrimary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    if (!isCompact) {
                        Text(
                            text = "Bugün İçeride: $todayInsideCount Personel  •  Aktif Personel: ${employees.count { it.isActive }}  •  Çevrimdışı Room DB",
                            color = AppColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KioskAuthCard(
    tcLast4: String,
    pin: String,
    focusedField: FocusedKioskField,
    qrInput: String,
    selectedEvent: EventType?,
    breakTrackingEnabled: Boolean,
    onFocusField: (FocusedKioskField) -> Unit,
    onSelectEvent: (EventType?) -> Unit,
    onDigitPress: (String) -> Unit,
    onClearPress: () -> Unit,
    onConfirmPress: () -> Unit,
    onQrChange: (String) -> Unit,
    onQrSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "KİMLİK DOĞRULAMA & İŞLEM SEÇİMİ",
                    color = AppColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 0.5.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KioskDisplayBox(
                        label = "T.C. Kimlik Son 4 Hane",
                        value = if (tcLast4.isEmpty()) "----" else tcLast4,
                        isFocused = focusedField == FocusedKioskField.TC4,
                        onClick = { onFocusField(FocusedKioskField.TC4) },
                        modifier = Modifier.weight(1f)
                    )
                    KioskDisplayBox(
                        label = "PIN Kodu",
                        value = if (pin.isEmpty()) "••••" else "•".repeat(pin.length),
                        isFocused = focusedField == FocusedKioskField.PIN,
                        onClick = { onFocusField(FocusedKioskField.PIN) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.50f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1.2f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KioskActionTile(
                            label = "GİRİŞ YAP",
                            color = AppColors.Green,
                            selected = selectedEvent == EventType.IN,
                            onClick = { onSelectEvent(EventType.IN) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        KioskActionTile(
                            label = "ÇIKIŞ YAP",
                            color = AppColors.Red,
                            selected = selectedEvent == EventType.OUT,
                            onClick = { onSelectEvent(EventType.OUT) },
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            KioskActionTile(
                                label = "MOLA BAŞLAT",
                                color = AppColors.Amber,
                                selected = selectedEvent == EventType.BREAK_START,
                                onClick = { onSelectEvent(EventType.BREAK_START) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            KioskActionTile(
                                label = "MOLA BİTİR",
                                color = AppColors.Blue,
                                selected = selectedEvent == EventType.BREAK_END,
                                onClick = { onSelectEvent(EventType.BREAK_END) },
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KioskActionTile(
                            label = "GÖREVLİ ÇIKIŞ",
                            color = AppColors.Purple,
                            selected = selectedEvent == EventType.TASK_OUT,
                            onClick = { onSelectEvent(EventType.TASK_OUT) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        KioskActionTile(
                            label = "OTOMATİK",
                            color = AppColors.Cyan,
                            selected = selectedEvent == null,
                            onClick = { onSelectEvent(null) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(0.50f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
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
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowKeys.forEach { key ->
                                val isSpecial = key == "TEMİZLE" || key == "TAMAM"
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
                                                "TEMİZLE" -> onClearPress()
                                                "TAMAM" -> onConfirmPress()
                                                else -> onDigitPress(key)
                                            }
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = btnColor,
                                    border = BorderStroke(1.dp, if (isSpecial) btnColor else AppColors.Border)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = key,
                                            color = if (isSpecial) Color.White else AppColors.TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = if (key.length > 1) 11.sp else 19.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = qrInput,
                    onValueChange = onQrChange,
                    label = { Text("QR / Barkod Okutun veya Giriş Yapın", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    colors = appFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onQrSubmit,
                    enabled = qrInput.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Cyan)
                ) {
                    Text(
                        text = "QR KAYDET",
                        color = if (AppColors.isLight) Color.White else Color(0xFF042F2E),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun CandidateSelectionCard(
    candidates: List<CandidatePreview>,
    onConfirmCandidateDirect: (employeeId: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
        border = BorderStroke(
            width = if (candidates.isNotEmpty()) 1.5.dp else 1.dp,
            color = if (candidates.isNotEmpty()) AppColors.Green else AppColors.Border
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "EŞLEŞEN PERSONEL (T.C. Son 4 + PIN Aynı)",
                color = AppColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                letterSpacing = 0.4.sp
            )

            if (candidates.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(candidates, key = { it.id }) { candidate ->
                        Card(
                            modifier = Modifier
                                .width(142.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onConfirmCandidateDirect(candidate.id) },
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = AppColors.InputSurface),
                            border = BorderStroke(1.5.dp, AppColors.Green.copy(alpha = 0.85f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                EmployeeAvatar(
                                    fullName = candidate.fullName,
                                    photoPath = candidate.photoPath,
                                    size = 44.dp
                                )
                                Text(
                                    text = candidate.fullName,
                                    color = AppColors.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = candidate.department,
                                    color = AppColors.TextSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Button(
                                    onClick = { onConfirmCandidateDirect(candidate.id) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(30.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text("SEÇ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(AppColors.InputSurface.copy(alpha = 0.65f))
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Hem T.C. son 4 hanesi hem PIN kodu aynı olan birden fazla personel varsa profil fotoğraflarıyla burada listelenir.",
                        color = AppColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveLogsCard(
    recentLogs: List<AttendanceLogEntity>,
    employeesById: Map<Long, EmployeeEntity>,
    logTimeFormatter: DateTimeFormatter,
    isScrollableColumn: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Henüz giriş-çıkış hareketi kaydedilmedi.",
                        color = AppColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            } else if (isScrollableColumn) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(recentLogs.take(12), key = { "live_${it.id}" }) { log ->
                        LiveLogRowItem(log, employeesById[log.employeeId], logTimeFormatter)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recentLogs.take(6).forEach { log ->
                        LiveLogRowItem(log, employeesById[log.employeeId], logTimeFormatter)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveLogRowItem(
    log: AttendanceLogEntity,
    emp: EmployeeEntity?,
    logTimeFormatter: DateTimeFormatter
) {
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
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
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
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp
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
        color = if (selected) color else color.copy(alpha = 0.20f),
        border = BorderStroke(if (selected) 2.dp else 1.dp, color)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) Color.White else AppColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
