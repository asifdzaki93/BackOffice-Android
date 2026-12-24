package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MasterItemEntity
import com.example.data.api.BundleAndReturnRules
import com.example.data.api.BundleComponentRequest
import com.example.data.api.BundleComponentRow
import com.example.data.api.ItemAdvancedDetail
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentTheme
import java.util.Locale
import kotlin.math.abs

/**
 * Drawer Editor Khusus Barang Gabungan dengan layout sticky tersendiri
 * (header KPI tetap, isi bergulir tunggal, dan footer Batal/Simpan selalu terlihat).
 * Dirancang untuk dirender langsung di dalam ModalBottomSheet tanpa pembungkus scroll ganda.
 */
@Composable
fun BundleEditorSheetContent(
    item: MasterItemEntity,
    initialDetail: ItemAdvancedDetail?,
    catalogItems: List<MasterItemEntity>,
    isBusy: Boolean = false,
    onLoadAdvancedDetail: (suspend (String) -> ItemAdvancedDetail?)? = null,
    onCancel: () -> Unit,
    onSave: (components: List<BundleComponentRequest>, syncHpp: Boolean) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias

    val catalogById = remember(catalogItems) { catalogItems.associateBy { it.id } }
    val draft = remember(item.id) {
        mutableStateListOf<BundleComponentRow>().apply {
            initialDetail?.bundleComponents?.let { addAll(it) }
        }
    }
    var isLoading by remember(item.id) { mutableStateOf(initialDetail == null && onLoadAdvancedDetail != null) }
    var searchQuery by remember(item.id) { mutableStateOf("") }
    var syncHpp by remember(item.id) { mutableStateOf(false) }
    var validationError by remember(item.id) { mutableStateOf<String?>(null) }
    var blockedHint by remember(item.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(item.id) {
        if (initialDetail == null && onLoadAdvancedDetail != null) {
            isLoading = true
            val loaded = onLoadAdvancedDetail(item.id)
            if (loaded != null && draft.isEmpty()) {
                draft.addAll(loaded.bundleComponents)
            }
            isLoading = false
        }
    }

    val (computedRows, summary) = remember(draft.toList(), item.price, catalogById) {
        BundleAndReturnRules.computeSummary(draft.toList(), item.price, catalogById)
    }

    val addedCodes = remember(draft.toList()) { draft.map { it.kodeBarang.lowercase(Locale.ROOT) }.toSet() }
    val searchResults = remember(searchQuery, catalogItems, addedCodes, item.id) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) emptyList()
        else catalogItems
            .asSequence()
            .filter {
                !it.id.equals(item.id, ignoreCase = true) &&
                    it.id.lowercase(Locale.ROOT) !in addedCodes &&
                    (it.name.lowercase(Locale.ROOT).contains(q) ||
                        it.id.lowercase(Locale.ROOT).contains(q) ||
                        it.sku.lowercase(Locale.ROOT).contains(q))
            }
            .take(6)
            .toList()
    }

    val marginLabel = String.format(Locale.US, "%.1f%%", summary.estimatedMarginPercent)
    val marginColor = if (summary.estimatedProfit >= 0L) colors.emeraldText else alias.statusDangerFg

    FluentDrawerStickyLayout(
        modifier = Modifier.testTag("bundle_editor_sheet"),
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Komponen Barang Gabungan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${item.name} • ${item.id} • Jual ${FormatUtils.formatRupiah(item.price)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Ringkasan KPI 3 kolom compact tetap di header
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BundleKpiMini(
                        label = "Est. HPP",
                        value = FormatUtils.formatRupiah(summary.totalEstimatedHpp),
                        sub = "Lama: ${FormatUtils.formatRupiah(item.cost)}",
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1.1f)
                    )
                    BundleKpiMini(
                        label = "Est. Margin",
                        value = marginLabel,
                        sub = FormatUtils.formatRupiah(summary.estimatedProfit),
                        valueColor = marginColor,
                        modifier = Modifier.weight(0.9f)
                    )
                    BundleKpiMini(
                        label = "Maks. Paket",
                        value = "${summary.effectiveBundleStock}",
                        sub = summary.bottleneckNama.ifBlank { "Belum ada" },
                        valueColor = if (summary.effectiveBundleStock > 0) alias.brandForeground1 else alias.statusDangerFg,
                        modifier = Modifier.weight(0.9f)
                    )
                }
            }
        },
        body = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Cari & tambah komponen
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = alias.neutralBackground1,
                    border = BorderStroke(1.dp, alias.neutralStroke2)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Tambah Komponen",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FluentTextBox(
                            value = searchQuery,
                            onValueChange = {
                                searchQuery = it
                                blockedHint = null
                            },
                            placeholder = "Cari nama, kode PLU, atau barcode...",
                            leadingIcon = FluentIcons.Search,
                            modifier = Modifier.testTag("bundle_editor_search_input")
                        )
                        blockedHint?.let { msg ->
                            FluentInfoBar(message = msg, severity = InfoBarSeverity.WARNING)
                        }
                        if (searchQuery.isNotBlank() && searchResults.isEmpty()) {
                            Text(
                                text = "Tidak ada barang yang cocok atau sudah ada di daftar.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (searchResults.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                searchResults.forEach { candidate ->
                                    val blockedBundle = BundleAndReturnRules.isBundleType(candidate.itemType)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clickable {
                                                if (blockedBundle) {
                                                    blockedHint = "${candidate.name} bertipe Barang Gabungan — tidak dapat dimasukkan sebagai komponen paket lain."
                                                } else {
                                                    draft.add(
                                                        BundleComponentRow(
                                                            kodeBarang = candidate.id,
                                                            namaBarang = candidate.name,
                                                            jml = 1.0,
                                                            satuan = candidate.unit,
                                                            hrgBeli = candidate.cost,
                                                            stok = candidate.stock.toDouble(),
                                                            jenis = candidate.itemType
                                                        )
                                                    )
                                                    searchQuery = ""
                                                    validationError = null
                                                    blockedHint = null
                                                }
                                            }
                                            .padding(vertical = 6.dp, horizontal = 4.dp)
                                            .testTag("bundle_search_candidate_${candidate.id}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(
                                                text = candidate.name,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                color = if (blockedBundle) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${candidate.id} • Stok ${candidate.stock} ${candidate.unit} • HPP ${FormatUtils.formatRupiah(candidate.cost)}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (blockedBundle) {
                                            StatusBadge(
                                                text = "Diblokir",
                                                textColor = alias.statusWarningFg,
                                                backgroundColor = alias.statusWarningBg
                                            )
                                        } else {
                                            FluentIcon(
                                                resId = FluentIcons.Add,
                                                contentDescription = "Tambah ${candidate.name}",
                                                tint = alias.brandForeground1,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = colors.dividerColor)
                                }
                            }
                        }
                    }
                }

                // Daftar komponen aktif
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = colors.cardBackground,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Daftar Komponen (${computedRows.size})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            }
                        }

                        if (computedRows.isEmpty() && !isLoading) {
                            Text(
                                text = "Belum ada komponen. Gunakan pencarian di atas untuk menambahkan isi paket.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            computedRows.forEachIndexed { idx, row ->
                                if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                                BundleDraftComponentRow(
                                    row = row,
                                    onChangeQty = { nextQty ->
                                        val pos = draft.indexOfFirst { it.kodeBarang == row.kodeBarang }
                                        if (pos >= 0) {
                                            draft[pos] = draft[pos].copy(jml = nextQty)
                                            validationError = null
                                        }
                                    },
                                    onRemove = {
                                        draft.removeAll { it.kodeBarang == row.kodeBarang }
                                        validationError = null
                                    }
                                )
                            }
                        }
                    }
                }

                // Opsi opsional sync HPP induk
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { syncHpp = !syncHpp }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Samakan HPP paket ke Estimasi HPP",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Memperbarui HRG_BELI & HPP paket induk saat disimpan.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FluentToggleSwitch(
                        checked = syncHpp,
                        onCheckedChange = { syncHpp = it },
                        contentDesc = "Samakan HPP paket ke estimasi",
                        modifier = Modifier.testTag("bundle_editor_sync_hpp_toggle")
                    )
                }
            }
        },
        footer = {
            validationError?.let { err ->
                FluentInfoBar(message = err, severity = InfoBarSeverity.ERROR)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FluentSecondaryButton(
                    text = "Batal",
                    enabled = !isBusy,
                    onClick = onCancel,
                    modifier = Modifier.weight(0.9f).testTag("bundle_editor_cancel_button")
                )
                FluentPrimaryButton(
                    text = if (isBusy) "Menyimpan..." else "Simpan Komponen",
                    leadingIcon = FluentIcons.Save,
                    enabled = !isBusy && !isLoading,
                    onClick = {
                        val err = BundleAndReturnRules.validateBundleComponents(item.id, draft.toList(), catalogById)
                        if (err != null) {
                            validationError = err
                            return@FluentPrimaryButton
                        }
                        validationError = null
                        val req = draft.map {
                            BundleComponentRequest(kodeBarang = it.kodeBarang.trim(), jml = it.jml)
                        }
                        onSave(req, syncHpp)
                    },
                    modifier = Modifier.weight(1.3f).testTag("bundle_editor_save_button")
                )
            }
        }
    )
}

@Composable
private fun BundleDraftComponentRow(
    row: BundleComponentRow,
    onChangeQty: (Double) -> Unit,
    onRemove: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    var qtyText by remember(row.kodeBarang, row.jml) {
        mutableStateOf(formatCompactQty(row.jml))
    }
    val (statusLabel, fg, bg) = bundleStockBadge(
        row,
        colors.emeraldText, colors.emeraldBg,
        colors.amberText, colors.amberBg,
        colors.roseText, colors.roseBg
    )

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
                Text(
                    text = row.namaBarang.ifBlank { row.kodeBarang },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${row.kodeBarang} • Stok ${formatCompactQty(row.stok)} ${row.satuan}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("bundle_remove_${row.kodeBarang}")
            ) {
                FluentIcon(
                    resId = FluentIcons.Delete,
                    contentDescription = "Hapus komponen",
                    tint = colors.roseText,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StatusBadge(text = statusLabel, textColor = fg, backgroundColor = bg)
                if (row.isStockBottleneck) {
                    StatusBadge(
                        text = "Penghambat",
                        textColor = alias.brandForeground1,
                        backgroundColor = alias.brandBackground2.copy(alpha = 0.55f)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        if (row.jml > 1.0) onChangeQty((row.jml - 1.0).coerceAtLeast(1.0))
                    },
                    modifier = Modifier.testTag("bundle_dec_${row.kodeBarang}")
                ) {
                    FluentIcon(
                        resId = FluentIcons.SubtractSmall,
                        contentDescription = "Kurangi qty",
                        modifier = Modifier.size(16.dp)
                    )
                }
                FluentTextBox(
                    value = qtyText,
                    onValueChange = { raw ->
                        qtyText = raw
                        val parsed = raw.replace(',', '.').toDoubleOrNull()
                        if (parsed != null && parsed.isFinite() && parsed > 0.0) onChangeQty(parsed)
                    },
                    placeholder = "1",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .width(72.dp)
                        .testTag("bundle_qty_${row.kodeBarang}")
                )
                IconButton(
                    onClick = { onChangeQty(row.jml + 1.0) },
                    modifier = Modifier.testTag("bundle_inc_${row.kodeBarang}")
                ) {
                    FluentIcon(
                        resId = FluentIcons.AddSmall,
                        contentDescription = "Tambah qty",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "HPP ${FormatUtils.formatRupiah(row.hrgBeli)} / ${row.satuan.ifBlank { "unit" }}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Subtotal ${FormatUtils.formatRupiah(row.subtotalHpp)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
internal fun BundleKpiMini(
    label: String,
    value: String,
    sub: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val alias = FluentTheme.alias
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = alias.neutralBackground1,
        border = BorderStroke(1.dp, alias.neutralStroke2)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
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
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

internal fun bundleStockBadge(
    row: BundleComponentRow,
    okFg: Color,
    okBg: Color,
    warnFg: Color,
    warnBg: Color,
    errFg: Color,
    errBg: Color
): Triple<String, Color, Color> = when {
    row.stok <= 0.0 || row.maxPackages <= 0 -> Triple("Habis", errFg, errBg)
    row.maxPackages <= 3 -> Triple("Menipis", warnFg, warnBg)
    else -> Triple("Cukup", okFg, okBg)
}

internal fun formatCompactQty(v: Double): String {
    if (!v.isFinite()) return "0"
    return if (abs(v - v.toLong().toDouble()) < 0.0001) v.toLong().toString()
    else String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
}
