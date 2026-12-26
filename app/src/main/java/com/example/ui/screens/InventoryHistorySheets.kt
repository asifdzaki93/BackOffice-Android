package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.api.StockAdjustmentDetail
import com.example.data.api.StockAdjustmentHistoryRow
import com.example.data.api.WarehouseMutationDetail
import com.example.data.api.WarehouseMutationHistoryRow
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdjustmentHistorySheet(
    rows: List<StockAdjustmentHistoryRow>,
    isLoading: Boolean,
    error: String?,
    detail: StockAdjustmentDetail?,
    isDetailLoading: Boolean,
    onLoadList: () -> Unit,
    onSelectRow: (String) -> Unit,
    onClearDetail: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    LaunchedEffect(Unit) { onLoadList() }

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
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        if (detail != null || isDetailLoading) "Detail Penyesuaian" else "Histori Penyesuaian Stok",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        detail?.noTrans ?: "${rows.size} dokumen penyesuaian",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (detail != null || isDetailLoading) {
                    FluentSecondaryButton("Kembali", onClick = onClearDetail)
                } else {
                    FluentSecondaryButton("Tutup", onClick = onDismiss)
                }
            }
            HorizontalDivider(color = colors.dividerColor)

            when {
                isDetailLoading -> Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center
                ) { CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp) }

                detail != null -> {
                    FluentCard {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${detail.tanggal} • Gudang ${detail.kodeGudang}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            if (detail.keterangan.isNotBlank()) {
                                Text(detail.keterangan, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("Operator: ${detail.usrId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (detail.items.isEmpty()) {
                        Text("Tidak ada rincian item.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(detail.items, key = { "${detail.noTrans}_${it.kodeBarang}" }) { item ->
                                val diffFg = when {
                                    item.selisih > 0.0 -> colors.emeraldText
                                    item.selisih < 0.0 -> colors.roseText
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                FluentCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(item.namaBarang, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${item.kodeBarang} • Sistem ${item.stokSistem.toString().removeSuffix(".0")} → Fisik ${item.stokFisik.toString().removeSuffix(".0")} ${item.satuan}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        val sign = if (item.selisih > 0) "+" else ""
                                        Text(
                                            "$sign${item.selisih.toString().removeSuffix(".0")}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = diffFg
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                isLoading -> Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center
                ) { CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp) }

                !error.isNullOrBlank() -> FluentInfoBar(error, InfoBarSeverity.ERROR)

                rows.isEmpty() -> FluentCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Belum ada histori penyesuaian stok.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(rows, key = { "${it.noTrans}_${it.tanggal}" }) { r ->
                        FluentCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectRow(r.noTrans) }
                                .testTag("adj_history_row_${r.noTrans}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(r.noTrans, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${r.tanggal} • Gudang ${r.kodeGudang}${if (r.jumlahItem > 0) " • ${r.jumlahItem} item" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (r.keterangan.isNotBlank()) {
                                        Text(r.keterangan, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                FluentIcon(
                                    resId = FluentIcons.ChevronRight,
                                    contentDescription = "Lihat detail",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WarehouseMutationHistorySheet(
    rows: List<WarehouseMutationHistoryRow>,
    isLoading: Boolean,
    error: String?,
    detail: WarehouseMutationDetail?,
    isDetailLoading: Boolean,
    onLoadList: () -> Unit,
    onSelectRow: (String) -> Unit,
    onClearDetail: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    LaunchedEffect(Unit) { onLoadList() }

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
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        if (detail != null || isDetailLoading) "Detail Mutasi Gudang" else "Histori Mutasi Gudang",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        detail?.kodeMutasi ?: "${rows.size} mutasi tercatat",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (detail != null || isDetailLoading) {
                    FluentSecondaryButton("Kembali", onClick = onClearDetail)
                } else {
                    FluentSecondaryButton("Tutup", onClick = onDismiss)
                }
            }
            HorizontalDivider(color = colors.dividerColor)

            when {
                isDetailLoading -> Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center
                ) { CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp) }

                detail != null -> {
                    FluentCard {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${detail.gudangAsal} → ${detail.gudangTujuan}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("${detail.tanggal} • Operator ${detail.usrId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (detail.keterangan.isNotBlank()) {
                                Text(detail.keterangan, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (detail.items.isEmpty()) {
                        Text("Tidak ada rincian item.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(detail.items, key = { "${detail.kodeMutasi}_${it.kodeBarang}" }) { item ->
                                FluentCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(item.namaBarang, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(item.kodeBarang, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        StatusBadge(
                                            text = "${item.qty.toString().removeSuffix(".0")} ${item.satuan}",
                                            textColor = colors.accentBlue,
                                            backgroundColor = colors.navPillActiveBg.copy(alpha = 0.7f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                isLoading -> Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center
                ) { CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp) }

                !error.isNullOrBlank() -> FluentInfoBar(error, InfoBarSeverity.ERROR)

                rows.isEmpty() -> FluentCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Belum ada histori mutasi antar gudang.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(rows, key = { "${it.kodeMutasi}_${it.tanggal}" }) { r ->
                        FluentCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectRow(r.kodeMutasi) }
                                .testTag("wh_mut_history_row_${r.kodeMutasi}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text("${r.kodeMutasi} • ${r.gudangAsal} → ${r.gudangTujuan}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${r.tanggal}${if (r.jumlahItem > 0) " • ${r.jumlahItem} item" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                FluentIcon(
                                    resId = FluentIcons.ChevronRight,
                                    contentDescription = "Lihat detail",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
