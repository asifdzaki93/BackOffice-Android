package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.BackOfficeRepository
import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.PurchasePriceHistoryEntity
import com.example.data.SupplierEntity
import com.example.data.ai.AiProviderConfig
import com.example.data.ai.GoodsReceiptDraft
import com.example.data.ai.GoodsReceiptLineDraft
import com.example.data.ai.GoodsReceiptSource
import com.example.data.ai.MatchStatus
import com.example.data.ai.ReceiptImageHelper
import com.example.data.ai.ReceiptMasterMatcher
import com.example.data.ai.ReceiptMode
import com.example.data.ai.ReceiptParseOutcome
import com.example.data.ai.SUMOPOD_API_KEY_PLACEHOLDER
import com.example.data.ai.StagingSupplierDraft
import com.example.data.ai.SumopodReceiptParserClient
import com.example.data.ai.resolveEffectiveSumopodApiKey
import com.example.data.api.KasirApiClient
import java.io.File
import kotlin.math.max
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReceiptAiAndMatchingTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: BackOfficeRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        )
            .allowMainThreadQueries()
            .build()
        repository = BackOfficeRepository(
            dao = db.backOfficeDao(),
            apiClient = KasirApiClient()
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `parseReceiptJson strips markdown fences and parses Rupiah amounts`() {
        val aiText = """
            Berikut hasil ekstraksi struk:
            ```json
            {
              "supplier_name": "PT Sumber Makmur",
              "invoice_number": "INV-2026-881",
              "invoice_date": "22/12/2026",
              "subtotal": "Rp 75.000",
              "discount": "5.000",
              "tax": 0,
              "total": "Rp 70.000",
              "confidence": 0.91,
              "items": [
                {
                  "raw_name": "Gula Pasir Gulaku 1kg",
                  "qty": 3,
                  "unit": "pcs",
                  "unit_price": "Rp 17.500",
                  "line_total": null,
                  "confidence": 0.95
                },
                {
                  "raw_name": "Minyak Goreng Bimoli 2L",
                  "qty": 1,
                  "unit": "btl",
                  "unit_price": null,
                  "line_total": "22.500",
                  "confidence": 0.88
                }
              ]
            }
            ```
            Terima kasih.
        """.trimIndent()

        val outcome = SumopodReceiptParserClient.parseReceiptJson(aiText)
        assertTrue(outcome is ReceiptParseOutcome.Success)
        val parsed = (outcome as ReceiptParseOutcome.Success).result
        assertEquals("PT Sumber Makmur", parsed.header.supplierName)
        assertEquals("INV-2026-881", parsed.header.invoiceNumber)
        assertEquals("2026-12-22", parsed.header.invoiceDateIso)
        assertEquals(75000L, parsed.header.subtotal)
        assertEquals(5000L, parsed.header.discount)
        assertEquals(70000L, parsed.header.total)

        assertEquals(2, parsed.items.size)
        assertEquals(17500L, parsed.items[0].resolvedUnitPrice)
        assertEquals(52500L, parsed.items[0].resolvedLineTotal)
        assertEquals(22500L, parsed.items[1].resolvedUnitPrice)
        assertEquals(22500L, parsed.items[1].resolvedLineTotal)
        assertTrue(parsed.warnings.isEmpty())
    }

    @Test
    fun `parseReceiptJson returns InvalidJson safely on malformed output`() {
        val truncated = """
            ```json
            {"supplier_name": "Toko Maju", "items": [{"raw_name": "Sabun
        """.trimIndent()

        val outcome1 = SumopodReceiptParserClient.parseReceiptJson(truncated)
        assertTrue(outcome1 is ReceiptParseOutcome.InvalidJson)

        val plainProse = "Maaf, gambar terlalu buram untuk dibaca."
        val outcome2 = SumopodReceiptParserClient.parseReceiptJson(plainProse)
        assertTrue(outcome2 is ReceiptParseOutcome.InvalidJson)
    }

    @Test
    fun `parseReceiptImage retries on SocketTimeoutException and never leaks API key`() = runBlocking {
        val attempts = AtomicInteger(0)
        val secretKey = "sk-super-secret-sumopod-test-9999"
        val timeoutClient = OkHttpClient.Builder()
            .addInterceptor {
                attempts.incrementAndGet()
                throw SocketTimeoutException("Simulated SumoPod read timeout")
            }
            .build()

        val client = SumopodReceiptParserClient(
            httpClient = timeoutClient,
            maxRetries = 1,
            retryDelayMs = 1L
        )
        val config = AiProviderConfig(
            baseUrl = "https://ai.sumopod.com",
            apiKey = secretKey,
            model = "gpt-4o-mini"
        )

        val outcome = client.parseReceiptImage(config, "ZmFrZS1qcGVnLWJhc2U2NA==")
        assertEquals(2, attempts.get())
        assertTrue(outcome is ReceiptParseOutcome.NetworkOrTimeoutError)
        val err = outcome as ReceiptParseOutcome.NetworkOrTimeoutError
        assertTrue(err.isTimeout)
        assertFalse(err.message.contains(secretKey))

        val missingOutcome = client.parseReceiptImage(config.copy(apiKey = "   "), "ZmFrZS1qcGVn")
        assertTrue(missingOutcome is ReceiptParseOutcome.MissingApiKey)
    }

    @Test
    fun `checkBalance parses SumoPod user info endpoint accurately`() = runBlocking {
        val mockHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                assertTrue(chain.request().url.toString().endsWith("/v2/user/info"))
                assertEquals("Bearer sk-balance-test-1234", chain.request().header("Authorization"))
                val json = """
                    {
                      "user_email": "kasir@example.com",
                      "spend": 47.50,
                      "max_budget": 99.30
                    }
                """.trimIndent()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(json.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val client = SumopodReceiptParserClient(httpClient = mockHttp)
        val res = client.checkBalance(
            AiProviderConfig(baseUrl = "https://ai.sumopod.com", apiKey = "sk-balance-test-1234")
        )
        assertTrue(res.isSuccess)
        val info = res.getOrThrow()
        assertEquals("kasir@example.com", info.email)
        assertEquals(47.50, info.spend, 0.01)
        assertEquals(99.30, info.maxBudget, 0.01)
        assertEquals(51.80, info.remaining, 0.01)
    }

    @Test
    fun `ReceiptMasterMatcher detects MATCHED, AMBIGUOUS, and NEW accurately`() {
        val suppliers = listOf(
            SupplierEntity(id = "S0001", name = "PT Indofood Sukses", contact = "08111", terms = "Cash"),
            SupplierEntity(id = "S0002", name = "CV Berkah Jaya", contact = "08222", terms = "Tempo 14 Hari"),
            SupplierEntity(id = "S0003", name = "UD Berkah Abadi", contact = "08333", terms = "Cash")
        )

        val matchedSup = ReceiptMasterMatcher.matchSupplier("Indofood Sukses", suppliers)
        assertEquals(MatchStatus.MATCHED, matchedSup.status)
        assertEquals("S0001", matchedSup.matchedSupplier?.id)

        val ambiguousSup = ReceiptMasterMatcher.matchSupplier("Toko Berkah", suppliers)
        assertEquals(MatchStatus.AMBIGUOUS, ambiguousSup.status)
        assertTrue(ambiguousSup.candidates.size >= 2)

        val newSup = ReceiptMasterMatcher.matchSupplier("PT Nusantara Baru", suppliers)
        assertEquals(MatchStatus.NEW, newSup.status)
        assertNull(newSup.matchedSupplier)

        val items = listOf(
            MasterItemEntity(
                id = "B0001", sku = "8991001", name = "Teh Botol Sosro 450ml",
                unit = "btl", category = "Minuman", price = 5000L, cost = 3500L, stock = 20
            ),
            MasterItemEntity(
                id = "B0002", sku = "8992001", name = "Beras Pandan Wangi 5kg",
                unit = "sak", category = "Sembako", price = 75000L, cost = 68000L, stock = 10
            ),
            MasterItemEntity(
                id = "B0003", sku = "8992002", name = "Beras Rojo Lele 5kg",
                unit = "sak", category = "Sembako", price = 72000L, cost = 65000L, stock = 8
            )
        )

        val matchedItem = ReceiptMasterMatcher.matchItem("Teh Botol Sosro", items)
        assertEquals(MatchStatus.MATCHED, matchedItem.status)
        assertEquals("B0001", matchedItem.matchedItem?.id)

        val ambiguousItem = ReceiptMasterMatcher.matchItem("Beras", items)
        assertEquals(MatchStatus.AMBIGUOUS, ambiguousItem.status)
        assertTrue(ambiguousItem.candidates.size >= 2)

        val newItem = ReceiptMasterMatcher.matchItem("Kopi Kapal Api Special 165gr", items)
        assertEquals(MatchStatus.NEW, newItem.status)
        assertNull(newItem.matchedItem)
    }

    @Test
    fun `PO draft has null estimate without history and populates from DAO after atomic commit`() = runBlocking {
        val dao = db.backOfficeDao()
        val existingItem = MasterItemEntity(
            id = "B0010", sku = "8991111", name = "Minyak Goreng 1L",
            unit = "pcs", category = "Sembako", price = 19000L, cost = 15000L, stock = 5
        )
        dao.upsertItems(listOf(existingItem))

        val pendingPo = PurchaseOrderEntity(
            poNumber = "PO-2026-001",
            supplier = "PT Sembako Jaya",
            warehouse = "Gudang Utama",
            eta = "Hari Ini",
            dateIso = "2026-12-22",
            total = 30000L,
            status = "Menunggu",
            itemsSummary = "2x Minyak Goreng 1L"
        )

        // Sebelum ada riwayat harga beli di DAO -> estimatedUnitPrice harus null (UI tampilkan "—")
        val initialDraft = repository.buildGoodsReceiptDraftFromPo(pendingPo, listOf(existingItem), emptyList())
        assertEquals(ReceiptMode.ESTIMATE, initialDraft.initialMode)
        assertEquals(1, initialDraft.lines.size)
        assertNull(initialDraft.lines[0].estimatedUnitPrice)

        // Tambahkan 1 baris draf master baru + supplier baru, lalu commit atomik lewat commitGoodsReceiptDraft
        val stagingDraft = GoodsReceiptDraft(
            draftId = "draft_atomic_1",
            source = GoodsReceiptSource.DIRECT_RECEIPT_AI,
            initialMode = ReceiptMode.ACTUAL,
            warehouse = "Gudang Utama",
            invoiceNumber = "STRUK-AI-001",
            invoiceDateIso = "2026-12-22",
            paymentMethod = "Cash",
            supplier = StagingSupplierDraft(
                matchStatus = MatchStatus.NEW,
                matchedSupplierId = null,
                stagingCode = "S0099",
                stagingName = "Grosir Pangan Nusantara",
                createNewMaster = true
            ),
            lines = listOf(
                GoodsReceiptLineDraft(
                    lineId = "l1",
                    rawName = "Minyak Goreng 1L",
                    matchStatus = MatchStatus.MATCHED,
                    matchedItemId = "B0010",
                    matchedItemName = "Minyak Goreng 1L",
                    qty = 4,
                    estimatedUnitPrice = 15000L,
                    actualUnitPrice = 16000L
                ),
                GoodsReceiptLineDraft(
                    lineId = "l2",
                    rawName = "Kecap Manis Bango 550ml",
                    matchStatus = MatchStatus.NEW,
                    matchedItemId = null,
                    createNewMaster = true,
                    stagingPlu = "B0099",
                    stagingName = "Kecap Manis Bango 550ml",
                    stagingUnit = "btl",
                    stagingSellPrice = 24000L,
                    qty = 2,
                    estimatedUnitPrice = null,
                    actualUnitPrice = 20000L
                )
            ),
            reportedReceiptTotal = 100000L // actual = 4*16000 + 2*20000 = 104000 -> selisih +4000
        )

        assertEquals(1000L, stagingDraft.lines[0].unitPriceDelta)
        assertEquals(4000L, stagingDraft.receiptTotalDiscrepancy)

        val result = repository.commitGoodsReceiptDraft(stagingDraft, listOf(existingItem), emptyList())
        assertFalse(result.rejected)

        val savedSuppliers = dao.observeSuppliers().first()
        val savedItems = dao.observeItems().first()
        val savedPos = dao.observePurchaseOrders().first()
        val savedHistory: List<PurchasePriceHistoryEntity> = dao.getAllPurchasePriceHistory()

        assertTrue(savedSuppliers.any { it.id == "S0099" && it.name == "Grosir Pangan Nusantara" })
        val updatedExisting = savedItems.first { it.id == "B0010" }
        assertEquals(9, updatedExisting.stock) // 5 + 4
        assertEquals(16000L, updatedExisting.cost)

        val newlyCommittedItem = savedItems.firstOrNull { it.id == "B0099" }
        assertNotNull(newlyCommittedItem)
        assertEquals("Kecap Manis Bango 550ml", newlyCommittedItem?.name)
        assertEquals(2, newlyCommittedItem?.stock)
        assertEquals(20000L, newlyCommittedItem?.cost)

        assertTrue(savedPos.any { it.poNumber == "STRUK-AI-001" && it.status == "Diterima" && it.total == 104000L })
        assertEquals(16000L, savedHistory.first { it.itemId == "B0010" }.lastUnitPrice)
        assertEquals(20000L, savedHistory.first { it.itemId == "B0099" }.lastUnitPrice)

        // Setelah riwayat tersimpan, membuka PO baru harus otomatis mengisi estimatedUnitPrice dari DAO
        val nextDraft = repository.buildGoodsReceiptDraftFromPo(pendingPo, savedItems, savedSuppliers)
        assertEquals(16000L, nextDraft.lines[0].estimatedUnitPrice)
    }

    @Test
    fun `resolveEffectiveSumopodApiKey handles Secrets placeholder, fallback, and local override`() {
        assertEquals("", resolveEffectiveSumopodApiKey("", ""))
        assertEquals("", resolveEffectiveSumopodApiKey("", SUMOPOD_API_KEY_PLACEHOLDER))
        assertEquals("", resolveEffectiveSumopodApiKey("", "null"))
        assertEquals("sk-from-secrets-1234", resolveEffectiveSumopodApiKey("", "sk-from-secrets-1234"))
        assertEquals("sk-from-secrets-1234", resolveEffectiveSumopodApiKey("   ", "sk-from-secrets-1234"))
        assertEquals("sk-local-override-99", resolveEffectiveSumopodApiKey("sk-local-override-99", "sk-from-secrets-1234"))
    }

    @Test
    fun `ReceiptImageHelper compresses oversized file URI and fails gracefully on missing file`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempFile = ReceiptImageHelper.createTempReceiptFile(context)
        try {
            val largeBitmap = Bitmap.createBitmap(2000, 1500, Bitmap.Config.ARGB_8888)
            tempFile.outputStream().use { out ->
                largeBitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            largeBitmap.recycle()

            val success = ReceiptImageHelper.compressUriToBase64Jpeg(context, Uri.fromFile(tempFile))
            assertTrue(success.isSuccess)
            val base64 = success.getOrThrow()
            assertTrue(base64.isNotBlank())
            val decodedBytes = Base64.decode(base64, Base64.NO_WRAP)
            assertTrue(decodedBytes.isNotEmpty())
            val decodedBitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
            assertNotNull(decodedBitmap)
            assertTrue(max(decodedBitmap.width, decodedBitmap.height) <= 1280)
            decodedBitmap.recycle()
        } finally {
            tempFile.delete()
        }

        val missingUri = Uri.fromFile(File(context.cacheDir, "struk_tidak_ada_99999.jpg"))
        val failure = ReceiptImageHelper.compressUriToBase64Jpeg(context, missingUri)
        assertTrue(failure.isFailure)
    }

    @Test
    fun `parseReceiptJson extracts reference-grounded metadata and matched_supplier_code`() {
        val aiText = """
            ```json
            {
              "supplier_name": "ALFAMIDI PATIMURA",
              "matched_supplier_code": "S0012",
              "invoice_number": "STR-2026-01",
              "invoice_date": "2026-12-23",
              "total": 92000,
              "confidence": 0.93,
              "items": [
                {
                  "raw_name": "AD VNL390G",
                  "clean_name": "Anlene Actifit Vanilla 390g",
                  "alias": "AD VNL390G",
                  "barcode": "8992761139012",
                  "division_code": "02",
                  "group_code": "003",
                  "rack_code": "R02",
                  "unit": "PCS",
                  "qty": 1,
                  "unit_price": 47650,
                  "suggested_margin_pct": 18,
                  "confidence": 0.94
                }
              ]
            }
            ```
        """.trimIndent()

        val outcome = SumopodReceiptParserClient.parseReceiptJson(aiText)
        assertTrue(outcome is ReceiptParseOutcome.Success)
        val parsed = (outcome as ReceiptParseOutcome.Success).result
        assertEquals("S0012", parsed.header.matchedSupplierCode)
        val item = parsed.items.first()
        assertEquals("Anlene Actifit Vanilla 390g", item.cleanName)
        assertEquals("AD VNL390G", item.alias)
        assertEquals("8992761139012", item.barcode)
        assertEquals("02", item.divisionCode)
        assertEquals("003", item.groupCode)
        assertEquals("R02", item.rackCode)
        assertEquals(18.0, item.suggestedMarginPct ?: 0.0, 0.01)
    }

    @Test
    fun `parseReconcileDecisionsJson enforces zero-hallucination guard against invalid candidate IDs`() {
        val queries = listOf(
            com.example.data.ai.AiAmbiguousLineQuery(
                lineIndex = 0,
                rawName = "GULA PASIR 1KG",
                cleanName = "Gula Pasir 1kg",
                unit = "PCS",
                unitPrice = 15_000L,
                candidates = listOf(
                    com.example.data.ai.AiCandidateOption(code = "B001", name = "Gula Pasir 500g"),
                    com.example.data.ai.AiCandidateOption(code = "B002", name = "Gula Pasir 1kg")
                )
            ),
            com.example.data.ai.AiAmbiguousLineQuery(
                lineIndex = 1,
                rawName = "SUSU UHT",
                cleanName = "Susu UHT 1L",
                unit = "PCS",
                unitPrice = 18_000L,
                candidates = listOf(
                    com.example.data.ai.AiCandidateOption(code = "B003", name = "Susu UHT 250ml")
                )
            )
        )
        val raw = """
            ```json
            {
              "decisions": [
                {"line_index": 0, "matched_code": "B002", "confidence": 0.91, "reason": "Cocok varian & gramasi"},
                {"line_index": 1, "matched_code": "B999_FAKE", "confidence": 0.95, "reason": "Halusinasi"}
              ]
            }
            ```
        """.trimIndent()

        val decisions = SumopodReceiptParserClient.parseReconcileDecisionsJson(raw, queries)
        assertEquals("B002", decisions[0]?.matchedCode)
        assertNull("ID di luar kandidat resmi harus ditolak (null)", decisions[1]?.matchedCode)
    }

    @Test
    fun `ReceiptMasterMatcher expands Indonesian receipt abbreviations and matches gramasi`() {
        val catalog = listOf(
            MasterItemEntity(
                id = "B501", sku = "89910001", name = "Minyak Goreng Bimoli 2L",
                unit = "btl", category = "Sembako", price = 38_000L, cost = 33_000L, stock = 10
            ),
            MasterItemEntity(
                id = "B502", sku = "89910002", name = "Indomie Goreng Spesial 85g",
                unit = "pcs", category = "Sembako", price = 3_500L, cost = 2_900L, stock = 40
            )
        )
        val match1 = ReceiptMasterMatcher.matchItem("MYK GRG BIMOLI 2000ML", catalog)
        assertEquals("B501", match1.matchedItem?.id ?: match1.candidates.firstOrNull()?.id)

        val match2 = ReceiptMasterMatcher.matchItem(
            rawItemName = "IDM GRG SPC 85GR",
            catalogItems = catalog,
            cleanNameHint = "Indomie Goreng Spesial 85g"
        )
        assertEquals(MatchStatus.MATCHED, match2.status)
        assertEquals("B502", match2.matchedItem?.id)
    }

    @Test
    fun `parseReceiptJson normalizes unquoted Indonesian thousand literals without breaking qty decimals`() {
        val aiRaw = """
            {
              "supplier_name": "CV Berkah",
              "total": 1.250.000,
              "confidence": 0.92,
              "items": [
                {
                  "raw_name": "GREEN LEAF TOPLES",
                  "qty": 1.5,
                  "unit": "PCS",
                  "unit_price": 20.000,
                  "line_total": 30.000,
                  "confidence": 0.91
                },
                {
                  "raw_name": "STRAWBERRY JAM",
                  "qty": 2,
                  "unit": "PCS",
                  "unit_price": 27.500,
                  "line_total": 55.000,
                  "confidence": 0.89
                }
              ]
            }
        """.trimIndent()

        val outcome = SumopodReceiptParserClient.parseReceiptJson(aiRaw)
        assertTrue(outcome is ReceiptParseOutcome.Success)
        val parsed = (outcome as ReceiptParseOutcome.Success).result
        assertEquals(1_250_000L, parsed.header.total)
        assertEquals(0.92, parsed.header.confidence, 0.001)
        assertEquals(1.5, parsed.items[0].qty, 0.001)
        assertEquals(20_000L, parsed.items[0].resolvedUnitPrice)
        assertEquals(30_000L, parsed.items[0].resolvedLineTotal)
        assertEquals(27_500L, parsed.items[1].resolvedUnitPrice)
        assertEquals(55_000L, parsed.items[1].resolvedLineTotal)
    }

    @Test
    fun `GoodsReceiptDraft detects suspicious small buy prices and multiplies by 1000 cleanly`() {
        val draft = GoodsReceiptDraft(
            draftId = "small_1",
            source = GoodsReceiptSource.DIRECT_RECEIPT_AI,
            initialMode = ReceiptMode.ACTUAL,
            paymentMethod = "Cash",
            paidAmountText = "47",
            lines = listOf(
                GoodsReceiptLineDraft(
                    lineId = "l1",
                    rawName = "Green Leaf",
                    qty = 1,
                    actualUnitPrice = 20L,
                    sellPrice = 100L,
                    stagingSellPrice = 100L
                ),
                GoodsReceiptLineDraft(
                    lineId = "l2",
                    rawName = "Strawberry Jam",
                    qty = 1,
                    actualUnitPrice = 27L,
                    sellPrice = 11_000L,
                    stagingSellPrice = 11_000L
                )
            ),
            reportedReceiptTotal = 47L
        )

        assertTrue(draft.hasSuspiciousSmallBuyPrices)
        assertEquals(2, draft.suspiciousSmallPriceLineCount)

        val fixed = draft.multiplySuspiciousSmallPricesByThousand()
        assertFalse(fixed.hasSuspiciousSmallBuyPrices)
        assertEquals(20_000L, fixed.lines[0].actualUnitPrice)
        assertEquals(100_000L, fixed.lines[0].effectiveSellPrice)
        assertEquals(27_000L, fixed.lines[1].actualUnitPrice)
        // Harga jual lama (11.000) < harga beli baru (27.000) sehingga otomatis dinaikkan +15% aman
        assertEquals(31_100L, fixed.lines[1].effectiveSellPrice)
        assertEquals(47_000L, fixed.reportedReceiptTotal)
        assertEquals("47000", fixed.paidAmountText)
    }
}
