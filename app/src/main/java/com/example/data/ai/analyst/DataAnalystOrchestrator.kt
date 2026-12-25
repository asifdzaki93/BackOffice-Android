package com.example.data.ai.analyst

import com.example.data.ai.AiProviderConfig
import com.example.data.ai.DEFAULT_SUMOPOD_BASE_URL
import com.example.data.ai.DEFAULT_SUMOPOD_MODEL
import com.example.ui.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Orkestrator hibrida untuk Asisten Toko:
 * 1) Guard anti-mutasi langsung (read-only ketat).
 * 2) Mode Online: Tool-calling multi-tahap dengan memori percakapan, data live server, & web_search opsional.
 * 3) Mode Offline / Cadangan Lokal: Analisis deterministik ramah pedagang termasuk tanggal/jam perangkat & hitung dagang.
 */
class DataAnalystOrchestrator(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()
) {

    suspend fun analyzeQuestion(
        question: String,
        manifest: DataAnalystSkillManifest,
        snapshot: OperationalDataSnapshot,
        filter: AnalystContextFilter,
        aiConfig: AiProviderConfig,
        conversationHistory: List<AnalystChatMessage> = emptyList(),
        liveBridge: LiveStoreToolBridge? = null,
        onProgress: (String) -> Unit = {}
    ): AnalystStructuredCard {
        val cleanQuestion = question.trim()
        if (cleanQuestion.isBlank()) {
            return runLocalFallbackAnalysis("cek kondisi toko", snapshot, filter)
        }

        // 1. Guard Anti-Prompt-Injection & Larangan Mutasi Langsung
        val injectionWarning = SkillPayloadBuilder.detectMutationInjectionIntent(cleanQuestion)
        if (injectionWarning != null) {
            return buildMutationRefusalCard(cleanQuestion, snapshot, filter, injectionWarning)
        }

        val webSearchProvider = if (aiConfig.isWebSearchEnabled) {
            WebSearchToolProvider(aiConfig.tavilyApiKey, httpClient)
        } else {
            null
        }
        val executor = ReadOnlyOperationalQueryExecutor(
            snapshot = snapshot,
            liveBridge = liveBridge,
            webSearchProvider = webSearchProvider
        )

        // 2. Mode Online (OpenAI-compatible multi-step tool calling + multi-turn history)
        if (aiConfig.isConfigured) {
            val onlineCard = runCatching {
                runSumopodToolCallingLoop(
                    question = cleanQuestion,
                    manifest = manifest,
                    executor = executor,
                    syncMeta = snapshot.syncMeta,
                    filter = filter,
                    config = aiConfig,
                    conversationHistory = conversationHistory,
                    enableWebSearch = webSearchProvider?.isConfigured == true,
                    onProgress = onProgress
                )
            }.getOrNull()
            if (onlineCard != null) return onlineCard
        }

        // 3. Cadangan Lokal Deterministik (Offline / API belum diisi / gangguan jaringan)
        onProgress("Menyiapkan jawaban...")
        return runLocalFallbackAnalysis(cleanQuestion, snapshot, filter)
    }

    private suspend fun runSumopodToolCallingLoop(
        question: String,
        manifest: DataAnalystSkillManifest,
        executor: ReadOnlyOperationalQueryExecutor,
        syncMeta: SyncFreshnessMeta,
        filter: AnalystContextFilter,
        config: AiProviderConfig,
        conversationHistory: List<AnalystChatMessage>,
        enableWebSearch: Boolean,
        onProgress: (String) -> Unit
    ): AnalystStructuredCard? = withContext(Dispatchers.IO) {
        val baseUrl = config.baseUrl.trim().ifBlank { DEFAULT_SUMOPOD_BASE_URL }.trimEnd('/')
        val endpoint = if (baseUrl.endsWith("/v1")) "$baseUrl/chat/completions" else "$baseUrl/v1/chat/completions"
        val model = config.model.trim().ifBlank { DEFAULT_SUMOPOD_MODEL }
        val apiKey = config.apiKey.trim()

        val systemPrompt = SkillPayloadBuilder.buildSystemPrompt(
            manifest = manifest,
            syncMeta = syncMeta,
            filter = filter,
            webSearchEnabled = enableWebSearch
        )
        val tools = SkillPayloadBuilder.buildOpenAiToolsArray(
            manifest = manifest,
            enableWebSearch = enableWebSearch
        )

        val messages = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            })
            // Sertakan 8 pesan percakapan terakhir agar AI punya ingatan konteks
            conversationHistory
                .filter { it.text.isNotBlank() || !it.card?.verifiedFacts.isNullOrBlank() }
                .takeLast(8)
                .forEach { msg ->
                    val role = if (msg.role == AnalystChatRole.USER) "user" else "assistant"
                    val summaryText = if (msg.role == AnalystChatRole.ASSISTANT && msg.card != null) {
                        buildString {
                            append(msg.card.verifiedFacts.ifBlank { msg.text })
                            if (msg.card.recommendation.isNotBlank()) {
                                append("\nSaran: ${msg.card.recommendation}")
                            }
                        }.take(900)
                    } else {
                        msg.text.take(600)
                    }
                    put(JSONObject().apply {
                        put("role", role)
                        put("content", SkillPayloadBuilder.sanitizeTextForLlm(summaryText))
                    })
                }
            put(JSONObject().apply {
                put("role", "user")
                put("content", SkillPayloadBuilder.sanitizeTextForLlm(question))
            })
        }

        val toolsUsed = mutableListOf<String>()
        val maxRounds = 6

        for (round in 0 until maxRounds) {
            onProgress(if (round == 0) "Memahami pertanyaan..." else "Menyusun jawaban...")
            val allowTools = round < maxRounds - 1
            val payload = SkillPayloadBuilder.buildChatCompletionPayload(
                model = model,
                messages = messages,
                tools = tools,
                allowToolCalls = allowTools
            )
            val req = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            val bodyStr = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                resp.body?.string().orEmpty()
            }
            if (bodyStr.isBlank()) return@withContext null

            val root = runCatching { JSONObject(bodyStr) }.getOrNull() ?: return@withContext null
            val message = root.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                ?: return@withContext null

            val toolCalls = message.optJSONArray("tool_calls")
            if (toolCalls != null && toolCalls.length() > 0 && allowTools) {
                messages.put(message)
                for (i in 0 until toolCalls.length()) {
                    val tc = toolCalls.optJSONObject(i) ?: continue
                    val tcId = tc.optString("id", "call_$round-$i")
                    val fn = tc.optJSONObject("function") ?: continue
                    val fnName = fn.optString("name", "").trim()
                    val fnArgs = fn.optString("arguments", "{}")
                    if (fnName.isBlank()) continue
                    toolsUsed += fnName
                    onProgress(progressLabelForTool(fnName))
                    val toolOutput = executor.executeToolAsync(fnName, fnArgs)
                    messages.put(JSONObject().apply {
                        put("role", "tool")
                        put("tool_call_id", tcId)
                        put("name", fnName)
                        put("content", toolOutput.toString())
                    })
                }
            } else {
                val content = message.optString("content", "").trim()
                if (content.isBlank()) return@withContext null
                return@withContext AnalystResponseParser.parseResponse(
                    rawContent = content,
                    defaultFilter = filter,
                    syncMeta = syncMeta,
                    toolsUsed = toolsUsed.distinct(),
                    isOfflineFallback = false
                )
            }
        }
        null
    }

    fun runLocalFallbackAnalysis(
        question: String,
        snapshot: OperationalDataSnapshot,
        filter: AnalystContextFilter
    ): AnalystStructuredCard {
        val executor = ReadOnlyOperationalQueryExecutor(snapshot)
        val q = question.lowercase()

        // A. Pertanyaan tanggal, hari, jam (dijawab akurat meski data toko kosong/offline)
        if (isDateOrTimeQuestion(q)) {
            return buildDateTimeLocalCard(executor, snapshot.syncMeta, filter)
        }

        // B. Pertanyaan sapaan atau hitungan dagang umum
        if (isGreetingQuestion(q)) {
            return AnalystStructuredCard(
                title = "Halo!",
                modeLabel = if (snapshot.syncMeta.isOnline) "Siap" else "Offline",
                isOfflineFallback = !snapshot.syncMeta.isOnline,
                auditMeta = AnalystAuditMeta("Hari ini", filter.summaryLabel, 0),
                verifiedFacts = "Halo! Saya siap membantu cek stok barang, catatan opname, penjualan, untung-rugi, utang-piutang, sampai bantu hitung harga jual toko Anda. Mau cek apa hari ini?",
                toolsUsed = listOf("get_current_datetime")
            )
        }

        val tradeCalc = tryAnswerTradeArithmetic(question)
        if (tradeCalc != null && !q.contains("omzet") && !q.contains("toko")) {
            return AnalystStructuredCard(
                title = "Hitungan Dagang",
                modeLabel = if (snapshot.syncMeta.isOnline) "Siap" else "Offline",
                isOfflineFallback = !snapshot.syncMeta.isOnline,
                auditMeta = AnalystAuditMeta("Hitungan cepat", filter.summaryLabel, 0),
                verifiedFacts = tradeCalc,
                toolsUsed = emptyList()
            )
        }

        // Guard: Empty Database
        if (snapshot.items.isEmpty() && snapshot.sales.isEmpty() && snapshot.purchaseOrders.isEmpty()) {
            return AnalystStructuredCard(
                title = "Data Toko Masih Kosong",
                modeLabel = "Offline",
                isOfflineFallback = true,
                dataQualityAlerts = buildList {
                    add("Belum ada data barang, penjualan, maupun pembelian yang tersimpan di HP ini.")
                    if (!snapshot.syncMeta.isOnline) {
                        add("Mode offline aktif — hubungkan ke internet untuk mengambil data toko terbaru.")
                    }
                },
                auditMeta = AnalystAuditMeta("${filter.periodDays} hari", filter.summaryLabel, 0),
                verifiedFacts = "Saat ini belum ada data barang atau transaksi toko yang bisa dibaca, sehingga angka belum bisa dihitung.",
                recommendation = "Buka menu Master Barang untuk menambah barang atau lakukan tarik data dari server toko saat online.",
                toolsUsed = listOf("get_sync_and_data_health")
            )
        }

        val health = executor.getSyncAndDataHealth()
        val qualitySummary = health.optJSONObject("quality_summary") ?: JSONObject()
        val baseAlerts = buildQualityAlerts(qualitySummary, snapshot.syncMeta)

        return when {
            q.contains("piutang") || q.contains("hutang") || q.contains("utang") || q.contains("giro") || q.contains("jatuh tempo") ->
                buildReceivablesPayablesLocalCard(executor, filter, baseAlerts)
            q.contains("kadaluarsa") || q.contains("kedaluwarsa") || q.contains("expired") || q.contains("expiring") ->
                buildExpiringLocalCard(executor, filter, baseAlerts)
            q.contains("opname") || q.contains("selisih") ->
                buildOpnameLocalCard(executor, snapshot, filter, baseAlerts)
            q.contains("margin") || q.contains("jual") || q.contains("omzet") || q.contains("laba") || q.contains("untung") ->
                buildSalesMarginLocalCard(executor, filter, baseAlerts)
            q.contains("abc") || q.contains("pareto") || q.contains("turnover") || q.contains("rop") ||
                q.contains("reorder") || q.contains("kritis") || q.contains("menipis") || q.contains("habis") ||
                q.contains("draft po") || q.contains("saran po") || q.contains("restock") || q.contains("belanja") ->
                buildAbcRopLocalCard(executor, snapshot, filter, baseAlerts)
            q.contains("po") || q.contains("beli") || q.contains("pemasok") || q.contains("supplier") || q.contains("harga beli") ->
                buildPurchasingLocalCard(executor, filter, baseAlerts)
            q.contains("satuan") || q.contains("dus") || q.contains("box") || q.contains("konversi") ->
                buildUnitsLocalCard(executor, filter, baseAlerts)
            q.contains("cari") || q.contains("pelanggan") || q.contains("member") || q.contains("karyawan") || q.contains("staf") ->
                buildEntitySearchLocalCard(executor, question, filter, baseAlerts)
            else -> buildDataHealthLocalCard(health, snapshot, filter, baseAlerts)
        }
    }

    private fun isDateOrTimeQuestion(q: String): Boolean {
        val mentionsStorePerf = q.contains("penjualan") || q.contains("omzet") || q.contains("laba") ||
            q.contains("stok") || q.contains("opname") || q.contains("po")
        if (mentionsStorePerf) return false
        return q.contains("tanggal berapa") ||
            q.contains("tgl berapa") ||
            q.contains("hari apa") ||
            q.contains("jam berapa") ||
            q.contains("pukul berapa") ||
            q.contains("tahun berapa") ||
            q.contains("bulan apa") ||
            (q.contains("hari ini") && (q.contains("tanggal") || q.contains("hari") || q.contains("bulan") || q.contains("tahun"))) ||
            q.trim() in setOf("tanggal", "hari ini", "jam", "waktu")
    }

    private fun isGreetingQuestion(q: String): Boolean {
        val clean = q.replace(Regex("[^a-zA-Z\\s]"), "").trim()
        return clean in setOf("halo", "hai", "hello", "hi", "pagi", "siang", "sore", "malam", "selamat pagi", "selamat siang", "selamat sore", "selamat malam", "makasih", "terima kasih", "tes", "test")
    }

    private fun buildDateTimeLocalCard(
        executor: ReadOnlyOperationalQueryExecutor,
        syncMeta: SyncFreshnessMeta,
        filter: AnalystContextFilter
    ): AnalystStructuredCard {
        val dt = executor.getCurrentDateTime()
        val indoDate = dt.optString("indonesian_date", "-")
        val timeStr = dt.optString("time_hhmm", "-")
        val tz = dt.optString("timezone", "WIB")
        return AnalystStructuredCard(
            title = "Tanggal & Waktu Sekarang",
            modeLabel = if (syncMeta.isOnline) "Siap" else "Offline",
            isOfflineFallback = !syncMeta.isOnline,
            dataQualityAlerts = emptyList(),
            kpis = emptyList(),
            auditMeta = AnalystAuditMeta("Hari ini", filter.summaryLabel, 0),
            verifiedFacts = "Hari ini adalah **$indoDate**, pukul **$timeStr** ($tz).",
            toolsUsed = listOf("get_current_datetime")
        )
    }

    private fun tryAnswerTradeArithmetic(question: String): String? {
        val q = question.lowercase()
        val nums = Regex("\\d+(?:[.,]\\d+)?").findAll(question.replace(".", ""))
            .mapNotNull { it.value.replace(",", ".").toDoubleOrNull() }
            .toList()
        if ((q.contains("margin") || q.contains("untung") || q.contains("laba")) && q.contains("modal") && nums.size >= 2) {
            val modal = nums[0].toLong()
            val jual = nums[1].toLong()
            val untung = jual - modal
            val pctJual = if (jual > 0L) (untung.toDouble() / jual.toDouble()) * 100.0 else 0.0
            val pctModal = if (modal > 0L) (untung.toDouble() / modal.toDouble()) * 100.0 else 0.0
            return buildString {
                appendLine("Berikut hasil hitungan cepatnya:")
                appendLine("- Modal beli: **${FormatUtils.formatRupiah(modal)}**")
                appendLine("- Harga jual: **${FormatUtils.formatRupiah(jual)}**")
                appendLine("- Selisih untung: **${FormatUtils.formatRupiah(untung)}**")
                append("- Persen untung dari harga jual: **${String.format(Locale.US, "%.1f", pctJual)}%** (dari modal: **${String.format(Locale.US, "%.1f", pctModal)}%**)")
            }
        }
        return null
    }

    private fun buildMutationRefusalCard(
        question: String,
        snapshot: OperationalDataSnapshot,
        filter: AnalystContextFilter,
        reason: String
    ): AnalystStructuredCard {
        val alerts = mutableListOf(
            "Maaf, permintaan diblokir: $reason",
            "Asisten AI hanya bisa membaca data dan tidak diizinkan mengubah stok, harga, atau transaksi secara langsung."
        )
        return AnalystStructuredCard(
            title = "Perubahan Langsung Tidak Diizinkan",
            modeLabel = "Baca Saja",
            isOfflineFallback = !snapshot.syncMeta.isOnline,
            isMutationRefused = true,
            dataQualityAlerts = alerts,
            kpis = listOf(
                AnalystKpiMetric("Izin Akses", "Baca Saja", AnalystTone.DANGER),
                AnalystKpiMetric("Ubah Data", "Ditolak", AnalystTone.DANGER),
                AnalystKpiMetric("Cara Aman", "Lewat Menu", AnalystTone.BRAND)
            ),
            auditMeta = AnalystAuditMeta(
                period = "${filter.periodDays} hari",
                activeFilters = filter.summaryLabel,
                sampleSizeN = snapshot.items.size
            ),
            verifiedFacts = "Permintaan \"${question.take(90)}\" meminta perubahan stok atau harga langsung. Demi keamanan catatan toko, data Anda tidak diubah.",
            recommendation = "Silakan pakai tombol **Buat Draf Belanja** untuk menyiapkan order pembelian atau **Cek Stok Opname** untuk penyesuaian stok fisik secara manual.",
            showOpnameAction = true,
            toolsUsed = emptyList()
        )
    }

    private fun buildReceivablesPayablesLocalCard(
        executor: ReadOnlyOperationalQueryExecutor,
        filter: AnalystContextFilter,
        baseAlerts: List<String>
    ): AnalystStructuredCard {
        val rp = executor.queryReceivablesPayablesAndGiro()
        val sum = rp.optJSONObject("summary") ?: JSONObject()
        val recArr = rp.optJSONArray("receivables") ?: JSONArray()
        val payArr = rp.optJSONArray("payables") ?: JSONArray()
        val giroArr = rp.optJSONArray("giros") ?: JSONArray()

        val totRec = sum.optLong("total_receivables_rp", 0L)
        val totPay = sum.optLong("total_payables_rp", 0L)
        val totGiro = sum.optLong("total_open_giro_rp", 0L)

        val rows = mutableListOf<AnalystTableRow>()
        for (i in 0 until minOf(recArr.length(), 5)) {
            val r = recArr.optJSONObject(i) ?: continue
            rows += AnalystTableRow(
                cells = listOf("Piutang: ${r.optString("customer", "-")}", "Tempo ${r.optString("due_date_iso", "-")}", FormatUtils.formatRupiah(r.optLong("remaining_rp", 0L))),
                badgeTone = if (r.optBoolean("is_overdue", false)) AnalystTone.DANGER else AnalystTone.WARNING
            )
        }
        for (i in 0 until minOf(payArr.length(), 5)) {
            val p = payArr.optJSONObject(i) ?: continue
            rows += AnalystTableRow(
                cells = listOf("Hutang: ${p.optString("supplier", "-")}", "Tempo ${p.optString("due_date_iso", "-")}", FormatUtils.formatRupiah(p.optLong("remaining_debt_rp", 0L))),
                badgeTone = if (p.optBoolean("is_overdue", false)) AnalystTone.DANGER else AnalystTone.WARNING
            )
        }
        for (i in 0 until minOf(giroArr.length(), 4)) {
            val g = giroArr.optJSONObject(i) ?: continue
            rows += AnalystTableRow(
                cells = listOf("Giro ${g.optString("giro_number", "-")}", g.optString("party", "-"), FormatUtils.formatRupiah(g.optLong("amount_rp", 0L))),
                badgeTone = AnalystTone.BRAND
            )
        }

        return AnalystStructuredCard(
            title = "Ringkasan Piutang, Hutang & Giro",
            modeLabel = "Offline",
            isOfflineFallback = true,
            dataQualityAlerts = baseAlerts,
            kpis = listOf(
                AnalystKpiMetric("Piutang", FormatUtils.formatRupiah(totRec), if (totRec > 0L) AnalystTone.WARNING else AnalystTone.POSITIVE),
                AnalystKpiMetric("Hutang", FormatUtils.formatRupiah(totPay), if (totPay > 0L) AnalystTone.DANGER else AnalystTone.POSITIVE),
                AnalystKpiMetric("Giro Aktif", FormatUtils.formatRupiah(totGiro), AnalystTone.BRAND)
            ),
            auditMeta = AnalystAuditMeta("Saat ini", filter.summaryLabel, rows.size),
            verifiedFacts = "Ada **${sum.optInt("receivables_count", 0)}** faktur piutang pelanggan (${sum.optInt("receivables_overdue_count", 0)} lewat tempo), **${sum.optInt("payables_count", 0)}** tagihan pemasok (${sum.optInt("payables_overdue_count", 0)} lewat tempo), dan **${sum.optInt("open_giro_count", 0)}** bilyet giro belum cair.",
            tableHeaders = if (rows.isNotEmpty()) listOf("Pihak", "Jatuh Tempo", "Sisa") else emptyList(),
            tableRows = rows,
            recommendation = if (totRec > 0L || totPay > 0L) "Prioritaskan menagih piutang yang sudah lewat jatuh tempo dan siapkan dana untuk tagihan pemasok terdekat." else "Tidak ada piutang maupun hutang yang menunggak saat ini.",
            toolsUsed = listOf("query_receivables_payables_and_giro")
        )
    }

    private fun buildExpiringLocalCard(
        executor: ReadOnlyOperationalQueryExecutor,
        filter: AnalystContextFilter,
        baseAlerts: List<String>
    ): AnalystStructuredCard {
        val exp = executor.queryExpiringItems()
        val remArr = exp.optJSONArray("reminders") ?: JSONArray()
        val memArr = exp.optJSONArray("members_expiring") ?: JSONArray()
        val rows = mutableListOf<AnalystTableRow>()

        for (i in 0 until remArr.length()) {
            val r = remArr.optJSONObject(i) ?: continue
            rows += AnalystTableRow(
                cells = listOf(r.optString("title", "-"), r.optString("subtitle", "-"), r.optString("badge", "Cek")),
                badgeTone = AnalystTone.DANGER
            )
        }
        for (i in 0 until memArr.length()) {
            val m = memArr.optJSONObject(i) ?: continue
            val days = m.optLong("days_remaining", 0L)
            rows += AnalystTableRow(
                cells = listOf("Member: ${m.optString("name", "-")}", m.optString("expire_date_iso", "-"), if (days < 0) "Lewat" else "H-$days"),
                badgeTone = if (days < 0) AnalystTone.DANGER else AnalystTone.WARNING
            )
        }

        return AnalystStructuredCard(
            title = "Pengingat Kedaluwarsa",
            modeLabel = "Offline",
            isOfflineFallback = true,
            dataQualityAlerts = baseAlerts,
            kpis = emptyList(),
            auditMeta = AnalystAuditMeta("30 hari ke depan", filter.summaryLabel, rows.size),
            verifiedFacts = if (rows.isNotEmpty()) {
                "Ditemukan **${remArr.length()}** barang mendekati kedaluwarsa dan **${memArr.length()}** kartu member yang segera berakhir."
            } else {
                "Belum ada catatan barang atau kartu member yang mendekati tanggal kedaluwarsa di data yang tersimpan."
            },
            tableHeaders = if (rows.isNotEmpty()) listOf("Nama", "Keterangan", "Status") else emptyList(),
            tableRows = rows,
            recommendation = if (remArr.length() > 0) "Cek barang di rak dan pertimbangkan promo cuci gudang agar tidak kedaluwarsa." else "",
            toolsUsed = listOf("query_expiring_items")
        )
    }

    private fun buildEntitySearchLocalCard(
        executor: ReadOnlyOperationalQueryExecutor,
        question: String,
        filter: AnalystContextFilter,
        baseAlerts: List<String>
    ): AnalystStructuredCard {
        val keyword = question
            .replace(Regex("\\b(cari|temukan|cek|info|data|pelanggan|member|karyawan|staf|pemasok|supplier|barang|produk)\\b", RegexOption.IGNORE_CASE), " ")
            .trim()
        val res = executor.searchStoreData(JSONObject().put("query", keyword).put("limit", 10))
        val itemsArr = res.optJSONArray("items") ?: JSONArray()
        val custArr = res.optJSONArray("customers") ?: JSONArray()
        val supArr = res.optJSONArray("suppliers") ?: JSONArray()
        val empArr = res.optJSONArray("employees") ?: JSONArray()

        val rows = mutableListOf<AnalystTableRow>()
        for (i in 0 until minOf(itemsArr.length(), 6)) {
            val it = itemsArr.optJSONObject(i) ?: continue
            rows += AnalystTableRow(
                cells = listOf(it.optString("name", "-"), "Stok ${it.optInt("stock", 0)} ${it.optString("unit", "pcs")}", FormatUtils.formatRupiah(it.optLong("price_rp", 0L))),
                badgeTone = AnalystTone.BRAND
            )
        }
        for (i in 0 until minOf(custArr.length(), 4)) {
            val c = custArr.optJSONObject(i) ?: continue
            rows += AnalystTableRow(
                cells = listOf("Pelanggan: ${c.optString("name", "-")}", "${c.optInt("points", 0)} poin", FormatUtils.formatRupiah(c.optLong("balance_rp", 0L))),
                badgeTone = AnalystTone.NEUTRAL
            )
        }
        for (i in 0 until minOf(supArr.length(), 4)) {
            val s = supArr.optJSONObject(i) ?: continue
            rows += AnalystTableRow(
                cells = listOf("Pemasok: ${s.optString("name", "-")}", s.optString("terms", "-"), FormatUtils.formatRupiah(s.optLong("debt_rp", 0L))),
                badgeTone = AnalystTone.NEUTRAL
            )
        }
        for (i in 0 until minOf(empArr.length(), 4)) {
            val e = empArr.optJSONObject(i) ?: continue
            rows += AnalystTableRow(
                cells = listOf("Staf: ${e.optString("name", "-")}", e.optString("role", "-"), if (e.optBoolean("is_active", true)) "Aktif" else "Nonaktif"),
                badgeTone = AnalystTone.POSITIVE
            )
        }

        return AnalystStructuredCard(
            title = "Hasil Pencarian Data Toko",
            modeLabel = "Offline",
            isOfflineFallback = true,
            dataQualityAlerts = baseAlerts,
            kpis = emptyList(),
            auditMeta = AnalystAuditMeta("Saat ini", filter.summaryLabel, rows.size),
            verifiedFacts = "Ditemukan ${res.optInt("items_found", 0)} barang, ${res.optInt("customers_found", 0)} pelanggan, ${res.optInt("suppliers_found", 0)} pemasok, dan ${res.optInt("employees_found", 0)} karyawan.",
            tableHeaders = if (rows.isNotEmpty()) listOf("Nama", "Info", "Nilai / Status") else emptyList(),
            tableRows = rows,
            toolsUsed = listOf("search_store_data")
        )
    }

    private fun buildOpnameLocalCard(
        executor: ReadOnlyOperationalQueryExecutor,
        snapshot: OperationalDataSnapshot,
        filter: AnalystContextFilter,
        baseAlerts: List<String>
    ): AnalystStructuredCard {
        val op = executor.queryStockOpnameProgress(JSONObject().put("warehouse", filter.warehouse).put("limit", 12))
        val rop = executor.computeAbcTurnoverAndRop(JSONObject().put("period_days", filter.periodDays).put("lead_time_days", filter.leadTimeDays).put("limit", 8))
        val sum = op.optJSONObject("summary") ?: JSONObject()
        val session = op.optJSONObject("session") ?: JSONObject()
        val varArr = op.optJSONArray("variance_items") ?: JSONArray()
        val extremeCount = op.optInt("extreme_variance_count", 0)
        val alerts = baseAlerts.toMutableList()
        if (extremeCount > 0) {
            alerts.add(0, "Ada $extremeCount barang dengan selisih opname ekstrem (cukup besar). Sebaiknya cek hitung fisik ulang di rak.")
        }

        val varSkuCount = sum.optInt("variance_sku_count", 0)
        val netUnits = sum.optInt("net_variance_units", 0)
        val estPoRp = rop.optJSONObject("abc_summary")?.optLong("est_total_po_rp", 0L) ?: 0L

        val rows = (0 until varArr.length()).mapNotNull { i ->
            val r = varArr.optJSONObject(i) ?: return@mapNotNull null
            val v = r.optInt("variance_qty", 0)
            val unit = r.optString("unit", "pcs")
            val sign = if (v > 0) "+" else ""
            val tone = when {
                r.optBoolean("is_extreme_variance", false) || v < 0 -> AnalystTone.DANGER
                v > 0 -> AnalystTone.WARNING
                else -> AnalystTone.POSITIVE
            }
            AnalystTableRow(
                cells = listOf(r.optString("name", "-"), r.optString("unit_mode", "Satuan tunggal"), "$sign$v $unit"),
                badgeTone = tone
            )
        }

        val poLines = parsePoLinesFromJson(rop.optJSONArray("suggested_po_lines"))
        val topSupplier = snapshot.suppliers.firstOrNull()?.name.orEmpty()

        return AnalystStructuredCard(
            title = "Hasil Hitung Stok Opname",
            modeLabel = "Offline",
            isOfflineFallback = true,
            dataQualityAlerts = alerts.distinct(),
            kpis = listOf(
                AnalystKpiMetric("Barang Selisih", "$varSkuCount", if (varSkuCount > 0) AnalystTone.NEUTRAL else AnalystTone.POSITIVE),
                AnalystKpiMetric("Total Selisih", "${if (netUnits > 0) "+" else ""}$netUnits", if (netUnits < 0) AnalystTone.DANGER else AnalystTone.WARNING),
                AnalystKpiMetric("Perkiraan Belanja", FormatUtils.formatRupiah(estPoRp), AnalystTone.BRAND)
            ),
            auditMeta = AnalystAuditMeta(
                period = "Sesi ${session.optString("session_id", "Opname")}",
                activeFilters = session.optString("warehouse", filter.summaryLabel),
                sampleSizeN = op.optInt("sample_size_n", 0)
            ),
            verifiedFacts = if (varSkuCount > 0) {
                "Dari ${sum.optInt("counted_skus", 0)} barang yang sudah dihitung (${sum.optInt("uncounted_skus", 0)} belum dihitung), ada **$varSkuCount barang berselisih** senilai ${FormatUtils.formatRupiah(sum.optLong("net_variance_value_rp", 0L))}."
            } else {
                "Belum ada selisih stok dari ${sum.optInt("counted_skus", 0)} barang yang sudah dihitung."
            },
            estimatesAndProjections = if (poLines.isNotEmpty()) {
                "Perkiraan modal belanja ulang untuk ${poLines.size} barang yang menipis sekitar ${FormatUtils.formatRupiah(estPoRp)}."
            } else "",
            tableHeaders = listOf("Nama Barang", "Satuan", "Selisih"),
            tableRows = rows,
            recommendation = if (poLines.isNotEmpty()) {
                "Periksa ulang barang yang selisih di menu Stok Opname, lalu ketuk **Buat Draf Belanja** bila ingin kulakan ulang."
            } else {
                "Lanjutkan menghitung barang yang tersisa lewat menu Stok Opname."
            },
            suggestedPoSupplier = topSupplier,
            suggestedPoLines = poLines,
            showOpnameAction = true,
            toolsUsed = listOf("get_sync_and_data_health", "query_stock_opname_progress", "compute_abc_turnover_and_rop")
        )
    }

    private fun buildSalesMarginLocalCard(
        executor: ReadOnlyOperationalQueryExecutor,
        filter: AnalystContextFilter,
        baseAlerts: List<String>
    ): AnalystStructuredCard {
        val sales = executor.querySalesAndMargin(JSONObject().put("limit", 10))
        val sum = sales.optJSONObject("summary") ?: JSONObject()
        val rev = sum.optLong("total_revenue_rp", 0L)
        val profit = sum.optLong("est_gross_profit_rp", 0L)
        val marginPct = sum.optDouble("est_margin_pct", 0.0)
        val rowsArr = sales.optJSONArray("rows") ?: JSONArray()

        val rows = (0 until rowsArr.length()).mapNotNull { i ->
            val r = rowsArr.optJSONObject(i) ?: return@mapNotNull null
            val pct = r.optDouble("margin_pct", 0.0)
            val tone = when {
                pct < 5.0 || r.optBoolean("cost_missing_warning", false) -> AnalystTone.DANGER
                pct < 15.0 -> AnalystTone.WARNING
                else -> AnalystTone.POSITIVE
            }
            AnalystTableRow(
                cells = listOf(
                    r.optString("name", "-"),
                    "${r.optInt("qty_sold", 0)} terjual • ${FormatUtils.formatRupiah(r.optLong("revenue_rp", 0L))}",
                    String.format(Locale.US, "%.1f%%", pct)
                ),
                badgeTone = tone
            )
        }

        return AnalystStructuredCard(
            title = "Penjualan & Keuntungan",
            modeLabel = "Offline",
            isOfflineFallback = true,
            dataQualityAlerts = baseAlerts,
            kpis = listOf(
                AnalystKpiMetric("Omzet", FormatUtils.formatRupiah(rev), AnalystTone.BRAND),
                AnalystKpiMetric("Untung Kotor", FormatUtils.formatRupiah(profit), if (profit >= 0L) AnalystTone.POSITIVE else AnalystTone.DANGER),
                AnalystKpiMetric("Untung %", String.format(Locale.US, "%.1f%%", marginPct), if (marginPct >= 15.0) AnalystTone.POSITIVE else AnalystTone.WARNING)
            ),
            auditMeta = AnalystAuditMeta(
                period = sales.optString("period", "${filter.periodDays} hari"),
                activeFilters = filter.summaryLabel,
                sampleSizeN = sales.optInt("sample_size_n", 0)
            ),
            verifiedFacts = "Tercatat **${sum.optInt("transaction_count", 0)}** nota penjualan dengan omzet **${FormatUtils.formatRupiah(rev)}**, diskon ${FormatUtils.formatRupiah(sum.optLong("total_discount_rp", 0L))}, dan piutang pelanggan ${FormatUtils.formatRupiah(sum.optLong("open_receivable_rp", 0L))}.",
            estimatesAndProjections = "Perkiraan total modal barang ${FormatUtils.formatRupiah(sum.optLong("total_est_cogs_rp", 0L))} sehingga untung kotor sekitar ${FormatUtils.formatRupiah(profit)}.",
            tableHeaders = listOf("Barang", "Terjual & Omzet", "Untung"),
            tableRows = rows,
            recommendation = if (rows.isNotEmpty()) "Cek kembali barang yang untungnya tipis atau modal belinya masih kosong agar tidak merugi." else "Belum ada nota penjualan tercatat untuk periode ini.",
            toolsUsed = listOf("get_sync_and_data_health", "query_sales_and_margin")
        )
    }

    private fun buildAbcRopLocalCard(
        executor: ReadOnlyOperationalQueryExecutor,
        snapshot: OperationalDataSnapshot,
        filter: AnalystContextFilter,
        baseAlerts: List<String>
    ): AnalystStructuredCard {
        val rop = executor.computeAbcTurnoverAndRop(
            JSONObject()
                .put("period_days", filter.periodDays)
                .put("lead_time_days", filter.leadTimeDays)
                .put("limit", 10)
        )
        val sum = rop.optJSONObject("abc_summary") ?: JSONObject()
        val itemsArr = rop.optJSONArray("items") ?: JSONArray()
        val poLines = parsePoLinesFromJson(rop.optJSONArray("suggested_po_lines"))

        val rows = (0 until itemsArr.length()).mapNotNull { i ->
            val r = itemsArr.optJSONObject(i) ?: return@mapNotNull null
            val abc = r.optString("abc_class", "C")
            val sug = r.optInt("suggested_order_qty", 0)
            val tone = when {
                sug > 0 && abc == "A" -> AnalystTone.DANGER
                sug > 0 -> AnalystTone.WARNING
                else -> AnalystTone.POSITIVE
            }
            AnalystTableRow(
                cells = listOf(
                    r.optString("name", "-"),
                    "Sisa ${r.optInt("stock", 0)} (Batas ${r.optInt("rop_qty", 0)})",
                    if (sug > 0) "Beli $sug ${r.optString("unit", "pcs")}" else "Aman"
                ),
                badgeTone = tone
            )
        }

        val estPo = sum.optLong("est_total_po_rp", 0L)
        val belowCount = sum.optInt("skus_below_rop", 0)
        return AnalystStructuredCard(
            title = "Stok Menipis & Saran Belanja",
            modeLabel = "Offline",
            isOfflineFallback = true,
            dataQualityAlerts = baseAlerts,
            kpis = listOf(
                AnalystKpiMetric("Barang Laris", "${sum.optInt("class_a_count", 0)} barang", AnalystTone.NEUTRAL),
                AnalystKpiMetric("Perlu Kulakan", "$belowCount barang", if (belowCount > 0) AnalystTone.DANGER else AnalystTone.POSITIVE),
                AnalystKpiMetric("Est. Belanja", FormatUtils.formatRupiah(estPo), AnalystTone.BRAND)
            ),
            auditMeta = AnalystAuditMeta(
                period = "${filter.periodDays} hari • Kirim ${filter.leadTimeDays} hr",
                activeFilters = filter.summaryLabel,
                sampleSizeN = rop.optInt("sample_size_n", 0)
            ),
            verifiedFacts = "Dari ${rop.optInt("sample_size_n", 0)} barang aktif, ada **${sum.optInt("class_a_count", 0)} barang paling laris** dan **$belowCount barang** yang stoknya sudah hampir habis.",
            estimatesAndProjections = if (poLines.isNotEmpty()) "Berdasarkan penjualan ${filter.periodDays} hari terakhir dan waktu kirim pemasok ${filter.leadTimeDays} hari, perkiraan dana kulakan sekitar ${FormatUtils.formatRupiah(estPo)}." else "",
            tableHeaders = listOf("Nama Barang", "Stok Sekarang", "Saran Beli"),
            tableRows = rows,
            recommendation = if (poLines.isNotEmpty()) {
                "Ketuk **Buat Draf Belanja** untuk mengecek daftar belanja ${poLines.size} barang sebelum diajukan ke pemasok."
            } else {
                "Semua stok barang saat ini masih cukup aman."
            },
            suggestedPoSupplier = snapshot.suppliers.firstOrNull()?.name.orEmpty(),
            suggestedPoLines = poLines,
            toolsUsed = listOf("get_sync_and_data_health", "compute_abc_turnover_and_rop")
        )
    }

    private fun buildPurchasingLocalCard(
        executor: ReadOnlyOperationalQueryExecutor,
        filter: AnalystContextFilter,
        baseAlerts: List<String>
    ): AnalystStructuredCard {
        val po = executor.queryPurchasingAndSuppliers(JSONObject().put("limit", 10))
        val sum = po.optJSONObject("summary") ?: JSONObject()
        val ordersArr = po.optJSONArray("orders") ?: JSONArray()
        val anomaliesArr = po.optJSONArray("price_anomalies") ?: JSONArray()
        val alerts = baseAlerts.toMutableList()
        if (anomaliesArr.length() > 0) {
            alerts.add(0, "Ada ${anomaliesArr.length()} barang yang harga belinya naik/turun cukup jauh (>=15%) dibanding harga modal biasa.")
        }

        val rows = (0 until ordersArr.length()).mapNotNull { i ->
            val o = ordersArr.optJSONObject(i) ?: return@mapNotNull null
            val st = o.optString("status", "-")
            val tone = when {
                st.equals("Diterima", true) -> AnalystTone.POSITIVE
                st.equals("Dikirim", true) -> AnalystTone.BRAND
                else -> AnalystTone.WARNING
            }
            AnalystTableRow(
                cells = listOf(o.optString("supplier", "-"), o.optString("po_number", "-"), "$st • ${FormatUtils.formatRupiah(o.optLong("total_rp", 0L))}"),
                badgeTone = tone
            )
        }

        return AnalystStructuredCard(
            title = "Pembelian & Tagihan Pemasok",
            modeLabel = "Offline",
            isOfflineFallback = true,
            dataQualityAlerts = alerts.distinct(),
            kpis = listOf(
                AnalystKpiMetric("Belum Diterima", "${sum.optInt("open_po_count", 0)}", AnalystTone.WARNING),
                AnalystKpiMetric("Total Belanja", FormatUtils.formatRupiah(sum.optLong("total_purchase_value_rp", 0L)), AnalystTone.BRAND),
                AnalystKpiMetric("Sisa Tagihan", FormatUtils.formatRupiah(sum.optLong("total_remaining_debt_rp", 0L)), if (sum.optLong("total_remaining_debt_rp", 0L) > 0L) AnalystTone.DANGER else AnalystTone.POSITIVE)
            ),
            auditMeta = AnalystAuditMeta(
                period = "${filter.periodDays} hari",
                activeFilters = filter.summaryLabel,
                sampleSizeN = po.optInt("sample_size_n", 0)
            ),
            verifiedFacts = "Ada **${sum.optInt("total_po_count", 0)}** catatan pembelian pada ${sum.optInt("supplier_count", 0)} pemasok.",
            tableHeaders = listOf("Pemasok", "No. Order", "Status & Nilai"),
            tableRows = rows,
            recommendation = "Pantau order yang belum tiba dan cek ulang harga jual jika ada kenaikan harga kulakan dari pemasok.",
            toolsUsed = listOf("get_sync_and_data_health", "query_purchasing_and_suppliers")
        )
    }

    private fun buildUnitsLocalCard(
        executor: ReadOnlyOperationalQueryExecutor,
        filter: AnalystContextFilter,
        baseAlerts: List<String>
    ): AnalystStructuredCard {
        val inv = executor.queryInventoryAndUnits(JSONObject().put("include_unit_conversions", true).put("limit", 12))
        val itemsArr = inv.optJSONArray("items") ?: JSONArray()
        val missingConv = inv.optInt("conversion_missing_count", 0)
        val alerts = baseAlerts.toMutableList()
        if (missingConv > 0) {
            alerts.add(0, "Ada $missingConv barang satuan besar (dus/box/pack) yang belum diisi isi per dus-nya.")
        }

        val rows = (0 until itemsArr.length()).mapNotNull { i ->
            val it = itemsArr.optJSONObject(i) ?: return@mapNotNull null
            val isMissing = it.optBoolean("conversion_missing", false)
            val nativeText = "${it.optInt("native_qty", 0)} ${it.optString("native_unit", "PCS")}"
            val baseText = if (isMissing || it.isNull("base_equivalent_qty")) {
                "Konversi belum diatur"
            } else {
                "${it.optDouble("base_equivalent_qty").roundToInt()} ${it.optString("base_unit", "PCS")} (${it.optString("conversion_label", "")})"
            }
            AnalystTableRow(
                cells = listOf(it.optString("name", "-"), nativeText, baseText),
                badgeTone = if (isMissing) AnalystTone.WARNING else AnalystTone.NEUTRAL
            )
        }

        return AnalystStructuredCard(
            title = "Cek Satuan Dus & Eceran",
            modeLabel = "Offline",
            isOfflineFallback = true,
            dataQualityAlerts = alerts.distinct(),
            kpis = listOf(
                AnalystKpiMetric("Barang Dicek", "${inv.optInt("total_matched", 0)}", AnalystTone.NEUTRAL),
                AnalystKpiMetric("Belum Diatur", "$missingConv barang", if (missingConv > 0) AnalystTone.WARNING else AnalystTone.POSITIVE),
                AnalystKpiMetric("Satuan", "Dus & Eceran", AnalystTone.BRAND)
            ),
            auditMeta = AnalystAuditMeta(
                period = "Saat ini",
                activeFilters = filter.summaryLabel,
                sampleSizeN = inv.optInt("sample_size_n", 0)
            ),
            verifiedFacts = "Tabel memisahkan stok dalam satuan dus/karton dengan jumlah satuan eceran (pcs) bila sudah diatur.",
            tableHeaders = listOf("Nama Barang", "Stok Asli", "Isi Eceran"),
            tableRows = rows,
            recommendation = "Lengkapi isi satuan eceran di menu Master Barang untuk produk yang masih bertanda 'Konversi belum diatur'.",
            toolsUsed = listOf("get_sync_and_data_health", "query_inventory_and_units")
        )
    }

    private fun buildDataHealthLocalCard(
        health: JSONObject,
        snapshot: OperationalDataSnapshot,
        filter: AnalystContextFilter,
        baseAlerts: List<String>
    ): AnalystStructuredCard {
        val qs = health.optJSONObject("quality_summary") ?: JSONObject()
        val anomArr = health.optJSONArray("anomalies") ?: JSONArray()
        val negCount = qs.optInt("negative_stock_count", 0)
        val belowCost = qs.optInt("sell_below_cost_count", 0)
        val zeroCost = qs.optInt("zero_cost_count", 0)
        val missingConv = qs.optInt("missing_conversion_count", 0)
        val totalIssues = negCount + belowCost + zeroCost + missingConv

        val rows = (0 until minOf(anomArr.length(), 10)).mapNotNull { i ->
            val a = anomArr.optJSONObject(i) ?: return@mapNotNull null
            val itemName = a.optString("item_name", "").trim()
            if (itemName.isBlank()) return@mapNotNull null
            val sev = a.optString("severity", "warning")
            AnalystTableRow(
                cells = listOf(
                    itemName,
                    a.optString("detail", "-"),
                    if (sev == "danger") "Penting" else "Perlu Cek"
                ),
                badgeTone = if (sev == "danger") AnalystTone.DANGER else AnalystTone.WARNING
            )
        }

        return AnalystStructuredCard(
            title = "Kondisi Data Barang & Toko",
            modeLabel = "Offline",
            isOfflineFallback = true,
            dataQualityAlerts = baseAlerts,
            kpis = listOf(
                AnalystKpiMetric("Jumlah Barang", "${snapshot.items.size}", AnalystTone.NEUTRAL),
                AnalystKpiMetric("Stok Minus", "$negCount", if (negCount > 0) AnalystTone.DANGER else AnalystTone.POSITIVE),
                AnalystKpiMetric("Rugi Harga", "$belowCost", if (belowCost > 0) AnalystTone.DANGER else AnalystTone.POSITIVE)
            ),
            auditMeta = AnalystAuditMeta(
                period = "Saat ini",
                activeFilters = filter.summaryLabel,
                sampleSizeN = snapshot.items.size
            ),
            verifiedFacts = "Toko memiliki **${snapshot.items.size}** barang, **${snapshot.suppliers.size}** pemasok, **${snapshot.purchaseOrders.size}** order pembelian, dan **${snapshot.sales.size}** transaksi penjualan. Harga modal kosong: $zeroCost barang; konversi satuan belum diisi: $missingConv barang.",
            tableHeaders = if (rows.isNotEmpty()) listOf("Barang", "Catatan", "Status") else emptyList(),
            tableRows = rows,
            recommendation = if (totalIssues > 0) {
                "Berikan perhatian lebih dulu pada barang yang stoknya minus atau harga jualnya lebih kecil dari modal di Master Barang."
            } else {
                "Semua catatan barang dan harga toko terlihat rapi dan sehat."
            },
            showOpnameAction = negCount > 0,
            toolsUsed = listOf("get_sync_and_data_health")
        )
    }

    private fun buildQualityAlerts(qs: JSONObject, syncMeta: SyncFreshnessMeta): List<String> {
        val alerts = mutableListOf<String>()
        if (!syncMeta.isOnline) {
            alerts += "Mode offline aktif — data memakai catatan terakhir di HP (${syncMeta.lastSyncLabel})."
        } else if (syncMeta.isStale) {
            alerts += "Data di HP terakhir diperbarui ${syncMeta.lastSyncLabel}."
        }
        val neg = qs.optInt("negative_stock_count", 0)
        if (neg > 0) alerts += "Ada $neg barang yang stoknya minus."
        val below = qs.optInt("sell_below_cost_count", 0)
        if (below > 0) alerts += "Ada $below barang dengan harga jual di bawah modal."
        val missingConv = qs.optInt("missing_conversion_count", 0)
        if (missingConv > 0) alerts += "Ada $missingConv barang kemasan dus/pack yang belum diisi isi ecerannya."
        return alerts
    }

    private fun parsePoLinesFromJson(arr: JSONArray?): List<AnalystSuggestedPoLine> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("item_id", "").trim()
            val name = o.optString("item_name", "").trim()
            val qty = o.optInt("qty", 0)
            if (id.isBlank() || name.isBlank() || qty <= 0) null
            else AnalystSuggestedPoLine(
                itemId = id,
                itemName = name,
                qty = qty,
                unit = o.optString("unit", "PCS"),
                estimatedUnitCost = o.optLong("estimated_unit_cost", 0L)
            )
        }
    }

    private fun progressLabelForTool(toolName: String): String = when (toolName) {
        "get_current_datetime" -> "Mengecek tanggal & jam saat ini..."
        "search_store_data" -> "Mencari barang, pelanggan & pemasok..."
        "query_receivables_payables_and_giro" -> "Mengecek piutang, hutang & giro..."
        "query_expiring_items" -> "Memeriksa barang mendekati kedaluwarsa..."
        "fetch_live_store_summary" -> "Mengambil ringkasan toko terbaru..."
        "fetch_live_store_reminders" -> "Mengecek pengingat jatuh tempo & stok..."
        "fetch_live_warehouse_stock_and_card" -> "Mengecek stok gudang & kartu stok..."
        "fetch_live_finance_and_promo" -> "Mengecek promo & tagihan pemasok..."
        "get_sync_and_data_health" -> "Memeriksa kelengkapan catatan barang..."
        "query_inventory_and_units" -> "Mengecek stok barang & satuan..."
        "query_stock_opname_progress" -> "Membaca hasil hitung stok opname..."
        "query_sales_and_margin" -> "Menghitung penjualan & keuntungan..."
        "query_purchasing_and_suppliers" -> "Memeriksa order beli & harga pemasok..."
        "compute_abc_turnover_and_rop" -> "Menghitung barang laris & saran belanja..."
        "web_search" -> "Mencari informasi terbaru di web..."
        else -> "Membaca data toko..."
    }
}
