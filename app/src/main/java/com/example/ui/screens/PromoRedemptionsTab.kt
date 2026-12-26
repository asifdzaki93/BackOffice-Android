package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.api.LoyaltyRedemptionRow
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPillButton
import com.example.ui.components.FluentSearchField
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private enum class RedemptionPeriodFilter(val label: String) {
    THIS_MONTH("Bulan Ini"),
    LAST_7("7 Hari"),
    LAST_30("30 Hari"),
    ALL("Semua");

    fun dateRange(): Pair<String?, String?> {
        if (this == ALL) return null to null
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayCal = Calendar.getInstance()
        val end = fmt.format(todayCal.time)
        val startCal = (todayCal.clone() as Calendar).apply {
            when (this@RedemptionPeriodFilter) {
                THIS_MONTH -> set(Calendar.DAY_OF_MONTH, 1)
                LAST_7 -> add(Calendar.DAY_OF_YEAR, -6)
                LAST_30 -> add(Calendar.DAY_OF_YEAR, -29)
                ALL -> Unit
            }
        }
        val start = fmt.format(startCal.time)
        return "${start}T00:00:00" to "${end}T23:59:59"
    }
}

/**
 * Tab Riwayat Penukaran poin, voucher, dan hadiah di halaman Promo & Voucher
 * dengan penataan baris padat dan filter rentang tanggal ringkas.
 */
@Composable
internal fun PromoRedemptionsTab(
    rows: List<LoyaltyRedemptionRow>,
    isLoading: Boolean,
    errorMessage: String?,
    onLoad: (from: String?, to: String?) -> Unit
) {
    val colors = FluentTheme.colors
    var period by remember { mutableStateOf(RedemptionPeriodFilter.THIS_MONTH) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(period) {
        val (from, to) = period.dateRange()
        onLoad(from, to)
    }

    val filtered = remember(rows, query) {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) rows
        else rows.filter {
            it.namaPelanggan.lowercase(Locale.ROOT).contains(q) ||
                it.noTrans.lowercase(Locale.ROOT).contains(q) ||
                it.jenis.lowercase(Locale.ROOT).contains(q) ||
                it.keterangan.lowercase(Locale.ROOT).contains(q)
        }
    }

    val totalValue = remember(filtered) { filtered.sumOf { it.nilai } }
    val totalPoints = remember(filtered) { filtered.sumOf { it.poin } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("promo_redemptions_tab"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RedemptionPeriodFilter.entries.forEach { option ->
                        FluentPillButton(
                            text = option.label,
                            selected = period == option,
                            onClick = { period = option },
                            modifier = Modifier.testTag("redemption_period_${option.name.lowercase()}")
                        )
                    }
                }
                IconButton(
                    onClick = {
                        val (from, to) = period.dateRange()
                        onLoad(from, to)
                    },
                    modifier = Modifier.testTag("redemption_refresh_btn")
                ) {
                    FluentIcon(
                        resId = FluentIcons.ArrowSync,
                        contentDescription = "Muat ulang riwayat penukaran",
                        tint = colors.accentBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        item {
            FluentSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Cari pelanggan, no. transaksi, jenis...",
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("redemption_search_input")
            )
        }

        if (!errorMessage.isNullOrBlank()) {
            item {
                FluentInfoBar(message = errorMessage, severity = InfoBarSeverity.WARNING)
            }
        }

        if (filtered.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${filtered.size} penukaran • ${totalPoints} poin",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Total ${FormatUtils.formatRupiah(totalValue)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accentBlue
                    )
                }
            }
        }

        when {
            isLoading -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = "  Memuat riwayat penukaran...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            filtered.isEmpty() -> {
                item {
                    FluentCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FluentIcon(
                                resId = FluentIcons.ArrowReset,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = if (query.isBlank()) {
                                    "Belum ada penukaran poin, voucher, atau hadiah pada periode ini."
                                } else {
                                    "Tidak ada riwayat yang cocok dengan \"$query\"."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            else -> {
                item {
                    FluentCard(contentPadding = PaddingValues(0.dp), modifier = Modifier.fillMaxWidth()) {
                        filtered.forEachIndexed { idx, row ->
                            if (idx > 0) {
                                HorizontalDivider(color = colors.dividerColor)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = row.namaPelanggan.ifBlank { row.kodePelanggan },
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val dateText = FilterDateUtils.formatShortDate(row.tanggal)
                                        .ifBlank { row.tanggal.take(10) }
                                    val meta = buildString {
                                        append(dateText)
                                        if (row.noTrans.isNotBlank()) append(" • ${row.noTrans}")
                                        if (row.keterangan.isNotBlank()) append(" • ${row.keterangan}")
                                    }
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    if (row.nilai > 0L) {
                                        Text(
                                            text = FormatUtils.formatRupiah(row.nilai),
                                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.Bold,
                                            color = colors.emeraldText
                                        )
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (row.jenis.isNotBlank()) {
                                            StatusBadge(
                                                text = row.jenis,
                                                textColor = colors.accentBlue,
                                                backgroundColor = colors.inputBackground
                                            )
                                        }
                                        if (row.poin != 0) {
                                            StatusBadge(
                                                text = "${row.poin} pt",
                                                textColor = colors.amberText,
                                                backgroundColor = colors.amberBg
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
