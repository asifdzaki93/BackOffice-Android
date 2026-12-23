package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BackOfficeRepository
import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.api.BatchPayItem
import com.example.data.api.LowStockSuggestionRow
import com.example.data.api.SupplierOpenPayableRow
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentRose
import com.example.ui.theme.FluentTheme
import kotlinx.coroutines.launch

@Composable
fun InstallmentPaymentSheet(
    title: String,
    docNumber: String,
    partyName: String,
    remainingAmount: Long,
    onCancel: () -> Unit,
    onSubmit: (amount: Long, method: String, notes: String, potongan: Long, denda: Long) -> Unit
) {
    val alias = FluentTheme.alias
    var amountText by remember(remainingAmount) { mutableStateOf(remainingAmount.toString()) }
    var method by remember { mutableStateOf("Transfer") }
    var notes by remember { mutableStateOf("") }
    var potonganText by remember { mutableStateOf("") }
    var dendaText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val amountVal = amountText.toLongOrNull() ?: 0L
    val potonganVal = potonganText.toLongOrNull() ?: 0L
    val dendaVal = dendaText.toLongOrNull() ?: 0L
    val extraBadge = buildList {
        if (potonganVal > 0L) add("Potongan")
        if (dendaVal > 0L) add("Denda")
    }.joinToString(" + ").ifBlank { null }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("$docNumber • $partyName", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        FluentInfoBar(
            message = "Sisa saldo saat ini: ${FormatUtils.formatRupiah(remainingAmount)}",
            severity = InfoBarSeverity.INFO
        )

        if (errorMsg != null) {
            FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
        }

        FluentFormSection(title = "Rincian Pembayaran") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentFilterChip(
                    label = "Bayar Penuh",
                    selected = amountText.toLongOrNull() == remainingAmount,
                    onClick = { amountText = remainingAmount.toString() },
                    modifier = Modifier.weight(1f)
                )
                val half = (remainingAmount / 2L).coerceAtLeast(1L)
                FluentFilterChip(
                    label = "Bayar 50%",
                    selected = amountText.toLongOrNull() == half,
                    onClick = { amountText = half.toString() },
                    modifier = Modifier.weight(1f)
                )
            }

            FluentFieldLabel("Nominal Bayar (Rp)", required = true)
            FluentTextBox(
                value = amountText,
                onValueChange = { if (it.all(Char::isDigit)) amountText = it },
                placeholder = "Masukkan nominal",
                leadingIcon = FluentIcons.Money,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.testTag("installment_amount_input")
            )

            FluentFieldLabel("Metode Pembayaran")
            FluentDropdownChip(
                selectedLabel = method,
                options = listOf("Transfer", "Tunai", "QRIS", "Debit", "Giro"),
                onSelect = { method = it },
                modifier = Modifier.fillMaxWidth()
            )

            FluentFieldLabel("Catatan Pembayaran")
            FluentTextBox(
                value = notes,
                onValueChange = { notes = it },
                placeholder = "Contoh: Transfer BCA tahap 2 / kwitansi..."
            )
        }

        FluentCollapsibleSection(
            title = "Potongan & Denda (Opsional)",
            summaryBadge = extraBadge
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Potongan (Rp)")
                    FluentTextBox(
                        value = potonganText,
                        onValueChange = { if (it.all(Char::isDigit)) potonganText = it },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.testTag("installment_discount_input")
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Denda (Rp)")
                    FluentTextBox(
                        value = dendaText,
                        onValueChange = { if (it.all(Char::isDigit)) dendaText = it },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.testTag("installment_penalty_input")
                    )
                }
            }
            val netCash = (amountVal + dendaVal).coerceAtLeast(0L)
            val estRemaining = (remainingAmount - (amountVal + potonganVal)).coerceAtLeast(0L)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total Kas (+Denda)", style = MaterialTheme.typography.labelSmall, color = alias.neutralForeground2)
                Text(FormatUtils.formatRupiah(netCash), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Est. Sisa Setelah Bayar", style = MaterialTheme.typography.labelSmall, color = alias.neutralForeground2)
                Text(FormatUtils.formatRupiah(estRemaining), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = alias.brandForeground1)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Simpan Cicilan",
                leadingIcon = FluentIcons.Save,
                containerColor = FluentEmerald,
                onClick = {
                    if (amountVal <= 0L && potonganVal <= 0L) {
                        errorMsg = "Nominal pembayaran harus lebih dari Rp 0."
                    } else {
                        onSubmit(amountVal, method, notes, potonganVal, dendaVal)
                    }
                },
                modifier = Modifier.weight(1.2f).testTag("installment_submit_button")
            )
        }
    }
}

@Composable
fun TransactionReturnSheet(
    isSaleReturn: Boolean,
    docNumber: String,
    partyName: String,
    rawItems: List<String>,
    catalogItems: List<MasterItemEntity>,
    onCancel: () -> Unit,
    onSubmit: (returnedQtys: Map<String, Int>, totalReturn: Long, reason: String) -> Unit
) {
    val colors = FluentTheme.colors
    val parsedLines = remember(rawItems) {
        rawItems.map { BackOfficeRepository.parseQtyAndName(it) ?: (1 to it) }
    }
    val qtyMap = remember(rawItems) {
        mutableStateMapOf<String, Int>().apply {
            parsedLines.forEach { (qty, name) ->
                put(name, (get(name) ?: 0) + qty.coerceAtMost(1))
            }
        }
    }
    val maxQtyByName = remember(parsedLines) {
        parsedLines.groupBy { it.second }.mapValues { entry -> entry.value.sumOf { it.first } }
    }
    val unitPriceByName = remember(catalogItems, isSaleReturn) {
        catalogItems.associate { item ->
            item.name.lowercase() to if (isSaleReturn) item.price else item.cost
        }
    }

    val estimatedTotal = qtyMap.entries.sumOf { (name, qty) ->
        val unitVal = unitPriceByName.entries.firstOrNull { (k, _) ->
            k == name.lowercase() || k.contains(name.lowercase()) || name.lowercase().contains(k)
        }?.value ?: 15_000L
        unitVal * qty
    }

    var reason by remember { mutableStateOf(if (isSaleReturn) "Barang rusak / tukar item" else "Barang cacat / kadaluarsa dekat") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (isSaleReturn) "Buat Retur Penjualan" else "Buat Retur Pembelian",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Ref: $docNumber • $partyName",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        FluentInfoBar(
            message = if (isSaleReturn) {
                "Stok barang yang diretur akan otomatis dikembalikan (+Stok) ke katalog."
            } else {
                "Stok barang yang diretur ke pemasok akan otomatis dikurangi (-Stok) dari katalog."
            },
            severity = InfoBarSeverity.INFO
        )

        if (errorMsg != null) {
            FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
        }

        FluentFormSection(title = "Pilih Jumlah Barang Diretur") {
            maxQtyByName.entries.forEachIndexed { idx, (itemName, maxQty) ->
                if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                val currentQty = qtyMap[itemName] ?: 0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = itemName,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Maks: $maxQty unit",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FluentStepper(
                        value = currentQty,
                        onValueChange = { qtyMap[itemName] = it },
                        min = 0,
                        max = maxQty
                    )
                }
            }
        }

        FluentFormSection {
            FluentFieldLabel("Alasan Retur", required = true)
            FluentTextBox(
                value = reason,
                onValueChange = { reason = it },
                placeholder = "Tulis alasan retur..."
            )
            HorizontalDivider(color = colors.dividerColor)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Estimasi Nilai Retur", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(FormatUtils.formatRupiah(estimatedTotal), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.roseText)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Proses Retur",
                leadingIcon = FluentIcons.ArrowReset,
                containerColor = FluentRose,
                onClick = {
                    val selected = qtyMap.filterValues { it > 0 }
                    if (selected.isEmpty()) {
                        errorMsg = "Pilih minimal 1 barang dengan jumlah > 0."
                    } else {
                        onSubmit(selected, estimatedTotal, reason)
                    }
                },
                modifier = Modifier.weight(1.2f).testTag("return_submit_button")
            )
        }
    }
}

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
    onFetchLowStockSuggestions: (suspend (String?) -> List<LowStockSuggestionRow>)? = null,
    onCancel: () -> Unit,
    onCreate: (NewPurchaseSubmission) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val scope = rememberCoroutineScope()

    val warehouseOptions = remember {
        com.example.data.api.MasterLookupStore.current.warehouses.allNames()
            .ifEmpty { listOf("Gudang Utama", "Gudang Barat", "Gudang Dingin", "Toko Depan") }
    }
    val buyerOptions = remember(employeeOptions) {
        listOf("Tanpa petugas khusus") + employeeOptions.filter { it.isNotBlank() }.distinct()
    }
    val resolvedSupplierOptions = remember(supplierOptions, initialSupplier) {
        (listOfNotNull(initialSupplier?.takeIf { it.isNotBlank() && it != "-" }) + supplierOptions)
            .filter { it.isNotBlank() }
            .distinct()
    }

    var receiveImmediately by remember(defaultReceiveImmediately) { mutableStateOf(defaultReceiveImmediately) } // false = Rencana PO, true = Beli Langsung (GRN)
    var supplier by remember(initialSupplier, resolvedSupplierOptions) {
        mutableStateOf(
            initialSupplier?.takeIf { it.isNotBlank() && it != "-" }
                ?: resolvedSupplierOptions.firstOrNull().orEmpty()
        )
    }
    var warehouse by remember(warehouseOptions) { mutableStateOf(warehouseOptions.first()) }
    var paymentMethod by remember { mutableStateOf("Tempo 14 Hari") }
    var assignedBuyer by remember(buyerOptions) { mutableStateOf(buyerOptions.first()) }
    var eta by remember { mutableStateOf("27 Des 2026") }
    var notes by remember { mutableStateOf("") }

    // Bagian tambahan dapat dilipat
    var noFaktur by remember { mutableStateOf("") }
    var potonganText by remember { mutableStateOf("") }
    var biayaLainText by remember { mutableStateOf("") }
    var jmlBayarText by remember { mutableStateOf("") }
    var jmlCicilanText by remember { mutableStateOf("") }
    var dueDateIso by remember { mutableStateOf("") }
    var openPdfAfterSave by remember { mutableStateOf(true) }

    // Picker item + barcode scanner
    var itemSearchQuery by remember { mutableStateOf("") }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var scanNotice by remember { mutableStateOf<String?>(null) }

    val filteredCatalog = remember(catalogItems, itemSearchQuery) {
        val q = itemSearchQuery.trim().lowercase()
        if (q.isEmpty()) catalogItems
        else catalogItems.filter {
            it.name.lowercase().contains(q) || it.id.lowercase().contains(q) || it.sku.lowercase().contains(q)
        }
    }
    val availableNames = remember(filteredCatalog) {
        filteredCatalog.map { it.name }.ifEmpty { listOf("Belum ada barang") }
    }
    var pickedItemName by remember(availableNames) { mutableStateOf(availableNames.first()) }
    var pickedQty by remember { mutableStateOf(10) }
    val draftLines = remember(initialItems) {
        mutableStateMapOf<String, Int>().apply {
            initialItems.forEach { (name, qty) ->
                if (name.isNotBlank() && qty > 0) put(name, qty)
            }
        }
    }
    var suggestions by remember { mutableStateOf<List<LowStockSuggestionRow>>(emptyList()) }
    var showSuggestionsPanel by remember { mutableStateOf(false) }
    var isSuggestionsLoading by remember { mutableStateOf(false) }
    val checkedSuggestions = remember { mutableStateMapOf<String, Boolean>() }

    val computedSubtotal = draftLines.entries.sumOf { (name, qty) ->
        val cost = catalogItems.firstOrNull { it.name == name }?.cost ?: 20_000L
        cost * qty
    }
    var manualTotalText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
                    pickedItemName = matched.name
                    scanNotice = "+1 ${matched.name} ditambahkan ke daftar."
                } else {
                    itemSearchQuery = code
                    scanNotice = "Kode '$code' tidak ditemukan di katalog lokal."
                }
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (receiveImmediately) "Pembelian Langsung (GRN)" else "Buat Rencana PO",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (receiveImmediately) {
                    "Lewati tahap PO — langsung terima barang, tambah stok & catat faktur."
                } else {
                    "Buat daftar belanja & anggaran untuk petugas; verifikasi & terima barang nanti."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
                    FluentDropdownChip(
                        selectedLabel = warehouse,
                        options = warehouseOptions,
                        onSelect = { warehouse = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Cara Bayar")
                    FluentDropdownChip(
                        selectedLabel = paymentMethod,
                        options = listOf("Cash", "Tempo 7 Hari", "Tempo 14 Hari", "Tempo 30 Hari", "Transfer"),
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

        FluentFormSection(title = if (receiveImmediately) "Daftar Barang Dibeli" else "Daftar Belanja PO") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentTextBox(
                    value = itemSearchQuery,
                    onValueChange = { itemSearchQuery = it },
                    placeholder = "Cari barang atau barcode...",
                    leadingIcon = FluentIcons.Search,
                    modifier = Modifier.weight(1f)
                )
                FluentCompactIconButton(
                    iconRes = FluentIcons.BarcodeScanner,
                    contentDesc = "Pindai barcode barang",
                    onClick = { showBarcodeScanner = true },
                    modifier = Modifier.testTag("new_po_scan_barcode_button")
                )
            }
            FluentDropdownChip(
                selectedLabel = pickedItemName,
                options = availableNames.take(40),
                onSelect = { pickedItemName = it },
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentStepper(value = pickedQty, onValueChange = { pickedQty = it }, min = 1, max = 500)
                FluentSecondaryButton(
                    text = "Tambah Item",
                    leadingIcon = FluentIcons.Add,
                    onClick = {
                        draftLines[pickedItemName] = (draftLines[pickedItemName] ?: 0) + pickedQty
                    },
                    modifier = Modifier.weight(1f)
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
            if (draftLines.isNotEmpty()) {
                HorizontalDivider(color = colors.dividerColor)
                draftLines.entries.forEach { (name, qty) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${qty}x $name", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(
                            text = "Hapus",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.roseText,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { draftLines.remove(name) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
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
                            val summary = draftLines.entries.joinToString("||") { "${it.value}x ${it.key}" }
                            val buyer = assignedBuyer.takeUnless { it == "Tanpa petugas khusus" }.orEmpty()
                            onCreate(
                                NewPurchaseSubmission(
                                    supplier = supplier,
                                    warehouse = warehouse,
                                    paymentMethod = paymentMethod,
                                    eta = eta,
                                    notes = notes,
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

@Composable
fun SupplierSettlementSheet(
    purchaseOrders: List<PurchaseOrderEntity>,
    supplierOptions: List<String> = emptyList(),
    isBusy: Boolean = false,
    onFetchServerPayables: (suspend (String) -> List<SupplierOpenPayableRow>?)? = null,
    onSubmitServerBatch: ((supplierName: String, items: List<BatchPayItem>, method: String, notes: String) -> Unit)? = null,
    onCancel: () -> Unit,
    onSubmit: (allocations: Map<PurchaseOrderEntity, Long>, method: String, notes: String) -> Unit
) {
    val colors = FluentTheme.colors
    val openPayables = remember(purchaseOrders) {
        purchaseOrders.filter { it.status == "Diterima" && it.remainingDebt > 0L }
    }
    val suppliersWithDebt = remember(openPayables, supplierOptions) {
        (openPayables.map { it.supplier } + supplierOptions).filter { it.isNotBlank() }.distinct().sorted()
    }
    var selectedSupplier by remember(suppliersWithDebt) {
        mutableStateOf(openPayables.firstOrNull()?.supplier ?: suppliersWithDebt.firstOrNull().orEmpty())
    }
    var serverPayables by remember { mutableStateOf<List<SupplierOpenPayableRow>?>(null) }
    var isLoadingServer by remember { mutableStateOf(false) }

    LaunchedEffect(selectedSupplier) {
        if (selectedSupplier.isBlank() || onFetchServerPayables == null) {
            serverPayables = null
            return@LaunchedEffect
        }
        isLoadingServer = true
        serverPayables = onFetchServerPayables(selectedSupplier)
        isLoadingServer = false
    }

    val usingServer = !serverPayables.isNullOrEmpty()
    val supplierInvoices = remember(openPayables, selectedSupplier) {
        openPayables.filter { it.supplier == selectedSupplier }
    }
    val checkedMap = remember(selectedSupplier, supplierInvoices, serverPayables) {
        mutableStateMapOf<String, Boolean>().apply {
            if (!serverPayables.isNullOrEmpty()) {
                serverPayables!!.forEach { put("${it.notrans}#${it.setoranKe}", true) }
            } else {
                supplierInvoices.forEach { put(it.poNumber, true) }
            }
        }
    }
    var method by remember { mutableStateOf("Transfer") }
    var notes by remember { mutableStateOf("Pelunasan multi-faktur pemasok") }

    val selectedServerRows = if (usingServer) {
        serverPayables!!.filter { checkedMap["${it.notrans}#${it.setoranKe}"] == true }
    } else emptyList()
    val selectedLocalInvoices = if (!usingServer) {
        supplierInvoices.filter { checkedMap[it.poNumber] == true }
    } else emptyList()

    val selectedCount = if (usingServer) selectedServerRows.size else selectedLocalInvoices.size
    val totalSettlement = if (usingServer) {
        selectedServerRows.sumOf { it.sisa }
    } else {
        selectedLocalInvoices.sumOf { it.remainingDebt }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Pelunasan Pemasok (Multi-Faktur)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        if (suppliersWithDebt.isEmpty()) {
            FluentInfoBar("Seluruh faktur pemasok saat ini sudah lunas.", InfoBarSeverity.SUCCESS)
            FluentPrimaryButton("Tutup", onClick = onCancel, modifier = Modifier.fillMaxWidth())
        } else {
            FluentFormSection(title = if (usingServer) "Faktur Terbuka Server" else "Pilih Pemasok & Faktur Terbuka") {
                FluentFieldLabel("Pemasok")
                FluentDropdownChip(
                    selectedLabel = selectedSupplier,
                    options = suppliersWithDebt,
                    onSelect = { selectedSupplier = it },
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider(color = colors.dividerColor)
                when {
                    isLoadingServer -> Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                    usingServer -> {
                        serverPayables!!.forEachIndexed { idx, row ->
                            if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                            val key = "${row.notrans}#${row.setoranKe}"
                            val checked = checkedMap[key] == true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(role = Role.Checkbox) { checkedMap[key] = !checked }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FluentCheckBox(
                                    checked = checked,
                                    onCheckedChange = { checkedMap[key] = it },
                                    contentDesc = "Pilih ${row.notrans}"
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${row.notrans} (Setoran #${row.setoranKe})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "Tempo: ${FilterDateUtils.formatShortDate(row.tglSetor)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = FormatUtils.formatRupiah(row.sisa),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.roseText
                                )
                            }
                        }
                    }
                    supplierInvoices.isEmpty() -> Text(
                        text = "Tidak ada hutang terbuka untuk pemasok $selectedSupplier.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> {
                        val (checkedInvoices, uncheckedInvoices) = supplierInvoices.partition { checkedMap[it.poNumber] == true }
                        val orderedInvoices = checkedInvoices + uncheckedInvoices
                        orderedInvoices.forEachIndexed { idx, inv ->
                            if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                            val checked = checkedMap[inv.poNumber] == true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(role = Role.Checkbox) { checkedMap[inv.poNumber] = !checked }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FluentCheckBox(
                                    checked = checked,
                                    onCheckedChange = { checkedMap[inv.poNumber] = it },
                                    contentDesc = "Pilih ${inv.poNumber}"
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(inv.poNumber, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "Tempo: ${FilterDateUtils.formatShortDate(inv.dueDateIso)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = FormatUtils.formatRupiah(inv.remainingDebt),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.roseText
                                )
                            }
                        }
                    }
                }
            }

            FluentFormSection(title = "Detail Pelunasan") {
                FluentFieldLabel("Metode Pembayaran")
                FluentDropdownChip(
                    selectedLabel = method,
                    options = listOf("Transfer", "Tunai", "Bilyet Giro", "Debit"),
                    onSelect = { method = it },
                    modifier = Modifier.fillMaxWidth()
                )
                FluentFieldLabel("Catatan")
                FluentTextBox(value = notes, onValueChange = { notes = it }, placeholder = "Referensi bukti transfer...")
                HorizontalDivider(color = colors.dividerColor)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total Pelunasan ($selectedCount tagihan)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(FormatUtils.formatRupiah(totalSettlement), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.emeraldText)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = if (isBusy) "Memproses..." else "Lunasi ($selectedCount)",
                    leadingIcon = FluentIcons.CheckmarkCircleFilled,
                    enabled = selectedCount > 0 && !isBusy,
                    containerColor = FluentEmerald,
                    onClick = {
                        if (usingServer && onSubmitServerBatch != null) {
                            val keterangan = listOf(method, notes.trim()).filter { it.isNotBlank() }.joinToString(" - ")
                            val batch = selectedServerRows.map { r ->
                                BatchPayItem(
                                    notrans = r.notrans,
                                    setoranKe = r.setoranKe,
                                    jmlBayar = r.sisa.toDouble(),
                                    keterangan = keterangan
                                )
                            }
                            onSubmitServerBatch(selectedSupplier, batch, method, notes)
                        } else {
                            val allocations = selectedLocalInvoices.associateWith { it.remainingDebt }
                            onSubmit(allocations, method, notes)
                        }
                    },
                    modifier = Modifier.weight(1.2f).testTag("supplier_settlement_submit")
                )
            }
        }
    }
}

@Composable
fun NewBilyetGiroSheet(
    supplierOptions: List<String>,
    poNumbers: List<String>,
    onCancel: () -> Unit,
    onCreate: (
        giroNumber: String,
        bankName: String,
        supplier: String,
        refPoNumber: String,
        dueDateIso: String,
        amount: Long,
        notes: String
    ) -> Unit
) {
    var giroNumber by remember { mutableStateOf("BG-BCA-2026-") }
    var bankName by remember { mutableStateOf("Bank BCA") }
    var supplier by remember { mutableStateOf(supplierOptions.firstOrNull().orEmpty().ifBlank { "PT Sumber Pangan Jaya" }) }
    val poChoices = remember(poNumbers) { listOf("Tanpa Referensi PO") + poNumbers }
    var selectedRefPo by remember { mutableStateOf(poChoices.first()) }
    var dueDateIso by remember { mutableStateOf("2027-01-15") }
    var amountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Catat Bilyet Giro Baru", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        if (errorMsg != null) {
            FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
        }

        FluentFormSection(title = "Identitas Warkat Giro") {
            FluentFieldLabel("Nomor Bilyet Giro", required = true)
            FluentTextBox(
                value = giroNumber,
                onValueChange = { giroNumber = it },
                placeholder = "Contoh: BG-BCA-889105",
                modifier = Modifier.testTag("new_giro_number_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Bank Penerbit")
                    FluentDropdownChip(
                        selectedLabel = bankName,
                        options = listOf("Bank BCA", "Bank Mandiri", "Bank BRI", "Bank BNI", "CIMB Niaga"),
                        onSelect = { bankName = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Jatuh Tempo (YYYY-MM-DD)")
                    FluentTextBox(
                        value = dueDateIso,
                        onValueChange = { dueDateIso = it },
                        placeholder = "2027-01-15"
                    )
                }
            }
            FluentFieldLabel("Pemasok", required = true)
            FluentDropdownChip(
                selectedLabel = supplier,
                options = supplierOptions.ifEmpty { listOf("PT Sumber Pangan Jaya") },
                onSelect = { supplier = it },
                modifier = Modifier.fillMaxWidth()
            )
            FluentFieldLabel("Referensi PO / Pembelian")
            FluentDropdownChip(
                selectedLabel = selectedRefPo,
                options = poChoices,
                onSelect = { selectedRefPo = it },
                modifier = Modifier.fillMaxWidth()
            )
            FluentFieldLabel("Nominal Giro (Rp)", required = true)
            FluentTextBox(
                value = amountText,
                onValueChange = { if (it.all(Char::isDigit)) amountText = it },
                placeholder = "Contoh: 4500000",
                leadingIcon = FluentIcons.Money,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.testTag("new_giro_amount_input")
            )
            FluentFieldLabel("Catatan")
            FluentTextBox(value = notes, onValueChange = { notes = it }, placeholder = "Keterangan pencairan giro...")
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Simpan Giro",
                leadingIcon = FluentIcons.Save,
                onClick = {
                    val amt = amountText.toLongOrNull() ?: 0L
                    if (giroNumber.isBlank() || amt <= 0L) {
                        errorMsg = "Nomor Bilyet Giro dan nominal wajib diisi."
                    } else {
                        val refPo = if (selectedRefPo == "Tanpa Referensi PO") "" else selectedRefPo
                        onCreate(giroNumber, bankName, supplier, refPo, dueDateIso, amt, notes)
                    }
                },
                modifier = Modifier.weight(1.2f).testTag("new_giro_submit_button")
            )
        }
    }
}
