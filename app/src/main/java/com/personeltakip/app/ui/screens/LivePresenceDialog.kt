package com.personeltakip.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personeltakip.app.data.local.AttendanceLogEntity
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.model.EventType
import com.personeltakip.app.domain.LivePresenceRow
import com.personeltakip.app.ui.components.EmployeeAvatar
import com.personeltakip.app.ui.components.StatusPill
import com.personeltakip.app.ui.theme.AppColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun LivePresenceDialog(
    employees: List<EmployeeEntity>,
    recentLogs: List<AttendanceLogEntity>,
    onExportEmergencyPdf: (inside: List<LivePresenceRow>, onBreak: List<LivePresenceRow>, taskOut: List<LivePresenceRow>) -> Unit,
    onDismiss: () -> Unit
) {
    val zoneId = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zoneId) }
    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm") }

    val (insideList, breakList, taskOutList, absentList) = remember(employees, recentLogs) {
        val activeEmps = employees.filter { it.isActive && !it.isDeleted }
        val todayLogsByEmp = recentLogs
            .filter { Instant.ofEpochMilli(it.timestampEpoch).atZone(zoneId).toLocalDate() == today }
            .sortedBy { it.timestampEpoch }
            .groupBy { it.employeeId }

        val inside = mutableListOf<LivePresenceRow>()
        val onBreak = mutableListOf<LivePresenceRow>()
        val taskOut = mutableListOf<LivePresenceRow>()
        val absent = mutableListOf<LivePresenceRow>()

        activeEmps.forEach { emp ->
            val last = todayLogsByEmp[emp.id]?.lastOrNull()
            if (last == null) {
                absent.add(LivePresenceRow(emp, "Giriş Yok", "", "-"))
            } else {
                val tStr = Instant.ofEpochMilli(last.timestampEpoch).atZone(zoneId).toLocalTime().format(timeFmt)
                when (last.eventType) {
                    EventType.IN, EventType.BREAK_END, EventType.TASK_IN ->
                        inside.add(LivePresenceRow(emp, "İçeride", last.gateLabel, tStr))
                    EventType.BREAK_START ->
                        onBreak.add(LivePresenceRow(emp, "Molada", last.gateLabel, tStr))
                    EventType.TASK_OUT ->
                        taskOut.add(LivePresenceRow(emp, "Görevli Çıkış", last.gateLabel, tStr))
                    EventType.OUT ->
                        absent.add(LivePresenceRow(emp, "Çıkış Yaptı ($tStr)", last.gateLabel, tStr))
                }
            }
        }
        listOf(inside, onBreak, taskOut, absent)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(14.dp),
            color = AppColors.CardSurface
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "CANLI 'KİM İÇERİDE?' & İSG DURUM PANOSU",
                            color = AppColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "İçeride: ${insideList.size} • Molada: ${breakList.size} • Görevde: ${taskOutList.size} • Dışarıda/Giriş Yok: ${absentList.size}",
                            color = AppColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onExportEmergencyPdf(insideList, breakList, taskOutList) },
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.Red)
                        ) {
                            Text("İSG Acil Yoklama PDF")
                        }
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.InputSurface)
                        ) {
                            Text("Kapat", color = AppColors.TextPrimary)
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PresenceGroupCard("TESİS İÇERİSİNDE (${insideList.size})", AppColors.Green, insideList)
                    PresenceGroupCard("MOLADA (${breakList.size})", AppColors.Amber, breakList)
                    PresenceGroupCard("GÖREVLİ ÇIKIŞTA (${taskOutList.size})", AppColors.Purple, taskOutList)
                    PresenceGroupCard("BUGÜN GİRİŞ YOK / ÇIKIŞ YAPTI (${absentList.size})", AppColors.TextMuted, absentList)
                }
            }
        }
    }
}

@Composable
private fun PresenceGroupCard(
    title: String,
    accent: Color,
    items: List<LivePresenceRow>
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppColors.InputSurface, RoundedCornerShape(10.dp))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(text = title, color = accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        if (items.isEmpty()) {
            Text(text = "Kayıt bulunmuyor.", color = AppColors.TextMuted, fontSize = 12.sp)
        } else {
            items.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EmployeeAvatar(fullName = row.employee.fullName, photoPath = row.employee.photoPath, size = 34.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(row.employee.fullName, color = AppColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        val gateStr = if (row.gateLabel.isNotBlank()) " • Kapı: ${row.gateLabel}" else ""
                        Text("${row.employee.department} • Son 4: ${row.employee.tcLast4}$gateStr", color = AppColors.TextSecondary, fontSize = 11.sp)
                    }
                    StatusPill(text = "${row.statusLabel} (${row.timeLabel})", color = accent)
                }
            }
        }
    }
}
