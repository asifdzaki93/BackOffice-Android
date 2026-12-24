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
    val stagingTerms: String = "Cash",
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
    val confidence: Double = 1.0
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
    val paymentMethod: String = "Cash",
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
    val aiWarnings: List<String> = emptyList()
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
}
