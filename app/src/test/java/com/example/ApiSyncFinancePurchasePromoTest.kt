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
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.test.performTextInput
import com.example.data.OperationalRepository
import com.example.data.api.ApiResult
import com.example.data.api.CartPromoBonusItem
import com.example.data.api.CartPromoResult
import com.example.data.api.CashDepositRow
import com.example.data.api.CashDepositSummary
import com.example.data.api.KasirApiClient
import com.example.data.api.RbacPermissions
import com.example.data.api.ScannedProductResult
import com.example.data.api.SetoranKasirRequest
import com.example.ui.OperationalUiState
import com.example.ui.components.PurchaseOptionalDetailsCard
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.PromoVoucherScreen
import com.example.ui.theme.BackOfficeTheme
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ApiSyncFinancePurchasePromoTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun financeScreen_depositsTab_showsOpenFirst_andLoadsSummaryOnCloseClick() {
        var summaryRequestedFor: String? = null
        val uiState = OperationalUiState(
            deposits = listOf(
                CashDepositRow(
                    noTrans = "STR-CLOSED",
                    tanggal = "2026-12-24",
                    usrId = "K01",
                    catatan = "Setoran kemarin",
                    jmlSetor = 500_000L,
                    status = "Selesai",
                    statusCode = 0
                ),
                CashDepositRow(
                    noTrans = "STR-OPEN",
                    tanggal = "2026-12-25",
                    usrId = "K02",
                    catatan = "Shift pagi aktif",
                    saldoAwal = 100_000L,
                    jmlSetor = 0L,
                    status = "Terbuka",
                    statusCode = 1
                )
            ),
            activeDepositSummary = CashDepositSummary(
                noTrans = "STR-OPEN",
                saldoAwal = 100_000L,
                totalTunai = 350_000L,
                totalKartuKredit = 75_000L,
                totalTransaksi = 12
            )
        )

        composeRule.setContent {
            BackOfficeTheme {
                FinanceScreen(
                    state = uiState,
                    rbac = RbacPermissions(isUnrestricted = true),
                    onLoadPettyCash = {},
                    onSavePettyCash = { _, _ -> },
                    onTransferCash = { _, _, _, _, _ -> },
                    onLoadDeposits = {},
                    onLoadDepositSummary = { summaryRequestedFor = it },
                    onSaveDeposit = { _, _ -> },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithText("Setoran Kasir").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("finance_open_deposit_button").assertIsDisplayed()
        composeRule.onNodeWithTag("finance_deposit_sort_dropdown").assertIsDisplayed()
        composeRule.onNodeWithTag("finance_close_deposit_STR-OPEN").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals("STR-OPEN", summaryRequestedFor)
        composeRule.onNodeWithTag("deposit_server_summary_card").assertIsDisplayed()
        composeRule.onNodeWithText("12 struk").assertIsDisplayed()
    }

    @Test
    fun financeScreen_depositDetailSheet_submitsTunaiAndKeluarWithKeterangan() {
        var submittedReq: SetoranKasirRequest? = null
        composeRule.setContent {
            BackOfficeTheme {
                FinanceScreen(
                    state = OperationalUiState(),
                    rbac = RbacPermissions(isUnrestricted = true),
                    onLoadPettyCash = {},
                    onSavePettyCash = { _, _ -> },
                    onTransferCash = { _, _, _, _, _ -> },
                    onLoadDeposits = {},
                    onSaveDeposit = { req, done ->
                        submittedReq = req
                        done()
                    },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithText("Setoran Kasir").performClick()
        composeRule.onNodeWithTag("finance_new_deposit_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("deposit_add_tunai_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("deposit_add_keluar_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("deposit_entry_nominal_1")))
            .performScrollTo().performTextInput("200000")
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("deposit_entry_note_1")))
            .performScrollTo().performTextInput("Setoran laci utama")

        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("deposit_entry_nominal_2")))
            .performScrollTo().performTextInput("25000")
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("deposit_entry_note_2")))
            .performScrollTo().performTextInput("Beli es batu")

        composeRule.onNodeWithTag("deposit_submit_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        val req = submittedReq
        assertTrue(req != null)
        assertEquals(175_000.0, req!!.jmlSetor, 0.01)
        assertEquals(2, req.denominations.size)
        val tunai = req.denominations.first { it.jenis == "Tunai" }
        val keluar = req.denominations.first { it.jenis == "Keluar" }
        assertEquals("Setoran laci utama", tunai.keterangan)
        assertEquals("Beli es batu", keluar.keterangan)
    }

    @Test
    fun purchaseOptionalDetailsCard_showsLiveRemainingCreditAndInstallmentEstimate() {
        composeRule.setContent {
            BackOfficeTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    )
                ) {
                    PurchaseOptionalDetailsCard(
                        expanded = true,
                        onToggleExpanded = {},
                        receiveImmediately = true,
                        filledCount = 2,
                        computedSubtotal = 1_000_000L,
                        grandTotal = 1_000_000L,
                        paymentMethod = "Kredit",
                        noFaktur = "",
                        onNoFakturChange = {},
                        potonganText = "",
                        onPotonganChange = {},
                        biayaLainText = "",
                        onBiayaLainChange = {},
                        jmlBayarText = "250000",
                        onJmlBayarChange = {},
                        jmlCicilanText = "3",
                        onJmlCicilanChange = {},
                        dueDateIso = "",
                        onDueDateIsoChange = {},
                        manualTotalText = "",
                        onManualTotalChange = {},
                        notes = "",
                        onNotesChange = {},
                        assignedBuyer = "",
                        buyerOptions = emptyList(),
                        onSelectBuyer = {},
                        eta = "",
                        onEtaChange = {},
                        openPdfAfterSave = false,
                        onToggleOpenPdf = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("po_credit_preview_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("po_credit_remaining_value").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Rp750.000", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("po_credit_installment_value").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Rp250.000 / bln", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun promoVoucherScreen_simulationTab_displaysMultiUnitAndCartPromoResult() {
        var scannedCode = ""
        var checkedTotal = 0L
        val state = OperationalUiState(
            simScannedProduct = ScannedProductResult(
                kodeBarang = "BRG01",
                barcode = "89912345",
                namaBarang = "Mie Instan Dus",
                satuan = "DUS",
                satuanDasar = "PCS",
                jmlKonversi = 40,
                rak = "A1",
                stokSistem = 120,
                hargaJual = 118_000L,
                sumberHarga = "Harga Level",
                bonusItems = listOf(CartPromoBonusItem("BNS1", "Saus Sachet", 2.0, "PCS"))
            ),
            simCartPromo = CartPromoResult(
                totalBelanja = 250_000L,
                diskonNominal = 15_000L,
                keterangan = "Promo Belanja ≥ 200rb"
            )
        )

        composeRule.setContent {
            BackOfficeTheme {
                PromoVoucherScreen(
                    state = state,
                    catalogItems = emptyList(),
                    onLoadPromos = {},
                    onSavePromo = { _, _ -> },
                    onLoadVouchers = {},
                    onSaveVoucher = { _, _ -> },
                    onSimScanLookup = { scannedCode = it },
                    onSimCheckCartPromo = { checkedTotal = it },
                    onBack = {}
                )
            }
        }

        // Pastikan strip KPI tipis dan 4 tab utama tampil
        composeRule.onNodeWithTag("promo_kpi_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("promo_tab_promos").assertIsDisplayed()
        composeRule.onNodeWithTag("promo_tab_vouchers").assertIsDisplayed()
        composeRule.onNodeWithTag("promo_tab_rules").assertIsDisplayed()
        composeRule.onNodeWithTag("promo_tab_redemptions").assertIsDisplayed()

        // Buka Simulasi lewat tombol ikon modal sheet di tab Promo
        composeRule.onNodeWithTag("promo_open_simulation_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("promo_sim_scan_result").assertIsDisplayed()
        composeRule.onNodeWithText("1 DUS = 40 PCS").assertIsDisplayed()
        composeRule.onNodeWithText("Harga Level").assertIsDisplayed()
        composeRule.onNodeWithText("• Saus Sachet (2 PCS)").assertIsDisplayed()

        composeRule.onNodeWithTag("promo_sim_cart_result").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Promo Belanja ≥ 200rb").assertIsDisplayed()

        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("promo_sim_barcode_input")))
            .performScrollTo().performTextInput("89912345")
        composeRule.onNodeWithTag("promo_sim_scan_btn").performScrollTo().performClick()
        assertEquals("89912345", scannedCode)

        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("promo_sim_cart_total_input")))
            .performScrollTo().performTextInput("250000")
        composeRule.onNodeWithTag("promo_sim_cart_check_btn").performScrollTo().performClick()
        assertEquals(250_000L, checkedTotal)
    }

    @Test
    fun promoVoucherScreen_rulesAndRedemptionsTabs_renderAndTriggerCallbacks() {
        var savedMonths = ""
        var redemptionsLoaded = false
        composeRule.setContent {
            BackOfficeTheme {
                PromoVoucherScreen(
                    state = OperationalUiState(),
                    catalogItems = emptyList(),
                    onSaveRules = { _, months -> savedMonths = months },
                    onLoadPromos = {},
                    onSavePromo = { _, _ -> },
                    onLoadVouchers = {},
                    onSaveVoucher = { _, _ -> },
                    onLoadRedemptions = { _, _ -> redemptionsLoaded = true },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("promo_tab_rules").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("promo_rules_tab").assertIsDisplayed()
        composeRule.onNodeWithTag("promo_rules_save_button").performClick()
        assertEquals("12", savedMonths)

        composeRule.onNodeWithTag("promo_tab_redemptions").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("promo_redemptions_tab").assertIsDisplayed()
        assertTrue(redemptionsLoaded)
    }

    @Test
    fun operationalRepository_parsesIntegerDepositStatus_andCartPromo() = runBlocking {
        val fakeInterceptor = Interceptor { chain ->
            val path = chain.request().url.encodedPath
            val json = when {
                path.endsWith("/api/cash/deposits") -> """
                    {"deposits":[
                        {"NOTRANS":"STR01","TGL_KELUAR":"2026-12-25T09:00:00","KODE_KARYAWAN":"KSR01","CATATAN":"Pagi","SALDO_AWAL":100000,"JML_SETOR":0,"STATUS":1},
                        {"NOTRANS":"STR00","TGL_MASUK":"2026-12-24T21:00:00","KODE_KARYAWAN":"KSR02","CATATAN":"Malam","JML_SETOR":450000,"STATUS":0}
                    ]}
                """.trimIndent()
                path.endsWith("/api/pos/cart-promo") -> """
                    {"DISKON_NOMINAL":10000,"KETERANGAN":"Diskon Akhir Tahun","BARANG_BONUS":[{"KODE_BARANG":"B1","NAMA_BARANG":"Gelas Promo","QTY":1,"SATUAN":"PCS"}]}
                """.trimIndent()
                else -> "{}"
            }
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(json.toResponseBody("application/json".toMediaType()))
                .build()
        }
        val apiClient = KasirApiClient(
            defaultBaseUrl = "http://localhost:5050/",
            extraInterceptor = fakeInterceptor
        )
        val repo = OperationalRepository(apiClient)

        val depRes = repo.fetchDeposits()
        assertTrue(depRes is ApiResult.Success)
        val deps = (depRes as ApiResult.Success).data
        assertEquals(2, deps.size)
        assertEquals("Terbuka", deps[0].status)
        assertEquals(1, deps[0].statusCode)
        assertEquals("KSR01", deps[0].usrId)
        assertEquals("Selesai", deps[1].status)
        assertEquals(0, deps[1].statusCode)
        assertEquals("2026-12-24", deps[1].tanggal)

        val promoRes = repo.fetchCartPromo(200_000L)
        assertTrue(promoRes is ApiResult.Success)
        val promo = (promoRes as ApiResult.Success).data
        assertEquals(10_000L, promo.diskonNominal)
        assertEquals("Diskon Akhir Tahun", promo.keterangan)
        assertEquals(1, promo.bonusItems.size)
    }
}
