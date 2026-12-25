package com.example.data

import com.example.data.api.HomeDashboardParser
import com.example.data.api.HomeDashboardSnapshot
import com.example.data.api.HomeGroupSlice
import com.example.data.api.HomePeriod
import com.example.data.api.HomeRecentPurchaseItem
import com.example.data.api.HomeRecentSaleItem
import com.example.data.api.HomeReminderItem
import com.example.data.api.HomeTrendPoint
import com.example.data.api.KasirApiClient
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class HomeDashboardCacheEntry(
    val periodKey: String,
    val period: HomePeriod,
    val customFromIso: String,
    val customToIso: String,
    val snapshot: HomeDashboardSnapshot,
    val recentSales: List<HomeRecentSaleItem> = emptyList(),
    val recentPurchases: List<HomeRecentPurchaseItem> = emptyList(),
    val cachedAtEpochMs: Long = 0L
)

data class HomeDashboardCacheBundle(
    val serverUrl: String,
    val usrId: String,
    val cachedDateIso: String,
    val selectedPeriod: HomePeriod = HomePeriod.TODAY,
    val customFromIso: String = "",
    val customToIso: String = "",
    val entriesByKey: Map<String, HomeDashboardCacheEntry> = emptyMap(),
    val reminders: List<HomeReminderItem> = emptyList(),
    val remindersCachedAtEpochMs: Long = 0L
)

/**
 * Codec & validator cache Beranda persisten dengan jaminan integritas:
 * - Mengikat cache ke serverUrl + usrId aktif (nol kebocoran lintas akun/server).
 * - Memvalidasi tanggal kalender (`cachedDateIso == todayIso`) agar angka kemarin
 *   tidak pernah ditampilkan seolah-olah angka hari ini setelah lewat tengah malam.
 */
object HomeDashboardCacheCodec {
    private const val MAX_PERSISTED_ENTRIES = 6

    fun normalizeServerUrl(rawUrl: String): String =
        KasirApiClient.normalizeBaseUrl(rawUrl)?.removeSuffix("/") ?: rawUrl.trim().removeSuffix("/")

    fun periodKey(period: HomePeriod, customFromIso: String = "", customToIso: String = ""): String {
        val window = HomeDashboardParser.resolveDateWindow(period, customFromIso, customToIso)
        return "${period.name}|${window.fromIso}|${window.toIso}"
    }

    fun formatTimeHHmm(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMs))
    }

    fun encode(bundle: HomeDashboardCacheBundle): String {
        val trimmedEntries = bundle.entriesByKey.values
            .sortedByDescending { it.cachedAtEpochMs }
            .take(MAX_PERSISTED_ENTRIES)

        return JSONObject().apply {
            put("v", 1)
            put("serverUrl", normalizeServerUrl(bundle.serverUrl))
            put("usrId", bundle.usrId.trim())
            put("cachedDateIso", bundle.cachedDateIso)
            put("selectedPeriod", bundle.selectedPeriod.name)
            put("customFromIso", bundle.customFromIso)
            put("customToIso", bundle.customToIso)
            put("remindersCachedAtEpochMs", bundle.remindersCachedAtEpochMs)
            put("reminders", JSONArray().apply {
                bundle.reminders.take(40).forEach { rem ->
                    put(JSONObject().apply {
                        put("id", rem.id)
                        put("category", rem.category)
                        put("title", rem.title)
                        put("subtitle", rem.subtitle)
                        put("badgeText", rem.badgeText)
                        put("targetCode", rem.targetCode)
                        put("isReceivable", rem.isReceivable)
                        put("isGiro", rem.isGiro)
                    })
                }
            })
            put("entries", JSONArray().apply {
                trimmedEntries.forEach { entry ->
                    put(JSONObject().apply {
                        put("periodKey", entry.periodKey)
                        put("period", entry.period.name)
                        put("customFromIso", entry.customFromIso)
                        put("customToIso", entry.customToIso)
                        put("cachedAtEpochMs", entry.cachedAtEpochMs)
                        put("snapshot", encodeSnapshot(entry.snapshot))
                        put("recentSales", JSONArray().apply {
                            entry.recentSales.take(5).forEach { s ->
                                put(JSONObject().apply {
                                    put("id", s.id)
                                    put("timeLabel", s.timeLabel)
                                    put("customer", s.customer)
                                    put("method", s.method)
                                    put("status", s.status)
                                    put("total", s.total)
                                })
                            }
                        })
                        put("recentPurchases", JSONArray().apply {
                            entry.recentPurchases.take(5).forEach { p ->
                                put(JSONObject().apply {
                                    put("id", p.id)
                                    put("timeLabel", p.timeLabel)
                                    put("supplier", p.supplier)
                                    put("method", p.method)
                                    put("status", p.status)
                                    put("total", p.total)
                                })
                            }
                        })
                    })
                }
            })
        }.toString()
    }

    fun decodeValidFor(
        rawJson: String,
        expectedServerUrl: String,
        expectedUsrId: String,
        todayIso: String = HomeDashboardParser.todayIso()
    ): HomeDashboardCacheBundle? {
        if (rawJson.isBlank()) return null
        return runCatching {
            val root = JSONObject(rawJson)
            val savedServer = normalizeServerUrl(root.optString("serverUrl", ""))
            val targetServer = normalizeServerUrl(expectedServerUrl)
            if (savedServer.isBlank() || !savedServer.equals(targetServer, ignoreCase = true)) {
                return null
            }
            val savedUser = root.optString("usrId", "").trim()
            val targetUser = expectedUsrId.trim()
            if (savedUser.isBlank() || targetUser.isBlank() || !savedUser.equals(targetUser, ignoreCase = true)) {
                return null
            }
            val savedDate = root.optString("cachedDateIso", "").trim()
            if (savedDate.isBlank() || savedDate != todayIso) {
                return null
            }

            val selectedPeriod = HomePeriod.entries.firstOrNull {
                it.name == root.optString("selectedPeriod", HomePeriod.TODAY.name)
            } ?: HomePeriod.TODAY
            val customFromIso = root.optString("customFromIso", "")
            val customToIso = root.optString("customToIso", "")
            val remindersCachedAt = root.optLong("remindersCachedAtEpochMs", 0L)

            val reminders = buildList {
                val arr = root.optJSONArray("reminders") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        HomeReminderItem(
                            id = o.optString("id", "rem_$i"),
                            category = o.optString("category", "LOW_STOCK"),
                            title = o.optString("title", ""),
                            subtitle = o.optString("subtitle", ""),
                            badgeText = o.optString("badgeText", ""),
                            targetCode = o.optString("targetCode", ""),
                            isReceivable = o.optBoolean("isReceivable", false),
                            isGiro = o.optBoolean("isGiro", false)
                        )
                    )
                }
            }

            val entries = linkedMapOf<String, HomeDashboardCacheEntry>()
            val entryArr = root.optJSONArray("entries") ?: JSONArray()
            for (i in 0 until entryArr.length()) {
                val o = entryArr.optJSONObject(i) ?: continue
                val period = HomePeriod.entries.firstOrNull {
                    it.name == o.optString("period", "")
                } ?: continue
                val pFrom = o.optString("customFromIso", "")
                val pTo = o.optString("customToIso", "")
                val expectedKey = periodKey(period, pFrom, pTo)
                val storedKey = o.optString("periodKey", expectedKey)
                if (storedKey != expectedKey) continue
                val cachedAt = o.optLong("cachedAtEpochMs", 0L)
                val snapObj = o.optJSONObject("snapshot") ?: continue
                val snap = decodeSnapshot(snapObj, period, pFrom, pTo, cachedAt)
                val recentSales = buildList {
                    val salesArr = o.optJSONArray("recentSales") ?: JSONArray()
                    for (j in 0 until salesArr.length()) {
                        val s = salesArr.optJSONObject(j) ?: continue
                        add(
                            HomeRecentSaleItem(
                                id = s.optString("id", "-"),
                                timeLabel = s.optString("timeLabel", "-"),
                                customer = s.optString("customer", "Umum"),
                                method = s.optString("method", "Tunai"),
                                status = s.optString("status", "Lunas"),
                                total = s.optLong("total", 0L)
                            )
                        )
                    }
                }.take(5)
                val recentPurchases = buildList {
                    val poArr = o.optJSONArray("recentPurchases") ?: JSONArray()
                    for (j in 0 until poArr.length()) {
                        val p = poArr.optJSONObject(j) ?: continue
                        add(
                            HomeRecentPurchaseItem(
                                id = p.optString("id", "-"),
                                timeLabel = p.optString("timeLabel", "-"),
                                supplier = p.optString("supplier", "Pemasok"),
                                method = p.optString("method", "Tunai"),
                                status = p.optString("status", "Diterima"),
                                total = p.optLong("total", 0L)
                            )
                        )
                    }
                }.take(5)
                entries[expectedKey] = HomeDashboardCacheEntry(
                    periodKey = expectedKey,
                    period = period,
                    customFromIso = pFrom,
                    customToIso = pTo,
                    snapshot = snap,
                    recentSales = recentSales,
                    recentPurchases = recentPurchases,
                    cachedAtEpochMs = cachedAt
                )
            }

            if (entries.isEmpty() && reminders.isEmpty()) return null
            HomeDashboardCacheBundle(
                serverUrl = targetServer,
                usrId = targetUser,
                cachedDateIso = savedDate,
                selectedPeriod = selectedPeriod,
                customFromIso = customFromIso,
                customToIso = customToIso,
                entriesByKey = entries,
                reminders = reminders,
                remindersCachedAtEpochMs = remindersCachedAt
            )
        }.getOrNull()
    }

    private fun encodeSnapshot(s: HomeDashboardSnapshot): JSONObject = JSONObject().apply {
        put("revenue", s.revenue)
        put("profit", s.profit)
        put("txCount", s.txCount)
        s.paidTxCount?.let { put("paidTxCount", it) }
        s.revenueDeltaPct?.takeIf { it.isFinite() }?.let { put("revenueDeltaPct", it) }
        s.txDeltaPct?.takeIf { it.isFinite() }?.let { put("txDeltaPct", it) }
        s.stockValue?.let { put("stockValue", it) }
        s.lowStockCount?.let { put("lowStockCount", it) }
        s.activePoCount?.let { put("activePoCount", it) }
        s.activePoValue?.let { put("activePoValue", it) }
        put("trendPoints", JSONArray().apply {
            s.trendPoints.forEach { pt ->
                put(JSONObject().apply {
                    put("label", pt.label)
                    put("revenue", pt.revenue)
                    put("profit", pt.profit)
                    put("txCount", pt.txCount)
                    put("isHighlighted", pt.isHighlighted)
                })
            }
        })
        put("groupSlices", JSONArray().apply {
            s.groupSlices.forEach { g ->
                put(JSONObject().apply {
                    put("name", g.name)
                    put("revenue", g.revenue)
                    put("profit", g.profit)
                    put("percentage", g.percentage.toDouble())
                })
            }
        })
    }

    private fun decodeSnapshot(
        o: JSONObject,
        period: HomePeriod,
        customFromIso: String,
        customToIso: String,
        cachedAtEpochMs: Long
    ): HomeDashboardSnapshot {
        val window = HomeDashboardParser.resolveDateWindow(period, customFromIso, customToIso)
        val trendPoints = buildList {
            val arr = o.optJSONArray("trendPoints") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                add(
                    HomeTrendPoint(
                        label = p.optString("label", ""),
                        revenue = p.optLong("revenue", 0L),
                        profit = p.optLong("profit", 0L),
                        txCount = p.optInt("txCount", 0),
                        isHighlighted = p.optBoolean("isHighlighted", false)
                    )
                )
            }
        }
        val groupSlices = buildList {
            val arr = o.optJSONArray("groupSlices") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val g = arr.optJSONObject(i) ?: continue
                add(
                    HomeGroupSlice(
                        name = g.optString("name", ""),
                        revenue = g.optLong("revenue", 0L),
                        profit = g.optLong("profit", 0L),
                        percentage = g.optDouble("percentage", 0.0).toFloat()
                    )
                )
            }
        }
        return HomeDashboardSnapshot(
            window = window,
            revenue = o.optLong("revenue", 0L),
            profit = o.optLong("profit", 0L),
            txCount = o.optInt("txCount", 0),
            paidTxCount = if (o.has("paidTxCount") && !o.isNull("paidTxCount")) o.optInt("paidTxCount") else null,
            revenueDeltaPct = if (o.has("revenueDeltaPct") && !o.isNull("revenueDeltaPct")) o.optDouble("revenueDeltaPct") else null,
            txDeltaPct = if (o.has("txDeltaPct") && !o.isNull("txDeltaPct")) o.optDouble("txDeltaPct") else null,
            stockValue = if (o.has("stockValue") && !o.isNull("stockValue")) o.optLong("stockValue") else null,
            lowStockCount = if (o.has("lowStockCount") && !o.isNull("lowStockCount")) o.optInt("lowStockCount") else null,
            activePoCount = if (o.has("activePoCount") && !o.isNull("activePoCount")) o.optInt("activePoCount") else null,
            activePoValue = if (o.has("activePoValue") && !o.isNull("activePoValue")) o.optLong("activePoValue") else null,
            trendPoints = trendPoints,
            groupSlices = groupSlices,
            isFromServer = true,
            isCachedSnapshot = true,
            cachedAtEpochMs = cachedAtEpochMs
        )
    }
}
