package com.example.data

import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private data class ParsedSaleLine(
    val sale: SaleEntity,
    val item: MasterItemEntity?,
    val itemName: String,
    val qty: Int,
    val unitPrice: Long,
    val unitCost: Long,
    val lineRevenue: Long,
    val lineCost: Long,
    val lineDiscount: Long
)

object ReportEngine {
    private val idLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()

    fun resolveDateRange(filter: ReportFilterState): Pair<String, String> {
        val today = FilterDateUtils.REFERENCE_TODAY_ISO
        return when (filter.period) {
            ReportPeriod.TODAY -> today to today
            ReportPeriod.DAYS_7 -> shiftDays(today, -6) to today
            ReportPeriod.DAYS_30 -> shiftDays(today, -29) to today
            ReportPeriod.MONTH -> "${today.take(7)}-01" to today
            ReportPeriod.YEAR -> "${today.take(4)}-01-01" to today
            ReportPeriod.CUSTOM -> {
                val f = if (FilterDateUtils.isValidIsoDate(filter.fromDateIso)) filter.fromDateIso.trim() else shiftDays(today, -29)
                val t = if (FilterDateUtils.isValidIsoDate(filter.toDateIso)) filter.toDateIso.trim() else today
                if (f <= t) f to t else t to f
            }
        }
    }

    fun compute(
        filter: ReportFilterState,
        items: List<MasterItemEntity>,
        sales: List<SaleEntity>
    ): ReportSnapshot {
        val (fromIso, toIso) = resolveDateRange(filter)
        val periodLabel = if (filter.reportKind.hasDateFilter) {
            "${FilterDateUtils.formatShortDate(fromIso)} – ${FilterDateUtils.formatShortDate(toIso)}"
        } else {
            "Per ${FilterDateUtils.formatShortDate(FilterDateUtils.REFERENCE_TODAY_ISO)}"
        }

        val itemByName = items.associateBy { it.name.trim().lowercase() }
        val scopedItems = items.filter { item ->
            val matchDiv = !filter.reportKind.hasDivisionFilter || filter.division == "Semua" || item.category == filter.division
            val matchGrp = !filter.reportKind.hasDivisionFilter || filter.group == "Semua" || item.groupName == filter.group
            matchDiv && matchGrp
        }

        val datedSales = if (filter.reportKind.hasDateFilter) {
            sales.filter { s -> s.dateIso >= fromIso && s.dateIso <= toIso }
        } else {
            sales
        }
        val activeSales = datedSales.filter { it.status != "Batal" }
        val allLines = activeSales.flatMap { parseSaleLines(it, itemByName) }
        val scopedLines = allLines.filter { line ->
            val div = line.item?.category ?: "Umum"
            val grp = line.item?.groupName ?: "Umum"
            val matchDiv = !filter.reportKind.hasDivisionFilter || filter.division == "Semua" || div == filter.division
            val matchGrp = !filter.reportKind.hasDivisionFilter || filter.group == "Semua" || grp == filter.group
            matchDiv && matchGrp
        }

        return when (filter.reportKind) {
            ReportKind.PROFIT_LOSS -> buildProfitLoss(filter, periodLabel, datedSales, scopedLines, allLines)
            ReportKind.POSISI_STOK -> buildPosisiStok(filter, periodLabel, scopedItems, items)
            ReportKind.SALES_BY_HOUR -> buildSalesByHour(filter, periodLabel, activeSales)
            ReportKind.SALES_BY_DIVISION -> buildSalesByDivision(filter, periodLabel, allLines)
            ReportKind.SALES_BY_PAYMENT -> buildSalesByPayment(filter, periodLabel, activeSales)
            ReportKind.SALES_BY_CARD -> buildSalesByCard(filter, periodLabel, activeSales)
            ReportKind.SALES_BY_PRODUCT -> buildSalesByProduct(filter, periodLabel, scopedItems, scopedLines, allLines)
            ReportKind.TOP_ITEMS -> buildTopProducts(filter, periodLabel, scopedLines, byQty = true)
            ReportKind.TOP_REVENUE -> buildTopProducts(filter, periodLabel, scopedLines, byQty = false)
            ReportKind.LOW_STOCK -> buildLowStock(filter, periodLabel, scopedItems)
            ReportKind.OVER_STOCK -> buildOverStock(filter, periodLabel, scopedItems)
            ReportKind.ZERO_STOCK -> buildZeroStock(filter, periodLabel, scopedItems, sales, itemByName)
            ReportKind.DEAD_STOCK -> buildDeadStock(filter, periodLabel, scopedItems, sales, itemByName)
            ReportKind.STOCK_VALUATION -> buildStockValuation(filter, periodLabel, scopedItems, items)
            ReportKind.SALES_DETAIL -> buildSalesDetail(filter, periodLabel, datedSales, itemByName)
        }
    }

    fun computeProductAudit(
        itemId: String,
        filter: ReportFilterState,
        items: List<MasterItemEntity>,
        sales: List<SaleEntity>
    ): ProductAuditDetail? {
        val item = items.firstOrNull { it.id == itemId } ?: return null
        val (fromIso, toIso) = resolveDateRange(filter)
        val itemByName = items.associateBy { it.name.trim().lowercase() }
        val datedSales = sales.filter { it.dateIso >= fromIso && it.dateIso <= toIso }
            .sortedByDescending { it.dateIso }

        var qtySold = 0
        var qtyReturn = 0
        var totalDiscount = 0L
        var totalRevenue = 0L
        var totalHpp = 0L
        val txs = mutableListOf<ProductSaleTx>()

        datedSales.forEach { sale ->
            val lines = parseSaleLines(sale, itemByName).filter {
                it.item?.id == item.id || it.itemName.equals(item.name, ignoreCase = true)
            }
            lines.forEach { line ->
                val isRet = sale.status == "Batal" || sale.status == "Retur"
                if (isRet) {
                    qtyReturn += line.qty
                } else {
                    qtySold += line.qty
                    totalDiscount += line.lineDiscount
                    totalRevenue += line.lineRevenue
                    totalHpp += line.lineCost
                }
                txs += ProductSaleTx(
                    notrans = sale.id,
                    dateTimeText = "${FilterDateUtils.formatShortDate(sale.dateIso)} · ${extractHourLabel(sale)}",
                    customerCashier = "${sale.customer} · Kasir Utama",
                    method = sale.method,
                    qtyPriceText = "${line.qty} ${item.unit} × ${rp(line.unitPrice)}",
                    discountText = if (line.lineDiscount > 0L) "Diskon -${rp(line.lineDiscount)}" else "",
                    subtotalText = rp(line.lineRevenue),
                    typeLabel = if (isRet) sale.status else "Jual",
                    isReturn = isRet
                )
            }
        }

        val grossProfit = totalRevenue - totalHpp
        val marginPct = if (totalRevenue > 0L) grossProfit * 100.0 / totalRevenue else 0.0
        return ProductAuditDetail(
            itemId = item.id,
            code = item.sku.ifBlank { item.id },
            name = item.name,
            metaLine = "${item.category} · ${item.groupName} · Stok ${item.stock} ${item.unit}",
            buyPriceText = rp(item.cost),
            sellPriceText = rp(item.price),
            qtySoldText = "$qtySold ${item.unit}",
            qtyReturnText = "$qtyReturn ${item.unit}",
            discountText = rp(totalDiscount),
            hppText = rp(totalHpp),
            netRevenueText = rp(totalRevenue),
            grossProfitText = rp(grossProfit),
            marginText = "(${pct(marginPct)})",
            transactions = txs,
            footerText = "${txs.size} struk ditemukan pada periode ${FilterDateUtils.formatShortDate(fromIso)} – ${FilterDateUtils.formatShortDate(toIso)}"
        )
    }

    private fun buildProfitLoss(
        filter: ReportFilterState,
        periodLabel: String,
        datedSales: List<SaleEntity>,
        scopedLines: List<ParsedSaleLine>,
        allLines: List<ParsedSaleLine>
    ): ReportSnapshot {
        val byDate = scopedLines.groupBy { it.sale.dateIso }
        val cancelByDate = datedSales.filter { it.status == "Batal" }.groupBy { it.dateIso }
        val dates = (byDate.keys + cancelByDate.keys).distinct().sorted()

        val totalOmzet = scopedLines.sumOf { it.lineRevenue }
        val totalHpp = scopedLines.sumOf { it.lineCost }
        val totalLaba = totalOmzet - totalHpp
        val margin = if (totalOmzet > 0L) totalLaba * 100.0 / totalOmzet else 0.0
        val txCount = scopedLines.map { it.sale.id }.distinct().size
        val avgTicket = if (txCount > 0) totalOmzet / txCount else 0L

        val chartPoints = dates.map { d ->
            val lines = byDate[d].orEmpty()
            val omz = lines.sumOf { it.lineRevenue }
            val laba = omz - lines.sumOf { it.lineCost }
            ReportChartPoint(d.takeLast(5).replace("-", "/"), omz.toDouble(), laba.toDouble())
        }

        val rows = dates.map { d ->
            val lines = byDate[d].orEmpty()
            val omz = lines.sumOf { it.lineRevenue }
            val hpp = lines.sumOf { it.lineCost }
            val laba = omz - hpp
            val mg = if (omz > 0L) laba * 100.0 / omz else 0.0
            val trx = lines.map { it.sale.id }.distinct().size
            val ret = cancelByDate[d].orEmpty().size
            val trxText = "$trx trx" + if (ret > 0) " · $ret batal" else ""
            ReportDataRow(
                id = d,
                codeBadge = FilterDateUtils.formatShortDate(d),
                title = trxText,
                subtitle = "Margin ${pct(mg)}",
                metrics = listOf(
                    ReportRowMetric("Omzet Bersih", rp(omz), MetricTone.ACCENT),
                    ReportRowMetric("HPP Bersih", rp(hpp)),
                    ReportRowMetric("Laba Kotor", rp(laba), if (laba >= 0) MetricTone.POSITIVE else MetricTone.DANGER)
                ),
                csvColumns = listOf(FilterDateUtils.formatShortDate(d), trxText, pct(mg), omz.toString(), hpp.toString(), laba.toString()),
                sortPrimary = omz.toDouble(),
                sortSecondary = laba.toDouble(),
                sortLabel = d
            )
        }

        val sorted = applySort(rows, filter.sortKey.ifBlank { "label" }, filter.sortDesc)
        val (breakdowns, pieSlices) = buildDivisionAndGroupComposition(allLines, filter.division)

        return ReportSnapshot(
            kind = ReportKind.PROFIT_LOSS,
            subtitle = "Laba / Rugi Harian · $periodLabel",
            periodLabel = periodLabel,
            kpis = listOf(
                ReportKpi("Omzet Bersih", rpCompact(totalOmzet), "$txCount transaksi aktif", tone = MetricTone.ACCENT),
                ReportKpi("Laba Kotor", rpCompact(totalLaba), "HPP ${rpCompact(totalHpp)}", tone = MetricTone.POSITIVE),
                ReportKpi("Margin Kotor", pct(margin), "Target sehat ≥ 20%", progress = (margin / 100.0).toFloat().coerceIn(0f, 1f), tone = MetricTone.ACCENT),
                ReportKpi("Rata-rata Struk", rpCompact(avgTicket), "${dates.size} hari transaksi")
            ),
            chart = if (chartPoints.isNotEmpty()) {
                ReportChartSpec(
                    title = "Tren Omzet & Laba Harian",
                    subtitle = "Perbandingan harian pada periode terpilih",
                    primaryLabel = "Omzet",
                    secondaryLabel = "Laba",
                    showLine = true,
                    isCurrency = true,
                    points = chartPoints
                )
            } else null,
            breakdownTitle = "Kontribusi per Divisi",
            breakdowns = breakdowns,
            pieTitle = "Komposisi Kelompok Kategori",
            pieSlices = pieSlices,
            footnote = "Ketuk irisan diagram kelompok untuk langsung menyaring laporan.",
            tableTitle = "Laba / Rugi Harian",
            sortOptions = listOf(
                ReportSortOption("label", "Tanggal"),
                ReportSortOption("primary", "Omzet"),
                ReportSortOption("secondary", "Laba")
            ),
            activeSortKey = filter.sortKey.ifBlank { "label" },
            sortDesc = filter.sortDesc,
            csvHeaders = listOf("Tanggal", "Transaksi", "Margin", "Omzet Bersih", "HPP Bersih", "Laba Kotor"),
            rows = sorted,
            footerText = "${sorted.size} hari · Total Omzet ${rp(totalOmzet)} · Laba ${rp(totalLaba)}"
        )
    }

    private fun buildPosisiStok(
        filter: ReportFilterState,
        periodLabel: String,
        scopedItems: List<MasterItemEntity>,
        allItems: List<MasterItemEntity>
    ): ReportSnapshot {
        val totalSku = scopedItems.size
        val totalUnits = scopedItems.filter { it.itemType != "Jasa" }.sumOf { it.stock }
        val safeCount = scopedItems.count { StockPolicy.isAvailable(it) }
        val alertCount = scopedItems.count { StockPolicy.isNeedsReorder(it) }
        val safeRatio = if (totalSku > 0) safeCount.toFloat() / totalSku else 0f
        val totalModal = scopedItems.filter { !StockPolicy.isService(it) }.sumOf { it.stock.coerceAtLeast(0).toLong() * it.cost }

        val rows = scopedItems.map { item ->
            val (status, tone) = when (StockPolicy.classify(item)) {
                StockStatus.SERVICE -> "Jasa" to MetricTone.ACCENT
                StockStatus.OUT_OF_STOCK -> (if (item.stock < 0) "Minus" else "Habis") to MetricTone.DANGER
                StockStatus.LOW_STOCK -> "Menipis" to MetricTone.WARNING
                StockStatus.OVER_STOCK -> "Over Stok" to MetricTone.WARNING
                StockStatus.AVAILABLE -> "Aman" to MetricTone.POSITIVE
            }
            ReportDataRow(
                id = item.id,
                codeBadge = item.id,
                title = item.name,
                subtitle = "${item.category} · ${item.groupName} · Rak ${item.rack}",
                statusText = status,
                statusTone = tone,
                metrics = listOf(
                    ReportRowMetric("Stok Akhir", "${item.stock} ${item.unit}", tone),
                    ReportRowMetric("Hrg Beli", rp(item.cost)),
                    ReportRowMetric("Hrg Jual", rp(item.price), MetricTone.ACCENT)
                ),
                csvColumns = listOf(item.id, item.name, item.cost.toString(), "${item.stock} ${item.unit}", item.price.toString(), status),
                rawItemId = item.id,
                sortPrimary = item.stock.toDouble(),
                sortSecondary = (item.stock.toLong() * item.cost).toDouble(),
                sortLabel = item.name
            )
        }

        val sorted = applySort(rows, filter.sortKey.ifBlank { "primary" }, filter.sortDesc)
        val (breakdowns, pieSlices) = buildStockComposition(allItems, filter.division)

        return ReportSnapshot(
            kind = ReportKind.POSISI_STOK,
            subtitle = "Posisi Stok · $periodLabel",
            periodLabel = periodLabel,
            kpis = listOf(
                ReportKpi("Total SKU", "$totalSku", "Dalam cakupan filter"),
                ReportKpi("Total Unit", "$totalUnits", "Barang fisik aktif", tone = MetricTone.ACCENT),
                ReportKpi("Stok Aman", "${(safeRatio * 100).roundToInt()}%", "$safeCount dari $totalSku SKU", progress = safeRatio, tone = MetricTone.POSITIVE),
                ReportKpi("Perlu Perhatian", "$alertCount SKU", "Modal ${rpCompact(totalModal)}", tone = if (alertCount > 0) MetricTone.WARNING else MetricTone.POSITIVE)
            ),
            chart = null,
            breakdownTitle = "Nilai Stok per Divisi",
            breakdowns = breakdowns,
            pieTitle = "Komposisi Stok per Kelompok",
            pieSlices = pieSlices,
            footnote = "Ketuk irisan diagram kelompok untuk menyaring daftar posisi stok.",
            tableTitle = "Posisi Stok Gudang",
            sortOptions = listOf(
                ReportSortOption("primary", "Stok"),
                ReportSortOption("secondary", "Nilai Modal"),
                ReportSortOption("label", "Nama")
            ),
            activeSortKey = filter.sortKey.ifBlank { "primary" },
            sortDesc = filter.sortDesc,
            csvHeaders = listOf("SKU", "Nama Barang", "Hrg Beli", "Stok", "Harga Jual", "Status"),
            rows = sorted,
            footerText = "${sorted.size} SKU · Total $totalUnits unit · Valuasi ${rp(totalModal)}"
        )
    }

    private fun buildSalesByHour(
        filter: ReportFilterState,
        periodLabel: String,
        activeSales: List<SaleEntity>
    ): ReportSnapshot {
        val grouped = activeSales.groupBy { extractHourBucket(it) }
        val totalOmzet = activeSales.sumOf { it.total }
        val peakEntry = grouped.maxByOrNull { (_, list) -> list.sumOf { it.total } }

        val buckets = grouped.keys.sorted()
        val chartPoints = buckets.map { hour ->
            val list = grouped[hour].orEmpty()
            ReportChartPoint(
                label = "${hour.toString().padStart(2, '0')}:00",
                barValue = list.sumOf { it.total }.toDouble(),
                lineValue = list.size.toDouble()
            )
        }

        val rows = buckets.map { hour ->
            val list = grouped[hour].orEmpty()
            val omz = list.sumOf { it.total }
            val avg = if (list.isNotEmpty()) omz / list.size else 0L
            val share = if (totalOmzet > 0L) omz * 100.0 / totalOmzet else 0.0
            val segmen = when (hour) {
                in 6..10 -> "Pagi"
                in 11..14 -> "Siang"
                in 15..18 -> "Sore"
                else -> "Malam"
            }
            val jamLabel = "${hour.toString().padStart(2, '0')}:00–${hour.toString().padStart(2, '0')}:59"
            ReportDataRow(
                id = "hour_$hour",
                codeBadge = jamLabel,
                title = "Segmen $segmen",
                subtitle = "${list.size} transaksi",
                metrics = listOf(
                    ReportRowMetric("Total Omzet", rp(omz), MetricTone.ACCENT),
                    ReportRowMetric("Rata Struk", rp(avg)),
                    ReportRowMetric("Porsi", pct(share), MetricTone.POSITIVE)
                ),
                csvColumns = listOf(jamLabel, segmen, "${list.size} trx", omz.toString(), avg.toString(), pct(share)),
                sortPrimary = omz.toDouble(),
                sortSecondary = list.size.toDouble(),
                sortLabel = jamLabel
            )
        }

        val sorted = applySort(rows, filter.sortKey.ifBlank { "label" }, filter.sortDesc)
        val peakLabel = peakEntry?.key?.let { "${it.toString().padStart(2, '0')}:00" } ?: "-"
        val peakOmzet = peakEntry?.value?.sumOf { it.total } ?: 0L

        return ReportSnapshot(
            kind = ReportKind.SALES_BY_HOUR,
            subtitle = "Penjualan per Jam · $periodLabel",
            periodLabel = periodLabel,
            kpis = listOf(
                ReportKpi("Total Omzet", rpCompact(totalOmzet), "${activeSales.size} transaksi"),
                ReportKpi("Jam Tersibuk", peakLabel, rpCompact(peakOmzet), tone = MetricTone.ACCENT),
                ReportKpi("Porsi Jam Puncak", if (totalOmzet > 0L) pct(peakOmzet * 100.0 / totalOmzet) else "0%", "Dari total omzet", progress = if (totalOmzet > 0L) (peakOmzet.toFloat() / totalOmzet) else 0f, tone = MetricTone.POSITIVE),
                ReportKpi("Slot Jam Aktif", "${buckets.size} jam", "Operasional toko")
            ),
            chart = if (chartPoints.isNotEmpty()) {
                ReportChartSpec(
                    title = "Distribusi Omzet per Jam",
                    subtitle = "Identifikasi jam ramai kasir",
                    primaryLabel = "Omzet",
                    secondaryLabel = "Transaksi",
                    showLine = true,
                    isCurrency = true,
                    points = chartPoints
                )
            } else null,
            breakdownTitle = "",
            breakdowns = emptyList(),
            pieTitle = "",
            pieSlices = emptyList(),
            footnote = "Jam diambil dari waktu transaksi kasir pada periode terpilih.",
            tableTitle = "Penjualan per Jam",
            sortOptions = listOf(
                ReportSortOption("label", "Jam"),
                ReportSortOption("primary", "Omzet"),
                ReportSortOption("secondary", "Transaksi")
            ),
            activeSortKey = filter.sortKey.ifBlank { "label" },
            sortDesc = filter.sortDesc,
            csvHeaders = listOf("Jam", "Segmen", "Transaksi", "Total Omzet", "Rata Struk", "Porsi"),
            rows = sorted,
            footerText = "${sorted.size} slot jam · Total ${rp(totalOmzet)}"
        )
    }

    private fun buildSalesByDivision(
        filter: ReportFilterState,
        periodLabel: String,
        allLines: List<ParsedSaleLine>
    ): ReportSnapshot {
        val grouped = allLines.groupBy { it.item?.category ?: "Umum" }
        val totalOmzet = allLines.sumOf { it.lineRevenue }
        val totalLaba = allLines.sumOf { it.lineRevenue - it.lineCost }

        val rows = grouped.entries.mapIndexed { idx, (div, lines) ->
            val omz = lines.sumOf { it.lineRevenue }
            val laba = omz - lines.sumOf { it.lineCost }
            val qty = lines.sumOf { it.qty }
            val trx = lines.map { it.sale.id }.distinct().size
            val share = if (totalOmzet > 0L) omz * 100.0 / totalOmzet else 0.0
            val kode = "DIV-${(idx + 1).toString().padStart(2, '0')}"
            ReportDataRow(
                id = div,
                codeBadge = kode,
                title = div,
                subtitle = "$trx struk · $qty unit terjual",
                metrics = listOf(
                    ReportRowMetric("Omzet Bersih", rp(omz), MetricTone.ACCENT),
                    ReportRowMetric("Laba Kotor", rp(laba), MetricTone.POSITIVE),
                    ReportRowMetric("Porsi", pct(share))
                ),
                csvColumns = listOf(kode, div, "$trx trx · $qty unit", omz.toString(), laba.toString(), pct(share)),
                sortPrimary = omz.toDouble(),
                sortSecondary = laba.toDouble(),
                sortLabel = div
            )
        }

        val sorted = applySort(rows, filter.sortKey.ifBlank { "primary" }, filter.sortDesc)
        val chartPoints = sorted.map { r ->
            ReportChartPoint(r.title.take(8), r.sortPrimary, r.sortSecondary)
        }
        val (breakdowns, pieSlices) = buildDivisionAndGroupComposition(allLines, "Semua")
        val topDiv = sorted.maxByOrNull { it.sortPrimary }
        val topShare = if (totalOmzet > 0L && topDiv != null) topDiv.sortPrimary * 100.0 / totalOmzet else 0.0

        return ReportSnapshot(
            kind = ReportKind.SALES_BY_DIVISION,
            subtitle = "Penjualan per Divisi · $periodLabel",
            periodLabel = periodLabel,
            kpis = listOf(
                ReportKpi("Total Omzet", rpCompact(totalOmzet), "${grouped.size} divisi aktif", tone = MetricTone.ACCENT),
                ReportKpi("Total Laba", rpCompact(totalLaba), "Kontribusi gabungan", tone = MetricTone.POSITIVE),
                ReportKpi("Divisi Teratas", topDiv?.title ?: "-", pct(topShare) + " porsi", progress = (topShare / 100.0).toFloat().coerceIn(0f, 1f), tone = MetricTone.ACCENT),
                ReportKpi("Total Unit", "${allLines.sumOf { it.qty }} pcs", "Semua divisi")
            ),
            chart = if (chartPoints.isNotEmpty()) {
                ReportChartSpec("Perbandingan Divisi", "Omzet & Laba per divisi", "Omzet", "Laba", true, true, chartPoints)
            } else null,
            breakdownTitle = "Peringkat Divisi",
            breakdowns = breakdowns,
            pieTitle = "Komposisi Kelompok",
            pieSlices = pieSlices,
            footnote = "Menampilkan kontribusi omzet dan margin setiap divisi barang.",
            tableTitle = "Penjualan per Divisi",
            sortOptions = listOf(
                ReportSortOption("primary", "Omzet"),
                ReportSortOption("secondary", "Laba"),
                ReportSortOption("label", "Divisi")
            ),
            activeSortKey = filter.sortKey.ifBlank { "primary" },
            sortDesc = filter.sortDesc,
            csvHeaders = listOf("Kode", "Nama Divisi", "Struk / Unit", "Omzet Bersih", "Laba Kotor", "Porsi"),
            rows = sorted,
            footerText = "${sorted.size} divisi · Total ${rp(totalOmzet)}"
        )
    }

    private fun buildSalesByPayment(
        filter: ReportFilterState,
        periodLabel: String,
        activeSales: List<SaleEntity>
    ): ReportSnapshot {
        val grouped = activeSales.groupBy { normalizePaymentCategory(it.method) }
        val total = activeSales.sumOf { it.total }
        val nonCashTotal = activeSales.filter { !it.method.equals("Tunai", ignoreCase = true) }.sumOf { it.total }
        val nonCashPct = if (total > 0L) nonCashTotal * 100.0 / total else 0.0

        val rows = grouped.entries.map { (method, list) ->
            val sum = list.sumOf { it.total }
            val avg = if (list.isNotEmpty()) sum / list.size else 0L
            val share = if (total > 0L) sum * 100.0 / total else 0.0
            val cat = if (method.equals("Tunai", ignoreCase = true)) "Cash" else "Non-Cash"
            ReportDataRow(
                id = method,
                codeBadge = method,
                title = "${list.size} transaksi",
                subtitle = "Porsi ${pct(share)}",
                statusText = cat,
                statusTone = if (cat == "Cash") MetricTone.POSITIVE else MetricTone.ACCENT,
                metrics = listOf(
                    ReportRowMetric("Total Nilai", rp(sum), MetricTone.ACCENT),
                    ReportRowMetric("Rata Nilai", rp(avg)),
                    ReportRowMetric("Porsi", pct(share))
                ),
                csvColumns = listOf(method, "${list.size} trx", pct(share), sum.toString(), avg.toString(), cat),
                sortPrimary = sum.toDouble(),
                sortSecondary = list.size.toDouble(),
                sortLabel = method
            )
        }
        val sorted = applySort(rows, filter.sortKey.ifBlank { "primary" }, filter.sortDesc)
        val pie = sorted.map { r ->
            val share = if (total > 0L) r.sortPrimary * 100.0 / total else 0.0
            ReportPieSlice(r.id, r.id, r.sortPrimary, rpCompact(r.sortPrimary.roundToLong()), pct(share))
        }
        val chartPoints = sorted.map { ReportChartPoint(it.id.take(8), it.sortPrimary, it.sortSecondary) }

        return ReportSnapshot(
            kind = ReportKind.SALES_BY_PAYMENT,
            subtitle = "Penjualan per Cara Bayar · $periodLabel",
            periodLabel = periodLabel,
            kpis = listOf(
                ReportKpi("Total Bayar", rpCompact(total), "${activeSales.size} transaksi", tone = MetricTone.ACCENT),
                ReportKpi("Tunai (Cash)", rpCompact(total - nonCashTotal), pct(100.0 - nonCashPct), tone = MetricTone.POSITIVE),
                ReportKpi("Non-Tunai", pct(nonCashPct), rpCompact(nonCashTotal), progress = (nonCashPct / 100.0).toFloat().coerceIn(0f, 1f), tone = MetricTone.ACCENT),
                ReportKpi("Kanal Aktif", "${grouped.size} metode", "Terpakai di kasir")
            ),
            chart = if (chartPoints.isNotEmpty()) {
                ReportChartSpec("Perbandingan Cara Bayar", "Total nilai per metode pembayaran", "Total Nilai", "Transaksi", false, true, chartPoints)
            } else null,
            breakdownTitle = "",
            breakdowns = emptyList(),
            pieTitle = "Proporsi Metode Pembayaran",
            pieSlices = pie,
            footnote = "Mengelompokkan seluruh transaksi lunas & pending berdasarkan kanal pembayaran.",
            tableTitle = "Penjualan per Cara Bayar",
            sortOptions = listOf(
                ReportSortOption("primary", "Total Nilai"),
                ReportSortOption("secondary", "Transaksi"),
                ReportSortOption("label", "Metode")
            ),
            activeSortKey = filter.sortKey.ifBlank { "primary" },
            sortDesc = filter.sortDesc,
            csvHeaders = listOf("Cara Bayar", "Transaksi", "Porsi", "Total Nilai", "Rata Nilai", "Kategori"),
            rows = sorted,
            footerText = "${sorted.size} metode · Total ${rp(total)}"
        )
    }

    private fun buildSalesByCard(
        filter: ReportFilterState,
        periodLabel: String,
        activeSales: List<SaleEntity>
    ): ReportSnapshot {
        val cardSales = activeSales.filter { !it.method.equals("Tunai", ignoreCase = true) }
        val grouped = cardSales.groupBy { it.method }
        val total = cardSales.sumOf { it.total }

        var totalAdmin = 0L
        val rows = grouped.entries.map { (kanal, list) ->
            val sum = list.sumOf { it.total }
            val rate = when {
                kanal.contains("Kredit", true) -> 0.018
                kanal.contains("Debit", true) -> 0.010
                kanal.contains("QRIS", true) -> 0.007
                else -> 0.0
            }
            val admin = (sum * rate).roundToLong()
            totalAdmin += admin
            val share = if (total > 0L) sum * 100.0 / total else 0.0
            val jenis = when {
                kanal.contains("Kredit", true) -> "Kartu Kredit"
                kanal.contains("Debit", true) -> "Kartu Debit"
                kanal.contains("QRIS", true) -> "QRIS Statis/Dinamis"
                else -> "Transfer Bank"
            }
            ReportDataRow(
                id = kanal,
                codeBadge = kanal,
                title = jenis,
                subtitle = "${list.size} transaksi · MDR ${pct(rate * 100)}",
                metrics = listOf(
                    ReportRowMetric("Total Nilai", rp(sum), MetricTone.ACCENT),
                    ReportRowMetric("Biaya Admin", rp(admin), if (admin > 0) MetricTone.WARNING else MetricTone.NEUTRAL),
                    ReportRowMetric("Porsi", pct(share))
                ),
                csvColumns = listOf(kanal, jenis, "${list.size} trx", admin.toString(), sum.toString(), pct(share)),
                sortPrimary = sum.toDouble(),
                sortSecondary = admin.toDouble(),
                sortLabel = kanal
            )
        }
        val sorted = applySort(rows, filter.sortKey.ifBlank { "primary" }, filter.sortDesc)
        val chartPoints = sorted.map { ReportChartPoint(it.id.take(9), it.sortPrimary, it.sortSecondary) }
        val netSettle = total - totalAdmin
        val adminPct = if (total > 0L) totalAdmin * 100.0 / total else 0.0

        return ReportSnapshot(
            kind = ReportKind.SALES_BY_CARD,
            subtitle = "Penjualan per Kartu & Kanal Digital · $periodLabel",
            periodLabel = periodLabel,
            kpis = listOf(
                ReportKpi("Total Non-Tunai", rpCompact(total), "${cardSales.size} transaksi", tone = MetricTone.ACCENT),
                ReportKpi("Estimasi MDR", rpCompact(totalAdmin), "Biaya admin kanal", tone = MetricTone.WARNING),
                ReportKpi("Rasio Biaya", pct(adminPct), "Dari total non-tunai", progress = (adminPct / 5.0).toFloat().coerceIn(0f, 1f), tone = MetricTone.WARNING),
                ReportKpi("Bersih Diterima", rpCompact(netSettle), "${grouped.size} kanal bank", tone = MetricTone.POSITIVE)
            ),
            chart = if (chartPoints.isNotEmpty()) {
                ReportChartSpec("Volume per Bank / Kanal", "Nilai settlement non-tunai", "Total Nilai", "Admin", false, true, chartPoints)
            } else null,
            breakdownTitle = "",
            breakdowns = emptyList(),
            pieTitle = "",
            pieSlices = emptyList(),
            footnote = "Biaya admin dihitung dengan tarif standar (QRIS 0,7%, Debit 1%, Kredit 1,8%, Transfer 0%).",
            tableTitle = "Penjualan per Kartu",
            sortOptions = listOf(
                ReportSortOption("primary", "Total Nilai"),
                ReportSortOption("secondary", "Biaya Admin"),
                ReportSortOption("label", "Bank/Kanal")
            ),
            activeSortKey = filter.sortKey.ifBlank { "primary" },
            sortDesc = filter.sortDesc,
            csvHeaders = listOf("Bank / Kanal", "Jenis", "Transaksi", "Biaya Admin", "Total Nilai", "Porsi"),
            rows = sorted,
            footerText = "${sorted.size} kanal · Bersih ${rp(netSettle)}"
        )
    }

    private fun buildSalesByProduct(
        filter: ReportFilterState,
        periodLabel: String,
        scopedItems: List<MasterItemEntity>,
        scopedLines: List<ParsedSaleLine>,
        allLines: List<ParsedSaleLine>
    ): ReportSnapshot {
        val q = filter.searchQuery.trim().lowercase()
        val linesByItemId = scopedLines.groupBy { it.item?.id ?: it.itemName }

        val candidates = scopedItems.filter { item ->
            val matchQ = q.isEmpty() || item.name.lowercase().contains(q) ||
                item.sku.lowercase().contains(q) || item.id.lowercase().contains(q)
            val soldQty = linesByItemId[item.id].orEmpty().sumOf { it.qty }
            matchQ && (soldQty > 0 || filter.includeZeroSales)
        }

        var totalOmzet = 0L
        var totalLaba = 0L
        var totalQty = 0

        val rows = candidates.map { item ->
            val lines = linesByItemId[item.id].orEmpty()
            val qty = lines.sumOf { it.qty }
            val omz = lines.sumOf { it.lineRevenue }
            val hpp = lines.sumOf { it.lineCost }
            val laba = omz - hpp
            val mg = if (omz > 0L) laba * 100.0 / omz else 0.0
            totalOmzet += omz
            totalLaba += laba
            totalQty += qty
            val isSold = qty > 0
            ReportDataRow(
                id = item.id,
                codeBadge = item.id,
                title = item.name,
                subtitle = "${item.category} · Beli ${rp(item.cost)} · Jual ${rp(item.price)}",
                statusText = if (isSold) "Terjual" else "0 Terjual",
                statusTone = if (isSold) MetricTone.POSITIVE else MetricTone.WARNING,
                metrics = listOf(
                    ReportRowMetric("Qty", "$qty ${item.unit}"),
                    ReportRowMetric("Omzet Bersih", rp(omz), MetricTone.ACCENT),
                    ReportRowMetric("Laba (${pct(mg)})", rp(laba), if (laba > 0) MetricTone.POSITIVE else MetricTone.NEUTRAL)
                ),
                csvColumns = listOf(item.id, item.name, item.cost.toString(), item.price.toString(), "$qty ${item.unit}", omz.toString(), "${rp(laba)} (${pct(mg)})", if (isSold) "Terjual" else "0 Terjual"),
                rawItemId = item.id,
                sortPrimary = omz.toDouble(),
                sortSecondary = qty.toDouble(),
                sortLabel = item.name
            )
        }

        val sorted = applySort(rows, filter.sortKey.ifBlank { "primary" }, filter.sortDesc)
        val avgMargin = if (totalOmzet > 0L) totalLaba * 100.0 / totalOmzet else 0.0
        val (breakdowns, pieSlices) = buildDivisionAndGroupComposition(allLines, filter.division)

        return ReportSnapshot(
            kind = ReportKind.SALES_BY_PRODUCT,
            subtitle = "Penjualan per Produk · $periodLabel",
            periodLabel = periodLabel,
            kpis = listOf(
                ReportKpi("Produk Tampil", "${sorted.size} SKU", if (filter.includeZeroSales) "Termasuk 0 terjual" else "Hanya yang terjual"),
                ReportKpi("Total Qty", "$totalQty unit", "Unit bersih terjual", tone = MetricTone.ACCENT),
                ReportKpi("Margin Produk", pct(avgMargin), "Laba ${rpCompact(totalLaba)}", progress = (avgMargin / 100.0).toFloat().coerceIn(0f, 1f), tone = MetricTone.POSITIVE),
                ReportKpi("Total Omzet", rpCompact(totalOmzet), "Ketuk produk untuk audit", tone = MetricTone.ACCENT)
            ),
            chart = null,
            breakdownTitle = "Kontribusi per Divisi",
            breakdowns = breakdowns,
            pieTitle = "Komposisi Kelompok",
            pieSlices = pieSlices,
            footnote = "Ketuk salah satu kartu produk pada tab Rincian Data untuk melihat audit & daftar struk.",
            tableTitle = "Penjualan per Produk",
            sortOptions = listOf(
                ReportSortOption("primary", "Omzet"),
                ReportSortOption("secondary", "Qty"),
                ReportSortOption("label", "Nama")
            ),
            activeSortKey = filter.sortKey.ifBlank { "primary" },
            sortDesc = filter.sortDesc,
            csvHeaders = listOf("SKU", "Nama Produk", "Hrg Beli", "Hrg Jual", "Qty", "Omzet Bersih", "Laba (Margin)", "Status"),
            rows = sorted,
            footerText = "${sorted.size} produk · Total $totalQty unit · Omzet ${rp(totalOmzet)}"
        )
    }

    private fun buildTopProducts(
        filter: ReportFilterState,
        periodLabel: String,
        scopedLines: List<ParsedSaleLine>,
        byQty: Boolean
    ): ReportSnapshot {
        val grouped = scopedLines.groupBy { it.item?.id ?: it.itemName }
        val ranked = grouped.entries.map { (key, lines) ->
            val first = lines.first()
            val qty = lines.sumOf { it.qty }
            val omz = lines.sumOf { it.lineRevenue }
            val laba = omz - lines.sumOf { it.lineCost }
            val mg = if (omz > 0L) laba * 100.0 / omz else 0.0
            Triple(key, first, listOf(qty.toLong(), omz, laba, (mg * 10).roundToLong()))
        }.sortedByDescending { if (byQty) it.third[0] else it.third[1] }

        val totalOmzet = ranked.sumOf { it.third[1] }
        val totalQty = ranked.sumOf { it.third[0] }
        val totalLaba = ranked.sumOf { it.third[2] }

        val rows = ranked.mapIndexed { idx, (key, first, stats) ->
            val qty = stats[0]
            val omz = stats[1]
            val laba = stats[2]
            val mg = stats[3] / 10.0
            val rankBadge = "#${idx + 1} · ${first.item?.id ?: key}"
            val unit = first.item?.unit ?: "PCS"
            ReportDataRow(
                id = key,
                codeBadge = rankBadge,
                title = first.itemName,
                subtitle = "${first.item?.category ?: "Umum"} · Margin ${pct(mg)}",
                metrics = listOf(
                    ReportRowMetric("Qty Terjual", "$qty $unit", if (byQty) MetricTone.ACCENT else MetricTone.NEUTRAL),
                    ReportRowMetric("Omzet Bersih", rp(omz), if (!byQty) MetricTone.ACCENT else MetricTone.NEUTRAL),
                    ReportRowMetric("Laba Kotor", rp(laba), MetricTone.POSITIVE)
                ),
                csvColumns = listOf(rankBadge, first.itemName, pct(mg), "$qty $unit", omz.toString(), laba.toString()),
                rawItemId = first.item?.id,
                sortPrimary = if (byQty) qty.toDouble() else omz.toDouble(),
                sortSecondary = if (byQty) omz.toDouble() else laba.toDouble(),
                sortLabel = first.itemName
            )
        }

        val sorted = applySort(rows, filter.sortKey.ifBlank { "primary" }, filter.sortDesc)
        val topChart = ranked.take(6).map { (_, first, stats) ->
            ReportChartPoint(
                label = first.itemName.split(" ").take(2).joinToString(" ").take(10),
                barValue = if (byQty) stats[0].toDouble() else stats[1].toDouble(),
                lineValue = stats[2].toDouble()
            )
        }
        val top1 = ranked.firstOrNull()
        val topShare = if (byQty && totalQty > 0L && top1 != null) top1.third[0] * 100.0 / totalQty
        else if (!byQty && totalOmzet > 0L && top1 != null) top1.third[1] * 100.0 / totalOmzet else 0.0

        return ReportSnapshot(
            kind = if (byQty) ReportKind.TOP_ITEMS else ReportKind.TOP_REVENUE,
            subtitle = "${if (byQty) "Barang Terlaris (Qty)" else "Barang Omzet Tertinggi"} · $periodLabel",
            periodLabel = periodLabel,
            kpis = listOf(
                ReportKpi("Peringkat #1", top1?.second?.itemName?.take(16) ?: "-", if (byQty) "${top1?.third?.get(0) ?: 0} unit" else rpCompact(top1?.third?.get(1) ?: 0L), tone = MetricTone.ACCENT),
                ReportKpi("Total Terjual", "$totalQty unit", "${ranked.size} produk laku"),
                ReportKpi("Dominasi #1", pct(topShare), "Kontribusi produk teratas", progress = (topShare / 100.0).toFloat().coerceIn(0f, 1f), tone = MetricTone.POSITIVE),
                ReportKpi("Total Laba", rpCompact(totalLaba), "Omzet ${rpCompact(totalOmzet)}", tone = MetricTone.POSITIVE)
            ),
            chart = if (topChart.isNotEmpty()) {
                ReportChartSpec(
                    title = if (byQty) "Top Produk Berdasarkan Qty" else "Top Produk Berdasarkan Omzet",
                    subtitle = "6 produk teratas pada periode aktif",
                    primaryLabel = if (byQty) "Qty" else "Omzet",
                    secondaryLabel = "Laba",
                    showLine = !byQty,
                    isCurrency = !byQty,
                    points = topChart
                )
            } else null,
            breakdownTitle = "",
            breakdowns = emptyList(),
            pieTitle = "",
            pieSlices = emptyList(),
            footnote = "Peringkat dihitung dari transaksi aktif (non-batal) pada periode terpilih.",
            tableTitle = if (byQty) "Barang Terlaris (Qty)" else "Barang Omzet Tertinggi",
            sortOptions = listOf(
                ReportSortOption("primary", if (byQty) "Qty" else "Omzet"),
                ReportSortOption("secondary", if (byQty) "Omzet" else "Laba"),
                ReportSortOption("label", "Nama")
            ),
            activeSortKey = filter.sortKey.ifBlank { "primary" },
            sortDesc = filter.sortDesc,
            csvHeaders = listOf("Rank / SKU", "Nama Barang", "Margin", "Qty Terjual", "Omzet Bersih", "Laba Kotor"),
            rows = sorted,
            footerText = "${sorted.size} produk · Total $totalQty unit · Omzet ${rp(totalOmzet)}"
        )
    }

    private fun buildLowStock(
        filter: ReportFilterState,
        periodLabel: String,
        scopedItems: List<MasterItemEntity>
    ): ReportSnapshot {
        val lowItems = scopedItems.filter { StockPolicy.isNeedsReorder(it) }
        var totalSaranQty = 0
        var totalEstModal = 0L

        val rows = lowItems.map { item ->
            val min = item.minStock
            val saranPo = StockPolicy.suggestedReorderQty(item)
            val estModal = saranPo.toLong() * item.cost
            totalSaranQty += saranPo
            totalEstModal += estModal
            val isCritical = item.stock <= 0
            ReportDataRow(
                id = item.id,
                codeBadge = item.id,
                title = item.name,
                subtitle = "Pemasok: ${item.supplier}",
                statusText = if (isCritical) "Habis" else "Menipis",
                statusTone = if (isCritical) MetricTone.DANGER else MetricTone.WARNING,
                metrics = listOf(
                    ReportRowMetric("Stok / Min", "${item.stock} / ${if (min > 0) min else "-"}", if (isCritical) MetricTone.DANGER else MetricTone.WARNING),
                    ReportRowMetric("Saran PO", "+$saranPo ${item.unit}", MetricTone.ACCENT),
                    ReportRowMetric("Est. Modal", rp(estModal))
                ),
                csvColumns = listOf(item.id, item.name, item.supplier, "${item.stock} / $min", "+$saranPo", estModal.toString(), if (isCritical) "Habis" else "Menipis"),
                rawItemId = item.id,
                sortPrimary = estModal.toDouble(),
                sortSecondary = saranPo.toDouble(),
                sortLabel = item.name
            )
        }
        val sorted = applySort(rows, filter.sortKey.ifBlank { "primary" }, filter.sortDesc)
        val criticalCount = lowItems.count { it.stock <= 0 }
        val ratio = if (scopedItems.isNotEmpty()) lowItems.size.toFloat() / scopedItems.size else 0f

        return ReportSnapshot(
            kind = ReportKind.LOW_STOCK,
            subtitle = "Stok Minimum & Rekomendasi PO · $periodLabel",
            periodLabel = periodLabel,
            kpis = listOf(
                ReportKpi("SKU Perlu Restok", "${lowItems.size} SKU", "$criticalCount stok habis", tone = MetricTone.WARNING),
                ReportKpi("Total Saran PO", "+$totalSaranQty unit", "Target stok maks / aman", tone = MetricTone.ACCENT),
                ReportKpi("Rasio Perlu PO", "${(ratio * 100).roundToInt()}%", "Dari ${scopedItems.size} SKU", progress = ratio.coerceIn(0f, 1f), tone = MetricTone.DANGER),
                ReportKpi("Est. Modal PO", rpCompact(totalEstModal), "Berdasarkan harga beli")
            ),
            chart = null,
            breakdownTitle = "",
            breakdowns = emptyList(),
            pieTitle = "",
            pieSlices = emptyList(),
            footnote = "Menampilkan barang fisik aktif dengan stok habis (≤ 0) atau di bawah batas Stok Minimum masing-masing barang.",
            tableTitle = "Daftar Stok Minimum",
            sortOptions = listOf(
                ReportSortOption("primary", "Est. Modal"),
                ReportSortOption("secondary", "Saran PO"),
                ReportSortOption("label", "Nama")
            ),
            activeSortKey = filter.sortKey.ifBlank { "primary" },
            sortDesc = filter.sortDesc,
            csvHeaders = listOf("SKU", "Nama Barang", "Pemasok", "Stok / Min", "Saran PO", "Est. Modal", "Status"),
            rows = sorted,
            footerText = "${sorted.size} SKU perlu restock · Est. modal ${rp(totalEstModal)}"
        )
    }

    private fun buildOverStock(
        filter: ReportFilterState,
        periodLabel: String,
        scopedItems: List<MasterItemEntity>
    ): ReportSnapshot {
        val overItems = scopedItems.filter { StockPolicy.isOverStock(it) }
        var totalExcessUnits = 0
        var totalOverValue = 0L

        val rows = overItems.map { item ->
            val max = item.maxStock
            val excess = item.stock - max
            val overVal = excess.toLong() * item.cost
            val estDays = "${(item.stock * 3).coerceAtMost(365)} hr"
            totalExcessUnits += excess
            totalOverValue += overVal
            ReportDataRow(
                id = item.id,
                codeBadge = item.id,
                title = item.name,
                subtitle = "${item.category} · Est. sisa $estDays",
                statusText = "Over",
                statusTone = MetricTone.WARNING,
                metrics = listOf(
                    ReportRowMetric("Stok / Maks", "${item.stock} / $max", MetricTone.WARNING),
                    ReportRowMetric("Kelebihan", "+$excess ${item.unit}"),
                    ReportRowMetric("Nilai Over", rp(overVal), MetricTone.ACCENT)
                ),
                csvColumns = listOf(item.id, item.name, estDays, "${item.stock} / $max", "+$excess", overVal.toString()),
                rawItemId = item.id,
                sortPrimary = overVal.toDouble(),
                sortSecondary = excess.toDouble(),
                sortLabel = item.name
            )
        }
        val sorted = applySort(rows, filter.sortKey.ifBlank { "primary" }, filter.sortDesc)
        val ratio = if (scopedItems.isNotEmpty()) overItems.size.toFloat() / scopedItems.size else 0f

        return ReportSnapshot(
            kind = ReportKind.OVER_STOCK,
            subtitle = "Over Stok Gudang · $periodLabel",
            periodLabel = periodLabel,
            kpis = listOf(
                ReportKpi("SKU Over Stok", "${overItems.size} SKU", "Melebihi batas maks", tone = MetricTone.WARNING),
                ReportKpi("Unit Berlebih", "+$totalExcessUnits unit", "Disarankan promo / stop PO"),
                ReportKpi("Proporsi Over", "${(ratio * 100).roundToInt()}%", "Dari ${scopedItems.size} SKU", progress = ratio.coerceIn(0f, 1f), tone = MetricTone.WARNING),
                ReportKpi("Modal Berlebih", rpCompact(totalOverValue), "Dana tertahan", tone = MetricTone.ACCENT)
            ),
            chart = null,
            breakdownTitle = "",
            breakdowns = emptyList(),
            pieTitle = "",
            pieSlices = emptyList(),
            footnote = "Menandai barang fisik aktif dengan stok akhir melebihi batas Stok Maksimum yang dikonfigurasi.",
            tableTitle = "Daftar Over Stok",
            sortOptions = listOf(
                ReportSortOption("primary", "Nilai Over"),
                ReportSortOption("secondary", "Kelebihan"),
                ReportSortOption("label", "Nama")
            ),
            activeSortKey = filter.sortKey.ifBlank { "primary" },
            sortDesc = filter.sortDesc,
            csvHeaders = listOf("SKU", "Nama Barang", "Sisa Hari", "Stok / Maks", "Kelebihan", "Nilai Over"),
            rows = sorted,
            footerText = "${sorted.size} SKU berlebih · Nilai ${rp(totalOverValue)}"
        )
    }

    private fun buildZeroStock(
        filter: ReportFilterState,
        periodLabel: String,
        scopedItems: List<MasterItemEntity>,
        sales: List<SaleEntity>,
        itemByName: Map<String, MasterItemEntity>
    ): ReportSnapshot {
        val lastSoldMap = computeLastSoldByItem(sales, itemByName)
        val zeroItems = scopedItems.filter { StockPolicy.isOutOfStock(it) }

        val rows = zeroItems.map { item ->
            val lastIso = lastSoldMap[item.id]
            val lastLabel = lastIso?.let { FilterDateUtils.formatShortDate(it) } ?: "Belum tercatat"
            ReportDataRow(
                id = item.id,
                codeBadge = item.id,
                title = item.name,
                subtitle = "Pemasok: ${item.supplier}",
                statusText = "Habis",
                statusTone = MetricTone.DANGER,
                metrics = listOf(
                    ReportRowMetric("Stok Akhir", "0 ${item.unit}", MetricTone.DANGER),
                    ReportRowMetric("Terakhir Jual", lastLabel),
                    ReportRowMetric("Hrg Jual", rp(item.price))
                ),
                csvColumns = listOf(item.id, item.name, item.supplier, lastLabel, "0", "Habis"),
                rawItemId = item.id,
                sortPrimary = item.price.toDouble(),
                sortSecondary = 0.0,
                sortLabel = item.name
            )
        }
        val sorted = applySort(rows, filter.sortKey.ifBlank { "label" }, filter.sortDesc)
        val ratio = if (scopedItems.isNotEmpty()) zeroItems.size.toFloat() / scopedItems.size else 0f

        return ReportSnapshot(
            kind = ReportKind.ZERO_STOCK,
            subtitle = "Stok Kosong (Out of Stock) · $periodLabel",
            periodLabel = periodLabel,
            kpis = listOf(
                ReportKpi("SKU Habis", "${zeroItems.size} SKU", "Stok akhir = 0", tone = MetricTone.DANGER),
                ReportKpi("Pemasok Terkait", "${zeroItems.map { it.supplier }.distinct().size}", "Perlu dihubungi"),
                ReportKpi("Rasio Kosong", "${(ratio * 100).roundToInt()}%", "Dari ${scopedItems.size} SKU", progress = ratio.coerceIn(0f, 1f), tone = MetricTone.DANGER),
                ReportKpi("Status Aktif", "${zeroItems.count { it.isActive }} SKU", "Masih dijual di kasir")
            ),
            chart = null,
            breakdownTitle = "",
            breakdowns = emptyList(),
            pieTitle = "",
            pieSlices = emptyList(),
            footnote = "Prioritaskan pembuatan PO untuk barang aktif dengan stok 0 agar tidak kehilangan omzet.",
            tableTitle = "Daftar Stok Kosong",
            sortOptions = listOf(
                ReportSortOption("label", "Nama"),
                ReportSortOption("primary", "Harga Jual")
            ),
            activeSortKey = filter.sortKey.ifBlank { "label" },
            sortDesc = filter.sortDesc,
            csvHeaders = listOf("SKU", "Nama Barang", "Pemasok", "Terakhir Jual", "Stok", "Status"),
            rows = sorted,
            footerText = "${sorted.size} barang habis di gudang"
        )
    }

    private fun buildDeadStock(
        filter: ReportFilterState,
        periodLabel: String,
        scopedItems: List<MasterItemEntity>,
        sales: List<SaleEntity>,
        itemByName: Map<String, MasterItemEntity>
    ): ReportSnapshot {
        val lastSoldMap = computeLastSoldByItem(sales, itemByName)
        val thresholdDays = filter.deadStockDays
        val deadItems = scopedItems.filter { item ->
            if (item.itemType == "Jasa" || item.stock <= 0) return@filter false
            val lastIso = lastSoldMap[item.id]
            val daysAgo = lastIso?.let { -(FilterDateUtils.daysFromToday(it) ?: -999L) } ?: 999L
            daysAgo >= thresholdDays
        }

        var totalTiedCapital = 0L
        val rows = deadItems.map { item ->
            val lastIso = lastSoldMap[item.id]
            val daysAgo = lastIso?.let { -(FilterDateUtils.daysFromToday(it) ?: -999L) }
            val lastText = if (lastIso != null && daysAgo != null) "${FilterDateUtils.formatShortDate(lastIso)} (${daysAgo} hr)" else "Belum terjual (>${thresholdDays} hr)"
            val tied = item.stock.toLong() * item.cost
            totalTiedCapital += tied
            ReportDataRow(
                id = item.id,
                codeBadge = item.id,
                title = item.name,
                subtitle = "Terakhir jual: $lastText",
                statusText = ">${thresholdDays} hr",
                statusTone = MetricTone.WARNING,
                metrics = listOf(
                    ReportRowMetric("Hrg Beli", rp(item.cost)),
                    ReportRowMetric("Stok", "${item.stock} ${item.unit}"),
                    ReportRowMetric("Modal Mengendap", rp(tied), MetricTone.DANGER)
                ),
                csvColumns = listOf(item.id, item.name, item.cost.toString(), lastText, item.stock.toString(), tied.toString()),
                rawItemId = item.id,
                sortPrimary = tied.toDouble(),
                sortSecondary = item.stock.toDouble(),
                sortLabel = item.name
            )
        }
        val sorted = applySort(rows, filter.sortKey.ifBlank { "primary" }, filter.sortDesc)
        val totalAllStockVal = scopedItems.filter { it.itemType != "Jasa" }.sumOf { it.stock.toLong() * it.cost }
        val tiedRatio = if (totalAllStockVal > 0L) totalTiedCapital.toFloat() / totalAllStockVal else 0f

        return ReportSnapshot(
            kind = ReportKind.DEAD_STOCK,
            subtitle = "Dead Stock (≥ $thresholdDays Hari) · $periodLabel",
            periodLabel = periodLabel,
            kpis = listOf(
                ReportKpi("SKU Dead Stock", "${deadItems.size} SKU", "Tidak laku ≥ $thresholdDays hr", tone = MetricTone.WARNING),
                ReportKpi("Unit Mengendap", "${deadItems.sumOf { it.stock }} unit", "Perlu cuci gudang"),
                ReportKpi("Porsi Modal", "${(tiedRatio * 100).roundToInt()}%", "Dari total aset stok", progress = tiedRatio.coerceIn(0f, 1f), tone = MetricTone.DANGER),
                ReportKpi("Modal Mengendap", rpCompact(totalTiedCapital), "Berdasarkan HPP", tone = MetricTone.DANGER)
            ),
            chart = null,
            breakdownTitle = "",
            breakdowns = emptyList(),
            pieTitle = "",
            pieSlices = emptyList(),
            footnote = "Ubah ambang hari (30 / 60 / 90 / 180 hari) di tombol Filter untuk analisis perputaran lambat.",
            tableTitle = "Daftar Dead Stock (≥ $thresholdDays Hari)",
            sortOptions = listOf(
                ReportSortOption("primary", "Modal Mengendap"),
                ReportSortOption("secondary", "Stok"),
                ReportSortOption("label", "Nama")
            ),
            activeSortKey = filter.sortKey.ifBlank { "primary" },
            sortDesc = filter.sortDesc,
            csvHeaders = listOf("SKU", "Nama Barang", "Hrg Beli", "Terakhir Jual", "Stok", "Modal Mengendap"),
            rows = sorted,
            footerText = "${sorted.size} SKU · Modal mengendap ${rp(totalTiedCapital)}"
        )
    }

    private fun buildStockValuation(
        filter: ReportFilterState,
        periodLabel: String,
        scopedItems: List<MasterItemEntity>,
        allItems: List<MasterItemEntity>
    ): ReportSnapshot {
        val physical = scopedItems.filter { it.itemType != "Jasa" && it.stock > 0 }
        val totalModal = physical.sumOf { it.stock.toLong() * it.cost }
        val totalPotensiJual = physical.sumOf { it.stock.toLong() * it.price }
        val estProfit = totalPotensiJual - totalModal
        val estMargin = if (totalPotensiJual > 0L) estProfit * 100.0 / totalPotensiJual else 0.0

        val rows = physical.map { item ->
            val nilai = item.stock.toLong() * item.cost
            val share = if (totalModal > 0L) nilai * 100.0 / totalModal else 0.0
            ReportDataRow(
                id = item.id,
                codeBadge = item.id,
                title = item.name,
                subtitle = "${item.category} · ${item.groupName} · Porsi ${pct(share)}",
                metrics = listOf(
                    ReportRowMetric("Stok", "${item.stock} ${item.unit}"),
                    ReportRowMetric("Harga Beli", rp(item.cost)),
                    ReportRowMetric("Nilai Modal", rp(nilai), MetricTone.ACCENT)
                ),
                csvColumns = listOf(item.id, item.name, pct(share), "${item.stock} ${item.unit}", item.cost.toString(), nilai.toString()),
                rawItemId = item.id,
                sortPrimary = nilai.toDouble(),
                sortSecondary = item.stock.toDouble(),
                sortLabel = item.name
            )
        }
        val sorted = applySort(rows, filter.sortKey.ifBlank { "primary" }, filter.sortDesc)
        val (breakdowns, pieSlices) = buildStockComposition(allItems, filter.division)

        return ReportSnapshot(
            kind = ReportKind.STOCK_VALUATION,
            subtitle = "Nilai Persediaan Gudang · $periodLabel",
            periodLabel = periodLabel,
            kpis = listOf(
                ReportKpi("Nilai Modal", rpCompact(totalModal), "${physical.size} SKU berstok", tone = MetricTone.ACCENT),
                ReportKpi("Potensi Jual", rpCompact(totalPotensiJual), "Estimasi omzet penuh", tone = MetricTone.POSITIVE),
                ReportKpi("Potensi Margin", pct(estMargin), "Laba ${rpCompact(estProfit)}", progress = (estMargin / 100.0).toFloat().coerceIn(0f, 1f), tone = MetricTone.POSITIVE),
                ReportKpi("Total Unit", "${physical.sumOf { it.stock }}", "Aset fisik gudang")
            ),
            chart = null,
            breakdownTitle = "Valuasi per Divisi",
            breakdowns = breakdowns,
            pieTitle = "Komposisi Aset per Kelompok",
            pieSlices = pieSlices,
            footnote = "Ketuk irisan diagram kelompok untuk menyaring rincian aset persediaan.",
            tableTitle = "Nilai Persediaan",
            sortOptions = listOf(
                ReportSortOption("primary", "Nilai Modal"),
                ReportSortOption("secondary", "Stok"),
                ReportSortOption("label", "Nama")
            ),
            activeSortKey = filter.sortKey.ifBlank { "primary" },
            sortDesc = filter.sortDesc,
            csvHeaders = listOf("SKU", "Nama Barang", "Porsi", "Stok", "Harga Beli", "Nilai Modal"),
            rows = sorted,
            footerText = "${sorted.size} SKU · Total Nilai Modal ${rp(totalModal)}"
        )
    }

    private fun buildSalesDetail(
        filter: ReportFilterState,
        periodLabel: String,
        datedSales: List<SaleEntity>,
        itemByName: Map<String, MasterItemEntity>
    ): ReportSnapshot {
        val q = filter.searchQuery.trim().lowercase()
        val filtered = datedSales.filter { sale ->
            val lines = parseSaleLines(sale, itemByName)
            val matchDiv = filter.division == "Semua" || lines.any { it.item?.category == filter.division }
            val matchGrp = filter.group == "Semua" || lines.any { it.item?.groupName == filter.group }
            val matchQ = q.isEmpty() || sale.id.lowercase().contains(q) ||
                sale.customer.lowercase().contains(q) || sale.itemsSummary.lowercase().contains(q)
            matchDiv && matchGrp && matchQ
        }
        val active = filtered.filter { it.status != "Batal" }
        val total = active.sumOf { it.total }
        val discount = active.sumOf { it.discount }
        val tax = active.sumOf { it.tax }

        val rows = filtered.sortedByDescending { it.dateIso }.map { s ->
            val tone = when (s.status) {
                "Lunas" -> MetricTone.POSITIVE
                "Pending" -> MetricTone.WARNING
                else -> MetricTone.DANGER
            }
            ReportDataRow(
                id = s.id,
                codeBadge = s.id,
                title = s.customer,
                subtitle = "${FilterDateUtils.formatShortDate(s.dateIso)} · ${s.method} · ${s.itemsList.size} item",
                statusText = s.status,
                statusTone = tone,
                metrics = listOf(
                    ReportRowMetric("Diskon", rp(s.discount)),
                    ReportRowMetric("PPN", rp(s.tax)),
                    ReportRowMetric("Total", rp(s.total), MetricTone.ACCENT)
                ),
                csvColumns = listOf(s.id, FilterDateUtils.formatShortDate(s.dateIso), s.customer, s.method, s.status, s.discount.toString(), s.total.toString()),
                sortPrimary = s.total.toDouble(),
                sortSecondary = s.discount.toDouble(),
                sortLabel = s.dateIso
            )
        }

        return ReportSnapshot(
            kind = ReportKind.SALES_DETAIL,
            subtitle = "Rincian Penjualan (Invoice) · $periodLabel",
            periodLabel = periodLabel,
            kpis = listOf(
                ReportKpi("Total Invoice", "${filtered.size}", "${active.size} aktif"),
                ReportKpi("Total Penjualan", rpCompact(total), "Non-batal", tone = MetricTone.ACCENT),
                ReportKpi("Total Diskon", rpCompact(discount), "Potongan harga", tone = MetricTone.WARNING),
                ReportKpi("Total PPN", rpCompact(tax), "Pajak terkumpul")
            ),
            chart = null,
            breakdownTitle = "",
            breakdowns = emptyList(),
            pieTitle = "",
            pieSlices = emptyList(),
            footnote = "Dokumen PDF A4 Portrait siap cetak untuk arsip invoice penjualan.",
            tableTitle = "Rincian Penjualan (Invoice)",
            sortOptions = listOf(
                ReportSortOption("label", "Tanggal"),
                ReportSortOption("primary", "Total")
            ),
            activeSortKey = "label",
            sortDesc = true,
            csvHeaders = listOf("No. Invoice", "Tanggal", "Pelanggan", "Metode", "Status", "Diskon", "Total"),
            rows = rows,
            footerText = "${rows.size} invoice · Total ${rp(total)}"
        )
    }

    private fun buildDivisionAndGroupComposition(
        allLines: List<ParsedSaleLine>,
        selectedDivision: String
    ): Pair<List<ReportBreakdownItem>, List<ReportPieSlice>> {
        val totalRev = allLines.sumOf { it.lineRevenue }.coerceAtLeast(1L)
        val byDiv = allLines.groupBy { it.item?.category ?: "Umum" }
            .entries.sortedByDescending { it.value.sumOf { l -> l.lineRevenue } }
        val breakdowns = byDiv.map { (div, lines) ->
            val rev = lines.sumOf { it.lineRevenue }
            val p = rev.toFloat() / totalRev
            ReportBreakdownItem(
                name = div,
                subtitle = "${lines.sumOf { it.qty }} unit",
                amountText = rpCompact(rev),
                percentText = pct(p * 100.0),
                progress = p.coerceIn(0f, 1f)
            )
        }

        val scopedForPie = if (selectedDivision == "Semua") allLines
        else allLines.filter { (it.item?.category ?: "Umum") == selectedDivision }
        val pieTotal = scopedForPie.sumOf { it.lineRevenue }.coerceAtLeast(1L)
        val pieSlices = scopedForPie.groupBy { it.item?.groupName ?: "Umum" }
            .entries.sortedByDescending { it.value.sumOf { l -> l.lineRevenue } }
            .map { (grp, lines) ->
                val rev = lines.sumOf { it.lineRevenue }
                val pctVal = rev * 100.0 / pieTotal
                ReportPieSlice(grp, grp, rev.toDouble(), rpCompact(rev), pct(pctVal))
            }

        return breakdowns to pieSlices
    }

    private fun buildStockComposition(
        allItems: List<MasterItemEntity>,
        selectedDivision: String
    ): Pair<List<ReportBreakdownItem>, List<ReportPieSlice>> {
        val physical = allItems.filter { it.itemType != "Jasa" && it.stock > 0 }
        val totalVal = physical.sumOf { it.stock.toLong() * it.cost }.coerceAtLeast(1L)
        val breakdowns = physical.groupBy { it.category }
            .entries.sortedByDescending { it.value.sumOf { i -> i.stock.toLong() * i.cost } }
            .map { (div, list) ->
                val v = list.sumOf { it.stock.toLong() * it.cost }
                val p = v.toFloat() / totalVal
                ReportBreakdownItem(
                    name = div,
                    subtitle = "${list.size} SKU · ${list.sumOf { it.stock }} unit",
                    amountText = rpCompact(v),
                    percentText = pct(p * 100.0),
                    progress = p.coerceIn(0f, 1f)
                )
            }

        val scoped = if (selectedDivision == "Semua") physical else physical.filter { it.category == selectedDivision }
        val pieTotal = scoped.sumOf { it.stock.toLong() * it.cost }.coerceAtLeast(1L)
        val pieSlices = scoped.groupBy { it.groupName }
            .entries.sortedByDescending { it.value.sumOf { i -> i.stock.toLong() * i.cost } }
            .map { (grp, list) ->
                val v = list.sumOf { it.stock.toLong() * it.cost }
                ReportPieSlice(grp, grp, v.toDouble(), rpCompact(v), pct(v * 100.0 / pieTotal))
            }
        return breakdowns to pieSlices
    }

    private fun parseSaleLines(
        sale: SaleEntity,
        itemByName: Map<String, MasterItemEntity>
    ): List<ParsedSaleLine> {
        val rawParts = sale.itemsList
        if (rawParts.isEmpty()) return emptyList()
        val parsedRaw = rawParts.map { entry ->
            val match = Regex("^(\\d+)\\s*x\\s*(.+)$", RegexOption.IGNORE_CASE).find(entry.trim())
            val qty = match?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            val name = match?.groupValues?.getOrNull(2)?.trim() ?: entry.trim()
            val item = itemByName[name.lowercase()]
            Triple(qty, name, item)
        }
        val grossSum = parsedRaw.sumOf { (qty, _, item) -> qty.toLong() * (item?.price ?: 25_000L) }.coerceAtLeast(1L)

        return parsedRaw.map { (qty, name, item) ->
            val unitPrice = item?.price ?: (sale.total / qty.coerceAtLeast(1))
            val unitCost = item?.cost ?: (unitPrice * 75L / 100L)
            val rawGross = qty.toLong() * unitPrice
            val ratio = rawGross.toDouble() / grossSum.toDouble()
            val lineRev = (sale.total * ratio).roundToLong()
            val lineDisc = (sale.discount * ratio).roundToLong()
            ParsedSaleLine(
                sale = sale,
                item = item,
                itemName = item?.name ?: name,
                qty = qty,
                unitPrice = unitPrice,
                unitCost = unitCost,
                lineRevenue = lineRev,
                lineCost = qty.toLong() * unitCost,
                lineDiscount = lineDisc
            )
        }
    }

    private fun computeLastSoldByItem(
        sales: List<SaleEntity>,
        itemByName: Map<String, MasterItemEntity>
    ): Map<String, String> {
        val result = mutableMapOf<String, String>()
        sales.filter { it.status != "Batal" }.forEach { sale ->
            parseSaleLines(sale, itemByName).forEach { line ->
                val id = line.item?.id ?: return@forEach
                val prev = result[id]
                if (prev == null || sale.dateIso > prev) {
                    result[id] = sale.dateIso
                }
            }
        }
        return result
    }

    private fun applySort(
        rows: List<ReportDataRow>,
        sortKey: String,
        desc: Boolean
    ): List<ReportDataRow> {
        val sorted = when (sortKey) {
            "secondary" -> rows.sortedBy { it.sortSecondary }
            "label" -> rows.sortedBy { it.sortLabel.lowercase() }
            else -> rows.sortedBy { it.sortPrimary }
        }
        return if (desc) sorted.reversed() else sorted
    }

    private fun extractHourBucket(sale: SaleEntity): Int {
        val timeMatch = Regex("\\b([01]\\d|2[0-3]):[0-5]\\d\\b").find(sale.notes)
        if (timeMatch != null) {
            return timeMatch.groupValues[1].toIntOrNull() ?: 10
        }
        val num = sale.id.filter(Char::isDigit).takeLast(2).toIntOrNull() ?: 10
        return 8 + (num % 13)
    }

    private fun extractHourLabel(sale: SaleEntity): String {
        val timeMatch = Regex("\\b([01]\\d|2[0-3]:[0-5]\\d)\\b").find(sale.notes)
        if (timeMatch != null) return timeMatch.groupValues[1]
        val h = extractHourBucket(sale)
        return "${h.toString().padStart(2, '0')}:15"
    }

    private fun normalizePaymentCategory(method: String): String = when {
        method.contains("Tunai", true) -> "Tunai"
        method.contains("QRIS", true) -> "QRIS"
        method.contains("Transfer", true) -> "Transfer"
        method.contains("Debit", true) -> "Debit"
        method.contains("Kredit", true) -> "Kredit"
        else -> method
    }

    private fun minStockThreshold(item: MasterItemEntity): Int = item.minStock

    private fun maxStockThreshold(item: MasterItemEntity): Int = item.maxStock

    private fun shiftDays(iso: String, deltaDays: Int): String {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = sdf.parse(iso) ?: return iso
            val cal = Calendar.getInstance().apply {
                time = date
                add(Calendar.DAY_OF_YEAR, deltaDays)
            }
            sdf.format(cal.time)
        } catch (_: Exception) {
            iso
        }
    }

    private fun rp(value: Long): String = FormatUtils.formatRupiah(value)
    private fun rpCompact(value: Long): String = FormatUtils.formatRupiahCompact(value)
    private fun pct(value: Double): String = String.format(idLocale, "%.1f%%", value)
}
