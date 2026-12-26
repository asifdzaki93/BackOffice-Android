package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MasterItemEntity
import com.example.data.api.GudangStockRow
import com.example.data.api.UnitConversionRow
import com.example.data.MasterItemSearchMatcher
import com.example.data.findByBarcodeOrCode
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.FluentCompactIconButton
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentFieldLabel
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentPillButton
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSearchField
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentSubtleButton
import com.example.ui.components.FluentTextBox
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentTheme

data class StockAdjustmentReason(
    val slug: String,
    val label: String
)

internal val STOCK_ADJUSTMENT_REASONS = listOf(
    StockAdjustmentReason("rusak_expired", "Rusak / Expired"),
    StockAdjustmentReason("hilang_susut", "Hilang / Susut"),
    StockAdjustmentReason("salah_input", "Salah Input"),
    StockAdjustmentReason("bonus_sample", "Bonus / Sample"),
    StockAdjustmentReason("lainnya", "Lainnya")
)

private data class SelectedAdjustmentItem(
    val kodeBarang: String,
    val namaBarang: String,
    val satuan: String,
    val stokSistem: Int,
    val kodeGudang: String
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun StockAdjustmentSheet(
    warehouses: List<String>,
    catalogItems: List<MasterItemEntity>,
    initialRow: GudangStockRow? = null,
    isSubmitting: Boolean = false,
    onLoadItemUnits: (suspend (String) -> List<UnitConversionRow>)? = null,
    onDismiss: () -> Unit,
    onSubmit: (
        kodeGudang: String,
        kodeBarang: String,
        stokFisik: Int,
        alasan: String,
        catatan: String
    ) -> Unit
) {
    val colors = FluentTheme.colors
    val catalogByCode = remember(catalogItems) {
        catalogItems.associateBy { it.id.uppercase() }
    }
    var selectedWarehouse by remember(warehouses, initialRow) {
        val prefilled = initialRow?.kodeGudang?.takeIf { it.isNotBlank() }?.let { raw ->
            warehouses.firstOrNull {
                it.equals(raw, true) || it.substringBefore(" - ").trim().equals(raw, true)
            } ?: raw
        }
        mutableStateOf(prefilled ?: warehouses.firstOrNull().orEmpty())
    }
    var selectedItem by remember(initialRow) {
        mutableStateOf(
            initialRow?.let { row ->
                val cat = catalogByCode[row.kodeBarang.uppercase()]
                SelectedAdjustmentItem(
                    kodeBarang = row.kodeBarang,
                    namaBarang = row.namaBarang.ifBlank { cat?.name ?: row.kodeBarang },
                    satuan = row.satuan.ifBlank { cat?.unit ?: "PCS" },
                    stokSistem = row.stokAkhir.toInt(),
                    kodeGudang = row.kodeGudang
                )
            }
        )
    }
    var pickerQuery by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }
    var qtyText by remember(selectedItem?.kodeBarang) {
        mutableStateOf((selectedItem?.stokSistem ?: 0).coerceAtLeast(0).toString())
    }
    var selectedReason by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var unitConversions by remember(selectedItem?.kodeBarang) {
        mutableStateOf<List<UnitConversionRow>>(emptyList())
    }

    LaunchedEffect(selectedItem?.kodeBarang) {
        val code = selectedItem?.kodeBarang
        if (!code.isNullOrBlank() && onLoadItemUnits != null) {
            unitConversions = runCatching { onLoadItemUnits(code) }.getOrDefault(emptyList())
        } else {
            unitConversions = emptyList()
        }
    }

    val compiledPickerQuery = remember(pickerQuery) { MasterItemSearchMatcher.CompiledQuery(pickerQuery) }
    val searchSuggestions = remember(catalogItems, compiledPickerQuery, selectedItem) {
        if (selectedItem != null) emptyList()
        else if (compiledPickerQuery.isEmpty) catalogItems.take(12)
        else catalogItems.filter { compiledPickerQuery.matches(it) }.take(15)
    }

    val parsedQty = qtyText.toIntOrNull()
    val systemQty = selectedItem?.stokSistem ?: 0
    val delta = if (parsedQty != null) parsedQty - systemQty else 0
    val canSubmit = selectedItem != null &&
        parsedQty != null &&
        parsedQty >= 0 &&
        selectedReason.isNotBlank() &&
        !isSubmitting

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
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 22.dp)
                .testTag("stock_adjustment_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Koreksi Stok Cepat",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Sesuaikan stok fisik per barang dengan kode alasan audit wajib.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (warehouses.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Gudang", required = true)
                    FluentDropdownChip(
                        selectedLabel = selectedWarehouse.ifBlank { warehouses.first() },
                        options = warehouses,
                        onSelect = { selectedWarehouse = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stock_adj_warehouse_dropdown")
                    )
                }
            }

            val currentItem = selectedItem
            if (currentItem == null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FluentFieldLabel("Pilih Barang", required = true)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FluentSearchField(
                            value = pickerQuery,
                            onValueChange = { pickerQuery = it },
                            placeholder = "Cari nama, PLU, atau barcode…",
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stock_adj_search_input")
                        )
                        FluentCompactIconButton(
                            iconRes = FluentIcons.BarcodeScanner,
                            contentDesc = "Scan barcode barang untuk koreksi",
                            onClick = { showScanner = true },
                            modifier = Modifier.testTag("stock_adj_scan_button")
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (searchSuggestions.isEmpty()) {
                            Text(
                                text = "Barang tidak ditemukan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        } else {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                searchSuggestions.forEachIndexed { idx, item ->
                                    if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clickable(role = Role.Button) {
                                                selectedItem = SelectedAdjustmentItem(
                                                    kodeBarang = item.id,
                                                    namaBarang = item.name,
                                                    satuan = item.unit.ifBlank { "PCS" },
                                                    stokSistem = item.stock,
                                                    kodeGudang = selectedWarehouse
                                                )
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                            .testTag("stock_adj_pick_${item.id}"),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 8.dp)
                                        ) {
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = listOf(item.id, item.sku.takeIf { it.isNotBlank() && it != item.id })
                                                    .filterNotNull()
                                                    .joinToString(" • "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                        Text(
                                            text = "${item.stock} ${item.unit.ifBlank { "PCS" }}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.inputBackground,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = currentItem.namaBarang,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOfNotNull(
                                        currentItem.kodeBarang,
                                        selectedWarehouse.takeIf { it.isNotBlank() }?.substringBefore(" - ")?.trim(),
                                        "Stok Sistem: ${currentItem.stokSistem} ${currentItem.satuan}"
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (initialRow == null) {
                                FluentSubtleButton(
                                    text = "Ganti",
                                    onClick = { selectedItem = null },
                                    modifier = Modifier.testTag("stock_adj_change_item_btn")
                                )
                            }
                        }

                        if (unitConversions.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                unitConversions.forEach { u ->
                                    StatusBadge(
                                        text = "1 ${u.kodeSatuan} = ${u.jmlKonversi} ${currentItem.satuan}",
                                        textColor = colors.accentBlue,
                                        backgroundColor = MaterialTheme.colorScheme.surface
                                    )
                                }
                            }
                        }
                    }
                }

                // Stepper Qty Fisik Baru + Preview Selisih
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FluentFieldLabel("Stok Fisik Baru (${currentItem.satuan})", required = true)
                        val deltaLabel = when {
                            parsedQty == null -> "—"
                            delta > 0 -> "Selisih +$delta"
                            delta < 0 -> "Selisih $delta"
                            else -> "Tidak berubah"
                        }
                        val (deltaFg, deltaBg) = when {
                            parsedQty == null || delta == 0 -> MaterialTheme.colorScheme.onSurfaceVariant to colors.inputBackground
                            delta > 0 -> colors.emeraldText to colors.emeraldBg
                            else -> colors.roseText to colors.roseBg
                        }
                        StatusBadge(
                            text = deltaLabel,
                            textColor = deltaFg,
                            backgroundColor = deltaBg
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.inputBackground,
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clickable(role = Role.Button) {
                                    val next = ((qtyText.toIntOrNull() ?: 0) - 1).coerceAtLeast(0)
                                    qtyText = next.toString()
                                }
                                .testTag("stock_adj_qty_minus")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                FluentIcon(
                                    resId = FluentIcons.SubtractSmall,
                                    contentDescription = "Kurangi stok fisik",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, colors.accentBlue),
                            modifier = Modifier
                                .width(116.dp)
                                .height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                BasicTextField(
                                    value = qtyText,
                                    onValueChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }
                                        qtyText = digits.take(7)
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    cursorBrush = SolidColor(colors.accentBlue),
                                    textStyle = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        fontFeatureSettings = "tnum",
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp)
                                        .testTag("stock_adj_qty_input")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.inputBackground,
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clickable(role = Role.Button) {
                                    val next = ((qtyText.toIntOrNull() ?: 0) + 1).coerceAtMost(9_999_999)
                                    qtyText = next.toString()
                                }
                                .testTag("stock_adj_qty_plus")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                FluentIcon(
                                    resId = FluentIcons.AddSmall,
                                    contentDescription = "Tambah stok fisik",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Alasan wajib
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FluentFieldLabel("Alasan Koreksi", required = true)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    STOCK_ADJUSTMENT_REASONS.forEach { reason ->
                        FluentPillButton(
                            text = reason.label,
                            selected = selectedReason == reason.label,
                            onClick = { selectedReason = reason.label },
                            modifier = Modifier.testTag("stock_adj_reason_${reason.slug}")
                        )
                    }
                }
                if (selectedReason.isBlank()) {
                    Text(
                        text = "Wajib pilih satu alasan agar tercatat di jejak audit.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Catatan opsional
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FluentFieldLabel("Catatan Tambahan (Opsional)", required = false)
                FluentTextBox(
                    value = noteText,
                    onValueChange = { noteText = it },
                    placeholder = "Contoh: 2 dus penyok saat bongkar muat",
                    modifier = Modifier.testTag("stock_adj_note_input")
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            FluentPrimaryButton(
                text = if (isSubmitting) "Menyimpan…" else "Simpan Koreksi",
                leadingIcon = FluentIcons.Save,
                enabled = canSubmit,
                onClick = {
                    val item = selectedItem ?: return@FluentPrimaryButton
                    val qty = parsedQty ?: return@FluentPrimaryButton
                    val whCode = selectedWarehouse.substringBefore(" - ").trim()
                        .ifBlank { item.kodeGudang }
                    onSubmit(whCode, item.kodeBarang, qty, selectedReason, noteText.trim())
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stock_adj_submit_btn")
            )
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(
            title = "Scan Barang Koreksi",
            subtitle = "Pindai barcode atau PLU untuk memilih barang yang akan dikoreksi.",
            onDismiss = { showScanner = false },
            onScanned = { raw ->
                showScanner = false
                val clean = raw.trim()
                val match = catalogItems.findByBarcodeOrCode(clean)
                    ?: catalogItems.firstOrNull { it.name.equals(clean, true) }
                if (match != null) {
                    selectedItem = SelectedAdjustmentItem(
                        kodeBarang = match.id,
                        namaBarang = match.name,
                        satuan = match.unit.ifBlank { "PCS" },
                        stokSistem = match.stock,
                        kodeGudang = selectedWarehouse
                    )
                } else {
                    pickerQuery = clean
                }
            }
        )
    }
}
