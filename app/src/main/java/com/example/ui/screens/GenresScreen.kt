package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.model.MediaItem
import com.example.ui.components.MovieCard
import com.example.ui.components.ProvideTvPivotScrolling
import com.example.ui.theme.LocalAdaptiveLayout
import com.example.ui.theme.OnStreamAccent
import com.example.ui.theme.OnStreamBg
import com.example.ui.theme.OnStreamCardBg
import com.example.ui.theme.OnStreamStroke
import com.example.ui.theme.OnStreamSurfaceVariant
import com.example.ui.theme.OnStreamTextGray
import com.example.ui.theme.OnStreamTextWhite

@Composable
fun GenresScreen(
    genres: List<String>,
    selectedGenre: String?,
    allMedia: List<MediaItem>,
    isCompact: Boolean,
    onSelectGenre: (String?) -> Unit,
    onOpenDetails: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val layout = LocalAdaptiveLayout.current
    val startPad = layout.contentStartPadding
    val endPad = layout.contentEndPadding
    val navBottomInset = if (isCompact) 0.dp else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val genreCounts = remember(allMedia) {
        val counts = HashMap<String, Int>()
        for (item in allMedia) {
            for (g in item.genres) {
                val key = g.lowercase()
                counts[key] = (counts[key] ?: 0) + 1
            }
        }
        counts
    }

    val filteredMedia = remember(allMedia, selectedGenre) {
        if (selectedGenre == null) {
            allMedia
        } else {
            allMedia.filter { item ->
                item.genres.any { it.equals(selectedGenre, ignoreCase = true) }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OnStreamBg)
            .statusBarsPadding()
            .displayCutoutPadding()
            .padding(top = layout.overscanVerticalPadding)
    ) {
        Text(
            text = stringResource(id = R.string.tab_genres),
            style = MaterialTheme.typography.headlineLarge,
            color = OnStreamTextWhite,
            modifier = Modifier.padding(start = startPad, end = endPad)
        )

        Spacer(modifier = Modifier.height(10.dp))

        ProvideTvPivotScrolling(enabled = !isCompact, parentFraction = 0.08f) {
            LazyRow(
                contentPadding = PaddingValues(start = startPad, end = endPad, top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(genres, key = { it }, contentType = { "genre_tile" }) { genre ->
                    val count = genreCounts[genre.lowercase()] ?: 0
                    val isSelected = selectedGenre.equals(genre, ignoreCase = true)
                    GenreTileCard(
                        genre = genre,
                        count = count,
                        selected = isSelected,
                        onClick = { onSelectGenre(genre) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(if (layout.isShortHeight) 10.dp else 22.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = startPad, end = endPad)
        ) {
            Text(
                text = selectedGenre ?: "All Categories",
                style = MaterialTheme.typography.titleLarge,
                color = OnStreamTextWhite
            )
            Text(
                text = "${filteredMedia.size} titles",
                style = MaterialTheme.typography.bodyMedium,
                color = OnStreamAccent
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (filteredMedia.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp)
            ) {
                Text(
                    text = "No titles available in this genre yet.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = OnStreamTextGray
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = layout.gridMinCardWidth),
                contentPadding = PaddingValues(
                    start = startPad,
                    end = endPad,
                    top = 12.dp,
                    bottom = layout.overscanVerticalPadding + navBottomInset
                ),
                horizontalArrangement = Arrangement.spacedBy(layout.gridSpacing),
                verticalArrangement = Arrangement.spacedBy(if (layout.isCompactWidth) 14.dp else 18.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredMedia, key = { it.id }, contentType = { "movie_card" }) { item ->
                    MovieCard(
                        item = item,
                        onClick = { onOpenDetails(item) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

private val SelectedGenreBrush = Brush.linearGradient(
    listOf(OnStreamAccent.copy(alpha = 0.28f), OnStreamSurfaceVariant)
)
private val DefaultGenreBrush = Brush.linearGradient(
    listOf(OnStreamSurfaceVariant, OnStreamCardBg)
)

@Composable
private fun GenreTileCard(
    genre: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.07f else 1f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMedium),
        label = "genre_tile_scale"
    )
    val borderColor = when {
        isFocused -> Color.White
        selected -> OnStreamAccent
        else -> OnStreamStroke
    }
    val brush = if (selected) SelectedGenreBrush else DefaultGenreBrush

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = BorderStroke(if (isFocused) 2.5.dp else if (selected) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .zIndex(if (isFocused) 6f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { isFocused = it.isFocused }
            .testTag("genre_tile_${genre.lowercase()}")
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .background(brush)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text(
                text = genre,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected || isFocused) OnStreamAccent else OnStreamTextWhite
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "$count titles",
                style = MaterialTheme.typography.bodyMedium,
                color = OnStreamTextGray
            )
        }
    }
}
