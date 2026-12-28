package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.data.DraftBannerSummary
import com.example.data.LocalDraftCodec
import com.example.data.MasterDraftKind
import com.example.data.MasterDraftPayload
import com.example.data.MasterItemEntity
import com.example.data.SupplierEntity
import com.example.data.ai.GoodsReceiptDraft
import com.example.data.ai.GoodsReceiptLineDraft
import com.example.data.ai.GoodsReceiptSource
import com.example.data.ai.MatchStatus
import com.example.data.ai.ReceiptMode
import com.example.data.ai.StagingSupplierDraft
import com.example.data.api.ApiResult
import com.example.ui.ActivePurchaseDraftSession
import com.example.ui.components.DraftResumeBanner
import com.example.ui.components.UnsavedChangesDialog
import com.example.ui.components.isPurchaseMultiUnit
import com.example.ui.screens.DirectReceiptAiWizardScreen
import com.example.ui.screens.StockOpnameScreen
import com.example.ui.theme.BackOfficeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HybridNavigationAndDraftTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun masterDraftCodec_roundTripAndSummary() {
        val original = MasterDraftPayload(
            kind = MasterDraftKind.ITEM,
            editingId = null,
            code = "BRG-101",
            name = "Kopi Arabika Toraja 250g",
            subtitle = "Minuman"
        )
        val raw = LocalDraftCodec.encodeMasterDraft(original)
        val decoded = LocalDraftCodec.decodeMasterDraft(raw)
        assertNotNull(decoded)
        assertEquals(MasterDraftKind.ITEM, decoded?.kind)
        assertEquals("BRG-101", decoded?.code)
        assertEquals("Kopi Arabika Toraja 250g", decoded?.name)

        val summary = LocalDraftCodec.summarizeMasterDraft(raw)
        assertNotNull(summary)
        assertEquals("Lanjutkan Draf Tambah Barang", summary?.title)
        assertTrue(summary!!.subtitle.contains("Kopi Arabika Toraja 250g"))
    }

    @Test
    fun purchaseDraftCodec_roundTripWithLineNotesAndSummary() {
        val session = ActivePurchaseDraftSession(
            receiveImmediately = false,
            supplier = "PT Sumber Makmur",
            warehouse = "Gudang Utama",
            paymentMethod = "Tempo 14 Hari",
            notes = "Pengiriman pagi",
            draftLines = mapOf("Gula Pasir 1kg" to 12, "Minyak Goreng 2L" to 6),
            lineUnits = mapOf("Minyak Goreng 2L" to "dus"),
            linePrices = mapOf("Minyak Goreng 2L" to 340_000L)
        )
        val lineNotes = mapOf("Gula Pasir 1kg" to "Kemasan karton utuh")
        val raw = LocalDraftCodec.encodePurchaseDraft(session, lineNotes)
        val decoded = LocalDraftCodec.decodePurchaseDraft(raw)
        assertNotNull(decoded)
        assertEquals("PT Sumber Makmur", decoded?.first?.supplier)
        assertEquals(12, decoded?.first?.draftLines?.get("Gula Pasir 1kg"))
        assertEquals("dus", decoded?.first?.lineUnits?.get("Minyak Goreng 2L"))
        assertEquals(340_000L, decoded?.first?.linePrices?.get("Minyak Goreng 2L"))
        assertEquals("Kemasan karton utuh", decoded?.second?.get("Gula Pasir 1kg"))
        assertTrue(isPurchaseMultiUnit("dus", "pcs"))
        assertFalse(isPurchaseMultiUnit("pcs", "pcs"))

        val summary = LocalDraftCodec.summarizePurchaseDraft(raw)
        assertNotNull(summary)
        assertEquals("Lanjutkan Draf Pesanan PO", summary?.title)
        assertEquals(2, summary?.itemCount)
    }

    @Test
    fun goodsReceiptDraftCodec_roundTripAndSummary() {
        val draft = GoodsReceiptDraft(
            draftId = "GRN-001",
            source = GoodsReceiptSource.DIRECT_RECEIPT_AI,
            initialMode = ReceiptMode.ACTUAL,
            warehouse = "Gudang Utama",
            invoiceNumber = "INV-998",
            supplier = StagingSupplierDraft(
                matchStatus = MatchStatus.MATCHED,
                matchedSupplierId = "S001",
                matchedSupplierName = "CV Pangan Jaya"
            ),
            lines = listOf(
                GoodsReceiptLineDraft(
                    lineId = "l1",
                    rawName = "Susu UHT 1L",
                    matchStatus = MatchStatus.MATCHED,
                    matchedItemId = "BRG-10",
                    matchedItemName = "Susu UHT Full Cream 1L",
                    qty = 10,
                    actualUnitPrice = 18_500L
                )
            )
        )
        val raw = LocalDraftCodec.encodeGoodsReceiptDraft(draft)
        val decoded = LocalDraftCodec.decodeGoodsReceiptDraft(raw)
        assertNotNull(decoded)
        assertEquals("INV-998", decoded?.invoiceNumber)
        assertEquals(1, decoded?.lines?.size)
        assertEquals(18_500L, decoded?.lines?.first()?.actualUnitPrice)

        val summary = LocalDraftCodec.summarizeGoodsReceiptDraft(raw)
        assertNotNull(summary)
        assertTrue(summary!!.title.contains("Beli Langsung AI"))
        assertEquals(1, summary.itemCount)
        assertNull(LocalDraftCodec.summarizeStockOpnameDraft(""))
    }

    @Test
    fun draftResumeBanner_triggersResumeAndDiscardCallbacks() {
        var resumed = false
        var discarded = false
        composeRule.setContent {
            BackOfficeTheme {
                DraftResumeBanner(
                    summary = DraftBannerSummary(
                        title = "Lanjutkan Draf Pesanan PO",
                        subtitle = "PT Sumber Makmur • 3 item",
                        itemCount = 3
                    ),
                    onResume = { resumed = true },
                    onDiscard = { discarded = true },
                    tagPrefix = "test_banner"
                )
            }
        }

        composeRule.onNodeWithTag("test_banner_card").assertIsDisplayed()
        composeRule.onNodeWithTag("test_banner_resume_button").performClick()
        assertTrue(resumed)
        composeRule.onNodeWithTag("test_banner_discard_button").performClick()
        assertTrue(discarded)
    }

    @Test
    fun unsavedChangesDialog_exposesAllThreeActions() {
        var saved = false
        var discarded = false
        var dismissed = false
        composeRule.setContent {
            BackOfficeTheme {
                UnsavedChangesDialog(
                    onSaveDraftAndExit = { saved = true },
                    onDiscardAndExit = { discarded = true },
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeRule.onNodeWithTag("unsaved_dialog_save_draft_button").performClick()
        assertTrue(saved)
        composeRule.onNodeWithTag("unsaved_dialog_discard_button").performClick()
        assertTrue(discarded)
        composeRule.onNodeWithTag("unsaved_dialog_continue_button").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun stockOpnameScreen_persistsNoteAndGuardsExitWhenItemsCounted() {
        val sampleItems = listOf(
            MasterItemEntity(
                id = "COF-250",
                sku = "COF-250-TRJ",
                name = "Kopi Arabika Toraja 250g",
                category = "Minuman",
                unit = "pcs",
                rack = "A-02",
                cost = 35_000L,
                stock = 24,
                price = 52_000L
            )
        )
        var latestDraftJson = ""
        var backCalled = false

        composeRule.setContent {
            BackOfficeTheme {
                StockOpnameScreen(
                    items = sampleItems,
                    savedDraftJson = "",
                    isSubmitting = false,
                    onSaveDraftJson = { latestDraftJson = it },
                    onScanLookup = { ApiResult.NetworkError("offline") },
                    onSubmitBatch = { _, _, _, done -> done() },
                    onNotify = { _, _ -> },
                    onBack = { backCalled = true }
                )
            }
        }

        // 1. Increment count via compact stepper -> draft auto-saved
        composeRule.onNodeWithTag("so_inc_btn_COF-250").performClick()
        composeRule.waitForIdle()
        assertTrue(latestDraftJson.contains("COF-250"))

        // 2. Open Catatan micro-sheet -> save note -> persisted in draft JSON
        composeRule.onNodeWithTag("so_note_btn_COF-250").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("line_note_input"))
        ).performTextInput("Kemasan penyok")
        composeRule.onNodeWithTag("line_note_save_button").performClick()
        composeRule.waitForIdle()
        assertTrue(latestDraftJson.contains("Kemasan penyok"))
        composeRule.onNodeWithText("Catatan: Kemasan penyok").performScrollTo().assertIsDisplayed()

        // 3. Tap back on top bar -> UnsavedChangesDialog appears (does NOT immediately exit)
        composeRule.onNodeWithTag("editor_topbar_back_button").performClick()
        composeRule.waitForIdle()
        assertFalse(backCalled)
        composeRule.onNodeWithTag("unsaved_dialog_save_draft_button").assertIsDisplayed()

        // 4. Confirm Save Draft & Exit -> invokes onBack and keeps draft JSON intact
        composeRule.onNodeWithTag("unsaved_dialog_save_draft_button").performClick()
        composeRule.waitForIdle()
        assertTrue(backCalled)
        assertTrue(latestDraftJson.contains("COF-250"))
    }

    @Test
    fun directReceiptAiWizard_navigates4StepsReconcilesItemAndSubmits() {
        val catalog = listOf(
            MasterItemEntity(
                id = "BRG-01",
                sku = "GULA-1KG",
                name = "Gula Pasir 1kg",
                category = "Sembako",
                unit = "pcs",
                cost = 14_500L,
                stock = 20,
                price = 17_000L
            )
        )
        val suppliers = listOf(
            SupplierEntity(
                id = "SUP-01",
                name = "PT Sumber Makmur",
                contact = "08123456789",
                terms = "Tunai"
            )
        )
        var draftState by mutableStateOf(
            GoodsReceiptDraft(
                draftId = "AI-WIZ-1",
                source = GoodsReceiptSource.DIRECT_RECEIPT_AI,
                initialMode = ReceiptMode.ACTUAL,
                warehouse = "Gudang Utama",
                paymentMethod = "Tunai",
                lines = listOf(
                    GoodsReceiptLineDraft(
                        lineId = "l1",
                        rawName = "GULA PASIR 1KG",
                        matchStatus = MatchStatus.AMBIGUOUS,
                        candidates = catalog,
                        qty = 2,
                        actualUnitPrice = 14_500L
                    )
                )
            )
        )
        var submittedDraft: GoodsReceiptDraft? = null

        composeRule.setContent {
            BackOfficeTheme {
                DirectReceiptAiWizardScreen(
                    draft = draftState,
                    catalogItems = catalog,
                    suppliers = suppliers,
                    warehouseOptions = listOf("Gudang Utama"),
                    aiBaseUrl = "https://ai.sumopod.com/v1",
                    aiApiKey = "sk-test-1234",
                    aiApiKeyOverride = "",
                    aiKeyFromSecrets = true,
                    aiModel = "gpt-4o-mini",
                    isAiScanning = false,
                    aiStatusBanner = null,
                    aiNeedsConfig = false,
                    isBusy = false,
                    submitStepLabel = null,
                    submitError = null,
                    onDraftChange = { draftState = it },
                    onScanReceiptUri = { _, _ -> },
                    onSaveAiConfig = { _, _, _ -> },
                    onDismissAiBanner = {},
                    onRequestExit = {},
                    onSaveDraftAndExit = {},
                    onSubmit = { submittedDraft = it }
                )
            }
        }

        // Starts at Step 3 (Cek Item) because draft already contains lines
        composeRule.onNodeWithTag("direct_receipt_step3_items").assertIsDisplayed()

        // Scroll item row into viewport (Robolectric default 470dp height) -> tap badge -> opens reconcile micro-drawer
        composeRule.onNodeWithTag("direct_receipt_item_row_l1").performScrollTo()
        composeRule.onNodeWithTag("direct_receipt_item_badge_0").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("direct_receipt_reconcile_drawer").assertIsDisplayed()
        composeRule.onNodeWithTag("reconcile_mode_match").assertIsDisplayed()
        composeRule.onNodeWithText("Gula Pasir 1kg").performClick()
        composeRule.onNodeWithTag("reconcile_apply_button").performClick()
        composeRule.waitForIdle()
        assertEquals(MatchStatus.MATCHED, draftState.lines.first().matchStatus)
        assertEquals("BRG-01", draftState.lines.first().matchedItemId)

        // Increment qty via compact stepper (2 -> 3)
        composeRule.onNodeWithTag("direct_receipt_inc_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(3, draftState.lines.first().qty)

        // Jump to Step 2 (Pemasok) via stepper bar -> select supplier -> Next to Step 3 -> Next to Step 4
        composeRule.onNodeWithTag("direct_receipt_step_2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("direct_receipt_step2_supplier")
            .performScrollToNode(hasTestTag("direct_receipt_supplier_row_SUP-01"))
        composeRule.onNodeWithTag("direct_receipt_supplier_row_SUP-01").performClick()
        composeRule.waitForIdle()
        assertEquals("SUP-01", draftState.supplier.matchedSupplierId)

        composeRule.onNodeWithTag("direct_receipt_next_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("direct_receipt_step3_items").assertIsDisplayed()

        composeRule.onNodeWithTag("direct_receipt_next_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("direct_receipt_step4_review").assertIsDisplayed()

        // Step 4 (Faktur) -> Step 5 (Penyesuaian Harga Jual)
        composeRule.onNodeWithTag("direct_receipt_next_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("direct_receipt_step5_pricing").assertIsDisplayed()

        // Apply +20% bulk margin on Step 5 and submit
        composeRule.onNodeWithTag("pricing_bulk_margin_20").performClick()
        composeRule.waitForIdle()
        assertTrue(draftState.lines.first().effectiveSellPrice > 14_500L)

        // Final Submit on Step 5
        composeRule.onNodeWithTag("goods_receipt_submit_button").performClick()
        composeRule.waitForIdle()
        assertNotNull(submittedDraft)
        assertEquals(3, submittedDraft?.lines?.first()?.qty)
        assertEquals("SUP-01", submittedDraft?.supplier?.matchedSupplierId)
        assertTrue((submittedDraft?.lines?.first()?.effectiveSellPrice ?: 0L) > 14_500L)
    }
}
