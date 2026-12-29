package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MasterItemEntity
import com.example.data.SupplierEntity
import com.example.data.ai.GoodsReceiptDraft
import com.example.data.ai.GoodsReceiptLineDraft
import com.example.data.ai.GoodsReceiptSource
import com.example.data.ai.MatchStatus
import com.example.data.ai.ReceiptMode
import com.example.data.api.MasterLookupStore
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.components.DirectReceiptLineReconcileDrawer
import com.example.ui.components.FluentDatePickerSheet
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentEmptyState
import com.example.ui.components.FluentFieldLabel
import com.example.ui.components.FluentFilterChip
import com.example.ui.components.FluentFormSection
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSearchField
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentSubtleButton
import com.example.ui.components.FluentTextBox
import com.example.ui.components.FullScreenEditorTopBar
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.PricingBulkScope
import com.example.ui.components.computeRoundedSellPrice
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentTheme
import java.util.Locale
import kotlin.math.abs

enum class PurchaseCartTab(val stepNumber: Int, val label: String) {
    CART(1, "Keranjang"),
    GRN_PAYMENT(2, "Faktur & Bayar"),
    SELL_PRICE(3, "Harga Jual")
}

/**
 * Layar utama Pembelian ala sistem POS dengan 3 langkah berurutan yang jelas dan
 * seluruh daftar tervirtualisasi (LazyColumn) agar tetap mulus & bebas ANR.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseCartScreen(
    draft: GoodsReceiptDraft,
    suppliers: List<SupplierEntity>,
    warehouseOptions: List<String>,
    isBusy: Boolean,
    catalogItems: List<MasterItemEntity> = emptyList(),
    submitStepLabel: String? = null,
    submitError: String? = null,
    initialTab: PurchaseCartTab = PurchaseCartTab.CART,
    onDraftChange: (GoodsReceiptDraft) -> Unit,
    onOpenCatalogPicker: () -> Unit,
    onOpenAiScanner: () -> Unit,
    onAddSupplier: (() -> Unit)? = null,
    onSaveDraftAndExit: (() -> Unit)? = null,
    onRequestExit: () -> Unit,
    onSubmit: (GoodsReceiptDraft) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias

    var activeTab by remember(draft.draftId) { mutableStateOf(initialTab) }
    var formError by remember(draft.draftId) { mutableStateOf<String?>(null) }
    var showSupplierSheet by remember { mutableStateOf(false) }
    var editingLineId by remember(draft.draftId) { mutableStateOf<String?>(null) }
    var reconcilingLineId by remember(draft.draftId) { mutableStateOf<String?>(null) }
    var showClearCartDialog by remember { mutableStateOf(false) }

    val activeLines = remember(draft.lines) { draft.activeLines }
    val activeQtySum = remember(activeLines) { activeLines.sumOf { it.qty.coerceAtLeast(0) } }
    val grandTotal = remember(draft.lines, draft.discount, draft.otherCost) {
        draft.grandTotalFor(ReceiptMode.ACTUAL)
    }

    val resolvedWarehouses = remember(warehouseOptions, draft.warehouse) {
        (listOf(draft.warehouse) + warehouseOptions).filter { it.isNotBlank() }.distinct()
    }

    val handleBackStep: () -> Unit = {
        formError = null
        when (activeTab) {
            PurchaseCartTab.SELL_PRICE -> activeTab = PurchaseCartTab.GRN_PAYMENT
            PurchaseCartTab.GRN_PAYMENT -> activeTab = PurchaseCartTab.CART
            PurchaseCartTab.CART -> onRequestExit()
        }
    }

    BackHandler(enabled = !isBusy, onBack = handleBackStep)

    val validateBeforeAdvance: () -> Boolean = {
        when {
            draft.activeLines.none { it.qty > 0 } -> {
                formError = "Masukkan minimal 1 barang aktif ke Cart terlebih dahulu."
                activeTab = PurchaseCartTab.CART
                false
            }
            draft.supplier.effectiveName.isBlank() -> {
                formError = "Pilih pemasok terlebih dahulu."
                false
            }
            else -> {
                formError = null
                true
            }
        }
    }

    if (showSupplierSheet) {
        CartSupplierPickerSheet(
            currentName = draft.supplier.effectiveName,
            suppliers = suppliers,
            onDismiss = { showSupplierSheet = false },
            onSelectExisting = { sup ->
                onDraftChange(
                    draft.copy(
                        supplier = draft.supplier.copy(
                            matchStatus = MatchStatus.MATCHED,
                            matchedSupplierId = sup.id,
                            matchedSupplierName = sup.name,
                            stagingName = sup.name,
                            createNewMaster = false
                        )
                    )
                )
                formError = null
                showSupplierSheet = false
            },
            onCreateCustom = { newName ->
                onDraftChange(
                    draft.copy(
                        supplier = draft.supplier.copy(
                            matchStatus = MatchStatus.NEW,
                            matchedSupplierId = null,
                            matchedSupplierName = newName,
                            stagingName = newName,
                            createNewMaster = true
                        )
                    )
                )
                formError = null
                showSupplierSheet = false
            }
        )
    }

    val topTitle = when (draft.source) {
        GoodsReceiptSource.PO -> "Keranjang • ${draft.poNumber.ifBlank { "PO" }}"
        GoodsReceiptSource.DIRECT_RECEIPT_AI -> "Keranjang • Hasil AI"
        GoodsReceiptSource.DIRECT_MANUAL -> "Keranjang Belanja (${activeLines.size})"
    }
    val topSubtitle = "${draft.supplier.effectiveName.ifBlank { "Pemasok belum dipilih" }} • ${activeLines.size} barang ($activeQtySum qty)"

    val editingLine = remember(draft.lines, editingLineId) {
        draft.lines.firstOrNull { it.lineId == editingLineId }
    }
    if (editingLine != null) {
        val isPoLine = draft.source == GoodsReceiptSource.PO && editingLine.orderedQty != null
        CartItemQuickEditSheet(
            line = editingLine,
            canSoftRemove = isPoLine,
            canReconcileCatalog = catalogItems.isNotEmpty(),
            onDismiss = { editingLineId = null },
            onOpenReconcile = {
                editingLineId = null
                reconcilingLineId = editingLine.lineId
            },
            onSave = { updated ->
                val next = draft.lines.map { if (it.lineId == updated.lineId) updated else it }
                onDraftChange(draft.copy(lines = next))
                editingLineId = null
            },
            onDeleteOrToggle = {
                if (isPoLine) {
                    val next = draft.lines.map {
                        if (it.lineId == editingLine.lineId) it.copy(isRemovedFromPo = !it.isRemovedFromPo) else it
                    }
                    onDraftChange(draft.copy(lines = next))
                } else {
                    onDraftChange(draft.copy(lines = draft.lines.filterNot { it.lineId == editingLine.lineId }))
                }
                editingLineId = null
            }
        )
    }

    val reconcilingLine = remember(draft.lines, reconcilingLineId) {
        draft.lines.firstOrNull { it.lineId == reconcilingLineId }
    }
    if (reconcilingLine != null && catalogItems.isNotEmpty()) {
        val availableUnits = remember {
            MasterLookupStore.current.units.allNames().filter { it.isNotBlank() }.distinct()
        }
        DirectReceiptLineReconcileDrawer(
            line = reconcilingLine,
            catalogItems = catalogItems,
            availableUnits = availableUnits,
            onApply = { updatedLine ->
                onDraftChange(
                    draft.copy(
                        lines = draft.lines.map {
                            if (it.lineId == updatedLine.lineId) updatedLine else it
                        }
                    )
                )
                reconcilingLineId = null
            },
            onDelete = {
                onDraftChange(draft.copy(lines = draft.lines.filterNot { it.lineId == reconcilingLine.lineId }))
                reconcilingLineId = null
            },
            onDismiss = { reconcilingLineId = null }
        )
    }

    if (showClearCartDialog) {
        val hasPoLines = draft.source == GoodsReceiptSource.PO && draft.lines.any { it.orderedQty != null }
        AlertDialog(
            onDismissRequest = { showClearCartDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = if (hasPoLines) "Tandai Semua Tak Dikirim?" else "Kosongkan Keranjang?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (hasPoLines) {
                        "Semua item PO akan ditandai tak dikirim dan item susulan dihapus dari keranjang."
                    } else {
                        "Hapus semua (${draft.lines.size}) barang dari keranjang belanja ini?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                FluentPrimaryButton(
                    text = if (hasPoLines) "Ya, Tandai Semua" else "Kosongkan",
                    containerColor = colors.roseText,
                    onClick = {
                        val nextLines = if (hasPoLines) {
                            draft.lines.filter { it.orderedQty != null }.map { it.copy(isRemovedFromPo = true) }
                        } else {
                            emptyList()
                        }
                        onDraftChange(draft.copy(lines = nextLines))
                        showClearCartDialog = false
                    },
                    modifier = Modifier.testTag("cart_clear_all_confirm_btn")
                )
            },
            dismissButton = {
                FluentSubtleButton(
                    text = "Batal",
                    onClick = { showClearCartDialog = false }
                )
            }
        )
    }

    val isTempoPayment = !com.example.data.PurchaseOrderEntity.isImmediateCashOrNonDebtMethod(draft.paymentMethod)
    val isUnderpaidNonTempo = isNonTempoUnderpaid(isTempoPayment, draft.paidAmountText, grandTotal)

    val validatePaymentStep: () -> Boolean = {
        val cleanDue = draft.dueDateIso.trim()
        val cleanDate = draft.invoiceDateIso.trim()
        when {
            !validateBeforeAdvance() -> false
            cleanDue.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanDue) -> {
                formError = "Format Jatuh Tempo tidak valid (YYYY-MM-DD)."
                activeTab = PurchaseCartTab.GRN_PAYMENT
                false
            }
            cleanDate.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanDate) -> {
                formError = "Format Tanggal Faktur tidak valid (YYYY-MM-DD)."
                activeTab = PurchaseCartTab.GRN_PAYMENT
                false
            }
            isUnderpaidNonTempo -> {
                formError = "Nominal pembayaran ${draft.paymentMethod} masih kurang dari total tagihan. Pilih 'Uang Pas' atau ubah ke 'Tempo'."
                activeTab = PurchaseCartTab.GRN_PAYMENT
                false
            }
            else -> {
                formError = null
                true
            }
        }
    }

    val completedSteps = remember(draft.lines, draft.supplier.effectiveName, activeTab, isUnderpaidNonTempo) {
        buildSet {
            if (draft.activeLines.any { it.qty > 0 } && draft.supplier.effectiveName.isNotBlank()) {
                add(PurchaseCartTab.CART)
            }
            if (activeTab == PurchaseCartTab.SELL_PRICE && !isUnderpaidNonTempo) {
                add(PurchaseCartTab.GRN_PAYMENT)
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .testTag("purchase_cart_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            FullScreenEditorTopBar(
                title = topTitle,
                subtitle = topSubtitle,
                onBack = handleBackStep,
                actions = {
                    if (onSaveDraftAndExit != null) {
                        FluentSubtleButton(
                            text = "Draf",
                            onClick = onSaveDraftAndExit,
                            enabled = !isBusy,
                            contentColor = colors.accentBlue,
                            modifier = Modifier.testTag("goods_receipt_save_draft_btn")
                        )
                    }
                    if (activeTab == PurchaseCartTab.CART && draft.lines.isNotEmpty()) {
                        IconButton(
                            onClick = { showClearCartDialog = true },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("cart_clear_all_btn")
                        ) {
                            FluentIcon(
                                resId = FluentIcons.Delete,
                                contentDescription = "Kosongkan keranjang",
                                tint = colors.roseText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            )

            // 3-Step Visual Progress Stepper
            PurchaseCartStepperBar(
                activeTab = activeTab,
                completedTabs = completedSteps,
                onSelectTab = { tab ->
                    if (tab == PurchaseCartTab.CART) {
                        formError = null
                        activeTab = tab
                    } else if (tab == PurchaseCartTab.GRN_PAYMENT) {
                        if (validateBeforeAdvance()) activeTab = tab
                    } else if (validatePaymentStep()) {
                        activeTab = tab
                    }
                }
            )

            // Inline error banners
            val combinedError = submitError ?: formError
            if (!combinedError.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    FluentInfoBar(
                        message = combinedError,
                        severity = InfoBarSeverity.ERROR,
                        onDismiss = { formError = null },
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .testTag("goods_receipt_submit_error_banner")
                    )
                }
            }

            // Tab Content (each tab is a virtualized LazyColumn, centered for tablets)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        if (forward) {
                            (slideInHorizontally { it / 6 } + fadeIn()) togetherWith
                                (slideOutHorizontally { -it / 6 } + fadeOut())
                        } else {
                            (slideInHorizontally { -it / 6 } + fadeIn()) togetherWith
                                (slideOutHorizontally { it / 6 } + fadeOut())
                        }
                    },
                    label = "pos_purchase_cart_tab",
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                ) { tab ->
                    when (tab) {
                        PurchaseCartTab.CART -> PosCartTabBody(
                            draft = draft,
                            onOpenSupplierPicker = { showSupplierSheet = true },
                            onAddSupplier = onAddSupplier ?: { showSupplierSheet = true },
                            onOpenAiScanner = onOpenAiScanner,
                            onEditLine = { editingLineId = it.lineId },
                            onDraftChange = onDraftChange
                        )

                        PurchaseCartTab.GRN_PAYMENT -> PosGrnPaymentTabBody(
                            draft = draft,
                            resolvedWarehouses = resolvedWarehouses,
                            onDraftChange = { updated ->
                                formError = null
                                onDraftChange(updated)
                            }
                        )

                        PurchaseCartTab.SELL_PRICE -> PosSellPriceTabBody(
                            draft = draft,
                            onDraftChange = onDraftChange
                        )
                    }
                }

                if (activeTab == PurchaseCartTab.CART) {
                    FloatingActionButton(
                        onClick = onOpenCatalogPicker,
                        containerColor = colors.accentBlue,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 16.dp)
                            .testTag("pos_cart_open_catalog_btn")
                    ) {
                        FluentIcon(
                            resId = FluentIcons.Add,
                            contentDescription = "Tambah barang dari katalog utama",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            // Sticky POS Checkout Footer
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp
            ) {
                Column {
                    HorizontalDivider(color = colors.dividerColor)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = when (activeTab) {
                                    PurchaseCartTab.CART -> "${activeLines.size} item • $activeQtySum qty"
                                    PurchaseCartTab.GRN_PAYMENT -> "Total Akhir Faktur"
                                    PurchaseCartTab.SELL_PRICE -> "Total Transaksi"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = FormatUtils.formatRupiah(grandTotal),
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = alias.brandForeground1,
                                modifier = Modifier.testTag("goods_receipt_total_text")
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        when (activeTab) {
                            PurchaseCartTab.CART -> FluentPrimaryButton(
                                text = "Lanjut Faktur",
                                leadingIcon = FluentIcons.ChevronRight,
                                enabled = !isBusy,
                                onClick = {
                                    if (validateBeforeAdvance()) activeTab = PurchaseCartTab.GRN_PAYMENT
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pos_cart_next_to_grn_btn")
                            )

                            PurchaseCartTab.GRN_PAYMENT -> FluentPrimaryButton(
                                text = "Lanjut Harga Jual",
                                leadingIcon = FluentIcons.ChevronRight,
                                enabled = !isBusy,
                                onClick = {
                                    if (validatePaymentStep()) {
                                        activeTab = PurchaseCartTab.SELL_PRICE
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pos_cart_next_to_pricing_btn")
                            )

                            PurchaseCartTab.SELL_PRICE -> FluentPrimaryButton(
                                text = when {
                                    isBusy -> submitStepLabel?.ifBlank { "Menyimpan..." } ?: "Menyimpan..."
                                    !submitError.isNullOrBlank() -> "Coba Ulang"
                                    else -> "Selesaikan Transaksi"
                                },
                                leadingIcon = FluentIcons.CheckmarkCircleFilled,
                                enabled = !isBusy,
                                containerColor = FluentEmerald,
                                onClick = {
                                    if (validatePaymentStep()) {
                                        onSubmit(draft)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("goods_receipt_submit_button")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PurchaseCartStepperBar(
    activeTab: PurchaseCartTab,
    completedTabs: Set<PurchaseCartTab>,
    onSelectTab: (PurchaseCartTab) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val tabs = PurchaseCartTab.entries

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("purchase_cart_stepper_bar"),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, tab ->
                    val isActive = tab == activeTab
                    val isDone = tab in completedTabs && !isActive
                    val circleBg = when {
                        isActive -> colors.accentBlue
                        isDone -> FluentEmerald
                        else -> colors.inputBackground
                    }
                    val circleFg = when {
                        isActive || isDone -> MaterialTheme.colorScheme.onPrimary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val tag = when (tab) {
                        PurchaseCartTab.CART -> "pos_cart_tab_cart"
                        PurchaseCartTab.GRN_PAYMENT -> "pos_cart_tab_grn"
                        PurchaseCartTab.SELL_PRICE -> "pos_cart_tab_pricing"
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectTab(tab) }
                            .semantics {
                                this.role = Role.Tab
                                this.selected = isActive
                            }
                            .padding(horizontal = 4.dp, vertical = 8.dp)
                            .testTag(tag),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(circleBg),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isDone) {
                                FluentIcon(
                                    resId = FluentIcons.Checkmark,
                                    contentDescription = "Selesai",
                                    tint = circleFg,
                                    modifier = Modifier.size(13.dp)
                                )
                            } else {
                                Text(
                                    text = tab.stepNumber.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = circleFg
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                isActive -> colors.accentBlue
                                isDone -> alias.neutralForeground1
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (index < tabs.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(14.dp)
                                .height(2.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isDone) FluentEmerald.copy(alpha = 0.65f)
                                    else colors.dividerColor
                                )
                        )
                    }
                }
            }
            HorizontalDivider(color = colors.dividerColor)
        }
    }
}

@Composable
private fun PosCartTabBody(
    draft: GoodsReceiptDraft,
    onOpenSupplierPicker: () -> Unit,
    onAddSupplier: () -> Unit,
    onOpenAiScanner: () -> Unit,
    onEditLine: (GoodsReceiptLineDraft) -> Unit,
    onDraftChange: (GoodsReceiptDraft) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pos_cart_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        // Pemasok bar: [Pemasok v] | [+] [Spark AI]
        item(key = "supplier_card") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 0.75.dp,
                    color = if (draft.supplier.effectiveName.isBlank()) colors.amberText.copy(alpha = 0.55f) else colors.cardBorder
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(role = Role.Button, onClick = onOpenSupplierPicker)
                            .padding(end = 6.dp)
                            .testTag("pos_cart_supplier_card"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FluentIcon(
                            resId = FluentIcons.People,
                            contentDescription = null,
                            tint = colors.accentBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = draft.supplier.effectiveName.ifBlank { "Pilih Pemasok" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = alias.neutralForeground1,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        FluentIcon(
                            resId = FluentIcons.ChevronDown,
                            contentDescription = "Ubah pemasok",
                            tint = alias.neutralForeground2,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .height(22.dp)
                            .width(1.dp)
                            .background(colors.dividerColor)
                    )
                    IconButton(
                        onClick = onAddSupplier,
                        modifier = Modifier.testTag("pos_cart_add_supplier_btn")
                    ) {
                        FluentIcon(
                            resId = FluentIcons.AddSmall,
                            contentDescription = "Tambah pemasok baru",
                            tint = colors.accentBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenAiScanner,
                        modifier = Modifier.testTag("pos_cart_open_ai_btn")
                    ) {
                        FluentIcon(
                            resId = FluentIcons.SparkleFilled,
                            contentDescription = "Scan Nota AI",
                            tint = colors.accentBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Daftar Item Compact Berkelompok (1 kartu putih membulat dengan garis pemisah tipis)
        if (draft.lines.isEmpty()) {
            item(key = "cart_empty") {
                Box(modifier = Modifier.padding(bottom = 10.dp)) {
                    FluentEmptyState(
                        message = "Keranjang masih kosong. Tekan tombol + untuk memilih dari katalog utama atau ikon Spark untuk Scan AI."
                    )
                }
            }
        } else {
            itemsIndexed(draft.lines, key = { _, line -> line.lineId }) { idx, line ->
                val isFirst = idx == 0
                val isLast = idx == draft.lines.lastIndex
                val isPoLine = draft.source == GoodsReceiptSource.PO && line.orderedQty != null
                CompactMarketplaceCartRow(
                    line = line,
                    isFirst = isFirst,
                    isLast = isLast,
                    isPoSource = draft.source == GoodsReceiptSource.PO,
                    canSoftRemove = isPoLine,
                    onTapEdit = { onEditLine(line) },
                    onUpdateQty = { nextQty ->
                        val next = draft.lines.toMutableList().apply {
                            set(idx, line.copy(qty = nextQty))
                        }
                        onDraftChange(draft.copy(lines = next))
                    },
                    onRemoveOrToggle = {
                        if (isPoLine) {
                            val next = draft.lines.toMutableList().apply {
                                set(idx, line.copy(isRemovedFromPo = !line.isRemovedFromPo))
                            }
                            onDraftChange(draft.copy(lines = next))
                        } else {
                            onDraftChange(draft.copy(lines = draft.lines.filterNot { it.lineId == line.lineId }))
                        }
                    }
                )
            }
        }

        // Ringkasan Sementara Keranjang (diskon global, biaya tambahan, gudang & faktur dipindahkan ke Langkah 2)
        if (draft.lines.isNotEmpty()) {
            item(key = "cart_summary_card") {
                Spacer(modifier = Modifier.height(10.dp))
                val subtotal = draft.grossSubtotalFor(ReceiptMode.ACTUAL)
                val totalDisc = draft.totalLineDiscount + draft.discount
                val grand = draft.grandTotalFor(ReceiptMode.ACTUAL)
                val newItemCount = draft.activeLines.count { it.createNewMaster && it.matchedItemId == null }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pos_cart_summary_card"),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, colors.cardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (newItemCount > 0) {
                            FluentInfoBar(
                                message = "$newItemCount barang baru belum dicocokkan ke katalog. Ketuk baris barang untuk memilih atau mencocokkan.",
                                severity = InfoBarSeverity.INFO
                            )
                        }
                        GrnSummaryRow(
                            "Subtotal Barang",
                            FormatUtils.formatRupiah(subtotal),
                            alias.neutralForeground1
                        )
                        if (draft.totalLineDiscount > 0L) {
                            GrnSummaryRow(
                                "Diskon Item",
                                "-${FormatUtils.formatRupiah(draft.totalLineDiscount)}",
                                colors.roseText
                            )
                        }
                        if (draft.discount > 0L) {
                            GrnSummaryRow(
                                "Diskon Global",
                                "-${FormatUtils.formatRupiah(draft.discount)}",
                                colors.roseText
                            )
                        }
                        if (draft.otherCost > 0L) {
                            GrnSummaryRow(
                                "Biaya Tambahan",
                                "+${FormatUtils.formatRupiah(draft.otherCost)}",
                                alias.neutralForeground2
                            )
                        }
                        if (totalDisc == 0L && draft.otherCost == 0L) {
                            Text(
                                text = "Gudang, no. faktur, tanggal, diskon global & biaya tambahan diatur di langkah berikutnya.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(color = colors.dividerColor)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Estimasi Total",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = alias.neutralForeground1
                            )
                            Text(
                                text = FormatUtils.formatRupiah(grand),
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = alias.brandForeground1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactMarketplaceCartRow(
    line: GoodsReceiptLineDraft,
    isFirst: Boolean,
    isLast: Boolean,
    isPoSource: Boolean,
    canSoftRemove: Boolean,
    onTapEdit: () -> Unit,
    onUpdateQty: (Int) -> Unit,
    onRemoveOrToggle: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val buyPrice = line.actualUnitPrice ?: line.estimatedUnitPrice ?: 0L
    val lineNet = line.lineTotal(ReceiptMode.ACTUAL)

    val rowShape = RoundedCornerShape(
        topStart = if (isFirst) 14.dp else 0.dp,
        topEnd = if (isFirst) 14.dp else 0.dp,
        bottomStart = if (isLast) 14.dp else 0.dp,
        bottomEnd = if (isLast) 14.dp else 0.dp
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pos_cart_item_${line.lineId}")
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = rowShape,
            color = if (line.isRemovedFromPo) colors.inputBackground.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
            border = if (isFirst && isLast) BorderStroke(0.75.dp, colors.cardBorder) else null
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Tap area: thumbnail + name + price + discount badge -> buka sheet edit cepat
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = onTapEdit)
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    FluentCategoryProductTile(
                        productName = line.displayName,
                        category = line.stagingDivision.ifBlank { line.stagingGroup },
                        size = 38.dp,
                        cornerRadius = 9.dp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = line.displayName,
                            style = MaterialTheme.typography.bodySmall.copy(
                                textDecoration = if (line.isRemovedFromPo) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = if (line.isRemovedFromPo) MaterialTheme.colorScheme.onSurfaceVariant else alias.neutralForeground1,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (line.isBonusFree) "Bonus • ${line.stagingUnit.ifBlank { "pcs" }}"
                                else "${FormatUtils.formatRupiah(buyPrice)} / ${line.stagingUnit.ifBlank { "pcs" }}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = if (line.isBonusFree) colors.emeraldText else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (line.isBonusFree) FontWeight.SemiBold else FontWeight.Normal
                            )
                            if (isPoSource && line.orderedQty != null) {
                                Text(
                                    text = if (line.isRemovedFromPo) "Tak dikirim" else "PO ${line.orderedQty}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (line.isRemovedFromPo) colors.roseText else colors.accentBlue,
                                    fontWeight = FontWeight.Medium
                                )
                            } else if (isPoSource && line.isExtraFromPo) {
                                Text(
                                    text = "Susulan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.emeraldText,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        val priceJumpPct = if (!line.isBonusFree && line.previousBuyPrice > 0L && buyPrice > line.previousBuyPrice) {
                            ((buyPrice - line.previousBuyPrice).toDouble() / line.previousBuyPrice.toDouble()) * 100.0
                        } else 0.0
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (line.createNewMaster && line.matchedItemId == null && !line.isRemovedFromPo) {
                                Surface(shape = RoundedCornerShape(4.dp), color = colors.purpleBg) {
                                    Text(
                                        text = "Baru",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.purpleText,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            if (priceJumpPct >= 10.0 && !line.isRemovedFromPo) {
                                Surface(shape = RoundedCornerShape(4.dp), color = colors.amberBg) {
                                    Text(
                                        text = String.format(Locale.US, "↑%.0f%%", priceJumpPct),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = colors.amberText,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            if (line.lineDiscount > 0L && !line.isRemovedFromPo) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = colors.roseBg
                                ) {
                                    Text(
                                        text = "-${FormatUtils.formatRupiah(line.lineDiscount)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = colors.roseText,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Right column: compact stepper + subtotal (atau tombol Urungkan)
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    if (!line.isRemovedFromPo) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) {
                                        if (line.qty > 1) onUpdateQty(line.qty - 1) else onRemoveOrToggle()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    modifier = Modifier.size(24.dp),
                                    shape = RoundedCornerShape(6.dp),
                                    color = colors.inputBackground,
                                    border = BorderStroke(0.75.dp, colors.cardBorder)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        FluentIcon(
                                            resId = if (line.qty <= 1) FluentIcons.Delete else FluentIcons.SubtractSmall,
                                            contentDescription = if (line.qty <= 1) "Hapus ${line.displayName}" else "Kurangi qty ${line.displayName}",
                                            tint = if (line.qty <= 1) colors.roseText else alias.neutralForeground1,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${line.qty}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = alias.neutralForeground1
                            )
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) { onUpdateQty(line.qty + 1) },
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    modifier = Modifier.size(24.dp),
                                    shape = RoundedCornerShape(6.dp),
                                    color = colors.inputBackground,
                                    border = BorderStroke(0.75.dp, colors.cardBorder)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        FluentIcon(
                                            resId = FluentIcons.AddSmall,
                                            contentDescription = "Tambah qty ${line.displayName}",
                                            tint = alias.neutralForeground1,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = FormatUtils.formatRupiah(lineNet),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = alias.neutralForeground1,
                            modifier = Modifier.padding(end = 10.dp)
                        )
                    } else {
                        FluentSubtleButton(
                            text = if (canSoftRemove) "Urungkan" else "Pulihkan",
                            onClick = onRemoveOrToggle,
                            contentColor = colors.accentBlue
                        )
                    }
                }
            }
        }
        if (!isLast) {
            HorizontalDivider(
                color = colors.dividerColor,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CartItemQuickEditSheet(
    line: GoodsReceiptLineDraft,
    canSoftRemove: Boolean,
    canReconcileCatalog: Boolean,
    onDismiss: () -> Unit,
    onOpenReconcile: () -> Unit,
    onSave: (GoodsReceiptLineDraft) -> Unit,
    onDeleteOrToggle: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    var qtyText by remember(line.lineId) { mutableStateOf(line.qty.coerceAtLeast(1).toString()) }
    var unitText by remember(line.lineId) { mutableStateOf(line.stagingUnit.ifBlank { "pcs" }) }
    var isBonusFree by remember(line.lineId) { mutableStateOf(line.isBonusFree) }
    var buyText by remember(line.lineId) {
        mutableStateOf((line.actualUnitPrice ?: line.estimatedUnitPrice ?: 0L).takeIf { it > 0L }?.toString().orEmpty())
    }
    var discText by remember(line.lineId) {
        mutableStateOf(line.lineDiscount.takeIf { it > 0L }?.toString().orEmpty())
    }
    val unitPresets = remember(unitText) {
        (listOf(unitText) + listOf("pcs", "dus", "pack", "sak", "btl", "box"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .take(6)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = { FluentSheetHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 22.dp)
                .testTag("cart_item_edit_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FluentCategoryProductTile(
                    productName = line.displayName,
                    category = line.stagingDivision.ifBlank { line.stagingGroup },
                    size = 42.dp,
                    cornerRadius = 10.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = line.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = alias.neutralForeground1,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            if (line.previousBuyPrice > 0L) append("Beli lalu ${FormatUtils.formatRupiah(line.previousBuyPrice)}")
                            if (line.previousSellPrice > 0L) {
                                if (isNotEmpty()) append(" • ")
                                append("Jual ${FormatUtils.formatRupiah(line.previousSellPrice)}")
                            }
                            if (isEmpty()) append("Satuan ${line.stagingUnit.ifBlank { "pcs" }}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (canReconcileCatalog) {
                FluentSecondaryButton(
                    text = if (line.matchedItemId == null) "Cocokkan ke Katalog / Barang Baru" else "Ubah Pencocokan Katalog / Detail",
                    leadingIcon = FluentIcons.BoxRegular,
                    onClick = onOpenReconcile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cart_edit_reconcile_btn")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(0.55f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Qty")
                    FluentTextBox(
                        value = qtyText,
                        onValueChange = { if (it.all(Char::isDigit)) qtyText = it },
                        placeholder = "1",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.testTag("cart_edit_qty_input")
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Harga Beli Aktual (Rp)")
                    FluentTextBox(
                        value = if (isBonusFree) "0" else buyText,
                        onValueChange = {
                            if (!isBonusFree && it.all(Char::isDigit)) buyText = it
                        },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .alpha(if (isBonusFree) 0.55f else 1f)
                            .testTag("cart_edit_buy_price_input")
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Satuan:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                unitPresets.forEach { preset ->
                    FluentFilterChip(
                        label = preset,
                        selected = unitText.equals(preset, ignoreCase = true),
                        onClick = { unitText = preset }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Diskon Item (Rp)")
                    FluentTextBox(
                        value = if (isBonusFree) "" else discText,
                        onValueChange = { if (!isBonusFree && it.all(Char::isDigit)) discText = it },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .alpha(if (isBonusFree) 0.55f else 1f)
                            .testTag("cart_edit_discount_input")
                    )
                }
                FluentFilterChip(
                    label = "Bonus / Gratis",
                    selected = isBonusFree,
                    onClick = { isBonusFree = !isBonusFree },
                    modifier = Modifier.testTag("cart_edit_bonus_toggle")
                )
            }

            val previewQty = (qtyText.toIntOrNull() ?: 1).coerceAtLeast(1)
            val previewBuy = if (isBonusFree) 0L else (buyText.toLongOrNull() ?: 0L)
            val previewDisc = if (isBonusFree) 0L else (discText.toLongOrNull() ?: 0L)
            val previewNet = (previewQty * previewBuy - previewDisc).coerceAtLeast(0L)
            val jumpPct = if (!isBonusFree && line.previousBuyPrice > 0L && previewBuy > line.previousBuyPrice) {
                ((previewBuy - line.previousBuyPrice).toDouble() / line.previousBuyPrice.toDouble()) * 100.0
            } else 0.0

            if (jumpPct >= 10.0) {
                FluentInfoBar(
                    message = String.format(
                        Locale.US,
                        "Harga beli naik %.1f%% dibanding sebelumnya (%s).",
                        jumpPct,
                        FormatUtils.formatRupiah(line.previousBuyPrice)
                    ),
                    severity = InfoBarSeverity.WARNING
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = colors.navPillActiveBg
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Subtotal Baris",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accentBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = FormatUtils.formatRupiah(previewNet),
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.accentBlue,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FluentSecondaryButton(
                    text = when {
                        line.isRemovedFromPo -> "Urungkan"
                        canSoftRemove -> "Tak Dikirim"
                        else -> "Hapus Item"
                    },
                    onClick = onDeleteOrToggle,
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("cart_edit_delete_btn")
                )
                FluentPrimaryButton(
                    text = "Simpan",
                    leadingIcon = FluentIcons.Checkmark,
                    onClick = {
                        onSave(
                            line.copy(
                                qty = previewQty,
                                stagingUnit = unitText.trim().ifBlank { "pcs" },
                                actualUnitPrice = previewBuy,
                                lineDiscount = previewDisc,
                                isBonusFree = isBonusFree,
                                isRemovedFromPo = false
                            )
                        )
                    },
                    modifier = Modifier
                        .weight(1.1f)
                        .testTag("cart_edit_save_btn")
                )
            }
        }
    }
}

@Composable
private fun PosGrnPaymentTabBody(
    draft: GoodsReceiptDraft,
    resolvedWarehouses: List<String>,
    onDraftChange: (GoodsReceiptDraft) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    var showInvoiceDatePicker by remember { mutableStateOf(false) }
    var showDueDatePicker by remember { mutableStateOf(false) }
    var showVerifyItems by remember { mutableStateOf(false) }

    val methodLower = draft.paymentMethod.trim().lowercase(Locale.US)
    val isTempo = !com.example.data.PurchaseOrderEntity.isImmediateCashOrNonDebtMethod(draft.paymentMethod)
    val selectedPillKey = when {
        isTempo -> "TEMPO"
        methodLower.contains("qris") -> "QRIS"
        methodLower.contains("transfer") || methodLower == "tf" -> "TRANSFER"
        else -> "TUNAI"
    }
    val grossSubtotal = draft.grossSubtotalFor(ReceiptMode.ACTUAL)
    val totalLineDiscount = draft.totalLineDiscount
    val grandTotal = draft.grandTotalFor(ReceiptMode.ACTUAL)
    val paidNumeric = draft.paidAmountText.toLongOrNull() ?: if (!isTempo) grandTotal else 0L
    val changeOrDebt = if (isTempo) {
        (grandTotal - paidNumeric).coerceAtLeast(0L)
    } else {
        (paidNumeric - grandTotal).coerceAtLeast(0L)
    }
    val quickAmounts = remember(grandTotal) { computeQuickPaymentAmounts(grandTotal) }

    if (showInvoiceDatePicker) {
        FluentDatePickerSheet(
            title = "Tanggal Faktur",
            initialIso = draft.invoiceDateIso,
            onConfirmIso = { iso ->
                onDraftChange(draft.copy(invoiceDateIso = iso))
                showInvoiceDatePicker = false
            },
            onDismiss = { showInvoiceDatePicker = false }
        )
    }

    if (showDueDatePicker) {
        FluentDatePickerSheet(
            title = "Tanggal Jatuh Tempo",
            initialIso = draft.dueDateIso.ifBlank { draft.invoiceDateIso },
            onConfirmIso = { iso ->
                onDraftChange(draft.copy(dueDateIso = iso))
                showDueDatePicker = false
            },
            onDismiss = { showDueDatePicker = false }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pos_grn_list"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Total Tagihan Card (rincian total cukup di 1 kartu + footer)
        item(key = "hero_total_card") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pos_payment_hero_card"),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                border = BorderStroke(0.75.dp, colors.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Total Tagihan",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = FormatUtils.formatRupiah(grandTotal),
                        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = colors.accentBlue
                    )
                    Text(
                        text = "${draft.activeLines.size} barang • ${com.example.data.PurchaseOrderEntity.sanitizeInputPaymentMethod(draft.paymentMethod)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (totalLineDiscount > 0L || draft.discount > 0L || draft.otherCost > 0L || draft.estimateToActualTotalDelta != null) {
                        HorizontalDivider(
                            color = colors.dividerColor,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                        )
                        GrnSummaryRow("Subtotal Bruto", FormatUtils.formatRupiah(grossSubtotal), alias.neutralForeground1)
                        if (totalLineDiscount > 0L) {
                            GrnSummaryRow("Diskon Item", "-${FormatUtils.formatRupiah(totalLineDiscount)}", colors.emeraldText)
                        }
                        if (draft.discount > 0L) {
                            GrnSummaryRow("Diskon Global", "-${FormatUtils.formatRupiah(draft.discount)}", colors.emeraldText)
                        }
                        if (draft.otherCost > 0L) {
                            GrnSummaryRow("Biaya Tambahan", "+${FormatUtils.formatRupiah(draft.otherCost)}", alias.neutralForeground2)
                        }
                        draft.estimateToActualTotalDelta?.let { delta ->
                            val sign = if (delta > 0L) "+" else "-"
                            GrnSummaryRow(
                                "Selisih vs PO",
                                "$sign${FormatUtils.formatRupiah(abs(delta))}",
                                if (delta > 0L) colors.roseText else colors.emeraldText
                            )
                        }
                    }
                }
            }
        }

        // 4 Metode Pembayaran Pill Tabs: Tunai | QRIS | Transfer | Tempo
        item(key = "payment_method_pills") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                data class PayMethodOption(val key: String, val label: String, val methodValue: String, val iconRes: Int, val tag: String)
                val methods = listOf(
                    PayMethodOption("TUNAI", "Tunai", "Tunai", FluentIcons.Money, "grn_pay_mode_lunas"),
                    PayMethodOption("QRIS", "QRIS", "QRIS", FluentIcons.Wallet, "grn_pay_mode_qris"),
                    PayMethodOption("TRANSFER", "Transfer", "Transfer", FluentIcons.ArrowSwap, "grn_pay_mode_transfer"),
                    PayMethodOption("TEMPO", "Tempo", "Tempo 14 Hari", FluentIcons.Calendar, "grn_pay_mode_tempo")
                )
                methods.forEach { opt ->
                    val selected = selectedPillKey == opt.key
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) colors.accentBlue else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (selected) 0.dp else 0.75.dp,
                            color = if (selected) colors.accentBlue else colors.cardBorder
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Tab) {
                                val nextPaid = if (opt.key == "TEMPO") {
                                    "0"
                                } else {
                                    if (grandTotal > 0L) grandTotal.toString() else ""
                                }
                                val nextDue = if (opt.key == "TEMPO" && draft.dueDateIso.isBlank()) {
                                    computeDueDateIsoFromBase(draft.invoiceDateIso, 14)
                                } else draft.dueDateIso
                                onDraftChange(draft.copy(paymentMethod = opt.methodValue, paidAmountText = nextPaid, dueDateIso = nextDue))
                            }
                            .testTag(opt.tag)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FluentIcon(
                                resId = opt.iconRes,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.onPrimary else alias.neutralForeground2,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = opt.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else alias.neutralForeground1,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Nominal Dibayar + Quick-Amount Chips + Kembalian / Sisa Hutang Strip + Quick-Fix Guardrail
        item(key = "payment_amount_card") {
            FluentFormSection(title = if (isTempo) "Uang Muka (DP) & Jatuh Tempo" else "Nominal Dibayar") {
                FluentTextBox(
                    value = draft.paidAmountText,
                    onValueChange = { if (it.all(Char::isDigit)) onDraftChange(draft.copy(paidAmountText = it)) },
                    placeholder = "0",
                    leadingIcon = FluentIcons.Money,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.testTag("pos_payment_amount_input")
                )

                if (!isTempo && quickAmounts.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickAmounts.forEachIndexed { idx, amt ->
                            val isExact = idx == 0
                            val label = if (isExact) "Uang Pas" else FormatUtils.formatRupiah(amt)
                            val active = paidNumeric == amt
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) colors.navPillActiveBg else colors.inputBackground,
                                border = BorderStroke(
                                    0.75.dp,
                                    if (active) colors.accentBlue else colors.cardBorder
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onDraftChange(draft.copy(paidAmountText = amt.toString()))
                                    }
                                    .testTag(if (isExact) "pos_quick_pay_exact" else "pos_quick_pay_$amt")
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) colors.accentBlue else alias.neutralForeground1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                if (isTempo) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(7, 14, 30).forEach { days ->
                            val label = "$days Hari"
                            val targetMethod = "Tempo $days Hari"
                            val active = draft.paymentMethod.equals(targetMethod, ignoreCase = true)
                            FluentFilterChip(
                                label = label,
                                selected = active,
                                onClick = {
                                    val due = computeDueDateIsoFromBase(draft.invoiceDateIso, days)
                                    onDraftChange(draft.copy(paymentMethod = targetMethod, dueDateIso = due))
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Jatuh Tempo")
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.inputBackground,
                            border = BorderStroke(0.75.dp, colors.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(role = Role.Button) { showDueDatePicker = true }
                                .testTag("pos_due_date_picker_btn")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FluentIcon(
                                    resId = FluentIcons.Calendar,
                                    contentDescription = "Pilih jatuh tempo",
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = draft.dueDateIso.ifBlank { "Pilih tanggal jatuh tempo" },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    color = if (draft.dueDateIso.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else alias.neutralForeground1,
                                    modifier = Modifier.weight(1f)
                                )
                                FluentIcon(
                                    resId = FluentIcons.ChevronDown,
                                    contentDescription = null,
                                    tint = alias.neutralForeground2,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Result Highlight Bar: Kembalian / Sisa Hutang / Kurang Bayar
                val isShortCash = !isTempo && paidNumeric < grandTotal
                val barBg = when {
                    isTempo -> colors.amberBg
                    isShortCash -> colors.roseBg
                    else -> colors.navPillActiveBg
                }
                val barFg = when {
                    isTempo -> colors.amberText
                    isShortCash -> colors.roseText
                    else -> colors.accentBlue
                }
                val barLabel = when {
                    isTempo -> "Sisa Hutang"
                    isShortCash -> "Kurang Bayar"
                    else -> "Kembalian"
                }
                val barValue = if (isShortCash) grandTotal - paidNumeric else changeOrDebt
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = barBg
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FluentIcon(
                                    resId = if (isTempo) FluentIcons.Calendar else FluentIcons.ArrowSwap,
                                    contentDescription = null,
                                    tint = barFg,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = barLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = barFg
                                )
                            }
                            Text(
                                text = FormatUtils.formatRupiah(barValue),
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = barFg
                            )
                        }
                        if (isShortCash) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FluentSecondaryButton(
                                    text = "Isi Uang Pas",
                                    onClick = { onDraftChange(draft.copy(paidAmountText = grandTotal.toString())) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("pos_fix_exact_cash_btn")
                                )
                                FluentSecondaryButton(
                                    text = "Ubah ke Tempo",
                                    onClick = {
                                        onDraftChange(
                                            draft.copy(
                                                paymentMethod = "Tempo 14 Hari",
                                                dueDateIso = draft.dueDateIso.ifBlank { computeDueDateIsoFromBase(draft.invoiceDateIso, 14) }
                                            )
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("pos_fix_switch_tempo_btn")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Dokumen Faktur, Gudang, Diskon Global, Biaya Tambahan & Catatan (terpisah rapi dari Keranjang)
        item(key = "cart_extras_form") {
            FluentFormSection(title = "Faktur, Gudang, Diskon & Biaya") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Gudang Tujuan")
                        if (resolvedWarehouses.isNotEmpty()) {
                            FluentDropdownChip(
                                selectedLabel = draft.warehouse.ifBlank { resolvedWarehouses.first() },
                                options = resolvedWarehouses,
                                onSelect = { onDraftChange(draft.copy(warehouse = it)) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            FluentTextBox(
                                value = draft.warehouse,
                                onValueChange = { onDraftChange(draft.copy(warehouse = it)) },
                                placeholder = "Default server"
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("No. Faktur")
                        FluentTextBox(
                            value = draft.invoiceNumber,
                            onValueChange = { onDraftChange(draft.copy(invoiceNumber = it)) },
                            placeholder = "Otomatis"
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Tanggal Faktur")
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.inputBackground,
                        border = BorderStroke(0.75.dp, colors.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(role = Role.Button) { showInvoiceDatePicker = true }
                            .testTag("pos_invoice_date_picker_btn")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FluentIcon(
                                resId = FluentIcons.Calendar,
                                contentDescription = "Pilih tanggal faktur",
                                tint = colors.accentBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = draft.invoiceDateIso.ifBlank { "Pilih tanggal faktur" },
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                color = if (draft.invoiceDateIso.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else alias.neutralForeground1,
                                modifier = Modifier.weight(1f)
                            )
                            FluentIcon(
                                resId = FluentIcons.ChevronDown,
                                contentDescription = null,
                                tint = alias.neutralForeground2,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(color = colors.dividerColor)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Diskon Global (Rp)")
                        FluentTextBox(
                            value = if (draft.discount > 0L) draft.discount.toString() else "",
                            onValueChange = { if (it.all(Char::isDigit)) onDraftChange(draft.copy(discount = it.toLongOrNull() ?: 0L)) },
                            placeholder = "0",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.testTag("cart_discount_input")
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Biaya Tambahan (Rp)")
                        FluentTextBox(
                            value = if (draft.otherCost > 0L) draft.otherCost.toString() else "",
                            onValueChange = { if (it.all(Char::isDigit)) onDraftChange(draft.copy(otherCost = it.toLongOrNull() ?: 0L)) },
                            placeholder = "0",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.testTag("cart_other_cost_input")
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Ongkir", "Kuli", "Bongkar").forEach { tag ->
                        val active = draft.notes.contains(tag, ignoreCase = true)
                        FluentFilterChip(
                            label = tag,
                            selected = active,
                            onClick = {
                                val nextNotes = if (active) {
                                    draft.notes
                                        .replace(Regex("(^| • |, )?${Regex.escape(tag)}( • |, |$)", RegexOption.IGNORE_CASE), " ")
                                        .replace(Regex("\\s{2,}"), " ")
                                        .trim(' ', ',', '•')
                                } else {
                                    listOf(draft.notes.trim(), tag).filter { it.isNotBlank() }.joinToString(" • ")
                                }
                                onDraftChange(draft.copy(notes = nextNotes))
                            }
                        )
                    }
                }
                FluentFieldLabel("Catatan")
                FluentTextBox(
                    value = draft.notes,
                    onValueChange = { onDraftChange(draft.copy(notes = it)) },
                    placeholder = "Catatan pengiriman / ongkir / pesan pemasok...",
                    modifier = Modifier.testTag("cart_notes_input")
                )
            }
        }

        // Verifikasi Fisik (lipat / collapsible agar tidak mengulang daftar item panjang)
        item(key = "grn_checklist_toggle") {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.75.dp, colors.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { showVerifyItems = !showVerifyItems }
                    .testTag("grn_verify_items_toggle")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Verifikasi Fisik Barang (${draft.activeLines.size} aktif)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = alias.neutralForeground1
                        )
                        Text(
                            text = if (showVerifyItems) "Ketuk untuk menyembunyikan daftar" else "Ketuk untuk cek ulang barang atau tandai tak dikirim",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FluentIcon(
                        resId = FluentIcons.ChevronDown,
                        contentDescription = if (showVerifyItems) "Sembunyikan" else "Tampilkan",
                        tint = alias.neutralForeground2,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(if (showVerifyItems) 180f else 0f)
                    )
                }
            }
        }

        if (showVerifyItems) {
            itemsIndexed(draft.lines, key = { _, l -> "grn_${l.lineId}" }) { idx, line ->
                val canSoftRemove = draft.source == GoodsReceiptSource.PO && line.orderedQty != null
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, colors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FluentIcon(
                            resId = if (line.isRemovedFromPo) FluentIcons.Dismiss else FluentIcons.CheckmarkCircleFilled,
                            contentDescription = null,
                            tint = if (line.isRemovedFromPo) colors.roseText else colors.emeraldText,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = line.displayName,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    textDecoration = if (line.isRemovedFromPo) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${line.qty} ${line.stagingUnit} × ${FormatUtils.formatRupiah(line.actualUnitPrice ?: 0L)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (canSoftRemove) {
                            FluentSubtleButton(
                                text = if (line.isRemovedFromPo) "Urungkan" else "Tak Dikirim",
                                onClick = {
                                    val next = draft.lines.toMutableList().apply {
                                        set(idx, line.copy(isRemovedFromPo = !line.isRemovedFromPo))
                                    }
                                    onDraftChange(draft.copy(lines = next))
                                },
                                contentColor = if (line.isRemovedFromPo) colors.accentBlue else colors.roseText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PosSellPriceTabBody(
    draft: GoodsReceiptDraft,
    onDraftChange: (GoodsReceiptDraft) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    var roundingStep by remember { mutableLongStateOf(500L) }
    var bulkScope by remember { mutableStateOf(PricingBulkScope.ALL) }

    val activeLines = remember(draft.lines) { draft.activeLines.filter { it.qty > 0 } }
    val belowCostCount = remember(activeLines) {
        activeLines.count { line ->
            val buy = line.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L
            !line.isBonusFree && buy > 0L && line.effectiveSellPrice < buy
        }
    }
    val priceJumpCount = remember(activeLines) {
        activeLines.count { line ->
            val buy = line.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L
            val prev = line.previousBuyPrice
            !line.isBonusFree && prev > 0L && buy > prev &&
                ((buy - prev).toDouble() / prev.toDouble()) >= 0.10
        }
    }
    val totalEstGrossProfit = remember(activeLines) {
        activeLines.sumOf { line ->
            val buy = line.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L
            val sell = line.effectiveSellPrice
            if (sell > 0L) (sell - buy) * line.qty.toLong() else 0L
        }
    }
    val avgMarginPct = remember(activeLines) {
        val m = activeLines.mapNotNull { if (it.isBonusFree) null else it.marginPercent(ReceiptMode.ACTUAL) }
        if (m.isEmpty()) null else m.average()
    }

    val applyBulkMargin: (Double) -> Unit = { pct ->
        val updated = draft.lines.map { line ->
            val targeted = when (bulkScope) {
                PricingBulkScope.ALL -> true
                PricingBulkScope.NEW_ONLY -> line.createNewMaster && line.matchedItemId == null
            }
            if (!targeted || line.isRemovedFromPo || line.isBonusFree || line.qty <= 0) line
            else {
                val buy = line.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L
                if (buy <= 0L) line
                else {
                    val nextSell = computeRoundedSellPrice(buy, pct, roundingStep)
                    line.copy(sellPrice = nextSell, stagingSellPrice = nextSell)
                }
            }
        }
        onDraftChange(draft.copy(lines = updated))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pos_pricing_list"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "pricing_controls") {
            FluentFormSection(title = "Atur Margin Cepat") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${activeLines.size} produk",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Est. Laba: ${FormatUtils.formatRupiah(totalEstGrossProfit)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = if (totalEstGrossProfit >= 0L) colors.emeraldText else colors.roseText,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = avgMarginPct?.let {
                            "Rata-rata ${String.format(Locale.US, "%.1f%%", it)}"
                        } ?: "Margin —",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            belowCostCount > 0 -> colors.roseText
                            (avgMarginPct ?: 0.0) >= 10.0 -> colors.emeraldText
                            else -> colors.amberText
                        }
                    )
                }
                if (belowCostCount > 0) {
                    FluentInfoBar(
                        message = "$belowCostCount produk dijual di bawah harga beli baru.",
                        severity = InfoBarSeverity.WARNING
                    )
                }
                if (priceJumpCount > 0) {
                    FluentInfoBar(
                        message = "$priceJumpCount produk mengalami kenaikan harga beli ≥ 10%.",
                        severity = InfoBarSeverity.INFO
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Cakupan:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    PricingBulkScope.entries.forEach { scope ->
                        FluentFilterChip(
                            label = scope.label,
                            selected = bulkScope == scope,
                            onClick = { bulkScope = scope }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(10, 15, 20, 25).forEach { pct ->
                        FluentFilterChip(
                            label = "+$pct%",
                            selected = false,
                            onClick = { applyBulkMargin(pct.toDouble()) },
                            modifier = Modifier.testTag("pos_bulk_margin_$pct")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Bulatkan:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    listOf(100L to "Rp100", 500L to "Rp500", 1000L to "Rp1.000").forEach { (step, label) ->
                        FluentFilterChip(
                            label = label,
                            selected = roundingStep == step,
                            onClick = { roundingStep = step }
                        )
                    }
                }
            }
        }

        itemsIndexed(activeLines, key = { _, l -> "price_${l.lineId}" }) { _, line ->
            val newBuy = line.unitPriceFor(ReceiptMode.ACTUAL) ?: 0L
            val oldBuy = line.previousBuyPrice
            val buyDelta = if (oldBuy > 0L && newBuy > 0L) newBuy - oldBuy else 0L
            val currentSell = line.effectiveSellPrice
            val marginPct = line.marginPercent(ReceiptMode.ACTUAL)
            val isBelow = !line.isBonusFree && newBuy > 0L && currentSell < newBuy
            val (badgeBg, badgeFg, badgeText) = when {
                line.isBonusFree -> Triple(colors.navPillActiveBg, colors.accentBlue, "Bonus")
                isBelow -> Triple(colors.roseBg, colors.roseText, marginPct?.let { String.format(Locale.US, "Rugi %.1f%%", it) } ?: "Rugi")
                marginPct == null -> Triple(colors.inputBackground, MaterialTheme.colorScheme.onSurfaceVariant, "—")
                marginPct < 10.0 -> Triple(colors.amberBg, colors.amberText, String.format(Locale.US, "+%.1f%%", marginPct))
                else -> Triple(colors.emeraldBg, colors.emeraldText, String.format(Locale.US, "+%.1f%%", marginPct))
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.75.dp, colors.cardBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = line.displayName,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = alias.neutralForeground1,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = badgeBg,
                            border = BorderStroke(0.5.dp, badgeFg.copy(alpha = 0.25f))
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = badgeFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = buildString {
                                    append("Beli: ")
                                    if (oldBuy > 0L && oldBuy != newBuy) append("${FormatUtils.formatRupiah(oldBuy)} → ")
                                    append(if (newBuy > 0L) FormatUtils.formatRupiah(newBuy) else "—")
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = when {
                                    buyDelta > 0L -> colors.roseText
                                    buyDelta < 0L -> colors.emeraldText
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                text = if (line.previousSellPrice > 0L) {
                                    "Jual lama: ${FormatUtils.formatRupiah(line.previousSellPrice)}"
                                } else "Jual lama: Belum diatur",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(modifier = Modifier.weight(0.95f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Harga Jual Baru (Rp)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FluentTextBox(
                                value = if (currentSell > 0L) currentSell.toString() else "",
                                onValueChange = { raw ->
                                    if (raw.all(Char::isDigit)) {
                                        val nextSell = raw.toLongOrNull() ?: 0L
                                        onDraftChange(
                                            draft.copy(
                                                lines = draft.lines.map { existing ->
                                                    if (existing.lineId == line.lineId) {
                                                        existing.copy(sellPrice = nextSell, stagingSellPrice = nextSell)
                                                    } else existing
                                                }
                                            )
                                        )
                                    }
                                },
                                placeholder = "0",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GrnSummaryRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = (if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodySmall)
                .copy(fontFeatureSettings = "tnum"),
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CartSupplierPickerSheet(
    currentName: String,
    suppliers: List<SupplierEntity>,
    onDismiss: () -> Unit,
    onSelectExisting: (SupplierEntity) -> Unit,
    onCreateCustom: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = FluentTheme.colors
    var query by remember { mutableStateOf("") }
    val filtered = remember(suppliers, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) suppliers
        else suppliers.filter { it.name.lowercase().contains(q) || it.id.lowercase().contains(q) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { FluentSheetHandle() },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pilih Pemasok", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) {
                    FluentIcon(resId = FluentIcons.Dismiss, contentDescription = "Tutup", modifier = Modifier.size(20.dp))
                }
            }
            FluentSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Cari nama atau kode pemasok..."
            )
            if (query.isNotBlank() && filtered.none { it.name.equals(query.trim(), ignoreCase = true) }) {
                FluentSecondaryButton(
                    text = "Gunakan \"${query.trim()}\" (Baru)",
                    leadingIcon = FluentIcons.Add,
                    onClick = { onCreateCustom(query.trim()) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            LazyColumn(
                modifier = Modifier.height(320.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(filtered, key = { _, s -> s.id }) { _, sup ->
                    val isCurrent = sup.name.equals(currentName, ignoreCase = true)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectExisting(sup) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isCurrent) colors.navPillActiveBg else colors.inputBackground.copy(alpha = 0.5f),
                        border = BorderStroke(0.75.dp, if (isCurrent) colors.accentBlue else colors.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sup.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${sup.id} • ${sup.city.ifBlank { "-" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isCurrent) {
                                FluentIcon(
                                    resId = FluentIcons.Checkmark,
                                    contentDescription = "Terpilih",
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
