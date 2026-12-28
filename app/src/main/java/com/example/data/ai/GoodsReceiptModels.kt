package com.example.data.ai

import com.example.data.MasterItemEntity
import com.example.data.SupplierEntity
import kotlin.math.abs

enum class GoodsReceiptSource {
    PO,
    DIRECT_RECEIPT_AI,
    DIRECT_MANUAL
}

enum class ReceiptMode {
    ESTIMATE,
    ACTUAL
}

data class StagingSupplierDraft(
    val matchStatus: MatchStatus = MatchStatus.NEW,
    val matchedSupplierId: String? = null,
    val matchedSupplierName: String = "",
    val candidates: List<SupplierEntity> = emptyList(),
    val stagingCode: String = "",
    val stagingName: String = "",
    val stagingContact: String = "",
    val stagingCity: String = "",
    val stagingTerms: String = "Tunai",
    val createNewMaster: Boolean = false
) {
    val effectiveName: String
        get() = when {
            matchedSupplierId != null && matchedSupplierName.isNotBlank() -> matchedSupplierName
            stagingName.isNotBlank() -> stagingName
            else -> matchedSupplierName
        }
}

data class GoodsReceiptLineDraft(
    val lineId: String,
    val rawName: String,
    val matchStatus: MatchStatus = MatchStatus.NEW,
    val matchedItemId: String? = null,
    val matchedItemName: String = "",
    val candidates: List<MasterItemEntity> = emptyList(),
    val createNewMaster: Boolean = false,
    val stagingPlu: String = "",
    val stagingName: String = rawName,
    val stagingUnit: String = "pcs",
    val stagingSellPrice: Long = 0L,
    val stagingDivision: String = "",
    val stagingGroup: String = "",
    val stagingRack: String = "",
    val stagingAlias: String = "",
    val stagingBarcode: String = "",
    val aiMatchNote: String = "",
    val previousSellPrice: Long = 0L,
    val previousBuyPrice: Long = 0L,
    val qty: Int = 1,
    val estimatedUnitPrice: Long? = null, // null -> tampilkan "—" di Mode Estimasi
    val actualUnitPrice: Long? = null,    // null -> dapat diisi/edit di Mode Realisasi
    val sellPrice: Long = 0L,
    val confidence: Double = 1.0,
    val matchReason: String = "",
    val lineFlags: List<String> = emptyList(),
    val isBonusFree: Boolean = false,
    val lineDiscount: Long = 0L,
    val pageIndex: Int = 0,
    val orderedQty: Int? = null,
    val orderedUnitPrice: Long? = null,
    val isRemovedFromPo: Boolean = false
) {
    val displayName: String
        get() = when {
            matchedItemId != null && matchedItemName.isNotBlank() -> matchedItemName
            stagingName.isNotBlank() -> stagingName
            else -> rawName
        }

    val effectiveSellPrice: Long
        get() = sellPrice.takeIf { it > 0L } ?: stagingSellPrice.coerceAtLeast(0L)

    fun unitPriceFor(mode: ReceiptMode): Long? = when (mode) {
        ReceiptMode.ESTIMATE -> estimatedUnitPrice
        ReceiptMode.ACTUAL -> actualUnitPrice ?: estimatedUnitPrice
    }

    val isExtraFromPo: Boolean
        get() = orderedQty == null

    val qtyDeltaFromPo: Int?
        get() = orderedQty?.let { (qty - it).takeIf { d -> d != 0 } }

    val priceDeltaFromPo: Long?
        get() {
            val base = orderedUnitPrice ?: return null
            val act = actualUnitPrice ?: estimatedUnitPrice ?: return null
            return (act - base).takeIf { it != 0L }
        }

    fun lineGrossTotal(mode: ReceiptMode): Long {
        if (isRemovedFromPo) return 0L
        val unit = unitPriceFor(mode) ?: return 0L
        return (unit * qty.coerceAtLeast(0)).coerceAtLeast(0L)
    }

    fun lineTotal(mode: ReceiptMode): Long {
        if (isRemovedFromPo) return 0L
        val gross = lineGrossTotal(mode)
        return (gross - lineDiscount.coerceAtLeast(0L)).coerceAtLeast(0L)
    }

    fun unitProfit(mode: ReceiptMode = ReceiptMode.ACTUAL): Long {
        val buy = unitPriceFor(mode) ?: 0L
        val sell = effectiveSellPrice
        if (sell <= 0L) return 0L
        return sell - buy
    }

    fun marginPercent(mode: ReceiptMode = ReceiptMode.ACTUAL): Double? {
        val buy = unitPriceFor(mode)?.takeIf { it > 0L } ?: return null
        val sell = effectiveSellPrice.takeIf { it > 0L } ?: return null
        return ((sell - buy).toDouble() / buy.toDouble()) * 100.0
    }

    val unitPriceDelta: Long?
        get() {
            val est = orderedUnitPrice ?: estimatedUnitPrice ?: return null
            val act = actualUnitPrice ?: return null
            return (act - est).takeIf { it != 0L }
        }
}

data class GoodsReceiptDraft(
    val draftId: String,
    val source: GoodsReceiptSource,
    val initialMode: ReceiptMode,
    val poNumber: String = "",
    val warehouse: String = "",
    val invoiceNumber: String = "",
    val invoiceDateIso: String = "",
    val paymentMethod: String = "Tunai",
    val dueDateIso: String = "",
    val paidAmountText: String = "",
    val discount: Long = 0L,
    val otherCost: Long = 0L,
    val installmentCount: Int = 1,
    val notes: String = "",
    val supplier: StagingSupplierDraft = StagingSupplierDraft(),
    val lines: List<GoodsReceiptLineDraft> = emptyList(),
    val reportedReceiptTotal: Long? = null,
    val aiConfidence: Double? = null,
    val aiWarnings: List<String> = emptyList(),
    val scannedPages: List<ReceiptPageEntry> = emptyList(),
    val duplicateInvoiceAlert: DuplicateInvoiceAlert? = null
) {
    val activeLines: List<GoodsReceiptLineDraft>
        get() = lines.filterNot { it.isRemovedFromPo }

    val totalLineDiscount: Long
        get() = activeLines.sumOf { it.lineDiscount.coerceAtLeast(0L) }

    fun grossSubtotalFor(mode: ReceiptMode): Long =
        activeLines.sumOf { it.lineGrossTotal(mode) }

    val subtotalEstimate: Long
        get() = activeLines.sumOf { it.lineTotal(ReceiptMode.ESTIMATE) }

    val subtotalActual: Long
        get() = activeLines.sumOf { it.lineTotal(ReceiptMode.ACTUAL) }

    fun subtotalFor(mode: ReceiptMode): Long = when (mode) {
        ReceiptMode.ESTIMATE -> subtotalEstimate
        ReceiptMode.ACTUAL -> subtotalActual
    }

    fun grandTotalFor(mode: ReceiptMode): Long =
        (subtotalFor(mode) - discount.coerceAtLeast(0L) + otherCost.coerceAtLeast(0L)).coerceAtLeast(0L)

    val receiptTotalDiscrepancy: Long?
        get() {
            val reported = reportedReceiptTotal ?: return null
            val diff = grandTotalFor(ReceiptMode.ACTUAL) - reported
            return diff.takeIf { abs(it) > 100L }
        }

    val estimateToActualTotalDelta: Long?
        get() {
            if (activeLines.none { it.estimatedUnitPrice != null }) return null
            val diff = grandTotalFor(ReceiptMode.ACTUAL) - grandTotalFor(ReceiptMode.ESTIMATE)
            return diff.takeIf { it != 0L }
        }

    val suspiciousSmallPriceLineCount: Int
        get() = activeLines.count { line ->
            val buy = line.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L
            buy in 1L..499L
        }

    val hasSuspiciousSmallBuyPrices: Boolean
        get() {
            val pricedLines = activeLines.filter { (it.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L) > 0L }
            if (pricedLines.isEmpty()) return false
            val smallCount = suspiciousSmallPriceLineCount
            val hasExtremeMargin = pricedLines.any { (it.marginPercent(ReceiptMode.ACTUAL) ?: 0.0) > 500.0 }
            return (pricedLines.size <= 2 && smallCount >= 1) ||
                smallCount >= 2 ||
                (smallCount >= 1 && hasExtremeMargin)
        }

    fun multiplySuspiciousSmallPricesByThousand(): GoodsReceiptDraft {
        val updatedLines = lines.map { line ->
            val buy = line.actualUnitPrice ?: line.estimatedUnitPrice ?: 0L
            if (buy !in 1L..499L) {
                line
            } else {
                val fixedBuy = buy * 1000L
                val curSell = line.effectiveSellPrice
                val fixedSell = when {
                    curSell in 1L..499L -> curSell * 1000L
                    curSell > 0L && curSell >= fixedBuy -> curSell
                    else -> {
                        val raw = fixedBuy * 1.15
                        (((raw + 99.0).toLong() / 100L) * 100L).coerceAtLeast(fixedBuy)
                    }
                }
                line.copy(
                    actualUnitPrice = fixedBuy,
                    estimatedUnitPrice = line.estimatedUnitPrice?.let { if (it in 1L..499L) it * 1000L else it },
                    sellPrice = fixedSell,
                    stagingSellPrice = fixedSell
                )
            }
        }
        val fixedReported = reportedReceiptTotal?.let { if (it in 1L..4999L) it * 1000L else it }
        val fixedDiscount = if (discount in 1L..499L) discount * 1000L else discount
        val fixedOther = if (otherCost in 1L..499L) otherCost * 1000L else otherCost
        val newDraft = copy(
            lines = updatedLines,
            reportedReceiptTotal = fixedReported,
            discount = fixedDiscount,
            otherCost = fixedOther
        )
        val newGrand = newDraft.grandTotalFor(ReceiptMode.ACTUAL)
        val curPaid = paidAmountText.toLongOrNull()
        val fixedPaid = when {
            curPaid != null && curPaid in 1L..4999L && (paymentMethod.equals("Cash", true) || paymentMethod.equals("Tunai", true)) -> newGrand.toString()
            curPaid != null && curPaid in 1L..4999L -> (curPaid * 1000L).toString()
            else -> paidAmountText
        }
        return newDraft.copy(paidAmountText = fixedPaid)
    }
}

/**
 * Menggabungkan pilihan barang dari Katalog (04) kembali ke draf Form Pembelian (03)
 * secara deterministik tanpa menghilangkan harga beli yang sudah diedit, diskon item,
 * harga jual, catatan, cara bayar, ataupun baris draf bebas/baru yang tidak berasal dari katalog.
 */
fun mergeCatalogSelectionIntoDraft(
    draft: GoodsReceiptDraft,
    selectedItems: List<Pair<MasterItemEntity, Int>>,
    preferredSupplier: String = "",
    suppliers: List<SupplierEntity> = emptyList(),
    priceOverrides: Map<String, Long> = emptyMap()
): GoodsReceiptDraft {
    val selectedById = LinkedHashMap<String, Pair<MasterItemEntity, Int>>()
    selectedItems.forEach { (item, qty) ->
        selectedById[item.id] = item to qty.coerceAtLeast(1)
    }

    val keptMatchedIds = mutableSetOf<String>()
    val updatedExisting = draft.lines.mapNotNull { line ->
        val matchedId = line.matchedItemId
        if (matchedId == null) {
            // Baris bebas / item baru draf dari AI atau manual dipertahankan utuh
            line
        } else {
            val picked = selectedById[matchedId]
            if (picked == null) {
                // Item katalog yang tidak lagi dipilih di 04 dilepas (kecuali baris PO)
                if (draft.source == GoodsReceiptSource.PO && line.orderedQty != null) line else null
            } else {
                keptMatchedIds.add(matchedId)
                val (item, qty) = picked
                val overrideBuy = priceOverrides[matchedId]?.takeIf { it > 0L }
                val nextActual = when {
                    (line.actualUnitPrice ?: 0L) > 0L -> line.actualUnitPrice
                    overrideBuy != null -> overrideBuy
                    else -> item.cost.takeIf { it > 0L } ?: 0L
                }
                line.copy(
                    qty = qty,
                    actualUnitPrice = nextActual,
                    estimatedUnitPrice = line.estimatedUnitPrice ?: overrideBuy ?: item.cost.takeIf { it > 0L },
                    previousBuyPrice = if (line.previousBuyPrice > 0L) line.previousBuyPrice else item.cost.coerceAtLeast(0L),
                    previousSellPrice = if (line.previousSellPrice > 0L) line.previousSellPrice else item.price.coerceAtLeast(0L),
                    isRemovedFromPo = false
                )
            }
        }
    }

    val addedLines = selectedById.entries
        .filterNot { (id, _) -> id in keptMatchedIds }
        .mapIndexed { idx, (id, pair) ->
            val (item, qty) = pair
            val autoBuy = priceOverrides[id]?.takeIf { it > 0L } ?: item.cost.takeIf { it > 0L }
            GoodsReceiptLineDraft(
                lineId = "direct_manual_${id}_${idx}_${System.nanoTime()}",
                rawName = item.name,
                matchStatus = MatchStatus.MATCHED,
                matchedItemId = id,
                matchedItemName = item.name,
                candidates = listOf(item),
                createNewMaster = false,
                stagingPlu = id,
                stagingName = item.name,
                stagingUnit = item.unit.ifBlank { "pcs" },
                stagingSellPrice = item.price.coerceAtLeast(0L),
                stagingDivision = item.category,
                stagingGroup = item.groupName,
                stagingRack = item.rack,
                previousBuyPrice = item.cost.coerceAtLeast(0L),
                previousSellPrice = item.price.coerceAtLeast(0L),
                qty = qty,
                estimatedUnitPrice = autoBuy,
                actualUnitPrice = autoBuy ?: 0L,
                sellPrice = item.price.coerceAtLeast(0L)
            )
        }

    val resolvedSupplier = if (draft.supplier.effectiveName.isNotBlank()) {
        draft.supplier
    } else {
        val candidateName = preferredSupplier.trim().ifBlank {
            selectedItems.mapNotNull { it.first.supplier.trim().takeIf { s -> s.isNotBlank() && s != "-" } }
                .groupingBy { it }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key
                .orEmpty()
        }
        if (candidateName.isBlank()) {
            draft.supplier
        } else {
            val matched = suppliers.firstOrNull { it.name.equals(candidateName, ignoreCase = true) }
            if (matched != null) {
                draft.supplier.copy(
                    matchStatus = MatchStatus.MATCHED,
                    matchedSupplierId = matched.id,
                    matchedSupplierName = matched.name,
                    stagingName = matched.name,
                    createNewMaster = false
                )
            } else {
                draft.supplier.copy(
                    matchStatus = MatchStatus.NEW,
                    matchedSupplierId = null,
                    matchedSupplierName = candidateName,
                    stagingName = candidateName,
                    createNewMaster = false
                )
            }
        }
    }

    return draft.copy(
        supplier = resolvedSupplier,
        lines = updatedExisting + addedLines
    )
}

