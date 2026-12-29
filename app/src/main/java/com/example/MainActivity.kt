package com.example

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ui.components.HomeAiQuickAskSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ThemePreference
import com.example.data.TransactionExporter
import com.example.ui.ActiveSheet
import com.example.ui.AppDestination
import com.example.ui.BulkActionType
import com.example.ui.FilterDrawerType
import com.example.ui.MainViewModel
import com.example.ui.MasterTab
import com.example.ui.PendingCartReplacement
import com.example.ui.PurchasingTab
import com.example.ui.SalesTab
import com.example.ui.clearAdjustmentDetail
import com.example.ui.clearWarehouseMutationDetail
import com.example.ui.confirmReceiveBranchMutation
import com.example.ui.deletePromo
import com.example.ui.deleteVoucher
import com.example.ui.loadConsignments
import com.example.ui.loadConsignmentSettlements
import com.example.ui.loadItemHistoryReport
import com.example.ui.loadLoyaltyRedemptionsReport
import com.example.ui.loadSalesmanCommissionReport
import com.example.ui.loadServiceOrdersReport
import com.example.ui.loadStockAdjustmentDetail
import com.example.ui.loadStockAdjustmentHistory
import com.example.ui.loadWarehouseMutationDetail
import com.example.ui.loadWarehouseMutationHistory
import com.example.ui.receiveConsignment
import com.example.ui.returnConsignment
import com.example.ui.savePromoBonus
import com.example.ui.savePromoGroup
import com.example.ui.settleConsignment
import com.example.ui.shareConsignmentSalesPdf
import com.example.ui.updatePromoQty
import com.example.ui.updateVoucher
import com.example.ui.components.AddPurchaseActionSheet
import com.example.ui.components.ConsignmentSheet
import com.example.ui.components.GiroListAndEditSheet
import com.example.ui.components.BackOfficeSheetHost
import com.example.ui.components.FilterDrawerHost
import com.example.ui.components.FluentBackdrop
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentLogoBadge
import com.example.ui.components.FluentPersonaAvatar
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSnackbarHost
import com.example.ui.components.FluentSubtleButton
import com.example.ui.components.ReplaceCartDraftDrawer
import com.example.ui.components.SupervisorOverrideDialog
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.DocumentPdfPreviewScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.GoodsReceiptEditorScreen
import com.example.ui.screens.GranularReportsSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.InventoryTopAction
import com.example.ui.screens.InventoryOverflowMenuItems
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MasterEditorScreen
import com.example.ui.screens.MasterScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.DirectPurchaseCatalogPickerScreen
import com.example.ui.screens.PdfReportsCenterScreen
import com.example.ui.screens.PromoVoucherScreen
import com.example.ui.screens.PurchaseOrderEditorScreen
import com.example.ui.screens.PurchasingScreen
import com.example.ui.screens.ReferenceMasterScreen
import com.example.ui.screens.ReportsAnalyticsScreen
import com.example.ui.screens.SalesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StockOpnameScreen
import com.example.ui.screens.TanyaDataAiScreen
import com.example.ui.theme.BackOfficeTheme
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentEmeraldOnlineDot
import com.example.ui.theme.FluentRose
import com.example.ui.theme.FluentTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            val prefs by vm.preferences.collectAsStateWithLifecycle()
            val useDarkTheme = when (prefs.themePreference) {
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
            }

            BackOfficeTheme(
                darkTheme = useDarkTheme,
                highContrast = prefs.isHighContrast,
                surfaceMode = prefs.surfaceMode
            ) {
                BackOfficeRoot(vm)
            }
        }
    }
}

private data class BottomNavSpec(
    val destination: AppDestination,
    val label: String,
    @DrawableRes val activeIcon: Int,
    @DrawableRes val inactiveIcon: Int
)

@Composable
private fun BackOfficeRoot(vm: MainViewModel) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val opState by vm.operational.state.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val draftSummaries by vm.draftSummaries.collectAsStateWithLifecycle()
    val analystManifest by vm.analystManifest.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val customers by vm.customers.collectAsStateWithLifecycle()
    val suppliers by vm.suppliers.collectAsStateWithLifecycle()
    val employees by vm.employees.collectAsStateWithLifecycle()
    val sales by vm.sales.collectAsStateWithLifecycle()
    val purchaseOrders by vm.purchaseOrders.collectAsStateWithLifecycle()
    val transactionReturns by vm.transactionReturns.collectAsStateWithLifecycle()
    val bilyetGiros by vm.bilyetGiros.collectAsStateWithLifecycle()
    var showGiroSheet by remember { mutableStateOf(false) }
    var showConsignmentSheet by remember { mutableStateOf(false) }
    var showGranularReportsSheet by remember { mutableStateOf(false) }

    val saleReturns = remember(transactionReturns) { transactionReturns.filter { it.returnType == "SALE" } }
    val purchaseReturns = remember(transactionReturns) { transactionReturns.filter { it.returnType == "PURCHASE" } }

    val rbac = uiState.rbac
    val navItems = remember(rbac) {
        buildList {
            add(BottomNavSpec(AppDestination.HOME, "Beranda", FluentIcons.HomeFilled, FluentIcons.HomeRegular))
            if (rbac.canViewMaster) {
                add(BottomNavSpec(AppDestination.MASTER, "Master", FluentIcons.BoxFilled, FluentIcons.BoxRegular))
            }
            if (rbac.canViewSales) {
                add(BottomNavSpec(AppDestination.SALES, "Penjualan", FluentIcons.ReceiptFilled, FluentIcons.ReceiptRegular))
            }
            if (rbac.canViewPurchasing) {
                add(BottomNavSpec(AppDestination.PURCHASING, "Pembelian", FluentIcons.CartFilled, FluentIcons.CartRegular))
            }
            add(BottomNavSpec(AppDestination.MORE, "Lainnya", FluentIcons.GridFilled, FluentIcons.GridRegular))
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (uiState.isAuthBootstrapping) {
            FluentBackdrop {}
        } else if (!uiState.isAuthenticated) {
            LoginScreen(
                initialServerUrl = prefs.serverUrl,
                isLoading = uiState.isLoggingIn,
                onServerUrlSaved = { url -> vm.saveServerUrl(url) },
                onLogin = { url, user, pass -> vm.login(url, user, pass) }
            )
        } else {
            val activeNav = if (uiState.destination.isSubView) AppDestination.MORE else uiState.destination
            val isImmersivePdf = uiState.destination == AppDestination.PDF_REPORTS ||
                uiState.destination == AppDestination.DOCUMENT_PDF_PREVIEW ||
                uiState.destination == AppDestination.MASTER_EDITOR ||
                uiState.destination == AppDestination.PURCHASE_EDITOR ||
                uiState.destination == AppDestination.DIRECT_PURCHASE_PICKER ||
                uiState.destination == AppDestination.GOODS_RECEIPT_EDITOR ||
                uiState.destination == AppDestination.STOCK_OPNAME ||
                uiState.destination == AppDestination.AI_ASSISTANT
            val masterDraftSummary = draftSummaries.master
            val purchaseDraftSummary = draftSummaries.purchase
            val goodsReceiptDraftSummary = draftSummaries.goodsReceipt
            val stockOpnameDraftSummary = draftSummaries.stockOpname
            val isPickingDraftItems = uiState.destination == AppDestination.MASTER && uiState.isPickingItemsForPurchaseDraft
            val isPickingCartItems = uiState.destination == AppDestination.MASTER && uiState.isPickingItemsForPurchaseCart
            val showBulkBar = uiState.destination == AppDestination.MASTER && uiState.isMasterSelectionMode && !isPickingDraftItems && !isPickingCartItems
            val showSalesBulkBar = uiState.destination == AppDestination.SALES && uiState.isSalesSelectionMode
            val showPoBulkBar = uiState.destination == AppDestination.PURCHASING && uiState.isPoSelectionMode
            val showMasterFab = uiState.destination == AppDestination.MASTER && !showBulkBar && !isPickingDraftItems && !isPickingCartItems
            val showPurchasingFab = uiState.destination == AppDestination.PURCHASING &&
                !showPoBulkBar &&
                uiState.purchasingTab == PurchasingTab.RECEIPTS_PO
            val showHomeAiFab = uiState.destination == AppDestination.HOME &&
                !isPickingDraftItems &&
                !isPickingCartItems &&
                !showBulkBar &&
                !showSalesBulkBar &&
                !showPoBulkBar &&
                uiState.activeSheet == null &&
                uiState.activeFilterDrawer == null
            var showHomeAiPopup by remember { mutableStateOf(false) }
            var showPurchasingActionMenu by remember { mutableStateOf(false) }

            LaunchedEffect(uiState.destination) {
                if (uiState.destination != AppDestination.HOME) {
                    showHomeAiPopup = false
                }
                if (uiState.destination != AppDestination.PURCHASING) {
                    showPurchasingActionMenu = false
                }
            }

            FluentBackdrop {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useRail && !isImmersivePdf && !isPickingCartItems) {
                            NavigationRail(
                                containerColor = FluentTheme.colors.acrylicBarBackground,
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .windowInsetsPadding(WindowInsets.statusBars)
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                Spacer(modifier = Modifier.height(12.dp))
                                FluentLogoBadge(size = 34.dp, cornerRadius = 8.dp)
                                Spacer(modifier = Modifier.height(20.dp))
                                navItems.forEach { nav ->
                                    val selected = nav.destination == activeNav
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { vm.navigateTo(nav.destination) },
                                        icon = {
                                            FluentIcon(
                                                resId = if (selected) nav.activeIcon else nav.inactiveIcon,
                                                contentDescription = nav.label,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = nav.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        }
                                    )
                                }
                            }
                            VerticalDivider(color = FluentTheme.colors.dividerColor)
                        }

                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            var showInventoryTopMenu by remember { mutableStateOf(false) }
                            var pendingInventoryTopAction by remember { mutableStateOf<InventoryTopAction?>(null) }
                            if (isPickingCartItems) {
                                val cartLines = uiState.activeGoodsReceiptDraft?.activeLines.orEmpty()
                                val cartQty = cartLines.sumOf { it.qty.coerceAtLeast(0) }
                                com.example.ui.components.FullScreenEditorTopBar(
                                    title = "Katalog Produk",
                                    subtitle = if (cartLines.isNotEmpty()) {
                                        "${cartLines.size} barang ($cartQty qty) di keranjang • ketuk + untuk tambah"
                                    } else {
                                        "Ketuk + untuk langsung tambah ke keranjang"
                                    },
                                    onBack = { vm.returnFromMainCatalogToPurchaseCart() }
                                )
                            } else if (!isImmersivePdf) {
                                val userInitials = remember(uiState.authUserName) {
                                    uiState.authUserName.trim()
                                        .split(Regex("\\s+"))
                                        .filter { it.isNotBlank() }
                                        .take(2)
                                        .joinToString("") { it.first().uppercase() }
                                        .ifBlank { "AD" }
                                }
                                FluentTopAppBar(
                                    destination = uiState.destination,
                                    userInitials = userInitials,
                                    onBack = { vm.navigateBackToMore() },
                                    onSync = { vm.triggerSync() },
                                    onProfile = { vm.openSheet(ActiveSheet.Profile) },
                                    trailingAction = if (uiState.destination == AppDestination.INVENTORY) {
                                        {
                                            Box {
                                                IconButton(
                                                    onClick = { showInventoryTopMenu = true },
                                                    modifier = Modifier.testTag("inv_more_actions_button")
                                                ) {
                                                    FluentIcon(
                                                        resId = FluentIcons.MoreVertical,
                                                        contentDescription = "Aksi inventori lainnya",
                                                        tint = MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                                DropdownMenu(
                                                    expanded = showInventoryTopMenu,
                                                    onDismissRequest = { showInventoryTopMenu = false }
                                                ) {
                                                    InventoryOverflowMenuItems(
                                                        rbac = rbac,
                                                        isExcelDownloading = opState.isExcelDownloading,
                                                        isSubmitting = opState.isSubmitting,
                                                        onDismiss = { showInventoryTopMenu = false },
                                                        onAction = { pendingInventoryTopAction = it }
                                                    )
                                                }
                                            }
                                        }
                                    } else null
                                )
                                // Keep pendingInventoryTopAction available for InventoryScreen
                                LaunchedEffect(uiState.destination) {
                                    if (uiState.destination != AppDestination.INVENTORY) {
                                        showInventoryTopMenu = false
                                        pendingInventoryTopAction = null
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Box(modifier = Modifier.fillMaxSize().widthIn(max = if (isImmersivePdf) 980.dp else 760.dp)) {
                                    AnimatedContent(
                                        targetState = uiState.destination,
                                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                                        label = "destination_transition"
                                    ) { dest ->
                                        when (dest) {
                                            AppDestination.HOME -> HomeScreen(
                                                showConnectionBanner = uiState.showConnectionBanner,
                                                isServerOnline = uiState.isServerOnline,
                                                lastSyncLabel = uiState.lastSyncLabel,
                                                selectedPeriod = uiState.homePeriod,
                                                customFromIso = uiState.homeCustomFromIso,
                                                customToIso = uiState.homeCustomToIso,
                                                dashboard = uiState.homeDashboard,
                                                reminders = uiState.homeReminders,
                                                recentSales = uiState.homeRecentSales,
                                                recentPurchases = uiState.homeRecentPurchases,
                                                items = items,
                                                purchaseOrders = purchaseOrders,
                                                isSyncing = uiState.isHomeLoading,
                                                refreshingTargetLabel = uiState.homeRefreshingTargetLabel,
                                                onSelectPeriod = { vm.selectHomePeriod(it) },
                                                onApplyCustomRange = { fromIso, toIso -> vm.applyHomeCustomRange(fromIso, toIso) },
                                                onDismissBanner = { vm.dismissConnectionBanner() },
                                                onOpenKartuStok = { vm.openKartuStokForItem(it) },
                                                onOpenSaleRef = { vm.openReferencedSale(it) },
                                                onOpenPurchaseRef = { vm.openReferencedPo(it) },
                                                onOpenAllLowStock = { vm.openLowStockItemsFromHome() },
                                                onOpenAllExpiring = { codes -> vm.openExpiringItemsFromHome(codes) },
                                                onOpenSalesReceivables = {
                                                    vm.selectSalesTab(SalesTab.RECEIVABLES)
                                                    vm.navigateTo(AppDestination.SALES)
                                                },
                                                onOpenPurchasingPayables = {
                                                    vm.selectPurchasingTab(PurchasingTab.PAYABLES)
                                                    vm.navigateTo(AppDestination.PURCHASING)
                                                },
                                                onNavigate = { vm.navigateTo(it) }
                                            )

                                            AppDestination.MASTER -> MasterScreen(
                                                uiState = uiState,
                                                items = items,
                                                customers = customers,
                                                suppliers = suppliers,
                                                employees = employees,
                                                onSelectTab = { vm.selectMasterTab(it) },
                                                onOpenFilterDrawer = { vm.openFilterDrawer(it) },
                                                onToggleSelection = { tab, id -> vm.toggleMasterSelection(tab, id) },
                                                onSelectAllVisible = { tab, ids -> vm.toggleSelectAllMaster(tab, ids) },
                                                onClearSelection = {
                                                    when {
                                                        uiState.isPickingItemsForPurchaseCart -> vm.returnFromMainCatalogToPurchaseCart()
                                                        uiState.isPickingItemsForPurchaseDraft -> vm.cancelPickingItemsForPurchaseDraft()
                                                        else -> vm.clearAllMasterSelections()
                                                    }
                                                },
                                                onItemSearch = { vm.updateItemSearch(it) },
                                                onResetItemFilters = { vm.resetItemFilters() },
                                                onQuickFilterItemStock = { vm.quickFilterItemStock(it) },
                                                onQuickFilterItemConsignment = { vm.quickFilterItemConsignment() },
                                                onEditItem = { vm.openSheet(ActiveSheet.ItemDetail(it)) },
                                                onScanItemBarcode = {
                                                    if (isPickingCartItems) {
                                                        triggerQuickAddVibration(context, haptic)
                                                    }
                                                    vm.scanMasterItemBarcode(it)
                                                },
                                                onCustomerSearch = { vm.updateCustomerSearch(it) },
                                                onCustomerMemberFilter = { vm.updateCustomerMemberFilter(it) },
                                                onResetCustomerFilters = { vm.resetCustomerFilters() },
                                                onEditCustomer = { vm.openSheet(ActiveSheet.CustomerDetail(it)) },
                                                onSupplierSearch = { vm.updateSupplierSearch(it) },
                                                onSupplierDebt = { vm.updateSupplierDebtFilter(it) },
                                                onResetSupplierFilters = { vm.resetSupplierFilters() },
                                                onEditSupplier = { vm.openSheet(ActiveSheet.SupplierDetail(it)) },
                                                onEmployeeSearch = { vm.updateEmployeeSearch(it) },
                                                onEmployeeStatus = { vm.updateEmployeeStatusFilter(it) },
                                                onEmployeeCommission = { vm.updateEmployeeCommissionFilter(it) },
                                                onResetEmployeeFilters = { vm.resetEmployeeFilters() },
                                                onEditEmployee = { vm.openSheet(ActiveSheet.EmployeeDetail(it)) },
                                                masterDraftSummary = masterDraftSummary,
                                                onResumeMasterDraft = { vm.resumeMasterDraft() },
                                                onDiscardMasterDraft = { vm.clearMasterDraft() },
                                                isSyncing = uiState.isSyncing,
                                                isCartQuickAddMode = isPickingCartItems,
                                                onQuickAddToCart = {
                                                    triggerQuickAddVibration(context, haptic)
                                                    vm.addSingleItemToPurchaseCart(it)
                                                }
                                            )

                                            AppDestination.SALES -> SalesScreen(
                                                uiState = uiState,
                                                sales = sales,
                                                saleReturns = saleReturns,
                                                onSelectTab = { vm.selectSalesTab(it) },
                                                onSearchChange = { vm.updateSalesSearch(it) },
                                                onOpenFilterDrawer = { vm.openFilterDrawer(FilterDrawerType.SALES) },
                                                onQuickFilterMethod = { vm.quickFilterSalesMethod(it) },
                                                onResetFilters = { vm.resetSalesFilters() },
                                                onSaleClick = { vm.openSheet(ActiveSheet.SaleDetail(it)) },
                                                onReturnClick = { vm.openSheet(ActiveSheet.ReturnDetail(it)) },
                                                onToggleSelection = { vm.toggleSalesSelection(it) },
                                                onSelectAllVisible = { vm.toggleSelectAllSales(it) },
                                                onClearSelection = { vm.clearSalesSelection() },
                                                onLoadMoreSales = { vm.loadMoreSales() },
                                                onContinueSearchScan = { vm.continueSalesSearchScan() },
                                                isSyncing = (uiState.isSyncing && sales.isEmpty()) || uiState.isSalesLoading
                                            )

                                            AppDestination.PURCHASING -> PurchasingScreen(
                                                uiState = uiState,
                                                purchaseOrders = purchaseOrders,
                                                purchaseReturns = purchaseReturns,
                                                onSelectTab = { vm.selectPurchasingTab(it) },
                                                onSearchChange = { vm.updatePoSearch(it) },
                                                onOpenFilterDrawer = { vm.openFilterDrawer(FilterDrawerType.PO) },
                                                onQuickFilterPoStatus = { vm.quickFilterPoStatus(it) },
                                                onResetFilters = { vm.resetPoFilters() },
                                                onPoClick = { vm.openSheet(ActiveSheet.PoDetail(it)) },
                                                onReturnClick = { vm.openSheet(ActiveSheet.ReturnDetail(it)) },
                                                onToggleSelection = { vm.togglePoSelection(it) },
                                                onSelectAllVisible = { vm.toggleSelectAllPo(it) },
                                                onClearSelection = { vm.clearPoSelection() },
                                                onLoadMorePurchases = { vm.loadMorePurchases() },
                                                onContinueSearchScan = { vm.continuePoSearchScan() },
                                                onOpenAiReceipt = { vm.openDirectReceiptAiDrawer() },
                                                goodsReceiptDraftSummary = goodsReceiptDraftSummary,
                                                onResumeGoodsReceiptDraft = { vm.resumeGoodsReceiptDraft() },
                                                onDiscardGoodsReceiptDraft = { vm.clearGoodsReceiptDraft() },
                                                consignments = opState.p2.consignments,
                                                isConsignmentsLoading = opState.p2.isConsignmentsLoading,
                                                consignmentError = opState.p2.consignmentError,
                                                isConsignmentSubmitting = opState.isSubmitting,
                                                onLoadConsignments = { supplier -> vm.operational.loadConsignments(supplier) },
                                                onSettleConsignment = { req, done -> vm.operational.settleConsignment(req, done) },
                                                catalogItems = items,
                                                suppliers = suppliers,
                                                consignmentSettlements = opState.p2.consignmentSettlements,
                                                isConsignmentSettlementsLoading = opState.p2.isConsignmentSettlementsLoading,
                                                onLoadConsignmentSettlements = { supplier -> vm.operational.loadConsignmentSettlements(supplier) },
                                                onReceiveConsignment = { req, done -> vm.operational.receiveConsignment(req, done) },
                                                onReturnConsignment = { req, done -> vm.operational.returnConsignment(req, done) },
                                                onOpenConsignmentPdf = { supCode ->
                                                    vm.operational.shareConsignmentSalesPdf(
                                                        context = context,
                                                        supplierCode = supCode,
                                                        onError = { msg -> vm.showToast(msg, isWarning = true) }
                                                    )
                                                },
                                                isSyncing = (uiState.isSyncing && purchaseOrders.isEmpty()) || uiState.isPurchasingLoading
                                            )

                                            AppDestination.MORE -> MoreScreen(
                                                rbac = rbac,
                                                stockOpnameDraftSummary = stockOpnameDraftSummary,
                                                onDiscardStockOpnameDraft = { vm.clearStockOpnameDraft() },
                                                onOpenModule = { vm.navigateTo(it) }
                                            )

                                            AppDestination.STOCK_OPNAME -> StockOpnameScreen(
                                                items = items,
                                                savedDraftJson = prefs.stockOpnameDraftJson,
                                                isSubmitting = opState.isSubmitting,
                                                opnameMode = prefs.stockOpnameMode,
                                                initialRackFilter = uiState.pendingOpnameRack,
                                                onClearInitialRack = { vm.clearPendingOpnameRack() },
                                                warehouseStockMap = opState.opnameWarehouseStockMap,
                                                isWarehouseStockLoading = opState.isOpnameWarehouseStockLoading,
                                                onLoadWarehouseStock = { wh -> vm.operational.loadOpnameWarehouseStock(wh) },
                                                onSaveDraftJson = { vm.operational.saveOpnameDraftJson(it) },
                                                onScanLookup = { code -> vm.operational.scanProductForOpname(code) },
                                                onSubmitBatch = { wh, note, counts, done ->
                                                    val refStockMap = LinkedHashMap<String, Int>(items.size + opState.opnameWarehouseStockMap.size).apply {
                                                        items.forEach { put(it.id.uppercase(), it.stock) }
                                                        opState.opnameWarehouseStockMap.forEach { (k, v) -> put(k.uppercase(), v) }
                                                    }
                                                    vm.operational.submitOpnameBatch(wh, note, counts, refStockMap, done)
                                                },
                                                onNotify = { msg, warn -> vm.showToast(msg, isWarning = warn) },
                                                onBack = { vm.navigateTo(AppDestination.INVENTORY) }
                                            )

                                            AppDestination.INVENTORY -> InventoryScreen(
                                                state = opState,
                                                rbac = rbac,
                                                catalogItems = items,
                                                purchaseOrders = purchaseOrders,
                                                initialKartuStokCode = uiState.pendingKartuStokCode,
                                                onClearInitialKartuStok = { vm.clearPendingKartuStokCode() },
                                                pendingTopAction = pendingInventoryTopAction,
                                                onConsumeTopAction = { pendingInventoryTopAction = null },
                                                onLoadOverview = { vm.operational.loadInventoryOverview(items) },
                                                onLoadGudangStock = { g, q, p, sort ->
                                                    vm.operational.loadGudangStock(g, q, p, sort, append = false)
                                                },
                                                onLoadMoreGudangStock = { g, q, nextPage, sort ->
                                                    vm.operational.loadGudangStock(g, q, nextPage, sort, append = true)
                                                },
                                                onEnsureGudangBgSync = { force ->
                                                    vm.operational.ensureGudangStockFullSync(
                                                        force = force,
                                                        itemsVersion = com.example.data.api.SyncCacheState.lastVersions?.items
                                                    )
                                                },
                                                onLoadKartuStok = { c, p, sortDesc ->
                                                    vm.operational.loadKartuStok(c, p, sortDesc, append = false)
                                                },
                                                onLoadMoreKartuStok = { c, nextPage, sortDesc ->
                                                    vm.operational.loadKartuStok(c, nextPage, sortDesc, append = true)
                                                },
                                                onLoadLowStockSuggestions = {
                                                    vm.operational.loadLowStockSuggestions(items)
                                                },
                                                onLoadBranchMutations = { vm.operational.loadBranchMutations() },
                                                onReceiveBranchMutation = { kode -> vm.operational.confirmReceiveBranchMutation(kode) },
                                                onLoadAdjustmentHistory = { vm.operational.loadStockAdjustmentHistory() },
                                                onLoadAdjustmentDetail = { noTrans -> vm.operational.loadStockAdjustmentDetail(noTrans) },
                                                onClearAdjustmentDetail = { vm.operational.clearAdjustmentDetail() },
                                                onLoadWarehouseMutationHistory = { vm.operational.loadWarehouseMutationHistory() },
                                                onLoadWarehouseMutationDetail = { kode -> vm.operational.loadWarehouseMutationDetail(kode) },
                                                onClearWarehouseMutationDetail = { vm.operational.clearWarehouseMutationDetail() },
                                                onRecalcKartuStok = { done -> vm.operational.recalcKartuStok(done) },
                                                onCreatePoDraftFromRestock = { selected ->
                                                    vm.openPurchaseDraftFromRestock(selected)
                                                },
                                                onCreateDirectPurchaseFromRestock = { selected ->
                                                    val itemByCode = items.associateBy { it.id.trim().uppercase() }
                                                    val pairs = selected.mapNotNull { row ->
                                                        val existing = itemByCode[row.kodeBarang.trim().uppercase()]
                                                            ?: com.example.data.MasterItemEntity(
                                                                id = row.kodeBarang,
                                                                sku = row.kodeBarang,
                                                                name = row.namaBarang.ifBlank { row.kodeBarang },
                                                                unit = row.satuan.ifBlank { "PCS" },
                                                                category = "",
                                                                supplier = row.pemasok,
                                                                price = 0L,
                                                                cost = 0L,
                                                                stock = row.stokAkhir
                                                            )
                                                        existing to row.suggestedQty.coerceAtLeast(1)
                                                    }
                                                    val preferredSup = selected.map { it.pemasok.trim() }
                                                        .firstOrNull { it.isNotBlank() && it != "-" }
                                                        .orEmpty()
                                                    vm.openDirectManualPurchase(
                                                        selectedItems = pairs,
                                                        initialSupplierName = preferredSup,
                                                        originOverride = AppDestination.INVENTORY
                                                    )
                                                },
                                                onCreatePoDraftFromItems = { picked, targetSupplier ->
                                                    vm.openPurchaseDraftFromInventoryItems(picked, targetSupplier)
                                                },
                                                onCreateNewPo = {
                                                    vm.openPurchaseEditor(defaultReceiveImmediately = false)
                                                },
                                                onOpenPo = { po ->
                                                    vm.openSheet(ActiveSheet.PoDetail(po))
                                                },
                                                onSubmitWarehouseMutation = { req, done ->
                                                    vm.operational.submitWarehouseMutation(req, done)
                                                },
                                                onSubmitBranchMutation = { req, done ->
                                                    vm.operational.submitBranchMutation(req, done)
                                                },
                                                onSubmitQuickAdjustment = { wh, code, qty, reason, note, done ->
                                                    vm.operational.requireSupervisorOrRun(
                                                        isAdmin = rbac.isUnrestricted,
                                                        actionLabel = "Koreksi Stok",
                                                        description = "Perlu persetujuan atasan untuk mengubah stok barang $code."
                                                    ) {
                                                        vm.operational.submitQuickStockAdjustment(wh, code, qty, reason, note, done)
                                                    }
                                                },
                                                onBulkUpdateStockThresholds = { codes, minStock, maxStock, reorderQty, done ->
                                                    vm.bulkUpdateStockThresholds(codes, minStock, maxStock, reorderQty, done)
                                                },
                                                onExportInventory = { format ->
                                                    vm.operational.exportInventorySpreadsheet(context, format)
                                                },
                                                onLoadItemUnits = { code ->
                                                    vm.operational.loadItemUnitConversions(code)
                                                },
                                                onOpenStockOpname = { rack -> vm.openStockOpnameWithRack(rack) },
                                                purchaseDraftSummary = purchaseDraftSummary,
                                                onResumePurchaseDraft = { vm.resumePurchaseDraft() },
                                                onDiscardPurchaseDraft = { vm.clearPurchaseDraft() },
                                                stockOpnameDraftSummary = stockOpnameDraftSummary,
                                                onDiscardStockOpnameDraft = { vm.clearStockOpnameDraft() },
                                                onBack = { vm.navigateBackToMore() }
                                            )

                                            AppDestination.PROMO_VOUCHER -> PromoVoucherScreen(
                                                state = opState,
                                                catalogItems = items,
                                                loyaltySettings = prefs.loyaltySettings,
                                                serverStoreSettings = opState.storeSettings,
                                                canEditServerSettings = rbac.canStoreSettings,
                                                onLoadServerSettings = { vm.operational.loadStoreSettings() },
                                                onSaveRules = { loyalty, months ->
                                                    vm.savePromoAndLoyaltyRules(
                                                        settings = loyalty,
                                                        masaAktifMemberBulan = months,
                                                        syncServerSettings = rbac.canStoreSettings
                                                    )
                                                },
                                                onLoadPromos = { vm.operational.loadPromos() },
                                                onSavePromo = { req, done -> vm.operational.savePromoQty(req, done) },
                                                onUpdatePromoQty = { kode, req, done -> vm.operational.updatePromoQty(kode, req, done) },
                                                onSavePromoGroup = { cat, editKode, req, done -> vm.operational.savePromoGroup(cat, editKode, req, done) },
                                                onSavePromoBonus = { editKode, req, done -> vm.operational.savePromoBonus(editKode, req, done) },
                                                onDeletePromo = { cat, kode -> vm.operational.deletePromo(cat, kode) },
                                                onLoadVouchers = { vm.operational.loadVouchers() },
                                                onSaveVoucher = { req, done -> vm.operational.saveVoucher(req, done) },
                                                onUpdateVoucher = { kode, req, done -> vm.operational.updateVoucher(kode, req, done) },
                                                onDeleteVoucher = { kode -> vm.operational.deleteVoucher(kode) },
                                                onLoadRedemptions = { f, t -> vm.operational.loadLoyaltyRedemptionsReport(f, t) },
                                                onSimScanLookup = { code -> vm.operational.simulateScanProduct(code) },
                                                onSimCheckCartPromo = { total -> vm.operational.simulateCartPromo(total) },
                                                onBack = { vm.navigateBackToMore() }
                                            )

                                            AppDestination.REFERENCES -> ReferenceMasterScreen(
                                                state = opState,
                                                onSelectType = { vm.operational.loadReferences(it) },
                                                onSaveReference = { t, k, n, d, a, f, done ->
                                                    vm.operational.saveReference(t, k, n, d, a, f, done)
                                                },
                                                onDeleteReference = { t, k -> vm.operational.deleteReference(t, k) },
                                                onBack = { vm.navigateBackToMore() }
                                            )

                                            AppDestination.FINANCE -> FinanceScreen(
                                                state = opState,
                                                rbac = rbac,
                                                onLoadPettyCash = { vm.operational.loadPettyCash(it) },
                                                onSavePettyCash = { req, done -> vm.operational.savePettyCash(req, done) },
                                                onTransferCash = { f, t, nom, ket, done ->
                                                    vm.operational.transferCash(f, t, nom, ket, done)
                                                },
                                                onLoadDeposits = { vm.operational.loadDeposits() },
                                                onOpenDeposit = { saldo, note, done ->
                                                    vm.operational.openDeposit(saldo, note, done)
                                                },
                                                onLoadDepositSummary = { nt ->
                                                    vm.operational.loadDepositSummary(nt)
                                                },
                                                onClearDepositSummary = {
                                                    vm.operational.clearDepositSummary()
                                                },
                                                onLoadDepositReceipt = { nt ->
                                                    vm.operational.loadDepositReceipt(nt)
                                                },
                                                onClearDepositReceipt = {
                                                    vm.operational.clearDepositReceipt()
                                                },
                                                onSaveDeposit = { req, done -> vm.operational.saveDeposit(req, done) },
                                                onNotify = { msg -> vm.showToast(msg) },
                                                onBack = { vm.navigateBackToMore() }
                                            )

                                            AppDestination.REPORTS -> ReportsAnalyticsScreen(
                                                filter = uiState.reportFilter,
                                                items = items,
                                                sales = sales,
                                                onUpdateFilter = { vm.updateReportFilter(it) },
                                                onResetFilter = { vm.resetReportFilter() },
                                                onOpenPdfCenter = { vm.navigateTo(AppDestination.PDF_REPORTS) },
                                                onNotify = { vm.showToast(it) },
                                                onBack = { vm.navigateBackToMore() },
                                                onFetchServerReport = { f -> vm.fetchServerReportSnapshot(f) },
                                                onFetchServerProductAudit = { item, f -> vm.fetchServerProductAudit(item, f) },
                                                onOpenAiAssistant = { prompt -> vm.openAiAssistant(prompt) },
                                                onOpenGranularReports = { showGranularReportsSheet = true }
                                            )

                                            AppDestination.AI_ASSISTANT -> {
                                                LaunchedEffect(analystManifest) {
                                                    if (analystManifest == null) vm.ensureAnalystManifestLoaded()
                                                }
                                                val syncMeta = remember(
                                                    uiState.isServerOnline,
                                                    uiState.lastSyncLabel,
                                                    prefs.stockOpnameDraftJson
                                                ) { vm.currentAnalystSyncMeta() }
                                                val warehouseNames = remember(items) {
                                                    com.example.data.api.MasterLookupStore.current.warehouses.allNames()
                                                        .ifEmpty { listOf("Gudang Utama") }
                                                }
                                                val openPoCount = remember(purchaseOrders) {
                                                    purchaseOrders.count { !it.status.equals("Diterima", ignoreCase = true) }
                                                }
                                                TanyaDataAiScreen(
                                                    messages = uiState.analystMessages,
                                                    isAnalyzing = uiState.isAnalystBusy,
                                                    progressLabel = uiState.analystProgressLabel,
                                                    syncMeta = syncMeta,
                                                    contextFilter = uiState.analystFilter,
                                                    manifest = analystManifest,
                                                    warehouses = warehouseNames,
                                                    totalProductsCount = items.size,
                                                    openPoCount = openPoCount,
                                                    onSendQuestion = { vm.askAiAssistant(it) },
                                                    onUpdateFilter = { vm.updateAnalystFilter(it) },
                                                    onClearChat = { vm.clearAnalystChat() },
                                                    onOpenAiSettings = { vm.navigateTo(AppDestination.SETTINGS) },
                                                    onOpenPoCart = { card -> vm.openPoCartFromAnalystCard(card) },
                                                    onOpenOpnameDetail = { vm.navigateTo(AppDestination.STOCK_OPNAME) },
                                                    onExportCsv = { card -> vm.exportAnalystCardCsv(context, card) },
                                                    onBack = { vm.closeAiAssistant() }
                                                )
                                            }

                                            AppDestination.PDF_REPORTS -> PdfReportsCenterScreen(
                                                filter = uiState.reportFilter,
                                                items = items,
                                                sales = sales,
                                                onUpdateFilter = { vm.updateReportFilter(it) },
                                                onResetFilter = { vm.resetReportFilter() },
                                                onNotify = { vm.showToast(it) },
                                                onBack = { vm.navigateBackToMore() },
                                                onFetchServerPdf = { f -> vm.fetchServerReportPdf(context, f) }
                                            )

                                            AppDestination.DOCUMENT_PDF_PREVIEW -> {
                                                val payload = uiState.documentPdfPayload
                                                if (payload == null) {
                                                    LaunchedEffect(Unit) { vm.closeDocumentPdfPreview() }
                                                } else {
                                                    DocumentPdfPreviewScreen(
                                                        payload = payload,
                                                        onLoadPdfFile = { vm.loadDocumentPdfFile(context, payload) },
                                                        onNotify = { vm.showToast(it) },
                                                        onBack = { vm.closeDocumentPdfPreview() }
                                                    )
                                                }
                                            }

                                            AppDestination.MASTER_EDITOR -> {
                                                val session = uiState.activeMasterEditor
                                                if (session == null) {
                                                    LaunchedEffect(Unit) { vm.navigateTo(AppDestination.MASTER) }
                                                } else {
                                                    MasterEditorScreen(
                                                        session = session,
                                                        uiState = uiState,
                                                        viewModel = vm,
                                                        items = items,
                                                        customers = customers,
                                                        suppliers = suppliers,
                                                        employees = employees
                                                    )
                                                }
                                            }

                                            AppDestination.PURCHASE_EDITOR -> PurchaseOrderEditorScreen(
                                                uiState = uiState,
                                                viewModel = vm,
                                                items = items,
                                                suppliers = suppliers,
                                                employees = employees,
                                                allowPoMode = uiState.purchaseEditorOriginDestination != AppDestination.PURCHASING ||
                                                    uiState.purchaseDraftSession?.receiveImmediately == false
                                            )

                                            AppDestination.DIRECT_PURCHASE_PICKER -> {
                                                val activeDraft = uiState.activeGoodsReceiptDraft
                                                val existingSelection = remember(activeDraft?.draftId, activeDraft?.lines) {
                                                    activeDraft?.lines
                                                        ?.mapNotNull { line ->
                                                            val id = line.matchedItemId?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                                                            if (line.isRemovedFromPo || line.qty <= 0) null else id to line.qty
                                                        }
                                                        ?.toMap()
                                                        .orEmpty()
                                                }
                                                val existingSupplier = activeDraft?.supplier?.effectiveName
                                                    ?.takeIf { it.isNotBlank() } ?: "Semua"
                                                val pickerOriginLabel = when {
                                                    activeDraft?.source == com.example.data.ai.GoodsReceiptSource.PO && activeDraft.poNumber.isNotBlank() ->
                                                        "Tambah barang susulan ke Keranjang PO ${activeDraft.poNumber}"
                                                    activeDraft != null && activeDraft.lines.isNotEmpty() ->
                                                        "${activeDraft.activeLines.size} item aktif di keranjang • ubah/tambah barang"
                                                    else -> null
                                                }
                                                DirectPurchaseCatalogPickerScreen(
                                                    items = items,
                                                    suppliers = suppliers,
                                                    initialSelection = existingSelection,
                                                    initialSupplierFilter = existingSupplier,
                                                    isAppendingToDraft = activeDraft != null && activeDraft.lines.isNotEmpty(),
                                                    originLabel = pickerOriginLabel,
                                                    onBack = { vm.backFromDirectPurchasePicker() },
                                                    onProceed = { picked, preferredSupplier ->
                                                        vm.applyCatalogSelectionToDraft(
                                                            selectedItems = picked,
                                                            preferredSupplier = preferredSupplier
                                                        )
                                                    }
                                                )
                                            }

                                            AppDestination.GOODS_RECEIPT_EDITOR -> {
                                                val committedReceipt = uiState.lastCommittedReceipt
                                                val draft = uiState.activeGoodsReceiptDraft
                                                when {
                                                    committedReceipt != null -> {
                                                        com.example.ui.screens.PurchaseReceiptSuccessScreen(
                                                            receipt = committedReceipt,
                                                            onPrintPdf = {
                                                                vm.openPurchasePdfPreview(committedReceipt.poSnapshot)
                                                            },
                                                            onShareWhatsApp = {
                                                                com.example.ui.screens.sharePurchaseReceiptToWhatsApp(
                                                                    context = context,
                                                                    receipt = committedReceipt,
                                                                    onError = { msg -> vm.showToast(msg, isWarning = true) }
                                                                )
                                                            },
                                                            onNewTransaction = {
                                                                vm.startNewPurchaseAfterReceipt()
                                                            },
                                                            onClose = {
                                                                vm.dismissCommittedReceipt()
                                                            }
                                                        )
                                                    }
                                                    draft == null -> {
                                                        LaunchedEffect(Unit) { vm.navigateTo(AppDestination.PURCHASING) }
                                                    }
                                                    else -> {
                                                        GoodsReceiptEditorScreen(
                                                            draft = draft,
                                                            uiState = uiState,
                                                            preferences = prefs,
                                                            viewModel = vm,
                                                            items = items,
                                                            suppliers = suppliers
                                                        )
                                                    }
                                                }
                                            }

                                            AppDestination.ADMIN -> AdminScreen(
                                                state = opState,
                                                rbac = rbac,
                                                employees = employees,
                                                onLoadUsers = { vm.operational.loadAdminUsers() },
                                                onSaveUser = { req, done -> vm.operational.saveAdminUser(req, done) },
                                                onDeactivateUser = { u, done -> vm.operational.deactivateAdminUser(u, done) },
                                                onFetchUserMenus = { u -> vm.operational.fetchUserMenus(u) },
                                                onSaveUserMenus = { u, list, done ->
                                                    vm.operational.saveUserMenus(u, list, done)
                                                },
                                                onLoadStoreSettings = { vm.operational.loadStoreSettings() },
                                                onSaveStoreSettings = { vm.operational.saveStoreSettings(it) },
                                                onOpenFullSystemSettings = { vm.openSettingsOnSystemTab() },
                                                onLoadAuditLogs = { q, p, desc -> vm.operational.loadAuditLogs(q, p, desc) },
                                                onLoadBackups = { vm.operational.loadBackups() },
                                                onRunBackup = { vm.operational.runBackup() },
                                                onClosePeriod = { k, done -> vm.operational.closePeriod(k, done) },
                                                onRecalcKartuStok = { done -> vm.operational.recalcKartuStok(done) },
                                                onRequestResetCache = { vm.openSheet(ActiveSheet.ResetCacheConfirm) },
                                                onLoadExcelMetadata = { force -> vm.operational.loadExcelMetadata(force) },
                                                onSelectExcelFormat = { vm.operational.setExcelFormat(it) },
                                                onSetExcelExportAllSheets = { vm.operational.setExcelExportAllSheets(it) },
                                                onToggleExcelExportSheet = { vm.operational.toggleExcelExportSheet(it) },
                                                onSetExcelIncludeInactive = { vm.operational.setExcelIncludeInactive(it) },
                                                onDownloadExcel = { kind -> vm.operational.downloadExcel(context, kind) },
                                                onSelectExcelImportUri = { uri -> vm.operational.selectExcelImportFile(context, uri) },
                                                onClearExcelImportFile = { vm.operational.clearExcelImportFile(context) },
                                                onSetExcelImportAllSheets = { vm.operational.setExcelImportAllSheets(it) },
                                                onToggleExcelImportSheet = { vm.operational.toggleExcelImportSheet(it) },
                                                onSetExcelUpdateExisting = { vm.operational.setExcelUpdateExisting(it) },
                                                onSetExcelUpdateStock = { vm.operational.setExcelUpdateStock(it) },
                                                onRunExcelDryRun = { vm.operational.runExcelDryRunImport() },
                                                onCommitExcelImport = { vm.operational.commitExcelImport(context) },
                                                onNotify = { msg, warn -> vm.showToast(msg, isWarning = warn) },
                                                onBack = { vm.navigateBackToMore() }
                                            )

                                            AppDestination.SETTINGS -> SettingsScreen(
                                                prefs = prefs,
                                                initialTabIndex = uiState.settingsInitialTab,
                                                onConsumedInitialTab = { vm.resetSettingsInitialTab() },
                                                onSelectTheme = { vm.setThemePreference(it) },
                                                onSelectLanguage = { vm.setLanguage(it) },
                                                onToggleHighContrast = { vm.toggleHighContrast() },
                                                onSelectSurface = { vm.setSurfaceMode(it) },
                                                onSelectOpnameMode = { vm.setStockOpnameMode(it) },
                                                onSaveServerUrl = { vm.saveServerUrl(it) },
                                                onSaveAiConfig = { base, key, model -> vm.saveAiProviderConfig(base, key, model) },
                                                onSaveTavilyApiKey = { tvKey -> vm.saveTavilyApiKey(tvKey) },
                                                onCheckSumopodBalance = { base, key, model -> vm.checkSumopodBalance(base, key, model) },
                                                onSavePrinterSettings = { vm.savePrinterSettings(it) },
                                                serverStoreSettings = opState.storeSettings,
                                                isStoreSettingsLoading = opState.isStoreSettingsLoading,
                                                isStoreSettingsSaving = opState.isSubmitting,
                                                canEditStoreSettings = rbac.canStoreSettings,
                                                onLoadStoreSettings = { vm.operational.loadStoreSettings() },
                                                onSaveStoreSettings = { vm.operational.saveStoreSettings(it) },
                                                onNotify = { vm.showToast(it) },
                                                onBack = { vm.navigateBackToMore() }
                                            )

                                            AppDestination.ABOUT -> AboutScreen(
                                                onNotify = { vm.showToast(it) },
                                                onBack = { vm.navigateBackToMore() }
                                            )
                                        }
                                    }

                                    // Master Floating Action Button (+) with Fluent icon
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = showMasterFab,
                                        enter = fadeIn() + slideInVertically { it / 2 },
                                        exit = fadeOut() + slideOutVertically { it / 2 },
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(end = 16.dp, bottom = 16.dp)
                                            .then(if (useRail) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
                                    ) {
                                        FloatingActionButton(
                                            onClick = {
                                                when (uiState.masterTab) {
                                                    MasterTab.ITEMS -> vm.openMasterEditorForItem(null)
                                                    MasterTab.CUSTOMERS -> vm.openMasterEditorForCustomer(null)
                                                    MasterTab.SUPPLIERS -> vm.openMasterEditorForSupplier(null)
                                                    MasterTab.EMPLOYEES -> vm.openMasterEditorForEmployee(null)
                                                }
                                            },
                                            containerColor = FluentBlue,
                                            contentColor = Color.White,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.testTag("master_fab")
                                        ) {
                                            FluentIcon(
                                                resId = FluentIcons.Add,
                                                contentDescription = stringResource(R.string.cd_add),
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }

                                    // Beranda Floating AI Assistant Button (hanya tampil di Beranda)
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = showHomeAiFab,
                                        enter = fadeIn() + slideInVertically { it / 2 },
                                        exit = fadeOut() + slideOutVertically { it / 2 },
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(end = 16.dp, bottom = 16.dp)
                                            .then(if (useRail) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
                                    ) {
                                        FloatingActionButton(
                                            onClick = { showHomeAiPopup = true },
                                            containerColor = FluentBlue,
                                            contentColor = Color.White,
                                            shape = RoundedCornerShape(16.dp),
                                            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                                            modifier = Modifier.testTag("home_ai_fab")
                                        ) {
                                            Box(
                                                modifier = Modifier.size(30.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                FluentIcon(
                                                    resId = FluentIcons.BotSparkleFilled,
                                                    contentDescription = "Buka Asisten AI",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(26.dp)
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(FluentEmeraldOnlineDot)
                                                        .border(1.5.dp, FluentBlue, CircleShape)
                                                )
                                            }
                                        }
                                    }

                                    // Purchasing Floating Action Button: menu cepat (Scan Struk AI / Beli Langsung Manual)
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = showPurchasingFab,
                                        enter = fadeIn() + slideInVertically { it / 2 },
                                        exit = fadeOut() + slideOutVertically { it / 2 },
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(end = 16.dp, bottom = 16.dp)
                                            .then(if (useRail) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
                                    ) {
                                        FloatingActionButton(
                                            onClick = { showPurchasingActionMenu = true },
                                            containerColor = FluentBlue,
                                            contentColor = Color.White,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.testTag("purchasing_fab")
                                        ) {
                                            FluentIcon(
                                                resId = FluentIcons.Add,
                                                contentDescription = "Tambah Pembelian",
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        if (showPurchasingActionMenu) {
                                            AddPurchaseActionSheet(
                                                onDismiss = { showPurchasingActionMenu = false },
                                                onSelectAiReceipt = { vm.openDirectReceiptAiDrawer() },
                                                onSelectDirectManual = { vm.openDirectManualFormEntry() },
                                                onSelectCreatePo = {
                                                    vm.openPurchaseEditor(defaultReceiveImmediately = false)
                                                }
                                            )
                                        }
                                    }

                                    // Floating Pill Bar Keranjang saat tambah cepat satu ketukan di Katalog Produk Utama
                                    val activeCartForPill = uiState.activeGoodsReceiptDraft
                                    val activeCartLines = remember(activeCartForPill?.lines) {
                                        activeCartForPill?.activeLines.orEmpty()
                                    }
                                    val activeCartQty = remember(activeCartLines) {
                                        activeCartLines.sumOf { it.qty.coerceAtLeast(0) }
                                    }
                                    val activeCartSubtotal = remember(activeCartForPill?.lines, activeCartForPill?.discount, activeCartForPill?.otherCost) {
                                        activeCartForPill?.grandTotalFor(com.example.data.ai.ReceiptMode.ACTUAL) ?: 0L
                                    }
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = isPickingCartItems && activeCartLines.isNotEmpty(),
                                        enter = fadeIn() + slideInVertically { it },
                                        exit = fadeOut() + slideOutVertically { it },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .windowInsetsPadding(WindowInsets.navigationBars)
                                            .padding(horizontal = 16.dp, vertical = 14.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(28.dp),
                                            color = FluentTheme.colors.accentBlue,
                                            shadowElevation = 10.dp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(28.dp))
                                                .clickable { vm.returnFromMainCatalogToPurchaseCart() }
                                                .testTag("master_cart_pill_btn")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    FluentIcon(
                                                        resId = FluentIcons.CartFilled,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Text(
                                                        text = "${activeCartLines.size} Item ($activeCartQty qty) • ${com.example.ui.FormatUtils.formatRupiah(activeCartSubtotal)}",
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White,
                                                        maxLines = 1,
                                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                                    )
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(
                                                        text = "Keranjang",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White
                                                    )
                                                    FluentIcon(
                                                        resId = FluentIcons.ChevronRight,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Bar konfirmasi khusus saat memilih multi-produk di Master untuk Draft Pembelian
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = isPickingDraftItems,
                                        enter = fadeIn() + slideInVertically { it },
                                        exit = fadeOut() + slideOutVertically { it },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(horizontal = 14.dp, vertical = 14.dp)
                                            .then(if (useRail) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
                                    ) {
                                        FloatingDraftPickerCommandBar(
                                            selectedCount = uiState.selectedItemIds.size,
                                            isDirectBuy = uiState.purchaseDraftSession?.receiveImmediately ?: true,
                                            onCancel = { vm.cancelPickingItemsForPurchaseDraft() },
                                            onConfirm = { vm.applyPickedMasterItemsToPurchaseDraft() }
                                        )
                                    }

                                    // WinUI 3 Floating Command Bar (Contextual Multi-Select semua tab Master)
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = showBulkBar,
                                        enter = fadeIn() + slideInVertically { it },
                                        exit = fadeOut() + slideOutVertically { it },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(horizontal = 14.dp, vertical = 14.dp)
                                            .then(if (useRail) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
                                    ) {
                                        val selectedCount = uiState.activeMasterSelectedCount
                                        FloatingBulkCommandBar(
                                            tab = uiState.masterTab,
                                            count = selectedCount,
                                            onItemPriceTag = { vm.openSheet(ActiveSheet.BulkAction(BulkActionType.PRICETAG)) },
                                            onItemBarcode = { vm.openSheet(ActiveSheet.BulkAction(BulkActionType.BARCODE)) },
                                            onItemBundle = { vm.openSheet(ActiveSheet.BulkBundleCreate) },
                                            onItemPrice = { vm.openSheet(ActiveSheet.BulkAction(BulkActionType.PRICING)) },
                                            onItemAttributes = { vm.openSheet(ActiveSheet.BulkAction(BulkActionType.ATTRIBUTES)) },
                                            onItemCreatePo = { vm.requestMassPoFromSelection() },
                                            onCustomerMemberCards = {
                                                vm.printMemberCardsPdf(context, uiState.selectedCustomerIds.toList())
                                            },
                                            onCustomerOptions = { vm.openSheet(ActiveSheet.CustomerBulkOptions) },
                                            onCustomerExtendExpired = {
                                                vm.openSheet(
                                                    ActiveSheet.CustomerExtendExpired(
                                                        codes = uiState.selectedCustomerIds.toList(),
                                                        targetLabel = "$selectedCount pelanggan"
                                                    )
                                                )
                                            },
                                            onCustomerResetPoints = {
                                                vm.operational.requireSupervisorOrRun(
                                                    isAdmin = rbac.isUnrestricted,
                                                    actionLabel = "Reset Poin Pelanggan",
                                                    description = "Perlu persetujuan atasan untuk mengatur ulang poin $selectedCount pelanggan."
                                                ) {
                                                    vm.openSheet(
                                                        ActiveSheet.ResetPointsConfirm(
                                                            isEmployee = false,
                                                            codes = uiState.selectedCustomerIds.toList(),
                                                            targetLabel = "$selectedCount pelanggan"
                                                        )
                                                    )
                                                }
                                            },
                                            onSupplierOptions = { vm.openSheet(ActiveSheet.SupplierBulkOptions) },
                                            onEmployeeOptions = { vm.openSheet(ActiveSheet.EmployeeBulkOptions) },
                                            onEmployeeResetPoints = {
                                                vm.operational.requireSupervisorOrRun(
                                                    isAdmin = rbac.isUnrestricted,
                                                    actionLabel = "Reset Poin Karyawan",
                                                    description = "Perlu persetujuan atasan untuk mengatur ulang poin $selectedCount karyawan."
                                                ) {
                                                    vm.openSheet(
                                                        ActiveSheet.ResetPointsConfirm(
                                                            isEmployee = true,
                                                            codes = uiState.selectedEmployeeIds.toList(),
                                                            targetLabel = "$selectedCount karyawan"
                                                        )
                                                    )
                                                }
                                            },
                                            onBulkActivate = { vm.bulkSetMasterActiveStatus(uiState.masterTab, isActive = true) },
                                            onBulkDeactivate = {
                                                vm.openSheet(ActiveSheet.BulkDeactivateConfirm(uiState.masterTab, selectedCount))
                                            },
                                            onBulkExport = {
                                                if (uiState.masterTab == MasterTab.EMPLOYEES) {
                                                    vm.exportSelectedMasterCsv(context, MasterTab.EMPLOYEES)
                                                } else {
                                                    vm.openSheet(ActiveSheet.BulkExportPicker(uiState.masterTab))
                                                }
                                            },
                                            onBulkDelete = {
                                                vm.operational.requireSupervisorOrRun(
                                                    isAdmin = rbac.isUnrestricted,
                                                    actionLabel = "Hapus Data Master",
                                                    description = "Perlu persetujuan atasan untuk menghapus $selectedCount data."
                                                ) {
                                                    vm.openSheet(ActiveSheet.BulkDeleteConfirm(uiState.masterTab, selectedCount))
                                                }
                                            }
                                        )
                                    }

                                    // Floating Bulk Command Bar — Penjualan (Ekspor CSV)
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = showSalesBulkBar,
                                        enter = fadeIn() + slideInVertically { it },
                                        exit = fadeOut() + slideOutVertically { it },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(horizontal = 14.dp, vertical = 14.dp)
                                            .then(if (useRail) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
                                    ) {
                                        val selectedIds = uiState.selectedSalesIds
                                        FloatingSalesBulkCommandBar(
                                            count = selectedIds.size,
                                            onExportCsv = {
                                                when (uiState.salesTab) {
                                                    SalesTab.RETURNS -> {
                                                        val rows = saleReturns.filter { it.id in selectedIds }.map {
                                                            listOf(it.id, it.refNumber, it.partyName, it.dateIso, it.reason, it.total.toString(), it.status)
                                                        }
                                                        TransactionExporter.exportAndShareCsv(
                                                            context = context,
                                                            fileBaseName = "Retur_Penjualan_${rows.size}",
                                                            headers = listOf("No Retur", "Ref Nota", "Pelanggan", "Tanggal", "Alasan", "Total", "Status"),
                                                            rows = rows
                                                        )
                                                    }
                                                    else -> {
                                                        val rows = sales.filter { it.id in selectedIds }.map {
                                                            listOf(it.id, it.dateIso, it.customer, it.cashier, it.method, it.total.toString(), it.paidAmount.toString(), it.remainingBalance.toString(), it.status)
                                                        }
                                                        TransactionExporter.exportAndShareCsv(
                                                            context = context,
                                                            fileBaseName = "Penjualan_${rows.size}",
                                                            headers = listOf("No Nota", "Tanggal", "Pelanggan", "Kasir", "Metode", "Total", "Dibayar", "Sisa Piutang", "Status"),
                                                            rows = rows
                                                        )
                                                    }
                                                }
                                                vm.clearSalesSelection()
                                                vm.showToast("Ekspor CSV ${selectedIds.size} transaksi penjualan selesai.")
                                            },
                                            onClear = { vm.clearSalesSelection() }
                                        )
                                    }

                                    // Floating Bulk Command Bar — Pembelian (Terima PO, Ekspor CSV, Hapus PO)
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = showPoBulkBar,
                                        enter = fadeIn() + slideInVertically { it },
                                        exit = fadeOut() + slideOutVertically { it },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(horizontal = 14.dp, vertical = 14.dp)
                                            .then(if (useRail) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
                                    ) {
                                        val selectedIds = uiState.selectedPoIds
                                        val showPoActions = uiState.purchasingTab == PurchasingTab.RECEIPTS_PO
                                        FloatingPurchasingBulkCommandBar(
                                            count = selectedIds.size,
                                            showPoActions = showPoActions,
                                            onBulkReceive = { vm.requestBulkReceiveSelectedPos() },
                                            onExportCsv = {
                                                when (uiState.purchasingTab) {
                                                    PurchasingTab.RETURNS -> {
                                                        val rows = purchaseReturns.filter { it.id in selectedIds }.map {
                                                            listOf(it.id, it.refNumber, it.partyName, it.dateIso, it.reason, it.total.toString(), it.status)
                                                        }
                                                        TransactionExporter.exportAndShareCsv(
                                                            context = context,
                                                            fileBaseName = "Retur_Pembelian_${rows.size}",
                                                            headers = listOf("No Retur", "Ref PO", "Pemasok", "Tanggal", "Alasan", "Total", "Status"),
                                                            rows = rows
                                                        )
                                                    }
                                                    else -> {
                                                        val rows = purchaseOrders.filter { it.poNumber in selectedIds }.map {
                                                            listOf(it.poNumber, it.dateIso, it.supplier, it.warehouse, it.paymentMethod, it.total.toString(), it.paidAmount.toString(), it.remainingDebt.toString(), it.status)
                                                        }
                                                        TransactionExporter.exportAndShareCsv(
                                                            context = context,
                                                            fileBaseName = "Pembelian_PO_${rows.size}",
                                                            headers = listOf("No PO", "Tanggal", "Pemasok", "Gudang", "Cara Bayar", "Total", "Dibayar", "Sisa Hutang", "Status"),
                                                            rows = rows
                                                        )
                                                    }
                                                }
                                                vm.clearPoSelection()
                                                vm.showToast("Ekspor CSV ${selectedIds.size} dokumen pembelian selesai.")
                                            },
                                            onBulkDelete = { vm.requestBulkDeleteSelectedPendingPos() }
                                        )
                                    }
                                }
                            }

                            if (!useRail && !isImmersivePdf && !isPickingCartItems) {
                                FluentBottomNavBar(
                                    items = navItems,
                                    activeDestination = activeNav,
                                    onSelect = { vm.navigateTo(it) }
                                )
                            }
                        }
                    }
                }
            }

            if (showHomeAiPopup) {
                HomeAiQuickAskSheet(
                    onDismiss = { showHomeAiPopup = false },
                    onStartNewChatWithQuestion = { question ->
                        showHomeAiPopup = false
                        vm.openAiAssistant(initialPrompt = question, startNewConversation = true)
                    }
                )
            }

            FilterDrawerHost(viewModel = vm)

            BackOfficeSheetHost(
                sheet = uiState.activeSheet,
                selectedCount = uiState.activeMasterSelectedCount,
                labelSize = prefs.labelSize,
                printerDpi = prefs.printerDpi,
                viewModel = vm
            )

            opState.supervisorPrompt?.let { prompt ->
                SupervisorOverrideDialog(
                    prompt = prompt,
                    isVerifying = opState.isVerifyingSupervisor,
                    errorMessage = opState.supervisorError,
                    onDismiss = { vm.operational.dismissSupervisorPrompt() },
                    onSubmit = { usrId, pwd -> vm.operational.submitSupervisorVerification(usrId, pwd) }
                )
            }

            if (showGiroSheet) {
                GiroListAndEditSheet(
                    giros = bilyetGiros,
                    isSubmitting = opState.isSubmitting,
                    onUpdateGiro = { noBg, req, updated, done ->
                        vm.updateBilyetGiro(noBg, req, updated, done)
                    },
                    onDismiss = { showGiroSheet = false }
                )
            }

            if (showConsignmentSheet) {
                ConsignmentSheet(
                    rows = opState.p2.consignments,
                    isLoading = opState.p2.isConsignmentsLoading,
                    error = opState.p2.consignmentError,
                    supplierFilter = opState.p2.consignmentSupplierFilter,
                    isSubmitting = opState.isSubmitting,
                    onLoad = { supplier -> vm.operational.loadConsignments(supplier) },
                    onSettle = { req, done -> vm.operational.settleConsignment(req, done) },
                    onDismiss = { showConsignmentSheet = false }
                )
            }

            if (showGranularReportsSheet) {
                GranularReportsSheet(
                    p2State = opState.p2,
                    catalogItems = items,
                    onLoadCommission = { f, t -> vm.operational.loadSalesmanCommissionReport(f, t) },
                    onLoadRedemptions = { f, t -> vm.operational.loadLoyaltyRedemptionsReport(f, t) },
                    onLoadItemHistory = { code, lim -> vm.operational.loadItemHistoryReport(code, lim) },
                    onLoadServiceOrders = { f, t, st -> vm.operational.loadServiceOrdersReport(f, t, st) },
                    onDismiss = { showGranularReportsSheet = false }
                )
            }

            uiState.pendingCartReplacement?.let { pending ->
                val activeCount = uiState.activeGoodsReceiptDraft?.activeLines?.size ?: 0
                val targetLabel = when (pending) {
                    is PendingCartReplacement.Po -> "PO ${pending.po.poNumber}"
                    is PendingCartReplacement.AiReceipt -> "Scan Nota AI"
                }
                ReplaceCartDraftDrawer(
                    activeCount = activeCount,
                    targetLabel = targetLabel,
                    onSaveAndReplace = { vm.confirmReplaceCart(saveCurrentDraft = true) },
                    onDiscardAndReplace = { vm.confirmReplaceCart(saveCurrentDraft = false) },
                    onDismiss = { vm.dismissReplaceCart() }
                )
            }

            if (uiState.isPreparingCart) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f))
                        .clickable(enabled = false, onClick = {})
                        .testTag("preparing_cart_overlay"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 8.dp,
                        border = BorderStroke(0.75.dp, FluentTheme.colors.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.5.dp,
                                color = FluentBlue
                            )
                            Text(
                                text = "Menyiapkan barang ke Cart...",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        val snackbarBottomPadding = when {
            !uiState.isAuthenticated -> 20.dp
            uiState.destination == AppDestination.PDF_REPORTS ||
                uiState.destination == AppDestination.DOCUMENT_PDF_PREVIEW -> 76.dp
            uiState.destination == AppDestination.MASTER -> 152.dp
            uiState.destination == AppDestination.SALES && uiState.isSalesSelectionMode -> 152.dp
            uiState.destination == AppDestination.PURCHASING && uiState.isPoSelectionMode -> 152.dp
            else -> 82.dp
        }
        FluentSnackbarHost(
            snackbar = uiState.snackbar,
            onDismiss = { vm.dismissSnackbar() },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 560.dp)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 14.dp, end = 14.dp, bottom = snackbarBottomPadding)
        )
    }
}

@Composable
private fun FluentTopAppBar(
    destination: AppDestination,
    userInitials: String = "AD",
    onBack: () -> Unit,
    onSync: () -> Unit,
    onProfile: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val colors = FluentTheme.colors
    var spinTarget by remember { mutableFloatStateOf(0f) }
    val syncRotation by animateFloatAsState(
        targetValue = spinTarget,
        animationSpec = tween(600),
        label = "syncSpin"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.acrylicBarBackground,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = if (destination.isSubView) 4.dp else 16.dp, end = 10.dp, top = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (destination.isSubView) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("topbar_back_button")) {
                            FluentIcon(
                                resId = FluentIcons.ChevronLeft,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    } else {
                        FluentLogoBadge(size = 34.dp, cornerRadius = 8.dp)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = destination.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = destination.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            spinTarget += 360f
                            onSync()
                        },
                        modifier = Modifier.testTag("topbar_sync_button")
                    ) {
                        FluentIcon(
                            resId = FluentIcons.ArrowSync,
                            contentDescription = stringResource(R.string.cd_sync),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp).rotate(syncRotation)
                        )
                    }
                    if (trailingAction != null) {
                        trailingAction()
                    } else {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onProfile)
                                .testTag("topbar_profile_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            FluentPersonaAvatar(initials = userInitials, size = 34.dp, showPresence = true)
                        }
                    }
                }
            }
            HorizontalDivider(color = colors.dividerColor)
        }
    }
}

@Composable
private fun FluentBottomNavBar(
    items: List<BottomNavSpec>,
    activeDestination: AppDestination,
    onSelect: (AppDestination) -> Unit
) {
    val colors = FluentTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.acrylicBarBackground,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
            HorizontalDivider(color = colors.dividerColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { nav ->
                    val selected = nav.destination == activeDestination
                    val tint = if (selected) colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .semantics {
                                this.role = Role.Tab
                                this.selected = selected
                                this.stateDescription = if (selected) "Aktif" else "Tidak aktif"
                            }
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(nav.destination) }
                            .padding(vertical = 4.dp)
                            .testTag("nav_${nav.destination.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .width(46.dp)
                                .height(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) colors.navPillActiveBg else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            FluentIcon(
                                resId = if (selected) nav.activeIcon else nav.inactiveIcon,
                                contentDescription = nav.label,
                                tint = tint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = nav.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = tint,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingBulkCommandBar(
    tab: MasterTab,
    count: Int,
    onItemPriceTag: () -> Unit,
    onItemBarcode: () -> Unit,
    onItemBundle: () -> Unit,
    onItemPrice: () -> Unit,
    onItemAttributes: () -> Unit,
    onItemCreatePo: () -> Unit,
    onCustomerMemberCards: () -> Unit,
    onCustomerOptions: () -> Unit,
    onCustomerExtendExpired: () -> Unit,
    onCustomerResetPoints: () -> Unit,
    onSupplierOptions: () -> Unit,
    onEmployeeOptions: () -> Unit,
    onEmployeeResetPoints: () -> Unit,
    onBulkActivate: () -> Unit,
    onBulkDeactivate: () -> Unit,
    onBulkExport: () -> Unit,
    onBulkDelete: () -> Unit
) {
    val colors = FluentTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("bulk_command_bar"),
        shape = RoundedCornerShape(12.dp),
        color = colors.commandBarBg,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(FluentBlue),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = count.toString(),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (tab) {
                    MasterTab.ITEMS -> {
                        CommandChip("Price Tag", FluentIcons.Tag, FluentBlue, Color.White, onItemPriceTag)
                        CommandChip("Barcode", FluentIcons.BarcodeScanner, FluentBlue.copy(alpha = 0.85f), Color.White, onItemBarcode)
                        CommandChip("Paket", FluentIcons.BoxRegular, colors.commandBarChipBg, colors.commandBarContent, onItemBundle)
                        CommandChip("Harga", FluentIcons.Money, colors.commandBarChipBg, colors.commandBarContent, onItemPrice)
                        CommandChip("Edit", FluentIcons.Edit, colors.commandBarChipBg, colors.commandBarContent, onItemAttributes)
                        CommandChip("PO", FluentIcons.CartRegular, FluentEmerald.copy(alpha = 0.28f), colors.commandBarSuccessFg, onItemCreatePo)
                    }
                    MasterTab.CUSTOMERS -> {
                        CommandChip("Kartu Member", FluentIcons.Print, FluentBlue, Color.White, onCustomerMemberCards)
                        CommandChip("Opsi Member", FluentIcons.People, colors.commandBarChipBg, colors.commandBarContent, onCustomerOptions)
                        CommandChip("Perpanjang", FluentIcons.Calendar, colors.commandBarChipBg, colors.commandBarContent, onCustomerExtendExpired)
                        CommandChip("Reset Poin", FluentIcons.ArrowSync, FluentRose.copy(alpha = 0.18f), colors.commandBarDangerFg, onCustomerResetPoints)
                    }
                    MasterTab.SUPPLIERS -> {
                        CommandChip("Ubah Massal", FluentIcons.Edit, FluentBlue, Color.White, onSupplierOptions)
                    }
                    MasterTab.EMPLOYEES -> {
                        CommandChip("Ubah Massal", FluentIcons.Edit, FluentBlue, Color.White, onEmployeeOptions)
                        CommandChip("Reset Poin", FluentIcons.ArrowSync, FluentRose.copy(alpha = 0.18f), colors.commandBarDangerFg, onEmployeeResetPoints)
                    }
                }
                if (tab != MasterTab.ITEMS) {
                    CommandChip("Aktifkan", FluentIcons.CheckmarkCircleFilled, FluentEmerald.copy(alpha = 0.24f), colors.commandBarSuccessFg, onBulkActivate)
                    CommandChip("Nonaktifkan", FluentIcons.Dismiss, colors.commandBarChipBg, colors.commandBarContent, onBulkDeactivate)
                }
                CommandChip(
                    label = if (tab == MasterTab.EMPLOYEES) "Ekspor CSV" else "Ekspor",
                    iconRes = FluentIcons.Download,
                    background = colors.commandBarChipBg,
                    contentColor = colors.commandBarContent,
                    onClick = onBulkExport
                )
                CommandChip("Hapus", FluentIcons.Delete, FluentRose.copy(alpha = 0.22f), colors.commandBarDangerFg, onBulkDelete)
            }
        }
    }
}

@Composable
private fun FloatingDraftPickerCommandBar(
    selectedCount: Int,
    isDirectBuy: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    val colors = FluentTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("draft_picker_command_bar"),
        shape = RoundedCornerShape(14.dp),
        color = colors.commandBarBg,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (selectedCount > 0) FluentBlue else colors.commandBarChipBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = selectedCount.toString(),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isDirectBuy) "Draft Beli Langsung" else "Draft Rencana PO",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (selectedCount > 0) "$selectedCount produk dipilih" else "Centang produk lalu masukkan",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            CommandChip(
                label = "Batal",
                iconRes = FluentIcons.Dismiss,
                background = colors.commandBarChipBg,
                contentColor = colors.commandBarContent,
                onClick = onCancel
            )
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = selectedCount > 0, role = Role.Button, onClick = onConfirm)
                    .testTag("draft_picker_confirm_btn"),
                shape = RoundedCornerShape(8.dp),
                color = if (selectedCount > 0) FluentEmerald else colors.commandBarChipBg.copy(alpha = 0.5f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    FluentIcon(
                        resId = FluentIcons.Checkmark,
                        tint = if (selectedCount > 0) Color.White else Color.White.copy(alpha = 0.5f),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Ke Draft",
                        color = if (selectedCount > 0) Color.White else Color.White.copy(alpha = 0.5f),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun CommandChip(
    label: String,
    @DrawableRes iconRes: Int,
    background: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = background
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            FluentIcon(resId = iconRes, tint = contentColor, modifier = Modifier.size(14.dp))
            Text(
                text = label,
                color = contentColor,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun FloatingSalesBulkCommandBar(
    count: Int,
    onExportCsv: () -> Unit,
    onClear: () -> Unit
) {
    val colors = FluentTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("sales_bulk_command_bar"),
        shape = RoundedCornerShape(12.dp),
        color = colors.commandBarBg,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(FluentBlue),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = count.toString(),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CommandChip("Ekspor CSV", FluentIcons.Download, FluentBlue, Color.White, onExportCsv)
                CommandChip("Batal Pilih", FluentIcons.Dismiss, colors.commandBarChipBg, colors.commandBarContent, onClear)
            }
        }
    }
}

@Composable
private fun FloatingPurchasingBulkCommandBar(
    count: Int,
    showPoActions: Boolean,
    onBulkReceive: () -> Unit,
    onExportCsv: () -> Unit,
    onBulkDelete: () -> Unit
) {
    val colors = FluentTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("po_bulk_command_bar"),
        shape = RoundedCornerShape(12.dp),
        color = colors.commandBarBg,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(FluentBlue),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = count.toString(),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showPoActions) {
                    CommandChip("Terima PO", FluentIcons.CheckmarkCircleFilled, FluentEmerald, Color.White, onBulkReceive)
                }
                CommandChip("Ekspor CSV", FluentIcons.Download, FluentBlue, Color.White, onExportCsv)
                if (showPoActions) {
                    CommandChip("Hapus PO", FluentIcons.Delete, FluentRose.copy(alpha = 0.22f), colors.commandBarDangerFg, onBulkDelete)
                }
            }
        }
    }
}

private fun triggerQuickAddVibration(context: Context, haptic: HapticFeedback) {
    runCatching { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    runCatching {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator?.hasVibrator() == true) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(28L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(28L)
            }
        }
    }
}
