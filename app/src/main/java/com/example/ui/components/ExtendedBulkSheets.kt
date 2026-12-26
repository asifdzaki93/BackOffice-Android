package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.api.CustomerLoyaltyHistory
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentRose
import com.example.ui.theme.FluentTheme

@Composable
fun BulkExportPickerSheetContent(
    title: String,
    subtitle: String,
    supportsPdf: Boolean,
    isBusy: Boolean = false,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    onClose: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (isBusy) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("Menyiapkan dokumen ekspor...", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (supportsPdf) {
            FluentPrimaryButton(
                text = "Ekspor PDF Siap Cetak (Server)",
                leadingIcon = FluentIcons.DocumentPdf,
                enabled = !isBusy,
                onClick = onExportPdf,
                modifier = Modifier.fillMaxWidth().testTag("bulk_export_pdf_button")
            )
        }
        FluentSecondaryButton(
            text = "Ekspor & Bagikan CSV",
            leadingIcon = FluentIcons.Download,
            enabled = !isBusy,
            onClick = onExportCsv,
            modifier = Modifier.fillMaxWidth().testTag("bulk_export_csv_button")
        )
        FluentSecondaryButton(text = "Tutup", onClick = onClose, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun CustomerExtendExpiredSheetContent(
    targetLabel: String,
    onCancel: () -> Unit,
    onConfirm: (addMonths: Int?, newExpiredDate: String?) -> Unit
) {
    val defaultExpiry = remember { com.example.ui.FilterDateUtils.plusMonthsIso(months = 12) }
    var modeAddMonths by remember { mutableStateOf(true) }
    var months by remember { mutableIntStateOf(12) }
    var customDate by remember { mutableStateOf(defaultExpiry) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column {
            Text("Perpanjang Masa Berlaku Member", style = MaterialTheme.typography.titleMedium)
            Text(
                "Berlaku untuk $targetLabel.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (errorMsg != null) {
            FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FluentPillButton("Tambah Bulan", selected = modeAddMonths, onClick = { modeAddMonths = true }, modifier = Modifier.weight(1f))
            FluentPillButton("Tanggal Spesifik", selected = !modeAddMonths, onClick = { modeAddMonths = false }, modifier = Modifier.weight(1f))
        }
        if (modeAddMonths) {
            FluentFormSection(title = "Durasi Perpanjangan") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(3, 6, 12, 24).forEach { m ->
                        FluentPillButton(
                            text = "+$m Bln",
                            selected = months == m,
                            onClick = { months = m },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Jumlah Bulan", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    FluentStepper(value = months, onValueChange = { months = it.coerceIn(1, 120) })
                }
            }
        } else {
            FluentFormSection(title = "Tanggal Expired Baru") {
                FluentFieldLabel("Format YYYY-MM-DD", required = true)
                FluentTextBox(value = customDate, onValueChange = { customDate = it }, placeholder = defaultExpiry)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Perpanjang",
                leadingIcon = FluentIcons.Calendar,
                onClick = {
                    if (!modeAddMonths && !Regex("\\d{4}-\\d{2}-\\d{2}").matches(customDate.trim())) {
                        errorMsg = "Gunakan format tanggal YYYY-MM-DD (contoh: $defaultExpiry)."
                    } else {
                        onConfirm(
                            if (modeAddMonths) months else null,
                            if (!modeAddMonths) customDate.trim() else null
                        )
                    }
                },
                modifier = Modifier.weight(1f).testTag("confirm_extend_expired_button")
            )
        }
    }
}

@Composable
fun ResetPointsConfirmSheetContent(
    title: String,
    targetCount: Int,
    targetLabel: String,
    defaultReason: String,
    onCancel: () -> Unit,
    onConfirm: (alasan: String) -> Unit
) {
    val colors = FluentTheme.colors
    var reason by remember { mutableStateOf(defaultReason) }
    var typed by remember { mutableStateOf("") }
    val keyword = targetCount.toString()
    val matched = typed.trim() == keyword

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FluentIcon(resId = FluentIcons.WarningFilled, tint = colors.roseText, modifier = Modifier.size(20.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.roseText)
        }
        Text(
            "Saldo poin untuk $targetLabel akan direset menjadi 0 dan dicatat ke riwayat.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FluentFieldLabel("Alasan Reset Poin", required = true)
        FluentTextBox(value = reason, onValueChange = { reason = it }, placeholder = defaultReason)
        FluentFieldLabel("Ketik angka \"$keyword\" untuk konfirmasi keamanan", required = true)
        FluentTextBox(
            value = typed,
            onValueChange = { if (it.all(Char::isDigit)) typed = it },
            placeholder = keyword,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Reset Poin",
                enabled = matched && reason.isNotBlank(),
                containerColor = FluentRose,
                onClick = { onConfirm(reason.trim()) },
                modifier = Modifier.weight(1f).testTag("confirm_reset_points_button")
            )
        }
    }
}

@Composable
fun EmployeePointAdjustSheetContent(
    employeeName: String,
    onCancel: () -> Unit,
    onConfirm: (delta: Int, alasan: String) -> Unit
) {
    var isAdd by remember { mutableStateOf(true) }
    var amountText by remember { mutableStateOf("10") }
    var reason by remember { mutableStateOf("Penyesuaian poin jual manual") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column {
            Text("Sesuaikan Poin Karyawan", style = MaterialTheme.typography.titleMedium)
            Text(employeeName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (errorMsg != null) {
            FluentInfoBar(errorMsg.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMsg = null })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FluentPillButton("Tambah (+)", selected = isAdd, onClick = { isAdd = true }, modifier = Modifier.weight(1f))
            FluentPillButton("Kurangi (-)", selected = !isAdd, onClick = { isAdd = false }, modifier = Modifier.weight(1f))
        }
        FluentFieldLabel("Jumlah Poin", required = true)
        FluentTextBox(
            value = amountText,
            onValueChange = { if (it.all(Char::isDigit)) amountText = it },
            placeholder = "10",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        FluentFieldLabel("Keterangan / Alasan", required = true)
        FluentTextBox(value = reason, onValueChange = { reason = it }, placeholder = "Penyesuaian manual")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Simpan Poin",
                leadingIcon = FluentIcons.Save,
                onClick = {
                    val qty = amountText.toIntOrNull() ?: 0
                    if (qty <= 0) {
                        errorMsg = "Jumlah poin harus lebih dari 0."
                    } else {
                        onConfirm(if (isAdd) qty else -qty, reason.trim().ifBlank { "Penyesuaian poin" })
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun CustomerLoyaltyHistorySheetContent(
    customerCode: String,
    customerName: String,
    fallbackPoints: Int,
    fallbackExpired: String,
    onFetchHistory: suspend () -> CustomerLoyaltyHistory?,
    onPrintMemberCard: () -> Unit,
    onExtendExpired: () -> Unit,
    onResetPoints: () -> Unit,
    onClose: () -> Unit
) {
    val colors = FluentTheme.colors
    var loading by remember(customerCode) { mutableStateOf(true) }
    var history by remember(customerCode) { mutableStateOf<CustomerLoyaltyHistory?>(null) }

    LaunchedEffect(customerCode) {
        loading = true
        history = onFetchHistory()
        loading = false
    }

    val pts = history?.currentPoints ?: fallbackPoints
    val exp = history?.expiredDate?.ifBlank { fallbackExpired } ?: fallbackExpired

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column {
            Text("Loyalitas & Poin Member", style = MaterialTheme.typography.titleMedium)
            Text("$customerName ($customerCode)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = colors.inputBackground,
            border = BorderStroke(1.dp, colors.cardBorder)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Saldo Poin Aktif", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${FormatUtils.formatNumber(pts)} poin", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.accentBlue)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Masa Berlaku", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(exp.ifBlank { "-" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FluentSecondaryButton("Kartu PDF", leadingIcon = FluentIcons.PersonBadge, onClick = onPrintMemberCard, modifier = Modifier.weight(1f))
            FluentSecondaryButton("Perpanjang", leadingIcon = FluentIcons.Calendar, onClick = onExtendExpired, modifier = Modifier.weight(1f))
        }
        FluentSecondaryButton("Reset Poin Member", leadingIcon = FluentIcons.ArrowReset, onClick = onResetPoints, modifier = Modifier.fillMaxWidth())

        FluentFormSection(title = "Riwayat Poin Terbaru") {
            if (loading) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text("Memuat riwayat dari server...", style = MaterialTheme.typography.bodySmall)
                }
            } else {
                val historyEntries = history?.entries.orEmpty()
                if (historyEntries.isEmpty()) {
                    Text(
                        "Belum ada riwayat mutasi poin dari server untuk pelanggan ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    historyEntries.take(15).forEachIndexed { idx, entry ->
                    if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(entry.description, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text("${entry.date} • ${entry.refNo}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val sign = if (entry.pointsDelta >= 0) "+" else ""
                        Text(
                            text = "$sign${entry.pointsDelta} pt",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (entry.pointsDelta >= 0) colors.emeraldText else colors.roseText
                        )
                    }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))
        FluentSecondaryButton("Tutup", onClick = onClose, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun BulkReceiveWarehouseSheetContent(
    pendingCount: Int,
    warehouseOptions: List<String>,
    onCancel: () -> Unit,
    onConfirm: (warehouseNameOrCode: String) -> Unit
) {
    val options = remember(warehouseOptions) {
        warehouseOptions.filter { it.isNotBlank() }.distinct()
    }
    var selectedWarehouse by remember(options) { mutableStateOf(options.firstOrNull().orEmpty()) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column {
            Text("Terima PO Massal (GRN)", style = MaterialTheme.typography.titleMedium)
            Text(
                "Pilih gudang tujuan untuk menerima $pendingCount PO yang berstatus Menunggu / Dikirim.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FluentFormSection(title = "Gudang Penerimaan") {
            FluentFieldLabel("Gudang Tujuan")
            if (options.isNotEmpty()) {
                FluentDropdownChip(
                    selectedLabel = selectedWarehouse.ifBlank { options.first() },
                    options = options,
                    onSelect = { selectedWarehouse = it },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                FluentInfoBar(
                    message = "Daftar gudang belum termuat dari database. Server akan menggunakan gudang default.",
                    severity = InfoBarSeverity.INFO
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Terima $pendingCount PO",
                leadingIcon = FluentIcons.CheckmarkCircleFilled,
                onClick = { onConfirm(selectedWarehouse) },
                modifier = Modifier.weight(1.2f).testTag("confirm_bulk_receive_button")
            )
        }
    }
}
