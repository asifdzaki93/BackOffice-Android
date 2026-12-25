package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MasterItemEntity
import com.example.ui.components.FluentFieldLabel
import com.example.ui.components.FluentFormSection
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentTextBox
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentTheme
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

private val opnameQuickNotePresets = listOf(
    "Kemasan rusak",
    "Salah rak",
    "Barang hilang",
    "Expired / ditarik",
    "Selisih bonus"
)

private fun formatOpnameRupiah(amount: Long): String {
    val nf = NumberFormat.getNumberInstance(Locale("id", "ID"))
    val sign = when {
        amount > 0 -> "+"
        amount < 0 -> "-"
        else -> ""
    }
    return "${sign}Rp ${nf.format(abs(amount))}"
}

/**
 * Sheet ringkas untuk mode Scan "Input Qty" (atau tombol Ubah pada hasil scan terakhir).
 * Menyembunyikan stok sistem ketika isBlindMode = true.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpnameQtyInputSheet(
    item: MasterItemEntity,
    systemStock: Int,
    initialQty: Int,
    initialNote: String,
    isBlindMode: Boolean,
    onSave: (qty: Int, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias

    var qtyText by remember(item.id, initialQty) {
        mutableStateOf(initialQty.coerceAtLeast(0).toString())
    }
    var noteText by remember(item.id, initialNote) {
        mutableStateOf(initialNote)
    }
    val parsedQty = qtyText.toIntOrNull()?.coerceIn(0, 999_999) ?: 0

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
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp)
                .testTag("so_qty_input_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildString {
                    append(item.sku.ifBlank { item.id })
                    if (item.rack.isNotBlank() && item.rack != "-") append(" • Rak ${item.rack}")
                    append(" • ${item.unit}")
                    if (!isBlindMode) append(" • Sistem: $systemStock")
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Centered numeric input + unit
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = colors.inputBackground,
                border = BorderStroke(1.dp, FluentBlue.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    BasicTextField(
                        value = qtyText,
                        onValueChange = { raw ->
                            if (raw.length <= 6 && raw.all(Char::isDigit)) {
                                qtyText = raw
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        ),
                        cursorBrush = SolidColor(FluentBlue),
                        modifier = Modifier
                            .widthIn(min = 96.dp, max = 180.dp)
                            .testTag("so_qty_sheet_input")
                    )
                    Text(
                        text = item.unit,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }

            // Quick step buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(-1 to "-1", 1 to "+1", 5 to "+5", 10 to "+10").forEach { (delta, label) ->
                    Surface(
                        onClick = {
                            val next = (parsedQty + delta).coerceIn(0, 999_999)
                            qtyText = next.toString()
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 44.dp)
                            .testTag("so_qty_sheet_step_${delta}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = if (delta < 0) colors.roseText else alias.brandForeground1
                            )
                        }
                    }
                }
            }

            // Optional note + quick reason presets
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FluentFieldLabel("Catatan Item (Opsional)")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    opnameQuickNotePresets.forEach { preset ->
                        val selected = noteText.equals(preset, ignoreCase = true)
                        Surface(
                            onClick = { noteText = if (selected) "" else preset },
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) alias.brandBackground2 else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) alias.brandForeground1 else colors.cardBorder
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = preset,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) alias.brandForeground1 else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                FluentTextBox(
                    value = noteText,
                    onValueChange = { noteText = it },
                    placeholder = "Misal: kemasan penyok, salah rak..."
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FluentSecondaryButton(
                    text = "Batal",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                FluentPrimaryButton(
                    text = "Simpan Hitungan",
                    leadingIcon = FluentIcons.Checkmark,
                    onClick = { onSave(parsedQty, noteText.trim()) },
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("so_qty_sheet_save_button")
                )
            }
        }
    }
}

/**
 * Sheet konfirmasi & ringkasan selisih sebelum posting ke server.
 * Selalu menampilkan perbandingan Sistem vs Fisik (termasuk saat mode Hitung Buta)
 * agar operator dapat meninjau selisih unit dan estimasi nilai rupiah terlebih dahulu.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpnameConfirmSheet(
    warehouseLabel: String,
    scopeLabel: String?,
    isBlindMode: Boolean,
    sessionNote: String,
    onSessionNoteChange: (String) -> Unit,
    reconciliationRows: List<Triple<MasterItemEntity, Int, Int>>, // item, systemStock, countedQty
    itemNotes: Map<String, String>,
    isSubmitting: Boolean,
    onConfirmPost: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    val sortedRows = remember(reconciliationRows) {
        reconciliationRows.sortedWith(
            compareByDescending<Triple<MasterItemEntity, Int, Int>> { abs(it.third - it.second) }
                .thenBy { it.first.name.lowercase() }
        )
    }
    val varianceCount = remember(sortedRows) { sortedRows.count { it.third != it.second } }
    val netUnits = remember(sortedRows) { sortedRows.sumOf { it.third - it.second } }
    val totalValueImpact = remember(sortedRows) {
        sortedRows.sumOf { (item, sys, phys) -> (phys - sys).toLong() * item.cost }
    }
    val hasCostData = remember(sortedRows) { sortedRows.any { it.first.cost > 0L } }
    val largeVarianceNoNote = remember(sortedRows, itemNotes) {
        sortedRows.count { (item, sys, phys) ->
            val diff = phys - sys
            val impact = abs(diff.toLong() * item.cost)
            (abs(diff) > 5 || impact >= 100_000L) && itemNotes[item.id].isNullOrBlank()
        }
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
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp)
                .testTag("so_confirm_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Tinjau & Selesaikan Stok Opname",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = buildString {
                    append("Gudang: $warehouseLabel")
                    if (!scopeLabel.isNullOrBlank()) append(" • $scopeLabel")
                    append(" • ${sortedRows.size} barang")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isBlindMode) {
                FluentInfoBar(
                    title = "Hasil Hitung Buta Dibuka",
                    message = "Stok sistem ditampilkan di bawah untuk pemeriksaan akhir sebelum disimpan.",
                    severity = InfoBarSeverity.INFO
                )
            }

            // Compact summary strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = colors.inputBackground,
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ConfirmSummaryStat(
                        label = "Selisih SKU",
                        value = "$varianceCount",
                        valueColor = if (varianceCount > 0) colors.roseText else colors.emeraldText,
                        modifier = Modifier.weight(1f)
                    )
                    ConfirmSummaryStat(
                        label = "Net Unit",
                        value = if (netUnits > 0) "+$netUnits" else "$netUnits",
                        valueColor = when {
                            netUnits > 0 -> colors.emeraldText
                            netUnits < 0 -> colors.roseText
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (hasCostData) {
                        ConfirmSummaryStat(
                            label = "Est. Nilai",
                            value = formatOpnameRupiah(totalValueImpact),
                            valueColor = when {
                                totalValueImpact > 0 -> colors.emeraldText
                                totalValueImpact < 0 -> colors.roseText
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.weight(1.3f)
                        )
                    }
                }
            }

            if (largeVarianceNoNote > 0) {
                FluentInfoBar(
                    title = "$largeVarianceNoNote selisih besar belum ada catatan",
                    message = "Anda tetap bisa menyimpan, namun catatan alasan membantu audit nanti.",
                    severity = InfoBarSeverity.WARNING
                )
            }

            FluentFormSection(title = "Catatan Sesi Opname") {
                FluentFieldLabel("Keterangan / Nomor Sesi")
                FluentTextBox(
                    value = sessionNote,
                    onValueChange = onSessionNoteChange,
                    placeholder = "Stok Opname Mingguan Rak A"
                )
            }

            FluentFormSection(title = "Perbandingan Sistem vs Fisik (${sortedRows.size} barang)") {
                sortedRows.take(15).forEachIndexed { idx, (item, sys, phys) ->
                    if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                    val diff = phys - sys
                    val note = itemNotes[item.id].orEmpty()
                    val isLargeNoNote = (abs(diff) > 5 || abs(diff.toLong() * item.cost) >= 100_000L) && note.isBlank()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isLargeNoNote) {
                                    FluentIcon(
                                        resId = FluentIcons.WarningFilled,
                                        contentDescription = "Selisih besar tanpa catatan",
                                        tint = colors.amberText,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            Text(
                                text = buildString {
                                    append("Sistem $sys → Fisik $phys ${item.unit}")
                                    if (item.cost > 0L && diff != 0) {
                                        append(" • ${formatOpnameRupiah(diff.toLong() * item.cost)}")
                                    }
                                    if (note.isNotBlank()) append(" • $note")
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        StatusBadge(
                            text = when {
                                diff > 0 -> "+$diff"
                                diff < 0 -> "$diff"
                                else -> "Cocok"
                            },
                            textColor = when {
                                diff > 0 -> colors.emeraldText
                                diff < 0 -> colors.roseText
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            backgroundColor = when {
                                diff > 0 -> colors.emeraldBg
                                diff < 0 -> colors.roseBg
                                else -> colors.inputBackground
                            }
                        )
                    }
                }
                if (sortedRows.size > 15) {
                    Text(
                        text = "+${sortedRows.size - 15} barang lainnya ikut disimpan.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FluentSecondaryButton(
                    text = "Kembali",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                FluentPrimaryButton(
                    text = if (isSubmitting) "Menyimpan..." else "Simpan ke Server",
                    leadingIcon = FluentIcons.CheckmarkCircleFilled,
                    enabled = !isSubmitting,
                    onClick = onConfirmPost,
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("so_confirm_post_button")
                )
            }
        }
    }
}

@Composable
private fun ConfirmSummaryStat(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
