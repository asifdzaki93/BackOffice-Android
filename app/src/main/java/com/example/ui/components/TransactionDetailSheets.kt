package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BilyetGiroEntity
import com.example.data.InstallmentPaymentEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.SaleEntity
import com.example.data.TransactionReturnEntity
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentAmber
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentRose
import com.example.ui.theme.FluentTheme

@Composable
fun EnhancedSaleDetailSheet(
    sale: SaleEntity,
    installments: List<InstallmentPaymentEntity>,
    onPrintPdf: () -> Unit,
    onOpenReturn: () -> Unit,
    onOpenInstallment: () -> Unit,
    onClose: () -> Unit
) {
    val colors = FluentTheme.colors
    val (badgeText, badgeBg) = when (sale.status) {
        "Lunas" -> colors.emeraldText to colors.emeraldBg
        "Belum Lunas", "Pending" -> colors.amberText to colors.amberBg
        else -> colors.roseText to colors.roseBg
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Rincian Penjualan — ${sale.id}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "${sale.customer} • ${FilterDateUtils.formatShortDate(sale.dateIso)} • ${sale.method}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Kasir: ${sale.cashier}${if (sale.dueDateIso.isNotBlank()) " • Jatuh Tempo: ${FilterDateUtils.formatShortDate(sale.dueDateIso)}" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusBadge(text = sale.status, textColor = badgeText, backgroundColor = badgeBg)
        }

        if (sale.notes.isNotBlank()) {
            FluentInfoBar("Catatan: ${sale.notes}", InfoBarSeverity.INFO)
        }

        FluentFormSection(title = "Daftar Barang (${sale.itemsList.size})") {
            sale.itemsList.forEachIndexed { idx, line ->
                if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(line, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text("Tercatat", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = colors.emeraldText)
                }
            }
        }

        FluentFormSection(title = "Ringkasan Pembayaran") {
            if (sale.discount > 0L) {
                TxSummaryRow("Diskon", "- ${FormatUtils.formatRupiah(sale.discount)}", MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (sale.tax > 0L) {
                TxSummaryRow("Pajak (PPN)", "+ ${FormatUtils.formatRupiah(sale.tax)}", MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TxSummaryRow("Total Transaksi", FormatUtils.formatRupiah(sale.total), colors.accentBlue, bold = true)
            if (sale.isReceivable || sale.remainingBalance > 0L) {
                HorizontalDivider(color = colors.dividerColor)
                TxSummaryRow("Sudah Dibayar", FormatUtils.formatRupiah(sale.paidAmount), colors.emeraldText)
                TxSummaryRow(
                    label = "Sisa Piutang",
                    value = FormatUtils.formatRupiah(sale.remainingBalance),
                    color = if (sale.remainingBalance > 0L) colors.roseText else colors.emeraldText,
                    bold = true
                )
            }
        }

        if (installments.isNotEmpty() || sale.isReceivable) {
            TxInstallmentHistorySection(
                title = "Jadwal & Riwayat Cicilan Piutang",
                dueDateIso = sale.dueDateIso,
                installments = installments
            )
        }

        // Aksi operasional lengkap
        if (sale.remainingBalance > 0L && sale.status != "Batal") {
            FluentPrimaryButton(
                text = "Bayar Cicilan Piutang",
                leadingIcon = FluentIcons.Money,
                containerColor = FluentEmerald,
                onClick = onOpenInstallment,
                modifier = Modifier.fillMaxWidth().testTag("sale_detail_pay_installment")
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton(
                text = "Cetak PDF",
                leadingIcon = FluentIcons.Print,
                onClick = onPrintPdf,
                modifier = Modifier.weight(1f).testTag("sale_detail_print_pdf")
            )
            if (sale.status != "Batal" && sale.itemsList.isNotEmpty()) {
                FluentSecondaryButton(
                    text = "Retur Jual",
                    leadingIcon = FluentIcons.ArrowReset,
                    onClick = onOpenReturn,
                    modifier = Modifier.weight(1f).testTag("sale_detail_return")
                )
            } else {
                FluentPrimaryButton(
                    text = "Tutup",
                    onClick = onClose,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun ReturnDetailSheet(
    ret: TransactionReturnEntity,
    onJumpToRef: () -> Unit,
    onPrintPdf: () -> Unit,
    onClose: () -> Unit
) {
    val colors = FluentTheme.colors
    val isSaleReturn = ret.returnType == "SALE"
    val refActionTitle = if (isSaleReturn) "Buka Nota Asal" else "Buka Pembelian Asal"
    val partyLabel = if (isSaleReturn) "Pelanggan" else "Pemasok"

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${if (isSaleReturn) "Retur Penjualan" else "Retur Pembelian"} — ${ret.id}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$partyLabel: ${ret.partyName} • ${FilterDateUtils.formatShortDate(ret.dateIso)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusBadge(text = ret.status, textColor = colors.emeraldText, backgroundColor = colors.emeraldBg)
        }

        JumpToRefLinkCard(
            title = refActionTitle,
            refNumber = ret.refNumber,
            onClick = onJumpToRef
        )

        if (ret.reason.isNotBlank()) {
            FluentInfoBar("Alasan Retur: ${ret.reason}", InfoBarSeverity.WARNING)
        }

        FluentFormSection(title = "Barang Diretur (${ret.itemsList.size})") {
            ret.itemsList.forEachIndexed { idx, line ->
                if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(line, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text(
                        text = if (isSaleReturn) "+Stok" else "-Stok",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isSaleReturn) colors.emeraldText else colors.amberText
                    )
                }
            }
        }

        FluentFormSection {
            TxSummaryRow("Total Nilai Retur", FormatUtils.formatRupiah(ret.total), colors.roseText, bold = true)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton(
                text = "Cetak PDF",
                leadingIcon = FluentIcons.Print,
                onClick = onPrintPdf,
                modifier = Modifier.weight(1f).testTag("return_detail_print_pdf")
            )
            FluentPrimaryButton(
                text = "Tutup",
                onClick = onClose,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun EnhancedPoDetailSheet(
    po: PurchaseOrderEntity,
    installments: List<InstallmentPaymentEntity>,
    onReceiveGrn: () -> Unit,
    onDeletePending: () -> Unit,
    onOpenReturn: () -> Unit,
    onOpenInstallment: () -> Unit,
    onPrintPdf: () -> Unit,
    onClose: () -> Unit
) {
    val colors = FluentTheme.colors
    val isReceived = po.status == "Diterima"
    val (statusText, statusBg) = when (po.status) {
        "Diterima" -> colors.emeraldText to colors.emeraldBg
        "Dikirim" -> colors.accentBlue to colors.navPillActiveBg
        else -> colors.amberText to colors.amberBg
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Rincian Pembelian — ${po.poNumber}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "${po.supplier} • ${po.warehouse}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Tgl: ${FilterDateUtils.formatShortDate(po.dateIso)} • ${po.paymentMethod} • ETA: ${po.eta}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusBadge(text = po.status, textColor = statusText, backgroundColor = statusBg)
        }

        if (po.notes.isNotBlank()) {
            FluentInfoBar("Catatan: ${po.notes}", InfoBarSeverity.INFO)
        }

        FluentFormSection(title = "Daftar Barang Pesanan (${po.itemsList.size})") {
            if (po.itemsList.isEmpty()) {
                Text(
                    text = "Tidak ada rincian item spesifik.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                po.itemsList.forEachIndexed { idx, line ->
                    if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(line, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(
                            text = if (isReceived) "Diterima" else "Dipesan",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isReceived) colors.emeraldText else colors.amberText
                        )
                    }
                }
            }
        }

        FluentFormSection(title = "Ringkasan Keuangan & Hutang") {
            TxSummaryRow("Total Nilai PO", FormatUtils.formatRupiah(po.total), colors.accentBlue, bold = true)
            TxSummaryRow("Sudah Dibayar", FormatUtils.formatRupiah(po.paidAmount), colors.emeraldText)
            TxSummaryRow(
                label = "Sisa Hutang (${po.paymentStatus})",
                value = FormatUtils.formatRupiah(po.remainingDebt),
                color = if (po.remainingDebt > 0L) colors.roseText else colors.emeraldText,
                bold = true
            )
            if (po.dueDateIso.isNotBlank()) {
                TxSummaryRow("Jatuh Tempo", FilterDateUtils.formatShortDate(po.dueDateIso), MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (installments.isNotEmpty() || po.remainingDebt > 0L) {
            TxInstallmentHistorySection(
                title = "Jadwal & Riwayat Cicilan Hutang",
                dueDateIso = po.dueDateIso,
                installments = installments
            )
        }

        // Primary Operational Actions
        if (!isReceived) {
            FluentPrimaryButton(
                text = "Terima Barang (GRN)",
                leadingIcon = FluentIcons.CheckmarkCircleFilled,
                containerColor = FluentEmerald,
                onClick = onReceiveGrn,
                modifier = Modifier.fillMaxWidth().testTag("po_detail_receive_grn")
            )
        } else if (po.remainingDebt > 0L) {
            FluentPrimaryButton(
                text = "Bayar Cicilan Hutang",
                leadingIcon = FluentIcons.Money,
                containerColor = FluentEmerald,
                onClick = onOpenInstallment,
                modifier = Modifier.fillMaxWidth().testTag("po_detail_pay_payable")
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton(
                text = "Cetak PDF",
                leadingIcon = FluentIcons.Print,
                onClick = onPrintPdf,
                modifier = Modifier.weight(1f).testTag("po_detail_print_pdf")
            )
            if (isReceived && po.itemsList.isNotEmpty()) {
                FluentSecondaryButton(
                    text = "Retur Beli",
                    leadingIcon = FluentIcons.ArrowReset,
                    onClick = onOpenReturn,
                    modifier = Modifier.weight(1f).testTag("po_detail_return")
                )
            } else if (!isReceived) {
                FluentPrimaryButton(
                    text = "Hapus PO",
                    leadingIcon = FluentIcons.Delete,
                    containerColor = FluentRose,
                    onClick = onDeletePending,
                    modifier = Modifier.weight(1f).testTag("po_detail_delete_pending")
                )
            } else {
                FluentPrimaryButton(text = "Tutup", onClick = onClose, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun BilyetGiroDetailSheet(
    giro: BilyetGiroEntity,
    onJumpToPo: () -> Unit,
    onMarkCleared: () -> Unit,
    onMarkRejected: () -> Unit,
    onPrintPdf: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = FluentTheme.colors
    val (statusText, statusBg) = when (giro.status) {
        "Cair" -> colors.emeraldText to colors.emeraldBg
        "Tolak" -> colors.roseText to colors.roseBg
        else -> colors.amberText to colors.amberBg
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Bilyet Giro — ${giro.giroNumber}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "${giro.bankName} • ${giro.supplier}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusBadge(text = giro.status, textColor = statusText, backgroundColor = statusBg)
        }

        if (giro.refPoNumber.isNotBlank()) {
            JumpToRefLinkCard(
                title = "Buka Pembelian Asal",
                refNumber = giro.refPoNumber,
                onClick = onJumpToPo
            )
        }

        FluentFormSection(title = "Rincian Warkat Giro") {
            TxSummaryRow("Bank Penerbit", giro.bankName, MaterialTheme.colorScheme.onSurface)
            TxSummaryRow("Pemasok Penerima", giro.supplier, MaterialTheme.colorScheme.onSurface)
            TxSummaryRow("Tanggal Terbit", FilterDateUtils.formatShortDate(giro.issueDateIso), MaterialTheme.colorScheme.onSurfaceVariant)
            TxSummaryRow("Tanggal Jatuh Tempo", FilterDateUtils.formatShortDate(giro.dueDateIso), colors.amberText, bold = true)
            HorizontalDivider(color = colors.dividerColor)
            TxSummaryRow("Nominal Giro", FormatUtils.formatRupiah(giro.amount), colors.accentBlue, bold = true)
        }

        if (giro.notes.isNotBlank()) {
            FluentInfoBar("Catatan: ${giro.notes}", InfoBarSeverity.INFO)
        }

        if (giro.status == "Menunggu Cair") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentPrimaryButton(
                    text = "Tandai Cair",
                    leadingIcon = FluentIcons.CheckmarkCircleFilled,
                    containerColor = FluentEmerald,
                    onClick = onMarkCleared,
                    modifier = Modifier.weight(1f).testTag("giro_mark_cleared")
                )
                FluentPrimaryButton(
                    text = "Tandai Tolak",
                    leadingIcon = FluentIcons.WarningFilled,
                    containerColor = FluentAmber,
                    onClick = onMarkRejected,
                    modifier = Modifier.weight(1f).testTag("giro_mark_rejected")
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton(
                text = "Cetak PDF",
                leadingIcon = FluentIcons.Print,
                onClick = onPrintPdf,
                modifier = Modifier.weight(1f).testTag("giro_print_pdf")
            )
            FluentPrimaryButton(
                text = "Hapus Giro",
                leadingIcon = FluentIcons.Delete,
                containerColor = FluentRose,
                onClick = onDelete,
                modifier = Modifier.weight(1f).testTag("giro_delete")
            )
        }
    }
}

@Composable
private fun JumpToRefLinkCard(
    title: String,
    refNumber: String,
    onClick: () -> Unit
) {
    val colors = FluentTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("jump_to_ref_button"),
        shape = RoundedCornerShape(10.dp),
        color = colors.navPillActiveBg,
        border = BorderStroke(FluentTheme.alias.strokeWidthDefault, colors.accentBlue.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.accentBlue
                )
                Text(
                    text = "Referensi dokumen: $refNumber",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FluentIcon(
                resId = FluentIcons.ChevronRight,
                contentDescription = title,
                tint = colors.accentBlue,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun TxInstallmentHistorySection(
    title: String,
    dueDateIso: String,
    installments: List<InstallmentPaymentEntity>
) {
    val colors = FluentTheme.colors
    FluentFormSection(title = title) {
        if (dueDateIso.isNotBlank()) {
            TxSummaryRow("Jatuh Tempo Pelunasan", FilterDateUtils.formatShortDate(dueDateIso), colors.amberText)
        }
        if (installments.isEmpty()) {
            Text(
                text = "Belum ada catatan pembayaran cicilan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            installments.forEachIndexed { idx, pay ->
                if (idx > 0 || dueDateIso.isNotBlank()) HorizontalDivider(color = colors.dividerColor)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${FilterDateUtils.formatShortDate(pay.dateIso)} • ${pay.method}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (pay.notes.isNotBlank()) {
                            Text(
                                text = pay.notes,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = FormatUtils.formatRupiah(pay.amount),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.emeraldText
                    )
                }
            }
        }
    }
}

@Composable
private fun TxSummaryRow(
    label: String,
    value: String,
    color: Color,
    bold: Boolean = false
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = color
        )
    }
}
