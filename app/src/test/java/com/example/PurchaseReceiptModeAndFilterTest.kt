package com.example

import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.SaleEntity
import com.example.data.StockPolicy
import com.example.data.TransactionLineItem
import com.example.data.api.KasirDtoMappers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
}
