package com.personeltakip.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.model.DailyMatrixCode
import com.personeltakip.app.data.model.EventType
import com.personeltakip.app.domain.MonthlyEmployeeMetrics
import com.personeltakip.app.domain.MonthlyReportCalculator
import com.personeltakip.app.ui.components.BrandHeaderBlock
import com.personeltakip.app.ui.components.EmployeeAvatar
import com.personeltakip.app.ui.components.SmartTimeInputField
import com.personeltakip.app.ui.components.StatusPill
import com.personeltakip.app.ui.components.appFieldColors
import com.personeltakip.app.ui.theme.AppColors
import java.time.LocalDate
import java.time.YearMonth

private enum class ReportViewMode {
    SUMMARY,
    MATRIX_31
}

private enum class ReportFilter {
    ALL,
    MISSING_CHECKOUT,
    LATE_ARRIVAL,
    OVERTIME
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthlyReportScreen(
    institutionName: String,
    institutionLogoPath: String,
    yearMonth: YearMonth,
    reportRows: List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>>,
    matrixRows: List<Pair<EmployeeEntity, List<DailyMatrixCode>>>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onExportFormat: (String) -> Unit,
    onAddManualLog: (empId: Long, eventType: EventType, dateIso: String, timeHm: String, note: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var viewMode by remember { mutableStateOf(ReportViewMode.SUMMARY) }
    var filter by remember { mutableStateOf(ReportFilter.ALL) }
    var manualFixEmp by remember { mutableStateOf<EmployeeEntity?>(null) }

    val filteredRows = remember(reportRows, filter) {
        when (filter) {
            ReportFilter.ALL -> reportRows
            ReportFilter.MISSING_CHECKOUT -> reportRows.filter { it.second.missingCheckoutCount > 0 }
            ReportFilter.LATE_ARRIVAL -> reportRows.filter { it.second.lateArrivalCount > 0 }
            ReportFilter.OVERTIME -> reportRows.filter { it.second.weeklyOvertimeMinutes > 0 || it.second.holidayWorkMinutes > 0 }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.Background)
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
                    institutionName = institutionName,
                    institutionLogoPath = institutionLogoPath,
                    subtitle = "AYLIK PUANTAJ, FAZLA MESAİ VE MATRİS RAPORLARI",
                    modifier = Modifier.weight(1f)
                )

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onPreviousMonth) { Text("← Önceki") }
                    StatusPill(text = yearMonth.toString(), color = AppColors.Cyan)
                    OutlinedButton(onClick = onNextMonth) { Text("Sonraki →") }
                    Button(
                        onClick = onBack,
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.InputSurface),
                        border = BorderStroke(1.dp, AppColors.Border)
                    ) {
                        Text("Portala Dön", color = AppColors.TextPrimary)
                    }
                }
            }
        }

        // GÖRÜNÜM SEÇİCİ & DIŞA AKTARIM BUTONLARI
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = AppColors.CardSurface,
            border = BorderStroke(1.dp, AppColors.Border)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = viewMode == ReportViewMode.SUMMARY,
                        onClick = { viewMode = ReportViewMode.SUMMARY },
                        label = { Text("Özet & Fazla Mesai Tablosu", fontWeight = FontWeight.Bold) }
                    )
                    FilterChip(
                        selected = viewMode == ReportViewMode.MATRIX_31,
                        onClick = { viewMode = ReportViewMode.MATRIX_31 },
                        label = { Text("1–31 Gün Puantaj Matrisi", fontWeight = FontWeight.Bold) }
                    )

                    Spacer(Modifier.width(12.dp))

                    Button(
                        onClick = { onExportFormat("EXCEL") },
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green)
                    ) {
                        Text("EXCEL (CSV)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { onExportFormat("MUHASEBE") },
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                    ) {
                        Text("Muhasebe Puantaj", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { onExportFormat("PDF") },
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Blue)
                    ) {
                        Text("Rapor PDF", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { onExportFormat("MATRIX_PDF") },
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Purple)
                    ) {
                        Text("Matris PDF (1–31)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (viewMode == ReportViewMode.SUMMARY) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = filter == ReportFilter.ALL, onClick = { filter = ReportFilter.ALL }, label = { Text("Tümü (${reportRows.size})") })
                        FilterChip(
                            selected = filter == ReportFilter.MISSING_CHECKOUT,
                            onClick = { filter = ReportFilter.MISSING_CHECKOUT },
                            label = { Text("Eksik Çıkış (${reportRows.count { it.second.missingCheckoutCount > 0 }})") }
                        )
                        FilterChip(
                            selected = filter == ReportFilter.LATE_ARRIVAL,
                            onClick = { filter = ReportFilter.LATE_ARRIVAL },
                            label = { Text("Geç Kalanlar (${reportRows.count { it.second.lateArrivalCount > 0 }})") }
                        )
                        FilterChip(
                            selected = filter == ReportFilter.OVERTIME,
                            onClick = { filter = ReportFilter.OVERTIME },
                            label = { Text("Fazla / Tatil Mesaisi (${reportRows.count { it.second.weeklyOvertimeMinutes > 0 || it.second.holidayWorkMinutes > 0 }})") }
                        )
                    }
                }
            }
        }

        // İÇERİK ALANI
        if (viewMode == ReportViewMode.SUMMARY) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredRows.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = AppColors.CardSurface
                    ) {
                        Text(
                            text = "Bu filtre için görüntülenecek personel kaydı bulunmuyor.",
                            color = AppColors.TextSecondary,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                } else {
                    filteredRows.forEach { (emp, m) ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = AppColors.CardSurface,
                            border = BorderStroke(1.dp, if (m.missingCheckoutCount > 0) AppColors.Red.copy(alpha = 0.6f) else AppColors.Border)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    EmployeeAvatar(fullName = emp.fullName, photoPath = emp.photoPath, size = 38.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(emp.fullName, color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Text("${emp.department} • Son 4: ${emp.tcLast4}", color = AppColors.TextSecondary, fontSize = 11.5.sp)
                                    }
                                    if (m.missingCheckoutCount > 0) {
                                        StatusPill(text = "${m.missingCheckoutCount} - Giriş yaptı, çıkış yapmadı", color = AppColors.Red)
                                        OutlinedButton(onClick = { manualFixEmp = emp }) {
                                            Text("Çıkış Ekle", fontSize = 11.sp)
                                        }
                                    } else {
                                        StatusPill(text = "Çıkışlar Tam", color = AppColors.Green)
                                    }
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    MetricBadge("Gelinen Gün", "${m.presentDaysCount} / ${m.expectedWorkDays}")
                                    MetricBadge("Ort. Giriş", MonthlyReportCalculator.formatMinutesAsTime(m.averageCheckInMinutes))
                                    MetricBadge("Geç Kalma", "${m.lateArrivalCount} (%${"%.1f".format(m.lateArrivalRatePercent)})")
                                    MetricBadge("Ort. Süre", MonthlyReportCalculator.formatDurationHoursMinutes(m.averageWorkMinutes))
                                    MetricBadge("Fazla Mesai (45+)", "${MonthlyReportCalculator.formatDecimalHours(m.weeklyOvertimeMinutes)} sa")
                                    MetricBadge("Tatil Mesaisi", "${MonthlyReportCalculator.formatDecimalHours(m.holidayWorkMinutes)} sa")
                                    MetricBadge("İzin / Rapor", "İ:${m.annualLeaveDaysUsed}g • R:${m.medicalReportDays}g")
                                    MetricBadge("Kalan Yıllık İzin", "${m.remainingAnnualLeaveDays} gün")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // 1–31 GÜN RENKLİ PUANTAJ MATRİSİ GÖRÜNÜMÜ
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
                        .padding(12.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DailyMatrixCode.entries.forEach { code ->
                            StatusPill(text = "${code.code}: ${code.label}", color = matrixCodeColor(code))
                        }
                    }

                    val hScroll = rememberScrollState()
                    val daysInMonth = yearMonth.lengthOfMonth()

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(hScroll),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Başlık Satırı
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Personel",
                                color = AppColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.width(170.dp)
                            )
                            for (d in 1..daysInMonth) {
                                Text(
                                    text = d.toString(),
                                    color = AppColors.TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(30.dp)
                                )
                            }
                        }

                        matrixRows.forEach { (emp, codes) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${emp.fullName} (${emp.tcLast4})",
                                    color = AppColors.TextPrimary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(170.dp)
                                )
                                codes.forEach { code ->
                                    val cColor = matrixCodeColor(code)
                                    Box(
                                        modifier = Modifier
                                            .width(28.dp)
                                            .padding(horizontal = 1.dp)
                                            .background(cColor.copy(alpha = 0.24f), RoundedCornerShape(4.dp))
                                            .border(1.dp, cColor, RoundedCornerShape(4.dp))
                                            .padding(vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = code.code,
                                            color = cColor,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    manualFixEmp?.let { emp ->
        var fixDate by remember { mutableStateOf(LocalDate.now().toString()) }
        var fixTime by remember { mutableStateOf("17:00") }
        var fixNote by remember { mutableStateOf("Aylık rapordan manuel çıkış") }

        AlertDialog(
            onDismissRequest = { manualFixEmp = null },
            title = { Text("Eksik Çıkış Tamamla: ${emp.fullName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = fixDate, onValueChange = { fixDate = it }, label = { Text("Tarih (YYYY-AA-GG)") }, singleLine = true, colors = appFieldColors())
                    SmartTimeInputField("Çıkış Saati", fixTime, { fixTime = it })
                    OutlinedTextField(value = fixNote, onValueChange = { fixNote = it }, label = { Text("Açıklama") }, singleLine = true, colors = appFieldColors())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddManualLog(emp.id, EventType.OUT, fixDate, fixTime, fixNote)
                        manualFixEmp = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green)
                ) {
                    Text("Çıkışı Kaydet")
                }
            },
            dismissButton = {
                TextButton(onClick = { manualFixEmp = null }) { Text("İptal") }
            }
        )
    }
}

@Composable
private fun MetricBadge(label: String, value: String) {
    Column(
        modifier = Modifier
            .background(AppColors.InputSurface, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(label, color = AppColors.TextMuted, fontSize = 10.sp)
        Text(value, color = AppColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

@Composable
private fun matrixCodeColor(code: DailyMatrixCode): Color = when (code) {
    DailyMatrixCode.PRESENT -> AppColors.Green
    DailyMatrixCode.OVERTIME -> AppColors.Purple
    DailyMatrixCode.REPORT -> AppColors.Amber
    DailyMatrixCode.LEAVE -> AppColors.Blue
    DailyMatrixCode.ABSENT -> AppColors.Red
    DailyMatrixCode.HOLIDAY -> AppColors.Teal
    DailyMatrixCode.REST_DAY -> AppColors.TextMuted
    DailyMatrixCode.OFF_ASSIGNMENT -> AppColors.TextSecondary
}
