package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MasterItemEntity
import com.example.data.MetricTone
import com.example.data.ProductAuditDetail
import com.example.data.ReportDataRow
import com.example.data.ReportEngine
import com.example.data.ReportExporter
import com.example.data.ReportFilterState
import com.example.data.ReportKind
import com.example.data.ReportKpi
import com.example.data.ReportSnapshot
import com.example.data.SaleEntity
import com.example.ui.components.DynamicCategoryPieChart
import com.example.ui.components.DynamicComboBarLineChart
import com.example.ui.components.FluentAdvancedFilterButton
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentEmptyState
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPillButton
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSearchField
import com.example.ui.components.FluentSecondaryButton
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.ProductAuditBottomSheet
import com.example.ui.components.ReportDivisionBreakdownCard
import com.example.ui.components.ReportFilterBottomSheet
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentTheme

@Composable
fun ReportsAnalyticsScreen(
    filter: ReportFilterState,
    items: List<MasterItemEntity>,
    sales: List<SaleEntity>,
    onUpdateFilter: (ReportFilterState) -> Unit,
    onResetFilter: () -> Unit,
    onOpenPdfCenter: () -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit,
    onFetchServerReport: (suspend (ReportFilterState) -> ReportSnapshot?)? = null,
    onFetchServerProductAudit: (suspend (MasterItemEntity, ReportFilterState) -> ProductAuditDetail?)? = null,
    onOpenAiAssistant: (String?) -> Unit = {},
    onOpenGranularReports: (() -> Unit)? = null
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val alias = FluentTheme.alias
    val colors = FluentTheme.colors

    var activeMiniTab by remember { mutableIntStateOf(0) } // 0 = Ringkasan & Grafik, 1 = Rincian Data
    var showFilterSheet by remember { mutableStateOf(false) }
    var selectedAuditItemId by remember { mutableStateOf<String?>(null) }

    val safeFilter = remember(filter) {
        if (filter.reportKind.isPdfOnly) filter.copy(reportKind = ReportKind.PROFIT_LOSS) else filter
    }
    val localSnapshot = remember(safeFilter, items, sales) {
        ReportEngine.compute(safeFilter, items, sales)
    }
    var serverSnapshot by remember { mutableStateOf<ReportSnapshot?>(null) }
    LaunchedEffect(safeFilter, onFetchServerReport) {
        serverSnapshot = null
        if (onFetchServerReport != null) {
            serverSnapshot = onFetchServerReport(safeFilter)
        }
    }
    val snapshot = serverSnapshot ?: localSnapshot

    val divisionOptions = remember(items) {
        listOf("Semua") + items.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val groupOptions = remember(items, safeFilter.division) {
        val scoped = if (safeFilter.division == "Semua") items else items.filter { it.category == safeFilter.division }
        listOf("Semua") + scoped.map { it.groupName }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val hasVisualSection = snapshot.chart != null || snapshot.breakdowns.isNotEmpty() || snapshot.pieSlices.isNotEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Bar Pilih Laporan (48.dp) + Tombol Filter (48.dp)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentDropdownChip(
                    selectedLabel = safeFilter.reportKind.label,
                    options = ReportKind.analysisReports.map { it.label },
                    onSelect = { label ->
                        val nextKind = ReportKind.fromLabel(label)
                        onUpdateFilter(
                            safeFilter.copy(
                                reportKind = nextKind,
                                sortKey = "",
                                sortDesc = true,
                                searchQuery = if (nextKind.hasSearchFilter) safeFilter.searchQuery else "",
                                includeZeroSales = if (nextKind.supportsZeroSalesToggle) safeFilter.includeZeroSales else false
                            )
                        )
                    },
                    isHighlighted = true,
                    modifier = Modifier.weight(1f).testTag("report_kind_dropdown")
                )
                FluentAdvancedFilterButton(
                    activeCount = safeFilter.activeFilterCount,
                    onClick = { showFilterSheet = true },
                    modifier = Modifier.testTag("report_open_filter_button")
                )
            }
            if (onOpenGranularReports != null) {
                Spacer(modifier = Modifier.height(8.dp))
                FluentSecondaryButton(
                    text = "Laporan Operasional (Komisi, Poin, Histori, Service)",
                    leadingIcon = FluentIcons.DocumentTable,
                    onClick = onOpenGranularReports,
                    modifier = Modifier.fillMaxWidth().testTag("report_open_granular_button")
                )
            }
        }

        // Subjudul periode + pencarian produk (jika Penjualan per Produk)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${snapshot.subtitle} · ${snapshot.rows.size} baris",
                    style = MaterialTheme.typography.labelMedium,
                    color = alias.neutralForeground2
                )
                if (safeFilter.reportKind.hasSearchFilter) {
                    FluentSearchField(
                        value = safeFilter.searchQuery,
                        onValueChange = { onUpdateFilter(safeFilter.copy(searchQuery = it)) },
                        placeholder = "Cari nama produk / SKU / barcode...",
                        modifier = Modifier.testTag("report_product_search")
                    )
                }
                Surface(
                    onClick = {
                        onOpenAiAssistant(
                            "Analisis ${safeFilter.reportKind.label} (${snapshot.subtitle}), tampilkan anomali utama, margin, dan rekomendasi tindak lanjut."
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = alias.brandBackground2.copy(alpha = if (alias.isDark) 0.25f else 0.55f),
                    border = BorderStroke(1.dp, alias.brandForeground1.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("reports_asisten_ai_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FluentIcon(
                            resId = FluentIcons.Sparkle,
                            contentDescription = "Asisten AI",
                            tint = alias.brandForeground1,
                            modifier = Modifier.size(16.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tanya Asisten AI tentang laporan ini",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = alias.brandForeground1,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Analis Data • Audit anomali, margin & saran draf PO",
                                style = MaterialTheme.typography.labelSmall,
                                color = alias.neutralForeground2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FluentIcon(
                            resId = FluentIcons.ChevronRight,
                            tint = alias.brandForeground1,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        // 2. Grid 2x2 KPI Dinamis Ringkas
        item {
            val kpis = snapshot.kpis
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    kpis.getOrNull(0)?.let { ReportKpiCompactCard(it, Modifier.weight(1f)) }
                    kpis.getOrNull(1)?.let { ReportKpiCompactCard(it, Modifier.weight(1f)) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    kpis.getOrNull(2)?.let { ReportKpiCompactCard(it, Modifier.weight(1f)) }
                    kpis.getOrNull(3)?.let { ReportKpiCompactCard(it, Modifier.weight(1f)) }
                }
            }
        }

        // 3. Tab Mini: Ringkasan & Grafik vs Rincian Data
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FluentPillButton(
                    text = "Ringkasan & Grafik",
                    leadingIcon = FluentIcons.DataTrending,
                    selected = activeMiniTab == 0,
                    onClick = { activeMiniTab = 0 },
                    modifier = Modifier.weight(1f).testTag("report_tab_summary")
                )
                FluentPillButton(
                    text = "Rincian Data (${snapshot.rows.size})",
                    leadingIcon = FluentIcons.DocumentTable,
                    selected = activeMiniTab == 1,
                    onClick = { activeMiniTab = 1 },
                    modifier = Modifier.weight(1f).testTag("report_tab_details")
                )
            }
        }

        if (activeMiniTab == 0) {
            if (snapshot.chart != null) {
                item {
                    DynamicComboBarLineChart(spec = snapshot.chart)
                }
            }
            if (snapshot.breakdowns.isNotEmpty()) {
                item {
                    ReportDivisionBreakdownCard(
                        title = snapshot.breakdownTitle,
                        breakdowns = snapshot.breakdowns
                    )
                }
            }
            if (snapshot.pieSlices.isNotEmpty()) {
                item {
                    DynamicCategoryPieChart(
                        title = snapshot.pieTitle,
                        slices = snapshot.pieSlices,
                        selectedKey = safeFilter.group,
                        onSliceClick = if (safeFilter.reportKind.hasDivisionFilter) {
                            { key ->
                                val nextGroup = if (safeFilter.group == key) "Semua" else key
                                onUpdateFilter(safeFilter.copy(group = nextGroup))
                            }
                        } else null
                    )
                }
            }
            if (!hasVisualSection) {
                item {
                    FluentInfoBar(
                        title = snapshot.kind.label,
                        message = "Laporan ini berfokus pada daftar rincian terstruktur. Ketuk tab Rincian Data untuk meninjau seluruh baris.",
                        severity = InfoBarSeverity.INFO
                    )
                }
            }
            if (snapshot.footnote.isNotBlank()) {
                item {
                    Text(
                        text = snapshot.footnote,
                        style = MaterialTheme.typography.labelSmall,
                        color = alias.neutralForeground2,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
            }
            // Tombol Aksi Ekspor CSV & Pusat Cetak PDF
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FluentSecondaryButton(
                        text = "Bagikan CSV",
                        leadingIcon = FluentIcons.DocumentTable,
                        onClick = {
                            val csvFile = ReportExporter.exportCsv(context, snapshot)
                            ReportExporter.shareFile(context, csvFile, "text/csv", "Bagikan Laporan CSV")
                            onNotify("CSV ${csvFile.name} siap dibagikan.")
                        },
                        modifier = Modifier.weight(1f).testTag("report_export_csv_button")
                    )
                    FluentPrimaryButton(
                        text = "Cetak PDF",
                        leadingIcon = FluentIcons.DocumentPdf,
                        onClick = onOpenPdfCenter,
                        modifier = Modifier.weight(1f).testTag("report_open_pdf_button")
                    )
                }
            }
        } else {
            // TAB 2: RINCIAN DATA (Kartu terstruktur 2 baris tanpa scroll horizontal)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        snapshot.sortOptions.forEach { opt ->
                            val isActive = snapshot.activeSortKey == opt.key
                            val arrow = if (isActive) (if (snapshot.sortDesc) " ↓" else " ↑") else ""
                            FluentPillButton(
                                text = "${opt.label}$arrow",
                                selected = isActive,
                                onClick = {
                                    val nextDesc = if (isActive) !snapshot.sortDesc else true
                                    onUpdateFilter(safeFilter.copy(sortKey = opt.key, sortDesc = nextDesc))
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    FluentPillButton(
                        text = "CSV",
                        leadingIcon = FluentIcons.Share,
                        selected = false,
                        onClick = {
                            val csvFile = ReportExporter.exportCsv(context, snapshot)
                            ReportExporter.shareFile(context, csvFile, "text/csv", "Bagikan Laporan CSV")
                            onNotify("CSV ${csvFile.name} siap dibagikan.")
                        }
                    )
                }
            }

            if (safeFilter.reportKind.supportsDrillDown) {
                item {
                    Text(
                        text = "Ketuk kartu produk untuk membuka audit lengkap & riwayat struk.",
                        style = MaterialTheme.typography.labelSmall,
                        color = alias.brandForeground1
                    )
                }
            }

            if (snapshot.rows.isEmpty()) {
                item {
                    FluentEmptyState("Tidak ada data laporan untuk filter yang dipilih.")
                }
            } else {
                items(snapshot.rows, key = { it.id }) { row ->
                    val canDrill = safeFilter.reportKind.supportsDrillDown && row.rawItemId != null
                    ReportStructuredRowCard(
                        row = row,
                        showDrillArrow = canDrill,
                        onClick = if (canDrill) {
                            { selectedAuditItemId = row.rawItemId }
                        } else null
                    )
                }
                item {
                    Text(
                        text = snapshot.footerText,
                        style = MaterialTheme.typography.labelSmall,
                        color = alias.neutralForeground2,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }

            item {
                FluentPrimaryButton(
                    text = "Buka Pratinjau & Cetak PDF A4",
                    leadingIcon = FluentIcons.DocumentPdf,
                    onClick = onOpenPdfCenter,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showFilterSheet) {
        ReportFilterBottomSheet(
            filter = safeFilter,
            divisionOptions = divisionOptions,
            groupOptions = groupOptions,
            matchedCount = snapshot.rows.size,
            onUpdateFilter = onUpdateFilter,
            onReset = {
                onResetFilter()
            },
            onDismiss = { showFilterSheet = false }
        )
    }

    val auditItemId = selectedAuditItemId
    if (auditItemId != null) {
        val localAudit = remember(auditItemId, safeFilter, items, sales) {
            ReportEngine.computeProductAudit(auditItemId, safeFilter, items, sales)
        }
        var remoteAudit by remember(auditItemId, safeFilter) { mutableStateOf<ProductAuditDetail?>(null) }
        LaunchedEffect(auditItemId, safeFilter, onFetchServerProductAudit) {
            val targetItem = items.firstOrNull { it.id == auditItemId }
            if (targetItem != null && onFetchServerProductAudit != null) {
                remoteAudit = onFetchServerProductAudit(targetItem, safeFilter)
            }
        }
        val auditDetail = remoteAudit ?: localAudit
        if (auditDetail != null) {
            ProductAuditBottomSheet(
                audit = auditDetail,
                onDismiss = { selectedAuditItemId = null }
            )
        }
    }
}

@Composable
private fun ReportKpiCompactCard(
    kpi: ReportKpi,
    modifier: Modifier = Modifier
) {
    val alias = FluentTheme.alias
    val valueColor = toneColor(kpi.tone)

    FluentCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 10.dp)
    ) {
        Text(
            text = kpi.title,
            style = MaterialTheme.typography.labelSmall,
            color = alias.neutralForeground2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = kpi.value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (kpi.progress != null) {
            Spacer(modifier = Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(alias.neutralStroke2)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(kpi.progress.coerceIn(0.03f, 1f))
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(valueColor)
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = kpi.subtitle,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.5.sp,
            color = alias.neutralForeground2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ReportStructuredRowCard(
    row: ReportDataRow,
    showDrillArrow: Boolean,
    onClick: (() -> Unit)?
) {
    val alias = FluentTheme.alias
    val colors = FluentTheme.colors

    FluentCard(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
        // Baris 1: Kode + Judul + Status Badge
        Row(
            modifier = Modifier.fillMaxWidth(),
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
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = alias.neutralBackground3
                    ) {
                        Text(
                            text = row.codeBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = alias.brandForeground1,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = row.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = alias.neutralForeground1,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (row.subtitle.isNotBlank()) {
                    Text(
                        text = row.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = alias.neutralForeground2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (row.statusText.isNotBlank()) {
                    val (fg, bg) = when (row.statusTone) {
                        MetricTone.POSITIVE -> colors.emeraldText to colors.emeraldBg
                        MetricTone.WARNING -> colors.amberText to colors.amberBg
                        MetricTone.DANGER -> colors.roseText to colors.roseBg
                        MetricTone.ACCENT -> colors.accentBlue to colors.navPillActiveBg.copy(alpha = 0.7f)
                        MetricTone.NEUTRAL -> alias.neutralForeground2 to alias.neutralBackground3
                    }
                    StatusBadge(text = row.statusText, textColor = fg, backgroundColor = bg)
                }
                if (showDrillArrow) {
                    FluentIcon(
                        resId = FluentIcons.ChevronRight,
                        tint = alias.neutralForeground2,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Baris 2: Grid 2–3 Metrik sejajar rapi tanpa scroll horizontal
        if (row.metrics.isNotEmpty()) {
            HorizontalDivider(
                color = alias.neutralStroke2,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.metrics.forEach { metric ->
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = metric.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = alias.neutralForeground2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = metric.value,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = toneColor(metric.tone),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun toneColor(tone: MetricTone): Color {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    return when (tone) {
        MetricTone.POSITIVE -> colors.emeraldText
        MetricTone.WARNING -> colors.amberText
        MetricTone.DANGER -> colors.roseText
        MetricTone.ACCENT -> alias.brandForeground1
        MetricTone.NEUTRAL -> alias.neutralForeground1
    }
}
