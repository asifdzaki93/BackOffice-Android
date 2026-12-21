package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SaleEntity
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
import com.example.ui.theme.FluentTheme

@Composable
fun SalesScreen(
    uiState: MainUiState,
    sales: List<SaleEntity>,
    onSearchChange: (String) -> Unit,
    onOpenFilterDrawer: () -> Unit,
    onSaleClick: (SaleEntity) -> Unit,
    isSyncing: Boolean = false
) {
    val colors = FluentTheme.colors
    val filtered = remember(
        sales,
        uiState.salesSearch,
        uiState.salesPeriodFilter,
        uiState.salesCustomerFilter,
        uiState.salesMethodFilter,
        uiState.salesStatusFilter,
        uiState.salesSortOption
    ) {
        val q = uiState.salesSearch.trim().lowercase()
        val base = sales.filter { s ->
            FilterDateUtils.matchesPeriod(s.dateIso, uiState.salesPeriodFilter) &&
                (uiState.salesCustomerFilter == "Semua" || s.customer == uiState.salesCustomerFilter) &&
                (uiState.salesStatusFilter == "Semua" || s.status == uiState.salesStatusFilter) &&
                (uiState.salesMethodFilter == "Semua" || s.method == uiState.salesMethodFilter) &&
                (q.isEmpty() || s.id.lowercase().contains(q) || s.customer.lowercase().contains(q) || s.notes.lowercase().contains(q))
        }
        when (uiState.salesSortOption) {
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
        item(key = "sales_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FluentSearchField(
                        value = uiState.salesSearch,
                        onValueChange = onSearchChange,
                        placeholder = "Cari ID struk / pelanggan...",
                        modifier = Modifier.weight(1f)
                    )
                    FluentAdvancedFilterButton(
                        activeCount = uiState.activeSalesFilterCount,
                        onClick = onOpenFilterDrawer,
                        modifier = Modifier.testTag("sales_filter_drawer_button")
                    )
                }
                Text(
                    text = "Menampilkan ${filtered.size} dari ${sales.size} transaksi",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (isSyncing) {
            item(key = "sales_shimmer") { FluentListShimmer(count = 4) }
        } else if (filtered.isEmpty()) {
            item(key = "sales_empty") { FluentEmptyState("Tidak ada transaksi ditemukan.") }
        } else {
            items(filtered, key = { it.id }) { sale ->
                val (badgeText, badgeBg) = when (sale.status) {
                    "Lunas" -> colors.emeraldText to colors.emeraldBg
                    "Pending" -> colors.amberText to colors.amberBg
                    else -> colors.roseText to colors.roseBg
                }
                FluentCard(onClick = { onSaleClick(sale) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${sale.id} • ${FilterDateUtils.formatShortDate(sale.dateIso)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = sale.customer,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        StatusBadge(text = sale.status, textColor = badgeText, backgroundColor = badgeBg)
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.inputBackground)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = sale.method,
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
                            text = FormatUtils.formatRupiah(sale.total),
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
