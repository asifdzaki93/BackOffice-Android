package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.MasterItemEntity
import com.example.data.SupplierEntity
import com.example.data.ai.GoodsReceiptDraft
import com.example.data.ai.GoodsReceiptLineDraft
import com.example.data.ai.GoodsReceiptSource
import com.example.data.ai.MatchStatus
import com.example.data.ai.PurchaseAutoMasterCoordinator
import com.example.data.ai.ReceiptMasterMatcher
import com.example.data.ai.ReceiptMode
import com.example.data.ai.StagingSupplierDraft
import com.example.data.api.KasirApiClient
import com.example.data.api.LookupTable
import com.example.data.api.MasterLookupRegistry
import com.example.data.api.MasterLookupStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AutoMasterPurchasePipelineTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        MasterLookupStore.update(
            MasterLookupRegistry(
                divisions = LookupTable.fromPairs(listOf("01" to "Sembako", "02" to "Minuman")),
                units = LookupTable.fromPairs(listOf("PCS" to "Pcs", "DUS" to "Dus"))
            )
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun keywordsAndNormalizationHelpers_workAccurately() {
        val supKeywords = ReceiptMasterMatcher.buildSupplierSearchKeywords("CV. MAJU JAYA ABADI")
        assertTrue(supKeywords.isNotEmpty())
        assertTrue(supKeywords.any { it.contains("maju jaya") })

        val itemKeywords = ReceiptMasterMatcher.buildItemSearchKeywords("INDOMIE GORENG SPC 85GR")
        assertTrue(itemKeywords.isNotEmpty())
        assertTrue(itemKeywords.any { it.contains("indomie") })

        assertEquals("Cash", PurchaseAutoMasterCoordinator.normalizePaymentMethod("Tunai"))
        assertEquals("Kredit", PurchaseAutoMasterCoordinator.normalizePaymentMethod("Tempo 14 Hari"))
        assertEquals(
            "PCS",
            PurchaseAutoMasterCoordinator.resolveValidUnitCode("bks", MasterLookupStore.current)
        )
        assertEquals(
            "01",
            PurchaseAutoMasterCoordinator.resolveValidDivisionCode("Umum", MasterLookupStore.current)
        )
        assertEquals(
            "S9901",
            PurchaseAutoMasterCoordinator.extractIdFromJson(
                """{"data":{"kodePemasok":"S9901"}}""",
                "kodePemasok"
            )
        )
    }

    @Test
    fun commitDraft_createsSupplierThenItemWithSupplierCodeThenPurchase() = runBlocking {
        val calls = mutableListOf<String>()
        var createdItemBody = ""
        val mockInterceptor = Interceptor { chain ->
                val req = chain.request()
                val path = req.url.encodedPath
                calls += "${req.method} $path"
                val jsonBody = when {
                    req.method == "GET" && path.endsWith("/suppliers") -> """{"suppliers":[]}"""
                    req.method == "GET" && path.endsWith("/suppliers/next-code") -> """{"data":{"nextCode":"S7701"}}"""
                    req.method == "POST" && path.endsWith("/suppliers") -> """{"data":{"kodePemasok":"S7701"}}"""
                    req.method == "GET" && path.endsWith("/items") -> """{"items":[]}"""
                    req.method == "GET" && path.endsWith("/items/next-plu") -> """{"data":{"nextPlu":"B8801"}}"""
                    req.method == "POST" && path.endsWith("/items") -> {
                        val buf = Buffer()
                        req.body?.writeTo(buf)
                        createdItemBody = buf.readUtf8()
                        """{"data":{"kodeBarang":"B8801"}}"""
                    }
                    req.method == "POST" && path.endsWith("/purchasing/receipts") -> """{"data":{"notrans":"BL-SRV-901"}}"""
                    else -> """{}"""
                }
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(jsonBody.toResponseBody("application/json".toMediaType()))
                    .build()
        }

        val apiClient = KasirApiClient(
            defaultBaseUrl = "https://example.test",
            extraInterceptor = mockInterceptor
        ).apply { updateToken("test-token") }
        val coordinator = PurchaseAutoMasterCoordinator(db.backOfficeDao(), apiClient)

        val draft = GoodsReceiptDraft(
            draftId = "d1",
            source = GoodsReceiptSource.DIRECT_RECEIPT_AI,
            initialMode = ReceiptMode.ACTUAL,
            warehouse = "Gudang Utama",
            invoiceDateIso = "2026-12-23",
            paymentMethod = "Tunai",
            supplier = StagingSupplierDraft(
                matchStatus = MatchStatus.NEW,
                matchedSupplierId = null,
                stagingCode = "S0001",
                stagingName = "Sumber Rejeki Baru",
                createNewMaster = true
            ),
            lines = listOf(
                GoodsReceiptLineDraft(
                    lineId = "l1",
                    rawName = "Kopi Susu Arena 200ml",
                    matchStatus = MatchStatus.NEW,
                    matchedItemId = null,
                    createNewMaster = true,
                    stagingName = "Kopi Susu Arena 200ml",
                    stagingUnit = "pcs",
                    stagingSellPrice = 8000L,
                    qty = 10,
                    actualUnitPrice = 6000L,
                    sellPrice = 8000L
                )
            )
        )

        val result = coordinator.commitDraft(
            draft = draft,
            catalogItems = emptyList(),
            suppliersList = emptyList()
        )

        assertFalse(result.mutation.rejected)
        assertTrue(result.mutation.syncedRemote)
        assertEquals("BL-SRV-901", result.committedPoNumber)
        assertEquals(1, result.createdSupplierCount)
        assertEquals(1, result.createdItemCount)

        // Pastikan item dikirim memakai kode pemasok resmi dari server ("S7701"), bukan nama mentah
        assertTrue(createdItemBody.contains(""""pemasok":"S7701""""))
        assertTrue(calls.contains("GET /api/master/suppliers/next-code"))
        assertTrue(calls.contains("POST /api/master/suppliers"))
        assertTrue(calls.contains("GET /api/master/items/next-plu"))
        assertTrue(calls.contains("POST /api/master/items"))
        assertTrue(calls.contains("POST /api/purchasing/receipts"))

        val storedPos = db.backOfficeDao().observePurchaseOrders().first()
        assertEquals(1, storedPos.size)
        assertEquals("BL-SRV-901", storedPos.first().poNumber)

        val storedItems = db.backOfficeDao().observeItems().first()
        assertEquals(1, storedItems.size)
        assertEquals("B8801", storedItems.first().id)
        assertEquals(10, storedItems.first().stock)
    }

    @Test
    fun commitDraft_reusesExistingRemoteMasterAndPromotesDraftOnPurchaseError() = runBlocking {
        var supplierPostCount = 0
        var itemPostCount = 0
        val mockInterceptor = Interceptor { chain ->
                val req = chain.request()
                val path = req.url.encodedPath
                val (code, body) = when {
                    req.method == "GET" && path.endsWith("/suppliers") ->
                        200 to """{"suppliers":[{"kodePemasok":"S055","namaPemasok":"CV Maju Jaya"}]}"""
                    req.method == "POST" && path.endsWith("/suppliers") -> {
                        supplierPostCount++
                        200 to """{"data":{"kodePemasok":"S099"}}"""
                    }
                    req.method == "GET" && path.endsWith("/items") ->
                        200 to """{"items":[{"kodeBarang":"B077","namaBarang":"Indomie Goreng Spesial","hrgBeli":3000,"hrgJual":3500,"stok":5}]}"""
                    req.method == "POST" && path.endsWith("/items") -> {
                        itemPostCount++
                        200 to """{"data":{"kodeBarang":"B099"}}"""
                    }
                    req.method == "POST" && path.endsWith("/purchasing/receipts") ->
                        400 to """{"message":"Periode akuntansi sudah ditutup"}"""
                    else -> 200 to """{}"""
                }
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message(if (code == 200) "OK" else "Bad Request")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
        }

        val apiClient = KasirApiClient(
            defaultBaseUrl = "https://example.test",
            extraInterceptor = mockInterceptor
        ).apply { updateToken("test-token") }
        val coordinator = PurchaseAutoMasterCoordinator(db.backOfficeDao(), apiClient)

        val draft = GoodsReceiptDraft(
            draftId = "d2",
            source = GoodsReceiptSource.DIRECT_RECEIPT_AI,
            initialMode = ReceiptMode.ACTUAL,
            supplier = StagingSupplierDraft(
                matchStatus = MatchStatus.NEW,
                matchedSupplierId = null,
                stagingName = "Maju Jaya",
                createNewMaster = true
            ),
            lines = listOf(
                GoodsReceiptLineDraft(
                    lineId = "l2",
                    rawName = "Indomie Goreng Spesial",
                    matchStatus = MatchStatus.NEW,
                    matchedItemId = null,
                    createNewMaster = true,
                    stagingName = "Indomie Goreng Spesial",
                    qty = 5,
                    actualUnitPrice = 3000L
                )
            )
        )

        val result = coordinator.commitDraft(
            draft = draft,
            catalogItems = emptyList(),
            suppliersList = emptyList()
        )

        // Tidak boleh membuat duplikat karena sudah ditemukan lewat pencarian kata kunci server!
        assertEquals(0, supplierPostCount)
        assertEquals(0, itemPostCount)
        assertTrue(result.mutation.rejected)
        assertTrue(result.mutation.message.orEmpty().contains("Periode akuntansi"))
        // Draft dipromosikan menjadi MATCHED agar retry tidak menduplikasi
        assertEquals(MatchStatus.MATCHED, result.updatedDraft.supplier.matchStatus)
        assertEquals("S055", result.updatedDraft.supplier.matchedSupplierId)
        assertEquals(MatchStatus.MATCHED, result.updatedDraft.lines.first().matchStatus)
        assertEquals("B077", result.updatedDraft.lines.first().matchedItemId)
    }

    @Test
    fun commitDraft_resolvesDivisionGroupAndNextPlu_beforePostingNewItems() = runBlocking {
        // Simulasikan kondisi saat hanya gudang termuat namun divisi/kelompok belum ada di MasterLookupStore
        MasterLookupStore.update(
            MasterLookupRegistry(
                warehouses = LookupTable.fromPairs(listOf("01" to "Gudang Utama"))
            )
        )
        var lookupsRefreshed = false
        val nextPluQueries = mutableListOf<String>()
        val postedItemBodies = mutableListOf<String>()
        var seq = 3588

        val mockInterceptor = Interceptor { chain ->
            val req = chain.request()
            val path = req.url.encodedPath
            val (code, body) = when {
                req.method == "GET" && path.endsWith("/master/lookups") -> {
                    lookupsRefreshed = true
                    200 to """{"data":{"gudang":[{"kode":"01","nama":"Gudang Utama"}],"divisi":[{"kode":"01","nama":"Sembako"}],"kelompok":[{"kode":"001","nama":"Umum","kodeDivisi":"01"}],"satuan":[{"kode":"PCS","nama":"Pcs"}],"rak":[{"kode":"R01","nama":"Rak Utama"}]}}"""
                }
                req.method == "GET" && path.endsWith("/suppliers") -> 200 to """{"suppliers":[]}"""
                req.method == "GET" && path.endsWith("/suppliers/next-code") -> 200 to """{"data":{"nextCode":"S0102"}}"""
                req.method == "POST" && path.endsWith("/suppliers") -> 200 to """{"data":{"kodePemasok":"S0102"}}"""
                req.method == "GET" && path.endsWith("/items") -> 200 to """{"items":[]}"""
                req.method == "GET" && path.endsWith("/items/next-plu") -> {
                    val div = req.url.queryParameter("divisi")
                    val kel = req.url.queryParameter("kelompok")
                    nextPluQueries += "div=$div&kel=$kel"
                    if (div.isNullOrBlank() || kel.isNullOrBlank()) {
                        500 to ""
                    } else {
                        val plu = "$div$kel${(seq++).toString().padStart(5, '0')}"
                        200 to """{"data":{"nextPlu":"$plu"}}"""
                    }
                }
                req.method == "POST" && path.endsWith("/items") -> {
                    val buf = Buffer()
                    req.body?.writeTo(buf)
                    val jsonStr = buf.readUtf8()
                    postedItemBodies += jsonStr
                    if (!jsonStr.contains(""""divisi":"01"""") || !jsonStr.contains(""""kelompok":"001"""")) {
                        500 to ""
                    } else {
                        val kode = org.json.JSONObject(jsonStr).getString("kodeBarang")
                        200 to """{"data":{"kodeBarang":"$kode"}}"""
                    }
                }
                req.method == "POST" && path.endsWith("/purchasing/receipts") ->
                    200 to """{"data":{"notrans":"BL-20251205-001"}}"""
                else -> 200 to """{}"""
            }
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code == 200) "OK" else "Internal Server Error")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }

        val apiClient = KasirApiClient(
            defaultBaseUrl = "https://example.test",
            extraInterceptor = mockInterceptor
        ).apply { updateToken("test-token") }
        val coordinator = PurchaseAutoMasterCoordinator(db.backOfficeDao(), apiClient)

        val draft = GoodsReceiptDraft(
            draftId = "d-alfamidi",
            source = GoodsReceiptSource.DIRECT_RECEIPT_AI,
            initialMode = ReceiptMode.ACTUAL,
            warehouse = "",
            invoiceDateIso = "2025-12-05",
            paymentMethod = "Cash",
            discount = 3300L,
            paidAmountText = "92000",
            supplier = StagingSupplierDraft(
                matchStatus = MatchStatus.NEW,
                matchedSupplierId = null,
                stagingName = "ALFAMIDI PATIMURA",
                createNewMaster = true
            ),
            lines = listOf(
                GoodsReceiptLineDraft(
                    lineId = "l1",
                    rawName = "AD VNL390G",
                    matchStatus = MatchStatus.NEW,
                    createNewMaster = true,
                    stagingName = "AD VNL390G",
                    stagingUnit = "pcs",
                    qty = 1,
                    actualUnitPrice = 47_650L
                ),
                GoodsReceiptLineDraft(
                    lineId = "l2",
                    rawName = "AD CKL390G",
                    matchStatus = MatchStatus.NEW,
                    createNewMaster = true,
                    stagingName = "AD CKL390G",
                    stagingUnit = "pcs",
                    qty = 1,
                    actualUnitPrice = 47_650L
                )
            )
        )

        val result = coordinator.commitDraft(
            draft = draft,
            catalogItems = emptyList(),
            suppliersList = emptyList()
        )

        assertTrue("Lookups harus di-refresh saat divisi/kelompok belum ada", lookupsRefreshed)
        assertFalse("Simpan harus sukses tanpa HTTP 500: ${result.mutation.message}", result.mutation.rejected)
        assertEquals(1, result.createdSupplierCount)
        assertEquals(2, result.createdItemCount)
        assertEquals(listOf("div=01&kel=001", "div=01&kel=001"), nextPluQueries)
        assertEquals(2, postedItemBodies.size)
        assertTrue(postedItemBodies[0].contains(""""kodeBarang":"0100103588""""))
        assertTrue(postedItemBodies[1].contains(""""kodeBarang":"0100103589""""))
        assertTrue(postedItemBodies[0].contains(""""kelompok":"001""""))
        assertTrue(postedItemBodies[0].contains(""""pemasok":"S0102""""))
    }

    @Test
    fun commitDraft_persistsAiMetadataAndStep5AdjustedSellingPricesToServerAndRoom() = runBlocking {
        MasterLookupStore.update(
            MasterLookupRegistry(
                warehouses = LookupTable.fromPairs(listOf("01" to "Gudang Utama")),
                divisions = LookupTable.fromPairs(listOf("01" to "Sembako", "02" to "Minuman")),
                groups = LookupTable.fromPairs(listOf("001" to "Umum", "003" to "Susu")),
                groupToDivision = mapOf("001" to "01", "003" to "02"),
                units = LookupTable.fromPairs(listOf("PCS" to "Pcs")),
                racks = LookupTable.fromPairs(listOf("R02" to "Rak Minuman"))
            )
        )
        val existingItem = MasterItemEntity(
            id = "B010",
            sku = "8990010",
            name = "Gula Pasir 1kg",
            category = "Sembako",
            unit = "PCS",
            price = 17_000L,
            cost = 14_000L,
            stock = 10
        )
        db.backOfficeDao().upsertItems(listOf(existingItem))
        db.backOfficeDao().upsertSuppliers(
            listOf(SupplierEntity(id = "S001", name = "PT Sumber Makmur", contact = "0811", terms = "Cash"))
        )

        var postedNewItemJson = ""
        var postedReceiptJson = ""
        val mockInterceptor = Interceptor { chain ->
            val req = chain.request()
            val path = req.url.encodedPath
            val bodyStr = when {
                req.method == "GET" && path.endsWith("/items") -> """{"items":[]}"""
                req.method == "GET" && path.endsWith("/items/next-plu") -> """{"data":{"nextPlu":"0200300011"}}"""
                req.method == "POST" && path.endsWith("/items") -> {
                    val buf = Buffer()
                    req.body?.writeTo(buf)
                    postedNewItemJson = buf.readUtf8()
                    """{"data":{"kodeBarang":"0200300011"}}"""
                }
                req.method == "POST" && path.endsWith("/purchasing/receipts") -> {
                    val buf = Buffer()
                    req.body?.writeTo(buf)
                    postedReceiptJson = buf.readUtf8()
                    """{"data":{"notrans":"BL-PRICE-001"}}"""
                }
                else -> """{}"""
            }
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(bodyStr.toResponseBody("application/json".toMediaType()))
                .build()
        }

        val apiClient = KasirApiClient(
            defaultBaseUrl = "https://example.test",
            extraInterceptor = mockInterceptor
        ).apply { updateToken("test-token") }
        val coordinator = PurchaseAutoMasterCoordinator(db.backOfficeDao(), apiClient)

        val draft = GoodsReceiptDraft(
            draftId = "d-price-step5",
            source = GoodsReceiptSource.DIRECT_RECEIPT_AI,
            initialMode = ReceiptMode.ACTUAL,
            warehouse = "Gudang Utama",
            invoiceDateIso = "2026-12-23",
            paymentMethod = "Cash",
            supplier = StagingSupplierDraft(
                matchStatus = MatchStatus.MATCHED,
                matchedSupplierId = "S001",
                matchedSupplierName = "PT Sumber Makmur"
            ),
            lines = listOf(
                GoodsReceiptLineDraft(
                    lineId = "l_existing",
                    rawName = "Gula Pasir 1kg",
                    matchStatus = MatchStatus.MATCHED,
                    matchedItemId = "B010",
                    matchedItemName = "Gula Pasir 1kg",
                    qty = 5,
                    actualUnitPrice = 15_500L,
                    previousSellPrice = 17_000L,
                    sellPrice = 19_000L // Disesuaikan di Step 5!
                ),
                GoodsReceiptLineDraft(
                    lineId = "l_new",
                    rawName = "AD VNL390G",
                    matchStatus = MatchStatus.NEW,
                    createNewMaster = true,
                    stagingName = "Anlene Actifit Vanilla 390g",
                    stagingAlias = "AD VNL390G",
                    stagingBarcode = "8992761139012",
                    stagingDivision = "02",
                    stagingGroup = "003",
                    stagingRack = "R02",
                    stagingUnit = "PCS",
                    stagingSellPrice = 56_000L,
                    qty = 2,
                    actualUnitPrice = 47_650L,
                    sellPrice = 56_000L
                )
            )
        )

        val result = coordinator.commitDraft(
            draft = draft,
            catalogItems = listOf(existingItem),
            suppliersList = listOf(SupplierEntity(id = "S001", name = "PT Sumber Makmur", contact = "0811", terms = "Cash"))
        )

        assertFalse("Simpan gagal: ${result.mutation.message}", result.mutation.rejected)
        assertTrue(postedNewItemJson.contains(""""divisi":"02""""))
        assertTrue(postedNewItemJson.contains(""""kelompok":"003""""))
        assertTrue(postedNewItemJson.contains(""""kodeRak":"R02""""))
        assertTrue(postedNewItemJson.contains(""""alias":"AD VNL390G""""))
        assertTrue(postedNewItemJson.contains(""""barcode":"8992761139012""""))
        assertTrue("hrgJual tidak cocok: $postedNewItemJson", postedNewItemJson.contains(""""hrgJual":56000"""))
        // Pastikan harga jual baru untuk barang lama (19000) ikut dikirim ke /purchasing/receipts
        assertTrue("hargaJual tidak cocok: $postedReceiptJson", postedReceiptJson.contains(""""hargaJual":19000"""))

        val itemsAfter = db.backOfficeDao().observeItems().first().associateBy { it.id }
        assertEquals(19_000L, itemsAfter["B010"]?.price)
        assertEquals(15, itemsAfter["B010"]?.stock)
        assertEquals(56_000L, itemsAfter["0200300011"]?.price)
        assertEquals("Minuman", itemsAfter["0200300011"]?.category)
        assertEquals("Susu", itemsAfter["0200300011"]?.groupName)
        assertEquals("Rak Minuman", itemsAfter["0200300011"]?.rack)
    }

    @Test
    fun buildDraftFromParsedReceipt_usesLocalFirstAndLimitsRemoteQueriesToUnmatchedItems() = runBlocking {
        val localItems = listOf(
            MasterItemEntity(
                id = "B001", sku = "8990001", name = "Gula Pasir 1kg",
                unit = "PCS", category = "Sembako", price = 18_000L, cost = 15_000L, stock = 10
            )
        )
        val localSuppliers = listOf(
            SupplierEntity(id = "S001", name = "PT Sumber Makmur", contact = "0811", terms = "Cash")
        )
        val itemQueries = mutableListOf<String>()
        val lastPriceCalls = mutableListOf<String>()
        val mockInterceptor = Interceptor { chain ->
            val req = chain.request()
            val path = req.url.encodedPath
            val bodyStr = when {
                req.method == "GET" && path.endsWith("/items") -> {
                    itemQueries += req.url.queryParameter("query").orEmpty()
                    """{"items":[]}"""
                }
                req.method == "GET" && path.endsWith("/purchasing/last-prices") -> {
                    lastPriceCalls += req.url.queryParameter("codes").orEmpty()
                    """{"items":[{"kodeBarang":"B001","hrgBeliTerakhir":15500}]}"""
                }
                else -> """{}"""
            }
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(bodyStr.toResponseBody("application/json".toMediaType()))
                .build()
        }
        val apiClient = KasirApiClient(
            defaultBaseUrl = "https://example.test",
            extraInterceptor = mockInterceptor
        ).apply { updateToken("test-token") }
        val repo = com.example.data.BackOfficeRepository(dao = db.backOfficeDao(), apiClient = apiClient)

        val parsed = com.example.data.ai.ParsedReceiptResult(
            header = com.example.data.ai.ParsedReceiptHeader(
                supplierName = "PT Sumber Makmur",
                invoiceNumber = "INV-FAST-1",
                invoiceDateIso = "2026-12-24",
                total = 35_000L,
                confidence = 0.92
            ),
            items = listOf(
                com.example.data.ai.ParsedReceiptItem(
                    rawName = "Gula Pasir 1kg",
                    qty = 1.0,
                    unit = "PCS",
                    unitPrice = 15_500L,
                    confidence = 0.95
                ),
                com.example.data.ai.ParsedReceiptItem(
                    rawName = "Produk Baru Unik 250g",
                    qty = 1.0,
                    unit = "PCS",
                    unitPrice = 19_500L,
                    confidence = 0.90,
                    searchKeywords = listOf("produk baru", "unik 250g", "extra1", "extra2")
                )
            )
        )

        val stages = mutableListOf<String>()
        val draft = repo.buildGoodsReceiptDraftFromParsedReceipt(
            parsed = parsed,
            catalogItems = localItems,
            suppliers = localSuppliers,
            onProgress = { stages += it }
        )

        assertEquals(2, draft.lines.size)
        assertEquals("B001", draft.lines[0].matchedItemId)
        assertTrue(draft.lines[1].createNewMaster)
        // Item yang sudah cocok lokal tidak memicu GET /items, item baru dibatasi maks 2 kata kunci!
        assertEquals(2, itemQueries.size)
        assertEquals(1, lastPriceCalls.size)
        assertTrue(stages.isNotEmpty())
    }

    @Test
    fun commitDraft_retriesSafePayloadOnHttp500DuringItemCreation() = runBlocking {
        MasterLookupStore.update(
            MasterLookupRegistry(
                warehouses = LookupTable.fromPairs(listOf("01" to "Gudang Utama")),
                divisions = LookupTable.fromPairs(listOf("01" to "Sembako")),
                groups = LookupTable.fromPairs(listOf("003" to "Umum")),
                groupToDivision = mapOf("003" to "01"),
                units = LookupTable.fromPairs(listOf("PCS" to "Pcs")),
                racks = LookupTable.fromPairs(listOf("R01" to "Rak 1"))
            )
        )
        db.backOfficeDao().upsertSuppliers(
            listOf(SupplierEntity(id = "S0021", name = "CV Jaya", contact = "0811", terms = "Cash"))
        )
        var itemPostAttempts = 0
        val mockInterceptor = Interceptor { chain ->
            val req = chain.request()
            val path = req.url.encodedPath
            val (code, body) = when {
                req.method == "GET" && path.endsWith("/items") -> 200 to """{"items":[]}"""
                req.method == "GET" && path.endsWith("/items/next-plu") -> 200 to """{"data":{"nextPlu":"01003100303430"}}"""
                req.method == "POST" && path.endsWith("/items") -> {
                    itemPostAttempts++
                    val buf = Buffer()
                    req.body?.writeTo(buf)
                    val payload = buf.readUtf8()
                    // Simulasikan server menolak margin/kodeRak (HTTP 500) namun menerima payload retry aman
                    if (payload.contains("\"margin\"") || payload.contains("\"kodeRak\"")) {
                        500 to """{"message":"arithmetic exception, numeric overflow"}"""
                    } else {
                        200 to """{"data":{"kodeBarang":"01003100303430"}}"""
                    }
                }
                req.method == "POST" && path.endsWith("/purchasing/receipts") -> 200 to """{"data":{"notrans":"BL-RETRY-01"}}"""
                else -> 200 to """{}"""
            }
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code == 200) "OK" else "Internal Server Error")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }
        val apiClient = KasirApiClient(
            defaultBaseUrl = "https://example.test",
            extraInterceptor = mockInterceptor
        ).apply { updateToken("test-token") }
        val coordinator = PurchaseAutoMasterCoordinator(db.backOfficeDao(), apiClient)

        val draft = GoodsReceiptDraft(
            draftId = "d-retry-500",
            source = GoodsReceiptSource.DIRECT_RECEIPT_AI,
            initialMode = ReceiptMode.ACTUAL,
            warehouse = "Gudang Utama",
            invoiceDateIso = "2026-12-24",
            paymentMethod = "Cash",
            supplier = StagingSupplierDraft(
                matchStatus = MatchStatus.MATCHED,
                matchedSupplierId = "S0021",
                matchedSupplierName = "CV Jaya"
            ),
            lines = listOf(
                GoodsReceiptLineDraft(
                    lineId = "l_gl",
                    rawName = "Green Leaf",
                    matchStatus = MatchStatus.NEW,
                    createNewMaster = true,
                    stagingName = "Green Leaf",
                    stagingDivision = "01",
                    stagingGroup = "003",
                    stagingRack = "R01",
                    stagingUnit = "PCS",
                    qty = 1,
                    actualUnitPrice = 20_000L,
                    sellPrice = 100_000L,
                    stagingSellPrice = 100_000L
                )
            )
        )

        val res = coordinator.commitDraft(
            draft = draft,
            catalogItems = emptyList(),
            suppliersList = listOf(SupplierEntity(id = "S0021", name = "CV Jaya", contact = "0811", terms = "Cash"))
        )

        assertFalse("Retry aman seharusnya berhasil menyelamatkan transaksi: ${res.mutation.message}", res.mutation.rejected)
        assertEquals(2, itemPostAttempts)
        assertEquals("BL-RETRY-01", res.committedPoNumber)
        assertEquals(1, res.createdItemCount)
    }

    @Test
    fun poReceive_sanitizesBelumGrn_fillsFullPaidAmount_andClearsIdempotencyOnHttpError() = runBlocking {
        assertEquals("Cash", PurchaseAutoMasterCoordinator.normalizePaymentMethod("Belum GRN"))
        assertEquals("Cash", PurchaseAutoMasterCoordinator.normalizePaymentMethod("-"))
        assertEquals("Cash", PurchaseAutoMasterCoordinator.normalizePaymentMethod("Kontan"))
        assertEquals("Kredit", PurchaseAutoMasterCoordinator.normalizePaymentMethod("Hutang 30 Hari"))

        MasterLookupStore.update(
            MasterLookupRegistry(
                warehouses = LookupTable.fromPairs(listOf("01" to "Gudang Utama")),
                divisions = LookupTable.fromPairs(listOf("01" to "Sembako")),
                groups = LookupTable.fromPairs(listOf("001" to "Umum")),
                groupToDivision = mapOf("001" to "01"),
                units = LookupTable.fromPairs(listOf("PCS" to "Pcs"))
            )
        )
        val item = MasterItemEntity(
            id = "B100",
            sku = "B100",
            name = "1 PCS BONCABE NORI LV2",
            category = "Sembako",
            unit = "PCS",
            price = 1500L,
            cost = 2428L,
            stock = 5
        )
        val sup = SupplierEntity(id = "S0010", name = "KOBE", contact = "0811", terms = "Tunai")
        db.backOfficeDao().upsertItems(listOf(item))
        db.backOfficeDao().upsertSuppliers(listOf(sup))

        var receiveAttempt = 0
        val capturedBodies = mutableListOf<String>()
        val capturedIdemKeys = mutableListOf<String>()
        val mockInterceptor = Interceptor { chain ->
            val req = chain.request()
            val path = req.url.encodedPath
            val (code, body) = when {
                req.method == "POST" && path.endsWith("/purchasing/orders/PO261229003408/receive") -> {
                    receiveAttempt++
                    val buf = Buffer()
                    req.body?.writeTo(buf)
                    capturedBodies += buf.readUtf8()
                    capturedIdemKeys += req.header("Idempotency-Key").orEmpty()
                    if (receiveAttempt == 1) {
                        500 to ""
                    } else {
                        200 to """{"data":{"notrans":"PO261229003408"}}"""
                    }
                }
                else -> 200 to """{}"""
            }
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code == 200) "OK" else "Internal Server Error")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }
        val apiClient = KasirApiClient(
            defaultBaseUrl = "https://example.test",
            extraInterceptor = mockInterceptor
        ).apply { updateToken("test-token") }

        val repo = com.example.data.BackOfficeRepository(dao = db.backOfficeDao(), apiClient = apiClient)
        val pendingPoFromServer = com.example.data.PurchaseOrderEntity(
            poNumber = "PO261229003408",
            supplier = "KOBE",
            warehouse = "Gudang Utama",
            eta = "Menunggu GRN",
            dateIso = "2026-12-29",
            paymentMethod = "Belum GRN",
            total = 24_280L,
            paidAmount = 0L,
            status = "Menunggu",
            itemsSummary = "10x 1 PCS BONCABE NORI LV2"
        )
        val builtDraft = repo.buildGoodsReceiptDraftFromPo(pendingPoFromServer, listOf(item), listOf(sup))
        assertEquals("Tunai", builtDraft.paymentMethod)
        assertEquals("24280", builtDraft.paidAmountText)

        // Simulasikan draft legacy yang terlanjur tersimpan dengan "Belum GRN" & paidAmountText kosong
        val legacyRawJson = com.example.data.LocalDraftCodec.encodeGoodsReceiptDraft(
            builtDraft.copy(paymentMethod = "Belum GRN", paidAmountText = "")
        )
        val decodedLegacy = com.example.data.LocalDraftCodec.decodeGoodsReceiptDraft(legacyRawJson)!!
        assertEquals("Tunai", decodedLegacy.paymentMethod)

        val coordinator = PurchaseAutoMasterCoordinator(db.backOfficeDao(), apiClient)
        val dirtyDraft = builtDraft.copy(paymentMethod = "Belum GRN", paidAmountText = "")

        val failedRes = coordinator.commitDraft(
            draft = dirtyDraft,
            catalogItems = listOf(item),
            suppliersList = listOf(sup)
        )
        assertTrue(failedRes.mutation.rejected)
        assertEquals("Tunai", failedRes.updatedDraft.paymentMethod)

        val retryRes = coordinator.commitDraft(
            draft = failedRes.updatedDraft.copy(paidAmountText = ""),
            catalogItems = listOf(item),
            suppliersList = listOf(sup)
        )
        assertFalse("Retry harus berhasil: ${retryRes.mutation.message}", retryRes.mutation.rejected)
        assertEquals(2, capturedBodies.size)
        assertTrue(
            "Idempotency-Key harus di-reset setelah HttpError agar retry bersih",
            capturedIdemKeys[0].isNotBlank() && capturedIdemKeys[1].isNotBlank() && capturedIdemKeys[0] != capturedIdemKeys[1]
        )

        val sentJson = org.json.JSONObject(capturedBodies[1])
        assertEquals("Cash", sentJson.getString("caraBayar"))
        assertEquals(24_280.0, sentJson.getDouble("jmlBayar"), 0.01)
    }
}

