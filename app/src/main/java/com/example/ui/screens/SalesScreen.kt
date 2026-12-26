package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SaleEntity
import com.example.data.TransactionReturnEntity
import com.example.data.api.KasirDtoMappers
import com.example.data.api.ReceivableCreditMeta
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.MainUiState
import com.example.ui.SalesTab
import com.example.ui.TxSortOption
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentListShimmer
import com.example.ui.components.FluentSelectableAvatar
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentStickySearchHeader
import com.example.ui.components.HorizontalKpiStrip
import com.example.ui.components.StatusBadge
import com.example.ui.components.TransactionSubTabBar
import com.example.ui.components.TxKpiCardSpec
import com.example.ui.components.TxSubTabSpec
import com.example.ui.components.fluentSelectableCardBackground
import com.example.ui.components.fluentSelectableCardBorder
import com.example.ui.components.selectableGroupedItems
import com.example.ui.theme.FluentTheme

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SalesScreen(
    uiState: MainUiState,
    sales: List<SaleEntity>,
    saleReturns: List<TransactionReturnEntity>,
    onSelectTab: (SalesTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenFilterDrawer: () -> Unit,
    onQuickFilterMethod: (String) -> Unit,
    onResetFilters: () -> Unit,
    onSaleClick: (SaleEntity) -> Unit,
    onReturnClick: (TransactionReturnEntity) -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectAllVisible: (List<String>) -> Unit,
    onClearSelection: () -> Unit,
    onLoadMoreSales: () -> Unit = {},
    onContinueSearchScan: () -> Unit = {},
    isSyncing: Boolean = false
) {
    BackHandler(enabled = uiState.isSalesSelectionMode) {
        onClearSelection()
    }
    val colors = FluentTheme.colors
    val q = uiState.salesSearch.trim().lowercase()

    val periodLabel = remember(uiState.salesPeriodFilter, uiState.salesCustomFromIso, uiState.salesCustomToIso) {
        FilterDateUtils.periodDisplayLabel(
            uiState.salesPeriodFilter,
            uiState.salesCustomFromIso,
            uiState.salesCustomToIso
        )
    }

    // Filter untuk Riwayat Jual
    val filteredSales = remember(
        sales, q, uiState.salesPeriodFilter, uiState.salesCustomFromIso, uiState.salesCustomToIso,
        uiState.salesCustomerFilter, uiState.salesCashierFilter, uiState.salesMethodFilter,
        uiState.salesStatusFilter, uiState.salesSortOption
    ) {
        val base = sales.filter { s ->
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
        when (uiState.salesSortOption) {
            TxSortOption.NEWEST -> base.sortedByDescending { it.dateIso }
            TxSortOption.TOTAL_DESC -> base.sortedByDescending { it.total }
            TxSortOption.TOTAL_ASC -> base.sortedBy { it.total }
        }
    }

    // Filter untuk Retur Jual
    val filteredReturns = remember(
        saleReturns, q, uiState.salesPeriodFilter, uiState.salesCustomFromIso, uiState.salesCustomToIso, uiState.salesCustomerFilter
    ) {
        saleReturns.filter { r ->
            FilterDateUtils.matchesPeriod(
                r.dateIso,
                uiState.salesPeriodFilter,
                uiState.salesCustomFromIso,
                uiState.salesCustomToIso
            ) &&
                (uiState.salesCustomerFilter == "Semua" || r.partyName == uiState.salesCustomerFilter) &&
                (q.isEmpty() || r.id.lowercase().contains(q) || r.refNumber.lowercase().contains(q) || r.partyName.lowercase().contains(q) || r.reason.lowercase().contains(q))
        }
    }

    // Filter untuk Piutang & Cicilan
    val filteredReceivables = remember(
        sales, q, uiState.salesCustomerFilter, uiState.salesReceivableFilter, uiState.salesSortOption
    ) {
        val base = sales.filter { s ->
            s.isReceivable &&
                (uiState.salesCustomerFilter == "Semua" || s.customer == uiState.salesCustomerFilter) &&
                when (uiState.salesReceivableFilter) {
                    "Belum Lunas" -> s.remainingBalance > 0L
                    "Jatuh Tempo" -> {
                        val meta = uiState.receivableMetaById[s.id]
                        s.remainingBalance > 0L && (
                            meta?.isOverdue == true ||
                                (s.dueDateIso.isNotBlank() && s.dueDateIso < FilterDateUtils.REFERENCE_TODAY_ISO)
                            )
                    }
                    "Lunas" -> s.remainingBalance == 0L
                    else -> true
                } &&
                (q.isEmpty() || s.id.lowercase().contains(q) || s.customer.lowercase().contains(q))
        }
        when (uiState.salesSortOption) {
            TxSortOption.NEWEST -> base.sortedByDescending { it.dateIso }
            TxSortOption.TOTAL_DESC -> base.sortedByDescending { it.remainingBalance }
            TxSortOption.TOTAL_ASC -> base.sortedBy { it.remainingBalance }
        }
    }

    // 4 Kartu KPI Penjualan Hybrid: angka utama & metode bayar resmi dari server (sales-by-payment)
    val hasLocalFilter = q.isNotEmpty() ||
        uiState.salesCustomerFilter != "Semua" ||
        uiState.salesCashierFilter != "Semua" ||
        uiState.salesMethodFilter != "Semua" ||
        uiState.salesStatusFilter != "Semua"
    val salesMeta = uiState.salesMeta
    val totalKnownSalesCount = maxOf(sales.size, uiState.salesTotalCount, salesMeta.totalCount)

    val kpiCards = remember(
        filteredSales, sales, salesMeta, hasLocalFilter, periodLabel,
        uiState.salesTab, uiState.salesMethodFilter, uiState.salesHasMore, colors
    ) {
        val valid = filteredSales.filter { it.status != "Batal" }
        val localTotal = valid.sumOf { it.total }
        val useServerTotals = salesMeta.isFromServer && !hasLocalFilter
        val totalAll = if (useServerTotals && (salesMeta.totalRevenue > 0L || salesMeta.totalCount > 0)) salesMeta.totalRevenue else localTotal
        val totalCountDisplay = if (useServerTotals && (salesMeta.totalCount > 0 || salesMeta.totalRevenue > 0L)) salesMeta.totalCount else valid.size

        val tunai = valid.filter { KasirDtoMappers.classifyPaymentMethod(it.method) == KasirDtoMappers.PaymentBucket.CASH }
        val nonTunai = valid.filter { KasirDtoMappers.classifyPaymentMethod(it.method) == KasirDtoMappers.PaymentBucket.NON_CASH }
        val metaCashTotal = salesMeta.cashTotal
        val metaCashCount = salesMeta.cashCount
        val metaNonCashTotal = salesMeta.nonCashTotal
        val metaNonCashCount = salesMeta.nonCashCount
        val useServerBreakdown = useServerTotals &&
            salesMeta.hasPaymentBreakdown &&
            metaCashTotal != null &&
            metaCashCount != null &&
            metaNonCashTotal != null &&
            metaNonCashCount != null
        val cashValue = if (useServerBreakdown && metaCashTotal != null) metaCashTotal else tunai.sumOf { it.total }
        val cashCount = if (useServerBreakdown && metaCashCount != null) metaCashCount else tunai.size
        val nonCashValue = if (useServerBreakdown && metaNonCashTotal != null) metaNonCashTotal else nonTunai.sumOf { it.total }
        val nonCashCount = if (useServerBreakdown && metaNonCashCount != null) metaNonCashCount else nonTunai.size
        val isPartialBreakdown = uiState.salesHasMore && !useServerBreakdown

        val piutangList = sales.filter { it.remainingBalance > 0L }
        val piutangTotal = if (salesMeta.isFromServer && salesMeta.openReceivablesTotal > 0L && piutangList.isEmpty()) {
            salesMeta.openReceivablesTotal
        } else {
            piutangList.sumOf { it.remainingBalance }
        }
        val piutangCount = if (piutangList.isNotEmpty()) maxOf(piutangList.size, salesMeta.openReceivablesCount) else salesMeta.openReceivablesCount

        listOf(
            TxKpiCardSpec(
                title = "Total Penjualan",
                value = FormatUtils.formatRupiah(totalAll),
                subtitle = "${FormatUtils.formatNumber(totalCountDisplay)} nota ($periodLabel)",
                iconRes = FluentIcons.ReceiptRegular,
                iconTint = colors.accentBlue,
                iconBg = colors.navPillActiveBg.copy(alpha = 0.72f),
                subtitleDotColor = colors.accentBlue,
                isActive = false,
                testTag = "kpi_sales_total",
                onClick = onResetFilters
            ),
            TxKpiCardSpec(
                title = "Metode Tunai",
                value = FormatUtils.formatRupiah(cashValue),
                subtitle = when {
                    useServerBreakdown && cashCount == 0 && cashValue > 0L -> "Total Tunai ($periodLabel)"
                    isPartialBreakdown -> "${FormatUtils.formatNumber(cashCount)} trx termuat"
                    else -> "${FormatUtils.formatNumber(cashCount)} transaksi"
                },
                iconRes = FluentIcons.Money,
                iconTint = colors.emeraldText,
                iconBg = colors.emeraldBg,
                subtitleDotColor = colors.emeraldText,
                isActive = uiState.salesTab == SalesTab.HISTORY && uiState.salesMethodFilter == "Tunai",
                testTag = "kpi_sales_cash",
                onClick = { onQuickFilterMethod("Tunai") }
            ),
            TxKpiCardSpec(
                title = "Non-Tunai",
                value = FormatUtils.formatRupiah(nonCashValue),
                subtitle = when {
                    useServerBreakdown && nonCashCount == 0 && nonCashValue > 0L -> "QRIS / TF / Debit"
                    isPartialBreakdown -> "${FormatUtils.formatNumber(nonCashCount)} trx termuat"
                    else -> "${FormatUtils.formatNumber(nonCashCount)} QRIS/TF/Debit"
                },
                iconRes = FluentIcons.Wallet,
                iconTint = colors.indigoText,
                iconBg = colors.indigoBg,
                subtitleDotColor = colors.indigoText,
                isActive = uiState.salesTab == SalesTab.HISTORY && (uiState.salesMethodFilter == "Non-Tunai" || uiState.salesMethodFilter == "QRIS"),
                testTag = "kpi_sales_noncash",
                onClick = { onQuickFilterMethod("Non-Tunai") }
            ),
            TxKpiCardSpec(
                title = "Kredit / Piutang",
                value = FormatUtils.formatRupiah(piutangTotal),
                subtitle = "${FormatUtils.formatNumber(piutangCount)} belum lunas",
                iconRes = FluentIcons.WarningFilled,
                iconTint = if (piutangTotal > 0L) colors.amberText else colors.emeraldText,
                iconBg = if (piutangTotal > 0L) colors.amberBg else colors.emeraldBg,
                subtitleDotColor = if (piutangTotal > 0L) colors.amberText else colors.emeraldText,
                isActive = uiState.salesTab == SalesTab.RECEIVABLES,
                testTag = "kpi_sales_receivable",
                onClick = { onSelectTab(SalesTab.RECEIVABLES) }
            )
        )
    }

    val openReceivableCount = remember(sales, salesMeta) {
        val localCount = sales.count { it.remainingBalance > 0L }
        if (localCount > 0) maxOf(localCount, salesMeta.openReceivablesCount) else salesMeta.openReceivablesCount
    }
    val subTabs = remember(totalKnownSalesCount, saleReturns.size, openReceivableCount) {
        listOf(
            TxSubTabSpec(SalesTab.HISTORY, "Riwayat", totalKnownSalesCount),
            TxSubTabSpec(SalesTab.RETURNS, "Retur Jual", saleReturns.size),
            TxSubTabSpec(SalesTab.RECEIVABLES, "Piutang", openReceivableCount)
        )
    }

    val allReceivables = remember(sales) { sales.filter { it.isReceivable } }
    val visibleSelectableIds = when (uiState.salesTab) {
        SalesTab.HISTORY -> filteredSales.map { it.id }
        SalesTab.RECEIVABLES -> filteredReceivables.map { it.id }
        SalesTab.RETURNS -> filteredReturns.map { it.id }
    }
    val allVisibleSelected = visibleSelectableIds.isNotEmpty() && visibleSelectableIds.all { it in uiState.selectedSalesIds }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val onViewSelected: () -> Unit = {
        coroutineScope.launch {
            val target = 2.coerceAtMost((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
            listState.animateScrollToItem(index = target, scrollOffset = 0)
        }
    }

    // Infinite scroll otomatis saat mendekati akhir daftar Riwayat Penjualan
    LaunchedEffect(listState, uiState.salesTab, uiState.salesHasMore, uiState.isSalesLoadingMore, uiState.isSalesExhaustingSearch, filteredSales.size) {
        if (uiState.salesTab != SalesTab.HISTORY || !uiState.salesHasMore || uiState.isSalesLoadingMore || uiState.isSalesExhaustingSearch) return@LaunchedEffect
        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            val total = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= (total - 6).coerceAtLeast(0)
        }
            .distinctUntilChanged()
            .collect { nearEnd ->
                if (nearEnd && uiState.salesHasMore && !uiState.isSalesLoadingMore && !uiState.isSalesExhaustingSearch) {
                    onLoadMoreSales()
                }
            }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Fluent 2 Pivot / Segmented Control (ikut scroll hilang bersama KPI)
        item(key = "sales_tabs") {
            Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                TransactionSubTabBar(
                    tabs = subTabs,
                    selected = uiState.salesTab,
                    onSelect = onSelectTab,
                    tagPrefix = "sales"
                )
            }
        }

        // KPI Strip (ikut scroll hilang ke atas saat pengguna scroll daftar)
        item(key = "sales_kpi") {
            Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                HorizontalKpiStrip(cards = kpiCards)
            }
        }

        // Sticky Search + Filter + Bilah Mode Pilih
        stickyHeader(key = "sales_sticky_search") {
            val placeholder = when (uiState.salesTab) {
                SalesTab.HISTORY -> "Cari no. nota, pelanggan, kasir..."
                SalesTab.RETURNS -> "Cari no. retur, nota asal, pelanggan..."
                SalesTab.RECEIVABLES -> "Cari no. nota / pelanggan piutang..."
            }
            val totalKnown = maxOf(sales.size, uiState.salesTotalCount, uiState.salesMeta.totalCount)
            val countText = when (uiState.salesTab) {
                SalesTab.HISTORY -> "Menampilkan ${FormatUtils.formatNumber(filteredSales.size)} dari ${FormatUtils.formatNumber(totalKnown)} nota ($periodLabel) • Tahan untuk multi-pilih"
                SalesTab.RETURNS -> "Menampilkan ${FormatUtils.formatNumber(filteredReturns.size)} dokumen retur jual • Tahan untuk ekspor CSV"
                SalesTab.RECEIVABLES -> "Menampilkan ${FormatUtils.formatNumber(filteredReceivables.size)} faktur piutang • Ketuk untuk bayar cicilan"
            }
            Column {
                FluentStickySearchHeader(
                    searchValue = uiState.salesSearch,
                    onSearchChange = onSearchChange,
                    searchPlaceholder = placeholder,
                    activeFilterCount = uiState.activeSalesFilterCount,
                    onOpenFilterDrawer = onOpenFilterDrawer,
                    isSelectionMode = uiState.isSalesSelectionMode,
                    selectedCount = uiState.selectedSalesIds.size,
                    allVisibleSelected = allVisibleSelected,
                    onToggleSelectAll = { onSelectAllVisible(visibleSelectableIds) },
                    onClearSelection = onClearSelection,
                    onViewSelected = onViewSelected,
                    countSubtitle = countText,
                    filterButtonTestTag = "sales_filter_drawer_button",
                    selectionHeaderTestTag = "sales_selection_header"
                )
                AnimatedVisibility(visible = uiState.isSalesRefreshing || uiState.isSalesExhaustingSearch) {
                    val statusMsg = if (uiState.isSalesExhaustingSearch) {
                        "Memindai halaman berikutnya (${FormatUtils.formatNumber(sales.size)}/${FormatUtils.formatNumber(totalKnown)}) untuk pencarian menyeluruh..."
                    } else {
                        "Menyegarkan penjualan ($periodLabel)..."
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = statusMsg,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (isSyncing) {
            item(key = "sales_shimmer") {
                Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                    FluentListShimmer(count = 4)
                }
            }
        } else {
            when (uiState.salesTab) {
                SalesTab.HISTORY -> {
                    selectableGroupedItems(
                        allItems = sales,
                        filteredItems = filteredSales,
                        selectedIds = uiState.selectedSalesIds,
                        idSelector = { it.id },
                        keyPrefix = "sale_",
                        emptyMessage = "Tidak ada transaksi penjualan ditemukan."
                    ) { sale, isSelected ->
                        SaleTransactionCard(
                            sale = sale,
                            selected = isSelected,
                            selectionMode = uiState.isSalesSelectionMode,
                            showReceivableFocus = false,
                            onToggleSelection = { onToggleSelection(sale.id) },
                            onClick = {
                                if (uiState.isSalesSelectionMode) onToggleSelection(sale.id)
                                else onSaleClick(sale)
                            },
                            onLongClick = { onToggleSelection(sale.id) },
                            modifier = Modifier
                                .padding(horizontal = 14.dp)
                                .animateItem()
                        )
                    }
                    if (uiState.isSalesLoadingMore || uiState.isSalesExhaustingSearch) {
                        item(key = "sales_loading_more") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.padding(horizontal = 5.dp))
                                Text(
                                    text = if (uiState.isSalesExhaustingSearch) {
                                        "Memindai transaksi berikutnya..."
                                    } else {
                                        "Memuat transaksi berikutnya..."
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else if (uiState.salesSearchAutoCapReached && uiState.salesHasMore) {
                        item(key = "sales_continue_scan_btn") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                FluentSecondaryButton(
                                    text = "Lanjutkan Pindai Halaman Berikutnya",
                                    onClick = onContinueSearchScan,
                                    modifier = Modifier.testTag("sales_continue_scan_button")
                                )
                            }
                        }
                    } else if (uiState.salesHasMore && sales.isNotEmpty()) {
                        item(key = "sales_load_more_btn") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                FluentSecondaryButton(
                                    text = "Muat Halaman Berikutnya",
                                    onClick = onLoadMoreSales,
                                    modifier = Modifier.testTag("sales_load_more_button")
                                )
                            }
                        }
                    } else if (sales.isNotEmpty()) {
                        item(key = "sales_end_footer") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Semua ${FormatUtils.formatNumber(sales.size)} transaksi penjualan ($periodLabel) telah dimuat",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                SalesTab.RETURNS -> {
                    selectableGroupedItems(
                        allItems = saleReturns,
                        filteredItems = filteredReturns,
                        selectedIds = uiState.selectedSalesIds,
                        idSelector = { it.id },
                        keyPrefix = "sret_",
                        emptyMessage = "Belum ada catatan retur penjualan."
                    ) { ret, isSelected ->
                        ReturnDocumentCard(
                            ret = ret,
                            selected = isSelected,
                            selectionMode = uiState.isSalesSelectionMode,
                            onToggleSelection = { onToggleSelection(ret.id) },
                            onClick = {
                                if (uiState.isSalesSelectionMode) onToggleSelection(ret.id)
                                else onReturnClick(ret)
                            },
                            onLongClick = { onToggleSelection(ret.id) },
                            modifier = Modifier
                                .padding(horizontal = 14.dp)
                                .animateItem()
                        )
                    }
                }

                SalesTab.RECEIVABLES -> {
                    selectableGroupedItems(
                        allItems = allReceivables,
                        filteredItems = filteredReceivables,
                        selectedIds = uiState.selectedSalesIds,
                        idSelector = { it.id },
                        keyPrefix = "rec_",
                        emptyMessage = "Tidak ada piutang pelanggan pada filter ini."
                    ) { sale, isSelected ->
                        SaleTransactionCard(
                            sale = sale,
                            selected = isSelected,
                            selectionMode = uiState.isSalesSelectionMode,
                            showReceivableFocus = true,
                            receivableMeta = uiState.receivableMetaById[sale.id],
                            onToggleSelection = { onToggleSelection(sale.id) },
                            onClick = {
                                if (uiState.isSalesSelectionMode) onToggleSelection(sale.id)
                                else onSaleClick(sale)
                            },
                            onLongClick = { onToggleSelection(sale.id) },
                            modifier = Modifier
                                .padding(horizontal = 14.dp)
                                .animateItem()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SaleTransactionCard(
    sale: SaleEntity,
    selected: Boolean,
    selectionMode: Boolean,
    showReceivableFocus: Boolean,
    receivableMeta: ReceivableCreditMeta? = null,
    onToggleSelection: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val isOverdue = sale.remainingBalance > 0L && (
        receivableMeta?.isOverdue == true ||
            (sale.dueDateIso.isNotBlank() && sale.dueDateIso < FilterDateUtils.REFERENCE_TODAY_ISO)
        )
    val statusLabel = if (isOverdue) "Jatuh Tempo" else sale.status
    val (badgeText, badgeBg) = when (statusLabel) {
        "Lunas" -> colors.emeraldText to colors.emeraldBg
        "Jatuh Tempo", "Batal" -> colors.roseText to colors.roseBg
        else -> colors.amberText to colors.amberBg
    }
    val displayAmount = if (showReceivableFocus && sale.remainingBalance > 0L) sale.remainingBalance else sale.total
    val amountColor = when {
        showReceivableFocus && isOverdue -> colors.roseText
        showReceivableFocus && sale.remainingBalance > 0L -> colors.amberText
        else -> colors.accentBlue
    }

    FluentCard(
        borderColor = fluentSelectableCardBorder(selected),
        backgroundColor = fluentSelectableCardBackground(selected),
        contentPadding = PaddingValues(start = 6.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FluentSelectableAvatar(
                iconRes = FluentIcons.ReceiptRegular,
                iconTint = if (showReceivableFocus) colors.amberText else colors.accentBlue,
                iconBg = if (showReceivableFocus) colors.amberBg else colors.navPillActiveBg.copy(alpha = 0.72f),
                isSelected = selected,
                isSelectionMode = selectionMode,
                contentDesc = "Pilih ${sale.id}",
                onToggleSelect = onToggleSelection
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = sale.customer,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    StatusBadge(text = statusLabel, textColor = badgeText, backgroundColor = badgeBg)
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val subtitle = buildString {
                        append(sale.id)
                        append(" • ")
                        append(FilterDateUtils.formatShortDate(sale.dateIso))
                        append(" • ")
                        append(sale.method)
                        if (showReceivableFocus && sale.dueDateIso.isNotBlank()) {
                            append(" • JT ")
                            append(FilterDateUtils.formatShortDate(sale.dueDateIso))
                        } else if (sale.cashier.isNotBlank()) {
                            append(" • ")
                            append(sale.cashier.substringBefore(" "))
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Text(
                        text = FormatUtils.formatRupiah(displayAmount),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = amountColor
                    )
                }
                if (showReceivableFocus && receivableMeta != null && (receivableMeta.jmlCicilan > 0 || receivableMeta.nextDueDate.isNotBlank() || receivableMeta.nextInstallmentAmount > 0L)) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (receivableMeta.jmlCicilan > 0) {
                            StatusBadge(
                                text = "${receivableMeta.cicilanTerbayar}/${receivableMeta.jmlCicilan} cicilan",
                                textColor = if (receivableMeta.cicilanTerbayar >= receivableMeta.jmlCicilan) colors.emeraldText else colors.accentBlue,
                                backgroundColor = if (receivableMeta.cicilanTerbayar >= receivableMeta.jmlCicilan) colors.emeraldBg else colors.navPillActiveBg.copy(alpha = 0.72f)
                            )
                        }
                        val nextInfo = buildString {
                            if (receivableMeta.nextSetoranKe > 0) append("#${receivableMeta.nextSetoranKe} ")
                            if (receivableMeta.nextDueDate.isNotBlank()) {
                                append("JT ")
                                append(FilterDateUtils.formatShortDate(receivableMeta.nextDueDate))
                            }
                            if (receivableMeta.nextInstallmentAmount > 0L) {
                                if (isNotEmpty()) append(" • ")
                                append(FormatUtils.formatRupiah(receivableMeta.nextInstallmentAmount))
                            }
                        }.trim()
                        if (nextInfo.isNotBlank() && sale.remainingBalance > 0L) {
                            Text(
                                text = nextInfo,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = if (isOverdue) colors.roseText else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else if (!showReceivableFocus && sale.remainingBalance > 0L) {
                    Spacer(modifier = Modifier.height(4.dp))
                    StatusBadge(
                        text = "Sisa Piutang ${FormatUtils.formatRupiah(sale.remainingBalance)}",
                        textColor = colors.roseText,
                        backgroundColor = colors.roseBg
                    )
                }
            }
        }
    }
}

@Composable
fun ReturnDocumentCard(
    ret: TransactionReturnEntity,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onToggleSelection: (() -> Unit)? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    FluentCard(
        borderColor = fluentSelectableCardBorder(selected),
        backgroundColor = fluentSelectableCardBackground(selected),
        contentPadding = PaddingValues(start = 6.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FluentSelectableAvatar(
                iconRes = FluentIcons.ArrowReset,
                iconTint = colors.purpleText,
                iconBg = colors.purpleBg,
                isSelected = selected,
                isSelectionMode = selectionMode,
                contentDesc = "Pilih ${ret.id}",
                onToggleSelect = { onToggleSelection?.invoke() ?: onLongClick?.invoke() }
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ret.partyName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    StatusBadge(text = ret.status, textColor = colors.purpleText, backgroundColor = colors.purpleBg)
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${ret.id} • Ref ${ret.refNumber} • ${ret.itemsList.size} item",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Text(
                        text = FormatUtils.formatRupiah(ret.total),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.roseText
                    )
                }
            }
        }
    }
}
