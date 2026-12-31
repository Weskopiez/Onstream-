package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.MediaItem
import com.example.ui.components.GenreFilterRow
import com.example.ui.components.HeroBanner
import com.example.ui.components.MovieCard
import com.example.ui.components.ProvideTvPivotScrolling
import com.example.ui.theme.LocalAdaptiveLayout
import com.example.ui.theme.OnStreamAccent
import com.example.ui.theme.OnStreamBg
import com.example.ui.theme.OnStreamTextGray
import com.example.ui.theme.OnStreamTextWhite

@Composable
fun CatalogScreen(
    title: String,
    items: List<MediaItem>,
    genres: List<String>,
    selectedGenre: String?,
    myListIds: Set<String>,
    isCompact: Boolean,
    onSelectGenre: (String?) -> Unit,
    onWatchNow: (MediaItem) -> Unit,
    onToggleMyList: (MediaItem) -> Unit,
    onOpenDetails: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val layout = LocalAdaptiveLayout.current
    val spotlight = items.firstOrNull()
    val startPad = layout.contentStartPadding
    val endPad = layout.contentEndPadding
    val navBottomInset = if (isCompact) 0.dp else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(OnStreamBg)
    ) {
        val gridSpacing = layout.gridSpacing
        val minCardWidth = layout.gridMinCardWidth
        val usableWidth = (maxWidth - startPad - endPad).coerceAtLeast(minCardWidth)
        val columnCount = ((usableWidth + gridSpacing) / (minCardWidth + gridSpacing))
            .toInt()
            .coerceAtLeast(2)
        val cardWidth = (usableWidth - gridSpacing * (columnCount - 1)) / columnCount
        val heroHeight = layout.catalogHeroHeight
        val rows = remember(items, columnCount) { items.chunked(columnCount) }

        ProvideTvPivotScrolling(enabled = !isCompact, parentFraction = 0.22f) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = layout.overscanVerticalPadding + navBottomInset),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (spotlight != null) {
                item(key = "catalog_spotlight", contentType = "hero") {
                    HeroBanner(
                        media = spotlight,
                        isInMyList = myListIds.contains(spotlight.id),
                        isCompact = isCompact,
                        bannerHeight = heroHeight,
                        onWatchNow = { onWatchNow(spotlight) },
                        onToggleMyList = { onToggleMyList(spotlight) },
                        onOpenDetails = { onOpenDetails(spotlight) }
                    )
                }
            } else {
                item(key = "catalog_header_spacer", contentType = "spacer") {
                    Spacer(modifier = Modifier.statusBarsPadding().height(8.dp))
                }
            }

            item(key = "catalog_header", contentType = "header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = startPad, end = endPad)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineLarge,
                            color = OnStreamTextWhite
                        )
                        Text(
                            text = "${items.size} titles",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OnStreamAccent
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    GenreFilterRow(
                        genres = genres,
                        selectedGenre = selectedGenre,
                        onSelectGenre = onSelectGenre,
                        horizontalPadding = startPad,
                        endPadding = endPad
                    )
                }
            }

            if (items.isEmpty()) {
                item(key = "catalog_empty", contentType = "empty") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = startPad, end = endPad, top = 48.dp, bottom = 48.dp)
                    ) {
                        Text(
                            text = "No titles match this genre filter.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = OnStreamTextGray
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = rows,
                    key = { index, rowItems -> "row_${index}_${rowItems.firstOrNull()?.id.orEmpty()}" },
                    contentType = { _, _ -> "movie_grid_row" }
                ) { _, rowItems ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(gridSpacing),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = startPad, end = endPad, top = 4.dp, bottom = 4.dp)
                    ) {
                        rowItems.forEach { item ->
                            MovieCard(
                                item = item,
                                cardWidth = cardWidth,
                                onClick = { onOpenDetails(item) }
                            )
                        }
                        repeat(columnCount - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        }
    }
}
