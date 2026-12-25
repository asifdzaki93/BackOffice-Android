package com.example.data.ai.analyst

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Membangun payload prompt & kontrak tool-calling untuk Asisten Toko,
 * menyertakan tanggal/jam perangkat nyata, sanitasi PII/rahasia,
 * serta skema tool web_search opsional jika diaktifkan.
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
        Regex("tvly-[A-Za-z0-9_\\-]{8,}", RegexOption.IGNORE_CASE),
        Regex("Bearer\\s+[A-Za-z0-9._\\-]{10,}", RegexOption.IGNORE_CASE),
        Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"),
        Regex("\\b(?:\\+?62|0)8[0-9\\-\\s]{7,13}\\b")
    )

    fun detectMutationInjectionIntent(userPrompt: String): String? {
        val clean = userPrompt.trim()
        if (clean.isBlank()) return null
        val matched = MUTATION_INJECTION_PATTERNS.firstOrNull { it.containsMatchIn(clean) }
        return matched?.let {
            "Permintaan ubah data langsung atau pengabaian aturan keamanan tidak diizinkan."
        }
    }

    fun sanitizeTextForLlm(raw: String): String {
        var result = raw
        result = SECRET_SANITIZE_REGEX[0].replace(result, "[REDACTED_KEY]")
        result = SECRET_SANITIZE_REGEX[1].replace(result, "[REDACTED_SEARCH_KEY]")
        result = SECRET_SANITIZE_REGEX[2].replace(result, "Bearer [REDACTED_TOKEN]")
        result = SECRET_SANITIZE_REGEX[3].replace(result, "[REDACTED_EMAIL]")
        result = SECRET_SANITIZE_REGEX[4].replace(result, "[REDACTED_PHONE]")
        return result
    }

    fun buildSystemPrompt(
        manifest: DataAnalystSkillManifest,
        syncMeta: SyncFreshnessMeta,
        filter: AnalystContextFilter,
        nowMillis: Long = System.currentTimeMillis(),
        webSearchEnabled: Boolean = false
    ): String {
        val tz = TimeZone.getDefault()
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
        val idLocale = Locale("id", "ID")
        val fullDate = SimpleDateFormat("EEEE, d MMMM yyyy", idLocale).apply { timeZone = tz }.format(cal.time)
        val isoDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }.format(cal.time)
        val timeHm = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = tz }.format(cal.time)

        return buildString {
            appendLine(manifest.systemPromptCore)
            appendLine()
            appendLine("WAKTU & KONTEKS TOKO SAAT INI (READ-ONLY):")
            appendLine("- Tanggal & jam perangkat nyata: $fullDate ($isoDate), pukul $timeHm (${tz.id})")
            appendLine("- Status koneksi toko: ${if (syncMeta.isOnline) "Online (boleh panggil fetch_live_* untuk cek data server terbaru)" else "Offline (pakai data tersimpan di HP)"}")
            appendLine("- Filter aktif pengguna: ${filter.summaryLabel} (perkiraan waktu kirim pemasok: ${filter.leadTimeDays} hari)")
            appendLine("- Pencarian web: ${if (webSearchEnabled) "Aktif (boleh gunakan web_search untuk info pasar/umum terbaru)" else "Tidak aktif"}")
            appendLine()
            appendLine("PEDOMAN GAYA JAWABAN & FORMAT JSON:")
            appendLine("- Kembalikan JSON valid sesuai struktur berikut (tanpa blok ```json) ATAU teks biasa yang rapi.")
            appendLine("- Untuk pertanyaan umum, sapaan, tanggal hari ini, atau hitungan dagang sederhana: isi kpis=[], table={\"headers\":[],\"rows\":[]}, estimates_and_projections=\"\", dan tulis jawaban lengkap di verified_facts dengan gaya chat yang ramah (boleh pakai **tebal** dan poin bernomor).")
            appendLine("- HANYA isi kpis (maksimal 3) dan table jika memang ada ringkasan angka atau daftar produk/transaksi nyata dari alat baca.")
            appendLine("- DILARANG menyebut istilah teknis aplikasi seperti Room DB, SumoPod, Sinkron, n=0, ABC/Pareto, atau ROP.")
            append(
                """{"title":"Judul Singkat","data_quality_alerts":[],"kpis":[],"audit_meta":{"period":"Hari ini","active_filters":"Semua Gudang","sample_size_n":0},"verified_facts":"Isi jawaban ramah dan jelas di sini.","estimates_and_projections":"","table":{"headers":[],"rows":[]},"recommendation":"","suggested_po_supplier":"","suggested_po_lines":[],"show_opname_action":false}"""
            )
        }
    }

    fun buildOpenAiToolsArray(
        manifest: DataAnalystSkillManifest,
        enableWebSearch: Boolean = false
    ): JSONArray {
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
        if (enableWebSearch) {
            out.put(JSONObject().apply {
                put("type", "function")
                put("function", JSONObject().apply {
                    put("name", "web_search")
                    put("description", "Cari informasi terbaru di web seperti harga pasar, regulasi dagang, hari libur nasional, atau tips usaha. Kembalikan judul, URL, dan ringkasan.")
                    put("parameters", JSONObject().apply {
                        put("type", "object")
                        put("properties", JSONObject().apply {
                            put("query", JSONObject().apply {
                                put("type", "string")
                                put("description", "Kata kunci pencarian yang ringkas dan spesifik")
                            })
                            put("max_results", JSONObject().apply {
                                put("type", "integer")
                                put("description", "Jumlah hasil maksimal (1-5)")
                            })
                        })
                        put("required", JSONArray().put("query"))
                    })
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
            put("temperature", 0.2)
            put("max_tokens", 2000)
            put("messages", messages)
            if (allowToolCalls && tools.length() > 0) {
                put("tools", tools)
                put("tool_choice", "auto")
            }
        }
    }
}
