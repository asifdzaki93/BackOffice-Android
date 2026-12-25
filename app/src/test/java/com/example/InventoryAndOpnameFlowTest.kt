package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.data.AppPreferences
import com.example.data.LocalDraftCodec
import com.example.data.MasterItemEntity
import com.example.data.StockOpnameMode
import com.example.data.api.ApiResult
import com.example.data.api.GudangStockRow
import com.example.data.api.InventoryOverviewSummary
import com.example.data.api.LowStockSuggestionRow
import com.example.data.api.OpnameScanMode
import com.example.data.api.RbacPermissions
import com.example.ui.OperationalUiState
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StockOpnameScreen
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
                    onSaveDraftJson = { savedDraft = it },
                    onScanLookup = { ApiResult.NetworkError("offline") },
                    onSubmitBatch = { _, _, _, _ -> },
                    onNotify = { _, _ -> },
                    onBack = {}
                )
            }
        }

        // Mode badge shows Hitung Buta, system stock text is completely hidden during count
        composeRule.onNodeWithTag("so_mode_badge").assertIsDisplayed()
        composeRule.onNodeWithText("Hitung Buta").assertIsDisplayed()
        composeRule.onAllNodesWithText("Sistem 25", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Sistem 12", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Cocok (", substring = true).assertCountEquals(0)

        // Decrementing an uncounted item must NOT leak system stock (starts at 0, stays 0)
        composeRule.onNodeWithTag("so_dec_btn_BRG001").performScrollTo().performClick()
        composeRule.waitForIdle()
        val draftObj = JSONObject(savedDraft)
        assertEquals(0, draftObj.getJSONObject("counts").getInt("BRG001"))

        // Increment twice -> counted = 2 (while warehouse system stock = 25 -> diff = -23)
        composeRule.onNodeWithTag("so_inc_btn_BRG001").performClick()
        composeRule.onNodeWithTag("so_inc_btn_BRG001").performClick()
        composeRule.waitForIdle()

        // Confirm sheet reveals blind reconciliation and system stock 25 -> 2
        composeRule.onNodeWithTag("so_submit_batch_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("so_confirm_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("Hasil Hitung Buta Dibuka").assertIsDisplayed()
        composeRule.onNodeWithText("Sistem 25 → Fisik 2 pcs", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("-23").assertCountEquals(2)
    }

    @Test
    fun stockOpname_partialRackScope_scopesProgressAndPersistsInDraft() {
        var savedDraft = ""

        composeRule.setContent {
            BackOfficeTheme {
                StockOpnameScreen(
                    items = sampleItems,
                    savedDraftJson = "",
                    isSubmitting = false,
                    opnameMode = StockOpnameMode.OPEN,
                    initialRackFilter = "A1",
                    onSaveDraftJson = { savedDraft = it },
                    onScanLookup = { ApiResult.NetworkError("offline") },
                    onSubmitBatch = { _, _, _, _ -> },
                    onNotify = { _, _ -> },
                    onBack = {}
                )
            }
        }

        // Only 2 items belong to Rak A1 (BRG003 in B2 is excluded)
        composeRule.onNodeWithText("Rak A1 • 0% (0/2)").assertIsDisplayed()
        composeRule.onNodeWithTag("so_lazy_list").performScrollToNode(hasTestTag("so_item_row_BRG001"))
        composeRule.onNodeWithTag("so_item_row_BRG001").assertIsDisplayed()
        composeRule.onNodeWithTag("so_lazy_list").performScrollToNode(hasTestTag("so_item_row_BRG002"))
        composeRule.onNodeWithTag("so_item_row_BRG002").assertIsDisplayed()
        composeRule.onAllNodesWithText("Beras Premium 5kg").assertCountEquals(0)

        // Counting 1 of 2 items gives 50% (1/2)
        composeRule.onNodeWithTag("so_lazy_list").performScrollToNode(hasTestTag("so_item_row_BRG001"))
        composeRule.onNodeWithTag("so_inc_btn_BRG001").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Rak A1 • 50% (1/2)").assertIsDisplayed()

        // Toggle scan mode to Input Qty and verify draft stores both scope and scanMode
        composeRule.onNodeWithTag("so_lazy_list").performScrollToNode(hasTestTag("opname_controls_header").or(hasTestTag("so_scan_mode_qty_input")))
        composeRule.onNodeWithTag("so_scan_mode_qty_input").performScrollTo().performClick()
        composeRule.waitForIdle()
        val parsed = JSONObject(savedDraft)
        assertEquals("A1", parsed.getString("rackFilter"))
        assertEquals(OpnameScanMode.QTY_INPUT.name, parsed.getString("scanMode"))

        val summary = LocalDraftCodec.summarizeStockOpnameDraft(savedDraft)
        assertTrue(summary?.subtitle?.contains("Rak A1") == true)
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

        // Default tab shows compact Gudang Stock row and quick actions
        composeRule.onNodeWithTag("inv_stock_row_BRG001").assertIsDisplayed()
        composeRule.onNodeWithTag("inv_warehouse_mutation_button").assertIsDisplayed()

        // Switch to Restok tab, select item, and create PO draft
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
                    onSaveLoyaltySettings = {},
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
}
