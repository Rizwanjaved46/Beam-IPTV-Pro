package com.example.data.network

import com.example.data.local.UserAgentPreset
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.URL
import java.util.concurrent.TimeUnit

/**
 * Strict native IPTV networking client:
 * - Direct OkHttp connection for both http:// and https:// IPTV servers (no WebView routing)
 * - IPv4-first DNS resolution to avoid broken IPv6 stalls on IPTV edges
 * - HTTP/1.1 forced for streaming to prevent HTTP/2 405 / framing failures on Xtream panels
 * - Zero idle connection pooling on streamClient so max_connections: 1 servers release slots immediately
 * - Dynamic player-style User-Agent persisted across restarts (respects explicit per-request override)
 */
class IptvHttp(initialUserAgent: UserAgentPreset = UserAgentPreset.IPTV_SMARTERS) {
    @Volatile
    var currentUserAgent: String = initialUserAgent.headerValue

    private val ipv4FirstDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val all = Dns.SYSTEM.lookup(hostname)
            val v4 = all.filterIsInstance<Inet4Address>()
            return if (v4.isNotEmpty()) {
                val others = all.filterNot { it is Inet4Address }
                v4 + others
            } else {
                all
            }
        }
    }

    private val apiHeaderInterceptor = Interceptor { chain ->
        val original = chain.request()
        val updated = original.newBuilder()
            .header("User-Agent", currentUserAgent)
            .header("Accept", "*/*")
            .build()
        chain.proceed(updated)
    }

    private val streamHeaderInterceptor = Interceptor { chain ->
        val original = chain.request()
        val builder = original.newBuilder()
        if (original.header("User-Agent") == null) {
            builder.header("User-Agent", currentUserAgent)
        }
        if (original.header("Accept-Encoding") == null) {
            builder.header("Accept-Encoding", "identity")
        }
        if (original.header("Accept") == null) {
            builder.header("Accept", "*/*")
        }
        chain.proceed(builder.build())
    }

    val client: OkHttpClient = OkHttpClient.Builder()
        .dns(ipv4FirstDns)
        .addInterceptor(apiHeaderInterceptor)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    /**
     * Dedicated streaming client for Media3 ExoPlayer (Live TV MPEG-TS):
     * Uses HTTP/1.1 exclusively (many Xtream / XUI.ONE nginx proxies return HTTP 405
     * or corrupt live MPEG-TS framing over HTTP/2), identity encoding, and zero idle
     * connection retention so closing a stream frees the TCP slot right away.
     */
    val streamClient: OkHttpClient = OkHttpClient.Builder()
        .dns(ipv4FirstDns)
        .protocols(listOf(Protocol.HTTP_1_1))
        .connectionPool(ConnectionPool(0, 1, TimeUnit.MILLISECONDS))
        .addInterceptor(streamHeaderInterceptor)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    /**
     * Pooled streaming client for Movies/Series/Catch-Up (VOD):
     * Allows HTTP/2 + HTTP/1.1 and keeps sockets warm for smooth range seeking and faster starts.
     */
    val vodClient: OkHttpClient = OkHttpClient.Builder()
        .dns(ipv4FirstDns)
        .addInterceptor(streamHeaderInterceptor)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    /**
     * Fast short-timeout probe client so dead URLs/UAs fail rapidly instead of stalling playback.
     */
    private val probeClient: OkHttpClient = streamClient.newBuilder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    /**
     * Cancels in-flight streaming requests and evicts idle sockets so max_connections: 1
     * IPTV servers immediately release the previous channel slot.
     */
    fun cancelStreamCalls() {
        streamClient.dispatcher.cancelAll()
        streamClient.connectionPool.evictAll()
        probeClient.dispatcher.cancelAll()
        vodClient.dispatcher.cancelAll()
    }

    data class StreamProbeResult(
        val httpCode: Int,
        val contentType: String,
        val contentLength: String,
        val serverHeader: String,
        val redirected: Boolean,
        val userAgentUsed: String,
        val usedPlatformHttp: Boolean,
        val firstBytes: ByteArray,
        val previewText: String
    ) {
        val looksLikeHls: Boolean
            get() = previewText.trimStart().startsWith("#EXTM3U", ignoreCase = true) ||
                contentType.contains("mpegurl", ignoreCase = true)

        val looksLikeMpegTs: Boolean
            get() = (contentType.contains("mp2t", ignoreCase = true) && firstBytes.isNotEmpty()) ||
                hasMpegTsSync(firstBytes, firstBytes.size)

        val looksLikeTextOrHtml: Boolean
            get() = contentType.contains("text/", ignoreCase = true) ||
                contentType.contains("json", ignoreCase = true) ||
                previewText.trimStart().startsWith("<", ignoreCase = true) ||
                previewText.trimStart().startsWith("{", ignoreCase = true)
    }

    fun probeStream(url: String, userAgentOverride: String? = null): StreamProbeResult? = runCatching {
        val ua = userAgentOverride ?: currentUserAgent
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", ua)
            .header("Accept-Encoding", "identity")
            .header("Accept", "*/*")
            .header("Connection", "close")
            .get()
            .build()
        probeClient.newCall(req).execute().use { res ->
            val ct = res.header("Content-Type").orEmpty()
            val cl = res.header("Content-Length").orEmpty()
            val srv = res.header("Server").orEmpty()
            val body = res.body
            val origHost = req.url.host
            val finalHost = res.request.url.host
            val isRedirected = !origHost.equals(finalHost, ignoreCase = true) ||
                res.priorResponse != null
            val maxRead = if (res.isSuccessful) 4096 else 256
            val bytes = ByteArray(maxRead)
            var total = 0
            if (body != null) {
                val stream = body.byteStream()
                while (total < bytes.size) {
                    val read = stream.read(bytes, total, bytes.size - total)
                    if (read <= 0) break
                    total += read
                    if (total >= 377 && hasMpegTsSync(bytes, total)) break
                    if (total >= 64) {
                        val prefix = runCatching {
                            String(bytes, 0, minOf(total, 128), Charsets.UTF_8).trimStart()
                        }.getOrDefault("")
                        val isKnownNonBinary = prefix.startsWith("#EXTM3U", ignoreCase = true) ||
                            prefix.startsWith("<") ||
                            prefix.startsWith("{") ||
                            ct.contains("text/", ignoreCase = true) ||
                            ct.contains("json", ignoreCase = true) ||
                            ct.contains("mpegurl", ignoreCase = true)
                        if (isKnownNonBinary) break
                    }
                }
            }
            val sliced = bytes.copyOf(total)
            val text = runCatching { String(sliced, Charsets.UTF_8) }.getOrDefault("")
            StreamProbeResult(
                httpCode = res.code,
                contentType = ct,
                contentLength = cl,
                serverHeader = srv,
                redirected = isRedirected,
                userAgentUsed = ua,
                usedPlatformHttp = false,
                firstBytes = sliced,
                previewText = text
            )
        }
    }.getOrNull()

    /**
     * Fallback probe using Android's platform HttpURLConnection for IPTV edges that
     * fingerprint OkHttp and return empty HTTP 200 responses.
     */
    fun probeStreamWithPlatformHttp(url: String, userAgent: String): StreamProbeResult? = runCatching {
        var currentUrl = url
        var redirected = false
        var conn: HttpURLConnection? = null
        try {
            for (hop in 0..5) {
                val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 6_000
                    readTimeout = 6_000
                    setRequestProperty("User-Agent", userAgent)
                    setRequestProperty("Accept", "*/*")
                    setRequestProperty("Accept-Encoding", "identity")
                    setRequestProperty("Connection", "close")
                }
                val code = c.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = c.getHeaderField("Location")
                    c.disconnect()
                    if (loc.isNullOrBlank()) break
                    currentUrl = URL(URL(currentUrl), loc).toString()
                    redirected = true
                    continue
                }
                conn = c
                break
            }
            val active = conn ?: return null
            val code = active.responseCode
            val ct = active.contentType.orEmpty()
            val cl = active.getHeaderField("Content-Length").orEmpty()
            val srv = active.getHeaderField("Server").orEmpty()
            val stream = if (code in 200..299) active.inputStream else active.errorStream
            val maxRead = if (code in 200..299) 4096 else 256
            val bytes = ByteArray(maxRead)
            var total = 0
            if (stream != null) {
                stream.use { s ->
                    while (total < bytes.size) {
                        val read = s.read(bytes, total, bytes.size - total)
                        if (read <= 0) break
                        total += read
                        if (total >= 377 && hasMpegTsSync(bytes, total)) break
                    }
                }
            }
            val sliced = bytes.copyOf(total)
            val text = runCatching { String(sliced, Charsets.UTF_8) }.getOrDefault("")
            StreamProbeResult(
                httpCode = code,
                contentType = ct,
                contentLength = cl,
                serverHeader = srv,
                redirected = redirected,
                userAgentUsed = userAgent,
                usedPlatformHttp = true,
                firstBytes = sliced,
                previewText = text
            )
        } finally {
            conn?.disconnect()
        }
    }.getOrNull()

    fun getString(url: String): String {
        val request = Request.Builder().url(url).get().build()
        val response: Response = client.newCall(request).execute()
        return response.use { res ->
            if (!res.isSuccessful) {
                throw IOException("HTTP ${res.code}: ${res.message.ifBlank { "Server error" }}")
            }
            res.body?.string().orEmpty()
        }
    }

    companion object {
        internal fun hasMpegTsSync(bytes: ByteArray, length: Int): Boolean {
            val limit = length - 376
            if (limit <= 0) return false
            for (i in 0 until limit) {
                if (bytes[i] == 0x47.toByte() &&
                    bytes[i + 188] == 0x47.toByte() &&
                    bytes[i + 376] == 0x47.toByte()
                ) return true
            }
            return false
        }
    }
}
