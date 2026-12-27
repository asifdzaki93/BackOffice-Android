package com.example.data.api

import com.squareup.moshi.JsonClass

// ─── Bulk & Master Extended Request DTOs (Swagger v1) ────────────────────────

@JsonClass(generateAdapter = true)
data class ItemsExportPdfRequest(
    val codes: List<String>,
    val title: String? = null
)

@JsonClass(generateAdapter = true)
data class PartnersExportPdfRequest(
    val codes: List<String>,
    val title: String? = null
)

@JsonClass(generateAdapter = true)
data class MemberCardPdfRequest(
    val codes: List<String>,
    val storeName: String? = null
)

@JsonClass(generateAdapter = true)
data class ResetPointsRequest(
    val codes: List<String>,
    val alasan: String? = null
)

@JsonClass(generateAdapter = true)
data class ExtendExpiredRequest(
    val codes: List<String>,
    val addMonths: Int? = null,
    val newExpiredDate: String? = null
)

@JsonClass(generateAdapter = true)
data class EmployeePointAdjustRequest(
    val jml: Double,
    val uraian: String? = null,
    val noTransSumber: String? = null
)

@JsonClass(generateAdapter = true)
data class RefEntityUpsertRequest(
    val kode: String? = null,
    val nama: String? = null,
    val kodeDivisi: String? = null,
    val kodeKelompok: String? = null,
    val kodeSatuan: String? = null,
    val kodeGudang: String? = null,
    val kodeRak: String? = null,
    val kodeBank: String? = null,
    val kodeCabang: String? = null,
    val kodeService: String? = null,
    val namaDivisi: String? = null,
    val namaKelompok: String? = null,
    val namaSatuan: String? = null,
    val namaGudang: String? = null,
    val namaRak: String? = null,
    val namaBank: String? = null,
    val namaCabang: String? = null,
    val namaService: String? = null,
    val alamat: String? = null,
    val biaya: Double? = null
)

// ─── Inventory, Mutations, Promo & Voucher Request DTOs ──────────────────────

@JsonClass(generateAdapter = true)
data class MutationItemRequest(
    val kodeBarang: String,
    val qty: Double
)

@JsonClass(generateAdapter = true)
data class WarehouseMutationRequest(
    val gudangAsal: String,
    val gudangTujuan: String,
    val items: List<MutationItemRequest>
)

@JsonClass(generateAdapter = true)
data class BranchMutationRequest(
    val jenis: String, // "KIRIM" | "TERIMA"
    val kodeGudang: String? = null,
    val cabangAsal: String,
    val cabangTujuan: String,
    val catatan: String? = null,
    val kodeReferensi: String? = null,
    val items: List<MutationItemRequest>
)

@JsonClass(generateAdapter = true)
data class PromoQtyRequest(
    val kodeBarang: String,
    val operator: String = ">=",
    val jumlah: Double = 1.0,
    val jenisDiskon: String = "POTONGAN_RP",
    val potonganRp: Double = 0.0,
    val potonganPersen: String? = null,
    val hargaSatuan: Double = 0.0,
    val jenisPeriode: String? = "SELALU",
    val dariTgl: String,
    val sampaiTgl: String,
    val dariJam: String? = null,
    val sampaiJam: String? = null,
    val status: Int = 1
)

@JsonClass(generateAdapter = true)
data class VoucherRequest(
    val kodeVoucher: String,
    val nilai: Double,
    val tglMulai: String,
    val tglAkhir: String,
    val jml: Int = 1,
    val status: Int = 1
)

// ─── Finance / Cash Request DTOs ─────────────────────────────────────────────

@JsonClass(generateAdapter = true)
data class PettyCashRequest(
    val kelompok: String,
    val jenis: String, // "MASUK" | "KELUAR"
    val keterangan: String,
    val nominal: Double,
    val noInvoice: String? = null,
    val jenisBiaya: String? = null
)

@JsonClass(generateAdapter = true)
data class SetoranDenomItem(
    val jenis: String, // "KERTAS" | "LOGAM" | "Tunai" | "Keluar"
    val nominal: Double,
    val jml: Int = 1,
    val keterangan: String? = null
)

@JsonClass(generateAdapter = true)
data class OpenDepositRequest(
    val saldoAwal: Double = 0.0,
    val keterangan: String? = null
)

@JsonClass(generateAdapter = true)
data class SetoranKasirRequest(
    val noTrans: String? = null,
    val saldoAwal: Double = 0.0,
    val jmlSetor: Double,
    val jmlTransTunai: Double = 0.0,
    val catatan: String? = null,
    val keterangan: String? = null,
    val denominations: List<SetoranDenomItem> = emptyList()
)

// ─── Admin Request DTOs ──────────────────────────────────────────────────────

@JsonClass(generateAdapter = true)
data class UserCreateUpdateRequest(
    val kodeKaryawan: String,
    val usrId: String,
    val namaKaryawan: String,
    val usrLevel: String,
    val aktif: Int = 1,
    val apiPassword: String? = null
)

@JsonClass(generateAdapter = true)
data class UserMenuPermissionItem(
    val idMenu: String,
    val tampil: Int
)

@JsonClass(generateAdapter = true)
data class UpdateAppSettingsRequest(
    val namaPerusahaan: String,
    val alamat: String,
    val telp: String,
    val updateHrgJual: Int = 0
)

// ─── Operational UI Domain Models ────────────────────────────────────────────

data class RbacPermissions(
    val allowedMenuIds: Set<String> = emptySet(),
    val isUnrestricted: Boolean = true
) {
    fun hasMenu(menuId: String): Boolean {
        if (isUnrestricted || allowedMenuIds.isEmpty()) return true
        return menuId.uppercase() in allowedMenuIds
    }

    fun hasAny(vararg menuIds: String): Boolean {
        if (isUnrestricted || allowedMenuIds.isEmpty()) return true
        return menuIds.any { it.uppercase() in allowedMenuIds }
    }

    val canViewMaster: Boolean
        get() = hasAny("MN0066", "MN0067", "MN0068", "MN0069", "MN0070", "MN0071", "MN0072", "MN0073", "MN0074", "MN0075", "MN0076", "MN0077")

    val canViewSales: Boolean
        get() = hasAny("MN0052", "MN0095", "MN0054", "MN0013")

    val canViewPurchasing: Boolean
        get() = hasAny("MN0026", "MN0027", "MN0057", "MN0059", "MN0028", "MN0031", "MN0113")

    val canViewInventory: Boolean
        get() = hasAny("MN0128", "MN0047", "MN0042", "MN0043", "MN0048", "MN0049")

    val canOpname: Boolean get() = hasMenu("MN0047")
    val canKartuStok: Boolean get() = hasMenu("MN0128")
    val canWarehouseMutation: Boolean get() = hasMenu("MN0042")
    val canBranchMutation: Boolean get() = hasMenu("MN0043")
    val canPromo: Boolean get() = hasMenu("MN0048")
    val canVoucher: Boolean get() = hasMenu("MN0049")
    val canViewPromoVoucher: Boolean get() = canPromo || canVoucher

    val canViewFinance: Boolean
        get() = hasAny("MN0021", "MN0024", "MN0101")
    val canPettyCash: Boolean get() = hasMenu("MN0021")
    val canTransferCash: Boolean get() = hasMenu("MN0024")
    val canDeposits: Boolean get() = hasMenu("MN0101")

    val canViewReports: Boolean
        get() = hasAny("MN0126", "MN0139", "MN0086", "MN0085", "MN0090", "MN0091", "MN0089", "MN0123", "MN0124", "MN0121", "MN0120", "MN0122", "MN0125", "MN0129")

    val canViewPdfReports: Boolean
        get() = canViewReports || canViewSales

    val canViewAdmin: Boolean
        get() = hasAny("MN0146", "MN0147", "MN0150", "MN0149", "MN0148", "MN0009")

    val canManageUsers: Boolean get() = hasMenu("MN0146")
    val canStoreSettings: Boolean get() = hasMenu("MN0147")
    val canAuditLogs: Boolean get() = hasMenu("MN0150")
    val canClosePeriod: Boolean get() = hasMenu("MN0148")
    val canBackup: Boolean get() = hasAny("MN0149", "MN0009")
}

data class GudangStockRow(
    val kodeBarang: String,
    val namaBarang: String,
    val kodeGudang: String,
    val stokAkhir: Double,
    val satuan: String
)

data class KartuStokRow(
    val tanggal: String,
    val noTrans: String,
    val periodeAtauJenis: String,
    val masuk: Double,
    val keluar: Double,
    val saldoAkhir: Double
)

data class BranchMutationRow(
    val noTrans: String,
    val tanggal: String,
    val jenis: String,
    val cabangAsal: String,
    val cabangTujuan: String,
    val catatan: String,
    val status: String = ""
) {
    val isReceived: Boolean
        get() = status.equals("Diterima", ignoreCase = true) || status.equals("RECEIVED", ignoreCase = true)
}

data class InventoryOverviewSummary(
    val totalStockValue: Long = 0L,
    val outOfStockCount: Int = 0,
    val lowStockCount: Int = 0,
    val needsReorderCount: Int = 0,
    val fromServer: Boolean = false,
    val lastOpnameAccuracyPercent: Int? = null,
    val lastOpnameCountedCount: Int = 0,
    val assetValueUsesLocalFallback: Boolean = false,
    val outOfStockUsesLocal: Boolean = false
)

enum class InventoryStockStatusFilter(val label: String) {
    ALL("Semua"),
    OUT_OF_STOCK("Habis"),
    LOW_STOCK("Menipis"),
    SAFE("Aman")
}

enum class InventoryStockSort(
    val label: String,
    val sortBy: String?,
    val sortDir: String?
) {
    NAME_ASC("Nama A–Z", "nama", "asc"),
    STOCK_ASC("Stok Terkecil", "stok", "asc"),
    STOCK_DESC("Stok Terbesar", "stok", "desc")
}

enum class OpnameScanMode(val label: String) {
    QUICK_PLUS_ONE("+1 Cepat"),
    QTY_INPUT("Input Qty")
}

enum class PromoCategory(val label: String) {
    QTY("Diskon Qty"),
    PROMO("Diskon Promo"),
    TOTAL("Diskon Total"),
    BONUS("Bonus Barang")
}

data class PromoQtyRow(
    val kodeBarang: String,
    val namaBarang: String,
    val jenisDiskon: String,
    val operator: String,
    val jumlah: Double,
    val nilaiLabel: String,
    val periodeLabel: String,
    val isActive: Boolean,
    val category: PromoCategory = PromoCategory.QTY,
    val kodePromo: String = "",
    val dariTgl: String = "",
    val sampaiTgl: String = "",
    val potonganRp: Double = 0.0,
    val potonganPersen: String = "",
    val hargaSatuan: Double = 0.0,
    val kodeBonus: String = "",
    val jmlBonus: Double = 0.0,
    val minTotal: Double = 0.0,
    val keterangan: String = ""
) {
    /** Identifier for PUT/DELETE endpoints (`kodePromo` if present, else `kodeBarang`). */
    val endpointKey: String
        get() = kodePromo.ifBlank { kodeBarang }.trim()
}

data class VoucherRow(
    val kodeVoucher: String,
    val nilai: Long,
    val kuota: Int,
    val tglMulai: String,
    val tglAkhir: String,
    val isActive: Boolean,
    val penukaran: Int = 0
)

enum class ReferenceEntityType(
    val endpointKey: String,
    val label: String,
    val codeLabel: String,
    val nameLabel: String,
    val supportsExtraDivision: Boolean = false,
    val supportsFee: Boolean = false,
    val supportsAddress: Boolean = false
) {
    DIVISIONS("divisions", "Divisi", "Kode Divisi", "Nama Divisi"),
    GROUPS("groups", "Kelompok", "Kode Kelompok", "Nama Kelompok", supportsExtraDivision = true),
    UNITS("units", "Satuan", "Kode Satuan", "Nama Satuan"),
    WAREHOUSES("warehouses", "Gudang", "Kode Gudang", "Nama Gudang"),
    RACKS("racks", "Rak", "Kode Rak", "Nama Rak"),
    BANKS("banks", "Bank", "Kode Bank", "Nama Bank"),
    BRANCHES("branches", "Cabang", "Kode Cabang", "Nama Cabang", supportsAddress = true),
    SERVICES("services", "Jasa", "Kode Jasa", "Nama Jasa", supportsFee = true)
}

data class ReferenceRow(
    val kode: String,
    val nama: String,
    val extraInfo: String = "",
    val fee: Long = 0L
)

data class PettyCashRow(
    val tanggal: String,
    val jenis: String,
    val keterangan: String,
    val nominal: Long,
    val saldo: Long,
    val isIncome: Boolean
)

enum class DepositSortOption(val label: String) {
    NEWEST("Terbaru"),
    OLDEST("Terlama"),
    HIGHEST("Nominal Tertinggi"),
    OPEN_FIRST("Terbuka Dulu")
}

data class CashDepositRow(
    val noTrans: String = "",
    val tanggal: String,
    val tglKeluar: String = "",
    val tglMasuk: String = "",
    val usrId: String,
    val catatan: String,
    val saldoAwal: Long = 0L,
    val jmlSetor: Long,
    val status: String,
    val statusCode: Int = 0
) {
    val isOpen: Boolean get() = statusCode == 1
}

data class CashDepositSummary(
    val noTrans: String,
    val saldoAwal: Long = 0L,
    val totalTunai: Long = 0L,
    val totalKredit: Long = 0L,
    val totalKartuKredit: Long = 0L,
    val totalDebet: Long = 0L,
    val totalVoucher: Long = 0L,
    val totalPoin: Long = 0L,
    val totalKeluar: Long = 0L,
    val totalTransaksi: Int = 0
) {
    val targetKasTunai: Long get() = saldoAwal + totalTunai - totalKeluar
}

data class AdminUserRow(
    val usrId: String,
    val kodeKaryawan: String,
    val namaKaryawan: String,
    val usrLevel: String,
    val isActive: Boolean
)

data class AdminMenuEntry(
    val idMenu: String,
    val label: String,
    val group: String,
    val enabled: Boolean
)

data class VerifySupervisorRequest(
    val usrId: String,
    val password: String,
    val action: String? = null
)

data class SupervisorVerificationResult(
    val verified: Boolean,
    val usrId: String,
    val nama: String = "",
    val usrLevel: String = "",
    val message: String = ""
)

data class CustomerMemberStatus(
    val kodePelanggan: String,
    val namaPelanggan: String = "",
    val level: String = "",
    val poin: Int = 0,
    val expiredDate: String = "",
    val isExpired: Boolean = false,
    val isBirthdayToday: Boolean = false,
    val age: Int? = null,
    val batasKredit: Long = 0L,
    val piutangBerjalan: Long = 0L,
    val sisaBatasKredit: Long = 0L
)

data class ThermalReceiptLineItem(
    val name: String,
    val qty: Double,
    val unit: String = "",
    val unitPrice: Long = 0L,
    val discount: Long = 0L,
    val subtotal: Long = 0L,
    val alias: String = ""
)

data class ThermalReceiptVoucherSlip(
    val kodeVoucher: String,
    val nominal: Long = 0L,
    val minBelanja: Long = 0L,
    val berlakuSd: String = "",
    val keterangan: String = ""
)

data class ThermalReceiptPayload(
    val noTrans: String,
    val storeName: String = "",
    val storeAddress: String = "",
    val storePhone: String = "",
    val headerLines: List<String> = emptyList(),
    val footerLines: List<String> = emptyList(),
    val fieldNamaStruk: String = "",
    val tanggal: String = "",
    val kasir: String = "",
    val pelanggan: String = "",
    val caraBayar: String = "",
    val items: List<ThermalReceiptLineItem> = emptyList(),
    val subtotal: Long = 0L,
    val diskon: Long = 0L,
    val pajak: Long = 0L,
    val pembulatan: Long = 0L,
    val grandTotal: Long = 0L,
    val dibayar: Long = 0L,
    val kembali: Long = 0L,
    val totalPoinPelanggan: Int = 0,
    val poinDidapat: Int = 0,
    val promoVoucher: ThermalReceiptVoucherSlip? = null
)

data class CashReportDenomLine(
    val jenis: String,
    val label: String,
    val nominal: Long = 0L,
    val qty: Int = 1,
    val subtotal: Long = 0L,
    val keterangan: String = ""
)

data class CashReportReceiptPayload(
    val noTrans: String,
    val storeName: String = "",
    val storeAddress: String = "",
    val storePhone: String = "",
    val kasir: String = "",
    val tglKeluar: String = "",
    val tglMasuk: String = "",
    val status: String = "",
    val saldoAwal: Long = 0L,
    val totalTunai: Long = 0L,
    val totalRetur: Long = 0L,
    val totalKredit: Long = 0L,
    val totalKartu: Long = 0L,
    val totalVoucher: Long = 0L,
    val totalPoin: Long = 0L,
    val totalKeluar: Long = 0L,
    val totalSetor: Long = 0L,
    val selisih: Long = 0L,
    val totalTransaksi: Int = 0,
    val tunaiLines: List<CashReportDenomLine> = emptyList(),
    val keluarLines: List<CashReportDenomLine> = emptyList(),
    val catatan: String = ""
)

/**
 * Representasi lengkap 30+ field tabel SETING (PUT /api/admin/settings atomik).
 * Menyimpan `rawFields` agar kolom tambahan dari server tidak hilang saat simpan ulang.
 */
data class ServerStoreSettings(
    // 1. Profil & Identitas Toko
    val namaPerusahaan: String = "",
    val alamat: String = "",
    val kota: String = "",
    val telp: String = "",
    val fax: String = "",
    val email: String = "",
    val website: String = "",
    val npwp: String = "",
    val pemilik: String = "",
    // 2. Header, Footer & Format Struk
    val headerStruk1: String = "",
    val headerStruk2: String = "",
    val headerStruk3: String = "",
    val footerStruk1: String = "",
    val footerStruk2: String = "",
    val footerStruk3: String = "",
    val fieldNamaStruk: String = "NAMA_BARANG",
    val ukuranKertasStruk: String = "58",
    val cetakLogoStruk: Boolean = false,
    val autoCetakStruk: Boolean = false,
    // 3. Gudang & Default Transaksi
    val gudangDefault: String = "GD01",
    val pelangganDefault: String = "Tunai",
    val pemasokDefault: String = "",
    val cabangDefault: String = "",
    val printerDefault: String = "",
    val satuanDefault: String = "PCS",
    // 4. Flag Operasional & Harga
    val updateHrgJual: Boolean = false,
    val aktifPromo: Boolean = true,
    val aktifLevel: Boolean = true,
    val hrgLevelDgnPersen: Boolean = false,
    val ijinStokMin: Boolean = false,
    val blockBelowCost: Boolean = false,
    val aktifMultiSatuan: Boolean = true,
    val tampilHrgGrosir: Boolean = false,
    val ppnPersen: String = "0",
    // 5. Pembulatan, Poin & Voucher
    val pembulatan: String = "0",
    val modePembulatan: String = "KEATAS",
    val poinDariTotalJual: String = "0",
    val nilaiSatuPoin: String = "0",
    val minBeliVoucher: String = "0",
    val masaAktifMemberBulan: String = "12",
    val rawFields: Map<String, String> = emptyMap()
) {
    fun toAtomicPayload(): Map<String, String> {
        val merged = LinkedHashMap<String, String>(rawFields)
        merged["namaPerusahaan"] = namaPerusahaan.trim()
        merged["alamat"] = alamat.trim()
        merged["kota"] = kota.trim()
        merged["telp"] = telp.trim()
        merged["fax"] = fax.trim()
        merged["email"] = email.trim()
        merged["website"] = website.trim()
        merged["npwp"] = npwp.trim()
        merged["pemilik"] = pemilik.trim()
        merged["headerStruk1"] = headerStruk1.trim()
        merged["headerStruk2"] = headerStruk2.trim()
        merged["headerStruk3"] = headerStruk3.trim()
        merged["footerStruk1"] = footerStruk1.trim()
        merged["footerStruk2"] = footerStruk2.trim()
        merged["footerStruk3"] = footerStruk3.trim()
        merged["fieldNamaStruk"] = fieldNamaStruk.trim().ifBlank { "NAMA_BARANG" }
        merged["ukuranKertasStruk"] = ukuranKertasStruk.trim().ifBlank { "58" }
        merged["cetakLogoStruk"] = if (cetakLogoStruk) "1" else "0"
        merged["autoCetakStruk"] = if (autoCetakStruk) "1" else "0"
        merged["gudangDefault"] = gudangDefault.trim().ifBlank { "GD01" }
        merged["pelangganDefault"] = pelangganDefault.trim().ifBlank { "Tunai" }
        merged["pemasokDefault"] = pemasokDefault.trim()
        merged["cabangDefault"] = cabangDefault.trim()
        merged["printerDefault"] = printerDefault.trim()
        merged["satuanDefault"] = satuanDefault.trim().ifBlank { "PCS" }
        merged["updateHrgJual"] = if (updateHrgJual) "1" else "0"
        merged["aktifPromo"] = if (aktifPromo) "1" else "0"
        merged["aktifLevel"] = if (aktifLevel) "1" else "0"
        merged["hrgLevelDgnPersen"] = if (hrgLevelDgnPersen) "1" else "0"
        merged["ijinStokMin"] = if (ijinStokMin) "1" else "0"
        merged["blockBelowCost"] = if (blockBelowCost) "1" else "0"
        merged["aktifMultiSatuan"] = if (aktifMultiSatuan) "1" else "0"
        merged["tampilHrgGrosir"] = if (tampilHrgGrosir) "1" else "0"
        merged["ppnPersen"] = ppnPersen.trim().ifBlank { "0" }
        merged["pembulatan"] = pembulatan.trim().ifBlank { "0" }
        merged["modePembulatan"] = modePembulatan.trim().ifBlank { "KEATAS" }
        merged["poinDariTotalJual"] = poinDariTotalJual.trim().ifBlank { "0" }
        merged["nilaiSatuPoin"] = nilaiSatuPoin.trim().ifBlank { "0" }
        merged["minBeliVoucher"] = minBeliVoucher.trim().ifBlank { "0" }
        merged["masaAktifMemberBulan"] = masaAktifMemberBulan.trim().ifBlank { "12" }
        return merged
    }
}

data class AuditLogRow(
    val tanggal: String,
    val usrId: String,
    val noRef: String,
    val activity: String
)

data class BackupFileRow(
    val fileName: String,
    val sizeLabel: String,
    val createdAt: String
)

data class HomeReminderItem(
    val id: String,
    val category: String, // "LOW_STOCK" | "DUE"
    val title: String,
    val subtitle: String,
    val badgeText: String,
    val targetCode: String = "",
    val isReceivable: Boolean = false,
    val isGiro: Boolean = false
)

data class HomeRecentSaleItem(
    val id: String,
    val timeLabel: String,
    val customer: String,
    val method: String,
    val status: String,
    val total: Long
)

data class HomeRecentPurchaseItem(
    val id: String,
    val timeLabel: String,
    val supplier: String,
    val method: String,
    val status: String,
    val total: Long
)

data class CustomerLoyaltyHistory(
    val customerCode: String,
    val customerName: String,
    val currentPoints: Int,
    val expiredDate: String,
    val entries: List<LoyaltyHistoryEntry>
)

data class LoyaltyHistoryEntry(
    val date: String,
    val refNo: String,
    val description: String,
    val pointsDelta: Int
)

data class ScannedProductResult(
    val kodeBarang: String,
    val barcode: String,
    val namaBarang: String,
    val satuan: String,
    val rak: String,
    val stokSistem: Int,
    val hargaJual: Long,
    val barcode2: String = "",
    val alias: String = "",
    val satuanDasar: String = "",
    val jmlKonversi: Int = 1,
    val sumberHarga: String = "",
    val bonusItems: List<CartPromoBonusItem> = emptyList()
)

data class CartPromoBonusItem(
    val kodeBarang: String,
    val namaBarang: String,
    val qty: Double = 1.0,
    val satuan: String = ""
)

data class CartPromoResult(
    val totalBelanja: Long,
    val diskonNominal: Long = 0L,
    val diskonPersen: Double = 0.0,
    val keterangan: String = "",
    val voucherCode: String = "",
    val bonusItems: List<CartPromoBonusItem> = emptyList()
)

data class UnitConversionRow(
    val kodeSatuan: String,
    val jmlKonversi: Int,
    val hrgPersatuan: Long,
    val sBarcode: String = ""
)

data class BundleComponentRow(
    val kodeBarang: String,
    val namaBarang: String = "",
    val jml: Double = 1.0,
    val satuan: String = "",
    val hrgBeli: Long = 0L,
    val stok: Double = 0.0,
    val subtotalHpp: Long = 0L,
    val maxPackages: Int = 0,
    val isStockBottleneck: Boolean = false,
    val jenis: String = ""
)

data class BundleSummary(
    val componentCount: Int = 0,
    val totalEstimatedHpp: Long = 0L,
    val hargaJual: Long = 0L,
    val estimatedProfit: Long = 0L,
    val estimatedMarginPercent: Double = 0.0,
    val effectiveBundleStock: Int = 0,
    val bottleneckKode: String = "",
    val bottleneckNama: String = ""
)

data class ItemAdvancedDetail(
    val kodeBarang: String,
    val pricing: ItemPricingRequest = ItemPricingRequest(),
    val units: List<UnitConversionRow> = emptyList(),
    val bundleComponents: List<BundleComponentRow> = emptyList(),
    val bundleSummary: BundleSummary? = null,
    val effectiveBundleStock: Int? = null
)

data class LowStockSuggestionRow(
    val kodeBarang: String,
    val namaBarang: String,
    val satuan: String,
    val stokAkhir: Int,
    val stokMin: Int,
    val suggestedQty: Int,
    val hargaBeli: Long,
    val pemasok: String
)

data class SupplierOpenPayableRow(
    val notrans: String,
    val tglTrans: String,
    val setoranKe: Int,
    val tglSetor: String,
    val jmlBayar: Long,
    val jmlTerbayar: Long,
    val sisa: Long
)

