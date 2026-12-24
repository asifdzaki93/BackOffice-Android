package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.data.MasterItemEntity
import com.example.data.api.BundleComponentRequest
import com.example.data.api.BundleComponentRow
import com.example.data.api.BundleSummary
import com.example.data.api.ItemAdvancedDetail
import com.example.ui.ActiveSheet
import com.example.ui.components.BundleEditorSheetContent
import com.example.ui.components.ItemEditorSheetContent
import com.example.ui.components.PluLookupResult
import com.example.ui.components.ProductDetailSheetContent
import com.example.ui.theme.BackOfficeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BundleEditorSheetUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val parentBundle = MasterItemEntity(
        id = "PKT001",
        sku = "PKT001",
        name = "Paket Astrojoy",
        unit = "BKS",
        itemType = "Barang Gabungan",
        category = "TOKO",
        groupName = "JAJAN DEPAN",
        price = 75_000L,
        cost = 50_000L,
        stock = 0
    )

    private val componentA = MasterItemEntity(
        id = "BRG001",
        sku = "BRG001",
        name = "Wafer Cokelat",
        unit = "PCS",
        itemType = "Barang",
        category = "TOKO",
        groupName = "SNACK",
        price = 15_000L,
        cost = 10_000L,
        stock = 12
    )

    private val componentB = MasterItemEntity(
        id = "BRG002",
        sku = "BRG002",
        name = "Susu Kotak",
        unit = "KOTAK",
        itemType = "Barang",
        category = "TOKO",
        groupName = "MINUMAN",
        price = 12_000L,
        cost = 8_000L,
        stock = 6
    )

    private val nestedBundle = MasterItemEntity(
        id = "PKT002",
        sku = "PKT002",
        name = "Paket Promo Lain",
        unit = "PKT",
        itemType = "Barang Gabungan",
        category = "TOKO",
        groupName = "PROMO",
        price = 30_000L,
        cost = 20_000L,
        stock = 2
    )

    private val initialAdv = ItemAdvancedDetail(
        kodeBarang = "PKT001",
        bundleComponents = listOf(
            BundleComponentRow(
                kodeBarang = "BRG001",
                namaBarang = "Wafer Cokelat",
                jml = 2.0,
                satuan = "PCS",
                hrgBeli = 10_000L,
                stok = 12.0,
                subtotalHpp = 20_000L,
                maxPackages = 6,
                isStockBottleneck = true,
                jenis = "Barang"
            )
        ),
        bundleSummary = BundleSummary(
            componentCount = 1,
            totalEstimatedHpp = 20_000L,
            hargaJual = 75_000L,
            estimatedProfit = 55_000L,
            estimatedMarginPercent = 73.3,
            effectiveBundleStock = 6,
            bottleneckKode = "BRG001",
            bottleneckNama = "Wafer Cokelat"
        ),
        effectiveBundleStock = 6
    )

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun itemEditor_openManageBundle_switchesToStickyEditor_andSavesAndReturnsToItemEditor() {
        var activeSheet by mutableStateOf<ActiveSheet>(ActiveSheet.ItemEditor(parentBundle))
        var savedComponents: List<BundleComponentRequest>? = null
        var savedSyncHpp: Boolean? = null
        val catalog = listOf(parentBundle, componentA, componentB, nestedBundle)

        composeRule.setContent {
            BackOfficeTheme {
                ModalBottomSheet(
                    onDismissRequest = {},
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ) {
                    val sheet = activeSheet
                    if (sheet is ActiveSheet.BundleEditor) {
                        BundleEditorSheetContent(
                            item = sheet.item,
                            initialDetail = sheet.initialDetail,
                            catalogItems = catalog,
                            onCancel = {
                                activeSheet = if (sheet.returnToItemEditor) {
                                    ActiveSheet.ItemEditor(sheet.item)
                                } else {
                                    ActiveSheet.ItemDetail(sheet.item)
                                }
                            },
                            onSave = { req, syncHpp ->
                                savedComponents = req
                                savedSyncHpp = syncHpp
                                activeSheet = if (sheet.returnToItemEditor) {
                                    ActiveSheet.ItemEditor(sheet.item)
                                } else {
                                    ActiveSheet.ItemDetail(sheet.item)
                                }
                            }
                        )
                        return@ModalBottomSheet
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 18.dp, end = 18.dp, bottom = 24.dp)
                    ) {
                        when (sheet) {
                            is ActiveSheet.ItemEditor -> ItemEditorSheetContent(
                                item = sheet.item,
                                supplierOptions = listOf("PT Sumber"),
                                catalogItems = catalog,
                                onGenerateCode = { _, _ -> PluLookupResult(code = "NEW01") },
                                onLoadAdvancedDetail = { initialAdv },
                                onOpenBundleEditor = sheet.item?.let { target ->
                                    { adv ->
                                        activeSheet = ActiveSheet.BundleEditor(
                                            item = target,
                                            initialDetail = adv,
                                            returnToItemEditor = true
                                        )
                                    }
                                },
                                onCancel = {},
                                onSave = { _, _ -> }
                            )
                            else -> Unit
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("item_editor_manage_bundle_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        // Verifikasi drawer Editor Komponen terbuka tanpa crash dan footer Simpan terlihat
        composeRule.onNodeWithTag("bundle_editor_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("bundle_editor_save_button").assertIsDisplayed()

        // Cari dan uji blokir sesama Barang Gabungan (PKT002) tanpa crash
        val searchField = composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("bundle_editor_search_input"))
        )
        searchField.performTextInput("Promo")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bundle_search_candidate_PKT002").performClick()
        composeRule.waitForIdle()

        // Cari dan tambahkan komponen baru (BRG002)
        searchField.performTextClearance()
        searchField.performTextInput("Susu")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bundle_search_candidate_BRG002").performClick()
        composeRule.waitForIdle()

        // Tambah qty BRG002 menjadi 2 dan aktifkan toggle syncHpp
        composeRule.onNodeWithTag("bundle_inc_BRG002").performScrollTo().performClick()
        composeRule.onNodeWithTag("bundle_editor_sync_hpp_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Simpan komponen dan pastikan kembali ke Form Edit Barang
        composeRule.onNodeWithTag("bundle_editor_save_button").performClick()
        composeRule.waitForIdle()

        assertEquals(true, savedSyncHpp)
        assertEquals(2, savedComponents?.size)
        assertEquals(2.0, savedComponents?.firstOrNull { it.kodeBarang == "BRG002" }?.jml ?: 0.0, 0.001)
        assertTrue(activeSheet is ActiveSheet.ItemEditor)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun productDetail_openAturKomponen_andCancel_returnsToItemDetailWithoutCrash() {
        var activeSheet by mutableStateOf<ActiveSheet>(ActiveSheet.ItemDetail(parentBundle))
        val catalog = listOf(parentBundle, componentA, componentB)

        composeRule.setContent {
            BackOfficeTheme {
                ModalBottomSheet(
                    onDismissRequest = {},
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ) {
                    val sheet = activeSheet
                    if (sheet is ActiveSheet.BundleEditor) {
                        BundleEditorSheetContent(
                            item = sheet.item,
                            initialDetail = sheet.initialDetail,
                            catalogItems = catalog,
                            onCancel = {
                                activeSheet = if (sheet.returnToItemEditor) {
                                    ActiveSheet.ItemEditor(sheet.item)
                                } else {
                                    ActiveSheet.ItemDetail(sheet.item)
                                }
                            },
                            onSave = { _, _ -> }
                        )
                        return@ModalBottomSheet
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 18.dp, end = 18.dp, bottom = 24.dp)
                    ) {
                        when (sheet) {
                            is ActiveSheet.ItemDetail -> ProductDetailSheetContent(
                                item = sheet.item,
                                catalogItems = catalog,
                                onLoadAdvancedDetail = { initialAdv },
                                onManageBundle = { adv ->
                                    activeSheet = ActiveSheet.BundleEditor(
                                        item = sheet.item,
                                        initialDetail = adv,
                                        returnToItemEditor = false
                                    )
                                },
                                onEdit = {},
                                onViewKartuStok = {},
                                onPrintLabel = {}
                            )
                            else -> Unit
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("product_detail_manage_bundle_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("bundle_editor_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("bundle_editor_cancel_button").performClick()
        composeRule.waitForIdle()

        assertTrue(activeSheet is ActiveSheet.ItemDetail)
        composeRule.onNodeWithTag("product_detail_sheet").assertIsDisplayed()
    }
}
