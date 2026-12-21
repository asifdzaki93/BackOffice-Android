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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.components.FluentAdvancedFilterButton
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentCheckBox
import com.example.ui.components.FluentEmptyState
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentKpiQuickCard
import com.example.ui.components.FluentListItem
import com.example.ui.components.FluentSearchField
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentTheme

fun LazyListScope.masterItemsSection(
    uiState: MainUiState,
    allItems: List<MasterItemEntity>,
    filteredItems: List<MasterItemEntity>,
    onItemSearch: (String) -> Unit,
    onOpenFilterDrawer: () -> Unit,
    onResetFilters: () -> Unit,
    onQuickFilterStock: (String) -> Unit,
    onQuickFilterConsignment: () -> Unit,
    onToggleItemSelection: (String) -> Unit,
    onSelectAllItems: (List<String>) -> Unit,
    onEditItem: (MasterItemEntity) -> Unit
) {
    item(key = "items_header") {
        val colors = FluentTheme.colors
        val totalSku = allItems.size
        val lowStockCount = allItems.count { it.stock in 1..6 }
        val outOfStockCount = allItems.count { it.stock == 0 }
        val consignmentCount = allItems.count { it.isConsignment }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                    modifier = Modifier.width(160.dp).testTag("kpi_items_total")
                )
                FluentKpiQuickCard(
                    title = "Stok Kritis",
                    value = "$lowStockCount Item",
                    subtitle = "Sisa 1–6 unit",
                    iconRes = FluentIcons.WarningFilled,
                    iconTint = colors.amberText,
                    iconBg = colors.amberBg,
                    subtitleDotColor = colors.amberText,
                    isActive = uiState.itemStockFilter == "Menipis",
                    onClick = { onQuickFilterStock("Menipis") },
                    modifier = Modifier.width(160.dp).testTag("kpi_items_low")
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
                    modifier = Modifier.width(160.dp).testTag("kpi_items_out")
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
                    modifier = Modifier.width(160.dp).testTag("kpi_items_consignment")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentSearchField(
                    value = uiState.itemSearch,
                    onValueChange = onItemSearch,
                    placeholder = "Cari SKU, nama, alias, atau rak...",
                    modifier = Modifier.weight(1f).testTag("master_search_input")
                )
                FluentAdvancedFilterButton(
                    activeCount = uiState.activeItemFilterCount,
                    onClick = onOpenFilterDrawer,
                    modifier = Modifier.testTag("master_items_filter_drawer_button")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Menampilkan ${filteredItems.size} dari $totalSku barang",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = { onSelectAllItems(filteredItems.map { it.id }) },
                    modifier = Modifier.testTag("master_select_all_button")
                ) {
                    Text(
                        text = if (filteredItems.isNotEmpty() && filteredItems.all { it.id in uiState.selectedItemIds }) "Batal Pilih" else "Pilih Semua",
                        color = colors.accentBlue,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }

    if (filteredItems.isEmpty()) {
        item(key = "items_empty") { FluentEmptyState("Tidak ada barang yang cocok dengan filter.") }
    } else {
        items(filteredItems, key = { it.id }) { item ->
            MasterItemRowCard(
                item = item,
                checked = item.id in uiState.selectedItemIds,
                onToggleSelection = { onToggleItemSelection(item.id) },
                onClick = { onEditItem(item) }
            )
        }
    }
}

@Composable
private fun MasterItemRowCard(
    item: MasterItemEntity,
    checked: Boolean,
    onToggleSelection: () -> Unit,
    onClick: () -> Unit
) {
    val colors = FluentTheme.colors
    val (badgeLabel, badgeText, badgeBg) = when {
        item.stock == 0 -> Triple("Habis", colors.roseText, colors.roseBg)
        item.stock <= 6 -> Triple("Menipis (${item.stock})", colors.amberText, colors.amberBg)
        else -> Triple("Tersedia (${item.stock})", colors.emeraldText, colors.emeraldBg)
    }
    FluentCard(
        borderColor = if (checked) FluentBlue else colors.cardBorder,
        contentPadding = PaddingValues(start = 2.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        onClick = onClick,
        modifier = Modifier.testTag("master_item_${item.id}")
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FluentCheckBox(
                checked = checked,
                onCheckedChange = { onToggleSelection() },
                contentDesc = "Pilih ${item.name}"
            )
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
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${item.sku} • ${item.category}/${item.groupName} • ${item.rack} • ${item.unit}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Text(
                        text = FormatUtils.formatRupiah(item.price),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.accentBlue
                    )
                }
                if (item.itemType != "Barang" || item.isConsignment || !item.isActive) {
                    Spacer(modifier = Modifier.height(6.dp))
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
        }
    }
}

fun LazyListScope.masterCustomersSection(
    uiState: MainUiState,
    allCustomers: List<CustomerEntity>,
    filteredCustomers: List<CustomerEntity>,
    onCustomerSearch: (String) -> Unit,
    onCustomerMemberFilter: (String) -> Unit,
    onOpenFilterDrawer: () -> Unit,
    onResetFilters: () -> Unit,
    onCustomerBulkOptions: () -> Unit,
    onEditCustomer: (CustomerEntity) -> Unit
) {
    item(key = "customers_header") {
        val colors = FluentTheme.colors
        val debtCount = allCustomers.count { it.balance > 0L }
        val totalDebt = allCustomers.sumOf { it.balance }
        val expiringCount = allCustomers.count {
            val d = FilterDateUtils.daysFromToday(it.expiryDate)
            d != null && d in 0L..30L
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                    modifier = Modifier.width(164.dp).testTag("kpi_customers_total")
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
                    modifier = Modifier.width(164.dp).testTag("kpi_customers_debt")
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
                    modifier = Modifier.width(164.dp).testTag("kpi_customers_expiring")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentSearchField(
                    value = uiState.customerSearch,
                    onValueChange = onCustomerSearch,
                    placeholder = "Cari kode, nama, kota, atau telepon...",
                    modifier = Modifier.weight(1f)
                )
                FluentAdvancedFilterButton(
                    activeCount = uiState.activeCustomerFilterCount,
                    onClick = onOpenFilterDrawer,
                    modifier = Modifier.testTag("master_customers_filter_drawer_button")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Menampilkan ${filteredCustomers.size} dari ${allCustomers.size} pelanggan",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onCustomerBulkOptions),
                    shape = RoundedCornerShape(8.dp),
                    color = colors.navPillActiveBg.copy(alpha = 0.75f),
                    border = BorderStroke(0.75.dp, colors.accentBlue.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FluentIcon(resId = FluentIcons.People, tint = colors.accentBlue, modifier = Modifier.size(15.dp))
                        Text("Opsi Massal", color = colors.accentBlue, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (filteredCustomers.isEmpty()) {
        item(key = "customers_empty") { FluentEmptyState("Tidak ada pelanggan ditemukan.") }
    } else {
        items(filteredCustomers, key = { it.id }) { c ->
            val colors = FluentTheme.colors
            val daysLeft = FilterDateUtils.daysFromToday(c.expiryDate)
            val expNote = when {
                daysLeft == null -> ""
                daysLeft < 0L -> " • Expired"
                else -> " • Exp ${FilterDateUtils.formatShortDate(c.expiryDate)}"
            }
            FluentListItem(
                primaryText = c.name,
                secondaryText = "${c.city} • ${c.points} poin • Piutang ${FormatUtils.formatRupiah(c.balance)}$expNote",
                leadingContent = {
                    Box(
                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(colors.navPillActiveBg.copy(alpha = 0.7f)),
                        contentAlignment = Alignment.Center
                    ) {
                        FluentIcon(resId = FluentIcons.Person, tint = colors.accentBlue, modifier = Modifier.size(18.dp))
                    }
                },
                trailingContent = {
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
                },
                onClick = { onEditCustomer(c) }
            )
        }
    }
}

fun LazyListScope.masterSuppliersSection(
    uiState: MainUiState,
    allSuppliers: List<SupplierEntity>,
    filteredSuppliers: List<SupplierEntity>,
    onSupplierSearch: (String) -> Unit,
    onSupplierDebt: (String) -> Unit,
    onOpenFilterDrawer: () -> Unit,
    onResetFilters: () -> Unit,
    onEditSupplier: (SupplierEntity) -> Unit
) {
    item(key = "suppliers_header") {
        val colors = FluentTheme.colors
        val debtCount = allSuppliers.count { it.debt > 0L }
        val totalDebt = allSuppliers.sumOf { it.debt }
        val limitCount = allSuppliers.count { it.creditLimit > 0L }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                    modifier = Modifier.width(164.dp).testTag("kpi_suppliers_total")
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
                    modifier = Modifier.width(164.dp).testTag("kpi_suppliers_debt")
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
                    modifier = Modifier.width(164.dp).testTag("kpi_suppliers_limit")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentSearchField(
                    value = uiState.supplierSearch,
                    onValueChange = onSupplierSearch,
                    placeholder = "Cari kode, nama, kota, atau telepon...",
                    modifier = Modifier.weight(1f)
                )
                FluentAdvancedFilterButton(
                    activeCount = uiState.activeSupplierFilterCount,
                    onClick = onOpenFilterDrawer,
                    modifier = Modifier.testTag("master_suppliers_filter_drawer_button")
                )
            }

            Text(
                text = "Menampilkan ${filteredSuppliers.size} dari ${allSuppliers.size} pemasok",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (filteredSuppliers.isEmpty()) {
        item(key = "suppliers_empty") { FluentEmptyState("Tidak ada pemasok ditemukan.") }
    } else {
        items(filteredSuppliers, key = { it.id }) { s ->
            val colors = FluentTheme.colors
            val debtNote = if (s.debt > 0L) "Hutang ${FormatUtils.formatRupiah(s.debt)}" else "Lunas"
            val limitNote = if (s.creditLimit > 0L) " • Limit ${FormatUtils.formatRupiah(s.creditLimit)}" else ""
            FluentListItem(
                primaryText = s.name,
                secondaryText = "${s.city} • ${s.contact} • $debtNote$limitNote",
                leadingContent = {
                    Box(
                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(colors.emeraldBg),
                        contentAlignment = Alignment.Center
                    ) {
                        FluentIcon(resId = FluentIcons.BuildingShop, tint = colors.emeraldText, modifier = Modifier.size(18.dp))
                    }
                },
                trailingContent = {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusBadge(text = s.terms, textColor = colors.emeraldText, backgroundColor = colors.emeraldBg)
                        if (!s.isActive) {
                            StatusBadge(text = "Nonaktif", textColor = colors.roseText, backgroundColor = colors.roseBg)
                        }
                    }
                },
                onClick = { onEditSupplier(s) }
            )
        }
    }
}

fun LazyListScope.masterEmployeesSection(
    uiState: MainUiState,
    allEmployees: List<EmployeeEntity>,
    filteredEmployees: List<EmployeeEntity>,
    onEmployeeSearch: (String) -> Unit,
    onEmployeeStatus: (String) -> Unit,
    onEmployeeCommission: (String) -> Unit,
    onOpenFilterDrawer: () -> Unit,
    onResetFilters: () -> Unit,
    onEditEmployee: (EmployeeEntity) -> Unit
) {
    item(key = "employees_header") {
        val colors = FluentTheme.colors
        val inactiveCount = allEmployees.count { !it.isActive }
        val commissionCount = allEmployees.count { it.commissionEnabled }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                    modifier = Modifier.width(160.dp).testTag("kpi_employees_total")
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
                    modifier = Modifier.width(160.dp).testTag("kpi_employees_inactive")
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
                    modifier = Modifier.width(160.dp).testTag("kpi_employees_commission")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentSearchField(
                    value = uiState.employeeSearch,
                    onValueChange = onEmployeeSearch,
                    placeholder = "Cari kode, nama, jabatan, atau shift...",
                    modifier = Modifier.weight(1f)
                )
                FluentAdvancedFilterButton(
                    activeCount = uiState.activeEmployeeFilterCount,
                    onClick = onOpenFilterDrawer,
                    modifier = Modifier.testTag("master_employees_filter_drawer_button")
                )
            }

            Text(
                text = "Menampilkan ${filteredEmployees.size} dari ${allEmployees.size} karyawan",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (filteredEmployees.isEmpty()) {
        item(key = "employees_empty") { FluentEmptyState("Tidak ada karyawan ditemukan.") }
    } else {
        items(filteredEmployees, key = { it.id }) { e ->
            val colors = FluentTheme.colors
            val commText = if (e.commissionEnabled) " • Komisi ${e.commissionPct}%" else ""
            FluentListItem(
                primaryText = e.name,
                secondaryText = "${e.role} • ${e.city}$commText",
                leadingContent = {
                    Box(
                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(colors.purpleBg),
                        contentAlignment = Alignment.Center
                    ) {
                        FluentIcon(resId = FluentIcons.PersonBadge, tint = colors.purpleText, modifier = Modifier.size(18.dp))
                    }
                },
                trailingContent = {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusBadge(text = e.shift, textColor = colors.purpleText, backgroundColor = colors.purpleBg)
                        if (e.commissionEnabled) {
                            StatusBadge(text = "Komisi ${e.commissionPct}%", textColor = colors.emeraldText, backgroundColor = colors.emeraldBg)
                        }
                        if (!e.isActive) {
                            StatusBadge(text = "Nonaktif", textColor = colors.roseText, backgroundColor = colors.roseBg)
                        }
                    }
                },
                onClick = { onEditEmployee(e) }
            )
        }
    }
}
