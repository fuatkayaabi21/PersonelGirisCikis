package com.personeltakip.app.domain

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import com.personeltakip.app.data.local.AppSettingDao
import com.personeltakip.app.data.local.AppSettingEntity
import com.personeltakip.app.data.local.AttendanceLogDao
import com.personeltakip.app.data.local.AttendanceLogEntity
import com.personeltakip.app.data.local.EmployeeDao
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.local.HolidayDao
import com.personeltakip.app.data.local.HolidayEntryEntity
import com.personeltakip.app.data.local.LeaveDao
import com.personeltakip.app.data.local.LeaveEntryEntity
import com.personeltakip.app.data.local.WorkScheduleDao
import com.personeltakip.app.data.local.WorkScheduleEntity
import com.personeltakip.app.data.model.AuthMethod
import com.personeltakip.app.data.model.EventType
import com.personeltakip.app.data.model.HolidaySource
import com.personeltakip.app.data.model.HolidayType
import com.personeltakip.app.data.model.LeaveType
import com.personeltakip.app.data.model.SyncStatus
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class BackupRestoreSummary(
    val employeesRestored: Int,
    val schedulesRestored: Int,
    val holidaysRestored: Int,
    val leavesRestored: Int,
    val logsRestored: Int,
    val departmentsRestored: List<String>,
    val restoredLogoPath: String? = null
)

data class CsvImportSummary(
    val importedCount: Int,
    val skippedCount: Int,
    val discoveredDepartments: List<String>
)

object BackupManager {

    private val trLocale = Locale("tr", "TR")

    private val DEVICE_ONLY_SETTING_KEYS = setOf(
        "gate_label",
        "kiosk_lock_task_enabled",
        "front_camera_proof_enabled",
        "handheld_geofence_enabled",
        "allowed_wifi_ssid",
        "geofence_lat",
        "geofence_lon",
        "geofence_radius_meters",
        "burn_in_saver_enabled",
        "auto_night_backup_enabled",
        "boot_auto_start_enabled",
        "emergency_puk_code"
    )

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
        leaves: List<LeaveEntryEntity>,
        logs: List<AttendanceLogEntity>,
        settings: List<AppSettingEntity> = emptyList(),
        institutionLogoPath: String = ""
    ): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm"))
        val outFile = File(dir, "personel_takip_yedek_$stamp.json")

        val root = JSONObject().apply {
            put("version", "0.7.0")
            put("exportedAt", stamp)
            put("institutionLogoBase64", encodeImageFileToBase64(institutionLogoPath, 240))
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
                        put("annualLeaveAllowanceDays", e.annualLeaveAllowanceDays)
                        put("customRestDay", e.customRestDay)
                        put("assignmentEndDate", e.assignmentEndDate ?: "")
                        put("updatedAtEpoch", e.updatedAtEpoch)
                        put("isDeleted", e.isDeleted)
                        put("photoBase64", encodeImageFileToBase64(e.photoPath, 200))
                    })
                }
            })
            put("schedules", JSONArray().apply {
                schedules.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("name", s.name)
                        put("workDaysMask", s.workDaysMask)
                        put("shiftStartMinutes", s.shiftStartMinutes)
                        put("shiftEndMinutes", s.shiftEndMinutes)
                        put("graceMinutes", s.graceMinutes)
                        put("breakTrackingEnabled", s.breakTrackingEnabled)
                        put("defaultBreakMinutes", s.defaultBreakMinutes)
                        put("isDefault", s.isDefault)
                        put("isFlexibleShift", s.isFlexibleShift)
                        put("targetDailyMinutes", s.targetDailyMinutes)
                        put("fixedBreakMinutes", s.fixedBreakMinutes)
                        put("autoCloseMinutes", s.autoCloseMinutes)
                        put("updatedAtEpoch", s.updatedAtEpoch)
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
                        put("halfDayEndMinutes", h.halfDayEndMinutes)
                        put("updatedAtEpoch", h.updatedAtEpoch)
                    })
                }
            })
            put("leaves", JSONArray().apply {
                leaves.forEach { lv ->
                    put(JSONObject().apply {
                        put("leaveUuid", lv.leaveUuid)
                        put("employeeId", lv.employeeId)
                        put("leaveType", lv.leaveType.name)
                        put("startDate", lv.startDate)
                        put("endDate", lv.endDate)
                        put("startMinutes", lv.startMinutes)
                        put("endMinutes", lv.endMinutes)
                        put("note", lv.note)
                        put("createdByRole", lv.createdByRole)
                        put("updatedAtEpoch", lv.updatedAtEpoch)
                    })
                }
            })
            put("logs", JSONArray().apply {
                logs.forEach { lg ->
                    put(JSONObject().apply {
                        put("logUuid", lg.logUuid)
                        put("employeeId", lg.employeeId)
                        put("eventType", lg.eventType.name)
                        put("timestampEpoch", lg.timestampEpoch)
                        put("authMethod", lg.authMethod.name)
                        put("isManualOverride", lg.isManualOverride)
                        put("notes", lg.notes ?: "")
                        put("gateLabel", lg.gateLabel)
                        put("isAutoClosed", lg.isAutoClosed)
                    })
                }
            })
            put("sharedSettings", JSONObject().apply {
                settings.filter { it.key !in DEVICE_ONLY_SETTING_KEYS }.forEach { s ->
                    put(s.key, s.value)
                }
            })
        }

        outFile.writeText(root.toString(2), Charsets.UTF_8)
        return outFile
    }

    /**
     * Gece otomatik yerel yedekleme planlayıcısı için hem dahili yedek klasörüne hem de
     * Download/PersonelTakipYedek altına son 7 günü koruyarak JSON yedeği yazar.
     */
    fun saveNightlyAutoBackup(
        context: Context,
        jsonFile: File
    ): Boolean = runCatching {
        val internalBackupDir = File(context.filesDir, "nightly_backups").apply { mkdirs() }
        val todayStamp = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
        val internalTarget = File(internalBackupDir, "pdks_otomatik_yedek_$todayStamp.json")
        jsonFile.copyTo(internalTarget, overwrite = true)

        // Son 7 gün dışındaki eski dahili yedekleri temizle
        internalBackupDir.listFiles()
            ?.sortedByDescending { it.lastModified() }
            ?.drop(7)
            ?.forEach { it.delete() }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, "pdks_otomatik_yedek_$todayStamp.json")
                put(MediaStore.Downloads.MIME_TYPE, "application/json")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/PersonelTakipYedek")
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    jsonFile.inputStream().use { inp -> inp.copyTo(out) }
                }
            }
        }
        true
    }.getOrDefault(false)

    suspend fun importJsonBackup(
        context: Context,
        uri: Uri,
        existingEmployees: List<EmployeeEntity>,
        employeeDao: EmployeeDao,
        scheduleDao: WorkScheduleDao,
        holidayDao: HolidayDao,
        leaveDao: LeaveDao? = null,
        logDao: AttendanceLogDao? = null,
        settingDao: AppSettingDao? = null
    ): BackupRestoreSummary? {
        val rawText = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull()?.trim().orEmpty()

        if (rawText.isEmpty()) return null
        val root = runCatching { JSONObject(rawText) }.getOrNull() ?: return null

        val restoredLogoPath = decodeBase64ToImageFile(
            context,
            root.optString("institutionLogoBase64"),
            "restored_logo"
        )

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
        val schedIdMap = mutableMapOf<Long, Long>()
        val schedArr = root.optJSONArray("schedules")
        if (schedArr != null && schedArr.length() > 0) {
            val existingDefault = scheduleDao.getDefault()
            for (i in 0 until schedArr.length()) {
                val obj = schedArr.optJSONObject(i) ?: continue
                val oldId = obj.optLong("id", 0L)
                val mask = obj.optInt("workDaysMask", 31)
                val startMin = obj.optInt("shiftStartMinutes", 480)
                val endMin = obj.optInt("shiftEndMinutes", 1020)
                val grace = obj.optInt("graceMinutes", 10)
                val breakOn = obj.optBoolean("breakTrackingEnabled", true)
                val defBreak = obj.optInt("defaultBreakMinutes", 0)
                val isDef = obj.optBoolean("isDefault", i == 0)
                val isFlex = obj.optBoolean("isFlexibleShift", false)
                val targetDaily = obj.optInt("targetDailyMinutes", 480)
                val fixedBreak = obj.optInt("fixedBreakMinutes", 0)
                val autoClose = obj.optInt("autoCloseMinutes", 0)
                val upd = obj.optLong("updatedAtEpoch", System.currentTimeMillis())

                val assignedId = if (isDef && existingDefault != null) {
                    scheduleDao.insert(
                        existingDefault.copy(
                            name = obj.optString("name").ifBlank { existingDefault.name },
                            workDaysMask = mask,
                            shiftStartMinutes = startMin,
                            shiftEndMinutes = endMin,
                            graceMinutes = grace,
                            breakTrackingEnabled = breakOn,
                            defaultBreakMinutes = defBreak,
                            isFlexibleShift = isFlex,
                            targetDailyMinutes = targetDaily,
                            fixedBreakMinutes = fixedBreak,
                            autoCloseMinutes = autoClose,
                            updatedAtEpoch = upd
                        )
                    )
                    existingDefault.id
                } else {
                    scheduleDao.insert(
                        WorkScheduleEntity(
                            name = obj.optString("name").ifBlank { "Standart Mesai" },
                            workDaysMask = mask,
                            shiftStartMinutes = startMin,
                            shiftEndMinutes = endMin,
                            graceMinutes = grace,
                            breakTrackingEnabled = breakOn,
                            defaultBreakMinutes = defBreak,
                            isDefault = isDef,
                            isFlexibleShift = isFlex,
                            targetDailyMinutes = targetDaily,
                            fixedBreakMinutes = fixedBreak,
                            autoCloseMinutes = autoClose,
                            updatedAtEpoch = upd
                        )
                    )
                }
                if (oldId > 0L) schedIdMap[oldId] = assignedId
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
                        isSample = false,
                        halfDayEndMinutes = obj.optInt("halfDayEndMinutes", 780),
                        updatedAtEpoch = obj.optLong("updatedAtEpoch", System.currentTimeMillis())
                    )
                )
            }
            if (holList.isNotEmpty()) {
                holidayDao.insertAll(holList)
                holidaysRestored = holList.size
            }
        }

        var employeesRestored = 0
        val empIdMap = mutableMapOf<Long, Long>()
        val empArr = root.optJSONArray("employees")
        if (empArr != null) {
            val defaultShiftId = scheduleDao.getDefault()?.id ?: 1L
            val now = System.currentTimeMillis()
            val knownByKey = existingEmployees.associateBy { "${it.fullName.lowercase(trLocale)}|${it.tcLast4}" }.toMutableMap()

            for (i in 0 until empArr.length()) {
                val obj = empArr.optJSONObject(i) ?: continue
                val oldEmpId = obj.optLong("id", 0L)
                val fullName = obj.optString("fullName").trim()
                val tc4 = obj.optString("tcLast4").filter { it.isDigit() }.take(4)
                val pinHash = obj.optString("pinHash").ifBlank { PinHasher.hash(tc4.ifEmpty { "1234" }) }
                val dept = normalizeDepartmentName(obj.optString("department")).ifEmpty { "Genel" }
                if (dept.isNotEmpty() && restoredDepts.none { it.equals(dept, ignoreCase = true) }) {
                    restoredDepts.add(dept)
                }
                if (fullName.isEmpty() || tc4.length != 4) continue
                val key = "${fullName.lowercase(trLocale)}|$tc4"

                val restoredPhoto = decodeBase64ToImageFile(
                    context,
                    obj.optString("photoBase64"),
                    "emp_restored_${tc4}"
                )
                val oldShiftId = obj.optLong("shiftId", defaultShiftId)
                val mappedShiftId = schedIdMap[oldShiftId] ?: defaultShiftId
                val nfc = obj.optString("nfcTagId").trim().uppercase().takeIf { it.isNotEmpty() }
                val qr = obj.optString("qrCode").trim().takeIf { it.isNotEmpty() }
                val incomingUpdated = obj.optLong("updatedAtEpoch", now)

                val existing = knownByKey[key]
                if (existing != null) {
                    if (oldEmpId > 0L) empIdMap[oldEmpId] = existing.id
                    if (incomingUpdated > existing.updatedAtEpoch) {
                        employeeDao.update(
                            existing.copy(
                                pinHash = pinHash,
                                department = dept,
                                shiftId = mappedShiftId,
                                photoPath = restoredPhoto ?: existing.photoPath,
                                isActive = obj.optBoolean("isActive", existing.isActive),
                                annualLeaveAllowanceDays = obj.optInt("annualLeaveAllowanceDays", existing.annualLeaveAllowanceDays),
                                customRestDay = obj.optInt("customRestDay", existing.customRestDay),
                                assignmentEndDate = obj.optString("assignmentEndDate").takeIf { it.isNotBlank() },
                                updatedAtEpoch = incomingUpdated,
                                isDeleted = obj.optBoolean("isDeleted", false)
                            )
                        )
                        employeesRestored++
                    }
                    continue
                }

                val insertedId = runCatching {
                    employeeDao.insert(
                        EmployeeEntity(
                            tcLast4 = tc4,
                            pinHash = pinHash,
                            fullName = fullName,
                            department = dept,
                            shiftId = mappedShiftId,
                            photoPath = restoredPhoto,
                            nfcTagId = nfc,
                            qrCode = qr,
                            isActive = obj.optBoolean("isActive", true),
                            createdAtEpoch = now,
                            annualLeaveAllowanceDays = obj.optInt("annualLeaveAllowanceDays", 14),
                            customRestDay = obj.optInt("customRestDay", 0),
                            assignmentEndDate = obj.optString("assignmentEndDate").takeIf { it.isNotBlank() },
                            updatedAtEpoch = incomingUpdated,
                            isDeleted = obj.optBoolean("isDeleted", false)
                        )
                    )
                }.getOrNull()

                if (insertedId != null && insertedId > 0L) {
                    if (oldEmpId > 0L) empIdMap[oldEmpId] = insertedId
                    employeesRestored++
                }
            }
        }

        var leavesRestored = 0
        val leaveArr = root.optJSONArray("leaves")
        if (leaveDao != null && leaveArr != null) {
            for (i in 0 until leaveArr.length()) {
                val obj = leaveArr.optJSONObject(i) ?: continue
                val uuid = obj.optString("leaveUuid").trim()
                val oldEmpId = obj.optLong("employeeId", 0L)
                val mappedEmpId = empIdMap[oldEmpId] ?: oldEmpId
                if (uuid.isEmpty() || mappedEmpId <= 0L) continue
                val lType = runCatching { LeaveType.valueOf(obj.optString("leaveType")) }.getOrDefault(LeaveType.ANNUAL)
                leaveDao.insert(
                    LeaveEntryEntity(
                        leaveUuid = uuid,
                        employeeId = mappedEmpId,
                        leaveType = lType,
                        startDate = obj.optString("startDate"),
                        endDate = obj.optString("endDate"),
                        startMinutes = obj.optInt("startMinutes", 0),
                        endMinutes = obj.optInt("endMinutes", 0),
                        note = obj.optString("note"),
                        createdByRole = obj.optString("createdByRole").ifBlank { "HR" },
                        updatedAtEpoch = obj.optLong("updatedAtEpoch", System.currentTimeMillis())
                    )
                )
                leavesRestored++
            }
        }

        var logsRestored = 0
        val logsArr = root.optJSONArray("logs")
        if (logDao != null && logsArr != null) {
            for (i in 0 until logsArr.length()) {
                val obj = logsArr.optJSONObject(i) ?: continue
                val uuid = obj.optString("logUuid").trim()
                val oldEmpId = obj.optLong("employeeId", 0L)
                val mappedEmpId = empIdMap[oldEmpId] ?: oldEmpId
                if (uuid.isEmpty() || mappedEmpId <= 0L) continue
                val ev = runCatching { EventType.valueOf(obj.optString("eventType")) }.getOrNull() ?: continue
                val auth = runCatching { AuthMethod.valueOf(obj.optString("authMethod")) }.getOrDefault(AuthMethod.TC4_PIN)
                val rowId = logDao.insertIgnoreDuplicate(
                    AttendanceLogEntity(
                        logUuid = uuid,
                        employeeId = mappedEmpId,
                        eventType = ev,
                        timestampEpoch = obj.optLong("timestampEpoch", 0L),
                        authMethod = auth,
                        syncStatus = SyncStatus.PENDING,
                        isManualOverride = obj.optBoolean("isManualOverride", false),
                        notes = obj.optString("notes").takeIf { it.isNotBlank() },
                        gateLabel = obj.optString("gateLabel"),
                        isAutoClosed = obj.optBoolean("isAutoClosed", false)
                    )
                )
                if (rowId > 0L) logsRestored++
            }
        }

        val sharedObj = root.optJSONObject("sharedSettings")
        if (settingDao != null && sharedObj != null) {
            val keys = sharedObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (k !in DEVICE_ONLY_SETTING_KEYS) {
                    settingDao.upsert(AppSettingEntity(k, sharedObj.optString(k)))
                }
            }
        }

        return BackupRestoreSummary(
            employeesRestored = employeesRestored,
            schedulesRestored = schedulesRestored,
            holidaysRestored = holidaysRestored,
            leavesRestored = leavesRestored,
            logsRestored = logsRestored,
            departmentsRestored = restoredDepts,
            restoredLogoPath = restoredLogoPath
        )
    }

    private fun encodeImageFileToBase64(path: String?, maxDim: Int): String {
        if (path.isNullOrBlank()) return ""
        val file = File(path)
        if (!file.exists()) return ""
        return runCatching {
            val raw = BitmapFactory.decodeFile(path) ?: return ""
            val ratio = minOf(maxDim.toFloat() / raw.width.coerceAtLeast(1), maxDim.toFloat() / raw.height.coerceAtLeast(1), 1f)
            val scaled = if (ratio < 1f) {
                Bitmap.createScaledBitmap(raw, (raw.width * ratio).toInt().coerceAtLeast(1), (raw.height * ratio).toInt().coerceAtLeast(1), true)
            } else {
                raw
            }
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 70, baos)
            if (scaled !== raw) scaled.recycle()
            raw.recycle()
            Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        }.getOrDefault("")
    }

    private fun decodeBase64ToImageFile(context: Context, b64: String, prefix: String): String? {
        if (b64.isBlank()) return null
        return runCatching {
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val path = EmployeePhotoCapture.saveBitmapToInternalStorage(
                context,
                prefix,
                bmp,
                EmployeePhotoCapture.EMPLOYEE_PROFILES_DIR
            )
            bmp.recycle()
            path
        }.getOrNull()
    }

    fun exportEmployeeCsvTemplate(context: Context): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val outFile = File(dir, "personel_toplu_sablon.csv")
        val content = buildString {
            append('\uFEFF')
            appendLine("Ad Soyad;TC Son 4;PIN;Birim;NFC UID;QR Kod;Yıllık İzin Hakkı;Görev Bitiş Tarihi")
            appendLine("Ahmet Yılmaz;1234;1234;İdare;;PER-1234-10;14;")
            appendLine("Ayşe Kaya;5678;5678;Temizlik;;PER-5678-20;14;2027-06-30")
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
        val safeShiftId = if (defaultShiftId > 0L) defaultShiftId else 1L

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
            val leaveAllowance = cols.getOrNull(6)?.filter { it.isDigit() }?.toIntOrNull() ?: 14
            val endDate = cols.getOrNull(7)?.trim()?.takeIf {
                it.isNotEmpty() && runCatching { LocalDate.parse(it) }.isSuccess
            }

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
                        shiftId = safeShiftId,
                        nfcTagId = nfc,
                        qrCode = qr,
                        isActive = true,
                        createdAtEpoch = now,
                        annualLeaveAllowanceDays = leaveAllowance,
                        assignmentEndDate = endDate,
                        updatedAtEpoch = now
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
