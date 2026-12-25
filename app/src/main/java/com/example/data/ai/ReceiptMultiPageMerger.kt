package com.example.data.ai

import com.example.data.PurchaseOrderEntity
import kotlin.math.abs

/**
 * Penggabung hasil baca Vision AI untuk struk panjang / multi-halaman (1–5 foto)
 * sekaligus deteksi tumpang tindih baris batas halaman dan deteksi faktur duplikat.
 */
object ReceiptMultiPageMerger {

    /**
     * Menggabungkan daftar hasil scan halaman secara berurutan:
     * - Header (pemasok, nomor faktur, tanggal) diprioritaskan dari halaman pertama.
     * - Footer (subtotal, diskon, pajak, total) diprioritaskan dari halaman terakhir yang memuat angka valid.
     * - Baris yang tumpang tindih antara akhir halaman N dan awal halaman N+1 otomatis digabung
     *   tanpa menggandakan qty.
     */
    fun mergePages(pages: List<ParsedReceiptResult>): ParsedReceiptResult {
        if (pages.isEmpty()) {
            return ParsedReceiptResult(
                header = ParsedReceiptHeader(),
                items = emptyList()
            )
        }
        if (pages.size == 1) return pages.first()

        val supplierName = pages.firstNotNullOfOrNull { it.header.supplierName.takeIf(String::isNotBlank) }.orEmpty()
        val matchedSupplierCode = pages.firstNotNullOfOrNull { it.header.matchedSupplierCode.takeIf(String::isNotBlank) }.orEmpty()
        val invoiceNumber = pages.firstNotNullOfOrNull { it.header.invoiceNumber.takeIf(String::isNotBlank) }.orEmpty()
        val invoiceDateIso = pages.firstNotNullOfOrNull { it.header.invoiceDateIso.takeIf(String::isNotBlank) }.orEmpty()

        val lastWithTotal = pages.lastOrNull { it.header.total != null && it.header.total > 0L }
        val subtotal = pages.lastOrNull { it.header.subtotal != null }?.header?.subtotal
        val discount = pages.lastOrNull { it.header.discount != null }?.header?.discount
        val tax = pages.lastOrNull { it.header.tax != null }?.header?.tax
        val total = lastWithTotal?.header?.total
            ?: subtotal?.let { (it - (discount ?: 0L) + (tax ?: 0L)).coerceAtLeast(0L) }

        val mergedItems = mutableListOf<ParsedReceiptItem>()
        var overlapRemovedCount = 0

        pages.forEachIndexed { pageIdx, page ->
            val taggedItems = page.items.map { item ->
                item.copy(pageIndex = if (item.pageIndex > 0) item.pageIndex else pageIdx)
            }
            if (mergedItems.isEmpty()) {
                mergedItems.addAll(taggedItems)
            } else {
                val overlap = findBoundaryOverlapLength(mergedItems, taggedItems)
                overlapRemovedCount += overlap
                mergedItems.addAll(taggedItems.drop(overlap))
            }
        }

        val warnings = mutableListOf<String>()
        pages.flatMapTo(warnings) { it.warnings }
        if (overlapRemovedCount > 0) {
            warnings += "$overlapRemovedCount baris yang terfoto ulang di batas halaman otomatis digabung."
        }
        if (pages.any { it.isTruncated }) {
            warnings += "Sebagian halaman panjang terpotong; pastikan seluruh barang sudah masuk."
        }

        val linesSum = mergedItems.sumOf { it.resolvedLineTotal ?: 0L }
        val dedupedWarnings = warnings
            .filterNot { it.startsWith("Jumlah baris (") && pages.size > 1 }
            .distinct()
            .toMutableList()
        if (total != null && linesSum > 0L) {
            val expected = (linesSum - (discount ?: 0L) + (tax ?: 0L)).coerceAtLeast(0L)
            if (abs(expected - total) > 500L) {
                dedupedWarnings += "Jumlah baris ($expected) berbeda dengan total struk terbaca ($total)."
            }
        }

        val avgConf = pages.map { it.header.confidence }.filter { it > 0.0 }.average()
            .takeIf { !it.isNaN() } ?: 0.75

        return ParsedReceiptResult(
            header = ParsedReceiptHeader(
                supplierName = supplierName,
                matchedSupplierCode = matchedSupplierCode,
                invoiceNumber = invoiceNumber,
                invoiceDateIso = invoiceDateIso,
                subtotal = subtotal,
                discount = discount,
                tax = tax,
                total = total,
                confidence = avgConf
            ),
            items = mergedItems,
            warnings = dedupedWarnings,
            isTruncated = pages.any { it.isTruncated }
        )
    }

    /**
     * Mengembalikan jumlah baris awal pada [nextPageItems] yang identik dengan baris akhir pada
     * [existingItems] (kasus foto tumpang tindih antar halaman struk panjang).
     */
    internal fun findBoundaryOverlapLength(
        existingItems: List<ParsedReceiptItem>,
        nextPageItems: List<ParsedReceiptItem>,
        maxWindow: Int = 5
    ): Int {
        val window = minOf(maxWindow, existingItems.size, nextPageItems.size)
        for (len in window downTo 1) {
            val tail = existingItems.takeLast(len)
            val head = nextPageItems.take(len)
            if (tail.indices.all { idx -> itemsLookSame(tail[idx], head[idx]) }) {
                return len
            }
        }
        return 0
    }

    internal fun itemsLookSame(a: ParsedReceiptItem, b: ParsedReceiptItem): Boolean {
        val nameA = ReceiptMasterMatcher.normalizeEntityName(a.rawName.ifBlank { a.cleanName })
        val nameB = ReceiptMasterMatcher.normalizeEntityName(b.rawName.ifBlank { b.cleanName })
        if (nameA.isBlank() || nameB.isBlank()) return false
        val sameName = nameA == nameB ||
            ReceiptMasterMatcher.normalizeItemCoreName(a.effectiveName) ==
            ReceiptMasterMatcher.normalizeItemCoreName(b.effectiveName)
        if (!sameName) return false
        val sameQty = abs(a.qty - b.qty) < 0.01
        val priceA = a.resolvedUnitPrice ?: a.resolvedLineTotal ?: -1L
        val priceB = b.resolvedUnitPrice ?: b.resolvedLineTotal ?: -1L
        val samePrice = priceA == priceB || (priceA >= 0L && priceB >= 0L && abs(priceA - priceB) <= 100L)
        return sameQty && samePrice
    }

    /**
     * Mengecek apakah nomor halaman tambahan (dari tombol "Tambah Halaman Struk" di Langkah 3)
     * memiliki tumpang tindih dengan baris terakhir draf yang sudah diedit pengguna.
     */
    fun findDraftAppendOverlap(
        existingLines: List<GoodsReceiptLineDraft>,
        newItems: List<ParsedReceiptItem>,
        maxWindow: Int = 5
    ): Int {
        val window = minOf(maxWindow, existingLines.size, newItems.size)
        for (len in window downTo 1) {
            val tail = existingLines.takeLast(len)
            val head = newItems.take(len)
            val allMatch = tail.indices.all { idx ->
                val line = tail[idx]
                val item = head[idx]
                val nameA = ReceiptMasterMatcher.normalizeEntityName(line.rawName.ifBlank { line.displayName })
                val nameB = ReceiptMasterMatcher.normalizeEntityName(item.rawName.ifBlank { item.cleanName })
                val sameName = nameA.isNotBlank() && (
                    nameA == nameB ||
                        ReceiptMasterMatcher.normalizeItemCoreName(line.displayName) ==
                        ReceiptMasterMatcher.normalizeItemCoreName(item.effectiveName)
                    )
                val sameQty = abs(line.qty.toDouble() - item.qty) < 0.01
                val priceA = line.actualUnitPrice ?: line.estimatedUnitPrice ?: -1L
                val priceB = item.resolvedUnitPrice ?: -1L
                val samePrice = priceA == priceB || (priceA >= 0L && priceB >= 0L && abs(priceA - priceB) <= 100L)
                sameName && sameQty && samePrice
            }
            if (allMatch) return len
        }
        return 0
    }

    /**
     * Deteksi peringatan dini nota/faktur ganda berdasarkan riwayat pembelian tersimpan:
     * 1. Nomor faktur sama persis (setelah normalisasi huruf & spasi).
     * 2. Pemasok sama + tanggal sama + total transaksi selisih <= Rp 1.000.
     */
    fun detectDuplicateInvoice(
        invoiceNumber: String,
        invoiceDateIso: String,
        supplierName: String,
        total: Long,
        existingOrders: List<PurchaseOrderEntity>,
        ignoreOrderNumber: String = ""
    ): DuplicateInvoiceAlert? {
        if (existingOrders.isEmpty()) return null
        val normInv = invoiceNumber.trim().lowercase().replace(Regex("[^a-z0-9]"), "")
        val normSup = ReceiptMasterMatcher.normalizeSupplierCoreName(supplierName)
        val normDate = invoiceDateIso.trim()

        if (normInv.length >= 3) {
            val byInvoice = existingOrders.firstOrNull { po ->
                if (ignoreOrderNumber.isNotBlank() && po.poNumber.equals(ignoreOrderNumber, true)) return@firstOrNull false
                val poNo = po.poNumber.trim().lowercase().replace(Regex("[^a-z0-9]"), "")
                val noteInv = po.notes.lowercase().replace(Regex("[^a-z0-9]"), "")
                poNo == normInv || (normInv.length >= 5 && noteInv.contains(normInv))
            }
            if (byInvoice != null) {
                return DuplicateInvoiceAlert(
                    poNumber = byInvoice.poNumber,
                    dateIso = byInvoice.dateIso.ifBlank { byInvoice.eta },
                    supplierName = byInvoice.supplier,
                    total = byInvoice.total,
                    reason = "Nomor faktur sama sudah pernah tercatat"
                )
            }
        }

        if (normSup.isNotBlank() && normDate.isNotBlank() && total > 0L) {
            val bySignature = existingOrders.firstOrNull { po ->
                if (ignoreOrderNumber.isNotBlank() && po.poNumber.equals(ignoreOrderNumber, true)) return@firstOrNull false
                val poSup = ReceiptMasterMatcher.normalizeSupplierCoreName(po.supplier)
                val sameSup = poSup == normSup ||
                    (normSup.length >= 4 && (poSup.contains(normSup) || normSup.contains(poSup)))
                val poDateRaw = po.dateIso.ifBlank { po.eta }
                val poDateNorm = SumopodReceiptParserClient.normalizeIsoDate(poDateRaw)
                val sameDate = poDateNorm == normDate || poDateRaw.trim().equals(normDate, ignoreCase = true)
                val sameTotal = po.total > 0L && abs(po.total - total) <= 1000L
                sameSup && sameDate && sameTotal
            }
            if (bySignature != null) {
                return DuplicateInvoiceAlert(
                    poNumber = bySignature.poNumber,
                    dateIso = bySignature.dateIso.ifBlank { bySignature.eta },
                    supplierName = bySignature.supplier,
                    total = bySignature.total,
                    reason = "Pemasok, tanggal, dan total mirip dengan nota sebelumnya"
                )
            }
        }

        return null
    }
}
