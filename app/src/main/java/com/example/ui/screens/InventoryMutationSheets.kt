package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MasterItemEntity
import com.example.data.api.BranchMutationRequest
import com.example.data.api.MasterLookupStore
import com.example.data.api.MutationItemRequest
import com.example.data.api.WarehouseMutationRequest
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.FluentCompactIconButton
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentFieldLabel
import com.example.ui.components.FluentFormSection
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPillButton
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentStepper
import com.example.ui.components.FluentTextBox
import com.example.ui.components.InfoBarSeverity
import com.example.ui.theme.FluentTheme

private data class DraftMutationLine(
    val kodeBarang: String,
    val namaBarang: String,
    val qty: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WarehouseMutationSheet(
    warehouses: List<String>,
    catalogItems: List<MasterItemEntity>,
    isSubmitting: Boolean,
    initialItemCode: String? = null,
    initialItemCodes: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onSubmit: (WarehouseMutationRequest) -> Unit
) {
    var fromWh by remember(warehouses) { mutableStateOf(warehouses.firstOrNull().orEmpty()) }
    var toWh by remember(warehouses) { mutableStateOf(warehouses.getOrElse(1) { warehouses.firstOrNull().orEmpty() }) }
    val resolvedInitialCodes = remember(initialItemCode, initialItemCodes) {
        buildList {
            if (!initialItemCode.isNullOrBlank()) add(initialItemCode.trim())
            initialItemCodes.forEach { raw ->
                val clean = raw.trim()
                if (clean.isNotBlank() && none { it.equals(clean, ignoreCase = true) }) add(clean)
            }
        }
    }
    val cartLines = remember(resolvedInitialCodes) {
        mutableStateListOf<DraftMutationLine>().apply {
            resolvedInitialCodes.forEach { code ->
                val found = catalogItems.firstOrNull { it.id.equals(code, true) }
                add(DraftMutationLine(kodeBarang = found?.id ?: code, namaBarang = found?.name ?: code, qty = 1))
            }
        }
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Mutasi Antar Gudang", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "Pindahkan satu atau beberapa barang antar gudang sekaligus.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (errorMsg != null) {
                FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
            }
            FluentFormSection(title = "Gudang Asal & Tujuan") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Dari Gudang", required = true)
                        if (warehouses.isNotEmpty()) {
                            FluentDropdownChip(fromWh.ifBlank { warehouses.first() }, warehouses, { fromWh = it }, Modifier.fillMaxWidth())
                        } else {
                            FluentTextBox(value = fromWh, onValueChange = { fromWh = it }, placeholder = "Kode gudang")
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Ke Gudang", required = true)
                        if (warehouses.isNotEmpty()) {
                            FluentDropdownChip(toWh.ifBlank { warehouses.first() }, warehouses, { toWh = it }, Modifier.fillMaxWidth())
                        } else {
                            FluentTextBox(value = toWh, onValueChange = { toWh = it }, placeholder = "Kode gudang")
                        }
                    }
                }
            }

            MutationItemCartSection(
                catalogItems = catalogItems,
                cartLines = cartLines,
                scanButtonTestTag = "warehouse_mutation_scan_button"
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentSecondaryButton("Batal", onClick = onDismiss, modifier = Modifier.weight(0.9f))
                FluentPrimaryButton(
                    text = if (isSubmitting) "Memproses..." else "Kirim Mutasi (${cartLines.size})",
                    leadingIcon = FluentIcons.ArrowSwap,
                    enabled = !isSubmitting,
                    onClick = {
                        val fCode = fromWh.substringBefore(" - ").trim()
                        val tCode = toWh.substringBefore(" - ").trim()
                        when {
                            fCode.isBlank() || tCode.isBlank() -> errorMsg = "Kode gudang asal dan tujuan wajib diisi."
                            fCode.equals(tCode, true) -> errorMsg = "Gudang asal dan tujuan tidak boleh sama."
                            cartLines.isEmpty() -> errorMsg = "Tambahkan minimal 1 barang ke daftar mutasi."
                            else -> onSubmit(
                                WarehouseMutationRequest(
                                    gudangAsal = fCode,
                                    gudangTujuan = tCode,
                                    items = cartLines.map { MutationItemRequest(it.kodeBarang, it.qty.toDouble()) }
                                )
                            )
                        }
                    },
                    modifier = Modifier.weight(1.3f).testTag("warehouse_mutation_submit_button")
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BranchMutationSheet(
    warehouses: List<String>,
    catalogItems: List<MasterItemEntity>,
    isSubmitting: Boolean,
    initialItemCodes: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onSubmit: (BranchMutationRequest) -> Unit
) {
    val branchOptions = remember {
        MasterLookupStore.current.branches.allPairs()
            .map { (code, name) -> if (code.equals(name, true)) code else "$code - $name" }
            .distinct()
    }
    var jenis by remember { mutableStateOf("KIRIM") }
    var gudang by remember(warehouses) { mutableStateOf(warehouses.firstOrNull().orEmpty()) }
    var cabangAsal by remember(branchOptions) {
        mutableStateOf(branchOptions.firstOrNull().orEmpty())
    }
    var cabangTujuan by remember(branchOptions) {
        mutableStateOf(branchOptions.getOrElse(1) { branchOptions.firstOrNull().orEmpty() })
    }
    val resolvedInitialCodes = remember(initialItemCodes) {
        initialItemCodes.map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.uppercase() }
    }
    val cartLines = remember(resolvedInitialCodes) {
        mutableStateListOf<DraftMutationLine>().apply {
            resolvedInitialCodes.forEach { code ->
                val found = catalogItems.firstOrNull { it.id.equals(code, true) }
                add(DraftMutationLine(kodeBarang = found?.id ?: code, namaBarang = found?.name ?: code, qty = 1))
            }
        }
    }
    var catatan by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Mutasi Antar Cabang", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "Kirim atau terima pengiriman stok multi-item antar cabang.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (errorMsg != null) {
                FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentPillButton(
                    text = "KIRIM",
                    selected = jenis == "KIRIM",
                    onClick = { jenis = "KIRIM" },
                    modifier = Modifier.weight(1f)
                )
                FluentPillButton(
                    text = "TERIMA",
                    selected = jenis == "TERIMA",
                    onClick = { jenis = "TERIMA" },
                    modifier = Modifier.weight(1f)
                )
            }
            FluentFormSection(title = "Rute Cabang & Gudang") {
                FluentFieldLabel("Gudang Lokal")
                if (warehouses.isNotEmpty()) {
                    FluentDropdownChip(gudang.ifBlank { warehouses.first() }, warehouses, { gudang = it }, Modifier.fillMaxWidth())
                } else {
                    FluentTextBox(value = gudang, onValueChange = { gudang = it }, placeholder = "Kode gudang")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Cabang Asal", required = true)
                        if (branchOptions.size >= 2) {
                            FluentDropdownChip(cabangAsal.ifBlank { branchOptions.first() }, branchOptions, { cabangAsal = it }, Modifier.fillMaxWidth())
                        } else {
                            FluentTextBox(value = cabangAsal, onValueChange = { cabangAsal = it }, placeholder = "Kode cabang asal")
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Cabang Tujuan", required = true)
                        if (branchOptions.size >= 2) {
                            FluentDropdownChip(cabangTujuan.ifBlank { branchOptions.first() }, branchOptions, { cabangTujuan = it }, Modifier.fillMaxWidth())
                        } else {
                            FluentTextBox(value = cabangTujuan, onValueChange = { cabangTujuan = it }, placeholder = "Kode cabang tujuan")
                        }
                    }
                }
                FluentFieldLabel("Catatan")
                FluentTextBox(value = catatan, onValueChange = { catatan = it }, placeholder = "Opsional...")
            }

            MutationItemCartSection(
                catalogItems = catalogItems,
                cartLines = cartLines,
                scanButtonTestTag = "branch_mutation_scan_button"
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentSecondaryButton("Batal", onClick = onDismiss, modifier = Modifier.weight(0.9f))
                FluentPrimaryButton(
                    text = if (isSubmitting) "Menyimpan..." else "Simpan Mutasi (${cartLines.size})",
                    leadingIcon = FluentIcons.Save,
                    enabled = !isSubmitting,
                    onClick = {
                        val asalCode = cabangAsal.substringBefore(" - ").trim()
                        val tujuanCode = cabangTujuan.substringBefore(" - ").trim()
                        when {
                            asalCode.isBlank() || tujuanCode.isBlank() -> errorMsg = "Cabang asal dan tujuan wajib diisi."
                            asalCode.equals(tujuanCode, ignoreCase = true) -> errorMsg = "Cabang asal dan tujuan tidak boleh sama."
                            cartLines.isEmpty() -> errorMsg = "Tambahkan minimal 1 barang ke daftar mutasi."
                            else -> onSubmit(
                                BranchMutationRequest(
                                    jenis = jenis,
                                    kodeGudang = gudang.substringBefore(" - ").trim(),
                                    cabangAsal = asalCode,
                                    cabangTujuan = tujuanCode,
                                    catatan = catatan.trim().ifBlank { null },
                                    items = cartLines.map { MutationItemRequest(it.kodeBarang, it.qty.toDouble()) }
                                )
                            )
                        }
                    },
                    modifier = Modifier.weight(1.3f).testTag("branch_mutation_submit_button")
                )
            }
        }
    }
}

@Composable
private fun MutationItemCartSection(
    catalogItems: List<MasterItemEntity>,
    cartLines: androidx.compose.runtime.snapshots.SnapshotStateList<DraftMutationLine>,
    scanButtonTestTag: String
) {
    val colors = FluentTheme.colors
    var searchQuery by remember { mutableStateOf("") }
    var pickedQty by remember { mutableIntStateOf(1) }
    var showScanner by remember { mutableStateOf(false) }
    var scanNotice by remember { mutableStateOf<String?>(null) }

    val filteredCatalog = remember(catalogItems, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) catalogItems
        else catalogItems.filter {
            it.name.lowercase().contains(q) ||
                it.id.lowercase().contains(q) ||
                it.sku.lowercase().contains(q)
        }
    }
    val dropdownOptions = remember(filteredCatalog) {
        filteredCatalog.take(40).map { "${it.id} - ${it.name}" }
    }
    var selectedLabel by remember(dropdownOptions) {
        mutableStateOf(dropdownOptions.firstOrNull().orEmpty())
    }
    var manualCode by remember { mutableStateOf("") }

    fun addOrIncrement(code: String, name: String, deltaQty: Int) {
        val cleanCode = code.trim()
        if (cleanCode.isBlank() || deltaQty <= 0) return
        val existingIdx = cartLines.indexOfFirst { it.kodeBarang.equals(cleanCode, ignoreCase = true) }
        if (existingIdx >= 0) {
            val prev = cartLines[existingIdx]
            cartLines[existingIdx] = prev.copy(qty = (prev.qty + deltaQty).coerceAtMost(9999))
        } else {
            cartLines.add(DraftMutationLine(kodeBarang = cleanCode, namaBarang = name.ifBlank { cleanCode }, qty = deltaQty))
        }
    }

    FluentFormSection(title = "Daftar Barang Mutasi (${cartLines.size})") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FluentTextBox(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = "Cari nama / kode / barcode...",
                leadingIcon = FluentIcons.Search,
                modifier = Modifier.weight(1f)
            )
            FluentCompactIconButton(
                iconRes = FluentIcons.BarcodeScanner,
                contentDesc = "Pindai barcode barang",
                onClick = { showScanner = true },
                modifier = Modifier.testTag(scanButtonTestTag)
            )
        }

        if (scanNotice != null) {
            FluentInfoBar(scanNotice.orEmpty(), InfoBarSeverity.INFO, onDismiss = { scanNotice = null })
        }

        if (dropdownOptions.isNotEmpty()) {
            FluentDropdownChip(
                selectedLabel = selectedLabel.ifBlank { dropdownOptions.first() },
                options = dropdownOptions,
                onSelect = { selectedLabel = it },
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            FluentTextBox(
                value = manualCode,
                onValueChange = { manualCode = it },
                placeholder = "Masukkan kode barang manual (mis. B0001)"
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FluentStepper(value = pickedQty, onValueChange = { pickedQty = it }, min = 1, max = 999)
            FluentSecondaryButton(
                text = "Tambah ke Daftar",
                leadingIcon = FluentIcons.Add,
                onClick = {
                    if (dropdownOptions.isNotEmpty()) {
                        val active = selectedLabel.ifBlank { dropdownOptions.first() }
                        val code = active.substringBefore(" - ").trim()
                        val name = active.substringAfter(" - ", code).trim()
                        addOrIncrement(code, name, pickedQty)
                    } else if (manualCode.isNotBlank()) {
                        addOrIncrement(manualCode, manualCode, pickedQty)
                        manualCode = ""
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }

        if (cartLines.isEmpty()) {
            Text(
                text = "Belum ada barang dipilih. Pilih barang di atas atau pindai barcode.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            cartLines.forEachIndexed { idx, line ->
                if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = line.namaBarang,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = line.kodeBarang,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FluentStepper(
                        value = line.qty,
                        onValueChange = { nextQty ->
                            cartLines[idx] = line.copy(qty = nextQty)
                        },
                        min = 1,
                        max = 9999
                    )
                    IconButton(onClick = { cartLines.removeAt(idx) }) {
                        FluentIcon(
                            resId = FluentIcons.Delete,
                            contentDescription = "Hapus ${line.namaBarang}",
                            tint = colors.roseText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(
            title = "Pindai Barcode Mutasi",
            subtitle = "Arahkan kamera ke barcode barang untuk menambahkan (+1) ke daftar.",
            onDismiss = { showScanner = false },
            onScanned = { raw ->
                showScanner = false
                val clean = raw.trim()
                val match = catalogItems.firstOrNull {
                    it.sku.equals(clean, true) || it.id.equals(clean, true) || it.name.equals(clean, true)
                }
                if (match != null) {
                    addOrIncrement(match.id, match.name, 1)
                    scanNotice = "+1 ${match.name} (${match.id}) ditambahkan."
                } else {
                    addOrIncrement(clean, clean, 1)
                    scanNotice = "+1 kode $clean ditambahkan."
                }
            }
        )
    }
}
