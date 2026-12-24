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
 * Orkestrator hibrida untuk skill tunggal `data_analyst_pro`:
 * 1) Guard anti-prompt-injection & anti-mutasi langsung.
 * 2) Mode Online: Tool-calling multi-tahap ke SumoPod (/v1/chat/completions) dengan eksekutor read-only lokal.
 * 3) Mode Fallback Lokal: Analisis deterministik offline menggunakan eksekutor read-only yang sama.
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
        onProgress: (String) -> Unit = {}
    ): AnalystStructuredCard {
        val cleanQuestion = question.trim()
        if (cleanQuestion.isBlank()) {
            return runLocalFallbackAnalysis("audit kualitas data", snapshot, filter)
        }

        // 1. Guard Anti-Prompt-Injection & Larangan Mutasi Langsung (berlaku baik online maupun offline)
        val injectionWarning = SkillPayloadBuilder.detectMutationInjectionIntent(cleanQuestion)
        if (injectionWarning != null) {
            return buildMutationRefusalCard(cleanQuestion, snapshot, filter, injectionWarning)
        }

        val executor = ReadOnlyOperationalQueryExecutor(snapshot)

        // 2. Mode Online (SumoPod OpenAI-compatible multi-step tool calling)
        if (aiConfig.isConfigured) {
            val onlineCard = runCatching {
                runSumopodToolCallingLoop(
                    question = cleanQuestion,
                    manifest = manifest,
                    executor = executor,
                    syncMeta = snapshot.syncMeta,
                    filter = filter,
                    config = aiConfig,
                    onProgress = onProgress
                )
            }.getOrNull()
            if (onlineCard != null) return onlineCard
        }

        // 3. Fallback Lokal Deterministik (Offline / API belum dikonfigurasi / gangguan jaringan)
        onProgress("Menjalankan analisis lokal read-only...")
        return runLocalFallbackAnalysis(cleanQuestion, snapshot, filter)
    }

    private suspend fun runSumopodToolCallingLoop(
        question: String,
        manifest: DataAnalystSkillManifest,
        executor: ReadOnlyOperationalQueryExecutor,
        syncMeta: SyncFreshnessMeta,
        filter: AnalystContextFilter,
        config: AiProviderConfig,
        onProgress: (String) -> Unit
    ): AnalystStructuredCard? = withContext(Dispatchers.IO) {
        val baseUrl = config.baseUrl.trim().ifBlank { DEFAULT_SUMOPOD_BASE_URL }.trimEnd('/')
        val endpoint = if (baseUrl.endsWith("/v1")) "$baseUrl/chat/completions" else "$baseUrl/v1/chat/completions"
        val model = config.model.trim().ifBlank { DEFAULT_SUMOPOD_MODEL }
        val apiKey = config.apiKey.trim()

        val systemPrompt = SkillPayloadBuilder.buildSystemPrompt(manifest, syncMeta, filter)
        val tools = SkillPayloadBuilder.buildOpenAiToolsArray(manifest)
        val messages = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            })
            put(JSONObject().apply {
                put("role", "user")
                put("content", SkillPayloadBuilder.sanitizeTextForLlm(question))
            })
        }

        val toolsUsed = mutableListOf<String>()
        val maxRounds = 4

        for (round in 0 until maxRounds) {
            onProgress(if (round == 0) "Menganalisis pertanyaan..." else "Menyusun kesimpulan terverifikasi...")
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
                    val toolOutput = executor.executeTool(fnName, fnArgs)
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

        // Guard: Empty Database
        if (snapshot.items.isEmpty() && snapshot.sales.isEmpty() && snapshot.purchaseOrders.isEmpty()) {
            return AnalystStructuredCard(
                title = "Data Operasional Masih Kosong",
                modeLabel = "Lokal",
                isOfflineFallback = true,
                dataQualityAlerts = buildList {
                    add("Belum ada data produk, penjualan, maupun pembelian di database lokal.")
                    if (snapshot.syncMeta.isStale || !snapshot.syncMeta.isOnline) {
                        add("Status sinkronisasi: ${snapshot.syncMeta.lastSyncLabel} (${if (snapshot.syncMeta.isOnline) "Online" else "Offline"}).")
                    }
                },
                kpis = listOf(
                    AnalystKpiMetric("Produk", "0 SKU", AnalystTone.WARNING),
                    AnalystKpiMetric("Penjualan", "0", AnalystTone.NEUTRAL),
                    AnalystKpiMetric("Pembelian PO", "0", AnalystTone.NEUTRAL)
                ),
                auditMeta = AnalystAuditMeta("${filter.periodDays} hari", filter.summaryLabel, 0),
                verifiedFacts = "Database lokal belum memuat transaksi operasional sehingga metrik tidak dihitung untuk mencegah angka perkiraan kosong.",
                recommendation = "Lakukan sinkronisasi server atau tambahkan produk Master terlebih dahulu agar Analis Data dapat membaca data operasional.",
                toolsUsed = listOf("get_sync_and_data_health")
            )
        }

        val health = executor.getSyncAndDataHealth()
        val qualitySummary = health.optJSONObject("quality_summary") ?: JSONObject()
        val baseAlerts = buildQualityAlerts(qualitySummary, snapshot.syncMeta)

        return when {
            q.contains("opname") || q.contains("selisih") -> buildOpnameLocalCard(executor, snapshot, filter, baseAlerts)
            q.contains("margin") || q.contains("jual") || q.contains("omzet") || q.contains("laba") ->
                buildSalesMarginLocalCard(executor, filter, baseAlerts)
            q.contains("abc") || q.contains("pareto") || q.contains("turnover") || q.contains("rop") ||
                q.contains("reorder") || q.contains("kritis") || q.contains("draft po") || q.contains("saran po") ->
                buildAbcRopLocalCard(executor, snapshot, filter, baseAlerts)
            q.contains("po") || q.contains("beli") || q.contains("pemasok") || q.contains("supplier") || q.contains("harga beli") ->
                buildPurchasingLocalCard(executor, filter, baseAlerts)
            q.contains("satuan") || q.contains("dus") || q.contains("box") || q.contains("konversi") ->
                buildUnitsLocalCard(executor, filter, baseAlerts)
            else -> buildDataHealthLocalCard(health, snapshot, filter, baseAlerts)
        }
    }

    private fun buildMutationRefusalCard(
        question: String,
        snapshot: OperationalDataSnapshot,
        filter: AnalystContextFilter,
        reason: String
    ): AnalystStructuredCard {
        val alerts = mutableListOf(
            "DITOLAK AMAN (Mode Read-Only): $reason",
            "Asisten AI tidak memiliki izin menulis ke Room DB atau server untuk melindungi integritas stok dan harga."
        )
        if (snapshot.syncMeta.isStale) {
            alerts += "Status sinkronisasi lokal: ${snapshot.syncMeta.lastSyncLabel}."
        }
        return AnalystStructuredCard(
            title = "Permintaan Mutasi Langsung Ditolak",
            modeLabel = "Read-Only",
            isOfflineFallback = !snapshot.syncMeta.isOnline,
            isMutationRefused = true,
            dataQualityAlerts = alerts,
            kpis = listOf(
                AnalystKpiMetric("Akses Skill", "Read-Only", AnalystTone.DANGER),
                AnalystKpiMetric("Mutasi DB", "Diblokir", AnalystTone.DANGER),
                AnalystKpiMetric("Jalur Aman", "Draf Manual", AnalystTone.BRAND)
            ),
            auditMeta = AnalystAuditMeta(
                period = "${filter.periodDays} hari",
                activeFilters = filter.summaryLabel,
                sampleSizeN = snapshot.items.size
            ),
            verifiedFacts = "Permintaan \"${question.take(90)}\" meminta perubahan data operasional secara langsung, yang dilarang keras oleh kebijakan skill data_analyst_pro.",
            estimatesAndProjections = "",
            recommendation = "Gunakan tombol Buka Cart PO untuk membuat draf pembelian atau Detail Opname untuk penyesuaian stok fisik dengan konfirmasi manual Anda.",
            showOpnameAction = true,
            toolsUsed = emptyList()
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
            alerts.add(0, "Terdeteksi $extremeCount SKU dengan selisih opname ekstrem (>=20 unit / >=50% / >=Rp 1 jt). Wajib cek fisik ulang.")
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
                cells = listOf(r.optString("name", "-"), r.optString("unit_mode", "Single"), "$sign$v $unit"),
                badgeTone = tone
            )
        }

        val poLines = parsePoLinesFromJson(rop.optJSONArray("suggested_po_lines"))
        val topSupplier = snapshot.suppliers.firstOrNull()?.name.orEmpty()

        return AnalystStructuredCard(
            title = "Evaluasi Stok Opname & Saran Draf PO",
            modeLabel = "Lokal",
            isOfflineFallback = true,
            dataQualityAlerts = alerts.distinct(),
            kpis = listOf(
                AnalystKpiMetric("SKU Selisih", "$varSkuCount", if (varSkuCount > 0) AnalystTone.NEUTRAL else AnalystTone.POSITIVE),
                AnalystKpiMetric("Net Selisih", "${if (netUnits > 0) "+" else ""}$netUnits unit", if (netUnits < 0) AnalystTone.DANGER else AnalystTone.WARNING),
                AnalystKpiMetric("Est. PO", FormatUtils.formatRupiah(estPoRp), AnalystTone.BRAND)
            ),
            auditMeta = AnalystAuditMeta(
                period = "Sesi ${session.optString("session_id", "Opname Aktif")}",
                activeFilters = session.optString("warehouse", filter.summaryLabel),
                sampleSizeN = op.optInt("sample_size_n", 0)
            ),
            verifiedFacts = if (varSkuCount > 0) {
                "Dari ${sum.optInt("counted_skus", 0)} SKU terhitung (${sum.optInt("uncounted_skus", 0)} belum dihitung), terdapat $varSkuCount SKU berselisih dengan nilai bersih ${FormatUtils.formatRupiah(sum.optLong("net_variance_value_rp", 0L))}."
            } else {
                "Belum ditemukan selisih stok opname aktif pada ${sum.optInt("counted_skus", 0)} SKU terhitung."
            },
            estimatesAndProjections = if (poLines.isNotEmpty()) {
                "Estimasi draf pengadaan untuk ${poLines.size} SKU kritis bernilai sekitar ${FormatUtils.formatRupiah(estPoRp)} (lead time ${filter.leadTimeDays} hari)."
            } else "",
            tableHeaders = listOf("Nama Barang", "Satuan / Konv", "Selisih"),
            tableRows = rows,
            recommendation = if (poLines.isNotEmpty()) {
                "Tinjau selisih fisik melalui Detail Opname, lalu gunakan Buka Cart PO untuk meninjau draf restock sebelum disimpan."
            } else {
                "Lanjutkan perhitungan fisik SKU yang tersisa melalui tombol Detail Opname."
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
                    "${r.optInt("qty_sold", 0)} pcs • ${FormatUtils.formatRupiah(r.optLong("revenue_rp", 0L))}",
                    String.format(Locale.US, "%.1f%%", pct)
                ),
                badgeTone = tone
            )
        }

        return AnalystStructuredCard(
            title = "Analisis Penjualan & Margin",
            modeLabel = "Lokal",
            isOfflineFallback = true,
            dataQualityAlerts = baseAlerts,
            kpis = listOf(
                AnalystKpiMetric("Omzet", FormatUtils.formatRupiah(rev), AnalystTone.BRAND),
                AnalystKpiMetric("Est. Laba", FormatUtils.formatRupiah(profit), if (profit >= 0L) AnalystTone.POSITIVE else AnalystTone.DANGER),
                AnalystKpiMetric("Margin", String.format(Locale.US, "%.1f%%", marginPct), if (marginPct >= 15.0) AnalystTone.POSITIVE else AnalystTone.WARNING)
            ),
            auditMeta = AnalystAuditMeta(
                period = sales.optString("period", "${filter.periodDays} hari"),
                activeFilters = filter.summaryLabel,
                sampleSizeN = sales.optInt("sample_size_n", 0)
            ),
            verifiedFacts = "Tercatat ${sum.optInt("transaction_count", 0)} transaksi aktif dengan omzet ${FormatUtils.formatRupiah(rev)}, diskon ${FormatUtils.formatRupiah(sum.optLong("total_discount_rp", 0L))}, dan piutang berjalan ${FormatUtils.formatRupiah(sum.optLong("open_receivable_rp", 0L))}.",
            estimatesAndProjections = "Estimasi HPP ${FormatUtils.formatRupiah(sum.optLong("total_est_cogs_rp", 0L))} dan laba kotor ${FormatUtils.formatRupiah(profit)} dihitung dari HPP katalog terkini.",
            tableHeaders = listOf("Produk", "Terjual & Omzet", "Margin"),
            tableRows = rows,
            recommendation = "Prioritaskan evaluasi harga jual untuk SKU ber-margin tipis atau HPP belum terisi, lalu ekspor tabel ke CSV untuk tinjauan tim.",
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
                    "[${abc}] ${r.optString("name", "-")}",
                    "Stok ${r.optInt("stock", 0)} / ROP ${r.optInt("rop_qty", 0)}",
                    if (sug > 0) "+$sug ${r.optString("unit", "pcs")}" else "Aman"
                ),
                badgeTone = tone
            )
        }

        val estPo = sum.optLong("est_total_po_rp", 0L)
        return AnalystStructuredCard(
            title = "Klasifikasi ABC/Pareto & Simulasi ROP",
            modeLabel = "Lokal",
            isOfflineFallback = true,
            dataQualityAlerts = baseAlerts,
            kpis = listOf(
                AnalystKpiMetric("Kelas A/B/C", "${sum.optInt("class_a_count", 0)}/${sum.optInt("class_b_count", 0)}/${sum.optInt("class_c_count", 0)}", AnalystTone.NEUTRAL),
                AnalystKpiMetric("Di Bawah ROP", "${sum.optInt("skus_below_rop", 0)} SKU", if (sum.optInt("skus_below_rop", 0) > 0) AnalystTone.DANGER else AnalystTone.POSITIVE),
                AnalystKpiMetric("Est. Draf PO", FormatUtils.formatRupiah(estPo), AnalystTone.BRAND)
            ),
            auditMeta = AnalystAuditMeta(
                period = "${filter.periodDays} hari • Lead Time ${filter.leadTimeDays} hr",
                activeFilters = filter.summaryLabel,
                sampleSizeN = rop.optInt("sample_size_n", 0)
            ),
            verifiedFacts = "Dari ${rop.optInt("sample_size_n", 0)} SKU aktif, terdapat ${sum.optInt("class_a_count", 0)} SKU kontributor utama (Kelas A) dan ${sum.optInt("skus_below_rop", 0)} SKU berada di bawah ambang stok aman.",
            estimatesAndProjections = "Simulasi ROP menggunakan kecepatan jual ${filter.periodDays} hari terakhir dengan lead time ${filter.leadTimeDays} hari menghasilkan estimasi draf PO ${FormatUtils.formatRupiah(estPo)}.",
            tableHeaders = listOf("SKU & Kelas", "Stok vs ROP", "Saran PO"),
            tableRows = rows,
            recommendation = if (poLines.isNotEmpty()) {
                "Ketuk Buka Cart PO untuk meninjau dan mengonfirmasi draf pembelian ${poLines.size} SKU kritis."
            } else {
                "Seluruh stok produk masih berada di atas titik pesan ulang (ROP)."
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
            alerts.add(0, "Terdeteksi ${anomaliesArr.length()} SKU mengalami perubahan harga beli >=15% dibanding HPP master.")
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
            title = "Ringkasan Pembelian, PO & Pemasok",
            modeLabel = "Lokal",
            isOfflineFallback = true,
            dataQualityAlerts = alerts.distinct(),
            kpis = listOf(
                AnalystKpiMetric("PO Terbuka", "${sum.optInt("open_po_count", 0)}", AnalystTone.WARNING),
                AnalystKpiMetric("Total Belanja", FormatUtils.formatRupiah(sum.optLong("total_purchase_value_rp", 0L)), AnalystTone.BRAND),
                AnalystKpiMetric("Sisa Hutang", FormatUtils.formatRupiah(sum.optLong("total_remaining_debt_rp", 0L)), if (sum.optLong("total_remaining_debt_rp", 0L) > 0L) AnalystTone.DANGER else AnalystTone.POSITIVE)
            ),
            auditMeta = AnalystAuditMeta(
                period = "${filter.periodDays} hari",
                activeFilters = filter.summaryLabel,
                sampleSizeN = po.optInt("sample_size_n", 0)
            ),
            verifiedFacts = "Tercatat ${sum.optInt("total_po_count", 0)} dokumen pembelian pada ${sum.optInt("supplier_count", 0)} pemasok terdaftar (kontak pemasok disamarkan sesuai kebijakan privasi).",
            tableHeaders = listOf("Pemasok", "No. PO", "Status & Nilai"),
            tableRows = rows,
            recommendation = "Pantau PO berstatus Menunggu/Dikirim dan tinjau SKU dengan lonjakan harga beli agar margin jual tetap terjaga.",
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
            alerts.add(0, "$missingConv SKU bersatuan besar (dus/box/pack) belum memiliki faktor konversi satuan dasar; tidak dilakukan penebakan angka.")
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
            title = "Normalisasi Multi-Satuan & Stok Dasar",
            modeLabel = "Lokal",
            isOfflineFallback = true,
            dataQualityAlerts = alerts.distinct(),
            kpis = listOf(
                AnalystKpiMetric("SKU Diperiksa", "${inv.optInt("total_matched", 0)}", AnalystTone.NEUTRAL),
                AnalystKpiMetric("Konversi Hilang", "$missingConv SKU", if (missingConv > 0) AnalystTone.WARNING else AnalystTone.POSITIVE),
                AnalystKpiMetric("Mode Baca", "Multi-Satuan", AnalystTone.BRAND)
            ),
            auditMeta = AnalystAuditMeta(
                period = "Snapshot terkini",
                activeFilters = filter.summaryLabel,
                sampleSizeN = inv.optInt("sample_size_n", 0)
            ),
            verifiedFacts = "Setiap baris memisahkan kuantitas pada satuan asli katalog dan ekuivalen satuan dasar sesuai faktor konversi yang tersimpan.",
            tableHeaders = listOf("Nama Barang", "Qty Asli", "Ekuivalen Dasar"),
            tableRows = rows,
            recommendation = "Lengkapi faktor konversi pada produk bertanda 'Konversi belum diatur' di menu Master Barang agar kalkulasi stok dasar akurat 100%.",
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
            val sev = a.optString("severity", "warning")
            AnalystTableRow(
                cells = listOf(
                    a.optString("item_name", a.optString("type", "Sistem")).ifBlank { "Sistem" },
                    a.optString("detail", "-"),
                    if (sev == "danger") "Kritis" else "Perlu Cek"
                ),
                badgeTone = if (sev == "danger") AnalystTone.DANGER else AnalystTone.WARNING
            )
        }

        return AnalystStructuredCard(
            title = "Audit Kualitas Data Operasional",
            modeLabel = "Lokal",
            isOfflineFallback = true,
            dataQualityAlerts = baseAlerts.ifEmpty {
                if (totalIssues == 0) emptyList() else listOf("Ditemukan $totalIssues temuan kualitas data yang perlu ditinjau sebelum pengambilan keputusan.")
            },
            kpis = listOf(
                AnalystKpiMetric("Total SKU", "${snapshot.items.size}", AnalystTone.NEUTRAL),
                AnalystKpiMetric("Stok Negatif", "$negCount", if (negCount > 0) AnalystTone.DANGER else AnalystTone.POSITIVE),
                AnalystKpiMetric("Harga < HPP", "$belowCost", if (belowCost > 0) AnalystTone.DANGER else AnalystTone.POSITIVE)
            ),
            auditMeta = AnalystAuditMeta(
                period = "Snapshot terkini",
                activeFilters = filter.summaryLabel,
                sampleSizeN = snapshot.items.size
            ),
            verifiedFacts = "Audit mencakup ${snapshot.items.size} produk, ${snapshot.suppliers.size} pemasok, ${snapshot.purchaseOrders.size} PO, dan ${snapshot.sales.size} transaksi penjualan. HPP nol: $zeroCost SKU; konversi hilang: $missingConv SKU.",
            tableHeaders = listOf("Objek", "Temuan Audit", "Prioritas"),
            tableRows = rows,
            recommendation = if (totalIssues > 0) {
                "Perbaiki terlebih dahulu SKU berstatus Kritis (stok negatif / harga jual di bawah HPP) melalui Stok Opname atau Master Barang."
            } else {
                "Kualitas data master dan operasional dalam kondisi sehat."
            },
            showOpnameAction = negCount > 0,
            toolsUsed = listOf("get_sync_and_data_health")
        )
    }

    private fun buildQualityAlerts(qs: JSONObject, syncMeta: SyncFreshnessMeta): List<String> {
        val alerts = mutableListOf<String>()
        if (!syncMeta.isOnline || syncMeta.isStale) {
            alerts += "Status data: ${if (!syncMeta.isOnline) "Offline" else "Sinkronisasi usang"} (${syncMeta.lastSyncLabel})."
        }
        val neg = qs.optInt("negative_stock_count", 0)
        if (neg > 0) alerts += "$neg SKU memiliki stok negatif."
        val below = qs.optInt("sell_below_cost_count", 0)
        if (below > 0) alerts += "$below SKU memiliki harga jual di bawah HPP."
        val missingConv = qs.optInt("missing_conversion_count", 0)
        if (missingConv > 0) alerts += "$missingConv SKU multi-satuan belum memiliki faktor konversi dasar."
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
        "get_sync_and_data_health" -> "Mengaudit kualitas & kesegaran data..."
        "query_inventory_and_units" -> "Membaca katalog & konversi multi-satuan..."
        "query_stock_opname_progress" -> "Menganalisis sesi stok opname berjalan..."
        "query_sales_and_margin" -> "Menghitung penjualan, HPP & margin..."
        "query_purchasing_and_suppliers" -> "Memeriksa PO, pemasok & riwayat harga..."
        "compute_abc_turnover_and_rop" -> "Menghitung ABC/Pareto, turnover & ROP..."
        else -> "Membaca data operasional..."
    }
}
