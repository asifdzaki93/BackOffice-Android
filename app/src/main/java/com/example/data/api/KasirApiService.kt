package com.example.data.api

import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

/**
 * Kontrak Retrofit lengkap mengikuti swagger.json v1 Kasir API Service (SIMPOS Bridge).
 * Seluruh response memakai Response<ResponseBody> agar lapisan FlexibleJsonParser dapat
 * menangani pembungkus & variasi penamaan kolom Firebird/ASP.NET IActionResult secara aman.
 */
interface KasirApiService {

    // ─── Auth & App ──────────────────────────────────────────────────────────
    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): Response<ResponseBody>

    @GET("api/auth/me/menus")
    suspend fun getMyMenus(): Response<ResponseBody>

    @POST("api/auth/change-password")
    suspend fun changePassword(@Body request: SetApiPasswordRequest): Response<ResponseBody>

    @POST("api/auth/verify-supervisor")
    suspend fun verifySupervisor(@Body request: VerifySupervisorRequest): Response<ResponseBody>

    @GET("api/app/health")
    suspend fun health(): Response<ResponseBody>

    @GET("api/app/settings")
    suspend fun getAppSettings(): Response<ResponseBody>

    @GET("api/app/loyalty-settings")
    suspend fun getLoyaltySettings(): Response<ResponseBody>

    @PUT("api/app/loyalty-settings")
    suspend fun updateLoyaltySettings(@Body request: LoyaltySettingsDto): Response<ResponseBody>

    // ─── Sync & Master: Lookups, Enums & Items ───────────────────────────────
    @GET("api/sync/versions")
    suspend fun getSyncVersions(): Response<ResponseBody>

    @GET("api/master/enums")
    suspend fun getMasterEnums(
        @Query("refresh") refresh: Boolean = false,
        @Header("If-None-Match") ifNoneMatch: String? = null
    ): Response<ResponseBody>

    @GET("api/master/lookups")
    suspend fun getLookups(
        @Query("refresh") refresh: Boolean = false,
        @Header("If-None-Match") ifNoneMatch: String? = null
    ): Response<ResponseBody>

    @GET("api/master/items/all-filtered")
    suspend fun getAllFilteredItems(
        @Query("includeInactive") includeInactive: Boolean = true,
        @Query("refresh") refresh: Boolean = false,
        @Header("If-None-Match") ifNoneMatch: String? = null
    ): Response<ResponseBody>

    @GET("api/master/items")
    suspend fun getItems(
        @Query("limit") limit: Int = 500,
        @Query("offset") offset: Int = 0,
        @Query("page") page: Int? = null,
        @Query("q") query: String? = null,
        @Query("includeInactive") includeInactive: Boolean = true,
        @Query("refresh") refresh: Boolean = false
    ): Response<ResponseBody>

    @GET("api/master/items/summary")
    suspend fun getItemsSummary(
        @Query("includeInactive") includeInactive: Boolean = false,
        @Query("refresh") refresh: Boolean = false
    ): Response<ResponseBody>

    @GET("api/master/items/{kode}")
    suspend fun getItemDetail(@Path("kode") kode: String): Response<ResponseBody>

    @POST("api/master/items")
    suspend fun upsertItem(@Body request: UpsertItemRequest): Response<ResponseBody>

    @DELETE("api/master/items/{kode}")
    suspend fun deleteItem(@Path("kode") kode: String): Response<ResponseBody>

    @POST("api/master/items/bulk-status")
    suspend fun bulkItemStatus(@Body request: BulkItemStatusRequest): Response<ResponseBody>

    @POST("api/master/items/bulk-attributes")
    suspend fun bulkItemAttributes(@Body request: BulkItemAttributesRequest): Response<ResponseBody>

    @POST("api/master/items/bulk-pricing")
    suspend fun bulkItemPricing(@Body request: BulkItemPricingRequest): Response<ResponseBody>

    @POST("api/master/items/bulk-delete")
    suspend fun bulkDeleteItems(@Body request: BulkDeleteRequest): Response<ResponseBody>

    @Streaming
    @POST("api/master/items/barcode-pdf")
    suspend fun exportBarcodePdf(@Body request: BarcodePdfRequest): Response<ResponseBody>

    @Streaming
    @POST("api/master/items/export-pdf")
    suspend fun exportItemsPdf(@Body request: ItemsExportPdfRequest): Response<ResponseBody>

    @GET("api/master/items/next-plu")
    suspend fun getNextItemPlu(
        @Query("divisi") divisi: String? = null,
        @Query("kelompok") kelompok: String? = null
    ): Response<ResponseBody>

    @GET("api/master/items/scan/{code}")
    suspend fun scanItemByCode(@Path("code") code: String): Response<ResponseBody>

    @PUT("api/master/items/{kode}/pricing")
    suspend fun updateItemPricing(
        @Path("kode") kode: String,
        @Body request: ItemPricingRequest
    ): Response<ResponseBody>

    @POST("api/master/items/{kode}/units")
    suspend fun upsertItemUnit(
        @Path("kode") kode: String,
        @Body request: UnitConversionRequest
    ): Response<ResponseBody>

    @DELETE("api/master/items/{kode}/units/{kodeSatuan}")
    suspend fun deleteItemUnit(
        @Path("kode") kode: String,
        @Path("kodeSatuan") kodeSatuan: String
    ): Response<ResponseBody>

    @PUT("api/master/items/{kode}/bundle")
    suspend fun setItemBundleComponents(
        @Path("kode") kode: String,
        @Body components: List<BundleComponentRequest>,
        @Query("syncHpp") syncHpp: Boolean = false
    ): Response<ResponseBody>

    // ─── Master: Entity Images (items / customers / employees) ───────────────
    @Streaming
    @GET("api/master/{entity}/{kode}/image")
    suspend fun getEntityImage(
        @Path("entity") entity: String,
        @Path("kode") kode: String
    ): Response<ResponseBody>

    @Multipart
    @POST("api/master/{entity}/{kode}/image")
    suspend fun uploadEntityImage(
        @Path("entity") entity: String,
        @Path("kode") kode: String,
        @Part file: MultipartBody.Part
    ): Response<ResponseBody>

    @DELETE("api/master/{entity}/{kode}/image")
    suspend fun deleteEntityImage(
        @Path("entity") entity: String,
        @Path("kode") kode: String
    ): Response<ResponseBody>

    // ─── Master: Customers ───────────────────────────────────────────────────
    @GET("api/master/customers")
    suspend fun getCustomers(@Query("q") query: String? = null): Response<ResponseBody>

    @POST("api/master/customers")
    suspend fun upsertCustomer(@Body request: UpsertCustomerRequest): Response<ResponseBody>

    @DELETE("api/master/customers/{kode}")
    suspend fun deleteCustomer(@Path("kode") kode: String): Response<ResponseBody>

    @POST("api/master/customers/bulk-status")
    suspend fun bulkCustomerStatus(@Body request: PartnerBulkStatusRequest): Response<ResponseBody>

    @POST("api/master/customers/bulk-options")
    suspend fun bulkCustomerOptions(@Body request: CustomerBulkOptionsRequest): Response<ResponseBody>

    @POST("api/master/customers/bulk-delete")
    suspend fun bulkCustomerDelete(@Body request: PartnerBulkDeleteRequest): Response<ResponseBody>

    @Streaming
    @POST("api/master/customers/export-pdf")
    suspend fun exportCustomersPdf(@Body request: PartnersExportPdfRequest): Response<ResponseBody>

    @Streaming
    @POST("api/master/customers/member-cards-pdf")
    suspend fun exportMemberCardsPdf(@Body request: MemberCardPdfRequest): Response<ResponseBody>

    @GET("api/master/customers/{kode}/loyalty-history")
    suspend fun getCustomerLoyaltyHistory(@Path("kode") kode: String): Response<ResponseBody>

    @POST("api/master/customers/points/reset")
    suspend fun resetCustomerPoints(@Body request: ResetPointsRequest): Response<ResponseBody>

    @GET("api/master/customers/next-code")
    suspend fun getNextCustomerCode(): Response<ResponseBody>

    @POST("api/master/customers/extend-expired")
    suspend fun extendCustomerExpired(@Body request: ExtendExpiredRequest): Response<ResponseBody>

    // ─── Master: Suppliers ───────────────────────────────────────────────────
    @GET("api/master/suppliers")
    suspend fun getSuppliers(@Query("q") query: String? = null): Response<ResponseBody>

    @POST("api/master/suppliers")
    suspend fun upsertSupplier(@Body request: UpsertSupplierRequest): Response<ResponseBody>

    @DELETE("api/master/suppliers/{kode}")
    suspend fun deleteSupplier(@Path("kode") kode: String): Response<ResponseBody>

    @POST("api/master/suppliers/bulk-status")
    suspend fun bulkSupplierStatus(@Body request: PartnerBulkStatusRequest): Response<ResponseBody>

    @POST("api/master/suppliers/bulk-delete")
    suspend fun bulkSupplierDelete(@Body request: PartnerBulkDeleteRequest): Response<ResponseBody>

    @Streaming
    @POST("api/master/suppliers/export-pdf")
    suspend fun exportSuppliersPdf(@Body request: PartnersExportPdfRequest): Response<ResponseBody>

    @GET("api/master/suppliers/next-code")
    suspend fun getNextSupplierCode(): Response<ResponseBody>

    // ─── Master: Employees ───────────────────────────────────────────────────
    @GET("api/master/employees")
    suspend fun getEmployees(@Query("q") query: String? = null): Response<ResponseBody>

    @GET("api/master/employees/next-code")
    suspend fun getNextEmployeeCode(): Response<ResponseBody>

    @POST("api/master/employees")
    suspend fun upsertEmployee(@Body request: UpsertEmployeeRequest): Response<ResponseBody>

    @DELETE("api/master/employees/{kode}")
    suspend fun deleteEmployee(@Path("kode") kode: String): Response<ResponseBody>

    @POST("api/master/employees/bulk-status")
    suspend fun bulkEmployeeStatus(@Body request: PartnerBulkStatusRequest): Response<ResponseBody>

    @POST("api/master/employees/bulk-commission")
    suspend fun bulkEmployeeCommission(@Body request: EmployeeBulkCommissionRequest): Response<ResponseBody>

    @POST("api/master/employees/bulk-delete")
    suspend fun bulkEmployeeDelete(@Body request: PartnerBulkDeleteRequest): Response<ResponseBody>

    @POST("api/master/employees/points/reset")
    suspend fun resetEmployeePoints(@Body request: ResetPointsRequest): Response<ResponseBody>

    @POST("api/master/employees/{kode}/points")
    suspend fun adjustEmployeePoints(
        @Path("kode") kode: String,
        @Body request: EmployeePointAdjustRequest
    ): Response<ResponseBody>

    // ─── Master: Reference Entities (8 Entitas di Menu Lainnya) ──────────────
    @GET("api/master/{entity}")
    suspend fun getMasterReferences(@Path("entity") entity: String): Response<ResponseBody>

    @POST("api/master/{entity}")
    suspend fun upsertMasterReference(
        @Path("entity") entity: String,
        @Body request: Map<String, String>
    ): Response<ResponseBody>

    @DELETE("api/master/{entity}/{kode}")
    suspend fun deleteMasterReference(
        @Path("entity") entity: String,
        @Path("kode") kode: String
    ): Response<ResponseBody>

    // ─── POS / Sales & Receivables ───────────────────────────────────────────
    @GET("api/pos/sales")
    suspend fun getSales(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 100
    ): Response<ResponseBody>

    @GET("api/pos/sales/{notrans}")
    suspend fun getSaleDetail(@Path("notrans") notrans: String): Response<ResponseBody>

    @GET("api/pos/sales/{notrans}/receipt-payload")
    suspend fun getSaleReceiptPayload(@Path("notrans") notrans: String): Response<ResponseBody>

    @Streaming
    @GET("api/pos/sales/{notrans}/receipt-pdf")
    suspend fun getSaleReceiptPdf(@Path("notrans") notrans: String): Response<ResponseBody>

    @GET("api/pos/customers/{kode}/status")
    suspend fun getCustomerStatus(@Path("kode") kode: String): Response<ResponseBody>

    @POST("api/pos/customers/{kode}/renew")
    suspend fun renewCustomerMember(
        @Path("kode") kode: String,
        @Query("months") months: Int = 12
    ): Response<ResponseBody>

    @POST("api/pos/sales")
    suspend fun createSale(
        @Body request: CreateSaleRequest,
        @Header("Idempotency-Key") idempotencyKey: String? = null
    ): Response<ResponseBody>

    @POST("api/pos/service-orders/{notrans}/installments/{ke}/pay")
    suspend fun payServiceInstallment(
        @Path("notrans") notrans: String,
        @Path("ke") ke: Int,
        @Body request: ServiceInstallmentPayRequest
    ): Response<ResponseBody>

    @POST("api/pos/returns")
    suspend fun createSaleReturn(
        @Body request: SaleReturnRequest,
        @Header("Idempotency-Key") idempotencyKey: String? = null
    ): Response<ResponseBody>

    @GET("api/pos/returns/{notrans}")
    suspend fun getSaleReturnDetail(
        @Path("notrans") notrans: String
    ): Response<ResponseBody>

    @GET("api/pos/cart-promo")
    suspend fun getCartPromo(
        @Query("total") total: Double
    ): Response<ResponseBody>

    @GET("api/pos/receivables")
    suspend fun getReceivables(
        @Query("customer") customer: String? = null,
        @Query("status") status: String? = "all"
    ): Response<ResponseBody>

    @POST("api/pos/receivables/{notrans}/pay")
    suspend fun payReceivable(
        @Path("notrans") notrans: String,
        @Body request: InstallmentPayRequest,
        @Header("Idempotency-Key") idempotencyKey: String? = null
    ): Response<ResponseBody>

    @POST("api/pos/receivables/batch-pay")
    suspend fun batchPayReceivables(
        @Body request: BatchPayRequest,
        @Header("Idempotency-Key") idempotencyKey: String? = null
    ): Response<ResponseBody>

    // ─── Purchasing, GRN, Payables & Giro ────────────────────────────────────
    @GET("api/purchasing/receipts")
    suspend fun getPurchaseReceipts(
        @Query("status") status: String? = "all",
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 100
    ): Response<ResponseBody>

    @GET("api/purchasing/receipts/{notrans}")
    suspend fun getPurchaseDetail(@Path("notrans") notrans: String): Response<ResponseBody>

    @Streaming
    @GET("api/purchasing/receipts/{notrans}/pdf")
    suspend fun getPurchasePdf(@Path("notrans") notrans: String): Response<ResponseBody>

    @POST("api/purchasing/orders")
    suspend fun createPurchaseOrder(
        @Body request: CreatePurchaseRequest,
        @Header("Idempotency-Key") idempotencyKey: String? = null
    ): Response<ResponseBody>

    @POST("api/purchasing/receipts")
    suspend fun createPurchaseReceipt(
        @Body request: CreatePurchaseRequest,
        @Header("Idempotency-Key") idempotencyKey: String? = null
    ): Response<ResponseBody>

    @GET("api/purchasing/last-prices")
    suspend fun getLastPurchasePrices(
        @Query("codes") codes: String? = null,
        @Query("supplier") supplier: String? = null,
        @Query("limit") limit: Int = 2000
    ): Response<ResponseBody>

    @GET("api/purchasing/low-stock-suggestions")
    suspend fun getLowStockSuggestions(
        @Query("supplier") supplier: String? = null,
        @Query("divisi") divisi: String? = null,
        @Query("kelompok") kelompok: String? = null
    ): Response<ResponseBody>

    @POST("api/purchasing/orders/{notrans}/receive")
    suspend fun receivePurchaseOrder(
        @Path("notrans") notrans: String,
        @Query("kodeGudang") kodeGudang: String? = null,
        @Body request: ReceiveOrderRequest? = null,
        @Header("Idempotency-Key") idempotencyKey: String? = null
    ): Response<ResponseBody>

    @POST("api/purchasing/orders/bulk-receive")
    suspend fun bulkReceivePurchaseOrders(
        @Body request: BulkReceiveRequest,
        @Header("Idempotency-Key") idempotencyKey: String? = null
    ): Response<ResponseBody>

    @DELETE("api/purchasing/orders/{notrans}")
    suspend fun deletePurchaseOrder(@Path("notrans") notrans: String): Response<ResponseBody>

    @GET("api/purchasing/payables")
    suspend fun getPayables(
        @Query("supplier") supplier: String? = null,
        @Query("status") status: String? = "all"
    ): Response<ResponseBody>

    @GET("api/purchasing/payables/by-supplier/{kodePemasok}")
    suspend fun getPayablesBySupplier(@Path("kodePemasok") kodePemasok: String): Response<ResponseBody>

    @POST("api/purchasing/payables/{notrans}/pay")
    suspend fun payPayable(
        @Path("notrans") notrans: String,
        @Body request: InstallmentPayRequest,
        @Header("Idempotency-Key") idempotencyKey: String? = null
    ): Response<ResponseBody>

    @POST("api/purchasing/payables/batch-pay")
    suspend fun batchPayPayables(
        @Body request: BatchPayRequest,
        @Header("Idempotency-Key") idempotencyKey: String? = null
    ): Response<ResponseBody>

    @POST("api/purchasing/returns")
    suspend fun createPurchaseReturn(
        @Body request: PurchaseReturnRequest,
        @Header("Idempotency-Key") idempotencyKey: String? = null
    ): Response<ResponseBody>

    @GET("api/purchasing/returns/{notrans}")
    suspend fun getPurchaseReturnDetail(
        @Path("notrans") notrans: String
    ): Response<ResponseBody>

    @GET("api/purchasing/giro")
    suspend fun getGiros(): Response<ResponseBody>

    @POST("api/purchasing/giro")
    suspend fun saveGiro(
        @Body request: GiroRequest,
        @Header("Idempotency-Key") idempotencyKey: String? = null
    ): Response<ResponseBody>

    @PUT("api/purchasing/giro/{noBg}")
    suspend fun updateGiro(
        @Path("noBg") noBg: String,
        @Body request: UpdateGiroRequest
    ): Response<ResponseBody>

    @DELETE("api/purchasing/giro/{noBg}")
    suspend fun deleteGiro(@Path("noBg") noBg: String): Response<ResponseBody>

    @GET("api/purchasing/consignments")
    suspend fun getConsignments(
        @Query("supplier") supplier: String? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null
    ): Response<ResponseBody>

    @GET("api/purchasing/consignments/settlements")
    suspend fun getConsignmentSettlements(
        @Query("supplier") supplier: String? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null
    ): Response<ResponseBody>

    @POST("api/purchasing/consignments/receive")
    suspend fun receiveConsignment(
        @Body request: ConsignmentReceiveRequest
    ): Response<ResponseBody>

    @POST("api/purchasing/consignments/return")
    suspend fun returnConsignment(
        @Body request: ConsignmentReturnRequest
    ): Response<ResponseBody>

    @POST("api/purchasing/consignments/settle")
    suspend fun settleConsignment(
        @Body request: ConsignmentSettleRequest
    ): Response<ResponseBody>

    // ─── Inventory, Stock Opname, Mutations, Promo & Voucher ─────────────────
    @GET("api/inventory/gudang-stock")
    suspend fun getGudangStock(
        @Query("gudang") gudang: String? = null,
        @Query("q") q: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 50,
        @Query("sortBy") sortBy: String? = null,
        @Query("sortDir") sortDir: String? = null
    ): Response<ResponseBody>

    @GET("api/inventory/kartu-stok/{kodeBarang}")
    suspend fun getKartuStok(
        @Path("kodeBarang") kodeBarang: String,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 50,
        @Query("sortBy") sortBy: String? = null,
        @Query("sortDir") sortDir: String? = null
    ): Response<ResponseBody>

    @GET("api/inventory/adjustments")
    suspend fun getStockAdjustments(): Response<ResponseBody>

    @GET("api/inventory/adjustments/{notrans}")
    suspend fun getStockAdjustmentDetail(@Path("notrans") noTrans: String): Response<ResponseBody>

    @POST("api/inventory/adjustments")
    suspend fun postStockAdjustment(@Body request: StockAdjustmentRequest): Response<ResponseBody>

    @GET("api/inventory/warehouse-mutations")
    suspend fun getWarehouseMutations(): Response<ResponseBody>

    @GET("api/inventory/warehouse-mutations/{kodeMutasi}")
    suspend fun getWarehouseMutationDetail(@Path("kodeMutasi") kodeMutasi: String): Response<ResponseBody>

    @POST("api/inventory/warehouse-mutations")
    suspend fun postWarehouseMutation(@Body request: WarehouseMutationRequest): Response<ResponseBody>

    @GET("api/inventory/branch-mutations")
    suspend fun getBranchMutations(): Response<ResponseBody>

    @POST("api/inventory/branch-mutations")
    suspend fun postBranchMutation(@Body request: BranchMutationRequest): Response<ResponseBody>

    @PUT("api/inventory/branch-mutations/{kodeMutasi}/receive")
    suspend fun receiveBranchMutation(@Path("kodeMutasi") kodeMutasi: String): Response<ResponseBody>

    @GET("api/inventory/promos")
    suspend fun getPromos(): Response<ResponseBody>

    @POST("api/inventory/promos/qty")
    suspend fun savePromoQty(@Body request: PromoQtyRequest): Response<ResponseBody>

    @PUT("api/inventory/promos/qty/{kode}")
    suspend fun updatePromoQty(
        @Path("kode") kode: String,
        @Body request: PromoQtyRequest
    ): Response<ResponseBody>

    @DELETE("api/inventory/promos/qty/{kode}")
    suspend fun deletePromoQty(@Path("kode") kode: String): Response<ResponseBody>

    @POST("api/inventory/promos/promo")
    suspend fun createPromoGroup(@Body request: PromoGroupRequest): Response<ResponseBody>

    @PUT("api/inventory/promos/promo/{kode}")
    suspend fun updatePromoGroup(
        @Path("kode") kode: String,
        @Body request: PromoGroupRequest
    ): Response<ResponseBody>

    @DELETE("api/inventory/promos/promo/{kode}")
    suspend fun deletePromoGroup(@Path("kode") kode: String): Response<ResponseBody>

    @POST("api/inventory/promos/total")
    suspend fun createPromoTotal(@Body request: PromoGroupRequest): Response<ResponseBody>

    @PUT("api/inventory/promos/total/{kode}")
    suspend fun updatePromoTotal(
        @Path("kode") kode: String,
        @Body request: PromoGroupRequest
    ): Response<ResponseBody>

    @DELETE("api/inventory/promos/total/{kode}")
    suspend fun deletePromoTotal(@Path("kode") kode: String): Response<ResponseBody>

    @POST("api/inventory/promos/bonus")
    suspend fun createPromoBonus(@Body request: PromoBonusRequest): Response<ResponseBody>

    @PUT("api/inventory/promos/bonus/{kode}")
    suspend fun updatePromoBonus(
        @Path("kode") kode: String,
        @Body request: PromoBonusRequest
    ): Response<ResponseBody>

    @DELETE("api/inventory/promos/bonus/{kode}")
    suspend fun deletePromoBonus(@Path("kode") kode: String): Response<ResponseBody>

    @GET("api/inventory/vouchers")
    suspend fun getVouchers(): Response<ResponseBody>

    @POST("api/inventory/vouchers")
    suspend fun saveVoucher(@Body request: VoucherRequest): Response<ResponseBody>

    @PUT("api/inventory/vouchers/{kode}")
    suspend fun updateVoucher(
        @Path("kode") kode: String,
        @Body request: VoucherRequest
    ): Response<ResponseBody>

    @DELETE("api/inventory/vouchers/{kode}")
    suspend fun deleteVoucher(@Path("kode") kode: String): Response<ResponseBody>

    // ─── Finance / Cash ──────────────────────────────────────────────────────
    @GET("api/cash/petty-cash/{kelompok}")
    suspend fun getPettyCash(@Path("kelompok") kelompok: String): Response<ResponseBody>

    @POST("api/cash/petty-cash")
    suspend fun savePettyCash(@Body request: PettyCashRequest): Response<ResponseBody>

    @POST("api/cash/transfers")
    suspend fun transferCash(
        @Query("fromKelompok") fromKelompok: String,
        @Query("toKelompok") toKelompok: String,
        @Query("nominal") nominal: Double,
        @Query("keterangan") keterangan: String
    ): Response<ResponseBody>

    @GET("api/cash/deposits")
    suspend fun getDeposits(): Response<ResponseBody>

    @GET("api/cash/deposits/active")
    suspend fun getActiveDeposit(): Response<ResponseBody>

    @POST("api/cash/deposits/open")
    suspend fun openDeposit(@Body request: OpenDepositRequest): Response<ResponseBody>

    @GET("api/cash/deposits/{notrans}/summary")
    suspend fun getDepositSummary(@Path("notrans") noTrans: String): Response<ResponseBody>

    @GET("api/cash/deposits/{notrans}/receipt-payload")
    suspend fun getDepositReceiptPayload(@Path("notrans") noTrans: String): Response<ResponseBody>

    @POST("api/cash/deposits")
    suspend fun saveDeposit(@Body request: SetoranKasirRequest): Response<ResponseBody>

    // ─── Admin ───────────────────────────────────────────────────────────────
    @GET("api/admin/users")
    suspend fun getAdminUsers(): Response<ResponseBody>

    @POST("api/admin/users")
    suspend fun saveAdminUser(@Body request: UserCreateUpdateRequest): Response<ResponseBody>

    @DELETE("api/admin/users/{usrId}")
    suspend fun deactivateAdminUser(@Path("usrId") usrId: String): Response<ResponseBody>

    @GET("api/admin/users/{usrId}/menus")
    suspend fun getAdminUserMenus(@Path("usrId") usrId: String): Response<ResponseBody>

    @PUT("api/admin/users/{usrId}/menus")
    suspend fun saveAdminUserMenus(
        @Path("usrId") usrId: String,
        @Body items: List<UserMenuPermissionItem>
    ): Response<ResponseBody>

    @PUT("api/admin/settings")
    suspend fun updateAdminStoreSettings(@Body request: Map<String, String>): Response<ResponseBody>

    @GET("api/admin/logs")
    suspend fun getAdminLogs(
        @Query("q") q: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 50,
        @Query("sortBy") sortBy: String? = null,
        @Query("sortDir") sortDir: String? = null
    ): Response<ResponseBody>

    @GET("api/admin/backups")
    suspend fun getAdminBackups(): Response<ResponseBody>

    @POST("api/admin/backup")
    suspend fun runAdminBackup(): Response<ResponseBody>

    @POST("api/admin/close-period")
    suspend fun closeAdminPeriod(@Query("kodePeriode") kodePeriode: String): Response<ResponseBody>

    @POST("api/admin/recalc-kartu-stok")
    suspend fun recalcKartuStok(): Response<ResponseBody>

    // ─── Admin Excel 8-Sheet Export / Template / Import ──────────────────────
    @GET("api/admin/excel/metadata")
    suspend fun getAdminExcelMetadata(): Response<ResponseBody>

    @Streaming
    @GET("api/admin/excel/export")
    suspend fun exportAdminExcel(
        @Query("sheets") sheets: String = "all",
        @Query("format") format: String = "xlsx",
        @Query("includeInactive") includeInactive: Boolean = false
    ): Response<ResponseBody>

    @Streaming
    @GET("api/admin/excel/template")
    suspend fun downloadAdminExcelTemplate(
        @Query("sheets") sheets: String = "all",
        @Query("format") format: String = "xlsx"
    ): Response<ResponseBody>

    @Multipart
    @POST("api/admin/excel/import")
    suspend fun importAdminExcel(
        @Query("dryRun") dryRun: Boolean = true,
        @Query("sheets") sheets: String = "all",
        @Query("updateExisting") updateExisting: Boolean = true,
        @Query("updateStock") updateStock: Boolean = false,
        @Part file: MultipartBody.Part
    ): Response<ResponseBody>

    // ─── Reports & Server PDFs ───────────────────────────────────────────────
    @GET("api/reports/dashboard")
    suspend fun getDashboardReport(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null
    ): Response<ResponseBody>

    @GET("api/reports/reminders")
    suspend fun getDashboardReminders(): Response<ResponseBody>

    @GET("api/reports/sales-by-hour")
    suspend fun getSalesByHour(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null
    ): Response<ResponseBody>

    @GET("api/reports/trends")
    suspend fun getTrendsReport(
        @Query("granularity") granularity: String = "daily",
        @Query("from") from: String? = null,
        @Query("to") to: String? = null
    ): Response<ResponseBody>

    @GET("api/reports/sales-by-group")
    suspend fun getSalesByGroupReport(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("limit") limit: Int = 50
    ): Response<ResponseBody>

    @GET("api/reports/returns/sales")
    suspend fun getSaleReturnsReport(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null
    ): Response<ResponseBody>

    @GET("api/reports/returns/purchases")
    suspend fun getPurchaseReturnsReport(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null
    ): Response<ResponseBody>

    @GET("api/reports/salesman-commission")
    suspend fun getSalesmanCommissionReport(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null
    ): Response<ResponseBody>

    @GET("api/reports/loyalty-redemptions")
    suspend fun getLoyaltyRedemptionsReport(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null
    ): Response<ResponseBody>

    @GET("api/reports/item-history/{kodeBarang}")
    suspend fun getItemHistoryReport(
        @Path("kodeBarang") kodeBarang: String,
        @Query("limit") limit: Int = 100
    ): Response<ResponseBody>

    @GET("api/reports/service-orders")
    suspend fun getServiceOrdersReport(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("status") status: String? = null
    ): Response<ResponseBody>

    @GET("api/reports/{reportKey}")
    suspend fun getAnalyticsReport(
        @Path("reportKey") reportKey: String,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("divisi") divisi: String? = null,
        @Query("kelompok") kelompok: String? = null,
        @Query("q") q: String? = null,
        @Query("includeZeroSales") includeZeroSales: Boolean? = null,
        @Query("days") days: Int? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 200,
        @Query("sortBy") sortBy: String? = null,
        @Query("sortDir") sortDir: String? = null,
        @Query("refresh") refresh: Boolean = false
    ): Response<ResponseBody>

    @GET("api/reports/sales-by-product/{kodeBarang}/transactions")
    suspend fun getProductTransactions(
        @Path("kodeBarang") kodeBarang: String,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("limit") limit: Int = 150
    ): Response<ResponseBody>

    @Streaming
    @GET("api/reports/pdf/sales-detail")
    suspend fun getSalesDetailPdf(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("divisi") divisi: String? = null,
        @Query("kelompok") kelompok: String? = null,
        @Query("q") q: String? = null,
        @Query("download") download: Boolean = false
    ): Response<ResponseBody>

    @Streaming
    @GET("api/reports/pdf/{reportKey}")
    suspend fun getReportPdf(
        @Path("reportKey") reportKey: String,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("divisi") divisi: String? = null,
        @Query("kelompok") kelompok: String? = null,
        @Query("q") q: String? = null,
        @Query("includeZeroSales") includeZeroSales: Boolean? = null,
        @Query("days") days: Int? = null,
        @Query("sortBy") sortBy: String? = null,
        @Query("sortDir") sortDir: String? = null,
        @Query("refresh") refresh: Boolean = false,
        @Query("download") download: Boolean = false
    ): Response<ResponseBody>

    @Streaming
    @GET("api/reports/pdf/consignment-sales")
    suspend fun getConsignmentSalesPdf(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("divisi") divisi: String? = null,
        @Query("q") q: String? = null,
        @Query("download") download: Boolean = false
    ): Response<ResponseBody>
}
