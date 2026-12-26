package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.data.AppPreferences
import com.example.data.DraftBannerSummary
import com.example.data.LocalDraftCodec
import com.example.data.MasterItemEntity
import com.example.data.MasterItemSearchMatcher
import com.example.data.StockOpnameMode
import com.example.data.findByBarcodeOrCode
import com.example.data.matchesBarcodeExact
import com.example.data.matchesSearchQuery
import com.example.data.api.ApiResult
import com.example.data.api.GudangStockRow
import com.example.data.api.InventoryOverviewSummary
import com.example.data.api.LookupTable
import com.example.data.api.LowStockSuggestionRow
import com.example.data.api.MasterLookupRegistry
import com.example.data.api.OpnameScanMode
import com.example.data.api.RbacPermissions
import com.example.data.api.ScannedProductResult
import com.example.ui.OperationalUiState
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StockOpnameScreen
import com.example.ui.screens.buildOpnameFilterOptions
import com.example.ui.theme.BackOfficeTheme
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class InventoryAndOpnameFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleItems = listOf(
        MasterItemEntity(
            id = "BRG001",
            sku = "8991001",
            name = "Kopi Susu Gula Aren",
            category = "Minuman",
            groupName = "Kopi",
            unit = "pcs",
            rack = "A1",
            cost = 10_000L,
            stock = 12,
            price = 18_000L
        ),
        MasterItemEntity(
            id = "BRG002",
            sku = "8991002",
            name = "Teh Melati Botol",
            category = "Minuman",
            groupName = "Teh",
            unit = "pcs",
            rack = "A1",
            cost = 5_000L,
            stock = 8,
            price = 9_000L
        ),
        MasterItemEntity(
            id = "BRG003",
            sku = "8991003",
            name = "Beras Premium 5kg",
            category = "Sembako",
            groupName = "Beras",
            unit = "sak",
            rack = "B2",
            cost = 65_000L,
            stock = 4,
            price = 78_000L
        )
    )

    @Test
    fun stockOpname_blindMode_hidesSystemStockAndDecrementsFromZero_thenRevealsOnConfirm() {
        var savedDraft = ""

        composeRule.setContent {
            BackOfficeTheme {
                StockOpnameScreen(
                    items = sampleItems,
                    savedDraftJson = "",
                    isSubmitting = false,
                    opnameMode = StockOpnameMode.BLIND,
                    warehouseStockMap = mapOf("BRG001" to 25),
                    lookupsOverride = MasterLookupRegistry.EMPTY,
                    onSaveDraftJson = { savedDraft = it },
                    onScanLookup = { ApiResult.NetworkError("offline") },
                    onSubmitBatch = { _, _, _, _ -> },
                    onNotify = { _, _ -> },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("so_mode_badge").assertIsDisplayed()
        composeRule.onNodeWithText("Hitung Buta").assertIsDisplayed()
        composeRule.onAllNodesWithText("Sistem 25", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Sistem 12", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Cocok (", substring = true).assertCountEquals(0)

        composeRule.onNodeWithTag("so_dec_btn_BRG001").performScrollTo().performClick()
        composeRule.waitForIdle()
        val draftObj = JSONObject(savedDraft)
        assertEquals(0, draftObj.getJSONObject("counts").getInt("BRG001"))

        composeRule.onNodeWithTag("so_inc_btn_BRG001").performClick()
        composeRule.onNodeWithTag("so_inc_btn_BRG001").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("so_submit_batch_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("so_confirm_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("Hasil Hitung Buta Dibuka").assertIsDisplayed()
        composeRule.onNodeWithText("Sistem 25 → Fisik 2 pcs", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("-23").assertCountEquals(2)
    }

    @Test
    fun stockOpname_partialRackScope_scopesProgressAndPersistsScannerModeInDraft() {
        var savedDraft = ""

        composeRule.setContent {
            BackOfficeTheme {
                StockOpnameScreen(
                    items = sampleItems,
                    savedDraftJson = "",
                    isSubmitting = false,
                    opnameMode = StockOpnameMode.OPEN,
                    initialRackFilter = "A1",
                    lookupsOverride = MasterLookupRegistry.EMPTY,
                    onSaveDraftJson = { savedDraft = it },
                    onScanLookup = { ApiResult.NetworkError("offline") },
                    onSubmitBatch = { _, _, _, _ -> },
                    onNotify = { _, _ -> },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithText("Rak A1 • 0% (0/2)").assertIsDisplayed()
        composeRule.onNodeWithTag("so_lazy_list").performScrollToNode(hasTestTag("so_item_row_BRG001"))
        composeRule.onNodeWithTag("so_item_row_BRG001").assertIsDisplayed()
        composeRule.onNodeWithTag("so_lazy_list").performScrollToNode(hasTestTag("so_item_row_BRG002"))
        composeRule.onNodeWithTag("so_item_row_BRG002").assertIsDisplayed()
        composeRule.onAllNodesWithText("Beras Premium 5kg").assertCountEquals(0)

        composeRule.onNodeWithTag("so_lazy_list").performScrollToNode(hasTestTag("so_item_row_BRG001"))
        composeRule.onNodeWithTag("so_inc_btn_BRG001").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Rak A1 • 50% (1/2)").assertIsDisplayed()

        // Switch scan mode inside top-bar Stock Opname Scanner panel
        composeRule.onNodeWithTag("so_scan_barcode_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("opname_scanner_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("opname_scanner_mode_qty").performClick()
        composeRule.waitForIdle()

        val parsed = JSONObject(savedDraft)
        assertEquals("A1", parsed.getString("rackFilter"))
        assertEquals(OpnameScanMode.QTY_INPUT.name, parsed.getString("scanMode"))

        val summary = LocalDraftCodec.summarizeStockOpnameDraft(savedDraft)
        assertTrue(summary?.subtitle?.contains("Rak A1") == true)
    }

    @Test
    fun stockOpname_inlineScanner_countsDirectlyInBothModesAndRespectsBlindMode() {
        var savedDraft = ""

        composeRule.setContent {
            BackOfficeTheme {
                StockOpnameScreen(
                    items = sampleItems,
                    savedDraftJson = "",
                    isSubmitting = false,
                    opnameMode = StockOpnameMode.BLIND,
                    lookupsOverride = MasterLookupRegistry.EMPTY,
                    onSaveDraftJson = { savedDraft = it },
                    onScanLookup = { ApiResult.NetworkError("offline") },
                    onSubmitBatch = { _, _, _, _ -> },
                    onNotify = { _, _ -> },
                    onBack = {}
                )
            }
        }

        // Open top-bar Stock Opname Scanner
        composeRule.onNodeWithTag("so_scan_barcode_button").performClick()
        composeRule.waitForIdle()

        // Mode 1: +1 Beruntun via manual code
        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("opname_scanner_manual_input"))
        ).performTextInput("8991001")
        composeRule.onNodeWithTag("opname_scanner_manual_submit_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("opname_scanner_last_card").assertIsDisplayed()
        composeRule.onNodeWithText("1 pcs").assertIsDisplayed()
        // System stock hidden in Blind mode inside scanner panel too!
        composeRule.onAllNodesWithText("Sistem 12", substring = true).assertCountEquals(0)
        assertEquals(1, JSONObject(savedDraft).getJSONObject("counts").getInt("BRG001"))

        // Undo +1
        composeRule.onNodeWithTag("opname_scanner_undo_btn").performClick()
        composeRule.waitForIdle()
        assertTrue(savedDraft.isBlank())

        // Mode 2: Input Qty inline form beneath camera
        composeRule.onNodeWithTag("opname_scanner_mode_qty").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("opname_scanner_manual_input"))
        ).performTextInput("8991002")
        composeRule.onNodeWithTag("opname_scanner_manual_submit_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("opname_scanner_qty_form").assertIsDisplayed()
        composeRule.onAllNodesWithText("Sistem 8", substring = true).assertCountEquals(0)
        composeRule.onNodeWithTag("opname_scanner_step_5").performClick()
        composeRule.onNodeWithTag("opname_scanner_step_1").performClick()
        composeRule.onNodeWithTag("opname_scanner_qty_save_btn").performClick()
        composeRule.waitForIdle()

        assertEquals(6, JSONObject(savedDraft).getJSONObject("counts").getInt("BRG002"))
    }

    @Test
    fun stockOpname_searchOnlyScanner_filtersListWithoutChangingCounts() {
        var savedDraft = ""

        composeRule.setContent {
            BackOfficeTheme {
                StockOpnameScreen(
                    items = sampleItems,
                    savedDraftJson = "",
                    isSubmitting = false,
                    opnameMode = StockOpnameMode.OPEN,
                    lookupsOverride = MasterLookupRegistry.EMPTY,
                    onSaveDraftJson = { savedDraft = it },
                    onScanLookup = { ApiResult.NetworkError("offline") },
                    onSubmitBatch = { _, _, _, _ -> },
                    onNotify = { _, _ -> },
                    onBack = {}
                )
            }
        }

        // Open Search-only Scanner next to search bar
        composeRule.onNodeWithTag("so_search_scan_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Scan Barcode Cari").assertIsDisplayed()
        composeRule.onAllNodesWithText("Scan Beruntun (+1)").assertCountEquals(0)

        // Scan barcode via manual fallback inside search scanner
        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("scanner_manual_input"))
        ).performTextInput("8991001")
        composeRule.onNodeWithText("Cari").performClick()
        composeRule.waitForIdle()

        // Must NOT touch physical counts (draft stays empty!)
        assertTrue(savedDraft.isBlank())
        composeRule.onNodeWithTag("so_lazy_list").performScrollToNode(hasTestTag("so_item_row_BRG001"))
        composeRule.onNodeWithTag("so_item_row_BRG001").assertIsDisplayed()
        composeRule.onAllNodesWithText("Beras Premium 5kg").assertCountEquals(0)
    }

    @Test
    fun stockOpname_emptyDatabaseLookups_hideWarehouseAndEmptyFilters() {
        val placeholderItems = listOf(
            MasterItemEntity(
                id = "X1",
                sku = "X1",
                name = "Barang Tanpa Rak",
                category = "Umum",
                groupName = "Umum",
                unit = "PCS",
                rack = "-",
                cost = 1_000L,
                stock = 5,
                price = 2_000L
            )
        )

        val emptyOpts = buildOpnameFilterOptions(placeholderItems, MasterLookupRegistry.EMPTY)
        assertTrue(emptyOpts.warehouses.isEmpty())
        assertTrue(emptyOpts.racks.isEmpty())
        assertTrue(emptyOpts.divisions.isEmpty())
        assertTrue(emptyOpts.groups.isEmpty())

        val realLookups = MasterLookupRegistry(
            warehouses = LookupTable.fromPairs(listOf("G01" to "Toko Pusat")),
            racks = LookupTable.fromPairs(listOf("R01" to "Rak Depan")),
            divisions = LookupTable.fromPairs(listOf("D01" to "Minuman"))
        )
        val realOpts = buildOpnameFilterOptions(placeholderItems, realLookups)
        assertEquals(listOf("G01 - Toko Pusat"), realOpts.warehouses)
        assertEquals(listOf("Rak Depan"), realOpts.racks)
        assertEquals(listOf("Minuman"), realOpts.divisions)
        assertTrue(realOpts.groups.isEmpty())

        composeRule.setContent {
            BackOfficeTheme {
                StockOpnameScreen(
                    items = placeholderItems,
                    savedDraftJson = "",
                    isSubmitting = false,
                    lookupsOverride = MasterLookupRegistry.EMPTY,
                    onSaveDraftJson = {},
                    onScanLookup = { ApiResult.NetworkError("offline") },
                    onSubmitBatch = { _, _, _, _ -> },
                    onNotify = { _, _ -> },
                    onBack = {}
                )
            }
        }

        // No hardcoded "Gudang Utama" when database warehouse lookup is empty
        composeRule.onAllNodesWithTag("so_scope_warehouse").assertCountEquals(0)
        composeRule.onAllNodesWithText("Gudang Utama", substring = true).assertCountEquals(0)

        // Open filter sheet -> empty filters hidden, friendly notice displayed
        composeRule.onNodeWithTag("so_toggle_filter_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("so_filter_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("so_filter_empty_notice").assertIsDisplayed()
        composeRule.onAllNodesWithTag("so_filter_rack_dropdown").assertCountEquals(0)
        composeRule.onAllNodesWithTag("so_filter_division_dropdown").assertCountEquals(0)
        composeRule.onAllNodesWithTag("so_filter_group_dropdown").assertCountEquals(0)
    }

    @Test
    fun inventoryScreen_showsKpisAndRestockSelectionTriggersCreatePoDraft() {
        var createdPoRows: List<LowStockSuggestionRow> = emptyList()
        val restockRows = listOf(
            LowStockSuggestionRow(
                kodeBarang = "BRG003",
                namaBarang = "Beras Premium 5kg",
                satuan = "sak",
                stokAkhir = 4,
                stokMin = 10,
                suggestedQty = 6,
                hargaBeli = 65_000L,
                pemasok = "PT Pangan Jaya"
            )
        )
        val uiState = OperationalUiState(
            inventorySummary = InventoryOverviewSummary(
                totalStockValue = 1_250_000L,
                outOfStockCount = 2,
                lowStockCount = 5,
                needsReorderCount = 1,
                fromServer = true
            ),
            gudangStock = listOf(
                GudangStockRow(
                    kodeBarang = "BRG001",
                    namaBarang = "Kopi Susu Gula Aren",
                    kodeGudang = "UTAMA",
                    stokAkhir = 12.0,
                    satuan = "pcs"
                )
            ),
            lowStockSuggestions = restockRows,
            lowStockFromServer = true
        )

        composeRule.setContent {
            BackOfficeTheme {
                InventoryScreen(
                    state = uiState,
                    rbac = RbacPermissions(isUnrestricted = true),
                    catalogItems = sampleItems,
                    initialKartuStokCode = null,
                    onClearInitialKartuStok = {},
                    onLoadGudangStock = { _, _, _, _ -> },
                    onLoadKartuStok = { _, _, _ -> },
                    onLoadBranchMutations = {},
                    onCreatePoDraftFromRestock = { createdPoRows = it },
                    onSubmitWarehouseMutation = { _, _ -> },
                    onSubmitBranchMutation = { _, _ -> },
                    onOpenStockOpname = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("inv_stock_row_BRG001").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_warehouse_mutation_button").assertIsDisplayed()

        composeRule.onNodeWithTag("inv_tab_restock").performClick()
        composeRule.onNodeWithTag("inv_restock_row_BRG003").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_restock_row_BRG003").performClick()
        composeRule.onNodeWithTag("inv_restock_create_po_btn").performClick()

        assertEquals(1, createdPoRows.size)
        assertEquals("BRG003", createdPoRows.first().kodeBarang)
        assertEquals(6, createdPoRows.first().suggestedQty)
    }

    @Test
    fun settingsScreen_opnameModeToggle_dispatchesBlindSelection() {
        var selectedMode: StockOpnameMode? = null
        var prefs by mutableStateOf(AppPreferences(stockOpnameMode = StockOpnameMode.OPEN))

        composeRule.setContent {
            BackOfficeTheme {
                SettingsScreen(
                    prefs = prefs,
                    onSelectTheme = {},
                    onSelectLanguage = {},
                    onToggleHighContrast = {},
                    onSelectSurface = {},
                    onSelectOpnameMode = {
                        selectedMode = it
                        prefs = prefs.copy(stockOpnameMode = it)
                    },
                    onSaveServerUrl = {},
                    onSavePrinterSettings = {},
                    onNotify = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_appearance_list").performScrollToNode(hasText("STOK OPNAME"))
        composeRule.onNode(hasText("STOK OPNAME")).assertIsDisplayed()
        composeRule.onNodeWithTag("settings_appearance_list").performScrollToNode(hasTestTag("settings_opname_mode_blind"))
        composeRule.onNodeWithTag("settings_opname_mode_blind").performClick()
        composeRule.waitForIdle()
        assertEquals(StockOpnameMode.BLIND, selectedMode)
    }

    @Test
    fun masterItemSearchMatcher_matchesPluPrimaryFactoryAliasLeadingZeroAndMultiWord() {
        val signature = MasterItemEntity(
            id = "01009901",
            sku = "0899100123456",
            factoryBarcode = "899-888-777666",
            name = "GUDANG GARAM SIGNATURE KRETEK 12",
            alias = "GG SIG 12",
            category = "Rokok",
            groupName = "Kretek",
            unit = "BKS",
            rack = "R02",
            cost = 22_000L,
            stock = 10,
            price = 25_000L
        )
        val catalog = listOf(signature) + sampleItems

        // PLU, primary barcode, factory barcode (with/without separators), alias, multi-word name
        assertTrue(signature.matchesSearchQuery("01009901"))
        assertTrue(signature.matchesSearchQuery("0899100123456"))
        assertTrue(signature.matchesSearchQuery("899100123456")) // EAN-13 <-> UPC-A leading zero
        assertTrue(signature.matchesSearchQuery("899888777666")) // stripped hyphens
        assertTrue(signature.matchesSearchQuery("gg sig"))
        assertTrue(signature.matchesSearchQuery("signature 12"))
        assertTrue(signature.matchesBarcodeExact("899100123456"))
        assertTrue(signature.matchesBarcodeExact("899 888 777666"))

        // findByBarcodeOrCode resolves secondary barcode and leading-zero variant
        assertEquals("01009901", catalog.findByBarcodeOrCode("899888777666")?.id)
        assertEquals("01009901", catalog.findByBarcodeOrCode("899100123456")?.id)
        assertEquals(null, catalog.findByBarcodeOrCode("999999999"))
        assertTrue(!signature.matchesSearchQuery("signature 16"))
    }

    @Test
    fun stockOpname_searchOnlyScanner_findsFactoryBarcodeAndLeadingZeroVariant() {
        var savedDraft = ""
        val signature = MasterItemEntity(
            id = "PLU-SIG12",
            sku = "0899100123456",
            factoryBarcode = "899-777-001122",
            name = "GUDANG GARAM SIGNATURE 12",
            alias = "SIG12",
            category = "Rokok",
            groupName = "Kretek",
            unit = "BKS",
            rack = "R01",
            cost = 22_000L,
            stock = 5,
            price = 25_000L
        )

        composeRule.setContent {
            BackOfficeTheme {
                StockOpnameScreen(
                    items = listOf(signature) + sampleItems,
                    savedDraftJson = "",
                    isSubmitting = false,
                    opnameMode = StockOpnameMode.OPEN,
                    lookupsOverride = MasterLookupRegistry.EMPTY,
                    onSaveDraftJson = { savedDraft = it },
                    onScanLookup = { ApiResult.NetworkError("offline") },
                    onSubmitBatch = { _, _, _, _ -> },
                    onNotify = { _, _ -> },
                    onBack = {}
                )
            }
        }

        // Scan secondary factory barcode (hyphens stripped)
        composeRule.onNodeWithTag("so_search_scan_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("scanner_manual_input"))
        ).performTextInput("899777001122")
        composeRule.onNodeWithText("Cari").performClick()
        composeRule.waitForIdle()

        assertTrue(savedDraft.isBlank())
        composeRule.onNodeWithTag("so_lazy_list").performScrollToNode(hasTestTag("so_item_row_PLU-SIG12"))
        composeRule.onNodeWithTag("so_item_row_PLU-SIG12").assertIsDisplayed()
        composeRule.onAllNodesWithText("Beras Premium 5kg").assertCountEquals(0)

        // Scan leading-zero-stripped primary barcode (UPC-A 12 vs EAN-13 13)
        composeRule.onNodeWithTag("so_search_scan_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("scanner_manual_input"))
        ).performTextInput("899100123456")
        composeRule.onNodeWithText("Cari").performClick()
        composeRule.waitForIdle()

        assertTrue(savedDraft.isBlank())
        composeRule.onNodeWithTag("so_lazy_list").performScrollToNode(hasTestTag("so_item_row_PLU-SIG12"))
        composeRule.onNodeWithTag("so_item_row_PLU-SIG12").assertIsDisplayed()
    }

    @Test
    fun stockOpname_searchOnlyScanner_cachesServerAliasForExistingItemAndResetsRestrictiveFilter() {
        var savedDraft = ""

        composeRule.setContent {
            BackOfficeTheme {
                StockOpnameScreen(
                    items = sampleItems,
                    savedDraftJson = "",
                    isSubmitting = false,
                    opnameMode = StockOpnameMode.OPEN,
                    lookupsOverride = MasterLookupRegistry.EMPTY,
                    onSaveDraftJson = { savedDraft = it },
                    onScanLookup = { code ->
                        if (code == "8990009998881") {
                            ApiResult.Success(
                                ScannedProductResult(
                                    kodeBarang = "BRG001",
                                    barcode = "8991001",
                                    barcode2 = "8990009998881",
                                    namaBarang = "Kopi Susu Gula Aren",
                                    satuan = "pcs",
                                    rak = "A1",
                                    stokSistem = 12,
                                    hargaJual = 18_000L
                                )
                            )
                        } else {
                            ApiResult.HttpError(404, "Tidak ditemukan")
                        }
                    },
                    onSubmitBatch = { _, _, _, _ -> },
                    onNotify = { _, _ -> },
                    onBack = {}
                )
            }
        }

        // Switch to restrictive filter Cocok (0) where BRG001 would normally be hidden
        composeRule.onNodeWithText("Cocok (0)").performClick()
        composeRule.waitForIdle()

        // Scan server-side alias barcode for BRG001 (which ALREADY exists in local catalog)
        composeRule.onNodeWithTag("so_search_scan_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("scanner_manual_input"))
        ).performTextInput("8990009998881")
        composeRule.onNodeWithText("Cari").performClick()
        composeRule.waitForIdle()

        // Must reset filter so BRG001 is visible AND must never modify physicalCounts
        assertTrue(savedDraft.isBlank())
        composeRule.onNodeWithTag("so_lazy_list").performScrollToNode(hasTestTag("so_item_row_BRG001"))
        composeRule.onNodeWithTag("so_item_row_BRG001").assertIsDisplayed()
        composeRule.onAllNodesWithText("Beras Premium 5kg").assertCountEquals(0)
    }

    @Test
    fun stockOpname_emptyState_serverLookupFindsItemWithoutModifyingCounts() {
        var savedDraft = ""

        composeRule.setContent {
            BackOfficeTheme {
                StockOpnameScreen(
                    items = sampleItems,
                    savedDraftJson = "",
                    isSubmitting = false,
                    opnameMode = StockOpnameMode.OPEN,
                    lookupsOverride = MasterLookupRegistry.EMPTY,
                    onSaveDraftJson = { savedDraft = it },
                    onScanLookup = { code ->
                        if (code == "8995554443332") {
                            ApiResult.Success(
                                ScannedProductResult(
                                    kodeBarang = "BRG002",
                                    barcode = "8991002",
                                    barcode2 = "8995554443332",
                                    namaBarang = "Teh Melati Botol",
                                    satuan = "pcs",
                                    rak = "A1",
                                    stokSistem = 8,
                                    hargaJual = 9_000L
                                )
                            )
                        } else {
                            ApiResult.HttpError(404, "Tidak ditemukan")
                        }
                    },
                    onSubmitBatch = { _, _, _, _ -> },
                    onNotify = { _, _ -> },
                    onBack = {}
                )
            }
        }

        val searchInput = composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("so_search_input"))
        )
        searchInput.performTextClearance()
        searchInput.performTextInput("8995554443332")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("so_lazy_list").performScrollToNode(hasTestTag("so_empty_server_lookup_btn"))
        composeRule.onNodeWithTag("so_empty_server_lookup_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertTrue(savedDraft.isBlank())
        composeRule.onNodeWithTag("so_lazy_list").performScrollToNode(hasTestTag("so_item_row_BRG002"))
        composeRule.onNodeWithTag("so_item_row_BRG002").assertIsDisplayed()
    }

    @Test
    fun inventoryScreen_showsFourKpisIncludingAccuracy_overflowExports_andNoDanglingBullet() {
        var exportedFormat: String? = null
        var openedOpname = false
        val uiState = OperationalUiState(
            inventorySummary = InventoryOverviewSummary(
                totalStockValue = 2_500_000L,
                outOfStockCount = 3,
                lowStockCount = 4,
                needsReorderCount = 7,
                fromServer = true,
                lastOpnameAccuracyPercent = 92,
                lastOpnameCountedCount = 25
            ),
            gudangStock = listOf(
                GudangStockRow(
                    kodeBarang = "0100100174",
                    namaBarang = "1 PCS LE MINERALE 600ML",
                    kodeGudang = "",
                    stokAkhir = 2.0,
                    satuan = "PCS"
                )
            )
        )

        composeRule.setContent {
            BackOfficeTheme {
                InventoryScreen(
                    state = uiState,
                    rbac = RbacPermissions(isUnrestricted = true),
                    catalogItems = sampleItems,
                    initialKartuStokCode = null,
                    onClearInitialKartuStok = {},
                    onLoadGudangStock = { _, _, _, _ -> },
                    onLoadKartuStok = { _, _, _ -> },
                    onLoadBranchMutations = {},
                    onSubmitWarehouseMutation = { _, _ -> },
                    onSubmitBranchMutation = { _, _ -> },
                    onExportInventory = { exportedFormat = it },
                    onOpenStockOpname = { openedOpname = true },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("inv_kpi_asset").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_kpi_out").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_kpi_low").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_kpi_accuracy").assertIsDisplayed()
        composeRule.onNodeWithText("92%").assertIsDisplayed()

        composeRule.onNodeWithTag("inv_open_opname_button").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_quick_adjust_button").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_warehouse_mutation_button").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_sticky_search_bar").assertIsDisplayed()

        // Pastikan tidak ada bullet menggantung saat kodeGudang kosong
        composeRule.onAllNodesWithText("0100100174 •", substring = true).assertCountEquals(0)
        composeRule.onNodeWithText("0100100174").assertIsDisplayed()

        // Overflow menu berisi Mutasi Cabang & ekspor XLSX/CSV
        composeRule.onNodeWithTag("inv_more_actions_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("inv_menu_branch_mutation").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_menu_export_csv").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_menu_export_xlsx").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("xlsx", exportedFormat)

        composeRule.onNodeWithTag("inv_kpi_accuracy").performClick()
        assertTrue(openedOpname)
    }

    @Test
    fun inventoryScreen_quickAdjustment_requiresMandatoryReasonBeforeSubmit() {
        var submittedCode = ""
        var submittedQty = -1
        var submittedReason = ""
        var submittedNote = ""

        composeRule.setContent {
            BackOfficeTheme {
                InventoryScreen(
                    state = OperationalUiState(
                        gudangStock = listOf(
                            GudangStockRow(
                                kodeBarang = "BRG001",
                                namaBarang = "Kopi Susu Gula Aren",
                                kodeGudang = "GD01",
                                stokAkhir = 12.0,
                                satuan = "pcs"
                            )
                        )
                    ),
                    rbac = RbacPermissions(isUnrestricted = true),
                    catalogItems = sampleItems,
                    initialKartuStokCode = null,
                    onClearInitialKartuStok = {},
                    onLoadGudangStock = { _, _, _, _ -> },
                    onLoadKartuStok = { _, _, _ -> },
                    onLoadBranchMutations = {},
                    onSubmitWarehouseMutation = { _, _ -> },
                    onSubmitBranchMutation = { _, _ -> },
                    onSubmitQuickAdjustment = { _, code, qty, reason, note, done ->
                        submittedCode = code
                        submittedQty = qty
                        submittedReason = reason
                        submittedNote = note
                        done()
                    },
                    onOpenStockOpname = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("inv_quick_adjust_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("stock_adjustment_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("stock_adj_pick_BRG001").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Tanpa alasan wajib, tombol Simpan Koreksi nonaktif
        composeRule.onNodeWithTag("stock_adj_submit_btn").performScrollTo().assertIsNotEnabled()

        // Isi qty baru & pilih alasan
        val qtyInput = composeRule.onNodeWithTag("stock_adj_qty_input")
        qtyInput.performScrollTo()
        qtyInput.performTextClearance()
        qtyInput.performTextInput("10")
        composeRule.onNodeWithTag("stock_adj_reason_rusak_expired").performScrollTo().performClick()
        val noteInput = composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("stock_adj_note_input"))
        )
        noteInput.performScrollTo()
        noteInput.performTextInput("Kemasan bocor")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("stock_adj_submit_btn").performScrollTo().assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals("BRG001", submittedCode)
        assertEquals(10, submittedQty)
        assertEquals("Rusak / Expired", submittedReason)
        assertEquals("Kemasan bocor", submittedNote)
    }

    @Test
    fun moreScreen_consolidatesStokOpnameInsideInventory_andShowsDraftBadge() {
        composeRule.setContent {
            BackOfficeTheme {
                MoreScreen(
                    rbac = RbacPermissions(isUnrestricted = true),
                    stockOpnameDraftSummary = DraftBannerSummary(
                        title = "Draf Stok Opname",
                        subtitle = "3 barang belum diposting",
                        itemCount = 3
                    ),
                    onOpenModule = {}
                )
            }
        }

        composeRule.onAllNodesWithTag("more_tile_stock_opname").assertCountEquals(0)
        composeRule.onAllNodesWithTag("more_opname_draft_banner").assertCountEquals(0)
        composeRule.onNodeWithTag("more_tile_inventory").assertIsDisplayed()
        composeRule.onNodeWithText("Opname (3)").assertIsDisplayed()
    }
}
