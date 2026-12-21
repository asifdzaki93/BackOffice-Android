package com.example.ui.components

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
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.CustomerSortOption
import com.example.ui.EmployeeSortOption
import com.example.ui.FilterDrawerType
import com.example.ui.ItemSortOption
import com.example.ui.MainUiState
import com.example.ui.MainViewModel
import com.example.ui.SupplierSortOption
import com.example.ui.TxSortOption
import com.example.ui.theme.FluentTheme

/**
 * Bottom Sheet Filter Drawer tunggal & kompak untuk seluruh tabel data BackOffice.
 * Menggunakan kombinasi dropdown berpasangan (2 kolom) dan segmented pill kompak
 * agar semua filter tetap mudah dijangkau satu tangan.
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
    val poSupplierOptions = remember(purchaseOrders) {
        listOf("Semua") + purchaseOrders.map { it.supplier }.filter { it.isNotBlank() }.distinct().sorted()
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
            // Header kompak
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
                        modifier = Modifier.size(19.dp)
                    )
                    Column {
                        Text(
                            text = drawerType.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = alias.neutralForeground1
                        )
                        Text(
                            text = if (activeCount > 0) "$activeCount filter aktif" else "Semua data ditampilkan",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activeCount > 0) alias.brandForeground1 else alias.neutralForeground2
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
            HorizontalDivider(color = alias.neutralStroke2)

            // Isi filter kompak tanpa kotak section bertumpuk
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    onClick = {
                        when (drawerType) {
                            FilterDrawerType.ITEMS -> viewModel.resetItemFilters()
                            FilterDrawerType.CUSTOMERS -> viewModel.resetCustomerFilters()
                            FilterDrawerType.SUPPLIERS -> viewModel.resetSupplierFilters()
                            FilterDrawerType.EMPLOYEES -> viewModel.resetEmployeeFilters()
                            FilterDrawerType.SALES -> viewModel.resetSalesFilters()
                            FilterDrawerType.PO -> viewModel.resetPoFilters()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("filter_drawer_reset")
                )
                FluentPrimaryButton(
                    text = "Terapkan",
                    onClick = { viewModel.closeFilterDrawer() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("filter_drawer_apply")
                )
            }
        }
    }
}

@Composable
private fun CompactDivider() {
    HorizontalDivider(color = FluentTheme.alias.neutralStroke2.copy(alpha = 0.7f))
}

@Composable
private fun LabeledDropdown(
    label: String,
    selectedLabel: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FluentFieldLabel(label)
        FluentDropdownChip(
            selectedLabel = selectedLabel,
            options = options,
            onSelect = onSelect,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LabeledSegmentedRow(
    label: String,
    options: List<String>,
    selectedOption: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FluentFieldLabel(label)
        FluentCompactSegmentedRow(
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
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LabeledDropdown(
            label = "Divisi",
            selectedLabel = uiState.itemCategoryFilter,
            options = divisionOptions,
            onSelect = { viewModel.updateItemCategoryFilter(it) },
            modifier = Modifier.weight(1f)
        )
        LabeledDropdown(
            label = "Kelompok",
            selectedLabel = uiState.itemGroupFilter,
            options = groupOptions,
            onSelect = { viewModel.updateItemGroupFilter(it) },
            modifier = Modifier.weight(1f)
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LabeledDropdown(
            label = "Satuan",
            selectedLabel = uiState.itemUnitFilter,
            options = unitOptions,
            onSelect = { viewModel.updateItemUnitFilter(it) },
            modifier = Modifier.weight(1f)
        )
        LabeledDropdown(
            label = "Rak / Lokasi",
            selectedLabel = uiState.itemRackFilter,
            options = rackOptions,
            onSelect = { viewModel.updateItemRackFilter(it) },
            modifier = Modifier.weight(1f)
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LabeledDropdown(
            label = "Pemasok",
            selectedLabel = uiState.itemSupplierFilter,
            options = supplierOptions,
            onSelect = { viewModel.updateItemSupplierFilter(it) },
            modifier = Modifier.weight(1f)
        )
        LabeledDropdown(
            label = "Jenis Barang",
            selectedLabel = uiState.itemTypeFilter,
            options = listOf("Semua", "Barang", "BHP", "Barang Gabungan", "Jasa"),
            onSelect = { viewModel.updateItemTypeFilter(it) },
            modifier = Modifier.weight(1f)
        )
    }

    CompactDivider()

    LabeledSegmentedRow(
        label = "Status Stok",
        options = listOf("Semua", "Tersedia", "Menipis", "Habis"),
        selectedOption = uiState.itemStockFilter,
        onSelect = { viewModel.updateItemStockFilter(it) }
    )
    LabeledSegmentedRow(
        label = "Konsinyasi",
        options = listOf("Semua", "Ya", "Tidak"),
        selectedOption = uiState.itemConsignmentFilter,
        onSelect = { viewModel.updateItemConsignmentFilter(it) }
    )
    LabeledSegmentedRow(
        label = "Status Barang",
        options = listOf("Semua", "Aktif", "Nonaktif"),
        selectedOption = uiState.itemStatusFilter,
        onSelect = { viewModel.updateItemStatusFilter(it) }
    )

    CompactDivider()

    LabeledDropdown(
        label = "Urutkan",
        selectedLabel = uiState.itemSortOption.label,
        options = ItemSortOption.entries.map { it.label },
        onSelect = { label ->
            ItemSortOption.entries.firstOrNull { it.label == label }?.let(viewModel::updateItemSort)
        },
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun CustomersFilterContent(
    uiState: MainUiState,
    cityOptions: List<String>,
    viewModel: MainViewModel
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LabeledDropdown(
            label = "Kota",
            selectedLabel = uiState.customerCityFilter,
            options = cityOptions,
            onSelect = { viewModel.updateCustomerCityFilter(it) },
            modifier = Modifier.weight(1f)
        )
        LabeledDropdown(
            label = "Level Member",
            selectedLabel = uiState.customerTierFilter,
            options = listOf("Semua", "Level 1", "Level 2", "Level 3", "Level 4", "Level 5"),
            onSelect = { viewModel.updateCustomerTierFilter(it) },
            modifier = Modifier.weight(1f)
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LabeledDropdown(
            label = "Status Member",
            selectedLabel = uiState.customerMemberFilter,
            options = listOf("Semua Member", "Masa Aktif", "Akan Expired (30hr)", "Sudah Expired", "Punya Poin", "Ada Piutang"),
            onSelect = { viewModel.updateCustomerMemberFilter(it) },
            modifier = Modifier.weight(1f)
        )
        LabeledDropdown(
            label = "Urutkan",
            selectedLabel = uiState.customerSortOption.label,
            options = CustomerSortOption.entries.map { it.label },
            onSelect = { label ->
                CustomerSortOption.entries.firstOrNull { it.label == label }?.let(viewModel::updateCustomerSort)
            },
            modifier = Modifier.weight(1f)
        )
    }

    CompactDivider()

    LabeledSegmentedRow(
        label = "Status Pelanggan",
        options = listOf("Semua", "Aktif", "Nonaktif"),
        selectedOption = uiState.customerStatusFilter,
        onSelect = { viewModel.updateCustomerStatusFilter(it) }
    )
}

@Composable
private fun SuppliersFilterContent(
    uiState: MainUiState,
    cityOptions: List<String>,
    viewModel: MainViewModel
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LabeledDropdown(
            label = "Kota",
            selectedLabel = uiState.supplierCityFilter,
            options = cityOptions,
            onSelect = { viewModel.updateSupplierCityFilter(it) },
            modifier = Modifier.weight(1f)
        )
        LabeledDropdown(
            label = "Status Hutang",
            selectedLabel = uiState.supplierDebtFilter,
            options = listOf("Semua Hutang", "Ada Hutang", "Lunas", "Punya Limit"),
            onSelect = { viewModel.updateSupplierDebtFilter(it) },
            modifier = Modifier.weight(1f)
        )
    }
    LabeledDropdown(
        label = "Urutkan",
        selectedLabel = uiState.supplierSortOption.label,
        options = SupplierSortOption.entries.map { it.label },
        onSelect = { label ->
            SupplierSortOption.entries.firstOrNull { it.label == label }?.let(viewModel::updateSupplierSort)
        },
        modifier = Modifier.fillMaxWidth()
    )

    CompactDivider()

    LabeledSegmentedRow(
        label = "Status Pemasok",
        options = listOf("Semua", "Aktif", "Nonaktif"),
        selectedOption = uiState.supplierStatusFilter,
        onSelect = { viewModel.updateSupplierStatusFilter(it) }
    )
}

@Composable
private fun EmployeesFilterContent(
    uiState: MainUiState,
    roleOptions: List<String>,
    viewModel: MainViewModel
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LabeledDropdown(
            label = "Jabatan",
            selectedLabel = uiState.employeeRoleFilter,
            options = roleOptions,
            onSelect = { viewModel.updateEmployeeRoleFilter(it) },
            modifier = Modifier.weight(1f)
        )
        LabeledDropdown(
            label = "Urutkan",
            selectedLabel = uiState.employeeSortOption.label,
            options = EmployeeSortOption.entries.map { it.label },
            onSelect = { label ->
                EmployeeSortOption.entries.firstOrNull { it.label == label }?.let(viewModel::updateEmployeeSort)
            },
            modifier = Modifier.weight(1f)
        )
    }

    CompactDivider()

    LabeledSegmentedRow(
        label = "Skema Komisi",
        options = listOf("Semua", "Ya", "Tidak"),
        selectedOption = uiState.employeeCommissionFilter,
        onSelect = { viewModel.updateEmployeeCommissionFilter(it) }
    )
    LabeledSegmentedRow(
        label = "Status Karyawan",
        options = listOf("Semua", "Aktif", "Nonaktif"),
        selectedOption = uiState.employeeStatusFilter,
        onSelect = { viewModel.updateEmployeeStatusFilter(it) }
    )
}

@Composable
private fun SalesFilterContent(
    uiState: MainUiState,
    customerOptions: List<String>,
    viewModel: MainViewModel
) {
    LabeledSegmentedRow(
        label = "Periode Transaksi",
        options = listOf("Semua", "Hari Ini", "7 Hari", "Bulan Ini"),
        selectedOption = uiState.salesPeriodFilter,
        onSelect = { viewModel.updateSalesPeriodFilter(it) }
    )
    LabeledSegmentedRow(
        label = "Status Transaksi",
        options = listOf("Semua", "Lunas", "Pending", "Batal"),
        selectedOption = uiState.salesStatusFilter,
        onSelect = { viewModel.updateSalesStatusFilter(it) }
    )

    CompactDivider()

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LabeledDropdown(
            label = "Pelanggan",
            selectedLabel = uiState.salesCustomerFilter,
            options = customerOptions,
            onSelect = { viewModel.updateSalesCustomerFilter(it) },
            modifier = Modifier.weight(1f)
        )
        LabeledDropdown(
            label = "Metode Bayar",
            selectedLabel = uiState.salesMethodFilter,
            options = listOf("Semua", "QRIS", "Tunai", "Transfer", "Debit"),
            onSelect = { viewModel.updateSalesMethodFilter(it) },
            modifier = Modifier.weight(1f)
        )
    }
    LabeledDropdown(
        label = "Urutkan",
        selectedLabel = uiState.salesSortOption.label,
        options = TxSortOption.entries.map { it.label },
        onSelect = { label ->
            TxSortOption.entries.firstOrNull { it.label == label }?.let(viewModel::updateSalesSort)
        },
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun PoFilterContent(
    uiState: MainUiState,
    supplierOptions: List<String>,
    viewModel: MainViewModel
) {
    LabeledSegmentedRow(
        label = "Periode PO",
        options = listOf("Semua", "Hari Ini", "7 Hari", "Bulan Ini"),
        selectedOption = uiState.poPeriodFilter,
        onSelect = { viewModel.updatePoPeriodFilter(it) }
    )
    LabeledSegmentedRow(
        label = "Status PO",
        options = listOf("Semua", "Menunggu", "Dikirim", "Diterima"),
        selectedOption = uiState.poStatusFilter,
        onSelect = { viewModel.updatePoStatusFilter(it) }
    )

    CompactDivider()

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LabeledDropdown(
            label = "Pemasok",
            selectedLabel = uiState.poSupplierFilter,
            options = supplierOptions,
            onSelect = { viewModel.updatePoSupplierFilter(it) },
            modifier = Modifier.weight(1f)
        )
        LabeledDropdown(
            label = "Urutkan",
            selectedLabel = uiState.poSortOption.label,
            options = TxSortOption.entries.map { it.label },
            onSelect = { label ->
                TxSortOption.entries.firstOrNull { it.label == label }?.let(viewModel::updatePoSort)
            },
            modifier = Modifier.weight(1f)
        )
    }
}
