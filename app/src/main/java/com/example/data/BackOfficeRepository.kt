package com.example.data

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.example.data.api.ApiResult
import com.example.data.api.AuthSession
import com.example.data.api.BatchPayItem
import com.example.data.api.BatchPayRequest
import com.example.data.api.BulkDeleteRequest
import com.example.data.api.BulkItemStatusRequest
import com.example.data.api.BulkReceiveRequest
import com.example.data.api.CreatePurchaseRequest
import com.example.data.api.GiroRequest
import com.example.data.api.HomeDashboardParser
import com.example.data.api.HomeDashboardSnapshot
import com.example.data.api.HomePeriod
import com.example.data.api.InstallmentPayRequest
import com.example.data.api.KasirApiClient
import com.example.data.api.KasirDtoMappers
import com.example.data.api.KasirReportMapper
import com.example.data.api.LoginRequest
import com.example.data.api.MasterLookupStore
import com.example.data.api.PartnerBulkDeleteRequest
import com.example.data.api.PartnerBulkStatusRequest
import com.example.data.api.PurchaseItemRequest
import com.example.data.api.PurchaseReturnRequest
import com.example.data.api.SaleReturnItem
import com.example.data.api.SaleReturnRequest
import com.example.data.api.StockAdjustmentItem
import com.example.data.api.StockAdjustmentRequest
import com.example.data.api.safeJsonCall
import com.example.data.api.safePdfCall
import com.example.ui.FilterDateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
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
    val hasMore: Boolean
)

data class SyncSummary(
    val items: Int = 0,
    val customers: Int = 0,
    val suppliers: Int = 0,
    val employees: Int = 0,
    val sales: Int = 0,
    val salesTotalCount: Int = 0,
    val salesHasMore: Boolean = false,
    val purchases: Int = 0,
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

class BackOfficeRepository(
    private val dao: BackOfficeDao,
    val apiClient: KasirApiClient = KasirApiClient()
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

    // ─── Full Online Sync + Room Cache ───────────────────────────────────────
    suspend fun syncAllFromServer(poPeriodFilter: String = "Semua"): ApiResult<SyncSummary> = coroutineScope {
        if (!apiClient.hasToken()) {
            return@coroutineScope ApiResult.Unauthorized("Belum ada token sesi. Silakan masuk kembali.")
        }

        val (poFromIso, poToIso) = FilterDateUtils.dateRangeForPeriod(poPeriodFilter)

        val lookupsDef = async { safeJsonCall { apiClient.api.getLookups(refresh = true) } }
        val itemsDef = async {
            val primary = safeJsonCall { apiClient.api.getAllFilteredItems(includeInactive = true, refresh = true) }
            if (primary is ApiResult.Success) primary
            else safeJsonCall { apiClient.api.getItems(limit = 500, includeInactive = true, refresh = true) }
        }
        val customersDef = async { safeJsonCall { apiClient.api.getCustomers() } }
        val suppliersDef = async { safeJsonCall { apiClient.api.getSuppliers() } }
        val employeesDef = async { safeJsonCall { apiClient.api.getEmployees() } }
        val salesDef = async { safeJsonCall { apiClient.api.getSales(page = 1, limit = 100) } }
        val receivablesDef = async { safeJsonCall { apiClient.api.getReceivables(status = "all") } }
        val purchasesDef = async {
            safeJsonCall {
                apiClient.api.getPurchaseReceipts(
                    status = "all",
                    from = poFromIso,
                    to = poToIso,
                    page = 1,
                    limit = 150
                )
            }
        }
        val pendingPosDef = async {
            safeJsonCall {
                apiClient.api.getPurchaseReceipts(
                    status = "po",
                    from = poFromIso,
                    to = poToIso,
                    page = 1,
                    limit = 150
                )
            }
        }
        val payablesDef = async { safeJsonCall { apiClient.api.getPayables(status = "all") } }
        val saleReturnsDef = async { safeJsonCall { apiClient.api.getSaleReturnsReport() } }
        val purchaseReturnsDef = async { safeJsonCall { apiClient.api.getPurchaseReturnsReport() } }
        val girosDef = async { safeJsonCall { apiClient.api.getGiros() } }
        val loyaltyDef = async { safeJsonCall { apiClient.api.getLoyaltySettings() } }

        val lookupsRes = lookupsDef.await()
        val itemsRes = itemsDef.await()
        val customersRes = customersDef.await()
        val suppliersRes = suppliersDef.await()
        val employeesRes = employeesDef.await()
        val salesRes = salesDef.await()
        val receivablesRes = receivablesDef.await()
        val purchasesRes = purchasesDef.await()
        val pendingPosRes = pendingPosDef.await()
        val payablesRes = payablesDef.await()
        val saleReturnsRes = saleReturnsDef.await()
        val purchaseReturnsRes = purchaseReturnsDef.await()
        val girosRes = girosDef.await()
        val loyaltyRes = loyaltyDef.await()

        val allResults = listOf(
            lookupsRes, itemsRes, customersRes, suppliersRes, employeesRes,
            salesRes, receivablesRes, purchasesRes, pendingPosRes, payablesRes,
            saleReturnsRes, purchaseReturnsRes, girosRes, loyaltyRes
        )

        val unauth = allResults.filterIsInstance<ApiResult.Unauthorized>().firstOrNull()
        if (unauth != null) return@coroutineScope unauth

        val successCount = allResults.count { it is ApiResult.Success }
        if (successCount == 0) {
            val firstErr = allResults.filterIsInstance<ApiResult.NetworkError>().firstOrNull()
                ?: allResults.filterIsInstance<ApiResult.HttpError>().firstOrNull()?.let { ApiResult.NetworkError(it.message) }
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
        if (suppliersRes is ApiResult.Success) {
            val parsed = KasirDtoMappers.parseSuppliers(suppliersRes.data)
            dao.clearSuppliers()
            if (parsed.isNotEmpty()) dao.upsertSuppliers(parsed)
            suppliersCount = parsed.size
            parsedSuppliersForLookup = parsed
        } else {
            warnings += "Pemasok"
        }

        val rawLookupsJson = (lookupsRes as? ApiResult.Success)?.data
        val suppliersForLookup = parsedSuppliersForLookup ?: dao.observeSuppliers().first()
        MasterLookupStore.updateFromJson(rawLookupsJson, suppliersForLookup)
        val activeLookups = MasterLookupStore.current

        if (itemsRes is ApiResult.Success) {
            val parsed = KasirDtoMappers.parseItems(itemsRes.data, activeLookups)
            dao.clearItems()
            if (parsed.isNotEmpty()) dao.upsertItems(parsed)
            itemsCount = parsed.size
        } else {
            warnings += "Barang"
        }

        if (customersRes is ApiResult.Success) {
            val parsed = KasirDtoMappers.parseCustomers(customersRes.data)
            dao.clearCustomers()
            if (parsed.isNotEmpty()) dao.upsertCustomers(parsed)
            customersCount = parsed.size
        } else {
            warnings += "Pelanggan"
        }

        if (employeesRes is ApiResult.Success) {
            val parsed = KasirDtoMappers.parseEmployees(employeesRes.data)
            dao.clearEmployees()
            if (parsed.isNotEmpty()) dao.upsertEmployees(parsed)
            employeesCount = parsed.size
        } else {
            warnings += "Karyawan"
        }

        var salesTotalCount = 0
        var salesHasMore = false
        if (salesRes is ApiResult.Success || receivablesRes is ApiResult.Success) {
            val salesRaw = (salesRes as? ApiResult.Success)?.data.orEmpty()
            val pageRowsOnly = if (salesRaw.isNotBlank()) KasirDtoMappers.parseSales(salesRaw, null) else emptyList()
            val pageMeta = KasirDtoMappers.parseSalesPagination(
                salesRawJson = salesRaw,
                returnedRows = pageRowsOnly.size,
                page = 1,
                limit = 100
            )
            val existingSummaryById = dao.observeSales().first().associate { it.id to it.itemsSummary }
            val parsed = KasirDtoMappers.parseSales(
                salesRawJson = salesRaw,
                receivablesRawJson = (receivablesRes as? ApiResult.Success)?.data
            ).map { s ->
                if (s.itemsSummary.isBlank() && !existingSummaryById[s.id].isNullOrBlank()) {
                    s.copy(itemsSummary = existingSummaryById[s.id].orEmpty())
                } else s
            }
            dao.clearSales()
            if (parsed.isNotEmpty()) dao.upsertSales(parsed)
            salesCount = parsed.size
            salesTotalCount = maxOf(pageMeta.total, parsed.size)
            salesHasMore = pageMeta.hasMore
        } else {
            warnings += "Penjualan"
        }

        var purchasingMeta: KasirDtoMappers.PurchasingSummaryMeta? = null
        if (purchasesRes is ApiResult.Success || pendingPosRes is ApiResult.Success || payablesRes is ApiResult.Success) {
            purchasingMeta = (purchasesRes as? ApiResult.Success)?.let { KasirDtoMappers.parsePurchasingMeta(it.data) }
                ?: (pendingPosRes as? ApiResult.Success)?.let { KasirDtoMappers.parsePurchasingMeta(it.data) }

            val existingSummaryByNo = dao.observePurchaseOrders().first().associate { it.poNumber to it.itemsSummary }
            val parsed = KasirDtoMappers.parsePurchaseOrders(
                receiptsRawJson = (purchasesRes as? ApiResult.Success)?.data.orEmpty(),
                payablesRawJson = (payablesRes as? ApiResult.Success)?.data,
                pendingPosRawJson = (pendingPosRes as? ApiResult.Success)?.data,
                lookups = activeLookups
            ).map { po ->
                if (po.itemsSummary.isBlank() && !existingSummaryByNo[po.poNumber].isNullOrBlank()) {
                    po.copy(itemsSummary = existingSummaryByNo[po.poNumber].orEmpty())
                } else po
            }
            dao.clearPurchaseOrders()
            if (parsed.isNotEmpty()) dao.upsertPurchaseOrders(parsed)
            purchasesCount = purchasingMeta?.total ?: parsed.size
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
            dao.clearReturns()
            if (combined.isNotEmpty()) dao.upsertReturns(combined)
            returnsCount = combined.size
        }

        if (girosRes is ApiResult.Success) {
            val parsed = KasirDtoMappers.parseGiros(girosRes.data)
            dao.clearBilyetGiros()
            if (parsed.isNotEmpty()) dao.upsertBilyetGiros(parsed)
            girosCount = parsed.size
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
                purchases = purchasesCount,
                returns = returnsCount,
                giros = girosCount,
                purchasingMeta = purchasingMeta,
                loyaltySettings = parsedLoyalty,
                masterLookupsJson = rawLookupsJson,
                warnings = warnings
            )
        )
    }

    /**
     * Memuat ulang daftar PO/GRN + ringkasan meta resmi dari server sesuai filter periode
     * ("Semua" -> 2020-01-01..akhir tahun, "Hari Ini", "7 Hari", "Bulan Ini").
     */
    suspend fun fetchPurchasingForPeriod(periodFilter: String): ApiResult<KasirDtoMappers.PurchasingSummaryMeta> =
        coroutineScope {
            if (!apiClient.hasToken()) {
                return@coroutineScope ApiResult.Unauthorized("Belum ada token sesi.")
            }
            val (fromIso, toIso) = FilterDateUtils.dateRangeForPeriod(periodFilter)
            val allDef = async {
                safeJsonCall {
                    apiClient.api.getPurchaseReceipts(
                        status = "all",
                        from = fromIso,
                        to = toIso,
                        page = 1,
                        limit = 150
                    )
                }
            }
            val pendingDef = async {
                safeJsonCall {
                    apiClient.api.getPurchaseReceipts(
                        status = "po",
                        from = fromIso,
                        to = toIso,
                        page = 1,
                        limit = 150
                    )
                }
            }
            val payablesDef = async {
                safeJsonCall { apiClient.api.getPayables(status = "all") }
            }

            val allRes = allDef.await()
            val pendingRes = pendingDef.await()
            val payablesRes = payablesDef.await()

            val results = listOf(allRes, pendingRes, payablesRes)
            results.filterIsInstance<ApiResult.Unauthorized>().firstOrNull()?.let { return@coroutineScope it }

            if (allRes !is ApiResult.Success && pendingRes !is ApiResult.Success) {
                val err = results.filterIsInstance<ApiResult.NetworkError>().firstOrNull()
                    ?: results.filterIsInstance<ApiResult.HttpError>().firstOrNull()
                    ?: ApiResult.NetworkError("Gagal memuat data pembelian.")
                return@coroutineScope err
            }

            val meta = (allRes as? ApiResult.Success)?.let { KasirDtoMappers.parsePurchasingMeta(it.data) }
                ?: (pendingRes as? ApiResult.Success)?.let { KasirDtoMappers.parsePurchasingMeta(it.data) }
                ?: KasirDtoMappers.PurchasingSummaryMeta()

            val existingSummaryByNo = dao.observePurchaseOrders().first().associate { it.poNumber to it.itemsSummary }
            val parsed = KasirDtoMappers.parsePurchaseOrders(
                receiptsRawJson = (allRes as? ApiResult.Success)?.data.orEmpty(),
                payablesRawJson = (payablesRes as? ApiResult.Success)?.data,
                pendingPosRawJson = (pendingRes as? ApiResult.Success)?.data
            ).map { po ->
                if (po.itemsSummary.isBlank() && !existingSummaryByNo[po.poNumber].isNullOrBlank()) {
                    po.copy(itemsSummary = existingSummaryByNo[po.poNumber].orEmpty())
                } else po
            }
            dao.clearPurchaseOrders()
            if (parsed.isNotEmpty()) dao.upsertPurchaseOrders(parsed)
            ApiResult.Success(meta)
        }

    /**
     * Memuat daftar transaksi penjualan & piutang dari server dengan dukungan paginasi (infinite scroll).
     * Halaman 1 menggantikan cache lokal dan menyinkronkan piutang; halaman > 1 menambahkan baris berikutnya.
     */
    suspend fun fetchSalesForPeriod(
        periodFilter: String,
        page: Int = 1,
        limit: Int = 100
    ): ApiResult<SalesPageResult> = coroutineScope {
        if (!apiClient.hasToken()) {
            return@coroutineScope ApiResult.Unauthorized("Belum ada token sesi.")
        }
        val (fromIso, toIso) = FilterDateUtils.dateRangeForPeriod(periodFilter)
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
        val receivablesDef = if (page == 1) {
            async { safeJsonCall { apiClient.api.getReceivables(status = "all") } }
        } else {
            null
        }

        val salesRes = salesDef.await()
        val receivablesRes = receivablesDef?.await()

        val results = listOfNotNull(salesRes, receivablesRes)
        results.filterIsInstance<ApiResult.Unauthorized>().firstOrNull()?.let { return@coroutineScope it }

        if (salesRes !is ApiResult.Success && receivablesRes !is ApiResult.Success) {
            val err = results.filterIsInstance<ApiResult.NetworkError>().firstOrNull()
                ?: results.filterIsInstance<ApiResult.HttpError>().firstOrNull()
                ?: ApiResult.NetworkError("Gagal memuat data penjualan.")
            return@coroutineScope err
        }

        val salesRaw = (salesRes as? ApiResult.Success)?.data.orEmpty()
        val pageRowsOnly = if (salesRaw.isNotBlank()) KasirDtoMappers.parseSales(salesRaw, null) else emptyList()
        val pageMeta = KasirDtoMappers.parseSalesPagination(
            salesRawJson = salesRaw,
            returnedRows = pageRowsOnly.size,
            page = page,
            limit = limit
        )

        val existingList = dao.observeSales().first()
        val existingSummaryById = existingList.associate { it.id to it.itemsSummary }
        val existingById = existingList.associateBy { it.id }

        val parsed = KasirDtoMappers.parseSales(
            salesRawJson = salesRaw,
            receivablesRawJson = (receivablesRes as? ApiResult.Success)?.data
        ).map { s ->
            val prev = existingById[s.id]
            val withSummary = if (s.itemsSummary.isBlank() && !existingSummaryById[s.id].isNullOrBlank()) {
                s.copy(itemsSummary = existingSummaryById[s.id].orEmpty())
            } else s
            if (page > 1 && prev != null && prev.remainingBalance > 0L && withSummary.remainingBalance == 0L) {
                // Pertahankan status piutang yang sudah digabung di halaman 1
                withSummary.copy(paidAmount = prev.paidAmount, dueDateIso = prev.dueDateIso, status = prev.status)
            } else {
                withSummary
            }
        }

        if (page == 1) {
            dao.clearSales()
        }
        if (parsed.isNotEmpty()) {
            dao.upsertSales(parsed)
        }
        val totalLoadedNow = if (page == 1) parsed.size else (existingList.map { it.id }.toSet() + parsed.map { it.id }).size
        val hasMore = if (page > 1 && pageRowsOnly.isEmpty()) false else pageMeta.hasMore

        ApiResult.Success(
            SalesPageResult(
                loadedCount = parsed.size,
                page = page,
                totalCount = maxOf(pageMeta.total, totalLoadedNow),
                hasMore = hasMore
            )
        )
    }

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
    suspend fun ensureSeeded() {
        if (dao.countItems() == 0) {
            seedAll()
        }
    }

    suspend fun clearAllLocalTables() {
        dao.clearItems()
        dao.clearCustomers()
        dao.clearSuppliers()
        dao.clearEmployees()
        dao.clearSales()
        dao.clearPurchaseOrders()
        dao.clearReturns()
        dao.clearInstallments()
        dao.clearBilyetGiros()
    }

    suspend fun resetToSeed() {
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
        val remote = runRemoteMutation {
            apiClient.api.upsertItem(KasirDtoMappers.toUpsertItemRequest(item))
        }
        if (!remote.rejected) dao.upsertItem(item)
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

        val whCode = po.warehouse.trim().takeIf { it.isNotBlank() }?.let {
            MasterLookupStore.current.resolveWarehouseCode(it).ifBlank { it }
        }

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
                hargaJual = matched.price.toDouble()
            )
        }

        val effectiveBayar = jmlBayar ?: if (receiveImmediately && po.paymentMethod.equals("Cash", ignoreCase = true)) {
            po.total
        } else {
            0L
        }

        val remote = if (apiClient.hasToken() && purchaseItems.isNotEmpty()) {
            val req = CreatePurchaseRequest(
                kodePemasok = supplierCode,
                noFaktur = noFaktur?.trim()?.ifBlank { null } ?: po.poNumber,
                caraBayar = po.paymentMethod,
                keterangan = po.notes.ifBlank { null },
                kodeGudang = whCode,
                potongan = potongan.coerceAtLeast(0L).toDouble(),
                biayaLain = biayaLain.coerceAtLeast(0L).toDouble(),
                jmlBayar = effectiveBayar.coerceAtLeast(0L).toDouble(),
                jmlCicilan = jmlCicilan.coerceAtLeast(0),
                tglJatuhTempo = po.dueDateIso.ifBlank { null },
                isOrderOnly = !receiveImmediately,
                items = purchaseItems
            )
            runRemoteMutation {
                if (receiveImmediately) apiClient.api.createPurchaseReceipt(req)
                else apiClient.api.createPurchaseOrder(req)
            }
        } else {
            MutationResult()
        }

        if (!remote.rejected) dao.upsertPurchaseOrder(po)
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

        val whCode = (receiveDetail?.kodeGudang ?: kodeGudang)?.trim()?.takeIf { it.isNotBlank() }?.let {
            MasterLookupStore.current.resolveWarehouseCode(it).ifBlank { it }
        }
        val normalizedDetail = receiveDetail?.copy(kodeGudang = whCode ?: receiveDetail.kodeGudang)
        val remote = runRemoteMutation {
            if (pending.size == 1) {
                apiClient.api.receivePurchaseOrder(
                    notrans = pending.first().poNumber,
                    kodeGudang = whCode,
                    request = normalizedDetail
                )
            } else {
                apiClient.api.bulkReceivePurchaseOrders(
                    BulkReceiveRequest(notransList = pending.map { it.poNumber }, kodeGudang = whCode)
                )
            }
        }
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
            val paid = if (po.paymentMethod.equals("Cash", ignoreCase = true)) po.total else po.paidAmount
            po.copy(status = "Diterima", paidAmount = paid)
        }

        dao.upsertPurchaseOrders(updatedPos)
        stockMap.forEach { (id, newStock) ->
            val old = catalogItems.firstOrNull { it.id == id }?.stock
            if (old != null && old != newStock) {
                dao.updateItemStock(id, newStock)
            }
        }
        return updatedPos.size to remote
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
        denda: Long = 0L
    ): MutationResult {
        val applied = amount.coerceAtLeast(0L)
        val safePotongan = potongan.coerceAtLeast(0L)
        val safeDenda = denda.coerceAtLeast(0L)
        if (applied <= 0L && safePotongan <= 0L) return MutationResult()

        val remote = runRemoteMutation {
            apiClient.api.payReceivable(
                notrans = sale.id,
                request = InstallmentPayRequest(
                    setoranKe = 1,
                    jmlBayar = applied.toDouble(),
                    potongan = safePotongan.toDouble(),
                    denda = safeDenda.toDouble(),
                    keterangan = listOf(method, notes.trim()).filter { it.isNotBlank() }.joinToString(" - ")
                )
            )
        }
        if (remote.rejected) return remote

        val settledPrincipal = (applied + safePotongan).coerceIn(0L, sale.remainingBalance)
        val newPaid = (sale.paidAmount + settledPrincipal).coerceAtMost(sale.total)
        val newStatus = if (newPaid >= sale.total) "Lunas" else "Belum Lunas"
        dao.upsertSale(sale.copy(paidAmount = newPaid, status = newStatus))
        dao.upsertInstallment(
            InstallmentPaymentEntity(
                id = paymentId,
                txType = "RECEIVABLE",
                refNumber = sale.id,
                partyName = sale.customer,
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

        val remote = runRemoteMutation {
            apiClient.api.payPayable(
                notrans = po.poNumber,
                request = InstallmentPayRequest(
                    setoranKe = 1,
                    jmlBayar = applied.toDouble(),
                    potongan = safePotongan.toDouble(),
                    denda = safeDenda.toDouble(),
                    keterangan = listOf(method, notes.trim()).filter { it.isNotBlank() }.joinToString(" - ")
                )
            )
        }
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
                )
            )
        }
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
        val remote = runRemoteMutation {
            apiClient.api.batchPayPayables(BatchPayRequest(items = valid))
        }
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

    suspend fun recordTransactionReturn(
        ret: TransactionReturnEntity,
        returnedQtyByItemName: Map<String, Int>,
        catalogItems: List<MasterItemEntity>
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

        val remote = if (apiClient.hasToken() && apiItems.isNotEmpty()) {
            runRemoteMutation {
                if (ret.returnType == "SALE") {
                    apiClient.api.createSaleReturn(
                        SaleReturnRequest(noRefPenjualan = ret.refNumber, items = apiItems)
                    )
                } else {
                    apiClient.api.createPurchaseReturn(
                        PurchaseReturnRequest(
                            noRefPembelian = ret.refNumber,
                            keterangan = ret.reason.ifBlank { null },
                            items = apiItems
                        )
                    )
                }
            }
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
        val remote = runRemoteMutation {
            apiClient.api.saveGiro(
                GiroRequest(
                    noBg = giro.giroNumber,
                    jmlBg = giro.amount.toDouble(),
                    jatuhTempo = giro.dueDateIso,
                    noRef = giro.refPoNumber.takeIf { it.isNotBlank() && it != "-" },
                    keterangan = listOf(giro.bankName, giro.status, giro.notes)
                        .filter { it.isNotBlank() }
                        .joinToString(" | ")
                )
            )
        }
        if (!remote.rejected) dao.upsertBilyetGiro(giro)
        return remote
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
    ): ApiResult<HomeDashboardSnapshot> = coroutineScope {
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
                isFromServer = true
            )
        )
    }

    // ─── On-Demand Details, Live Analytics Reports & Server PDFs ─────────────
    suspend fun refreshSaleDetail(sale: SaleEntity): SaleEntity? {
        if (!apiClient.hasToken()) return null
        val res = safeJsonCall { apiClient.api.getSaleDetail(sale.id) }
        if (res !is ApiResult.Success) return null
        val summary = KasirDtoMappers.parseDetailItemsSummary(res.data)
        if (summary.isBlank() || summary == sale.itemsSummary) return null
        val updated = sale.copy(itemsSummary = summary)
        dao.upsertSale(updated)
        return updated
    }

    suspend fun refreshPurchaseDetail(po: PurchaseOrderEntity): PurchaseOrderEntity? {
        if (!apiClient.hasToken()) return null
        val res = safeJsonCall { apiClient.api.getPurchaseDetail(po.poNumber) }
        if (res !is ApiResult.Success) return null
        val summary = KasirDtoMappers.parseDetailItemsSummary(res.data)
        if (summary.isBlank() || summary == po.itemsSummary) return null
        val updated = po.copy(itemsSummary = summary)
        dao.upsertPurchaseOrder(updated)
        return updated
    }

    suspend fun fetchServerReport(filter: ReportFilterState): ReportSnapshot? {
        if (!apiClient.hasToken() || filter.reportKind.isPdfOnly) return null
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
        return (res as? ApiResult.Success)?.let { KasirReportMapper.parseReportSnapshot(filter, it.data, lookups) }
    }

    suspend fun fetchServerProductAudit(item: MasterItemEntity, filter: ReportFilterState): ProductAuditDetail? {
        if (!apiClient.hasToken()) return null
        val (fromIso, toIso) = KasirReportMapper.computeDateRangeIso(filter)
        val res = safeJsonCall {
            apiClient.api.getProductTransactions(
                kodeBarang = item.id,
                from = fromIso,
                to = toIso,
                limit = 150
            )
        }
        return (res as? ApiResult.Success)?.let { KasirReportMapper.parseProductAudit(item, it.data) }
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
