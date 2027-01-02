package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ContinueWatchingItem
import com.example.data.model.MediaItem
import com.example.data.model.MediaRail
import com.example.data.model.MediaType
import com.example.data.model.OpenSubtitleItem
import com.example.data.model.ResolvedStream
import com.example.data.model.StreamFlixBackendState
import com.example.data.model.SubtitleUiState
import com.example.data.remote.OpenSubtitlesClient
import com.example.data.repository.MediaRepository
import com.example.util.DeviceProfile
import com.example.util.TvBoxCapabilities
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OnStreamUiState(
    val featuredHero: MediaItem? = null,
    val rails: List<MediaRail> = emptyList(),
    val allMedia: List<MediaItem> = emptyList(),
    val movies: List<MediaItem> = emptyList(),
    val tvSeries: List<MediaItem> = emptyList(),
    val genres: List<String> = emptyList(),
    val selectedMoviesGenre: String? = null,
    val selectedSeriesGenre: String? = null,
    val selectedExploreGenre: String? = null,
    val searchQuery: String = "",
    val searchSelectedGenre: String? = null,
    val searchResults: List<MediaItem> = emptyList(),
    val isSearching: Boolean = false,
    val myListIds: Set<String> = emptySet(),
    val myListItems: List<MediaItem> = emptyList(),
    val continueWatching: List<ContinueWatchingItem> = emptyList(),
    val isTmdbConfigured: Boolean = false,
    val isSyncingCatalogs: Boolean = false,
    val syncStatusMessage: String? = null,
    val streamLanguage: String = "en",
    val vixsrcBaseUrl: String = "https://vixsrc.to",
    val streamFlixState: StreamFlixBackendState = StreamFlixBackendState(),
    val deviceCapabilities: TvBoxCapabilities = TvBoxCapabilities(),
    val lowSpecMode: Boolean = false
)

data class DetailStreamState(
    val media: MediaItem,
    val isLoadingMeta: Boolean = false,
    val isLoadingStreams: Boolean = false,
    val streams: List<ResolvedStream> = emptyList(),
    val selectedEpisodeId: String? = null,
    val selectedEpisodeLabel: String? = null
)

data class PlayerStreamState(
    val mediaId: String = "",
    val episodeId: String? = null,
    val isLoading: Boolean = false,
    val streams: List<ResolvedStream> = emptyList()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MediaRepository(application.applicationContext)
    private val openSubtitlesClient = OpenSubtitlesClient(application.applicationContext)

    private val _featuredHeroId = MutableStateFlow("")
    private val _selectedMoviesGenre = MutableStateFlow<String?>(null)
    private val _selectedSeriesGenre = MutableStateFlow<String?>(null)
    private val _selectedExploreGenre = MutableStateFlow<String?>(repository.genres.value.firstOrNull())
    private val _searchQuery = MutableStateFlow("")
    private val _searchGenre = MutableStateFlow<String?>(null)
    private val _remoteSearchResults = MutableStateFlow<List<MediaItem>?>(null)
    private val _isSearching = MutableStateFlow(false)

    private val _detailState = MutableStateFlow<DetailStreamState?>(null)
    val detailState: StateFlow<DetailStreamState?> = _detailState.asStateFlow()

    private val _playerStreamState = MutableStateFlow(PlayerStreamState())
    val playerStreamState: StateFlow<PlayerStreamState> = _playerStreamState.asStateFlow()

    private val _subtitleState = MutableStateFlow(
        SubtitleUiState(isConfigured = OpenSubtitlesClient.isConfigured())
    )
    val subtitleState: StateFlow<SubtitleUiState> = _subtitleState.asStateFlow()

    private val deviceCapabilities = DeviceProfile.detect(application.applicationContext)
    private val _lowSpecMode = MutableStateFlow(DeviceProfile.isLowSpecModeEnabled(application.applicationContext))

    private var heroEnrichJob: Job? = null
    private var searchJob: Job? = null
    private var detailStreamsJob: Job? = null
    private var playerStreamsJob: Job? = null
    private var subtitleSearchJob: Job? = null
    private var subtitleDownloadJob: Job? = null

    private data class FilterSnapshot(
        val heroId: String,
        val moviesGenre: String?,
        val seriesGenre: String?,
        val exploreGenre: String?,
        val query: String,
        val searchGenre: String?,
        val remoteResults: List<MediaItem>?,
        val isSearching: Boolean
    )

    private val filterSnapshot = combine(
        _featuredHeroId,
        _selectedMoviesGenre,
        _selectedSeriesGenre,
        _selectedExploreGenre,
        _searchQuery,
        _searchGenre,
        _remoteSearchResults,
        _isSearching
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        FilterSnapshot(
            heroId = values[0] as String,
            moviesGenre = values[1] as String?,
            seriesGenre = values[2] as String?,
            exploreGenre = values[3] as String?,
            query = values[4] as String,
            searchGenre = values[5] as String?,
            remoteResults = values[6] as List<MediaItem>?,
            isSearching = values[7] as Boolean
        )
    }

    private data class CatalogSnapshot(
        val catalog: List<MediaItem>,
        val rails: List<MediaRail>,
        val genres: List<String>,
        val myListIds: Set<String>,
        val isSyncing: Boolean,
        val syncError: String?
    )

    private val catalogSnapshot = combine(
        repository.catalogMedia,
        repository.rails,
        repository.genres,
        repository.myListIds,
        repository.isSyncing,
        repository.syncError
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        CatalogSnapshot(
            catalog = values[0] as List<MediaItem>,
            rails = values[1] as List<MediaRail>,
            genres = values[2] as List<String>,
            myListIds = values[3] as Set<String>,
            isSyncing = values[4] as Boolean,
            syncError = values[5] as String?
        )
    }

    private data class SettingsSnapshot(
        val streamLanguage: String,
        val vixsrcBaseUrl: String,
        val streamFlixState: StreamFlixBackendState,
        val lowSpecMode: Boolean
    )

    private val settingsSnapshot = combine(
        repository.streamLanguage,
        repository.vixsrcBaseUrl,
        repository.streamFlixState,
        _lowSpecMode
    ) { lang, vixUrl, sfState, lowSpec ->
        SettingsSnapshot(
            streamLanguage = lang,
            vixsrcBaseUrl = vixUrl,
            streamFlixState = sfState,
            lowSpecMode = lowSpec
        )
    }

    private val moviesFlow = combine(
        repository.catalogMedia,
        _selectedMoviesGenre
    ) { catalog, selectedGenre ->
        val movies = catalog.filter { it.type == MediaType.MOVIE }
        if (selectedGenre == null) movies
        else movies.filter { it.genres.any { g -> g.equals(selectedGenre, ignoreCase = true) } }
    }.distinctUntilChanged()

    private val seriesFlow = combine(
        repository.catalogMedia,
        _selectedSeriesGenre
    ) { catalog, selectedGenre ->
        val series = catalog.filter { it.type == MediaType.TV_SERIES }
        if (selectedGenre == null) series
        else series.filter { it.genres.any { g -> g.equals(selectedGenre, ignoreCase = true) } }
    }.distinctUntilChanged()

    private val searchResultsFlow = combine(
        repository.catalogMedia,
        _searchQuery,
        _searchGenre,
        _remoteSearchResults
    ) { _, query, genre, remoteResults ->
        remoteResults ?: repository.searchLocal(query, genre)
    }.distinctUntilChanged()

    private val myListItemsFlow = combine(
        repository.catalogMedia,
        repository.myListIds
    ) { catalog, myListIds ->
        if (myListIds.isEmpty()) emptyList()
        else catalog.filter { myListIds.contains(it.id) }
    }.distinctUntilChanged()

    private data class DerivedListsSnapshot(
        val movies: List<MediaItem>,
        val series: List<MediaItem>,
        val searchResults: List<MediaItem>,
        val myListItems: List<MediaItem>,
        val continueWatching: List<ContinueWatchingItem>
    )

    private val derivedListsSnapshot = combine(
        moviesFlow,
        seriesFlow,
        searchResultsFlow,
        myListItemsFlow,
        repository.continueWatching
    ) { movies, series, searchResults, myListItems, continueWatching ->
        DerivedListsSnapshot(
            movies = movies,
            series = series,
            searchResults = searchResults,
            myListItems = myListItems,
            continueWatching = continueWatching
        )
    }

    val uiState: StateFlow<OnStreamUiState> = combine(
        filterSnapshot,
        catalogSnapshot,
        settingsSnapshot,
        derivedListsSnapshot
    ) { filters, catalogSnap, settings, derived ->
        val catalog = catalogSnap.catalog
        val featuredHero = catalog.find { it.id == filters.heroId } ?: catalog.firstOrNull()

        OnStreamUiState(
            featuredHero = featuredHero,
            rails = catalogSnap.rails,
            allMedia = catalog,
            movies = derived.movies,
            tvSeries = derived.series,
            genres = catalogSnap.genres,
            selectedMoviesGenre = filters.moviesGenre,
            selectedSeriesGenre = filters.seriesGenre,
            selectedExploreGenre = filters.exploreGenre ?: catalogSnap.genres.firstOrNull(),
            searchQuery = filters.query,
            searchSelectedGenre = filters.searchGenre,
            searchResults = derived.searchResults,
            isSearching = filters.isSearching,
            myListIds = catalogSnap.myListIds,
            myListItems = derived.myListItems,
            continueWatching = derived.continueWatching,
            isTmdbConfigured = repository.isTmdbConfigured(),
            isSyncingCatalogs = catalogSnap.isSyncing,
            syncStatusMessage = catalogSnap.syncError,
            streamLanguage = settings.streamLanguage,
            vixsrcBaseUrl = settings.vixsrcBaseUrl,
            streamFlixState = settings.streamFlixState,
            deviceCapabilities = deviceCapabilities,
            lowSpecMode = settings.lowSpecMode
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OnStreamUiState(
            genres = repository.genres.value,
            selectedExploreGenre = repository.genres.value.firstOrNull(),
            isTmdbConfigured = repository.isTmdbConfigured(),
            isSyncingCatalogs = true,
            streamLanguage = repository.streamLanguage.value,
            vixsrcBaseUrl = repository.vixsrcBaseUrl.value,
            streamFlixState = repository.streamFlixState.value,
            continueWatching = repository.continueWatching.value,
            deviceCapabilities = deviceCapabilities,
            lowSpecMode = _lowSpecMode.value
        )
    )

    init {
        syncCatalogs()
    }

    fun setLowSpecMode(enabled: Boolean) {
        DeviceProfile.setLowSpecModeEnabled(getApplication<Application>().applicationContext, enabled)
        _lowSpecMode.value = enabled
    }

    fun syncCatalogs() {
        viewModelScope.launch {
            var earlyHeroSelected = false
            repository.syncTmdbCatalog { firstHero ->
                if (_featuredHeroId.value.isBlank()) {
                    earlyHeroSelected = true
                    _featuredHeroId.value = firstHero.id
                    enrichHero(firstHero)
                }
            }
            if (!earlyHeroSelected && _featuredHeroId.value.isBlank()) {
                val firstHero = repository.catalogMedia.value.firstOrNull()
                if (firstHero != null) {
                    _featuredHeroId.value = firstHero.id
                    enrichHero(firstHero)
                }
            }
        }
    }

    fun setFeaturedHero(item: MediaItem) {
        if (_featuredHeroId.value == item.id) return
        _featuredHeroId.value = item.id
        enrichHero(item)
    }

    private fun enrichHero(item: MediaItem) {
        heroEnrichJob?.cancel()
        heroEnrichJob = viewModelScope.launch {
            delay(250L)
            repository.fetchDetailedMeta(item)
        }
    }

    fun selectMoviesGenre(genre: String?) {
        _selectedMoviesGenre.update { current -> if (current == genre) null else genre }
    }

    fun selectSeriesGenre(genre: String?) {
        _selectedSeriesGenre.update { current -> if (current == genre) null else genre }
    }

    fun selectExploreGenre(genre: String?) {
        _selectedExploreGenre.value = genre
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        triggerRemoteSearch()
    }

    fun selectSearchGenre(genre: String?) {
        _searchGenre.update { current -> if (current == genre) null else genre }
        triggerRemoteSearch()
    }

    private fun triggerRemoteSearch() {
        searchJob?.cancel()
        val query = _searchQuery.value
        val genre = _searchGenre.value
        if (query.isBlank() && genre == null) {
            _remoteSearchResults.value = null
            _isSearching.value = false
            return
        }
        searchJob = viewModelScope.launch {
            _isSearching.value = true
            delay(300L)
            val results = repository.searchRemote(query, genre)
            _remoteSearchResults.value = results
            _isSearching.value = false
        }
    }

    fun toggleMyList(mediaId: String) {
        repository.toggleMyList(mediaId)
    }

    fun saveWatchProgress(
        media: MediaItem,
        episodeId: String?,
        episodeTitle: String?,
        positionMs: Long,
        durationMs: Long
    ) {
        repository.saveWatchProgress(media, episodeId, episodeTitle, positionMs, durationMs)
    }

    fun removeFromContinueWatching(mediaId: String) {
        repository.removeFromContinueWatching(mediaId)
    }

    fun clearContinueWatching() {
        repository.clearContinueWatching()
    }

    fun getResumePositionMs(mediaId: String, episodeId: String?): Long {
        return repository.getResumePositionMs(mediaId, episodeId)
    }

    fun getMediaById(mediaId: String): MediaItem? = repository.getMediaById(mediaId)

    fun placeholderMedia(mediaId: String): MediaItem {
        val type = if (mediaId.startsWith("tv:")) MediaType.TV_SERIES else MediaType.MOVIE
        val rawId = mediaId.substringAfter(":", mediaId).trim()
        val isImdb = rawId.startsWith("tt", ignoreCase = true)
        return MediaItem(
            id = mediaId,
            tmdbId = if (isImdb) "" else rawId,
            imdbId = if (isImdb) rawId else null,
            title = "Loading…",
            type = type,
            year = "",
            rating = "",
            durationOrSeasons = "",
            quality = "",
            genres = emptyList(),
            backdropUrl = "",
            posterUrl = "",
            overview = "",
            sourceLabel = "Cinemeta"
        )
    }

    fun loadDetailsAndStreams(mediaId: String) {
        val initial = repository.getMediaById(mediaId) ?: placeholderMedia(mediaId)
        _detailState.value = DetailStreamState(
            media = initial,
            isLoadingMeta = true,
            isLoadingStreams = true
        )
        detailStreamsJob?.cancel()
        detailStreamsJob = viewModelScope.launch {
            val enriched = repository.fetchDetailedMeta(initial)
            val defaultEpisode = enriched.seasons.firstOrNull()?.episodes?.firstOrNull()
            val episodeId = defaultEpisode?.id
            val episodeLabel = defaultEpisode?.let { "S1 E${it.episodeNumber}: ${it.title}" }

            _detailState.value = DetailStreamState(
                media = enriched,
                isLoadingMeta = false,
                isLoadingStreams = true,
                selectedEpisodeId = episodeId,
                selectedEpisodeLabel = episodeLabel
            )

            val streams = repository.resolveVixSrcStreams(enriched, episodeId)
            _detailState.update { current ->
                if (current?.media?.id == enriched.id && current.selectedEpisodeId == episodeId) {
                    current.copy(isLoadingStreams = false, streams = streams)
                } else current
            }
        }
    }

    fun loadSeasonEpisodes(media: MediaItem, seasonNumber: Int) {
        viewModelScope.launch {
            val updated = repository.loadSeasonEpisodes(media, seasonNumber)
            _detailState.update { current ->
                if (current?.media?.id == media.id) {
                    current.copy(media = updated)
                } else current
            }
        }
    }

    fun loadEpisodeStreams(media: MediaItem, episodeId: String, episodeLabel: String) {
        _detailState.update { current ->
            current?.copy(
                isLoadingStreams = true,
                selectedEpisodeId = episodeId,
                selectedEpisodeLabel = episodeLabel
            )
        }
        detailStreamsJob?.cancel()
        detailStreamsJob = viewModelScope.launch {
            val streams = repository.resolveVixSrcStreams(media, episodeId)
            _detailState.update { current ->
                if (current?.media?.id == media.id && current.selectedEpisodeId == episodeId) {
                    current.copy(isLoadingStreams = false, streams = streams)
                } else current
            }
        }
    }

    fun loadPlayerStreams(mediaId: String, episodeId: String? = null, forceRefresh: Boolean = false) {
        val currentDetail = _detailState.value
        if (!forceRefresh &&
            currentDetail != null &&
            currentDetail.media.id == mediaId &&
            !currentDetail.isLoadingStreams &&
            (episodeId == null || currentDetail.selectedEpisodeId == episodeId) &&
            currentDetail.streams.isNotEmpty()
        ) {
            _playerStreamState.value = PlayerStreamState(
                mediaId = mediaId,
                episodeId = episodeId ?: currentDetail.selectedEpisodeId,
                isLoading = false,
                streams = currentDetail.streams
            )
            return
        }

        val currentPlayer = _playerStreamState.value
        if (!forceRefresh &&
            currentPlayer.mediaId == mediaId &&
            currentPlayer.episodeId == episodeId &&
            !currentPlayer.isLoading &&
            currentPlayer.streams.isNotEmpty()
        ) {
            return
        }

        playerStreamsJob?.cancel()
        playerStreamsJob = viewModelScope.launch {
            if (!forceRefresh &&
                currentDetail != null &&
                currentDetail.media.id == mediaId &&
                currentDetail.isLoadingStreams &&
                (episodeId == null || currentDetail.selectedEpisodeId == episodeId)
            ) {
                _playerStreamState.value = PlayerStreamState(
                    mediaId = mediaId,
                    episodeId = episodeId ?: currentDetail.selectedEpisodeId,
                    isLoading = true,
                    streams = currentDetail.streams
                )
                val settled = _detailState.first { state ->
                    state == null ||
                        state.media.id != mediaId ||
                        (episodeId != null && state.selectedEpisodeId != episodeId) ||
                        !state.isLoadingStreams
                }
                if (settled != null &&
                    settled.media.id == mediaId &&
                    (episodeId == null || settled.selectedEpisodeId == episodeId) &&
                    settled.streams.isNotEmpty()
                ) {
                    _playerStreamState.value = PlayerStreamState(
                        mediaId = mediaId,
                        episodeId = episodeId ?: settled.selectedEpisodeId,
                        isLoading = false,
                        streams = settled.streams
                    )
                    return@launch
                }
            }

            val initial = repository.getMediaById(mediaId) ?: placeholderMedia(mediaId)
            _playerStreamState.value = PlayerStreamState(
                mediaId = mediaId,
                episodeId = episodeId,
                isLoading = true,
                streams = if (currentPlayer.mediaId == mediaId) currentPlayer.streams else emptyList()
            )
            val resolvedMedia = repository.fetchDetailedMeta(initial)
            val targetEpisodeId = episodeId?.takeIf { it.isNotBlank() }
                ?: if (resolvedMedia.type == MediaType.TV_SERIES) {
                    resolvedMedia.seasons.firstOrNull()?.episodes?.firstOrNull()?.id
                } else {
                    null
                }
            val streams = repository.resolveVixSrcStreams(resolvedMedia, targetEpisodeId)
            _playerStreamState.value = PlayerStreamState(
                mediaId = mediaId,
                episodeId = targetEpisodeId,
                isLoading = false,
                streams = streams
            )
        }
    }

    fun prepareSubtitlesForMedia(media: MediaItem, episodeId: String?) {
        val current = _subtitleState.value
        val sameTarget = current.mediaId == media.id && current.episodeId == episodeId
        if (!sameTarget) {
            subtitleSearchJob?.cancel()
            subtitleDownloadJob?.cancel()
            val defaultLang = repository.streamLanguage.value.takeIf { it.isNotBlank() } ?: "en"
            _subtitleState.value = SubtitleUiState(
                mediaId = media.id,
                episodeId = episodeId,
                selectedLanguageFilter = defaultLang,
                isConfigured = OpenSubtitlesClient.isConfigured()
            )
        }
    }

    fun searchSubtitles(
        media: MediaItem,
        episodeId: String?,
        languageFilter: String = _subtitleState.value.selectedLanguageFilter,
        forceRefresh: Boolean = false
    ) {
        val configured = OpenSubtitlesClient.isConfigured()
        val sameTarget = _subtitleState.value.mediaId == media.id &&
            _subtitleState.value.episodeId == episodeId
        val activeSub = if (sameTarget) _subtitleState.value.activeSubtitle else null
        val remaining = _subtitleState.value.remainingDownloads

        if (!configured) {
            _subtitleState.value = SubtitleUiState(
                mediaId = media.id,
                episodeId = episodeId,
                selectedLanguageFilter = languageFilter,
                activeSubtitle = activeSub,
                isConfigured = false,
                remainingDownloads = remaining
            )
            return
        }

        subtitleSearchJob?.cancel()
        subtitleSearchJob = viewModelScope.launch {
            _subtitleState.update {
                it.copy(
                    mediaId = media.id,
                    episodeId = episodeId,
                    selectedLanguageFilter = languageFilter,
                    isSearching = true,
                    errorMessage = null,
                    activeSubtitle = activeSub,
                    isConfigured = true,
                    results = if (sameTarget && it.selectedLanguageFilter == languageFilter && !forceRefresh) it.results else emptyList()
                )
            }
            val result = openSubtitlesClient.searchSubtitles(
                media = media,
                episodeId = episodeId,
                languageFilter = languageFilter,
                forceRefresh = forceRefresh
            )
            result.onSuccess { items ->
                _subtitleState.update { current ->
                    if (current.mediaId == media.id &&
                        current.episodeId == episodeId &&
                        current.selectedLanguageFilter == languageFilter
                    ) {
                        current.copy(
                            isSearching = false,
                            results = items,
                            errorMessage = null
                        )
                    } else current
                }
            }.onFailure { err ->
                _subtitleState.update { current ->
                    if (current.mediaId == media.id &&
                        current.episodeId == episodeId &&
                        current.selectedLanguageFilter == languageFilter
                    ) {
                        current.copy(
                            isSearching = false,
                            errorMessage = err.message ?: "Unable to search OpenSubtitles."
                        )
                    } else current
                }
            }
        }
    }

    fun selectSubtitle(item: OpenSubtitleItem, onReady: (String) -> Unit = {}) {
        subtitleDownloadJob?.cancel()
        subtitleDownloadJob = viewModelScope.launch {
            _subtitleState.update {
                it.copy(isDownloadingFileId = item.fileId, errorMessage = null)
            }
            val res = openSubtitlesClient.downloadSubtitle(item)
            res.onSuccess { downloaded ->
                _subtitleState.update {
                    it.copy(
                        isDownloadingFileId = null,
                        activeSubtitle = downloaded.activeSubtitle,
                        remainingDownloads = downloaded.remainingDownloads ?: it.remainingDownloads,
                        errorMessage = null
                    )
                }
                onReady(item.displayTitle)
            }.onFailure { err ->
                _subtitleState.update {
                    it.copy(
                        isDownloadingFileId = null,
                        errorMessage = err.message ?: "Failed to download subtitle."
                    )
                }
            }
        }
    }

    fun clearActiveSubtitle() {
        subtitleDownloadJob?.cancel()
        _subtitleState.update {
            it.copy(activeSubtitle = null, isDownloadingFileId = null)
        }
    }

    private fun invalidateAndRefreshStreams() {
        playerStreamsJob?.cancel()
        _playerStreamState.value = PlayerStreamState()
        val currentDetail = _detailState.value ?: return
        _detailState.update { it?.copy(isLoadingStreams = true) }
        viewModelScope.launch {
            val freshStreams = repository.resolveVixSrcStreams(
                media = currentDetail.media,
                episodeId = currentDetail.selectedEpisodeId
            )
            _detailState.update { latest ->
                if (latest?.media?.id == currentDetail.media.id &&
                    latest.selectedEpisodeId == currentDetail.selectedEpisodeId
                ) {
                    latest.copy(isLoadingStreams = false, streams = freshStreams)
                } else {
                    latest
                }
            }
        }
    }

    fun setStreamLanguage(lang: String) {
        repository.setStreamLanguage(lang)
        invalidateAndRefreshStreams()
        syncCatalogs()
    }

    fun updateVixsrcBaseUrl(url: String) {
        repository.updateVixsrcBaseUrl(url)
        invalidateAndRefreshStreams()
    }

    fun updateStreamFlixBaseUrl(url: String) {
        repository.updateStreamFlixBaseUrl(url)
        invalidateAndRefreshStreams()
        checkStreamFlixHealth()
    }

    fun toggleStreamFlixEnabled() {
        repository.toggleStreamFlixEnabled()
        invalidateAndRefreshStreams()
        checkStreamFlixHealth()
    }

    fun checkStreamFlixHealth() {
        viewModelScope.launch {
            repository.checkStreamFlixHealth()
        }
    }
}
