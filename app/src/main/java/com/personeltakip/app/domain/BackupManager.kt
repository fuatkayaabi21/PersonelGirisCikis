package com.personeltakip.app.domain

import android.content.Context
import android.net.Uri
import com.personeltakip.app.data.local.AttendanceLogEntity
import com.personeltakip.app.data.local.EmployeeDao
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.local.HolidayDao
import com.personeltakip.app.data.local.HolidayEntryEntity
import com.personeltakip.app.data.local.WorkScheduleDao
import com.personeltakip.app.data.local.WorkScheduleEntity
import com.personeltakip.app.data.model.HolidaySource
import com.personeltakip.app.data.model.HolidayType
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class BackupRestoreSummary(
    val employeesRestored: Int,
    val schedulesRestored: Int,
    val holidaysRestored: Int,
    val departmentsRestored: List<String>
)

data class CsvImportSummary(
    val importedCount: Int,
    val skippedCount: Int,
    val discoveredDepartments: List<String>
)

object BackupManager {

    private val trLocale = Locale("tr", "TR")

    fun normalizeDepartmentName(raw: String): String {
        val clean = raw.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return ""
        return clean.split(" ").joinToString(" ") { word ->
            word.lowercase(trLocale).replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(trLocale) else ch.toString()
            }
        }
    }

    fun exportJsonBackup(
        context: Context,
        departments: List<String>,
        employees: List<EmployeeEntity>,
        schedules: List<WorkScheduleEntity>,
        holidays: List<HolidayEntryEntity>,
        logs: List<AttendanceLogEntity>
    ): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm"))
        val outFile = File(dir, "personel_takip_yedek_$stamp.json")

        val root = JSONObject().apply {
            put("version", "0.6.0")
            put("exportedAt", stamp)
            put("departments", JSONArray().apply {
                departments.forEach { put(it) }
            })
            put("employees", JSONArray().apply {
                employees.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("fullName", e.fullName)
                        put("tcLast4", e.tcLast4)
                        put("pinHash", e.pinHash)
                        put("department", e.department)
                        put("shiftId", e.shiftId)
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
                        put("isDefault", s.isDefault)
                    })
                }
            })
            put("holidays", JSONArray().apply {
                holidays.forEach { h ->
                    put(JSONObject().apply {
                        put("date", h.holidayDate)
                        put("label", h.label)
                        put("type", h.holidayType.name)
                        put("isHalfDay", h.isHalfDay)
                    })
                }
            })
            put("recentLogsCount", logs.size)
        }

        outFile.writeText(root.toString(2), Charsets.UTF_8)
        return outFile
    }

    suspend fun importJsonBackup(
        context: Context,
        uri: Uri,
        existingEmployees: List<EmployeeEntity>,
        employeeDao: EmployeeDao,
        scheduleDao: WorkScheduleDao,
        holidayDao: HolidayDao
    ): BackupRestoreSummary? {
        val rawText = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull()?.trim().orEmpty()

        if (rawText.isEmpty()) return null
        val root = runCatching { JSONObject(rawText) }.getOrNull() ?: return null

        val restoredDepts = mutableListOf<String>()
        val deptArr = root.optJSONArray("departments")
        if (deptArr != null) {
            for (i in 0 until deptArr.length()) {
                val norm = normalizeDepartmentName(deptArr.optString(i))
                if (norm.isNotEmpty() && restoredDepts.none { it.equals(norm, ignoreCase = true) }) {
                    restoredDepts.add(norm)
                }
            }
        }

        var schedulesRestored = 0
        val schedArr = root.optJSONArray("schedules")
        if (schedArr != null && schedArr.length() > 0) {
            val existingDefault = scheduleDao.getDefault()
            for (i in 0 until schedArr.length()) {
                val obj = schedArr.optJSONObject(i) ?: continue
                val mask = obj.optInt("workDaysMask", 31)
                val startMin = obj.optInt("shiftStartMinutes", 480)
                val endMin = obj.optInt("shiftEndMinutes", 1020)
                val grace = obj.optInt("graceMinutes", 10)
                val breakOn = obj.optBoolean("breakTrackingEnabled", true)
                val isDef = obj.optBoolean("isDefault", i == 0)
                if (isDef && existingDefault != null) {
                    scheduleDao.insert(
                        existingDefault.copy(
                            workDaysMask = mask,
                            shiftStartMinutes = startMin,
                            shiftEndMinutes = endMin,
                            graceMinutes = grace,
                            breakTrackingEnabled = breakOn
                        )
                    )
                } else {
                    scheduleDao.insert(
                        WorkScheduleEntity(
                            name = obj.optString("name").ifBlank { "Standart Mesai" },
                            workDaysMask = mask,
                            shiftStartMinutes = startMin,
                            shiftEndMinutes = endMin,
                            graceMinutes = grace,
                            breakTrackingEnabled = breakOn,
                            isDefault = isDef
                        )
                    )
                }
                schedulesRestored++
            }
        }

        var holidaysRestored = 0
        val holArr = root.optJSONArray("holidays")
        if (holArr != null && holArr.length() > 0) {
            val holList = mutableListOf<HolidayEntryEntity>()
            for (i in 0 until holArr.length()) {
                val obj = holArr.optJSONObject(i) ?: continue
                val dateStr = obj.optString("date").trim()
                if (runCatching { LocalDate.parse(dateStr) }.isFailure) continue
                val type = runCatching { HolidayType.valueOf(obj.optString("type")) }.getOrDefault(HolidayType.OFFICIAL)
                holList.add(
                    HolidayEntryEntity(
                        holidayDate = dateStr,
                        holidayType = type,
                        label = obj.optString("label").ifBlank { "Tatil" },
                        isHalfDay = obj.optBoolean("isHalfDay", false),
                        source = HolidaySource.MANUAL_BULK,
                        isSample = false
                    )
                )
            }
            if (holList.isNotEmpty()) {
                holidayDao.insertAll(holList)
                holidaysRestored = holList.size
            }
        }

        var employeesRestored = 0
        val empArr = root.optJSONArray("employees")
        if (empArr != null) {
            val defaultShiftId = scheduleDao.getDefault()?.id ?: 1L
            val now = System.currentTimeMillis()
            val knownKeys = existingEmployees.map { "${it.fullName.lowercase(trLocale)}|${it.tcLast4}" }.toMutableSet()

            for (i in 0 until empArr.length()) {
                val obj = empArr.optJSONObject(i) ?: continue
                val fullName = obj.optString("fullName").trim()
                val tc4 = obj.optString("tcLast4").filter { it.isDigit() }.take(4)
                val pinHash = obj.optString("pinHash").ifBlank { PinHasher.hash(tc4.ifEmpty { "1234" }) }
                val dept = normalizeDepartmentName(obj.optString("department")).ifEmpty { "Genel" }
                if (dept.isNotEmpty() && restoredDepts.none { it.equals(dept, ignoreCase = true) }) {
                    restoredDepts.add(dept)
                }
                if (fullName.isEmpty() || tc4.length != 4) continue
                val key = "${fullName.lowercase(trLocale)}|$tc4"
                if (key in knownKeys) continue

                val nfc = obj.optString("nfcTagId").trim().uppercase().takeIf { it.isNotEmpty() }
                val qr = obj.optString("qrCode").trim().takeIf { it.isNotEmpty() }
                val inserted = runCatching {
                    employeeDao.insert(
                        EmployeeEntity(
                            tcLast4 = tc4,
                            pinHash = pinHash,
                            fullName = fullName,
                            department = dept,
                            shiftId = defaultShiftId,
                            nfcTagId = nfc,
                            qrCode = qr,
                            isActive = obj.optBoolean("isActive", true),
                            createdAtEpoch = now
                        )
                    )
                }.isSuccess
                if (inserted) {
                    knownKeys.add(key)
                    employeesRestored++
                }
            }
        }

        return BackupRestoreSummary(
            employeesRestored = employeesRestored,
            schedulesRestored = schedulesRestored,
            holidaysRestored = holidaysRestored,
            departmentsRestored = restoredDepts
        )
    }

    fun exportEmployeeCsvTemplate(context: Context): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val outFile = File(dir, "personel_toplu_sablon.csv")
        val content = buildString {
            append('\uFEFF')
            appendLine("Ad Soyad,TC Son 4,PIN,Birim,NFC UID,QR Kod")
            appendLine("Ahmet Yılmaz,1234,1234,İdare,,PER-1234-10")
            appendLine("Ayşe Kaya,5678,5678,Temizlik,,PER-5678-20")
        }
        outFile.writeText(content, Charsets.UTF_8)
        return outFile
    }

    suspend fun importEmployeesFromCsv(
        context: Context,
        uri: Uri,
        existingEmployees: List<EmployeeEntity>,
        defaultShiftId: Long,
        employeeDao: EmployeeDao
    ): CsvImportSummary {
        val rawText = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull().orEmpty().removePrefix("\uFEFF")

        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return CsvImportSummary(0, 0, emptyList())

        var imported = 0
        var skipped = 0
        val discoveredDepts = mutableListOf<String>()
        val knownKeys = existingEmployees.map { "${it.fullName.lowercase(trLocale)}|${it.tcLast4}" }.toMutableSet()
        val now = System.currentTimeMillis()

        lines.forEachIndexed { idx, line ->
            val delimiter = if (line.count { it == ';' } > line.count { it == ',' }) ';' else ','
            val cols = line.split(delimiter).map { it.trim().trim('"') }
            if (cols.size < 4) {
                skipped++
                return@forEachIndexed
            }
            val firstColLower = cols[0].lowercase(trLocale)
            if (idx == 0 && (firstColLower.contains("ad") || firstColLower.contains("isim") || firstColLower.contains("name"))) {
                return@forEachIndexed
            }

            val fullName = cols[0].trim()
            val tc4 = cols[1].filter { it.isDigit() }.take(4)
            val pin = cols[2].filter { it.isDigit() }.take(8)
            val dept = normalizeDepartmentName(cols[3])
            val nfc = cols.getOrNull(4)?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
            val qr = cols.getOrNull(5)?.trim()?.takeIf { it.isNotEmpty() }

            if (fullName.isEmpty() || tc4.length != 4 || pin.length < 4 || dept.isEmpty()) {
                skipped++
                return@forEachIndexed
            }

            val key = "${fullName.lowercase(trLocale)}|$tc4"
            if (key in knownKeys) {
                skipped++
                return@forEachIndexed
            }

            val inserted = runCatching {
                employeeDao.insert(
                    EmployeeEntity(
                        tcLast4 = tc4,
                        pinHash = PinHasher.hash(pin),
                        fullName = fullName,
                        department = dept,
                        shiftId = defaultShiftId,
                        nfcTagId = nfc,
                        qrCode = qr,
                        isActive = true,
                        createdAtEpoch = now
                    )
                )
            }.isSuccess

            if (inserted) {
                imported++
                knownKeys.add(key)
                if (discoveredDepts.none { it.equals(dept, ignoreCase = true) }) {
                    discoveredDepts.add(dept)
                }
            } else {
                skipped++
            }
        }

        return CsvImportSummary(
            importedCount = imported,
            skippedCount = skipped,
            discoveredDepartments = discoveredDepts
        )
    }
}
