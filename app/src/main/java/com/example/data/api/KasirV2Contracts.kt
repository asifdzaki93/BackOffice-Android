package com.example.data.api

import com.squareup.moshi.JsonClass

// ─── POS Contracts (DTO & API alignment for KasirApiService) ─────────────────

@JsonClass(generateAdapter = true)
data class CreateSaleItemRequest(
    val kodeBarang: String,
    val qty: Double,
    val satuan: String? = null,
    val harga: Double? = null,
    val diskonPersen: Double = 0.0,
    val potongan: Double = 0.0,
    val keterangan: String? = null
)

@JsonClass(generateAdapter = true)
data class CreateSaleRequest(
    val kodePelanggan: String? = null,
    val kodeGudang: String? = null,
    val kodeKaryawan: String? = null,
    val items: List<CreateSaleItemRequest> = emptyList(),
    val diskonPersen: Double = 0.0,
    val potongan: Double = 0.0,
    val nilaiVoucher: Double = 0.0,
    val kodeVoucher: String? = null,
    val nilaiTunai: Double = 0.0,
    val nilaiKartu: Double = 0.0,
    val jenisKartu: String? = null,
    val nilaiKredit: Double = 0.0,
    val nilaiPoin: Double = 0.0,
    val poinTukar: Int = 0,
    val keterangan: String? = null,
    /**
     * Override validasi BATAS_KREDIT oleh supervisor jika
     * `piutangBerjalan + totalKredit > BATAS_KREDIT`.
     */
    val allowOverCreditLimit: Boolean = false
)

/**
 * Validasi lokal aturan bisnis KASIR.exe:
 * Voucher tidak boleh digabung dengan diskon faktur (persen atau nominal).
 */
fun CreateSaleRequest.validateDiscountAndVoucher(): String? {
    val hasInvoiceDiscount = diskonPersen > 0.0 || potongan > 0.0
    if (nilaiVoucher > 0.0 && hasInvoiceDiscount) {
        return "Voucher tidak dapat digabung dengan diskon faktur. Kosongkan diskon faktur terlebih dahulu."
    }
    return null
}

@JsonClass(generateAdapter = true)
data class ServiceInstallmentPayRequest(
    /**
     * Jika null/kosong, server melunasi sisa termin secara penuh.
     */
    val jmlBayar: Double? = null,
    val caraBayar: String? = null,
    val tglBayar: String? = null,
    val kodeBank: String? = null,
    val noRef: String? = null,
    val keterangan: String? = null
)

// ─── P2 Promo & Voucher CRUD DTOs ────────────────────────────────────────────

@JsonClass(generateAdapter = true)
data class PromoGroupItemRequest(
    val kodeBarang: String,
    val jumlah: Double = 1.0,
    val potonganRp: Double = 0.0,
    val potonganPersen: String? = null,
    val hargaSatuan: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class PromoGroupRequest(
    val kodePromo: String? = null,
    val namaPromo: String,
    val minTotal: Double = 0.0,
    val jenisDiskon: String = "POTONGAN_RP",
    val potonganRp: Double = 0.0,
    val potonganPersen: String? = null,
    val hargaSatuan: Double = 0.0,
    val jenisPeriode: String = "SELALU",
    val dariTgl: String,
    val sampaiTgl: String,
    val dariJam: String? = null,
    val sampaiJam: String? = null,
    val status: Int = 1,
    val keterangan: String? = null,
    val items: List<PromoGroupItemRequest> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PromoBonusRequest(
    val kodeBarang: String,
    val jumlah: Double = 1.0,
    val kodeBonus: String,
    val jmlBonus: Double = 1.0,
    val jenisPeriode: String = "SELALU",
    val dariTgl: String,
    val sampaiTgl: String,
    val status: Int = 1,
    val keterangan: String? = null
)

// ─── P2 Giro Edit, Consignment, Adjustment & Mutation DTOs ───────────────────

@JsonClass(generateAdapter = true)
data class UpdateGiroRequest(
    val jmlBg: Double,
    val jatuhTempo: String,
    val noRef: String? = null,
    val keterangan: String? = null
)

@JsonClass(generateAdapter = true)
data class ConsignmentSettleRequest(
    val kodePemasok: String,
    val nominal: Double,
    val kelompok: String = "Kantor",
    val keterangan: String? = null,
    val noRef: String? = null,
    val items: List<String> = emptyList()
)

data class ConsignmentRow(
    val kodeBarang: String,
    val namaBarang: String,
    val kodePemasok: String,
    val namaPemasok: String,
    val stok: Double,
    val satuan: String,
    val hargaBeli: Long,
    val nilaiStok: Long,
    val qtyTerjual: Double = 0.0,
    val nilaiTerjual: Long = 0L,
    val hakPemasok: Long = 0L,
    val sudahDibayar: Long = 0L,
    val periodeFrom: String = "",
    val periodeTo: String = ""
) {
    val sisaHak: Long
        get() = (hakPemasok - sudahDibayar).coerceAtLeast(0L)
}

data class ConsignmentSettlementHistoryRow(
    val notrans: String,
    val tgl: String,
    val kodePemasok: String,
    val namaPemasok: String,
    val kelompokKas: String,
    val keterangan: String,
    val nominal: Long,
    val namaKaryawan: String
)

@JsonClass(generateAdapter = true)
data class ConsignmentReceiveItemRequest(
    val kodeBarang: String,
    val qty: Double,
    val hargaBeli: Double,
    val hargaJual: Double? = null
)

@JsonClass(generateAdapter = true)
data class ConsignmentReceiveRequest(
    val kodePemasok: String,
    val kodeGudang: String? = null,
    val keterangan: String? = null,
    val updateHarga: Boolean = false,
    val items: List<ConsignmentReceiveItemRequest>
)

@JsonClass(generateAdapter = true)
data class ConsignmentReturnItemRequest(
    val kodeBarang: String,
    val qty: Double
)

@JsonClass(generateAdapter = true)
data class ConsignmentReturnRequest(
    val kodePemasok: String,
    val kodeGudang: String? = null,
    val keterangan: String? = null,
    val items: List<ConsignmentReturnItemRequest>
)

data class StockAdjustmentHistoryRow(
    val noTrans: String,
    val tanggal: String,
    val kodeGudang: String,
    val jumlahItem: Int,
    val keterangan: String,
    val usrId: String
)

data class StockAdjustmentDetailItem(
    val kodeBarang: String,
    val namaBarang: String,
    val stokSistem: Double,
    val stokFisik: Double,
    val selisih: Double,
    val satuan: String
)

data class StockAdjustmentDetail(
    val noTrans: String,
    val tanggal: String,
    val kodeGudang: String,
    val keterangan: String,
    val usrId: String,
    val items: List<StockAdjustmentDetailItem>
)

data class WarehouseMutationHistoryRow(
    val kodeMutasi: String,
    val tanggal: String,
    val gudangAsal: String,
    val gudangTujuan: String,
    val jumlahItem: Int,
    val keterangan: String,
    val usrId: String
)

data class WarehouseMutationDetailItem(
    val kodeBarang: String,
    val namaBarang: String,
    val qty: Double,
    val satuan: String
)

data class WarehouseMutationDetail(
    val kodeMutasi: String,
    val tanggal: String,
    val gudangAsal: String,
    val gudangTujuan: String,
    val keterangan: String,
    val usrId: String,
    val items: List<WarehouseMutationDetailItem>
)

// ─── P2 Granular Report Models ───────────────────────────────────────────────

data class SalesmanCommissionRow(
    val kodeKaryawan: String,
    val namaKaryawan: String,
    val totalTransaksi: Int,
    val totalPenjualan: Long,
    val totalPoin: Double,
    val estimasiKomisi: Long
)

data class LoyaltyRedemptionRow(
    val tanggal: String,
    val noTrans: String,
    val jenis: String,
    val kodePelanggan: String,
    val namaPelanggan: String,
    val keterangan: String,
    val poin: Int,
    val nilai: Long
)

data class ItemHistoryReportRow(
    val tanggal: String,
    val noTrans: String,
    val jenis: String,
    val gudang: String,
    val masuk: Double,
    val keluar: Double,
    val saldoAkhir: Double,
    val keterangan: String
)

data class ServiceOrderReportRow(
    val noTrans: String,
    val tanggal: String,
    val namaPelanggan: String,
    val perangkat: String,
    val status: String,
    val totalBiaya: Long,
    val terbayar: Long,
    val sisa: Long
)
