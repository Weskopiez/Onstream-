package com.example.data.remote

import android.content.Context
import androidx.media3.common.MimeTypes
import com.example.data.model.ActiveExternalSubtitle
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.OpenSubtitleItem
import com.yourpackage.network.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

/**
 * Stremio OpenSubtitles v3 addon client:
 * https://opensubtitles-v3.strem.io/manifest.json
 *
 * Public addon endpoint requiring no API key or user login:
 * - Movies: GET /subtitles/movie/{imdbId}.json
 * - Series: GET /subtitles/series/{imdbId}:{season}:{episode}.json
 * - Downloads subtitle files directly from the returned `url` (handling `.gz` decompression
 *   and character encodings) and caches them in `cacheDir/subtitles`.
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

    private val manifestMutex = Mutex()

    @Volatile
    private var manifestVerifiedAtMs: Long = 0L

    @Volatile
    private var resolvedBaseUrl: String = DEFAULT_BASE_URL

    private val manifestProbeClient by lazy {
        NetworkClient.probeOkHttpClient.newBuilder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .writeTimeout(3, TimeUnit.SECONDS)
            .build()
    }

    private val searchCache = ConcurrentHashMap<String, CachedSearch>()
    private val subtitleCacheDir: File by lazy {
        File(context.cacheDir, "subtitles").apply {
            if (!exists()) mkdirs()
        }
    }

    companion object {
        const val MANIFEST_URL = "https://opensubtitles-v3.strem.io/manifest.json"
        const val DEFAULT_BASE_URL = "https://opensubtitles-v3.strem.io"
        private const val USER_AGENT = "OnStreamTV/1.0 (Android; OpenSubtitlesV3)"
        private const val SEARCH_CACHE_TTL_MS = 15 * 60_000L
        private const val MANIFEST_TTL_MS = 30 * 60_000L
        private const val MAX_RESULTS = 60

        /** Public Stremio OpenSubtitles v3 addon requires no API key or account. */
        fun isConfigured(): Boolean = true

        private val ISO3_TO_ISO1 = mapOf(
            "eng" to "en",
            "spa" to "es",
            "fre" to "fr",
            "fra" to "fr",
            "ita" to "it",
            "ger" to "de",
            "deu" to "de",
            "por" to "pt",
            "pob" to "pt",
            "nld" to "nl",
            "dut" to "nl",
            "rus" to "ru",
            "jpn" to "ja",
            "kor" to "ko",
            "zho" to "zh",
            "chi" to "zh",
            "zht" to "zh",
            "zhs" to "zh",
            "ara" to "ar",
            "pol" to "pl",
            "tur" to "tr",
            "swe" to "sv",
            "nor" to "no",
            "nob" to "no",
            "dan" to "da",
            "fin" to "fi",
            "ell" to "el",
            "gre" to "el",
            "heb" to "he",
            "ces" to "cs",
            "cze" to "cs",
            "ron" to "ro",
            "rum" to "ro",
            "hun" to "hu",
            "ukr" to "uk",
            "hin" to "hi",
            "ind" to "id",
            "vie" to "vi",
            "tha" to "th",
            "bul" to "bg",
            "hrv" to "hr",
            "slk" to "sk",
            "slo" to "sk",
            "slv" to "sl",
            "srp" to "sr",
            "cat" to "ca",
            "fas" to "fa",
            "per" to "fa",
            "msa" to "ms",
            "may" to "ms",
            "tgl" to "tl",
            "bos" to "bs",
            "est" to "et",
            "lav" to "lv",
            "lit" to "lt",
            "isl" to "is",
            "ice" to "is",
            "alb" to "sq",
            "sqi" to "sq",
            "mkd" to "mk",
            "mac" to "mk"
        )

        private val LANG_DISPLAY_NAMES = mapOf(
            "en" to "English",
            "es" to "Spanish",
            "fr" to "French",
            "it" to "Italian",
            "de" to "German",
            "pt" to "Portuguese",
            "nl" to "Dutch",
            "ru" to "Russian",
            "ja" to "Japanese",
            "ko" to "Korean",
            "zh" to "Chinese",
            "ar" to "Arabic",
            "pl" to "Polish",
            "tr" to "Turkish",
            "sv" to "Swedish",
            "no" to "Norwegian",
            "da" to "Danish",
            "fi" to "Finnish",
            "el" to "Greek",
            "he" to "Hebrew",
            "cs" to "Czech",
            "ro" to "Romanian",
            "hu" to "Hungarian",
            "uk" to "Ukrainian",
            "hi" to "Hindi",
            "id" to "Indonesian",
            "vi" to "Vietnamese",
            "th" to "Thai",
            "bg" to "Bulgarian",
            "hr" to "Croatian",
            "sk" to "Slovak",
            "sl" to "Slovenian",
            "sr" to "Serbian",
            "ca" to "Catalan",
            "fa" to "Persian",
            "ms" to "Malay",
            "tl" to "Tagalog",
            "bs" to "Bosnian",
            "et" to "Estonian",
            "lv" to "Latvian",
            "lt" to "Lithuanian",
            "is" to "Icelandic",
            "sq" to "Albanian",
            "mk" to "Macedonian"
        )
    }

    private suspend fun ensureBaseUrl(): String {
        val now = System.currentTimeMillis()
        if (now - manifestVerifiedAtMs in 0L until MANIFEST_TTL_MS) {
            return resolvedBaseUrl
        }
        return manifestMutex.withLock {
            val recheck = System.currentTimeMillis()
            if (recheck - manifestVerifiedAtMs in 0L until MANIFEST_TTL_MS) {
                return@withLock resolvedBaseUrl
            }
            val manifestOk = runCatching {
                val req = Request.Builder()
                    .url(MANIFEST_URL)
                    .get()
                    .header("Accept", "application/json")
                    .header("User-Agent", USER_AGENT)
                    .build()
                manifestProbeClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use false
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@use false
                    val obj = JSONObject(body)
                    val resources = obj.optJSONArray("resources") ?: JSONArray()
                    var supportsSubtitles = false
                    for (i in 0 until resources.length()) {
                        val entry = resources.opt(i)
                        val name = when (entry) {
                            is String -> entry
                            is JSONObject -> entry.optString("name", "")
                            else -> ""
                        }
                        if (name.equals("subtitles", ignoreCase = true)) {
                            supportsSubtitles = true
                            break
                        }
                    }
                    supportsSubtitles
                }
            }.getOrDefault(false)

            resolvedBaseUrl = DEFAULT_BASE_URL
            manifestVerifiedAtMs = System.currentTimeMillis()
            if (manifestOk) resolvedBaseUrl else DEFAULT_BASE_URL
        }
    }

    suspend fun searchSubtitles(
        media: MediaItem,
        episodeId: String?,
        languageFilter: String,
        forceRefresh: Boolean = false
    ): Result<List<OpenSubtitleItem>> = withContext(Dispatchers.IO) {
        val normLang = normalizeLangCode(languageFilter.trim().lowercase().ifBlank { "all" })
        val imdbId = resolveImdbId(media)
        if (imdbId.isBlank()) {
            return@withContext Result.failure(
                IOException("No IMDb ID available for this title to load OpenSubtitles v3 subtitles.")
            )
        }

        val (seasonNum, episodeNum) = parseSeasonEpisode(episodeId)
        val isSeries = media.type == MediaType.TV_SERIES
        val resourceId = if (isSeries) {
            val s = seasonNum?.takeIf { it > 0 } ?: 1
            val e = episodeNum?.takeIf { it > 0 } ?: 1
            "$imdbId:$s:$e"
        } else {
            imdbId
        }

        // Cache the full unfiltered response per media/episode so switching language chips is instant.
        val rawCacheKey = "all|$resourceId"
        val allItems = if (!forceRefresh) {
            val cached = searchCache[rawCacheKey]
            if (cached != null && System.currentTimeMillis() - cached.timestampMs < SEARCH_CACHE_TTL_MS) {
                cached.items
            } else {
                null
            }
        } else {
            null
        }

        runCatching {
            val fetched = allItems ?: run {
                val baseUrl = ensureBaseUrl()
                val stremioType = if (isSeries) "series" else "movie"
                val encodedId = encodePathSegment(resourceId)
                val endpoint = "$baseUrl/subtitles/$stremioType/$encodedId.json"
                val req = Request.Builder()
                    .url(endpoint)
                    .get()
                    .header("Accept", "application/json")
                    .header("User-Agent", USER_AGENT)
                    .build()

                val body = NetworkClient.probeOkHttpClient.newCall(req).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("OpenSubtitles v3 returned HTTP ${response.code}.")
                    }
                    response.body?.string().orEmpty()
                }
                parseAddonSubtitles(body).also { parsed ->
                    searchCache[rawCacheKey] = CachedSearch(System.currentTimeMillis(), parsed)
                }
            }

            if (normLang == "all") {
                fetched.take(MAX_RESULTS)
            } else {
                fetched.filter { item ->
                    item.language.equals(normLang, ignoreCase = true)
                }.take(MAX_RESULTS)
            }
        }
    }

    suspend fun downloadSubtitle(item: OpenSubtitleItem): Result<DownloadResult> = withContext(Dispatchers.IO) {
        if (item.downloadUrl.isBlank()) {
            return@withContext Result.failure(IOException("Subtitle download URL is missing."))
        }

        runCatching {
            val cachedVtt = File(subtitleCacheDir, "osv3_${item.fileId}.vtt")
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
            val cachedSrt = File(subtitleCacheDir, "osv3_${item.fileId}.srt")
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

            val fileRequest = Request.Builder()
                .url(item.downloadUrl)
                .get()
                .header("User-Agent", USER_AGENT)
                .build()

            val subtitleText = NetworkClient.probeOkHttpClient.newCall(fileRequest).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("Failed to download subtitle file (HTTP ${resp.code}).")
                }
                val rawBytes = resp.body?.bytes() ?: throw IOException("Downloaded subtitle file is empty.")
                if (rawBytes.isEmpty()) throw IOException("Downloaded subtitle file is empty.")

                val bytes = if (isGzipPayload(rawBytes, item.downloadUrl)) {
                    decompressGzip(rawBytes)
                } else {
                    rawBytes
                }
                decodeSubtitleBytes(bytes, item.encoding)
            }

            if (subtitleText.isBlank()) {
                throw IOException("Downloaded subtitle file is empty.")
            }

            val isVtt = subtitleText.trimStart().startsWith("WEBVTT", ignoreCase = true) ||
                item.downloadUrl.substringBefore('?').endsWith(".vtt", ignoreCase = true)
            val targetExt = if (isVtt) "vtt" else "srt"
            val mimeType = if (isVtt) MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_SUBRIP
            val outFile = File(subtitleCacheDir, "osv3_${item.fileId}.$targetExt")
            outFile.writeText(subtitleText, Charsets.UTF_8)

            DownloadResult(
                activeSubtitle = ActiveExternalSubtitle(
                    item = item,
                    localFilePath = outFile.absolutePath,
                    mimeType = mimeType
                ),
                remainingDownloads = null
            )
        }
    }

    private fun parseAddonSubtitles(body: String): List<OpenSubtitleItem> {
        if (body.isBlank()) return emptyList()
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        val array = root.optJSONArray("subtitles") ?: return emptyList()
        val perLangIndex = HashMap<String, Int>()
        val usedFileIds = HashSet<Int>()
        val out = mutableListOf<OpenSubtitleItem>()

        for (i in 0 until array.length()) {
            val entry = array.optJSONObject(i) ?: continue
            val rawUrl = entry.optString("url", "").trim()
            if (!rawUrl.startsWith("http://", ignoreCase = true) &&
                !rawUrl.startsWith("https://", ignoreCase = true)
            ) {
                continue
            }

            val rawId = entry.optString("id", "").trim().ifBlank { "sub_$i" }
            val rawLang = entry.optString("lang", "en").trim().lowercase()
            val normLang = normalizeLangCode(rawLang)
            val label = entry.optString("label", "").trim()
            val encoding = entry.optString("SubEncoding", "")
                .ifBlank { entry.optString("encoding", "") }
                .trim()
            val matchFlag = entry.optString("m", "").trim().lowercase()

            val nextIndex = (perLangIndex[rawLang] ?: 0) + 1
            perLangIndex[rawLang] = nextIndex

            val langDisplay = when (rawLang) {
                "pob" -> "Portuguese (BR)"
                "zht" -> "Chinese (Traditional)"
                "zhs" -> "Chinese (Simplified)"
                else -> LANG_DISPLAY_NAMES[normLang] ?: rawLang.uppercase()
            }
            val badgeOverride = when (rawLang) {
                "pob" -> "PT-BR"
                "zht" -> "ZH-T"
                "zhs" -> "ZH-S"
                else -> ""
            }

            val isHearingImpaired = matchFlag == "hi" ||
                label.contains("[HI]", ignoreCase = true) ||
                label.contains("SDH", ignoreCase = true) ||
                label.contains("hearing impaired", ignoreCase = true)

            val displayTitle = label.ifBlank { "$langDisplay #$nextIndex" }
            val subtitleMeta = buildList {
                add("OpenSubtitles v3")
                if (encoding.isNotBlank()) add(encoding.uppercase())
            }.joinToString(" • ")

            var fileId = derivePositiveIntId("$rawId|$rawUrl")
            while (!usedFileIds.add(fileId)) {
                fileId = ((fileId + 1) and 0x7FFFFFFF).coerceAtLeast(1)
            }

            out.add(
                OpenSubtitleItem(
                    id = rawId,
                    fileId = fileId,
                    fileName = subtitleMeta,
                    releaseName = displayTitle,
                    language = normLang,
                    isHearingImpaired = isHearingImpaired,
                    downloadUrl = rawUrl,
                    encoding = encoding,
                    badgeOverride = badgeOverride
                )
            )
        }
        return out
    }

    private fun derivePositiveIntId(seed: String): Int {
        val hash = seed.hashCode() and 0x7FFFFFFF
        return if (hash == 0) 1 else hash
    }

    private fun normalizeLangCode(raw: String): String {
        val clean = raw.trim().lowercase().substringBefore('-').substringBefore('_')
        if (clean == "all") return "all"
        return ISO3_TO_ISO1[clean] ?: if (clean.length == 2) clean else clean
    }

    private fun resolveImdbId(media: MediaItem): String {
        val direct = media.imdbId?.trim().orEmpty()
        if (direct.startsWith("tt", ignoreCase = true)) {
            return direct.lowercase()
        }
        val fromId = media.id.substringAfter(":", media.id).trim()
        return if (fromId.startsWith("tt", ignoreCase = true)) fromId.lowercase() else ""
    }

    private fun parseSeasonEpisode(episodeId: String?): Pair<Int?, Int?> {
        if (episodeId.isNullOrBlank()) return null to null
        val parts = episodeId.split(":")
        return when {
            parts.size >= 3 -> parts[1].toIntOrNull() to parts[2].toIntOrNull()
            parts.size == 2 -> parts[0].toIntOrNull() to parts[1].toIntOrNull()
            else -> null to null
        }
    }

    private fun encodePathSegment(value: String): String {
        return URLEncoder.encode(value, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
            .replace("%3A", ":")
    }

    private fun isGzipPayload(bytes: ByteArray, url: String): Boolean {
        if (bytes.size >= 2 && bytes[0] == 0x1F.toByte() && bytes[1] == 0x8B.toByte()) {
            return true
        }
        return url.substringBefore('?').endsWith(".gz", ignoreCase = true) &&
            bytes.size >= 2 && bytes[0] == 0x1F.toByte()
    }

    private fun decompressGzip(bytes: ByteArray): ByteArray {
        return runCatching {
            GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }
        }.getOrDefault(bytes)
    }

    private fun decodeSubtitleBytes(bytes: ByteArray, encodingHint: String): String {
        val utf8Strict = runCatching {
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(java.nio.ByteBuffer.wrap(bytes)).toString()
        }.getOrNull()

        val decoded = when {
            utf8Strict != null -> utf8Strict
            encodingHint.isNotBlank() -> runCatching {
                String(bytes, Charset.forName(encodingHint))
            }.getOrElse {
                runCatching { String(bytes, Charset.forName("windows-1252")) }
                    .getOrDefault(String(bytes, Charsets.UTF_8))
            }
            else -> runCatching { String(bytes, Charset.forName("windows-1252")) }
                .getOrDefault(String(bytes, Charsets.UTF_8))
        }
        return decoded.removePrefix("\uFEFF")
    }
}
