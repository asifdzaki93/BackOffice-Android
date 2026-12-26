package com.example

import com.example.data.CustomerEntity
import com.example.data.OperationalRepository
import com.example.data.api.ApiResult
import com.example.data.api.CreateSaleRequest
import com.example.data.api.KasirApiClient
import com.example.data.api.KasirDtoMappers
import com.example.data.api.PromoCategory
import com.example.data.api.ServiceInstallmentPayRequest
import com.example.data.api.validateDiscountAndVoucher
import com.example.data.fetchConsignments
import com.example.data.fetchItemHistoryReport
import com.example.data.fetchLoyaltyRedemptionsReport
import com.example.data.fetchSalesmanCommissionReport
import com.example.data.fetchServiceOrdersReport
import com.example.data.fetchStockAdjustmentDetail
import com.example.data.fetchStockAdjustments
import com.example.data.fetchWarehouseMutationDetail
import com.example.data.fetchWarehouseMutations
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KasirV2AlignmentTest {

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    @Test
    fun upsertCustomerRequest_sendsNullPointsOnEdit_andIncludesOnCreate() {
        val entity = CustomerEntity(
            id = "C100",
            name = "Budi Santoso",
            phone = "08123456789",
            tier = "Level 1",
            points = 250
        )
        val editReq = KasirDtoMappers.toUpsertCustomerRequest(entity, includePoints = false)
        assertNull("Editing customer profile must send poin = null", editReq.poin)

        val createReq = KasirDtoMappers.toUpsertCustomerRequest(entity, includePoints = true)
        assertEquals(250, createReq.poin)
    }

    @Test
    fun createSaleRequest_validatesVoucherAndDiscountMutualExclusion_andOverrideFlag() {
        val validVoucherOnly = CreateSaleRequest(nilaiVoucher = 10_000.0, allowOverCreditLimit = true)
        assertNull(validVoucherOnly.validateDiscountAndVoucher())

        val invalidPct = CreateSaleRequest(nilaiVoucher = 10_000.0, diskonPersen = 5.0)
        assertNotNull(invalidPct.validateDiscountAndVoucher())

        val invalidRp = CreateSaleRequest(nilaiVoucher = 10_000.0, potongan = 2_000.0)
        assertNotNull(invalidRp.validateDiscountAndVoucher())

        val json = JSONObject(moshi.adapter(CreateSaleRequest::class.java).toJson(validVoucherOnly))
        assertTrue(json.getBoolean("allowOverCreditLimit"))

        val svcJson = JSONObject(
            moshi.adapter(ServiceInstallmentPayRequest::class.java)
                .toJson(ServiceInstallmentPayRequest(jmlBayar = 50_000.0, caraBayar = "Tunai"))
        )
        assertEquals(50_000.0, svcJson.getDouble("jmlBayar"), 0.01)
    }

    @Test
    fun operationalRepository_parsesCamelCasePromos_loyaltyItems_andAllP2Endpoints() = runBlocking {
        val interceptor = Interceptor { chain ->
            val path = chain.request().url.encodedPath
            val json = when {
                path.endsWith("/api/inventory/promos") -> """
                    {"data":{
                        "qtyDiscounts":[{"kodePromo":"PQ1","kodeBarang":"B01","namaBarang":"Gula","jumlah":5,"potonganRp":1000,"status":1}],
                        "promoDiscounts":[{"kodePromo":"PP1","kodeBarang":"B02","namaPromo":"Promo Weekend","potonganPersen":"10","status":1}],
                        "totalDiscounts":[{"kodePromo":"PT1","namaPromo":"Belanja Hemat","minTotal":100000,"potonganRp":5000,"status":1}],
                        "bonusItems":[{"kodePromo":"PB1","kodeBarang":"B03","jumlah":2,"kodeBonus":"B04","jmlBonus":1,"status":1}]
                    }}
                """.trimIndent()
                path.endsWith("/api/master/customers/C01/loyalty-history") -> """
                    {"namaPelanggan":"Sari","poin":120,"items":[{"tanggal":"2026-12-20","noRef":"TR1","keterangan":"Belanja","poinDelta":10}]}
                """.trimIndent()
                path.endsWith("/api/purchasing/consignments") -> """
                    {"items":[{"kodeBarang":"K01","namaBarang":"Keripik","kodePemasok":"SUP1","namaPemasok":"UMKM A","stok":10,"satuan":"PCS","hargaBeli":5000}]}
                """.trimIndent()
                path.endsWith("/api/inventory/adjustments") -> """
                    {"items":[{"noTrans":"ADJ01","tanggal":"2026-12-21","kodeGudang":"G1","jumlahItem":2,"keterangan":"Opname","usrId":"admin"}]}
                """.trimIndent()
                path.endsWith("/api/inventory/adjustments/ADJ01") -> """
                    {"header":{"noTrans":"ADJ01","tanggal":"2026-12-21","kodeGudang":"G1","usrId":"admin"},"items":[{"kodeBarang":"B01","namaBarang":"Gula","stokSistem":10,"stokFisik":12,"satuan":"KG"}]}
                """.trimIndent()
                path.endsWith("/api/inventory/warehouse-mutations") -> """
                    {"items":[{"kodeMutasi":"MUT01","tanggal":"2026-12-22","gudangAsal":"G1","gudangTujuan":"G2","jumlahItem":1,"usrId":"admin"}]}
                """.trimIndent()
                path.endsWith("/api/inventory/warehouse-mutations/MUT01") -> """
                    {"header":{"kodeMutasi":"MUT01","tanggal":"2026-12-22","gudangAsal":"G1","gudangTujuan":"G2","usrId":"admin"},"items":[{"kodeBarang":"B02","namaBarang":"Minyak","qty":4,"satuan":"L"}]}
                """.trimIndent()
                path.endsWith("/api/reports/salesman-commission") -> """
                    {"items":[{"kodeKaryawan":"E1","namaKaryawan":"Andi","totalTransaksi":12,"totalPenjualan":2500000,"totalPoin":25.0,"estimasiKomisi":75000}]}
                """.trimIndent()
                path.endsWith("/api/reports/loyalty-redemptions") -> """
                    {"items":[{"tanggal":"2026-12-22","noTrans":"RD1","jenis":"Voucher","namaPelanggan":"Sari","poin":20,"nilai":10000}]}
                """.trimIndent()
                path.endsWith("/api/reports/item-history/B01") -> """
                    {"items":[{"tanggal":"2026-12-22","noTrans":"PJ1","jenis":"Jual","kodeGudang":"G1","masuk":0,"keluar":2,"saldoAkhir":8}]}
                """.trimIndent()
                path.endsWith("/api/reports/service-orders") -> """
                    {"items":[{"noTrans":"SV1","tanggal":"2026-12-22","namaPelanggan":"Rudi","perangkat":"Printer","status":"Proses","totalBiaya":150000,"terbayar":50000}]}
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
        val repo = OperationalRepository(KasirApiClient(defaultBaseUrl = "http://localhost:5050/", extraInterceptor = interceptor))

        val promos = (repo.fetchPromos() as ApiResult.Success).data
        assertEquals(4, promos.size)
        assertTrue(promos.any { it.category == PromoCategory.QTY && it.kodePromo == "PQ1" })
        assertTrue(promos.any { it.category == PromoCategory.PROMO && it.kodePromo == "PP1" })
        assertTrue(promos.any { it.category == PromoCategory.TOTAL && it.kodePromo == "PT1" })
        assertTrue(promos.any { it.category == PromoCategory.BONUS && it.kodePromo == "PB1" })

        val loyalty = (repo.fetchCustomerLoyaltyHistory("C01", "Sari", 100, "-") as ApiResult.Success).data
        assertEquals(1, loyalty.entries.size)
        assertEquals(10, loyalty.entries.first().pointsDelta)

        val consign = (repo.fetchConsignments("SUP1") as ApiResult.Success).data
        assertEquals(50_000L, consign.first().nilaiStok)

        val adjList = (repo.fetchStockAdjustments() as ApiResult.Success).data
        assertEquals("ADJ01", adjList.first().noTrans)
        val adjDetail = (repo.fetchStockAdjustmentDetail("ADJ01") as ApiResult.Success).data
        assertEquals(2.0, adjDetail.items.first().selisih, 0.01)

        val whList = (repo.fetchWarehouseMutations() as ApiResult.Success).data
        assertEquals("MUT01", whList.first().kodeMutasi)
        val whDetail = (repo.fetchWarehouseMutationDetail("MUT01") as ApiResult.Success).data
        assertEquals(4.0, whDetail.items.first().qty, 0.01)

        val comm = (repo.fetchSalesmanCommissionReport(null, null) as ApiResult.Success).data
        assertEquals(75_000L, comm.first().estimasiKomisi)

        val red = (repo.fetchLoyaltyRedemptionsReport(null, null) as ApiResult.Success).data
        assertEquals(10_000L, red.first().nilai)

        val hist = (repo.fetchItemHistoryReport("B01", 100) as ApiResult.Success).data
        assertEquals(8.0, hist.first().saldoAkhir, 0.01)

        val svc = (repo.fetchServiceOrdersReport(null, null, null) as ApiResult.Success).data
        assertEquals(100_000L, svc.first().sisa)
    }
}
