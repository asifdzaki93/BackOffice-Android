package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSearchField
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentTextBox
import com.example.ui.components.FullScreenEditorTopBar
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.LineNoteMicroSheet
import com.example.ui.components.StatusBadge
import com.example.ui.components.UnsavedChangesDialog
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentTheme
import kotlinx.coroutines.launch
import org.json.JSONObject

private enum class OpnameCountFilter(val shortLabel: String) {
    ALL("Semua"),
    UNCOUNTED("Belum"),
    MATCHED("Cocok"),
    VARIANCE("Selisih")
}

/**
 * Halaman penuh Stok Opname Berjalan (Fluent 2 padat, 3 kolom ringkas):
 * - Top bar eksplisit + penjaga keluar (UnsavedChangesDialog) dengan Simpan Draf / Buang Draf
 * - Strip progres sesi gudang + filter chip berhitung (Semua / Belum / Cocok / Selisih)
 * - Baris 3 kolom padat: Identitas+Stok Sistem | Badge Selisih + Catatan micro-sheet | Stepper statis + Tersimpan
 * - Footer sticky: Ringkasan selisih total + tombol Simpan Draf & Selesaikan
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
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val scope = rememberCoroutineScope()

    val warehouseOptions = remember {
        MasterLookupStore.current.warehouseCodeNameOptions()
    }

    var selectedWarehouse by remember(warehouseOptions) {
        mutableStateOf(warehouseOptions.firstOrNull().orEmpty().ifBlank { "Gudang Utama" })
    }
    var sessionNote by remember { mutableStateOf("Stok Opname Berjalan") }
    var searchQuery by remember { mutableStateOf("") }
    var divisionFilter by remember { mutableStateOf("Semua") }
    var groupFilter by remember { mutableStateOf("Semua") }
    var rackFilter by remember { mutableStateOf("Semua") }
    var countFilter by remember { mutableStateOf(OpnameCountFilter.ALL) }
    var showFilters by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var showConfirmSheet by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }
    var lastScannedBanner by remember { mutableStateOf<String?>(null) }
    var highlightedCode by remember { mutableStateOf<String?>(null) }
    var noteEditingItem by remember { mutableStateOf<MasterItemEntity?>(null) }

    val physicalCounts = remember { mutableStateMapOf<String, Int>() }
    val itemNotes = remember { mutableStateMapOf<String, String>() }
    val extraScannedItems = remember { mutableStateMapOf<String, MasterItemEntity>() }
    var draftRestored by remember { mutableStateOf(false) }

    LaunchedEffect(savedDraftJson) {
        if (!draftRestored && savedDraftJson.isNotBlank()) {
            try {
                val obj = JSONObject(savedDraftJson)
                val savedWh = obj.optString("warehouse")
                if (savedWh.isNotBlank() && (warehouseOptions.isEmpty() || savedWh in warehouseOptions)) {
                    selectedWarehouse = savedWh
                }
                val savedNote = obj.optString("note")
                if (savedNote.isNotBlank()) sessionNote = savedNote
                obj.optJSONObject("counts")?.let { countsObj ->
                    val keys = countsObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        physicalCounts[k] = countsObj.optInt(k, 0)
                    }
                }
                obj.optJSONObject("itemNotes")?.let { notesObj ->
                    val keys = notesObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = notesObj.optString(k, "").trim()
                        if (v.isNotEmpty()) itemNotes[k] = v
                    }
                }
            } catch (_: Exception) {
            }
            draftRestored = true
        }
    }

    fun persistDraft() {
        if (physicalCounts.isEmpty() && itemNotes.isEmpty()) {
            onSaveDraftJson("")
            return
        }
        val root = JSONObject().apply {
            put("warehouse", selectedWarehouse)
            put("note", sessionNote)
            put("counts", JSONObject().apply {
                physicalCounts.forEach { (k, v) -> put(k, v) }
            })
            put("itemNotes", JSONObject().apply {
                itemNotes.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
            })
        }
        onSaveDraftJson(root.toString())
    }

    fun updateCount(code: String, newQty: Int) {
        physicalCounts[code] = newQty.coerceAtLeast(0)
        persistDraft()
    }

    fun updateItemNote(code: String, note: String) {
        val clean = note.trim()
        if (clean.isBlank()) itemNotes.remove(code) else itemNotes[code] = clean
        persistDraft()
    }

    val hasUnsavedWork = physicalCounts.isNotEmpty() || itemNotes.isNotEmpty()

    val handleRequestExit = {
        if (hasUnsavedWork && !isSubmitting) {
            showExitDialog = true
        } else if (!isSubmitting) {
            onBack()
        }
    }

    BackHandler(enabled = !isSubmitting) {
        handleRequestExit()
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

    val countsMapSnapshot = physicalCounts.toMap()
    val totalCatalogCount = mergedCatalog.size
    val countedTotal = mergedCatalog.count { it.id in countsMapSnapshot }
    val uncountedTotal = (totalCatalogCount - countedTotal).coerceAtLeast(0)
    val matchedTotal = mergedCatalog.count { item ->
        val phys = countsMapSnapshot[item.id]
        phys != null && phys == item.stock
    }
    val varianceList = remember(mergedCatalog, countsMapSnapshot) {
        mergedCatalog.mapNotNull { item ->
            val phys = countsMapSnapshot[item.id] ?: return@mapNotNull null
            Triple(item, phys, phys - item.stock)
        }
    }
    val varianceCount = varianceList.count { it.third != 0 }
    val netVarianceUnits = varianceList.sumOf { it.third }
    val progressFraction = if (totalCatalogCount > 0) {
        (countedTotal.toFloat() / totalCatalogCount.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val progressPercent = (progressFraction * 100f).toInt()

    val filteredItems = remember(
        mergedCatalog, searchQuery, divisionFilter, groupFilter, rackFilter, countFilter, countsMapSnapshot, highlightedCode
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
            val counted = countsMapSnapshot[item.id]
            val matchesCount = when (countFilter) {
                OpnameCountFilter.ALL -> true
                OpnameCountFilter.UNCOUNTED -> counted == null
                OpnameCountFilter.MATCHED -> counted != null && counted == item.stock
                OpnameCountFilter.VARIANCE -> counted != null && counted != item.stock
            }
            matchesSearch && matchesDiv && matchesGrp && matchesRack && matchesCount
        }.sortedWith(
            compareByDescending<MasterItemEntity> { it.id == highlightedCode }
                .thenBy { it.rack }
                .thenBy { it.name.lowercase() }
        )
    }

    fun handleBarcodeScanned(code: String, closeAfter: Boolean) {
        val clean = code.trim()
        if (clean.isEmpty()) return
        scope.launch {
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

    if (showExitDialog) {
        UnsavedChangesDialog(
            title = "Keluar dari Stok Opname?",
            message = "Anda telah menghitung $countedTotal SKU di $selectedWarehouse. Simpan sebagai draf lokal agar dapat dilanjutkan nanti, atau buang draf sesi ini?",
            saveDraftLabel = "Simpan Draf & Keluar",
            discardLabel = "Buang Draf",
            continueLabel = "Lanjutkan Hitung",
            onSaveDraftAndExit = {
                showExitDialog = false
                persistDraft()
                onNotify("Draf stok opname ($countedTotal SKU) disimpan lokal.", false)
                onBack()
            },
            onDiscardAndExit = {
                showExitDialog = false
                physicalCounts.clear()
                itemNotes.clear()
                highlightedCode = null
                onSaveDraftJson("")
                onNotify("Draf stok opname dibuang.", false)
                onBack()
            },
            onDismiss = { showExitDialog = false }
        )
    }

    noteEditingItem?.let { target ->
        LineNoteMicroSheet(
            itemTitle = target.name,
            subtitle = "SKU ${target.sku.ifBlank { target.id }} • Sistem ${target.stock} ${target.unit}",
            initialNote = itemNotes[target.id].orEmpty(),
            placeholder = "Tulis catatan atau alasan selisih...",
            quickPresets = listOf("Kemasan rusak", "Salah rak", "Barang hilang", "Expired / ditarik", "Selisih bonus"),
            onSave = { saved ->
                updateItemNote(target.id, saved)
                noteEditingItem = null
            },
            onDismiss = { noteEditingItem = null }
        )
    }

    val activeFilterCount = listOf(divisionFilter, groupFilter, rackFilter).count { it != "Semua" }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("stock_opname_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Dedicated Full-Screen Top Bar
            FullScreenEditorTopBar(
                title = "Stock Opname Berjalan",
                onBack = handleRequestExit,
                actions = {
                    IconButton(
                        onClick = { showScanner = true },
                        modifier = Modifier.testTag("so_scan_barcode_button")
                    ) {
                        FluentIcon(
                            resId = FluentIcons.BarcodeScanner,
                            contentDescription = "Scan barcode",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(
                        onClick = { showFilters = !showFilters },
                        modifier = Modifier.testTag("so_toggle_filter_button")
                    ) {
                        FluentIcon(
                            resId = FluentIcons.Filter,
                            contentDescription = "Filter gudang & rak",
                            tint = if (showFilters || activeFilterCount > 0) alias.brandForeground1 else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            )

            // 2. Compact Session Progress Strip (matching mockup)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colors.inputBackground.copy(alpha = if (alias.isDark) 0.55f else 0.72f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedWarehouse.substringAfter(" - ", selectedWarehouse)} • $progressPercent% ($countedTotal/$totalCatalogCount SKU)",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            text = if (hasUnsavedWork) "Draf otomatis" else "Siap hitung",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasUnsavedWork) colors.emeraldText else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = FluentBlue,
                        trackColor = colors.dividerColor
                    )
                }
            }
            HorizontalDivider(color = colors.dividerColor)

            // 3. Filter Pills + Search Bar + Optional Warehouse/Rack Filter Drawer Section
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OpnameCountFilterPill(
                            label = "Semua ($totalCatalogCount)",
                            selected = countFilter == OpnameCountFilter.ALL,
                            selectedBg = FluentBlue,
                            selectedFg = Color.White,
                            unselectedBg = MaterialTheme.colorScheme.surface,
                            unselectedFg = MaterialTheme.colorScheme.onSurface,
                            borderColor = colors.cardBorder,
                            onClick = { countFilter = OpnameCountFilter.ALL }
                        )
                        OpnameCountFilterPill(
                            label = "Belum ($uncountedTotal)",
                            selected = countFilter == OpnameCountFilter.UNCOUNTED,
                            selectedBg = FluentBlue,
                            selectedFg = Color.White,
                            unselectedBg = MaterialTheme.colorScheme.surface,
                            unselectedFg = MaterialTheme.colorScheme.onSurfaceVariant,
                            borderColor = colors.cardBorder,
                            onClick = { countFilter = OpnameCountFilter.UNCOUNTED }
                        )
                        OpnameCountFilterPill(
                            label = "Cocok ($matchedTotal)",
                            selected = countFilter == OpnameCountFilter.MATCHED,
                            selectedBg = colors.emeraldText,
                            selectedFg = Color.White,
                            unselectedBg = colors.emeraldBg,
                            unselectedFg = colors.emeraldText,
                            borderColor = colors.emeraldText.copy(alpha = 0.25f),
                            onClick = { countFilter = OpnameCountFilter.MATCHED }
                        )
                        OpnameCountFilterPill(
                            label = "Selisih ($varianceCount)",
                            selected = countFilter == OpnameCountFilter.VARIANCE,
                            selectedBg = colors.roseText,
                            selectedFg = Color.White,
                            unselectedBg = colors.roseBg,
                            unselectedFg = colors.roseText,
                            borderColor = colors.roseText.copy(alpha = 0.25f),
                            onClick = { countFilter = OpnameCountFilter.VARIANCE }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FluentSearchField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "Cari SKU, nama barang, atau rak...",
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            onClick = { showScanner = true },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                FluentIcon(
                                    resId = FluentIcons.BarcodeScanner,
                                    contentDescription = "Pindai barcode",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    if (showFilters) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (warehouseOptions.isNotEmpty()) {
                                FluentDropdownChip(
                                    selectedLabel = "Gudang: $selectedWarehouse",
                                    options = warehouseOptions,
                                    onSelect = {
                                        selectedWarehouse = it
                                        persistDraft()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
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

            // 4. Dense 3-Column Item List
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                if (!lastScannedBanner.isNullOrBlank()) {
                    item(key = "scanned_banner") {
                        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                            FluentInfoBar(
                                title = "Hasil Scan Terakhir",
                                message = lastScannedBanner.orEmpty(),
                                severity = InfoBarSeverity.SUCCESS,
                                onDismiss = { lastScannedBanner = null }
                            )
                        }
                    }
                }

                if (filteredItems.isEmpty()) {
                    item(key = "empty") {
                        Box(modifier = Modifier.padding(14.dp)) {
                            FluentCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FluentIcon(
                                        resId = FluentIcons.BarcodeScanner,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(30.dp)
                                    )
                                    Text("Tidak ada barang yang cocok", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Ubah filter atau tekan ikon Scan untuk memindai barcode barang.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(filteredItems, key = { it.id }) { item ->
                        val countedQty = physicalCounts[item.id]
                        val isHighlighted = item.id == highlightedCode
                        val note = itemNotes[item.id].orEmpty()
                        StockOpnameCompactRow(
                            item = item,
                            countedQty = countedQty,
                            note = note,
                            isHighlighted = isHighlighted,
                            onCountChange = { updateCount(item.id, it) },
                            onMatchSystem = { updateCount(item.id, item.stock.coerceAtLeast(0)) },
                            onOpenNote = { noteEditingItem = item }
                        )
                        HorizontalDivider(color = colors.dividerColor)
                    }
                }
            }

            // 5. Sticky Bottom Summary & Action Bar
            HorizontalDivider(color = colors.dividerColor)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        val sign = if (netVarianceUnits > 0) "+" else ""
                        Text(
                            text = "Selisih: $sign$netVarianceUnits unit",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = when {
                                netVarianceUnits < 0 -> colors.roseText
                                netVarianceUnits > 0 -> colors.emeraldText
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$varianceCount SKU berselisih",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FluentSecondaryButton(
                        text = "Simpan Draf",
                        enabled = !isSubmitting,
                        onClick = {
                            persistDraft()
                            onNotify(
                                if (countedTotal > 0) "Draf stok opname ($countedTotal SKU) disimpan lokal."
                                else "Belum ada item yang dihitung untuk disimpan.",
                                countedTotal == 0
                            )
                        },
                        modifier = Modifier.testTag("so_save_draft_button")
                    )
                    FluentPrimaryButton(
                        text = "Selesaikan",
                        enabled = countedTotal > 0 && !isSubmitting,
                        onClick = { showConfirmSheet = true },
                        modifier = Modifier.testTag("so_submit_batch_button")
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
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Konfirmasi Selesaikan Stok Opname", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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

                FluentFormSection(title = "Ringkasan Hitungan (${varianceList.size} barang)") {
                    varianceList.take(8).forEachIndexed { idx, (item, phys, diff) ->
                        if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(item.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    buildString {
                                        append("Sistem ${item.stock} → Fisik $phys ${item.unit}")
                                        itemNotes[item.id]?.takeIf { it.isNotBlank() }?.let { append(" • $it") }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val diffLabel = when {
                                diff > 0 -> "+$diff"
                                diff < 0 -> "$diff"
                                else -> "Cocok"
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
                    if (varianceList.size > 8) {
                        Text(
                            "+${varianceList.size - 8} barang lainnya akan ikut disimpan.",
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
                            val whCode = selectedWarehouse.substringBefore(" - ").trim()
                            val notesSuffix = itemNotes.entries
                                .filter { (k, v) -> k in physicalCounts && v.isNotBlank() }
                                .take(10)
                                .joinToString("; ") { (k, v) -> "$k: $v" }
                            val fullNote = listOf(
                                sessionNote.trim(),
                                notesSuffix.takeIf { it.isNotBlank() }?.let { "Catatan Item: $it" }.orEmpty()
                            ).filter { it.isNotBlank() }.joinToString(" • ")
                            onSubmitBatch(whCode, fullNote, physicalCounts.toMap()) {
                                physicalCounts.clear()
                                itemNotes.clear()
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
private fun OpnameCountFilterPill(
    label: String,
    selected: Boolean,
    selectedBg: Color,
    selectedFg: Color,
    unselectedBg: Color,
    unselectedFg: Color,
    borderColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (selected) selectedBg else unselectedBg,
            border = if (selected) null else BorderStroke(1.dp, borderColor),
            modifier = Modifier.heightIn(min = 34.dp)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) selectedFg else unselectedFg,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun StockOpnameCompactRow(
    item: MasterItemEntity,
    countedQty: Int?,
    note: String,
    isHighlighted: Boolean,
    onCountChange: (Int) -> Unit,
    onMatchSystem: () -> Unit,
    onOpenNote: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val diff = if (countedQty != null) countedQty - item.stock else null
    val displayedQty = countedQty ?: 0
    var textValue by remember(item.id, countedQty) {
        mutableStateOf(countedQty?.toString() ?: "0")
    }

    val rowBg = if (isHighlighted) {
        colors.navPillActiveBg.copy(alpha = 0.32f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag("so_item_row_${item.id}"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Column 1: Product Identity + System Stock
            Column(
                modifier = Modifier.weight(1.15f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "SKU: ${item.sku.ifBlank { item.id }} • Rak ${item.rack.ifBlank { "-" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Sistem: ${item.stock} ${item.unit}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            // Column 2: Variance Status Pill + Compact Catatan Trigger
            Column(
                modifier = Modifier.widthIn(min = 84.dp, max = 112.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val (badgeLabel, badgeFg, badgeBg) = when {
                    diff == null -> Triple(
                        "Belum Dihitung",
                        MaterialTheme.colorScheme.onSurfaceVariant,
                        colors.inputBackground
                    )
                    diff == 0 -> Triple(
                        "Cocok ($countedQty)",
                        colors.emeraldText,
                        colors.emeraldBg
                    )
                    diff > 0 -> Triple(
                        "Selisih +$diff ${item.unit}",
                        colors.amberText,
                        colors.amberBg
                    )
                    else -> Triple(
                        "Selisih $diff ${item.unit}",
                        colors.roseText,
                        colors.roseBg
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = badgeBg,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "Samakan dengan stok sistem"
                        ) { onMatchSystem() }
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = badgeFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    onClick = onOpenNote,
                    shape = RoundedCornerShape(7.dp),
                    color = if (note.isNotBlank()) alias.brandBackground2.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (note.isNotBlank()) alias.brandForeground1.copy(alpha = 0.5f) else colors.cardBorder
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("so_note_btn_${item.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        FluentIcon(
                            resId = FluentIcons.Edit,
                            contentDescription = "Catatan ${item.name}",
                            tint = if (note.isNotBlank()) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (note.isNotBlank()) "Catatan*" else "Catatan",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (note.isNotBlank()) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            // Column 3: Static Compact Stepper + Saved Indicator
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) {
                                val base = countedQty ?: item.stock.coerceAtLeast(0)
                                onCountChange((base - 1).coerceAtLeast(0))
                            }
                            .testTag("so_dec_btn_${item.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                FluentIcon(
                                    resId = FluentIcons.SubtractSmall,
                                    contentDescription = "Kurangi ${item.name}",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (countedQty != null) FluentBlue.copy(alpha = 0.55f) else colors.cardBorder),
                        modifier = Modifier
                            .width(46.dp)
                            .height(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 3.dp)) {
                            BasicTextField(
                                value = textValue,
                                onValueChange = { raw ->
                                    if (raw.length <= 6 && raw.all(Char::isDigit)) {
                                        textValue = raw
                                        raw.toIntOrNull()?.let { onCountChange(it) }
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                ),
                                cursorBrush = SolidColor(FluentBlue),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("so_qty_input_${item.id}")
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) {
                                val base = countedQty ?: 0
                                onCountChange((base + 1).coerceAtMost(999_999))
                            }
                            .testTag("so_inc_btn_${item.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                FluentIcon(
                                    resId = FluentIcons.Add,
                                    contentDescription = "Tambah ${item.name}",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = item.unit.take(4),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Text(
                    text = if (countedQty != null) "✓ Tersimpan" else "Belum diisi",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (countedQty != null) colors.emeraldText else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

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
}
