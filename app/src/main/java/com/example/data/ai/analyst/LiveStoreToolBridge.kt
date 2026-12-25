package com.example.data.ai.analyst

import org.json.JSONObject

/**
 * Jembatan baca-saja (read-only) ke server toko secara langsung saat online,
 * sehingga Asisten AI bisa mengambil angka penjualan hari ini, stok gudang,
 * kartu stok, pengingat jatuh tempo, hutang pemasok, serta promo aktif terbaru.
 */
interface LiveStoreToolBridge {
    suspend fun fetchLiveStoreSummary(
        periodKey: String,
        customFromIso: String? = null,
        customToIso: String? = null
    ): JSONObject

    suspend fun fetchLiveStoreReminders(): JSONObject

    suspend fun fetchLiveWarehouseStockAndCard(
        warehouse: String? = null,
        query: String? = null,
        itemCode: String? = null
    ): JSONObject

    suspend fun fetchLiveFinanceAndPromos(
        supplierQuery: String? = null
    ): JSONObject
}
