package com.personeltakip.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.local.HolidayEntryEntity
import com.personeltakip.app.data.local.LeaveEntryEntity
import com.personeltakip.app.data.local.WorkScheduleEntity
import com.personeltakip.app.data.model.HolidayType
import com.personeltakip.app.data.model.IntegrationConfig
import com.personeltakip.app.data.model.LeaveType
import com.personeltakip.app.ui.components.FeatureToggleRow
import com.personeltakip.app.ui.components.SmartTimeInputField
import com.personeltakip.app.ui.components.StatusPill
import com.personeltakip.app.ui.components.appFieldColors
import com.personeltakip.app.ui.components.formatMinutesToTime
import com.personeltakip.app.ui.components.parseMinutesFromTime
import com.personeltakip.app.ui.theme.AppColors
import java.time.LocalDate

private data class DayBitItem(val label: String, val bit: Int)

private val WEEK_DAYS = listOf(
    DayBitItem("Pzt", 1),
    DayBitItem("Sal", 2),
    DayBitItem("Çar", 4),
    DayBitItem("Per", 8),
    DayBitItem("Cum", 16),
    DayBitItem("Cmt", 32),
    DayBitItem("Paz", 64)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShiftLeaveSection(
    config: IntegrationConfig,
    defaultSchedule: WorkScheduleEntity?,
    schedules: List<WorkScheduleEntity>,
    employees: List<EmployeeEntity>,
    holidays: List<HolidayEntryEntity>,
    leaves: List<LeaveEntryEntity>,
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
    onUpdateDefaultSchedule: (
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
    onDeleteHoliday: (Long) -> Unit
) {
    // 1. İK & Yönetici Operasyonel Tercih Anahtarları
    var multiShiftOn by remember(config.multiShiftEnabled) { mutableStateOf(config.multiShiftEnabled) }
    var flexShiftOn by remember(config.flexibleShiftFeatureEnabled) { mutableStateOf(config.flexibleShiftFeatureEnabled) }
    var fixedBreakOn by remember(config.fixedBreakDeductionEnabled) { mutableStateOf(config.fixedBreakDeductionEnabled) }
    var autoCloseOn by remember(config.autoShiftCloseEnabled) { mutableStateOf(config.autoShiftCloseEnabled) }
    var autoCloseHoursStr by remember(config.autoShiftCloseHours) { mutableStateOf(config.autoShiftCloseHours.toString()) }
    var customRestOn by remember(config.customRestDayEnabled) { mutableStateOf(config.customRestDayEnabled) }
    var assignmentEndOn by remember(config.assignmentEndDateEnabled) { mutableStateOf(config.assignmentEndDateEnabled) }
    var ttsOn by remember(config.ttsGreetingEnabled) { mutableStateOf(config.ttsGreetingEnabled) }
    var announceOn by remember(config.kioskAnnouncementEnabled) { mutableStateOf(config.kioskAnnouncementEnabled) }
    var announceText by remember(config.kioskAnnouncementText) { mutableStateOf(config.kioskAnnouncementText) }

    // 2. Varsayılan Mesai Düzeni
    var workMask by remember(defaultSchedule) { mutableIntStateOf(defaultSchedule?.workDaysMask ?: 31) }
    var startTimeStr by remember(defaultSchedule) { mutableStateOf(formatMinutesToTime(defaultSchedule?.shiftStartMinutes ?: 480)) }
    var endTimeStr by remember(defaultSchedule) { mutableStateOf(formatMinutesToTime(defaultSchedule?.shiftEndMinutes ?: 1020)) }
    var graceStr by remember(defaultSchedule) { mutableStateOf((defaultSchedule?.graceMinutes ?: 10).toString()) }
    var breakTracking by remember(defaultSchedule) { mutableStateOf(defaultSchedule?.breakTrackingEnabled ?: true) }
    var defIsFlexible by remember(defaultSchedule) { mutableStateOf(defaultSchedule?.isFlexibleShift ?: false) }
    var defTargetDailyStr by remember(defaultSchedule) { mutableStateOf((defaultSchedule?.targetDailyMinutes ?: 480).toString()) }
    var defFixedBreakStr by remember(defaultSchedule) { mutableStateOf((defaultSchedule?.fixedBreakMinutes ?: 0).toString()) }

    // 3. Yeni Özel Vardiya Formu (Çoklu vardiya açıkken)
    var newShiftName by remember { mutableStateOf("") }
    var newShiftMask by remember { mutableIntStateOf(31) }
    var newShiftStart by remember { mutableStateOf("08:00") }
    var newShiftEnd by remember { mutableStateOf("16:00") }
    var newShiftGrace by remember { mutableStateOf("10") }
    var newShiftBreak by remember { mutableStateOf(true) }
    var newShiftFlex by remember { mutableStateOf(false) }
    var newShiftTargetMins by remember { mutableStateOf("480") }
    var newShiftFixedBreak by remember { mutableStateOf("0") }

    // 4. İzin ve Sağlık Raporu Formu
    val activeEmps = remember(employees) { employees.filter { it.isActive && !it.isDeleted } }
    var selectedLeaveEmpId by remember(activeEmps) { mutableStateOf(activeEmps.firstOrNull()?.id ?: 0L) }
    var selectedLeaveType by remember { mutableStateOf(LeaveType.ANNUAL) }
    var leaveStartDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var leaveEndDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var excuseStartStr by remember { mutableStateOf("08:00") }
    var excuseEndStr by remember { mutableStateOf("10:00") }
    var leaveNote by remember { mutableStateOf("") }

    LaunchedEffect(activeEmps) {
        if (selectedLeaveEmpId == 0L && activeEmps.isNotEmpty()) {
            selectedLeaveEmpId = activeEmps.first().id
        }
    }

    // 5. Resmi & Yarım Gün Arife Tatil Formu
    var holidayBulkText by remember { mutableStateOf("") }
    var selectedHolType by remember { mutableStateOf(HolidayType.OFFICIAL) }
    var isHalfDayEve by remember { mutableStateOf(false) }
    var halfDayEndStr by remember { mutableStateOf("13:00") }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // BÖLÜM A: İK OPERASYONEL MODÜL SEÇENEKLERİ & KİOSK DUYURU BANDI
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "İK & ÇALIŞMA MODELİ TERCİH ANAHTARLARI",
                        color = AppColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    StatusPill(text = "İK + Yönetici", color = AppColors.Teal)
                }

                FeatureToggleRow(
                    title = "Çoklu Vardiya Sistemi",
                    subtitle = "Sabah, Akşam, Gece gibi birden fazla vardiya tanımlayıp personele atamayı açar.",
                    checked = multiShiftOn,
                    onCheckedChange = { multiShiftOn = it }
                )
                FeatureToggleRow(
                    title = "Esnek Saatli / Part-Time Vardiya Modeli",
                    subtitle = "Sabit giriş saati yerine günlük hedef çalışma süresi (dakika) bazlı takip sağlar.",
                    checked = flexShiftOn,
                    onCheckedChange = { flexShiftOn = it }
                )
                FeatureToggleRow(
                    title = "Sabit Ara Dinlenme (Yasal Mola) Düşümü",
                    subtitle = "Personel mola butonuna basmasa bile 4,5 saati aşan çalışmadan sabit mola süresini düşer.",
                    checked = fixedBreakOn,
                    onCheckedChange = { fixedBreakOn = it }
                )
                FeatureToggleRow(
                    title = "Otomatik Vardiya Kapatma",
                    subtitle = "Çıkış basmayı unutan personellerin kaydını belirlenen azami saat sonunda otomatik kapatır.",
                    checked = autoCloseOn,
                    onCheckedChange = { autoCloseOn = it }
                )
                if (autoCloseOn) {
                    OutlinedTextField(
                        value = autoCloseHoursStr,
                        onValueChange = { autoCloseHoursStr = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Otomatik Kapatma Süresi (Saat, örn: 14)") },
                        singleLine = true,
                        colors = appFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                FeatureToggleRow(
                    title = "Kişiye Özel Hafta Tatili Günü",
                    subtitle = "Hafta sonu çalışan ekiplerde personel bazlı dinlenme günü (ör. Salı) seçilmesini açar.",
                    checked = customRestOn,
                    onCheckedChange = { customRestOn = it }
                )
                FeatureToggleRow(
                    title = "Görev Bitiş Tarihi (Stajyer / Taşeron)",
                    subtitle = "Sözleşme bitiş tarihi dolan personelleri otomatik Pasif duruma alır.",
                    checked = assignmentEndOn,
                    onCheckedChange = { assignmentEndOn = it }
                )
                FeatureToggleRow(
                    title = "Türkçe Sesli İsimli Karşılama (TTS)",
                    subtitle = "Giriş-çıkış yapıldığında personelin adıyla sesli karşılama yapar.",
                    checked = ttsOn,
                    onCheckedChange = { ttsOn = it }
                )
                FeatureToggleRow(
                    title = "Kiosk Duyuru ve Vardiya Notu Bandı",
                    subtitle = "Kiosk bekleme ekranının üst kısmında personele yönelik duyuru şeridi gösterir.",
                    checked = announceOn,
                    onCheckedChange = { announceOn = it }
                )
                if (announceOn) {
                    OutlinedTextField(
                        value = announceText,
                        onValueChange = { announceText = it },
                        label = { Text("Kiosk Duyuru Metni") },
                        colors = appFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Button(
                    onClick = {
                        onSaveHrOperationalToggles(
                            multiShiftOn,
                            flexShiftOn,
                            fixedBreakOn,
                            autoCloseOn,
                            autoCloseHoursStr.toIntOrNull() ?: 14,
                            customRestOn,
                            assignmentEndOn,
                            ttsOn,
                            announceOn,
                            announceText
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Cyan),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("İK MODÜL VE DUYURU TERCİHLERİNİ KAYDET", fontWeight = FontWeight.Bold)
                }
            }
        }

        // BÖLÜM B: STANDART MESAİ & ÇOKLU VARDİYA TANIMLARI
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
                Text(
                    text = "VARSAYILAN MESAİ SAATLERİ VE ÇALIŞMA GÜNLERİ",
                    color = AppColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WEEK_DAYS.forEach { d ->
                        val selected = (workMask and d.bit) != 0
                        FilterChip(
                            selected = selected,
                            onClick = {
                                workMask = if (selected) (workMask and d.bit.inv()) else (workMask or d.bit)
                            },
                            label = { Text(d.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SmartTimeInputField(
                        label = "Mesai Başlangıç",
                        value = startTimeStr,
                        onValueChange = { startTimeStr = it },
                        modifier = Modifier.weight(1f)
                    )
                    SmartTimeInputField(
                        label = "Mesai Bitiş",
                        value = endTimeStr,
                        onValueChange = { endTimeStr = it },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = graceStr,
                        onValueChange = { graceStr = it.filter { c -> c.isDigit() }.take(3) },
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
                    Text("Kiosk Ekranında Mola Butonlarını Göster", color = AppColors.TextPrimary, fontSize = 13.sp)
                    Switch(checked = breakTracking, onCheckedChange = { breakTracking = it })
                }

                if (config.flexibleShiftFeatureEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Bu Mesaiyi Esnek Saatli / Part-Time Yap", color = AppColors.TextPrimary, fontSize = 13.sp)
                        Switch(checked = defIsFlexible, onCheckedChange = { defIsFlexible = it })
                    }
                    if (defIsFlexible) {
                        OutlinedTextField(
                            value = defTargetDailyStr,
                            onValueChange = { defTargetDailyStr = it.filter { c -> c.isDigit() }.take(3) },
                            label = { Text("Günlük Hedef Süre (Dakika, örn: 480)") },
                            singleLine = true,
                            colors = appFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (config.fixedBreakDeductionEnabled) {
                    OutlinedTextField(
                        value = defFixedBreakStr,
                        onValueChange = { defFixedBreakStr = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Sabit Yasal Mola Düşümü (Dakika, örn: 60)") },
                        singleLine = true,
                        colors = appFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Button(
                    onClick = {
                        onUpdateDefaultSchedule(
                            workMask,
                            parseMinutesFromTime(startTimeStr, 480),
                            parseMinutesFromTime(endTimeStr, 1020),
                            graceStr.toIntOrNull() ?: 10,
                            breakTracking,
                            defIsFlexible,
                            defTargetDailyStr.toIntOrNull() ?: 480,
                            defFixedBreakStr.toIntOrNull() ?: 0,
                            if (config.autoShiftCloseEnabled) config.autoShiftCloseHours * 60 else 0
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("ANA MESAİ AYARLARINI KAYDET", fontWeight = FontWeight.Bold)
                }

                // ÇOKLU VARDİYA LİSTESİ & YENİ VARDİYA EKLEME
                if (config.multiShiftEnabled) {
                    Text(
                        text = "TANIMLI VARDİYALAR (${schedules.size})",
                        color = AppColors.Cyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    schedules.forEach { sc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(AppColors.InputSurface, RoundedCornerShape(8.dp))
                                .border(1.dp, AppColors.Border, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sc.name, color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                val desc = if (sc.isFlexibleShift) {
                                    "Esnek Mesai • Hedef: ${sc.targetDailyMinutes} dk"
                                } else {
                                    "${formatMinutesToTime(sc.shiftStartMinutes)} - ${formatMinutesToTime(sc.shiftEndMinutes)} (Tolerans: ${sc.graceMinutes} dk)"
                                }
                                Text(desc, color = AppColors.TextSecondary, fontSize = 11.5.sp)
                            }
                            if (!sc.isDefault) {
                                TextButton(onClick = { onDeleteCustomSchedule(sc.id) }) {
                                    Text("Sil", color = AppColors.Red)
                                }
                            } else {
                                StatusPill(text = "Varsayılan", color = AppColors.Green)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = newShiftName,
                        onValueChange = { newShiftName = it },
                        label = { Text("Yeni Vardiya Adı (örn: Gece Vardiyası)") },
                        singleLine = true,
                        colors = appFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        WEEK_DAYS.forEach { d ->
                            val selected = (newShiftMask and d.bit) != 0
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    newShiftMask = if (selected) (newShiftMask and d.bit.inv()) else (newShiftMask or d.bit)
                                },
                                label = { Text(d.label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SmartTimeInputField("Başlangıç", newShiftStart, { newShiftStart = it }, Modifier.weight(1f))
                        SmartTimeInputField("Bitiş", newShiftEnd, { newShiftEnd = it }, Modifier.weight(1f))
                        OutlinedTextField(
                            value = newShiftGrace,
                            onValueChange = { newShiftGrace = it.filter { c -> c.isDigit() }.take(3) },
                            label = { Text("Tolerans") },
                            singleLine = true,
                            colors = appFieldColors(),
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                    if (config.flexibleShiftFeatureEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Esnek / Part-Time Vardiya", color = AppColors.TextPrimary, fontSize = 12.5.sp)
                            Switch(checked = newShiftFlex, onCheckedChange = { newShiftFlex = it })
                        }
                        if (newShiftFlex) {
                            OutlinedTextField(
                                value = newShiftTargetMins,
                                onValueChange = { newShiftTargetMins = it.filter { c -> c.isDigit() }.take(3) },
                                label = { Text("Günlük Hedef Süre (dk)") },
                                singleLine = true,
                                colors = appFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    if (config.fixedBreakDeductionEnabled) {
                        OutlinedTextField(
                            value = newShiftFixedBreak,
                            onValueChange = { newShiftFixedBreak = it.filter { c -> c.isDigit() }.take(3) },
                            label = { Text("Sabit Ara Dinlenme Düşümü (dk)") },
                            singleLine = true,
                            colors = appFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onSaveCustomSchedule(
                                0L,
                                newShiftName,
                                newShiftMask,
                                parseMinutesFromTime(newShiftStart, 480),
                                parseMinutesFromTime(newShiftEnd, 960),
                                newShiftGrace.toIntOrNull() ?: 10,
                                newShiftBreak,
                                newShiftFlex,
                                newShiftTargetMins.toIntOrNull() ?: 480,
                                newShiftFixedBreak.toIntOrNull() ?: 0,
                                if (config.autoShiftCloseEnabled) config.autoShiftCloseHours * 60 else 0
                            )
                            newShiftName = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("+ YENİ VARDİYA EKLE", color = AppColors.Cyan, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // BÖLÜM C: İZİN, SAĞLIK RAPORU VE SAATLİK MAZERET YÖNETİMİ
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
                Text(
                    text = "İZİN, SAĞLIK RAPORU VE SAATLİK MAZERET GİRİŞİ",
                    color = AppColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                if (activeEmps.isEmpty()) {
                    Text("İzin tanımlamak için önce personel ekleyin.", color = AppColors.TextSecondary, fontSize = 12.sp)
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        activeEmps.forEach { emp ->
                            FilterChip(
                                selected = selectedLeaveEmpId == emp.id,
                                onClick = { selectedLeaveEmpId = emp.id },
                                label = { Text("${emp.fullName} (${emp.tcLast4})", fontSize = 11.5.sp) }
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LeaveType.entries.forEach { lt ->
                            FilterChip(
                                selected = selectedLeaveType == lt,
                                onClick = { selectedLeaveType = lt },
                                label = { Text(lt.displayLabel, fontSize = 11.5.sp) }
                            )
                        }
                    }

                    if (selectedLeaveType == LeaveType.HOURLY_EXCUSE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = leaveStartDate,
                                onValueChange = { leaveStartDate = it },
                                label = { Text("Tarih (YYYY-AA-GG)") },
                                singleLine = true,
                                colors = appFieldColors(),
                                modifier = Modifier.weight(1.2f)
                            )
                            SmartTimeInputField("Başlangıç", excuseStartStr, { excuseStartStr = it }, Modifier.weight(1f))
                            SmartTimeInputField("Bitiş", excuseEndStr, { excuseEndStr = it }, Modifier.weight(1f))
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = leaveStartDate,
                                onValueChange = { leaveStartDate = it },
                                label = { Text("Başlangıç (YYYY-AA-GG)") },
                                singleLine = true,
                                colors = appFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = leaveEndDate,
                                onValueChange = { leaveEndDate = it },
                                label = { Text("Bitiş (YYYY-AA-GG)") },
                                singleLine = true,
                                colors = appFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = leaveNote,
                        onValueChange = { leaveNote = it },
                        label = { Text("Açıklama / Rapor No (İsteğe Bağlı)") },
                        singleLine = true,
                        colors = appFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            onAddLeaveEntry(
                                selectedLeaveEmpId,
                                selectedLeaveType,
                                leaveStartDate,
                                leaveEndDate,
                                parseMinutesFromTime(excuseStartStr, 480),
                                parseMinutesFromTime(excuseEndStr, 600),
                                leaveNote
                            )
                            leaveNote = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Blue),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("İZİN / RAPOR KAYDET", fontWeight = FontWeight.Bold)
                    }

                    val empMap = remember(employees) { employees.associateBy { it.id } }
                    leaves.take(15).forEach { lv ->
                        val empName = empMap[lv.employeeId]?.fullName ?: "Personel #${lv.employeeId}"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(AppColors.InputSurface, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("$empName — ${lv.leaveType.displayLabel}", color = AppColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                                val rangeStr = if (lv.leaveType == LeaveType.HOURLY_EXCUSE) {
                                    "${lv.startDate} (${formatMinutesToTime(lv.startMinutes)} - ${formatMinutesToTime(lv.endMinutes)})"
                                } else {
                                    "${lv.startDate} → ${lv.endDate}"
                                }
                                Text(rangeStr, color = AppColors.TextSecondary, fontSize = 11.sp)
                            }
                            TextButton(onClick = { onDeleteLeaveEntry(lv.id) }) {
                                Text("Sil", color = AppColors.Red)
                            }
                        }
                    }
                }
            }
        }

        // BÖLÜM D: RESMİ TATİL VE YARIM GÜN ARİFE TANIMLARI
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
                Text(
                    text = "RESMİ TATİL VE YARIM GÜN ARİFE TANIMLARI",
                    color = AppColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HolidayType.entries.forEach { ht ->
                        val lbl = when (ht) {
                            HolidayType.OFFICIAL -> "Resmi Tatil"
                            HolidayType.RELIGIOUS -> "Dini Bayram"
                            HolidayType.ADMINISTRATIVE -> "İdari İzin"
                        }
                        FilterChip(
                            selected = selectedHolType == ht,
                            onClick = { selectedHolType = ht },
                            label = { Text(lbl) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Yarım Gün Tatil / Arife Günü", color = AppColors.TextPrimary, fontSize = 13.sp)
                    Switch(checked = isHalfDayEve, onCheckedChange = { isHalfDayEve = it })
                }

                if (isHalfDayEve) {
                    SmartTimeInputField(
                        label = "Arife Mesai Bitiş Saati (örn: 13:00)",
                        value = halfDayEndStr,
                        onValueChange = { halfDayEndStr = it }
                    )
                }

                OutlinedTextField(
                    value = holidayBulkText,
                    onValueChange = { holidayBulkText = it },
                    label = { Text("Tarih ve Açıklama (Her satıra: YYYY-AA-GG Tatil Adı)") },
                    minLines = 2,
                    colors = appFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        onAddBulkHolidays(
                            holidayBulkText,
                            selectedHolType,
                            isHalfDayEve,
                            parseMinutesFromTime(halfDayEndStr, 780)
                        )
                        holidayBulkText = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("TATİL KAYITLARINI EKLE", fontWeight = FontWeight.Bold)
                }

                holidays.forEach { hol ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(AppColors.InputSurface, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val halfTag = if (hol.isHalfDay) " [Yarım Gün • Bitiş: ${formatMinutesToTime(hol.halfDayEndMinutes)}]" else ""
                            Text("${hol.holidayDate} — ${hol.label}$halfTag", color = AppColors.TextPrimary, fontSize = 12.5.sp)
                        }
                        TextButton(onClick = { onDeleteHoliday(hol.id) }) {
                            Text("Sil", color = AppColors.Red)
                        }
                    }
                }
            }
        }
    }
}
