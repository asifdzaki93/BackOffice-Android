package com.example

import com.example.data.PurchaseOrderEntity
import com.example.data.ai.GoodsReceiptDraft
import com.example.data.ai.GoodsReceiptLineDraft
import com.example.data.ai.GoodsReceiptSource
import com.example.data.ai.ReceiptMode
import com.example.data.api.ConsignmentRow
import com.example.ui.screens.ConsignmentSettleTarget
import com.example.ui.screens.PurchaseDocFilter
import com.example.ui.screens.matchesPurchaseDocFilter
import com.example.ui.screens.purchaseDocBadgeLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PurchasingRefactorAndConsignmentCycleTest {

    @Test
    fun goodsReceiptCostEngine_handlesLineDiscount_removedPoLine_andExtraSusulanLine() {
        val poLineKept = GoodsReceiptLineDraft(
            lineId = "l1",
            rawName = "Gula Pasir 1kg",
            qty = 8,
            estimatedUnitPrice = 15_000L,
            actualUnitPrice = 16_000L,
            lineDiscount = 5_000L,
            orderedQty = 10,
            orderedUnitPrice = 15_000L
        )
        val poLineRemoved = GoodsReceiptLineDraft(
            lineId = "l2",
            rawName = "Tepung Terigu",
            qty = 5,
            estimatedUnitPrice = 10_000L,
            actualUnitPrice = 10_000L,
            lineDiscount = 2_000L,
            orderedQty = 5,
            orderedUnitPrice = 10_000L,
            isRemovedFromPo = true
        )
        val extraSusulan = GoodsReceiptLineDraft(
            lineId = "l3",
            rawName = "Minyak Goreng 1L",
            qty = 2,
            actualUnitPrice = 20_000L,
            orderedQty = null
        )

        val draft = GoodsReceiptDraft(
            draftId = "draft-po-1",
            source = GoodsReceiptSource.PO,
            initialMode = ReceiptMode.ACTUAL,
            discount = 3_000L,
            otherCost = 10_000L,
            lines = listOf(poLineKept, poLineRemoved, extraSusulan)
        )

        // PO delta & flags
        assertFalse(poLineKept.isExtraFromPo)
        assertEquals(-2, poLineKept.qtyDeltaFromPo)
        assertEquals(1_000L, poLineKept.priceDeltaFromPo)
        assertEquals(1_000L, poLineKept.unitPriceDelta)
        assertTrue(extraSusulan.isExtraFromPo)
        assertNull(extraSusulan.qtyDeltaFromPo)
        assertNull(extraSusulan.priceDeltaFromPo)

        // Active lines & line totals
        assertEquals(2, draft.activeLines.size)
        assertEquals(128_000L, poLineKept.lineGrossTotal(ReceiptMode.ACTUAL))
        assertEquals(123_000L, poLineKept.lineTotal(ReceiptMode.ACTUAL))
        assertEquals(0L, poLineRemoved.lineGrossTotal(ReceiptMode.ACTUAL))
        assertEquals(0L, poLineRemoved.lineTotal(ReceiptMode.ACTUAL))
        assertEquals(40_000L, extraSusulan.lineTotal(ReceiptMode.ACTUAL))

        // Draft totals: (128_000 + 40_000) gross, 5_000 lineDiscount, 163_000 net subtotal
        assertEquals(168_000L, draft.grossSubtotalFor(ReceiptMode.ACTUAL))
        assertEquals(5_000L, draft.totalLineDiscount)
        assertEquals(163_000L, draft.subtotalActual)
        // Grand total: 163_000 - 3_000 + 10_000 = 170_000
        assertEquals(170_000L, draft.grandTotalFor(ReceiptMode.ACTUAL))
    }

    @Test
    fun purchaseDocFilter_andBadgeLabels_separateOrder_poReceived_direct_andAi() {
        val waitingPo = PurchaseOrderEntity(
            poNumber = "PO261228001",
            supplier = "CIMORY",
            eta = "2026-12-29",
            total = 100_000L,
            status = "Menunggu"
        )
        val receivedPo = PurchaseOrderEntity(
            poNumber = "PO261225001",
            supplier = "BROWN FU",
            eta = "2026-12-25",
            total = 370_000L,
            status = "Diterima"
        )
        val directManual = PurchaseOrderEntity(
            poNumber = "BL-261228001",
            supplier = "TOKO MAJU",
            eta = "2026-12-28",
            total = 50_000L,
            status = "Diterima"
        )
        val directAi = PurchaseOrderEntity(
            poNumber = "BL-AI-261228002",
            supplier = "DELAMAS",
            eta = "2026-12-28",
            notes = "[AI] Hasil scan struk",
            total = 85_000L,
            status = "Diterima"
        )

        // Filter matching
        assertTrue(matchesPurchaseDocFilter(waitingPo, PurchaseDocFilter.ALL))
        assertTrue(matchesPurchaseDocFilter(waitingPo, PurchaseDocFilter.ORDER))
        assertFalse(matchesPurchaseDocFilter(waitingPo, PurchaseDocFilter.PURCHASE))

        assertTrue(matchesPurchaseDocFilter(receivedPo, PurchaseDocFilter.ALL))
        assertFalse(matchesPurchaseDocFilter(receivedPo, PurchaseDocFilter.ORDER))
        assertTrue(matchesPurchaseDocFilter(receivedPo, PurchaseDocFilter.PURCHASE))

        assertTrue(matchesPurchaseDocFilter(directManual, PurchaseDocFilter.PURCHASE))
        assertTrue(matchesPurchaseDocFilter(directAi, PurchaseDocFilter.PURCHASE))

        // Badge labels
        assertEquals("Order • Menunggu", purchaseDocBadgeLabel(waitingPo))
        assertEquals("Order → Pembelian", purchaseDocBadgeLabel(receivedPo))
        assertEquals("Pembelian", purchaseDocBadgeLabel(directManual))
        assertEquals("Pembelian • AI", purchaseDocBadgeLabel(directAi))
    }

    @Test
    fun consignmentEnrichedMetrics_computeSisaHakAndBatchTotalsAccurately() {
        val row1 = ConsignmentRow(
            kodeBarang = "KSN-A",
            namaBarang = "Kopi Sachet",
            kodePemasok = "SUP1",
            namaPemasok = "PT Nusantara",
            stok = 20.0,
            satuan = "PCS",
            hargaBeli = 2_000L,
            nilaiStok = 40_000L,
            qtyTerjual = 15.0,
            nilaiTerjual = 45_000L,
            hakPemasok = 30_000L,
            sudahDibayar = 10_000L,
            periodeFrom = "2026-11-28",
            periodeTo = "2026-12-28"
        )
        val row2Overpaid = ConsignmentRow(
            kodeBarang = "KSN-B",
            namaBarang = "Teh Botol",
            kodePemasok = "SUP1",
            namaPemasok = "PT Nusantara",
            stok = 5.0,
            satuan = "BTL",
            hargaBeli = 5_000L,
            nilaiStok = 25_000L,
            qtyTerjual = 2.0,
            nilaiTerjual = 14_000L,
            hakPemasok = 10_000L,
            sudahDibayar = 12_000L
        )

        assertEquals(20_000L, row1.sisaHak)
        assertEquals(0L, row2Overpaid.sisaHak)

        val target = ConsignmentSettleTarget(
            supplierCode = "SUP1",
            supplierName = "PT Nusantara",
            items = listOf(row1, row2Overpaid)
        )
        assertEquals(65_000L, target.totalStockValue)
        assertEquals(40_000L, target.totalHakPemasok)
        assertEquals(22_000L, target.totalSudahDibayar)
        assertEquals(20_000L, target.totalSisaHak)
    }

    @Test
    fun directManualSource_existsAndRetainsLinePricing() {
        val draft = GoodsReceiptDraft(
            draftId = "dm-1",
            source = GoodsReceiptSource.DIRECT_MANUAL,
            initialMode = ReceiptMode.ACTUAL,
            lines = listOf(
                GoodsReceiptLineDraft(
                    lineId = "d1",
                    rawName = "Sabun Cuci",
                    qty = 3,
                    estimatedUnitPrice = 12_000L,
                    actualUnitPrice = 13_500L,
                    lineDiscount = 500L
                )
            )
        )
        assertEquals(GoodsReceiptSource.DIRECT_MANUAL, draft.source)
        assertEquals(40_000L, draft.grandTotalFor(ReceiptMode.ACTUAL))
    }
}
