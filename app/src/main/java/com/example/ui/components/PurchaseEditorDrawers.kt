package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.api.LowStockSuggestionRow
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentTheme

/**
 * Menentukan apakah sebuah satuan tergolong kemasan majemuk (Multi-Satuan)
 * atau satuan berbeda dari satuan dasar katalog.
 */
fun isPurchaseMultiUnit(effectiveUnit: String, catalogBaseUnit: String): Boolean {
    val cleanEff = effectiveUnit.trim().lowercase()
    val cleanBase = catalogBaseUnit.trim().lowercase()
    if (cleanEff.isNotEmpty() && cleanBase.isNotEmpty() && cleanEff != cleanBase) {
        return true
    }
    return cleanEff in setOf(
        "dus", "box", "karton", "ctn", "pack", "pak", "lusin", "lsn",
        "kodi", "ball", "bal", "krat", "sak", "karung", "slop", "renteng", "gross"
    )
}

/**
 * Micro-drawer pemilih cepat untuk Pemasok, Gudang, atau Cara Bayar.
 * Mendukung pencarian untuk daftar panjang serta input manual opsional (mis. Gudang kustom).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseOptionPickerDrawer(
    title: String,
    subtitle: String,
    options: List<String>,
    selectedOption: String,
    searchable: Boolean = false,
    allowCustomInput: Boolean = false,
    customPlaceholder: String = "Ketik nilai kustom...",
    tagPrefix: String = "po_picker",
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    var query by remember { mutableStateOf("") }
    var customInput by remember { mutableStateOf(if (selectedOption !in options) selectedOption else "") }

    val filtered = remember(options, query) {
        val q = query.trim()
        if (q.isEmpty()) options else options.filter { it.contains(q, ignoreCase = true) }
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
                .imePadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 20.dp)
                .testTag("${tagPrefix}_drawer"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (searchable && options.size > 6) {
                FluentSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Cari ${title.lowercase()}...",
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${tagPrefix}_search")
                )
            }

            if (allowCustomInput) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FluentTextBox(
                        value = customInput,
                        onValueChange = { customInput = it },
                        placeholder = customPlaceholder,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("${tagPrefix}_custom_input")
                    )
                    FluentPrimaryButton(
                        text = "Pakai",
                        onClick = {
                            onSelect(customInput.trim())
                            onDismiss()
                        },
                        modifier = Modifier.testTag("${tagPrefix}_custom_apply")
                    )
                }
            }

            if (options.isNotEmpty()) {
                HorizontalDivider(color = colors.dividerColor)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            Text(
                                text = "Tidak ada opsi yang cocok dengan \"$query\".",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 16.dp)
                            )
                        }
                    } else {
                        items(filtered, key = { it }) { option ->
                            val isSelected = option.equals(selectedOption, ignoreCase = true)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(role = Role.RadioButton) {
                                        onSelect(option)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("${tagPrefix}_option_${option.lowercase().replace(" ", "_")}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = option,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) alias.brandForeground1 else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    FluentIcon(
                                        resId = FluentIcons.Checkmark,
                                        contentDescription = "Terpilih",
                                        tint = alias.brandForeground1,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Micro-drawer detail baris item untuk Rencana PO / Beli Langsung (GRN):
 * Mengubah jumlah (qty), satuan (Single-Unit / Multi-Satuan), harga beli per satuan,
 * catatan baris item, atau menghapus item dari daftar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseLineItemEditDrawer(
    itemName: String,
    sku: String,
    catalogUnit: String,
    catalogCost: Long,
    initialQty: Int,
    initialUnit: String,
    initialUnitPrice: Long,
    initialNote: String,
    availableUnits: List<String>,
    onApply: (qty: Int, unit: String, unitPrice: Long, note: String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias

    val baseUnit = catalogUnit.ifBlank { "pcs" }
    var qtyText by remember(itemName, initialQty) { mutableStateOf(initialQty.coerceAtLeast(1).toString()) }
    var selectedUnit by remember(itemName, initialUnit) { mutableStateOf(initialUnit.ifBlank { baseUnit }) }
    var unitPriceText by remember(itemName, initialUnitPrice) {
        mutableStateOf(if (initialUnitPrice > 0L) initialUnitPrice.toString() else "")
    }
    var noteText by remember(itemName, initialNote) { mutableStateOf(initialNote) }

    val unitChoices = remember(baseUnit, availableUnits, initialUnit) {
        (listOf(baseUnit, initialUnit, "pcs", "dus", "box", "pack", "karton", "lusin", "kg") + availableUnits)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .take(10)
    }

    val quickNotePresets = remember {
        listOf("Harga promo pemasok", "Cek tanggal kadaluarsa", "Kemasan karton utuh", "Prioritas kirim")
    }

    val parsedQty = (qtyText.toIntOrNull() ?: 1).coerceIn(1, 99999)
    val parsedUnitPrice = unitPriceText.toLongOrNull() ?: catalogCost.coerceAtLeast(0L)
    val liveSubtotal = parsedQty.toLong() * parsedUnitPrice
    val isMulti = isPurchaseMultiUnit(selectedUnit, baseUnit)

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
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 22.dp)
                .testTag("po_line_editor_drawer"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header item
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = itemName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            if (sku.isNotBlank()) append("SKU: $sku • ")
                            append("Satuan dasar: $baseUnit")
                            if (catalogCost > 0L) append(" • Modal: ${FormatUtils.formatRupiah(catalogCost)}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isMulti) {
                        alias.brandBackground2.copy(alpha = if (alias.isDark) 0.35f else 0.7f)
                    } else {
                        colors.inputBackground
                    }
                ) {
                    Text(
                        text = if (isMulti) "Multi-Satuan" else "Single-Unit",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isMulti) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(color = colors.dividerColor)

            // Jumlah & Harga Beli per Satuan
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(0.85f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FluentFieldLabel("Jumlah (${selectedUnit.ifBlank { baseUnit }})")
                    FluentTextBox(
                        value = qtyText,
                        onValueChange = { next ->
                            if (next.length <= 5 && next.all(Char::isDigit)) qtyText = next
                        },
                        placeholder = "1",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.testTag("po_line_editor_qty_input")
                    )
                }
                Column(
                    modifier = Modifier.weight(1.35f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FluentFieldLabel("Harga Beli / ${selectedUnit.ifBlank { baseUnit }} (Rp)")
                    FluentTextBox(
                        value = unitPriceText,
                        onValueChange = { next ->
                            if (next.length <= 12 && next.all(Char::isDigit)) unitPriceText = next
                        },
                        placeholder = if (catalogCost > 0L) catalogCost.toString() else "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.testTag("po_line_editor_price_input")
                    )
                }
            }

            // Pilihan Satuan Cepat + Input Kustom
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FluentFieldLabel("Satuan Pembelian")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    unitChoices.forEach { unitOption ->
                        val active = unitOption.equals(selectedUnit, ignoreCase = true)
                        Surface(
                            onClick = { selectedUnit = unitOption },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) alias.brandBackground1 else colors.inputBackground,
                            border = BorderStroke(
                                1.dp,
                                if (active) alias.brandBackground1 else colors.cardBorder
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("po_line_unit_chip_${unitOption.lowercase()}")
                        ) {
                            Text(
                                text = unitOption,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (active) alias.brandForegroundOnBrand else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // Catatan Per Item + Preset Cepat
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FluentFieldLabel("Catatan Item (Opsional)")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickNotePresets.forEach { preset ->
                        val active = noteText.equals(preset, ignoreCase = true)
                        Surface(
                            onClick = { noteText = if (active) "" else preset },
                            shape = RoundedCornerShape(16.dp),
                            color = if (active) alias.brandBackground2.copy(alpha = 0.65f) else colors.inputBackground,
                            border = BorderStroke(1.dp, if (active) alias.brandForeground1 else colors.cardBorder),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                FluentTextBox(
                    value = noteText,
                    onValueChange = { noteText = it },
                    placeholder = "Catatan promo, kadaluarsa, kemasan...",
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("po_line_editor_note_input")
                )
            }

            // Ringkasan Subtotal Live
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = colors.inputBackground
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Subtotal ($parsedQty ${selectedUnit.ifBlank { baseUnit }})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = FormatUtils.formatRupiah(liveSubtotal),
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = alias.brandForeground1
                    )
                }
            }

            // Tombol Hapus & Terapkan
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentSecondaryButton(
                    text = "Hapus",
                    leadingIcon = FluentIcons.Delete,
                    onClick = onDelete,
                    modifier = Modifier
                        .weight(0.85f)
                        .testTag("po_line_editor_delete_button")
                )
                FluentPrimaryButton(
                    text = "Terapkan",
                    leadingIcon = FluentIcons.Checkmark,
                    onClick = {
                        onApply(
                            parsedQty,
                            selectedUnit.trim().ifBlank { baseUnit },
                            parsedUnitPrice,
                            noteText.trim()
                        )
                    },
                    modifier = Modifier
                        .weight(1.35f)
                        .testTag("po_line_editor_save_button")
                )
            }
        }
    }
}

/**
 * Micro-drawer untuk Saran Stok Menipis agar daftar utama PO/GRN tetap rapi dan tidak terdorong.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseLowStockSuggestionsDrawer(
    supplierName: String,
    isLoading: Boolean,
    suggestions: List<LowStockSuggestionRow>,
    onInsertSelected: (List<LowStockSuggestionRow>) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val checkedMap = remember(suggestions) {
        mutableStateMapOf<String, Boolean>().apply {
            suggestions.forEach { put(it.kodeBarang, true) }
        }
    }
    val selectedItems = suggestions.filter { checkedMap[it.kodeBarang] == true }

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
                .padding(start = 16.dp, end = 16.dp, bottom = 20.dp)
                .testTag("po_low_stock_drawer"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Saran Stok Menipis",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (supplierName.isNotBlank()) "Pemasok: $supplierName" else "Semua barang di bawah batas minimum",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!isLoading && suggestions.isNotEmpty()) {
                    val allChecked = selectedItems.size == suggestions.size
                    TextButton(
                        onClick = {
                            val nextVal = !allChecked
                            suggestions.forEach { checkedMap[it.kodeBarang] = nextVal }
                        }
                    ) {
                        Text(
                            text = if (allChecked) "Batal Semua" else "Pilih Semua",
                            style = MaterialTheme.typography.labelMedium,
                            color = alias.brandForeground1
                        )
                    }
                }
            }

            HorizontalDivider(color = colors.dividerColor)

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                            Text(
                                text = "Memuat rekomendasi reorder...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                suggestions.isEmpty() -> {
                    Text(
                        text = "Semua stok barang untuk pemasok ini masih di atas batas minimum.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                    FluentSecondaryButton(
                        text = "Tutup",
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(suggestions, key = { it.kodeBarang }) { row ->
                            val isChecked = checkedMap[row.kodeBarang] == true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(role = Role.Checkbox) {
                                        checkedMap[row.kodeBarang] = !isChecked
                                    }
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FluentCheckBox(
                                    checked = isChecked,
                                    onCheckedChange = { checkedMap[row.kodeBarang] = it },
                                    contentDesc = "Pilih saran ${row.namaBarang}"
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = row.namaBarang,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Stok ${row.stokAkhir} / Min ${row.stokMin} • Saran +${row.suggestedQty} ${row.satuan}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (row.hargaBeli > 0L) {
                                    Text(
                                        text = FormatUtils.formatRupiah(row.hargaBeli),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = colors.dividerColor)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FluentSecondaryButton(
                            text = "Tutup",
                            onClick = onDismiss,
                            modifier = Modifier.weight(0.85f)
                        )
                        FluentPrimaryButton(
                            text = "Masukkan (${selectedItems.size})",
                            enabled = selectedItems.isNotEmpty(),
                            onClick = {
                                onInsertSelected(selectedItems)
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(1.35f)
                                .testTag("po_low_stock_insert_button")
                        )
                    }
                }
            }
        }
    }
}
