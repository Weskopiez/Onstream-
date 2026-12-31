package com.yourpackage.network

import android.annotation.SuppressLint
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.json.JSONTokener
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume

/**
 * Reusable Chromium WebView helper used when OkHttp receives HTTP 403.
 *
 * Uses a single persistent software-rendered WebView (attached invisibly when a foreground Activity is
 * available, with `onRenderProcessGone` handling) so Chromium doesn't crash or thrash renderer processes.
 */
object BrowserFetchHelper {

    data class ResultPage(
        val finalUrl: String,
        val html: String
    )

    data class FetchedResource(
        val statusCode: Int,
        val finalUrl: String,
        val contentType: String,
        val body: String,
        val bytes: ByteArray? = null,
        val contentRange: String? = null
    )

    private val solveMutex = Mutex()
    private var sharedWebView: WebView? = null
    private val sharedRendererAlive = AtomicBoolean(true)
    private val failedRouteCooldownUntil = ConcurrentHashMap<String, Long>()
    private const val FAILED_COOLDOWN_MS = 20_000L
    private const val MAX_BROWSER_FETCH_BYTES = 8 * 1024 * 1024

    private fun cooldownKeyFor(url: String): String {
        val origin = NetworkClient.originFromUrl(url).lowercase()
        if (origin.isBlank()) return ""
        val path = runCatching { java.net.URI(url).path.orEmpty() }.getOrDefault("")
        val bucket = when {
            path.contains("/playlist/", ignoreCase = true) -> "playlist"
            path.contains("/embed/", ignoreCase = true) -> "embed"
            path.startsWith("/movie/", ignoreCase = true) || path.startsWith("/tv/", ignoreCase = true) -> "title"
            path.startsWith("/api/", ignoreCase = true) -> "api"
            path.isBlank() || path == "/" -> "root"
            else -> path.trimStart('/').substringBefore('/').lowercase().ifBlank { "other" }
        }
        return "$origin|$bucket"
    }

    private val CHALLENGE_MARKERS = listOf(
        "just a moment",
        "checking your browser",
        "checking if the site connection is secure",
        "cf-browser-verification",
        "cdn-cgi/challenge-platform",
        "_cf_chl_opt",
        "_cf_chl_ctx",
        "cf-spinner",
        "cf-turnstile",
        "challenge-running",
        "enable javascript and cookies",
        "attention required! | cloudflare",
        "challenges.cloudflare.com",
        "verify you are human",
        "completing the challenge",
        "one more step",
        "sorry, you have been blocked",
        "cloudflare ray id",
        "ddos-guard",
        "403 forbidden",
        "access denied"
    )

    @SuppressLint("SetJavaScriptEnabled")
    private fun obtainReusableWebView(): WebView? {
        val existing = sharedWebView
        if (existing != null && sharedRendererAlive.get()) {
            attachToActivityIfPossible(existing)
            return existing
        }

        sharedWebView = null
        val ctx = NetworkClient.currentActivity() ?: NetworkClient.appContext ?: return null

        val created = runCatching {
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            WebView(ctx).apply {
                // Software layer prevents GPU/GLES renderer crashes (-1) in headless/emulator environments.
                setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                alpha = 0.001f
                isFocusable = false
                isFocusableInTouchMode = false
                isClickable = false
                translationX = -20_000f
                translationY = -20_000f
                layoutParams = FrameLayout.LayoutParams(1280, 720)
                measure(
                    View.MeasureSpec.makeMeasureSpec(1280, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY)
                )
                layout(0, 0, 1280, 720)
                cookieManager.setAcceptThirdPartyCookies(this, true)
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    userAgentString = NetworkClient.ensureRuntimeUserAgent()
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    loadsImagesAutomatically = false
                    blockNetworkImage = true
                }
            }
        }.getOrNull() ?: return null

        sharedRendererAlive.set(true)
        sharedWebView = created
        attachToActivityIfPossible(created)
        return created
    }

    private fun attachToActivityIfPossible(webView: WebView) {
        val activity = NetworkClient.currentActivity() ?: return
        val decor = activity.window?.decorView as? ViewGroup ?: return
        val currentParent = webView.parent as? ViewGroup
        if (currentParent === decor) return
        runCatching {
            currentParent?.removeView(webView)
            decor.addView(webView)
        }
    }

    private fun parkReusableWebView(webView: WebView?) {
        if (webView == null) return
        runCatching {
            webView.stopLoading()
            (webView.parent as? ViewGroup)?.removeView(webView)
        }
    }

    private fun disposeDeadWebView(webView: WebView?) {
        sharedRendererAlive.set(false)
        if (sharedWebView === webView) {
            sharedWebView = null
        }
        runCatching {
            (webView?.parent as? ViewGroup)?.removeView(webView)
            webView?.destroy()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun fetchHtml(
        url: String,
        referer: String? = null,
        timeoutMs: Long = 7_500L,
        isReady: (String) -> Boolean = { html ->
            html.contains("masterPlaylist") ||
                html.contains("window.video") ||
                html.contains("window.streams") ||
                html.contains("data-page") ||
                (html.length > 500 && !isChallengeHtml(html))
        }
    ): ResultPage? {
        val cooldownKey = cooldownKeyFor(url)
        val cooldown = failedRouteCooldownUntil[cooldownKey]
        if (cooldown != null && System.currentTimeMillis() < cooldown) {
            return null
        }

        return solveMutex.withLock {
            withContext(Dispatchers.Main) {
                val view = obtainReusableWebView() ?: return@withContext null
                val finishCounter = AtomicInteger(0)
                val pageFinishedUrl = AtomicReference("about:blank")
                val rendererCrashed = AtomicBoolean(false)

                try {
                    val result = withTimeoutOrNull(timeoutMs) {
                        view.webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean = false

                            override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                                if (!finishedUrl.isNullOrBlank() && finishedUrl != "about:blank") {
                                    pageFinishedUrl.set(finishedUrl)
                                    finishCounter.incrementAndGet()
                                }
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?
                            ): Boolean {
                                rendererCrashed.set(true)
                                disposeDeadWebView(view)
                                return true
                            }
                        }

                        val extraHeaders = buildMap {
                            if (!referer.isNullOrBlank()) {
                                put("Referer", referer)
                            }
                            put("Accept-Language", com.yourpackage.core.preferences.UserPreferences.acceptLanguageHeader())
                        }
                        view.loadUrl(url, extraHeaders)

                        val cookieManager = CookieManager.getInstance()
                        val startedAt = System.currentTimeMillis()
                        var latestHtml = ""
                        while (System.currentTimeMillis() - startedAt < timeoutMs - 400L) {
                            if (rendererCrashed.get()) return@withTimeoutOrNull null
                            delay(180L)
                            if (rendererCrashed.get()) return@withTimeoutOrNull null

                            val snapshot = evalDomSnapshot(view) ?: continue
                            if (snapshot.readyState == "loading" && finishCounter.get() == 0) {
                                continue
                            }
                            if (snapshot.html.length <= 120) continue
                            latestHtml = snapshot.html

                            if (!isChallengeHtml(latestHtml) && isReady(latestHtml)) {
                                cookieManager.flush()
                                val finalUrl = pageFinishedUrl.get().takeIf { it != "about:blank" } ?: url
                                NetworkClient.importCookiesFromWebView(finalUrl)
                                NetworkClient.importCookiesFromWebView(url)
                                referer?.let { NetworkClient.importCookiesFromWebView(it) }
                                failedRouteCooldownUntil.remove(cooldownKey)
                                return@withTimeoutOrNull ResultPage(
                                    finalUrl = finalUrl,
                                    html = latestHtml
                                )
                            }
                        }

                        if (!rendererCrashed.get() &&
                            finishCounter.get() > 0 &&
                            latestHtml.length > 120 &&
                            !isChallengeHtml(latestHtml)
                        ) {
                            cookieManager.flush()
                            val finalUrl = pageFinishedUrl.get().takeIf { it != "about:blank" } ?: url
                            NetworkClient.importCookiesFromWebView(finalUrl)
                            NetworkClient.importCookiesFromWebView(url)
                            referer?.let { NetworkClient.importCookiesFromWebView(it) }
                            failedRouteCooldownUntil.remove(cooldownKey)
                            ResultPage(finalUrl = finalUrl, html = latestHtml)
                        } else {
                            if (cooldownKey.isNotBlank()) {
                                failedRouteCooldownUntil[cooldownKey] = System.currentTimeMillis() + FAILED_COOLDOWN_MS
                            }
                            null
                        }
                    }
                    result
                } catch (_: Throwable) {
                    null
                } finally {
                    if (!rendererCrashed.get()) {
                        parkReusableWebView(view)
                    }
                }
            }
        }
    }

    /**
     * Clears Cloudflare/WAF challenges on [warmupUrl], syncs cookies into [NetworkClient.cookieJar],
     * and optionally fetches [targetUrl] inside Chromium (same-origin/CORS fetch supporting both
     * text manifests and binary media keys/segments/ranges, plus direct navigation & target-origin
     * warmup fallbacks).
     */
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun solveAndFetchResource(
        targetUrl: String,
        warmupUrl: String,
        referer: String? = null,
        fetchInsideBrowser: Boolean = true,
        requestHeaders: Map<String, String> = emptyMap(),
        timeoutMs: Long = 8_500L
    ): FetchedResource? {
        val cooldownKey = cooldownKeyFor(targetUrl)
        val cooldown = failedRouteCooldownUntil[cooldownKey]
        if (cooldown != null && System.currentTimeMillis() < cooldown) {
            return null
        }

        return solveMutex.withLock {
            withContext(Dispatchers.Main) {
                val view = obtainReusableWebView() ?: return@withContext null
                val finishCounter = AtomicInteger(0)
                val pageFinishedUrl = AtomicReference("about:blank")
                val rendererCrashed = AtomicBoolean(false)

                try {
                    withTimeoutOrNull(timeoutMs) {
                        val cookieManager = CookieManager.getInstance()

                        view.webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean = false

                            override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                                if (!finishedUrl.isNullOrBlank() && finishedUrl != "about:blank") {
                                    pageFinishedUrl.set(finishedUrl)
                                    finishCounter.incrementAndGet()
                                }
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?
                            ): Boolean {
                                rendererCrashed.set(true)
                                disposeDeadWebView(view)
                                return true
                            }
                        }

                        val targetOrigin = NetworkClient.originFromUrl(targetUrl)
                        val effectiveWarmup = warmupUrl.ifBlank {
                            if (targetOrigin.isNotBlank()) "$targetOrigin/" else targetUrl
                        }
                        val navHeaders = buildMap {
                            if (!referer.isNullOrBlank() && referer != effectiveWarmup) {
                                put("Referer", referer)
                            }
                            put("Accept-Language", com.yourpackage.core.preferences.UserPreferences.acceptLanguageHeader())
                        }
                        view.loadUrl(effectiveWarmup, navHeaders)

                        // Wait for warmupUrl to finish loading and pass any Cloudflare challenge (never exit on about:blank).
                        val startedAt = System.currentTimeMillis()
                        var cleared = false
                        while (System.currentTimeMillis() - startedAt < 3_500L) {
                            if (rendererCrashed.get()) return@withTimeoutOrNull null
                            delay(180L)
                            if (rendererCrashed.get()) return@withTimeoutOrNull null

                            val snapshot = evalDomSnapshot(view) ?: continue
                            val loadedEnough = finishCounter.get() > 0 && snapshot.readyState != "loading"
                            val hasContent = snapshot.html.length > 120
                            if (loadedEnough && hasContent && !isChallengeHtml(snapshot.html)) {
                                cleared = true
                                break
                            }
                        }

                        cookieManager.flush()
                        val clearedUrl = pageFinishedUrl.get().takeIf { it != "about:blank" } ?: effectiveWarmup
                        NetworkClient.importCookiesFromWebView(clearedUrl)
                        NetworkClient.importCookiesFromWebView(effectiveWarmup)
                        NetworkClient.importCookiesFromWebView(targetUrl)
                        referer?.let { NetworkClient.importCookiesFromWebView(it) }

                        if (!fetchInsideBrowser || rendererCrashed.get()) {
                            return@withTimeoutOrNull null
                        }

                        val rangeHeader = requestHeaders.entries
                            .firstOrNull { it.key.equals("Range", ignoreCase = true) }
                            ?.value
                            ?.takeIf { it.isNotBlank() }

                        // Step A: Try fetch() inside the cleared warmup page (same-origin or CORS-enabled CDN)
                        val stepAResult = if (cleared) {
                            evalFetchInPage(
                                view = view,
                                targetUrl = targetUrl,
                                rangeHeader = rangeHeader,
                                cookieManager = cookieManager,
                                rendererCrashed = rendererCrashed
                            )
                        } else {
                            BrowserFetchOutcome(resource = null, status = 0)
                        }

                        if (stepAResult.resource != null) {
                            failedRouteCooldownUntil.remove(cooldownKey)
                            return@withTimeoutOrNull stepAResult.resource
                        }

                        val clearedOrigin = NetworkClient.originFromUrl(clearedUrl)
                        // Step B: If targetUrl is on a different origin and CORS/challenge blocked Step A,
                        // warm up targetOrigin directly so Chromium clears targetOrigin's challenge and runs same-origin fetch().
                        if (!rendererCrashed.get() &&
                            targetOrigin.isNotBlank() &&
                            !targetOrigin.equals(clearedOrigin, ignoreCase = true) &&
                            (stepAResult.status == 0 || stepAResult.status == 403 || !cleared)
                        ) {
                            val baselineCount = finishCounter.get()
                            view.loadUrl("$targetOrigin/", mapOf("Referer" to clearedUrl, "Accept-Language" to com.yourpackage.core.preferences.UserPreferences.acceptLanguageHeader()))
                            val targetWarmStart = System.currentTimeMillis()
                            var arrivedAtTargetOrigin = false
                            while (System.currentTimeMillis() - targetWarmStart < 2_800L) {
                                if (rendererCrashed.get()) return@withTimeoutOrNull null
                                delay(180L)
                                if (rendererCrashed.get()) return@withTimeoutOrNull null
                                val snap = evalDomSnapshot(view) ?: continue
                                val done = finishCounter.get() > baselineCount && snap.readyState != "loading"
                                if (done && !isActiveJsChallenge(snap.html)) {
                                    arrivedAtTargetOrigin = true
                                    break
                                }
                            }
                            cookieManager.flush()
                            NetworkClient.importCookiesFromWebView("$targetOrigin/")
                            NetworkClient.importCookiesFromWebView(targetUrl)

                            if (arrivedAtTargetOrigin && !rendererCrashed.get()) {
                                val stepBResult = evalFetchInPage(
                                    view = view,
                                    targetUrl = targetUrl,
                                    rangeHeader = rangeHeader,
                                    cookieManager = cookieManager,
                                    rendererCrashed = rendererCrashed
                                )
                                if (stepBResult.resource != null) {
                                    failedRouteCooldownUntil.remove(cooldownKey)
                                    return@withTimeoutOrNull stepBResult.resource
                                }
                            }
                        }

                        // Step C: Direct navigation fallback for text manifests (#EXTM3U / <MPD>) when fetch() is still blocked.
                        val cleanPath = targetUrl.substringBefore('?').substringBefore('#').lowercase()
                        val looksBinary = cleanPath.endsWith(".ts") ||
                            cleanPath.endsWith(".m4s") ||
                            cleanPath.endsWith(".mp4") ||
                            cleanPath.endsWith(".mkv") ||
                            cleanPath.endsWith(".key") ||
                            cleanPath.endsWith(".aac")
                        if (!looksBinary && rangeHeader == null && !rendererCrashed.get()) {
                            val baselineCount = finishCounter.get()
                            view.loadUrl(targetUrl, mapOf("Referer" to clearedUrl))
                            val navStart = System.currentTimeMillis()
                            while (System.currentTimeMillis() - navStart < 2_200L) {
                                if (rendererCrashed.get()) return@withTimeoutOrNull null
                                delay(160L)
                                if (finishCounter.get() > baselineCount) {
                                    val snap = evalDomSnapshot(view)
                                    val textRaw = decodeJsString(
                                        evalJs(view, "(function(){return (document.body && document.body.innerText) ? document.body.innerText : '';})();")
                                    ).trim()
                                    if ((textRaw.startsWith("#EXTM3U") || textRaw.startsWith("<MPD", true)) &&
                                        !isChallengeHtml(textRaw)
                                    ) {
                                        val finalUrl = pageFinishedUrl.get().takeIf { it != "about:blank" } ?: targetUrl
                                        cookieManager.flush()
                                        NetworkClient.importCookiesFromWebView(finalUrl)
                                        failedRouteCooldownUntil.remove(cooldownKey)
                                        return@withTimeoutOrNull FetchedResource(
                                            statusCode = 200,
                                            finalUrl = finalUrl,
                                            contentType = if (textRaw.startsWith("#EXTM3U")) "application/vnd.apple.mpegurl" else "application/dash+xml",
                                            body = textRaw,
                                            bytes = null
                                        )
                                    }
                                    // If a Cloudflare challenge page is still solving/redirecting, keep polling instead of aborting!
                                    if (snap != null && !isChallengeHtml(snap.html) && textRaw.isNotBlank()) {
                                        break
                                    }
                                }
                            }
                        }

                        if (cooldownKey.isNotBlank()) {
                            failedRouteCooldownUntil[cooldownKey] = System.currentTimeMillis() + FAILED_COOLDOWN_MS
                        }
                        null
                    }
                } catch (_: Throwable) {
                    null
                } finally {
                    if (!rendererCrashed.get()) {
                        parkReusableWebView(view)
                    }
                }
            }
        }
    }

    private data class BrowserFetchOutcome(
        val resource: FetchedResource?,
        val status: Int
    )

    private suspend fun evalFetchInPage(
        view: WebView,
        targetUrl: String,
        rangeHeader: String?,
        cookieManager: CookieManager,
        rendererCrashed: AtomicBoolean
    ): BrowserFetchOutcome {
        val escapedUrl = JSONObject.quote(targetUrl)
        val escapedRange = if (!rangeHeader.isNullOrBlank()) JSONObject.quote(rangeHeader) else "null"
        val fetchScript = """
            (function(){
              window.__osFetchRes = null;
              var opts = { credentials: "include" };
              if ($escapedRange) {
                opts.headers = { "Range": $escapedRange };
              }
              fetch($escapedUrl, opts)
                .then(function(r){
                  var cl = parseInt(r.headers.get("content-length") || "0", 10);
                  if (cl > $MAX_BROWSER_FETCH_BYTES) {
                    window.__osFetchRes = JSON.stringify({
                      ok: false,
                      status: -2,
                      url: r.url || $escapedUrl,
                      ct: r.headers.get("content-type") || "",
                      cr: r.headers.get("content-range") || "",
                      b64: ""
                    });
                    return null;
                  }
                  return r.arrayBuffer().then(function(buf){
                    if (buf.byteLength > $MAX_BROWSER_FETCH_BYTES) {
                      window.__osFetchRes = JSON.stringify({
                        ok: false,
                        status: -2,
                        url: r.url || $escapedUrl,
                        ct: r.headers.get("content-type") || "",
                        cr: r.headers.get("content-range") || "",
                        b64: ""
                      });
                      return;
                    }
                    var bytes = new Uint8Array(buf);
                    var chunks = [];
                    var chunkSize = 8192;
                    for (var i = 0; i < bytes.length; i += chunkSize) {
                      chunks.push(String.fromCharCode.apply(null, bytes.subarray(i, i + chunkSize)));
                    }
                    window.__osFetchRes = JSON.stringify({
                      ok: r.ok,
                      status: r.status,
                      url: r.url || $escapedUrl,
                      ct: r.headers.get("content-type") || "",
                      cr: r.headers.get("content-range") || "",
                      b64: btoa(chunks.join(""))
                    });
                  });
                })
                .catch(function(e){
                  window.__osFetchRes = JSON.stringify({
                    ok: false,
                    status: 0,
                    url: $escapedUrl,
                    ct: "",
                    cr: "",
                    b64: ""
                  });
                });
            })();
        """.trimIndent()
        evalJs(view, fetchScript)

        val fetchStart = System.currentTimeMillis()
        while (System.currentTimeMillis() - fetchStart < 2_200L) {
            if (rendererCrashed.get()) return BrowserFetchOutcome(null, 0)
            delay(120L)
            val rawJson = decodeJsString(
                evalJs(view, "(function(){return window.__osFetchRes;})();")
            )
            if (rawJson.startsWith("{")) {
                val obj = runCatching { JSONObject(rawJson) }.getOrNull()
                    ?: return BrowserFetchOutcome(null, 0)
                val status = obj.optInt("status", 0)
                val b64 = obj.optString("b64", "")
                val finalUrl = obj.optString("url", targetUrl).ifBlank { targetUrl }
                val ct = obj.optString("ct", "")
                val cr = obj.optString("cr", "").takeIf { it.isNotBlank() }
                cookieManager.flush()
                NetworkClient.importCookiesFromWebView(finalUrl)
                if (status in 200..299 && b64.isNotBlank()) {
                    val decoded = runCatching {
                        android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                    }.getOrNull() ?: return BrowserFetchOutcome(null, status)
                    if (decoded.isEmpty()) return BrowserFetchOutcome(null, status)

                    val headText = String(
                        decoded,
                        0,
                        minOf(decoded.size, 4096),
                        Charsets.UTF_8
                    )
                    val trimmedHead = headText.trimStart()
                    val isHtmlContent = ct.contains("text/html", ignoreCase = true) ||
                        trimmedHead.startsWith("<!doctype", ignoreCase = true) ||
                        trimmedHead.startsWith("<html", ignoreCase = true)
                    if (isHtmlContent && isChallengeHtml(headText)) {
                        return BrowserFetchOutcome(null, 403)
                    }

                    val isTextManifestOrText = ct.contains("mpegurl", ignoreCase = true) ||
                        ct.contains("dash+xml", ignoreCase = true) ||
                        ct.contains("text/", ignoreCase = true) ||
                        ct.contains("json", ignoreCase = true) ||
                        ct.contains("xml", ignoreCase = true) ||
                        trimmedHead.startsWith("#EXTM3U") ||
                        trimmedHead.startsWith("<MPD", ignoreCase = true)
                    val textBody = if (isTextManifestOrText) String(decoded, Charsets.UTF_8) else ""
                    if (textBody.isNotBlank() && isChallengeHtml(textBody)) {
                        return BrowserFetchOutcome(null, 403)
                    }
                    return BrowserFetchOutcome(
                        resource = FetchedResource(
                            statusCode = status,
                            finalUrl = finalUrl,
                            contentType = ct,
                            body = textBody,
                            bytes = decoded,
                            contentRange = cr
                        ),
                        status = status
                    )
                }
                return BrowserFetchOutcome(null, status)
            }
        }
        return BrowserFetchOutcome(null, 0)
    }

    private data class DomSnapshot(
        val readyState: String,
        val html: String
    )

    private suspend fun evalDomSnapshot(view: WebView): DomSnapshot? {
        val raw = evalJs(
            view,
            "(function(){return JSON.stringify({r: document.readyState || '', h: document.documentElement ? document.documentElement.outerHTML : ''});})();"
        )
        val decoded = decodeJsString(raw)
        if (!decoded.startsWith("{")) return null
        return runCatching {
            val obj = JSONObject(decoded)
            DomSnapshot(
                readyState = obj.optString("r", ""),
                html = obj.optString("h", "")
            )
        }.getOrNull()
    }

    private suspend fun evalJs(webView: WebView, script: String): String? =
        suspendCancellableCoroutine { cont ->
            if (!sharedRendererAlive.get()) {
                if (cont.isActive) cont.resume(null)
                return@suspendCancellableCoroutine
            }
            runCatching {
                webView.evaluateJavascript(script) { value ->
                    if (cont.isActive) {
                        cont.resume(value)
                    }
                }
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        }

    private fun isActiveJsChallenge(html: String): Boolean {
        val lower = html.lowercase()
        return CHALLENGE_MARKERS.any { marker ->
            marker != "403 forbidden" && marker != "access denied" && lower.contains(marker)
        }
    }

    fun isChallengeHtml(html: String): Boolean {
        val lower = html.lowercase()
        return CHALLENGE_MARKERS.any { lower.contains(it) }
    }

    private fun decodeJsString(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return ""
        return runCatching {
            val parsed = JSONTokener(raw).nextValue()
            if (parsed is String) parsed else ""
        }.getOrDefault("")
    }
}
