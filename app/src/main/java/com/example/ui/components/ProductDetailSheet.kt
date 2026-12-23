package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MasterItemEntity
import com.example.data.StockPolicy
import com.example.data.StockStatus
import com.example.data.api.ItemAdvancedDetail
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentTheme
import java.util.Locale

/**
 * Tampilan pratinjau produk (View Produk) ringkas & informatif saat item Master Barang ditekan
 * atau dipindai barcode. Menyediakan aksi langsung ke Edit Produk, Kartu Stok, dan Cetak Label.
 */
@Composable
fun ProductDetailSheetContent(
    item: MasterItemEntity,
    onLoadPhotoBytes: (suspend (String, String) -> ByteArray?)? = null,
    onLoadAdvancedDetail: (suspend (String) -> ItemAdvancedDetail?)? = null,
    onEdit: () -> Unit,
    onViewKartuStok: () -> Unit,
    onPrintLabel: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias

    var photoBytes by remember(item.id) { mutableStateOf<ByteArray?>(null) }
    var advancedDetail by remember(item.id) { mutableStateOf<ItemAdvancedDetail?>(null) }

    LaunchedEffect(item.id) {
        photoBytes = onLoadPhotoBytes?.invoke("items", item.id)
        advancedDetail = onLoadAdvancedDetail?.invoke(item.id)
    }

    val photoBitmap = remember(photoBytes) {
        photoBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }

    val profit = item.price - item.cost
    val marginPct = if (item.cost > 0L) (profit.toDouble() / item.cost) * 100.0 else 0.0
    val marginPctLabel = String.format(Locale.US, "%.1f%%", marginPct)

    val (stockBadgeText, stockFg, stockBg) = when (StockPolicy.classify(item)) {
        StockStatus.SERVICE -> Triple("Jasa", colors.accentBlue, colors.navPillActiveBg)
        StockStatus.OUT_OF_STOCK -> Triple(
            if (item.stock < 0) "Minus (${item.stock})" else "Habis",
            colors.roseText,
            colors.roseBg
        )
        StockStatus.LOW_STOCK -> Triple("Menipis", colors.amberText, colors.amberBg)
        StockStatus.OVER_STOCK -> Triple("Over Stok", colors.purpleText, colors.purpleBg)
        StockStatus.AVAILABLE -> Triple("Tersedia", colors.emeraldText, colors.emeraldBg)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("product_detail_sheet"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header Ringkas: Thumbnail Foto + Identitas Utama + Status
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(60.dp),
                shape = RoundedCornerShape(12.dp),
                color = colors.navPillActiveBg.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, alias.neutralStroke1)
            ) {
                if (photoBitmap != null) {
                    Image(
                        bitmap = photoBitmap,
                        contentDescription = "Foto ${item.name}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        FluentIcon(
                            resId = FluentIcons.BoxRegular,
                            tint = colors.accentBlue,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(item.id)
                        if (item.sku.isNotBlank() && !item.sku.equals(item.id, ignoreCase = true)) {
                            append(" • Barcode ${item.sku}")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(text = stockBadgeText, textColor = stockFg, backgroundColor = stockBg)
                    StatusBadge(
                        text = if (item.isActive) "Aktif" else "Nonaktif",
                        textColor = if (item.isActive) alias.statusSuccessFg else alias.neutralForeground2,
                        backgroundColor = if (item.isActive) alias.statusSuccessBg else alias.neutralBackground3
                    )
                    if (item.isConsignment) {
                        StatusBadge(text = "Konsinyasi", textColor = colors.purpleText, backgroundColor = colors.purpleBg)
                    }
                }
            }
        }

        // KPI Grid 2x2 Ringkas: Stok, Harga Beli, Harga Jual, Margin
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProductMetricBox(
                    label = "Stok Saat Ini",
                    value = if (StockPolicy.isService(item)) "Non-Stok" else "${item.stock} ${item.unit}",
                    sub = if (StockPolicy.isService(item)) {
                        "Produk layanan / jasa"
                    } else {
                        "Min ${item.minStock} · Maks ${if (item.maxStock > 0) item.maxStock else "—"}"
                    },
                    valueColor = stockFg,
                    modifier = Modifier.weight(1f)
                )
                ProductMetricBox(
                    label = "Margin & Laba",
                    value = "${if (profit >= 0) "+" else ""}$marginPctLabel",
                    sub = FormatUtils.formatRupiah(profit),
                    valueColor = if (profit >= 0) colors.emeraldText else colors.roseText,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProductMetricBox(
                    label = "Harga Beli / HPP",
                    value = FormatUtils.formatRupiah(item.cost),
                    sub = "Per ${item.unit}",
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                ProductMetricBox(
                    label = "Harga Jual",
                    value = FormatUtils.formatRupiah(item.price),
                    sub = "Harga utama",
                    valueColor = colors.accentBlue,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Informasi Klasifikasi & Lokasi
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = alias.neutralBackground2,
            border = BorderStroke(1.dp, alias.neutralStroke2)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProductInfoRow("Divisi / Kelompok", "${item.category} • ${item.groupName}")
                ProductInfoRow("Pemasok Utama", item.supplier.ifBlank { "-" })
                ProductInfoRow("Lokasi Rak & Jenis", "Rak ${item.rack.ifBlank { "-" }} • ${item.itemType}")
                if (item.alias.isNotBlank()) {
                    ProductInfoRow("Nama Alias", item.alias)
                }
                if (item.promoQtyNote.isNotBlank()) {
                    ProductInfoRow("Catatan / Promo", item.promoQtyNote)
                }
            }
        }

        // Ringkasan Harga Bertingkat / Multi-Satuan / Paket jika tersedia di server
        val adv = advancedDetail
        if (adv != null) {
            val unitCount = adv.units.size
            val bundleCount = adv.bundleComponents.size
            val hasTier = adv.pricing.hrgTingkat1 > 0.0 || adv.pricing.levelHrg2 > 0.0
            if (unitCount > 0 || bundleCount > 0 || hasTier) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = alias.neutralBackground1,
                    border = BorderStroke(1.dp, alias.neutralStroke2)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Pengaturan Lanjutan",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (hasTier) {
                            val parts = buildList {
                                if (adv.pricing.levelHrg2 > 0.0) add("Lv2 ${FormatUtils.formatRupiah(adv.pricing.levelHrg2.toLong())}")
                                if (adv.pricing.hrgTingkat1 > 0.0) add("Grosir ≥${adv.pricing.hrgTingkat1Min.toInt()}: ${FormatUtils.formatRupiah(adv.pricing.hrgTingkat1.toLong())}")
                            }
                            if (parts.isNotEmpty()) {
                                Text(
                                    text = parts.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (unitCount > 0) {
                            Text(
                                text = "Multi-Satuan: " + adv.units.joinToString(", ") {
                                    "${it.kodeSatuan} (×${it.jmlKonversi})"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (bundleCount > 0) {
                            Text(
                                text = "Paket/Bundle: $bundleCount komponen barang",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = alias.neutralStroke2)

        // Tombol Aksi Utama: Edit Produk + Aksi Pendukung Ringkas
        FluentPrimaryButton(
            text = "Edit Produk",
            leadingIcon = FluentIcons.Edit,
            onClick = onEdit,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("product_detail_edit_button")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FluentSecondaryButton(
                text = "Kartu Stok",
                leadingIcon = FluentIcons.DocumentTable,
                onClick = onViewKartuStok,
                modifier = Modifier
                    .weight(1f)
                    .testTag("product_detail_kartu_stok_button")
            )
            FluentSecondaryButton(
                text = "Cetak Label",
                leadingIcon = FluentIcons.Print,
                onClick = onPrintLabel,
                modifier = Modifier
                    .weight(1f)
                    .testTag("product_detail_print_label_button")
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}

@Composable
private fun ProductMetricBox(
    label: String,
    value: String,
    sub: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val alias = FluentTheme.alias
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = alias.neutralBackground1,
        border = BorderStroke(1.dp, alias.neutralStroke2)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProductInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}
