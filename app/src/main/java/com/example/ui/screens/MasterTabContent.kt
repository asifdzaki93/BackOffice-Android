package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CustomerEntity
import com.example.data.EmployeeEntity
import com.example.data.MasterItemEntity
import com.example.data.SupplierEntity
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.MainUiState
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentKpiQuickCard
import com.example.ui.components.FluentSelectableAvatar
import com.example.ui.components.FluentStickySearchHeader
import com.example.ui.components.StatusBadge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import com.example.ui.components.FluentIcon
import com.example.ui.components.fluentSelectableCardBackground
import com.example.ui.components.fluentSelectableCardBorder
import com.example.ui.components.selectableGroupedItems
import com.example.ui.theme.FluentTheme

@OptIn(ExperimentalFoundationApi::class)
fun LazyListScope.masterItemsSection(
    uiState: MainUiState,
    allItems: List<MasterItemEntity>,
    filteredItems: List<MasterItemEntity>,
    onItemSearch: (String) -> Unit,
    onScanBarcode: (() -> Unit)? = null,
    onOpenFilterDrawer: () -> Unit,
    onResetFilters: () -> Unit,
    onQuickFilterStock: (String) -> Unit,
    onQuickFilterConsignment: () -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectAllVisible: (List<String>) -> Unit,
    onClearSelection: () -> Unit,
    onViewSelected: () -> Unit,
    onEditItem: (MasterItemEntity) -> Unit,
    isCartQuickAddMode: Boolean = false,
    onQuickAddToCart: ((MasterItemEntity) -> Unit)? = null
) {
    val selectedIds = if (isCartQuickAddMode) emptySet() else uiState.selectedItemIds
    val isSelectionMode = !isCartQuickAddMode && (selectedIds.isNotEmpty() || uiState.isPickingItemsForPurchaseDraft)
    val allVisibleSelected = filteredItems.isNotEmpty() && filteredItems.all { it.id in selectedIds }

    val totalSku = allItems.size

    item(key = "items_kpi") {
        val colors = FluentTheme.colors
        val lowStockCount = allItems.count { com.example.data.StockPolicy.isLowStock(it) }
        val outOfStockCount = allItems.count { com.example.data.StockPolicy.isOutOfStock(it) }
        val consignmentCount = allItems.count { it.isConsignment }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FluentKpiQuickCard(
                title = "Total SKU",
                value = "$totalSku Item",
                subtitle = "Tampil ${filteredItems.size} data",
                iconRes = FluentIcons.BoxRegular,
                iconTint = colors.accentBlue,
                iconBg = colors.navPillActiveBg.copy(alpha = 0.72f),
                subtitleDotColor = colors.accentBlue,
                isActive = false,
                onClick = onResetFilters,
                modifier = Modifier.width(136.dp).testTag("kpi_items_total")
            )
            FluentKpiQuickCard(
                title = "Stok Menipis",
                value = "$lowStockCount Item",
                subtitle = "Di bawah stok min",
                iconRes = FluentIcons.WarningFilled,
                iconTint = colors.amberText,
                iconBg = colors.amberBg,
                subtitleDotColor = colors.amberText,
                isActive = uiState.itemStockFilter == "Menipis",
                onClick = { onQuickFilterStock("Menipis") },
                modifier = Modifier.width(136.dp).testTag("kpi_items_low")
            )
            FluentKpiQuickCard(
                title = "Stok Habis",
                value = "$outOfStockCount Item",
                subtitle = "Perlu restok",
                iconRes = FluentIcons.ErrorCircleFilled,
                iconTint = colors.roseText,
                iconBg = colors.roseBg,
                subtitleDotColor = colors.roseText,
                isActive = uiState.itemStockFilter == "Habis",
                onClick = { onQuickFilterStock("Habis") },
                modifier = Modifier.width(136.dp).testTag("kpi_items_out")
            )
            FluentKpiQuickCard(
                title = "Konsinyasi",
                value = "$consignmentCount Item",
                subtitle = "Barang titipan",
                iconRes = FluentIcons.Tag,
                iconTint = colors.purpleText,
                iconBg = colors.purpleBg,
                subtitleDotColor = colors.purpleText,
                isActive = uiState.itemConsignmentFilter == "Ya",
                onClick = onQuickFilterConsignment,
                modifier = Modifier.width(136.dp).testTag("kpi_items_consignment")
            )
        }
    }

    stickyHeader(key = "items_sticky_search") {
        FluentStickySearchHeader(
            searchValue = uiState.itemSearch,
            onSearchChange = onItemSearch,
            searchPlaceholder = "Cari SKU, nama, divisi, kelompok, atau rak...",
            activeFilterCount = uiState.activeItemFilterCount,
            onOpenFilterDrawer = onOpenFilterDrawer,
            isSelectionMode = isSelectionMode,
            selectedCount = selectedIds.size,
            allVisibleSelected = allVisibleSelected,
            onToggleSelectAll = { onSelectAllVisible(filteredItems.map { it.id }) },
            onClearSelection = onClearSelection,
            onViewSelected = onViewSelected,
            countSubtitle = when {
                isCartQuickAddMode ->
                    "Menampilkan ${filteredItems.size} dari $totalSku barang • Ketuk + untuk tambah ke keranjang"
                uiState.isPickingItemsForPurchaseDraft ->
                    "Mode pilih draft pembelian • Ketuk produk untuk menambahkan"
                uiState.itemCodesFilter.isNotEmpty() ->
                    "Menampilkan ${filteredItems.size} item (${uiState.itemCodesFilterLabel.ifBlank { "Filter SKU" }}) • Ketuk Reset di Filter atau Total Produk"
                uiState.itemStockFilter == "Perlu Restok" ->
                    "Menampilkan ${filteredItems.size} item Perlu Restok / Stok Kritis • Diurutkan stok terendah"
                else ->
                    "Menampilkan ${filteredItems.size} dari $totalSku barang • Ketuk produk untuk lihat detail"
            },
            onScanBarcode = onScanBarcode,
            scanButtonTestTag = "master_items_scan_barcode_button",
            searchTestTag = "master_search_input",
            filterButtonTestTag = "master_items_filter_drawer_button",
            selectionHeaderTestTag = "master_selection_header"
        )
    }

    selectableGroupedItems(
        allItems = allItems,
        filteredItems = filteredItems,
        selectedIds = selectedIds,
        idSelector = { it.id },
        keyPrefix = "item_",
        emptyMessage = "Tidak ada barang yang cocok dengan filter."
    ) { item, checked ->
        MasterItemRowCard(
            item = item,
            isSelected = checked,
            isSelectionMode = isSelectionMode,
            isCartQuickAddMode = isCartQuickAddMode,
            onQuickAddToCart = onQuickAddToCart?.let { cb -> { cb(item) } },
            onToggleSelection = { onToggleSelection(item.id) },
            onClick = { if (isSelectionMode) onToggleSelection(item.id) else onEditItem(item) },
            onLongClick = { if (!isCartQuickAddMode) onToggleSelection(item.id) },
            modifier = Modifier
                .padding(horizontal = 14.dp)
                .animateItem()
        )
    }
}

@Composable
private fun MasterItemRowCard(
    item: MasterItemEntity,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    isCartQuickAddMode: Boolean = false,
    onQuickAddToCart: (() -> Unit)? = null,
    onToggleSelection: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val (badgeLabel, badgeText, badgeBg) = when (com.example.data.StockPolicy.classify(item)) {
        com.example.data.StockStatus.SERVICE -> Triple("Jasa", colors.accentBlue, colors.navPillActiveBg)
        com.example.data.StockStatus.OUT_OF_STOCK -> Triple(
            if (item.stock < 0) "Minus (${item.stock})" else "Habis",
            colors.roseText,
            colors.roseBg
        )
        com.example.data.StockStatus.LOW_STOCK -> Triple("Menipis (${item.stock}/${item.minStock})", colors.amberText, colors.amberBg)
        com.example.data.StockStatus.OVER_STOCK -> Triple("Over (${item.stock}/${item.maxStock})", colors.purpleText, colors.purpleBg)
        com.example.data.StockStatus.AVAILABLE -> Triple("Stok ${item.stock}", colors.emeraldText, colors.emeraldBg)
    }
    FluentCard(
        borderColor = if (isCartQuickAddMode) colors.cardBorder else fluentSelectableCardBorder(isSelected),
        backgroundColor = if (isCartQuickAddMode) MaterialTheme.colorScheme.surface else fluentSelectableCardBackground(isSelected),
        contentPadding = PaddingValues(start = if (isCartQuickAddMode) 12.dp else 6.dp, end = if (isCartQuickAddMode) 6.dp else 12.dp, top = 8.dp, bottom = 8.dp),
        onClick = onClick,
        onLongClick = if (isCartQuickAddMode) null else onLongClick,
        modifier = modifier.testTag("master_item_${item.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isCartQuickAddMode) 8.dp else 6.dp)
        ) {
            if (!isCartQuickAddMode) {
                FluentSelectableAvatar(
                    iconRes = FluentIcons.BoxRegular,
                    iconTint = colors.accentBlue,
                    iconBg = colors.navPillActiveBg.copy(alpha = 0.72f),
                    isSelected = isSelected,
                    isSelectionMode = isSelectionMode,
                    contentDesc = "Pilih ${item.name}",
                    onToggleSelect = onToggleSelection
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    StatusBadge(text = badgeLabel, textColor = badgeText, backgroundColor = badgeBg)
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val maxHint = if (item.maxStock > 0) " • Maks ${item.maxStock}" else ""
                    Text(
                        text = "${item.sku} • ${item.category}/${item.groupName}$maxHint • ${item.unit}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    if (!isCartQuickAddMode) {
                        Text(
                            text = FormatUtils.formatRupiah(item.price),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = colors.accentBlue
                        )
                    }
                }
                if (isCartQuickAddMode) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (item.cost > 0L) "Beli ${FormatUtils.formatRupiah(item.cost)}" else "Beli -",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = colors.accentBlue
                        )
                        Text(
                            text = if (item.price > 0L) "Jual ${FormatUtils.formatRupiah(item.price)}" else "Jual -",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Medium,
                            color = colors.emeraldText
                        )
                    }
                }
                if (item.itemType != "Barang" || item.isConsignment || !item.isActive) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (item.itemType != "Barang") {
                            StatusBadge(text = item.itemType, textColor = colors.accentBlue, backgroundColor = colors.navPillActiveBg.copy(alpha = 0.7f))
                        }
                        if (item.isConsignment) {
                            StatusBadge(text = "Konsinyasi", textColor = colors.purpleText, backgroundColor = colors.purpleBg)
                        }
                        if (!item.isActive) {
                            StatusBadge(text = "Nonaktif", textColor = colors.roseText, backgroundColor = colors.roseBg)
                        }
                    }
                }
            }
            if (isCartQuickAddMode && onQuickAddToCart != null) {
                val haptic = LocalHapticFeedback.current
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) {
                            runCatching { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                            onQuickAddToCart()
                        }
                        .testTag("master_item_quick_add_${item.id}"),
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
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
fun LazyListScope.masterCustomersSection(
    uiState: MainUiState,
    allCustomers: List<CustomerEntity>,
    filteredCustomers: List<CustomerEntity>,
    onCustomerSearch: (String) -> Unit,
    onCustomerMemberFilter: (String) -> Unit,
    onOpenFilterDrawer: () -> Unit,
    onResetFilters: () -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectAllVisible: (List<String>) -> Unit,
    onClearSelection: () -> Unit,
    onViewSelected: () -> Unit,
    onEditCustomer: (CustomerEntity) -> Unit
) {
    val selectedIds = uiState.selectedCustomerIds
    val isSelectionMode = selectedIds.isNotEmpty()
    val allVisibleSelected = filteredCustomers.isNotEmpty() && filteredCustomers.all { it.id in selectedIds }

    item(key = "customers_kpi") {
        val colors = FluentTheme.colors
        val debtCount = allCustomers.count { it.balance > 0L }
        val totalDebt = allCustomers.sumOf { it.balance }
        val expiringCount = allCustomers.count {
            val d = FilterDateUtils.daysFromToday(it.expiryDate)
            d != null && d in 0L..30L
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FluentKpiQuickCard(
                title = "Total Pelanggan",
                value = "${allCustomers.size} Orang",
                subtitle = "Aktif ${allCustomers.count { it.isActive }} member",
                iconRes = FluentIcons.People,
                iconTint = colors.accentBlue,
                iconBg = colors.navPillActiveBg.copy(alpha = 0.72f),
                subtitleDotColor = colors.accentBlue,
                isActive = false,
                onClick = onResetFilters,
                modifier = Modifier.width(140.dp).testTag("kpi_customers_total")
            )
            FluentKpiQuickCard(
                title = "Ada Piutang",
                value = "$debtCount Orang",
                subtitle = FormatUtils.formatRupiahCompact(totalDebt),
                iconRes = FluentIcons.Wallet,
                iconTint = colors.amberText,
                iconBg = colors.amberBg,
                subtitleDotColor = colors.amberText,
                isActive = uiState.customerMemberFilter == "Ada Piutang",
                onClick = {
                    onCustomerMemberFilter(if (uiState.customerMemberFilter == "Ada Piutang") "Semua Member" else "Ada Piutang")
                },
                modifier = Modifier.width(140.dp).testTag("kpi_customers_debt")
            )
            FluentKpiQuickCard(
                title = "Akan Expired",
                value = "$expiringCount Member",
                subtitle = "Dalam 30 hari",
                iconRes = FluentIcons.Calendar,
                iconTint = colors.roseText,
                iconBg = colors.roseBg,
                subtitleDotColor = colors.roseText,
                isActive = uiState.customerMemberFilter == "Akan Expired (30hr)",
                onClick = {
                    onCustomerMemberFilter(if (uiState.customerMemberFilter == "Akan Expired (30hr)") "Semua Member" else "Akan Expired (30hr)")
                },
                modifier = Modifier.width(140.dp).testTag("kpi_customers_expiring")
            )
        }
    }

    stickyHeader(key = "customers_sticky_search") {
        FluentStickySearchHeader(
            searchValue = uiState.customerSearch,
            onSearchChange = onCustomerSearch,
            searchPlaceholder = "Cari kode, nama, kota, atau telepon...",
            activeFilterCount = uiState.activeCustomerFilterCount,
            onOpenFilterDrawer = onOpenFilterDrawer,
            isSelectionMode = isSelectionMode,
            selectedCount = selectedIds.size,
            allVisibleSelected = allVisibleSelected,
            onToggleSelectAll = { onSelectAllVisible(filteredCustomers.map { it.id }) },
            onClearSelection = onClearSelection,
            onViewSelected = onViewSelected,
            countSubtitle = "Menampilkan ${filteredCustomers.size} dari ${allCustomers.size} pelanggan • Ketuk ikon / tahan untuk pilih",
            filterButtonTestTag = "master_customers_filter_drawer_button",
            selectionHeaderTestTag = "master_selection_header"
        )
    }

    selectableGroupedItems(
        allItems = allCustomers,
        filteredItems = filteredCustomers,
        selectedIds = selectedIds,
        idSelector = { it.id },
        keyPrefix = "cust_",
        emptyMessage = "Tidak ada pelanggan ditemukan."
    ) { c, isSelected ->
        val colors = FluentTheme.colors
        val daysLeft = FilterDateUtils.daysFromToday(c.expiryDate)
        val expNote = when {
            daysLeft == null -> ""
            daysLeft < 0L -> " • Expired"
            else -> " • Exp ${FilterDateUtils.formatShortDate(c.expiryDate)}"
        }
        FluentCard(
            borderColor = fluentSelectableCardBorder(isSelected),
            backgroundColor = fluentSelectableCardBackground(isSelected),
            contentPadding = PaddingValues(start = 6.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            onClick = { if (isSelectionMode) onToggleSelection(c.id) else onEditCustomer(c) },
            onLongClick = { onToggleSelection(c.id) },
            modifier = Modifier
                .padding(horizontal = 14.dp)
                .animateItem()
                .testTag("master_customer_${c.id}")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FluentSelectableAvatar(
                    iconRes = FluentIcons.Person,
                    iconTint = colors.accentBlue,
                    iconBg = colors.navPillActiveBg.copy(alpha = 0.72f),
                    isSelected = isSelected,
                    isSelectionMode = isSelectionMode,
                    contentDesc = "Pilih ${c.name}",
                    onToggleSelect = { onToggleSelection(c.id) }
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = c.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${c.city} • ${c.points} poin • Piutang ${FormatUtils.formatRupiah(c.balance)}$expNote",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusBadge(text = c.tier, textColor = colors.accentBlue, backgroundColor = colors.navPillActiveBg.copy(alpha = 0.7f))
                    if (!c.isActive) {
                        StatusBadge(text = "Nonaktif", textColor = colors.roseText, backgroundColor = colors.roseBg)
                    } else if (daysLeft != null && daysLeft < 0L) {
                        StatusBadge(text = "Expired", textColor = colors.roseText, backgroundColor = colors.roseBg)
                    } else if (daysLeft != null && daysLeft <= 30L) {
                        StatusBadge(text = "Akan Exp", textColor = colors.amberText, backgroundColor = colors.amberBg)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
fun LazyListScope.masterSuppliersSection(
    uiState: MainUiState,
    allSuppliers: List<SupplierEntity>,
    filteredSuppliers: List<SupplierEntity>,
    onSupplierSearch: (String) -> Unit,
    onSupplierDebt: (String) -> Unit,
    onOpenFilterDrawer: () -> Unit,
    onResetFilters: () -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectAllVisible: (List<String>) -> Unit,
    onClearSelection: () -> Unit,
    onViewSelected: () -> Unit,
    onEditSupplier: (SupplierEntity) -> Unit
) {
    val selectedIds = uiState.selectedSupplierIds
    val isSelectionMode = selectedIds.isNotEmpty()
    val allVisibleSelected = filteredSuppliers.isNotEmpty() && filteredSuppliers.all { it.id in selectedIds }

    item(key = "suppliers_kpi") {
        val colors = FluentTheme.colors
        val debtCount = allSuppliers.count { it.debt > 0L }
        val totalDebt = allSuppliers.sumOf { it.debt }
        val limitCount = allSuppliers.count { it.creditLimit > 0L }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FluentKpiQuickCard(
                title = "Total Pemasok",
                value = "${allSuppliers.size} Mitra",
                subtitle = "Aktif ${allSuppliers.count { it.isActive }} pemasok",
                iconRes = FluentIcons.BuildingShop,
                iconTint = colors.emeraldText,
                iconBg = colors.emeraldBg,
                subtitleDotColor = colors.emeraldText,
                isActive = false,
                onClick = onResetFilters,
                modifier = Modifier.width(140.dp).testTag("kpi_suppliers_total")
            )
            FluentKpiQuickCard(
                title = "Ada Hutang",
                value = "$debtCount Mitra",
                subtitle = FormatUtils.formatRupiahCompact(totalDebt),
                iconRes = FluentIcons.Money,
                iconTint = colors.amberText,
                iconBg = colors.amberBg,
                subtitleDotColor = colors.amberText,
                isActive = uiState.supplierDebtFilter == "Ada Hutang",
                onClick = {
                    onSupplierDebt(if (uiState.supplierDebtFilter == "Ada Hutang") "Semua Hutang" else "Ada Hutang")
                },
                modifier = Modifier.width(140.dp).testTag("kpi_suppliers_debt")
            )
            FluentKpiQuickCard(
                title = "Punya Limit",
                value = "$limitCount Mitra",
                subtitle = "Batas kredit aktif",
                iconRes = FluentIcons.Wallet,
                iconTint = colors.accentBlue,
                iconBg = colors.navPillActiveBg.copy(alpha = 0.72f),
                subtitleDotColor = colors.accentBlue,
                isActive = uiState.supplierDebtFilter == "Punya Limit",
                onClick = {
                    onSupplierDebt(if (uiState.supplierDebtFilter == "Punya Limit") "Semua Hutang" else "Punya Limit")
                },
                modifier = Modifier.width(140.dp).testTag("kpi_suppliers_limit")
            )
        }
    }

    stickyHeader(key = "suppliers_sticky_search") {
        FluentStickySearchHeader(
            searchValue = uiState.supplierSearch,
            onSearchChange = onSupplierSearch,
            searchPlaceholder = "Cari kode, nama, kota, atau telepon...",
            activeFilterCount = uiState.activeSupplierFilterCount,
            onOpenFilterDrawer = onOpenFilterDrawer,
            isSelectionMode = isSelectionMode,
            selectedCount = selectedIds.size,
            allVisibleSelected = allVisibleSelected,
            onToggleSelectAll = { onSelectAllVisible(filteredSuppliers.map { it.id }) },
            onClearSelection = onClearSelection,
            onViewSelected = onViewSelected,
            countSubtitle = "Menampilkan ${filteredSuppliers.size} dari ${allSuppliers.size} pemasok • Ketuk ikon / tahan untuk pilih",
            filterButtonTestTag = "master_suppliers_filter_drawer_button",
            selectionHeaderTestTag = "master_selection_header"
        )
    }

    selectableGroupedItems(
        allItems = allSuppliers,
        filteredItems = filteredSuppliers,
        selectedIds = selectedIds,
        idSelector = { it.id },
        keyPrefix = "sup_",
        emptyMessage = "Tidak ada pemasok ditemukan."
    ) { s, isSelected ->
        val colors = FluentTheme.colors
        val debtNote = if (s.debt > 0L) "Hutang ${FormatUtils.formatRupiah(s.debt)}" else "Lunas"
        val limitNote = if (s.creditLimit > 0L) " • Limit ${FormatUtils.formatRupiah(s.creditLimit)}" else ""
        FluentCard(
            borderColor = fluentSelectableCardBorder(isSelected),
            backgroundColor = fluentSelectableCardBackground(isSelected),
            contentPadding = PaddingValues(start = 6.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            onClick = { if (isSelectionMode) onToggleSelection(s.id) else onEditSupplier(s) },
            onLongClick = { onToggleSelection(s.id) },
            modifier = Modifier
                .padding(horizontal = 14.dp)
                .animateItem()
                .testTag("master_supplier_${s.id}")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FluentSelectableAvatar(
                    iconRes = FluentIcons.BuildingShop,
                    iconTint = colors.emeraldText,
                    iconBg = colors.emeraldBg,
                    isSelected = isSelected,
                    isSelectionMode = isSelectionMode,
                    contentDesc = "Pilih ${s.name}",
                    onToggleSelect = { onToggleSelection(s.id) }
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = s.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${s.city} • ${s.contact} • $debtNote$limitNote",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusBadge(text = s.terms, textColor = colors.emeraldText, backgroundColor = colors.emeraldBg)
                    if (!s.isActive) {
                        StatusBadge(text = "Nonaktif", textColor = colors.roseText, backgroundColor = colors.roseBg)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
fun LazyListScope.masterEmployeesSection(
    uiState: MainUiState,
    allEmployees: List<EmployeeEntity>,
    filteredEmployees: List<EmployeeEntity>,
    onEmployeeSearch: (String) -> Unit,
    onEmployeeStatus: (String) -> Unit,
    onEmployeeCommission: (String) -> Unit,
    onOpenFilterDrawer: () -> Unit,
    onResetFilters: () -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectAllVisible: (List<String>) -> Unit,
    onClearSelection: () -> Unit,
    onViewSelected: () -> Unit,
    onEditEmployee: (EmployeeEntity) -> Unit
) {
    val selectedIds = uiState.selectedEmployeeIds
    val isSelectionMode = selectedIds.isNotEmpty()
    val allVisibleSelected = filteredEmployees.isNotEmpty() && filteredEmployees.all { it.id in selectedIds }

    item(key = "employees_kpi") {
        val colors = FluentTheme.colors
        val inactiveCount = allEmployees.count { !it.isActive }
        val commissionCount = allEmployees.count { it.commissionEnabled }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FluentKpiQuickCard(
                title = "Total Staf",
                value = "${allEmployees.size} Orang",
                subtitle = "Tampil ${filteredEmployees.size} data",
                iconRes = FluentIcons.PersonBadge,
                iconTint = colors.purpleText,
                iconBg = colors.purpleBg,
                subtitleDotColor = colors.purpleText,
                isActive = false,
                onClick = onResetFilters,
                modifier = Modifier.width(136.dp).testTag("kpi_employees_total")
            )
            FluentKpiQuickCard(
                title = "Nonaktif",
                value = "$inactiveCount Orang",
                subtitle = "Tidak aktif bertugas",
                iconRes = FluentIcons.WarningFilled,
                iconTint = colors.roseText,
                iconBg = colors.roseBg,
                subtitleDotColor = colors.roseText,
                isActive = uiState.employeeStatusFilter == "Nonaktif",
                onClick = { onEmployeeStatus(if (uiState.employeeStatusFilter == "Nonaktif") "Semua" else "Nonaktif") },
                modifier = Modifier.width(136.dp).testTag("kpi_employees_inactive")
            )
            FluentKpiQuickCard(
                title = "Skema Komisi",
                value = "$commissionCount Orang",
                subtitle = "Komisi penjualan aktif",
                iconRes = FluentIcons.Money,
                iconTint = colors.emeraldText,
                iconBg = colors.emeraldBg,
                subtitleDotColor = colors.emeraldText,
                isActive = uiState.employeeCommissionFilter == "Ya",
                onClick = { onEmployeeCommission(if (uiState.employeeCommissionFilter == "Ya") "Semua" else "Ya") },
                modifier = Modifier.width(136.dp).testTag("kpi_employees_commission")
            )
        }
    }

    stickyHeader(key = "employees_sticky_search") {
        FluentStickySearchHeader(
            searchValue = uiState.employeeSearch,
            onSearchChange = onEmployeeSearch,
            searchPlaceholder = "Cari kode, nama, jabatan, atau shift...",
            activeFilterCount = uiState.activeEmployeeFilterCount,
            onOpenFilterDrawer = onOpenFilterDrawer,
            isSelectionMode = isSelectionMode,
            selectedCount = selectedIds.size,
            allVisibleSelected = allVisibleSelected,
            onToggleSelectAll = { onSelectAllVisible(filteredEmployees.map { it.id }) },
            onClearSelection = onClearSelection,
            onViewSelected = onViewSelected,
            countSubtitle = "Menampilkan ${filteredEmployees.size} dari ${allEmployees.size} karyawan • Ketuk ikon / tahan untuk pilih",
            filterButtonTestTag = "master_employees_filter_drawer_button",
            selectionHeaderTestTag = "master_selection_header"
        )
    }

    selectableGroupedItems(
        allItems = allEmployees,
        filteredItems = filteredEmployees,
        selectedIds = selectedIds,
        idSelector = { it.id },
        keyPrefix = "emp_",
        emptyMessage = "Tidak ada karyawan ditemukan."
    ) { e, isSelected ->
        val colors = FluentTheme.colors
        val commText = if (e.commissionEnabled) " • Komisi ${e.commissionPct}%" else ""
        FluentCard(
            borderColor = fluentSelectableCardBorder(isSelected),
            backgroundColor = fluentSelectableCardBackground(isSelected),
            contentPadding = PaddingValues(start = 6.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            onClick = { if (isSelectionMode) onToggleSelection(e.id) else onEditEmployee(e) },
            onLongClick = { onToggleSelection(e.id) },
            modifier = Modifier
                .padding(horizontal = 14.dp)
                .animateItem()
                .testTag("master_employee_${e.id}")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FluentSelectableAvatar(
                    iconRes = FluentIcons.PersonBadge,
                    iconTint = colors.purpleText,
                    iconBg = colors.purpleBg,
                    isSelected = isSelected,
                    isSelectionMode = isSelectionMode,
                    contentDesc = "Pilih ${e.name}",
                    onToggleSelect = { onToggleSelection(e.id) }
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = e.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${e.role} • ${e.city}$commText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusBadge(text = e.shift, textColor = colors.purpleText, backgroundColor = colors.purpleBg)
                    if (e.commissionEnabled) {
                        StatusBadge(text = "Komisi ${e.commissionPct}%", textColor = colors.emeraldText, backgroundColor = colors.emeraldBg)
                    }
                    if (!e.isActive) {
                        StatusBadge(text = "Nonaktif", textColor = colors.roseText, backgroundColor = colors.roseBg)
                    }
                }
            }
        }
    }
}
