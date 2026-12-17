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
        val totalAutoClosed = rows.sumOf { it.second.autoClosedCount }
        val totalOvertimeMins = rows.sumOf { it.second.weeklyOvertimeMinutes }
        val totalHolidayMins = rows.sumOf { it.second.holidayWorkMinutes }
        val totalLeaveDays = rows.sumOf { it.second.annualLeaveDaysUsed + it.second.medicalReportDays + it.second.otherLeaveDays }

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
        sb.appendLine("1. Eksik Çıkış & Otomatik Kapatma: Toplam $totalMissingCheckouts eksik çıkış ve $totalAutoClosed otomatik kapatılan vardiya kaydı bulunuyor.")
        sb.appendLine("2. Geç Kalma Eğilimi: Genel ortalama geç kalma oranı ${"%.1f".format(avgLatePercent)}%. ${if (avgLatePercent > 10.0) "Sabah vardiya başlangıç toleransı gözden geçirilmelidir." else "Geç kalma oranı kontrol altında görünüyor."}")
        if (topLate.isNotEmpty()) {
            val names = topLate.joinToString(", ") { "${it.first.fullName} (%${"%.1f".format(it.second.lateArrivalRatePercent)})" }
            sb.appendLine("3. Öncelikli Geç Kalma Takibi: $names.")
        }
        sb.appendLine("4. Fazla Mesai & İzin Özeti: Haftalık 45 saat aşımı toplam ${MonthlyReportCalculator.formatDecimalHours(totalOvertimeMins)} saat, tatil mesaisi ${MonthlyReportCalculator.formatDecimalHours(totalHolidayMins)} saat, izin/rapor toplamı $totalLeaveDays gündür.")
        sb.appendLine("5. Bordro & Çıktı: Muhasebe Puantaj (CSV) veya 1–31 Gün Matris PDF çıktısını Aylık Raporlar ekranından alabilirsiniz.")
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

        if (mode == AiAssistantMode.LOCAL_RULE_ENGINE) {
            return@withContext "[Yerel / Çevrimdışı AI Analizi]\n$localSummary"
        }

        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            return@withContext "[Uyarı: Harici AI Endpoint URL tanımlı değil (Sistem Ayarları'ndan ekleyin) — Yerel analiz gösteriliyor]\n\n$localSummary"
        }

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(cleanUrl).openConnection() as? HttpURLConnection)
                ?: return@withContext "[Uyarı: Harici AI bağlantısı kurulamadı — Yerel analiz gösteriliyor]\n\n$localSummary"

            val promptText = buildString {
                appendLine("Aşağıdaki aylık personel devam özetini yönetici için kısa, net ve aksiyon odaklı yorumla.")
                appendLine("Eksik çıkışlarda \"Giriş yaptı, çıkış yapmadı\" ifadesini koru.")
                appendLine("Soru: ${question.ifBlank { "Aylık genel durum ve dikkat edilmesi gerekenler" }}")
                appendLine("Özet Verisi:")
                append(localSummary)
            }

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
                return@withContext "[Uyarı: Harici AI yanıt kodu ${conn.responseCode} — Yerel analiz gösteriliyor]\n\n$localSummary"
            }

            val rawResponse = conn.inputStream.bufferedReader().use { it.readText() }
            val json = runCatching { JSONObject(rawResponse) }.getOrNull()
            val reply = json?.optString("reply")
                ?.takeIf { it.isNotBlank() }
                ?: json?.optString("text")?.takeIf { it.isNotBlank() }
                ?: rawResponse

            "[Harici Bulut AI Yanıtı]\n$reply\n\n---\n$localSummary"
        } catch (_: Exception) {
            "[Uyarı: Harici AI erişimi başarısız oldu — Çevrimdışı yerel analiz sunuldu]\n\n$localSummary"
        } finally {
            conn?.disconnect()
        }
    }
}
