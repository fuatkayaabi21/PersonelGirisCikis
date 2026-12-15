package com.personeltakip.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.model.EventType
import com.personeltakip.app.domain.BackupManager
import com.personeltakip.app.domain.MonthlyEmployeeMetrics
import com.personeltakip.app.domain.MonthlyReportCalculator
import com.personeltakip.app.ui.components.BrandHeaderBlock
import com.personeltakip.app.ui.components.EmployeeAvatar
import com.personeltakip.app.ui.components.SmartTimeInputField
import com.personeltakip.app.ui.components.StatusPill
import com.personeltakip.app.ui.theme.AppColors
import com.personeltakip.app.ui.theme.appFieldColors
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class ReportFilter {
    ALL,
    MISSING_CHECKOUT,
    HIGH_LATE
}

@Composable
fun MonthlyReportScreen(
    institutionName: String,
    institutionLogoPath: String,
    yearMonth: YearMonth,
    reportRows: List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onExportFormat: (String) -> Unit,
    onAddManualLog: (employeeId: Long, eventType: EventType, dateIso: String, timeHm: String, note: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeFilter by remember { mutableStateOf(ReportFilter.ALL) }
    var selectedDept by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    var fixTargetEmployee by remember { mutableStateOf<EmployeeEntity?>(null) }
    var fixDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var fixTime by remember { mutableStateOf("17:00") }
    var fixNote by remember { mutableStateOf("Eksik çıkış rapordan düzeltildi") }

    val trLocale = remember { Locale("tr", "TR") }

    val departments = remember(reportRows) {
        reportRows
            .map { BackupManager.normalizeDepartmentName(it.first.department) }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }

    val monthLabel = remember(yearMonth) {
        yearMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", trLocale)).uppercase(trLocale)
    }

    val totalWorkHours = remember(reportRows) {
        reportRows.sumOf { (_, m) ->
            val avg = m.averageWorkMinutes ?: 0
            val completedDays = (m.presentDaysCount - m.missingCheckoutCount).coerceAtLeast(0)
            (avg * completedDays) / 60
        }
    }
    val avgLateRate = remember(reportRows) {
        val active = reportRows.filter { it.second.presentDaysCount > 0 }
        if (active.isEmpty()) 0.0 else active.map { it.second.lateArrivalRatePercent }.average()
    }
    val missingEmployeesCount = remember(reportRows) { reportRows.count { it.second.missingCheckoutCount > 0 } }
    val totalMissingDays = remember(reportRows) { reportRows.sumOf { it.second.missingCheckoutCount } }
    val activeWithLogsCount = remember(reportRows) { reportRows.count { it.second.presentDaysCount > 0 } }

    val filteredRows = remember(reportRows, activeFilter, selectedDept, searchQuery) {
        val q = searchQuery.trim().lowercase(trLocale)
        reportRows.filter { (emp, m) ->
            val empDeptNorm = BackupManager.normalizeDepartmentName(emp.department)
            val matchesFilter = when (activeFilter) {
                ReportFilter.ALL -> true
                ReportFilter.MISSING_CHECKOUT -> m.missingCheckoutCount > 0
                ReportFilter.HIGH_LATE -> m.lateArrivalRatePercent > 10.0
            }
            val matchesDept = selectedDept == null || empDeptNorm.equals(selectedDept, ignoreCase = true)
            val matchesSearch = q.isEmpty() ||
                emp.fullName.lowercase(trLocale).contains(q) ||
                empDeptNorm.lowercase(trLocale).contains(q) ||
                emp.tcLast4.contains(q)
            matchesFilter && matchesDept && matchesSearch
        }
    }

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
                                institutionName = institutionName,
                                institutionLogoPath = institutionLogoPath,
                                subtitle = "AYLIK DEVAM RAPORU",
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = onBack,
                                border = BorderStroke(1.dp, AppColors.Border),
                                shape = RoundedCornerShape(8.dp)
                            ) { Text("← GERİ", color = AppColors.TextPrimary, fontSize = 11.sp) }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = onPreviousMonth,
                                border = BorderStroke(1.dp, AppColors.Border),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) { Text("<", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold) }
                            Text(monthLabel, color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            OutlinedButton(
                                onClick = onNextMonth,
                                border = BorderStroke(1.dp, AppColors.Border),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) { Text(">", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold) }

                            Button(
                                onClick = { onExportFormat("EXCEL") },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green)
                            ) { Text("EXCEL", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                            Button(
                                onClick = { onExportFormat("PDF") },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Red)
                            ) { Text("PDF", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                            Button(
                                onClick = { onExportFormat("CSV") },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Blue)
                            ) { Text("CSV", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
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
                            subtitle = "AYLIK PERSONEL DEVAM VE MESAİ RAPORU"
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = onPreviousMonth,
                                border = BorderStroke(1.dp, AppColors.Border),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) { Text("<", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold) }
                            Text(
                                text = monthLabel,
                                color = AppColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            OutlinedButton(
                                onClick = onNextMonth,
                                border = BorderStroke(1.dp, AppColors.Border),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) { Text(">", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold) }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onExportFormat("EXCEL") },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green)
                            ) { Text("EXCEL", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                            Button(
                                onClick = { onExportFormat("PDF") },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Red)
                            ) { Text("PDF RAPOR", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                            Button(
                                onClick = { onExportFormat("CSV") },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Blue)
                            ) { Text("CSV İNDİR", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                            OutlinedButton(
                                onClick = onBack,
                                border = BorderStroke(1.dp, AppColors.Border),
                                shape = RoundedCornerShape(8.dp)
                            ) { Text("← GERİ", color = AppColors.TextPrimary, fontSize = 12.sp) }
                        }
                    }
                }
            }
            HorizontalDivider(color = AppColors.Border)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 4 KPI SUMMARY CARDS
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .let { if (isCompact) it.horizontalScroll(rememberScrollState()) else it },
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val cardModifier = if (isCompact) Modifier.width(190.dp) else Modifier.weight(1f)
                    KpiCard(
                        title = "Toplam Çalışma Süresi",
                        value = "$totalWorkHours Saat",
                        subtitle = "${reportRows.size} personel verisi",
                        accentColor = AppColors.Cyan,
                        modifier = cardModifier
                    )
                    KpiCard(
                        title = "Ortalama Geç Kalma Oranı",
                        value = "%${"%.1f".format(avgLateRate)}",
                        subtitle = "$activeWithLogsCount aktif katılımlı personel",
                        accentColor = if (avgLateRate > 10.0) AppColors.Amber else AppColors.Green,
                        modifier = cardModifier
                    )
                    KpiCard(
                        title = "Eksik Çıkış (Kritik)",
                        value = "$missingEmployeesCount Personel ($totalMissingDays Gün)",
                        subtitle = "Giriş yaptı, çıkış yapmadı",
                        accentColor = if (totalMissingDays > 0) AppColors.Red else AppColors.Green,
                        highlightBorder = totalMissingDays > 0,
                        modifier = cardModifier
                    )
                    KpiCard(
                        title = "Kayıtlı Personel",
                        value = "${reportRows.size} Kişi",
                        subtitle = "Aktif giriş yapan: $activeWithLogsCount",
                        accentColor = AppColors.Blue,
                        modifier = cardModifier
                    )
                }

                // FILTER & SEARCH BAR
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = activeFilter == ReportFilter.ALL,
                            onClick = { activeFilter = ReportFilter.ALL },
                            label = { Text("Tümü (${reportRows.size})") }
                        )
                        FilterChip(
                            selected = activeFilter == ReportFilter.MISSING_CHECKOUT,
                            onClick = {
                                activeFilter = if (activeFilter == ReportFilter.MISSING_CHECKOUT) ReportFilter.ALL else ReportFilter.MISSING_CHECKOUT
                            },
                            label = { Text("Eksik Çıkış ($missingEmployeesCount)") }
                        )
                        FilterChip(
                            selected = activeFilter == ReportFilter.HIGH_LATE,
                            onClick = {
                                activeFilter = if (activeFilter == ReportFilter.HIGH_LATE) ReportFilter.ALL else ReportFilter.HIGH_LATE
                            },
                            label = { Text("Geç Kalan (> %10)") }
                        )
                        departments.forEach { dept ->
                            FilterChip(
                                selected = selectedDept.equals(dept, ignoreCase = true),
                                onClick = {
                                    selectedDept = if (selectedDept.equals(dept, ignoreCase = true)) null else dept
                                },
                                label = { Text(dept) }
                            )
                        }
                    }

                    if (!isCompact) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AppColors.TextSecondary) },
                            label = { Text("Personel Ara...") },
                            singleLine = true,
                            colors = appFieldColors(),
                            modifier = Modifier.width(240.dp)
                        )
                    }
                }

                // DATA TABLE CONTAINER
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
                    border = BorderStroke(1.dp, AppColors.Border)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(AppColors.InputSurface)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("PERSONEL / BİRİM", color = AppColors.TextSecondary, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(2.2f))
                            Text("GİRİŞ GÜN", color = AppColors.TextSecondary, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(0.9f))
                            Text("GEÇ KALMA", color = AppColors.TextSecondary, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(1.1f))
                            if (!isCompact) {
                                Text("ORT. GİRİŞ", color = AppColors.TextSecondary, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(0.9f))
                                Text("ORT. ERKEN ÇIKIŞ", color = AppColors.TextSecondary, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(1.1f))
                                Text("ORT. MESAİ", color = AppColors.TextSecondary, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(1.0f))
                            }
                            Text("EKSİK ÇIKIŞ DURUMU", color = AppColors.TextSecondary, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(1.6f))
                            Text("İŞLEM", color = AppColors.TextSecondary, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(1.0f))
                        }
                        HorizontalDivider(color = AppColors.Border)

                        if (filteredRows.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = if (reportRows.isEmpty()) "Bu dönem için personel verisi bulunmuyor."
                                        else "Seçili filtrelere uygun personel kaydı bulunamadı.",
                                        color = AppColors.TextSecondary,
                                        fontSize = 13.sp
                                    )
                                    if (reportRows.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = {
                                                activeFilter = ReportFilter.ALL
                                                selectedDept = null
                                                searchQuery = ""
                                            },
                                            border = BorderStroke(1.dp, AppColors.Cyan)
                                        ) {
                                            Text("Filtreleri Temizle", color = AppColors.Cyan, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(modifier = Modifier.weight(1f)) {
                                items(filteredRows, key = { it.first.id }) { (emp, m) ->
                                    val avgIn = MonthlyReportCalculator.formatMinutesAsTime(m.averageCheckInMinutes)
                                    val avgEarlyOut = MonthlyReportCalculator.formatMinutesAsTime(m.averageEarlyCheckOutMinutes)
                                    val avgWork = MonthlyReportCalculator.formatDurationHoursMinutes(m.averageWorkMinutes)
                                    val lateColor = when {
                                        m.lateArrivalRatePercent >= 20.0 -> AppColors.Red
                                        m.lateArrivalRatePercent > 10.0 -> AppColors.Amber
                                        else -> AppColors.TextPrimary
                                    }
                                    val empDeptDisplay = BackupManager.normalizeDepartmentName(emp.department)

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(2.2f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            EmployeeAvatar(fullName = emp.fullName, photoPath = emp.photoPath, size = 36.dp)
                                            Column {
                                                Text(emp.fullName, color = AppColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("$empDeptDisplay • TC: ${emp.tcLast4}", color = AppColors.TextSecondary, fontSize = 11.sp, maxLines = 1)
                                            }
                                        }
                                        Text("${m.presentDaysCount} Gün", color = AppColors.TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(0.9f))
                                        Text("%${"%.1f".format(m.lateArrivalRatePercent)} (${m.lateArrivalCount})", color = lateColor, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.weight(1.1f))
                                        if (!isCompact) {
                                            Text(avgIn, color = AppColors.TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(0.9f))
                                            Text(avgEarlyOut, color = AppColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1.1f))
                                            Text(avgWork, color = AppColors.TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1.0f))
                                        }
                                        Row(modifier = Modifier.weight(1.6f)) {
                                            if (m.missingCheckoutCount > 0) {
                                                StatusPill(
                                                    text = "⚠ ${m.missingCheckoutCount} Gün — Giriş Var, Çıkış Yok",
                                                    color = if (m.missingCheckoutCount >= 3) AppColors.Red else AppColors.Amber
                                                )
                                            } else {
                                                StatusPill(text = "0 (Sorunsuz)", color = AppColors.Green)
                                            }
                                        }
                                        Row(modifier = Modifier.weight(1.0f)) {
                                            OutlinedButton(
                                                onClick = { fixTargetEmployee = emp },
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (m.missingCheckoutCount > 0) AppColors.Amber else AppColors.Border
                                                ),
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = "Manuel Düzelt",
                                                    color = if (m.missingCheckoutCount > 0) AppColors.Amber else AppColors.TextPrimary,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                    HorizontalDivider(color = AppColors.Border.copy(alpha = 0.5f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val targetEmp = fixTargetEmployee
    if (targetEmp != null) {
        AlertDialog(
            onDismissRequest = { fixTargetEmployee = null },
            containerColor = AppColors.CardSurface,
            title = { Text("Manuel Çıkış Ekle — ${targetEmp.fullName}", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = fixDate,
                        onValueChange = { fixDate = it },
                        label = { Text("Tarih (YYYY-MM-DD)") },
                        singleLine = true,
                        colors = appFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    SmartTimeInputField(
                        label = "Çıkış Saati (SS:DD)",
                        value = fixTime,
                        onValueChange = { fixTime = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = fixNote,
                        onValueChange = { fixNote = it },
                        label = { Text("Açıklama") },
                        singleLine = true,
                        colors = appFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddManualLog(targetEmp.id, EventType.OUT, fixDate, fixTime, fixNote)
                        fixTargetEmployee = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Amber)
                ) {
                    Text("ÇIKIŞ KAYDET", color = Color(0xFF1F1300), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { fixTargetEmployee = null }) {
                    Text("İptal", color = AppColors.TextPrimary)
                }
            }
        )
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    highlightBorder: Boolean = false,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
        border = BorderStroke(1.dp, if (highlightBorder) accentColor else AppColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, color = AppColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(value, color = AppColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
    }
}
