package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MasterItemEntity
import com.example.data.SupplierEntity
import com.example.data.api.ConsignmentReceiveItemRequest
import com.example.data.api.ConsignmentReceiveRequest
import com.example.data.api.ConsignmentReturnItemRequest
import com.example.data.api.ConsignmentReturnRequest
import com.example.data.api.ConsignmentRow
import com.example.data.api.ConsignmentSettlementHistoryRow
import com.example.data.api.MasterLookupStore
import com.example.ui.FormatUtils
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentFieldLabel
import com.example.ui.components.FluentFormSection
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentSubtleButton
import com.example.ui.components.FluentTextBox
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentTheme

private data class ReceiveDraftLine(
    val kodeBarang: String,
    val namaBarang: String,
    val qtyText: String = "1",
    val buyPriceText: String = "0",
    val sellPriceText: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConsignmentReceiveSheet(
    catalogItems: List<MasterItemEntity>,
    suppliers: List<SupplierEntity>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (ConsignmentReceiveRequest) -> Unit
) {
    val colors = FluentTheme.colors
    val supplierChoices = remember(suppliers) {
        suppliers.filter { it.isActive && it.id.isNotBlank() }
            .sortedBy { it.name.lowercase() }
            .map { "${it.id} • ${it.name}" }
    }
    var selectedSupplierLabel by remember(supplierChoices) {
        mutableStateOf(supplierChoices.firstOrNull().orEmpty())
    }
    val warehouseOptions = remember {
        MasterLookupStore.current.warehouses.allNames().filter { it.isNotBlank() }.distinct()
    }
    var selectedWarehouse by remember(warehouseOptions) {
        mutableStateOf(warehouseOptions.firstOrNull().orEmpty())
    }
    var searchQuery by remember { mutableStateOf("") }
    var keterangan by remember { mutableStateOf("") }
    var updateHarga by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val draftLines = remember { mutableStateListOf<ReceiveDraftLine>() }

    val matchingCatalog = remember(catalogItems, searchQuery) {
        val q = searchQuery.trim().lowercase()
        val base = if (q.isEmpty()) catalogItems else catalogItems.filter {
            it.name.lowercase().contains(q) || it.id.lowercase().contains(q) || it.sku.lowercase().contains(q)
        }
        base.take(25)
    }
    var pickedItemLabel by remember(matchingCatalog) {
        mutableStateOf(matchingCatalog.firstOrNull()?.let { "${it.id} • ${it.name}" }.orEmpty())
    }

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
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
                .testTag("consignment_receive_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Terima Konsinyasi (KN)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Menambah stok titipan tanpa membentuk hutang dagang.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FluentSubtleButton(text = "Tutup", onClick = onDismiss)
            }

            if (errorMsg != null) {
                FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
            }

            FluentFormSection(title = "Pemasok & Gudang") {
                FluentFieldLabel("Pemasok", required = true)
                if (supplierChoices.isNotEmpty()) {
                    FluentDropdownChip(
                        selectedLabel = selectedSupplierLabel.ifBlank { "Pilih pemasok" },
                        options = supplierChoices,
                        onSelect = { selectedSupplierLabel = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    FluentTextBox(
                        value = selectedSupplierLabel,
                        onValueChange = { selectedSupplierLabel = it },
                        placeholder = "Kode pemasok"
                    )
                }
                if (warehouseOptions.isNotEmpty()) {
                    FluentFieldLabel("Gudang Tujuan")
                    FluentDropdownChip(
                        selectedLabel = selectedWarehouse,
                        options = warehouseOptions,
                        onSelect = { selectedWarehouse = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Perbarui harga master sesuai input",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = updateHarga, onCheckedChange = { updateHarga = it })
                }
                FluentFieldLabel("Keterangan")
                FluentTextBox(
                    value = keterangan,
                    onValueChange = { keterangan = it },
                    placeholder = "Catatan penerimaan titipan..."
                )
            }

            FluentFormSection(title = "Tambah Barang Titipan") {
                FluentTextBox(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Cari kode atau nama barang...",
                    leadingIcon = FluentIcons.Search
                )
                if (matchingCatalog.isNotEmpty()) {
                    FluentDropdownChip(
                        selectedLabel = pickedItemLabel.ifBlank { "Pilih barang" },
                        options = matchingCatalog.map { "${it.id} • ${it.name}" },
                        onSelect = { pickedItemLabel = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                FluentSecondaryButton(
                    text = "Tambahkan ke Daftar",
                    leadingIcon = FluentIcons.Add,
                    enabled = pickedItemLabel.isNotBlank(),
                    onClick = {
                        val code = pickedItemLabel.substringBefore(" • ").trim()
                        val item = catalogItems.firstOrNull { it.id == code }
                        if (item != null && draftLines.none { it.kodeBarang == item.id }) {
                            draftLines.add(
                                ReceiveDraftLine(
                                    kodeBarang = item.id,
                                    namaBarang = item.name,
                                    qtyText = "1",
                                    buyPriceText = item.cost.takeIf { it > 0L }?.toString() ?: "0",
                                    sellPriceText = item.price.takeIf { it > 0L }?.toString().orEmpty()
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (draftLines.isNotEmpty()) {
                FluentFormSection(title = "Daftar Barang (${draftLines.size})") {
                    draftLines.forEachIndexed { idx, line ->
                        if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${line.kodeBarang} • ${line.namaBarang}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { draftLines.removeAt(idx) }) {
                                    FluentIcon(
                                        resId = FluentIcons.Delete,
                                        contentDescription = "Hapus ${line.namaBarang}",
                                        tint = colors.roseText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                FluentTextBox(
                                    value = line.qtyText,
                                    onValueChange = { raw ->
                                        if (raw.all { it.isDigit() || it == '.' }) {
                                            draftLines[idx] = line.copy(qtyText = raw)
                                        }
                                    },
                                    placeholder = "Qty",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(0.7f)
                                )
                                FluentTextBox(
                                    value = line.buyPriceText,
                                    onValueChange = { raw ->
                                        if (raw.all(Char::isDigit)) {
                                            draftLines[idx] = line.copy(buyPriceText = raw)
                                        }
                                    },
                                    placeholder = "Hrg Beli",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                FluentTextBox(
                                    value = line.sellPriceText,
                                    onValueChange = { raw ->
                                        if (raw.all(Char::isDigit)) {
                                            draftLines[idx] = line.copy(sellPriceText = raw)
                                        }
                                    },
                                    placeholder = "Hrg Jual",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FluentSecondaryButton(text = "Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = if (isSubmitting) "Menyimpan..." else "Simpan KN",
                    enabled = !isSubmitting,
                    onClick = {
                        val supCode = selectedSupplierLabel.substringBefore(" • ").trim()
                        val validItems = draftLines.mapNotNull { l ->
                            val q = l.qtyText.toDoubleOrNull() ?: 0.0
                            val hb = l.buyPriceText.toDoubleOrNull() ?: 0.0
                            if (q <= 0.0) null else ConsignmentReceiveItemRequest(
                                kodeBarang = l.kodeBarang,
                                qty = q,
                                hargaBeli = hb,
                                hargaJual = l.sellPriceText.toDoubleOrNull()?.takeIf { it > 0.0 }
                            )
                        }
                        when {
                            supCode.isBlank() -> errorMsg = "Pilih pemasok terlebih dahulu."
                            validItems.isEmpty() -> errorMsg = "Tambahkan minimal 1 barang dengan qty > 0."
                            else -> {
                                val whCode = MasterLookupStore.current.resolveWarehouseCodeOrFallback(selectedWarehouse)
                                onSubmit(
                                    ConsignmentReceiveRequest(
                                        kodePemasok = supCode,
                                        kodeGudang = whCode?.takeIf { it.isNotBlank() },
                                        keterangan = keterangan.trim().ifBlank { null },
                                        updateHarga = updateHarga,
                                        items = validItems
                                    )
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("consignment_receive_submit_btn")
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConsignmentReturnSheet(
    consignments: List<ConsignmentRow>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (ConsignmentReturnRequest) -> Unit
) {
    val colors = FluentTheme.colors
    val inStockRows = remember(consignments) { consignments.filter { it.stok > 0.0 } }
    val supplierChoices = remember(inStockRows) {
        inStockRows.map { it.kodePemasok.ifBlank { it.namaPemasok } to it.namaPemasok.ifBlank { it.kodePemasok } }
            .distinctBy { it.first }
    }
    var selectedSupplierCode by remember(supplierChoices) {
        mutableStateOf(supplierChoices.firstOrNull()?.first.orEmpty())
    }
    val warehouseOptions = remember {
        MasterLookupStore.current.warehouses.allNames().filter { it.isNotBlank() }.distinct()
    }
    var selectedWarehouse by remember(warehouseOptions) {
        mutableStateOf(warehouseOptions.firstOrNull().orEmpty())
    }
    var keterangan by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val supItems = remember(inStockRows, selectedSupplierCode) {
        inStockRows.filter { it.kodePemasok.ifBlank { it.namaPemasok } == selectedSupplierCode }
    }
    val qtyTexts = remember(selectedSupplierCode, supItems) {
        mutableStateListOf<String>().apply { addAll(supItems.map { "" }) }
    }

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
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
                .testTag("consignment_return_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Retur Sisa Konsinyasi (KR)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tarik kembali sisa barang titipan ke pemasok.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FluentSubtleButton(text = "Tutup", onClick = onDismiss)
            }

            if (errorMsg != null) {
                FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
            }

            if (supplierChoices.isEmpty()) {
                FluentInfoBar(
                    message = "Belum ada barang konsinyasi yang memiliki stok untuk diretur.",
                    severity = InfoBarSeverity.INFO
                )
            } else {
                FluentFormSection(title = "Pemasok & Gudang") {
                    FluentFieldLabel("Pemasok", required = true)
                    FluentDropdownChip(
                        selectedLabel = supplierChoices.firstOrNull { it.first == selectedSupplierCode }?.second ?: selectedSupplierCode,
                        options = supplierChoices.map { "${it.first} • ${it.second}" },
                        onSelect = { selectedSupplierCode = it.substringBefore(" • ").trim() },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (warehouseOptions.isNotEmpty()) {
                        FluentFieldLabel("Gudang Asal")
                        FluentDropdownChip(
                            selectedLabel = selectedWarehouse,
                            options = warehouseOptions,
                            onSelect = { selectedWarehouse = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    FluentFieldLabel("Keterangan")
                    FluentTextBox(
                        value = keterangan,
                        onValueChange = { keterangan = it },
                        placeholder = "Catatan penarikan barang..."
                    )
                }

                FluentFormSection(title = "Isi Qty Retur (${supItems.size} barang tersedia)") {
                    supItems.forEachIndexed { idx, row ->
                        if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.namaBarang,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Sisa stok: ${row.stok.toString().removeSuffix(".0")} ${row.satuan}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FluentTextBox(
                                value = qtyTexts.getOrNull(idx).orEmpty(),
                                onValueChange = { raw ->
                                    if (raw.all { it.isDigit() || it == '.' } && idx < qtyTexts.size) {
                                        qtyTexts[idx] = raw
                                    }
                                },
                                placeholder = "0",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(0.45f)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FluentSecondaryButton(text = "Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = if (isSubmitting) "Menyimpan..." else "Simpan KR",
                    enabled = !isSubmitting && supplierChoices.isNotEmpty(),
                    onClick = {
                        val validItems = supItems.mapIndexedNotNull { idx, row ->
                            val q = qtyTexts.getOrNull(idx)?.toDoubleOrNull() ?: 0.0
                            if (q <= 0.0) null else ConsignmentReturnItemRequest(
                                kodeBarang = row.kodeBarang,
                                qty = q.coerceAtMost(row.stok)
                            )
                        }
                        if (validItems.isEmpty()) {
                            errorMsg = "Isi qty retur > 0 minimal pada 1 barang."
                        } else {
                            val whCode = MasterLookupStore.current.resolveWarehouseCodeOrFallback(selectedWarehouse)
                            onSubmit(
                                ConsignmentReturnRequest(
                                    kodePemasok = selectedSupplierCode,
                                    kodeGudang = whCode?.takeIf { it.isNotBlank() },
                                    keterangan = keterangan.trim().ifBlank { null },
                                    items = validItems
                                )
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("consignment_return_submit_btn")
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConsignmentSettlementHistorySheet(
    history: List<ConsignmentSettlementHistoryRow>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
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
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
                .testTag("consignment_history_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Riwayat Settlement Konsinyasi",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${history.size} pembayaran tercatat di Petty Cash",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FluentSubtleButton(
                    text = "Muat Ulang",
                    leadingIcon = FluentIcons.ArrowSync,
                    onClick = onRefresh
                )
            }

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    }
                }
                history.isEmpty() -> {
                    FluentInfoBar(
                        message = "Belum ada riwayat pembayaran konsinyasi pada periode ini.",
                        severity = InfoBarSeverity.INFO
                    )
                }
                else -> {
                    history.forEach { row ->
                        FluentCard(
                            contentPadding = PaddingValues(12.dp),
                            borderColor = colors.cardBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = row.namaPemasok.ifBlank { row.kodePemasok },
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Text(
                                        text = FormatUtils.formatRupiah(row.nominal),
                                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = colors.emeraldText
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${row.notrans} • ${row.tgl} • ${row.namaKaryawan}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    StatusBadge(
                                        text = row.kelompokKas,
                                        textColor = colors.accentBlue,
                                        backgroundColor = colors.navPillActiveBg.copy(alpha = 0.72f)
                                    )
                                }
                                if (row.keterangan.isNotBlank()) {
                                    Text(
                                        text = row.keterangan,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            FluentSecondaryButton(
                text = "Tutup",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
