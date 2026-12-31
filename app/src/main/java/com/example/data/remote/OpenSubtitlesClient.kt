package com.example.data.remote

import android.content.Context
import androidx.media3.common.MimeTypes
import com.example.BuildConfig
import com.example.data.model.ActiveExternalSubtitle
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.OpenSubtitleItem
import com.yourpackage.network.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.TreeMap
import java.util.concurrent.ConcurrentHashMap

/**
 * OpenSubtitles REST API v1 client implementing the official Stoplight specification:
 * https://opensubtitles.stoplight.io/docs/opensubtitles-api/e3750fd63a100-getting-started
 *
 * - Base URL: https://api.opensubtitles.com/api/v1 (switches to login `base_url` when authenticated)
 * - Mandatory headers: `Api-Key`, `User-Agent: OnStreamTV v1.0`, `Accept: application/json`
 * - Optional JWT authentication via `POST /login` (`Authorization: Bearer <token>`)
 * - Alphabetically sorted lowercase query parameters on `GET /subtitles` to prevent 301 redirects
 * - `POST /download` with `file_id` (and automatic plain-SRT retry if `sub_format` is rejected)
 * - Local caching for search results (15 min) and downloaded subtitle files in `cacheDir/subtitles`
 */
class OpenSubtitlesClient(private val context: Context) {

    data class DownloadResult(
        val activeSubtitle: ActiveExternalSubtitle,
        val remainingDownloads: Int?
    )

    private data class CachedSearch(
        val timestampMs: Long,
        val items: List<OpenSubtitleItem>
    )

    private data class AuthSession(
        val token: String,
        val apiBaseUrl: String,
        val allowedDownloads: Int? = null
    )

    private val authMutex = Mutex()

    @Volatile
    private var authSession: AuthSession? = null

    private val searchCache = ConcurrentHashMap<String, CachedSearch>()
    private val subtitleCacheDir: File by lazy {
        File(context.cacheDir, "subtitles").apply {
            if (!exists()) mkdirs()
        }
    }

    companion object {
        private const val DEFAULT_BASE_URL = "https://api.opensubtitles.com/api/v1"
        private const val DEFAULT_API_KEY_PLACEHOLDER = "OPENSUBTITLES_API_KEY_DEFAULT_VALUE"
        private const val DEFAULT_USERNAME_PLACEHOLDER = "OPENSUBTITLES_USERNAME_DEFAULT_VALUE"
        private const val DEFAULT_PASSWORD_PLACEHOLDER = "OPENSUBTITLES_PASSWORD_DEFAULT_VALUE"
        private const val USER_AGENT = "OnStreamTV v1.0"
        private const val SEARCH_CACHE_TTL_MS = 15 * 60_000L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun apiKey(): String {
            val raw = BuildConfig.OPENSUBTITLES_API_KEY.trim()
            return if (raw.isEmpty() || raw == DEFAULT_API_KEY_PLACEHOLDER) "" else raw
        }

        private fun username(): String {
            val raw = BuildConfig.OPENSUBTITLES_USERNAME.trim()
            return if (raw.isEmpty() || raw == DEFAULT_USERNAME_PLACEHOLDER) "" else raw
        }

        private fun password(): String {
            val raw = BuildConfig.OPENSUBTITLES_PASSWORD.trim()
            return if (raw.isEmpty() || raw == DEFAULT_PASSWORD_PLACEHOLDER) "" else raw
        }

        fun hasCredentials(): Boolean = username().isNotEmpty() && password().isNotEmpty()

        fun isConfigured(): Boolean = apiKey().isNotEmpty()
    }

    private suspend fun ensureAuthSession(apiKey: String, forceRefresh: Boolean = false): AuthSession? {
        if (!hasCredentials()) return null
        val current = authSession
        if (!forceRefresh && current != null) return current

        return authMutex.withLock {
            val rechecked = authSession
            if (!forceRefresh && rechecked != null) return@withLock rechecked

            val loginBody = JSONObject().apply {
                put("username", username())
                put("password", password())
            }.toString()

            val request = Request.Builder()
                .url("$DEFAULT_BASE_URL/login")
                .post(loginBody.toRequestBody(JSON_MEDIA_TYPE))
                .header("Api-Key", apiKey)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .build()

            NetworkClient.probeOkHttpClient.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw mapHttpError(resp.code, body, isLogin = true)
                }
                val obj = JSONObject(body)
                val token = obj.optString("token", "").trim()
                if (token.isEmpty()) {
                    throw IOException("OpenSubtitles /login did not return a JWT token.")
                }
                val rawBase = obj.optString("base_url", "").trim()
                val normalizedBase = normalizeApiBaseUrl(rawBase)
                val allowed = obj.optJSONObject("user")?.let { user ->
                    if (user.has("allowed_downloads") && !user.isNull("allowed_downloads")) {
                        user.optInt("allowed_downloads")
                    } else null
                }
                AuthSession(
                    token = token,
                    apiBaseUrl = normalizedBase,
                    allowedDownloads = allowed
                ).also { authSession = it }
            }
        }
    }

    private fun normalizeApiBaseUrl(rawBase: String): String {
        if (rawBase.isBlank()) return DEFAULT_BASE_URL
        val cleaned = rawBase
            .removePrefix("https://")
            .removePrefix("http://")
            .trim('/')
            .removeSuffix("/api/v1")
            .trim('/')
        return if (cleaned.isNotBlank()) "https://$cleaned/api/v1" else DEFAULT_BASE_URL
    }

    suspend fun searchSubtitles(
        media: MediaItem,
        episodeId: String?,
        languageFilter: String,
        forceRefresh: Boolean = false
    ): Result<List<OpenSubtitleItem>> = withContext(Dispatchers.IO) {
        val key = apiKey()
        if (key.isEmpty()) {
            return@withContext Result.failure(
                IOException("OpenSubtitles API key not set. Add OPENSUBTITLES_API_KEY in the AI Studio Secrets panel and rebuild.")
            )
        }

        val normLang = languageFilter.trim().lowercase().ifBlank { "all" }
        val (seasonNum, episodeNum) = parseSeasonEpisode(episodeId)
        val cacheKey = "${media.id}|${seasonNum ?: 0}|${episodeNum ?: 0}|$normLang"
        if (!forceRefresh) {
            val cached = searchCache[cacheKey]
            if (cached != null && System.currentTimeMillis() - cached.timestampMs < SEARCH_CACHE_TTL_MS) {
                return@withContext Result.success(cached.items)
            }
        }

        runCatching {
            val session = runCatching { ensureAuthSession(key) }.getOrNull()
            val cleanTmdb = media.tmdbId.trim().takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
            val cleanImdb = media.imdbId?.trim()?.removePrefix("tt")?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
            val cleanTitle = media.title.trim().takeIf { it.isNotEmpty() && it != "Loading…" }

            // 1. Primary lookup by TMDB ID
            var items = if (cleanTmdb != null) {
                executeSearch(
                    apiKey = key,
                    session = session,
                    mediaType = media.type,
                    tmdbId = cleanTmdb,
                    imdbId = null,
                    query = null,
                    seasonNumber = seasonNum,
                    episodeNumber = episodeNum,
                    languageFilter = normLang
                )
            } else emptyList()

            // 2. Fallback lookup by IMDb ID
            if (items.isEmpty() && cleanImdb != null) {
                items = executeSearch(
                    apiKey = key,
                    session = session,
                    mediaType = media.type,
                    tmdbId = null,
                    imdbId = cleanImdb,
                    query = null,
                    seasonNumber = seasonNum,
                    episodeNumber = episodeNum,
                    languageFilter = normLang
                )
            }

            // 3. Fallback lookup by title query if ID lookups yielded nothing
            if (items.isEmpty() && cleanTitle != null) {
                items = executeSearch(
                    apiKey = key,
                    session = session,
                    mediaType = media.type,
                    tmdbId = null,
                    imdbId = null,
                    query = cleanTitle,
                    seasonNumber = seasonNum,
                    episodeNumber = episodeNum,
                    languageFilter = normLang
                )
            }

            val deduped = items
                .distinctBy { it.fileId }
                .sortedWith(
                    compareByDescending<OpenSubtitleItem> { !it.isAiTranslated && !it.isMachineTranslated }
                        .thenByDescending { it.downloadCount }
                        .thenByDescending { it.ratings }
                )
                .take(40)

            searchCache[cacheKey] = CachedSearch(System.currentTimeMillis(), deduped)
            deduped
        }
    }

    private fun executeSearch(
        apiKey: String,
        session: AuthSession?,
        mediaType: MediaType,
        tmdbId: String?,
        imdbId: String?,
        query: String?,
        seasonNumber: Int?,
        episodeNumber: Int?,
        languageFilter: String
    ): List<OpenSubtitleItem> {
        // Per OpenSubtitles API docs: sort query params alphabetically & use lowercase values to avoid 301s.
        val params = TreeMap<String, String>()
        params["order_by"] = "download_count"
        params["order_direction"] = "desc"

        if (mediaType == MediaType.TV_SERIES) {
            params["type"] = "episode"
            when {
                tmdbId != null -> params["parent_tmdb_id"] = tmdbId
                imdbId != null -> params["parent_imdb_id"] = imdbId
                query != null -> params["query"] = query.lowercase()
            }
            if (seasonNumber != null && seasonNumber > 0) {
                params["season_number"] = seasonNumber.toString()
            }
            if (episodeNumber != null && episodeNumber > 0) {
                params["episode_number"] = episodeNumber.toString()
            }
        } else {
            params["type"] = "movie"
            when {
                tmdbId != null -> params["tmdb_id"] = tmdbId
                imdbId != null -> params["imdb_id"] = imdbId
                query != null -> params["query"] = query.lowercase()
            }
        }

        if (languageFilter != "all") {
            params["languages"] = when (languageFilter) {
                "pt" -> "pt-pt,pt-br"
                "zh" -> "zh-cn,zh-tw"
                else -> languageFilter
            }
        }

        val apiBase = session?.apiBaseUrl ?: DEFAULT_BASE_URL
        val urlBuilder = "$apiBase/subtitles".toHttpUrl().newBuilder()
        params.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }

        val requestBuilder = Request.Builder()
            .url(urlBuilder.build())
            .get()
            .header("Api-Key", apiKey)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
        if (session != null) {
            requestBuilder.header("Authorization", "Bearer ${session.token}")
        }

        NetworkClient.probeOkHttpClient.newCall(requestBuilder.build()).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw mapHttpError(response.code, body)
            }
            return parseSearchResponse(body)
        }
    }

    suspend fun downloadSubtitle(item: OpenSubtitleItem): Result<DownloadResult> = withContext(Dispatchers.IO) {
        val key = apiKey()
        if (key.isEmpty()) {
            return@withContext Result.failure(
                IOException("OpenSubtitles API key not set. Add OPENSUBTITLES_API_KEY in the AI Studio Secrets panel and rebuild.")
            )
        }

        runCatching {
            // Reuse cached local file to preserve daily OpenSubtitles download quota
            val cachedVtt = File(subtitleCacheDir, "os_${item.fileId}.vtt")
            if (cachedVtt.exists() && cachedVtt.length() > 32L) {
                return@runCatching DownloadResult(
                    activeSubtitle = ActiveExternalSubtitle(
                        item = item,
                        localFilePath = cachedVtt.absolutePath,
                        mimeType = MimeTypes.TEXT_VTT
                    ),
                    remainingDownloads = null
                )
            }
            val cachedSrt = File(subtitleCacheDir, "os_${item.fileId}.srt")
            if (cachedSrt.exists() && cachedSrt.length() > 32L) {
                return@runCatching DownloadResult(
                    activeSubtitle = ActiveExternalSubtitle(
                        item = item,
                        localFilePath = cachedSrt.absolutePath,
                        mimeType = MimeTypes.APPLICATION_SUBRIP
                    ),
                    remainingDownloads = null
                )
            }

            // Authenticate via POST /login if account credentials are provided in AI Studio Secrets
            var session = ensureAuthSession(key)

            val (downloadUrl, remaining, serverFileName) = try {
                requestDownloadLink(key, session, item, includeWebVttFormat = true)
            } catch (err: OpenSubtitlesHttpException) {
                when {
                    // Refresh expired JWT token once on 401
                    err.code == 401 && hasCredentials() -> {
                        authSession = null
                        session = ensureAuthSession(key, forceRefresh = true)
                        requestDownloadLink(key, session, item, includeWebVttFormat = true)
                    }
                    // Retry without sub_format=webvtt if the server rejects format conversion
                    (err.code == 400 || err.code == 406) &&
                        err.message.orEmpty().contains("format", ignoreCase = true) -> {
                        requestDownloadLink(key, session, item, includeWebVttFormat = false)
                    }
                    else -> throw err
                }
            }

            // Fetch actual subtitle file contents from returned temporary link
            val fileRequest = Request.Builder()
                .url(downloadUrl)
                .get()
                .header("User-Agent", USER_AGENT)
                .build()

            val subtitleText = NetworkClient.probeOkHttpClient.newCall(fileRequest).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("Failed to download subtitle file (HTTP ${resp.code}).")
                }
                val bytes = resp.body?.bytes() ?: throw IOException("Downloaded subtitle file is empty.")
                if (bytes.isEmpty()) throw IOException("Downloaded subtitle file is empty.")
                String(bytes, Charsets.UTF_8).removePrefix("\uFEFF")
            }

            val isVtt = subtitleText.trimStart().startsWith("WEBVTT", ignoreCase = true) ||
                serverFileName.endsWith(".vtt", ignoreCase = true)
            val targetExt = if (isVtt) "vtt" else "srt"
            val mimeType = if (isVtt) MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_SUBRIP
            val outFile = File(subtitleCacheDir, "os_${item.fileId}.$targetExt")
            outFile.writeText(subtitleText, Charsets.UTF_8)

            DownloadResult(
                activeSubtitle = ActiveExternalSubtitle(
                    item = item,
                    localFilePath = outFile.absolutePath,
                    mimeType = mimeType
                ),
                remainingDownloads = remaining ?: session?.allowedDownloads
            )
        }
    }

    private fun requestDownloadLink(
        apiKey: String,
        session: AuthSession?,
        item: OpenSubtitleItem,
        includeWebVttFormat: Boolean
    ): Triple<String, Int?, String> {
        val payloadJson = JSONObject().apply {
            put("file_id", item.fileId)
            if (includeWebVttFormat) {
                put("sub_format", "webvtt")
            }
        }.toString()

        val apiBase = session?.apiBaseUrl ?: DEFAULT_BASE_URL
        val reqBuilder = Request.Builder()
            .url("$apiBase/download")
            .post(payloadJson.toRequestBody(JSON_MEDIA_TYPE))
            .header("Api-Key", apiKey)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
        if (session != null) {
            reqBuilder.header("Authorization", "Bearer ${session.token}")
        }

        NetworkClient.probeOkHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw mapHttpError(resp.code, body)
            }
            val obj = JSONObject(body)
            val link = obj.optString("link", "").trim()
            if (link.isBlank()) {
                throw IOException("OpenSubtitles did not return a download link.")
            }
            val rem = if (obj.has("remaining") && !obj.isNull("remaining")) obj.optInt("remaining") else null
            val fname = obj.optString("file_name", item.fileName)
            return Triple(link, rem, fname)
        }
    }

    private fun parseSearchResponse(body: String): List<OpenSubtitleItem> {
        if (body.isBlank()) return emptyList()
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        val data = root.optJSONArray("data") ?: return emptyList()
        val out = mutableListOf<OpenSubtitleItem>()

        for (i in 0 until data.length()) {
            val entry = data.optJSONObject(i) ?: continue
            val id = entry.optString("id", i.toString())
            val attrs = entry.optJSONObject("attributes") ?: continue
            val files = attrs.optJSONArray("files") ?: continue
            if (files.length() == 0) continue
            val firstFile = files.optJSONObject(0) ?: continue
            val fileId = firstFile.optInt("file_id", 0)
            if (fileId <= 0) continue

            val fileName = firstFile.optString("file_name", "").trim()
            val releaseName = attrs.optString("release", "").trim()
            val language = attrs.optString("language", "en").trim().lowercase()
            val downloadCount = attrs.optInt("download_count", 0)
            val ratings = attrs.optDouble("ratings", 0.0).let { if (it.isNaN()) 0.0 else it }
            val hearingImpaired = attrs.optBoolean("hearing_impaired", false)
            val aiTranslated = attrs.optBoolean("ai_translated", false)
            val machineTranslated = attrs.optBoolean("machine_translated", false)
            val fps = attrs.optDouble("fps", 0.0).let { if (it.isNaN()) 0.0 else it }

            out.add(
                OpenSubtitleItem(
                    id = id,
                    fileId = fileId,
                    fileName = fileName,
                    releaseName = releaseName,
                    language = language,
                    downloadCount = downloadCount,
                    ratings = ratings,
                    isHearingImpaired = hearingImpaired,
                    isAiTranslated = aiTranslated,
                    isMachineTranslated = machineTranslated,
                    fps = fps
                )
            )
        }
        return out
    }

    private fun parseSeasonEpisode(episodeId: String?): Pair<Int?, Int?> {
        if (episodeId.isNullOrBlank()) return null to null
        val parts = episodeId.split(":")
        return if (parts.size >= 3) {
            parts[1].toIntOrNull() to parts[2].toIntOrNull()
        } else {
            null to null
        }
    }

    private class OpenSubtitlesHttpException(val code: Int, message: String) : IOException(message)

    private fun mapHttpError(code: Int, body: String, isLogin: Boolean = false): OpenSubtitlesHttpException {
        val serverMessage = runCatching {
            val obj = JSONObject(body)
            obj.optString("message", "").ifBlank { obj.optString("error", "") }
        }.getOrDefault("").trim()

        val msg = when (code) {
            401 -> when {
                isLogin -> "OpenSubtitles login failed (HTTP 401). Check OPENSUBTITLES_USERNAME and OPENSUBTITLES_PASSWORD in AI Studio Secrets."
                !hasCredentials() -> "OpenSubtitles requires login for downloads (HTTP 401). Add OPENSUBTITLES_USERNAME and OPENSUBTITLES_PASSWORD in AI Studio Secrets."
                else -> "OpenSubtitles rejected authorization (HTTP 401). Check your secrets."
            }
            403 -> "OpenSubtitles rejected the API key or User-Agent (HTTP 403). Verify OPENSUBTITLES_API_KEY in AI Studio Secrets."
            406 -> if (serverMessage.isNotBlank()) "OpenSubtitles: $serverMessage" else "OpenSubtitles download limit reached for today."
            429 -> "OpenSubtitles rate limit hit (HTTP 429). Please wait a moment and retry."
            else -> if (serverMessage.isNotBlank()) "OpenSubtitles ($code): $serverMessage" else "OpenSubtitles returned HTTP $code."
        }
        return OpenSubtitlesHttpException(code, msg)
    }
}
