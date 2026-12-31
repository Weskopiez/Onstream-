package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MediaItem
import com.example.ui.components.MovieCard
import com.example.ui.theme.LocalAdaptiveLayout
import com.example.ui.theme.OnStreamAccent
import com.example.ui.theme.OnStreamBg
import com.example.ui.theme.OnStreamTextGray
import com.example.ui.theme.OnStreamTextWhite

@Composable
fun MyListScreen(
    items: List<MediaItem>,
    isCompact: Boolean,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onOpenDetails: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val layout = LocalAdaptiveLayout.current
    val startPad = layout.contentStartPadding
    val endPad = layout.contentEndPadding
    val navBottomInset = if (isCompact) 0.dp else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OnStreamBg)
            .statusBarsPadding()
            .displayCutoutPadding()
            .padding(top = layout.overscanVerticalPadding)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = startPad, end = endPad)
        ) {
            if (showBackButton) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("my_list_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = OnStreamTextWhite
                    )
                }
            }
            Text(
                text = stringResource(id = R.string.tab_my_list),
                style = MaterialTheme.typography.headlineLarge,
                color = OnStreamTextWhite
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "${items.size} saved",
                style = MaterialTheme.typography.bodyMedium,
                color = OnStreamAccent
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (items.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.BookmarkBorder,
                        contentDescription = null,
                        tint = OnStreamTextGray.copy(alpha = 0.5f),
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(id = R.string.my_list_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = OnStreamTextGray,
                        textAlign = TextAlign.Center
                    )
                }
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
                items(items, key = { it.id }, contentType = { "movie_card" }) { item ->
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
