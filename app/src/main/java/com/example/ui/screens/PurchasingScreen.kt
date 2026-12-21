package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PurchaseOrderEntity
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.MainUiState
import com.example.ui.TxSortOption
import com.example.ui.components.FluentAdvancedFilterButton
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentEmptyState
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentListShimmer
import com.example.ui.components.FluentSearchField
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentBlueDark
import com.example.ui.theme.FluentTheme

@Composable
fun PurchasingScreen(
    uiState: MainUiState,
    purchaseOrders: List<PurchaseOrderEntity>,
    onSearchChange: (String) -> Unit,
    onOpenFilterDrawer: () -> Unit,
    onNewPoClick: () -> Unit,
    onPoClick: (PurchaseOrderEntity) -> Unit,
    isSyncing: Boolean = false
) {
    val colors = FluentTheme.colors
    val totalValue = purchaseOrders.sumOf { it.total }
    val filtered = remember(
        purchaseOrders,
        uiState.poSearch,
        uiState.poPeriodFilter,
        uiState.poSupplierFilter,
        uiState.poStatusFilter,
        uiState.poSortOption
    ) {
        val q = uiState.poSearch.trim().lowercase()
        val base = purchaseOrders.filter { p ->
            FilterDateUtils.matchesPeriod(p.dateIso, uiState.poPeriodFilter) &&
                (uiState.poSupplierFilter == "Semua" || p.supplier == uiState.poSupplierFilter) &&
                (uiState.poStatusFilter == "Semua" || p.status == uiState.poStatusFilter) &&
                (q.isEmpty() || p.poNumber.lowercase().contains(q) || p.supplier.lowercase().contains(q) || p.paymentMethod.lowercase().contains(q))
        }
        when (uiState.poSortOption) {
            TxSortOption.NEWEST -> base.sortedByDescending { it.dateIso }
            TxSortOption.TOTAL_DESC -> base.sortedByDescending { it.total }
            TxSortOption.TOTAL_ASC -> base.sortedBy { it.total }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "po_banner") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.horizontalGradient(listOf(FluentBlue, FluentBlueDark)))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "PESANAN PEMBELIAN AKTIF",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFE0F2FE),
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${purchaseOrders.size} Pesanan • ${FormatUtils.formatRupiah(totalValue)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onNewPoClick)
                            .testTag("new_po_button"),
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White.copy(alpha = 0.22f),
                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FluentIcon(resId = FluentIcons.Add, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text("PO", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        item(key = "po_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FluentSearchField(
                        value = uiState.poSearch,
                        onValueChange = onSearchChange,
                        placeholder = "Cari no. PO / pemasok...",
                        modifier = Modifier.weight(1f)
                    )
                    FluentAdvancedFilterButton(
                        activeCount = uiState.activePoFilterCount,
                        onClick = onOpenFilterDrawer,
                        modifier = Modifier.testTag("po_filter_drawer_button")
                    )
                }
                Text(
                    text = "Menampilkan ${filtered.size} dari ${purchaseOrders.size} PO",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (isSyncing) {
            item(key = "po_shimmer") { FluentListShimmer(count = 4) }
        } else if (filtered.isEmpty()) {
            item(key = "po_empty") { FluentEmptyState("Tidak ada PO ditemukan.") }
        } else {
            items(filtered, key = { it.poNumber }) { po ->
                val (badgeText, badgeBg) = when (po.status) {
                    "Diterima" -> colors.emeraldText to colors.emeraldBg
                    "Dikirim" -> colors.accentBlue to colors.navPillActiveBg.copy(alpha = 0.7f)
                    else -> colors.amberText to colors.amberBg
                }
                FluentCard(onClick = { onPoClick(po) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${po.poNumber} • ${FilterDateUtils.formatShortDate(po.dateIso)} • ETA ${po.eta}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = po.supplier,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        StatusBadge(text = po.status, textColor = badgeText, backgroundColor = badgeBg)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = colors.dividerColor)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.inputBackground)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = po.paymentMethod,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            FluentIcon(
                                resId = FluentIcons.ChevronRight,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = FormatUtils.formatRupiah(po.total),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
