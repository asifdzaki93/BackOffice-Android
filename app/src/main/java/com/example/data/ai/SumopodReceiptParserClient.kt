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
        referenceContext: AiReferenceContext = AiReferenceContext.EMPTY,
        includeReferenceContext: Boolean = true,
        pageIndex: Int = 0,
        totalPages: Int = 1
    ): ReceiptParseOutcome = withContext(Dispatchers.IO) {
        val cleanKey = config.apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext ReceiptParseOutcome.MissingApiKey(
                "Kunci AI belum diatur. Isi di Pengaturan AI atau lengkapi struk secara manual."
            )
        }
        val baseUrl = normalizeBaseUrl(config.baseUrl)
            ?: return@withContext ReceiptParseOutcome.NetworkOrTimeoutError(
                message = "Alamat layanan AI tidak valid. Gunakan protokol https://.",
                isTimeout = false
            )
        val model = config.model.trim().ifBlank { DEFAULT_SUMOPOD_MODEL }
        if (imageBase64Jpeg.isBlank()) {
            return@withContext ReceiptParseOutcome.InvalidJson(
                message = "Foto struk kosong atau gagal diproses. Silakan ulangi foto atau isi manual."
            )
        }

        val payload = buildChatCompletionsPayload(
            model = model,
            imageBase64Jpeg = imageBase64Jpeg,
            referenceContext = referenceContext,
            includeReferenceContext = includeReferenceContext,
            pageNumber = pageIndex + 1,
            totalPages = totalPages.coerceAtLeast(1)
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
                                message = "Respons AI tidak berisi hasil pembacaan struk. Silakan coba lagi atau isi manual.",
                                rawSnippet = bodyStr.take(180)
                            )
                        val finishReason = extractFinishReason(bodyStr)
                        val isTruncated = finishReason.equals("length", ignoreCase = true)
                        val parsed = parseReceiptJson(content, isTruncated = isTruncated, pageIndex = pageIndex)
                        if (parsed is ReceiptParseOutcome.InvalidJson && isTruncated) {
                            return@withContext ReceiptParseOutcome.InvalidJson(
                                message = "Hasil baca halaman ${pageIndex + 1} terpotong karena struk terlalu panjang. Coba bagi menjadi 2 foto lebih dekat.",
                                rawSnippet = parsed.rawSnippet
                            )
                        }
                        return@withContext parsed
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
     * Tahap 2 Vision AI: Pencocokan semantik item ragu terhadap kandidat Master nyata
     * yang diambil dari server/Room secara batch (maks 10 baris per panggilan).
     * Hanya boleh memilih kode yang benar-benar ada di daftar kandidat (zero-hallucination guard).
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
        val combined = linkedMapOf<Int, AiCatalogMatchDecision>()
        for (chunk in queries.chunked(10)) {
            val payload = buildReconcileCandidatesPayload(model = model, queries = chunk)
            val request = Request.Builder()
                .url("$baseUrl/v1/chat/completions")
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer $cleanKey")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            val chunkDecisions = runCatching {
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use emptyMap()
                    val bodyStr = response.body?.string().orEmpty()
                    val content = extractAssistantContent(bodyStr) ?: return@use emptyMap()
                    parseReconcileDecisionsJson(content, chunk)
                }
            }.getOrDefault(emptyMap())
            combined.putAll(chunkDecisions)
        }
        combined
    }

    internal fun buildChatCompletionsPayload(
        model: String,
        imageBase64Jpeg: String,
        referenceContext: AiReferenceContext = AiReferenceContext.EMPTY,
        includeReferenceContext: Boolean = true,
        pageNumber: Int = 1,
        totalPages: Int = 1
    ): JSONObject {
        val refBlock = if (includeReferenceContext) {
            formatReferenceContextForPrompt(referenceContext)
        } else {
            ""
        }
        val systemPrompt = buildString {
            appendLine("Anda adalah AI Vision pembaca nota & spesialis Master Data toko ritel Indonesia.")
            appendLine("Gunakan penalaran visual & konteks dagang untuk membaca foto struk/faktur pembelian secara sangat akurat menjadi JSON valid SAJA tanpa narasi.")
            if (totalPages > 1) {
                appendLine("Catatan halaman: ini adalah halaman $pageNumber dari $totalPages pada satu nota panjang. Ekstrak SEMUA baris barang yang tampak jelas pada halaman ini saja.")
                if (pageNumber > 1) {
                    appendLine("Header pemasok/nomor faktur boleh dikosongkan jika tidak tercetak di halaman ini. Tetap isi subtotal/diskon/pajak/total jika tercetak di bagian bawah halaman ini.")
                }
            }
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
            } else if (referenceContext.units.isNotEmpty()) {
                appendLine()
                append("SATUAN VALID: ")
                appendLine(referenceContext.units.take(25).joinToString(", ") { "${it.first}=${it.second}" })
            }
            appendLine()
            appendLine("Skema JSON wajib:")
            appendLine(
                """
                {
                  "supplier_name": "string nama pemasok/toko sesuai struk",
                  "matched_supplier_code": "string kode pemasok dari referensi atau kosong",
                  "invoice_number": "string nomor struk/faktur (kosong jika tidak terbaca)",
                  "invoice_date": "YYYY-MM-DD (ubah bulan Indonesia mis. 24 Des 2026 -> 2026-12-24; kosong jika tidak terbaca)",
                  "subtotal": number_or_null,
                  "discount": number_or_null,
                  "tax": number_or_null,
                  "total": number_or_null,
                  "confidence": number_0_to_1,
                  "items": [
                    {
                      "raw_name": "string nama barang persis seperti tercetak di struk (jangan ubah ukuran/gramasi)",
                      "clean_name": "string nama produk rapi & mudah dicari (uraikan singkatan struk mis. VNL->Vanilla, CKL->Coklat, GRG->Goreng, tetap pertahankan merk & ukuran)",
                      "alias": "string nama pendek/singkatan maks 25 karakter",
                      "barcode": "string barcode/PLU jika tercetak di struk atau kosong",
                      "qty": number,
                      "unit": "string kode satuan valid (mis. PCS/DUS/KG/BTL)",
                      "unit_price": number_or_null,
                      "line_discount": number_or_null,
                      "line_total": number_or_null,
                      "is_bonus_free": false,
                      "division_code": "string kode divisi valid atau kosong",
                      "group_code": "string kode kelompok valid atau kosong",
                      "rack_code": "string kode rak valid atau kosong",
                      "search_keywords": ["kata kunci 1", "kata kunci 2"],
                      "suggested_margin_pct": number_or_null,
                      "confidence": number_0_to_1
                    }
                  ]
                }
                """.trimIndent()
            )
            appendLine("ATURAN LOGIKA ANGKA & RUPIAH INDONESIA (WAJIB):")
            appendLine("- Bedakan titik pemisah ribuan Indonesia dari desimal: \"20.000\" berarti 20000, \"1.250.000\" berarti 1250000, \"20rb\"/\"20k\" berarti 20000.")
            appendLine("- Semua kolom uang (unit_price, line_discount, line_total, subtotal, discount, tax, total) WAJIB INTEGER Rupiah bulat tanpa simbol Rp dan tanpa titik/koma ribuan.")
            appendLine("- Untuk qty boleh desimal dengan titik (mis. 1.5 untuk 1,5 kg). Pastikan logika hitung: qty × unit_price - line_discount ≈ line_total.")
            appendLine("- Jika ada baris BONUS / GRATIS / FREE / Rp 0, isi is_bonus_free: true, unit_price: 0, line_total: 0.")
            appendLine("- Jika satu barang punya diskon baris (potongan khusus baris itu), catat di line_discount dan line_total adalah nilai bersih setelah diskon.")
            appendLine("- Jangan lewatkan baris pada struk thermal panjang atau baris yang sedikit miring/pudar; baca dari atas sampai bawah dengan teliti.")
            appendLine("- suggested_margin_pct: saran margin jual ritel wajar (10-25 untuk sembako/FMCG, 20-35 untuk snack/minuman).")
        }.trimIndent()

        val userContent = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("type", "text")
                    put(
                        "text",
                        if (totalPages > 1) {
                            "Baca foto halaman $pageNumber dari $totalPages struk pembelian ini menggunakan logika Vision AI (bedakan ribuan/desimal Indonesia, bonus Rp 0, diskon baris, dan cek perkalian qty × harga) ke JSON."
                        } else {
                            "Baca foto struk pembelian ini menggunakan logika Vision AI (bedakan ribuan/desimal Indonesia, bonus Rp 0, diskon baris, dan cek perkalian qty × harga), lalu keluarkan JSON lengkap."
                        }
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
            put("max_tokens", 4096)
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
                        if (c.division.isNotBlank()) put("division", c.division)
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
            Tugas Anda: cocokkan setiap baris struk dengan kandidat Master Barang yang tersedia HANYA jika benar-benar produk yang SAMA (merk, varian rasa, satuan, dan ukuran/gramasi cocok).
            Jika ukuran/gramasi berbeda (mis. 500g vs 1kg), satuan berbeda (mis. DUS vs PCS), varian berbeda, atau ragu, WAJIB kembalikan matched_code: null.
            Kembalikan JSON valid SAJA dengan format:
            {
              "decisions": [
                {
                  "line_index": 0,
                  "matched_code": "KODE_DARI_KANDIDAT_ATAU_NULL",
                  "confidence": 0.0,
                  "reason": "alasan singkat bahasa Indonesia sehari-hari"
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
            put("max_tokens", 1200)
        }
    }

    internal fun extractFinishReason(responseBody: String): String {
        return runCatching {
            val root = JSONObject(responseBody)
            val choices = root.optJSONArray("choices") ?: return ""
            if (choices.length() == 0) return ""
            choices.optJSONObject(0)?.optString("finish_reason", "").orEmpty()
        }.getOrDefault("")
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
         * angka bertipe string ("Rp 15.000", "20rb"), bonus Rp 0, diskon baris, serta cek hitung baris.
         */
        fun parseReceiptJson(
            rawContent: String,
            isTruncated: Boolean = false,
            pageIndex: Int = 0
        ): ReceiptParseOutcome {
            val stripped = stripMarkdownAndProse(rawContent)
            if (stripped.isBlank()) {
                return ReceiptParseOutcome.InvalidJson(
                    message = "Respons AI tidak mengandung data struk yang valid.",
                    rawSnippet = rawContent.trim().take(160)
                )
            }
            val normalizedJson = normalizeIndonesianMoneyLiteralsInJson(stripped)
            val root = runCatching { JSONObject(normalizedJson) }.getOrElse {
                return ReceiptParseOutcome.InvalidJson(
                    message = "Format hasil baca struk dari AI belum lengkap. Silakan coba lagi atau koreksi manual.",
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
                val lineDiscount = (itemObj.optMoney("line_discount", "lineDiscount", "item_discount", "diskon_baris") ?: 0L)
                    .coerceAtLeast(0L)
                var unitPrice = itemObj.optMoney("unit_price", "unitPrice", "price", "harga_beli", "harga")
                var lineTotal = itemObj.optMoney("line_total", "lineTotal", "subtotal", "amount", "total")

                val nameHintsBonus = BONUS_LINE_REGEX.containsMatchIn(rawName)
                val explicitBonus = itemObj.optBoolean("is_bonus_free", false) ||
                    itemObj.optBoolean("isBonusFree", false) ||
                    itemObj.optBoolean("is_free", false)
                val isBonusFree = explicitBonus ||
                    (nameHintsBonus && (unitPrice == null || unitPrice == 0L) && (lineTotal == null || lineTotal == 0L))

                val lineWarnings = mutableListOf<String>()
                var lineMathMismatch = false

                if (isBonusFree) {
                    unitPrice = 0L
                    lineTotal = 0L
                    lineWarnings += "Barang bonus"
                } else {
                    // Konsistensi qty x unitPrice - lineDiscount <-> lineTotal
                    if (unitPrice == null && lineTotal != null && qty > 0.0) {
                        unitPrice = ((lineTotal + lineDiscount) / qty).roundToLong().coerceAtLeast(0L)
                    }
                    if (lineTotal == null && unitPrice != null && qty > 0.0) {
                        lineTotal = ((unitPrice * qty).roundToLong() - lineDiscount).coerceAtLeast(0L)
                    }
                    if (unitPrice != null && lineTotal != null && qty > 0.0) {
                        val expectedLine = ((unitPrice * qty).roundToLong() - lineDiscount).coerceAtLeast(0L)
                        if (abs(expectedLine - lineTotal) > 100L) {
                            if (lineTotal > expectedLine && qty == 1.0 && lineDiscount == 0L) {
                                unitPrice = lineTotal
                            } else {
                                lineMathMismatch = true
                                lineWarnings += "Hitung baris selisih"
                            }
                        }
                    }
                }
                if (lineDiscount > 0L && !isBonusFree) {
                    lineWarnings += "Diskon baris"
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
                        suggestedMarginPct = suggestedMarginPct,
                        isBonusFree = isBonusFree,
                        lineDiscount = lineDiscount,
                        lineMathMismatch = lineMathMismatch,
                        lineWarnings = lineWarnings,
                        pageIndex = pageIndex
                    )
                )
            }

            if (parsedItems.isEmpty() && supplierName.isBlank() && invoiceNumber.isBlank() && total == null) {
                return ReceiptParseOutcome.InvalidJson(
                    message = "AI tidak menemukan item maupun informasi faktur pada foto ini.",
                    rawSnippet = stripped.take(160)
                )
            }

            val warnings = mutableListOf<String>()
            if (isTruncated) {
                warnings += "Sebagian baris mungkin terpotong karena struk terlalu panjang. Coba bagi menjadi 2 foto."
            }
            if (parsedItems.isEmpty()) {
                warnings += "Daftar barang tidak terbaca otomatis; tambahkan item secara manual."
            }
            val mismatchCount = parsedItems.count { it.lineMathMismatch }
            if (mismatchCount > 0) {
                warnings += "$mismatchCount baris punya hitungan qty × harga yang selisih dengan subtotal baris."
            }
            val linesSum = parsedItems.sumOf { it.resolvedLineTotal ?: 0L }
            val resolvedTotal = total ?: (subtotal?.minus(discount ?: 0L)?.plus(tax ?: 0L))?.coerceAtLeast(0L)
            if (resolvedTotal != null && linesSum > 0L) {
                val expected = (linesSum - (discount ?: 0L) + (tax ?: 0L)).coerceAtLeast(0L)
                if (abs(expected - resolvedTotal) > 500L) {
                    warnings += "Jumlah baris ($expected) berbeda dengan total struk terbaca ($resolvedTotal)."
                }
            }
            if (headerConfidence < 0.6) {
                warnings += "Foto agak kurang jelas; mohon cek ulang qty dan harga."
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
                    warnings = warnings,
                    isTruncated = isTruncated,
                    pageIndex = pageIndex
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
                """("(?:unit_price|unitPrice|line_total|lineTotal|line_discount|lineDiscount|subtotal|sub_total|discount|diskon|potongan|tax|pajak|ppn|total|grand_total|grandTotal|net_total|price|harga_beli|harga|amount)"\s*:\s*)(\d{1,3}(?:\.\d{3})+)(?=\s*[,}\]])"""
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
                    // Shorthand Indonesia: "20k", "20rb", "20 ribu", "1.5jt", "1,5 juta"
                    val lower = clean.lowercase(Locale.ROOT).replace(Regex("(?i)rp|idr|\\s"), "")
                    val shortThousand = Regex("^(\\d+(?:[.,]\\d+)?)(?:k|rb|ribu)$").find(lower)
                    if (shortThousand != null) {
                        val n = shortThousand.groupValues[1].replace(",", ".").toDoubleOrNull()
                        if (n != null && !n.isNaN() && n >= 0.0) return (n * 1000.0).roundToLong()
                    }
                    val shortMillion = Regex("^(\\d+(?:[.,]\\d+)?)(?:jt|juta)$").find(lower)
                    if (shortMillion != null) {
                        val n = shortMillion.groupValues[1].replace(",", ".").toDoubleOrNull()
                        if (n != null && !n.isNaN() && n >= 0.0) return (n * 1_000_000.0).roundToLong()
                    }
                    // Normalisasi format Rupiah "Rp 12.500", "12.500,00", "12,500", dll.
                    val noCurrency = lower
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

        private val BONUS_LINE_REGEX = Regex("\\b(bonus|gratis|free|promo\\s*0|hadiah)\\b", RegexOption.IGNORE_CASE)

        private val INDONESIAN_MONTHS = mapOf(
            "jan" to "01", "januari" to "01", "january" to "01",
            "feb" to "02", "februari" to "02", "february" to "02",
            "mar" to "03", "maret" to "03", "march" to "03",
            "apr" to "04", "april" to "04",
            "mei" to "05", "may" to "05",
            "jun" to "06", "juni" to "06", "june" to "06",
            "jul" to "07", "juli" to "07", "july" to "07",
            "agu" to "08", "ags" to "08", "agustus" to "08", "aug" to "08", "august" to "08",
            "sep" to "09", "sept" to "09", "september" to "09",
            "okt" to "10", "oct" to "10", "oktober" to "10", "october" to "10",
            "nov" to "11", "nop" to "11", "november" to "11",
            "des" to "12", "dec" to "12", "desember" to "12", "december" to "12"
        )

        internal fun normalizeIsoDate(raw: String): String {
            val clean = raw.trim().replace(Regex("\\s+"), " ")
            if (clean.isEmpty() || clean.equals("null", true)) return ""
            if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(clean)) return clean
            // Format YYYY/MM/DD
            val ymd = Regex("^(\\d{4})[/-](\\d{1,2})[/-](\\d{1,2})").find(clean)
            if (ymd != null) {
                val y = ymd.groupValues[1]
                val m = ymd.groupValues[2].padStart(2, '0')
                val d = ymd.groupValues[3].padStart(2, '0')
                return if (m.toIntOrNull() in 1..12 && d.toIntOrNull() in 1..31) "$y-$m-$d" else ""
            }
            // Format DD/MM/YYYY atau DD/MM/YY
            val dmy = Regex("^(\\d{1,2})[/-](\\d{1,2})[/-](\\d{2}|\\d{4})\\b").find(clean)
            if (dmy != null) {
                val d = dmy.groupValues[1].padStart(2, '0')
                val m = dmy.groupValues[2].padStart(2, '0')
                val rawY = dmy.groupValues[3]
                val y = if (rawY.length == 2) "20$rawY" else rawY
                return if (m.toIntOrNull() in 1..12 && d.toIntOrNull() in 1..31) "$y-$m-$d" else ""
            }
            // Format Indonesia: "24 Des 2026", "10 Agustus 26", "05-Jan-2026"
            val dmyText = Regex("(\\d{1,2})[\\s/-]+([A-Za-z]+)[\\s/-]+(\\d{2}|\\d{4})\\b").find(clean)
            if (dmyText != null) {
                val d = dmyText.groupValues[1].padStart(2, '0')
                val monthToken = dmyText.groupValues[2].lowercase(Locale.ROOT)
                val m = INDONESIAN_MONTHS[monthToken]
                val rawY = dmyText.groupValues[3]
                val y = if (rawY.length == 2) "20$rawY" else rawY
                if (m != null && d.toIntOrNull() in 1..31) {
                    return "$y-$m-$d"
                }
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
