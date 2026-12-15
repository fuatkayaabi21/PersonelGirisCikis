package com.personeltakip.app.domain

import android.content.Context
import com.personeltakip.app.data.local.AttendanceLogEntity
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.local.HolidayEntryEntity
import com.personeltakip.app.data.local.WorkScheduleEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object BackupManager {

    fun exportJsonBackup(
        context: Context,
        employees: List<EmployeeEntity>,
        schedules: List<WorkScheduleEntity>,
        holidays: List<HolidayEntryEntity>,
        logs: List<AttendanceLogEntity>
    ): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm"))
        val outFile = File(dir, "personel_takip_yedek_$stamp.json")

        val root = JSONObject().apply {
            put("version", "0.5.0")
            put("exportedAt", stamp)
            put("employees", JSONArray().apply {
                employees.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("fullName", e.fullName)
                        put("tcLast4", e.tcLast4)
                        put("department", e.department)
                        put("nfcTagId", e.nfcTagId ?: "")
                        put("qrCode", e.qrCode ?: "")
                        put("isActive", e.isActive)
                    })
                }
            })
            put("schedules", JSONArray().apply {
                schedules.forEach { s ->
                    put(JSONObject().apply {
                        put("name", s.name)
                        put("workDaysMask", s.workDaysMask)
                        put("shiftStartMinutes", s.shiftStartMinutes)
                        put("shiftEndMinutes", s.shiftEndMinutes)
                        put("graceMinutes", s.graceMinutes)
                        put("breakTrackingEnabled", s.breakTrackingEnabled)
                    })
                }
            })
            put("holidays", JSONArray().apply {
                holidays.forEach { h ->
                    put(JSONObject().apply {
                        put("date", h.holidayDate)
                        put("label", h.label)
                        put("type", h.holidayType.name)
                    })
                }
            })
            put("recentLogsCount", logs.size)
        }

        outFile.writeText(root.toString(2), Charsets.UTF_8)
        return outFile
    }
}
