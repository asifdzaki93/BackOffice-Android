package com.example.data.ai

import com.example.data.MasterItemEntity
import com.example.data.SupplierEntity
import kotlin.math.abs

enum class GoodsReceiptSource {
    PO,
    DIRECT_RECEIPT_AI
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
    val pageIndex: Int = 0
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

    fun lineTotal(mode: ReceiptMode): Long {
        val unit = unitPriceFor(mode) ?: return 0L
        return (unit * qty.coerceAtLeast(0)).coerceAtLeast(0L)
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
            val est = estimatedUnitPrice ?: return null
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
    val subtotalEstimate: Long
        get() = lines.sumOf { it.lineTotal(ReceiptMode.ESTIMATE) }

    val subtotalActual: Long
        get() = lines.sumOf { it.lineTotal(ReceiptMode.ACTUAL) }

    fun subtotalFor(mode: ReceiptMode): Long = when (mode) {
        ReceiptMode.ESTIMATE -> subtotalEstimate
        ReceiptMode.ACTUAL -> subtotalActual
    }

    fun grandTotalFor(mode: ReceiptMode): Long =
        (subtotalFor(mode) - discount + otherCost).coerceAtLeast(0L)

    val receiptTotalDiscrepancy: Long?
        get() {
            val reported = reportedReceiptTotal ?: return null
            val diff = grandTotalFor(ReceiptMode.ACTUAL) - reported
            return diff.takeIf { abs(it) > 100L }
        }

    val estimateToActualTotalDelta: Long?
        get() {
            if (lines.none { it.estimatedUnitPrice != null }) return null
            val diff = grandTotalFor(ReceiptMode.ACTUAL) - grandTotalFor(ReceiptMode.ESTIMATE)
            return diff.takeIf { it != 0L }
        }

    val suspiciousSmallPriceLineCount: Int
        get() = lines.count { line ->
            val buy = line.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L
            buy in 1L..499L
        }

    val hasSuspiciousSmallBuyPrices: Boolean
        get() {
            val pricedLines = lines.filter { (it.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L) > 0L }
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
