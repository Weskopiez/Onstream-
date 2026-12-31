package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.data.model.ContinueWatchingItem
import com.example.data.model.Episode
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.ResolvedStream
import com.example.ui.theme.OnStreamAccent
import com.example.ui.theme.OnStreamBg
import com.example.ui.theme.OnStreamCardBg
import com.example.ui.theme.OnStreamRatingGold
import com.example.ui.theme.OnStreamSecondary
import com.example.ui.theme.OnStreamStroke
import com.example.ui.theme.OnStreamSurface
import com.example.ui.theme.LocalAdaptiveLayout
import com.example.ui.theme.OnStreamSurfaceVariant
import com.example.ui.theme.OnStreamTextGray
import com.example.ui.theme.OnStreamTextWhite

private val DetailHeroScrim = Brush.verticalGradient(
    0.0f to OnStreamBg.copy(alpha = 0.5f),
    0.5f to OnStreamBg.copy(alpha = 0.25f),
    1.0f to OnStreamBg
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    media: MediaItem,
    isInMyList: Boolean,
    isCompact: Boolean,
    isLoadingMeta: Boolean = false,
    isLoadingStreams: Boolean = false,
    lowSpecMode: Boolean = false,
    streams: List<ResolvedStream> = emptyList(),
    selectedEpisodeId: String? = null,
    selectedEpisodeLabel: String? = null,
    continueWatchingItem: ContinueWatchingItem? = null,
    onBack: () -> Unit,
    onPlay: (episodeId: String?, episodeTitle: String?, streamUrl: String?, streamLabel: String?) -> Unit,
    onSelectSeason: (seasonNumber: Int) -> Unit = {},
    onSelectEpisode: (episodeId: String, episodeLabel: String) -> Unit = { _, _ -> },
    onToggleMyList: () -> Unit,
    onRemoveContinueWatching: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val layout = LocalAdaptiveLayout.current
    val horizontalPad = layout.detailHorizontalPadding
    var selectedSeasonIndex by remember(media.id) { mutableIntStateOf(0) }
    val selectedSeason = media.seasons.getOrNull(selectedSeasonIndex)
    val playableStreams = remember(streams, lowSpecMode) {
        val playable = streams.filter { it.isDirectPlayable && !it.url.isNullOrBlank() }
        if (lowSpecMode) {
            playable.sortedBy { stream ->
                val text = "${stream.title} ${stream.subtitle}".lowercase()
                when {
                    "2160p" in text || "4k" in text || "uhd" in text -> 2
                    "1080p" in text -> 0
                    "720p" in text -> 0
                    else -> 1
                }
            }
        } else {
            playable
        }
    }
    val bestDirectStream = playableStreams.firstOrNull()

    LazyColumn(
        contentPadding = PaddingValues(bottom = 36.dp),
        modifier = modifier
            .fillMaxSize()
            .background(OnStreamBg)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        item(key = "detail_hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(layout.detailHeroHeight)
            ) {
                val context = LocalContext.current
                val heroRequest = remember(context, media.backdropUrl) {
                    ImageRequest.Builder(context)
                        .data(media.backdropUrl)
                        .size(1280, 720)
                        .precision(Precision.INEXACT)
                        .build()
                }
                AsyncImage(
                    model = heroRequest,
                    contentDescription = media.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(DetailHeroScrim)
                )

                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = OnStreamSurface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, OnStreamStroke),
                    modifier = Modifier
                        .statusBarsPadding()
                        .displayCutoutPadding()
                        .padding(horizontal = horizontalPad, vertical = 14.dp)
                        .size(48.dp)
                        .align(Alignment.TopStart)
                        .testTag("detail_back_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = OnStreamTextWhite
                        )
                    }
                }
            }
        }

        item(key = "detail_header", contentType = "header") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .displayCutoutPadding()
                    .padding(start = horizontalPad, end = horizontalPad, top = 8.dp)
            ) {
                if (!layout.isCompactWidth) {
                    val context = LocalContext.current
                    val posterRequest = remember(context, media.posterUrl) {
                        ImageRequest.Builder(context)
                            .data(media.posterUrl)
                            .size(360, 540)
                            .precision(Precision.INEXACT)
                            .build()
                    }
                    AsyncImage(
                        model = posterRequest,
                        contentDescription = media.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(if (layout.isShortHeight) 110.dp else 136.dp)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, OnStreamStroke, RoundedCornerShape(14.dp))
                    )
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = media.title,
                        style = when {
                            layout.isVeryNarrow -> MaterialTheme.typography.headlineLarge
                            layout.isCompactWidth || layout.isShortHeight -> MaterialTheme.typography.displayMedium
                            else -> MaterialTheme.typography.displayLarge
                        },
                        color = OnStreamTextWhite
                    )

                    FlowRow(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (media.rating.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = null,
                                    tint = OnStreamRatingGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = media.rating,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = OnStreamRatingGold
                                )
                            }
                        }

                        if (media.year.isNotBlank()) {
                            Text(
                                text = media.year,
                                style = MaterialTheme.typography.labelLarge,
                                color = OnStreamTextWhite
                            )
                        }

                        if (media.durationOrSeasons.isNotBlank()) {
                            Text(
                                text = media.durationOrSeasons,
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnStreamTextGray
                            )
                        }

                        if (media.quality.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .background(OnStreamAccent.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                                    .border(1.dp, OnStreamAccent.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = media.quality,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnStreamAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        media.genres.forEach { genre ->
                            Box(
                                modifier = Modifier
                                    .background(OnStreamSurfaceVariant, RoundedCornerShape(8.dp))
                                    .border(1.dp, OnStreamStroke.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = genre,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnStreamTextWhite
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "detail_actions", contentType = "actions") {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .displayCutoutPadding()
                    .padding(horizontal = horizontalPad, vertical = 20.dp)
                    .widthIn(max = 820.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            onPlay(
                                selectedEpisodeId,
                                selectedEpisodeLabel,
                                bestDirectStream?.url,
                                bestDirectStream?.providerName
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OnStreamAccent,
                            contentColor = OnStreamBg
                        ),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_watch_now_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (continueWatchingItem != null) {
                                if (continueWatchingItem.remainingLabel.isNotBlank()) {
                                    "${stringResource(id = R.string.btn_resume)} (${continueWatchingItem.remainingLabel})"
                                } else {
                                    stringResource(id = R.string.btn_resume)
                                }
                            } else {
                                stringResource(id = R.string.btn_watch_now)
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = onToggleMyList,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (isInMyList) OnStreamAccent else OnStreamStroke),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = OnStreamSecondary,
                            contentColor = if (isInMyList) OnStreamAccent else OnStreamTextWhite
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_my_list_button")
                    ) {
                        Icon(
                            imageVector = if (isInMyList) Icons.Filled.Check else Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(id = if (isInMyList) R.string.btn_in_list else R.string.btn_add_list),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    if (continueWatchingItem != null) {
                        OutlinedButton(
                            onClick = onRemoveContinueWatching,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, OnStreamStroke),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = OnStreamSurfaceVariant,
                                contentColor = OnStreamTextWhite
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("detail_remove_continue_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(id = R.string.continue_watching_remove),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(id = R.string.continue_watching_remove_short),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                if (isLoadingStreams && bestDirectStream == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = OnStreamAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Resolving VixSrc stream…",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnStreamAccent
                        )
                    }
                } else if (bestDirectStream != null) {
                    Text(
                        text = "Ready: ${bestDirectStream.providerName} (${bestDirectStream.language.uppercase()})",
                        style = MaterialTheme.typography.bodySmall,
                        color = OnStreamAccent
                    )
                }

                if (media.overview.isNotBlank()) {
                    Text(
                        text = media.overview,
                        style = MaterialTheme.typography.bodyLarge,
                        color = OnStreamTextWhite.copy(alpha = 0.88f),
                        lineHeight = 22.sp
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (media.director.isNotBlank() && !media.director.equals("Unknown", ignoreCase = true)) {
                        Text(
                            text = if (media.type == MediaType.TV_SERIES) "Creator: ${media.director}" else "Director: ${media.director}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OnStreamTextGray
                        )
                    }
                    if (media.cast.isNotEmpty()) {
                        Text(
                            text = "Cast: ${media.cast.joinToString(", ")}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OnStreamTextGray
                        )
                    }
                    if (isLoadingMeta) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            CircularProgressIndicator(
                                color = OnStreamAccent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Fetching Cinemeta details…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnStreamAccent
                            )
                        }
                    }
                }
            }
        }

        if (media.type == MediaType.TV_SERIES && media.seasons.isNotEmpty()) {
            item(key = "episodes_header", contentType = "episodes_header") {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Episodes",
                        style = MaterialTheme.typography.titleLarge,
                        color = OnStreamTextWhite,
                        modifier = Modifier.padding(horizontal = horizontalPad)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = horizontalPad),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(
                            items = media.seasons,
                            key = { _, season -> "season_${season.seasonNumber}" },
                            contentType = { _, _ -> "season_chip" }
                        ) { index, season ->
                            val isSelected = index == selectedSeasonIndex
                            Surface(
                                onClick = {
                                    selectedSeasonIndex = index
                                    onSelectSeason(season.seasonNumber)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) OnStreamAccent else OnStreamSurfaceVariant,
                                border = BorderStroke(1.dp, if (isSelected) OnStreamAccent else OnStreamStroke),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = "Season ${season.seasonNumber}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) OnStreamBg else OnStreamTextWhite,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            selectedSeason?.let { season ->
                items(
                    items = season.episodes,
                    key = { "ep_${season.seasonNumber}_${it.episodeNumber}" },
                    contentType = { "episode_row" }
                ) { episode ->
                    val epLabel = "S${season.seasonNumber} E${episode.episodeNumber}: ${episode.title}"
                    val epId = episode.id.ifBlank { "${media.imdbId?.ifBlank { null } ?: media.tmdbId}:${season.seasonNumber}:${episode.episodeNumber}" }
                    EpisodeRow(
                        episode = episode,
                        onClick = {
                            onSelectEpisode(epId, epLabel)
                            val matchingStream = if (epId == selectedEpisodeId) bestDirectStream else null
                            onPlay(epId, epLabel, matchingStream?.url, matchingStream?.providerName)
                        },
                        modifier = Modifier.padding(horizontal = horizontalPad, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EpisodeRow(
    episode: Episode,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(OnStreamCardBg)
            .border(1.dp, OnStreamStroke.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
            .testTag("episode_row_${episode.episodeNumber}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(116.dp)
                .height(68.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(OnStreamSurfaceVariant)
        ) {
            val context = LocalContext.current
            val episodeThumbRequest = remember(context, episode.thumbnail) {
                ImageRequest.Builder(context)
                    .data(episode.thumbnail)
                    .size(320, 180)
                    .precision(Precision.INEXACT)
                    .build()
            }
            AsyncImage(
                model = episodeThumbRequest,
                contentDescription = episode.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .background(OnStreamAccent.copy(alpha = 0.9f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Play episode",
                    tint = OnStreamBg,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${episode.episodeNumber}. ${episode.title}",
                    style = MaterialTheme.typography.titleMedium,
                    color = OnStreamTextWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = episode.duration,
                    style = MaterialTheme.typography.labelSmall,
                    color = OnStreamAccent
                )
            }
            Text(
                text = episode.overview,
                style = MaterialTheme.typography.bodyMedium,
                color = OnStreamTextGray,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
