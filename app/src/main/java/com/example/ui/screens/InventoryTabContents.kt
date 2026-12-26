package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MasterItemEntity
import com.example.data.api.GudangStockRow
import com.example.data.api.InventoryOverviewSummary
import com.example.data.api.KartuStokRow
import com.example.data.api.LowStockSuggestionRow
import com.example.data.api.UnitConversionRow
import com.example.ui.FormatUtils
import com.example.ui.components.FluentCheckBox
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPillButton
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentSubtleButton
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentTheme

@Composable
internal fun InventoryKpiStrip(
    summary: InventoryOverviewSummary,
    isLoading: Boolean,
    onTapOutOfStock: () -> Unit,
    onTapLowStock: () -> Unit,
    onTapAccuracy: () -> Unit
) {
    val colors = FluentTheme.colors
    val accuracyPct = summary.lastOpnameAccuracyPercent
    val (accuracyFg, accuracyBg) = when {
        accuracyPct == null -> MaterialTheme.colorScheme.onSurfaceVariant to colors.inputBackground
        accuracyPct >= 95 -> colors.emeraldText to colors.emeraldBg
        accuracyPct >= 80 -> colors.amberText to colors.amberBg
        else -> colors.roseText to colors.roseBg
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CompactKpiChip(
            label = "Nilai Aset",
            value = if (isLoading && summary.totalStockValue == 0L) "…" else compactRupiahShort(summary.totalStockValue),
            valueColor = MaterialTheme.colorScheme.onSurface,
            bgColor = colors.inputBackground,
            onClick = null,
            tag = "inv_kpi_asset",
            modifier = Modifier.weight(1.18f)
        )
        CompactKpiChip(
            label = "Habis",
            value = summary.outOfStockCount.toString(),
            valueColor = if (summary.outOfStockCount > 0) colors.roseText else MaterialTheme.colorScheme.onSurface,
            bgColor = if (summary.outOfStockCount > 0) colors.roseBg else colors.inputBackground,
            onClick = onTapOutOfStock,
            tag = "inv_kpi_out",
            modifier = Modifier.weight(0.92f)
        )
        CompactKpiChip(
            label = "Menipis",
            value = summary.lowStockCount.toString(),
            valueColor = if (summary.lowStockCount > 0) colors.amberText else MaterialTheme.colorScheme.onSurface,
            bgColor = if (summary.lowStockCount > 0) colors.amberBg else colors.inputBackground,
            onClick = onTapLowStock,
            tag = "inv_kpi_low",
            modifier = Modifier.weight(0.92f)
        )
        CompactKpiChip(
            label = "Akurasi",
            value = accuracyPct?.let { "$it%" } ?: "—",
            valueColor = accuracyFg,
            bgColor = accuracyBg,
            onClick = onTapAccuracy,
            tag = "inv_kpi_accuracy",
            modifier = Modifier.weight(0.98f)
        )
    }
}

@Composable
private fun CompactKpiChip(
    label: String,
    value: String,
    valueColor: Color,
    bgColor: Color,
    onClick: (() -> Unit)?,
    tag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(
                if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick)
                else Modifier
            )
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun CompactGudangStockRow(
    row: GudangStockRow,
    minThreshold: Int,
    rackLabel: String? = null,
    onClick: () -> Unit
) {
    val colors = FluentTheme.colors
    val stockInt = row.stokAkhir.toInt()
    val (fg, bg) = when {
        stockInt <= 0 -> colors.roseText to colors.roseBg
        minThreshold > 0 && stockInt <= minThreshold -> colors.amberText to colors.amberBg
        else -> colors.emeraldText to colors.emeraldBg
    }
    val metaLine = remember(row.kodeBarang, row.kodeGudang, rackLabel) {
        listOfNotNull(
            row.kodeBarang.trim().takeIf { it.isNotEmpty() },
            rackLabel?.trim()?.takeIf { it.isNotEmpty() && it != "-" }?.let { "Rak $it" },
            row.kodeGudang.trim().takeIf { it.isNotEmpty() }
        ).joinToString(" • ")
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("inv_stock_row_${row.kodeBarang}"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = row.namaBarang.ifBlank { row.kodeBarang },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (metaLine.isNotEmpty()) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        StatusBadge(
            text = "$stockInt ${row.satuan}",
            textColor = fg,
            backgroundColor = bg
        )
    }
}

@Composable
internal fun KartuStokSummaryHeader(
    itemCode: String,
    matchedItem: MasterItemEntity?,
    rows: List<KartuStokRow>,
    sortDesc: Boolean,
    canRecalc: Boolean,
    isSubmitting: Boolean,
    onToggleSort: () -> Unit,
    onRecalc: () -> Unit
) {
    val colors = FluentTheme.colors
    val totalIn = remember(rows) { rows.sumOf { it.masuk }.toInt() }
    val totalOut = remember(rows) { rows.sumOf { it.keluar }.toInt() }
    val lastBalance = remember(rows, sortDesc) {
        if (rows.isEmpty()) matchedItem?.stock ?: 0
        else if (sortDesc) rows.first().saldoAkhir.toInt()
        else rows.last().saldoAkhir.toInt()
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("kartu_stok_summary_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = matchedItem?.name ?: itemCode,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(itemCode)
                            if (matchedItem != null && matchedItem.rack.isNotBlank() && matchedItem.rack != "-") {
                                append(" • Rak ${matchedItem.rack}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                FluentPillButton(
                    text = if (sortDesc) "Terbaru" else "Terlama",
                    selected = false,
                    onClick = onToggleSort,
                    modifier = Modifier.testTag("kartu_stok_sort_toggle")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniLedgerStat("Masuk", "+$totalIn", colors.emeraldText, Modifier.weight(1f))
                MiniLedgerStat("Keluar", "-$totalOut", colors.roseText, Modifier.weight(1f))
                MiniLedgerStat("Saldo", "$lastBalance", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            }

            if (canRecalc) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    FluentSubtleButton(
                        text = if (isSubmitting) "Menghitung…" else "Hitung Ulang Saldo",
                        leadingIcon = FluentIcons.ArrowReset,
                        enabled = !isSubmitting,
                        onClick = onRecalc,
                        modifier = Modifier.testTag("kartu_stok_recalc_btn")
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniLedgerStat(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = FluentTheme.colors.inputBackground,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(
                value,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun RestockTabContent(
    suggestions: List<LowStockSuggestionRow>,
    isLoading: Boolean,
    errorMessage: String?,
    fromServer: Boolean,
    onRefresh: () -> Unit,
    onCreatePoDraft: (List<LowStockSuggestionRow>) -> Unit
) {
    val colors = FluentTheme.colors
    var supplierFilter by remember { mutableStateOf("Semua") }
    val selectedCodes = remember { mutableStateListOf<String>() }

    val supplierOptions = remember(suggestions) {
        listOf("Semua") + suggestions.map { it.pemasok }.filter { it.isNotBlank() && it != "-" }.distinct().sorted()
    }
    val visibleRows = remember(suggestions, supplierFilter) {
        if (supplierFilter == "Semua") suggestions
        else suggestions.filter { it.pemasok.equals(supplierFilter, true) }
    }
    val selectedRows = remember(visibleRows, selectedCodes.size) {
        visibleRows.filter { it.kodeBarang in selectedCodes }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FluentDropdownChip(
                        selectedLabel = if (supplierFilter == "Semua") "Pemasok: Semua" else supplierFilter,
                        options = supplierOptions,
                        onSelect = { supplierFilter = it },
                        modifier = Modifier.weight(1f)
                    )
                    FluentSecondaryButton(
                        text = "Muat",
                        onClick = onRefresh,
                        modifier = Modifier.testTag("inv_restock_refresh_btn")
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                item {
                    FluentInfoBar(message = errorMessage, severity = InfoBarSeverity.INFO)
                }
            }

            if (isLoading) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Menyiapkan usulan restok…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else if (visibleRows.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FluentIcon(resId = FluentIcons.CheckmarkCircleFilled, tint = colors.emeraldText, modifier = Modifier.size(26.dp))
                            Text("Stok aman semua", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Belum ada barang yang perlu dibeli ulang saat ini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${visibleRows.size} barang perlu restok" + if (fromServer) "" else " (stok lokal)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FluentSubtleButton(
                            text = if (selectedRows.size == visibleRows.size) "Batal Pilih" else "Pilih Semua",
                            onClick = {
                                if (selectedRows.size == visibleRows.size) {
                                    selectedCodes.clear()
                                } else {
                                    selectedCodes.clear()
                                    selectedCodes.addAll(visibleRows.map { it.kodeBarang })
                                }
                            },
                            modifier = Modifier.testTag("inv_restock_select_all_btn")
                        )
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            visibleRows.forEachIndexed { idx, row ->
                                if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                                val checked = row.kodeBarang in selectedCodes
                                val toggle = {
                                    if (checked) selectedCodes.remove(row.kodeBarang)
                                    else selectedCodes.add(row.kodeBarang)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .clickable(role = Role.Checkbox, onClick = { toggle() })
                                        .padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)
                                        .testTag("inv_restock_row_${row.kodeBarang}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.padding(horizontal = 8.dp)) {
                                        FluentCheckBox(
                                            checked = checked,
                                            onCheckedChange = { toggle() }
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(1.dp)
                                    ) {
                                        Text(
                                            text = row.namaBarang.ifBlank { row.kodeBarang },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Sisa ${row.stokAkhir}/${row.stokMin} ${row.satuan} • ${row.pemasok}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = if (row.stokAkhir <= 0) colors.roseText else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    StatusBadge(
                                        text = "+${row.suggestedQty} ${row.satuan}",
                                        textColor = colors.accentBlue,
                                        backgroundColor = colors.navPillActiveBg.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedRows.isNotEmpty()) {
            HorizontalDivider(color = colors.dividerColor)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val estTotal = remember(selectedRows) {
                        selectedRows.sumOf { it.suggestedQty.toLong() * it.hargaBeli.coerceAtLeast(0L) }
                    }
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "${selectedRows.size} barang dipilih",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (estTotal > 0L) {
                            Text(
                                text = "Est. ${FormatUtils.formatRupiah(estTotal)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    FluentPrimaryButton(
                        text = "Buat Draf PO",
                        leadingIcon = FluentIcons.CartRegular,
                        onClick = { onCreatePoDraft(selectedRows) },
                        modifier = Modifier.testTag("inv_restock_create_po_btn")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun InventoryItemActionSheet(
    row: GudangStockRow,
    matchedItem: MasterItemEntity?,
    canAdjust: Boolean,
    canOpname: Boolean,
    canWarehouseMutation: Boolean,
    onLoadItemUnits: (suspend (String) -> List<UnitConversionRow>)? = null,
    onDismiss: () -> Unit,
    onOpenKartuStok: () -> Unit,
    onOpenQuickAdjust: () -> Unit,
    onOpenOpnameForRack: (String?) -> Unit,
    onOpenMutationForItem: () -> Unit
) {
    val colors = FluentTheme.colors
    var unitConversions by remember(row.kodeBarang) {
        mutableStateOf<List<UnitConversionRow>>(emptyList())
    }
    LaunchedEffect(row.kodeBarang) {
        if (onLoadItemUnits != null) {
            unitConversions = runCatching { onLoadItemUnits(row.kodeBarang) }.getOrDefault(emptyList())
        }
    }
    val subtitleText = remember(row, matchedItem) {
        listOfNotNull(
            row.kodeBarang.trim().takeIf { it.isNotEmpty() },
            row.kodeGudang.trim().takeIf { it.isNotEmpty() },
            "Stok ${row.stokAkhir.toInt()} ${row.satuan}",
            matchedItem?.rack?.trim()?.takeIf { it.isNotEmpty() && it != "-" }?.let { "Rak $it" }
        ).joinToString(" • ")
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
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = row.namaBarang.ifBlank { row.kodeBarang },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (unitConversions.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        unitConversions.forEach { u ->
                            StatusBadge(
                                text = "1 ${u.kodeSatuan} = ${u.jmlKonversi} ${row.satuan}",
                                textColor = colors.accentBlue,
                                backgroundColor = colors.navPillActiveBg.copy(alpha = 0.65f)
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = colors.dividerColor)
            if (canAdjust) {
                SheetActionRow(
                    iconRes = FluentIcons.Edit,
                    title = "Koreksi Stok Cepat",
                    subtitle = "Sesuaikan stok fisik dengan kode alasan audit",
                    onClick = {
                        onDismiss()
                        onOpenQuickAdjust()
                    },
                    tag = "inv_action_adjust"
                )
            }
            SheetActionRow(
                iconRes = FluentIcons.DataTrending,
                title = "Lihat Kartu Stok",
                subtitle = "Cek riwayat barang masuk dan keluar",
                onClick = {
                    onDismiss()
                    onOpenKartuStok()
                },
                tag = "inv_action_kartu_stok"
            )
            if (canOpname) {
                SheetActionRow(
                    iconRes = FluentIcons.BarcodeScanner,
                    title = "Hitung di Stok Opname",
                    subtitle = if (!matchedItem?.rack.isNullOrBlank() && matchedItem?.rack != "-") {
                        "Fokuskan sesi opname ke Rak ${matchedItem?.rack}"
                    } else {
                        "Buka halaman Stok Opname"
                    },
                    onClick = {
                        onDismiss()
                        onOpenOpnameForRack(matchedItem?.rack)
                    },
                    tag = "inv_action_opname"
                )
            }
            if (canWarehouseMutation) {
                SheetActionRow(
                    iconRes = FluentIcons.ArrowSwap,
                    title = "Mutasi Barang Ini",
                    subtitle = "Pindahkan stok ke gudang lain",
                    onClick = {
                        onDismiss()
                        onOpenMutationForItem()
                    },
                    tag = "inv_action_mutate"
                )
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    iconRes: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = FluentTheme.colors.inputBackground,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FluentIcon(resId = iconRes, tint = FluentTheme.colors.accentBlue, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FluentIcon(resId = FluentIcons.ChevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        }
    }
}

private fun compactRupiahShort(amount: Long): String {
    val absVal = kotlin.math.abs(amount)
    return when {
        absVal >= 1_000_000_000L -> String.format(java.util.Locale("id", "ID"), "Rp%.1fM", amount / 1_000_000_000.0)
        absVal >= 1_000_000L -> String.format(java.util.Locale("id", "ID"), "Rp%.1fjt", amount / 1_000_000.0)
        absVal >= 1_000L -> "Rp${amount / 1_000L}rb"
        else -> "Rp$amount"
    }
}
