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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.PurchasePriceHistoryEntity
import com.example.data.SaleEntity
import com.example.data.TransactionLineItem
import com.example.data.TransactionReturnEntity
import com.example.data.ai.ReceiptMasterMatcher
import com.example.data.api.InstallmentScheduleRow
import com.example.data.api.KasirDtoMappers
import com.example.data.api.ReceivablePaymentRules
import com.example.data.api.SaleCreditSummary
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentAmber
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentRose
import com.example.ui.theme.FluentTheme
import java.util.Locale

@Composable
fun EnhancedSaleDetailSheet(
    sale: SaleEntity,
    installments: List<InstallmentPaymentEntity>,
    catalogItems: List<MasterItemEntity> = emptyList(),
    creditSummary: SaleCreditSummary? = null,
    scheduleRows: List<InstallmentScheduleRow> = emptyList(),
    onPrintPdf: () -> Unit,
    onOpenThermalReceipt: (() -> Unit)? = null,
    onOpenReturn: () -> Unit,
    onOpenInstallment: () -> Unit,
    onPayInstallmentRow: ((InstallmentScheduleRow) -> Unit)? = null,
    onClose: () -> Unit
) {
    val colors = FluentTheme.colors
    val (badgeText, badgeBg) = when (sale.status) {
        "Lunas" -> colors.emeraldText to colors.emeraldBg
        "Belum Lunas", "Pending" -> colors.amberText to colors.amberBg
        else -> colors.roseText to colors.roseBg
    }
    val priceByNormName = androidx.compose.runtime.remember(catalogItems) {
        catalogItems.filter { it.price > 0L }.associate {
            ReceiptMasterMatcher.normalizeEntityName(it.name) to it.price
        }
    }
    val lines = androidx.compose.runtime.remember(sale.itemsSummary) { sale.lineItems }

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

        FluentFormSection(title = "Struk Penjualan (${lines.size})") {
            if (lines.isEmpty()) {
                Text(
                    text = "Tidak ada rincian item spesifik.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                lines.forEachIndexed { idx, line ->
                    if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                    val realizedUnit = line.resolvedUnitPrice
                    val realizedTotal = line.resolvedLineTotal
                    val fallbackUnit = if (realizedUnit == null && realizedTotal == null) {
                        resolveFallbackPrice(line.name, priceByNormName)
                    } else null
                    val displayUnit = realizedUnit ?: fallbackUnit
                    val displayTotal = realizedTotal ?: displayUnit?.let { it * line.qty }
                    ReceiptDetailLineRow(
                        line = line,
                        unitPrice = displayUnit,
                        lineTotal = displayTotal,
                        isEstimate = realizedUnit == null && fallbackUnit != null
                    )
                }
            }
        }

        val effectiveRemaining = creditSummary?.let { cs ->
            if (cs.sisaPiutang > 0L || sale.status == "Lunas") cs.sisaPiutang else sale.remainingBalance
        } ?: sale.remainingBalance
        val effectivePaid = creditSummary?.let { cs ->
            if (cs.sudahDibayar > 0L || sale.status == "Lunas") cs.sudahDibayar else sale.paidAmount
        } ?: sale.paidAmount

        FluentFormSection(title = "Ringkasan Pembayaran") {
            if (sale.discount > 0L) {
                TxSummaryRow("Diskon", "- ${FormatUtils.formatRupiah(sale.discount)}", MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (sale.tax > 0L) {
                TxSummaryRow("Pajak (PPN)", "+ ${FormatUtils.formatRupiah(sale.tax)}", MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TxSummaryRow("Total Transaksi", FormatUtils.formatRupiah(sale.total), colors.accentBlue, bold = true)
            if (creditSummary?.hasInitialPaymentBreakdown == true) {
                HorizontalDivider(color = colors.dividerColor)
                if (creditSummary.nilaiTunai > 0L) {
                    TxSummaryRow("Tunai", FormatUtils.formatRupiah(creditSummary.nilaiTunai), colors.emeraldText)
                }
                if (creditSummary.nilaiKartu > 0L) {
                    val cardLabel = if (creditSummary.jenisKartu.isNotBlank()) "Kartu / ${creditSummary.jenisKartu}" else "Kartu / QRIS"
                    TxSummaryRow(cardLabel, FormatUtils.formatRupiah(creditSummary.nilaiKartu), colors.emeraldText)
                }
                if (creditSummary.adminKartuNilai > 0L) {
                    val pctText = if (creditSummary.adminKartuPersen > 0.0) {
                        " (${formatPctCompact(creditSummary.adminKartuPersen)}%)"
                    } else ""
                    TxSummaryRow("Admin Kartu$pctText", FormatUtils.formatRupiah(creditSummary.adminKartuNilai), MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (creditSummary.nilaiVoucher > 0L) {
                    val vLabel = if (creditSummary.kodeVoucher.isNotBlank()) "Voucher (${creditSummary.kodeVoucher})" else "Voucher"
                    TxSummaryRow(vLabel, FormatUtils.formatRupiah(creditSummary.nilaiVoucher), colors.emeraldText)
                }
                if (creditSummary.nilaiPoin > 0L) {
                    val pLabel = if (creditSummary.poinTukar > 0) "Tukar Poin (${creditSummary.poinTukar} pt)" else "Tukar Poin"
                    TxSummaryRow(pLabel, FormatUtils.formatRupiah(creditSummary.nilaiPoin), colors.emeraldText)
                }
            }
            val isNonCashSettled = sale.status == "Lunas" &&
                effectivePaid > 0L &&
                creditSummary?.hasInitialPaymentBreakdown != true &&
                KasirDtoMappers.classifyPaymentMethod(sale.method) != KasirDtoMappers.PaymentBucket.CASH
            if (sale.isReceivable || effectiveRemaining > 0L) {
                HorizontalDivider(color = colors.dividerColor)
                TxSummaryRow("Sudah Dibayar", FormatUtils.formatRupiah(effectivePaid), colors.emeraldText)
                TxSummaryRow(
                    label = "Sisa Piutang",
                    value = FormatUtils.formatRupiah(effectiveRemaining),
                    color = if (effectiveRemaining > 0L) colors.roseText else colors.emeraldText,
                    bold = true
                )
            } else if (isNonCashSettled) {
                HorizontalDivider(color = colors.dividerColor)
                TxSummaryRow("Dibayar (${sale.method})", FormatUtils.formatRupiah(effectivePaid), colors.emeraldText)
            }
        }

        val expectedCreditTotal = creditSummary?.totalKredit?.takeIf { it > 0L } ?: sale.total
        if (effectivePaid > expectedCreditTotal && expectedCreditTotal > 0L) {
            FluentInfoBar(
                message = "Total pembayaran tercatat (${FormatUtils.formatRupiah(effectivePaid)}) melebihi total kredit (${FormatUtils.formatRupiah(expectedCreditTotal)}). Periksa riwayat transaksi di server.",
                severity = InfoBarSeverity.WARNING
            )
        }

        if (creditSummary?.hasCreditInfo == true) {
            CreditDetailSummarySection(creditSummary = creditSummary, sale = sale)
        }

        if (scheduleRows.isNotEmpty()) {
            InstallmentScheduleSection(
                title = "Jadwal & Riwayat Cicilan (${scheduleRows.count { it.isPaid }}/${scheduleRows.size} lunas)",
                dueDateIso = creditSummary?.tglJatuhTempo?.ifBlank { sale.dueDateIso } ?: sale.dueDateIso,
                rows = scheduleRows,
                canPay = sale.status != "Batal" && onPayInstallmentRow != null,
                onPayRow = { row -> onPayInstallmentRow?.invoke(row) }
            )
        } else if (installments.isNotEmpty() || sale.isReceivable) {
            TxInstallmentHistorySection(
                title = "Jadwal & Riwayat Cicilan Piutang",
                dueDateIso = sale.dueDateIso,
                installments = installments
            )
        }

        // Aksi operasional lengkap
        val hasUnpaidSchedule = scheduleRows.any { !it.isPaid }
        if ((effectiveRemaining > 0L || hasUnpaidSchedule) && sale.status != "Batal") {
            FluentPrimaryButton(
                text = "Bayar Cicilan Piutang",
                leadingIcon = FluentIcons.Money,
                containerColor = FluentEmerald,
                onClick = onOpenInstallment,
                modifier = Modifier.fillMaxWidth().testTag("sale_detail_pay_installment")
            )
        }

        if (onOpenThermalReceipt != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FluentSecondaryButton(
                    text = "Lihat Struk",
                    leadingIcon = FluentIcons.ReceiptRegular,
                    onClick = onOpenThermalReceipt,
                    modifier = Modifier.weight(1f).testTag("sale_detail_thermal_receipt")
                )
                FluentSecondaryButton(
                    text = "Lihat PDF",
                    leadingIcon = FluentIcons.DocumentPdf,
                    onClick = onPrintPdf,
                    modifier = Modifier.weight(1f).testTag("sale_detail_print_pdf")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (sale.status != "Batal" && sale.itemsList.isNotEmpty()) {
                    FluentSecondaryButton(
                        text = "Retur Jual",
                        leadingIcon = FluentIcons.ArrowReset,
                        onClick = onOpenReturn,
                        modifier = Modifier.weight(1f).testTag("sale_detail_return")
                    )
                }
                FluentPrimaryButton(
                    text = "Tutup",
                    onClick = onClose,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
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
}

@Composable
fun ReturnDetailSheet(
    ret: TransactionReturnEntity,
    onLoadDetail: (suspend () -> com.example.data.api.ReturnDetailData?)? = null,
    onJumpToRef: () -> Unit,
    onPrintPdf: () -> Unit,
    onClose: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val isSaleReturn = ret.returnType == "SALE"
    val refActionTitle = if (isSaleReturn) "Buka Nota Asal" else "Buka Pembelian Asal"
    val partyLabel = if (isSaleReturn) "Pelanggan" else "Pemasok"

    var liveDetail by remember(ret.id) { mutableStateOf<com.example.data.api.ReturnDetailData?>(null) }
    var isLoadingDetail by remember(ret.id) { mutableStateOf(onLoadDetail != null) }

    LaunchedEffect(ret.id) {
        if (onLoadDetail != null) {
            isLoadingDetail = true
            liveDetail = onLoadDetail()
            isLoadingDetail = false
        }
    }

    val effectiveRef = liveDetail?.refNo?.takeIf { it.isNotBlank() && it != "-" } ?: ret.refNumber
    val effectiveParty = liveDetail?.partyName?.takeIf { it.isNotBlank() } ?: ret.partyName
    val effectiveDate = liveDetail?.dateIso?.takeIf { it.isNotBlank() } ?: ret.dateIso
    val effectiveStatus = liveDetail?.status?.takeIf { it.isNotBlank() } ?: ret.status
    val effectiveTotal = liveDetail?.total?.takeIf { it > 0L } ?: ret.total
    val effectiveReason = liveDetail?.reason?.takeIf { it.isNotBlank() } ?: ret.reason
    val settlementMethod = liveDetail?.settlementMethod.orEmpty()
    val liveItems = liveDetail?.items.orEmpty()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    text = "$partyLabel: $effectiveParty • ${FilterDateUtils.formatShortDate(effectiveDate)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusBadge(text = effectiveStatus, textColor = colors.emeraldText, backgroundColor = colors.emeraldBg)
        }

        JumpToRefLinkCard(
            title = refActionTitle,
            refNumber = effectiveRef,
            onClick = onJumpToRef
        )

        if (settlementMethod.isNotBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = alias.neutralBackground1,
                border = BorderStroke(1.dp, alias.neutralStroke2)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isSaleReturn) "Metode Refund" else "Metode Penyelesaian",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    StatusBadge(
                        text = settlementMethod,
                        textColor = alias.brandForeground1,
                        backgroundColor = alias.brandBackground2.copy(alpha = 0.55f)
                    )
                }
            }
        }

        if (effectiveReason.isNotBlank()) {
            FluentInfoBar("Alasan Retur: $effectiveReason", InfoBarSeverity.WARNING)
        }

        FluentFormSection(title = "Barang Diretur (${if (liveItems.isNotEmpty()) liveItems.size else ret.itemsList.size})") {
            if (isLoadingDetail && liveItems.isEmpty() && ret.itemsList.isEmpty()) {
                Text(
                    text = "Memuat rincian barang retur...",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (liveItems.isNotEmpty()) {
                liveItems.forEachIndexed { idx, line ->
                    if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(line.namaBarang, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text(
                                text = "${formatCompactQty(line.qty)} ${line.satuan} × ${FormatUtils.formatRupiah(line.harga)}".trim(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = FormatUtils.formatRupiah(line.subtotal),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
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
        }

        FluentFormSection {
            TxSummaryRow("Total Nilai Retur", FormatUtils.formatRupiah(effectiveTotal), colors.roseText, bold = true)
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
    catalogItems: List<MasterItemEntity> = emptyList(),
    priceHistory: List<PurchasePriceHistoryEntity> = emptyList(),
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
    val lines = androidx.compose.runtime.remember(po.itemsSummary) { po.lineItems }
    val historyByNormName = androidx.compose.runtime.remember(priceHistory) {
        priceHistory.filter { it.lastUnitPrice > 0L }.associate {
            ReceiptMasterMatcher.normalizeEntityName(it.itemName) to it.lastUnitPrice
        }
    }
    val costByNormName = androidx.compose.runtime.remember(catalogItems) {
        catalogItems.filter { it.cost > 0L }.associate {
            ReceiptMasterMatcher.normalizeEntityName(it.name) to it.cost
        }
    }
    val computedLinesTotal = androidx.compose.runtime.remember(lines, historyByNormName, costByNormName, isReceived) {
        lines.mapNotNull { line ->
            val resolvedUnit = line.resolvedUnitPrice
                ?: resolveFallbackPrice(line.name, historyByNormName)
                ?: resolveFallbackPrice(line.name, costByNormName)
            line.resolvedLineTotal ?: resolvedUnit?.let { it * line.qty }
        }.takeIf { it.isNotEmpty() }?.sum()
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

        FluentFormSection(
            title = if (isReceived) {
                "Struk Realisasi Pembelian (${lines.size})"
            } else {
                "Struk Estimasi Pesanan (${lines.size})"
            }
        ) {
            if (lines.isEmpty()) {
                Text(
                    text = "Tidak ada rincian item spesifik.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                lines.forEachIndexed { idx, line ->
                    if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                    val realizedUnit = line.resolvedUnitPrice
                    val realizedTotal = line.resolvedLineTotal
                    val historyUnit = resolveFallbackPrice(line.name, historyByNormName)
                    val catalogCost = resolveFallbackPrice(line.name, costByNormName)

                    val displayUnit = if (isReceived) {
                        realizedUnit ?: historyUnit ?: catalogCost
                    } else {
                        historyUnit ?: realizedUnit ?: catalogCost
                    }
                    val displayTotal = if (isReceived && realizedTotal != null) {
                        realizedTotal
                    } else {
                        displayUnit?.let { it * line.qty }
                    }
                    val isEstimateLine = if (isReceived) realizedUnit == null && realizedTotal == null && displayUnit != null else displayUnit != null

                    ReceiptDetailLineRow(
                        line = line,
                        unitPrice = displayUnit,
                        lineTotal = displayTotal,
                        isEstimate = isEstimateLine
                    )
                }
                if (computedLinesTotal != null && computedLinesTotal > 0L) {
                    HorizontalDivider(color = colors.dividerColor)
                    TxSummaryRow(
                        label = if (isReceived) "Subtotal Realisasi Baris" else "Total Estimasi Beli Terakhir",
                        value = FormatUtils.formatRupiah(computedLinesTotal),
                        color = if (isReceived) colors.accentBlue else colors.amberText,
                        bold = true
                    )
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
    onDelete: () -> Unit,
    onEdit: (() -> Unit)? = null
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

        if (onEdit != null) {
            FluentSecondaryButton(
                text = "Edit Nominal / Jatuh Tempo",
                leadingIcon = FluentIcons.Edit,
                onClick = onEdit,
                modifier = Modifier.fillMaxWidth().testTag("giro_edit_button")
            )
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

private fun formatPctCompact(value: Double): String {
    return if (value % 1.0 == 0.0) {
        value.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
}

@Composable
private fun CreditDetailSummarySection(
    creditSummary: SaleCreditSummary,
    sale: SaleEntity
) {
    val colors = FluentTheme.colors
    FluentFormSection(title = "Rincian Kredit & Biaya") {
        if (creditSummary.piutangLalu > 0L) {
            TxSummaryRow("Piutang Lalu", FormatUtils.formatRupiah(creditSummary.piutangLalu), MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (creditSummary.kreditPokok > 0L) {
            TxSummaryRow("Kredit Pokok", FormatUtils.formatRupiah(creditSummary.kreditPokok), MaterialTheme.colorScheme.onSurface)
        }
        if (creditSummary.jenisJatuhTempo.isNotBlank()) {
            TxSummaryRow("Jenis Jatuh Tempo", creditSummary.jenisJatuhTempo, MaterialTheme.colorScheme.onSurface)
        }
        val dueIso = creditSummary.tglJatuhTempo.ifBlank { sale.dueDateIso }
        if (dueIso.isNotBlank()) {
            TxSummaryRow("Jatuh Tempo Induk", FilterDateUtils.formatShortDate(dueIso), colors.amberText)
        }
        if (creditSummary.biayaAdminNilai > 0L || creditSummary.biayaAdminPersen > 0.0) {
            val adminVal = buildString {
                if (creditSummary.biayaAdminPersen > 0.0) {
                    append(formatPctCompact(creditSummary.biayaAdminPersen))
                    append("%")
                }
                if (creditSummary.biayaAdminPersen > 0.0 && creditSummary.biayaAdminNilai > 0L) append(" • ")
                if (creditSummary.biayaAdminNilai > 0L) append(FormatUtils.formatRupiah(creditSummary.biayaAdminNilai))
            }
            TxSummaryRow("Biaya Admin Kredit", adminVal, MaterialTheme.colorScheme.onSurface)
        }
        if (creditSummary.jmlCicilan > 0) {
            val progressText = if (creditSummary.cicilanTerbayar > 0) {
                "${creditSummary.cicilanTerbayar}/${creditSummary.jmlCicilan} termin lunas"
            } else {
                "${creditSummary.jmlCicilan} termin"
            }
            TxSummaryRow("Tenor Cicilan", progressText, MaterialTheme.colorScheme.onSurface)
        }
        if (creditSummary.totalKredit > 0L) {
            HorizontalDivider(color = colors.dividerColor)
            TxSummaryRow("Total Kredit", FormatUtils.formatRupiah(creditSummary.totalKredit), colors.accentBlue, bold = true)
        }
    }
}

@Composable
private fun InstallmentScheduleSection(
    title: String,
    dueDateIso: String,
    rows: List<InstallmentScheduleRow>,
    canPay: Boolean,
    onPayRow: (InstallmentScheduleRow) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    FluentFormSection(title = title) {
        if (dueDateIso.isNotBlank()) {
            TxSummaryRow("Jatuh Tempo Pelunasan", FilterDateUtils.formatShortDate(dueDateIso), colors.amberText)
        }
        rows.forEachIndexed { idx, row ->
            if (idx > 0 || dueDateIso.isNotBlank()) {
                HorizontalDivider(color = colors.dividerColor)
            }
            val (statusText, statusBg) = when {
                row.isPaid -> colors.emeraldText to colors.emeraldBg
                row.isPartial -> colors.amberText to colors.amberBg
                row.isOverdue || row.status.equals("Jatuh Tempo", ignoreCase = true) -> colors.roseText to colors.roseBg
                else -> alias.neutralForeground2 to alias.neutralBackground3
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Cicilan #${row.setoranKe}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = alias.neutralForeground1,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        StatusBadge(
                            text = row.status,
                            textColor = statusText,
                            backgroundColor = statusBg
                        )
                    }
                    Text(
                        text = FormatUtils.formatRupiah(row.jmlTagihan),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = if (row.isPaid) colors.emeraldText else alias.neutralForeground1
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        val dateLine = buildString {
                            if (row.tglJatuhTempo.isNotBlank()) {
                                append("JT ")
                                append(FilterDateUtils.formatShortDate(row.tglJatuhTempo))
                            }
                            if (row.tglBayar.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append("Bayar ")
                                append(FilterDateUtils.formatShortDate(row.tglBayar))
                            }
                            if (row.caraBayar.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(row.caraBayar)
                            }
                        }
                        if (dateLine.isNotBlank()) {
                            Text(
                                text = dateLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (row.isPartial || (!row.isPaid && row.effectiveRemaining != row.jmlTagihan)) {
                            Text(
                                text = "Terbayar ${FormatUtils.formatRupiah(row.jmlBayar)} • Sisa ${FormatUtils.formatRupiah(row.effectiveRemaining)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.amberText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (row.potongan > 0L || row.denda > 0L) {
                            val adjText = buildList {
                                if (row.potongan > 0L) add("Potongan ${FormatUtils.formatRupiah(row.potongan)}")
                                if (row.denda > 0L) add("Denda ${FormatUtils.formatRupiah(row.denda)}")
                            }.joinToString(" • ")
                            Text(
                                text = adjText,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val cleanNote = ReceivablePaymentRules.cleanRedundantMethodNote(row.keterangan, row.caraBayar)
                        if (cleanNote.isNotBlank()) {
                            Text(
                                text = cleanNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (canPay && !row.isPaid) {
                        Surface(
                            onClick = { onPayRow(row) },
                            shape = RoundedCornerShape(8.dp),
                            color = colors.emeraldBg,
                            border = BorderStroke(1.dp, colors.emeraldText.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("pay_schedule_row_${row.setoranKe}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Bayar",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.emeraldText
                                )
                            }
                        }
                    }
                }
            }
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
        val uniqueInstallments = androidx.compose.runtime.remember(installments) {
            val deduped = installments.distinctBy { pay ->
                val rawId = pay.id.trim()
                if (rawId.isNotBlank()) "id:$rawId"
                else "sig:${pay.dateIso}|${pay.amount}|${pay.method.lowercase()}|${pay.notes.trim().lowercase()}"
            }
            val hasScheduleLabels = deduped.any { it.notes.contains("Cicilan #", ignoreCase = true) || it.id.contains("-C") }
            if (hasScheduleLabels) {
                deduped.sortedWith(compareBy<InstallmentPaymentEntity>({ it.dateIso }, { it.id }))
            } else {
                deduped
            }
        }
        if (uniqueInstallments.isEmpty()) {
            Text(
                text = "Belum ada catatan pembayaran cicilan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            uniqueInstallments.forEachIndexed { idx, pay ->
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
            style = (if (bold) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall)
                .copy(fontFeatureSettings = "tnum"),
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = color
        )
    }
}

private fun resolveFallbackPrice(
    itemName: String,
    priceByNormName: Map<String, Long>
): Long? {
    if (priceByNormName.isEmpty()) return null
    val norm = ReceiptMasterMatcher.normalizeEntityName(itemName)
    if (norm.isBlank()) return null
    priceByNormName[norm]?.let { return it }
    return priceByNormName.entries.firstOrNull { (k, _) ->
        k.isNotBlank() && (k.contains(norm) || norm.contains(k))
    }?.value
}

@Composable
private fun ReceiptDetailLineRow(
    line: TransactionLineItem,
    unitPrice: Long?,
    lineTotal: Long?,
    isEstimate: Boolean
) {
    val alias = FluentTheme.alias
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = line.name,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = alias.neutralForeground1,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val multiplierText = buildString {
                if (isEstimate) append("Est. ")
                append(line.qty)
                append(" × ")
                append(unitPrice?.let { FormatUtils.formatRupiah(it) } ?: "—")
            }
            Text(
                text = multiplierText,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = lineTotal?.let { FormatUtils.formatRupiah(it) } ?: "—",
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = if (lineTotal != null) alias.neutralForeground1 else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
