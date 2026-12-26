package com.example.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

enum class ServerHealthStatus {
    CHECKING,
    ONLINE,
    OFFLINE
}

data class DiscoveredServer(
    val baseUrl: String,
    val host: String,
    val latencyMs: Long,
    val label: String = "Kasir API"
)

data class ServerHealthResult(
    val isOnline: Boolean,
    val normalizedUrl: String,
    val latencyMs: Long = 0L,
    val label: String = "",
    val errorMessage: String? = null
)

sealed class LanScanEvent {
    data class Progress(val scanned: Int, val total: Int) : LanScanEvent()
    data class Found(val server: DiscoveredServer) : LanScanEvent()
    data class Completed(val foundCount: Int, val errorMessage: String? = null) : LanScanEvent()
}

/**
 * Pemindai server Kasir API pada jaringan lokal (default port 5050) dan penguji
 * kesehatan terisolasi via `GET /api/app/health` (tanpa mengubah base URL aktif
 * sebelum verifikasi berhasil).
 */
object LanServerScanner {
    const val DEFAULT_LAN_PORT = 5050
    private const val HEALTH_PATH = "api/app/health"
    private const val TCP_TIMEOUT_MS = 260
    private const val MAX_CONCURRENT_PROBES = 28

    private val probeClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(1500, TimeUnit.MILLISECONDS)
            .readTimeout(2000, TimeUnit.MILLISECONDS)
            .writeTimeout(1500, TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .retryOnConnectionFailure(false)
            .build()
    }

    private val verifyClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4000, TimeUnit.MILLISECONDS)
            .readTimeout(5000, TimeUnit.MILLISECONDS)
            .writeTimeout(4000, TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .retryOnConnectionFailure(false)
            .build()
    }

    /**
     * Mengembalikan daftar prefix subnet IPv4 `/24` aktif (contoh: `192.168.1.`),
     * diprioritaskan pada rentang privat LAN tanpa memerlukan izin lokasi.
     */
    fun detectLocalIpv4Subnets(): List<String> {
        val prefixes = LinkedHashSet<String>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                val addresses = iface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val addr = addresses.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        val parts = ip.split(".")
                        if (parts.size == 4) {
                            prefixes.add("${parts[0]}.${parts[1]}.${parts[2]}.")
                        }
                    }
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return prefixes.sortedBy { prefix ->
            when {
                prefix.startsWith("192.168.") -> 0
                prefix.startsWith("10.") -> 1
                prefix.startsWith("172.") -> 2
                else -> 3
            }
        }
    }

    suspend fun checkServerHealth(
        rawUrl: String,
        useFastProbeTimeout: Boolean = false
    ): ServerHealthResult = withContext(Dispatchers.IO) {
        val normalized = KasirApiClient.normalizeBaseUrl(rawUrl)
            ?: return@withContext ServerHealthResult(
                isOnline = false,
                normalizedUrl = rawUrl.trim(),
                errorMessage = "Format alamat server tidak valid."
            )

        val parsedUrl = normalized.toHttpUrlOrNull()
        if (parsedUrl == null || !KasirApiClient.isCleartextAllowed(parsedUrl)) {
            return@withContext ServerHealthResult(
                isOnline = false,
                normalizedUrl = normalized,
                errorMessage = "Koneksi HTTP hanya diizinkan untuk jaringan LAN lokal. Gunakan HTTPS untuk server publik."
            )
        }

        val client = if (useFastProbeTimeout) probeClient else verifyClient
        val url = "${normalized}$HEALTH_PATH"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json, text/plain, */*")
            .get()
            .build()

        val startNs = System.nanoTime()
        try {
            client.newCall(request).execute().use { response ->
                val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                val body = response.body?.string().orEmpty()
                val contentType = response.header("Content-Type")
                if (!response.isSuccessful) {
                    return@withContext ServerHealthResult(
                        isOnline = false,
                        normalizedUrl = normalized,
                        latencyMs = latencyMs,
                        errorMessage = "Server merespons HTTP ${response.code} pada /api/app/health."
                    )
                }
                if (!isKasirHealthResponse(response.code, contentType, body)) {
                    return@withContext ServerHealthResult(
                        isOnline = false,
                        normalizedUrl = normalized,
                        latencyMs = latencyMs,
                        errorMessage = "Alamat merespons, tetapi bukan layanan Kasir API."
                    )
                }
                ServerHealthResult(
                    isOnline = true,
                    normalizedUrl = normalized,
                    latencyMs = latencyMs,
                    label = parseHealthLabel(body)
                )
            }
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            ServerHealthResult(
                isOnline = false,
                normalizedUrl = normalized,
                errorMessage = when {
                    e.message?.contains("timeout", ignoreCase = true) == true ->
                        "Waktu koneksi habis saat memeriksa /api/app/health."
                    e.message?.contains("refused", ignoreCase = true) == true ->
                        "Koneksi ditolak. Pastikan server API aktif."
                    else ->
                        "Tidak dapat terhubung ke server."
                }
            )
        }
    }

    internal fun isKasirHealthResponse(
        httpCode: Int,
        contentType: String?,
        body: String
    ): Boolean {
        if (httpCode !in 200..299) return false
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.startsWith("<!DOCTYPE", ignoreCase = true) ||
            trimmed.startsWith("<html", ignoreCase = true)
        ) {
            return false
        }
        val lowerType = contentType.orEmpty().lowercase()
        if (trimmed.startsWith("{")) {
            return try {
                val obj = JSONObject(trimmed)
                val keys = obj.keys().asSequence().map { it.lowercase() }.toSet()
                if (keys.isEmpty()) {
                    false
                } else {
                    val knownKeys = setOf(
                        "ok", "status", "healthy", "service", "app", "name",
                        "version", "database", "db", "firebird", "uptime", "timestamp", "data"
                    )
                    keys.any { it in knownKeys } || lowerType.contains("json")
                }
            } catch (_: Exception) {
                false
            }
        }
        return trimmed.equals("ok", ignoreCase = true) ||
            trimmed.contains("healthy", ignoreCase = true) ||
            trimmed.contains("kasir", ignoreCase = true)
    }

    internal fun parseHealthLabel(body: String): String {
        val trimmed = body.trim()
        if (!trimmed.startsWith("{")) return "Kasir API"
        return try {
            val obj = JSONObject(trimmed)
            val dataObj = obj.optJSONObject("data") ?: obj
            val serviceName = listOf(
                dataObj.optString("service"),
                dataObj.optString("app"),
                dataObj.optString("name"),
                obj.optString("service"),
                obj.optString("app")
            ).firstOrNull { it.isNotBlank() && !it.equals("null", true) }.orEmpty()
            val version = listOf(
                dataObj.optString("version"),
                obj.optString("version")
            ).firstOrNull { it.isNotBlank() && !it.equals("null", true) }.orEmpty()

            when {
                serviceName.isNotBlank() && version.isNotBlank() -> "$serviceName • v${version.removePrefix("v")}"
                serviceName.isNotBlank() -> serviceName
                version.isNotBlank() -> "Kasir API • v${version.removePrefix("v")}"
                else -> "Kasir API"
            }
        } catch (_: Exception) {
            "Kasir API"
        }
    }

    fun scanLan(
        port: Int = DEFAULT_LAN_PORT,
        prefixesOverride: List<String>? = null
    ): Flow<LanScanEvent> = channelFlow {
        val subnets = prefixesOverride ?: detectLocalIpv4Subnets()
        if (subnets.isEmpty()) {
            send(
                LanScanEvent.Completed(
                    foundCount = 0,
                    errorMessage = "Tidak terhubung ke jaringan Wi-Fi atau LAN lokal."
                )
            )
            return@channelFlow
        }

        val candidates = ArrayList<String>(subnets.size * 254)
        subnets.forEach { prefix ->
            for (hostOctet in 1..254) {
                candidates.add("$prefix$hostOctet")
            }
        }

        val total = candidates.size
        val scanned = AtomicInteger(0)
        val foundCount = AtomicInteger(0)
        val semaphore = Semaphore(MAX_CONCURRENT_PROBES)

        coroutineScope {
            val jobs = candidates.map { ip ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        currentCoroutineContext().ensureActive()
                        if (isTcpPortOpen(ip, port, TCP_TIMEOUT_MS)) {
                            val candidateUrl = "http://$ip:$port/"
                            val health = checkServerHealth(candidateUrl, useFastProbeTimeout = true)
                            if (health.isOnline) {
                                foundCount.incrementAndGet()
                                send(
                                    LanScanEvent.Found(
                                        DiscoveredServer(
                                            baseUrl = health.normalizedUrl,
                                            host = "$ip:$port",
                                            latencyMs = health.latencyMs,
                                            label = health.label.ifBlank { "Kasir API" }
                                        )
                                    )
                                )
                            }
                        }
                        val done = scanned.incrementAndGet()
                        if (done == total || done % 10 == 0) {
                            send(LanScanEvent.Progress(done, total))
                        }
                    }
                }
            }
            jobs.awaitAll()
        }

        send(LanScanEvent.Progress(total, total))
        send(LanScanEvent.Completed(foundCount = foundCount.get()))
    }.flowOn(Dispatchers.IO)

    private fun isTcpPortOpen(host: String, port: Int, timeoutMs: Int): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                true
            }
        } catch (_: Exception) {
            false
        }
    }
}
