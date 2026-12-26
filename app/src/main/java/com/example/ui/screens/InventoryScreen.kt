package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DraftBannerSummary
import com.example.data.MasterItemEntity
import com.example.data.findByBarcodeOrCode
import com.example.data.StockPolicy
import com.example.data.StockStatus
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
import com.example.ui.components.FluentCompactIconButton
import com.example.ui.components.FluentContentDialog
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPillButton
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSearchField
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentTheme
import kotlinx.coroutines.delay

private enum class InventorySubTab(val label: String) {
    GUDANG_STOCK("Stok Gudang"),
    KARTU_STOK("Kartu Stok"),
    RESTOCK("Restok"),
    BRANCH_MUTATION("Cabang")
}

@Composable
fun InventoryScreen(
    state: OperationalUiState,
    rbac: RbacPermissions,
    catalogItems: List<MasterItemEntity>,
    initialKartuStokCode: String?,
    onClearInitialKartuStok: () -> Unit,
    onLoadOverview: () -> Unit = {},
    onLoadGudangStock: (gudang: String?, q: String?, page: Int, sort: InventoryStockSort) -> Unit,
    onLoadKartuStok: (kodeBarang: String, page: Int, sortDesc: Boolean) -> Unit,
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
    onSubmitWarehouseMutation: (WarehouseMutationRequest, () -> Unit) -> Unit,
    onSubmitBranchMutation: (BranchMutationRequest, () -> Unit) -> Unit,
    onSubmitQuickAdjustment: (kodeGudang: String, kodeBarang: String, stokFisik: Int, alasan: String, catatan: String, onSuccess: () -> Unit) -> Unit = { _, _, _, _, _, _ -> },
    onExportInventory: (format: String) -> Unit = {},
    onLoadItemUnits: (suspend (String) -> List<UnitConversionRow>)? = null,
    onOpenStockOpname: (rackFilter: String?) -> Unit,
    stockOpnameDraftSummary: DraftBannerSummary? = null,
    onDiscardStockOpnameDraft: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = FluentTheme.colors
    var activeTab by remember { mutableStateOf(InventorySubTab.GUDANG_STOCK) }
    var selectedGudang by remember { mutableStateOf("Semua") }
    var selectedSort by remember { mutableStateOf(state.gudangStockSort) }
    var statusFilter by remember { mutableStateOf(InventoryStockStatusFilter.ALL) }
    var stockQuery by remember { mutableStateOf("") }
    var kartuQuery by remember { mutableStateOf(state.kartuStokCode) }
    var showStockScanner by remember { mutableStateOf(false) }
    var showKartuScanner by remember { mutableStateOf(false) }
    var showWarehouseMutationSheet by remember { mutableStateOf(false) }
    var prefillMutationItemCode by remember { mutableStateOf<String?>(null) }
    var showBranchMutationSheet by remember { mutableStateOf(false) }
    var showQuickAdjustSheet by remember { mutableStateOf(false) }
    var adjustInitialRow by remember { mutableStateOf<GudangStockRow?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var selectedStockRow by remember { mutableStateOf<GudangStockRow?>(null) }
    var showAdjustmentHistory by remember { mutableStateOf(false) }
    var showWarehouseMutationHistory by remember { mutableStateOf(false) }
    var branchMutationToReceive by remember { mutableStateOf<String?>(null) }

    val canQuickAdjust = rbac.canOpname || rbac.canWarehouseMutation
    val canRecalcLedger = rbac.canStoreSettings || rbac.canBackup

    val warehouseChoices = remember {
        listOf("Semua") + MasterLookupStore.current.warehouseCodeNameOptions()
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

    fun currentWhCode(): String? = selectedGudang.takeIf { it != "Semua" }?.substringBefore(" - ")?.trim()

    LaunchedEffect(Unit) {
        onLoadOverview()
    }

    LaunchedEffect(initialKartuStokCode) {
        if (!initialKartuStokCode.isNullOrBlank()) {
            activeTab = InventorySubTab.KARTU_STOK
            kartuQuery = initialKartuStokCode
            onLoadKartuStok(initialKartuStokCode, 1, state.kartuStokSortDesc)
            onClearInitialKartuStok()
        }
    }

    LaunchedEffect(activeTab) {
        when (activeTab) {
            InventorySubTab.GUDANG_STOCK -> {
                if (state.gudangStock.isEmpty() && !state.isGudangStockLoading) {
                    onLoadGudangStock(currentWhCode(), stockQuery, 1, selectedSort)
                }
            }
            InventorySubTab.KARTU_STOK -> Unit
            InventorySubTab.RESTOCK -> {
                if (state.lowStockSuggestions.isEmpty() && !state.isLowStockSuggestionsLoading) {
                    onLoadLowStockSuggestions()
                }
            }
            InventorySubTab.BRANCH_MUTATION -> onLoadBranchMutations()
        }
    }

    // Pencarian otomatis (debounce 350ms) agar tidak wajib menekan tombol Muat
    var searchTriggeredOnce by remember { mutableStateOf(false) }
    LaunchedEffect(stockQuery) {
        if (!searchTriggeredOnce) {
            searchTriggeredOnce = true
            return@LaunchedEffect
        }
        delay(350)
        if (activeTab == InventorySubTab.GUDANG_STOCK) {
            onLoadGudangStock(currentWhCode(), stockQuery, 1, selectedSort)
        }
    }

    val visibleStockRows = remember(state.gudangStock, statusFilter, catalogByCode) {
        if (statusFilter == InventoryStockStatusFilter.ALL) state.gudangStock
        else state.gudangStock.filter { row ->
            val min = catalogByCode[row.kodeBarang.uppercase()]?.minStock ?: 0
            val qty = row.stokAkhir.toInt()
            when (statusFilter) {
                InventoryStockStatusFilter.ALL -> true
                InventoryStockStatusFilter.OUT_OF_STOCK -> qty <= 0
                InventoryStockStatusFilter.LOW_STOCK -> qty > 0 && min > 0 && qty <= min
                InventoryStockStatusFilter.SAFE -> qty > 0 && (min <= 0 || qty > min)
            }
        }
    }

    val kartuSuggestions = remember(catalogItems, kartuQuery, state.kartuStokCode) {
        val q = kartuQuery.trim().lowercase()
        val exactLoaded = q.isNotBlank() && q.equals(state.kartuStokCode.trim(), ignoreCase = true)
        if (exactLoaded) emptyList()
        else if (q.isBlank()) catalogItems.take(15)
        else catalogItems.filter {
            it.id.lowercase().contains(q) || it.name.lowercase().contains(q) || it.sku.lowercase().contains(q)
        }.take(25)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header ringkas: KPI aset/kritis + tombol aksi cepat + 4 sub-tab
        Surface(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InventoryKpiStrip(
                    summary = overview,
                    isLoading = state.isInventorySummaryLoading,
                    onTapOutOfStock = {
                        activeTab = InventorySubTab.GUDANG_STOCK
                        statusFilter = InventoryStockStatusFilter.OUT_OF_STOCK
                    },
                    onTapLowStock = {
                        activeTab = InventorySubTab.GUDANG_STOCK
                        statusFilter = InventoryStockStatusFilter.LOW_STOCK
                    },
                    onTapAccuracy = {
                        if (rbac.canOpname) onOpenStockOpname(null)
                    }
                )

                if (rbac.canOpname && stockOpnameDraftSummary != null) {
                    DraftResumeBanner(
                        summary = stockOpnameDraftSummary,
                        onResume = { onOpenStockOpname(null) },
                        onDiscard = onDiscardStockOpnameDraft,
                        tagPrefix = "inv_opname_draft_banner"
                    )
                }

                // Aksi cepat 3 tombol proporsional (tanpa terpotong) + menu lainnya (⋮)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (rbac.canOpname) {
                        CompactQuickActionButton(
                            text = "Opname",
                            iconRes = FluentIcons.BarcodeScanner,
                            isPrimary = true,
                            onClick = { onOpenStockOpname(null) },
                            modifier = Modifier
                                .weight(1.05f)
                                .testTag("inv_open_opname_button")
                        )
                    }
                    if (canQuickAdjust) {
                        CompactQuickActionButton(
                            text = "Koreksi",
                            iconRes = FluentIcons.Edit,
                            isPrimary = false,
                            onClick = {
                                adjustInitialRow = null
                                showQuickAdjustSheet = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("inv_quick_adjust_button")
                        )
                    }
                    if (rbac.canWarehouseMutation) {
                        CompactQuickActionButton(
                            text = "Mutasi",
                            iconRes = FluentIcons.ArrowSwap,
                            isPrimary = false,
                            onClick = {
                                prefillMutationItemCode = null
                                showWarehouseMutationSheet = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("inv_warehouse_mutation_button")
                        )
                    }
                    Box {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = FluentTheme.controls.button.secondaryBg,
                            border = BorderStroke(
                                FluentTheme.controls.button.borderWidth,
                                FluentTheme.controls.button.secondaryBorder
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("inv_more_actions_button")
                            ) {
                                FluentIcon(
                                    resId = FluentIcons.MoreVertical,
                                    contentDescription = "Aksi inventori lainnya",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            if (rbac.canBranchMutation) {
                                DropdownMenuItem(
                                    text = { Text("Mutasi Cabang") },
                                    leadingIcon = {
                                        FluentIcon(resId = FluentIcons.Add, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        showBranchMutationSheet = true
                                    },
                                    modifier = Modifier.testTag("inv_menu_branch_mutation")
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Histori Penyesuaian") },
                                leadingIcon = {
                                    FluentIcon(resId = FluentIcons.DocumentTable, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    showAdjustmentHistory = true
                                },
                                modifier = Modifier.testTag("inv_menu_adjustment_history")
                            )
                            DropdownMenuItem(
                                text = { Text("Histori Mutasi Gudang") },
                                leadingIcon = {
                                    FluentIcon(resId = FluentIcons.ArrowSwap, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    showWarehouseMutationHistory = true
                                },
                                modifier = Modifier.testTag("inv_menu_wh_mutation_history")
                            )
                            DropdownMenuItem(
                                text = { Text("Ekspor Excel (.xlsx)") },
                                leadingIcon = {
                                    FluentIcon(resId = FluentIcons.Download, modifier = Modifier.size(18.dp))
                                },
                                enabled = !state.isExcelDownloading,
                                onClick = {
                                    showOverflowMenu = false
                                    onExportInventory("xlsx")
                                },
                                modifier = Modifier.testTag("inv_menu_export_xlsx")
                            )
                            DropdownMenuItem(
                                text = { Text("Ekspor CSV (.csv)") },
                                leadingIcon = {
                                    FluentIcon(resId = FluentIcons.DocumentTable, modifier = Modifier.size(18.dp))
                                },
                                enabled = !state.isExcelDownloading,
                                onClick = {
                                    showOverflowMenu = false
                                    onExportInventory("csv")
                                },
                                modifier = Modifier.testTag("inv_menu_export_csv")
                            )
                            if (canRecalcLedger) {
                                DropdownMenuItem(
                                    text = { Text("Hitung Ulang Kartu Stok") },
                                    leadingIcon = {
                                        FluentIcon(resId = FluentIcons.ArrowReset, modifier = Modifier.size(18.dp))
                                    },
                                    enabled = !state.isSubmitting,
                                    onClick = {
                                        showOverflowMenu = false
                                        onRecalcKartuStok {
                                            if (state.kartuStokCode.isNotBlank()) {
                                                onLoadKartuStok(state.kartuStokCode, 1, state.kartuStokSortDesc)
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("inv_menu_recalc_ledger")
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InventorySubTab.entries.forEach { tab ->
                        FluentPillButton(
                            text = tab.label,
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            modifier = Modifier.testTag("inv_tab_${tab.name.lowercase()}")
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = colors.dividerColor)

        when (activeTab) {
            InventorySubTab.GUDANG_STOCK -> {
                // Bar pencarian, scan & filter sticky agar selalu mudah dijangkau saat scroll
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inv_sticky_search_bar"),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FluentDropdownChip(
                                selectedLabel = selectedGudang,
                                options = warehouseChoices,
                                onSelect = {
                                    selectedGudang = it
                                    onLoadGudangStock(
                                        it.takeIf { v -> v != "Semua" }?.substringBefore(" - ")?.trim(),
                                        stockQuery,
                                        1,
                                        selectedSort
                                    )
                                },
                                modifier = Modifier.weight(1.1f)
                            )
                            FluentDropdownChip(
                                selectedLabel = selectedSort.label,
                                options = InventoryStockSort.entries.map { it.label },
                                onSelect = { label ->
                                    val picked = InventoryStockSort.entries.firstOrNull { it.label == label }
                                        ?: InventoryStockSort.NAME_ASC
                                    selectedSort = picked
                                    onLoadGudangStock(currentWhCode(), stockQuery, 1, picked)
                                },
                                modifier = Modifier
                                    .weight(0.9f)
                                    .testTag("inv_stock_sort_dropdown")
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FluentSearchField(
                                value = stockQuery,
                                onValueChange = { stockQuery = it },
                                placeholder = "Cari PLU, barcode, atau nama…",
                                modifier = Modifier.weight(1f)
                            )
                            FluentCompactIconButton(
                                iconRes = FluentIcons.BarcodeScanner,
                                contentDesc = "Scan barcode stok gudang",
                                onClick = { showStockScanner = true },
                                modifier = Modifier.testTag("inv_stock_scan_button")
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            InventoryStockStatusFilter.entries.forEach { f ->
                                FluentPillButton(
                                    text = f.label,
                                    selected = statusFilter == f,
                                    onClick = { statusFilter = f },
                                    modifier = Modifier.testTag("inv_status_filter_${f.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = colors.dividerColor)

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!state.gudangStockError.isNullOrBlank()) {
                        item {
                            FluentInfoBar(
                                message = state.gudangStockError.orEmpty(),
                                severity = InfoBarSeverity.WARNING
                            )
                        }
                    }

                    if (state.isGudangStockLoading) {
                        item {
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
                    } else if (visibleStockRows.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, colors.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("Barang tidak ditemukan", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Ubah kata kunci, gudang, atau filter status stok.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        // List produk compact, clean & simple (hairline divider, tanpa card bertumpuk)
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, colors.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    visibleStockRows.forEachIndexed { idx, row ->
                                        if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                                        val matched = catalogByCode[row.kodeBarang.uppercase()]
                                        CompactGudangStockRow(
                                            row = row,
                                            minThreshold = matched?.minStock ?: 0,
                                            rackLabel = matched?.rack,
                                            onClick = { selectedStockRow = row }
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            PaginationFooter(
                                page = state.gudangStockPage,
                                hasMore = state.gudangStockHasMore,
                                onPrev = {
                                    onLoadGudangStock(
                                        currentWhCode(),
                                        stockQuery,
                                        (state.gudangStockPage - 1).coerceAtLeast(1),
                                        selectedSort
                                    )
                                },
                                onNext = {
                                    onLoadGudangStock(
                                        currentWhCode(),
                                        stockQuery,
                                        state.gudangStockPage + 1,
                                        selectedSort
                                    )
                                }
                            )
                        }
                    }
                }
            }

            InventorySubTab.KARTU_STOK -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FluentSearchField(
                                value = kartuQuery,
                                onValueChange = { kartuQuery = it },
                                placeholder = "Cari nama, kode, atau barcode…",
                                modifier = Modifier.weight(1f)
                            )
                            FluentCompactIconButton(
                                iconRes = FluentIcons.BarcodeScanner,
                                contentDesc = "Pindai barcode untuk Kartu Stok",
                                onClick = { showKartuScanner = true },
                                modifier = Modifier.testTag("kartu_stok_scan_button")
                            )
                            FluentPrimaryButton(
                                text = "Muat",
                                enabled = kartuQuery.isNotBlank() && !state.isKartuStokLoading,
                                onClick = {
                                    val q = kartuQuery.trim()
                                    val resolved = catalogItems.findByBarcodeOrCode(q)?.id
                                        ?: catalogItems.firstOrNull { it.name.equals(q, true) }?.id
                                        ?: q
                                    kartuQuery = resolved
                                    onLoadKartuStok(resolved, 1, state.kartuStokSortDesc)
                                },
                                modifier = Modifier.testTag("kartu_stok_load_button")
                            )
                        }
                    }

                    if (kartuSuggestions.isNotEmpty()) {
                        item {
                            Text(
                                text = if (kartuQuery.isBlank()) "Pilih Barang" else "Hasil Pencarian (${kartuSuggestions.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, colors.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    kartuSuggestions.forEachIndexed { idx, it ->
                                        if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                                        val status = StockPolicy.classify(it)
                                        val (fg, bg) = when (status) {
                                            StockStatus.OUT_OF_STOCK -> colors.roseText to colors.roseBg
                                            StockStatus.LOW_STOCK -> colors.amberText to colors.amberBg
                                            StockStatus.OVER_STOCK -> colors.accentBlue to colors.navPillActiveBg
                                            StockStatus.SERVICE -> MaterialTheme.colorScheme.onSurfaceVariant to colors.inputBackground
                                            StockStatus.AVAILABLE -> colors.emeraldText to colors.emeraldBg
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 50.dp)
                                                .clickable(role = Role.Button) {
                                                    kartuQuery = it.id
                                                    onLoadKartuStok(it.id, 1, state.kartuStokSortDesc)
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(it.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    "${it.id}${if (it.sku.isNotBlank() && it.sku != it.id) " • ${it.sku}" else ""}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                            StatusBadge(StockPolicy.badgeLabel(it), fg, bg)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!state.kartuStokError.isNullOrBlank()) {
                        item { FluentInfoBar(state.kartuStokError.orEmpty(), InfoBarSeverity.WARNING) }
                    }

                    if (state.kartuStokCode.isNotBlank() && !state.isKartuStokLoading) {
                        item {
                            KartuStokSummaryHeader(
                                itemCode = state.kartuStokCode,
                                matchedItem = catalogByCode[state.kartuStokCode.uppercase()],
                                rows = state.kartuStokRows,
                                sortDesc = state.kartuStokSortDesc,
                                canRecalc = rbac.canStoreSettings || rbac.canBackup,
                                isSubmitting = state.isSubmitting,
                                onToggleSort = {
                                    onLoadKartuStok(state.kartuStokCode, 1, !state.kartuStokSortDesc)
                                },
                                onRecalc = {
                                    onRecalcKartuStok {
                                        onLoadKartuStok(state.kartuStokCode, 1, state.kartuStokSortDesc)
                                    }
                                }
                            )
                        }
                    }

                    if (state.isKartuStokLoading) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            }
                        }
                    } else if (state.kartuStokCode.isNotBlank() && state.kartuStokRows.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, colors.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "Belum ada riwayat kartu stok untuk ${state.kartuStokCode}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else if (state.kartuStokRows.isNotEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, colors.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    state.kartuStokRows.forEachIndexed { idx, row ->
                                        if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(
                                                    "${row.noTrans} • ${row.periodeAtauJenis}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    row.tanggal,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                val deltaLabel = when {
                                                    row.masuk > 0 -> "+${row.masuk.toInt()}"
                                                    row.keluar > 0 -> "-${row.keluar.toInt()}"
                                                    else -> "0"
                                                }
                                                Text(
                                                    text = deltaLabel,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (row.masuk > 0) colors.emeraldText else if (row.keluar > 0) colors.roseText else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    "Saldo ${row.saldoAkhir.toInt()}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            PaginationFooter(
                                page = state.kartuStokPage,
                                hasMore = state.kartuStokHasMore,
                                onPrev = { onLoadKartuStok(state.kartuStokCode, (state.kartuStokPage - 1).coerceAtLeast(1), state.kartuStokSortDesc) },
                                onNext = { onLoadKartuStok(state.kartuStokCode, state.kartuStokPage + 1, state.kartuStokSortDesc) }
                            )
                        }
                    }
                }
            }

            InventorySubTab.RESTOCK -> {
                RestockTabContent(
                    suggestions = state.lowStockSuggestions,
                    isLoading = state.isLowStockSuggestionsLoading,
                    errorMessage = state.lowStockSuggestionsError,
                    fromServer = state.lowStockFromServer,
                    onRefresh = onLoadLowStockSuggestions,
                    onCreatePoDraft = onCreatePoDraftFromRestock
                )
            }

            InventorySubTab.BRANCH_MUTATION -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (rbac.canBranchMutation) {
                        item {
                            FluentPrimaryButton(
                                text = "Buat Mutasi Antar Cabang",
                                leadingIcon = FluentIcons.Add,
                                onClick = { showBranchMutationSheet = true },
                                modifier = Modifier.fillMaxWidth().testTag("inv_new_branch_mutation_button")
                            )
                        }
                    }
                    if (state.isBranchMutationsLoading) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            }
                        }
                    } else if (state.branchMutations.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, colors.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "Belum ada riwayat mutasi antar cabang.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, colors.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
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
    }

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
                kartuQuery = row.kodeBarang
                activeTab = InventorySubTab.KARTU_STOK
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
                prefillMutationItemCode = row.kodeBarang
                showWarehouseMutationSheet = true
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
                    onLoadGudangStock(currentWhCode(), stockQuery, state.gudangStockPage, selectedSort)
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
                onLoadGudangStock(currentWhCode(), stockQuery, 1, selectedSort)
            }
        )
    }

    if (showKartuScanner) {
        BarcodeScannerDialog(
            title = "Pindai Barcode Kartu Stok",
            subtitle = "Pindai barcode atau SKU untuk menampilkan riwayat barang.",
            onDismiss = { showKartuScanner = false },
            onScanned = { raw ->
                showKartuScanner = false
                val clean = raw.trim()
                val match = catalogItems.findByBarcodeOrCode(clean)
                    ?: catalogItems.firstOrNull { it.name.equals(clean, true) }
                val codeToLoad = match?.id ?: clean
                kartuQuery = codeToLoad
                onLoadKartuStok(codeToLoad, 1, state.kartuStokSortDesc)
            }
        )
    }

    if (showWarehouseMutationSheet) {
        val whList = warehouseChoices.filter { it != "Semua" }
        WarehouseMutationSheet(
            warehouses = whList,
            catalogItems = catalogItems,
            isSubmitting = state.isSubmitting,
            initialItemCode = prefillMutationItemCode,
            onDismiss = {
                showWarehouseMutationSheet = false
                prefillMutationItemCode = null
            },
            onSubmit = { req ->
                onSubmitWarehouseMutation(req) {
                    showWarehouseMutationSheet = false
                    prefillMutationItemCode = null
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
            onDismiss = { showBranchMutationSheet = false },
            onSubmit = { req ->
                onSubmitBranchMutation(req) { showBranchMutationSheet = false }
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

@Composable
private fun CompactQuickActionButton(
    text: String,
    iconRes: Int,
    isPrimary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = FluentTheme.controls.button
    val shape = RoundedCornerShape(tokens.cornerRadius)
    val bgColor = if (isPrimary) tokens.primaryBg else tokens.secondaryBg
    val fgColor = if (isPrimary) tokens.primaryFg else tokens.secondaryFg
    val borderColor = if (isPrimary) tokens.primaryBorder else tokens.secondaryBorder
    Surface(
        shape = shape,
        color = bgColor,
        border = BorderStroke(tokens.borderWidth, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            FluentIcon(
                resId = iconRes,
                tint = fgColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = text,
                color = fgColor,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
