package com.example.data.remote

import com.example.BuildConfig
import com.example.data.model.Episode
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.Season
import com.yourpackage.network.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.io.IOException
import java.util.Locale

class TmdbApiKeyMissingException(
    message: String = "TMDB API key not set. Add TMDB_API_KEY in the AI Studio Secrets panel."
) : IllegalStateException(message)

class TmdbClient {

    companion object {
        const val API_BASE_URL = "https://api.themoviedb.org/3"
        const val POSTER_BASE_URL = "https://image.tmdb.org/t/p/w500"
        const val BACKDROP_BASE_URL = "https://image.tmdb.org/t/p/w1280"
        const val STILL_BASE_URL = "https://image.tmdb.org/t/p/w300"
        const val DEFAULT_API_KEY_PLACEHOLDER = "TMDB_API_KEY_DEFAULT_VALUE"

        fun isApiKeyConfigured(): Boolean {
            val key = BuildConfig.TMDB_API_KEY.trim()
            return key.isNotEmpty() && key != DEFAULT_API_KEY_PLACEHOLDER
        }

        fun buildPosterUrl(path: String?): String {
            val clean = path?.trim().orEmpty()
            return if (clean.isEmpty()) "" else if (clean.startsWith("http")) clean else "$POSTER_BASE_URL$clean"
        }

        fun buildBackdropUrl(path: String?, fallbackPosterPath: String? = null): String {
            val clean = path?.trim().orEmpty()
            if (clean.isNotEmpty()) {
                return if (clean.startsWith("http")) clean else "$BACKDROP_BASE_URL$clean"
            }
            return buildPosterUrl(fallbackPosterPath)
        }

        fun buildStillUrl(path: String?, fallbackBackdrop: String = ""): String {
            val clean = path?.trim().orEmpty()
            if (clean.isNotEmpty()) {
                return if (clean.startsWith("http")) clean else "$STILL_BASE_URL$clean"
            }
            return fallbackBackdrop
        }

        private val DEFAULT_MOVIE_GENRES = mapOf(
            28 to "Action",
            12 to "Adventure",
            16 to "Animation",
            35 to "Comedy",
            80 to "Crime",
            99 to "Documentary",
            18 to "Drama",
            10751 to "Family",
            14 to "Fantasy",
            36 to "History",
            27 to "Horror",
            10402 to "Music",
            9648 to "Mystery",
            10749 to "Romance",
            878 to "Sci-Fi",
            10770 to "TV Movie",
            53 to "Thriller",
            10752 to "War",
            37 to "Western"
        )

        private val DEFAULT_TV_GENRES = mapOf(
            10759 to "Action & Adventure",
            16 to "Animation",
            35 to "Comedy",
            80 to "Crime",
            99 to "Documentary",
            18 to "Drama",
            10751 to "Family",
            10762 to "Kids",
            9648 to "Mystery",
            10763 to "News",
            10764 to "Reality",
            10765 to "Sci-Fi & Fantasy",
            10766 to "Soap",
            10767 to "Talk",
            10768 to "War & Politics",
            37 to "Western"
        )
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Volatile
    private var genreMap: Map<Int, String> = DEFAULT_MOVIE_GENRES + DEFAULT_TV_GENRES

    @Serializable
    private data class TmdbListResponse(
        val page: Int = 1,
        val results: List<TmdbTitleDto> = emptyList()
    )

    @Serializable
    private data class TmdbGenreListResponse(
        val genres: List<TmdbGenreDto> = emptyList()
    )

    @Serializable
    private data class TmdbGenreDto(
        val id: Int = 0,
        val name: String = ""
    )

    @Serializable
    private data class TmdbTitleDto(
        val id: Int = 0,
        @SerialName("media_type") val mediaType: String? = null,
        val title: String? = null,
        val name: String? = null,
        val overview: String? = null,
        @SerialName("poster_path") val posterPath: String? = null,
        @SerialName("backdrop_path") val backdropPath: String? = null,
        @SerialName("release_date") val releaseDate: String? = null,
        @SerialName("first_air_date") val firstAirDate: String? = null,
        @SerialName("vote_average") val voteAverage: Double = 0.0,
        @SerialName("genre_ids") val genreIds: List<Int> = emptyList()
    )

    @Serializable
    private data class TmdbDetailDto(
        val id: Int = 0,
        val title: String? = null,
        val name: String? = null,
        val overview: String? = null,
        @SerialName("poster_path") val posterPath: String? = null,
        @SerialName("backdrop_path") val backdropPath: String? = null,
        @SerialName("release_date") val releaseDate: String? = null,
        @SerialName("first_air_date") val firstAirDate: String? = null,
        @SerialName("vote_average") val voteAverage: Double = 0.0,
        val runtime: Int? = null,
        @SerialName("number_of_seasons") val numberOfSeasons: Int? = null,
        @SerialName("episode_run_time") val episodeRunTime: List<Int> = emptyList(),
        val genres: List<TmdbGenreDto> = emptyList(),
        val seasons: List<TmdbSeasonSummaryDto> = emptyList(),
        @SerialName("created_by") val createdBy: List<TmdbCreatorDto> = emptyList(),
        val credits: TmdbCreditsDto? = null,
        @SerialName("external_ids") val externalIds: TmdbExternalIdsDto? = null
    )

    @Serializable
    private data class TmdbSeasonSummaryDto(
        val id: Int = 0,
        val name: String = "",
        @SerialName("season_number") val seasonNumber: Int = 0,
        @SerialName("episode_count") val episodeCount: Int = 0
    )

    @Serializable
    private data class TmdbCreatorDto(
        val name: String = ""
    )

    @Serializable
    private data class TmdbCreditsDto(
        val cast: List<TmdbCastDto> = emptyList(),
        val crew: List<TmdbCrewDto> = emptyList()
    )

    @Serializable
    private data class TmdbCastDto(
        val name: String = ""
    )

    @Serializable
    private data class TmdbCrewDto(
        val name: String = "",
        val job: String = ""
    )

    @Serializable
    private data class TmdbExternalIdsDto(
        @SerialName("imdb_id") val imdbId: String? = null
    )

    @Serializable
    private data class TmdbSeasonDetailDto(
        @SerialName("season_number") val seasonNumber: Int = 1,
        val name: String = "",
        val episodes: List<TmdbEpisodeDto> = emptyList()
    )

    @Serializable
    private data class TmdbEpisodeDto(
        val id: Int = 0,
        @SerialName("episode_number") val episodeNumber: Int = 1,
        val name: String = "",
        val overview: String = "",
        val runtime: Int? = null,
        @SerialName("still_path") val stillPath: String? = null
    )

    fun getCachedGenres(): List<String> {
        return genreMap.values.distinct().sorted()
    }

    suspend fun refreshGenres(language: String = "en-US"): Result<Map<Int, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val movieBody = executeGet("/genre/movie/list", mapOf("language" to language))
            val tvBody = executeGet("/genre/tv/list", mapOf("language" to language))
            val movieGenres = json.decodeFromString<TmdbGenreListResponse>(movieBody).genres
            val tvGenres = json.decodeFromString<TmdbGenreListResponse>(tvBody).genres
            val merged = LinkedHashMap<Int, String>(genreMap)
            (movieGenres + tvGenres).forEach { g ->
                if (g.id > 0 && g.name.isNotBlank()) {
                    merged[g.id] = g.name
                }
            }
            genreMap = merged
            merged
        }
    }

    suspend fun fetchTrending(language: String = "en-US"): Result<List<MediaItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val body = executeGet("/trending/all/week", mapOf("language" to language))
            val response = json.decodeFromString<TmdbListResponse>(body)
            response.results.mapNotNull { dto ->
                val type = when {
                    dto.mediaType.equals("tv", ignoreCase = true) -> MediaType.TV_SERIES
                    dto.mediaType.equals("movie", ignoreCase = true) -> MediaType.MOVIE
                    else -> return@mapNotNull null
                }
                dto.toMediaItem(type)
            }
        }
    }

    suspend fun fetchPopularMovies(language: String = "en-US"): Result<List<MediaItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val body = executeGet("/movie/popular", mapOf("language" to language, "page" to "1"))
            json.decodeFromString<TmdbListResponse>(body).results.mapNotNull { it.toMediaItem(MediaType.MOVIE) }
        }
    }

    suspend fun fetchPopularTv(language: String = "en-US"): Result<List<MediaItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val body = executeGet("/tv/popular", mapOf("language" to language, "page" to "1"))
            json.decodeFromString<TmdbListResponse>(body).results.mapNotNull { it.toMediaItem(MediaType.TV_SERIES) }
        }
    }

    suspend fun fetchTopRatedMovies(language: String = "en-US"): Result<List<MediaItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val body = executeGet("/movie/top_rated", mapOf("language" to language, "page" to "1"))
            json.decodeFromString<TmdbListResponse>(body).results.mapNotNull { it.toMediaItem(MediaType.MOVIE) }
        }
    }

    suspend fun fetchTopRatedTv(language: String = "en-US"): Result<List<MediaItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val body = executeGet("/tv/top_rated", mapOf("language" to language, "page" to "1"))
            json.decodeFromString<TmdbListResponse>(body).results.mapNotNull { it.toMediaItem(MediaType.TV_SERIES) }
        }
    }

    suspend fun searchMulti(query: String, language: String = "en-US"): Result<List<MediaItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@runCatching emptyList()
            val body = executeGet(
                "/search/multi",
                mapOf(
                    "query" to trimmed,
                    "include_adult" to "false",
                    "language" to language,
                    "page" to "1"
                )
            )
            json.decodeFromString<TmdbListResponse>(body).results.mapNotNull { dto ->
                val type = when {
                    dto.mediaType.equals("tv", ignoreCase = true) -> MediaType.TV_SERIES
                    dto.mediaType.equals("movie", ignoreCase = true) -> MediaType.MOVIE
                    else -> return@mapNotNull null
                }
                dto.toMediaItem(type)
            }
        }
    }

    suspend fun discoverByGenre(
        genreName: String,
        language: String = "en-US"
    ): Result<List<MediaItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val genreId = genreMap.entries.firstOrNull {
                it.value.equals(genreName, ignoreCase = true)
            }?.key ?: return@runCatching emptyList()

            val movies = runCatching {
                val body = executeGet(
                    "/discover/movie",
                    mapOf("with_genres" to genreId.toString(), "language" to language, "sort_by" to "popularity.desc")
                )
                json.decodeFromString<TmdbListResponse>(body).results.mapNotNull { it.toMediaItem(MediaType.MOVIE) }
            }.getOrDefault(emptyList())

            val tv = runCatching {
                val body = executeGet(
                    "/discover/tv",
                    mapOf("with_genres" to genreId.toString(), "language" to language, "sort_by" to "popularity.desc")
                )
                json.decodeFromString<TmdbListResponse>(body).results.mapNotNull { it.toMediaItem(MediaType.TV_SERIES) }
            }.getOrDefault(emptyList())

            (movies.take(15) + tv.take(15)).distinctBy { it.id }
        }
    }

    suspend fun fetchDetail(
        tmdbId: String,
        type: MediaType,
        language: String = "en-US"
    ): Result<MediaItem> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = tmdbId.trim()
            val path = if (type == MediaType.TV_SERIES) "/tv/$cleanId" else "/movie/$cleanId"
            val body = executeGet(
                path,
                mapOf(
                    "language" to language,
                    "append_to_response" to "credits,external_ids"
                )
            )
            val dto = json.decodeFromString<TmdbDetailDto>(body)
            val title = (if (type == MediaType.TV_SERIES) dto.name else dto.title)
                ?.takeIf { it.isNotBlank() }
                ?: dto.title
                ?: dto.name
                ?: "Untitled"
            val dateStr = if (type == MediaType.TV_SERIES) dto.firstAirDate else dto.releaseDate
            val year = dateStr?.take(4).orEmpty()
            val rating = if (dto.voteAverage > 0.0) {
                String.format(Locale.US, "%.1f", dto.voteAverage)
            } else ""
            val durationOrSeasons = if (type == MediaType.TV_SERIES) {
                val count = dto.numberOfSeasons ?: dto.seasons.count { it.seasonNumber > 0 }
                if (count > 0) "$count ${if (count == 1) "Season" else "Seasons"}" else "Series"
            } else {
                dto.runtime?.takeIf { it > 0 }?.let { "${it}m" } ?: "Movie"
            }
            val director = if (type == MediaType.TV_SERIES) {
                dto.createdBy.firstOrNull()?.name.orEmpty()
            } else {
                dto.credits?.crew?.firstOrNull { it.job.equals("Director", ignoreCase = true) }?.name.orEmpty()
            }
            val cast = dto.credits?.cast?.take(8)?.map { it.name }.orEmpty()
            val backdropUrl = buildBackdropUrl(dto.backdropPath, dto.posterPath)
            val posterUrl = buildPosterUrl(dto.posterPath)

            val seasons = if (type == MediaType.TV_SERIES) {
                val validSeasons = dto.seasons.filter { it.seasonNumber > 0 }.sortedBy { it.seasonNumber }
                val firstSeasonNum = validSeasons.firstOrNull()?.seasonNumber
                val firstSeasonEpisodes = if (firstSeasonNum != null) {
                    fetchSeasonEpisodes(cleanId, firstSeasonNum, backdropUrl, language).getOrDefault(emptyList())
                } else emptyList()

                validSeasons.map { s ->
                    Season(
                        seasonNumber = s.seasonNumber,
                        name = s.name.ifBlank { "Season ${s.seasonNumber}" },
                        episodeCount = s.episodeCount,
                        episodes = if (s.seasonNumber == firstSeasonNum) firstSeasonEpisodes else emptyList()
                    )
                }
            } else {
                emptyList()
            }

            MediaItem(
                id = "${type.tmdbType}:$cleanId",
                tmdbId = cleanId,
                imdbId = dto.externalIds?.imdbId,
                title = title,
                type = type,
                year = year,
                rating = rating,
                durationOrSeasons = durationOrSeasons,
                quality = "HD",
                genres = dto.genres.map { it.name }.filter { it.isNotBlank() },
                backdropUrl = backdropUrl,
                posterUrl = posterUrl,
                overview = dto.overview.orEmpty(),
                director = director,
                cast = cast,
                seasons = seasons,
                sourceLabel = "TMDB"
            )
        }
    }

    suspend fun fetchSeasonEpisodes(
        tmdbId: String,
        seasonNumber: Int,
        fallbackBackdrop: String = "",
        language: String = "en-US"
    ): Result<List<Episode>> = withContext(Dispatchers.IO) {
        runCatching {
            val body = executeGet(
                "/tv/${tmdbId.trim()}/season/$seasonNumber",
                mapOf("language" to language)
            )
            val dto = json.decodeFromString<TmdbSeasonDetailDto>(body)
            dto.episodes.sortedBy { it.episodeNumber }.map { ep ->
                Episode(
                    id = "$tmdbId:$seasonNumber:${ep.episodeNumber}",
                    episodeNumber = ep.episodeNumber,
                    title = ep.name.ifBlank { "Episode ${ep.episodeNumber}" },
                    duration = ep.runtime?.takeIf { it > 0 }?.let { "${it}m" } ?: "",
                    thumbnail = buildStillUrl(ep.stillPath, fallbackBackdrop),
                    overview = ep.overview
                )
            }
        }
    }

    private fun TmdbTitleDto.toMediaItem(type: MediaType): MediaItem? {
        if (id <= 0) return null
        val displayTitle = (if (type == MediaType.TV_SERIES) name else title)
            ?.takeIf { it.isNotBlank() }
            ?: title?.takeIf { it.isNotBlank() }
            ?: name?.takeIf { it.isNotBlank() }
            ?: return null
        val poster = buildPosterUrl(posterPath)
        val backdrop = buildBackdropUrl(backdropPath, posterPath)
        val year = (if (type == MediaType.TV_SERIES) firstAirDate else releaseDate)
            ?.take(4)
            .orEmpty()
        val rating = if (voteAverage > 0.0) {
            String.format(Locale.US, "%.1f", voteAverage)
        } else ""
        val genres = genreIds.mapNotNull { genreMap[it] }

        return MediaItem(
            id = "${type.tmdbType}:$id",
            tmdbId = id.toString(),
            title = displayTitle,
            type = type,
            year = year,
            rating = rating,
            durationOrSeasons = if (type == MediaType.TV_SERIES) "Series" else "Movie",
            quality = "HD",
            genres = genres,
            backdropUrl = backdrop,
            posterUrl = poster,
            overview = overview.orEmpty(),
            sourceLabel = "TMDB"
        )
    }

    private fun executeGet(path: String, queryParams: Map<String, String> = emptyMap()): String {
        val apiKey = BuildConfig.TMDB_API_KEY.trim()
        if (apiKey.isEmpty() || apiKey == DEFAULT_API_KEY_PLACEHOLDER) {
            throw TmdbApiKeyMissingException()
        }
        val isBearerToken = apiKey.startsWith("eyJ")
        val urlBuilder = "$API_BASE_URL$path".toHttpUrl().newBuilder()
        if (!isBearerToken) {
            urlBuilder.addQueryParameter("api_key", apiKey)
        }
        queryParams.forEach { (k, v) ->
            urlBuilder.addQueryParameter(k, v)
        }

        val reqBuilder = Request.Builder()
            .url(urlBuilder.build())
            .get()
            .header("Accept", "application/json")
            .header("Accept-Language", "en-US,en;q=0.9")

        if (isBearerToken) {
            reqBuilder.header("Authorization", "Bearer $apiKey")
        }

        NetworkClient.okHttpClient.newCall(reqBuilder.build()).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (response.code == 401) {
                throw IOException("TMDB returned HTTP 401 — verify your TMDB_API_KEY in AI Studio Secrets.")
            }
            if (!response.isSuccessful) {
                throw IOException("TMDB HTTP ${response.code}: ${body.take(180)}")
            }
            if (body.isBlank()) {
                throw IOException("TMDB returned an empty response for $path")
            }
            return body
        }
    }
}
