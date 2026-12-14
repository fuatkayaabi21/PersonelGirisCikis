package com.personeltakip.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.domain.MonthlyEmployeeMetrics
import com.personeltakip.app.domain.MonthlyReportCalculator
import java.time.YearMonth

@Composable
fun MonthlyReportScreen(
    yearMonth: YearMonth,
    reportRows: List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onExportFormat: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Aylık Personel Raporu ($yearMonth)",
                style = MaterialTheme.typography.headlineMedium
            )
            OutlinedButton(onClick = onBack) {
                Text("Geri")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onPreviousMonth) {
                Text("Önceki Ay")
            }
            OutlinedButton(onClick = onNextMonth) {
                Text("Sonraki Ay")
            }
            Button(onClick = { onExportFormat("CSV") }) {
                Text("CSV Al")
            }
            Button(onClick = { onExportFormat("EXCEL") }) {
                Text("Excel Al")
            }
            Button(onClick = { onExportFormat("PDF") }) {
                Text("PDF Al")
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(reportRows, key = { it.first.id }) { (emp, m) ->
                val avgIn = MonthlyReportCalculator.formatMinutesAsTime(m.averageCheckInMinutes)
                val avgEarlyOut = MonthlyReportCalculator.formatMinutesAsTime(m.averageEarlyCheckOutMinutes)
                val avgWork = MonthlyReportCalculator.formatDurationHoursMinutes(m.averageWorkMinutes)
                val missingText = if (m.missingCheckoutCount > 0) {
                    "${m.missingCheckoutCount} gün — Giriş yaptı, çıkış yapmadı"
                } else {
                    "0"
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${emp.fullName} (T.C. Son 4: ${emp.tcLast4} | ${emp.department})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Ort. Başlama: $avgIn | Geç Kalma Oranı: ${"%.1f".format(m.lateArrivalRatePercent)}% | Ort. Erken Çıkış: $avgEarlyOut | Ort. Mesai: $avgWork",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Eksik Çıkış Durumu: $missingText",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}
