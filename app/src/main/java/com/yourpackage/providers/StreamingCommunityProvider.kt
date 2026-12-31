package com.yourpackage.providers

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.yourpackage.core.model.AppAdapter
import com.yourpackage.core.model.Category
import com.yourpackage.core.model.Episode
import com.yourpackage.core.model.Genre
import com.yourpackage.core.model.Movie
import com.yourpackage.core.model.People
import com.yourpackage.core.model.Season
import com.yourpackage.core.model.TvShow
import com.yourpackage.core.model.Video
import com.yourpackage.core.preferences.UserPreferences
import com.yourpackage.core.provider.Provider
import com.yourpackage.extractors.VixSrcApiOnlyExtractor
import com.yourpackage.extractors.VixSrcExtractor
import com.yourpackage.network.BrowserFetchHelper
import com.yourpackage.network.NetworkClient
import com.yourpackage.network.StreamflixRepoSync
import com.yourpackage.network.StreamingCommunityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.ResponseBody
import org.jsoup.Jsoup
import retrofit2.Response
import java.io.IOException
import java.net.URI
import java.net.URLEncoder

class StreamingCommunityProvider(
    domainOverride: String? = null,
    override val language: String = "en"
) : Provider {

    override val name: String = "StreamingCommunity"

    override val baseUrl: String
        get() = "https://$currentDomain"

    override val logo: String
        get() = "$baseUrl/apple-touch-icon.png"

    private var currentDomain: String = domainOverride
        ?.takeIf { it.isNotBlank() }
        ?.let { UserPreferences.normalizeDomain(it) }
        ?: UserPreferences.streamingcommunityDomain

    @Volatile
    private var serviceDomain: String = currentDomain

    @Volatile
    private var service: StreamingCommunityService = NetworkClient.createStreamingCommunityService(baseUrl)

    fun getDomain(): String = currentDomain

    fun updateDomain(newDomain: String) {
        val clean = UserPreferences.normalizeDomain(newDomain)
        currentDomain = clean
        UserPreferences.streamingcommunityDomain = clean
        ensureServiceForCurrentDomain()
    }

    private fun ensureServiceForCurrentDomain(): StreamingCommunityService {
        if (serviceDomain != currentDomain) {
            synchronized(this) {
                if (serviceDomain != currentDomain) {
                    service = NetworkClient.createStreamingCommunityService("https://$currentDomain")
                    serviceDomain = currentDomain
                }
            }
        }
        return service
    }

    override suspend fun getHome(): List<Category> = withContext(Dispatchers.IO) {
        val pageJson = fetchInertiaPageForPaths(
            listOf("/$language", "/")
        )
        val props = pageJson.obj("props") ?: return@withContext emptyList()
        val categories = mutableListOf<Category>()

        val sliders = props.arr("sliders")
        sliders?.forEach { sliderEl ->
            val slider = sliderEl as? JsonObject ?: return@forEach
            val label = slider.str("label")
                ?: slider.str("name")
                ?: return@forEach
            val titles = slider.arr("titles") ?: return@forEach
            val items = titles.mapNotNull { parseItem(it as? JsonObject) }
            if (items.isNotEmpty()) {
                categories.add(Category(name = label, list = items))
            }
        }

        if (categories.isEmpty()) {
            val topTitles = props.arr("titles")
                ?.mapNotNull { parseItem(it as? JsonObject) }
                .orEmpty()
            if (topTitles.isNotEmpty()) {
                categories.add(Category(name = Category.FEATURED, list = topTitles))
            }
        }
        categories
    }

    override suspend fun search(query: String, page: Int): List<AppAdapter.Item> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()
        val offset = ((page - 1).coerceAtLeast(0)) * 24
        val encoded = URLEncoder.encode(trimmed, "UTF-8")

        val pageJson = fetchInertiaPageForPaths(
            listOf(
                "/$language/search?q=$encoded&offset=$offset",
                "/search?q=$encoded&offset=$offset"
            )
        )

        val props = pageJson.obj("props") ?: return@withContext emptyList()
        val titles = props.arr("titles") ?: props.obj("archive")?.arr("data")
        titles?.mapNotNull { parseItem(it as? JsonObject) }.orEmpty()
    }

    override suspend fun getMovies(page: Int): List<Movie> = withContext(Dispatchers.IO) {
        val offset = ((page - 1).coerceAtLeast(0)) * 24
        val pageJson = fetchInertiaPageForPaths(
            listOf(
                "/$language/archive?type=movie&offset=$offset",
                "/archive?type=movie&offset=$offset"
            )
        )
        val props = pageJson.obj("props") ?: return@withContext emptyList()
        val titles = props.arr("titles") ?: props.obj("archive")?.arr("data")
        titles?.mapNotNull { parseItem(it as? JsonObject) as? Movie }.orEmpty()
    }

    override suspend fun getTvShows(page: Int): List<TvShow> = withContext(Dispatchers.IO) {
        val offset = ((page - 1).coerceAtLeast(0)) * 24
        val pageJson = fetchInertiaPageForPaths(
            listOf(
                "/$language/archive?type=tv&offset=$offset",
                "/archive?type=tv&offset=$offset"
            )
        )
        val props = pageJson.obj("props") ?: return@withContext emptyList()
        val titles = props.arr("titles") ?: props.obj("archive")?.arr("data")
        titles?.mapNotNull { parseItem(it as? JsonObject) as? TvShow }.orEmpty()
    }

    override suspend fun getMovie(id: String): Movie = withContext(Dispatchers.IO) {
        val pageJson = fetchTitlePage(id)
        val props = pageJson.obj("props") ?: throw IllegalStateException("Missing props for movie $id")
        val titleObj = props.obj("title") ?: throw IllegalStateException("Missing title details for movie $id")
        val related = props.arr("related")?.mapNotNull { parseItem(it as? JsonObject) }.orEmpty()
        (parseDetailedItem(titleObj, related) as? Movie)
            ?: throw IllegalStateException("Title $id is not a movie")
    }

    override suspend fun getTvShow(id: String): TvShow = withContext(Dispatchers.IO) {
        val pageJson = fetchTitlePage(id)
        val props = pageJson.obj("props") ?: throw IllegalStateException("Missing props for TV show $id")
        val titleObj = props.obj("title") ?: throw IllegalStateException("Missing title details for TV show $id")
        val related = props.arr("related")?.mapNotNull { parseItem(it as? JsonObject) }.orEmpty()
        val loadedSeason = props.obj("loadedSeason")
        val tvShow = (parseDetailedItem(titleObj, related, loadedSeason) as? TvShow)
            ?: throw IllegalStateException("Title $id is not a TV show")
        tvShow
    }

    override suspend fun getEpisodesBySeason(seasonId: String): List<Episode> = withContext(Dispatchers.IO) {
        val clean = seasonId.trim()
        val (titleId, seasonNumber) = if (clean.contains(":")) {
            val parts = clean.split(":", limit = 2)
            parts[0] to (parts[1].toIntOrNull() ?: 1)
        } else {
            clean to 1
        }
        val pageJson = fetchInertiaPageForPaths(
            listOf(
                "/$language/titles/$titleId/season-$seasonNumber",
                "/titles/$titleId/season-$seasonNumber"
            )
        )
        val props = pageJson.obj("props") ?: return@withContext emptyList()
        val episodesArray = props.obj("loadedSeason")?.arr("episodes") ?: props.arr("episodes")
        parseEpisodes(episodesArray, seasonNumber)
    }

    override suspend fun getGenre(id: String, page: Int): Genre = withContext(Dispatchers.IO) {
        val offset = ((page - 1).coerceAtLeast(0)) * 24
        val encoded = URLEncoder.encode(id, "UTF-8")
        val pageJson = fetchInertiaPageForPaths(
            listOf(
                "/$language/archive?genre=$encoded&offset=$offset",
                "/archive?genre=$encoded&offset=$offset"
            )
        )
        val props = pageJson.obj("props")
        val titles = (props?.arr("titles") ?: props?.obj("archive")?.arr("data"))
            ?.mapNotNull { parseItem(it as? JsonObject) }
            .orEmpty()
        Genre(id = id, name = id.replaceFirstChar(Char::uppercase), shows = titles)
    }

    override suspend fun getPeople(id: String, page: Int): People = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(id, "UTF-8")
        val pageJson = fetchInertiaPageForPaths(
            listOf(
                "/$language/archive?person=$encoded",
                "/archive?person=$encoded"
            )
        )
        val props = pageJson.obj("props")
        val titles = (props?.arr("titles") ?: props?.obj("archive")?.arr("data"))
            ?.mapNotNull { parseItem(it as? JsonObject) }
            .orEmpty()
        People(id = id, name = id, filmography = titles)
    }

    override suspend fun getServers(id: String, videoType: Video.Type): List<Video.Server> = withContext(Dispatchers.IO) {
        val numericTitleId = when (videoType) {
            is Video.Type.Movie -> extractNumericId(videoType.id.ifBlank { id })
            is Video.Type.Episode -> extractNumericId(videoType.tvShow.id.ifBlank { id })
        }
        val episodeId = (videoType as? Video.Type.Episode)?.id?.takeIf { it.isNotBlank() }

        val servers = mutableListOf<Video.Server>()

        val iframeQuery = if (!episodeId.isNullOrBlank()) {
            "episode_id=$episodeId&next_episode=1"
        } else {
            "next_episode=1"
        }
        val watchQuery = if (!episodeId.isNullOrBlank()) "?e=$episodeId" else ""

        // 1. Primary path: /{lang}/iframe/{titleId} and /iframe/{titleId}
        val iframeUrlFromIframeEndpoint = runCatching {
            val resp = executeRawForPaths(
                listOf(
                    "/$language/iframe/$numericTitleId?$iframeQuery",
                    "/iframe/$numericTitleId?$iframeQuery"
                )
            )
            extractIframeSrc(resp.body, resp.finalUrl)
        }.getOrNull()

        if (!iframeUrlFromIframeEndpoint.isNullOrBlank()) {
            servers.add(
                Video.Server(
                    id = "vixcloud_iframe",
                    name = "StreamingCommunity • VixCloud",
                    src = iframeUrlFromIframeEndpoint
                )
            )
        }

        // 2. Fallback path: /{lang}/watch/{titleId} and /watch/{titleId}
        if (servers.isEmpty()) {
            val watchIframeUrl = runCatching {
                val resp = executeRawForPaths(
                    listOf(
                        "/$language/watch/$numericTitleId$watchQuery",
                        "/watch/$numericTitleId$watchQuery"
                    )
                )
                extractIframeSrc(resp.body, resp.finalUrl)
            }.getOrNull()

            if (!watchIframeUrl.isNullOrBlank()) {
                servers.add(
                    Video.Server(
                        id = "vixcloud_watch",
                        name = "StreamingCommunity • VixCloud",
                        src = watchIframeUrl
                    )
                )
            }
        }

        // 3. Direct TMDB VixSrc extractor fallback if TMDB ID is attached
        val tmdbId = when (videoType) {
            is Video.Type.Movie -> videoType.tmdbId
            is Video.Type.Episode -> videoType.tvShow.tmdbId
        }?.takeIf { it.isNotBlank() }

        if (!tmdbId.isNullOrBlank()) {
            val descriptor = when (videoType) {
                is Video.Type.Movie -> "vixsrc_tmdb:movie:$tmdbId"
                is Video.Type.Episode -> "vixsrc_tmdb:tv:$tmdbId:${videoType.season.number}:${videoType.number}"
            }
            servers.add(
                Video.Server(
                    id = "vixsrc_tmdb_fallback",
                    name = "StreamingCommunity • VixSrc (TMDB)",
                    src = descriptor
                )
            )
        }

        servers
    }

    override suspend fun getVideo(server: Video.Server): Video = withContext(Dispatchers.IO) {
        if (server.src.startsWith("vixsrc_tmdb:")) {
            return@withContext resolveVixSrcTmdbDescriptor(server.src)
        }

        val embedUrl = normalizeAbsoluteUrl(server.src, baseUrl)
        val embedResponse = executeRawUrl(url = embedUrl, referer = "$baseUrl/")
        val html = embedResponse.body
        val finalEmbedUrl = embedResponse.finalUrl.ifBlank { embedUrl }

        // Check if embed HTML contains a nested iframe (some StreamingCommunity /watch pages wrap /iframe)
        val nestedIframe = Jsoup.parse(html).selectFirst("iframe[src]")?.attr("src")?.takeIf { it.isNotBlank() }
        val (targetHtml, targetEmbedUrl) = if (nestedIframe != null && !html.contains("masterPlaylist") && !html.contains("window.video")) {
            val resolvedNested = normalizeAbsoluteUrl(nestedIframe, finalEmbedUrl)
            val nestedResp = executeRawUrl(url = resolvedNested, referer = finalEmbedUrl)
            nestedResp.body to nestedResp.finalUrl.ifBlank { resolvedNested }
        } else {
            html to finalEmbedUrl
        }

        parseEmbedVideo(targetHtml, targetEmbedUrl)
    }

    private suspend fun resolveApiOnlyFallback(
        primaryErr: Throwable,
        includeFhdOrder: List<Boolean>,
        fetcher: suspend (Boolean) -> Map<String, Any>
    ): Map<String, Any> {
        for (includeFhd in includeFhdOrder) {
            val candidate = runCatching { fetcher(includeFhd) }.getOrNull() ?: continue
            val probeUrl = candidate["playlistUrl"] as? String ?: continue
            @Suppress("UNCHECKED_CAST")
            val probeHeaders = candidate["headers"] as? Map<String, String> ?: emptyMap()
            if (VixSrcExtractor.verifyPlaylistPlayable(probeUrl, probeHeaders)) {
                val manifest = NetworkClient.getCachedManifestBody(probeUrl)
                val qualities = if (!manifest.isNullOrBlank()) {
                    VixSrcExtractor.parseHlsResolutions(manifest, probeUrl)
                } else {
                    emptyList()
                }
                return if (qualities.isNotEmpty()) {
                    candidate + mapOf("qualities" to qualities)
                } else {
                    candidate
                }
            }
        }
        throw primaryErr
    }

    private suspend fun resolveVixSrcTmdbDescriptor(descriptor: String): Video {
        val parts = descriptor.split(":")
        val mediaKind = parts.getOrNull(1).orEmpty()
        val tmdbId = parts.getOrNull(2).orEmpty()
        val langParam = language.ifBlank { UserPreferences.streamLanguage }

        val mapResult = if (mediaKind == "tv") {
            val season = parts.getOrNull(3)?.toIntOrNull() ?: 1
            val episode = parts.getOrNull(4)?.toIntOrNull() ?: 1
            runCatching {
                VixSrcExtractor.resolveTvStream(tmdbId = tmdbId, season = season, episode = episode, lang = langParam)
            }.getOrElse { primaryErr ->
                resolveApiOnlyFallback(
                    primaryErr = primaryErr,
                    includeFhdOrder = listOf(true, false)
                ) { includeFhd ->
                    VixSrcApiOnlyExtractor.resolveTvStream(
                        tmdbId = tmdbId,
                        season = season,
                        episode = episode,
                        lang = langParam,
                        includeFhd = includeFhd
                    )
                }
            }
        } else {
            runCatching {
                VixSrcExtractor.resolveMovieStream(tmdbId = tmdbId, lang = langParam)
            }.getOrElse { primaryErr ->
                resolveApiOnlyFallback(
                    primaryErr = primaryErr,
                    includeFhdOrder = listOf(true, false)
                ) { includeFhd ->
                    VixSrcApiOnlyExtractor.resolveMovieStream(
                        tmdbId = tmdbId,
                        lang = langParam,
                        includeFhd = includeFhd
                    )
                }
            }
        }

        val playlistUrl = mapResult["playlistUrl"] as? String
            ?: throw IllegalStateException("VixSrc fallback returned no playlistUrl")
        @Suppress("UNCHECKED_CAST")
        val headers = (mapResult["headers"] as? Map<String, String>).orEmpty()
        return Video(
            source = playlistUrl,
            type = "hls",
            headers = headers
        )
    }

    private fun parseEmbedVideo(html: String, embedUrl: String): Video {
        val parsedUri = runCatching { URI(embedUrl) }.getOrNull()
        val embedOrigin = if (parsedUri != null && !parsedUri.scheme.isNullOrBlank() && !parsedUri.host.isNullOrBlank()) {
            "${parsedUri.scheme}://${parsedUri.host}"
        } else {
            "https://vixcloud.co"
        }

        val token = Regex("""['"]?token['"]?\s*:\s*['"]([^'"]+)['"]""")
            .find(html)?.groupValues?.getOrNull(1)
        val expires = Regex("""['"]?expires['"]?\s*:\s*['"]?([0-9]+)['"]?""")
            .find(html)?.groupValues?.getOrNull(1)
        val canPlayFhd = html.contains("window.canPlayFHD = true") ||
            Regex("""window\.canPlayFHD\s*=\s*true""").containsMatchIn(html)

        // Pattern A: VixCloud window.masterPlaylist = { params: {...}, url: 'https://vixcloud.co/playlist/...' }
        val masterUrl = (Regex("""(?:window\.)?masterPlaylist\s*=\s*\{[\s\S]{0,1800}?\burl\s*:\s*['"]([^'"]+)['"]""")
            .find(html)?.groupValues?.getOrNull(1)
            ?: Regex("""(?:window\.)?streams\s*=\s*\[[\s\S]{0,1600}?['"]url['"]\s*:\s*['"]([^'"]+)['"]""")
                .find(html)?.groupValues?.getOrNull(1)
            ?: Regex("""['"](https?://[^'"]+/playlist/[^'"]+)['"]""").find(html)?.groupValues?.getOrNull(1))
            ?.replace("""\/""", "/")
            ?.replace("""\u0026""", "&")
            ?.replace("&amp;", "&")

        val masterParams = linkedMapOf<String, String>()
        Regex("""(?:window\.)?masterPlaylist\s*=\s*\{[\s\S]{0,1000}?\bparams\s*:\s*\{([^}]*)\}""")
            .find(html)?.groupValues?.getOrNull(1)?.let { block ->
                Regex("""['"]?([a-zA-Z0-9_]+)['"]?\s*:\s*(?:['"]([^'"]*)['"]|([0-9]+|true|false))""")
                    .findAll(block).forEach { m ->
                        val k = m.groupValues.getOrNull(1)?.trim().orEmpty()
                        val v = (m.groupValues.getOrNull(2)?.takeIf { it.isNotEmpty() }
                            ?: m.groupValues.getOrNull(3).orEmpty()).trim()
                        if (k.isNotBlank() && v.isNotBlank()) {
                            masterParams[k] = v.replace("""\/""", "/").replace("""\u0026""", "&")
                        }
                    }
            }

        val resolvedToken = masterParams["token"] ?: token
        val resolvedExpires = masterParams["expires"] ?: expires

        val videoId = Regex("""video\s*[:=]\s*\{[^}]*?\bid\s*:\s*['"]?([0-9a-zA-Z_-]+)['"]?""")
            .find(html)?.groupValues?.getOrNull(1)
            ?: Regex("""\bid\s*:\s*['"]([0-9a-zA-Z_-]+)['"]""").find(html)?.groupValues?.getOrNull(1)

        val candidatePlaylists = buildList {
            if (!masterUrl.isNullOrBlank()) {
                val baseMaster = normalizeAbsoluteUrl(masterUrl, embedOrigin)
                val parsed = baseMaster.toHttpUrlOrNull()
                if (parsed != null) {
                    fun buildWith(addB: Boolean, addFhd: Boolean): String {
                        val b = parsed.newBuilder()
                        if (!resolvedToken.isNullOrBlank() && parsed.queryParameter("token").isNullOrBlank()) {
                            b.addQueryParameter("token", resolvedToken)
                        }
                        if (!resolvedExpires.isNullOrBlank() && parsed.queryParameter("expires").isNullOrBlank()) {
                            b.addQueryParameter("expires", resolvedExpires)
                        }
                        masterParams.forEach { (k, v) ->
                            if (k != "token" && k != "expires" && parsed.queryParameter(k).isNullOrBlank()) {
                                b.addQueryParameter(k, v)
                            }
                        }
                        if (addB && parsed.queryParameter("b").isNullOrBlank()) {
                            b.addQueryParameter("b", "1")
                        }
                        if (addFhd && canPlayFhd && parsed.queryParameter("h").isNullOrBlank()) {
                            b.addQueryParameter("h", "1")
                        }
                        return b.build().toString()
                    }
                    add(buildWith(addB = true, addFhd = true))
                    add(buildWith(addB = true, addFhd = false))
                    add(buildWith(addB = false, addFhd = false))
                } else {
                    add(baseMaster)
                }
            }
            if (!videoId.isNullOrBlank() && !resolvedToken.isNullOrBlank() && !resolvedExpires.isNullOrBlank()) {
                add(buildString {
                    append("$embedOrigin/playlist/$videoId")
                    append("?token=$resolvedToken")
                    append("&expires=$resolvedExpires")
                    append("&b=1")
                    if (canPlayFhd) append("&h=1")
                })
                add(buildString {
                    append("$embedOrigin/playlist/$videoId")
                    append("?token=$resolvedToken")
                    append("&expires=$resolvedExpires")
                    append("&b=1")
                })
            }
        }.distinct()

        if (candidatePlaylists.isEmpty()) {
            throw IllegalStateException(
                "StreamingCommunityProvider: failed to extract HLS playlist tokens from embed page ($embedUrl)"
            )
        }

        val baseHeaders = mapOf(
            "Referer" to embedUrl,
            "Accept" to "*/*",
            "Accept-Language" to "en-US,en;q=0.9,it;q=0.8",
            "User-Agent" to NetworkClient.runtimeUserAgent
        )
        val withOriginHeaders = baseHeaders + ("Origin" to embedOrigin)

        var verifiedUrl: String? = null
        var verifiedHeaders: Map<String, String>? = null
        outer@ for (playlistCandidate in candidatePlaylists) {
            for (headersCandidate in listOf(baseHeaders, withOriginHeaders)) {
                if (VixSrcExtractor.verifyPlaylistPlayable(playlistCandidate, headersCandidate)) {
                    verifiedUrl = playlistCandidate
                    verifiedHeaders = headersCandidate
                    break@outer
                }
            }
        }

        if (verifiedUrl == null || verifiedHeaders == null) {
            throw IOException(
                "StreamingCommunityProvider: VixCloud playlist returned HTTP 403 / unplayable for $embedUrl"
            )
        }

        val subtitles = parseSubtitles(html, embedOrigin)
        return Video(
            source = verifiedUrl,
            subtitles = subtitles,
            type = "hls",
            headers = verifiedHeaders
        )
    }

    private fun parseSubtitles(html: String, origin: String): List<Video.Subtitle> {
        val tracksMatch = Regex("""tracks\s*[:=]\s*(\[.*?\])""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.getOrNull(1) ?: return emptyList()
        val array = runCatching { JsonParser.parseString(tracksMatch).asJsonArray }.getOrNull() ?: return emptyList()
        return array.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val kind = obj.str("kind")
            if (kind != null && !kind.equals("captions", true) && !kind.equals("subtitles", true)) {
                return@mapNotNull null
            }
            val file = obj.str("file") ?: obj.str("src") ?: return@mapNotNull null
            val label = obj.str("label") ?: obj.str("language") ?: "Subtitles"
            Video.Subtitle(
                label = label,
                file = normalizeAbsoluteUrl(file, origin),
                default = obj.bool("default") == true
            )
        }
    }

    private fun extractIframeSrc(body: String, pageUrl: String): String? {
        val trimmed = body.trim()
        if (trimmed.startsWith("{")) {
            val json = runCatching { JsonParser.parseString(trimmed).asJsonObject }.getOrNull()
            val props = json?.obj("props")
            val directSrc = props?.str("embed_url")
                ?: props?.str("iframe_url")
                ?: json?.str("src")
                ?: json?.str("url")
            if (!directSrc.isNullOrBlank()) {
                return normalizeAbsoluteUrl(directSrc, pageUrl)
            }
        }
        val doc = Jsoup.parse(body, pageUrl)
        val iframeSrc = doc.selectFirst("iframe[src]")?.attr("src")?.takeIf { it.isNotBlank() }
        if (!iframeSrc.isNullOrBlank()) {
            return normalizeAbsoluteUrl(iframeSrc, pageUrl)
        }
        // Fallback regex in case iframe URL is embedded in inline JS or data-page JSON
        val vixMatch = Regex("""https?:\\?/\\?/(?:vixcloud\.co|vixsrc\.to)/embed/[^"'\s<\\]+""")
            .find(body)?.value?.replace("""\/""", "/")
        return vixMatch
    }

    private suspend fun fetchTitlePage(id: String): JsonObject {
        return fetchInertiaPageForPaths(
            listOf(
                "/$language/titles/$id",
                "/titles/$id"
            )
        )
    }

    private data class RawResponseData(
        val code: Int,
        val body: String,
        val finalUrl: String
    )

    private fun candidateDomains(): List<String> =
        UserPreferences.allCandidateDomains(preferredFirst = currentDomain)

    private suspend fun executeRawForPaths(relativePaths: List<String>): RawResponseData {
        var lastError: Throwable? = null
        val svc = ensureServiceForCurrentDomain()
        if (UserPreferences.syncedDomains.isEmpty()) {
            runCatching { StreamflixRepoSync.syncIfNeeded() }
        }

        for (domain in candidateDomains()) {
            val domainBase = "https://$domain"
            for (path in relativePaths) {
                val normalizedPath = if (path.startsWith("/")) path else "/$path"
                val url = "$domainBase$normalizedPath"
                val attempt = runCatching {
                    val response = svc.getPage(
                        url = url,
                        headers = mapOf(
                            "User-Agent" to NetworkClient.runtimeUserAgent,
                            "Accept" to "text/html,application/xhtml+xml,application/json;q=0.9,*/*;q=0.8",
                            "Referer" to "$domainBase/"
                        )
                    )
                    if (response.code() == 403) {
                        val webResult = BrowserFetchHelper.fetchHtml(url = url, referer = "$domainBase/")
                        if (webResult != null && webResult.html.isNotBlank()) {
                            updateDomainIfStreaming(webResult.finalUrl, domain)
                            return@runCatching RawResponseData(code = 200, body = webResult.html, finalUrl = webResult.finalUrl)
                        }
                    }
                    val finalUrl = response.raw().request.url.toString()
                    val finalHost = response.raw().request.url.host
                    val bodyText = if (response.isSuccessful) {
                        response.body()?.string().orEmpty()
                    } else {
                        response.errorBody()?.string().orEmpty()
                    }
                    if (!response.isSuccessful && response.code() != 409) {
                        throw IOException("StreamingCommunity HTTP ${response.code()} for $finalUrl")
                    }
                    if (finalHost.isNotBlank() && finalHost.contains("streaming", ignoreCase = true)) {
                        if (!finalHost.equals(currentDomain, ignoreCase = true)) {
                            updateDomain(finalHost)
                        }
                    } else if (!domain.equals(currentDomain, ignoreCase = true)) {
                        updateDomain(domain)
                    }
                    RawResponseData(code = response.code(), body = bodyText, finalUrl = finalUrl)
                }
                attempt.onSuccess { return it }
                attempt.onFailure { lastError = it }
            }
        }

        throw IOException(
            "All StreamingCommunity mirrors failed (last: ${lastError?.message ?: "unknown"}). Try updating Active Domain in Addons.",
            lastError
        )
    }

    private suspend fun executeRawUrl(url: String, referer: String): RawResponseData {
        val svc = ensureServiceForCurrentDomain()
        val parsedUri = runCatching { URI(url) }.getOrNull()
        val host = parsedUri?.host.orEmpty()
        val origin = NetworkClient.originFromUrl(url)
        val headers = buildMap {
            put("User-Agent", NetworkClient.runtimeUserAgent)
            put("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
            put("Accept-Language", "en-US,en;q=0.9,it;q=0.8")
            put("Referer", referer)
            put("Upgrade-Insecure-Requests", "1")
        }

        val directAttempt = runCatching {
            var response = svc.getPage(url = url, headers = headers)
            if (response.code() == 403 && origin.isNotBlank()) {
                runCatching {
                    svc.getPage(
                        url = "$origin/",
                        headers = mapOf(
                            "User-Agent" to NetworkClient.runtimeUserAgent,
                            "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                            "Accept-Language" to "en-US,en;q=0.9,it;q=0.8"
                        )
                    )
                }
                response = svc.getPage(url = url, headers = headers)
            }
            if (response.code() == 403) {
                val webResult = BrowserFetchHelper.fetchHtml(
                    url = url,
                    referer = referer,
                    isReady = { html ->
                        html.contains("masterPlaylist") ||
                            html.contains("window.video") ||
                            html.contains("window.streams") ||
                            html.contains("<iframe", ignoreCase = true)
                    }
                )
                if (webResult != null && webResult.html.isNotBlank()) {
                    return@runCatching RawResponseData(
                        code = 200,
                        body = webResult.html,
                        finalUrl = webResult.finalUrl
                    )
                }
            }
            val finalUrl = response.raw().request.url.toString()
            val bodyText = if (response.isSuccessful) {
                response.body()?.string().orEmpty()
            } else {
                response.errorBody()?.string().orEmpty()
            }
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code()} for $finalUrl")
            }
            RawResponseData(code = response.code(), body = bodyText, finalUrl = finalUrl)
        }
        if (directAttempt.isSuccess) {
            return directAttempt.getOrThrow()
        }

        if (host.contains("streaming", ignoreCase = true) && parsedUri != null) {
            val pathWithQuery = buildString {
                append(parsedUri.rawPath.orEmpty().ifBlank { "/" })
                parsedUri.rawQuery?.takeIf { it.isNotBlank() }?.let { append("?").append(it) }
            }
            return runCatching {
                executeRawForPaths(listOf(pathWithQuery))
            }.getOrElse {
                throw (directAttempt.exceptionOrNull() ?: it)
            }
        }

        throw (directAttempt.exceptionOrNull() ?: IOException("Failed to load $url"))
    }

    private suspend fun fetchInertiaPageForPaths(relativePaths: List<String>): JsonObject {
        var lastError: Throwable? = null
        val svc = ensureServiceForCurrentDomain()
        val version = UserPreferences.streamingcommunityInertiaVersion
        if (UserPreferences.syncedDomains.isEmpty()) {
            runCatching { StreamflixRepoSync.syncIfNeeded() }
        }

        for (domain in candidateDomains()) {
            val domainBase = "https://$domain"
            val htmlNavHeaders = mapOf(
                "User-Agent" to NetworkClient.runtimeUserAgent,
                "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
                "Accept-Language" to UserPreferences.acceptLanguageHeader(),
                "Referer" to "$domainBase/",
                "Upgrade-Insecure-Requests" to "1"
            )
            val inertiaHeaders = buildMap {
                put("User-Agent", NetworkClient.runtimeUserAgent)
                put("Accept", "application/json, text/html, application/xhtml+xml")
                put("Accept-Language", UserPreferences.acceptLanguageHeader())
                put("Referer", "$domainBase/")
                if (version.isNotBlank()) {
                    put("X-Inertia", "true")
                    put("X-Inertia-Version", version)
                }
            }

            for (path in relativePaths) {
                val normalizedPath = if (path.startsWith("/")) path else "/$path"
                val url = "$domainBase$normalizedPath"
                val attempt = runCatching {
                    val firstResp = if (version.isBlank()) {
                        svc.getPage(url = url, headers = htmlNavHeaders)
                    } else {
                        svc.getPage(url = url, headers = inertiaHeaders)
                    }

                    if (firstResp.code() == 409 || firstResp.code() == 403) {
                        val htmlResp = svc.getPage(url = url, headers = htmlNavHeaders)
                        if (htmlResp.code() == 403) {
                            val webResult = BrowserFetchHelper.fetchHtml(
                                url = url,
                                referer = "$domainBase/",
                                isReady = { html -> html.contains("data-page") }
                            )
                            if (webResult != null && webResult.html.isNotBlank()) {
                                val parsed = parseInertiaPayload(webResult.html, webResult.finalUrl)
                                updateDomainIfStreaming(webResult.finalUrl, domain)
                                return@runCatching parsed
                            }
                        }
                        if (!htmlResp.isSuccessful) {
                            val err = htmlResp.errorBody()?.string().orEmpty()
                            throw IOException("StreamingCommunity HTTP ${htmlResp.code()} for $url: ${err.take(140)}")
                        }
                        val htmlBody = htmlResp.body()?.string().orEmpty()
                        val parsed = parseInertiaPayload(htmlBody, htmlResp.raw().request.url.toString())
                        persistWorkingDomain(htmlResp, domain)
                        return@runCatching parsed
                    }

                    if (!firstResp.isSuccessful) {
                        val err = firstResp.errorBody()?.string().orEmpty()
                        throw IOException("StreamingCommunity HTTP ${firstResp.code()} for $url: ${err.take(120)}")
                    }

                    val body = firstResp.body()?.string().orEmpty()
                    val parsed = parseInertiaPayload(body, firstResp.raw().request.url.toString())
                    persistWorkingDomain(firstResp, domain)
                    parsed
                }
                attempt.onSuccess { return it }
                attempt.onFailure { lastError = it }
            }
        }

        throw IOException(
            "All StreamingCommunity mirrors failed (last: ${lastError?.message ?: "unknown"}). Try updating Active Domain in Addons.",
            lastError
        )
    }

    private fun persistWorkingDomain(response: Response<*>, attemptedDomain: String) {
        val redirectedHost = response.raw().request.url.host
        val resolvedHost = if (redirectedHost.isNotBlank() && redirectedHost.contains("streaming", ignoreCase = true)) {
            redirectedHost
        } else {
            attemptedDomain
        }
        if (!resolvedHost.equals(currentDomain, ignoreCase = true)) {
            updateDomain(resolvedHost)
        }
    }

    private fun updateDomainIfStreaming(finalUrl: String, attemptedDomain: String) {
        val host = runCatching { URI(finalUrl).host }.getOrNull().orEmpty()
        val resolved = if (host.isNotBlank() && host.contains("streaming", ignoreCase = true)) {
            host
        } else {
            attemptedDomain
        }
        if (!resolved.equals(currentDomain, ignoreCase = true)) {
            updateDomain(resolved)
        }
    }

    private fun parseInertiaPayload(rawBody: String, url: String): JsonObject {
        val trimmed = rawBody.trim()
        val jsonObj = if (trimmed.startsWith("{")) {
            runCatching { JsonParser.parseString(trimmed).asJsonObject }.getOrNull()
        } else {
            val doc = Jsoup.parse(rawBody, url)
            val dataPage = doc.selectFirst("#app[data-page]")?.attr("data-page")
                ?: doc.selectFirst("[data-page]")?.attr("data-page")
            dataPage?.takeIf { it.isNotBlank() }?.let { encodedJson ->
                runCatching { JsonParser.parseString(encodedJson).asJsonObject }.getOrNull()
            }
        }

        if (jsonObj == null) {
            throw IllegalStateException(
                "StreamingCommunityProvider: unable to parse Inertia page data from $url"
            )
        }

        jsonObj.str("version")?.takeIf { it.isNotBlank() }?.let { newVersion ->
            if (newVersion != UserPreferences.streamingcommunityInertiaVersion) {
                UserPreferences.streamingcommunityInertiaVersion = newVersion
            }
        }
        return jsonObj
    }

    private fun parseItem(obj: JsonObject?): AppAdapter.Item? {
        if (obj == null) return null
        val numericId = obj.str("id") ?: return null
        val slug = obj.str("slug")
        val compoundId = if (!slug.isNullOrBlank()) "$numericId-$slug" else numericId
        val title = obj.str("name") ?: obj.str("title") ?: return null
        val type = obj.str("type").orEmpty()
        val images = obj.arr("images")
        val poster = findImageUrl(images, "poster") ?: findImageUrl(images, "cover")
        val banner = findImageUrl(images, "background")
            ?: findImageUrl(images, "cover_mobile")
            ?: findImageUrl(images, "cover")
            ?: poster
        val released = obj.str("last_air_date") ?: obj.str("release_date")
        val rating = obj.double("score")
        val quality = obj.str("quality")
        val runtime = obj.int("runtime")
        val overview = obj.str("plot")
        val tmdbId = obj.str("tmdb_id")
        val imdbId = obj.str("imdb_id")
        val genres = obj.arr("genres")?.mapNotNull { gEl ->
            val gObj = gEl as? JsonObject ?: return@mapNotNull null
            val gName = gObj.str("name") ?: return@mapNotNull null
            val gId = gObj.str("id") ?: gName.lowercase()
            Genre(id = gId, name = gName)
        }.orEmpty()

        return if (type.equals("tv", ignoreCase = true) || type.equals("series", ignoreCase = true)) {
            TvShow(
                id = compoundId,
                title = title,
                overview = overview,
                released = released,
                runtime = runtime,
                quality = quality,
                rating = rating,
                poster = poster,
                banner = banner,
                genres = genres,
                tmdbId = tmdbId,
                imdbId = imdbId
            )
        } else {
            Movie(
                id = compoundId,
                title = title,
                overview = overview,
                released = released,
                runtime = runtime,
                quality = quality,
                rating = rating,
                poster = poster,
                banner = banner,
                genres = genres,
                tmdbId = tmdbId,
                imdbId = imdbId
            )
        }
    }

    private fun parseDetailedItem(
        obj: JsonObject,
        related: List<AppAdapter.Item>,
        loadedSeason: JsonObject? = null
    ): AppAdapter.Item? {
        val base = parseItem(obj) ?: return null
        val cast = obj.arr("main_actors")?.mapNotNull { el ->
            val pObj = el as? JsonObject ?: return@mapNotNull null
            val pName = pObj.str("name") ?: return@mapNotNull null
            People(id = pObj.str("id") ?: pName, name = pName)
        }.orEmpty()
        val trailer = obj.arr("trailers")?.firstOrNull()?.let { el ->
            val tObj = el as? JsonObject
            tObj?.str("youtube_id")?.takeIf { it.isNotBlank() }?.let { "https://www.youtube.com/watch?v=$it" }
        }

        return when (base) {
            is Movie -> base.copy(
                cast = cast,
                trailer = trailer,
                recommendations = related
            )
            is TvShow -> {
                val loadedSeasonNum = loadedSeason?.int("number")
                val loadedEpisodes = parseEpisodes(loadedSeason?.arr("episodes"), loadedSeasonNum ?: 1)
                val seasons = obj.arr("seasons")?.mapNotNull { sEl ->
                    val sObj = sEl as? JsonObject ?: return@mapNotNull null
                    val sNum = sObj.int("number") ?: return@mapNotNull null
                    val sName = sObj.str("name")
                    val rawEpisodes = sObj.arr("episodes")
                    val eps = when {
                        rawEpisodes != null && rawEpisodes.size() > 0 -> parseEpisodes(rawEpisodes, sNum)
                        loadedSeasonNum == sNum -> loadedEpisodes
                        else -> emptyList()
                    }
                    Season(
                        id = "${base.id}:$sNum",
                        number = sNum,
                        title = sName ?: "Season $sNum",
                        episodes = eps
                    )
                }.orEmpty()
                base.copy(
                    seasons = seasons,
                    cast = cast,
                    trailer = trailer,
                    recommendations = related
                )
            }
            else -> base
        }
    }

    private fun parseEpisodes(episodesArray: JsonArray?, defaultSeasonNumber: Int): List<Episode> {
        if (episodesArray == null) return emptyList()
        return episodesArray.mapNotNull { el ->
            val epObj = el as? JsonObject ?: return@mapNotNull null
            val epId = epObj.str("id") ?: return@mapNotNull null
            val epNum = epObj.int("number") ?: return@mapNotNull null
            val images = epObj.arr("images")
            val poster = findImageUrl(images, "cover") ?: findImageUrl(images, "poster")
            Episode(
                id = epId,
                number = epNum,
                title = epObj.str("name") ?: "Episode $epNum",
                released = epObj.str("created_at"),
                poster = poster,
                overview = epObj.str("plot"),
                durationMinutes = epObj.int("duration"),
                seasonNumber = defaultSeasonNumber
            )
        }
    }

    private fun findImageUrl(images: JsonArray?, targetType: String): String? {
        if (images == null) return null
        for (el in images) {
            val img = el as? JsonObject ?: continue
            val type = img.str("type")
            if (type.equals(targetType, ignoreCase = true)) {
                val filename = img.str("filename") ?: continue
                if (filename.startsWith("http://", true) || filename.startsWith("https://", true)) {
                    return filename
                }
                return "https://cdn.$currentDomain/images/$filename"
            }
        }
        return null
    }

    private fun extractNumericId(id: String): String {
        val trimmed = id.trim().removePrefix("sc:")
        return trimmed.substringBefore("-").substringBefore(":").ifBlank { trimmed }
    }

    private fun normalizeAbsoluteUrl(url: String, fallbackBase: String): String {
        val clean = url.trim().replace("&amp;", "&")
        return when {
            clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true) -> clean
            clean.startsWith("//") -> "https:$clean"
            clean.startsWith("/") -> "${fallbackBase.trimEnd('/')}$clean"
            else -> "${fallbackBase.trimEnd('/')}/$clean"
        }
    }

    private fun JsonObject.obj(key: String): JsonObject? {
        val el = get(key) ?: return null
        return if (el.isJsonObject) el.asJsonObject else null
    }

    private fun JsonObject.arr(key: String): JsonArray? {
        val el = get(key) ?: return null
        return if (el.isJsonArray) el.asJsonArray else null
    }

    private fun JsonObject.str(key: String): String? {
        val el: JsonElement = get(key) ?: return null
        if (el.isJsonNull || !el.isJsonPrimitive) return null
        return el.asString.takeIf { it.isNotBlank() && it != "null" }
    }

    private fun JsonObject.int(key: String): Int? {
        val el = get(key) ?: return null
        if (el.isJsonNull || !el.isJsonPrimitive) return null
        return runCatching { el.asInt }.getOrNull() ?: el.asString.toIntOrNull()
    }

    private fun JsonObject.double(key: String): Double? {
        val el = get(key) ?: return null
        if (el.isJsonNull || !el.isJsonPrimitive) return null
        return runCatching { el.asDouble }.getOrNull() ?: el.asString.toDoubleOrNull()
    }

    private fun JsonObject.bool(key: String): Boolean? {
        val el = get(key) ?: return null
        if (el.isJsonNull || !el.isJsonPrimitive) return null
        return runCatching { el.asBoolean }.getOrNull()
    }
}
