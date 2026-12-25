package com.example.ui.components

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.api.KasirDtoMappers
import com.example.data.api.MasterLookupStore
import com.example.ui.CustomerSortOption
import com.example.ui.EmployeeSortOption
import com.example.ui.FilterDateUtils
import com.example.ui.FilterDrawerType
import com.example.ui.ItemSortOption
import com.example.ui.MainUiState
import com.example.ui.MainViewModel
import com.example.ui.PurchasingTab
import com.example.ui.SalesTab
import com.example.ui.SupplierSortOption
import com.example.ui.TxSortOption
import com.example.ui.theme.FluentTheme
import java.util.Calendar
import java.util.Locale

/**
 * Bottom Sheet Filter Drawer tunggal, rapi, dan profesional untuk seluruh tabel data BackOffice.
 * Menggunakan grup tipis berlabel, grid dropdown 2 kolom seragam, chip filter ringkas,
 * serta indikator jumlah hasil langsung di tombol Terapkan.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterDrawerHost(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val drawerType = uiState.activeFilterDrawer ?: return

    val items by viewModel.items.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val employees by viewModel.employees.collectAsStateWithLifecycle()
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val purchaseOrders by viewModel.purchaseOrders.collectAsStateWithLifecycle()
    val transactionReturns by viewModel.transactionReturns.collectAsStateWithLifecycle()
    val bilyetGiros by viewModel.bilyetGiros.collectAsStateWithLifecycle()

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val alias = FluentTheme.alias

    val activeCount = when (drawerType) {
        FilterDrawerType.ITEMS -> uiState.activeItemFilterCount
        FilterDrawerType.CUSTOMERS -> uiState.activeCustomerFilterCount
        FilterDrawerType.SUPPLIERS -> uiState.activeSupplierFilterCount
        FilterDrawerType.EMPLOYEES -> uiState.activeEmployeeFilterCount
        FilterDrawerType.SALES -> uiState.activeSalesFilterCount
        FilterDrawerType.PO -> uiState.activePoFilterCount
    }
    val hasAnyResettable = when (drawerType) {
        FilterDrawerType.ITEMS -> uiState.hasActiveItemFilters
        FilterDrawerType.CUSTOMERS -> uiState.hasActiveCustomerFilters
        FilterDrawerType.SUPPLIERS -> uiState.hasActiveSupplierFilters
        FilterDrawerType.EMPLOYEES -> uiState.hasActiveEmployeeFilters
        FilterDrawerType.SALES -> uiState.hasActiveSalesFilters
        FilterDrawerType.PO -> uiState.hasActivePoFilters
    }

    val matchedCount = remember(
        drawerType, uiState, items, customers, suppliers, employees, sales, purchaseOrders, transactionReturns, bilyetGiros
    ) {
        when (drawerType) {
            FilterDrawerType.ITEMS -> {
                val q = uiState.itemSearch.trim().lowercase()
                items.count { item ->
                    val matchQ = q.isEmpty() || item.name.lowercase().contains(q) || item.sku.lowercase().contains(q) ||
                        item.id.lowercase().contains(q) || item.alias.lowercase().contains(q) || item.rack.lowercase().contains(q)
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
            }
            FilterDrawerType.CUSTOMERS -> {
                val q = uiState.customerSearch.trim().lowercase()
                customers.count { c ->
                    val matchQ = q.isEmpty() || c.name.lowercase().contains(q) || c.id.lowercase().contains(q) ||
                        c.phone.lowercase().contains(q) || c.city.lowercase().contains(q)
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
            }
            FilterDrawerType.SUPPLIERS -> {
                val q = uiState.supplierSearch.trim().lowercase()
                suppliers.count { s ->
                    val matchQ = q.isEmpty() || s.name.lowercase().contains(q) || s.id.lowercase().contains(q) ||
                        s.contact.lowercase().contains(q) || s.city.lowercase().contains(q)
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
            }
            FilterDrawerType.EMPLOYEES -> {
                val q = uiState.employeeSearch.trim().lowercase()
                employees.count { e ->
                    val matchQ = q.isEmpty() || e.name.lowercase().contains(q) || e.id.lowercase().contains(q) ||
                        e.role.lowercase().contains(q) || e.shift.lowercase().contains(q)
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
            }
            FilterDrawerType.SALES -> {
                val q = uiState.salesSearch.trim().lowercase()
                when (uiState.salesTab) {
                    SalesTab.HISTORY -> sales.count { s ->
                        FilterDateUtils.matchesPeriod(
                            s.dateIso,
                            uiState.salesPeriodFilter,
                            uiState.salesCustomFromIso,
                            uiState.salesCustomToIso
                        ) &&
                            (uiState.salesCustomerFilter == "Semua" || s.customer == uiState.salesCustomerFilter) &&
                            (uiState.salesCashierFilter == "Semua" || s.cashier == uiState.salesCashierFilter) &&
                            (uiState.salesStatusFilter == "Semua" || s.status == uiState.salesStatusFilter) &&
                            KasirDtoMappers.matchesMethodFilter(s.method, uiState.salesMethodFilter) &&
                            (q.isEmpty() || s.id.lowercase().contains(q) || s.customer.lowercase().contains(q) || s.cashier.lowercase().contains(q) || s.notes.lowercase().contains(q))
                    }
                    SalesTab.RETURNS -> transactionReturns.count { r ->
                        r.returnType == "SALE" &&
                            FilterDateUtils.matchesPeriod(
                                r.dateIso,
                                uiState.salesPeriodFilter,
                                uiState.salesCustomFromIso,
                                uiState.salesCustomToIso
                            ) &&
                            (uiState.salesCustomerFilter == "Semua" || r.partyName == uiState.salesCustomerFilter) &&
                            (q.isEmpty() || r.id.lowercase().contains(q) || r.refNumber.lowercase().contains(q) || r.partyName.lowercase().contains(q) || r.reason.lowercase().contains(q))
                    }
                    SalesTab.RECEIVABLES -> sales.count { s ->
                        s.isReceivable &&
                            (uiState.salesCustomerFilter == "Semua" || s.customer == uiState.salesCustomerFilter) &&
                            when (uiState.salesReceivableFilter) {
                                "Belum Lunas" -> s.remainingBalance > 0L
                                "Jatuh Tempo" -> s.remainingBalance > 0L && s.dueDateIso.isNotBlank() && s.dueDateIso < FilterDateUtils.REFERENCE_TODAY_ISO
                                "Lunas" -> s.remainingBalance == 0L
                                else -> true
                            } &&
                            (q.isEmpty() || s.id.lowercase().contains(q) || s.customer.lowercase().contains(q))
                    }
                }
            }
            FilterDrawerType.PO -> {
                val q = uiState.poSearch.trim().lowercase()
                when (uiState.purchasingTab) {
                    PurchasingTab.RECEIPTS_PO -> purchaseOrders.count { p ->
                        (p.status != "Diterima" || FilterDateUtils.matchesPeriod(
                            p.dateIso,
                            uiState.poPeriodFilter,
                            uiState.poCustomFromIso,
                            uiState.poCustomToIso
                        )) &&
                            (uiState.poSupplierFilter == "Semua" || p.supplier == uiState.poSupplierFilter) &&
                            (uiState.poStatusFilter == "Semua" || p.status == uiState.poStatusFilter) &&
                            (uiState.poPaymentMethodFilter == "Semua" || p.paymentMethod.contains(uiState.poPaymentMethodFilter, ignoreCase = true)) &&
                            (q.isEmpty() || p.poNumber.lowercase().contains(q) || p.supplier.lowercase().contains(q) || p.warehouse.lowercase().contains(q) || p.paymentMethod.lowercase().contains(q))
                    }
                    PurchasingTab.PAYABLES -> purchaseOrders.count { p ->
                        p.isPayable &&
                            (uiState.poSupplierFilter == "Semua" || p.supplier == uiState.poSupplierFilter) &&
                            when (uiState.poPayableStatusFilter) {
                                "Belum Lunas" -> p.remainingDebt > 0L
                                "Sebagian" -> p.paidAmount > 0L && p.remainingDebt > 0L
                                "Lunas" -> p.remainingDebt == 0L
                                else -> true
                            } &&
                            (q.isEmpty() || p.poNumber.lowercase().contains(q) || p.supplier.lowercase().contains(q))
                    }
                    PurchasingTab.RETURNS -> transactionReturns.count { r ->
                        r.returnType == "PURCHASE" &&
                            FilterDateUtils.matchesPeriod(
                                r.dateIso,
                                uiState.poPeriodFilter,
                                uiState.poCustomFromIso,
                                uiState.poCustomToIso
                            ) &&
                            (uiState.poSupplierFilter == "Semua" || r.partyName == uiState.poSupplierFilter) &&
                            (q.isEmpty() || r.id.lowercase().contains(q) || r.refNumber.lowercase().contains(q) || r.partyName.lowercase().contains(q))
                    }
                }
            }
        }
    }

    val divisionOptions = remember(items) {
        listOf("Semua") + items.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val groupOptions = remember(items, uiState.itemCategoryFilter) {
        val scoped = if (uiState.itemCategoryFilter == "Semua") items else items.filter { it.category == uiState.itemCategoryFilter }
        listOf("Semua") + scoped.map { it.groupName }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val unitOptions = remember(items) {
        listOf("Semua") + items.map { it.unit }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val rackOptions = remember(items) {
        listOf("Semua") + items.map { it.rack }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val itemSupplierOptions = remember(items) {
        listOf("Semua") + items.map { it.supplier }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val customerCityOptions = remember(customers) {
        listOf("Semua") + customers.map { it.city }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val supplierCityOptions = remember(suppliers) {
        listOf("Semua") + suppliers.map { it.city }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val employeeRoleOptions = remember(employees) {
        listOf("Semua") + employees.map { it.role }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val salesCustomerOptions = remember(sales) {
        listOf("Semua") + sales.map { it.customer }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val salesCashierOptions = remember(sales) {
        listOf("Semua") + sales.map { it.cashier }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val poSupplierOptions = remember(purchaseOrders) {
        listOf("Semua") + purchaseOrders.map { it.supplier }
            .filter { it.isNotBlank() }.distinct().sorted()
    }

    fun resetActive() {
        when (drawerType) {
            FilterDrawerType.ITEMS -> viewModel.resetItemFilters()
            FilterDrawerType.CUSTOMERS -> viewModel.resetCustomerFilters()
            FilterDrawerType.SUPPLIERS -> viewModel.resetSupplierFilters()
            FilterDrawerType.EMPLOYEES -> viewModel.resetEmployeeFilters()
            FilterDrawerType.SALES -> viewModel.resetSalesFilters()
            FilterDrawerType.PO -> viewModel.resetPoFilters()
        }
    }

    ModalBottomSheet(
        onDismissRequest = { viewModel.closeFilterDrawer() },
        sheetState = sheetState,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        scrimColor = Color.Black.copy(alpha = 0.42f),
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { FluentSheetHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("filter_drawer_panel")
        ) {
            // Header bersih & kompak
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    FluentIcon(
                        resId = FluentIcons.Filter,
                        tint = alias.brandForeground1,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = drawerType.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = alias.neutralForeground1
                        )
                        val defaultSummaryLabel = when (drawerType) {
                            FilterDrawerType.SALES -> {
                                val label = FilterDateUtils.periodDisplayLabel(
                                    uiState.salesPeriodFilter,
                                    uiState.salesCustomFromIso,
                                    uiState.salesCustomToIso
                                )
                                "Periode $label ($matchedCount data)"
                            }
                            FilterDrawerType.PO -> {
                                val label = FilterDateUtils.periodDisplayLabel(
                                    uiState.poPeriodFilter,
                                    uiState.poCustomFromIso,
                                    uiState.poCustomToIso
                                )
                                "Periode $label ($matchedCount data)"
                            }
                            else -> "Menampilkan semua ($matchedCount data)"
                        }
                        Text(
                            text = if (activeCount > 0) "$activeCount filter aktif • $matchedCount cocok" else defaultSummaryLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activeCount > 0) alias.brandForeground1 else alias.neutralForeground2
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasAnyResettable) {
                        TextButton(onClick = { resetActive() }) {
                            Text(
                                text = "Reset",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = alias.brandForeground1
                            )
                        }
                    }
                    IconButton(
                        onClick = { viewModel.closeFilterDrawer() },
                        modifier = Modifier.testTag("filter_drawer_close")
                    ) {
                        FluentIcon(
                            resId = FluentIcons.Dismiss,
                            contentDescription = "Tutup filter",
                            tint = alias.neutralForeground1,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = alias.neutralStroke2)

            // Isi filter: grup tipis + grid 2 kolom seragam + chip ringkas
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (drawerType) {
                    FilterDrawerType.ITEMS -> ItemsFilterContent(
                        uiState = uiState,
                        divisionOptions = divisionOptions,
                        groupOptions = groupOptions,
                        unitOptions = unitOptions,
                        rackOptions = rackOptions,
                        supplierOptions = itemSupplierOptions,
                        viewModel = viewModel
                    )

                    FilterDrawerType.CUSTOMERS -> CustomersFilterContent(
                        uiState = uiState,
                        cityOptions = customerCityOptions,
                        viewModel = viewModel
                    )

                    FilterDrawerType.SUPPLIERS -> SuppliersFilterContent(
                        uiState = uiState,
                        cityOptions = supplierCityOptions,
                        viewModel = viewModel
                    )

                    FilterDrawerType.EMPLOYEES -> EmployeesFilterContent(
                        uiState = uiState,
                        roleOptions = employeeRoleOptions,
                        viewModel = viewModel
                    )

                    FilterDrawerType.SALES -> SalesFilterContent(
                        uiState = uiState,
                        customerOptions = salesCustomerOptions,
                        cashierOptions = salesCashierOptions,
                        viewModel = viewModel
                    )

                    FilterDrawerType.PO -> PoFilterContent(
                        uiState = uiState,
                        supplierOptions = poSupplierOptions,
                        viewModel = viewModel
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
            }

            // Footer lengket
            HorizontalDivider(color = alias.neutralStroke2)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FluentSecondaryButton(
                    text = "Reset Filter",
                    leadingIcon = FluentIcons.FilterDismiss,
                    enabled = hasAnyResettable,
                    onClick = { resetActive() },
                    modifier = Modifier
                        .weight(0.95f)
                        .testTag("filter_drawer_reset")
                )
                FluentPrimaryButton(
                    text = "Terapkan ($matchedCount)",
                    onClick = { viewModel.closeFilterDrawer() },
                    modifier = Modifier
                        .weight(1.25f)
                        .testTag("filter_drawer_apply")
                )
            }
        }
    }
}

@Composable
private fun FilterGroupHeader(title: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = FluentTheme.alias.neutralForeground2
        )
        HorizontalDivider(
            thickness = 0.75.dp,
            color = FluentTheme.alias.neutralStroke2.copy(alpha = 0.8f)
        )
    }
}

@Composable
private fun LabeledDropdown(
    label: String,
    selectedLabel: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    defaultValue: String = "Semua",
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FluentFieldLabel(label)
        FluentDropdownChip(
            selectedLabel = selectedLabel,
            options = options,
            onSelect = onSelect,
            isHighlighted = selectedLabel != defaultValue,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LabeledChipGroup(
    label: String,
    options: List<String>,
    selectedOption: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FluentFieldLabel(label)
        FluentFilterChipGroup(
            options = options,
            selectedOption = selectedOption,
            onSelect = onSelect
        )
    }
}

@Composable
private fun ItemsFilterContent(
    uiState: MainUiState,
    divisionOptions: List<String>,
    groupOptions: List<String>,
    unitOptions: List<String>,
    rackOptions: List<String>,
    supplierOptions: List<String>,
    viewModel: MainViewModel
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterGroupHeader("Kategori & Lokasi")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabeledDropdown("Divisi", uiState.itemCategoryFilter, divisionOptions, { viewModel.updateItemCategoryFilter(it) }, modifier = Modifier.weight(1f))
            LabeledDropdown("Kelompok", uiState.itemGroupFilter, groupOptions, { viewModel.updateItemGroupFilter(it) }, modifier = Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabeledDropdown("Satuan", uiState.itemUnitFilter, unitOptions, { viewModel.updateItemUnitFilter(it) }, modifier = Modifier.weight(1f))
            LabeledDropdown("Rak / Lokasi", uiState.itemRackFilter, rackOptions, { viewModel.updateItemRackFilter(it) }, modifier = Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabeledDropdown("Pemasok", uiState.itemSupplierFilter, supplierOptions, { viewModel.updateItemSupplierFilter(it) }, modifier = Modifier.weight(1f))
            val itemTypeFilterOptions = remember {
                listOf("Semua") + MasterLookupStore.current.enums.itemTypes
                    .ifEmpty { listOf("Barang", "BHP", "Barang Gabungan", "Jasa") }
            }
            LabeledDropdown("Jenis Barang", uiState.itemTypeFilter, itemTypeFilterOptions, { viewModel.updateItemTypeFilter(it) }, modifier = Modifier.weight(1f))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterGroupHeader("Stok & Status")
        LabeledChipGroup(
            label = "Status Stok",
            options = listOf("Semua", "Tersedia", "Menipis", "Habis", "Perlu Restok", "Over Stok"),
            selectedOption = uiState.itemStockFilter,
            onSelect = { viewModel.updateItemStockFilter(it) }
        )
        LabeledChipGroup(
            label = "Konsinyasi",
            options = listOf("Semua", "Ya", "Tidak"),
            selectedOption = uiState.itemConsignmentFilter,
            onSelect = { viewModel.updateItemConsignmentFilter(it) }
        )
        LabeledChipGroup(
            label = "Status Barang",
            options = listOf("Semua", "Aktif", "Nonaktif"),
            selectedOption = uiState.itemStatusFilter,
            onSelect = { viewModel.updateItemStatusFilter(it) }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterGroupHeader("Urutan Tampilan")
        LabeledDropdown(
            label = "Urutkan Berdasarkan",
            selectedLabel = uiState.itemSortOption.label,
            options = ItemSortOption.entries.map { it.label },
            onSelect = { label ->
                ItemSortOption.entries.firstOrNull { it.label == label }?.let(viewModel::updateItemSort)
            },
            defaultValue = ItemSortOption.NEWEST.label,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CustomersFilterContent(
    uiState: MainUiState,
    cityOptions: List<String>,
    viewModel: MainViewModel
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterGroupHeader("Wilayah & Membership")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabeledDropdown("Kota", uiState.customerCityFilter, cityOptions, { viewModel.updateCustomerCityFilter(it) }, modifier = Modifier.weight(1f))
            val memberLevelFilterOptions = remember {
                listOf("Semua") + MasterLookupStore.current.enums.memberLevels
                    .ifEmpty { listOf("Level 1", "Level 2", "Level 3", "Level 4", "Level 5") }
            }
            LabeledDropdown("Level Member", uiState.customerTierFilter, memberLevelFilterOptions, { viewModel.updateCustomerTierFilter(it) }, modifier = Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabeledDropdown(
                label = "Status Member",
                selectedLabel = uiState.customerMemberFilter,
                options = listOf("Semua Member", "Masa Aktif", "Akan Expired (30hr)", "Sudah Expired", "Punya Poin", "Ada Piutang"),
                onSelect = { viewModel.updateCustomerMemberFilter(it) },
                defaultValue = "Semua Member",
                modifier = Modifier.weight(1f)
            )
            LabeledDropdown(
                label = "Urutkan",
                selectedLabel = uiState.customerSortOption.label,
                options = CustomerSortOption.entries.map { it.label },
                onSelect = { label ->
                    CustomerSortOption.entries.firstOrNull { it.label == label }?.let(viewModel::updateCustomerSort)
                },
                defaultValue = CustomerSortOption.NAME_ASC.label,
                modifier = Modifier.weight(1f)
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterGroupHeader("Status Aktif")
        LabeledChipGroup(
            label = "Status Pelanggan",
            options = listOf("Semua", "Aktif", "Nonaktif"),
            selectedOption = uiState.customerStatusFilter,
            onSelect = { viewModel.updateCustomerStatusFilter(it) }
        )
    }
}

@Composable
private fun SuppliersFilterContent(
    uiState: MainUiState,
    cityOptions: List<String>,
    viewModel: MainViewModel
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterGroupHeader("Wilayah & Keuangan")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabeledDropdown("Kota", uiState.supplierCityFilter, cityOptions, { viewModel.updateSupplierCityFilter(it) }, modifier = Modifier.weight(1f))
            LabeledDropdown(
                label = "Status Hutang",
                selectedLabel = uiState.supplierDebtFilter,
                options = listOf("Semua Hutang", "Ada Hutang", "Lunas", "Punya Limit"),
                onSelect = { viewModel.updateSupplierDebtFilter(it) },
                defaultValue = "Semua Hutang",
                modifier = Modifier.weight(1f)
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterGroupHeader("Status & Urutan")
        LabeledChipGroup(
            label = "Status Pemasok",
            options = listOf("Semua", "Aktif", "Nonaktif"),
            selectedOption = uiState.supplierStatusFilter,
            onSelect = { viewModel.updateSupplierStatusFilter(it) }
        )
        LabeledDropdown(
            label = "Urutkan Berdasarkan",
            selectedLabel = uiState.supplierSortOption.label,
            options = SupplierSortOption.entries.map { it.label },
            onSelect = { label ->
                SupplierSortOption.entries.firstOrNull { it.label == label }?.let(viewModel::updateSupplierSort)
            },
            defaultValue = SupplierSortOption.NAME_ASC.label,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun EmployeesFilterContent(
    uiState: MainUiState,
    roleOptions: List<String>,
    viewModel: MainViewModel
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterGroupHeader("Jabatan & Urutan")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabeledDropdown("Jabatan", uiState.employeeRoleFilter, roleOptions, { viewModel.updateEmployeeRoleFilter(it) }, modifier = Modifier.weight(1f))
            LabeledDropdown(
                label = "Urutkan",
                selectedLabel = uiState.employeeSortOption.label,
                options = EmployeeSortOption.entries.map { it.label },
                onSelect = { label ->
                    EmployeeSortOption.entries.firstOrNull { it.label == label }?.let(viewModel::updateEmployeeSort)
                },
                defaultValue = EmployeeSortOption.NAME_ASC.label,
                modifier = Modifier.weight(1f)
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterGroupHeader("Komisi & Status")
        LabeledChipGroup(
            label = "Skema Komisi",
            options = listOf("Semua", "Ya", "Tidak"),
            selectedOption = uiState.employeeCommissionFilter,
            onSelect = { viewModel.updateEmployeeCommissionFilter(it) }
        )
        LabeledChipGroup(
            label = "Status Karyawan",
            options = listOf("Semua", "Aktif", "Nonaktif"),
            selectedOption = uiState.employeeStatusFilter,
            onSelect = { viewModel.updateEmployeeStatusFilter(it) }
        )
    }
}

@Composable
private fun SalesFilterContent(
    uiState: MainUiState,
    customerOptions: List<String>,
    cashierOptions: List<String>,
    viewModel: MainViewModel
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterGroupHeader("Periode & Status (${uiState.salesTab.label})")
        if (uiState.salesTab != SalesTab.RECEIVABLES) {
            LabeledChipGroup(
                label = "Periode Transaksi",
                options = listOf("Semua", "Hari Ini", "7 Hari", "Bulan Ini", "Kustom"),
                selectedOption = uiState.salesPeriodFilter,
                onSelect = { viewModel.updateSalesPeriodFilter(it) }
            )
            if (uiState.salesPeriodFilter == "Kustom") {
                CustomDateRangeSection(
                    fromIso = uiState.salesCustomFromIso,
                    toIso = uiState.salesCustomToIso,
                    onApplyRange = { fromIso, toIso -> viewModel.applySalesCustomPeriod(fromIso, toIso) },
                    testTagPrefix = "sales"
                )
            }
        }
        if (uiState.salesTab == SalesTab.HISTORY) {
            LabeledChipGroup(
                label = "Status Transaksi",
                options = listOf("Semua", "Lunas", "Belum Lunas", "Pending", "Batal"),
                selectedOption = uiState.salesStatusFilter,
                onSelect = { viewModel.updateSalesStatusFilter(it) }
            )
        }
        if (uiState.salesTab == SalesTab.RECEIVABLES) {
            LabeledChipGroup(
                label = "Status Piutang",
                options = listOf("Semua", "Belum Lunas", "Jatuh Tempo", "Lunas"),
                selectedOption = uiState.salesReceivableFilter,
                onSelect = { viewModel.updateSalesReceivableFilter(it) }
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterGroupHeader("Relasi, Kasir & Urutan")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabeledDropdown("Pelanggan", uiState.salesCustomerFilter, customerOptions, { viewModel.updateSalesCustomerFilter(it) }, modifier = Modifier.weight(1f))
            if (uiState.salesTab == SalesTab.HISTORY) {
                LabeledDropdown("Kasir", uiState.salesCashierFilter, cashierOptions, { viewModel.updateSalesCashierFilter(it) }, modifier = Modifier.weight(1f))
            }
        }
        if (uiState.salesTab == SalesTab.HISTORY) {
            LabeledDropdown(
                label = "Metode Pembayaran",
                selectedLabel = uiState.salesMethodFilter,
                options = listOf("Semua", "Tunai", "Non-Tunai", "QRIS", "Transfer", "Debit", "Kredit"),
                onSelect = { viewModel.updateSalesMethodFilter(it) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        LabeledDropdown(
            label = "Urutkan Berdasarkan",
            selectedLabel = uiState.salesSortOption.label,
            options = TxSortOption.entries.map { it.label },
            onSelect = { label ->
                TxSortOption.entries.firstOrNull { it.label == label }?.let(viewModel::updateSalesSort)
            },
            defaultValue = TxSortOption.NEWEST.label,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PoFilterContent(
    uiState: MainUiState,
    supplierOptions: List<String>,
    viewModel: MainViewModel
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterGroupHeader("Periode & Status (${uiState.purchasingTab.label})")
        if (uiState.purchasingTab == PurchasingTab.RECEIPTS_PO || uiState.purchasingTab == PurchasingTab.RETURNS) {
            LabeledChipGroup(
                label = "Periode Dokumen",
                options = listOf("Semua", "Hari Ini", "7 Hari", "Bulan Ini", "Kustom"),
                selectedOption = uiState.poPeriodFilter,
                onSelect = { viewModel.updatePoPeriodFilter(it) }
            )
            if (uiState.poPeriodFilter == "Kustom") {
                CustomDateRangeSection(
                    fromIso = uiState.poCustomFromIso,
                    toIso = uiState.poCustomToIso,
                    onApplyRange = { fromIso, toIso -> viewModel.applyPoCustomPeriod(fromIso, toIso) },
                    testTagPrefix = "po"
                )
            }
        }
        if (uiState.purchasingTab == PurchasingTab.RECEIPTS_PO) {
            LabeledChipGroup(
                label = "Status PO / GRN",
                options = listOf("Semua", "Menunggu", "Dikirim", "Diterima"),
                selectedOption = uiState.poStatusFilter,
                onSelect = { viewModel.updatePoStatusFilter(it) }
            )
        }
        if (uiState.purchasingTab == PurchasingTab.PAYABLES) {
            LabeledChipGroup(
                label = "Status Pembayaran Hutang",
                options = listOf("Semua", "Belum Lunas", "Sebagian", "Lunas"),
                selectedOption = uiState.poPayableStatusFilter,
                onSelect = { viewModel.updatePoPayableStatusFilter(it) }
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterGroupHeader("Pemasok, Pembayaran & Urutan")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabeledDropdown("Pemasok", uiState.poSupplierFilter, supplierOptions, { viewModel.updatePoSupplierFilter(it) }, modifier = Modifier.weight(1f))
            if (uiState.purchasingTab == PurchasingTab.RECEIPTS_PO) {
                val paymentFilterOptions = remember {
                    listOf("Semua") + MasterLookupStore.current.enums.purchaseTerms
                        .ifEmpty { listOf("Tunai", "Tempo 7 Hari", "Tempo 14 Hari", "Tempo 30 Hari", "Kredit") }
                }
                LabeledDropdown(
                    label = "Cara Bayar",
                    selectedLabel = uiState.poPaymentMethodFilter,
                    options = paymentFilterOptions,
                    onSelect = { viewModel.updatePoPaymentMethodFilter(it) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        LabeledDropdown(
            label = "Urutkan Berdasarkan",
            selectedLabel = uiState.poSortOption.label,
            options = TxSortOption.entries.map { it.label },
            onSelect = { label ->
                TxSortOption.entries.firstOrNull { it.label == label }?.let(viewModel::updatePoSort)
            },
            defaultValue = TxSortOption.NEWEST.label,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CustomDateRangeSection(
    fromIso: String,
    toIso: String,
    onApplyRange: (String, String) -> Unit,
    testTagPrefix: String
) {
    val colors = FluentTheme.colors
    val (normFrom, normTo) = FilterDateUtils.normalizeCustomRange(fromIso, toIso)
    var activeDateTarget by remember { mutableStateOf<String?>(null) } // "FROM" | "TO"
    val presets = remember {
        listOf(
            "Bulan Ini" to FilterDateUtils.currentMonthRange(),
            "Bulan Lalu" to FilterDateUtils.lastMonthRange(),
            "30 Hari" to FilterDateUtils.lastDaysRange(30),
            "Tahun Ini" to FilterDateUtils.currentYearRange()
        )
    }

    if (activeDateTarget != null) {
        val isFrom = activeDateTarget == "FROM"
        FluentDatePickerSheet(
            title = if (isFrom) "Pilih Tanggal Awal" else "Pilih Tanggal Akhir",
            initialIso = if (isFrom) normFrom else normTo,
            onConfirmIso = { picked ->
                if (isFrom) onApplyRange(picked, normTo)
                else onApplyRange(normFrom, picked)
            },
            onDismiss = { activeDateTarget = null }
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = colors.inputBackground.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FluentFieldLabel("Rentang Tanggal Kustom (Kalender)")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presets.forEach { (label, range) ->
                    val isSelected = normFrom == range.first && normTo == range.second
                    FluentPillButton(
                        text = label,
                        selected = isSelected,
                        onClick = { onApplyRange(range.first, range.second) },
                        modifier = Modifier.testTag("${testTagPrefix}_preset_${label.lowercase(Locale.US).replace(" ", "_")}")
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterDateFieldButton(
                    label = "Dari Tanggal",
                    value = FilterDateUtils.formatShortDate(normFrom),
                    onClick = { activeDateTarget = "FROM" },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("${testTagPrefix}_custom_from_button")
                )
                FilterDateFieldButton(
                    label = "Sampai Tanggal",
                    value = FilterDateUtils.formatShortDate(normTo),
                    onClick = { activeDateTarget = "TO" },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("${testTagPrefix}_custom_to_button")
                )
            }
        }
    }
}

@Composable
private fun FilterDateFieldButton(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FluentIcon(
                    resId = FluentIcons.Calendar,
                    contentDescription = label,
                    tint = colors.accentBlue,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }
    }
}
