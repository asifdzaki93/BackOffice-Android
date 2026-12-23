package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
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
import com.example.data.api.ReferenceEntityType
import com.example.data.api.ReferenceRow
import com.example.ui.OperationalUiState
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentFieldLabel
import com.example.ui.components.FluentFormSection
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPillButton
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSearchField
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentTextBox
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.TypedConfirmSheetContent
import com.example.ui.theme.FluentTheme

/**
 * Manajemen Referensi Master (8 Entitas: Divisi, Kelompok, Satuan, Gudang, Rak, Bank, Cabang, Jasa)
 * ditempatkan di menu "Lainnya" agar tab Master tetap ringkas (4 tab).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReferenceMasterScreen(
    state: OperationalUiState,
    onSelectType: (ReferenceEntityType) -> Unit,
    onSaveReference: (
        type: ReferenceEntityType,
        kode: String,
        nama: String,
        extraDivision: String,
        address: String,
        fee: Long,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeleteReference: (ReferenceEntityType, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = FluentTheme.colors
    var searchQuery by remember { mutableStateOf("") }
    var editingRow by remember { mutableStateOf<ReferenceRow?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ReferenceRow?>(null) }

    LaunchedEffect(Unit) {
        onSelectType(state.selectedRefType)
    }

    val filteredRows = remember(state.referenceRows, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) state.referenceRows
        else state.referenceRows.filter {
            it.kode.lowercase().contains(q) || it.nama.lowercase().contains(q) || it.extraInfo.lowercase().contains(q)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReferenceEntityType.entries.forEach { entityType ->
                        FluentPillButton(
                            text = entityType.label,
                            selected = state.selectedRefType == entityType,
                            onClick = {
                                searchQuery = ""
                                onSelectType(entityType)
                            },
                            modifier = Modifier.testTag("ref_type_${entityType.endpointKey}")
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FluentSearchField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "Cari ${state.selectedRefType.label.lowercase()}...",
                        modifier = Modifier.weight(1f)
                    )
                    FluentPrimaryButton(
                        text = "Tambah",
                        leadingIcon = FluentIcons.Add,
                        onClick = {
                            editingRow = null
                            showEditor = true
                        },
                        modifier = Modifier.testTag("ref_add_button")
                    )
                }
            }
        }
        HorizontalDivider(color = colors.dividerColor)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!state.refError.isNullOrBlank()) {
                item { FluentInfoBar(state.refError.orEmpty(), InfoBarSeverity.WARNING) }
            }
            if (state.isRefLoading) {
                item {
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    }
                }
            } else if (filteredRows.isEmpty()) {
                item {
                    FluentCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Belum ada data ${state.selectedRefType.label.lowercase()} yang ditemukan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredRows, key = { "${state.selectedRefType.endpointKey}_${it.kode}" }) { row ->
                    FluentCard(
                        onClick = {
                            editingRow = row
                            showEditor = true
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(row.nama, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = buildString {
                                        append("Kode: ${row.kode}")
                                        if (row.extraInfo.isNotBlank()) append(" • ${row.extraInfo}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        editingRow = row
                                        showEditor = true
                                    }
                                ) {
                                    FluentIcon(resId = FluentIcons.Edit, contentDescription = "Edit ${row.nama}", tint = colors.accentBlue, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { pendingDelete = row }) {
                                    FluentIcon(resId = FluentIcons.Delete, contentDescription = "Hapus ${row.nama}", tint = colors.roseText, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        val refType = state.selectedRefType
        var kode by remember(editingRow) { mutableStateOf(editingRow?.kode.orEmpty()) }
        var nama by remember(editingRow) { mutableStateOf(editingRow?.nama.orEmpty()) }
        var extraDiv by remember(editingRow) { mutableStateOf(if (refType.supportsExtraDivision) editingRow?.extraInfo.orEmpty() else "") }
        var address by remember(editingRow) { mutableStateOf(if (refType.supportsAddress) editingRow?.extraInfo.orEmpty() else "") }
        var feeText by remember(editingRow) { mutableStateOf(if (refType.supportsFee) (editingRow?.fee ?: 0L).toString() else "0") }
        var errorMsg by remember { mutableStateOf<String?>(null) }

        ModalBottomSheet(
            onDismissRequest = { showEditor = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            dragHandle = { FluentSheetHandle() }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (editingRow != null) "Edit ${refType.label}" else "Tambah ${refType.label}",
                    style = MaterialTheme.typography.titleMedium
                )
                if (errorMsg != null) FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
                FluentFormSection {
                    FluentFieldLabel(refType.codeLabel, required = true)
                    FluentTextBox(value = kode, onValueChange = { kode = it }, placeholder = "Contoh: 001")
                    FluentFieldLabel(refType.nameLabel, required = true)
                    FluentTextBox(value = nama, onValueChange = { nama = it }, placeholder = "Nama ${refType.label.lowercase()}...")
                    if (refType.supportsExtraDivision) {
                        FluentFieldLabel("Kode Divisi Induk")
                        FluentTextBox(value = extraDiv, onValueChange = { extraDiv = it }, placeholder = "Opsional...")
                    }
                    if (refType.supportsAddress) {
                        FluentFieldLabel("Alamat Cabang")
                        FluentTextBox(value = address, onValueChange = { address = it }, placeholder = "Alamat...")
                    }
                    if (refType.supportsFee) {
                        FluentFieldLabel("Biaya / Tarif Jasa (Rp)")
                        FluentTextBox(
                            value = feeText,
                            onValueChange = { if (it.all(Char::isDigit)) feeText = it },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FluentSecondaryButton("Batal", onClick = { showEditor = false }, modifier = Modifier.weight(1f))
                    FluentPrimaryButton(
                        text = if (state.isSubmitting) "Menyimpan..." else "Simpan",
                        leadingIcon = FluentIcons.Save,
                        enabled = !state.isSubmitting,
                        onClick = {
                            if (kode.isBlank() || nama.isBlank()) {
                                errorMsg = "${refType.codeLabel} dan ${refType.nameLabel} wajib diisi."
                            } else {
                                onSaveReference(
                                    refType,
                                    kode,
                                    nama,
                                    extraDiv,
                                    address,
                                    feeText.toLongOrNull() ?: 0L
                                ) { showEditor = false }
                            }
                        },
                        modifier = Modifier.weight(1.2f)
                    )
                }
            }
        }
    }

    pendingDelete?.let { row ->
        ModalBottomSheet(
            onDismissRequest = { pendingDelete = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            dragHandle = { FluentSheetHandle() }
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 28.dp)) {
                TypedConfirmSheetContent(
                    keyword = row.kode,
                    message = "Hapus ${state.selectedRefType.label} \"${row.nama}\" (${row.kode}) dari server?",
                    warningNote = "Data referensi yang sedang dipakai oleh barang atau transaksi mungkin ditolak server.",
                    accentRose = colors.roseText,
                    onCancel = { pendingDelete = null },
                    onConfirm = {
                        onDeleteReference(state.selectedRefType, row.kode)
                        pendingDelete = null
                    }
                )
            }
        }
    }
}
