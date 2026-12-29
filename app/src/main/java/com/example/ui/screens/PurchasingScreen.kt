package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DraftBannerSummary
import com.example.data.PurchaseOrderEntity
import com.example.data.TransactionReturnEntity
import com.example.data.api.ConsignmentRow
import com.example.data.api.ConsignmentSettleRequest
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.MainUiState
import com.example.ui.PurchasingTab
import com.example.ui.TxSortOption
import com.example.ui.components.DraftResumeBanner
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentListShimmer
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSelectableAvatar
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

enum class PurchaseDocFilter(val label: String) {
    ALL("Semua"),
    ORDER("Order"),
    PURCHASE("Pembelian")
}

internal fun isAiDirectPurchaseDoc(po: PurchaseOrderEntity): Boolean =
    po.poNumber.startsWith("BL-AI", ignoreCase = true) ||
        po.notes.contains("[AI]", ignoreCase = true)

internal fun matchesPurchaseDocFilter(po: PurchaseOrderEntity, filter: PurchaseDocFilter): Boolean = when (filter) {
    PurchaseDocFilter.ALL -> true
    PurchaseDocFilter.ORDER -> po.status != "Diterima"
    PurchaseDocFilter.PURCHASE -> po.status == "Diterima"
}

internal fun purchaseDocBadgeLabel(po: PurchaseOrderEntity): String = when {
    po.status != "Diterima" -> "Order • ${po.status}"
    po.poNumber.startsWith("PO", ignoreCase = true) -> "Order → Pembelian"
    isAiDirectPurchaseDoc(po) -> "Pembelian • AI"
    else -> "Pembelian"
}

/**
 * Menyelaraskan chip filter dokumen (Semua / Order / Pembelian) dengan filter status PO dari kartu KPI.
 */
internal fun resolveDocFilterForPoStatus(poStatusFilter: String): PurchaseDocFilter = when (poStatusFilter) {
    "Menunggu", "Dikirim" -> PurchaseDocFilter.ORDER
    "Diterima" -> PurchaseDocFilter.PURCHASE
    else -> PurchaseDocFilter.ALL
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PurchasingScreen(
    uiState: MainUiState,
    purchaseOrders: List<PurchaseOrderEntity>,
    purchaseReturns: List<TransactionReturnEntity>,
    onSelectTab: (PurchasingTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenFilterDrawer: () -> Unit,
    onQuickFilterPoStatus: (String) -> Unit,
    onResetFilters: () -> Unit,
    onPoClick: (PurchaseOrderEntity) -> Unit,
    onReturnClick: (TransactionReturnEntity) -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectAllVisible: (List<String>) -> Unit,
    onClearSelection: () -> Unit,
    onLoadMorePurchases: () -> Unit = {},
    onContinueSearchScan: () -> Unit = {},
    onOpenAiReceipt: () -> Unit = {},
    goodsReceiptDraftSummary: DraftBannerSummary? = null,
    onResumeGoodsReceiptDraft: () -> Unit = {},
    onDiscardGoodsReceiptDraft: () -> Unit = {},
    consignments: List<ConsignmentRow> = emptyList(),
    isConsignmentsLoading: Boolean = false,
    consignmentError: String? = null,
    isConsignmentSubmitting: Boolean = false,
    onLoadConsignments: (supplier: String?) -> Unit = {},
    onSettleConsignment: (ConsignmentSettleRequest, () -> Unit) -> Unit = { _, done -> done() },
    catalogItems: List<com.example.data.MasterItemEntity> = emptyList(),
    suppliers: List<com.example.data.SupplierEntity> = emptyList(),
    consignmentSettlements: List<com.example.data.api.ConsignmentSettlementHistoryRow> = emptyList(),
    isConsignmentSettlementsLoading: Boolean = false,
    onLoadConsignmentSettlements: (supplier: String?) -> Unit = {},
    onReceiveConsignment: ((com.example.data.api.ConsignmentReceiveRequest, () -> Unit) -> Unit)? = null,
    onReturnConsignment: ((com.example.data.api.ConsignmentReturnRequest, () -> Unit) -> Unit)? = null,
    onOpenConsignmentPdf: ((supplierCode: String?) -> Unit)? = null,
    isSyncing: Boolean = false
) {
    var consignmentSearch by remember { mutableStateOf("") }
    var consignmentFilter by remember { mutableStateOf(ConsignmentFilterState()) }
    var showConsignmentFilterSheet by remember { mutableStateOf(false) }
    var selectedConsignmentKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var settleTarget by remember { mutableStateOf<ConsignmentSettleTarget?>(null) }
    var showConsignmentReceiveSheet by remember { mutableStateOf(false) }
    var showConsignmentReturnSheet by remember { mutableStateOf(false) }
    var showConsignmentHistorySheet by remember { mutableStateOf(false) }
    var hasAutoLoadedConsignments by remember { mutableStateOf(false) }
    var docFilter by remember { mutableStateOf(PurchaseDocFilter.ALL) }

    val isConsignmentTab = uiState.purchasingTab == PurchasingTab.CONSIGNMENT

    BackHandler(enabled = uiState.isPoSelectionMode || (isConsignmentTab && selectedConsignmentKeys.isNotEmpty())) {
        if (isConsignmentTab && selectedConsignmentKeys.isNotEmpty()) {
            selectedConsignmentKeys = emptySet()
        } else {
            onClearSelection()
        }
    }

    LaunchedEffect(uiState.poStatusFilter) {
        docFilter = resolveDocFilterForPoStatus(uiState.poStatusFilter)
    }

    LaunchedEffect(uiState.purchasingTab) {
        if (uiState.purchasingTab == PurchasingTab.CONSIGNMENT && !hasAutoLoadedConsignments && consignments.isEmpty() && !isConsignmentsLoading) {
            hasAutoLoadedConsignments = true
            onLoadConsignments(null)
        }
    }

    val colors = FluentTheme.colors
    val q = uiState.poSearch.trim().lowercase()

    val periodLabel = remember(uiState.poPeriodFilter, uiState.poCustomFromIso, uiState.poCustomToIso) {
        FilterDateUtils.periodDisplayLabel(
            uiState.poPeriodFilter,
            uiState.poCustomFromIso,
            uiState.poCustomToIso
        )
    }

    // Filter Tab 1: Pembelian & PO (PO Menunggu tetap tampil lintas periode)
    val filteredPos = remember(
        purchaseOrders, q, docFilter, uiState.poPeriodFilter, uiState.poCustomFromIso, uiState.poCustomToIso,
        uiState.poSupplierFilter, uiState.poStatusFilter, uiState.poPaymentMethodFilter, uiState.poSortOption
    ) {
        val base = purchaseOrders.filter { p ->
            matchesPurchaseDocFilter(p, docFilter) &&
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
        when (uiState.poSortOption) {
            TxSortOption.NEWEST -> base.sortedByDescending { it.dateIso }
            TxSortOption.TOTAL_DESC -> base.sortedByDescending { it.total }
            TxSortOption.TOTAL_ASC -> base.sortedBy { it.total }
        }
    }

    // Filter Tab 2: Hutang & Cicilan
    val filteredPayables = remember(
        purchaseOrders, q, uiState.poSupplierFilter, uiState.poPayableStatusFilter, uiState.poSortOption
    ) {
        val base = purchaseOrders.filter { p ->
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
        when (uiState.poSortOption) {
            TxSortOption.NEWEST -> base.sortedByDescending { it.dateIso }
            TxSortOption.TOTAL_DESC -> base.sortedByDescending { it.remainingDebt }
            TxSortOption.TOTAL_ASC -> base.sortedBy { it.remainingDebt }
        }
    }

    // Filter Tab 3: Retur Beli
    val filteredReturns = remember(
        purchaseReturns, q, uiState.poPeriodFilter, uiState.poCustomFromIso, uiState.poCustomToIso, uiState.poSupplierFilter
    ) {
        purchaseReturns.filter { r ->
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

    // 4 Kartu KPI Pembelian: GRN/Total ikut periode aktif, PO Menunggu & Hutang lintas periode
    val serverMeta = uiState.purchasingMeta
    val totalPurchaseDocs = if (serverMeta.isFromServer) serverMeta.total else purchaseOrders.size
    val kpiCards = remember(purchaseOrders, serverMeta, periodLabel, uiState.purchasingTab, uiState.poStatusFilter, colors) {
        val waitingPos = purchaseOrders.filter { it.status != "Diterima" }
        val receivedPos = purchaseOrders.filter { it.status == "Diterima" }
        val openDebtCount = maxOf(receivedPos.count { it.remainingDebt > 0L }, purchaseOrders.count { it.remainingDebt > 0L })

        val poCount = if (serverMeta.isFromServer) serverMeta.poCount else waitingPos.size
        val poTotal = if (serverMeta.isFromServer) serverMeta.poTotal else waitingPos.sumOf { it.total }
        val receivedCount = if (serverMeta.isFromServer) serverMeta.receivedCount else receivedPos.size
        val receivedTotal = if (serverMeta.isFromServer) serverMeta.receivedTotal else receivedPos.sumOf { it.total }
        val totalDocs = if (serverMeta.isFromServer) serverMeta.total else purchaseOrders.size
        val totalBeli = if (serverMeta.isFromServer) serverMeta.totalBeli else purchaseOrders.sumOf { it.total }
        val totalHutang = if (serverMeta.isFromServer) serverMeta.totalHutang else receivedPos.sumOf { it.remainingDebt }

        listOf(
            TxKpiCardSpec(
                title = "PO Menunggu",
                value = "${FormatUtils.formatNumber(poCount)} PO",
                subtitle = "${FormatUtils.formatRupiahCompact(poTotal)} • Lintas periode",
                iconRes = FluentIcons.CartRegular,
                iconTint = colors.amberText,
                iconBg = colors.amberBg,
                subtitleDotColor = colors.amberText,
                isActive = uiState.purchasingTab == PurchasingTab.RECEIPTS_PO && uiState.poStatusFilter == "Menunggu",
                testTag = "kpi_po_waiting",
                onClick = { onQuickFilterPoStatus("Menunggu") }
            ),
            TxKpiCardSpec(
                title = "Sudah Diterima",
                value = "${FormatUtils.formatNumber(receivedCount)} GRN",
                subtitle = "${FormatUtils.formatRupiahCompact(receivedTotal)} • $periodLabel",
                iconRes = FluentIcons.CheckmarkCircleFilled,
                iconTint = colors.emeraldText,
                iconBg = colors.emeraldBg,
                subtitleDotColor = colors.emeraldText,
                isActive = uiState.purchasingTab == PurchasingTab.RECEIPTS_PO && uiState.poStatusFilter == "Diterima",
                testTag = "kpi_po_received",
                onClick = { onQuickFilterPoStatus("Diterima") }
            ),
            TxKpiCardSpec(
                title = "Total Pembelian",
                value = FormatUtils.formatRupiahCompact(totalBeli),
                subtitle = "${FormatUtils.formatNumber(totalDocs)} trx ($periodLabel)",
                iconRes = FluentIcons.DataTrending,
                iconTint = colors.accentBlue,
                iconBg = colors.navPillActiveBg.copy(alpha = 0.72f),
                subtitleDotColor = colors.accentBlue,
                isActive = false,
                testTag = "kpi_po_total",
                onClick = onResetFilters
            ),
            TxKpiCardSpec(
                title = "Total Hutang",
                value = FormatUtils.formatRupiahCompact(totalHutang),
                subtitle = if (totalHutang <= 0L) "Lunas semua" else "${FormatUtils.formatNumber(openDebtCount.coerceAtLeast(1))} belum lunas",
                iconRes = FluentIcons.ErrorCircleFilled,
                iconTint = if (totalHutang > 0L) colors.roseText else colors.emeraldText,
                iconBg = if (totalHutang > 0L) colors.roseBg else colors.emeraldBg,
                subtitleDotColor = if (totalHutang > 0L) colors.roseText else colors.emeraldText,
                isActive = uiState.purchasingTab == PurchasingTab.PAYABLES,
                testTag = "kpi_po_debt",
                onClick = { onSelectTab(PurchasingTab.PAYABLES) }
            )
        )
    }

    val consignmentQ = consignmentSearch.trim().lowercase()
    val consignmentSupplierOptions = remember(consignments) {
        listOf("Semua") + consignments
            .map { it.namaPemasok.ifBlank { it.kodePemasok } }
            .filter { it.isNotBlank() && it != "-" }
            .distinct()
            .sorted()
    }
    val filteredConsignments = remember(consignments, consignmentQ, consignmentFilter) {
        val base = consignments.filter { r ->
            val supName = r.namaPemasok.ifBlank { r.kodePemasok }
            val supOk = consignmentFilter.supplier == "Semua" || supName.equals(consignmentFilter.supplier, ignoreCase = true)
            val stockOk = when (consignmentFilter.stockFilter) {
                ConsignmentStockFilter.ALL -> true
                ConsignmentStockFilter.IN_STOCK -> r.stok > 0.0
                ConsignmentStockFilter.OUT_OF_STOCK -> r.stok <= 0.0
            }
            val queryOk = consignmentQ.isEmpty() ||
                r.kodeBarang.lowercase().contains(consignmentQ) ||
                r.namaBarang.lowercase().contains(consignmentQ) ||
                r.kodePemasok.lowercase().contains(consignmentQ) ||
                r.namaPemasok.lowercase().contains(consignmentQ)
            supOk && stockOk && queryOk
        }
        when (consignmentFilter.sort) {
            ConsignmentSortOption.VALUE_DESC -> base.sortedWith(compareByDescending<ConsignmentRow> { it.nilaiStok }.thenBy { it.namaBarang.lowercase() })
            ConsignmentSortOption.STOCK_DESC -> base.sortedWith(compareByDescending<ConsignmentRow> { it.stok }.thenBy { it.namaBarang.lowercase() })
            ConsignmentSortOption.NAME_ASC -> base.sortedBy { it.namaBarang.lowercase() }
            ConsignmentSortOption.SUPPLIER_ASC -> base.sortedWith(compareBy<ConsignmentRow> { it.namaPemasok.lowercase() }.thenBy { it.namaBarang.lowercase() })
        }
    }
    val selectedConsignmentRows = remember(filteredConsignments, selectedConsignmentKeys) {
        if (selectedConsignmentKeys.isEmpty()) emptyList()
        else filteredConsignments.filter { consignmentRowKey(it) in selectedConsignmentKeys }
    }

    // 4 Kartu KPI khusus Konsinyasi (dihitung dari seluruh data konsinyasi, bukan hasil filter)
    val consignmentKpiCards = remember(consignments, consignmentFilter, colors) {
        val totalValue = consignments.sumOf { it.nilaiStok.coerceAtLeast(0L) }
        val totalHak = consignments.sumOf { it.hakPemasok.coerceAtLeast(0L) }
        val totalSisaHak = consignments.sumOf { it.sisaHak }.coerceAtLeast(0L)
        val inStockRows = consignments.filter { it.stok > 0.0 }
        val inStockValue = inStockRows.sumOf { it.nilaiStok.coerceAtLeast(0L) }
        val outOfStockCount = consignments.count { it.stok <= 0.0 }
        val distinctSuppliers = consignments
            .map { it.namaPemasok.ifBlank { it.kodePemasok } }
            .filter { it.isNotBlank() && it != "-" }
            .distinct()
            .size

        listOf(
            TxKpiCardSpec(
                title = "Nilai Titipan",
                value = FormatUtils.formatRupiahCompact(totalValue),
                subtitle = if (totalHak > 0L) {
                    "Sisa hak ${FormatUtils.formatRupiahCompact(totalSisaHak)}"
                } else {
                    "${FormatUtils.formatNumber(consignments.size)} SKU • Titipan aktif"
                },
                iconRes = FluentIcons.BoxRegular,
                iconTint = colors.accentBlue,
                iconBg = colors.navPillActiveBg.copy(alpha = 0.72f),
                subtitleDotColor = colors.accentBlue,
                isActive = consignmentFilter.stockFilter == ConsignmentStockFilter.ALL,
                testTag = "kpi_consign_value",
                onClick = {
                    consignmentFilter = consignmentFilter.copy(stockFilter = ConsignmentStockFilter.ALL)
                }
            ),
            TxKpiCardSpec(
                title = "Ada Stok",
                value = "${FormatUtils.formatNumber(inStockRows.size)} SKU",
                subtitle = "${FormatUtils.formatRupiahCompact(inStockValue)} tersedia",
                iconRes = FluentIcons.CheckmarkCircleFilled,
                iconTint = colors.emeraldText,
                iconBg = colors.emeraldBg,
                subtitleDotColor = colors.emeraldText,
                isActive = consignmentFilter.stockFilter == ConsignmentStockFilter.IN_STOCK,
                testTag = "kpi_consign_in_stock",
                onClick = {
                    val next = if (consignmentFilter.stockFilter == ConsignmentStockFilter.IN_STOCK) {
                        ConsignmentStockFilter.ALL
                    } else {
                        ConsignmentStockFilter.IN_STOCK
                    }
                    consignmentFilter = consignmentFilter.copy(stockFilter = next)
                }
            ),
            TxKpiCardSpec(
                title = "Habis",
                value = "${FormatUtils.formatNumber(outOfStockCount)} SKU",
                subtitle = if (outOfStockCount == 0) "Stok aman semua" else "Perlu tarik / restok",
                iconRes = FluentIcons.ErrorCircleFilled,
                iconTint = if (outOfStockCount > 0) colors.roseText else colors.emeraldText,
                iconBg = if (outOfStockCount > 0) colors.roseBg else colors.emeraldBg,
                subtitleDotColor = if (outOfStockCount > 0) colors.roseText else colors.emeraldText,
                isActive = consignmentFilter.stockFilter == ConsignmentStockFilter.OUT_OF_STOCK,
                testTag = "kpi_consign_out_of_stock",
                onClick = {
                    val next = if (consignmentFilter.stockFilter == ConsignmentStockFilter.OUT_OF_STOCK) {
                        ConsignmentStockFilter.ALL
                    } else {
                        ConsignmentStockFilter.OUT_OF_STOCK
                    }
                    consignmentFilter = consignmentFilter.copy(stockFilter = next)
                }
            ),
            TxKpiCardSpec(
                title = "Pemasok",
                value = FormatUtils.formatNumber(distinctSuppliers),
                subtitle = "${FormatUtils.formatNumber(consignments.size)} total SKU • Ketuk filter",
                iconRes = FluentIcons.People,
                iconTint = colors.purpleText,
                iconBg = colors.purpleBg,
                subtitleDotColor = colors.purpleText,
                isActive = consignmentFilter.supplier != "Semua",
                testTag = "kpi_consign_supplier",
                onClick = { showConsignmentFilterSheet = true }
            )
        )
    }

    val openDebtBadge = remember(purchaseOrders) { purchaseOrders.count { it.remainingDebt > 0L } }
    val subTabs = remember(totalPurchaseDocs, openDebtBadge, purchaseReturns.size, consignments.size) {
        listOf(
            TxSubTabSpec(PurchasingTab.RECEIPTS_PO, "Beli", totalPurchaseDocs),
            TxSubTabSpec(PurchasingTab.PAYABLES, "Hutang", openDebtBadge),
            TxSubTabSpec(PurchasingTab.RETURNS, "Retur", purchaseReturns.size),
            TxSubTabSpec(PurchasingTab.CONSIGNMENT, "Konsinyasi", consignments.size)
        )
    }

    val allPayables = remember(purchaseOrders) { purchaseOrders.filter { it.isPayable } }
    val visibleSelectableIds = when (uiState.purchasingTab) {
        PurchasingTab.RECEIPTS_PO -> filteredPos.map { it.poNumber }
        PurchasingTab.PAYABLES -> filteredPayables.map { it.poNumber }
        PurchasingTab.RETURNS -> filteredReturns.map { it.id }
        PurchasingTab.CONSIGNMENT -> emptyList()
    }
    val allVisibleSelected = visibleSelectableIds.isNotEmpty() && visibleSelectableIds.all { it in uiState.selectedPoIds }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val onViewSelected: () -> Unit = {
        coroutineScope.launch {
            val target = 2.coerceAtMost((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
            listState.animateScrollToItem(index = target, scrollOffset = 0)
        }
    }

    // Infinite scroll otomatis saat mendekati akhir daftar Pembelian & PO
    LaunchedEffect(listState, uiState.purchasingTab, uiState.poHasMore, uiState.isPoLoadingMore, uiState.isPoExhaustingSearch, filteredPos.size) {
        if (uiState.purchasingTab != PurchasingTab.RECEIPTS_PO || !uiState.poHasMore || uiState.isPoLoadingMore || uiState.isPoExhaustingSearch) return@LaunchedEffect
        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            val total = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= (total - 6).coerceAtLeast(0)
        }
            .distinctUntilChanged()
            .collect { nearEnd ->
                if (nearEnd && uiState.poHasMore && !uiState.isPoLoadingMore && !uiState.isPoExhaustingSearch) {
                    onLoadMorePurchases()
                }
            }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        // Fluent 2 Pivot / Segmented Control (ikut scroll hilang bersama KPI)
        item(key = "po_tabs") {
            Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                TransactionSubTabBar(
                    tabs = subTabs,
                    selected = uiState.purchasingTab,
                    onSelect = onSelectTab,
                    tagPrefix = "purchasing"
                )
            }
        }

        // Banner draf penerimaan barang (GRN) hanya tampil pada tab transaksi pembelian terkait
        if (goodsReceiptDraftSummary != null && !isConsignmentTab) {
            item(key = "grn_draft_resume_banner") {
                Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                    DraftResumeBanner(
                        summary = goodsReceiptDraftSummary,
                        onResume = onResumeGoodsReceiptDraft,
                        onDiscard = onDiscardGoodsReceiptDraft,
                        tagPrefix = "grn_draft_banner"
                    )
                }
            }
        }

        // KPI Strip sesuai tab aktif (ikut scroll hilang ke atas saat daftar digulir)
        item(key = "po_kpi_actions") {
            Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                HorizontalKpiStrip(
                    cards = if (isConsignmentTab) consignmentKpiCards else kpiCards
                )
            }
        }

        // Sticky Search + Filter segaris + Chip filter aktif / bilah pilih batch
        stickyHeader(key = "po_sticky_search") {
            val placeholder = when (uiState.purchasingTab) {
                PurchasingTab.RECEIPTS_PO -> "Cari no. PO, pemasok, gudang..."
                PurchasingTab.PAYABLES -> "Cari no. faktur / pemasok hutang..."
                PurchasingTab.RETURNS -> "Cari no. retur / PO asal..."
                PurchasingTab.CONSIGNMENT -> "Cari SKU, barang, atau pemasok..."
            }
            val totalKnownPo = maxOf(totalPurchaseDocs, purchaseOrders.size, uiState.poTotalCount)
            val countText = when (uiState.purchasingTab) {
                PurchasingTab.RECEIPTS_PO -> "${FormatUtils.formatNumber(filteredPos.size)}/${FormatUtils.formatNumber(totalKnownPo)} transaksi ($periodLabel)"
                PurchasingTab.PAYABLES -> "${FormatUtils.formatNumber(filteredPayables.size)} hutang • Ketuk untuk pelunasan"
                PurchasingTab.RETURNS -> "${FormatUtils.formatNumber(filteredReturns.size)} retur pembelian ($periodLabel)"
                PurchasingTab.CONSIGNMENT -> {
                    if (selectedConsignmentRows.isNotEmpty()) null
                    else "${FormatUtils.formatNumber(filteredConsignments.size)}/${FormatUtils.formatNumber(consignments.size)} barang titipan"
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                FluentStickySearchHeader(
                    searchValue = if (isConsignmentTab) consignmentSearch else uiState.poSearch,
                    onSearchChange = if (isConsignmentTab) {
                        { consignmentSearch = it }
                    } else {
                        onSearchChange
                    },
                    searchPlaceholder = placeholder,
                    activeFilterCount = if (isConsignmentTab) consignmentFilter.activeCount else uiState.activePoFilterCount,
                    onOpenFilterDrawer = if (isConsignmentTab) {
                        { showConsignmentFilterSheet = true }
                    } else {
                        onOpenFilterDrawer
                    },
                    isSelectionMode = !isConsignmentTab && uiState.isPoSelectionMode,
                    selectedCount = uiState.selectedPoIds.size,
                    allVisibleSelected = allVisibleSelected,
                    onToggleSelectAll = { onSelectAllVisible(visibleSelectableIds) },
                    onClearSelection = onClearSelection,
                    onViewSelected = onViewSelected,
                    countSubtitle = countText,
                    searchTestTag = if (isConsignmentTab) "consignment_search_input" else "po_search_input",
                    filterButtonTestTag = if (isConsignmentTab) "consignment_filter_button" else "po_filter_drawer_button",
                    selectionHeaderTestTag = "po_selection_header",
                    trailingAction = null
                )
                if (uiState.purchasingTab == PurchasingTab.RECEIPTS_PO && !uiState.isPoSelectionMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 2.dp)
                            .testTag("po_doc_filter_row"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PurchaseDocFilter.entries.forEach { option ->
                            val active = docFilter == option
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (active) colors.navPillActiveBg else colors.inputBackground,
                                border = BorderStroke(
                                    0.75.dp,
                                    if (active) colors.accentBlue else colors.cardBorder
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        docFilter = option
                                        when (option) {
                                            PurchaseDocFilter.ALL -> if (uiState.poStatusFilter != "Semua") onQuickFilterPoStatus("Semua")
                                            PurchaseDocFilter.ORDER -> if (uiState.poStatusFilter != "Menunggu" && uiState.poStatusFilter != "Dikirim") {
                                                onQuickFilterPoStatus("Menunggu")
                                            }
                                            PurchaseDocFilter.PURCHASE -> if (uiState.poStatusFilter != "Diterima") {
                                                onQuickFilterPoStatus("Diterima")
                                            }
                                        }
                                    }
                                    .testTag("po_doc_filter_${option.name.lowercase()}")
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (active) colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
                if (isConsignmentTab && (onReceiveConsignment != null || onReturnConsignment != null || onOpenConsignmentPdf != null)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .testTag("consignment_quick_actions_row"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onReceiveConsignment != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = colors.navPillActiveBg,
                                border = BorderStroke(0.75.dp, colors.accentBlue.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showConsignmentReceiveSheet = true }
                                    .testTag("consignment_open_receive_btn")
                            ) {
                                Text(
                                    text = "+ Terima",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.accentBlue,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        if (onReturnConsignment != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = colors.inputBackground,
                                border = BorderStroke(0.75.dp, colors.cardBorder),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showConsignmentReturnSheet = true }
                                    .testTag("consignment_open_return_btn")
                            ) {
                                Text(
                                    text = "Retur Sisa",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.inputBackground,
                            border = BorderStroke(0.75.dp, colors.cardBorder),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onLoadConsignmentSettlements(consignmentFilter.supplier.takeIf { it != "Semua" })
                                    showConsignmentHistorySheet = true
                                }
                                .testTag("consignment_open_history_btn")
                        ) {
                            Text(
                                text = "Riwayat",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        if (onOpenConsignmentPdf != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = colors.inputBackground,
                                border = BorderStroke(0.75.dp, colors.cardBorder),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val supCode = consignments.firstOrNull {
                                            it.namaPemasok.equals(consignmentFilter.supplier, ignoreCase = true)
                                        }?.kodePemasok
                                        onOpenConsignmentPdf(supCode)
                                    }
                                    .testTag("consignment_open_pdf_btn")
                            ) {
                                Text(
                                    text = "PDF",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
                if (isConsignmentTab && consignmentFilter.activeCount > 0) {
                    ConsignmentActiveFilterChips(
                        filter = consignmentFilter,
                        onChange = { next ->
                            if (next.supplier != consignmentFilter.supplier) {
                                selectedConsignmentKeys = emptySet()
                            }
                            consignmentFilter = next
                        },
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }
                if (isConsignmentTab && selectedConsignmentRows.isNotEmpty()) {
                    val selectedSuppliers = selectedConsignmentRows.map { it.kodePemasok.ifBlank { it.namaPemasok } }.distinct()
                    val mixedSuppliers = selectedSuppliers.size > 1
                    val totalSelectedValue = selectedConsignmentRows.sumOf { it.nilaiStok.coerceAtLeast(0L) }
                    ConsignmentSelectionBar(
                        selectedCount = selectedConsignmentRows.size,
                        totalValue = totalSelectedValue,
                        mixedSuppliers = mixedSuppliers,
                        onClear = { selectedConsignmentKeys = emptySet() },
                        onSettle = {
                            val first = selectedConsignmentRows.firstOrNull()
                            if (first != null && !mixedSuppliers) {
                                val supName = first.namaPemasok.ifBlank { first.kodePemasok.ifBlank { "Pemasok" } }
                                settleTarget = ConsignmentSettleTarget(
                                    supplierCode = first.kodePemasok.ifBlank { supName },
                                    supplierName = supName,
                                    items = selectedConsignmentRows
                                )
                            }
                        },
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
                if (isConsignmentTab && (consignmentFilter.activeCount > 0 || selectedConsignmentRows.isNotEmpty())) {
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = colors.dividerColor.copy(alpha = 0.75f)
                    )
                }
                AnimatedVisibility(visible = !isConsignmentTab && (uiState.isPurchasingRefreshing || uiState.isPoExhaustingSearch)) {
                    val statusMsg = if (uiState.isPoExhaustingSearch) {
                        "Memindai halaman berikutnya (${FormatUtils.formatNumber(purchaseOrders.size)}/${FormatUtils.formatNumber(totalKnownPo)}) untuk pencarian menyeluruh..."
                    } else {
                        "Menyegarkan pembelian ($periodLabel)..."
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
                AnimatedVisibility(visible = isConsignmentTab && isConsignmentsLoading && consignments.isNotEmpty()) {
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
                            text = "Menyegarkan barang konsinyasi...",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (isSyncing && !isConsignmentTab) {
            item(key = "po_shimmer") {
                Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                    FluentListShimmer(count = 4)
                }
            }
        } else {
            when (uiState.purchasingTab) {
                PurchasingTab.RECEIPTS_PO -> {
                    selectableGroupedItems(
                        allItems = purchaseOrders,
                        filteredItems = filteredPos,
                        selectedIds = uiState.selectedPoIds,
                        idSelector = { it.poNumber },
                        keyPrefix = "po_",
                        emptyMessage = "Tidak ada PO / pembelian ditemukan."
                    ) { po, isSelected ->
                        PurchaseOrderCard(
                            po = po,
                            selected = isSelected,
                            selectionMode = uiState.isPoSelectionMode,
                            showDebtFocus = false,
                            onToggleSelection = { onToggleSelection(po.poNumber) },
                            onClick = {
                                if (uiState.isPoSelectionMode) onToggleSelection(po.poNumber)
                                else onPoClick(po)
                            },
                            onLongClick = { onToggleSelection(po.poNumber) },
                            modifier = Modifier
                                .padding(horizontal = 14.dp)
                                .animateItem()
                        )
                    }
                    if (uiState.isPoLoadingMore || uiState.isPoExhaustingSearch) {
                        item(key = "po_loading_more") {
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
                                    text = if (uiState.isPoExhaustingSearch) {
                                        "Memindai pembelian berikutnya..."
                                    } else {
                                        "Memuat pembelian berikutnya..."
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else if (uiState.poSearchAutoCapReached && uiState.poHasMore) {
                        item(key = "po_continue_scan_btn") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                FluentSecondaryButton(
                                    text = "Lanjutkan Pindai Halaman Berikutnya",
                                    onClick = onContinueSearchScan,
                                    modifier = Modifier.testTag("po_continue_scan_button")
                                )
                            }
                        }
                    } else if (uiState.poHasMore && purchaseOrders.isNotEmpty()) {
                        item(key = "po_load_more_btn") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                FluentSecondaryButton(
                                    text = "Muat Halaman Berikutnya",
                                    onClick = onLoadMorePurchases,
                                    modifier = Modifier.testTag("po_load_more_button")
                                )
                            }
                        }
                    } else if (purchaseOrders.isNotEmpty()) {
                        item(key = "po_end_footer") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Semua ${FormatUtils.formatNumber(purchaseOrders.size)} transaksi pembelian ($periodLabel) telah dimuat",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                PurchasingTab.PAYABLES -> {
                    selectableGroupedItems(
                        allItems = allPayables,
                        filteredItems = filteredPayables,
                        selectedIds = uiState.selectedPoIds,
                        idSelector = { it.poNumber },
                        keyPrefix = "pay_",
                        emptyMessage = "Tidak ada hutang pemasok pada filter ini."
                    ) { po, isSelected ->
                        PurchaseOrderCard(
                            po = po,
                            selected = isSelected,
                            selectionMode = uiState.isPoSelectionMode,
                            showDebtFocus = true,
                            onToggleSelection = { onToggleSelection(po.poNumber) },
                            onClick = {
                                if (uiState.isPoSelectionMode) onToggleSelection(po.poNumber)
                                else onPoClick(po)
                            },
                            onLongClick = { onToggleSelection(po.poNumber) },
                            modifier = Modifier
                                .padding(horizontal = 14.dp)
                                .animateItem()
                        )
                    }
                }

                PurchasingTab.RETURNS -> {
                    selectableGroupedItems(
                        allItems = purchaseReturns,
                        filteredItems = filteredReturns,
                        selectedIds = uiState.selectedPoIds,
                        idSelector = { it.id },
                        keyPrefix = "pret_",
                        emptyMessage = "Belum ada catatan retur pembelian."
                    ) { ret, isSelected ->
                        ReturnDocumentCard(
                            ret = ret,
                            selected = isSelected,
                            selectionMode = uiState.isPoSelectionMode,
                            onToggleSelection = { onToggleSelection(ret.id) },
                            onClick = {
                                if (uiState.isPoSelectionMode) onToggleSelection(ret.id)
                                else onReturnClick(ret)
                            },
                            onLongClick = { onToggleSelection(ret.id) },
                            modifier = Modifier
                                .padding(horizontal = 14.dp)
                                .animateItem()
                        )
                    }
                }

                PurchasingTab.CONSIGNMENT -> {
                    consignmentTabContent(
                        rows = consignments,
                        filteredRows = filteredConsignments,
                        selectedKeys = selectedConsignmentKeys,
                        hasActiveFilterOrSearch = consignmentFilter.activeCount > 0 || consignmentSearch.isNotBlank(),
                        isLoading = isConsignmentsLoading && consignments.isEmpty(),
                        error = consignmentError,
                        onResetFilters = {
                            consignmentFilter = ConsignmentFilterState()
                            consignmentSearch = ""
                            selectedConsignmentKeys = emptySet()
                        },
                        onRefresh = {
                            selectedConsignmentKeys = emptySet()
                            val querySup = consignmentFilter.supplier.takeIf { it != "Semua" }
                            onLoadConsignments(querySup)
                        },
                        onToggleSelect = { row ->
                            val key = consignmentRowKey(row)
                            selectedConsignmentKeys = if (key in selectedConsignmentKeys) {
                                selectedConsignmentKeys - key
                            } else {
                                selectedConsignmentKeys + key
                            }
                        },
                        onSelectSupplierBatch = { groupRows ->
                            val groupKeys = groupRows.map { consignmentRowKey(it) }.toSet()
                            selectedConsignmentKeys = if (groupKeys.all { it in selectedConsignmentKeys }) {
                                selectedConsignmentKeys - groupKeys
                            } else {
                                selectedConsignmentKeys + groupKeys
                            }
                        },
                        onSettleSingle = { row ->
                            val supName = row.namaPemasok.ifBlank { row.kodePemasok.ifBlank { "Pemasok" } }
                            settleTarget = ConsignmentSettleTarget(
                                supplierCode = row.kodePemasok.ifBlank { supName },
                                supplierName = supName,
                                items = listOf(row)
                            )
                        },
                        onSettleSupplierGroup = { groupRows ->
                            val first = groupRows.firstOrNull() ?: return@consignmentTabContent
                            val supName = first.namaPemasok.ifBlank { first.kodePemasok.ifBlank { "Pemasok" } }
                            settleTarget = ConsignmentSettleTarget(
                                supplierCode = first.kodePemasok.ifBlank { supName },
                                supplierName = supName,
                                items = groupRows
                            )
                        }
                    )
                }
            }
        }
        }
    }

    if (showConsignmentFilterSheet) {
        ConsignmentFilterSheet(
            filter = consignmentFilter,
            supplierOptions = consignmentSupplierOptions,
            isLoading = isConsignmentsLoading,
            onDismiss = { showConsignmentFilterSheet = false },
            onRefresh = { supplier ->
                selectedConsignmentKeys = emptySet()
                onLoadConsignments(supplier.takeIf { it != "Semua" })
            },
            onApply = { applied ->
                if (applied.supplier != consignmentFilter.supplier) {
                    selectedConsignmentKeys = emptySet()
                }
                consignmentFilter = applied
                showConsignmentFilterSheet = false
            }
        )
    }

    settleTarget?.let { target ->
        ConsignmentSettlementModal(
            target = target,
            isSubmitting = isConsignmentSubmitting,
            onDismiss = { settleTarget = null },
            onSubmit = { req ->
                onSettleConsignment(req) {
                    settleTarget = null
                    selectedConsignmentKeys = emptySet()
                }
            }
        )
    }

    if (showConsignmentReceiveSheet && onReceiveConsignment != null) {
        ConsignmentReceiveSheet(
            catalogItems = catalogItems,
            suppliers = suppliers,
            isSubmitting = isConsignmentSubmitting,
            onDismiss = { showConsignmentReceiveSheet = false },
            onSubmit = { req ->
                onReceiveConsignment(req) {
                    showConsignmentReceiveSheet = false
                }
            }
        )
    }

    if (showConsignmentReturnSheet && onReturnConsignment != null) {
        ConsignmentReturnSheet(
            consignments = consignments,
            isSubmitting = isConsignmentSubmitting,
            onDismiss = { showConsignmentReturnSheet = false },
            onSubmit = { req ->
                onReturnConsignment(req) {
                    showConsignmentReturnSheet = false
                }
            }
        )
    }

    if (showConsignmentHistorySheet) {
        ConsignmentSettlementHistorySheet(
            history = consignmentSettlements,
            isLoading = isConsignmentSettlementsLoading,
            onRefresh = {
                onLoadConsignmentSettlements(consignmentFilter.supplier.takeIf { it != "Semua" })
            },
            onDismiss = { showConsignmentHistorySheet = false }
        )
    }
}

@Composable
private fun PurchaseOrderCard(
    po: PurchaseOrderEntity,
    selected: Boolean,
    selectionMode: Boolean,
    showDebtFocus: Boolean,
    onToggleSelection: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val isOverdue = po.remainingDebt > 0L && po.dueDateIso.isNotBlank() && po.dueDateIso < FilterDateUtils.REFERENCE_TODAY_ISO
    val badgeLabel = when {
        showDebtFocus && isOverdue -> "Jatuh Tempo"
        showDebtFocus -> po.paymentStatus
        else -> purchaseDocBadgeLabel(po)
    }
    val (badgeText, badgeBg) = when {
        badgeLabel == "Lunas" || badgeLabel.startsWith("Order →") || badgeLabel == "Pembelian" -> colors.emeraldText to colors.emeraldBg
        badgeLabel == "Pembelian • AI" -> colors.purpleText to colors.purpleBg
        badgeLabel == "Order • Dikirim" -> colors.accentBlue to colors.navPillActiveBg.copy(alpha = 0.7f)
        badgeLabel == "Jatuh Tempo" -> colors.roseText to colors.roseBg
        else -> colors.amberText to colors.amberBg
    }
    val displayAmount = if (showDebtFocus && po.remainingDebt > 0L) po.remainingDebt else po.total
    val amountColor = when {
        showDebtFocus && isOverdue -> colors.roseText
        showDebtFocus && po.remainingDebt > 0L -> colors.amberText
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
                iconRes = FluentIcons.CartRegular,
                iconTint = if (showDebtFocus) colors.roseText else colors.accentBlue,
                iconBg = if (showDebtFocus) colors.roseBg else colors.navPillActiveBg.copy(alpha = 0.72f),
                isSelected = selected,
                isSelectionMode = selectionMode,
                contentDesc = "Pilih ${po.poNumber}",
                onToggleSelect = onToggleSelection
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val compactBadge = when {
                        showDebtFocus -> badgeLabel
                        badgeLabel == "Order → Pembelian" -> "PO → Beli"
                        badgeLabel == "Pembelian • AI" -> "Nota AI"
                        else -> badgeLabel
                    }
                    Text(
                        text = po.supplier,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    StatusBadge(text = compactBadge, textColor = badgeText, backgroundColor = badgeBg)
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val subtitle = buildString {
                        append(po.poNumber)
                        append(" • ")
                        append(FilterDateUtils.formatShortDate(po.dateIso))
                        append(" • ")
                        append(po.paymentMethod)
                        if (showDebtFocus && po.dueDateIso.isNotBlank()) {
                            append(" • JT ")
                            append(FilterDateUtils.formatShortDate(po.dueDateIso))
                        } else if (po.warehouse.isNotBlank()) {
                            append(" • ")
                            append(po.warehouse)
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
                if (!showDebtFocus && po.remainingDebt > 0L) {
                    Spacer(modifier = Modifier.height(4.dp))
                    StatusBadge(
                        text = "Sisa Hutang ${FormatUtils.formatRupiah(po.remainingDebt)}",
                        textColor = colors.roseText,
                        backgroundColor = colors.roseBg
                    )
                }
            }
        }
    }
}
