package com.example

import com.example.data.HomeDashboardCacheBundle
import com.example.data.HomeDashboardCacheCodec
import com.example.data.HomeDashboardCacheEntry
import com.example.data.MasterItemEntity
import com.example.data.OperationalRepository
import com.example.data.StockPolicy
import com.example.data.api.HomeDashboardParser
import com.example.data.api.HomeDashboardSnapshot
import com.example.data.api.HomeGroupSlice
import com.example.data.api.HomePeriod
import com.example.data.api.HomeRecentPurchaseItem
import com.example.data.api.HomeRecentSaleItem
import com.example.data.api.HomeReminderItem
import com.example.data.api.HomeTrendPoint
import com.example.data.api.KasirApiClient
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
class HomeDashboardCacheTest {

    private fun sampleEntry(
        period: HomePeriod,
        revenue: Long,
        cachedAtEpochMs: Long,
        fromIso: String = "",
        toIso: String = ""
    ): HomeDashboardCacheEntry {
        val window = HomeDashboardParser.resolveDateWindow(period, fromIso, toIso)
        val key = HomeDashboardCacheCodec.periodKey(period, fromIso, toIso)
        return HomeDashboardCacheEntry(
            periodKey = key,
            period = period,
            customFromIso = fromIso,
            customToIso = toIso,
            snapshot = HomeDashboardSnapshot(
                window = window,
                revenue = revenue,
                profit = revenue / 5,
                txCount = 42,
                paidTxCount = 40,
                revenueDeltaPct = 12.5,
                txDeltaPct = 5.0,
                stockValue = 125_000_000L,
                lowStockCount = 7,
                activePoCount = 3,
                activePoValue = 9_500_000L,
                trendPoints = listOf(
                    HomeTrendPoint(label = "Sen", revenue = revenue / 2, profit = revenue / 10, txCount = 20, isHighlighted = false),
                    HomeTrendPoint(label = "Sel", revenue = revenue / 2, profit = revenue / 10, txCount = 22, isHighlighted = true)
                ),
                groupSlices = listOf(
                    HomeGroupSlice(name = "Sembako", revenue = revenue, profit = revenue / 5, percentage = 100f)
                ),
                isFromServer = true,
                isCachedSnapshot = false,
                cachedAtEpochMs = cachedAtEpochMs
            ),
            recentSales = listOf(
                HomeRecentSaleItem(
                    id = "PJ-20261224-001",
                    timeLabel = "10:15",
                    customer = "Budi",
                    method = "Tunai",
                    status = "Lunas",
                    total = 250_000L
                )
            ),
            recentPurchases = listOf(
                HomeRecentPurchaseItem(
                    id = "BL-20261224-001",
                    timeLabel = "09:40",
                    supplier = "PT Sumber Makmur",
                    method = "Tempo",
                    status = "Belum Lunas",
                    total = 1_450_000L
                )
            ),
            cachedAtEpochMs = cachedAtEpochMs
        )
    }

    @Test
    fun `encode and decodeValidFor round-trips snapshot, charts, reminders, recent sales, and recent purchases`() {
        val today = "2026-12-24"
        val entryToday = sampleEntry(HomePeriod.TODAY, revenue = 12_500_000L, cachedAtEpochMs = 1_766_560_000_000L)
        val entryMonth = sampleEntry(HomePeriod.THIS_MONTH, revenue = 210_000_000L, cachedAtEpochMs = 1_766_560_500_000L)
        val bundle = HomeDashboardCacheBundle(
            serverUrl = "https://pos.example.com/",
            usrId = "ADMIN01",
            cachedDateIso = today,
            selectedPeriod = HomePeriod.TODAY,
            entriesByKey = mapOf(
                entryToday.periodKey to entryToday,
                entryMonth.periodKey to entryMonth
            ),
            reminders = listOf(
                HomeReminderItem(
                    id = "rem_1",
                    category = "LOW_STOCK",
                    title = "Beras 5kg",
                    subtitle = "Sisa 2 sak",
                    badgeText = "Stok 2",
                    targetCode = "PLU001"
                )
            ),
            remindersCachedAtEpochMs = 1_766_560_500_000L
        )

        val json = HomeDashboardCacheCodec.encode(bundle)
        val decoded = HomeDashboardCacheCodec.decodeValidFor(
            rawJson = json,
            expectedServerUrl = "https://pos.example.com",
            expectedUsrId = "admin01",
            todayIso = today
        )

        assertNotNull(decoded)
        val valid = decoded!!
        assertEquals(2, valid.entriesByKey.size)
        val restoredToday = valid.entriesByKey[entryToday.periodKey]
        assertNotNull(restoredToday)
        assertTrue(restoredToday!!.snapshot.isCachedSnapshot)
        assertTrue(restoredToday.snapshot.isFromServer)
        assertEquals(12_500_000L, restoredToday.snapshot.revenue)
        assertEquals(42, restoredToday.snapshot.txCount)
        assertEquals(40, restoredToday.snapshot.paidTxCount)
        assertEquals(125_000_000L, restoredToday.snapshot.stockValue)
        assertEquals(7, restoredToday.snapshot.lowStockCount)
        assertEquals(2, restoredToday.snapshot.trendPoints.size)
        assertEquals(1, restoredToday.snapshot.groupSlices.size)
        assertEquals(1, restoredToday.recentSales.size)
        assertEquals("PJ-20261224-001", restoredToday.recentSales.first().id)
        assertEquals(1, restoredToday.recentPurchases.size)
        assertEquals("BL-20261224-001", restoredToday.recentPurchases.first().id)
        assertEquals(1_450_000L, restoredToday.recentPurchases.first().total)
        assertEquals(1, valid.reminders.size)
        assertEquals("PLU001", valid.reminders.first().targetCode)
    }

    @Test
    fun `decodeValidFor rejects wrong server, wrong user, wrong day, and malformed json`() {
        val today = "2026-12-24"
        val entry = sampleEntry(HomePeriod.TODAY, revenue = 5_000_000L, cachedAtEpochMs = 1_766_560_000_000L)
        val json = HomeDashboardCacheCodec.encode(
            HomeDashboardCacheBundle(
                serverUrl = "https://pos-a.example.com",
                usrId = "KASIR_A",
                cachedDateIso = today,
                selectedPeriod = HomePeriod.TODAY,
                entriesByKey = mapOf(entry.periodKey to entry)
            )
        )

        assertNull(HomeDashboardCacheCodec.decodeValidFor(json, "https://pos-b.example.com", "KASIR_A", today))
        assertNull(HomeDashboardCacheCodec.decodeValidFor(json, "https://pos-a.example.com", "KASIR_B", today))
        assertNull(HomeDashboardCacheCodec.decodeValidFor(json, "https://pos-a.example.com", "", today))
        assertNull(HomeDashboardCacheCodec.decodeValidFor(json, "https://pos-a.example.com", "KASIR_A", "2026-12-25"))
        assertNull(HomeDashboardCacheCodec.decodeValidFor("{not-valid-json", "https://pos-a.example.com", "KASIR_A", today))
        assertNull(HomeDashboardCacheCodec.decodeValidFor("", "https://pos-a.example.com", "KASIR_A", today))
    }

    @Test
    fun `encode caps persisted entries to 6 newest periods and keeps distinct custom keys`() {
        val customA = HomeDashboardCacheCodec.periodKey(HomePeriod.CUSTOM, "2026-12-01", "2026-12-07")
        val customB = HomeDashboardCacheCodec.periodKey(HomePeriod.CUSTOM, "2026-12-08", "2026-12-15")
        assertTrue(customA != customB)

        val entries = listOf(
            sampleEntry(HomePeriod.TODAY, 100L, cachedAtEpochMs = 100L),
            sampleEntry(HomePeriod.YESTERDAY, 200L, cachedAtEpochMs = 200L),
            sampleEntry(HomePeriod.THIS_WEEK, 300L, cachedAtEpochMs = 300L),
            sampleEntry(HomePeriod.THIS_MONTH, 400L, cachedAtEpochMs = 400L),
            sampleEntry(HomePeriod.THIS_YEAR, 500L, cachedAtEpochMs = 500L),
            sampleEntry(HomePeriod.CUSTOM, 600L, cachedAtEpochMs = 600L, fromIso = "2026-12-01", toIso = "2026-12-07"),
            sampleEntry(HomePeriod.CUSTOM, 700L, cachedAtEpochMs = 700L, fromIso = "2026-12-08", toIso = "2026-12-15")
        ).associateBy { it.periodKey }

        val json = HomeDashboardCacheCodec.encode(
            HomeDashboardCacheBundle(
                serverUrl = "https://pos.example.com",
                usrId = "ADMIN",
                cachedDateIso = "2026-12-24",
                entriesByKey = entries
            )
        )
        val decoded = HomeDashboardCacheCodec.decodeValidFor(
            rawJson = json,
            expectedServerUrl = "https://pos.example.com",
            expectedUsrId = "ADMIN",
            todayIso = "2026-12-24"
        )!!

        assertEquals(6, decoded.entriesByKey.size)
        assertNull(decoded.entriesByKey[HomeDashboardCacheCodec.periodKey(HomePeriod.TODAY)])
        assertNotNull(decoded.entriesByKey[customA])
        assertNotNull(decoded.entriesByKey[customB])
    }

    @Test
    fun `parseRecentSalesFromRaw extracts totalAkhir, excludes returns, sorts newest, and caps to 5`() {
        val repo = OperationalRepository(KasirApiClient())
        val raw = """
            {
              "data": [
                {"notrans": "RJ-20261224-099", "tglTrans": "2026-12-24T12:00:00", "namaPelanggan": "Retur", "totalAkhir": 99000},
                {"notrans": "PJ-01", "tglTrans": "2026-12-24T08:00:00", "namaPelanggan": "Ani", "caraBayar": "Tunai", "totalAkhir": 125000, "statusTerbayar": true},
                {"notrans": "PJ-02", "tglTrans": "2026-12-24T09:00:00", "namaPelanggan": "Budi", "caraBayar": "QRIS", "totalNet": 240000},
                {"notrans": "PJ-03", "tglTrans": "2026-12-24T10:00:00", "namaPelanggan": "Cici", "caraBayar": "Kredit", "subtotal": 300000, "potongan": 10000, "sisaKredit": 290000},
                {"notrans": "PJ-04", "tglTrans": "2026-12-24T11:00:00", "namaPelanggan": "Dedi", "items": [{"qty": 2, "harga": 45000}]},
                {"notrans": "PJ-05", "tglTrans": "2026-12-24T11:30:00", "namaPelanggan": "Eka", "totalAkhir": 515000},
                {"notrans": "PJ-06", "tglTrans": "2026-12-24T12:15:00", "namaPelanggan": "Fajar", "totalAkhir": 875000, "statusTerbayar": true}
              ]
            }
        """.trimIndent()

        val rows = repo.parseRecentSalesFromRaw(raw, limit = 5)
        assertEquals(5, rows.size)
        assertEquals("PJ-06", rows[0].id)
        assertEquals(875000L, rows[0].total)
        assertEquals("Fajar", rows[0].customer)
        assertEquals("Lunas", rows[0].status)
        assertEquals("PJ-05", rows[1].id)
        assertEquals(515000L, rows[1].total)
        assertEquals("PJ-04", rows[2].id)
        assertEquals(90000L, rows[2].total)
        assertEquals("PJ-03", rows[3].id)
        assertEquals(290000L, rows[3].total)
        assertEquals("Belum Lunas", rows[3].status)
        assertEquals("PJ-02", rows[4].id)
        assertEquals(240000L, rows[4].total)
        assertFalse(rows.any { it.id.startsWith("RJ-") })
    }

    @Test
    fun `parseRecentPurchasesFromRaw extracts totalTrans and items, excludes returns, sorts newest, and caps to 5`() {
        val repo = OperationalRepository(KasirApiClient())
        val raw = """
            {
              "data": [
                {"notrans": "RB-20261224-001", "tglTrans": "2026-12-24T12:30:00", "namaPemasok": "Retur", "totalTrans": 50000},
                {"notrans": "BL-01", "tglTrans": "2026-12-24T07:00:00", "namaPemasok": "PT Satu", "totalTrans": 1000000, "statusBeli": 1, "statusTerbayar": 1},
                {"notrans": "BL-02", "tglTrans": "2026-12-24T08:00:00", "namaPemasok": "PT Dua", "totalAkhir": 2000000, "statusBeli": 1, "sisa": 2000000},
                {"notrans": "PO-03", "tglTrans": "2026-12-24T09:00:00", "namaPemasok": "PT Tiga", "totalBeli": 3000000, "statusBeli": 0},
                {"notrans": "BL-04", "tglTrans": "2026-12-24T10:00:00", "namaPemasok": "PT Empat", "items": [{"qty": 5, "hargaBeli": 120000}], "statusBeli": 1, "jmlBayar": 600000},
                {"notrans": "BL-05", "tglTrans": "2026-12-24T11:00:00", "namaPemasok": "PT Lima", "totalTrans": 4500000, "statusBeli": 1, "jmlBayar": 1500000, "sisa": 3000000},
                {"notrans": "BL-06", "tglTrans": "2026-12-24T12:00:00", "namaPemasok": "PT Enam", "totalTrans": 5250000, "statusBeli": 1, "statusTerbayar": 1}
              ]
            }
        """.trimIndent()

        val rows = repo.parseRecentPurchasesFromRaw(raw, limit = 5)
        assertEquals(5, rows.size)
        assertEquals("BL-06", rows[0].id)
        assertEquals(5250000L, rows[0].total)
        assertEquals("Lunas", rows[0].status)
        assertEquals("BL-05", rows[1].id)
        assertEquals(4500000L, rows[1].total)
        assertEquals("Sebagian", rows[1].status)
        assertEquals("BL-04", rows[2].id)
        assertEquals(600000L, rows[2].total)
        assertEquals("PO-03", rows[3].id)
        assertEquals(3000000L, rows[3].total)
        assertEquals("Menunggu", rows[3].status)
        assertEquals("BL-02", rows[4].id)
        assertEquals("Belum Lunas", rows[4].status)
        assertFalse(rows.any { it.id.startsWith("RB-") })
    }

    @Test
    fun `StockPolicy Perlu Restok matches low stock and out of stock items cleanly`() {
        val low = MasterItemEntity(id = "1", sku = "S1", name = "Low", category = "Umum", price = 1000, cost = 500, stock = 2, minStock = 5)
        val out = MasterItemEntity(id = "2", sku = "S2", name = "Out", category = "Umum", price = 1000, cost = 500, stock = 0, minStock = 5)
        val ok = MasterItemEntity(id = "3", sku = "S3", name = "OK", category = "Umum", price = 1000, cost = 500, stock = 10, minStock = 5)
        val service = MasterItemEntity(id = "4", sku = "S4", name = "Jasa", itemType = "Jasa", category = "Jasa", price = 1000, cost = 0, stock = 0)

        assertTrue(StockPolicy.matchesStockFilter(low, "Perlu Restok"))
        assertTrue(StockPolicy.matchesStockFilter(out, "Perlu Restok"))
        assertFalse(StockPolicy.matchesStockFilter(ok, "Perlu Restok"))
        assertFalse(StockPolicy.matchesStockFilter(service, "Perlu Restok"))
    }
}
