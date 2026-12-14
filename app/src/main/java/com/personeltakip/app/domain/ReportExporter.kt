package com.personeltakip.app.domain

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.personeltakip.app.data.local.EmployeeEntity
import java.io.File
import java.io.FileOutputStream

object ReportExporter {

    fun exportCsv(
        context: Context,
        fileNamePrefix: String,
        rows: List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>>
    ): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val outFile = File(dir, "${fileNamePrefix}.csv")
        val sb = StringBuilder()
        sb.appendLine("Ad Soyad,TC Son 4,Birim,Giriş Gün Sayısı,Geç Kalma Oranı (%),Ort. Başlama,Ort. Erken Çıkış,Ort. Çalışma Süresi,Eksik Çıkış Durumu")

        rows.forEach { (emp, m) ->
            val missingLabel = if (m.missingCheckoutCount > 0) {
                "${m.missingCheckoutCount} - Giriş yaptı, çıkış yapmadı"
            } else {
                "0"
            }
            sb.appendLine(
                listOf(
                    csvEscape(emp.fullName),
                    csvEscape(emp.tcLast4),
                    csvEscape(emp.department),
                    m.presentDaysCount.toString(),
                    "%.1f".format(m.lateArrivalRatePercent),
                    csvEscape(MonthlyReportCalculator.formatMinutesAsTime(m.averageCheckInMinutes)),
                    csvEscape(MonthlyReportCalculator.formatMinutesAsTime(m.averageEarlyCheckOutMinutes)),
                    csvEscape(MonthlyReportCalculator.formatDurationHoursMinutes(m.averageWorkMinutes)),
                    csvEscape(missingLabel)
                ).joinToString(",")
            )
        }

        outFile.writeText(sb.toString(), Charsets.UTF_8)
        return outFile
    }

    fun exportExcelCompatibleCsv(
        context: Context,
        fileNamePrefix: String,
        rows: List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>>
    ): File {
        val csvFile = exportCsv(context, "${fileNamePrefix}_excel", rows)
        val content = csvFile.readText(Charsets.UTF_8)
        csvFile.writeText("\uFEFF$content", Charsets.UTF_8)
        return csvFile
    }

    fun exportPdf(
        context: Context,
        fileNamePrefix: String,
        title: String,
        rows: List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>>
    ): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val outFile = File(dir, "${fileNamePrefix}.pdf")

        val document = PdfDocument()
        val titlePaint = Paint().apply { textSize = 15f; isFakeBoldText = true }
        val namePaint = Paint().apply { textSize = 10f; isFakeBoldText = true }
        val bodyPaint = Paint().apply { textSize = 9.5f }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
        var canvas = page.canvas
        var y = 40f
        canvas.drawText(title, 30f, y, titlePaint)
        y += 28f

        rows.forEach { (emp, m) ->
            if (y > 780f) {
                document.finishPage(page)
                pageNumber++
                page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
                canvas = page.canvas
                y = 40f
            }
            val statusPart = if (m.missingCheckoutCount > 0) {
                "Eksik Çıkış: ${m.missingCheckoutCount} (Giriş yaptı, çıkış yapmadı)"
            } else {
                "Eksik Çıkış: 0"
            }
            val line1 = "${emp.fullName.take(36)} (TC Son 4: ${emp.tcLast4} | ${emp.department.take(20)})"
            val line2 = "   Ort. Giriş: ${MonthlyReportCalculator.formatMinutesAsTime(m.averageCheckInMinutes)} | Geç: ${"%.1f".format(m.lateArrivalRatePercent)}% | Ort. Mesai: ${MonthlyReportCalculator.formatDurationHoursMinutes(m.averageWorkMinutes)} | $statusPart"

            canvas.drawText(line1, 30f, y, namePaint)
            y += 14f
            canvas.drawText(line2, 30f, y, bodyPaint)
            y += 20f
        }

        document.finishPage(page)
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()
        return outFile
    }

    fun shareReportFile(context: Context, file: File, mimeType: String): Boolean = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(
            Intent.createChooser(shareIntent, "Raporu Paylaş").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        true
    }.getOrDefault(false)

    private fun csvEscape(raw: String): String {
        val safe = raw.replace("\"", "\"\"")
        return "\"$safe\""
    }
}
