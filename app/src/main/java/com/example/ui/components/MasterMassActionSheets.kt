package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BulkAttributePatch
import com.example.data.MasterItemEntity
import com.example.data.api.BundleComponentRequest
import com.example.data.api.MasterLookupStore
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentTheme
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToLong

private fun roundPriceStep(value: Long, step: Int): Long {
    val safe = value.coerceAtLeast(0L)
    if (step <= 1) return safe
    val s = step.toLong()
    return ((safe + s / 2L) / s) * s
}

private fun formatMarginNumber(margin: Double): String {
    if (margin.isNaN() || margin.isInfinite()) return "0"
    val rounded = (margin * 10.0).roundToLong() / 10.0
    return if (rounded % 1.0 == 0.0) rounded.toLong().toString()
    else String.format(Locale.US, "%.1f", rounded)
}

/**
 * Drawer Mass Action "Harga" Master Barang:
 * Menampilkan daftar Nama Barang, Harga Beli, Harga Jual (editable), dan Margin % (editable)
 * yang saling tersinkronisasi dua arah (cross-editable), serta tombol Step-Up / Step-Down
 * di atas kolom margin untuk menggeser margin seluruh barang terpilih sekaligus.
 */
@Composable
fun CrossEditableBulkPricingSheetContent(
    selectedItems: List<MasterItemEntity>,
    isBusy: Boolean = false,
    onCancel: () -> Unit,
    onApplyPrices: (Map<String, Long>) -> Unit
) {
    val alias = FluentTheme.alias
    val priceInputs = remember(selectedItems) {
        mutableStateMapOf<String, String>().apply {
            selectedItems.forEach { put(it.id, it.price.toString()) }
        }
    }
    val marginInputs = remember(selectedItems) {
        mutableStateMapOf<String, String>().apply {
            selectedItems.forEach { item ->
                val m = if (item.cost > 0L) ((item.price - item.cost).toDouble() / item.cost) * 100.0 else 0.0
                put(item.id, formatMarginNumber(m))
            }
        }
    }

    var stepPercent by remember { mutableDoubleStateOf(2.0) }
    var roundingStep by remember { mutableIntStateOf(100) }
    val stepChoices = listOf(1.0, 2.0, 5.0, 10.0)
    val roundingOptions = listOf(0 to "Tanpa", 100 to "Rp 100", 500 to "Rp 500", 1000 to "Rp 1.000")

    fun shiftAllMargins(deltaPct: Double) {
        selectedItems.forEach { item ->
            val currentPrice = priceInputs[item.id]?.toLongOrNull() ?: item.price
            val currentMargin = marginInputs[item.id]?.toDoubleOrNull()
                ?: if (item.cost > 0L) ((currentPrice - item.cost).toDouble() / item.cost) * 100.0 else 0.0
            val nextMargin = (currentMargin + deltaPct).coerceAtLeast(-99.0)
            marginInputs[item.id] = formatMarginNumber(nextMargin)
            if (item.cost > 0L) {
                val rawPrice = (item.cost * (1.0 + nextMargin / 100.0)).roundToLong().coerceAtLeast(0L)
                val rounded = roundPriceStep(rawPrice, roundingStep)
                priceInputs[item.id] = rounded.toString()
            } else {
                val rawPrice = (currentPrice * (1.0 + deltaPct / 100.0)).roundToLong().coerceAtLeast(0L)
                priceInputs[item.id] = roundPriceStep(rawPrice, roundingStep).toString()
            }
        }
    }

    val belowCostCount = selectedItems.count { item ->
        val p = priceInputs[item.id]?.toLongOrNull() ?: item.price
        item.cost > 0L && p < item.cost
    }
    val modifiedMap = selectedItems.mapNotNull { item ->
        val nextPrice = priceInputs[item.id]?.toLongOrNull() ?: item.price
        if (nextPrice > 0L && nextPrice != item.price) item.id to nextPrice else null
    }.toMap()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Edit Harga Massal (${selectedItems.size} Barang)", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Harga jual & margin saling terhubung (cross-editable)",
                    style = MaterialTheme.typography.labelSmall,
                    color = alias.neutralForeground2
                )
            }
            if (modifiedMap.isNotEmpty()) {
                StatusBadge(
                    text = "${modifiedMap.size} diubah",
                    textColor = alias.brandForeground1,
                    backgroundColor = alias.brandBackground2
                )
            }
        }

        // Bilah Kontrol Step-Up / Step-Down Margin Semua Barang + Pembulatan
        FluentFormSection(title = "Geser Margin Semua Barang") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Langkah Margin (%)")
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        stepChoices.forEach { s ->
                            val selected = stepPercent == s
                            Surface(
                                onClick = { stepPercent = s },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) alias.brandBackground1 else alias.neutralBackground3,
                                border = BorderStroke(1.dp, if (selected) alias.brandBackground1 else alias.neutralStroke1)
                            ) {
                                Text(
                                    text = "${s.toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) alias.brandForegroundOnBrand else alias.neutralForeground1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FluentFieldLabel("Margin Semua")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            onClick = { shiftAllMargins(-stepPercent) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("bulk_price_margin_step_down"),
                            shape = RoundedCornerShape(10.dp),
                            color = alias.statusDangerBg,
                            border = BorderStroke(1.dp, alias.statusDangerFg.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                FluentIcon(
                                    resId = FluentIcons.SubtractSmall,
                                    contentDescription = "Turunkan margin semua",
                                    tint = alias.statusDangerFg,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "-${stepPercent.toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = alias.statusDangerFg
                                )
                            }
                        }
                        Surface(
                            onClick = { shiftAllMargins(stepPercent) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("bulk_price_margin_step_up"),
                            shape = RoundedCornerShape(10.dp),
                            color = alias.statusSuccessBg,
                            border = BorderStroke(1.dp, alias.statusSuccessFg.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                FluentIcon(
                                    resId = FluentIcons.AddSmall,
                                    contentDescription = "Naikkan margin semua",
                                    tint = alias.statusSuccessFg,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "+${stepPercent.toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = alias.statusSuccessFg
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bulatkan:",
                    style = MaterialTheme.typography.labelSmall,
                    color = alias.neutralForeground2
                )
                roundingOptions.forEach { (step, label) ->
                    val sel = roundingStep == step
                    Surface(
                        onClick = { roundingStep = step },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                        shape = RoundedCornerShape(8.dp),
                        color = if (sel) alias.brandBackground2 else alias.neutralBackground3,
                        border = BorderStroke(1.dp, if (sel) alias.brandStroke1 else alias.neutralStroke1)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            color = if (sel) alias.brandForeground1 else alias.neutralForeground1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        if (belowCostCount > 0) {
            FluentInfoBar(
                message = "$belowCostCount barang memiliki harga jual di bawah harga beli (potensi rugi).",
                severity = InfoBarSeverity.WARNING
            )
        }

        // Header Kolom Tabel
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(alias.neutralBackground3, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Barang / Harga Beli",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = alias.neutralForeground2,
                modifier = Modifier.weight(1.35f)
            )
            Text(
                text = "Harga Jual (Rp)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = alias.neutralForeground2,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Margin %",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = alias.neutralForeground2,
                modifier = Modifier.weight(0.75f)
            )
        }

        // Daftar Barang Cross-Editable
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            selectedItems.forEach { item ->
                val priceStr = priceInputs[item.id] ?: item.price.toString()
                val marginStr = marginInputs[item.id] ?: "0"
                val curPrice = priceStr.toLongOrNull() ?: 0L
                val isLoss = item.cost > 0L && curPrice > 0L && curPrice < item.cost

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isLoss) alias.statusDangerBg.copy(alpha = 0.25f) else alias.neutralBackground2,
                    border = BorderStroke(1.dp, if (isLoss) alias.statusDangerFg.copy(alpha = 0.45f) else alias.neutralStroke1)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1.35f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Beli ${FormatUtils.formatRupiah(item.cost)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isLoss) alias.statusDangerFg else alias.neutralForeground2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FluentTextBox(
                            value = priceStr,
                            onValueChange = { raw ->
                                if (raw.all(Char::isDigit)) {
                                    priceInputs[item.id] = raw
                                    val pr = raw.toLongOrNull()
                                    if (pr != null && item.cost > 0L) {
                                        val m = ((pr - item.cost).toDouble() / item.cost) * 100.0
                                        marginInputs[item.id] = formatMarginNumber(m)
                                    }
                                }
                            },
                            placeholder = "Rp",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        FluentTextBox(
                            value = marginStr,
                            onValueChange = { raw ->
                                val cleaned = raw.replace(",", ".")
                                if (cleaned.all { it.isDigit() || it == '.' || it == '-' } && cleaned.count { it == '.' } <= 1) {
                                    marginInputs[item.id] = cleaned
                                    val m = cleaned.toDoubleOrNull()
                                    if (m != null && item.cost > 0L) {
                                        val rawCalc = (item.cost * (1.0 + m / 100.0)).roundToLong().coerceAtLeast(0L)
                                        priceInputs[item.id] = roundPriceStep(rawCalc, roundingStep).toString()
                                    }
                                }
                            },
                            placeholder = "%",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(0.75f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = if (isBusy) "Menyimpan..." else "Simpan (${modifiedMap.size})",
                leadingIcon = FluentIcons.Save,
                enabled = !isBusy && modifiedMap.isNotEmpty(),
                onClick = { onApplyPrices(modifiedMap) },
                modifier = Modifier.weight(1.3f).testTag("bulk_price_apply_button")
            )
        }
    }
}

/**
 * Drawer Mass Action "Edit" Terpadu Master Barang:
 * Menggabungkan perubahan Status Aktif/Nonaktif + Atribut (Divisi, Kelompok, Satuan, Rak, Pemasok, Jenis, Konsinyasi)
 * dalam satu drawer ringkas tanpa daftar hardcoded.
 */
@Composable
fun UnifiedBulkEditSheetContent(
    selectedCount: Int,
    supplierOptions: List<String>,
    catalogItems: List<MasterItemEntity>,
    isBusy: Boolean = false,
    onCancel: () -> Unit,
    onApply: (BulkAttributePatch) -> Unit
) {
    val lookups = remember { MasterLookupStore.current }
    val noChange = "Tidak Diubah"

    val divisionChoices = remember(lookups, catalogItems) {
        val db = lookups.divisions.allNames()
        val base = db.ifEmpty { catalogItems.map { it.category.trim() }.filter { it.isNotBlank() }.distinct().sorted() }
        listOf(noChange) + base
    }
    var selectedDiv by remember { mutableStateOf(noChange) }

    val groupChoices = remember(lookups, selectedDiv, catalogItems) {
        val db = if (selectedDiv != noChange) lookups.groupsForDivision(selectedDiv).map { it.second }
        else lookups.groups.allNames()
        val base = db.ifEmpty { catalogItems.map { it.groupName.trim() }.filter { it.isNotBlank() }.distinct().sorted() }
        listOf(noChange) + base.distinct()
    }
    var selectedGroup by remember { mutableStateOf(noChange) }

    val unitChoices = remember(lookups, catalogItems) {
        val db = lookups.units.allNames()
        val base = db.ifEmpty { catalogItems.map { it.unit.trim() }.filter { it.isNotBlank() }.distinct().sorted() }
        listOf(noChange) + base
    }
    var selectedUnit by remember { mutableStateOf(noChange) }

    val rackChoices = remember(lookups, catalogItems) {
        val db = lookups.racks.allNames()
        val base = db.ifEmpty { catalogItems.map { it.rack.trim() }.filter { it.isNotBlank() && it != "-" }.distinct().sorted() }
        listOf(noChange) + base
    }
    var selectedRack by remember { mutableStateOf(noChange) }

    val supplierChoices = remember(supplierOptions) { listOf(noChange) + supplierOptions }
    var selectedSupplier by remember { mutableStateOf(noChange) }

    val itemTypeChoices = remember(lookups) {
        val types = lookups.enums.itemTypes
            .ifEmpty { lookups.itemTypes.allNames() }
            .ifEmpty { listOf("Barang", "BHP", "Barang Gabungan", "Jasa") }
        listOf(noChange) + types
    }
    var selectedType by remember { mutableStateOf(noChange) }
    var consignmentChoice by remember { mutableStateOf(noChange) }
    var statusChoice by remember { mutableStateOf(noChange) } // Tidak Diubah, Aktifkan Semua, Nonaktifkan Semua
    var cekFisikChoice by remember { mutableStateOf(noChange) }
    var stPoinChoice by remember { mutableStateOf(noChange) }
    var dptVoucherChoice by remember { mutableStateOf(noChange) }

    val hasAnyChange = listOf(
        selectedDiv, selectedGroup, selectedUnit, selectedRack, selectedSupplier,
        selectedType, consignmentChoice, statusChoice, cekFisikChoice, stPoinChoice, dptVoucherChoice
    ).any { it != noChange }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Edit Massal ($selectedCount Barang)", style = MaterialTheme.typography.titleMedium)
        Text(
            "Ubah status aktif/nonaktif dan atribut barang sekaligus dalam satu formulir.",
            style = MaterialTheme.typography.labelSmall,
            color = FluentTheme.alias.neutralForeground2
        )

        // Bagian 1: Status Aktif / Nonaktif
        FluentFormSection(title = "Status Barang") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(noChange, "Aktifkan", "Nonaktifkan").forEach { opt ->
                    FluentPillButton(
                        text = opt,
                        selected = statusChoice == opt,
                        onClick = { statusChoice = opt },
                        modifier = Modifier.weight(1f).testTag("bulk_edit_status_$opt")
                    )
                }
            }
        }

        // Bagian 2: Klasifikasi & Lokasi (100% DB)
        FluentFormSection(title = "Atribut Katalog & Lokasi") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Divisi")
                    FluentDropdownChip(
                        selectedLabel = selectedDiv,
                        options = divisionChoices,
                        onSelect = {
                            selectedDiv = it
                            selectedGroup = noChange
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Kelompok")
                    FluentDropdownChip(
                        selectedLabel = selectedGroup,
                        options = groupChoices,
                        onSelect = { selectedGroup = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Satuan")
                    FluentDropdownChip(
                        selectedLabel = selectedUnit,
                        options = unitChoices,
                        onSelect = { selectedUnit = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Kode Rak")
                    FluentDropdownChip(
                        selectedLabel = selectedRack,
                        options = rackChoices,
                        onSelect = { selectedRack = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Pemasok")
                    FluentDropdownChip(
                        selectedLabel = selectedSupplier,
                        options = supplierChoices,
                        onSelect = { selectedSupplier = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(modifier = Modifier.weight(0.9f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Jenis")
                    FluentDropdownChip(
                        selectedLabel = selectedType,
                        options = itemTypeChoices,
                        onSelect = { selectedType = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Bagian 3: Opsi Lanjutan (dapat dilipat agar tetap ringkas)
        FluentCollapsibleSection(
            title = "Opsi Konsinyasi, Poin & Voucher",
            subtitle = "Opsional — biarkan 'Tidak Diubah' jika tidak perlu",
            initiallyExpanded = false
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Konsinyasi")
                    FluentDropdownChip(
                        selectedLabel = consignmentChoice,
                        options = listOf(noChange, "Ya", "Tidak"),
                        onSelect = { consignmentChoice = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Cek Fisik")
                    FluentDropdownChip(
                        selectedLabel = cekFisikChoice,
                        options = listOf(noChange, "Ya", "Tidak"),
                        onSelect = { cekFisikChoice = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Dapat Poin")
                    FluentDropdownChip(
                        selectedLabel = stPoinChoice,
                        options = listOf(noChange, "Ya", "Tidak"),
                        onSelect = { stPoinChoice = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Dapat Voucher")
                    FluentDropdownChip(
                        selectedLabel = dptVoucherChoice,
                        options = listOf(noChange, "Ya", "Tidak"),
                        onSelect = { dptVoucherChoice = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = if (isBusy) "Menerapkan..." else "Terapkan Perubahan",
                leadingIcon = FluentIcons.Checkmark,
                enabled = !isBusy && hasAnyChange,
                onClick = {
                    fun triBool(v: String): Boolean? = when (v) {
                        "Ya", "Aktifkan" -> true
                        "Tidak", "Nonaktifkan" -> false
                        else -> null
                    }
                    onApply(
                        BulkAttributePatch(
                            category = selectedDiv.takeIf { it != noChange },
                            groupName = selectedGroup.takeIf { it != noChange },
                            rack = selectedRack.takeIf { it != noChange },
                            supplier = selectedSupplier.takeIf { it != noChange },
                            unit = selectedUnit.takeIf { it != noChange },
                            itemType = selectedType.takeIf { it != noChange },
                            isConsignment = triBool(consignmentChoice),
                            cekFisik = triBool(cekFisikChoice),
                            stPoin = triBool(stPoinChoice),
                            dptVoucher = triBool(dptVoucherChoice),
                            isActive = triBool(statusChoice)
                        )
                    )
                },
                modifier = Modifier.weight(1.3f).testTag("bulk_unified_edit_apply")
            )
        }
    }
}

/**
 * Drawer Mass Action "Buat Paket / Bundle" dari barang-barang yang dipilih pengguna.
 * Membuat barang baru bertipe "Barang Gabungan" beserta komponen penyusunnya.
 */
@Composable
fun CreateBundleFromSelectionSheetContent(
    selectedItems: List<MasterItemEntity>,
    catalogItems: List<MasterItemEntity>,
    isBusy: Boolean = false,
    onGenerateCode: suspend (divisi: String?, kelompok: String?) -> PluLookupResult,
    onCancel: () -> Unit,
    onCreateBundle: (MasterItemEntity, List<BundleComponentRequest>) -> Unit
) {
    val scope = rememberCoroutineScope()
    val alias = FluentTheme.alias
    val lookups = remember { MasterLookupStore.current }

    val qtyById = remember(selectedItems) {
        mutableStateMapOf<String, Int>().apply {
            selectedItems.forEach { put(it.id, 1) }
        }
    }

    val divisionPairs = remember(lookups, catalogItems) {
        val db = lookups.divisions.allPairs()
        if (db.isNotEmpty()) db
        else catalogItems.map { it.category.trim() }.filter { it.isNotBlank() }.distinct().sorted().map { it to it }
    }
    var category by remember(divisionPairs, selectedItems) {
        mutableStateOf(selectedItems.firstOrNull()?.category?.takeIf { it.isNotBlank() } ?: divisionPairs.firstOrNull()?.second.orEmpty())
    }
    val groupPairs = remember(lookups, category, catalogItems) {
        val db = lookups.groupsForDivision(category)
        if (db.isNotEmpty()) db
        else catalogItems.map { it.groupName.trim() }.filter { it.isNotBlank() }.distinct().sorted().map { it to it }
    }
    var groupName by remember(groupPairs, selectedItems) {
        mutableStateOf(selectedItems.firstOrNull()?.groupName?.takeIf { it.isNotBlank() } ?: groupPairs.firstOrNull()?.second.orEmpty())
    }
    val unitChoices = remember(lookups, catalogItems) {
        (lookups.units.allNames() + catalogItems.map { it.unit.trim() }).filter { it.isNotBlank() }.distinct()
    }
    var unit by remember(unitChoices) {
        mutableStateOf(unitChoices.firstOrNull { it.contains("PAKET", true) || it.contains("PKT", true) } ?: unitChoices.firstOrNull().orEmpty())
    }

    var code by remember { mutableStateOf("") }
    var userEditedCode by remember { mutableStateOf(false) }
    var isFetchingPlu by remember { mutableStateOf(false) }
    var pluWarning by remember { mutableStateOf<String?>(null) }
    var bundleName by remember(selectedItems) {
        mutableStateOf(
            if (selectedItems.size == 2) "Paket ${selectedItems[0].name.take(16)} + ${selectedItems[1].name.take(16)}"
            else "Paket Bundling (${selectedItems.size} Item)"
        )
    }

    val totalCost = selectedItems.sumOf { (qtyById[it.id] ?: 1) * it.cost }
    val totalRetail = selectedItems.sumOf { (qtyById[it.id] ?: 1) * it.price }
    var priceText by remember(selectedItems) { mutableStateOf(totalRetail.toString()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    suspend fun fetchOnlinePlu() {
        if (category.isBlank() || groupName.isBlank()) return
        isFetchingPlu = true
        pluWarning = null
        val res = onGenerateCode(category, groupName)
        isFetchingPlu = false
        if (!res.code.isNullOrBlank()) {
            code = res.code
        } else {
            pluWarning = res.error ?: "Auto PLU gagal. Pastikan perangkat terhubung online."
        }
    }

    LaunchedEffect(category, groupName) {
        if (!userEditedCode && category.isNotBlank() && groupName.isNotBlank()) {
            fetchOnlinePlu()
        }
    }

    val bundlePrice = priceText.toLongOrNull() ?: 0L
    val savings = (totalRetail - bundlePrice).coerceAtLeast(0L)
    val marginProfit = bundlePrice - totalCost

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Buat Paket / Bundle Baru", style = MaterialTheme.typography.titleMedium)
        Text(
            "Membuat barang baru bertipe Barang Gabungan dari ${selectedItems.size} item terpilih.",
            style = MaterialTheme.typography.labelSmall,
            color = alias.neutralForeground2
        )

        if (errorMessage != null) {
            FluentInfoBar(message = errorMessage.orEmpty(), severity = InfoBarSeverity.ERROR, onDismiss = { errorMessage = null })
        }
        if (pluWarning != null) {
            FluentInfoBar(message = pluWarning.orEmpty(), severity = InfoBarSeverity.WARNING, onDismiss = { pluWarning = null })
        }

        // Identitas Paket
        FluentFormSection(title = "Identitas Paket") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Divisi", required = true)
                    val divLabels = divisionPairs.map { lookups.formatCodeName(it.first, it.second) }
                    val curLabel = divisionPairs.firstOrNull { it.second.equals(category, true) }
                        ?.let { lookups.formatCodeName(it.first, it.second) } ?: category
                    FluentDropdownChip(
                        selectedLabel = curLabel.ifBlank { "Pilih Divisi" },
                        options = divLabels,
                        onSelect = { chosen ->
                            val m = divisionPairs.firstOrNull { lookups.formatCodeName(it.first, it.second) == chosen }
                            category = m?.second ?: chosen.substringAfter(" - ", chosen)
                            userEditedCode = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Kelompok", required = true)
                    val grpLabels = groupPairs.map { lookups.formatCodeName(it.first, it.second) }
                    val curLabel = groupPairs.firstOrNull { it.second.equals(groupName, true) }
                        ?.let { lookups.formatCodeName(it.first, it.second) } ?: groupName
                    FluentDropdownChip(
                        selectedLabel = curLabel.ifBlank { "Pilih Kelompok" },
                        options = grpLabels,
                        onSelect = { chosen ->
                            val m = groupPairs.firstOrNull { lookups.formatCodeName(it.first, it.second) == chosen }
                            groupName = m?.second ?: chosen.substringAfter(" - ", chosen)
                            userEditedCode = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            FluentCodeFieldWithAuto(
                label = if (isFetchingPlu) "PLU / Kode Paket * (Mengambil...)" else "PLU / Kode Paket *",
                value = code,
                onValueChange = {
                    code = it
                    userEditedCode = true
                },
                placeholder = "Auto PLU (online)",
                onGenerateAuto = {
                    userEditedCode = false
                    scope.launch { fetchOnlinePlu() }
                }
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FluentFieldLabel("Nama Paket", required = true)
                FluentTextBox(value = bundleName, onValueChange = { bundleName = it }, placeholder = "Contoh: Paket Sembako Hemat")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1.2f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Harga Jual Paket (Rp)", required = true)
                    FluentTextBox(
                        value = priceText,
                        onValueChange = { if (it.all(Char::isDigit)) priceText = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Column(modifier = Modifier.weight(0.8f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Satuan")
                    if (unitChoices.isNotEmpty()) {
                        FluentDropdownChip(
                            selectedLabel = unit.ifBlank { unitChoices.first() },
                            options = unitChoices,
                            onSelect = { unit = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        FluentTextBox(value = unit, onValueChange = { unit = it.uppercase() }, placeholder = "PAKET")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Modal: ${FormatUtils.formatRupiah(totalCost)} • Eceran: ${FormatUtils.formatRupiah(totalRetail)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = alias.neutralForeground2
                )
                Text(
                    text = if (savings > 0L) "Hemat ${FormatUtils.formatRupiah(savings)}"
                    else "Laba ${FormatUtils.formatRupiah(marginProfit)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (marginProfit >= 0L) alias.statusSuccessFg else alias.statusDangerFg
                )
            }
        }

        // Daftar Komponen Terpilih dengan Stepper Qty
        FluentFormSection(title = "Isi Komponen Paket (${selectedItems.size})") {
            selectedItems.forEachIndexed { index, item ->
                val qty = qtyById[item.id] ?: 1
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.id} • ${FormatUtils.formatRupiah(item.price)} / ${item.unit.ifBlank { "PCS" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = alias.neutralForeground2
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (qty > 1) qtyById[item.id] = qty - 1 },
                            enabled = qty > 1
                        ) {
                            FluentIcon(
                                resId = FluentIcons.SubtractSmall,
                                contentDescription = "Kurangi qty ${item.name}",
                                tint = alias.neutralForeground1,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = qty.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(26.dp)
                        )
                        IconButton(onClick = { qtyById[item.id] = qty + 1 }) {
                            FluentIcon(
                                resId = FluentIcons.Add,
                                contentDescription = "Tambah qty ${item.name}",
                                tint = alias.brandForeground1,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                if (index < selectedItems.lastIndex) {
                    HorizontalDivider(color = alias.neutralStroke1.copy(alpha = 0.5f))
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = if (isBusy) "Menyimpan..." else "Simpan Paket",
                leadingIcon = FluentIcons.Save,
                enabled = !isBusy,
                onClick = {
                    when {
                        code.isBlank() -> errorMessage = "PLU / Kode Paket wajib diisi (pastikan online untuk Auto PLU)."
                        bundleName.isBlank() -> errorMessage = "Nama paket wajib diisi."
                        bundlePrice <= 0L -> errorMessage = "Harga jual paket harus lebih dari Rp 0."
                        else -> {
                            errorMessage = null
                            val bundleCode = code.trim()
                            val bundleEntity = MasterItemEntity(
                                id = bundleCode,
                                sku = bundleCode,
                                name = bundleName.trim(),
                                unit = unit.ifBlank { "PAKET" },
                                itemType = "Barang Gabungan",
                                category = category,
                                groupName = groupName,
                                rack = selectedItems.firstOrNull()?.rack ?: "-",
                                supplier = selectedItems.firstOrNull()?.supplier ?: "-",
                                price = bundlePrice,
                                cost = totalCost,
                                stock = 0,
                                isActive = true,
                                createdAtIso = com.example.data.api.FlexibleJson.nowIsoDateTime()
                            )
                            val components = selectedItems.map {
                                BundleComponentRequest(
                                    kodeBarang = it.id,
                                    jml = (qtyById[it.id] ?: 1).toDouble()
                                )
                            }
                            onCreateBundle(bundleEntity, components)
                        }
                    }
                },
                modifier = Modifier.weight(1.3f).testTag("bulk_create_bundle_save")
            )
        }
    }
}

/**
 * Dialog/Sheet Konfirmasi Mass Action PO saat barang terpilih berasal dari pemasok yang berbeda-beda.
 * - Jika Ya: memilih pemasok tujuan lalu membuka form PO terisi otomatis dengan barang terpilih.
 * - Jika Tidak: membatalkan & menghapus seluruh pilihan barang di Master Barang.
 */
@Composable
fun MultiSupplierPoConfirmSheetContent(
    selectedItems: List<MasterItemEntity>,
    distinctSuppliers: List<String>,
    allSuppliers: List<String>,
    recommendedSupplier: String,
    onRejectAndClearSelection: () -> Unit,
    onConfirmProceed: (targetSupplier: String) -> Unit
) {
    val alias = FluentTheme.alias
    val options = remember(allSuppliers, distinctSuppliers, recommendedSupplier) {
        (listOf(recommendedSupplier) + distinctSuppliers + allSuppliers)
            .map { it.trim() }
            .filter { it.isNotBlank() && it != "-" }
            .distinct()
    }
    var targetSupplier by remember(options, recommendedSupplier) {
        mutableStateOf(recommendedSupplier.takeIf { it.isNotBlank() && it != "-" } ?: options.firstOrNull().orEmpty())
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Pemasok Barang Berbeda", style = MaterialTheme.typography.titleMedium)

        FluentInfoBar(
            message = "Barang terpilih (${selectedItems.size} item) berasal dari ${distinctSuppliers.size} pemasok berbeda. Apakah Anda ingin merubah pemasok dari pemasok aslinya?",
            severity = InfoBarSeverity.WARNING
        )

        FluentFormSection(title = "Pemasok Ditemukan pada Item Terpilih") {
            distinctSuppliers.forEach { sup ->
                val count = selectedItems.count { it.supplier.equals(sup, ignoreCase = true) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = sup.ifBlank { "Tanpa Pemasok" },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "$count barang",
                        style = MaterialTheme.typography.labelSmall,
                        color = alias.neutralForeground2
                    )
                }
            }
        }

        FluentFormSection(title = "Pilih Pemasok Tujuan PO") {
            FluentFieldLabel("Pemasok untuk seluruh barang di PO ini", required = true)
            if (options.isNotEmpty()) {
                FluentDropdownChip(
                    selectedLabel = targetSupplier.ifBlank { options.first() },
                    options = options,
                    onSelect = { targetSupplier = it },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                FluentTextBox(
                    value = targetSupplier,
                    onValueChange = { targetSupplier = it },
                    placeholder = "Nama pemasok tujuan..."
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton(
                text = "Tidak (Hapus Pilihan)",
                onClick = onRejectAndClearSelection,
                modifier = Modifier.weight(1f).testTag("mass_po_supplier_cancel_clear")
            )
            FluentPrimaryButton(
                text = "Ya, Lanjut Buat PO",
                leadingIcon = FluentIcons.CartRegular,
                enabled = targetSupplier.isNotBlank(),
                onClick = { onConfirmProceed(targetSupplier) },
                modifier = Modifier.weight(1.2f).testTag("mass_po_supplier_confirm")
            )
        }
    }
}
