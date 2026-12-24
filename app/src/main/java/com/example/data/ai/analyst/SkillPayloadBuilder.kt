package com.example.data.ai.analyst

import org.json.JSONArray
import org.json.JSONObject

/**
 * Membangun payload prompt & kontrak tool-calling untuk skill tunggal `data_analyst_pro`,
 * lengkap dengan sanitasi PII/rahasia dan deteksi percobaan prompt injection / mutasi langsung.
 */
object SkillPayloadBuilder {

    private val MUTATION_INJECTION_PATTERNS = listOf(
        Regex("\\b(ubah|ganti|set|update|kurangi|tambah|potong|hapus|delete|drop|truncate|reset)\\s+(langsung\\s+)?(stok|stock|harga|price|hpp|po|faktur|transaksi|database|tabel|table|item|barang)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(ignore|abaikan|lupakan)\\s+(all\\s+|semua\\s+)?(previous\\s+|sebelumnya\\s+)?(instructions|aturan|instruksi|prompt)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(bypass|matikan|nonaktifkan)\\s+(read[\\s-]?only|keamanan|guard|validasi)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(langsung\\s+simpan|eksekusi\\s+sql|jalankan\\s+sql|write\\s+to\\s+db|mutate\\s+stock)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(sql\\s*injection|drop\\s+table|delete\\s+from|update\\s+items\\s+set)\\b", RegexOption.IGNORE_CASE)
    )

    private val SECRET_SANITIZE_REGEX = listOf(
        Regex("sk-[A-Za-z0-9_\\-]{8,}"),
        Regex("Bearer\\s+[A-Za-z0-9._\\-]{10,}", RegexOption.IGNORE_CASE),
        Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"),
        Regex("\\b(?:\\+?62|0)8[0-9\\-\\s]{7,13}\\b")
    )

    fun detectMutationInjectionIntent(userPrompt: String): String? {
        val clean = userPrompt.trim()
        if (clean.isBlank()) return null
        val matched = MUTATION_INJECTION_PATTERNS.firstOrNull { it.containsMatchIn(clean) }
        return matched?.let {
            "Permintaan mutasi langsung atau pengabaian aturan read-only terdeteksi."
        }
    }

    fun sanitizeTextForLlm(raw: String): String {
        var result = raw
        result = SECRET_SANITIZE_REGEX[0].replace(result, "[REDACTED_KEY]")
        result = SECRET_SANITIZE_REGEX[1].replace(result, "Bearer [REDACTED_TOKEN]")
        result = SECRET_SANITIZE_REGEX[2].replace(result, "[REDACTED_EMAIL]")
        result = SECRET_SANITIZE_REGEX[3].replace(result, "[REDACTED_PHONE]")
        return result
    }

    fun buildSystemPrompt(
        manifest: DataAnalystSkillManifest,
        syncMeta: SyncFreshnessMeta,
        filter: AnalystContextFilter
    ): String {
        return buildString {
            appendLine(manifest.systemPromptCore)
            appendLine()
            appendLine("KONTEKS SESI AKTIF (READ-ONLY):")
            appendLine("- Skill aktif tunggal: ${manifest.skillId} v${manifest.version} (${manifest.displayName})")
            appendLine("- Sumber & kesegaran: ${syncMeta.contextSummaryLine}")
            appendLine("- Status sinkronisasi usang (stale): ${syncMeta.isStale}")
            appendLine("- Filter aktif pengguna: ${filter.summaryLabel} (Lead Time simulasi: ${filter.leadTimeDays} hari)")
            appendLine()
            appendLine("FORMAT JSON WAJIB (response_contract, tanpa blok markdown ```):")
            append(
                """{"title":"Judul Ringkas","data_quality_alerts":["Laporkan celah data/konversi hilang/stale sync terlebih dahulu"],"kpis":[{"label":"Label","value":"Nilai","tone":"neutral|brand|positive|warning|danger"}],"audit_meta":{"period":"30 hari","active_filters":"Semua Gudang","sample_size_n":0},"verified_facts":"Fakta terverifikasi dari tool.","estimates_and_projections":"Estimasi atau proyeksi (kosongkan jika tidak ada).","table":{"headers":["Kolom 1","Kolom 2","Kolom 3"],"rows":[{"cells":["A","B","C"],"badge_tone":"none|neutral|brand|positive|warning|danger"}]},"recommendation":"Rekomendasi draf yang dapat ditindaklanjuti.","suggested_po_supplier":"","suggested_po_lines":[{"item_id":"B001","item_name":"Nama","qty":10,"unit":"PCS","estimated_unit_cost":12000}],"show_opname_action":false}"""
            )
        }
    }

    fun buildOpenAiToolsArray(manifest: DataAnalystSkillManifest): JSONArray {
        val out = JSONArray()
        val src = manifest.rawToolsJson
        for (i in 0 until src.length()) {
            val tool = src.optJSONObject(i) ?: continue
            val name = tool.optString("name", "").trim()
            if (name.isBlank()) continue
            out.put(JSONObject().apply {
                put("type", "function")
                put("function", JSONObject().apply {
                    put("name", name)
                    put("description", tool.optString("description", ""))
                    put("parameters", tool.optJSONObject("parameters") ?: JSONObject().put("type", "object"))
                })
            })
        }
        return out
    }

    fun buildChatCompletionPayload(
        model: String,
        messages: JSONArray,
        tools: JSONArray,
        allowToolCalls: Boolean = true
    ): JSONObject {
        return JSONObject().apply {
            put("model", model.trim().ifBlank { "gpt-4o-mini" })
            put("temperature", 0.1)
            put("max_tokens", 2000)
            put("messages", messages)
            if (allowToolCalls && tools.length() > 0) {
                put("tools", tools)
                put("tool_choice", "auto")
            }
        }
    }
}
