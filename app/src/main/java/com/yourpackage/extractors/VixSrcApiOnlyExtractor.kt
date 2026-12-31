package com.yourpackage.extractors

import com.yourpackage.core.preferences.UserPreferences
import com.yourpackage.network.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.IOException
import java.net.URI
import java.net.URLDecoder

/**
 * API-only VixSrc.to stream resolver using TMDB IDs.
 *
 * Calls only `/api/movie/{tmdbId}` or `/api/tv/{tmdbId}/{season}/{episode}`,
 * which returns `src` (e.g. `/embed/170060?token=...&expires=...&lang=en&skin=vixsrc`)
 * directly without needing to fetch or bypass Cloudflare on the embed HTML page.
 */
object VixSrcApiOnlyExtractor {

    private const val DEFAULT_VIXSRC_BASE = "https://vixsrc.to"
    const val USER_AGENT = NetworkClient.USER_AGENT

    private fun currentBase(): String =
        UserPreferences.vixsrcBaseUrl.ifBlank { DEFAULT_VIXSRC_BASE }.trimEnd('/')

    private fun ua(): String = NetworkClient.runtimeUserAgent

    /**
     * Fetches the `src` embed path for a movie directly from the VixSrc JSON API.
     *
     * Example:
     * `val embedSource = VixSrcApiOnlyExtractor.getEmbedSource("550", "en")`
     * Returns e.g. `"/embed/170060?token=...&expires=...&lang=en&skin=vixsrc"`
     */
    suspend fun getEmbedSource(
        tmdbId: String,
        lang: String = UserPreferences.streamLanguage
    ): String {
        val cleanId = tmdbId.trim()
        require(cleanId.isNotEmpty()) { "VixSrcApiOnlyExtractor: tmdbId must not be blank" }
        val cleanLang = lang.trim().ifEmpty { UserPreferences.DEFAULT_STREAM_LANGUAGE }
        return fetchEmbedSource("/api/movie/$cleanId?lang=$cleanLang")
    }

    /**
     * Fetches the `src` embed path for a TV episode directly from the VixSrc JSON API.
     */
    suspend fun getTvEmbedSource(
        tmdbId: String,
        season: Int,
        episode: Int,
        lang: String = UserPreferences.streamLanguage
    ): String {
        val cleanId = tmdbId.trim()
        require(cleanId.isNotEmpty()) { "VixSrcApiOnlyExtractor: tmdbId must not be blank" }
        require(season > 0) { "VixSrcApiOnlyExtractor: season must be > 0 (got $season)" }
        require(episode > 0) { "VixSrcApiOnlyExtractor: episode must be > 0 (got $episode)" }
        val cleanLang = lang.trim().ifEmpty { UserPreferences.DEFAULT_STREAM_LANGUAGE }
        return fetchEmbedSource("/api/tv/$cleanId/$season/$episode?lang=$cleanLang")
    }

    /**
     * Resolves a playable HLS stream map for a movie using only the VixSrc JSON API.
     */
    suspend fun resolveMovieStream(
        tmdbId: String,
        lang: String = UserPreferences.streamLanguage,
        includeFhd: Boolean = true
    ): Map<String, Any> {
        val embedSource = getEmbedSource(tmdbId = tmdbId, lang = lang)
        return buildPlaylistFromEmbedSource(
            embedSource = embedSource,
            lang = lang,
            includeFhd = includeFhd
        )
    }

    /**
     * Resolves a playable HLS stream map for a TV episode using only the VixSrc JSON API.
     */
    suspend fun resolveTvStream(
        tmdbId: String,
        season: Int,
        episode: Int,
        lang: String = UserPreferences.streamLanguage,
        includeFhd: Boolean = true
    ): Map<String, Any> {
        val embedSource = getTvEmbedSource(
            tmdbId = tmdbId,
            season = season,
            episode = episode,
            lang = lang
        )
        return buildPlaylistFromEmbedSource(
            embedSource = embedSource,
            lang = lang,
            includeFhd = includeFhd
        )
    }

    /**
     * Parses `videoId`, `token`, and `expires` directly from the `src` string returned by the VixSrc API.
     */
    fun buildPlaylistFromEmbedSource(
        embedSource: String,
        lang: String = UserPreferences.streamLanguage,
        includeFhd: Boolean = true
    ): Map<String, Any> {
        val cleanSrc = embedSource.trim()
        require(cleanSrc.isNotEmpty()) { "VixSrcApiOnlyExtractor: embedSource must not be blank" }

        val base = currentBase()
        val embedUrl = if (cleanSrc.startsWith("http://", ignoreCase = true) ||
            cleanSrc.startsWith("https://", ignoreCase = true)
        ) {
            cleanSrc
        } else {
            val normalizedPath = if (cleanSrc.startsWith("/")) cleanSrc else "/$cleanSrc"
            "$base$normalizedPath"
        }

        val parsedUri = URI(embedUrl)
        val pathSegments = parsedUri.path.orEmpty().split('/').filter { it.isNotBlank() }
        val embedIdx = pathSegments.indexOfFirst { it.equals("embed", ignoreCase = true) }
        val videoId = when {
            embedIdx >= 0 && embedIdx + 1 < pathSegments.size -> pathSegments[embedIdx + 1]
            pathSegments.isNotEmpty() -> pathSegments.last()
            else -> ""
        }.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException(
                "VixSrcApiOnlyExtractor: could not extract videoId from embedSource '$embedSource'"
            )

        val queryParams = parseQueryParams(parsedUri.rawQuery.orEmpty())
        val token = queryParams["token"]?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException(
                "VixSrcApiOnlyExtractor: missing 'token' query param in embedSource '$embedSource'"
            )
        val expires = queryParams["expires"]?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException(
                "VixSrcApiOnlyExtractor: missing 'expires' query param in embedSource '$embedSource'"
            )
        val resolvedLang = queryParams["lang"]?.takeIf { it.isNotBlank() } ?: lang.trim().ifEmpty { "en" }

        val origin = NetworkClient.originFromUrl(embedUrl, base)
        val playlistUrl = buildString {
            append("$origin/playlist/$videoId")
            append("?token=$token")
            append("&expires=$expires")
            append("&b=1")
            append("&lang=$resolvedLang")
            if (includeFhd) {
                append("&h=1")
            }
        }

        val headers = mapOf(
            "Referer" to embedUrl,
            "Accept" to "*/*",
            "Accept-Language" to UserPreferences.acceptLanguageHeader(resolvedLang),
            "User-Agent" to ua()
        )

        return mapOf(
            "embedSource" to cleanSrc,
            "embedUrl" to embedUrl,
            "playlistUrl" to playlistUrl,
            "headers" to headers,
            "type" to "hls",
            "videoId" to videoId,
            "canPlayFHD" to includeFhd,
            "provider" to "VixSrc",
            "expires" to expires
        )
    }

    private suspend fun fetchEmbedSource(apiPath: String): String = withContext(Dispatchers.IO) {
        val base = currentBase()
        val apiUrl = "$base$apiPath"
        val request = Request.Builder()
            .url(apiUrl)
            .get()
            .header("User-Agent", ua())
            .header("Accept", "application/json, text/plain, */*")
            .header("Accept-Language", UserPreferences.acceptLanguageHeader())
            .header("Origin", base)
            .header("Referer", "$base/")
            .build()

        NetworkClient.probeOkHttpClient.newCall(request).execute().use { response ->
            val bodyText = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException(
                    "VixSrc API HTTP ${response.code} ${response.message} for $apiUrl: ${bodyText.take(160)}"
                )
            }
            if (bodyText.isBlank()) {
                throw IllegalStateException("VixSrc API returned empty body for $apiUrl")
            }
            val parsed = parseSrcFieldFromJson(bodyText)
            parsed?.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException(
                    "VixSrc API response missing 'src' field (body=${bodyText.take(180)})"
                )
        }
    }

    private fun parseQueryParams(rawQuery: String): Map<String, String> {
        if (rawQuery.isBlank()) return emptyMap()
        val result = linkedMapOf<String, String>()
        rawQuery.replace("&amp;", "&").split('&').forEach { pair ->
            if (pair.isBlank()) return@forEach
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val rawKey = pair.substring(0, idx)
                val rawVal = pair.substring(idx + 1)
                val key = runCatching { URLDecoder.decode(rawKey, "UTF-8") }.getOrDefault(rawKey)
                result[key] = rawVal
            }
        }
        return result
    }

    private fun parseSrcFieldFromJson(rawJson: String): String? {
        val regex = Regex(""""src"\s*:\s*"((?:[^"\\]|\\.)*)"""")
        val rawValue = regex.find(rawJson)?.groupValues?.getOrNull(1) ?: return null
        return rawValue
            .replace("""\/""", "/")
            .replace("""\"""", "\"")
            .replace("""\\""", "\\")
            .replace("""\u0026""", "&")
            .replace("""\u003d""", "=")
            .replace("&amp;", "&")
    }
}
