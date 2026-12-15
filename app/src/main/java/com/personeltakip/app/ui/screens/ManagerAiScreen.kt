package com.personeltakip.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.model.AiAssistantMode
import com.personeltakip.app.domain.MonthlyEmployeeMetrics
import com.personeltakip.app.domain.MonthlyReportCalculator
import com.personeltakip.app.ui.components.BrandHeaderBlock
import com.personeltakip.app.ui.theme.AppColors
import com.personeltakip.app.ui.theme.appFieldColors

@Composable
fun ManagerAiScreen(
    institutionName: String,
    institutionLogoPath: String,
    periodLabel: String,
    reportRows: List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>>,
    mode: AiAssistantMode,
    assistantOutput: String,
    isLoading: Boolean,
    onSelectMode: (AiAssistantMode) -> Unit,
    onAskQuestion: (String) -> Unit,
    onExportPdf: () -> Unit,
    onSyncSheets: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var question by remember {
        mutableStateOf("Bu ayki personel devam durumunu analiz et; kronik geç kalma eğilimlerini ve eksik çıkışları özetle.")
    }

    val verticalScrollState = rememberScrollState()

    LaunchedEffect(assistantOutput) {
        if (assistantOutput.isNotBlank()) {
            verticalScrollState.animateScrollTo(verticalScrollState.maxValue)
        }
    }

    val totalMissing = remember(reportRows) { reportRows.sumOf { it.second.missingCheckoutCount } }
    val missingEmployees = remember(reportRows) {
        reportRows.filter { it.second.missingCheckoutCount > 0 }.sortedByDescending { it.second.missingCheckoutCount }
    }
    val topLate = remember(reportRows) {
        reportRows.filter { it.second.presentDaysCount > 0 }.sortedByDescending { it.second.lateArrivalRatePercent }.take(4)
    }
    val avgLate = remember(reportRows) {
        val active = reportRows.filter { it.second.presentDaysCount > 0 }
        if (active.isEmpty()) 0.0 else active.map { it.second.lateArrivalRatePercent }.average()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.Background)
    ) {
        val isCompact = maxWidth < 840.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // TOP HEADER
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
                                subtitle = "YÖNETİCİ AI ASİSTANI",
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = onBack,
                                border = BorderStroke(1.dp, AppColors.Border),
                                shape = RoundedCornerShape(8.dp)
                            ) { Text("← GERİ", color = AppColors.TextPrimary, fontSize = 11.sp) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = mode == AiAssistantMode.LOCAL_RULE_ENGINE,
                                onClick = { onSelectMode(AiAssistantMode.LOCAL_RULE_ENGINE) },
                                label = { Text("Yerel AI") }
                            )
                            FilterChip(
                                selected = mode == AiAssistantMode.EXTERNAL_LLM,
                                onClick = { onSelectMode(AiAssistantMode.EXTERNAL_LLM) },
                                label = { Text("Harici AI") }
                            )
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
                            subtitle = "YÖNETİCİ AI ASİSTANI (AKILLI DEVAM ANALİZİ)"
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = mode == AiAssistantMode.LOCAL_RULE_ENGINE,
                                onClick = { onSelectMode(AiAssistantMode.LOCAL_RULE_ENGINE) },
                                label = { Text("Yerel / Çevrimdışı AI") }
                            )
                            FilterChip(
                                selected = mode == AiAssistantMode.EXTERNAL_LLM,
                                onClick = { onSelectMode(AiAssistantMode.EXTERNAL_LLM) },
                                label = { Text("Harici Bulut AI") }
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(periodLabel, color = AppColors.Cyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            OutlinedButton(
                                onClick = onBack,
                                border = BorderStroke(1.dp, AppColors.Border),
                                shape = RoundedCornerShape(8.dp)
                            ) { Text("← GERİ DÖN", color = AppColors.TextPrimary, fontSize = 12.sp) }
                        }
                    }
                }
            }
            HorizontalDivider(color = AppColors.Border)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(verticalScrollState)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // PROMPT INPUT CARD
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
                    border = BorderStroke(1.dp, AppColors.Purple.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isCompact) {
                            OutlinedTextField(
                                value = question,
                                onValueChange = { question = it },
                                label = { Text("YÖNETİCİ SORUSU / ANALİZ TALEBİ") },
                                colors = appFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onAskQuestion(question) },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Purple),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isLoading) "ANALİZ EDİLİYOR..." else "YAPAY ZEKA ANALİZİNİ ÇALIŞTIR",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = question,
                                    onValueChange = { question = it },
                                    label = { Text("YÖNETİCİ SORUSU / ANALİZ TALEBİ") },
                                    colors = appFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { onAskQuestion(question) },
                                    enabled = !isLoading,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Purple)
                                ) {
                                    Text(
                                        text = if (isLoading) "ANALİZ EDİLİYOR..." else "YAPAY ZEKA ANALİZİNİ ÇALIŞTIR",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val presets = listOf(
                                "Eksik Çıkış Anomalileri (Kritik)",
                                "Kronik Geç Kalma Eğilimleri",
                                "Departman Yoğunluk Özeti",
                                "Vardiya & Mola Dengesi"
                            )
                            presets.forEach { preset ->
                                OutlinedButton(
                                    onClick = {
                                        question = "$preset konusunda bu ayın verilerini özetle."
                                        onAskQuestion(question)
                                    },
                                    border = BorderStroke(1.dp, AppColors.Border),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(preset, color = AppColors.TextSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                // EXECUTIVE CARDS
                if (isCompact) {
                    AiSummaryCards(periodLabel, reportRows, avgLate, totalMissing, missingEmployees, topLate, assistantOutput, isLoading)
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Card(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
                            border = BorderStroke(1.dp, AppColors.Border)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("YÖNETİCİ ÖZETİ (EXECUTIVE SUMMARY)", color = AppColors.Cyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("• İncelenen dönem: $periodLabel (${reportRows.size} personel).", color = AppColors.TextPrimary, fontSize = 12.sp)
                                Text("• Ortalama geç kalma oranı: %${"%.1f".format(avgLate)}.", color = AppColors.TextPrimary, fontSize = 12.sp)
                                Text("• Toplam eksik çıkış ('Giriş yaptı, çıkış yapmadı'): $totalMissing gün (${missingEmployees.size} personel).", color = AppColors.TextPrimary, fontSize = 12.sp)
                            }
                        }

                        Card(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
                            border = BorderStroke(1.dp, if (totalMissing > 0) AppColors.Red else AppColors.Border)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("KRİTİK ALARM: EKSİK ÇIKIŞLAR (GİRİŞ VAR, ÇIKIŞ YOK)", color = AppColors.Red, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                if (missingEmployees.isEmpty()) {
                                    Text("• Bu dönemde eksik çıkış kaydı tespit edilmedi.", color = AppColors.Green, fontSize = 12.sp)
                                } else {
                                    missingEmployees.take(4).forEach { (emp, m) ->
                                        Text(
                                            text = "• ${emp.fullName} (${emp.department}): ${m.missingCheckoutCount} gün eksik çıkış.",
                                            color = AppColors.TextPrimary,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Card(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
                            border = BorderStroke(1.dp, AppColors.Border)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("KRONİK GECİKME & VARDİYA EĞİLİMLERİ", color = AppColors.Amber, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                if (topLate.isEmpty()) {
                                    Text("• Henüz yeterli giriş verisi oluşmadı.", color = AppColors.TextSecondary, fontSize = 12.sp)
                                } else {
                                    topLate.forEach { (emp, m) ->
                                        val avgIn = MonthlyReportCalculator.formatMinutesAsTime(m.averageCheckInMinutes)
                                        Text(
                                            text = "• ${emp.fullName} (${emp.department}): %${"%.1f".format(m.lateArrivalRatePercent)} geç kalma (Ort. giriş: $avgIn).",
                                            color = AppColors.TextPrimary,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }

                        Card(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
                            border = BorderStroke(1.5.dp, if (assistantOutput.isNotBlank()) AppColors.Teal else AppColors.Teal.copy(alpha = 0.6f))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("AI AKSİYON VE TAVSİYELER", color = AppColors.Teal, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(
                                    text = if (isLoading) "Analiz hazırlanıyor, lütfen bekleyin..."
                                    else assistantOutput.ifBlank { "Analiz başlatmak için yukarıdaki 'YAPAY ZEKA ANALİZİNİ ÇALIŞTIR' butonuna dokunun." },
                                    color = AppColors.TextPrimary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            // BOTTOM ACTION BAR
            HorizontalDivider(color = AppColors.Border)
            Surface(color = AppColors.TopBar, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isCompact) {
                        Text(
                            text = "AI Analizi: ${if (mode == AiAssistantMode.LOCAL_RULE_ENGINE) "Çevrimdışı Yerel Motor" else "Harici LLM"}  •  ${reportRows.size} Personel Verisi",
                            color = AppColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onExportPdf,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.Cyan)
                        ) {
                            Text(
                                "Raporu PDF Paylaş",
                                color = if (AppColors.isLight) Color.White else Color(0xFF042F2E),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                        Button(
                            onClick = onSyncSheets,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.Green)
                        ) { Text("Sheets'e Aktar", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiSummaryCards(
    periodLabel: String,
    reportRows: List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>>,
    avgLate: Double,
    totalMissing: Int,
    missingEmployees: List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>>,
    topLate: List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>>,
    assistantOutput: String,
    isLoading: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
        border = BorderStroke(1.dp, AppColors.Border)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("YÖNETİCİ ÖZETİ", color = AppColors.Cyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("• Dönem: $periodLabel (${reportRows.size} personel)", color = AppColors.TextPrimary, fontSize = 12.sp)
            Text("• Ortalama geç kalma: %${"%.1f".format(avgLate)} • Eksik çıkış: $totalMissing gün", color = AppColors.TextPrimary, fontSize = 12.sp)
        }
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.CardSurface),
        border = BorderStroke(1.5.dp, AppColors.Teal)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("AI AKSİYON VE TAVSİYELER", color = AppColors.Teal, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(
                text = if (isLoading) "Analiz hazırlanıyor..."
                else assistantOutput.ifBlank { "Analiz başlatmak için 'YAPAY ZEKA ANALİZİNİ ÇALIŞTIR' butonuna dokunun." },
                color = AppColors.TextPrimary,
                fontSize = 12.sp
            )
        }
    }
}
