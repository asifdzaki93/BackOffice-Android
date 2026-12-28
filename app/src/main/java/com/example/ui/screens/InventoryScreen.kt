package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DraftBannerSummary
import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.StockPolicy
import com.example.data.findByBarcodeOrCode
import com.example.data.api.BranchMutationRequest
import com.example.data.api.GudangStockRow
import com.example.data.api.InventoryOverviewSummary
import com.example.data.api.InventoryStockSort
import com.example.data.api.InventoryStockStatusFilter
import com.example.data.api.LowStockSuggestionRow
import com.example.data.api.MasterLookupStore
import com.example.data.api.RbacPermissions
import com.example.data.api.UnitConversionRow
import com.example.data.api.WarehouseMutationRequest
import com.example.ui.OperationalUiState
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.DraftResumeBanner
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentContentDialog
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentStickySearchHeader
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.MultiSupplierPoConfirmSheetContent
import com.example.ui.components.StatusBadge
import com.example.ui.components.selectableGroupedItems
import com.example.ui.theme.FluentTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun InventoryScreen(
    state: OperationalUiState,
    rbac: RbacPermissions,
    catalogItems: List<MasterItemEntity>,
    purchaseOrders: List<PurchaseOrderEntity> = emptyList(),
    initialKartuStokCode: String?,
    onClearInitialKartuStok: () -> Unit,
    pendingTopAction: InventoryTopAction? = null,
    onConsumeTopAction: () -> Unit = {},
    onLoadOverview: () -> Unit = {},
    onLoadGudangStock: (gudang: String?, q: String?, page: Int, sort: InventoryStockSort) -> Unit,
    onLoadMoreGudangStock: (gudang: String?, q: String?, nextPage: Int, sort: InventoryStockSort) -> Unit = { _, _, _, _ -> },
    onEnsureGudangBgSync: (force: Boolean) -> Unit = {},
    onLoadKartuStok: (kodeBarang: String, page: Int, sortDesc: Boolean) -> Unit,
    onLoadMoreKartuStok: (kodeBarang: String, nextPage: Int, sortDesc: Boolean) -> Unit = { _, _, _ -> },
    onLoadLowStockSuggestions: () -> Unit = {},
    onLoadBranchMutations: () -> Unit,
    onReceiveBranchMutation: (String) -> Unit = {},
    onLoadAdjustmentHistory: () -> Unit = {},
    onLoadAdjustmentDetail: (String) -> Unit = {},
    onClearAdjustmentDetail: () -> Unit = {},
    onLoadWarehouseMutationHistory: () -> Unit = {},
    onLoadWarehouseMutationDetail: (String) -> Unit = {},
    onClearWarehouseMutationDetail: () -> Unit = {},
    onRecalcKartuStok: (() -> Unit) -> Unit = {},
    onCreatePoDraftFromRestock: (List<LowStockSuggestionRow>) -> Unit = {},
    onCreateDirectPurchaseFromRestock: (List<LowStockSuggestionRow>) -> Unit = {},
    onCreatePoDraftFromItems: (items: List<MasterItemEntity>, targetSupplier: String?) -> Unit = { _, _ -> },
    onCreateNewPo: () -> Unit = {},
    onOpenPo: (PurchaseOrderEntity) -> Unit = {},
    onSubmitWarehouseMutation: (WarehouseMutationRequest, () -> Unit) -> Unit,
    onSubmitBranchMutation: (BranchMutationRequest, () -> Unit) -> Unit,
    onSubmitQuickAdjustment: (kodeGudang: String, kodeBarang: String, stokFisik: Int, alasan: String, catatan: String, onSuccess: () -> Unit) -> Unit = { _, _, _, _, _, _ -> },
    onBulkUpdateStockThresholds: (codes: Set<String>, minStock: Int?, maxStock: Int?, reorderQty: Int?, onDone: () -> Unit) -> Unit = { _, _, _, _, done -> done() },
    onExportInventory: (format: String) -> Unit = {},
    onLoadItemUnits: (suspend (String) -> List<UnitConversionRow>)? = null,
    onOpenStockOpname: (rackFilter: String?) -> Unit,
    purchaseDraftSummary: DraftBannerSummary? = null,
    onResumePurchaseDraft: () -> Unit = {},
    onDiscardPurchaseDraft: () -> Unit = {},
    stockOpnameDraftSummary: DraftBannerSummary? = null,
    onDiscardStockOpnameDraft: () -> Unit = {},
    onBack: () -> Unit
) {
    val colors = FluentTheme.colors
    var activeTab by remember { mutableStateOf(InventorySubTab.GUDANG_STOCK) }
    var filterState by remember {
        mutableStateOf(InventoryStockFilterState(sort = state.gudangStockSort))
    }
    var stockQuery by remember { mutableStateOf("") }
    var showStockScanner by remember { mutableStateOf(false) }

    // Kartu Stok modal bottom sheet state
    var activeKartuStokSheetCode by remember { mutableStateOf<String?>(null) }

    // Restok (PO) suggestion sheet state
    var showRestockSuggestionSheet by remember { mutableStateOf(false) }

    // Multi-select state in Stok Gudang (Set untuk performa O(1) saat pilih ribuan data sekaligus)
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedStockCodes by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingMultiSupplierItems by remember { mutableStateOf<List<MasterItemEntity>?>(null) }
    var pendingDistinctSuppliers by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingRecommendedSupplier by remember { mutableStateOf("") }

    // Mutation & adjustment sheet states
    var showWarehouseMutationSheet by remember { mutableStateOf(false) }
    var prefillMutationItemCodes by remember { mutableStateOf<List<String>>(emptyList()) }
    var showBranchMutationSheet by remember { mutableStateOf(false) }
    var prefillBranchMutationCodes by remember { mutableStateOf<List<String>>(emptyList()) }
    var showQuickAdjustSheet by remember { mutableStateOf(false) }
    var adjustInitialRow by remember { mutableStateOf<GudangStockRow?>(null) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var selectedStockRow by remember { mutableStateOf<GudangStockRow?>(null) }
    var showAdjustmentHistory by remember { mutableStateOf(false) }
    var showWarehouseMutationHistory by remember { mutableStateOf(false) }
    var branchMutationToReceive by remember { mutableStateOf<String?>(null) }
    var showBulkThresholdSheet by remember { mutableStateOf(false) }
    var isSavingBulkThresholds by remember { mutableStateOf(false) }

    val canQuickAdjust = rbac.canOpname || rbac.canWarehouseMutation
    val canRecalcLedger = rbac.canStoreSettings || rbac.canBackup
    val canCreatePo = rbac.canViewPurchasing || rbac.isUnrestricted

    fun clearSelection() {
        selectedStockCodes = emptySet()
        isSelectionMode = false
    }

    // Consume actions dispatched from the Top App Bar overflow menu (⋮)
    LaunchedEffect(pendingTopAction) {
        val action = pendingTopAction ?: return@LaunchedEffect
        when (action) {
            InventoryTopAction.OPNAME -> onOpenStockOpname(null)
            InventoryTopAction.TOGGLE_MULTI_SELECT -> {
                if (activeTab != InventorySubTab.GUDANG_STOCK) activeTab = InventorySubTab.GUDANG_STOCK
                if (isSelectionMode && selectedStockCodes.isEmpty()) isSelectionMode = false
                else if (isSelectionMode) clearSelection()
                else isSelectionMode = true
            }
            InventoryTopAction.QUICK_ADJUST -> {
                adjustInitialRow = null
                showQuickAdjustSheet = true
            }
            InventoryTopAction.WAREHOUSE_MUTATION -> {
                prefillMutationItemCodes = emptyList()
                showWarehouseMutationSheet = true
            }
            InventoryTopAction.BRANCH_MUTATION -> {
                prefillBranchMutationCodes = emptyList()
                showBranchMutationSheet = true
            }
            InventoryTopAction.ADJUSTMENT_HISTORY -> showAdjustmentHistory = true
            InventoryTopAction.WAREHOUSE_MUTATION_HISTORY -> showWarehouseMutationHistory = true
            InventoryTopAction.EXPORT_XLSX -> onExportInventory("xlsx")
            InventoryTopAction.EXPORT_CSV -> onExportInventory("csv")
            InventoryTopAction.RECALC_LEDGER -> {
                onRecalcKartuStok {
                    activeKartuStokSheetCode?.let { code ->
                        onLoadKartuStok(code, 1, state.kartuStokSortDesc)
                    }
                }
            }
        }
        onConsumeTopAction()
    }

    BackHandler(enabled = selectedStockCodes.isNotEmpty() || isSelectionMode) {
        clearSelection()
    }
    BackHandler(enabled = selectedStockCodes.isEmpty() && !isSelectionMode, onBack = onBack)

    // Filter options derived cleanly from catalog + MasterLookupStore
    val warehouseChoices = remember {
        listOf("Semua") + MasterLookupStore.current.warehouseCodeNameOptions()
    }
    val categoryOptions = remember(catalogItems) {
        listOf("Semua") + catalogItems.map { it.category }.filter { it.isNotBlank() && it != "-" }.distinct().sorted()
    }
    val groupOptions = remember(catalogItems) {
        listOf("Semua") + catalogItems.map { it.groupName }.filter { it.isNotBlank() && it != "-" }.distinct().sorted()
    }
    val unitOptions = remember(catalogItems) {
        listOf("Semua") + catalogItems.map { it.unit }.filter { it.isNotBlank() && it != "-" }.distinct().sorted()
    }
    val rackOptions = remember(catalogItems) {
        listOf("Semua") + catalogItems.map { it.rack }.filter { it.isNotBlank() && it != "-" }.distinct().sorted()
    }
    val supplierOptions = remember(catalogItems) {
        listOf("Semua") + catalogItems.map { it.supplier }.filter { it.isNotBlank() && it != "-" }.distinct().sorted()
    }
    val itemTypeOptions = remember {
        listOf("Semua") + MasterLookupStore.current.enums.itemTypes
            .ifEmpty { listOf("Barang", "BHP", "Barang Gabungan", "Jasa") }
    }
    val catalogByCode = remember(catalogItems) {
        catalogItems.associateBy { it.id.uppercase() }
    }
    val fallbackSummary = remember(catalogItems) {
        InventoryOverviewSummary(
            totalStockValue = catalogItems.filter { !StockPolicy.isService(it) && it.stock > 0 }
                .sumOf { it.stock.toLong() * it.cost.coerceAtLeast(0L) },
            outOfStockCount = catalogItems.count { StockPolicy.isOutOfStock(it) },
            lowStockCount = catalogItems.count { StockPolicy.isLowStock(it) },
            needsReorderCount = catalogItems.count { StockPolicy.isNeedsReorder(it) },
            fromServer = false
        )
    }
    val overview = state.inventorySummary ?: fallbackSummary

    val waitingPos = remember(purchaseOrders) {
        InventoryStockRules.waitingPurchaseOrders(purchaseOrders)
    }
    val unreceivedCriticalSuggestions = remember(state.lowStockSuggestions, waitingPos) {
        InventoryStockRules.unreceivedSuggestions(state.lowStockSuggestions, waitingPos)
    }

    val stockListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    fun toggleStockSelection(code: String) {
        val clean = code.trim()
        if (clean.isEmpty()) return
        if (clean in selectedStockCodes) {
            val updated = selectedStockCodes - clean
            selectedStockCodes = updated
            if (updated.isEmpty()) isSelectionMode = false
        } else {
            isSelectionMode = true
            selectedStockCodes = selectedStockCodes + clean
        }
    }

    fun triggerMassCreatePo() {
        val pickedItems = selectedStockCodes.mapNotNull { code ->
            catalogByCode[code.uppercase()]
        }
        if (pickedItems.isEmpty()) {
            clearSelection()
            return
        }
        val supplierFreq = pickedItems
            .map { it.supplier.trim() }
            .filter { it.isNotBlank() && it != "-" }
            .groupingBy { it }
            .eachCount()
        val distinctSuppliers = supplierFreq.keys.toList()
        if (distinctSuppliers.size > 1) {
            pendingMultiSupplierItems = pickedItems
            pendingDistinctSuppliers = distinctSuppliers
            pendingRecommendedSupplier = supplierFreq.maxByOrNull { it.value }?.key ?: distinctSuppliers.first()
        } else {
            val targetSupplier = distinctSuppliers.firstOrNull()
            clearSelection()
            onCreatePoDraftFromItems(pickedItems, targetSupplier)
        }
    }

    LaunchedEffect(Unit) {
        onLoadOverview()
    }

    LaunchedEffect(initialKartuStokCode) {
        if (!initialKartuStokCode.isNullOrBlank()) {
            activeKartuStokSheetCode = initialKartuStokCode.trim()
            onLoadKartuStok(initialKartuStokCode.trim(), 1, state.kartuStokSortDesc)
            onClearInitialKartuStok()
        }
    }

    LaunchedEffect(activeTab) {
        when (activeTab) {
            InventorySubTab.GUDANG_STOCK -> {
                onEnsureGudangBgSync(false)
            }
            InventorySubTab.RESTOCK_PO -> {
                clearSelection()
                if (state.lowStockSuggestions.isEmpty() && !state.isLowStockSuggestionsLoading) {
                    onLoadLowStockSuggestions()
                }
            }
            InventorySubTab.BRANCH_MUTATION -> {
                clearSelection()
                onLoadBranchMutations()
            }
        }
    }

    // Gabungkan Master lokal (ribuan SKU instan) dengan Room cache stok per gudang
    val selectedWarehouseCode = remember(filterState.gudang) { filterState.warehouseCodeOrNull() }
    val selectedWarehouseLabel = remember(filterState.gudang) {
        filterState.gudang.takeIf { it != "Semua" }?.substringAfter(" - ", missingDelimiterValue = filterState.gudang)?.trim().orEmpty()
    }
    val hasWarehouseCache = state.gudangStockCache.isNotEmpty()
    val allMergedStockRows = remember(
        catalogItems,
        state.gudangStockCache,
        state.gudangStock,
        selectedWarehouseCode,
        selectedWarehouseLabel,
        state.gudangBgSyncCompleted
    ) {
        InventoryStockRules.mergeCatalogWithWarehouseCache(
            catalogItems = catalogItems,
            cacheRows = state.gudangStockCache,
            fallbackServerRows = state.gudangStock,
            selectedWarehouseCode = selectedWarehouseCode,
            selectedWarehouseLabel = selectedWarehouseLabel,
            cacheCompleted = state.gudangBgSyncCompleted
        )
    }

    // Hitung KPI operasional gudang langsung dari dataset gabungan (tanpa harga/rupiah)
    val warehouseKpi = remember(allMergedStockRows, catalogByCode) {
        InventoryStockRules.computeWarehouseKpi(allMergedStockRows, catalogByCode)
    }

    // Filter & urutkan seluruh ribuan baris di memori (meniru Master Barang — tanpa batas 50 item)
    val visibleStockRows = remember(allMergedStockRows, catalogByCode, stockQuery, filterState) {
        InventoryStockRules.filterAndSortMergedRows(
            mergedRows = allMergedStockRows,
            catalogByCode = catalogByCode,
            query = stockQuery,
            filter = filterState
        )
    }
    val allFilteredCodes = remember(visibleStockRows) {
        visibleStockRows.mapTo(HashSet(visibleStockRows.size)) { it.kodeBarang }
    }
    val allKnownStockRows = remember(visibleStockRows, selectedStockCodes, catalogByCode) {
        if (selectedStockCodes.isEmpty()) visibleStockRows
        else {
            val byCode = LinkedHashMap<String, GudangStockRow>(visibleStockRows.size + selectedStockCodes.size)
            visibleStockRows.forEach { byCode[it.kodeBarang.uppercase()] = it }
            selectedStockCodes.forEach { code ->
                val key = code.uppercase()
                if (key !in byCode) {
                    catalogByCode[key]?.let { item ->
                        byCode[key] = InventoryStockRules.toGudangStockRow(item)
                    }
                }
            }
            byCode.values.toList()
        }
    }

    val onViewSelected: () -> Unit = {
        coroutineScope.launch {
            val target = 2.coerceAtMost((stockListState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
            stockListState.animateScrollToItem(index = target, scrollOffset = 0)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (activeTab) {
            InventorySubTab.GUDANG_STOCK -> {
                LazyColumn(
                    state = stockListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 140.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Banner draf Stok Opname & Draf Pesanan PO (tampil di semua tab Inventori)
                    if (rbac.canOpname && stockOpnameDraftSummary != null) {
                        item(key = "inv_opname_draft_banner") {
                            Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                                DraftResumeBanner(
                                    summary = stockOpnameDraftSummary,
                                    onResume = { onOpenStockOpname(null) },
                                    onDiscard = onDiscardStockOpnameDraft,
                                    tagPrefix = "inv_opname_draft_banner"
                                )
                            }
                        }
                    }
                    if (canCreatePo && purchaseDraftSummary != null) {
                        item(key = "inv_purchase_draft_banner_stock") {
                            Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                                DraftResumeBanner(
                                    summary = purchaseDraftSummary,
                                    onResume = onResumePurchaseDraft,
                                    onDiscard = onDiscardPurchaseDraft,
                                    tagPrefix = "inv_purchase_draft_banner"
                                )
                            }
                        }
                    }

                    // 1. Segmented Pivot Tabs identik dengan Master Barang (ikut tergulir hilang)
                    item(key = "inv_pivot_tabs") {
                        InventoryPivotTabs(
                            activeTab = activeTab,
                            onSelectTab = { activeTab = it },
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }

                    // 2. KPI Horizontal Cards fokus gudang (Total SKU, Stok Habis, Stok Menipis, Akurasi — tanpa harga)
                    item(key = "inv_kpi_summary") {
                        InventoryKpiStrip(
                            totalSkuCount = warehouseKpi.totalSkuCount,
                            outOfStockCount = warehouseKpi.outOfStockCount,
                            lowStockCount = warehouseKpi.lowStockCount,
                            lastOpnameAccuracyPercent = overview.lastOpnameAccuracyPercent,
                            isBgSyncing = state.isGudangBgSyncing,
                            bgSyncLoadedCount = state.gudangBgSyncLoadedCount,
                            activeStatusFilter = filterState.status,
                            onTapReset = {
                                filterState = filterState.copy(status = InventoryStockStatusFilter.ALL)
                            },
                            onTapOutOfStock = {
                                filterState = filterState.copy(
                                    status = if (filterState.status == InventoryStockStatusFilter.OUT_OF_STOCK) {
                                        InventoryStockStatusFilter.ALL
                                    } else {
                                        InventoryStockStatusFilter.OUT_OF_STOCK
                                    }
                                )
                            },
                            onTapLowStock = {
                                filterState = filterState.copy(
                                    status = if (filterState.status == InventoryStockStatusFilter.LOW_STOCK) {
                                        InventoryStockStatusFilter.ALL
                                    } else {
                                        InventoryStockStatusFilter.LOW_STOCK
                                    }
                                )
                            },
                            onTapAccuracy = {
                                if (rbac.canOpname) onOpenStockOpname(null)
                            }
                        )
                    }

                    // 3. Sticky Search + Scan + Filter + Selection Bar (meniru persis Master Barang)
                    stickyHeader(key = "inv_sticky_search") {
                        val allVisibleSelected = allFilteredCodes.isNotEmpty() && selectedStockCodes.containsAll(allFilteredCodes)
                        val syncStatusLabel = when {
                            state.isGudangBgSyncing && state.gudangBgSyncLoadedCount > 0 ->
                                "Menyinkronkan gudang (${state.gudangBgSyncLoadedCount})…"
                            state.isGudangBgSyncing -> "Menyinkronkan stok gudang…"
                            hasWarehouseCache -> "Tersinkron per gudang"
                            else -> "Master lokal"
                        }
                        val subtitleText = "${visibleStockRows.size} barang • $syncStatusLabel"
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.background)
                                .testTag("inv_sticky_search_bar")
                        ) {
                            FluentStickySearchHeader(
                                searchValue = stockQuery,
                                onSearchChange = { stockQuery = it },
                                searchPlaceholder = "Cari SKU, nama, kelompok, rak…",
                                activeFilterCount = filterState.activeCount,
                                onOpenFilterDrawer = { showFilterSheet = true },
                                isSelectionMode = isSelectionMode || selectedStockCodes.isNotEmpty(),
                                selectedCount = selectedStockCodes.size,
                                allVisibleSelected = allVisibleSelected,
                                onToggleSelectAll = {
                                    if (allVisibleSelected) {
                                        selectedStockCodes = emptySet()
                                    } else {
                                        selectedStockCodes = allFilteredCodes.toSet()
                                        isSelectionMode = allFilteredCodes.isNotEmpty()
                                    }
                                },
                                onClearSelection = { clearSelection() },
                                onViewSelected = onViewSelected,
                                countSubtitle = subtitleText,
                                onScanBarcode = { showStockScanner = true },
                                scanButtonTestTag = "inv_stock_scan_button",
                                searchTestTag = "inv_stock_search_input",
                                filterButtonTestTag = "inv_filter_sheet_button",
                                selectionHeaderTestTag = "inv_selection_header"
                            )
                            if (filterState.activeCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 4.dp)
                                ) {
                                    ActiveFilterSummaryStrip(
                                        filter = filterState,
                                        onUpdateFilter = { updated -> filterState = updated },
                                        onResetAll = { filterState = InventoryStockFilterState() }
                                    )
                                }
                            }
                        }
                    }

                    // Info ringan jika sinkronisasi latar mengalami kendala (data lokal tetap tampil)
                    if (!state.gudangBgSyncError.isNullOrBlank() && !hasWarehouseCache) {
                        item(key = "inv_source_banner_error") {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FluentInfoBar(
                                    message = "Stok per gudang belum tersinkron (${state.gudangBgSyncError}). Menampilkan stok dari Master lokal.",
                                    severity = InfoBarSeverity.WARNING
                                )
                                FluentSecondaryButton(
                                    text = "Sinkron Ulang",
                                    leadingIcon = FluentIcons.ArrowSync,
                                    onClick = { onEnsureGudangBgSync(true) },
                                    modifier = Modifier.testTag("inv_stock_retry_btn")
                                )
                            }
                        }
                    }

                    if (state.isGudangStockLoading && visibleStockRows.isEmpty()) {
                        item(key = "inv_stock_loading") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Memuat stok gudang…", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    } else if (visibleStockRows.isEmpty() && selectedStockCodes.isEmpty()) {
                        item(key = "inv_stock_empty") {
                            Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                                FluentCard(
                                    contentPadding = PaddingValues(18.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = when {
                                                filterState.activeCount > 0 || stockQuery.isNotBlank() -> "Barang tidak ditemukan"
                                                else -> "Stok gudang masih kosong"
                                            },
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = when {
                                                filterState.activeCount > 0 || stockQuery.isNotBlank() -> "Ubah kata kunci, gudang, atau filter atribut barang."
                                                else -> "Belum ada data barang. Tarik untuk sinkronisasi atau ketuk Sinkron Ulang."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(top = 4.dp)
                                        ) {
                                            if (filterState.activeCount > 0 || stockQuery.isNotBlank()) {
                                                FluentSecondaryButton(
                                                    text = "Reset Filter",
                                                    leadingIcon = FluentIcons.FilterDismiss,
                                                    onClick = {
                                                        filterState = InventoryStockFilterState()
                                                        stockQuery = ""
                                                    }
                                                )
                                            }
                                            FluentSecondaryButton(
                                                text = "Sinkron Ulang",
                                                leadingIcon = FluentIcons.ArrowSync,
                                                onClick = { onEnsureGudangBgSync(true) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // 4. Kelompok Terpilih vs Lainnya identik dengan Master Barang (virtualisasi penuh ribuan SKU)
                        selectableGroupedItems(
                            allItems = allKnownStockRows,
                            filteredItems = visibleStockRows,
                            selectedIds = selectedStockCodes,
                            idSelector = { it.kodeBarang },
                            keyPrefix = "inv_stock_",
                            emptyMessage = "Tidak ada barang yang cocok dengan filter."
                        ) { row, checked ->
                            val matched = catalogByCode[row.kodeBarang.uppercase()]
                            CompactGudangStockRow(
                                row = row,
                                matchedItem = matched,
                                minThreshold = matched?.minStock ?: 0,
                                rackLabel = matched?.rack,
                                selectionMode = isSelectionMode || selectedStockCodes.isNotEmpty(),
                                isSelected = checked,
                                onToggleSelect = { toggleStockSelection(row.kodeBarang) },
                                onLongClick = { toggleStockSelection(row.kodeBarang) },
                                onClick = { selectedStockRow = row },
                                modifier = Modifier
                                    .padding(horizontal = 14.dp)
                                    .animateItem()
                            )
                        }

                        if (visibleStockRows.isNotEmpty()) {
                            item(key = "inv_stock_end") {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (state.isGudangBgSyncing) {
                                            "Menampilkan ${visibleStockRows.size} item • Sinkron gudang berjalan…"
                                        } else {
                                            "Semua ${visibleStockRows.size} item tersedia"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            InventorySubTab.RESTOCK_PO -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (canCreatePo && purchaseDraftSummary != null) {
                        Box(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp)) {
                            DraftResumeBanner(
                                summary = purchaseDraftSummary,
                                onResume = onResumePurchaseDraft,
                                onDiscard = onDiscardPurchaseDraft,
                                tagPrefix = "inv_purchase_draft_banner"
                            )
                        }
                    }
                    Box(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 4.dp)) {
                        InventoryPivotTabs(
                            activeTab = activeTab,
                            onSelectTab = { activeTab = it }
                        )
                    }
                    RestockPoTabContent(
                        waitingPos = waitingPos,
                        criticalCount = unreceivedCriticalSuggestions.size,
                        canCreatePo = canCreatePo,
                        onCreatePo = onCreateNewPo,
                        onOpenCriticalSuggestions = {
                            if (state.lowStockSuggestions.isEmpty() && !state.isLowStockSuggestionsLoading) {
                                onLoadLowStockSuggestions()
                            }
                            showRestockSuggestionSheet = true
                        },
                        onOpenPo = onOpenPo,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            InventorySubTab.BRANCH_MUTATION -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (canCreatePo && purchaseDraftSummary != null) {
                        item(key = "inv_purchase_draft_banner_branch") {
                            DraftResumeBanner(
                                summary = purchaseDraftSummary,
                                onResume = onResumePurchaseDraft,
                                onDiscard = onDiscardPurchaseDraft,
                                tagPrefix = "inv_purchase_draft_banner"
                            )
                        }
                    }
                    item(key = "inv_pivot_tabs_branch") {
                        InventoryPivotTabs(
                            activeTab = activeTab,
                            onSelectTab = { activeTab = it }
                        )
                    }
                    if (state.isBranchMutationsLoading) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            }
                        }
                    } else if (state.branchMutations.isEmpty()) {
                        item {
                            FluentCard(
                                contentPadding = PaddingValues(18.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("Belum ada riwayat mutasi antar cabang", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Untuk membuat mutasi baru, pilih barang di tab Stok Gudang lalu tekan Cabang.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        item {
                            FluentCard(
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                InventorySectionHeader(
                                    text = "RIWAYAT MUTASI CABANG",
                                    trailingText = "${state.branchMutations.size} data"
                                )
                                HorizontalDivider(color = colors.dividerColor)
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    state.branchMutations.forEachIndexed { idx, row ->
                                        if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                    Text(
                                                        "${row.noTrans} • ${row.cabangAsal} → ${row.cabangTujuan}",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        "${row.tanggal}${if (row.catatan.isNotBlank()) " • ${row.catatan}" else ""}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                val badgeText = row.status.ifBlank { row.jenis }
                                                val isDone = row.isReceived || row.jenis.equals("TERIMA", true)
                                                StatusBadge(
                                                    text = badgeText,
                                                    textColor = if (isDone) colors.emeraldText else colors.accentBlue,
                                                    backgroundColor = if (isDone) colors.emeraldBg else colors.navPillActiveBg.copy(alpha = 0.7f)
                                                )
                                            }
                                            if (rbac.canBranchMutation && !row.isReceived && row.noTrans.isNotBlank() && row.noTrans != "-") {
                                                FluentSecondaryButton(
                                                    text = "Terima Mutasi",
                                                    leadingIcon = FluentIcons.CheckmarkCircleFilled,
                                                    enabled = !state.isSubmitting,
                                                    onClick = { branchMutationToReceive = row.noTrans },
                                                    modifier = Modifier.fillMaxWidth().testTag("branch_receive_${row.noTrans}")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Dark Floating Command Bar bergaya Master Barang saat multi-select aktif di Stok Gudang
        AnimatedVisibility(
            visible = activeTab == InventorySubTab.GUDANG_STOCK && selectedStockCodes.isNotEmpty(),
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            FloatingInventoryMassActionBar(
                selectedCount = selectedStockCodes.size,
                canCreatePo = canCreatePo,
                canWarehouseMutation = rbac.canWarehouseMutation,
                canBranchMutation = rbac.canBranchMutation,
                canQuickAdjust = canQuickAdjust,
                onCreatePo = { triggerMassCreatePo() },
                onWarehouseMutation = {
                    prefillMutationItemCodes = selectedStockCodes.toList()
                    clearSelection()
                    showWarehouseMutationSheet = true
                },
                onBranchMutation = {
                    prefillBranchMutationCodes = selectedStockCodes.toList()
                    clearSelection()
                    showBranchMutationSheet = true
                },
                onQuickAdjust = {
                    val firstCode = selectedStockCodes.firstOrNull()
                    adjustInitialRow = firstCode?.let { code ->
                        allKnownStockRows.firstOrNull { it.kodeBarang.equals(code, ignoreCase = true) }
                            ?: catalogByCode[code.uppercase()]?.let { InventoryStockRules.toGudangStockRow(it) }
                    }
                    clearSelection()
                    showQuickAdjustSheet = true
                },
                onEditThresholds = {
                    showBulkThresholdSheet = true
                },
                onExport = {
                    onExportInventory("xlsx")
                }
            )
        }
    }

    // Drawer Aksi Produk
    selectedStockRow?.let { row ->
        InventoryItemActionSheet(
            row = row,
            matchedItem = catalogByCode[row.kodeBarang.uppercase()],
            canAdjust = canQuickAdjust,
            canOpname = rbac.canOpname,
            canWarehouseMutation = rbac.canWarehouseMutation,
            onLoadItemUnits = onLoadItemUnits,
            onDismiss = { selectedStockRow = null },
            onOpenKartuStok = {
                activeKartuStokSheetCode = row.kodeBarang
                onLoadKartuStok(row.kodeBarang, 1, state.kartuStokSortDesc)
            },
            onOpenQuickAdjust = {
                adjustInitialRow = row
                showQuickAdjustSheet = true
            },
            onOpenOpnameForRack = { rack ->
                onOpenStockOpname(rack)
            },
            onOpenMutationForItem = {
                prefillMutationItemCodes = listOf(row.kodeBarang)
                showWarehouseMutationSheet = true
            }
        )
    }

    // Modal Drawer Kartu Stok per Produk
    activeKartuStokSheetCode?.let { sheetCode ->
        KartuStokBottomSheet(
            itemCode = sheetCode,
            matchedItem = catalogByCode[sheetCode.uppercase()],
            rows = if (state.kartuStokCode.equals(sheetCode, ignoreCase = true)) state.kartuStokRows else emptyList(),
            isLoading = state.isKartuStokLoading,
            isLoadingMore = state.isKartuStokLoadingMore,
            hasMore = state.kartuStokCode.equals(sheetCode, ignoreCase = true) && state.kartuStokHasMore,
            page = state.kartuStokPage,
            sortDesc = state.kartuStokSortDesc,
            errorMessage = state.kartuStokError,
            canRecalc = canRecalcLedger,
            isSubmitting = state.isSubmitting,
            onToggleSort = { onLoadKartuStok(sheetCode, 1, !state.kartuStokSortDesc) },
            onRecalc = { onRecalcKartuStok { onLoadKartuStok(sheetCode, 1, state.kartuStokSortDesc) } },
            onLoadMore = { nextPage -> onLoadMoreKartuStok(sheetCode, nextPage, state.kartuStokSortDesc) },
            onRetry = { onLoadKartuStok(sheetCode, 1, state.kartuStokSortDesc) },
            onDismiss = { activeKartuStokSheetCode = null }
        )
    }

    // Modal Konfirmasi Multi-Pemasok (reuse dari MasterMassActionSheets.kt)
    pendingMultiSupplierItems?.let { pickedItems ->
        ModalBottomSheet(
            onDismissRequest = { pendingMultiSupplierItems = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            dragHandle = { FluentSheetHandle() }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                MultiSupplierPoConfirmSheetContent(
                    selectedItems = pickedItems,
                    distinctSuppliers = pendingDistinctSuppliers,
                    allSuppliers = supplierOptions.filter { it != "Semua" },
                    recommendedSupplier = pendingRecommendedSupplier,
                    onRejectAndClearSelection = {
                        pendingMultiSupplierItems = null
                        clearSelection()
                    },
                    onConfirmProceed = { targetSupplier ->
                        pendingMultiSupplierItems = null
                        clearSelection()
                        onCreatePoDraftFromItems(pickedItems, targetSupplier)
                    }
                )
            }
        }
    }

    // Halaman penuh Saran Restok Kritis (menggantikan drawer lama agar ringan & lengkap)
    if (showRestockSuggestionSheet) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showRestockSuggestionSheet = false },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            RestockSuggestionsScreen(
                suggestions = unreceivedCriticalSuggestions,
                catalogByCode = catalogByCode,
                isLoading = state.isLowStockSuggestionsLoading,
                errorMessage = state.lowStockSuggestionsError,
                fromServer = state.lowStockFromServer,
                onRefresh = onLoadLowStockSuggestions,
                onCreatePoDraft = { picked ->
                    showRestockSuggestionSheet = false
                    onCreatePoDraftFromRestock(picked)
                },
                onCreateDirectPurchase = { picked ->
                    showRestockSuggestionSheet = false
                    onCreateDirectPurchaseFromRestock(picked)
                },
                onBack = { showRestockSuggestionSheet = false }
            )
        }
    }

    // Sheet ubah massal Stok Min, Stok Max, dan Jumlah Reorder dari Stok Gudang
    if (showBulkThresholdSheet && selectedStockCodes.isNotEmpty()) {
        BulkStockThresholdSheet(
            selectedCount = selectedStockCodes.size,
            isSubmitting = isSavingBulkThresholds,
            onDismiss = { if (!isSavingBulkThresholds) showBulkThresholdSheet = false },
            onSubmit = { minStock, maxStock, reorderQty ->
                val targetCodes = selectedStockCodes
                isSavingBulkThresholds = true
                onBulkUpdateStockThresholds(targetCodes, minStock, maxStock, reorderQty) {
                    isSavingBulkThresholds = false
                    showBulkThresholdSheet = false
                    clearSelection()
                }
            }
        )
    }

    if (showQuickAdjustSheet) {
        val whList = warehouseChoices.filter { it != "Semua" }
        StockAdjustmentSheet(
            warehouses = whList,
            catalogItems = catalogItems,
            initialRow = adjustInitialRow,
            isSubmitting = state.isSubmitting,
            onLoadItemUnits = onLoadItemUnits,
            onDismiss = {
                showQuickAdjustSheet = false
                adjustInitialRow = null
            },
            onSubmit = { wh, code, qty, reason, note ->
                onSubmitQuickAdjustment(wh, code, qty, reason, note) {
                    showQuickAdjustSheet = false
                    adjustInitialRow = null
                    onEnsureGudangBgSync(true)
                    onLoadOverview()
                }
            }
        )
    }

    if (showStockScanner) {
        BarcodeScannerDialog(
            title = "Scan Stok Gudang",
            subtitle = "Pindai barcode untuk langsung mencari posisi stok barang.",
            onDismiss = { showStockScanner = false },
            onScanned = { raw ->
                showStockScanner = false
                val clean = raw.trim()
                val match = catalogItems.findByBarcodeOrCode(clean)
                    ?: catalogItems.firstOrNull { it.name.equals(clean, true) }
                stockQuery = match?.id ?: clean
            }
        )
    }

    if (showWarehouseMutationSheet) {
        val whList = warehouseChoices.filter { it != "Semua" }
        WarehouseMutationSheet(
            warehouses = whList,
            catalogItems = catalogItems,
            isSubmitting = state.isSubmitting,
            initialItemCodes = prefillMutationItemCodes,
            onDismiss = {
                showWarehouseMutationSheet = false
                prefillMutationItemCodes = emptyList()
            },
            onSubmit = { req ->
                onSubmitWarehouseMutation(req) {
                    showWarehouseMutationSheet = false
                    prefillMutationItemCodes = emptyList()
                }
            }
        )
    }

    if (showBranchMutationSheet) {
        val whList = warehouseChoices.filter { it != "Semua" }
        BranchMutationSheet(
            warehouses = whList,
            catalogItems = catalogItems,
            isSubmitting = state.isSubmitting,
            initialItemCodes = prefillBranchMutationCodes,
            onDismiss = {
                showBranchMutationSheet = false
                prefillBranchMutationCodes = emptyList()
            },
            onSubmit = { req ->
                onSubmitBranchMutation(req) {
                    showBranchMutationSheet = false
                    prefillBranchMutationCodes = emptyList()
                }
            }
        )
    }

    if (showAdjustmentHistory) {
        AdjustmentHistorySheet(
            rows = state.p2.adjustmentHistory,
            isLoading = state.p2.isAdjustmentHistoryLoading,
            error = state.p2.adjustmentHistoryError,
            detail = state.p2.selectedAdjustmentDetail,
            isDetailLoading = state.p2.isAdjustmentDetailLoading,
            onLoadList = onLoadAdjustmentHistory,
            onSelectRow = onLoadAdjustmentDetail,
            onClearDetail = onClearAdjustmentDetail,
            onDismiss = {
                showAdjustmentHistory = false
                onClearAdjustmentDetail()
            }
        )
    }

    if (showWarehouseMutationHistory) {
        WarehouseMutationHistorySheet(
            rows = state.p2.warehouseMutationHistory,
            isLoading = state.p2.isWarehouseMutationHistoryLoading,
            error = state.p2.warehouseMutationHistoryError,
            detail = state.p2.selectedWarehouseMutationDetail,
            isDetailLoading = state.p2.isWarehouseMutationDetailLoading,
            onLoadList = onLoadWarehouseMutationHistory,
            onSelectRow = onLoadWarehouseMutationDetail,
            onClearDetail = onClearWarehouseMutationDetail,
            onDismiss = {
                showWarehouseMutationHistory = false
                onClearWarehouseMutationDetail()
            }
        )
    }

    if (showFilterSheet) {
        InventoryFilterSheet(
            filter = filterState,
            warehouseOptions = warehouseChoices,
            categoryOptions = categoryOptions,
            groupOptions = groupOptions,
            unitOptions = unitOptions,
            rackOptions = rackOptions,
            supplierOptions = supplierOptions,
            itemTypeOptions = itemTypeOptions,
            onDismiss = { showFilterSheet = false },
            onApply = { applied ->
                filterState = applied
                showFilterSheet = false
            }
        )
    }

    branchMutationToReceive?.let { kode ->
        FluentContentDialog(
            title = "Konfirmasi Penerimaan",
            message = "Tandai mutasi cabang \"$kode\" sebagai Diterima di server?",
            confirmText = "Terima",
            confirmIcon = FluentIcons.CheckmarkCircleFilled,
            confirmModifier = Modifier.testTag("branch_receive_confirm_btn"),
            onDismiss = { branchMutationToReceive = null },
            onConfirm = {
                onReceiveBranchMutation(kode)
                branchMutationToReceive = null
            }
        )
    }
}

/**
 * Segmented Pivot Tabs bergaya identik dengan `master_pivot_tabs` pada Master Barang,
 * ditempatkan di dalam LazyColumn agar ikut tergulir hilang saat daftar di-scroll.
 */
@Composable
private fun InventoryPivotTabs(
    activeTab: InventorySubTab,
    onSelectTab: (InventorySubTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (colors.isDark) colors.cardBackground.copy(alpha = 0.72f)
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
            )
            .padding(3.dp)
            .testTag("inv_pivot_tabs"),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        InventorySubTab.entries.forEach { tab ->
            val isSelected = tab == activeTab
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        this.selected = isSelected
                        this.stateDescription = if (isSelected) "Aktif" else "Tidak aktif"
                    }
                    .clip(RoundedCornerShape(7.dp))
                    .clickable(role = Role.Tab) { onSelectTab(tab) }
                    .testTag("inv_tab_${tab.name.lowercase()}"),
                shape = RoundedCornerShape(7.dp),
                color = if (isSelected) colors.cardBackground else Color.Transparent,
                border = if (isSelected) BorderStroke(0.75.dp, colors.cardBorder) else null,
                shadowElevation = if (isSelected) 1.dp else 0.dp
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun PaginationFooter(
    page: Int,
    hasMore: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FluentSecondaryButton("Sebelumnya", enabled = page > 1, onClick = onPrev)
        Text("Halaman $page", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        FluentSecondaryButton("Berikutnya", enabled = hasMore, onClick = onNext)
    }
}
