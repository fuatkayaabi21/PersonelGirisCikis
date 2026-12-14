package com.personeltakip.app.data.sync

import com.personeltakip.app.data.local.AttendanceLogDao
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.model.SyncStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object GoogleSheetsSyncClient {

    suspend fun syncPendingLogs(
        webhookUrl: String,
        adminEmail: String,
        logDao: AttendanceLogDao,
        employeesById: Map<Long, EmployeeEntity>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Int = withContext(Dispatchers.IO) {
        val cleanUrl = webhookUrl.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            return@withContext 0
        }

        val pending = logDao.getPendingSyncLogs()
        if (pending.isEmpty()) return@withContext 0

        val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE
        val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        val itemsArray = JSONArray()
        pending.forEach { log ->
            val emp = employeesById[log.employeeId]
            val zdt = Instant.ofEpochMilli(log.timestampEpoch).atZone(zoneId)
            val obj = JSONObject().apply {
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
                put("admin_email", adminEmail)
            }
            itemsArray.put(obj)
        }

        val payload = JSONObject().apply {
            put("action", "UPSERT_LOGS")
            put("admin_email", adminEmail)
            put("logs", itemsArray)
        }.toString()

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(cleanUrl).openConnection() as? HttpURLConnection) ?: return@withContext 0
            conn.requestMethod = "POST"
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.instanceFollowRedirects = false
            conn.doOutput = true
            conn.connectTimeout = 8_000
            conn.readTimeout = 8_000

            conn.outputStream.use { os ->
                os.write(payload.toByteArray(Charsets.UTF_8))
            }

            var responseCode = conn.responseCode
            val responseBody = if (responseCode in 301..303) {
                val redirectUrl = conn.getHeaderField("Location").orEmpty()
                if (redirectUrl.isBlank()) return@withContext 0
                var getConn: HttpURLConnection? = null
                try {
                    getConn = URL(redirectUrl).openConnection() as? HttpURLConnection ?: return@withContext 0
                    getConn.requestMethod = "GET"
                    getConn.connectTimeout = 8_000
                    getConn.readTimeout = 8_000
                    responseCode = getConn.responseCode
                    if (responseCode !in 200..299) return@withContext 0
                    getConn.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    getConn?.disconnect()
                }
            } else {
                if (responseCode !in 200..299) return@withContext 0
                conn.inputStream.bufferedReader().use { it.readText() }
            }

            val json = runCatching { JSONObject(responseBody) }.getOrNull()
            if (json?.optBoolean("ok", false) != true) {
                return@withContext 0
            }

            var syncedCount = 0
            pending.forEach { log ->
                logDao.update(log.copy(syncStatus = SyncStatus.SYNCED))
                syncedCount++
            }
            syncedCount
        } catch (_: Exception) {
            0
        } finally {
            conn?.disconnect()
        }
    }
}
