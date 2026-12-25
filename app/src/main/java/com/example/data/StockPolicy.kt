package com.example.data

/**
 * Aturan stok terpadu untuk seluruh aplikasi BackOffice.
 * Menghilangkan batas angka tetap (mis. 6 / 10 / 12 / 40) agar setiap status stok
 * mengikuti jenis barang dan batas Stok Min / Stok Maks aktual dari server.
 */
enum class StockStatus {
    SERVICE,       // Jasa / non-stok — tidak dihitung sebagai Habis/Menipis/Over
    OUT_OF_STOCK,  // Stok <= 0 (termasuk minus)
    LOW_STOCK,     // Aktif, non-jasa, stok > 0, minStock > 0, dan stok <= minStock
    OVER_STOCK,    // Aktif, non-jasa, maxStock > 0, dan stok > maxStock
    AVAILABLE      // Stok aman (> 0 dan tidak menipis)
}

object StockPolicy {

    fun isService(item: MasterItemEntity): Boolean =
        item.itemType.equals("Jasa", ignoreCase = true)

    fun isTrackable(item: MasterItemEntity): Boolean =
        item.isActive && !isService(item)

    fun classify(item: MasterItemEntity): StockStatus {
        if (isService(item)) return StockStatus.SERVICE
        if (item.stock <= 0) return StockStatus.OUT_OF_STOCK
        if (item.minStock > 0 && item.stock <= item.minStock) return StockStatus.LOW_STOCK
        if (item.maxStock > 0 && item.stock > item.maxStock) return StockStatus.OVER_STOCK
        return StockStatus.AVAILABLE
    }

    fun isOutOfStock(item: MasterItemEntity): Boolean =
        !isService(item) && item.stock <= 0

    fun isLowStock(item: MasterItemEntity): Boolean =
        isTrackable(item) && item.stock > 0 && item.minStock > 0 && item.stock <= item.minStock

    fun isNeedsReorder(item: MasterItemEntity): Boolean =
        isTrackable(item) && (item.stock <= 0 || (item.minStock > 0 && item.stock <= item.minStock))

    fun isOverStock(item: MasterItemEntity): Boolean =
        isTrackable(item) && item.maxStock > 0 && item.stock > item.maxStock

    fun isAvailable(item: MasterItemEntity): Boolean = when (classify(item)) {
        StockStatus.AVAILABLE, StockStatus.OVER_STOCK, StockStatus.SERVICE -> true
        StockStatus.OUT_OF_STOCK, StockStatus.LOW_STOCK -> false
    }

    fun matchesStockFilter(item: MasterItemEntity, filter: String): Boolean = when (filter) {
        "Tersedia" -> isAvailable(item)
        "Menipis" -> isLowStock(item)
        "Habis" -> isOutOfStock(item)
        "Perlu Restok" -> isNeedsReorder(item)
        "Over Stok" -> isOverStock(item)
        else -> true
    }

    /**
     * Saran kuantitas pemesanan ulang logis:
     * - Jika maxStock > minStock, target pengisian adalah maxStock.
     * - Jika maxStock belum diatur, target adalah max(minStock * 2, 10).
     * - Saran minimal 1 unit.
     */
    fun suggestedReorderQty(item: MasterItemEntity): Int {
        val target = when {
            item.maxStock > item.minStock && item.maxStock > 0 -> item.maxStock
            item.minStock > 0 -> maxOf(item.minStock * 2, 10)
            else -> 10
        }
        return (target - item.stock.coerceAtLeast(0)).coerceAtLeast(1)
    }

    /**
     * Kuantitas awal saat produk ditambahkan massal ke draft pembelian:
     * - Pakai saran reorder jika stok butuh restok atau item punya nilai reorderQty > 0.
     * - Selain itu default 1 unit agar pengguna tidak perlu menghapus jumlah besar satu per satu.
     */
    fun defaultPurchaseQty(item: MasterItemEntity): Int = when {
        isNeedsReorder(item) -> suggestedReorderQty(item)
        item.reorderQty > 0 -> item.reorderQty.coerceAtMost(500)
        else -> 1
    }

    fun badgeLabel(item: MasterItemEntity): String = when (classify(item)) {
        StockStatus.SERVICE -> "Jasa"
        StockStatus.OUT_OF_STOCK -> if (item.stock < 0) "Minus (${item.stock})" else "Habis"
        StockStatus.LOW_STOCK -> "Menipis (${item.stock}/${item.minStock})"
        StockStatus.OVER_STOCK -> "Over (${item.stock}/${item.maxStock})"
        StockStatus.AVAILABLE -> "Stok ${item.stock}"
    }
}
