package com.example.data

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.example.data.ai.AiAmbiguousLineQuery
import com.example.data.ai.AiCandidateOption
import com.example.data.ai.AiProviderConfig
import com.example.data.ai.AiReferenceContext
import com.example.data.ai.GoodsReceiptCommitResult
import com.example.data.ai.GoodsReceiptDraft
import com.example.data.ai.GoodsReceiptLineDraft
import com.example.data.ai.GoodsReceiptSource
import com.example.data.ai.MatchStatus
import com.example.data.ai.ParsedReceiptResult
import com.example.data.ai.PurchaseAutoMasterCoordinator
import com.example.data.ai.ReceiptMasterMatcher
import com.example.data.ai.ReceiptMode
import com.example.data.ai.ReceiptMultiPageMerger
import com.example.data.ai.ReceiptPageEntry
import com.example.data.ai.ReceiptParseOutcome
import com.example.data.ai.StagingSupplierDraft
import com.example.data.ai.SumopodBalanceInfo
import com.example.data.ai.SumopodReceiptParserClient
import com.example.data.api.ApiResult
import com.example.data.api.AuthSession
import com.example.data.api.BatchPayItem
import com.example.data.api.BatchPayRequest
import com.example.data.api.BulkDeleteRequest
import com.example.data.api.BulkItemStatusRequest
import com.example.data.api.BulkReceiveRequest
import com.example.data.api.BundleAndReturnRules
import com.example.data.api.ConditionalJsonResult
import com.example.data.api.CreatePurchaseRequest
import com.example.data.api.FlexibleJson
import com.example.data.api.GiroRequest
import com.example.data.api.HomeDashboardParser
import com.example.data.api.HomeDashboardSnapshot
import com.example.data.api.HomePeriod
import com.example.data.api.IdempotencyKeys
import com.example.data.api.InstallmentPayRequest
import com.example.data.api.InstallmentPayResponse
import com.example.data.api.InstallmentScheduleRow
import com.example.data.api.KasirApiClient
import com.example.data.api.KasirDtoMappers
import com.example.data.api.KasirReportMapper
import com.example.data.api.LastPurchasePriceRow
import com.example.data.api.LoginRequest
import com.example.data.api.MasterLookupStore
import com.example.data.api.PartnerBulkDeleteRequest
import com.example.data.api.PartnerBulkStatusRequest
import com.example.data.api.PurchaseItemRequest
import com.example.data.api.PurchaseReturnRequest
import com.example.data.api.ReceivableCreditMeta
import com.example.data.api.SaleCreditSummary
import com.example.data.api.ReceiveOrderItemRequest
import com.example.data.api.ReceiveOrderRequest
import com.example.data.api.SaleReturnItem
import com.example.data.api.SyncCacheState
import com.example.data.api.SyncVersions
import com.example.data.api.safeConditionalJsonCall
import com.example.data.api.SaleReturnRequest
import com.example.data.api.StockAdjustmentItem
import com.example.data.api.StockAdjustmentRequest
import com.example.data.api.safeJsonCall
import com.example.data.api.safePdfCall
import com.example.ui.FilterDateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.math.roundToLong

data class BulkPricingPreviewRow(
    val id: String,
    val code: String,
    val name: String,
    val cost: Long,
    val oldPrice: Long,
    val newPrice: Long
) {
    val delta: Long get() = newPrice - oldPrice
    val marginPct: Double get() = if (cost > 0) ((newPrice - cost).toDouble() / cost) * 100.0 else 0.0
    val isBelowCost: Boolean get() = cost > 0 && newPrice < cost
}

data class BulkAttributePatch(
    val category: String? = null,
    val groupName: String? = null,
    val rack: String? = null,
    val supplier: String? = null,
    val unit: String? = null,
    val itemType: String? = null,
    val isConsignment: Boolean? = null,
    val cekFisik: Boolean? = null,
    val stPoin: Boolean? = null,
    val dptVoucher: Boolean? = null,
    val isActive: Boolean? = null
)

data class CustomerBulkPatch(
    val tier: String? = null,
    val pointsEnabled: Boolean? = null,
    val discountEnabled: Boolean? = null,
    val isActive: Boolean? = null
)

data class SupplierBulkPatch(
    val terms: String? = null,
    val city: String? = null,
    val isActive: Boolean? = null
)

data class EmployeeBulkPatch(
    val role: String? = null,
    val shift: String? = null,
    val commissionEnabled: Boolean? = null,
    val commissionBasis: String? = null,
    val commissionPct: Double? = null,
    val isActive: Boolean? = null
)

data class SalesPageResult(
    val loadedCount: Int,
    val page: Int,
    val totalCount: Int,
    val hasMore: Boolean,
    val meta: KasirDtoMappers.SalesSummaryMeta? = null,
    val receivableMeta: Map<String, ReceivableCreditMeta> = emptyMap()
)

data class PurchasingPageResult(
    val loadedCount: Int,
    val page: Int,
    val totalCount: Int,
    val hasMore: Boolean,
    val meta: KasirDtoMappers.PurchasingSummaryMeta
)

data class SyncSummary(
    val items: Int = 0,
    val customers: Int = 0,
    val suppliers: Int = 0,
    val employees: Int = 0,
    val sales: Int = 0,
    val salesTotalCount: Int = 0,
    val salesHasMore: Boolean = false,
    val salesMeta: KasirDtoMappers.SalesSummaryMeta? = null,
    val receivableMeta: Map<String, ReceivableCreditMeta> = emptyMap(),
    val purchases: Int = 0,
    val poTotalCount: Int = 0,
    val poHasMore: Boolean = false,
    val returns: Int = 0,
    val giros: Int = 0,
    val purchasingMeta: KasirDtoMappers.PurchasingSummaryMeta? = null,
    val loyaltySettings: LoyaltySettings? = null,
    val masterLookupsJson: String? = null,
    val warnings: List<String> = emptyList()
)

data class MutationResult(
    val syncedRemote: Boolean = false,
    val rejected: Boolean = false,
    val message: String? = null
)

data class SaleDetailRefreshOutcome(
    val updatedSale: SaleEntity? = null,
    val creditSummary: SaleCreditSummary? = null,
    val scheduleRows: List<InstallmentScheduleRow> = emptyList()
)

data class ReceivablePayOutcome(
    val mutation: MutationResult,
    val response: InstallmentPayResponse? = null
)

class BackOfficeRepository(
    private val dao: BackOfficeDao,
    val apiClient: KasirApiClient = KasirApiClient(),
    private val sumopodClient: SumopodReceiptParserClient = SumopodReceiptParserClient()
) {
    val items: Flow<List<MasterItemEntity>> = dao.observeItems()
    val customers: Flow<List<CustomerEntity>> = dao.observeCustomers()
    val suppliers: Flow<List<SupplierEntity>> = dao.observeSuppliers()
    val employees: Flow<List<EmployeeEntity>> = dao.observeEmployees()
    val sales: Flow<List<SaleEntity>> = dao.observeSales()
    val purchaseOrders: Flow<List<PurchaseOrderEntity>> = dao.observePurchaseOrders()
    val transactionReturns: Flow<List<TransactionReturnEntity>> = dao.observeReturns()
    val installments: Flow<List<InstallmentPaymentEntity>> = dao.observeInstallments()
    val bilyetGiros: Flow<List<BilyetGiroEntity>> = dao.observeBilyetGiros()
    val purchasePriceHistory: Flow<List<PurchasePriceHistoryEntity>> = dao.observePurchasePriceHistory()
    private val autoMasterCoordinator = PurchaseAutoMasterCoordinator(dao, apiClient)

    // ─── Auth & Health ───────────────────────────────────────────────────────
    suspend fun login(serverUrl: String, usrId: String, password: String): ApiResult<AuthSession> {
        val normalized = apiClient.updateBaseUrl(serverUrl)
            ?: return ApiResult.HttpError(400, "Alamat server tidak valid. Gunakan format https://domain.")
        apiClient.updateBaseUrl(normalized)

        return when (val res = safeJsonCall { apiClient.api.login(LoginRequest(usrId = usrId.trim(), password = password)) }) {
            is ApiResult.Success -> {
                val session = KasirDtoMappers.parseAuthSession(res.data, fallbackUsrId = usrId.trim())
                if (session == null) {
                    ApiResult.HttpError(500, "Respons server tidak mengandung token sesi yang valid.")
                } else {
                    apiClient.updateToken(session.token)
                    ApiResult.Success(session)
                }
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    suspend fun checkHealth(): ApiResult<String> = safeJsonCall { apiClient.api.health() }

    // ─── Full / Delta Online Sync (GET /api/sync/versions + ETag 304) ───────
    suspend fun syncAllFromServer(
        salesPeriodFilter: String = "Bulan Ini",
        salesCustomFromIso: String = "",
        salesCustomToIso: String = "",
        poPeriodFilter: String = "Bulan Ini",
        poCustomFromIso: String = "",
        poCustomToIso: String = "",
        forceRefresh: Boolean = false
    ): ApiResult<SyncSummary> = withContext(Dispatchers.Default) { coroutineScope {
        if (!apiClient.hasToken()) {
            return@coroutineScope ApiResult.Unauthorized("Belum ada token sesi. Silakan masuk kembali.")
        }

        val (salesFromIso, salesToIso) = FilterDateUtils.dateRangeForPeriod(
            salesPeriodFilter,
            salesCustomFromIso,
            salesCustomToIso
        )
        val (poFromIso, poToIso) = FilterDateUtils.dateRangeForPeriod(
            poPeriodFilter,
            poCustomFromIso,
            poCustomToIso
        )
        val (allTimeFromIso, allTimeToIso) = FilterDateUtils.dateRangeForPeriod("Semua")
        val periodKey = "$salesPeriodFilter|$salesCustomFromIso|$salesCustomToIso|$poPeriodFilter|$poCustomFromIso|$poCustomToIso"

        // Cek versi modul ringan terlebih dahulu agar tidak menarik ulang data yang belum berubah
        val versionsRes = safeJsonCall { apiClient.api.getSyncVersions() }
        if (versionsRes is ApiResult.Unauthorized) return@coroutineScope versionsRes
        val newVersions = (versionsRes as? ApiResult.Success)?.let { SyncVersions.parse(it.data) }
        val prevVersions = if (forceRefresh) null else SyncCacheState.lastVersions
        val periodChanged = SyncCacheState.lastPeriodKey != periodKey

        val needLookups = forceRefresh || prevVersions == null || newVersions == null || newVersions.lookups != prevVersions.lookups
        val needEnums = forceRefresh || prevVersions == null || newVersions == null || newVersions.enums != prevVersions.enums
        val needItems = forceRefresh || prevVersions == null || newVersions == null || newVersions.items != prevVersions.items
        val needCustomers = forceRefresh || prevVersions == null || newVersions == null || newVersions.customers != prevVersions.customers
        val needSuppliers = forceRefresh || prevVersions == null || newVersions == null || newVersions.suppliers != prevVersions.suppliers
        val needEmployees = forceRefresh || prevVersions == null || newVersions == null || newVersions.employees != prevVersions.employees
        val needSales = forceRefresh || periodChanged || prevVersions == null || newVersions == null || newVersions.sales != prevVersions.sales
        val needPurchasing = forceRefresh || periodChanged || prevVersions == null || newVersions == null || newVersions.purchasing != prevVersions.purchasing

        val lookupsDef = if (needLookups) async {
            safeConditionalJsonCall {
                apiClient.api.getLookups(
                    refresh = forceRefresh,
                    ifNoneMatch = if (forceRefresh) null else SyncCacheState.lookupsEtag
                )
            }
        } else null
        val enumsDef = if (needEnums) async {
            safeConditionalJsonCall {
                apiClient.api.getMasterEnums(
                    refresh = forceRefresh,
                    ifNoneMatch = if (forceRefresh) null else SyncCacheState.enumsEtag
                )
            }
        } else null
        val itemsDef = if (needItems) async {
            val primary = safeConditionalJsonCall {
                apiClient.api.getAllFilteredItems(
                    includeInactive = true,
                    refresh = forceRefresh,
                    ifNoneMatch = if (forceRefresh) null else SyncCacheState.itemsEtag
                )
            }
            if (primary is ConditionalJsonResult.Failure && primary.error !is ApiResult.Unauthorized) {
                when (val fallback = safeJsonCall { apiClient.api.getItems(limit = 500, includeInactive = true, refresh = forceRefresh) }) {
                    is ApiResult.Success -> ConditionalJsonResult.Modified(fallback.data, null)
                    is ApiResult.Unauthorized -> ConditionalJsonResult.Failure(fallback)
                    is ApiResult.HttpError -> ConditionalJsonResult.Failure(fallback)
                    is ApiResult.NetworkError -> ConditionalJsonResult.Failure(fallback)
                }
            } else {
                primary
            }
        } else null
        val customersDef = if (needCustomers) async { safeJsonCall { apiClient.api.getCustomers() } } else null
        val suppliersDef = if (needSuppliers) async { safeJsonCall { apiClient.api.getSuppliers() } } else null
        val employeesDef = if (needEmployees) async { safeJsonCall { apiClient.api.getEmployees() } } else null
        val salesDef = if (needSales) async {
            safeJsonCall {
                apiClient.api.getSales(from = salesFromIso, to = salesToIso, page = 1, limit = 100)
            }
        } else null
        val salesDashDef = if (needSales) async {
            safeJsonCall {
                apiClient.api.getDashboardReport(
                    from = "$salesFromIso 00:00:00",
                    to = "$salesToIso 23:59:59"
                )
            }
        } else null
        val salesByPaymentDef = if (needSales) async {
            safeJsonCall {
                apiClient.api.getAnalyticsReport(
                    reportKey = "sales-by-payment",
                    from = "$salesFromIso 00:00:00",
                    to = "$salesToIso 23:59:59",
                    limit = 100
                )
            }
        } else null
        val receivablesDef = if (needSales) async { safeJsonCall { apiClient.api.getReceivables(status = "all") } } else null
        val purchasesDef = if (needPurchasing) async {
            safeJsonCall {
                apiClient.api.getPurchaseReceipts(
                    status = "all",
                    from = poFromIso,
                    to = poToIso,
                    page = 1,
                    limit = 100
                )
            }
        } else null
        val pendingPosDef = if (needPurchasing) async {
            safeJsonCall {
                apiClient.api.getPurchaseReceipts(
                    status = "po",
                    from = allTimeFromIso,
                    to = allTimeToIso,
                    page = 1,
                    limit = 200
                )
            }
        } else null
        val payablesDef = if (needPurchasing) async { safeJsonCall { apiClient.api.getPayables(status = "all") } } else null
        val saleReturnsDef = if (needSales) async {
            safeJsonCall { apiClient.api.getSaleReturnsReport(from = salesFromIso, to = salesToIso) }
        } else null
        val purchaseReturnsDef = if (needPurchasing) async {
            safeJsonCall { apiClient.api.getPurchaseReturnsReport(from = poFromIso, to = poToIso) }
        } else null
        val girosDef = if (needPurchasing) async { safeJsonCall { apiClient.api.getGiros() } } else null
        val loyaltyDef = if (needLookups || forceRefresh || prevVersions == null) async {
            safeJsonCall { apiClient.api.getLoyaltySettings() }
        } else null

        val lookupsRes = lookupsDef?.await()
        val enumsRes = enumsDef?.await()
        val itemsRes = itemsDef?.await()
        val customersRes = customersDef?.await()
        val suppliersRes = suppliersDef?.await()
        val employeesRes = employeesDef?.await()
        val salesRes = salesDef?.await()
        val salesDashRes = salesDashDef?.await()
        val salesByPaymentRes = salesByPaymentDef?.await()
        val receivablesRes = receivablesDef?.await()
        val purchasesRes = purchasesDef?.await()
        val pendingPosRes = pendingPosDef?.await()
        val payablesRes = payablesDef?.await()
        val saleReturnsRes = saleReturnsDef?.await()
        val purchaseReturnsRes = purchaseReturnsDef?.await()
        val girosRes = girosDef?.await()
        val loyaltyRes = loyaltyDef?.await()

        val conditionalErrors = listOfNotNull(
            (lookupsRes as? ConditionalJsonResult.Failure)?.error,
            (enumsRes as? ConditionalJsonResult.Failure)?.error,
            (itemsRes as? ConditionalJsonResult.Failure)?.error
        )
        val regularResults = listOfNotNull(
            customersRes, suppliersRes, employeesRes,
            salesRes, salesDashRes, salesByPaymentRes, receivablesRes, purchasesRes, pendingPosRes, payablesRes,
            saleReturnsRes, purchaseReturnsRes, girosRes, loyaltyRes
        )

        val unauth = (conditionalErrors + regularResults).filterIsInstance<ApiResult.Unauthorized>().firstOrNull()
        if (unauth != null) return@coroutineScope unauth

        val attemptedCount = listOfNotNull(lookupsRes, enumsRes, itemsRes).size + regularResults.size
        val okCount = listOfNotNull(lookupsRes, enumsRes, itemsRes).count { it !is ConditionalJsonResult.Failure } +
            regularResults.count { it is ApiResult.Success }
        if (attemptedCount > 0 && okCount == 0 && newVersions == null) {
            val allErrors = conditionalErrors + regularResults
            val firstErr = allErrors.filterIsInstance<ApiResult.NetworkError>().firstOrNull()
                ?: allErrors.filterIsInstance<ApiResult.HttpError>().firstOrNull()?.let { ApiResult.NetworkError(it.message) }
                ?: ApiResult.NetworkError("Gagal menyinkronkan data dari server.")
            return@coroutineScope firstErr
        }

        val warnings = mutableListOf<String>()
        var itemsCount = 0
        var customersCount = 0
        var suppliersCount = 0
        var employeesCount = 0
        var salesCount = 0
        var purchasesCount = 0
        var returnsCount = 0
        var girosCount = 0

        // Parse Pemasok terlebih dahulu agar kamus lookup memiliki daftar lengkap Pemasok + /api/master/lookups
        var parsedSuppliersForLookup: List<SupplierEntity>? = null
        if (suppliersRes != null) {
            if (suppliersRes is ApiResult.Success) {
                val parsed = KasirDtoMappers.parseSuppliers(suppliersRes.data)
                dao.replaceAllSuppliers(parsed)
                suppliersCount = parsed.size
                parsedSuppliersForLookup = parsed
            } else {
                warnings += "Pemasok"
            }
        } else {
            suppliersCount = dao.observeSuppliers().first().size
        }

        val rawLookupsJson = (lookupsRes as? ConditionalJsonResult.Modified)?.body
        if (lookupsRes is ConditionalJsonResult.Modified) {
            SyncCacheState.lookupsEtag = lookupsRes.etag
        }
        val suppliersForLookup = parsedSuppliersForLookup ?: dao.observeSuppliers().first()
        if (rawLookupsJson != null || parsedSuppliersForLookup != null) {
            MasterLookupStore.updateFromJson(rawLookupsJson, suppliersForLookup)
        }
        when (enumsRes) {
            is ConditionalJsonResult.Modified -> {
                SyncCacheState.enumsEtag = enumsRes.etag
                MasterLookupStore.updateEnumsFromJson(enumsRes.body)
            }
            is ConditionalJsonResult.Failure -> warnings += "Enums"
            ConditionalJsonResult.NotModified, null -> Unit
        }
        val activeLookups = MasterLookupStore.current

        when (itemsRes) {
            is ConditionalJsonResult.Modified -> {
                SyncCacheState.itemsEtag = itemsRes.etag
                val existingCreatedById = dao.observeItems().first()
                    .associate { it.id to it.createdAtIso }
                val parsed = KasirDtoMappers.parseItems(itemsRes.body, activeLookups).map { item ->
                    if (item.createdAtIso.isBlank()) {
                        val prevTs = existingCreatedById[item.id].orEmpty()
                        if (prevTs.isNotBlank()) item.copy(createdAtIso = prevTs) else item
                    } else item
                }
                dao.replaceAllItems(parsed)
                itemsCount = parsed.size
            }
            ConditionalJsonResult.NotModified, null -> {
                itemsCount = dao.countItems()
            }
            is ConditionalJsonResult.Failure -> warnings += "Barang"
        }

        if (customersRes != null) {
            if (customersRes is ApiResult.Success) {
                val parsed = KasirDtoMappers.parseCustomers(customersRes.data)
                dao.replaceAllCustomers(parsed)
                customersCount = parsed.size
            } else {
                warnings += "Pelanggan"
            }
        } else {
            customersCount = dao.observeCustomers().first().size
        }

        if (employeesRes != null) {
            if (employeesRes is ApiResult.Success) {
                val parsed = KasirDtoMappers.parseEmployees(employeesRes.data)
                dao.replaceAllEmployees(parsed)
                employeesCount = parsed.size
            } else {
                warnings += "Karyawan"
            }
        } else {
            employeesCount = dao.observeEmployees().first().size
        }

        var salesTotalCount = 0
        var salesHasMore = false
        var salesMeta: KasirDtoMappers.SalesSummaryMeta? = null
        var syncReceivableMeta: Map<String, ReceivableCreditMeta> = emptyMap()
        if (!needSales) {
            val cachedSales = dao.observeSales().first()
            salesCount = cachedSales.size
            salesTotalCount = cachedSales.size
        } else if (salesRes is ApiResult.Success || receivablesRes is ApiResult.Success) {
            val salesRaw = (salesRes as? ApiResult.Success)?.data.orEmpty()
            val receivablesRaw = (receivablesRes as? ApiResult.Success)?.data
            syncReceivableMeta = KasirDtoMappers.parseReceivableCreditMetaMap(receivablesRaw)
            val returnedSalesRows = if (salesRaw.isNotBlank()) {
                FlexibleJson.extractArray(salesRaw, "sales", "items", "data").count { n ->
                    val id = n.str("notrans", "noTrans", "noFaktur", "id", default = "")
                    id.isNotBlank() && !BundleAndReturnRules.isReturnSalesId(id)
                }
            } else 0
            val pageMeta = KasirDtoMappers.parseSalesPagination(
                salesRawJson = salesRaw,
                returnedRows = returnedSalesRows,
                page = 1,
                limit = 100
            )
            salesMeta = KasirDtoMappers.parseSalesSummaryMeta(
                salesRawJson = salesRaw,
                dashboardRawJson = (salesDashRes as? ApiResult.Success)?.data,
                receivablesRawJson = receivablesRaw,
                salesByPaymentRawJson = (salesByPaymentRes as? ApiResult.Success)?.data
            )
            val existingSummaryById = dao.observeSales().first().associate { it.id to it.itemsSummary }
            val parsed = KasirDtoMappers.parseSales(
                salesRawJson = salesRaw,
                receivablesRawJson = receivablesRaw
            ).map { s ->
                if (s.itemsSummary.isBlank() && !existingSummaryById[s.id].isNullOrBlank()) {
                    s.copy(itemsSummary = existingSummaryById[s.id].orEmpty())
                } else s
            }
            dao.replaceAllSales(parsed)
            salesCount = parsed.size
            salesTotalCount = maxOf(pageMeta.total, salesMeta.totalCount, parsed.size)
            salesHasMore = pageMeta.hasMore
        } else {
            warnings += "Penjualan"
        }

        var purchasingMeta: KasirDtoMappers.PurchasingSummaryMeta? = null
        var poTotalCount = 0
        var poHasMore = false
        if (!needPurchasing) {
            val cachedPos = dao.observePurchaseOrders().first()
            purchasesCount = cachedPos.size
            poTotalCount = cachedPos.size
        } else if (purchasesRes is ApiResult.Success || pendingPosRes is ApiResult.Success || payablesRes is ApiResult.Success) {
            val allRaw = (purchasesRes as? ApiResult.Success)?.data.orEmpty()
            val pendingRaw = (pendingPosRes as? ApiResult.Success)?.data
            val payablesRaw = (payablesRes as? ApiResult.Success)?.data
            val returnedPurchaseRows = if (allRaw.isNotBlank()) {
                FlexibleJson.extractArray(allRaw, "receipts", "orders", "purchases", "items", "data").count { n ->
                    val poNo = n.str("notrans", "noTrans", "poNumber", "noFaktur", "id", default = "")
                    poNo.isNotBlank() && !BundleAndReturnRules.isReturnPurchaseId(poNo)
                }
            } else 0
            val poPageMeta = KasirDtoMappers.parsePurchasingPagination(
                receiptsRawJson = allRaw,
                returnedRows = returnedPurchaseRows,
                page = 1,
                limit = 100
            )
            purchasingMeta = KasirDtoMappers.mergePurchasingSummaryMeta(
                allRawJson = allRaw,
                pendingRawJson = pendingRaw,
                payablesRawJson = payablesRaw,
                lookups = activeLookups
            )

            val existingSummaryByNo = dao.observePurchaseOrders().first().associate { it.poNumber to it.itemsSummary }
            val parsed = KasirDtoMappers.parsePurchaseOrders(
                receiptsRawJson = allRaw,
                payablesRawJson = payablesRaw,
                pendingPosRawJson = pendingRaw,
                lookups = activeLookups
            ).map { po ->
                if (po.itemsSummary.isBlank() && !existingSummaryByNo[po.poNumber].isNullOrBlank()) {
                    po.copy(itemsSummary = existingSummaryByNo[po.poNumber].orEmpty())
                } else po
            }
            dao.replaceAllPurchaseOrders(parsed)
            purchasesCount = purchasingMeta.total
            poTotalCount = maxOf(poPageMeta.total, purchasingMeta.total, parsed.size)
            poHasMore = poPageMeta.hasMore
        } else {
            warnings += "Pembelian"
        }

        if (saleReturnsRes is ApiResult.Success || purchaseReturnsRes is ApiResult.Success) {
            val combined = buildList {
                if (saleReturnsRes is ApiResult.Success) {
                    addAll(KasirDtoMappers.parseReturns(saleReturnsRes.data, "SALE"))
                }
                if (purchaseReturnsRes is ApiResult.Success) {
                    addAll(KasirDtoMappers.parseReturns(purchaseReturnsRes.data, "PURCHASE"))
                }
            }
            dao.replaceAllReturns(combined)
            returnsCount = combined.size
        }

        if (girosRes is ApiResult.Success) {
            val parsed = KasirDtoMappers.parseGiros(girosRes.data)
            dao.replaceAllBilyetGiros(parsed)
            girosCount = parsed.size
        }

        if (newVersions != null && warnings.isEmpty()) {
            SyncCacheState.lastVersions = newVersions
            SyncCacheState.lastPeriodKey = periodKey
        }

        val parsedLoyalty = (loyaltyRes as? ApiResult.Success)?.let { KasirDtoMappers.parseLoyaltySettings(it.data) }

        ApiResult.Success(
            SyncSummary(
                items = itemsCount,
                customers = customersCount,
                suppliers = suppliersCount,
                employees = employeesCount,
                sales = salesCount,
                salesTotalCount = salesTotalCount,
                salesHasMore = salesHasMore,
                salesMeta = salesMeta,
                receivableMeta = syncReceivableMeta,
                purchases = purchasesCount,
                poTotalCount = poTotalCount,
                poHasMore = poHasMore,
                returns = returnsCount,
                giros = girosCount,
                purchasingMeta = purchasingMeta,
                loyaltySettings = parsedLoyalty,
                masterLookupsJson = rawLookupsJson,
                warnings = warnings
            )
        )
    } }

    /**
     * Memuat ulang daftar PO/GRN + ringkasan meta resmi + retur dari server sesuai filter periode
     * dengan dukungan paginasi bertahap (infinite scroll & pencarian menyeluruh).
     */
    suspend fun fetchPurchasingForPeriod(
        periodFilter: String,
        page: Int = 1,
        limit: Int = 100,
        customFromIso: String = "",
        customToIso: String = ""
    ): ApiResult<PurchasingPageResult> = withContext(Dispatchers.Default) { coroutineScope {
        if (!apiClient.hasToken()) {
            return@coroutineScope ApiResult.Unauthorized("Belum ada token sesi.")
        }
        val (fromIso, toIso) = FilterDateUtils.dateRangeForPeriod(periodFilter, customFromIso, customToIso)
        val (allTimeFromIso, allTimeToIso) = FilterDateUtils.dateRangeForPeriod("Semua")
        val allDef = async {
            safeJsonCall {
                apiClient.api.getPurchaseReceipts(
                    status = "all",
                    from = fromIso,
                    to = toIso,
                    page = page,
                    limit = limit
                )
            }
        }
        val pendingDef = if (page == 1) {
            async {
                safeJsonCall {
                    apiClient.api.getPurchaseReceipts(
                        status = "po",
                        from = allTimeFromIso,
                        to = allTimeToIso,
                        page = 1,
                        limit = 200
                    )
                }
            }
        } else null
        val payablesDef = if (page == 1) {
            async { safeJsonCall { apiClient.api.getPayables(status = "all") } }
        } else null
        val returnsDef = if (page == 1) {
            async { safeJsonCall { apiClient.api.getPurchaseReturnsReport(from = fromIso, to = toIso) } }
        } else null

        val allRes = allDef.await()
        val pendingRes = pendingDef?.await()
        val payablesRes = payablesDef?.await()
        val returnsRes = returnsDef?.await()

        val results = listOfNotNull(allRes, pendingRes, payablesRes, returnsRes)
        results.filterIsInstance<ApiResult.Unauthorized>().firstOrNull()?.let { return@coroutineScope it }

        if (allRes !is ApiResult.Success && pendingRes !is ApiResult.Success) {
            val err = results.filterIsInstance<ApiResult.NetworkError>().firstOrNull()
                ?: results.filterIsInstance<ApiResult.HttpError>().firstOrNull()
                ?: ApiResult.NetworkError("Gagal memuat data pembelian.")
            return@coroutineScope err
        }

        val allRaw = (allRes as? ApiResult.Success)?.data.orEmpty()
        val pendingRaw = (pendingRes as? ApiResult.Success)?.data
        val payablesRaw = (payablesRes as? ApiResult.Success)?.data
        val activeLookups = MasterLookupStore.current
        val returnedPurchaseRows = if (allRaw.isNotBlank()) {
            FlexibleJson.extractArray(allRaw, "receipts", "orders", "purchases", "items", "data").count { n ->
                val poNo = n.str("notrans", "noTrans", "poNumber", "noFaktur", "id", default = "")
                poNo.isNotBlank() && !BundleAndReturnRules.isReturnPurchaseId(poNo)
            }
        } else 0
        val pageMeta = KasirDtoMappers.parsePurchasingPagination(
            receiptsRawJson = allRaw,
            returnedRows = returnedPurchaseRows,
            page = page,
            limit = limit
        )
        val summaryMeta = if (page == 1) {
            KasirDtoMappers.mergePurchasingSummaryMeta(
                allRawJson = allRaw,
                pendingRawJson = pendingRaw,
                payablesRawJson = payablesRaw,
                lookups = activeLookups
            )
        } else {
            (allRes as? ApiResult.Success)?.let { KasirDtoMappers.parsePurchasingMeta(it.data) }
                ?: KasirDtoMappers.PurchasingSummaryMeta()
        }

        val existingList = dao.observePurchaseOrders().first()
        val existingSummaryByNo = existingList.associate { it.poNumber to it.itemsSummary }
        val existingByNo = existingList.associateBy { it.poNumber }

        val parsed = KasirDtoMappers.parsePurchaseOrders(
            receiptsRawJson = allRaw,
            payablesRawJson = payablesRaw,
            pendingPosRawJson = pendingRaw,
            lookups = activeLookups
        ).map { po ->
            val prev = existingByNo[po.poNumber]
            val withSummary = if (po.itemsSummary.isBlank() && !existingSummaryByNo[po.poNumber].isNullOrBlank()) {
                po.copy(itemsSummary = existingSummaryByNo[po.poNumber].orEmpty())
            } else po
            if (page > 1 && prev != null && prev.remainingDebt > 0L && withSummary.remainingDebt == 0L) {
                withSummary.copy(
                    paidAmount = prev.paidAmount,
                    dueDateIso = prev.dueDateIso,
                    status = prev.status
                )
            } else {
                withSummary
            }
        }

        if (page == 1) {
            dao.replaceAllPurchaseOrders(parsed)
            if (returnsRes is ApiResult.Success) {
                val parsedReturns = KasirDtoMappers.parseReturns(returnsRes.data, "PURCHASE")
                dao.replaceReturnsByType("PURCHASE", parsedReturns)
            }
        } else if (parsed.isNotEmpty()) {
            dao.upsertPurchaseOrders(parsed)
        }

        val totalLoadedNow = if (page == 1) parsed.size else (existingList.map { it.poNumber }.toSet() + parsed.map { it.poNumber }).size
        val hasMore = if (page > 1 && returnedPurchaseRows == 0) false else pageMeta.hasMore

        ApiResult.Success(
            PurchasingPageResult(
                loadedCount = parsed.size,
                page = page,
                totalCount = maxOf(pageMeta.total, summaryMeta.total, totalLoadedNow),
                hasMore = hasMore,
                meta = summaryMeta
            )
        )
    } }

    /**
     * Memuat daftar transaksi penjualan, KPI server, rincian cara bayar, retur jual, dan piutang
     * dengan dukungan paginasi (infinite scroll & pencarian menyeluruh).
     */
    suspend fun fetchSalesForPeriod(
        periodFilter: String,
        page: Int = 1,
        limit: Int = 100,
        customFromIso: String = "",
        customToIso: String = ""
    ): ApiResult<SalesPageResult> = withContext(Dispatchers.Default) { coroutineScope {
        if (!apiClient.hasToken()) {
            return@coroutineScope ApiResult.Unauthorized("Belum ada token sesi.")
        }
        val (fromIso, toIso) = FilterDateUtils.dateRangeForPeriod(periodFilter, customFromIso, customToIso)
        val salesDef = async {
            safeJsonCall {
                apiClient.api.getSales(
                    from = fromIso,
                    to = toIso,
                    page = page,
                    limit = limit
                )
            }
        }
        val dashDef = if (page == 1) {
            async {
                safeJsonCall {
                    apiClient.api.getDashboardReport(
                        from = "$fromIso 00:00:00",
                        to = "$toIso 23:59:59"
                    )
                }
            }
        } else null
        val salesByPaymentDef = if (page == 1) {
            async {
                safeJsonCall {
                    apiClient.api.getAnalyticsReport(
                        reportKey = "sales-by-payment",
                        from = "$fromIso 00:00:00",
                        to = "$toIso 23:59:59",
                        limit = 100
                    )
                }
            }
        } else null
        val receivablesDef = if (page == 1) {
            async { safeJsonCall { apiClient.api.getReceivables(status = "all") } }
        } else null
        val returnsDef = if (page == 1) {
            async { safeJsonCall { apiClient.api.getSaleReturnsReport(from = fromIso, to = toIso) } }
        } else null

        val salesRes = salesDef.await()
        val dashRes = dashDef?.await()
        val salesByPaymentRes = salesByPaymentDef?.await()
        val receivablesRes = receivablesDef?.await()
        val returnsRes = returnsDef?.await()

        val results = listOfNotNull(salesRes, dashRes, salesByPaymentRes, receivablesRes, returnsRes)
        results.filterIsInstance<ApiResult.Unauthorized>().firstOrNull()?.let { return@coroutineScope it }

        if (salesRes !is ApiResult.Success && receivablesRes !is ApiResult.Success) {
            val err = results.filterIsInstance<ApiResult.NetworkError>().firstOrNull()
                ?: results.filterIsInstance<ApiResult.HttpError>().firstOrNull()
                ?: ApiResult.NetworkError("Gagal memuat data penjualan.")
            return@coroutineScope err
        }

        val salesRaw = (salesRes as? ApiResult.Success)?.data.orEmpty()
        val receivablesRaw = (receivablesRes as? ApiResult.Success)?.data
        val returnedSalesRows = if (salesRaw.isNotBlank()) {
            FlexibleJson.extractArray(salesRaw, "sales", "items", "data").count { n ->
                val id = n.str("notrans", "noTrans", "noFaktur", "id", default = "")
                id.isNotBlank() && !BundleAndReturnRules.isReturnSalesId(id)
            }
        } else 0
        val pageMeta = KasirDtoMappers.parseSalesPagination(
            salesRawJson = salesRaw,
            returnedRows = returnedSalesRows,
            page = page,
            limit = limit
        )
        val summaryMeta = if (page == 1) {
            KasirDtoMappers.parseSalesSummaryMeta(
                salesRawJson = salesRaw,
                dashboardRawJson = (dashRes as? ApiResult.Success)?.data,
                receivablesRawJson = receivablesRaw,
                salesByPaymentRawJson = (salesByPaymentRes as? ApiResult.Success)?.data
            )
        } else null

        val existingList = dao.observeSales().first()
        val existingSummaryById = existingList.associate { it.id to it.itemsSummary }
        val existingById = existingList.associateBy { it.id }

        val parsed = KasirDtoMappers.parseSales(
            salesRawJson = salesRaw,
            receivablesRawJson = receivablesRaw
        ).map { s ->
            val prev = existingById[s.id]
            val withSummary = if (s.itemsSummary.isBlank() && !existingSummaryById[s.id].isNullOrBlank()) {
                s.copy(itemsSummary = existingSummaryById[s.id].orEmpty())
            } else s
            if (page > 1 && prev != null && prev.remainingBalance > 0L && withSummary.remainingBalance == 0L) {
                withSummary.copy(paidAmount = prev.paidAmount, dueDateIso = prev.dueDateIso, status = prev.status)
            } else {
                withSummary
            }
        }

        if (page == 1) {
            dao.replaceAllSales(parsed)
            if (returnsRes is ApiResult.Success) {
                val parsedReturns = KasirDtoMappers.parseReturns(returnsRes.data, "SALE")
                dao.replaceReturnsByType("SALE", parsedReturns)
            }
        } else if (parsed.isNotEmpty()) {
            dao.upsertSales(parsed)
        }
        val totalLoadedNow = if (page == 1) parsed.size else (existingList.map { it.id }.toSet() + parsed.map { it.id }).size
        val hasMore = if (page > 1 && returnedSalesRows == 0) false else pageMeta.hasMore

        val receivableMeta = if (page == 1 && receivablesRaw != null) {
            KasirDtoMappers.parseReceivableCreditMetaMap(receivablesRaw)
        } else emptyMap()
        ApiResult.Success(
            SalesPageResult(
                loadedCount = parsed.size,
                page = page,
                totalCount = maxOf(pageMeta.total, summaryMeta?.totalCount ?: 0, totalLoadedNow),
                hasMore = hasMore,
                meta = summaryMeta,
                receivableMeta = receivableMeta
            )
        )
    } }

    suspend fun pushLoyaltySettings(settings: LoyaltySettings): MutationResult {
        if (!apiClient.hasToken()) return MutationResult(syncedRemote = false)
        return when (val res = safeJsonCall { apiClient.api.updateLoyaltySettings(KasirDtoMappers.toLoyaltySettingsDto(settings)) }) {
            is ApiResult.Success -> MutationResult(syncedRemote = true)
            is ApiResult.NetworkError -> MutationResult(syncedRemote = false, message = "Tersimpan lokal (${res.message})")
            is ApiResult.HttpError -> MutationResult(syncedRemote = false, rejected = true, message = res.message)
            is ApiResult.Unauthorized -> MutationResult(syncedRemote = false, rejected = true, message = res.message)
        }
    }

    // ─── Local Seed & Cache Reset ────────────────────────────────────────────
    suspend fun ensureSeeded() = withContext(Dispatchers.Default) {
        if (dao.countItems() == 0) {
            seedAll()
        }
    }

    suspend fun clearAllLocalTables() = withContext(Dispatchers.Default) {
        dao.clearItems()
        dao.clearCustomers()
        dao.clearSuppliers()
        dao.clearEmployees()
        dao.clearSales()
        dao.clearPurchaseOrders()
        dao.clearReturns()
        dao.clearInstallments()
        dao.clearBilyetGiros()
        dao.clearPurchasePriceHistory()
    }

    suspend fun resetToSeed() = withContext(Dispatchers.Default) {
        clearAllLocalTables()
        seedAll()
    }

    private suspend fun seedAll() {
        dao.upsertItems(SeedData.items)
        dao.upsertCustomers(SeedData.customers)
        dao.upsertSuppliers(SeedData.suppliers)
        dao.upsertEmployees(SeedData.employees)
        dao.upsertSales(SeedData.sales)
        dao.upsertPurchaseOrders(SeedData.purchaseOrders)
        dao.upsertReturns(SeedData.transactionReturns)
        dao.upsertInstallments(SeedData.installments)
        dao.upsertBilyetGiros(SeedData.bilyetGiros)
    }

    // ─── Master CRUD + Bulk (Remote-first + Room Cache) ──────────────────────
    suspend fun saveItem(item: MasterItemEntity): MutationResult {
        val enrichedItem = if (item.createdAtIso.isBlank()) {
            val existingTs = dao.observeItems().first()
                .firstOrNull { it.id == item.id }
                ?.createdAtIso
                .orEmpty()
            item.copy(createdAtIso = existingTs.ifBlank { FlexibleJson.nowIsoDateTime() })
        } else {
            item
        }
        val remote = runRemoteMutation {
            apiClient.api.upsertItem(KasirDtoMappers.toUpsertItemRequest(enrichedItem))
        }
        if (!remote.rejected) dao.upsertItem(enrichedItem)
        return remote
    }

    suspend fun saveCustomer(customer: CustomerEntity): MutationResult {
        val remote = runRemoteMutation {
            apiClient.api.upsertCustomer(KasirDtoMappers.toUpsertCustomerRequest(customer))
        }
        if (!remote.rejected) dao.upsertCustomer(customer)
        return remote
    }

    suspend fun applyCustomerBulkPatch(
        currentCustomers: List<CustomerEntity>,
        ids: Set<String>,
        patch: CustomerBulkPatch
    ): MutationResult {
        val target = if (ids.isNotEmpty()) currentCustomers.filter { it.id in ids } else currentCustomers
        val targetIds = target.map { it.id }
        if (targetIds.isEmpty()) return MutationResult()

        var remote = MutationResult()
        if (apiClient.hasToken()) {
            if (patch.tier != null || patch.pointsEnabled != null || patch.discountEnabled != null) {
                remote = runRemoteMutation {
                    apiClient.api.bulkCustomerOptions(KasirDtoMappers.toCustomerBulkOptionsRequest(targetIds, patch))
                }
                if (remote.rejected) return remote
            }
            if (patch.isActive != null) {
                remote = runRemoteMutation {
                    apiClient.api.bulkCustomerStatus(PartnerBulkStatusRequest(codes = targetIds, aktif = patch.isActive))
                }
                if (remote.rejected) return remote
            }
        }

        val updated = target.map { c ->
            c.copy(
                tier = patch.tier ?: c.tier,
                pointsEnabled = patch.pointsEnabled ?: c.pointsEnabled,
                discountEnabled = patch.discountEnabled ?: c.discountEnabled,
                isActive = patch.isActive ?: c.isActive
            )
        }
        if (updated.isNotEmpty()) dao.upsertCustomers(updated)
        return remote
    }

    suspend fun saveSupplier(supplier: SupplierEntity): MutationResult {
        val remote = runRemoteMutation {
            apiClient.api.upsertSupplier(KasirDtoMappers.toUpsertSupplierRequest(supplier))
        }
        if (!remote.rejected) dao.upsertSupplier(supplier)
        return remote
    }

    suspend fun applySupplierBulkPatch(
        currentSuppliers: List<SupplierEntity>,
        ids: Set<String>,
        patch: SupplierBulkPatch
    ): MutationResult {
        val targets = currentSuppliers.filter { it.id in ids }
        if (targets.isEmpty()) return MutationResult()

        var remote = MutationResult()
        if (apiClient.hasToken() && patch.isActive != null) {
            remote = runRemoteMutation {
                apiClient.api.bulkSupplierStatus(PartnerBulkStatusRequest(codes = targets.map { it.id }, aktif = patch.isActive))
            }
            if (remote.rejected) return remote
        }

        val updated = targets.map { s ->
            s.copy(
                terms = patch.terms ?: s.terms,
                city = patch.city ?: s.city,
                isActive = patch.isActive ?: s.isActive
            )
        }
        if (updated.isNotEmpty()) dao.upsertSuppliers(updated)
        return remote
    }

    suspend fun saveEmployee(employee: EmployeeEntity): MutationResult {
        val remote = runRemoteMutation {
            apiClient.api.upsertEmployee(KasirDtoMappers.toUpsertEmployeeRequest(employee))
        }
        if (!remote.rejected) dao.upsertEmployee(employee)
        return remote
    }

    suspend fun applyEmployeeBulkPatch(
        currentEmployees: List<EmployeeEntity>,
        ids: Set<String>,
        patch: EmployeeBulkPatch
    ): MutationResult {
        val targets = currentEmployees.filter { it.id in ids }
        if (targets.isEmpty()) return MutationResult()

        var remote = MutationResult()
        if (apiClient.hasToken()) {
            if (patch.commissionEnabled != null || patch.commissionBasis != null || patch.commissionPct != null) {
                remote = runRemoteMutation {
                    apiClient.api.bulkEmployeeCommission(KasirDtoMappers.toEmployeeBulkCommissionRequest(ids, patch))
                }
                if (remote.rejected) return remote
            }
            if (patch.isActive != null) {
                remote = runRemoteMutation {
                    apiClient.api.bulkEmployeeStatus(PartnerBulkStatusRequest(codes = ids.toList(), aktif = patch.isActive))
                }
                if (remote.rejected) return remote
            }
        }

        val updated = targets.map { e ->
            val nextCommEnabled = patch.commissionEnabled ?: e.commissionEnabled
            e.copy(
                role = patch.role ?: e.role,
                shift = patch.shift ?: e.shift,
                commissionEnabled = nextCommEnabled,
                commissionBasis = if (nextCommEnabled) (patch.commissionBasis ?: e.commissionBasis) else e.commissionBasis,
                commissionPct = if (nextCommEnabled) (patch.commissionPct ?: e.commissionPct) else 0.0,
                isActive = patch.isActive ?: e.isActive
            )
        }
        if (updated.isNotEmpty()) dao.upsertEmployees(updated)
        return remote
    }

    suspend fun deleteItemsByIds(ids: Set<String>): MutationResult {
        if (ids.isEmpty()) return MutationResult()
        val remote = runRemoteMutation {
            if (ids.size == 1) apiClient.api.deleteItem(ids.first())
            else apiClient.api.bulkDeleteItems(BulkDeleteRequest(codes = ids.toList()))
        }
        if (!remote.rejected) dao.deleteItemsByIds(ids.toList())
        return remote
    }

    suspend fun deleteCustomersByIds(ids: Set<String>): MutationResult {
        if (ids.isEmpty()) return MutationResult()
        val remote = runRemoteMutation {
            if (ids.size == 1) apiClient.api.deleteCustomer(ids.first())
            else apiClient.api.bulkCustomerDelete(PartnerBulkDeleteRequest(codes = ids.toList()))
        }
        if (!remote.rejected) dao.deleteCustomersByIds(ids.toList())
        return remote
    }

    suspend fun deleteSuppliersByIds(ids: Set<String>): MutationResult {
        if (ids.isEmpty()) return MutationResult()
        val remote = runRemoteMutation {
            if (ids.size == 1) apiClient.api.deleteSupplier(ids.first())
            else apiClient.api.bulkSupplierDelete(PartnerBulkDeleteRequest(codes = ids.toList()))
        }
        if (!remote.rejected) dao.deleteSuppliersByIds(ids.toList())
        return remote
    }

    suspend fun deleteEmployeesByIds(ids: Set<String>): MutationResult {
        if (ids.isEmpty()) return MutationResult()
        val remote = runRemoteMutation {
            if (ids.size == 1) apiClient.api.deleteEmployee(ids.first())
            else apiClient.api.bulkEmployeeDelete(PartnerBulkDeleteRequest(codes = ids.toList()))
        }
        if (!remote.rejected) dao.deleteEmployeesByIds(ids.toList())
        return remote
    }

    // ─── Transactions: Sales, Purchasing, GRN, Returns, Giro, Opname ─────────
    suspend fun saveSale(sale: SaleEntity) = dao.upsertSale(sale)

    suspend fun savePurchaseOrder(
        po: PurchaseOrderEntity,
        catalogItems: List<MasterItemEntity> = emptyList(),
        suppliersList: List<SupplierEntity> = emptyList(),
        receiveImmediately: Boolean = false,
        noFaktur: String? = null,
        potongan: Long = 0L,
        biayaLain: Long = 0L,
        jmlBayar: Long? = null,
        jmlCicilan: Int = 0
    ): MutationResult {
        val supplierCode = suppliersList.firstOrNull {
            it.name.equals(po.supplier, ignoreCase = true) || it.id.equals(po.supplier, ignoreCase = true)
        }?.id ?: MasterLookupStore.current.resolveSupplierCode(po.supplier).ifBlank { po.supplier }

        val whCode = MasterLookupStore.current.resolveWarehouseCodeOrFallback(po.warehouse)
        val normalizedPayment = PurchaseAutoMasterCoordinator.normalizePaymentMethod(po.paymentMethod)

        val purchaseItems = po.itemsList.mapNotNull { line ->
            val parsed = parseQtyAndName(line) ?: return@mapNotNull null
            val matched = catalogItems.firstOrNull {
                it.name.equals(parsed.second, ignoreCase = true) ||
                    parsed.second.contains(it.name, ignoreCase = true) ||
                    it.name.contains(parsed.second, ignoreCase = true)
            } ?: return@mapNotNull null
            PurchaseItemRequest(
                kodeBarang = matched.id,
                qty = parsed.first.toDouble(),
                hargaBeli = matched.cost.toDouble(),
                hargaJual = matched.price.takeIf { it > 0L }?.toDouble()
            )
        }

        val effectiveBayar = jmlBayar ?: if (receiveImmediately && normalizedPayment.equals("Cash", ignoreCase = true)) {
            po.total
        } else {
            0L
        }

        val remote = if (apiClient.hasToken() && purchaseItems.isNotEmpty()) {
            val req = CreatePurchaseRequest(
                kodePemasok = supplierCode,
                noFaktur = noFaktur?.trim()?.take(40)?.ifBlank { null } ?: if (receiveImmediately) null else po.poNumber,
                caraBayar = normalizedPayment,
                keterangan = po.notes.trim().take(200).ifBlank { null },
                kodeGudang = whCode,
                potongan = potongan.coerceAtLeast(0L).toDouble(),
                biayaLain = biayaLain.coerceAtLeast(0L).toDouble(),
                jmlBayar = effectiveBayar.coerceAtLeast(0L).toDouble(),
                jmlCicilan = jmlCicilan.coerceAtLeast(1),
                tglJatuhTempo = FlexibleJson.toIsoDateTimeOrNull(po.dueDateIso),
                isOrderOnly = !receiveImmediately,
                items = purchaseItems
            )
            val idemScope = if (receiveImmediately) "receipt_${po.poNumber}" else "po_${po.poNumber}"
            val idemKey = IdempotencyKeys.keyFor(idemScope)
            val result = runRemoteMutation {
                if (receiveImmediately) apiClient.api.createPurchaseReceipt(req, idempotencyKey = idemKey)
                else apiClient.api.createPurchaseOrder(req, idempotencyKey = idemKey)
            }
            if (result.syncedRemote) IdempotencyKeys.clear(idemScope)
            result
        } else {
            MutationResult()
        }

        if (!remote.rejected) {
            dao.upsertPurchaseOrder(po)
            if (receiveImmediately) {
                val historyEntries = purchaseItems.mapNotNull { pi ->
                    val unitPrice = pi.hargaBeli.roundToLong()
                    if (unitPrice <= 0L) return@mapNotNull null
                    val itemName = catalogItems.firstOrNull { it.id == pi.kodeBarang }?.name ?: pi.kodeBarang
                    PurchasePriceHistoryEntity(
                        itemId = pi.kodeBarang,
                        itemName = itemName,
                        lastUnitPrice = unitPrice,
                        lastSupplier = po.supplier,
                        updatedAtIso = po.dateIso
                    )
                }
                if (historyEntries.isNotEmpty()) {
                    dao.upsertPurchasePriceHistory(historyEntries)
                }
            }
        }
        return remote
    }

    suspend fun receivePurchaseOrders(
        targets: List<PurchaseOrderEntity>,
        catalogItems: List<MasterItemEntity>,
        kodeGudang: String? = null,
        receiveDetail: com.example.data.api.ReceiveOrderRequest? = null
    ): Pair<Int, MutationResult> {
        val pending = targets.filter { it.status != "Diterima" }
        if (pending.isEmpty()) return 0 to MutationResult()

        val whCode = MasterLookupStore.current.resolveWarehouseCodeOrFallback(receiveDetail?.kodeGudang ?: kodeGudang)
        val normalizedDetail = receiveDetail?.copy(
            kodeGudang = whCode,
            caraBayar = receiveDetail.caraBayar?.let { PurchaseAutoMasterCoordinator.normalizePaymentMethod(it) },
            jmlCicilan = receiveDetail.jmlCicilan.coerceAtLeast(1),
            tglJatuhTempo = FlexibleJson.toIsoDateTimeOrNull(receiveDetail.tglJatuhTempo)
        )
        val idemScope = "receive_${pending.joinToString("_") { it.poNumber }}"
        val idemKey = IdempotencyKeys.keyFor(idemScope)
        val remote = runRemoteMutation {
            if (pending.size == 1) {
                apiClient.api.receivePurchaseOrder(
                    notrans = pending.first().poNumber,
                    kodeGudang = whCode,
                    request = normalizedDetail,
                    idempotencyKey = idemKey
                )
            } else {
                apiClient.api.bulkReceivePurchaseOrders(
                    BulkReceiveRequest(notransList = pending.map { it.poNumber }, kodeGudang = whCode),
                    idempotencyKey = idemKey
                )
            }
        }
        if (remote.syncedRemote) IdempotencyKeys.clear(idemScope)
        if (remote.rejected) return 0 to remote

        val stockMap = catalogItems.associate { it.id to it.stock }.toMutableMap()
        val itemsByName = catalogItems.associateBy { it.name.lowercase() }

        val updatedPos = pending.map { po ->
            po.itemsList.forEach { line ->
                val parsed = parseQtyAndName(line)
                if (parsed != null) {
                    val matched = itemsByName[parsed.second.lowercase()]
                        ?: catalogItems.firstOrNull {
                            parsed.second.contains(it.name, ignoreCase = true) ||
                                it.name.contains(parsed.second, ignoreCase = true)
                        }
                    if (matched != null) {
                        stockMap[matched.id] = (stockMap[matched.id] ?: matched.stock) + parsed.first
                    }
                }
            }
            val paid = if (po.paymentMethod.equals("Cash", ignoreCase = true) || po.paymentMethod.equals("Tunai", ignoreCase = true)) po.total else po.paidAmount
            po.copy(status = "Diterima", paidAmount = paid)
        }

        dao.upsertPurchaseOrders(updatedPos)
        stockMap.forEach { (id, newStock) ->
            val old = catalogItems.firstOrNull { it.id == id }?.stock
            if (old != null && old != newStock) {
                dao.updateItemStock(id, newStock)
            }
        }
        val receivedPriceHistory = normalizedDetail?.items.orEmpty().mapNotNull { ri ->
            val unitPrice = ri.hargaBeli.roundToLong()
            if (unitPrice <= 0L) return@mapNotNull null
            val itemName = catalogItems.firstOrNull { it.id == ri.kodeBarang }?.name ?: ri.kodeBarang
            PurchasePriceHistoryEntity(
                itemId = ri.kodeBarang,
                itemName = itemName,
                lastUnitPrice = unitPrice,
                lastSupplier = updatedPos.firstOrNull()?.supplier.orEmpty(),
                updatedAtIso = FilterDateUtils.REFERENCE_TODAY_ISO
            )
        }
        if (receivedPriceHistory.isNotEmpty()) {
            dao.upsertPurchasePriceHistory(receivedPriceHistory)
        }
        return updatedPos.size to remote
    }

    // ─── AI Receipt Scanner (SumoPod OpenAI-Compatible) & Goods Receipt Draft ─
    suspend fun buildAiReferenceContext(
        suppliers: List<SupplierEntity> = emptyList(),
        catalogItems: List<MasterItemEntity> = emptyList()
    ): AiReferenceContext = autoMasterCoordinator.buildAiReferenceContext(
        suppliers = suppliers,
        catalogItems = catalogItems
    )

    suspend fun analyzeReceiptWithAi(
        config: AiProviderConfig,
        imageBase64Jpeg: String,
        suppliers: List<SupplierEntity> = emptyList(),
        catalogItems: List<MasterItemEntity> = emptyList(),
        prefetchedReferenceContext: AiReferenceContext? = null,
        includeReferenceContext: Boolean = true,
        pageIndex: Int = 0,
        totalPages: Int = 1,
        onProgress: (String) -> Unit = {}
    ): ReceiptParseOutcome {
        val refContext = if (prefetchedReferenceContext != null) {
            prefetchedReferenceContext
        } else {
            onProgress("Menyiapkan daftar produk toko…")
            autoMasterCoordinator.buildAiReferenceContext(
                suppliers = suppliers,
                catalogItems = catalogItems
            )
        }
        onProgress(
            if (totalPages > 1) {
                "Membaca halaman ${pageIndex + 1} dari $totalPages…"
            } else {
                "Membaca nama barang, qty & harga…"
            }
        )
        return sumopodClient.parseReceiptImage(
            config = config,
            imageBase64Jpeg = imageBase64Jpeg,
            referenceContext = refContext,
            includeReferenceContext = includeReferenceContext,
            pageIndex = pageIndex,
            totalPages = totalPages
        )
    }

    suspend fun checkSumopodBalance(config: AiProviderConfig): Result<SumopodBalanceInfo> =
        sumopodClient.checkBalance(config)

    suspend fun buildGoodsReceiptDraftFromPo(
        po: PurchaseOrderEntity,
        catalogItems: List<MasterItemEntity>,
        suppliers: List<SupplierEntity>
    ): GoodsReceiptDraft {
        val history = dao.getAllPurchasePriceHistory()
        val priceById = history.associate { it.itemId to it.lastUnitPrice }
        val priceByNormName = history.associate { ReceiptMasterMatcher.normalizeEntityName(it.itemName) to it.lastUnitPrice }

        val supMatch = ReceiptMasterMatcher.matchSupplier(po.supplier, suppliers)
        val supplierDraft = StagingSupplierDraft(
            matchStatus = if (supMatch.matchedSupplier != null) MatchStatus.MATCHED else supMatch.status,
            matchedSupplierId = supMatch.matchedSupplier?.id,
            matchedSupplierName = supMatch.matchedSupplier?.name ?: po.supplier,
            candidates = supMatch.candidates,
            stagingName = po.supplier,
            createNewMaster = false
        )

        val matchedDraftIds = po.itemsList.mapNotNull { raw ->
            val parsed = parseQtyAndName(raw)
            val rawName = parsed?.second ?: raw
            ReceiptMasterMatcher.matchItem(rawName, catalogItems).matchedItem?.id
        }.distinct()
        val serverPrices = fetchLastPurchasePrices(codes = matchedDraftIds)
        val mergedPriceById = priceById.toMutableMap().apply {
            serverPrices.forEach { (code, row) ->
                if (row.effectiveUnitPrice > 0L) put(code, row.effectiveUnitPrice)
            }
        }

        val lines = po.itemsList.mapIndexed { idx, raw ->
            val parsed = parseQtyAndName(raw)
            val qty = parsed?.first ?: 1
            val rawName = parsed?.second ?: raw
            val match = ReceiptMasterMatcher.matchItem(rawName, catalogItems)
            val matched = match.matchedItem
            val lastPrice = matched?.let { mergedPriceById[it.id] }
                ?: priceByNormName[ReceiptMasterMatcher.normalizeEntityName(matched?.name ?: rawName)]
            GoodsReceiptLineDraft(
                lineId = "po_line_${idx}_${System.nanoTime()}",
                rawName = rawName,
                matchStatus = if (matched != null && match.status != MatchStatus.AMBIGUOUS) MatchStatus.MATCHED else match.status,
                matchedItemId = matched?.id,
                matchedItemName = matched?.name ?: rawName,
                candidates = match.candidates,
                createNewMaster = false,
                stagingName = matched?.name ?: rawName,
                stagingUnit = matched?.unit?.ifBlank { "pcs" } ?: "pcs",
                stagingSellPrice = matched?.price ?: 0L,
                qty = qty.coerceAtLeast(1),
                estimatedUnitPrice = lastPrice, // Server /api/purchasing/last-prices -> DAO cache -> "—"
                actualUnitPrice = lastPrice,
                sellPrice = matched?.price ?: 0L,
                confidence = 1.0
            )
        }

        val defaultPaid = if (po.paymentMethod.isBlank() || po.paymentMethod.equals("Cash", true) || po.paymentMethod.equals("Tunai", true)) {
            val estTotal = lines.sumOf { (it.estimatedUnitPrice ?: 0L) * it.qty }.takeIf { it > 0L } ?: po.total
            estTotal.toString()
        } else {
            po.paidAmount.takeIf { it > 0L }?.toString() ?: ""
        }

        return GoodsReceiptDraft(
            draftId = "grn_po_${po.poNumber}",
            source = GoodsReceiptSource.PO,
            initialMode = ReceiptMode.ESTIMATE,
            poNumber = po.poNumber,
            warehouse = po.warehouse.ifBlank { MasterLookupStore.current.defaultWarehouseName() },
            invoiceNumber = "",
            invoiceDateIso = po.dateIso,
            paymentMethod = po.paymentMethod.ifBlank { "Tunai" },
            dueDateIso = po.dueDateIso.ifBlank { FilterDateUtils.REFERENCE_TODAY_ISO },
            paidAmountText = defaultPaid,
            notes = po.notes,
            supplier = supplierDraft,
            lines = lines,
            reportedReceiptTotal = po.total.takeIf { it > 0L }
        )
    }

    suspend fun buildGoodsReceiptDraftFromParsedReceipt(
        parsed: ParsedReceiptResult,
        catalogItems: List<MasterItemEntity>,
        suppliers: List<SupplierEntity>,
        warehouse: String = MasterLookupStore.current.defaultWarehouseName(),
        aiConfig: AiProviderConfig? = null,
        existingOrders: List<PurchaseOrderEntity> = emptyList(),
        scannedPages: List<ReceiptPageEntry> = emptyList(),
        onProgress: (String) -> Unit = {}
    ): GoodsReceiptDraft {
        onProgress("Mencocokkan dengan barang toko…")
        val history = dao.getAllPurchasePriceHistory()
        val priceById = history.associate { it.itemId to it.lastUnitPrice }.toMutableMap()
        val priceByNormName = history.associate { ReceiptMasterMatcher.normalizeEntityName(it.itemName) to it.lastUnitPrice }

        // 1. Evaluasi lokal terlebih dahulu (0 request jaringan)
        val supName = parsed.header.supplierName.trim()
        val localSupMatch = ReceiptMasterMatcher.matchSupplier(supName, suppliers)
        val localMatchedSupCode = parsed.header.matchedSupplierCode.trim().takeIf { code ->
            code.isNotBlank() && suppliers.any { it.id.equals(code, ignoreCase = true) }
        }
        val needRemoteSupSearch = supName.isNotBlank() &&
            localMatchedSupCode == null &&
            localSupMatch.status != MatchStatus.MATCHED &&
            apiClient.hasToken()

        val localItemMatches = parsed.items.map { item ->
            ReceiptMasterMatcher.matchItem(
                rawItemName = item.rawName,
                catalogItems = catalogItems,
                cleanNameHint = item.cleanName,
                barcodeHint = item.barcode,
                unitHint = item.unit
            )
        }
        val unmatchedIndices = localItemMatches.mapIndexedNotNull { idx, match ->
            if (match.status == MatchStatus.MATCHED) null else idx
        }

        // 2. Kueri server paralel seperlunya hanya untuk pemasok/item yang belum cocok lokal
        val mergedCatalogMap = catalogItems.associateBy { it.id }.toMutableMap()
        val searchableSuppliers = coroutineScope {
            val supDeferred = if (needRemoteSupSearch) {
                async { autoMasterCoordinator.searchSuppliersByKeywords(supName, suppliers) }
            } else {
                null
            }
            if (unmatchedIndices.isNotEmpty() && apiClient.hasToken()) {
                onProgress("Mencari ${unmatchedIndices.size} barang belum cocok di server…")
                val semaphore = Semaphore(4)
                val remoteResults = unmatchedIndices.map { idx ->
                    async {
                        semaphore.withPermit {
                            val item = parsed.items[idx]
                            val extraKeywords = buildList {
                                if (item.barcode.isNotBlank()) add(item.barcode.trim())
                                if (item.cleanName.isNotBlank() && !item.cleanName.equals(item.rawName, true)) {
                                    add(item.cleanName.trim())
                                }
                                addAll(item.searchKeywords)
                            }
                            autoMasterCoordinator.searchItemsByKeywords(
                                rawItemName = item.rawName,
                                localItems = emptyList(),
                                extraKeywords = extraKeywords,
                                maxKeywords = 2,
                                persistToDao = false
                            )
                        }
                    }
                }.awaitAll()
                val discovered = mutableListOf<MasterItemEntity>()
                remoteResults.forEach { items ->
                    items.forEach { fetched ->
                        if (mergedCatalogMap[fetched.id] != fetched) {
                            mergedCatalogMap[fetched.id] = fetched
                            discovered += fetched
                        }
                    }
                }
                if (discovered.isNotEmpty()) {
                    dao.upsertItems(discovered.distinctBy { it.id })
                }
            }
            supDeferred?.await() ?: suppliers
        }

        val aiMatchedSupplier = parsed.header.matchedSupplierCode.trim().takeIf { it.isNotBlank() }?.let { code ->
            searchableSuppliers.firstOrNull { it.id.equals(code, ignoreCase = true) }
        }
        val supMatch = ReceiptMasterMatcher.matchSupplier(supName, searchableSuppliers)
        val nextSupCode = nextStagingCode("S", searchableSuppliers.map { it.id }.toSet())
        val supplierDraft = when {
            aiMatchedSupplier != null -> StagingSupplierDraft(
                matchStatus = MatchStatus.MATCHED,
                matchedSupplierId = aiMatchedSupplier.id,
                matchedSupplierName = aiMatchedSupplier.name,
                candidates = (listOf(aiMatchedSupplier) + supMatch.candidates).distinctBy { it.id }.take(6),
                stagingCode = aiMatchedSupplier.id,
                stagingName = aiMatchedSupplier.name,
                createNewMaster = false
            )
            supName.isBlank() -> {
                val firstExisting = suppliers.firstOrNull()
                StagingSupplierDraft(
                    matchStatus = if (firstExisting != null) MatchStatus.AMBIGUOUS else MatchStatus.NEW,
                    matchedSupplierId = firstExisting?.id,
                    matchedSupplierName = firstExisting?.name.orEmpty(),
                    candidates = suppliers.take(8),
                    stagingCode = nextSupCode,
                    stagingName = "",
                    createNewMaster = firstExisting == null
                )
            }
            supMatch.status == MatchStatus.MATCHED && supMatch.matchedSupplier != null -> StagingSupplierDraft(
                matchStatus = MatchStatus.MATCHED,
                matchedSupplierId = supMatch.matchedSupplier.id,
                matchedSupplierName = supMatch.matchedSupplier.name,
                candidates = supMatch.candidates,
                stagingCode = supMatch.matchedSupplier.id,
                stagingName = supMatch.matchedSupplier.name,
                createNewMaster = false
            )
            supMatch.status == MatchStatus.AMBIGUOUS -> StagingSupplierDraft(
                matchStatus = MatchStatus.AMBIGUOUS,
                matchedSupplierId = supMatch.matchedSupplier?.id,
                matchedSupplierName = supMatch.matchedSupplier?.name ?: supName,
                candidates = supMatch.candidates,
                stagingCode = nextSupCode,
                stagingName = supName,
                createNewMaster = false
            )
            else -> StagingSupplierDraft(
                matchStatus = MatchStatus.NEW,
                matchedSupplierId = null,
                matchedSupplierName = supName,
                candidates = suppliers.take(6),
                stagingCode = nextSupCode,
                stagingName = supName,
                createNewMaster = true
            )
        }

        // 3. Re-evaluasi kecocokan item terhadap katalog gabungan & ambil harga terakhir secara batch
        val currentLookups = MasterLookupStore.current
        val catalogValues = mergedCatalogMap.values.toList()
        val usedPlu = mergedCatalogMap.keys.toMutableSet()
        val finalMatches = parsed.items.mapIndexed { idx, item ->
            val localMatch = localItemMatches[idx]
            if (localMatch.status == MatchStatus.MATCHED || mergedCatalogMap.size == catalogItems.size) {
                localMatch
            } else {
                ReceiptMasterMatcher.matchItem(
                    rawItemName = item.rawName,
                    catalogItems = catalogValues,
                    cleanNameHint = item.cleanName,
                    barcodeHint = item.barcode,
                    unitHint = item.unit
                )
            }
        }

        val missingPriceIds = finalMatches.mapNotNull { match ->
            val resolved = if (match.status == MatchStatus.MATCHED || match.status == MatchStatus.AMBIGUOUS) {
                match.matchedItem
            } else null
            resolved?.id?.takeIf { !priceById.containsKey(it) }
        }.distinct()
        if (missingPriceIds.isNotEmpty() && apiClient.hasToken()) {
            val serverPrices = fetchLastPurchasePrices(codes = missingPriceIds)
            serverPrices.forEach { (id, row) ->
                if (row.effectiveUnitPrice > 0L) priceById[id] = row.effectiveUnitPrice
            }
        }

        val ambiguousQueries = mutableListOf<AiAmbiguousLineQuery>()
        val initialLines = parsed.items.mapIndexed { idx, item ->
            val match = finalMatches[idx]
            val matched = if (match.status == MatchStatus.MATCHED) match.matchedItem else null
            val ambiguousCandidate = if (match.status == MatchStatus.AMBIGUOUS) match.matchedItem else null
            val resolvedExisting = matched ?: ambiguousCandidate

            val estPrice = resolvedExisting?.let { existing ->
                priceById[existing.id] ?: existing.cost.takeIf { it > 0L }
            } ?: priceByNormName[ReceiptMasterMatcher.normalizeEntityName(resolvedExisting?.name ?: item.effectiveName)]
            val actualPrice = item.resolvedUnitPrice ?: estPrice

            val (validDiv, validGroup) = PurchaseAutoMasterCoordinator.resolveValidDivisionAndGroup(
                rawDiv = item.divisionCode.ifBlank { resolvedExisting?.category.orEmpty() },
                rawGroup = item.groupCode.ifBlank { resolvedExisting?.groupName.orEmpty() },
                lookups = currentLookups,
                fallbackCatalog = catalogValues
            )
            val validRack = PurchaseAutoMasterCoordinator.resolveValidRackCode(
                lookups = currentLookups,
                rawRack = item.rackCode.ifBlank { resolvedExisting?.rack.orEmpty() },
                fallbackCatalog = catalogValues
            ).orEmpty()
            val validUnit = PurchaseAutoMasterCoordinator.resolveValidUnitCode(
                rawUnit = item.unit.ifBlank { resolvedExisting?.unit ?: "PCS" },
                lookups = currentLookups,
                fallbackCatalog = catalogValues
            )

            // Panggilan AI kedua hanya untuk item berstatus AMBIGUOUS dengan kandidat nyata (hindari item NEW jelas)
            if (match.status == MatchStatus.AMBIGUOUS && match.candidates.isNotEmpty()) {
                ambiguousQueries += AiAmbiguousLineQuery(
                    lineIndex = idx,
                    rawName = item.rawName,
                    cleanName = item.effectiveName,
                    unit = validUnit,
                    unitPrice = actualPrice,
                    candidates = match.candidates.take(5).map { cand ->
                        AiCandidateOption(
                            code = cand.id,
                            name = cand.name,
                            sku = cand.sku,
                            unit = cand.unit,
                            division = cand.category,
                            lastCost = cand.cost,
                            sellPrice = cand.price
                        )
                    }
                )
            }

            val stagingCode = if (match.status == MatchStatus.NEW) {
                nextStagingCode("B", usedPlu).also { usedPlu.add(it) }
            } else {
                ""
            }
            val marginFactor = 1.0 + ((item.suggestedMarginPct ?: 15.0).coerceIn(5.0, 100.0) / 100.0)
            val computedSuggestedSell = actualPrice?.takeIf { it > 0L }?.let { cost ->
                val rawSell = cost * marginFactor
                val step = if (rawSell >= 50_000.0) 500L else 100L
                (((rawSell + step - 1.0).toLong() / step) * step).coerceAtLeast(cost)
            } ?: 0L
            val existingSell = resolvedExisting?.price?.takeIf { it > 0L }
            val defaultSell = existingSell ?: computedSuggestedSell

            val computedLineFlags = buildList {
                if (item.isBonusFree) add("Barang bonus")
                if (item.lineDiscount > 0L && !item.isBonusFree) add("Diskon baris")
                if (item.lineMathMismatch) add("Hitung baris selisih")
                val prevBuy = estPrice ?: resolvedExisting?.cost ?: 0L
                if (!item.isBonusFree && prevBuy > 0L && actualPrice != null && actualPrice > 0L) {
                    val deltaPct = ((actualPrice - prevBuy).toDouble() / prevBuy.toDouble()) * 100.0
                    if (deltaPct >= 10.0) {
                        add("Harga naik +${deltaPct.roundToLong()}%")
                    } else if (deltaPct <= -10.0) {
                        add("Harga turun ${deltaPct.roundToLong()}%")
                    }
                }
                if (match.status == MatchStatus.AMBIGUOUS && match.reason.isNotBlank()) {
                    if (match.reason == "Beda ukuran" || match.reason == "Beda satuan") {
                        add(match.reason)
                    }
                }
                if (item.confidence in 0.01..0.59) {
                    add("Perlu dicek")
                }
            }.distinct()

            GoodsReceiptLineDraft(
                lineId = "ai_line_${idx}_${System.nanoTime()}",
                rawName = item.rawName,
                matchStatus = match.status,
                matchedItemId = if (match.status == MatchStatus.MATCHED) matched?.id else null,
                matchedItemName = matched?.name ?: item.effectiveName,
                candidates = match.candidates,
                createNewMaster = match.status == MatchStatus.NEW,
                stagingPlu = stagingCode,
                stagingName = item.effectiveName,
                stagingUnit = validUnit,
                stagingSellPrice = defaultSell,
                stagingDivision = validDiv.orEmpty(),
                stagingGroup = validGroup.orEmpty(),
                stagingRack = validRack,
                stagingAlias = item.alias.trim().ifBlank { item.rawName.trim().take(24) },
                stagingBarcode = item.barcode.trim(),
                aiMatchNote = if (match.status == MatchStatus.MATCHED && match.reason.isNotBlank()) {
                    match.reason
                } else if (match.status == MatchStatus.AMBIGUOUS && match.reason.isNotBlank()) {
                    match.reason
                } else "",
                previousSellPrice = existingSell ?: 0L,
                previousBuyPrice = estPrice ?: resolvedExisting?.cost ?: 0L,
                qty = item.qty.roundToLong().toInt().coerceAtLeast(1),
                estimatedUnitPrice = estPrice,
                actualUnitPrice = actualPrice,
                sellPrice = defaultSell,
                confidence = item.confidence,
                matchReason = match.reason,
                lineFlags = computedLineFlags,
                isBonusFree = item.isBonusFree,
                lineDiscount = item.lineDiscount,
                pageIndex = item.pageIndex
            )
        }.toMutableList()

        // 4. Tahap disambiguasi AI kedua untuk SEMUA item ragu (dikelompokkan per 10 baris di client)
        if (aiConfig != null && aiConfig.isConfigured && ambiguousQueries.isNotEmpty()) {
            val chunkCount = (ambiguousQueries.size + 9) / 10
            val timeoutMs = (12_000L * chunkCount).coerceAtMost(36_000L)
            onProgress("Memastikan ${ambiguousQueries.size} barang yang mirip…")
            val aiDecisions = withTimeoutOrNull(timeoutMs) {
                sumopodClient.reconcileAmbiguousItemsWithAi(
                    config = aiConfig,
                    queries = ambiguousQueries
                )
            }.orEmpty()
            aiDecisions.values.forEach { decision ->
                val idx = decision.lineIndex
                val chosenCode = decision.matchedCode ?: return@forEach
                if (idx !in initialLines.indices || decision.confidence < 0.78) return@forEach
                val line = initialLines[idx]
                val verifiedCandidate = line.candidates.firstOrNull {
                    it.id.equals(chosenCode, ignoreCase = true)
                } ?: return@forEach
                // Pengaman akhir: AI tidak boleh memaksa cocok bila ukuran atau satuan bentrok
                val conflict = ReceiptMasterMatcher.conflictReasonBetween(
                    inputName = "${line.rawName} ${line.stagingName}",
                    inputUnit = line.stagingUnit,
                    candidate = verifiedCandidate
                )
                if (conflict != null) {
                    val mergedFlags = (line.lineFlags + conflict).distinct()
                    initialLines[idx] = line.copy(
                        matchStatus = MatchStatus.AMBIGUOUS,
                        matchedItemId = null,
                        matchReason = conflict,
                        aiMatchNote = conflict,
                        lineFlags = mergedFlags
                    )
                    return@forEach
                }
                val prevSell = verifiedCandidate.price.takeIf { it > 0L } ?: line.sellPrice
                val prevBuy = priceById[verifiedCandidate.id] ?: verifiedCandidate.cost.takeIf { it > 0L } ?: line.previousBuyPrice
                val updatedFlags = line.lineFlags.filterNot { it == "Perlu dicek" }
                initialLines[idx] = line.copy(
                    matchStatus = MatchStatus.MATCHED,
                    matchedItemId = verifiedCandidate.id,
                    matchedItemName = verifiedCandidate.name,
                    createNewMaster = false,
                    stagingUnit = verifiedCandidate.unit.ifBlank { line.stagingUnit },
                    stagingDivision = verifiedCandidate.category.ifBlank { line.stagingDivision },
                    stagingGroup = verifiedCandidate.groupName.ifBlank { line.stagingGroup },
                    stagingRack = verifiedCandidate.rack.ifBlank { line.stagingRack },
                    previousSellPrice = verifiedCandidate.price,
                    previousBuyPrice = prevBuy,
                    sellPrice = prevSell,
                    stagingSellPrice = prevSell,
                    matchReason = decision.reason.ifBlank { "Cocok AI" },
                    aiMatchNote = decision.reason.ifBlank { "Cocok AI" },
                    lineFlags = updatedFlags,
                    confidence = maxOf(line.confidence, decision.confidence)
                )
            }
        }

        val lines = initialLines.toList()
        val totalActual = (lines.sumOf { it.lineTotal(ReceiptMode.ACTUAL) } - (parsed.header.discount ?: 0L) + (parsed.header.tax ?: 0L))
            .coerceAtLeast(0L)
        val paidDefault = (parsed.header.total ?: totalActual).takeIf { it > 0L }?.toString().orEmpty()
        val resolvedInvoiceDate = parsed.header.invoiceDateIso.ifBlank { FilterDateUtils.REFERENCE_TODAY_ISO }
        val duplicateAlert = ReceiptMultiPageMerger.detectDuplicateInvoice(
            invoiceNumber = parsed.header.invoiceNumber,
            invoiceDateIso = resolvedInvoiceDate,
            supplierName = supplierDraft.effectiveName.ifBlank { supName },
            total = parsed.header.total ?: totalActual,
            existingOrders = existingOrders
        )

        return GoodsReceiptDraft(
            draftId = "grn_ai_${System.currentTimeMillis()}",
            source = GoodsReceiptSource.DIRECT_RECEIPT_AI,
            initialMode = ReceiptMode.ACTUAL,
            warehouse = warehouse.ifBlank { MasterLookupStore.current.defaultWarehouseName() },
            invoiceNumber = parsed.header.invoiceNumber,
            invoiceDateIso = resolvedInvoiceDate,
            paymentMethod = "Tunai",
            dueDateIso = resolvedInvoiceDate,
            paidAmountText = paidDefault,
            discount = parsed.header.discount ?: 0L,
            otherCost = parsed.header.tax ?: 0L,
            notes = if (parsed.header.invoiceNumber.isNotBlank()) {
                "Beli langsung via Foto Struk (${parsed.header.invoiceNumber})"
            } else {
                "Beli langsung via Foto Struk"
            },
            supplier = supplierDraft,
            lines = lines,
            reportedReceiptTotal = parsed.header.total,
            aiConfidence = parsed.header.confidence,
            aiWarnings = parsed.warnings,
            scannedPages = scannedPages,
            duplicateInvoiceAlert = duplicateAlert
        )
    }

    /**
     * Menggabungkan baris hasil scan halaman tambahan ke draf aktif tanpa menghapus edit manual pengguna.
     */
    suspend fun appendParsedPageToDraft(
        currentDraft: GoodsReceiptDraft,
        parsedPage: ParsedReceiptResult,
        pageEntry: ReceiptPageEntry,
        catalogItems: List<MasterItemEntity>,
        suppliers: List<SupplierEntity>,
        existingOrders: List<PurchaseOrderEntity> = emptyList(),
        aiConfig: AiProviderConfig? = null,
        onProgress: (String) -> Unit = {}
    ): GoodsReceiptDraft {
        val overlap = ReceiptMultiPageMerger.findDraftAppendOverlap(
            existingLines = currentDraft.lines,
            newItems = parsedPage.items
        )
        val nonOverlapItems = parsedPage.items.drop(overlap)
        val tempParsed = parsedPage.copy(items = nonOverlapItems)
        val newChunkDraft = if (nonOverlapItems.isNotEmpty()) {
            buildGoodsReceiptDraftFromParsedReceipt(
                parsed = tempParsed,
                catalogItems = catalogItems,
                suppliers = suppliers,
                warehouse = currentDraft.warehouse,
                aiConfig = aiConfig,
                existingOrders = emptyList(),
                onProgress = onProgress
            )
        } else {
            null
        }
        val appendedLines = newChunkDraft?.lines?.map { it.copy(pageIndex = pageEntry.pageIndex) }.orEmpty()
        val combinedLines = currentDraft.lines + appendedLines
        val newDiscount = if (currentDraft.discount > 0L) currentDraft.discount else (parsedPage.header.discount ?: 0L)
        val newOtherCost = if (currentDraft.otherCost > 0L) currentDraft.otherCost else (parsedPage.header.tax ?: 0L)
        val newReportedTotal = parsedPage.header.total ?: currentDraft.reportedReceiptTotal
        val newInvoiceNo = currentDraft.invoiceNumber.ifBlank { parsedPage.header.invoiceNumber }
        val newDate = currentDraft.invoiceDateIso.ifBlank { parsedPage.header.invoiceDateIso }
        val newWarnings = buildList {
            addAll(currentDraft.aiWarnings)
            addAll(parsedPage.warnings)
            if (overlap > 0) add("$overlap baris yang sama di batas halaman otomatis dilewati.")
        }.distinct()
        val updatedPages = (currentDraft.scannedPages + pageEntry.copy(itemCount = appendedLines.size))
            .distinctBy { it.pageIndex }
            .sortedBy { it.pageIndex }
        val newGrandTotal = (combinedLines.sumOf { it.lineTotal(ReceiptMode.ACTUAL) } - newDiscount + newOtherCost)
            .coerceAtLeast(0L)
        val duplicateAlert = ReceiptMultiPageMerger.detectDuplicateInvoice(
            invoiceNumber = newInvoiceNo,
            invoiceDateIso = newDate,
            supplierName = currentDraft.supplier.effectiveName,
            total = newReportedTotal ?: newGrandTotal,
            existingOrders = existingOrders
        )
        return currentDraft.copy(
            invoiceNumber = newInvoiceNo,
            invoiceDateIso = newDate,
            discount = newDiscount,
            otherCost = newOtherCost,
            reportedReceiptTotal = newReportedTotal,
            paidAmountText = if (currentDraft.paymentMethod.equals("Cash", true) || currentDraft.paymentMethod.equals("Tunai", true)) {
                (newReportedTotal ?: newGrandTotal).takeIf { it > 0L }?.toString() ?: currentDraft.paidAmountText
            } else {
                currentDraft.paidAmountText
            },
            lines = combinedLines,
            aiWarnings = newWarnings,
            scannedPages = updatedPages,
            duplicateInvoiceAlert = duplicateAlert
        )
    }

    fun buildEmptyDirectReceiptDraft(
        suppliers: List<SupplierEntity>,
        warehouse: String = MasterLookupStore.current.defaultWarehouseName()
    ): GoodsReceiptDraft {
        val defaultSup = suppliers.firstOrNull()
        val nextSupCode = nextStagingCode("S", suppliers.map { it.id }.toSet())
        return GoodsReceiptDraft(
            draftId = "grn_direct_${System.currentTimeMillis()}",
            source = GoodsReceiptSource.DIRECT_RECEIPT_AI,
            initialMode = ReceiptMode.ACTUAL,
            warehouse = warehouse.ifBlank { MasterLookupStore.current.defaultWarehouseName() },
            invoiceDateIso = FilterDateUtils.REFERENCE_TODAY_ISO,
            paymentMethod = "Tunai",
            dueDateIso = FilterDateUtils.REFERENCE_TODAY_ISO,
            supplier = StagingSupplierDraft(
                matchStatus = if (defaultSup != null) MatchStatus.MATCHED else MatchStatus.NEW,
                matchedSupplierId = defaultSup?.id,
                matchedSupplierName = defaultSup?.name.orEmpty(),
                candidates = suppliers.take(8),
                stagingCode = nextSupCode,
                stagingName = defaultSup?.name.orEmpty(),
                createNewMaster = defaultSup == null
            ),
            lines = emptyList()
        )
    }

    suspend fun commitGoodsReceiptDraft(
        draft: GoodsReceiptDraft,
        catalogItems: List<MasterItemEntity>,
        suppliersList: List<SupplierEntity>,
        onProgress: (String) -> Unit = {}
    ): MutationResult = commitGoodsReceiptDraftDetailed(
        draft = draft,
        catalogItems = catalogItems,
        suppliersList = suppliersList,
        onProgress = onProgress
    ).mutation

    suspend fun commitGoodsReceiptDraftDetailed(
        draft: GoodsReceiptDraft,
        catalogItems: List<MasterItemEntity>,
        suppliersList: List<SupplierEntity>,
        onProgress: (String) -> Unit = {}
    ): GoodsReceiptCommitResult = autoMasterCoordinator.commitDraft(
        draft = draft,
        catalogItems = catalogItems,
        suppliersList = suppliersList,
        onProgress = onProgress
    )

    private fun nextStagingCode(prefix: String, existingCodes: Set<String>): String {
        val maxNum = existingCodes.mapNotNull { code ->
            if (!code.startsWith(prefix, ignoreCase = true)) null
            else code.drop(prefix.length).trimStart('-').toIntOrNull()
        }.maxOrNull() ?: 0
        var candidateNum = maxNum + 1
        var candidate = "$prefix${candidateNum.toString().padStart(4, '0')}"
        while (candidate in existingCodes) {
            candidateNum += 1
            candidate = "$prefix${candidateNum.toString().padStart(4, '0')}"
        }
        return candidate
    }

    suspend fun deletePendingPurchaseOrders(
        poNumbers: Set<String>,
        currentPos: List<PurchaseOrderEntity>
    ): Pair<Int, MutationResult> {
        val deletable = currentPos.filter { it.poNumber in poNumbers && it.status != "Diterima" }.map { it.poNumber }
        if (deletable.isEmpty()) return 0 to MutationResult()

        var lastRemote = MutationResult()
        if (apiClient.hasToken()) {
            for (poNo in deletable) {
                lastRemote = runRemoteMutation { apiClient.api.deletePurchaseOrder(poNo) }
                if (lastRemote.rejected) return 0 to lastRemote
            }
        }
        dao.deletePurchaseOrdersByNumbers(deletable)
        return deletable.size to lastRemote
    }

    suspend fun recordReceivableInstallment(
        sale: SaleEntity,
        amount: Long,
        method: String,
        notes: String,
        paymentId: String,
        dateIso: String,
        potongan: Long = 0L,
        denda: Long = 0L,
        setoranKe: Int = 1,
        kodeBank: String? = null,
        noRef: String? = null
    ): MutationResult = recordReceivableInstallmentWithResponse(
        sale = sale,
        amount = amount,
        method = method,
        notes = notes,
        paymentId = paymentId,
        dateIso = dateIso,
        potongan = potongan,
        denda = denda,
        setoranKe = setoranKe,
        kodeBank = kodeBank,
        noRef = noRef
    ).mutation

    suspend fun recordReceivableInstallmentWithResponse(
        sale: SaleEntity,
        amount: Long,
        method: String,
        notes: String,
        paymentId: String,
        dateIso: String,
        potongan: Long = 0L,
        denda: Long = 0L,
        setoranKe: Int = 1,
        kodeBank: String? = null,
        noRef: String? = null,
        maxAllowedAmount: Long? = null
    ): ReceivablePayOutcome {
        val applied = amount.coerceAtLeast(0L)
        val safePotongan = potongan.coerceAtLeast(0L)
        val safeDenda = denda.coerceAtLeast(0L)
        val safeSetoranKe = setoranKe.coerceAtLeast(1)
        val effectiveMax = (maxAllowedAmount ?: sale.remainingBalance).coerceAtLeast(0L)
        val validationError = com.example.data.api.ReceivablePaymentRules.validateSingleTermin(
            amount = applied,
            potongan = safePotongan,
            maxAllowed = effectiveMax,
            label = if (maxAllowedAmount != null) "Termin #$safeSetoranKe" else "nota ${sale.id}"
        )
        if (validationError != null) {
            return ReceivablePayOutcome(MutationResult(rejected = true, message = validationError))
        }

        val idemScope = "pay_ar_$paymentId"
        val idemKey = IdempotencyKeys.keyFor(idemScope)
        val cleanBank = kodeBank?.trim()?.takeIf { it.isNotEmpty() }
        val cleanRef = noRef?.trim()?.takeIf { it.isNotEmpty() }
        val isoPayDate = FlexibleJson.normalizeIsoDate(dateIso).ifBlank { dateIso.trim() }
        var parsedResponse: InstallmentPayResponse? = null

        val remote = if (!apiClient.hasToken()) {
            MutationResult(syncedRemote = false)
        } else {
            when (
                val res = safeJsonCall {
                    apiClient.api.payReceivable(
                        notrans = sale.id,
                        request = InstallmentPayRequest(
                            setoranKe = safeSetoranKe,
                            jmlBayar = applied.toDouble(),
                            potongan = safePotongan.toDouble(),
                            denda = safeDenda.toDouble(),
                            caraBayar = method.trim().takeIf { it.isNotEmpty() },
                            tglBayar = isoPayDate.takeIf { it.isNotEmpty() },
                            kodeBank = cleanBank,
                            noRef = cleanRef,
                            keterangan = notes.trim()
                        ),
                        idempotencyKey = idemKey
                    )
                }
            ) {
                is ApiResult.Success -> {
                    parsedResponse = InstallmentPayResponse.parse(res.data)
                    MutationResult(syncedRemote = true)
                }
                is ApiResult.NetworkError -> MutationResult(syncedRemote = false, message = "Tersimpan lokal (offline).")
                is ApiResult.HttpError -> MutationResult(syncedRemote = false, rejected = true, message = res.message)
                is ApiResult.Unauthorized -> MutationResult(syncedRemote = false, rejected = true, message = res.message)
            }
        }
        if (remote.syncedRemote) IdempotencyKeys.clear(idemScope)
        if (remote.rejected) return ReceivablePayOutcome(remote, null)

        val resp = parsedResponse
        val (newPaid, newStatus) = if (resp != null) {
            val remaining = if (resp.lunas) 0L else resp.sisaPiutang.coerceAtLeast(0L)
            val paidByServer = (sale.total - remaining).coerceIn(0L, sale.total)
            paidByServer to if (resp.lunas || remaining <= 0L) "Lunas" else "Belum Lunas"
        } else {
            val settledPrincipal = (applied + safePotongan).coerceIn(0L, sale.remainingBalance)
            val paidLocal = (sale.paidAmount + settledPrincipal).coerceAtMost(sale.total)
            paidLocal to if (paidLocal >= sale.total) "Lunas" else "Belum Lunas"
        }
        dao.upsertSale(sale.copy(paidAmount = newPaid, status = newStatus))
        dao.upsertInstallment(
            InstallmentPaymentEntity(
                id = paymentId,
                txType = "RECEIVABLE",
                refNumber = sale.id,
                partyName = sale.customer,
                dateIso = isoPayDate,
                amount = applied,
                method = method,
                notes = buildString {
                    append("Termin #$safeSetoranKe")
                    if (notes.trim().isNotBlank()) append(" • ").append(notes.trim())
                    if (cleanRef != null) append(" • Ref $cleanRef")
                    if (safePotongan > 0L) append(" • Potongan Rp $safePotongan")
                    if (safeDenda > 0L) append(" • Denda Rp $safeDenda")
                }
            )
        )
        return ReceivablePayOutcome(remote, resp)
    }

    suspend fun batchPayReceivableTermins(
        sale: SaleEntity,
        unpaidRows: List<InstallmentScheduleRow>,
        method: String,
        notes: String,
        batchId: String,
        dateIso: String,
        potongan: Long = 0L,
        denda: Long = 0L,
        kodeBank: String? = null,
        noRef: String? = null
    ): MutationResult {
        val validationError = com.example.data.api.ReceivablePaymentRules.validateAllTermins(
            unpaidRows = unpaidRows,
            potongan = potongan
        )
        if (validationError != null) {
            return MutationResult(rejected = true, message = validationError)
        }
        val items = com.example.data.api.ReceivablePaymentRules.buildBatchPayItems(
            notrans = sale.id,
            unpaidRows = unpaidRows,
            method = method,
            dateIso = dateIso,
            kodeBank = kodeBank,
            noRef = noRef,
            notes = notes,
            potongan = potongan,
            denda = denda
        )
        if (items.isEmpty()) {
            return MutationResult(rejected = true, message = "Tidak ada termin tersisa yang dapat dibayar.")
        }

        val idemScope = "batch_pay_ar_$batchId"
        val idemKey = IdempotencyKeys.keyFor(idemScope)
        val remote = runRemoteMutation {
            apiClient.api.batchPayReceivables(
                request = BatchPayRequest(items = items),
                idempotencyKey = idemKey
            )
        }
        if (remote.syncedRemote) IdempotencyKeys.clear(idemScope)
        if (remote.rejected) return remote

        val isoPayDate = FlexibleJson.normalizeIsoDate(dateIso).ifBlank { dateIso.trim() }
        val cleanRef = noRef?.trim()?.takeIf { it.isNotEmpty() }
        dao.upsertSale(sale.copy(paidAmount = sale.total, status = "Lunas"))
        items.forEachIndexed { idx, item ->
            val paidAmt = item.jmlBayar.toLong().coerceAtLeast(0L)
            dao.upsertInstallment(
                InstallmentPaymentEntity(
                    id = "$batchId-T${item.setoranKe}",
                    txType = "RECEIVABLE",
                    refNumber = sale.id,
                    partyName = sale.customer,
                    dateIso = isoPayDate,
                    amount = paidAmt,
                    method = method,
                    notes = buildString {
                        append("Termin #${item.setoranKe} (Pelunasan Massal)")
                        if (notes.trim().isNotBlank()) append(" • ").append(notes.trim())
                        if (cleanRef != null) append(" • Ref $cleanRef")
                        if (item.potongan > 0.0) append(" • Potongan Rp ${item.potongan.toLong()}")
                        if (idx == items.lastIndex && item.denda > 0.0) append(" • Denda Rp ${item.denda.toLong()}")
                    }
                )
            )
        }
        return remote
    }

    suspend fun recordPayableInstallment(
        po: PurchaseOrderEntity,
        amount: Long,
        method: String,
        notes: String,
        paymentId: String,
        dateIso: String,
        potongan: Long = 0L,
        denda: Long = 0L
    ): MutationResult {
        val applied = amount.coerceAtLeast(0L)
        val safePotongan = potongan.coerceAtLeast(0L)
        val safeDenda = denda.coerceAtLeast(0L)
        if (applied <= 0L && safePotongan <= 0L) return MutationResult()

        val idemScope = "pay_ap_$paymentId"
        val idemKey = IdempotencyKeys.keyFor(idemScope)
        val remote = runRemoteMutation {
            apiClient.api.payPayable(
                notrans = po.poNumber,
                request = InstallmentPayRequest(
                    setoranKe = 1,
                    jmlBayar = applied.toDouble(),
                    potongan = safePotongan.toDouble(),
                    denda = safeDenda.toDouble(),
                    keterangan = listOf(method, notes.trim()).filter { it.isNotBlank() }.joinToString(" - ")
                ),
                idempotencyKey = idemKey
            )
        }
        if (remote.syncedRemote) IdempotencyKeys.clear(idemScope)
        if (remote.rejected) return remote

        val settledPrincipal = (applied + safePotongan).coerceIn(0L, po.remainingDebt)
        val newPaid = (po.paidAmount + settledPrincipal).coerceAtMost(po.total)
        dao.upsertPurchaseOrder(po.copy(paidAmount = newPaid))
        dao.upsertInstallment(
            InstallmentPaymentEntity(
                id = paymentId,
                txType = "PAYABLE",
                refNumber = po.poNumber,
                partyName = po.supplier,
                dateIso = dateIso,
                amount = applied,
                method = method,
                notes = buildString {
                    append(notes.trim())
                    if (safePotongan > 0L) append(if (isNotEmpty()) " • " else "").append("Potongan Rp $safePotongan")
                    if (safeDenda > 0L) append(if (isNotEmpty()) " • " else "").append("Denda Rp $safeDenda")
                }
            )
        )
        return remote
    }

    suspend fun recordMultiInvoiceSupplierSettlement(
        allocations: Map<PurchaseOrderEntity, Long>,
        method: String,
        notes: String,
        dateIso: String,
        idPrefix: String
    ): Pair<Int, MutationResult> {
        val validEntries = allocations.entries.mapNotNull { (po, amt) ->
            val applied = amt.coerceIn(0L, po.remainingDebt)
            if (applied > 0L) po to applied else null
        }
        if (validEntries.isEmpty()) return 0 to MutationResult()

        val idemScope = "batch_ap_$idPrefix"
        val idemKey = IdempotencyKeys.keyFor(idemScope)
        val remote = runRemoteMutation {
            apiClient.api.batchPayPayables(
                BatchPayRequest(
                    items = validEntries.map { (po, applied) ->
                        BatchPayItem(
                            notrans = po.poNumber,
                            setoranKe = 1,
                            jmlBayar = applied.toDouble(),
                            keterangan = listOf(method, notes.trim()).filter { it.isNotBlank() }.joinToString(" - ")
                        )
                    }
                ),
                idempotencyKey = idemKey
            )
        }
        if (remote.syncedRemote) IdempotencyKeys.clear(idemScope)
        if (remote.rejected) return 0 to remote

        validEntries.forEachIndexed { idx, (po, applied) ->
            val newPaid = (po.paidAmount + applied).coerceAtMost(po.total)
            dao.upsertPurchaseOrder(po.copy(paidAmount = newPaid))
            dao.upsertInstallment(
                InstallmentPaymentEntity(
                    id = "$idPrefix-${idx + 1}",
                    txType = "PAYABLE",
                    refNumber = po.poNumber,
                    partyName = po.supplier,
                    dateIso = dateIso,
                    amount = applied,
                    method = method,
                    notes = notes.ifBlank { "Pelunasan multi-faktur pemasok" }
                )
            )
        }
        return validEntries.size to remote
    }

    suspend fun recordServerBatchPayPayables(
        supplierName: String,
        batchItems: List<BatchPayItem>,
        method: String,
        notes: String,
        dateIso: String,
        idPrefix: String
    ): Pair<Int, MutationResult> {
        val valid = batchItems.filter { it.jmlBayar > 0.0 }
        if (valid.isEmpty()) return 0 to MutationResult()
        val idemScope = "batch_ap_$idPrefix"
        val idemKey = IdempotencyKeys.keyFor(idemScope)
        val remote = runRemoteMutation {
            apiClient.api.batchPayPayables(BatchPayRequest(items = valid), idempotencyKey = idemKey)
        }
        if (remote.syncedRemote) IdempotencyKeys.clear(idemScope)
        if (remote.rejected) return 0 to remote

        valid.forEachIndexed { idx, item ->
            dao.upsertInstallment(
                InstallmentPaymentEntity(
                    id = "$idPrefix-${idx + 1}",
                    txType = "PAYABLE",
                    refNumber = item.notrans,
                    partyName = supplierName,
                    dateIso = dateIso,
                    amount = item.jmlBayar.toLong(),
                    method = method,
                    notes = notes.ifBlank { "Pelunasan hutang setoran #${item.setoranKe}" }
                )
            )
        }
        return valid.size to remote
    }

    suspend fun fetchReturnDetail(
        returnType: String,
        notrans: String
    ): com.example.data.api.ApiResult<com.example.data.api.ReturnDetailData> {
        val clean = notrans.trim()
        if (clean.isBlank()) return ApiResult.HttpError(400, "Nomor retur tidak valid.")
        val res = safeJsonCall {
            if (returnType == "SALE") apiClient.api.getSaleReturnDetail(clean)
            else apiClient.api.getPurchaseReturnDetail(clean)
        }
        return when (res) {
            is ApiResult.Success -> {
                val parsed = com.example.data.api.BundleAndReturnRules.parseReturnDetail(res.data, returnType, clean)
                if (parsed != null) ApiResult.Success(parsed)
                else ApiResult.HttpError(500, "Rincian retur tidak dapat dibaca.")
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    suspend fun recordTransactionReturn(
        ret: TransactionReturnEntity,
        returnedQtyByItemName: Map<String, Int>,
        catalogItems: List<MasterItemEntity>,
        metodeSettlement: String? = null,
        tglRetur: String? = null
    ): MutationResult {
        val apiItems = returnedQtyByItemName.entries.mapNotNull { (itemName, qty) ->
            if (qty <= 0) return@mapNotNull null
            val matched = catalogItems.firstOrNull {
                it.name.equals(itemName, ignoreCase = true) ||
                    itemName.contains(it.name, ignoreCase = true) ||
                    it.name.contains(itemName, ignoreCase = true)
            } ?: return@mapNotNull null
            SaleReturnItem(kodeBarang = matched.id, qty = qty.toDouble())
        }

        val idemScope = "ret_${ret.id}"
        val cleanMethod = metodeSettlement?.trim()?.takeIf { it.isNotBlank() }
        val cleanDate = tglRetur?.trim()?.takeIf { it.isNotBlank() }
        val cleanReason = ret.reason.trim().takeIf { it.isNotBlank() }
        val remote = if (apiClient.hasToken() && apiItems.isNotEmpty()) {
            val idemKey = IdempotencyKeys.keyFor(idemScope)
            val result = runRemoteMutation {
                if (ret.returnType == "SALE") {
                    apiClient.api.createSaleReturn(
                        SaleReturnRequest(
                            noRefPenjualan = ret.refNumber,
                            keterangan = cleanReason,
                            metodeRefund = cleanMethod,
                            tglRetur = cleanDate,
                            items = apiItems
                        ),
                        idempotencyKey = idemKey
                    )
                } else {
                    apiClient.api.createPurchaseReturn(
                        PurchaseReturnRequest(
                            noRefPembelian = ret.refNumber,
                            keterangan = cleanReason,
                            metodePenyelesaian = cleanMethod,
                            tglRetur = cleanDate,
                            items = apiItems
                        ),
                        idempotencyKey = idemKey
                    )
                }
            }
            if (result.syncedRemote) IdempotencyKeys.clear(idemScope)
            result
        } else {
            MutationResult()
        }
        if (remote.rejected) return remote

        dao.upsertReturn(ret)
        val deltaSign = if (ret.returnType == "SALE") 1 else -1
        returnedQtyByItemName.forEach { (itemName, qty) ->
            if (qty > 0) {
                val matched = catalogItems.firstOrNull {
                    it.name.equals(itemName, ignoreCase = true) ||
                        itemName.contains(it.name, ignoreCase = true) ||
                        it.name.contains(itemName, ignoreCase = true)
                }
                if (matched != null) {
                    val nextStock = (matched.stock + deltaSign * qty).coerceAtLeast(0)
                    dao.updateItemStock(matched.id, nextStock)
                }
            }
        }
        return remote
    }

    suspend fun saveBilyetGiro(giro: BilyetGiroEntity): MutationResult {
        val idemScope = "giro_${giro.giroNumber}"
        val idemKey = IdempotencyKeys.keyFor(idemScope)
        val remote = runRemoteMutation {
            apiClient.api.saveGiro(
                GiroRequest(
                    noBg = giro.giroNumber,
                    jmlBg = giro.amount.toDouble(),
                    jatuhTempo = FlexibleJson.toIsoDateTimeOrNull(giro.dueDateIso)
                        ?: "${FilterDateUtils.REFERENCE_TODAY_ISO}T00:00:00",
                    noRef = giro.refPoNumber.takeIf { it.isNotBlank() && it != "-" },
                    keterangan = listOf(giro.bankName, giro.status, giro.notes)
                        .filter { it.isNotBlank() }
                        .joinToString(" | ")
                ),
                idempotencyKey = idemKey
            )
        }
        if (remote.syncedRemote) IdempotencyKeys.clear(idemScope)
        if (!remote.rejected) dao.upsertBilyetGiro(giro)
        return remote
    }

    /**
     * Mengambil harga beli terakhir per SKU langsung dari `GET /api/purchasing/last-prices`
     * (server otomatis fallback ke BARANG.HRG_BELI) lalu menyegarkan cache riwayat harga lokal.
     */
    suspend fun fetchLastPurchasePrices(
        codes: List<String>? = null,
        supplierCode: String? = null
    ): Map<String, LastPurchasePriceRow> = withContext(Dispatchers.Default) {
        if (!apiClient.hasToken()) return@withContext emptyMap()
        val cleanCodes = codes?.map { it.trim() }?.filter { it.isNotEmpty() }?.distinct()?.take(500)
        if (codes != null && cleanCodes.isNullOrEmpty() && supplierCode.isNullOrBlank()) return@withContext emptyMap()
        val res = safeJsonCall {
            apiClient.api.getLastPurchasePrices(
                codes = cleanCodes?.joinToString(","),
                supplier = supplierCode?.trim()?.ifBlank { null },
                limit = 2000
            )
        }
        if (res !is ApiResult.Success) return@withContext emptyMap()
        val rows = LastPurchasePriceRow.parseList(res.data)
        if (rows.isNotEmpty()) {
            val entities = rows.mapNotNull { r ->
                val price = r.effectiveUnitPrice
                if (price <= 0L) return@mapNotNull null
                PurchasePriceHistoryEntity(
                    itemId = r.kodeBarang,
                    itemName = r.kodeBarang,
                    lastUnitPrice = price,
                    lastSupplier = r.namaPemasok.ifBlank { r.kodePemasok },
                    updatedAtIso = r.lastPurchaseDate.ifBlank { FilterDateUtils.REFERENCE_TODAY_ISO }
                )
            }
            if (entities.isNotEmpty()) dao.upsertPurchasePriceHistory(entities)
        }
        rows.associateBy { it.kodeBarang }
    }

    suspend fun deleteBilyetGiro(giroNumber: String): MutationResult {
        val remote = runRemoteMutation { apiClient.api.deleteGiro(giroNumber) }
        if (!remote.rejected) dao.deleteBilyetGiro(giroNumber)
        return remote
    }

    suspend fun applyStockOpname(updates: Map<String, Int>): MutationResult {
        if (updates.isEmpty()) return MutationResult()
        val remote = runRemoteMutation {
            apiClient.api.postStockAdjustment(
                StockAdjustmentRequest(
                    keterangan = "Stok opname BackOffice Android",
                    items = updates.map { (id, qty) ->
                        StockAdjustmentItem(kodeBarang = id, stokFisik = qty.coerceAtLeast(0).toDouble())
                    }
                )
            )
        }
        if (!remote.rejected) {
            updates.forEach { (id, qty) ->
                dao.updateItemStock(id, qty.coerceAtLeast(0))
            }
        }
        return remote
    }

    suspend fun applyBulkPriceUpdates(
        currentItems: List<MasterItemEntity>,
        newPricesById: Map<String, Long>
    ): MutationResult {
        val updated = currentItems
            .filter { it.id in newPricesById }
            .map { item -> item.copy(price = (newPricesById[item.id] ?: item.price).coerceAtLeast(0L)) }
        if (updated.isEmpty()) return MutationResult()

        var remote = MutationResult()
        if (apiClient.hasToken()) {
            for (item in updated) {
                remote = runRemoteMutation {
                    apiClient.api.upsertItem(KasirDtoMappers.toUpsertItemRequest(item))
                }
                if (remote.rejected) return remote
            }
        }
        dao.upsertItems(updated)
        return remote
    }

    suspend fun applyBulkAttributes(
        currentItems: List<MasterItemEntity>,
        ids: Set<String>,
        patch: BulkAttributePatch
    ): MutationResult {
        val targets = currentItems.filter { it.id in ids }
        if (targets.isEmpty()) return MutationResult()

        var remote = MutationResult()
        if (apiClient.hasToken()) {
            val hasAttrPatch = patch.category != null || patch.groupName != null || patch.rack != null ||
                patch.supplier != null || patch.unit != null || patch.itemType != null ||
                patch.isConsignment != null || patch.cekFisik != null || patch.stPoin != null || patch.dptVoucher != null
            if (hasAttrPatch) {
                remote = runRemoteMutation {
                    apiClient.api.bulkItemAttributes(KasirDtoMappers.toBulkItemAttributesRequest(ids, patch))
                }
                if (remote.rejected) return remote
            }
            if (patch.isActive != null) {
                remote = runRemoteMutation {
                    apiClient.api.bulkItemStatus(BulkItemStatusRequest(codes = ids.toList(), aktif = patch.isActive))
                }
                if (remote.rejected) return remote
            }
        }

        val updated = targets.map { item ->
            item.copy(
                category = patch.category ?: item.category,
                groupName = patch.groupName ?: item.groupName,
                rack = patch.rack ?: item.rack,
                supplier = patch.supplier ?: item.supplier,
                unit = patch.unit ?: item.unit,
                itemType = patch.itemType ?: item.itemType,
                isConsignment = patch.isConsignment ?: item.isConsignment,
                isActive = patch.isActive ?: item.isActive
            )
        }
        dao.upsertItems(updated)
        return remote
    }

    suspend fun bulkSetItemsActiveStatus(
        currentItems: List<MasterItemEntity>,
        ids: Set<String>,
        aktif: Boolean
    ): MutationResult {
        val targets = currentItems.filter { it.id in ids }
        if (targets.isEmpty()) return MutationResult()
        val remote = if (apiClient.hasToken()) {
            runRemoteMutation {
                apiClient.api.bulkItemStatus(BulkItemStatusRequest(codes = ids.toList(), aktif = aktif))
            }
        } else MutationResult()
        if (remote.rejected) return remote
        dao.upsertItems(targets.map { it.copy(isActive = aktif) })
        return remote
    }

    suspend fun bulkSetCustomersActiveStatus(
        currentCustomers: List<CustomerEntity>,
        ids: Set<String>,
        aktif: Boolean
    ): MutationResult {
        val targets = currentCustomers.filter { it.id in ids }
        if (targets.isEmpty()) return MutationResult()
        val remote = if (apiClient.hasToken()) {
            runRemoteMutation {
                apiClient.api.bulkCustomerStatus(PartnerBulkStatusRequest(codes = ids.toList(), aktif = aktif))
            }
        } else MutationResult()
        if (remote.rejected) return remote
        dao.upsertCustomers(targets.map { it.copy(isActive = aktif) })
        return remote
    }

    suspend fun bulkSetSuppliersActiveStatus(
        currentSuppliers: List<SupplierEntity>,
        ids: Set<String>,
        aktif: Boolean
    ): MutationResult {
        val targets = currentSuppliers.filter { it.id in ids }
        if (targets.isEmpty()) return MutationResult()
        val remote = if (apiClient.hasToken()) {
            runRemoteMutation {
                apiClient.api.bulkSupplierStatus(PartnerBulkStatusRequest(codes = ids.toList(), aktif = aktif))
            }
        } else MutationResult()
        if (remote.rejected) return remote
        dao.upsertSuppliers(targets.map { it.copy(isActive = aktif) })
        return remote
    }

    suspend fun bulkSetEmployeesActiveStatus(
        currentEmployees: List<EmployeeEntity>,
        ids: Set<String>,
        aktif: Boolean
    ): MutationResult {
        val targets = currentEmployees.filter { it.id in ids }
        if (targets.isEmpty()) return MutationResult()
        val remote = if (apiClient.hasToken()) {
            runRemoteMutation {
                apiClient.api.bulkEmployeeStatus(PartnerBulkStatusRequest(codes = ids.toList(), aktif = aktif))
            }
        } else MutationResult()
        if (remote.rejected) return remote
        dao.upsertEmployees(targets.map { it.copy(isActive = aktif) })
        return remote
    }

    // ─── Live Home Dashboard (Zero Dummy, Resilient Multi-Source) ────────────
    suspend fun fetchHomeDashboard(
        period: HomePeriod,
        customFromIso: String = "",
        customToIso: String = ""
    ): ApiResult<HomeDashboardSnapshot> = withContext(Dispatchers.Default) { coroutineScope {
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

        // Fallback terarah (berjalan paralel hanya bila endpoint utama belum menyuplai field lengkap)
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
                null // sudah diambil lewat profitLossKpiRes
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

        // Gabungkan data laba/baris chart bila /trends kosong atau belum menyertakan kolom laba
        if (rawTrendRows.isEmpty()) {
            rawTrendRows = when {
                !chartPlFallback?.dailyRows.isNullOrEmpty() -> chartPlFallback!!.dailyRows
                !chartSalesFallback?.dailyRows.isNullOrEmpty() -> chartSalesFallback!!.dailyRows
                else -> emptyList()
            }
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

        // Bangun seri sumbu tetap (Sen-Min | W1-W4 | Jan-Des | Custom)
        val trendPoints = HomeDashboardParser.buildFixedChartSeries(rawTrendRows, window)

        // Fallback Penjualan per Kelompok (7 Kelompok + Lainnya)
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

        val effectiveRevenue = when {
            (currentMetrics?.revenue ?: 0L) > 0L -> currentMetrics!!.revenue
            (plKpi?.revenue ?: 0L) > 0L -> plKpi!!.revenue
            (kpiSalesFallback?.revenue ?: 0L) > 0L -> kpiSalesFallback!!.revenue
            groupRevSum > 0L -> groupRevSum
            trendRevSum > 0L -> trendRevSum
            else -> 0L
        }
        val effectiveProfit = when {
            (currentMetrics?.profit ?: 0L) != 0L -> currentMetrics!!.profit
            (plKpi?.profit ?: 0L) != 0L -> plKpi!!.profit
            (kpiSalesFallback?.profit ?: 0L) != 0L -> kpiSalesFallback!!.profit
            groupProfitSum != 0L -> groupProfitSum
            trendProfitSum != 0L -> trendProfitSum
            else -> 0L
        }
        val effectiveTxCount = when {
            (currentMetrics?.txCount ?: 0) > 0 -> currentMetrics!!.txCount
            (kpiSalesFallback?.txCount ?: 0) > 0 -> kpiSalesFallback!!.txCount
            (plKpi?.txCount ?: 0) > 0 -> plKpi!!.txCount
            trendTxSum > 0 -> trendTxSum
            else -> 0
        }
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
    } }

    // ─── On-Demand Details, Live Analytics Reports & Server PDFs ─────────────
    suspend fun refreshSaleDetail(sale: SaleEntity): SaleEntity? =
        refreshSaleDetailFull(sale)?.updatedSale

    suspend fun refreshSaleDetailFull(sale: SaleEntity): SaleDetailRefreshOutcome? = withContext(Dispatchers.Default) {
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

    suspend fun refreshPurchaseDetail(po: PurchaseOrderEntity): PurchaseOrderEntity? = withContext(Dispatchers.Default) {
        if (!apiClient.hasToken()) return@withContext null
        val res = safeJsonCall { apiClient.api.getPurchaseDetail(po.poNumber) }
        if (res !is ApiResult.Success) return@withContext null
        val summary = KasirDtoMappers.parseDetailItemsSummary(res.data, isPurchase = true)
        if (summary.isBlank() || summary == po.itemsSummary) return@withContext null
        val updated = po.copy(itemsSummary = summary)
        dao.upsertPurchaseOrder(updated)
        updated
    }

    suspend fun fetchServerReport(filter: ReportFilterState): ReportSnapshot? = withContext(Dispatchers.Default) {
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

    suspend fun fetchServerProductAudit(item: MasterItemEntity, filter: ReportFilterState): ProductAuditDetail? = withContext(Dispatchers.Default) {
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

    suspend fun downloadServerReportPdf(context: Context, filter: ReportFilterState): GeneratedPdfInfo? {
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
        val pages = countPdfPages(res.data)
        if (pages <= 0) return null
        return GeneratedPdfInfo(
            file = res.data,
            fileName = fileName,
            pageCount = pages,
            fileSizeKb = (res.data.length() / 1024L).coerceAtLeast(1L)
        )
    }

    suspend fun downloadSaleReceiptPdf(context: Context, notrans: String): File? {
        if (!apiClient.hasToken()) return null
        val dir = File(context.cacheDir, "transactions").apply { if (!exists()) mkdirs() }
        val safeName = notrans.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val file = File(dir, "Struk_$safeName.pdf")
        val res = safePdfCall(file) { apiClient.pdfApi.getSaleReceiptPdf(notrans) }
        return (res as? ApiResult.Success)?.data
    }

    suspend fun downloadPurchasePdf(context: Context, notrans: String): File? {
        if (!apiClient.hasToken()) return null
        val dir = File(context.cacheDir, "transactions").apply { if (!exists()) mkdirs() }
        val safeName = notrans.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val file = File(dir, "Pembelian_$safeName.pdf")
        val res = safePdfCall(file) { apiClient.pdfApi.getPurchasePdf(notrans) }
        return (res as? ApiResult.Success)?.data
    }

    private suspend fun countPdfPages(file: File): Int = withContext(Dispatchers.IO) {
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            }
        }.getOrDefault(0)
    }

    private suspend fun runRemoteMutation(
        call: suspend () -> retrofit2.Response<okhttp3.ResponseBody>
    ): MutationResult {
        if (!apiClient.hasToken()) return MutationResult(syncedRemote = false)
        return when (val res = safeJsonCall(call)) {
            is ApiResult.Success -> MutationResult(syncedRemote = true)
            is ApiResult.NetworkError -> MutationResult(syncedRemote = false, message = "Tersimpan lokal (offline).")
            is ApiResult.HttpError -> MutationResult(syncedRemote = false, rejected = true, message = res.message)
            is ApiResult.Unauthorized -> MutationResult(syncedRemote = false, rejected = true, message = res.message)
        }
    }

    companion object {
        fun parseQtyAndName(line: String): Pair<Int, String>? {
            val trimmed = line.trim()
            val match = Regex("^(\\d+)x\\s+(.+)$", RegexOption.IGNORE_CASE).find(trimmed) ?: return null
            val qty = match.groupValues[1].toIntOrNull() ?: return null
            val name = match.groupValues[2].trim()
            return qty to name
        }

        fun computeNewPrice(
            cost: Long,
            oldPrice: Long,
            modeTag: String,
            value: Double,
            roundingStep: Long
        ): Long {
            val raw = when (modeTag) {
                "pct_jual" -> oldPrice * (1.0 + value / 100.0)
                "rp_jual" -> oldPrice + value
                "pct_beli" -> cost * (1.0 + value / 100.0)
                "set_margin" -> if (value < 100.0 && cost > 0) cost / (1.0 - value / 100.0) else cost * (1.0 + value / 100.0)
                else -> oldPrice.toDouble()
            }
            val rounded = if (roundingStep > 0L) {
                (raw / roundingStep).roundToLong() * roundingStep
            } else {
                raw.roundToLong()
            }
            return rounded.coerceAtLeast(0L)
        }
    }
}
