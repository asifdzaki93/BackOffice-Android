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
import androidx.compose.ui.test.performTextInput
import com.example.data.CustomerEntity
import com.example.data.OperationalRepository
import com.example.data.SaleEntity
import com.example.data.api.ApiResult
import com.example.data.api.CashDepositRow
import com.example.data.api.CashReportDenomLine
import com.example.data.api.CashReportReceiptPayload
import com.example.data.api.CustomerMemberStatus
import com.example.data.api.KasirApiClient
import com.example.data.api.RbacPermissions
import com.example.data.api.ServerStoreSettings
import com.example.data.api.ThermalReceiptLineItem
import com.example.data.api.ThermalReceiptPayload
import com.example.data.api.ThermalReceiptVoucherSlip
import com.example.ui.OperationalUiState
import com.example.ui.SupervisorOverridePrompt
import com.example.ui.components.CustomerDetailSheetContent
import com.example.ui.components.EnhancedSaleDetailSheet
import com.example.ui.components.SupervisorOverrideDialog
import com.example.ui.components.formatCashReportThermalText
import com.example.ui.components.formatSaleThermalText
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.SystemSetingTab
import com.example.ui.theme.BackOfficeTheme
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ApiSyncV2EndpointsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun repository_parsesNewEndpointsAndPreservesFullStoreSettingsRawFields() = runBlocking {
        val fakeInterceptor = Interceptor { chain ->
            val path = chain.request().url.encodedPath
            val json = when {
                path.endsWith("/api/auth/verify-supervisor") -> """
                    {"data":{"VERIFIED":true,"USR_ID":"spv01","NAMA_KARYAWAN":"Budi SPV","USR_LEVEL":"Supervisor"}}
                """.trimIndent()
                path.endsWith("/api/pos/customers/C001/status") -> """
                    {"data":{"KODE_PELANGGAN":"C001","NAMA_PELANGGAN":"Siti","LEVEL":"Gold","POIN":240,"EXPIRED":"2026-12-31","IS_EXPIRED":false,"IS_BIRTHDAY_TODAY":true,"AGE":32,"BATAS_KREDIT":2000000,"PIUTANG_BERJALAN":500000,"SISA_BATAS_KREDIT":1500000}}
                """.trimIndent()
                path.endsWith("/api/pos/customers/C001/renew") -> """
                    {"success":true,"data":{"message":"Diperpanjang 12 bulan"}}
                """.trimIndent()
                path.endsWith("/api/cash/deposits/active") -> """
                    {"data":{"NOTRANS":"STR-ACT","TGL_KELUAR":"2026-12-25T08:00:00","KODE_KARYAWAN":"KSR01","SALDO_AWAL":200000,"STATUS":1}}
                """.trimIndent()
                path.endsWith("/api/cash/deposits/STR-ACT/receipt-payload") -> """
                    {"data":{"NOTRANS":"STR-ACT","NAMA_PERUSAHAAN":"Toko Maju","KODE_KARYAWAN":"KSR01","SALDO_AWAL":200000,"TOTAL_TUNAI":350000,"TOTAL_KELUAR":25000,"JML_SETOR":525000,"TOTAL_TRANSAKSI":8,"details":[{"JENIS":"Tunai","NOMINAL":500000,"JML":1,"KETERANGAN":"Uang besar"},{"JENIS":"Keluar","NOMINAL":25000,"JML":1,"KETERANGAN":"Es batu"}]}}
                """.trimIndent()
                path.endsWith("/api/pos/sales/TS001/receipt-payload") -> """
                    {"data":{"NOTRANS":"TS001","NAMA_PERUSAHAAN":"Toko Maju","FIELDNAMASTRUK":"ALIAS","TOTAL_POIN_PELANGGAN":250,"POIN_DIDAPAT":10,"GRAND_TOTAL":100000,"DIBAYAR":100000,"items":[{"NAMA_BARANG":"Kopi Bubuk 200g","ALIAS":"KOPI 200G","QTY":2,"SATUAN_JUAL":"PCS","HRG_JUAL":50000,"SUBTOTAL":100000}],"promoVoucher":{"KODE_VOUCHER":"PROMO10","NOMINAL":10000,"MIN_BELANJA":50000,"BERLAKU_SD":"2027-01-31"}}}
                """.trimIndent()
                path.endsWith("/api/app/settings") -> """
                    {"data":{"NAMA_PERUSAHAAN":"Toko Maju","ALAMAT":"Jl. Merdeka 10","KOTA":"Semarang","TELP":"024-111","FIELDNAMASTRUK":"ALIAS","GUDANG_DEFAULT":"GD02","AKTIF_PROMO":1,"IJIN_STOKMIN":0,"PEMBULATAN":100,"CUSTOM_EXTRA_COL":"KEEP_ME"}}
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
        val repo = OperationalRepository(
            KasirApiClient(defaultBaseUrl = "http://localhost:5050/", extraInterceptor = fakeInterceptor)
        )

        val spv = (repo.verifySupervisor("spv01", "secret", "Retur Penjualan") as ApiResult.Success).data
        assertTrue(spv.verified)
        assertEquals("Budi SPV", spv.nama)
        assertEquals("Supervisor", spv.usrLevel)

        val member = (repo.fetchCustomerStatus("C001") as ApiResult.Success).data
        assertEquals("Gold", member.level)
        assertTrue(member.isBirthdayToday)
        assertEquals(32, member.age)
        assertEquals(1_500_000L, member.sisaBatasKredit)

        val renew = repo.renewCustomerMember("C001", 12)
        assertTrue(renew is ApiResult.Success)

        val active = (repo.fetchActiveDeposit() as ApiResult.Success).data
        assertNotNull(active)
        assertEquals("STR-ACT", active!!.noTrans)
        assertEquals(200_000L, active.saldoAwal)

        val cashReceipt = (repo.fetchDepositReceiptPayload("STR-ACT") as ApiResult.Success).data
        assertEquals(1, cashReceipt.tunaiLines.size)
        assertEquals(1, cashReceipt.keluarLines.size)
        assertTrue(formatCashReportThermalText(cashReceipt).contains("Es batu"))

        val saleReceipt = (repo.fetchSaleReceiptPayload("TS001") as ApiResult.Success).data
        assertEquals("ALIAS", saleReceipt.fieldNamaStruk)
        assertEquals(250, saleReceipt.totalPoinPelanggan)
        assertEquals("PROMO10", saleReceipt.promoVoucher?.kodeVoucher)
        val formattedSale = formatSaleThermalText(saleReceipt)
        assertTrue(formattedSale.contains("KOPI 200G"))
        assertTrue(formattedSale.contains("PROMO10"))

        val settings = (repo.fetchStoreSettings() as ApiResult.Success).data
        assertEquals("Toko Maju", settings.namaPerusahaan)
        assertEquals("ALIAS", settings.fieldNamaStruk)
        assertEquals("GD02", settings.gudangDefault)
        assertEquals("100", settings.pembulatan)
        val payload = settings.toAtomicPayload()
        assertEquals("KEEP_ME", payload["CUSTOM_EXTRA_COL"])
        assertEquals("100", payload["pembulatan"])
        assertTrue(payload.size >= 40)
    }

    @Test
    fun supervisorOverrideDialog_submitsCredentialsWithoutChangingSession() {
        var submittedId = ""
        var submittedPwd = ""
        composeRule.setContent {
            BackOfficeTheme {
                SupervisorOverrideDialog(
                    prompt = SupervisorOverridePrompt(
                        actionLabel = "Retur Penjualan",
                        description = "Butuh approval supervisor",
                        onAuthorized = {}
                    ),
                    isVerifying = false,
                    errorMessage = null,
                    onDismiss = {},
                    onSubmit = { id, pwd ->
                        submittedId = id
                        submittedPwd = pwd
                    }
                )
            }
        }

        composeRule.onNodeWithTag("supervisor_override_dialog").assertIsDisplayed()
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("supervisor_id_input")))
            .performTextInput("spv01")
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("supervisor_password_input")))
            .performTextInput("rahasia123")
        composeRule.onNodeWithTag("supervisor_submit_button").performClick()

        assertEquals("spv01", submittedId)
        assertEquals("rahasia123", submittedPwd)
    }

    @Test
    fun customerDetailSheet_showsBirthdayBanner_creditRemaining_andRenews12Months() {
        var renewedMonths = 0
        val customer = CustomerEntity(
            id = "C001",
            name = "Siti Rahma",
            phone = "08123456789",
            tier = "Gold",
            points = 100,
            creditLimit = 2_000_000L,
            balance = 500_000L,
            expiryDate = "2026-12-31"
        )
        val status = CustomerMemberStatus(
            kodePelanggan = "C001",
            namaPelanggan = "Siti Rahma",
            level = "Platinum",
            poin = 240,
            expiredDate = "2026-12-31",
            isExpired = false,
            isBirthdayToday = true,
            age = 30,
            batasKredit = 2_000_000L,
            piutangBerjalan = 500_000L,
            sisaBatasKredit = 1_500_000L
        )
        composeRule.setContent {
            BackOfficeTheme {
                CustomerDetailSheetContent(
                    customer = customer,
                    memberStatus = status,
                    onRenewMember = { _, m -> renewedMonths = m },
                    onEdit = {}
                )
            }
        }

        composeRule.onNodeWithTag("customer_birthday_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("customer_credit_remaining_box").assertIsDisplayed()
        composeRule.onNodeWithText("240 poin").assertIsDisplayed()
        composeRule.onNodeWithTag("customer_detail_extend_btn").performClick()
        composeRule.onNodeWithTag("customer_renew_12m_btn").performClick()
        assertEquals(12, renewedMonths)
    }

    @Test
    fun financeScreen_showsActiveDepositBanner_andOpensCashReportThermalSheet() {
        var loadedReceiptNo = ""
        val active = CashDepositRow(
            noTrans = "STR-ACT",
            tanggal = "2026-12-25",
            usrId = "KSR01",
            catatan = "Shift Pagi",
            saldoAwal = 200_000L,
            jmlSetor = 0L,
            status = "Terbuka",
            statusCode = 1
        )
        val receipt = CashReportReceiptPayload(
            noTrans = "STR-ACT",
            storeName = "Toko Maju",
            kasir = "KSR01",
            status = "Terbuka",
            saldoAwal = 200_000L,
            totalTunai = 300_000L,
            totalKeluar = 25_000L,
            totalSetor = 475_000L,
            keluarLines = listOf(CashReportDenomLine("Keluar", "Keluar", 25_000L, 1, 25_000L, "Es batu"))
        )
        composeRule.setContent {
            BackOfficeTheme {
                FinanceScreen(
                    state = OperationalUiState(
                        deposits = listOf(active),
                        activeDeposit = active,
                        depositReceiptPayload = receipt
                    ),
                    rbac = RbacPermissions(isUnrestricted = true),
                    onLoadPettyCash = {},
                    onSavePettyCash = { _, _ -> },
                    onTransferCash = { _, _, _, _, _ -> },
                    onLoadDeposits = {},
                    onLoadDepositReceipt = { loadedReceiptNo = it },
                    onSaveDeposit = { _, _ -> },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithText("Setoran Kasir").performClick()
        composeRule.onNodeWithTag("finance_active_deposit_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("finance_receipt_deposit_STR-ACT").performClick()
        assertEquals("STR-ACT", loadedReceiptNo)
        composeRule.onNodeWithTag("thermal_receipt_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("thermal_receipt_paper").assertIsDisplayed()
    }

    @Test
    fun saleDetailSheet_showsBothThermalReceiptAndPdfButtons() {
        var thermalClicked = false
        var pdfClicked = false
        val sale = SaleEntity(
            id = "TS100",
            customer = "Tunai",
            dateIso = "2026-12-25",
            cashier = "KSR01",
            method = "Tunai",
            status = "Lunas",
            discount = 0L,
            tax = 0L,
            total = 50_000L,
            itemsSummary = "Kopi (1 x 50000)"
        )
        composeRule.setContent {
            BackOfficeTheme {
                EnhancedSaleDetailSheet(
                    sale = sale,
                    installments = emptyList(),
                    onPrintPdf = { pdfClicked = true },
                    onOpenThermalReceipt = { thermalClicked = true },
                    onOpenReturn = {},
                    onOpenInstallment = {},
                    onClose = {}
                )
            }
        }

        composeRule.onNodeWithTag("sale_detail_thermal_receipt").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("sale_detail_print_pdf").assertIsDisplayed().performClick()
        assertTrue(thermalClicked)
        assertTrue(pdfClicked)
    }

    @Test
    fun systemSetingTab_displaysAccordionGroups_andSavesAtomically() {
        var saved: ServerStoreSettings? = null
        val initial = ServerStoreSettings(
            namaPerusahaan = "Toko Awal",
            fieldNamaStruk = "ALIAS",
            gudangDefault = "GD01",
            pembulatan = "100",
            poinDariTotalJual = "25000",
            nilaiSatuPoin = "500",
            minBeliVoucher = "75000",
            masaAktifMemberBulan = "24",
            rawFields = mapOf("EXTRA_FLAG" to "1")
        )
        assertEquals(3, com.example.ui.components.SettingsTab.entries.size)
        composeRule.setContent {
            BackOfficeTheme {
                SystemSetingTab(
                    settings = initial,
                    isLoading = false,
                    isSaving = false,
                    canEdit = true,
                    onLoad = {},
                    onSave = { saved = it }
                )
            }
        }

        composeRule.onNodeWithTag("settings_system_tab").assertIsDisplayed()
        composeRule.onNodeWithTag("seting_group_profile").assertIsDisplayed()
        composeRule.onNodeWithTag("seting_group_receipt").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("seting_group_flags").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("seting_save_atomic_button").performClick()

        val savedSettings = requireNotNull(saved)
        assertEquals("Toko Awal", savedSettings.namaPerusahaan)
        assertEquals("ALIAS", savedSettings.fieldNamaStruk)
        val payload = savedSettings.toAtomicPayload()
        assertEquals("1", payload["EXTRA_FLAG"])
        assertEquals("25000", payload["poinDariTotalJual"])
        assertEquals("500", payload["nilaiSatuPoin"])
        assertEquals("75000", payload["minBeliVoucher"])
        assertEquals("24", payload["masaAktifMemberBulan"])
    }
}
