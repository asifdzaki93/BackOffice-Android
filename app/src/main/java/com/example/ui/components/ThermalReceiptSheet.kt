package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.api.CashReportReceiptPayload
import com.example.data.api.ThermalReceiptPayload
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentReceiptInk
import com.example.ui.theme.FluentReceiptPaperBg
import com.example.ui.theme.FluentReceiptPaperBorder
import com.example.ui.theme.FluentTheme

private const val RECEIPT_RULE = "--------------------------------"

/**
 * Memformat payload struk penjualan ke teks thermal 32 kolom siap salin/bagikan.
 */
fun formatSaleThermalText(payload: ThermalReceiptPayload): String = buildString {
    val store = payload.storeName.ifBlank { "STRUK PENJUALAN" }
    appendLine(store.uppercase())
    if (payload.storeAddress.isNotBlank()) appendLine(payload.storeAddress)
    if (payload.storePhone.isNotBlank()) appendLine("Telp: ${payload.storePhone}")
    payload.headerLines.forEach { appendLine(it) }
    appendLine(RECEIPT_RULE)
    appendLine("No    : ${payload.noTrans}")
    appendLine("Tgl   : ${payload.tanggal}")
    appendLine("Kasir : ${payload.kasir}")
    appendLine("Plg   : ${payload.pelanggan}")
    appendLine("Bayar : ${payload.caraBayar}")
    appendLine(RECEIPT_RULE)
    payload.items.forEach { item ->
        val displayTitle = if (payload.fieldNamaStruk.equals("ALIAS", true) && item.alias.isNotBlank()) {
            item.alias
        } else {
            item.name
        }
        appendLine(displayTitle)
        val qtyStr = if (item.qty % 1.0 == 0.0) item.qty.toInt().toString() else item.qty.toString()
        val unitLabel = if (item.unit.isNotBlank()) " ${item.unit}" else ""
        appendLine("  $qtyStr$unitLabel x ${FormatUtils.formatRupiah(item.unitPrice)} = ${FormatUtils.formatRupiah(item.subtotal)}")
        if (item.discount > 0L) appendLine("  Diskon: -${FormatUtils.formatRupiah(item.discount)}")
    }
    appendLine(RECEIPT_RULE)
    appendLine("Subtotal   : ${FormatUtils.formatRupiah(payload.subtotal)}")
    if (payload.diskon > 0L) appendLine("Diskon     : -${FormatUtils.formatRupiah(payload.diskon)}")
    if (payload.pajak > 0L) appendLine("Pajak      : ${FormatUtils.formatRupiah(payload.pajak)}")
    if (payload.pembulatan != 0L) appendLine("Pembulatan : ${FormatUtils.formatRupiah(payload.pembulatan)}")
    appendLine("TOTAL      : ${FormatUtils.formatRupiah(payload.grandTotal)}")
    if (payload.dibayar > 0L) appendLine("Dibayar    : ${FormatUtils.formatRupiah(payload.dibayar)}")
    if (payload.kembali > 0L) appendLine("Kembali    : ${FormatUtils.formatRupiah(payload.kembali)}")
    if (payload.poinDidapat > 0 || payload.totalPoinPelanggan > 0) {
        appendLine(RECEIPT_RULE)
        if (payload.poinDidapat > 0) appendLine("Poin Baru    : +${payload.poinDidapat} poin")
        appendLine("Total Poin   : ${payload.totalPoinPelanggan} poin")
    }
    payload.promoVoucher?.let { v ->
        appendLine()
        appendLine(RECEIPT_RULE)
        appendLine("VOUCHER BELANJA")
        appendLine("Kode         : ${v.kodeVoucher}")
        appendLine("Potongan     : ${FormatUtils.formatRupiah(v.nominal)}")
        if (v.minBelanja > 0L) appendLine("Min. Belanja : ${FormatUtils.formatRupiah(v.minBelanja)}")
        if (v.berlakuSd.isNotBlank()) appendLine("Berlaku s/d  : ${v.berlakuSd}")
        if (v.keterangan.isNotBlank()) appendLine(v.keterangan)
        appendLine(RECEIPT_RULE)
    }
    if (payload.footerLines.isNotEmpty()) {
        appendLine(RECEIPT_RULE)
        payload.footerLines.forEach { appendLine(it) }
    }
}

/**
 * Memformat payload cetak thermal LAPORAN KASIR (`SETORAN_KASIR`).
 */
fun formatCashReportThermalText(payload: CashReportReceiptPayload): String = buildString {
    appendLine(payload.storeName.ifBlank { "LAPORAN KASIR" }.uppercase())
    if (payload.storeAddress.isNotBlank()) appendLine(payload.storeAddress)
    if (payload.storePhone.isNotBlank()) appendLine("Telp: ${payload.storePhone}")
    appendLine("LAPORAN SETORAN KASIR")
    appendLine(RECEIPT_RULE)
    appendLine("No     : ${payload.noTrans}")
    appendLine("Kasir  : ${payload.kasir}")
    appendLine("Buka   : ${payload.tglKeluar}")
    appendLine("Tutup  : ${payload.tglMasuk}")
    appendLine("Status : ${payload.status}")
    appendLine(RECEIPT_RULE)
    appendLine("RINGKASAN PENJUALAN (${payload.totalTransaksi} transaksi)")
    appendLine("Saldo Awal : ${FormatUtils.formatRupiah(payload.saldoAwal)}")
    appendLine("Tunai      : ${FormatUtils.formatRupiah(payload.totalTunai)}")
    if (payload.totalRetur > 0L) appendLine("Retur      : -${FormatUtils.formatRupiah(payload.totalRetur)}")
    if (payload.totalKredit > 0L) appendLine("Kredit     : ${FormatUtils.formatRupiah(payload.totalKredit)}")
    if (payload.totalKartu > 0L) appendLine("Kartu/QRIS : ${FormatUtils.formatRupiah(payload.totalKartu)}")
    if (payload.totalVoucher > 0L) appendLine("Voucher    : ${FormatUtils.formatRupiah(payload.totalVoucher)}")
    if (payload.totalPoin > 0L) appendLine("Poin       : ${FormatUtils.formatRupiah(payload.totalPoin)}")
    if (payload.tunaiLines.isNotEmpty()) {
        appendLine(RECEIPT_RULE)
        appendLine("RINCIAN UANG TUNAI")
        payload.tunaiLines.forEach { l ->
            val desc = l.keterangan.ifBlank { l.label }
            appendLine("$desc (${l.qty}x ${FormatUtils.formatRupiah(l.nominal)}) = ${FormatUtils.formatRupiah(l.subtotal)}")
        }
    }
    if (payload.keluarLines.isNotEmpty()) {
        appendLine(RECEIPT_RULE)
        appendLine("UANG KELUAR")
        payload.keluarLines.forEach { l ->
            val desc = l.keterangan.ifBlank { l.label }
            appendLine("$desc = -${FormatUtils.formatRupiah(l.subtotal)}")
        }
    }
    appendLine(RECEIPT_RULE)
    appendLine("Total Keluar  : -${FormatUtils.formatRupiah(payload.totalKeluar)}")
    appendLine("Total Setoran : ${FormatUtils.formatRupiah(payload.totalSetor)}")
    val selSign = if (payload.selisih > 0L) "+" else ""
    appendLine("Selisih       : $selSign${FormatUtils.formatRupiah(payload.selisih)}")
    if (payload.catatan.isNotBlank()) {
        appendLine(RECEIPT_RULE)
        appendLine("Catatan: ${payload.catatan}")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThermalReceiptBottomSheet(
    title: String,
    isLoading: Boolean,
    errorMessage: String?,
    receiptText: String?,
    voucherSlip: @Composable (() -> Unit)? = null,
    onRetry: () -> Unit,
    onOpenPdf: (() -> Unit)? = null,
    onNotify: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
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
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
                .testTag("thermal_receipt_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                StatusBadge(
                    text = "Siap Cetak",
                    textColor = colors.accentBlue,
                    backgroundColor = colors.navPillActiveBg
                )
            }

            when {
                isLoading -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.inputBackground,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("Menyiapkan tampilan struk...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                !errorMessage.isNullOrBlank() -> {
                    FluentInfoBar(errorMessage, InfoBarSeverity.ERROR)
                    FluentSecondaryButton(
                        text = "Coba Lagi",
                        onClick = onRetry,
                        modifier = Modifier.fillMaxWidth().testTag("thermal_receipt_retry_btn")
                    )
                }
                receiptText != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 390.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth().testTag("thermal_receipt_paper"),
                            shape = RoundedCornerShape(10.dp),
                            color = FluentReceiptPaperBg,
                            border = BorderStroke(1.dp, FluentReceiptPaperBorder),
                            shadowElevation = 1.dp
                        ) {
                            Text(
                                text = receiptText,
                                modifier = Modifier.padding(14.dp),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = FluentReceiptInk,
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                            )
                        }
                        voucherSlip?.invoke()
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FluentSecondaryButton(
                            text = "Salin Struk",
                            leadingIcon = FluentIcons.DocumentTable,
                            onClick = {
                                clipboard.setText(AnnotatedString(receiptText))
                                onNotify("Isi struk berhasil disalin.")
                            },
                            modifier = Modifier.weight(1f).testTag("thermal_receipt_copy_btn")
                        )
                        FluentPrimaryButton(
                            text = "Bagikan",
                            leadingIcon = FluentIcons.Share,
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, title)
                                    putExtra(Intent.EXTRA_TEXT, receiptText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Bagikan Struk"))
                            },
                            modifier = Modifier.weight(1f).testTag("thermal_receipt_share_btn")
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onOpenPdf != null) {
                    FluentSecondaryButton(
                        text = "Lihat PDF",
                        leadingIcon = FluentIcons.DocumentPdf,
                        onClick = onOpenPdf,
                        modifier = Modifier.weight(1f).testTag("thermal_receipt_open_pdf_btn")
                    )
                }
                FluentSecondaryButton(
                    text = "Tutup",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).testTag("thermal_receipt_close_btn")
                )
            }
        }
    }
}

@Composable
fun PromoVoucherSlipCard(
    kodeVoucher: String,
    nominal: Long,
    minBelanja: Long,
    berlakuSd: String,
    keterangan: String
) {
    val colors = FluentTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("thermal_receipt_voucher_slip"),
        shape = RoundedCornerShape(10.dp),
        color = colors.amberBg,
        border = BorderStroke(1.2.dp, colors.amberText.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "VOUCHER BELANJA",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = colors.amberText
            )
            Text(
                text = kodeVoucher,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Potongan ${FormatUtils.formatRupiah(nominal)}",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = colors.amberText
            )
            if (minBelanja > 0L || berlakuSd.isNotBlank()) {
                Text(
                    text = listOfNotNull(
                        minBelanja.takeIf { it > 0L }?.let { "Min. ${FormatUtils.formatRupiah(it)}" },
                        berlakuSd.takeIf { it.isNotBlank() }?.let { "s/d $it" }
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.amberText.copy(alpha = 0.9f),
                    textAlign = TextAlign.Center
                )
            }
            if (keterangan.isNotBlank()) {
                Text(
                    text = keterangan,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.amberText,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
