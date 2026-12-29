package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.PurchaseOrderEntity
import com.example.ui.FormatUtils
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.theme.FluentTheme
import java.net.URLEncoder
import kotlin.math.abs
import kotlin.math.ceil

/**
 * Snapshot ringan hasil transaksi pembelian yang baru selesai disimpan
 * untuk ditampilkan di layar Struk & Transaksi Selesai (05), dicetak PDF,
 * maupun dibagikan lewat WhatsApp tanpa mengubah skema database.
 */
data class CommittedPurchaseReceipt(
    val documentNumber: String,
    val timestampLabel: String,
    val supplierName: String,
    val supplierWhatsapp: String,
    val warehouse: String,
    val paymentMethod: String,
    val isTempo: Boolean,
    val subtotal: Long,
    val discount: Long,
    val otherCost: Long,
    val totalAmount: Long,
    val paidAmount: Long,
    val changeOrDebtAmount: Long,
    val itemCount: Int,
    val totalQty: Int,
    val itemNamesPreview: String,
    val poSnapshot: PurchaseOrderEntity,
    val isSyncedRemote: Boolean = true
)

/**
 * Ubin ikon/monogram kategori Fluent UI 2 untuk kartu produk di Katalog & Keranjang
 * karena master barang belum menyimpan URL foto produk.
 */
@Composable
fun FluentCategoryProductTile(
    productName: String,
    category: String = "",
    size: Dp = 44.dp,
    cornerRadius: Dp = 12.dp,
    showMonogram: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val bucket = abs((category.ifBlank { productName }).trim().lowercase().hashCode()) % 4
    val (bg, fg, iconRes) = when (bucket) {
        0 -> Triple(colors.navPillActiveBg, colors.accentBlue, FluentIcons.BoxRegular)
        1 -> Triple(colors.emeraldBg, colors.emeraldText, FluentIcons.Tag)
        2 -> Triple(colors.amberBg, colors.amberText, FluentIcons.Layer)
        else -> Triple(colors.indigoBg, colors.indigoText, FluentIcons.BuildingShop)
    }
    val initials = productName.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "BR" }

    Surface(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius)),
        shape = RoundedCornerShape(cornerRadius),
        color = bg,
        border = BorderStroke(0.5.dp, fg.copy(alpha = 0.14f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (showMonogram) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = fg
                )
            } else {
                FluentIcon(
                    resId = iconRes,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(size * 0.46f)
                )
            }
        }
    }
}

/**
 * Menghasilkan daftar chip nominal pembayaran cepat di atas total tagihan.
 */
fun computeQuickPaymentAmounts(total: Long): List<Long> {
    if (total <= 0L) return emptyList()
    val candidates = linkedSetOf<Long>()
    candidates.add(total)

    val step = when {
        total < 50_000L -> 10_000L
        total < 200_000L -> 50_000L
        total < 1_000_000L -> 100_000L
        else -> 500_000L
    }
    val firstRound = ((ceil(total.toDouble() / step.toDouble()).toLong()) * step).let {
        if (it == total) it + step else it
    }
    candidates.add(firstRound)
    candidates.add(firstRound + step)
    candidates.add(firstRound + step * 2L)
    return candidates.take(4)
}

/**
 * Menghitung tanggal jatuh tempo ISO (YYYY-MM-DD) dari tanggal faktur acuan + N hari.
 * Jika tanggal faktur kosong atau tidak valid, otomatis memakai tanggal hari ini.
 */
fun computeDueDateIsoFromBase(baseDateIso: String, daysToAdd: Int): String {
    val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply { isLenient = false }
    val cal = java.util.Calendar.getInstance()
    val trimmed = baseDateIso.trim()
    if (trimmed.isNotEmpty()) {
        runCatching { sdf.parse(trimmed) }.getOrNull()?.let { parsed ->
            cal.time = parsed
        }
    }
    cal.add(java.util.Calendar.DAY_OF_YEAR, daysToAdd.coerceAtLeast(0))
    return sdf.format(cal.time)
}

/**
 * Mengembalikan true bila metode pembayaran non-tempo (Tunai / QRIS / Transfer)
 * namun nominal dibayar yang diinput pengguna lebih kecil dari total tagihan.
 */
fun isNonTempoUnderpaid(isTempo: Boolean, paidAmountText: String, grandTotal: Long): Boolean {
    if (isTempo || grandTotal <= 0L) return false
    val raw = paidAmountText.trim()
    if (raw.isEmpty()) return false
    val paid = raw.toLongOrNull() ?: 0L
    return paid < grandTotal
}

/**
 * Format teks struk pembelian siap kirim via WhatsApp / Share Android.
 */
fun formatPurchaseReceiptWhatsAppText(receipt: CommittedPurchaseReceipt): String = buildString {
    appendLine("*BUKTI PEMBELIAN • ${receipt.documentNumber}*")
    appendLine("Waktu: ${receipt.timestampLabel}")
    appendLine("Pemasok: ${receipt.supplierName.ifBlank { "-" }}")
    if (receipt.warehouse.isNotBlank()) appendLine("Gudang: ${receipt.warehouse}")
    appendLine("Metode: ${receipt.paymentMethod}")
    appendLine("------------------------------")
    appendLine("${receipt.itemCount} barang (${receipt.totalQty} qty)")
    if (receipt.itemNamesPreview.isNotBlank()) appendLine(receipt.itemNamesPreview)
    appendLine("------------------------------")
    appendLine("Subtotal: ${FormatUtils.formatRupiah(receipt.subtotal)}")
    if (receipt.discount > 0L) appendLine("Diskon: -${FormatUtils.formatRupiah(receipt.discount)}")
    if (receipt.otherCost > 0L) appendLine("Biaya Lain: ${FormatUtils.formatRupiah(receipt.otherCost)}")
    appendLine("*Total Tagihan: ${FormatUtils.formatRupiah(receipt.totalAmount)}*")
    appendLine("Dibayar: ${FormatUtils.formatRupiah(receipt.paidAmount)}")
    if (receipt.isTempo) {
        appendLine("Sisa Hutang: ${FormatUtils.formatRupiah(receipt.changeOrDebtAmount)}")
    } else if (receipt.changeOrDebtAmount > 0L) {
        appendLine("Kembalian: ${FormatUtils.formatRupiah(receipt.changeOrDebtAmount)}")
    }
    append("Terima kasih.")
}

/**
 * Membuka WhatsApp langsung ke nomor pemasok bila tersedia, atau jatuh balik ke Android Share Sheet.
 */
fun sharePurchaseReceiptToWhatsApp(
    context: Context,
    receipt: CommittedPurchaseReceipt,
    onError: (String) -> Unit
) {
    val text = formatPurchaseReceiptWhatsAppText(receipt)
    val digitsOnly = receipt.supplierWhatsapp.filter(Char::isDigit).let { raw ->
        when {
            raw.startsWith("0") -> "62${raw.drop(1)}"
            raw.startsWith("62") -> raw
            raw.length >= 9 -> "62$raw"
            else -> ""
        }
    }
    try {
        if (digitsOnly.isNotBlank()) {
            val encoded = URLEncoder.encode(text, "UTF-8")
            val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digitsOnly?text=$encoded"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(waIntent) }.onSuccess { return }
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, "Struk Pembelian ${receipt.documentNumber}")
            setPackage("com.whatsapp")
        }
        val launched = runCatching {
            context.startActivity(shareIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (!launched) {
            val fallback = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                    putExtra(Intent.EXTRA_SUBJECT, "Struk Pembelian ${receipt.documentNumber}")
                },
                "Bagikan Struk Pembelian"
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(fallback)
        }
    } catch (e: Exception) {
        onError(e.message ?: "Tidak dapat membuka aplikasi berbagi.")
    }
}
