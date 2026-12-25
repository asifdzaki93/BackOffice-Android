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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.data.MasterItemSearchMatcher
import com.example.data.StockOpnameMode
import com.example.data.findByBarcodeOrCode
import com.example.data.api.ApiResult
import com.example.data.api.MasterLookupRegistry
import com.example.data.api.MasterLookupStore
import com.example.data.api.OpnameScanMode
import com.example.data.api.ScannedProductResult
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSearchField
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FullScreenEditorTopBar
import com.example.ui.components.LineNoteMicroSheet
import com.example.ui.components.OpnameScannerDialog
import com.example.ui.components.OpnameScannerLastItem
import com.example.ui.components.UnsavedChangesDialog
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentTheme
import kotlinx.coroutines.launch
import org.json.JSONObject

private enum class OpnameCountFilter {
    ALL,
    UNCOUNTED,
    COUNTED,
    MATCHED,
    VARIANCE
}

private data class LastScanAction(
    val itemId: String,
    val itemName: String,
    val unit: String,
    val previousQty: Int?,
    val newQty: Int
)

/**
 * Halaman penuh Stok Opname (Fluent 2 clean, compact & simple):
 * - 2 mode scan yang terpisah tegas:
 *   1. Tombol Scan atas -> OpnameScannerDialog (hitung langsung di bawah kamera: +1 Beruntun / Input Qty)
 *   2. Tombol Scan sebelah kolom cari -> Scan Cari 1x (hanya mengisi pencarian tanpa mengubah hitungan)
 * - Dropdown Gudang rapi & murni dari database (tanpa hardcode "Gudang Utama")
 * - Filter Rak / Divisi / Kelompok berada di Filter Sheet dan disembunyikan jika kosong di database
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockOpnameScreen(
    items: List<MasterItemEntity>,
    savedDraftJson: String,
    isSubmitting: Boolean,
    opnameMode: StockOpnameMode = StockOpnameMode.OPEN,
    initialRackFilter: String? = null,
    onClearInitialRack: () -> Unit = {},
    warehouseStockMap: Map<String, Int> = emptyMap(),
    isWarehouseStockLoading: Boolean = false,
    onLoadWarehouseStock: (String) -> Unit = {},
    lookupsOverride: MasterLookupRegistry? = null,
    onSaveDraftJson: (String) -> Unit,
    onScanLookup: suspend (String) -> ApiResult<ScannedProductResult>,
    onSubmitBatch: (kodeGudang: String, keterangan: String, counts: Map<String, Int>, onSuccess: () -> Unit) -> Unit,
    onNotify: (String, Boolean) -> Unit,
    onBack: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val scope = rememberCoroutineScope()
    val isBlindMode = opnameMode == StockOpnameMode.BLIND
    val lookups = lookupsOverride ?: MasterLookupStore.current

    val mergedCatalogBase = remember(items) { items }
    val dbOptions = remember(mergedCatalogBase, lookups) {
        buildOpnameFilterOptions(mergedCatalogBase, lookups)
    }
    val warehouseOptions = dbOptions.warehouses

    var selectedWarehouse by remember(warehouseOptions) {
        mutableStateOf(warehouseOptions.firstOrNull().orEmpty())
    }
    var sessionNote by remember { mutableStateOf("Stok Opname Berjalan") }
    var searchQuery by remember { mutableStateOf("") }
    var divisionFilter by remember { mutableStateOf("Semua") }
    var groupFilter by remember { mutableStateOf("Semua") }
    var rackFilter by remember { mutableStateOf("Semua") }
    var countFilter by remember { mutableStateOf(OpnameCountFilter.ALL) }
    var scanMode by remember { mutableStateOf(OpnameScanMode.QUICK_PLUS_ONE) }

    var showFilterSheet by remember { mutableStateOf(false) }
    var showOpnameScanner by remember { mutableStateOf(false) }
    var showSearchScanner by remember { mutableStateOf(false) }
    var showConfirmSheet by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }

    var lastScanAction by remember { mutableStateOf<LastScanAction?>(null) }
    var scannerLastItem by remember { mutableStateOf<OpnameScannerLastItem?>(null) }
    var scannerQtyItem by remember { mutableStateOf<MasterItemEntity?>(null) }
    var scannerFeedback by remember { mutableStateOf<String?>(null) }
    var scannerFeedbackIsError by remember { mutableStateOf(false) }
    var scanErrorBanner by remember { mutableStateOf<String?>(null) }

    var highlightedCode by remember { mutableStateOf<String?>(null) }
    var noteEditingItem by remember { mutableStateOf<MasterItemEntity?>(null) }
    var qtySheetItem by remember { mutableStateOf<MasterItemEntity?>(null) }

    val physicalCounts = remember { mutableStateMapOf<String, Int>() }
    val itemNotes = remember { mutableStateMapOf<String, String>() }
    val extraScannedItems = remember { mutableStateMapOf<String, MasterItemEntity>() }
    // Normalized scanned/server barcode -> item.id (covers server barcode2/sBarcode when item already exists locally)
    val scannedCodeAliases = remember { mutableStateMapOf<String, String>() }
    var isSearchingServer by remember { mutableStateOf(false) }
    var draftRestored by remember { mutableStateOf(false) }

    fun systemStockOf(item: MasterItemEntity): Int {
        return warehouseStockMap[item.id.uppercase()] ?: item.stock
    }

    // Load authoritative stock per selected warehouse code when known from DB
    LaunchedEffect(selectedWarehouse) {
        val code = selectedWarehouse.substringBefore(" - ").trim()
        if (code.isNotBlank()) {
            onLoadWarehouseStock(code)
        }
    }

    LaunchedEffect(isBlindMode) {
        if (isBlindMode && (countFilter == OpnameCountFilter.MATCHED || countFilter == OpnameCountFilter.VARIANCE)) {
            countFilter = OpnameCountFilter.ALL
        }
    }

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
                val savedRack = obj.optString("rackFilter")
                if (savedRack.isNotBlank()) rackFilter = savedRack
                val savedDiv = obj.optString("divisionFilter")
                if (savedDiv.isNotBlank()) divisionFilter = savedDiv
                val savedGrp = obj.optString("groupFilter")
                if (savedGrp.isNotBlank()) groupFilter = savedGrp
                val savedScanMode = obj.optString("scanMode")
                if (savedScanMode.isNotBlank()) {
                    OpnameScanMode.entries.firstOrNull { it.name == savedScanMode }?.let {
                        scanMode = it
                    }
                }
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
        val hasScope = rackFilter != "Semua" || divisionFilter != "Semua" || groupFilter != "Semua"
        if (physicalCounts.isEmpty() && itemNotes.isEmpty() && !hasScope) {
            onSaveDraftJson("")
            return
        }
        val root = JSONObject().apply {
            if (selectedWarehouse.isNotBlank()) put("warehouse", selectedWarehouse)
            put("note", sessionNote)
            put("rackFilter", rackFilter)
            put("divisionFilter", divisionFilter)
            put("groupFilter", groupFilter)
            put("scanMode", scanMode.name)
            put("counts", JSONObject().apply {
                physicalCounts.forEach { (k, v) -> put(k, v) }
            })
            put("itemNotes", JSONObject().apply {
                itemNotes.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
            })
        }
        onSaveDraftJson(root.toString())
    }

    LaunchedEffect(initialRackFilter) {
        val incoming = initialRackFilter?.trim().orEmpty()
        if (incoming.isNotEmpty()) {
            rackFilter = incoming
            persistDraft()
            onClearInitialRack()
        }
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

    val scopedItems = remember(mergedCatalog, divisionFilter, groupFilter, rackFilter) {
        mergedCatalog.filter { item ->
            (divisionFilter == "Semua" || item.category.equals(divisionFilter, ignoreCase = true)) &&
                (groupFilter == "Semua" || item.groupName.equals(groupFilter, ignoreCase = true)) &&
                (rackFilter == "Semua" || item.rack.equals(rackFilter, ignoreCase = true))
        }
    }

    val scopeSummaryLabel = remember(rackFilter, divisionFilter, groupFilter) {
        listOfNotNull(
            rackFilter.takeIf { it != "Semua" }?.let { "Rak $it" },
            divisionFilter.takeIf { it != "Semua" },
            groupFilter.takeIf { it != "Semua" }
        ).joinToString(" / ").ifBlank { null }
    }

    val countsMapSnapshot = physicalCounts.toMap()
    val totalScopedCount = scopedItems.size
    val countedScopedTotal = scopedItems.count { it.id in countsMapSnapshot }
    val uncountedScopedTotal = (totalScopedCount - countedScopedTotal).coerceAtLeast(0)
    val countedAllTotal = countsMapSnapshot.size

    val matchedScopedTotal = scopedItems.count { item ->
        val phys = countsMapSnapshot[item.id]
        phys != null && phys == systemStockOf(item)
    }
    val varianceScopedTotal = scopedItems.count { item ->
        val phys = countsMapSnapshot[item.id]
        phys != null && phys != systemStockOf(item)
    }

    val reconciliationRows = remember(mergedCatalog, countsMapSnapshot, warehouseStockMap) {
        mergedCatalog.mapNotNull { item ->
            val phys = countsMapSnapshot[item.id] ?: return@mapNotNull null
            Triple(item, systemStockOf(item), phys)
        }
    }
    val totalVarianceCount = reconciliationRows.count { it.third != it.second }
    val netVarianceUnits = reconciliationRows.sumOf { it.third - it.second }

    val progressFraction = if (totalScopedCount > 0) {
        (countedScopedTotal.toFloat() / totalScopedCount.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val progressPercent = (progressFraction * 100f).toInt()

    val aliasSnapshot = scannedCodeAliases.toMap()
    val aliasesByItemId = remember(aliasSnapshot) {
        if (aliasSnapshot.isEmpty()) {
            emptyMap()
        } else {
            val grouped = HashMap<String, MutableSet<String>>()
            aliasSnapshot.forEach { (normCode, itemId) ->
                grouped.getOrPut(itemId) { LinkedHashSet() }.add(normCode)
            }
            grouped
        }
    }

    val filteredItems = remember(
        scopedItems, searchQuery, countFilter, countsMapSnapshot, highlightedCode,
        warehouseStockMap, isBlindMode, aliasesByItemId
    ) {
        val compiledQuery = MasterItemSearchMatcher.compile(searchQuery)
        scopedItems.filter { item ->
            val matchesSearch = compiledQuery.isEmpty ||
                compiledQuery.matches(item, aliasesByItemId[item.id].orEmpty())
            val counted = countsMapSnapshot[item.id]
            val sys = systemStockOf(item)
            val matchesCount = when (countFilter) {
                OpnameCountFilter.ALL -> true
                OpnameCountFilter.UNCOUNTED -> counted == null
                OpnameCountFilter.COUNTED -> counted != null
                OpnameCountFilter.MATCHED -> !isBlindMode && counted != null && counted == sys
                OpnameCountFilter.VARIANCE -> !isBlindMode && counted != null && counted != sys
            }
            matchesSearch && matchesCount
        }.sortedWith(
            compareByDescending<MasterItemEntity> { it.id == highlightedCode }
                .thenBy { it.rack }
                .thenBy { it.name.lowercase() }
        )
    }

    fun recordServerAliases(itemId: String, vararg rawCodes: String) {
        rawCodes.forEach { code ->
            val norm = MasterItemSearchMatcher.normalizeBarcodeKey(code)
            if (norm.isNotEmpty()) {
                scannedCodeAliases[norm] = itemId
            }
        }
    }

    fun ensureItemVisibleForSearch(matched: MasterItemEntity): Boolean {
        var adjusted = false
        val counted = physicalCounts[matched.id]
        val sys = systemStockOf(matched)
        val hiddenByCount = when (countFilter) {
            OpnameCountFilter.ALL -> false
            OpnameCountFilter.UNCOUNTED -> counted != null
            OpnameCountFilter.COUNTED -> counted == null
            OpnameCountFilter.MATCHED -> isBlindMode || counted == null || counted != sys
            OpnameCountFilter.VARIANCE -> isBlindMode || counted == null || counted == sys
        }
        if (hiddenByCount) {
            countFilter = OpnameCountFilter.ALL
            adjusted = true
        }
        var scopeChanged = false
        if (divisionFilter != "Semua" && !matched.category.equals(divisionFilter, ignoreCase = true)) {
            divisionFilter = "Semua"
            scopeChanged = true
        }
        if (groupFilter != "Semua" && !matched.groupName.equals(groupFilter, ignoreCase = true)) {
            groupFilter = "Semua"
            scopeChanged = true
        }
        if (rackFilter != "Semua" && !matched.rack.equals(rackFilter, ignoreCase = true)) {
            rackFilter = "Semua"
            scopeChanged = true
        }
        if (scopeChanged) {
            persistDraft()
            adjusted = true
        }
        return adjusted
    }

    // Helper shared by Opname Scanner (direct counting) and Search Scanner (lookup only)
    suspend fun resolveItemByBarcode(clean: String): MasterItemEntity? {
        mergedCatalog.findByBarcodeOrCode(clean, aliasesByItemId)?.let { return it }

        return when (val res = onScanLookup(clean)) {
            is ApiResult.Success -> {
                val found = res.data
                val entity = MasterItemEntity(
                    id = found.kodeBarang,
                    sku = found.barcode,
                    factoryBarcode = found.barcode2,
                    name = found.namaBarang,
                    alias = found.alias,
                    category = "",
                    unit = found.satuan,
                    rack = found.rak,
                    cost = 0L,
                    stock = found.stokSistem,
                    price = found.hargaJual
                )
                extraScannedItems.putIfAbsent(entity.id, entity)
                recordServerAliases(entity.id, clean, found.barcode, found.barcode2)
                mergedCatalog.firstOrNull { it.id == entity.id } ?: entity
            }
            else -> null
        }
    }

    // Mode 1: Top-bar Scan Stok Opname (direct counting right below camera)
    fun handleOpnameScan(code: String) {
        val clean = code.trim()
        if (clean.isEmpty()) return
        scope.launch {
            val item = resolveItemByBarcode(clean)
            if (item == null) {
                scannerFeedback = "Kode $clean tidak ditemukan di katalog."
                scannerFeedbackIsError = true
                scanErrorBanner = "Kode $clean tidak ditemukan di katalog."
                return@launch
            }
            highlightedCode = item.id
            scanErrorBanner = null
            if (scanMode == OpnameScanMode.QTY_INPUT) {
                scannerQtyItem = item
                scannerFeedback = null
                scannerFeedbackIsError = false
            } else {
                val prevQty = physicalCounts[item.id]
                val nextQty = (prevQty ?: 0) + 1
                updateCount(item.id, nextQty)
                val sysStock = systemStockOf(item)
                lastScanAction = LastScanAction(
                    itemId = item.id,
                    itemName = item.name,
                    unit = item.unit,
                    previousQty = prevQty,
                    newQty = nextQty
                )
                scannerLastItem = OpnameScannerLastItem(
                    item = item,
                    systemStock = sysStock,
                    previousQty = prevQty,
                    newQty = nextQty
                )
                scannerFeedback = null
                scannerFeedbackIsError = false
            }
        }
    }

    // Mode 2: Search-bar Scan (lookup & filter ONLY — NEVER touches physicalCounts!)
    fun handleSearchOnlyScan(code: String) {
        val clean = code.trim()
        if (clean.isEmpty()) return
        showSearchScanner = false
        scope.launch {
            val matched = mergedCatalog.findByBarcodeOrCode(clean, aliasesByItemId)
                ?: resolveItemByBarcode(clean)
            if (matched != null) {
                val filterAdjusted = ensureItemVisibleForSearch(matched)
                searchQuery = clean
                highlightedCode = matched.id
                scanErrorBanner = null
                val suffix = if (filterAdjusted) " (filter disesuaikan)" else ""
                onNotify("Menampilkan hasil cari: ${matched.name}$suffix", false)
            } else {
                searchQuery = clean
                scanErrorBanner = null
                onNotify("Kode $clean tidak ditemukan di daftar.", true)
            }
        }
    }

    if (showExitDialog) {
        val whDesc = selectedWarehouse.ifBlank { "sesi ini" }
        UnsavedChangesDialog(
            title = "Keluar dari Stok Opname?",
            message = "Anda telah menghitung $countedAllTotal barang di $whDesc. Simpan sebagai draf lokal untuk dilanjutkan nanti, atau buang sesi ini?",
            saveDraftLabel = "Simpan Draf & Keluar",
            discardLabel = "Buang Draf",
            continueLabel = "Lanjutkan Hitung",
            onSaveDraftAndExit = {
                showExitDialog = false
                persistDraft()
                onNotify("Draf stok opname ($countedAllTotal barang) disimpan lokal.", false)
                onBack()
            },
            onDiscardAndExit = {
                showExitDialog = false
                physicalCounts.clear()
                itemNotes.clear()
                highlightedCode = null
                lastScanAction = null
                scannerLastItem = null
                scannerQtyItem = null
                onSaveDraftJson("")
                onNotify("Draf stok opname dibuang.", false)
                onBack()
            },
            onDismiss = { showExitDialog = false }
        )
    }

    noteEditingItem?.let { target ->
        val subtitle = buildString {
            append(target.sku.ifBlank { target.id })
            if (!isBlindMode) append(" • Sistem ${systemStockOf(target)} ${target.unit}")
            else append(" • ${target.unit}")
        }
        LineNoteMicroSheet(
            itemTitle = target.name,
            subtitle = subtitle,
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

    qtySheetItem?.let { target ->
        OpnameQtyInputSheet(
            item = target,
            systemStock = systemStockOf(target),
            initialQty = physicalCounts[target.id] ?: 0,
            initialNote = itemNotes[target.id].orEmpty(),
            isBlindMode = isBlindMode,
            onSave = { qty, note ->
                val prevQty = physicalCounts[target.id]
                updateCount(target.id, qty)
                updateItemNote(target.id, note)
                highlightedCode = target.id
                lastScanAction = LastScanAction(
                    itemId = target.id,
                    itemName = target.name,
                    unit = target.unit,
                    previousQty = prevQty,
                    newQty = qty
                )
                qtySheetItem = null
            },
            onDismiss = { qtySheetItem = null }
        )
    }

    val activeFilterCount = listOf(divisionFilter, groupFilter, rackFilter).count { it != "Semua" }
    val warehouseShortName = selectedWarehouse.substringAfter(" - ", selectedWarehouse)
    val effectiveWarehouseLabel = selectedWarehouse.ifBlank {
        lookups.defaultWarehouseLabel().ifBlank { "" }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("stock_opname_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Top Bar: Scan Stok Opname (direct count) + Filter Sheet button with badge dot
            FullScreenEditorTopBar(
                title = "Stok Opname",
                onBack = handleRequestExit,
                actions = {
                    IconButton(
                        onClick = {
                            scannerFeedback = null
                            scannerFeedbackIsError = false
                            showOpnameScanner = true
                        },
                        modifier = Modifier.testTag("so_scan_barcode_button")
                    ) {
                        FluentIcon(
                            resId = FluentIcons.BarcodeScanner,
                            contentDescription = "Scan stok opname langsung",
                            tint = alias.brandForeground1,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Box(contentAlignment = Alignment.Center) {
                        IconButton(
                            onClick = { showFilterSheet = true },
                            modifier = Modifier.testTag("so_toggle_filter_button")
                        ) {
                            FluentIcon(
                                resId = FluentIcons.Filter,
                                contentDescription = "Filter cakupan",
                                tint = if (activeFilterCount > 0) alias.brandForeground1 else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        if (activeFilterCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-9).dp, y = 9.dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(FluentBlue)
                            )
                        }
                    }
                }
            )

            // 2. Compact Progress + Database Warehouse Selector + Mode Badge
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colors.inputBackground.copy(alpha = if (alias.isDark) 0.55f else 0.72f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (warehouseOptions.isNotEmpty()) {
                            FluentDropdownChip(
                                selectedLabel = warehouseShortName.ifBlank { selectedWarehouse },
                                options = warehouseOptions,
                                onSelect = {
                                    selectedWarehouse = it
                                    persistDraft()
                                },
                                pickerTitle = "Pilih Gudang",
                                wrapContent = true,
                                modifier = Modifier.testTag("so_scope_warehouse")
                            )
                        }

                        Text(
                            text = buildString {
                                if (warehouseOptions.isEmpty()) {
                                    append(scopeSummaryLabel ?: "Semua Barang")
                                    append(" • ")
                                } else if (scopeSummaryLabel != null) {
                                    append(scopeSummaryLabel)
                                    append(" • ")
                                }
                                append("$progressPercent% ($countedScopedTotal/$totalScopedCount)")
                                if (isWarehouseStockLoading) append(" …")
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("so_progress_label")
                        )

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isBlindMode) colors.amberBg else colors.cardBackground,
                            border = BorderStroke(
                                1.dp,
                                if (isBlindMode) colors.amberText.copy(alpha = 0.3f) else colors.cardBorder
                            ),
                            modifier = Modifier.testTag("so_mode_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FluentIcon(
                                    resId = if (isBlindMode) FluentIcons.EyeOff else FluentIcons.Eye,
                                    contentDescription = null,
                                    tint = if (isBlindMode) colors.amberText else alias.brandForeground1,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = opnameMode.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isBlindMode) colors.amberText else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.5.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = FluentBlue,
                        trackColor = colors.dividerColor
                    )

                    if (activeFilterCount > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (rackFilter != "Semua") {
                                ActiveScopeChip("Rak: $rackFilter") {
                                    rackFilter = "Semua"
                                    persistDraft()
                                }
                            }
                            if (divisionFilter != "Semua") {
                                ActiveScopeChip(divisionFilter) {
                                    divisionFilter = "Semua"
                                    groupFilter = "Semua"
                                    persistDraft()
                                }
                            }
                            if (groupFilter != "Semua") {
                                ActiveScopeChip(groupFilter) {
                                    groupFilter = "Semua"
                                    persistDraft()
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = colors.dividerColor)

            // 3. Clean Search + Search-Only Scan + Status Pills inside LazyColumn
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .testTag("so_lazy_list"),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                item(key = "opname_controls_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Search bar + dedicated 1x Search Scan button (no +1/Qty toggle clutter!)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FluentSearchField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = "Cari nama, kode, atau barcode...",
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("so_search_input")
                            )
                            Surface(
                                onClick = { showSearchScanner = true },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, colors.cardBorder),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(44.dp)
                                    .testTag("so_search_scan_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    FluentIcon(
                                        resId = FluentIcons.BarcodeScanner,
                                        contentDescription = "Scan barcode untuk cari barang",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        // Status Filter Pills
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OpnameCountFilterPill(
                                label = "Semua ($totalScopedCount)",
                                selected = countFilter == OpnameCountFilter.ALL,
                                selectedBg = FluentBlue,
                                selectedFg = Color.White,
                                unselectedBg = MaterialTheme.colorScheme.surface,
                                unselectedFg = MaterialTheme.colorScheme.onSurface,
                                borderColor = colors.cardBorder,
                                onClick = { countFilter = OpnameCountFilter.ALL }
                            )
                            OpnameCountFilterPill(
                                label = "Belum ($uncountedScopedTotal)",
                                selected = countFilter == OpnameCountFilter.UNCOUNTED,
                                selectedBg = FluentBlue,
                                selectedFg = Color.White,
                                unselectedBg = MaterialTheme.colorScheme.surface,
                                unselectedFg = MaterialTheme.colorScheme.onSurfaceVariant,
                                borderColor = colors.cardBorder,
                                onClick = { countFilter = OpnameCountFilter.UNCOUNTED }
                            )
                            if (isBlindMode) {
                                OpnameCountFilterPill(
                                    label = "Terhitung ($countedScopedTotal)",
                                    selected = countFilter == OpnameCountFilter.COUNTED,
                                    selectedBg = colors.emeraldText,
                                    selectedFg = Color.White,
                                    unselectedBg = colors.emeraldBg,
                                    unselectedFg = colors.emeraldText,
                                    borderColor = colors.emeraldText.copy(alpha = 0.25f),
                                    onClick = { countFilter = OpnameCountFilter.COUNTED }
                                )
                            } else {
                                OpnameCountFilterPill(
                                    label = "Cocok ($matchedScopedTotal)",
                                    selected = countFilter == OpnameCountFilter.MATCHED,
                                    selectedBg = colors.emeraldText,
                                    selectedFg = Color.White,
                                    unselectedBg = colors.emeraldBg,
                                    unselectedFg = colors.emeraldText,
                                    borderColor = colors.emeraldText.copy(alpha = 0.25f),
                                    onClick = { countFilter = OpnameCountFilter.MATCHED }
                                )
                                OpnameCountFilterPill(
                                    label = "Selisih ($varianceScopedTotal)",
                                    selected = countFilter == OpnameCountFilter.VARIANCE,
                                    selectedBg = colors.roseText,
                                    selectedFg = Color.White,
                                    unselectedBg = colors.roseBg,
                                    unselectedFg = colors.roseText,
                                    borderColor = colors.roseText.copy(alpha = 0.25f),
                                    onClick = { countFilter = OpnameCountFilter.VARIANCE }
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = colors.dividerColor)
                }

                if (lastScanAction != null || !scanErrorBanner.isNullOrBlank()) {
                    item(key = "last_scan_banner") {
                        LastScanCompactBanner(
                            action = lastScanAction,
                            errorMessage = scanErrorBanner,
                            onEdit = { action ->
                                mergedCatalog.firstOrNull { it.id == action.itemId }?.let {
                                    qtySheetItem = it
                                }
                            },
                            onUndo = { action ->
                                if (action.previousQty == null) {
                                    physicalCounts.remove(action.itemId)
                                    persistDraft()
                                } else {
                                    updateCount(action.itemId, action.previousQty)
                                }
                                lastScanAction = null
                            },
                            onDismiss = {
                                lastScanAction = null
                                scanErrorBanner = null
                            }
                        )
                        HorizontalDivider(color = colors.dividerColor)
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
                                        "Ubah kata pencarian atau filter cakupan untuk melihat barang lain.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    val trimmedQuery = searchQuery.trim()
                                    val canLookupOnServer = trimmedQuery.length >= 4 && trimmedQuery.none { it.isWhitespace() }
                                    if (canLookupOnServer) {
                                        FluentSecondaryButton(
                                            text = if (isSearchingServer) "Mencari..." else "Cari kode di server",
                                            enabled = !isSearchingServer,
                                            onClick = {
                                                scope.launch {
                                                    isSearchingServer = true
                                                    val found = resolveItemByBarcode(trimmedQuery)
                                                    isSearchingServer = false
                                                    if (found != null) {
                                                        val filterAdjusted = ensureItemVisibleForSearch(found)
                                                        highlightedCode = found.id
                                                        val suffix = if (filterAdjusted) " (filter disesuaikan)" else ""
                                                        onNotify("Menampilkan hasil cari: ${found.name}$suffix", false)
                                                    } else {
                                                        onNotify("Kode $trimmedQuery tidak ditemukan di server.", true)
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .padding(top = 6.dp)
                                                .testTag("so_empty_server_lookup_btn")
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(filteredItems, key = { it.id }) { item ->
                        val countedQty = physicalCounts[item.id]
                        val sysStock = systemStockOf(item)
                        StockOpnameCleanRow(
                            item = item,
                            systemStock = sysStock,
                            countedQty = countedQty,
                            note = itemNotes[item.id].orEmpty(),
                            isBlindMode = isBlindMode,
                            isHighlighted = item.id == highlightedCode,
                            onCountChange = { updateCount(item.id, it) },
                            onMatchSystem = { updateCount(item.id, sysStock.coerceAtLeast(0)) },
                            onOpenNote = { noteEditingItem = item }
                        )
                        HorizontalDivider(color = colors.dividerColor)
                    }
                }
            }

            // 4. Sticky Bottom Summary & Action Bar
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
                        if (isBlindMode) {
                            Text(
                                text = "$countedAllTotal barang dihitung",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Selisih dibuka saat selesai",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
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
                                text = "$totalVarianceCount barang berselisih",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    FluentSecondaryButton(
                        text = "Simpan Draf",
                        enabled = !isSubmitting,
                        onClick = {
                            persistDraft()
                            onNotify(
                                if (countedAllTotal > 0) "Draf stok opname ($countedAllTotal barang) disimpan lokal."
                                else "Belum ada barang yang dihitung untuk disimpan.",
                                countedAllTotal == 0
                            )
                        },
                        modifier = Modifier.testTag("so_save_draft_button")
                    )
                    FluentPrimaryButton(
                        text = "Selesaikan",
                        enabled = countedAllTotal > 0 && !isSubmitting,
                        onClick = { showConfirmSheet = true },
                        modifier = Modifier.testTag("so_submit_batch_button")
                    )
                }
            }
        }
    }

    // Filter Sheet (database-driven, hides empty filters)
    if (showFilterSheet) {
        OpnameFilterSheet(
            catalog = mergedCatalog,
            lookups = lookups,
            initialRack = rackFilter,
            initialDivision = divisionFilter,
            initialGroup = groupFilter,
            onApply = { rack, division, group ->
                rackFilter = rack
                divisionFilter = division
                groupFilter = group
                showFilterSheet = false
                persistDraft()
            },
            onDismiss = { showFilterSheet = false }
        )
    }

    // Mode 1: Dedicated Stock Opname Scanner with inline direct counting panel beneath camera
    if (showOpnameScanner) {
        OpnameScannerDialog(
            scanMode = scanMode,
            isBlindMode = isBlindMode,
            lastScanned = scannerLastItem,
            activeQtyItem = scannerQtyItem,
            activeQtySystemStock = scannerQtyItem?.let { systemStockOf(it) } ?: 0,
            activeQtyInitialCount = scannerQtyItem?.let { physicalCounts[it.id] ?: 0 } ?: 0,
            activeQtyInitialNote = scannerQtyItem?.let { itemNotes[it.id].orEmpty() }.orEmpty(),
            feedbackMessage = scannerFeedback,
            feedbackIsError = scannerFeedbackIsError,
            onChangeScanMode = { nextMode ->
                scanMode = nextMode
                persistDraft()
                if (nextMode == OpnameScanMode.QUICK_PLUS_ONE) {
                    scannerQtyItem = null
                }
            },
            onBarcodeDetected = { code -> handleOpnameScan(code) },
            onAdjustLastItem = { itemId, newQty ->
                updateCount(itemId, newQty)
                scannerLastItem = scannerLastItem?.let { cur ->
                    if (cur.item.id == itemId) cur.copy(newQty = newQty) else cur
                }
                lastScanAction = lastScanAction?.let { cur ->
                    if (cur.itemId == itemId) cur.copy(newQty = newQty) else cur
                }
            },
            onUndoLastItem = {
                val cur = scannerLastItem ?: return@OpnameScannerDialog
                if (cur.previousQty == null) {
                    physicalCounts.remove(cur.item.id)
                    persistDraft()
                } else {
                    updateCount(cur.item.id, cur.previousQty)
                }
                scannerLastItem = null
                lastScanAction = null
                scannerFeedback = "Hitungan +1 untuk ${cur.item.name} dibatalkan."
                scannerFeedbackIsError = false
            },
            onOpenLastInQtyForm = {
                val cur = scannerLastItem ?: return@OpnameScannerDialog
                scanMode = OpnameScanMode.QTY_INPUT
                scannerQtyItem = cur.item
                scannerFeedback = null
                persistDraft()
            },
            onSaveQtyItem = { itemId, qty, note ->
                val target = scannerQtyItem ?: return@OpnameScannerDialog
                val prevQty = physicalCounts[itemId]
                updateCount(itemId, qty)
                updateItemNote(itemId, note)
                highlightedCode = itemId
                val sysStock = systemStockOf(target)
                scannerLastItem = OpnameScannerLastItem(
                    item = target,
                    systemStock = sysStock,
                    previousQty = prevQty,
                    newQty = qty
                )
                lastScanAction = LastScanAction(
                    itemId = itemId,
                    itemName = target.name,
                    unit = target.unit,
                    previousQty = prevQty,
                    newQty = qty
                )
                scannerQtyItem = null
                scannerFeedback = "Tersimpan: ${target.name} = $qty ${target.unit}"
                scannerFeedbackIsError = false
            },
            onCancelQtyItem = {
                scannerQtyItem = null
            },
            onDismissFeedback = {
                scannerFeedback = null
                scannerFeedbackIsError = false
            },
            onDismiss = {
                showOpnameScanner = false
                scannerQtyItem = null
            }
        )
    }

    // Mode 2: Search-Only Scanner (1x, hides +1 mode, NEVER modifies counts!)
    if (showSearchScanner) {
        BarcodeScannerDialog(
            initialContinuousMode = false,
            lastScannedSummary = null,
            title = "Scan Barcode Cari",
            subtitle = "Arahkan barcode untuk mencari barang di daftar",
            showModeToggle = false,
            onBarcodeDetected = { code, _ -> handleSearchOnlyScan(code) },
            onDismiss = { showSearchScanner = false }
        )
    }

    if (showConfirmSheet) {
        OpnameConfirmSheet(
            warehouseLabel = effectiveWarehouseLabel.ifBlank { "Gudang Default Server" },
            scopeLabel = scopeSummaryLabel,
            isBlindMode = isBlindMode,
            sessionNote = sessionNote,
            onSessionNoteChange = { sessionNote = it },
            reconciliationRows = reconciliationRows,
            itemNotes = itemNotes,
            isSubmitting = isSubmitting,
            onConfirmPost = {
                val whCode = selectedWarehouse.substringBefore(" - ").trim()
                val scopePrefix = scopeSummaryLabel?.let { "Cakupan: $it" }.orEmpty()
                val notesSuffix = itemNotes.entries
                    .filter { (k, v) -> k in physicalCounts && v.isNotBlank() }
                    .take(15)
                    .joinToString("; ") { (k, v) -> "$k: $v" }
                val fullNote = listOf(
                    sessionNote.trim(),
                    scopePrefix,
                    notesSuffix.takeIf { it.isNotBlank() }?.let { "Catatan Item: $it" }.orEmpty()
                ).filter { it.isNotBlank() }.joinToString(" • ")
                onSubmitBatch(whCode, fullNote, physicalCounts.toMap()) {
                    physicalCounts.clear()
                    itemNotes.clear()
                    highlightedCode = null
                    lastScanAction = null
                    scannerLastItem = null
                    scannerQtyItem = null
                    scanErrorBanner = null
                    showConfirmSheet = false
                }
            },
            onDismiss = { showConfirmSheet = false }
        )
    }
}

@Composable
private fun ActiveScopeChip(label: String, onClear: () -> Unit) {
    val alias = FluentTheme.alias
    Surface(
        onClick = onClear,
        shape = RoundedCornerShape(14.dp),
        color = alias.brandBackground2.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, alias.brandForeground1.copy(alpha = 0.35f)),
        modifier = Modifier.minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = alias.brandForeground1,
                maxLines = 1
            )
            FluentIcon(
                resId = FluentIcons.Dismiss,
                contentDescription = "Hapus filter $label",
                tint = alias.brandForeground1,
                modifier = Modifier.size(11.dp)
            )
        }
    }
}

@Composable
private fun LastScanCompactBanner(
    action: LastScanAction?,
    errorMessage: String?,
    onEdit: (LastScanAction) -> Unit,
    onUndo: (LastScanAction) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val isError = action == null && !errorMessage.isNullOrBlank()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isError) colors.roseBg else colors.emeraldBg.copy(alpha = 0.7f))
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("so_last_scan_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FluentIcon(
            resId = if (isError) FluentIcons.WarningFilled else FluentIcons.CheckmarkCircleFilled,
            contentDescription = null,
            tint = if (isError) colors.roseText else colors.emeraldText,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = if (action != null) {
                "${action.itemName} → ${action.newQty} ${action.unit}"
            } else {
                errorMessage.orEmpty()
            },
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (action != null) {
            Surface(
                onClick = { onEdit(action) },
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("so_last_scan_edit")
            ) {
                Text(
                    text = "Ubah",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = alias.brandForeground1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Surface(
                onClick = { onUndo(action) },
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("so_last_scan_undo")
            ) {
                Text(
                    text = "Batal",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.roseText,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(36.dp).minimumInteractiveComponentSize()
        ) {
            FluentIcon(
                resId = FluentIcons.Dismiss,
                contentDescription = "Tutup info scan",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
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
            modifier = Modifier.heightIn(min = 32.dp)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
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
private fun StockOpnameCleanRow(
    item: MasterItemEntity,
    systemStock: Int,
    countedQty: Int?,
    note: String,
    isBlindMode: Boolean,
    isHighlighted: Boolean,
    onCountChange: (Int) -> Unit,
    onMatchSystem: () -> Unit,
    onOpenNote: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val diff = if (!isBlindMode && countedQty != null) countedQty - systemStock else null
    var textValue by remember(item.id, countedQty) {
        mutableStateOf(countedQty?.toString() ?: "0")
    }

    val rowBg = if (isHighlighted) {
        colors.navPillActiveBg.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .testTag("so_item_row_${item.id}"),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            val (badgeLabel, badgeFg, badgeBg) = when {
                isBlindMode && countedQty == null -> Triple(
                    "Belum",
                    MaterialTheme.colorScheme.onSurfaceVariant,
                    colors.inputBackground
                )
                isBlindMode -> Triple(
                    "Terhitung",
                    colors.emeraldText,
                    colors.emeraldBg
                )
                diff == null -> Triple(
                    "Belum",
                    MaterialTheme.colorScheme.onSurfaceVariant,
                    colors.inputBackground
                )
                diff == 0 -> Triple(
                    "Cocok",
                    colors.emeraldText,
                    colors.emeraldBg
                )
                diff > 0 -> Triple(
                    "+$diff",
                    colors.amberText,
                    colors.amberBg
                )
                else -> Triple(
                    "$diff",
                    colors.roseText,
                    colors.roseBg
                )
            }

            val pillModifier = if (!isBlindMode) {
                Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Samakan dengan stok sistem"
                    ) { onMatchSystem() }
                    .testTag("so_status_badge_${item.id}")
            } else {
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .testTag("so_status_badge_${item.id}")
            }

            Box(modifier = pillModifier, contentAlignment = Alignment.Center) {
                Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = badgeFg,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(role = Role.Button) { onOpenNote() }
                    .testTag("so_note_btn_${item.id}"),
                contentAlignment = Alignment.Center
            ) {
                FluentIcon(
                    resId = FluentIcons.Edit,
                    contentDescription = "Catatan ${item.name}",
                    tint = if (note.isNotBlank()) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val metaText = buildString {
                append(item.sku.ifBlank { item.id })
                if (item.rack.isNotBlank() && item.rack != "-") append(" • Rak ${item.rack}")
                if (!isBlindMode) append(" • Sistem $systemStock ${item.unit}")
                else append(" • ${item.unit}")
            }
            Text(
                text = metaText,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(role = Role.Button) {
                            val base = countedQty ?: 0
                            onCountChange((base - 1).coerceAtLeast(0))
                        }
                        .testTag("so_dec_btn_${item.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.size(28.dp)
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
                    border = BorderStroke(
                        1.dp,
                        if (countedQty != null) FluentBlue.copy(alpha = 0.55f) else colors.cardBorder
                    ),
                    modifier = Modifier
                        .width(44.dp)
                        .height(30.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 3.dp)
                    ) {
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
                        modifier = Modifier.size(28.dp)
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
