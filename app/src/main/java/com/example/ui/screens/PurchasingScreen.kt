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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
    purchaseDraftSummary: DraftBannerSummary? = null,
    onResumePurchaseDraft: () -> Unit = {},
    onDiscardPurchaseDraft: () -> Unit = {},
    goodsReceiptDraftSummary: DraftBannerSummary? = null,
    onResumeGoodsReceiptDraft: () -> Unit = {},
    onDiscardGoodsReceiptDraft: () -> Unit = {},
    onOpenGiroSheet: (() -> Unit)? = null,
    onOpenConsignmentSheet: (() -> Unit)? = null,
    isSyncing: Boolean = false
) {
    BackHandler(enabled = uiState.isPoSelectionMode) {
        onClearSelection()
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
        purchaseOrders, q, uiState.poPeriodFilter, uiState.poCustomFromIso, uiState.poCustomToIso,
        uiState.poSupplierFilter, uiState.poStatusFilter, uiState.poPaymentMethodFilter, uiState.poSortOption
    ) {
        val base = purchaseOrders.filter { p ->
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

    val openDebtBadge = remember(purchaseOrders) { purchaseOrders.count { it.remainingDebt > 0L } }
    val subTabs = remember(totalPurchaseDocs, openDebtBadge, purchaseReturns.size) {
        listOf(
            TxSubTabSpec(PurchasingTab.RECEIPTS_PO, "Pembelian", totalPurchaseDocs),
            TxSubTabSpec(PurchasingTab.PAYABLES, "Hutang", openDebtBadge),
            TxSubTabSpec(PurchasingTab.RETURNS, "Retur", purchaseReturns.size)
        )
    }

    val allPayables = remember(purchaseOrders) { purchaseOrders.filter { it.isPayable } }
    val visibleSelectableIds = when (uiState.purchasingTab) {
        PurchasingTab.RECEIPTS_PO -> filteredPos.map { it.poNumber }
        PurchasingTab.PAYABLES -> filteredPayables.map { it.poNumber }
        PurchasingTab.RETURNS -> filteredReturns.map { it.id }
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

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 140.dp),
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

        if (purchaseDraftSummary != null) {
            item(key = "purchase_draft_resume_banner") {
                Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                    DraftResumeBanner(
                        summary = purchaseDraftSummary,
                        onResume = onResumePurchaseDraft,
                        onDiscard = onDiscardPurchaseDraft,
                        tagPrefix = "purchase_draft_banner"
                    )
                }
            }
        }

        if (goodsReceiptDraftSummary != null) {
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

        // KPI Strip Pembelian (ikut scroll hilang ke atas saat scroll daftar)
        item(key = "po_kpi_actions") {
            Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                HorizontalKpiStrip(cards = kpiCards)
            }
        }

        // Sticky Search + Filter + Ikon Sparkling AI Struk + Bilah Mode Pilih
        stickyHeader(key = "po_sticky_search") {
            val alias = FluentTheme.alias
            val placeholder = when (uiState.purchasingTab) {
                PurchasingTab.RECEIPTS_PO -> "Cari no. PO, pemasok, gudang..."
                PurchasingTab.PAYABLES -> "Cari no. faktur / pemasok hutang..."
                PurchasingTab.RETURNS -> "Cari no. retur / PO asal..."
            }
            val totalKnownPo = maxOf(totalPurchaseDocs, purchaseOrders.size, uiState.poTotalCount)
            val countText = when (uiState.purchasingTab) {
                PurchasingTab.RECEIPTS_PO -> "Menampilkan ${FormatUtils.formatNumber(filteredPos.size)} dari ${FormatUtils.formatNumber(totalKnownPo)} trx belanja ($periodLabel) • Tahan untuk GRN/CSV"
                PurchasingTab.PAYABLES -> "Menampilkan ${FormatUtils.formatNumber(filteredPayables.size)} transaksi hutang • Ketuk faktur untuk bayar / lunasi hutang"
                PurchasingTab.RETURNS -> "Menampilkan ${FormatUtils.formatNumber(filteredReturns.size)} retur pembelian • Tahan untuk ekspor CSV"
            }
            Column {
                FluentStickySearchHeader(
                    searchValue = uiState.poSearch,
                    onSearchChange = onSearchChange,
                    searchPlaceholder = placeholder,
                    activeFilterCount = uiState.activePoFilterCount,
                    onOpenFilterDrawer = onOpenFilterDrawer,
                    isSelectionMode = uiState.isPoSelectionMode,
                    selectedCount = uiState.selectedPoIds.size,
                    allVisibleSelected = allVisibleSelected,
                    onToggleSelectAll = { onSelectAllVisible(visibleSelectableIds) },
                    onClearSelection = onClearSelection,
                    onViewSelected = onViewSelected,
                    countSubtitle = countText,
                    filterButtonTestTag = "po_filter_drawer_button",
                    selectionHeaderTestTag = "po_selection_header",
                    trailingAction = if (uiState.purchasingTab == PurchasingTab.RECEIPTS_PO && !uiState.isPoSelectionMode) {
                        {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.navPillActiveBg.copy(alpha = if (alias.isHighContrast) 1f else 0.72f),
                                border = BorderStroke(
                                    width = if (alias.isHighContrast) 1.5.dp else 1.dp,
                                    color = alias.brandForeground1.copy(alpha = if (alias.isHighContrast) 1f else 0.45f)
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(FluentTheme.controls.button.height)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(role = Role.Button, onClick = onOpenAiReceipt)
                                    .semantics {
                                        contentDescription = "Beli langsung via foto struk AI"
                                    }
                                    .testTag("purchasing_ai_receipt_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    FluentIcon(
                                        resId = FluentIcons.Sparkle,
                                        contentDescription = null,
                                        tint = alias.brandForeground1,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    } else null
                )
                AnimatedVisibility(visible = uiState.isPurchasingRefreshing || uiState.isPoExhaustingSearch) {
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
                if (!uiState.isPoSelectionMode && (onOpenGiroSheet != null || onOpenConsignmentSheet != null)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onOpenGiroSheet != null) {
                            FluentSecondaryButton(
                                text = "Edit Giro",
                                leadingIcon = FluentIcons.Edit,
                                onClick = onOpenGiroSheet,
                                modifier = Modifier.weight(1f).testTag("purchasing_open_giro_button")
                            )
                        }
                        if (onOpenConsignmentSheet != null) {
                            FluentSecondaryButton(
                                text = "Konsinyasi",
                                leadingIcon = FluentIcons.BoxRegular,
                                onClick = onOpenConsignmentSheet,
                                modifier = Modifier.weight(1f).testTag("purchasing_open_consignment_button")
                            )
                        }
                    }
                }
            }
        }

        if (isSyncing) {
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
            }
        }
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
        else -> po.status
    }
    val (badgeText, badgeBg) = when (badgeLabel) {
        "Diterima", "Lunas" -> colors.emeraldText to colors.emeraldBg
        "Dikirim" -> colors.accentBlue to colors.navPillActiveBg.copy(alpha = 0.7f)
        "Jatuh Tempo" -> colors.roseText to colors.roseBg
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
                    Text(
                        text = po.supplier,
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
                        style = MaterialTheme.typography.labelLarge,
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
