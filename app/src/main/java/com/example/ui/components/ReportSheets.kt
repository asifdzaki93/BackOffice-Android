package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ProductAuditDetail
import com.example.data.ReportFilterState
import com.example.data.ReportPeriod
import com.example.ui.theme.FluentTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportFilterBottomSheet(
    filter: ReportFilterState,
    divisionOptions: List<String>,
    groupOptions: List<String>,
    matchedCount: Int,
    onUpdateFilter: (ReportFilterState) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val alias = FluentTheme.alias
    val kind = filter.reportKind

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { FluentSheetHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Filter ${kind.label}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = alias.neutralForeground1,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$matchedCount baris cocok dengan filter aktif",
                        style = MaterialTheme.typography.labelSmall,
                        color = alias.neutralForeground2
                    )
                }
                IconButton(onClick = onDismiss) {
                    FluentIcon(
                        resId = FluentIcons.Dismiss,
                        contentDescription = "Tutup filter laporan",
                        tint = alias.neutralForeground2,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = alias.neutralStroke2, modifier = Modifier.padding(vertical = 8.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (kind.hasSearchFilter) {
                    FluentFormSection(title = "Pencarian Dokumen") {
                        FluentSearchField(
                            value = filter.searchQuery,
                            onValueChange = { onUpdateFilter(filter.copy(searchQuery = it)) },
                            placeholder = "Cari invoice / pelanggan / SKU...",
                            modifier = Modifier.testTag("report_filter_search_input")
                        )
                    }
                }

                if (kind.hasDateFilter) {
                    FluentFormSection(title = "Periode Laporan") {
                        val row1 = listOf(ReportPeriod.TODAY, ReportPeriod.DAYS_7, ReportPeriod.DAYS_30)
                        val row2 = listOf(ReportPeriod.MONTH, ReportPeriod.YEAR, ReportPeriod.CUSTOM)
                        FluentFilterChipGroup(
                            options = row1.map { it.label },
                            selectedOption = filter.period.label,
                            onSelect = { label ->
                                onUpdateFilter(filter.copy(period = ReportPeriod.fromLabel(label)))
                            }
                        )
                        FluentFilterChipGroup(
                            options = row2.map { it.label },
                            selectedOption = filter.period.label,
                            onSelect = { label ->
                                onUpdateFilter(filter.copy(period = ReportPeriod.fromLabel(label)))
                            }
                        )
                        if (filter.period == ReportPeriod.CUSTOM) {
                            val (monthStart, todayEnd) = remember { com.example.ui.FilterDateUtils.currentMonthRange() }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FluentFieldLabel("Dari Tanggal")
                                    FluentTextBox(
                                        value = filter.fromDateIso,
                                        onValueChange = { onUpdateFilter(filter.copy(fromDateIso = it)) },
                                        placeholder = monthStart,
                                        leadingIcon = FluentIcons.Calendar
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FluentFieldLabel("Sampai Tanggal")
                                    FluentTextBox(
                                        value = filter.toDateIso,
                                        onValueChange = { onUpdateFilter(filter.copy(toDateIso = it)) },
                                        placeholder = todayEnd,
                                        leadingIcon = FluentIcons.Calendar
                                    )
                                }
                            }
                        }
                    }
                }

                if (kind.hasDivisionFilter) {
                    FluentFormSection(title = "Cakupan Barang") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Divisi")
                                FluentDropdownChip(
                                    selectedLabel = filter.division,
                                    options = divisionOptions,
                                    onSelect = { newDiv ->
                                        onUpdateFilter(filter.copy(division = newDiv, group = "Semua"))
                                    },
                                    isHighlighted = filter.division != "Semua",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel("Kelompok")
                                FluentDropdownChip(
                                    selectedLabel = filter.group,
                                    options = groupOptions,
                                    onSelect = { newGrp ->
                                        onUpdateFilter(filter.copy(group = newGrp))
                                    },
                                    isHighlighted = filter.group != "Semua",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                if (kind.hasDeadStockDays) {
                    FluentFormSection(title = "Ambang Tidak Terjual (Dead Stock)") {
                        val dayOpts = listOf(30, 60, 90, 180)
                        FluentFilterChipGroup(
                            options = dayOpts.map { "$it Hari" },
                            selectedOption = "${filter.deadStockDays} Hari",
                            onSelect = { chosen ->
                                val d = chosen.filter(Char::isDigit).toIntOrNull() ?: 30
                                onUpdateFilter(filter.copy(deadStockDays = d))
                            }
                        )
                    }
                }

                if (kind.supportsZeroSalesToggle) {
                    FluentFormSection(title = "Opsi Produk") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Sertakan produk 0 terjual",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = alias.neutralForeground1
                                )
                                Text(
                                    text = "Tampilkan SKU aktif meski belum ada transaksi",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = alias.neutralForeground2
                                )
                            }
                            FluentToggleSwitch(
                                checked = filter.includeZeroSales,
                                onCheckedChange = { onUpdateFilter(filter.copy(includeZeroSales = it)) },
                                contentDesc = "Sertakan produk 0 terjual"
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FluentSecondaryButton(
                    text = "Reset",
                    onClick = onReset,
                    enabled = filter.hasResettableFilters,
                    modifier = Modifier.weight(0.42f).testTag("report_filter_reset_button")
                )
                FluentPrimaryButton(
                    text = "Terapkan ($matchedCount data)",
                    onClick = onDismiss,
                    modifier = Modifier.weight(0.58f).testTag("report_filter_apply_button")
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductAuditBottomSheet(
    audit: ProductAuditDetail,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val alias = FluentTheme.alias
    val colors = FluentTheme.colors

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { FluentSheetHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = audit.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = alias.neutralForeground1,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${audit.code} · ${audit.metaLine}",
                        style = MaterialTheme.typography.labelSmall,
                        color = alias.neutralForeground2
                    )
                }
                IconButton(onClick = onDismiss) {
                    FluentIcon(
                        resId = FluentIcons.Dismiss,
                        contentDescription = "Tutup audit produk",
                        tint = alias.neutralForeground2,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Ringkasan Audit Produk (sesuai panel samping kanan desktop)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = alias.neutralBackground3,
                border = BorderStroke(alias.strokeWidthDefault, alias.neutralStroke1)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AuditPairRow("Hrg Beli", audit.buyPriceText, "Hrg Jual", audit.sellPriceText)
                    AuditPairRow("Qty Jual", audit.qtySoldText, "Qty Retur", audit.qtyReturnText)
                    AuditPairRow("Diskon", audit.discountText, "HPP", audit.hppText)
                    HorizontalDivider(color = alias.neutralStroke2, modifier = Modifier.padding(vertical = 2.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Omzet Bersih", style = MaterialTheme.typography.bodySmall, color = alias.neutralForeground2)
                        Text(audit.netRevenueText, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = alias.neutralForeground1)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Laba Kotor", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = alias.neutralForeground1)
                        Text(
                            text = "${audit.grossProfitText} ${audit.marginText}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.emeraldText
                        )
                    }
                }
            }

            Text(
                text = "Riwayat Struk Transaksi (${audit.transactions.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = alias.neutralForeground1
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (audit.transactions.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Tidak ada transaksi untuk produk ini pada periode terpilih.",
                            style = MaterialTheme.typography.bodySmall,
                            color = alias.neutralForeground2
                        )
                    }
                } else {
                    audit.transactions.forEach { tx ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = alias.neutralBackground1,
                            border = BorderStroke(alias.strokeWidthDefault, alias.neutralStroke2)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = tx.notrans,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = alias.neutralForeground1
                                        )
                                        StatusBadge(
                                            text = tx.typeLabel,
                                            textColor = if (tx.isReturn) colors.roseText else colors.emeraldText,
                                            backgroundColor = if (tx.isReturn) colors.roseBg else colors.emeraldBg
                                        )
                                    }
                                    Text(tx.dateTimeText, style = MaterialTheme.typography.labelSmall, color = alias.neutralForeground2)
                                    Text(tx.customerCashier, style = MaterialTheme.typography.labelSmall, color = alias.neutralForeground2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${tx.qtyPriceText} · ${tx.method}", style = MaterialTheme.typography.labelSmall, color = alias.neutralForeground2)
                                    if (tx.discountText.isNotBlank()) {
                                        Text(tx.discountText, style = MaterialTheme.typography.labelSmall, color = colors.amberText, fontWeight = FontWeight.Medium)
                                    }
                                }
                                Text(
                                    text = tx.subtotalText,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = alias.brandForeground1
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = audit.footerText,
                style = MaterialTheme.typography.labelSmall,
                color = alias.neutralForeground2
            )
            FluentSecondaryButton(
                text = "Tutup",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AuditPairRow(l1: String, v1: String, l2: String, v2: String) {
    val alias = FluentTheme.alias
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(l1, style = MaterialTheme.typography.labelSmall, color = alias.neutralForeground2)
            Text(v1, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = alias.neutralForeground1)
        }
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(l2, style = MaterialTheme.typography.labelSmall, color = alias.neutralForeground2)
            Text(v2, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = alias.neutralForeground1)
        }
    }
}
