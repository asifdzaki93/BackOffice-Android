package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MasterItemEntity
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.OperationalP2State
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPillButton
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentTextBox
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentTheme

enum class GranularReportTab(val label: String) {
    COMMISSION("Komisi"),
    REDEMPTIONS("Penukaran"),
    ITEM_HISTORY("Histori Brg"),
    SERVICE_ORDERS("Service")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GranularReportsSheet(
    p2State: OperationalP2State,
    catalogItems: List<MasterItemEntity>,
    onLoadCommission: (from: String?, to: String?) -> Unit,
    onLoadRedemptions: (from: String?, to: String?) -> Unit,
    onLoadItemHistory: (kodeBarang: String, limit: Int) -> Unit,
    onLoadServiceOrders: (from: String?, to: String?, status: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    var activeTab by remember { mutableStateOf(GranularReportTab.COMMISSION) }
    var fromDate by remember { mutableStateOf(FilterDateUtils.plusMonthsIso(months = -1)) }
    var toDate by remember { mutableStateOf(FilterDateUtils.REFERENCE_TODAY_ISO) }
    var itemCode by remember { mutableStateOf(catalogItems.firstOrNull()?.id.orEmpty()) }
    var limitText by remember { mutableStateOf("100") }
    var serviceStatus by remember { mutableStateOf("Semua") }

    fun loadActive() {
        when (activeTab) {
            GranularReportTab.COMMISSION -> onLoadCommission(fromDate.trim().ifBlank { null }, toDate.trim().ifBlank { null })
            GranularReportTab.REDEMPTIONS -> onLoadRedemptions(fromDate.trim().ifBlank { null }, toDate.trim().ifBlank { null })
            GranularReportTab.ITEM_HISTORY -> if (itemCode.isNotBlank()) {
                onLoadItemHistory(itemCode.trim(), (limitText.toIntOrNull() ?: 100).coerceIn(10, 500))
            }
            GranularReportTab.SERVICE_ORDERS -> onLoadServiceOrders(
                fromDate.trim().ifBlank { null },
                toDate.trim().ifBlank { null },
                serviceStatus.takeUnless { it == "Semua" }
            )
        }
    }

    LaunchedEffect(activeTab) { loadActive() }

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
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Laporan Operasional", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Komisi, poin/voucher, histori barang & service", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FluentSecondaryButton("Tutup", onClick = onDismiss)
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GranularReportTab.entries.forEach { tab ->
                    FluentPillButton(
                        text = tab.label,
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        modifier = Modifier.testTag("granular_report_tab_${tab.name.lowercase()}")
                    )
                }
            }

            if (activeTab == GranularReportTab.ITEM_HISTORY) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FluentTextBox(
                        value = itemCode,
                        onValueChange = { itemCode = it },
                        placeholder = "Kode barang (mis. B0001)",
                        leadingIcon = FluentIcons.Search,
                        modifier = Modifier.weight(1.4f).testTag("granular_item_code_input")
                    )
                    FluentTextBox(
                        value = limitText,
                        onValueChange = { if (it.all(Char::isDigit)) limitText = it },
                        placeholder = "100",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.6f).testTag("granular_item_limit_input")
                    )
                }
                FluentPrimaryButton(
                    text = "Muat Histori Barang",
                    enabled = itemCode.isNotBlank() && !p2State.isGranularReportLoading,
                    onClick = { loadActive() },
                    modifier = Modifier.fillMaxWidth().testTag("granular_load_btn")
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FluentTextBox(
                        value = fromDate,
                        onValueChange = { fromDate = it },
                        placeholder = "Dari YYYY-MM-DD",
                        leadingIcon = FluentIcons.Calendar,
                        modifier = Modifier.weight(1f)
                    )
                    FluentTextBox(
                        value = toDate,
                        onValueChange = { toDate = it },
                        placeholder = "Sampai YYYY-MM-DD",
                        leadingIcon = FluentIcons.Calendar,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (activeTab == GranularReportTab.SERVICE_ORDERS) {
                    FluentDropdownChip(
                        selectedLabel = serviceStatus,
                        options = listOf("Semua", "Proses", "Selesai", "Batal"),
                        onSelect = { serviceStatus = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                FluentPrimaryButton(
                    text = "Muat Laporan",
                    enabled = !p2State.isGranularReportLoading,
                    onClick = { loadActive() },
                    modifier = Modifier.fillMaxWidth().testTag("granular_load_btn")
                )
            }

            HorizontalDivider(color = colors.dividerColor)

            when {
                p2State.isGranularReportLoading -> Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center
                ) { CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp) }

                !p2State.granularReportError.isNullOrBlank() ->
                    FluentInfoBar(p2State.granularReportError, InfoBarSeverity.ERROR)

                activeTab == GranularReportTab.COMMISSION -> {
                    if (p2State.salesmanCommissions.isEmpty()) {
                        FluentCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Belum ada data komisi karyawan pada periode ini.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(p2State.salesmanCommissions, key = { it.kodeKaryawan }) { row ->
                                FluentCard {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(row.namaKaryawan, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("${row.kodeKaryawan} • ${row.totalTransaksi} trx • ${row.totalPoin.toString().removeSuffix(".0")} poin", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(FormatUtils.formatRupiah(row.estimasiKomisi), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.emeraldText)
                                            Text("Omzet ${FormatUtils.formatRupiahCompact(row.totalPenjualan)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                activeTab == GranularReportTab.REDEMPTIONS -> {
                    if (p2State.loyaltyRedemptions.isEmpty()) {
                        FluentCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Belum ada penukaran poin/voucher/hadiah pada periode ini.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(p2State.loyaltyRedemptions, key = { "${it.noTrans}_${it.tanggal}_${it.kodePelanggan}" }) { row ->
                                FluentCard {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(row.namaPelanggan, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${row.tanggal} • ${row.jenis} • ${row.noTrans}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            if (row.keterangan.isNotBlank()) {
                                                Text(row.keterangan, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            if (row.nilai > 0L) {
                                                Text(FormatUtils.formatRupiah(row.nilai), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.accentBlue)
                                            }
                                            if (row.poin != 0) {
                                                Text("${row.poin} poin", style = MaterialTheme.typography.labelSmall, color = colors.amberText, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                activeTab == GranularReportTab.ITEM_HISTORY -> {
                    if (p2State.itemHistoryRows.isEmpty()) {
                        FluentCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Belum ada histori mutasi untuk kode barang tersebut.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(p2State.itemHistoryRows, key = { "${it.noTrans}_${it.tanggal}_${it.jenis}_${it.saldoAkhir}" }) { row ->
                                FluentCard {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text("${row.jenis} • ${row.noTrans}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${row.tanggal} • Gudang ${row.gudang}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            val delta = when {
                                                row.masuk > 0 -> "+${row.masuk.toString().removeSuffix(".0")}"
                                                row.keluar > 0 -> "-${row.keluar.toString().removeSuffix(".0")}"
                                                else -> "0"
                                            }
                                            val deltaColor = when {
                                                row.masuk > 0 -> colors.emeraldText
                                                row.keluar > 0 -> colors.roseText
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                            Text(delta, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = deltaColor)
                                            Text("Saldo ${row.saldoAkhir.toString().removeSuffix(".0")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                activeTab == GranularReportTab.SERVICE_ORDERS -> {
                    if (p2State.serviceOrderReports.isEmpty()) {
                        FluentCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Belum ada laporan order jasa/service pada periode ini.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(p2State.serviceOrderReports, key = { "${it.noTrans}_${it.tanggal}" }) { row ->
                                val isDone = row.status.equals("Selesai", true) || row.sisa <= 0L
                                FluentCard {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text("${row.noTrans} • ${row.namaPelanggan}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${row.tanggal} • ${row.perangkat}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(FormatUtils.formatRupiah(row.totalBiaya), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = colors.accentBlue)
                                            StatusBadge(
                                                text = row.status,
                                                textColor = if (isDone) colors.emeraldText else colors.amberText,
                                                backgroundColor = if (isDone) colors.emeraldBg else colors.amberBg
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
