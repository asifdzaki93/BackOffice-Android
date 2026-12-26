package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BackOfficeRepository
import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.TransactionLineItem
import com.example.data.api.BatchPayItem
import com.example.data.api.InstallmentScheduleRow
import com.example.data.api.LowStockSuggestionRow
import com.example.data.api.MasterLookupStore
import com.example.data.api.ReceivablePaymentMode
import com.example.data.api.ReceivablePaymentRules
import com.example.data.api.SaleCreditSummary
import com.example.data.api.SupplierOpenPayableRow
import com.example.ui.ActivePurchaseDraftSession
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentRose
import com.example.ui.theme.FluentTheme
import kotlinx.coroutines.launch



data class NewPurchaseSubmission(
    val supplier: String,
    val warehouse: String,
    val paymentMethod: String,
    val eta: String,
    val notes: String,
    val itemsSummary: String,
    val total: Long,
    val receiveImmediately: Boolean,
    val noFaktur: String = "",
    val potongan: Long = 0L,
    val biayaLain: Long = 0L,
    val jmlBayar: Long? = null,
    val jmlCicilan: Int = 0,
    val dueDateIso: String = "",
    val assignedBuyer: String = "",
    val openPdfAfterSave: Boolean = false
)

@Composable
fun EnhancedNewPoSheet(
    supplierOptions: List<String>,
    employeeOptions: List<String> = emptyList(),
    catalogItems: List<MasterItemEntity>,
    initialSupplier: String? = null,
    initialItems: Map<String, Int> = emptyMap(),
    defaultReceiveImmediately: Boolean = true,
    initialDraftSession: ActivePurchaseDraftSession? = null,
    initialLineNotes: Map<String, String> = emptyMap(),
    onDraftChanged: ((ActivePurchaseDraftSession, Map<String, String>, Boolean) -> Unit)? = null,
    onOpenAiReceipt: (() -> Unit)? = null,
    onPickFromMaster: ((ActivePurchaseDraftSession) -> Unit)? = null,
    onFetchLowStockSuggestions: (suspend (String?) -> List<LowStockSuggestionRow>)? = null,
    onCancel: () -> Unit,
    onCreate: (NewPurchaseSubmission) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val scope = rememberCoroutineScope()

    val warehouseOptions = remember {
        com.example.data.api.MasterLookupStore.current.warehouses.allNames()
            .filter { it.isNotBlank() }
            .distinct()
    }
    val buyerOptions = remember(employeeOptions) {
        listOf("Tanpa petugas khusus") + employeeOptions.filter { it.isNotBlank() }.distinct()
    }
    val resolvedSupplierOptions = remember(supplierOptions, initialSupplier, initialDraftSession) {
        (listOfNotNull(
            initialDraftSession?.supplier?.takeIf { it.isNotBlank() && it != "-" },
            initialSupplier?.takeIf { it.isNotBlank() && it != "-" }
        ) + supplierOptions)
            .filter { it.isNotBlank() }
            .distinct()
    }

    var receiveImmediately by remember(initialDraftSession, defaultReceiveImmediately) {
        mutableStateOf(initialDraftSession?.receiveImmediately ?: defaultReceiveImmediately)
    }
    var supplier by remember(initialDraftSession, initialSupplier, resolvedSupplierOptions) {
        mutableStateOf(
            initialDraftSession?.supplier?.takeIf { it.isNotBlank() && it != "-" }
                ?: initialSupplier?.takeIf { it.isNotBlank() && it != "-" }
                ?: resolvedSupplierOptions.firstOrNull().orEmpty()
        )
    }
    var warehouse by remember(initialDraftSession, warehouseOptions) {
        mutableStateOf(
            initialDraftSession?.warehouse?.takeIf { it.isNotBlank() && (warehouseOptions.isEmpty() || it in warehouseOptions) }
                ?: warehouseOptions.firstOrNull().orEmpty()
        )
    }
    var paymentMethod by remember(initialDraftSession) {
        mutableStateOf(initialDraftSession?.paymentMethod?.ifBlank { "Tunai" } ?: "Tunai")
    }
    var assignedBuyer by remember(initialDraftSession, buyerOptions) {
        mutableStateOf(
            initialDraftSession?.assignedBuyer?.takeIf { it.isNotBlank() && it in buyerOptions }
                ?: buyerOptions.first()
        )
    }
    var eta by remember(initialDraftSession) {
        mutableStateOf(initialDraftSession?.eta?.ifBlank { "27 Des 2026" } ?: "27 Des 2026")
    }
    var notes by remember(initialDraftSession) { mutableStateOf(initialDraftSession?.notes.orEmpty()) }

    // Bagian tambahan dapat dilipat
    var noFaktur by remember(initialDraftSession) { mutableStateOf(initialDraftSession?.noFaktur.orEmpty()) }
    var potonganText by remember(initialDraftSession) { mutableStateOf(initialDraftSession?.potonganText.orEmpty()) }
    var biayaLainText by remember(initialDraftSession) { mutableStateOf(initialDraftSession?.biayaLainText.orEmpty()) }
    var jmlBayarText by remember(initialDraftSession) { mutableStateOf(initialDraftSession?.jmlBayarText.orEmpty()) }
    var jmlCicilanText by remember(initialDraftSession) { mutableStateOf(initialDraftSession?.jmlCicilanText.orEmpty()) }
    var dueDateIso by remember(initialDraftSession) { mutableStateOf(initialDraftSession?.dueDateIso.orEmpty()) }
    var openPdfAfterSave by remember(initialDraftSession) { mutableStateOf(initialDraftSession?.openPdfAfterSave ?: true) }

    // Input produk massal: Filter Instan + Multi-Pilih Master + Barcode Scanner (TANPA dropdown barang)
    var showCatalogFilterDialog by remember { mutableStateOf(false) }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var scanNotice by remember { mutableStateOf<String?>(null) }

    val draftLines = remember(initialDraftSession, initialItems) {
        mutableStateMapOf<String, Int>().apply {
            val sourceMap = initialDraftSession?.draftLines?.ifEmpty { initialItems } ?: initialItems
            sourceMap.forEach { (name, qty) ->
                if (name.isNotBlank() && qty > 0) put(name, qty)
            }
        }
    }
    val lineNotes = remember(initialLineNotes, initialDraftSession) {
        mutableStateMapOf<String, String>().apply {
            initialLineNotes.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
        }
    }
    var noteEditingItemName by remember { mutableStateOf<String?>(null) }
    var suggestions by remember { mutableStateOf<List<LowStockSuggestionRow>>(emptyList()) }
    var showSuggestionsPanel by remember { mutableStateOf(false) }
    var isSuggestionsLoading by remember { mutableStateOf(false) }
    val checkedSuggestions = remember { mutableStateMapOf<String, Boolean>() }

    val itemByName = remember(catalogItems) { catalogItems.associateBy { it.name } }
    val computedSubtotal = draftLines.entries.sumOf { (name, qty) ->
        val cost = itemByName[name]?.cost ?: 0L
        cost * qty
    }
    var manualTotalText by remember(initialDraftSession) { mutableStateOf(initialDraftSession?.manualTotalText.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val buildSessionSnapshot: () -> ActivePurchaseDraftSession = {
        ActivePurchaseDraftSession(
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
            draftLines = draftLines.toMap()
        )
    }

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
        dueDateIso.isNotBlank()
    ).count { it }

    val draftLinesSnapshot = draftLines.toMap()
    val lineNotesSnapshot = lineNotes.toMap()
    LaunchedEffect(
        receiveImmediately, supplier, warehouse, paymentMethod, assignedBuyer, eta,
        notes, noFaktur, potonganText, biayaLainText, jmlBayarText, jmlCicilanText,
        dueDateIso, manualTotalText, openPdfAfterSave, draftLinesSnapshot, lineNotesSnapshot
    ) {
        val dirty = draftLinesSnapshot.isNotEmpty() ||
            lineNotesSnapshot.isNotEmpty() ||
            noFaktur.isNotBlank() ||
            notes.isNotBlank() ||
            manualTotalText.isNotBlank() ||
            potonganText.isNotBlank() ||
            biayaLainText.isNotBlank() ||
            jmlBayarText.isNotBlank()
        onDraftChanged?.invoke(buildSessionSnapshot(), lineNotesSnapshot, dirty)
    }

    noteEditingItemName?.let { targetItemName ->
        val matchedItem = itemByName[targetItemName]
        LineNoteMicroSheet(
            itemTitle = targetItemName,
            subtitle = matchedItem?.let { "SKU ${it.sku} • Qty ${draftLines[targetItemName] ?: 0} ${it.unit}" }
                ?: "Qty ${draftLines[targetItemName] ?: 0}",
            initialNote = lineNotes[targetItemName].orEmpty(),
            placeholder = "Catatan baris item (promo, expired, kemasan)...",
            quickPresets = listOf("Harga promo pemasok", "Cek tanggal kadaluarsa", "Kemasan karton", "Prioritas kirim"),
            onSave = { savedNote ->
                if (savedNote.isBlank()) lineNotes.remove(targetItemName) else lineNotes[targetItemName] = savedNote
                noteEditingItemName = null
            },
            onDismiss = { noteEditingItemName = null }
        )
    }

    if (showCatalogFilterDialog) {
        PurchaseCatalogFilterDialog(
            catalogItems = catalogItems,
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
                val matched = catalogItems.firstOrNull {
                    it.sku.equals(code, true) || it.id.equals(code, true)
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

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (receiveImmediately) "Pembelian Langsung (GRN)" else "Buat Rencana PO",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (receiveImmediately) {
                        "Lewati tahap PO — langsung terima barang, tambah stok & catat faktur."
                    } else {
                        "Susun daftar belanja & estimasi biaya; terima barang nanti."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onOpenAiReceipt != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.navPillActiveBg.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, alias.brandForeground1.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(FluentTheme.controls.button.height)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button, onClick = onOpenAiReceipt)
                        .semantics { contentDescription = "Scan foto struk AI" }
                        .testTag("new_po_open_ai_receipt")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        FluentIcon(
                            resId = FluentIcons.Sparkle,
                            contentDescription = null,
                            tint = alias.brandForeground1,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        // Toggle 2-Alur Pembelian: Rencana PO vs Beli Langsung (GRN)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FluentFilterChip(
                label = "Rencana PO",
                selected = !receiveImmediately,
                onClick = { receiveImmediately = false },
                modifier = Modifier
                    .weight(1f)
                    .testTag("purchase_mode_po")
            )
            FluentFilterChip(
                label = "Beli Langsung (GRN)",
                selected = receiveImmediately,
                onClick = { receiveImmediately = true },
                modifier = Modifier
                    .weight(1f)
                    .testTag("purchase_mode_direct")
            )
        }

        if (errorMsg != null) {
            FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
        }
        if (scanNotice != null) {
            FluentInfoBar(scanNotice.orEmpty(), InfoBarSeverity.INFO, onDismiss = { scanNotice = null })
        }

        FluentFormSection(title = "Pemasok, Gudang & Tujuan") {
            FluentFieldLabel("Pemasok", required = true)
            FluentDropdownChip(
                selectedLabel = supplier.ifBlank { "Pilih Pemasok" },
                options = resolvedSupplierOptions,
                onSelect = { supplier = it },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Gudang Tujuan")
                    if (warehouseOptions.isNotEmpty()) {
                        FluentDropdownChip(
                            selectedLabel = warehouse.ifBlank { warehouseOptions.first() },
                            options = warehouseOptions,
                            onSelect = { warehouse = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        FluentTextBox(
                            value = warehouse,
                            onValueChange = { warehouse = it },
                            placeholder = "Default server"
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Cara Bayar")
                    val paymentTermOptions = remember(paymentMethod) {
                        val base = MasterLookupStore.current.enums.purchaseTerms
                            .ifEmpty { listOf("Tunai", "Tempo 7 Hari", "Tempo 14 Hari", "Tempo 30 Hari", "Kredit") }
                        if (paymentMethod.isNotBlank() && base.none { it.equals(paymentMethod, ignoreCase = true) }) {
                            listOf(paymentMethod) + base
                        } else {
                            base
                        }
                    }
                    FluentDropdownChip(
                        selectedLabel = paymentMethod,
                        options = paymentTermOptions,
                        onSelect = { paymentMethod = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            if (!receiveImmediately) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1.15f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Petugas Belanja")
                        FluentDropdownChip(
                            selectedLabel = assignedBuyer,
                            options = buyerOptions,
                            onSelect = { assignedBuyer = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Column(modifier = Modifier.weight(0.85f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel("Target ETA")
                        FluentTextBox(
                            value = eta,
                            onValueChange = { eta = it },
                            placeholder = "27 Des 2026"
                        )
                    }
                }
            }
        }

        FluentFormSection(
            title = "${if (receiveImmediately) "Daftar Barang Dibeli" else "Daftar Belanja PO"} (${draftLines.size})"
        ) {
            // Aksi cepat massal TANPA dropdown: Filter & Masukkan + Pilih di Master + Scan Barcode
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentPrimaryButton(
                    text = "Filter & Isi",
                    leadingIcon = FluentIcons.Filter,
                    onClick = { showCatalogFilterDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("new_po_open_filter_dialog_btn")
                )
                if (onPickFromMaster != null) {
                    FluentSecondaryButton(
                        text = "Pilih Master",
                        leadingIcon = FluentIcons.BoxRegular,
                        onClick = { onPickFromMaster(buildSessionSnapshot()) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("new_po_pick_from_master_btn")
                    )
                }
                FluentCompactIconButton(
                    iconRes = FluentIcons.BarcodeScanner,
                    contentDesc = "Pindai barcode barang",
                    onClick = { showBarcodeScanner = true },
                    modifier = Modifier.testTag("new_po_scan_barcode_button")
                )
            }
            if (onFetchLowStockSuggestions != null) {
                FluentSecondaryButton(
                    text = if (isSuggestionsLoading) "Memuat Saran Stok..." else "Saran Stok Menipis",
                    leadingIcon = FluentIcons.WarningFilled,
                    enabled = !isSuggestionsLoading,
                    onClick = {
                        scope.launch {
                            isSuggestionsLoading = true
                            showSuggestionsPanel = true
                            val serverList = onFetchLowStockSuggestions(supplier)
                            suggestions = if (serverList.isNotEmpty()) {
                                serverList
                            } else {
                                catalogItems
                                    .filter { com.example.data.StockPolicy.isNeedsReorder(it) }
                                    .take(20)
                                    .map { item ->
                                        LowStockSuggestionRow(
                                            kodeBarang = item.id,
                                            namaBarang = item.name,
                                            satuan = item.unit,
                                            stokAkhir = item.stock,
                                            stokMin = item.minStock,
                                            suggestedQty = com.example.data.StockPolicy.suggestedReorderQty(item),
                                            hargaBeli = item.cost,
                                            pemasok = item.supplier
                                        )
                                    }
                            }
                            checkedSuggestions.clear()
                            suggestions.forEach { checkedSuggestions[it.kodeBarang] = true }
                            isSuggestionsLoading = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("new_po_low_stock_button")
                )
            }
            if (showSuggestionsPanel) {
                HorizontalDivider(color = colors.dividerColor)
                when {
                    isSuggestionsLoading -> Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                    suggestions.isEmpty() -> Text(
                        text = "Semua stok barang untuk pemasok ini masih di atas batas minimum.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> {
                        Text(
                            text = "Saran Reorder (${suggestions.size} barang):",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = alias.brandForeground1
                        )
                        suggestions.take(12).forEach { s ->
                            val isChecked = checkedSuggestions[s.kodeBarang] == true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(role = Role.Checkbox) { checkedSuggestions[s.kodeBarang] = !isChecked }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FluentCheckBox(
                                    checked = isChecked,
                                    onCheckedChange = { checkedSuggestions[s.kodeBarang] = it },
                                    contentDesc = "Pilih saran ${s.namaBarang}"
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = s.namaBarang,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Stok ${s.stokAkhir} / Min ${s.stokMin} • Saran +${s.suggestedQty} ${s.satuan}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        val pickedSug = suggestions.filter { checkedSuggestions[it.kodeBarang] == true }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            FluentSecondaryButton(
                                text = "Tutup Saran",
                                onClick = { showSuggestionsPanel = false },
                                modifier = Modifier.weight(0.9f)
                            )
                            FluentPrimaryButton(
                                text = "Masukkan (${pickedSug.size})",
                                enabled = pickedSug.isNotEmpty(),
                                onClick = {
                                    pickedSug.forEach { s ->
                                        draftLines[s.namaBarang] = (draftLines[s.namaBarang] ?: 0) + s.suggestedQty
                                    }
                                    showSuggestionsPanel = false
                                },
                                modifier = Modifier.weight(1.2f)
                            )
                        }
                    }
                }
            }
            if (draftLines.isEmpty()) {
                Text(
                    text = "Belum ada barang. Gunakan Filter & Isi atau Pilih Master untuk menambah banyak produk sekaligus.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            } else {
                HorizontalDivider(color = colors.dividerColor)
                draftLines.entries.toList().forEachIndexed { idx, (name, qty) ->
                    if (idx > 0) HorizontalDivider(color = alias.neutralStroke2)
                    val unitCost = itemByName[name]?.cost?.takeIf { it > 0L }
                    val lineSub = unitCost?.let { it * qty }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { draftLines.remove(name) }) {
                                FluentIcon(
                                    resId = FluentIcons.Delete,
                                    contentDescription = "Hapus $name",
                                    tint = colors.roseText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FluentStepper(
                                    value = qty,
                                    onValueChange = { nextQty ->
                                        if (nextQty <= 0) {
                                            draftLines.remove(name)
                                            lineNotes.remove(name)
                                        } else {
                                            draftLines[name] = nextQty
                                        }
                                    },
                                    min = 0,
                                    max = 999
                                )
                                val itemNote = lineNotes[name].orEmpty()
                                Surface(
                                    onClick = { noteEditingItemName = name },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (itemNote.isNotBlank()) alias.brandBackground2.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (itemNote.isNotBlank()) alias.brandForeground1.copy(alpha = 0.5f) else colors.cardBorder
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("po_line_note_btn_$idx")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        FluentIcon(
                                            resId = FluentIcons.Edit,
                                            contentDescription = "Catatan $name",
                                            tint = if (itemNote.isNotBlank()) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = if (itemNote.isNotBlank()) "Catatan*" else "Catatan",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (itemNote.isNotBlank()) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (lineSub != null) FormatUtils.formatRupiah(lineSub) else "—",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = alias.neutralForeground1
                                )
                                Text(
                                    text = if (unitCost != null) "$qty × ${FormatUtils.formatRupiah(unitCost)}" else "$qty × —",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        lineNotes[name]?.takeIf { it.isNotBlank() }?.let { notePreview ->
                            Text(
                                text = "Catatan: $notePreview",
                                style = MaterialTheme.typography.labelSmall,
                                color = alias.brandForeground1,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        FluentCollapsibleSection(
            title = "Faktur, Potongan, Biaya & Cicilan",
            summaryBadge = if (optionalFilledCount > 0) "$optionalFilledCount terisi" else "Opsional"
        ) {
            FluentFieldLabel("No. Faktur / Surat Jalan")
            FluentTextBox(
                value = noFaktur,
                onValueChange = { noFaktur = it },
                placeholder = "Otomatis jika dikosongkan"
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Potongan (Rp)")
                    FluentTextBox(
                        value = potonganText,
                        onValueChange = { if (it.all(Char::isDigit)) potonganText = it },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Biaya Lain (Rp)")
                    FluentTextBox(
                        value = biayaLainText,
                        onValueChange = { if (it.all(Char::isDigit)) biayaLainText = it },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Bayar / DP (Rp)")
                    FluentTextBox(
                        value = jmlBayarText,
                        onValueChange = { if (it.all(Char::isDigit)) jmlBayarText = it },
                        placeholder = "Auto sesuai cara bayar",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Column(modifier = Modifier.weight(0.75f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Jml Cicilan")
                    FluentTextBox(
                        value = jmlCicilanText,
                        onValueChange = { if (it.all(Char::isDigit)) jmlCicilanText = it },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            }
            FluentFieldLabel("Jatuh Tempo (YYYY-MM-DD)")
            FluentTextBox(
                value = dueDateIso,
                onValueChange = { dueDateIso = it },
                placeholder = "Otomatis sesuai termin bayar",
                leadingIcon = FluentIcons.Calendar
            )
        }

        FluentFormSection(title = if (receiveImmediately) "Nilai Pembelian & Catatan" else "Anggaran PO & Catatan") {
            FluentFieldLabel(if (receiveImmediately) "Subtotal / Total Pembelian (Rp)" else "Estimasi Anggaran PO (Rp)", required = true)
            FluentTextBox(
                value = manualTotalText,
                onValueChange = { if (it.all(Char::isDigit)) manualTotalText = it },
                placeholder = if (computedSubtotal > 0L) "Otomatis: ${FormatUtils.formatRupiah(computedSubtotal)}" else "Contoh: 5000000",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.testTag("new_po_total_input")
            )
            if (potonganVal > 0L || biayaLainVal > 0L || grandTotal > 0L) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = if (receiveImmediately) "Total Akhir Faktur" else "Total Anggaran Bersih",
                        style = MaterialTheme.typography.labelMedium,
                        color = alias.neutralForeground2
                    )
                    Text(
                        text = FormatUtils.formatRupiah(grandTotal),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = alias.brandForeground1
                    )
                }
            }
            FluentFieldLabel("Catatan")
            FluentTextBox(
                value = notes,
                onValueChange = { notes = it },
                placeholder = if (receiveImmediately) "Catatan penerimaan / promo pemasok..." else "Instruksi belanja untuk petugas..."
            )
            if (!receiveImmediately) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Checkbox) { openPdfAfterSave = !openPdfAfterSave },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FluentCheckBox(
                        checked = openPdfAfterSave,
                        onCheckedChange = { openPdfAfterSave = it },
                        contentDesc = "Buka pratinjau PDF PO setelah simpan"
                    )
                    Text(
                        text = "Langsung buka pratinjau PDF PO untuk cetak / bagikan",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(0.9f))
            FluentPrimaryButton(
                text = if (receiveImmediately) "Simpan Beli Langsung" else "Simpan Rencana PO",
                leadingIcon = FluentIcons.Save,
                onClick = {
                    val cleanDue = dueDateIso.trim()
                    when {
                        grandTotal <= 0L -> errorMsg = "Tambahkan item atau isi total nilai lebih dari Rp 0."
                        cleanDue.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanDue) ->
                            errorMsg = "Format Jatuh Tempo tidak valid. Gunakan YYYY-MM-DD."
                        else -> {
                            val summary = draftLines.entries.joinToString("||") { (name, qty) ->
                                val unitCost = itemByName[name]?.cost?.takeIf { it > 0L }
                                TransactionLineItem.encode(
                                    qty = qty,
                                    name = name,
                                    unitPrice = unitCost,
                                    lineTotal = unitCost?.let { it * qty }
                                )
                            }
                            val buyer = assignedBuyer.takeUnless { it == "Tanpa petugas khusus" }.orEmpty()
                            val lineNotesSummary = lineNotes.entries
                                .filter { (k, v) -> k in draftLines && v.isNotBlank() }
                                .joinToString("; ") { (k, v) -> "$k: $v" }
                            val mergedNotes = listOf(notes.trim(), lineNotesSummary.takeIf { it.isNotBlank() }?.let { "Catatan Item: $it" }.orEmpty())
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                            onCreate(
                                NewPurchaseSubmission(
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
                                    openPdfAfterSave = !receiveImmediately && openPdfAfterSave
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.weight(1.3f).testTag("new_po_submit_button")
            )
        }
    }
}


