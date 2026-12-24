package com.example

import com.example.data.MasterItemEntity
import com.example.data.OperationalRepository
import com.example.data.api.ApiResult
import com.example.data.api.BundleAndReturnRules
import com.example.data.api.BundleComponentRequest
import com.example.data.api.BundleComponentRow
import com.example.data.api.KasirApiClient
import com.example.data.api.KasirDtoMappers
import com.example.data.api.PurchaseReturnRequest
import com.example.data.api.SaleReturnItem
import com.example.data.api.SaleReturnRequest
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BundleAndReturnContractTest {

    private fun sampleItem(
        id: String,
        name: String,
        unit: String = "PCS",
        itemType: String = "Barang",
        cost: Long = 10_000L,
        price: Long = 15_000L,
        stock: Int = 10
    ) = MasterItemEntity(
        id = id,
        sku = id,
        name = name,
        unit = unit,
        itemType = itemType,
        category = "Umum",
        price = price,
        cost = cost,
        stock = stock
    )

    @Test
    fun fetchItemAdvancedDetail_parsesEnrichedBundleAndLegacyUpperCaseFields() = runBlocking {
        val enrichedJson = """
            {
              "success": true,
              "data": {
                "item": {
                  "kodeBarang": "PKT001",
                  "namaBarang": "Paket Astrojoy",
                  "jenis": "Barang Gabungan",
                  "effectiveBundleStock": 4
                },
                "pricing": {},
                "units": [],
                "bundleComponents": [
                  {
                    "KODE_BARANG": "BRG001",
                    "NAMA_BARANG": "Wafer Cokelat",
                    "JML": 2,
                    "satuan": "PCS",
                    "hrgBeli": 12000,
                    "stok": 10,
                    "subtotalHpp": 24000,
                    "maxPackages": 5,
                    "isStockBottleneck": false,
                    "jenis": "Barang"
                  },
                  {
                    "KODE_BARANG": "BRG002",
                    "NAMA_BARANG": "Susu Kotak",
                    "JML": 1,
                    "satuan": "KOTAK",
                    "hrgBeli": 8000,
                    "stok": 4,
                    "subtotalHpp": 8000,
                    "maxPackages": 4,
                    "isStockBottleneck": true,
                    "jenis": "Barang"
                  }
                ],
                "bundleSummary": {
                  "componentCount": 2,
                  "totalEstimatedHpp": 32000,
                  "hargaJual": 50000,
                  "estimatedProfit": 18000,
                  "estimatedMarginPercent": 36.0,
                  "effectiveBundleStock": 4,
                  "bottleneckKode": "BRG002",
                  "bottleneckNama": "Susu Kotak"
                }
              }
            }
        """.trimIndent()

        val apiClient = KasirApiClient(
            defaultBaseUrl = "https://example.test/",
            extraInterceptor = Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(enrichedJson.toResponseBody("application/json".toMediaType()))
                    .build()
            }
        )
        apiClient.updateToken("jwt-test")
        val repo = OperationalRepository(apiClient)

        val result = repo.fetchItemAdvancedDetail("PKT001")
        assertTrue(result is ApiResult.Success)
        val detail = (result as ApiResult.Success).data
        assertEquals("PKT001", detail.kodeBarang)
        assertEquals(4, detail.effectiveBundleStock)
        assertEquals(2, detail.bundleComponents.size)

        val first = detail.bundleComponents[0]
        assertEquals("BRG001", first.kodeBarang)
        assertEquals("Wafer Cokelat", first.namaBarang)
        assertEquals("PCS", first.satuan)
        assertEquals(12_000L, first.hrgBeli)
        assertEquals(24_000L, first.subtotalHpp)
        assertEquals(5, first.maxPackages)
        assertFalse(first.isStockBottleneck)

        val second = detail.bundleComponents[1]
        assertEquals("BRG002", second.kodeBarang)
        assertEquals(4, second.maxPackages)
        assertTrue(second.isStockBottleneck)

        val summary = detail.bundleSummary
        assertNotNull(summary)
        assertEquals(2, summary!!.componentCount)
        assertEquals(32_000L, summary.totalEstimatedHpp)
        assertEquals(50_000L, summary.hargaJual)
        assertEquals(18_000L, summary.estimatedProfit)
        assertEquals(36.0, summary.estimatedMarginPercent, 0.001)
        assertEquals("BRG002", summary.bottleneckKode)
        assertEquals("Susu Kotak", summary.bottleneckNama)
    }

    @Test
    fun computeSummary_calculatesHppMarginBottleneckAndFractionalQty() {
        val catalog = mapOf(
            "A" to sampleItem("A", "Gula", unit = "KG", cost = 15_000L, stock = 5),
            "B" to sampleItem("B", "Kopi", unit = "BKS", cost = 10_000L, stock = 3)
        )

        val (emptyRows, emptySummary) = BundleAndReturnRules.computeSummary(
            emptyList(),
            hargaJual = 40_000L,
            catalogById = catalog
        )
        assertTrue(emptyRows.isEmpty())
        assertEquals(0, emptySummary.componentCount)
        assertEquals(0, emptySummary.effectiveBundleStock)
        assertEquals(0L, emptySummary.totalEstimatedHpp)

        val (rows, summary) = BundleAndReturnRules.computeSummary(
            listOf(
                BundleComponentRow(kodeBarang = "A", jml = 1.5),
                BundleComponentRow(kodeBarang = "B", jml = 1.0)
            ),
            hargaJual = 50_000L,
            catalogById = catalog
        )
        // Gula: 1.5 * 15.000 = 22.500, floor(5 / 1.5) = 3 paket
        // Kopi: 1.0 * 10.000 = 10.000, floor(3 / 1.0) = 3 paket
        assertEquals(22_500L, rows[0].subtotalHpp)
        assertEquals(10_000L, rows[1].subtotalHpp)
        assertEquals(32_500L, summary.totalEstimatedHpp)
        assertEquals(17_500L, summary.estimatedProfit)
        assertEquals(35.0, summary.estimatedMarginPercent, 0.001)
        assertEquals(3, summary.effectiveBundleStock)
        assertEquals("A", summary.bottleneckKode)
        assertTrue(rows[0].isStockBottleneck)
    }

    @Test
    fun validateBundleComponents_blocksEmptySelfDuplicateZeroQtyAndNestedBundle() {
        val catalog = mapOf(
            "PKT1" to sampleItem("PKT1", "Paket Utama", itemType = "Barang Gabungan"),
            "PKT2" to sampleItem("PKT2", "Paket Anak", itemType = "Barang Gabungan"),
            "BRG1" to sampleItem("BRG1", "Produk Biasa", itemType = "Barang")
        )

        assertNotNull(BundleAndReturnRules.validateBundleComponents("PKT1", emptyList(), catalog))
        assertNotNull(
            BundleAndReturnRules.validateBundleComponents(
                "PKT1",
                listOf(BundleComponentRow(kodeBarang = "PKT1", jml = 1.0)),
                catalog
            )
        )
        assertNotNull(
            BundleAndReturnRules.validateBundleComponents(
                "PKT1",
                listOf(
                    BundleComponentRow(kodeBarang = "BRG1", jml = 1.0),
                    BundleComponentRow(kodeBarang = "brg1", jml = 2.0)
                ),
                catalog
            )
        )
        assertNotNull(
            BundleAndReturnRules.validateBundleComponents(
                "PKT1",
                listOf(BundleComponentRow(kodeBarang = "BRG1", jml = 0.0)),
                catalog
            )
        )
        assertNotNull(
            BundleAndReturnRules.validateBundleComponents(
                "PKT1",
                listOf(BundleComponentRow(kodeBarang = "PKT2", jml = 1.0)),
                catalog
            )
        )
        assertNull(
            BundleAndReturnRules.validateBundleComponents(
                "PKT1",
                listOf(BundleComponentRow(kodeBarang = "BRG1", jml = 2.0)),
                catalog
            )
        )
    }

    @Test
    fun saveItemBundle_sendsSyncHppQueryParamProperly() = runBlocking {
        val captured = mutableListOf<Pair<Request, String>>()
        val apiClient = KasirApiClient(
            defaultBaseUrl = "https://example.test/",
            extraInterceptor = Interceptor { chain ->
                val req = chain.request()
                val buf = Buffer()
                req.body?.writeTo(buf)
                captured.add(req to buf.readUtf8())
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("""{"success":true,"data":{}}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }
        )
        apiClient.updateToken("jwt-bundle")
        val repo = OperationalRepository(apiClient)

        val resFalse = repo.saveItemBundle(
            kodeBarang = "PKT001",
            components = listOf(BundleComponentRequest(kodeBarang = "BRG001", jml = 2.0)),
            syncHpp = false
        )
        val resTrue = repo.saveItemBundle(
            kodeBarang = "PKT001",
            components = listOf(BundleComponentRequest(kodeBarang = "BRG001", jml = 2.0)),
            syncHpp = true
        )

        assertTrue(resFalse is ApiResult.Success)
        assertTrue(resTrue is ApiResult.Success)
        assertEquals("/api/master/items/PKT001/bundle", captured[0].first.url.encodedPath)
        assertEquals("false", captured[0].first.url.queryParameter("syncHpp"))
        assertEquals("true", captured[1].first.url.queryParameter("syncHpp"))
        assertTrue(captured[1].second.contains(""""kodeBarang":"BRG001""""))
    }

    @Test
    fun mappers_excludeReturnPrefixesFromSalesAndPurchaseLists() {
        val salesJson = """
            {
              "data": [
                { "notrans": "TS202612240001", "namaPelanggan": "Budi", "totalAkhir": 50000, "caraBayar": "Tunai" },
                { "notrans": "TR202612240002", "namaPelanggan": "Budi", "totalAkhir": 10000, "caraBayar": "Tunai" },
                { "notrans": "tr202612240003", "namaPelanggan": "Ani", "totalAkhir": 5000, "caraBayar": "Tunai" }
              ]
            }
        """.trimIndent()
        val sales = KasirDtoMappers.parseSales(salesJson)
        assertEquals(listOf("TS202612240001"), sales.map { it.id })

        val receiptsJson = """
            {
              "data": [
                { "notrans": "TB202612240001", "namaPemasok": "PT Maju", "totalTrans": 100000, "statusBeli": 1 },
                { "notrans": "PR202612240002", "namaPemasok": "PT Maju", "totalTrans": 25000, "statusBeli": 1 },
                { "notrans": "pr202612240003", "namaPemasok": "CV Jaya", "totalTrans": 15000, "statusBeli": 1 }
              ]
            }
        """.trimIndent()
        val pos = KasirDtoMappers.parsePurchaseOrders(receiptsJson)
        assertEquals(listOf("TB202612240001"), pos.map { it.poNumber })
    }

    @Test
    fun returnParsing_handlesListDetailAndSubmitResponses() {
        val listJson = """
            {
              "data": [
                {
                  "notrans": "TR261224001",
                  "noRefPenjualan": "TS261223009",
                  "namaPelanggan": "Budi",
                  "tglRetur": "2026-12-24",
                  "metodeRefund": "Potong Piutang",
                  "keterangan": "Kemasan rusak",
                  "status": "Selesai",
                  "totalReturn": 28000,
                  "items": [
                    { "namaBarang": "Rokok GG 12", "qty": 1 }
                  ]
                }
              ]
            }
        """.trimIndent()
        val rows = KasirDtoMappers.parseReturns(listJson, "SALE")
        assertEquals(1, rows.size)
        assertEquals("TR261224001", rows[0].id)
        assertEquals("2026-12-24", rows[0].dateIso)
        assertEquals("[Potong Piutang] Kemasan rusak", rows[0].reason)
        assertEquals("Selesai", rows[0].status)
        assertEquals(28_000L, rows[0].total)

        val detailJson = """
            {
              "success": true,
              "data": {
                "returnNo": "PR261224005",
                "refNo": "TB261220001",
                "namaPemasok": "PT Sumber",
                "tglRetur": "2026-12-24",
                "metodePenyelesaian": "Potong Hutang",
                "keterangan": "Kadaluarsa",
                "status": "Selesai",
                "totalReturn": 45000,
                "items": [
                  {
                    "kodeBarang": "BRG10",
                    "namaBarang": "Susu Kaleng",
                    "qty": 3,
                    "satuan": "KLG",
                    "harga": 15000,
                    "subtotal": 45000
                  }
                ]
              }
            }
        """.trimIndent()
        val detail = BundleAndReturnRules.parseReturnDetail(detailJson, "PURCHASE")
        assertNotNull(detail)
        assertEquals("PR261224005", detail!!.returnNo)
        assertEquals("TB261220001", detail.refNo)
        assertEquals("Potong Hutang", detail.settlementMethod)
        assertEquals(45_000L, detail.total)
        assertEquals(1, detail.items.size)
        assertEquals("KLG", detail.items[0].satuan)
        assertEquals(45_000L, detail.items[0].subtotal)

        val submitJson = """
            {
              "success": true,
              "data": {
                "returnNo": "TR261224099",
                "refNo": "TS261223009",
                "totalReturn": 28000,
                "settlementMethod": "Potong Piutang",
                "stockUpdatedCount": 1,
                "balanceAdjusted": 28000
              }
            }
        """.trimIndent()
        val submitRes = BundleAndReturnRules.parseReturnSubmitResponse(submitJson)
        assertEquals("TR261224099", submitRes.returnNo)
        assertEquals("Potong Piutang", submitRes.settlementMethod)
        assertEquals(1, submitRes.stockUpdatedCount)
        assertEquals(28_000L, submitRes.balanceAdjusted)
    }

    @Test
    fun returnEndpoints_sendExpectedPayloadsAndHitDetailRoutes() = runBlocking {
        val captured = mutableListOf<Pair<Request, String>>()
        val apiClient = KasirApiClient(
            defaultBaseUrl = "https://example.test/",
            extraInterceptor = Interceptor { chain ->
                val req = chain.request()
                val buf = Buffer()
                req.body?.writeTo(buf)
                captured.add(req to buf.readUtf8())
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("""{"success":true,"data":{"returnNo":"OK1"}}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }
        )
        apiClient.updateToken("jwt-ret")

        apiClient.api.createSaleReturn(
            SaleReturnRequest(
                noRefPenjualan = "TS001",
                keterangan = "Sobek",
                metodeRefund = "Potong Piutang",
                tglRetur = "2026-12-24",
                items = listOf(SaleReturnItem(kodeBarang = "BRG1", qty = 2.0))
            ),
            idempotencyKey = "idem-1"
        )
        apiClient.api.createPurchaseReturn(
            PurchaseReturnRequest(
                noRefPembelian = "TB001",
                keterangan = "Salah kirim",
                metodePenyelesaian = "Saldo Pemasok",
                tglRetur = "2026-12-24",
                items = listOf(SaleReturnItem(kodeBarang = "BRG2", qty = 1.0))
            ),
            idempotencyKey = "idem-2"
        )
        apiClient.api.getSaleReturnDetail("TR261224001")
        apiClient.api.getPurchaseReturnDetail("PR261224002")

        assertEquals("/api/pos/returns", captured[0].first.url.encodedPath)
        assertTrue(captured[0].second.contains(""""metodeRefund":"Potong Piutang""""))
        assertTrue(captured[0].second.contains(""""keterangan":"Sobek""""))
        assertTrue(captured[0].second.contains(""""tglRetur":"2026-12-24""""))

        assertEquals("/api/purchasing/returns", captured[1].first.url.encodedPath)
        assertTrue(captured[1].second.contains(""""metodePenyelesaian":"Saldo Pemasok""""))
        assertTrue(captured[1].second.contains(""""keterangan":"Salah kirim""""))
        assertTrue(captured[1].second.contains(""""tglRetur":"2026-12-24""""))

        assertEquals("/api/pos/returns/TR261224001", captured[2].first.url.encodedPath)
        assertEquals("/api/purchasing/returns/PR261224002", captured[3].first.url.encodedPath)
    }
}
