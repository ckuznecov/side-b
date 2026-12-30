package app.sideb.player.data

import android.os.SystemClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object SideBNetwork {

    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private const val DOH_TTL_MS = 10 * 60 * 1000L

    private data class CachedDohEntry(
        val addresses: List<InetAddress>,
        val expiresAtElapsedMs: Long
    )

    private val dohCache = ConcurrentHashMap<String, CachedDohEntry>()

    private val inMemoryCookieJar: CookieJar = object : CookieJar {
        private val store = ConcurrentHashMap<String, List<Cookie>>()

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            if (cookies.isEmpty()) return
            val host = url.host.lowercase(Locale.ROOT)
            val now = System.currentTimeMillis()
            val existing = store[host].orEmpty().filter { it.expiresAt >= now }
            val merged = LinkedHashMap<String, Cookie>()
            existing.forEach { merged["${it.name}|${it.path}"] = it }
            cookies.forEach { cookie ->
                val key = "${cookie.name}|${cookie.path}"
                if (cookie.expiresAt < now) {
                    merged.remove(key)
                } else {
                    merged[key] = cookie
                }
            }
            if (merged.isEmpty()) {
                store.remove(host)
            } else {
                store[host] = merged.values.toList()
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val host = url.host.lowercase(Locale.ROOT)
            val now = System.currentTimeMillis()
            val stored = store[host].orEmpty()
            if (stored.isEmpty()) return emptyList()

            val alive = stored.filter { it.expiresAt >= now }
            if (alive.isEmpty()) {
                store.remove(host)
                return emptyList()
            }
            if (alive.size != stored.size) {
                store[host] = alive
            }
            return alive.filter { it.matches(url) }
        }
    }

    private val smartDns: Dns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val key = hostname.lowercase(Locale.ROOT)
            val now = SystemClock.elapsedRealtime()
            val cachedDoh = dohCache[key]
                ?.takeIf { it.expiresAtElapsedMs > now }
                ?.addresses
                .orEmpty()

            val systemAddresses = runCatching { Dns.SYSTEM.lookup(hostname) }.getOrNull().orEmpty()
            val systemIpv4 = systemAddresses.filterIsInstance<Inet4Address>()
            val systemIpv6 = systemAddresses.filterIsInstance<Inet6Address>()
            val systemOther = systemAddresses.filter { it !is Inet4Address && it !is Inet6Address }

            // Приоритет: свежий DoH IPv4 (если был таймаут) -> системный IPv4 -> IPv6
            val combined = LinkedHashMap<String, InetAddress>()
            cachedDoh.forEach { addr ->
                addr.hostAddress?.let { combined.putIfAbsent(it, addr) }
            }
            systemIpv4.forEach { addr ->
                addr.hostAddress?.let { combined.putIfAbsent(it, addr) }
            }
            systemOther.forEach { addr ->
                addr.hostAddress?.let { combined.putIfAbsent(it, addr) }
            }
            systemIpv6.forEach { addr ->
                addr.hostAddress?.let { combined.putIfAbsent(it, addr) }
            }

            if (combined.isEmpty()) {
                throw UnknownHostException("Не удалось разрешить адрес $hostname")
            }
            return combined.values.toList()
        }
    }

    private val dohBootstrapDns: Dns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val literals = when (hostname.lowercase(Locale.ROOT)) {
                "dns.google" -> listOf("8.8.8.8", "8.8.4.4")
                "cloudflare-dns.com" -> listOf("1.1.1.1", "1.0.0.1")
                else -> emptyList()
            }
            if (literals.isNotEmpty()) {
                return literals.mapNotNull { ip ->
                    runCatching { InetAddress.getByName(ip) }.getOrNull()
                }
            }
            return Dns.SYSTEM.lookup(hostname).sortedBy { if (it is Inet4Address) 0 else 1 }
        }
    }

    private val dohClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(dohBootstrapDns)
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .callTimeout(6, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(smartDns)
            .protocols(listOf(Protocol.HTTP_1_1))
            .cookieJar(inMemoryCookieJar)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    val streamingClient: OkHttpClient by lazy {
        client.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    val imageClient: OkHttpClient by lazy {
        client.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", USER_AGENT)
                    .build()
                chain.proceed(request)
            }
            .build()
    }

    suspend fun executeWithDohFallback(
        request: Request,
        httpClient: OkHttpClient = client
    ): Response {
        currentCoroutineContext().ensureActive()
        return try {
            httpClient.newCall(request).awaitResponse()
        } catch (e: CancellationException) {
            throw e
        } catch (firstError: IOException) {
            if (!shouldTryDohRetry(firstError)) {
                throw firstError
            }

            currentCoroutineContext().ensureActive()
            val refreshed = withContext(Dispatchers.IO) {
                tryRefreshDohForHost(request.url.host)
            }
            if (!refreshed) {
                throw firstError
            }

            currentCoroutineContext().ensureActive()
            httpClient.newCall(request).awaitResponse()
        }
    }

    fun executeWithDohFallbackBlocking(
        request: Request,
        httpClient: OkHttpClient = streamingClient
    ): Response {
        return try {
            httpClient.newCall(request).execute()
        } catch (firstError: IOException) {
            if (shouldTryDohRetry(firstError) && tryRefreshDohForHost(request.url.host)) {
                httpClient.newCall(request).execute()
            } else {
                throw firstError
            }
        }
    }

    fun tryRefreshDohForHost(hostname: String): Boolean {
        val cleanHost = hostname.trim().lowercase(Locale.ROOT)
        if (cleanHost.isEmpty() || isIpLiteral(cleanHost)) return false

        val endpoints = listOf(
            "https://dns.google/resolve",
            "https://cloudflare-dns.com/dns-query"
        )

        for (endpoint in endpoints) {
            val resolved = queryDohIpv4(endpoint, cleanHost)
            if (resolved.isNotEmpty()) {
                dohCache[cleanHost] = CachedDohEntry(
                    addresses = resolved,
                    expiresAtElapsedMs = SystemClock.elapsedRealtime() + DOH_TTL_MS
                )
                return true
            }
        }
        return false
    }

    private suspend fun Call.awaitResponse(): Response {
        val delivered = AtomicReference<Response?>(null)
        return try {
            suspendCancellableCoroutine { continuation ->
                val settled = AtomicBoolean(false)
                continuation.invokeOnCancellation {
                    cancel()
                    delivered.getAndSet(null)?.let { runCatching { it.close() } }
                }
                enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (settled.compareAndSet(false, true) && continuation.isActive) {
                            continuation.resumeWithException(e)
                        }
                    }

                    override fun onResponse(call: Call, response: Response) {
                        if (settled.compareAndSet(false, true) && continuation.isActive) {
                            delivered.set(response)
                            continuation.resume(response)
                        } else {
                            response.close()
                        }
                    }
                })
            }.also {
                delivered.set(null)
            }
        } catch (e: CancellationException) {
            delivered.getAndSet(null)?.let { runCatching { it.close() } }
            throw e
        }
    }

    private fun shouldTryDohRetry(error: IOException): Boolean {
        return error is SocketTimeoutException ||
            error is UnknownHostException ||
            error is ConnectException ||
            error is SSLException
    }

    private fun queryDohIpv4(endpoint: String, hostname: String): List<InetAddress> {
        return runCatching {
            val url = endpoint.toHttpUrl().newBuilder()
                .addQueryParameter("name", hostname)
                .addQueryParameter("type", "A")
                .build()

            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/dns-json")
                .header("User-Agent", USER_AGENT)
                .build()

            dohClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return emptyList()

                val root = JSONObject(body)
                val answers = root.optJSONArray("Answer") ?: return emptyList()
                val result = ArrayList<InetAddress>(answers.length())
                for (i in 0 until answers.length()) {
                    val item = answers.optJSONObject(i) ?: continue
                    if (item.optInt("type", -1) != 1) continue
                    val ip = item.optString("data").trim()
                    if (!isIpv4Literal(ip)) continue
                    val addr = runCatching { InetAddress.getByName(ip) }.getOrNull()
                    if (addr is Inet4Address) {
                        result.add(addr)
                    }
                }
                result
            }
        }.getOrDefault(emptyList())
    }

    private fun isIpLiteral(host: String): Boolean {
        return isIpv4Literal(host) || host.contains(':')
    }

    private fun isIpv4Literal(text: String): Boolean {
        val parts = text.split('.')
        if (parts.size != 4) return false
        return parts.all { part ->
            val num = part.toIntOrNull()
            num != null && num in 0..255
        }
    }
}
