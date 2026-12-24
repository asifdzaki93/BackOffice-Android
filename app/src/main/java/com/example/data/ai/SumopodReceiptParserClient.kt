package com.example.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Client OpenAI-compatible (SumoPod: https://ai.sumopod.com) untuk ekstraksi struk pembelian.
 * Sengaja tidak memakai HttpLoggingInterceptor agar Bearer API key tidak pernah bocor ke log.
 */
class SumopodReceiptParserClient(
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val maxRetries: Int = 1,
    private val retryDelayMs: Long = 500L
) {

    suspend fun parseReceiptImage(
        config: AiProviderConfig,
        imageBase64Jpeg: String,
        referenceContext: AiReferenceContext = AiReferenceContext.EMPTY
    ): ReceiptParseOutcome = withContext(Dispatchers.IO) {
        val cleanKey = config.apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext ReceiptParseOutcome.MissingApiKey(
                "API Key SumoPod belum diatur. Isi di Pengaturan AI atau lengkapi struk secara manual."
            )
        }
        val baseUrl = normalizeBaseUrl(config.baseUrl)
            ?: return@withContext ReceiptParseOutcome.NetworkOrTimeoutError(
                message = "URL penyedia AI tidak valid. Gunakan protokol https:// (mis. https://ai.sumopod.com).",
                isTimeout = false
            )
        val model = config.model.trim().ifBlank { DEFAULT_SUMOPOD_MODEL }
        if (imageBase64Jpeg.isBlank()) {
            return@withContext ReceiptParseOutcome.InvalidJson(
                message = "Foto struk kosong atau gagal dikompresi. Silakan ulangi foto atau isi manual."
            )
        }

        val payload = buildChatCompletionsPayload(
            model = model,
            imageBase64Jpeg = imageBase64Jpeg,
            referenceContext = referenceContext
        )
        val endpoint = "$baseUrl/v1/chat/completions"

        var attempt = 0
        var lastTimeout = false
        var lastErrorMsg = "Gagal menghubungi layanan AI."

        while (attempt <= maxRetries) {
            val request = Request.Builder()
                .url(endpoint)
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer $cleanKey")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            try {
                httpClient.newCall(request).execute().use { response ->
                    val bodyStr = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        val content = extractAssistantContent(bodyStr)
                            ?: return@withContext ReceiptParseOutcome.InvalidJson(
                                message = "Respons AI tidak berisi teks ekstraksi struk. Lanjutkan input manual.",
                                rawSnippet = bodyStr.take(180)
                            )
                        return@withContext parseReceiptJson(content)
                    }

                    val code = response.code
                    val errDetail = extractProviderErrorMessage(bodyStr)
                    if (code == 401 || code == 403) {
                        return@withContext ReceiptParseOutcome.MissingApiKey(
                            "Otentikasi AI ditolak (HTTP $code). Periksa API Key SumoPod Anda."
                        )
                    }
                    lastErrorMsg = if (errDetail.isNotBlank()) {
                        "Layanan AI gagal (HTTP $code): $errDetail"
                    } else {
                        "Layanan AI mengembalikan HTTP $code."
                    }
                    lastTimeout = code == 408 || code == 504
                    val retryable = code == 408 || code == 429 || code in 500..599
                    if (!retryable || attempt >= maxRetries) {
                        return@withContext ReceiptParseOutcome.NetworkOrTimeoutError(
                            message = lastErrorMsg,
                            isTimeout = lastTimeout
                        )
                    }
                }
            } catch (e: SocketTimeoutException) {
                lastTimeout = true
                lastErrorMsg = "Waktu tunggu koneksi ke AI habis (timeout). Anda dapat mencoba lagi atau isi manual."
                if (attempt >= maxRetries) {
                    return@withContext ReceiptParseOutcome.NetworkOrTimeoutError(
                        message = lastErrorMsg,
                        isTimeout = true
                    )
                }
            } catch (e: IOException) {
                lastTimeout = false
                lastErrorMsg = "Koneksi ke layanan AI terputus (${e.javaClass.simpleName}). Lanjutkan input manual."
                if (attempt >= maxRetries) {
                    return@withContext ReceiptParseOutcome.NetworkOrTimeoutError(
                        message = lastErrorMsg,
                        isTimeout = false
                    )
                }
            }

            attempt += 1
            if (retryDelayMs > 0L) {
                delay(retryDelayMs * attempt)
            }
        }

        ReceiptParseOutcome.NetworkOrTimeoutError(
            message = lastErrorMsg,
            isTimeout = lastTimeout
        )
    }

    suspend fun checkBalance(config: AiProviderConfig): Result<SumopodBalanceInfo> = withContext(Dispatchers.IO) {
        val cleanKey = config.apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("API Key SumoPod belum diisi."))
        }
        val baseUrl = normalizeBaseUrl(config.baseUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("Base URL SumoPod harus memakai https://"))

        val request = Request.Builder()
            .url("$baseUrl/v2/user/info")
            .header("Authorization", "Bearer $cleanKey")
            .get()
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val msg = extractProviderErrorMessage(body).ifBlank { "HTTP ${response.code}" }
                    error("Gagal cek saldo ($msg)")
                }
                val obj = JSONObject(body)
                val spend = obj.optDouble("spend", 0.0).takeIf { !it.isNaN() } ?: 0.0
                val maxBudget = obj.optDouble("max_budget", 0.0).takeIf { !it.isNaN() } ?: 0.0
                val remaining = (maxBudget - spend).coerceAtLeast(0.0)
                val email = obj.optString("user_email", "").trim()
                SumopodBalanceInfo(
                    spend = spend,
                    maxBudget = maxBudget,
                    remaining = remaining,
                    email = email
                )
            }
        }
    }

    /**
     * Tahap 2 Skil AI: Pencocokan semantik item ambigu hasil OCR terhadap kandidat Master nyata
     * yang diambil dari server/Room. Hanya boleh memilih kode yang benar-benar ada di daftar kandidat
     * (zero-hallucination guard).
     */
    suspend fun reconcileAmbiguousItemsWithAi(
        config: AiProviderConfig,
        queries: List<AiAmbiguousLineQuery>
    ): Map<Int, AiCatalogMatchDecision> = withContext(Dispatchers.IO) {
        val cleanKey = config.apiKey.trim()
        val baseUrl = normalizeBaseUrl(config.baseUrl)
        if (cleanKey.isEmpty() || baseUrl == null || queries.isEmpty()) {
            return@withContext emptyMap()
        }
        val model = config.model.trim().ifBlank { DEFAULT_SUMOPOD_MODEL }
        val payload = buildReconcileCandidatesPayload(model = model, queries = queries)
        val request = Request.Builder()
            .url("$baseUrl/v1/chat/completions")
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer $cleanKey")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyMap()
                val bodyStr = response.body?.string().orEmpty()
                val content = extractAssistantContent(bodyStr) ?: return@use emptyMap()
                parseReconcileDecisionsJson(content, queries)
            }
        }.getOrDefault(emptyMap())
    }

    internal fun buildChatCompletionsPayload(
        model: String,
        imageBase64Jpeg: String,
        referenceContext: AiReferenceContext = AiReferenceContext.EMPTY
    ): JSONObject {
        val refBlock = formatReferenceContextForPrompt(referenceContext)
        val systemPrompt = buildString {
            appendLine("Anda adalah mesin OCR & Master-Data Specialist toko ritel Indonesia (POS/BackOffice).")
            appendLine("Tugas Anda: ekstrak header struk dan seluruh baris barang menjadi JSON valid SAJA tanpa narasi.")
            if (refBlock.isNotBlank()) {
                appendLine()
                appendLine("REFERENSI MASTER DATABASE RESMI (GUNAKAN KODE VALID DI BAWAH INI):")
                appendLine(refBlock)
                appendLine("ATURAN REFERENSI WAJIB:")
                appendLine("1. matched_supplier_code: pilih HANYA kode dari daftar PEMASOK di atas jika cocok; jika tidak ada yang cocok isi \"\".")
                appendLine("2. division_code: pilih HANYA kode dari daftar DIVISI yang paling sesuai dengan jenis produk.")
                appendLine("3. group_code: pilih HANYA kode dari daftar KELOMPOK yang sesuai dan berada di bawah division_code tersebut.")
                appendLine("4. unit_code: pilih HANYA kode dari daftar SATUAN (mis. PCS, DUS, BOX, KG, BTL).")
                appendLine("5. rack_code: pilih kode dari daftar RAK jika relevan, atau \"\".")
                appendLine("6. JANGAN pernah mengarang kode baru di luar daftar referensi di atas.")
            }
            appendLine()
            appendLine("Skema JSON wajib:")
            appendLine(
                """
                {
                  "supplier_name": "string nama pemasok/toko sesuai struk",
                  "matched_supplier_code": "string kode pemasok dari referensi atau kosong",
                  "invoice_number": "string nomor struk/faktur (kosong jika tidak terbaca)",
                  "invoice_date": "YYYY-MM-DD (kosong jika tidak terbaca)",
                  "subtotal": number_or_null,
                  "discount": number_or_null,
                  "tax": number_or_null,
                  "total": number_or_null,
                  "confidence": number_0_to_1,
                  "items": [
                    {
                      "raw_name": "string nama barang persis seperti tercetak di struk",
                      "clean_name": "string nama produk rapi & mudah dicari (uraikan singkatan struk mis. VNL->Vanilla, CKL->Coklat, GRG->Goreng tanpa mengubah merk/ukuran)",
                      "alias": "string nama pendek/singkatan maks 25 karakter",
                      "barcode": "string barcode/PLU jika tercetak di struk atau kosong",
                      "qty": number,
                      "unit": "string kode satuan valid dari referensi (mis. PCS/DUS/KG)",
                      "unit_price": number_or_null,
                      "line_total": number_or_null,
                      "division_code": "string kode divisi valid dari referensi atau kosong",
                      "group_code": "string kode kelompok valid dari referensi atau kosong",
                      "rack_code": "string kode rak valid dari referensi atau kosong",
                      "search_keywords": ["kata kunci 1", "kata kunci 2"],
                      "suggested_margin_pct": number_or_null,
                      "confidence": number_0_to_1
                    }
                  ]
                }
                """.trimIndent()
            )
            appendLine("Aturan angka: gunakan INTEGER bulat Rupiah tanpa simbol Rp dan tanpa pemisah ribuan titik/koma (contoh: 20000 atau 1250000, BUKAN 20.000).")
            appendLine("suggested_margin_pct: saran margin jual ritel wajar (mis. 10-25 untuk sembako/FMCG, 20-35 untuk snack/minuman).")
        }.trimIndent()

        val userContent = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("type", "text")
                    put(
                        "text",
                        "Ekstrak header, cocokkan referensi pemasok/divisi/kelompok/satuan/rak yang valid, dan lengkapi metadata produk dari foto struk ini ke JSON."
                    )
                }
            )
            put(
                JSONObject().apply {
                    put("type", "image_url")
                    put(
                        "image_url",
                        JSONObject().apply {
                            put("url", "data:image/jpeg;base64,$imageBase64Jpeg")
                        }
                    )
                }
            )
        }

        val messages = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            })
            put(JSONObject().apply {
                put("role", "user")
                put("content", userContent)
            })
        }

        return JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("temperature", 0.1)
            put("max_tokens", 2200)
        }
    }

    internal fun buildReconcileCandidatesPayload(
        model: String,
        queries: List<AiAmbiguousLineQuery>
    ): JSONObject {
        val itemsArray = JSONArray()
        queries.forEach { q ->
            val candArr = JSONArray()
            q.candidates.take(8).forEach { c ->
                candArr.put(
                    JSONObject().apply {
                        put("code", c.code)
                        put("name", c.name)
                        if (c.sku.isNotBlank()) put("sku", c.sku)
                        if (c.unit.isNotBlank()) put("unit", c.unit)
                        if (c.lastCost > 0L) put("last_cost", c.lastCost)
                        if (c.sellPrice > 0L) put("sell_price", c.sellPrice)
                    }
                )
            }
            itemsArray.put(
                JSONObject().apply {
                    put("line_index", q.lineIndex)
                    put("raw_name", q.rawName)
                    put("clean_name", q.cleanName)
                    put("unit", q.unit)
                    if (q.unitPrice != null) put("unit_price", q.unitPrice)
                    put("candidates", candArr)
                }
            )
        }

        val systemPrompt = """
            Anda adalah asisten pencocokan katalog Master Barang toko ritel Indonesia.
            Tugas Anda: cocokkan setiap baris struk dengan kandidat Master Barang yang tersedia jika benar-benar produk yang SAMA (merk, varian rasa, dan ukuran/gramasi cocok).
            Jika ukuran/varian berbeda atau tidak ada yang cocok, WAJIB kembalikan matched_code: null (jangan memaksakan cocok!).
            Kembalikan JSON valid SAJA dengan format:
            {
              "decisions": [
                {
                  "line_index": 0,
                  "matched_code": "KODE_DARI_KANDIDAT_ATAU_NULL",
                  "confidence": 0.0,
                  "reason": "alasan singkat"
                }
              ]
            }
        """.trimIndent()

        val messages = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            })
            put(JSONObject().apply {
                put("role", "user")
                put("content", JSONObject().apply { put("items", itemsArray) }.toString())
            })
        }

        return JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("temperature", 0.0)
            put("max_tokens", 800)
        }
    }

    internal fun extractAssistantContent(responseBody: String): String? {
        return runCatching {
            val root = JSONObject(responseBody)
            val choices = root.optJSONArray("choices") ?: return null
            if (choices.length() == 0) return null
            val message = choices.optJSONObject(0)?.optJSONObject("message") ?: return null
            val contentAny = message.opt("content") ?: return null
            when (contentAny) {
                is String -> contentAny
                is JSONArray -> {
                    buildString {
                        for (i in 0 until contentAny.length()) {
                            val part = contentAny.optJSONObject(i)
                            val text = part?.optString("text").orEmpty()
                            if (text.isNotBlank()) append(text)
                        }
                    }.takeIf { it.isNotBlank() }
                }
                else -> contentAny.toString()
            }
        }.getOrNull()
    }

    private fun extractProviderErrorMessage(bodyStr: String): String {
        if (bodyStr.isBlank()) return ""
        return runCatching {
            val obj = JSONObject(bodyStr)
            obj.optJSONObject("error")?.optString("message")
                ?.takeIf { it.isNotBlank() }
                ?: obj.optString("message").takeIf { it.isNotBlank() }
                ?: obj.optString("detail").takeIf { it.isNotBlank() }
                ?: ""
        }.getOrDefault("").take(140)
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        fun normalizeBaseUrl(rawUrl: String): String? {
            val trimmed = rawUrl.trim().ifBlank { DEFAULT_SUMOPOD_BASE_URL }
            val withScheme = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
                trimmed
            } else {
                "https://$trimmed"
            }
            val parsed = runCatching { URI(withScheme) }.getOrNull() ?: return null
            val scheme = parsed.scheme?.lowercase(Locale.US) ?: return null
            val host = parsed.host?.lowercase(Locale.US) ?: return null
            val isLocalTestHost = host == "localhost" || host == "127.0.0.1"
            if (scheme != "https" && !(scheme == "http" && isLocalTestHost)) {
                return null
            }
            var clean = withScheme.trimEnd('/')
            if (clean.endsWith("/v1", ignoreCase = true)) {
                clean = clean.dropLast(3)
            }
            return clean.trimEnd('/')
        }

        fun maskApiKey(apiKey: String): String {
            val clean = apiKey.trim()
            if (clean.isEmpty()) return "Belum diatur"
            if (clean.length <= 10) return "••••••"
            return "${clean.take(5)}••••${clean.takeLast(4)}"
        }

        /**
         * Parser JSON toleran terhadap markdown fence (```json ... ```), narasi pembuka/penutup,
         * angka bertipe string ("Rp 15.000"), serta konsistensi qty/harga satuan/total.
         */
        fun parseReceiptJson(rawContent: String): ReceiptParseOutcome {
            val stripped = stripMarkdownAndProse(rawContent)
            if (stripped.isBlank()) {
                return ReceiptParseOutcome.InvalidJson(
                    message = "Respons AI tidak mengandung JSON struk yang valid.",
                    rawSnippet = rawContent.trim().take(160)
                )
            }
            val normalizedJson = normalizeIndonesianMoneyLiteralsInJson(stripped)
            val root = runCatching { JSONObject(normalizedJson) }.getOrElse {
                return ReceiptParseOutcome.InvalidJson(
                    message = "Format JSON struk dari AI rusak/tidak lengkap. Silakan koreksi manual.",
                    rawSnippet = rawContent.trim().take(160)
                )
            }

            // Sebagian model membungkus dalam "header" atau menaruh langsung di root
            val headerObj = root.optJSONObject("header") ?: root
            val supplierName = headerObj.optStringCompat("supplier_name", "supplierName", "supplier", "vendor", "toko")
            val matchedSupplierCode = headerObj.optStringCompat(
                "matched_supplier_code", "matchedSupplierCode", "supplier_code", "kode_pemasok", "kodePemasok"
            )
            val invoiceNumber = headerObj.optStringCompat("invoice_number", "invoiceNumber", "no_faktur", "noFaktur", "receipt_no")
            val invoiceDate = normalizeIsoDate(
                headerObj.optStringCompat("invoice_date", "invoiceDate", "date", "tgl", "tanggal")
            )
            val subtotal = headerObj.optMoney("subtotal", "sub_total")
            val discount = headerObj.optMoney("discount", "diskon", "potongan")
            val tax = headerObj.optMoney("tax", "pajak", "ppn")
            val total = headerObj.optMoney("total", "grand_total", "grandTotal", "net_total")
            val headerConfidence = headerObj.optConfidence("confidence", defaultVal = 0.75)

            val rawItems = root.optJSONArray("items")
                ?: root.optJSONArray("line_items")
                ?: root.optJSONArray("products")
                ?: JSONArray()

            val parsedItems = mutableListOf<ParsedReceiptItem>()
            for (i in 0 until rawItems.length()) {
                val itemObj = rawItems.optJSONObject(i) ?: continue
                val rawName = itemObj.optStringCompat("raw_name", "rawName", "name", "nama_barang", "namaBarang", "description")
                if (rawName.isBlank()) continue

                val qty = parsePositiveQty(itemObj.opt("qty") ?: itemObj.opt("quantity") ?: itemObj.opt("jml"))
                val unit = itemObj.optStringCompat("unit", "unit_code", "unitCode", "satuan", "uom")
                var unitPrice = itemObj.optMoney("unit_price", "unitPrice", "price", "harga_beli", "harga")
                var lineTotal = itemObj.optMoney("line_total", "lineTotal", "subtotal", "amount", "total")

                // Konsistensi qty x unitPrice <-> lineTotal
                if (unitPrice == null && lineTotal != null && qty > 0.0) {
                    unitPrice = (lineTotal / qty).roundToLong().coerceAtLeast(0L)
                }
                if (lineTotal == null && unitPrice != null && qty > 0.0) {
                    lineTotal = (unitPrice * qty).roundToLong().coerceAtLeast(0L)
                }
                if (unitPrice != null && lineTotal != null && qty > 0.0) {
                    val expectedLine = (unitPrice * qty).roundToLong()
                    // Jika lineTotal sama dengan unitPrice sementara qty > 1 dan total mendukung, biarkan user review
                    if (abs(expectedLine - lineTotal) > 100L && lineTotal > expectedLine && qty == 1.0) {
                        unitPrice = lineTotal
                    }
                }

                val itemConfidence = itemObj.optConfidence("confidence", defaultVal = headerConfidence)
                val cleanName = itemObj.optStringCompat("clean_name", "cleanName", "normalized_name", "product_name")
                val alias = itemObj.optStringCompat("alias", "short_name", "shortName").take(25)
                val barcode = itemObj.optStringCompat("barcode", "ean", "upc", "sku", "plu")
                val divisionCode = itemObj.optStringCompat("division_code", "divisionCode", "divisi", "kode_divisi")
                val groupCode = itemObj.optStringCompat("group_code", "groupCode", "kelompok", "kode_kelompok")
                val rackCode = itemObj.optStringCompat("rack_code", "rackCode", "kode_rak", "rak")
                val keywords = itemObj.optStringList("search_keywords", "searchKeywords", "keywords")
                val suggestedMarginPct = itemObj.optPositiveDouble("suggested_margin_pct", "suggestedMarginPct", "margin_pct")
                    ?.coerceIn(1.0, 200.0)

                parsedItems.add(
                    ParsedReceiptItem(
                        rawName = rawName,
                        qty = qty,
                        unit = unit,
                        unitPrice = unitPrice,
                        lineTotal = lineTotal,
                        confidence = itemConfidence,
                        cleanName = cleanName,
                        alias = alias,
                        barcode = barcode,
                        divisionCode = divisionCode,
                        groupCode = groupCode,
                        rackCode = rackCode,
                        searchKeywords = keywords,
                        suggestedMarginPct = suggestedMarginPct
                    )
                )
            }

            if (parsedItems.isEmpty() && supplierName.isBlank() && invoiceNumber.isBlank() && total == null) {
                return ReceiptParseOutcome.InvalidJson(
                    message = "AI tidak menemukan item maupun informasi faktur pada gambar.",
                    rawSnippet = stripped.take(160)
                )
            }

            val warnings = mutableListOf<String>()
            if (parsedItems.isEmpty()) {
                warnings += "Daftar barang tidak terbaca otomatis; tambahkan item secara manual."
            }
            val linesSum = parsedItems.sumOf { it.resolvedLineTotal ?: 0L }
            val resolvedTotal = total ?: (subtotal?.minus(discount ?: 0L)?.plus(tax ?: 0L))?.coerceAtLeast(0L)
            if (resolvedTotal != null && linesSum > 0L) {
                val expected = (linesSum - (discount ?: 0L) + (tax ?: 0L)).coerceAtLeast(0L)
                if (abs(expected - resolvedTotal) > 500L) {
                    warnings += "Total baris (${expected}) berbeda dengan total struk terbaca (${resolvedTotal})."
                }
            }
            if (headerConfidence < 0.6) {
                warnings += "Tingkat keyakinan OCR rendah; mohon verifikasi ulang qty dan harga."
            }

            return ReceiptParseOutcome.Success(
                ParsedReceiptResult(
                    header = ParsedReceiptHeader(
                        supplierName = supplierName,
                        matchedSupplierCode = matchedSupplierCode,
                        invoiceNumber = invoiceNumber,
                        invoiceDateIso = invoiceDate,
                        subtotal = subtotal,
                        discount = discount,
                        tax = tax,
                        total = resolvedTotal,
                        confidence = headerConfidence
                    ),
                    items = parsedItems,
                    warnings = warnings
                )
            )
        }

        internal fun formatReferenceContextForPrompt(ctx: AiReferenceContext): String {
            if (!ctx.hasReferences) return ""
            return buildString {
                if (ctx.divisions.isNotEmpty()) {
                    append("DIVISI: ")
                    appendLine(ctx.divisions.take(30).joinToString(", ") { "${it.first}=${it.second}" })
                }
                if (ctx.groups.isNotEmpty()) {
                    append("KELOMPOK: ")
                    appendLine(
                        ctx.groups.take(50).joinToString(", ") { g ->
                            val parent = if (g.divisionCode.isNotBlank()) " [div:${g.divisionCode}]" else ""
                            "${g.code}=${g.name}$parent"
                        }
                    )
                }
                if (ctx.units.isNotEmpty()) {
                    append("SATUAN: ")
                    appendLine(ctx.units.take(25).joinToString(", ") { "${it.first}=${it.second}" })
                }
                if (ctx.racks.isNotEmpty()) {
                    append("RAK: ")
                    appendLine(ctx.racks.take(25).joinToString(", ") { "${it.first}=${it.second}" })
                }
                if (ctx.suppliers.isNotEmpty()) {
                    append("PEMASOK: ")
                    appendLine(ctx.suppliers.take(40).joinToString(", ") { "${it.first}=${it.second}" })
                }
            }.trim()
        }

        internal fun parseReconcileDecisionsJson(
            rawContent: String,
            queries: List<AiAmbiguousLineQuery>
        ): Map<Int, AiCatalogMatchDecision> {
            val stripped = stripMarkdownAndProse(rawContent)
            if (stripped.isBlank()) return emptyMap()
            val root = runCatching { JSONObject(stripped) }.getOrNull() ?: return emptyMap()
            val arr = root.optJSONArray("decisions") ?: root.optJSONArray("matches") ?: return emptyMap()
            val validCodesByLine = queries.associate { q ->
                q.lineIndex to q.candidates.map { it.code.uppercase(Locale.ROOT) to it.code }.toMap()
            }
            val result = linkedMapOf<Int, AiCatalogMatchDecision>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val lineIdx = obj.optInt("line_index", obj.optInt("lineIndex", -1))
                val allowedCodes = validCodesByLine[lineIdx] ?: continue
                val rawCode = obj.optStringCompat("matched_code", "matchedCode", "code")
                val verifiedCode = rawCode.takeIf { it.isNotBlank() }?.let { allowedCodes[it.uppercase(Locale.ROOT)] }
                val conf = obj.optConfidence("confidence", defaultVal = 0.0)
                val reason = obj.optStringCompat("reason", "note").take(120)
                result[lineIdx] = AiCatalogMatchDecision(
                    lineIndex = lineIdx,
                    matchedCode = verifiedCode,
                    confidence = conf,
                    reason = reason
                )
            }
            return result
        }

        internal fun stripMarkdownAndProse(raw: String): String {
            var text = raw.trim()
            if (text.isEmpty()) return ""
            val fenceRegex = Regex("```(?:json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
            val fenceMatch = fenceRegex.find(text)
            if (fenceMatch != null) {
                text = fenceMatch.groupValues[1].trim()
            }
            val firstBrace = text.indexOf('{')
            val lastBrace = text.lastIndexOf('}')
            if (firstBrace >= 0 && lastBrace > firstBrace) {
                return text.substring(firstBrace, lastBrace + 1).trim()
            }
            return ""
        }

        /**
         * Menormalisasi angka ribuan Indonesia tak berpetik di JSON mentah (mis. `"unit_price": 20.000`
         * atau `"total": 1.250.000`) sebelum diparsing oleh `JSONObject` agar `20.000` tidak terbaca
         * sebagai desimal `20.0`. Tidak menyentuh kunci `qty`, `confidence`, atau `suggested_margin_pct`.
         */
        internal fun normalizeIndonesianMoneyLiteralsInJson(json: String): String {
            val moneyLiteralPattern = Regex(
                """("(?:unit_price|unitPrice|line_total|lineTotal|subtotal|sub_total|discount|diskon|potongan|tax|pajak|ppn|total|grand_total|grandTotal|net_total|price|harga_beli|harga|amount)"\s*:\s*)(\d{1,3}(?:\.\d{3})+)(?=\s*[,}\]])"""
            )
            return moneyLiteralPattern.replace(json) { match ->
                val prefix = match.groupValues[1]
                val digitsOnly = match.groupValues[2].replace(".", "")
                "$prefix$digitsOnly"
            }
        }

        internal fun parseMoneyToLong(raw: Any?): Long? {
            if (raw == null || raw == JSONObject.NULL) return null
            return when (raw) {
                is Number -> raw.toDouble().takeIf { !it.isNaN() && it >= 0.0 }?.roundToLong()
                is String -> {
                    val clean = raw.trim()
                    if (clean.isEmpty() || clean.equals("null", true)) return null
                    // Normalisasi format Rupiah "Rp 12.500", "12.500,00", "12,500", dll.
                    val noCurrency = clean.replace(Regex("(?i)rp|idr|\\s"), "")
                    val normalized = when {
                        // Format 12.500,50 -> buang titik ribuan, ganti koma desimal jadi titik
                        noCurrency.contains('.') && noCurrency.contains(',') && noCurrency.lastIndexOf(',') > noCurrency.lastIndexOf('.') ->
                            noCurrency.replace(".", "").replace(",", ".")
                        // Format 12,500.50 -> buang koma ribuan
                        noCurrency.contains(',') && noCurrency.contains('.') ->
                            noCurrency.replace(",", "")
                        // Format Indonesia 12.500 atau 1.250.000
                        Regex("^\\d{1,3}(\\.\\d{3})+$").matches(noCurrency) ->
                            noCurrency.replace(".", "")
                        // Format ribuan koma 12,500
                        Regex("^\\d{1,3}(,\\d{3})+$").matches(noCurrency) ->
                            noCurrency.replace(",", "")
                        else -> noCurrency.replace(",", ".")
                    }
                    normalized.toDoubleOrNull()?.takeIf { !it.isNaN() && it >= 0.0 }?.roundToLong()
                }
                else -> null
            }
        }

        internal fun parsePositiveQty(raw: Any?): Double {
            val parsed = when (raw) {
                is Number -> raw.toDouble()
                is String -> raw.trim().replace(",", ".").replace(Regex("[^0-9.]"), "").toDoubleOrNull()
                else -> null
            } ?: 1.0
            return if (parsed.isNaN() || parsed <= 0.0) 1.0 else parsed
        }

        private fun normalizeIsoDate(raw: String): String {
            val clean = raw.trim()
            if (clean.isEmpty() || clean.equals("null", true)) return ""
            if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(clean)) return clean
            val dmy = Regex("^(\\d{1,2})[/-](\\d{1,2})[/-](\\d{4})$").find(clean)
            if (dmy != null) {
                val d = dmy.groupValues[1].padStart(2, '0')
                val m = dmy.groupValues[2].padStart(2, '0')
                val y = dmy.groupValues[3]
                return "$y-$m-$d"
            }
            return ""
        }

        private fun JSONObject.optStringCompat(vararg keys: String): String {
            for (k in keys) {
                if (has(k) && !isNull(k)) {
                    val v = optString(k, "").trim()
                    if (v.isNotEmpty() && !v.equals("null", true)) return v
                }
            }
            return ""
        }

        private fun JSONObject.optMoney(vararg keys: String): Long? {
            for (k in keys) {
                if (has(k) && !isNull(k)) {
                    val v = parseMoneyToLong(opt(k))
                    if (v != null) return v
                }
            }
            return null
        }

        private fun JSONObject.optConfidence(key: String, defaultVal: Double): Double {
            if (!has(key) || isNull(key)) return defaultVal
            val raw = optDouble(key, defaultVal)
            if (raw.isNaN()) return defaultVal
            return raw.coerceIn(0.0, 1.0)
        }

        private fun JSONObject.optStringList(vararg keys: String): List<String> {
            for (k in keys) {
                val arr = optJSONArray(k) ?: continue
                val out = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i, "").trim()
                    if (s.isNotEmpty() && !s.equals("null", true)) out += s
                }
                if (out.isNotEmpty()) return out.distinct().take(5)
            }
            return emptyList()
        }

        private fun JSONObject.optPositiveDouble(vararg keys: String): Double? {
            for (k in keys) {
                if (!has(k) || isNull(k)) continue
                val raw = opt(k)
                val parsed = when (raw) {
                    is Number -> raw.toDouble()
                    is String -> raw.trim().replace("%", "").replace(",", ".").toDoubleOrNull()
                    else -> null
                }
                if (parsed != null && !parsed.isNaN() && parsed > 0.0) return parsed
            }
            return null
        }
    }
}
