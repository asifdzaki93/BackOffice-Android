package com.example.data

import com.example.data.api.ApiResult
import com.example.data.api.ConsignmentReceiveRequest
import com.example.data.api.ConsignmentReturnRequest
import com.example.data.api.ConsignmentRow
import com.example.data.api.ConsignmentSettleRequest
import com.example.data.api.ConsignmentSettlementHistoryRow
import com.example.data.api.FlexibleJson
import com.example.data.api.ItemHistoryReportRow
import com.example.data.api.LoyaltyRedemptionRow
import com.example.data.api.PromoBonusRequest
import com.example.data.api.PromoGroupRequest
import com.example.data.api.PromoQtyRequest
import com.example.data.api.SalesmanCommissionRow
import com.example.data.api.ServiceOrderReportRow
import com.example.data.api.StockAdjustmentDetail
import com.example.data.api.StockAdjustmentDetailItem
import com.example.data.api.StockAdjustmentHistoryRow
import com.example.data.api.UpdateGiroRequest
import com.example.data.api.VoucherRequest
import com.example.data.api.WarehouseMutationDetail
import com.example.data.api.WarehouseMutationDetailItem
import com.example.data.api.WarehouseMutationHistoryRow
import com.example.data.api.safeJsonCall
import com.example.ui.FilterDateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun normalizeDateStart(raw: String): String =
    FlexibleJson.toIsoDateTimeOrNull(raw) ?: "${FilterDateUtils.REFERENCE_TODAY_ISO}T00:00:00"

private fun normalizeDateEnd(raw: String): String =
    FlexibleJson.toIsoDateTimeOrNull(raw) ?: "2099-12-31T23:59:59"

// ─── Promo & Voucher CRUD (P2) ───────────────────────────────────────────────

suspend fun OperationalRepository.updatePromoQty(kode: String, req: PromoQtyRequest): ApiResult<String> =
    safeJsonCall {
        apiClient.api.updatePromoQty(
            kode = kode.trim(),
            request = req.copy(
                dariTgl = normalizeDateStart(req.dariTgl),
                sampaiTgl = normalizeDateEnd(req.sampaiTgl)
            )
        )
    }

suspend fun OperationalRepository.deletePromoQty(kode: String): ApiResult<String> =
    safeJsonCall { apiClient.api.deletePromoQty(kode.trim()) }

suspend fun OperationalRepository.createPromoGroup(req: PromoGroupRequest): ApiResult<String> =
    safeJsonCall {
        apiClient.api.createPromoGroup(
            req.copy(
                dariTgl = normalizeDateStart(req.dariTgl),
                sampaiTgl = normalizeDateEnd(req.sampaiTgl)
            )
        )
    }

suspend fun OperationalRepository.updatePromoGroup(kode: String, req: PromoGroupRequest): ApiResult<String> =
    safeJsonCall {
        apiClient.api.updatePromoGroup(
            kode = kode.trim(),
            request = req.copy(
                dariTgl = normalizeDateStart(req.dariTgl),
                sampaiTgl = normalizeDateEnd(req.sampaiTgl)
            )
        )
    }

suspend fun OperationalRepository.deletePromoGroup(kode: String): ApiResult<String> =
    safeJsonCall { apiClient.api.deletePromoGroup(kode.trim()) }

suspend fun OperationalRepository.createPromoTotal(req: PromoGroupRequest): ApiResult<String> =
    safeJsonCall {
        apiClient.api.createPromoTotal(
            req.copy(
                dariTgl = normalizeDateStart(req.dariTgl),
                sampaiTgl = normalizeDateEnd(req.sampaiTgl)
            )
        )
    }

suspend fun OperationalRepository.updatePromoTotal(kode: String, req: PromoGroupRequest): ApiResult<String> =
    safeJsonCall {
        apiClient.api.updatePromoTotal(
            kode = kode.trim(),
            request = req.copy(
                dariTgl = normalizeDateStart(req.dariTgl),
                sampaiTgl = normalizeDateEnd(req.sampaiTgl)
            )
        )
    }

suspend fun OperationalRepository.deletePromoTotal(kode: String): ApiResult<String> =
    safeJsonCall { apiClient.api.deletePromoTotal(kode.trim()) }

suspend fun OperationalRepository.createPromoBonus(req: PromoBonusRequest): ApiResult<String> =
    safeJsonCall {
        apiClient.api.createPromoBonus(
            req.copy(
                dariTgl = normalizeDateStart(req.dariTgl),
                sampaiTgl = normalizeDateEnd(req.sampaiTgl)
            )
        )
    }

suspend fun OperationalRepository.updatePromoBonus(kode: String, req: PromoBonusRequest): ApiResult<String> =
    safeJsonCall {
        apiClient.api.updatePromoBonus(
            kode = kode.trim(),
            request = req.copy(
                dariTgl = normalizeDateStart(req.dariTgl),
                sampaiTgl = normalizeDateEnd(req.sampaiTgl)
            )
        )
    }

suspend fun OperationalRepository.deletePromoBonus(kode: String): ApiResult<String> =
    safeJsonCall { apiClient.api.deletePromoBonus(kode.trim()) }

suspend fun OperationalRepository.updateVoucher(kode: String, req: VoucherRequest): ApiResult<String> =
    safeJsonCall {
        apiClient.api.updateVoucher(
            kode = kode.trim(),
            request = req.copy(
                tglMulai = normalizeDateStart(req.tglMulai),
                tglAkhir = normalizeDateEnd(req.tglAkhir)
            )
        )
    }

suspend fun OperationalRepository.deleteVoucher(kode: String): ApiResult<String> =
    safeJsonCall { apiClient.api.deleteVoucher(kode.trim()) }

// ─── Giro Update & Consignment (P2) ──────────────────────────────────────────

suspend fun OperationalRepository.updateGiroRemote(
    noBg: String,
    req: UpdateGiroRequest
): ApiResult<String> = safeJsonCall {
    apiClient.api.updateGiro(
        noBg = noBg.trim(),
        request = req.copy(jatuhTempo = normalizeDateStart(req.jatuhTempo))
    )
}

suspend fun OperationalRepository.fetchConsignments(
    supplier: String? = null,
    from: String? = null,
    to: String? = null
): ApiResult<List<ConsignmentRow>> = withContext(Dispatchers.Default) {
    val cleanSup = supplier?.trim()?.ifBlank { null }
    val cleanFrom = from?.trim()?.ifBlank { null }
    val cleanTo = to?.trim()?.ifBlank { null }
    val res = safeJsonCall { apiClient.api.getConsignments(cleanSup, cleanFrom, cleanTo) }
    when (res) {
        is ApiResult.Success -> {
            val rows = FlexibleJson.extractArray(res.data, "items", "consignments", "barang", "data").map { n ->
                val stok = n.dbl("STOK", "stok", "STOK_AKHIR", "stokAkhir", "qty", default = 0.0)
                val harga = n.lng("HRG_BELI", "hargaBeli", "hrgBeli", "HARGA_BELI", default = 0L)
                val nilai = n.lng("NILAI_STOK", "nilaiStok", default = (stok * harga).toLong())
                val qtyTerjual = n.dbl("QTY_TERJUAL", "qtyTerjual", default = 0.0)
                val nilaiTerjual = n.lng("NILAI_TERJUAL", "nilaiTerjual", default = 0L)
                val hakPemasok = n.lng(
                    "HAK_PEMASOK",
                    "hakPemasok",
                    default = (qtyTerjual.coerceAtLeast(0.0) * harga).toLong()
                )
                val sudahDibayar = n.lng("SUDAH_DIBAYAR", "sudahDibayar", default = 0L)
                ConsignmentRow(
                    kodeBarang = n.str("KODE_BARANG", "kodeBarang", "kode", default = "-"),
                    namaBarang = n.str("NAMA_BARANG", "namaBarang", "nama", default = "-"),
                    kodePemasok = n.str("KODE_PEMASOK", "kodePemasok", "supplier", default = ""),
                    namaPemasok = n.str("NAMA_PEMASOK", "namaPemasok", "pemasok", default = "-"),
                    stok = stok,
                    satuan = n.str("SATUAN", "satuan", default = "PCS"),
                    hargaBeli = harga,
                    nilaiStok = nilai,
                    qtyTerjual = qtyTerjual,
                    nilaiTerjual = nilaiTerjual,
                    hakPemasok = hakPemasok,
                    sudahDibayar = sudahDibayar,
                    periodeFrom = n.isoDate("PERIODE_FROM", "periodeFrom", default = cleanFrom.orEmpty()),
                    periodeTo = n.isoDate("PERIODE_TO", "periodeTo", default = cleanTo.orEmpty())
                )
            }
            ApiResult.Success(rows)
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}

suspend fun OperationalRepository.fetchConsignmentSettlements(
    supplier: String? = null,
    from: String? = null,
    to: String? = null
): ApiResult<List<ConsignmentSettlementHistoryRow>> = withContext(Dispatchers.Default) {
    val res = safeJsonCall {
        apiClient.api.getConsignmentSettlements(
            supplier = supplier?.trim()?.ifBlank { null },
            from = from?.trim()?.ifBlank { null },
            to = to?.trim()?.ifBlank { null }
        )
    }
    when (res) {
        is ApiResult.Success -> {
            val rows = FlexibleJson.extractArray(res.data, "items", "settlements", "rows", "data").map { n ->
                ConsignmentSettlementHistoryRow(
                    notrans = n.str("NOTRANS", "noTrans", "notrans", default = "-"),
                    tgl = n.isoDate("TGL", "tgl", "tanggal", default = "-"),
                    kodePemasok = n.str("KODE_PEMASOK", "kodePemasok", default = ""),
                    namaPemasok = n.str("NAMA_PEMASOK", "namaPemasok", default = "-"),
                    kelompokKas = n.str("KELOMPOK_KAS", "kelompokKas", "kelompok", default = "-"),
                    keterangan = n.str("KETERANGAN", "keterangan", default = ""),
                    nominal = n.lng("NOMINAL", "nominal", default = 0L),
                    namaKaryawan = n.str("NAMA_KARYAWAN", "namaKaryawan", "operator", default = "-")
                )
            }
            ApiResult.Success(rows)
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}

suspend fun OperationalRepository.receiveConsignment(
    req: ConsignmentReceiveRequest
): ApiResult<String> = safeJsonCall {
    apiClient.api.receiveConsignment(req)
}

suspend fun OperationalRepository.returnConsignment(
    req: ConsignmentReturnRequest
): ApiResult<String> = safeJsonCall {
    apiClient.api.returnConsignment(req)
}

suspend fun OperationalRepository.settleConsignment(
    req: ConsignmentSettleRequest
): ApiResult<String> = safeJsonCall {
    apiClient.api.settleConsignment(req)
}

suspend fun OperationalRepository.downloadConsignmentSalesPdf(
    cacheDir: java.io.File,
    from: String? = null,
    to: String? = null,
    supplierCode: String? = null,
    query: String? = null
): ApiResult<java.io.File> = withContext(Dispatchers.IO) {
    try {
        val resp = apiClient.api.getConsignmentSalesPdf(
            from = from?.trim()?.ifBlank { null },
            to = to?.trim()?.ifBlank { null },
            divisi = supplierCode?.trim()?.ifBlank { null },
            q = query?.trim()?.ifBlank { null },
            download = false
        )
        if (resp.code() == 401) {
            return@withContext ApiResult.Unauthorized("Sesi berakhir. Silakan login ulang.")
        }
        if (!resp.isSuccessful) {
            return@withContext ApiResult.HttpError(resp.code(), "Gagal mengunduh PDF konsinyasi (HTTP ${resp.code()}).")
        }
        val body = resp.body() ?: return@withContext ApiResult.HttpError(500, "Respons PDF kosong.")
        val reportsDir = java.io.File(cacheDir, "reports").apply { mkdirs() }
        val outFile = java.io.File(reportsDir, "laporan_konsinyasi_${System.currentTimeMillis()}.pdf")
        body.byteStream().use { input ->
            outFile.outputStream().use { output -> input.copyTo(output) }
        }
        ApiResult.Success(outFile)
    } catch (e: Exception) {
        ApiResult.NetworkError(e.message ?: "Gagal terhubung ke server PDF.")
    }
}

// ─── Inventory History & Branch Mutation Receive (P2) ────────────────────────

suspend fun OperationalRepository.fetchStockAdjustments(): ApiResult<List<StockAdjustmentHistoryRow>> =
    withContext(Dispatchers.Default) {
        val res = safeJsonCall { apiClient.api.getStockAdjustments() }
        when (res) {
            is ApiResult.Success -> {
                val rows = FlexibleJson.extractArray(res.data, "items", "adjustments", "rows", "data").map { n ->
                    StockAdjustmentHistoryRow(
                        noTrans = n.str("NOTRANS", "noTrans", "notrans", "id", default = "-"),
                        tanggal = n.isoDate("TGL", "tgl", "TGL_TRANS", "tglTrans", "tanggal", default = "-"),
                        kodeGudang = n.str("KODE_GUDANG", "kodeGudang", "gudang", default = "-"),
                        jumlahItem = n.int("JUMLAH_ITEM", "jumlahItem", "itemCount", "totalItem", default = 0),
                        keterangan = n.str("KETERANGAN", "keterangan", "catatan", default = ""),
                        usrId = n.str("USR_ID", "usrId", "operator", "user", default = "-")
                    )
                }
                ApiResult.Success(rows)
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

suspend fun OperationalRepository.fetchStockAdjustmentDetail(
    noTrans: String
): ApiResult<StockAdjustmentDetail> = withContext(Dispatchers.Default) {
    val res = safeJsonCall { apiClient.api.getStockAdjustmentDetail(noTrans.trim()) }
    when (res) {
        is ApiResult.Success -> {
            val root = FlexibleJson.extractObject(res.data, "data", "result")
            val header = root?.obj("header") ?: root
            val rawItems = root?.array("items", "details", "detail", "lines").orEmpty()
                .ifEmpty { FlexibleJson.extractArray(res.data, "items", "details", "detail", "lines") }
            val items = rawItems.map { n ->
                val sistem = n.dbl("STOK_SISTEM", "stokSistem", "stokAwal", "qtySistem", default = 0.0)
                val fisik = n.dbl("STOK_FISIK", "stokFisik", "qtyFisik", "fisik", default = 0.0)
                val selisih = if (n.hasAny("SELISIH", "selisih", "diff")) {
                    n.dbl("SELISIH", "selisih", "diff", default = fisik - sistem)
                } else {
                    fisik - sistem
                }
                StockAdjustmentDetailItem(
                    kodeBarang = n.str("KODE_BARANG", "kodeBarang", "kode", default = "-"),
                    namaBarang = n.str("NAMA_BARANG", "namaBarang", "nama", default = "-"),
                    stokSistem = sistem,
                    stokFisik = fisik,
                    selisih = selisih,
                    satuan = n.str("SATUAN", "satuan", default = "PCS")
                )
            }
            ApiResult.Success(
                StockAdjustmentDetail(
                    noTrans = header?.str("NOTRANS", "noTrans", "notrans", default = noTrans) ?: noTrans,
                    tanggal = header?.isoDate("TGL", "tgl", "TGL_TRANS", "tglTrans", "tanggal", default = "-") ?: "-",
                    kodeGudang = header?.str("KODE_GUDANG", "kodeGudang", "gudang", default = "-") ?: "-",
                    keterangan = header?.str("KETERANGAN", "keterangan", "catatan", default = "").orEmpty(),
                    usrId = header?.str("USR_ID", "usrId", "operator", default = "-") ?: "-",
                    items = items
                )
            )
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}

suspend fun OperationalRepository.fetchWarehouseMutations(): ApiResult<List<WarehouseMutationHistoryRow>> =
    withContext(Dispatchers.Default) {
        val res = safeJsonCall { apiClient.api.getWarehouseMutations() }
        when (res) {
            is ApiResult.Success -> {
                val rows = FlexibleJson.extractArray(res.data, "items", "mutations", "warehouseMutations", "rows", "data").map { n ->
                    WarehouseMutationHistoryRow(
                        kodeMutasi = n.str("KODE_MUTASI", "kodeMutasi", "NOTRANS", "noTrans", "id", default = "-"),
                        tanggal = n.isoDate("TGL", "tgl", "TGL_TRANS", "tglTrans", "tanggal", default = "-"),
                        gudangAsal = n.str("GUDANG_ASAL", "gudangAsal", "dariGudang", default = "-"),
                        gudangTujuan = n.str("GUDANG_TUJUAN", "gudangTujuan", "keGudang", default = "-"),
                        jumlahItem = n.int("JUMLAH_ITEM", "jumlahItem", "itemCount", "totalItem", default = 0),
                        keterangan = n.str("KETERANGAN", "keterangan", "catatan", default = ""),
                        usrId = n.str("USR_ID", "usrId", "operator", default = "-")
                    )
                }
                ApiResult.Success(rows)
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

suspend fun OperationalRepository.fetchWarehouseMutationDetail(
    kodeMutasi: String
): ApiResult<WarehouseMutationDetail> = withContext(Dispatchers.Default) {
    val res = safeJsonCall { apiClient.api.getWarehouseMutationDetail(kodeMutasi.trim()) }
    when (res) {
        is ApiResult.Success -> {
            val root = FlexibleJson.extractObject(res.data, "data", "result")
            val header = root?.obj("header") ?: root
            val rawItems = root?.array("items", "details", "detail", "lines").orEmpty()
                .ifEmpty { FlexibleJson.extractArray(res.data, "items", "details", "detail", "lines") }
            val items = rawItems.map { n ->
                WarehouseMutationDetailItem(
                    kodeBarang = n.str("KODE_BARANG", "kodeBarang", "kode", default = "-"),
                    namaBarang = n.str("NAMA_BARANG", "namaBarang", "nama", default = "-"),
                    qty = n.dbl("QTY", "qty", "JUMLAH", "jumlah", default = 0.0),
                    satuan = n.str("SATUAN", "satuan", default = "PCS")
                )
            }
            ApiResult.Success(
                WarehouseMutationDetail(
                    kodeMutasi = header?.str("KODE_MUTASI", "kodeMutasi", "NOTRANS", "noTrans", default = kodeMutasi) ?: kodeMutasi,
                    tanggal = header?.isoDate("TGL", "tgl", "TGL_TRANS", "tglTrans", "tanggal", default = "-") ?: "-",
                    gudangAsal = header?.str("GUDANG_ASAL", "gudangAsal", "dariGudang", default = "-") ?: "-",
                    gudangTujuan = header?.str("GUDANG_TUJUAN", "gudangTujuan", "keGudang", default = "-") ?: "-",
                    keterangan = header?.str("KETERANGAN", "keterangan", "catatan", default = "").orEmpty(),
                    usrId = header?.str("USR_ID", "usrId", "operator", default = "-") ?: "-",
                    items = items
                )
            )
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}

suspend fun OperationalRepository.receiveBranchMutation(
    kodeMutasi: String
): ApiResult<String> = safeJsonCall {
    apiClient.api.receiveBranchMutation(kodeMutasi.trim())
}

// ─── 4 Granular Reports (P2) ─────────────────────────────────────────────────

suspend fun OperationalRepository.fetchSalesmanCommissionReport(
    from: String?,
    to: String?
): ApiResult<List<SalesmanCommissionRow>> = withContext(Dispatchers.Default) {
    val res = safeJsonCall { apiClient.api.getSalesmanCommissionReport(from, to) }
    when (res) {
        is ApiResult.Success -> {
            val rows = FlexibleJson.extractArray(res.data, "items", "rows", "commissions", "data").map { n ->
                SalesmanCommissionRow(
                    kodeKaryawan = n.str("KODE_KARYAWAN", "kodeKaryawan", "kode", default = "-"),
                    namaKaryawan = n.str("NAMA_KARYAWAN", "namaKaryawan", "nama", default = "-"),
                    totalTransaksi = n.int("TOTAL_TRANSAKSI", "totalTransaksi", "jmlTransaksi", "count", default = 0),
                    totalPenjualan = n.lng("TOTAL_PENJUALAN", "totalPenjualan", "omzet", default = 0L),
                    totalPoin = n.dbl("TOTAL_POIN", "totalPoin", "poin", "POIN", default = 0.0),
                    estimasiKomisi = n.lng("ESTIMASI_KOMISI", "estimasiKomisi", "komisi", "KOMISI", default = 0L)
                )
            }
            ApiResult.Success(rows)
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}

suspend fun OperationalRepository.fetchLoyaltyRedemptionsReport(
    from: String?,
    to: String?
): ApiResult<List<LoyaltyRedemptionRow>> = withContext(Dispatchers.Default) {
    val res = safeJsonCall { apiClient.api.getLoyaltyRedemptionsReport(from, to) }
    when (res) {
        is ApiResult.Success -> {
            val rows = FlexibleJson.extractArray(res.data, "items", "rows", "redemptions", "data").map { n ->
                LoyaltyRedemptionRow(
                    tanggal = n.isoDate("TGL", "tgl", "tanggal", "date", default = "-"),
                    noTrans = n.str("NOTRANS", "noTrans", "notrans", "ref", default = "-"),
                    jenis = n.str("JENIS", "jenis", "tipe", "type", default = "Poin"),
                    kodePelanggan = n.str("KODE_PELANGGAN", "kodePelanggan", default = ""),
                    namaPelanggan = n.str("NAMA_PELANGGAN", "namaPelanggan", "pelanggan", default = "-"),
                    keterangan = n.str("KETERANGAN", "keterangan", "hadiah", "deskripsi", default = ""),
                    poin = n.int("POIN", "poin", "poinTukar", default = 0),
                    nilai = n.lng("NILAI", "nilai", "nominal", default = 0L)
                )
            }
            ApiResult.Success(rows)
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}

suspend fun OperationalRepository.fetchItemHistoryReport(
    kodeBarang: String,
    limit: Int = 100
): ApiResult<List<ItemHistoryReportRow>> = withContext(Dispatchers.Default) {
    val clean = kodeBarang.trim()
    if (clean.isEmpty()) return@withContext ApiResult.HttpError(400, "Masukkan kode barang.")
    val res = safeJsonCall { apiClient.api.getItemHistoryReport(clean, limit) }
    when (res) {
        is ApiResult.Success -> {
            val rows = FlexibleJson.extractArray(res.data, "items", "rows", "history", "kartuStok", "data").map { n ->
                ItemHistoryReportRow(
                    tanggal = n.isoDate("TGL", "tgl", "TGL_TRANS", "tanggal", default = "-"),
                    noTrans = n.str("NOTRANS", "noTrans", "notrans", default = "-"),
                    jenis = n.str("JENIS", "jenis", "periode", "transaksi", default = "Mutasi"),
                    gudang = n.str("KODE_GUDANG", "kodeGudang", "gudang", default = "-"),
                    masuk = n.dbl("MASUK", "masuk", "qtyIn", default = 0.0),
                    keluar = n.dbl("KELUAR", "keluar", "qtyOut", default = 0.0),
                    saldoAkhir = n.dbl("SALDO_AKHIR", "saldoAkhir", "saldo", "balance", default = 0.0),
                    keterangan = n.str("KETERANGAN", "keterangan", "catatan", default = "")
                )
            }
            ApiResult.Success(rows)
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}

suspend fun OperationalRepository.fetchServiceOrdersReport(
    from: String?,
    to: String?,
    status: String? = null
): ApiResult<List<ServiceOrderReportRow>> = withContext(Dispatchers.Default) {
    val cleanStatus = status?.trim()?.takeIf { it.isNotEmpty() && !it.equals("Semua", ignoreCase = true) }
    val res = safeJsonCall { apiClient.api.getServiceOrdersReport(from, to, cleanStatus) }
    when (res) {
        is ApiResult.Success -> {
            val rows = FlexibleJson.extractArray(res.data, "items", "rows", "orders", "serviceOrders", "data").map { n ->
                val total = n.lng("TOTAL", "total", "totalBiaya", "biaya", default = 0L)
                val paid = n.lng("TERBAYAR", "terbayar", "jmlBayar", "dibayar", default = 0L)
                val sisa = if (n.hasAny("SISA", "sisa", "sisaTagihan")) {
                    n.lng("SISA", "sisa", "sisaTagihan", default = (total - paid).coerceAtLeast(0L))
                } else {
                    (total - paid).coerceAtLeast(0L)
                }
                ServiceOrderReportRow(
                    noTrans = n.str("NOTRANS", "noTrans", "notrans", default = "-"),
                    tanggal = n.isoDate("TGL", "tgl", "TGL_TRANS", "tanggal", default = "-"),
                    namaPelanggan = n.str("NAMA_PELANGGAN", "namaPelanggan", "pelanggan", default = "-"),
                    perangkat = n.str("PERANGKAT", "perangkat", "BARANG", "namaBarang", "unit", default = "-"),
                    status = n.str("STATUS", "status", default = "Proses"),
                    totalBiaya = total,
                    terbayar = paid,
                    sisa = sisa
                )
            }
            ApiResult.Success(rows)
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}
