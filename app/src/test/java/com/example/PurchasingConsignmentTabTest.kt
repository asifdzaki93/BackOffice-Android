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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.DraftBannerSummary
import com.example.data.api.ConsignmentRow
import com.example.ui.MainUiState
import com.example.ui.PurchasingTab
import com.example.ui.screens.PurchasingScreen
import com.example.ui.theme.BackOfficeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class PurchasingConsignmentTabTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleConsignments = listOf(
        ConsignmentRow(
            kodeBarang = "KSN01",
            namaBarang = "Keripik Pisang Manis",
            kodePemasok = "SUP1",
            namaPemasok = "PT Maju Jaya",
            stok = 12.0,
            satuan = "pcs",
            hargaBeli = 10_000L,
            nilaiStok = 120_000L
        ),
        ConsignmentRow(
            kodeBarang = "KSN02",
            namaBarang = "Kacang Bawang Gurih",
            kodePemasok = "SUP2",
            namaPemasok = "CV Sentosa",
            stok = 0.0,
            satuan = "pcs",
            hargaBeli = 15_000L,
            nilaiStok = 0L
        )
    )

    @Test
    fun consignmentTab_showsDedicatedKpis_hidesGrnBanner_usesIndependentSearch_andOpensFilterSheet() {
        var poSearchCalls = 0
        var lastPoSearch = ""
        val grnBanner = DraftBannerSummary(
            title = "Draf Penerimaan Barang",
            subtitle = "2 item belum disimpan",
            itemCount = 2
        )

        composeRule.setContent {
            var uiState by mutableStateOf(
                MainUiState(
                    purchasingTab = PurchasingTab.CONSIGNMENT,
                    poSearch = "PO-AWAL"
                )
            )
            BackOfficeTheme {
                PurchasingScreen(
                    uiState = uiState,
                    purchaseOrders = emptyList(),
                    purchaseReturns = emptyList(),
                    onSelectTab = { uiState = uiState.copy(purchasingTab = it) },
                    onSearchChange = {
                        poSearchCalls++
                        lastPoSearch = it
                        uiState = uiState.copy(poSearch = it)
                    },
                    onOpenFilterDrawer = {},
                    onQuickFilterPoStatus = {},
                    onResetFilters = {},
                    onPoClick = {},
                    onReturnClick = {},
                    onToggleSelection = {},
                    onSelectAllVisible = {},
                    onClearSelection = {},
                    goodsReceiptDraftSummary = grnBanner,
                    consignments = sampleConsignments,
                    isConsignmentsLoading = false,
                    consignmentError = null
                )
            }
        }

        // GRN banner & PO KPIs must stay hidden on Consignment tab
        composeRule.onAllNodesWithTag("grn_draft_banner_card").assertCountEquals(0)
        composeRule.onAllNodesWithTag("kpi_po_waiting").assertCountEquals(0)
        composeRule.onAllNodesWithTag("kpi_po_debt").assertCountEquals(0)

        // Dedicated Consignment KPIs must be visible
        composeRule.onNodeWithTag("kpi_consign_value").assertIsDisplayed()
        composeRule.onNodeWithTag("kpi_consign_in_stock").assertIsDisplayed()
        composeRule.onNodeWithTag("kpi_consign_out_of_stock").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("kpi_consign_supplier").performScrollTo().assertIsDisplayed()

        // Tapping KPI Habis filters to KSN02 only and displays active chip
        composeRule.onNodeWithTag("kpi_consign_out_of_stock").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("consignment_active_filter_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("consignment_chip_stock").assertIsDisplayed()
        composeRule.onAllNodesWithTag("consignment_item_card_KSN01").assertCountEquals(0)
        composeRule.onNodeWithTag("consignment_item_card_KSN02").performScrollTo().assertIsDisplayed()

        // Dismiss chip restores both items
        composeRule.onNodeWithTag("consignment_chip_stock").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("consignment_item_card_KSN01").assertCountEquals(1)
        composeRule.onAllNodesWithTag("consignment_item_card_KSN02").assertCountEquals(1)

        // Consignment search stays completely independent from PO search
        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("consignment_search_input"))
        ).performTextInput("Keripik")
        composeRule.waitForIdle()
        assertEquals(0, poSearchCalls)
        assertEquals("", lastPoSearch)
        composeRule.onNodeWithTag("consignment_item_card_KSN01").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("consignment_item_card_KSN02").assertCountEquals(0)

        // Inline Filter button opens ConsignmentFilterSheet with stock, supplier, sort, refresh
        composeRule.onNodeWithTag("consignment_filter_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("consignment_filter_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("consignment_stock_filter_all").assertIsDisplayed()
        composeRule.onNodeWithTag("consignment_stock_filter_in_stock").assertIsDisplayed()
        composeRule.onNodeWithTag("consignment_stock_filter_out_of_stock").assertIsDisplayed()
        composeRule.onNodeWithTag("consignment_supplier_dropdown").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("consignment_sort_dropdown").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("consignment_refresh_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("consignment_filter_reset_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("consignment_filter_apply_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("consignment_filter_sheet").assertCountEquals(0)

        // Selecting an item reveals sticky selection bar
        composeRule.onNodeWithTag("consignment_item_card_KSN01").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("consignment_selection_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("consignment_settle_batch_btn").assertIsDisplayed()
    }
}
