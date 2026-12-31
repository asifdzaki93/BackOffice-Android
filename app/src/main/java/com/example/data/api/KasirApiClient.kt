package com.example.data.api

import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Pengelola klien Retrofit & OkHttp dengan:
 * - Dynamic Base URL (berubah langsung saat serverUrl diubah di Login / Pengaturan)
 * - Injeksi JWT Bearer Token otomatis
 * - Deteksi 401 Unauthorized untuk membersihkan sesi dengan aman
 * - Redaksi header Authorization pada log debug
 */
class KasirApiClient(
    defaultBaseUrl: String = DEFAULT_BASE_URL,
    private val onUnauthorized: () -> Unit = {},
    private val extraInterceptor: Interceptor? = null
) {
    private val baseUrlRef = AtomicReference(normalizeBaseUrl(defaultBaseUrl) ?: DEFAULT_BASE_URL)
    private val tokenRef = AtomicReference<String?>(null)

    fun updateBaseUrl(rawUrl: String): String? {
        val normalized = normalizeBaseUrl(rawUrl) ?: return null
        baseUrlRef.set(normalized)
        return normalized
    }

    fun currentBaseUrl(): String = baseUrlRef.get()

    fun updateToken(token: String?) {
        tokenRef.set(token?.trim()?.takeIf { it.isNotEmpty() })
    }

    fun hasToken(): Boolean = !tokenRef.get().isNullOrBlank()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val dynamicBaseUrlInterceptor = Interceptor { chain ->
        val original = chain.request()
        val targetBase: HttpUrl? = baseUrlRef.get().toHttpUrlOrNull()
        if (targetBase == null) {
            chain.proceed(original)
        } else {
            val baseSegments = targetBase.pathSegments.filter { it.isNotBlank() }
            val reqSegments = original.url.pathSegments.filter { it.isNotBlank() }
            val urlBuilder = original.url.newBuilder()
                .scheme(targetBase.scheme)
                .host(targetBase.host)
                .port(targetBase.port)
                .encodedPath("/")
            baseSegments.forEach { urlBuilder.addPathSegment(it) }
            reqSegments.forEach { urlBuilder.addPathSegment(it) }

            val rewritten = original.newBuilder()
                .url(urlBuilder.build())
                .build()
            chain.proceed(rewritten)
        }
    }

    private val authInterceptor = Interceptor { chain ->
        val original = chain.request()
        val path = original.url.encodedPath
        val isPublicEndpoint = path.endsWith("/api/auth/login") || path.endsWith("/api/app/health")
        val token = tokenRef.get()

        val reqBuilder = original.newBuilder()
            .header("Accept", "application/json, application/pdf, */*")
            .header("X-Client-Platform", "Android")
        if (!isPublicEndpoint && !token.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer $token")
        }

        val response = chain.proceed(reqBuilder.build())
        if (response.code == 401 && !isPublicEndpoint && !token.isNullOrBlank()) {
            tokenRef.set(null)
            onUnauthorized()
        }
        response
    }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        redactHeader("Authorization")
        redactHeader("Cookie")
        redactHeader("Set-Cookie")
        level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
    }

    private val lanOnlyCleartextInterceptor = Interceptor { chain ->
        val request = chain.request()
        if (!isCleartextAllowed(request.url)) {
            throw IOException(
                "Koneksi HTTP tanpa enkripsi hanya diizinkan untuk jaringan LAN lokal. Gunakan HTTPS untuk server publik."
            )
        }
        chain.proceed(request)
    }

    private fun buildClient(
        readTimeoutSec: Long,
        writeTimeoutSec: Long = 30
    ): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(dynamicBaseUrlInterceptor)
        .addInterceptor(lanOnlyCleartextInterceptor)
        .addInterceptor(authInterceptor)
        .addInterceptor(loggingInterceptor)
        .apply { if (extraInterceptor != null) addInterceptor(extraInterceptor) }
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(readTimeoutSec, TimeUnit.SECONDS)
        .writeTimeout(writeTimeoutSec, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    val api: KasirApiService by lazy {
        Retrofit.Builder()
            .baseUrl(DEFAULT_BASE_URL)
            .client(buildClient(readTimeoutSec = 30))
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(KasirApiService::class.java)
    }

    val pdfApi: KasirApiService by lazy {
        Retrofit.Builder()
            .baseUrl(DEFAULT_BASE_URL)
            .client(buildClient(readTimeoutSec = 60))
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(KasirApiService::class.java)
    }

    val excelApi: KasirApiService by lazy {
        Retrofit.Builder()
            .baseUrl(DEFAULT_BASE_URL)
            .client(buildClient(readTimeoutSec = 120, writeTimeoutSec = 120))
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(KasirApiService::class.java)
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://kasir.sarungtambalan.my.id/"

        /**
         * Memvalidasi & menormalkan URL server:
         * - Hanya menerima skema https:// atau http:// dengan host valid
         * - Menghapus akhiran /swagger/... atau /api jika pengguna tidak sengaja menyalin URL Swagger
         */
        /**
         * Memeriksa apakah host termasuk jaringan privat LAN (RFC1918), loopback,
         * emulator Android, atau domain mDNS `.local`. IP publik tidak dianggap lokal.
         */
        fun isPrivateLanHost(rawHost: String): Boolean {
            val host = rawHost.trim().lowercase().trim('[', ']')
            if (host.isEmpty()) return false
            if (host == "localhost" || host == "127.0.0.1" || host == "::1" || host == "10.0.2.2" || host == "10.0.3.2") {
                return true
            }
            if (host.endsWith(".local") || host.endsWith(".lan")) return true
            val ipv4Regex = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")
            val match = ipv4Regex.matchEntire(host) ?: return false
            val octets = match.groupValues.drop(1).map { it.toIntOrNull() ?: return false }
            if (octets.any { it !in 0..255 }) return false
            val (a, b) = octets
            return when {
                a == 10 -> true
                a == 127 -> true
                a == 192 && b == 168 -> true
                a == 172 && b in 16..31 -> true
                a == 169 && b == 254 -> true
                else -> false
            }
        }

        fun isCleartextAllowed(url: HttpUrl): Boolean {
            return if (url.scheme.equals("https", ignoreCase = true)) {
                true
            } else {
                isPrivateLanHost(url.host)
            }
        }

        fun isLikelyLocalAddress(rawWithoutScheme: String): Boolean {
            val authority = rawWithoutScheme
                .substringBefore("/")
                .substringBefore("?")
                .substringBefore("#")
                .trim()
                .lowercase()
            if (authority.isEmpty()) return false
            val host = if (authority.startsWith("[")) {
                authority.substringAfter("[").substringBefore("]")
            } else {
                authority.substringBefore(":").trim()
            }
            return isPrivateLanHost(host)
        }

        fun normalizeBaseUrl(raw: String): String? {
            var trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
                val scheme = if (isLikelyLocalAddress(trimmed)) "http" else "https"
                trimmed = "$scheme://$trimmed"
            }
            val parsed = trimmed.toHttpUrlOrNull() ?: return null
            val scheme = parsed.scheme.lowercase()
            if (scheme != "https" && scheme != "http") return null
            if (parsed.host.isBlank()) return null

            val cleanSegments = parsed.pathSegments
                .filter { it.isNotBlank() }
                .takeWhile { !it.equals("swagger", ignoreCase = true) && !it.equals("api", ignoreCase = true) }

            val rebuilt = parsed.newBuilder()
                .encodedPath("/")
                .query(null)
                .fragment(null)
            cleanSegments.forEach { rebuilt.addPathSegment(it) }
            val result = rebuilt.build().toString()
            return if (result.endsWith("/")) result else "$result/"
        }
    }
}
