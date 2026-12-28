package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.FormatUtils
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSubtleButton
import com.example.ui.theme.FluentEmerald
import com.example.ui.theme.FluentTheme

/**
 * Layar 05 • Transaksi Selesai & Struk Pembelian (inspirasi Mockup 04):
 * - Ikon centang sukses hijau besar + nomor dokumen & waktu
 * - Kartu nota thermal dengan tepi bawah bergerigi (Canvas scalloped edge)
 * - Aksi Cetak PDF, Kirim WhatsApp, dan Transaksi Baru
 */
@Composable
fun PurchaseReceiptSuccessScreen(
    receipt: CommittedPurchaseReceipt,
    onPrintPdf: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onNewTransaction: () -> Unit,
    onClose: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val surfaceColor = MaterialTheme.colorScheme.surface
    val borderColor = colors.cardBorder

    BackHandler(onBack = onClose)

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("purchase_receipt_success_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding()
                    .padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Transaksi Selesai",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = alias.neutralForeground1
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("receipt_success_close_btn")
                ) {
                    FluentIcon(
                        resId = FluentIcons.Dismiss,
                        contentDescription = "Tutup struk pembelian",
                        tint = alias.neutralForeground2,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            HorizontalDivider(color = colors.dividerColor)

            // Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(FluentEmerald),
                    contentAlignment = Alignment.Center
                ) {
                    FluentIcon(
                        resId = FluentIcons.Checkmark,
                        contentDescription = "Berhasil",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = if (receipt.isTempo) "Penerimaan Tersimpan" else "Pembayaran Berhasil",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = alias.neutralForeground1
                    )
                    Text(
                        text = "Dokumen #${receipt.documentNumber} • ${receipt.timestampLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Scalloped thermal receipt card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(elevation = 4.dp, shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val toothW = 14.dp.toPx()
                        val toothH = 8.dp.toPx()
                        val topR = 14.dp.toPx()
                        val w = size.width
                        val h = size.height
                        val bodyBottom = (h - toothH).coerceAtLeast(topR)

                        val path = Path().apply {
                            moveTo(0f, topR)
                            quadraticTo(0f, 0f, topR, 0f)
                            lineTo(w - topR, 0f)
                            quadraticTo(w, 0f, w, topR)
                            lineTo(w, bodyBottom)
                            val count = (w / toothW).toInt().coerceAtLeast(4)
                            val step = w / count
                            for (i in count downTo 1) {
                                val xEnd = (i - 1) * step
                                val xMid = xEnd + step / 2f
                                lineTo(xMid, h)
                                lineTo(xEnd, bodyBottom)
                            }
                            close()
                        }
                        drawPath(path = path, color = surfaceColor)
                        drawPath(path = path, color = borderColor, style = Stroke(width = 1.dp.toPx()))
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 30.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = receipt.supplierName.ifBlank { "Pemasok Umum" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = alias.neutralForeground1,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (receipt.warehouse.isNotBlank()) {
                                Text(
                                    text = receipt.warehouse,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        HorizontalDivider(color = colors.dividerColor)

                        ReceiptInfoRow(
                            label = "Metode Pembayaran",
                            value = receipt.paymentMethod,
                            valueColor = alias.neutralForeground1
                        )
                        ReceiptInfoRow(
                            label = "Subtotal",
                            value = FormatUtils.formatRupiah(receipt.subtotal),
                            valueColor = alias.neutralForeground1
                        )
                        if (receipt.discount > 0L) {
                            ReceiptInfoRow(
                                label = "Diskon",
                                value = "-${FormatUtils.formatRupiah(receipt.discount)}",
                                valueColor = colors.roseText
                            )
                        }
                        if (receipt.otherCost > 0L) {
                            ReceiptInfoRow(
                                label = "Biaya Tambahan",
                                value = "+${FormatUtils.formatRupiah(receipt.otherCost)}",
                                valueColor = alias.neutralForeground2
                            )
                        }

                        HorizontalDivider(color = colors.dividerColor)

                        ReceiptInfoRow(
                            label = "Total Tagihan",
                            value = FormatUtils.formatRupiah(receipt.totalAmount),
                            valueColor = alias.neutralForeground1,
                            isBold = true
                        )
                        ReceiptInfoRow(
                            label = if (receipt.isTempo) "DP Dibayar" else "Nominal Dibayar",
                            value = FormatUtils.formatRupiah(receipt.paidAmount),
                            valueColor = alias.neutralForeground1
                        )
                        if (receipt.isTempo) {
                            ReceiptInfoRow(
                                label = "Sisa Hutang",
                                value = FormatUtils.formatRupiah(receipt.changeOrDebtAmount),
                                valueColor = colors.amberText,
                                isBold = true
                            )
                        } else {
                            ReceiptInfoRow(
                                label = "Kembalian",
                                value = FormatUtils.formatRupiah(receipt.changeOrDebtAmount),
                                valueColor = colors.emeraldText,
                                isBold = true
                            )
                        }

                        HorizontalDivider(color = colors.dividerColor)

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "${receipt.itemCount} Item (${receipt.totalQty} qty)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = alias.neutralForeground1
                            )
                            if (receipt.itemNamesPreview.isNotBlank()) {
                                Text(
                                    text = receipt.itemNamesPreview,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "Terima Kasih • Stok Diperbarui",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Bottom Actions Bar
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FluentSecondaryButton(
                            text = "Cetak PDF",
                            leadingIcon = FluentIcons.Print,
                            onClick = onPrintPdf,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("receipt_success_print_pdf_btn")
                        )
                        FluentPrimaryButton(
                            text = "Kirim WhatsApp",
                            leadingIcon = FluentIcons.SendFilled,
                            onClick = onShareWhatsApp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("receipt_success_share_wa_btn")
                        )
                    }
                    FluentSubtleButton(
                        text = "Transaksi Baru",
                        onClick = onNewTransaction,
                        contentColor = alias.neutralForeground1,
                        modifier = Modifier.testTag("receipt_success_new_tx_btn")
                    )
                }
            }
        }
    }
}

@Composable
private fun ReceiptInfoRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    isBold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
            color = if (isBold) valueColor else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor
        )
    }
}
