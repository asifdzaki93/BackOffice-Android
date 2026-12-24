package com.example

import com.example.data.api.KasirDtoMappers
import com.example.ui.FilterDateUtils
import com.example.ui.MainUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HybridLoadingTest {

    @Test
    fun `default period filters use Bulan Ini with zero active filters`() {
        val defaults = MainUiState()
        assertEquals("Bulan Ini", defaults.salesPeriodFilter)
        assertEquals("Bulan Ini", defaults.poPeriodFilter)
        assertEquals(0, defaults.activeSalesFilterCount)
        assertEquals(0, defaults.activePoFilterCount)

        val custom = defaults.copy(salesPeriodFilter = "Semua", poPeriodFilter = "Hari Ini")
        assertEquals(1, custom.activeSalesFilterCount)
        assertEquals(1, custom.activePoFilterCount)
    }

    @Test
    fun `custom date range normalizes reversed dates and matches inclusively`() {
        val (from, to) = FilterDateUtils.normalizeCustomRange("2026-12-20", "2026-12-05")
        assertEquals("2026-12-05", from)
        assertEquals("2026-12-20", to)

        assertTrue(FilterDateUtils.matchesPeriod("2026-12-05", "Kustom", "2026-12-05", "2026-12-20"))
        assertTrue(FilterDateUtils.matchesPeriod("2026-12-19T14:30:00Z", "Kustom", "2026-12-05", "2026-12-20"))
        assertFalse(FilterDateUtils.matchesPeriod("2026-12-21", "Kustom", "2026-12-05", "2026-12-20"))

        val range = FilterDateUtils.dateRangeForPeriod("Kustom", "2026-12-20", "2026-12-05")
        assertEquals("2026-12-05" to "2026-12-20", range)
        assertEquals("05/12/2026–20/12/2026", FilterDateUtils.periodDisplayLabel("Kustom", "2026-12-05", "2026-12-20"))
    }

    @Test
    fun `classifyPaymentMethod separates Tunai, Non-Tunai, and Kredit accurately`() {
        assertEquals(KasirDtoMappers.PaymentBucket.CASH, KasirDtoMappers.classifyPaymentMethod("Tunai"))
        assertEquals(KasirDtoMappers.PaymentBucket.NON_CASH, KasirDtoMappers.classifyPaymentMethod("QRIS"))
        assertEquals(KasirDtoMappers.PaymentBucket.NON_CASH, KasirDtoMappers.classifyPaymentMethod("Transfer BCA"))
        assertEquals(KasirDtoMappers.PaymentBucket.NON_CASH, KasirDtoMappers.classifyPaymentMethod("Kartu Kredit"))
        assertEquals(KasirDtoMappers.PaymentBucket.CREDIT, KasirDtoMappers.classifyPaymentMethod("Kredit / Tempo"))
        assertEquals(KasirDtoMappers.PaymentBucket.CREDIT, KasirDtoMappers.classifyPaymentMethod("Tempo 14 Hari"))

        assertTrue(KasirDtoMappers.matchesMethodFilter("QRIS", "Non-Tunai"))
        assertTrue(KasirDtoMappers.matchesMethodFilter("Kartu Kredit", "Non-Tunai"))
        assertFalse(KasirDtoMappers.matchesMethodFilter("Kredit", "Non-Tunai"))
        assertFalse(KasirDtoMappers.matchesMethodFilter("Kartu Kredit", "Kredit"))
        assertTrue(KasirDtoMappers.matchesMethodFilter("Kredit", "Kredit"))
    }

    @Test
    fun `parseSalesSummaryMeta uses sales-by-payment breakdown without mixing partial counts`() {
        val salesJson = """
            {
              "meta": {
                "total": 2892,
                "totalOmzet": 57142821
              },
              "data": []
            }
        """.trimIndent()
        val salesByPaymentJson = """
            {
              "data": [
                {"caraBayar": "Tunai", "jmlTrans": 2800, "omzet": 55000000},
                {"caraBayar": "QRIS", "jmlTrans": 50, "omzet": 1200000},
                {"caraBayar": "Transfer", "jmlTrans": 40, "omzet": 914821},
                {"caraBayar": "Kredit", "jmlTrans": 2, "omzet": 28000}
              ]
            }
        """.trimIndent()

        val meta = KasirDtoMappers.parseSalesSummaryMeta(
            salesRawJson = salesJson,
            dashboardRawJson = null,
            receivablesRawJson = null,
            salesByPaymentRawJson = salesByPaymentJson
        )

        assertTrue(meta.isFromServer)
        assertTrue(meta.hasPaymentBreakdown)
        assertEquals(2892, meta.totalCount)
        assertEquals(57142821L, meta.totalRevenue)
        assertEquals(2800, meta.cashCount)
        assertEquals(55000000L, meta.cashTotal)
        assertEquals(90, meta.nonCashCount)
        assertEquals(2114821L, meta.nonCashTotal)
        assertEquals(2, meta.creditCount)
        assertEquals(28000L, meta.creditTotal)

        val partialMeta = KasirDtoMappers.parseSalesSummaryMeta(
            salesRawJson = """{"meta":{"total":2892,"cashTotal":57114115,"nonCashTotal":28000},"data":[]}""",
            salesByPaymentRawJson = null
        )
        assertFalse(partialMeta.hasPaymentBreakdown)
        assertNull(partialMeta.cashCount)
        assertNull(partialMeta.nonCashCount)
    }

    @Test
    fun `parseSalesSummaryMeta merges sales meta dashboard KPI and receivables`() {
        val salesJson = """
            {
              "meta": {
                "total": 142,
                "totalOmzet": 18500000,
                "cashCount": 90,
                "cashTotal": 11000000,
                "nonCashCount": 42,
                "nonCashTotal": 6000000
              },
              "data": []
            }
        """.trimIndent()
        val dashboardJson = """
            {
              "data": {
                "summary": {
                  "totalOmzet": 19250000,
                  "totalTransaksi": 145
                }
              }
            }
        """.trimIndent()
        val receivablesJson = """
            {
              "data": [
                {"total": 500000, "sisa": 300000},
                {"total": 400000, "dibayar": 150000},
                {"total": 200000, "sisa": 0}
              ]
            }
        """.trimIndent()

        val meta = KasirDtoMappers.parseSalesSummaryMeta(
            salesRawJson = salesJson,
            dashboardRawJson = dashboardJson,
            receivablesRawJson = receivablesJson
        )

        assertTrue(meta.isFromServer)
        assertEquals(145, meta.totalCount)
        assertEquals(19250000L, meta.totalRevenue)
        assertEquals(90, meta.cashCount)
        assertEquals(11000000L, meta.cashTotal)
        assertEquals(42, meta.nonCashCount)
        assertEquals(6000000L, meta.nonCashTotal)
        assertEquals(2, meta.openReceivablesCount)
        assertEquals(550000L, meta.openReceivablesTotal)
    }

    @Test
    fun `mergePurchasingSummaryMeta keeps cross-period pending POs alongside monthly GRNs`() {
        val periodAllJson = """
            {
              "meta": {
                "total": 30,
                "totalBeli": 27000000,
                "poCount": 0,
                "poTotal": 0,
                "receivedCount": 30,
                "receivedTotal": 27000000,
                "totalHutang": 0
              },
              "data": []
            }
        """.trimIndent()
        val crossPeriodPendingJson = """
            {
              "meta": {
                "total": 2,
                "totalBeli": 3500000,
                "poCount": 2,
                "poTotal": 3500000,
                "receivedCount": 0,
                "receivedTotal": 0
              },
              "data": [
                {"noPO": "PO20261100001", "tglPO": "2026-11-28", "status": "Menunggu", "total": 2000000},
                {"noPO": "PO20261100002", "tglPO": "2026-11-29", "status": "Dikirim", "total": 1500000}
              ]
            }
        """.trimIndent()

        val merged = KasirDtoMappers.mergePurchasingSummaryMeta(
            allRawJson = periodAllJson,
            pendingRawJson = crossPeriodPendingJson,
            payablesRawJson = null
        )

        assertTrue(merged.isFromServer)
        assertEquals(2, merged.poCount)
        assertEquals(3500000L, merged.poTotal)
        assertEquals(30, merged.receivedCount)
        assertEquals(27000000L, merged.receivedTotal)
        assertEquals(30, merged.total)
        assertEquals(27000000L, merged.totalBeli)
    }

    @Test
    fun `parsePurchasingPagination detects remaining pages`() {
        val receiptsPage1 = """
            {
              "meta": {
                "page": 1,
                "total": 245,
                "totalPages": 3
              },
              "data": []
            }
        """.trimIndent()
        val p1 = KasirDtoMappers.parsePurchasingPagination(
            receiptsRawJson = receiptsPage1,
            returnedRows = 100,
            page = 1,
            limit = 100
        )
        assertEquals(1, p1.page)
        assertEquals(245, p1.total)
        assertEquals(3, p1.totalPages)
        assertTrue(p1.hasMore)

        val receiptsPage3 = """
            {
              "meta": {
                "page": 3,
                "total": 245,
                "totalPages": 3
              },
              "data": []
            }
        """.trimIndent()
        val p3 = KasirDtoMappers.parsePurchasingPagination(
            receiptsRawJson = receiptsPage3,
            returnedRows = 45,
            page = 3,
            limit = 100
        )
        assertEquals(3, p3.page)
        assertEquals(245, p3.total)
        assertFalse(p3.hasMore)
    }
}
