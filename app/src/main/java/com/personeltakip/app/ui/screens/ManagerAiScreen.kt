package com.personeltakip.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.model.AiAssistantMode
import com.personeltakip.app.domain.MonthlyEmployeeMetrics
import com.personeltakip.app.ui.components.BrandHeaderBlock
import com.personeltakip.app.ui.components.appFieldColors
import com.personeltakip.app.ui.theme.AppColors

@OptIn(ExperimentalLayoutApi::class)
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
    var questionText by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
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
                    subtitle = "YÖNETİCİ AI PUANTAJ VE DEVAM ANALİZ ASİSTANI ($periodLabel)",
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onExportPdf) { Text("Rapor PDF") }
                    OutlinedButton(onClick = onSyncSheets) { Text("Sheets Eşitle") }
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

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = AppColors.CardSurface,
            border = BorderStroke(1.dp, AppColors.Border)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == AiAssistantMode.LOCAL_RULE_ENGINE,
                        onClick = { onSelectMode(AiAssistantMode.LOCAL_RULE_ENGINE) },
                        label = { Text("Çevrimdışı Yerel Analiz Motoru") }
                    )
                    FilterChip(
                        selected = mode == AiAssistantMode.EXTERNAL_LLM,
                        onClick = { onSelectMode(AiAssistantMode.EXTERNAL_LLM) },
                        label = { Text("Harici Bulut AI") }
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "Bu ay en çok geç kalan personeller kimler?",
                        "Eksik çıkış ve otomatik kapatma özetini çıkar",
                        "Haftalık 45 saat fazla mesai ve izin durumunu değerlendir"
                    ).forEach { preset ->
                        OutlinedButton(onClick = {
                            questionText = preset
                            onAskQuestion(preset)
                        }) {
                            Text(preset, fontSize = 11.5.sp)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = questionText,
                        onValueChange = { questionText = it },
                        label = { Text("Analiz sorusu yazın veya doğrudan rapor özeti isteyin") },
                        singleLine = true,
                        colors = appFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onAskQuestion(questionText) },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Cyan)
                    ) {
                        Text(if (isLoading) "Analiz Ediliyor..." else "Analiz Et", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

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
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("ANALİZ SONUCU (${reportRows.size} Aktif Personel)", color = AppColors.Cyan, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                Text(
                    text = assistantOutput.ifBlank { "Yukarıdaki hazır sorulardan birini seçin veya 'Analiz Et' butonuna basın." },
                    color = AppColors.TextPrimary,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AppColors.InputSurface, RoundedCornerShape(10.dp))
                        .border(1.dp, AppColors.Border, RoundedCornerShape(10.dp))
                        .padding(14.dp)
                )
            }
        }
    }
}
