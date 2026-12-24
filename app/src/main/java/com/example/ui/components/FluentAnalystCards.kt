package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.analyst.AnalystChatMessage
import com.example.data.ai.analyst.AnalystContextFilter
import com.example.data.ai.analyst.AnalystKpiMetric
import com.example.data.ai.analyst.AnalystStructuredCard
import com.example.data.ai.analyst.AnalystTone
import com.example.data.ai.analyst.DataAnalystSkillManifest
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentTheme

@Composable
fun AnalystUserBubble(
    message: AnalystChatMessage,
    modifier: Modifier = Modifier
) {
    val alias = FluentTheme.alias
    val bubbleBg = alias.brandBackground2.copy(alpha = if (alias.isDark) 0.32f else 0.72f)
    val bubbleBorder = FluentBlue.copy(alpha = if (alias.isDark) 0.35f else 0.25f)

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterEnd
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .testTag("analyst_user_bubble_${message.id}"),
            shape = RoundedCornerShape(
                topStart = 14.dp,
                topEnd = 4.dp,
                bottomStart = 14.dp,
                bottomEnd = 14.dp
            ),
            color = bubbleBg,
            border = BorderStroke(1.dp, bubbleBorder)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = message.timestampLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

/**
 * Kartu respons terstruktur Microsoft Fluent 2 untuk Asisten AI (Analis Data):
 * 1) Header Sparkle + Asisten AI • Analis Data + pil status
 * 2) Catatan Kualitas Data & Anomali (wajib tampil duluan sebelum rekomendasi)
 * 3) KPI Strip 3-kolom terbagi + footer audit (Periode • Filter • n=...)
 * 4) Fakta Terverifikasi vs Estimasi/Proyeksi
 * 5) Tabel ringkas padat dengan pil semantik
 * 6) Rekomendasi draf + Bar tombol aksi (Buka Cart PO, Detail Opname, Ekspor CSV)
 */
@Composable
fun AnalystResponseCard(
    message: AnalystChatMessage,
    card: AnalystStructuredCard,
    onOpenPoCart: (AnalystStructuredCard) -> Unit,
    onOpenOpnameDetail: () -> Unit,
    onExportCsv: (AnalystStructuredCard) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias

    val statusBg = when {
        card.isMutationRefused -> colors.roseBg
        card.isOfflineFallback -> colors.amberBg
        else -> alias.brandBackground2.copy(alpha = if (alias.isDark) 0.35f else 0.72f)
    }
    val statusFg = when {
        card.isMutationRefused -> colors.roseText
        card.isOfflineFallback -> colors.amberText
        else -> alias.brandForeground1
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("analyst_response_card_${message.id}"),
        shape = RoundedCornerShape(14.dp),
        color = colors.cardBackground,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Header Kartu
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = alias.brandForeground1,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = "Asisten AI • Analis Data",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = alias.brandForeground1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Surface(shape = RoundedCornerShape(10.dp), color = statusBg) {
                    Text(
                        text = card.modeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            // 2. Catatan Kualitas Data & Anomali (Tampil Pertama Sebelum Rekomendasi)
            if (card.dataQualityAlerts.isNotEmpty()) {
                val alertSeverity = if (card.isMutationRefused) InfoBarSeverity.ERROR else InfoBarSeverity.WARNING
                FluentInfoBar(
                    message = card.dataQualityAlerts.joinToString(" • "),
                    severity = alertSeverity,
                    modifier = Modifier.testTag("analyst_card_quality_alert")
                )
            }

            // 3. 3-Column Divided KPI Strip
            if (card.kpis.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        card.kpis.take(3).forEachIndexed { idx, kpi ->
                            if (idx > 0) {
                                VerticalDivider(
                                    modifier = Modifier.height(34.dp),
                                    color = colors.dividerColor
                                )
                            }
                            AnalystKpiCell(
                                metric = kpi,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Audit Metadata (Periode, Filter, Sampel n)
            Text(
                text = "Periode: ${card.auditMeta.period} • ${card.auditMeta.activeFilters} • n=${card.auditMeta.sampleSizeN}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // 4. Fakta Terverifikasi
            if (card.verifiedFacts.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "FAKTA TERVERIFIKASI",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = card.verifiedFacts,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // 5. Tabel Data Ringkas Fluent
            if (card.tableHeaders.isNotEmpty() && card.tableRows.isNotEmpty()) {
                AnalystCompactDataTable(
                    headers = card.tableHeaders,
                    rows = card.tableRows
                )
            }

            // 6. Estimasi / Proyeksi (Terpisah Tegas dari Fakta)
            if (card.estimatesAndProjections.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(9.dp),
                    color = colors.inputBackground
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "ESTIMASI & PROYEKSI",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = alias.brandForeground1
                        )
                        Text(
                            text = card.estimatesAndProjections,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // 7. Rekomendasi Draf
            if (card.recommendation.isNotBlank()) {
                Text(
                    text = card.recommendation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // 8. Bar Tombol Aksi (Buka Cart PO | Detail Opname | Ekspor CSV)
            val showPoBtn = card.suggestedPoLines.isNotEmpty() || card.isMutationRefused
            val showOpnameBtn = card.showOpnameAction
            val showCsvBtn = card.tableRows.isNotEmpty()
            if (showPoBtn || showOpnameBtn || showCsvBtn) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showPoBtn) {
                        AnalystActionPill(
                            label = "Buka Cart PO",
                            isPrimary = true,
                            icon = {
                                FluentIcon(
                                    resId = FluentIcons.CartRegular,
                                    contentDescription = null,
                                    tint = alias.brandForeground1,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            onClick = { onOpenPoCart(card) },
                            modifier = Modifier.testTag("analyst_action_open_po_cart")
                        )
                    }
                    if (showOpnameBtn) {
                        AnalystActionPill(
                            label = "Detail Opname",
                            isPrimary = false,
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.FormatListBulleted,
                                    contentDescription = null,
                                    tint = alias.brandForeground1,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            onClick = onOpenOpnameDetail,
                            modifier = Modifier.testTag("analyst_action_detail_opname")
                        )
                    }
                    if (showCsvBtn) {
                        AnalystActionPill(
                            label = "Ekspor CSV",
                            isPrimary = false,
                            icon = {
                                FluentIcon(
                                    resId = FluentIcons.Download,
                                    contentDescription = null,
                                    tint = alias.brandForeground1,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            onClick = { onExportCsv(card) },
                            modifier = Modifier.testTag("analyst_action_export_csv")
                        )
                    }
                }
            }

            // 9. Footer Audit Stamp
            Text(
                text = "${message.timestampLabel} • Terverifikasi Room DB • ${if (card.isOfflineFallback) "Mode Lokal" else "SumoPod AI"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AnalystKpiCell(
    metric: AnalystKpiMetric,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val valueColor = when (metric.tone) {
        AnalystTone.BRAND -> alias.brandForeground1
        AnalystTone.POSITIVE -> colors.emeraldText
        AnalystTone.WARNING -> colors.amberText
        AnalystTone.DANGER -> colors.roseText
        AnalystTone.NEUTRAL -> MaterialTheme.colorScheme.onSurface
    }
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = metric.value,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = metric.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AnalystCompactDataTable(
    headers: List<String>,
    rows: List<com.example.data.ai.analyst.AnalystTableRow>
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.inputBackground)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                headers.forEachIndexed { idx, h ->
                    val weight = when {
                        idx == 0 -> 1.35f
                        idx == headers.lastIndex -> 0.85f
                        else -> 1.0f
                    }
                    Text(
                        text = h,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = if (idx == headers.lastIndex) TextAlign.End else TextAlign.Start,
                        modifier = Modifier.weight(weight)
                    )
                }
            }
            rows.forEachIndexed { rowIdx, row ->
                HorizontalDivider(color = colors.dividerColor)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val colCount = maxOf(headers.size, row.cells.size)
                    for (cIdx in 0 until colCount) {
                        val cellText = row.cells.getOrElse(cIdx) { "-" }
                        val weight = when {
                            cIdx == 0 -> 1.35f
                            cIdx == colCount - 1 -> 0.85f
                            else -> 1.0f
                        }
                        if (cIdx == colCount - 1 && row.badgeTone != AnalystTone.NEUTRAL) {
                            val (pillBg, pillFg) = when (row.badgeTone) {
                                AnalystTone.DANGER -> colors.roseBg to colors.roseText
                                AnalystTone.WARNING -> colors.amberBg to colors.amberText
                                AnalystTone.POSITIVE -> colors.emeraldBg to colors.emeraldText
                                AnalystTone.BRAND -> alias.brandBackground2 to alias.brandForeground1
                                AnalystTone.NEUTRAL -> colors.inputBackground to MaterialTheme.colorScheme.onSurface
                            }
                            Box(
                                modifier = Modifier.weight(weight),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Surface(shape = RoundedCornerShape(7.dp), color = pillBg) {
                                    Text(
                                        text = cellText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.SemiBold,
                                        color = pillFg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = cellText,
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = if (cIdx == 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (cIdx == 0) FontWeight.Medium else FontWeight.Normal,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = if (cIdx == colCount - 1) TextAlign.End else TextAlign.Start,
                                modifier = Modifier.weight(weight)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalystActionPill(
    label: String,
    isPrimary: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isPrimary) 1.4.dp else 1.dp,
            color = if (isPrimary) FluentBlue else colors.cardBorder
        ),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            icon()
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = alias.brandForeground1,
                maxLines = 1
            )
        }
    }
}

/**
 * Micro-sheet Filter Konteks & Template Analisis (dibuka dari tombol '+' di composer).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalystContextFilterDrawer(
    currentFilter: AnalystContextFilter,
    warehouses: List<String>,
    onApply: (AnalystContextFilter) -> Unit,
    onRunTemplate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    var periodDays by remember(currentFilter) { mutableIntStateOf(currentFilter.periodDays) }
    var leadTimeDays by remember(currentFilter) { mutableIntStateOf(currentFilter.leadTimeDays) }
    var warehouse by remember(currentFilter) { mutableStateOf(currentFilter.warehouse) }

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
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 22.dp)
                .testTag("analyst_context_filter_drawer"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Konteks Analisis & Template Cepat",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FluentFieldLabel("Periode Analisis")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(7, 30, 90).forEach { days ->
                        val active = periodDays == days
                        Surface(
                            onClick = { periodDays = days },
                            shape = RoundedCornerShape(9.dp),
                            color = if (active) alias.brandBackground1 else colors.inputBackground,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = "$days Hari",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) alias.brandForegroundOnBrand else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FluentFieldLabel("Lead Time Simulasi ROP")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(3, 5, 7, 14).forEach { lt ->
                        val active = leadTimeDays == lt
                        Surface(
                            onClick = { leadTimeDays = lt },
                            shape = RoundedCornerShape(9.dp),
                            color = if (active) alias.brandBackground1 else colors.inputBackground,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = "$lt Hari",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) alias.brandForegroundOnBrand else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            if (warehouses.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FluentFieldLabel("Filter Gudang")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (listOf("") + warehouses).distinct().forEach { wh ->
                            val active = warehouse == wh
                            Surface(
                                onClick = { warehouse = wh },
                                shape = RoundedCornerShape(9.dp),
                                color = if (active) alias.brandBackground1 else colors.inputBackground,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = wh.ifBlank { "Semua Gudang" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) alias.brandForegroundOnBrand else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.dividerColor)

            FluentFieldLabel("Template Analisis Siap Pakai")
            val templates = listOf(
                "Audit kualitas data lengkap (stok negatif, HPP 0, harga < HPP, konversi hilang)",
                "Evaluasi selisih stok opname berjalan dan saran draf PO",
                "Analisis ABC/Pareto, turnover, dan simulasi ROP",
                "Cek anomali lonjakan harga beli & PO belum diterima"
            )
            templates.forEach { tpl ->
                Surface(
                    onClick = {
                        onApply(AnalystContextFilter(periodDays, warehouse, leadTimeDays))
                        onRunTemplate(tpl)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = colors.inputBackground,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = tpl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            FluentPrimaryButton(
                text = "Terapkan Filter",
                leadingIcon = FluentIcons.Checkmark,
                onClick = {
                    onApply(AnalystContextFilter(periodDays, warehouse, leadTimeDays))
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalystSkillInfoSheet(
    manifest: DataAnalystSkillManifest?,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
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
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = alias.brandForeground1,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Asisten AI • Analis Data (Read-Only)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "Satu skill tunggal mandiri (${manifest?.skillId ?: "data_analyst_pro"} v${manifest?.version ?: "1.0.0"}) dengan akses baca aman lintas 11 tabel operasional. Mutasi stok & transaksi langsung diblokir otomatis.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = colors.inputBackground
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "CAKUPAN BACA TERVERIFIKASI",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = alias.brandForeground1
                    )
                    Text(
                        text = (manifest?.entityNames ?: emptyList()).joinToString(" • ").ifBlank {
                            "products • unit_conversions • warehouses_and_racks • suppliers • opname_sessions • opname_items • purchase_orders • po_items • sales_orders • sales_items • sync_metadata"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            FluentSecondaryButton(
                text = "Tutup",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
