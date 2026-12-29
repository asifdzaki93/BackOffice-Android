package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.MasterItemEntity
import com.example.data.SupplierEntity
import com.example.data.ai.GoodsReceiptDraft
import com.example.data.ai.GoodsReceiptLineDraft
import com.example.data.ai.GoodsReceiptSource
import com.example.data.ai.MatchStatus
import com.example.data.ai.ReceiptMode
import com.example.data.ai.StagingSupplierDraft
import com.example.data.ai.mergeCatalogSelectionIntoDraft
import com.example.ui.components.AddPurchaseActionSheet
import com.example.ui.components.GoodsReceiptSheet
import com.example.ui.screens.PurchaseCartScreen
import com.example.ui.theme.BackOfficeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class PurchasingFlowReplanTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val itemA = MasterItemEntity(
        id = "BRG-A",
        sku = "SKU-A",
        name = "Beras Ramos 5kg",
        category = "Sembako",
        stock = 10,
        price = 75_000L,
        cost = 60_000L,
        supplier = "PT Berkah",
        unit = "SAK"
    )
    private val itemB = MasterItemEntity(
        id = "BRG-B",
        sku = "SKU-B",
        name = "Minyak Goreng 2L",
        category = "Sembako",
        stock = 5,
        price = 38_000L,
        cost = 32_000L,
        supplier = "PT Berkah",
        unit = "PCH"
    )
    private val itemC = MasterItemEntity(
        id = "BRG-C",
        sku = "SKU-C",
        name = "Gula Pasir 1kg",
        category = "Sembako",
        stock = 20,
        price = 19_000L,
        cost = 15_000L,
        supplier = "CV Sentosa",
        unit = "BKS"
    )
    private val suppliers = listOf(
        SupplierEntity(id = "SUP-1", name = "PT Berkah", contact = "-", city = "Malang", terms = "Tunai"),
        SupplierEntity(id = "SUP-2", name = "CV Sentosa", contact = "-", city = "Surabaya", terms = "Tempo 14 Hari")
    )

    @Test
    fun mergeCatalogSelectionIntoDraft_preservesEditedPricesDiscountsAndFreeTextLines() {
        val existingDraft = GoodsReceiptDraft(
            draftId = "draft-03",
            source = GoodsReceiptSource.DIRECT_MANUAL,
            initialMode = ReceiptMode.ACTUAL,
            warehouse = "Gudang Utama",
            paymentMethod = "Tempo 14 Hari",
            discount = 5_000L,
            notes = "Nota manual",
            supplier = StagingSupplierDraft(
                matchStatus = MatchStatus.MATCHED,
                matchedSupplierId = "SUP-1",
                matchedSupplierName = "PT Berkah",
                stagingName = "PT Berkah"
            ),
            lines = listOf(
                GoodsReceiptLineDraft(
                    lineId = "line-a",
                    rawName = itemA.name,
                    matchStatus = MatchStatus.MATCHED,
                    matchedItemId = itemA.id,
                    matchedItemName = itemA.name,
                    qty = 2,
                    actualUnitPrice = 62_500L, // already edited by admin
                    lineDiscount = 3_000L,
                    sellPrice = 77_000L
                ),
                GoodsReceiptLineDraft(
                    lineId = "line-b",
                    rawName = itemB.name,
                    matchStatus = MatchStatus.MATCHED,
                    matchedItemId = itemB.id,
                    matchedItemName = itemB.name,
                    qty = 1,
                    actualUnitPrice = 32_000L
                ),
                GoodsReceiptLineDraft(
                    lineId = "line-free",
                    rawName = "Kardus Tambahan",
                    matchStatus = MatchStatus.NEW,
                    matchedItemId = null,
                    createNewMaster = true,
                    qty = 1,
                    actualUnitPrice = 5_000L
                )
            )
        )

        // User reopens 04: keeps A (qty updated 2 -> 4), removes B, adds C (qty 3)
        val merged = mergeCatalogSelectionIntoDraft(
            draft = existingDraft,
            selectedItems = listOf(itemA to 4, itemC to 3),
            preferredSupplier = "CV Sentosa",
            suppliers = suppliers,
            priceOverrides = mapOf(itemC.id to 14_500L)
        )

        // Keeps existing supplier & header metadata
        assertEquals("SUP-1", merged.supplier.matchedSupplierId)
        assertEquals("Gudang Utama", merged.warehouse)
        assertEquals("Tempo 14 Hari", merged.paymentMethod)
        assertEquals(5_000L, merged.discount)
        assertEquals("Nota manual", merged.notes)

        // Lines: A (kept + edited price/discount + qty 4), free text (kept), C (added with override price)
        assertEquals(3, merged.lines.size)
        val mergedA = merged.lines.first { it.matchedItemId == itemA.id }
        assertEquals(4, mergedA.qty)
        assertEquals(62_500L, mergedA.actualUnitPrice)
        assertEquals(3_000L, mergedA.lineDiscount)
        assertEquals(77_000L, mergedA.sellPrice)

        assertTrue(merged.lines.any { it.lineId == "line-free" })
        assertFalse(merged.lines.any { it.matchedItemId == itemB.id })

        val mergedC = merged.lines.first { it.matchedItemId == itemC.id }
        assertEquals(3, mergedC.qty)
        assertEquals(14_500L, mergedC.actualUnitPrice)
        assertEquals(19_000L, mergedC.sellPrice)
    }

    @Test
    fun addPurchaseActionSheet_displaysAiSupplierOptionAndManualCatalogOption() {
        var aiClicked = false
        var manualClicked = false

        composeRule.setContent {
            BackOfficeTheme {
                AddPurchaseActionSheet(
                    onDismiss = {},
                    onSelectAiReceipt = { aiClicked = true },
                    onSelectDirectManual = { manualClicked = true }
                )
            }
        }

        composeRule.onNodeWithTag("add_purchase_action_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("Ekstrak otomatis pemasok, barang, qty & harga dari foto nota", substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("purchasing_action_scan_ai").performClick()
        assertTrue(aiClicked)

        composeRule.onNodeWithTag("purchasing_action_direct_manual").performClick()
        assertTrue(manualClicked)
    }

    @Test
    fun goodsReceiptSheet_directManualFlowsFromForm03ToIntegratedGrnAndSellPrice05() {
        var openCatalogClicked = false
        var submittedDraft: GoodsReceiptDraft? = null
        val initialDraft = GoodsReceiptDraft(
            draftId = "dm-flow-1",
            source = GoodsReceiptSource.DIRECT_MANUAL,
            initialMode = ReceiptMode.ACTUAL,
            warehouse = "Gudang Utama",
            paymentMethod = "Tunai",
            supplier = StagingSupplierDraft(
                matchStatus = MatchStatus.MATCHED,
                matchedSupplierId = "SUP-1",
                matchedSupplierName = "PT Berkah",
                stagingName = "PT Berkah"
            ),
            lines = listOf(
                GoodsReceiptLineDraft(
                    lineId = "l1",
                    rawName = itemA.name,
                    matchStatus = MatchStatus.MATCHED,
                    matchedItemId = itemA.id,
                    matchedItemName = itemA.name,
                    qty = 2,
                    previousBuyPrice = 60_000L,
                    previousSellPrice = 70_000L,
                    actualUnitPrice = 65_000L,
                    sellPrice = 70_000L
                )
            )
        )

        composeRule.setContent {
            var draft by mutableStateOf(initialDraft)
            BackOfficeTheme {
                GoodsReceiptSheet(
                    draft = draft,
                    catalogItems = listOf(itemA, itemB),
                    suppliers = suppliers,
                    warehouseOptions = listOf("Gudang Utama"),
                    aiBaseUrl = "",
                    aiApiKey = "",
                    aiModel = "",
                    isAiScanning = false,
                    aiStatusBanner = null,
                    aiNeedsConfig = false,
                    isBusy = false,
                    onDraftChange = { draft = it },
                    onScanReceiptUri = { _, _ -> },
                    onSaveAiConfig = { _, _, _ -> },
                    onDismissAiBanner = {},
                    onCancel = {},
                    onSubmitManual = { submittedDraft = it },
                    isFullScreen = true,
                    onOpenCatalogPicker = { openCatalogClicked = true }
                )
            }
        }

        // Starts in Form 03 with catalog button visible and pricing panel hidden
        composeRule.onNodeWithTag("grn_stage_tab_form").assertIsDisplayed()
        composeRule.onNodeWithTag("grn_stage_tab_grn").assertIsDisplayed()
        composeRule.onNodeWithTag("goods_receipt_open_catalog_btn").performScrollTo().performClick()
        assertTrue(openCatalogClicked)
        composeRule.onAllNodesWithTag("goods_receipt_pricing_panel").assertCountEquals(0)

        // Advance 03 -> 05 (integrated GRN & Sell-Price Adjustment)
        composeRule.onNodeWithTag("goods_receipt_to_grn_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("grn_pay_mode_lunas").assertIsDisplayed()
        composeRule.onNodeWithTag("grn_pay_mode_tempo").assertIsDisplayed()
        composeRule.onNodeWithTag("goods_receipt_pricing_panel").performScrollTo().assertIsDisplayed()

        // Apply +20% bulk margin (65_000 * 1.2 = 78_000) and submit
        composeRule.onNodeWithTag("grn_bulk_margin_20").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("goods_receipt_submit_button").performClick()
        composeRule.waitForIdle()

        assertEquals(78_000L, submittedDraft?.lines?.first()?.effectiveSellPrice)
    }

    @Test
    fun goodsReceiptSheet_poSourceSkipsForm03AndLandsDirectlyInGrn05() {
        val poDraft = GoodsReceiptDraft(
            draftId = "po-flow-1",
            source = GoodsReceiptSource.PO,
            initialMode = ReceiptMode.ACTUAL,
            poNumber = "PO-2026-001",
            warehouse = "Gudang Utama",
            supplier = StagingSupplierDraft(
                matchStatus = MatchStatus.MATCHED,
                matchedSupplierId = "SUP-1",
                matchedSupplierName = "PT Berkah",
                stagingName = "PT Berkah"
            ),
            lines = listOf(
                GoodsReceiptLineDraft(
                    lineId = "po-l1",
                    rawName = itemA.name,
                    matchStatus = MatchStatus.MATCHED,
                    matchedItemId = itemA.id,
                    matchedItemName = itemA.name,
                    qty = 5,
                    orderedQty = 5,
                    orderedUnitPrice = 60_000L,
                    actualUnitPrice = 60_000L,
                    sellPrice = 75_000L
                )
            )
        )

        composeRule.setContent {
            BackOfficeTheme {
                GoodsReceiptSheet(
                    draft = poDraft,
                    catalogItems = listOf(itemA),
                    suppliers = suppliers,
                    warehouseOptions = listOf("Gudang Utama"),
                    aiBaseUrl = "",
                    aiApiKey = "",
                    aiModel = "",
                    isAiScanning = false,
                    aiStatusBanner = null,
                    aiNeedsConfig = false,
                    isBusy = false,
                    onDraftChange = {},
                    onScanReceiptUri = { _, _ -> },
                    onSaveAiConfig = { _, _, _ -> },
                    onDismissAiBanner = {},
                    onCancel = {},
                    onSubmitManual = {},
                    isFullScreen = true
                )
            }
        }

        // PO path (01 -> 01a -> 05) hides 03 stage bar and lands directly on integrated GRN + Sell-Price panel
        composeRule.onAllNodesWithTag("grn_stage_tab_form").assertCountEquals(0)
        composeRule.onNodeWithTag("grn_pay_mode_lunas").assertIsDisplayed()
        composeRule.onNodeWithTag("goods_receipt_pricing_panel").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun addPurchaseActionSheet_showsOnlyCatalogAndAiWithoutPoOption() {
        composeRule.setContent {
            BackOfficeTheme {
                AddPurchaseActionSheet(
                    onDismiss = {},
                    onSelectAiReceipt = {},
                    onSelectDirectManual = {}
                )
            }
        }

        composeRule.onNodeWithText("Katalog Barang").assertIsDisplayed()
        composeRule.onNodeWithText("Scan Nota AI (OCR)").assertIsDisplayed()
        composeRule.onAllNodesWithTag("purchasing_action_create_po").assertCountEquals(0)
    }

    @Test
    fun addPurchaseActionSheet_showsPlanPoOptionWhenCallbackProvided() {
        var poClicked = false
        composeRule.setContent {
            BackOfficeTheme {
                AddPurchaseActionSheet(
                    onDismiss = {},
                    onSelectAiReceipt = {},
                    onSelectDirectManual = {},
                    onSelectCreatePo = { poClicked = true }
                )
            }
        }

        composeRule.onNodeWithText("Buat Rencana PO").assertIsDisplayed()
        composeRule.onNodeWithTag("purchasing_action_create_po").performClick()
        assertTrue(poClicked)
    }

    @Test
    fun mergeCatalogSelectionIntoDraft_preservesPoLinesAndAddsSusulanItem() {
        val poDraft = GoodsReceiptDraft(
            draftId = "po-cart-1",
            source = GoodsReceiptSource.PO,
            initialMode = ReceiptMode.ACTUAL,
            poNumber = "PO-2026-099",
            warehouse = "Gudang Utama",
            supplier = StagingSupplierDraft(
                matchStatus = MatchStatus.MATCHED,
                matchedSupplierId = "SUP-1",
                matchedSupplierName = "PT Berkah",
                stagingName = "PT Berkah"
            ),
            lines = listOf(
                GoodsReceiptLineDraft(
                    lineId = "po-line-a",
                    rawName = itemA.name,
                    matchStatus = MatchStatus.MATCHED,
                    matchedItemId = itemA.id,
                    matchedItemName = itemA.name,
                    qty = 3,
                    orderedQty = 3,
                    orderedUnitPrice = 60_000L,
                    actualUnitPrice = 61_000L,
                    sellPrice = 75_000L
                )
            )
        )

        val merged = mergeCatalogSelectionIntoDraft(
            draft = poDraft,
            selectedItems = listOf(itemA to 5, itemC to 2),
            preferredSupplier = "PT Berkah",
            suppliers = suppliers
        )

        assertEquals(GoodsReceiptSource.PO, merged.source)
        assertEquals("PO-2026-099", merged.poNumber)
        assertEquals(2, merged.lines.size)

        val lineA = merged.lines.first { it.matchedItemId == itemA.id }
        assertEquals(5, lineA.qty)
        assertEquals(3, lineA.orderedQty)
        assertEquals(61_000L, lineA.actualUnitPrice)

        val susulanC = merged.lines.first { it.matchedItemId == itemC.id }
        assertEquals(2, susulanC.qty)
        assertEquals(null, susulanC.orderedQty)
    }

    @Test
    fun purchaseCartScreen_threeTabFlowAndBulkMarginApplyToSubmit() {
        var openCatalogClicked = false
        var openAiClicked = false
        var submittedDraft: GoodsReceiptDraft? = null

        val initialDraft = GoodsReceiptDraft(
            draftId = "pos-cart-flow-1",
            source = GoodsReceiptSource.DIRECT_MANUAL,
            initialMode = ReceiptMode.ACTUAL,
            warehouse = "Gudang Utama",
            paymentMethod = "Tunai",
            supplier = StagingSupplierDraft(
                matchStatus = MatchStatus.MATCHED,
                matchedSupplierId = "SUP-1",
                matchedSupplierName = "PT Berkah",
                stagingName = "PT Berkah"
            ),
            lines = listOf(
                GoodsReceiptLineDraft(
                    lineId = "pos-l1",
                    rawName = itemA.name,
                    matchStatus = MatchStatus.MATCHED,
                    matchedItemId = itemA.id,
                    matchedItemName = itemA.name,
                    qty = 2,
                    previousBuyPrice = 60_000L,
                    previousSellPrice = 70_000L,
                    actualUnitPrice = 65_000L,
                    sellPrice = 70_000L
                )
            )
        )

        composeRule.setContent {
            var draft by mutableStateOf(initialDraft)
            BackOfficeTheme {
                PurchaseCartScreen(
                    draft = draft,
                    suppliers = suppliers,
                    warehouseOptions = listOf("Gudang Utama"),
                    isBusy = false,
                    onDraftChange = { draft = it },
                    onOpenCatalogPicker = { openCatalogClicked = true },
                    onOpenAiScanner = { openAiClicked = true },
                    onRequestExit = {},
                    onSubmit = { submittedDraft = it }
                )
            }
        }

        // Tab 1: Cart with reusable Catalog + Scan AI helper buttons
        composeRule.onNodeWithTag("purchase_cart_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("pos_cart_list").assertIsDisplayed()
        composeRule.onNodeWithTag("pos_cart_open_catalog_btn").performClick()
        assertTrue(openCatalogClicked)
        composeRule.onNodeWithTag("pos_cart_open_ai_btn").performClick()
        assertTrue(openAiClicked)

        // Advance Tab 1 -> Tab 2: GRN & Bayar
        composeRule.onNodeWithTag("pos_cart_next_to_grn_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pos_grn_list").assertIsDisplayed()
        composeRule.onNodeWithTag("grn_pay_mode_lunas").assertIsDisplayed()
        composeRule.onNodeWithTag("grn_pay_mode_tempo").assertIsDisplayed()

        // Advance Tab 2 -> Tab 3: Harga Jual
        composeRule.onNodeWithTag("pos_cart_next_to_pricing_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pos_pricing_list").assertIsDisplayed()
        composeRule.onNodeWithTag("pos_bulk_margin_20").performClick()
        composeRule.waitForIdle()

        // Submit from Tab 3 (65_000 * 1.2 = 78_000)
        composeRule.onNodeWithTag("goods_receipt_submit_button").performClick()
        composeRule.waitForIdle()
        assertEquals(78_000L, submittedDraft?.lines?.first()?.effectiveSellPrice)
    }
}
