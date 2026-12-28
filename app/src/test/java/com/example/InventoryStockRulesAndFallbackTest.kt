package com.example

import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.api.InventoryOverviewSummary
import com.example.data.api.InventoryStockSort
import com.example.data.api.InventoryStockStatusFilter
import com.example.data.api.LowStockSuggestionRow
import com.example.ui.screens.InventoryStockFilterState
import com.example.ui.screens.InventoryStockRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InventoryStockRulesAndFallbackTest {

    private val sampleCatalog = listOf(
        MasterItemEntity(id = "A01", sku = "A01", name = "Beras Premium", category = "Sembako", groupName = "Pokok", price = 75000L, cost = 65000L, stock = 0, minStock = 5, unit = "SAK", rack = "R1", supplier = "PT Pangan", itemType = "B", isConsignment = false, isActive = true),
        MasterItemEntity(id = "A02", sku = "A02", name = "Air Mineral", category = "Minuman", groupName = "Botol", price = 45000L, cost = 35000L, stock = 3, minStock = 10, unit = "DUS", rack = "R2", supplier = "PT Tirta", itemType = "B", isConsignment = true, isActive = true),
        MasterItemEntity(id = "A03", sku = "A03", name = "Gula Pasir", category = "Sembako", groupName = "Pokok", price = 18000L, cost = 15000L, stock = 40, minStock = 10, unit = "KG", rack = "R3", supplier = "PT Manis", itemType = "B", isConsignment = false, isActive = false),
        MasterItemEntity(id = "A04", sku = "A04", name = "Jasa Kirim", category = "Jasa", groupName = "Layanan", price = 10000L, cost = 0L, stock = 0, minStock = 0, unit = "SRV", rack = "-", supplier = "-", itemType = "Jasa", isConsignment = false, isActive = true)
    )

    @Test
    fun summarySourceLabel_reportsHonestServerHybridAndLocal() {
        assertEquals("Lokal", InventoryStockRules.summarySourceLabel(InventoryOverviewSummary(fromServer = false)))
        assertEquals("Server", InventoryStockRules.summarySourceLabel(InventoryOverviewSummary(fromServer = true)))
        assertEquals(
            "Hybrid",
            InventoryStockRules.summarySourceLabel(
                InventoryOverviewSummary(fromServer = true, assetValueUsesLocalFallback = true)
            )
        )
        assertEquals(
            "Hybrid",
            InventoryStockRules.summarySourceLabel(
                InventoryOverviewSummary(fromServer = true, outOfStockUsesLocal = true)
            )
        )
    }

    @Test
    fun filterAndSortCatalog_outOfStockAndLowStock_matchFullCatalogAccurately() {
        val outRows = InventoryStockRules.filterAndSortCatalog(
            catalogItems = sampleCatalog,
            query = "",
            statusFilter = InventoryStockStatusFilter.OUT_OF_STOCK,
            sort = InventoryStockSort.NAME_ASC
        )
        assertEquals(listOf("A01"), outRows.map { it.kodeBarang })

        val lowRows = InventoryStockRules.filterAndSortCatalog(
            catalogItems = sampleCatalog,
            query = "",
            statusFilter = InventoryStockStatusFilter.LOW_STOCK,
            sort = InventoryStockSort.NAME_ASC
        )
        assertEquals(listOf("A02"), lowRows.map { it.kodeBarang })

        val safeRows = InventoryStockRules.filterAndSortCatalog(
            catalogItems = sampleCatalog,
            query = "",
            statusFilter = InventoryStockStatusFilter.SAFE,
            sort = InventoryStockSort.NAME_ASC
        )
        assertEquals(listOf("A03"), safeRows.map { it.kodeBarang })
    }

    @Test
    fun filterAndSortCatalog_respectsQueryAndStockSort() {
        val ascRows = InventoryStockRules.filterAndSortCatalog(
            catalogItems = sampleCatalog,
            query = "",
            statusFilter = InventoryStockStatusFilter.ALL,
            sort = InventoryStockSort.STOCK_ASC
        )
        assertEquals(listOf(0.0, 0.0, 3.0, 40.0), ascRows.map { it.stokAkhir })

        val descRows = InventoryStockRules.filterAndSortCatalog(
            catalogItems = sampleCatalog,
            query = "",
            statusFilter = InventoryStockStatusFilter.ALL,
            sort = InventoryStockSort.STOCK_DESC
        )
        assertEquals(40.0, descRows.first().stokAkhir, 0.01)

        val queryRows = InventoryStockRules.filterAndSortCatalog(
            catalogItems = sampleCatalog,
            query = "R2",
            statusFilter = InventoryStockStatusFilter.ALL,
            sort = InventoryStockSort.NAME_ASC
        )
        assertEquals(listOf("A02"), queryRows.map { it.kodeBarang })
        assertTrue(queryRows.first().kodeGudang.isEmpty())
    }

    @Test
    fun filterState_andMasterAttributeFilters_workCorrectly() {
        val defaultFilter = InventoryStockFilterState()
        assertFalse(defaultFilter.hasLocalOnlyFilter)
        assertEquals(0, defaultFilter.activeCount)

        val categoryFilter = InventoryStockFilterState(category = "Sembako", activeStatus = "Aktif")
        assertTrue(categoryFilter.hasLocalOnlyFilter)
        assertEquals(2, categoryFilter.activeCount)
        assertEquals(
            listOf("A01"),
            InventoryStockRules.filterAndSortCatalog(sampleCatalog, "", categoryFilter).map { it.kodeBarang }
        )

        val consignmentFilter = InventoryStockFilterState(consignment = "Ya", supplier = "PT Tirta")
        assertEquals(
            listOf("A02"),
            InventoryStockRules.filterAndSortCatalog(sampleCatalog, "", consignmentFilter).map { it.kodeBarang }
        )
    }

    @Test
    fun waitingPurchaseOrders_andUnreceivedSuggestions_preventDoubleOrdering() {
        val pos = listOf(
            PurchaseOrderEntity(
                poNumber = "PO-001",
                supplier = "PT Pangan",
                eta = "Besok",
                dateIso = "2026-12-27",
                total = 130_000L,
                status = "Menunggu",
                itemsSummary = "2x Beras Premium"
            ),
            PurchaseOrderEntity(
                poNumber = "PO-002",
                supplier = "PT Tirta",
                eta = "Selesai",
                dateIso = "2026-12-20",
                total = 70_000L,
                status = "Diterima",
                itemsSummary = "2x Air Mineral"
            )
        )
        val waiting = InventoryStockRules.waitingPurchaseOrders(pos)
        assertEquals(listOf("PO-001"), waiting.map { it.poNumber })

        val suggestions = listOf(
            LowStockSuggestionRow(
                kodeBarang = "A01",
                namaBarang = "Beras Premium",
                stokAkhir = 0,
                stokMin = 5,
                satuan = "SAK",
                hargaBeli = 65_000L,
                pemasok = "PT Pangan",
                suggestedQty = 5
            ),
            LowStockSuggestionRow(
                kodeBarang = "A02",
                namaBarang = "Air Mineral",
                stokAkhir = 3,
                stokMin = 10,
                satuan = "DUS",
                hargaBeli = 35_000L,
                pemasok = "PT Tirta",
                suggestedQty = 7
            )
        )
        val remaining = InventoryStockRules.unreceivedSuggestions(suggestions, waiting)
        assertEquals(listOf("A02"), remaining.map { it.kodeBarang })
    }

    @Test
    fun filterAndSortCatalog_supportsNumericLessThanAndGreaterThan() {
        val withNegative = sampleCatalog + MasterItemEntity(
            id = "A05", sku = "A05", name = "Snack Minus", category = "Snack", groupName = "Camilan",
            price = 5000L, cost = 3500L, stock = -2, minStock = 5, unit = "PCS", rack = "R4",
            supplier = "PT Snack", itemType = "B", isConsignment = false, isActive = true
        )

        val ltFive = InventoryStockFilterState(stockLessThan = 5)
        assertTrue(ltFive.hasLocalOnlyFilter)
        assertEquals(1, ltFive.activeCount)
        assertEquals(
            listOf("A02", "A01", "A05"),
            InventoryStockRules.filterAndSortCatalog(withNegative, "", ltFive).map { it.kodeBarang }
        )

        val ltZero = InventoryStockFilterState(stockLessThan = 0)
        assertEquals(
            listOf("A05"),
            InventoryStockRules.filterAndSortCatalog(withNegative, "", ltZero).map { it.kodeBarang }
        )

        val gtThree = InventoryStockFilterState(stockGreaterThan = 3)
        assertEquals(1, gtThree.activeCount)
        assertEquals(
            listOf("A03"),
            InventoryStockRules.filterAndSortCatalog(withNegative, "", gtThree).map { it.kodeBarang }
        )

        val between = InventoryStockFilterState(stockGreaterThan = 0, stockLessThan = 10)
        assertEquals(2, between.activeCount)
        assertEquals(
            listOf("A02"),
            InventoryStockRules.filterAndSortCatalog(withNegative, "", between).map { it.kodeBarang }
        )
    }

    @Test
    fun restockSuggestions_supportsGroupStockRangeAndStockSorting() {
        val catalogByCode = sampleCatalog.associateBy { it.id.uppercase() }
        val suggestions = listOf(
            LowStockSuggestionRow(kodeBarang = "A01", namaBarang = "Beras Premium", stokAkhir = 0, stokMin = 5, satuan = "SAK", hargaBeli = 65_000L, pemasok = "PT Pangan", suggestedQty = 5),
            LowStockSuggestionRow(kodeBarang = "A02", namaBarang = "Air Mineral", stokAkhir = 3, stokMin = 10, satuan = "DUS", hargaBeli = 35_000L, pemasok = "PT Tirta", suggestedQty = 7),
            LowStockSuggestionRow(kodeBarang = "A03", namaBarang = "Gula Pasir", stokAkhir = -4, stokMin = 10, satuan = "KG", hargaBeli = 15_000L, pemasok = "PT Manis", suggestedQty = 14)
        )

        val byGroup = InventoryStockRules.filterAndSortRestockSuggestions(
            suggestions = suggestions,
            supplierFilter = "Semua",
            query = "",
            sortOption = com.example.ui.screens.RestockSortOption.NAME_ASC,
            groupFilter = "Pokok",
            catalogByCode = catalogByCode
        )
        assertEquals(listOf("A01", "A03"), byGroup.map { it.kodeBarang })

        val byStockRange = InventoryStockRules.filterAndSortRestockSuggestions(
            suggestions = suggestions,
            supplierFilter = "Semua",
            query = "",
            sortOption = com.example.ui.screens.RestockSortOption.STOCK_ASC,
            stockLessThan = 3,
            stockGreaterThan = -5,
            catalogByCode = catalogByCode
        )
        assertEquals(listOf("A03", "A01"), byStockRange.map { it.kodeBarang })

        val byStockDesc = InventoryStockRules.filterAndSortRestockSuggestions(
            suggestions = suggestions,
            supplierFilter = "Semua",
            query = "",
            sortOption = com.example.ui.screens.RestockSortOption.STOCK_DESC,
            catalogByCode = catalogByCode
        )
        assertEquals(listOf("A02", "A01", "A03"), byStockDesc.map { it.kodeBarang })

        val byNameDesc = InventoryStockRules.filterAndSortRestockSuggestions(
            suggestions = suggestions,
            supplierFilter = "Semua",
            query = "",
            sortOption = com.example.ui.screens.RestockSortOption.NAME_DESC,
            catalogByCode = catalogByCode
        )
        assertEquals(listOf("A03", "A01", "A02"), byNameDesc.map { it.kodeBarang })

        val filterState = com.example.ui.screens.RestockFilterState(
            supplier = "PT Pangan",
            groupName = "Pokok",
            stockLessThan = 5,
            sort = com.example.ui.screens.RestockSortOption.STOCK_ASC
        )
        assertEquals(4, filterState.activeCount)
    }
}
