package com.example.data.api

import com.example.data.MasterItemEntity
import kotlin.math.floor
import kotlin.math.roundToLong

data class ReturnDetailLine(
    val kodeBarang: String,
    val namaBarang: String,
    val qty: Double,
    val satuan: String = "",
    val harga: Long = 0L,
    val subtotal: Long = 0L
)

data class ReturnDetailData(
    val returnNo: String,
    val returnType: String,
    val refNo: String,
    val partyName: String,
    val dateIso: String,
    val settlementMethod: String,
    val reason: String,
    val status: String,
    val total: Long,
    val items: List<ReturnDetailLine>
)

data class ReturnSubmitResponse(
    val returnNo: String = "",
    val refNo: String = "",
    val totalReturn: Long = 0L,
    val settlementMethod: String = "",
    val stockUpdatedCount: Int = 0,
    val balanceAdjusted: Long = 0L
)

object BundleAndReturnRules {
    val SALE_REFUND_METHODS: List<String> = listOf(
        "Tunai",
        "Potong Piutang",
        "Saldo Pelanggan",
        "Tukar Barang"
    )

    val PURCHASE_SETTLEMENT_METHODS: List<String> = listOf(
        "Potong Hutang",
        "Refund Tunai",
        "Saldo Pemasok",
        "Tukar Barang"
    )

    fun isBundleType(itemType: String?): Boolean {
        val t = itemType?.trim().orEmpty()
        return t.equals("Barang Gabungan", ignoreCase = true) ||
            t.contains("gabungan", ignoreCase = true) ||
            t.contains("bundle", ignoreCase = true)
    }

    /**
     * Memperkaya komponen paket dari server dengan fallback katalog lokal
     * bila field opsional belum terisi.
     */
    fun enrichComponent(
        raw: BundleComponentRow,
        catalogById: Map<String, MasterItemEntity>
    ): BundleComponentRow {
        val cat = catalogById[raw.kodeBarang]
        val qty = if (raw.jml.isFinite()) raw.jml.coerceAtLeast(0.0) else 0.0
        val satuan = raw.satuan.ifBlank { cat?.unit.orEmpty() }
        val nama = raw.namaBarang.ifBlank { cat?.name.orEmpty().ifBlank { raw.kodeBarang } }
        val jenis = raw.jenis.ifBlank { cat?.itemType.orEmpty() }
        val hrgBeli = if (raw.hrgBeli > 0L) raw.hrgBeli else (cat?.cost ?: 0L)
        val rawStok = if (raw.stok.isFinite()) raw.stok else 0.0
        val stok = if (rawStok != 0.0 || cat == null) rawStok else cat.stock.toDouble()
        val calcSub = hrgBeli * qty
        val subtotalHpp = if (raw.subtotalHpp > 0L) raw.subtotalHpp else if (calcSub.isFinite()) calcSub.roundToLong() else 0L
        val maxPkg = if (qty > 0.0) {
            val ratio = stok.coerceAtLeast(0.0) / qty
            if (ratio.isFinite()) floor(ratio).toInt().coerceAtLeast(0) else 0
        } else 0
        return raw.copy(
            namaBarang = nama,
            satuan = satuan,
            hrgBeli = hrgBeli,
            stok = stok,
            subtotalHpp = subtotalHpp,
            maxPackages = maxPkg,
            jenis = jenis
        )
    }

    /**
     * Menghitung ringkasan HPP, laba/margin, dan kapasitas rakit paket beserta komponen penghambat.
     */
    fun computeSummary(
        components: List<BundleComponentRow>,
        hargaJual: Long,
        catalogById: Map<String, MasterItemEntity>
    ): Pair<List<BundleComponentRow>, BundleSummary> {
        if (components.isEmpty()) {
            return emptyList<BundleComponentRow>() to BundleSummary(
                componentCount = 0,
                totalEstimatedHpp = 0L,
                hargaJual = hargaJual,
                estimatedProfit = hargaJual,
                estimatedMarginPercent = 0.0,
                effectiveBundleStock = 0
            )
        }
        val enriched = components.map { enrichComponent(it, catalogById) }
        val minPkg = enriched.minOfOrNull { it.maxPackages } ?: 0
        val bottleneck = enriched.minByOrNull { it.maxPackages }
        val withFlags = enriched.map { row ->
            row.copy(isStockBottleneck = bottleneck != null && row.kodeBarang == bottleneck.kodeBarang)
        }
        val totalHpp = withFlags.sumOf { it.subtotalHpp }
        val profit = hargaJual - totalHpp
        val marginPct = if (hargaJual > 0L) {
            (profit.toDouble() / hargaJual.toDouble()) * 100.0
        } else 0.0

        val summary = BundleSummary(
            componentCount = withFlags.size,
            totalEstimatedHpp = totalHpp,
            hargaJual = hargaJual,
            estimatedProfit = profit,
            estimatedMarginPercent = marginPct,
            effectiveBundleStock = minPkg,
            bottleneckKode = bottleneck?.kodeBarang.orEmpty(),
            bottleneckNama = bottleneck?.namaBarang.orEmpty()
        )
        return withFlags to summary
    }

    /**
     * Validasi daftar komponen sebelum dikirim ke PUT /api/master/items/{kode}/bundle.
     */
    fun validateBundleComponents(
        parentCode: String,
        components: List<BundleComponentRow>,
        catalogById: Map<String, MasterItemEntity>
    ): String? {
        if (components.isEmpty()) {
            return "Tambahkan minimal 1 komponen barang sebelum menyimpan."
        }
        val seen = mutableSetOf<String>()
        for (c in components) {
            val code = c.kodeBarang.trim()
            if (code.isBlank()) return "Terdapat baris komponen tanpa kode barang."
            if (code.equals(parentCode.trim(), ignoreCase = true)) {
                return "Paket tidak boleh berisi dirinya sendiri ($code)."
            }
            if (!seen.add(code.lowercase())) {
                return "Komponen duplikat terdeteksi: $code."
            }
            if (c.jml <= 0.0) {
                return "Qty komponen ${c.namaBarang.ifBlank { code }} harus lebih dari 0."
            }
            val itemType = c.jenis.ifBlank { catalogById[code]?.itemType.orEmpty() }
            if (isBundleType(itemType)) {
                return "Barang Gabungan (${c.namaBarang.ifBlank { code }}) tidak boleh dijadikan komponen paket lain."
            }
        }
        return null
    }

    fun isReturnSalesId(id: String): Boolean {
        val u = id.trim().uppercase()
        return u.startsWith("TR") || u.startsWith("RJ-") || u.startsWith("RJ_") || u.startsWith("RET-")
    }

    fun isReturnPurchaseId(id: String): Boolean {
        val u = id.trim().uppercase()
        return u.startsWith("PR") || u.startsWith("RB-") || u.startsWith("RB_") || u.startsWith("RET-")
    }

    fun parseReturnDetail(rawJson: String, returnType: String, fallbackId: String = ""): ReturnDetailData? {
        val root = FlexibleJson.extractObject(rawJson, "data", "result") ?: return null
        val header = root.obj("header", "retur", "return") ?: root
        val returnNo = header.str("returnNo", "notrans", "noTrans", "noRetur", "id", default = fallbackId)
            .ifBlank { fallbackId }
        val refNo = header.str("refNo", "noRefPenjualan", "noRefPembelian", "noRef", "noref", "refNumber", default = "-")
        val party = header.str("namaPelanggan", "namaPemasok", "pelanggan", "pemasok", "partyName", default = "Umum")
            .ifBlank { "Umum" }
        val settlement = header.str("metodeRefund", "metodePenyelesaian", "settlementMethod", "caraBayar", default = "")
        val reason = header.str("keterangan", "alasan", "reason", default = "")
        val status = header.str("status", default = "Selesai").ifBlank { "Selesai" }
        val total = header.lng("totalReturn", "totalRetur", "total", "subtotal", "nominal", default = 0L)
            .coerceAtLeast(0L)
        val dateIso = header.isoDate("tglRetur", "tglTrans", "tanggal", "tgl", "date", default = "")

        val itemsArr = root.array("items", "details", "detail").ifEmpty { header.array("items", "details") }
        val items = itemsArr.mapNotNull { n ->
            val kode = n.str("kodeBarang", "KODE_BARANG", "kode", default = "")
            val nama = n.str("namaBarang", "NAMA_BARANG", "nama", default = kode)
            if (kode.isBlank() && nama.isBlank()) return@mapNotNull null
            val qty = n.dbl("qty", "JML", "jml", "jumlah", default = 0.0)
            val harga = n.lng("harga", "hargaJual", "hargaBeli", "HRG_JUAL", "HRG_BELI", default = 0L)
            val subtotal = n.lng("subtotal", "total", "SUBTOTAL", default = (qty * harga).roundToLong())
            ReturnDetailLine(
                kodeBarang = kode,
                namaBarang = nama,
                qty = qty,
                satuan = n.str("satuan", "SATUAN", "kodeSatuan", default = ""),
                harga = harga,
                subtotal = subtotal
            )
        }
        val effectiveTotal = if (total > 0L) total else items.sumOf { it.subtotal }
        return ReturnDetailData(
            returnNo = returnNo,
            returnType = returnType,
            refNo = refNo,
            partyName = party,
            dateIso = dateIso,
            settlementMethod = settlement,
            reason = reason,
            status = status,
            total = effectiveTotal,
            items = items
        )
    }

    fun parseReturnSubmitResponse(rawJson: String): ReturnSubmitResponse {
        val node = FlexibleJson.extractObject(rawJson, "data", "result") ?: return ReturnSubmitResponse()
        return ReturnSubmitResponse(
            returnNo = node.str("returnNo", "notrans", "noRetur", default = ""),
            refNo = node.str("refNo", "noRefPenjualan", "noRefPembelian", default = ""),
            totalReturn = node.lng("totalReturn", "totalRetur", "total", default = 0L),
            settlementMethod = node.str("settlementMethod", "metodeRefund", "metodePenyelesaian", default = ""),
            stockUpdatedCount = node.int("stockUpdatedCount", default = 0),
            balanceAdjusted = node.lng("balanceAdjusted", default = 0L)
        )
    }
}
