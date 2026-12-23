package com.example.data

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import java.io.File
import java.io.FileOutputStream

data class PrintableTransactionDoc(
    val title: String,
    val docNumber: String,
    val dateLabel: String,
    val partyLabel: String,
    val partyName: String,
    val metaLine: String,
    val status: String,
    val items: List<String>,
    val installments: List<InstallmentPaymentEntity> = emptyList(),
    val total: Long,
    val discount: Long = 0L,
    val tax: Long = 0L,
    val paidAmount: Long = total,
    val remainingAmount: Long = 0L,
    val notes: String = "",
    val storeName: String = "BackOffice Toko",
    val storeMeta: String = "",
    val assignedBuyer: String = "",
    val isPurchasePlan: Boolean = false
)

/**
 * Generator PDF A4 resmi per dokumen transaksi (Rencana PO, GRN, Penjualan, Retur, Giro)
 * serta ekspor CSV transaksi terpilih (UTF-8 BOM).
 */
object TransactionExporter {
    private const val A4_W = 595
    private const val A4_H = 842

    private fun exportDir(context: Context): File =
        File(context.cacheDir, "reports").apply { if (!exists()) mkdirs() }

    /**
     * Menyusun file PDF A4 rapi tanpa memicu dialog cetak langsung agar bisa ditinjau
     * di halaman DocumentPdfPreviewScreen (dengan zoom, share, dan print).
     */
    fun generateDocumentPdfFile(context: Context, docData: PrintableTransactionDoc): File {
        val safeId = docData.docNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(exportDir(context), "Dokumen_$safeId.pdf")
        val doc = PdfDocument()

        val paintHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F6CBD") }
        val paintHeaderBadge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0A4C86") }
        val paintWhiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val paintWhiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DCEEFF")
            textSize = 9f
        }
        val paintStore = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val paintTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val paintTableHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#374151")
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val paintBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 9.5f
        }
        val paintMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 8.5f
        }
        val paintAccent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F6CBD")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val paintLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D1D5DB")
            strokeWidth = 0.8f
        }
        val paintBoxBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") }
        val paintZebra = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F3F4F6") }
        val paintTableHeadBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EBF3FC") }
        val paintBoxStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E5E7EB")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }

        val margin = 36f
        val contentW = A4_W - margin * 2f
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(A4_W, A4_H, pageNum).create())
        var canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        fun drawFooter() {
            canvas.drawLine(margin, A4_H - 40f, A4_W - margin, A4_H - 40f, paintLine)
            canvas.drawText(
                "${docData.storeName} • ${docData.docNumber}",
                margin,
                A4_H - 25f,
                paintMuted
            )
            val pgLabel = "Halaman $pageNum"
            canvas.drawText(pgLabel, A4_W - margin - paintMuted.measureText(pgLabel), A4_H - 25f, paintMuted)
        }

        fun startNextPage(): Float {
            drawFooter()
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(A4_W, A4_H, pageNum).create())
            canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            canvas.drawText("${docData.title} • ${docData.docNumber} (Lanjutan)", margin, margin + 10f, paintTitle)
            canvas.drawLine(margin, margin + 18f, A4_W - margin, margin + 18f, paintLine)
            return margin + 32f
        }

        var y = margin

        // Identitas Toko di atas
        canvas.drawText(docData.storeName.ifBlank { "BackOffice Toko" }, margin, y + 12f, paintStore)
        if (docData.storeMeta.isNotBlank()) {
            canvas.drawText(docData.storeMeta.take(90), margin, y + 25f, paintMuted)
            y += 34f
        } else {
            y += 22f
        }

        // Banner Judul Dokumen
        val bannerRect = RectF(margin, y, A4_W - margin, y + 54f)
        canvas.drawRoundRect(bannerRect, 6f, 6f, paintHeader)
        canvas.drawText(docData.title, margin + 14f, y + 23f, paintWhiteBold)
        canvas.drawText(
            "No: ${docData.docNumber}  •  Tanggal: ${docData.dateLabel}",
            margin + 14f,
            y + 41f,
            paintWhiteSub
        )
        val statusText = docData.status.take(24)
        val stW = paintWhiteSub.measureText(statusText) + 18f
        canvas.drawRoundRect(
            RectF(A4_W - margin - stW - 12f, y + 15f, A4_W - margin - 12f, y + 38f),
            10f,
            10f,
            paintHeaderBadge
        )
        canvas.drawText(statusText, A4_W - margin - stW - 3f, y + 30f, paintWhiteSub)
        y += 66f

        // Kartu Informasi Dokumen & Petugas Belanja (jika PO)
        val hasBuyer = docData.assignedBuyer.isNotBlank()
        val hasNotes = docData.notes.isNotBlank()
        val infoHeight = 46f + (if (hasBuyer) 16f else 0f) + (if (hasNotes) 16f else 0f)
        val infoRect = RectF(margin, y, A4_W - margin, y + infoHeight)
        canvas.drawRoundRect(infoRect, 5f, 5f, paintBoxBg)
        canvas.drawRoundRect(infoRect, 5f, 5f, paintBoxStroke)

        var iy = y + 18f
        canvas.drawText("${docData.partyLabel}: ${docData.partyName}", margin + 12f, iy, paintTitle)
        if (docData.isPurchasePlan) {
            val budgetLabel = "Anggaran: ${FormatUtils.formatRupiah(docData.total)}"
            canvas.drawText(budgetLabel, A4_W - margin - 12f - paintAccent.measureText(budgetLabel), iy, paintAccent)
        }
        iy += 16f
        canvas.drawText(docData.metaLine.take(92), margin + 12f, iy, paintBody)
        if (hasBuyer) {
            iy += 16f
            canvas.drawText("Petugas Belanja / Karyawan: ${docData.assignedBuyer}", margin + 12f, iy, paintTitle)
        }
        if (hasNotes) {
            iy += 16f
            canvas.drawText("Catatan: ${docData.notes.take(92)}", margin + 12f, iy, paintMuted)
        }
        y += infoHeight + 16f

        // Tabel Rincian Item
        canvas.drawText(
            if (docData.isPurchasePlan) "DAFTAR BELANJA (PURCHASE ORDER)" else "RINCIAN ITEM TRANSAKSI",
            margin,
            y,
            paintTitle
        )
        y += 8f

        val colNoX = margin + 8f
        val colItemX = margin + 36f
        val colQtyRightX = A4_W - margin - 12f

        fun drawTableHeader() {
            canvas.drawRect(RectF(margin, y, A4_W - margin, y + 22f), paintTableHeadBg)
            canvas.drawText("No", colNoX, y + 14.5f, paintTableHeader)
            canvas.drawText("Nama Barang / Keterangan", colItemX, y + 14.5f, paintTableHeader)
            val qLabel = if (docData.isPurchasePlan) "Qty Pesan" else "Qty"
            canvas.drawText(qLabel, colQtyRightX - paintTableHeader.measureText(qLabel), y + 14.5f, paintTableHeader)
            y += 22f
            canvas.drawLine(margin, y, A4_W - margin, y, paintLine)
        }

        drawTableHeader()

        if (docData.items.isEmpty()) {
            y += 18f
            canvas.drawText("Tidak ada rincian item baris.", colItemX, y, paintMuted)
            y += 14f
        } else {
            docData.items.forEachIndexed { idx, rawLine ->
                if (y > A4_H - 130f) {
                    y = startNextPage()
                    drawTableHeader()
                }
                val parsed = BackOfficeRepository.parseQtyAndName(rawLine)
                val itemName = parsed?.second ?: rawLine
                val qtyStr = parsed?.first?.let { "$it unit" } ?: "1"

                val rowH = 20f
                if (idx % 2 == 1) {
                    canvas.drawRect(RectF(margin, y, A4_W - margin, y + rowH), paintZebra)
                }
                canvas.drawText("${idx + 1}", colNoX, y + 13.5f, paintBody)
                canvas.drawText(itemName.take(64), colItemX, y + 13.5f, paintBody)
                canvas.drawText(qtyStr, colQtyRightX - paintTitle.measureText(qtyStr), y + 13.5f, paintTitle)
                y += rowH
            }
        }

        canvas.drawLine(margin, y, A4_W - margin, y, paintLine)
        y += 16f

        if (y > A4_H - 190f) {
            y = startNextPage()
        }

        // Ringkasan Nilai Finansial
        val summaryX = margin + contentW * 0.48f
        fun drawSummaryRow(label: String, value: String, bold: Boolean = false, accent: Boolean = false) {
            val p = when {
                accent -> paintAccent
                bold -> paintTitle
                else -> paintBody
            }
            canvas.drawText(label, summaryX, y, p)
            canvas.drawText(value, A4_W - margin - p.measureText(value), y, p)
            y += 17f
        }

        if (docData.discount > 0L) drawSummaryRow("Potongan / Diskon", "- ${FormatUtils.formatRupiah(docData.discount)}")
        if (docData.tax > 0L) drawSummaryRow("Pajak (PPN)", FormatUtils.formatRupiah(docData.tax))
        drawSummaryRow(
            if (docData.isPurchasePlan) "Total Anggaran PO" else "Total Transaksi",
            FormatUtils.formatRupiah(docData.total),
            bold = true,
            accent = true
        )
        if (!docData.isPurchasePlan && (docData.paidAmount != docData.total || docData.remainingAmount > 0L)) {
            drawSummaryRow("Sudah Dibayar", FormatUtils.formatRupiah(docData.paidAmount))
            drawSummaryRow("Sisa Saldo", FormatUtils.formatRupiah(docData.remainingAmount), bold = docData.remainingAmount > 0L)
        }

        // Riwayat Cicilan jika ada
        if (docData.installments.isNotEmpty()) {
            if (y > A4_H - 160f) y = startNextPage()
            y += 10f
            canvas.drawText("RIWAYAT PEMBAYARAN / CICILAN", margin, y, paintTitle)
            y += 8f
            canvas.drawLine(margin, y, A4_W - margin, y, paintLine)
            y += 16f
            docData.installments.take(12).forEach { pay ->
                if (y > A4_H - 95f) y = startNextPage()
                val left = "${pay.dateIso} • ${pay.method}${if (pay.notes.isNotBlank()) " (${pay.notes.take(40)})" else ""}"
                val right = FormatUtils.formatRupiah(pay.amount)
                canvas.drawText(left, margin + 4f, y, paintBody)
                canvas.drawText(right, A4_W - margin - paintTitle.measureText(right), y, paintTitle)
                y += 16f
            }
        }

        // Blok Tanda Tangan (khusus PO & GRN)
        if (docData.isPurchasePlan || docData.title.contains("PENERIMAAN", true) || docData.title.contains("PO", true)) {
            if (y > A4_H - 125f) y = startNextPage()
            y += 22f
            val sigW = contentW / 3f
            val labels = if (docData.isPurchasePlan) {
                listOf("Dibuat / Atasan", "Petugas Belanja", "Verifikasi / Terima")
            } else {
                listOf("Pemasok / Pengirim", "Penerima Gudang", "Mengetahui")
            }
            val subNames = if (docData.isPurchasePlan) {
                listOf("( ............................ )", docData.assignedBuyer.ifBlank { "( ............................ )" }, "( ............................ )")
            } else {
                listOf(docData.partyName.take(22), "( ............................ )", "( ............................ )")
            }
            labels.forEachIndexed { idx, lbl ->
                val cx = margin + sigW * idx + sigW / 2f
                canvas.drawText(lbl, cx - paintMuted.measureText(lbl) / 2f, y, paintMuted)
                canvas.drawLine(margin + sigW * idx + 14f, y + 48f, margin + sigW * (idx + 1) - 14f, y + 48f, paintLine)
                val sub = subNames[idx]
                canvas.drawText(sub, cx - paintBody.measureText(sub) / 2f, y + 62f, paintBody)
            }
        }

        drawFooter()
        doc.finishPage(page)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generatePurchaseOrderPdfFile(
        context: Context,
        po: PurchaseOrderEntity,
        storeName: String,
        storeMeta: String = ""
    ): File {
        val isPlan = po.status != "Diterima"
        val buyerRegex = Regex("""\[Petugas:\s*([^\]]+)\]""")
        val buyerMatch = buyerRegex.find(po.notes)
        val assignedBuyer = buyerMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val cleanNotes = po.notes.replace(buyerRegex, "").trim().trimStart('•', '-', ' ').trim()

        return generateDocumentPdfFile(
            context = context,
            docData = PrintableTransactionDoc(
                title = if (isPlan) "RENCANA PURCHASE ORDER (PO)" else "BUKTI PENERIMAAN BARANG (GRN)",
                docNumber = po.poNumber,
                dateLabel = FilterDateUtils.formatShortDate(po.dateIso),
                partyLabel = "Pemasok",
                partyName = po.supplier,
                metaLine = "Gudang: ${po.warehouse}  •  Bayar: ${po.paymentMethod}  •  ${if (isPlan) "ETA: ${po.eta}" else "Jatuh Tempo: ${FilterDateUtils.formatShortDate(po.dueDateIso)}"}",
                status = if (isPlan) "Rencana PO (${po.status})" else "${po.status} (${po.paymentStatus})",
                items = po.itemsList,
                total = po.total,
                paidAmount = po.paidAmount,
                remainingAmount = po.remainingDebt,
                notes = cleanNotes,
                storeName = storeName,
                storeMeta = storeMeta,
                assignedBuyer = assignedBuyer,
                isPurchasePlan = isPlan
            )
        )
    }

    fun generateSalePdfFile(
        context: Context,
        sale: SaleEntity,
        storeName: String,
        storeMeta: String = ""
    ): File = generateDocumentPdfFile(
        context = context,
        docData = PrintableTransactionDoc(
            title = "FAKTUR PENJUALAN",
            docNumber = sale.id,
            dateLabel = FilterDateUtils.formatShortDate(sale.dateIso),
            partyLabel = "Pelanggan",
            partyName = sale.customer,
            metaLine = "Kasir: ${sale.cashier}  •  Metode: ${sale.method}",
            status = sale.status,
            items = sale.itemsList,
            total = sale.total,
            discount = sale.discount,
            tax = sale.tax,
            paidAmount = sale.paidAmount,
            remainingAmount = sale.remainingBalance,
            notes = sale.notes,
            storeName = storeName,
            storeMeta = storeMeta
        )
    )

    fun generateReturnPdfFile(
        context: Context,
        ret: TransactionReturnEntity,
        storeName: String,
        storeMeta: String = ""
    ): File {
        val isSale = ret.returnType == "SALE"
        return generateDocumentPdfFile(
            context = context,
            docData = PrintableTransactionDoc(
                title = if (isSale) "NOTA RETUR PENJUALAN" else "NOTA RETUR PEMBELIAN",
                docNumber = ret.id,
                dateLabel = FilterDateUtils.formatShortDate(ret.dateIso),
                partyLabel = if (isSale) "Pelanggan" else "Pemasok",
                partyName = ret.partyName,
                metaLine = "Referensi Dokumen Asal: ${ret.refNumber}",
                status = ret.status,
                items = ret.itemsList,
                total = ret.total,
                paidAmount = ret.total,
                notes = ret.reason,
                storeName = storeName,
                storeMeta = storeMeta
            )
        )
    }

    fun generateGiroPdfFile(
        context: Context,
        giro: BilyetGiroEntity,
        storeName: String,
        storeMeta: String = ""
    ): File = generateDocumentPdfFile(
        context = context,
        docData = PrintableTransactionDoc(
            title = "TANDA TERIMA BILYET GIRO",
            docNumber = giro.giroNumber,
            dateLabel = FilterDateUtils.formatShortDate(giro.issueDateIso),
            partyLabel = "Pemasok",
            partyName = giro.supplier,
            metaLine = "Bank: ${giro.bankName}  •  Jatuh Tempo: ${FilterDateUtils.formatShortDate(giro.dueDateIso)}",
            status = giro.status,
            items = listOfNotNull(
                "1x Warkat Giro ${giro.giroNumber} (${giro.bankName})",
                giro.refPoNumber.takeIf { it.isNotBlank() }?.let { "1x Referensi Pembelian: $it" }
            ),
            total = giro.amount,
            paidAmount = if (giro.status == "Cair") giro.amount else 0L,
            remainingAmount = if (giro.status == "Cair") 0L else giro.amount,
            notes = giro.notes,
            storeName = storeName,
            storeMeta = storeMeta
        )
    )

    fun printOrSharePdf(context: Context, docData: PrintableTransactionDoc): File {
        val file = generateDocumentPdfFile(context, docData)
        val printed = ReportExporter.printPdf(context, file, "${docData.title} - ${docData.docNumber}")
        if (!printed) {
            ReportExporter.shareFile(context, file, "application/pdf", "Bagikan PDF ${docData.docNumber}")
        }
        return file
    }

    fun exportAndShareCsv(
        context: Context,
        fileBaseName: String,
        headers: List<String>,
        rows: List<List<String>>
    ): File {
        val file = File(exportDir(context), "$fileBaseName.csv")
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.append(headers.joinToString(",") { escapeCsv(it) }).append("\r\n")
        rows.forEach { cols ->
            sb.append(cols.joinToString(",") { escapeCsv(it) }).append("\r\n")
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        ReportExporter.shareFile(context, file, "text/csv", "Ekspor CSV $fileBaseName")
        return file
    }

    private fun escapeCsv(raw: String): String {
        val needsQuotes = raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')
        return if (needsQuotes) "\"${raw.replace("\"", "\"\"")}\"" else raw
    }
}
