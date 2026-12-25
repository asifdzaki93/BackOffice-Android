package com.example.data.ai.analyst

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

data class WebSearchResultItem(
    val title: String = "",
    val url: String = "",
    val content: String = ""
)

/**
 * Penyedia tool `web_search` opsional berbasis Tavily Search API, diadaptasi
 * agar AI Asisten Toko bisa mencari informasi bisnis atau harga pasar terkini
 * saat kunci pencarian web tersedia.
 */
class WebSearchToolProvider(
    private val tavilyApiKey: String,
    private val httpClient: OkHttpClient
) {
    val isConfigured: Boolean
        get() = tavilyApiKey.trim().isNotEmpty()

    suspend fun searchJson(query: String, maxResults: Int = 4): String = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (!isConfigured) {
            return@withContext JSONObject()
                .put("error", "Pencarian web belum diaktifkan karena API key pencarian web belum diisi.")
                .toString()
        }
        if (cleanQuery.isEmpty()) {
            return@withContext JSONObject()
                .put("error", "Kata kunci pencarian kosong.")
                .toString()
        }

        val cappedMax = maxResults.coerceIn(1, 5)
        val payload = JSONObject().apply {
            put("api_key", tavilyApiKey.trim())
            put("query", cleanQuery)
            put("max_results", cappedMax)
            put("search_depth", "basic")
        }

        val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url("https://api.tavily.com/search".toHttpUrl())
            .post(body)
            .build()

        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Search API HTTP ${response.code}")
            }

            val root = JSONObject(raw)
            val arr = root.optJSONArray("results") ?: JSONArray()
            val trimmedArr = JSONArray()
            for (i in 0 until minOf(arr.length(), cappedMax)) {
                val obj = arr.optJSONObject(i) ?: continue
                trimmedArr.put(JSONObject().apply {
                    put("title", obj.optString("title", "").take(160))
                    put("url", obj.optString("url", ""))
                    put("content", obj.optString("content", "").take(450))
                })
            }
            JSONObject().apply {
                put("query", cleanQuery)
                put("results", trimmedArr)
            }.toString()
        }
    }
}
