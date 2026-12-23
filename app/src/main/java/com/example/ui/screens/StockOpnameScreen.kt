package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MasterItemEntity
import com.example.data.api.ApiResult
import com.example.data.api.MasterLookupStore
import com.example.data.api.ScannedProductResult
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentFieldLabel
import com.example.ui.components.FluentFormSection
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPillButton
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSearchField
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentStepper
import com.example.ui.components.FluentTextBox
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentTheme
import kotlinx.coroutines.launch
import org.json.JSONObject

private enum class OpnameCountFilter(val label: String) {
    ALL("Semua"),
    UNCOUNTED("Belum Dihitung"),
    COUNTED("Sudah Dihitung"),
    VARIANCE("Ada Selisih")
}

/**
 * Halaman khusus Stok Opname Berjalan untuk penggunaan nyaman di HP/Tablet:
 * - Scan barcode kamera real-time & foto barcode galeri (CameraX + ML Kit)
 * - Pencarian instan & filter Gudang, Divisi, Kelompok, Rak, Status Hitung
 * - Stepper +/- besar 48dp & input angka langsung dengan badge selisih real-time
 * - Auto-save draft lokal di DataStore agar aman saat berpindah layar
 * - Pratinjau & kirim batch penyesuaian ke server (POST /api/inventory/adjustments)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockOpnameScreen(
    items: List<MasterItemEntity>,
    savedDraftJson: String,
    isSubmitting: Boolean,
    onSaveDraftJson: (String) -> Unit,
    onScanLookup: suspend (String) -> ApiResult<ScannedProductResult>,
    onSubmitBatch: (kodeGudang: String, keterangan: String, counts: Map<String, Int>, onSuccess: () -> Unit) -> Unit,
    onNotify: (String, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = FluentTheme.colors
    val scope = rememberCoroutineScope()

    val warehouseOptions = remember {
        val fromLookup = MasterLookupStore.current.warehouses.codeToName.entries
            .map { "${it.key} - ${it.value}" }
            .distinct()
        fromLookup.ifEmpty { listOf("UTAMA - Gudang Utama", "TOKO - Gudang Toko") }
    }

    var selectedWarehouse by remember { mutableStateOf(warehouseOptions.first()) }
    var sessionNote by remember { mutableStateOf("Stok Opname Berjalan") }
    var searchQuery by remember { mutableStateOf("") }
    var divisionFilter by remember { mutableStateOf("Semua") }
    var groupFilter by remember { mutableStateOf("Semua") }
    var rackFilter by remember { mutableStateOf("Semua") }
    var countFilter by remember { mutableStateOf(OpnameCountFilter.ALL) }
    var showFilters by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var showConfirmSheet by remember { mutableStateOf(false) }
    var lastScannedBanner by remember { mutableStateOf<String?>(null) }
    var highlightedCode by remember { mutableStateOf<String?>(null) }

    // Map kodeBarang -> stok fisik hasil hitung (hanya berisi barang yang sudah disentuh/dihitung)
    val physicalCounts = remember { mutableStateMapOf<String, Int>() }
    // Barang tambahan hasil scan server yang mungkin belum masuk cache lokal
    val extraScannedItems = remember { mutableStateMapOf<String, MasterItemEntity>() }
    var draftRestored by remember { mutableStateOf(false) }

    // Pulihkan draft otomatis dari DataStore
    LaunchedEffect(savedDraftJson) {
        if (!draftRestored && savedDraftJson.isNotBlank()) {
            try {
                val obj = JSONObject(savedDraftJson)
                val savedWh = obj.optString("warehouse")
                if (savedWh.isNotBlank() && savedWh in warehouseOptions) {
                    selectedWarehouse = savedWh
                }
                val savedNote = obj.optString("note")
                if (savedNote.isNotBlank()) sessionNote = savedNote
                val countsObj = obj.optJSONObject("counts")
                if (countsObj != null) {
                    val keys = countsObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        physicalCounts[k] = countsObj.optInt(k, 0)
                    }
                }
            } catch (_: Exception) {
            }
            draftRestored = true
        }
    }

    fun persistDraft() {
        if (physicalCounts.isEmpty()) {
            onSaveDraftJson("")
            return
        }
        val root = JSONObject().apply {
            put("warehouse", selectedWarehouse)
            put("note", sessionNote)
            put("counts", JSONObject().apply {
                physicalCounts.forEach { (k, v) -> put(k, v) }
            })
        }
        onSaveDraftJson(root.toString())
    }

    fun updateCount(code: String, newQty: Int) {
        physicalCounts[code] = newQty.coerceAtLeast(0)
        persistDraft()
    }

    val mergedCatalog = remember(items, extraScannedItems.size) {
        val byId = LinkedHashMap<String, MasterItemEntity>(items.size + extraScannedItems.size)
        items.forEach { byId[it.id] = it }
        extraScannedItems.forEach { (k, v) -> byId.putIfAbsent(k, v) }
        byId.values.toList()
    }

    val divisionOptions = remember(mergedCatalog) {
        listOf("Semua") + mergedCatalog.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val groupOptions = remember(mergedCatalog, divisionFilter) {
        listOf("Semua") + mergedCatalog
            .filter { divisionFilter == "Semua" || it.category == divisionFilter }
            .map { it.groupName }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val rackOptions = remember(mergedCatalog) {
        listOf("Semua") + mergedCatalog.map { it.rack }.filter { it.isNotBlank() && it != "-" }.distinct().sorted()
    }

    val filteredItems = remember(
        mergedCatalog, searchQuery, divisionFilter, groupFilter, rackFilter, countFilter, physicalCounts.toMap(), highlightedCode
    ) {
        val q = searchQuery.trim().lowercase()
        mergedCatalog.filter { item ->
            val matchesSearch = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.id.lowercase().contains(q) ||
                item.sku.lowercase().contains(q) ||
                item.rack.lowercase().contains(q)
            val matchesDiv = divisionFilter == "Semua" || item.category == divisionFilter
            val matchesGrp = groupFilter == "Semua" || item.groupName == groupFilter
            val matchesRack = rackFilter == "Semua" || item.rack == rackFilter
            val counted = physicalCounts[item.id]
            val matchesCount = when (countFilter) {
                OpnameCountFilter.ALL -> true
                OpnameCountFilter.UNCOUNTED -> counted == null
                OpnameCountFilter.COUNTED -> counted != null
                OpnameCountFilter.VARIANCE -> counted != null && counted != item.stock
            }
            matchesSearch && matchesDiv && matchesGrp && matchesRack && matchesCount
        }.sortedWith(
            compareByDescending<MasterItemEntity> { it.id == highlightedCode }
                .thenBy { it.rack }
                .thenBy { it.name.lowercase() }
        )
    }

    val countedTotal = physicalCounts.size
    val varianceList = remember(mergedCatalog, physicalCounts.toMap()) {
        mergedCatalog.mapNotNull { item ->
            val phys = physicalCounts[item.id] ?: return@mapNotNull null
            Triple(item, phys, phys - item.stock)
        }
    }
    val varianceCount = varianceList.count { it.third != 0 }

    fun handleBarcodeScanned(code: String, closeAfter: Boolean) {
        val clean = code.trim()
        if (clean.isEmpty()) return
        scope.launch {
            // 1. Cek lokal dulu agar respons instan, lalu validasi / fallback server scan
            val localMatch = mergedCatalog.firstOrNull {
                it.sku.equals(clean, ignoreCase = true) || it.id.equals(clean, ignoreCase = true)
            }
            if (localMatch != null) {
                val nextQty = (physicalCounts[localMatch.id] ?: 0) + 1
                updateCount(localMatch.id, nextQty)
                highlightedCode = localMatch.id
                lastScannedBanner = "${localMatch.name} (${localMatch.id}) • Fisik = $nextQty ${localMatch.unit}"
                onNotify("Scan: ${localMatch.name} → Fisik $nextQty", false)
                if (closeAfter) showScanner = false
                return@launch
            }
            when (val res = onScanLookup(clean)) {
                is ApiResult.Success -> {
                    val found = res.data
                    val entity = MasterItemEntity(
                        id = found.kodeBarang,
                        sku = found.barcode,
                        name = found.namaBarang,
                        category = "Umum",
                        unit = found.satuan,
                        rack = found.rak,
                        cost = 0L,
                        stock = found.stokSistem,
                        price = found.hargaJual
                    )
                    extraScannedItems[entity.id] = entity
                    val nextQty = (physicalCounts[entity.id] ?: 0) + 1
                    updateCount(entity.id, nextQty)
                    highlightedCode = entity.id
                    lastScannedBanner = "${entity.name} (${entity.id}) • Fisik = $nextQty ${entity.unit}"
                    onNotify("Scan server: ${entity.name} → Fisik $nextQty", false)
                    if (closeAfter) showScanner = false
                }
                else -> {
                    lastScannedBanner = "Kode $clean tidak ditemukan di katalog."
                    onNotify("Barang dengan barcode $clean tidak ditemukan.", true)
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sticky Summary & Action Header
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FluentDropdownChip(
                        selectedLabel = selectedWarehouse,
                        options = warehouseOptions,
                        onSelect = {
                            selectedWarehouse = it
                            persistDraft()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FluentPrimaryButton(
                        text = "Simpan ($countedTotal)",
                        leadingIcon = FluentIcons.Save,
                        enabled = countedTotal > 0 && !isSubmitting,
                        onClick = { showConfirmSheet = true },
                        modifier = Modifier.testTag("so_submit_batch_button")
                    )
                }

                // Ringkasan Progres Sesi
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OpnameStatPill(
                        label = "Dihitung",
                        value = "$countedTotal / ${mergedCatalog.size}",
                        tint = colors.accentBlue,
                        bg = colors.navPillActiveBg.copy(alpha = 0.6f),
                        modifier = Modifier.weight(1f)
                    )
                    OpnameStatPill(
                        label = "Selisih",
                        value = "$varianceCount item",
                        tint = if (varianceCount > 0) colors.amberText else colors.emeraldText,
                        bg = if (varianceCount > 0) colors.amberBg else colors.emeraldBg,
                        modifier = Modifier.weight(1f)
                    )
                    if (countedTotal > 0) {
                        FluentSecondaryButton(
                            text = "Reset",
                            onClick = {
                                physicalCounts.clear()
                                highlightedCode = null
                                onSaveDraftJson("")
                                onNotify("Draft stok opname dibersihkan.", false)
                            }
                        )
                    }
                }

                // Search + Scan/Foto Barcode CTA
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FluentSearchField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "Cari nama, kode, PLU, rak...",
                        modifier = Modifier.weight(1f)
                    )
                    FluentPrimaryButton(
                        text = "Scan",
                        leadingIcon = FluentIcons.BarcodeScanner,
                        onClick = { showScanner = true },
                        modifier = Modifier.testTag("so_scan_barcode_button")
                    )
                }

                // Filter Status Hitung + Toggle Filter Klasifikasi
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OpnameCountFilter.entries.forEach { tab ->
                        FluentPillButton(
                            text = tab.label,
                            selected = countFilter == tab,
                            onClick = { countFilter = tab }
                        )
                    }
                    val activeFilterCount = listOf(divisionFilter, groupFilter, rackFilter).count { it != "Semua" }
                    FluentPillButton(
                        text = if (activeFilterCount > 0) "Filter ($activeFilterCount)" else "Filter Rak/Divisi",
                        selected = showFilters || activeFilterCount > 0,
                        onClick = { showFilters = !showFilters }
                    )
                }

                if (showFilters) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            FluentDropdownChip(
                                selectedLabel = "Divisi: $divisionFilter",
                                options = divisionOptions,
                                onSelect = {
                                    divisionFilter = it
                                    groupFilter = "Semua"
                                },
                                modifier = Modifier.weight(1f)
                            )
                            FluentDropdownChip(
                                selectedLabel = "Kel: $groupFilter",
                                options = groupOptions,
                                onSelect = { groupFilter = it },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            FluentDropdownChip(
                                selectedLabel = "Rak: $rackFilter",
                                options = rackOptions,
                                onSelect = { rackFilter = it },
                                modifier = Modifier.weight(1f)
                            )
                            FluentSecondaryButton(
                                text = "Reset Filter",
                                onClick = {
                                    divisionFilter = "Semua"
                                    groupFilter = "Semua"
                                    rackFilter = "Semua"
                                    countFilter = OpnameCountFilter.ALL
                                    searchQuery = ""
                                }
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = colors.dividerColor)
        }

        // Daftar Produk Stok Opname
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!lastScannedBanner.isNullOrBlank()) {
                item(key = "scanned_banner") {
                    FluentInfoBar(
                        title = "Hasil Scan Terakhir",
                        message = lastScannedBanner.orEmpty(),
                        severity = InfoBarSeverity.SUCCESS,
                        onDismiss = { lastScannedBanner = null }
                    )
                }
            }

            if (filteredItems.isEmpty()) {
                item(key = "empty") {
                    FluentCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FluentIcon(
                                resId = FluentIcons.BarcodeScanner,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp)
                            )
                            Text("Tidak ada barang yang cocok", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Ubah filter atau tekan tombol Scan untuk memindai barcode barang.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredItems, key = { it.id }) { item ->
                    val countedQty = physicalCounts[item.id]
                    val isHighlighted = item.id == highlightedCode
                    StockOpnameItemCard(
                        item = item,
                        countedQty = countedQty,
                        isHighlighted = isHighlighted,
                        onCountChange = { updateCount(item.id, it) },
                        onMatchSystem = { updateCount(item.id, item.stock.coerceAtLeast(0)) }
                    )
                }
            }
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(
            initialContinuousMode = true,
            lastScannedSummary = lastScannedBanner,
            onBarcodeDetected = { code, closeAfter -> handleBarcodeScanned(code, closeAfter) },
            onDismiss = { showScanner = false }
        )
    }

    if (showConfirmSheet) {
        ModalBottomSheet(
            onDismissRequest = { showConfirmSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            dragHandle = { FluentSheetHandle() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Konfirmasi Simpan Stok Opname", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Gudang: $selectedWarehouse • $countedTotal barang dihitung ($varianceCount memiliki selisih).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FluentFormSection(title = "Catatan Sesi Opname") {
                    FluentFieldLabel("Keterangan / Nomor Sesi")
                    FluentTextBox(
                        value = sessionNote,
                        onValueChange = { sessionNote = it },
                        placeholder = "Stok Opname Mingguan Rak A"
                    )
                }

                FluentFormSection(title = "Ringkasan Selisih (${varianceList.size} barang)") {
                    varianceList.take(10).forEachIndexed { idx, (item, phys, diff) ->
                        if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(item.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Sistem ${item.stock} → Fisik $phys ${item.unit}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            val diffLabel = when {
                                diff > 0 -> "+$diff"
                                diff < 0 -> "$diff"
                                else -> "Sesuai"
                            }
                            StatusBadge(
                                text = diffLabel,
                                textColor = when {
                                    diff > 0 -> colors.emeraldText
                                    diff < 0 -> colors.roseText
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                backgroundColor = when {
                                    diff > 0 -> colors.emeraldBg
                                    diff < 0 -> colors.roseBg
                                    else -> colors.inputBackground
                                }
                            )
                        }
                    }
                    if (varianceList.size > 10) {
                        Text(
                            "+${varianceList.size - 10} barang lainnya akan ikut disimpan.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FluentSecondaryButton("Batal", onClick = { showConfirmSheet = false }, modifier = Modifier.weight(1f))
                    FluentPrimaryButton(
                        text = if (isSubmitting) "Menyimpan..." else "Posting ke Server",
                        leadingIcon = FluentIcons.CheckmarkCircleFilled,
                        enabled = !isSubmitting,
                        onClick = {
                            val whCode = selectedWarehouse.substringBefore(" - ").trim().ifBlank { "UTAMA" }
                            onSubmitBatch(whCode, sessionNote, physicalCounts.toMap()) {
                                physicalCounts.clear()
                                highlightedCode = null
                                lastScannedBanner = null
                                showConfirmSheet = false
                            }
                        },
                        modifier = Modifier.weight(1.3f).testTag("so_confirm_post_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun OpnameStatPill(
    label: String,
    value: String,
    tint: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(9.dp),
        color = bg
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = tint.copy(alpha = 0.85f))
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = tint, maxLines = 1)
        }
    }
}

@Composable
private fun StockOpnameItemCard(
    item: MasterItemEntity,
    countedQty: Int?,
    isHighlighted: Boolean,
    onCountChange: (Int) -> Unit,
    onMatchSystem: () -> Unit
) {
    val colors = FluentTheme.colors
    val displayQty = countedQty ?: item.stock.coerceAtLeast(0)
    val diff = if (countedQty != null) countedQty - item.stock else null
    var directInput by remember(item.id, countedQty) { mutableStateOf(countedQty?.toString() ?: "") }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (isHighlighted) colors.navPillActiveBg.copy(alpha = 0.35f) else colors.cardBackground,
        border = BorderStroke(
            width = if (isHighlighted) 1.5.dp else 1.dp,
            color = if (isHighlighted) FluentBlue else colors.cardBorder
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.id} • PLU ${item.sku.ifBlank { "-" }} • Rak ${item.rack}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                when {
                    diff == null -> StatusBadge(
                        text = "Belum Hitung",
                        textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        backgroundColor = colors.inputBackground
                    )
                    diff == 0 -> StatusBadge(
                        text = "Sesuai",
                        textColor = colors.emeraldText,
                        backgroundColor = colors.emeraldBg
                    )
                    diff > 0 -> StatusBadge(
                        text = "Selisih +$diff",
                        textColor = colors.emeraldText,
                        backgroundColor = colors.emeraldBg
                    )
                    else -> StatusBadge(
                        text = "Selisih $diff",
                        textColor = colors.roseText,
                        backgroundColor = colors.roseBg
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Stok Sistem", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "${item.stock} ${item.unit}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FluentStepper(
                        value = displayQty,
                        min = 0,
                        max = 999_999,
                        onValueChange = { onCountChange(it) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentTextBox(
                    value = directInput,
                    onValueChange = { raw ->
                        if (raw.all(Char::isDigit)) {
                            directInput = raw
                            raw.toIntOrNull()?.let { onCountChange(it) }
                        }
                    },
                    placeholder = "Input fisik (${item.unit})...",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                FluentSecondaryButton(
                    text = "Samakan",
                    onClick = onMatchSystem
                )
            }
        }
    }
}
