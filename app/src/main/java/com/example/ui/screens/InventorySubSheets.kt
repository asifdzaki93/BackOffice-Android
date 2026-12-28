package com.example.ui.screens

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.api.KartuStokRow
import com.example.data.api.LowStockSuggestionRow
import com.example.data.api.RbacPermissions
import com.example.ui.FormatUtils
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentSubtleButton
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentTheme
import kotlinx.coroutines.flow.distinctUntilChanged

enum class InventoryTopAction {
    OPNAME,
    TOGGLE_MULTI_SELECT,
    QUICK_ADJUST,
    WAREHOUSE_MUTATION,
    BRANCH_MUTATION,
    ADJUSTMENT_HISTORY,
    WAREHOUSE_MUTATION_HISTORY,
    EXPORT_XLSX,
    EXPORT_CSV,
    RECALC_LEDGER
}

@Composable
fun InventoryOverflowMenuItems(
    rbac: RbacPermissions,
    isExcelDownloading: Boolean,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onAction: (InventoryTopAction) -> Unit
) {
    val colors = FluentTheme.colors
    val canQuickAdjust = rbac.canOpname || rbac.canWarehouseMutation
    val canRecalcLedger = rbac.canStoreSettings || rbac.canBackup

    if (rbac.canOpname) {
        DropdownMenuItem(
            text = { Text("Stok Opname", fontWeight = FontWeight.SemiBold) },
            leadingIcon = {
                FluentIcon(resId = FluentIcons.BarcodeScanner, tint = colors.accentBlue, modifier = Modifier.size(18.dp))
            },
            onClick = {
                onDismiss()
                onAction(InventoryTopAction.OPNAME)
            },
            modifier = Modifier.testTag("inv_menu_opname")
        )
    }
    DropdownMenuItem(
        text = { Text("Pilih Banyak Barang") },
        leadingIcon = {
            FluentIcon(resId = FluentIcons.CheckmarkCircleFilled, modifier = Modifier.size(18.dp))
        },
        onClick = {
            onDismiss()
            onAction(InventoryTopAction.TOGGLE_MULTI_SELECT)
        },
        modifier = Modifier.testTag("inv_menu_multi_select")
    )
    HorizontalDivider(color = colors.dividerColor)
    if (canQuickAdjust) {
        DropdownMenuItem(
            text = { Text("Koreksi Stok") },
            leadingIcon = {
                FluentIcon(resId = FluentIcons.Edit, modifier = Modifier.size(18.dp))
            },
            onClick = {
                onDismiss()
                onAction(InventoryTopAction.QUICK_ADJUST)
            },
            modifier = Modifier.testTag("inv_menu_quick_adjust")
        )
    }
    if (rbac.canWarehouseMutation) {
        DropdownMenuItem(
            text = { Text("Mutasi Gudang") },
            leadingIcon = {
                FluentIcon(resId = FluentIcons.ArrowSwap, modifier = Modifier.size(18.dp))
            },
            onClick = {
                onDismiss()
                onAction(InventoryTopAction.WAREHOUSE_MUTATION)
            },
            modifier = Modifier.testTag("inv_menu_warehouse_mutation")
        )
    }
    if (rbac.canBranchMutation) {
        DropdownMenuItem(
            text = { Text("Mutasi Cabang") },
            leadingIcon = {
                FluentIcon(resId = FluentIcons.Add, modifier = Modifier.size(18.dp))
            },
            onClick = {
                onDismiss()
                onAction(InventoryTopAction.BRANCH_MUTATION)
            },
            modifier = Modifier.testTag("inv_menu_branch_mutation")
        )
    }
    if (canQuickAdjust || rbac.canWarehouseMutation || rbac.canBranchMutation) {
        HorizontalDivider(color = colors.dividerColor)
    }
    DropdownMenuItem(
        text = { Text("Histori Penyesuaian") },
        leadingIcon = {
            FluentIcon(resId = FluentIcons.DocumentTable, modifier = Modifier.size(18.dp))
        },
        onClick = {
            onDismiss()
            onAction(InventoryTopAction.ADJUSTMENT_HISTORY)
        },
        modifier = Modifier.testTag("inv_menu_adjustment_history")
    )
    DropdownMenuItem(
        text = { Text("Histori Mutasi Gudang") },
        leadingIcon = {
            FluentIcon(resId = FluentIcons.ArrowSwap, modifier = Modifier.size(18.dp))
        },
        onClick = {
            onDismiss()
            onAction(InventoryTopAction.WAREHOUSE_MUTATION_HISTORY)
        },
        modifier = Modifier.testTag("inv_menu_wh_mutation_history")
    )
    HorizontalDivider(color = colors.dividerColor)
    DropdownMenuItem(
        text = { Text("Ekspor Excel (.xlsx)") },
        leadingIcon = {
            FluentIcon(resId = FluentIcons.Download, modifier = Modifier.size(18.dp))
        },
        enabled = !isExcelDownloading,
        onClick = {
            onDismiss()
            onAction(InventoryTopAction.EXPORT_XLSX)
        },
        modifier = Modifier.testTag("inv_menu_export_xlsx")
    )
    DropdownMenuItem(
        text = { Text("Ekspor CSV (.csv)") },
        leadingIcon = {
            FluentIcon(resId = FluentIcons.DocumentTable, modifier = Modifier.size(18.dp))
        },
        enabled = !isExcelDownloading,
        onClick = {
            onDismiss()
            onAction(InventoryTopAction.EXPORT_CSV)
        },
        modifier = Modifier.testTag("inv_menu_export_csv")
    )
    if (canRecalcLedger) {
        DropdownMenuItem(
            text = { Text("Hitung Ulang Kartu Stok") },
            leadingIcon = {
                FluentIcon(resId = FluentIcons.ArrowReset, modifier = Modifier.size(18.dp))
            },
            enabled = !isSubmitting,
            onClick = {
                onDismiss()
                onAction(InventoryTopAction.RECALC_LEDGER)
            },
            modifier = Modifier.testTag("inv_menu_recalc_ledger")
        )
    }
}

/**
 * Drawer modal Kartu Stok per produk yang dibuka langsung dari aksi barang di Stok Gudang
 * maupun navigasi langsung dari Master Data / Detail Produk.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KartuStokBottomSheet(
    itemCode: String,
    matchedItem: MasterItemEntity?,
    rows: List<KartuStokRow>,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    page: Int,
    sortDesc: Boolean,
    errorMessage: String?,
    canRecalc: Boolean,
    isSubmitting: Boolean,
    onToggleSort: () -> Unit,
    onRecalc: () -> Unit,
    onLoadMore: (nextPage: Int) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    val listState = rememberLazyListState()

    LaunchedEffect(listState, hasMore, isLoading, isLoadingMore, rows.size) {
        if (!hasMore || isLoading || isLoadingMore) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= (total - 6).coerceAtLeast(0)
        }
            .distinctUntilChanged()
            .collect { nearEnd ->
                if (nearEnd) onLoadMore(page + 1)
            }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { FluentSheetHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp)
                .testTag("kartu_stok_bottom_sheet"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Kartu Stok Barang",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Riwayat masuk–keluar dan saldo berjalan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FluentSubtleButton(
                    text = "Tutup",
                    onClick = onDismiss,
                    modifier = Modifier.testTag("kartu_stok_sheet_close_btn")
                )
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!errorMessage.isNullOrBlank()) {
                    item(key = "kartu_sheet_error") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FluentInfoBar(message = errorMessage, severity = InfoBarSeverity.WARNING)
                            FluentSecondaryButton(
                                text = "Coba Lagi",
                                leadingIcon = FluentIcons.ArrowSync,
                                onClick = onRetry,
                                modifier = Modifier.testTag("kartu_stok_sheet_retry_btn")
                            )
                        }
                    }
                }

                item(key = "kartu_sheet_summary") {
                    KartuStokSummaryHeader(
                        itemCode = itemCode,
                        matchedItem = matchedItem,
                        rows = rows,
                        sortDesc = sortDesc,
                        canRecalc = canRecalc,
                        isSubmitting = isSubmitting,
                        onToggleSort = onToggleSort,
                        onRecalc = onRecalc
                    )
                }

                if (isLoading && rows.isEmpty()) {
                    item(key = "kartu_sheet_loading") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Memuat riwayat kartu stok…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                } else if (rows.isEmpty()) {
                    item(key = "kartu_sheet_empty") {
                        FluentCard(
                            contentPadding = PaddingValues(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Belum ada riwayat kartu stok untuk $itemCode.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    item(key = "kartu_sheet_rows_header") {
                        Surface(
                            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                            color = colors.cardBackground,
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            InventorySectionHeader(
                                text = "RIWAYAT MUTASI BARANG",
                                trailingText = "${rows.size} baris"
                            )
                        }
                    }
                    itemsIndexed(
                        items = rows,
                        key = { idx, row -> "${row.noTrans}|${row.tanggal}|$idx" }
                    ) { idx, row ->
                        val isLast = idx == rows.lastIndex
                        Surface(
                            shape = if (isLast) RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp) else RoundedCornerShape(0.dp),
                            color = colors.cardBackground,
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = "${row.noTrans} • ${row.periodeAtauJenis}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = row.tanggal,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    val deltaLabel = when {
                                        row.masuk > 0 -> "+${row.masuk.toInt()}"
                                        row.keluar > 0 -> "-${row.keluar.toInt()}"
                                        else -> "0"
                                    }
                                    Text(
                                        text = deltaLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            row.masuk > 0 -> colors.emeraldText
                                            row.keluar > 0 -> colors.roseText
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                    Text(
                                        text = "Saldo ${row.saldoAkhir.toInt()}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (isLoadingMore) {
                        item(key = "kartu_sheet_loading_more") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Memuat riwayat berikutnya…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else if (hasMore) {
                        item(key = "kartu_sheet_load_more") {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                FluentSecondaryButton(
                                    text = "Muat Lebih Banyak",
                                    onClick = { onLoadMore(page + 1) },
                                    modifier = Modifier.testTag("kartu_stok_load_more_btn")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Konten tab Restok (PO): menampilkan daftar pesanan belanja (PO terbuka / belum diterima),
 * serta tombol cepat Saran Kritis (N) agar barang yang belum di-PO mudah dipilih ulang.
 */
@Composable
internal fun RestockPoTabContent(
    waitingPos: List<PurchaseOrderEntity>,
    criticalCount: Int,
    canCreatePo: Boolean = true,
    onCreatePo: () -> Unit = {},
    onOpenCriticalSuggestions: () -> Unit,
    onOpenPo: (PurchaseOrderEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "restock_po_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${waitingPos.size} pesanan PO menunggu",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                FluentSecondaryButton(
                    text = "Saran Kritis ($criticalCount)",
                    leadingIcon = FluentIcons.WarningFilled,
                    onClick = onOpenCriticalSuggestions,
                    modifier = Modifier.testTag("inv_restock_suggestions_btn")
                )
            }
        }

        if (waitingPos.isEmpty()) {
            item(key = "restock_po_empty") {
                FluentCard(
                    contentPadding = PaddingValues(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FluentIcon(
                            resId = FluentIcons.CartRegular,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(26.dp)
                        )
                        Text("Belum ada PO terbuka", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Pilih barang dari Stok Gudang (tekan lama / centang) atau buka Saran Kritis untuk membuat PO baru ke pemasok.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item(key = "restock_po_list_card") {
                FluentCard(
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    InventorySectionHeader(
                        text = "DAFTAR PESANAN PEMBELIAN (PO)",
                        trailingText = "${waitingPos.size} PO"
                    )
                    HorizontalDivider(color = colors.dividerColor)
                    Column(modifier = Modifier.fillMaxWidth()) {
                        waitingPos.forEachIndexed { idx, po ->
                            if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                            val itemCount = remember(po.itemsSummary) { po.lineItems.size }
                            val isSent = po.status.equals("Dikirim", ignoreCase = true)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp)
                                    .clickable(role = Role.Button) { onOpenPo(po) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("inv_restock_po_row_${po.poNumber}"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = po.supplier.ifBlank { po.poNumber },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append(po.poNumber)
                                            if (itemCount > 0) append(" • $itemCount item")
                                            if (po.dateIso.isNotBlank()) append(" • ${po.dateIso}")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = FormatUtils.formatRupiah(po.total),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = colors.accentBlue
                                    )
                                }
                                StatusBadge(
                                    text = po.status.ifBlank { "Menunggu" },
                                    textColor = if (isSent) colors.accentBlue else colors.amberText,
                                    backgroundColor = if (isSent) colors.navPillActiveBg else colors.amberBg
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Sheet modal Saran Kritis (barang menipis/habis yang belum ada di PO terbuka).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RestockSuggestionSheet(
    suggestions: List<LowStockSuggestionRow>,
    isLoading: Boolean,
    errorMessage: String?,
    fromServer: Boolean,
    onRefresh: () -> Unit,
    onCreatePoDraft: (List<LowStockSuggestionRow>) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { FluentSheetHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .testTag("inv_restock_suggestion_sheet")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Saran Restok Kritis",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Barang habis/menipis yang belum masuk daftar PO terbuka.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FluentSubtleButton(text = "Tutup", onClick = onDismiss)
            }
            Box(modifier = Modifier.weight(1f)) {
                RestockTabContent(
                    suggestions = suggestions,
                    isLoading = isLoading,
                    errorMessage = errorMessage,
                    fromServer = fromServer,
                    onRefresh = onRefresh,
                    onCreatePoDraft = { picked ->
                        onDismiss()
                        onCreatePoDraft(picked)
                    }
                )
            }
        }
    }
}

/**
 * Dark Floating Command Bar bergaya Master Barang untuk multi-select Stok Gudang:
 * lencana jumlah biru + chip horizontal (Buat PO, Gudang, Cabang, Koreksi, Ekspor).
 */
@Composable
internal fun FloatingInventoryMassActionBar(
    selectedCount: Int,
    canCreatePo: Boolean,
    canWarehouseMutation: Boolean,
    canBranchMutation: Boolean,
    canQuickAdjust: Boolean,
    onCreatePo: () -> Unit,
    onWarehouseMutation: () -> Unit,
    onBranchMutation: () -> Unit,
    onQuickAdjust: () -> Unit,
    onEditThresholds: () -> Unit = {},
    onExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.commandBarBg,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("inv_mass_action_bar")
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
                    text = selectedCount.toString(),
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
                if (canCreatePo) {
                    InventoryCommandChip(
                        label = "Buat PO",
                        iconRes = FluentIcons.CartRegular,
                        background = FluentBlue,
                        contentColor = Color.White,
                        testTag = "inv_mass_action_po_btn",
                        onClick = onCreatePo
                    )
                }
                if (canWarehouseMutation) {
                    InventoryCommandChip(
                        label = "Gudang",
                        iconRes = FluentIcons.ArrowSwap,
                        background = colors.commandBarChipBg,
                        contentColor = colors.commandBarContent,
                        testTag = "inv_mass_action_wh_btn",
                        onClick = onWarehouseMutation
                    )
                }
                if (canBranchMutation) {
                    InventoryCommandChip(
                        label = "Cabang",
                        iconRes = FluentIcons.Add,
                        background = colors.commandBarChipBg,
                        contentColor = colors.commandBarContent,
                        testTag = "inv_mass_action_branch_btn",
                        onClick = onBranchMutation
                    )
                }
                if (canQuickAdjust) {
                    InventoryCommandChip(
                        label = "Koreksi",
                        iconRes = FluentIcons.Edit,
                        background = colors.commandBarChipBg,
                        contentColor = colors.commandBarContent,
                        testTag = "inv_mass_action_adjust_btn",
                        onClick = onQuickAdjust
                    )
                }
                InventoryCommandChip(
                    label = "Batas Stok",
                    iconRes = FluentIcons.Settings,
                    background = colors.commandBarChipBg,
                    contentColor = colors.commandBarContent,
                    testTag = "inv_mass_action_threshold_btn",
                    onClick = onEditThresholds
                )
                InventoryCommandChip(
                    label = "Ekspor",
                    iconRes = FluentIcons.Download,
                    background = colors.commandBarChipBg,
                    contentColor = colors.commandBarContent,
                    testTag = "inv_mass_action_export_btn",
                    onClick = onExport
                )
            }
        }
    }
}

@Composable
private fun InventoryCommandChip(
    label: String,
    @DrawableRes iconRes: Int,
    background: Color,
    contentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag),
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
