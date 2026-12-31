package com.example.data.remote

import com.example.data.model.Episode
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.Season
import com.yourpackage.network.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

class CinemetaClient {

    companion object {
        const val RPDB_MANIFEST_URL = "https://cinemeta.ratingposterdb.com/manifest.json"
        const val RPDB_BASE_URL = "https://cinemeta.ratingposterdb.com"
        const val FALLBACK_BASE_URL = "https://v3-cinemeta.strem.io"

        private const val METAHUB_POSTER = "https://images.metahub.space/poster/medium/%s/img"
        private const val METAHUB_BACKGROUND = "https://images.metahub.space/background/large/%s/img"
        private const val METAHUB_LOGO = "https://images.metahub.space/logo/medium/%s/img"

        private const val USER_AGENT = "OnStreamTV/1.0 (Android; Cinemeta)"
        private const val MANIFEST_TTL_MS = 30L * 60L * 1000L

        val DEFAULT_GENRES: List<String> = listOf(
            "Action",
            "Adventure",
            "Animation",
            "Biography",
            "Comedy",
            "Crime",
            "Documentary",
            "Drama",
            "Family",
            "Fantasy",
            "History",
            "Horror",
            "Music",
            "Mystery",
            "Romance",
            "Sci-Fi",
            "Sport",
            "Thriller",
            "War",
            "Western"
        )
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val manifestMutex = Mutex()

    private val manifestProbeClient by lazy {
        NetworkClient.probeOkHttpClient.newBuilder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .writeTimeout(3, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var resolvedBaseUrl: String? = null

    @Volatile
    private var resolvedAtMs: Long = 0L

    @Volatile
    var activeSourceLabel: String = "Cinemeta"
        private set

    fun getCachedGenres(): List<String> = DEFAULT_GENRES

    suspend fun probeManifest(): String = resolveActiveBaseUrl(forceRefresh = false)

    suspend fun refreshManifest(): String = resolveActiveBaseUrl(forceRefresh = true)

    private fun freshCachedBaseUrl(): String? {
        val current = resolvedBaseUrl ?: return null
        val age = System.currentTimeMillis() - resolvedAtMs
        return if (age in 0L until MANIFEST_TTL_MS) current else null
    }

    private suspend fun resolveActiveBaseUrl(forceRefresh: Boolean): String {
        if (!forceRefresh) {
            freshCachedBaseUrl()?.let { return it }
        }
        return manifestMutex.withLock {
            if (!forceRefresh) {
                freshCachedBaseUrl()?.let { return@withLock it }
            }
            val rpdbOk = runCatching {
                val raw = executeGet(RPDB_MANIFEST_URL, manifestProbeClient)
                val manifest = json.decodeFromString<CinemetaManifestDto>(raw)
                manifest.catalogs.isNotEmpty()
            }.getOrDefault(false)

            val selected = if (rpdbOk) {
                activeSourceLabel = "Cinemeta RPDB"
                RPDB_BASE_URL
            } else {
                activeSourceLabel = "Cinemeta"
                FALLBACK_BASE_URL
            }
            resolvedBaseUrl = selected
            resolvedAtMs = System.currentTimeMillis()
            selected
        }
    }

    suspend fun fetchPopularMovies(): Result<List<MediaItem>> =
        fetchCatalog(cinemetaType = "movie", catalogId = "top")

    suspend fun fetchNewMovies(): Result<List<MediaItem>> =
        fetchCatalog(cinemetaType = "movie", catalogId = "year")

    suspend fun fetchTopRatedMovies(): Result<List<MediaItem>> =
        fetchCatalog(cinemetaType = "movie", catalogId = "imdbRating")

    suspend fun fetchPopularSeries(): Result<List<MediaItem>> =
        fetchCatalog(cinemetaType = "series", catalogId = "top")

    suspend fun fetchTopRatedSeries(): Result<List<MediaItem>> =
        fetchCatalog(cinemetaType = "series", catalogId = "imdbRating")

    suspend fun fetchCatalog(
        cinemetaType: String,
        catalogId: String,
        extraPath: String? = null
    ): Result<List<MediaItem>> = runCatching {
        val path = if (extraPath.isNullOrBlank()) {
            "/catalog/$cinemetaType/$catalogId.json"
        } else {
            "/catalog/$cinemetaType/$catalogId/$extraPath.json"
        }
        val raw = fetchWithFallback(path)
        val decoded = json.decodeFromString<CinemetaCatalogResponse>(raw)
        decoded.metas
            .mapNotNull { dto -> dto.toMediaItem(sourceLabel = activeSourceLabel, fallbackType = cinemetaType) }
            .distinctBy { it.id }
    }

    suspend fun search(query: String, genre: String?): Result<List<MediaItem>> = coroutineScope {
        val cleanQuery = query.trim()
        val cleanGenre = genre?.trim()?.takeIf { it.isNotBlank() }

        val movieExtra = when {
            cleanQuery.isNotEmpty() -> "search=${encodePathSegment(cleanQuery)}"
            cleanGenre != null -> "genre=${encodePathSegment(cleanGenre)}"
            else -> return@coroutineScope Result.success(emptyList())
        }

        val movieDeferred = async { fetchCatalog("movie", "top", movieExtra) }
        val seriesDeferred = async { fetchCatalog("series", "top", movieExtra) }

        val moviesRes = movieDeferred.await()
        val seriesRes = seriesDeferred.await()

        val merged = (moviesRes.getOrDefault(emptyList()) + seriesRes.getOrDefault(emptyList()))
            .distinctBy { it.id }
            .let { list ->
                if (cleanQuery.isNotEmpty() && cleanGenre != null) {
                    list.filter { item ->
                        item.genres.isEmpty() || item.genres.any { it.equals(cleanGenre, ignoreCase = true) }
                    }
                } else {
                    list
                }
            }

        if (merged.isEmpty() && moviesRes.isFailure && seriesRes.isFailure) {
            Result.failure(moviesRes.exceptionOrNull() ?: seriesRes.exceptionOrNull() ?: IOException("Cinemeta search failed"))
        } else {
            Result.success(merged)
        }
    }

    suspend fun fetchDetail(imdbId: String, type: MediaType): Result<MediaItem> = runCatching {
        val cleanImdb = imdbId.trim()
        require(cleanImdb.isNotBlank()) { "IMDb ID is required for Cinemeta metadata." }
        val cinemetaType = if (type == MediaType.TV_SERIES) "series" else "movie"
        val raw = fetchWithFallback("/meta/$cinemetaType/${encodePathSegment(cleanImdb)}.json")
        val decoded = json.decodeFromString<CinemetaMetaResponse>(raw)
        val meta = decoded.meta ?: throw IOException("Empty Cinemeta metadata for $cleanImdb")
        meta.toMediaItem(
            sourceLabel = activeSourceLabel,
            fallbackType = cinemetaType,
            includeEpisodes = true
        ) ?: throw IOException("Unable to map Cinemeta metadata for $cleanImdb")
    }

    private suspend fun fetchWithFallback(relativePath: String): String {
        val primaryBase = resolveActiveBaseUrl(forceRefresh = false)
        return try {
            executeGet("$primaryBase$relativePath")
        } catch (primaryError: Throwable) {
            if (primaryBase == FALLBACK_BASE_URL) throw primaryError
            // Switch to public Cinemeta v3 if RPDB returns 401/403/404 or fails.
            resolvedBaseUrl = FALLBACK_BASE_URL
            resolvedAtMs = System.currentTimeMillis()
            activeSourceLabel = "Cinemeta"
            executeGet("$FALLBACK_BASE_URL$relativePath")
        }
    }

    private suspend fun executeGet(
        url: String,
        client: okhttp3.OkHttpClient = NetworkClient.probeOkHttpClient
    ): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} for $url")
            }
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) {
                throw IOException("Empty response body for $url")
            }
            body
        }
    }

    private fun encodePathSegment(value: String): String {
        return URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")
    }

    private fun CinemetaMetaDto.toMediaItem(
        sourceLabel: String,
        fallbackType: String,
        includeEpisodes: Boolean = false
    ): MediaItem? {
        val resolvedImdbId = (id.ifBlank { imdbId.orEmpty() }).trim()
        val resolvedTitle = name.trim()
        if (resolvedImdbId.isBlank() || resolvedTitle.isBlank()) return null

        val resolvedType = MediaType.fromTmdbType(type.ifBlank { fallbackType })
        val idPrefix = if (resolvedType == MediaType.TV_SERIES) "tv" else "movie"
        val itemId = "$idPrefix:$resolvedImdbId"

        val numericTmdbId = moviedbId.asCleanString()
            ?.trim()
            ?.takeIf { it.isNotBlank() && it.all(Char::isDigit) }
            .orEmpty()

        val resolvedGenres = (genres?.takeIf { it.isNotEmpty() } ?: genre.orEmpty())
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val yearText = releaseInfo.asCleanString()
            ?.trim()
            ?.ifBlank { null }
            ?: year.asCleanString()?.trim().orEmpty()

        val ratingText = imdbRating.asCleanString()
            ?.trim()
            ?.takeIf { it.isNotBlank() && it != "0" && it != "0.0" && !it.equals("null", ignoreCase = true) }
            .orEmpty()

        val runtimeText = runtime.asCleanString()?.trim().orEmpty()
        val resolvedPoster = poster?.trim()?.takeIf { it.startsWith("http") }
            ?: String.format(METAHUB_POSTER, resolvedImdbId)
        val resolvedBackdrop = background?.trim()?.takeIf { it.startsWith("http") }
            ?: String.format(METAHUB_BACKGROUND, resolvedImdbId)
        val resolvedLogo = logo?.trim()?.takeIf { it.startsWith("http") }
            ?: String.format(METAHUB_LOGO, resolvedImdbId)

        val seasons = if (includeEpisodes && resolvedType == MediaType.TV_SERIES) {
            buildSeasons(resolvedImdbId, resolvedBackdrop)
        } else {
            emptyList()
        }

        val durationOrSeasons = when {
            resolvedType == MediaType.TV_SERIES && seasons.isNotEmpty() -> {
                val count = seasons.size
                if (count == 1) "1 Season" else "$count Seasons"
            }
            runtimeText.isNotBlank() -> runtimeText
            resolvedType == MediaType.TV_SERIES -> "Series"
            else -> ""
        }

        val directorText = director.asStringList().joinToString(", ")

        return MediaItem(
            id = itemId,
            tmdbId = numericTmdbId,
            imdbId = resolvedImdbId,
            title = resolvedTitle,
            type = resolvedType,
            year = yearText,
            rating = ratingText,
            durationOrSeasons = durationOrSeasons,
            quality = "HD",
            genres = resolvedGenres,
            backdropUrl = resolvedBackdrop,
            posterUrl = resolvedPoster,
            logoUrl = resolvedLogo,
            overview = description?.trim().orEmpty(),
            director = directorText,
            cast = cast.orEmpty().map { it.trim() }.filter { it.isNotBlank() }.take(12),
            seasons = seasons,
            sourceLabel = sourceLabel
        )
    }

    private fun CinemetaMetaDto.buildSeasons(
        imdbId: String,
        fallbackBackdrop: String
    ): List<Season> {
        val rawVideos = videos.orEmpty()
        if (rawVideos.isEmpty()) return emptyList()

        val regularVideos = rawVideos.filter { (it.season ?: 0) > 0 }
        val usableVideos = if (regularVideos.isNotEmpty()) regularVideos else rawVideos

        return usableVideos
            .groupBy { it.season ?: 1 }
            .toSortedMap()
            .map { (seasonNumber, episodeDtos) ->
                val episodes = episodeDtos
                    .sortedWith(compareBy({ it.episode ?: it.number ?: Int.MAX_VALUE }, { it.released.orEmpty() }))
                    .mapIndexed { index, dto ->
                        val epNum = dto.episode ?: dto.number ?: (index + 1)
                        val epId = dto.id?.trim()?.takeIf { it.isNotBlank() }
                            ?: "$imdbId:$seasonNumber:$epNum"
                        val epTitle = (dto.title ?: dto.name).orEmpty().trim()
                            .ifBlank { "Episode $epNum" }
                        val epThumb = dto.thumbnail?.trim()?.takeIf { it.startsWith("http") }
                            ?: fallbackBackdrop
                        val epDuration = dto.released?.trim()?.take(10).orEmpty()
                        Episode(
                            id = epId,
                            episodeNumber = epNum,
                            title = epTitle,
                            duration = epDuration,
                            thumbnail = epThumb,
                            overview = dto.overview?.trim().orEmpty()
                        )
                    }
                Season(
                    seasonNumber = seasonNumber,
                    name = if (seasonNumber == 0) "Specials" else "Season $seasonNumber",
                    episodeCount = episodes.size,
                    episodes = episodes
                )
            }
    }

    private fun JsonElement?.asCleanString(): String? {
        return when (this) {
            is JsonPrimitive -> contentOrNull?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            else -> null
        }
    }

    private fun JsonElement?.asStringList(): List<String> {
        return when (this) {
            is JsonArray -> mapNotNull { it.asCleanString() }
            is JsonPrimitive -> listOfNotNull(asCleanString())
            else -> emptyList()
        }
    }
}

@Serializable
private data class CinemetaManifestDto(
    val id: String = "",
    val name: String = "",
    val version: String = "",
    val catalogs: List<CinemetaCatalogDescriptor> = emptyList()
)

@Serializable
private data class CinemetaCatalogDescriptor(
    val type: String = "",
    val id: String = "",
    val name: String = ""
)

@Serializable
private data class CinemetaCatalogResponse(
    val metas: List<CinemetaMetaDto> = emptyList()
)

@Serializable
private data class CinemetaMetaResponse(
    val meta: CinemetaMetaDto? = null
)

@Serializable
private data class CinemetaMetaDto(
    val id: String = "",
    @SerialName("imdb_id")
    val imdbId: String? = null,
    val type: String = "",
    val name: String = "",
    val poster: String? = null,
    val background: String? = null,
    val logo: String? = null,
    val description: String? = null,
    val releaseInfo: JsonElement? = null,
    val year: JsonElement? = null,
    val imdbRating: JsonElement? = null,
    val runtime: JsonElement? = null,
    val genres: List<String>? = null,
    val genre: List<String>? = null,
    val cast: List<String>? = null,
    val director: JsonElement? = null,
    @SerialName("moviedb_id")
    val moviedbId: JsonElement? = null,
    val videos: List<CinemetaVideoDto>? = null
)

@Serializable
private data class CinemetaVideoDto(
    val id: String? = null,
    val title: String? = null,
    val name: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val number: Int? = null,
    val overview: String? = null,
    val thumbnail: String? = null,
    val released: String? = null
)
