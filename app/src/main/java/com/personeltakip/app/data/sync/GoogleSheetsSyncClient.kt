package com.personeltakip.app.data.sync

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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class SyncDiagnosticResult(
    val success: Boolean,
    val pushedCount: Int = 0,
    val pulledLogsCount: Int = 0,
    val pulledRecordsCount: Int = 0,
    val httpCode: Int = 0,
    val statusSummary: String = "Henüz senkronizasyon yapılmadı.",
    val serverTimestampEpoch: Long = 0L,
    val syncedAtFormatted: String = "-"
)

object GoogleSheetsSyncClient {

    private val trLocale = Locale("tr", "TR")

    private val DEVICE_ONLY_KEYS = setOf(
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

    suspend fun syncPendingLogs(
        webhookUrl: String,
        adminEmail: String,
        logDao: AttendanceLogDao,
        employeesById: Map<Long, EmployeeEntity>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        gateLabel: String = "",
        multiGateEnabled: Boolean = false,
        employeeDao: EmployeeDao? = null,
        scheduleDao: WorkScheduleDao? = null,
        holidayDao: HolidayDao? = null,
        leaveDao: LeaveDao? = null,
        settingDao: AppSettingDao? = null
    ): SyncDiagnosticResult = withContext(Dispatchers.IO) {
        val nowFormatted = LocalDateTime.now(zoneId).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss"))
        val cleanUrl = webhookUrl.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            return@withContext SyncDiagnosticResult(
                success = false,
                statusSummary = "Geçersiz Web App URL adresi (http/https ile başlamalı).",
                syncedAtFormatted = nowFormatted
            )
        }

        val pending = logDao.getPendingSyncLogs()
        if (pending.isEmpty() && !multiGateEnabled) {
            return@withContext SyncDiagnosticResult(
                success = true,
                pushedCount = 0,
                httpCode = 200,
                statusSummary = "Aktarılacak bekleyen kayıt yok (Güncel).",
                syncedAtFormatted = nowFormatted
            )
        }

        val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE
        val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        var totalPushed = 0
        var lastHttpCode = 200
        var serverEpoch = 0L

        // 1. Bekleyen hareketleri 50'şer kayıtlık paketlerle gönder
        val batches = if (pending.isEmpty()) emptyList() else pending.chunked(50)
        for (batch in batches) {
            val itemsArray = JSONArray()
            batch.forEach { log ->
                val emp = employeesById[log.employeeId]
                val zdt = Instant.ofEpochMilli(log.timestampEpoch).atZone(zoneId)
                itemsArray.put(JSONObject().apply {
                    put("log_uuid", log.logUuid)
                    put("employee_id", log.employeeId)
                    put("tc_last4", emp?.tcLast4 ?: "")
                    put("full_name", emp?.fullName ?: "Bilinmeyen")
                    put("department", emp?.department ?: "")
                    put("event_type", log.eventType.name)
                    put("timestamp_epoch", log.timestampEpoch)
                    put("date_str", zdt.toLocalDate().format(dateFormatter))
                    put("time_str", zdt.toLocalTime().format(timeFormatter))
                    put("auth_method", log.authMethod.name)
                    put("gate_label", log.gateLabel.ifBlank { gateLabel })
                    put("is_auto_closed", log.isAutoClosed)
                    put("admin_email", adminEmail)
                })
            }

            val payload = JSONObject().apply {
                put("action", "UPSERT_LOGS")
                put("admin_email", adminEmail)
                put("gate_label", gateLabel)
                put("logs", itemsArray)
            }.toString()

            val (code, body, err) = postJsonWithRedirects(cleanUrl, payload)
            lastHttpCode = code
            if (code !in 200..299 || body == null) {
                val detail = diagnoseHttpFailure(code, body, err)
                return@withContext SyncDiagnosticResult(
                    success = false,
                    pushedCount = totalPushed,
                    httpCode = code,
                    statusSummary = detail,
                    syncedAtFormatted = nowFormatted
                )
            }

            val json = runCatching { JSONObject(body) }.getOrNull()
            if (json?.optBoolean("ok", false) != true) {
                val detail = diagnoseHttpFailure(code, body, "JSON 'ok: true' yanıtı alınamadı.")
                return@withContext SyncDiagnosticResult(
                    success = false,
                    pushedCount = totalPushed,
                    httpCode = code,
                    statusSummary = detail,
                    syncedAtFormatted = nowFormatted
                )
            }

            serverEpoch = json.optLong("server_epoch", serverEpoch)
            batch.forEach { log ->
                logDao.update(log.copy(syncStatus = SyncStatus.SYNCED))
                totalPushed++
            }
        }

        // 2. Çoklu Kapı Çift Yönlü Eşitleme aktifse yerel kuyruk boş olsa bile merkezdeki değişiklikleri çek ve gönder
        var pulledLogs = 0
        var pulledRecords = 0
        if (multiGateEnabled && employeeDao != null && scheduleDao != null) {
            val allEmployees = employeeDao.getAllIncludingDeleted()
            val allSchedules = scheduleDao.getAllList()
            val allHolidays = holidayDao?.getAllList().orEmpty()
            val allLeaves = leaveDao?.getAllList().orEmpty()
            val sharedSettings = settingDao?.getAll()?.filter { it.key !in DEVICE_ONLY_KEYS }.orEmpty()

            val syncPayload = JSONObject().apply {
                put("action", "SYNC_MULTI_GATE")
                put("gate_label", gateLabel)
                put("admin_email", adminEmail)
                put("since_epoch", System.currentTimeMillis() - 35L * 24 * 60 * 60 * 1000)
                put("employees", JSONArray().apply {
                    allEmployees.forEach { e ->
                        put(JSONObject().apply {
                            put("full_name", e.fullName)
                            put("tc_last4", e.tcLast4)
                            put("pin_hash", e.pinHash)
                            put("department", e.department)
                            put("shift_name", allSchedules.firstOrNull { it.id == e.shiftId }?.name ?: "Standart Mesai")
                            put("nfc_tag_id", e.nfcTagId ?: "")
                            put("qr_code", e.qrCode ?: "")
                            put("is_active", e.isActive)
                            put("annual_leave_allowance", e.annualLeaveAllowanceDays)
                            put("custom_rest_day", e.customRestDay)
                            put("assignment_end_date", e.assignmentEndDate ?: "")
                            put("updated_at_epoch", e.updatedAtEpoch)
                            put("is_deleted", e.isDeleted)
                        })
                    }
                })
                put("schedules", JSONArray().apply {
                    allSchedules.forEach { s ->
                        put(JSONObject().apply {
                            put("name", s.name)
                            put("work_days_mask", s.workDaysMask)
                            put("shift_start_minutes", s.shiftStartMinutes)
                            put("shift_end_minutes", s.shiftEndMinutes)
                            put("grace_minutes", s.graceMinutes)
                            put("break_tracking_enabled", s.breakTrackingEnabled)
                            put("is_default", s.isDefault)
                            put("is_flexible_shift", s.isFlexibleShift)
                            put("target_daily_minutes", s.targetDailyMinutes)
                            put("fixed_break_minutes", s.fixedBreakMinutes)
                            put("auto_close_minutes", s.autoCloseMinutes)
                            put("updated_at_epoch", s.updatedAtEpoch)
                            put("is_deleted", s.isDeleted)
                        })
                    }
                })
                put("holidays", JSONArray().apply {
                    allHolidays.forEach { h ->
                        put(JSONObject().apply {
                            put("date", h.holidayDate)
                            put("type", h.holidayType.name)
                            put("label", h.label)
                            put("is_half_day", h.isHalfDay)
                            put("half_day_end_minutes", h.halfDayEndMinutes)
                            put("updated_at_epoch", h.updatedAtEpoch)
                        })
                    }
                })
                put("leaves", JSONArray().apply {
                    val empMap = allEmployees.associateBy { it.id }
                    allLeaves.forEach { lv ->
                        val emp = empMap[lv.employeeId] ?: return@forEach
                        put(JSONObject().apply {
                            put("leave_uuid", lv.leaveUuid)
                            put("full_name", emp.fullName)
                            put("tc_last4", emp.tcLast4)
                            put("leave_type", lv.leaveType.name)
                            put("start_date", lv.startDate)
                            put("end_date", lv.endDate)
                            put("start_minutes", lv.startMinutes)
                            put("end_minutes", lv.endMinutes)
                            put("note", lv.note)
                            put("updated_at_epoch", lv.updatedAtEpoch)
                            put("is_deleted", lv.isDeleted)
                        })
                    }
                })
                put("shared_settings", JSONObject().apply {
                    sharedSettings.forEach { put(it.key, it.value) }
                })
            }.toString()

            val (code, body, err) = postJsonWithRedirects(cleanUrl, syncPayload)
            lastHttpCode = code
            if (code in 200..299 && body != null) {
                val json = runCatching { JSONObject(body) }.getOrNull()
                if (json?.optBoolean("ok", false) == true) {
                    serverEpoch = json.optLong("server_epoch", serverEpoch)
                    val mergeStats = applyRemoteState(
                        json = json,
                        employeeDao = employeeDao,
                        scheduleDao = scheduleDao,
                        holidayDao = holidayDao,
                        leaveDao = leaveDao,
                        logDao = logDao,
                        settingDao = settingDao
                    )
                    pulledLogs = mergeStats.first
                    pulledRecords = mergeStats.second
                } else {
                    val detail = diagnoseHttpFailure(code, body, err)
                    return@withContext SyncDiagnosticResult(
                        success = false,
                        pushedCount = totalPushed,
                        httpCode = code,
                        statusSummary = "Çoklu kapı eşitleme yanıtı geçersiz: $detail",
                        syncedAtFormatted = nowFormatted
                    )
                }
            } else {
                val detail = diagnoseHttpFailure(code, body, err)
                return@withContext SyncDiagnosticResult(
                    success = false,
                    pushedCount = totalPushed,
                    httpCode = code,
                    statusSummary = "Çoklu kapı bağlantısı başarısız: $detail",
                    syncedAtFormatted = nowFormatted
                )
            }
        }

        val summary = buildString {
            append("HTTP $lastHttpCode • Başarılı")
            if (totalPushed > 0) append(" ($totalPushed kayıt gönderildi)")
            if (pulledLogs > 0 || pulledRecords > 0) {
                append(" • Merkezden $pulledLogs hareket, $pulledRecords kart/ayar alındı")
            }
            if (totalPushed == 0 && pulledLogs == 0 && pulledRecords == 0) {
                append(" • Tüm kapılar güncel")
            }
        }

        SyncDiagnosticResult(
            success = true,
            pushedCount = totalPushed,
            pulledLogsCount = pulledLogs,
            pulledRecordsCount = pulledRecords,
            httpCode = lastHttpCode,
            statusSummary = summary,
            serverTimestampEpoch = serverEpoch,
            syncedAtFormatted = nowFormatted
        )
    }

    private suspend fun applyRemoteState(
        json: JSONObject,
        employeeDao: EmployeeDao,
        scheduleDao: WorkScheduleDao,
        holidayDao: HolidayDao?,
        leaveDao: LeaveDao?,
        logDao: AttendanceLogDao,
        settingDao: AppSettingDao?
    ): Pair<Int, Int> {
        var pulledRecords = 0
        var pulledLogs = 0

        // Vardiyalar
        val schedArr = json.optJSONArray("schedules")
        if (schedArr != null) {
            val existingScheds = scheduleDao.getAllList().associateBy { it.name.lowercase(trLocale) }
            for (i in 0 until schedArr.length()) {
                val o = schedArr.optJSONObject(i) ?: continue
                val name = o.optString("name").trim()
                if (name.isEmpty()) continue
                val upd = o.optLong("updated_at_epoch", 0L)
                val existing = existingScheds[name.lowercase(trLocale)]
                if (existing == null) {
                    scheduleDao.insert(
                        WorkScheduleEntity(
                            name = name,
                            workDaysMask = o.optInt("work_days_mask", 31),
                            shiftStartMinutes = o.optInt("shift_start_minutes", 480),
                            shiftEndMinutes = o.optInt("shift_end_minutes", 1020),
                            graceMinutes = o.optInt("grace_minutes", 10),
                            breakTrackingEnabled = o.optBoolean("break_tracking_enabled", true),
                            isDefault = false,
                            isFlexibleShift = o.optBoolean("is_flexible_shift", false),
                            targetDailyMinutes = o.optInt("target_daily_minutes", 480),
                            fixedBreakMinutes = o.optInt("fixed_break_minutes", 0),
                            autoCloseMinutes = o.optInt("auto_close_minutes", 0),
                            updatedAtEpoch = upd,
                            isDeleted = o.optBoolean("is_deleted", false)
                        )
                    )
                    pulledRecords++
                } else if (upd > existing.updatedAtEpoch) {
                    scheduleDao.update(
                        existing.copy(
                            workDaysMask = o.optInt("work_days_mask", existing.workDaysMask),
                            shiftStartMinutes = o.optInt("shift_start_minutes", existing.shiftStartMinutes),
                            shiftEndMinutes = o.optInt("shift_end_minutes", existing.shiftEndMinutes),
                            graceMinutes = o.optInt("grace_minutes", existing.graceMinutes),
                            breakTrackingEnabled = o.optBoolean("break_tracking_enabled", existing.breakTrackingEnabled),
                            isFlexibleShift = o.optBoolean("is_flexible_shift", existing.isFlexibleShift),
                            targetDailyMinutes = o.optInt("target_daily_minutes", existing.targetDailyMinutes),
                            fixedBreakMinutes = o.optInt("fixed_break_minutes", existing.fixedBreakMinutes),
                            autoCloseMinutes = o.optInt("auto_close_minutes", existing.autoCloseMinutes),
                            updatedAtEpoch = upd,
                            isDeleted = if (existing.isDefault) false else o.optBoolean("is_deleted", existing.isDeleted)
                        )
                    )
                    pulledRecords++
                }
            }
        }

        val allSchedules = scheduleDao.getAllList()
        val defaultShiftId = allSchedules.firstOrNull { it.isDefault }?.id ?: 1L
        val schedByName = allSchedules.associateBy { it.name.lowercase(trLocale) }

        // Personeller
        val empArr = json.optJSONArray("employees")
        if (empArr != null) {
            val existingEmps = employeeDao.getAllIncludingDeleted()
                .associateBy { "${it.fullName.lowercase(trLocale)}|${it.tcLast4}" }
            for (i in 0 until empArr.length()) {
                val o = empArr.optJSONObject(i) ?: continue
                val name = o.optString("full_name").trim()
                val tc4 = o.optString("tc_last4").filter { it.isDigit() }.take(4)
                if (name.isEmpty() || tc4.length != 4) continue
                val upd = o.optLong("updated_at_epoch", 0L)
                val shiftName = o.optString("shift_name").lowercase(trLocale)
                val resolvedShiftId = schedByName[shiftName]?.id ?: defaultShiftId
                val key = "${name.lowercase(trLocale)}|$tc4"
                val existing = existingEmps[key]
                val nfc = o.optString("nfc_tag_id").trim().uppercase().takeIf { it.isNotEmpty() }
                val qr = o.optString("qr_code").trim().takeIf { it.isNotEmpty() }

                if (existing == null) {
                    runCatching {
                        employeeDao.insert(
                            EmployeeEntity(
                                tcLast4 = tc4,
                                pinHash = o.optString("pin_hash").ifBlank { "" },
                                fullName = name,
                                department = o.optString("department").ifBlank { "Genel" },
                                shiftId = resolvedShiftId,
                                nfcTagId = nfc,
                                qrCode = qr,
                                isActive = o.optBoolean("is_active", true),
                                createdAtEpoch = System.currentTimeMillis(),
                                annualLeaveAllowanceDays = o.optInt("annual_leave_allowance", 14),
                                customRestDay = o.optInt("custom_rest_day", 0),
                                assignmentEndDate = o.optString("assignment_end_date").takeIf { it.isNotBlank() },
                                updatedAtEpoch = upd,
                                isDeleted = o.optBoolean("is_deleted", false)
                            )
                        )
                    }.onSuccess { pulledRecords++ }
                } else if (upd > existing.updatedAtEpoch) {
                    runCatching {
                        employeeDao.update(
                            existing.copy(
                                pinHash = o.optString("pin_hash").ifBlank { existing.pinHash },
                                department = o.optString("department").ifBlank { existing.department },
                                shiftId = resolvedShiftId,
                                nfcTagId = nfc,
                                qrCode = qr,
                                isActive = o.optBoolean("is_active", existing.isActive),
                                annualLeaveAllowanceDays = o.optInt("annual_leave_allowance", existing.annualLeaveAllowanceDays),
                                customRestDay = o.optInt("custom_rest_day", existing.customRestDay),
                                assignmentEndDate = o.optString("assignment_end_date").takeIf { it.isNotBlank() },
                                updatedAtEpoch = upd,
                                isDeleted = o.optBoolean("is_deleted", existing.isDeleted)
                            )
                        )
                    }.onSuccess { pulledRecords++ }
                }
            }
        }

        // Tatiller
        val holArr = json.optJSONArray("holidays")
        if (holidayDao != null && holArr != null) {
            val hols = mutableListOf<HolidayEntryEntity>()
            for (i in 0 until holArr.length()) {
                val o = holArr.optJSONObject(i) ?: continue
                val d = o.optString("date").trim()
                if (runCatching { LocalDate.parse(d) }.isFailure) continue
                val t = runCatching { HolidayType.valueOf(o.optString("type")) }.getOrDefault(HolidayType.OFFICIAL)
                hols.add(
                    HolidayEntryEntity(
                        holidayDate = d,
                        holidayType = t,
                        label = o.optString("label").ifBlank { "Tatil" },
                        isHalfDay = o.optBoolean("is_half_day", false),
                        source = HolidaySource.MANUAL_BULK,
                        isSample = false,
                        halfDayEndMinutes = o.optInt("half_day_end_minutes", 780),
                        updatedAtEpoch = o.optLong("updated_at_epoch", System.currentTimeMillis())
                    )
                )
            }
            if (hols.isNotEmpty()) {
                holidayDao.insertIgnoreAll(hols)
            }
        }

        // İzinler
        val refreshedEmps = employeeDao.getAllList()
            .associateBy { "${it.fullName.lowercase(trLocale)}|${it.tcLast4}" }
        val leaveArr = json.optJSONArray("leaves")
        if (leaveDao != null && leaveArr != null) {
            for (i in 0 until leaveArr.length()) {
                val o = leaveArr.optJSONObject(i) ?: continue
                val uuid = o.optString("leave_uuid").trim()
                val key = "${o.optString("full_name").trim().lowercase(trLocale)}|${o.optString("tc_last4").trim()}"
                val emp = refreshedEmps[key] ?: continue
                if (uuid.isEmpty()) continue
                val upd = o.optLong("updated_at_epoch", 0L)
                val existing = leaveDao.findByUuid(uuid)
                if (existing == null || upd > existing.updatedAtEpoch) {
                    val lType = runCatching { LeaveType.valueOf(o.optString("leave_type")) }.getOrDefault(LeaveType.ANNUAL)
                    leaveDao.insert(
                        LeaveEntryEntity(
                            id = existing?.id ?: 0L,
                            leaveUuid = uuid,
                            employeeId = emp.id,
                            leaveType = lType,
                            startDate = o.optString("start_date"),
                            endDate = o.optString("end_date"),
                            startMinutes = o.optInt("start_minutes", 0),
                            endMinutes = o.optInt("end_minutes", 0),
                            note = o.optString("note"),
                            updatedAtEpoch = upd,
                            isDeleted = o.optBoolean("is_deleted", false)
                        )
                    )
                    pulledRecords++
                }
            }
        }

        // Diğer kapılardan gelen giriş-çıkış hareketleri (doğrudan SYNCED olarak kaydedilir)
        val logsArr = json.optJSONArray("logs")
        if (logsArr != null) {
            for (i in 0 until logsArr.length()) {
                val o = logsArr.optJSONObject(i) ?: continue
                val uuid = o.optString("log_uuid").trim()
                if (uuid.isEmpty()) continue
                val key = "${o.optString("full_name").trim().lowercase(trLocale)}|${o.optString("tc_last4").trim()}"
                val emp = refreshedEmps[key] ?: continue
                val ev = runCatching { EventType.valueOf(o.optString("event_type")) }.getOrNull() ?: continue
                val auth = runCatching { AuthMethod.valueOf(o.optString("auth_method")) }.getOrDefault(AuthMethod.TC4_PIN)
                val epoch = o.optLong("timestamp_epoch", 0L)
                if (epoch <= 0L) continue

                val rowId = logDao.insertIgnoreDuplicate(
                    AttendanceLogEntity(
                        logUuid = uuid,
                        employeeId = emp.id,
                        eventType = ev,
                        timestampEpoch = epoch,
                        authMethod = auth,
                        syncStatus = SyncStatus.SYNCED,
                        gateLabel = o.optString("gate_label"),
                        isAutoClosed = o.optBoolean("is_auto_closed", false)
                    )
                )
                if (rowId > 0L) pulledLogs++
            }
        }

        // Paylaşılan kurumsal ayarlar
        val sharedObj = json.optJSONObject("shared_settings")
        if (settingDao != null && sharedObj != null) {
            val keys = sharedObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (k !in DEVICE_ONLY_KEYS) {
                    settingDao.upsert(AppSettingEntity(k, sharedObj.optString(k)))
                }
            }
        }

        return pulledLogs to pulledRecords
    }

    private fun postJsonWithRedirects(
        startUrl: String,
        payload: String
    ): Triple<Int, String?, String?> {
        var currentUrl = startUrl
        var method = "POST"
        var hops = 0

        while (hops < 5) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(currentUrl).openConnection() as? HttpURLConnection)
                    ?: return Triple(0, null, "Bağlantı açılamadı.")
                conn.requestMethod = method
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 9_000
                conn.readTimeout = 12_000

                if (method == "POST") {
                    conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    conn.doOutput = true
                    conn.outputStream.use { os ->
                        os.write(payload.toByteArray(Charsets.UTF_8))
                    }
                }

                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location").orEmpty()
                    if (loc.isBlank()) return Triple(code, null, "Boş yönlendirme (HTTP $code)")
                    currentUrl = loc
                    if (code in 301..303) method = "GET"
                    hops++
                    continue
                }

                val body = if (code in 200..299) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else {
                    conn.errorStream?.bufferedReader()?.use { it.readText() }
                }
                return Triple(code, body, null)
            } catch (ex: Exception) {
                return Triple(0, null, ex.message ?: "Ağ bağlantı hatası")
            } finally {
                conn?.disconnect()
            }
        }
        return Triple(310, null, "Çok fazla yönlendirme (HTTP 310)")
    }

    private fun diagnoseHttpFailure(code: Int, body: String?, err: String?): String {
        val raw = (body ?: err).orEmpty()
        return when {
            code == 0 -> "Ağ hatası: ${err ?: "İnternet veya sunucu erişimi yok"}"
            code in listOf(401, 403) -> "HTTP $code Yetki Hatası: Apps Script erişimini 'Herkes' olarak yayınlayın."
            raw.contains("accounts.google.com", ignoreCase = true) || raw.contains("<html", ignoreCase = true) ->
                "HTTP $code HTML/Oturum Yanıtı: Apps Script dağıtımında 'Erişimi olanlar: Herkes' seçilmemiş."
            code >= 500 -> "HTTP $code Sunucu/Betik Hatası: Apps Script yürütme günlüğünü kontrol edin."
            else -> "HTTP $code Yanıt Hatası: ${raw.take(90).ifBlank { "Beklenen JSON alınamadı" }}"
        }
    }
}
