package com.example.data.remote

import com.example.data.model.ResolvedStream
import com.example.data.model.StreamFlixBackendState
import com.example.data.model.StreamFlixHealthResponse
import com.example.data.model.StreamFlixHealthStatus
import com.example.data.model.StreamFlixStreamResponse
import com.example.data.model.VideoQualityOption
import com.yourpackage.core.preferences.UserPreferences
import com.yourpackage.extractors.VixSrcApiOnlyExtractor
import com.yourpackage.extractors.VixSrcExtractor
import com.yourpackage.network.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class StreamFlixClient {

    companion object {
        fun normalizeBaseUrl(rawUrl: String): String {
            var trimmed = rawUrl.trim()
            if (trimmed.isBlank()) {
                return StreamFlixBackendState.DEFAULT_BACKEND_URL
            }
            if (!trimmed.startsWith("http://", ignoreCase = true) &&
                !trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed = "http://$trimmed"
            }
            return trimmed.trimEnd('/')
        }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private data class RawHttpResponse(
        val code: Int,
        val body: String
    )

    private class RouteNotFoundException(message: String) : IllegalStateException(message)

    suspend fun checkHealth(baseUrl: String): Result<StreamFlixHealthStatus> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = normalizeBaseUrl(baseUrl)
            val response = rawHttpGet("$cleanBase/health")
            if (response.code in 200..299) {
                val parsed = json.decodeFromString<StreamFlixHealthResponse>(response.body)
                if (parsed.status.equals("ok", ignoreCase = true)) {
                    return@runCatching StreamFlixHealthStatus(isHealthy = true, mode = "Express")
                }
            }
            // The Deno Edge Function responds with exact 404 "Not Found" for non-movie/tv paths
            if (response.code == 404 && response.body.trim() == "Not Found") {
                return@runCatching StreamFlixHealthStatus(isHealthy = true, mode = "Deno Edge")
            }
            if (response.code !in 200..299) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            StreamFlixHealthStatus(isHealthy = false, mode = "Unknown")
        }
    }

    suspend fun fetchMovieStream(
        baseUrl: String,
        tmdbId: String,
        lang: String = UserPreferences.streamLanguage,
        allowRemoteBackend: Boolean = true
    ): Result<ResolvedStream?> = withContext(Dispatchers.IO) {
        runCatching {
            if (allowRemoteBackend) {
                val cleanBase = normalizeBaseUrl(baseUrl)
                val encodedId = encodeSegment(tmdbId)
                val encodedLang = encodeSegment(lang)
                val remoteStream = runCatching {
                    fetchFirstSupportedRoute(
                        listOf(
                            "$cleanBase/movie/$encodedId?lang=$encodedLang",
                            "$cleanBase/api/stream/movie/$encodedId?lang=$encodedLang"
                        )
                    )
                }.getOrNull()
                if (remoteStream != null) {
                    return@runCatching remoteStream
                }
            }
            val extractorResult = runCatching {
                VixSrcExtractor.resolveMovieStream(tmdbId = tmdbId, lang = lang)
            }.getOrElse { primaryErr ->
                resolveApiOnlyFallback(primaryErr) { includeFhd ->
                    VixSrcApiOnlyExtractor.resolveMovieStream(
                        tmdbId = tmdbId,
                        lang = lang,
                        includeFhd = includeFhd
                    )
                }
            }
            mapExtractorResult(extractorResult, lang)
        }
    }

    suspend fun fetchTvStream(
        baseUrl: String,
        tmdbId: String,
        season: Int,
        episode: Int,
        lang: String = UserPreferences.streamLanguage,
        allowRemoteBackend: Boolean = true
    ): Result<ResolvedStream?> = withContext(Dispatchers.IO) {
        runCatching {
            if (allowRemoteBackend) {
                val cleanBase = normalizeBaseUrl(baseUrl)
                val encodedId = encodeSegment(tmdbId)
                val encodedLang = encodeSegment(lang)
                val remoteStream = runCatching {
                    fetchFirstSupportedRoute(
                        listOf(
                            "$cleanBase/tv/$encodedId/$season/$episode?lang=$encodedLang",
                            "$cleanBase/api/stream/tv/$encodedId/$season/$episode?lang=$encodedLang"
                        )
                    )
                }.getOrNull()
                if (remoteStream != null) {
                    return@runCatching remoteStream
                }
            }
            val extractorResult = runCatching {
                VixSrcExtractor.resolveTvStream(
                    tmdbId = tmdbId,
                    season = season,
                    episode = episode,
                    lang = lang
                )
            }.getOrElse { primaryErr ->
                resolveApiOnlyFallback(primaryErr) { includeFhd ->
                    VixSrcApiOnlyExtractor.resolveTvStream(
                        tmdbId = tmdbId,
                        season = season,
                        episode = episode,
                        lang = lang,
                        includeFhd = includeFhd
                    )
                }
            }
            mapExtractorResult(extractorResult, lang)
        }
    }

    private suspend fun resolveApiOnlyFallback(
        primaryErr: Throwable,
        fetcher: suspend (Boolean) -> Map<String, Any>
    ): Map<String, Any> {
        for (includeFhd in listOf(true, false)) {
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

    private fun mapExtractorResult(result: Map<String, Any>, lang: String): ResolvedStream? {
        val playlistUrl = result["playlistUrl"] as? String ?: return null
        val provider = (result["provider"] as? String)?.ifBlank { "VixSrc" } ?: "VixSrc"
        val streamType = ((result["type"] as? String) ?: "hls").uppercase()
        val isFhd = (result["canPlayFHD"] as? Boolean) == true
        @Suppress("UNCHECKED_CAST")
        val headers = (result["headers"] as? Map<*, *>)
            ?.entries
            ?.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val value = v as? String ?: return@mapNotNull null
                key to value
            }
            ?.toMap()
            ?: emptyMap()
        val qualityLabel = if (isFhd) "1080p FHD $streamType" else streamType
        val mime = if (streamType.equals("HLS", ignoreCase = true)) "application/x-mpegURL" else null
        @Suppress("UNCHECKED_CAST")
        val rawQualities = result["qualities"] as? List<Map<String, Any>> ?: emptyList()
        val parsedQualities = rawQualities.mapNotNull { entry ->
            val label = entry["label"] as? String ?: return@mapNotNull null
            VideoQualityOption(
                label = label,
                width = (entry["width"] as? Number)?.toInt() ?: 0,
                height = (entry["height"] as? Number)?.toInt() ?: 0,
                bitrate = (entry["bitrate"] as? Number)?.toInt() ?: 0,
                playlistUrl = entry["url"] as? String
            )
        }
        return ResolvedStream(
            providerName = provider,
            title = "$provider • $qualityLabel (${lang.uppercase()})",
            subtitle = if (parsedQualities.size > 1) {
                "On-Device VixSrc • ${parsedQualities.joinToString(" / ") { it.label }}"
            } else {
                "On-Device VixSrc Extractor • TMDB"
            },
            url = playlistUrl,
            isDirectPlayable = true,
            requestHeaders = headers,
            mimeType = mime,
            language = lang,
            availableQualities = parsedQualities
        )
    }

    private fun fetchFirstSupportedRoute(urls: List<String>): ResolvedStream? {
        var lastError: Throwable? = null
        for (url in urls) {
            try {
                return parseStreamResponse(url)
            } catch (e: RouteNotFoundException) {
                lastError = e
            }
        }
        if (lastError != null) throw lastError
        return null
    }

    private fun parseStreamResponse(endpointUrl: String): ResolvedStream? {
        val body = httpGet(endpointUrl)
        val parsed = json.decodeFromString<StreamFlixStreamResponse>(body)
        if (!parsed.success) {
            throw IllegalStateException(parsed.error ?: "StreamFlix lookup failed")
        }
        val data = parsed.data ?: return null
        val streamUrl = data.streamUrl?.takeIf {
            it.startsWith("http://", ignoreCase = true) ||
                it.startsWith("https://", ignoreCase = true)
        } ?: return null

        val provider = data.provider.ifBlank { "VixSrc" }
        val streamType = data.type.ifBlank { "hls" }.uppercase()
        val mime = if (streamType.equals("HLS", ignoreCase = true)) "application/x-mpegURL" else null
        return ResolvedStream(
            providerName = provider,
            title = "$provider • $streamType Stream",
            subtitle = "Remote VixSrc Server • TMDB",
            url = streamUrl,
            isDirectPlayable = true,
            requestHeaders = data.headers,
            mimeType = mime,
            language = UserPreferences.streamLanguage
        )
    }

    private fun httpGet(urlString: String): String {
        val response = rawHttpGet(urlString)
        if (response.code == 404) {
            val serverErr = runCatching {
                json.decodeFromString<StreamFlixStreamResponse>(response.body).error
            }.getOrNull()
            throw RouteNotFoundException(serverErr?.takeIf { it.isNotBlank() } ?: "HTTP 404")
        }
        if (response.code !in 200..299) {
            val serverErr = runCatching {
                json.decodeFromString<StreamFlixStreamResponse>(response.body).error
            }.getOrNull()
            throw IllegalStateException(serverErr?.takeIf { it.isNotBlank() } ?: "HTTP ${response.code}")
        }
        return response.body
    }

    private fun isLocalBridgeUrl(urlString: String): Boolean {
        val lower = urlString.lowercase()
        return lower.contains("://10.0.2.2") ||
            lower.contains("://127.0.0.1") ||
            lower.contains("://localhost")
    }

    private fun rawHttpGet(urlString: String): RawHttpResponse {
        val isLocal = isLocalBridgeUrl(urlString)
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = if (isLocal) 1_500 else 5_000
            readTimeout = if (isLocal) 4_000 else 10_000
            setRequestProperty("Accept", "application/json, text/plain, */*")
        }
        try {
            val code = connection.responseCode
            val rawBody = runCatching {
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
            return RawHttpResponse(code = code, body = rawBody)
        } finally {
            connection.disconnect()
        }
    }

    private fun encodeSegment(value: String): String {
        return URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    }
}

