package com.personeltakip.app.domain

import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.model.AiAssistantMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object ManagerAiAssistant {

    fun generateLocalSummary(
        periodLabel: String,
        rows: List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>>,
        question: String
    ): String {
        if (rows.isEmpty()) {
            return "$periodLabel dönemi için hesaplanmış personel kaydı bulunmuyor."
        }

        val totalMissingCheckouts = rows.sumOf { it.second.missingCheckoutCount }
        val topLate = rows
            .filter { it.second.presentDaysCount > 0 }
            .sortedByDescending { it.second.lateArrivalRatePercent }
            .take(3)

        val avgLatePercent = rows
            .filter { it.second.presentDaysCount > 0 }
            .map { it.second.lateArrivalRatePercent }
            .average()
            .takeIf { !it.isNaN() } ?: 0.0

        val sb = StringBuilder()
        sb.appendLine("1. Eksik Çıkış Kontrolü: Toplam $totalMissingCheckouts eksik çıkış kaydı bulunuyor. İlgili personeller için İK Portalı > Hareketler sekmesinden manuel çıkış düzeltmesi yapılmalıdır.")
        sb.appendLine("2. Geç Kalma Eğilimi: Genel ortalama geç kalma oranı ${"%.1f".format(avgLatePercent)}%. ${if (avgLatePercent > 10.0) "Sabah vardiya başlangıç toleransı gözden geçirilmelidir." else "Geç kalma oranı kontrol altında görünüyor."}")
        if (topLate.isNotEmpty()) {
            val names = topLate.joinToString(", ") { "${it.first.fullName} (%${"%.1f".format(it.second.lateArrivalRatePercent)})" }
            sb.appendLine("3. Öncelikli Takip: $names.")
        }
        sb.appendLine("4. Raporlama: Güncel aylık raporu PDF olarak paylaşabilir veya Google Sheets'e aktarabilirsiniz.")
        if (question.isNotBlank()) {
            sb.appendLine("Soru Odaklı Not: '$question' talebi $periodLabel verileri üzerinden değerlendirildi.")
        }
        return sb.toString().trim()
    }

    suspend fun askAssistant(
        mode: AiAssistantMode,
        endpointUrl: String,
        apiKey: String,
        periodLabel: String,
        rows: List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>>,
        question: String
    ): String = withContext(Dispatchers.IO) {
        val localSummary = generateLocalSummary(periodLabel, rows, question)
        val cleanUrl = endpointUrl.trim()
        if (mode == AiAssistantMode.LOCAL_RULE_ENGINE ||
            (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://"))
        ) {
            return@withContext localSummary
        }

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(cleanUrl).openConnection() as? HttpURLConnection)
                ?: return@withContext "$localSummary\n\n[Harici AI bağlantısı kurulamadı; yerel analiz gösteriliyor.]"

            val promptText = """
                Aşağıdaki aylık personel devam özetini yönetici için kısa, net ve aksiyon odaklı yorumla.
                Eksik çıkışlarda "Giriş yaptı, çıkış yapmadı" ifadesini koru.
                Soru: ${question.ifBlank { "Aylık genel durum ve dikkat edilmesi gerekenler" }}
                Özet Verisi:
                $localSummary
            """.trimIndent()

            val bodyJson = JSONObject().apply {
                put("prompt", promptText)
                put("period", periodLabel)
                put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", promptText)))
            }.toString()

            conn.requestMethod = "POST"
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            if (apiKey.isNotBlank()) {
                conn.setRequestProperty("Authorization", "Bearer $apiKey")
            }
            conn.doOutput = true
            conn.connectTimeout = 8_000
            conn.readTimeout = 10_000

            conn.outputStream.use { it.write(bodyJson.toByteArray(Charsets.UTF_8)) }

            if (conn.responseCode !in 200..299) {
                return@withContext "$localSummary\n\n[Harici AI yanıt kodu: ${conn.responseCode}; yerel analiz gösteriliyor.]"
            }

            val rawResponse = conn.inputStream.bufferedReader().use { it.readText() }
            val json = runCatching { JSONObject(rawResponse) }.getOrNull()
            val reply = json?.optString("reply")
                ?.takeIf { it.isNotBlank() }
                ?: json?.optString("text")?.takeIf { it.isNotBlank() }
                ?: rawResponse

            "$reply\n\n---\n$localSummary"
        } catch (_: Exception) {
            "$localSummary\n\n[Harici AI erişimi başarısız oldu; çevrimdışı yerel analiz sunuldu.]"
        } finally {
            conn?.disconnect()
        }
    }
}
