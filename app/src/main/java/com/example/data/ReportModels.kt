package com.example.data

enum class ReportGroup(val label: String) {
    SALES_FINANCE("Keuangan & Penjualan"),
    PRODUCT_PERF("Performa Produk"),
    INVENTORY("Inventori & Stok")
}

enum class ReportKind(
    val key: String,
    val label: String,
    val group: ReportGroup,
    val hasDateFilter: Boolean,
    val hasDivisionFilter: Boolean,
    val hasSearchFilter: Boolean = false,
    val hasDeadStockDays: Boolean = false,
    val supportsZeroSalesToggle: Boolean = false,
    val supportsDrillDown: Boolean = false,
    val isPdfOnly: Boolean = false
) {
    SALES_DETAIL(
        key = "sales-detail",
        label = "Rincian Penjualan (Invoice)",
        group = ReportGroup.SALES_FINANCE,
        hasDateFilter = true,
        hasDivisionFilter = true,
        hasSearchFilter = true,
        isPdfOnly = true
    ),
    PROFIT_LOSS(
        key = "profit-loss",
        label = "Laba / Rugi Harian",
        group = ReportGroup.SALES_FINANCE,
        hasDateFilter = true,
        hasDivisionFilter = true
    ),
    POSISI_STOK(
        key = "posisi-stok",
        label = "Posisi Stok",
        group = ReportGroup.INVENTORY,
        hasDateFilter = false,
        hasDivisionFilter = true
    ),
    SALES_BY_HOUR(
        key = "sales-by-hour",
        label = "Penjualan per Jam",
        group = ReportGroup.SALES_FINANCE,
        hasDateFilter = true,
        hasDivisionFilter = false
    ),
    SALES_BY_DIVISION(
        key = "sales-by-division",
        label = "Penjualan per Divisi",
        group = ReportGroup.SALES_FINANCE,
        hasDateFilter = true,
        hasDivisionFilter = false
    ),
    SALES_BY_PAYMENT(
        key = "sales-by-payment",
        label = "Penjualan per Cara Bayar",
        group = ReportGroup.SALES_FINANCE,
        hasDateFilter = true,
        hasDivisionFilter = false
    ),
    SALES_BY_CARD(
        key = "sales-by-card",
        label = "Penjualan per Kartu",
        group = ReportGroup.SALES_FINANCE,
        hasDateFilter = true,
        hasDivisionFilter = false
    ),
    SALES_BY_PRODUCT(
        key = "sales-by-product",
        label = "Penjualan per Produk",
        group = ReportGroup.SALES_FINANCE,
        hasDateFilter = true,
        hasDivisionFilter = true,
        hasSearchFilter = true,
        supportsZeroSalesToggle = true,
        supportsDrillDown = true
    ),
    TOP_ITEMS(
        key = "top-items",
        label = "Barang Terlaris (Qty)",
        group = ReportGroup.PRODUCT_PERF,
        hasDateFilter = true,
        hasDivisionFilter = true
    ),
    TOP_REVENUE(
        key = "top-revenue",
        label = "Barang Omzet Tertinggi",
        group = ReportGroup.PRODUCT_PERF,
        hasDateFilter = true,
        hasDivisionFilter = true
    ),
    LOW_STOCK(
        key = "low-stock",
        label = "Stok Minimum",
        group = ReportGroup.INVENTORY,
        hasDateFilter = false,
        hasDivisionFilter = true
    ),
    OVER_STOCK(
        key = "over-stock",
        label = "Over Stok",
        group = ReportGroup.INVENTORY,
        hasDateFilter = false,
        hasDivisionFilter = true
    ),
    ZERO_STOCK(
        key = "zero-stock",
        label = "Stok Kosong",
        group = ReportGroup.INVENTORY,
        hasDateFilter = false,
        hasDivisionFilter = true
    ),
    DEAD_STOCK(
        key = "dead-stock",
        label = "Dead Stock",
        group = ReportGroup.INVENTORY,
        hasDateFilter = false,
        hasDivisionFilter = true,
        hasDeadStockDays = true
    ),
    STOCK_VALUATION(
        key = "stock-valuation",
        label = "Nilai Persediaan",
        group = ReportGroup.INVENTORY,
        hasDateFilter = false,
        hasDivisionFilter = true
    );

    companion object {
        val analysisReports: List<ReportKind> = entries.filter { !it.isPdfOnly }
        val pdfReports: List<ReportKind> = entries.toList()
        fun fromLabel(label: String): ReportKind = entries.firstOrNull { it.label == label } ?: PROFIT_LOSS
    }
}

enum class ReportPeriod(val key: String, val label: String) {
    TODAY("today", "Hari Ini"),
    DAYS_7("7d", "7 Hari"),
    DAYS_30("30d", "30 Hari"),
    MONTH("month", "Bulan Ini"),
    YEAR("year", "Tahun Ini"),
    CUSTOM("custom", "Kustom");

    companion object {
        fun fromLabel(label: String): ReportPeriod = entries.firstOrNull { it.label == label } ?: DAYS_30
    }
}

enum class MetricTone {
    NEUTRAL,
    POSITIVE,
    WARNING,
    DANGER,
    ACCENT
}

data class ReportSortOption(
    val key: String,
    val label: String
)

data class ReportFilterState(
    val reportKind: ReportKind = ReportKind.PROFIT_LOSS,
    val period: ReportPeriod = ReportPeriod.DAYS_30,
    val fromDateIso: String = "",
    val toDateIso: String = "",
    val division: String = "Semua",
    val group: String = "Semua",
    val deadStockDays: Int = 30,
    val searchQuery: String = "",
    val includeZeroSales: Boolean = false,
    val sortKey: String = "primary",
    val sortDesc: Boolean = true
) {
    val activeFilterCount: Int
        get() {
            var count = 0
            if (reportKind.hasDateFilter && period != ReportPeriod.DAYS_30) count++
            if (reportKind.hasDivisionFilter && division != "Semua") count++
            if (reportKind.hasDivisionFilter && group != "Semua") count++
            if (reportKind.hasDeadStockDays && deadStockDays != 30) count++
            if (reportKind.supportsZeroSalesToggle && includeZeroSales) count++
            return count
        }

    val hasResettableFilters: Boolean
        get() = activeFilterCount > 0 || searchQuery.isNotBlank()
}

data class ReportKpi(
    val title: String,
    val value: String,
    val subtitle: String,
    val progress: Float? = null,
    val tone: MetricTone = MetricTone.NEUTRAL
)

data class ReportChartPoint(
    val label: String,
    val barValue: Double,
    val lineValue: Double
)

data class ReportChartSpec(
    val title: String,
    val subtitle: String,
    val primaryLabel: String,
    val secondaryLabel: String,
    val showLine: Boolean,
    val isCurrency: Boolean,
    val points: List<ReportChartPoint>
)

data class ReportBreakdownItem(
    val name: String,
    val subtitle: String,
    val amountText: String,
    val percentText: String,
    val progress: Float
)

data class ReportPieSlice(
    val key: String,
    val label: String,
    val value: Double,
    val amountText: String,
    val percentText: String
)

data class ReportRowMetric(
    val label: String,
    val value: String,
    val tone: MetricTone = MetricTone.NEUTRAL
)

data class ReportDataRow(
    val id: String,
    val codeBadge: String,
    val title: String,
    val subtitle: String,
    val statusText: String = "",
    val statusTone: MetricTone = MetricTone.NEUTRAL,
    val metrics: List<ReportRowMetric>,
    val csvColumns: List<String>,
    val rawItemId: String? = null,
    val sortPrimary: Double = 0.0,
    val sortSecondary: Double = 0.0,
    val sortLabel: String = ""
)

data class ProductSaleTx(
    val notrans: String,
    val dateTimeText: String,
    val customerCashier: String,
    val method: String,
    val qtyPriceText: String,
    val discountText: String,
    val subtotalText: String,
    val typeLabel: String,
    val isReturn: Boolean = false
)

data class ProductAuditDetail(
    val itemId: String,
    val code: String,
    val name: String,
    val metaLine: String,
    val buyPriceText: String,
    val sellPriceText: String,
    val qtySoldText: String,
    val qtyReturnText: String,
    val discountText: String,
    val hppText: String,
    val netRevenueText: String,
    val grossProfitText: String,
    val marginText: String,
    val transactions: List<ProductSaleTx>,
    val footerText: String
)

data class ReportSnapshot(
    val kind: ReportKind,
    val subtitle: String,
    val periodLabel: String,
    val kpis: List<ReportKpi>,
    val chart: ReportChartSpec?,
    val breakdownTitle: String,
    val breakdowns: List<ReportBreakdownItem>,
    val pieTitle: String,
    val pieSlices: List<ReportPieSlice>,
    val footnote: String,
    val tableTitle: String,
    val sortOptions: List<ReportSortOption>,
    val activeSortKey: String,
    val sortDesc: Boolean,
    val csvHeaders: List<String>,
    val rows: List<ReportDataRow>,
    val footerText: String
)
