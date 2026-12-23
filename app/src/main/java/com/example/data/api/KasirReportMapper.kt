package com.example.data.api

import com.example.data.MasterItemEntity
import com.example.data.MetricTone
import com.example.data.ProductAuditDetail
import com.example.data.ProductSaleTx
import com.example.data.ReportChartPoint
import com.example.data.ReportChartSpec
import com.example.data.ReportDataRow
import com.example.data.ReportFilterState
import com.example.data.ReportKind
import com.example.data.ReportKpi
import com.example.data.ReportPeriod
import com.example.data.ReportRowMetric
import com.example.data.ReportSnapshot
import com.example.data.ReportSortOption
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Memetakan respons JSON dari 14 endpoint /api/reports/{reportKey} dan drill-down
 * /api/reports/sales-by-product/{kodeBarang}/transactions ke ReportSnapshot & ProductAuditDetail.
 */
object KasirReportMapper {

    fun computeDateRangeIso(filter: ReportFilterState): Pair<String, String> {
        if (filter.period == ReportPeriod.CUSTOM &&
            filter.fromDateIso.isNotBlank() &&
            filter.toDateIso.isNotBlank()
        ) {
            return filter.fromDateIso.trim() to filter.toDateIso.trim()
        }
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        val toIso = fmt.format(cal.time)
        when (filter.period) {
            ReportPeriod.TODAY -> Unit
            ReportPeriod.DAYS_7 -> cal.add(Calendar.DAY_OF_YEAR, -6)
            ReportPeriod.DAYS_30 -> cal.add(Calendar.DAY_OF_YEAR, -29)
            ReportPeriod.MONTH -> cal.set(Calendar.DAY_OF_MONTH, 1)
            ReportPeriod.YEAR -> {
                cal.set(Calendar.MONTH, Calendar.JANUARY)
                cal.set(Calendar.DAY_OF_MONTH, 1)
            }
            ReportPeriod.CUSTOM -> cal.add(Calendar.DAY_OF_YEAR, -29)
        }
        val fromIso = fmt.format(cal.time)
        return fromIso to toIso
    }

    fun parseReportSnapshot(
        filter: ReportFilterState,
        rawJson: String,
        lookups: MasterLookupRegistry = MasterLookupStore.current
    ): ReportSnapshot? {
        val kind = filter.reportKind
        val rootObj = FlexibleJson.extractObject(rawJson)
        val summaryNode = rootObj?.obj("summary", "totals", "kpi", "meta") ?: rootObj
        val rawRows = FlexibleJson.extractArray(rawJson, "items", "rows", "data", "records")
        if (rawRows.isEmpty() && summaryNode == null) return null

        val (fromIso, toIso) = computeDateRangeIso(filter)
        val periodLabel = if (kind.hasDateFilter) "$fromIso s/d $toIso" else "Posisi Live Server"

        var totalRevenue = 0L
        var totalProfit = 0L
        var totalQty = 0L
        var totalCost = 0L

        val dataRows = rawRows.mapIndexed { idx, n ->
            val code = n.str("kodeBarang", "kode", "kodeKelompok", "divisi", "caraBayar", "jenisKartu", "jam", "tanggal", "tgl", "label", default = "#${idx + 1}")
            val resolvedDivisi = n.strOrNull("namaDivisi")
                ?: n.strOrNull("divisi")?.let { lookups.resolveDivisionName(it, fallback = it) }
            val resolvedKelompok = n.strOrNull("namaKelompok")
                ?: n.strOrNull("kelompok")?.let { lookups.resolveGroupName(it, fallback = it) }
            val resolvedSatuan = n.strOrNull("namaSatuan")
                ?: n.strOrNull("satuan")?.let { lookups.resolveUnitName(it, fallback = it) }
            val resolvedRak = n.strOrNull("namaRak")
                ?: n.strOrNull("kodeRak")?.let { lookups.resolveRackName(it, fallback = it) }

            val rawTitle = n.str(
                "namaBarang", "namaDivisi", "namaKelompok", "caraBayar", "jenisKartu", "bank",
                "tanggal", "tgl", "jam", "label", "nama", default = ""
            )
            val title = when {
                rawTitle.isNotBlank() -> rawTitle
                !resolvedDivisi.isNullOrBlank() -> resolvedDivisi
                !resolvedKelompok.isNullOrBlank() -> resolvedKelompok
                else -> code
            }
            val subParts = listOfNotNull(
                resolvedDivisi?.takeIf { it != title },
                resolvedKelompok?.takeIf { it != title },
                resolvedSatuan,
                resolvedRak?.let { "Rak $it" }
            )
            val subtitle = subParts.joinToString(" · ").ifBlank {
                n.str("keterangan", "kategori", "periode", default = kind.label)
            }

            val rev = n.lng("omzet", "omzetBersih", "totalJual", "penjualan", "netRevenue", "total", "nilaiJual", "nilai", default = 0L)
            val profit = n.lng("laba", "labaKotor", "profit", "grossProfit", default = 0L)
            val cost = n.lng("hpp", "nilaiModal", "nilaiStok", "modal", "hrgBeli", default = 0L)
            val qty = n.lng("qty", "qtyJual", "terjual", "stok", "stokAkhir", "jmlTrans", "transaksi", default = 0L)

            totalRevenue += rev
            totalProfit += profit
            totalCost += cost
            totalQty += qty

            val metrics = buildList {
                if (rev != 0L || kind.group.name.contains("SALES")) {
                    add(ReportRowMetric("Omzet / Nilai", FormatUtils.formatRupiah(rev), MetricTone.ACCENT))
                }
                if (profit != 0L || kind == ReportKind.PROFIT_LOSS || kind == ReportKind.SALES_BY_PRODUCT) {
                    add(
                        ReportRowMetric(
                            "Laba",
                            FormatUtils.formatRupiah(profit),
                            if (profit >= 0L) MetricTone.POSITIVE else MetricTone.DANGER
                        )
                    )
                }
                if (cost != 0L && (kind == ReportKind.POSISI_STOK || kind == ReportKind.STOCK_VALUATION)) {
                    add(ReportRowMetric("Nilai Modal", FormatUtils.formatRupiah(cost), MetricTone.NEUTRAL))
                }
                add(
                    ReportRowMetric(
                        if (kind.group.name == "INVENTORY") "Stok" else "Qty / Trx",
                        qty.toString(),
                        if (kind == ReportKind.ZERO_STOCK || kind == ReportKind.LOW_STOCK) MetricTone.WARNING else MetricTone.NEUTRAL
                    )
                )
            }.take(3)

            val primaryMetric = when (kind) {
                ReportKind.TOP_ITEMS, ReportKind.POSISI_STOK, ReportKind.LOW_STOCK, ReportKind.OVER_STOCK, ReportKind.ZERO_STOCK -> qty.toDouble()
                ReportKind.STOCK_VALUATION -> (if (cost > 0L) cost else rev).toDouble()
                else -> (if (rev > 0L) rev else profit).toDouble()
            }

            ReportDataRow(
                id = "$code-$idx",
                codeBadge = code.take(12),
                title = title,
                subtitle = subtitle,
                statusText = n.str("status", "statusStok", default = ""),
                statusTone = when {
                    kind == ReportKind.ZERO_STOCK || kind == ReportKind.DEAD_STOCK -> MetricTone.DANGER
                    kind == ReportKind.LOW_STOCK || kind == ReportKind.OVER_STOCK -> MetricTone.WARNING
                    profit > 0L -> MetricTone.POSITIVE
                    else -> MetricTone.NEUTRAL
                },
                metrics = metrics,
                csvColumns = listOf(
                    code,
                    title,
                    qty.toString(),
                    if (cost > 0L) cost.toString() else rev.toString(),
                    profit.toString()
                ),
                rawItemId = n.strOrNull("kodeBarang"),
                sortPrimary = primaryMetric,
                sortSecondary = profit.toDouble(),
                sortLabel = title
            )
        }

        val summaryRev = summaryNode?.lng("totalOmzet", "omzetBersih", "totalPenjualan", "totalNilai", "total", default = totalRevenue) ?: totalRevenue
        val summaryProfit = summaryNode?.lng("totalLaba", "labaKotor", "totalProfit", default = totalProfit) ?: totalProfit
        val summaryCount = summaryNode?.int("totalRows", "totalItems", "total", "count", default = dataRows.size) ?: dataRows.size

        val kpis = listOf(
            ReportKpi(
                title = if (kind.group.name == "INVENTORY") "Total Item" else "Total Omzet",
                value = if (kind.group.name == "INVENTORY") "$summaryCount SKU" else FormatUtils.formatRupiah(summaryRev),
                subtitle = periodLabel,
                tone = MetricTone.ACCENT
            ),
            ReportKpi(
                title = if (kind.group.name == "INVENTORY") "Total Nilai Modal" else "Laba Kotor",
                value = FormatUtils.formatRupiah(if (kind.group.name == "INVENTORY") totalCost else summaryProfit),
                subtitle = "Data live server",
                tone = MetricTone.POSITIVE
            ),
            ReportKpi(
                title = if (kind.group.name == "INVENTORY") "Akumulasi Stok" else "Total Qty / Trx",
                value = totalQty.toString(),
                subtitle = "${dataRows.size} baris laporan",
                tone = MetricTone.NEUTRAL
            )
        )

        val chartPoints = dataRows.take(10).map { row ->
            ReportChartPoint(
                label = row.codeBadge.take(6),
                barValue = row.sortPrimary.coerceAtLeast(0.0),
                lineValue = row.sortSecondary.coerceAtLeast(0.0)
            )
        }
        val chartSpec = if (chartPoints.size >= 2) {
            ReportChartSpec(
                title = "Grafik ${kind.label}",
                subtitle = "Sumber live Kasir API ($periodLabel)",
                primaryLabel = if (kind.group.name == "INVENTORY") "Stok / Nilai" else "Omzet",
                secondaryLabel = "Laba",
                showLine = summaryProfit > 0L,
                isCurrency = kind.group.name != "INVENTORY" || kind == ReportKind.STOCK_VALUATION,
                points = chartPoints
            )
        } else null

        val sortedRows = when (filter.sortKey) {
            "label" -> if (filter.sortDesc) dataRows.sortedByDescending { it.sortLabel.lowercase() } else dataRows.sortedBy { it.sortLabel.lowercase() }
            "secondary" -> if (filter.sortDesc) dataRows.sortedByDescending { it.sortSecondary } else dataRows.sortedBy { it.sortSecondary }
            else -> if (filter.sortDesc) dataRows.sortedByDescending { it.sortPrimary } else dataRows.sortedBy { it.sortPrimary }
        }

        return ReportSnapshot(
            kind = kind,
            subtitle = "Live Server · $periodLabel",
            periodLabel = periodLabel,
            kpis = kpis,
            chart = chartSpec,
            breakdownTitle = "",
            breakdowns = emptyList(),
            pieTitle = "",
            pieSlices = emptyList(),
            footnote = "Data diambil langsung dari Kasir API Service (Firebird DATA.FDB).",
            tableTitle = "Rincian ${kind.label}",
            sortOptions = listOf(
                ReportSortOption("primary", "Nilai Utama"),
                ReportSortOption("secondary", "Laba"),
                ReportSortOption("label", "Nama")
            ),
            activeSortKey = filter.sortKey.ifBlank { "primary" },
            sortDesc = filter.sortDesc,
            csvHeaders = listOf("Kode", "Uraian", "Qty/Stok", "Nilai/Omzet", "Laba"),
            rows = sortedRows,
            footerText = "Live Kasir API · ${sortedRows.size} baris · $periodLabel"
        )
    }

    fun parseProductAudit(item: MasterItemEntity, rawJson: String): ProductAuditDetail? {
        val root = FlexibleJson.extractObject(rawJson)
        val summary = root?.obj("summary", "product", "header") ?: root
        val txNodes = FlexibleJson.extractArray(rawJson, "transactions", "items", "rows", "data")
        if (txNodes.isEmpty() && summary == null) return null

        val txs = txNodes.map { n ->
            val qty = n.int("qty", "jml", default = 1)
            val price = n.lng("harga", "hrgJual", "price", default = item.price)
            val disc = n.lng("diskon", "potongan", "discount", default = 0L)
            val sub = n.lng("subtotal", "total", "nilai", default = qty * price - disc)
            val isRet = n.bool("isReturn", default = false) ||
                n.str("jenis", "type", default = "").contains("retur", true) || qty < 0

            ProductSaleTx(
                notrans = n.str("notrans", "noTrans", "invoice", default = "-"),
                dateTimeText = n.str("tglTrans", "tanggal", "dateTime", default = FilterDateUtils.REFERENCE_TODAY_ISO),
                customerCashier = "${n.str("namaPelanggan", "pelanggan", default = "Umum")} · ${n.str("kasir", "usrId", default = "Kasir")}",
                method = n.str("caraBayar", "metode", default = "Tunai"),
                qtyPriceText = "${kotlin.math.abs(qty)} ${item.unit} × ${FormatUtils.formatRupiah(price)}",
                discountText = if (disc > 0L) "Diskon -${FormatUtils.formatRupiah(disc)}" else "",
                subtotalText = FormatUtils.formatRupiah(sub),
                typeLabel = if (isRet) "Retur" else "Jual",
                isReturn = isRet
            )
        }

        val qtySold = summary?.int("qtyJual", "totalQty", default = txs.filter { !it.isReturn }.size) ?: 0
        val qtyRet = summary?.int("qtyRetur", default = txs.filter { it.isReturn }.size) ?: 0
        val discTotal = summary?.lng("totalDiskon", "diskon", default = 0L) ?: 0L
        val hppTotal = summary?.lng("totalHpp", "hpp", default = qtySold * item.cost) ?: (qtySold * item.cost)
        val netRev = summary?.lng("omzetBersih", "netRevenue", "totalOmzet", default = qtySold * item.price - discTotal) ?: 0L
        val grossProfit = summary?.lng("labaKotor", "grossProfit", default = netRev - hppTotal) ?: (netRev - hppTotal)
        val marginPct = if (netRev > 0L) (grossProfit.toDouble() / netRev.toDouble()) * 100.0 else 0.0

        return ProductAuditDetail(
            itemId = item.id,
            code = item.sku,
            name = item.name,
            metaLine = "${item.category} · ${item.groupName} · Stok ${item.stock} ${item.unit}",
            buyPriceText = FormatUtils.formatRupiah(item.cost),
            sellPriceText = FormatUtils.formatRupiah(item.price),
            qtySoldText = "$qtySold ${item.unit}",
            qtyReturnText = "$qtyRet ${item.unit}",
            discountText = FormatUtils.formatRupiah(discTotal),
            hppText = FormatUtils.formatRupiah(hppTotal),
            netRevenueText = FormatUtils.formatRupiah(netRev),
            grossProfitText = FormatUtils.formatRupiah(grossProfit),
            marginText = String.format(Locale.US, "(%.1f%%)", marginPct),
            transactions = txs,
            footerText = "Audit transaksi live dari server · ${txs.size} struk"
        )
    }
}
