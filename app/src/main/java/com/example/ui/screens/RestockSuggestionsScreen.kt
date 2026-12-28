package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MasterItemEntity
import com.example.data.api.LowStockSuggestionRow
import com.example.data.api.MasterLookupStore
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSelectableAvatar
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentSubtleButton
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.fluentSelectableCardBackground
import com.example.ui.components.fluentSelectableCardBorder
import com.example.ui.theme.FluentTheme

/**
 * Halaman penuh (full-screen) Saran Restok Kritis yang ringan dan ter-virtualisasi
 * untuk ratusan hingga ribuan produk:
 * - Memperkaya Pemasok dari Master Data lokal
 * - Filter Pemasok + Pencarian + Sort By (Paling kritis, Nama A-Z, Qty terbanyak, Pemasok)
 * - Ubah jumlah order dari default reorder (stepper - / + atau ketuk angka)
 * - Seleksi cepat O(1) dengan Set<String>
 */
@Composable
internal fun RestockSuggestionsScreen(
    suggestions: List<LowStockSuggestionRow>,
    catalogByCode: Map<String, MasterItemEntity>,
    isLoading: Boolean,
    errorMessage: String?,
    fromServer: Boolean,
    onRefresh: () -> Unit,
    onCreatePoDraft: (List<LowStockSuggestionRow>) -> Unit,
    onCreateDirectPurchase: ((List<LowStockSuggestionRow>) -> Unit)? = null,
    onBack: () -> Unit
) {
    val colors = FluentTheme.colors
    BackHandler(onBack = onBack)

    // Perkaya data saran server dengan pemasok/satuan/minStock dari Master lokal
    val enrichedSuggestions = remember(suggestions, catalogByCode) {
        InventoryStockRules.enrichSuggestionsWithCatalog(suggestions, catalogByCode)
    }

    var searchQuery by remember { mutableStateOf("") }
    var filterState by remember { mutableStateOf(RestockFilterState()) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var selectedCodes by remember { mutableStateOf<Set<String>>(emptySet()) }
    var overrideQtyByCode by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var editingQtyRow by remember { mutableStateOf<LowStockSuggestionRow?>(null) }

    val supplierOptions = remember(enrichedSuggestions, catalogByCode) {
        val fromSuggestions = enrichedSuggestions
            .map { it.pemasok.trim() }
            .filter { it.isNotBlank() && it != "-" }
        val fromCatalog = catalogByCode.values
            .map { it.supplier.trim() }
            .filter { it.isNotBlank() && it != "-" }
        val hasMissingSupplier = enrichedSuggestions.any { it.pemasok.isBlank() || it.pemasok == "-" }
        buildList {
            add("Semua")
            if (hasMissingSupplier) add("Tanpa Pemasok")
            addAll((fromSuggestions + fromCatalog).distinct().sortedBy { it.lowercase() })
        }
    }
    val groupOptions = remember(enrichedSuggestions, catalogByCode) {
        val fromSuggestions = enrichedSuggestions
            .mapNotNull { catalogByCode[it.kodeBarang.trim().uppercase()]?.groupName?.trim() }
            .filter { it.isNotBlank() && it != "-" }
        val fromCatalog = catalogByCode.values
            .map { it.groupName.trim() }
            .filter { it.isNotBlank() && it != "-" }
        val hasMissingGroup = enrichedSuggestions.any {
            val g = catalogByCode[it.kodeBarang.trim().uppercase()]?.groupName?.trim().orEmpty()
            g.isBlank() || g == "-"
        }
        buildList {
            add("Semua")
            if (hasMissingGroup) add("Tanpa Kelompok")
            addAll((fromSuggestions + fromCatalog).distinct().sortedBy { it.lowercase() })
        }
    }

    val visibleRows = remember(enrichedSuggestions, filterState, searchQuery, overrideQtyByCode, catalogByCode) {
        InventoryStockRules.filterAndSortRestockSuggestions(
            suggestions = enrichedSuggestions,
            supplierFilter = filterState.supplier,
            query = searchQuery,
            sortOption = filterState.sort,
            overrideQtyByCode = overrideQtyByCode,
            groupFilter = filterState.groupName,
            stockLessThan = filterState.stockLessThan,
            stockGreaterThan = filterState.stockGreaterThan,
            catalogByCode = catalogByCode
        )
    }
    val visibleCodeSet = remember(visibleRows) {
        visibleRows.mapTo(HashSet(visibleRows.size)) { it.kodeBarang }
    }
    val allVisibleSelected = visibleCodeSet.isNotEmpty() && selectedCodes.containsAll(visibleCodeSet)

    val selectedRows = remember(enrichedSuggestions, selectedCodes) {
        if (selectedCodes.isEmpty()) emptyList()
        else enrichedSuggestions.filter { it.kodeBarang in selectedCodes }
    }
    val totalSelectedUnits = remember(selectedRows, overrideQtyByCode) {
        selectedRows.sumOf { InventoryStockRules.effectiveOrderQty(it, overrideQtyByCode) }
    }

    fun toggleSelect(code: String) {
        selectedCodes = if (code in selectedCodes) selectedCodes - code else selectedCodes + code
    }

    fun updateOrderQty(row: LowStockSuggestionRow, newQty: Int) {
        val clamped = newQty.coerceIn(1, 999_999)
        overrideQtyByCode = if (clamped == row.suggestedQty.coerceAtLeast(1)) {
            overrideQtyByCode - row.kodeBarang
        } else {
            overrideQtyByCode + (row.kodeBarang to clamped)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("inv_restock_suggestions_page")
    ) {
        // Header halaman penuh
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("inv_restock_back_btn")
                ) {
                    FluentIcon(
                        resId = FluentIcons.ArrowLeft,
                        contentDescription = "Kembali",
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(
                        text = "Saran Restok Kritis",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (fromServer) {
                            "${enrichedSuggestions.size} barang perlu restok • Data server"
                        } else {
                            "${enrichedSuggestions.size} barang perlu restok • Stok lokal"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !isLoading,
                    modifier = Modifier.testTag("inv_restock_refresh_btn")
                ) {
                    FluentIcon(
                        resId = FluentIcons.ArrowSync,
                        contentDescription = "Muat ulang saran restok",
                        tint = if (isLoading) MaterialTheme.colorScheme.onSurfaceVariant else colors.accentBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        HorizontalDivider(color = colors.dividerColor)

        // Panel Kontrol: Cari + Tombol Filter di samping + Chip Filter Aktif
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    placeholder = { Text("Cari SKU, nama, pemasok…") },
                    leadingIcon = {
                        FluentIcon(resId = FluentIcons.Search, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                FluentIcon(
                                    resId = FluentIcons.Dismiss,
                                    contentDescription = "Hapus pencarian",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("inv_restock_search_input")
                )
                InventoryFilterButton(
                    activeCount = filterState.activeCount,
                    onClick = { showFilterSheet = true },
                    buttonTestTag = "inv_restock_filter_btn"
                )
            }

            // Preset cepat kondisi stok (terintegrasi ke stockLessThan/stockGreaterThan)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("inv_restock_condition_strip"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isAllCond = filterState.stockLessThan == null && filterState.stockGreaterThan == null
                val isOutCond = filterState.stockLessThan == 1 && filterState.stockGreaterThan == null
                val isLowCond = filterState.stockLessThan == 5 && filterState.stockGreaterThan == 0
                val isSafeCond = filterState.stockLessThan == null && filterState.stockGreaterThan == 4
                val isOverCond = filterState.stockLessThan == null && filterState.stockGreaterThan == 20
                RestockPresetChip(
                    label = "Semua",
                    selected = isAllCond,
                    onClick = { filterState = filterState.copy(stockLessThan = null, stockGreaterThan = null) },
                    testTag = "inv_restock_preset_all"
                )
                RestockPresetChip(
                    label = "Habis",
                    selected = isOutCond,
                    onClick = { filterState = filterState.copy(stockLessThan = 1, stockGreaterThan = null) },
                    testTag = "inv_restock_preset_out"
                )
                RestockPresetChip(
                    label = "Menipis < 5",
                    selected = isLowCond,
                    onClick = { filterState = filterState.copy(stockLessThan = 5, stockGreaterThan = 0) },
                    testTag = "inv_restock_preset_low"
                )
                RestockPresetChip(
                    label = "Aman",
                    selected = isSafeCond,
                    onClick = { filterState = filterState.copy(stockLessThan = null, stockGreaterThan = 4) },
                    testTag = "inv_restock_preset_safe"
                )
                RestockPresetChip(
                    label = "Overstock > 20",
                    selected = isOverCond,
                    onClick = { filterState = filterState.copy(stockLessThan = null, stockGreaterThan = 20) },
                    testTag = "inv_restock_preset_over"
                )
            }

            if (filterState.activeCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("inv_restock_active_filter_strip"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (filterState.supplier != "Semua") {
                        ActiveFilterChip(
                            label = "Pemasok: ${filterState.supplier}",
                            onDismiss = { filterState = filterState.copy(supplier = "Semua") },
                            tag = "inv_restock_chip_supplier"
                        )
                    }
                    if (filterState.groupName != "Semua") {
                        ActiveFilterChip(
                            label = "Kelompok: ${filterState.groupName}",
                            onDismiss = { filterState = filterState.copy(groupName = "Semua") },
                            tag = "inv_restock_chip_group"
                        )
                    }
                    if (filterState.stockGreaterThan != null) {
                        ActiveFilterChip(
                            label = "Stok > ${filterState.stockGreaterThan}",
                            onDismiss = { filterState = filterState.copy(stockGreaterThan = null) },
                            tag = "inv_restock_chip_stock_gt"
                        )
                    }
                    if (filterState.stockLessThan != null) {
                        ActiveFilterChip(
                            label = "Stok < ${filterState.stockLessThan}",
                            onDismiss = { filterState = filterState.copy(stockLessThan = null) },
                            tag = "inv_restock_chip_stock_lt"
                        )
                    }
                    if (filterState.sort != RestockSortOption.CRITICAL) {
                        ActiveFilterChip(
                            label = "Urut: ${filterState.sort.label}",
                            onDismiss = { filterState = filterState.copy(sort = RestockSortOption.CRITICAL) },
                            tag = "inv_restock_chip_sort"
                        )
                    }
                    if (filterState.activeCount >= 2) {
                        FluentSubtleButton(
                            text = "Reset",
                            onClick = { filterState = RestockFilterState() },
                            modifier = Modifier.testTag("inv_restock_active_reset_btn")
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${visibleRows.size} ditampilkan" +
                        if (selectedCodes.isNotEmpty()) " • ${selectedCodes.size} dipilih" else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selectedCodes.isNotEmpty()) colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (filterState.activeCount > 0 || searchQuery.isNotBlank()) {
                        FluentSubtleButton(
                            text = "Reset",
                            onClick = {
                                filterState = RestockFilterState()
                                searchQuery = ""
                            }
                        )
                    }
                    FluentSubtleButton(
                        text = if (allVisibleSelected) "Batal Pilih" else "Pilih Semua",
                        onClick = {
                            selectedCodes = if (allVisibleSelected) {
                                selectedCodes - visibleCodeSet
                            } else {
                                selectedCodes + visibleCodeSet
                            }
                        },
                        modifier = Modifier.testTag("inv_restock_select_all_btn")
                    )
                }
            }
        }
        HorizontalDivider(color = colors.dividerColor)

        if (!errorMessage.isNullOrBlank()) {
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                FluentInfoBar(message = errorMessage, severity = InfoBarSeverity.INFO)
            }
        }

        // Daftar Ter-Virtualisasi (ringan untuk ratusan hingga ribuan item)
        when {
            isLoading && enrichedSuggestions.isEmpty() -> {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        Text("Menyiapkan saran restok…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            visibleRows.isEmpty() -> {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    FluentCard(contentPadding = PaddingValues(20.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FluentIcon(
                                resId = FluentIcons.CheckmarkCircleFilled,
                                tint = colors.emeraldText,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = if (filterState.activeCount > 0 || searchQuery.isNotBlank()) {
                                    "Tidak ada item cocok"
                                } else {
                                    "Stok aman semua"
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (filterState.activeCount > 0 || searchQuery.isNotBlank()) {
                                    "Ubah filter pemasok, kelompok, batas stok, atau kata kunci."
                                } else {
                                    "Belum ada barang habis/menipis yang perlu dibuatkan PO."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (filterState.activeCount > 0 || searchQuery.isNotBlank()) {
                                FluentSecondaryButton(
                                    text = "Reset Filter",
                                    leadingIcon = FluentIcons.FilterDismiss,
                                    onClick = {
                                        filterState = RestockFilterState()
                                        searchQuery = ""
                                    }
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = visibleRows,
                        key = { it.kodeBarang }
                    ) { row ->
                        val isSelected = row.kodeBarang in selectedCodes
                        val orderQty = InventoryStockRules.effectiveOrderQty(row, overrideQtyByCode)
                        val isEdited = orderQty != row.suggestedQty.coerceAtLeast(1)
                        RestockSuggestionCardRow(
                            row = row,
                            orderQty = orderQty,
                            isEdited = isEdited,
                            isSelected = isSelected,
                            onToggleSelect = { toggleSelect(row.kodeBarang) },
                            onDecrement = { updateOrderQty(row, orderQty - 1) },
                            onIncrement = { updateOrderQty(row, orderQty + 1) },
                            onTapQty = { editingQtyRow = row }
                        )
                    }
                }
            }
        }

        // Sticky Bottom Action Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, colors.cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            val buildPayload: () -> List<LowStockSuggestionRow> = {
                selectedRows.map { row ->
                    val finalQty = InventoryStockRules.effectiveOrderQty(row, overrideQtyByCode)
                    if (finalQty == row.suggestedQty) row else row.copy(suggestedQty = finalQty)
                }
            }
            if (onCreateDirectPurchase != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedRows.size} barang dipilih",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (selectedRows.isNotEmpty()) {
                                "Total $totalSelectedUnits unit"
                            } else {
                                "Pilih item & ubah qty bila perlu"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FluentSecondaryButton(
                            text = "Beli Langsung",
                            leadingIcon = FluentIcons.Money,
                            enabled = selectedRows.isNotEmpty(),
                            onClick = { onCreateDirectPurchase(buildPayload()) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("inv_restock_direct_purchase_btn")
                        )
                        FluentPrimaryButton(
                            text = "Buat Draf PO (${selectedRows.size})",
                            leadingIcon = FluentIcons.CartRegular,
                            enabled = selectedRows.isNotEmpty(),
                            onClick = { onCreatePoDraft(buildPayload()) },
                            modifier = Modifier
                                .weight(1.15f)
                                .testTag("inv_restock_create_po_btn")
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${selectedRows.size} barang dipilih",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (selectedRows.isNotEmpty()) {
                                "Total order $totalSelectedUnits unit"
                            } else {
                                "Pilih item & ubah qty bila perlu"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FluentPrimaryButton(
                        text = "Buat Draf PO (${selectedRows.size})",
                        leadingIcon = FluentIcons.CartRegular,
                        enabled = selectedRows.isNotEmpty(),
                        onClick = { onCreatePoDraft(buildPayload()) },
                        modifier = Modifier.testTag("inv_restock_create_po_btn")
                    )
                }
            }
        }
    }

    // Dialog ubah angka order cepat (memudahkan edit jumlah besar tanpa tekan + berulang)
    if (showFilterSheet) {
        RestockFilterSheet(
            filter = filterState,
            supplierOptions = supplierOptions,
            groupOptions = groupOptions,
            onDismiss = { showFilterSheet = false },
            onApply = { applied ->
                filterState = applied
                showFilterSheet = false
            }
        )
    }

    editingQtyRow?.let { row ->
        val defaultQty = row.suggestedQty.coerceAtLeast(1)
        val initialQty = InventoryStockRules.effectiveOrderQty(row, overrideQtyByCode)
        var textValue by remember(row.kodeBarang) { mutableStateOf(initialQty.toString()) }
        val parsed = textValue.trim().toIntOrNull()
        val isValid = parsed != null && parsed in 1..999_999

        AlertDialog(
            onDismissRequest = { editingQtyRow = null },
            title = {
                Text(
                    text = "Ubah Jumlah Order",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = row.namaBarang.ifBlank { row.kodeBarang },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Sisa ${row.stokAkhir} / Min ${row.stokMin} ${row.satuan} • Default reorder: $defaultQty",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = textValue,
                        onValueChange = { raw -> textValue = raw.filter { it.isDigit() }.take(6) },
                        label = { Text("Jumlah Order (${row.satuan})") },
                        singleLine = true,
                        isError = textValue.isNotBlank() && !isValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inv_restock_qty_input")
                    )
                    if (initialQty != defaultQty) {
                        FluentSubtleButton(
                            text = "Kembalikan ke default ($defaultQty)",
                            onClick = { textValue = defaultQty.toString() }
                        )
                    }
                }
            },
            confirmButton = {
                FluentPrimaryButton(
                    text = "Simpan",
                    enabled = isValid,
                    onClick = {
                        parsed?.let { updateOrderQty(row, it) }
                        editingQtyRow = null
                    },
                    modifier = Modifier.testTag("inv_restock_qty_save_btn")
                )
            },
            dismissButton = {
                FluentSubtleButton(
                    text = "Batal",
                    onClick = { editingQtyRow = null }
                )
            }
        )
    }
}

@Composable
private fun RestockSuggestionCardRow(
    row: LowStockSuggestionRow,
    orderQty: Int,
    isEdited: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onTapQty: () -> Unit
) {
    val colors = FluentTheme.colors
    val statusColor = if (row.stokAkhir <= 0) colors.roseText else colors.amberText
    val supplierText = row.pemasok.trim().takeIf { it.isNotEmpty() && it != "-" }
    val stockLine = remember(row.stokAkhir, row.stokMin, row.satuan) {
        "Sisa ${row.stokAkhir}/${row.stokMin} ${row.satuan.ifBlank { "PCS" }}"
    }
    FluentCard(
        borderColor = fluentSelectableCardBorder(isSelected),
        backgroundColor = fluentSelectableCardBackground(isSelected),
        contentPadding = PaddingValues(start = 6.dp, end = 2.dp, top = 8.dp, bottom = 6.dp),
        onClick = onToggleSelect,
        modifier = Modifier.testTag("inv_restock_row_${row.kodeBarang}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FluentSelectableAvatar(
                iconRes = FluentIcons.BoxRegular,
                iconTint = statusColor,
                iconBg = if (row.stokAkhir <= 0) colors.roseBg else colors.amberBg,
                isSelected = isSelected,
                isSelectionMode = true,
                contentDesc = "Pilih ${row.namaBarang.ifBlank { row.kodeBarang }}",
                onToggleSelect = onToggleSelect
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.namaBarang.ifBlank { row.kodeBarang },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 10.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = stockLine,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (supplierText != null) {
                            Text(
                                text = supplierText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    // Stepper ringkas di kanan dengan tombol lingkaran Fluent & info default/order di bawah angka
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(
                                    enabled = orderQty > 1,
                                    role = Role.Button,
                                    onClick = onDecrement
                                )
                                .testTag("inv_restock_qty_dec_${row.kodeBarang}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (orderQty > 1) colors.cardBorder else colors.dividerColor
                                ),
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    FluentIcon(
                                        resId = FluentIcons.SubtractSmall,
                                        contentDescription = "Kurangi jumlah order",
                                        tint = if (orderQty > 1) colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button, onClick = onTapQty)
                                .testTag("inv_restock_qty_btn_${row.kodeBarang}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isEdited) colors.navPillActiveBg else colors.inputBackground)
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "+$orderQty",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFeatureSettings = "tnum",
                                        lineHeight = 14.sp
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accentBlue,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (isEdited) "def ${row.suggestedQty}" else "order",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        lineHeight = 10.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isEdited) colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(role = Role.Button, onClick = onIncrement)
                                .testTag("inv_restock_qty_inc_${row.kodeBarang}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isEdited) colors.navPillActiveBg else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isEdited) colors.accentBlue.copy(alpha = 0.5f) else colors.cardBorder
                                ),
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    FluentIcon(
                                        resId = FluentIcons.AddSmall,
                                        contentDescription = "Tambah jumlah order",
                                        tint = colors.accentBlue,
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
}

@Composable
private fun RestockPresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = FluentTheme.colors
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) colors.navPillActiveBg else colors.inputBackground,
        border = BorderStroke(
            0.75.dp,
            if (selected) colors.accentBlue else colors.cardBorder
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

/**
 * Bottom sheet filter Saran Restok Kritis:
 * - Rentang stok (Kurang dari / Lebih dari)
 * - Pemasok & Kelompok
 * - Urutkan (Paling kritis, Nama A-Z/Z-A, Stok terkecil/terbesar, Qty order, Pemasok)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RestockFilterSheet(
    filter: RestockFilterState,
    supplierOptions: List<String>,
    groupOptions: List<String>,
    onDismiss: () -> Unit,
    onApply: (RestockFilterState) -> Unit
) {
    val colors = FluentTheme.colors
    var draft by remember(filter) { mutableStateOf(filter) }
    var lessThanText by remember(filter) { mutableStateOf(filter.stockLessThan?.toString().orEmpty()) }
    var greaterThanText by remember(filter) { mutableStateOf(filter.stockGreaterThan?.toString().orEmpty()) }

    val lessThanVal = lessThanText.toIntOrNull()
    val greaterThanVal = greaterThanText.toIntOrNull()
    val lessThanInvalid = lessThanText.isNotEmpty() && lessThanVal == null
    val greaterThanInvalid = greaterThanText.isNotEmpty() && greaterThanVal == null
    val rangeInvalid = lessThanVal != null && greaterThanVal != null && greaterThanVal >= lessThanVal
    val canApply = !lessThanInvalid && !greaterThanInvalid && !rangeInvalid

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { FluentSheetHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 20.dp)
                .testTag("inv_restock_filter_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Filter Saran Restok",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Saring berdasarkan pemasok, kelompok, batas stok, dan urutan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FluentCard(contentPadding = PaddingValues(0.dp), modifier = Modifier.fillMaxWidth()) {
                InventorySectionHeader(text = "STOK SAAT INI")
                HorizontalDivider(color = colors.dividerColor)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        StockThresholdFilterField(
                            label = "Kurang dari (<)",
                            iconRes = FluentIcons.SubtractSmall,
                            iconTint = colors.amberText,
                            iconBg = colors.amberBg,
                            value = lessThanText,
                            placeholder = "Cth: 5",
                            isError = lessThanInvalid || rangeInvalid,
                            onValueChange = { raw ->
                                val cleaned = sanitizeSignedIntInput(raw)
                                lessThanText = cleaned
                                draft = draft.copy(stockLessThan = cleaned.toIntOrNull())
                            },
                            testTag = "inv_restock_stock_lt_input",
                            modifier = Modifier.weight(1f)
                        )
                        StockThresholdFilterField(
                            label = "Lebih dari (>)",
                            iconRes = FluentIcons.AddSmall,
                            iconTint = colors.emeraldText,
                            iconBg = colors.emeraldBg,
                            value = greaterThanText,
                            placeholder = "Cth: -10",
                            isError = greaterThanInvalid || rangeInvalid,
                            onValueChange = { raw ->
                                val cleaned = sanitizeSignedIntInput(raw)
                                greaterThanText = cleaned
                                draft = draft.copy(stockGreaterThan = cleaned.toIntOrNull())
                            },
                            testTag = "inv_restock_stock_gt_input",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rangeInvalid) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FluentIcon(
                                resId = FluentIcons.ErrorCircleFilled,
                                contentDescription = null,
                                tint = colors.roseText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Nilai 'Lebih dari' harus lebih kecil dari 'Kurang dari'.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.roseText
                            )
                        }
                    }
                }
            }

            FluentCard(contentPadding = PaddingValues(0.dp), modifier = Modifier.fillMaxWidth()) {
                InventorySectionHeader(text = "PEMASOK & KELOMPOK")
                HorizontalDivider(color = colors.dividerColor)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Pemasok",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FluentDropdownChip(
                            selectedLabel = draft.supplier,
                            options = supplierOptions,
                            onSelect = { draft = draft.copy(supplier = it) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("inv_restock_supplier_filter")
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Kelompok",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FluentDropdownChip(
                            selectedLabel = draft.groupName,
                            options = groupOptions,
                            onSelect = { draft = draft.copy(groupName = it) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("inv_restock_group_filter")
                        )
                    }
                }
            }

            FluentCard(contentPadding = PaddingValues(0.dp), modifier = Modifier.fillMaxWidth()) {
                InventorySectionHeader(text = "URUTAN")
                HorizontalDivider(color = colors.dividerColor)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Urutkan berdasarkan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FluentDropdownChip(
                        selectedLabel = draft.sort.label,
                        options = RestockSortOption.entries.map { it.label },
                        onSelect = { label ->
                            val resolved = RestockSortOption.entries.firstOrNull { it.label == label }
                                ?: RestockSortOption.CRITICAL
                            draft = draft.copy(sort = resolved)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inv_restock_sort_filter")
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FluentSecondaryButton(
                    text = "Reset",
                    leadingIcon = FluentIcons.FilterDismiss,
                    onClick = {
                        draft = RestockFilterState()
                        lessThanText = ""
                        greaterThanText = ""
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("inv_restock_filter_reset_btn")
                )
                FluentPrimaryButton(
                    text = "Terapkan",
                    leadingIcon = FluentIcons.Checkmark,
                    enabled = canApply,
                    onClick = {
                        onApply(
                            draft.copy(
                                stockLessThan = lessThanVal,
                                stockGreaterThan = greaterThanVal
                            )
                        )
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("inv_restock_filter_apply_btn")
                )
            }
        }
    }
}
