package com.personeltakip.app.domain

import com.personeltakip.app.data.local.HolidayDao
import com.personeltakip.app.data.local.HolidayEntryEntity
import com.personeltakip.app.data.model.HolidaySource
import com.personeltakip.app.data.model.HolidayType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

object HolidaySeeder {

    suspend fun fetchFromRemoteIfAvailable(
        holidayDao: HolidayDao,
        endpointUrl: String
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanUrl = endpointUrl.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            return@withContext false
        }

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(cleanUrl).openConnection() as? HttpURLConnection) ?: return@withContext false
            connection.requestMethod = "GET"
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000

            if (connection.responseCode !in 200..299) {
                return@withContext false
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val array = JSONArray(body)
            val parsed = mutableListOf<HolidayEntryEntity>()
            val now = System.currentTimeMillis()

            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val dateStr = obj.optString("date").trim()
                val labelStr = obj.optString("label").trim()
                if (dateStr.length != 10 || labelStr.isEmpty()) continue

                val holidayType = when (obj.optString("type").uppercase()) {
                    "RELIGIOUS", "BAYRAM" -> HolidayType.RELIGIOUS
                    "ADMINISTRATIVE", "IDARI" -> HolidayType.ADMINISTRATIVE
                    else -> HolidayType.OFFICIAL
                }

                parsed.add(
                    HolidayEntryEntity(
                        holidayDate = dateStr,
                        holidayType = holidayType,
                        label = labelStr,
                        isHalfDay = obj.optBoolean("halfDay", false),
                        source = HolidaySource.ONLINE_SEED,
                        isSample = true,
                        updatedAtEpoch = now
                    )
                )
            }

            if (parsed.isEmpty()) return@withContext false

            holidayDao.insertIgnoreAll(parsed)
            true
        } catch (_: Exception) {
            false
        } finally {
            connection?.disconnect()
        }
    }
}
