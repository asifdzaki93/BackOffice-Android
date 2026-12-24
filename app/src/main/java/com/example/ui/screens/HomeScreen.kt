package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.api.HomeDashboardParser
import com.example.data.api.HomeDashboardSnapshot
import com.example.data.api.HomePeriod
import com.example.data.api.HomeRecentSaleItem
import com.example.data.api.HomeReminderItem
import com.example.ui.AppDestination
import com.example.ui.FormatUtils
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentHomeShimmer
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentPillButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.GroupDonutChart
import com.example.ui.components.RevenueProfitBarChart
import com.example.ui.components.StatusBadge
import com.example.ui.components.TrendAreaChart
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentTheme
import java.util.Calendar
import java.util.Locale

@Composable
fun HomeScreen(
    showConnectionBanner: Boolean,
    isServerOnline: Boolean,
    lastSyncLabel: String,
    selectedPeriod: HomePeriod,
    customFromIso: String,
    customToIso: String,
    dashboard: HomeDashboardSnapshot,
    reminders: List<HomeReminderItem> = emptyList(),
    recentSales: List<HomeRecentSaleItem> = emptyList(),
    items: List<MasterItemEntity>,
    purchaseOrders: List<PurchaseOrderEntity>,
    isSyncing: Boolean = false,
    onSelectPeriod: (HomePeriod) -> Unit,
    onApplyCustomRange: (String, String) -> Unit,
    onDismissBanner: () -> Unit,
    onOpenKartuStok: (String) -> Unit = {},
    onOpenSaleRef: (String) -> Unit = {},
    onOpenSalesReceivables: () -> Unit = {},
    onOpenPurchasingPayables: () -> Unit = {},
    onOpenAiAssistant: (String?) -> Unit = {},
    onNavigate: (AppDestination) -> Unit
) {
    val colors = FluentTheme.colors
    var showCustomRangeSheet by remember { mutableStateOf(false) }

    // Nilai nyata dari server; saat server offline / kosong tampilkan 0 (tanpa data dummy)
    val effectiveStockValue = remember(dashboard.stockValue, isServerOnline, items) {
        dashboard.stockValue
            ?: if (isServerOnline) items.sumOf { it.cost * it.stock.coerceAtLeast(0) } else 0L
    }
    val effectiveLowStockCount = remember(dashboard.lowStockCount, isServerOnline, items) {
        dashboard.lowStockCount
            ?: if (isServerOnline) items.count { com.example.data.StockPolicy.isNeedsReorder(it) } else 0
    }

    val pendingPos = remember(purchaseOrders) { purchaseOrders.filter { it.status != "Diterima" } }
    val effectiveActivePoCount = remember(dashboard.activePoCount, isServerOnline, pendingPos) {
        dashboard.activePoCount
            ?: if (isServerOnline) pendingPos.size else 0
    }
    val effectiveActivePoValue = remember(dashboard.activePoValue, isServerOnline, pendingPos) {
        dashboard.activePoValue
            ?: if (isServerOnline) pendingPos.sumOf { it.total } else 0L
    }

    val revenueDeltaText = if (dashboard.revenueDeltaPct != null) {
        HomeDashboardParser.formatDeltaText(dashboard.revenueDeltaPct)
    } else if (dashboard.profit != 0L) {
        "Laba ${FormatUtils.formatRupiahCompact(dashboard.profit)}"
    } else {
        "—"
    }
    val revenueDeltaSub = if (dashboard.revenueDeltaPct != null) {
        dashboard.window.period.compareLabel
    } else if (dashboard.profit != 0L) {
        ""
    } else {
        dashboard.window.period.compareLabel
    }
    val revenueDeltaColor = if (dashboard.revenueDeltaPct != null) {
        deltaTintColor(dashboard.revenueDeltaPct)
    } else if (dashboard.profit > 0L) {
        colors.emeraldText
    } else if (dashboard.profit < 0L) {
        colors.roseText
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val txDeltaText = dashboard.paidTxCount?.let { "${FormatUtils.formatNumber(it)} lunas" }
        ?: HomeDashboardParser.formatDeltaText(dashboard.txDeltaPct)
    val txDeltaSub = if (dashboard.paidTxCount != null) "" else dashboard.window.period.compareLabel
    val txDeltaColor = if (dashboard.paidTxCount != null) {
        if (dashboard.paidTxCount > 0) colors.emeraldText else MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        deltaTintColor(dashboard.txDeltaPct)
    }

    val revenueTitle = when (selectedPeriod) {
        HomePeriod.TODAY -> "Omzet Hari Ini"
        HomePeriod.YESTERDAY -> "Omzet Kemarin"
        HomePeriod.THIS_WEEK -> "Omzet Minggu Ini"
        HomePeriod.THIS_MONTH -> "Omzet Bulan Ini"
        HomePeriod.THIS_YEAR -> "Omzet Tahunan"
        HomePeriod.CUSTOM -> "Omzet Periode"
    }

    val showInitialShimmer = isSyncing && !dashboard.isFromServer && dashboard.revenue == 0L && dashboard.trendPoints.isEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            AnimatedVisibility(visible = showConnectionBanner) {
                ConnectionInfoBar(
                    isServerOnline = isServerOnline,
                    lastSyncLabel = lastSyncLabel,
                    onDismiss = onDismissBanner
                )
            }
        }

        item {
            HomePeriodFilterBar(
                selectedPeriod = selectedPeriod,
                customRangeLabel = if (selectedPeriod == HomePeriod.CUSTOM) dashboard.window.rangeLabel else null,
                onSelectPeriod = { period ->
                    if (period == HomePeriod.CUSTOM) {
                        showCustomRangeSheet = true
                    } else {
                        onSelectPeriod(period)
                    }
                }
            )
        }

        if (isSyncing && !showInitialShimmer) {
            item {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = colors.accentBlue,
                    trackColor = colors.navPillActiveBg.copy(alpha = 0.45f)
                )
            }
        }

        if (showInitialShimmer) {
            item {
                FluentHomeShimmer()
            }
        } else {
            item {
                Text(
                    text = "RINGKASAN · ${dashboard.window.period.headerLabel} (${dashboard.window.rangeLabel})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
                            title = revenueTitle,
                            value = FormatUtils.formatRupiahCompact(dashboard.revenue),
                            deltaText = revenueDeltaText,
                            deltaSub = revenueDeltaSub,
                            deltaColor = revenueDeltaColor,
                            iconRes = FluentIcons.Money,
                            iconTint = colors.accentBlue,
                            iconBg = colors.navPillActiveBg.copy(alpha = 0.72f),
                            onClick = { onNavigate(AppDestination.SALES) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_kpi_revenue")
                        )
                        KpiCard(
                            title = "Transaksi",
                            value = "${FormatUtils.formatNumber(dashboard.txCount)} Struk",
                            deltaText = txDeltaText,
                            deltaSub = txDeltaSub,
                            deltaColor = txDeltaColor,
                            iconRes = FluentIcons.ReceiptRegular,
                            iconTint = colors.emeraldText,
                            iconBg = colors.emeraldBg,
                            onClick = { onNavigate(AppDestination.SALES) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_kpi_transactions")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiCard(
                            title = "Nilai Stok",
                            value = FormatUtils.formatRupiahCompact(effectiveStockValue),
                            deltaText = "● ${FormatUtils.formatNumber(effectiveLowStockCount)} menipis",
                            deltaSub = "",
                            deltaColor = if (effectiveLowStockCount > 0) colors.amberText else colors.emeraldText,
                            iconRes = FluentIcons.BoxRegular,
                            iconTint = colors.purpleText,
                            iconBg = colors.purpleBg,
                            onClick = { onNavigate(AppDestination.INVENTORY) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_kpi_stock")
                        )
                        KpiCard(
                            title = "Pembelian PO",
                            value = "${FormatUtils.formatNumber(effectiveActivePoCount)} Aktif",
                            deltaText = "${FormatUtils.formatRupiahCompact(effectiveActivePoValue)} aktif",
                            deltaSub = "",
                            deltaColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            iconRes = FluentIcons.ArrowSwap,
                            iconTint = colors.amberText,
                            iconBg = colors.amberBg,
                            onClick = { onNavigate(AppDestination.PURCHASING) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_kpi_po")
                        )
                    }
                }
            }

            item {
                HomeAsistenAiShortcutCard(
                    lowStockCount = effectiveLowStockCount,
                    onOpen = { onOpenAiAssistant(null) },
                    onQuickPrompt = { prompt -> onOpenAiAssistant(prompt) }
                )
            }

            item {
                TrendAreaChart(
                    points = dashboard.trendPoints,
                    totalRevenue = dashboard.totalTrendRevenue,
                    subtitle = dashboard.window.trendSubtitle
                )
            }
            item {
                RevenueProfitBarChart(
                    points = dashboard.trendPoints,
                    totalProfit = dashboard.totalTrendProfit,
                    marginPct = dashboard.trendMarginPct,
                    subtitle = dashboard.window.profitSubtitle
                )
            }
            item {
                GroupDonutChart(
                    slices = dashboard.groupSlices,
                    subtitle = dashboard.window.groupSubtitle
                )
            }

            item {
                HomeOperationalRemindersCard(
                    reminders = reminders,
                    onReminderClick = { rem ->
                        when {
                            (rem.category == "LOW_STOCK" || rem.category == "EXPIRING") && rem.targetCode.isNotBlank() ->
                                onOpenKartuStok(rem.targetCode)
                            rem.isReceivable -> onOpenSalesReceivables()
                            else -> onOpenPurchasingPayables()
                        }
                    }
                )
            }

            item {
                HomeRecentSalesCard(
                    recentSales = recentSales,
                    onSaleClick = { saleId -> onOpenSaleRef(saleId) },
                    onViewAll = { onNavigate(AppDestination.SALES) }
                )
            }
        }
    }

    if (showCustomRangeSheet) {
        HomeCustomDateRangeSheet(
            initialFromIso = customFromIso.ifBlank { dashboard.window.fromIso },
            initialToIso = customToIso.ifBlank { dashboard.window.toIso },
            onDismiss = { showCustomRangeSheet = false },
            onApply = { fromIso, toIso ->
                showCustomRangeSheet = false
                onApplyCustomRange(fromIso, toIso)
            }
        )
    }
}

@Composable
private fun deltaTintColor(deltaPct: Double?): Color {
    val colors = FluentTheme.colors
    return when {
        deltaPct == null -> MaterialTheme.colorScheme.onSurfaceVariant
        deltaPct > 0.05 -> colors.emeraldText
        deltaPct < -0.05 -> colors.roseText
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

/**
 * Pemilih periode tunggal yang mengendalikan KPI & 3 grafik Beranda sekaligus.
 */
@Composable
private fun HomePeriodFilterBar(
    selectedPeriod: HomePeriod,
    customRangeLabel: String?,
    onSelectPeriod: (HomePeriod) -> Unit
) {
    val colors = FluentTheme.colors
    val scrollState = rememberScrollState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HomePeriod.entries.forEach { period ->
            val isSelected = period == selectedPeriod
            val chipLabel = if (period == HomePeriod.CUSTOM && !customRangeLabel.isNullOrBlank()) {
                "Custom · $customRangeLabel"
            } else {
                period.label
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .semantics {
                        this.role = Role.Tab
                        this.selected = isSelected
                    }
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectPeriod(period) }
                    .testTag("home_period_${period.name.lowercase(Locale.US)}"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (isSelected) FluentBlue else colors.cardBackground,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) FluentBlue else colors.cardBorder
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (period == HomePeriod.CUSTOM) {
                            FluentIcon(
                                resId = FluentIcons.Calendar,
                                tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = chipLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeCustomDateRangeSheet(
    initialFromIso: String,
    initialToIso: String,
    onDismiss: () -> Unit,
    onApply: (String, String) -> Unit
) {
    val colors = FluentTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var fromIso by remember(initialFromIso) { mutableStateOf(initialFromIso) }
    var toIso by remember(initialToIso) { mutableStateOf(initialToIso) }
    var activeDateTarget by remember { mutableStateOf<String?>(null) } // "FROM" | "TO"

    if (activeDateTarget != null) {
        val isFrom = activeDateTarget == "FROM"
        com.example.ui.components.FluentDatePickerSheet(
            title = if (isFrom) "Pilih Tanggal Awal" else "Pilih Tanggal Akhir",
            initialIso = if (isFrom) fromIso else toIso,
            onConfirmIso = { picked ->
                if (isFrom) fromIso = picked else toIso = picked
            },
            onDismiss = { activeDateTarget = null }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.cardBackground,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { com.example.ui.components.FluentSheetHandle() }
    ) {
        com.example.ui.components.FluentDrawerStickyLayout(
            header = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Pilih Rentang Tanggal Custom",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) {
                        Text("Tutup")
                    }
                }
                Text(
                    text = "Berlaku serempak untuk KPI, grafik tren, omzet, dan kategori.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            body = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DateFieldButton(
                        label = "Dari Tanggal",
                        value = fromIso,
                        onClick = { activeDateTarget = "FROM" },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_custom_from_button")
                    )
                    DateFieldButton(
                        label = "Sampai Tanggal",
                        value = toIso,
                        onClick = { activeDateTarget = "TO" },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_custom_to_button")
                    )
                }
            },
            footer = {
                Button(
                    onClick = { onApply(fromIso, toIso) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("home_custom_apply_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = FluentBlue)
                ) {
                    Text("Terapkan Rentang", fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
private fun DateFieldButton(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = colors.inputBackground,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FluentIcon(
                    resId = FluentIcons.Calendar,
                    tint = colors.accentBlue,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * InfoBar asli WinUI 3 / Fluent 2 untuk status koneksi API (Online vs Offline).
 */
@Composable
private fun ConnectionInfoBar(
    isServerOnline: Boolean,
    lastSyncLabel: String,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    val bgColor = if (isServerOnline) colors.emeraldBg.copy(alpha = 0.94f) else colors.amberBg.copy(alpha = 0.95f)
    val borderColor = if (isServerOnline) colors.emeraldBorder else colors.amberText.copy(alpha = 0.35f)
    val contentColor = if (isServerOnline) colors.emeraldText else colors.amberText
    val iconRes = if (isServerOnline) FluentIcons.CheckmarkCircleFilled else FluentIcons.WarningFilled
    val titleText = if (isServerOnline) stringResource(R.string.conn_title) else "Server Offline • Tidak Terjangkau"
    val subtitleText = if (isServerOnline) {
        "Sinkronisasi terakhir: $lastSyncLabel"
    } else {
        "Menampilkan data nyata (0) • Terakhir: $lastSyncLabel"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FluentIcon(
                resId = iconRes,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDismiss) {
                FluentIcon(
                    resId = FluentIcons.Dismiss,
                    contentDescription = stringResource(R.string.cd_close),
                    tint = contentColor.copy(alpha = 0.8f),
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

@Composable
private fun HomeOperationalRemindersCard(
    reminders: List<HomeReminderItem>,
    onReminderClick: (HomeReminderItem) -> Unit
) {
    val colors = FluentTheme.colors
    var selectedTab by remember { mutableStateOf(0) } // 0 = LOW_STOCK, 1 = DUE, 2 = EXPIRING
    val lowStockList = remember(reminders) { reminders.filter { it.category == "LOW_STOCK" } }
    val expiringList = remember(reminders) { reminders.filter { it.category == "EXPIRING" } }
    val dueList = remember(reminders) {
        reminders.filter { it.category != "LOW_STOCK" && it.category != "EXPIRING" }
    }
    val activeList = when (selectedTab) {
        0 -> lowStockList
        1 -> dueList
        else -> expiringList
    }

    FluentCard(
        modifier = Modifier.fillMaxWidth().testTag("home_reminders_card"),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Pengingat Operasional", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Stok kritis, jatuh tempo & barang mendekati kadaluarsa", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusBadge(
                    text = "${reminders.size} item",
                    textColor = if (reminders.isNotEmpty()) colors.amberText else colors.emeraldText,
                    backgroundColor = if (reminders.isNotEmpty()) colors.amberBg else colors.emeraldBg
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FluentPillButton(
                    text = "Stok Kritis (${lowStockList.size})",
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.testTag("home_reminder_tab_low_stock")
                )
                FluentPillButton(
                    text = "Jatuh Tempo (${dueList.size})",
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.testTag("home_reminder_tab_due")
                )
                FluentPillButton(
                    text = "Kadaluarsa (${expiringList.size})",
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    modifier = Modifier.testTag("home_reminder_tab_expiring")
                )
            }

            if (activeList.isEmpty()) {
                Text(
                    text = when (selectedTab) {
                        0 -> "Tidak ada barang dengan stok kritis saat ini."
                        1 -> "Tidak ada piutang atau hutang jatuh tempo."
                        else -> "Tidak ada barang yang mendekati tanggal kadaluarsa."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                activeList.take(5).forEachIndexed { idx, rem ->
                    if (idx > 0) {
                        androidx.compose.material3.HorizontalDivider(color = colors.dividerColor)
                    }
                    val isAlertDanger = selectedTab == 0 || selectedTab == 2
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onReminderClick(rem) }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(rem.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (rem.subtitle.isNotBlank()) {
                                Text(rem.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        StatusBadge(
                            text = rem.badgeText,
                            textColor = if (isAlertDanger) colors.roseText else colors.amberText,
                            backgroundColor = if (isAlertDanger) colors.roseBg else colors.amberBg
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeRecentSalesCard(
    recentSales: List<HomeRecentSaleItem>,
    onSaleClick: (String) -> Unit,
    onViewAll: () -> Unit
) {
    val colors = FluentTheme.colors
    FluentCard(
        modifier = Modifier.fillMaxWidth().testTag("home_recent_sales_card"),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Transaksi Penjualan Terbaru", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Ringkasan nota terkini pada periode aktif", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FluentIcon(resId = FluentIcons.ReceiptRegular, tint = colors.accentBlue, modifier = Modifier.size(18.dp))
            }

            if (recentSales.isEmpty()) {
                Text(
                    text = "Belum ada transaksi penjualan pada periode ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                recentSales.take(6).forEachIndexed { idx, sale ->
                    if (idx > 0) {
                        androidx.compose.material3.HorizontalDivider(color = colors.dividerColor)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSaleClick(sale.id) }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("${sale.id} • ${sale.customer}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${sale.timeLabel} • ${sale.method}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(FormatUtils.formatRupiah(sale.total), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.accentBlue)
                            Text(
                                text = sale.status,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sale.status.contains("Lunas", true) && !sale.status.contains("Belum", true)) colors.emeraldText else colors.amberText
                            )
                        }
                    }
                }
            }

            FluentSecondaryButton(
                text = "Lihat Semua Transaksi",
                leadingIcon = FluentIcons.ReceiptRegular,
                onClick = onViewAll,
                modifier = Modifier.fillMaxWidth().testTag("home_view_all_sales_button")
            )
        }
    }
}

@Composable
private fun HomeAsistenAiShortcutCard(
    lowStockCount: Int,
    onOpen: () -> Unit,
    onQuickPrompt: (String) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val quickChips = remember(lowStockCount) {
        listOf(
            "Stok Kritis" to "Cek SKU stok kritis, simulasi ROP, dan saran draf PO",
            "Cek Opname" to "Analisis selisih stok opname berjalan dan anomali utama",
            "Margin & ABC" to "Analisis omzet, margin penjualan, dan klasifikasi ABC Pareto 30 hari terakhir"
        )
    }

    FluentCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_asisten_ai_card"),
        onClick = onOpen,
        contentPadding = PaddingValues(13.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(alias.brandBackground2.copy(alpha = if (alias.isDark) 0.35f else 0.72f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Asisten AI",
                        tint = alias.brandForeground1,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Asisten AI",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = alias.brandBackground2.copy(alpha = if (alias.isDark) 0.35f else 0.72f)
                        ) {
                            Text(
                                text = "Analis Data",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = alias.brandForeground1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "Tanya stok, opname, margin & saran draf PO secara instan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FluentIcon(
                    resId = FluentIcons.ChevronRight,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickChips.forEachIndexed { idx, (label, prompt) ->
                    Surface(
                        onClick = { onQuickPrompt(prompt) },
                        shape = RoundedCornerShape(999.dp),
                        color = colors.inputBackground,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_ai_chip_$idx")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}
