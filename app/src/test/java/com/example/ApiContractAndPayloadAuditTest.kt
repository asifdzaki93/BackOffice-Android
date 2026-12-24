package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.BackOfficeRepository
import com.example.data.BilyetGiroEntity
import com.example.data.CustomerEntity
import com.example.data.EmployeeEntity
import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.SupplierEntity
import com.example.data.ai.GoodsReceiptDraft
import com.example.data.ai.GoodsReceiptLineDraft
import com.example.data.ai.GoodsReceiptSource
import com.example.data.ai.MatchStatus
import com.example.data.ai.PurchaseAutoMasterCoordinator
import com.example.data.ai.ReceiptMode
import com.example.data.ai.StagingSupplierDraft
import com.example.data.api.ApiResult
import com.example.data.api.ConditionalJsonResult
import com.example.data.api.EmployeePointAdjustRequest
import com.example.data.api.FlexibleJson
import com.example.data.api.IdempotencyKeys
import com.example.data.api.KasirApiClient
import com.example.data.api.KasirDtoMappers
import com.example.data.api.LastPurchasePriceRow
import com.example.data.api.LookupTable
import com.example.data.api.MasterEnums
import com.example.data.api.MasterLookupRegistry
import com.example.data.api.MasterLookupStore
import com.example.data.api.BatchPayItem
import com.example.data.api.InstallmentPayRequest
import com.example.data.api.InstallmentPayResponse
import com.example.data.api.PromoQtyRequest
import com.example.data.api.ReceiveOrderItemRequest
import com.example.data.api.ReceiveOrderRequest
import com.example.data.api.SyncVersions
import com.example.data.api.VoucherRequest
import com.example.data.api.safeConditionalJsonCall
import com.example.data.api.safeJsonCall
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ApiContractAndPayloadAuditTest {

    private lateinit var db: AppDatabase
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        MasterLookupStore.update(MasterLookupRegistry.EMPTY)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun resolveWarehouseCodeOrFallback_neverLeaksLongDisplayName() {
        val empty = MasterLookupRegistry.EMPTY
        assertNull(empty.resolveWarehouseCodeOrFallback("Gudang Utama"))
        assertEquals("UTAMA", empty.resolveWarehouseCodeOrFallback("UTAMA"))
        assertEquals("G01", empty.resolveWarehouseCodeOrFallback("G01"))

        val populated = MasterLookupRegistry(
            warehouses = LookupTable.fromPairs(listOf("01" to "Gudang Utama", "02" to "Toko Depan"))
        )
        assertEquals("01", populated.resolveWarehouseCodeOrFallback("Gudang Utama"))
        assertEquals("02", populated.resolveWarehouseCodeOrFallback("Toko Depan"))
        assertEquals("01", populated.resolveWarehouseCodeOrFallback("01"))
        assertEquals("01", populated.resolveWarehouseCodeOrFallback("Gudang Tidak Ada"))
    }

    @Test
    fun toIsoDateTimeOrNull_normalizesAllFormats() {
        assertEquals("2026-12-23T00:00:00", FlexibleJson.toIsoDateTimeOrNull("2026-12-23"))
        assertEquals("2026-12-23T00:00:00", FlexibleJson.toIsoDateTimeOrNull("23/12/2026"))
        assertEquals("2026-12-23T14:30:00", FlexibleJson.toIsoDateTimeOrNull("2026-12-23T14:30:00"))
        assertNull(FlexibleJson.toIsoDateTimeOrNull(""))
        assertNull(FlexibleJson.toIsoDateTimeOrNull("   "))
        assertNull(FlexibleJson.toIsoDateTimeOrNull("0001-01-01T00:00:00"))
    }

    @Test
    fun commitDirectReceipt_matchesScreenshotCaseAndSwaggerSchema() = runBlocking {
        val capturedBodies = mutableMapOf<String, String>()
        var lookupsCalled = false
        val interceptor = Interceptor { chain ->
            val req = chain.request()
            val path = req.url.encodedPath
            val buf = Buffer()
            req.body?.writeTo(buf)
            capturedBodies["${req.method} $path"] = buf.readUtf8()
            val body = when {
                req.method == "GET" && path.endsWith("/master/lookups") -> {
                    lookupsCalled = true
                    """{"data":{"gudang":[{"kode":"G01","nama":"Gudang Utama"}],"satuan":[{"kode":"PCS","nama":"Pcs"}],"divisi":[{"kode":"D1","nama":"Sembako"}]}}"""
                }
                req.method == "GET" && path.endsWith("/master/items") ->
                    """{"items":[{"kodeBarang":"B100","namaBarang":"INDOMIE 100","satuan":"PCS","hrgJual":3500,"hrgBeli":2500}]}"""
                req.method == "POST" && path.endsWith("/purchasing/receipts") ->
                    """{"success":true,"data":{"notrans":"BL20261223001"}}"""
                else -> """{}"""
            }
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }

        val apiClient = KasirApiClient(
            defaultBaseUrl = "https://example.test",
            extraInterceptor = interceptor
        ).apply { updateToken("tok") }
        val coordinator = PurchaseAutoMasterCoordinator(db.backOfficeDao(), apiClient)

        val draft = GoodsReceiptDraft(
            draftId = "ss6",
            source = GoodsReceiptSource.DIRECT_RECEIPT_AI,
            initialMode = ReceiptMode.ACTUAL,
            warehouse = "Gudang Utama",
            invoiceNumber = "",
            invoiceDateIso = "2026-12-23",
            dueDateIso = "2026-12-23",
            paymentMethod = "Cash",
            paidAmountText = "248400", // larger than actual total 157500 like screenshot_6
            notes = "Beli langsung via Foto Struk AI",
            supplier = StagingSupplierDraft(
                matchStatus = MatchStatus.MATCHED,
                matchedSupplierId = "S0018",
                matchedSupplierName = "PT. Sumber Alfaria Trijaya, Tbk",
                createNewMaster = false
            ),
            lines = listOf(
                GoodsReceiptLineDraft(
                    lineId = "l1",
                    rawName = "FLP PACK 100",
                    matchStatus = MatchStatus.MATCHED,
                    matchedItemId = "B001",
                    matchedItemName = "FLP PACK 100",
                    stagingUnit = "pcs",
                    qty = 1,
                    actualUnitPrice = 22500L,
                    sellPrice = 25000L
                ),
                GoodsReceiptLineDraft(
                    lineId = "l2",
                    rawName = "INDOMIE 100",
                    matchStatus = MatchStatus.MATCHED,
                    matchedItemId = null, // resolved via server keyword search!
                    stagingUnit = "pcs",
                    qty = 1,
                    actualUnitPrice = 135000L,
                    sellPrice = 0L
                )
            )
        )

        val res = coordinator.commitDraft(
            draft = draft,
            catalogItems = listOf(
                MasterItemEntity(
                    id = "B001",
                    sku = "B001",
                    name = "FLP PACK 100",
                    unit = "pcs",
                    category = "Umum",
                    supplier = "S0018",
                    price = 25000L,
                    cost = 22500L,
                    stock = 5
                )
            ),
            suppliersList = listOf(
                SupplierEntity(
                    id = "S0018",
                    name = "PT. Sumber Alfaria Trijaya, Tbk",
                    city = "-",
                    contact = "-",
                    terms = "Cash"
                )
            )
        )

        assertTrue("Lookups should refresh when warehouse map is empty", lookupsCalled)
        assertFalse("Commit should succeed: ${res.mutation.message}", res.mutation.rejected)
        assertEquals("BL20261223001", res.committedPoNumber)

        val sentJson = JSONObject(capturedBodies["POST /api/purchasing/receipts"]!!)
        val allowedRootKeys = setOf(
            "kodePemasok", "noFaktur", "caraBayar", "keterangan", "kodeGudang",
            "potongan", "biayaLain", "jmlBayar", "jmlCicilan", "tglJatuhTempo", "isOrderOnly", "items"
        )
        assertTrue(
            "Unexpected keys in CreatePurchaseRequest: ${sentJson.keys().asSequence().toSet() - allowedRootKeys}",
            sentJson.keys().asSequence().all { it in allowedRootKeys }
        )
        assertEquals("S0018", sentJson.getString("kodePemasok"))
        assertEquals("G01", sentJson.getString("kodeGudang"))
        assertFalse("Blank noFaktur should be omitted/null", sentJson.has("noFaktur") && !sentJson.isNull("noFaktur"))
        assertEquals("Cash", sentJson.getString("caraBayar"))
        assertEquals(157500.0, sentJson.getDouble("jmlBayar"), 0.01) // clamped from 248400!
        assertEquals(1, sentJson.getInt("jmlCicilan"))
        assertEquals("2026-12-23T00:00:00", sentJson.getString("tglJatuhTempo"))
        assertFalse(sentJson.getBoolean("isOrderOnly"))

        val itemsArr = sentJson.getJSONArray("items")
        assertEquals(2, itemsArr.length())
        // Item matched via keyword search must inherit catalog price (3500)
        assertEquals(3500.0, itemsArr.getJSONObject(1).getDouble("hargaJual"), 0.01)
    }

    @Test
    fun savePurchaseOrder_sendsMinInstallment1AndIsoDateTime() = runBlocking {
        var capturedBody = ""
        val interceptor = Interceptor { chain ->
            val req = chain.request()
            if (req.method == "POST" && req.url.encodedPath.endsWith("/purchasing/orders")) {
                val buf = Buffer()
                req.body?.writeTo(buf)
                capturedBody = buf.readUtf8()
            }
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body("""{"success":true}""".toResponseBody("application/json".toMediaType()))
                .build()
        }
        val apiClient = KasirApiClient(
            defaultBaseUrl = "https://example.test",
            extraInterceptor = interceptor
        ).apply { updateToken("tok") }
        val repo = BackOfficeRepository(db.backOfficeDao(), apiClient)

        val po = PurchaseOrderEntity(
            poNumber = "PO-001",
            supplier = "S0018",
            warehouse = "Gudang Utama",
            eta = "Menunggu GRN",
            dateIso = "2026-12-23",
            dueDateIso = "2026-12-30",
            paymentMethod = "Tunai",
            notes = "Catatan PO",
            total = 50000L,
            paidAmount = 0L,
            status = "Menunggu",
            itemsSummary = "2x Kopi"
        )
        val res = repo.savePurchaseOrder(
            po = po,
            catalogItems = listOf(
                MasterItemEntity(id = "B1", sku = "B1", name = "Kopi", unit = "PCS", category = "Minuman", supplier = "S0018", price = 30000L, cost = 25000L, stock = 2)
            ),
            suppliersList = listOf(
                SupplierEntity(id = "S0018", name = "PT. Sumber Alfaria Trijaya, Tbk", city = "-", contact = "-", terms = "Cash")
            ),
            jmlCicilan = 0 // legacy default caller
        )
        assertFalse(res.rejected)
        val json = JSONObject(capturedBody)
        assertEquals("Cash", json.getString("caraBayar"))
        assertEquals(1, json.getInt("jmlCicilan"))
        assertEquals("2026-12-30T00:00:00", json.getString("tglJatuhTempo"))
        assertFalse("Should not send display name 'Gudang Utama'", json.optString("kodeGudang") == "Gudang Utama")
    }

    @Test
    fun allOtherRequestDtos_matchSwaggerTypesAndDateTimeFormat() {
        val promoAdapter = moshi.adapter(PromoQtyRequest::class.java)
        val promoJson = JSONObject(
            promoAdapter.toJson(
                PromoQtyRequest(
                    kodeBarang = "B1",
                    jenisDiskon = "POTONGAN_PERSEN",
                    potonganPersen = "10",
                    dariTgl = "2026-12-23T00:00:00",
                    sampaiTgl = "2027-01-31T23:59:59"
                )
            )
        )
        assertTrue("potonganPersen must be JSON string", promoJson.get("potonganPersen") is String)
        assertEquals("10", promoJson.getString("potonganPersen"))
        assertEquals("2026-12-23T00:00:00", promoJson.getString("dariTgl"))

        val empPtAdapter = moshi.adapter(EmployeePointAdjustRequest::class.java)
        val empPtJson = JSONObject(empPtAdapter.toJson(EmployeePointAdjustRequest(jml = 5.0, uraian = "Bonus")))
        assertEquals(5.0, empPtJson.getDouble("jml"), 0.001)

        val voucherAdapter = moshi.adapter(VoucherRequest::class.java)
        val voucherJson = JSONObject(
            voucherAdapter.toJson(
                VoucherRequest(
                    kodeVoucher = "HEMAT10K",
                    nilai = 10000.0,
                    tglMulai = "2026-12-23T00:00:00",
                    tglAkhir = "2027-01-31T00:00:00"
                )
            )
        )
        assertEquals("2026-12-23T00:00:00", voucherJson.getString("tglMulai"))

        val custReq = KasirDtoMappers.toUpsertCustomerRequest(
            CustomerEntity(
                id = "C01",
                name = "Budi",
                phone = "08123",
                tier = "Level 1",
                joinDate = "2026-12-20",
                expiryDate = "2027-12-20",
                birthDate = "1990-05-01"
            )
        )
        assertEquals("2026-12-20T00:00:00", custReq.tglDaftar)
        assertEquals("2027-12-20T00:00:00", custReq.expired)
        assertEquals("1990-05-01T00:00:00", custReq.tglLahir)

        val supReq = KasirDtoMappers.toUpsertSupplierRequest(
            SupplierEntity(id = "S01", name = "Toko A", city = "-", contact = "-", terms = "Cash", establishedDate = "2020-01-15")
        )
        assertEquals("2020-01-15T00:00:00", supReq.tglLahir)

        val empReq = KasirDtoMappers.toUpsertEmployeeRequest(
            EmployeeEntity(id = "E01", name = "Andi", role = "Kasir", shift = "Pagi", birthDate = "1995-03-10")
        )
        assertEquals("1995-03-10T00:00:00", empReq.tglLahir)

        val receiveAdapter = moshi.adapter(ReceiveOrderRequest::class.java)
        val recvJson = JSONObject(
            receiveAdapter.toJson(
                ReceiveOrderRequest(
                    kodeGudang = "G01",
                    caraBayar = "Cash",
                    tglJatuhTempo = "2026-12-23T00:00:00",
                    items = listOf(ReceiveOrderItemRequest("B01", 2.0, 5000.0, 7000.0))
                )
            )
        )
        assertEquals("G01", recvJson.getString("kodeGudang"))
        assertEquals(1, recvJson.getJSONArray("items").length())

        val itemZeroPrice = KasirDtoMappers.toUpsertItemRequest(
            MasterItemEntity(id = "B9", sku = "B9", name = "Tes", unit = "PCS", category = "Umum", supplier = "-", price = 0L, cost = 5000L, stock = 0)
        )
        assertNull("Margin must be null when price is 0", itemZeroPrice.margin)
    }

    @Test
    fun extractErrorMessage_andSafeJsonCall_surfaceServerDiagnostics() = runBlocking {
        assertEquals(
            "Database Error: Firebird truncation",
            FlexibleJson.extractErrorMessage(
                """{"title":"Database Error","detail":"Firebird truncation"}""",
                "fallback"
            )
        )
        assertEquals(
            "KODE_GUDANG invalid",
            FlexibleJson.extractErrorMessage(
                """{"success":false,"error":{"message":"KODE_GUDANG invalid"}}""",
                "fallback"
            )
        )
        assertEquals(
            "kodeGudang: Too long",
            FlexibleJson.extractErrorMessage(
                """{"errors":{"kodeGudang":["Too long"]}}""",
                "fallback"
            )
        )
        assertEquals(
            "fallback (500 Internal Server Error)",
            FlexibleJson.extractErrorMessage(
                """<html><head><title>500 Internal Server Error</title></head><body>Oops</body></html>""",
                "fallback"
            )
        )

        val apiClient = KasirApiClient(
            defaultBaseUrl = "https://example.test",
            extraInterceptor = Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(500)
                    .message("Internal Server Error")
                    .body("".toResponseBody("text/plain".toMediaType()))
                    .build()
            }
        ).apply { updateToken("tok") }

        val err = safeJsonCall {
            apiClient.api.createPurchaseReceipt(
                com.example.data.api.CreatePurchaseRequest(
                    kodePemasok = "S0018",
                    items = emptyList()
                )
            )
        }
        assertTrue(err is ApiResult.HttpError)
        val httpErr = err as ApiResult.HttpError
        assertEquals(500, httpErr.code)
        assertTrue(httpErr.message.contains("POST"))
        assertTrue(httpErr.message.contains("/api/purchasing/receipts"))
    }

    @Test
    fun noHardcodedWarehouseOrCityDefaults_andDynamicDateHelpers() {
        val empty = MasterLookupRegistry.EMPTY
        assertEquals("", empty.defaultWarehouseName())
        assertNull(empty.defaultWarehouseCode())
        assertEquals("", empty.defaultWarehouseLabel())
        assertTrue(empty.warehouseCodeNameOptions().isEmpty())
        assertEquals("", empty.resolveWarehouseName(""))

        val parsed = MasterLookupRegistry.parse(
            """{"data":{"gudang":[{"kode":"G02","nama":"Gudang Cabang"},{"kode":"G01","nama":"Gudang Utama DB"}],"bank":[{"kode":"BCA1","nama":"BCA Operasional"}]}}"""
        )
        assertEquals("G01", parsed.defaultWarehouseCode())
        assertEquals("Gudang Utama DB", parsed.defaultWarehouseName())
        assertEquals("G01 - Gudang Utama DB", parsed.defaultWarehouseLabel())
        assertEquals(listOf("G02 - Gudang Cabang", "G01 - Gudang Utama DB"), parsed.warehouseCodeNameOptions())
        assertEquals(listOf("BCA Operasional"), parsed.banks.allNames())

        val stagingSupplier = StagingSupplierDraft()
        assertEquals("", stagingSupplier.stagingCity)
        assertEquals("", stagingSupplier.stagingContact)

        val receiptDraft = GoodsReceiptDraft(
            draftId = "d1",
            source = GoodsReceiptSource.DIRECT_RECEIPT_AI,
            initialMode = ReceiptMode.ACTUAL
        )
        assertEquals("", receiptDraft.warehouse)

        assertEquals("2027-01-19", com.example.ui.FilterDateUtils.plusDaysIso("2026-12-20", 30))
        assertEquals("2027-01-03", com.example.ui.FilterDateUtils.plusDaysIso("2026-12-20", 14))
        assertEquals("2027-12-20", com.example.ui.FilterDateUtils.plusMonthsIso("2026-12-20", 12))
    }

    @Test
    fun masterEnums_syncVersions_lastPrices_etag304_andIdempotencyKeys() = runBlocking {
        // 1. Standalone GET /api/master/enums parsing
        val enumsJson = """
            {
              "success": true,
              "data": {
                "paymentMethods": ["Tunai", "Kredit", "Kartu", "Transfer", "QRIS"],
                "purchaseTerms": ["Tunai", "Tempo 7 Hari", "Tempo 14 Hari", "Tempo 30 Hari", "Kredit"],
                "memberLevels": ["Level 1", "Level 2", "Level 3", "Level 4", "Level 5"],
                "itemTypes": ["Barang", "BHP", "Barang Gabungan", "Jasa"],
                "positions": ["Kasir", "Admin", "Gudang", "Supervisor"],
                "shifts": ["Shift 1", "Shift 2", "Shift 3"],
                "cashTypes": ["Masuk", "Keluar"],
                "pettyCashGroups": ["Kasir", "Kantor", "Bank", "Operasional", "Cabang"],
                "userLevels": ["Administrator", "Kasir", "Gudang", "Supervisor"]
              }
            }
        """.trimIndent()
        val parsedEnums = MasterEnums.parse(enumsJson)
        assertEquals(listOf("Tunai", "Tempo 7 Hari", "Tempo 14 Hari", "Tempo 30 Hari", "Kredit"), parsedEnums.purchaseTerms)
        assertEquals(listOf("Masuk", "Keluar"), parsedEnums.cashTypes)
        assertEquals(listOf("Kasir", "Kantor", "Bank", "Operasional", "Cabang"), parsedEnums.pettyCashGroups)
        assertEquals(listOf("Level 1", "Level 2", "Level 3", "Level 4", "Level 5"), parsedEnums.memberLevels)

        // 2. Embedded enums inside GET /api/master/lookups + preservation on partial update
        val lookupsWithEnums = """
            {
              "data": {
                "gudang": [{"kode": "G01", "nama": "Gudang Pusat"}],
                "enums": {
                  "purchaseTerms": ["Tunai", "Tempo 14 Hari"],
                  "cashTypes": ["Masuk", "Keluar"],
                  "pettyCashGroups": ["Kasir", "Kantor"]
                }
              }
            }
        """.trimIndent()
        MasterLookupStore.updateFromJson(lookupsWithEnums)
        assertEquals(listOf("Tunai", "Tempo 14 Hari"), MasterLookupStore.current.enums.purchaseTerms)

        val lookupsWithoutEnums = """{"data":{"gudang":[{"kode":"G02","nama":"Gudang Barat"}]}}"""
        MasterLookupStore.updateFromJson(lookupsWithoutEnums)
        assertEquals("G02", MasterLookupStore.current.defaultWarehouseCode())
        assertEquals(
            "Existing enums should be preserved when lookups omits enums",
            listOf("Tunai", "Tempo 14 Hari"),
            MasterLookupStore.current.enums.purchaseTerms
        )

        // 3. GET /api/sync/versions parsing
        val versions = SyncVersions.parse(
            """
            {
              "success": true,
              "data": {
                "serverTimeUtc": "2026-12-23T06:00:00Z",
                "items": "v10",
                "lookups": "v4",
                "enums": "v2",
                "customers": "v7",
                "suppliers": "v3",
                "employees": "v1",
                "sales": "v19",
                "purchasing": "v11",
                "cash": "v5"
              }
            }
            """.trimIndent()
        )
        assertEquals("v10", versions?.items)
        assertEquals("v4", versions?.lookups)
        assertEquals("v2", versions?.enums)
        assertEquals("v11", versions?.purchasing)

        // 4. GET /api/purchasing/last-prices parsing including fallback to masterHrgBeli
        val lastPrices = LastPurchasePriceRow.parseList(
            """
            {
              "success": true,
              "data": [
                {
                  "kodeBarang": "B001",
                  "lastPurchasePrice": 12500,
                  "lastPurchaseDate": "2026-12-20T00:00:00",
                  "lastNotrans": "BL001",
                  "kodePemasok": "S01",
                  "namaPemasok": "Distributor A",
                  "masterHrgBeli": 11000
                },
                {
                  "kodeBarang": "B002",
                  "lastPurchasePrice": 0,
                  "masterHrgBeli": 8500
                }
              ]
            }
            """.trimIndent()
        )
        assertEquals(2, lastPrices.size)
        assertEquals(12500L, lastPrices[0].effectiveUnitPrice)
        assertEquals(8500L, lastPrices[1].effectiveUnitPrice)

        // 5. ETag capture on 200 OK & 304 Not Modified handling + Idempotency-Key forwarding
        var sentIfNoneMatch: String? = null
        var sentIdempotencyKey: String? = null
        var step = 0
        val apiClient = KasirApiClient(
            defaultBaseUrl = "https://example.test",
            extraInterceptor = Interceptor { chain ->
                val req = chain.request()
                val path = req.url.encodedPath
                when {
                    path.endsWith("/master/enums") -> {
                        sentIfNoneMatch = req.header("If-None-Match")
                        step++
                        if (step == 1) {
                            Response.Builder()
                                .request(req)
                                .protocol(Protocol.HTTP_1_1)
                                .code(200)
                                .message("OK")
                                .header("ETag", "\"enums-v2\"")
                                .body(enumsJson.toResponseBody("application/json".toMediaType()))
                                .build()
                        } else {
                            Response.Builder()
                                .request(req)
                                .protocol(Protocol.HTTP_1_1)
                                .code(304)
                                .message("Not Modified")
                                .body("".toResponseBody("text/plain".toMediaType()))
                                .build()
                        }
                    }
                    req.method == "POST" && path.endsWith("/purchasing/orders") -> {
                        sentIdempotencyKey = req.header("Idempotency-Key")
                        Response.Builder()
                            .request(req)
                            .protocol(Protocol.HTTP_1_1)
                            .code(200)
                            .message("OK")
                            .body("""{"success":true}""".toResponseBody("application/json".toMediaType()))
                            .build()
                    }
                    else -> Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body("""{}""".toResponseBody("application/json".toMediaType()))
                        .build()
                }
            }
        ).apply { updateToken("tok") }

        val firstEnums = safeConditionalJsonCall { apiClient.api.getMasterEnums() }
        assertTrue(firstEnums is ConditionalJsonResult.Modified)
        assertEquals("\"enums-v2\"", (firstEnums as ConditionalJsonResult.Modified).etag)

        val secondEnums = safeConditionalJsonCall { apiClient.api.getMasterEnums(ifNoneMatch = firstEnums.etag) }
        assertTrue(secondEnums is ConditionalJsonResult.NotModified)
        assertEquals("\"enums-v2\"", sentIfNoneMatch)

        IdempotencyKeys.clearAll()
        val key1 = IdempotencyKeys.keyFor("po_test")
        val key2 = IdempotencyKeys.keyFor("po_test")
        assertEquals(key1, key2)
        apiClient.api.createPurchaseOrder(
            com.example.data.api.CreatePurchaseRequest(kodePemasok = "S01", items = emptyList()),
            idempotencyKey = key1
        )
        assertEquals(key1, sentIdempotencyKey)
        IdempotencyKeys.clear("po_test")
        val key3 = IdempotencyKeys.keyFor("po_test")
        assertTrue(key3 != key1)
        IdempotencyKeys.clearAll()
    }

    @Test
    fun qrisSettledSales_andCreditSale_andDetailInstallmentsDedup() = runBlocking {
        // Exact DATA.FDB cases reported for TS20261202893, TS20261202892, TS20261202894
        val salesJson = """
            {
              "success": true,
              "data": [
                {
                  "notrans": "TS20261202893",
                  "namaPelanggan": "Tunai",
                  "kasir": "Kasir 1",
                  "caraBayar": "Tunai",
                  "total": 28000,
                  "jmlBayar": 0,
                  "nilaiKartu": 28000,
                  "statusTerbayar": 1,
                  "totalKredit": null
                },
                {
                  "notrans": "TS20261202892",
                  "namaPelanggan": "Tunai",
                  "kasir": "Kasir 1",
                  "caraBayar": "Tunai",
                  "total": 28000,
                  "jmlBayar": 0,
                  "nilaiKartu": 20000,
                  "nilaiVoucher": 5000,
                  "nilaiPoin": 3000,
                  "statusTerbayar": 0,
                  "totalKredit": null
                },
                {
                  "notrans": "TS20261202894",
                  "namaPelanggan": "Pelanggan Umum Qris",
                  "kasir": "Kasir 1",
                  "caraBayar": "Kredit",
                  "total": 28560,
                  "jmlBayar": 0,
                  "sisaKredit": 28560,
                  "statusTerbayar": 0
                }
              ]
            }
        """.trimIndent()
        val staleReceivablesJson = """
            {
              "success": true,
              "data": [
                {
                  "notrans": "TS20261202893",
                  "total": 28000,
                  "jmlBayar": 0,
                  "sisa": 28000
                }
              ]
            }
        """.trimIndent()

        val parsedSales = KasirDtoMappers.parseSales(salesJson, staleReceivablesJson).associateBy { it.id }

        val s893 = parsedSales["TS20261202893"]!!
        assertEquals("Lunas", s893.status)
        assertEquals(28000L, s893.paidAmount)
        assertEquals(0L, s893.remainingBalance)

        val s892 = parsedSales["TS20261202892"]!!
        assertEquals("Lunas", s892.status)
        assertEquals(28000L, s892.paidAmount)
        assertEquals(0L, s892.remainingBalance)

        val s894 = parsedSales["TS20261202894"]!!
        assertEquals("Belum Lunas", s894.status)
        assertEquals(0L, s894.paidAmount)
        assertEquals(28560L, s894.remainingBalance)

        // Sale detail with duplicated cicilan rows from API & non-cash settled header
        val detailJson = """
            {
              "success": true,
              "data": {
                "header": {
                  "notrans": "TS20261202894",
                  "total": 28560,
                  "jmlBayar": 0,
                  "sisaKredit": 18560,
                  "statusTerbayar": 0
                },
                "items": [
                  { "kodeBarang": "B1", "namaBarang": "Item Kredit", "qty": 1, "hargaJual": 28560, "subtotal": 28560 }
                ],
                "cicilan": [
                  { "id": "C1", "tglBayar": "2026-12-23", "jmlBayar": 5000, "caraBayar": "Tunai", "keterangan": "Angsuran 1" },
                  { "id": "C1", "tglBayar": "2026-12-23", "jmlBayar": 5000, "caraBayar": "Tunai", "keterangan": "Angsuran 1" },
                  { "id": "C2", "tglBayar": "2026-12-23", "jmlBayar": 5000, "caraBayar": "Tunai", "keterangan": "Angsuran 2" }
                ]
              }
            }
        """.trimIndent()
        val detailParsed = KasirDtoMappers.parseSaleDetailResult(s894, detailJson)
        assertTrue(detailParsed.hasInstallmentsField)
        assertEquals(2, detailParsed.installments.size) // C1 deduplicated, C2 preserved!
        assertEquals(10000L, detailParsed.sale.paidAmount)
        assertEquals(18560L, detailParsed.sale.remainingBalance)
        assertEquals("Belum Lunas", detailParsed.sale.status)
        assertEquals(1, detailParsed.sale.lineItems.size)

        // Atomic DAO replacement guarantees re-sync never doubles installments
        val dao = db.backOfficeDao()
        dao.replaceInstallmentsForRef("RECEIVABLE", "TS20261202894", detailParsed.installments)
        dao.replaceInstallmentsForRef("RECEIVABLE", "TS20261202894", detailParsed.installments)
        val stored = dao.observeInstallments().firstOrNull() ?: emptyList()
        assertEquals(2, stored.count { it.refNumber == "TS20261202894" })

        // 2x installment schedule sharing the SAME notrans, date, amount, method & blank notes
        val scheduleJson = """
            {
              "success": true,
              "data": {
                "header": {
                  "notrans": "TS20261202894",
                  "total": 28000,
                  "jmlBayar": 0,
                  "sisaKredit": 28560,
                  "statusTerbayar": 0
                },
                "items": [
                  { "kodeBarang": "B1", "namaBarang": "ROKOK GG SIGNATURE 12", "qty": 1, "hargaJual": 28000, "subtotal": 28000 }
                ],
                "cicilan": [
                  { "noTrans": "TS20261202894", "tglBayar": "2026-12-23", "jmlBayar": 14280, "caraBayar": "Tunai" },
                  { "noTrans": "TS20261202894", "tglBayar": "2026-12-23", "jmlBayar": 14280, "caraBayar": "Tunai" }
                ]
              }
            }
        """.trimIndent()
        val schedParsed = KasirDtoMappers.parseSaleDetailResult(s894, scheduleJson)
        assertEquals("Both 2x installments must be preserved!", 2, schedParsed.installments.size)
        assertTrue(schedParsed.installments[0].notes.contains("Cicilan #1"))
        assertTrue(schedParsed.installments[1].notes.contains("Cicilan #2"))
        assertTrue(schedParsed.installments[0].id != schedParsed.installments[1].id)
        dao.replaceInstallmentsForRef("RECEIVABLE", "TS20261202894", schedParsed.installments)
        val storedSched = dao.observeInstallments().firstOrNull() ?: emptyList()
        assertEquals(2, storedSched.count { it.refNumber == "TS20261202894" })
    }

    @Test
    fun creditSummary_scheduleRows_receivableMeta_and_partialPaymentContract() = runBlocking {
        val baseSale = com.example.data.SaleEntity(
            id = "TS20261202894",
            customer = "Budi Santoso",
            cashier = "Admin",
            method = "Kredit",
            status = "Belum Lunas",
            dateIso = "2026-12-23",
            dueDateIso = "2027-01-23",
            notes = "",
            total = 28000L,
            paidAmount = 0L,
            discount = 0L,
            tax = 0L,
            itemsSummary = ""
        )

        val enrichedDetailJson = """
            {
              "success": true,
              "data": {
                "header": {
                  "notrans": "TS20261202894",
                  "total": 28000,
                  "sisaKredit": 19080,
                  "statusTerbayar": 0,
                  "nilaiTunai": 5000,
                  "nilaiKartu": 0,
                  "nilaiVoucher": 0,
                  "nilaiPoin": 0
                },
                "creditSummary": {
                  "piutangLalu": 10000,
                  "kreditPokok": 28000,
                  "jenisJatuhTempo": "Bulanan",
                  "tglJatuhTempo": "2027-02-23",
                  "biayaAdminPersen": 2.0,
                  "biayaAdminNilai": 560,
                  "totalKredit": 28560,
                  "jmlCicilan": 2,
                  "cicilanTerbayar": 0,
                  "sudahDibayar": 9480,
                  "sisaPiutang": 19080,
                  "nilaiTunai": 5000,
                  "nilaiKartu": 10000,
                  "jenisKartu": "QRIS",
                  "adminKartuPersen": 0.7,
                  "adminKartuNilai": 70,
                  "nilaiVoucher": 2000,
                  "kodeVoucher": "VCR-01",
                  "nilaiPoin": 500,
                  "poinTukar": 50
                },
                "installments": [
                  {
                    "id": "TS20261202894#1",
                    "setoranKe": 1,
                    "tglJatuhTempo": "2027-01-23",
                    "tglBayar": "2026-12-23",
                    "jmlTagihan": 14280,
                    "jmlBayar": 9480,
                    "sisa": 4800,
                    "potongan": 0,
                    "denda": 200,
                    "caraBayar": "Transfer",
                    "status": "Sebagian",
                    "isOverdue": false,
                    "keterangan": "DP termin 1"
                  },
                  {
                    "id": "TS20261202894#2",
                    "setoranKe": 2,
                    "tglJatuhTempo": "2027-02-23",
                    "tglBayar": null,
                    "jmlTagihan": 14280,
                    "jmlBayar": 0,
                    "sisa": 14280,
                    "potongan": 0,
                    "denda": 0,
                    "caraBayar": "",
                    "status": "Jatuh Tempo",
                    "isOverdue": true,
                    "keterangan": ""
                  }
                ]
              }
            }
        """.trimIndent()

        val parsed = KasirDtoMappers.parseSaleDetailResult(baseSale, enrichedDetailJson)
        val cs = parsed.creditSummary!!
        assertEquals(10000L, cs.piutangLalu)
        assertEquals(28000L, cs.kreditPokok)
        assertEquals("Bulanan", cs.jenisJatuhTempo)
        assertEquals("2027-02-23", cs.tglJatuhTempo)
        assertEquals(2.0, cs.biayaAdminPersen, 0.001)
        assertEquals(560L, cs.biayaAdminNilai)
        assertEquals(28560L, cs.totalKredit)
        assertEquals(2, cs.jmlCicilan)
        assertEquals(9480L, cs.sudahDibayar)
        assertEquals(19080L, cs.sisaPiutang)
        assertEquals("QRIS", cs.jenisKartu)
        assertEquals(70L, cs.adminKartuNilai)
        assertEquals("VCR-01", cs.kodeVoucher)
        assertEquals(50, cs.poinTukar)

        assertEquals(2, parsed.scheduleRows.size)
        val r1 = parsed.scheduleRows[0]
        assertEquals("TS20261202894#1", r1.id)
        assertEquals(1, r1.setoranKe)
        assertEquals(14280L, r1.jmlTagihan)
        assertEquals(9480L, r1.jmlBayar)
        assertEquals(4800L, r1.sisa)
        assertEquals(200L, r1.denda)
        assertEquals("Sebagian", r1.status)
        assertTrue(r1.isPartial)
        assertFalse(r1.isPaid)

        val r2 = parsed.scheduleRows[1]
        assertEquals("TS20261202894#2", r2.id)
        assertEquals("Jatuh Tempo", r2.status)
        assertTrue(r2.isOverdue)
        assertFalse(r2.isPaid)

        // parseReceivableCreditMetaMap
        val receivablesJson = """
            {
              "success": true,
              "data": [
                {
                  "notrans": "TS20261202894",
                  "jmlCicilan": 2,
                  "cicilanTerbayar": 1,
                  "totalKredit": 28560,
                  "biayaAdminPersen": 2.0,
                  "biayaAdminNilai": 560,
                  "jenisJatuhTempo": "Bulanan",
                  "nextDueDate": "2027-02-23",
                  "nextInstallmentAmount": 14280,
                  "nextSetoranKe": 2,
                  "isOverdue": true
                }
              ]
            }
        """.trimIndent()
        val metaMap = KasirDtoMappers.parseReceivableCreditMetaMap(receivablesJson)
        val meta = metaMap["TS20261202894"]!!
        assertEquals(2, meta.jmlCicilan)
        assertEquals(1, meta.cicilanTerbayar)
        assertEquals("2027-02-23", meta.nextDueDate)
        assertEquals(14280L, meta.nextInstallmentAmount)
        assertEquals(2, meta.nextSetoranKe)
        assertTrue(meta.isOverdue)

        // DTO serialization check for InstallmentPayRequest & BatchPayItem
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val payJson = moshi.adapter(InstallmentPayRequest::class.java).toJson(
            InstallmentPayRequest(
                setoranKe = 2,
                jmlBayar = 9480.0,
                potongan = 0.0,
                denda = 100.0,
                caraBayar = "Transfer",
                tglBayar = "2026-12-23",
                kodeBank = "BCA",
                noRef = "TRF-01",
                keterangan = "Cicilan 2"
            )
        )
        val payObj = JSONObject(payJson)
        assertEquals(2, payObj.getInt("setoranKe"))
        assertEquals("Transfer", payObj.getString("caraBayar"))
        assertEquals("2026-12-23", payObj.getString("tglBayar"))
        assertEquals("BCA", payObj.getString("kodeBank"))
        assertEquals("TRF-01", payObj.getString("noRef"))

        val batchJson = moshi.adapter(BatchPayItem::class.java).toJson(
            BatchPayItem(
                notrans = "TS20261202894",
                setoranKe = 2,
                jmlBayar = 14280.0,
                denda = 250.0,
                caraBayar = "QRIS",
                tglBayar = "2026-12-23",
                kodeBank = "MANDIRI",
                noRef = "QR-02",
                keterangan = "Batch"
            )
        )
        val batchObj = JSONObject(batchJson)
        assertEquals(250.0, batchObj.getDouble("denda"), 0.001)
        assertEquals("QRIS", batchObj.getString("caraBayar"))
        assertEquals("MANDIRI", batchObj.getString("kodeBank"))

        // Partial payment response parsing
        val partialRespJson = """
            {
              "success": true,
              "data": {
                "notrans": "TS20261202894",
                "setoranKe": 2,
                "terminLunas": false,
                "lunas": false,
                "jmlTerbayar": 9480,
                "sisaTermin": 4800,
                "sisaPiutang": 19080,
                "tglBayar": "2026-12-23",
                "caraBayar": "Transfer"
              }
            }
        """.trimIndent()
        val parsedResp = InstallmentPayResponse.parse(partialRespJson)!!
        assertFalse(parsedResp.terminLunas)
        assertFalse(parsedResp.lunas)
        assertEquals(4800L, parsedResp.sisaTermin)
        assertEquals(19080L, parsedResp.sisaPiutang)

        // recordReceivableInstallmentWithResponse keeps sale Belum Lunas & sends setoranKe = 2
        var capturedBody = ""
        val interceptor = Interceptor { chain ->
            val req = chain.request()
            val buf = Buffer()
            req.body?.writeTo(buf)
            capturedBody = buf.readUtf8()
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(partialRespJson.toResponseBody("application/json".toMediaType()))
                .build()
        }
        val apiClient = KasirApiClient(
            defaultBaseUrl = "https://example.test",
            extraInterceptor = interceptor
        )
        apiClient.updateToken("jwt-test")
        val repo = BackOfficeRepository(db.backOfficeDao(), apiClient)
        val outcome = repo.recordReceivableInstallmentWithResponse(
            sale = baseSale,
            amount = 9480L,
            method = "Transfer",
            notes = "Sebagian termin 2",
            paymentId = "PIU-TEST-2",
            dateIso = "2026-12-23",
            setoranKe = 2,
            kodeBank = "BCA",
            noRef = "TRF-99"
        )
        assertTrue(outcome.mutation.syncedRemote)
        assertEquals(2, JSONObject(capturedBody).getInt("setoranKe"))
        assertEquals("BCA", JSONObject(capturedBody).getString("kodeBank"))
        assertEquals("TRF-99", JSONObject(capturedBody).getString("noRef"))
        assertEquals("Transfer", JSONObject(capturedBody).getString("caraBayar"))
        assertEquals(4800L, outcome.response?.sisaTermin)
        val savedSale = db.backOfficeDao().observeSales().firstOrNull()?.firstOrNull { it.id == "TS20261202894" }!!
        assertEquals("Belum Lunas", savedSale.status)
        assertEquals(19080L, savedSale.remainingBalance)
    }

    @Test
    fun overpaymentPrevention_and_batchPayAllTermins_contract() = runBlocking {
        val rules = com.example.data.api.ReceivablePaymentRules
        // Single termin guard rejects > sisa termin & rejects == sisa termin in partial mode
        assertTrue(rules.validateSingleTermin(amount = 28000L, potongan = 0L, maxAllowed = 9333L, label = "Termin #1")!!.contains("melebihi"))
        assertTrue(rules.validateSingleTermin(amount = 9000L, potongan = 500L, maxAllowed = 9333L, label = "Termin #1")!!.contains("melebihi"))
        assertNull(rules.validateSingleTermin(amount = 9333L, potongan = 0L, maxAllowed = 9333L, label = "Termin #1"))
        assertTrue(rules.validateSingleTermin(amount = 9333L, potongan = 0L, maxAllowed = 9333L, label = "Termin #1", requirePartialOnly = true)!!.contains("Bayar Penuh"))
        assertNull(rules.validateSingleTermin(amount = 4666L, potongan = 0L, maxAllowed = 9333L, label = "Termin #1", requirePartialOnly = true))

        // Clean redundant method note like "[Transfer]"
        assertEquals("", rules.cleanRedundantMethodNote("[Transfer]", "Transfer"))
        assertEquals("Bukti kwitansi 12", rules.cleanRedundantMethodNote("[Transfer] Bukti kwitansi 12", "Transfer"))

        // Build exact batch-pay items per unpaid termin (never dump total into 1 termin)
        val rows = listOf(
            com.example.data.api.InstallmentScheduleRow(
                id = "TS20261202895#1", notrans = "TS20261202895", setoranKe = 1,
                tglJatuhTempo = "2027-01-23", jmlTagihan = 9333L, jmlBayar = 0L, sisa = 9333L, status = "Belum Bayar"
            ),
            com.example.data.api.InstallmentScheduleRow(
                id = "TS20261202895#2", notrans = "TS20261202895", setoranKe = 2,
                tglJatuhTempo = "2027-02-23", jmlTagihan = 9333L, jmlBayar = 0L, sisa = 9333L, status = "Belum Bayar"
            ),
            com.example.data.api.InstallmentScheduleRow(
                id = "TS20261202895#3", notrans = "TS20261202895", setoranKe = 3,
                tglJatuhTempo = "2027-03-23", jmlTagihan = 9334L, jmlBayar = 0L, sisa = 9334L, status = "Belum Bayar"
            )
        )
        val batchItems = rules.buildBatchPayItems(
            notrans = "TS20261202895",
            unpaidRows = rows,
            method = "Transfer",
            dateIso = "2026-12-23",
            kodeBank = "BCA",
            noRef = "REF-1",
            notes = "Lunas semua",
            potongan = 334L,
            denda = 500L
        )
        assertEquals(3, batchItems.size)
        assertEquals(1, batchItems[0].setoranKe)
        assertEquals(9333.0, batchItems[0].jmlBayar, 0.01)
        assertEquals(0.0, batchItems[0].potongan, 0.01)
        assertEquals(3, batchItems[2].setoranKe)
        assertEquals(9000.0, batchItems[2].jmlBayar, 0.01)
        assertEquals(334.0, batchItems[2].potongan, 0.01)
        assertEquals(500.0, batchItems[2].denda, 0.01)

        // Repository rejects overpayment BEFORE calling server & sends batch-pay properly
        val sale = com.example.data.SaleEntity(
            id = "TS20261202895", customer = "Umum", cashier = "Kasir", method = "Kredit",
            status = "Belum Lunas", dateIso = "2026-12-23", dueDateIso = "2027-03-23",
            notes = "", total = 28000L, paidAmount = 0L, discount = 0L, tax = 0L, itemsSummary = ""
        )
        var calls = 0
        var lastPath = ""
        var lastBody = ""
        val interceptor = Interceptor { chain ->
            calls++
            val req = chain.request()
            lastPath = req.url.encodedPath
            val buf = Buffer()
            req.body?.writeTo(buf)
            lastBody = buf.readUtf8()
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body("""{"success":true,"data":{}}""".toResponseBody("application/json".toMediaType()))
                .build()
        }
        val apiClient = KasirApiClient(defaultBaseUrl = "https://example.test", extraInterceptor = interceptor)
        apiClient.updateToken("jwt-test")
        val repo = BackOfficeRepository(db.backOfficeDao(), apiClient)

        val rejected = repo.recordReceivableInstallmentWithResponse(
            sale = sale, amount = 28000L, method = "Transfer", notes = "", paymentId = "OVR-1",
            dateIso = "2026-12-23", setoranKe = 1, maxAllowedAmount = 9333L
        )
        assertTrue(rejected.mutation.rejected)
        assertEquals(0, calls) // must NOT hit network!

        val batchRes = repo.batchPayReceivableTermins(
            sale = sale, unpaidRows = rows, method = "Transfer", notes = "Pelunasan",
            batchId = "BP-1", dateIso = "2026-12-23", kodeBank = "BCA", noRef = "REF-2"
        )
        assertTrue(batchRes.syncedRemote)
        assertEquals(1, calls)
        assertTrue(lastPath.endsWith("/api/pos/receivables/batch-pay"))
        val sentItems = JSONObject(lastBody).getJSONArray("items")
        assertEquals(3, sentItems.length())
        assertEquals(9333.0, sentItems.getJSONObject(0).getDouble("jmlBayar"), 0.01)
        assertEquals(9333.0, sentItems.getJSONObject(1).getDouble("jmlBayar"), 0.01)
        assertEquals(9334.0, sentItems.getJSONObject(2).getDouble("jmlBayar"), 0.01)
    }
}
