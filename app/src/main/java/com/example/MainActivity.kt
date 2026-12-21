package com.example

import android.os.Bundle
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
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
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
import com.example.ui.ActiveSheet
import com.example.ui.AppDestination
import com.example.ui.BulkActionType
import com.example.ui.FilterDrawerType
import com.example.ui.MainViewModel
import com.example.ui.MasterTab
import com.example.ui.components.BackOfficeSheetHost
import com.example.ui.components.FilterDrawerHost
import com.example.ui.components.FluentBackdrop
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentLogoBadge
import com.example.ui.components.FluentPersonaAvatar
import com.example.ui.components.FluentSnackbarHost
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MasterScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.PdfReportsScreen
import com.example.ui.screens.PurchasingScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SalesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.BackOfficeTheme
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            val prefs by vm.preferences.collectAsStateWithLifecycle()

            BackOfficeTheme(
                darkTheme = prefs.isDarkMode,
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
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val customers by vm.customers.collectAsStateWithLifecycle()
    val suppliers by vm.suppliers.collectAsStateWithLifecycle()
    val employees by vm.employees.collectAsStateWithLifecycle()
    val sales by vm.sales.collectAsStateWithLifecycle()
    val purchaseOrders by vm.purchaseOrders.collectAsStateWithLifecycle()

    val navItems = listOf(
        BottomNavSpec(AppDestination.HOME, "Beranda", FluentIcons.HomeFilled, FluentIcons.HomeRegular),
        BottomNavSpec(AppDestination.MASTER, "Master", FluentIcons.BoxFilled, FluentIcons.BoxRegular),
        BottomNavSpec(AppDestination.SALES, "Penjualan", FluentIcons.ReceiptFilled, FluentIcons.ReceiptRegular),
        BottomNavSpec(AppDestination.PURCHASING, "Pembelian", FluentIcons.CartFilled, FluentIcons.CartRegular),
        BottomNavSpec(AppDestination.MORE, "Lainnya", FluentIcons.GridFilled, FluentIcons.GridRegular)
    )

    Box(modifier = Modifier.fillMaxSize()) {
        if (!uiState.isAuthenticated) {
            LoginScreen(
                initialServerUrl = prefs.serverUrl,
                onLogin = { url, user, pass -> vm.login(url, user, pass) }
            )
        } else {
            val activeNav = if (uiState.destination.isSubView) AppDestination.MORE else uiState.destination
            val showBulkBar = uiState.destination == AppDestination.MASTER &&
                uiState.masterTab == MasterTab.ITEMS &&
                uiState.selectedItemIds.isNotEmpty()
            val showMasterFab = uiState.destination == AppDestination.MASTER && !showBulkBar

            FluentBackdrop {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useRail) {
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
                            FluentTopAppBar(
                                destination = uiState.destination,
                                onBack = { vm.navigateBackToMore() },
                                onSync = { vm.triggerSync() },
                                onProfile = { vm.openSheet(ActiveSheet.Profile) }
                            )

                            Box(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Box(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
                                    AnimatedContent(
                                        targetState = uiState.destination,
                                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                                        label = "destination_transition"
                                    ) { dest ->
                                        when (dest) {
                                            AppDestination.HOME -> HomeScreen(
                                                showConnectionBanner = uiState.showConnectionBanner,
                                                lastSyncLabel = uiState.lastSyncLabel,
                                                items = items,
                                                purchaseOrders = purchaseOrders,
                                                isSyncing = uiState.isSyncing,
                                                onDismissBanner = { vm.dismissConnectionBanner() },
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
                                                onItemSearch = { vm.updateItemSearch(it) },
                                                onResetItemFilters = { vm.resetItemFilters() },
                                                onQuickFilterItemStock = { vm.quickFilterItemStock(it) },
                                                onQuickFilterItemConsignment = { vm.quickFilterItemConsignment() },
                                                onToggleItemSelection = { vm.toggleItemSelection(it) },
                                                onSelectAllItems = { vm.toggleSelectAllItems(it) },
                                                onEditItem = { vm.openSheet(ActiveSheet.ItemEditor(it)) },
                                                onCustomerSearch = { vm.updateCustomerSearch(it) },
                                                onCustomerMemberFilter = { vm.updateCustomerMemberFilter(it) },
                                                onResetCustomerFilters = { vm.resetCustomerFilters() },
                                                onCustomerBulkOptions = { vm.openSheet(ActiveSheet.CustomerBulkOptions) },
                                                onEditCustomer = { vm.openSheet(ActiveSheet.CustomerEditor(it)) },
                                                onSupplierSearch = { vm.updateSupplierSearch(it) },
                                                onSupplierDebt = { vm.updateSupplierDebtFilter(it) },
                                                onResetSupplierFilters = { vm.resetSupplierFilters() },
                                                onEditSupplier = { vm.openSheet(ActiveSheet.SupplierEditor(it)) },
                                                onEmployeeSearch = { vm.updateEmployeeSearch(it) },
                                                onEmployeeStatus = { vm.updateEmployeeStatusFilter(it) },
                                                onEmployeeCommission = { vm.updateEmployeeCommissionFilter(it) },
                                                onResetEmployeeFilters = { vm.resetEmployeeFilters() },
                                                onEditEmployee = { vm.openSheet(ActiveSheet.EmployeeEditor(it)) },
                                                isSyncing = uiState.isSyncing
                                            )

                                            AppDestination.SALES -> SalesScreen(
                                                uiState = uiState,
                                                sales = sales,
                                                onSearchChange = { vm.updateSalesSearch(it) },
                                                onOpenFilterDrawer = { vm.openFilterDrawer(FilterDrawerType.SALES) },
                                                onSaleClick = { vm.openSheet(ActiveSheet.SaleDetail(it)) },
                                                isSyncing = uiState.isSyncing
                                            )

                                            AppDestination.PURCHASING -> PurchasingScreen(
                                                uiState = uiState,
                                                purchaseOrders = purchaseOrders,
                                                onSearchChange = { vm.updatePoSearch(it) },
                                                onOpenFilterDrawer = { vm.openFilterDrawer(FilterDrawerType.PO) },
                                                onNewPoClick = { vm.openSheet(ActiveSheet.NewPo) },
                                                onPoClick = { vm.openSheet(ActiveSheet.PoDetail(it)) },
                                                isSyncing = uiState.isSyncing
                                            )

                                            AppDestination.MORE -> MoreScreen(
                                                onOpenModule = { vm.navigateTo(it) }
                                            )

                                            AppDestination.INVENTORY -> InventoryScreen(
                                                items = items,
                                                onSaveOpname = { vm.saveStockOpname(it) },
                                                onBack = { vm.navigateBackToMore() }
                                            )

                                            AppDestination.FINANCE -> FinanceScreen(
                                                onBack = { vm.navigateBackToMore() }
                                            )

                                            AppDestination.REPORTS -> ReportsScreen(
                                                selectedPeriod = uiState.reportPeriod,
                                                onSelectPeriod = { vm.updateReportPeriod(it) },
                                                onOpenPdfReports = { vm.navigateTo(AppDestination.PDF_REPORTS) },
                                                onBack = { vm.navigateBackToMore() }
                                            )

                                            AppDestination.PDF_REPORTS -> PdfReportsScreen(
                                                onDownload = { file -> vm.showToast("Mengunduh $file") },
                                                onBack = { vm.navigateBackToMore() }
                                            )

                                            AppDestination.ADMIN -> AdminScreen(
                                                onRequestResetCache = { vm.openSheet(ActiveSheet.ResetCacheConfirm) },
                                                onBack = { vm.navigateBackToMore() }
                                            )

                                            AppDestination.SETTINGS -> SettingsScreen(
                                                prefs = prefs,
                                                onToggleTheme = { vm.toggleDarkMode() },
                                                onToggleHighContrast = { vm.toggleHighContrast() },
                                                onToggleSurface = { vm.toggleSurfaceMode() },
                                                onSelectLabelSize = { vm.setLabelSize(it) },
                                                onSelectDpi = { vm.setPrinterDpi(it) },
                                                onTestPrint = { vm.showToast("Tes cetak label barcode dikirim ke printer.") },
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
                                                    MasterTab.ITEMS -> vm.openSheet(ActiveSheet.ItemEditor(null))
                                                    MasterTab.CUSTOMERS -> vm.openSheet(ActiveSheet.CustomerEditor(null))
                                                    MasterTab.SUPPLIERS -> vm.openSheet(ActiveSheet.SupplierEditor(null))
                                                    MasterTab.EMPLOYEES -> vm.openSheet(ActiveSheet.EmployeeEditor(null))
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

                                    // WinUI 3 Floating Command Bar (Master Items Multi-Select)
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = showBulkBar,
                                        enter = fadeIn() + slideInVertically { it },
                                        exit = fadeOut() + slideOutVertically { it },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(horizontal = 14.dp, vertical = 14.dp)
                                            .then(if (useRail) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
                                    ) {
                                        FloatingBulkCommandBar(
                                            count = uiState.selectedItemIds.size,
                                            onPrice = { vm.openSheet(ActiveSheet.BulkAction(BulkActionType.PRICING)) },
                                            onAttributes = { vm.openSheet(ActiveSheet.BulkAction(BulkActionType.ATTRIBUTES)) },
                                            onBarcode = { vm.openSheet(ActiveSheet.BulkAction(BulkActionType.BARCODE)) }
                                        )
                                    }
                                }
                            }

                            if (!useRail) {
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

            FilterDrawerHost(viewModel = vm)

            BackOfficeSheetHost(
                sheet = uiState.activeSheet,
                selectedCount = uiState.selectedItemIds.size,
                labelSize = prefs.labelSize,
                printerDpi = prefs.printerDpi,
                viewModel = vm
            )
        }

        val snackbarBottomPadding = when {
            !uiState.isAuthenticated -> 20.dp
            uiState.destination == AppDestination.MASTER &&
                uiState.masterTab == MasterTab.ITEMS &&
                uiState.selectedItemIds.isNotEmpty() -> 152.dp
            uiState.destination == AppDestination.MASTER -> 152.dp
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
    onBack: () -> Unit,
    onSync: () -> Unit,
    onProfile: () -> Unit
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
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onProfile)
                            .testTag("topbar_profile_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        FluentPersonaAvatar(initials = "AD", size = 34.dp, showPresence = true)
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
    count: Int,
    onPrice: () -> Unit,
    onAttributes: () -> Unit,
    onBarcode: () -> Unit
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
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(FluentBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Text(count.toString(), color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                Text("dipilih", color = colors.commandBarContent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                CommandChip("Harga", FluentIcons.Money, colors.commandBarChipBg, colors.commandBarContent, onPrice)
                CommandChip("Atribut", FluentIcons.Tag, colors.commandBarChipBg, colors.commandBarContent, onAttributes)
                CommandChip("Barcode", FluentIcons.BarcodeScanner, FluentBlue, Color.White, onBarcode)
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
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = background
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FluentIcon(resId = iconRes, tint = contentColor, modifier = Modifier.size(14.dp))
            Text(label, color = contentColor, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}
