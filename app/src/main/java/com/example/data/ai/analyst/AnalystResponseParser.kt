package com.example.data.ai.analyst

import org.json.JSONArray
import org.json.JSONObject

/**
 * Mengurai respons JSON terstruktur dari LLM (`data_analyst_pro`) menjadi
 * model `AnalystStructuredCard` siap render ke komponen Fluent 2.
 */
object AnalystResponseParser {

    fun parseResponse(
        rawContent: String,
        defaultFilter: AnalystContextFilter,
        syncMeta: SyncFreshnessMeta,
        toolsUsed: List<String> = emptyList(),
        isOfflineFallback: Boolean = false
    ): AnalystStructuredCard {
        val cleaned = extractJsonObject(rawContent)
        val obj = runCatching { JSONObject(cleaned) }.getOrNull()
            ?: return buildTextFallbackCard(rawContent, defaultFilter, syncMeta, toolsUsed, isOfflineFallback)

        val title = obj.optString("title", "Ringkasan Analis Data").trim().ifBlank { "Ringkasan Analis Data" }
        val alerts = parseStringArray(obj.optJSONArray("data_quality_alerts")).toMutableList()
        if (syncMeta.isStale && alerts.none { it.contains("sinkron", ignoreCase = true) || it.contains("stale", ignoreCase = true) }) {
            alerts.add(0, "Data lokal belum tersinkron terbaru (${syncMeta.lastSyncLabel}); angka mencerminkan snapshot lokal terakhir.")
        }

        val kpis = mutableListOf<AnalystKpiMetric>()
        obj.optJSONArray("kpis")?.let { arr ->
            for (i in 0 until minOf(arr.length(), 3)) {
                val ko = arr.optJSONObject(i) ?: continue
                val label = ko.optString("label", "").trim()
                val value = ko.optString("value", "").trim()
                if (label.isNotBlank() && value.isNotBlank()) {
                    kpis += AnalystKpiMetric(
                        label = label,
                        value = value,
                        tone = parseTone(ko.optString("tone", "neutral"))
                    )
                }
            }
        }

        val auditObj = obj.optJSONObject("audit_meta")
        val auditMeta = AnalystAuditMeta(
            period = auditObj?.optString("period", "")?.trim()?.ifBlank { "${defaultFilter.periodDays} hari" }
                ?: "${defaultFilter.periodDays} hari",
            activeFilters = auditObj?.optString("active_filters", "")?.trim()?.ifBlank { defaultFilter.summaryLabel }
                ?: defaultFilter.summaryLabel,
            sampleSizeN = (auditObj?.optInt("sample_size_n", 0) ?: 0).coerceAtLeast(0)
        )

        val verifiedFacts = obj.optString("verified_facts", "").trim()
        val estimates = obj.optString("estimates_and_projections", "").trim()
        val recommendation = obj.optString("recommendation", "").trim()

        val tableObj = obj.optJSONObject("table")
        val headers = parseStringArray(tableObj?.optJSONArray("headers"))
        val rows = mutableListOf<AnalystTableRow>()
        tableObj?.optJSONArray("rows")?.let { rArr ->
            for (i in 0 until minOf(rArr.length(), 25)) {
                val ro = rArr.optJSONObject(i) ?: continue
                val cells = parseStringArray(ro.optJSONArray("cells"))
                if (cells.isNotEmpty()) {
                    rows += AnalystTableRow(
                        cells = cells,
                        badgeTone = parseTone(ro.optString("badge_tone", "neutral"))
                    )
                }
            }
        }

        val suggestedSupplier = obj.optString("suggested_po_supplier", "").trim()
        val suggestedPoLines = mutableListOf<AnalystSuggestedPoLine>()
        obj.optJSONArray("suggested_po_lines")?.let { poArr ->
            for (i in 0 until minOf(poArr.length(), 25)) {
                val poObj = poArr.optJSONObject(i) ?: continue
                val itemId = poObj.optString("item_id", "").trim()
                val itemName = poObj.optString("item_name", "").trim()
                val qty = poObj.optInt("qty", 0)
                if (itemId.isNotBlank() && itemName.isNotBlank() && qty > 0) {
                    suggestedPoLines += AnalystSuggestedPoLine(
                        itemId = itemId,
                        itemName = itemName,
                        qty = qty,
                        unit = poObj.optString("unit", "PCS").trim().ifBlank { "PCS" },
                        estimatedUnitCost = poObj.optLong("estimated_unit_cost", 0L).coerceAtLeast(0L)
                    )
                }
            }
        }

        val showOpnameAction = obj.optBoolean("show_opname_action", false) ||
            toolsUsed.contains("query_stock_opname_progress")

        return AnalystStructuredCard(
            title = title,
            modeLabel = if (isOfflineFallback) "Lokal" else "Aktif",
            isOfflineFallback = isOfflineFallback,
            isMutationRefused = false,
            dataQualityAlerts = alerts.distinct(),
            kpis = kpis,
            auditMeta = auditMeta,
            verifiedFacts = verifiedFacts,
            estimatesAndProjections = estimates,
            tableHeaders = headers,
            tableRows = rows,
            recommendation = recommendation,
            suggestedPoSupplier = suggestedSupplier,
            suggestedPoLines = suggestedPoLines,
            showOpnameAction = showOpnameAction,
            toolsUsed = toolsUsed
        )
    }

    private fun buildTextFallbackCard(
        rawText: String,
        filter: AnalystContextFilter,
        syncMeta: SyncFreshnessMeta,
        toolsUsed: List<String>,
        isOfflineFallback: Boolean
    ): AnalystStructuredCard {
        val alerts = buildList {
            if (syncMeta.isStale) add("Data lokal belum sinkron terbaru (${syncMeta.lastSyncLabel}).")
        }
        return AnalystStructuredCard(
            title = "Ringkasan Analis Data",
            modeLabel = if (isOfflineFallback) "Lokal" else "Aktif",
            isOfflineFallback = isOfflineFallback,
            dataQualityAlerts = alerts,
            auditMeta = AnalystAuditMeta(
                period = "${filter.periodDays} hari",
                activeFilters = filter.summaryLabel,
                sampleSizeN = 0
            ),
            verifiedFacts = rawText.trim().ifBlank { "Belum ada hasil analisis yang dapat ditampilkan." },
            toolsUsed = toolsUsed
        )
    }

    private fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        return if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
    }

    private fun parseStringArray(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            arr.optString(i, "").trim().takeIf { it.isNotBlank() }
        }
    }

    private fun parseTone(raw: String): AnalystTone = when (raw.trim().lowercase()) {
        "brand", "blue", "info" -> AnalystTone.BRAND
        "positive", "success", "emerald", "green" -> AnalystTone.POSITIVE
        "warning", "amber", "yellow" -> AnalystTone.WARNING
        "danger", "error", "rose", "red" -> AnalystTone.DANGER
        else -> AnalystTone.NEUTRAL
    }
}
