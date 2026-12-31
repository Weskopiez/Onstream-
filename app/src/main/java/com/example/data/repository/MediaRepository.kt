package com.example.data.repository

import android.content.Context
import com.example.data.model.ContinueWatchingItem
import com.example.data.model.MediaItem
import com.example.data.model.MediaRail
import com.example.data.model.MediaType
import com.example.data.model.ResolvedStream
import com.example.data.model.Season
import com.example.data.model.StreamFlixBackendState
import com.example.data.remote.CinemetaClient
import com.example.data.remote.StreamFlixClient
import com.example.data.remote.TmdbClient
import com.yourpackage.core.preferences.UserPreferences
import com.yourpackage.network.NetworkClient
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

class MediaRepository(
    context: Context? = null,
    private val cinemetaClient: CinemetaClient = CinemetaClient(),
    private val tmdbClient: TmdbClient = TmdbClient(),
    private val streamFlixClient: StreamFlixClient = StreamFlixClient()
) {
    companion object {
        private const val PREFS_NAME = "onstream_tv_prefs"
        private const val KEY_MY_LIST = "my_list_ids_v1"
        private const val KEY_CONTINUE_WATCHING = "continue_watching_v1"
        private const val KEY_SF_URL = "vixsrc_remote_url_v1"
        private const val KEY_SF_ENABLED = "vixsrc_remote_enabled_v1"
        private const val MAX_CONTINUE_WATCHING_ITEMS = 20
        private const val MIN_RESUME_POSITION_MS = 10_000L
        private const val FINISHED_THRESHOLD_FRACTION = 0.92f
    }

    private val prefs = context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        if (context != null) {
            UserPreferences.init(context)
            NetworkClient.init(context)
        }
    }

    private val _myListIds = MutableStateFlow(loadMyListIds())
    val myListIds: Flow<Set<String>> = _myListIds.asStateFlow()

    private val _continueWatching = MutableStateFlow(loadContinueWatching())
    val continueWatching: StateFlow<List<ContinueWatchingItem>> = _continueWatching.asStateFlow()

    private val _catalogMedia = MutableStateFlow<List<MediaItem>>(emptyList())
    val catalogMedia: StateFlow<List<MediaItem>> = _catalogMedia.asStateFlow()

    private val _rails = MutableStateFlow<List<MediaRail>>(emptyList())
    val rails: StateFlow<List<MediaRail>> = _rails.asStateFlow()

    private val _genres = MutableStateFlow(cinemetaClient.getCachedGenres())
    val genres: StateFlow<List<String>> = _genres.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val _streamLanguage = MutableStateFlow(UserPreferences.streamLanguage)
    val streamLanguage: StateFlow<String> = _streamLanguage.asStateFlow()

    private val _vixsrcBaseUrl = MutableStateFlow(UserPreferences.vixsrcBaseUrl)
    val vixsrcBaseUrl: StateFlow<String> = _vixsrcBaseUrl.asStateFlow()

    private val _streamFlixState = MutableStateFlow(loadStreamFlixState())
    val streamFlixState: StateFlow<StreamFlixBackendState> = _streamFlixState.asStateFlow()

    private val metaCache = ConcurrentHashMap<String, MediaItem>()
    private val fetchedMetaIds: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    @Volatile
    private var syncInProgress = false

    // Cinemeta requires no API key (RPDB endpoint automatically falls back to public Cinemeta v3).
    fun isTmdbConfigured(): Boolean = true

    private fun loadMyListIds(): Set<String> {
        return prefs?.getStringSet(KEY_MY_LIST, null)?.toSet() ?: emptySet()
    }

    private fun saveMyListIds(ids: Set<String>) {
        prefs?.edit()?.putStringSet(KEY_MY_LIST, ids)?.apply()
    }

    fun toggleMyList(id: String) {
        _myListIds.update { current ->
            val updated = if (current.contains(id)) current - id else current + id
            saveMyListIds(updated)
            updated
        }
    }

    private fun loadContinueWatching(): List<ContinueWatchingItem> {
        val raw = prefs?.getString(KEY_CONTINUE_WATCHING, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val mediaId = obj.optString("mediaId").takeIf { it.isNotBlank() } ?: continue
                    val title = obj.optString("title").ifBlank { continue }
                    val genresArray = obj.optJSONArray("genres")
                    val genres = buildList {
                        if (genresArray != null) {
                            for (g in 0 until genresArray.length()) {
                                val label = genresArray.optString(g)
                                if (label.isNotBlank()) add(label)
                            }
                        }
                    }
                    val media = MediaItem(
                        id = mediaId,
                        tmdbId = obj.optString("tmdbId"),
                        imdbId = obj.optString("imdbId").takeIf { it.isNotBlank() },
                        title = title,
                        type = MediaType.fromTmdbType(obj.optString("type")),
                        year = obj.optString("year"),
                        rating = obj.optString("rating"),
                        durationOrSeasons = obj.optString("durationOrSeasons"),
                        quality = obj.optString("quality", "HD"),
                        genres = genres,
                        backdropUrl = obj.optString("backdropUrl"),
                        posterUrl = obj.optString("posterUrl"),
                        overview = obj.optString("overview")
                    )
                    add(
                        ContinueWatchingItem(
                            mediaId = mediaId,
                            media = media,
                            episodeId = obj.optString("episodeId").takeIf { it.isNotBlank() },
                            episodeTitle = obj.optString("episodeTitle").takeIf { it.isNotBlank() },
                            positionMs = obj.optLong("positionMs", 0L).coerceAtLeast(0L),
                            durationMs = obj.optLong("durationMs", 0L).coerceAtLeast(0L),
                            updatedAtMs = obj.optLong("updatedAtMs", 0L)
                        )
                    )
                }
            }.sortedByDescending { it.updatedAtMs }.take(MAX_CONTINUE_WATCHING_ITEMS)
        }.getOrDefault(emptyList())
    }

    private fun persistContinueWatching(items: List<ContinueWatchingItem>) {
        val array = JSONArray()
        items.forEach { item ->
            val media = item.media
            val obj = JSONObject().apply {
                put("mediaId", item.mediaId)
                put("tmdbId", media.tmdbId)
                put("imdbId", media.imdbId.orEmpty())
                put("title", media.title)
                put("type", media.type.tmdbType)
                put("year", media.year)
                put("rating", media.rating)
                put("durationOrSeasons", media.durationOrSeasons)
                put("quality", media.quality)
                put("genres", JSONArray(media.genres))
                put("backdropUrl", media.backdropUrl)
                put("posterUrl", media.posterUrl)
                put("overview", media.overview)
                put("episodeId", item.episodeId.orEmpty())
                put("episodeTitle", item.episodeTitle.orEmpty())
                put("positionMs", item.positionMs)
                put("durationMs", item.durationMs)
                put("updatedAtMs", item.updatedAtMs)
            }
            array.put(obj)
        }
        prefs?.edit()?.putString(KEY_CONTINUE_WATCHING, array.toString())?.apply()
    }

    fun saveWatchProgress(
        media: MediaItem,
        episodeId: String?,
        episodeTitle: String?,
        positionMs: Long,
        durationMs: Long
    ) {
        val safePos = positionMs.coerceAtLeast(0L)
        val safeDur = durationMs.coerceAtLeast(0L)
        if (safePos < MIN_RESUME_POSITION_MS) return

        val isFinished = safeDur > 0L && (safePos.toFloat() / safeDur.toFloat()) >= FINISHED_THRESHOLD_FRACTION
        _continueWatching.update { current ->
            val withoutCurrent = current.filterNot { it.mediaId == media.id }
            val updated = if (isFinished) {
                withoutCurrent
            } else {
                val entry = ContinueWatchingItem(
                    mediaId = media.id,
                    media = media,
                    episodeId = episodeId?.takeIf { it.isNotBlank() },
                    episodeTitle = episodeTitle?.takeIf { it.isNotBlank() },
                    positionMs = safePos,
                    durationMs = safeDur,
                    updatedAtMs = System.currentTimeMillis()
                )
                (listOf(entry) + withoutCurrent).take(MAX_CONTINUE_WATCHING_ITEMS)
            }
            persistContinueWatching(updated)
            updated
        }
    }

    fun removeFromContinueWatching(mediaId: String) {
        _continueWatching.update { current ->
            val updated = current.filterNot { it.mediaId == mediaId }
            persistContinueWatching(updated)
            updated
        }
    }

    fun clearContinueWatching() {
        _continueWatching.value = emptyList()
        prefs?.edit()?.remove(KEY_CONTINUE_WATCHING)?.apply()
    }

    fun getResumePositionMs(mediaId: String, episodeId: String?): Long {
        val existing = _continueWatching.value.firstOrNull { it.mediaId == mediaId } ?: return 0L
        if (episodeId != existing.episodeId) return 0L
        return existing.positionMs.takeIf { it >= MIN_RESUME_POSITION_MS } ?: 0L
    }

    fun setStreamLanguage(lang: String) {
        val clean = lang.trim().lowercase().ifBlank { UserPreferences.DEFAULT_STREAM_LANGUAGE }
        UserPreferences.streamLanguage = clean
        _streamLanguage.value = clean
    }

    fun updateVixsrcBaseUrl(rawUrl: String) {
        val normalized = UserPreferences.normalizeBaseUrl(rawUrl)
        UserPreferences.vixsrcBaseUrl = normalized
        _vixsrcBaseUrl.value = normalized
    }

    private fun loadStreamFlixState(): StreamFlixBackendState {
        val url = prefs?.getString(KEY_SF_URL, null)
            ?.takeIf { it.isNotBlank() }
            ?: StreamFlixBackendState.DEFAULT_BACKEND_URL
        val enabled = prefs?.getBoolean(KEY_SF_ENABLED, false) ?: false
        return StreamFlixBackendState(
            baseUrl = url,
            enabled = enabled,
            statusMessage = if (enabled) "Ready ($url)" else "On-device VixSrc extractor active"
        )
    }

    private fun saveStreamFlixPrefs(state: StreamFlixBackendState) {
        prefs?.edit()?.apply {
            putString(KEY_SF_URL, state.baseUrl)
            putBoolean(KEY_SF_ENABLED, state.enabled)
            apply()
        }
    }

    fun updateStreamFlixBaseUrl(rawUrl: String) {
        val normalized = StreamFlixClient.normalizeBaseUrl(rawUrl)
        _streamFlixState.update { current ->
            val updated = current.copy(
                baseUrl = normalized,
                isConnected = false,
                statusMessage = if (current.enabled) "Saved $normalized — checking health…" else "Saved $normalized (standby)"
            )
            saveStreamFlixPrefs(updated)
            updated
        }
    }

    fun toggleStreamFlixEnabled() {
        _streamFlixState.update { current ->
            val nextEnabled = !current.enabled
            val updated = current.copy(
                enabled = nextEnabled,
                isConnected = if (nextEnabled) current.isConnected else false,
                statusMessage = if (nextEnabled) "Checking ${current.baseUrl}…" else "On-device VixSrc extractor active"
            )
            saveStreamFlixPrefs(updated)
            updated
        }
    }

    suspend fun checkStreamFlixHealth() {
        val snapshot = _streamFlixState.value
        if (!snapshot.enabled || snapshot.baseUrl.isBlank()) return
        _streamFlixState.update { it.copy(isBusy = true) }
        streamFlixClient.checkHealth(snapshot.baseUrl)
            .onSuccess { health ->
                _streamFlixState.update { current ->
                    current.copy(
                        isConnected = health.isHealthy,
                        isBusy = false,
                        statusMessage = if (health.isHealthy) {
                            "Connected • ${health.mode} VixSrc server ready"
                        } else {
                            "On-device VixSrc active • Unexpected response"
                        }
                    )
                }
            }
            .onFailure { err ->
                _streamFlixState.update { current ->
                    current.copy(
                        isConnected = false,
                        isBusy = false,
                        statusMessage = "On-device VixSrc active • Remote standby (${err.message ?: "Unreachable"})"
                    )
                }
            }
    }

    suspend fun syncTmdbCatalog(
        onFirstBatchReady: ((MediaItem) -> Unit)? = null
    ) = coroutineScope {
        if (syncInProgress) return@coroutineScope
        syncInProgress = true
        _isSyncing.value = true
        _syncError.value = null
        try {
            _genres.value = cinemetaClient.getCachedGenres()
            cinemetaClient.probeManifest()

            val publishMutex = Mutex()
            var earlyPublished = false
            var finalPublished = false

            suspend fun tryPublishEarly(
                movies: List<MediaItem>,
                series: List<MediaItem>
            ) {
                if (movies.isEmpty() && series.isEmpty()) return
                val firstItem = publishMutex.withLock {
                    if (earlyPublished || finalPublished || _catalogMedia.value.isNotEmpty()) {
                        return@withLock null
                    }
                    earlyPublished = true
                    val merged = linkedMapOf<String, MediaItem>()
                    (movies + series).forEach { item ->
                        if (!merged.containsKey(item.id)) {
                            merged[item.id] = metaCache[item.id] ?: item
                        }
                    }
                    val firstList = merged.values.toList()
                    val firstRails = buildRails(
                        popularMovies = movies,
                        popularTv = series,
                        newMovies = emptyList(),
                        topMovies = emptyList(),
                        topTv = emptyList(),
                        mergedValues = merged.values
                    )
                    _catalogMedia.value = firstList
                    _rails.value = firstRails
                    _syncError.value = null
                    firstList.firstOrNull()
                }
                if (firstItem != null) {
                    onFirstBatchReady?.invoke(firstItem)
                }
            }

            val popularMoviesDeferred = async {
                cinemetaClient.fetchPopularMovies().also { res ->
                    res.getOrNull()?.takeIf { it.isNotEmpty() }?.let { list ->
                        tryPublishEarly(movies = list, series = emptyList())
                    }
                }
            }
            val popularTvDeferred = async {
                cinemetaClient.fetchPopularSeries().also { res ->
                    res.getOrNull()?.takeIf { it.isNotEmpty() }?.let { list ->
                        tryPublishEarly(movies = emptyList(), series = list)
                    }
                }
            }
            val topMoviesDeferred = async { cinemetaClient.fetchTopRatedMovies() }
            val topTvDeferred = async { cinemetaClient.fetchTopRatedSeries() }
            val newMoviesDeferred = async { cinemetaClient.fetchNewMovies() }

            val popularMoviesRes = popularMoviesDeferred.await()
            val popularTvRes = popularTvDeferred.await()
            val topMoviesRes = topMoviesDeferred.await()
            val topTvRes = topTvDeferred.await()
            val newMoviesRes = newMoviesDeferred.await()

            val popularMovies = popularMoviesRes.getOrDefault(emptyList())
            val popularTv = popularTvRes.getOrDefault(emptyList())
            val topMovies = topMoviesRes.getOrDefault(emptyList())
            val topTv = topTvRes.getOrDefault(emptyList())
            val newMovies = newMoviesRes.getOrDefault(emptyList())

            val mergedById = linkedMapOf<String, MediaItem>()
            (popularMovies + popularTv + newMovies + topMovies + topTv).forEach { item ->
                if (!mergedById.containsKey(item.id)) {
                    mergedById[item.id] = metaCache[item.id] ?: item
                }
            }

            val newRails = buildRails(
                popularMovies = popularMovies,
                popularTv = popularTv,
                newMovies = newMovies,
                topMovies = topMovies,
                topTv = topTv,
                mergedValues = mergedById.values
            )

            publishMutex.withLock {
                finalPublished = true
                if (mergedById.isEmpty()) {
                    val firstErr = popularMoviesRes.exceptionOrNull()
                        ?: popularTvRes.exceptionOrNull()
                        ?: topMoviesRes.exceptionOrNull()
                        ?: topTvRes.exceptionOrNull()
                    _syncError.value = firstErr?.message ?: "Unable to load Cinemeta catalogs. Check your connection and try again."
                } else {
                    _catalogMedia.value = mergedById.values.toList()
                    _rails.value = newRails
                    _syncError.value = null
                }
            }
        } finally {
            syncInProgress = false
            _isSyncing.value = false
        }
    }

    private fun buildRails(
        popularMovies: List<MediaItem>,
        popularTv: List<MediaItem>,
        newMovies: List<MediaItem>,
        topMovies: List<MediaItem>,
        topTv: List<MediaItem>,
        mergedValues: Collection<MediaItem>
    ): List<MediaRail> {
        val trending = buildList {
            val maxLen = maxOf(popularMovies.size, popularTv.size)
            for (i in 0 until maxLen) {
                popularMovies.getOrNull(i)?.let { add(it) }
                popularTv.getOrNull(i)?.let { add(it) }
            }
        }.distinctBy { it.id }.take(20)

        return buildList {
            if (trending.isNotEmpty()) {
                add(MediaRail("trending", "Trending Now", trending))
            }
            if (popularMovies.isNotEmpty()) {
                add(MediaRail("popular_movies", "Popular Movies", popularMovies))
            }
            if (popularTv.isNotEmpty()) {
                add(MediaRail("popular_tv", "Popular TV Series", popularTv))
            }
            if (newMovies.isNotEmpty()) {
                add(MediaRail("new_movies", "New Releases", newMovies))
            }
            if (topMovies.isNotEmpty()) {
                add(MediaRail("top_movies", "Top Rated Movies", topMovies))
            }
            if (topTv.isNotEmpty()) {
                add(MediaRail("top_tv", "Top Rated TV Series", topTv))
            }
            val action = mergedValues.filter {
                it.genres.any { g -> g.contains("Action", ignoreCase = true) || g.contains("Adventure", ignoreCase = true) }
            }.take(16)
            if (action.isNotEmpty()) {
                add(MediaRail("action", "Action & Adventure", action))
            }
            val sciFi = mergedValues.filter {
                it.genres.any { g -> g.contains("Sci-Fi", ignoreCase = true) || g.contains("Fantasy", ignoreCase = true) }
            }.take(16)
            if (sciFi.isNotEmpty()) {
                add(MediaRail("scifi", "Sci-Fi & Fantasy", sciFi))
            }
        }
    }

    suspend fun fetchDetailedMeta(media: MediaItem): MediaItem {
        metaCache[media.id]?.let { cached ->
            if (media.id in fetchedMetaIds) {
                return cached
            }
        }

        val imdbId = parseImdbId(media)
        val detailed = if (imdbId.isNotBlank()) {
            cinemetaClient.fetchDetail(imdbId, media.type).getOrNull()
        } else {
            val legacyTmdbId = parseTmdbId(media)
            if (legacyTmdbId.isNotBlank() && TmdbClient.isApiKeyConfigured()) {
                val tmdbLang = UserPreferences.tmdbLanguageCode(_streamLanguage.value)
                tmdbClient.fetchDetail(legacyTmdbId, media.type, tmdbLang).getOrNull()
            } else {
                null
            }
        } ?: return media

        val merged = detailed.copy(
            tmdbId = detailed.tmdbId.ifBlank { media.tmdbId },
            imdbId = detailed.imdbId?.ifBlank { media.imdbId } ?: media.imdbId,
            backdropUrl = detailed.backdropUrl.ifBlank { media.backdropUrl },
            posterUrl = detailed.posterUrl.ifBlank { media.posterUrl },
            logoUrl = detailed.logoUrl?.ifBlank { media.logoUrl } ?: media.logoUrl,
            directStreamUrl = media.directStreamUrl
        )
        metaCache[media.id] = merged
        fetchedMetaIds.add(media.id)
        val visibleChanged = merged.durationOrSeasons != media.durationOrSeasons ||
            merged.rating != media.rating ||
            merged.overview != media.overview ||
            merged.backdropUrl != media.backdropUrl ||
            merged.posterUrl != media.posterUrl ||
            merged.logoUrl != media.logoUrl ||
            merged.tmdbId != media.tmdbId
        if (visibleChanged) {
            _catalogMedia.update { current ->
                current.map { if (it.id == media.id) merged else it }
            }
        }
        return merged
    }

    suspend fun loadSeasonEpisodes(media: MediaItem, seasonNumber: Int): MediaItem {
        if (media.type != MediaType.TV_SERIES) return media
        val existingSeason = media.seasons.firstOrNull { it.seasonNumber == seasonNumber }
        if (existingSeason != null && existingSeason.episodes.isNotEmpty()) {
            return media
        }
        // Cinemeta returns all seasons and episodes in a single /meta call.
        if (parseImdbId(media).isNotBlank()) {
            return fetchDetailedMeta(media)
        }
        val tmdbId = parseTmdbId(media)
        if (tmdbId.isBlank() || !TmdbClient.isApiKeyConfigured()) {
            return media
        }
        val tmdbLang = UserPreferences.tmdbLanguageCode(_streamLanguage.value)
        val episodes = tmdbClient.fetchSeasonEpisodes(
            tmdbId = tmdbId,
            seasonNumber = seasonNumber,
            fallbackBackdrop = media.backdropUrl,
            language = tmdbLang
        ).getOrNull() ?: return media

        val updatedSeasons: List<Season> = media.seasons.map { s ->
            if (s.seasonNumber == seasonNumber) s.copy(episodes = episodes) else s
        }
        val updated = media.copy(seasons = updatedSeasons)
        metaCache[media.id] = updated
        return updated
    }

    suspend fun resolveVixSrcStreams(
        media: MediaItem,
        episodeId: String? = null
    ): List<ResolvedStream> = coroutineScope {
        var tmdbId = parseTmdbId(media)
        if (tmdbId.isBlank()) {
            val enriched = fetchDetailedMeta(media)
            tmdbId = parseTmdbId(enriched)
        }
        if (tmdbId.isBlank()) return@coroutineScope emptyList()

        val preferredLang = UserPreferences.streamLanguage
        val sfSnapshot = _streamFlixState.value
        val (seasonNum, episodeNum) = parseSeasonEpisode(episodeId)

        val primaryResult = if (media.type == MediaType.TV_SERIES) {
            streamFlixClient.fetchTvStream(
                baseUrl = sfSnapshot.baseUrl,
                tmdbId = tmdbId,
                season = seasonNum,
                episode = episodeNum,
                lang = preferredLang,
                allowRemoteBackend = sfSnapshot.enabled && sfSnapshot.baseUrl.isNotBlank()
            )
        } else {
            streamFlixClient.fetchMovieStream(
                baseUrl = sfSnapshot.baseUrl,
                tmdbId = tmdbId,
                lang = preferredLang,
                allowRemoteBackend = sfSnapshot.enabled && sfSnapshot.baseUrl.isNotBlank()
            )
        }

        val resolved = primaryResult.getOrNull()
        if (resolved != null) {
            listOf(resolved)
        } else {
            emptyList()
        }
    }

    fun searchLocal(query: String, genre: String?): List<MediaItem> {
        val q = query.trim()
        return _catalogMedia.value.filter { item ->
            val matchesQuery = q.isEmpty() ||
                item.title.contains(q, ignoreCase = true) ||
                item.overview.contains(q, ignoreCase = true) ||
                item.genres.any { it.contains(q, ignoreCase = true) } ||
                item.cast.any { it.contains(q, ignoreCase = true) }
            val matchesGenre = genre == null ||
                item.genres.any { it.equals(genre, ignoreCase = true) }
            matchesQuery && matchesGenre
        }
    }

    suspend fun searchRemote(query: String, genre: String?): List<MediaItem> {
        val local = searchLocal(query, genre)
        val remote = if (query.isNotBlank() || genre != null) {
            cinemetaClient.search(query, genre).getOrDefault(emptyList())
        } else {
            emptyList()
        }
        return (remote + local).distinctBy { it.id }
    }

    fun getMediaById(id: String): MediaItem? {
        return metaCache[id]
            ?: _catalogMedia.value.find { it.id == id }
            ?: _continueWatching.value.firstOrNull { it.mediaId == id }?.media
    }

    private fun parseImdbId(media: MediaItem): String {
        val direct = media.imdbId?.trim().orEmpty()
        if (direct.startsWith("tt", ignoreCase = true)) return direct
        val fromId = media.id.substringAfter(":", media.id).trim()
        return if (fromId.startsWith("tt", ignoreCase = true)) fromId else ""
    }

    private fun parseTmdbId(media: MediaItem): String {
        val direct = media.tmdbId.trim()
        if (direct.isNotBlank() && direct.all(Char::isDigit)) return direct
        val fromId = media.id.substringAfter(":", media.id).trim()
        return if (fromId.isNotBlank() && fromId.all(Char::isDigit)) fromId else ""
    }

    private fun parseSeasonEpisode(episodeId: String?): Pair<Int, Int> {
        val parts = episodeId?.split(":")
        val season = parts?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 } ?: 1
        val episode = parts?.getOrNull(2)?.toIntOrNull()?.takeIf { it > 0 } ?: 1
        return season to episode
    }
}
