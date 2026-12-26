package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.data.BilyetGiroEntity
import com.example.data.api.ConsignmentRow
import com.example.data.api.ConsignmentSettleRequest
import com.example.data.api.UpdateGiroRequest
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GiroListAndEditSheet(
    giros: List<BilyetGiroEntity>,
    isSubmitting: Boolean,
    onUpdateGiro: (noBg: String, req: UpdateGiroRequest, updatedEntity: BilyetGiroEntity, onDone: () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    var editing by remember { mutableStateOf<BilyetGiroEntity?>(null) }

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
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Bilyet Giro", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${giros.size} warkat tercatat", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FluentSecondaryButton("Tutup", onClick = onDismiss)
            }
            HorizontalDivider(color = colors.dividerColor)
            if (giros.isEmpty()) {
                FluentCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Belum ada data bilyet giro.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(giros, key = { it.giroNumber }) { g ->
                        val (fg, bg) = when (g.status) {
                            "Cair" -> colors.emeraldText to colors.emeraldBg
                            "Tolak" -> colors.roseText to colors.roseBg
                            else -> colors.amberText to colors.amberBg
                        }
                        FluentCard {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(g.giroNumber, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("${g.bankName} • ${g.supplier}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusBadge(text = g.status, textColor = fg, backgroundColor = bg)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Jatuh tempo: ${FilterDateUtils.formatShortDate(g.dueDateIso)}", style = MaterialTheme.typography.labelSmall)
                                    Text(FormatUtils.formatRupiah(g.amount), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.accentBlue)
                                }
                                FluentSecondaryButton(
                                    text = "Edit Giro",
                                    leadingIcon = FluentIcons.Edit,
                                    onClick = { editing = g },
                                    modifier = Modifier.fillMaxWidth().testTag("giro_edit_btn_${g.giroNumber}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { target ->
        EditGiroFormSheet(
            giro = target,
            isSubmitting = isSubmitting,
            onDismiss = { editing = null },
            onSubmit = { req, updated ->
                onUpdateGiro(target.giroNumber, req, updated) { editing = null }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditGiroFormSheet(
    giro: BilyetGiroEntity,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (UpdateGiroRequest, BilyetGiroEntity) -> Unit
) {
    var amountText by remember(giro) { mutableStateOf(giro.amount.toString()) }
    var dueDate by remember(giro) { mutableStateOf(giro.dueDateIso) }
    var refNo by remember(giro) { mutableStateOf(giro.refPoNumber) }
    var notes by remember(giro) { mutableStateOf(giro.notes) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Edit Giro ${giro.giroNumber}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (errorMsg != null) FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
            FluentFormSection(title = "Perubahan Warkat Giro") {
                FluentFieldLabel("Nominal (Rp)", required = true)
                FluentTextBox(
                    value = amountText,
                    onValueChange = { if (it.all(Char::isDigit)) amountText = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.testTag("edit_giro_amount_input")
                )
                FluentFieldLabel("Tanggal Jatuh Tempo", required = true)
                FluentTextBox(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    placeholder = "YYYY-MM-DD",
                    leadingIcon = FluentIcons.Calendar,
                    modifier = Modifier.testTag("edit_giro_due_input")
                )
                FluentFieldLabel("No. Referensi PO (Opsional)")
                FluentTextBox(value = refNo, onValueChange = { refNo = it })
                FluentFieldLabel("Keterangan (Opsional)")
                FluentTextBox(
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = "Catatan warkat giro...",
                    modifier = Modifier.testTag("edit_giro_notes_input")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentSecondaryButton("Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = if (isSubmitting) "Menyimpan..." else "Simpan Giro",
                    enabled = !isSubmitting,
                    onClick = {
                        val amt = amountText.toLongOrNull() ?: 0L
                        when {
                            amt <= 0L -> errorMsg = "Nominal giro harus lebih dari 0."
                            dueDate.isBlank() -> errorMsg = "Tanggal jatuh tempo wajib diisi."
                            else -> onSubmit(
                                UpdateGiroRequest(
                                    jmlBg = amt.toDouble(),
                                    jatuhTempo = dueDate.trim(),
                                    noRef = refNo.trim().ifBlank { null },
                                    keterangan = notes.trim().ifBlank { null }
                                ),
                                giro.copy(
                                    amount = amt,
                                    dueDateIso = dueDate.trim(),
                                    refPoNumber = refNo.trim(),
                                    notes = notes.trim()
                                )
                            )
                        }
                    },
                    modifier = Modifier.weight(1.2f).testTag("edit_giro_save_button")
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsignmentSheet(
    rows: List<ConsignmentRow>,
    isLoading: Boolean,
    error: String?,
    supplierFilter: String,
    isSubmitting: Boolean,
    onLoad: (String?) -> Unit,
    onSettle: (ConsignmentSettleRequest, () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    var filterText by remember { mutableStateOf(supplierFilter) }
    var settleTarget by remember { mutableStateOf<ConsignmentRow?>(null) }

    LaunchedEffect(Unit) { onLoad(supplierFilter) }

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
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Barang Konsinyasi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${rows.size} barang titipan", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FluentSecondaryButton("Tutup", onClick = onDismiss)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FluentTextBox(
                    value = filterText,
                    onValueChange = { filterText = it },
                    placeholder = "Filter kode/nama pemasok...",
                    leadingIcon = FluentIcons.Search,
                    modifier = Modifier.weight(1f).testTag("consignment_supplier_filter")
                )
                FluentPrimaryButton(
                    text = "Cari",
                    onClick = { onLoad(filterText.trim()) },
                    modifier = Modifier.testTag("consignment_filter_btn")
                )
            }
            HorizontalDivider(color = colors.dividerColor)
            if (isLoading) {
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            } else if (!error.isNullOrBlank()) {
                FluentInfoBar(error, InfoBarSeverity.ERROR)
            } else if (rows.isEmpty()) {
                FluentCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Tidak ada barang konsinyasi ditemukan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(rows, key = { "${it.kodeBarang}_${it.kodePemasok}" }) { r ->
                        FluentCard {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(r.namaBarang, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${r.kodeBarang} • ${r.namaPemasok}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(FormatUtils.formatRupiah(r.nilaiStok), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.accentBlue)
                                        Text("Stok ${r.stok.toString().removeSuffix(".0")} ${r.satuan}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                FluentSecondaryButton(
                                    text = "Catat Settlement",
                                    leadingIcon = FluentIcons.Money,
                                    onClick = { settleTarget = r },
                                    modifier = Modifier.fillMaxWidth().testTag("consignment_settle_btn_${r.kodeBarang}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    settleTarget?.let { target ->
        ConsignmentSettleSheet(
            row = target,
            isSubmitting = isSubmitting,
            onDismiss = { settleTarget = null },
            onSubmit = { req -> onSettle(req) { settleTarget = null } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConsignmentSettleSheet(
    row: ConsignmentRow,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (ConsignmentSettleRequest) -> Unit
) {
    var nominalText by remember(row) { mutableStateOf(row.nilaiStok.coerceAtLeast(0L).toString()) }
    var kelompok by remember { mutableStateOf("Kantor") }
    var keterangan by remember(row) { mutableStateOf("Settlement konsinyasi ${row.kodeBarang}") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Settlement Konsinyasi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("${row.namaBarang} • ${row.namaPemasok}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (errorMsg != null) FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
            FluentFormSection(title = "Rincian Pembayaran ke Petty Cash") {
                FluentFieldLabel("Nominal Settlement (Rp)", required = true)
                FluentTextBox(
                    value = nominalText,
                    onValueChange = { if (it.all(Char::isDigit)) nominalText = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.testTag("consignment_settle_nominal")
                )
                FluentFieldLabel("Kelompok Kas")
                FluentDropdownChip(kelompok, listOf("Kantor", "Kasir", "Bank", "Operasional"), { kelompok = it }, Modifier.fillMaxWidth())
                FluentFieldLabel("Keterangan")
                FluentTextBox(value = keterangan, onValueChange = { keterangan = it })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentSecondaryButton("Batal", onClick = onDismiss, modifier = Modifier.weight(1f))
                FluentPrimaryButton(
                    text = if (isSubmitting) "Menyimpan..." else "Simpan Settlement",
                    enabled = !isSubmitting,
                    onClick = {
                        val nom = nominalText.toDoubleOrNull() ?: 0.0
                        if (nom <= 0.0) {
                            errorMsg = "Nominal settlement harus lebih dari 0."
                        } else {
                            onSubmit(
                                ConsignmentSettleRequest(
                                    kodePemasok = row.kodePemasok.ifBlank { row.namaPemasok },
                                    nominal = nom,
                                    kelompok = kelompok,
                                    keterangan = keterangan.trim().ifBlank { null },
                                    items = listOf(row.kodeBarang)
                                )
                            )
                        }
                    },
                    modifier = Modifier.weight(1.2f).testTag("consignment_settle_submit")
                )
            }
        }
    }
}
