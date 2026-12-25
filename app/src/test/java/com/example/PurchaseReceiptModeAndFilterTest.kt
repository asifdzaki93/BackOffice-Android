package com.example

import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.SaleEntity
import com.example.data.StockPolicy
import com.example.data.TransactionLineItem
import com.example.data.api.KasirDtoMappers
import com.example.ui.ItemSortOption
import com.example.ui.MainUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PurchaseReceiptModeAndFilterTest {

    @Test
    fun transactionLineItem_encodeParseAndStripPrices() {
        val withUnitAndTotal = TransactionLineItem.encode(
            qty = 10,
            name = "SEDAP MIE CUP",
            unitPrice = 4500L,
            lineTotal = 45000L
        )
        assertEquals("10x SEDAP MIE CUP@@4500@@45000", withUnitAndTotal)

        val totalOnly = TransactionLineItem.encode(
            qty = 4,
            name = "KOPI SUSU",
            unitPrice = null,
            lineTotal = 20000L
        )
        assertEquals("4x KOPI SUSU@@5000@@20000", totalOnly)

        val legacyNoPrice = TransactionLineItem.encode(
            qty = 2,
            name = "BENG BENG 25GR"
        )
        assertEquals("2x BENG BENG 25GR", legacyNoPrice)

        val summary = listOf(withUnitAndTotal, totalOnly, legacyNoPrice).joinToString("||")
        val stripped = TransactionLineItem.stripPriceDisplay(summary)
        assertEquals(
            listOf("10x SEDAP MIE CUP", "4x KOPI SUSU", "2x BENG BENG 25GR"),
            stripped
        )

        val parsed = TransactionLineItem.parseAll(summary)
        assertEquals(3, parsed.size)
        assertEquals(10, parsed[0].qty)
        assertEquals("SEDAP MIE CUP", parsed[0].name)
        assertEquals(4500L, parsed[0].resolvedUnitPrice)
        assertEquals(45000L, parsed[0].resolvedLineTotal)

        assertEquals(4, parsed[1].qty)
        assertEquals("KOPI SUSU", parsed[1].name)
        assertEquals(5000L, parsed[1].resolvedUnitPrice)
        assertEquals(20000L, parsed[1].resolvedLineTotal)

        assertEquals(2, parsed[2].qty)
        assertEquals("BENG BENG 25GR", parsed[2].name)
        assertNull(parsed[2].resolvedUnitPrice)
        assertNull(parsed[2].resolvedLineTotal)
    }

    @Test
    fun transactionLineItem_sanitizesDelimitersInName() {
        val encoded = TransactionLineItem.encode(
            qty = 1,
            name = "Item || Special @@ Name",
            unitPrice = 1000L
        )
        val parsed = TransactionLineItem.parse(encoded)
        assertNotNull(parsed)
        assertEquals(1, parsed?.qty)
        assertEquals(1000L, parsed?.resolvedUnitPrice)
        assertEquals(1000L, parsed?.resolvedLineTotal)
    }

    @Test
    fun entities_keepItemsListCleanWhileExposingLineItems() {
        val summary = listOf(
            TransactionLineItem.encode(9, "ROKOK DUNHILL 16", 31500L, 283500L),
            TransactionLineItem.encode(4, "LUCKY STRIKE MERAH", 27000L, 108000L)
        ).joinToString("||")

        val po = PurchaseOrderEntity(
            poNumber = "PO20261200029",
            supplier = "SAMIREMEN",
            eta = "Diterima",
            total = 391500L,
            status = "Diterima",
            itemsSummary = summary
        )
        assertEquals(listOf("9x ROKOK DUNHILL 16", "4x LUCKY STRIKE MERAH"), po.itemsList)
        assertEquals(2, po.lineItems.size)
        assertEquals(31500L, po.lineItems[0].resolvedUnitPrice)
        assertEquals(108000L, po.lineItems[1].resolvedLineTotal)

        val sale = SaleEntity(
            id = "TS20261202813",
            customer = "Tunai",
            method = "Tunai",
            status = "Lunas",
            total = 36500L,
            discount = 0L,
            tax = 0L,
            itemsSummary = TransactionLineItem.encode(1, "ROKOK SURYA 12", 25000L, 25000L) +
                "||" + TransactionLineItem.encode(1, "NESCAFFE ICE BLACK", 11500L, 11500L)
        )
        assertEquals(listOf("1x ROKOK SURYA 12", "1x NESCAFFE ICE BLACK"), sale.itemsList)
        assertEquals(25000L, sale.lineItems[0].resolvedUnitPrice)
        assertEquals(11500L, sale.lineItems[1].resolvedLineTotal)
    }

    @Test
    fun parseDetailItemsSummary_preservesPurchaseAndSalePricing() {
        val purchaseJson = """
            {
              "items": [
                {"namaBarang": "ROKOK DUNHILL 16", "qty": 9, "hargaBeli": 31500, "subtotal": 283500},
                {"namaBarang": "LUCKY STRIKE", "qty": 4, "hargaSatuan": 27000}
              ]
            }
        """.trimIndent()

        val poSummary = KasirDtoMappers.parseDetailItemsSummary(purchaseJson, isPurchase = true)
        val poLines = TransactionLineItem.parseAll(poSummary)
        assertEquals(2, poLines.size)
        assertEquals(9, poLines[0].qty)
        assertEquals("ROKOK DUNHILL 16", poLines[0].name)
        assertEquals(31500L, poLines[0].resolvedUnitPrice)
        assertEquals(283500L, poLines[0].resolvedLineTotal)
        assertEquals(4, poLines[1].qty)
        assertEquals(27000L, poLines[1].resolvedUnitPrice)
        assertEquals(108000L, poLines[1].resolvedLineTotal)

        val saleJson = """
            {
              "items": [
                {"namaBarang": "ROKOK SURYA 12", "jumlah": 2, "hargaJual": 25000, "total": 50000}
              ]
            }
        """.trimIndent()

        val saleSummary = KasirDtoMappers.parseDetailItemsSummary(saleJson, isPurchase = false)
        val saleLines = TransactionLineItem.parseAll(saleSummary)
        assertEquals(1, saleLines.size)
        assertEquals(2, saleLines[0].qty)
        assertEquals(25000L, saleLines[0].resolvedUnitPrice)
        assertEquals(50000L, saleLines[0].resolvedLineTotal)
    }

    @Test
    fun stockPolicy_defaultPurchaseQty_followsReorderOrFallbackOne() {
        val lowStockItem = MasterItemEntity(
            id = "1",
            sku = "SKU-1",
            name = "Mie Instant",
            category = "Sembako",
            price = 3500L,
            cost = 3000L,
            stock = 3,
            minStock = 10,
            maxStock = 25,
            reorderQty = 0
        )
        assertEquals(22, StockPolicy.defaultPurchaseQty(lowStockItem))

        val explicitReorderItem = MasterItemEntity(
            id = "2",
            sku = "SKU-2",
            name = "Kopi Sachet",
            category = "Minuman",
            price = 2000L,
            cost = 1500L,
            stock = 30,
            minStock = 10,
            maxStock = 50,
            reorderQty = 12
        )
        assertEquals(12, StockPolicy.defaultPurchaseQty(explicitReorderItem))

        val healthyStockItem = MasterItemEntity(
            id = "3",
            sku = "SKU-3",
            name = "Sabun Mandi",
            category = "Toiletries",
            price = 5000L,
            cost = 4000L,
            stock = 40,
            minStock = 5,
            maxStock = 60,
            reorderQty = 0
        )
        assertEquals(1, StockPolicy.defaultPurchaseQty(healthyStockItem))
    }

    @Test
    fun masterItems_defaultSortIsNewest_byServerTimestampThenLargestPlu() {
        val state = MainUiState()
        assertEquals(ItemSortOption.NEWEST, state.itemSortOption)
        assertEquals(0, state.activeItemFilterCount)

        val items = listOf(
            MasterItemEntity(id = "BRG99", sku = "BRG99", name = "Produk Lama PLU 99", category = "Umum", price = 1000L, cost = 500L, stock = 1, createdAtIso = "2026-12-20T09:00:00"),
            MasterItemEntity(id = "BRG100", sku = "BRG100", name = "Produk Sama Tgl PLU 100", category = "Umum", price = 1000L, cost = 500L, stock = 1, createdAtIso = "2026-12-24T08:00:00"),
            MasterItemEntity(id = "BRG98", sku = "BRG98", name = "Produk Sama Tgl PLU 98", category = "Umum", price = 1000L, cost = 500L, stock = 1, createdAtIso = "2026-12-24T08:00:00"),
            MasterItemEntity(id = "BRG105", sku = "BRG105", name = "Produk Paling Baru", category = "Umum", price = 1000L, cost = 500L, stock = 1, createdAtIso = "2026-12-24T12:30:00"),
            MasterItemEntity(id = "BRG500", sku = "BRG500", name = "Tanpa Tanggal PLU Besar", category = "Umum", price = 1000L, cost = 500L, stock = 1, createdAtIso = "")
        )

        val sortedIds = items.sortedWith(MasterItemEntity.newestComparator).map { it.id }
        assertEquals(listOf("BRG105", "BRG100", "BRG98", "BRG99", "BRG500"), sortedIds)
    }

    @Test
    fun parseItems_extractsServerCreatedAtIsoPreservingTime() {
        val raw = """
            {
              "items": [
                {"kodeBarang": "1001", "namaBarang": "Barang A", "tglInput": "2026-12-24T14:22:10", "hargaJual": 5000},
                {"kodeBarang": "1002", "namaBarang": "Barang B", "CREATED_AT": "24/12/2026 09:05", "hargaJual": 6000}
              ]
            }
        """.trimIndent()
        val parsed = KasirDtoMappers.parseItems(raw)
        assertEquals(2, parsed.size)
        assertEquals("2026-12-24T14:22:10", parsed[0].createdAtIso)
        assertEquals("2026-12-24T09:05:00", parsed[1].createdAtIso)
    }

    @Test
    fun purchaseOrder_isPayable_excludesCashAndIncludesPaidOrUnpaidCredit() {
        val cashPaid = PurchaseOrderEntity(
            poNumber = "PB-CASH-1",
            supplier = "PT A",
            eta = "Diterima",
            paymentMethod = "Tunai",
            total = 500_000L,
            paidAmount = 500_000L,
            status = "Diterima"
        )
        val kontanPaid = cashPaid.copy(poNumber = "PB-KONTAN-1", paymentMethod = "Kontan")
        val transferPaid = cashPaid.copy(poNumber = "PB-TF-1", paymentMethod = "Transfer")
        val pendingPo = cashPaid.copy(poNumber = "PO-WAIT-1", paymentMethod = "Tempo 14 Hari", paidAmount = 0L, status = "Menunggu")

        val creditUnpaid = cashPaid.copy(poNumber = "PB-DEBT-1", paymentMethod = "Tempo 14 Hari", paidAmount = 0L)
        val creditPartial = cashPaid.copy(poNumber = "PB-DEBT-2", paymentMethod = "Kredit", paidAmount = 200_000L)
        val creditSettled = cashPaid.copy(poNumber = "PB-DEBT-3", paymentMethod = "Tempo 30 Hari", paidAmount = 500_000L)

        assertFalse(cashPaid.isPayable)
        assertFalse(kontanPaid.isPayable)
        assertFalse(transferPaid.isPayable)
        assertFalse(pendingPo.isPayable)

        assertTrue(creditUnpaid.isPayable)
        assertTrue(creditPartial.isPayable)
        assertTrue(creditSettled.isPayable)
    }

    @Test
    fun parsePurchaseOrders_preservesPayableCreditWhenMergedWithSettledPayables() {
        val receiptsJson = """
            {
              "items": [
                {"notrans": "PB-TUNAI", "namaPemasok": "PT A", "totalAkhir": 100000, "jmlBayar": 100000, "sisa": 0, "caraBayar": "Tunai", "statusBeli": 1},
                {"notrans": "PB-HUTANG-LUNAS", "namaPemasok": "PT B", "totalAkhir": 250000, "jmlBayar": 250000, "sisa": 0, "caraBayar": "", "statusBeli": 1}
              ]
            }
        """.trimIndent()
        val payablesJson = """
            {
              "items": [
                {"notrans": "PB-HUTANG-LUNAS", "namaPemasok": "PT B", "totalTrans": 250000, "dibayar": 250000, "sisa": 0}
              ]
            }
        """.trimIndent()

        val parsed = KasirDtoMappers.parsePurchaseOrders(
            receiptsRawJson = receiptsJson,
            payablesRawJson = payablesJson
        ).associateBy { it.poNumber }

        assertFalse(parsed["PB-TUNAI"]!!.isPayable)
        assertTrue(parsed["PB-HUTANG-LUNAS"]!!.isPayable)
        assertEquals("Lunas", parsed["PB-HUTANG-LUNAS"]!!.paymentStatus)
    }
}
