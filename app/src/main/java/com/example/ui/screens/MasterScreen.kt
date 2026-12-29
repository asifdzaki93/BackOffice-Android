package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CustomerEntity
import com.example.data.DraftBannerSummary
import com.example.data.EmployeeEntity
import com.example.data.MasterItemEntity
import com.example.data.SupplierEntity
import com.example.ui.CustomerSortOption
import com.example.ui.EmployeeSortOption
import com.example.ui.FilterDateUtils
import com.example.ui.FilterDrawerType
import com.example.ui.ItemSortOption
import com.example.ui.MainUiState
import com.example.ui.MasterTab
import com.example.ui.SupplierSortOption
import com.example.ui.components.DraftResumeBanner
import com.example.ui.components.FluentListShimmer
import com.example.ui.theme.FluentTheme

@Composable
fun MasterScreen(
    uiState: MainUiState,
    items: List<MasterItemEntity>,
    customers: List<CustomerEntity>,
    suppliers: List<SupplierEntity>,
    employees: List<EmployeeEntity>,
    onSelectTab: (MasterTab) -> Unit,
    onOpenFilterDrawer: (FilterDrawerType) -> Unit,
    onToggleSelection: (MasterTab, String) -> Unit,
    onSelectAllVisible: (MasterTab, List<String>) -> Unit,
    onClearSelection: () -> Unit,
    // Barang
    onItemSearch: (String) -> Unit,
    onResetItemFilters: () -> Unit,
    onQuickFilterItemStock: (String) -> Unit,
    onQuickFilterItemConsignment: () -> Unit,
    onScanItemBarcode: (String) -> Unit = {},
    onEditItem: (MasterItemEntity) -> Unit,
    // Pelanggan
    onCustomerSearch: (String) -> Unit,
    onCustomerMemberFilter: (String) -> Unit,
    onResetCustomerFilters: () -> Unit,
    onEditCustomer: (CustomerEntity) -> Unit,
    // Pemasok
    onSupplierSearch: (String) -> Unit,
    onSupplierDebt: (String) -> Unit,
    onResetSupplierFilters: () -> Unit,
    onEditSupplier: (SupplierEntity) -> Unit,
    // Karyawan
    onEmployeeSearch: (String) -> Unit,
    onEmployeeStatus: (String) -> Unit,
    onEmployeeCommission: (String) -> Unit,
    onResetEmployeeFilters: () -> Unit,
    onEditEmployee: (EmployeeEntity) -> Unit,
    masterDraftSummary: DraftBannerSummary? = null,
    onResumeMasterDraft: () -> Unit = {},
    onDiscardMasterDraft: () -> Unit = {},
    isSyncing: Boolean = false,
    isCartQuickAddMode: Boolean = false,
    onQuickAddToCart: ((MasterItemEntity) -> Unit)? = null
) {
    val colors = FluentTheme.colors
    var showBarcodeScanner by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    if (showBarcodeScanner) {
        com.example.ui.components.BarcodeScannerDialog(
            title = "Pindai Barcode Barang",
            subtitle = "Arahkan kamera ke barcode produk untuk melihat info produk",
            onDismiss = { showBarcodeScanner = false },
            onScanned = { scanned ->
                showBarcodeScanner = false
                onScanItemBarcode(scanned)
            }
        )
    }

    BackHandler(enabled = uiState.isMasterSelectionMode || uiState.isPickingItemsForPurchaseDraft || isCartQuickAddMode) {
        onClearSelection()
    }

    val filteredItems = remember(
        items,
        uiState.itemSearch,
        uiState.itemCategoryFilter,
        uiState.itemGroupFilter,
        uiState.itemUnitFilter,
        uiState.itemRackFilter,
        uiState.itemSupplierFilter,
        uiState.itemStockFilter,
        uiState.itemTypeFilter,
        uiState.itemConsignmentFilter,
        uiState.itemStatusFilter,
        uiState.itemCodesFilter,
        uiState.itemSortOption
    ) {
        val q = uiState.itemSearch.trim().lowercase()
        val base = items.filter { item ->
            val matchQ = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.sku.lowercase().contains(q) ||
                item.id.lowercase().contains(q) ||
                item.alias.lowercase().contains(q) ||
                item.rack.lowercase().contains(q) ||
                item.category.lowercase().contains(q) ||
                item.groupName.lowercase().contains(q) ||
                item.supplier.lowercase().contains(q)
            val matchCat = uiState.itemCategoryFilter == "Semua" || item.category == uiState.itemCategoryFilter
            val matchGroup = uiState.itemGroupFilter == "Semua" || item.groupName == uiState.itemGroupFilter
            val matchUnit = uiState.itemUnitFilter == "Semua" || item.unit == uiState.itemUnitFilter
            val matchRack = uiState.itemRackFilter == "Semua" || item.rack == uiState.itemRackFilter
            val matchSup = uiState.itemSupplierFilter == "Semua" || item.supplier == uiState.itemSupplierFilter
            val matchSt = com.example.data.StockPolicy.matchesStockFilter(item, uiState.itemStockFilter)
            val matchType = uiState.itemTypeFilter == "Semua" || item.itemType == uiState.itemTypeFilter
            val matchCons = when (uiState.itemConsignmentFilter) {
                "Ya" -> item.isConsignment
                "Tidak" -> !item.isConsignment
                else -> true
            }
            val matchStatus = when (uiState.itemStatusFilter) {
                "Aktif" -> item.isActive
                "Nonaktif" -> !item.isActive
                else -> true
            }
            val matchCodes = uiState.itemCodesFilter.isEmpty() ||
                item.id.trim().uppercase() in uiState.itemCodesFilter ||
                item.sku.trim().uppercase() in uiState.itemCodesFilter
            matchQ && matchCat && matchGroup && matchUnit && matchRack && matchSup && matchSt && matchType && matchCons && matchStatus && matchCodes
        }
        when (uiState.itemSortOption) {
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

    val filteredCustomers = remember(
        customers,
        uiState.customerSearch,
        uiState.customerCityFilter,
        uiState.customerTierFilter,
        uiState.customerMemberFilter,
        uiState.customerStatusFilter,
        uiState.customerSortOption
    ) {
        val q = uiState.customerSearch.trim().lowercase()
        val base = customers.filter { c ->
            val matchQ = q.isEmpty() ||
                c.name.lowercase().contains(q) ||
                c.id.lowercase().contains(q) ||
                c.phone.lowercase().contains(q) ||
                c.city.lowercase().contains(q)
            val matchCity = uiState.customerCityFilter == "Semua" || c.city == uiState.customerCityFilter
            val matchTier = uiState.customerTierFilter == "Semua" || c.tier == uiState.customerTierFilter
            val matchStatus = when (uiState.customerStatusFilter) {
                "Aktif" -> c.isActive
                "Nonaktif" -> !c.isActive
                else -> true
            }
            val daysLeft = FilterDateUtils.daysFromToday(c.expiryDate)
            val matchMember = when (uiState.customerMemberFilter) {
                "Masa Aktif" -> daysLeft != null && daysLeft >= 0L
                "Akan Expired (30hr)" -> daysLeft != null && daysLeft in 0L..30L
                "Sudah Expired" -> daysLeft != null && daysLeft < 0L
                "Punya Poin" -> c.points > 0
                "Ada Piutang" -> c.balance > 0L
                else -> true
            }
            matchQ && matchCity && matchTier && matchStatus && matchMember
        }
        when (uiState.customerSortOption) {
            CustomerSortOption.NAME_ASC -> base.sortedBy { it.name.lowercase() }
            CustomerSortOption.NAME_DESC -> base.sortedByDescending { it.name.lowercase() }
            CustomerSortOption.CODE_ASC -> base.sortedBy { it.id.lowercase() }
            CustomerSortOption.POINTS_DESC -> base.sortedByDescending { it.points }
            CustomerSortOption.DEBT_DESC -> base.sortedByDescending { it.balance }
        }
    }

    val filteredSuppliers = remember(
        suppliers,
        uiState.supplierSearch,
        uiState.supplierCityFilter,
        uiState.supplierStatusFilter,
        uiState.supplierDebtFilter,
        uiState.supplierSortOption
    ) {
        val q = uiState.supplierSearch.trim().lowercase()
        val base = suppliers.filter { s ->
            val matchQ = q.isEmpty() ||
                s.name.lowercase().contains(q) ||
                s.id.lowercase().contains(q) ||
                s.contact.lowercase().contains(q) ||
                s.city.lowercase().contains(q)
            val matchCity = uiState.supplierCityFilter == "Semua" || s.city == uiState.supplierCityFilter
            val matchStatus = when (uiState.supplierStatusFilter) {
                "Aktif" -> s.isActive
                "Nonaktif" -> !s.isActive
                else -> true
            }
            val matchDebt = when (uiState.supplierDebtFilter) {
                "Ada Hutang" -> s.debt > 0L
                "Lunas" -> s.debt == 0L
                "Punya Limit" -> s.creditLimit > 0L
                else -> true
            }
            matchQ && matchCity && matchStatus && matchDebt
        }
        when (uiState.supplierSortOption) {
            SupplierSortOption.NAME_ASC -> base.sortedBy { it.name.lowercase() }
            SupplierSortOption.NAME_DESC -> base.sortedByDescending { it.name.lowercase() }
            SupplierSortOption.CODE_ASC -> base.sortedBy { it.id.lowercase() }
            SupplierSortOption.DEBT_DESC -> base.sortedByDescending { it.debt }
            SupplierSortOption.LIMIT_DESC -> base.sortedByDescending { it.creditLimit }
        }
    }

    val filteredEmployees = remember(
        employees,
        uiState.employeeSearch,
        uiState.employeeRoleFilter,
        uiState.employeeCommissionFilter,
        uiState.employeeStatusFilter,
        uiState.employeeSortOption
    ) {
        val q = uiState.employeeSearch.trim().lowercase()
        val base = employees.filter { e ->
            val matchQ = q.isEmpty() ||
                e.name.lowercase().contains(q) ||
                e.id.lowercase().contains(q) ||
                e.role.lowercase().contains(q) ||
                e.shift.lowercase().contains(q)
            val matchRole = uiState.employeeRoleFilter == "Semua" || e.role == uiState.employeeRoleFilter
            val matchComm = when (uiState.employeeCommissionFilter) {
                "Ya" -> e.commissionEnabled
                "Tidak" -> !e.commissionEnabled
                else -> true
            }
            val matchStatus = when (uiState.employeeStatusFilter) {
                "Aktif" -> e.isActive
                "Nonaktif" -> !e.isActive
                else -> true
            }
            matchQ && matchRole && matchComm && matchStatus
        }
        when (uiState.employeeSortOption) {
            EmployeeSortOption.NAME_ASC -> base.sortedBy { it.name.lowercase() }
            EmployeeSortOption.NAME_DESC -> base.sortedByDescending { it.name.lowercase() }
            EmployeeSortOption.CODE_ASC -> base.sortedBy { it.id.lowercase() }
            EmployeeSortOption.ROLE_ASC -> base.sortedBy { it.role.lowercase() }
        }
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val onViewSelected: () -> Unit = {
        coroutineScope.launch {
            val target = 2.coerceAtMost((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
            listState.animateScrollToItem(index = target, scrollOffset = 0)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (masterDraftSummary != null && !uiState.isPickingItemsForPurchaseDraft && !isCartQuickAddMode) {
            item(key = "master_draft_resume_banner") {
                Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                    DraftResumeBanner(
                        summary = masterDraftSummary,
                        onResume = onResumeMasterDraft,
                        onDiscard = onDiscardMasterDraft,
                        tagPrefix = "master_draft_banner"
                    )
                }
            }
        }

        // Fluent 2 Pivot / Segmented Control (ikut scroll hilang bersama KPI; disembunyikan saat tambah cepat ke keranjang)
        if (!isCartQuickAddMode) item(key = "master_pivot_tabs") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (colors.isDark) colors.cardBackground.copy(alpha = 0.72f)
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                    )
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                MasterTab.entries.forEach { tab ->
                    val selected = tab == uiState.masterTab
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .semantics {
                                this.role = Role.Tab
                                this.selected = selected
                                this.stateDescription = if (selected) "Aktif" else "Tidak aktif"
                            }
                            .clip(RoundedCornerShape(7.dp))
                            .clickable { onSelectTab(tab) }
                            .testTag("master_tab_${tab.name.lowercase()}"),
                        shape = RoundedCornerShape(7.dp),
                        color = if (selected) colors.cardBackground else Color.Transparent,
                        border = if (selected) BorderStroke(0.75.dp, colors.cardBorder) else null,
                        shadowElevation = if (selected) 1.dp else 0.dp
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (isSyncing) {
            item(key = "master_shimmer") {
                Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                    FluentListShimmer(count = 5)
                }
            }
        } else when (uiState.masterTab) {
            MasterTab.ITEMS -> masterItemsSection(
                uiState = uiState,
                allItems = items,
                filteredItems = filteredItems,
                onItemSearch = onItemSearch,
                onScanBarcode = { showBarcodeScanner = true },
                onOpenFilterDrawer = { onOpenFilterDrawer(FilterDrawerType.ITEMS) },
                onResetFilters = onResetItemFilters,
                onQuickFilterStock = onQuickFilterItemStock,
                onQuickFilterConsignment = onQuickFilterItemConsignment,
                onToggleSelection = { onToggleSelection(MasterTab.ITEMS, it) },
                onSelectAllVisible = { onSelectAllVisible(MasterTab.ITEMS, it) },
                onClearSelection = onClearSelection,
                onViewSelected = onViewSelected,
                onEditItem = onEditItem,
                isCartQuickAddMode = isCartQuickAddMode,
                onQuickAddToCart = onQuickAddToCart
            )

            MasterTab.CUSTOMERS -> masterCustomersSection(
                uiState = uiState,
                allCustomers = customers,
                filteredCustomers = filteredCustomers,
                onCustomerSearch = onCustomerSearch,
                onCustomerMemberFilter = onCustomerMemberFilter,
                onOpenFilterDrawer = { onOpenFilterDrawer(FilterDrawerType.CUSTOMERS) },
                onResetFilters = onResetCustomerFilters,
                onToggleSelection = { onToggleSelection(MasterTab.CUSTOMERS, it) },
                onSelectAllVisible = { onSelectAllVisible(MasterTab.CUSTOMERS, it) },
                onClearSelection = onClearSelection,
                onViewSelected = onViewSelected,
                onEditCustomer = onEditCustomer
            )

            MasterTab.SUPPLIERS -> masterSuppliersSection(
                uiState = uiState,
                allSuppliers = suppliers,
                filteredSuppliers = filteredSuppliers,
                onSupplierSearch = onSupplierSearch,
                onSupplierDebt = onSupplierDebt,
                onOpenFilterDrawer = { onOpenFilterDrawer(FilterDrawerType.SUPPLIERS) },
                onResetFilters = onResetSupplierFilters,
                onToggleSelection = { onToggleSelection(MasterTab.SUPPLIERS, it) },
                onSelectAllVisible = { onSelectAllVisible(MasterTab.SUPPLIERS, it) },
                onClearSelection = onClearSelection,
                onViewSelected = onViewSelected,
                onEditSupplier = onEditSupplier
            )

            MasterTab.EMPLOYEES -> masterEmployeesSection(
                uiState = uiState,
                allEmployees = employees,
                filteredEmployees = filteredEmployees,
                onEmployeeSearch = onEmployeeSearch,
                onEmployeeStatus = onEmployeeStatus,
                onEmployeeCommission = onEmployeeCommission,
                onOpenFilterDrawer = { onOpenFilterDrawer(FilterDrawerType.EMPLOYEES) },
                onResetFilters = onResetEmployeeFilters,
                onToggleSelection = { onToggleSelection(MasterTab.EMPLOYEES, it) },
                onSelectAllVisible = { onSelectAllVisible(MasterTab.EMPLOYEES, it) },
                onClearSelection = onClearSelection,
                onViewSelected = onViewSelected,
                onEditEmployee = onEditEmployee
            )
        }
    }
}
