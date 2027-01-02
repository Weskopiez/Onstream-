package com.yourpackage.extractors

import com.yourpackage.core.preferences.UserPreferences
import com.yourpackage.network.BrowserFetchHelper
import com.yourpackage.network.NetworkClient
import com.yourpackage.network.StreamflixRepoSync
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Production-ready VixSrc.to HLS stream extractor using TMDB IDs.
 *
 * Uses shared OkHttpClient (with Cloudflare DoH + CookieJar) and WebView fallback on HTTP 403.
 */
object VixSrcExtractor {

    private const val DEFAULT_VIXSRC_BASE = "https://vixsrc.to"
    const val USER_AGENT = NetworkClient.USER_AGENT

    private fun ua(): String = NetworkClient.runtimeUserAgent

    // Regex patterns matching StreamFlix Reborn / VixSrc.to embed HTML scripts
    private val VIDEO_BLOCK_ID_REGEX =
        Regex("""video\s*[:=]\s*\{[^}]*?\bid\s*:\s*['"]?([0-9a-zA-Z_-]+)['"]?""")
    private val FALLBACK_VIDEO_ID_REGEX =
        Regex("""\bid\s*:\s*['"]([0-9a-zA-Z_-]+)['"]""")
    private val TOKEN_REGEX =
        Regex("""['"]?token['"]?\s*:\s*['"]([^'"]+)['"]""")
    private val EXPIRES_REGEX =
        Regex("""['"]?expires['"]?\s*:\s*['"]?([0-9]+)['"]?""")
    private val MASTER_PLAYLIST_URL_REGEX =
        Regex("""(?:window\.)?masterPlaylist\s*=\s*\{[\s\S]{0,1800}?\burl\s*:\s*['"]([^'"]+)['"]""")
    private val MASTER_PARAMS_BLOCK_REGEX =
        Regex("""(?:window\.)?masterPlaylist\s*=\s*\{[\s\S]{0,1000}?\bparams\s*:\s*\{([^}]*)\}""")
    private val PARAM_ENTRY_REGEX =
        Regex("""['"]?([a-zA-Z0-9_]+)['"]?\s*:\s*(?:['"]([^'"]*)['"]|([0-9]+|true|false))""")
    private val STREAMS_URL_REGEX =
        Regex("""(?:window\.)?streams\s*=\s*\[[\s\S]{0,1600}?['"]url['"]\s*:\s*['"]([^'"]+)['"]""")
    private val PLAYLIST_VIDEO_ID_REGEX =
        Regex("""/playlist/([0-9a-zA-Z_-]+)""")
    private val IFRAME_SRC_REGEX =
        Regex("""<iframe[^>]+src\s*=\s*['"]([^'"]+)['"]""", RegexOption.IGNORE_CASE)
    private val CAN_PLAY_FHD_REGEX =
        Regex("""window\.canPlayFHD\s*=\s*true""")

    private fun currentVixSrcBase(): String =
        UserPreferences.vixsrcBaseUrl.ifBlank { DEFAULT_VIXSRC_BASE }.trimEnd('/')

    private fun hasEmbedMarkers(html: String): Boolean {
        return html.contains("masterPlaylist") ||
            html.contains("window.video") ||
            html.contains("window.streams") ||
            IFRAME_SRC_REGEX.containsMatchIn(html)
    }

    suspend fun resolveMovieStream(
        tmdbId: String,
        lang: String = UserPreferences.streamLanguage
    ): Map<String, Any> {
        val cleanId = tmdbId.trim()
        require(cleanId.isNotEmpty()) { "VixSrcExtractor: tmdbId must not be blank" }
        val cleanLang = lang.trim().ifEmpty { UserPreferences.DEFAULT_STREAM_LANGUAGE }
        return resolveVixSrcWithRepoRetry(
            apiPath = "/api/movie/$cleanId?lang=$cleanLang",
            directEmbedPath = "/movie/$cleanId?lang=$cleanLang",
            lang = cleanLang
        )
    }

    suspend fun resolveTvStream(
        tmdbId: String,
        season: Int,
        episode: Int,
        lang: String = UserPreferences.streamLanguage
    ): Map<String, Any> {
        val cleanId = tmdbId.trim()
        require(cleanId.isNotEmpty()) { "VixSrcExtractor: tmdbId must not be blank" }
        require(season > 0) { "VixSrcExtractor: season must be greater than 0 (got $season)" }
        require(episode > 0) { "VixSrcExtractor: episode must be greater than 0 (got $episode)" }
        val cleanLang = lang.trim().ifEmpty { UserPreferences.DEFAULT_STREAM_LANGUAGE }
        return resolveVixSrcWithRepoRetry(
            apiPath = "/api/tv/$cleanId/$season/$episode?lang=$cleanLang",
            directEmbedPath = "/tv/$cleanId/$season/$episode?lang=$cleanLang",
            lang = cleanLang
        )
    }

    private data class CachedVixResult(
        val data: Map<String, Any>,
        val cachedAtMs: Long
    )

    private const val RESULT_CACHE_TTL_MS = 10 * 60_000L
    private const val TOKEN_EXPIRY_SAFETY_MS = 120_000L
    private val inFlightResolutions = ConcurrentHashMap<String, CompletableDeferred<Result<Map<String, Any>>>>()
    private val recentResults = ConcurrentHashMap<String, CachedVixResult>()

    private fun isCachedEntryFresh(cached: CachedVixResult, nowMs: Long): Boolean {
        if (nowMs - cached.cachedAtMs >= RESULT_CACHE_TTL_MS) return false
        val expiresSec = (cached.data["expires"] as? String)?.toLongOrNull()
        if (expiresSec != null && expiresSec > 0L) {
            val expiresMs = if (expiresSec > 10_000_000_000L) expiresSec else expiresSec * 1000L
            if (nowMs + TOKEN_EXPIRY_SAFETY_MS >= expiresMs) return false
        }
        return true
    }

    private suspend fun resolveVixSrcWithRepoRetry(
        apiPath: String,
        directEmbedPath: String,
        lang: String
    ): Map<String, Any> = withContext(Dispatchers.IO) {
        val cacheKey = "${currentVixSrcBase()}|$apiPath|$lang"
        val now = System.currentTimeMillis()
        recentResults[cacheKey]?.let { cached ->
            if (isCachedEntryFresh(cached, now)) {
                return@withContext cached.data
            }
            recentResults.remove(cacheKey)
        }

        while (true) {
            val existing = inFlightResolutions[cacheKey]
            if (existing != null) {
                return@withContext existing.await().getOrThrow()
            }
            val created = CompletableDeferred<Result<Map<String, Any>>>()
            if (inFlightResolutions.putIfAbsent(cacheKey, created) == null) {
                try {
                    val result = try {
                        val initialBase = currentVixSrcBase()
                        val firstAttempt = try {
                            Result.success(
                                resolveVixSrcForBase(
                                    vixBase = initialBase,
                                    apiPath = apiPath,
                                    directEmbedPath = directEmbedPath,
                                    lang = lang
                                )
                            )
                        } catch (ce: kotlinx.coroutines.CancellationException) {
                            throw ce
                        } catch (t: Throwable) {
                            Result.failure(t)
                        }
                        val resolved = if (firstAttempt.isSuccess) {
                            firstAttempt.getOrThrow()
                        } else {
                            // Sync upstream domains from git.gay/streamflix-reborn2/streamflix and retry if domain changed
                            runCatching { StreamflixRepoSync.syncIfNeeded(force = true) }
                            val updatedBase = currentVixSrcBase()
                            if (!updatedBase.equals(initialBase, ignoreCase = true)) {
                                resolveVixSrcForBase(
                                    vixBase = updatedBase,
                                    apiPath = apiPath,
                                    directEmbedPath = directEmbedPath,
                                    lang = lang
                                )
                            } else {
                                throw firstAttempt.exceptionOrNull()
                                    ?: IllegalStateException("VixSrc resolution failed for $initialBase")
                            }
                        }
                        Result.success(resolved)
                    } catch (ce: kotlinx.coroutines.CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        Result.failure(t)
                    }
                    result.onSuccess { resolved ->
                        if ((resolved["verified"] as? Boolean) == true) {
                            recentResults[cacheKey] = CachedVixResult(resolved, System.currentTimeMillis())
                        }
                    }
                    created.complete(result)
                    return@withContext result.getOrThrow()
                } finally {
                    if (!created.isCompleted) {
                        created.complete(Result.failure(kotlinx.coroutines.CancellationException("VixSrc resolution cancelled")))
                    }
                    inFlightResolutions.remove(cacheKey, created)
                }
            }
        }
        error("Unreachable")
    }

    private suspend fun resolveVixSrcForBase(
        vixBase: String,
        apiPath: String,
        directEmbedPath: String,
        lang: String
    ): Map<String, Any> {
        val apiUrl = "$vixBase$apiPath"
        val apiEmbedPath = runCatching {
            val apiBody = executeGetWith403Bypass(
                url = apiUrl,
                headers = mapOf(
                    "User-Agent" to ua(),
                    "Accept" to "application/json, text/plain, */*",
                    "Accept-Language" to UserPreferences.acceptLanguageHeader(lang),
                    "Referer" to "$vixBase/"
                ),
                warmupOrigin = vixBase,
                allowWebView = false
            )
            val jsonFields = SimpleJsonObjectParser.parseFlatStringMap(apiBody)
            jsonFields["src"]?.takeIf { it.isNotBlank() }
        }.getOrNull()

        // Fast path: if the JSON API already returned /embed/{id}?token=...&expires=...,
        // probe the FHD and standard master playlists directly in parallel without fetching
        // or scraping the embed HTML page (usually resolves in ~250–600ms instead of 5–15s).
        if (!apiEmbedPath.isNullOrBlank()) {
            val fastCandidates = listOf(true, false).mapNotNull { includeFhd ->
                runCatching {
                    VixSrcApiOnlyExtractor.buildPlaylistFromEmbedSource(
                        embedSource = apiEmbedPath,
                        lang = lang,
                        includeFhd = includeFhd
                    )
                }.getOrNull()
            }.distinctBy { it["playlistUrl"] as? String }

            if (fastCandidates.isNotEmpty()) {
                val fastResult = coroutineScope {
                    fastCandidates.map { candidate ->
                        async(Dispatchers.IO) {
                            val probeUrl = candidate["playlistUrl"] as? String ?: return@async null
                            @Suppress("UNCHECKED_CAST")
                            val probeHeaders = candidate["headers"] as? Map<String, String> ?: emptyMap()
                            val manifest = fetchPlayableManifestFast(probeUrl, probeHeaders)
                            if (manifest != null) {
                                val qualities = parseHlsResolutions(manifest, probeUrl)
                                candidate + mapOf("verified" to true, "qualities" to qualities)
                            } else {
                                null
                            }
                        }
                    }.awaitAll().filterNotNull()
                }
                if (fastResult.isNotEmpty()) {
                    // Prefer FHD / highest max resolution when both succeed.
                    val bestFast = fastResult.maxByOrNull { res ->
                        @Suppress("UNCHECKED_CAST")
                        val qs = res["qualities"] as? List<Map<String, Any>> ?: emptyList()
                        val maxH = qs.maxOfOrNull { (it["height"] as? Number)?.toInt() ?: 0 } ?: 0
                        val fhdBonus = if ((res["canPlayFHD"] as? Boolean) == true) 1 else 0
                        maxH * 10 + fhdBonus
                    }
                    if (bestFast != null) return bestFast
                }
            }
        }

        val primaryEmbedUrl = toAbsoluteVixUrl(apiEmbedPath ?: directEmbedPath, vixBase)
        val fallbackDirectUrl = toAbsoluteVixUrl(directEmbedPath, vixBase)

        val candidateEmbedUrls = listOf(primaryEmbedUrl, fallbackDirectUrl).distinct()
        var lastErr: Throwable? = null
        var bestFallbackUrl: String? = null
        var bestFallbackHeaders: Map<String, String> = emptyMap()
        var bestFallbackMeta: ParsedPlaylistCandidates? = null

        for (candidate in candidateEmbedUrls) {
            val origin = NetworkClient.originFromUrl(candidate, vixBase)
            val res = runCatching {
                executeGetWith403Bypass(
                    url = candidate,
                    headers = mapOf(
                        "User-Agent" to ua(),
                        "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
                        "Accept-Language" to UserPreferences.acceptLanguageHeader(lang),
                        "Referer" to "$vixBase/",
                        "Upgrade-Insecure-Requests" to "1"
                    ),
                    warmupOrigin = origin,
                    allowWebView = true
                )
            }
            if (res.isFailure) {
                lastErr = res.exceptionOrNull()
                continue
            }
            val loadedHtml = res.getOrThrow()
            if (!hasEmbedMarkers(loadedHtml)) {
                lastErr = IllegalStateException("VixSrc response from $candidate did not contain player data")
                continue
            }

            // Direct /movie/{id} or /tv/{id}/{s}/{e} pages sometimes wrap the player in a nested <iframe src="...">
            val (embedHtml, effectiveEmbedUrl) = if (!loadedHtml.contains("masterPlaylist") &&
                !loadedHtml.contains("window.video") &&
                !loadedHtml.contains("window.streams")
            ) {
                val nestedSrc = IFRAME_SRC_REGEX.find(loadedHtml)?.groupValues?.getOrNull(1)
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                if (nestedSrc != null) {
                    val nestedUrl = toAbsoluteVixUrl(nestedSrc, candidate)
                    val nestedOrigin = NetworkClient.originFromUrl(nestedUrl, vixBase)
                    val nestedHtml = runCatching {
                        executeGetWith403Bypass(
                            url = nestedUrl,
                            headers = mapOf(
                                "User-Agent" to ua(),
                                "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
                                "Accept-Language" to UserPreferences.acceptLanguageHeader(lang),
                                "Referer" to candidate,
                                "Upgrade-Insecure-Requests" to "1"
                            ),
                            warmupOrigin = nestedOrigin,
                            allowWebView = true
                        )
                    }.getOrNull()
                    if (!nestedHtml.isNullOrBlank() && hasEmbedMarkers(nestedHtml)) {
                        nestedHtml to nestedUrl
                    } else {
                        loadedHtml to candidate
                    }
                } else {
                    loadedHtml to candidate
                }
            } else {
                loadedHtml to candidate
            }

            val parsedCandidates = buildPlaylistCandidatesFromHtml(
                embedHtml = embedHtml,
                effectiveEmbedUrl = effectiveEmbedUrl,
                vixBase = vixBase,
                lang = lang
            )
            if (parsedCandidates == null) {
                lastErr = IllegalStateException(
                    "VixSrcExtractor: failed to parse video tokens or masterPlaylist from $effectiveEmbedUrl"
                )
                continue
            }

            val embedOrigin = NetworkClient.originFromUrl(effectiveEmbedUrl, vixBase)
            val baseHeaders = mapOf(
                "Referer" to effectiveEmbedUrl,
                "Accept" to "*/*",
                "Accept-Language" to UserPreferences.acceptLanguageHeader(lang),
                "User-Agent" to ua()
            )
            val withOriginHeaders = baseHeaders + ("Origin" to embedOrigin)

            if (bestFallbackUrl == null && parsedCandidates.urls.isNotEmpty()) {
                bestFallbackUrl = parsedCandidates.urls.first()
                bestFallbackHeaders = baseHeaders
                bestFallbackMeta = parsedCandidates
            }

            // Probe all candidate playlist URLs in parallel using probeOkHttpClient (no WebView stalls).
            val hit = probePlaylistCandidatesParallel(
                urls = parsedCandidates.urls,
                headerSets = listOf(baseHeaders, withOriginHeaders)
            )
            if (hit != null) {
                val qualities = parseHlsResolutions(hit.manifestBody, hit.url)
                return mapOf(
                    "playlistUrl" to hit.url,
                    "headers" to hit.headers,
                    "type" to "hls",
                    "videoId" to parsedCandidates.videoId,
                    "canPlayFHD" to parsedCandidates.canPlayFHD,
                    "provider" to "VixSrc",
                    "expires" to parsedCandidates.expires,
                    "verified" to true,
                    "qualities" to qualities
                )
            }

            lastErr = IOException("VixSrc playlist returned HTTP 403 / unplayable for $effectiveEmbedUrl")
        }

        // Single targeted WebView recovery attempt on the best candidate URL only after all fast OkHttp probes failed.
        if (!bestFallbackUrl.isNullOrBlank() && bestFallbackMeta != null) {
            if (verifyPlaylistPlayable(bestFallbackUrl, bestFallbackHeaders, allowRecovery = true)) {
                val manifestBody = NetworkClient.getCachedManifestBody(bestFallbackUrl).orEmpty()
                val qualities = parseHlsResolutions(manifestBody, bestFallbackUrl)
                return mapOf(
                    "playlistUrl" to bestFallbackUrl,
                    "headers" to bestFallbackHeaders,
                    "type" to "hls",
                    "videoId" to bestFallbackMeta.videoId,
                    "canPlayFHD" to bestFallbackMeta.canPlayFHD,
                    "provider" to "VixSrc",
                    "expires" to bestFallbackMeta.expires,
                    "verified" to true,
                    "qualities" to qualities
                )
            }
        }

        throw (lastErr ?: IOException("Failed to fetch playable VixSrc stream"))
    }

    private data class VerifiedPlaylistHit(
        val url: String,
        val headers: Map<String, String>,
        val manifestBody: String
    )

    private suspend fun probePlaylistCandidatesParallel(
        urls: List<String>,
        headerSets: List<Map<String, String>>
    ): VerifiedPlaylistHit? = coroutineScope {
        for (headersCandidate in headerSets) {
            val hits = urls.mapIndexed { idx, candidateUrl ->
                async(Dispatchers.IO) {
                    val manifest = fetchPlayableManifestFast(candidateUrl, headersCandidate)
                    if (manifest != null) idx to VerifiedPlaylistHit(candidateUrl, headersCandidate, manifest) else null
                }
            }.awaitAll().filterNotNull()
            if (hits.isNotEmpty()) {
                return@coroutineScope hits.minByOrNull { it.first }?.second
            }
        }
        null
    }

    private fun fetchPlayableManifestFast(url: String, headers: Map<String, String>): String? {
        return runCatching {
            val reqBuilder = Request.Builder().url(url).get()
            headers.forEach { (k, v) ->
                if (v.isNotBlank()) reqBuilder.header(k, v)
            }
            NetworkClient.probeOkHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val fullBody = resp.body?.string().orEmpty()
                val snippet = fullBody.trimStart()
                val valid = snippet.startsWith("#EXTM3U") || snippet.startsWith("<MPD", ignoreCase = true)
                if (valid) {
                    val finalUrl = resp.request.url.toString()
                    NetworkClient.cacheVerifiedManifest(url, fullBody, finalUrl)
                    NetworkClient.getCachedManifestBody(url) ?: fullBody
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private data class ParsedPlaylistCandidates(
        val urls: List<String>,
        val videoId: String,
        val expires: String,
        val canPlayFHD: Boolean
    )

    private fun buildPlaylistCandidatesFromHtml(
        embedHtml: String,
        effectiveEmbedUrl: String,
        vixBase: String,
        lang: String
    ): ParsedPlaylistCandidates? {
        val masterUrl = (MASTER_PLAYLIST_URL_REGEX.find(embedHtml)?.groupValues?.getOrNull(1)
            ?: STREAMS_URL_REGEX.find(embedHtml)?.groupValues?.getOrNull(1)
            ?: Regex("""['"](https?://[^'"]+/playlist/[^'"]+)['"]""").find(embedHtml)?.groupValues?.getOrNull(1))
            ?.let(::unescapeJsString)

        val masterParams = linkedMapOf<String, String>()
        MASTER_PARAMS_BLOCK_REGEX.find(embedHtml)?.groupValues?.getOrNull(1)?.let { block ->
            PARAM_ENTRY_REGEX.findAll(block).forEach { m ->
                val k = m.groupValues.getOrNull(1)?.trim().orEmpty()
                val v = (m.groupValues.getOrNull(2)?.takeIf { it.isNotEmpty() }
                    ?: m.groupValues.getOrNull(3).orEmpty()).trim()
                if (k.isNotBlank() && v.isNotBlank()) {
                    masterParams[k] = unescapeJsString(v)
                }
            }
        }

        val token = (masterParams["token"]
            ?: TOKEN_REGEX.find(embedHtml)?.groupValues?.getOrNull(1)?.let(::unescapeJsString)
            ?: masterUrl?.toHttpUrlOrNull()?.queryParameter("token")?.takeIf { it.isNotBlank() })
            ?.takeIf { it.isNotBlank() }

        val expires = (masterParams["expires"]
            ?: EXPIRES_REGEX.find(embedHtml)?.groupValues?.getOrNull(1)
            ?: masterUrl?.toHttpUrlOrNull()?.queryParameter("expires")?.takeIf { it.isNotBlank() })
            ?.takeIf { it.isNotBlank() }

        val videoId = (VIDEO_BLOCK_ID_REGEX.find(embedHtml)?.groupValues?.getOrNull(1)
            ?: FALLBACK_VIDEO_ID_REGEX.find(embedHtml)?.groupValues?.getOrNull(1)
            ?: masterUrl?.let { PLAYLIST_VIDEO_ID_REGEX.find(it)?.groupValues?.getOrNull(1) })
            ?.takeIf { it.isNotBlank() }

        val canPlayFHD = CAN_PLAY_FHD_REGEX.containsMatchIn(embedHtml) ||
            embedHtml.contains("window.canPlayFHD = true")

        val playlistOrigin = NetworkClient.originFromUrl(effectiveEmbedUrl, vixBase)
        val candidates = buildList {
            if (!masterUrl.isNullOrBlank()) {
                val baseMaster = toAbsoluteVixUrl(masterUrl, effectiveEmbedUrl)
                val parsed = baseMaster.toHttpUrlOrNull()
                if (parsed != null) {
                    fun buildWith(addB: Boolean, addLang: Boolean, addFhd: Boolean): String {
                        val b = parsed.newBuilder()
                        if (!token.isNullOrBlank() && parsed.queryParameter("token").isNullOrBlank()) {
                            b.addQueryParameter("token", token)
                        }
                        if (!expires.isNullOrBlank() && parsed.queryParameter("expires").isNullOrBlank()) {
                            b.addQueryParameter("expires", expires)
                        }
                        masterParams.forEach { (k, v) ->
                            if (k != "token" && k != "expires" && parsed.queryParameter(k).isNullOrBlank()) {
                                b.addQueryParameter(k, v)
                            }
                        }
                        if (addB && parsed.queryParameter("b").isNullOrBlank()) {
                            b.addQueryParameter("b", "1")
                        }
                        if (addLang && parsed.queryParameter("lang").isNullOrBlank()) {
                            b.addQueryParameter("lang", lang)
                        }
                        if (addFhd && canPlayFHD && parsed.queryParameter("h").isNullOrBlank()) {
                            b.addQueryParameter("h", "1")
                        }
                        return b.build().toString()
                    }
                    add(buildWith(addB = true, addLang = true, addFhd = true))
                    add(buildWith(addB = true, addLang = false, addFhd = true))
                    add(buildWith(addB = true, addLang = false, addFhd = false))
                    add(buildWith(addB = false, addLang = false, addFhd = false))
                } else {
                    add(baseMaster)
                }
            }
            if (!videoId.isNullOrBlank() && !token.isNullOrBlank() && !expires.isNullOrBlank()) {
                add(buildString {
                    append("$playlistOrigin/playlist/$videoId")
                    append("?token=$token")
                    append("&expires=$expires")
                    append("&b=1")
                    append("&lang=$lang")
                    if (canPlayFHD) append("&h=1")
                })
                add(buildString {
                    append("$playlistOrigin/playlist/$videoId")
                    append("?token=$token")
                    append("&expires=$expires")
                    append("&b=1")
                })
            }
        }.distinct()

        if (candidates.isEmpty()) return null
        return ParsedPlaylistCandidates(
            urls = candidates,
            videoId = videoId ?: "vixsrc",
            expires = expires ?: "",
            canPlayFHD = canPlayFHD
        )
    }

    fun verifyPlaylistPlayable(
        url: String,
        headers: Map<String, String>,
        allowRecovery: Boolean = false
    ): Boolean {
        if (!allowRecovery) {
            return fetchPlayableManifestFast(url, headers) != null
        }
        return runCatching {
            val reqBuilder = Request.Builder().url(url).get()
            headers.forEach { (k, v) ->
                if (v.isNotBlank()) reqBuilder.header(k, v)
            }
            NetworkClient.playerOkHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use false
                val fullBody = resp.body?.string().orEmpty()
                val snippet = fullBody.trimStart()
                val valid = snippet.startsWith("#EXTM3U") || snippet.startsWith("<MPD", ignoreCase = true)
                if (valid) {
                    NetworkClient.cacheVerifiedManifest(url, fullBody, resp.request.url.toString())
                }
                valid
            }
        }.getOrDefault(false)
    }

    private val STREAM_INF_RESOLUTION_REGEX = Regex("""RESOLUTION\s*=\s*(\d+)x(\d+)""", RegexOption.IGNORE_CASE)
    private val STREAM_INF_BANDWIDTH_REGEX = Regex("""BANDWIDTH\s*=\s*(\d+)""", RegexOption.IGNORE_CASE)

    fun parseHlsResolutions(manifestBody: String, baseUrl: String): List<Map<String, Any>> {
        if (manifestBody.isBlank() || !manifestBody.contains("#EXT-X-STREAM-INF")) return emptyList()
        val lines = manifestBody.lines()
        val byHeight = linkedMapOf<Int, Map<String, Any>>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            if (line.startsWith("#EXT-X-STREAM-INF", ignoreCase = true)) {
                val resMatch = STREAM_INF_RESOLUTION_REGEX.find(line)
                val width = resMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                val height = resMatch?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0
                val bandwidth = STREAM_INF_BANDWIDTH_REGEX.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                // Find next non-empty, non-comment URI line
                var j = i + 1
                var variantUrl: String? = null
                while (j < lines.size) {
                    val next = lines[j].trim()
                    if (next.isNotEmpty() && !next.startsWith("#")) {
                        variantUrl = toAbsoluteVixUrl(next, baseUrl)
                        break
                    }
                    j++
                }
                if (height > 0) {
                    val existing = byHeight[height]
                    val existingBw = (existing?.get("bitrate") as? Int) ?: -1
                    if (existing == null || bandwidth > existingBw) {
                        val label = when {
                            height >= 2160 -> "2160p"
                            height >= 1440 -> "1440p"
                            height >= 1000 -> "1080p"
                            height >= 700 -> "720p"
                            height >= 480 -> "480p"
                            height >= 360 -> "360p"
                            else -> "${height}p"
                        }
                        val entry = buildMap<String, Any> {
                            put("label", label)
                            put("width", width)
                            put("height", height)
                            put("bitrate", bandwidth)
                            if (!variantUrl.isNullOrBlank()) {
                                put("url", variantUrl)
                            }
                        }
                        byHeight[height] = entry
                    }
                }
                i = j
            }
            i++
        }
        return byHeight.entries
            .sortedByDescending { it.key }
            .map { it.value }
    }

    private fun unescapeJsString(raw: String): String {
        return raw
            .replace("""\/""", "/")
            .replace("""\u0026""", "&")
            .replace("""\u003d""", "=")
            .replace("""\u003D""", "=")
            .replace("&amp;", "&")
            .trim()
    }

    private fun toAbsoluteVixUrl(rawUrl: String, fallbackBase: String): String {
        val clean = unescapeJsString(rawUrl)
        return when {
            clean.startsWith("http://", ignoreCase = true) ||
                clean.startsWith("https://", ignoreCase = true) -> clean
            clean.startsWith("//") -> "https:$clean"
            clean.startsWith("/") -> "${NetworkClient.originFromUrl(fallbackBase, DEFAULT_VIXSRC_BASE)}$clean"
            else -> "${fallbackBase.trimEnd('/')}/$clean"
        }
    }

    private suspend fun executeGetWith403Bypass(
        url: String,
        headers: Map<String, String>,
        warmupOrigin: String,
        allowWebView: Boolean
    ): String {
        return try {
            executeGet(url, headers)
        } catch (err: HttpStatusException) {
            if (err.code == 403) {
                if (warmupOrigin.isNotBlank()) {
                    runCatching {
                        executeGet(
                            url = "$warmupOrigin/",
                            headers = mapOf(
                                "User-Agent" to ua(),
                                "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                                "Accept-Language" to UserPreferences.acceptLanguageHeader(),
                                "Upgrade-Insecure-Requests" to "1"
                            )
                        )
                    }
                    val retried = runCatching { executeGet(url, headers) }
                    if (retried.isSuccess) return retried.getOrThrow()
                }
                if (allowWebView) {
                    val webPage = BrowserFetchHelper.fetchHtml(
                        url = url,
                        referer = headers["Referer"],
                        isReady = { html -> hasEmbedMarkers(html) }
                    )
                    if (webPage != null && webPage.html.isNotBlank()) {
                        return webPage.html
                    }
                }
            }
            throw err
        }
    }

    private class HttpStatusException(val code: Int, message: String) : IOException(message)

    private fun executeGet(url: String, headers: Map<String, String>): String {
        val requestBuilder = Request.Builder().url(url).get()
        headers.forEach { (name, value) ->
            requestBuilder.header(name, value)
        }
        NetworkClient.probeOkHttpClient.newCall(requestBuilder.build()).execute().use { response ->
            val bodyText = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw HttpStatusException(
                    code = response.code,
                    message = "VixSrc HTTP ${response.code} ${response.message} for $url: ${bodyText.take(160)}"
                )
            }
            if (bodyText.isBlank()) {
                throw IllegalStateException("VixSrc returned an empty response body for $url")
            }
            return bodyText
        }
    }

    /**
     * Minimal dependency-free JSON object parser extracting top-level string/number/boolean fields.
     */
    private object SimpleJsonObjectParser {
        fun parseFlatStringMap(rawJson: String): Map<String, String> {
            val text = rawJson.trim()
            if (!text.startsWith("{") || !text.endsWith("}")) {
                throw IllegalStateException("Expected JSON object from VixSrc API, got: ${text.take(120)}")
            }

            val result = linkedMapOf<String, String>()
            var index = 1
            val len = text.length

            fun skipWhitespace() {
                while (index < len && text[index].isWhitespace()) index++
            }

            fun readQuotedString(): String {
                val quote = text[index++]
                val sb = StringBuilder()
                while (index < len) {
                    val ch = text[index++]
                    if (ch == '\\' && index < len) {
                        when (val esc = text[index++]) {
                            '"', '\'', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (index + 4 <= len) {
                                    val hex = text.substring(index, index + 4)
                                    hex.toIntOrNull(16)?.let { sb.append(it.toChar()) }
                                    index += 4
                                }
                            }
                            else -> sb.append(esc)
                        }
                    } else if (ch == quote) {
                        return sb.toString()
                    } else {
                        sb.append(ch)
                    }
                }
                throw IllegalStateException("Unterminated JSON string in VixSrc response")
            }

            fun skipCompositeValue(openChar: Char, closeChar: Char) {
                var depth = 0
                var inQuotes = false
                var escaped = false
                while (index < len) {
                    val c = text[index++]
                    if (inQuotes) {
                        if (escaped) {
                            escaped = false
                        } else if (c == '\\') {
                            escaped = true
                        } else if (c == '"') {
                            inQuotes = false
                        }
                    } else {
                        when (c) {
                            '"' -> inQuotes = true
                            openChar -> depth++
                            closeChar -> {
                                depth--
                                if (depth <= 0) return
                            }
                        }
                    }
                }
            }

            while (index < len) {
                skipWhitespace()
                if (index >= len || text[index] == '}') break
                if (text[index] == ',') {
                    index++
                    continue
                }
                if (text[index] != '"') {
                    index++
                    continue
                }
                val key = readQuotedString()
                skipWhitespace()
                if (index >= len || text[index] != ':') continue
                index++
                skipWhitespace()
                if (index >= len) break

                when (val ch = text[index]) {
                    '"' -> result[key] = readQuotedString()
                    '{' -> skipCompositeValue('{', '}')
                    '[' -> skipCompositeValue('[', ']')
                    else -> {
                        val start = index
                        while (index < len && text[index] != ',' && text[index] != '}' && !text[index].isWhitespace()) {
                            index++
                        }
                        val primitive = text.substring(start, index)
                        if (primitive != "null") {
                            result[key] = primitive
                        }
                    }
                }
            }
            return result
        }
    }
}
