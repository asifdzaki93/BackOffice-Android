package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.EmployeeEntity
import com.example.data.MasterItemEntity
import com.example.data.StockPolicy
import com.example.data.SupplierEntity
import com.example.data.TransactionLineItem
import com.example.data.api.LowStockSuggestionRow
import com.example.data.api.MasterLookupStore
import com.example.ui.ActivePurchaseDraftSession
import com.example.ui.FilterDateUtils
import com.example.ui.MainUiState
import com.example.ui.MainViewModel
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FullScreenEditorTopBar
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.PurchaseActionToolbar
import com.example.ui.components.PurchaseCatalogFilterDialog
import com.example.ui.components.PurchaseDenseItemRow
import com.example.ui.components.PurchaseLineItemEditDrawer
import com.example.ui.components.PurchaseLowStockSuggestionsDrawer
import com.example.ui.components.PurchaseMetadataStrip
import com.example.ui.components.PurchaseModeSegmentedSwitch
import com.example.ui.components.PurchaseOptionalDetailsCard
import com.example.ui.components.PurchaseOptionPickerDrawer
import com.example.ui.components.PurchaseStickyFooterBar
import com.example.ui.components.UnsavedChangesDialog
import com.example.ui.components.isPurchaseMultiUnit
import com.example.ui.theme.FluentTheme
import kotlinx.coroutines.launch

private enum class PurchaseMetadataPicker {
    SUPPLIER, WAREHOUSE, PAYMENT
}

/**
 * Halaman penuh Rencana PO & Beli Langsung (GRN) bergaya Microsoft Fluent 2 padat:
 * - Top Bar tunggal dengan ikon AI Scan Struk & menu overflow
 * - Segmented Mode Switcher (Rencana PO | Beli Langsung GRN)
 * - Strip metadata 1-baris (Pemasok | Gudang | Cara Bayar) dengan micro-drawer pemilih cepat
 * - Toolbar aksi 1-baris (Filter & Isi, Pilih Master, Saran Stok Menipis, Scan Barcode)
 * - Daftar item 3-kolom datar dengan lencana Multi-Satuan/Single-Unit & stepper kanan statis
 * - Micro-drawer detail baris (satuan, harga beli, catatan item, hapus)
 * - Kartu lipat terpadu: Faktur, Potongan, Biaya, Total Manual & Catatan
 * - Sticky Footer permanen di bawah (Total SKU/unit + Rp + Draf + Buat PO/Simpan GRN)
 */
@Composable
fun PurchaseOrderEditorScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
    items: List<MasterItemEntity>,
    suppliers: List<SupplierEntity>,
    employees: List<EmployeeEntity>,
    allowPoMode: Boolean = true
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val scope = rememberCoroutineScope()
    val sessionKey = uiState.purchaseEditorSessionKey
    val initialSession = remember(sessionKey) {
        uiState.purchaseDraftSession ?: ActivePurchaseDraftSession(receiveImmediately = true)
    }

    val supplierNames = remember(suppliers, initialSession) {
        (listOfNotNull(initialSession.supplier.takeIf { it.isNotBlank() && it != "-" }) +
            suppliers.map { it.name })
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }
    val warehouseOptions = remember {
        MasterLookupStore.current.warehouses.allNames()
            .filter { it.isNotBlank() }
            .distinct()
    }
    val availableUnitNames = remember {
        MasterLookupStore.current.units.allNames()
            .filter { it.isNotBlank() }
            .distinct()
    }
    val buyerOptions = remember(employees) {
        listOf("Tanpa petugas khusus") + employees
            .filter { it.isActive && it.name.isNotBlank() }
            .map { it.name }
            .distinct()
    }

    var receiveImmediately by remember(sessionKey, allowPoMode) {
        mutableStateOf(if (!allowPoMode) true else initialSession.receiveImmediately)
    }
    var supplier by remember(sessionKey, supplierNames) {
        mutableStateOf(
            initialSession.supplier.takeIf { it.isNotBlank() && it != "-" }
                ?: supplierNames.firstOrNull().orEmpty()
        )
    }
    var warehouse by remember(sessionKey, warehouseOptions) {
        mutableStateOf(
            initialSession.warehouse.takeIf { it.isNotBlank() }
                ?: warehouseOptions.firstOrNull().orEmpty()
        )
    }
    var paymentMethod by remember(sessionKey) {
        mutableStateOf(initialSession.paymentMethod.ifBlank { "Tunai" })
    }
    var assignedBuyer by remember(sessionKey, buyerOptions) {
        mutableStateOf(
            initialSession.assignedBuyer.takeIf { it.isNotBlank() && it in buyerOptions }
                ?: buyerOptions.first()
        )
    }
    var eta by remember(sessionKey) { mutableStateOf(initialSession.eta.ifBlank { "27 Des 2026" }) }
    var notes by remember(sessionKey) { mutableStateOf(initialSession.notes) }
    var noFaktur by remember(sessionKey) { mutableStateOf(initialSession.noFaktur) }
    var potonganText by remember(sessionKey) { mutableStateOf(initialSession.potonganText) }
    var biayaLainText by remember(sessionKey) { mutableStateOf(initialSession.biayaLainText) }
    var jmlBayarText by remember(sessionKey) { mutableStateOf(initialSession.jmlBayarText) }
    var jmlCicilanText by remember(sessionKey) { mutableStateOf(initialSession.jmlCicilanText) }
    var dueDateIso by remember(sessionKey) { mutableStateOf(initialSession.dueDateIso) }
    var manualTotalText by remember(sessionKey) { mutableStateOf(initialSession.manualTotalText) }
    var openPdfAfterSave by remember(sessionKey) { mutableStateOf(initialSession.openPdfAfterSave) }

    val draftLines = remember(sessionKey) {
        mutableStateMapOf<String, Int>().apply {
            initialSession.draftLines.forEach { (k, v) -> if (k.isNotBlank() && v > 0) put(k, v) }
        }
    }
    val lineUnits = remember(sessionKey) {
        mutableStateMapOf<String, String>().apply {
            initialSession.lineUnits.forEach { (k, v) -> if (k.isNotBlank() && v.isNotBlank()) put(k, v) }
        }
    }
    val linePrices = remember(sessionKey) {
        mutableStateMapOf<String, Long>().apply {
            initialSession.linePrices.forEach { (k, v) -> if (k.isNotBlank() && v > 0L) put(k, v) }
        }
    }
    val lineNotes = remember(sessionKey) {
        mutableStateMapOf<String, String>().apply {
            uiState.purchaseEditorLineNotes.forEach { (k, v) -> if (k.isNotBlank() && v.isNotBlank()) put(k, v) }
        }
    }

    var activeMetadataPicker by remember { mutableStateOf<PurchaseMetadataPicker?>(null) }
    var editingLineItemName by remember { mutableStateOf<String?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showCatalogFilterDialog by remember { mutableStateOf(false) }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var showLowStockDrawer by remember { mutableStateOf(false) }
    var isSuggestionsLoading by remember { mutableStateOf(false) }
    var suggestions by remember { mutableStateOf<List<LowStockSuggestionRow>>(emptyList()) }
    var optionalExpanded by rememberSaveable(sessionKey) { mutableStateOf(false) }
    var showExitDialog by remember(sessionKey) { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var scanNotice by remember { mutableStateOf<String?>(null) }

    val itemByName = remember(items) { items.associateBy { it.name } }
    val paymentTermOptions = remember(paymentMethod) {
        val base = MasterLookupStore.current.enums.purchaseTerms
            .ifEmpty { listOf("Tunai", "Tempo 7 Hari", "Tempo 14 Hari", "Tempo 30 Hari", "Kredit") }
        if (paymentMethod.isNotBlank() && base.none { it.equals(paymentMethod, ignoreCase = true) }) {
            listOf(paymentMethod) + base
        } else {
            base
        }
    }

    val draftLinesSnapshot = draftLines.toMap()
    val lineUnitsSnapshot = lineUnits.toMap()
    val linePricesSnapshot = linePrices.toMap()
    val lineNotesSnapshot = lineNotes.toMap()

    fun effectiveUnitFor(itemName: String): String {
        val custom = lineUnitsSnapshot[itemName]?.trim().orEmpty()
        if (custom.isNotBlank()) return custom
        return itemByName[itemName]?.unit?.trim().orEmpty().ifBlank { "pcs" }
    }

    fun effectivePriceFor(itemName: String): Long {
        val custom = linePricesSnapshot[itemName]
        if (custom != null && custom > 0L) return custom
        return itemByName[itemName]?.cost?.coerceAtLeast(0L) ?: 0L
    }

    val computedSubtotal = draftLinesSnapshot.entries.sumOf { (name, qty) ->
        effectivePriceFor(name) * qty.toLong()
    }
    val totalUnits = draftLinesSnapshot.values.sum()
    val potonganVal = potonganText.toLongOrNull() ?: 0L
    val biayaLainVal = biayaLainText.toLongOrNull() ?: 0L
    val baseAmount = if (manualTotalText.isNotBlank()) manualTotalText.toLongOrNull() ?: 0L else computedSubtotal
    val grandTotal = (baseAmount - potonganVal + biayaLainVal).coerceAtLeast(0L)

    val optionalFilledCount = listOf(
        noFaktur.isNotBlank(),
        potonganVal > 0L,
        biayaLainVal > 0L,
        jmlBayarText.isNotBlank(),
        jmlCicilanText.isNotBlank(),
        dueDateIso.isNotBlank(),
        manualTotalText.isNotBlank(),
        notes.isNotBlank()
    ).count { it }

    val isDirty = draftLinesSnapshot.isNotEmpty() ||
        lineNotesSnapshot.isNotEmpty() ||
        noFaktur.isNotBlank() ||
        notes.isNotBlank() ||
        manualTotalText.isNotBlank() ||
        potonganText.isNotBlank() ||
        biayaLainText.isNotBlank() ||
        jmlBayarText.isNotBlank()

    fun buildSessionSnapshot(): ActivePurchaseDraftSession = ActivePurchaseDraftSession(
        receiveImmediately = receiveImmediately,
        supplier = supplier,
        warehouse = warehouse,
        paymentMethod = paymentMethod,
        assignedBuyer = assignedBuyer,
        eta = eta,
        notes = notes,
        noFaktur = noFaktur,
        potonganText = potonganText,
        biayaLainText = biayaLainText,
        jmlBayarText = jmlBayarText,
        jmlCicilanText = jmlCicilanText,
        dueDateIso = dueDateIso,
        manualTotalText = manualTotalText,
        openPdfAfterSave = openPdfAfterSave,
        draftLines = draftLines.toMap(),
        lineUnits = lineUnits.toMap(),
        linePrices = linePrices.toMap()
    )

    // Auto-save draf lokal setiap kali ada perubahan data
    LaunchedEffect(
        receiveImmediately, supplier, warehouse, paymentMethod, assignedBuyer, eta,
        notes, noFaktur, potonganText, biayaLainText, jmlBayarText, jmlCicilanText,
        dueDateIso, manualTotalText, openPdfAfterSave,
        draftLinesSnapshot, lineUnitsSnapshot, linePricesSnapshot, lineNotesSnapshot
    ) {
        if (isDirty) {
            viewModel.autoSavePurchaseDraft(buildSessionSnapshot(), lineNotesSnapshot)
        }
    }

    val handleRequestExit = {
        if (isDirty) {
            showExitDialog = true
        } else {
            viewModel.closePurchaseEditor(saveDraft = false)
        }
    }

    val handleSaveDraftAndExit = {
        viewModel.closePurchaseEditor(
            saveDraft = true,
            session = buildSessionSnapshot(),
            lineNotes = lineNotes.toMap()
        )
    }

    val handleSubmit = {
        val cleanDue = dueDateIso.trim()
        when {
            supplier.isBlank() -> errorMsg = "Pilih pemasok terlebih dahulu."
            grandTotal <= 0L -> errorMsg = "Tambahkan barang atau isi total nilai lebih dari Rp 0."
            cleanDue.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanDue) -> {
                optionalExpanded = true
                errorMsg = "Format Jatuh Tempo tidak valid. Gunakan YYYY-MM-DD."
            }
            else -> {
                errorMsg = null
                val summary = draftLines.entries.joinToString("||") { (name, qty) ->
                    val unitCost = effectivePriceFor(name).takeIf { it > 0L }
                    val unitLabel = effectiveUnitFor(name)
                    val catalogUnit = itemByName[name]?.unit?.trim().orEmpty().ifBlank { "pcs" }
                    val displayName = if (!unitLabel.equals(catalogUnit, ignoreCase = true)) {
                        "$name ($unitLabel)"
                    } else {
                        name
                    }
                    TransactionLineItem.encode(
                        qty = qty,
                        name = displayName,
                        unitPrice = unitCost,
                        lineTotal = unitCost?.let { it * qty.toLong() }
                    )
                }
                val buyer = assignedBuyer.takeUnless { it == "Tanpa petugas khusus" }.orEmpty()
                val lineNotesSummary = lineNotes.entries
                    .filter { (k, v) -> k in draftLines && v.isNotBlank() }
                    .joinToString("; ") { (k, v) -> "$k: $v" }
                val mergedNotes = listOf(
                    notes.trim(),
                    lineNotesSummary.takeIf { it.isNotBlank() }?.let { "Catatan Item: $it" }.orEmpty()
                ).filter { it.isNotBlank() }.joinToString(" | ")

                viewModel.createPurchaseOrder(
                    supplier = supplier,
                    warehouse = warehouse,
                    paymentMethod = paymentMethod,
                    eta = eta,
                    notes = mergedNotes,
                    itemsSummary = summary,
                    total = grandTotal,
                    receiveImmediately = receiveImmediately,
                    noFaktur = noFaktur.trim(),
                    potongan = potonganVal,
                    biayaLain = biayaLainVal,
                    jmlBayar = jmlBayarText.toLongOrNull(),
                    jmlCicilan = jmlCicilanText.toIntOrNull() ?: 0,
                    dueDateIso = cleanDue,
                    assignedBuyer = buyer,
                    openPdfAfterSave = openPdfAfterSave
                )
            }
        }
    }

    BackHandler(enabled = uiState.activeSheet == null) {
        handleRequestExit()
    }

    // ─── Micro-Drawers & Dialogs ──────────────────────────────────────────────
    if (showExitDialog) {
        UnsavedChangesDialog(
            title = "Keluar dari Editor Pembelian?",
            message = "Anda memiliki ${draftLines.size} item / input yang belum difinalisasi. Simpan sebagai draf lokal agar dapat dilanjutkan nanti?",
            onSaveDraftAndExit = {
                showExitDialog = false
                handleSaveDraftAndExit()
            },
            onDiscardAndExit = {
                showExitDialog = false
                viewModel.closePurchaseEditor(saveDraft = false)
            },
            onDismiss = { showExitDialog = false }
        )
    }

    when (activeMetadataPicker) {
        PurchaseMetadataPicker.SUPPLIER -> PurchaseOptionPickerDrawer(
            title = "Pilih Pemasok",
            subtitle = "Pemasok tujuan untuk transaksi pembelian ini",
            options = supplierNames,
            selectedOption = supplier,
            searchable = true,
            tagPrefix = "po_picker_supplier",
            onSelect = { supplier = it },
            onDismiss = { activeMetadataPicker = null }
        )

        PurchaseMetadataPicker.WAREHOUSE -> PurchaseOptionPickerDrawer(
            title = "Gudang Tujuan",
            subtitle = "Pilih gudang penerima stok atau ketik nama gudang",
            options = warehouseOptions,
            selectedOption = warehouse,
            searchable = warehouseOptions.size > 6,
            allowCustomInput = true,
            customPlaceholder = "Default server",
            tagPrefix = "po_picker_warehouse",
            onSelect = { warehouse = it },
            onDismiss = { activeMetadataPicker = null }
        )

        PurchaseMetadataPicker.PAYMENT -> PurchaseOptionPickerDrawer(
            title = "Cara Bayar",
            subtitle = "Termin pembayaran atau jatuh tempo pemasok",
            options = paymentTermOptions,
            selectedOption = paymentMethod,
            searchable = false,
            tagPrefix = "po_picker_payment",
            onSelect = { paymentMethod = it },
            onDismiss = { activeMetadataPicker = null }
        )

        null -> Unit
    }

    editingLineItemName?.let { targetName ->
        val matchedItem = itemByName[targetName]
        val currentQty = draftLines[targetName] ?: 1
        PurchaseLineItemEditDrawer(
            itemName = targetName,
            sku = matchedItem?.sku.orEmpty(),
            catalogUnit = matchedItem?.unit.orEmpty().ifBlank { "pcs" },
            catalogCost = matchedItem?.cost ?: 0L,
            initialQty = currentQty,
            initialUnit = effectiveUnitFor(targetName),
            initialUnitPrice = effectivePriceFor(targetName),
            initialNote = lineNotes[targetName].orEmpty(),
            availableUnits = availableUnitNames,
            onApply = { newQty, newUnit, newPrice, newNote ->
                draftLines[targetName] = newQty.coerceAtLeast(1)
                val baseUnit = matchedItem?.unit?.trim().orEmpty().ifBlank { "pcs" }
                if (newUnit.equals(baseUnit, ignoreCase = true)) {
                    lineUnits.remove(targetName)
                } else {
                    lineUnits[targetName] = newUnit
                }
                val baseCost = matchedItem?.cost ?: 0L
                if (newPrice == baseCost || newPrice <= 0L) {
                    linePrices.remove(targetName)
                } else {
                    linePrices[targetName] = newPrice
                }
                if (newNote.isBlank()) {
                    lineNotes.remove(targetName)
                } else {
                    lineNotes[targetName] = newNote
                }
                editingLineItemName = null
            },
            onDelete = {
                draftLines.remove(targetName)
                lineUnits.remove(targetName)
                linePrices.remove(targetName)
                lineNotes.remove(targetName)
                editingLineItemName = null
            },
            onDismiss = { editingLineItemName = null }
        )
    }

    if (showLowStockDrawer) {
        PurchaseLowStockSuggestionsDrawer(
            supplierName = supplier,
            isLoading = isSuggestionsLoading,
            suggestions = suggestions,
            onInsertSelected = { picked ->
                picked.forEach { s ->
                    draftLines[s.namaBarang] = (draftLines[s.namaBarang] ?: 0) + s.suggestedQty.coerceAtLeast(1)
                    if (s.satuan.isNotBlank()) {
                        val catalogUnit = itemByName[s.namaBarang]?.unit?.trim().orEmpty()
                        if (catalogUnit.isNotBlank() && !s.satuan.equals(catalogUnit, ignoreCase = true)) {
                            lineUnits[s.namaBarang] = s.satuan
                        }
                    }
                    if (s.hargaBeli > 0L && (itemByName[s.namaBarang]?.cost ?: 0L) <= 0L) {
                        linePrices[s.namaBarang] = s.hargaBeli
                    }
                }
                scanNotice = "${picked.size} barang saran reorder dimasukkan ke daftar."
            },
            onDismiss = { showLowStockDrawer = false }
        )
    }

    if (showCatalogFilterDialog) {
        PurchaseCatalogFilterDialog(
            catalogItems = items,
            initialSupplier = supplier,
            onDismiss = { showCatalogFilterDialog = false },
            onInsertItems = { batch ->
                var added = 0
                batch.forEach { (name, qty) ->
                    if (name !in draftLines) {
                        draftLines[name] = qty.coerceAtLeast(1)
                        added++
                    } else {
                        draftLines[name] = (draftLines[name] ?: 0).coerceAtLeast(qty.coerceAtLeast(1))
                    }
                }
                scanNotice = if (added > 0) {
                    "$added produk dari filter ditambahkan ke daftar."
                } else {
                    "${batch.size} produk diperbarui di daftar."
                }
            }
        )
    }

    if (showBarcodeScanner) {
        BarcodeScannerDialog(
            title = "Pindai Barang Pembelian",
            subtitle = "Barcode yang dipindai langsung masuk ke daftar barang",
            onDismiss = { showBarcodeScanner = false },
            onScanned = { code ->
                showBarcodeScanner = false
                val matched = items.firstOrNull {
                    it.sku.equals(code, true) || it.id.equals(code, true) || it.factoryBarcode.equals(code, true)
                }
                if (matched != null) {
                    draftLines[matched.name] = (draftLines[matched.name] ?: 0) + 1
                    scanNotice = "+1 ${matched.name} ditambahkan ke daftar."
                } else {
                    scanNotice = "Kode '$code' tidak ditemukan di katalog lokal."
                }
            }
        )
    }

    // ─── Main Full-Screen Layout ──────────────────────────────────────────────
    val modeTitle = if (receiveImmediately) "Beli Langsung (GRN)" else "Rencana PO"
    val topSubtitle = "${supplier.ifBlank { "Pilih pemasok" }} • ${draftLines.size} item"
    val orderedLines = remember(draftLinesSnapshot) { draftLinesSnapshot.entries.toList() }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("purchase_editor_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Top App Bar tunggal + AI Scan Struk + Menu Titik Tiga
            FullScreenEditorTopBar(
                title = modeTitle,
                subtitle = topSubtitle,
                onBack = handleRequestExit,
                actions = {
                    IconButton(
                        onClick = { viewModel.openDirectReceiptAiDrawer() },
                        modifier = Modifier.testTag("new_po_open_ai_receipt")
                    ) {
                        FluentIcon(
                            resId = FluentIcons.Sparkle,
                            contentDescription = "Scan foto struk AI",
                            tint = alias.brandForeground1,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("po_editor_more_menu")
                        ) {
                            FluentIcon(
                                resId = FluentIcons.MoreVertical,
                                contentDescription = "Opsi lainnya",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Simpan Draf") },
                                onClick = {
                                    showOverflowMenu = false
                                    handleSaveDraftAndExit()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Faktur, Potongan & Catatan") },
                                onClick = {
                                    showOverflowMenu = false
                                    optionalExpanded = true
                                }
                            )
                            if (!receiveImmediately) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (openPdfAfterSave) "✓ Buka PDF PO otomatis" else "Buka PDF PO otomatis"
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        openPdfAfterSave = !openPdfAfterSave
                                    }
                                )
                            }
                            if (draftLines.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("Kosongkan Daftar Barang", color = colors.roseText) },
                                    onClick = {
                                        showOverflowMenu = false
                                        draftLines.clear()
                                        lineUnits.clear()
                                        linePrices.clear()
                                        lineNotes.clear()
                                    }
                                )
                            }
                        }
                    }
                }
            )

            // 2. Konten Utama Tergulir (adaptif terpusat pada layar lebar)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    // Segmented Switcher: Rencana PO vs Beli Langsung (GRN)
                    // Disembunyikan bila dibuka dari Pembelian agar Pembelian fokus GRN / beli langsung tanpa PO
                    if (allowPoMode) {
                        item(key = "po_mode_switch") {
                            PurchaseModeSegmentedSwitch(
                                receiveImmediately = receiveImmediately,
                                onSelectMode = { receiveImmediately = it }
                            )
                        }
                    }

                    // Strip Metadata 1-baris: Pemasok | Gudang | Cara Bayar
                    item(key = "po_metadata_strip") {
                        PurchaseMetadataStrip(
                            supplier = supplier,
                            warehouse = warehouse,
                            paymentMethod = paymentMethod,
                            onClickSupplier = { activeMetadataPicker = PurchaseMetadataPicker.SUPPLIER },
                            onClickWarehouse = { activeMetadataPicker = PurchaseMetadataPicker.WAREHOUSE },
                            onClickPayment = { activeMetadataPicker = PurchaseMetadataPicker.PAYMENT }
                        )
                    }

                    // Notifikasi error / scan inline
                    if (errorMsg != null) {
                        item(key = "po_error_banner") {
                            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                FluentInfoBar(
                                    message = errorMsg.orEmpty(),
                                    severity = InfoBarSeverity.ERROR,
                                    onDismiss = { errorMsg = null }
                                )
                            }
                        }
                    }
                    if (scanNotice != null) {
                        item(key = "po_scan_notice") {
                            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                                FluentInfoBar(
                                    message = scanNotice.orEmpty(),
                                    severity = InfoBarSeverity.INFO,
                                    onDismiss = { scanNotice = null }
                                )
                            }
                        }
                    }

                    // Toolbar Aksi 1-Baris
                    item(key = "po_action_toolbar") {
                        PurchaseActionToolbar(
                            receiveImmediately = receiveImmediately,
                            itemCount = orderedLines.size,
                            showPickFromMaster = true,
                            showLowStockSuggestions = true,
                            isSuggestionsLoading = isSuggestionsLoading,
                            onFilterAndFill = { showCatalogFilterDialog = true },
                            onPickFromMaster = {
                                viewModel.startPickingItemsFromMasterForPurchaseDraft(
                                    buildSessionSnapshot(),
                                    lineNotes.toMap()
                                )
                            },
                            onOpenLowStock = {
                                showLowStockDrawer = true
                                scope.launch {
                                    isSuggestionsLoading = true
                                    val serverList = viewModel.fetchLowStockSuggestions(supplier)
                                    suggestions = if (serverList.isNotEmpty()) {
                                        serverList
                                    } else {
                                        items
                                            .filter { StockPolicy.isNeedsReorder(it) }
                                            .take(20)
                                            .map { item ->
                                                LowStockSuggestionRow(
                                                    kodeBarang = item.id,
                                                    namaBarang = item.name,
                                                    satuan = item.unit,
                                                    stokAkhir = item.stock,
                                                    stokMin = item.minStock,
                                                    suggestedQty = StockPolicy.suggestedReorderQty(item),
                                                    hargaBeli = item.cost,
                                                    pemasok = item.supplier
                                                )
                                            }
                                    }
                                    isSuggestionsLoading = false
                                }
                            },
                            onScanBarcode = { showBarcodeScanner = true }
                        )
                    }

                    // Daftar Item Datar 3-Kolom atau Empty State bersih
                    if (orderedLines.isEmpty()) {
                        item(key = "po_empty_items") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 30.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FluentIcon(
                                        resId = FluentIcons.BoxRegular,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier.size(30.dp)
                                    )
                                    Text(
                                        text = "Belum ada barang di daftar",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Gunakan Filter & Isi, Pilih Master, Saran Stok Menipis, atau Scan Barcode untuk menambahkan barang.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = orderedLines,
                            key = { _, (name, _) -> name }
                        ) { idx, (name, qty) ->
                            val item = itemByName[name]
                            val catalogUnit = item?.unit?.trim().orEmpty().ifBlank { "pcs" }
                            val effUnit = effectiveUnitFor(name)
                            val effCost = effectivePriceFor(name)
                            val multi = isPurchaseMultiUnit(effUnit, catalogUnit)
                            PurchaseDenseItemRow(
                                index = idx,
                                name = name,
                                sku = item?.sku.orEmpty(),
                                qty = qty,
                                effectiveUnit = effUnit,
                                isMultiUnit = multi,
                                unitCost = effCost,
                                note = lineNotesSnapshot[name].orEmpty(),
                                onDecrement = {
                                    if (qty <= 1) {
                                        draftLines.remove(name)
                                        lineUnits.remove(name)
                                        linePrices.remove(name)
                                        lineNotes.remove(name)
                                    } else {
                                        draftLines[name] = qty - 1
                                    }
                                },
                                onIncrement = {
                                    draftLines[name] = (qty + 1).coerceAtMost(99999)
                                },
                                onOpenDetailDrawer = { editingLineItemName = name }
                            )
                        }
                    }

                    // Kartu Lipat Opsional: Faktur, Potongan, Biaya, Total Manual & Catatan
                    item(key = "po_optional_card") {
                        PurchaseOptionalDetailsCard(
                            expanded = optionalExpanded,
                            onToggleExpanded = { optionalExpanded = !optionalExpanded },
                            receiveImmediately = receiveImmediately,
                            filledCount = optionalFilledCount,
                            computedSubtotal = computedSubtotal,
                            grandTotal = grandTotal,
                            paymentMethod = paymentMethod,
                            noFaktur = noFaktur,
                            onNoFakturChange = { noFaktur = it },
                            potonganText = potonganText,
                            onPotonganChange = { potonganText = it },
                            biayaLainText = biayaLainText,
                            onBiayaLainChange = { biayaLainText = it },
                            jmlBayarText = jmlBayarText,
                            onJmlBayarChange = { jmlBayarText = it },
                            jmlCicilanText = jmlCicilanText,
                            onJmlCicilanChange = { jmlCicilanText = it },
                            dueDateIso = dueDateIso,
                            onDueDateIsoChange = { dueDateIso = it },
                            manualTotalText = manualTotalText,
                            onManualTotalChange = { manualTotalText = it },
                            notes = notes,
                            onNotesChange = { notes = it },
                            assignedBuyer = assignedBuyer,
                            buyerOptions = buyerOptions,
                            onSelectBuyer = { assignedBuyer = it },
                            eta = eta,
                            onEtaChange = { eta = it },
                            openPdfAfterSave = openPdfAfterSave,
                            onToggleOpenPdf = { openPdfAfterSave = it }
                        )
                    }

                    item(key = "po_bottom_spacer") {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }

            // 3. Sticky Footer Permanen (Total SKU & Unit + Grand Total + Draf + Buat PO/Simpan GRN)
            PurchaseStickyFooterBar(
                skuCount = orderedLines.size,
                totalUnits = totalUnits,
                grandTotal = grandTotal,
                hasAdjustment = potonganVal > 0L || biayaLainVal > 0L,
                receiveImmediately = receiveImmediately,
                onSaveDraft = handleSaveDraftAndExit,
                onSubmit = handleSubmit
            )
        }
    }
}
