package com.example.data

import com.example.data.api.ApiResult
import com.example.data.api.CashDepositRow
import com.example.data.api.CashDepositSummary
import com.example.data.api.CashReportDenomLine
import com.example.data.api.CashReportReceiptPayload
import com.example.data.api.FlexibleJson
import com.example.data.api.OpenDepositRequest
import com.example.data.api.PettyCashRequest
import com.example.data.api.PettyCashRow
import com.example.data.api.SetoranKasirRequest
import com.example.data.api.safeJsonCall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun OperationalRepository.fetchPettyCashImpl(
    kelompok: String
): ApiResult<List<PettyCashRow>> = withContext(Dispatchers.Default) {
    val res = safeJsonCall { apiClient.api.getPettyCash(kelompok.trim().ifBlank { "Kantor" }) }
    when (res) {
        is ApiResult.Success -> {
            val rows = FlexibleJson.extractArray(res.data, "items", "data", "rows").map { n ->
                val jenis = n.str("JENIS", "jenis", default = "KELUAR")
                val masuk = n.lng("kasMasuk", "KAS_MASUK", "masuk")
                val keluar = n.lng("kasKeluar", "KAS_KELUAR", "keluar")
                val rawNominal = n.lng("NOMINAL", "nominal")
                val nominal = when {
                    rawNominal != 0L -> rawNominal
                    masuk > 0L -> masuk
                    else -> keluar
                }
                val isIncome = jenis.contains("MASUK", true) ||
                    jenis.contains("IN", true) ||
                    (masuk > 0L && keluar == 0L)
                val saldo = n.lng("SALDO", "saldo", "saldoBerjalan", "SALDO_BERJALAN")
                PettyCashRow(
                    tanggal = n.isoDate("TGL", "tgl", "tanggal", default = "-"),
                    jenis = jenis,
                    keterangan = n.str("KETERANGAN", "keterangan", "catatan", default = "-"),
                    nominal = nominal,
                    saldo = saldo,
                    isIncome = isIncome
                )
            }
            ApiResult.Success(rows)
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}

internal suspend fun OperationalRepository.savePettyCashImpl(
    req: PettyCashRequest
): ApiResult<String> = safeJsonCall { apiClient.api.savePettyCash(req) }

internal suspend fun OperationalRepository.transferCashImpl(
    from: String,
    to: String,
    nominal: Double,
    keterangan: String
): ApiResult<String> = safeJsonCall { apiClient.api.transferCash(from, to, nominal, keterangan) }

internal suspend fun OperationalRepository.fetchDepositsImpl(): ApiResult<List<CashDepositRow>> =
    withContext(Dispatchers.Default) {
        val res = safeJsonCall { apiClient.api.getDeposits() }
        when (res) {
            is ApiResult.Success -> {
                val rows = FlexibleJson.extractArray(res.data, "deposits", "items", "data").map { n ->
                    val rawStatus = n.str("STATUS", "status", default = "")
                    val statusCode = when {
                        rawStatus.equals("1", true) ||
                            rawStatus.equals("terbuka", true) ||
                            rawStatus.equals("open", true) ||
                            rawStatus.equals("aktif", true) -> 1
                        rawStatus.equals("0", true) ||
                            rawStatus.equals("selesai", true) ||
                            rawStatus.equals("closed", true) ||
                            rawStatus.equals("tutup", true) -> 0
                        else -> n.int("STATUS", "status", default = 0)
                    }
                    val tglKeluar = n.isoDate("TGL_KELUAR", "tglKeluar", default = "")
                    val tglMasuk = n.isoDate("TGL_MASUK", "tglMasuk", default = "")
                    val displayDate = n.isoDate(
                        "TGL_KELUAR", "tglKeluar",
                        "TGL_MASUK", "tglMasuk",
                        "TGL_SETOR", "tglSetor",
                        "tanggal",
                        default = "-"
                    )
                    CashDepositRow(
                        noTrans = n.str("NOTRANS", "noTrans", "notrans", "id", default = ""),
                        tanggal = displayDate,
                        tglKeluar = tglKeluar,
                        tglMasuk = tglMasuk,
                        usrId = n.str("KODE_KARYAWAN", "kodeKaryawan", "USR_ID", "usrId", "kasir", default = "-"),
                        catatan = n.str("CATATAN", "catatan", "KETERANGAN", "keterangan", default = "-"),
                        saldoAwal = n.lng("SALDO_AWAL", "saldoAwal"),
                        jmlSetor = n.lng("JML_SETOR", "jmlSetor", "TOTAL_SETOR", "totalSetor", "nominal"),
                        status = if (statusCode == 1) "Terbuka" else "Selesai",
                        statusCode = statusCode
                    )
                }
                ApiResult.Success(rows)
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

internal suspend fun OperationalRepository.openDepositImpl(
    saldoAwal: Double,
    keterangan: String
): ApiResult<String> = safeJsonCall {
    apiClient.api.openDeposit(
        OpenDepositRequest(saldoAwal = saldoAwal, keterangan = keterangan.trim().ifBlank { null })
    )
}

internal suspend fun OperationalRepository.fetchDepositSummaryImpl(
    noTrans: String
): ApiResult<CashDepositSummary> = withContext(Dispatchers.Default) {
    val clean = noTrans.trim()
    if (clean.isEmpty()) return@withContext ApiResult.HttpError(400, "Nomor transaksi setoran kosong.")
    val res = safeJsonCall { apiClient.api.getDepositSummary(clean) }
    when (res) {
        is ApiResult.Success -> {
            val n = FlexibleJson.extractObject(res.data, "summary", "data", "result")
                ?: return@withContext ApiResult.HttpError(404, "Ringkasan setoran tidak tersedia.")
            ApiResult.Success(
                CashDepositSummary(
                    noTrans = n.str("NOTRANS", "noTrans", "notrans", default = clean),
                    saldoAwal = n.lng("SALDO_AWAL", "saldoAwal"),
                    totalTunai = n.lng("TOTAL_TUNAI", "totalTunai", "TUNAI", "tunai", "jmlTransTunai"),
                    totalKredit = n.lng("TOTAL_KREDIT", "totalKredit", "KREDIT", "kredit"),
                    totalKartuKredit = n.lng("TOTAL_KARTU_KREDIT", "totalKartuKredit", "KARTU_KREDIT", "kartuKredit"),
                    totalDebet = n.lng("TOTAL_DEBET", "totalDebet", "DEBET", "debet", "TOTAL_DEBIT", "totalDebit"),
                    totalVoucher = n.lng("TOTAL_VOUCHER", "totalVoucher", "VOUCHER", "voucher"),
                    totalPoin = n.lng("TOTAL_POIN", "totalPoin", "POIN", "poin"),
                    totalKeluar = n.lng("TOTAL_KELUAR", "totalKeluar", "KELUAR", "keluar"),
                    totalTransaksi = n.int("TOTAL_TRANSAKSI", "totalTransaksi", "JUMLAH_TRANSAKSI", "jumlahTransaksi", "count")
                )
            )
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}

internal suspend fun OperationalRepository.fetchActiveDepositImpl(): ApiResult<CashDepositRow?> =
    withContext(Dispatchers.Default) {
        val res = safeJsonCall { apiClient.api.getActiveDeposit() }
        when (res) {
            is ApiResult.Success -> {
                val n = FlexibleJson.extractObject(res.data, "deposit", "active", "data", "result")
                    ?: return@withContext ApiResult.Success(null)
                val noTrans = n.str("NOTRANS", "noTrans", "notrans", "id", default = "")
                if (noTrans.isBlank()) return@withContext ApiResult.Success(null)
                val tglKeluar = n.isoDate("TGL_KELUAR", "tglKeluar", "tanggal", default = "-")
                ApiResult.Success(
                    CashDepositRow(
                        noTrans = noTrans,
                        tanggal = tglKeluar,
                        tglKeluar = tglKeluar,
                        tglMasuk = n.isoDate("TGL_MASUK", "tglMasuk", default = ""),
                        usrId = n.str("KODE_KARYAWAN", "kodeKaryawan", "USR_ID", "usrId", "kasir", default = "-"),
                        catatan = n.str("CATATAN", "catatan", "KETERANGAN", "keterangan", default = "Setoran shift aktif"),
                        saldoAwal = n.lng("SALDO_AWAL", "saldoAwal"),
                        jmlSetor = n.lng("JML_SETOR", "jmlSetor", "TOTAL_SETOR", "totalSetor"),
                        status = "Terbuka",
                        statusCode = 1
                    )
                )
            }
            is ApiResult.HttpError -> if (res.code == 404) ApiResult.Success(null) else res
            is ApiResult.Unauthorized -> res
            is ApiResult.NetworkError -> res
        }
    }

internal suspend fun OperationalRepository.fetchDepositReceiptPayloadImpl(
    noTrans: String
): ApiResult<CashReportReceiptPayload> = withContext(Dispatchers.Default) {
    val clean = noTrans.trim()
    if (clean.isEmpty()) return@withContext ApiResult.HttpError(400, "Nomor transaksi setoran kosong.")
    val res = safeJsonCall { apiClient.api.getDepositReceiptPayload(clean) }
    when (res) {
        is ApiResult.Success -> {
            val root = FlexibleJson.extractObject(res.data, "data", "receipt", "payload", "result")
                ?: return@withContext ApiResult.HttpError(404, "Payload laporan kasir tidak tersedia.")
            val storeNode = root.obj("store", "toko", "settings")
            val headerNode = root.obj("header", "deposit", "setoran") ?: root
            val summaryNode = root.obj("summary", "ringkasan") ?: root
            val allLines = root.array("details", "denominations", "items", "lines", "detil").map { dn ->
                val jenis = dn.str("JENIS", "jenis", default = "Tunai")
                val nom = dn.lng("NOMINAL", "nominal")
                val qty = dn.int("JML", "jml", "QTY", "qty", default = 1).coerceAtLeast(1)
                val sub = if (dn.hasAny("SUBTOTAL", "subtotal", "TOTAL", "total")) {
                    dn.lng("SUBTOTAL", "subtotal", "TOTAL", "total")
                } else {
                    nom * qty
                }
                CashReportDenomLine(
                    jenis = jenis,
                    label = dn.str("LABEL", "label", "NAMA", "nama", default = jenis),
                    nominal = nom,
                    qty = qty,
                    subtotal = sub,
                    keterangan = dn.str("KETERANGAN", "keterangan", "catatan")
                )
            }
            val tunaiArr = root.array("tunaiDetails", "tunaiLines", "TUNAI_LINES")
            val keluarArr = root.array("keluarDetails", "keluarLines", "KELUAR_LINES")
            val tunaiLines = if (tunaiArr.isNotEmpty()) {
                tunaiArr.map { dn ->
                    val nom = dn.lng("NOMINAL", "nominal")
                    val qty = dn.int("JML", "jml", "QTY", "qty", default = 1).coerceAtLeast(1)
                    CashReportDenomLine(
                        jenis = "Tunai",
                        label = dn.str("LABEL", "label", "KETERANGAN", "keterangan", default = "Tunai"),
                        nominal = nom,
                        qty = qty,
                        subtotal = dn.lng("SUBTOTAL", "subtotal", default = nom * qty),
                        keterangan = dn.str("KETERANGAN", "keterangan")
                    )
                }
            } else {
                allLines.filter { !it.jenis.equals("Keluar", true) }
            }
            val keluarLines = if (keluarArr.isNotEmpty()) {
                keluarArr.map { dn ->
                    val nom = dn.lng("NOMINAL", "nominal")
                    val qty = dn.int("JML", "jml", "QTY", "qty", default = 1).coerceAtLeast(1)
                    CashReportDenomLine(
                        jenis = "Keluar",
                        label = dn.str("LABEL", "label", "KETERANGAN", "keterangan", default = "Keluar"),
                        nominal = nom,
                        qty = qty,
                        subtotal = dn.lng("SUBTOTAL", "subtotal", default = nom * qty),
                        keterangan = dn.str("KETERANGAN", "keterangan")
                    )
                }
            } else {
                allLines.filter { it.jenis.equals("Keluar", true) }
            }
            val rawStatus = headerNode.str("STATUS", "status", default = "")
            val statusLabel = if (
                rawStatus == "1" ||
                rawStatus.equals("terbuka", true) ||
                rawStatus.equals("open", true)
            ) "Terbuka" else "Selesai"
            val saldoAwal = summaryNode.lng("SALDO_AWAL", "saldoAwal", default = headerNode.lng("SALDO_AWAL", "saldoAwal"))
            val totalTunai = summaryNode.lng("TOTAL_TUNAI", "totalTunai", "tunai")
            val totalKeluar = summaryNode.lng("TOTAL_KELUAR", "totalKeluar", "keluar", default = keluarLines.sumOf { it.subtotal })
            val totalSetor = headerNode.lng("JML_SETOR", "jmlSetor", "TOTAL_SETOR", "totalSetor", default = tunaiLines.sumOf { it.subtotal } - totalKeluar)
            val expected = saldoAwal + totalTunai - totalKeluar
            ApiResult.Success(
                CashReportReceiptPayload(
                    noTrans = headerNode.str("NOTRANS", "noTrans", "notrans", default = clean),
                    storeName = storeNode?.str("NAMA_PERUSAHAAN", "namaPerusahaan", "storeName")
                        ?: root.str("NAMA_PERUSAHAAN", "namaPerusahaan", "storeName"),
                    storeAddress = storeNode?.str("ALAMAT", "alamat", "storeAddress")
                        ?: root.str("ALAMAT", "alamat", "storeAddress"),
                    storePhone = storeNode?.str("TELP", "telp", "phone")
                        ?: root.str("TELP", "telp", "phone"),
                    kasir = headerNode.str("KODE_KARYAWAN", "kodeKaryawan", "KASIR", "kasir", "usrId", default = "-"),
                    tglKeluar = headerNode.isoDate("TGL_KELUAR", "tglKeluar", default = "-"),
                    tglMasuk = headerNode.isoDate("TGL_MASUK", "tglMasuk", default = "-"),
                    status = statusLabel,
                    saldoAwal = saldoAwal,
                    totalTunai = totalTunai,
                    totalRetur = summaryNode.lng("TOTAL_RETUR", "totalRetur", "retur"),
                    totalKredit = summaryNode.lng("TOTAL_KREDIT", "totalKredit", "kredit"),
                    totalKartu = summaryNode.lng("TOTAL_KARTU", "totalKartu", "totalKartuKredit", "kartu") +
                        summaryNode.lng("TOTAL_DEBET", "totalDebet", "debet"),
                    totalVoucher = summaryNode.lng("TOTAL_VOUCHER", "totalVoucher", "voucher"),
                    totalPoin = summaryNode.lng("TOTAL_POIN", "totalPoin", "poin"),
                    totalKeluar = totalKeluar,
                    totalSetor = totalSetor,
                    selisih = if (summaryNode.hasAny("SELISIH", "selisih")) summaryNode.lng("SELISIH", "selisih") else totalSetor - expected,
                    totalTransaksi = summaryNode.int("TOTAL_TRANSAKSI", "totalTransaksi", "jumlahTransaksi"),
                    tunaiLines = tunaiLines,
                    keluarLines = keluarLines,
                    catatan = headerNode.str("CATATAN", "catatan", "KETERANGAN", "keterangan")
                )
            )
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}

internal suspend fun OperationalRepository.saveDepositImpl(
    req: SetoranKasirRequest
): ApiResult<String> = safeJsonCall { apiClient.api.saveDeposit(req) }
