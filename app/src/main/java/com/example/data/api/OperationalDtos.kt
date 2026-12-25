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
    val jenis: String, // "KERTAS" | "LOGAM"
    val nominal: Double,
    val jml: Int
)

@JsonClass(generateAdapter = true)
data class SetoranKasirRequest(
    val saldoAwal: Double = 0.0,
    val jmlSetor: Double,
    val jmlTransTunai: Double = 0.0,
    val catatan: String? = null,
    val denominations: List<SetoranDenomItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OpenShiftRequest(
    val saldoAwal: Double = 0.0,
    val keterangan: String? = null
)

@JsonClass(generateAdapter = true)
data class CloseShiftRequest(
    val tunaiAktual: Double = 0.0,
    val kreditAktual: Double = 0.0,
    val kartuKreditAktual: Double = 0.0,
    val debetAktual: Double = 0.0,
    val poinAktual: Double = 0.0,
    val voucherAktual: Double = 0.0,
    val keterangan: String? = null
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
    val catatan: String
)

data class InventoryOverviewSummary(
    val totalStockValue: Long = 0L,
    val outOfStockCount: Int = 0,
    val lowStockCount: Int = 0,
    val needsReorderCount: Int = 0,
    val fromServer: Boolean = false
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
    val category: PromoCategory = PromoCategory.QTY
)

data class VoucherRow(
    val kodeVoucher: String,
    val nilai: Long,
    val kuota: Int,
    val tglMulai: String,
    val tglAkhir: String,
    val isActive: Boolean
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

data class CashShiftRow(
    val tid: String,
    val tglBuka: String,
    val usrId: String,
    val saldoAwal: Long,
    val tunaiAktual: Long,
    val isOpen: Boolean
)

data class CashDepositRow(
    val tanggal: String,
    val usrId: String,
    val catatan: String,
    val jmlSetor: Long,
    val status: String
)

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

data class ServerStoreSettings(
    val namaPerusahaan: String = "",
    val alamat: String = "",
    val telp: String = "",
    val updateHrgJual: Boolean = false
)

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
    val alias: String = ""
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

