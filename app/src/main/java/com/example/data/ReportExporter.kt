package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.ui.FilterDateUtils
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class GeneratedPdfInfo(
    val file: File,
    val fileName: String,
    val pageCount: Int,
    val fileSizeKb: Long
)

/**
 * Generator & eksportir dokumen Laporan nyata (PDF A4 Portrait via Android PdfDocument,
 * pratinjau halaman tajam via PdfRenderer, CSV UTF-8 BOM, Share Sheet via FileProvider,
 * dan cetak langsung via Android PrintManager).
 */
object ReportExporter {
    private const val A4_WIDTH = 595
    private const val A4_HEIGHT = 842
    private const val MARGIN_X = 32f
    private const val MARGIN_TOP = 32f
    private const val MARGIN_BOTTOM = 38f

    private fun reportsDir(context: Context): File {
        return File(context.cacheDir, "reports").apply { if (!exists()) mkdirs() }
    }

    private fun safeFileStamp(kind: ReportKind): String {
        val dateStamp = FilterDateUtils.REFERENCE_TODAY_ISO.replace("-", "")
        return "${kind.key.replace("-", "_")}_$dateStamp"
    }

    fun exportCsv(context: Context, snapshot: ReportSnapshot): File {
        val fileName = "Laporan_${safeFileStamp(snapshot.kind)}.csv"
        val file = File(reportsDir(context), fileName)
        val sb = StringBuilder()
        // UTF-8 BOM agar Excel / Sheets otomatis membaca karakter dengan benar
        sb.append('\uFEFF')
        sb.append(snapshot.csvHeaders.joinToString(",") { escapeCsv(it) }).append("\r\n")
        snapshot.rows.forEach { row ->
            sb.append(row.csvColumns.joinToString(",") { escapeCsv(it) }).append("\r\n")
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    fun exportAnalystTableCsv(
        context: Context,
        title: String,
        headers: List<String>,
        rows: List<List<String>>
    ): File {
        val safeTitle = title.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(28)
            .ifBlank { "analis_data" }
        val stamp = FilterDateUtils.REFERENCE_TODAY_ISO.replace("-", "")
        val file = File(reportsDir(context), "AsistenAI_${safeTitle}_$stamp.csv")
        val sb = StringBuilder()
        sb.append('\uFEFF')
        if (headers.isNotEmpty()) {
            sb.append(headers.joinToString(",") { escapeCsv(it) }).append("\r\n")
        }
        rows.forEach { cols ->
            sb.append(cols.joinToString(",") { escapeCsv(it) }).append("\r\n")
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    fun generateA4Pdf(context: Context, snapshot: ReportSnapshot): GeneratedPdfInfo {
        val fileName = "Laporan_${safeFileStamp(snapshot.kind)}.pdf"
        val file = File(reportsDir(context), fileName)

        val doc = PdfDocument()
        val contentWidth = A4_WIDTH - MARGIN_X * 2f

        val paintHeaderBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F6CBD") }
        val paintWhiteTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val paintWhiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DCEEFF")
            textSize = 9f
        }
        val paintKpiBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F5F7FA") }
        val paintBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D9DFE6")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val paintLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5A6572")
            textSize = 8f
        }
        val paintKpiVal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val paintTableHeaderBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EBF3FC") }
        val paintTableHeaderText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F6CBD")
            textSize = 8.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val paintRowAlt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FAFAFB") }
        val paintCell = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 8f
        }
        val paintFooter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 7.8f
        }

        val headers = snapshot.csvHeaders
        val colCount = headers.size.coerceAtLeast(1)
        val colWidths = computeColumnWidths(headers, contentWidth)

        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        var y = drawDocumentHeader(
            canvas, snapshot, contentWidth,
            paintHeaderBg, paintWhiteTitle, paintWhiteSub,
            paintKpiBg, paintBorder, paintLabel, paintKpiVal
        )
        y = drawTableHeader(canvas, headers, colWidths, y, contentWidth, paintTableHeaderBg, paintTableHeaderText, paintBorder)

        val rowHeight = 20f
        if (snapshot.rows.isEmpty()) {
            canvas.drawText("Tidak ada data untuk filter yang dipilih.", MARGIN_X + 6f, y + 14f, paintLabel)
            y += rowHeight
        } else {
            snapshot.rows.forEachIndexed { idx, row ->
                if (y + rowHeight > A4_HEIGHT - MARGIN_BOTTOM - 18f) {
                    drawPageFooter(canvas, snapshot.footerText, pageNumber, paintFooter, paintBorder)
                    doc.finishPage(page)
                    pageNumber++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    y = MARGIN_TOP
                    canvas.drawText("${snapshot.kind.label} (Lanjutan) · ${snapshot.periodLabel}", MARGIN_X, y + 10f, paintLabel)
                    y += 18f
                    y = drawTableHeader(canvas, headers, colWidths, y, contentWidth, paintTableHeaderBg, paintTableHeaderText, paintBorder)
                }

                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN_X, y, MARGIN_X + contentWidth, y + rowHeight, paintRowAlt)
                }
                var x = MARGIN_X
                for (c in 0 until colCount) {
                    val raw = row.csvColumns.getOrNull(c).orEmpty()
                    val clipped = ellipsize(raw, paintCell, colWidths[c] - 8f)
                    canvas.drawText(clipped, x + 4f, y + 13.5f, paintCell)
                    x += colWidths[c]
                }
                canvas.drawLine(MARGIN_X, y + rowHeight, MARGIN_X + contentWidth, y + rowHeight, paintBorder)
                y += rowHeight
            }
        }

        if (snapshot.footnote.isNotBlank() && y + 18f < A4_HEIGHT - MARGIN_BOTTOM) {
            canvas.drawText(ellipsize("Catatan: ${snapshot.footnote}", paintFooter, contentWidth), MARGIN_X, y + 14f, paintFooter)
        }
        drawPageFooter(canvas, snapshot.footerText, pageNumber, paintFooter, paintBorder)
        doc.finishPage(page)

        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()

        val sizeKb = (file.length() / 1024L).coerceAtLeast(1L)
        return GeneratedPdfInfo(file = file, fileName = fileName, pageCount = pageNumber, fileSizeKb = sizeKb)
    }

    fun renderPdfPage(file: File, pageIndex: Int, scale: Float = 2.0f): Bitmap? {
        if (!file.exists()) return null
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount == 0) return null
                    val safeIdx = pageIndex.coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(safeIdx).use { page ->
                        val w = (page.width * scale).toInt().coerceAtLeast(240)
                        val h = (page.height * scale).toInt().coerceAtLeast(320)
                        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun renderAllPdfPages(file: File, scale: Float = 2.2f, maxPages: Int = 20): List<Bitmap> {
        if (!file.exists()) return emptyList()
        val result = mutableListOf<Bitmap>()
        try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount.coerceAtMost(maxPages)
                    for (idx in 0 until count) {
                        renderer.openPage(idx).use { page ->
                            val w = (page.width * scale).toInt().coerceAtLeast(360)
                            val h = (page.height * scale).toInt().coerceAtLeast(480)
                            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            bitmap.eraseColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            result.add(bitmap)
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Kembalikan halaman yang sudah berhasil dirender
        }
        return result
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun printPdf(context: Context, file: File, jobName: String): Boolean {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onWriteCancelled()
                    } else {
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    }
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(
            jobName,
            adapter,
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .build()
        )
        return true
    }

    private fun drawDocumentHeader(
        canvas: Canvas,
        snapshot: ReportSnapshot,
        contentWidth: Float,
        paintHeaderBg: Paint,
        paintWhiteTitle: Paint,
        paintWhiteSub: Paint,
        paintKpiBg: Paint,
        paintBorder: Paint,
        paintLabel: Paint,
        paintKpiVal: Paint
    ): Float {
        var y = MARGIN_TOP
        val bannerRect = RectF(MARGIN_X, y, MARGIN_X + contentWidth, y + 52f)
        canvas.drawRoundRect(bannerRect, 6f, 6f, paintHeaderBg)
        canvas.drawText(snapshot.kind.label, MARGIN_X + 12f, y + 22f, paintWhiteTitle)
        canvas.drawText(
            "BackOffice Kasir • Periode: ${snapshot.periodLabel}",
            MARGIN_X + 12f,
            y + 39f,
            paintWhiteSub
        )
        y += 62f

        val kpis = snapshot.kpis.take(4)
        if (kpis.isNotEmpty()) {
            val gap = 6f
            val cardW = (contentWidth - gap * (kpis.size - 1)) / kpis.size
            val cardH = 44f
            kpis.forEachIndexed { idx, kpi ->
                val left = MARGIN_X + idx * (cardW + gap)
                val rect = RectF(left, y, left + cardW, y + cardH)
                canvas.drawRoundRect(rect, 5f, 5f, paintKpiBg)
                canvas.drawRoundRect(rect, 5f, 5f, paintBorder)
                canvas.drawText(ellipsize(kpi.title, paintLabel, cardW - 10f), left + 6f, y + 13f, paintLabel)
                canvas.drawText(ellipsize(kpi.value, paintKpiVal, cardW - 10f), left + 6f, y + 28f, paintKpiVal)
                canvas.drawText(ellipsize(kpi.subtitle, paintLabel, cardW - 10f), left + 6f, y + 39f, paintLabel)
            }
            y += cardH + 12f
        }
        return y
    }

    private fun drawTableHeader(
        canvas: Canvas,
        headers: List<String>,
        colWidths: FloatArray,
        yStart: Float,
        contentWidth: Float,
        paintBg: Paint,
        paintText: Paint,
        paintBorder: Paint
    ): Float {
        val headerH = 22f
        canvas.drawRect(MARGIN_X, yStart, MARGIN_X + contentWidth, yStart + headerH, paintBg)
        canvas.drawRect(MARGIN_X, yStart, MARGIN_X + contentWidth, yStart + headerH, paintBorder)
        var x = MARGIN_X
        headers.forEachIndexed { idx, title ->
            canvas.drawText(ellipsize(title, paintText, colWidths[idx] - 8f), x + 4f, yStart + 14.5f, paintText)
            x += colWidths[idx]
        }
        return yStart + headerH
    }

    private fun drawPageFooter(
        canvas: Canvas,
        footerSummary: String,
        pageNumber: Int,
        paintFooter: Paint,
        paintBorder: Paint
    ) {
        val lineY = A4_HEIGHT - MARGIN_BOTTOM
        canvas.drawLine(MARGIN_X, lineY, A4_WIDTH - MARGIN_X, lineY, paintBorder)
        canvas.drawText(ellipsize(footerSummary, paintFooter, 410f), MARGIN_X, lineY + 14f, paintFooter)
        val pageLabel = "Hal. $pageNumber · A4 Portrait"
        val tw = paintFooter.measureText(pageLabel)
        canvas.drawText(pageLabel, A4_WIDTH - MARGIN_X - tw, lineY + 14f, paintFooter)
    }

    private fun computeColumnWidths(headers: List<String>, totalWidth: Float): FloatArray {
        val weights = headers.mapIndexed { idx, h ->
            when {
                h.contains("Nama", true) || h.contains("Pelanggan", true) || h.contains("Pemasok", true) -> 2.1f
                h.contains("Laba", true) || h.contains("Modal", true) || h.contains("Omzet", true) || h.contains("Terakhir", true) -> 1.35f
                idx == 0 -> 1.15f
                else -> 1.0f
            }
        }
        val sum = weights.sum().coerceAtLeast(1f)
        return FloatArray(headers.size) { i -> totalWidth * (weights[i] / sum) }
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return if (end <= 1) text.take(1) else text.substring(0, end) + "…"
    }

    private fun escapeCsv(raw: String): String {
        val needsQuotes = raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')
        return if (needsQuotes) "\"${raw.replace("\"", "\"\"")}\"" else raw
    }
}
