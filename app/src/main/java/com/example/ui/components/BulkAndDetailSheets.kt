package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BackOfficeRepository
import com.example.data.BulkAttributePatch
import com.example.data.BulkPricingPreviewRow
import com.example.data.CustomerBulkPatch
import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.SaleEntity
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentRose
import com.example.ui.theme.FluentTheme
import java.util.Locale

private val PRICING_MODES = listOf(
    "Naik / Turun % dari Hrg Jual" to "pct_jual",
    "Naik / Turun Rp dari Hrg Jual" to "rp_jual",
    "Hitung dari Hrg Beli + Markup %" to "pct_beli",
    "Samakan Margin % dari Hrg Beli" to "set_margin"
)

private val ROUNDING_OPTIONS = listOf(
    "Tanpa pembulatan" to 0L,
    "Terdekat Rp 100" to 100L,
    "Terdekat Rp 500" to 500L,
    "Terdekat Rp 1.000" to 1000L
)

@Composable
fun BulkPricingSheetContent(
    selectedItems: List<MasterItemEntity>,
    onCancel: () -> Unit,
    onApply: (Map<String, Long>) -> Unit
) {
    val alias = FluentTheme.alias
    var modeLabel by remember { mutableStateOf(PRICING_MODES.first().first) }
    var valueText by remember { mutableStateOf("5") }
    var roundingLabel by remember { mutableStateOf(ROUNDING_OPTIONS.first().first) }
    var previewRows by remember { mutableStateOf<List<BulkPricingPreviewRow>>(emptyList()) }
    var confirmCountInput by remember { mutableStateOf("") }

    val modeTag = PRICING_MODES.firstOrNull { it.first == modeLabel }?.second ?: "pct_jual"
    val roundingStep = ROUNDING_OPTIONS.firstOrNull { it.first == roundingLabel }?.second ?: 0L
    val numericValue = valueText.toDoubleOrNull() ?: 0.0
    val sampleNew = BackOfficeRepository.computeNewPrice(8_000L, 10_000L, modeTag, numericValue, roundingStep)
    val sampleDelta = sampleNew - 10_000L
    val belowCostCount = previewRows.count { it.isBelowCost }
    val countMatches = previewRows.isNotEmpty() && confirmCountInput.trim() == selectedItems.size.toString()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column {
            Text("Ubah Harga / Margin Massal", style = MaterialTheme.typography.titleMedium)
            Text(
                "Hitung pratinjau wajib sebelum menerapkan ke ${selectedItems.size} barang terpilih.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        FluentFormSection(title = "Aturan Perhitungan") {
            FluentFieldLabel("Metode Perhitungan")
            FluentDropdownChip(
                selectedLabel = modeLabel,
                options = PRICING_MODES.map { it.first },
                onSelect = {
                    modeLabel = it
                    previewRows = emptyList()
                },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(0.85f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Nilai (+ / -)")
                    FluentTextBox(
                        value = valueText,
                        onValueChange = { raw ->
                            if (raw.all { it.isDigit() || it == '.' || it == '-' }) {
                                valueText = raw
                                previewRows = emptyList()
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Column(modifier = Modifier.weight(1.15f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Pembulatan Rupiah")
                    FluentDropdownChip(
                        selectedLabel = roundingLabel,
                        options = ROUNDING_OPTIONS.map { it.first },
                        onSelect = {
                            roundingLabel = it
                            previewRows = emptyList()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Text(
                text = "Simulasi: Beli Rp 8.000, Jual Rp 10.000 → ${FormatUtils.formatRupiah(sampleNew)} (${if (sampleDelta >= 0) "+" else ""}${FormatUtils.formatRupiah(sampleDelta)})",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = alias.brandForeground1
            )
            FluentPrimaryButton(
                text = "Hitung Pratinjau",
                leadingIcon = FluentIcons.Calculator,
                onClick = {
                    confirmCountInput = ""
                    previewRows = selectedItems.map { item ->
                        BulkPricingPreviewRow(
                            id = item.id,
                            code = item.id,
                            name = item.name,
                            cost = item.cost,
                            oldPrice = item.price,
                            newPrice = BackOfficeRepository.computeNewPrice(item.cost, item.price, modeTag, numericValue, roundingStep)
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (belowCostCount > 0) {
            FluentInfoBar(
                title = "Peringatan Potensi Rugi",
                message = "$belowCostCount barang memiliki harga baru di bawah Harga Beli (ditandai merah).",
                severity = InfoBarSeverity.WARNING
            )
        }

        if (previewRows.isNotEmpty()) {
            FluentFormSection(title = "Pratinjau Perubahan (${previewRows.size} item)") {
                previewRows.forEachIndexed { idx, row ->
                    if (idx > 0) HorizontalDivider(color = alias.neutralStroke2)
                    val pctText = String.format(Locale.US, "%.1f%%", row.marginPct)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = row.name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 6.dp)
                            )
                            Text(
                                text = FormatUtils.formatRupiah(row.newPrice),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (row.isBelowCost) alias.statusDangerFg else alias.brandForeground1
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${row.code} • Lama ${FormatUtils.formatRupiah(row.oldPrice)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = alias.neutralForeground2
                            )
                            Text(
                                text = "${if (row.delta >= 0) "+" else ""}${FormatUtils.formatRupiah(row.delta)} • Margin $pctText",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = if (row.isBelowCost) alias.statusDangerFg else alias.statusSuccessFg
                            )
                        }
                    }
                }
            }

            // Type-to-Confirm wajib ala BulkPricingDialog & TypedConfirmDialog
            FluentFormSection(title = "Konfirmasi Keamanan") {
                FluentFieldLabel("Ketik ${selectedItems.size} untuk mengaktifkan tombol Terapkan", required = true)
                FluentTextBox(
                    value = confirmCountInput,
                    onValueChange = { if (it.all(Char::isDigit)) confirmCountInput = it },
                    placeholder = selectedItems.size.toString(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Tutup", onClick = onCancel, modifier = Modifier.weight(0.9f))
            FluentPrimaryButton(
                text = "Terapkan Perubahan",
                enabled = countMatches,
                onClick = { onApply(previewRows.associate { it.id to it.newPrice }) },
                modifier = Modifier.weight(1.3f)
            )
        }
    }
}

@Composable
fun BulkAttributesSheetContent(
    count: Int,
    supplierOptions: List<String>,
    onCancel: () -> Unit,
    onApply: (BulkAttributePatch) -> Unit
) {
    var chkCategory by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf("Sembako") }
    var chkGroup by remember { mutableStateOf(false) }
    var groupName by remember { mutableStateOf("Umum") }
    var chkRack by remember { mutableStateOf(false) }
    var rack by remember { mutableStateOf("R-A1") }
    var chkSupplier by remember { mutableStateOf(false) }
    var supplier by remember { mutableStateOf(supplierOptions.firstOrNull().orEmpty().ifBlank { "PT Sumber Pangan Jaya" }) }
    var chkStatus by remember { mutableStateOf(false) }
    var statusLabel by remember { mutableStateOf("Aktif") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column {
            Text("Ubah Atribut / Lokasi Massal", style = MaterialTheme.typography.titleMedium)
            Text(
                "Centang hanya atribut yang ingin diubah untuk $count barang. Atribut lain tetap aman.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (errorMessage != null) {
            FluentInfoBar(errorMessage.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMessage = null })
        }

        FluentFormSection {
            FluentCheckboxGatedRow("Divisi", chkCategory, { chkCategory = it }) { enabled ->
                FluentDropdownChip(category, listOf("Sembako", "Minuman", "Snack", "Operasional"), { category = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
            FluentCheckboxGatedRow("Kelompok", chkGroup, { chkGroup = it }) { enabled ->
                FluentDropdownChip(groupName, listOf("Beras & Biji", "Minyak & Bumbu", "Kopi & Susu", "Teh & Herbal", "Keripik & Biskuit", "Kemasan", "Umum"), { groupName = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
            FluentCheckboxGatedRow("Rak", chkRack, { chkRack = it }) { _ ->
                FluentTextBox(value = rack, onValueChange = { if (chkRack) rack = it }, placeholder = "R-A1")
            }
            FluentCheckboxGatedRow("Pemasok", chkSupplier, { chkSupplier = it }) { enabled ->
                FluentDropdownChip(supplier, supplierOptions.ifEmpty { listOf("PT Sumber Pangan Jaya") }, { supplier = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
            FluentCheckboxGatedRow("Status", chkStatus, { chkStatus = it }) { enabled ->
                FluentDropdownChip(statusLabel, listOf("Aktif", "Nonaktif"), { statusLabel = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Terapkan",
                leadingIcon = FluentIcons.Save,
                onClick = {
                    if (!chkCategory && !chkGroup && !chkRack && !chkSupplier && !chkStatus) {
                        errorMessage = "Pilih minimal satu atribut yang ingin diperbarui."
                    } else {
                        onApply(
                            BulkAttributePatch(
                                category = if (chkCategory) category else null,
                                groupName = if (chkGroup) groupName else null,
                                rack = if (chkRack) rack.trim().ifBlank { "-" } else null,
                                supplier = if (chkSupplier) supplier else null,
                                isActive = if (chkStatus) statusLabel == "Aktif" else null
                            )
                        )
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun CustomerBulkOptionsSheetContent(
    customerCount: Int,
    onCancel: () -> Unit,
    onApply: (CustomerBulkPatch) -> Unit,
    onExportCsv: () -> Unit
) {
    var chkLevel by remember { mutableStateOf(false) }
    var level by remember { mutableStateOf("Level 1") }
    var chkPoin by remember { mutableStateOf(false) }
    var poinStatus by remember { mutableStateOf("Aktif") }
    var chkDiskon by remember { mutableStateOf(false) }
    var diskonStatus by remember { mutableStateOf("Aktif") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column {
            Text("Ubah Opsi Member Massal", style = MaterialTheme.typography.titleMedium)
            Text(
                "Berlaku untuk $customerCount pelanggan terdaftar. Centang hanya opsi yang ingin diubah.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (errorMessage != null) {
            FluentInfoBar(errorMessage.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMessage = null })
        }

        FluentFormSection {
            FluentCheckboxGatedRow("Level Member", chkLevel, { chkLevel = it }) { enabled ->
                FluentDropdownChip(level, listOf("Level 1", "Level 2", "Level 3", "Level 4", "Level 5"), { level = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
            FluentCheckboxGatedRow("Aktif Poin", chkPoin, { chkPoin = it }) { enabled ->
                FluentDropdownChip(poinStatus, listOf("Aktif", "Nonaktif"), { poinStatus = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
            FluentCheckboxGatedRow("Aktif Diskon", chkDiskon, { chkDiskon = it }) { enabled ->
                FluentDropdownChip(diskonStatus, listOf("Aktif", "Nonaktif"), { diskonStatus = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Ekspor CSV", leadingIcon = FluentIcons.Download, onClick = onExportCsv, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Terapkan",
                leadingIcon = FluentIcons.Save,
                onClick = {
                    if (!chkLevel && !chkPoin && !chkDiskon) {
                        errorMessage = "Pilih minimal satu opsi member untuk diubah."
                    } else {
                        onApply(
                            CustomerBulkPatch(
                                tier = if (chkLevel) level else null,
                                pointsEnabled = if (chkPoin) poinStatus == "Aktif" else null,
                                discountEnabled = if (chkDiskon) diskonStatus == "Aktif" else null
                            )
                        )
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun BulkBarcodeSheetContent(
    selectedItems: List<MasterItemEntity>,
    labelSize: String,
    printerDpi: String,
    onPreviewPdf: (Int) -> Unit,
    onPrintDirect: (Int) -> Unit,
    onClose: () -> Unit
) {
    val barColor = MaterialTheme.colorScheme.onSurface
    var showPlu by remember { mutableStateOf(true) }
    var showRack by remember { mutableStateOf(false) }
    var showWholesale by remember { mutableStateOf(false) }
    var perItemMode by remember { mutableStateOf(false) }
    var uniformCopies by remember { mutableIntStateOf(1) }
    val itemCopies = remember(selectedItems) {
        mutableStateMapOf<String, Int>().apply {
            selectedItems.forEach { put(it.id, 1) }
        }
    }
    val totalLabels = if (perItemMode) {
        selectedItems.sumOf { itemCopies[it.id] ?: 1 }
    } else {
        selectedItems.size * uniformCopies
    }
    val previewItem = selectedItems.firstOrNull()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column {
            Text("Cetak Barcode Massal", style = MaterialTheme.typography.titleMedium)
            Text(
                "${selectedItems.size} barang • ${labelSize.substringBefore(" (")} • $printerDpi",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Visual Barcode Preview Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = FluentTheme.alias.neutralBackground1,
            border = BorderStroke(FluentTheme.alias.strokeWidthDefault, FluentTheme.alias.neutralStroke1)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (previewItem != null) {
                    Text(previewItem.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Canvas(modifier = Modifier.width(190.dp).height(42.dp)) {
                    val pattern = listOf(3, 2, 1, 2, 4, 1, 2, 1, 3, 2, 1, 3, 1, 2, 4, 2, 1, 2, 3, 1, 2, 2, 3, 1)
                    val totalUnits = pattern.sum().toFloat()
                    var x = 0f
                    pattern.forEachIndexed { idx, units ->
                        val w = (units / totalUnits) * size.width
                        if (idx % 2 == 0) drawRect(color = barColor, topLeft = Offset(x, 0f), size = Size(w, size.height))
                        x += w
                    }
                }
                val metaParts = buildList {
                    if (showPlu) add(previewItem?.sku ?: "899276113")
                    if (showRack) add("Rak ${previewItem?.rack ?: "R-A1"}")
                    if (showWholesale) add("Grosir ${FormatUtils.formatRupiah((previewItem?.price ?: 0L) * 95 / 100)}")
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" • "),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        color = FluentTheme.alias.neutralForeground2,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Opsi Label & Mode Jumlah Copy
        FluentFormSection(title = "Isi Label & Jumlah Copy") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                CompactCheckToggle("PLU", showPlu, { showPlu = it }, Modifier.weight(1f))
                CompactCheckToggle("Rak", showRack, { showRack = it }, Modifier.weight(1f))
                CompactCheckToggle("Grosir", showWholesale, { showWholesale = it }, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FluentPillButton("Seragam", selected = !perItemMode, onClick = { perItemMode = false }, modifier = Modifier.weight(1f))
                FluentPillButton("Per Barang", selected = perItemMode, onClick = { perItemMode = true }, modifier = Modifier.weight(1f))
            }
            if (!perItemMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Copy per Barang", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    FluentStepper(value = uniformCopies, onValueChange = { uniformCopies = it })
                }
            } else {
                selectedItems.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(item.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.id, style = MaterialTheme.typography.labelSmall, color = FluentTheme.alias.neutralForeground2)
                        }
                        FluentStepper(
                            value = itemCopies[item.id] ?: 1,
                            onValueChange = { itemCopies[item.id] = it }
                        )
                    }
                }
            }
        }

        Text(
            text = "Total: $totalLabels label siap cetak",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = FluentTheme.alias.brandForeground1
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Pratinjau PDF", leadingIcon = FluentIcons.DocumentPdf, onClick = { onPreviewPdf(totalLabels) }, modifier = Modifier.weight(1f))
            FluentPrimaryButton("Cetak Langsung", leadingIcon = FluentIcons.Print, onClick = { onPrintDirect(totalLabels) }, modifier = Modifier.weight(1f))
        }
        FluentSecondaryButton("Tutup", onClick = onClose, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun CompactCheckToggle(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Checkbox) { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        FluentCheckBox(checked = checked, onCheckedChange = onChange, contentDesc = label)
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
fun SaleDetailSheetContent(
    sale: SaleEntity,
    onPrint: () -> Unit,
    onClose: () -> Unit
) {
    val colors = FluentTheme.colors
    val (badgeText, badgeBg) = when (sale.status) {
        "Lunas" -> colors.emeraldText to colors.emeraldBg
        "Pending" -> colors.amberText to colors.amberBg
        else -> colors.roseText to colors.roseBg
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Rincian Struk — ${sale.id}", style = MaterialTheme.typography.titleMedium)
                Text("${sale.customer} • Tgl: ${FilterDateUtils.formatShortDate(sale.dateIso)} • ${sale.method}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StatusBadge(text = sale.status, textColor = badgeText, backgroundColor = badgeBg)
        }
        if (sale.notes.isNotBlank()) {
            FluentInfoBar("Ket: ${sale.notes}", InfoBarSeverity.INFO)
        }
        FluentFormSection(title = "Daftar Barang") {
            sale.itemsList.forEachIndexed { idx, line ->
                if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(line, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text("OK", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = colors.emeraldText)
                }
            }
        }
        SummaryLine("Diskon", "- ${FormatUtils.formatRupiah(sale.discount)}", MaterialTheme.colorScheme.onSurfaceVariant)
        SummaryLine("Pajak (PPN)", "+ ${FormatUtils.formatRupiah(sale.tax)}", MaterialTheme.colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Total Rincian", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(FormatUtils.formatRupiah(sale.total), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.accentBlue)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Cetak Struk", leadingIcon = FluentIcons.Print, onClick = onPrint, modifier = Modifier.weight(1f))
            FluentPrimaryButton("Tutup", onClick = onClose, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: String, color: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = color)
        Text(value, style = MaterialTheme.typography.bodySmall, color = color)
    }
}

@Composable
fun NewPoSheetContent(
    supplierOptions: List<String>,
    onCancel: () -> Unit,
    onCreate: (String, String, String, String, Long) -> Unit
) {
    var supplier by remember { mutableStateOf(supplierOptions.firstOrNull().orEmpty().ifBlank { "PT Sumber Pangan Jaya" }) }
    var paymentMethod by remember { mutableStateOf("Tempo 14 Hari") }
    var eta by remember { mutableStateOf("25 Des 2026") }
    var notes by remember { mutableStateOf("") }
    var totalText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Buat Pesanan Pembelian (PO)", style = MaterialTheme.typography.titleMedium)
        if (errorMessage != null) {
            FluentInfoBar(errorMessage.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMessage = null })
        }
        FluentFormSection {
            FluentFieldLabel("Pemasok", required = true)
            FluentDropdownChip(supplier, supplierOptions.ifEmpty { listOf("PT Sumber Pangan Jaya") }, { supplier = it }, Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Cara Bayar")
                    FluentDropdownChip(paymentMethod, listOf("Cash", "Tempo 7 Hari", "Tempo 14 Hari", "Tempo 30 Hari"), { paymentMethod = it }, Modifier.fillMaxWidth())
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Estimasi ETA")
                    FluentTextBox(value = eta, onValueChange = { eta = it }, placeholder = "25 Des 2026", leadingIcon = FluentIcons.Calendar)
                }
            }
            FluentFieldLabel("Estimasi Total (Rp)", required = true)
            FluentTextBox(
                value = totalText,
                onValueChange = { if (it.all(Char::isDigit)) totalText = it },
                placeholder = "Contoh: 5000000",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            FluentFieldLabel("Keterangan")
            FluentTextBox(value = notes, onValueChange = { notes = it }, placeholder = "Catatan pengiriman / promo...")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Simpan PO",
                leadingIcon = FluentIcons.Save,
                onClick = {
                    val total = totalText.toLongOrNull() ?: 0L
                    if (total <= 0L) errorMessage = "Estimasi total PO harus lebih dari Rp 0."
                    else onCreate(supplier, paymentMethod, eta, notes, total)
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun PoDetailSheetContent(
    po: PurchaseOrderEntity,
    onReceive: () -> Unit,
    onClose: () -> Unit
) {
    val colors = FluentTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column {
            Text("Rincian PO — ${po.poNumber}", style = MaterialTheme.typography.titleMedium)
            Text("Pemasok: ${po.supplier} • Tgl: ${FilterDateUtils.formatShortDate(po.dateIso)} • ${po.paymentMethod}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("ETA: ${po.eta}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (po.notes.isNotBlank()) {
            FluentInfoBar("Ket: ${po.notes}", InfoBarSeverity.INFO)
        }
        FluentFormSection {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Total Nilai PO", style = MaterialTheme.typography.titleSmall)
                Text(FormatUtils.formatRupiah(po.total), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.accentBlue)
            }
        }
        if (po.status != "Diterima") {
            FluentPrimaryButton(
                text = "Terima Barang Sekarang",
                leadingIcon = FluentIcons.CheckmarkCircleFilled,
                containerColor = FluentEmerald,
                onClick = onReceive,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            FluentPrimaryButton(text = "Sudah Diterima", onClick = onClose, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun TypedConfirmSheetContent(
    keyword: String,
    message: String,
    warningNote: String? = null,
    accentRose: Color,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    val matched = input.trim() == keyword

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FluentIcon(resId = FluentIcons.WarningFilled, tint = accentRose, modifier = Modifier.size(20.dp))
            Text("Konfirmasi Tindakan", style = MaterialTheme.typography.titleMedium, color = accentRose)
        }
        Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!warningNote.isNullOrBlank()) {
            FluentInfoBar(warningNote, InfoBarSeverity.WARNING)
        }
        FluentFieldLabel("Ketik \"$keyword\" untuk melanjutkan", required = true)
        FluentTextBox(value = input, onValueChange = { input = it }, placeholder = keyword)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Konfirmasi",
                enabled = matched,
                containerColor = FluentRose,
                onClick = onConfirm,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
