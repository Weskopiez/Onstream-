package com.example.ui.screens

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import android.view.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import com.example.util.SubtitleCue
import com.example.util.SubtitleCueParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.model.ActiveExternalSubtitle
import com.example.data.model.MediaItem
import com.example.data.model.OpenSubtitleItem
import com.example.data.model.ResolvedStream
import com.example.data.model.SubtitleUiState
import com.example.data.model.VideoQualityOption
import java.io.File
import android.net.Uri
import com.example.ui.theme.LocalAdaptiveLayout
import com.example.ui.theme.OnStreamAccent
import com.example.ui.theme.OnStreamBg
import com.example.ui.theme.OnStreamCardBg
import com.example.ui.theme.OnStreamSecondary
import com.example.ui.theme.OnStreamStroke
import com.example.ui.theme.OnStreamSurface
import com.example.ui.theme.OnStreamSurfaceVariant
import com.example.ui.theme.OnStreamTextGray
import com.example.ui.theme.OnStreamTextWhite
import com.yourpackage.network.NetworkClient
import kotlinx.coroutines.delay

private val DEFAULT_PLAYER_USER_AGENT: String
    get() = NetworkClient.runtimeUserAgent

private const val DEFAULT_QUALITY_HEIGHT = 720
private const val DEFAULT_QUALITY_WIDTH = 1280
private const val DEFAULT_QUALITY_ID = "720p"

private enum class PlayerDrawerTab {
    QUALITY,
    SUBTITLES,
    SOURCES
}

private data class PlayerQualityOption(
    val id: String,
    val label: String,
    val width: Int = 0,
    val height: Int = 0,
    val bitrate: Int = 0,
    val trackGroup: TrackGroup? = null,
    val trackIndex: Int = -1,
    val variantUrl: String? = null
)

private val PlayerOverlayScrim = Brush.verticalGradient(
    0.0f to Color.Black.copy(alpha = 0.72f),
    0.35f to Color.Transparent,
    0.65f to Color.Transparent,
    1.0f to Color.Black.copy(alpha = 0.85f)
)

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalComposeUiApi::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(
    media: MediaItem,
    episodeTitle: String?,
    streamUrl: String? = null,
    streamLabel: String? = null,
    streams: List<ResolvedStream> = emptyList(),
    isLoadingStreams: Boolean = false,
    preferredAudioLanguage: String = "en",
    lowSpecMode: Boolean = false,
    initialPositionMs: Long = 0L,
    subtitleState: SubtitleUiState = SubtitleUiState(),
    onSaveProgress: (positionMs: Long, durationMs: Long) -> Unit = { _, _ -> },
    onSearchSubtitles: (languageFilter: String, forceRefresh: Boolean) -> Unit = { _, _ -> },
    onSelectSubtitle: (item: OpenSubtitleItem, onReady: (String) -> Unit) -> Unit = { _, _ -> },
    onDisableSubtitles: () -> Unit = {},
    onRefreshStreams: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var selectedStreamUrl by remember(media.id, episodeTitle, streamUrl) {
        mutableStateOf(streamUrl?.takeIf { it.isNotBlank() })
    }
    var baseMasterStreamUrl by remember(media.id, episodeTitle, streamUrl) {
        mutableStateOf(streamUrl?.takeIf { it.isNotBlank() })
    }
    var baseMasterQualities by remember(media.id, episodeTitle, streamUrl) {
        mutableStateOf<List<VideoQualityOption>>(emptyList())
    }
    var selectedStreamLabel by remember(media.id, episodeTitle, streamLabel) {
        mutableStateOf(streamLabel?.takeIf { it.isNotBlank() })
    }
    var selectedStreamAddonName by remember(media.id, episodeTitle, streamUrl, streamLabel) {
        mutableStateOf(streamLabel?.takeIf { it.isNotBlank() })
    }
    var selectedStreamMimeType by remember(media.id, episodeTitle, streamUrl) {
        mutableStateOf<String?>(null)
    }
    var selectedRequestHeaders by remember(media.id, episodeTitle, streamUrl) {
        mutableStateOf<Map<String, String>>(emptyMap())
    }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var autoRetryCount by remember(media.id, episodeTitle) { mutableIntStateOf(0) }
    var playbackErrorMessage by remember { mutableStateOf<String?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    val failedStreams = remember(media.id, episodeTitle) { mutableStateMapOf<String, String>() }
    val hasExplicitStreamSelection = remember(media.id, episodeTitle, streamUrl) {
        !streamUrl.isNullOrBlank()
    }
    var hasAutoSelectedInitialStream by remember(media.id, episodeTitle, streamUrl) {
        mutableStateOf(false)
    }
    var pendingResumePositionMs by remember(media.id, episodeTitle, initialPositionMs) {
        mutableLongStateOf(initialPositionMs.coerceAtLeast(0L))
    }
    var resumedFromSavedNoticeShown by remember(media.id, episodeTitle, initialPositionMs) {
        mutableStateOf(false)
    }
    val latestOnSaveProgress by rememberUpdatedState(onSaveProgress)

    val activeStreamUrl: String? = selectedStreamUrl
    val matchedStream = remember(activeStreamUrl, baseMasterStreamUrl, selectedStreamAddonName, streams) {
        val lookupUrl = activeStreamUrl?.takeIf { it.isNotBlank() }
        val fallbackUrl = baseMasterStreamUrl?.takeIf { it.isNotBlank() }
        fun findByUrl(url: String?): ResolvedStream? {
            if (url.isNullOrBlank()) return null
            return streams.firstOrNull {
                it.url == url &&
                    (selectedStreamAddonName == null || it.providerName.equals(selectedStreamAddonName, ignoreCase = true))
            } ?: streams.firstOrNull { it.url == url }
        }
        findByUrl(lookupUrl) ?: findByUrl(fallbackUrl)
    }
    val matchedStreamHeaders = matchedStream?.requestHeaders.orEmpty()
    val effectiveHeaders = remember(matchedStreamHeaders, selectedRequestHeaders) {
        if (selectedRequestHeaders.isNotEmpty()) selectedRequestHeaders else matchedStreamHeaders
    }
    val effectiveMimeType = selectedStreamMimeType ?: matchedStream?.mimeType
    val waitingForStreamHeaders = !activeStreamUrl.isNullOrBlank() &&
        effectiveHeaders.isEmpty() &&
        matchedStream == null &&
        isLoadingStreams

    val latestActiveUrl by rememberUpdatedState(activeStreamUrl)
    val latestActiveAddonName by rememberUpdatedState(selectedStreamAddonName ?: matchedStream?.providerName)
    val latestStreams by rememberUpdatedState(streams)
    val latestLowSpecMode by rememberUpdatedState(lowSpecMode)
    val latestIsLoadingStreams by rememberUpdatedState(isLoadingStreams)
    var externalSubtitleCues by remember(media.id, episodeTitle) {
        mutableStateOf<List<SubtitleCue>>(emptyList())
    }
    var subtitlePositionMs by remember { mutableLongStateOf(0L) }
    var activeSubtitleCueText by remember { mutableStateOf<String?>(null) }

    val trackSelector = remember(media.id, lowSpecMode) {
        DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setPreferredAudioLanguage(preferredAudioLanguage.ifBlank { "en" })
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .setMaxVideoSize(DEFAULT_QUALITY_WIDTH, DEFAULT_QUALITY_HEIGHT)
                .apply {
                    if (lowSpecMode) {
                        setMaxVideoBitrate(10_000_000)
                    }
                }
                .build()
        }
    }

    LaunchedEffect(trackSelector, preferredAudioLanguage) {
        val targetLang = preferredAudioLanguage.ifBlank { "en" }
        trackSelector.parameters = trackSelector.buildUponParameters()
            .setPreferredAudioLanguage(targetLang)
            .build()
    }

    val exoPlayer = remember(media.id, lowSpecMode, trackSelector) {
        val defaultHttpFactory = OkHttpDataSource.Factory(NetworkClient.playerOkHttpClient)
            .setUserAgent(DEFAULT_PLAYER_USER_AGENT)
        val loadControl = DefaultLoadControl.Builder()
            .apply {
                if (lowSpecMode) {
                    setBufferDurationsMs(10_000, 25_000, 2_000, 4_000)
                    setTargetBufferBytes(12 * 1024 * 1024)
                    setPrioritizeTimeOverSizeThresholds(true)
                }
            }
            .build()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        val defaultDataSourceFactory = DefaultDataSource.Factory(context, defaultHttpFactory)
        ExoPlayer.Builder(context)
            .setAudioAttributes(audioAttributes, true)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(defaultDataSourceFactory))
            .build()
    }

    var hasActiveStreamBecomeReady by remember(activeStreamUrl, reloadNonce) {
        mutableStateOf(false)
    }
    var exoVideoQualities by remember(activeStreamUrl, reloadNonce) {
        mutableStateOf<List<PlayerQualityOption>>(emptyList())
    }
    var selectedQualityId by remember(media.id, episodeTitle) {
        mutableStateOf(DEFAULT_QUALITY_ID)
    }
    var activeVideoResolutionLabel by remember(activeStreamUrl, reloadNonce) {
        mutableStateOf<String?>(null)
    }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }

    LaunchedEffect(
        exoPlayer,
        activeStreamUrl,
        effectiveHeaders,
        effectiveMimeType,
        waitingForStreamHeaders,
        reloadNonce
    ) {
        playbackErrorMessage = null
        hasActiveStreamBecomeReady = false
        val targetUrl = activeStreamUrl
        if (targetUrl.isNullOrBlank()) {
            isBuffering = false
            isPlaying = false
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            return@LaunchedEffect
        }
        if (waitingForStreamHeaders) {
            isBuffering = true
            return@LaunchedEffect
        }
        val customUserAgent = effectiveHeaders.entries
            .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
            ?.value
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_PLAYER_USER_AGENT
        val blockedHeaders = setOf("user-agent", "host", "content-length", "connection", "transfer-encoding", "keep-alive")
        val nonUaHeaders = buildMap<String, String> {
            effectiveHeaders.forEach { (key, value) ->
                if (key.lowercase() !in blockedHeaders && value.isNotBlank()) {
                    put(key, value)
                }
            }
            if (keys.none { it.equals("Accept", ignoreCase = true) }) {
                put("Accept", "*/*")
            }
        }

        val httpFactory = OkHttpDataSource.Factory(NetworkClient.playerOkHttpClient)
            .setUserAgent(customUserAgent)
        if (nonUaHeaders.isNotEmpty()) {
            httpFactory.setDefaultRequestProperties(nonUaHeaders)
        }

        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val sourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
        val resolvedMimeType = effectiveMimeType ?: when {
            targetUrl.contains(".m3u8", ignoreCase = true) ||
                targetUrl.contains("/playlist/", ignoreCase = true) ||
                targetUrl.contains("type=hls", ignoreCase = true) -> MimeTypes.APPLICATION_M3U8
            targetUrl.contains(".mpd", ignoreCase = true) -> MimeTypes.APPLICATION_MPD
            else -> null
        }
        val mediaItemBuilder = ExoMediaItem.Builder().setUri(targetUrl)
        if (!resolvedMimeType.isNullOrBlank()) {
            mediaItemBuilder.setMimeType(resolvedMimeType)
        }
        // Keep ExoPlayer's built-in text track disabled so external OpenSubtitles v3 cues render
        // instantaneously via our live overlay without ever tearing down or reloading the stream.
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        exoPlayer.setMediaSource(sourceFactory.createMediaSource(mediaItemBuilder.build()))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    var currentPosition by remember { mutableLongStateOf(0L) }
    var bufferedPosition by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var lastManualSeekAtMs by remember { mutableLongStateOf(0L) }
    var pendingSeekTargetMs by remember { mutableStateOf<Long?>(null) }
    var pendingSeekCommitTick by remember { mutableIntStateOf(0) }
    var seekPreviewDeltaMs by remember { mutableLongStateOf(0L) }
    var seekPreviewLabel by remember { mutableStateOf<String?>(null) }
    var isUserDraggingSlider by remember { mutableStateOf(false) }
    var dragPreviewFraction by remember { mutableStateOf(0f) }
    var playerContainerSize by remember { mutableStateOf(IntSize.Zero) }
    var showControls by remember { mutableStateOf(true) }
    var showSourcesTab by remember { mutableStateOf(false) }
    var drawerTab by remember { mutableStateOf(PlayerDrawerTab.SOURCES) }
    var lastOpenedDrawerTab by remember { mutableStateOf(PlayerDrawerTab.SOURCES) }
    var interactionNonce by remember { mutableIntStateOf(0) }

    val effectiveManifestQualities = remember(baseMasterQualities, matchedStream?.availableQualities) {
        val fromMatched = matchedStream?.availableQualities.orEmpty()
        when {
            fromMatched.size > baseMasterQualities.size -> fromMatched
            baseMasterQualities.isNotEmpty() -> baseMasterQualities
            else -> fromMatched
        }
    }

    val qualityOptions = remember(exoVideoQualities, effectiveManifestQualities) {
        val parsed = when {
            exoVideoQualities.size > 1 -> exoVideoQualities
            effectiveManifestQualities.size > 1 -> effectiveManifestQualities.map { variant ->
                // Never pass video-only HLS variant playlists here; stay on the master playlist
                // so demuxed #EXT-X-MEDIA audio tracks continue playing when switching resolution.
                PlayerQualityOption(
                    id = "${variant.height}p",
                    label = variant.label,
                    width = variant.width,
                    height = variant.height,
                    bitrate = variant.bitrate
                )
            }
            exoVideoQualities.isNotEmpty() -> exoVideoQualities
            effectiveManifestQualities.isNotEmpty() -> effectiveManifestQualities.map { variant ->
                PlayerQualityOption(
                    id = "${variant.height}p",
                    label = variant.label,
                    width = variant.width,
                    height = variant.height,
                    bitrate = variant.bitrate
                )
            }
            else -> emptyList()
        }
        listOf(PlayerQualityOption(id = "auto", label = "Auto")) + parsed
    }

    val selectedQualityOption = remember(qualityOptions, selectedQualityId) {
        qualityOptions.firstOrNull { it.id == selectedQualityId } ?: qualityOptions.first()
    }

    var pendingQualityTargetHeight by remember(media.id, episodeTitle) { mutableIntStateOf(DEFAULT_QUALITY_HEIGHT) }
    var pendingQualityTargetWidth by remember(media.id, episodeTitle) { mutableIntStateOf(DEFAULT_QUALITY_WIDTH) }

    val applyTrackSelectionForQuality: (Int, Int, Boolean) -> Boolean = { targetHeight, targetWidth, showNotice ->
        val targetLang = preferredAudioLanguage.ifBlank { "en" }
        val builder = exoPlayer.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .setPreferredAudioLanguage(targetLang)

        if (targetHeight <= 0) {
            if (lowSpecMode) {
                builder.setMaxVideoSize(1920, 1080)
                builder.setMaxVideoBitrate(10_000_000)
            } else {
                builder.clearVideoSizeConstraints()
                builder.setMaxVideoBitrate(Int.MAX_VALUE)
            }
            exoPlayer.trackSelectionParameters = builder.build()
            if (showNotice) statusNotice = "Quality: Auto (Adaptive)"
            true
        } else {
            // Find the best matching video track inside the currently loaded master playlist tracks
            // so we avoid stale TrackGroup references and never reload a video-only variant URL.
            var bestGroup: TrackGroup? = null
            var bestIndex = -1
            var bestBitrate = -1
            for (group in exoPlayer.currentTracks.groups) {
                if (group.type != C.TRACK_TYPE_VIDEO || !group.isSupported) continue
                for (i in 0 until group.length) {
                    if (!group.isTrackSupported(i)) continue
                    val fmt = group.getTrackFormat(i)
                    if (fmt.height == targetHeight) {
                        val br = fmt.bitrate.coerceAtLeast(0)
                        if (br >= bestBitrate) {
                            bestBitrate = br
                            bestGroup = group.mediaTrackGroup
                            bestIndex = i
                        }
                    }
                }
            }
            if (bestGroup != null && bestIndex >= 0) {
                builder
                    .setOverrideForType(TrackSelectionOverride(bestGroup, bestIndex))
                    .clearVideoSizeConstraints()
                    .setMaxVideoBitrate(Int.MAX_VALUE)
                exoPlayer.trackSelectionParameters = builder.build()
                if (showNotice) statusNotice = "Quality: ${resolutionLabel(targetHeight)}"
                true
            } else {
                val maxW = if (targetWidth > 0) targetWidth else Int.MAX_VALUE
                builder
                    .setMinVideoSize(0, (targetHeight - 20).coerceAtLeast(1))
                    .setMaxVideoSize(maxW, targetHeight)
                    .setMaxVideoBitrate(Int.MAX_VALUE)
                exoPlayer.trackSelectionParameters = builder.build()
                if (showNotice) statusNotice = "Quality: ${resolutionLabel(targetHeight)}"
                false
            }
        }
    }

    val applyQualitySelection: (PlayerQualityOption) -> Unit = { option ->
        selectedQualityId = option.id
        // Always ensure we play the master HLS playlist so audio renditions remain available.
        val masterUrl = baseMasterStreamUrl
        if (!masterUrl.isNullOrBlank() && masterUrl != activeStreamUrl) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (pos > 5_000L) pendingResumePositionMs = pos
            selectedStreamUrl = masterUrl
            reloadNonce += 1
        }
        if (option.id == "auto") {
            pendingQualityTargetHeight = 0
            pendingQualityTargetWidth = 0
            applyTrackSelectionForQuality(0, 0, true)
        } else {
            val targetH = option.height
            val targetW = option.width
            val appliedExact = applyTrackSelectionForQuality(targetH, targetW, true)
            if (appliedExact) {
                pendingQualityTargetHeight = 0
                pendingQualityTargetWidth = 0
            } else {
                pendingQualityTargetHeight = targetH
                pendingQualityTargetWidth = targetW
            }
        }
        interactionNonce += 1
    }

    val commitPendingSeek: () -> Unit = {
        val target = pendingSeekTargetMs
        if (target != null) {
            lastManualSeekAtMs = System.currentTimeMillis()
            exoPlayer.seekTo(target)
            currentPosition = target
            subtitlePositionMs = target
            activeSubtitleCueText = SubtitleCueParser.findActiveCueText(externalSubtitleCues, target)
            pendingSeekTargetMs = null
        }
    }

    val seekByWithOptions: (Long, Boolean, Boolean) -> Unit = { deltaMs, showSeekNotice, deferCommit ->
        val now = System.currentTimeMillis()
        val recentManualSeek = (now - lastManualSeekAtMs) < 1_500L
        val basePos = pendingSeekTargetMs
            ?: if (recentManualSeek) currentPosition
            else exoPlayer.currentPosition.coerceAtLeast(0L)
        val maxPos = if (duration > 0L) duration else Long.MAX_VALUE
        val target = (basePos + deltaMs).coerceIn(0L, maxPos)
        val sameDirection = (seekPreviewDeltaMs == 0L) ||
            (seekPreviewDeltaMs > 0L && deltaMs > 0L) ||
            (seekPreviewDeltaMs < 0L && deltaMs < 0L)
        val nextCumulativeDelta = if (recentManualSeek && sameDirection) {
            seekPreviewDeltaMs + deltaMs
        } else {
            deltaMs
        }
        seekPreviewDeltaMs = nextCumulativeDelta
        lastManualSeekAtMs = now
        currentPosition = target
        subtitlePositionMs = target
        activeSubtitleCueText = SubtitleCueParser.findActiveCueText(externalSubtitleCues, target)
        if (deferCommit) {
            pendingSeekTargetMs = target
            pendingSeekCommitTick += 1
        } else {
            pendingSeekTargetMs = null
            exoPlayer.seekTo(target)
        }
        if (showSeekNotice) {
            val deltaText = formatSeekDelta(nextCumulativeDelta)
            seekPreviewLabel = if (duration > 0L) {
                "$deltaText  •  ${formatDuration(target)} / ${formatDuration(duration)}"
            } else {
                "$deltaText  •  ${formatDuration(target)}"
            }
        }
        interactionNonce += 1
    }

    val seekBy: (Long, Boolean) -> Unit = { deltaMs, showSeekNotice ->
        seekByWithOptions(deltaMs, showSeekNotice, false)
    }

    val openDrawer: (PlayerDrawerTab) -> Unit = { tab ->
        drawerTab = tab
        lastOpenedDrawerTab = tab
        showSourcesTab = true
        interactionNonce += 1
    }

    val hiddenControlsFocusRequester = remember { FocusRequester() }
    val backButtonFocusRequester = remember { FocusRequester() }
    val qualityButtonFocusRequester = remember { FocusRequester() }
    val subtitlesButtonFocusRequester = remember { FocusRequester() }
    val sourcesButtonFocusRequester = remember { FocusRequester() }
    val rewindFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    val forwardFocusRequester = remember { FocusRequester() }
    val seekBackFocusRequester = remember { FocusRequester() }
    val seekSliderFocusRequester = remember { FocusRequester() }
    val seekForwardFocusRequester = remember { FocusRequester() }
    val errorOpenSourcesFocusRequester = remember { FocusRequester() }
    val errorSettingsFocusRequester = remember { FocusRequester() }
    val errorRetryFocusRequester = remember { FocusRequester() }
    val noStreamsRefreshFocusRequester = remember { FocusRequester() }
    val noStreamsSourcesFocusRequester = remember { FocusRequester() }
    val noStreamsSettingsFocusRequester = remember { FocusRequester() }
    var shouldRestoreDrawerTriggerFocus by remember { mutableStateOf(false) }

    BackHandler(enabled = showSourcesTab) {
        shouldRestoreDrawerTriggerFocus = true
        showSourcesTab = false
        showControls = true
        interactionNonce += 1
    }

    BackHandler(
        enabled = !showSourcesTab &&
            showControls &&
            playbackErrorMessage == null &&
            !activeStreamUrl.isNullOrBlank()
    ) {
        showControls = false
    }

    LaunchedEffect(activeStreamUrl, playbackErrorMessage) {
        if (activeStreamUrl.isNullOrBlank() || playbackErrorMessage != null) {
            showControls = true
        }
    }

    LaunchedEffect(showControls, showSourcesTab, playbackErrorMessage, activeStreamUrl, isLoadingStreams) {
        delay(80L)
        if (!showSourcesTab) {
            if (showControls) {
                runCatching {
                    when {
                        shouldRestoreDrawerTriggerFocus -> {
                            shouldRestoreDrawerTriggerFocus = false
                            when (lastOpenedDrawerTab) {
                                PlayerDrawerTab.QUALITY -> qualityButtonFocusRequester.requestFocus()
                                PlayerDrawerTab.SUBTITLES -> subtitlesButtonFocusRequester.requestFocus()
                                PlayerDrawerTab.SOURCES -> sourcesButtonFocusRequester.requestFocus()
                            }
                        }
                        playbackErrorMessage != null -> errorOpenSourcesFocusRequester.requestFocus()
                        !activeStreamUrl.isNullOrBlank() -> playPauseFocusRequester.requestFocus()
                        !isLoadingStreams -> noStreamsRefreshFocusRequester.requestFocus()
                        else -> sourcesButtonFocusRequester.requestFocus()
                    }
                }
            } else {
                runCatching { hiddenControlsFocusRequester.requestFocus() }
            }
        }
    }

    // Auto-select first working addon stream once streams finish loading (when launched via Watch Now)
    // and automatically recover if streams arrive after the current source already failed.
    LaunchedEffect(streams, isLoadingStreams, playbackErrorMessage) {
        if (!hasExplicitStreamSelection &&
            !hasAutoSelectedInitialStream &&
            selectedStreamUrl == null
        ) {
            if (streams.isNotEmpty()) {
                val firstCandidate = pickNextStreamCandidate(
                    streams = streams,
                    currentKey = null,
                    failedKeys = failedStreams,
                    lowSpecMode = lowSpecMode
                )
                if (firstCandidate != null) {
                    hasAutoSelectedInitialStream = true
                    statusNotice = "Source: ${firstCandidate.providerName} • ${firstCandidate.title}"
                    baseMasterStreamUrl = firstCandidate.url
                    baseMasterQualities = firstCandidate.availableQualities
                    selectedQualityId = DEFAULT_QUALITY_ID
                    pendingQualityTargetHeight = DEFAULT_QUALITY_HEIGHT
                    pendingQualityTargetWidth = DEFAULT_QUALITY_WIDTH
                    selectedStreamUrl = firstCandidate.url
                    selectedStreamLabel = "${firstCandidate.providerName} • ${firstCandidate.title}"
                    selectedStreamAddonName = firstCandidate.providerName
                    selectedStreamMimeType = firstCandidate.mimeType
                    selectedRequestHeaders = firstCandidate.requestHeaders
                    return@LaunchedEffect
                }
            }
            if (!isLoadingStreams) {
                hasAutoSelectedInitialStream = true
            }
        }

        if (playbackErrorMessage != null && autoRetryCount < 10) {
            val currentKey = streamIdentityKey(selectedStreamAddonName ?: matchedStream?.providerName, activeStreamUrl)
            val recoveryCandidate = pickNextStreamCandidate(
                streams = streams,
                currentKey = currentKey,
                failedKeys = failedStreams,
                lowSpecMode = lowSpecMode
            )
            if (recoveryCandidate != null) {
                autoRetryCount += 1
                playbackErrorMessage = null
                statusNotice = "Switching to ${recoveryCandidate.providerName}…"
                baseMasterStreamUrl = recoveryCandidate.url
                baseMasterQualities = recoveryCandidate.availableQualities
                selectedQualityId = DEFAULT_QUALITY_ID
                pendingQualityTargetHeight = DEFAULT_QUALITY_HEIGHT
                pendingQualityTargetWidth = DEFAULT_QUALITY_WIDTH
                selectedStreamUrl = recoveryCandidate.url
                selectedStreamLabel = "${recoveryCandidate.providerName} • ${recoveryCandidate.title}"
                selectedStreamAddonName = recoveryCandidate.providerName
                selectedStreamMimeType = recoveryCandidate.mimeType
                selectedRequestHeaders = recoveryCandidate.requestHeaders
            }
        }
    }

    // Auto-switch if a source stalls indefinitely while buffering before becoming ready.
    LaunchedEffect(activeStreamUrl, selectedStreamAddonName, waitingForStreamHeaders, reloadNonce, hasActiveStreamBecomeReady, playbackErrorMessage, isBuffering, streams.size) {
        val currentUrl = activeStreamUrl
        if (!currentUrl.isNullOrBlank() && !waitingForStreamHeaders && !hasActiveStreamBecomeReady && playbackErrorMessage == null && isBuffering) {
            delay(12_000L)
            if (!hasActiveStreamBecomeReady && playbackErrorMessage == null) {
                val currentKey = streamIdentityKey(latestActiveAddonName, currentUrl)
                val nextCandidate = pickNextStreamCandidate(
                    streams = latestStreams,
                    currentKey = currentKey,
                    failedKeys = failedStreams,
                    lowSpecMode = latestLowSpecMode
                )
                if (nextCandidate != null && autoRetryCount < 10) {
                    currentKey?.let { failedStreams[it] = "Timed out" }
                    autoRetryCount += 1
                    statusNotice = "Source timed out — switching to ${nextCandidate.providerName}…"
                    baseMasterStreamUrl = nextCandidate.url
                    baseMasterQualities = nextCandidate.availableQualities
                    selectedQualityId = DEFAULT_QUALITY_ID
                    pendingQualityTargetHeight = DEFAULT_QUALITY_HEIGHT
                    pendingQualityTargetWidth = DEFAULT_QUALITY_WIDTH
                    selectedStreamUrl = nextCandidate.url
                    selectedStreamLabel = "${nextCandidate.providerName} • ${nextCandidate.title}"
                    selectedStreamAddonName = nextCandidate.providerName
                    selectedStreamMimeType = nextCandidate.mimeType
                    selectedRequestHeaders = nextCandidate.requestHeaders
                }
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.height > 0) {
                    activeVideoResolutionLabel = resolutionLabel(videoSize.height)
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val byHeight = linkedMapOf<Int, PlayerQualityOption>()
                for (group in tracks.groups) {
                    if (group.type != C.TRACK_TYPE_VIDEO || !group.isSupported) continue
                    val mediaTrackGroup = group.mediaTrackGroup
                    for (trackIndex in 0 until group.length) {
                        if (!group.isTrackSupported(trackIndex)) continue
                        val format = group.getTrackFormat(trackIndex)
                        if (format.height <= 0) continue
                        val bitrate = format.bitrate.coerceAtLeast(0)
                        val existing = byHeight[format.height]
                        if (existing == null || bitrate > existing.bitrate) {
                            byHeight[format.height] = PlayerQualityOption(
                                id = "${format.height}p",
                                label = resolutionLabel(format.height),
                                width = format.width.coerceAtLeast(0),
                                height = format.height,
                                bitrate = bitrate,
                                trackGroup = mediaTrackGroup,
                                trackIndex = trackIndex
                            )
                        }
                    }
                }
                if (byHeight.isNotEmpty()) {
                    exoVideoQualities = byHeight.values.sortedWith(
                        compareByDescending<PlayerQualityOption> { it.height }
                            .thenByDescending { it.bitrate }
                    )
                    if (pendingQualityTargetHeight > 0) {
                        val targetH = pendingQualityTargetHeight
                        val chosenOption = byHeight[targetH]
                            ?: byHeight.entries
                                .filter { it.key < targetH }
                                .maxByOrNull { it.key }
                                ?.value
                            ?: byHeight.entries
                                .minByOrNull { it.key }
                                ?.value
                        if (chosenOption?.trackGroup != null && chosenOption.trackIndex >= 0) {
                            pendingQualityTargetHeight = 0
                            pendingQualityTargetWidth = 0
                            selectedQualityId = chosenOption.id
                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                                .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                                .setOverrideForType(TrackSelectionOverride(chosenOption.trackGroup, chosenOption.trackIndex))
                                .clearVideoSizeConstraints()
                                .setMaxVideoBitrate(Int.MAX_VALUE)
                                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                .setPreferredAudioLanguage(preferredAudioLanguage.ifBlank { "en" })
                                .build()
                            activeVideoResolutionLabel = chosenOption.label
                        }
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    hasActiveStreamBecomeReady = true
                    duration = exoPlayer.duration.coerceAtLeast(0L)
                    playbackErrorMessage = null
                    streamIdentityKey(latestActiveAddonName, latestActiveUrl)?.let { failedStreams.remove(it) }
                    if (pendingResumePositionMs > 5_000L) {
                        val maxTarget = if (duration > 0L) duration else pendingResumePositionMs
                        val resumeTarget = pendingResumePositionMs.coerceAtMost(maxTarget)
                        exoPlayer.seekTo(resumeTarget)
                        currentPosition = resumeTarget
                        if (initialPositionMs > 5_000L && !resumedFromSavedNoticeShown) {
                            resumedFromSavedNoticeShown = true
                            statusNotice = "Resumed at ${formatDuration(resumeTarget)}"
                        }
                        pendingResumePositionMs = 0L
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                val currentUrl = latestActiveUrl ?: return
                val currentKey = streamIdentityKey(latestActiveAddonName, currentUrl)
                val currentPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                if (hasActiveStreamBecomeReady && currentPos > 5_000L) {
                    pendingResumePositionMs = currentPos
                }

                val httpCause = generateSequence<Throwable>(error) { it.cause }
                    .take(5)
                    .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                    .firstOrNull()
                val errorSummary = if (httpCause != null) {
                    "HTTP ${httpCause.responseCode}"
                } else {
                    error.errorCodeName
                        .replace("ERROR_CODE_", "")
                        .replace("_", " ")
                        .lowercase()
                        .replaceFirstChar(Char::uppercase)
                }
                currentKey?.let { failedStreams[it] = errorSummary }

                val nextCandidate = pickNextStreamCandidate(
                    streams = latestStreams,
                    currentKey = currentKey,
                    failedKeys = failedStreams,
                    lowSpecMode = latestLowSpecMode
                )

                if (autoRetryCount < 10 && nextCandidate != null) {
                    autoRetryCount += 1
                    hasAutoSelectedInitialStream = true
                    statusNotice = "Source returned $errorSummary — switching to ${nextCandidate.providerName}…"
                    baseMasterStreamUrl = nextCandidate.url
                    baseMasterQualities = nextCandidate.availableQualities
                    selectedQualityId = DEFAULT_QUALITY_ID
                    pendingQualityTargetHeight = DEFAULT_QUALITY_HEIGHT
                    pendingQualityTargetWidth = DEFAULT_QUALITY_WIDTH
                    selectedStreamUrl = nextCandidate.url
                    selectedStreamLabel = "${nextCandidate.providerName} • ${nextCandidate.title}"
                    selectedStreamAddonName = nextCandidate.providerName
                    selectedStreamMimeType = nextCandidate.mimeType
                    selectedRequestHeaders = nextCandidate.requestHeaders
                } else {
                    playbackErrorMessage = when {
                        latestIsLoadingStreams -> "Source returned $errorSummary. Refreshing VixSrc stream…"
                        httpCause != null ->
                            "Stream returned HTTP ${httpCause.responseCode}. Try Refresh or open Settings."
                        else ->
                            "Playback error ($errorSummary). Try Refresh or open Settings."
                    }
                    showControls = true
                }
            }
        }
        exoPlayer.addListener(listener)

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                if (hasActiveStreamBecomeReady) {
                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val dur = exoPlayer.duration.coerceAtLeast(0L)
                    if (pos >= 10_000L) {
                        latestOnSaveProgress(pos, dur)
                    }
                }
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            if (hasActiveStreamBecomeReady) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration.coerceAtLeast(0L)
                if (pos >= 10_000L) {
                    latestOnSaveProgress(pos, dur)
                }
            }
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer, isPlaying, hasActiveStreamBecomeReady) {
        if (!isPlaying || !hasActiveStreamBecomeReady) return@LaunchedEffect
        while (true) {
            delay(5_000L)
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration.coerceAtLeast(0L)
            if (pos >= 10_000L) {
                latestOnSaveProgress(pos, dur)
            }
        }
    }

    LaunchedEffect(statusNotice) {
        if (statusNotice != null) {
            delay(3200L)
            statusNotice = null
        }
    }

    LaunchedEffect(pendingSeekCommitTick) {
        if (pendingSeekCommitTick > 0 && pendingSeekTargetMs != null) {
            delay(180L)
            commitPendingSeek()
        }
    }

    LaunchedEffect(seekPreviewLabel, lastManualSeekAtMs) {
        if (seekPreviewLabel != null && !isUserDraggingSlider) {
            delay(1100L)
            seekPreviewLabel = null
            seekPreviewDeltaMs = 0L
        }
    }

    LaunchedEffect(exoPlayer, isPlaying, showControls, showSourcesTab, isUserDraggingSlider) {
        if (!showControls || showSourcesTab || isUserDraggingSlider) return@LaunchedEffect
        if (pendingSeekTargetMs == null && System.currentTimeMillis() - lastManualSeekAtMs > 400L) {
            currentPosition = exoPlayer.currentPosition.coerceAtLeast(0L)
        }
        bufferedPosition = exoPlayer.bufferedPosition.coerceAtLeast(0L)
        val initialDuration = exoPlayer.duration
        if (initialDuration > 0L) duration = initialDuration
        while (isPlaying) {
            delay(400L)
            if (pendingSeekTargetMs == null && System.currentTimeMillis() - lastManualSeekAtMs > 400L) {
                currentPosition = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            bufferedPosition = exoPlayer.bufferedPosition.coerceAtLeast(0L)
            val d = exoPlayer.duration
            if (d > 0L) duration = d
        }
    }

    // Parse & swap external subtitle tracks instantaneously in memory — zero stream reload or restart.
    LaunchedEffect(subtitleState.activeSubtitle?.localFilePath) {
        val nextSub = subtitleState.activeSubtitle
        if (nextSub == null || nextSub.localFilePath.isBlank()) {
            externalSubtitleCues = emptyList()
            activeSubtitleCueText = null
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
            return@LaunchedEffect
        }
        val parsed = withContext(Dispatchers.IO) {
            SubtitleCueParser.parseFile(nextSub.localFilePath)
        }
        externalSubtitleCues = parsed
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        val livePos = pendingSeekTargetMs ?: exoPlayer.currentPosition.coerceAtLeast(0L)
        subtitlePositionMs = livePos
        activeSubtitleCueText = SubtitleCueParser.findActiveCueText(parsed, livePos)
    }

    // Lightweight 120ms cue sync ticker active only when external subtitles are loaded.
    LaunchedEffect(exoPlayer, externalSubtitleCues, isPlaying, isBuffering) {
        if (externalSubtitleCues.isEmpty()) {
            activeSubtitleCueText = null
            return@LaunchedEffect
        }
        val syncNow = {
            val pos = pendingSeekTargetMs ?: exoPlayer.currentPosition.coerceAtLeast(0L)
            subtitlePositionMs = pos
            activeSubtitleCueText = SubtitleCueParser.findActiveCueText(externalSubtitleCues, pos)
        }
        syncNow()
        while (isPlaying) {
            delay(120L)
            syncNow()
        }
    }

    LaunchedEffect(showControls, isPlaying, showSourcesTab, playbackErrorMessage, interactionNonce) {
        if (showControls && isPlaying && !showSourcesTab && playbackErrorMessage == null) {
            delay(5000L)
            showControls = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { playerContainerSize = it }
            .onPreviewKeyEvent { keyEvent ->
                val keyCode = keyEvent.nativeKeyEvent.keyCode
                if (keyEvent.type == KeyEventType.KeyUp) {
                    if (keyCode == KeyEvent.KEYCODE_MEDIA_REWIND ||
                        keyCode == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD ||
                        keyCode == KeyEvent.KEYCODE_DPAD_LEFT ||
                        keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                    ) {
                        commitPendingSeek()
                    }
                    return@onPreviewKeyEvent false
                }
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (showControls && !showSourcesTab) {
                    interactionNonce += 1
                }
                val repeatCount = keyEvent.nativeKeyEvent.repeatCount
                when (keyCode) {
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        showControls = true
                        interactionNonce += 1
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY -> {
                        exoPlayer.play()
                        showControls = true
                        interactionNonce += 1
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        exoPlayer.pause()
                        showControls = true
                        interactionNonce += 1
                        true
                    }
                    KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_INFO -> {
                        if (showSourcesTab) {
                            shouldRestoreDrawerTriggerFocus = true
                            showSourcesTab = false
                            showControls = true
                            interactionNonce += 1
                        } else {
                            openDrawer(lastOpenedDrawerTab)
                        }
                        true
                    }
                    KeyEvent.KEYCODE_CAPTIONS -> {
                        openDrawer(PlayerDrawerTab.SUBTITLES)
                        if (subtitleState.results.isEmpty() && !subtitleState.isSearching && subtitleState.isConfigured) {
                            onSearchSubtitles(subtitleState.selectedLanguageFilter, false)
                        }
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_REWIND -> {
                        val step = acceleratedSeekStepMs(repeatCount)
                        seekByWithOptions(-step, true, repeatCount > 0)
                        showControls = true
                        interactionNonce += 1
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        val step = acceleratedSeekStepMs(repeatCount)
                        seekByWithOptions(step, true, repeatCount > 0)
                        showControls = true
                        interactionNonce += 1
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER,
                    KeyEvent.KEYCODE_SPACE,
                    KeyEvent.KEYCODE_DPAD_UP,
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (!showControls && !showSourcesTab) {
                            showControls = true
                            interactionNonce += 1
                            true
                        } else {
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!showControls && !showSourcesTab) {
                            val step = acceleratedSeekStepMs(repeatCount)
                            seekByWithOptions(-step, true, repeatCount > 0)
                            showControls = true
                            interactionNonce += 1
                            true
                        } else {
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!showControls && !showSourcesTab) {
                            val step = acceleratedSeekStepMs(repeatCount)
                            seekByWithOptions(step, true, repeatCount > 0)
                            showControls = true
                            interactionNonce += 1
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        if (showSourcesTab) {
                            shouldRestoreDrawerTriggerFocus = true
                            showSourcesTab = false
                            showControls = true
                        } else {
                            showControls = !showControls
                        }
                        interactionNonce += 1
                    },
                    onDoubleTap = { offset ->
                        if (showSourcesTab) return@detectTapGestures
                        val width = playerContainerSize.width.toFloat()
                        if (width <= 0f) return@detectTapGestures
                        val xFraction = offset.x / width
                        when {
                            xFraction < 0.35f -> {
                                seekBy(-10_000L, true)
                                showControls = true
                            }
                            xFraction > 0.65f -> {
                                seekBy(10_000L, true)
                                showControls = true
                            }
                            else -> {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                showControls = true
                            }
                        }
                        interactionNonce += 1
                    }
                )
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    isFocusable = false
                    subtitleView?.apply {
                        setStyle(
                            CaptionStyleCompat(
                                android.graphics.Color.WHITE,
                                android.graphics.Color.argb(145, 0, 0, 0),
                                android.graphics.Color.TRANSPARENT,
                                CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                                android.graphics.Color.BLACK,
                                null
                            )
                        )
                        setFractionalTextSize(0.052f)
                        setBottomPaddingFraction(0.06f)
                    }
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                view.player = exoPlayer
            },
            modifier = Modifier.fillMaxSize()
        )

        // Keeps a valid focus node while controls are hidden so D-pad events are never dropped on TV.
        if (!showControls && !showSourcesTab) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(hiddenControlsFocusRequester)
                    .focusable()
            )
        }

        // Instant zero-reload external subtitle overlay synced directly to ExoPlayer position
        val cueToShow = activeSubtitleCueText
        if (!cueToShow.isNullOrBlank()) {
            val layout = LocalAdaptiveLayout.current
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(
                        start = if (layout.isCompactWidth) 20.dp else 64.dp,
                        end = if (layout.isCompactWidth) 20.dp else 64.dp,
                        bottom = when {
                            showControls && !showSourcesTab -> if (layout.isShortHeight) 118.dp else 138.dp
                            else -> if (layout.isCompactWidth) 28.dp else 44.dp
                        }
                    )
            ) {
                Text(
                    text = cueToShow,
                    color = Color.White,
                    fontSize = if (layout.isCompactWidth) 16.sp else 22.sp,
                    lineHeight = if (layout.isCompactWidth) 22.sp else 29.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .background(
                            color = Color.Black.copy(alpha = 0.68f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("player_external_subtitle_text")
                )
            }
        }

        if (isBuffering && playbackErrorMessage == null) {
            CircularProgressIndicator(
                color = OnStreamAccent,
                modifier = Modifier
                    .size(48.dp)
                    .align(Alignment.Center)
            )
        }

        if (!statusNotice.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = OnStreamSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, OnStreamAccent.copy(alpha = 0.6f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 80.dp, start = 24.dp, end = 24.dp)
            ) {
                Text(
                    text = statusNotice.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnStreamAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = showControls && !showSourcesTab,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            val layout = LocalAdaptiveLayout.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PlayerOverlayScrim)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(
                        horizontal = if (layout.isCompactWidth) 12.dp else 24.dp,
                        vertical = if (layout.isShortHeight) 10.dp else 18.dp
                    )
            ) {
                val errorText = playbackErrorMessage
                val topDownLeftTarget = when {
                    errorText != null -> errorOpenSourcesFocusRequester
                    activeStreamUrl.isNullOrBlank() && !isLoadingStreams -> noStreamsRefreshFocusRequester
                    activeStreamUrl.isNullOrBlank() -> FocusRequester.Cancel
                    else -> rewindFocusRequester
                }
                val topDownCenterTarget = when {
                    errorText != null -> errorSettingsFocusRequester
                    activeStreamUrl.isNullOrBlank() && !isLoadingStreams -> noStreamsSourcesFocusRequester
                    activeStreamUrl.isNullOrBlank() -> FocusRequester.Cancel
                    else -> playPauseFocusRequester
                }
                val topDownRightTarget = when {
                    errorText != null -> errorRetryFocusRequester
                    activeStreamUrl.isNullOrBlank() && !isLoadingStreams -> noStreamsSettingsFocusRequester
                    activeStreamUrl.isNullOrBlank() -> FocusRequester.Cancel
                    else -> forwardFocusRequester
                }

                // Top bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (layout.isCompactWidth) 8.dp else 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                ) {
                    var isBackFocused by remember { mutableStateOf(false) }
                    val backScale by animateFloatAsState(
                        targetValue = if (isBackFocused) 1.1f else 1f,
                        animationSpec = spring(),
                        label = "player_back_scale"
                    )
                    Surface(
                        onClick = onBack,
                        shape = CircleShape,
                        color = if (isBackFocused) OnStreamAccent else OnStreamSurface.copy(alpha = 0.85f),
                        border = BorderStroke(
                            width = if (isBackFocused) 2.dp else 1.dp,
                            color = if (isBackFocused) Color.White else OnStreamStroke
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .graphicsLayer {
                                scaleX = backScale
                                scaleY = backScale
                            }
                            .focusRequester(backButtonFocusRequester)
                            .focusProperties {
                                up = FocusRequester.Cancel
                                left = FocusRequester.Cancel
                                right = qualityButtonFocusRequester
                                down = topDownLeftTarget
                            }
                            .onFocusChanged {
                                isBackFocused = it.isFocused
                                if (it.isFocused) interactionNonce += 1
                            }
                            .testTag("player_back_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = if (isBackFocused) OnStreamBg else OnStreamTextWhite
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = media.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = OnStreamTextWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitleText = listOfNotNull(
                            episodeTitle?.takeIf { it.isNotBlank() },
                            selectedStreamLabel?.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        if (subtitleText.isNotBlank()) {
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnStreamAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Quality / Resolution selector pill button
                    var isQualityFocused by remember { mutableStateOf(false) }
                    val qualityScale by animateFloatAsState(
                        targetValue = if (isQualityFocused) 1.06f else 1f,
                        animationSpec = spring(),
                        label = "player_quality_scale"
                    )
                    val qualityButtonLabel = if (selectedQualityId == "auto") {
                        stringResource(id = R.string.player_quality_auto).uppercase()
                    } else {
                        selectedQualityOption.label
                    }
                    Surface(
                        onClick = { openDrawer(PlayerDrawerTab.QUALITY) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isQualityFocused) OnStreamAccent else OnStreamSurface.copy(alpha = 0.9f),
                        border = BorderStroke(
                            width = if (isQualityFocused) 2.dp else 1.dp,
                            color = if (isQualityFocused) Color.White else OnStreamStroke
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .graphicsLayer {
                                scaleX = qualityScale
                                scaleY = qualityScale
                            }
                            .focusRequester(qualityButtonFocusRequester)
                            .focusProperties {
                                up = FocusRequester.Cancel
                                left = backButtonFocusRequester
                                right = subtitlesButtonFocusRequester
                                down = topDownCenterTarget
                            }
                            .onFocusChanged {
                                isQualityFocused = it.isFocused
                                if (it.isFocused) interactionNonce += 1
                            }
                            .testTag("player_quality_tab")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(
                                horizontal = if (layout.isCompactWidth) 10.dp else 12.dp,
                                vertical = 10.dp
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.HighQuality,
                                contentDescription = stringResource(id = R.string.player_quality_tab),
                                tint = if (isQualityFocused) OnStreamBg else OnStreamAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            if (!layout.isCompactWidth) {
                                Text(
                                    text = qualityButtonLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isQualityFocused) OnStreamBg else OnStreamTextWhite
                                )
                            }
                            val liveBadge = if (selectedQualityId == "auto") activeVideoResolutionLabel else null
                            if (!liveBadge.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .background(
                                            color = if (isQualityFocused) OnStreamBg else OnStreamAccent.copy(alpha = 0.22f),
                                            shape = RoundedCornerShape(6.dp)
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = liveBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OnStreamAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Subtitles pill button (OpenSubtitles)
                    var isSubtitlesFocused by remember { mutableStateOf(false) }
                    val subtitlesScale by animateFloatAsState(
                        targetValue = if (isSubtitlesFocused) 1.06f else 1f,
                        animationSpec = spring(),
                        label = "player_subtitles_scale"
                    )
                    val activeSubLang = subtitleState.activeSubtitle?.item?.languageBadge
                    Surface(
                        onClick = {
                            openDrawer(PlayerDrawerTab.SUBTITLES)
                            if (subtitleState.results.isEmpty() && !subtitleState.isSearching && subtitleState.isConfigured) {
                                onSearchSubtitles(subtitleState.selectedLanguageFilter, false)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            isSubtitlesFocused -> OnStreamAccent
                            activeSubLang != null -> OnStreamAccent.copy(alpha = 0.22f)
                            else -> OnStreamSurface.copy(alpha = 0.9f)
                        },
                        border = BorderStroke(
                            width = if (isSubtitlesFocused || activeSubLang != null) 2.dp else 1.dp,
                            color = when {
                                isSubtitlesFocused -> Color.White
                                activeSubLang != null -> OnStreamAccent
                                else -> OnStreamStroke
                            }
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .graphicsLayer {
                                scaleX = subtitlesScale
                                scaleY = subtitlesScale
                            }
                            .focusRequester(subtitlesButtonFocusRequester)
                            .focusProperties {
                                up = FocusRequester.Cancel
                                left = qualityButtonFocusRequester
                                right = sourcesButtonFocusRequester
                                down = topDownCenterTarget
                            }
                            .onFocusChanged {
                                isSubtitlesFocused = it.isFocused
                                if (it.isFocused) interactionNonce += 1
                            }
                            .testTag("player_subtitles_tab")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ClosedCaption,
                                contentDescription = stringResource(id = R.string.player_subtitles_tab),
                                tint = if (isSubtitlesFocused) OnStreamBg else OnStreamAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = activeSubLang ?: "CC",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSubtitlesFocused) OnStreamBg else OnStreamTextWhite
                            )
                        }
                    }

                    // Sources Tab pill button in the media player
                    var isSourcesFocused by remember { mutableStateOf(false) }
                    val sourcesScale by animateFloatAsState(
                        targetValue = if (isSourcesFocused) 1.06f else 1f,
                        animationSpec = spring(),
                        label = "player_sources_scale"
                    )
                    Surface(
                        onClick = { openDrawer(PlayerDrawerTab.SOURCES) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSourcesFocused) OnStreamAccent else OnStreamSurface.copy(alpha = 0.9f),
                        border = BorderStroke(
                            width = if (isSourcesFocused) 2.dp else 1.dp,
                            color = if (isSourcesFocused) Color.White else OnStreamAccent.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .graphicsLayer {
                                scaleX = sourcesScale
                                scaleY = sourcesScale
                            }
                            .focusRequester(sourcesButtonFocusRequester)
                            .focusProperties {
                                up = FocusRequester.Cancel
                                left = subtitlesButtonFocusRequester
                                right = FocusRequester.Cancel
                                down = topDownRightTarget
                            }
                            .onFocusChanged {
                                isSourcesFocused = it.isFocused
                                if (it.isFocused) interactionNonce += 1
                            }
                            .testTag("player_sources_tab")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (layout.isCompactWidth) 4.dp else 8.dp),
                            modifier = Modifier.padding(
                                horizontal = if (layout.isCompactWidth) 10.dp else 14.dp,
                                vertical = 10.dp
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Layers,
                                contentDescription = stringResource(id = R.string.player_sources_tab),
                                tint = if (isSourcesFocused) OnStreamBg else OnStreamAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            if (!layout.isCompactWidth) {
                                Text(
                                    text = stringResource(id = R.string.player_sources_tab),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSourcesFocused) OnStreamBg else OnStreamTextWhite
                                )
                            }
                            if (isLoadingStreams) {
                                CircularProgressIndicator(
                                    color = if (isSourcesFocused) OnStreamBg else OnStreamAccent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(14.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .background(
                                            color = if (isSourcesFocused) OnStreamBg else OnStreamAccent,
                                            shape = RoundedCornerShape(6.dp)
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "${streams.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSourcesFocused) OnStreamAccent else OnStreamBg,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Center playback controls (or error recovery card when playback fails)
                if (errorText != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = OnStreamSurface.copy(alpha = 0.95f),
                        border = BorderStroke(1.dp, OnStreamStroke),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .widthIn(max = 460.dp)
                            .padding(horizontal = 20.dp)
                            .testTag("player_error_card")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = OnStreamAccent,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = errorText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnStreamTextWhite,
                                textAlign = TextAlign.Center
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                var openSourcesFocused by remember { mutableStateOf(false) }
                                Button(
                                    onClick = { openDrawer(PlayerDrawerTab.SOURCES) },
                                    shape = RoundedCornerShape(10.dp),
                                    border = if (openSourcesFocused) BorderStroke(2.dp, Color.White) else null,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = OnStreamAccent,
                                        contentColor = OnStreamBg
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .focusRequester(errorOpenSourcesFocusRequester)
                                        .focusProperties {
                                            up = backButtonFocusRequester
                                            left = FocusRequester.Cancel
                                            right = errorSettingsFocusRequester
                                            down = FocusRequester.Cancel
                                        }
                                        .onFocusChanged {
                                            openSourcesFocused = it.isFocused
                                            if (it.isFocused) interactionNonce += 1
                                        }
                                        .testTag("player_error_open_sources")
                                ) {
                                    Text(
                                        text = "Open Sources",
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                var manageAddonsErrorFocused by remember { mutableStateOf(false) }
                                OutlinedButton(
                                    onClick = onOpenSettings,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        width = if (manageAddonsErrorFocused) 2.dp else 1.dp,
                                        color = if (manageAddonsErrorFocused) OnStreamAccent else OnStreamStroke
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = OnStreamSecondary,
                                        contentColor = if (manageAddonsErrorFocused) OnStreamAccent else OnStreamTextWhite
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .focusRequester(errorSettingsFocusRequester)
                                        .focusProperties {
                                            up = qualityButtonFocusRequester
                                            left = errorOpenSourcesFocusRequester
                                            right = errorRetryFocusRequester
                                            down = FocusRequester.Cancel
                                        }
                                        .onFocusChanged {
                                            manageAddonsErrorFocused = it.isFocused
                                            if (it.isFocused) interactionNonce += 1
                                        }
                                        .testTag("player_error_open_settings")
                                ) {
                                    Text(
                                        text = "Settings",
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                var retryFocused by remember { mutableStateOf(false) }
                                TextButton(
                                    onClick = {
                                        playbackErrorMessage = null
                                        streamIdentityKey(
                                            selectedStreamAddonName ?: matchedStream?.providerName,
                                            activeStreamUrl
                                        )?.let { failedStreams.remove(it) }
                                        reloadNonce += 1
                                    },
                                    border = if (retryFocused) BorderStroke(1.5.dp, OnStreamAccent) else null,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .focusRequester(errorRetryFocusRequester)
                                        .focusProperties {
                                            up = sourcesButtonFocusRequester
                                            left = errorSettingsFocusRequester
                                            right = FocusRequester.Cancel
                                            down = FocusRequester.Cancel
                                        }
                                        .onFocusChanged {
                                            retryFocused = it.isFocused
                                            if (it.isFocused) interactionNonce += 1
                                        }
                                        .testTag("player_error_retry")
                                ) {
                                    Text(
                                        text = "Retry",
                                        color = OnStreamAccent,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                } else if (activeStreamUrl.isNullOrBlank()) {
                    if (isLoadingStreams) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .testTag("player_resolving_streams")
                        ) {
                            CircularProgressIndicator(
                                color = OnStreamAccent,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "Resolving VixSrc stream…",
                                style = MaterialTheme.typography.titleMedium,
                                color = OnStreamTextWhite,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = OnStreamSurface.copy(alpha = 0.95f),
                            border = BorderStroke(1.dp, OnStreamStroke),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .widthIn(max = 480.dp)
                                .padding(horizontal = 20.dp)
                                .testTag("player_no_streams_card")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(20.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Layers,
                                    contentDescription = null,
                                    tint = OnStreamAccent,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = stringResource(id = R.string.player_sources_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = OnStreamTextWhite,
                                    textAlign = TextAlign.Center
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    var refreshFocused by remember { mutableStateOf(false) }
                                    Button(
                                        onClick = onRefreshStreams,
                                        shape = RoundedCornerShape(10.dp),
                                        border = if (refreshFocused) BorderStroke(2.dp, Color.White) else null,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = OnStreamAccent,
                                            contentColor = OnStreamBg
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .focusRequester(noStreamsRefreshFocusRequester)
                                            .focusProperties {
                                                up = backButtonFocusRequester
                                                left = FocusRequester.Cancel
                                                right = noStreamsSourcesFocusRequester
                                                down = FocusRequester.Cancel
                                            }
                                            .onFocusChanged {
                                                refreshFocused = it.isFocused
                                                if (it.isFocused) interactionNonce += 1
                                            }
                                            .testTag("player_no_streams_refresh")
                                    ) {
                                        Text(
                                            text = "Refresh",
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    var sourcesFocused by remember { mutableStateOf(false) }
                                    OutlinedButton(
                                        onClick = { openDrawer(PlayerDrawerTab.SOURCES) },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            width = if (sourcesFocused) 2.dp else 1.dp,
                                            color = if (sourcesFocused) OnStreamAccent else OnStreamStroke
                                        ),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = OnStreamSecondary,
                                            contentColor = if (sourcesFocused) OnStreamAccent else OnStreamTextWhite
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .focusRequester(noStreamsSourcesFocusRequester)
                                            .focusProperties {
                                                up = qualityButtonFocusRequester
                                                left = noStreamsRefreshFocusRequester
                                                right = noStreamsSettingsFocusRequester
                                                down = FocusRequester.Cancel
                                            }
                                            .onFocusChanged {
                                                sourcesFocused = it.isFocused
                                                if (it.isFocused) interactionNonce += 1
                                            }
                                            .testTag("player_no_streams_sources")
                                    ) {
                                        Text(
                                            text = "Sources",
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    var settingsFocused by remember { mutableStateOf(false) }
                                    OutlinedButton(
                                        onClick = onOpenSettings,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            width = if (settingsFocused) 2.dp else 1.dp,
                                            color = if (settingsFocused) OnStreamAccent else OnStreamStroke
                                        ),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = OnStreamSecondary,
                                            contentColor = if (settingsFocused) OnStreamAccent else OnStreamTextWhite
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .focusRequester(noStreamsSettingsFocusRequester)
                                            .focusProperties {
                                                up = sourcesButtonFocusRequester
                                                left = noStreamsSourcesFocusRequester
                                                right = FocusRequester.Cancel
                                                down = FocusRequester.Cancel
                                            }
                                            .onFocusChanged {
                                                settingsFocused = it.isFocused
                                                if (it.isFocused) interactionNonce += 1
                                            }
                                            .testTag("player_no_streams_settings")
                                    ) {
                                        Text(
                                            text = "Settings",
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        var rewindFocused by remember { mutableStateOf(false) }
                        val rewindScale by animateFloatAsState(
                            targetValue = if (rewindFocused) 1.12f else 1f,
                            animationSpec = spring(),
                            label = "rewind_scale"
                        )
                        Surface(
                            onClick = { seekBy(-10_000L, true) },
                            shape = CircleShape,
                            color = if (rewindFocused) OnStreamAccent.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.45f),
                            border = BorderStroke(
                                width = if (rewindFocused) 2.dp else 1.dp,
                                color = if (rewindFocused) OnStreamAccent else OnStreamStroke.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .size(54.dp)
                                .graphicsLayer {
                                    scaleX = rewindScale
                                    scaleY = rewindScale
                                }
                                .focusRequester(rewindFocusRequester)
                                .focusProperties {
                                    up = backButtonFocusRequester
                                    left = FocusRequester.Cancel
                                    right = playPauseFocusRequester
                                    down = seekBackFocusRequester
                                }
                                .onFocusChanged {
                                    rewindFocused = it.isFocused
                                    if (it.isFocused) interactionNonce += 1
                                }
                                .testTag("player_rewind_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Replay10,
                                    contentDescription = "Rewind 10 seconds",
                                    tint = if (rewindFocused) OnStreamAccent else OnStreamTextWhite,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }

                        var playPauseFocused by remember { mutableStateOf(false) }
                        val playPauseScale by animateFloatAsState(
                            targetValue = if (playPauseFocused) 1.12f else 1f,
                            animationSpec = spring(),
                            label = "play_pause_scale"
                        )
                        Surface(
                            onClick = {
                                interactionNonce += 1
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            },
                            shape = CircleShape,
                            color = OnStreamAccent,
                            border = BorderStroke(
                                width = if (playPauseFocused) 3.dp else 0.dp,
                                color = if (playPauseFocused) Color.White else Color.Transparent
                            ),
                            modifier = Modifier
                                .size(72.dp)
                                .graphicsLayer {
                                    scaleX = playPauseScale
                                    scaleY = playPauseScale
                                }
                                .focusRequester(playPauseFocusRequester)
                                .focusProperties {
                                    up = qualityButtonFocusRequester
                                    left = rewindFocusRequester
                                    right = forwardFocusRequester
                                    down = seekSliderFocusRequester
                                }
                                .onFocusChanged {
                                    playPauseFocused = it.isFocused
                                    if (it.isFocused) interactionNonce += 1
                                }
                                .testTag("player_play_pause_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Image(
                                    painter = painterResource(
                                        id = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                                    ),
                                    contentDescription = stringResource(
                                        id = if (isPlaying) R.string.btn_pause else R.string.btn_play
                                    ),
                                    colorFilter = ColorFilter.tint(OnStreamBg),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        var forwardFocused by remember { mutableStateOf(false) }
                        val forwardScale by animateFloatAsState(
                            targetValue = if (forwardFocused) 1.12f else 1f,
                            animationSpec = spring(),
                            label = "forward_scale"
                        )
                        Surface(
                            onClick = { seekBy(10_000L, true) },
                            shape = CircleShape,
                            color = if (forwardFocused) OnStreamAccent.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.45f),
                            border = BorderStroke(
                                width = if (forwardFocused) 2.dp else 1.dp,
                                color = if (forwardFocused) OnStreamAccent else OnStreamStroke.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .size(54.dp)
                                .graphicsLayer {
                                    scaleX = forwardScale
                                    scaleY = forwardScale
                                }
                                .focusRequester(forwardFocusRequester)
                                .focusProperties {
                                    up = sourcesButtonFocusRequester
                                    left = playPauseFocusRequester
                                    right = FocusRequester.Cancel
                                    down = seekForwardFocusRequester
                                }
                                .onFocusChanged {
                                    forwardFocused = it.isFocused
                                    if (it.isFocused) interactionNonce += 1
                                }
                                .testTag("player_forward_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Forward10,
                                    contentDescription = "Forward 10 seconds",
                                    tint = if (forwardFocused) OnStreamAccent else OnStreamTextWhite,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }
                }

                // Bottom scrub bar
                if (errorText == null && !activeStreamUrl.isNullOrBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                    ) {
                        val safeDuration = duration.coerceAtLeast(1L)
                        val displayPositionMs = if (isUserDraggingSlider) {
                            (dragPreviewFraction * safeDuration).toLong().coerceIn(0L, safeDuration)
                        } else {
                            currentPosition.coerceIn(0L, safeDuration)
                        }
                        val activeFraction = if (isUserDraggingSlider) {
                            dragPreviewFraction.coerceIn(0f, 1f)
                        } else {
                            (displayPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                        }
                        val bufferedFraction = (bufferedPosition.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                        var isSliderFocused by remember { mutableStateOf(false) }

                        // Live seek preview pill while scrubbing or holding FF/RW
                        val activePreviewText = when {
                            isUserDraggingSlider -> formatDuration(displayPositionMs) +
                                if (duration > 0L) " / ${formatDuration(duration)}" else ""
                            !seekPreviewLabel.isNullOrBlank() -> seekPreviewLabel
                            else -> null
                        }
                        if (!activePreviewText.isNullOrBlank()) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = OnStreamBg.copy(alpha = 0.90f),
                                    border = BorderStroke(1.dp, OnStreamAccent.copy(alpha = 0.75f))
                                ) {
                                    Text(
                                        text = activePreviewText,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = OnStreamAccent,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            var seekBackFocused by remember { mutableStateOf(false) }
                            Surface(
                                onClick = { seekBy(-30_000L, true) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (seekBackFocused) OnStreamAccent else OnStreamSurface.copy(alpha = 0.85f),
                                border = BorderStroke(
                                    width = if (seekBackFocused) 2.dp else 1.dp,
                                    color = if (seekBackFocused) Color.White else OnStreamStroke
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .focusRequester(seekBackFocusRequester)
                                    .focusProperties {
                                        up = rewindFocusRequester
                                        left = FocusRequester.Cancel
                                        right = seekSliderFocusRequester
                                        down = FocusRequester.Cancel
                                    }
                                    .onFocusChanged {
                                        seekBackFocused = it.isFocused
                                        if (it.isFocused) interactionNonce += 1
                                    }
                                    .testTag("player_seekbar_rewind_30")
                            ) {
                                Text(
                                    text = "-30s",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (seekBackFocused) OnStreamBg else OnStreamTextWhite,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .border(
                                        width = if (isSliderFocused) 2.dp else 0.dp,
                                        color = if (isSliderFocused) OnStreamAccent else Color.Transparent,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .padding(horizontal = 8.dp)
                                    .focusRequester(seekSliderFocusRequester)
                                    .focusProperties {
                                        up = playPauseFocusRequester
                                        left = seekBackFocusRequester
                                        right = seekForwardFocusRequester
                                        down = FocusRequester.Cancel
                                    }
                                    .onFocusChanged {
                                        isSliderFocused = it.hasFocus
                                        if (it.hasFocus) interactionNonce += 1
                                    }
                                    .onPreviewKeyEvent { keyEvent ->
                                        val keyCode = keyEvent.nativeKeyEvent.keyCode
                                        if (keyEvent.type == KeyEventType.KeyUp && isSliderFocused) {
                                            if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT ||
                                                keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ||
                                                keyCode == KeyEvent.KEYCODE_MEDIA_REWIND ||
                                                keyCode == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
                                            ) {
                                                commitPendingSeek()
                                            }
                                            return@onPreviewKeyEvent false
                                        }
                                        if (keyEvent.type != KeyEventType.KeyDown || !isSliderFocused) {
                                            return@onPreviewKeyEvent false
                                        }
                                        val repeatCount = keyEvent.nativeKeyEvent.repeatCount
                                        when (keyCode) {
                                            KeyEvent.KEYCODE_DPAD_LEFT,
                                            KeyEvent.KEYCODE_MEDIA_REWIND -> {
                                                val step = acceleratedSeekStepMs(repeatCount)
                                                seekByWithOptions(-step, true, repeatCount > 0)
                                                true
                                            }
                                            KeyEvent.KEYCODE_DPAD_RIGHT,
                                            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                                                val step = acceleratedSeekStepMs(repeatCount)
                                                seekByWithOptions(step, true, repeatCount > 0)
                                                true
                                            }
                                            KeyEvent.KEYCODE_DPAD_UP -> {
                                                commitPendingSeek()
                                                runCatching { playPauseFocusRequester.requestFocus() }
                                                true
                                            }
                                            KeyEvent.KEYCODE_DPAD_CENTER,
                                            KeyEvent.KEYCODE_ENTER,
                                            KeyEvent.KEYCODE_SPACE -> {
                                                commitPendingSeek()
                                                interactionNonce += 1
                                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                                true
                                            }
                                            else -> false
                                        }
                                    }
                            ) {
                                // Subtle buffered track backdrop aligned behind the slider track
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp)
                                        .height(6.dp)
                                        .background(OnStreamStroke.copy(alpha = 0.5f), RoundedCornerShape(99.dp))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(bufferedFraction)
                                            .height(6.dp)
                                            .background(Color.White.copy(alpha = 0.25f), RoundedCornerShape(99.dp))
                                    )
                                }
                                Slider(
                                    value = activeFraction,
                                    onValueChange = { fraction ->
                                        isUserDraggingSlider = true
                                        dragPreviewFraction = fraction.coerceIn(0f, 1f)
                                        lastManualSeekAtMs = System.currentTimeMillis()
                                        interactionNonce += 1
                                        val previewTarget = (dragPreviewFraction * safeDuration).toLong()
                                        currentPosition = previewTarget
                                        subtitlePositionMs = previewTarget
                                        activeSubtitleCueText = SubtitleCueParser.findActiveCueText(externalSubtitleCues, previewTarget)
                                    },
                                    onValueChangeFinished = {
                                        val target = (dragPreviewFraction * safeDuration).toLong().coerceIn(0L, safeDuration)
                                        isUserDraggingSlider = false
                                        lastManualSeekAtMs = System.currentTimeMillis()
                                        pendingSeekTargetMs = null
                                        exoPlayer.seekTo(target)
                                        currentPosition = target
                                        subtitlePositionMs = target
                                        activeSubtitleCueText = SubtitleCueParser.findActiveCueText(externalSubtitleCues, target)
                                        interactionNonce += 1
                                    },
                                    colors = SliderDefaults.colors(
                                        thumbColor = if (isSliderFocused || isUserDraggingSlider) Color.White else OnStreamAccent,
                                        activeTrackColor = OnStreamAccent,
                                        inactiveTrackColor = Color.Transparent
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("player_seek_slider")
                                )
                            }

                            var seekForwardFocused by remember { mutableStateOf(false) }
                            Surface(
                                onClick = { seekBy(30_000L, true) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (seekForwardFocused) OnStreamAccent else OnStreamSurface.copy(alpha = 0.85f),
                                border = BorderStroke(
                                    width = if (seekForwardFocused) 2.dp else 1.dp,
                                    color = if (seekForwardFocused) Color.White else OnStreamStroke
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .focusRequester(seekForwardFocusRequester)
                                    .focusProperties {
                                        up = forwardFocusRequester
                                        left = seekSliderFocusRequester
                                        right = FocusRequester.Cancel
                                        down = FocusRequester.Cancel
                                    }
                                    .onFocusChanged {
                                        seekForwardFocused = it.isFocused
                                        if (it.isFocused) interactionNonce += 1
                                    }
                                    .testTag("player_seekbar_forward_30")
                            ) {
                                Text(
                                    text = "+30s",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (seekForwardFocused) OnStreamBg else OnStreamAccent,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = formatDuration(displayPositionMs),
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnStreamTextWhite
                            )
                            if (isSliderFocused) {
                                Text(
                                    text = "◀ Hold to rewind   •   OK Play/Pause   •   Hold to forward ▶",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnStreamAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = formatDuration(duration),
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnStreamTextGray
                            )
                        }
                    }
                }
            }
        }

        // Slide-out Quality & Sources Drawer inside the Media Player
        AnimatedVisibility(
            visible = showSourcesTab,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            PlayerSourcesDrawer(
                media = media,
                episodeTitle = episodeTitle,
                selectedTab = drawerTab,
                onSelectTab = { tab ->
                    drawerTab = tab
                    lastOpenedDrawerTab = tab
                    if (tab == PlayerDrawerTab.SUBTITLES &&
                        subtitleState.results.isEmpty() &&
                        !subtitleState.isSearching &&
                        subtitleState.isConfigured
                    ) {
                        onSearchSubtitles(subtitleState.selectedLanguageFilter, false)
                    }
                },
                qualityOptions = qualityOptions,
                selectedQualityId = selectedQualityId,
                activeVideoResolutionLabel = activeVideoResolutionLabel,
                subtitleState = subtitleState,
                onSelectLanguageFilter = { lang -> onSearchSubtitles(lang, false) },
                onSelectSubtitle = { item ->
                    statusNotice = "Loading subtitle…"
                    onSelectSubtitle(item) { title ->
                        statusNotice = "Subtitles: $title"
                        shouldRestoreDrawerTriggerFocus = true
                        showSourcesTab = false
                        showControls = true
                    }
                },
                onDisableSubtitles = {
                    onDisableSubtitles()
                    statusNotice = "Subtitles off"
                    shouldRestoreDrawerTriggerFocus = true
                    showSourcesTab = false
                    showControls = true
                },
                onRefreshSubtitles = {
                    onSearchSubtitles(subtitleState.selectedLanguageFilter, true)
                },
                onSelectQuality = { option ->
                    applyQualitySelection(option)
                    shouldRestoreDrawerTriggerFocus = true
                    showSourcesTab = false
                    showControls = true
                },
                streams = streams,
                activeStreamUrl = activeStreamUrl,
                baseMasterStreamUrl = baseMasterStreamUrl,
                activeAddonName = selectedStreamAddonName ?: matchedStream?.providerName,
                failedStreams = failedStreams,
                isLoadingStreams = isLoadingStreams,
                lowSpecMode = lowSpecMode,
                onSelectStream = { url, label, providerName, mimeType, headers, availableQualities ->
                    playbackErrorMessage = null
                    autoRetryCount = 0
                    streamIdentityKey(providerName, url)?.let { failedStreams.remove(it) }
                    baseMasterStreamUrl = url
                    baseMasterQualities = availableQualities
                    selectedQualityId = "auto"
                    selectedStreamUrl = url
                    selectedStreamLabel = label
                    selectedStreamAddonName = providerName
                    selectedStreamMimeType = mimeType
                    selectedRequestHeaders = headers
                    reloadNonce += 1
                    shouldRestoreDrawerTriggerFocus = true
                    showSourcesTab = false
                    showControls = true
                },
                onRefreshStreams = onRefreshStreams,
                onOpenSettings = {
                    showSourcesTab = false
                    onOpenSettings()
                },
                onClose = {
                    shouldRestoreDrawerTriggerFocus = true
                    showSourcesTab = false
                    showControls = true
                    interactionNonce += 1
                }
            )
        }
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerSourcesDrawer(
    media: MediaItem,
    episodeTitle: String?,
    selectedTab: PlayerDrawerTab,
    onSelectTab: (PlayerDrawerTab) -> Unit,
    qualityOptions: List<PlayerQualityOption>,
    selectedQualityId: String,
    activeVideoResolutionLabel: String?,
    subtitleState: SubtitleUiState,
    onSelectLanguageFilter: (String) -> Unit,
    onSelectSubtitle: (OpenSubtitleItem) -> Unit,
    onDisableSubtitles: () -> Unit,
    onRefreshSubtitles: () -> Unit,
    onSelectQuality: (PlayerQualityOption) -> Unit,
    streams: List<ResolvedStream>,
    activeStreamUrl: String?,
    baseMasterStreamUrl: String?,
    activeAddonName: String?,
    failedStreams: Map<String, String>,
    isLoadingStreams: Boolean,
    lowSpecMode: Boolean,
    onSelectStream: (
        url: String?,
        label: String,
        providerName: String?,
        mimeType: String?,
        headers: Map<String, String>,
        availableQualities: List<VideoQualityOption>
    ) -> Unit,
    onRefreshStreams: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit
) {
    var selectedFilterTab by remember { mutableIntStateOf(0) } // 0 = All, 1 = Direct Play
    val orderedStreams = remember(streams, lowSpecMode) {
        if (lowSpecMode) {
            streams.sortedBy { if (is4kStream(it)) 1 else 0 }
        } else {
            streams
        }
    }
    val playableStreams = remember(orderedStreams) {
        orderedStreams.filter { it.isDirectPlayable && !it.url.isNullOrBlank() }
    }
    val displayedStreams = when (selectedFilterTab) {
        1 -> playableStreams
        else -> orderedStreams
    }

    val closeFocusRequester = remember { FocusRequester() }
    val firstPlayableFocusRequester = remember { FocusRequester() }
    val activeQualityFocusRequester = remember { FocusRequester() }
    val subtitlesFirstFocusRequester = remember { FocusRequester() }
    val firstPlayableIndex = remember(displayedStreams) {
        displayedStreams.indexOfFirst { it.isDirectPlayable && !it.url.isNullOrBlank() }
    }
    val activeQualityIndex = remember(qualityOptions, selectedQualityId) {
        qualityOptions.indexOfFirst { it.id == selectedQualityId }.coerceAtLeast(0)
    }

    LaunchedEffect(selectedTab) {
        delay(80L)
        runCatching {
            when {
                selectedTab == PlayerDrawerTab.QUALITY && qualityOptions.isNotEmpty() -> {
                    activeQualityFocusRequester.requestFocus()
                }
                selectedTab == PlayerDrawerTab.SUBTITLES -> {
                    subtitlesFirstFocusRequester.requestFocus()
                }
                selectedTab == PlayerDrawerTab.SOURCES && firstPlayableIndex >= 0 -> {
                    firstPlayableFocusRequester.requestFocus()
                }
                else -> {
                    closeFocusRequester.requestFocus()
                }
            }
        }
    }

    val drawerLayout = LocalAdaptiveLayout.current
    Surface(
        color = OnStreamSurface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, OnStreamStroke),
        modifier = Modifier
            .fillMaxHeight()
            .then(
                if (drawerLayout.isCompactWidth) {
                    Modifier.fillMaxWidth(0.92f).widthIn(min = 260.dp, max = 420.dp)
                } else {
                    Modifier.widthIn(min = 320.dp, max = 440.dp).fillMaxWidth(0.46f)
                }
            )
            .focusGroup()
            .pointerInput(Unit) {
                detectTapGestures { /* consume touch so backdrop doesn't close drawer */ }
            }
            .statusBarsPadding()
            .displayCutoutPadding()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .testTag("player_sources_drawer")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Drawer Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (selectedTab) {
                            PlayerDrawerTab.QUALITY -> stringResource(id = R.string.player_quality_tab)
                            PlayerDrawerTab.SUBTITLES -> stringResource(id = R.string.player_subtitles_title)
                            PlayerDrawerTab.SOURCES -> stringResource(id = R.string.player_sources_title)
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = OnStreamTextWhite
                    )
                    Text(
                        text = episodeTitle?.takeIf { it.isNotBlank() } ?: media.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnStreamAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val isTabRefreshing = if (selectedTab == PlayerDrawerTab.SUBTITLES) {
                        subtitleState.isSearching
                    } else {
                        isLoadingStreams
                    }
                    var refreshFocused by remember { mutableStateOf(false) }
                    Surface(
                        onClick = {
                            if (selectedTab == PlayerDrawerTab.SUBTITLES) {
                                onRefreshSubtitles()
                            } else {
                                onRefreshStreams()
                            }
                        },
                        enabled = !isTabRefreshing,
                        shape = CircleShape,
                        color = if (refreshFocused) OnStreamAccent else OnStreamSurfaceVariant,
                        border = BorderStroke(
                            width = if (refreshFocused) 2.dp else 1.dp,
                            color = if (refreshFocused) Color.White else OnStreamStroke
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .onFocusChanged { refreshFocused = it.isFocused }
                            .testTag("player_sources_refresh")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isTabRefreshing) {
                                CircularProgressIndicator(
                                    color = if (refreshFocused) OnStreamBg else OnStreamAccent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = if (selectedTab == PlayerDrawerTab.SUBTITLES) "Refresh subtitles" else "Refresh sources",
                                    tint = if (refreshFocused) OnStreamBg else OnStreamAccent
                                )
                            }
                        }
                    }

                    var closeFocused by remember { mutableStateOf(false) }
                    Surface(
                        onClick = onClose,
                        shape = CircleShape,
                        color = if (closeFocused) OnStreamAccent else OnStreamSurfaceVariant,
                        border = BorderStroke(
                            width = if (closeFocused) 2.dp else 1.dp,
                            color = if (closeFocused) Color.White else OnStreamStroke
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .focusRequester(closeFocusRequester)
                            .onFocusChanged { closeFocused = it.isFocused }
                            .testTag("player_sources_close")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close drawer",
                                tint = if (closeFocused) OnStreamBg else OnStreamTextWhite
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Primary Drawer Tabs: Quality vs Subtitles vs Sources
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val realResCount = (qualityOptions.size - 1).coerceAtLeast(0)
                SourceFilterChip(
                    label = if (realResCount > 0) "Quality ($realResCount)" else "Quality",
                    selected = selectedTab == PlayerDrawerTab.QUALITY,
                    onClick = { onSelectTab(PlayerDrawerTab.QUALITY) },
                    modifier = Modifier.testTag("drawer_tab_quality")
                )
                SourceFilterChip(
                    label = if (subtitleState.activeSubtitle != null) "CC (${subtitleState.activeSubtitle.item.languageBadge})" else "Subtitles",
                    selected = selectedTab == PlayerDrawerTab.SUBTITLES,
                    onClick = { onSelectTab(PlayerDrawerTab.SUBTITLES) },
                    modifier = Modifier.testTag("drawer_tab_subtitles")
                )
                SourceFilterChip(
                    label = "Sources (${streams.size})",
                    selected = selectedTab == PlayerDrawerTab.SOURCES,
                    onClick = { onSelectTab(PlayerDrawerTab.SOURCES) },
                    modifier = Modifier.testTag("drawer_tab_sources")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (selectedTab == PlayerDrawerTab.SUBTITLES) {
                PlayerSubtitlesPanel(
                    subtitleState = subtitleState,
                    initialFocusRequester = subtitlesFirstFocusRequester,
                    onSelectLanguageFilter = onSelectLanguageFilter,
                    onSelectSubtitle = onSelectSubtitle,
                    onDisableSubtitles = onDisableSubtitles,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            } else if (selectedTab == PlayerDrawerTab.QUALITY) {
                if (lowSpecMode) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = OnStreamCardBg,
                        border = BorderStroke(1.dp, OnStreamStroke),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        Text(
                            text = "Low-spec mode caps Auto at 1080p for smoother playback.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnStreamTextGray,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(
                        qualityOptions,
                        key = { idx, opt -> "${opt.id}_$idx" }
                    ) { index, option ->
                        val isActive = option.id == selectedQualityId
                        val subtitle = when {
                            option.id == "auto" && !activeVideoResolutionLabel.isNullOrBlank() ->
                                "Adjusts automatically • Now playing $activeVideoResolutionLabel"
                            option.id == "auto" ->
                                stringResource(id = R.string.player_quality_auto_desc)
                            else -> buildList {
                                if (option.width > 0 && option.height > 0) {
                                    add("${option.width}×${option.height}")
                                }
                                if (option.bitrate > 0) {
                                    val mbps = option.bitrate / 1_000_000.0
                                    add(String.format(java.util.Locale.US, "%.1f Mbps", mbps))
                                }
                            }.joinToString(" • ")
                        }
                        val displayTitle = if (option.id == "auto") {
                            stringResource(id = R.string.player_quality_auto_title)
                        } else {
                            qualityDisplayName(option.height, option.label)
                        }
                        QualityOptionCard(
                            title = displayTitle,
                            subtitle = subtitle,
                            badge = if (option.id == "auto") "AUTO" else option.label.uppercase(),
                            isActive = isActive,
                            onClick = { onSelectQuality(option) },
                            modifier = Modifier
                                .let { base ->
                                    if (index == activeQualityIndex) {
                                        base.focusRequester(activeQualityFocusRequester)
                                    } else {
                                        base
                                    }
                                }
                                .testTag("player_quality_item_${option.id}")
                        )
                    }

                    if (qualityOptions.size <= 1) {
                        item(key = "quality_single_note") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = OnStreamCardBg,
                                border = BorderStroke(1.dp, OnStreamStroke),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(id = R.string.player_quality_empty),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OnStreamTextGray,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                // Filter tabs inside Sources drawer
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SourceFilterChip(
                        label = "All (${streams.size})",
                        selected = selectedFilterTab == 0,
                        onClick = { selectedFilterTab = 0 },
                        modifier = Modifier.testTag("sources_filter_all")
                    )
                    SourceFilterChip(
                        label = "Direct Play (${playableStreams.size})",
                        selected = selectedFilterTab == 1,
                        onClick = { selectedFilterTab = 1 },
                        modifier = Modifier.testTag("sources_filter_direct")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (isLoadingStreams && streams.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = OnStreamAccent)
                            Text(
                                text = stringResource(id = R.string.player_sources_loading),
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnStreamTextGray
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (displayedStreams.isEmpty()) {
                            item(key = "no_addon_streams") {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = OnStreamCardBg,
                                    border = BorderStroke(1.dp, OnStreamStroke),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = stringResource(id = R.string.player_sources_empty),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = OnStreamTextGray,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(
                                displayedStreams,
                                key = { idx, s -> "${s.providerName}_${s.url ?: idx}_$idx" }
                            ) { index, stream ->
                                val isActive = !stream.url.isNullOrBlank() &&
                                    (stream.url == activeStreamUrl || stream.url == baseMasterStreamUrl) &&
                                    (activeAddonName == null || stream.providerName.equals(activeAddonName, ignoreCase = true))
                                val failureReason = streamIdentityKey(stream.providerName, stream.url)?.let { failedStreams[it] }
                                SourceStreamCard(
                                    addonName = stream.providerName,
                                    title = stream.title,
                                    subtitle = stream.subtitle,
                                    isActive = isActive,
                                    isPlayable = stream.isDirectPlayable && !stream.url.isNullOrBlank(),
                                    failureBadge = failureReason,
                                    onClick = {
                                        if (stream.isDirectPlayable && !stream.url.isNullOrBlank()) {
                                            onSelectStream(
                                                stream.url,
                                                "${stream.providerName} • ${stream.title}",
                                                stream.providerName,
                                                stream.mimeType,
                                                stream.requestHeaders,
                                                stream.availableQualities
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .let { base ->
                                            if (index == firstPlayableIndex) {
                                                base.focusRequester(firstPlayableFocusRequester)
                                            } else {
                                                base
                                            }
                                        }
                                        .testTag("player_source_item_$index")
                                )
                            }
                        }
                    }
                }
            }

            var manageSettingsFocused by remember { mutableStateOf(false) }
            OutlinedButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    width = if (manageSettingsFocused) 2.dp else 1.dp,
                    color = if (manageSettingsFocused) OnStreamAccent else OnStreamStroke
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (manageSettingsFocused) OnStreamAccent.copy(alpha = 0.16f) else OnStreamSecondary,
                    contentColor = if (manageSettingsFocused) OnStreamAccent else OnStreamTextWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .onFocusChanged { manageSettingsFocused = it.isFocused }
                    .testTag("player_manage_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = null,
                    tint = OnStreamAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(id = R.string.player_sources_manage_settings),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun QualityOptionCard(
    title: String,
    subtitle: String,
    badge: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.02f else 1f,
        animationSpec = spring(),
        label = "quality_card_scale"
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = when {
            isFocused -> OnStreamAccent.copy(alpha = 0.22f)
            isActive -> OnStreamAccent.copy(alpha = 0.14f)
            else -> OnStreamCardBg
        },
        border = BorderStroke(
            width = when {
                isFocused -> 2.dp
                isActive -> 1.5.dp
                else -> 1.dp
            },
            color = when {
                isFocused -> OnStreamAccent
                isActive -> OnStreamAccent.copy(alpha = 0.8f)
                else -> OnStreamStroke
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .background(
                        color = if (isActive || isFocused) OnStreamAccent else OnStreamSurfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isActive || isFocused) OnStreamBg else OnStreamAccent,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = OnStreamTextWhite,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = OnStreamTextGray,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isActive) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .background(OnStreamAccent, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected quality",
                        tint = OnStreamBg,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) OnStreamAccent else OnStreamSurfaceVariant,
        border = BorderStroke(
            width = if (isFocused) 2.dp else 1.dp,
            color = when {
                isFocused -> Color.White
                selected -> OnStreamAccent
                else -> OnStreamStroke
            }
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) OnStreamBg else OnStreamTextWhite,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun SourceStreamCard(
    addonName: String,
    title: String,
    subtitle: String,
    isActive: Boolean,
    isPlayable: Boolean,
    failureBadge: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.02f else 1f,
        animationSpec = spring(),
        label = "source_card_scale"
    )
    Surface(
        onClick = onClick,
        enabled = isPlayable,
        shape = RoundedCornerShape(12.dp),
        color = when {
            isFocused -> OnStreamAccent.copy(alpha = 0.22f)
            isActive -> OnStreamAccent.copy(alpha = 0.14f)
            else -> OnStreamCardBg
        },
        border = BorderStroke(
            width = when {
                isFocused -> 2.dp
                isActive -> 1.5.dp
                else -> 1.dp
            },
            color = when {
                isFocused -> OnStreamAccent
                isActive -> OnStreamAccent.copy(alpha = 0.8f)
                else -> OnStreamStroke
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(OnStreamSurfaceVariant, RoundedCornerShape(6.dp))
                            .border(1.dp, OnStreamStroke, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = addonName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = OnStreamAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (isActive) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .background(OnStreamAccent, RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = OnStreamBg,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = stringResource(id = R.string.player_sources_active),
                                style = MaterialTheme.typography.labelSmall,
                                color = OnStreamBg,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else if (!failureBadge.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .background(Color(0xFFEF4444).copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = failureBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFCA5A5),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = OnStreamTextWhite,
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnStreamTextGray,
                        fontSize = 12.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .background(
                        color = if (isActive || isFocused) OnStreamAccent else OnStreamSurfaceVariant,
                        shape = CircleShape
                    )
            ) {
                Icon(
                    imageVector = if (isActive) Icons.Filled.Check else Icons.Filled.PlayArrow,
                    contentDescription = if (isActive) "Active source" else "Play source",
                    tint = if (isActive || isFocused) OnStreamBg else if (isPlayable) OnStreamAccent else OnStreamTextGray,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun streamIdentityKey(addonName: String?, url: String?): String? {
    val cleanUrl = url?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val bucket = addonName?.trim()?.lowercase()?.ifBlank { "unknown" } ?: "unknown"
    return "$bucket|$cleanUrl"
}

private fun pickNextStreamCandidate(
    streams: List<ResolvedStream>,
    currentKey: String?,
    failedKeys: Map<String, String>,
    lowSpecMode: Boolean
): ResolvedStream? {
    val candidates = streams.filter { candidate ->
        val key = streamIdentityKey(candidate.providerName, candidate.url) ?: return@filter false
        candidate.isDirectPlayable &&
            key != currentKey &&
            !failedKeys.containsKey(key)
    }
    return if (lowSpecMode) {
        candidates.sortedBy { if (is4kStream(it)) 1 else 0 }.firstOrNull()
    } else {
        candidates.firstOrNull()
    }
}

private fun is4kStream(stream: ResolvedStream): Boolean {
    val text = "${stream.title} ${stream.subtitle}".lowercase()
    return "2160p" in text || "4k" in text || "uhd" in text
}

private fun resolutionLabel(height: Int): String = when {
    height >= 2000 -> "2160p"
    height >= 1400 -> "1440p"
    height >= 1000 -> "1080p"
    height >= 700 -> "720p"
    height >= 500 -> "540p"
    height >= 450 -> "480p"
    height >= 340 -> "360p"
    height >= 220 -> "240p"
    else -> "${height}p"
}

private fun qualityDisplayName(height: Int, fallbackLabel: String): String = when {
    height >= 2000 -> "4K Ultra HD (2160p)"
    height >= 1400 -> "Quad HD (1440p)"
    height >= 1000 -> "Full HD (1080p)"
    height >= 700 -> "HD (720p)"
    height >= 500 -> "SD+ (540p)"
    height >= 450 -> "SD (480p)"
    height >= 340 -> "Low (360p)"
    height >= 220 -> "Data Saver (240p)"
    else -> fallbackLabel
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
    }
}

private fun acceleratedSeekStepMs(repeatCount: Int): Long = when {
    repeatCount <= 0 -> 10_000L
    repeatCount <= 3 -> 20_000L
    repeatCount <= 8 -> 30_000L
    repeatCount <= 15 -> 60_000L
    else -> 120_000L
}

private fun formatSeekDelta(deltaMs: Long): String {
    val sign = if (deltaMs >= 0L) "+" else "-"
    val totalSeconds = kotlin.math.abs(deltaMs) / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return when {
        minutes > 0L && seconds > 0L -> "$sign${minutes}m ${seconds}s"
        minutes > 0L -> "$sign${minutes}m"
        else -> "$sign${seconds}s"
    }
}

