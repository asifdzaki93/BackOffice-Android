package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
    onBack: () -> Unit
) {
    val colors = FluentTheme.colors
    BackHandler(onBack = onBack)

    // Perkaya data saran server dengan pemasok/satuan/minStock dari Master lokal
    val enrichedSuggestions = remember(suggestions, catalogByCode) {
        InventoryStockRules.enrichSuggestionsWithCatalog(suggestions, catalogByCode)
    }

    var searchQuery by remember { mutableStateOf("") }
    var supplierFilter by remember { mutableStateOf("Semua") }
    var sortOption by remember { mutableStateOf(RestockSortOption.CRITICAL) }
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
    val sortLabels = remember { RestockSortOption.entries.map { it.label } }

    val visibleRows = remember(enrichedSuggestions, supplierFilter, searchQuery, sortOption, overrideQtyByCode) {
        InventoryStockRules.filterAndSortRestockSuggestions(
            suggestions = enrichedSuggestions,
            supplierFilter = supplierFilter,
            query = searchQuery,
            sortOption = sortOption,
            overrideQtyByCode = overrideQtyByCode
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

        // Panel Kontrol: Cari + Filter Pemasok + Urutkan
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                placeholder = { Text("Cari SKU, nama barang, atau pemasok…") },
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
                    .fillMaxWidth()
                    .testTag("inv_restock_search_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentDropdownChip(
                    selectedLabel = if (supplierFilter == "Semua") "Pemasok: Semua" else supplierFilter,
                    options = supplierOptions,
                    onSelect = { supplierFilter = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("inv_restock_supplier_filter")
                )
                FluentDropdownChip(
                    selectedLabel = sortOption.label,
                    options = sortLabels,
                    onSelect = { picked ->
                        sortOption = RestockSortOption.entries.firstOrNull { it.label == picked }
                            ?: RestockSortOption.CRITICAL
                    },
                    modifier = Modifier
                        .weight(0.95f)
                        .testTag("inv_restock_sort_filter")
                )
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
                    if (supplierFilter != "Semua" || searchQuery.isNotBlank()) {
                        FluentSubtleButton(
                            text = "Reset",
                            onClick = {
                                supplierFilter = "Semua"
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
                                text = if (supplierFilter != "Semua" || searchQuery.isNotBlank()) {
                                    "Tidak ada item cocok"
                                } else {
                                    "Stok aman semua"
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (supplierFilter != "Semua" || searchQuery.isNotBlank()) {
                                    "Ubah filter pemasok atau kata kunci pencarian."
                                } else {
                                    "Belum ada barang habis/menipis yang perlu dibuatkan PO."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (supplierFilter != "Semua" || searchQuery.isNotBlank()) {
                                FluentSecondaryButton(
                                    text = "Reset Filter",
                                    leadingIcon = FluentIcons.FilterDismiss,
                                    onClick = {
                                        supplierFilter = "Semua"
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
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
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
                    onClick = {
                        val payload = selectedRows.map { row ->
                            val finalQty = InventoryStockRules.effectiveOrderQty(row, overrideQtyByCode)
                            if (finalQty == row.suggestedQty) row else row.copy(suggestedQty = finalQty)
                        }
                        onCreatePoDraft(payload)
                    },
                    modifier = Modifier.testTag("inv_restock_create_po_btn")
                )
            }
        }
    }

    // Dialog ubah angka order cepat (memudahkan edit jumlah besar tanpa tekan + berulang)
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
    val metaLine = remember(row.stokAkhir, row.stokMin, row.satuan, supplierText) {
        buildString {
            append("Sisa ${row.stokAkhir}/${row.stokMin} ${row.satuan.ifBlank { "PCS" }}")
            if (supplierText != null) append(" • $supplierText")
        }
    }
    FluentCard(
        borderColor = fluentSelectableCardBorder(isSelected),
        backgroundColor = fluentSelectableCardBackground(isSelected),
        contentPadding = PaddingValues(start = 6.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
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
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isEdited) {
                            Text(
                                text = "Diubah (default ${row.suggestedQty})",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accentBlue,
                                maxLines = 1
                            )
                        }
                    }
                    // Kontrol stepper jumlah order ringkas di sisi kanan baris bawah
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isEdited) colors.navPillActiveBg else colors.inputBackground)
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = orderQty > 1, onClick = onDecrement)
                                .testTag("inv_restock_qty_dec_${row.kodeBarang}"),
                            contentAlignment = Alignment.Center
                        ) {
                            FluentIcon(
                                resId = FluentIcons.SubtractSmall,
                                contentDescription = "Kurangi jumlah order",
                                tint = if (orderQty > 1) colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onTapQty)
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                .testTag("inv_restock_qty_btn_${row.kodeBarang}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "+$orderQty",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = colors.accentBlue,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onIncrement)
                                .testTag("inv_restock_qty_inc_${row.kodeBarang}"),
                            contentAlignment = Alignment.Center
                        ) {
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
