package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PurchaseOrderEntity
import com.example.data.api.BatchPayItem
import com.example.data.api.SupplierOpenPayableRow
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentTheme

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

    val serverPayableRows = serverPayables.orEmpty()
    val usingServer = serverPayableRows.isNotEmpty()
    val supplierInvoices = remember(openPayables, selectedSupplier) {
        openPayables.filter { it.supplier == selectedSupplier }
    }
    val checkedMap = remember(selectedSupplier, supplierInvoices, serverPayableRows) {
        mutableStateMapOf<String, Boolean>().apply {
            if (serverPayableRows.isNotEmpty()) {
                serverPayableRows.forEach { put("${it.notrans}#${it.setoranKe}", true) }
            } else {
                supplierInvoices.forEach { put(it.poNumber, true) }
            }
        }
    }
    var method by remember { mutableStateOf("Transfer") }
    var notes by remember { mutableStateOf("Pelunasan multi-faktur pemasok") }

    val selectedServerRows = if (usingServer) {
        serverPayableRows.filter { checkedMap["${it.notrans}#${it.setoranKe}"] == true }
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
                        serverPayableRows.forEachIndexed { idx, row ->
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
