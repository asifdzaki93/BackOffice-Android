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
import com.example.data.BackOfficeRepository
import com.example.data.BilyetGiroEntity
import com.example.data.BulkAttributePatch
import com.example.data.BulkPricingPreviewRow
import com.example.data.CustomerBulkPatch
import com.example.data.CustomerEntity
import com.example.data.EmployeeBulkPatch
import com.example.data.EmployeeEntity
import com.example.data.GeneratedPdfInfo
import com.example.data.InstallmentPaymentEntity
import com.example.data.LoyaltySettings
import com.example.data.MasterItemEntity
import com.example.data.MutationResult
import com.example.data.PrinterLabelSettings
import com.example.data.ProductAuditDetail
import com.example.data.PurchaseOrderEntity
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
import com.example.data.api.ApiResult
import com.example.data.api.BarcodePdfRequest
import com.example.data.api.BatchPayItem
import com.example.data.api.BundleComponentRequest
import com.example.data.api.CustomerLoyaltyHistory
import com.example.data.api.HomeDashboardParser
import com.example.data.api.HomeDashboardSnapshot
import com.example.data.api.HomePeriod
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
    PDF_REPORTS("Cetak PDF", "15 Laporan A4 Portrait", isSubView = true),
    DOCUMENT_PDF_PREVIEW("Pratinjau Dokumen PDF", "Cetak & Bagikan Dokumen A4", isSubView = true),
    ADMIN("Admin", "User, Hak Akses, Toko, Log & Backup", isSubView = true),
    SETTINGS("Pengaturan", "Tampilan, Printer, Loyalitas & Tentang", isSubView = true)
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
    RETURNS("Retur Beli")
}

enum class ItemSortOption(val label: String) {
    NAME_ASC("Nama (A–Z)"),
    NAME_DESC("Nama (Z–A)"),
    CODE_ASC("Kode"),
    PRICE_DESC("Harga Tertinggi"),
    PRICE_ASC("Harga Terendah"),
    STOCK_ASC("Stok Terendah")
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
    data class ReceivablePaymentForm(val sale: SaleEntity) : ActiveSheet
    data class ReturnDetail(val ret: TransactionReturnEntity) : ActiveSheet
    data class NewPo(
        val prefillSupplier: String? = null,
        val prefillItems: Map<String, Int> = emptyMap(),
        val defaultReceiveImmediately: Boolean = true
    ) : ActiveSheet
    data class PoDetail(val po: PurchaseOrderEntity) : ActiveSheet
    data class ReceivePoDetail(val po: PurchaseOrderEntity) : ActiveSheet
    data class PurchaseReturnForm(val po: PurchaseOrderEntity) : ActiveSheet
    data class PayablePaymentForm(val po: PurchaseOrderEntity) : ActiveSheet
    data object ResetCacheConfirm : ActiveSheet
}

enum class BulkActionType { PRICING, ATTRIBUTES, BARCODE, PRICETAG }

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

data class MainUiState(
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
    val homeDashboard: HomeDashboardSnapshot = HomeDashboardSnapshot.empty(),
    val homeReminders: List<HomeReminderItem> = emptyList(),
    val homeRecentSales: List<HomeRecentSaleItem> = emptyList(),
    val rbac: RbacPermissions = RbacPermissions(),
    val pendingKartuStokCode: String? = null,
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
    val itemStockFilter: String = "Semua", // Semua, Tersedia, Menipis, Habis
    val itemTypeFilter: String = "Semua", // Barang, BHP, Barang Gabungan, Jasa
    val itemConsignmentFilter: String = "Semua", // Semua, Ya, Tidak
    val itemStatusFilter: String = "Semua", // Semua, Aktif, Nonaktif
    val itemSortOption: ItemSortOption = ItemSortOption.NAME_ASC,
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
    val salesPeriodFilter: String = "Semua", // Semua, Hari Ini, 7 Hari, Bulan Ini
    val salesCustomerFilter: String = "Semua",
    val salesCashierFilter: String = "Semua",
    val salesMethodFilter: String = "Semua",
    val salesStatusFilter: String = "Semua",
    val salesReceivableFilter: String = "Semua", // Semua, Belum Lunas, Jatuh Tempo, Lunas
    val salesSortOption: TxSortOption = TxSortOption.NEWEST,
    val selectedSalesIds: Set<String> = emptySet(),
    val isSalesLoading: Boolean = false,
    val salesPage: Int = 1,
    val salesHasMore: Boolean = false,
    val salesTotalCount: Int = 0,
    val isSalesLoadingMore: Boolean = false,

    // Filter & Sort: Pembelian (3 sub-tab)
    val purchasingTab: PurchasingTab = PurchasingTab.RECEIPTS_PO,
    val poSearch: String = "",
    val poPeriodFilter: String = "Semua",
    val poSupplierFilter: String = "Semua",
    val poStatusFilter: String = "Semua", // Semua, Menunggu, Dikirim, Diterima
    val poPaymentMethodFilter: String = "Semua",
    val poPayableStatusFilter: String = "Semua", // Semua, Belum Lunas, Sebagian, Lunas
    val poSortOption: TxSortOption = TxSortOption.NEWEST,
    val selectedPoIds: Set<String> = emptySet(),
    val purchasingMeta: KasirDtoMappers.PurchasingSummaryMeta = KasirDtoMappers.PurchasingSummaryMeta(),
    val isPurchasingLoading: Boolean = false,

    val reportFilter: ReportFilterState = ReportFilterState(),
    val documentPdfPayload: DocumentPdfPreviewPayload? = null,
    val previousDestinationBeforePdf: AppDestination = AppDestination.PURCHASING,
    val activeFilterDrawer: FilterDrawerType? = null,
    val activeSheet: ActiveSheet? = null,
    val snackbar: SnackbarState? = null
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
            itemSortOption != ItemSortOption.NAME_ASC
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
            salesPeriodFilter != "Semua",
            salesCustomerFilter != "Semua",
            salesCashierFilter != "Semua",
            salesMethodFilter != "Semua",
            salesStatusFilter != "Semua",
            salesReceivableFilter != "Semua",
            salesSortOption != TxSortOption.NEWEST
        ).count { it }

    val activePoFilterCount: Int
        get() = listOf(
            poPeriodFilter != "Semua",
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
    private val prefsStore = AppPreferencesStore(application)
    private val apiClient = KasirApiClient(
        onUnauthorized = { handleSessionExpired() }
    )
    private val repository = BackOfficeRepository(database.backOfficeDao(), apiClient)
    private val operationalRepo = OperationalRepository(apiClient)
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

    val preferences: StateFlow<AppPreferences> = prefsStore.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPreferences())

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

    private var snackbarJob: Job? = null
    private var syncJob: Job? = null
    private var homeJob: Job? = null
    private var salesJob: Job? = null
    private var purchasingJob: Job? = null

    init {
        viewModelScope.launch {
            val saved = prefsStore.preferences.first()
            val cachedSuppliers = repository.suppliers.first()
            if (saved.masterLookupsJson.isNotBlank() || cachedSuppliers.isNotEmpty()) {
                MasterLookupStore.updateFromJson(
                    saved.masterLookupsJson.takeIf { it.isNotBlank() },
                    cachedSuppliers
                )
            }
            apiClient.updateBaseUrl(saved.serverUrl)
            if (saved.authToken.isNotBlank()) {
                apiClient.updateToken(saved.authToken)
                val cachedRbac = RbacPermissions(
                    allowedMenuIds = saved.allowedMenuIds,
                    isUnrestricted = saved.allowedMenuIds.isEmpty() ||
                        saved.authRole.contains("admin", true) ||
                        saved.authRole.contains("owner", true)
                )
                _uiState.update {
                    it.copy(
                        isAuthenticated = true,
                        authUsrId = saved.authUsrId,
                        authUserName = saved.authDisplayName,
                        authUserRole = saved.authRole,
                        lastSyncLabel = saved.lastSyncLabel,
                        rbac = cachedRbac
                    )
                }
                triggerSync(silent = true)
            } else {
                repository.ensureSeeded()
            }
        }
    }

    private fun handleSessionExpired() {
        viewModelScope.launch {
            if (!_uiState.value.isAuthenticated) return@launch
            homeJob?.cancel()
            purchasingJob?.cancel()
            apiClient.updateToken(null)
            operational.resetOnLogout()
            prefsStore.clearAuthSession()
            _uiState.update {
                it.copy(
                    isAuthenticated = false,
                    isLoggingIn = false,
                    isSyncing = false,
                    isHomeLoading = false,
                    isPurchasingLoading = false,
                    isServerOnline = false,
                    homeDashboard = HomeDashboardSnapshot.empty(it.homePeriod, it.homeCustomFromIso, it.homeCustomToIso),
                    homeReminders = emptyList(),
                    homeRecentSales = emptyList(),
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
            showToast("Alamat server tidak valid. Gunakan format https://...", isWarning = true)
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
                    prefsStore.setServerUrl(normalized.removeSuffix("/"))
                    prefsStore.saveAuthSession(session)
                    _uiState.update {
                        it.copy(
                            isAuthenticated = true,
                            isLoggingIn = false,
                            isServerOnline = true,
                            authUsrId = session.usrId,
                            authUserName = session.displayName,
                            authUserRole = session.role,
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
        purchasingJob?.cancel()
        apiClient.updateToken(null)
        operational.resetOnLogout()
        viewModelScope.launch { prefsStore.clearAuthSession() }
        _uiState.update {
            it.copy(
                isAuthenticated = false,
                isLoggingIn = false,
                isSyncing = false,
                isHomeLoading = false,
                isPurchasingLoading = false,
                isServerOnline = false,
                authUsrId = "",
                homeDashboard = HomeDashboardSnapshot.empty(it.homePeriod, it.homeCustomFromIso, it.homeCustomToIso),
                homeReminders = emptyList(),
                homeRecentSales = emptyList(),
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

    fun selectHomePeriod(period: HomePeriod) {
        val state = _uiState.value
        val nextFrom = state.homeCustomFromIso.ifBlank { HomeDashboardParser.todayIso() }
        val nextTo = state.homeCustomToIso.ifBlank { HomeDashboardParser.todayIso() }
        _uiState.update {
            it.copy(
                homePeriod = period,
                homeCustomFromIso = nextFrom,
                homeCustomToIso = nextTo,
                homeDashboard = HomeDashboardSnapshot.empty(period, nextFrom, nextTo)
            )
        }
        refreshHomeDashboard(showLoading = true)
    }

    fun applyHomeCustomRange(fromIso: String, toIso: String) {
        val cleanFrom = fromIso.trim().ifBlank { HomeDashboardParser.todayIso() }
        val cleanTo = toIso.trim().ifBlank { cleanFrom }
        _uiState.update {
            it.copy(
                homePeriod = HomePeriod.CUSTOM,
                homeCustomFromIso = cleanFrom,
                homeCustomToIso = cleanTo,
                homeDashboard = HomeDashboardSnapshot.empty(HomePeriod.CUSTOM, cleanFrom, cleanTo)
            )
        }
        refreshHomeDashboard(showLoading = true)
    }

    fun refreshHomeDashboard(showLoading: Boolean = true) {
        homeJob?.cancel()
        val state = _uiState.value
        homeJob = viewModelScope.launch {
            if (showLoading) _uiState.update { it.copy(isHomeLoading = true) }
            when (
                val res = repository.fetchHomeDashboard(
                    period = state.homePeriod,
                    customFromIso = state.homeCustomFromIso,
                    customToIso = state.homeCustomToIso
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isHomeLoading = false,
                            isServerOnline = true,
                            homeDashboard = res.data
                        )
                    }
                    // Muat pengingat operasional & transaksi terbaru secara paralel
                    launch {
                        val remRes = operationalRepo.fetchHomeReminders()
                        if (remRes is ApiResult.Success) {
                            _uiState.update { it.copy(homeReminders = remRes.data) }
                        }
                    }
                    launch {
                        val recentRes = operationalRepo.fetchRecentSales(
                            fromIso = res.data.window.fromIso,
                            toIso = res.data.window.toIso,
                            limit = 8
                        )
                        if (recentRes is ApiResult.Success) {
                            _uiState.update { it.copy(homeRecentSales = recentRes.data) }
                        }
                    }
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update {
                        it.copy(
                            isHomeLoading = false,
                            isServerOnline = false,
                            homeDashboard = HomeDashboardSnapshot.empty(state.homePeriod, state.homeCustomFromIso, state.homeCustomToIso)
                        )
                    }
                    handleSessionExpired()
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> {
                    _uiState.update {
                        it.copy(
                            isHomeLoading = false,
                            isServerOnline = false,
                            homeDashboard = HomeDashboardSnapshot.empty(state.homePeriod, state.homeCustomFromIso, state.homeCustomToIso)
                        )
                    }
                }
            }
        }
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
                activeFilterDrawer = null,
                selectedItemIds = if (destination == AppDestination.MASTER) it.selectedItemIds else emptySet(),
                selectedCustomerIds = if (destination == AppDestination.MASTER) it.selectedCustomerIds else emptySet(),
                selectedSupplierIds = if (destination == AppDestination.MASTER) it.selectedSupplierIds else emptySet(),
                selectedEmployeeIds = if (destination == AppDestination.MASTER) it.selectedEmployeeIds else emptySet(),
                selectedSalesIds = if (destination == AppDestination.SALES) it.selectedSalesIds else emptySet(),
                selectedPoIds = if (destination == AppDestination.PURCHASING) it.selectedPoIds else emptySet()
            )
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

    fun triggerSync(silent: Boolean = false) {
        syncJob?.cancel()
        refreshHomeDashboard(showLoading = !silent)
        refreshRbacPermissions()
        syncJob = viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, showConnectionBanner = true) }
            when (val res = repository.syncAllFromServer(poPeriodFilter = _uiState.value.poPeriodFilter)) {
                is ApiResult.Success -> {
                    val summary = res.data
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
                            isSalesLoadingMore = false,
                            purchasingMeta = summary.purchasingMeta ?: it.purchasingMeta
                        )
                    }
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
        _uiState.update { it.copy(activeSheet = sheet, activeFilterDrawer = null) }
        when (sheet) {
            is ActiveSheet.SaleDetail -> {
                viewModelScope.launch {
                    val refreshed = repository.refreshSaleDetail(sheet.sale)
                    if (refreshed != null) {
                        _uiState.update { state ->
                            if (state.activeSheet is ActiveSheet.SaleDetail && state.activeSheet.sale.id == refreshed.id) {
                                state.copy(activeSheet = ActiveSheet.SaleDetail(refreshed))
                            } else state
                        }
                    }
                }
            }
            is ActiveSheet.PoDetail -> {
                viewModelScope.launch {
                    val refreshed = repository.refreshPurchaseDetail(sheet.po)
                    if (refreshed != null) {
                        _uiState.update { state ->
                            if (state.activeSheet is ActiveSheet.PoDetail && state.activeSheet.po.poNumber == refreshed.poNumber) {
                                state.copy(activeSheet = ActiveSheet.PoDetail(refreshed))
                            } else state
                        }
                    }
                }
            }
            else -> Unit
        }
    }
    fun closeSheet() = _uiState.update { it.copy(activeSheet = null) }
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

    fun saveServerUrl(url: String) {
        val normalized = KasirApiClient.normalizeBaseUrl(url)
        if (normalized == null) {
            showToast("Alamat server tidak valid. Gunakan format https://...", isWarning = true)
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
            itemStatusFilter = "Semua", itemSortOption = ItemSortOption.NAME_ASC
        )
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

    fun updateSalesSearch(q: String) = _uiState.update { it.copy(salesSearch = q) }
    fun updateSalesPeriodFilter(p: String) {
        _uiState.update { it.copy(salesPeriodFilter = p) }
        refreshSalesData(periodFilter = p, showLoading = true)
    }
    fun updateSalesCustomerFilter(c: String) = _uiState.update { it.copy(salesCustomerFilter = c) }
    fun updateSalesCashierFilter(c: String) = _uiState.update { it.copy(salesCashierFilter = c) }
    fun updateSalesMethodFilter(m: String) = _uiState.update { it.copy(salesMethodFilter = m) }
    fun updateSalesStatusFilter(s: String) = _uiState.update { it.copy(salesStatusFilter = s) }
    fun updateSalesReceivableFilter(r: String) = _uiState.update { it.copy(salesReceivableFilter = r) }
    fun updateSalesSort(sort: TxSortOption) = _uiState.update { it.copy(salesSortOption = sort) }
    fun resetSalesFilters() {
        val periodChanged = _uiState.value.salesPeriodFilter != "Semua"
        _uiState.update {
            it.copy(
                salesSearch = "", salesPeriodFilter = "Semua", salesCustomerFilter = "Semua",
                salesCashierFilter = "Semua", salesMethodFilter = "Semua", salesStatusFilter = "Semua",
                salesReceivableFilter = "Semua", salesSortOption = TxSortOption.NEWEST
            )
        }
        if (periodChanged) {
            refreshSalesData(periodFilter = "Semua", showLoading = true)
        }
    }

    fun refreshSalesData(
        periodFilter: String = _uiState.value.salesPeriodFilter,
        showLoading: Boolean = true
    ) {
        if (!_uiState.value.isAuthenticated) return
        salesJob?.cancel()
        salesJob = viewModelScope.launch {
            if (showLoading) {
                _uiState.update {
                    it.copy(
                        isSalesLoading = true,
                        isSalesLoadingMore = false,
                        salesPage = 1
                    )
                }
            }
            when (val res = repository.fetchSalesForPeriod(periodFilter, page = 1, limit = 100)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSalesLoading = false,
                            isSalesLoadingMore = false,
                            isServerOnline = true,
                            salesPage = res.data.page,
                            salesTotalCount = res.data.totalCount,
                            salesHasMore = res.data.hasMore
                        )
                    }
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isSalesLoading = false, isSalesLoadingMore = false) }
                    handleSessionExpired()
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isSalesLoading = false, isSalesLoadingMore = false) }
                }
            }
        }
    }

    fun loadMoreSales() {
        val state = _uiState.value
        if (!state.isAuthenticated || state.isSalesLoading || state.isSalesLoadingMore || !state.salesHasMore) return
        val nextPage = state.salesPage + 1
        viewModelScope.launch {
            _uiState.update { it.copy(isSalesLoadingMore = true) }
            when (val res = repository.fetchSalesForPeriod(state.salesPeriodFilter, page = nextPage, limit = 100)) {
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

    fun quickFilterSalesMethod(method: String) = _uiState.update {
        val next = if (it.salesTab == SalesTab.HISTORY && it.salesMethodFilter == method) "Semua" else method
        it.copy(salesTab = SalesTab.HISTORY, salesMethodFilter = next, selectedSalesIds = emptySet())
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

    fun updatePoSearch(q: String) = _uiState.update { it.copy(poSearch = q) }
    fun updatePoPeriodFilter(p: String) {
        _uiState.update { it.copy(poPeriodFilter = p) }
        refreshPurchasingData(periodFilter = p, showLoading = true)
    }
    fun updatePoSupplierFilter(sup: String) = _uiState.update { it.copy(poSupplierFilter = sup) }
    fun updatePoStatusFilter(s: String) = _uiState.update { it.copy(poStatusFilter = s) }
    fun updatePoPaymentMethodFilter(m: String) = _uiState.update { it.copy(poPaymentMethodFilter = m) }
    fun updatePoPayableStatusFilter(s: String) = _uiState.update { it.copy(poPayableStatusFilter = s) }
    fun updatePoSort(sort: TxSortOption) = _uiState.update { it.copy(poSortOption = sort) }
    fun resetPoFilters() {
        val periodChanged = _uiState.value.poPeriodFilter != "Semua"
        _uiState.update {
            it.copy(
                poSearch = "", poPeriodFilter = "Semua", poSupplierFilter = "Semua",
                poStatusFilter = "Semua", poPaymentMethodFilter = "Semua",
                poPayableStatusFilter = "Semua", poSortOption = TxSortOption.NEWEST
            )
        }
        if (periodChanged) {
            refreshPurchasingData(periodFilter = "Semua", showLoading = true)
        }
    }

    fun refreshPurchasingData(
        periodFilter: String = _uiState.value.poPeriodFilter,
        showLoading: Boolean = true
    ) {
        if (!_uiState.value.isAuthenticated) return
        purchasingJob?.cancel()
        purchasingJob = viewModelScope.launch {
            if (showLoading) _uiState.update { it.copy(isPurchasingLoading = true) }
            when (val res = repository.fetchPurchasingForPeriod(periodFilter)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isPurchasingLoading = false,
                            isServerOnline = true,
                            purchasingMeta = res.data
                        )
                    }
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isPurchasingLoading = false) }
                    handleSessionExpired()
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isPurchasingLoading = false) }
                }
            }
        }
    }

    fun quickFilterPoStatus(status: String) = _uiState.update {
        val next = if (it.purchasingTab == PurchasingTab.RECEIPTS_PO && it.poStatusFilter == status) "Semua" else status
        it.copy(purchasingTab = PurchasingTab.RECEIPTS_PO, poStatusFilter = next, selectedPoIds = emptySet())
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

    private fun notifyMutation(result: MutationResult, successMsg: String) {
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
            if (saveAndNew) {
                openSheet(ActiveSheet.ItemEditor(null))
                notifyMutation(res, "Barang disimpan. Silakan input barang berikutnya.")
            } else {
                closeSheet()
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

    fun saveCustomer(entity: CustomerEntity) {
        viewModelScope.launch {
            val res = repository.saveCustomer(entity)
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            closeSheet()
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
            closeSheet()
            notifyMutation(res, "Data pemasok disimpan.")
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
            closeSheet()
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
        val poNo = noFaktur.trim().ifBlank { "$prefix-2026-${Random.nextInt(100, 999)}" }
        val initialStatus = if (receiveImmediately) "Diterima" else "Menunggu"
        val resolvedPaid = when {
            jmlBayar != null -> jmlBayar.coerceIn(0L, total.coerceAtLeast(0L))
            receiveImmediately && paymentMethod.equals("Cash", ignoreCase = true) -> total.coerceAtLeast(0L)
            else -> 0L
        }
        val resolvedDueDate = dueDateIso.trim().ifBlank {
            if (paymentMethod.contains("30")) "2027-01-19"
            else if (paymentMethod.contains("14")) "2027-01-03"
            else FilterDateUtils.REFERENCE_TODAY_ISO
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
            warehouse = warehouse.ifBlank { "Gudang Utama" },
            eta = if (receiveImmediately) "Diterima langsung" else eta.ifBlank { "25 Des 2026" },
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
            closeSheet()
            if (receiveImmediately) {
                notifyMutation(res, "$poNo langsung diterima (GRN) & stok bertambah.")
            } else {
                notifyMutation(res, "$poNo berhasil dibuat sebagai Rencana PO.")
            }
            if (openPdfAfterSave) {
                openPurchasePdfPreview(po)
            }
            if (res.syncedRemote) {
                refreshPurchasingData(showLoading = false)
                triggerSync(silent = true)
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
                if (res.syncedRemote) {
                    refreshPurchasingData(showLoading = false)
                    refreshHomeDashboard(showLoading = false)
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
            if (res.syncedRemote) {
                refreshPurchasingData(showLoading = false)
                refreshHomeDashboard(showLoading = false)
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
                if (res.syncedRemote) {
                    refreshPurchasingData(showLoading = false)
                    refreshHomeDashboard(showLoading = false)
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
                if (res.syncedRemote) {
                    refreshPurchasingData(showLoading = false)
                    refreshHomeDashboard(showLoading = false)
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

    fun openSettingsOnLoyaltyTab() {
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
        denda: Long = 0L
    ) {
        if (amount <= 0L && potongan <= 0L) {
            showToast("Nominal cicilan harus lebih dari Rp 0.", isWarning = true)
            return
        }
        val payId = "PIU-${Random.nextInt(1000, 9999)}"
        viewModelScope.launch {
            val res = repository.recordReceivableInstallment(
                sale = sale,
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
            notifyMutation(res, "Cicilan piutang ${sale.id} sebesar ${FormatUtils.formatRupiah(amount)} dicatat.")
            if (res.syncedRemote) refreshSalesData(showLoading = false)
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
            if (res.syncedRemote) refreshPurchasingData(showLoading = false)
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
            if (res.syncedRemote) refreshPurchasingData(showLoading = false)
        }
    }

    fun submitSaleReturn(sale: SaleEntity, returnedQtys: Map<String, Int>, totalReturn: Long, reason: String) {
        val validItems = returnedQtys.filterValues { it > 0 }
        if (validItems.isEmpty()) {
            showToast("Pilih minimal 1 barang untuk diretur.", isWarning = true)
            return
        }
        val retId = "RJ-20261220-${Random.nextInt(10, 99)}"
        val summary = validItems.entries.joinToString("||") { "${it.value}x ${it.key}" }
        val entity = TransactionReturnEntity(
            id = retId,
            returnType = "SALE",
            refNumber = sale.id,
            partyName = sale.customer,
            dateIso = FilterDateUtils.REFERENCE_TODAY_ISO,
            reason = reason.ifBlank { "Retur pelanggan" },
            itemsSummary = summary,
            total = totalReturn.coerceAtLeast(0L),
            status = "Selesai"
        )
        viewModelScope.launch {
            val res = repository.recordTransactionReturn(entity, validItems, items.value)
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            closeSheet()
            notifyMutation(res, "$retId dicatat & stok dikembalikan ke katalog.")
        }
    }

    fun submitPurchaseReturn(po: PurchaseOrderEntity, returnedQtys: Map<String, Int>, totalReturn: Long, reason: String) {
        val validItems = returnedQtys.filterValues { it > 0 }
        if (validItems.isEmpty()) {
            showToast("Pilih minimal 1 barang untuk diretur ke pemasok.", isWarning = true)
            return
        }
        val retId = "RB-20261220-${Random.nextInt(10, 99)}"
        val summary = validItems.entries.joinToString("||") { "${it.value}x ${it.key}" }
        val entity = TransactionReturnEntity(
            id = retId,
            returnType = "PURCHASE",
            refNumber = po.poNumber,
            partyName = po.supplier,
            dateIso = FilterDateUtils.REFERENCE_TODAY_ISO,
            reason = reason.ifBlank { "Retur barang ke pemasok" },
            itemsSummary = summary,
            total = totalReturn.coerceAtLeast(0L),
            status = "Diterima Pemasok"
        )
        viewModelScope.launch {
            val res = repository.recordTransactionReturn(entity, validItems, items.value)
            if (res.rejected) {
                notifyMutation(res, "")
                return@launch
            }
            closeSheet()
            notifyMutation(res, "$retId dicatat & stok disesuaikan.")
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
            bankName = bankName.ifBlank { "Bank BCA" },
            supplier = supplier,
            refPoNumber = refPoNumber,
            issueDateIso = FilterDateUtils.REFERENCE_TODAY_ISO,
            dueDateIso = dueDateIso.ifBlank { "2027-01-15" },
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
        }
    }

    fun openReferencedSale(refNumber: String) {
        val found = sales.value.firstOrNull { it.id == refNumber }
        if (found != null) {
            openSheet(ActiveSheet.SaleDetail(found))
        } else {
            showToast("Nota asal $refNumber tidak ditemukan.", isWarning = true)
        }
    }

    fun openReferencedPo(refNumber: String) {
        val found = purchaseOrders.value.firstOrNull { it.poNumber == refNumber }
        if (found != null) {
            openSheet(ActiveSheet.PoDetail(found))
        } else {
            showToast("Dokumen pembelian $refNumber tidak ditemukan.", isWarning = true)
        }
    }

    fun saveStockOpname(updates: Map<String, Int>) {
        viewModelScope.launch {
            val res = repository.applyStockOpname(updates)
            notifyMutation(res, "Penyesuaian stok opname disimpan.")
        }
    }

    fun resetLocalCache() {
        viewModelScope.launch {
            clearAllMasterSelections()
            clearSalesSelection()
            clearPoSelection()
            closeSheet()
            if (apiClient.hasToken()) {
                repository.clearAllLocalTables()
                showToast("Cache lokal dibersihkan, menyinkronkan ulang dari server...")
                triggerSync(silent = false)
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
            navigateTo(AppDestination.PURCHASING)
            selectPurchasingTab(PurchasingTab.RECEIPTS_PO)
            openSheet(
                ActiveSheet.NewPo(
                    prefillSupplier = targetSupplier,
                    prefillItems = prefillLines,
                    defaultReceiveImmediately = false
                )
            )
        }
    }

    fun confirmMassPoWithSupplier(targetSupplier: String, selectedItems: List<MasterItemEntity>) {
        val prefillLines = selectedItems.associate { item ->
            item.name to (item.reorderQty.takeIf { it > 0 }?.coerceAtMost(500) ?: 1)
        }
        clearAllMasterSelections()
        navigateTo(AppDestination.PURCHASING)
        selectPurchasingTab(PurchasingTab.RECEIPTS_PO)
        openSheet(
            ActiveSheet.NewPo(
                prefillSupplier = targetSupplier.trim(),
                prefillItems = prefillLines,
                defaultReceiveImmediately = false
            )
        )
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

    fun saveItemBundle(kodeBarang: String, components: List<BundleComponentRequest>, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBulkBusy = true) }
            when (val res = operationalRepo.saveItemBundle(kodeBarang, components)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isBulkBusy = false) }
                    showToast("Komponen paket/bundle (${components.size} item) disimpan.")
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
                if (res.syncedRemote) {
                    refreshPurchasingData(showLoading = false)
                    refreshHomeDashboard(showLoading = false)
                    triggerSync(silent = true)
                }
            }
        }
    }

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
            if (res.syncedRemote) {
                refreshPurchasingData(showLoading = false)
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
            openSheet(ActiveSheet.ItemDetail(localMatch))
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
                openSheet(ActiveSheet.ItemDetail(serverItem))
            } else {
                updateItemSearch(clean)
                showToast("Barang dengan barcode '$clean' tidak ditemukan.", isWarning = true)
            }
        }
    }

    // ─── Standalone Document PDF Preview ──────────────────────────────────────
    fun openPurchasePdfPreview(po: PurchaseOrderEntity) {
        val isPo = po.status != "Diterima"
        openDocumentPdfPreview(
            DocumentPdfPreviewPayload(
                kind = DocumentPdfKind.PURCHASE_ORDER,
                title = if (isPo) "Rencana PO · ${po.poNumber}" else "Faktur Pembelian · ${po.poNumber}",
                subtitle = "${po.supplier} • ${po.warehouse}",
                docNumber = po.poNumber,
                po = po
            )
        )
    }

    fun openSalePdfPreview(sale: SaleEntity) {
        openDocumentPdfPreview(
            DocumentPdfPreviewPayload(
                kind = DocumentPdfKind.SALE_RECEIPT,
                title = "Struk Penjualan · ${sale.id}",
                subtitle = "${sale.customer} • ${sale.method}",
                docNumber = sale.id,
                sale = sale
            )
        )
    }

    fun openReturnPdfPreview(ret: TransactionReturnEntity) {
        openDocumentPdfPreview(
            DocumentPdfPreviewPayload(
                kind = DocumentPdfKind.RETURN_NOTE,
                title = "Nota Retur · ${ret.id}",
                subtitle = "${ret.partyName} • Ref ${ret.refNumber}",
                docNumber = ret.id,
                ret = ret
            )
        )
    }

    fun openGiroPdfPreview(giro: BilyetGiroEntity) {
        openDocumentPdfPreview(
            DocumentPdfPreviewPayload(
                kind = DocumentPdfKind.GIRO_MEMO,
                title = "Memo Bilyet Giro · ${giro.giroNumber}",
                subtitle = "${giro.supplier} • ${giro.bankName}",
                docNumber = giro.giroNumber,
                giro = giro
            )
        )
    }

    private fun openDocumentPdfPreview(payload: DocumentPdfPreviewPayload) {
        val currentDest = _uiState.value.destination
        val backDest = if (currentDest == AppDestination.DOCUMENT_PDF_PREVIEW) {
            _uiState.value.previousDestinationBeforePdf
        } else {
            currentDest
        }
        _uiState.update {
            it.copy(
                activeSheet = null,
                previousDestinationBeforePdf = backDest,
                documentPdfPayload = payload,
                destination = AppDestination.DOCUMENT_PDF_PREVIEW
            )
        }
    }

    fun closeDocumentPdfPreview() {
        val back = _uiState.value.previousDestinationBeforePdf
        _uiState.update {
            it.copy(
                destination = back,
                documentPdfPayload = null
            )
        }
    }

    suspend fun loadDocumentPdfFile(context: Context, payload: DocumentPdfPreviewPayload): File? {
        val storeSettings = operational.state.value.storeSettings
        val storeName = storeSettings.namaPerusahaan.ifBlank {
            preferences.value.printerSettings.storeName.ifBlank { "BackOffice Toko" }
        }
        val storeMeta = listOf(storeSettings.alamat, storeSettings.telp)
            .filter { it.isNotBlank() }
            .joinToString(" • ")

        // 1. Prioritaskan PDF resmi dari server untuk PO/GRN dan Struk Penjualan bila online
        if (_uiState.value.isServerOnline) {
            val serverFile = when (payload.kind) {
                DocumentPdfKind.PURCHASE_ORDER -> payload.po?.let { fetchServerPurchasePdf(context, it.poNumber) }
                DocumentPdfKind.SALE_RECEIPT -> payload.sale?.let { fetchServerSaleReceiptPdf(context, it.id) }
                else -> null
            }
            if (serverFile != null) return serverFile
        }

        // 2. Fallback generator A4 lokal bergaya resmi
        return when (payload.kind) {
            DocumentPdfKind.PURCHASE_ORDER -> payload.po?.let {
                TransactionExporter.generatePurchaseOrderPdfFile(context, it, storeName, storeMeta)
            }
            DocumentPdfKind.SALE_RECEIPT -> payload.sale?.let {
                TransactionExporter.generateSalePdfFile(context, it, storeName, storeMeta)
            }
            DocumentPdfKind.RETURN_NOTE -> payload.ret?.let {
                TransactionExporter.generateReturnPdfFile(context, it, storeName, storeMeta)
            }
            DocumentPdfKind.GIRO_MEMO -> payload.giro?.let {
                TransactionExporter.generateGiroPdfFile(context, it, storeName, storeMeta)
            }
        }
    }

    private fun writeTempPdf(context: Context, baseName: String, bytes: ByteArray): File {
        val dir = File(context.cacheDir, "doc_pdfs").apply { mkdirs() }
        val safeName = baseName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val file = File(dir, "$safeName.pdf")
        file.writeBytes(bytes)
        return file
    }
}
