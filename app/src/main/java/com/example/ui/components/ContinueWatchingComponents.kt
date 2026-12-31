package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.data.model.ContinueWatchingItem
import com.example.data.model.MediaItem
import com.example.ui.theme.LocalAdaptiveLayout
import com.example.ui.theme.OnStreamAccent
import com.example.ui.theme.OnStreamBg
import com.example.ui.theme.OnStreamCardBg
import com.example.ui.theme.OnStreamSecondary
import com.example.ui.theme.OnStreamStroke
import com.example.ui.theme.OnStreamSurfaceVariant
import com.example.ui.theme.OnStreamTextGray
import com.example.ui.theme.OnStreamTextWhite

private val ContinueWatchingScrim = Brush.verticalGradient(
    0.0f to OnStreamBg.copy(alpha = 0.40f),
    0.45f to Color.Transparent,
    1.0f to OnStreamBg.copy(alpha = 0.88f)
)
private val ContinueCardPlaceholderBrush = Brush.linearGradient(
    listOf(OnStreamSurfaceVariant, OnStreamCardBg)
)
private val ContinueFocusSpring = spring<Float>(
    dampingRatio = 0.74f,
    stiffness = Spring.StiffnessMedium
)

@Composable
fun ContinueWatchingRailRow(
    items: List<ContinueWatchingItem>,
    isCompact: Boolean,
    onResume: (ContinueWatchingItem) -> Unit,
    onRemove: (String) -> Unit,
    onClearAll: () -> Unit,
    onCardFocused: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val layout = LocalAdaptiveLayout.current
    val startPad = layout.contentStartPadding
    val endPad = layout.contentEndPadding
    val cardWidth = layout.continueCardWidth

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("continue_watching_rail")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = startPad, end = endPad)
        ) {
            Text(
                text = stringResource(id = R.string.rail_continue_watching),
                style = MaterialTheme.typography.titleLarge,
                color = OnStreamTextWhite
            )

            if (items.size >= 2) {
                var clearFocused by remember { mutableStateOf(false) }
                Surface(
                    onClick = onClearAll,
                    shape = RoundedCornerShape(18.dp),
                    color = if (clearFocused) Color.White.copy(alpha = 0.18f) else OnStreamSecondary.copy(alpha = 0.75f),
                    border = BorderStroke(
                        width = if (clearFocused) 2.dp else 1.dp,
                        color = if (clearFocused) Color.White else OnStreamStroke
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .onFocusChanged { clearFocused = it.isFocused }
                        .testTag("continue_watching_clear_all")
                ) {
                    Text(
                        text = stringResource(id = R.string.continue_watching_clear_all),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (clearFocused) Color.White else OnStreamTextGray,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        ProvideTvPivotScrolling(enabled = !isCompact, parentFraction = 0.08f) {
            LazyRow(
                contentPadding = PaddingValues(start = startPad, end = endPad, top = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(layout.gridSpacing)
            ) {
                items(
                    items = items,
                    key = { "cw_${it.mediaId}" },
                    contentType = { "continue_watching_card" }
                ) { item ->
                    ContinueWatchingCard(
                        item = item,
                        cardWidth = cardWidth,
                        isTvMode = !isCompact,
                        onResume = { onResume(item) },
                        onRemove = { onRemove(item.mediaId) },
                        onFocused = { onCardFocused(item.media) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: ContinueWatchingItem,
    cardWidth: Dp,
    isTvMode: Boolean = false,
    onResume: () -> Unit,
    onRemove: () -> Unit,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isCardFocused by remember { mutableStateOf(false) }
    var isRemoveFocused by remember { mutableStateOf(false) }
    val anyFocused = isCardFocused || isRemoveFocused

    // Transform-only GPU focus animation (no per-frame shadowElevation mesh rebuilds on TV).
    val scale by animateFloatAsState(
        targetValue = if (anyFocused) 1.06f else 1f,
        animationSpec = ContinueFocusSpring,
        label = "cw_card_scale"
    )
    val borderColor = if (isCardFocused) Color.White else OnStreamStroke.copy(alpha = 0.55f)
    val titleColor = if (anyFocused) Color.White else OnStreamTextWhite.copy(alpha = 0.90f)
    val imageUrl = item.media.backdropUrl.ifBlank { item.media.posterUrl }
    val subtitleText = remember(item.episodeTitle, item.remainingLabel, item.media.year) {
        buildList {
            if (!item.episodeTitle.isNullOrBlank()) add(item.episodeTitle)
            if (item.remainingLabel.isNotBlank()) add(item.remainingLabel)
            if (isEmpty() && item.media.year.isNotBlank()) add(item.media.year)
        }.joinToString(" • ")
    }

    Column(
        modifier = modifier
            .width(cardWidth)
            .zIndex(if (anyFocused) 10f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(ContinueCardPlaceholderBrush)
                .border(
                    width = if (isCardFocused) 2.5.dp else 1.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(14.dp)
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onFocusChanged { focusState ->
                        isCardFocused = focusState.isFocused
                        if (focusState.isFocused) onFocused()
                    }
                    .clickable(onClick = onResume)
                    .testTag("continue_watching_card_${item.mediaId}")
            ) {
                if (imageUrl.isNotBlank()) {
                    val context = LocalContext.current
                    val thumbRequest = remember(context, imageUrl) {
                        ImageRequest.Builder(context)
                            .data(imageUrl)
                            .size(560, 315)
                            .precision(Precision.INEXACT)
                            .build()
                    }
                    AsyncImage(
                        model = thumbRequest,
                        contentDescription = item.media.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ContinueWatchingScrim)
                )

                // Center play indicator
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (isCardFocused) Color.White else OnStreamBg.copy(alpha = 0.68f)
                        )
                        .border(
                            width = 1.5.dp,
                            color = if (isCardFocused) Color.White else Color.White.copy(alpha = 0.72f),
                            shape = CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = stringResource(id = R.string.btn_resume),
                        tint = if (isCardFocused) OnStreamBg else Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Bottom playback progress bar
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(Color.White.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(item.progressFraction.coerceAtLeast(0.03f))
                            .height(4.dp)
                            .background(OnStreamAccent)
                    )
                }
            }

            // Top-right Remove button (48.dp touch target)
            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .onFocusChanged { focusState ->
                        isRemoveFocused = focusState.isFocused
                        if (focusState.isFocused) onFocused()
                    }
                    .testTag("continue_watching_remove_${item.mediaId}")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(
                            if (isRemoveFocused) Color.White else OnStreamBg.copy(alpha = 0.76f)
                        )
                        .border(
                            width = if (isRemoveFocused) 2.dp else 1.dp,
                            color = if (isRemoveFocused) Color.White else Color.White.copy(alpha = 0.45f),
                            shape = CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(id = R.string.continue_watching_remove),
                        tint = if (isRemoveFocused) OnStreamBg else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = item.media.title,
            style = MaterialTheme.typography.titleMedium,
            fontSize = if (isTvMode) 15.sp else 14.sp,
            fontWeight = if (anyFocused) FontWeight.Bold else FontWeight.Medium,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (subtitleText.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodyMedium,
                fontSize = if (isTvMode) 13.sp else 12.sp,
                color = OnStreamTextGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
