package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.ui.AppDestination
import com.example.ui.FormatUtils
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.ComboBarLineChart
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentHomeShimmer
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.TrendAreaChart
import com.example.ui.theme.FluentTheme

@Composable
fun HomeScreen(
    showConnectionBanner: Boolean,
    lastSyncLabel: String,
    items: List<MasterItemEntity>,
    purchaseOrders: List<PurchaseOrderEntity>,
    isSyncing: Boolean = false,
    onDismissBanner: () -> Unit,
    onNavigate: (AppDestination) -> Unit
) {
    val colors = FluentTheme.colors
    val lowStockCount = items.count { it.stock in 1..6 }
    val stockValue = items.sumOf { it.cost * it.stock }
    val activePoCount = purchaseOrders.count { it.status != "Diterima" }
    val activePoValue = purchaseOrders.sumOf { it.total }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isSyncing) {
            item {
                FluentHomeShimmer()
            }
        } else {
        item {
            AnimatedVisibility(visible = showConnectionBanner) {
                ConnectionInfoBar(
                    lastSyncLabel = lastSyncLabel,
                    onDismiss = onDismissBanner
                )
            }
        }

        item {
            Text(
                text = "RINGKASAN HARI INI",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .semantics { heading() }
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "Omzet Hari Ini",
                        value = "Rp 14,8 Jt",
                        deltaText = "▲ 18,4%",
                        deltaSub = "vs kemarin",
                        deltaColor = colors.emeraldText,
                        iconRes = FluentIcons.Money,
                        iconTint = colors.accentBlue,
                        iconBg = colors.navPillActiveBg.copy(alpha = 0.72f),
                        onClick = { onNavigate(AppDestination.SALES) },
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Transaksi",
                        value = "94 Struk",
                        deltaText = "▲ 12%",
                        deltaSub = "lunas",
                        deltaColor = colors.emeraldText,
                        iconRes = FluentIcons.ReceiptRegular,
                        iconTint = colors.emeraldText,
                        iconBg = colors.emeraldBg,
                        onClick = { onNavigate(AppDestination.SALES) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "Nilai Stok",
                        value = if (stockValue > 0) FormatUtils.formatRupiahCompact(stockValue) else "Rp 182,5 Jt",
                        deltaText = "● $lowStockCount menipis",
                        deltaSub = "",
                        deltaColor = colors.amberText,
                        iconRes = FluentIcons.BoxRegular,
                        iconTint = colors.purpleText,
                        iconBg = colors.purpleBg,
                        onClick = { onNavigate(AppDestination.INVENTORY) },
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Pembelian PO",
                        value = "$activePoCount Aktif",
                        deltaText = FormatUtils.formatRupiahCompact(activePoValue) + " ETA",
                        deltaSub = "",
                        deltaColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        iconRes = FluentIcons.ArrowSwap,
                        iconTint = colors.amberText,
                        iconBg = colors.amberBg,
                        onClick = { onNavigate(AppDestination.PURCHASING) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item { TrendAreaChart() }
        item { ComboBarLineChart() }
        item { CategoryDonutChart() }
        }
    }
}

/**
 * InfoBar asli WinUI 3 / Fluent 2 untuk status koneksi API.
 */
@Composable
private fun ConnectionInfoBar(
    lastSyncLabel: String,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = colors.emeraldBg.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, colors.emeraldBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FluentIcon(
                resId = FluentIcons.CheckmarkCircleFilled,
                tint = colors.emeraldText,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.conn_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.emeraldText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Sinkronisasi terakhir: $lastSyncLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.emeraldText.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDismiss) {
                FluentIcon(
                    resId = FluentIcons.Dismiss,
                    contentDescription = stringResource(R.string.cd_close),
                    tint = colors.emeraldText.copy(alpha = 0.8f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    deltaText: String,
    deltaSub: String,
    deltaColor: Color,
    @DrawableRes iconRes: Int,
    iconTint: Color,
    iconBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FluentCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(13.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                FluentIcon(
                    resId = iconRes,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = deltaText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = deltaColor,
                maxLines = 1
            )
            if (deltaSub.isNotBlank()) {
                Text(
                    text = deltaSub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
