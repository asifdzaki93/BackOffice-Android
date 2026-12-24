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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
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
import com.example.data.EmployeeBulkPatch
import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.SaleEntity
import com.example.data.SupplierBulkPatch
import com.example.data.api.MasterLookupStore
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
    isBusy: Boolean = false,
    onPreviewServer: (suspend (codes: List<String>, mode: String, value: Double, roundingStep: Int) -> List<BulkPricingPreviewRow>?)? = null,
    onApplyServer: ((codes: List<String>, mode: String, value: Double, roundingStep: Int, fallbackUpdates: Map<String, Long>) -> Unit)? = null,
    onCancel: () -> Unit,
    onApply: (Map<String, Long>) -> Unit
) {
    val alias = FluentTheme.alias
    val scope = rememberCoroutineScope()
    var modeLabel by remember { mutableStateOf(PRICING_MODES.first().first) }
    var valueText by remember { mutableStateOf("5") }
    var roundingLabel by remember { mutableStateOf(ROUNDING_OPTIONS.first().first) }
    var previewRows by remember { mutableStateOf<List<BulkPricingPreviewRow>>(emptyList()) }
    var previewFromServer by remember { mutableStateOf(false) }
    var isPreviewLoading by remember { mutableStateOf(false) }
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
                text = if (isPreviewLoading) "Menghitung Pratinjau..." else "Hitung Pratinjau",
                leadingIcon = FluentIcons.Calculator,
                enabled = !isPreviewLoading && !isBusy,
                onClick = {
                    confirmCountInput = ""
                    scope.launch {
                        isPreviewLoading = true
                        val codes = selectedItems.map { it.id }
                        val serverRows = onPreviewServer?.invoke(codes, modeTag, numericValue, roundingStep.toInt())
                        if (!serverRows.isNullOrEmpty()) {
                            previewRows = serverRows
                            previewFromServer = true
                        } else {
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
                            previewFromServer = false
                        }
                        isPreviewLoading = false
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
            val sourceLabel = if (previewFromServer) "Server" else "Lokal"
            FluentFormSection(title = "Pratinjau Perubahan (${previewRows.size} item • $sourceLabel)") {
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
                text = if (isBusy) "Menerapkan..." else "Terapkan Perubahan",
                enabled = countMatches && !isBusy,
                onClick = {
                    val map = previewRows.associate { it.id to it.newPrice }
                    if (onApplyServer != null) {
                        onApplyServer(selectedItems.map { it.id }, modeTag, numericValue, roundingStep.toInt(), map)
                    } else {
                        onApply(map)
                    }
                },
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
    val lookups = remember { com.example.data.api.MasterLookupStore.current }
    val divisionOptions = remember(lookups) { lookups.divisions.allNames().distinct() }
    val groupOptions = remember(lookups) { lookups.groups.allNames().distinct() }
    val unitOptions = remember(lookups) { lookups.units.allNames().distinct() }
    val rackOptions = remember(lookups) { lookups.racks.allNames().distinct() }

    var chkCategory by remember { mutableStateOf(false) }
    var category by remember(divisionOptions) { mutableStateOf(divisionOptions.firstOrNull().orEmpty()) }
    var chkGroup by remember { mutableStateOf(false) }
    var groupName by remember(groupOptions) { mutableStateOf(groupOptions.firstOrNull().orEmpty()) }
    var chkRack by remember { mutableStateOf(false) }
    var rack by remember(rackOptions) { mutableStateOf(rackOptions.firstOrNull().orEmpty()) }
    var chkSupplier by remember { mutableStateOf(false) }
    var supplier by remember(supplierOptions) { mutableStateOf(supplierOptions.firstOrNull().orEmpty()) }
    var chkUnit by remember { mutableStateOf(false) }
    var unit by remember(unitOptions) { mutableStateOf(unitOptions.firstOrNull().orEmpty()) }
    var chkType by remember { mutableStateOf(false) }
    var itemType by remember { mutableStateOf("Barang") }
    var chkConsignment by remember { mutableStateOf(false) }
    var consignmentLabel by remember { mutableStateOf("Ya") }
    var chkCekFisik by remember { mutableStateOf(false) }
    var cekFisikLabel by remember { mutableStateOf("Ya") }
    var chkStPoin by remember { mutableStateOf(false) }
    var stPoinLabel by remember { mutableStateOf("Ya") }
    var chkDptVoucher by remember { mutableStateOf(false) }
    var dptVoucherLabel by remember { mutableStateOf("Ya") }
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

        FluentFormSection(title = "Kategori, Lokasi & Satuan") {
            FluentCheckboxGatedRow("Divisi", chkCategory, { chkCategory = it }) { enabled ->
                if (divisionOptions.isNotEmpty()) {
                    FluentDropdownChip(category.ifBlank { divisionOptions.first() }, divisionOptions, { category = it }, Modifier.fillMaxWidth(), enabled = enabled)
                } else {
                    FluentTextBox(value = category, onValueChange = { if (chkCategory) category = it }, placeholder = "Kode/nama divisi")
                }
            }
            FluentCheckboxGatedRow("Kelompok", chkGroup, { chkGroup = it }) { enabled ->
                if (groupOptions.isNotEmpty()) {
                    FluentDropdownChip(groupName.ifBlank { groupOptions.first() }, groupOptions, { groupName = it }, Modifier.fillMaxWidth(), enabled = enabled)
                } else {
                    FluentTextBox(value = groupName, onValueChange = { if (chkGroup) groupName = it }, placeholder = "Kode/nama kelompok")
                }
            }
            FluentCheckboxGatedRow("Rak", chkRack, { chkRack = it }) { enabled ->
                if (rackOptions.isNotEmpty()) {
                    FluentDropdownChip(rack.ifBlank { rackOptions.first() }, rackOptions, { rack = it }, Modifier.fillMaxWidth(), enabled = enabled)
                } else {
                    FluentTextBox(value = rack, onValueChange = { if (chkRack) rack = it }, placeholder = "Kode rak")
                }
            }
            FluentCheckboxGatedRow("Pemasok", chkSupplier, { chkSupplier = it }) { enabled ->
                if (supplierOptions.isNotEmpty()) {
                    FluentDropdownChip(supplier.ifBlank { supplierOptions.first() }, supplierOptions, { supplier = it }, Modifier.fillMaxWidth(), enabled = enabled)
                } else {
                    FluentTextBox(value = supplier, onValueChange = { if (chkSupplier) supplier = it }, placeholder = "Nama pemasok")
                }
            }
            FluentCheckboxGatedRow("Satuan", chkUnit, { chkUnit = it }) { enabled ->
                if (unitOptions.isNotEmpty()) {
                    FluentDropdownChip(unit.ifBlank { unitOptions.first() }, unitOptions, { unit = it }, Modifier.fillMaxWidth(), enabled = enabled)
                } else {
                    FluentTextBox(value = unit, onValueChange = { if (chkUnit) unit = it }, placeholder = "Kode satuan")
                }
            }
            FluentCheckboxGatedRow("Jenis Barang", chkType, { chkType = it }) { enabled ->
                val typeChoices = remember(lookups) {
                    lookups.enums.itemTypes
                        .ifEmpty { lookups.itemTypes.allNames() }
                        .ifEmpty { listOf("Barang", "BHP", "Barang Gabungan", "Jasa") }
                }
                FluentDropdownChip(itemType, typeChoices, { itemType = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
        }

        FluentFormSection(title = "Flag Operasional & Status") {
            FluentCheckboxGatedRow("Konsinyasi", chkConsignment, { chkConsignment = it }) { enabled ->
                FluentDropdownChip(consignmentLabel, listOf("Ya", "Tidak"), { consignmentLabel = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
            FluentCheckboxGatedRow("Cek Fisik (SO)", chkCekFisik, { chkCekFisik = it }) { enabled ->
                FluentDropdownChip(cekFisikLabel, listOf("Ya", "Tidak"), { cekFisikLabel = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
            FluentCheckboxGatedRow("Dapat Poin", chkStPoin, { chkStPoin = it }) { enabled ->
                FluentDropdownChip(stPoinLabel, listOf("Ya", "Tidak"), { stPoinLabel = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
            FluentCheckboxGatedRow("Dapat Voucher", chkDptVoucher, { chkDptVoucher = it }) { enabled ->
                FluentDropdownChip(dptVoucherLabel, listOf("Ya", "Tidak"), { dptVoucherLabel = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
            FluentCheckboxGatedRow("Status Aktif", chkStatus, { chkStatus = it }) { enabled ->
                FluentDropdownChip(statusLabel, listOf("Aktif", "Nonaktif"), { statusLabel = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Terapkan",
                leadingIcon = FluentIcons.Save,
                onClick = {
                    val anySelected = chkCategory || chkGroup || chkRack || chkSupplier ||
                        chkUnit || chkType || chkConsignment || chkCekFisik || chkStPoin || chkDptVoucher || chkStatus
                    if (!anySelected) {
                        errorMessage = "Pilih minimal satu atribut yang ingin diperbarui."
                    } else {
                        onApply(
                            BulkAttributePatch(
                                category = if (chkCategory) category else null,
                                groupName = if (chkGroup) groupName else null,
                                rack = if (chkRack) rack.trim().ifBlank { "-" } else null,
                                supplier = if (chkSupplier) supplier else null,
                                unit = if (chkUnit) unit else null,
                                itemType = if (chkType) itemType else null,
                                isConsignment = if (chkConsignment) consignmentLabel == "Ya" else null,
                                cekFisik = if (chkCekFisik) cekFisikLabel == "Ya" else null,
                                stPoin = if (chkStPoin) stPoinLabel == "Ya" else null,
                                dptVoucher = if (chkDptVoucher) dptVoucherLabel == "Ya" else null,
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
    var chkStatus by remember { mutableStateOf(false) }
    var activeStatus by remember { mutableStateOf("Aktif") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column {
            Text("Ubah Opsi Member Massal", style = MaterialTheme.typography.titleMedium)
            Text(
                "Berlaku untuk $customerCount pelanggan terpilih. Centang hanya opsi yang ingin diubah.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (errorMessage != null) {
            FluentInfoBar(errorMessage.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMessage = null })
        }

        FluentFormSection {
            FluentCheckboxGatedRow("Level Member", chkLevel, { chkLevel = it }) { enabled ->
                val memberLevelOptions = remember(level) {
                    val base = MasterLookupStore.current.enums.memberLevels
                        .ifEmpty { listOf("Level 1", "Level 2", "Level 3", "Level 4", "Level 5") }
                    if (level.isNotBlank() && base.none { it.equals(level, ignoreCase = true) }) listOf(level) + base else base
                }
                FluentDropdownChip(level, memberLevelOptions, { level = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
            FluentCheckboxGatedRow("Aktif Poin", chkPoin, { chkPoin = it }) { enabled ->
                FluentDropdownChip(poinStatus, listOf("Aktif", "Nonaktif"), { poinStatus = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
            FluentCheckboxGatedRow("Aktif Diskon", chkDiskon, { chkDiskon = it }) { enabled ->
                FluentDropdownChip(diskonStatus, listOf("Aktif", "Nonaktif"), { diskonStatus = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
            FluentCheckboxGatedRow("Status", chkStatus, { chkStatus = it }) { enabled ->
                FluentDropdownChip(activeStatus, listOf("Aktif", "Nonaktif"), { activeStatus = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Ekspor CSV", leadingIcon = FluentIcons.Download, onClick = onExportCsv, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Terapkan",
                leadingIcon = FluentIcons.Save,
                onClick = {
                    if (!chkLevel && !chkPoin && !chkDiskon && !chkStatus) {
                        errorMessage = "Pilih minimal satu opsi member untuk diubah."
                    } else {
                        onApply(
                            CustomerBulkPatch(
                                tier = if (chkLevel) level else null,
                                pointsEnabled = if (chkPoin) poinStatus == "Aktif" else null,
                                discountEnabled = if (chkDiskon) diskonStatus == "Aktif" else null,
                                isActive = if (chkStatus) activeStatus == "Aktif" else null
                            )
                        )
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
        FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun SupplierBulkOptionsSheetContent(
    supplierCount: Int,
    onCancel: () -> Unit,
    onApply: (SupplierBulkPatch) -> Unit
) {
    var chkTerms by remember { mutableStateOf(false) }
    var terms by remember { mutableStateOf("Tempo 14 Hari") }
    var chkCity by remember { mutableStateOf(false) }
    var city by remember { mutableStateOf("") }
    var chkStatus by remember { mutableStateOf(false) }
    var statusLabel by remember { mutableStateOf("Aktif") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column {
            Text("Ubah Atribut Pemasok Massal", style = MaterialTheme.typography.titleMedium)
            Text(
                "Berlaku untuk $supplierCount pemasok terpilih. Centang hanya atribut yang ingin diubah.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (errorMessage != null) {
            FluentInfoBar(errorMessage.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMessage = null })
        }

        FluentFormSection {
            FluentCheckboxGatedRow("Termin Bayar", chkTerms, { chkTerms = it }) { enabled ->
                val termOptions = remember(terms) {
                    val base = MasterLookupStore.current.enums.purchaseTerms
                        .ifEmpty { listOf("Tunai", "Tempo 7 Hari", "Tempo 14 Hari", "Tempo 30 Hari", "Kredit") }
                    if (terms.isNotBlank() && base.none { it.equals(terms, ignoreCase = true) }) listOf(terms) + base else base
                }
                FluentDropdownChip(terms, termOptions, { terms = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
            FluentCheckboxGatedRow("Kota", chkCity, { chkCity = it }) { _ ->
                FluentTextBox(value = city, onValueChange = { if (chkCity) city = it }, placeholder = "Kota")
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
                    if (!chkTerms && !chkCity && !chkStatus) {
                        errorMessage = "Pilih minimal satu atribut pemasok untuk diubah."
                    } else {
                        onApply(
                            SupplierBulkPatch(
                                terms = if (chkTerms) terms else null,
                                city = if (chkCity) city.trim().ifBlank { null } else null,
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
fun EmployeeBulkOptionsSheetContent(
    employeeCount: Int,
    onCancel: () -> Unit,
    onApply: (EmployeeBulkPatch) -> Unit
) {
    var chkRole by remember { mutableStateOf(false) }
    var role by remember { mutableStateOf("Kasir") }
    var chkShift by remember { mutableStateOf(false) }
    var shift by remember { mutableStateOf("Shift Pagi") }
    var chkCommission by remember { mutableStateOf(false) }
    var commissionStatus by remember { mutableStateOf("Aktif") }
    var commissionBasis by remember { mutableStateOf("Per Faktur Jual") }
    var commissionPctText by remember { mutableStateOf("2.0") }
    var chkStatus by remember { mutableStateOf(false) }
    var statusLabel by remember { mutableStateOf("Aktif") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column {
            Text("Ubah Atribut Karyawan Massal", style = MaterialTheme.typography.titleMedium)
            Text(
                "Berlaku untuk $employeeCount karyawan terpilih. Centang hanya atribut yang ingin diubah.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (errorMessage != null) {
            FluentInfoBar(errorMessage.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMessage = null })
        }

        FluentFormSection {
            FluentCheckboxGatedRow("Jabatan", chkRole, { chkRole = it }) { enabled ->
                val positionOptions = remember(role) {
                    val base = MasterLookupStore.current.enums.positions
                        .ifEmpty { listOf("Kasir", "Admin", "Gudang", "Supervisor") }
                    if (role.isNotBlank() && base.none { it.equals(role, ignoreCase = true) }) listOf(role) + base else base
                }
                FluentDropdownChip(role, positionOptions, { role = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
            FluentCheckboxGatedRow("Shift", chkShift, { chkShift = it }) { enabled ->
                val shiftOptions = remember(shift) {
                    val base = MasterLookupStore.current.enums.shifts
                        .ifEmpty { listOf("Shift 1", "Shift 2", "Shift 3") }
                    if (shift.isNotBlank() && base.none { it.equals(shift, ignoreCase = true) }) listOf(shift) + base else base
                }
                FluentDropdownChip(shift, shiftOptions, { shift = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
            FluentCheckboxGatedRow("Skema Komisi", chkCommission, { chkCommission = it }) { enabled ->
                FluentDropdownChip(commissionStatus, listOf("Aktif", "Nonaktif"), { commissionStatus = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
            if (chkCommission && commissionStatus == "Aktif") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1.3f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Dasar Komisi")
                        FluentDropdownChip(commissionBasis, listOf("Per Faktur Jual", "Per Item Barang"), { commissionBasis = it }, Modifier.fillMaxWidth())
                    }
                    Column(modifier = Modifier.weight(0.8f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Komisi (%)")
                        FluentTextBox(
                            value = commissionPctText,
                            onValueChange = { raw -> if (raw.all { it.isDigit() || it == '.' }) commissionPctText = raw },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }
                }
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
                    if (!chkRole && !chkShift && !chkCommission && !chkStatus) {
                        errorMessage = "Pilih minimal satu atribut karyawan untuk diubah."
                    } else {
                        val commEnabled = commissionStatus == "Aktif"
                        val pct = (commissionPctText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
                        onApply(
                            EmployeeBulkPatch(
                                role = if (chkRole) role else null,
                                shift = if (chkShift) shift else null,
                                commissionEnabled = if (chkCommission) commEnabled else null,
                                commissionBasis = if (chkCommission && commEnabled) commissionBasis else null,
                                commissionPct = if (chkCommission && commEnabled) pct else null,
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
fun BulkBarcodeSheetContent(
    selectedItems: List<MasterItemEntity>,
    labelSize: String,
    printerDpi: String,
    template: String = "barcode_label",
    storeName: String = "",
    isBusy: Boolean = false,
    onPreviewPdf: (com.example.data.api.BarcodePdfRequest, Int) -> Unit,
    onPrintDirect: (com.example.data.api.BarcodePdfRequest, Int) -> Unit,
    onClose: () -> Unit
) {
    val isPriceTag = template.equals("pricetag", ignoreCase = true)
    val barColor = MaterialTheme.colorScheme.onSurface
    var showPlu by remember { mutableStateOf(true) }
    var showRack by remember { mutableStateOf(isPriceTag) }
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

    fun buildRequest(): com.example.data.api.BarcodePdfRequest {
        val pdfItems = selectedItems.map { item ->
            com.example.data.api.BarcodePdfItem(
                kodeBarang = item.id,
                copies = if (perItemMode) (itemCopies[item.id] ?: 1) else uniformCopies
            )
        }
        return com.example.data.api.BarcodePdfRequest(
            items = pdfItems,
            template = if (isPriceTag) "pricetag" else "barcode_label",
            labelWidthMm = if (isPriceTag) 60f else 50f,
            labelHeightMm = if (isPriceTag) 38f else 30f,
            columns = if (isPriceTag) 3 else 2,
            storeName = storeName.ifBlank { null },
            showStoreName = isPriceTag,
            showName = true,
            showPrice = true,
            showUnit = true,
            showPlu = showPlu,
            showRackCode = showRack,
            showWholesalePrice = showWholesale
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column {
            Text(
                if (isPriceTag) "Cetak Price Tag Rak Massal" else "Cetak Barcode Label Massal",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                "${selectedItems.size} barang • ${labelSize.substringBefore(" (")} • $printerDpi",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Visual Preview Card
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
                if (isPriceTag && storeName.isNotBlank()) {
                    Text(
                        storeName.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = FluentTheme.alias.brandForeground1
                    )
                }
                if (previewItem != null) {
                    Text(previewItem.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (isPriceTag) {
                        Text(
                            FormatUtils.formatRupiah(previewItem.price),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = FluentTheme.alias.neutralForeground1
                        )
                    }
                }
                Canvas(modifier = Modifier.width(190.dp).height(if (isPriceTag) 28.dp else 42.dp)) {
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
                    if (showRack) {
                        val rackLabel = previewItem?.rack?.takeIf { it.isNotBlank() && it != "-" }
                        if (rackLabel != null) add("Rak $rackLabel")
                    }
                    if (!isPriceTag && previewItem != null) add(FormatUtils.formatRupiah(previewItem.price))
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
            text = if (isBusy) "Membuat PDF dari server..." else "Total: $totalLabels label siap cetak",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = FluentTheme.alias.brandForeground1
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton(
                "Pratinjau / Bagikan",
                leadingIcon = FluentIcons.DocumentPdf,
                enabled = !isBusy,
                onClick = { onPreviewPdf(buildRequest(), totalLabels) },
                modifier = Modifier.weight(1f)
            )
            FluentPrimaryButton(
                "Cetak PDF",
                leadingIcon = FluentIcons.Print,
                enabled = !isBusy,
                onClick = { onPrintDirect(buildRequest(), totalLabels) },
                modifier = Modifier.weight(1f)
            )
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
