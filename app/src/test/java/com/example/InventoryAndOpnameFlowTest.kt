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
import com.example.ui.screens.InventoryTopAction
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
        composeRule.onNodeWithTag("inv_filter_sheet_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("inv_filter_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_status_filter_all").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_stock_sort_dropdown").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("inv_filter_apply_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("inv_tab_restock_po").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("inv_restock_suggestions_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("inv_restock_suggestions_page").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_restock_filter_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("inv_restock_filter_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_restock_stock_lt_input").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_restock_stock_gt_input").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_restock_supplier_filter").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_restock_group_filter").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_restock_sort_filter").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("inv_restock_filter_apply_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("inv_restock_filter_sheet").assertCountEquals(0)
        composeRule.onNodeWithTag("inv_restock_row_BRG003").assertIsDisplayed()
        // Ubah jumlah order dari default 6 menjadi 7 lewat stepper '+'
        composeRule.onNodeWithTag("inv_restock_qty_inc_BRG003").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("inv_restock_qty_btn_BRG003", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("inv_restock_row_BRG003").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("+7", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("inv_restock_create_po_btn").assertIsEnabled().performClick()

        assertEquals(1, createdPoRows.size)
        assertEquals("BRG003", createdPoRows.first().kodeBarang)
        assertEquals(7, createdPoRows.first().suggestedQty)
    }

    @Test
    fun restockSuggestions_enrichesSupplierFromCatalog_andSupportsAllSortModes() {
        val catalog = listOf(
            MasterItemEntity(id = "A1", name = "Biskuit", sku = "SKU-A1", category = "Snack", stock = 0, supplier = "PT Indofood", minStock = 10, price = 5000L, cost = 3000L),
            MasterItemEntity(id = "A2", name = "Air Mineral", sku = "SKU-A2", category = "Minuman", stock = -5, supplier = "PT Aqua", minStock = 20, price = 4000L, cost = 2000L),
            MasterItemEntity(id = "A3", name = "Cokelat", sku = "SKU-A3", category = "Snack", stock = 2, supplier = "PT Mayora", minStock = 5, price = 8000L, cost = 5000L)
        ).associateBy { it.id.uppercase() }

        val raw = listOf(
            LowStockSuggestionRow(kodeBarang = "A1", namaBarang = "Biskuit", satuan = "PCS", stokAkhir = 0, stokMin = 10, suggestedQty = 15, hargaBeli = 3000L, pemasok = "-"),
            LowStockSuggestionRow(kodeBarang = "A2", namaBarang = "Air Mineral", satuan = "PCS", stokAkhir = -5, stokMin = 20, suggestedQty = 30, hargaBeli = 2000L, pemasok = ""),
            LowStockSuggestionRow(kodeBarang = "A3", namaBarang = "Cokelat", satuan = "PCS", stokAkhir = 2, stokMin = 5, suggestedQty = 5, hargaBeli = 5000L, pemasok = "-")
        )
        val enriched = com.example.ui.screens.InventoryStockRules.enrichSuggestionsWithCatalog(raw, catalog)
        assertEquals("PT Indofood", enriched[0].pemasok)
        assertEquals("PT Aqua", enriched[1].pemasok)
        assertEquals("PT Mayora", enriched[2].pemasok)

        val byCritical = com.example.ui.screens.InventoryStockRules.filterAndSortRestockSuggestions(
            enriched, "Semua", "", com.example.ui.screens.RestockSortOption.CRITICAL
        )
        assertEquals(listOf("A2", "A1", "A3"), byCritical.map { it.kodeBarang })

        val byName = com.example.ui.screens.InventoryStockRules.filterAndSortRestockSuggestions(
            enriched, "Semua", "", com.example.ui.screens.RestockSortOption.NAME_ASC
        )
        assertEquals(listOf("A2", "A1", "A3"), byName.map { it.kodeBarang })

        // Override qty A3 menjadi 100 agar naik ke peringkat 1 saat sort ORDER_QTY_DESC
        val byQty = com.example.ui.screens.InventoryStockRules.filterAndSortRestockSuggestions(
            enriched, "Semua", "", com.example.ui.screens.RestockSortOption.ORDER_QTY_DESC,
            overrideQtyByCode = mapOf("A3" to 100)
        )
        assertEquals(listOf("A3", "A2", "A1"), byQty.map { it.kodeBarang })

        val bySupplier = com.example.ui.screens.InventoryStockRules.filterAndSortRestockSuggestions(
            enriched, "Semua", "", com.example.ui.screens.RestockSortOption.SUPPLIER_ASC
        )
        assertEquals(listOf("A2", "A1", "A3"), bySupplier.map { it.kodeBarang })

        val filteredSup = com.example.ui.screens.InventoryStockRules.filterAndSortRestockSuggestions(
            enriched, "PT Mayora", "", com.example.ui.screens.RestockSortOption.CRITICAL
        )
        assertEquals(listOf("A3"), filteredSup.map { it.kodeBarang })
    }

    @Test
    fun bulkStockThresholdSheet_validatesRange_andSubmitsOnlyFilledFields() {
        var submitted: Triple<Int?, Int?, Int?>? = null
        composeRule.setContent {
            BackOfficeTheme {
                com.example.ui.screens.BulkStockThresholdSheet(
                    selectedCount = 12,
                    isSubmitting = false,
                    onDismiss = {},
                    onSubmit = { min, max, reorder -> submitted = Triple(min, max, reorder) }
                )
            }
        }
        composeRule.onNodeWithTag("bulk_stock_threshold_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("bulk_threshold_submit_btn").assertIsNotEnabled()

        // Invalid: max < min
        composeRule.onNodeWithTag("bulk_threshold_min_input").performTextInput("20")
        composeRule.onNodeWithTag("bulk_threshold_max_input").performTextInput("10")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bulk_threshold_submit_btn").assertIsNotEnabled()

        // Kosongkan max -> hanya minStock yang diubah (parsial)
        composeRule.onNodeWithTag("bulk_threshold_max_input").performTextClearance()
        composeRule.onNodeWithTag("bulk_threshold_reorder_input").performTextInput("50")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bulk_threshold_submit_btn").assertIsEnabled().performClick()
        assertEquals(Triple(20, null, 50), submitted)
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

        composeRule.onNodeWithTag("inv_kpi_total_sku").assertIsDisplayed()
        composeRule.onNodeWithText("Total SKU").assertIsDisplayed()
        composeRule.onAllNodesWithText("Nilai Aset", substring = true).assertCountEquals(0)
        composeRule.onNodeWithTag("inv_kpi_out").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_kpi_low").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("inv_kpi_accuracy").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("92%").assertIsDisplayed()

        composeRule.onNodeWithTag("inv_pivot_tabs").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_sticky_search_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_filter_sheet_button").assertIsDisplayed()

        // Pastikan tidak ada bullet menggantung saat kodeGudang kosong
        composeRule.onAllNodesWithText("0100100174 •", substring = true).assertCountEquals(0)
        composeRule.onNodeWithText("0100100174", substring = true).assertIsDisplayed()

        // Ketuk Akurasi membuka Stok Opname
        composeRule.onNodeWithTag("inv_kpi_accuracy").performScrollTo().performClick()
        assertTrue(openedOpname)
    }

    @Test
    fun hybridWarehouseMerge_combinesLocalMasterAndCache_andSelectsThousands() {
        val largeCatalog = (1..1200).map { idx ->
            MasterItemEntity(
                id = "BRG%04d".format(idx),
                name = "Produk Gudang $idx",
                sku = "SKU-%04d".format(idx),
                category = "Umum",
                groupName = if (idx % 2 == 0) "Minuman" else "Snack",
                rack = "R${(idx % 10) + 1}",
                price = 15000L,
                cost = 10000L,
                stock = if (idx % 5 == 0) 0 else 10,
                minStock = 5,
                unit = "PCS"
            )
        }
        val cache = listOf(
            com.example.data.GudangStockCacheEntity(
                kodeBarang = "BRG0001",
                kodeGudang = "GD01",
                warehouseLabel = "Gudang Utama",
                namaBarang = "Produk Gudang 1",
                stokAkhir = 4.0,
                satuan = "PCS"
            ),
            com.example.data.GudangStockCacheEntity(
                kodeBarang = "BRG0001",
                kodeGudang = "GD02",
                warehouseLabel = "Toko Depan",
                namaBarang = "Produk Gudang 1",
                stokAkhir = 6.0,
                satuan = "PCS"
            )
        )
        val mergedAll = com.example.ui.screens.InventoryStockRules.mergeCatalogWithWarehouseCache(
            catalogItems = largeCatalog,
            cacheRows = cache,
            selectedWarehouseCode = null,
            cacheCompleted = true
        )
        assertEquals(1200, mergedAll.size)
        val row1All = mergedAll.first { it.kodeBarang == "BRG0001" }
        assertEquals(10.0, row1All.stokAkhir, 0.001)
        assertEquals("2 Gudang", row1All.kodeGudang)

        val mergedGd01 = com.example.ui.screens.InventoryStockRules.mergeCatalogWithWarehouseCache(
            catalogItems = largeCatalog,
            cacheRows = cache,
            selectedWarehouseCode = "GD01",
            selectedWarehouseLabel = "Gudang Utama",
            cacheCompleted = true
        )
        assertEquals(1200, mergedGd01.size)
        assertEquals(4.0, mergedGd01.first { it.kodeBarang == "BRG0001" }.stokAkhir, 0.001)
        // Barang tanpa entri GD01 saat cache selesai dihitung 0 di gudang tersebut
        assertEquals(0.0, mergedGd01.first { it.kodeBarang == "BRG0002" }.stokAkhir, 0.001)

        val kpi = com.example.ui.screens.InventoryStockRules.computeWarehouseKpi(
            mergedRows = mergedAll,
            catalogByCode = largeCatalog.associateBy { it.id.uppercase() }
        )
        assertEquals(1200, kpi.totalSkuCount)
        assertEquals(240, kpi.outOfStockCount)
    }

    @Test
    fun inventoryOverflowMenu_containsOpnameAndExportsXlsx() {
        var exportedAction: com.example.ui.screens.InventoryTopAction? = null
        composeRule.setContent {
            BackOfficeTheme {
                androidx.compose.foundation.layout.Column {
                    com.example.ui.screens.InventoryOverflowMenuItems(
                        rbac = RbacPermissions(isUnrestricted = true),
                        isExcelDownloading = false,
                        isSubmitting = false,
                        onDismiss = {},
                        onAction = { exportedAction = it }
                    )
                }
            }
        }
        composeRule.onNodeWithTag("inv_menu_opname").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_menu_quick_adjust").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_menu_warehouse_mutation").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_menu_branch_mutation").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_menu_export_csv").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_menu_export_xlsx").assertIsDisplayed().performClick()
        assertEquals(com.example.ui.screens.InventoryTopAction.EXPORT_XLSX, exportedAction)
    }

    @Test
    fun inventoryScreen_quickAdjustment_requiresMandatoryReasonBeforeSubmit() {
        var submittedCode = ""
        var submittedQty = -1
        var submittedReason = ""
        var submittedNote = ""

        var pendingTopAction by mutableStateOf<InventoryTopAction?>(InventoryTopAction.QUICK_ADJUST)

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
                    pendingTopAction = pendingTopAction,
                    onConsumeTopAction = { pendingTopAction = null },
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
