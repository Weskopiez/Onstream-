package com.yourpackage.network

import android.app.Activity
import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebSettings
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import kotlinx.coroutines.runBlocking
import okhttp3.Cache
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.lang.ref.WeakReference
import java.net.InetAddress
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object NetworkClient {

    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 13; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    @Volatile
    var appContext: Context? = null
        private set

    @Volatile
    private var foregroundActivityRef: WeakReference<Activity>? = null

    @Volatile
    var runtimeUserAgent: String = USER_AGENT
        private set

    @Volatile
    private var runtimeUserAgentResolved = false

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
    }

    /**
     * Lazily resolves the system WebView User-Agent only when a WebView is actually needed,
     * avoiding Chromium startup work and emulator seed logs during app launch.
     */
    fun ensureRuntimeUserAgent(): String {
        if (!runtimeUserAgentResolved) {
            val ctx = appContext
            if (ctx != null) {
                runtimeUserAgentResolved = true
                val detected = runCatching {
                    WebSettings.getDefaultUserAgent(ctx)
                        .replace("; wv)", ")")
                        .replace("; wv;", ";")
                        .trim()
                }.getOrNull()
                if (!detected.isNullOrBlank()) {
                    runtimeUserAgent = detected
                }
            }
        }
        return runtimeUserAgent
    }

    fun updateForegroundActivity(activity: Activity) {
        foregroundActivityRef = WeakReference(activity)
    }

    fun clearForegroundActivityIfMatches(activity: Activity) {
        val current = foregroundActivityRef?.get()
        if (current === activity) {
            foregroundActivityRef = null
        }
    }

    fun currentActivity(): Activity? {
        val act = foregroundActivityRef?.get() ?: return null
        return if (act.isFinishing || act.isDestroyed) null else act
    }

    private data class CachedManifest(
        val body: String,
        val contentType: String,
        val cachedAtMs: Long
    )

    private const val MANIFEST_CACHE_TTL_MS = 60_000L
    private val verifiedManifestCache = ConcurrentHashMap<String, CachedManifest>()

    fun cacheVerifiedManifest(url: String, rawBody: String, finalUrl: String = url) {
        val trimmed = rawBody.trimStart()
        val isHls = trimmed.startsWith("#EXTM3U")
        val isDash = trimmed.startsWith("<MPD", ignoreCase = true)
        if (!isHls && !isDash) return

        val bodyToStore = if (isHls) absolutizeM3u8Urls(rawBody, finalUrl) else rawBody
        val ct = if (isHls) "application/vnd.apple.mpegurl; charset=utf-8" else "application/dash+xml; charset=utf-8"
        verifiedManifestCache[url] = CachedManifest(
            body = bodyToStore,
            contentType = ct,
            cachedAtMs = System.currentTimeMillis()
        )
    }

    fun getCachedManifestBody(url: String): String? {
        return getFreshCachedManifest(url)?.body
    }

    private fun getFreshCachedManifest(url: String): CachedManifest? {
        val entry = verifiedManifestCache[url] ?: return null
        if (System.currentTimeMillis() - entry.cachedAtMs > MANIFEST_CACHE_TTL_MS) {
            verifiedManifestCache.remove(url)
            return null
        }
        return entry
    }

    val gson: Gson by lazy {
        GsonBuilder()
            .setLenient()
            .create()
    }

    val cookieJar: CookieJar = object : CookieJar {
        private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            if (cookies.isEmpty()) return
            val key = url.host.lowercase()
            val now = System.currentTimeMillis()
            val list = store.getOrPut(key) { mutableListOf() }
            synchronized(list) {
                cookies.forEach { incoming ->
                    list.removeAll {
                        it.name == incoming.name &&
                            it.domain == incoming.domain &&
                            it.path == incoming.path
                    }
                    if (incoming.expiresAt > now) {
                        list.add(incoming)
                    }
                }
                list.removeAll { it.expiresAt <= now }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val now = System.currentTimeMillis()
            val matched = mutableListOf<Cookie>()
            store.values.forEach { list ->
                synchronized(list) {
                    list.removeAll { it.expiresAt <= now }
                    list.forEach { cookie ->
                        if (cookie.matches(url)) {
                            matched.add(cookie)
                        }
                    }
                }
            }
            return matched
        }
    }

    fun importCookiesFromWebView(rawUrl: String) {
        val httpUrl = rawUrl.toHttpUrlOrNull() ?: return
        val host = httpUrl.host.lowercase()
        val hostParts = host.split('.').filter { it.isNotBlank() }
        val apexHost = if (hostParts.size >= 3) {
            hostParts.takeLast(2).joinToString(".")
        } else {
            null
        }
        val originUrl = "${httpUrl.scheme}://$host/".toHttpUrlOrNull()
        val apexOriginUrl = apexHost?.let { "${httpUrl.scheme}://$it/".toHttpUrlOrNull() }
        val urlsToCheck = listOfNotNull(
            rawUrl,
            originUrl?.toString(),
            apexOriginUrl?.toString()
        ).distinct()

        for (target in urlsToCheck) {
            val parsedTarget = target.toHttpUrlOrNull() ?: continue
            val rawCookieHeader = runCatching {
                CookieManager.getInstance().getCookie(target)
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: continue

            val cookieDomain = apexHost?.takeIf { target == apexOriginUrl?.toString() } ?: parsedTarget.host
            val parsedCookies = rawCookieHeader.split(";")
                .mapNotNull { part ->
                    val trimmed = part.trim()
                    val eqIdx = trimmed.indexOf('=')
                    if (eqIdx <= 0) return@mapNotNull null
                    val name = trimmed.substring(0, eqIdx).trim()
                    val value = trimmed.substring(eqIdx + 1).trim()
                    if (name.isBlank()) return@mapNotNull null
                    Cookie.Builder()
                        .name(name)
                        .value(value)
                        .domain(cookieDomain)
                        .path("/")
                        .apply { if (parsedTarget.isHttps) secure() }
                        .build()
                }
            if (parsedCookies.isNotEmpty()) {
                cookieJar.saveFromResponse(parsedTarget, parsedCookies)
            }
        }
    }

    private val cloudflareDohDns: Dns = object : Dns {
        private val cache = ConcurrentHashMap<String, Pair<Long, List<InetAddress>>>()
        private val ttlMs = 5 * 60 * 1000L

        private val bootstrapClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(4, TimeUnit.SECONDS)
                .build()
        }

        override fun lookup(hostname: String): List<InetAddress> {
            val lower = hostname.lowercase()
            if (lower == "localhost" ||
                lower == "127.0.0.1" ||
                lower == "10.0.2.2" ||
                lower == "cloudflare-dns.com" ||
                lower == "dns.google" ||
                lower == "1.1.1.1"
            ) {
                return Dns.SYSTEM.lookup(hostname)
            }

            // Prefer Dns.SYSTEM first so OkHttp connects to the exact same CDN/Cloudflare edge IP
            // as Chromium WebView (critical for IP/POP-bound tokens and cf_clearance cookies).
            val systemAddrs = runCatching { Dns.SYSTEM.lookup(hostname) }.getOrNull()
                ?.filterNot { addr ->
                    addr.isAnyLocalAddress ||
                        addr.isLoopbackAddress ||
                        addr.hostAddress == "0.0.0.0" ||
                        addr.hostAddress == "127.0.0.1"
                }
                .orEmpty()
            if (systemAddrs.isNotEmpty()) {
                return systemAddrs
            }

            val now = System.currentTimeMillis()
            val cached = cache[lower]
            if (cached != null && now - cached.first < ttlMs && cached.second.isNotEmpty()) {
                return cached.second
            }

            val dohEndpoints = listOf(
                "https://cloudflare-dns.com/dns-query",
                "https://dns.google/resolve"
            )
            for (endpoint in dohEndpoints) {
                val resolved = queryDohJson(endpoint, hostname)
                if (resolved.isNotEmpty()) {
                    cache[lower] = now to resolved
                    return resolved
                }
            }

            return Dns.SYSTEM.lookup(hostname)
        }

        private fun queryDohJson(endpoint: String, hostname: String): List<InetAddress> {
            return runCatching {
                val url = endpoint.toHttpUrlOrNull()?.newBuilder()
                    ?.addQueryParameter("name", hostname)
                    ?.addQueryParameter("type", "A")
                    ?.build()
                    ?: return emptyList()
                val req = Request.Builder()
                    .url(url)
                    .get()
                    .header("Accept", "application/dns-json")
                    .build()
                bootstrapClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return emptyList()
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return emptyList()
                    val json = JSONObject(body)
                    val answers = json.optJSONArray("Answer") ?: return emptyList()
                    val out = mutableListOf<InetAddress>()
                    for (i in 0 until answers.length()) {
                        val ans = answers.optJSONObject(i) ?: continue
                        if (ans.optInt("type") == 1) {
                            val ip = ans.optString("data").trim()
                            if (ip.isNotBlank()) {
                                runCatching { InetAddress.getByName(ip) }.getOrNull()?.let { out.add(it) }
                            }
                        }
                    }
                    out
                }
            }.getOrDefault(emptyList())
        }
    }

    val okHttpClient: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .dns(cloudflareDohDns)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val original = chain.request()
                val reqBuilder = original.newBuilder()
                if (original.header("User-Agent") == null) {
                    reqBuilder.header("User-Agent", runtimeUserAgent)
                }
                if (original.header("Accept") == null) {
                    reqBuilder.header("Accept", "*/*")
                }
                if (original.header("Accept-Language") == null) {
                    reqBuilder.header("Accept-Language", com.yourpackage.core.preferences.UserPreferences.acceptLanguageHeader())
                }
                chain.proceed(reqBuilder.build())
            }
        appContext?.let { ctx ->
            val cacheDir = File(ctx.cacheDir, "http_cache")
            builder.cache(Cache(cacheDir, 16L * 1024L * 1024L))
        }
        builder.build()
    }

    /**
     * Fast HTTP client for API calls and playlist probing — shares cookies and DNS with [okHttpClient]
     * but uses tighter timeouts and NEVER triggers WebView 403 recovery per candidate.
     */
    val probeOkHttpClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Dedicated HTTP client for Coil image loading.
     * Reuses DNS and connection pool, raises per-host concurrency so poster rows load in parallel
     * on TV, and disables OkHttp's own disk cache so Coil's DiskCache is the single cache layer.
     */
    val imageOkHttpClient: OkHttpClient by lazy {
        val imageDispatcher = Dispatcher().apply {
            maxRequests = 32
            maxRequestsPerHost = 12
        }
        okHttpClient.newBuilder()
            .cache(null)
            .cookieJar(CookieJar.NO_COOKIES)
            .dispatcher(imageDispatcher)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    val playerOkHttpClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .readTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(Playback403RecoveryInterceptor())
            .build()
    }

    private class Playback403RecoveryInterceptor : Interceptor {
        private val recentWebViewWarmupMs = ConcurrentHashMap<String, Long>()
        private val warmupRetryWindowMs = 15_000L

        override fun intercept(chain: Interceptor.Chain): Response {
            val original = chain.request()
            val targetUrl = original.url.toString()

            val firstResponse = chain.proceed(original)
            if (firstResponse.code != 403) {
                return firstResponse
            }

            firstResponse.close()

            // Fast path: if extractor pre-verified this manifest moments ago via WebView, serve cached 200 immediately.
            getFreshCachedManifest(targetUrl)?.let { cached ->
                val mediaType = cached.contentType.toMediaType()
                return Response.Builder()
                    .request(original)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .header("Content-Type", cached.contentType)
                    .body(cached.body.toResponseBody(mediaType))
                    .build()
            }

            val referer = original.header("Referer").orEmpty()
            val refererOrigin = if (referer.isNotBlank()) originFromUrl(referer) else ""
            val targetOrigin = "${original.url.scheme}://${original.url.host}"

            // 1. Try Referer/Origin variants (handles missing Referer, deep Referer + Origin, and CDN hotlink rules).
            val headerVariants = buildList {
                val originRef = refererOrigin.ifBlank { targetOrigin }
                if (referer.isNotBlank() && refererOrigin.isNotBlank() && original.header("Origin").isNullOrBlank()) {
                    add(
                        original.newBuilder()
                            .header("Origin", refererOrigin)
                            .build()
                    )
                }
                if (referer != "$originRef/") {
                    add(
                        original.newBuilder()
                            .header("Referer", "$originRef/")
                            .removeHeader("Origin")
                            .build()
                    )
                }
                add(
                    original.newBuilder()
                        .header("Referer", "$originRef/")
                        .header("Origin", originRef)
                        .build()
                )
                if (referer.isNotBlank()) {
                    add(
                        original.newBuilder()
                            .removeHeader("Referer")
                            .removeHeader("Origin")
                            .build()
                    )
                }
                if (refererOrigin.isNotBlank() && refererOrigin != targetOrigin) {
                    add(
                        original.newBuilder()
                            .header("Referer", "$targetOrigin/")
                            .removeHeader("Origin")
                            .build()
                    )
                }
            }

            for (variantReq in headerVariants) {
                val retryResp = runCatching { chain.proceed(variantReq) }.getOrNull() ?: continue
                if (retryResp.isSuccessful) {
                    return retryResp
                }
                retryResp.close()
            }

            // 2. Try solving Cloudflare / WAF challenge via persistent Chromium WebView and re-attempt with fresh cookies.
            val cleanPath = targetUrl.substringBefore('?').substringBefore('#').lowercase()
            val looksLikeManifest = targetUrl.contains(".m3u8", ignoreCase = true) ||
                targetUrl.contains("/playlist/", ignoreCase = true) ||
                targetUrl.contains("type=hls", ignoreCase = true) ||
                targetUrl.contains("type=video", ignoreCase = true) ||
                targetUrl.contains("type=audio", ignoreCase = true) ||
                targetUrl.contains(".mpd", ignoreCase = true)
            val looksLikeSmallMediaOrKey = cleanPath.endsWith(".key") ||
                cleanPath.endsWith(".ts") ||
                cleanPath.endsWith(".m4s") ||
                cleanPath.endsWith(".aac") ||
                cleanPath.endsWith(".vtt") ||
                cleanPath.endsWith(".srt") ||
                original.header("Range") != null
            val canFetchInBrowser = looksLikeManifest || looksLikeSmallMediaOrKey

            val warmupTarget = when {
                referer.startsWith("http://", true) || referer.startsWith("https://", true) -> referer
                else -> "$targetOrigin/"
            }
            val warmupPairKey = "${originFromUrl(warmupTarget).lowercase()}->${targetOrigin.lowercase()}"
            val nowMs = System.currentTimeMillis()
            val lastWarmupMs = recentWebViewWarmupMs[warmupPairKey] ?: 0L
            val shouldAttemptWebView = canFetchInBrowser || (nowMs - lastWarmupMs > warmupRetryWindowMs)

            val forwardRangeHeaders = buildMap {
                original.header("Range")?.takeIf { it.isNotBlank() }?.let { put("Range", it) }
            }
            val browserRes = if (shouldAttemptWebView) {
                recentWebViewWarmupMs[warmupPairKey] = nowMs
                runCatching {
                    runBlocking {
                        BrowserFetchHelper.solveAndFetchResource(
                            targetUrl = targetUrl,
                            warmupUrl = warmupTarget,
                            referer = referer.takeIf { it.isNotBlank() },
                            fetchInsideBrowser = canFetchInBrowser,
                            requestHeaders = forwardRangeHeaders
                        )
                    }
                }.getOrNull()
            } else {
                null
            }

            // First retry OkHttp now that WebView cookies are in cookieJar
            if (shouldAttemptWebView) {
                for (reqCandidate in listOf(original) + headerVariants) {
                    val cookieRetry = runCatching { chain.proceed(reqCandidate) }.getOrNull() ?: continue
                    if (cookieRetry.isSuccessful) {
                        return cookieRetry
                    }
                    cookieRetry.close()
                }
            }

            // 3. If WebView retrieved the manifest or media bytes directly (Chromium TLS + session), serve them to ExoPlayer.
            if (browserRes != null) {
                val trimmed = browserRes.body.trimStart()
                if (trimmed.isNotBlank() &&
                    !BrowserFetchHelper.isChallengeHtml(browserRes.body) &&
                    (trimmed.startsWith("#EXTM3U") || trimmed.startsWith("<MPD", ignoreCase = true))
                ) {
                    cacheVerifiedManifest(targetUrl, browserRes.body, browserRes.finalUrl)
                    val cachedNow = getFreshCachedManifest(targetUrl)
                    val bodyText = cachedNow?.body ?: if (trimmed.startsWith("#EXTM3U")) {
                        absolutizeM3u8Urls(browserRes.body, browserRes.finalUrl)
                    } else {
                        browserRes.body
                    }
                    val ct = cachedNow?.contentType ?: if (trimmed.startsWith("#EXTM3U")) {
                        "application/vnd.apple.mpegurl; charset=utf-8"
                    } else {
                        "application/dash+xml; charset=utf-8"
                    }
                    val mediaType = ct.toMediaType()
                    return Response.Builder()
                        .request(original)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .header("Content-Type", ct)
                        .body(bodyText.toResponseBody(mediaType))
                        .build()
                }

                val binaryBytes = browserRes.bytes
                if (binaryBytes != null && binaryBytes.isNotEmpty() && browserRes.statusCode in 200..299) {
                    val ct = browserRes.contentType.takeIf { it.isNotBlank() } ?: "application/octet-stream"
                    val mediaType = runCatching { ct.toMediaType() }.getOrElse { "application/octet-stream".toMediaType() }
                    val respBuilder = Response.Builder()
                        .request(original)
                        .protocol(Protocol.HTTP_1_1)
                        .code(browserRes.statusCode)
                        .message(if (browserRes.statusCode == 206) "Partial Content" else "OK")
                        .header("Content-Type", ct)
                        .body(binaryBytes.toResponseBody(mediaType))
                    browserRes.contentRange?.let { respBuilder.header("Content-Range", it) }
                    return respBuilder.build()
                }
            }

            return chain.proceed(original)
        }
    }

    fun absolutizeM3u8Urls(manifest: String, baseUrl: String): String {
        val baseUri = runCatching { URI(baseUrl) }.getOrNull() ?: return manifest
        val uriAttrRegex = Regex("""URI="([^"]+)"""")
        return manifest.lines().joinToString("\n") { line ->
            val trimmed = line.trim()
            when {
                trimmed.isBlank() -> line
                trimmed.startsWith("#") -> {
                    if (trimmed.contains("URI=\"")) {
                        uriAttrRegex.replace(line) { match ->
                            val rawRef = match.groupValues[1]
                            val resolved = resolveRelativeUri(baseUri, rawRef)
                            "URI=\"$resolved\""
                        }
                    } else {
                        line
                    }
                }
                else -> resolveRelativeUri(baseUri, trimmed)
            }
        }
    }

    private fun resolveRelativeUri(baseUri: URI, rawRef: String): String {
        val clean = rawRef.trim()
        if (clean.startsWith("http://", ignoreCase = true) ||
            clean.startsWith("https://", ignoreCase = true)
        ) {
            return clean
        }
        return runCatching { baseUri.resolve(clean).toString() }.getOrDefault(clean)
    }

    fun originFromUrl(url: String, fallbackOrigin: String = ""): String {
        val uri = runCatching { URI(url) }.getOrNull()
        val scheme = uri?.scheme
        val host = uri?.host
        return if (!scheme.isNullOrBlank() && !host.isNullOrBlank()) {
            val portSuffix = if (uri.port != -1 && uri.port != 80 && uri.port != 443) ":${uri.port}" else ""
            "$scheme://$host$portSuffix"
        } else {
            fallbackOrigin
        }
    }

    fun createRetrofit(baseUrl: String): Retrofit {
        val normalizedBase = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return Retrofit.Builder()
            .baseUrl(normalizedBase)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    fun createStreamingCommunityService(baseUrl: String): StreamingCommunityService {
        return createRetrofit(baseUrl).create(StreamingCommunityService::class.java)
    }
}
