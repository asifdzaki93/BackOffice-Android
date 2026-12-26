package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentTheme

/**
 * Segmented Switch 2-Alur Pembelian (Rencana PO vs Beli Langsung GRN)
 * tepat di bawah Top Bar tanpa judul duplikat.
 */
@Composable
fun PurchaseModeSegmentedSwitch(
    receiveImmediately: Boolean,
    onSelectMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        shape = RoundedCornerShape(12.dp),
        color = colors.inputBackground
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SegmentedModeTab(
                label = "Rencana PO",
                selected = !receiveImmediately,
                onClick = { onSelectMode(false) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("purchase_mode_po")
            )
            SegmentedModeTab(
                label = "Beli Langsung (GRN)",
                selected = receiveImmediately,
                onClick = { onSelectMode(true) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("purchase_mode_direct")
            )
        }
    }
}

@Composable
private fun SegmentedModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val alias = FluentTheme.alias
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(if (selected) FluentBlue else Color.Transparent)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) alias.brandForegroundOnBrand else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Strip Metadata Ringkas 1 baris: [Pemasok ▾] | Gudang: ... | [Cara Bayar ▾].
 * Menghemat ruang vertikal dan langsung membuka micro-drawer pemilih cepat saat diketuk.
 */
@Composable
fun PurchaseMetadataStrip(
    supplier: String,
    warehouse: String,
    paymentMethod: String,
    onClickSupplier: () -> Unit,
    onClickWarehouse: () -> Unit,
    onClickPayment: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = colors.dividerColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetadataDropdownPill(
                    text = "Pemasok: ${supplier.ifBlank { "Pilih" }}",
                    highlightMissing = supplier.isBlank(),
                    onClick = onClickSupplier,
                    modifier = Modifier.testTag("po_meta_supplier")
                )

                VerticalDivider(
                    modifier = Modifier.height(20.dp),
                    color = colors.dividerColor
                )

                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = onClickWarehouse)
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("po_meta_warehouse"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Gudang: ${warehouse.ifBlank { "Default server" }}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                VerticalDivider(
                    modifier = Modifier.height(20.dp),
                    color = colors.dividerColor
                )

                MetadataDropdownPill(
                    text = paymentMethod.ifBlank { "Tunai" },
                    highlightMissing = false,
                    onClick = onClickPayment,
                    modifier = Modifier.testTag("po_meta_payment")
                )
            }
            HorizontalDivider(color = colors.dividerColor)
        }
    }
}

@Composable
private fun MetadataDropdownPill(
    text: String,
    highlightMissing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val shape = RoundedCornerShape(9.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlightMissing) colors.roseText.copy(alpha = 0.6f) else colors.cardBorder
        ),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = if (highlightMissing) colors.roseText else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            FluentIcon(
                resId = FluentIcons.ChevronDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

/**
 * Toolbar aksi cepat 1 baris: Filter & Isi | Pilih Master | Saran Stok Menipis | Barcode.
 */
@Composable
fun PurchaseActionToolbar(
    receiveImmediately: Boolean,
    itemCount: Int,
    showPickFromMaster: Boolean,
    showLowStockSuggestions: Boolean,
    isSuggestionsLoading: Boolean,
    onFilterAndFill: () -> Unit,
    onPickFromMaster: () -> Unit,
    onOpenLowStock: () -> Unit,
    onScanBarcode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val sectionTitle = if (receiveImmediately) {
        "DAFTAR BARANG DIBELI ($itemCount)"
    } else {
        "DAFTAR BELANJA PO ($itemCount)"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = sectionTitle,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Primer: Filter & Isi
            Surface(
                onClick = onFilterAndFill,
                shape = RoundedCornerShape(9.dp),
                color = FluentBlue,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("new_po_open_filter_dialog_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FluentIcon(
                        resId = FluentIcons.Filter,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Filter & Isi",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }

            // Sekunder: Pilih Master
            if (showPickFromMaster) {
                Surface(
                    onClick = onPickFromMaster,
                    shape = RoundedCornerShape(9.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("new_po_pick_from_master_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FluentIcon(
                            resId = FluentIcons.BoxRegular,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Pilih Master",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Aksen Amber: Saran Stok Menipis
            if (showLowStockSuggestions) {
                Surface(
                    onClick = onOpenLowStock,
                    enabled = !isSuggestionsLoading,
                    shape = RoundedCornerShape(9.dp),
                    color = colors.amberBg,
                    border = BorderStroke(1.dp, colors.amberText.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("new_po_low_stock_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FluentIcon(
                            resId = FluentIcons.WarningFilled,
                            contentDescription = null,
                            tint = colors.amberText,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isSuggestionsLoading) "Memuat..." else "Saran Stok Menipis",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = colors.amberText
                        )
                    }
                }
            }

            // Ikon Scan Barcode
            Surface(
                onClick = onScanBarcode,
                shape = RoundedCornerShape(9.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("new_po_scan_barcode_button")
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    FluentIcon(
                        resId = FluentIcons.BarcodeScanner,
                        contentDescription = "Pindai barcode barang",
                        tint = if (alias.isDark) MaterialTheme.colorScheme.onSurface else alias.neutralForeground1,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * Baris item datar 3-kolom padat (sesuai referensi Rencana PO):
 * Kiri: Nama + SKU • @Harga/satuan (+ pratinjau catatan biru halus)
 * Tengah: Lencana Multi-Satuan / Single-Unit (ketuk untuk buka Micro-Drawer Edit Item)
 * Kanan: Stepper gabungan [ − | qty | + ] satuan + Subtotal tebal di bawahnya.
 */
@Composable
fun PurchaseDenseItemRow(
    index: Int,
    name: String,
    sku: String,
    qty: Int,
    effectiveUnit: String,
    isMultiUnit: Boolean,
    unitCost: Long,
    note: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onOpenDetailDrawer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val lineTotal = unitCost * qty.toLong()
    val unitDisplay = effectiveUnit.ifBlank { "pcs" }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("po_line_row_$index"),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onOpenDetailDrawer)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Kolom Kiri: Nama Barang, SKU + @Harga/satuan, Catatan preview
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            if (sku.isNotBlank()) append("SKU: $sku • ")
                            append("@ ")
                            append(if (unitCost > 0L) FormatUtils.formatRupiah(unitCost) else "Rp 0")
                            append("/$unitDisplay")
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (note.isNotBlank()) {
                        Text(
                            text = "Catatan: $note",
                            style = MaterialTheme.typography.labelSmall,
                            color = alias.brandForeground1,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Kolom Tengah: Lencana Multi-Satuan / Single-Unit
                Surface(
                    onClick = onOpenDetailDrawer,
                    shape = RoundedCornerShape(7.dp),
                    color = if (isMultiUnit) {
                        alias.brandBackground2.copy(alpha = if (alias.isDark) 0.35f else 0.72f)
                    } else {
                        colors.inputBackground
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("po_line_badge_$index")
                ) {
                    Text(
                        text = if (isMultiUnit) "Multi-Satuan" else "Single-Unit",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = if (isMultiUnit) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                // Kolom Kanan: Joined Stepper + satuan + Subtotal tebal di bawah
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        JoinedCompactStepper(
                            index = index,
                            qty = qty,
                            onDecrement = onDecrement,
                            onIncrement = onIncrement,
                            onClickQty = onOpenDetailDrawer
                        )
                        Text(
                            text = unitDisplay,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.widthIn(min = 24.dp, max = 40.dp)
                        )
                    }
                    Text(
                        text = if (lineTotal > 0L) FormatUtils.formatRupiah(lineTotal) else "Rp 0",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
            HorizontalDivider(
                color = colors.dividerColor,
                modifier = Modifier.padding(horizontal = 14.dp)
            )
        }
    }
}

@Composable
private fun JoinedCompactStepper(
    index: Int,
    qty: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onClickQty: () -> Unit
) {
    val colors = FluentTheme.colors
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .border(1.dp, colors.cardBorder, shape)
            .background(MaterialTheme.colorScheme.surface),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(width = 30.dp, height = 30.dp)
                .clickable(role = Role.Button, onClick = onDecrement)
                .testTag("po_line_dec_$index"),
            contentAlignment = Alignment.Center
        ) {
            FluentIcon(
                resId = FluentIcons.SubtractSmall,
                contentDescription = "Kurangi jumlah",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp)
            )
        }
        VerticalDivider(modifier = Modifier.height(20.dp), color = colors.dividerColor)
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .widthIn(min = 32.dp)
                .height(30.dp)
                .clickable(role = Role.Button, onClick = onClickQty)
                .padding(horizontal = 6.dp)
                .testTag("po_line_qty_$index"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = qty.toString(),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        }
        VerticalDivider(modifier = Modifier.height(20.dp), color = colors.dividerColor)
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(width = 30.dp, height = 30.dp)
                .clickable(role = Role.Button, onClick = onIncrement)
                .testTag("po_line_inc_$index"),
            contentAlignment = Alignment.Center
        ) {
            FluentIcon(
                resId = FluentIcons.AddSmall,
                contentDescription = "Tambah jumlah",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

/**
 * Kartu Lipat Opsional Terpadu:
 * Menggabungkan Faktur, Potongan, Biaya Lain, Bayar/DP, Cicilan, Jatuh Tempo,
 * Subtotal Manual, Catatan Transaksi, serta Petugas Belanja/ETA/PDF (khusus PO).
 */
@Composable
fun PurchaseOptionalDetailsCard(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    receiveImmediately: Boolean,
    filledCount: Int,
    computedSubtotal: Long,
    grandTotal: Long = computedSubtotal,
    paymentMethod: String = "",
    noFaktur: String,
    onNoFakturChange: (String) -> Unit,
    potonganText: String,
    onPotonganChange: (String) -> Unit,
    biayaLainText: String,
    onBiayaLainChange: (String) -> Unit,
    jmlBayarText: String,
    onJmlBayarChange: (String) -> Unit,
    jmlCicilanText: String,
    onJmlCicilanChange: (String) -> Unit,
    dueDateIso: String,
    onDueDateIsoChange: (String) -> Unit,
    manualTotalText: String,
    onManualTotalChange: (String) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit,
    assignedBuyer: String,
    buyerOptions: List<String>,
    onSelectBuyer: (String) -> Unit,
    eta: String,
    onEtaChange: (String) -> Unit,
    openPdfAfterSave: Boolean,
    onToggleOpenPdf: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "po_optional_chevron"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(role = Role.Button, onClick = onToggleExpanded)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("po_optional_card_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Faktur, Potongan, Biaya & Catatan",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (filledCount > 0) {
                        alias.brandBackground2.copy(alpha = if (alias.isDark) 0.35f else 0.65f)
                    } else {
                        colors.inputBackground
                    }
                ) {
                    Text(
                        text = if (filledCount > 0) "$filledCount terisi" else "Opsional",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = if (filledCount > 0) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                FluentIcon(
                    resId = FluentIcons.ChevronDown,
                    contentDescription = if (expanded) "Tutup bagian opsional" else "Buka bagian opsional",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(16.dp)
                        .rotate(chevronRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = colors.dividerColor)

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("No. Faktur / Surat Jalan")
                        FluentTextBox(
                            value = noFaktur,
                            onValueChange = onNoFakturChange,
                            placeholder = "Otomatis jika dikosongkan"
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel("Potongan (Rp)")
                            FluentTextBox(
                                value = potonganText,
                                onValueChange = { if (it.all(Char::isDigit)) onPotonganChange(it) },
                                placeholder = "0",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel("Biaya Lain (Rp)")
                            FluentTextBox(
                                value = biayaLainText,
                                onValueChange = { if (it.all(Char::isDigit)) onBiayaLainChange(it) },
                                placeholder = "0",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel("Bayar / DP (Rp)")
                            FluentTextBox(
                                value = jmlBayarText,
                                onValueChange = { if (it.all(Char::isDigit)) onJmlBayarChange(it) },
                                placeholder = "Auto sesuai cara bayar",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                        Column(modifier = Modifier.weight(0.75f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel("Jml Cicilan")
                            FluentTextBox(
                                value = jmlCicilanText,
                                onValueChange = { if (it.all(Char::isDigit)) onJmlCicilanChange(it) },
                                placeholder = "0",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                    }

                    val isCreditMode = paymentMethod.contains("kredit", true) ||
                        paymentMethod.contains("credit", true) ||
                        paymentMethod.contains("tempo", true) ||
                        ((jmlCicilanText.toIntOrNull() ?: 0) > 0)
                    if (isCreditMode && grandTotal > 0L) {
                        val dpAmount = jmlBayarText.toLongOrNull() ?: 0L
                        val dpExceedsTotal = dpAmount > grandTotal
                        val sisaKredit = (grandTotal - dpAmount).coerceAtLeast(0L)
                        val cicilanCount = jmlCicilanText.toIntOrNull() ?: 0
                        val estimasiCicilan = if (cicilanCount > 0 && sisaKredit > 0L) {
                            (sisaKredit + cicilanCount - 1) / cicilanCount
                        } else 0L
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (dpExceedsTotal) colors.roseBg.copy(alpha = 0.7f)
                            else if (sisaKredit == 0L) colors.emeraldBg.copy(alpha = 0.65f)
                            else colors.navPillActiveBg.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("po_credit_preview_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Pratinjau Pembelian Kredit",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (dpExceedsTotal) colors.roseText else colors.accentBlue
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Total Belanja", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(FormatUtils.formatRupiah(grandTotal), style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.Medium)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("DP / Dibayar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(FormatUtils.formatRupiah(dpAmount), style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.Medium)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Sisa Kredit", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = FormatUtils.formatRupiah(sisaKredit),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = if (sisaKredit == 0L) colors.emeraldText else colors.amberText,
                                        modifier = Modifier.testTag("po_credit_remaining_value")
                                    )
                                }
                                if (cicilanCount > 0 && sisaKredit > 0L) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Estimasi ($cicilanCount× cicilan)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            text = "${FormatUtils.formatRupiah(estimasiCicilan)} / bln",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.accentBlue,
                                            modifier = Modifier.testTag("po_credit_installment_value")
                                        )
                                    }
                                }
                                if (dpExceedsTotal) {
                                    Text(
                                        text = "Peringatan: DP melebihi total belanja.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.roseText
                                    )
                                }
                                Text(
                                    text = "Pembaruan harga jual mengikuti pengaturan server (UPDATE_HRGJUAL).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Jatuh Tempo (YYYY-MM-DD)")
                        FluentTextBox(
                            value = dueDateIso,
                            onValueChange = onDueDateIsoChange,
                            placeholder = "Otomatis sesuai termin bayar",
                            leadingIcon = FluentIcons.Calendar
                        )
                    }

                    if (!receiveImmediately) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1.15f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Petugas Belanja")
                                FluentDropdownChip(
                                    selectedLabel = assignedBuyer,
                                    options = buyerOptions,
                                    onSelect = onSelectBuyer,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Column(modifier = Modifier.weight(0.85f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Target ETA")
                                FluentTextBox(
                                    value = eta,
                                    onValueChange = onEtaChange,
                                    placeholder = "27 Des 2026"
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = colors.dividerColor)

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel(
                            if (receiveImmediately) "Subtotal / Total Manual (Rp)" else "Estimasi Anggaran Manual (Rp)"
                        )
                        FluentTextBox(
                            value = manualTotalText,
                            onValueChange = { if (it.all(Char::isDigit)) onManualTotalChange(it) },
                            placeholder = if (computedSubtotal > 0L) {
                                "Otomatis: ${FormatUtils.formatRupiah(computedSubtotal)}"
                            } else {
                                "Isi bila tanpa rincian barang"
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.testTag("new_po_total_input")
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Catatan Transaksi")
                        FluentTextBox(
                            value = notes,
                            onValueChange = onNotesChange,
                            placeholder = if (receiveImmediately) {
                                "Catatan penerimaan / promo pemasok..."
                            } else {
                                "Instruksi belanja untuk petugas..."
                            },
                            modifier = Modifier.testTag("po_transaction_notes_input")
                        )
                    }

                    if (!receiveImmediately) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Checkbox) { onToggleOpenPdf(!openPdfAfterSave) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FluentCheckBox(
                                checked = openPdfAfterSave,
                                onCheckedChange = onToggleOpenPdf,
                                contentDesc = "Buka pratinjau PDF PO setelah simpan"
                            )
                            Text(
                                text = "Langsung buka pratinjau PDF PO setelah simpan",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Sticky Footer permanen di bawah layar (dengan navigationBarsPadding + imePadding)
 * menampilkan Total (N SKU • M unit), grand total Rp, tombol Draf, dan Buat PO / Simpan GRN.
 */
@Composable
fun PurchaseStickyFooterBar(
    skuCount: Int,
    totalUnits: Int,
    grandTotal: Long,
    hasAdjustment: Boolean,
    receiveImmediately: Boolean,
    onSaveDraft: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("purchase_editor_sticky_footer"),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            HorizontalDivider(color = colors.dividerColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = buildString {
                            append("Total ($skuCount SKU • $totalUnits unit)")
                            if (hasAdjustment) append(" • Neto")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = FormatUtils.formatRupiah(grandTotal),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FluentSecondaryButton(
                    text = "Draf",
                    onClick = onSaveDraft,
                    modifier = Modifier.testTag("purchase_editor_save_draft_button")
                )

                FluentPrimaryButton(
                    text = if (receiveImmediately) "Simpan GRN" else "Buat PO",
                    onClick = onSubmit,
                    modifier = Modifier.testTag("purchase_editor_submit_button")
                )
            }
        }
    }
}
