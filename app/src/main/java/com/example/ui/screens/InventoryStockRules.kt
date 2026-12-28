package com.example.ui.screens

import com.example.data.GudangStockCacheEntity
import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.StockPolicy
import com.example.data.api.GudangStockRow
import com.example.data.api.InventoryOverviewSummary
import com.example.data.api.InventoryStockSort
import com.example.data.api.InventoryStockStatusFilter
import com.example.data.api.LowStockSuggestionRow

internal const val INVENTORY_LOCAL_PAGE_SIZE = 50

internal data class WarehouseKpiSnapshot(
    val totalSkuCount: Int = 0,
    val outOfStockCount: Int = 0,
    val lowStockCount: Int = 0
)

internal data class InventoryStockFilterState(
    val gudang: String = "Semua",
    val sort: InventoryStockSort = InventoryStockSort.NAME_ASC,
    val status: InventoryStockStatusFilter = InventoryStockStatusFilter.ALL,
    val stockLessThan: Int? = null,
    val stockGreaterThan: Int? = null,
    val category: String = "Semua",
    val groupName: String = "Semua",
    val unit: String = "Semua",
    val rack: String = "Semua",
    val supplier: String = "Semua",
    val itemType: String = "Semua",
    val consignment: String = "Semua",
    val activeStatus: String = "Semua"
) {
    val activeCount: Int
        get() = listOf(
            gudang != "Semua",
            sort != InventoryStockSort.NAME_ASC,
            status != InventoryStockStatusFilter.ALL,
            stockLessThan != null,
            stockGreaterThan != null,
            category != "Semua",
            groupName != "Semua",
            unit != "Semua",
            rack != "Semua",
            supplier != "Semua",
            itemType != "Semua",
            consignment != "Semua",
            activeStatus != "Semua"
        ).count { it }

    val hasLocalOnlyFilter: Boolean
        get() = status != InventoryStockStatusFilter.ALL ||
            stockLessThan != null ||
            stockGreaterThan != null ||
            category != "Semua" ||
            groupName != "Semua" ||
            unit != "Semua" ||
            rack != "Semua" ||
            supplier != "Semua" ||
            itemType != "Semua" ||
            consignment != "Semua" ||
            activeStatus != "Semua"

    fun warehouseCodeOrNull(): String? =
        gudang.takeIf { it != "Semua" }?.substringBefore(" - ")?.trim()?.takeIf { it.isNotEmpty() }
}

internal object InventoryStockRules {
    /**
     * Label sumber data jujur untuk ringkasan Inventori.
     */
    fun summarySourceLabel(summary: InventoryOverviewSummary): String = when {
        !summary.fromServer -> "Lokal"
        summary.assetValueUsesLocalFallback || summary.outOfStockUsesLocal -> "Hybrid"
        else -> "Server"
    }

    /**
     * Konversi satu item katalog lokal ke baris tampilan stok gudang yang bersih.
     */
    fun toGudangStockRow(item: MasterItemEntity, defaultWarehouseLabel: String = ""): GudangStockRow {
        return GudangStockRow(
            kodeBarang = item.id,
            namaBarang = item.name,
            kodeGudang = defaultWarehouseLabel,
            stokAkhir = item.stock.toDouble(),
            satuan = item.unit.ifBlank { "PCS" }
        )
    }

    /**
     * Menggabungkan seluruh katalog Master lokal dengan cache stok per gudang Room
     * (`gudang_stock_cache`) agar ribuan SKU tampil instan dan akurat per gudang.
     */
    fun mergeCatalogWithWarehouseCache(
        catalogItems: List<MasterItemEntity>,
        cacheRows: List<GudangStockCacheEntity>,
        fallbackServerRows: List<GudangStockRow> = emptyList(),
        selectedWarehouseCode: String? = null,
        selectedWarehouseLabel: String = "",
        cacheCompleted: Boolean = false
    ): List<GudangStockRow> {
        val whCodeNorm = selectedWarehouseCode?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
        val useCache = cacheRows.isNotEmpty()

        // Bangun indeks cepat per SKU dari Room cache (atau fallback baris server bila cache masih kosong)
        val totalByCode = if (useCache) HashMap<String, Double>(catalogItems.size) else null
        val whLabelByCode = if (useCache) HashMap<String, String>(catalogItems.size) else null
        val whCountByCode = if (useCache && whCodeNorm == null) HashMap<String, Int>(catalogItems.size) else null
        val specificWhByCode = if (useCache && whCodeNorm != null) HashMap<String, GudangStockCacheEntity>(catalogItems.size) else null
        val unitByCode = if (useCache) HashMap<String, String>(catalogItems.size) else null

        if (useCache) {
            if (whCodeNorm != null) {
                for (c in cacheRows) {
                    if (c.kodeGudang.equals(whCodeNorm, ignoreCase = true)) {
                        specificWhByCode!![c.kodeBarang] = c
                    }
                }
            } else {
                for (c in cacheRows) {
                    val key = c.kodeBarang
                    totalByCode!![key] = (totalByCode[key] ?: 0.0) + c.stokAkhir
                    val count = (whCountByCode!![key] ?: 0) + 1
                    whCountByCode[key] = count
                    if (count == 1) {
                        whLabelByCode!![key] = c.warehouseLabel.ifBlank { c.kodeGudang }
                        if (c.satuan.isNotBlank()) unitByCode!![key] = c.satuan
                    } else {
                        whLabelByCode!![key] = "$count Gudang"
                    }
                }
            }
        }

        val fallbackByCode = if (!useCache && fallbackServerRows.isNotEmpty()) {
            val map = HashMap<String, GudangStockRow>(fallbackServerRows.size)
            fallbackServerRows.forEach { row ->
                val key = row.kodeBarang.trim().uppercase()
                if (key.isNotEmpty()) map[key] = row
            }
            map
        } else null

        val result = ArrayList<GudangStockRow>(maxOf(catalogItems.size, cacheRows.size))
        val seenCodes = HashSet<String>(maxOf(catalogItems.size, 64))

        for (item in catalogItems) {
            val key = item.id.trim().uppercase()
            if (key.isEmpty() || !seenCodes.add(key)) continue

            val row = when {
                useCache && whCodeNorm != null -> {
                    val hit = specificWhByCode!![key]
                    if (hit != null) {
                        GudangStockRow(
                            kodeBarang = item.id,
                            namaBarang = item.name.ifBlank { hit.namaBarang },
                            kodeGudang = hit.warehouseLabel.ifBlank { selectedWarehouseLabel.ifBlank { whCodeNorm } },
                            stokAkhir = hit.stokAkhir,
                            satuan = item.unit.ifBlank { hit.satuan.ifBlank { "PCS" } }
                        )
                    } else {
                        GudangStockRow(
                            kodeBarang = item.id,
                            namaBarang = item.name,
                            kodeGudang = selectedWarehouseLabel.ifBlank { whCodeNorm },
                            stokAkhir = if (cacheCompleted) 0.0 else item.stock.toDouble(),
                            satuan = item.unit.ifBlank { "PCS" }
                        )
                    }
                }
                useCache -> {
                    val cachedTotal = totalByCode!![key]
                    if (cachedTotal != null) {
                        GudangStockRow(
                            kodeBarang = item.id,
                            namaBarang = item.name,
                            kodeGudang = whLabelByCode?.get(key).orEmpty(),
                            stokAkhir = cachedTotal,
                            satuan = item.unit.ifBlank { unitByCode?.get(key).orEmpty().ifBlank { "PCS" } }
                        )
                    } else {
                        toGudangStockRow(item, "")
                    }
                }
                fallbackByCode != null -> {
                    val hit = fallbackByCode[key]
                    if (hit != null) {
                        GudangStockRow(
                            kodeBarang = item.id,
                            namaBarang = item.name.ifBlank { hit.namaBarang },
                            kodeGudang = hit.kodeGudang,
                            stokAkhir = hit.stokAkhir,
                            satuan = item.unit.ifBlank { hit.satuan.ifBlank { "PCS" } }
                        )
                    } else {
                        toGudangStockRow(item, selectedWarehouseLabel)
                    }
                }
                else -> toGudangStockRow(item, selectedWarehouseLabel)
            }
            result.add(row)
        }

        // Tambahkan baris server/cache yang belum ada di Master lokal (agar tidak ada item hilang)
        if (useCache) {
            val source = if (whCodeNorm != null) specificWhByCode!!.values else cacheRows
            for (c in source) {
                if (seenCodes.add(c.kodeBarang)) {
                    val stok = if (whCodeNorm != null) c.stokAkhir else (totalByCode?.get(c.kodeBarang) ?: c.stokAkhir)
                    val whLabel = if (whCodeNorm != null) {
                        c.warehouseLabel.ifBlank { selectedWarehouseLabel.ifBlank { c.kodeGudang } }
                    } else {
                        whLabelByCode?.get(c.kodeBarang).orEmpty().ifBlank { c.warehouseLabel }
                    }
                    result.add(
                        GudangStockRow(
                            kodeBarang = c.kodeBarang,
                            namaBarang = c.namaBarang.ifBlank { c.kodeBarang },
                            kodeGudang = whLabel,
                            stokAkhir = stok,
                            satuan = c.satuan.ifBlank { "PCS" }
                        )
                    )
                }
            }
        } else if (fallbackServerRows.isNotEmpty()) {
            for (row in fallbackServerRows) {
                val key = row.kodeBarang.trim().uppercase()
                if (key.isNotEmpty() && seenCodes.add(key)) {
                    result.add(row)
                }
            }
        }

        return result
    }

    /**
     * Menyaring dan mengurutkan seluruh baris gabungan (Master + cache gudang) di memori
     * sehingga pencarian, filter atribut, dan Select All ribuan item berlangsung instan.
     */
    fun filterAndSortMergedRows(
        mergedRows: List<GudangStockRow>,
        catalogByCode: Map<String, MasterItemEntity>,
        query: String,
        filter: InventoryStockFilterState
    ): List<GudangStockRow> {
        val q = query.trim().lowercase()
        val filtered = mergedRows.filter { row ->
            val item = catalogByCode[row.kodeBarang.trim().uppercase()]
            val stockInt = row.stokAkhir.toInt()
            val isService = item != null && StockPolicy.isService(item)
            val minStock = item?.minStock ?: 0

            val statusOk = when (filter.status) {
                InventoryStockStatusFilter.ALL -> true
                InventoryStockStatusFilter.OUT_OF_STOCK -> !isService && stockInt <= 0
                InventoryStockStatusFilter.LOW_STOCK -> !isService && stockInt > 0 && minStock > 0 && stockInt <= minStock
                InventoryStockStatusFilter.SAFE -> !isService && stockInt > 0 && (minStock <= 0 || stockInt > minStock)
            }
            if (!statusOk) return@filter false

            val lessThan = filter.stockLessThan
            if (lessThan != null && (isService || row.stokAkhir >= lessThan)) return@filter false

            val greaterThan = filter.stockGreaterThan
            if (greaterThan != null && (isService || row.stokAkhir <= greaterThan)) return@filter false

            if (item != null) {
                if (filter.category != "Semua" && !item.category.equals(filter.category, ignoreCase = true)) return@filter false
                if (filter.groupName != "Semua" && !item.groupName.equals(filter.groupName, ignoreCase = true)) return@filter false
                if (filter.unit != "Semua" && !item.unit.equals(filter.unit, ignoreCase = true) && !row.satuan.equals(filter.unit, ignoreCase = true)) return@filter false
                if (filter.rack != "Semua" && !item.rack.equals(filter.rack, ignoreCase = true)) return@filter false
                if (filter.supplier != "Semua" && !item.supplier.equals(filter.supplier, ignoreCase = true)) return@filter false
                if (filter.itemType != "Semua" && !item.itemType.equals(filter.itemType, ignoreCase = true)) return@filter false
                when (filter.consignment) {
                    "Ya" -> if (!item.isConsignment) return@filter false
                    "Tidak" -> if (item.isConsignment) return@filter false
                }
                when (filter.activeStatus) {
                    "Aktif" -> if (!item.isActive) return@filter false
                    "Nonaktif" -> if (item.isActive) return@filter false
                }
            } else {
                if (filter.unit != "Semua" && !row.satuan.equals(filter.unit, ignoreCase = true)) return@filter false
                if (filter.category != "Semua" || filter.groupName != "Semua" || filter.rack != "Semua" ||
                    filter.supplier != "Semua" || filter.itemType != "Semua" ||
                    filter.consignment != "Semua" || filter.activeStatus != "Semua"
                ) {
                    return@filter false
                }
            }

            if (q.isEmpty()) return@filter true
            row.kodeBarang.lowercase().contains(q) ||
                row.namaBarang.lowercase().contains(q) ||
                row.kodeGudang.lowercase().contains(q) ||
                (item != null && (
                    item.sku.lowercase().contains(q) ||
                        item.alias.lowercase().contains(q) ||
                        item.rack.lowercase().contains(q) ||
                        item.category.lowercase().contains(q) ||
                        item.groupName.lowercase().contains(q) ||
                        item.supplier.lowercase().contains(q)
                    ))
        }

        return when (filter.sort) {
            InventoryStockSort.NAME_ASC -> filtered.sortedBy { it.namaBarang.lowercase() }
            InventoryStockSort.STOCK_ASC -> filtered.sortedWith(compareBy<GudangStockRow> { it.stokAkhir }.thenBy { it.namaBarang.lowercase() })
            InventoryStockSort.STOCK_DESC -> filtered.sortedWith(compareByDescending<GudangStockRow> { it.stokAkhir }.thenBy { it.namaBarang.lowercase() })
        }
    }

    /**
     * Menghitung ringkasan KPI operasional gudang (tanpa nominal harga/rupiah).
     */
    fun computeWarehouseKpi(
        mergedRows: List<GudangStockRow>,
        catalogByCode: Map<String, MasterItemEntity>
    ): WarehouseKpiSnapshot {
        var outCount = 0
        var lowCount = 0
        for (row in mergedRows) {
            val item = catalogByCode[row.kodeBarang.trim().uppercase()]
            if (item != null && StockPolicy.isService(item)) continue
            val stockInt = row.stokAkhir.toInt()
            val minStock = item?.minStock ?: 0
            when {
                stockInt <= 0 -> outCount++
                minStock > 0 && stockInt <= minStock -> lowCount++
            }
        }
        return WarehouseKpiSnapshot(
            totalSkuCount = mergedRows.size,
            outOfStockCount = outCount,
            lowStockCount = lowCount
        )
    }

    /**
     * Overload kompatibel untuk penyaringan dasar status & urutan.
     */
    fun filterAndSortCatalog(
        catalogItems: List<MasterItemEntity>,
        query: String,
        statusFilter: InventoryStockStatusFilter,
        sort: InventoryStockSort,
        defaultWarehouseLabel: String = ""
    ): List<GudangStockRow> = filterAndSortCatalog(
        catalogItems = catalogItems,
        query = query,
        filter = InventoryStockFilterState(status = statusFilter, sort = sort),
        defaultWarehouseLabel = defaultWarehouseLabel
    )

    /**
     * Menyaring dan mengurutkan seluruh katalog lokal dengan filter setara Master Data
     * untuk fallback anti-kosong maupun filter atribut/status yang belum didukung server.
     */
    fun filterAndSortCatalog(
        catalogItems: List<MasterItemEntity>,
        query: String,
        filter: InventoryStockFilterState,
        defaultWarehouseLabel: String = ""
    ): List<GudangStockRow> {
        val merged = catalogItems.map { toGudangStockRow(it, defaultWarehouseLabel) }
        val byCode = catalogItems.associateBy { it.id.trim().uppercase() }
        return filterAndSortMergedRows(merged, byCode, query, filter)
    }

    /**
     * PO yang masih terbuka / menunggu diterima (bukan status Diterima).
     */
    fun waitingPurchaseOrders(purchaseOrders: List<PurchaseOrderEntity>): List<PurchaseOrderEntity> {
        return purchaseOrders
            .filter { !it.status.equals("Diterima", ignoreCase = true) }
            .sortedByDescending { it.dateIso }
    }

    /**
     * Menyaring saran restok agar barang yang sudah ada di PO terbuka tidak didobel-pesan.
     */
    fun unreceivedSuggestions(
        suggestions: List<LowStockSuggestionRow>,
        waitingPos: List<PurchaseOrderEntity>
    ): List<LowStockSuggestionRow> {
        if (waitingPos.isEmpty() || suggestions.isEmpty()) return suggestions
        val orderedTokens = HashSet<String>()
        waitingPos.forEach { po ->
            po.lineItems.forEach { line ->
                val clean = line.name.trim().lowercase()
                if (clean.isNotEmpty()) orderedTokens.add(clean)
            }
        }
        if (orderedTokens.isEmpty()) return suggestions
        return suggestions.filterNot { row ->
            val code = row.kodeBarang.trim().lowercase()
            val name = row.namaBarang.trim().lowercase()
            (code.isNotEmpty() && code in orderedTokens) ||
                (name.isNotEmpty() && name in orderedTokens)
        }
    }

    /**
     * Memperkaya saran restok dari server dengan data Master lokal (terutama Pemasok,
     * satuan, stok minimum, dan harga beli bila server mengembalikan kosong / "-").
     */
    fun enrichSuggestionsWithCatalog(
        suggestions: List<LowStockSuggestionRow>,
        catalogByCode: Map<String, MasterItemEntity>
    ): List<LowStockSuggestionRow> {
        if (suggestions.isEmpty() || catalogByCode.isEmpty()) return suggestions
        return suggestions.map { row ->
            val matched = catalogByCode[row.kodeBarang.trim().uppercase()] ?: return@map row
            val rawSupplier = row.pemasok.trim()
            val enrichedSupplier = if (rawSupplier.isBlank() || rawSupplier == "-") {
                matched.supplier.trim().takeIf { it.isNotEmpty() && it != "-" } ?: "-"
            } else rawSupplier
            val enrichedUnit = row.satuan.trim().ifBlank { matched.unit.ifBlank { "PCS" } }
            val enrichedMin = if (row.stokMin > 0) row.stokMin else matched.minStock.coerceAtLeast(0)
            val enrichedCost = if (row.hargaBeli > 0L) row.hargaBeli else matched.cost.coerceAtLeast(0L)
            if (enrichedSupplier == row.pemasok && enrichedUnit == row.satuan && enrichedMin == row.stokMin && enrichedCost == row.hargaBeli) {
                row
            } else {
                row.copy(
                    pemasok = enrichedSupplier,
                    satuan = enrichedUnit,
                    stokMin = enrichedMin,
                    hargaBeli = enrichedCost
                )
            }
        }
    }

    fun effectiveOrderQty(row: LowStockSuggestionRow, overrideQtyByCode: Map<String, Int>): Int =
        (overrideQtyByCode[row.kodeBarang] ?: row.suggestedQty).coerceAtLeast(1)

    /**
     * Menyaring dan mengurutkan saran restok secara ringan di memori dengan filter pemasok,
     * kelompok, rentang stok (< / >), pencarian, dan opsi urut lengkap.
     */
    fun filterAndSortRestockSuggestions(
        suggestions: List<LowStockSuggestionRow>,
        supplierFilter: String,
        query: String,
        sortOption: RestockSortOption,
        overrideQtyByCode: Map<String, Int> = emptyMap(),
        groupFilter: String = "Semua",
        stockLessThan: Int? = null,
        stockGreaterThan: Int? = null,
        catalogByCode: Map<String, MasterItemEntity> = emptyMap()
    ): List<LowStockSuggestionRow> {
        val q = query.trim().lowercase()
        val filtered = suggestions.filter { row ->
            val supplierOk = supplierFilter == "Semua" || when (supplierFilter) {
                "Tanpa Pemasok" -> row.pemasok.isBlank() || row.pemasok == "-"
                else -> row.pemasok.equals(supplierFilter, ignoreCase = true)
            }
            if (!supplierOk) return@filter false

            val item = catalogByCode[row.kodeBarang.trim().uppercase()]
            if (groupFilter != "Semua") {
                val rowGroup = item?.groupName?.trim().orEmpty()
                val groupOk = when (groupFilter) {
                    "Tanpa Kelompok" -> rowGroup.isBlank() || rowGroup == "-"
                    else -> rowGroup.equals(groupFilter, ignoreCase = true)
                }
                if (!groupOk) return@filter false
            }

            if (stockLessThan != null && row.stokAkhir >= stockLessThan) return@filter false
            if (stockGreaterThan != null && row.stokAkhir <= stockGreaterThan) return@filter false

            if (q.isEmpty()) return@filter true
            row.kodeBarang.lowercase().contains(q) ||
                row.namaBarang.lowercase().contains(q) ||
                row.pemasok.lowercase().contains(q) ||
                (item != null && item.groupName.lowercase().contains(q))
        }
        return when (sortOption) {
            RestockSortOption.CRITICAL -> filtered.sortedWith(
                compareBy<LowStockSuggestionRow> { row ->
                    when {
                        row.stokAkhir < 0 -> 0
                        row.stokAkhir == 0 -> 1
                        else -> 2
                    }
                }.thenByDescending { row ->
                    (row.stokMin - row.stokAkhir).coerceAtLeast(0)
                }.thenBy { it.stokAkhir }
                    .thenBy { it.namaBarang.lowercase() }
            )
            RestockSortOption.NAME_ASC -> filtered.sortedBy { it.namaBarang.lowercase() }
            RestockSortOption.NAME_DESC -> filtered.sortedByDescending { it.namaBarang.lowercase() }
            RestockSortOption.STOCK_ASC -> filtered.sortedWith(
                compareBy<LowStockSuggestionRow> { it.stokAkhir }.thenBy { it.namaBarang.lowercase() }
            )
            RestockSortOption.STOCK_DESC -> filtered.sortedWith(
                compareByDescending<LowStockSuggestionRow> { it.stokAkhir }.thenBy { it.namaBarang.lowercase() }
            )
            RestockSortOption.ORDER_QTY_DESC -> filtered.sortedWith(
                compareByDescending<LowStockSuggestionRow> { effectiveOrderQty(it, overrideQtyByCode) }
                    .thenBy { it.namaBarang.lowercase() }
            )
            RestockSortOption.SUPPLIER_ASC -> filtered.sortedWith(
                compareBy<LowStockSuggestionRow> { row ->
                    val sup = row.pemasok.trim()
                    if (sup.isBlank() || sup == "-") "zzzzzz" else sup.lowercase()
                }.thenBy { it.namaBarang.lowercase() }
            )
        }
    }
}

internal data class RestockFilterState(
    val supplier: String = "Semua",
    val groupName: String = "Semua",
    val stockLessThan: Int? = null,
    val stockGreaterThan: Int? = null,
    val sort: RestockSortOption = RestockSortOption.CRITICAL
) {
    val activeCount: Int
        get() = listOf(
            supplier != "Semua",
            groupName != "Semua",
            stockLessThan != null,
            stockGreaterThan != null,
            sort != RestockSortOption.CRITICAL
        ).count { it }
}

internal enum class RestockSortOption(val label: String) {
    CRITICAL("Paling kritis"),
    NAME_ASC("Nama A-Z"),
    NAME_DESC("Nama Z-A"),
    STOCK_ASC("Stok terkecil"),
    STOCK_DESC("Stok terbesar"),
    ORDER_QTY_DESC("Qty order terbanyak"),
    SUPPLIER_ASC("Pemasok")
}
