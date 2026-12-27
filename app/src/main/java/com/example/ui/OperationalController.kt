package com.example.ui

import com.example.data.AppPreferencesStore
import com.example.data.GudangStockCacheEntity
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
import com.example.data.api.CartPromoResult
import com.example.data.api.CashDepositRow
import com.example.data.api.CashDepositSummary
import com.example.data.api.CashReportReceiptPayload
import com.example.data.api.CustomerMemberStatus
import com.example.data.api.GudangStockRow
import com.example.data.api.InventoryOverviewSummary
import com.example.data.api.InventoryStockSort
import com.example.data.api.KartuStokRow
import com.example.data.api.LowStockSuggestionRow
import com.example.data.api.ThermalReceiptPayload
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
import com.example.data.api.UnitConversionRow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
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
    val gudangStockFromServer: Boolean = true,
    val gudangStockSort: InventoryStockSort = InventoryStockSort.NAME_ASC,
    val isGudangStockLoading: Boolean = false,
    val isGudangStockLoadingMore: Boolean = false,
    val gudangStockError: String? = null,
    val gudangStockCache: List<GudangStockCacheEntity> = emptyList(),
    val isGudangBgSyncing: Boolean = false,
    val gudangBgSyncLoadedCount: Int = 0,
    val gudangBgSyncPage: Int = 0,
    val gudangBgSyncCompleted: Boolean = false,
    val gudangBgSyncLastSyncedAtMs: Long = 0L,
    val gudangBgSyncError: String? = null,

    val kartuStokCode: String = "",
    val kartuStokRows: List<KartuStokRow> = emptyList(),
    val kartuStokPage: Int = 1,
    val kartuStokHasMore: Boolean = false,
    val kartuStokSortDesc: Boolean = true,
    val isKartuStokLoading: Boolean = false,
    val isKartuStokLoadingMore: Boolean = false,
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
    val deposits: List<CashDepositRow> = emptyList(),
    val isDepositsLoading: Boolean = false,
    val activeDeposit: CashDepositRow? = null,
    val isActiveDepositLoading: Boolean = false,
    val activeDepositSummary: CashDepositSummary? = null,
    val isDepositSummaryLoading: Boolean = false,
    val depositSummaryError: String? = null,
    val depositReceiptPayload: CashReportReceiptPayload? = null,
    val isDepositReceiptLoading: Boolean = false,
    val depositReceiptError: String? = null,

    // Sale Thermal Receipt Preview
    val saleReceiptPayload: ThermalReceiptPayload? = null,
    val isSaleReceiptLoading: Boolean = false,
    val saleReceiptError: String? = null,

    // Customer Member Status & Renew
    val customerMemberStatus: CustomerMemberStatus? = null,
    val isCustomerStatusLoading: Boolean = false,
    val customerStatusError: String? = null,
    val isRenewingMember: Boolean = false,

    // Supervisor Override Gate (khusus non-Administrator)
    val supervisorPrompt: SupervisorOverridePrompt? = null,
    val isVerifyingSupervisor: Boolean = false,
    val supervisorError: String? = null,
    val lastSupervisorName: String? = null,

    // Multi-Unit & Promo Simulator
    val simScannedProduct: ScannedProductResult? = null,
    val isSimScanLoading: Boolean = false,
    val simScanError: String? = null,
    val simCartPromo: CartPromoResult? = null,
    val isSimCartPromoLoading: Boolean = false,
    val simCartPromoError: String? = null,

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

    // P2 BackOffice extensions (Consignments, History, Reports)
    val p2: OperationalP2State = OperationalP2State(),

    // Global busy flag for operational mutations
    val isSubmitting: Boolean = false
)

data class SupervisorOverridePrompt(
    val actionLabel: String,
    val description: String = "",
    val onAuthorized: (supervisorName: String) -> Unit
)

/**
 * Controller state terpadu untuk semua modul operasional di bawah menu "Lainnya"
 * (Stok Opname Berjalan, Inventori, Promo & Voucher, Referensi Master, Keuangan, Admin).
 */
class OperationalController(
    internal val scope: CoroutineScope,
    internal val repo: OperationalRepository,
    private val prefsStore: AppPreferencesStore,
    internal val onToast: (String, Boolean) -> Unit,
    internal val onUnauthorized: () -> Unit,
    internal val onAfterStockChanged: () -> Unit,
    internal val onRefreshLookups: () -> Unit
) {
    private val _state = MutableStateFlow(OperationalUiState())
    val state: StateFlow<OperationalUiState> = _state.asStateFlow()

    private var gudangBgSyncJob: Job? = null
    private var lastItemsVersionForStockSync: String? = null

    init {
        scope.launch {
            repo.observeGudangStockCache()
                .flowOn(Dispatchers.Default)
                .collect { cached ->
                    val maxTs = cached.maxOfOrNull { it.updatedAtMillis } ?: 0L
                    _state.update {
                        it.copy(
                            gudangStockCache = cached,
                            gudangBgSyncLastSyncedAtMs = if (maxTs > 0L) maxTs else it.gudangBgSyncLastSyncedAtMs
                        )
                    }
                }
        }
    }

    internal val currentState: OperationalUiState
        get() = _state.value

    internal fun updateState(transform: (OperationalUiState) -> OperationalUiState) {
        _state.update(transform)
    }

    fun resetOnLogout() {
        gudangBgSyncJob?.cancel()
        gudangBgSyncJob = null
        lastItemsVersionForStockSync = null
        _state.value = OperationalUiState()
    }

    /**
     * Menjalankan sinkronisasi penuh stok per gudang secara bertahap di latar belakang
     * ke cache lokal Room. Daftar utama tidak pernah terblokir karena langsung memakai
     * Master lokal + cache gudang yang sudah ada.
     */
    fun ensureGudangStockFullSync(
        force: Boolean = false,
        itemsVersion: String? = null
    ) {
        val current = _state.value
        if (!force && gudangBgSyncJob?.isActive == true) return
        val cacheAgeMs = System.currentTimeMillis() - current.gudangBgSyncLastSyncedAtMs
        val isFresh = current.gudangStockCache.isNotEmpty() &&
            cacheAgeMs in 0L..GUDANG_CACHE_FRESH_MS &&
            (itemsVersion == null || itemsVersion == lastItemsVersionForStockSync)
        if (!force && isFresh) return

        gudangBgSyncJob?.cancel()
        gudangBgSyncJob = scope.launch {
            _state.update {
                it.copy(
                    isGudangBgSyncing = true,
                    gudangBgSyncLoadedCount = 0,
                    gudangBgSyncPage = 0,
                    gudangBgSyncError = null
                )
            }
            when (
                val res = repo.syncAllGudangStockToCache(
                    pageSize = GUDANG_SYNC_BATCH_SIZE,
                    maxPages = GUDANG_SYNC_MAX_PAGES,
                    onProgress = { loaded, page, _ ->
                        _state.update {
                            it.copy(
                                gudangBgSyncLoadedCount = loaded,
                                gudangBgSyncPage = page
                            )
                        }
                    }
                )
            ) {
                is ApiResult.Success -> {
                    lastItemsVersionForStockSync = itemsVersion ?: lastItemsVersionForStockSync
                    val now = System.currentTimeMillis()
                    _state.update {
                        it.copy(
                            isGudangBgSyncing = false,
                            gudangBgSyncCompleted = true,
                            gudangBgSyncLastSyncedAtMs = now,
                            gudangBgSyncError = null,
                            gudangStockFromServer = res.data > 0 || it.gudangStockCache.isNotEmpty()
                        )
                    }
                }
                is ApiResult.Unauthorized -> {
                    _state.update { it.copy(isGudangBgSyncing = false) }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> _state.update {
                    it.copy(
                        isGudangBgSyncing = false,
                        gudangBgSyncError = res.message
                    )
                }
                is ApiResult.NetworkError -> _state.update {
                    it.copy(
                        isGudangBgSyncing = false,
                        gudangBgSyncError = res.message
                    )
                }
            }
        }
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
        referenceStockMap: Map<String, Int> = emptyMap(),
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
                    val fallbackWhMap = _state.value.opnameWarehouseStockMap
                    val comparable = counts.entries.filter { (code, _) ->
                        val key = code.uppercase()
                        key in referenceStockMap || code in referenceStockMap || key in fallbackWhMap
                    }
                    val accuracyPct = if (comparable.isNotEmpty()) {
                        val matched = comparable.count { (code, qty) ->
                            val key = code.uppercase()
                            val expected = referenceStockMap[key] ?: referenceStockMap[code] ?: fallbackWhMap[key]
                            expected != null && qty == expected
                        }
                        ((matched * 100) / comparable.size).coerceIn(0, 100)
                    } else {
                        null
                    }
                    if (accuracyPct != null) {
                        prefsStore.saveLastOpnameAccuracy(accuracyPct, counts.size)
                    }
                    _state.update { cur ->
                        cur.copy(
                            isSubmitting = false,
                            inventorySummary = if (accuracyPct != null) {
                                cur.inventorySummary?.copy(
                                    lastOpnameAccuracyPercent = accuracyPct,
                                    lastOpnameCountedCount = counts.size
                                )
                            } else {
                                cur.inventorySummary
                            }
                        )
                    }
                    val accSuffix = accuracyPct?.let { " • Akurasi $it%" }.orEmpty()
                    onToast("Stok opname ${counts.size} barang berhasil disimpan ke server$accSuffix.", false)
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
            val prefs = runCatching { prefsStore.preferences.first() }.getOrNull()
            val summary = repo.fetchInventoryOverview(
                catalogItems = catalogItems,
                lastOpnameAccuracyPercent = prefs?.lastOpnameAccuracyPercent,
                lastOpnameCountedCount = prefs?.lastOpnameCountedCount ?: 0
            )
            _state.update { it.copy(inventorySummary = summary, isInventorySummaryLoading = false) }
        }
    }

    fun submitQuickStockAdjustment(
        kodeGudang: String,
        kodeBarang: String,
        stokFisik: Int,
        alasan: String,
        catatan: String,
        onSuccess: () -> Unit
    ) {
        if (alasan.isBlank()) {
            onToast("Pilih alasan koreksi stok terlebih dahulu.", true)
            return
        }
        scope.launch {
            _state.update { it.copy(isSubmitting = true) }
            when (val res = repo.submitQuickStockAdjustment(kodeGudang, kodeBarang, stokFisik, alasan, catatan)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isSubmitting = false) }
                    onToast("Koreksi stok $kodeBarang ($alasan) berhasil disimpan.", false)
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

    suspend fun loadItemUnitConversions(kodeBarang: String): List<UnitConversionRow> {
        val clean = kodeBarang.trim()
        if (clean.isEmpty()) return emptyList()
        return when (val res = repo.fetchItemAdvancedDetail(clean)) {
            is ApiResult.Success -> res.data.units
            is ApiResult.Unauthorized -> {
                onUnauthorized()
                emptyList()
            }
            else -> emptyList()
        }
    }

    fun exportInventorySpreadsheet(context: Context, format: String) {
        if (_state.value.isExcelDownloading) return
        val normalized = ExcelTransferRules.normalizeFormat(format)
        scope.launch {
            _state.update {
                it.copy(
                    isExcelDownloading = true,
                    excelDownloadingKind = ExcelTransferKind.EXPORT,
                    excelDownloadError = null
                )
            }
            val appCtx = context.applicationContext
            when (
                val res = repo.downloadAdminExcel(
                    kind = ExcelTransferKind.EXPORT,
                    sheets = "barang",
                    format = normalized,
                    includeInactive = false,
                    targetDir = ExcelFileHelper.reportsCacheDir(appCtx)
                )
            ) {
                is ApiResult.Success -> {
                    val saved = ExcelFileHelper.saveToDownloadsAndBuildMeta(
                        context = appCtx,
                        kind = ExcelTransferKind.EXPORT,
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
                    onToast("Data inventori tersimpan di Downloads: ${saved.fileName}", false)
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

    fun loadGudangStock(
        gudang: String? = null,
        query: String? = null,
        page: Int = 1,
        sort: InventoryStockSort = _state.value.gudangStockSort,
        append: Boolean = false
    ) {
        val current = _state.value
        if (append && (!current.gudangStockHasMore || current.isGudangStockLoadingMore || current.isGudangStockLoading)) {
            return
        }
        scope.launch {
            _state.update {
                if (append) {
                    it.copy(isGudangStockLoadingMore = true, gudangStockError = null)
                } else {
                    it.copy(
                        isGudangStockLoading = true,
                        isGudangStockLoadingMore = false,
                        gudangStockError = null,
                        gudangStockSort = sort
                    )
                }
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
                is ApiResult.Success -> _state.update { state ->
                    val mergedRows = if (append) {
                        (state.gudangStock + res.data.rows).distinctBy { "${it.kodeBarang.uppercase()}|${it.kodeGudang.uppercase()}" }
                    } else {
                        res.data.rows
                    }
                    val serverEmpty = !append && res.data.rows.isEmpty() && query.isNullOrBlank()
                    state.copy(
                        gudangStock = mergedRows,
                        gudangStockPage = page,
                        gudangStockHasMore = res.data.hasMore && res.data.rows.isNotEmpty(),
                        gudangStockFromServer = !serverEmpty,
                        isGudangStockLoading = false,
                        isGudangStockLoadingMore = false,
                        gudangStockError = if (serverEmpty) {
                            "Data stok gudang di server belum tersedia."
                        } else {
                            null
                        }
                    )
                }
                is ApiResult.Unauthorized -> {
                    _state.update {
                        it.copy(isGudangStockLoading = false, isGudangStockLoadingMore = false)
                    }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> _state.update {
                    it.copy(
                        isGudangStockLoading = false,
                        isGudangStockLoadingMore = false,
                        gudangStockFromServer = if (append) it.gudangStockFromServer else false,
                        gudangStockError = res.message
                    )
                }
                is ApiResult.NetworkError -> _state.update {
                    it.copy(
                        isGudangStockLoading = false,
                        isGudangStockLoadingMore = false,
                        gudangStockFromServer = if (append) it.gudangStockFromServer else false,
                        gudangStockError = res.message
                    )
                }
            }
        }
    }

    fun loadKartuStok(
        kodeBarang: String,
        page: Int = 1,
        sortDesc: Boolean = _state.value.kartuStokSortDesc,
        append: Boolean = false
    ) {
        val clean = kodeBarang.trim()
        if (clean.isEmpty()) return
        val current = _state.value
        if (append && (!current.kartuStokHasMore || current.isKartuStokLoadingMore || current.isKartuStokLoading)) {
            return
        }
        scope.launch {
            _state.update {
                if (append) {
                    it.copy(isKartuStokLoadingMore = true, kartuStokError = null)
                } else {
                    it.copy(
                        kartuStokCode = clean,
                        kartuStokSortDesc = sortDesc,
                        isKartuStokLoading = true,
                        isKartuStokLoadingMore = false,
                        kartuStokError = null
                    )
                }
            }
            when (
                val res = repo.fetchKartuStok(
                    kodeBarang = clean,
                    page = page,
                    sortBy = "tgl_trans",
                    sortDir = if (sortDesc) "desc" else "asc"
                )
            ) {
                is ApiResult.Success -> _state.update { state ->
                    val mergedRows = if (append) {
                        (state.kartuStokRows + res.data.rows).distinctBy {
                            "${it.tanggal}|${it.noTrans}|${it.periodeAtauJenis}|${it.masuk}|${it.keluar}|${it.saldoAkhir}"
                        }
                    } else {
                        res.data.rows
                    }
                    state.copy(
                        kartuStokRows = mergedRows,
                        kartuStokPage = page,
                        kartuStokHasMore = res.data.hasMore && res.data.rows.isNotEmpty(),
                        isKartuStokLoading = false,
                        isKartuStokLoadingMore = false
                    )
                }
                is ApiResult.Unauthorized -> {
                    _state.update {
                        it.copy(isKartuStokLoading = false, isKartuStokLoadingMore = false)
                    }
                    onUnauthorized()
                }
                is ApiResult.HttpError -> _state.update {
                    it.copy(
                        isKartuStokLoading = false,
                        isKartuStokLoadingMore = false,
                        kartuStokError = res.message
                    )
                }
                is ApiResult.NetworkError -> _state.update {
                    it.copy(
                        isKartuStokLoading = false,
                        isKartuStokLoadingMore = false,
                        kartuStokError = res.message
                    )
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
                    ensureGudangStockFullSync(force = true)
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

    // ─── Finance / Cash (delegated to OperationalFinanceControllerDelegate.kt) ───
    fun loadPettyCash(kelompok: String = _state.value.pettyCashGroup) = loadPettyCashImpl(kelompok)
    fun savePettyCash(req: PettyCashRequest, onSuccess: () -> Unit) = savePettyCashImpl(req, onSuccess)
    fun transferCash(from: String, to: String, nominal: Double, keterangan: String, onSuccess: () -> Unit) =
        transferCashImpl(from, to, nominal, keterangan, onSuccess)
    fun loadDeposits() = loadDepositsImpl()
    fun loadActiveDeposit() = loadActiveDepositImpl()
    fun loadDepositReceipt(noTrans: String) = loadDepositReceiptImpl(noTrans)
    fun clearDepositReceipt() = clearDepositReceiptImpl()
    fun loadSaleReceipt(noTrans: String) = loadSaleReceiptImpl(noTrans)
    fun clearSaleReceipt() = clearSaleReceiptImpl()
    fun loadCustomerStatus(kode: String) = loadCustomerStatusImpl(kode)
    fun clearCustomerStatus() = clearCustomerStatusImpl()
    fun renewCustomerMember(kode: String, months: Int = 12, onSuccess: () -> Unit = {}) =
        renewCustomerMemberImpl(kode, months, onSuccess)
    fun requireSupervisorOrRun(
        isAdmin: Boolean,
        actionLabel: String,
        description: String = "",
        onAuthorized: () -> Unit
    ) = requireSupervisorOrRunImpl(isAdmin, actionLabel, description, onAuthorized)
    fun submitSupervisorVerification(usrId: String, password: String) =
        submitSupervisorVerificationImpl(usrId, password)
    fun dismissSupervisorPrompt() = dismissSupervisorPromptImpl()
    fun openDeposit(saldoAwal: Double, keterangan: String, onSuccess: () -> Unit) =
        openDepositImpl(saldoAwal, keterangan, onSuccess)
    fun loadDepositSummary(noTrans: String) = loadDepositSummaryImpl(noTrans)
    fun clearDepositSummary() = clearDepositSummaryImpl()
    fun simulateScanProduct(code: String) = simulateScanProductImpl(code)
    fun simulateCartPromo(totalBelanja: Long) = simulateCartPromoImpl(totalBelanja)
    fun saveDeposit(req: SetoranKasirRequest, onSuccess: () -> Unit) = saveDepositImpl(req, onSuccess)

    // ─── Admin & Excel 8-Sheet (delegated to OperationalAdminExcelControllerDelegate.kt) ───
    fun loadAdminUsers() = loadAdminUsersImpl()
    fun saveAdminUser(req: UserCreateUpdateRequest, onSuccess: () -> Unit) = saveAdminUserImpl(req, onSuccess)
    fun deactivateAdminUser(usrId: String, onSuccess: () -> Unit) = deactivateAdminUserImpl(usrId, onSuccess)
    suspend fun fetchUserMenus(usrId: String): List<AdminMenuEntry>? = fetchUserMenusImpl(usrId)
    fun saveUserMenus(usrId: String, entries: List<AdminMenuEntry>, onSuccess: () -> Unit) =
        saveUserMenusImpl(usrId, entries, onSuccess)
    fun loadStoreSettings() = loadStoreSettingsImpl()
    fun saveStoreSettings(settings: ServerStoreSettings) = saveStoreSettingsImpl(settings)
    fun loadAuditLogs(
        query: String = _state.value.auditLogsQuery,
        page: Int = 1,
        sortDesc: Boolean = _state.value.auditLogsSortDesc
    ) = loadAuditLogsImpl(query, page, sortDesc)
    fun loadBackups() = loadBackupsImpl()
    fun runBackup() = runBackupImpl()
    fun closePeriod(kodePeriode: String, onSuccess: () -> Unit) = closePeriodImpl(kodePeriode, onSuccess)
    fun recalcKartuStok(onSuccess: () -> Unit) = recalcKartuStokImpl(onSuccess)
    fun loadExcelMetadata(force: Boolean = false) = loadExcelMetadataImpl(force)
    fun setExcelFormat(format: String) = setExcelFormatImpl(format)
    fun setExcelExportAllSheets(all: Boolean) = setExcelExportAllSheetsImpl(all)
    fun toggleExcelExportSheet(sheetName: String) = toggleExcelExportSheetImpl(sheetName)
    fun setExcelIncludeInactive(include: Boolean) = setExcelIncludeInactiveImpl(include)
    fun downloadExcel(context: Context, kind: ExcelTransferKind) = downloadExcelImpl(context, kind)
    fun selectExcelImportFile(context: Context, uri: Uri) = selectExcelImportFileImpl(context, uri)
    fun clearExcelImportFile(context: Context) = clearExcelImportFileImpl(context)
    fun setExcelImportAllSheets(all: Boolean) = setExcelImportAllSheetsImpl(all)
    fun toggleExcelImportSheet(sheetName: String) = toggleExcelImportSheetImpl(sheetName)
    fun setExcelUpdateExisting(enabled: Boolean) = setExcelUpdateExistingImpl(enabled)
    fun setExcelUpdateStock(enabled: Boolean) = setExcelUpdateStockImpl(enabled)
    fun runExcelDryRunImport() = runExcelDryRunImportImpl()
    fun commitExcelImport(context: Context) = commitExcelImportImpl(context)

    companion object {
        const val GUDANG_CACHE_FRESH_MS: Long = 5L * 60L * 1000L
        const val GUDANG_SYNC_BATCH_SIZE: Int = 200
        const val GUDANG_SYNC_MAX_PAGES: Int = 200
    }
}
