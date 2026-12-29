package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MasterItemEntity
import com.example.data.StockPolicy
import com.example.data.SupplierEntity
import com.example.ui.FormatUtils
import com.example.ui.ItemSortOption
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentEmptyState
import com.example.ui.components.FluentFieldLabel
import com.example.ui.components.FluentFilterChip
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSearchField
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentSubtleButton
import com.example.ui.components.FullScreenEditorTopBar
import com.example.ui.components.InfoBarSeverity
import com.example.ui.theme.FluentTheme

/**
 * Layar tunggal Katalog Produk bergaya POS Fluent UI 2:
 * - Tanpa multi-select / Pilih Semua: hanya tombol + di kanan item untuk masuk keranjang
 * - Default tampilan List vertikal ringkas dengan toggle ke Grid 2 kolom
 * - Menampilkan Harga Beli dan Harga Jual pada setiap produk
 * - Pencarian + Scan Barcode kamera + Filter Pemasok/Kategori + Floating Cart Pill Bar
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectPurchaseCatalogPickerScreen(
    items: List<MasterItemEntity>,
    suppliers: List<SupplierEntity>,
    onBack: () -> Unit,
    onProceed: (selectedItems: List<Pair<MasterItemEntity, Int>>, preferredSupplier: String) -> Unit,
    initialSelection: Map<String, Int> = emptyMap(),
    initialSupplierFilter: String = "Semua",
    isAppendingToDraft: Boolean = false,
    originLabel: String? = null
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias

    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }
    var selectedSupplier by remember(initialSupplierFilter) {
        mutableStateOf(initialSupplierFilter.ifBlank { "Semua" })
    }
    var selectedGroup by remember { mutableStateOf("Semua") }
    var selectedStockFilter by remember { mutableStateOf("Semua") }
    var selectedSortOption by remember { mutableStateOf(ItemSortOption.NEWEST) }
    var isGridMode by remember { mutableStateOf(false) } // Default: List vertikal ringkas
    var showFilterSheet by remember { mutableStateOf(false) }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var scanNotice by remember { mutableStateOf<Pair<String, InfoBarSeverity>?>(null) }

    // Map itemId -> qty (pre-seeded when reopened from Keranjang)
    val selectedQtyMap = remember(initialSelection) {
        mutableStateMapOf<String, Int>().apply {
            initialSelection.forEach { (id, qty) ->
                if (id.isNotBlank() && qty > 0) put(id, qty)
            }
        }
    }

    val itemById = remember(items) { items.associateBy { it.id } }

    val estimatedSubtotal by remember {
        derivedStateOf {
            selectedQtyMap.entries.sumOf { (id, qty) ->
                val price = itemById[id]?.cost?.coerceAtLeast(0L) ?: 0L
                price * qty.coerceAtLeast(0)
            }
        }
    }

    val totalSelectedQty by remember {
        derivedStateOf { selectedQtyMap.values.sum() }
    }

    val supplierOptions = remember(items, suppliers) {
        val fromItems = items.map { it.supplier.trim() }.filter { it.isNotBlank() && it != "-" }
        val fromMaster = suppliers.map { it.name.trim() }.filter { it.isNotBlank() }
        listOf("Semua") + (fromItems + fromMaster).distinct().sortedBy { it.lowercase() }
    }

    val groupOptions = remember(items) {
        listOf("Semua") + items.map { it.groupName.ifBlank { it.category }.trim() }
            .filter { it.isNotBlank() && it != "-" }
            .distinct()
            .sortedBy { it.lowercase() }
    }

    val filteredItems = remember(
        items,
        searchQuery,
        selectedSupplier,
        selectedGroup,
        selectedStockFilter,
        selectedSortOption
    ) {
        val q = searchQuery.trim().lowercase()
        val base = items.filter { item ->
            val matchSupplier = selectedSupplier == "Semua" ||
                item.supplier.equals(selectedSupplier, ignoreCase = true)
            val catLabel = item.groupName.ifBlank { item.category }.trim()
            val matchGroup = selectedGroup == "Semua" ||
                catLabel.equals(selectedGroup, ignoreCase = true) ||
                item.groupName.equals(selectedGroup, ignoreCase = true) ||
                item.category.equals(selectedGroup, ignoreCase = true)
            val matchStock = StockPolicy.matchesStockFilter(item, selectedStockFilter)
            val matchQuery = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.id.lowercase().contains(q) ||
                item.sku.lowercase().contains(q) ||
                item.factoryBarcode.lowercase().contains(q) ||
                item.supplier.lowercase().contains(q)
            matchSupplier && matchGroup && matchStock && matchQuery
        }
        when (selectedSortOption) {
            ItemSortOption.NEWEST -> base.sortedWith(MasterItemEntity.newestComparator)
            ItemSortOption.NAME_ASC -> base.sortedBy { it.name.lowercase() }
            ItemSortOption.NAME_DESC -> base.sortedByDescending { it.name.lowercase() }
            ItemSortOption.CODE_ASC -> base.sortedBy { it.id.lowercase() }
            ItemSortOption.PRICE_DESC -> base.sortedByDescending { it.price }
            ItemSortOption.PRICE_ASC -> base.sortedBy { it.price }
            ItemSortOption.STOCK_ASC -> base.sortedBy { it.stock }
            ItemSortOption.MAX_STOCK_DESC -> base.sortedWith(
                compareByDescending<MasterItemEntity> { it.maxStock }.thenBy { it.name.lowercase() }
            )
            ItemSortOption.MAX_STOCK_ASC -> base.sortedWith(
                compareBy<MasterItemEntity> { if (it.maxStock > 0) 0 else 1 }
                    .thenBy { it.maxStock }
                    .thenBy { it.name.lowercase() }
            )
        }
    }

    val activeFilterCount = (if (selectedSupplier != "Semua") 1 else 0) +
        (if (selectedGroup != "Semua") 1 else 0) +
        (if (selectedStockFilter != "Semua") 1 else 0) +
        (if (selectedSortOption != ItemSortOption.NEWEST) 1 else 0)

    if (showBarcodeScanner) {
        BarcodeScannerDialog(
            title = "Scan Barcode Produk",
            subtitle = "Barang otomatis ditambahkan (+1) ke keranjang",
            onDismiss = { showBarcodeScanner = false },
            onScanned = { code ->
                showBarcodeScanner = false
                val needle = code.trim()
                val match = items.firstOrNull { item ->
                    item.factoryBarcode.equals(needle, ignoreCase = true) ||
                        item.sku.equals(needle, ignoreCase = true) ||
                        item.id.equals(needle, ignoreCase = true)
                }
                if (match != null) {
                    val nextQty = (selectedQtyMap[match.id] ?: 0) + 1
                    selectedQtyMap[match.id] = nextQty
                    scanNotice = "+1 ${match.name} (qty $nextQty)" to InfoBarSeverity.SUCCESS
                } else {
                    searchQuery = needle
                    scanNotice = "Kode '$needle' belum cocok tepat — ditampilkan di pencarian." to InfoBarSeverity.WARNING
                }
            }
        )
    }

    if (showFilterSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            dragHandle = { FluentSheetHandle() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Filter Katalog Produk",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FluentSubtleButton(
                        text = "Reset",
                        onClick = {
                            selectedSupplier = "Semua"
                            selectedGroup = "Semua"
                            selectedStockFilter = "Semua"
                            selectedSortOption = ItemSortOption.NEWEST
                        },
                        contentColor = colors.accentBlue,
                        modifier = Modifier.testTag("direct_picker_filter_reset")
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FluentFieldLabel("Pemasok")
                    FluentDropdownChip(
                        selectedLabel = selectedSupplier,
                        options = supplierOptions,
                        onSelect = { selectedSupplier = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("direct_picker_supplier_dropdown")
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FluentFieldLabel("Kategori / Kelompok")
                    FluentDropdownChip(
                        selectedLabel = selectedGroup,
                        options = groupOptions,
                        onSelect = { selectedGroup = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("direct_picker_group_dropdown")
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FluentFieldLabel("Status Stok")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Semua", "Tersedia", "Menipis", "Habis", "Perlu Restok", "Over Stok").forEach { status ->
                            FluentFilterChip(
                                label = status,
                                selected = selectedStockFilter == status,
                                onClick = { selectedStockFilter = status },
                                modifier = Modifier.testTag("direct_picker_stock_${status.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FluentFieldLabel("Urutkan Berdasarkan")
                    FluentDropdownChip(
                        selectedLabel = selectedSortOption.label,
                        options = ItemSortOption.entries.map { it.label },
                        onSelect = { label ->
                            ItemSortOption.entries.firstOrNull { it.label == label }?.let {
                                selectedSortOption = it
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("direct_picker_sort_dropdown")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FluentSecondaryButton(
                        text = "Tutup",
                        onClick = { showFilterSheet = false },
                        modifier = Modifier.weight(1f)
                    )
                    FluentPrimaryButton(
                        text = "Terapkan",
                        onClick = { showFilterSheet = false },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("direct_picker_filter_apply")
                    )
                }
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("direct_purchase_picker_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                FullScreenEditorTopBar(
                    title = "Katalog Produk",
                    subtitle = originLabel?.takeIf { it.isNotBlank() }
                        ?: "${items.size} produk • ketuk + untuk tambah ke keranjang",
                    onBack = onBack,
                    actions = {
                        IconButton(
                            onClick = { isGridMode = !isGridMode },
                            modifier = Modifier.testTag("direct_picker_view_toggle")
                        ) {
                            FluentIcon(
                                resId = if (isGridMode) FluentIcons.TextBulletList else FluentIcons.GridFilled,
                                contentDescription = if (isGridMode) "Ganti ke tampilan list" else "Ganti ke tampilan grid",
                                tint = alias.brandForeground1,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                )

                // Search + Barcode Scanner + Horizontal Category Pills + Filter Pemasok
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 840.dp)
                        .padding(top = 8.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FluentSearchField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "Cari produk, barcode, atau SKU...",
                            modifier = Modifier
                                .weight(1f)
                                .testTag("direct_picker_search_input")
                        )
                        // Filter button dipindah ke antara Search dan Scan
                        Box {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (activeFilterCount > 0) colors.navPillActiveBg else colors.inputBackground,
                                border = BorderStroke(
                                    0.75.dp,
                                    if (activeFilterCount > 0) colors.accentBlue else colors.cardBorder
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(role = Role.Button) { showFilterSheet = true }
                                    .testTag("direct_picker_filter_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    FluentIcon(
                                        resId = FluentIcons.Filter,
                                        contentDescription = "Filter & urutkan katalog",
                                        tint = if (activeFilterCount > 0) colors.accentBlue else alias.neutralForeground1,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (activeFilterCount > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = colors.accentBlue,
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Text(
                                        text = "$activeFilterCount",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.accentBlue,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button) { showBarcodeScanner = true }
                                .testTag("direct_picker_barcode_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                FluentIcon(
                                    resId = FluentIcons.BarcodeScanner,
                                    contentDescription = "Scan barcode produk",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    // Horizontal Category Pill Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val quickCategories = remember(groupOptions) { groupOptions.take(10) }
                        quickCategories.forEach { cat ->
                            val selected = selectedGroup.equals(cat, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (selected) colors.accentBlue else colors.inputBackground,
                                border = BorderStroke(
                                    width = if (selected) 0.dp else 0.75.dp,
                                    color = if (selected) colors.accentBlue else colors.cardBorder
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable(role = Role.Tab) { selectedGroup = cat }
                                    .testTag("direct_picker_cat_$cat")
                            ) {
                                Text(
                                    text = cat,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else alias.neutralForeground1,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    // Ringkasan filter aktif & jumlah produk
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = buildString {
                                if (selectedSupplier != "Semua") append(selectedSupplier)
                                if (selectedStockFilter != "Semua") {
                                    if (isNotEmpty()) append(" • ")
                                    append("Stok $selectedStockFilter")
                                }
                                if (selectedSortOption != ItemSortOption.NEWEST) {
                                    if (isNotEmpty()) append(" • ")
                                    append(selectedSortOption.label)
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            text = "${filteredItems.size} produk",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    scanNotice?.let { (message, severity) ->
                        Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                            FluentInfoBar(
                                message = message,
                                severity = severity,
                                onDismiss = { scanNotice = null }
                            )
                        }
                    }
                }
                }

                HorizontalDivider(color = colors.dividerColor)

                // Virtualized Catalog Body (Default: List vertikal ringkas | Toggle: Grid 2 kolom)
                val bottomSpacer = if (selectedQtyMap.isNotEmpty()) 96.dp else 16.dp
                if (filteredItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        FluentEmptyState(
                            message = "Produk tidak ditemukan. Coba ubah kata kunci pencarian, kategori, atau filter pemasok."
                        )
                    }
                } else if (isGridMode) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 840.dp)
                                .testTag("direct_picker_grid"),
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 12.dp,
                                bottom = bottomSpacer
                            ),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filteredItems, key = { it.id }) { item ->
                                val qty = selectedQtyMap[item.id] ?: 0
                                CatalogGridProductCard(
                                    item = item,
                                    qty = qty,
                                    onAddOne = {
                                        selectedQtyMap[item.id] = (selectedQtyMap[item.id] ?: 0) + 1
                                    },
                                    onQtyChange = { next ->
                                        if (next <= 0) selectedQtyMap.remove(item.id)
                                        else selectedQtyMap[item.id] = next
                                    }
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 840.dp)
                                .testTag("direct_picker_list"),
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 10.dp,
                                bottom = bottomSpacer
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredItems, key = { it.id }) { item ->
                                val qty = selectedQtyMap[item.id] ?: 0
                                CatalogListProductCard(
                                    item = item,
                                    qty = qty,
                                    onAddOne = {
                                        selectedQtyMap[item.id] = (selectedQtyMap[item.id] ?: 0) + 1
                                    },
                                    onQtyChange = { next ->
                                        if (next <= 0) selectedQtyMap.remove(item.id)
                                        else selectedQtyMap[item.id] = next
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Floating Blue Cart Pill Bar
            AnimatedVisibility(
                visible = selectedQtyMap.isNotEmpty(),
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .widthIn(max = 840.dp)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = colors.accentBlue,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .clickable(role = Role.Button) {
                            val chosen = selectedQtyMap.entries.mapNotNull { (id, qty) ->
                                itemById[id]?.let { it to qty }
                            }
                            val preferredSup = if (selectedSupplier != "Semua") selectedSupplier else ""
                            onProceed(chosen, preferredSup)
                        }
                        .testTag("direct_picker_proceed_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            FluentIcon(
                                resId = FluentIcons.CartFilled,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "${selectedQtyMap.size} Item ($totalSelectedQty qty) • ${FormatUtils.formatRupiah(estimatedSubtotal)}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isAppendingToDraft) "Update" else "Keranjang",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            FluentIcon(
                                resId = FluentIcons.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogListProductCard(
    item: MasterItemEntity,
    qty: Int,
    onAddOne: () -> Unit,
    onQtyChange: (Int) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val inCart = qty > 0
    val stockColor = when {
        item.stock <= 0 -> colors.roseText
        item.stock <= 5 -> colors.amberText
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("direct_picker_item_${item.id}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (inCart) 1.25.dp else 0.75.dp,
            color = if (inCart) colors.accentBlue else colors.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FluentCategoryProductTile(
                productName = item.name,
                category = item.groupName.ifBlank { item.category },
                size = 42.dp,
                cornerRadius = 11.dp
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = alias.neutralForeground1,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append("Stok ${item.stock} ${item.unit.ifBlank { "PCS" }}")
                        if (item.supplier.isNotBlank() && item.supplier != "-") {
                            append(" • ${item.supplier}")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = stockColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (item.cost > 0L) "Beli ${FormatUtils.formatRupiah(item.cost)}" else "Beli -",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = colors.accentBlue,
                        maxLines = 1
                    )
                    Text(
                        text = if (item.price > 0L) "Jual ${FormatUtils.formatRupiah(item.price)}" else "Jual -",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Medium,
                        color = colors.emeraldText,
                        maxLines = 1
                    )
                }
            }

            if (!inCart) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onAddOne)
                        .testTag("direct_picker_inc_${item.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.accentBlue,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            FluentIcon(
                                resId = FluentIcons.AddSmall,
                                contentDescription = "Tambah ${item.name} ke keranjang",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { onQtyChange(qty - 1) }
                            .testTag("direct_picker_dec_${item.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            modifier = Modifier.size(28.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, colors.cardBorder)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                FluentIcon(
                                    resId = FluentIcons.SubtractSmall,
                                    contentDescription = "Kurangi qty ${item.name}",
                                    tint = alias.neutralForeground1,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "$qty",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = colors.accentBlue
                    )
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { onQtyChange(qty + 1) }
                            .testTag("direct_picker_inc_${item.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            modifier = Modifier.size(28.dp),
                            shape = CircleShape,
                            color = colors.accentBlue
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                FluentIcon(
                                    resId = FluentIcons.AddSmall,
                                    contentDescription = "Tambah qty ${item.name}",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogGridProductCard(
    item: MasterItemEntity,
    qty: Int,
    onAddOne: () -> Unit,
    onQtyChange: (Int) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val inCart = qty > 0
    val isLowStock = item.stock in 1..5
    val isOutOfStock = item.stock <= 0

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("direct_picker_item_${item.id}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (inCart) 1.5.dp else 0.75.dp,
            color = if (inCart) colors.accentBlue else colors.cardBorder
        ),
        shadowElevation = if (inCart) 2.dp else 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val stockBg = when {
                isOutOfStock -> colors.roseBg
                isLowStock -> colors.amberBg
                else -> colors.inputBackground
            }
            val stockFg = when {
                isOutOfStock -> colors.roseText
                isLowStock -> colors.amberText
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp),
                contentAlignment = Alignment.Center
            ) {
                FluentCategoryProductTile(
                    productName = item.name,
                    category = item.groupName.ifBlank { item.category },
                    size = 70.dp,
                    cornerRadius = 14.dp
                )
                if (inCart) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = stockBg,
                        modifier = Modifier.align(Alignment.TopStart)
                    ) {
                        Text(
                            text = "Stok: ${item.stock}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Medium,
                            color = stockFg,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (inCart) {
                    Surface(
                        shape = CircleShape,
                        color = colors.accentBlue,
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Text(
                            text = "$qty",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = alias.neutralForeground1,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (item.cost > 0L) "Beli ${FormatUtils.formatRupiah(item.cost)}" else "Beli -",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = colors.accentBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (item.price > 0L) "Jual ${FormatUtils.formatRupiah(item.price)}" else "Jual -",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Medium,
                    color = colors.emeraldText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!inCart) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = RoundedCornerShape(6.dp), color = stockBg) {
                        Text(
                            text = "Stok: ${item.stock}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Medium,
                            color = stockFg,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(role = Role.Button, onClick = onAddOne)
                            .testTag("direct_picker_inc_${item.id}"),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.accentBlue,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                FluentIcon(
                                    resId = FluentIcons.AddSmall,
                                    contentDescription = "Tambah ${item.name} ke keranjang",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { onQtyChange(qty - 1) }
                            .testTag("direct_picker_dec_${item.id}"),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.inputBackground,
                            border = BorderStroke(0.75.dp, colors.cardBorder),
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                FluentIcon(
                                    resId = FluentIcons.SubtractSmall,
                                    contentDescription = "Kurangi ${item.name}",
                                    tint = alias.neutralForeground1,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "$qty",
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = colors.accentBlue
                    )
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { onQtyChange(qty + 1) }
                            .testTag("direct_picker_inc_${item.id}"),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.accentBlue,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                FluentIcon(
                                    resId = FluentIcons.AddSmall,
                                    contentDescription = "Tambah ${item.name}",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
