package com.example.ui

import com.example.data.AppPreferencesStore
import com.example.data.MasterItemEntity
import com.example.data.OperationalRepository
import com.example.data.StockPolicy
import com.example.data.api.AdminMenuEntry
import com.example.data.api.AdminUserRow
import com.example.data.api.ApiResult
import com.example.data.api.AuditLogRow
import com.example.data.api.BackupFileRow
import com.example.data.api.BranchMutationRequest
import com.example.data.api.BranchMutationRow
import com.example.data.api.CashDepositRow
import com.example.data.api.CashShiftRow
import com.example.data.api.CloseShiftRequest
import com.example.data.api.GudangStockRow
import com.example.data.api.InventoryOverviewSummary
import com.example.data.api.InventoryStockSort
import com.example.data.api.KartuStokRow
import com.example.data.api.LowStockSuggestionRow
import com.example.data.api.PettyCashRequest
import com.example.data.api.PettyCashRow
import com.example.data.api.PromoQtyRequest
import com.example.data.api.PromoQtyRow
import com.example.data.api.ReferenceEntityType
import com.example.data.api.ReferenceRow
import com.example.data.api.ScannedProductResult
import com.example.data.api.ServerStoreSettings
import com.example.data.api.SetoranKasirRequest
import com.example.data.api.UserCreateUpdateRequest
import com.example.data.api.VoucherRequest
import com.example.data.api.VoucherRow
import com.example.data.api.WarehouseMutationRequest
import android.content.Context
import android.net.Uri
import com.example.data.ExcelFileHelper
import com.example.data.api.ExcelImportResult
import com.example.data.api.ExcelMetadataResponse
import com.example.data.api.ExcelSavedFile
import com.example.data.api.ExcelSelectedImportFile
import com.example.data.api.ExcelTransferKind
import com.example.data.api.ExcelTransferRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class OperationalUiState(
    // Inventory
    val inventorySummary: InventoryOverviewSummary? = null,
    val isInventorySummaryLoading: Boolean = false,
    val gudangStock: List<GudangStockRow> = emptyList(),
    val gudangStockPage: Int = 1,
    val gudangStockHasMore: Boolean = false,
    val gudangStockSort: InventoryStockSort = InventoryStockSort.NAME_ASC,
    val isGudangStockLoading: Boolean = false,
    val gudangStockError: String? = null,

    val kartuStokCode: String = "",
    val kartuStokRows: List<KartuStokRow> = emptyList(),
    val kartuStokPage: Int = 1,
    val kartuStokHasMore: Boolean = false,
    val kartuStokSortDesc: Boolean = true,
    val isKartuStokLoading: Boolean = false,
    val kartuStokError: String? = null,

    val lowStockSuggestions: List<LowStockSuggestionRow> = emptyList(),
    val isLowStockSuggestionsLoading: Boolean = false,
    val lowStockSuggestionsError: String? = null,
    val lowStockFromServer: Boolean = false,

    val opnameWarehouseStockMap: Map<String, Int> = emptyMap(),
    val opnameWarehouseStockCode: String = "",
    val isOpnameWarehouseStockLoading: Boolean = false,

    val branchMutations: List<BranchMutationRow> = emptyList(),
    val isBranchMutationsLoading: Boolean = false,

    // Promo & Voucher
    val promos: List<PromoQtyRow> = emptyList(),
    val vouchers: List<VoucherRow> = emptyList(),
    val isPromoLoading: Boolean = false,
    val isVoucherLoading: Boolean = false,

    // Master References (8 Entitas)
    val selectedRefType: ReferenceEntityType = ReferenceEntityType.DIVISIONS,
    val referenceRows: List<ReferenceRow> = emptyList(),
    val isRefLoading: Boolean = false,
    val refError: String? = null,

    // Finance
    val pettyCashGroup: String = "Kantor",
    val pettyCashRows: List<PettyCashRow> = emptyList(),
    val isPettyCashLoading: Boolean = false,
    val shifts: List<CashShiftRow> = emptyList(),
    val isShiftsLoading: Boolean = false,
    val deposits: List<CashDepositRow> = emptyList(),
    val isDepositsLoading: Boolean = false,

    // Admin
    val adminUsers: List<AdminUserRow> = emptyList(),
    val isAdminUsersLoading: Boolean = false,
    val storeSettings: ServerStoreSettings = ServerStoreSettings(),
    val isStoreSettingsLoading: Boolean = false,
    val auditLogs: List<AuditLogRow> = emptyList(),
    val auditLogsQuery: String = "",
    val auditLogsPage: Int = 1,
    val auditLogsHasMore: Boolean = false,
    val auditLogsSortDesc: Boolean = true,
    val isAuditLogsLoading: Boolean = false,
    val backups: List<BackupFileRow> = emptyList(),
    val isBackupsLoading: Boolean = false,

    // Admin Excel 8-Sheet Export / Template / Import
    val excelMetadata: ExcelMetadataResponse = ExcelMetadataResponse(sheets = ExcelTransferRules.DEFAULT_SHEETS),
    val isExcelMetadataLoading: Boolean = false,
    val excelMetadataError: String? = null,
    val excelMetadataLoaded: Boolean = false,
    val excelFormat: String = "xlsx",
    val excelExportAllSheets: Boolean = true,
    val excelExportSelectedSheets: Set<String> = emptySet(),
    val excelIncludeInactive: Boolean = false,
    val isExcelDownloading: Boolean = false,
    val excelDownloadingKind: ExcelTransferKind? = null,
    val excelLastSavedFile: ExcelSavedFile? = null,
    val excelDownloadError: String? = null,
    val excelSelectedImportFile: ExcelSelectedImportFile? = null,
    val excelImportAllSheets: Boolean = true,
    val excelImportSelectedSheets: Set<String> = emptySet(),
    val excelUpdateExisting: Boolean = true,
    val excelUpdateStock: Boolean = false,
    val isExcelImporting: Boolean = false,
    val excelImportPhaseLabel: String? = null,
    val excelImportPreview: ExcelImportResult? = null,
    val excelLastCommittedResult: ExcelImportResult? = null,
    val excelImportError: String? = null,

    // Global busy flag for operational mutations
    val isSubmitting: Boolean = false
)

/**
 * Controller state terpadu untuk semua modul operasional di bawah menu "Lainnya"
 * (Stok Opname Berjalan, Inventori, Promo & Voucher, Referensi Master, Keuangan, Admin).
 */
class OperationalController(
    private val scope: CoroutineScope,
    private val repo: OperationalRepository,
    private val prefsStore: AppPreferencesStore,
    private val onToast: (String, Boolean) -> Unit,
    private val onUnauthorized: () -> Unit,
    private val onAfterStockChanged: () -> Unit,
    private val onRefreshLookups: () -> Unit
) {
    private val _state = MutableStateFlow(OperationalUiState())
    val state: StateFlow<OperationalUiState> = _state.asStateFlow()

    fun resetOnLogout() {
        _state.value = OperationalUiState()
    }

    // ─── Stock Opname Berjalan ───────────────────────────────────────────────
    suspend fun scanProductForOpname(code: String): ApiResult<ScannedProductResult> {
        val res = repo.scanItemByCode(code)
        if (res is ApiResult.Unauthorized) onUnauthorized()
        return res
    }

    fun saveOpnameDraftJson(json: String) {
        scope.launch { prefsStore.saveStockOpnameDraftJson(json) }
    }

    fun submitOpnameBatch(
        kodeGudang: String,
        keterangan: String,
        counts: Map<String, Int>,
        onSuccess: () -> Unit
    ) {
        if (counts.isEmpty()) {
            onToast("Belum ada barang yang dihitung untuk disimpan.", true)
            return
        }
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.submitStockOpnameBatch(kodeGudang, keterangan, counts)) {
                is ApiResult.Success -> {
                    prefsStore.saveStockOpnameDraftJson("")
                    _state.update { it.copy(isSubmitting = false) }
                    onToast("Stok opname ${counts.size} barang berhasil disimpan ke server.", false)
                    onAfterStockChanged()
                    onSuccess()
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
            }
        }
    }

    // ─── Inventory: Overview, Gudang Stock, Kartu Stok, Restock, Mutations ───
    fun loadInventoryOverview(catalogItems: List<MasterItemEntity>) {
        scope.launch {
            _state.update { it.copy(isInventorySummaryLoading = true) }
            val summary = repo.fetchInventoryOverview(catalogItems)
            _state.update { it.copy(inventorySummary = summary, isInventorySummaryLoading = false) }
        }
    }

    fun loadGudangStock(
        gudang: String? = null,
        query: String? = null,
        page: Int = 1,
        sort: InventoryStockSort = _state.value.gudangStockSort
    ) {
        scope.launch {
            _state.update {
                it.copy(
                    isGudangStockLoading = true,
                    gudangStockError = null,
                    gudangStockSort = sort
                )
            }
            when (
                val res = repo.fetchGudangStock(
                    gudang = gudang,
                    query = query,
                    page = page,
                    sortBy = sort.sortBy,
                    sortDir = sort.sortDir
                )
            ) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        gudangStock = res.data.rows,
                        gudangStockPage = page,
                        gudangStockHasMore = res.data.hasMore,
                        isGudangStockLoading = false
                    )
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isGudangStockLoading = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> _state.update {
                    it.copy(isGudangStockLoading = false, gudangStockError = res.message)
                }
                is ApiResult.NetworkError -> _state.update {
                    it.copy(isGudangStockLoading = false, gudangStockError = res.message)
                }
            }
        }
    }

    fun loadKartuStok(
        kodeBarang: String,
        page: Int = 1,
        sortDesc: Boolean = _state.value.kartuStokSortDesc
    ) {
        val clean = kodeBarang.trim()
        if (clean.isEmpty()) return
        scope.launch {
            _state.update {
                it.copy(
                    kartuStokCode = clean,
                    kartuStokSortDesc = sortDesc,
                    isKartuStokLoading = true,
                    kartuStokError = null
                )
            }
            when (
                val res = repo.fetchKartuStok(
                    kodeBarang = clean,
                    page = page,
                    sortBy = "tgl_trans",
                    sortDir = if (sortDesc) "desc" else "asc"
                )
            ) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        kartuStokRows = res.data.rows,
                        kartuStokPage = page,
                        kartuStokHasMore = res.data.hasMore,
                        isKartuStokLoading = false
                    )
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isKartuStokLoading = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> _state.update {
                    it.copy(isKartuStokLoading = false, kartuStokError = res.message)
                }
                is ApiResult.NetworkError -> _state.update {
                    it.copy(isKartuStokLoading = false, kartuStokError = res.message)
                }
            }
        }
    }

    fun loadLowStockSuggestions(
        catalogItems: List<MasterItemEntity>,
        supplier: String? = null,
        divisi: String? = null,
        kelompok: String? = null
    ) {
        scope.launch {
            _state.update { it.copy(isLowStockSuggestionsLoading = true, lowStockSuggestionsError = null) }
            when (
                val res = repo.fetchLowStockSuggestions(
                    supplierCodeOrName = supplier,
                    divisi = divisi?.takeIf { it.isNotBlank() && it != "Semua" },
                    kelompok = kelompok?.takeIf { it.isNotBlank() && it != "Semua" }
                )
            ) {
                is ApiResult.Success -> {
                    if (res.data.isNotEmpty()) {
                        _state.update {
                            it.copy(
                                lowStockSuggestions = res.data,
                                lowStockFromServer = true,
                                isLowStockSuggestionsLoading = false
                            )
                        }
                    } else {
                        val fallback = buildLocalRestockSuggestions(catalogItems, supplier, divisi)
                        _state.update {
                            it.copy(
                                lowStockSuggestions = fallback,
                                lowStockFromServer = false,
                                isLowStockSuggestionsLoading = false
                            )
                        }
                    }
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isLowStockSuggestionsLoading = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> {
                    val fallback = buildLocalRestockSuggestions(catalogItems, supplier, divisi)
                    _state.update {
                        it.copy(
                            lowStockSuggestions = fallback,
                            lowStockFromServer = false,
                            isLowStockSuggestionsLoading = false,
                            lowStockSuggestionsError = if (fallback.isEmpty()) "Belum bisa mengambil usulan restok dari server." else "Menampilkan usulan dari data stok tersimpan."
                        )
                    }
                }
            }
        }
    }

    private fun buildLocalRestockSuggestions(
        catalogItems: List<MasterItemEntity>,
        supplier: String?,
        divisi: String?
    ): List<LowStockSuggestionRow> = catalogItems
        .filter { item ->
            StockPolicy.isNeedsReorder(item) &&
                (supplier.isNullOrBlank() || supplier == "Semua" || item.supplier.equals(supplier, true)) &&
                (divisi.isNullOrBlank() || divisi == "Semua" || item.category.equals(divisi, true))
        }
        .sortedBy { it.stock }
        .map { item ->
            LowStockSuggestionRow(
                kodeBarang = item.id,
                namaBarang = item.name,
                satuan = item.unit,
                stokAkhir = item.stock,
                stokMin = item.minStock,
                suggestedQty = StockPolicy.suggestedReorderQty(item),
                hargaBeli = item.cost,
                pemasok = item.supplier.ifBlank { "-" }
            )
        }

    fun loadOpnameWarehouseStock(kodeGudang: String) {
        val code = kodeGudang.substringBefore(" - ").trim()
        if (code.isBlank()) return
        scope.launch {
            _state.update { it.copy(isOpnameWarehouseStockLoading = true) }
            when (val res = repo.fetchGudangStockMap(code)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        opnameWarehouseStockMap = res.data,
                        opnameWarehouseStockCode = code,
                        isOpnameWarehouseStockLoading = false
                    )
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isOpnameWarehouseStockLoading = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> _state.update {
                    it.copy(isOpnameWarehouseStockLoading = false)
                }
            }
        }
    }

    fun submitWarehouseMutation(req: WarehouseMutationRequest, onSuccess: () -> Unit) {
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.submitWarehouseMutation(req)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast("Mutasi antar gudang berhasil diproses.", false)
                    loadGudangStock(page = 1)
                    onAfterStockChanged()
                    onSuccess()
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
            }
        }
    }

    fun loadBranchMutations() {
        scope.launch {
            _state.update { it.copy(isBranchMutationsLoading = true) }
            when (val res = repo.fetchBranchMutations()) {
                is ApiResult.Success -> _state.update {
                    it.copy(branchMutations = res.data, isBranchMutationsLoading = false)
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isBranchMutationsLoading = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> {
                    _state.update { it.copy(isBranchMutationsLoading = false) }
                }
            }
        }
    }

    fun submitBranchMutation(req: BranchMutationRequest, onSuccess: () -> Unit) {
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.submitBranchMutation(req)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast("Mutasi antar cabang berhasil disimpan.", false)
                    loadBranchMutations()
                    onAfterStockChanged()
                    onSuccess()
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
            }
        }
    }

    // ─── Promo & Voucher ─────────────────────────────────────────────────────
    fun loadPromos() {
        scope.launch {
            _state.update { it.copy(isPromoLoading = true) }
            when (val res = repo.fetchPromos()) {
                is ApiResult.Success -> _state.update { it.copy(promos = res.data, isPromoLoading = false) }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isPromoLoading = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> _state.update { it.copy(isPromoLoading = false) }
            }
        }
    }

    fun savePromoQty(req: PromoQtyRequest, onSuccess: () -> Unit) {
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.savePromoQty(req)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast("Promo diskon kuantitas berhasil disimpan.", false)
                    loadPromos()
                    onSuccess()
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
            }
        }
    }

    fun loadVouchers() {
        scope.launch {
            _state.update { it.copy(isVoucherLoading = true) }
            when (val res = repo.fetchVouchers()) {
                is ApiResult.Success -> _state.update { it.copy(vouchers = res.data, isVoucherLoading = false) }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isVoucherLoading = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> _state.update { it.copy(isVoucherLoading = false) }
            }
        }
    }

    fun saveVoucher(req: VoucherRequest, onSuccess: () -> Unit) {
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.saveVoucher(req)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast("Voucher ${req.kodeVoucher} berhasil disimpan.", false)
                    loadVouchers()
                    onSuccess()
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
            }
        }
    }

    // ─── Referensi Master (8 Entitas) ────────────────────────────────────────
    fun loadReferences(type: ReferenceEntityType = _state.value.selectedRefType) {
        scope.launch {
            _state.update { it.copy(selectedRefType = type, isRefLoading = true, refError = null) }
            when (val res = repo.fetchMasterReferences(type)) {
                is ApiResult.Success -> _state.update {
                    it.copy(referenceRows = res.data, isRefLoading = false)
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isRefLoading = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> _state.update {
                    it.copy(isRefLoading = false, refError = res.message)
                }
                is ApiResult.NetworkError -> _state.update {
                    it.copy(isRefLoading = false, refError = res.message)
                }
            }
        }
    }

    fun saveReference(
        type: ReferenceEntityType,
        kode: String,
        nama: String,
        extraDivision: String = "",
        address: String = "",
        fee: Long = 0L,
        onSuccess: () -> Unit
    ) {
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.saveMasterReference(type, kode, nama, extraDivision, address, fee)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast("${type.label} \"$nama\" berhasil disimpan.", false)
                    loadReferences(type)
                    onRefreshLookups()
                    onSuccess()
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
            }
        }
    }

    fun deleteReference(type: ReferenceEntityType, kode: String) {
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.deleteMasterReference(type, kode)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast("${type.label} $kode berhasil dihapus.", false)
                    loadReferences(type)
                    onRefreshLookups()
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
            }
        }
    }

    // ─── Finance / Cash ──────────────────────────────────────────────────────
    fun loadPettyCash(kelompok: String = _state.value.pettyCashGroup) {
        val clean = kelompok.trim().ifBlank { "Kantor" }
        scope.launch {
            _state.update { it.copy(pettyCashGroup = clean, isPettyCashLoading = true) }
            when (val res = repo.fetchPettyCash(clean)) {
                is ApiResult.Success -> _state.update { it.copy(pettyCashRows = res.data, isPettyCashLoading = false) }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isPettyCashLoading = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> _state.update { it.copy(isPettyCashLoading = false) }
            }
        }
    }

    fun savePettyCash(req: PettyCashRequest, onSuccess: () -> Unit) {
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.savePettyCash(req)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast("Transaksi kas ${req.jenis.lowercase()} berhasil dicatat.", false)
                    loadPettyCash(req.kelompok)
                    onSuccess()
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
            }
        }
    }

    fun transferCash(from: String, to: String, nominal: Double, keterangan: String, onSuccess: () -> Unit) {
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.transferCash(from, to, nominal, keterangan)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast("Transfer kas dari $from ke $to berhasil dicatat.", false)
                    loadPettyCash(_state.value.pettyCashGroup)
                    onSuccess()
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
            }
        }
    }

    fun loadShifts() {
        scope.launch {
            _state.update { it.copy(isShiftsLoading = true) }
            when (val res = repo.fetchShifts()) {
                is ApiResult.Success -> _state.update { it.copy(shifts = res.data, isShiftsLoading = false) }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isShiftsLoading = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> _state.update { it.copy(isShiftsLoading = false) }
            }
        }
    }

    fun openShift(saldoAwal: Double, catatan: String, onSuccess: () -> Unit) {
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.openShift(saldoAwal, catatan)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast("Shift kasir berhasil dibuka.", false)
                    loadShifts()
                    onSuccess()
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
            }
        }
    }

    fun closeShift(tid: String, req: CloseShiftRequest, onSuccess: () -> Unit) {
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.closeShift(tid, req)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast("Shift kasir #$tid berhasil ditutup.", false)
                    loadShifts()
                    onSuccess()
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
            }
        }
    }

    fun loadDeposits() {
        scope.launch {
            _state.update { it.copy(isDepositsLoading = true) }
            when (val res = repo.fetchDeposits()) {
                is ApiResult.Success -> _state.update { it.copy(deposits = res.data, isDepositsLoading = false) }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isDepositsLoading = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> _state.update { it.copy(isDepositsLoading = false) }
            }
        }
    }

    fun saveDeposit(req: SetoranKasirRequest, onSuccess: () -> Unit) {
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.saveDeposit(req)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast("Setoran kasir berhasil disimpan.", false)
                    loadDeposits()
                    onSuccess()
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
            }
        }
    }

    // ─── Admin: Users, Menus, Store Settings, Logs, Backups, Period ──────────
    fun loadAdminUsers() {
        scope.launch {
            _state.update { it.copy(isAdminUsersLoading = true) }
            when (val res = repo.fetchAdminUsers()) {
                is ApiResult.Success -> _state.update { it.copy(adminUsers = res.data, isAdminUsersLoading = false) }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isAdminUsersLoading = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> _state.update { it.copy(isAdminUsersLoading = false) }
            }
        }
    }

    fun saveAdminUser(req: UserCreateUpdateRequest, onSuccess: () -> Unit) {
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.saveAdminUser(req)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast("Pengguna ${req.usrId} berhasil disimpan.", false)
                    loadAdminUsers()
                    onSuccess()
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
            }
        }
    }

    fun deactivateAdminUser(usrId: String, onSuccess: () -> Unit) {
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.deactivateAdminUser(usrId)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast("Pengguna $usrId dinonaktifkan.", false)
                    loadAdminUsers()
                    onSuccess()
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
            }
        }
    }

    suspend fun fetchUserMenus(usrId: String): List<AdminMenuEntry>? {
        return when (val res = repo.fetchAdminUserMenus(usrId)) {
            is ApiResult.Success -> res.data
            is ApiResult.Unauthorized -> {
                onUnauthorized()
                null
            }
            else -> null
        }
    }

    fun saveUserMenus(usrId: String, entries: List<AdminMenuEntry>, onSuccess: () -> Unit) {
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.saveAdminUserMenus(usrId, entries)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast("Hak akses menu $usrId disimpan.", false)
                    onSuccess()
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
            }
        }
    }

    fun loadStoreSettings() {
        scope.launch {
            _state.update { it.copy(isStoreSettingsLoading = true) }
            when (val res = repo.fetchStoreSettings()) {
                is ApiResult.Success -> _state.update { it.copy(storeSettings = res.data, isStoreSettingsLoading = false) }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isStoreSettingsLoading = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> _state.update { it.copy(isStoreSettingsLoading = false) }
            }
        }
    }

    fun saveStoreSettings(settings: ServerStoreSettings) {
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.saveStoreSettings(settings)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(storeSettings = settings, isSubmitting = false) }
                    onToast("Profil toko & pengaturan server disimpan.", false)
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
            }
        }
    }

    fun loadAuditLogs(
        query: String = _state.value.auditLogsQuery,
        page: Int = 1,
        sortDesc: Boolean = _state.value.auditLogsSortDesc
    ) {
        scope.launch {
            _state.update {
                it.copy(
                    isAuditLogsLoading = true,
                    auditLogsQuery = query,
                    auditLogsSortDesc = sortDesc
                )
            }
            when (val res = repo.fetchAdminLogs(query = query, page = page, sortDesc = sortDesc)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        auditLogs = res.data.rows,
                        auditLogsPage = page,
                        auditLogsHasMore = res.data.hasMore,
                        isAuditLogsLoading = false
                    )
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isAuditLogsLoading = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> _state.update { it.copy(isAuditLogsLoading = false) }
            }
        }
    }

    fun loadBackups() {
        scope.launch {
            _state.update { it.copy(isBackupsLoading = true) }
            when (val res = repo.fetchAdminBackups()) {
                is ApiResult.Success -> _state.update { it.copy(backups = res.data, isBackupsLoading = false) }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isBackupsLoading = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> _state.update { it.copy(isBackupsLoading = false) }
            }
        }
    }

    fun runBackup() {
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.runAdminBackup()) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast("Backup database server berhasil dibuat.", false)
                    loadBackups()
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
            }
        }
    }

    fun closePeriod(kodePeriode: String, onSuccess: () -> Unit) {
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.closeAdminPeriod(kodePeriode)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast("Tutup periode $kodePeriode berhasil dijalankan.", false)
                    onSuccess()
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
            }
        }
    }

    fun recalcKartuStok(onSuccess: () -> Unit) {
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.recalcKartuStok()) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast("Rekalkulasi kartu stok selesai dijalankan.", false)
                    onAfterStockChanged()
                    onSuccess()
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast(res.message, true)
                }
            }
        }
    }

    // ─── Admin Excel 8-Sheet Export / Template / Import ──────────────────────
    fun loadExcelMetadata(force: Boolean = false) {
        if (!force && _state.value.excelMetadataLoaded) return
        scope.launch {
            _state.update { it.copy(isExcelMetadataLoading = true, excelMetadataError = null) }
            when (val res = repo.fetchAdminExcelMetadata()) {
                is ApiResult.Success -> {
                    val allNames = res.data.sheets.map { it.name }.toSet()
                    _state.update { cur ->
                        cur.copy(
                            excelMetadata = res.data,
                            excelMetadataLoaded = true,
                            isExcelMetadataLoading = false,
                            excelMetadataError = null,
                            excelFormat = if (cur.excelFormat in res.data.supportedFormats) {
                                cur.excelFormat
                            } else {
                                res.data.supportedFormats.firstOrNull() ?: "xlsx"
                            },
                            excelExportSelectedSheets = cur.excelExportSelectedSheets.intersect(allNames),
                            excelImportSelectedSheets = cur.excelImportSelectedSheets.intersect(allNames)
                        )
                    }
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isExcelMetadataLoading = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update {
                        it.copy(
                            isExcelMetadataLoading = false,
                            excelMetadataError = res.message
                        )
                    }
                }
                is ApiResult.NetworkError -> {
                    _state.update {
                        it.copy(
                            isExcelMetadataLoading = false,
                            excelMetadataError = res.message
                        )
                    }
                }
            }
        }
    }

    fun setExcelFormat(format: String) {
        _state.update { it.copy(excelFormat = ExcelTransferRules.normalizeFormat(format)) }
    }

    fun setExcelExportAllSheets(all: Boolean) {
        _state.update { cur ->
            cur.copy(
                excelExportAllSheets = all,
                excelExportSelectedSheets = if (all) emptySet() else cur.excelExportSelectedSheets
            )
        }
    }

    fun toggleExcelExportSheet(sheetName: String) {
        _state.update { cur ->
            val next = cur.excelExportSelectedSheets.toMutableSet()
            if (!next.add(sheetName)) next.remove(sheetName)
            cur.copy(
                excelExportAllSheets = false,
                excelExportSelectedSheets = next
            )
        }
    }

    fun setExcelIncludeInactive(include: Boolean) {
        _state.update { it.copy(excelIncludeInactive = include) }
    }

    fun downloadExcel(context: Context, kind: ExcelTransferKind) {
        val cur = _state.value
        if (cur.isExcelDownloading) return
        val allNames = cur.excelMetadata.sheets.map { it.name }
        val sheetsParam = if (cur.excelExportAllSheets) {
            "all"
        } else {
            ExcelTransferRules.buildSheetsQueryParam(cur.excelExportSelectedSheets, allNames)
        }
        if (sheetsParam.isBlank()) {
            onToast("Pilih minimal satu sheet sebelum mengunduh.", true)
            return
        }
        scope.launch {
            _state.update {
                it.copy(
                    isExcelDownloading = true,
                    excelDownloadingKind = kind,
                    excelDownloadError = null
                )
            }
            val appCtx = context.applicationContext
            when (
                val res = repo.downloadAdminExcel(
                    kind = kind,
                    sheets = sheetsParam,
                    format = cur.excelFormat,
                    includeInactive = if (kind == ExcelTransferKind.EXPORT) cur.excelIncludeInactive else false,
                    targetDir = ExcelFileHelper.reportsCacheDir(appCtx)
                )
            ) {
                is ApiResult.Success -> {
                    val saved = ExcelFileHelper.saveToDownloadsAndBuildMeta(
                        context = appCtx,
                        kind = kind,
                        cacheFile = res.data.file,
                        fileName = res.data.fileName,
                        mimeType = res.data.mimeType
                    )
                    _state.update {
                        it.copy(
                            isExcelDownloading = false,
                            excelDownloadingKind = null,
                            excelLastSavedFile = saved,
                            excelDownloadError = null
                        )
                    }
                    onToast("${kind.label} tersimpan di Downloads: ${saved.fileName}", false)
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isExcelDownloading = false, excelDownloadingKind = null) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update {
                        it.copy(
                            isExcelDownloading = false,
                            excelDownloadingKind = null,
                            excelDownloadError = res.message
                        )
                    }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update {
                        it.copy(
                            isExcelDownloading = false,
                            excelDownloadingKind = null,
                            excelDownloadError = res.message
                        )
                    }
                    onToast(res.message, true)
                }
            }
        }
    }

    fun selectExcelImportFile(context: Context, uri: Uri) {
        scope.launch {
            _state.update {
                it.copy(
                    excelImportError = null,
                    excelImportPreview = null,
                    excelLastCommittedResult = null
                )
            }
            val result = ExcelFileHelper.copySelectedImportFile(context.applicationContext, uri)
            result.onSuccess { selected ->
                _state.update {
                    it.copy(
                        excelSelectedImportFile = selected,
                        excelImportError = null,
                        excelImportPreview = null,
                        excelLastCommittedResult = null
                    )
                }
                onToast("File siap divalidasi: ${selected.fileName}", false)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "File Excel tidak valid."
                _state.update {
                    it.copy(
                        excelSelectedImportFile = null,
                        excelImportError = msg,
                        excelImportPreview = null
                    )
                }
                onToast(msg, true)
            }
        }
    }

    fun clearExcelImportFile(context: Context) {
        ExcelFileHelper.clearImportCache(context.applicationContext)
        _state.update {
            it.copy(
                excelSelectedImportFile = null,
                excelImportPreview = null,
                excelLastCommittedResult = null,
                excelImportError = null
            )
        }
    }

    fun setExcelImportAllSheets(all: Boolean) {
        _state.update { cur ->
            cur.copy(
                excelImportAllSheets = all,
                excelImportSelectedSheets = if (all) emptySet() else cur.excelImportSelectedSheets,
                excelImportPreview = null,
                excelLastCommittedResult = null
            )
        }
    }

    fun toggleExcelImportSheet(sheetName: String) {
        _state.update { cur ->
            val next = cur.excelImportSelectedSheets.toMutableSet()
            if (!next.add(sheetName)) next.remove(sheetName)
            cur.copy(
                excelImportAllSheets = false,
                excelImportSelectedSheets = next,
                excelImportPreview = null,
                excelLastCommittedResult = null
            )
        }
    }

    fun setExcelUpdateExisting(enabled: Boolean) {
        _state.update {
            it.copy(
                excelUpdateExisting = enabled,
                excelImportPreview = null,
                excelLastCommittedResult = null
            )
        }
    }

    fun setExcelUpdateStock(enabled: Boolean) {
        _state.update {
            it.copy(
                excelUpdateStock = enabled,
                excelImportPreview = null,
                excelLastCommittedResult = null
            )
        }
    }

    private fun resolveImportSheetsParam(cur: OperationalUiState): String {
        val allNames = cur.excelMetadata.sheets.map { it.name }
        return if (cur.excelImportAllSheets) {
            "all"
        } else {
            ExcelTransferRules.buildSheetsQueryParam(cur.excelImportSelectedSheets, allNames)
        }
    }

    fun runExcelDryRunImport() {
        val cur = _state.value
        val selected = cur.excelSelectedImportFile
        if (selected == null) {
            onToast("Pilih file Excel (.xlsx / .xls) terlebih dahulu.", true)
            return
        }
        val sheetsParam = resolveImportSheetsParam(cur)
        if (sheetsParam.isBlank()) {
            onToast("Pilih minimal satu sheet untuk divalidasi.", true)
            return
        }
        val cacheFile = File(selected.cacheFilePath)
        if (!cacheFile.exists()) {
            _state.update {
                it.copy(
                    excelSelectedImportFile = null,
                    excelImportPreview = null,
                    excelImportError = "File sementara sudah tidak tersedia. Pilih ulang file Excel."
                )
            }
            return
        }
        scope.launch {
            _state.update {
                it.copy(
                    isExcelImporting = true,
                    excelImportPhaseLabel = "Memvalidasi isi workbook (dry-run)...",
                    excelImportError = null,
                    excelLastCommittedResult = null
                )
            }
            when (
                val res = repo.importAdminExcel(
                    file = cacheFile,
                    fileName = selected.fileName,
                    format = selected.extension,
                    dryRun = true,
                    sheets = sheetsParam,
                    updateExisting = cur.excelUpdateExisting,
                    updateStock = cur.excelUpdateStock
                )
            ) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            isExcelImporting = false,
                            excelImportPhaseLabel = null,
                            excelImportPreview = res.data,
                            excelImportError = null
                        )
                    }
                    if (res.data.totalErrors > 0) {
                        onToast("Ditemukan ${res.data.totalErrors} error. Impor diblokir sampai error nol.", true)
                    } else if (res.data.totalRows == 0) {
                        onToast("Workbook tidak berisi baris data yang dapat diimpor.", true)
                    } else {
                        onToast("Validasi lolos tanpa error. Siap diterapkan ke server.", false)
                    }
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isExcelImporting = false, excelImportPhaseLabel = null) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update {
                        it.copy(
                            isExcelImporting = false,
                            excelImportPhaseLabel = null,
                            excelImportPreview = null,
                            excelImportError = res.message
                        )
                    }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update {
                        it.copy(
                            isExcelImporting = false,
                            excelImportPhaseLabel = null,
                            excelImportPreview = null,
                            excelImportError = res.message
                        )
                    }
                    onToast(res.message, true)
                }
            }
        }
    }

    fun commitExcelImport(context: Context) {
        val cur = _state.value
        if (!ExcelTransferRules.canCommitImport(cur.excelImportPreview, cur.isExcelImporting)) {
            onToast("Jalankan pratinjau tanpa error terlebih dahulu sebelum menerapkan impor.", true)
            return
        }
        val selected = cur.excelSelectedImportFile ?: return
        val sheetsParam = resolveImportSheetsParam(cur)
        if (sheetsParam.isBlank()) return
        val cacheFile = File(selected.cacheFilePath)
        if (!cacheFile.exists()) {
            _state.update {
                it.copy(
                    excelSelectedImportFile = null,
                    excelImportPreview = null,
                    excelImportError = "File sementara sudah tidak tersedia. Pilih ulang file Excel."
                )
            }
            return
        }
        scope.launch {
            _state.update {
                it.copy(
                    isExcelImporting = true,
                    excelImportPhaseLabel = "Menyimpan data master ke database server...",
                    excelImportError = null
                )
            }
            when (
                val res = repo.importAdminExcel(
                    file = cacheFile,
                    fileName = selected.fileName,
                    format = selected.extension,
                    dryRun = false,
                    sheets = sheetsParam,
                    updateExisting = cur.excelUpdateExisting,
                    updateStock = cur.excelUpdateStock
                )
            ) {
                is ApiResult.Success -> {
                    ExcelFileHelper.clearImportCache(context.applicationContext)
                    _state.update {
                        it.copy(
                            isExcelImporting = false,
                            excelImportPhaseLabel = null,
                            excelImportPreview = null,
                            excelSelectedImportFile = null,
                            excelLastCommittedResult = res.data,
                            excelImportError = null
                        )
                    }
                    val totalChanged = res.data.totalInserted + res.data.totalUpdated
                    onToast("Impor selesai: $totalChanged data diproses. Menyinkronkan katalog...", false)
                    onRefreshLookups()
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isExcelImporting = false, excelImportPhaseLabel = null) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> {
                    _state.update {
                        it.copy(
                            isExcelImporting = false,
                            excelImportPhaseLabel = null,
                            excelImportError = res.message
                        )
                    }
                    onToast(res.message, true)
                }
                is ApiResult.NetworkError -> {
                    _state.update {
                        it.copy(
                            isExcelImporting = false,
                            excelImportPhaseLabel = null,
                            excelImportError = res.message
                        )
                    }
                    onToast(res.message, true)
                }
            }
        }
    }
}
