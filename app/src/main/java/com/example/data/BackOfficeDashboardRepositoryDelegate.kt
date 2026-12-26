package com.example.data

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.example.data.api.ApiResult
import com.example.data.api.HomeDashboardParser
import com.example.data.api.HomeDashboardSnapshot
import com.example.data.api.HomePeriod
import com.example.data.api.KasirDtoMappers
import com.example.data.api.KasirReportMapper
import com.example.data.api.MasterLookupStore
import com.example.data.api.safeJsonCall
import com.example.data.api.safePdfCall
import com.example.ui.FilterDateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

internal suspend fun BackOfficeRepository.fetchHomeDashboardImpl(
    period: HomePeriod,
    customFromIso: String = "",
    customToIso: String = ""
): ApiResult<HomeDashboardSnapshot> = withContext(Dispatchers.Default) {
    coroutineScope {
        val window = HomeDashboardParser.resolveDateWindow(period, customFromIso, customToIso)
        if (!apiClient.hasToken()) {
            return@coroutineScope ApiResult.Unauthorized("Belum ada token sesi.")
        }

        val currentDashDef = async {
            safeJsonCall { apiClient.api.getDashboardReport(from = window.fromQuery, to = window.toQuery) }
        }
        val prevDashDef = async {
            safeJsonCall { apiClient.api.getDashboardReport(from = window.prevFromQuery, to = window.prevToQuery) }
        }
        val trendDef = async {
            safeJsonCall {
                apiClient.api.getTrendsReport(
                    granularity = window.chartGranularity,
                    from = window.chartFromQuery,
                    to = window.chartToQuery
                )
            }
        }
        val profitLossKpiDef = async {
            safeJsonCall {
                apiClient.api.getAnalyticsReport(
                    reportKey = "profit-loss",
                    from = window.fromQuery,
                    to = window.toQuery,
                    limit = 200
                )
            }
        }
        val salesByGroupDef = async {
            safeJsonCall {
                apiClient.api.getSalesByGroupReport(
                    from = window.fromQuery,
                    to = window.toQuery,
                    limit = 50
                )
            }
        }
        val itemsSummaryDef = async {
            safeJsonCall { apiClient.api.getItemsSummary(includeInactive = false, refresh = false) }
        }
        val stockValuationDef = async {
            safeJsonCall { apiClient.api.getAnalyticsReport(reportKey = "stock-valuation", limit = 1) }
        }

        val currentDashRes = currentDashDef.await()
        val prevDashRes = prevDashDef.await()
        val trendRes = trendDef.await()
        val profitLossKpiRes = profitLossKpiDef.await()
        val salesByGroupRes = salesByGroupDef.await()
        val itemsSummaryRes = itemsSummaryDef.await()
        val stockValuationRes = stockValuationDef.await()

        val coreResults = listOf(
            currentDashRes, trendRes, profitLossKpiRes, salesByGroupRes, itemsSummaryRes, stockValuationRes
        )
        val unauth = coreResults.filterIsInstance<ApiResult.Unauthorized>().firstOrNull()
        if (unauth != null) return@coroutineScope unauth

        if (coreResults.none { it is ApiResult.Success }) {
            val firstErr = coreResults.filterIsInstance<ApiResult.NetworkError>().firstOrNull()
                ?: coreResults.filterIsInstance<ApiResult.HttpError>().firstOrNull()?.let { ApiResult.NetworkError(it.message) }
                ?: ApiResult.NetworkError("Server tidak dapat dijangkau.")
            return@coroutineScope firstErr
        }

        val currentMetrics = (currentDashRes as? ApiResult.Success)?.let {
            HomeDashboardParser.parseDashboardSummary(it.data)
        }
        val prevMetrics = (prevDashRes as? ApiResult.Success)?.let {
            HomeDashboardParser.parseDashboardSummary(it.data)
        }
        val plKpi = (profitLossKpiRes as? ApiResult.Success)?.let {
            HomeDashboardParser.parseProfitLossFallback(it.data)
        }
        val stockSummary = HomeDashboardParser.parseStockSummary(
            itemsSummaryJson = (itemsSummaryRes as? ApiResult.Success)?.data,
            stockValuationJson = (stockValuationRes as? ApiResult.Success)?.data
        )
        var rawTrendRows = (trendRes as? ApiResult.Success)?.let {
            HomeDashboardParser.parseRawTrendRows(it.data)
        }.orEmpty()

        var groupSlices = (salesByGroupRes as? ApiResult.Success)?.let {
            HomeDashboardParser.parseGroupSlices(it.data, maxGroups = 7)
        }.orEmpty()

        val needKpiSalesFallback = ((currentMetrics?.revenue ?: 0L) <= 0L && (plKpi?.revenue ?: 0L) <= 0L) ||
            ((currentMetrics?.txCount ?: 0) <= 0 && (plKpi?.txCount ?: 0) <= 0)
        val needChartProfitOrRowsFallback = rawTrendRows.isEmpty() ||
            (rawTrendRows.any { it.revenue > 0L } && rawTrendRows.all { it.profit == 0L })
        val needGroupFallback = groupSlices.isEmpty()
        val needActivePoFallback = currentMetrics?.activePoCount == null || currentMetrics.activePoValue == null

        val kpiSalesFallbackDef = async {
            if (!needKpiSalesFallback) null else {
                safeJsonCall {
                    apiClient.api.getSales(from = window.fromQuery, to = window.toQuery, page = 1, limit = 300)
                }
            }
        }
        val chartPlFallbackDef = async {
            if (!needChartProfitOrRowsFallback) null
            else if (window.chartFromIso == window.fromIso && window.chartToIso == window.toIso && plKpi != null) {
                null
            } else {
                safeJsonCall {
                    apiClient.api.getAnalyticsReport(
                        reportKey = "profit-loss",
                        from = window.chartFromQuery,
                        to = window.chartToQuery,
                        limit = 200
                    )
                }
            }
        }
        val chartSalesFallbackDef = async {
            if (rawTrendRows.isNotEmpty()) null else {
                safeJsonCall {
                    apiClient.api.getSales(from = window.chartFromQuery, to = window.chartToQuery, page = 1, limit = 300)
                }
            }
        }
        val productGroupFallbackDef = async {
            if (!needGroupFallback) null else {
                safeJsonCall {
                    apiClient.api.getAnalyticsReport(
                        reportKey = "sales-by-product",
                        from = window.fromQuery,
                        to = window.toQuery,
                        limit = 250
                    )
                }
            }
        }
        val activePoFallbackDef = async {
            if (!needActivePoFallback) null else {
                val (poFrom, poTo) = FilterDateUtils.dateRangeForPeriod("Semua")
                safeJsonCall {
                    apiClient.api.getPurchaseReceipts(
                        status = "po",
                        from = poFrom,
                        to = poTo,
                        page = 1,
                        limit = 100
                    )
                }
            }
        }

        val kpiSalesFallback = (kpiSalesFallbackDef.await() as? ApiResult.Success)?.let {
            HomeDashboardParser.parsePosSalesFallback(it.data, window.fromIso, window.toIso)
        }
        val chartPlFallback = (chartPlFallbackDef.await() as? ApiResult.Success)?.let {
            HomeDashboardParser.parseProfitLossFallback(it.data)
        } ?: if (window.chartFromIso == window.fromIso && window.chartToIso == window.toIso) plKpi else null
        val chartSalesFallback = (chartSalesFallbackDef.await() as? ApiResult.Success)?.let {
            HomeDashboardParser.parsePosSalesFallback(it.data, window.chartFromIso, window.chartToIso)
        }
        val productGroupRes = productGroupFallbackDef.await()
        val activePoFromApi = (activePoFallbackDef.await() as? ApiResult.Success)?.let {
            HomeDashboardParser.parseActivePosFromReceipts(it.data)
        }

        if (rawTrendRows.isEmpty()) {
            rawTrendRows = chartPlFallback?.dailyRows?.takeIf { it.isNotEmpty() }
                ?: chartSalesFallback?.dailyRows?.takeIf { it.isNotEmpty() }
                ?: emptyList()
        } else if (rawTrendRows.any { it.revenue > 0L } && rawTrendRows.all { it.profit == 0L }) {
            val profitRows = chartPlFallback?.dailyRows.orEmpty()
            if (profitRows.isNotEmpty()) {
                val profitByIso = profitRows.filter { it.isoDate.isNotBlank() }
                    .groupBy { it.isoDate }
                    .mapValues { (_, list) -> list.sumOf { it.profit } }
                val profitByYm = profitRows.filter { it.yearMonth.isNotBlank() }
                    .groupBy { it.yearMonth }
                    .mapValues { (_, list) -> list.sumOf { it.profit } }
                rawTrendRows = rawTrendRows.map { row ->
                    val matchedProfit = when {
                        row.isoDate.isNotBlank() && profitByIso.containsKey(row.isoDate) -> profitByIso[row.isoDate] ?: 0L
                        row.yearMonth.isNotBlank() && profitByYm.containsKey(row.yearMonth) -> profitByYm[row.yearMonth] ?: 0L
                        else -> row.profit
                    }
                    row.copy(profit = matchedProfit)
                }
            }
        }

        val trendPoints = HomeDashboardParser.buildFixedChartSeries(rawTrendRows, window)

        if (groupSlices.isEmpty() && productGroupRes is ApiResult.Success) {
            val cachedItems = runCatching { dao.observeItems().first() }.getOrDefault(emptyList())
            val itemGroupMap = buildMap {
                cachedItems.forEach { item ->
                    if (item.groupName.isNotBlank()) {
                        put(item.id, item.groupName)
                        put(item.id.uppercase(), item.groupName)
                        if (item.sku.isNotBlank()) {
                            put(item.sku, item.groupName)
                            put(item.sku.uppercase(), item.groupName)
                        }
                    }
                }
            }
            groupSlices = HomeDashboardParser.aggregateGroupSlicesFromProducts(
                rawJson = productGroupRes.data,
                itemGroupByCode = itemGroupMap,
                maxGroups = 7
            )
        }
        if (groupSlices.isEmpty()) {
            val divisionFallback = safeJsonCall {
                apiClient.api.getAnalyticsReport(
                    reportKey = "sales-by-division",
                    from = window.fromQuery,
                    to = window.toQuery,
                    limit = 20
                )
            }
            if (divisionFallback is ApiResult.Success) {
                groupSlices = HomeDashboardParser.parseGroupSlices(divisionFallback.data, maxGroups = 7)
            }
        }

        val sameChartAndKpiRange = window.chartFromIso == window.fromIso && window.chartToIso == window.toIso
        val trendRevSum = if (sameChartAndKpiRange) trendPoints.sumOf { it.revenue } else 0L
        val trendProfitSum = if (sameChartAndKpiRange) trendPoints.sumOf { it.profit } else 0L
        val trendTxSum = if (sameChartAndKpiRange) trendPoints.sumOf { it.txCount } else 0
        val groupRevSum = groupSlices.sumOf { it.revenue }
        val groupProfitSum = groupSlices.sumOf { it.profit }

        val effectiveRevenue = currentMetrics?.revenue?.takeIf { it > 0L }
            ?: plKpi?.revenue?.takeIf { it > 0L }
            ?: kpiSalesFallback?.revenue?.takeIf { it > 0L }
            ?: groupRevSum.takeIf { it > 0L }
            ?: trendRevSum.takeIf { it > 0L }
            ?: 0L
        val effectiveProfit = currentMetrics?.profit?.takeIf { it != 0L }
            ?: plKpi?.profit?.takeIf { it != 0L }
            ?: kpiSalesFallback?.profit?.takeIf { it != 0L }
            ?: groupProfitSum.takeIf { it != 0L }
            ?: trendProfitSum.takeIf { it != 0L }
            ?: 0L
        val effectiveTxCount = currentMetrics?.txCount?.takeIf { it > 0 }
            ?: kpiSalesFallback?.txCount?.takeIf { it > 0 }
            ?: plKpi?.txCount?.takeIf { it > 0 }
            ?: trendTxSum.takeIf { it > 0 }
            ?: 0
        val effectivePaidTxCount = currentMetrics?.paidTxCount
            ?: kpiSalesFallback?.paidTxCount?.takeIf { effectiveTxCount > 0 }

        val revenueDelta = currentMetrics?.revenueDeltaPct
            ?: prevMetrics?.let { HomeDashboardParser.computeDeltaPct(effectiveRevenue, it.revenue) }
        val txDelta = currentMetrics?.txDeltaPct
            ?: prevMetrics?.let { HomeDashboardParser.computeDeltaPct(effectiveTxCount.toLong(), it.txCount.toLong()) }

        ApiResult.Success(
            HomeDashboardSnapshot(
                window = window,
                revenue = effectiveRevenue,
                profit = effectiveProfit,
                txCount = effectiveTxCount,
                paidTxCount = effectivePaidTxCount,
                revenueDeltaPct = revenueDelta,
                txDeltaPct = txDelta,
                stockValue = currentMetrics?.stockValue ?: stockSummary?.stockValue,
                lowStockCount = currentMetrics?.lowStockCount ?: stockSummary?.lowStockCount,
                activePoCount = currentMetrics?.activePoCount ?: activePoFromApi?.first,
                activePoValue = currentMetrics?.activePoValue ?: activePoFromApi?.second,
                trendPoints = trendPoints,
                groupSlices = groupSlices,
                isFromServer = true,
                isCachedSnapshot = false,
                cachedAtEpochMs = System.currentTimeMillis()
            )
        )
    }
}

internal suspend fun BackOfficeRepository.refreshSaleDetailFullImpl(
    sale: SaleEntity
): SaleDetailRefreshOutcome? = withContext(Dispatchers.Default) {
    if (!apiClient.hasToken()) return@withContext null
    val res = safeJsonCall { apiClient.api.getSaleDetail(sale.id) }
    if (res !is ApiResult.Success) return@withContext null
    val parsed = KasirDtoMappers.parseSaleDetailResult(sale, res.data)
    if (parsed.hasInstallmentsField) {
        dao.replaceInstallmentsForRef("RECEIVABLE", sale.id, parsed.installments)
    }
    val updated = parsed.sale
    if (updated != sale) {
        dao.upsertSale(updated)
    }
    SaleDetailRefreshOutcome(
        updatedSale = if (updated != sale) updated else null,
        creditSummary = parsed.creditSummary,
        scheduleRows = parsed.scheduleRows
    )
}

internal suspend fun BackOfficeRepository.refreshPurchaseDetailImpl(
    po: PurchaseOrderEntity
): PurchaseOrderEntity? = withContext(Dispatchers.Default) {
    if (!apiClient.hasToken()) return@withContext null
    val res = safeJsonCall { apiClient.api.getPurchaseDetail(po.poNumber) }
    if (res !is ApiResult.Success) return@withContext null
    val summary = KasirDtoMappers.parseDetailItemsSummary(res.data, isPurchase = true)
    if (summary.isBlank() || summary == po.itemsSummary) return@withContext null
    val updated = po.copy(itemsSummary = summary)
    dao.upsertPurchaseOrder(updated)
    updated
}

internal suspend fun BackOfficeRepository.fetchServerReportImpl(
    filter: ReportFilterState
): ReportSnapshot? = withContext(Dispatchers.Default) {
    if (!apiClient.hasToken() || filter.reportKind.isPdfOnly) return@withContext null
    val (fromIso, toIso) = KasirReportMapper.computeDateRangeIso(filter)
    val lookups = MasterLookupStore.current
    val divisiCode = filter.division
        .takeIf { filter.reportKind.hasDivisionFilter && it != "Semua" }
        ?.let { lookups.resolveDivisionCode(it) }
    val kelompokCode = filter.group
        .takeIf { filter.reportKind.hasDivisionFilter && it != "Semua" }
        ?.let { lookups.resolveGroupCode(it) }
    val res = safeJsonCall {
        apiClient.api.getAnalyticsReport(
            reportKey = filter.reportKind.key,
            from = if (filter.reportKind.hasDateFilter) fromIso else null,
            to = if (filter.reportKind.hasDateFilter) toIso else null,
            divisi = divisiCode,
            kelompok = kelompokCode,
            q = filter.searchQuery.trim().takeIf { filter.reportKind.hasSearchFilter && it.isNotEmpty() },
            includeZeroSales = if (filter.reportKind.supportsZeroSalesToggle) filter.includeZeroSales else null,
            days = if (filter.reportKind == ReportKind.DEAD_STOCK) filter.deadStockDays else null,
            sortBy = filter.sortKey.takeIf { it.isNotBlank() },
            sortDir = if (filter.sortDesc) "desc" else "asc"
        )
    }
    (res as? ApiResult.Success)?.let { KasirReportMapper.parseReportSnapshot(filter, it.data, lookups) }
}

internal suspend fun BackOfficeRepository.fetchServerProductAuditImpl(
    item: MasterItemEntity,
    filter: ReportFilterState
): ProductAuditDetail? = withContext(Dispatchers.Default) {
    if (!apiClient.hasToken()) return@withContext null
    val (fromIso, toIso) = KasirReportMapper.computeDateRangeIso(filter)
    val res = safeJsonCall {
        apiClient.api.getProductTransactions(
            kodeBarang = item.id,
            from = fromIso,
            to = toIso,
            limit = 150
        )
    }
    (res as? ApiResult.Success)?.let { KasirReportMapper.parseProductAudit(item, it.data) }
}

internal suspend fun BackOfficeRepository.downloadServerReportPdfImpl(
    context: Context,
    filter: ReportFilterState
): GeneratedPdfInfo? {
    if (!apiClient.hasToken()) return null
    val (fromIso, toIso) = KasirReportMapper.computeDateRangeIso(filter)
    val lookups = MasterLookupStore.current
    val dir = File(context.cacheDir, "reports").apply { if (!exists()) mkdirs() }
    val fileName = "Server_${filter.reportKind.key.replace("-", "_")}.pdf"
    val targetFile = File(dir, fileName)

    val res = safePdfCall(targetFile) {
        if (filter.reportKind == ReportKind.SALES_DETAIL) {
            apiClient.pdfApi.getSalesDetailPdf(
                from = fromIso,
                to = toIso,
                divisi = filter.division.takeIf { it != "Semua" }?.let { lookups.resolveDivisionCode(it) },
                kelompok = filter.group.takeIf { it != "Semua" }?.let { lookups.resolveGroupCode(it) },
                q = filter.searchQuery.trim().takeIf { it.isNotEmpty() }
            )
        } else {
            apiClient.pdfApi.getReportPdf(
                reportKey = filter.reportKind.key,
                from = if (filter.reportKind.hasDateFilter) fromIso else null,
                to = if (filter.reportKind.hasDateFilter) toIso else null,
                divisi = filter.division
                    .takeIf { filter.reportKind.hasDivisionFilter && it != "Semua" }
                    ?.let { lookups.resolveDivisionCode(it) },
                kelompok = filter.group
                    .takeIf { filter.reportKind.hasDivisionFilter && it != "Semua" }
                    ?.let { lookups.resolveGroupCode(it) },
                q = filter.searchQuery.trim().takeIf { filter.reportKind.hasSearchFilter && it.isNotEmpty() },
                includeZeroSales = if (filter.reportKind.supportsZeroSalesToggle) filter.includeZeroSales else null,
                days = if (filter.reportKind == ReportKind.DEAD_STOCK) filter.deadStockDays else null,
                sortBy = filter.sortKey.takeIf { it.isNotBlank() },
                sortDir = if (filter.sortDesc) "desc" else "asc"
            )
        }
    }
    if (res !is ApiResult.Success) return null
    val pages = countPdfPagesImpl(res.data)
    if (pages <= 0) return null
    return GeneratedPdfInfo(
        file = res.data,
        fileName = fileName,
        pageCount = pages,
        fileSizeKb = (res.data.length() / 1024L).coerceAtLeast(1L)
    )
}

internal suspend fun BackOfficeRepository.downloadSaleReceiptPdfImpl(
    context: Context,
    notrans: String
): File? {
    if (!apiClient.hasToken()) return null
    val dir = File(context.cacheDir, "transactions").apply { if (!exists()) mkdirs() }
    val safeName = notrans.replace(Regex("[^A-Za-z0-9._-]"), "_")
    val file = File(dir, "Struk_$safeName.pdf")
    val res = safePdfCall(file) { apiClient.pdfApi.getSaleReceiptPdf(notrans) }
    return (res as? ApiResult.Success)?.data
}

internal suspend fun BackOfficeRepository.downloadPurchasePdfImpl(
    context: Context,
    notrans: String
): File? {
    if (!apiClient.hasToken()) return null
    val dir = File(context.cacheDir, "transactions").apply { if (!exists()) mkdirs() }
    val safeName = notrans.replace(Regex("[^A-Za-z0-9._-]"), "_")
    val file = File(dir, "Pembelian_$safeName.pdf")
    val res = safePdfCall(file) { apiClient.pdfApi.getPurchasePdf(notrans) }
    return (res as? ApiResult.Success)?.data
}

private suspend fun countPdfPagesImpl(file: File): Int = withContext(Dispatchers.IO) {
    runCatching {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer -> renderer.pageCount }
        }
    }.getOrDefault(0)
}
