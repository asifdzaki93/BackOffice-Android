package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BackOfficeRepository
import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.api.MasterLookupStore
import com.example.data.api.ReceiveOrderItemRequest
import com.example.data.api.ReceiveOrderRequest
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentTheme

@Composable
fun ChangePasswordSheetContent(
    usrId: String,
    isBusy: Boolean,
    onCancel: () -> Unit,
    onSubmit: (newPassword: String) -> Unit
) {
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Ganti Password Akun", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = "Akun aktif: ${usrId.ifBlank { "Admin" }}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (errorMsg != null) {
            FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
        }

        FluentFormSection(title = "Password Baru") {
            FluentFieldLabel("Password Baru", required = true)
            FluentTextBox(
                value = newPassword,
                onValueChange = { newPassword = it },
                placeholder = "Minimal 4 karakter",
                leadingIcon = FluentIcons.LockClosed,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                modifier = Modifier.testTag("change_password_new_input")
            )
            FluentFieldLabel("Konfirmasi Password Baru", required = true)
            FluentTextBox(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                placeholder = "Ulangi password baru",
                leadingIcon = FluentIcons.LockClosed,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                modifier = Modifier.testTag("change_password_confirm_input")
            )
            FluentSecondaryButton(
                text = if (showPassword) "Sembunyikan Password" else "Tampilkan Password",
                leadingIcon = if (showPassword) FluentIcons.EyeOff else FluentIcons.Eye,
                onClick = { showPassword = !showPassword },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = if (isBusy) "Menyimpan..." else "Simpan Password",
                leadingIcon = FluentIcons.Save,
                enabled = !isBusy,
                onClick = {
                    when {
                        newPassword.length < 4 -> errorMsg = "Password baru minimal 4 karakter."
                        newPassword != confirmPassword -> errorMsg = "Konfirmasi password tidak cocok."
                        else -> {
                            errorMsg = null
                            onSubmit(newPassword)
                        }
                    }
                },
                modifier = Modifier.weight(1.2f).testTag("change_password_submit_button")
            )
        }
    }
}

private data class DraftReceiveLine(
    val kodeBarang: String,
    val namaBarang: String,
    val qty: Int,
    val hargaBeli: Long,
    val hargaJual: Long
)

/**
 * Sheet Penerimaan Barang (GRN) Detail untuk PO terpilih.
 * Mengirim ReceiveOrderRequest (kodeGudang, noFaktur, caraBayar, jmlBayar, tglJatuhTempo, items[]) ke server.
 */
@Composable
fun ReceiveOrderDetailSheetContent(
    po: PurchaseOrderEntity,
    catalogItems: List<MasterItemEntity>,
    warehouseOptions: List<String>,
    isBusy: Boolean,
    onCancel: () -> Unit,
    onConfirm: (ReceiveOrderRequest) -> Unit
) {
    val alias = FluentTheme.alias
    val whList = remember(warehouseOptions, po.warehouse) {
        (listOf(po.warehouse) + warehouseOptions)
            .filter { it.isNotBlank() }
            .distinct()
    }
    var selectedWarehouse by remember(po, whList) { mutableStateOf(whList.firstOrNull().orEmpty()) }
    var noFaktur by remember(po) { mutableStateOf("") }
    val initialCaraBayar = remember(po) {
        PurchaseOrderEntity.sanitizeInputPaymentMethod(po.paymentMethod)
    }
    var caraBayar by remember(po) { mutableStateOf(initialCaraBayar) }
    var jmlBayarText by remember(po) {
        mutableStateOf(
            if (PurchaseOrderEntity.isImmediateCashOrNonDebtMethod(initialCaraBayar)) {
                po.total.toString()
            } else "0"
        )
    }
    var dueDateIso by remember(po) { mutableStateOf(po.dueDateIso.ifBlank { FilterDateUtils.REFERENCE_TODAY_ISO }) }
    var notes by remember(po) { mutableStateOf(po.notes) }
    var potonganText by remember(po) { mutableStateOf("") }
    var biayaLainText by remember(po) { mutableStateOf("") }
    var jmlCicilanText by remember(po) { mutableStateOf("") }
    var errorMsg by remember(po) { mutableStateOf<String?>(null) }

    val parsedLines = remember(po.itemsList, catalogItems) {
        po.itemsList.mapIndexedNotNull { idx, raw ->
            val parsed = BackOfficeRepository.parseQtyAndName(raw)
            val qty = parsed?.first ?: 1
            val name = parsed?.second ?: raw
            val matched = catalogItems.firstOrNull {
                it.name.equals(name, true) || it.name.contains(name, true) || name.contains(it.name, true)
            }
            val code = matched?.id ?: "ITEM-${idx + 1}"
            val cost = matched?.cost ?: 0L
            val price = matched?.price ?: 0L
            DraftReceiveLine(
                kodeBarang = code,
                namaBarang = matched?.name ?: name,
                qty = qty.coerceAtLeast(1),
                hargaBeli = cost,
                hargaJual = price
            )
        }
    }

    val lineStateMap = remember(parsedLines) {
        mutableStateMapOf<String, DraftReceiveLine>().apply {
            parsedLines.forEach { put(it.kodeBarang, it) }
        }
    }

    val potonganVal = potonganText.toLongOrNull() ?: 0L
    val biayaLainVal = biayaLainText.toLongOrNull() ?: 0L
    val jmlCicilanVal = jmlCicilanText.toIntOrNull()?.coerceAtLeast(1) ?: 1
    val subtotalLines = lineStateMap.values.sumOf { it.hargaBeli * it.qty }.takeIf { it > 0L } ?: po.total
    val computedTotal = (subtotalLines - potonganVal + biayaLainVal).coerceAtLeast(0L)
    val optionalFilledCount = listOf(potonganVal > 0L, biayaLainVal > 0L, jmlCicilanText.isNotBlank()).count { it }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Terima Barang (GRN) Detail", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = "${po.poNumber} • ${po.supplier}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (errorMsg != null) {
            FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
        }

        FluentFormSection(title = "Dokumen & Gudang Penerimaan") {
            FluentFieldLabel("Gudang Tujuan")
            FluentDropdownChip(
                selectedLabel = selectedWarehouse,
                options = whList,
                onSelect = { selectedWarehouse = it },
                modifier = Modifier.fillMaxWidth()
            )
            FluentFieldLabel("No. Faktur / Surat Jalan Pemasok")
            FluentTextBox(
                value = noFaktur,
                onValueChange = { noFaktur = it },
                placeholder = "Opsional: SJ-2026-001",
                modifier = Modifier.testTag("receive_po_faktur_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Cara Bayar")
                    val paymentTermOptions = remember(caraBayar) {
                        val base = MasterLookupStore.current.enums.purchaseTerms
                            .ifEmpty { listOf("Tunai", "Tempo 7 Hari", "Tempo 14 Hari", "Tempo 30 Hari", "Kredit") }
                        if (caraBayar.isNotBlank() && base.none { it.equals(caraBayar, ignoreCase = true) }) {
                            listOf(caraBayar) + base
                        } else {
                            base
                        }
                    }
                    FluentDropdownChip(
                        selectedLabel = caraBayar,
                        options = paymentTermOptions,
                        onSelect = {
                            caraBayar = it
                            if (PurchaseOrderEntity.isImmediateCashOrNonDebtMethod(it) && (jmlBayarText.toLongOrNull() ?: 0L) == 0L) {
                                jmlBayarText = computedTotal.toString()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Jatuh Tempo")
                    FluentTextBox(
                        value = dueDateIso,
                        onValueChange = { dueDateIso = it },
                        placeholder = "YYYY-MM-DD",
                        leadingIcon = FluentIcons.Calendar
                    )
                }
            }
            FluentFieldLabel("Nominal Dibayar Saat Terima (Rp)")
            FluentTextBox(
                value = jmlBayarText,
                onValueChange = { if (it.all(Char::isDigit)) jmlBayarText = it },
                placeholder = "0 jika belum dibayar",
                leadingIcon = FluentIcons.Money,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            FluentFieldLabel("Catatan Penerimaan")
            FluentTextBox(
                value = notes,
                onValueChange = { notes = it },
                placeholder = "Kondisi barang / keterangan penerima..."
            )
        }

        FluentCollapsibleSection(
            title = "Potongan, Biaya Lain & Cicilan",
            subtitle = "Opsional — potongan faktur, ongkir, atau jumlah cicilan",
            badgeText = if (optionalFilledCount > 0) "$optionalFilledCount terisi" else null,
            toggleTestTag = "receive_po_optional_toggle"
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Potongan (Rp)")
                    FluentTextBox(
                        value = potonganText,
                        onValueChange = { if (it.all(Char::isDigit)) potonganText = it },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.testTag("receive_po_potongan_input")
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Biaya Lain (Rp)")
                    FluentTextBox(
                        value = biayaLainText,
                        onValueChange = { if (it.all(Char::isDigit)) biayaLainText = it },
                        placeholder = "0",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.testTag("receive_po_biaya_input")
                    )
                }
            }
            FluentFieldLabel("Jumlah Cicilan (Tempo)")
            FluentTextBox(
                value = jmlCicilanText,
                onValueChange = { if (it.all(Char::isDigit)) jmlCicilanText = it },
                placeholder = "1 (default)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.testTag("receive_po_cicilan_input")
            )
        }

        if (lineStateMap.isNotEmpty()) {
            FluentFormSection(title = "Rincian Barang Diterima (${lineStateMap.size})") {
                lineStateMap.values.forEachIndexed { idx, line ->
                    if (idx > 0) HorizontalDivider(color = alias.neutralStroke2)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = line.namaBarang,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FluentStepper(
                                value = line.qty,
                                onValueChange = { q ->
                                    lineStateMap[line.kodeBarang] = line.copy(qty = q)
                                },
                                min = 0,
                                max = 9999
                            )
                            FluentTextBox(
                                value = if (line.hargaBeli > 0L) line.hargaBeli.toString() else "",
                                onValueChange = { raw ->
                                    if (raw.all(Char::isDigit)) {
                                        lineStateMap[line.kodeBarang] = line.copy(hargaBeli = raw.toLongOrNull() ?: 0L)
                                    }
                                },
                                placeholder = "Hrg Beli",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        FluentTextBox(
                            value = if (line.hargaJual > 0L) line.hargaJual.toString() else "",
                            onValueChange = { raw ->
                                if (raw.all(Char::isDigit)) {
                                    lineStateMap[line.kodeBarang] = line.copy(hargaJual = raw.toLongOrNull() ?: 0L)
                                }
                            },
                            placeholder = "Harga Jual Baru (opsional)",
                            leadingIcon = FluentIcons.Money,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                }
                HorizontalDivider(color = alias.neutralStroke2)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Estimasi Total GRN", style = MaterialTheme.typography.labelMedium, color = alias.neutralForeground2)
                    Text(FormatUtils.formatRupiah(computedTotal), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = alias.brandForeground1)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(0.9f))
            FluentPrimaryButton(
                text = if (isBusy) "Memproses..." else "Konfirmasi GRN",
                leadingIcon = FluentIcons.CheckmarkCircleFilled,
                enabled = !isBusy,
                containerColor = FluentEmerald,
                onClick = {
                    val cleanDue = dueDateIso.trim()
                    if (cleanDue.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanDue)) {
                        errorMsg = "Format Jatuh Tempo tidak valid. Gunakan YYYY-MM-DD."
                        return@FluentPrimaryButton
                    }
                    val apiItems = lineStateMap.values
                        .filter { it.qty > 0 && !it.kodeBarang.startsWith("ITEM-") }
                        .map { l ->
                            ReceiveOrderItemRequest(
                                kodeBarang = l.kodeBarang,
                                qty = l.qty.toDouble(),
                                hargaBeli = l.hargaBeli.coerceAtLeast(0L).toDouble(),
                                hargaJual = l.hargaJual.takeIf { it > 0L }?.toDouble()
                            )
                        }
                        .takeIf { it.isNotEmpty() }

                    onConfirm(
                        ReceiveOrderRequest(
                            kodeGudang = com.example.data.api.MasterLookupStore.current
                                .resolveWarehouseCodeOrFallback(selectedWarehouse),
                            noFaktur = noFaktur.trim().take(30).ifBlank { null },
                            caraBayar = com.example.data.ai.PurchaseAutoMasterCoordinator
                                .normalizePaymentMethod(caraBayar),
                            potongan = potonganVal.toDouble(),
                            biayaLain = biayaLainVal.toDouble(),
                            jmlBayar = jmlBayarText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                            jmlCicilan = jmlCicilanVal.coerceAtLeast(1),
                            tglJatuhTempo = com.example.data.api.FlexibleJson.toIsoDateTimeOrNull(cleanDue),
                            catatan = notes.trim().take(100).ifBlank { null },
                            items = apiItems
                        )
                    )
                },
                modifier = Modifier.weight(1.3f).testTag("receive_po_confirm_button")
            )
        }
    }
}
