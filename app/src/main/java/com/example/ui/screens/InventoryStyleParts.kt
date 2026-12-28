package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.api.InventoryStockSort
import com.example.data.api.InventoryStockStatusFilter
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentPillButton
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentSubtleButton
import com.example.ui.theme.FluentTheme

internal enum class InventorySubTab(val label: String, @DrawableRes val iconRes: Int) {
    GUDANG_STOCK("Stok Gudang", FluentIcons.BoxRegular),
    RESTOCK_PO("Restok (PO)", FluentIcons.CartRegular),
    BRANCH_MUTATION("Mutasi Cabang", FluentIcons.ArrowSwap)
}

/**
 * Header kapital tipis di dalam kartu grup, konsisten dengan gaya halaman Pengaturan & Promo.
 */
@Composable
internal fun InventorySectionHeader(
    text: String,
    trailingText: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() }
        )
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Mini-tab bar berikon identik dengan halaman Pengaturan & Promo & Voucher.
 */
@Composable
internal fun InventoryMiniTabBar(
    tabs: List<InventorySubTab>,
    selectedTab: InventorySubTab,
    onSelect: (InventorySubTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { tab ->
            val isSelected = tab == selectedTab
            val shape = RoundedCornerShape(10.dp)
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(44.dp)
                    .semantics {
                        role = Role.Tab
                        selected = isSelected
                        stateDescription = if (isSelected) "Aktif" else "Tidak aktif"
                    }
                    .clip(shape)
                    .clickable { onSelect(tab) }
                    .testTag("inv_tab_${tab.name.lowercase()}"),
                shape = shape,
                color = if (isSelected) {
                    if (alias.isHighContrast) alias.brandBackground1 else colors.navPillActiveBg
                } else {
                    colors.cardBackground
                },
                border = BorderStroke(
                    width = if (isSelected || alias.isHighContrast) 1.5.dp else 1.dp,
                    color = if (isSelected) colors.accentBlue else colors.cardBorder
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val fg = if (isSelected) {
                        if (alias.isHighContrast) alias.brandForegroundOnBrand else colors.accentBlue
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    FluentIcon(resId = tab.iconRes, tint = fg, modifier = Modifier.size(16.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/**
 * Tombol Filter 48.dp kompak dengan badge jumlah filter aktif.
 */
@Composable
internal fun InventoryFilterButton(
    activeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonTestTag: String = "inv_filter_sheet_button"
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val isActive = activeCount > 0
    val shape = RoundedCornerShape(8.dp)
    Box(modifier = modifier.size(48.dp)) {
        Surface(
            shape = shape,
            color = if (isActive) {
                if (alias.isHighContrast) alias.brandBackground1 else colors.navPillActiveBg
            } else {
                FluentTheme.controls.button.secondaryBg
            },
            border = BorderStroke(
                width = if (isActive) 1.5.dp else FluentTheme.controls.button.borderWidth,
                color = if (isActive) colors.accentBlue else FluentTheme.controls.button.secondaryBorder
            ),
            modifier = Modifier.fillMaxSize()
        ) {
            IconButton(
                onClick = onClick,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(buttonTestTag)
            ) {
                FluentIcon(
                    resId = FluentIcons.Filter,
                    contentDescription = if (isActive) "Filter stok ($activeCount aktif)" else "Filter dan urutkan stok",
                    tint = if (isActive) {
                        if (alias.isHighContrast) alias.brandForegroundOnBrand else colors.accentBlue
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (isActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-3).dp, y = 3.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(colors.accentBlue)
                    .testTag("inv_filter_active_badge"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = activeCount.toString(),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 10.sp
                )
            }
        }
    }
}

/**
 * Strip chip filter aktif yang hanya tampil bila ada filter selain default.
 */
@Composable
internal fun ActiveFilterSummaryStrip(
    filter: InventoryStockFilterState,
    onUpdateFilter: (InventoryStockFilterState) -> Unit,
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (filter.activeCount == 0) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("inv_active_filter_strip"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (filter.status != InventoryStockStatusFilter.ALL) {
            ActiveFilterChip(
                label = "Status: ${filter.status.label}",
                onDismiss = { onUpdateFilter(filter.copy(status = InventoryStockStatusFilter.ALL)) },
                tag = "inv_active_chip_status"
            )
        }
        if (filter.stockGreaterThan != null) {
            ActiveFilterChip(
                label = "Stok > ${filter.stockGreaterThan}",
                onDismiss = { onUpdateFilter(filter.copy(stockGreaterThan = null)) },
                tag = "inv_active_chip_stock_gt"
            )
        }
        if (filter.stockLessThan != null) {
            ActiveFilterChip(
                label = "Stok < ${filter.stockLessThan}",
                onDismiss = { onUpdateFilter(filter.copy(stockLessThan = null)) },
                tag = "inv_active_chip_stock_lt"
            )
        }
        if (filter.gudang != "Semua") {
            val shortWh = filter.gudang.substringBefore(" - ").trim()
            ActiveFilterChip(
                label = "Gudang: $shortWh",
                onDismiss = { onUpdateFilter(filter.copy(gudang = "Semua")) },
                tag = "inv_active_chip_gudang"
            )
        }
        if (filter.sort != InventoryStockSort.NAME_ASC) {
            ActiveFilterChip(
                label = "Urut: ${filter.sort.label}",
                onDismiss = { onUpdateFilter(filter.copy(sort = InventoryStockSort.NAME_ASC)) },
                tag = "inv_active_chip_sort"
            )
        }
        if (filter.category != "Semua") {
            ActiveFilterChip("Divisi: ${filter.category}", { onUpdateFilter(filter.copy(category = "Semua")) }, "inv_active_chip_category")
        }
        if (filter.groupName != "Semua") {
            ActiveFilterChip("Kelompok: ${filter.groupName}", { onUpdateFilter(filter.copy(groupName = "Semua")) }, "inv_active_chip_group")
        }
        if (filter.unit != "Semua") {
            ActiveFilterChip("Satuan: ${filter.unit}", { onUpdateFilter(filter.copy(unit = "Semua")) }, "inv_active_chip_unit")
        }
        if (filter.rack != "Semua") {
            ActiveFilterChip("Rak: ${filter.rack}", { onUpdateFilter(filter.copy(rack = "Semua")) }, "inv_active_chip_rack")
        }
        if (filter.supplier != "Semua") {
            ActiveFilterChip("Pemasok: ${filter.supplier}", { onUpdateFilter(filter.copy(supplier = "Semua")) }, "inv_active_chip_supplier")
        }
        if (filter.itemType != "Semua") {
            ActiveFilterChip("Jenis: ${filter.itemType}", { onUpdateFilter(filter.copy(itemType = "Semua")) }, "inv_active_chip_type")
        }
        if (filter.consignment != "Semua") {
            ActiveFilterChip("Konsinyasi: ${filter.consignment}", { onUpdateFilter(filter.copy(consignment = "Semua")) }, "inv_active_chip_consignment")
        }
        if (filter.activeStatus != "Semua") {
            ActiveFilterChip("Barang: ${filter.activeStatus}", { onUpdateFilter(filter.copy(activeStatus = "Semua")) }, "inv_active_chip_active")
        }
        if (filter.activeCount >= 2) {
            FluentSubtleButton(
                text = "Reset",
                onClick = onResetAll,
                modifier = Modifier.testTag("inv_active_filter_reset")
            )
        }
    }
}

@Composable
internal fun ActiveFilterChip(
    label: String,
    onDismiss: () -> Unit,
    tag: String
) {
    val colors = FluentTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Surface(
        shape = shape,
        color = colors.navPillActiveBg,
        border = BorderStroke(1.dp, colors.accentBlue.copy(alpha = 0.5f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(32.dp)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onDismiss)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.accentBlue,
                maxLines = 1
            )
            FluentIcon(
                resId = FluentIcons.Dismiss,
                contentDescription = "Hapus filter $label",
                tint = colors.accentBlue,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

/**
 * Bottom sheet terpadu untuk filter status stok, gudang, dan urutan barang.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun InventoryFilterSheet(
    filter: InventoryStockFilterState,
    warehouseOptions: List<String>,
    categoryOptions: List<String>,
    groupOptions: List<String>,
    unitOptions: List<String>,
    rackOptions: List<String>,
    supplierOptions: List<String>,
    itemTypeOptions: List<String>,
    onDismiss: () -> Unit,
    onApply: (InventoryStockFilterState) -> Unit
) {
    val colors = FluentTheme.colors
    var draft by remember(filter) { mutableStateOf(filter) }
    var lessThanText by remember(filter) { mutableStateOf(filter.stockLessThan?.toString().orEmpty()) }
    var greaterThanText by remember(filter) { mutableStateOf(filter.stockGreaterThan?.toString().orEmpty()) }

    val lessThanInvalid = lessThanText.isNotEmpty() && lessThanText.toIntOrNull() == null
    val greaterThanInvalid = greaterThanText.isNotEmpty() && greaterThanText.toIntOrNull() == null
    val lessThanVal = lessThanText.toIntOrNull()
    val greaterThanVal = greaterThanText.toIntOrNull()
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
                .testTag("inv_filter_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Filter & Urutkan Stok",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Saring berdasarkan status stok, gudang, urutan, serta atribut lengkap barang.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FluentCard(contentPadding = PaddingValues(0.dp), modifier = Modifier.fillMaxWidth()) {
                InventorySectionHeader(text = "STATUS STOK")
                HorizontalDivider(color = colors.dividerColor)
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InventoryStockStatusFilter.entries.forEach { f ->
                        FluentPillButton(
                            text = f.label,
                            selected = draft.status == f,
                            onClick = { draft = draft.copy(status = f) },
                            modifier = Modifier.testTag("inv_status_filter_${f.name.lowercase()}")
                        )
                    }
                }
                HorizontalDivider(
                    color = colors.dividerColor,
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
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
                            placeholder = "Cth: 10",
                            isError = lessThanInvalid || rangeInvalid,
                            onValueChange = { raw ->
                                val cleaned = sanitizeSignedIntInput(raw)
                                lessThanText = cleaned
                                draft = draft.copy(stockLessThan = cleaned.toIntOrNull())
                            },
                            testTag = "inv_filter_stock_lt_input",
                            modifier = Modifier.weight(1f)
                        )
                        StockThresholdFilterField(
                            label = "Lebih dari (>)",
                            iconRes = FluentIcons.AddSmall,
                            iconTint = colors.emeraldText,
                            iconBg = colors.emeraldBg,
                            value = greaterThanText,
                            placeholder = "Cth: 0",
                            isError = greaterThanInvalid || rangeInvalid,
                            onValueChange = { raw ->
                                val cleaned = sanitizeSignedIntInput(raw)
                                greaterThanText = cleaned
                                draft = draft.copy(stockGreaterThan = cleaned.toIntOrNull())
                            },
                            testTag = "inv_filter_stock_gt_input",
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
                InventorySectionHeader(text = "GUDANG & URUTAN")
                HorizontalDivider(color = colors.dividerColor)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactLabeledDropdown(
                        label = "Gudang",
                        selected = draft.gudang,
                        options = warehouseOptions,
                        onSelect = { draft = draft.copy(gudang = it) },
                        testTag = "inv_warehouse_filter_dropdown",
                        modifier = Modifier.weight(1f)
                    )
                    CompactLabeledDropdown(
                        label = "Urutkan",
                        selected = draft.sort.label,
                        options = InventoryStockSort.entries.map { it.label },
                        onSelect = { label ->
                            val resolved = InventoryStockSort.entries.firstOrNull { it.label == label }
                                ?: InventoryStockSort.NAME_ASC
                            draft = draft.copy(sort = resolved)
                        },
                        testTag = "inv_stock_sort_dropdown",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            FluentCard(contentPadding = PaddingValues(0.dp), modifier = Modifier.fillMaxWidth()) {
                InventorySectionHeader(text = "KATEGORI & LOKASI")
                HorizontalDivider(color = colors.dividerColor)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        CompactLabeledDropdown(
                            label = "Divisi",
                            selected = draft.category,
                            options = categoryOptions,
                            onSelect = { draft = draft.copy(category = it) },
                            testTag = "inv_filter_category",
                            modifier = Modifier.weight(1f)
                        )
                        CompactLabeledDropdown(
                            label = "Kelompok",
                            selected = draft.groupName,
                            options = groupOptions,
                            onSelect = { draft = draft.copy(groupName = it) },
                            testTag = "inv_filter_group",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        CompactLabeledDropdown(
                            label = "Satuan",
                            selected = draft.unit,
                            options = unitOptions,
                            onSelect = { draft = draft.copy(unit = it) },
                            testTag = "inv_filter_unit",
                            modifier = Modifier.weight(1f)
                        )
                        CompactLabeledDropdown(
                            label = "Rak / Lokasi",
                            selected = draft.rack,
                            options = rackOptions,
                            onSelect = { draft = draft.copy(rack = it) },
                            testTag = "inv_filter_rack",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        CompactLabeledDropdown(
                            label = "Pemasok",
                            selected = draft.supplier,
                            options = supplierOptions,
                            onSelect = { draft = draft.copy(supplier = it) },
                            testTag = "inv_filter_supplier",
                            modifier = Modifier.weight(1f)
                        )
                        CompactLabeledDropdown(
                            label = "Jenis Barang",
                            selected = draft.itemType,
                            options = itemTypeOptions,
                            onSelect = { draft = draft.copy(itemType = it) },
                            testTag = "inv_filter_item_type",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            FluentCard(contentPadding = PaddingValues(0.dp), modifier = Modifier.fillMaxWidth()) {
                InventorySectionHeader(text = "STATUS BARANG")
                HorizontalDivider(color = colors.dividerColor)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Konsinyasi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Semua", "Ya", "Tidak").forEach { opt ->
                                FluentPillButton(
                                    text = opt,
                                    selected = draft.consignment == opt,
                                    onClick = { draft = draft.copy(consignment = opt) },
                                    modifier = Modifier.testTag("inv_filter_consignment_${opt.lowercase()}")
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Keaktifan Barang",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Semua", "Aktif", "Nonaktif").forEach { opt ->
                                FluentPillButton(
                                    text = opt,
                                    selected = draft.activeStatus == opt,
                                    onClick = { draft = draft.copy(activeStatus = opt) },
                                    modifier = Modifier.testTag("inv_filter_active_${opt.lowercase()}")
                                )
                            }
                        }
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
                    onClick = {
                        draft = InventoryStockFilterState()
                        lessThanText = ""
                        greaterThanText = ""
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("inv_filter_reset_btn")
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
                        .testTag("inv_filter_apply_btn")
                )
            }
        }
    }
}

internal fun sanitizeSignedIntInput(raw: String): String {
    if (raw.isEmpty()) return ""
    val sb = StringBuilder()
    raw.forEach { ch ->
        when {
            ch == '-' && sb.isEmpty() -> sb.append(ch)
            ch.isDigit() -> sb.append(ch)
        }
    }
    val maxLen = if (sb.startsWith("-")) 8 else 7
    return if (sb.length > maxLen) sb.substring(0, maxLen) else sb.toString()
}

@Composable
internal fun StockThresholdFilterField(
    label: String,
    @DrawableRes iconRes: Int,
    iconTint: Color,
    iconBg: Color,
    value: String,
    placeholder: String,
    isError: Boolean,
    onValueChange: (String) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isError) colors.roseBg else iconBg),
                contentAlignment = Alignment.Center
            ) {
                FluentIcon(
                    resId = iconRes,
                    contentDescription = label,
                    tint = if (isError) colors.roseText else iconTint,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (isError) colors.roseText else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                fontFeatureSettings = "tnum"
            ),
            singleLine = true,
            isError = isError,
            shape = RoundedCornerShape(10.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = colors.inputBackground,
                errorContainerColor = colors.roseBg.copy(alpha = 0.35f),
                focusedBorderColor = iconTint,
                unfocusedBorderColor = colors.cardBorder,
                errorBorderColor = colors.roseText,
                cursorColor = iconTint
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

@Composable
private fun CompactLabeledDropdown(
    label: String,
    selected: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        FluentDropdownChip(
            selectedLabel = selected,
            options = options,
            onSelect = onSelect,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}
