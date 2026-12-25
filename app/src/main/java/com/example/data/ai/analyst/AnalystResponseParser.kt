package com.example.data.ai.analyst

import org.json.JSONArray
import org.json.JSONObject

/**
 * Mengurai respons JSON terstruktur atau teks percakapan dari LLM
 * menjadi model `AnalystStructuredCard` yang bersih tanpa jargon teknis.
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

        val title = sanitizeMerchantJargon(
            obj.optString("title", "Jawaban Asisten").trim().ifBlank { "Jawaban Asisten" }
        )
        val alerts = parseStringArray(obj.optJSONArray("data_quality_alerts"))
            .map(::sanitizeMerchantJargon)
            .filter {
                it.isNotBlank() &&
                    !it.contains("belum tersinkron", ignoreCase = true) &&
                    !it.contains("snapshot lokal", ignoreCase = true)
            }
            .toMutableList()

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

        val verifiedFacts = sanitizeMerchantJargon(obj.optString("verified_facts", "").trim())
        val estimates = sanitizeMerchantJargon(obj.optString("estimates_and_projections", "").trim())
        val recommendation = sanitizeMerchantJargon(obj.optString("recommendation", "").trim())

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

        // Jika seluruh KPI bernilai 0 dan tidak ada baris tabel (misal jawaban umum/tanggal/sapaan), bersihkan strip KPI
        val effectiveKpis = if (rows.isEmpty() && kpis.isNotEmpty() && kpis.all { isZeroOrBlankKpi(it.value) }) {
            emptyList()
        } else {
            kpis
        }

        return AnalystStructuredCard(
            title = title,
            modeLabel = if (isOfflineFallback) "Offline" else "Siap",
            isOfflineFallback = isOfflineFallback,
            isMutationRefused = false,
            dataQualityAlerts = alerts.distinct(),
            kpis = effectiveKpis,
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
        val cleanBody = sanitizeMerchantJargon(
            rawText.trim()
                .removePrefix("```markdown")
                .removePrefix("```md")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
        ).ifBlank { "Maaf, saya belum menerima jawaban yang jelas. Silakan coba kirim ulang pertanyaan Anda." }

        val alerts = if (!syncMeta.isOnline) {
            listOf("Mode offline aktif — memakai data terakhir yang tersimpan di HP.")
        } else {
            emptyList()
        }

        return AnalystStructuredCard(
            title = "Jawaban Asisten",
            modeLabel = if (isOfflineFallback) "Offline" else "Siap",
            isOfflineFallback = isOfflineFallback,
            dataQualityAlerts = alerts,
            auditMeta = AnalystAuditMeta(
                period = "${filter.periodDays} hari",
                activeFilters = filter.summaryLabel,
                sampleSizeN = 0
            ),
            verifiedFacts = cleanBody,
            toolsUsed = toolsUsed
        )
    }

    fun isZeroOrBlankKpi(value: String): Boolean {
        val v = value.trim().lowercase()
        return v.isBlank() ||
            v == "0" ||
            v == "0%" ||
            v == "0.0%" ||
            v == "0,0%" ||
            v == "rp 0" ||
            v == "rp0" ||
            v == "0 pcs" ||
            v == "0 sku" ||
            v == "-"
    }

    private fun sanitizeMerchantJargon(text: String): String {
        if (text.isBlank()) return ""
        return text
            .replace(Regex("\\bRoom\\s*DB\\b", RegexOption.IGNORE_CASE), "catatan toko di HP")
            .replace(Regex("\\bSumoPod\\s*AI\\b", RegexOption.IGNORE_CASE), "Asisten AI")
            .replace(Regex("\\bSumoPod\\b", RegexOption.IGNORE_CASE), "Asisten AI")
            .replace("Sumber: catatan toko di HP", "")
            .trim()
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
