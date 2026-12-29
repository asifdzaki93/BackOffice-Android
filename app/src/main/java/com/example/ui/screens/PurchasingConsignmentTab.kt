package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.api.ConsignmentRow
import com.example.data.api.ConsignmentSettleRequest
import com.example.ui.FormatUtils
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentCheckBox
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentFieldLabel
import com.example.ui.components.FluentFormSection
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPillButton
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSelectableAvatar
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentSubtleButton
import com.example.ui.components.FluentTextBox
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.StatusBadge
import com.example.ui.components.fluentSelectableCardBackground
import com.example.ui.components.fluentSelectableCardBorder
import com.example.ui.theme.FluentTheme

internal enum class ConsignmentSortOption(val label: String) {
    VALUE_DESC("Nilai Terbesar"),
    STOCK_DESC("Stok Terbanyak"),
    NAME_ASC("Nama A–Z"),
    SUPPLIER_ASC("Pemasok")
}

internal enum class ConsignmentStockFilter(val label: String) {
    ALL("Semua"),
    IN_STOCK("Ada Stok"),
    OUT_OF_STOCK("Habis")
}

internal data class ConsignmentFilterState(
    val supplier: String = "Semua",
    val stockFilter: ConsignmentStockFilter = ConsignmentStockFilter.ALL,
    val sort: ConsignmentSortOption = ConsignmentSortOption.VALUE_DESC
) {
    val activeCount: Int
        get() = (if (supplier != "Semua") 1 else 0) +
            (if (stockFilter != ConsignmentStockFilter.ALL) 1 else 0) +
            (if (sort != ConsignmentSortOption.VALUE_DESC) 1 else 0)
}

internal data class ConsignmentSettleTarget(
    val supplierCode: String,
    val supplierName: String,
    val items: List<ConsignmentRow>
) {
    val totalStockValue: Long get() = items.sumOf { it.nilaiStok.coerceAtLeast(0L) }
    val totalHakPemasok: Long get() = items.sumOf { it.hakPemasok.coerceAtLeast(0L) }
    val totalSudahDibayar: Long get() = items.sumOf { it.sudahDibayar.coerceAtLeast(0L) }
    val totalSisaHak: Long get() = items.sumOf { it.sisaHak }.coerceAtLeast(0L)
}

/**
 * Merender daftar barang konsinyasi yang dikelompokkan per pemasok dengan kartu ringkas.
 * Ringkasan KPI dan baris pencarian/filter dipindahkan ke header utama halaman Pembelian
 * agar sejajar dengan tab Beli, Hutang, dan Retur.
 */
internal fun LazyListScope.consignmentTabContent(
    rows: List<ConsignmentRow>,
    filteredRows: List<ConsignmentRow>,
    selectedKeys: Set<String>,
    hasActiveFilterOrSearch: Boolean,
    isLoading: Boolean,
    error: String?,
    onResetFilters: () -> Unit,
    onRefresh: () -> Unit,
    onToggleSelect: (ConsignmentRow) -> Unit,
    onSelectSupplierBatch: (List<ConsignmentRow>) -> Unit,
    onSettleSingle: (ConsignmentRow) -> Unit,
    onSettleSupplierGroup: (List<ConsignmentRow>) -> Unit
) {
    when {
        isLoading -> {
            item(key = "consignment_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Memuat barang konsinyasi...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        !error.isNullOrBlank() -> {
            item(key = "consignment_error") {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FluentInfoBar(message = error, severity = InfoBarSeverity.ERROR)
                    FluentSecondaryButton(
                        text = "Coba Lagi",
                        leadingIcon = FluentIcons.ArrowSync,
                        onClick = onRefresh,
                        modifier = Modifier.fillMaxWidth().testTag("consignment_retry_btn")
                    )
                }
            }
        }
        rows.isEmpty() -> {
            item(key = "consignment_empty_all") {
                FluentCard(
                    contentPadding = PaddingValues(20.dp),
                    modifier = Modifier
                        .padding(horizontal = 14.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FluentIcon(
                            resId = FluentIcons.BoxRegular,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                        Text("Belum ada barang konsinyasi", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Barang yang ditandai sebagai konsinyasi pada Master Barang dan memiliki stok titipan akan tampil di sini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        FluentSecondaryButton(
                            text = "Muat Ulang",
                            leadingIcon = FluentIcons.ArrowSync,
                            onClick = onRefresh,
                            modifier = Modifier.testTag("consignment_reload_empty_btn")
                        )
                    }
                }
            }
        }
        filteredRows.isEmpty() -> {
            item(key = "consignment_empty_filtered") {
                FluentCard(
                    contentPadding = PaddingValues(18.dp),
                    modifier = Modifier
                        .padding(horizontal = 14.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FluentIcon(
                            resId = FluentIcons.FilterDismiss,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                        Text("Tidak ada hasil yang cocok", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Ubah kata kunci pencarian, pemasok, atau filter status stok.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (hasActiveFilterOrSearch) {
                            Spacer(modifier = Modifier.height(2.dp))
                            FluentSecondaryButton(
                                text = "Reset Filter",
                                leadingIcon = FluentIcons.FilterDismiss,
                                onClick = onResetFilters,
                                modifier = Modifier.testTag("consignment_empty_reset_btn")
                            )
                        }
                    }
                }
            }
        }
        else -> {
            val grouped = filteredRows.groupBy {
                it.namaPemasok.ifBlank { it.kodePemasok.ifBlank { "Tanpa Pemasok" } }
            }
            grouped.forEach { (supplierName, groupRows) ->
                val groupKey = supplierName.lowercase()
                item(key = "consignment_group_hdr_$groupKey") {
                    val groupValue = groupRows.sumOf { it.nilaiStok.coerceAtLeast(0L) }
                    val allGroupSelected = groupRows.all { consignmentRowKey(it) in selectedKeys }
                    ConsignmentSupplierHeader(
                        supplierName = supplierName,
                        itemCount = groupRows.size,
                        totalValue = groupValue,
                        allSelected = allGroupSelected,
                        onToggleSelectGroup = { onSelectSupplierBatch(groupRows) },
                        onSettleGroup = { onSettleSupplierGroup(groupRows) },
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }
                items(
                    items = groupRows,
                    key = { "consign_${consignmentRowKey(it)}" }
                ) { row ->
                    val isSelected = consignmentRowKey(row) in selectedKeys
                    ConsignmentItemCard(
                        row = row,
                        selected = isSelected,
                        isSelectionMode = selectedKeys.isNotEmpty(),
                        onToggleSelect = { onToggleSelect(row) },
                        onSettleSingle = { onSettleSingle(row) },
                        modifier = Modifier
                            .padding(horizontal = 14.dp)
                            .animateItem()
                    )
                }
            }
        }
    }
}

internal fun consignmentRowKey(row: ConsignmentRow): String =
    "${row.kodeBarang.trim().uppercase()}_${row.kodePemasok.trim().uppercase()}_${row.namaPemasok.trim().uppercase()}"

/**
 * Strip chip filter aktif di bawah baris pencarian sticky tab Konsinyasi.
 */
@Composable
internal fun ConsignmentActiveFilterChips(
    filter: ConsignmentFilterState,
    onChange: (ConsignmentFilterState) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("consignment_active_filter_strip"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (filter.stockFilter != ConsignmentStockFilter.ALL) {
            ActiveFilterChip(
                label = filter.stockFilter.label,
                onDismiss = { onChange(filter.copy(stockFilter = ConsignmentStockFilter.ALL)) },
                tag = "consignment_chip_stock"
            )
        }
        if (filter.supplier != "Semua") {
            ActiveFilterChip(
                label = "Pemasok: ${filter.supplier}",
                onDismiss = { onChange(filter.copy(supplier = "Semua")) },
                tag = "consignment_chip_supplier"
            )
        }
        if (filter.sort != ConsignmentSortOption.VALUE_DESC) {
            ActiveFilterChip(
                label = "Urut: ${filter.sort.label}",
                onDismiss = { onChange(filter.copy(sort = ConsignmentSortOption.VALUE_DESC)) },
                tag = "consignment_chip_sort"
            )
        }
        if (filter.activeCount >= 2) {
            FluentSubtleButton(
                text = "Reset",
                onClick = { onChange(ConsignmentFilterState()) },
                modifier = Modifier.testTag("consignment_active_reset_btn")
            )
        }
    }
}

/**
 * Bilah ringkas aksi seleksi massal konsinyasi yang tampil menempel di area sticky
 * saat ada barang konsinyasi dipilih.
 */
@Composable
internal fun ConsignmentSelectionBar(
    selectedCount: Int,
    totalValue: Long,
    mixedSuppliers: Boolean,
    onClear: () -> Unit,
    onSettle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = colors.navPillActiveBg,
        border = BorderStroke(1.dp, colors.accentBlue.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("consignment_selection_bar")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "$selectedCount item dipilih",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.accentBlue
                    )
                    Text(
                        text = if (mixedSuppliers) {
                            "Pilih dari 1 pemasok untuk settlement sekaligus."
                        } else {
                            "Total nilai: ${FormatUtils.formatRupiah(totalValue)}"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = if (mixedSuppliers) colors.roseText else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FluentSubtleButton(text = "Batal", onClick = onClear)
            }
            FluentPrimaryButton(
                text = "Pelunasan ($selectedCount)",
                leadingIcon = FluentIcons.Money,
                enabled = !mixedSuppliers,
                onClick = onSettle,
                modifier = Modifier.fillMaxWidth().testTag("consignment_settle_batch_btn")
            )
        }
    }
}

@Composable
private fun ConsignmentSupplierHeader(
    supplierName: String,
    itemCount: Int,
    totalValue: Long,
    allSelected: Boolean,
    onToggleSelectGroup: () -> Unit,
    onSettleGroup: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Checkbox, onClick = onToggleSelectGroup)
                .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FluentCheckBox(
                checked = allSelected,
                onCheckedChange = { onToggleSelectGroup() },
                contentDesc = "Pilih semua item $supplierName"
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = supplierName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$itemCount SKU • ${FormatUtils.formatRupiah(totalValue)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        FluentSubtleButton(
            text = "Lunasi Semua",
            onClick = onSettleGroup,
            modifier = Modifier.testTag("consignment_settle_group_${supplierName.lowercase().replace(' ', '_')}")
        )
    }
}

@Composable
private fun ConsignmentItemCard(
    row: ConsignmentRow,
    selected: Boolean,
    isSelectionMode: Boolean,
    onToggleSelect: () -> Unit,
    onSettleSingle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val hasStock = row.stok > 0.0
    val stockLabel = remember(row.stok, row.satuan) {
        "Stok ${row.stok.toString().removeSuffix(".0")} ${row.satuan.ifBlank { "PCS" }}"
    }
    val metaLine = remember(row.kodeBarang, row.hargaBeli, row.qtyTerjual) {
        buildString {
            append(row.kodeBarang)
            if (row.hargaBeli > 0L) {
                append(" • Modal ${FormatUtils.formatRupiah(row.hargaBeli)}")
            }
            if (row.qtyTerjual > 0.0) {
                append(" • Terjual ${row.qtyTerjual.toString().removeSuffix(".0")}")
            }
        }
    }
    val hasHakInfo = row.hakPemasok > 0L || row.sudahDibayar > 0L
    val hakLabel = remember(row.hakPemasok, row.sudahDibayar, row.sisaHak) {
        buildString {
            append("Hak ${FormatUtils.formatRupiah(row.hakPemasok)}")
            if (row.sudahDibayar > 0L) {
                append(" • Dibayar ${FormatUtils.formatRupiah(row.sudahDibayar)}")
            }
        }
    }

    FluentCard(
        borderColor = fluentSelectableCardBorder(selected),
        backgroundColor = fluentSelectableCardBackground(selected),
        contentPadding = PaddingValues(start = 6.dp, end = 10.dp, top = 8.dp, bottom = 6.dp),
        onClick = onToggleSelect,
        modifier = modifier.testTag("consignment_item_card_${row.kodeBarang}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FluentSelectableAvatar(
                iconRes = FluentIcons.BoxRegular,
                iconTint = if (hasStock) colors.purpleText else colors.roseText,
                iconBg = if (hasStock) colors.purpleBg else colors.roseBg,
                isSelected = selected,
                isSelectionMode = isSelectionMode,
                contentDesc = "Pilih ${row.namaBarang}",
                onToggleSelect = onToggleSelect
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = row.namaBarang,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    StatusBadge(
                        text = stockLabel,
                        textColor = if (hasStock) colors.emeraldText else colors.roseText,
                        backgroundColor = if (hasStock) colors.emeraldBg else colors.roseBg
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    val hasUnpaidHak = row.sisaHak > 0L
                    val amountColor = when {
                        hasUnpaidHak -> colors.amberText
                        row.hakPemasok > 0L -> colors.emeraldText
                        else -> colors.accentBlue
                    }
                    Text(
                        text = if (row.hakPemasok > 0L) FormatUtils.formatRupiah(row.sisaHak) else FormatUtils.formatRupiah(row.nilaiStok),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = amountColor
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val hakTextColor = when {
                        row.sisaHak > 0L -> colors.amberText
                        hasHakInfo -> colors.emeraldText
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Text(
                        text = if (hasHakInfo) hakLabel else row.namaPemasok.ifBlank { row.kodePemasok.ifBlank { "-" } },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = hakTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    FluentSubtleButton(
                        text = "Lunasi",
                        leadingIcon = FluentIcons.Money,
                        onClick = onSettleSingle,
                        modifier = Modifier.testTag("consignment_settle_btn_${row.kodeBarang}")
                    )
                }
            }
        }
    }
}

/**
 * Bottom sheet filter khusus tab Konsinyasi:
 * - Status Stok (Semua, Ada Stok, Habis)
 * - Pemasok
 * - Urutkan (Nilai Terbesar, Stok Terbanyak, Nama A-Z, Pemasok)
 * - Muat Ulang data server
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConsignmentFilterSheet(
    filter: ConsignmentFilterState,
    supplierOptions: List<String>,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onRefresh: (supplier: String) -> Unit,
    onApply: (ConsignmentFilterState) -> Unit
) {
    val colors = FluentTheme.colors
    var draft by remember(filter) { mutableStateOf(filter) }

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
                .testTag("consignment_filter_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Filter Konsinyasi",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Saring berdasarkan status stok, pemasok, dan urutan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FluentSubtleButton(
                    text = "Muat Ulang",
                    leadingIcon = FluentIcons.ArrowSync,
                    enabled = !isLoading,
                    onClick = {
                        onRefresh(draft.supplier)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("consignment_refresh_btn")
                )
            }

            FluentCard(contentPadding = PaddingValues(0.dp), modifier = Modifier.fillMaxWidth()) {
                InventorySectionHeader(text = "STATUS STOK")
                HorizontalDivider(color = colors.dividerColor)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConsignmentStockFilter.entries.forEach { opt ->
                        FluentPillButton(
                            text = opt.label,
                            selected = draft.stockFilter == opt,
                            onClick = { draft = draft.copy(stockFilter = opt) },
                            modifier = Modifier.testTag("consignment_stock_filter_${opt.name.lowercase()}")
                        )
                    }
                }
            }

            FluentCard(contentPadding = PaddingValues(0.dp), modifier = Modifier.fillMaxWidth()) {
                InventorySectionHeader(text = "PEMASOK & URUTAN")
                HorizontalDivider(color = colors.dividerColor)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                .testTag("consignment_supplier_dropdown")
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Urutkan berdasarkan",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FluentDropdownChip(
                            selectedLabel = draft.sort.label,
                            options = ConsignmentSortOption.entries.map { it.label },
                            onSelect = { label ->
                                val resolved = ConsignmentSortOption.entries.firstOrNull { it.label == label }
                                    ?: ConsignmentSortOption.VALUE_DESC
                                draft = draft.copy(sort = resolved)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("consignment_sort_dropdown")
                        )
                    }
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
                    onClick = { draft = ConsignmentFilterState() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("consignment_filter_reset_btn")
                )
                FluentPrimaryButton(
                    text = "Terapkan",
                    leadingIcon = FluentIcons.Checkmark,
                    onClick = { onApply(draft) },
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("consignment_filter_apply_btn")
                )
            }
        }
    }
}

/**
 * Sheet lengkap untuk settlement konsinyasi tunggal maupun batch per pemasok.
 * Mendukung pengisian cepat nominal (Penuh / 50%), No. Referensi, Kelompok Kas, dan Keterangan.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConsignmentSettlementModal(
    target: ConsignmentSettleTarget,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (ConsignmentSettleRequest) -> Unit
) {
    val colors = FluentTheme.colors
    // Gunakan sisaHak (max(0, HAK_PEMASOK - SUDAH_DIBAYAR)); fallback ke nilaiStok bila belum ada data penjualan periode
    val recommendedAmount = target.totalSisaHak.takeIf { it > 0L || target.totalHakPemasok > 0L }
        ?: target.totalStockValue
    val fullValue = recommendedAmount
    val defaultNote = remember(target) {
        if (target.items.size == 1) {
            "Settlement konsinyasi ${target.items.first().kodeBarang}"
        } else {
            "Settlement konsinyasi ${target.items.size} item (${target.supplierName})"
        }
    }
    var nominalText by remember(target) { mutableStateOf(fullValue.coerceAtLeast(0L).toString()) }
    var noRef by remember(target) { mutableStateOf("") }
    var kelompok by remember(target) { mutableStateOf("Kantor") }
    var keterangan by remember(target) { mutableStateOf(defaultNote) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
                .imePadding()
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp)
                .testTag("consignment_settlement_modal"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pelunasan Konsinyasi",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${target.supplierName} • ${target.items.size} item",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FluentSubtleButton(text = "Tutup", onClick = onDismiss)
            }

            FluentCard(
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val preview = target.items.take(3)
                    preview.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = item.namaBarang,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text(
                                text = FormatUtils.formatRupiah(item.nilaiStok),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = colors.accentBlue
                            )
                        }
                    }
                    if (target.items.size > 3) {
                        Text(
                            text = "+${target.items.size - 3} barang titipan lainnya",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(
                        color = colors.dividerColor,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    if (target.totalHakPemasok > 0L || target.totalSudahDibayar > 0L) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Hak Pemasok (Terjual)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = FormatUtils.formatRupiah(target.totalHakPemasok),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Sudah Dibayar",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "-${FormatUtils.formatRupiah(target.totalSudahDibayar)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.emeraldText
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (target.totalHakPemasok > 0L) "Sisa Hak Pemasok" else "Total Nilai Stok",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = FormatUtils.formatRupiah(fullValue),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = colors.accentBlue
                        )
                    }
                }
            }

            if (errorMsg != null) {
                FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
            }

            FluentFormSection(title = "Rincian Pembayaran ke Petty Cash") {
                FluentFieldLabel("Nominal Settlement (Rp)", required = true)
                FluentTextBox(
                    value = nominalText,
                    onValueChange = { if (it.all(Char::isDigit)) nominalText = it.take(12) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.testTag("consignment_settle_nominal")
                )
                if (fullValue > 0L) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FluentPillButton(
                            text = "Penuh (100%)",
                            selected = nominalText == fullValue.toString(),
                            onClick = { nominalText = fullValue.toString() },
                            modifier = Modifier.testTag("consignment_fill_full")
                        )
                        val half = (fullValue / 2L).coerceAtLeast(1L)
                        FluentPillButton(
                            text = "Separuh (50%)",
                            selected = nominalText == half.toString(),
                            onClick = { nominalText = half.toString() },
                            modifier = Modifier.testTag("consignment_fill_half")
                        )
                    }
                }
                FluentFieldLabel("Kelompok Kas")
                FluentDropdownChip(
                    selectedLabel = kelompok,
                    options = listOf("Kantor", "Kasir", "Bank", "Operasional"),
                    onSelect = { kelompok = it },
                    modifier = Modifier.fillMaxWidth()
                )
                FluentFieldLabel("No. Referensi (opsional)")
                FluentTextBox(
                    value = noRef,
                    onValueChange = { noRef = it.take(40) },
                    placeholder = "Cth: TRF-202612-001",
                    modifier = Modifier.testTag("consignment_settle_noref")
                )
                FluentFieldLabel("Keterangan")
                FluentTextBox(
                    value = keterangan,
                    onValueChange = { keterangan = it },
                    modifier = Modifier.testTag("consignment_settle_note")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FluentSecondaryButton(
                    text = "Batal",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                FluentPrimaryButton(
                    text = if (isSubmitting) "Menyimpan..." else "Simpan Pelunasan",
                    enabled = !isSubmitting,
                    onClick = {
                        val nom = nominalText.toDoubleOrNull() ?: 0.0
                        if (nom <= 0.0) {
                            errorMsg = "Nominal pelunasan harus lebih dari 0."
                        } else {
                            onSubmit(
                                ConsignmentSettleRequest(
                                    kodePemasok = target.supplierCode.ifBlank { target.supplierName },
                                    nominal = nom,
                                    kelompok = kelompok,
                                    keterangan = keterangan.trim().ifBlank { null },
                                    noRef = noRef.trim().ifBlank { null },
                                    items = target.items.map { it.kodeBarang }.distinct()
                                )
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("consignment_settle_submit")
                )
            }
        }
    }
}
