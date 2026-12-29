package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.AppLanguageOption
import com.example.data.AppPreferences
import com.example.data.AppPreferencesStore
import com.example.data.StockOpnameMode
import com.example.data.BackOfficeRepository
import com.example.data.BilyetGiroEntity
import com.example.data.BulkAttributePatch
import com.example.data.BulkPricingPreviewRow
import com.example.data.CustomerBulkPatch
import com.example.data.CustomerEntity
import com.example.data.DraftBannerSummary
import com.example.data.EmployeeBulkPatch
import com.example.data.EmployeeEntity
import com.example.data.GeneratedPdfInfo
import com.example.data.HomeDashboardCacheBundle
import com.example.data.HomeDashboardCacheCodec
import com.example.data.HomeDashboardCacheEntry
import com.example.data.InstallmentPaymentEntity
import com.example.data.LocalDraftCodec
import com.example.data.LoyaltySettings
import com.example.data.MasterDraftKind
import com.example.data.MasterDraftPayload
import com.example.data.MasterItemEntity
import com.example.data.MutationResult
import com.example.data.PrinterLabelSettings
import com.example.data.ProductAuditDetail
import com.example.data.PurchaseOrderEntity
import com.example.data.PurchasePriceHistoryEntity
import com.example.data.ReportFilterState
import com.example.data.ReportSnapshot
import com.example.data.SaleEntity
import com.example.data.SupplierBulkPatch
import com.example.data.SupplierEntity
import com.example.data.ThemePreference
import com.example.data.TransactionReturnEntity
import com.example.data.LabelPdfExporter
import com.example.data.OperationalRepository
import com.example.data.ReportExporter
import com.example.data.TransactionExporter
import com.example.BuildConfig
import com.example.data.ai.AiProviderConfig
import com.example.data.ai.GoodsReceiptDraft
import com.example.data.ai.ParsedReceiptResult
import com.example.data.ai.ReceiptImageHelper
import com.example.data.ai.ReceiptMode
import com.example.data.ai.ReceiptMultiPageMerger
import com.example.data.ai.ReceiptPageEntry
import com.example.data.ai.ReceiptPageStatus
import com.example.data.ai.ReceiptParseOutcome
import com.example.data.ai.SumopodBalanceInfo
import com.example.data.ai.resolveEffectiveSumopodApiKey
import com.example.data.ai.resolveEffectiveTavilyApiKey
import com.example.data.ai.analyst.AnalystChatMessage
import com.example.data.ai.analyst.AnalystChatRole
import com.example.data.ai.analyst.AnalystContextFilter
import com.example.data.ai.analyst.AnalystStructuredCard
import com.example.data.ai.analyst.DataAnalystOrchestrator
import com.example.data.ai.analyst.DataAnalystSkillLoader
import com.example.data.ai.analyst.DataAnalystSkillManifest
import com.example.data.ai.analyst.LiveStoreToolBridge
import com.example.data.ai.analyst.OperationalDataSnapshot
import com.example.data.ai.analyst.ReadOnlyOperationalQueryExecutor
import com.example.data.ai.analyst.SyncFreshnessMeta
import com.example.data.api.ApiResult
import com.example.data.api.BarcodePdfRequest
import com.example.data.api.BatchPayItem
import com.example.data.api.BundleComponentRequest
import com.example.data.api.CustomerLoyaltyHistory
import com.example.data.api.HomeDashboardParser
import com.example.data.api.HomeDashboardSnapshot
import com.example.data.api.HomePeriod
import com.example.data.api.HomeRecentPurchaseItem
import com.example.data.api.HomeRecentSaleItem
import com.example.data.api.HomeReminderItem
import com.example.data.api.ItemAdvancedDetail
import com.example.data.api.ItemPricingRequest
import com.example.data.api.KasirApiClient
import com.example.data.api.KasirDtoMappers
import com.example.data.api.LowStockSuggestionRow
import com.example.data.api.MasterLookupStore
import com.example.data.api.RbacPermissions
import com.example.data.api.ReceiveOrderRequest
import com.example.data.api.SupplierOpenPayableRow
import com.example.data.api.UnitConversionRequest
import com.example.ui.components.PluLookupResult
import com.example.ui.theme.BackdropSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

enum class AppDestination(
    val title: String,
    val subtitle: String,
    val isSubView: Boolean = false
) {
    HOME("Beranda", "BackOffice • Fluent 2"),
    MASTER("Katalog & Master", "Barang, Pelanggan, Pemasok, Karyawan"),
    SALES("Penjualan & Piutang", "Riwayat Jual, Retur & Cicilan"),
    PURCHASING("Pembelian & GRN", "PO, Pembelian, Hutang & Retur"),
    MORE("Lainnya", "Semua Modul BackOffice"),
    STOCK_OPNAME("Stok Opname", "Hitung Fisik & Scan Barcode", isSubView = true),
    INVENTORY("Inventori & Mutasi", "Stok Gudang, Kartu Stok & Mutasi", isSubView = true),
    PROMO_VOUCHER("Promo & Voucher", "Diskon Qty & Voucher Belanja", isSubView = true),
    REFERENCES("Referensi Master", "Divisi, Kelompok, Satuan, Gudang, Rak & Lainnya", isSubView = true),
    FINANCE("Keuangan", "Petty Cash, Shift & Setoran Kasir", isSubView = true),
    REPORTS("Laporan & Analisis", "14 Laporan Analitik", isSubView = true),
    AI_ASSISTANT("Asisten AI", "Analis Data Operasional", isSubView = true),
    PDF_REPORTS("Cetak PDF", "15 Laporan A4 Portrait", isSubView = true),
    DOCUMENT_PDF_PREVIEW("Pratinjau Dokumen PDF", "Cetak & Bagikan Dokumen A4", isSubView = true),
    MASTER_EDITOR("Editor Master", "Barang, Pelanggan, Pemasok & Karyawan", isSubView = true),
    PURCHASE_EDITOR("Editor Pembelian", "Pesanan PO & Pembelian Langsung", isSubView = true),
    DIRECT_PURCHASE_PICKER("Pilih Barang Pembelian", "Multi-select katalog untuk Beli Langsung", isSubView = true),
    GOODS_RECEIPT_EDITOR("Terima Barang & Struk AI", "GRN & Rekonsiliasi Struk", isSubView = true),
    ADMIN("Admin", "User, Hak Akses, Toko, Log & Backup", isSubView = true),
    SETTINGS("Pengaturan", "Tampilan, Printer & Loyalitas", isSubView = true),
    ABOUT("Tentang", "Versi, tautan & info aplikasi", isSubView = true)
}

enum class MasterTab(val label: String) {
    ITEMS("Barang"),
    CUSTOMERS("Pelanggan"),
    SUPPLIERS("Pemasok"),
    EMPLOYEES("Karyawan")
}

enum class SalesTab(val label: String) {
    HISTORY("Riwayat Jual"),
    RETURNS("Retur Jual"),
    RECEIVABLES("Piutang & Cicilan")
}

enum class PurchasingTab(val label: String) {
    RECEIPTS_PO("Pembelian & PO"),
    PAYABLES("Hutang & Cicilan"),
    RETURNS("Retur Beli"),
    CONSIGNMENT("Konsinyasi")
}

enum class ItemSortOption(val label: String) {
    NEWEST("Terbaru"),
    NAME_ASC("Nama (A–Z)"),
    NAME_DESC("Nama (Z–A)"),
    CODE_ASC("Kode"),
    PRICE_DESC("Harga Tertinggi"),
    PRICE_ASC("Harga Terendah"),
    STOCK_ASC("Stok Terendah"),
    MAX_STOCK_DESC("Stok Maks Terbesar"),
    MAX_STOCK_ASC("Stok Maks Terkecil")
}

enum class CustomerSortOption(val label: String) {
    NAME_ASC("Nama (A–Z)"),
    NAME_DESC("Nama (Z–A)"),
    CODE_ASC("Kode"),
    POINTS_DESC("Poin Tertinggi"),
    DEBT_DESC("Piutang Tertinggi")
}

enum class SupplierSortOption(val label: String) {
    NAME_ASC("Nama (A–Z)"),
    NAME_DESC("Nama (Z–A)"),
    CODE_ASC("Kode"),
    DEBT_DESC("Hutang Tertinggi"),
    LIMIT_DESC("Limit Terbesar")
}

enum class EmployeeSortOption(val label: String) {
    NAME_ASC("Nama (A–Z)"),
    NAME_DESC("Nama (Z–A)"),
    CODE_ASC("Kode"),
    ROLE_ASC("Jabatan")
}

enum class TxSortOption(val label: String) {
    NEWEST("Terbaru"),
    TOTAL_DESC("Total Tertinggi"),
    TOTAL_ASC("Total Terendah")
}

enum class FilterDrawerType(val title: String) {
    ITEMS("Filter Barang"),
    CUSTOMERS("Filter Pelanggan"),
    SUPPLIERS("Filter Pemasok"),
    EMPLOYEES("Filter Karyawan"),
    SALES("Filter Penjualan"),
    PO("Filter Pembelian (PO)")
}

sealed interface ActiveSheet {
    data object Profile : ActiveSheet
    data object ChangePassword : ActiveSheet
    data class ItemDetail(val item: MasterItemEntity) : ActiveSheet
    data class ItemEditor(val item: MasterItemEntity?) : ActiveSheet
    data class BundleEditor(
        val item: MasterItemEntity,
        val initialDetail: ItemAdvancedDetail? = null,
        val returnToItemEditor: Boolean = false
    ) : ActiveSheet
    data class CustomerDetail(val customer: CustomerEntity) : ActiveSheet
    data class CustomerEditor(val customer: CustomerEntity?) : ActiveSheet
    data object CustomerBulkOptions : ActiveSheet
    data class SupplierDetail(val supplier: SupplierEntity) : ActiveSheet
    data class SupplierEditor(val supplier: SupplierEntity?) : ActiveSheet
    data object SupplierBulkOptions : ActiveSheet
    data class EmployeeDetail(val employee: EmployeeEntity) : ActiveSheet
    data class EmployeeEditor(val employee: EmployeeEntity?) : ActiveSheet
    data object EmployeeBulkOptions : ActiveSheet
    data class BulkAction(val type: BulkActionType) : ActiveSheet
    data object BulkBundleCreate : ActiveSheet
    data class MassPoSupplierConfirm(
        val items: List<MasterItemEntity>,
        val distinctSuppliers: List<String>,
        val recommendedSupplier: String
    ) : ActiveSheet
    data class BulkDeleteConfirm(val tab: MasterTab, val count: Int) : ActiveSheet
    data class BulkDeactivateConfirm(val tab: MasterTab, val count: Int) : ActiveSheet
    data class BulkExportPicker(val tab: MasterTab) : ActiveSheet
    data class CustomerExtendExpired(val codes: List<String>, val targetLabel: String) : ActiveSheet
    data class ResetPointsConfirm(val isEmployee: Boolean, val codes: List<String>, val targetLabel: String) : ActiveSheet
    data class CustomerLoyaltyHistorySheet(val customer: CustomerEntity) : ActiveSheet
    data class EmployeePointAdjust(val employee: EmployeeEntity) : ActiveSheet
    data class BulkReceivePoWarehouse(val pendingCount: Int) : ActiveSheet
    data class BulkDeletePoConfirm(val pendingCount: Int) : ActiveSheet
    data class SaleDetail(val sale: SaleEntity) : ActiveSheet
    data class SaleReturnForm(val sale: SaleEntity) : ActiveSheet
    data class ReceivablePaymentForm(
        val sale: SaleEntity,
        val selectedSetoranKe: Int? = null,
        val scheduleRows: List<com.example.data.api.InstallmentScheduleRow> = emptyList(),
        val creditSummary: com.example.data.api.SaleCreditSummary? = null
    ) : ActiveSheet
    data class ReturnDetail(val ret: TransactionReturnEntity) : ActiveSheet
    data class NewPo(
        val prefillSupplier: String? = null,
        val prefillItems: Map<String, Int> = emptyMap(),
        val defaultReceiveImmediately: Boolean = true,
        val initialDraftSession: ActivePurchaseDraftSession? = null
    ) : ActiveSheet
    data class PoDetail(val po: PurchaseOrderEntity) : ActiveSheet
    data class ReceivePoDetail(val po: PurchaseOrderEntity) : ActiveSheet
    data class GoodsReceipt(val draft: GoodsReceiptDraft) : ActiveSheet
    data class PurchaseReturnForm(val po: PurchaseOrderEntity) : ActiveSheet
    data class PayablePaymentForm(val po: PurchaseOrderEntity) : ActiveSheet
    data object ResetCacheConfirm : ActiveSheet
}

enum class BulkActionType { PRICING, ATTRIBUTES, BARCODE, PRICETAG }

data class ActivePurchaseDraftSession(
    val receiveImmediately: Boolean = true,
    val supplier: String = "",
    val warehouse: String = "",
    val paymentMethod: String = "Tunai",
    val assignedBuyer: String = "",
    val eta: String = "27 Des 2026",
    val notes: String = "",
    val noFaktur: String = "",
    val potonganText: String = "",
    val biayaLainText: String = "",
    val jmlBayarText: String = "",
    val jmlCicilanText: String = "",
    val dueDateIso: String = "",
    val manualTotalText: String = "",
    val openPdfAfterSave: Boolean = true,
    val draftLines: Map<String, Int> = emptyMap(),
    val lineUnits: Map<String, String> = emptyMap(),
    val linePrices: Map<String, Long> = emptyMap()
)

data class MasterEditorSession(
    val kind: MasterDraftKind,
    val item: MasterItemEntity? = null,
    val customer: CustomerEntity? = null,
    val supplier: SupplierEntity? = null,
    val employee: EmployeeEntity? = null,
    val draftPrefill: MasterDraftPayload? = null,
    val originDestination: AppDestination = AppDestination.MASTER,
    val sessionKey: Long = System.currentTimeMillis()
)

data class SnackbarState(
    val id: Long = System.currentTimeMillis(),
    val message: String,
    val actionLabel: String? = "Tutup",
    val isWarning: Boolean = false
)

enum class DocumentPdfKind {
    PURCHASE_ORDER,
    SALE_RECEIPT,
    RETURN_NOTE,
    GIRO_MEMO
}

data class DocumentPdfPreviewPayload(
    val kind: DocumentPdfKind,
    val title: String,
    val subtitle: String,
    val docNumber: String,
    val po: PurchaseOrderEntity? = null,
    val sale: SaleEntity? = null,
    val ret: TransactionReturnEntity? = null,
    val giro: BilyetGiroEntity? = null
)

data class DraftBannerSummaries(
    val master: DraftBannerSummary? = null,
    val purchase: DraftBannerSummary? = null,
    val goodsReceipt: DraftBannerSummary? = null,
    val stockOpname: DraftBannerSummary? = null
)

data class MainUiState(
    val isAuthBootstrapping: Boolean = true,
    val isAuthenticated: Boolean = false,
    val isLoggingIn: Boolean = false,
    val isSyncing: Boolean = false,
    val isServerOnline: Boolean = false,
    val authUsrId: String = "",
    val authUserName: String = "Admin",
    val authUserRole: String = "Administrator",
    val destination: AppDestination = AppDestination.HOME,
    val showConnectionBanner: Boolean = true,
    val lastSyncLabel: String = "Belum sinkron",
    val homePeriod: HomePeriod = HomePeriod.TODAY,
    val homeCustomFromIso: String = HomeDashboardParser.todayIso(),
    val homeCustomToIso: String = HomeDashboardParser.todayIso(),
    val isHomeLoading: Boolean = false,
    val homeRefreshingTargetLabel: String? = null,
    val homeDashboard: HomeDashboardSnapshot = HomeDashboardSnapshot.empty(),
    val homeReminders: List<HomeReminderItem> = emptyList(),
    val homeRecentSales: List<HomeRecentSaleItem> = emptyList(),
    val homeRecentPurchases: List<HomeRecentPurchaseItem> = emptyList(),
    val rbac: RbacPermissions = RbacPermissions(),
    val pendingKartuStokCode: String? = null,
    val pendingOpnameRack: String? = null,
    val isBulkBusy: Boolean = false,
    val settingsInitialTab: Int = 0,
    val masterTab: MasterTab = MasterTab.ITEMS,

    // Filter & Sort: Master Barang
    val itemSearch: String = "",
    val itemCategoryFilter: String = "Semua", // Divisi
    val itemGroupFilter: String = "Semua", // Kelompok (dependen Divisi)
    val itemUnitFilter: String = "Semua", // Satuan
    val itemRackFilter: String = "Semua", // Rak
    val itemSupplierFilter: String = "Semua", // Pemasok
    val itemStockFilter: String = "Semua", // Semua, Tersedia, Menipis, Habis, Perlu Restok
    val itemTypeFilter: String = "Semua", // Barang, BHP, Barang Gabungan, Jasa
    val itemConsignmentFilter: String = "Semua", // Semua, Ya, Tidak
    val itemStatusFilter: String = "Semua", // Semua, Aktif, Nonaktif
    val itemCodesFilter: Set<String> = emptySet(),
    val itemCodesFilterLabel: String = "",
    val itemSortOption: ItemSortOption = ItemSortOption.NEWEST,
    val selectedItemIds: Set<String> = emptySet(),

    // Filter & Sort: Master Pelanggan
    val customerSearch: String = "",
    val customerCityFilter: String = "Semua",
    val customerTierFilter: String = "Semua", // Level 1..5
    val customerMemberFilter: String = "Semua Member", // Masa Aktif, Akan Expired (30hr), Sudah Expired, Punya Poin, Ada Piutang
    val customerStatusFilter: String = "Semua",
    val customerSortOption: CustomerSortOption = CustomerSortOption.NAME_ASC,
    val selectedCustomerIds: Set<String> = emptySet(),

    // Filter & Sort: Master Pemasok
    val supplierSearch: String = "",
    val supplierCityFilter: String = "Semua",
    val supplierStatusFilter: String = "Semua",
    val supplierDebtFilter: String = "Semua Hutang", // Ada Hutang, Lunas, Punya Limit
    val supplierSortOption: SupplierSortOption = SupplierSortOption.NAME_ASC,
    val selectedSupplierIds: Set<String> = emptySet(),

    // Filter & Sort: Master Karyawan
    val employeeSearch: String = "",
    val employeeRoleFilter: String = "Semua",
    val employeeCommissionFilter: String = "Semua", // Semua, Ya, Tidak
    val employeeStatusFilter: String = "Semua",
    val employeeSortOption: EmployeeSortOption = EmployeeSortOption.NAME_ASC,
    val selectedEmployeeIds: Set<String> = emptySet(),

    // Filter & Sort: Penjualan (3 sub-tab)
    val salesTab: SalesTab = SalesTab.HISTORY,
    val salesSearch: String = "",
    val salesPeriodFilter: String = "Bulan Ini", // Semua, Hari Ini, 7 Hari, Bulan Ini, Kustom
    val salesCustomFromIso: String = FilterDateUtils.currentMonthRange().first,
    val salesCustomToIso: String = FilterDateUtils.currentMonthRange().second,
    val salesCustomerFilter: String = "Semua",
    val salesCashierFilter: String = "Semua",
    val salesMethodFilter: String = "Semua",
    val salesStatusFilter: String = "Semua",
    val salesReceivableFilter: String = "Semua", // Semua, Belum Lunas, Jatuh Tempo, Lunas
    val salesSortOption: TxSortOption = TxSortOption.NEWEST,
    val selectedSalesIds: Set<String> = emptySet(),
    val salesMeta: KasirDtoMappers.SalesSummaryMeta = KasirDtoMappers.SalesSummaryMeta(),
    val saleCreditSummaries: Map<String, com.example.data.api.SaleCreditSummary> = emptyMap(),
    val saleInstallmentSchedules: Map<String, List<com.example.data.api.InstallmentScheduleRow>> = emptyMap(),
    val receivableMetaById: Map<String, com.example.data.api.ReceivableCreditMeta> = emptyMap(),
    val isSalesLoading: Boolean = false,
    val isSalesRefreshing: Boolean = false,
    val salesPage: Int = 1,
    val salesHasMore: Boolean = false,
    val salesTotalCount: Int = 0,
    val isSalesLoadingMore: Boolean = false,
    val isSalesExhaustingSearch: Boolean = false,
    val salesSearchAutoCapReached: Boolean = false,

    // Filter & Sort: Pembelian (3 sub-tab)
    val purchasingTab: PurchasingTab = PurchasingTab.RECEIPTS_PO,
    val poSearch: String = "",
    val poPeriodFilter: String = "Bulan Ini", // Semua, Hari Ini, 7 Hari, Bulan Ini, Kustom
    val poCustomFromIso: String = FilterDateUtils.currentMonthRange().first,
    val poCustomToIso: String = FilterDateUtils.currentMonthRange().second,
    val poSupplierFilter: String = "Semua",
    val poStatusFilter: String = "Semua", // Semua, Menunggu, Dikirim, Diterima
    val poPaymentMethodFilter: String = "Semua",
    val poPayableStatusFilter: String = "Semua", // Semua, Belum Lunas, Sebagian, Lunas
    val poSortOption: TxSortOption = TxSortOption.NEWEST,
    val selectedPoIds: Set<String> = emptySet(),
    val purchasingMeta: KasirDtoMappers.PurchasingSummaryMeta = KasirDtoMappers.PurchasingSummaryMeta(),
    val isPurchasingLoading: Boolean = false,
    val isPurchasingRefreshing: Boolean = false,
    val poPage: Int = 1,
    val poHasMore: Boolean = false,
    val poTotalCount: Int = 0,
    val isPoLoadingMore: Boolean = false,
    val isPoExhaustingSearch: Boolean = false,
    val poSearchAutoCapReached: Boolean = false,

    val reportFilter: ReportFilterState = ReportFilterState(),
    val documentPdfPayload: DocumentPdfPreviewPayload? = null,
    val previousDestinationBeforePdf: AppDestination = AppDestination.PURCHASING,
    val activeFilterDrawer: FilterDrawerType? = null,
    val activeSheet: ActiveSheet? = null,
    val snackbar: SnackbarState? = null,
    val isAiScanningReceipt: Boolean = false,
    val aiScanStageLabel: String? = null,
    val aiScanStatusBanner: String? = null,
    val aiScanNeedsConfig: Boolean = false,
    val goodsReceiptSubmitStep: String? = null,
    val goodsReceiptSubmitError: String? = null,
    val activeMasterEditor: MasterEditorSession? = null,
    val activeGoodsReceiptDraft: GoodsReceiptDraft? = null,
    val goodsReceiptOriginDestination: AppDestination = AppDestination.PURCHASING,
    val directPickerAutoLaunchedFromEmptyForm: Boolean = false,
    val goodsReceiptAiCompletedToForm: Boolean = false,
    val isPreparingCart: Boolean = false,
    val pendingCartReplacement: PendingCartReplacement? = null,
    val lastCommittedReceipt: com.example.ui.screens.CommittedPurchaseReceipt? = null,
    val purchaseDraftSession: ActivePurchaseDraftSession? = null,
    val purchaseEditorLineNotes: Map<String, String> = emptyMap(),
    val purchaseEditorOriginDestination: AppDestination = AppDestination.PURCHASING,
    val purchaseEditorSessionKey: Long = 0L,
    val isPickingItemsForPurchaseDraft: Boolean = false,
    val isPickingItemsForPurchaseCart: Boolean = false,
    val assignNewSupplierToActiveCart: Boolean = false,
    val analystMessages: List<AnalystChatMessage> = emptyList(),
    val isAnalystBusy: Boolean = false,
    val analystProgressLabel: String? = null,
    val analystFilter: AnalystContextFilter = AnalystContextFilter(),
    val aiAssistantOriginDestination: AppDestination = AppDestination.MORE
) {
    val activeItemFilterCount: Int
        get() = listOf(
            itemCategoryFilter != "Semua",
            itemGroupFilter != "Semua",
            itemUnitFilter != "Semua",
            itemRackFilter != "Semua",
            itemSupplierFilter != "Semua",
            itemStockFilter != "Semua",
            itemTypeFilter != "Semua",
            itemConsignmentFilter != "Semua",
            itemStatusFilter != "Semua",
            itemCodesFilter.isNotEmpty(),
            itemSortOption != ItemSortOption.NEWEST
        ).count { it }

    val activeCustomerFilterCount: Int
        get() = listOf(
            customerCityFilter != "Semua",
            customerTierFilter != "Semua",
            customerMemberFilter != "Semua Member",
            customerStatusFilter != "Semua",
            customerSortOption != CustomerSortOption.NAME_ASC
        ).count { it }

    val activeSupplierFilterCount: Int
        get() = listOf(
            supplierCityFilter != "Semua",
            supplierStatusFilter != "Semua",
            supplierDebtFilter != "Semua Hutang",
            supplierSortOption != SupplierSortOption.NAME_ASC
        ).count { it }

    val activeEmployeeFilterCount: Int
        get() = listOf(
            employeeRoleFilter != "Semua",
            employeeCommissionFilter != "Semua",
            employeeStatusFilter != "Semua",
            employeeSortOption != EmployeeSortOption.NAME_ASC
        ).count { it }

    val activeSalesFilterCount: Int
        get() = listOf(
            salesPeriodFilter != "Bulan Ini",
            salesCustomerFilter != "Semua",
            salesCashierFilter != "Semua",
            salesMethodFilter != "Semua",
            salesStatusFilter != "Semua",
            salesReceivableFilter != "Semua",
            salesSortOption != TxSortOption.NEWEST
        ).count { it }

    val activePoFilterCount: Int
        get() = listOf(
            poPeriodFilter != "Bulan Ini",
            poSupplierFilter != "Semua",
            poStatusFilter != "Semua",
            poPaymentMethodFilter != "Semua",
            poPayableStatusFilter != "Semua",
            poSortOption != TxSortOption.NEWEST
        ).count { it }

    val hasActiveItemFilters: Boolean
        get() = itemSearch.isNotBlank() || activeItemFilterCount > 0

    val hasActiveCustomerFilters: Boolean
        get() = customerSearch.isNotBlank() || activeCustomerFilterCount > 0

    val hasActiveSupplierFilters: Boolean
        get() = supplierSearch.isNotBlank() || activeSupplierFilterCount > 0

    val hasActiveEmployeeFilters: Boolean
        get() = employeeSearch.isNotBlank() || activeEmployeeFilterCount > 0

    val hasActiveSalesFilters: Boolean
        get() = salesSearch.isNotBlank() || activeSalesFilterCount > 0

    val hasActivePoFilters: Boolean
        get() = poSearch.isNotBlank() || activePoFilterCount > 0

    val activeMasterSelectedIds: Set<String>
        get() = when (masterTab) {
            MasterTab.ITEMS -> selectedItemIds
            MasterTab.CUSTOMERS -> selectedCustomerIds
            MasterTab.SUPPLIERS -> selectedSupplierIds
            MasterTab.EMPLOYEES -> selectedEmployeeIds
        }

    val activeMasterSelectedCount: Int
        get() = activeMasterSelectedIds.size

    val isMasterSelectionMode: Boolean
        get() = activeMasterSelectedCount > 0

    val isSalesSelectionMode: Boolean
        get() = selectedSalesIds.isNotEmpty()

    val isPoSelectionMode: Boolean
        get() = selectedPoIds.isNotEmpty()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getInstance(application)
    internal val prefsStore = AppPreferencesStore(application)
    private val apiClient = KasirApiClient(
        onUnauthorized = { handleSessionExpired() }
    )
    internal val repository = BackOfficeRepository(database.backOfficeDao(), apiClient)
    internal val operationalRepo = OperationalRepository(apiClient, database.backOfficeDao())
    val operational: OperationalController = OperationalController(
        scope = viewModelScope,
        repo = operationalRepo,
        prefsStore = prefsStore,
        onToast = { msg, warn -> showToast(msg, isWarning = warn) },
        onUnauthorized = { handleSessionExpired() },
        onAfterStockChanged = { triggerSync(silent = true) },
        onRefreshLookups = { triggerSync(silent = true) }
    )

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    internal val currentUiState: MainUiState
        get() = _uiState.value

    internal fun updateUiState(transform: (MainUiState) -> MainUiState) {
        _uiState.update(transform)
    }

    val preferences: StateFlow<AppPreferences> = prefsStore.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPreferences())

    val draftSummaries: StateFlow<DraftBannerSummaries> = prefsStore.preferences
        .map { prefs ->
            DraftBannerSummaries(
                master = LocalDraftCodec.summarizeMasterDraft(prefs.masterDraftJson),
                purchase = LocalDraftCodec.summarizePurchaseDraft(prefs.purchaseDraftJson),
                goodsReceipt = LocalDraftCodec.summarizeGoodsReceiptDraft(prefs.goodsReceiptDraftJson),
                stockOpname = LocalDraftCodec.summarizeStockOpnameDraft(prefs.stockOpnameDraftJson)
            )
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DraftBannerSummaries())

    val items: StateFlow<List<MasterItemEntity>> = repository.items
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val customers: StateFlow<List<CustomerEntity>> = repository.customers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val suppliers: StateFlow<List<SupplierEntity>> = repository.suppliers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val employees: StateFlow<List<EmployeeEntity>> = repository.employees
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val sales: StateFlow<List<SaleEntity>> = repository.sales
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val purchaseOrders: StateFlow<List<PurchaseOrderEntity>> = repository.purchaseOrders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val transactionReturns: StateFlow<List<TransactionReturnEntity>> = repository.transactionReturns
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val installments: StateFlow<List<InstallmentPaymentEntity>> = repository.installments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val bilyetGiros: StateFlow<List<BilyetGiroEntity>> = repository.bilyetGiros
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val purchasePriceHistory: StateFlow<List<PurchasePriceHistoryEntity>> = repository.purchasePriceHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var snackbarJob: Job? = null
    private var detailLoadJob: Job? = null
    private var detailLoadVersion: Long = 0L
    private var syncJob: Job? = null
    private var homeJob: Job? = null
    private var salesJob: Job? = null
    private var purchasingJob: Job? = null
    private var salesLoadMoreJob: Job? = null
    private var poLoadMoreJob: Job? = null
    private var salesSearchExhaustJob: Job? = null
    private var poSearchExhaustJob: Job? = null
    internal var analystJob: Job? = null
    internal val analystOrchestrator = DataAnalystOrchestrator()
    internal var cachedAnalystManifest: DataAnalystSkillManifest? = null
    private val _analystManifest = MutableStateFlow<DataAnalystSkillManifest?>(null)
    val analystManifest: StateFlow<DataAnalystSkillManifest?> = _analystManifest.asStateFlow()

    internal fun updateAnalystManifestState(manifest: DataAnalystSkillManifest?) {
        _analystManifest.value = manifest
    }

    private var lastSalesSyncAtMs: Long = 0L
    private var lastPurchasingSyncAtMs: Long = 0L
    private var salesDirty: Boolean = false
    internal var purchasingDirty: Boolean = false

    private val homePeriodCache = linkedMapOf<String, HomeDashboardCacheEntry>()
    private var activeServerUrl: String = ""
    private var homeCacheOwnerKey: String = ""
    private var homeCacheDateIso: String = ""
    private var homeRequestSeq: Long = 0L
    private var lastRemindersFetchedAtMs: Long = 0L

    private companion object {
        const val TAB_REFRESH_TTL_MS = 45_000L
        const val HOME_REMINDERS_TTL_MS = 30_000L
        const val MAX_AUTO_SEARCH_PAGES = 10
        const val SEARCH_DEBOUNCE_MS = 350L
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = DataAnalystSkillLoader.loadFromAssets(getApplication()).manifest
            if (loaded != null) {
                cachedAnalystManifest = loaded
                _analystManifest.value = loaded
            }
        }
        viewModelScope.launch(Dispatchers.Default) {
            val saved = prefsStore.preferences.first()
            val cachedSuppliers = repository.suppliers.first()
            if (saved.masterLookupsJson.isNotBlank() || cachedSuppliers.isNotEmpty()) {
                MasterLookupStore.updateFromJson(
                    saved.masterLookupsJson.takeIf { it.isNotBlank() },
                    cachedSuppliers
                )
            }
            activeServerUrl = HomeDashboardCacheCodec.normalizeServerUrl(saved.serverUrl)
            apiClient.updateBaseUrl(saved.serverUrl)
            if (saved.authToken.isNotBlank()) {
                apiClient.updateToken(saved.authToken)
                val cachedRbac = RbacPermissions(
                    allowedMenuIds = saved.allowedMenuIds,
                    isUnrestricted = saved.allowedMenuIds.isEmpty() ||
                        saved.authRole.contains("admin", true) ||
                        saved.authRole.contains("owner", true)
                )
                val todayIso = HomeDashboardParser.todayIso()
                val restored = HomeDashboardCacheCodec.decodeValidFor(
                    rawJson = saved.homeDashboardCacheJson,
                    expectedServerUrl = activeServerUrl,
                    expectedUsrId = saved.authUsrId,
                    todayIso = todayIso
                )
                homeCacheOwnerKey = "$activeServerUrl|${saved.authUsrId.trim()}"
                homeCacheDateIso = todayIso
                homePeriodCache.clear()
                var restoredPeriod = HomePeriod.TODAY
                var restoredFrom = HomeDashboardParser.todayIso()
                var restoredTo = restoredFrom
                var restoredDash = HomeDashboardSnapshot.empty()
                var restoredReminders: List<HomeReminderItem> = emptyList()
                var restoredRecent: List<HomeRecentSaleItem> = emptyList()
                var restoredRecentPurchases: List<HomeRecentPurchaseItem> = emptyList()
                if (restored != null) {
                    homePeriodCache.putAll(restored.entriesByKey)
                    lastRemindersFetchedAtMs = restored.remindersCachedAtEpochMs
                    restoredReminders = restored.reminders
                    restoredPeriod = restored.selectedPeriod
                    restoredFrom = restored.customFromIso.ifBlank { todayIso }
                    restoredTo = restored.customToIso.ifBlank { restoredFrom }
                    val targetKey = HomeDashboardCacheCodec.periodKey(restoredPeriod, restoredFrom, restoredTo)
                    val targetEntry = homePeriodCache[targetKey]
                        ?: homePeriodCache.values.maxByOrNull { it.cachedAtEpochMs }
                    if (targetEntry != null) {
                        restoredPeriod = targetEntry.period
                        restoredFrom = targetEntry.customFromIso.ifBlank { restoredFrom }
                        restoredTo = targetEntry.customToIso.ifBlank { restoredTo }
                        restoredDash = targetEntry.snapshot
                        restoredRecent = targetEntry.recentSales
                        restoredRecentPurchases = targetEntry.recentPurchases
                    }
                }
                _uiState.update {
                    it.copy(
                        isAuthenticated = true,
                        isAuthBootstrapping = false,
                        authUsrId = saved.authUsrId,
                        authUserName = saved.authDisplayName,
                        authUserRole = saved.authRole,
                        lastSyncLabel = saved.lastSyncLabel,
                        rbac = cachedRbac,
                        homePeriod = restoredPeriod,
                        homeCustomFromIso = restoredFrom,
                        homeCustomToIso = restoredTo,
                        homeRefreshingTargetLabel = null,
                        homeDashboard = restoredDash,
                        homeReminders = restoredReminders,
                        homeRecentSales = restoredRecent,
                        homeRecentPurchases = restoredRecentPurchases
                    )
                }
                triggerSync(silent = true)
            } else {
                repository.ensureSeeded()
                _uiState.update {
                    it.copy(
                        isAuthenticated = false,
                        isAuthBootstrapping = false
                    )
                }
            }
        }
    }

    private fun handleSessionExpired() {
        viewModelScope.launch {
            if (!_uiState.value.isAuthenticated) return@launch
            syncJob?.cancel()
            homeJob?.cancel()
            salesJob?.cancel()
            purchasingJob?.cancel()
            salesLoadMoreJob?.cancel()
            poLoadMoreJob?.cancel()
            salesSearchExhaustJob?.cancel()
            poSearchExhaustJob?.cancel()
            lastSalesSyncAtMs = 0L
            lastPurchasingSyncAtMs = 0L
            salesDirty = false
            purchasingDirty = false
            apiClient.updateToken(null)
            operational.resetOnLogout()
            clearHomeCache(clearDisk = false)
            prefsStore.clearAuthSession()
            _uiState.update {
                it.copy(
                    isAuthenticated = false,
                    isLoggingIn = false,
                    isSyncing = false,
                    isHomeLoading = false,
                    homeRefreshingTargetLabel = null,
                    isSalesLoading = false,
                    isSalesRefreshing = false,
                    isSalesLoadingMore = false,
                    isSalesExhaustingSearch = false,
                    salesSearchAutoCapReached = false,
                    salesPage = 1,
                    salesHasMore = false,
                    salesTotalCount = 0,
                    salesMeta = KasirDtoMappers.SalesSummaryMeta(),
                    isPurchasingLoading = false,
                    isPurchasingRefreshing = false,
                    isPoLoadingMore = false,
                    isPoExhaustingSearch = false,
                    poSearchAutoCapReached = false,
                    poPage = 1,
                    poHasMore = false,
                    poTotalCount = 0,
                    isServerOnline = false,
                    homeDashboard = HomeDashboardSnapshot.empty(it.homePeriod, it.homeCustomFromIso, it.homeCustomToIso),
                    homeReminders = emptyList(),
                    homeRecentSales = emptyList(),
                    homeRecentPurchases = emptyList(),
                    rbac = RbacPermissions(),
                    purchasingMeta = KasirDtoMappers.PurchasingSummaryMeta(),
                    activeSheet = null,
                    activeFilterDrawer = null,
                    selectedItemIds = emptySet(),
                    selectedCustomerIds = emptySet(),
                    selectedSupplierIds = emptySet(),
                    selectedEmployeeIds = emptySet(),
                    selectedSalesIds = emptySet(),
                    selectedPoIds = emptySet()
                )
            }
            showToast("Sesi habis (401). Silakan masuk kembali.", isWarning = true)
        }
    }

    // Auth
    fun login(serverUrl: String, username: String, password: String) {
        if (_uiState.value.isLoggingIn) return
        val normalized = KasirApiClient.normalizeBaseUrl(serverUrl)
        if (normalized == null) {
            showToast("Alamat server tidak valid. Contoh: https://domain atau 192.168.1.10:5050", isWarning = true)
            return
        }
        if (username.isBlank() || password.isBlank()) {
            showToast("Mohon isi User ID dan password.", isWarning = true)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true) }
            when (val result = repository.login(normalized, username.trim(), password)) {
                is ApiResult.Success -> {
                    val session = result.data
                    val normServer = HomeDashboardCacheCodec.normalizeServerUrl(normalized)
                    activeServerUrl = normServer
                    clearHomeCache(clearDisk = false)
                    homeCacheOwnerKey = "$normServer|${session.usrId.trim()}"
                    homeCacheDateIso = HomeDashboardParser.todayIso()
                    prefsStore.setServerUrl(normServer)
                    prefsStore.saveAuthSession(session)
                    _uiState.update {
                        it.copy(
                            isAuthenticated = true,
                            isAuthBootstrapping = false,
                            isLoggingIn = false,
                            isServerOnline = true,
                            authUsrId = session.usrId,
                            authUserName = session.displayName,
                            authUserRole = session.role,
                            homeRefreshingTargetLabel = null,
                            destination = AppDestination.HOME,
                            activeSheet = null
                        )
                    }
                    showToast("Selamat datang, ${session.displayName}!")
                    triggerSync(silent = true)
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isLoggingIn = false) }
                    showToast(result.message.ifBlank { "User ID atau password salah." }, isWarning = true)
                }
                is ApiResult.HttpError -> {
                    _uiState.update { it.copy(isLoggingIn = false) }
                    showToast(result.message, isWarning = true)
                }
                is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isLoggingIn = false) }
                    showToast(result.message, isWarning = true)
                }
            }
        }
    }

    fun logout() {
        syncJob?.cancel()
        homeJob?.cancel()
        salesJob?.cancel()
        purchasingJob?.cancel()
        salesLoadMoreJob?.cancel()
        poLoadMoreJob?.cancel()
        salesSearchExhaustJob?.cancel()
        poSearchExhaustJob?.cancel()
        lastSalesSyncAtMs = 0L
        lastPurchasingSyncAtMs = 0L
        salesDirty = false
        purchasingDirty = false
        apiClient.updateToken(null)
        com.example.data.api.SyncCacheState.clear()
        com.example.data.api.IdempotencyKeys.clearAll()
        operational.resetOnLogout()
        clearHomeCache(clearDisk = false)
        viewModelScope.launch { prefsStore.clearAuthSession() }
        _uiState.update {
            it.copy(
                isAuthenticated = false,
                isLoggingIn = false,
                isSyncing = false,
                isHomeLoading = false,
                homeRefreshingTargetLabel = null,
                isSalesLoading = false,
                isSalesRefreshing = false,
                isSalesLoadingMore = false,
                isSalesExhaustingSearch = false,
                salesSearchAutoCapReached = false,
                salesPage = 1,
                salesHasMore = false,
                salesTotalCount = 0,
                salesMeta = KasirDtoMappers.SalesSummaryMeta(),
                isPurchasingLoading = false,
                isPurchasingRefreshing = false,
                isPoLoadingMore = false,
                isPoExhaustingSearch = false,
                poSearchAutoCapReached = false,
                poPage = 1,
                poHasMore = false,
                poTotalCount = 0,
                isServerOnline = false,
                authUsrId = "",
                homeDashboard = HomeDashboardSnapshot.empty(it.homePeriod, it.homeCustomFromIso, it.homeCustomToIso),
                homeReminders = emptyList(),
                homeRecentSales = emptyList(),
                homeRecentPurchases = emptyList(),
                rbac = RbacPermissions(),
                purchasingMeta = KasirDtoMappers.PurchasingSummaryMeta(),
                activeSheet = null,
                activeFilterDrawer = null,
                selectedItemIds = emptySet(),
                selectedCustomerIds = emptySet(),
                selectedSupplierIds = emptySet(),
                selectedEmployeeIds = emptySet(),
                selectedSalesIds = emptySet(),
                selectedPoIds = emptySet()
            )
        }
    }

    private fun currentOwnerKey(usrId: String = _uiState.value.authUsrId): String {
        val base = activeServerUrl.ifBlank { HomeDashboardCacheCodec.normalizeServerUrl(preferences.value.serverUrl) }
        return "$base|${usrId.trim()}"
    }

    private fun ensureHomeCacheContextValid() {
        val owner = currentOwnerKey()
        val today = HomeDashboardParser.todayIso()
        if (homeCacheOwnerKey != owner || homeCacheDateIso != today) {
            homePeriodCache.clear()
            lastRemindersFetchedAtMs = 0L
            homeCacheOwnerKey = owner
            homeCacheDateIso = today
        }
    }

    private fun clearHomeCache(clearDisk: Boolean) {
        homeRequestSeq++
        homePeriodCache.clear()
        lastRemindersFetchedAtMs = 0L
        if (clearDisk) {
            viewModelScope.launch(Dispatchers.IO) {
                prefsStore.saveHomeDashboardCacheJson("")
            }
        }
    }

    private fun persistHomeCacheAsync() {
        val state = _uiState.value
        val usrId = state.authUsrId.trim()
        val server = activeServerUrl.ifBlank { HomeDashboardCacheCodec.normalizeServerUrl(preferences.value.serverUrl) }
        if (!state.isAuthenticated || usrId.isBlank() || server.isBlank()) return
        val bundle = HomeDashboardCacheBundle(
            serverUrl = server,
            usrId = usrId,
            cachedDateIso = HomeDashboardParser.todayIso(),
            selectedPeriod = state.homePeriod,
            customFromIso = state.homeCustomFromIso,
            customToIso = state.homeCustomToIso,
            entriesByKey = homePeriodCache.toMap(),
            reminders = state.homeReminders,
            remindersCachedAtEpochMs = lastRemindersFetchedAtMs
        )
        viewModelScope.launch(Dispatchers.IO) {
            prefsStore.saveHomeDashboardCacheJson(HomeDashboardCacheCodec.encode(bundle))
        }
    }

    internal fun invalidateHomeCacheAndRefresh() {
        homePeriodCache.clear()
        lastRemindersFetchedAtMs = 0L
        refreshHomeDashboard(showLoading = false, forceRemindersRefresh = true)
    }

    fun selectHomePeriod(period: HomePeriod) {
        ensureHomeCacheContextValid()
        val state = _uiState.value
        val nextFrom = state.homeCustomFromIso.ifBlank { HomeDashboardParser.todayIso() }
        val nextTo = state.homeCustomToIso.ifBlank { HomeDashboardParser.todayIso() }
        val targetKey = HomeDashboardCacheCodec.periodKey(period, nextFrom, nextTo)
        val cachedEntry = homePeriodCache[targetKey]
        _uiState.update {
            if (cachedEntry != null) {
                it.copy(
                    homePeriod = period,
                    homeCustomFromIso = nextFrom,
                    homeCustomToIso = nextTo,
                    homeRefreshingTargetLabel = null,
                    homeDashboard = cachedEntry.snapshot,
                    homeRecentSales = cachedEntry.recentSales,
                    homeRecentPurchases = cachedEntry.recentPurchases
                )
            } else {
                val hasDisplay = it.homeDashboard.isFromServer || it.homeDashboard.isCachedSnapshot || it.homeDashboard.revenue > 0L
                it.copy(
                    homePeriod = period,
                    homeCustomFromIso = nextFrom,
                    homeCustomToIso = nextTo,
                    homeRefreshingTargetLabel = if (hasDisplay) period.label else null,
                    homeDashboard = if (hasDisplay) it.homeDashboard else HomeDashboardSnapshot.empty(period, nextFrom, nextTo)
                )
            }
        }
        refreshHomeDashboard(showLoading = true, forceRemindersRefresh = false)
    }

    fun applyHomeCustomRange(fromIso: String, toIso: String) {
        ensureHomeCacheContextValid()
        val cleanFrom = fromIso.trim().ifBlank { HomeDashboardParser.todayIso() }
        val cleanTo = toIso.trim().ifBlank { cleanFrom }
        val targetKey = HomeDashboardCacheCodec.periodKey(HomePeriod.CUSTOM, cleanFrom, cleanTo)
        val cachedEntry = homePeriodCache[targetKey]
        _uiState.update {
            if (cachedEntry != null) {
                it.copy(
                    homePeriod = HomePeriod.CUSTOM,
                    homeCustomFromIso = cleanFrom,
                    homeCustomToIso = cleanTo,
                    homeRefreshingTargetLabel = null,
                    homeDashboard = cachedEntry.snapshot,
                    homeRecentSales = cachedEntry.recentSales,
                    homeRecentPurchases = cachedEntry.recentPurchases
                )
            } else {
                val hasDisplay = it.homeDashboard.isFromServer || it.homeDashboard.isCachedSnapshot || it.homeDashboard.revenue > 0L
                it.copy(
                    homePeriod = HomePeriod.CUSTOM,
                    homeCustomFromIso = cleanFrom,
                    homeCustomToIso = cleanTo,
                    homeRefreshingTargetLabel = if (hasDisplay) "$cleanFrom – $cleanTo" else null,
                    homeDashboard = if (hasDisplay) it.homeDashboard else HomeDashboardSnapshot.empty(HomePeriod.CUSTOM, cleanFrom, cleanTo)
                )
            }
        }
        refreshHomeDashboard(showLoading = true, forceRemindersRefresh = false)
    }

    fun refreshHomeDashboard(
        showLoading: Boolean = true,
        forceRemindersRefresh: Boolean = true
    ): Job {
        homeJob?.cancel()
        ensureHomeCacheContextValid()
        val state = _uiState.value
        val reqSeq = ++homeRequestSeq
        val reqPeriod = state.homePeriod
        val reqFrom = state.homeCustomFromIso
        val reqTo = state.homeCustomToIso
        val reqKey = HomeDashboardCacheCodec.periodKey(reqPeriod, reqFrom, reqTo)
        val reqWindow = HomeDashboardParser.resolveDateWindow(reqPeriod, reqFrom, reqTo)
        val nowMs = System.currentTimeMillis()
        val shouldFetchReminders = forceRemindersRefresh ||
            lastRemindersFetchedAtMs == 0L ||
            (nowMs - lastRemindersFetchedAtMs) >= HOME_REMINDERS_TTL_MS ||
            state.homeReminders.isEmpty()

        val launched = viewModelScope.launch {
            if (showLoading) _uiState.update { it.copy(isHomeLoading = true) }
            coroutineScope {
                val dashDef = async {
                    repository.fetchHomeDashboard(
                        period = reqPeriod,
                        customFromIso = reqFrom,
                        customToIso = reqTo
                    )
                }
                val recentDef = async {
                    operationalRepo.fetchRecentSales(
                        fromIso = reqWindow.fromIso,
                        toIso = reqWindow.toIso,
                        limit = 5
                    )
                }
                val recentPurchasesDef = async {
                    operationalRepo.fetchRecentPurchases(
                        fromIso = reqWindow.fromIso,
                        toIso = reqWindow.toIso,
                        limit = 5
                    )
                }
                val remindersDef = async {
                    if (shouldFetchReminders) operationalRepo.fetchHomeReminders() else null
                }

                // Segarkan pengingat secara independen begitu respons tiba
                launch {
                    val remRes = remindersDef.await()
                    if (remRes is ApiResult.Success) {
                        lastRemindersFetchedAtMs = System.currentTimeMillis()
                        _uiState.update { it.copy(homeReminders = remRes.data) }
                    }
                }

                val dashRes = dashDef.await()
                val recentRes = recentDef.await()
                val recentPurchasesRes = recentPurchasesDef.await()
                val localSalesById = sales.value.associateBy { it.id }
                val localPoByNo = purchaseOrders.value.associateBy { it.poNumber }
                val latestRecent = (recentRes as? ApiResult.Success)?.data?.take(5)?.map { row ->
                    val local = localSalesById[row.id]
                    if (row.total <= 0L && local != null && local.total > 0L) {
                        row.copy(
                            total = local.total,
                            status = local.status.ifBlank { row.status },
                            customer = local.customer.ifBlank { row.customer },
                            method = local.method.ifBlank { row.method }
                        )
                    } else {
                        row
                    }
                }
                val latestPurchases = (recentPurchasesRes as? ApiResult.Success)?.data?.take(5)?.map { row ->
                    val local = localPoByNo[row.id]
                    if (row.total <= 0L && local != null && local.total > 0L) {
                        row.copy(
                            total = local.total,
                            status = local.status.ifBlank { row.status },
                            supplier = local.supplier.ifBlank { row.supplier },
                            method = local.paymentMethod.ifBlank { row.method }
                        )
                    } else {
                        row
                    }
                }
                if (remindersDef.isActive) {
                    val remRes = remindersDef.await()
                    if (remRes is ApiResult.Success) {
                        lastRemindersFetchedAtMs = System.currentTimeMillis()
                        _uiState.update { it.copy(homeReminders = remRes.data) }
                    }
                }

                when (dashRes) {
                    is ApiResult.Success -> {
                        val existingEntry = homePeriodCache[reqKey]
                        val resolvedRecent = latestRecent ?: existingEntry?.recentSales ?: emptyList()
                        val resolvedPurchases = latestPurchases ?: existingEntry?.recentPurchases ?: emptyList()
                        homePeriodCache[reqKey] = HomeDashboardCacheEntry(
                            periodKey = reqKey,
                            period = reqPeriod,
                            customFromIso = reqFrom,
                            customToIso = reqTo,
                            snapshot = dashRes.data,
                            recentSales = resolvedRecent,
                            recentPurchases = resolvedPurchases,
                            cachedAtEpochMs = dashRes.data.cachedAtEpochMs
                        )
                        if (reqSeq == homeRequestSeq) {
                            _uiState.update {
                                val switchedPeriod = it.homeDashboard.window.period != reqPeriod
                                it.copy(
                                    isHomeLoading = false,
                                    isServerOnline = true,
                                    homeRefreshingTargetLabel = null,
                                    homeDashboard = dashRes.data,
                                    homeRecentSales = if (latestRecent != null || switchedPeriod || it.homeRecentSales.isEmpty()) {
                                        resolvedRecent
                                    } else {
                                        it.homeRecentSales
                                    },
                                    homeRecentPurchases = if (latestPurchases != null || switchedPeriod || it.homeRecentPurchases.isEmpty()) {
                                        resolvedPurchases
                                    } else {
                                        it.homeRecentPurchases
                                    }
                                )
                            }
                        }
                        persistHomeCacheAsync()
                    }
                    is ApiResult.Unauthorized -> {
                        clearHomeCache(clearDisk = true)
                        if (reqSeq == homeRequestSeq) {
                            _uiState.update {
                                it.copy(
                                    isHomeLoading = false,
                                    isServerOnline = false,
                                    homeRefreshingTargetLabel = null,
                                    homeDashboard = HomeDashboardSnapshot.empty(reqPeriod, reqFrom, reqTo)
                                )
                            }
                        }
                        handleSessionExpired()
                    }
                    is ApiResult.HttpError, is ApiResult.NetworkError -> {
                        if (reqSeq == homeRequestSeq) {
                            _uiState.update { current ->
                                val hasValidDisplayed = current.homeDashboard.isFromServer || current.homeDashboard.isCachedSnapshot
                                current.copy(
                                    isHomeLoading = false,
                                    isServerOnline = false,
                                    homeRefreshingTargetLabel = null,
                                    homeDashboard = if (hasValidDisplayed) {
                                        current.homeDashboard
                                    } else {
                                        HomeDashboardSnapshot.empty(reqPeriod, reqFrom, reqTo)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        homeJob = launched
        return launched
    }

    private fun refreshRbacPermissions() {
        viewModelScope.launch {
            val role = _uiState.value.authUserRole
            when (val res = operationalRepo.fetchMyMenuPermissions(role)) {
                is ApiResult.Success -> {
                    prefsStore.saveAllowedMenuIds(res.data.allowedMenuIds)
                    _uiState.update { it.copy(rbac = res.data) }
                }
                is ApiResult.Unauthorized -> handleSessionExpired()
                else -> Unit
            }
        }
    }

    // Navigation & Sync
    fun navigateTo(destination: AppDestination) {
        _uiState.update {
            it.copy(
                destination = destination,
                aiAssistantOriginDestination = if (destination == AppDestination.AI_ASSISTANT && it.destination != AppDestination.AI_ASSISTANT) {
                    it.destination
                } else {
                    it.aiAssistantOriginDestination
                },
                activeFilterDrawer = null,
                selectedItemIds = if (destination == AppDestination.MASTER) it.selectedItemIds else emptySet(),
                selectedCustomerIds = if (destination == AppDestination.MASTER) it.selectedCustomerIds else emptySet(),
                selectedSupplierIds = if (destination == AppDestination.MASTER) it.selectedSupplierIds else emptySet(),
                selectedEmployeeIds = if (destination == AppDestination.MASTER) it.selectedEmployeeIds else emptySet(),
                selectedSalesIds = if (destination == AppDestination.SALES) it.selectedSalesIds else emptySet(),
                selectedPoIds = if (destination == AppDestination.PURCHASING) it.selectedPoIds else emptySet(),
                isPickingItemsForPurchaseCart = if (destination == AppDestination.MASTER) it.isPickingItemsForPurchaseCart else false
            )
        }
        val state = _uiState.value
        if (!state.isAuthenticated || state.isSyncing) return
        val now = System.currentTimeMillis()
        when (destination) {
            AppDestination.SALES -> {
                val isStale = salesDirty || lastSalesSyncAtMs == 0L || (now - lastSalesSyncAtMs) >= TAB_REFRESH_TTL_MS
                if (isStale && !state.isSalesLoading) {
                    val hasCache = sales.value.isNotEmpty()
                    refreshSalesData(
                        periodFilter = state.salesPeriodFilter,
                        customFromIso = state.salesCustomFromIso,
                        customToIso = state.salesCustomToIso,
                        showLoading = !hasCache,
                        isBackgroundRefresh = hasCache
                    )
                }
            }
            AppDestination.PURCHASING -> {
                val isStale = purchasingDirty || lastPurchasingSyncAtMs == 0L || (now - lastPurchasingSyncAtMs) >= TAB_REFRESH_TTL_MS
                if (isStale && !state.isPurchasingLoading) {
                    val hasCache = purchaseOrders.value.isNotEmpty()
                    refreshPurchasingData(
                        periodFilter = state.poPeriodFilter,
                        customFromIso = state.poCustomFromIso,
                        customToIso = state.poCustomToIso,
                        showLoading = !hasCache,
                        isBackgroundRefresh = hasCache
                    )
                }
            }
            else -> Unit
        }
    }

    fun navigateBackToMore() {
        _uiState.update {
            it.copy(
                destination = AppDestination.MORE,
                activeFilterDrawer = null,
                selectedItemIds = emptySet(),
                selectedCustomerIds = emptySet(),
                selectedSupplierIds = emptySet(),
                selectedEmployeeIds = emptySet()
            )
        }
    }

    fun dismissConnectionBanner() {
        _uiState.update { it.copy(showConnectionBanner = false) }
    }

    fun triggerSync(silent: Boolean = false, forceRefresh: Boolean = false) {
        syncJob?.cancel()
        val currentDash = _uiState.value.homeDashboard
        val hasCachedHome = currentDash.isFromServer || currentDash.isCachedSnapshot || currentDash.revenue > 0L
        val homeSyncJob = refreshHomeDashboard(
            showLoading = !silent || !hasCachedHome || forceRefresh,
            forceRemindersRefresh = true
        )
        refreshRbacPermissions()
        syncJob = viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, showConnectionBanner = true) }
            // Prioritaskan permintaan Beranda selesai lebih dulu agar startup tidak padat koneksi
            if (!forceRefresh) {
                withTimeoutOrNull(1_800L) { homeSyncJob.join() }
            }
            val stateSnapshot = _uiState.value
            when (
                val res = repository.syncAllFromServer(
                    salesPeriodFilter = stateSnapshot.salesPeriodFilter,
                    salesCustomFromIso = stateSnapshot.salesCustomFromIso,
                    salesCustomToIso = stateSnapshot.salesCustomToIso,
                    poPeriodFilter = stateSnapshot.poPeriodFilter,
                    poCustomFromIso = stateSnapshot.poCustomFromIso,
                    poCustomToIso = stateSnapshot.poCustomToIso,
                    forceRefresh = forceRefresh
                )
            ) {
                is ApiResult.Success -> {
                    val summary = res.data
                    val now = System.currentTimeMillis()
                    lastSalesSyncAtMs = now
                    lastPurchasingSyncAtMs = now
                    salesDirty = false
                    purchasingDirty = false
                    val timeLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                    val label = "Sinkron $timeLabel"
                    prefsStore.setLastSyncLabel(label)
                    summary.loyaltySettings?.let { prefsStore.saveLoyaltySettings(it) }
                    summary.masterLookupsJson?.takeIf { it.isNotBlank() }?.let { prefsStore.saveMasterLookupsJson(it) }
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            isServerOnline = true,
                            lastSyncLabel = label,
                            salesPage = 1,
                            salesTotalCount = summary.salesTotalCount,
                            salesHasMore = summary.salesHasMore,
                            salesMeta = summary.salesMeta ?: it.salesMeta,
                            receivableMetaById = if (summary.receivableMeta.isNotEmpty()) summary.receivableMeta else it.receivableMetaById,
                            isSalesLoadingMore = false,
                            isSalesRefreshing = false,
                            salesSearchAutoCapReached = false,
                            poPage = 1,
                            poTotalCount = summary.poTotalCount,
                            poHasMore = summary.poHasMore,
                            isPoLoadingMore = false,
                            isPurchasingRefreshing = false,
                            poSearchAutoCapReached = false,
                            purchasingMeta = summary.purchasingMeta ?: it.purchasingMeta
                        )
                    }
                    operational.ensureGudangStockFullSync(
                        force = forceRefresh,
                        itemsVersion = com.example.data.api.SyncCacheState.lastVersions?.items
                    )
                    if (!silent) {
                        val msg = if (summary.warnings.isEmpty()) {
                            "Sinkron selesai: ${summary.items} barang, ${summary.sales} jual, ${summary.purchases} beli."
                        } else {
                            "Sinkron sebagian selesai (${summary.warnings.joinToString(", ")} dilewati)."
                        }
                        showToast(msg, actionLabel = "OK", isWarning = summary.warnings.isNotEmpty())
                    }
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isSyncing = false, isServerOnline = false) }
                    handleSessionExpired()
                }
                is ApiResult.HttpError -> {
                    _uiState.update { it.copy(isSyncing = false, isServerOnline = false) }
                    if (!silent) showToast(res.message, isWarning = true)
                }
                is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isSyncing = false, isServerOnline = false) }
                    if (!silent) showToast("${res.message} Menampilkan cache lokal.", isWarning = true)
                }
            }
        }
    }

    // Snackbar bawah ala Fluent UI Android
    fun showToast(message: String, actionLabel: String? = "Tutup", isWarning: Boolean = false) {
        snackbarJob?.cancel()
        _uiState.update {
            it.copy(snackbar = SnackbarState(message = message, actionLabel = actionLabel, isWarning = isWarning))
        }
        snackbarJob = viewModelScope.launch {
            delay(3_200)
            _uiState.update { it.copy(snackbar = null) }
        }
    }

    fun dismissSnackbar() {
        snackbarJob?.cancel()
        _uiState.update { it.copy(snackbar = null) }
    }

    // Sheets & Filter Drawer
    fun openSheet(sheet: ActiveSheet) {
        detailLoadVersion += 1L
        val currentVersion = detailLoadVersion
        detailLoadJob?.cancel()
        detailLoadJob = null
        _uiState.update { it.copy(activeSheet = sheet, activeFilterDrawer = null) }
        when (sheet) {
            is ActiveSheet.SaleDetail -> {
                detailLoadJob = viewModelScope.launch {
                    val outcome = repository.refreshSaleDetailFull(sheet.sale)
                    if (currentVersion != detailLoadVersion || outcome == null) return@launch
                    _uiState.update { state ->
                        if (currentVersion != detailLoadVersion) return@update state
                        val nextSummaries = if (outcome.creditSummary != null) {
                            state.saleCreditSummaries + (sheet.sale.id to outcome.creditSummary)
                        } else state.saleCreditSummaries
                        val nextSchedules = if (outcome.scheduleRows.isNotEmpty()) {
                            state.saleInstallmentSchedules + (sheet.sale.id to outcome.scheduleRows)
                        } else state.saleInstallmentSchedules
                        val nextSheet = if (
                            outcome.updatedSale != null &&
                            state.activeSheet is ActiveSheet.SaleDetail &&
                            state.activeSheet.sale.id == outcome.updatedSale.id
                        ) {
                            ActiveSheet.SaleDetail(outcome.updatedSale)
                        } else {
                            state.activeSheet
                        }
                        state.copy(
                            activeSheet = nextSheet,
                            saleCreditSummaries = nextSummaries,
                            saleInstallmentSchedules = nextSchedules
                        )
                    }
                }
            }
            is ActiveSheet.PoDetail -> {
                detailLoadJob = viewModelScope.launch {
                    val refreshed = repository.refreshPurchaseDetail(sheet.po)
                    if (currentVersion != detailLoadVersion) return@launch
                    if (refreshed != null) {
                        _uiState.update { state ->
                            if (currentVersion == detailLoadVersion &&
                                state.activeSheet is ActiveSheet.PoDetail &&
                                state.activeSheet.po.poNumber == refreshed.poNumber
                            ) {
                                state.copy(activeSheet = ActiveSheet.PoDetail(refreshed))
                            } else state
                        }
                    }
                }
            }
            else -> Unit
        }
    }
    fun closeSheet() {
        detailLoadVersion += 1L
        detailLoadJob?.cancel()
        detailLoadJob = null
        _uiState.update { it.copy(activeSheet = null, assignNewSupplierToActiveCart = false) }
    }
    fun openFilterDrawer(type: FilterDrawerType) = _uiState.update { it.copy(activeFilterDrawer = type, activeSheet = null) }
    fun closeFilterDrawer() = _uiState.update { it.copy(activeFilterDrawer = null) }

    // Theme & Preferences
    fun setThemePreference(pref: ThemePreference) {
        viewModelScope.launch { prefsStore.setThemePreference(pref) }
    }

    fun setLanguage(language: AppLanguageOption) {
        viewModelScope.launch { prefsStore.setLanguage(language) }
    }

    fun toggleDarkMode() {
        viewModelScope.launch { prefsStore.setDarkMode(!preferences.value.isDarkMode) }
    }

    fun toggleHighContrast() {
        viewModelScope.launch {
            val next = !preferences.value.isHighContrast
            prefsStore.setHighContrast(next)
            showToast(if (next) "Mode Kontras Tinggi diaktifkan." else "Mode Kontras Tinggi dinonaktifkan.")
        }
    }

    fun setSurfaceMode(mode: BackdropSurface) {
        viewModelScope.launch { prefsStore.setSurfaceMode(mode) }
    }

    fun toggleSurfaceMode() {
        viewModelScope.launch {
            val next = if (preferences.value.surfaceMode == BackdropSurface.MICA) BackdropSurface.ACRYLIC else BackdropSurface.MICA
            prefsStore.setSurfaceMode(next)
        }
    }

    fun setStockOpnameMode(mode: StockOpnameMode) {
        viewModelScope.launch {
            prefsStore.setStockOpnameMode(mode)
            showToast("Mode Stok Opname: ${mode.label}.")
        }
    }

    fun saveServerUrl(url: String) {
        val normalized = KasirApiClient.normalizeBaseUrl(url)
        if (normalized == null) {
            showToast("Alamat server tidak valid. Contoh: https://domain atau 192.168.1.10:5050", isWarning = true)
            return
        }
        viewModelScope.launch {
            apiClient.updateBaseUrl(normalized)
            prefsStore.setServerUrl(normalized.removeSuffix("/"))
            when (val health = repository.checkHealth()) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isServerOnline = true) }
                    showToast("Alamat server disimpan & koneksi aktif.")
                }
                else -> showToast("Alamat server disimpan (belum dapat terhubung sekarang).", isWarning = true)
            }
        }
    }

    fun savePrinterSettings(settings: PrinterLabelSettings) {
        viewModelScope.launch {
            prefsStore.savePrinterSettings(settings)
            showToast("Profil printer & label disimpan.")
        }
    }

    fun saveLoyaltySettings(settings: LoyaltySettings) {
        viewModelScope.launch {
            prefsStore.saveLoyaltySettings(settings)
            val res = repository.pushLoyaltySettings(settings)
            notifyMutation(res, "Aturan loyalitas, poin & voucher disimpan.")
        }
    }

    /**
     * Penyimpanan satu sumber kebenaran dari tab Aturan di halaman Promo & Voucher:
     * menyimpan preferensi loyalitas lokal + push loyalty endpoint + menyelaraskan
     * bidang terkait di SETING server (bila akun berhak mengubah pengaturan toko).
     */
    fun savePromoAndLoyaltyRules(
        settings: LoyaltySettings,
        masaAktifMemberBulan: String,
        syncServerSettings: Boolean
    ) {
        saveLoyaltySettings(settings)
        if (syncServerSettings) {
            val currentStore = operational.currentState.storeSettings
            val mergedStore = currentStore.copy(
                aktifPromo = settings.aktifPromo,
                aktifLevel = settings.aktifLevel,
                hrgLevelDgnPersen = settings.hrgLevelDgnPersen,
                poinDariTotalJual = if (settings.poinDariTotalJual) settings.nominalPoin.toString() else "0",
                nilaiSatuPoin = settings.nilaiPoin.toString(),
                minBeliVoucher = settings.minBeliVoucher.toString(),
                masaAktifMemberBulan = masaAktifMemberBulan.ifBlank { "12" }
            )
            operational.saveStoreSettings(mergedStore)
        }
    }

    fun saveAiProviderConfig(
        baseUrl: String,
        apiKey: String,
        model: String,
        tavilyApiKey: String? = null
    ) {
        viewModelScope.launch {
            prefsStore.saveAiProviderConfig(baseUrl, apiKey, model, tavilyApiKey)
            _uiState.update { it.copy(aiScanNeedsConfig = false, aiScanStatusBanner = null) }
            showToast("Pengaturan Asisten AI disimpan.")
        }
    }

    fun saveTavilyApiKey(tavilyApiKey: String) {
        val prefs = preferences.value
        saveAiProviderConfig(
            baseUrl = prefs.aiBaseUrl,
            apiKey = prefs.aiApiKey,
            model = prefs.aiModel,
            tavilyApiKey = tavilyApiKey
        )
    }

    suspend fun checkSumopodBalance(
        overrideBaseUrl: String? = null,
        overrideApiKey: String? = null,
        overrideModel: String? = null
    ): Result<SumopodBalanceInfo> {
        val prefs = preferences.value
        val candidateOverride = overrideApiKey?.trim()?.ifBlank { prefs.aiApiKey } ?: prefs.aiApiKey
        val config = AiProviderConfig(
            baseUrl = overrideBaseUrl?.trim()?.ifBlank { prefs.aiBaseUrl } ?: prefs.aiBaseUrl,
            apiKey = resolveEffectiveSumopodApiKey(candidateOverride, BuildConfig.SUMOPOD_API_KEY),
            model = overrideModel?.trim()?.ifBlank { prefs.aiModel } ?: prefs.aiModel
        )
        return repository.checkSumopodBalance(config)
    }

    // Auto-Code Generator khas BackOffice
    fun nextCode(prefix: String, existingIds: List<String>): String {
        val maxNum = existingIds
            .filter { it.startsWith(prefix) }
            .mapNotNull { it.removePrefix(prefix).toIntOrNull() }
            .maxOrNull() ?: 0
        return prefix + (maxNum + 1).toString().padStart(4, '0')
    }

    // Master Tab & Filters — Barang
    fun selectMasterTab(tab: MasterTab) = _uiState.update {
        if (it.masterTab == tab) it
        else it.copy(
            masterTab = tab,
            selectedItemIds = emptySet(),
            selectedCustomerIds = emptySet(),
            selectedSupplierIds = emptySet(),
            selectedEmployeeIds = emptySet()
        )
    }
    fun updateItemSearch(q: String) = _uiState.update { it.copy(itemSearch = q) }
    fun updateItemCategoryFilter(cat: String) = _uiState.update {
        it.copy(itemCategoryFilter = cat, itemGroupFilter = "Semua")
    }
    fun updateItemGroupFilter(group: String) = _uiState.update { it.copy(itemGroupFilter = group) }
    fun updateItemUnitFilter(unit: String) = _uiState.update { it.copy(itemUnitFilter = unit) }
    fun updateItemRackFilter(rack: String) = _uiState.update { it.copy(itemRackFilter = rack) }
    fun updateItemSupplierFilter(sup: String) = _uiState.update { it.copy(itemSupplierFilter = sup) }
    fun updateItemStockFilter(st: String) = _uiState.update { it.copy(itemStockFilter = st) }
    fun updateItemTypeFilter(type: String) = _uiState.update { it.copy(itemTypeFilter = type) }
    fun updateItemConsignmentFilter(cons: String) = _uiState.update { it.copy(itemConsignmentFilter = cons) }
    fun updateItemStatusFilter(st: String) = _uiState.update { it.copy(itemStatusFilter = st) }
    fun updateItemSort(option: ItemSortOption) = _uiState.update { it.copy(itemSortOption = option) }
    fun resetItemFilters() = _uiState.update {
        it.copy(
            itemSearch = "", itemCategoryFilter = "Semua", itemGroupFilter = "Semua",
            itemUnitFilter = "Semua", itemRackFilter = "Semua", itemSupplierFilter = "Semua",
            itemStockFilter = "Semua", itemTypeFilter = "Semua", itemConsignmentFilter = "Semua",
            itemStatusFilter = "Semua", itemCodesFilter = emptySet(), itemCodesFilterLabel = "",
            itemSortOption = ItemSortOption.NEWEST
        )
    }

    fun openLowStockItemsFromHome() {
        _uiState.update {
            it.copy(
                masterTab = MasterTab.ITEMS,
                itemSearch = "",
                itemCategoryFilter = "Semua",
                itemGroupFilter = "Semua",
                itemUnitFilter = "Semua",
                itemRackFilter = "Semua",
                itemSupplierFilter = "Semua",
                itemStockFilter = "Perlu Restok",
                itemTypeFilter = "Semua",
                itemConsignmentFilter = "Semua",
                itemStatusFilter = "Semua",
                itemCodesFilter = emptySet(),
                itemCodesFilterLabel = "",
                itemSortOption = ItemSortOption.STOCK_ASC,
                activeFilterDrawer = null,
                selectedItemIds = emptySet()
            )
        }
        navigateTo(AppDestination.MASTER)
    }

    fun openExpiringItemsFromHome(codes: List<String>) {
        val normalized = codes.map { it.trim().uppercase() }.filter { it.isNotBlank() }.toSet()
        val hasLocalMatches = normalized.isNotEmpty() && items.value.any {
            it.id.trim().uppercase() in normalized || it.sku.trim().uppercase() in normalized
        }
        if (hasLocalMatches) {
            _uiState.update {
                it.copy(
                    masterTab = MasterTab.ITEMS,
                    itemSearch = "",
                    itemCategoryFilter = "Semua",
                    itemGroupFilter = "Semua",
                    itemUnitFilter = "Semua",
                    itemRackFilter = "Semua",
                    itemSupplierFilter = "Semua",
                    itemStockFilter = "Semua",
                    itemTypeFilter = "Semua",
                    itemConsignmentFilter = "Semua",
                    itemStatusFilter = "Semua",
                    itemCodesFilter = normalized,
                    itemCodesFilterLabel = "Kedaluarsa (${normalized.size} SKU)",
                    itemSortOption = ItemSortOption.STOCK_ASC,
                    activeFilterDrawer = null,
                    selectedItemIds = emptySet()
                )
            }
            navigateTo(AppDestination.MASTER)
        } else {
            navigateTo(AppDestination.INVENTORY)
        }
    }

    // Quick KPI filters — Barang
    fun quickFilterItemStock(target: String) = _uiState.update {
        val next = if (it.itemStockFilter == target) "Semua" else target
        it.copy(itemStockFilter = next)
    }

    fun quickFilterItemConsignment() = _uiState.update {
        val next = if (it.itemConsignmentFilter == "Ya") "Semua" else "Ya"
        it.copy(itemConsignmentFilter = next)
    }

    // Multi-select kontekstual seragam untuk semua tab Master
    fun toggleMasterSelection(tab: MasterTab, id: String) {
        _uiState.update { state ->
            when (tab) {
                MasterTab.ITEMS -> state.copy(selectedItemIds = state.selectedItemIds.toggled(id))
                MasterTab.CUSTOMERS -> state.copy(selectedCustomerIds = state.selectedCustomerIds.toggled(id))
                MasterTab.SUPPLIERS -> state.copy(selectedSupplierIds = state.selectedSupplierIds.toggled(id))
                MasterTab.EMPLOYEES -> state.copy(selectedEmployeeIds = state.selectedEmployeeIds.toggled(id))
            }
        }
    }

    fun toggleSelectAllMaster(tab: MasterTab, visibleIds: List<String>) {
        _uiState.update { state ->
            val current = when (tab) {
                MasterTab.ITEMS -> state.selectedItemIds
                MasterTab.CUSTOMERS -> state.selectedCustomerIds
                MasterTab.SUPPLIERS -> state.selectedSupplierIds
                MasterTab.EMPLOYEES -> state.selectedEmployeeIds
            }
            val allSelected = visibleIds.isNotEmpty() && visibleIds.all { it in current }
            val next = if (allSelected) emptySet() else visibleIds.toSet()
            when (tab) {
                MasterTab.ITEMS -> state.copy(selectedItemIds = next)
                MasterTab.CUSTOMERS -> state.copy(selectedCustomerIds = next)
                MasterTab.SUPPLIERS -> state.copy(selectedSupplierIds = next)
                MasterTab.EMPLOYEES -> state.copy(selectedEmployeeIds = next)
            }
        }
    }

    fun clearAllMasterSelections() = _uiState.update {
        it.copy(
            selectedItemIds = emptySet(),
            selectedCustomerIds = emptySet(),
            selectedSupplierIds = emptySet(),
            selectedEmployeeIds = emptySet()
        )
    }

    private fun Set<String>.toggled(id: String): Set<String> =
        if (id in this) this - id else this + id

    // Filters — Pelanggan
    fun updateCustomerSearch(q: String) = _uiState.update { it.copy(customerSearch = q) }
    fun updateCustomerCityFilter(city: String) = _uiState.update { it.copy(customerCityFilter = city) }
    fun updateCustomerTierFilter(tier: String) = _uiState.update { it.copy(customerTierFilter = tier) }
    fun updateCustomerMemberFilter(f: String) = _uiState.update { it.copy(customerMemberFilter = f) }
    fun updateCustomerStatusFilter(st: String) = _uiState.update { it.copy(customerStatusFilter = st) }
    fun updateCustomerSort(sort: CustomerSortOption) = _uiState.update { it.copy(customerSortOption = sort) }
    fun resetCustomerFilters() = _uiState.update {
        it.copy(
            customerSearch = "", customerCityFilter = "Semua", customerTierFilter = "Semua",
            customerMemberFilter = "Semua Member", customerStatusFilter = "Semua",
            customerSortOption = CustomerSortOption.NAME_ASC
        )
    }

    // Filters — Pemasok
    fun updateSupplierSearch(q: String) = _uiState.update { it.copy(supplierSearch = q) }
    fun updateSupplierCityFilter(city: String) = _uiState.update { it.copy(supplierCityFilter = city) }
    fun updateSupplierStatusFilter(st: String) = _uiState.update { it.copy(supplierStatusFilter = st) }
    fun updateSupplierDebtFilter(f: String) = _uiState.update { it.copy(supplierDebtFilter = f) }
    fun updateSupplierSort(sort: SupplierSortOption) = _uiState.update { it.copy(supplierSortOption = sort) }
    fun resetSupplierFilters() = _uiState.update {
        it.copy(
            supplierSearch = "", supplierCityFilter = "Semua",
            supplierStatusFilter = "Semua", supplierDebtFilter = "Semua Hutang",
            supplierSortOption = SupplierSortOption.NAME_ASC
        )
    }

    // Filters — Karyawan
    fun updateEmployeeSearch(q: String) = _uiState.update { it.copy(employeeSearch = q) }
    fun updateEmployeeRoleFilter(r: String) = _uiState.update { it.copy(employeeRoleFilter = r) }
    fun updateEmployeeCommissionFilter(c: String) = _uiState.update { it.copy(employeeCommissionFilter = c) }
    fun updateEmployeeStatusFilter(st: String) = _uiState.update { it.copy(employeeStatusFilter = st) }
    fun updateEmployeeSort(sort: EmployeeSortOption) = _uiState.update { it.copy(employeeSortOption = sort) }
    fun resetEmployeeFilters() = _uiState.update {
        it.copy(
            employeeSearch = "", employeeRoleFilter = "Semua",
            employeeCommissionFilter = "Semua",
            employeeStatusFilter = "Semua", employeeSortOption = EmployeeSortOption.NAME_ASC
        )
    }

    // Sub-Tab, Multi-Select & Filters — Penjualan
    fun selectSalesTab(tab: SalesTab) = _uiState.update {
        if (it.salesTab == tab) it else it.copy(salesTab = tab, selectedSalesIds = emptySet())
    }
    fun toggleSalesSelection(id: String) = _uiState.update { it.copy(selectedSalesIds = it.selectedSalesIds.toggled(id)) }
    fun toggleSelectAllSales(visibleIds: List<String>) = _uiState.update { state ->
        val allSelected = visibleIds.isNotEmpty() && visibleIds.all { it in state.selectedSalesIds }
        state.copy(selectedSalesIds = if (allSelected) emptySet() else visibleIds.toSet())
    }
    fun clearSalesSelection() = _uiState.update { it.copy(selectedSalesIds = emptySet()) }

    fun updateSalesSearch(q: String) {
        _uiState.update { it.copy(salesSearch = q, salesSearchAutoCapReached = false) }
        scheduleSalesSearchExhaustion()
    }

    fun updateSalesPeriodFilter(p: String) {
        val state = _uiState.value
        val (normFrom, normTo) = FilterDateUtils.normalizeCustomRange(state.salesCustomFromIso, state.salesCustomToIso)
        _uiState.update {
            it.copy(
                salesPeriodFilter = p,
                salesCustomFromIso = normFrom,
                salesCustomToIso = normTo,
                salesSearchAutoCapReached = false
            )
        }
        refreshSalesData(
            periodFilter = p,
            customFromIso = normFrom,
            customToIso = normTo,
            showLoading = true
        )
    }

    fun applySalesCustomPeriod(fromIso: String, toIso: String) {
        val (normFrom, normTo) = FilterDateUtils.normalizeCustomRange(fromIso, toIso)
        _uiState.update {
            it.copy(
                salesPeriodFilter = "Kustom",
                salesCustomFromIso = normFrom,
                salesCustomToIso = normTo,
                salesSearchAutoCapReached = false
            )
        }
        refreshSalesData(
            periodFilter = "Kustom",
            customFromIso = normFrom,
            customToIso = normTo,
            showLoading = true
        )
    }

    fun updateSalesCustomerFilter(c: String) {
        _uiState.update { it.copy(salesCustomerFilter = c, salesSearchAutoCapReached = false) }
        scheduleSalesSearchExhaustion()
    }

    fun updateSalesCashierFilter(c: String) {
        _uiState.update { it.copy(salesCashierFilter = c, salesSearchAutoCapReached = false) }
        scheduleSalesSearchExhaustion()
    }

    fun updateSalesMethodFilter(m: String) {
        _uiState.update { it.copy(salesMethodFilter = m, salesSearchAutoCapReached = false) }
        scheduleSalesSearchExhaustion()
    }

    fun updateSalesStatusFilter(s: String) {
        _uiState.update { it.copy(salesStatusFilter = s, salesSearchAutoCapReached = false) }
        scheduleSalesSearchExhaustion()
    }

    fun updateSalesReceivableFilter(r: String) = _uiState.update { it.copy(salesReceivableFilter = r) }
    fun updateSalesSort(sort: TxSortOption) = _uiState.update { it.copy(salesSortOption = sort) }

    fun resetSalesFilters() {
        salesSearchExhaustJob?.cancel()
        val periodChanged = _uiState.value.salesPeriodFilter != "Bulan Ini"
        _uiState.update {
            it.copy(
                salesSearch = "", salesPeriodFilter = "Bulan Ini", salesCustomerFilter = "Semua",
                salesCashierFilter = "Semua", salesMethodFilter = "Semua", salesStatusFilter = "Semua",
                salesReceivableFilter = "Semua", salesSortOption = TxSortOption.NEWEST,
                isSalesExhaustingSearch = false, salesSearchAutoCapReached = false
            )
        }
        if (periodChanged) {
            refreshSalesData(periodFilter = "Bulan Ini", showLoading = true)
        }
    }

    fun refreshSalesData(
        periodFilter: String = _uiState.value.salesPeriodFilter,
        customFromIso: String = _uiState.value.salesCustomFromIso,
        customToIso: String = _uiState.value.salesCustomToIso,
        showLoading: Boolean = true,
        isBackgroundRefresh: Boolean = false
    ) {
        if (!_uiState.value.isAuthenticated) return
        salesJob?.cancel()
        salesLoadMoreJob?.cancel()
        salesSearchExhaustJob?.cancel()
        salesJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSalesLoading = showLoading,
                    isSalesRefreshing = isBackgroundRefresh,
                    isSalesLoadingMore = false,
                    isSalesExhaustingSearch = false,
                    salesSearchAutoCapReached = false,
                    salesPage = 1
                )
            }
            when (
                val res = repository.fetchSalesForPeriod(
                    periodFilter = periodFilter,
                    page = 1,
                    limit = 100,
                    customFromIso = customFromIso,
                    customToIso = customToIso
                )
            ) {
                is ApiResult.Success -> {
                    lastSalesSyncAtMs = System.currentTimeMillis()
                    salesDirty = false
                    _uiState.update {
                        it.copy(
                            isSalesLoading = false,
                            isSalesRefreshing = false,
                            isSalesLoadingMore = false,
                            isServerOnline = true,
                            salesPage = res.data.page,
                            salesTotalCount = res.data.totalCount,
                            salesHasMore = res.data.hasMore,
                            salesMeta = res.data.meta ?: it.salesMeta,
                            receivableMetaById = if (res.data.page == 1 && res.data.receivableMeta.isNotEmpty()) {
                                res.data.receivableMeta
                            } else {
                                it.receivableMetaById
                            }
                        )
                    }
                    if (shouldAutoScanSales(_uiState.value)) {
                        scheduleSalesSearchExhaustion(skipDebounce = true)
                    }
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isSalesLoading = false, isSalesRefreshing = false, isSalesLoadingMore = false) }
                    handleSessionExpired()
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isSalesLoading = false, isSalesRefreshing = false, isSalesLoadingMore = false) }
                }
            }
        }
    }

    fun loadMoreSales() {
        val state = _uiState.value
        if (!state.isAuthenticated || state.isSalesLoading || state.isSalesLoadingMore || state.isSalesExhaustingSearch || !state.salesHasMore) return
        val nextPage = state.salesPage + 1
        salesLoadMoreJob?.cancel()
        salesLoadMoreJob = viewModelScope.launch {
            _uiState.update { it.copy(isSalesLoadingMore = true) }
            when (
                val res = repository.fetchSalesForPeriod(
                    periodFilter = state.salesPeriodFilter,
                    page = nextPage,
                    limit = 100,
                    customFromIso = state.salesCustomFromIso,
                    customToIso = state.salesCustomToIso
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSalesLoadingMore = false,
                            isServerOnline = true,
                            salesPage = res.data.page,
                            salesTotalCount = maxOf(it.salesTotalCount, res.data.totalCount),
                            salesHasMore = res.data.hasMore && res.data.loadedCount > 0
                        )
                    }
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isSalesLoadingMore = false) }
                    handleSessionExpired()
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isSalesLoadingMore = false) }
                }
            }
        }
    }

    fun continueSalesSearchScan() {
        scheduleSalesSearchExhaustion(maxPages = MAX_AUTO_SEARCH_PAGES, skipDebounce = true)
    }

    private fun shouldAutoScanSales(state: MainUiState): Boolean {
        if (!state.isAuthenticated || !state.salesHasMore || state.salesTab != SalesTab.HISTORY) return false
        return state.salesSearch.trim().length >= 2 ||
            state.salesCustomerFilter != "Semua" ||
            state.salesCashierFilter != "Semua" ||
            state.salesMethodFilter != "Semua" ||
            state.salesStatusFilter != "Semua"
    }

    private fun scheduleSalesSearchExhaustion(
        maxPages: Int = MAX_AUTO_SEARCH_PAGES,
        skipDebounce: Boolean = false
    ) {
        salesSearchExhaustJob?.cancel()
        val initial = _uiState.value
        if (!shouldAutoScanSales(initial)) {
            _uiState.update { it.copy(isSalesExhaustingSearch = false, salesSearchAutoCapReached = false) }
            return
        }
        salesSearchExhaustJob = viewModelScope.launch {
            if (!skipDebounce) delay(SEARCH_DEBOUNCE_MS)
            while (isActive && (_uiState.value.isSalesLoading || _uiState.value.isSyncing)) {
                delay(120)
            }
            var fetched = 0
            while (isActive && fetched < maxPages && shouldAutoScanSales(_uiState.value)) {
                val snap = _uiState.value
                val nextPage = snap.salesPage + 1
                _uiState.update { it.copy(isSalesExhaustingSearch = true, salesSearchAutoCapReached = false) }
                when (
                    val res = repository.fetchSalesForPeriod(
                        periodFilter = snap.salesPeriodFilter,
                        page = nextPage,
                        limit = 100,
                        customFromIso = snap.salesCustomFromIso,
                        customToIso = snap.salesCustomToIso
                    )
                ) {
                    is ApiResult.Success -> {
                        fetched++
                        val stillHasMore = res.data.hasMore && res.data.loadedCount > 0
                        _uiState.update {
                            it.copy(
                                isServerOnline = true,
                                salesPage = res.data.page,
                                salesTotalCount = maxOf(it.salesTotalCount, res.data.totalCount),
                                salesHasMore = stillHasMore
                            )
                        }
                        if (!stillHasMore) break
                    }
                    is ApiResult.Unauthorized -> {
                        _uiState.update { it.copy(isSalesExhaustingSearch = false) }
                        handleSessionExpired()
                        return@launch
                    }
                    is ApiResult.HttpError, is ApiResult.NetworkError -> {
                        break
                    }
                }
            }
            _uiState.update {
                it.copy(
                    isSalesExhaustingSearch = false,
                    salesSearchAutoCapReached = fetched >= maxPages && it.salesHasMore && shouldAutoScanSales(it)
                )
            }
        }
    }

    fun quickFilterSalesMethod(method: String) {
        _uiState.update {
            val next = if (it.salesTab == SalesTab.HISTORY && it.salesMethodFilter == method) "Semua" else method
            it.copy(salesTab = SalesTab.HISTORY, salesMethodFilter = next, selectedSalesIds = emptySet(), salesSearchAutoCapReached = false)
        }
        scheduleSalesSearchExhaustion()
    }

    // Sub-Tab, Multi-Select & Filters — Pembelian
    fun selectPurchasingTab(tab: PurchasingTab) = _uiState.update {
        if (it.purchasingTab == tab) it else it.copy(purchasingTab = tab, selectedPoIds = emptySet())
    }
    fun togglePoSelection(id: String) = _uiState.update { it.copy(selectedPoIds = it.selectedPoIds.toggled(id)) }
    fun toggleSelectAllPo(visibleIds: List<String>) = _uiState.update { state ->
        val allSelected = visibleIds.isNotEmpty() && visibleIds.all { it in state.selectedPoIds }
        state.copy(selectedPoIds = if (allSelected) emptySet() else visibleIds.toSet())
    }
    fun clearPoSelection() = _uiState.update { it.copy(selectedPoIds = emptySet()) }

    fun updatePoSearch(q: String) {
        _uiState.update { it.copy(poSearch = q, poSearchAutoCapReached = false) }
        schedulePoSearchExhaustion()
    }

    fun updatePoPeriodFilter(p: String) {
        val state = _uiState.value
        val (normFrom, normTo) = FilterDateUtils.normalizeCustomRange(state.poCustomFromIso, state.poCustomToIso)
        _uiState.update {
            it.copy(
                poPeriodFilter = p,
                poCustomFromIso = normFrom,
                poCustomToIso = normTo,
                poSearchAutoCapReached = false
            )
        }
        refreshPurchasingData(
            periodFilter = p,
            customFromIso = normFrom,
            customToIso = normTo,
            showLoading = true
        )
    }

    fun applyPoCustomPeriod(fromIso: String, toIso: String) {
        val (normFrom, normTo) = FilterDateUtils.normalizeCustomRange(fromIso, toIso)
        _uiState.update {
            it.copy(
                poPeriodFilter = "Kustom",
                poCustomFromIso = normFrom,
                poCustomToIso = normTo,
                poSearchAutoCapReached = false
            )
        }
        refreshPurchasingData(
            periodFilter = "Kustom",
            customFromIso = normFrom,
            customToIso = normTo,
            showLoading = true
        )
    }

    fun updatePoSupplierFilter(sup: String) {
        _uiState.update { it.copy(poSupplierFilter = sup, poSearchAutoCapReached = false) }
        schedulePoSearchExhaustion()
    }

    fun updatePoStatusFilter(s: String) {
        _uiState.update { it.copy(poStatusFilter = s, poSearchAutoCapReached = false) }
        schedulePoSearchExhaustion()
    }

    fun updatePoPaymentMethodFilter(m: String) {
        _uiState.update { it.copy(poPaymentMethodFilter = m, poSearchAutoCapReached = false) }
        schedulePoSearchExhaustion()
    }

    fun updatePoPayableStatusFilter(s: String) = _uiState.update { it.copy(poPayableStatusFilter = s) }
    fun updatePoSort(sort: TxSortOption) = _uiState.update { it.copy(poSortOption = sort) }

    fun resetPoFilters() {
        poSearchExhaustJob?.cancel()
        val periodChanged = _uiState.value.poPeriodFilter != "Bulan Ini"
        _uiState.update {
            it.copy(
                poSearch = "", poPeriodFilter = "Bulan Ini", poSupplierFilter = "Semua",
                poStatusFilter = "Semua", poPaymentMethodFilter = "Semua",
                poPayableStatusFilter = "Semua", poSortOption = TxSortOption.NEWEST,
                isPoExhaustingSearch = false, poSearchAutoCapReached = false
            )
        }
        if (periodChanged) {
            refreshPurchasingData(periodFilter = "Bulan Ini", showLoading = true)
        }
    }

    fun refreshPurchasingData(
        periodFilter: String = _uiState.value.poPeriodFilter,
        customFromIso: String = _uiState.value.poCustomFromIso,
        customToIso: String = _uiState.value.poCustomToIso,
        showLoading: Boolean = true,
        isBackgroundRefresh: Boolean = false
    ) {
        if (!_uiState.value.isAuthenticated) return
        purchasingJob?.cancel()
        poLoadMoreJob?.cancel()
        poSearchExhaustJob?.cancel()
        purchasingJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isPurchasingLoading = showLoading,
                    isPurchasingRefreshing = isBackgroundRefresh,
                    isPoLoadingMore = false,
                    isPoExhaustingSearch = false,
                    poSearchAutoCapReached = false,
                    poPage = 1
                )
            }
            when (
                val res = repository.fetchPurchasingForPeriod(
                    periodFilter = periodFilter,
                    page = 1,
                    limit = 100,
                    customFromIso = customFromIso,
                    customToIso = customToIso
                )
            ) {
                is ApiResult.Success -> {
                    lastPurchasingSyncAtMs = System.currentTimeMillis()
                    purchasingDirty = false
                    _uiState.update {
                        it.copy(
                            isPurchasingLoading = false,
                            isPurchasingRefreshing = false,
                            isPoLoadingMore = false,
                            isServerOnline = true,
                            poPage = res.data.page,
                            poTotalCount = res.data.totalCount,
                            poHasMore = res.data.hasMore,
                            purchasingMeta = res.data.meta
                        )
                    }
                    if (shouldAutoScanPo(_uiState.value)) {
                        schedulePoSearchExhaustion(skipDebounce = true)
                    }
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isPurchasingLoading = false, isPurchasingRefreshing = false, isPoLoadingMore = false) }
                    handleSessionExpired()
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isPurchasingLoading = false, isPurchasingRefreshing = false, isPoLoadingMore = false) }
                }
            }
        }
    }

    fun loadMorePurchases() {
        val state = _uiState.value
        if (!state.isAuthenticated || state.isPurchasingLoading || state.isPoLoadingMore || state.isPoExhaustingSearch || !state.poHasMore) return
        val nextPage = state.poPage + 1
        poLoadMoreJob?.cancel()
        poLoadMoreJob = viewModelScope.launch {
            _uiState.update { it.copy(isPoLoadingMore = true) }
            when (
                val res = repository.fetchPurchasingForPeriod(
                    periodFilter = state.poPeriodFilter,
                    page = nextPage,
                    limit = 100,
                    customFromIso = state.poCustomFromIso,
                    customToIso = state.poCustomToIso
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isPoLoadingMore = false,
                            isServerOnline = true,
                            poPage = res.data.page,
                            poTotalCount = maxOf(it.poTotalCount, res.data.totalCount),
                            poHasMore = res.data.hasMore && res.data.loadedCount > 0
                        )
                    }
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isPoLoadingMore = false) }
                    handleSessionExpired()
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isPoLoadingMore = false) }
                }
            }
        }
    }

    fun continuePoSearchScan() {
        schedulePoSearchExhaustion(maxPages = MAX_AUTO_SEARCH_PAGES, skipDebounce = true)
    }

    private fun shouldAutoScanPo(state: MainUiState): Boolean {
        if (!state.isAuthenticated || !state.poHasMore || state.purchasingTab != PurchasingTab.RECEIPTS_PO) return false
        return state.poSearch.trim().length >= 2 ||
            state.poSupplierFilter != "Semua" ||
            state.poStatusFilter != "Semua" ||
            state.poPaymentMethodFilter != "Semua"
    }

    private fun schedulePoSearchExhaustion(
        maxPages: Int = MAX_AUTO_SEARCH_PAGES,
        skipDebounce: Boolean = false
    ) {
        poSearchExhaustJob?.cancel()
        val initial = _uiState.value
        if (!shouldAutoScanPo(initial)) {
            _uiState.update { it.copy(isPoExhaustingSearch = false, poSearchAutoCapReached = false) }
            return
        }
        poSearchExhaustJob = viewModelScope.launch {
            if (!skipDebounce) delay(SEARCH_DEBOUNCE_MS)
            while (isActive && (_uiState.value.isPurchasingLoading || _uiState.value.isSyncing)) {
                delay(120)
            }
            var fetched = 0
            while (isActive && fetched < maxPages && shouldAutoScanPo(_uiState.value)) {
                val snap = _uiState.value
                val nextPage = snap.poPage + 1
                _uiState.update { it.copy(isPoExhaustingSearch = true, poSearchAutoCapReached = false) }
                when (
                    val res = repository.fetchPurchasingForPeriod(
                        periodFilter = snap.poPeriodFilter,
                        page = nextPage,
                        limit = 100,
                        customFromIso = snap.poCustomFromIso,
                        customToIso = snap.poCustomToIso
                    )
                ) {
                    is ApiResult.Success -> {
                        fetched++
                        val stillHasMore = res.data.hasMore && res.data.loadedCount > 0
                        _uiState.update {
                            it.copy(
                                isServerOnline = true,
                                poPage = res.data.page,
                                poTotalCount = maxOf(it.poTotalCount, res.data.totalCount),
                                poHasMore = stillHasMore
                            )
                        }
                        if (!stillHasMore) break
                    }
                    is ApiResult.Unauthorized -> {
                        _uiState.update { it.copy(isPoExhaustingSearch = false) }
                        handleSessionExpired()
                        return@launch
                    }
                    is ApiResult.HttpError, is ApiResult.NetworkError -> {
                        break
                    }
                }
            }
            _uiState.update {
                it.copy(
                    isPoExhaustingSearch = false,
                    poSearchAutoCapReached = fetched >= maxPages && it.poHasMore && shouldAutoScanPo(it)
                )
            }
        }
    }

    fun quickFilterPoStatus(status: String) {
        _uiState.update {
            val next = if (it.purchasingTab == PurchasingTab.RECEIPTS_PO && it.poStatusFilter == status) "Semua" else status
            it.copy(purchasingTab = PurchasingTab.RECEIPTS_PO, poStatusFilter = next, selectedPoIds = emptySet(), poSearchAutoCapReached = false)
        }
        schedulePoSearchExhaustion()
    }

    fun updateReportFilter(filter: ReportFilterState) {
        _uiState.update { it.copy(reportFilter = filter) }
    }

    fun resetReportFilter() {
        _uiState.update { state ->
            state.copy(
                reportFilter = ReportFilterState(reportKind = state.reportFilter.reportKind)
            )
        }
        showToast("Filter laporan direset.")
    }

    internal fun notifyMutation(result: MutationResult, successMsg: String) {
        when {
            result.rejected -> showToast(result.message ?: "Permintaan ditolak oleh server.", isWarning = true)
            !result.syncedRemote && result.message != null -> showToast("$successMsg ${result.message}", isWarning = true)
            else -> showToast(successMsg)
        }
    }

    // CRUD Operations (API Remote-First + Room Cache)
    fun saveItem(entity: MasterItemEntity, isEdit: Boolean, saveAndNew: Boolean = false) {
        viewModelScope.launch {
            val res = repository.saveItem(entity)
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            prefsStore.saveMasterDraftJson("")
            if (saveAndNew) {
                val origin = _uiState.value.activeMasterEditor?.originDestination ?: AppDestination.MASTER
                _uiState.update {
                    it.copy(
                        activeSheet = null,
                        destination = AppDestination.MASTER_EDITOR,
                        masterTab = MasterTab.ITEMS,
                        activeMasterEditor = MasterEditorSession(
                            kind = MasterDraftKind.ITEM,
                            item = null,
                            originDestination = origin
                        )
                    )
                }
                notifyMutation(res, "Barang disimpan. Silakan input barang berikutnya.")
            } else {
                val origin = _uiState.value.activeMasterEditor?.originDestination ?: AppDestination.MASTER
                _uiState.update {
                    it.copy(
                        activeSheet = null,
                        activeMasterEditor = null,
                        destination = if (it.destination == AppDestination.MASTER_EDITOR) origin else it.destination
                    )
                }
                notifyMutation(res, if (isEdit) "Perubahan barang disimpan." else "Barang baru ditambahkan.")
            }
        }
    }

    fun applyBulkPriceUpdates(newPricesById: Map<String, Long>) {
        if (newPricesById.isEmpty()) return
        viewModelScope.launch {
            val res = repository.applyBulkPriceUpdates(items.value, newPricesById)
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            clearAllMasterSelections()
            closeSheet()
            notifyMutation(res, "Harga massal berhasil diperbarui (${newPricesById.size} barang).")
        }
    }

    fun applyBulkAttributes(patch: BulkAttributePatch) {
        val ids = _uiState.value.selectedItemIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val res = repository.applyBulkAttributes(items.value, ids, patch)
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            clearAllMasterSelections()
            closeSheet()
            notifyMutation(res, "Atribut massal diperbarui (${ids.size} barang).")
        }
    }

    fun bulkUpdateStockThresholds(
        codes: Set<String>,
        minStock: Int?,
        maxStock: Int?,
        reorderQty: Int?,
        onDone: () -> Unit = {}
    ) {
        if (codes.isEmpty() || (minStock == null && maxStock == null && reorderQty == null)) {
            onDone()
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            val res = repository.bulkUpdateStockThresholds(
                currentItems = items.value,
                ids = codes,
                minStock = minStock,
                maxStock = maxStock,
                reorderQty = reorderQty
            )
            _uiState.update { it.copy(isSyncing = false) }
            val msg = res.message ?: "Batas stok diperbarui (${codes.size} barang)."
            showToast(msg, isWarning = !res.syncedRemote)
            onDone()
        }
    }

    fun saveCustomer(entity: CustomerEntity) {
        viewModelScope.launch {
            val isExisting = customers.value.any { it.id.equals(entity.id.trim(), ignoreCase = true) }
            val res = repository.saveCustomer(entity, includePoints = !isExisting)
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            prefsStore.saveMasterDraftJson("")
            val origin = _uiState.value.activeMasterEditor?.originDestination ?: AppDestination.MASTER
            _uiState.update {
                it.copy(
                    activeSheet = null,
                    activeMasterEditor = null,
                    destination = if (it.destination == AppDestination.MASTER_EDITOR) origin else it.destination
                )
            }
            notifyMutation(res, "Data pelanggan disimpan.")
        }
    }

    fun applyCustomerBulkPatch(patch: CustomerBulkPatch) {
        val ids = _uiState.value.selectedCustomerIds
        val targetCount = if (ids.isNotEmpty()) ids.size else customers.value.size
        viewModelScope.launch {
            val res = repository.applyCustomerBulkPatch(customers.value, ids, patch)
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            clearAllMasterSelections()
            closeSheet()
            notifyMutation(res, "Opsi member diperbarui ($targetCount pelanggan).")
        }
    }

    fun saveSupplier(entity: SupplierEntity) {
        viewModelScope.launch {
            val res = repository.saveSupplier(entity)
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            prefsStore.saveMasterDraftJson("")
            val origin = _uiState.value.activeMasterEditor?.originDestination ?: AppDestination.MASTER
            val shouldAssignToCart = _uiState.value.assignNewSupplierToActiveCart && _uiState.value.activeGoodsReceiptDraft != null
            val updatedCartDraft = if (shouldAssignToCart) {
                _uiState.value.activeGoodsReceiptDraft?.let { cart ->
                    cart.copy(
                        supplier = cart.supplier.copy(
                            matchStatus = com.example.data.ai.MatchStatus.MATCHED,
                            matchedSupplierId = entity.id,
                            matchedSupplierName = entity.name,
                            stagingName = entity.name,
                            createNewMaster = false
                        )
                    )
                }
            } else {
                _uiState.value.activeGoodsReceiptDraft
            }
            if (shouldAssignToCart && updatedCartDraft != null) {
                prefsStore.saveGoodsReceiptDraftJson(LocalDraftCodec.encodeGoodsReceiptDraft(updatedCartDraft))
            }
            _uiState.update {
                it.copy(
                    activeSheet = null,
                    activeMasterEditor = null,
                    assignNewSupplierToActiveCart = false,
                    activeGoodsReceiptDraft = updatedCartDraft,
                    destination = if (it.destination == AppDestination.MASTER_EDITOR) origin else it.destination
                )
            }
            notifyMutation(
                res,
                if (shouldAssignToCart) "Pemasok '${entity.name}' disimpan & dipilih di keranjang." else "Data pemasok disimpan."
            )
        }
    }

    fun applySupplierBulkPatch(patch: SupplierBulkPatch) {
        val ids = _uiState.value.selectedSupplierIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val res = repository.applySupplierBulkPatch(suppliers.value, ids, patch)
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            clearAllMasterSelections()
            closeSheet()
            notifyMutation(res, "Atribut pemasok diperbarui (${ids.size} pemasok).")
        }
    }

    fun saveEmployee(entity: EmployeeEntity) {
        viewModelScope.launch {
            val res = repository.saveEmployee(entity)
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            prefsStore.saveMasterDraftJson("")
            val origin = _uiState.value.activeMasterEditor?.originDestination ?: AppDestination.MASTER
            _uiState.update {
                it.copy(
                    activeSheet = null,
                    activeMasterEditor = null,
                    destination = if (it.destination == AppDestination.MASTER_EDITOR) origin else it.destination
                )
            }
            notifyMutation(res, "Data karyawan disimpan.")
        }
    }

    fun applyEmployeeBulkPatch(patch: EmployeeBulkPatch) {
        val ids = _uiState.value.selectedEmployeeIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val res = repository.applyEmployeeBulkPatch(employees.value, ids, patch)
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            clearAllMasterSelections()
            closeSheet()
            notifyMutation(res, "Atribut karyawan diperbarui (${ids.size} karyawan).")
        }
    }

    fun confirmBulkDelete(tab: MasterTab) {
        val state = _uiState.value
        viewModelScope.launch {
            val (count, label, res) = when (tab) {
                MasterTab.ITEMS -> {
                    val ids = state.selectedItemIds
                    val r = repository.deleteItemsByIds(ids)
                    Triple(ids.size, "barang", r)
                }
                MasterTab.CUSTOMERS -> {
                    val ids = state.selectedCustomerIds
                    val r = repository.deleteCustomersByIds(ids)
                    Triple(ids.size, "pelanggan", r)
                }
                MasterTab.SUPPLIERS -> {
                    val ids = state.selectedSupplierIds
                    val r = repository.deleteSuppliersByIds(ids)
                    Triple(ids.size, "pemasok", r)
                }
                MasterTab.EMPLOYEES -> {
                    val ids = state.selectedEmployeeIds
                    val r = repository.deleteEmployeesByIds(ids)
                    Triple(ids.size, "karyawan", r)
                }
            }
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            clearAllMasterSelections()
            closeSheet()
            if (count > 0) notifyMutation(res, "$count data $label berhasil dihapus.")
        }
    }

    fun createPurchaseOrder(
        supplier: String,
        warehouse: String,
        paymentMethod: String,
        eta: String,
        notes: String,
        itemsSummary: String,
        total: Long,
        receiveImmediately: Boolean = false,
        noFaktur: String = "",
        potongan: Long = 0L,
        biayaLain: Long = 0L,
        jmlBayar: Long? = null,
        jmlCicilan: Int = 0,
        dueDateIso: String = "",
        assignedBuyer: String = "",
        openPdfAfterSave: Boolean = false
    ) {
        val prefix = if (receiveImmediately) "BL" else "PO"
        val currentYear = FilterDateUtils.REFERENCE_TODAY_ISO.take(4)
        val poNo = noFaktur.trim().ifBlank { "$prefix-$currentYear-${Random.nextInt(100, 999)}" }
        val initialStatus = if (receiveImmediately) "Diterima" else "Menunggu"
        val resolvedPaid = when {
            jmlBayar != null -> jmlBayar.coerceIn(0L, total.coerceAtLeast(0L))
            receiveImmediately && (paymentMethod.equals("Cash", ignoreCase = true) || paymentMethod.equals("Tunai", ignoreCase = true)) -> total.coerceAtLeast(0L)
            else -> 0L
        }
        val resolvedDueDate = dueDateIso.trim().ifBlank {
            when {
                paymentMethod.contains("30") -> FilterDateUtils.plusDaysIso(days = 30)
                paymentMethod.contains("14") -> FilterDateUtils.plusDaysIso(days = 14)
                paymentMethod.contains("7") -> FilterDateUtils.plusDaysIso(days = 7)
                else -> FilterDateUtils.REFERENCE_TODAY_ISO
            }
        }
        val formattedNotes = buildString {
            if (!receiveImmediately && assignedBuyer.isNotBlank()) {
                append("[Petugas: ${assignedBuyer.trim()}]")
            }
            if (potongan > 0L) {
                if (isNotEmpty()) append(" • ")
                append("Potongan: ${FormatUtils.formatRupiah(potongan)}")
            }
            if (biayaLain > 0L) {
                if (isNotEmpty()) append(" • ")
                append("Biaya Lain: ${FormatUtils.formatRupiah(biayaLain)}")
            }
            val cleanNote = notes.trim()
            if (cleanNote.isNotBlank()) {
                if (isNotEmpty()) append(" • ")
                append(cleanNote)
            }
        }
        val po = PurchaseOrderEntity(
            poNumber = poNo,
            supplier = supplier,
            warehouse = warehouse.ifBlank { com.example.data.api.MasterLookupStore.current.defaultWarehouseName() },
            eta = if (receiveImmediately) "Diterima langsung" else eta.ifBlank { "Menunggu GRN" },
            dateIso = FilterDateUtils.REFERENCE_TODAY_ISO,
            dueDateIso = resolvedDueDate,
            paymentMethod = paymentMethod,
            notes = formattedNotes,
            total = total.coerceAtLeast(0L),
            paidAmount = resolvedPaid,
            status = initialStatus,
            itemsSummary = itemsSummary
        )
        viewModelScope.launch {
            val res = repository.savePurchaseOrder(
                po = po,
                catalogItems = items.value,
                suppliersList = suppliers.value,
                receiveImmediately = receiveImmediately,
                noFaktur = noFaktur.trim().ifBlank { null },
                potongan = potongan,
                biayaLain = biayaLain,
                jmlBayar = jmlBayar,
                jmlCicilan = jmlCicilan
            )
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            prefsStore.savePurchaseDraftJson("")
            clearPurchaseDraftSession()
            val returnDest = _uiState.value.purchaseEditorOriginDestination
            _uiState.update {
                it.copy(
                    activeSheet = null,
                    purchasingTab = PurchasingTab.RECEIPTS_PO,
                    destination = if (!openPdfAfterSave && it.destination == AppDestination.PURCHASE_EDITOR) {
                        returnDest
                    } else {
                        it.destination
                    }
                )
            }
            if (receiveImmediately) {
                notifyMutation(res, "$poNo langsung diterima (GRN) & stok bertambah.")
            } else {
                notifyMutation(res, "$poNo berhasil dibuat sebagai Rencana PO.")
            }
            if (openPdfAfterSave) {
                openPurchasePdfPreview(po)
            }
            purchasingDirty = true
            if (res.syncedRemote) {
                refreshPurchasingData(showLoading = false, isBackgroundRefresh = true)
                invalidateHomeCacheAndRefresh()
            }
        }
    }

    fun receivePo(poNumber: String) {
        val target = purchaseOrders.value.firstOrNull { it.poNumber == poNumber } ?: return
        viewModelScope.launch {
            val (count, res) = repository.receivePurchaseOrders(listOf(target), items.value)
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            closeSheet()
            if (count > 0) {
                notifyMutation(res, "$poNumber diterima (GRN) & stok katalog diperbarui.")
                purchasingDirty = true
                if (res.syncedRemote) {
                    refreshPurchasingData(showLoading = false, isBackgroundRefresh = true)
                    invalidateHomeCacheAndRefresh()
                }
            }
        }
    }

    fun requestBulkReceiveSelectedPos() {
        val selected = _uiState.value.selectedPoIds
        val targets = purchaseOrders.value.filter { it.poNumber in selected && it.status != "Diterima" }
        if (targets.isEmpty()) {
            showToast("Pilih minimal 1 PO berstatus Menunggu/Dikirim.", isWarning = true)
            return
        }
        openSheet(ActiveSheet.BulkReceivePoWarehouse(targets.size))
    }

    fun bulkReceiveSelectedPos(warehouseNameOrCode: String? = null) {
        val selected = _uiState.value.selectedPoIds
        val targets = purchaseOrders.value.filter { it.poNumber in selected && it.status != "Diterima" }
        if (targets.isEmpty()) {
            showToast("Pilih minimal 1 PO berstatus Menunggu/Dikirim.", isWarning = true)
            return
        }
        viewModelScope.launch {
            val (count, res) = repository.receivePurchaseOrders(targets, items.value, kodeGudang = warehouseNameOrCode)
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            closeSheet()
            clearPoSelection()
            notifyMutation(res, "$count PO berhasil diterima (GRN) & stok diperbarui.")
            purchasingDirty = true
            if (res.syncedRemote) {
                refreshPurchasingData(showLoading = false, isBackgroundRefresh = true)
                invalidateHomeCacheAndRefresh()
            }
        }
    }

    fun deletePendingPo(poNumber: String) {
        viewModelScope.launch {
            val (removed, res) = repository.deletePendingPurchaseOrders(setOf(poNumber), purchaseOrders.value)
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            closeSheet()
            if (removed > 0) {
                notifyMutation(res, "$poNumber berhasil dihapus.")
                purchasingDirty = true
                if (res.syncedRemote) {
                    refreshPurchasingData(showLoading = false, isBackgroundRefresh = true)
                    invalidateHomeCacheAndRefresh()
                }
            } else {
                showToast("PO yang sudah diterima tidak dapat dihapus.", isWarning = true)
            }
        }
    }

    fun requestBulkDeleteSelectedPendingPos() {
        val selected = _uiState.value.selectedPoIds
        val pendingCount = purchaseOrders.value.count { it.poNumber in selected && it.status != "Diterima" }
        if (pendingCount == 0) {
            showToast("Tidak ada PO menunggu yang dapat dihapus.", isWarning = true)
            return
        }
        openSheet(ActiveSheet.BulkDeletePoConfirm(pendingCount))
    }

    fun bulkDeleteSelectedPendingPos() {
        val selected = _uiState.value.selectedPoIds
        viewModelScope.launch {
            val (removed, res) = repository.deletePendingPurchaseOrders(selected, purchaseOrders.value)
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            closeSheet()
            clearPoSelection()
            if (removed > 0) {
                notifyMutation(res, "$removed PO menunggu berhasil dihapus.")
                purchasingDirty = true
                if (res.syncedRemote) {
                    refreshPurchasingData(showLoading = false, isBackgroundRefresh = true)
                    invalidateHomeCacheAndRefresh()
                }
            } else {
                showToast("Tidak ada PO menunggu yang dapat dihapus.", isWarning = true)
            }
        }
    }

    // ─── Extended Multi-Select Bulk Actions & Master Shortcuts ───────────────
    fun bulkSetMasterActiveStatus(tab: MasterTab, isActive: Boolean) {
        val state = _uiState.value
        viewModelScope.launch {
            val (count, label, res) = when (tab) {
                MasterTab.ITEMS -> {
                    val ids = state.selectedItemIds
                    Triple(ids.size, "barang", repository.bulkSetItemsActiveStatus(items.value, ids, isActive))
                }
                MasterTab.CUSTOMERS -> {
                    val ids = state.selectedCustomerIds
                    Triple(ids.size, "pelanggan", repository.bulkSetCustomersActiveStatus(customers.value, ids, isActive))
                }
                MasterTab.SUPPLIERS -> {
                    val ids = state.selectedSupplierIds
                    Triple(ids.size, "pemasok", repository.bulkSetSuppliersActiveStatus(suppliers.value, ids, isActive))
                }
                MasterTab.EMPLOYEES -> {
                    val ids = state.selectedEmployeeIds
                    Triple(ids.size, "karyawan", repository.bulkSetEmployeesActiveStatus(employees.value, ids, isActive))
                }
            }
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            closeSheet()
            clearAllMasterSelections()
            val verb = if (isActive) "diaktifkan" else "dinonaktifkan"
            if (count > 0) notifyMutation(res, "$count data $label berhasil $verb.")
        }
    }

    fun printBarcodeOrPriceTagPdf(
        context: Context,
        request: BarcodePdfRequest,
        isPriceTag: Boolean,
        printDirect: Boolean
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBulkBusy = true) }
            val prefix = if (isPriceTag) "pricetag" else "barcode"
            val title = if (isPriceTag) "Price Tag Rak" else "Barcode Label"
            when (val res = operationalRepo.downloadBarcodeOrPriceTagPdf(context, request, prefix)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    closeSheet()
                    if (printDirect) {
                        ReportExporter.printPdf(context, res.data, title)
                    } else {
                        ReportExporter.shareFile(context, res.data, "application/pdf", title)
                    }
                    showToast("$title PDF siap ${if (printDirect) "dicetak" else "dibagikan"}.")
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    handleSessionExpired()
                }
                else -> {
                    // Fallback PDF lokal dari profil printer tersimpan
                    val savedPrefs = preferences.value
                    val fallback = if (isPriceTag) {
                        LabelPdfExporter.generatePriceTagTestPdf(context, savedPrefs.printerSettings.storeName, savedPrefs.printerSettings.priceTagProfile)
                    } else {
                        LabelPdfExporter.generateBarcodeLabelTestPdf(context, savedPrefs.printerSettings.barcodeLabelProfile)
                    }
                    _uiState.update { it.copy(isBulkBusy = false) }
                    closeSheet()
                    if (fallback != null) {
                        if (printDirect) ReportExporter.printPdf(context, fallback, title)
                        else ReportExporter.shareFile(context, fallback, "application/pdf", title)
                        showToast("Server PDF tidak tersedia; menampilkan sampel $title lokal.", isWarning = true)
                    } else {
                        showToast("Gagal membuat PDF $title.", isWarning = true)
                    }
                }
            }
        }
    }

    fun exportSelectedMasterPdf(context: Context, tab: MasterTab) {
        val state = _uiState.value
        val codes = when (tab) {
            MasterTab.ITEMS -> state.selectedItemIds.toList()
            MasterTab.CUSTOMERS -> state.selectedCustomerIds.toList()
            MasterTab.SUPPLIERS -> state.selectedSupplierIds.toList()
            MasterTab.EMPLOYEES -> emptyList()
        }
        if (codes.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBulkBusy = true) }
            val res = when (tab) {
                MasterTab.ITEMS -> operationalRepo.downloadItemsExportPdf(context, codes)
                MasterTab.CUSTOMERS -> operationalRepo.downloadCustomersExportPdf(context, codes)
                MasterTab.SUPPLIERS -> operationalRepo.downloadSuppliersExportPdf(context, codes)
                MasterTab.EMPLOYEES -> ApiResult.HttpError(400, "Ekspor PDF tidak tersedia untuk karyawan.")
            }
            _uiState.update { it.copy(isBulkBusy = false) }
            when (res) {
                is ApiResult.Success -> {
                    closeSheet()
                    clearAllMasterSelections()
                    ReportExporter.printPdf(context, res.data, "Daftar ${tab.label}")
                    showToast("PDF ${codes.size} ${tab.label.lowercase()} siap dicetak.")
                }
                is ApiResult.Unauthorized -> handleSessionExpired()
                is ApiResult.HttpError -> showToast(res.message, isWarning = true)
                is ApiResult.NetworkError -> showToast(res.message, isWarning = true)
            }
        }
    }

    fun exportSelectedMasterCsv(context: Context, tab: MasterTab) {
        val state = _uiState.value
        when (tab) {
            MasterTab.ITEMS -> {
                val selected = items.value.filter { it.id in state.selectedItemIds }
                if (selected.isEmpty()) return
                val exactHeaders = listOf(
                    "KODE", "NAMA", "ALIAS", "BARCODE", "BARCODE PABRIK", "SATUAN", "DIVISI", "KELOMPOK", "PEMASOK", "",
                    "HRGBELI", "MARGIN", "HRGJUAL", "STOK MIN", "STOK MAX", "STOK OPNAME", "JML REORDER", "JML REORDER",
                    "MARGIN1", "HRGLEVEL1", "MARGIN2", "HRGLEVEL2", "MARGIN3", "HRGLEVEL3",
                    "HTINGAT1MIN", "HTINGKAT1MAX", "HRGTINGKAT1",
                    "HTINGAT2MIN", "HTINGKAT 2MAX", "HRGTINGKAT 2",
                    "HTINGAT3MIN", "HTINGKAT3MAX", "HRGTINGKAT3"
                )
                fun fmtPct(v: Double): String = if (v == 0.0) "0" else String.format(Locale.US, "%.2f", v)
                TransactionExporter.exportAndShareCsv(
                    context = context,
                    fileBaseName = "Master_Barang_${selected.size}",
                    headers = exactHeaders,
                    rows = selected.map { item ->
                        val marginPct = if (item.cost > 0L) {
                            ((item.price - item.cost).toDouble() / item.cost) * 100.0
                        } else 0.0
                        listOf(
                            item.id,
                            item.name,
                            item.alias,
                            item.sku,
                            item.factoryBarcode,
                            item.unit,
                            item.category,
                            item.groupName,
                            item.supplier,
                            "",
                            item.cost.toString(),
                            fmtPct(marginPct),
                            item.price.toString(),
                            item.minStock.toString(),
                            item.maxStock.toString(),
                            item.stockOpname.toString(),
                            item.reorderQty.toString(),
                            item.reorderQty.toString(),
                            fmtPct(item.margin1),
                            item.priceLevel1.toString(),
                            fmtPct(item.margin2),
                            item.priceLevel2.toString(),
                            fmtPct(item.margin3),
                            item.priceLevel3.toString(),
                            item.tier1Min.toString(),
                            item.tier1Max.toString(),
                            item.tier1Price.toString(),
                            item.tier2Min.toString(),
                            item.tier2Max.toString(),
                            item.tier2Price.toString(),
                            item.tier3Min.toString(),
                            item.tier3Max.toString(),
                            item.tier3Price.toString()
                        )
                    }
                )
            }
            MasterTab.CUSTOMERS -> {
                val selected = customers.value.filter { it.id in state.selectedCustomerIds }
                if (selected.isEmpty()) return
                TransactionExporter.exportAndShareCsv(
                    context = context,
                    fileBaseName = "Master_Pelanggan_${selected.size}",
                    headers = listOf("Kode", "Nama", "Kota", "Telepon", "WhatsApp", "Level", "Poin", "Piutang", "Expired", "Status"),
                    rows = selected.map {
                        listOf(it.id, it.name, it.city, it.phone, it.whatsapp, it.tier, it.points.toString(), it.balance.toString(), it.expiryDate, if (it.isActive) "Aktif" else "Nonaktif")
                    }
                )
            }
            MasterTab.SUPPLIERS -> {
                val selected = suppliers.value.filter { it.id in state.selectedSupplierIds }
                if (selected.isEmpty()) return
                TransactionExporter.exportAndShareCsv(
                    context = context,
                    fileBaseName = "Master_Pemasok_${selected.size}",
                    headers = listOf("Kode", "Nama", "Kota", "Telepon", "Termin", "Batas Kredit", "Sisa Hutang", "Status"),
                    rows = selected.map {
                        listOf(it.id, it.name, it.city, it.contact, it.terms, it.creditLimit.toString(), it.debt.toString(), if (it.isActive) "Aktif" else "Nonaktif")
                    }
                )
            }
            MasterTab.EMPLOYEES -> {
                val selected = employees.value.filter { it.id in state.selectedEmployeeIds }
                if (selected.isEmpty()) return
                TransactionExporter.exportAndShareCsv(
                    context = context,
                    fileBaseName = "Master_Karyawan_${selected.size}",
                    headers = listOf("Kode", "Nama", "Jabatan", "Shift", "Kota", "Telepon", "Komisi %", "Status"),
                    rows = selected.map {
                        listOf(it.id, it.name, it.role, it.shift, it.city, it.phone, it.commissionPct.toString(), if (it.isActive) "Aktif" else "Nonaktif")
                    }
                )
            }
        }
        closeSheet()
        clearAllMasterSelections()
        showToast("Ekspor CSV ${tab.label.lowercase()} selesai.")
    }

    fun printMemberCardsPdf(context: Context, codes: List<String>) {
        if (codes.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBulkBusy = true) }
            val storeName = preferences.value.printerSettings.storeName.ifBlank { null }
            val res = operationalRepo.downloadMemberCardsPdf(context, codes, storeName)
            _uiState.update { it.copy(isBulkBusy = false) }
            when (res) {
                is ApiResult.Success -> {
                    ReportExporter.printPdf(context, res.data, "Kartu Member (${codes.size})")
                    clearAllMasterSelections()
                    showToast("Kartu Member PDF (${codes.size} pelanggan) siap dicetak.")
                }
                is ApiResult.Unauthorized -> handleSessionExpired()
                is ApiResult.HttpError -> showToast(res.message, isWarning = true)
                is ApiResult.NetworkError -> showToast(res.message, isWarning = true)
            }
        }
    }

    fun extendCustomersExpired(codes: List<String>, addMonths: Int?, newExpiredDate: String?) {
        if (codes.isEmpty()) return
        viewModelScope.launch {
            when (val res = operationalRepo.extendCustomerExpired(codes, addMonths, newExpiredDate)) {
                is ApiResult.Success -> {
                    closeSheet()
                    clearAllMasterSelections()
                    showToast("Masa berlaku ${codes.size} member berhasil diperpanjang.")
                    triggerSync(silent = true)
                }
                is ApiResult.Unauthorized -> handleSessionExpired()
                is ApiResult.HttpError -> showToast(res.message, isWarning = true)
                is ApiResult.NetworkError -> showToast(res.message, isWarning = true)
            }
        }
    }

    fun resetSelectedPoints(isEmployee: Boolean, codes: List<String>, alasan: String) {
        if (codes.isEmpty()) return
        viewModelScope.launch {
            val res = if (isEmployee) {
                operationalRepo.resetEmployeePoints(codes, alasan)
            } else {
                operationalRepo.resetCustomerPoints(codes, alasan)
            }
            when (res) {
                is ApiResult.Success -> {
                    closeSheet()
                    clearAllMasterSelections()
                    val target = if (isEmployee) "karyawan" else "pelanggan"
                    showToast("Poin ${codes.size} $target berhasil direset.")
                    triggerSync(silent = true)
                }
                is ApiResult.Unauthorized -> handleSessionExpired()
                is ApiResult.HttpError -> showToast(res.message, isWarning = true)
                is ApiResult.NetworkError -> showToast(res.message, isWarning = true)
            }
        }
    }

    fun adjustEmployeePoints(employee: EmployeeEntity, delta: Int, alasan: String) {
        viewModelScope.launch {
            when (val res = operationalRepo.adjustEmployeePoints(employee.id, delta, alasan)) {
                is ApiResult.Success -> {
                    closeSheet()
                    val sign = if (delta >= 0) "+" else ""
                    showToast("Poin ${employee.name} disesuaikan ($sign$delta).")
                }
                is ApiResult.Unauthorized -> handleSessionExpired()
                is ApiResult.HttpError -> showToast(res.message, isWarning = true)
                is ApiResult.NetworkError -> showToast(res.message, isWarning = true)
            }
        }
    }

    suspend fun fetchCustomerLoyaltyHistory(customer: CustomerEntity): CustomerLoyaltyHistory? {
        return when (val res = operationalRepo.fetchCustomerLoyaltyHistory(customer.id, customer.name, customer.points, customer.expiryDate)) {
            is ApiResult.Success -> res.data
            is ApiResult.Unauthorized -> {
                handleSessionExpired()
                null
            }
            else -> null
        }
    }

    fun openKartuStokForItem(kodeBarang: String) {
        closeSheet()
        _uiState.update {
            it.copy(
                pendingKartuStokCode = kodeBarang.trim(),
                destination = AppDestination.INVENTORY
            )
        }
        operational.loadKartuStok(kodeBarang, page = 1)
    }

    fun clearPendingKartuStokCode() {
        _uiState.update { it.copy(pendingKartuStokCode = null) }
    }

    fun openStockOpnameWithRack(rack: String?) {
        val clean = rack?.trim()?.takeIf { it.isNotBlank() && it != "-" }
        _uiState.update {
            it.copy(
                pendingOpnameRack = clean,
                destination = AppDestination.STOCK_OPNAME
            )
        }
    }

    fun clearPendingOpnameRack() {
        _uiState.update { it.copy(pendingOpnameRack = null) }
    }

    fun openPurchaseDraftFromRestock(selected: List<LowStockSuggestionRow>) {
        if (selected.isEmpty()) {
            showToast("Pilih minimal 1 barang untuk dibuatkan draf pembelian.", isWarning = true)
            return
        }
        val itemsById = items.value.associateBy { it.id.uppercase() }
        val draftLines = linkedMapOf<String, Int>()
        val lineUnits = linkedMapOf<String, String>()
        val linePrices = linkedMapOf<String, Long>()
        selected.forEach { row ->
            val matched = itemsById[row.kodeBarang.uppercase()]
            val key = matched?.name?.ifBlank { row.namaBarang } ?: row.namaBarang.ifBlank { row.kodeBarang }
            draftLines[key] = row.suggestedQty.coerceAtLeast(1)
            val unit = row.satuan.ifBlank { matched?.unit.orEmpty() }
            if (unit.isNotBlank()) lineUnits[key] = unit
            val cost = row.hargaBeli.takeIf { it > 0L } ?: matched?.cost ?: 0L
            if (cost > 0L) linePrices[key] = cost
        }
        val chosenSupplier = selected
            .map { it.pemasok.trim() }
            .firstOrNull { it.isNotBlank() && it != "-" }
            ?: selected.firstNotNullOfOrNull { row ->
                itemsById[row.kodeBarang.uppercase()]?.supplier?.takeIf { it.isNotBlank() && it != "-" }
            }
            ?: suppliers.value.firstOrNull()?.name.orEmpty()
        val session = ActivePurchaseDraftSession(
            receiveImmediately = false,
            supplier = chosenSupplier,
            warehouse = MasterLookupStore.current.defaultWarehouseName(),
            paymentMethod = "Tunai",
            notes = "Draf PO dari Saran Kritis Restok Inventori",
            draftLines = draftLines,
            lineUnits = lineUnits,
            linePrices = linePrices
        )
        autoSavePurchaseDraft(session, emptyMap())
        openPurchaseEditor(
            prefillSupplier = chosenSupplier.ifBlank { null },
            prefillItems = draftLines,
            defaultReceiveImmediately = false,
            initialDraftSession = session
        )
        showToast("Draf PO (${draftLines.size} barang) siap ditinjau.")
    }

    fun openPurchaseDraftFromInventoryItems(
        selectedItems: List<MasterItemEntity>,
        targetSupplier: String?
    ) {
        if (selectedItems.isEmpty()) {
            showToast("Pilih minimal 1 barang terlebih dahulu.", isWarning = true)
            return
        }
        val draftLines = linkedMapOf<String, Int>()
        val lineUnits = linkedMapOf<String, String>()
        val linePrices = linkedMapOf<String, Long>()
        selectedItems.forEach { item ->
            val key = item.name.ifBlank { item.id }
            draftLines[key] = item.reorderQty.takeIf { it > 0 }?.coerceAtMost(500) ?: 1
            if (item.unit.isNotBlank()) lineUnits[key] = item.unit
            if (item.cost > 0L) linePrices[key] = item.cost
        }
        val chosenSupplier = targetSupplier?.trim()?.takeIf { it.isNotBlank() && it != "-" }
            ?: selectedItems.map { it.supplier.trim() }.firstOrNull { it.isNotBlank() && it != "-" }
            ?: suppliers.value.firstOrNull()?.name.orEmpty()
        val session = ActivePurchaseDraftSession(
            receiveImmediately = false,
            supplier = chosenSupplier,
            warehouse = MasterLookupStore.current.defaultWarehouseName(),
            paymentMethod = "Tunai",
            notes = "Draf PO dari pilihan Stok Gudang",
            draftLines = draftLines,
            lineUnits = lineUnits,
            linePrices = linePrices
        )
        autoSavePurchaseDraft(session, emptyMap())
        openPurchaseEditor(
            prefillSupplier = chosenSupplier.ifBlank { null },
            prefillItems = draftLines,
            defaultReceiveImmediately = false,
            initialDraftSession = session
        )
        showToast("Draf PO (${draftLines.size} barang) siap ditinjau.")
    }

    fun openSettingsOnLoyaltyTab() {
        _uiState.update { it.copy(destination = AppDestination.PROMO_VOUCHER) }
    }

    fun openSettingsOnSystemTab() {
        _uiState.update { it.copy(settingsInitialTab = 2, destination = AppDestination.SETTINGS) }
    }

    fun resetSettingsInitialTab() {
        if (_uiState.value.settingsInitialTab != 0) {
            _uiState.update { it.copy(settingsInitialTab = 0) }
        }
    }

    fun payReceivableInstallment(
        sale: SaleEntity,
        amount: Long,
        method: String,
        notes: String,
        potongan: Long = 0L,
        denda: Long = 0L,
        setoranKe: Int = 1,
        dateIso: String = FilterDateUtils.REFERENCE_TODAY_ISO,
        kodeBank: String? = null,
        noRef: String? = null,
        maxAllowedAmount: Long? = null
    ) {
        val scheduleRows = _uiState.value.saleInstallmentSchedules[sale.id].orEmpty()
        val matchedRow = scheduleRows.firstOrNull { it.setoranKe == setoranKe }
        val resolvedMax = maxAllowedAmount
            ?: matchedRow?.effectiveRemaining?.takeIf { it > 0L }
            ?: _uiState.value.saleCreditSummaries[sale.id]?.sisaPiutang?.takeIf { it > 0L }
            ?: sale.remainingBalance
        val validationError = com.example.data.api.ReceivablePaymentRules.validateSingleTermin(
            amount = amount,
            potongan = potongan,
            maxAllowed = resolvedMax,
            label = if (matchedRow != null) "Termin #$setoranKe" else "nota ${sale.id}"
        )
        if (validationError != null) {
            showToast(validationError, isWarning = true)
            return
        }
        val payId = "PIU-${Random.nextInt(1000, 9999)}"
        viewModelScope.launch {
            val outcome = repository.recordReceivableInstallmentWithResponse(
                sale = sale,
                amount = amount,
                method = method,
                notes = notes,
                paymentId = payId,
                dateIso = dateIso.ifBlank { FilterDateUtils.REFERENCE_TODAY_ISO },
                potongan = potongan,
                denda = denda,
                setoranKe = setoranKe,
                kodeBank = kodeBank,
                noRef = noRef,
                maxAllowedAmount = resolvedMax
            )
            val res = outcome.mutation
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            closeSheet()
            val resp = outcome.response
            val successMsg = when {
                resp != null && resp.lunas ->
                    "Piutang ${sale.id} LUNAS (Cicilan #${resp.setoranKe} • ${FormatUtils.formatRupiah(amount)})."
                resp != null && resp.terminLunas ->
                    "Cicilan #${resp.setoranKe} ${sale.id} lunas. Sisa piutang ${FormatUtils.formatRupiah(resp.sisaPiutang)}."
                resp != null ->
                    "Cicilan #${resp.setoranKe} dibayar sebagian. Sisa termin ${FormatUtils.formatRupiah(resp.sisaTermin)}."
                else ->
                    "Cicilan #$setoranKe piutang ${sale.id} sebesar ${FormatUtils.formatRupiah(amount)} dicatat."
            }
            notifyMutation(res, successMsg)
            salesDirty = true
            if (res.syncedRemote) {
                val detail = repository.refreshSaleDetailFull(sale)
                if (detail != null) {
                    _uiState.update { state ->
                        state.copy(
                            saleCreditSummaries = if (detail.creditSummary != null) {
                                state.saleCreditSummaries + (sale.id to detail.creditSummary)
                            } else state.saleCreditSummaries,
                            saleInstallmentSchedules = if (detail.scheduleRows.isNotEmpty()) {
                                state.saleInstallmentSchedules + (sale.id to detail.scheduleRows)
                            } else state.saleInstallmentSchedules
                        )
                    }
                }
                refreshSalesData(showLoading = false, isBackgroundRefresh = true)
                invalidateHomeCacheAndRefresh()
            }
        }
    }

    fun payAllReceivableTermins(
        sale: SaleEntity,
        unpaidRows: List<com.example.data.api.InstallmentScheduleRow>,
        method: String,
        notes: String,
        potongan: Long = 0L,
        denda: Long = 0L,
        dateIso: String = FilterDateUtils.REFERENCE_TODAY_ISO,
        kodeBank: String? = null,
        noRef: String? = null
    ) {
        val validationError = com.example.data.api.ReceivablePaymentRules.validateAllTermins(
            unpaidRows = unpaidRows,
            potongan = potongan
        )
        if (validationError != null) {
            showToast(validationError, isWarning = true)
            return
        }
        val batchId = "BPIU-${Random.nextInt(1000, 9999)}"
        viewModelScope.launch {
            val res = repository.batchPayReceivableTermins(
                sale = sale,
                unpaidRows = unpaidRows,
                method = method,
                notes = notes,
                batchId = batchId,
                dateIso = dateIso.ifBlank { FilterDateUtils.REFERENCE_TODAY_ISO },
                potongan = potongan,
                denda = denda,
                kodeBank = kodeBank,
                noRef = noRef
            )
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            closeSheet()
            notifyMutation(res, "Seluruh ${unpaidRows.size} termin piutang ${sale.id} dilunasi.")
            salesDirty = true
            if (res.syncedRemote) {
                val detail = repository.refreshSaleDetailFull(sale)
                if (detail != null) {
                    _uiState.update { state ->
                        state.copy(
                            saleCreditSummaries = if (detail.creditSummary != null) {
                                state.saleCreditSummaries + (sale.id to detail.creditSummary)
                            } else state.saleCreditSummaries,
                            saleInstallmentSchedules = if (detail.scheduleRows.isNotEmpty()) {
                                state.saleInstallmentSchedules + (sale.id to detail.scheduleRows)
                            } else state.saleInstallmentSchedules
                        )
                    }
                }
                refreshSalesData(showLoading = false, isBackgroundRefresh = true)
                invalidateHomeCacheAndRefresh()
            }
        }
    }

    fun payPayableInstallment(
        po: PurchaseOrderEntity,
        amount: Long,
        method: String,
        notes: String,
        potongan: Long = 0L,
        denda: Long = 0L
    ) {
        if (amount <= 0L && potongan <= 0L) {
            showToast("Nominal pembayaran harus lebih dari Rp 0.", isWarning = true)
            return
        }
        val payId = "HUT-${Random.nextInt(1000, 9999)}"
        viewModelScope.launch {
            val res = repository.recordPayableInstallment(
                po = po,
                amount = amount,
                method = method,
                notes = notes,
                paymentId = payId,
                dateIso = FilterDateUtils.REFERENCE_TODAY_ISO,
                potongan = potongan,
                denda = denda
            )
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            closeSheet()
            notifyMutation(res, "Cicilan hutang ${po.poNumber} sebesar ${FormatUtils.formatRupiah(amount)} dicatat.")
            purchasingDirty = true
            if (res.syncedRemote) {
                refreshPurchasingData(showLoading = false, isBackgroundRefresh = true)
                invalidateHomeCacheAndRefresh()
            }
        }
    }

    fun settleSupplierInvoices(allocations: Map<PurchaseOrderEntity, Long>, method: String, notes: String) {
        val valid = allocations.filterValues { it > 0L }
        if (valid.isEmpty()) {
            showToast("Pilih minimal 1 faktur untuk dilunasi.", isWarning = true)
            return
        }
        val prefix = "HUT-M${Random.nextInt(100, 999)}"
        viewModelScope.launch {
            val (count, res) = repository.recordMultiInvoiceSupplierSettlement(
                allocations = valid,
                method = method,
                notes = notes,
                dateIso = FilterDateUtils.REFERENCE_TODAY_ISO,
                idPrefix = prefix
            )
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            closeSheet()
            notifyMutation(res, "Pelunasan $count faktur pemasok berhasil dicatat.")
            purchasingDirty = true
            if (res.syncedRemote) {
                refreshPurchasingData(showLoading = false, isBackgroundRefresh = true)
                invalidateHomeCacheAndRefresh()
            }
        }
    }

    fun submitSaleReturn(
        sale: SaleEntity,
        returnedQtys: Map<String, Int>,
        totalReturn: Long,
        reason: String,
        metodeRefund: String? = null,
        tglRetur: String? = null
    ) {
        val validItems = returnedQtys.filterValues { it > 0 }
        if (validItems.isEmpty()) {
            showToast("Pilih minimal 1 barang untuk diretur.", isWarning = true)
            return
        }
        val retId = "RJ-20261220-${Random.nextInt(10, 99)}"
        val summary = validItems.entries.joinToString("||") { "${it.value}x ${it.key}" }
        val cleanReason = reason.ifBlank { "Retur pelanggan" }
        val displayReason = if (!metodeRefund.isNullOrBlank()) "[$metodeRefund] $cleanReason" else cleanReason
        val entity = TransactionReturnEntity(
            id = retId,
            returnType = "SALE",
            refNumber = sale.id,
            partyName = sale.customer,
            dateIso = tglRetur?.takeIf { it.isNotBlank() } ?: FilterDateUtils.REFERENCE_TODAY_ISO,
            reason = displayReason,
            itemsSummary = summary,
            total = totalReturn.coerceAtLeast(0L),
            status = "Selesai"
        )
        viewModelScope.launch {
            val res = repository.recordTransactionReturn(
                ret = entity,
                returnedQtyByItemName = validItems,
                catalogItems = items.value,
                metodeSettlement = metodeRefund,
                tglRetur = tglRetur
            )
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            closeSheet()
            notifyMutation(res, "Retur penjualan dicatat & stok diperbarui.")
            salesDirty = true
            if (res.syncedRemote) {
                refreshSalesData(showLoading = false, isBackgroundRefresh = true)
                invalidateHomeCacheAndRefresh()
            }
        }
    }

    fun submitPurchaseReturn(
        po: PurchaseOrderEntity,
        returnedQtys: Map<String, Int>,
        totalReturn: Long,
        reason: String,
        metodePenyelesaian: String? = null,
        tglRetur: String? = null
    ) {
        val validItems = returnedQtys.filterValues { it > 0 }
        if (validItems.isEmpty()) {
            showToast("Pilih minimal 1 barang untuk diretur ke pemasok.", isWarning = true)
            return
        }
        val retId = "RB-20261220-${Random.nextInt(10, 99)}"
        val summary = validItems.entries.joinToString("||") { "${it.value}x ${it.key}" }
        val cleanReason = reason.ifBlank { "Retur barang ke pemasok" }
        val displayReason = if (!metodePenyelesaian.isNullOrBlank()) "[$metodePenyelesaian] $cleanReason" else cleanReason
        val entity = TransactionReturnEntity(
            id = retId,
            returnType = "PURCHASE",
            refNumber = po.poNumber,
            partyName = po.supplier,
            dateIso = tglRetur?.takeIf { it.isNotBlank() } ?: FilterDateUtils.REFERENCE_TODAY_ISO,
            reason = displayReason,
            itemsSummary = summary,
            total = totalReturn.coerceAtLeast(0L),
            status = "Diterima Pemasok"
        )
        viewModelScope.launch {
            val res = repository.recordTransactionReturn(
                ret = entity,
                returnedQtyByItemName = validItems,
                catalogItems = items.value,
                metodeSettlement = metodePenyelesaian,
                tglRetur = tglRetur
            )
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            closeSheet()
            notifyMutation(res, "$retId dicatat & stok disesuaikan.")
            purchasingDirty = true
            if (res.syncedRemote) {
                refreshPurchasingData(showLoading = false, isBackgroundRefresh = true)
                invalidateHomeCacheAndRefresh()
            }
        }
    }

    fun createBilyetGiro(
        giroNumber: String,
        bankName: String,
        supplier: String,
        refPoNumber: String,
        dueDateIso: String,
        amount: Long,
        notes: String
    ) {
        if (giroNumber.isBlank() || amount <= 0L) {
            showToast("Nomor giro dan nominal wajib diisi.", isWarning = true)
            return
        }
        val giro = BilyetGiroEntity(
            giroNumber = giroNumber.trim().uppercase(),
            bankName = bankName.trim(),
            supplier = supplier,
            refPoNumber = refPoNumber,
            issueDateIso = FilterDateUtils.REFERENCE_TODAY_ISO,
            dueDateIso = dueDateIso.ifBlank { FilterDateUtils.plusDaysIso(days = 30) },
            amount = amount,
            status = "Menunggu Cair",
            notes = notes.trim()
        )
        viewModelScope.launch {
            val res = repository.saveBilyetGiro(giro)
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            closeSheet()
            notifyMutation(res, "Bilyet Giro ${giro.giroNumber} berhasil dicatat.")
            if (res.syncedRemote) invalidateHomeCacheAndRefresh()
        }
    }

    fun updateBilyetGiroStatus(giro: BilyetGiroEntity, newStatus: String) {
        viewModelScope.launch {
            val res = repository.saveBilyetGiro(giro.copy(status = newStatus))
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            closeSheet()
            notifyMutation(res, "Status Giro ${giro.giroNumber} diubah menjadi $newStatus.")
            if (res.syncedRemote) invalidateHomeCacheAndRefresh()
        }
    }

    fun updateBilyetGiro(
        noBg: String,
        req: com.example.data.api.UpdateGiroRequest,
        updatedEntity: BilyetGiroEntity,
        onDone: () -> Unit
    ) {
        operational.updateGiro(noBg, req) {
            viewModelScope.launch {
                repository.upsertBilyetGiroLocal(updatedEntity)
                invalidateHomeCacheAndRefresh()
                onDone()
            }
        }
    }

    fun deleteBilyetGiro(giroNumber: String) {
        viewModelScope.launch {
            val res = repository.deleteBilyetGiro(giroNumber)
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            closeSheet()
            notifyMutation(res, "Bilyet Giro $giroNumber dihapus.")
            if (res.syncedRemote) invalidateHomeCacheAndRefresh()
        }
    }

    fun openReferencedSale(refNumber: String) {
        val found = sales.value.firstOrNull { it.id == refNumber }
        if (found != null) {
            openSheet(ActiveSheet.SaleDetail(found))
            return
        }
        val recent = _uiState.value.homeRecentSales.firstOrNull { it.id == refNumber }
        if (recent != null) {
            val fallback = SaleEntity(
                id = recent.id,
                customer = recent.customer,
                cashier = "Kasir",
                method = recent.method,
                status = recent.status,
                dateIso = recent.timeLabel.take(10).ifBlank { FilterDateUtils.REFERENCE_TODAY_ISO },
                dueDateIso = "",
                notes = "",
                total = recent.total,
                paidAmount = if (recent.status.contains("Lunas", true) && !recent.status.contains("Belum", true)) recent.total else 0L,
                discount = 0L,
                tax = 0L,
                itemsSummary = ""
            )
            openSheet(ActiveSheet.SaleDetail(fallback))
        } else {
            showToast("Nota asal $refNumber tidak ditemukan.", isWarning = true)
        }
    }

    fun openReferencedPo(refNumber: String) {
        val found = purchaseOrders.value.firstOrNull { it.poNumber == refNumber }
        if (found != null) {
            openSheet(ActiveSheet.PoDetail(found))
            return
        }
        val recent = _uiState.value.homeRecentPurchases.firstOrNull { it.id == refNumber }
        if (recent != null) {
            val poStatus = when {
                recent.status.contains("Menunggu", true) -> "Menunggu"
                recent.status.contains("Dikirim", true) -> "Dikirim"
                else -> "Diterima"
            }
            val paidAmt = when {
                poStatus != "Diterima" -> 0L
                recent.status.contains("Lunas", true) && !recent.status.contains("Belum", true) -> recent.total
                else -> 0L
            }
            val fallback = PurchaseOrderEntity(
                poNumber = recent.id,
                supplier = recent.supplier,
                warehouse = MasterLookupStore.current.defaultWarehouseName(),
                eta = if (poStatus == "Diterima") "Diterima" else "Menunggu GRN",
                dateIso = recent.timeLabel.take(10).ifBlank { FilterDateUtils.REFERENCE_TODAY_ISO },
                dueDateIso = "",
                paymentMethod = recent.method,
                notes = "",
                total = recent.total,
                paidAmount = paidAmt,
                status = poStatus,
                itemsSummary = ""
            )
            openSheet(ActiveSheet.PoDetail(fallback))
        } else {
            showToast("Dokumen pembelian $refNumber tidak ditemukan.", isWarning = true)
        }
    }

    fun saveStockOpname(updates: Map<String, Int>) {
        viewModelScope.launch {
            val res = repository.applyStockOpname(updates)
            notifyMutation(res, "Penyesuaian stok opname disimpan.")
            if (res.syncedRemote) invalidateHomeCacheAndRefresh()
        }
    }

    fun resetLocalCache() {
        viewModelScope.launch {
            clearAllMasterSelections()
            clearSalesSelection()
            clearPoSelection()
            closeSheet()
            clearHomeCache(clearDisk = true)
            if (apiClient.hasToken()) {
                repository.clearAllLocalTables()
                com.example.data.api.SyncCacheState.clear()
                com.example.data.api.IdempotencyKeys.clearAll()
                _uiState.update {
                    it.copy(
                        homeRefreshingTargetLabel = null,
                        homeDashboard = HomeDashboardSnapshot.empty(it.homePeriod, it.homeCustomFromIso, it.homeCustomToIso),
                        homeReminders = emptyList(),
                        homeRecentSales = emptyList(),
                        homeRecentPurchases = emptyList()
                    )
                }
                showToast("Cache lokal dibersihkan, menyinkronkan ulang dari server...")
                triggerSync(silent = false, forceRefresh = true)
            } else {
                repository.resetToSeed()
                showToast("Cache lokal berhasil direset.")
            }
        }
    }

    // Live Analytics Reports & Server-Side PDFs (fallback ke lokal bila offline)
    suspend fun fetchServerReportSnapshot(filter: ReportFilterState): ReportSnapshot? =
        repository.fetchServerReport(filter)

    suspend fun fetchServerProductAudit(item: MasterItemEntity, filter: ReportFilterState): ProductAuditDetail? =
        repository.fetchServerProductAudit(item, filter)

    suspend fun fetchServerReportPdf(context: Context, filter: ReportFilterState): GeneratedPdfInfo? =
        repository.downloadServerReportPdf(context, filter)

    suspend fun fetchServerSaleReceiptPdf(context: Context, notrans: String): File? =
        repository.downloadSaleReceiptPdf(context, notrans)

    suspend fun fetchServerPurchasePdf(context: Context, notrans: String): File? =
        repository.downloadPurchasePdf(context, notrans)

    // ─── Auth Password, Server Auto-Code, Bulk Pricing Server & Advanced Master ─
    fun changePassword(newPassword: String, onSuccess: () -> Unit) {
        if (newPassword.length < 4) {
            showToast("Password baru minimal 4 karakter.", isWarning = true)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBulkBusy = true) }
            when (val res = operationalRepo.changeMyPassword(newPassword)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    closeSheet()
                    showToast("Password akun berhasil diperbarui.")
                    onSuccess()
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    handleSessionExpired()
                }
                is ApiResult.HttpError -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast(res.message, isWarning = true)
                }
                is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast(res.message, isWarning = true)
                }
            }
        }
    }

    suspend fun fetchNextItemPlu(divisi: String?, kelompok: String?): PluLookupResult {
        if (divisi.isNullOrBlank() || kelompok.isNullOrBlank()) {
            return PluLookupResult(error = "Pilih Divisi dan Kelompok terlebih dahulu untuk Auto PLU.")
        }
        return when (val res = operationalRepo.fetchNextItemPlu(divisi, kelompok)) {
            is ApiResult.Success -> {
                val code = res.data.trim()
                if (code.isNotBlank()) PluLookupResult(code = code)
                else PluLookupResult(error = "Server mengembalikan PLU kosong. Coba lagi saat online.")
            }
            is ApiResult.Unauthorized -> {
                handleSessionExpired()
                PluLookupResult(error = "Sesi habis. Silakan login kembali untuk mengambil Auto PLU.")
            }
            is ApiResult.HttpError -> PluLookupResult(
                error = "Auto PLU gagal (${res.message}). Pastikan Divisi & Kelompok sinkron online."
            )
            is ApiResult.NetworkError -> PluLookupResult(
                error = "Auto PLU memerlukan koneksi online ke server agar nomor urut aman."
            )
        }
    }

    fun createBundleFromSelection(
        bundleItem: MasterItemEntity,
        components: List<BundleComponentRequest>
    ) {
        if (components.isEmpty()) {
            showToast("Minimal pilih 1 komponen untuk membuat paket.", isWarning = true)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBulkBusy = true) }
            val saveRes = repository.saveItem(bundleItem)
            if (saveRes.rejected) {
                _uiState.update { it.copy(isBulkBusy = false) }
                notifyMutation(saveRes, "")
                return@launch
            }
            val bundleRes = operationalRepo.saveItemBundle(bundleItem.id, components)
            _uiState.update { it.copy(isBulkBusy = false) }
            when (bundleRes) {
                is ApiResult.Success -> {
                    clearAllMasterSelections()
                    closeSheet()
                    showToast("Paket '${bundleItem.name}' (${components.size} komponen) berhasil dibuat.")
                    triggerSync(silent = true)
                }
                is ApiResult.Unauthorized -> handleSessionExpired()
                is ApiResult.HttpError -> {
                    clearAllMasterSelections()
                    closeSheet()
                    showToast("Barang paket dibuat, namun komponen gagal disinkronkan: ${bundleRes.message}", isWarning = true)
                }
                is ApiResult.NetworkError -> {
                    clearAllMasterSelections()
                    closeSheet()
                    showToast("Barang paket tersimpan lokal; komponen memerlukan koneksi server.", isWarning = true)
                }
            }
        }
    }

    fun requestMassPoFromSelection() {
        val selected = items.value.filter { it.id in _uiState.value.selectedItemIds }
        if (selected.isEmpty()) {
            showToast("Pilih minimal 1 barang terlebih dahulu.", isWarning = true)
            return
        }
        val supplierFreq = selected
            .map { it.supplier.trim() }
            .filter { it.isNotBlank() && it != "-" }
            .groupingBy { it }
            .eachCount()
        val distinctSuppliers = supplierFreq.keys.toList()
        if (distinctSuppliers.size > 1) {
            val recommended = supplierFreq.maxByOrNull { it.value }?.key ?: distinctSuppliers.first()
            openSheet(
                ActiveSheet.MassPoSupplierConfirm(
                    items = selected,
                    distinctSuppliers = distinctSuppliers,
                    recommendedSupplier = recommended
                )
            )
        } else {
            val targetSupplier = distinctSuppliers.firstOrNull()
            val prefillLines = selected.associate { item ->
                item.name to item.reorderQty.takeIf { it > 0 }?.coerceAtMost(500)
                    .let { it ?: 1 }
            }
            clearAllMasterSelections()
            openPurchaseEditor(
                prefillSupplier = targetSupplier,
                prefillItems = prefillLines,
                defaultReceiveImmediately = false
            )
        }
    }

    fun confirmMassPoWithSupplier(targetSupplier: String, selectedItems: List<MasterItemEntity>) {
        val prefillLines = selectedItems.associate { item ->
            item.name to (item.reorderQty.takeIf { it > 0 }?.coerceAtMost(500) ?: 1)
        }
        clearAllMasterSelections()
        closeSheet()
        openPurchaseEditor(
            prefillSupplier = targetSupplier.trim(),
            prefillItems = prefillLines,
            defaultReceiveImmediately = false
        )
    }

    // ─── Full-Screen Master Editor & Auto-Save Draft ──────────────────────────

    fun openMasterEditorForItem(
        item: MasterItemEntity?,
        draftPrefill: MasterDraftPayload? = null
    ) {
        val origin = _uiState.value.destination.takeIf { it != AppDestination.MASTER_EDITOR } ?: AppDestination.MASTER
        _uiState.update {
            it.copy(
                activeSheet = null,
                activeFilterDrawer = null,
                masterTab = MasterTab.ITEMS,
                destination = AppDestination.MASTER_EDITOR,
                activeMasterEditor = MasterEditorSession(
                    kind = MasterDraftKind.ITEM,
                    item = item,
                    draftPrefill = draftPrefill,
                    originDestination = origin
                )
            )
        }
    }

    fun openMasterEditorForCustomer(
        customer: CustomerEntity?,
        draftPrefill: MasterDraftPayload? = null
    ) {
        val origin = _uiState.value.destination.takeIf { it != AppDestination.MASTER_EDITOR } ?: AppDestination.MASTER
        _uiState.update {
            it.copy(
                activeSheet = null,
                activeFilterDrawer = null,
                masterTab = MasterTab.CUSTOMERS,
                destination = AppDestination.MASTER_EDITOR,
                activeMasterEditor = MasterEditorSession(
                    kind = MasterDraftKind.CUSTOMER,
                    customer = customer,
                    draftPrefill = draftPrefill,
                    originDestination = origin
                )
            )
        }
    }

    fun openMasterEditorForSupplier(
        supplier: SupplierEntity?,
        draftPrefill: MasterDraftPayload? = null
    ) {
        val origin = _uiState.value.destination.takeIf { it != AppDestination.MASTER_EDITOR } ?: AppDestination.MASTER
        _uiState.update {
            it.copy(
                activeSheet = null,
                activeFilterDrawer = null,
                masterTab = MasterTab.SUPPLIERS,
                destination = AppDestination.MASTER_EDITOR,
                activeMasterEditor = MasterEditorSession(
                    kind = MasterDraftKind.SUPPLIER,
                    supplier = supplier,
                    draftPrefill = draftPrefill,
                    originDestination = origin
                )
            )
        }
    }

    fun openMasterEditorForEmployee(
        employee: EmployeeEntity?,
        draftPrefill: MasterDraftPayload? = null
    ) {
        val origin = _uiState.value.destination.takeIf { it != AppDestination.MASTER_EDITOR } ?: AppDestination.MASTER
        _uiState.update {
            it.copy(
                activeSheet = null,
                activeFilterDrawer = null,
                masterTab = MasterTab.EMPLOYEES,
                destination = AppDestination.MASTER_EDITOR,
                activeMasterEditor = MasterEditorSession(
                    kind = MasterDraftKind.EMPLOYEE,
                    employee = employee,
                    draftPrefill = draftPrefill,
                    originDestination = origin
                )
            )
        }
    }

    fun resumeMasterDraft() {
        val payload = LocalDraftCodec.decodeMasterDraft(preferences.value.masterDraftJson) ?: return
        when (payload.kind) {
            MasterDraftKind.ITEM -> {
                val existing = payload.editingId?.let { id -> items.value.firstOrNull { it.id == id } }
                openMasterEditorForItem(existing, draftPrefill = payload)
            }
            MasterDraftKind.CUSTOMER -> {
                val existing = payload.editingId?.let { id -> customers.value.firstOrNull { it.id == id } }
                openMasterEditorForCustomer(existing, draftPrefill = payload)
            }
            MasterDraftKind.SUPPLIER -> {
                val existing = payload.editingId?.let { id -> suppliers.value.firstOrNull { it.id == id } }
                openMasterEditorForSupplier(existing, draftPrefill = payload)
            }
            MasterDraftKind.EMPLOYEE -> {
                val existing = payload.editingId?.let { id -> employees.value.firstOrNull { it.id == id } }
                openMasterEditorForEmployee(existing, draftPrefill = payload)
            }
        }
    }

    fun autoSaveMasterDraft(payload: MasterDraftPayload) {
        viewModelScope.launch {
            prefsStore.saveMasterDraftJson(LocalDraftCodec.encodeMasterDraft(payload))
        }
    }

    fun clearMasterDraft() {
        viewModelScope.launch {
            prefsStore.saveMasterDraftJson("")
        }
    }

    fun closeMasterEditor(saveDraft: Boolean, draftPayload: MasterDraftPayload? = null) {
        val origin = _uiState.value.activeMasterEditor?.originDestination ?: AppDestination.MASTER
        viewModelScope.launch {
            if (saveDraft && draftPayload != null) {
                prefsStore.saveMasterDraftJson(LocalDraftCodec.encodeMasterDraft(draftPayload))
                showToast("Draf ${draftPayload.kind.label} disimpan lokal.")
            } else if (!saveDraft) {
                prefsStore.saveMasterDraftJson("")
            }
        }
        _uiState.update {
            it.copy(
                activeSheet = null,
                activeMasterEditor = null,
                destination = origin
            )
        }
    }

    // ─── Full-Screen Purchase / PO Editor & Auto-Save Draft ──────────────────

    fun openPurchaseEditor(
        prefillSupplier: String? = null,
        prefillItems: Map<String, Int> = emptyMap(),
        defaultReceiveImmediately: Boolean = true,
        initialDraftSession: ActivePurchaseDraftSession? = null,
        initialLineNotes: Map<String, String> = emptyMap()
    ) {
        val session = initialDraftSession ?: ActivePurchaseDraftSession(
            receiveImmediately = defaultReceiveImmediately,
            supplier = prefillSupplier.orEmpty(),
            draftLines = prefillItems
        )
        val origin = _uiState.value.destination.takeIf {
            it != AppDestination.PURCHASE_EDITOR && it != AppDestination.MASTER_EDITOR && it != AppDestination.GOODS_RECEIPT_EDITOR
        } ?: if (session.receiveImmediately) AppDestination.PURCHASING else AppDestination.INVENTORY
        _uiState.update {
            it.copy(
                activeSheet = null,
                activeFilterDrawer = null,
                purchasingTab = if (origin == AppDestination.PURCHASING) PurchasingTab.RECEIPTS_PO else it.purchasingTab,
                purchaseDraftSession = session,
                purchaseEditorLineNotes = initialLineNotes,
                purchaseEditorOriginDestination = origin,
                purchaseEditorSessionKey = System.currentTimeMillis(),
                isPickingItemsForPurchaseDraft = false,
                destination = AppDestination.PURCHASE_EDITOR
            )
        }
    }

    fun resumePurchaseDraft() {
        val decoded = LocalDraftCodec.decodePurchaseDraft(preferences.value.purchaseDraftJson) ?: return
        val (session, lineNotes) = decoded
        openPurchaseEditor(
            prefillSupplier = session.supplier.ifBlank { null },
            prefillItems = session.draftLines,
            defaultReceiveImmediately = session.receiveImmediately,
            initialDraftSession = session,
            initialLineNotes = lineNotes
        )
    }

    fun autoSavePurchaseDraft(
        session: ActivePurchaseDraftSession,
        lineNotes: Map<String, String>
    ) {
        _uiState.update {
            it.copy(
                purchaseDraftSession = session,
                purchaseEditorLineNotes = lineNotes
            )
        }
        viewModelScope.launch {
            prefsStore.savePurchaseDraftJson(LocalDraftCodec.encodePurchaseDraft(session, lineNotes))
        }
    }

    fun clearPurchaseDraft() {
        viewModelScope.launch {
            prefsStore.savePurchaseDraftJson("")
        }
        clearPurchaseDraftSession()
    }

    fun closePurchaseEditor(
        saveDraft: Boolean,
        session: ActivePurchaseDraftSession? = null,
        lineNotes: Map<String, String> = emptyMap()
    ) {
        val origin = _uiState.value.purchaseEditorOriginDestination
        viewModelScope.launch {
            if (saveDraft && session != null) {
                prefsStore.savePurchaseDraftJson(LocalDraftCodec.encodePurchaseDraft(session, lineNotes))
                showToast("Draf pembelian disimpan lokal.")
            } else if (!saveDraft) {
                prefsStore.savePurchaseDraftJson("")
            }
        }
        _uiState.update {
            it.copy(
                activeSheet = null,
                isPickingItemsForPurchaseDraft = false,
                purchaseDraftSession = if (saveDraft) session else null,
                purchaseEditorLineNotes = if (saveDraft) lineNotes else emptyMap(),
                destination = origin
            )
        }
    }

    fun clearStockOpnameDraft() {
        viewModelScope.launch {
            prefsStore.saveStockOpnameDraftJson("")
        }
    }

    fun startPickingItemsFromMasterForPurchaseDraft(
        session: ActivePurchaseDraftSession,
        lineNotes: Map<String, String> = _uiState.value.purchaseEditorLineNotes
    ) {
        viewModelScope.launch {
            prefsStore.savePurchaseDraftJson(LocalDraftCodec.encodePurchaseDraft(session, lineNotes))
        }
        _uiState.update {
            it.copy(
                purchaseDraftSession = session,
                purchaseEditorLineNotes = lineNotes,
                isPickingItemsForPurchaseDraft = true,
                activeSheet = null,
                activeFilterDrawer = null,
                destination = AppDestination.MASTER,
                masterTab = MasterTab.ITEMS,
                selectedItemIds = emptySet()
            )
        }
        showToast("Centang produk di Master lalu ketuk 'Ke Draft Beli'.")
    }

    fun applyPickedMasterItemsToPurchaseDraft() {
        val state = _uiState.value
        val pickedIds = state.selectedItemIds
        val savedSession = state.purchaseDraftSession ?: ActivePurchaseDraftSession(receiveImmediately = true)
        if (pickedIds.isEmpty()) {
            showToast("Centang minimal 1 produk terlebih dahulu.", isWarning = true)
            return
        }
        val selected = items.value.filter { it.id in pickedIds }
        val mergedLines = LinkedHashMap(savedSession.draftLines)
        var addedCount = 0
        selected.forEach { item ->
            val defaultQty = com.example.data.StockPolicy.defaultPurchaseQty(item)
            if (item.name !in mergedLines) {
                mergedLines[item.name] = defaultQty
                addedCount++
            } else {
                mergedLines[item.name] = (mergedLines[item.name] ?: 0).coerceAtLeast(defaultQty)
            }
        }
        val updatedSession = savedSession.copy(draftLines = mergedLines)
        val notes = state.purchaseEditorLineNotes
        viewModelScope.launch {
            prefsStore.savePurchaseDraftJson(LocalDraftCodec.encodePurchaseDraft(updatedSession, notes))
        }
        _uiState.update {
            it.copy(
                purchaseDraftSession = updatedSession,
                purchaseEditorSessionKey = System.currentTimeMillis(),
                isPickingItemsForPurchaseDraft = false,
                selectedItemIds = emptySet(),
                activeSheet = null,
                destination = AppDestination.PURCHASE_EDITOR,
                purchasingTab = PurchasingTab.RECEIPTS_PO
            )
        }
        val msg = if (addedCount > 0) "$addedCount produk baru ditambahkan ke draft." else "${selected.size} produk diperbarui di draft."
        showToast(msg)
    }

    fun cancelPickingItemsForPurchaseDraft() {
        val savedSession = _uiState.value.purchaseDraftSession
        _uiState.update {
            it.copy(
                isPickingItemsForPurchaseDraft = false,
                selectedItemIds = emptySet(),
                activeSheet = null,
                destination = if (savedSession != null) AppDestination.PURCHASE_EDITOR else AppDestination.PURCHASING,
                purchasingTab = PurchasingTab.RECEIPTS_PO
            )
        }
    }

    fun clearPurchaseDraftSession() {
        _uiState.update {
            it.copy(
                purchaseDraftSession = null,
                purchaseEditorLineNotes = emptyMap(),
                isPickingItemsForPurchaseDraft = false
            )
        }
    }

    suspend fun fetchNextPartnerCode(entity: String, prefix: String, existingIds: List<String>): String {
        return when (val res = operationalRepo.fetchNextPartnerCode(entity)) {
            is ApiResult.Success -> res.data
            is ApiResult.Unauthorized -> {
                handleSessionExpired()
                nextCode(prefix, existingIds)
            }
            else -> nextCode(prefix, existingIds)
        }
    }

    suspend fun previewBulkPricingServer(
        codes: List<String>,
        mode: String,
        value: Double,
        roundingStep: Int
    ): List<BulkPricingPreviewRow>? {
        if (codes.isEmpty()) return emptyList()
        return when (val res = operationalRepo.previewBulkItemPricing(codes, mode, value, roundingStep)) {
            is ApiResult.Success -> res.data
            is ApiResult.Unauthorized -> {
                handleSessionExpired()
                null
            }
            else -> null
        }
    }

    fun applyBulkPricingWithServer(
        codes: List<String>,
        mode: String,
        value: Double,
        roundingStep: Int,
        fallbackUpdates: Map<String, Long>
    ) {
        if (codes.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBulkBusy = true) }
            when (val res = operationalRepo.applyBulkItemPricingServer(codes, mode, value, roundingStep)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    clearAllMasterSelections()
                    closeSheet()
                    showToast("Harga massal (${codes.size} barang) diterapkan di server.")
                    triggerSync(silent = true)
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    handleSessionExpired()
                }
                is ApiResult.HttpError -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast(res.message, isWarning = true)
                }
                is ApiResult.NetworkError -> {
                    // Fallback simpan lokal bila jaringan sedang offline
                    val localRes = repository.applyBulkPriceUpdates(items.value, fallbackUpdates)
                    _uiState.update { it.copy(isBulkBusy = false) }
                    if (!localRes.rejected) {
                        clearAllMasterSelections()
                        closeSheet()
                        notifyMutation(localRes, "Harga massal diterapkan lokal (${fallbackUpdates.size} barang).")
                    } else {
                        notifyMutation(localRes, "")
                    }
                }
            }
        }
    }

    suspend fun fetchItemAdvancedDetail(kodeBarang: String): ItemAdvancedDetail? {
        return when (val res = operationalRepo.fetchItemAdvancedDetail(kodeBarang)) {
            is ApiResult.Success -> res.data
            is ApiResult.Unauthorized -> {
                handleSessionExpired()
                null
            }
            else -> null
        }
    }

    fun saveItemPricing(kodeBarang: String, pricing: ItemPricingRequest, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBulkBusy = true) }
            when (val res = operationalRepo.saveItemPricing(kodeBarang, pricing)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast("Level harga & harga bertingkat disimpan.")
                    onDone(true)
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    handleSessionExpired()
                    onDone(false)
                }
                is ApiResult.HttpError -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast(res.message, isWarning = true)
                    onDone(false)
                }
                is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast(res.message, isWarning = true)
                    onDone(false)
                }
            }
        }
    }

    fun upsertItemUnit(kodeBarang: String, req: UnitConversionRequest, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBulkBusy = true) }
            when (val res = operationalRepo.upsertItemUnit(kodeBarang, req)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast("Satuan konversi ${req.kodeSatuan} disimpan.")
                    onDone(true)
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    handleSessionExpired()
                    onDone(false)
                }
                is ApiResult.HttpError -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast(res.message, isWarning = true)
                    onDone(false)
                }
                is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast(res.message, isWarning = true)
                    onDone(false)
                }
            }
        }
    }

    fun deleteItemUnit(kodeBarang: String, kodeSatuan: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBulkBusy = true) }
            when (val res = operationalRepo.deleteItemUnit(kodeBarang, kodeSatuan)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast("Satuan konversi $kodeSatuan dihapus.")
                    onDone(true)
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    handleSessionExpired()
                    onDone(false)
                }
                is ApiResult.HttpError -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast(res.message, isWarning = true)
                    onDone(false)
                }
                is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast(res.message, isWarning = true)
                    onDone(false)
                }
            }
        }
    }

    suspend fun fetchReturnDetail(ret: TransactionReturnEntity): com.example.data.api.ReturnDetailData? {
        return when (val res = repository.fetchReturnDetail(ret.returnType, ret.id)) {
            is ApiResult.Success -> res.data
            is ApiResult.Unauthorized -> {
                handleSessionExpired()
                null
            }
            is ApiResult.HttpError, is ApiResult.NetworkError -> null
        }
    }

    fun saveItemBundle(
        kodeBarang: String,
        components: List<BundleComponentRequest>,
        syncHpp: Boolean = false,
        onDone: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBulkBusy = true) }
            when (val res = operationalRepo.saveItemBundle(kodeBarang, components, syncHpp = syncHpp)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    val msg = if (syncHpp) {
                        "Komponen (${components.size} item) disimpan & HPP paket diperbarui."
                    } else {
                        "Komponen paket (${components.size} item) disimpan."
                    }
                    showToast(msg)
                    triggerSync(silent = true)
                    onDone(true)
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    handleSessionExpired()
                    onDone(false)
                }
                is ApiResult.HttpError -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast(res.message, isWarning = true)
                    onDone(false)
                }
                is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast(res.message, isWarning = true)
                    onDone(false)
                }
            }
        }
    }

    suspend fun fetchEntityImageBytes(entity: String, kode: String): ByteArray? =
        operationalRepo.fetchEntityImageBytes(entity, kode)

    fun uploadEntityImage(
        context: Context,
        entity: String,
        kode: String,
        uri: Uri,
        onDone: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBulkBusy = true) }
            when (val res = operationalRepo.uploadEntityImage(context, entity, kode, uri)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast("Foto berhasil diunggah ke server.")
                    onDone(true)
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    handleSessionExpired()
                    onDone(false)
                }
                is ApiResult.HttpError -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast(res.message, isWarning = true)
                    onDone(false)
                }
                is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast(res.message, isWarning = true)
                    onDone(false)
                }
            }
        }
    }

    fun deleteEntityImage(entity: String, kode: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBulkBusy = true) }
            when (val res = operationalRepo.deleteEntityImage(entity, kode)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast("Foto dihapus dari server.")
                    onDone(true)
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    handleSessionExpired()
                    onDone(false)
                }
                is ApiResult.HttpError -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast(res.message, isWarning = true)
                    onDone(false)
                }
                is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast(res.message, isWarning = true)
                    onDone(false)
                }
            }
        }
    }

    suspend fun fetchLowStockSuggestions(supplierName: String?): List<LowStockSuggestionRow> {
        return when (val res = operationalRepo.fetchLowStockSuggestions(supplierCodeOrName = supplierName)) {
            is ApiResult.Success -> res.data
            is ApiResult.Unauthorized -> {
                handleSessionExpired()
                emptyList()
            }
            else -> emptyList()
        }
    }

    suspend fun fetchPayablesBySupplier(supplierName: String): List<SupplierOpenPayableRow>? {
        return when (val res = operationalRepo.fetchPayablesBySupplier(supplierName)) {
            is ApiResult.Success -> res.data
            is ApiResult.Unauthorized -> {
                handleSessionExpired()
                null
            }
            else -> null
        }
    }

    fun receivePoWithDetail(poNumber: String, detail: ReceiveOrderRequest) {
        val target = purchaseOrders.value.firstOrNull { it.poNumber == poNumber } ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBulkBusy = true) }
            val (count, res) = repository.receivePurchaseOrders(
                targets = listOf(target),
                catalogItems = items.value,
                kodeGudang = detail.kodeGudang,
                receiveDetail = detail
            )
            _uiState.update { it.copy(isBulkBusy = false) }
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            closeSheet()
            if (count > 0) {
                notifyMutation(res, "$poNumber diterima (GRN detail) & stok diperbarui.")
                purchasingDirty = true
                if (res.syncedRemote) {
                    refreshPurchasingData(showLoading = false, isBackgroundRefresh = true)
                    invalidateHomeCacheAndRefresh()
                    triggerSync(silent = true)
                }
            }
        }
    }

    // ─── Goods Receipt Editor & AI Receipt Scanner (delegated to MainViewModelReceiptAiDelegate.kt) ───
    fun openPoGoodsReceipt(po: PurchaseOrderEntity) = openPoGoodsReceiptImpl(po)
    fun openDirectReceiptAiDrawer() = openDirectReceiptAiDrawerImpl()
    fun openDirectManualPurchase(
        selectedItems: List<Pair<MasterItemEntity, Int>>,
        initialSupplierName: String = "",
        priceOverrides: Map<String, Long> = emptyMap(),
        originOverride: AppDestination? = null
    ) = openDirectManualPurchaseImpl(selectedItems, initialSupplierName, priceOverrides, originOverride)
    fun openDirectPurchaseCatalogPicker() = openMainCatalogForPurchaseCartImpl()
    fun openDirectManualFormEntry() = openDirectManualFormEntryImpl()
    fun openCatalogPickerFromDraft() = openCatalogPickerFromDraftImpl()
    fun addSingleItemToPurchaseCart(item: MasterItemEntity) = addSingleItemToPurchaseCartImpl(item)
    fun returnFromMainCatalogToPurchaseCart() = returnFromMainCatalogToPurchaseCartImpl()
    fun openAddSupplierForPurchaseCart() {
        _uiState.update {
            it.copy(
                assignNewSupplierToActiveCart = true,
                activeSheet = ActiveSheet.SupplierEditor(null)
            )
        }
    }
    fun applyCatalogSelectionToDraft(
        selectedItems: List<Pair<MasterItemEntity, Int>>,
        preferredSupplier: String = ""
    ) = applyCatalogSelectionToDraftImpl(selectedItems, preferredSupplier)
    fun backFromDirectPurchasePicker() = backFromDirectPurchasePickerImpl()
    fun proceedAiDraftToUnifiedForm(draft: GoodsReceiptDraft) = proceedAiDraftToUnifiedFormImpl(draft)
    fun reopenAiCaptureForActiveDraft() = reopenAiCaptureForActiveDraftImpl()
    fun confirmReplaceCart(saveCurrentDraft: Boolean) = confirmReplaceCartImpl(saveCurrentDraft)
    fun dismissReplaceCart() = dismissReplaceCartImpl()
    fun resumeGoodsReceiptDraft() = resumeGoodsReceiptDraftImpl()
    fun clearGoodsReceiptDraft() = clearGoodsReceiptDraftImpl()
    fun closeGoodsReceiptEditor(saveDraft: Boolean) = closeGoodsReceiptEditorImpl(saveDraft)
    fun updateActiveGoodsReceiptDraft(draft: GoodsReceiptDraft) = updateActiveGoodsReceiptDraftImpl(draft)
    fun dismissAiScanBanner() = dismissAiScanBannerImpl()
    fun scanReceiptPhotoForDraft(context: Context, uri: Uri, currentDraft: GoodsReceiptDraft) =
        scanReceiptPagesForDraft(context, listOf(uri), currentDraft)
    fun scanReceiptPagesForDraft(context: Context, uris: List<Uri>, currentDraft: GoodsReceiptDraft) =
        scanReceiptPagesForDraftImpl(context, uris, currentDraft)
    fun appendReceiptPageToDraft(context: Context, uri: Uri, currentDraft: GoodsReceiptDraft) =
        appendReceiptPageToDraftImpl(context, uri, currentDraft)
    fun retryReceiptPageForDraft(context: Context, pageIndex: Int, currentDraft: GoodsReceiptDraft) =
        retryReceiptPageForDraftImpl(context, pageIndex, currentDraft)
    fun submitGoodsReceiptDraft(draft: GoodsReceiptDraft) = submitGoodsReceiptDraftImpl(draft)
    fun dismissCommittedReceipt() = dismissCommittedReceiptImpl()
    fun startNewPurchaseAfterReceipt() = startNewPurchaseAfterReceiptImpl()


    fun settleServerPayables(
        supplierName: String,
        batchItems: List<BatchPayItem>,
        method: String,
        notes: String
    ) {
        val valid = batchItems.filter { it.jmlBayar > 0.0 }
        if (valid.isEmpty()) {
            showToast("Pilih minimal 1 tagihan hutang untuk dilunasi.", isWarning = true)
            return
        }
        val prefix = "HUT-S${Random.nextInt(100, 999)}"
        viewModelScope.launch {
            _uiState.update { it.copy(isBulkBusy = true) }
            val (count, res) = repository.recordServerBatchPayPayables(
                supplierName = supplierName,
                batchItems = valid,
                method = method,
                notes = notes,
                dateIso = FilterDateUtils.REFERENCE_TODAY_ISO,
                idPrefix = prefix
            )
            _uiState.update { it.copy(isBulkBusy = false) }
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            closeSheet()
            notifyMutation(res, "Pelunasan $count tagihan hutang $supplierName berhasil dicatat.")
            purchasingDirty = true
            if (res.syncedRemote) {
                refreshPurchasingData(showLoading = false, isBackgroundRefresh = true)
                invalidateHomeCacheAndRefresh()
                triggerSync(silent = true)
            }
        }
    }

    // ─── Master Barang Barcode Scan -> View Produk ────────────────────────────
    fun scanMasterItemBarcode(code: String) {
        val clean = code.trim()
        if (clean.isBlank()) return
        val localMatch = items.value.firstOrNull {
            it.sku.equals(clean, ignoreCase = true) ||
                it.id.equals(clean, ignoreCase = true) ||
                it.name.equals(clean, ignoreCase = true)
        }
        if (localMatch != null) {
            if (_uiState.value.isPickingItemsForPurchaseCart) {
                addSingleItemToPurchaseCart(localMatch)
            } else {
                openSheet(ActiveSheet.ItemDetail(localMatch))
            }
            return
        }
        viewModelScope.launch {
            val serverItem = when (val res = operationalRepo.scanItemByCode(clean)) {
                is ApiResult.Success -> {
                    val scannedCode = res.data.kodeBarang
                    items.value.firstOrNull {
                        it.id.equals(scannedCode, ignoreCase = true) ||
                            it.sku.equals(res.data.barcode, ignoreCase = true)
                    } ?: MasterItemEntity(
                        id = scannedCode,
                        sku = res.data.barcode.ifBlank { scannedCode },
                        name = res.data.namaBarang,
                        unit = res.data.satuan,
                        category = "",
                        rack = res.data.rak,
                        price = res.data.hargaJual,
                        cost = 0L,
                        stock = res.data.stokSistem
                    )
                }
                else -> null
            }
            if (serverItem != null) {
                if (_uiState.value.isPickingItemsForPurchaseCart) {
                    addSingleItemToPurchaseCart(serverItem)
                } else {
                    openSheet(ActiveSheet.ItemDetail(serverItem))
                }
            } else {
                updateItemSearch(clean)
                showToast("Barang dengan barcode '$clean' tidak ditemukan.", isWarning = true)
            }
        }
    }

    // ─── Standalone Document PDF Preview (delegated to MainViewModelDocumentPdfDelegate.kt) ───
    fun openPurchasePdfPreview(po: PurchaseOrderEntity) = openPurchasePdfPreviewImpl(po)
    fun openSalePdfPreview(sale: SaleEntity) = openSalePdfPreviewImpl(sale)
    fun openReturnPdfPreview(ret: TransactionReturnEntity) = openReturnPdfPreviewImpl(ret)
    fun openGiroPdfPreview(giro: BilyetGiroEntity) = openGiroPdfPreviewImpl(giro)
    fun closeDocumentPdfPreview() = closeDocumentPdfPreviewImpl()
    suspend fun loadDocumentPdfFile(context: Context, payload: DocumentPdfPreviewPayload): File? =
        loadDocumentPdfFileImpl(context, payload)
    private fun writeTempPdf(context: Context, baseName: String, bytes: ByteArray): File =
        writeTempDocumentPdf(context, baseName, bytes)

    // ─── Asisten AI Analis Data (delegated to MainViewModelAnalystDelegate.kt) ───
    fun getAnalystManifest(): DataAnalystSkillManifest? = getAnalystManifestImpl()
    fun ensureAnalystManifestLoaded() = ensureAnalystManifestLoadedImpl()
    fun currentAnalystSyncMeta(): SyncFreshnessMeta = currentAnalystSyncMetaImpl()
    fun openAiAssistant(
        initialPrompt: String? = null,
        startNewConversation: Boolean = false
    ) = openAiAssistantImpl(initialPrompt, startNewConversation)
    fun closeAiAssistant() = closeAiAssistantImpl()
    fun updateAnalystFilter(filter: AnalystContextFilter) = updateAnalystFilterImpl(filter)
    fun clearAnalystChat() = clearAnalystChatImpl()
    internal val liveStoreToolBridge: LiveStoreToolBridge = createLiveStoreToolBridge()
    fun askAiAssistant(rawQuestion: String) = askAiAssistantImpl(rawQuestion)
    fun openPoCartFromAnalystCard(card: AnalystStructuredCard) = openPoCartFromAnalystCardImpl(card)
    fun exportAnalystCardCsv(context: Context, card: AnalystStructuredCard) =
        exportAnalystCardCsvImpl(context, card)
}
