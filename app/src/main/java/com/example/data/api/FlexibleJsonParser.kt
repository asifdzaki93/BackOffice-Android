package com.example.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import retrofit2.Response
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlin.math.roundToInt
import kotlin.math.roundToLong

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class HttpError(val code: Int, val message: String) : ApiResult<Nothing>
    data class Unauthorized(val message: String) : ApiResult<Nothing>
    data class NetworkError(val message: String) : ApiResult<Nothing>
}

data class AuthSession(
    val token: String,
    val usrId: String,
    val displayName: String,
    val role: String
)

/**
 * Pembungkus JSONObject tahan-banting terhadap perbedaan penamaan kolom ASP.NET Core / Firebird 2.5
 * (camelCase, PascalCase, UPPER_SNAKE_CASE, maupun alias kolom SIMPOS).
 */
class JsonNode(val raw: JSONObject) {
    private val normalizedIndex: Map<String, String> by lazy {
        buildMap {
            val keys = raw.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                put(normalizeKey(k), k)
            }
        }
    }

    private fun resolveKey(vararg aliases: String): String? {
        for (alias in aliases) {
            if (raw.has(alias) && !raw.isNull(alias)) return alias
            val norm = normalizeKey(alias)
            val actual = normalizedIndex[norm]
            if (actual != null && !raw.isNull(actual)) return actual
        }
        return null
    }

    fun hasAny(vararg aliases: String): Boolean = resolveKey(*aliases) != null

    fun str(vararg aliases: String, default: String = ""): String {
        val key = resolveKey(*aliases) ?: return default
        val value = raw.opt(key) ?: return default
        if (value === JSONObject.NULL) return default
        val text = value.toString().trim()
        return if (text.equals("null", ignoreCase = true)) default else text
    }

    fun strOrNull(vararg aliases: String): String? {
        val v = str(*aliases, default = "")
        return v.ifBlank { null }
    }

    fun dbl(vararg aliases: String, default: Double = 0.0): Double {
        val key = resolveKey(*aliases) ?: return default
        val value = raw.opt(key) ?: return default
        return when (value) {
            is Number -> value.toDouble().takeIf { it.isFinite() } ?: default
            is String -> {
                val cleaned = value.trim().replace("Rp", "", ignoreCase = true).replace(" ", "")
                cleaned.toDoubleOrNull()
                    ?: cleaned.replace(".", "").replace(",", ".").toDoubleOrNull()
                    ?: default
            }
            else -> default
        }
    }

    fun lng(vararg aliases: String, default: Long = 0L): Long {
        if (!hasAny(*aliases)) return default
        return dbl(*aliases, default = default.toDouble()).roundToLong()
    }

    fun int(vararg aliases: String, default: Int = 0): Int {
        if (!hasAny(*aliases)) return default
        return dbl(*aliases, default = default.toDouble()).roundToInt()
    }

    fun bool(vararg aliases: String, default: Boolean = false): Boolean {
        val key = resolveKey(*aliases) ?: return default
        val value = raw.opt(key) ?: return default
        return when (value) {
            is Boolean -> value
            is Number -> value.toInt() != 0
            is String -> when (value.trim().lowercase()) {
                "1", "true", "y", "ya", "yes", "aktif", "active", "on" -> true
                "0", "false", "n", "t", "tidak", "no", "nonaktif", "inactive", "off" -> false
                else -> default
            }
            else -> default
        }
    }

    fun isoDate(vararg aliases: String, default: String = ""): String {
        val rawStr = str(*aliases, default = "")
        return FlexibleJson.normalizeIsoDate(rawStr).ifBlank { default }
    }

    fun isoDateTime(vararg aliases: String, default: String = ""): String {
        val rawStr = str(*aliases, default = "")
        return FlexibleJson.normalizeIsoDateTime(rawStr).ifBlank { default }
    }

    fun obj(vararg aliases: String): JsonNode? {
        val key = resolveKey(*aliases) ?: return null
        val o = raw.optJSONObject(key) ?: return null
        return JsonNode(o)
    }

    fun array(vararg aliases: String): List<JsonNode> {
        val key = resolveKey(*aliases) ?: return emptyList()
        val arr = raw.optJSONArray(key) ?: return emptyList()
        return arr.toNodeList()
    }

    fun stringList(vararg aliases: String): List<String> {
        val key = resolveKey(*aliases) ?: return emptyList()
        val arr = raw.optJSONArray(key) ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val v = arr.opt(i)?.toString()?.trim().orEmpty()
                if (v.isNotBlank() && !v.equals("null", ignoreCase = true)) add(v)
            }
        }
    }

    fun allKeys(): List<String> = buildList {
        val iter = raw.keys()
        while (iter.hasNext()) add(iter.next())
    }

    companion object {
        private fun normalizeKey(key: String): String =
            key.lowercase().replace("_", "").replace("-", "").replace(" ", "")
    }
}

fun JSONArray.toNodeList(): List<JsonNode> = buildList {
    for (i in 0 until length()) {
        val obj = optJSONObject(i)
        if (obj != null) add(JsonNode(obj))
    }
}

object FlexibleJson {
    private val defaultArrayKeys = arrayOf("items", "data", "rows", "list", "result", "records", "transactions", "details")
    private val defaultObjectKeys = arrayOf("data", "result", "item", "header", "summary", "user", "settings")

    fun parseRoot(rawBody: String?): Any? {
        if (rawBody.isNullOrBlank()) return null
        return runCatching { JSONTokener(rawBody.trim()).nextValue() }.getOrNull()
    }

    fun extractObject(rawBody: String?, vararg preferredKeys: String): JsonNode? {
        val root = parseRoot(rawBody) as? JSONObject ?: return null
        val rootNode = JsonNode(root)
        for (key in preferredKeys) {
            val nested = rootNode.obj(key)
            if (nested != null) return nested
        }
        // Unwrap { data: { ... } } jika root adalah envelope API standar
        if (root.length() <= 4) {
            for (key in defaultObjectKeys) {
                val nested = rootNode.obj(key)
                if (nested != null) return nested
            }
        }
        return rootNode
    }

    fun extractArray(rawBody: String?, vararg preferredKeys: String): List<JsonNode> {
        return when (val root = parseRoot(rawBody)) {
            is JSONArray -> root.toNodeList()
            is JSONObject -> {
                val rootNode = JsonNode(root)
                val keys = preferredKeys.toList() + defaultArrayKeys
                for (key in keys) {
                    val found = rootNode.array(key)
                    if (found.isNotEmpty()) return found
                }
                // Cek satu level nested misal { data: { items: [...] } }
                for (wrapKey in arrayOf("data", "result", "payload")) {
                    val nested = rootNode.obj(wrapKey) ?: continue
                    for (key in keys) {
                        val found = nested.array(key)
                        if (found.isNotEmpty()) return found
                    }
                }
                emptyList()
            }
            else -> emptyList()
        }
    }

    fun extractErrorMessage(rawError: String?, fallback: String): String {
        if (rawError.isNullOrBlank()) return fallback
        val parsed = parseRoot(rawError)
        if (parsed is JSONObject) {
            val node = JsonNode(parsed)
            val title = node.str("title", default = "")
            val detail = node.str("detail", default = "")
            if (title.isNotBlank() && detail.isNotBlank() && !detail.equals(title, ignoreCase = true)) {
                return "$title: $detail".take(220)
            }
            val nestedErr = node.obj("error") ?: node.obj("meta")
            if (nestedErr != null) {
                val nestedMsg = nestedErr.str("message", "detail", "title", "pesan", "exceptionMessage", default = "")
                if (nestedMsg.isNotBlank()) return nestedMsg.take(220)
            }
            val direct = node.str(
                "message", "error", "detail", "title", "pesan",
                "exceptionMessage", "exception", "innerException",
                default = ""
            )
            if (direct.isNotBlank() && !direct.startsWith("{")) return direct.take(220)
            val errorsObj = node.obj("errors")
            if (errorsObj != null) {
                val firstKey = errorsObj.allKeys().firstOrNull()
                if (firstKey != null) {
                    val firstArr = errorsObj.stringList(firstKey).firstOrNull()
                    if (!firstArr.isNullOrBlank()) return "$firstKey: $firstArr".take(220)
                    val firstStr = errorsObj.str(firstKey, default = "")
                    if (firstStr.isNotBlank()) return "$firstKey: $firstStr".take(220)
                }
            }
            val stackTrace = node.str("stackTrace", default = "")
            if (stackTrace.isNotBlank()) {
                val firstLine = stackTrace.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
                if (firstLine.isNotBlank()) return firstLine.take(220)
            }
        }
        val trimmed = rawError.trim()
        if (trimmed.startsWith("<")) {
            val htmlTitle = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(trimmed)
                ?.groupValues
                ?.getOrNull(1)
                ?.replace(Regex("\\s+"), " ")
                ?.trim()
                .orEmpty()
            return if (htmlTitle.isNotBlank()) "$fallback ($htmlTitle)".take(220) else fallback
        }
        return trimmed.take(220).ifBlank { fallback }
    }

    fun normalizeIsoDate(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("0001-01-01")) return ""
        // Format ISO: 2026-12-21T10:15:00 atau 2026-12-21 10:15:00
        val isoMatch = Regex("^(\\d{4}-\\d{2}-\\d{2})").find(trimmed)
        if (isoMatch != null) return isoMatch.groupValues[1]
        // Format Indonesia dd/MM/yyyy atau dd-MM-yyyy
        val idMatch = Regex("^(\\d{1,2})[/-](\\d{1,2})[/-](\\d{4})").find(trimmed)
        if (idMatch != null) {
            val d = idMatch.groupValues[1].padStart(2, '0')
            val m = idMatch.groupValues[2].padStart(2, '0')
            val y = idMatch.groupValues[3]
            return "$y-$m-$d"
        }
        return ""
    }

    /**
     * Mengonversi tanggal ISO/Indonesia menjadi string ISO-8601 `date-time`
     * sesuai kontrak OpenAPI ASP.NET Core (`yyyy-MM-ddTHH:mm:ss`).
     */
    fun toIsoDateTimeOrNull(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.startsWith("0001-01-01")) return null
        if (Regex("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}(:\\d{2})?").containsMatchIn(trimmed)) {
            return trimmed
        }
        val dateOnly = normalizeIsoDate(trimmed)
        return if (dateOnly.isNotBlank()) "${dateOnly}T00:00:00" else null
    }

    fun normalizeIsoDateTime(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("0001-01-01")) return ""
        val isoDt = Regex("^(\\d{4}-\\d{2}-\\d{2})[T ](\\d{2}):(\\d{2})(?::(\\d{2}))?").find(trimmed)
        if (isoDt != null) {
            val datePart = isoDt.groupValues[1]
            val hh = isoDt.groupValues[2]
            val mm = isoDt.groupValues[3]
            val ss = isoDt.groupValues[4].ifBlank { "00" }
            return "${datePart}T$hh:$mm:$ss"
        }
        val idDt = Regex("^(\\d{1,2})[/-](\\d{1,2})[/-](\\d{4})(?:[T ](\\d{1,2}):(\\d{2})(?::(\\d{2}))?)?").find(trimmed)
        if (idDt != null) {
            val d = idDt.groupValues[1].padStart(2, '0')
            val m = idDt.groupValues[2].padStart(2, '0')
            val y = idDt.groupValues[3]
            val hh = idDt.groupValues[4].takeIf { it.isNotBlank() }?.padStart(2, '0')
            val mm = idDt.groupValues[5].takeIf { it.isNotBlank() }?.padStart(2, '0')
            val ss = idDt.groupValues[6].ifBlank { "00" }.padStart(2, '0')
            return if (hh != null && mm != null) "$y-$m-${d}T$hh:$mm:$ss" else "$y-$m-$d"
        }
        return normalizeIsoDate(trimmed)
    }

    fun nowIsoDateTime(): String {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US)
        return sdf.format(java.util.Date())
    }
}

suspend fun safeJsonCall(block: suspend () -> Response<ResponseBody>): ApiResult<String> =
    withContext(Dispatchers.IO) {
        try {
            val response = block()
            if (response.isSuccessful) {
                val bodyStr = response.body()?.string().orEmpty()
                ApiResult.Success(bodyStr)
            } else {
                val errBody = runCatching { response.errorBody()?.string() }.getOrNull()
                val reqUrl = response.raw().request.url.encodedPath
                val reqMethod = response.raw().request.method
                val fallback = if (response.code() >= 500) {
                    "Permintaan ditolak server (HTTP ${response.code()} pada $reqMethod $reqUrl)."
                } else {
                    "Permintaan ditolak server (HTTP ${response.code()})."
                }
                val msg = FlexibleJson.extractErrorMessage(errBody, fallback)
                if (response.code() == 401) {
                    ApiResult.Unauthorized(msg.ifBlank { "Sesi habis, silakan masuk kembali." })
                } else {
                    ApiResult.HttpError(response.code(), msg)
                }
            }
        } catch (_: UnknownHostException) {
            ApiResult.NetworkError("Server tidak dapat dijangkau. Periksa koneksi internet atau alamat server.")
        } catch (_: SocketTimeoutException) {
            ApiResult.NetworkError("Waktu koneksi ke server habis (timeout).")
        } catch (e: IOException) {
            ApiResult.NetworkError("Gangguan jaringan: ${e.localizedMessage ?: "tidak terhubung"}")
        } catch (e: Exception) {
            ApiResult.NetworkError("Gagal memproses respons server: ${e.localizedMessage ?: "error tidak dikenal"}")
        }
    }

sealed class ConditionalJsonResult {
    data class Modified(val body: String, val etag: String?) : ConditionalJsonResult()
    data object NotModified : ConditionalJsonResult()
    data class Failure(val error: ApiResult<Nothing>) : ConditionalJsonResult()
}

suspend fun safeConditionalJsonCall(
    block: suspend () -> Response<ResponseBody>
): ConditionalJsonResult = withContext(Dispatchers.IO) {
    try {
        val response = block()
        when {
            response.code() == 304 -> ConditionalJsonResult.NotModified
            response.isSuccessful -> {
                val bodyStr = response.body()?.string().orEmpty()
                val etag = response.headers()["ETag"]?.trim()?.takeIf { it.isNotEmpty() }
                ConditionalJsonResult.Modified(body = bodyStr, etag = etag)
            }
            else -> {
                val errBody = runCatching { response.errorBody()?.string() }.getOrNull()
                val reqUrl = response.raw().request.url.encodedPath
                val reqMethod = response.raw().request.method
                val fallback = if (response.code() >= 500) {
                    "Permintaan ditolak server (HTTP ${response.code()} pada $reqMethod $reqUrl)."
                } else {
                    "Permintaan ditolak server (HTTP ${response.code()})."
                }
                val msg = FlexibleJson.extractErrorMessage(errBody, fallback)
                val failure = if (response.code() == 401) {
                    ApiResult.Unauthorized(msg.ifBlank { "Sesi habis, silakan masuk kembali." })
                } else {
                    ApiResult.HttpError(response.code(), msg)
                }
                ConditionalJsonResult.Failure(failure)
            }
        }
    } catch (_: UnknownHostException) {
        ConditionalJsonResult.Failure(ApiResult.NetworkError("Server tidak dapat dijangkau. Periksa koneksi internet atau alamat server."))
    } catch (_: SocketTimeoutException) {
        ConditionalJsonResult.Failure(ApiResult.NetworkError("Waktu koneksi ke server habis (timeout)."))
    } catch (e: IOException) {
        ConditionalJsonResult.Failure(ApiResult.NetworkError("Gangguan jaringan: ${e.localizedMessage ?: "tidak terhubung"}"))
    } catch (e: Exception) {
        ConditionalJsonResult.Failure(ApiResult.NetworkError("Gagal memproses respons server: ${e.localizedMessage ?: "error tidak dikenal"}"))
    }
}

/**
 * Pengelola Idempotency-Key per aksi transaksi agar retry setelah timeout/HTTP 5xx
 * memakai UUID yang sama dalam jendela 15 menit server (mencegah duplikasi di DATA.FDB).
 */
object IdempotencyKeys {
    private val active = java.util.concurrent.ConcurrentHashMap<String, String>()

    fun keyFor(operationScope: String): String =
        active.computeIfAbsent(operationScope) { java.util.UUID.randomUUID().toString() }

    fun clear(operationScope: String) {
        active.remove(operationScope)
    }

    fun clearAll() {
        active.clear()
    }
}

suspend fun safePdfCall(
    targetFile: File,
    block: suspend () -> Response<ResponseBody>
): ApiResult<File> = withContext(Dispatchers.IO) {
    try {
        val response = block()
        if (!response.isSuccessful) {
            val errBody = runCatching { response.errorBody()?.string() }.getOrNull()
            val msg = FlexibleJson.extractErrorMessage(errBody, "Gagal mengunduh PDF (HTTP ${response.code()}).")
            return@withContext if (response.code() == 401) {
                ApiResult.Unauthorized(msg)
            } else {
                ApiResult.HttpError(response.code(), msg)
            }
        }
        val body = response.body() ?: return@withContext ApiResult.NetworkError("Berkas PDF kosong dari server.")
        val bytes = body.bytes()
        // Validasi header PDF (%PDF) agar respons error JSON/HTML tidak salah dianggap PDF
        if (bytes.size < 5 || bytes[0] != '%'.code.toByte() || bytes[1] != 'P'.code.toByte() || bytes[2] != 'D'.code.toByte() || bytes[3] != 'F'.code.toByte()) {
            val asText = runCatching { String(bytes, Charsets.UTF_8) }.getOrNull()
            val msg = FlexibleJson.extractErrorMessage(asText, "Server tidak mengembalikan dokumen PDF yang valid.")
            return@withContext ApiResult.HttpError(response.code(), msg)
        }
        targetFile.parentFile?.mkdirs()
        targetFile.writeBytes(bytes)
        ApiResult.Success(targetFile)
    } catch (_: UnknownHostException) {
        ApiResult.NetworkError("Server PDF tidak dapat dijangkau.")
    } catch (_: SocketTimeoutException) {
        ApiResult.NetworkError("Waktu unduh PDF habis (timeout).")
    } catch (e: IOException) {
        ApiResult.NetworkError("Gagal mengunduh PDF: ${e.localizedMessage ?: "gangguan jaringan"}")
    } catch (e: Exception) {
        ApiResult.NetworkError("Kesalahan unduh PDF: ${e.localizedMessage ?: "error tidak dikenal"}")
    }
}
