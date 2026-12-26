package com.example.data.api

import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Filter periode terpadu halaman Beranda yang mengendalikan
 * KPI penjualan/transaksi dan ketiga grafik analitik sekaligus.
 */
enum class HomePeriod(
    val label: String,
    val headerLabel: String,
    val compareLabel: String
) {
    TODAY("Hari Ini", "HARI INI", "vs kemarin"),
    YESTERDAY("Kemarin", "KEMARIN", "vs 2 hr lalu"),
    THIS_WEEK("Minggu Ini", "MINGGU INI", "vs minggu lalu"),
    THIS_MONTH("Bulan Ini", "BULAN INI", "vs bulan lalu"),
    THIS_YEAR("Tahunan", "TAHUNAN", "vs tahun lalu"),
    CUSTOM("Custom", "PERIODE PILIHAN", "vs sebelumnya")
}

/**
 * Mode sumbu waktu tetap untuk grafik Tren Penjualan dan Omzet & Laba.
 */
enum class HomeChartAxisMode {
    WEEK_MON_SUN, // Hari Ini, Kemarin, Minggu Ini -> Sen..Min (7 hari minggu berjalan)
    MONTH_W1_W4,  // Bulan Ini -> W1..W4 (4 minggu bulan berjalan)
    YEAR_JAN_DEC, // Tahunan -> Jan..Des (12 bulan tahun berjalan)
    CUSTOM_AUTO   // Custom -> daily / weekly / monthly mengikuti rentang pilihan
}

data class HomeDateWindow(
    val period: HomePeriod,
    // Rentang KPI eksak (tanggal + jam inklusif 00:00:00..23:59:59)
    val fromIso: String,
    val toIso: String,
    val fromQuery: String,
    val toQuery: String,
    val prevFromIso: String,
    val prevToIso: String,
    val prevFromQuery: String,
    val prevToQuery: String,
    // Rentang sumbu grafik (Sen-Min | W1-W4 | Jan-Des | Custom)
    val chartAxisMode: HomeChartAxisMode,
    val chartFromIso: String,
    val chartToIso: String,
    val chartFromQuery: String,
    val chartToQuery: String,
    val chartGranularity: String, // daily | weekly | monthly
    val rangeLabel: String,
    val chartRangeLabel: String,
    val trendSubtitle: String,
    val profitSubtitle: String,
    val groupSubtitle: String
)

data class HomeTrendPoint(
    val label: String,
    val revenue: Long,
    val profit: Long,
    val txCount: Int,
    val isHighlighted: Boolean = false
)

data class HomeGroupSlice(
    val name: String,
    val revenue: Long,
    val profit: Long = 0L,
    val percentage: Float
)

data class RawTrendRow(
    val rawPeriod: String,
    val isoDate: String,
    val yearMonth: String,
    val revenue: Long,
    val profit: Long,
    val txCount: Int
)

data class HomeDashboardSnapshot(
    val window: HomeDateWindow,
    val revenue: Long = 0L,
    val profit: Long = 0L,
    val txCount: Int = 0,
    val paidTxCount: Int? = null,
    val revenueDeltaPct: Double? = null,
    val txDeltaPct: Double? = null,
    val stockValue: Long? = null,
    val lowStockCount: Int? = null,
    val activePoCount: Int? = null,
    val activePoValue: Long? = null,
    val trendPoints: List<HomeTrendPoint> = emptyList(),
    val groupSlices: List<HomeGroupSlice> = emptyList(),
    val isFromServer: Boolean = false,
    val isCachedSnapshot: Boolean = false,
    val cachedAtEpochMs: Long = 0L
) {
    val totalTrendRevenue: Long
        get() = if (trendPoints.isNotEmpty()) trendPoints.sumOf { it.revenue } else revenue

    val totalTrendProfit: Long
        get() = if (trendPoints.isNotEmpty()) trendPoints.sumOf { it.profit } else profit

    val trendMarginPct: Int
        get() = if (totalTrendRevenue > 0L) {
            ((totalTrendProfit.toDouble() / totalTrendRevenue.toDouble()) * 100.0).roundToInt()
        } else 0

    companion object {
        fun empty(
            period: HomePeriod = HomePeriod.TODAY,
            customFromIso: String = "",
            customToIso: String = ""
        ): HomeDashboardSnapshot = HomeDashboardSnapshot(
            window = HomeDashboardParser.resolveDateWindow(period, customFromIso, customToIso),
            isFromServer = false
        )
    }
}

data class ParsedDashboardMetrics(
    val revenue: Long,
    val profit: Long,
    val txCount: Int,
    val paidTxCount: Int?,
    val revenueDeltaPct: Double?,
    val txDeltaPct: Double?,
    val stockValue: Long?,
    val lowStockCount: Int?,
    val activePoCount: Int?,
    val activePoValue: Long?
)

data class ParsedStockSummary(
    val stockValue: Long?,
    val lowStockCount: Int?
)

data class ParsedSalesFallback(
    val revenue: Long,
    val profit: Long,
    val txCount: Int,
    val paidTxCount: Int,
    val dailyRows: List<RawTrendRow>
)

/**
 * Parser tahan-banting untuk seluruh endpoint Beranda (Kasir API Service / Firebird DATA.FDB).
 * - Tidak pernah mengembalikan angka dummy.
 * - Mengirim rentang tanggal inklusif (00:00:00..23:59:59) agar transaksi di hari akhir tidak terpotong.
 * - Memetakan seri waktu secara deterministik ke Sen-Min, W1-W4, dan Jan-Des.
 */
object HomeDashboardParser {
    private val idLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()
    private val isoFmt get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val shortDateFmt get() = SimpleDateFormat("dd MMM", idLocale)
    private val monthShortFmt get() = SimpleDateFormat("MMM", idLocale)

    private val weekDayLabels = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
    private val monthLabels = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

    fun todayIso(): String = isoFmt.format(Calendar.getInstance().time)

    fun resolveDateWindow(
        period: HomePeriod,
        customFromIso: String = "",
        customToIso: String = ""
    ): HomeDateWindow {
        val today = Calendar.getInstance().apply { zeroTime() }
        val fromCal = (today.clone() as Calendar)
        val toCal = (today.clone() as Calendar)

        // 1) Rentang KPI eksak
        when (period) {
            HomePeriod.TODAY -> Unit
            HomePeriod.YESTERDAY -> {
                fromCal.add(Calendar.DAY_OF_YEAR, -1)
                toCal.add(Calendar.DAY_OF_YEAR, -1)
            }
            HomePeriod.THIS_WEEK -> {
                val mon = startOfWeekMonday(today)
                fromCal.timeInMillis = mon.timeInMillis
            }
            HomePeriod.THIS_MONTH -> {
                fromCal.set(Calendar.DAY_OF_MONTH, 1)
            }
            HomePeriod.THIS_YEAR -> {
                fromCal.set(Calendar.MONTH, Calendar.JANUARY)
                fromCal.set(Calendar.DAY_OF_MONTH, 1)
            }
            HomePeriod.CUSTOM -> {
                val parsedFrom = parseIsoToCal(customFromIso)
                val parsedTo = parseIsoToCal(customToIso)
                if (parsedFrom != null && parsedTo != null) {
                    if (parsedFrom.timeInMillis <= parsedTo.timeInMillis) {
                        fromCal.timeInMillis = parsedFrom.timeInMillis
                        toCal.timeInMillis = parsedTo.timeInMillis
                    } else {
                        fromCal.timeInMillis = parsedTo.timeInMillis
                        toCal.timeInMillis = parsedFrom.timeInMillis
                    }
                } else {
                    fromCal.add(Calendar.DAY_OF_YEAR, -6)
                }
            }
        }

        val spanDays = (TimeUnit.MILLISECONDS.toDays(toCal.timeInMillis - fromCal.timeInMillis) + 1L).coerceAtLeast(1L)

        // 2) Rentang periode pembanding (delta %)
        val prevFromCal = (fromCal.clone() as Calendar)
        val prevToCal = (toCal.clone() as Calendar)
        when (period) {
            HomePeriod.TODAY, HomePeriod.YESTERDAY -> {
                prevFromCal.add(Calendar.DAY_OF_YEAR, -1)
                prevToCal.add(Calendar.DAY_OF_YEAR, -1)
            }
            HomePeriod.THIS_WEEK -> {
                prevFromCal.add(Calendar.DAY_OF_YEAR, -7)
                prevToCal.add(Calendar.DAY_OF_YEAR, -7)
            }
            HomePeriod.THIS_MONTH -> {
                prevFromCal.add(Calendar.MONTH, -1)
                prevToCal.add(Calendar.MONTH, -1)
            }
            HomePeriod.THIS_YEAR -> {
                prevFromCal.add(Calendar.YEAR, -1)
                prevToCal.add(Calendar.YEAR, -1)
            }
            HomePeriod.CUSTOM -> {
                prevFromCal.add(Calendar.DAY_OF_YEAR, -spanDays.toInt())
                prevToCal.add(Calendar.DAY_OF_YEAR, -spanDays.toInt())
            }
        }

        // 3) Rentang sumbu grafik (seragam untuk Tren Penjualan dan Omzet & Laba)
        val chartAxisMode: HomeChartAxisMode
        val chartFromCal = (today.clone() as Calendar)
        val chartToCal = (today.clone() as Calendar)
        val chartGranularity: String

        when (period) {
            HomePeriod.TODAY, HomePeriod.YESTERDAY, HomePeriod.THIS_WEEK -> {
                chartAxisMode = HomeChartAxisMode.WEEK_MON_SUN
                val mon = startOfWeekMonday(today)
                val sun = (mon.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 6) }
                chartFromCal.timeInMillis = mon.timeInMillis
                chartToCal.timeInMillis = sun.timeInMillis
                chartGranularity = "daily"
            }
            HomePeriod.THIS_MONTH -> {
                chartAxisMode = HomeChartAxisMode.MONTH_W1_W4
                chartFromCal.set(Calendar.DAY_OF_MONTH, 1)
                chartToCal.set(Calendar.DAY_OF_MONTH, chartToCal.getActualMaximum(Calendar.DAY_OF_MONTH))
                chartGranularity = "daily" // ambil harian bulan ini lalu agregasi deterministik ke W1..W4
            }
            HomePeriod.THIS_YEAR -> {
                chartAxisMode = HomeChartAxisMode.YEAR_JAN_DEC
                chartFromCal.set(Calendar.MONTH, Calendar.JANUARY)
                chartFromCal.set(Calendar.DAY_OF_MONTH, 1)
                chartToCal.set(Calendar.MONTH, Calendar.DECEMBER)
                chartToCal.set(Calendar.DAY_OF_MONTH, 31)
                chartGranularity = "monthly"
            }
            HomePeriod.CUSTOM -> {
                chartAxisMode = HomeChartAxisMode.CUSTOM_AUTO
                chartFromCal.timeInMillis = fromCal.timeInMillis
                chartToCal.timeInMillis = toCal.timeInMillis
                chartGranularity = when {
                    spanDays > 120L -> "monthly"
                    spanDays > 31L -> "weekly"
                    else -> "daily"
                }
            }
        }

        val fromIso = isoFmt.format(fromCal.time)
        val toIso = isoFmt.format(toCal.time)
        val prevFromIso = isoFmt.format(prevFromCal.time)
        val prevToIso = isoFmt.format(prevToCal.time)
        val chartFromIso = isoFmt.format(chartFromCal.time)
        val chartToIso = isoFmt.format(chartToCal.time)

        val rangeLabel = if (fromIso == toIso) {
            shortDateFmt.format(fromCal.time)
        } else {
            "${shortDateFmt.format(fromCal.time)} – ${shortDateFmt.format(toCal.time)}"
        }

        val chartRangeLabel = "${shortDateFmt.format(chartFromCal.time)} – ${shortDateFmt.format(chartToCal.time)}"

        val trendSubtitle = when (chartAxisMode) {
            HomeChartAxisMode.WEEK_MON_SUN -> "Minggu Ini (Sen–Min) • $chartRangeLabel"
            HomeChartAxisMode.MONTH_W1_W4 -> "Bulan Ini (W1–W4) • ${monthShortFmt.format(today.time)} ${today.get(Calendar.YEAR)}"
            HomeChartAxisMode.YEAR_JAN_DEC -> "Tahunan (Jan–Des) • ${today.get(Calendar.YEAR)}"
            HomeChartAxisMode.CUSTOM_AUTO -> "Periode Pilihan • $rangeLabel"
        }

        val profitSubtitle = when (chartAxisMode) {
            HomeChartAxisMode.WEEK_MON_SUN -> "Satuan Rp • Minggu Ini (Sen–Min)"
            HomeChartAxisMode.MONTH_W1_W4 -> "Satuan Rp • Bulan Ini (W1–W4)"
            HomeChartAxisMode.YEAR_JAN_DEC -> "Satuan Rp • Tahunan (Jan–Des)"
            HomeChartAxisMode.CUSTOM_AUTO -> "Satuan Rp • $rangeLabel"
        }

        return HomeDateWindow(
            period = period,
            fromIso = fromIso,
            toIso = toIso,
            fromQuery = "${fromIso}T00:00:00",
            toQuery = "${toIso}T23:59:59",
            prevFromIso = prevFromIso,
            prevToIso = prevToIso,
            prevFromQuery = "${prevFromIso}T00:00:00",
            prevToQuery = "${prevToIso}T23:59:59",
            chartAxisMode = chartAxisMode,
            chartFromIso = chartFromIso,
            chartToIso = chartToIso,
            chartFromQuery = "${chartFromIso}T00:00:00",
            chartToQuery = "${chartToIso}T23:59:59",
            chartGranularity = chartGranularity,
            rangeLabel = rangeLabel,
            chartRangeLabel = chartRangeLabel,
            trendSubtitle = trendSubtitle,
            profitSubtitle = profitSubtitle,
            groupSubtitle = "7 Kelompok Teratas + Lainnya • $rangeLabel"
        )
    }

    /**
     * Mem-parse /api/reports/dashboard tanpa membuang sibling section (summary/sales/inventory/purchasing).
     */
    fun parseDashboardSummary(rawJson: String): ParsedDashboardMetrics? {
        val rootObj = FlexibleJson.parseRoot(rawJson) as? JSONObject ?: return null
        val top = JsonNode(rootObj)
        // Unwrap envelope tipis { data: { ... } } atau { result: { ... } } saja
        val root = top.obj("data", "result", "dashboard") ?: top

        val summary = root.obj("summary", "kpi", "totals", "overview")
        val salesNode = root.obj("sales", "penjualan", "pos", "profitLoss")
        val invNode = root.obj("inventory", "stock", "stok", "persediaan")
        val poNode = root.obj("purchasing", "pembelian", "orders", "po")

        val salesCandidates = listOfNotNull(summary, salesNode, root)
        val invCandidates = listOfNotNull(invNode, summary, root)
        val poCandidates = listOfNotNull(poNode, summary, root)

        val revenue = firstLong(
            salesCandidates,
            "totalOmzet", "omzetBersih", "omzet", "totalPenjualan", "penjualan",
            "totalSales", "netSales", "netRevenue", "revenue", "salesTotal",
            "omzetHariIni", "salesToday", "totalRevenue", "grandTotal", "totalJual", "total"
        ) ?: 0L

        val hpp = firstLong(
            salesCandidates,
            "totalHpp", "hpp", "totalModal", "modal", "cogs", "costOfGoodsSold"
        ) ?: 0L

        val rawProfit = firstLong(
            salesCandidates,
            "totalLaba", "labaBersih", "labaKotor", "laba", "netProfit", "grossProfit",
            "profit", "keuntungan", "marginRp"
        )
        val profit = rawProfit ?: if (revenue > 0L && hpp > 0L) (revenue - hpp) else 0L

        val txCount = firstInt(
            salesCandidates,
            "totalTransaksi", "jmlTrans", "jumlahTransaksi", "transactionCount",
            "txCount", "totalStruk", "strukCount", "notaCount", "totalNota",
            "transaksi", "salesCount", "count"
        ) ?: 0

        val paidTxCount = firstInt(
            salesCandidates,
            "transaksiLunas", "lunasCount", "paidCount", "paidTransactions", "jmlLunas"
        )

        val revenueDeltaPct = firstDouble(
            salesCandidates,
            "omzetGrowthPct", "revenueGrowthPct", "salesGrowthPct", "growthPct", "omzetDeltaPct"
        )

        val txDeltaPct = firstDouble(
            salesCandidates,
            "txGrowthPct", "transactionGrowthPct", "transaksiGrowthPct", "txDeltaPct"
        )

        val stockValue = firstLong(
            invCandidates,
            "totalNilaiStok", "nilaiStok", "stockValue", "totalStockValue",
            "totalNilaiModal", "nilaiModal", "inventoryValue", "assetValue", "totalAsset"
        )

        val lowStockCount = firstInt(
            invCandidates,
            "stokMenipis", "lowStockCount", "jmlMenipis", "menipis", "lowStock", "lowStockItems"
        )

        val activePoCount = firstInt(
            poCandidates,
            "poAktifCount", "activePoCount", "pendingPoCount", "poAktif", "poMenunggu",
            "openPoCount", "jmlPoAktif", "pendingOrders"
        )

        val activePoValue = firstLong(
            poCandidates,
            "poAktifTotal", "activePoValue", "pendingPoValue", "totalPoAktif",
            "nilaiPoAktif", "openPoTotal", "pendingOrdersTotal"
        )

        return ParsedDashboardMetrics(
            revenue = revenue.coerceAtLeast(0L),
            profit = profit,
            txCount = txCount.coerceAtLeast(0),
            paidTxCount = paidTxCount?.coerceAtLeast(0),
            revenueDeltaPct = revenueDeltaPct,
            txDeltaPct = txDeltaPct,
            stockValue = stockValue?.coerceAtLeast(0L),
            lowStockCount = lowStockCount?.coerceAtLeast(0),
            activePoCount = activePoCount?.coerceAtLeast(0),
            activePoValue = activePoValue?.coerceAtLeast(0L)
        )
    }

    /**
     * Fallback parser dari /api/reports/profit-loss untuk memulihkan omzet, laba, dan baris harian.
     */
    fun parseProfitLossFallback(rawJson: String): ParsedSalesFallback? {
        val rootObj = FlexibleJson.parseRoot(rawJson) as? JSONObject
        val top = rootObj?.let { JsonNode(it) }
        val root = top?.obj("data", "result") ?: top
        val summary = root?.obj("summary", "totals", "kpi") ?: root

        var rev = summary?.let {
            firstLong(
                listOfNotNull(summary, root),
                "totalOmzet", "omzetBersih", "omzet", "totalPenjualan", "penjualan", "netSales", "revenue", "totalJual"
            )
        } ?: 0L
        var hpp = summary?.let {
            firstLong(listOfNotNull(summary, root), "totalHpp", "hpp", "totalModal", "modal", "cogs")
        } ?: 0L
        var profit = summary?.let {
            firstLong(listOfNotNull(summary, root), "totalLaba", "labaBersih", "labaKotor", "laba", "netProfit", "grossProfit", "profit")
        }
        var tx = summary?.let {
            firstInt(listOfNotNull(summary, root), "totalTransaksi", "jmlTrans", "jumlahTransaksi", "transactionCount", "txCount", "totalStruk")
        } ?: 0

        val rows = FlexibleJson.extractArray(rawJson, "items", "rows", "data", "details")
        val dailyRows = mutableListOf<RawTrendRow>()
        if (rows.isNotEmpty()) {
            var rowRevSum = 0L
            var rowProfitSum = 0L
            var rowTxSum = 0
            rows.forEach { n ->
                val r = n.lng("omzet", "omzetBersih", "totalOmzet", "totalJual", "penjualan", "revenue", "total", default = 0L).coerceAtLeast(0L)
                val h = n.lng("hpp", "totalHpp", "modal", "totalModal", default = 0L).coerceAtLeast(0L)
                val p = if (n.hasAny("laba", "labaKotor", "labaBersih", "profit", "grossProfit", "netProfit")) {
                    n.lng("laba", "labaKotor", "labaBersih", "profit", "grossProfit", "netProfit", default = 0L)
                } else if (r > 0L && h > 0L) {
                    r - h
                } else 0L
                val t = n.int("jmlTrans", "jumlahTransaksi", "totalTransaksi", "transaksi", "txCount", "count", default = 0).coerceAtLeast(0)
                rowRevSum += r
                rowProfitSum += p
                rowTxSum += t

                val rawDate = n.str("tanggal", "tgl", "periode", "period", "date", "bulan", default = "")
                val iso = FlexibleJson.normalizeIsoDate(rawDate)
                val ym = extractYearMonth(rawDate, iso)
                if (iso.isNotBlank() || ym.isNotBlank()) {
                    dailyRows += RawTrendRow(rawDate, iso, ym, r, p, t)
                }
            }
            if (rev <= 0L) rev = rowRevSum
            if (profit == null) profit = if (rowProfitSum != 0L) rowProfitSum else if (rev > 0L && hpp > 0L) (rev - hpp) else 0L
            if (tx <= 0) tx = if (rowTxSum > 0) rowTxSum else 0
        }

        val finalProfit = profit ?: if (rev > 0L && hpp > 0L) (rev - hpp) else 0L
        if (rev <= 0L && finalProfit == 0L && tx <= 0 && dailyRows.isEmpty()) return null
        return ParsedSalesFallback(
            revenue = rev.coerceAtLeast(0L),
            profit = finalProfit,
            txCount = tx.coerceAtLeast(0),
            paidTxCount = 0,
            dailyRows = dailyRows
        )
    }

    /**
     * Fallback parser dari /api/pos/sales agar omzet, jumlah struk, dan seri harian
     * tetap akurat walau /api/reports/dashboard belum mengembalikan field baku.
     */
    fun parsePosSalesFallback(rawJson: String, fromIso: String, toIso: String): ParsedSalesFallback? {
        val rows = FlexibleJson.extractArray(rawJson, "items", "sales", "rows", "data")
        if (rows.isEmpty()) return null

        var totalRev = 0L
        var totalProfit = 0L
        var txCount = 0
        var paidCount = 0
        val dailyMap = linkedMapOf<String, Triple<Long, Long, Int>>() // iso -> (rev, profit, tx)

        rows.forEach { n ->
            val status = n.str("status", "statusBayar", "ketStatus", default = "").lowercase(Locale.US)
            if (status.contains("batal") || status.contains("void") || status.contains("cancel")) return@forEach

            val rawDate = n.str("tanggal", "tgl", "tglTrans", "date", "createdAt", default = "")
            val iso = FlexibleJson.normalizeIsoDate(rawDate)
            if (iso.isNotBlank() && fromIso.isNotBlank() && toIso.isNotBlank()) {
                if (iso < fromIso || iso > toIso) return@forEach
            }

            val rev = n.lng(
                "total", "grandTotal", "netTotal", "totalNet", "totalJual", "omzet", "nilai", "subtotal",
                default = 0L
            ).coerceAtLeast(0L)
            val hpp = n.lng("hpp", "totalHpp", "modal", "totalModal", default = 0L).coerceAtLeast(0L)
            val profit = if (n.hasAny("laba", "labaKotor", "labaBersih", "profit", "margin")) {
                n.lng("laba", "labaKotor", "labaBersih", "profit", "margin", default = 0L)
            } else if (rev > 0L && hpp > 0L) {
                rev - hpp
            } else 0L

            val sisa = n.lng("sisa", "sisaPiutang", "remainingBalance", "piutang", default = 0L)
            val isPaid = status.contains("lunas") || status.contains("paid") || (sisa <= 0L && !status.contains("kredit"))

            totalRev += rev
            totalProfit += profit
            txCount += 1
            if (isPaid) paidCount += 1

            if (iso.isNotBlank()) {
                val cur = dailyMap[iso] ?: Triple(0L, 0L, 0)
                dailyMap[iso] = Triple(cur.first + rev, cur.second + profit, cur.third + 1)
            }
        }

        if (txCount == 0 && totalRev == 0L) return null
        val dailyRows = dailyMap.entries.map { (iso, agg) ->
            RawTrendRow(
                rawPeriod = iso,
                isoDate = iso,
                yearMonth = iso.take(7),
                revenue = agg.first,
                profit = agg.second,
                txCount = agg.third
            )
        }
        return ParsedSalesFallback(
            revenue = totalRev,
            profit = totalProfit,
            txCount = txCount,
            paidTxCount = paidCount,
            dailyRows = dailyRows
        )
    }

    fun parseStockSummary(itemsSummaryJson: String?, stockValuationJson: String?): ParsedStockSummary? {
        var stockValue: Long? = null
        var lowStockCount: Int? = null

        if (!itemsSummaryJson.isNullOrBlank()) {
            val rootObj = FlexibleJson.parseRoot(itemsSummaryJson) as? JSONObject
            if (rootObj != null) {
                val top = JsonNode(rootObj)
                val root = top.obj("data", "result") ?: top
                val inner = root.obj("summary", "totals") ?: root
                stockValue = firstLong(
                    listOf(inner, root),
                    "totalNilaiStok", "nilaiStok", "stockValue", "totalStockValue",
                    "totalNilaiModal", "nilaiModal", "totalHpp", "totalAsset", "totalCost", "totalModal"
                )
                lowStockCount = firstInt(
                    listOf(inner, root),
                    "stokMenipis", "lowStockCount", "lowStock", "menipis", "jmlMenipis", "low"
                )
            }
        }

        if (stockValue == null && !stockValuationJson.isNullOrBlank()) {
            val rootObj = FlexibleJson.parseRoot(stockValuationJson) as? JSONObject
            val top = rootObj?.let { JsonNode(it) }
            val root = top?.obj("data", "result") ?: top
            val summary = root?.obj("summary", "totals", "kpi") ?: root
            if (summary != null) {
                stockValue = firstLong(
                    listOfNotNull(summary, root),
                    "totalNilaiModal", "totalNilaiStok", "nilaiStok", "totalModal", "totalCost", "totalValue", "total"
                )
            }
            if (stockValue == null) {
                val rows = FlexibleJson.extractArray(stockValuationJson, "items", "rows", "data")
                if (rows.isNotEmpty()) {
                    stockValue = rows.sumOf { n ->
                        val direct = n.lng("nilaiModal", "nilaiStok", "hpp", "modal", "totalModal", default = 0L)
                        if (direct > 0L) direct else {
                            val qty = n.lng("stok", "stock", "qty", default = 0L).coerceAtLeast(0L)
                            val cost = n.lng("hargaBeli", "hpp", "cost", "modal", default = 0L).coerceAtLeast(0L)
                            qty * cost
                        }
                    }
                }
            }
        }

        return if (stockValue != null || lowStockCount != null) {
            ParsedStockSummary(
                stockValue = stockValue?.coerceAtLeast(0L),
                lowStockCount = lowStockCount?.coerceAtLeast(0)
            )
        } else null
    }

    /**
     * Menghitung PO aktif (belum diterima) dari /api/purchasing/receipts apabila /dashboard belum menyediakan.
     */
    fun parseActivePosFromReceipts(rawJson: String): Pair<Int, Long>? {
        val meta = KasirDtoMappers.parsePurchasingMeta(rawJson)
        if (meta != null) {
            return meta.poCount to meta.poTotal
        }

        val rows = FlexibleJson.extractArray(rawJson, "items", "receipts", "orders", "rows", "data")
        if (rows.isEmpty()) return null

        var activeCount = 0
        var activeTotal = 0L
        rows.forEach { n ->
            val hasStatusBeli = n.hasAny("statusBeli")
            val isNullStatusBeli = !hasStatusBeli &&
                (n.raw.has("STATUS_BELI") || n.raw.has("status_beli") || n.raw.has("statusBeli"))
            val isPendingByFlag = when {
                hasStatusBeli -> n.int("statusBeli", default = 0) == 0
                isNullStatusBeli -> true
                else -> false
            }

            val statusRaw = n.str("status", "statusPo", "statusTerima", "jenis", "tipe", default = "").trim().lowercase(Locale.US)
            val isReceived = (hasStatusBeli && n.int("statusBeli", default = 0) == 1) ||
                statusRaw.contains("diterima") ||
                statusRaw.contains("received") ||
                statusRaw.contains("selesai") ||
                statusRaw.contains("done") ||
                statusRaw.contains("grn") ||
                statusRaw.contains("batal") ||
                statusRaw.contains("cancel")
            val isExplicitActivePo = isPendingByFlag ||
                statusRaw.contains("menunggu") ||
                statusRaw.contains("pending") ||
                statusRaw.contains("order") ||
                statusRaw == "po" ||
                statusRaw.contains("diproses") ||
                statusRaw.contains("dikirim") ||
                statusRaw.contains("open") ||
                statusRaw.contains("draft") ||
                (n.hasAny("isOrder", "isPo") && n.bool("isOrder", "isPo"))

            if (isExplicitActivePo && !isReceived) {
                activeCount += 1
                activeTotal += n.lng("totalTrans", "total", "grandTotal", "totalBeli", "nilai", "subtotal", default = 0L).coerceAtLeast(0L)
            }
        }
        return activeCount to activeTotal
    }

    fun parseRawTrendRows(rawJson: String): List<RawTrendRow> {
        val rows = FlexibleJson.extractArray(
            rawJson,
            "trends", "points", "series", "items", "rows", "data"
        )
        if (rows.isEmpty()) return emptyList()

        return rows.map { n ->
            val rawPeriod = n.str(
                "periode", "period", "tanggal", "tgl", "date", "bulan", "month", "label", "name",
                default = ""
            )
            val revenue = n.lng(
                "omzet", "omzetBersih", "totalOmzet", "totalJual", "penjualan",
                "totalSales", "revenue", "sales", "total", "nilai",
                default = 0L
            ).coerceAtLeast(0L)
            val hpp = n.lng("hpp", "totalHpp", "modal", "totalModal", "cogs", default = 0L).coerceAtLeast(0L)
            val profit = if (n.hasAny("laba", "labaBersih", "labaKotor", "profit", "grossProfit", "netProfit", "margin")) {
                n.lng("laba", "labaBersih", "labaKotor", "profit", "grossProfit", "netProfit", "margin", default = 0L)
            } else if (revenue > 0L && hpp > 0L) {
                revenue - hpp
            } else 0L
            val txCount = n.int(
                "jmlTrans", "jumlahTransaksi", "totalTransaksi", "transaksi",
                "transactionCount", "txCount", "count", "struk", "nota",
                default = 0
            ).coerceAtLeast(0)

            val iso = FlexibleJson.normalizeIsoDate(rawPeriod)
            val ym = extractYearMonth(rawPeriod, iso)
            RawTrendRow(
                rawPeriod = rawPeriod,
                isoDate = iso,
                yearMonth = ym,
                revenue = revenue,
                profit = profit,
                txCount = txCount
            )
        }
    }

    /**
     * Memetakan raw rows ke sumbu waktu tetap yang diminta user:
     * - WEEK_MON_SUN: selalu 7 slot (Sen, Sel, Rab, Kam, Jum, Sab, Min)
     * - MONTH_W1_W4 : selalu 4 slot (W1, W2, W3, W4)
     * - YEAR_JAN_DEC: selalu 12 slot (Jan..Des)
     * - CUSTOM_AUTO : mengikuti rentang pilihan
     */
    fun buildFixedChartSeries(
        rawRows: List<RawTrendRow>,
        window: HomeDateWindow
    ): List<HomeTrendPoint> {
        val today = Calendar.getInstance().apply { zeroTime() }

        return when (window.chartAxisMode) {
            HomeChartAxisMode.WEEK_MON_SUN -> {
                val mon = parseIsoToCal(window.chartFromIso) ?: startOfWeekMonday(today)
                val highlightIso = if (window.period == HomePeriod.YESTERDAY) window.fromIso else todayIso()
                val byIso = mutableMapOf<String, Triple<Long, Long, Int>>()
                rawRows.forEach { row ->
                    if (row.isoDate.isNotBlank()) {
                        val cur = byIso[row.isoDate] ?: Triple(0L, 0L, 0)
                        byIso[row.isoDate] = Triple(cur.first + row.revenue, cur.second + row.profit, cur.third + row.txCount)
                    }
                }
                (0..6).map { offset ->
                    val c = (mon.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
                    val iso = isoFmt.format(c.time)
                    val agg = byIso[iso] ?: Triple(0L, 0L, 0)
                    HomeTrendPoint(
                        label = weekDayLabels[offset],
                        revenue = agg.first,
                        profit = agg.second,
                        txCount = agg.third,
                        isHighlighted = iso == highlightIso
                    )
                }
            }

            HomeChartAxisMode.MONTH_W1_W4 -> {
                val targetYearMonth = window.chartFromIso.take(7)
                val revBuckets = LongArray(4)
                val profitBuckets = LongArray(4)
                val txBuckets = IntArray(4)

                rawRows.forEachIndexed { idx, row ->
                    val weekIdx = when {
                        row.isoDate.startsWith(targetYearMonth) -> {
                            val day = row.isoDate.substring(8, 10).toIntOrNull() ?: 1
                            when {
                                day <= 7 -> 0
                                day <= 14 -> 1
                                day <= 21 -> 2
                                else -> 3
                            }
                        }
                        else -> {
                            val weekMatch = Regex("(?i)w\\s*([1-4])").find(row.rawPeriod)
                            when {
                                weekMatch != null -> (weekMatch.groupValues[1].toIntOrNull()?.minus(1) ?: 0).coerceIn(0, 3)
                                rawRows.size in 1..4 && row.isoDate.isBlank() -> idx.coerceIn(0, 3)
                                else -> -1
                            }
                        }
                    }
                    if (weekIdx in 0..3) {
                        revBuckets[weekIdx] += row.revenue
                        profitBuckets[weekIdx] += row.profit
                        txBuckets[weekIdx] += row.txCount
                    }
                }

                val todayDay = today.get(Calendar.DAY_OF_MONTH)
                val activeWeek = when {
                    todayDay <= 7 -> 0
                    todayDay <= 14 -> 1
                    todayDay <= 21 -> 2
                    else -> 3
                }
                (0..3).map { w ->
                    HomeTrendPoint(
                        label = "W${w + 1}",
                        revenue = revBuckets[w],
                        profit = profitBuckets[w],
                        txCount = txBuckets[w],
                        isHighlighted = w == activeWeek
                    )
                }
            }

            HomeChartAxisMode.YEAR_JAN_DEC -> {
                val targetYear = window.chartFromIso.take(4)
                val revBuckets = LongArray(12)
                val profitBuckets = LongArray(12)
                val txBuckets = IntArray(12)

                rawRows.forEach { row ->
                    val monthIdx = when {
                        row.yearMonth.startsWith("$targetYear-") -> {
                            (row.yearMonth.substring(5, 7).toIntOrNull()?.minus(1)) ?: -1
                        }
                        row.isoDate.startsWith("$targetYear-") -> {
                            (row.isoDate.substring(5, 7).toIntOrNull()?.minus(1)) ?: -1
                        }
                        else -> parseIndonesianMonthIndex(row.rawPeriod)
                    }
                    if (monthIdx in 0..11) {
                        revBuckets[monthIdx] += row.revenue
                        profitBuckets[monthIdx] += row.profit
                        txBuckets[monthIdx] += row.txCount
                    }
                }

                val currentMonthIdx = today.get(Calendar.MONTH).coerceIn(0, 11)
                (0..11).map { m ->
                    HomeTrendPoint(
                        label = monthLabels[m],
                        revenue = revBuckets[m],
                        profit = profitBuckets[m],
                        txCount = txBuckets[m],
                        isHighlighted = m == currentMonthIdx
                    )
                }
            }

            HomeChartAxisMode.CUSTOM_AUTO -> {
                if (rawRows.isEmpty()) return emptyList()
                rawRows.mapIndexed { idx, row ->
                    HomeTrendPoint(
                        label = formatCustomLabel(row, window.chartGranularity, idx),
                        revenue = row.revenue,
                        profit = row.profit,
                        txCount = row.txCount,
                        isHighlighted = idx == rawRows.lastIndex
                    )
                }
            }
        }
    }

    /**
     * Mem-parse Penjualan per Kelompok (maks 7 kelompok teratas + 1 irisan Lainnya).
     */
    fun parseGroupSlices(
        rawJson: String,
        maxGroups: Int = 7,
        lookups: MasterLookupRegistry = MasterLookupStore.current
    ): List<HomeGroupSlice> {
        val rows = FlexibleJson.extractArray(rawJson, "groups", "kelompok", "divisions", "categories", "items", "rows", "data")
        if (rows.isEmpty()) return emptyList()

        val rawItems = rows.mapNotNull { n ->
            val rawName = n.str(
                "namaKelompok", "kelompok", "groupName", "namaGroup", "group",
                "nama", "label", "namaDivisi", "divisi", "kategori",
                default = ""
            )
            val resolvedGroup = lookups.resolveGroupName(rawName, fallback = "")
            val name = when {
                resolvedGroup.isNotBlank() && !resolvedGroup.equals(rawName.trim(), ignoreCase = true) -> resolvedGroup
                rawName.isNotBlank() -> lookups.resolveDivisionName(rawName, fallback = rawName.trim())
                else -> "Tanpa Kelompok"
            }
            val rev = n.lng(
                "omzet", "omzetBersih", "totalOmzet", "totalJual", "penjualan",
                "netRevenue", "revenue", "total", "nilai",
                default = 0L
            ).coerceAtLeast(0L)
            val hpp = n.lng("hpp", "totalHpp", "modal", "totalModal", default = 0L).coerceAtLeast(0L)
            val profit = if (n.hasAny("laba", "labaBersih", "labaKotor", "profit")) {
                n.lng("laba", "labaBersih", "labaKotor", "profit", default = 0L)
            } else if (rev > 0L && hpp > 0L) (rev - hpp) else 0L

            if (rev <= 0L) null else Triple(name, rev, profit)
        }
        return consolidateTopGroups(rawItems, maxGroups)
    }

    /**
     * Fallback agregasi Penjualan per Kelompok dari /api/reports/sales-by-product
     * dengan bantuan lookup MasterItemEntity (kodeBarang -> groupName) bila baris produk
     * tidak menyertakan kolom kelompok.
     */
    fun aggregateGroupSlicesFromProducts(
        rawJson: String,
        itemGroupByCode: Map<String, String>,
        maxGroups: Int = 7,
        lookups: MasterLookupRegistry = MasterLookupStore.current
    ): List<HomeGroupSlice> {
        val rows = FlexibleJson.extractArray(rawJson, "items", "products", "rows", "data")
        if (rows.isEmpty()) return emptyList()

        val grouped = linkedMapOf<String, Pair<Long, Long>>() // groupName -> (rev, profit)
        rows.forEach { n ->
            val rev = n.lng(
                "omzet", "omzetBersih", "totalOmzet", "totalJual", "penjualan",
                "netRevenue", "revenue", "total", "nilai",
                default = 0L
            ).coerceAtLeast(0L)
            if (rev <= 0L) return@forEach

            val hpp = n.lng("hpp", "totalHpp", "modal", "totalModal", default = 0L).coerceAtLeast(0L)
            val profit = if (n.hasAny("laba", "labaBersih", "labaKotor", "profit")) {
                n.lng("laba", "labaBersih", "labaKotor", "profit", default = 0L)
            } else if (hpp > 0L) (rev - hpp) else 0L

            val code = n.str("kodeBarang", "kode", "plu", "sku", "id", default = "").trim()
            val groupFromRow = n.str("namaKelompok", "kelompok", "groupName", "namaGroup", default = "").trim()
            val rawGroup = groupFromRow.ifBlank {
                itemGroupByCode[code]?.takeIf { it.isNotBlank() }
                    ?: itemGroupByCode[code.uppercase(Locale.US)]?.takeIf { it.isNotBlank() }
                    ?: n.str("namaDivisi", "divisi", "kategori", default = "").trim()
            }
            val groupName = if (rawGroup.isBlank()) {
                "Tanpa Kelompok"
            } else {
                val asGroup = lookups.resolveGroupName(rawGroup, fallback = "")
                if (asGroup.isNotBlank() && !asGroup.equals(rawGroup, ignoreCase = true)) {
                    asGroup
                } else {
                    lookups.resolveDivisionName(rawGroup, fallback = rawGroup)
                }
            }

            val cur = grouped[groupName] ?: (0L to 0L)
            grouped[groupName] = (cur.first + rev) to (cur.second + profit)
        }

        val list = grouped.entries.map { Triple(it.key, it.value.first, it.value.second) }
        return consolidateTopGroups(list, maxGroups)
    }

    private fun consolidateTopGroups(
        rawItems: List<Triple<String, Long, Long>>,
        maxGroups: Int
    ): List<HomeGroupSlice> {
        if (rawItems.isEmpty()) return emptyList()
        // Gabungkan nama kelompok yang identik (case-insensitive)
        val merged = linkedMapOf<String, Triple<String, Long, Long>>()
        rawItems.forEach { (name, rev, profit) ->
            val key = name.trim().lowercase(Locale.US)
            val cur = merged[key]
            if (cur == null) {
                merged[key] = Triple(name.trim(), rev, profit)
            } else {
                merged[key] = Triple(cur.first, cur.second + rev, cur.third + profit)
            }
        }

        val sorted = merged.values.filter { it.second > 0L }.sortedByDescending { it.second }
        val grandTotal = sorted.sumOf { it.second }
        if (grandTotal <= 0L) return emptyList()

        val finalEntries = if (sorted.size <= maxGroups) {
            sorted
        } else {
            val top = sorted.take(maxGroups)
            val restRev = sorted.drop(maxGroups).sumOf { it.second }
            val restProfit = sorted.drop(maxGroups).sumOf { it.third }
            if (restRev > 0L) top + Triple("Lainnya", restRev, restProfit) else top
        }

        return finalEntries.map { (name, rev, profit) ->
            val pct = ((rev.toDouble() / grandTotal.toDouble()) * 100.0).toFloat()
            HomeGroupSlice(name = name, revenue = rev, profit = profit, percentage = pct)
        }
    }

    fun computeDeltaPct(current: Long, previous: Long): Double? {
        if (previous <= 0L && current <= 0L) return 0.0
        if (previous <= 0L) return null
        return ((current - previous).toDouble() / previous.toDouble()) * 100.0
    }

    fun formatDeltaText(deltaPct: Double?): String {
        if (deltaPct == null) return "—"
        if (abs(deltaPct) < 0.05) return "0%"
        val arrow = if (deltaPct > 0.0) "▲" else "▼"
        val rounded = abs(deltaPct)
        val formatted = if (rounded >= 10.0) {
            "${rounded.roundToInt()}%"
        } else {
            String.format(idLocale, "%.1f%%", rounded)
        }
        return "$arrow $formatted"
    }

    private fun formatCustomLabel(row: RawTrendRow, granularity: String, index: Int): String {
        if (row.yearMonth.isNotBlank() && granularity == "monthly") {
            val m = row.yearMonth.substring(5, 7).toIntOrNull()
            if (m != null && m in 1..12) return monthLabels[m - 1]
        }
        if (row.isoDate.isNotBlank()) {
            val cal = parseIsoToCal(row.isoDate)
            if (cal != null) {
                return when (granularity) {
                    "monthly" -> monthLabels[cal.get(Calendar.MONTH).coerceIn(0, 11)]
                    "weekly" -> "${cal.get(Calendar.DAY_OF_MONTH)}/${cal.get(Calendar.MONTH) + 1}"
                    else -> "${cal.get(Calendar.DAY_OF_MONTH)} ${monthLabels[cal.get(Calendar.MONTH).coerceIn(0, 11)]}"
                }
            }
        }
        return row.rawPeriod.trim().take(7).ifBlank { "#${index + 1}" }
    }

    private fun extractYearMonth(raw: String, iso: String): String {
        if (iso.length >= 7) return iso.take(7)
        val match = Regex("(\\d{4})-(\\d{2})").find(raw.trim())
        return match?.value.orEmpty()
    }

    private fun parseIndonesianMonthIndex(raw: String): Int {
        val lower = raw.trim().lowercase(Locale.US)
        return when {
            lower.startsWith("jan") -> 0
            lower.startsWith("feb") -> 1
            lower.startsWith("mar") -> 2
            lower.startsWith("apr") -> 3
            lower.startsWith("mei") || lower.startsWith("may") -> 4
            lower.startsWith("jun") -> 5
            lower.startsWith("jul") -> 6
            lower.startsWith("agu") || lower.startsWith("aug") -> 7
            lower.startsWith("sep") -> 8
            lower.startsWith("okt") || lower.startsWith("oct") -> 9
            lower.startsWith("nov") -> 10
            lower.startsWith("des") || lower.startsWith("dec") -> 11
            else -> -1
        }
    }

    private fun startOfWeekMonday(ref: Calendar): Calendar {
        val c = (ref.clone() as Calendar).apply { zeroTime() }
        val dow = c.get(Calendar.DAY_OF_WEEK)
        val diffToMon = if (dow == Calendar.SUNDAY) 6 else dow - Calendar.MONDAY
        c.add(Calendar.DAY_OF_YEAR, -diffToMon)
        return c
    }

    private fun firstLong(nodes: List<JsonNode>, vararg aliases: String): Long? {
        for (node in nodes) {
            if (node.hasAny(*aliases)) return node.lng(*aliases, default = 0L)
        }
        return null
    }

    private fun firstInt(nodes: List<JsonNode>, vararg aliases: String): Int? {
        for (node in nodes) {
            if (node.hasAny(*aliases)) return node.int(*aliases, default = 0)
        }
        return null
    }

    private fun firstDouble(nodes: List<JsonNode>, vararg aliases: String): Double? {
        for (node in nodes) {
            if (node.hasAny(*aliases)) return node.dbl(*aliases, default = 0.0)
        }
        return null
    }

    private fun parseIsoToCal(iso: String): Calendar? {
        val normalized = FlexibleJson.normalizeIsoDate(iso)
        if (normalized.isBlank()) return null
        val parts = normalized.split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, (m - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, d.coerceIn(1, 31))
            zeroTime()
        }
    }

    private fun Calendar.zeroTime() {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
}
