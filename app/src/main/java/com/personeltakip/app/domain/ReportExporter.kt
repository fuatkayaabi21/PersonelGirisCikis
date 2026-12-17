package com.personeltakip.app.domain

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.personeltakip.app.data.local.EmployeeEntity
import com.personeltakip.app.data.model.DailyMatrixCode
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter

data class LivePresenceRow(
    val employee: EmployeeEntity,
    val statusLabel: String,
    val gateLabel: String,
    val timeLabel: String
)

object ReportExporter {

    fun exportCsv(
        context: Context,
        fileNamePrefix: String,
        rows: List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>>
    ): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val outFile = File(dir, "${fileNamePrefix}.csv")
        val sb = StringBuilder()
        sb.appendLine("Ad Soyad,TC Son 4,Birim,Giriş Gün Sayısı,Geç Kalma Oranı (%),Ort. Başlama,Ort. Erken Çıkış,Ort. Çalışma Süresi,Fazla Mesai 45+ (Saat),Tatil Çalışması (Saat),İzin / Rapor Gün,Eksik Çıkış Durumu")

        rows.forEach { (emp, m) ->
            val missingLabel = if (m.missingCheckoutCount > 0) {
                "${m.missingCheckoutCount} - Giriş yaptı, çıkış yapmadı"
            } else {
                "0"
            }
            val leaveTotal = m.annualLeaveDaysUsed + m.medicalReportDays + m.otherLeaveDays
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
                    csvEscape(MonthlyReportCalculator.formatDecimalHours(m.weeklyOvertimeMinutes)),
                    csvEscape(MonthlyReportCalculator.formatDecimalHours(m.holidayWorkMinutes)),
                    leaveTotal.toString(),
                    csvEscape(missingLabel)
                ).joinToString(",")
            )
        }

        outFile.writeText(sb.toString(), Charsets.UTF_8)
        return outFile
    }

    /**
     * Türkçe Excel kurulumlarında sütunların tek hücrede birleşmemesi için UTF-8 BOM + noktalı virgül (;) kullanır.
     */
    fun exportExcelCompatibleCsv(
        context: Context,
        fileNamePrefix: String,
        rows: List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>>
    ): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val outFile = File(dir, "${fileNamePrefix}_excel.csv")
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("Ad Soyad;TC Son 4;Birim;Giriş Gün Sayısı;Geç Kalma Oranı (%);Ort. Başlama;Ort. Erken Çıkış;Ort. Çalışma Süresi;Fazla Mesai 45+ (Saat);Tatil Çalışması (Saat);Yıllık İzin;Sağlık Raporu;Eksik Çıkış Durumu")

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
                    csvEscape(MonthlyReportCalculator.formatDecimalHours(m.weeklyOvertimeMinutes)),
                    csvEscape(MonthlyReportCalculator.formatDecimalHours(m.holidayWorkMinutes)),
                    m.annualLeaveDaysUsed.toString(),
                    m.medicalReportDays.toString(),
                    csvEscape(missingLabel)
                ).joinToString(";")
            )
        }

        outFile.writeText(sb.toString(), Charsets.UTF_8)
        return outFile
    }

    /**
     * Logo, Mikro, Netsis ve Luca bordro/muhasebe yazılımlarına aktarılabilir standart Puantaj CSV çıktısı.
     */
    fun exportMuhasebePuantajCsv(
        context: Context,
        fileNamePrefix: String,
        rows: List<Pair<EmployeeEntity, MonthlyEmployeeMetrics>>
    ): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val outFile = File(dir, "${fileNamePrefix}_muhasebe_puantaj.csv")
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("Ad Soyad;TC Son 4;Birim;Çalışılan Gün;Beklenen İş Günü;Eksik Gün;Yıllık İzin Gün;Sağlık Raporu Gün;Diğer İzin Gün;Kalan Yıllık İzin;Net Çalışma (Saat);Fazla Mesai 45+ (Saat);Tatil Mesaisi (Saat);Geç Kalma Adet;Eksik Çıkış Adet")

        rows.forEach { (emp, m) ->
            sb.appendLine(
                listOf(
                    csvEscape(emp.fullName),
                    csvEscape(emp.tcLast4),
                    csvEscape(emp.department),
                    m.presentDaysCount.toString(),
                    m.expectedWorkDays.toString(),
                    m.absentDaysCount.toString(),
                    m.annualLeaveDaysUsed.toString(),
                    m.medicalReportDays.toString(),
                    m.otherLeaveDays.toString(),
                    m.remainingAnnualLeaveDays.toString(),
                    csvEscape(MonthlyReportCalculator.formatDecimalHours(m.totalNetWorkMinutes)),
                    csvEscape(MonthlyReportCalculator.formatDecimalHours(m.weeklyOvertimeMinutes)),
                    csvEscape(MonthlyReportCalculator.formatDecimalHours(m.holidayWorkMinutes)),
                    m.lateArrivalCount.toString(),
                    m.missingCheckoutCount.toString()
                ).joinToString(";")
            )
        }
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        return outFile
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
        val titlePaint = Paint().apply { textSize = 14f; isFakeBoldText = true; color = Color.BLACK }
        val namePaint = Paint().apply { textSize = 9.5f; isFakeBoldText = true; color = Color.BLACK }
        val bodyPaint = Paint().apply { textSize = 8.5f; color = Color.DKGRAY }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
        var canvas = page.canvas
        var y = 38f
        canvas.drawText(title, 28f, y, titlePaint)
        y += 24f

        rows.forEach { (emp, m) ->
            if (y > 780f) {
                document.finishPage(page)
                pageNumber++
                page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
                canvas = page.canvas
                y = 38f
            }
            val statusPart = if (m.missingCheckoutCount > 0) {
                "Eksik Çıkış: ${m.missingCheckoutCount} (Giriş yaptı, çıkış yapmadı)"
            } else {
                "Eksik Çıkış: 0"
            }
            val line1 = "${emp.fullName.take(36)} (TC Son 4: ${emp.tcLast4} | ${emp.department.take(20)})"
            val line2 = "   Ort. Giriş: ${MonthlyReportCalculator.formatMinutesAsTime(m.averageCheckInMinutes)} | Geç: ${"%.1f".format(m.lateArrivalRatePercent)}% | Ort. Mesai: ${MonthlyReportCalculator.formatDurationHoursMinutes(m.averageWorkMinutes)} | $statusPart"
            val line3 = "   Fazla Mesai (45+): ${MonthlyReportCalculator.formatDecimalHours(m.weeklyOvertimeMinutes)} sa | Tatil Mesaisi: ${MonthlyReportCalculator.formatDecimalHours(m.holidayWorkMinutes)} sa | İzin: ${m.annualLeaveDaysUsed}g, Rapor: ${m.medicalReportDays}g | Kalan İzin: ${m.remainingAnnualLeaveDays}g"

            canvas.drawText(line1, 28f, y, namePaint)
            y += 13f
            canvas.drawText(line2, 28f, y, bodyPaint)
            y += 12f
            canvas.drawText(line3, 28f, y, bodyPaint)
            y += 18f
        }

        document.finishPage(page)
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()
        return outFile
    }

    /**
     * 1–31 Gün Renkli Puantaj Matrisi Yatay A4 PDF Çıktısı
     */
    fun exportPuantajMatrixPdf(
        context: Context,
        institutionName: String,
        yearMonth: YearMonth,
        matrixRows: List<Pair<EmployeeEntity, List<DailyMatrixCode>>>
    ): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val outFile = File(dir, "puantaj_matrisi_${yearMonth}.pdf")
        val document = PdfDocument()

        val titlePaint = Paint().apply { textSize = 13f; isFakeBoldText = true; color = Color.BLACK }
        val headerPaint = Paint().apply { textSize = 7.5f; isFakeBoldText = true; color = Color.BLACK }
        val cellTextPaint = Paint().apply { textSize = 6.8f; isFakeBoldText = true; color = Color.WHITE; textAlign = Paint.Align.CENTER }
        val namePaint = Paint().apply { textSize = 8f; color = Color.BLACK }
        val boxPaint = Paint().apply { style = Paint.Style.FILL }

        val daysInMonth = yearMonth.lengthOfMonth()
        val pageWidth = 842
        val pageHeight = 595
        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas

        fun drawHeader() {
            canvas.drawText("${institutionName.uppercase()} — $yearMonth GÜNLÜK PUANTAJ MATRİSİ", 24f, 30f, titlePaint)
            canvas.drawText("G: Geldi | FM: Fazla Mesai | R: Raporlu | İ: İzinli | X: Gelmedi | T: Tatil | HT: Hafta Tatili", 24f, 44f, headerPaint)
            canvas.drawText("Personel", 24f, 64f, headerPaint)
            val startX = 165f
            val cellW = 20.5f
            for (d in 1..daysInMonth) {
                canvas.drawText(d.toString(), startX + (d - 1) * cellW + 5f, 64f, headerPaint)
            }
        }

        drawHeader()
        var y = 74f

        matrixRows.forEach { (emp, codes) ->
            if (y > pageHeight - 36f) {
                document.finishPage(page)
                pageNumber++
                page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                drawHeader()
                y = 74f
            }
            canvas.drawText("${emp.fullName.take(22)} (${emp.tcLast4})", 24f, y + 11f, namePaint)
            val startX = 165f
            val cellW = 20.5f
            codes.forEachIndexed { idx, code ->
                boxPaint.color = when (code) {
                    DailyMatrixCode.PRESENT -> Color.rgb(16, 185, 129)
                    DailyMatrixCode.OVERTIME -> Color.rgb(139, 92, 246)
                    DailyMatrixCode.REPORT -> Color.rgb(245, 158, 11)
                    DailyMatrixCode.LEAVE -> Color.rgb(59, 130, 246)
                    DailyMatrixCode.ABSENT -> Color.rgb(239, 68, 68)
                    DailyMatrixCode.HOLIDAY -> Color.rgb(20, 184, 166)
                    DailyMatrixCode.REST_DAY -> Color.rgb(100, 116, 139)
                    DailyMatrixCode.OFF_ASSIGNMENT -> Color.rgb(148, 163, 184)
                }
                val left = startX + idx * cellW
                canvas.drawRoundRect(RectF(left, y, left + cellW - 2f, y + 15f), 2f, 2f, boxPaint)
                canvas.drawText(code.code, left + (cellW - 2f) / 2f, y + 10.5f, cellTextPaint)
            }
            y += 19f
        }

        document.finishPage(page)
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()
        return outFile
    }

    /**
     * Canlı İSG Acil Durum Yoklama Listesi PDF Çıktısı
     */
    fun exportEmergencyRollCallPdf(
        context: Context,
        institutionName: String,
        insideRows: List<LivePresenceRow>,
        breakRows: List<LivePresenceRow>,
        taskOutRows: List<LivePresenceRow>
    ): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm"))
        val outFile = File(dir, "isg_acil_durum_yoklama_$stamp.pdf")
        val document = PdfDocument()

        val titlePaint = Paint().apply { textSize = 14f; isFakeBoldText = true; color = Color.BLACK }
        val sectionPaint = Paint().apply { textSize = 11f; isFakeBoldText = true; color = Color.rgb(185, 28, 28) }
        val rowPaint = Paint().apply { textSize = 9.5f; color = Color.BLACK }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
        var canvas = page.canvas
        var y = 38f

        val nowStr = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))
        canvas.drawText("${institutionName.uppercase()} — İSG ACİL DURUM YOKLAMA LİSTESİ", 28f, y, titlePaint)
        y += 16f
        canvas.drawText("Oluşturma Zamanı: $nowStr | Tesiste Toplam: ${insideRows.size + breakRows.size} | Görevli Dışarıda: ${taskOutRows.size}", 28f, y, rowPaint)
        y += 24f

        fun writeSection(heading: String, items: List<LivePresenceRow>) {
            if (y > 760f) {
                document.finishPage(page)
                pageNumber++
                page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
                canvas = page.canvas
                y = 38f
            }
            canvas.drawText("$heading (${items.size} Kişi)", 28f, y, sectionPaint)
            y += 16f
            if (items.isEmpty()) {
                canvas.drawText("   - Kayıt yok", 28f, y, rowPaint)
                y += 16f
                return
            }
            items.forEachIndexed { index, item ->
                if (y > 790f) {
                    document.finishPage(page)
                    pageNumber++
                    page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
                    canvas = page.canvas
                    y = 38f
                }
                val gateInfo = if (item.gateLabel.isNotBlank()) " | Kapı: ${item.gateLabel}" else ""
                canvas.drawText(
                    "[ ] ${index + 1}. ${item.employee.fullName} (Son 4: ${item.employee.tcLast4} | ${item.employee.department}) — ${item.timeLabel}$gateInfo",
                    32f,
                    y,
                    rowPaint
                )
                y += 15f
            }
            y += 10f
        }

        writeSection("1. TESİS İÇERİSİNDE BULUNANLAR", insideRows)
        writeSection("2. MOLADA OLAN PERSONEL", breakRows)
        writeSection("3. GÖREVLİ ÇIKIŞTA OLAN PERSONEL", taskOutRows)

        document.finishPage(page)
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()
        return outFile
    }

    /**
     * Fotoğraflı ve Taranabilir Karekodlu Toplu Personel Yaka Kartları PDF Çıktısı (A4'te 8 Kart)
     */
    fun exportEmployeeBadgesPdf(
        context: Context,
        institutionName: String,
        employees: List<EmployeeEntity>
    ): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val outFile = File(dir, "personel_qr_yaka_kartlari.pdf")
        val document = PdfDocument()

        val borderPaint = Paint().apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = Color.rgb(30, 41, 59)
        }
        val headerBgPaint = Paint().apply {
            style = Paint.Style.FILL
            color = Color.rgb(15, 23, 42)
        }
        val instPaint = Paint().apply {
            textSize = 8.5f
            isFakeBoldText = true
            color = Color.WHITE
        }
        val namePaint = Paint().apply {
            textSize = 10.5f
            isFakeBoldText = true
            color = Color.rgb(15, 23, 42)
        }
        val subPaint = Paint().apply {
            textSize = 8.5f
            color = Color.rgb(71, 85, 105)
        }
        val codePaint = Paint().apply {
            textSize = 7.5f
            color = Color.BLACK
        }

        val cardW = 255f
        val cardH = 180f
        val marginX = 32f
        val marginY = 30f
        val gapX = 20f
        val gapY = 18f

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
        var canvas = page.canvas

        employees.forEachIndexed { idx, emp ->
            val slotOnPage = idx % 8
            if (idx > 0 && slotOnPage == 0) {
                document.finishPage(page)
                pageNumber++
                page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
                canvas = page.canvas
            }

            val col = slotOnPage % 2
            val row = slotOnPage / 2
            val left = marginX + col * (cardW + gapX)
            val top = marginY + row * (cardH + gapY)

            canvas.drawRoundRect(RectF(left, top, left + cardW, top + cardH), 8f, 8f, borderPaint)
            canvas.drawRoundRect(RectF(left, top, left + cardW, top + 24f), 8f, 8f, headerBgPaint)
            canvas.drawText(institutionName.uppercase().take(30), left + 10f, top + 16f, instPaint)

            // Bellek dostu örneklenmiş personel fotoğrafı
            val photoRect = Rect(
                (left + 12f).toInt(),
                (top + 36f).toInt(),
                (left + 76f).toInt(),
                (top + 104f).toInt()
            )
            val photoBmp = loadSampledBitmap(emp.photoPath, 120, 120)
            if (photoBmp != null) {
                canvas.drawBitmap(photoBmp, null, photoRect, null)
                photoBmp.recycle()
            } else {
                canvas.drawRect(photoRect, borderPaint)
                canvas.drawText("FOTO", left + 30f, top + 74f, subPaint)
            }

            canvas.drawText(emp.fullName.take(22), left + 86f, top + 52f, namePaint)
            canvas.drawText("Birim: ${emp.department.take(20)}", left + 86f, top + 68f, subPaint)
            canvas.drawText("T.C. Son 4: ${emp.tcLast4}", left + 86f, top + 84f, subPaint)

            val qrContent = emp.qrCode?.takeIf { it.isNotBlank() } ?: "PER-${emp.tcLast4}-${emp.id}"
            val qrBmp = QrMatrixGenerator.renderBitmap(qrContent, 140)
            val qrRect = Rect(
                (left + cardW - 76f).toInt(),
                (top + 96f).toInt(),
                (left + cardW - 12f).toInt(),
                (top + 160f).toInt()
            )
            canvas.drawBitmap(qrBmp, null, qrRect, null)
            qrBmp.recycle()

            canvas.drawText("QR: ${qrContent.take(22)}", left + 12f, top + 164f, codePaint)
        }

        document.finishPage(page)
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()
        return outFile
    }

    private fun loadSampledBitmap(path: String?, reqW: Int, reqH: Int): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, opts)
            var inSampleSize = 1
            if (opts.outHeight > reqH || opts.outWidth > reqW) {
                val halfH = opts.outHeight / 2
                val halfW = opts.outWidth / 2
                while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                    inSampleSize *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
            BitmapFactory.decodeFile(path, decodeOpts)
        }.getOrNull()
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
            Intent.createChooser(shareIntent, "Dosyayı Paylaş / Aç").apply {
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
