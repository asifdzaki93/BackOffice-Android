package com.example.data

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * Generator PDF nyata untuk Tes Cetak Price Tag Rak dan Label Tempel Barcode
 * berdasarkan profil dimensi (mm), kolom, gap, margin, dan elemen yang dipilih di Pengaturan.
 */
object LabelPdfExporter {
    private const val MM_TO_PT = 72f / 25.4f
    private const val A4_WIDTH_PT = 595
    private const val A4_HEIGHT_PT = 842

    private fun labelsDir(context: Context): File =
        File(context.cacheDir, "reports").apply { if (!exists()) mkdirs() }

    fun generatePriceTagTestPdf(
        context: Context,
        storeName: String,
        profile: BarcodeLabelProfile
    ): File {
        val file = File(labelsDir(context), "Tes_PriceTag_${profile.preset}.pdf")
        val doc = PdfDocument()

        val labelW = profile.labelWidthMm.coerceIn(15f, 210f) * MM_TO_PT
        val labelH = profile.labelHeightMm.coerceIn(10f, 297f) * MM_TO_PT
        val cols = profile.columns.coerceIn(1, 6)
        val gapH = profile.horizontalGapMm.coerceIn(0f, 20f) * MM_TO_PT
        val marginL = profile.pageMarginLeftMm.coerceIn(0f, 30f) * MM_TO_PT
        val marginT = profile.pageMarginTopMm.coerceIn(0f, 30f) * MM_TO_PT

        val isA4 = profile.paperMode == "a4"
        val pageW = if (isA4) A4_WIDTH_PT else (marginL * 2f + cols * labelW + (cols - 1) * gapH).roundToInt().coerceAtLeast(160)
        val rows = if (isA4) ((A4_HEIGHT_PT - marginT * 2f) / (labelH + 6f)).toInt().coerceIn(1, 8) else 2
        val pageH = if (isA4) A4_HEIGHT_PT else (marginT * 2f + rows * labelH + (rows - 1) * 8f + 12f).roundToInt().coerceAtLeast(120)

        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val effectiveStore = storeName.ifBlank { "TOKO SENTOSA MAKMUR" }
        val sampleItems = listOf(
            SampleLabelItem("BRG-0001", "8992761136024", "Kopi Kapal Api Special 165g", "PCS", "R-A01", "Rp 18.500", "Rp 21.000", "Grosir ≥6: Rp 17.500"),
            SampleLabelItem("BRG-0002", "8998866200578", "Minyak Goreng Bimoli 2L", "PCH", "R-B02", "Rp 36.000", "Rp 39.500", "Grosir ≥3: Rp 34.800"),
            SampleLabelItem("BRG-0003", "8996001301210", "Indomie Goreng Original", "BKS", "R-C03", "Rp 3.500", "Rp 4.000", "Grosir ≥40: Rp 3.150")
        )

        var idx = 0
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val x = marginL + c * (labelW + gapH)
                val y = marginT + r * (labelH + 6f)
                if (x + labelW <= pageW + 2f && y + labelH <= pageH + 2f) {
                    drawPriceTagCell(
                        canvas = canvas,
                        rect = RectF(x, y, x + labelW, y + labelH),
                        storeName = effectiveStore,
                        profile = profile,
                        sample = sampleItems[idx % sampleItems.size]
                    )
                    idx++
                }
            }
        }

        doc.finishPage(page)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generateBarcodeLabelTestPdf(
        context: Context,
        profile: BarcodeLabelProfile
    ): File {
        val file = File(labelsDir(context), "Tes_LabelBarcode_${profile.preset}.pdf")
        val doc = PdfDocument()

        val labelW = profile.labelWidthMm.coerceIn(15f, 210f) * MM_TO_PT
        val labelH = profile.labelHeightMm.coerceIn(10f, 297f) * MM_TO_PT
        val cols = profile.columns.coerceIn(1, 6)
        val gapH = profile.horizontalGapMm.coerceIn(0f, 20f) * MM_TO_PT
        val marginL = profile.pageMarginLeftMm.coerceIn(0f, 30f) * MM_TO_PT
        val marginT = profile.pageMarginTopMm.coerceIn(0f, 30f) * MM_TO_PT

        val isA4 = profile.paperMode == "a4"
        val pageW = if (isA4) A4_WIDTH_PT else (marginL * 2f + cols * labelW + (cols - 1) * gapH).roundToInt().coerceAtLeast(160)
        val rows = if (isA4) 6 else 3
        val pageH = if (isA4) A4_HEIGHT_PT else (marginT * 2f + rows * labelH + (rows - 1) * 6f + 10f).roundToInt().coerceAtLeast(110)

        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val sample = SampleLabelItem("BRG-0001", "8992761136024", "Kopi Kapal Api 165g", "PCS", "R-A01", "Rp 18.500", "Rp 21.000", "Rp 17.500")
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val x = marginL + c * (labelW + gapH)
                val y = marginT + r * (labelH + 6f)
                if (x + labelW <= pageW + 2f && y + labelH <= pageH + 2f) {
                    drawBarcodeLabelCell(
                        canvas = canvas,
                        rect = RectF(x, y, x + labelW, y + labelH),
                        profile = profile,
                        sample = sample
                    )
                }
            }
        }

        doc.finishPage(page)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    private fun drawPriceTagCell(
        canvas: Canvas,
        rect: RectF,
        storeName: String,
        profile: BarcodeLabelProfile,
        sample: SampleLabelItem
    ) {
        val isPromo = profile.template == "pricetag_promo"
        val isCompact = profile.template == "pricetag_compact"

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isPromo) Color.parseColor("#C42B1C") else Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = if (isPromo) 1.4f else 0.8f
        }
        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isPromo) Color.parseColor("#C42B1C") else Color.parseColor("#0F6CBD")
        }
        val whiteText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (rect.height() * 0.11f).coerceIn(6f, 9f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = (rect.height() * (if (isCompact) 0.12f else 0.135f)).coerceIn(6.5f, 10f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pricePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isPromo) Color.parseColor("#C42B1C") else Color.parseColor("#0F6CBD")
            textSize = (rect.height() * (if (isCompact) 0.22f else 0.25f)).coerceIn(10f, 18f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4B5563")
            textSize = (rect.height() * 0.10f).coerceIn(5.5f, 8f)
        }

        canvas.drawRect(rect, borderPaint)
        var y = rect.top + 2f

        if (profile.showStoreName) {
            val barH = (rect.height() * 0.20f).coerceIn(11f, 18f)
            canvas.drawRect(rect.left, rect.top, rect.right, rect.top + barH, headerBg)
            val headerTitle = if (isPromo) "PROMO • $storeName" else storeName
            canvas.drawText(headerTitle.take(26), rect.left + 4f, rect.top + barH - 3.5f, whiteText)
            y = rect.top + barH + 9f
        } else {
            y += 9f
        }

        canvas.drawText(sample.name.take(28), rect.left + 4f, y, namePaint)
        y += pricePaint.textSize + 2f

        if (isPromo) {
            val strikePaint = Paint(metaPaint).apply { isStrikeThruText = true }
            canvas.drawText(sample.normalPrice, rect.left + 4f, y - pricePaint.textSize * 0.6f, strikePaint)
        }
        canvas.drawText("${sample.price} /${sample.unit}", rect.left + 4f, y, pricePaint)
        y += 9f

        if (profile.showWholesalePrice && !isCompact) {
            canvas.drawText(sample.wholesale, rect.left + 4f, y, metaPaint)
            y += 8f
        }

        val footerParts = buildList {
            if (profile.showPlu) add("PLU ${sample.plu}")
            if (profile.showRackCode) add("Rak ${sample.rack}")
        }
        if (footerParts.isNotEmpty()) {
            canvas.drawText(footerParts.joinToString(" • "), rect.left + 4f, rect.bottom - 4f, metaPaint)
        }
    }

    private fun drawBarcodeLabelCell(
        canvas: Canvas,
        rect: RectF,
        profile: BarcodeLabelProfile,
        sample: SampleLabelItem
    ) {
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = (rect.height() * 0.16f).coerceIn(4.8f, 8.5f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#374151")
            textSize = (rect.height() * 0.14f).coerceIn(4.5f, 7.5f)
        }
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }

        canvas.drawRect(rect, borderPaint)
        var y = rect.top + textPaint.textSize + 2f

        val topText = when (profile.labelTopInfo) {
            "alias" -> "KOPI KAPAL API"
            "nama" -> sample.name
            "barcode2" -> sample.barcode
            else -> ""
        }
        if (profile.showName && topText.isNotBlank()) {
            canvas.drawText(topText.take(20), rect.left + 3f, y, textPaint)
            y += subPaint.textSize + 1.5f
        }

        val priceRow = buildString {
            if (profile.showPrice) append(sample.price)
            if (profile.showUnit) {
                if (isNotEmpty()) append(" / ")
                append(sample.unit)
            }
        }
        if (priceRow.isNotBlank()) {
            canvas.drawText(priceRow, rect.left + 3f, y, textPaint)
            y += 3f
        }

        val barBottom = if (profile.showPlu) rect.bottom - subPaint.textSize - 2f else rect.bottom - 3f
        val barHeight = (barBottom - y).coerceAtLeast(8f)
        val pattern = intArrayOf(2, 1, 1, 2, 1, 3, 1, 1, 2, 1, 2, 2, 1, 1, 3, 1, 2, 1, 1, 2)
        val totalUnits = pattern.sum() + pattern.size
        val unitW = ((rect.width() - 8f) / totalUnits).coerceAtLeast(0.7f)
        var bx = rect.left + 4f
        pattern.forEach { w ->
            canvas.drawRect(bx, y, bx + w * unitW, y + barHeight, barPaint)
            bx += (w + 1) * unitW
        }

        if (profile.showPlu) {
            val codeText = if (profile.codeSource == "plu") sample.plu else sample.barcode
            canvas.drawText(codeText, rect.left + 4f, rect.bottom - 2f, subPaint)
        }
    }

    private data class SampleLabelItem(
        val plu: String,
        val barcode: String,
        val name: String,
        val unit: String,
        val rack: String,
        val price: String,
        val normalPrice: String,
        val wholesale: String
    )
}
