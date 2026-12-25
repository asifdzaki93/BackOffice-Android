package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.BackOfficeRepository
import com.example.data.LocalDraftCodec
import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.SupplierEntity
import com.example.data.ai.AiAmbiguousLineQuery
import com.example.data.ai.AiCandidateOption
import com.example.data.ai.AiProviderConfig
import com.example.data.ai.DuplicateInvoiceAlert
import com.example.data.ai.GoodsReceiptDraft
import com.example.data.ai.GoodsReceiptLineDraft
import com.example.data.ai.GoodsReceiptSource
import com.example.data.ai.MatchStatus
import com.example.data.ai.ParsedReceiptHeader
import com.example.data.ai.ParsedReceiptItem
import com.example.data.ai.ParsedReceiptResult
import com.example.data.ai.ReceiptImageHelper
import com.example.data.ai.ReceiptMasterMatcher
import com.example.data.ai.ReceiptMode
import com.example.data.ai.ReceiptMultiPageMerger
import com.example.data.ai.ReceiptPageEntry
import com.example.data.ai.ReceiptPageStatus
import com.example.data.ai.ReceiptParseOutcome
import com.example.data.ai.StagingSupplierDraft
import com.example.data.ai.SumopodReceiptParserClient
import com.example.data.api.KasirApiClient
import com.example.ui.screens.DirectReceiptAiWizardScreen
import com.example.ui.theme.BackOfficeTheme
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class DirectReceiptMultiPageTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        )
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `normalizeIsoDate parses Indonesian months and 2-digit years`() {
        assertEquals("2026-12-24", SumopodReceiptParserClient.normalizeIsoDate("24 Des 2026"))
        assertEquals("2026-08-10", SumopodReceiptParserClient.normalizeIsoDate("10 Agu 26"))
        assertEquals("2026-12-24", SumopodReceiptParserClient.normalizeIsoDate("24/12/26"))
        assertEquals("2026-05-03", SumopodReceiptParserClient.normalizeIsoDate("3 Mei 2026"))
        assertEquals("2026-01-15", SumopodReceiptParserClient.normalizeIsoDate("2026/01/15"))
    }

    @Test
    fun `parseReceiptJson handles shorthand money, bonus zero lines, line discount, and math mismatch`() {
        val raw = """
            {
              "supplier_name": "Toko Grosir Sejahtera",
              "invoice_number": "INV-88",
              "invoice_date": "24 Des 2026",
              "total": "Rp 75rb",
              "confidence": 0.92,
              "items": [
                {
                  "raw_name": "Kopi Kapal Api 165g",
                  "qty": 2,
                  "unit": "PCS",
                  "unit_price": "20rb",
                  "line_discount": "2.000",
                  "line_total": 38000
                },
                {
                  "raw_name": "BONUS Gelas Promosi",
                  "qty": 1,
                  "unit": "PCS",
                  "unit_price": 0,
                  "line_total": 0,
                  "is_bonus_free": true
                },
                {
                  "raw_name": "Gula Pasir 1kg",
                  "qty": 3,
                  "unit": "PCS",
                  "unit_price": 15000,
                  "line_total": 37000
                }
              ]
            }
        """.trimIndent()

        val outcome = SumopodReceiptParserClient.parseReceiptJson(raw)
        assertTrue(outcome is ReceiptParseOutcome.Success)
        val parsed = (outcome as ReceiptParseOutcome.Success).result
        assertEquals("2026-12-24", parsed.header.invoiceDateIso)
        assertEquals(75000L, parsed.header.total)

        val kopi = parsed.items[0]
        assertEquals(20000L, kopi.resolvedUnitPrice)
        assertEquals(2000L, kopi.lineDiscount)
        assertEquals(38000L, kopi.resolvedLineTotal)
        assertFalse(kopi.lineMathMismatch)
        assertTrue(kopi.lineWarnings.contains("Diskon baris"))

        val bonus = parsed.items[1]
        assertTrue(bonus.isBonusFree)
        assertEquals(0L, bonus.resolvedUnitPrice)
        assertEquals(0L, bonus.resolvedLineTotal)
        assertTrue(bonus.lineWarnings.contains("Barang bonus"))

        val gula = parsed.items[2]
        assertTrue(gula.lineMathMismatch)
        assertTrue(gula.lineWarnings.contains("Hitung baris selisih"))
    }

    @Test
    fun `mergePages keeps header from page 1, footer total from last page, and deduplicates overlap`() {
        val page1 = ParsedReceiptResult(
            header = ParsedReceiptHeader(
                supplierName = "PT Sumber Makmur",
                invoiceNumber = "FK-2026-009",
                invoiceDateIso = "2026-12-24",
                confidence = 0.9
            ),
            items = listOf(
                ParsedReceiptItem("Indomie Goreng", qty = 10.0, unit = "PCS", unitPrice = 3000L, lineTotal = 30000L),
                ParsedReceiptItem("Teh Botol Sosro 450ml", qty = 5.0, unit = "BTL", unitPrice = 4000L, lineTotal = 20000L),
                ParsedReceiptItem("Gula Gulaku 1kg", qty = 2.0, unit = "PCS", unitPrice = 17000L, lineTotal = 34000L)
            )
        )
        val page2 = ParsedReceiptResult(
            header = ParsedReceiptHeader(
                supplierName = "",
                invoiceNumber = "",
                invoiceDateIso = "",
                total = 114000L,
                confidence = 0.88
            ),
            items = listOf(
                // Overlap dengan 2 baris akhir halaman 1
                ParsedReceiptItem("Teh Botol Sosro 450ml", qty = 5.0, unit = "BTL", unitPrice = 4000L, lineTotal = 20000L),
                ParsedReceiptItem("Gula Gulaku 1kg", qty = 2.0, unit = "PCS", unitPrice = 17000L, lineTotal = 34000L),
                ParsedReceiptItem("Minyak Bimoli 2L", qty = 1.0, unit = "BTL", unitPrice = 30000L, lineTotal = 30000L)
            )
        )

        val merged = ReceiptMultiPageMerger.mergePages(listOf(page1, page2))
        assertEquals("PT Sumber Makmur", merged.header.supplierName)
        assertEquals("FK-2026-009", merged.header.invoiceNumber)
        assertEquals(114000L, merged.header.total)
        assertEquals(4, merged.items.size)
        assertEquals(
            listOf("Indomie Goreng", "Teh Botol Sosro 450ml", "Gula Gulaku 1kg", "Minyak Bimoli 2L"),
            merged.items.map { it.rawName }
        )
        assertTrue(merged.warnings.any { it.contains("otomatis digabung") })
    }

    @Test
    fun `ReceiptImageHelper uses taller target height for long thermal receipts`() {
        val (tallW, tallH) = ReceiptImageHelper.computeAdaptiveTargetSize(1200, 3600)
        assertTrue("Expected tall height > 1280, got $tallH", tallH > 1280)
        assertTrue("Expected tall height <= 1800, got $tallH", tallH <= 1800)
        assertTrue("Expected tall width <= 1080, got $tallW", tallW <= 1080)

        val (normW, normH) = ReceiptImageHelper.computeAdaptiveTargetSize(2400, 3200)
        assertTrue(maxOf(normW, normH) <= 1280)
    }

    @Test
    fun `ReceiptMasterMatcher never auto-matches conflicting sizes or units`() {
        val catalog = listOf(
            MasterItemEntity(
                id = "B001", sku = "8990001", name = "Gula Pasir Gulaku 1kg",
                unit = "PCS", category = "Sembako", price = 18000L, cost = 15000L, stock = 10
            ),
            MasterItemEntity(
                id = "B002", sku = "8990002", name = "Indomie Goreng 85g",
                unit = "PCS", category = "Mie", price = 3500L, cost = 2900L, stock = 40
            )
        )

        // Size conflict: 500g vs 1kg
        val sizeMismatch = ReceiptMasterMatcher.matchItem(
            rawItemName = "Gula Pasir Gulaku 500g",
            catalogItems = catalog,
            barcodeHint = "8990001",
            unitHint = "PCS"
        )
        assertEquals(MatchStatus.AMBIGUOUS, sizeMismatch.status)
        assertEquals("Beda ukuran", sizeMismatch.reason)

        // Unit conflict: DUS vs PCS
        val unitMismatch = ReceiptMasterMatcher.matchItem(
            rawItemName = "Indomie Goreng 85g",
            catalogItems = catalog,
            barcodeHint = "8990002",
            unitHint = "DUS"
        )
        assertEquals(MatchStatus.AMBIGUOUS, unitMismatch.status)
        assertEquals("Beda satuan", unitMismatch.reason)

        // Exact match without conflicts -> MATCHED with barcode reason
        val goodMatch = ReceiptMasterMatcher.matchItem(
            rawItemName = "Indomie Goreng 85g",
            catalogItems = catalog,
            barcodeHint = "8990002",
            unitHint = "PCS"
        )
        assertEquals(MatchStatus.MATCHED, goodMatch.status)
        assertEquals("Cocok barcode", goodMatch.reason)
    }

    @Test
    fun `detectDuplicateInvoice catches exact invoice number and supplier date total signature`() {
        val existing = listOf(
            PurchaseOrderEntity(
                poNumber = "PO-2026-101",
                supplier = "PT Sumber Makmur",
                warehouse = "Toko",
                eta = "2026-12-24",
                dateIso = "2026-12-24",
                notes = "Ref Faktur: INV-7788",
                total = 250000L,
                status = "Diterima"
            )
        )

        val byNo = ReceiptMultiPageMerger.detectDuplicateInvoice(
            invoiceNumber = "inv 7788",
            invoiceDateIso = "2026-12-20",
            supplierName = "Supplier Lain",
            total = 10000L,
            existingOrders = existing
        )
        assertNotNull(byNo)
        assertEquals("PO-2026-101", byNo?.poNumber)

        val bySig = ReceiptMultiPageMerger.detectDuplicateInvoice(
            invoiceNumber = "",
            invoiceDateIso = "2026-12-24",
            supplierName = "Sumber Makmur",
            total = 250500L,
            existingOrders = existing
        )
        assertNotNull(bySig)
        assertTrue(bySig?.reason?.contains("mirip") == true)

        val noMatch = ReceiptMultiPageMerger.detectDuplicateInvoice(
            invoiceNumber = "INV-9999",
            invoiceDateIso = "2026-12-25",
            supplierName = "CV Berkah",
            total = 99000L,
            existingOrders = existing
        )
        assertNull(noMatch)
    }

    @Test
    fun `reconcileAmbiguousItemsWithAi batches more than 8 items in chunks of 10`() = runBlocking {
        val callCount = AtomicInteger(0)
        val mockHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                callCount.incrementAndGet()
                val json = """
                    {
                      "choices": [{
                        "message": {
                          "content": "{\"decisions\":[]}"
                        }
                      }]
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
        val queries = (0 until 13).map { idx ->
            AiAmbiguousLineQuery(
                lineIndex = idx,
                rawName = "Barang $idx",
                cleanName = "Barang $idx",
                unit = "PCS",
                unitPrice = 10000L,
                candidates = listOf(AiCandidateOption(code = "B$idx", name = "Barang $idx"))
            )
        }
        client.reconcileAmbiguousItemsWithAi(
            config = AiProviderConfig(baseUrl = "https://ai.sumopod.com", apiKey = "sk-test-123"),
            queries = queries
        )
        assertEquals(2, callCount.get())
    }

    @Test
    fun `LocalDraftCodec round-trips multi-page entries, duplicate alert, and line flags`() {
        val original = GoodsReceiptDraft(
            draftId = "grn_mp_1",
            source = GoodsReceiptSource.DIRECT_RECEIPT_AI,
            initialMode = ReceiptMode.ACTUAL,
            invoiceNumber = "FK-100",
            invoiceDateIso = "2026-12-24",
            supplier = StagingSupplierDraft(
                matchStatus = MatchStatus.MATCHED,
                matchedSupplierId = "S01",
                matchedSupplierName = "PT Maju"
            ),
            lines = listOf(
                GoodsReceiptLineDraft(
                    lineId = "l1",
                    rawName = "Gula 500g",
                    matchStatus = MatchStatus.AMBIGUOUS,
                    qty = 2,
                    actualUnitPrice = 9000L,
                    matchReason = "Beda ukuran",
                    lineFlags = listOf("Beda ukuran", "Harga naik +12%"),
                    isBonusFree = false,
                    lineDiscount = 500L,
                    pageIndex = 1
                )
            ),
            scannedPages = listOf(
                ReceiptPageEntry(0, "content://p1", ReceiptPageStatus.DONE, itemCount = 3),
                ReceiptPageEntry(1, "content://p2", ReceiptPageStatus.FAILED, errorMsg = "Buram")
            ),
            duplicateInvoiceAlert = DuplicateInvoiceAlert("FK-100", "2026-12-24", "PT Maju", 18000L, "Nomor faktur sama")
        )
        val encoded = LocalDraftCodec.encodeGoodsReceiptDraft(original)
        val decoded = LocalDraftCodec.decodeGoodsReceiptDraft(encoded)
        assertNotNull(decoded)
        assertEquals(2, decoded!!.scannedPages.size)
        assertEquals(ReceiptPageStatus.FAILED, decoded.scannedPages[1].status)
        assertEquals("FK-100", decoded.duplicateInvoiceAlert?.poNumber)
        assertEquals("Beda ukuran", decoded.lines[0].matchReason)
        assertEquals(listOf("Beda ukuran", "Harga naik +12%"), decoded.lines[0].lineFlags)
        assertEquals(500L, decoded.lines[0].lineDiscount)
        assertEquals(1, decoded.lines[0].pageIndex)
    }

    @Test
    fun `buildGoodsReceiptDraftFromParsedReceipt rejects AI force-match with conflicting size`() = runBlocking {
        val mockHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val content = """{"decisions":[{"line_index":0,"matched_code":"B001","confidence":0.95,"reason":"Mirip"}]}"""
                val body = """{"choices":[{"message":{"content":${org.json.JSONObject.quote(content)}}}]}"""
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
        val repo = BackOfficeRepository(
            dao = db.backOfficeDao(),
            apiClient = KasirApiClient(),
            sumopodClient = SumopodReceiptParserClient(httpClient = mockHttp)
        )
        val catalog = listOf(
            MasterItemEntity(
                id = "B001", sku = "8990001", name = "Gula Pasir Gulaku 1kg",
                unit = "PCS", category = "Sembako", price = 18000L, cost = 15000L, stock = 5
            )
        )
        val parsed = ParsedReceiptResult(
            header = ParsedReceiptHeader(supplierName = "PT Baru", invoiceNumber = "FK-1", total = 18000L, confidence = 0.9),
            items = listOf(
                ParsedReceiptItem("Gula Pasir Gulaku 500g", qty = 2.0, unit = "PCS", unitPrice = 9000L, lineTotal = 18000L)
            )
        )
        val draft = repo.buildGoodsReceiptDraftFromParsedReceipt(
            parsed = parsed,
            catalogItems = catalog,
            suppliers = listOf(SupplierEntity("S01", "PT Baru", contact = "0811", terms = "Cash")),
            aiConfig = AiProviderConfig(baseUrl = "https://ai.sumopod.com", apiKey = "sk-test-guard")
        )
        assertEquals(MatchStatus.AMBIGUOUS, draft.lines[0].matchStatus)
        assertNull(draft.lines[0].matchedItemId)
        assertEquals("Beda ukuran", draft.lines[0].matchReason)
    }

    @Test
    fun `wizard keeps all 5 sequential steps, hides technical jargon, shows page queue, duplicate alert, and reason chips`() {
        val sampleDraft = GoodsReceiptDraft(
            draftId = "wiz_mp_test",
            source = GoodsReceiptSource.DIRECT_RECEIPT_AI,
            initialMode = ReceiptMode.ACTUAL,
            invoiceNumber = "INV-DUP-1",
            invoiceDateIso = "2026-12-24",
            supplier = StagingSupplierDraft(
                matchStatus = MatchStatus.MATCHED,
                matchedSupplierId = "S01",
                matchedSupplierName = "PT Sumber Makmur"
            ),
            lines = listOf(
                GoodsReceiptLineDraft(
                    lineId = "l1",
                    rawName = "Gula 500g",
                    matchStatus = MatchStatus.AMBIGUOUS,
                    qty = 2,
                    actualUnitPrice = 9000L,
                    previousBuyPrice = 7500L,
                    matchReason = "Beda ukuran",
                    lineFlags = listOf("Beda ukuran", "Harga naik +20%")
                )
            ),
            scannedPages = listOf(
                ReceiptPageEntry(0, "content://p1", ReceiptPageStatus.DONE, itemCount = 1),
                ReceiptPageEntry(1, "content://p2", ReceiptPageStatus.FAILED, errorMsg = "Gagal")
            ),
            duplicateInvoiceAlert = DuplicateInvoiceAlert("INV-DUP-1", "2026-12-24", "PT Sumber Makmur", 18000L, "Nomor faktur sama sudah pernah tercatat")
        )

        composeRule.setContent {
            BackOfficeTheme {
                DirectReceiptAiWizardScreen(
                    draft = sampleDraft,
                    catalogItems = emptyList(),
                    suppliers = listOf(SupplierEntity("S01", "PT Sumber Makmur", contact = "0811", terms = "Cash")),
                    warehouseOptions = listOf("Gudang Utama"),
                    aiBaseUrl = "https://ai.sumopod.com",
                    aiApiKey = "sk-test-key",
                    aiApiKeyOverride = "sk-test-key",
                    aiKeyFromSecrets = false,
                    aiModel = "gpt-4o-mini",
                    isAiScanning = false,
                    aiStatusBanner = null,
                    aiNeedsConfig = false,
                    isBusy = false,
                    submitStepLabel = null,
                    submitError = null,
                    onDraftChange = {},
                    onScanReceiptUri = { _, _ -> },
                    onSaveAiConfig = { _, _, _ -> },
                    onDismissAiBanner = {},
                    onRequestExit = {},
                    onSaveDraftAndExit = null,
                    onSubmit = {}
                )
            }
        }

        // All 5 sequential steps exist
        composeRule.onNodeWithTag("direct_receipt_step_1").assertIsDisplayed()
        composeRule.onNodeWithTag("direct_receipt_step_2").assertIsDisplayed()
        composeRule.onNodeWithTag("direct_receipt_step_3").assertIsDisplayed()
        composeRule.onNodeWithTag("direct_receipt_step_4").assertIsDisplayed()
        composeRule.onNodeWithTag("direct_receipt_step_5").assertIsDisplayed()

        // Step 3 (initial when draft has lines) shows reason chip and append-page buttons
        composeRule.onNodeWithText("Beda ukuran").assertIsDisplayed()
        composeRule.onNodeWithTag("direct_receipt_append_page_btn").assertIsDisplayed()

        // Step 1 shows multi-page queue with retry button and no technical jargon
        composeRule.onNodeWithTag("direct_receipt_step_1").performClick()
        composeRule.onNodeWithTag("direct_receipt_pages_queue").assertIsDisplayed()
        composeRule.onNodeWithTag("direct_receipt_retry_page_1").assertIsDisplayed()
        composeRule.onNodeWithText("Override Lokal", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("OCR ", substring = true).assertDoesNotExist()

        // Step 2 shows duplicate invoice warning
        composeRule.onNodeWithTag("direct_receipt_step_2").performClick()
        composeRule.onNodeWithTag("duplicate_invoice_warning_step2").assertIsDisplayed()

        // Step 4 shows duplicate invoice warning
        composeRule.onNodeWithTag("direct_receipt_step_4").performClick()
        composeRule.onNodeWithTag("duplicate_invoice_warning_step4").assertIsDisplayed()
    }
}
