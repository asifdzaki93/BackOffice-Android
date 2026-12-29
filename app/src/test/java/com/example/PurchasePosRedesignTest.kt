package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.example.data.MasterItemEntity
import com.example.data.PurchaseOrderEntity
import com.example.data.SupplierEntity
import com.example.data.ai.GoodsReceiptDraft
import com.example.data.ai.GoodsReceiptLineDraft
import com.example.data.ai.GoodsReceiptSource
import com.example.data.ai.MatchStatus
import com.example.data.ai.ReceiptMode
import com.example.data.ai.StagingSupplierDraft
import com.example.ui.ItemSortOption
import com.example.ui.MainUiState
import com.example.ui.MasterTab
import com.example.ui.components.ReplaceCartDraftDrawer
import com.example.ui.screens.CommittedPurchaseReceipt
import com.example.ui.screens.DirectPurchaseCatalogPickerScreen
import com.example.ui.screens.MasterScreen
import com.example.ui.screens.PurchaseCartScreen
import com.example.ui.screens.PurchaseDocFilter
import com.example.ui.screens.PurchaseReceiptSuccessScreen
import com.example.ui.screens.computeDueDateIsoFromBase
import com.example.ui.screens.computeQuickPaymentAmounts
import com.example.ui.screens.isNonTempoUnderpaid
import com.example.ui.screens.resolveDocFilterForPoStatus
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
class PurchasePosRedesignTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val items = listOf(
        MasterItemEntity(
            id = "BRG-1",
            sku = "SKU-1",
            factoryBarcode = "8991001",
            name = "Beras Ramos 5kg",
            category = "Sembako",
            groupName = "Sembako",
            stock = 14,
            price = 78_000L,
            cost = 72_500L,
            supplier = "PT Berkah",
            unit = "SAK"
        ),
        MasterItemEntity(
            id = "BRG-2",
            sku = "SKU-2",
            factoryBarcode = "8991002",
            name = "Minyak Goreng 2L",
            category = "Sembako",
            groupName = "Sembako",
            stock = 3,
            price = 40_000L,
            cost = 36_000L,
            supplier = "PT Berkah",
            unit = "PCH"
        ),
        MasterItemEntity(
            id = "BRG-3",
            sku = "SKU-3",
            factoryBarcode = "8991003",
            name = "Teh Botol Sosro",
            category = "Minuman",
            groupName = "Minuman",
            stock = 25,
            price = 6_000L,
            cost = 4_500L,
            supplier = "CV Segar",
            unit = "BTL"
        )
    )

    private val suppliers = listOf(
        SupplierEntity(id = "SUP-1", name = "PT Berkah", contact = "-", whatsapp = "081234567890", city = "Malang", terms = "Tunai")
    )

    @Test
    fun computeQuickPaymentAmounts_returnsExactAndRoundedSteps() {
        assertEquals(listOf(180_000L, 200_000L, 250_000L, 300_000L), computeQuickPaymentAmounts(180_000L))
        assertEquals(listOf(25_000L, 30_000L, 40_000L, 50_000L), computeQuickPaymentAmounts(25_000L))
        assertEquals(emptyList<Long>(), computeQuickPaymentAmounts(0L))
    }

    @Test
    fun catalogScreen_defaultsToListWithoutMultiSelectShowsPricesAndTogglesToGrid() {
        var proceededCount = 0

        composeRule.setContent {
            BackOfficeTheme {
                DirectPurchaseCatalogPickerScreen(
                    items = items,
                    suppliers = suppliers,
                    onBack = {},
                    onProceed = { picked, _ -> proceededCount = picked.size }
                )
            }
        }

        // Default List vertikal ringkas tanpa multi-select / Pilih Semua
        composeRule.onNodeWithTag("direct_picker_list").assertIsDisplayed()
        composeRule.onNodeWithTag("direct_picker_barcode_btn").assertIsDisplayed()
        composeRule.onAllNodesWithTag("direct_picker_select_all_btn").assertCountEquals(0)

        // Harga Beli & Harga Jual tampil pada baris item
        composeRule.onNodeWithText("Beli Rp72.500").assertIsDisplayed()
        composeRule.onNodeWithText("Jual Rp78.000").assertIsDisplayed()

        // Filter category pill -> Minuman
        composeRule.onNodeWithTag("direct_picker_cat_Minuman").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("direct_picker_item_BRG-3").assertIsDisplayed()
        composeRule.onNodeWithText("Beli Rp4.500").assertIsDisplayed()
        composeRule.onNodeWithText("Jual Rp6.000").assertIsDisplayed()

        // Add product -> floating cart pill bar appears
        composeRule.onNodeWithTag("direct_picker_inc_BRG-3").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("direct_picker_proceed_btn").assertIsDisplayed()

        // Toggle List -> Grid 2-kolom
        composeRule.onNodeWithTag("direct_picker_view_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("direct_picker_grid").assertIsDisplayed()

        // Tap floating cart bar
        composeRule.onNodeWithTag("direct_picker_proceed_btn").performClick()
        assertEquals(1, proceededCount)
    }

    @Test
    fun purchaseCartScreen_showsHeroPaymentMethodsQuickChipsAndSubmits() {
        var submittedDraft: GoodsReceiptDraft? = null
        val initialDraft = GoodsReceiptDraft(
            draftId = "pos-redesign-1",
            source = GoodsReceiptSource.DIRECT_MANUAL,
            initialMode = ReceiptMode.ACTUAL,
            warehouse = "Gudang Utama",
            paymentMethod = "Tunai",
            paidAmountText = "180000",
            supplier = StagingSupplierDraft(
                matchStatus = MatchStatus.MATCHED,
                matchedSupplierId = "SUP-1",
                matchedSupplierName = "PT Berkah",
                stagingName = "PT Berkah"
            ),
            lines = listOf(
                GoodsReceiptLineDraft(
                    lineId = "l1",
                    rawName = "Beras Ramos 5kg",
                    matchStatus = MatchStatus.MATCHED,
                    matchedItemId = "BRG-1",
                    matchedItemName = "Beras Ramos 5kg",
                    qty = 2,
                    previousBuyPrice = 85_000L,
                    previousSellPrice = 95_000L,
                    actualUnitPrice = 90_000L,
                    sellPrice = 95_000L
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
                    onOpenCatalogPicker = {},
                    onOpenAiScanner = {},
                    onRequestExit = {},
                    onSubmit = { submittedDraft = it }
                )
            }
        }

        // Tab 1: Keranjang compact + ringkasan total (biaya & catatan pindah ke Tab 2)
        composeRule.onNodeWithTag("cart_clear_all_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("pos_cart_list")
            .performScrollToNode(hasTestTag("pos_cart_summary_card"))
        composeRule.onNodeWithTag("pos_cart_summary_card").assertIsDisplayed()

        composeRule.onNodeWithTag("pos_cart_next_to_grn_btn").performClick()
        composeRule.waitForIdle()

        // Tab 2: Hero Total + 4 metode + chip nominal cepat + form diskon/biaya/catatan
        composeRule.onNodeWithTag("pos_payment_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("grn_pay_mode_lunas").assertIsDisplayed()
        composeRule.onNodeWithTag("grn_pay_mode_qris").assertIsDisplayed()
        composeRule.onNodeWithTag("grn_pay_mode_transfer").assertIsDisplayed()
        composeRule.onNodeWithTag("grn_pay_mode_tempo").assertIsDisplayed()
        composeRule.onNodeWithTag("pos_quick_pay_200000").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Kembalian").assertIsDisplayed()
        composeRule.onNodeWithTag("pos_grn_list")
            .performScrollToNode(hasTestTag("cart_discount_input"))
        composeRule.onNodeWithTag("cart_discount_input").assertIsDisplayed()
        composeRule.onNodeWithTag("cart_other_cost_input").assertIsDisplayed()
        composeRule.onNodeWithTag("pos_grn_list")
            .performScrollToNode(hasTestTag("cart_notes_input"))
        composeRule.onNodeWithTag("cart_notes_input").assertIsDisplayed()

        // Tab 3: Harga Jual -> Selesaikan Transaksi
        composeRule.onNodeWithTag("pos_cart_next_to_pricing_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("goods_receipt_submit_button").performClick()
        composeRule.waitForIdle()

        assertEquals("200000", submittedDraft?.paidAmountText)
    }

    @Test
    fun purchaseCartScreen_quickEditSheetUpdatesItemAndClearAllDialogWorks() {
        val initialDraft = GoodsReceiptDraft(
            draftId = "pos-edit-1",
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
                    rawName = "Beras Ramos 5kg",
                    matchStatus = MatchStatus.MATCHED,
                    matchedItemId = "BRG-1",
                    matchedItemName = "Beras Ramos 5kg",
                    qty = 2,
                    previousBuyPrice = 85_000L,
                    previousSellPrice = 95_000L,
                    actualUnitPrice = 90_000L,
                    sellPrice = 95_000L
                )
            )
        )
        var latestDraft = initialDraft

        composeRule.setContent {
            var draft by mutableStateOf(initialDraft)
            BackOfficeTheme {
                PurchaseCartScreen(
                    draft = draft,
                    suppliers = suppliers,
                    warehouseOptions = listOf("Gudang Utama"),
                    isBusy = false,
                    onDraftChange = {
                        draft = it
                        latestDraft = it
                    },
                    onOpenCatalogPicker = {},
                    onOpenAiScanner = {},
                    onRequestExit = {},
                    onSubmit = {}
                )
            }
        }

        // Tap item row -> opens quick edit sheet
        composeRule.onNodeWithText("Beras Ramos 5kg").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cart_item_edit_sheet").assertIsDisplayed()
        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("cart_edit_buy_price_input")),
            useUnmergedTree = true
        ).performTextReplacement("88000")
        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("cart_edit_discount_input")),
            useUnmergedTree = true
        ).performTextReplacement("6000")
        composeRule.onNodeWithTag("cart_edit_save_btn").performClick()
        composeRule.waitForIdle()

        assertEquals(88_000L, latestDraft.lines.first().actualUnitPrice)
        assertEquals(6_000L, latestDraft.lines.first().lineDiscount)

        // Tap trash icon in header -> confirmation dialog -> empty cart
        composeRule.onNodeWithTag("cart_clear_all_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cart_clear_all_confirm_btn").performClick()
        composeRule.waitForIdle()

        assertTrue(latestDraft.lines.isEmpty())
    }

    @Test
    fun purchaseReceiptSuccessScreen_rendersActionsAndTriggersCallbacks() {
        var printed = false
        var shared = false
        var newTx = false
        var closed = false

        val receipt = CommittedPurchaseReceipt(
            documentNumber = "BL-20261228-001",
            timestampLabel = "28 Des 2026 • 12:30",
            supplierName = "PT Berkah",
            supplierWhatsapp = "081234567890",
            warehouse = "Gudang Utama",
            paymentMethod = "Tunai",
            isTempo = false,
            subtotal = 180_000L,
            discount = 0L,
            otherCost = 0L,
            totalAmount = 180_000L,
            paidAmount = 200_000L,
            changeOrDebtAmount = 20_000L,
            itemCount = 2,
            totalQty = 4,
            itemNamesPreview = "Beras Ramos 5kg, Minyak Goreng 2L",
            poSnapshot = PurchaseOrderEntity(
                poNumber = "BL-20261228-001",
                supplier = "PT Berkah",
                warehouse = "Gudang Utama",
                eta = "Diterima",
                dateIso = "2026-12-28",
                total = 180_000L,
                paidAmount = 180_000L,
                status = "Diterima"
            )
        )

        composeRule.setContent {
            BackOfficeTheme {
                PurchaseReceiptSuccessScreen(
                    receipt = receipt,
                    onPrintPdf = { printed = true },
                    onShareWhatsApp = { shared = true },
                    onNewTransaction = { newTx = true },
                    onClose = { closed = true }
                )
            }
        }

        composeRule.onNodeWithTag("purchase_receipt_success_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Pembayaran Berhasil").assertIsDisplayed()
        composeRule.onNodeWithTag("receipt_success_print_pdf_btn").performClick()
        composeRule.onNodeWithTag("receipt_success_share_wa_btn").performClick()
        composeRule.onNodeWithTag("receipt_success_new_tx_btn").performClick()
        composeRule.onNodeWithTag("receipt_success_close_btn").performClick()

        assertTrue(printed)
        assertTrue(shared)
        assertTrue(newTx)
        assertTrue(closed)
    }

    @Test
    fun resolveDocFilterForPoStatus_mapsStatusesToMatchingDocFilter() {
        assertEquals(PurchaseDocFilter.ORDER, resolveDocFilterForPoStatus("Menunggu"))
        assertEquals(PurchaseDocFilter.ORDER, resolveDocFilterForPoStatus("Dikirim"))
        assertEquals(PurchaseDocFilter.PURCHASE, resolveDocFilterForPoStatus("Diterima"))
        assertEquals(PurchaseDocFilter.ALL, resolveDocFilterForPoStatus("Semua"))
        assertEquals(PurchaseDocFilter.ALL, resolveDocFilterForPoStatus(""))
    }

    @Test
    fun computeDueDateIsoFromBase_addsDaysFromInvoiceDateAndFallsBackWhenInvalid() {
        assertEquals("2026-12-31", computeDueDateIsoFromBase("2026-12-17", 14))
        assertEquals("2027-01-16", computeDueDateIsoFromBase("2026-12-17", 30))
        val invalidResult = computeDueDateIsoFromBase("bukan-tanggal", 7)
        assertTrue(invalidResult.matches(Regex("\\d{4}-\\d{2}-\\d{2}")))
    }

    @Test
    fun isNonTempoUnderpaid_blocksUnderpaymentOnlyForNonTempoWithNonBlankInput() {
        assertTrue(isNonTempoUnderpaid(isTempo = false, paidAmountText = "100000", grandTotal = 180_000L))
        assertFalse(isNonTempoUnderpaid(isTempo = false, paidAmountText = "180000", grandTotal = 180_000L))
        assertFalse(isNonTempoUnderpaid(isTempo = false, paidAmountText = "200000", grandTotal = 180_000L))
        assertFalse(isNonTempoUnderpaid(isTempo = false, paidAmountText = "", grandTotal = 180_000L))
        assertFalse(isNonTempoUnderpaid(isTempo = true, paidAmountText = "50000", grandTotal = 180_000L))
    }

    @Test
    fun purchaseCartScreen_blocksUnderpaidNonTempoAndQuickFixResolves() {
        var submitted = false
        val initialDraft = GoodsReceiptDraft(
            draftId = "pos-guard-1",
            source = GoodsReceiptSource.DIRECT_MANUAL,
            initialMode = ReceiptMode.ACTUAL,
            warehouse = "Gudang Utama",
            paymentMethod = "Tunai",
            paidAmountText = "100000",
            supplier = StagingSupplierDraft(
                matchStatus = MatchStatus.MATCHED,
                matchedSupplierId = "SUP-1",
                matchedSupplierName = "PT Berkah",
                stagingName = "PT Berkah"
            ),
            lines = listOf(
                GoodsReceiptLineDraft(
                    lineId = "l1",
                    rawName = "Beras Ramos 5kg",
                    matchStatus = MatchStatus.MATCHED,
                    matchedItemId = "BRG-1",
                    matchedItemName = "Beras Ramos 5kg",
                    qty = 2,
                    previousBuyPrice = 85_000L,
                    previousSellPrice = 95_000L,
                    actualUnitPrice = 90_000L,
                    sellPrice = 95_000L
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
                    onOpenCatalogPicker = {},
                    onOpenAiScanner = {},
                    onRequestExit = {},
                    onSubmit = { submitted = true }
                )
            }
        }

        // Go to Tab 2
        composeRule.onNodeWithTag("pos_cart_tab_grn").performClick()
        composeRule.waitForIdle()

        // Guardrail buttons visible on underpayment
        composeRule.onNodeWithTag("pos_fix_exact_cash_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("pos_fix_switch_tempo_btn").assertIsDisplayed()

        // Attempt to jump to Tab 3 -> stays blocked
        composeRule.onNodeWithTag("pos_cart_next_to_pricing_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pos_payment_hero_card").assertIsDisplayed()
        assertFalse(submitted)

        // Tap "Isi Uang Pas" -> clears block and allows proceeding
        composeRule.onNodeWithTag("pos_fix_exact_cash_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pos_cart_next_to_pricing_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("goods_receipt_submit_button").performClick()
        composeRule.waitForIdle()

        assertTrue(submitted)
    }

    @Test
    fun purchaseReceiptSuccessScreen_hidesChangeForExactQrisShowsOfflineBadgeAndExpandsItems() {
        val receipt = CommittedPurchaseReceipt(
            documentNumber = "BL-20261228-002",
            timestampLabel = "28 Des 2026 • 14:15",
            supplierName = "PT Berkah",
            supplierWhatsapp = "081234567890",
            warehouse = "Gudang Utama",
            paymentMethod = "QRIS",
            isTempo = false,
            subtotal = 180_000L,
            discount = 0L,
            otherCost = 0L,
            totalAmount = 180_000L,
            paidAmount = 180_000L,
            changeOrDebtAmount = 0L,
            itemCount = 2,
            totalQty = 4,
            itemNamesPreview = "Beras Ramos 5kg, Minyak Goreng 2L",
            isSyncedRemote = false,
            poSnapshot = PurchaseOrderEntity(
                poNumber = "BL-20261228-002",
                supplier = "PT Berkah",
                warehouse = "Gudang Utama",
                eta = "Diterima",
                dateIso = "2026-12-28",
                total = 180_000L,
                paidAmount = 180_000L,
                status = "Diterima",
                itemsSummary = "2x Beras Ramos 5kg||2x Minyak Goreng 2L"
            )
        )

        composeRule.setContent {
            BackOfficeTheme {
                PurchaseReceiptSuccessScreen(
                    receipt = receipt,
                    onPrintPdf = {},
                    onShareWhatsApp = {},
                    onNewTransaction = {},
                    onClose = {}
                )
            }
        }

        composeRule.onNodeWithTag("receipt_success_sync_badge").assertIsDisplayed()
        composeRule.onNodeWithText("Tersimpan Lokal • Menunggu Sync").assertIsDisplayed()
        composeRule.onNodeWithText("Kembalian").assertDoesNotExist()
        composeRule.onNodeWithTag("receipt_success_items_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("2x Beras Ramos 5kg").assertIsDisplayed()
        composeRule.onNodeWithText("2x Minyak Goreng 2L").assertIsDisplayed()
    }

    @Test
    fun purchaseCartScreen_triggersSupplierAddSparkAiAndFabCatalog() {
        var addSupplierClicked = false
        var sparkClicked = false
        var fabClicked = false
        val draft = GoodsReceiptDraft(
            draftId = "pos-bar-actions-1",
            source = GoodsReceiptSource.DIRECT_MANUAL,
            initialMode = ReceiptMode.ACTUAL,
            warehouse = "Gudang Utama",
            paymentMethod = "Tunai",
            supplier = StagingSupplierDraft(
                matchStatus = MatchStatus.MATCHED,
                matchedSupplierId = "SUP-1",
                matchedSupplierName = "PT Berkah",
                stagingName = "PT Berkah"
            )
        )

        composeRule.setContent {
            BackOfficeTheme {
                PurchaseCartScreen(
                    draft = draft,
                    suppliers = suppliers,
                    warehouseOptions = listOf("Gudang Utama"),
                    isBusy = false,
                    onDraftChange = {},
                    onOpenCatalogPicker = { fabClicked = true },
                    onOpenAiScanner = { sparkClicked = true },
                    onAddSupplier = { addSupplierClicked = true },
                    onRequestExit = {},
                    onSubmit = {}
                )
            }
        }

        val addSupBounds = composeRule.onNodeWithTag("pos_cart_add_supplier_btn").fetchSemanticsNode().boundsInRoot
        val sparkBounds = composeRule.onNodeWithTag("pos_cart_open_ai_btn").fetchSemanticsNode().boundsInRoot
        assertTrue(addSupBounds.left < sparkBounds.left)

        composeRule.onNodeWithTag("pos_cart_add_supplier_btn").performClick()
        composeRule.onNodeWithTag("pos_cart_open_ai_btn").performClick()
        composeRule.onNodeWithTag("pos_cart_open_catalog_btn").performClick()

        assertTrue(addSupplierClicked)
        assertTrue(sparkClicked)
        assertTrue(fabClicked)
    }

    @Test
    fun masterScreen_cartQuickAddAddsDirectlyWithoutSelectionOrQtyAndSortsByMaxStock() {
        var quickAddedId: String? = null
        val maxStockItems = listOf(
            items[0].copy(id = "M-1", name = "Produk Maks 0", maxStock = 0),
            items[1].copy(id = "M-2", name = "Produk Maks 20", maxStock = 20),
            items[2].copy(id = "M-3", name = "Produk Maks 100", maxStock = 100)
        )

        composeRule.setContent {
            BackOfficeTheme {
                MasterScreen(
                    uiState = MainUiState(
                        masterTab = MasterTab.ITEMS,
                        itemSortOption = ItemSortOption.MAX_STOCK_DESC,
                        isPickingItemsForPurchaseCart = true
                    ),
                    items = maxStockItems,
                    customers = emptyList(),
                    suppliers = suppliers,
                    employees = emptyList(),
                    onSelectTab = {},
                    onOpenFilterDrawer = {},
                    onToggleSelection = { _, _ -> },
                    onSelectAllVisible = { _, _ -> },
                    onClearSelection = {},
                    onItemSearch = {},
                    onResetItemFilters = {},
                    onQuickFilterItemStock = {},
                    onQuickFilterItemConsignment = {},
                    onEditItem = {},
                    onCustomerSearch = {},
                    onCustomerMemberFilter = {},
                    onResetCustomerFilters = {},
                    onEditCustomer = {},
                    onSupplierSearch = {},
                    onSupplierDebt = {},
                    onResetSupplierFilters = {},
                    onEditSupplier = {},
                    onEmployeeSearch = {},
                    onEmployeeStatus = {},
                    onEmployeeCommission = {},
                    onResetEmployeeFilters = {},
                    onEditEmployee = {},
                    isCartQuickAddMode = true,
                    onQuickAddToCart = { quickAddedId = it.id }
                )
            }
        }

        // Tanpa header multi-select / checkbox
        composeRule.onAllNodesWithTag("master_selection_header").assertCountEquals(0)
        composeRule.onNodeWithTag("master_item_quick_add_M-3").assertIsDisplayed()

        // Filter berada di antara Search dan Scan
        val searchBounds = composeRule.onNodeWithTag("master_search_input").fetchSemanticsNode().boundsInRoot
        val filterBounds = composeRule.onNodeWithTag("master_items_filter_drawer_button").fetchSemanticsNode().boundsInRoot
        val scanBounds = composeRule.onNodeWithTag("master_items_scan_barcode_button").fetchSemanticsNode().boundsInRoot
        assertTrue(searchBounds.right <= filterBounds.left + 2f)
        assertTrue(filterBounds.right <= scanBounds.left + 2f)

        // Sort MAX_STOCK_DESC menempatkan Maks 100 di atas Maks 20
        val y100 = composeRule.onNodeWithTag("master_item_M-3").fetchSemanticsNode().boundsInRoot.top
        val y20 = composeRule.onNodeWithTag("master_item_M-2").fetchSemanticsNode().boundsInRoot.top
        assertTrue(y100 < y20)

        // Klik + langsung memasukkan item ke keranjang
        composeRule.onNodeWithTag("master_item_quick_add_M-3").performClick()
        assertEquals("M-3", quickAddedId)
    }

    @Test
    fun catalogPicker_placesFilterBetweenSearchAndScanAndSupportsStockFilterAndMaxSort() {
        val stockItems = listOf(
            items[0].copy(id = "S-1", name = "Stok Habis Item", stock = 0, minStock = 5, maxStock = 50),
            items[1].copy(id = "S-2", name = "Stok Aman Item", stock = 15, minStock = 5, maxStock = 20)
        )
        composeRule.setContent {
            BackOfficeTheme {
                DirectPurchaseCatalogPickerScreen(
                    items = stockItems,
                    suppliers = suppliers,
                    onBack = {},
                    onProceed = { _, _ -> }
                )
            }
        }

        val searchBounds = composeRule.onNodeWithTag("direct_picker_search_input").fetchSemanticsNode().boundsInRoot
        val filterBounds = composeRule.onNodeWithTag("direct_picker_filter_btn").fetchSemanticsNode().boundsInRoot
        val scanBounds = composeRule.onNodeWithTag("direct_picker_barcode_btn").fetchSemanticsNode().boundsInRoot
        assertTrue(searchBounds.right <= filterBounds.left + 2f)
        assertTrue(filterBounds.right <= scanBounds.left + 2f)

        composeRule.onNodeWithTag("direct_picker_filter_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("direct_picker_stock_habis").performClick()
        composeRule.onNodeWithTag("direct_picker_sort_dropdown").assertIsDisplayed()
        composeRule.onNodeWithTag("direct_picker_filter_apply").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("direct_picker_item_S-1").assertIsDisplayed()
        composeRule.onNodeWithTag("direct_picker_item_S-2").assertDoesNotExist()
    }

    @Test
    fun replaceCartDraftDrawer_showsSaveDraftQuestionWithOnlyIyaAndTidakButtons() {
        var saveCalled = false
        var discardCalled = false

        composeRule.setContent {
            BackOfficeTheme {
                ReplaceCartDraftDrawer(
                    activeCount = 2,
                    targetLabel = "PO-2026-01",
                    onSaveAndReplace = { saveCalled = true },
                    onDiscardAndReplace = { discardCalled = true },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("replace_cart_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Apakah Anda akan menyimpan draft?").assertIsDisplayed()
        composeRule.onNodeWithText("Iya").assertIsDisplayed()
        composeRule.onNodeWithText("Tidak").assertIsDisplayed()
        composeRule.onAllNodesWithTag("replace_cart_cancel_btn").assertCountEquals(0)

        composeRule.onNodeWithTag("replace_cart_discard_btn").performClick()
        assertTrue(discardCalled)

        composeRule.onNodeWithTag("replace_cart_save_btn").performClick()
        assertTrue(saveCalled)
    }
}
