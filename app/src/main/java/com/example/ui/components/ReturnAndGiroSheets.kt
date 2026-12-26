package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.example.data.BackOfficeRepository
import com.example.data.MasterItemEntity
import com.example.data.api.BundleAndReturnRules
import com.example.data.api.MasterLookupStore
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentRose
import com.example.ui.theme.FluentTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionReturnSheet(
    isSaleReturn: Boolean,
    docNumber: String,
    partyName: String,
    rawItems: List<String>,
    catalogItems: List<MasterItemEntity>,
    isCreditDoc: Boolean = false,
    onCancel: () -> Unit,
    onSubmit: (
        returnedQtys: Map<String, Int>,
        totalReturn: Long,
        reason: String,
        settlementMethod: String,
        tglRetur: String
    ) -> Unit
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

    val methodOptions = remember(isSaleReturn) {
        if (isSaleReturn) BundleAndReturnRules.SALE_REFUND_METHODS
        else BundleAndReturnRules.PURCHASE_SETTLEMENT_METHODS
    }
    var selectedMethod by remember(isSaleReturn, isCreditDoc) {
        mutableStateOf(
            when {
                isSaleReturn && isCreditDoc -> "Potong Piutang"
                isSaleReturn -> "Tunai"
                !isSaleReturn && isCreditDoc -> "Potong Hutang"
                else -> "Refund Tunai"
            }
        )
    }
    var tglRetur by remember { mutableStateOf(FilterDateUtils.REFERENCE_TODAY_ISO) }
    var showDatePicker by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf(if (isSaleReturn) "Barang rusak / tukar item" else "Barang cacat / kadaluarsa dekat") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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

        FluentFormSection(title = if (isSaleReturn) "Metode Refund" else "Metode Penyelesaian") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                methodOptions.forEach { method ->
                    FluentFilterChip(
                        label = method,
                        selected = selectedMethod == method,
                        onClick = { selectedMethod = method },
                        modifier = Modifier.testTag("return_method_${method.lowercase().replace(" ", "_")}")
                    )
                }
            }
            HorizontalDivider(color = colors.dividerColor)
            FluentFieldLabel("Tanggal Retur")
            FluentSecondaryButton(
                text = FilterDateUtils.formatShortDate(tglRetur),
                leadingIcon = FluentIcons.Calendar,
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth().testTag("return_date_button")
            )
            FluentFieldLabel("Alasan Retur", required = true)
            FluentTextBox(
                value = reason,
                onValueChange = { reason = it },
                placeholder = "Tulis alasan retur..."
            )
            HorizontalDivider(color = colors.dividerColor)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Estimasi Nilai Retur", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    FormatUtils.formatRupiah(estimatedTotal),
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = colors.roseText
                )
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
                        onSubmit(selected, estimatedTotal, reason.trim(), selectedMethod, tglRetur)
                    }
                },
                modifier = Modifier.weight(1.2f).testTag("return_submit_button")
            )
        }
    }

    if (showDatePicker) {
        FluentDatePickerSheet(
            title = "Pilih Tanggal Retur",
            initialIso = tglRetur,
            onConfirmIso = {
                tglRetur = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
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
    val bankOptions = remember {
        MasterLookupStore.current.banks.allNames()
            .filter { it.isNotBlank() }
            .distinct()
    }
    val defaultDueDate = remember { FilterDateUtils.plusDaysIso(days = 30) }
    var giroNumber by remember { mutableStateOf("") }
    var bankName by remember(bankOptions) { mutableStateOf(bankOptions.firstOrNull().orEmpty()) }
    var supplier by remember(supplierOptions) { mutableStateOf(supplierOptions.firstOrNull().orEmpty()) }
    val poChoices = remember(poNumbers) { listOf("Tanpa Referensi PO") + poNumbers }
    var selectedRefPo by remember { mutableStateOf(poChoices.first()) }
    var dueDateIso by remember { mutableStateOf(defaultDueDate) }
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
                placeholder = "Nomor warkat giro",
                modifier = Modifier.testTag("new_giro_number_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Bank Penerbit")
                    if (bankOptions.isNotEmpty()) {
                        FluentDropdownChip(
                            selectedLabel = bankName.ifBlank { bankOptions.first() },
                            options = bankOptions,
                            onSelect = { bankName = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        FluentTextBox(
                            value = bankName,
                            onValueChange = { bankName = it },
                            placeholder = "Nama bank"
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Jatuh Tempo (YYYY-MM-DD)")
                    FluentTextBox(
                        value = dueDateIso,
                        onValueChange = { dueDateIso = it },
                        placeholder = defaultDueDate
                    )
                }
            }
            FluentFieldLabel("Pemasok", required = true)
            if (supplierOptions.isNotEmpty()) {
                FluentDropdownChip(
                    selectedLabel = supplier.ifBlank { supplierOptions.first() },
                    options = supplierOptions,
                    onSelect = { supplier = it },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                FluentTextBox(
                    value = supplier,
                    onValueChange = { supplier = it },
                    placeholder = "Nama pemasok"
                )
            }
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
