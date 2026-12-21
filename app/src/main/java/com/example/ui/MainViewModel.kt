package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.AppPreferences
import com.example.data.AppPreferencesStore
import com.example.data.BackOfficeRepository
import com.example.data.BulkAttributePatch
import com.example.data.CustomerBulkPatch
import com.example.data.CustomerEntity
import com.example.data.EmployeeEntity
import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.SaleEntity
import com.example.data.SupplierEntity
import com.example.ui.theme.BackdropSurface
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class AppDestination(
    val title: String,
    val subtitle: String,
    val isSubView: Boolean = false
) {
    HOME("Beranda", "BackOffice • Fluent 2"),
    MASTER("Katalog & Master", "Barang, Pelanggan, Pemasok, Karyawan"),
    SALES("Penjualan", "Riwayat Transaksi Kasir"),
    PURCHASING("Pembelian", "Pesanan Pembelian (PO)"),
    MORE("Lainnya", "Semua Modul BackOffice"),
    INVENTORY("Inventori", "Stok Opname & Penyesuaian", isSubView = true),
    FINANCE("Keuangan", "Arus Kas & Saldo", isSubView = true),
    REPORTS("Laporan Analitik", "Ringkasan & Performa", isSubView = true),
    PDF_REPORTS("Laporan PDF", "Pusat Ekspor Dokumen PDF", isSubView = true),
    ADMIN("Admin", "Peran & Akses Pengguna", isSubView = true),
    SETTINGS("Pengaturan", "Tampilan & Printer Barcode", isSubView = true)
}

enum class MasterTab(val label: String) {
    ITEMS("Barang"),
    CUSTOMERS("Pelanggan"),
    SUPPLIERS("Pemasok"),
    EMPLOYEES("Karyawan")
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
    data class ItemEditor(val item: MasterItemEntity?) : ActiveSheet
    data class CustomerEditor(val customer: CustomerEntity?) : ActiveSheet
    data object CustomerBulkOptions : ActiveSheet
    data class SupplierEditor(val supplier: SupplierEntity?) : ActiveSheet
    data class EmployeeEditor(val employee: EmployeeEntity?) : ActiveSheet
    data class BulkAction(val type: BulkActionType) : ActiveSheet
    data class SaleDetail(val sale: SaleEntity) : ActiveSheet
    data object NewPo : ActiveSheet
    data class PoDetail(val po: PurchaseOrderEntity) : ActiveSheet
    data object ResetCacheConfirm : ActiveSheet
}

enum class BulkActionType { PRICING, ATTRIBUTES, BARCODE }

data class SnackbarState(
    val id: Long = System.currentTimeMillis(),
    val message: String,
    val actionLabel: String? = "Tutup",
    val isWarning: Boolean = false
)

data class MainUiState(
    val isAuthenticated: Boolean = false,
    val isSyncing: Boolean = false,
    val destination: AppDestination = AppDestination.HOME,
    val showConnectionBanner: Boolean = true,
    val lastSyncLabel: String = "Baru saja",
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

    // Filter & Sort: Master Pemasok
    val supplierSearch: String = "",
    val supplierCityFilter: String = "Semua",
    val supplierStatusFilter: String = "Semua",
    val supplierDebtFilter: String = "Semua Hutang", // Ada Hutang, Lunas, Punya Limit
    val supplierSortOption: SupplierSortOption = SupplierSortOption.NAME_ASC,

    // Filter & Sort: Master Karyawan
    val employeeSearch: String = "",
    val employeeRoleFilter: String = "Semua",
    val employeeCommissionFilter: String = "Semua", // Semua, Ya, Tidak
    val employeeStatusFilter: String = "Semua",
    val employeeSortOption: EmployeeSortOption = EmployeeSortOption.NAME_ASC,

    // Filter & Sort: Penjualan
    val salesSearch: String = "",
    val salesPeriodFilter: String = "Semua", // Semua, Hari Ini, 7 Hari, Bulan Ini
    val salesCustomerFilter: String = "Semua",
    val salesMethodFilter: String = "Semua",
    val salesStatusFilter: String = "Semua",
    val salesSortOption: TxSortOption = TxSortOption.NEWEST,

    // Filter & Sort: Pembelian (PO)
    val poSearch: String = "",
    val poPeriodFilter: String = "Semua",
    val poSupplierFilter: String = "Semua",
    val poStatusFilter: String = "Semua",
    val poSortOption: TxSortOption = TxSortOption.NEWEST,

    val reportPeriod: String = "Bulan Ini",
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
            salesMethodFilter != "Semua",
            salesStatusFilter != "Semua",
            salesSortOption != TxSortOption.NEWEST
        ).count { it }

    val activePoFilterCount: Int
        get() = listOf(
            poPeriodFilter != "Semua",
            poSupplierFilter != "Semua",
            poStatusFilter != "Semua",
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
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getInstance(application)
    private val repository = BackOfficeRepository(database.backOfficeDao())
    private val prefsStore = AppPreferencesStore(application)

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

    private var snackbarJob: Job? = null
    private var syncJob: Job? = null

    init {
        viewModelScope.launch { repository.ensureSeeded() }
    }

    // Auth
    fun login(serverUrl: String, username: String, password: String) {
        if (username.isBlank() || password.isBlank()) {
            showToast("Mohon isi username dan password.", isWarning = true)
            return
        }
        viewModelScope.launch {
            if (serverUrl.isNotBlank()) prefsStore.setServerUrl(serverUrl.trim())
        }
        _uiState.update {
            it.copy(isAuthenticated = true, destination = AppDestination.HOME, activeSheet = null)
        }
        showToast("Selamat datang kembali, Admin!")
    }

    fun logout() {
        _uiState.update {
            it.copy(
                isAuthenticated = false,
                activeSheet = null,
                activeFilterDrawer = null,
                selectedItemIds = emptySet()
            )
        }
    }

    // Navigation & Sync
    fun navigateTo(destination: AppDestination) {
        _uiState.update { it.copy(destination = destination, activeFilterDrawer = null) }
    }

    fun navigateBackToMore() {
        _uiState.update { it.copy(destination = AppDestination.MORE, activeFilterDrawer = null) }
    }

    fun dismissConnectionBanner() {
        _uiState.update { it.copy(showConnectionBanner = false) }
    }

    fun triggerSync() {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, showConnectionBanner = true) }
            delay(750)
            _uiState.update { it.copy(isSyncing = false, lastSyncLabel = "Baru saja") }
            showToast("Sinkronisasi Kasir API selesai.", actionLabel = "OK")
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
    fun openSheet(sheet: ActiveSheet) = _uiState.update { it.copy(activeSheet = sheet, activeFilterDrawer = null) }
    fun closeSheet() = _uiState.update { it.copy(activeSheet = null) }
    fun openFilterDrawer(type: FilterDrawerType) = _uiState.update { it.copy(activeFilterDrawer = type, activeSheet = null) }
    fun closeFilterDrawer() = _uiState.update { it.copy(activeFilterDrawer = null) }

    // Theme & Preferences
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

    fun toggleSurfaceMode() {
        viewModelScope.launch {
            val next = if (preferences.value.surfaceMode == BackdropSurface.MICA) BackdropSurface.ACRYLIC else BackdropSurface.MICA
            prefsStore.setSurfaceMode(next)
        }
    }

    fun setLabelSize(size: String) {
        viewModelScope.launch { prefsStore.setLabelSize(size) }
    }

    fun setPrinterDpi(dpi: String) {
        viewModelScope.launch { prefsStore.setPrinterDpi(dpi) }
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
    fun selectMasterTab(tab: MasterTab) = _uiState.update { it.copy(masterTab = tab) }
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

    // Multi-select Barang
    fun toggleItemSelection(id: String) {
        _uiState.update { state ->
            val updated = state.selectedItemIds.toMutableSet()
            if (!updated.add(id)) updated.remove(id)
            state.copy(selectedItemIds = updated)
        }
    }

    fun toggleSelectAllItems(visibleIds: List<String>) {
        _uiState.update { state ->
            val allSelected = visibleIds.isNotEmpty() && visibleIds.all { it in state.selectedItemIds }
            state.copy(selectedItemIds = if (allSelected) emptySet() else visibleIds.toSet())
        }
    }

    fun clearItemSelection() = _uiState.update { it.copy(selectedItemIds = emptySet()) }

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

    // Filters — Penjualan & PO
    fun updateSalesSearch(q: String) = _uiState.update { it.copy(salesSearch = q) }
    fun updateSalesPeriodFilter(p: String) = _uiState.update { it.copy(salesPeriodFilter = p) }
    fun updateSalesCustomerFilter(c: String) = _uiState.update { it.copy(salesCustomerFilter = c) }
    fun updateSalesMethodFilter(m: String) = _uiState.update { it.copy(salesMethodFilter = m) }
    fun updateSalesStatusFilter(s: String) = _uiState.update { it.copy(salesStatusFilter = s) }
    fun updateSalesSort(sort: TxSortOption) = _uiState.update { it.copy(salesSortOption = sort) }
    fun resetSalesFilters() = _uiState.update {
        it.copy(
            salesSearch = "", salesPeriodFilter = "Semua", salesCustomerFilter = "Semua",
            salesMethodFilter = "Semua", salesStatusFilter = "Semua", salesSortOption = TxSortOption.NEWEST
        )
    }

    fun updatePoSearch(q: String) = _uiState.update { it.copy(poSearch = q) }
    fun updatePoPeriodFilter(p: String) = _uiState.update { it.copy(poPeriodFilter = p) }
    fun updatePoSupplierFilter(sup: String) = _uiState.update { it.copy(poSupplierFilter = sup) }
    fun updatePoStatusFilter(s: String) = _uiState.update { it.copy(poStatusFilter = s) }
    fun updatePoSort(sort: TxSortOption) = _uiState.update { it.copy(poSortOption = sort) }
    fun resetPoFilters() = _uiState.update {
        it.copy(
            poSearch = "", poPeriodFilter = "Semua", poSupplierFilter = "Semua",
            poStatusFilter = "Semua", poSortOption = TxSortOption.NEWEST
        )
    }

    fun updateReportPeriod(period: String) {
        _uiState.update { it.copy(reportPeriod = period) }
        showToast("Filter periode: $period")
    }

    // CRUD Operations (Room v2)
    fun saveItem(entity: MasterItemEntity, isEdit: Boolean, saveAndNew: Boolean = false) {
        viewModelScope.launch {
            repository.saveItem(entity)
            if (saveAndNew) {
                openSheet(ActiveSheet.ItemEditor(null))
                showToast("Barang disimpan. Silakan input barang berikutnya.")
            } else {
                closeSheet()
                showToast(if (isEdit) "Perubahan barang disimpan." else "Barang baru ditambahkan.")
            }
        }
    }

    fun applyBulkPriceUpdates(newPricesById: Map<String, Long>) {
        if (newPricesById.isEmpty()) return
        viewModelScope.launch {
            repository.applyBulkPriceUpdates(items.value, newPricesById)
            clearItemSelection()
            closeSheet()
            showToast("Harga massal berhasil diperbarui (${newPricesById.size} barang).")
        }
    }

    fun applyBulkAttributes(patch: BulkAttributePatch) {
        val ids = _uiState.value.selectedItemIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.applyBulkAttributes(items.value, ids, patch)
            clearItemSelection()
            closeSheet()
            showToast("Atribut massal diperbarui (${ids.size} barang).")
        }
    }

    fun saveCustomer(entity: CustomerEntity) {
        viewModelScope.launch {
            repository.saveCustomer(entity)
            closeSheet()
            showToast("Data pelanggan disimpan.")
        }
    }

    fun applyCustomerBulkPatch(patch: CustomerBulkPatch) {
        viewModelScope.launch {
            repository.applyCustomerBulkPatch(customers.value, patch)
            closeSheet()
            showToast("Opsi member massal berhasil diterapkan.")
        }
    }

    fun saveSupplier(entity: SupplierEntity) {
        viewModelScope.launch {
            repository.saveSupplier(entity)
            closeSheet()
            showToast("Data pemasok disimpan.")
        }
    }

    fun saveEmployee(entity: EmployeeEntity) {
        viewModelScope.launch {
            repository.saveEmployee(entity)
            closeSheet()
            showToast("Data karyawan disimpan.")
        }
    }

    fun createPurchaseOrder(supplier: String, paymentMethod: String, eta: String, notes: String, total: Long) {
        val poNo = "PO-2026-${Random.nextInt(100, 999)}"
        val po = PurchaseOrderEntity(
            poNumber = poNo,
            supplier = supplier,
            eta = eta.ifBlank { "25 Des 2026" },
            dateIso = "2026-12-20",
            paymentMethod = paymentMethod,
            notes = notes.trim(),
            total = total.coerceAtLeast(0L),
            status = "Menunggu"
        )
        viewModelScope.launch {
            repository.savePurchaseOrder(po)
            closeSheet()
            showToast("PO baru berhasil dibuat.")
        }
    }

    fun receivePo(poNumber: String) {
        viewModelScope.launch {
            repository.receivePurchaseOrder(poNumber)
            closeSheet()
            showToast("$poNumber berhasil diterima & stok diperbarui.")
        }
    }

    fun saveStockOpname(updates: Map<String, Int>) {
        viewModelScope.launch {
            repository.applyStockOpname(updates)
            showToast("Penyesuaian stok opname disimpan.")
        }
    }

    fun resetLocalCache() {
        viewModelScope.launch {
            repository.resetToSeed()
            clearItemSelection()
            closeSheet()
            showToast("Cache lokal berhasil direset.")
        }
    }
}
