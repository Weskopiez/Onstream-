package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MediaItem
import com.example.ui.components.GenreFilterRow
import com.example.ui.components.MovieCard
import com.example.ui.theme.LocalAdaptiveLayout
import com.example.ui.theme.OnStreamAccent
import com.example.ui.theme.OnStreamBg
import com.example.ui.theme.OnStreamStroke
import com.example.ui.theme.OnStreamSurfaceVariant
import com.example.ui.theme.OnStreamTextGray
import com.example.ui.theme.OnStreamTextWhite

@Composable
fun SearchScreen(
    query: String,
    selectedGenre: String?,
    genres: List<String>,
    results: List<MediaItem>,
    isCompact: Boolean,
    onQueryChange: (String) -> Unit,
    onSelectGenre: (String?) -> Unit,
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
            .padding(top = if (layout.isShortHeight) 10.dp else 18.dp)
    ) {
        Text(
            text = stringResource(id = R.string.tab_search),
            style = MaterialTheme.typography.headlineLarge,
            color = OnStreamTextWhite,
            modifier = Modifier.padding(start = startPad, end = endPad)
        )

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            placeholder = {
                Text(
                    text = stringResource(id = R.string.search_placeholder),
                    style = MaterialTheme.typography.bodyLarge,
                    color = OnStreamTextGray
                )
            },
            leadingIcon = {
                Image(
                    painter = painterResource(id = R.drawable.ic_search),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(OnStreamAccent),
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.testTag("search_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear search",
                            tint = OnStreamTextGray
                        )
                    }
                }
            },
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = OnStreamSurfaceVariant,
                unfocusedContainerColor = OnStreamSurfaceVariant,
                focusedBorderColor = OnStreamAccent,
                unfocusedBorderColor = OnStreamStroke,
                focusedTextColor = OnStreamTextWhite,
                unfocusedTextColor = OnStreamTextWhite,
                cursorColor = OnStreamAccent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .padding(start = startPad, end = endPad)
                .testTag("search_input")
        )

        Spacer(modifier = Modifier.height(14.dp))

        GenreFilterRow(
            genres = genres,
            selectedGenre = selectedGenre,
            onSelectGenre = onSelectGenre,
            horizontalPadding = startPad,
            endPadding = endPad
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (results.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_search),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(OnStreamTextGray.copy(alpha = 0.5f)),
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(id = R.string.search_empty),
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
                    top = 10.dp,
                    bottom = 28.dp + navBottomInset
                ),
                horizontalArrangement = Arrangement.spacedBy(layout.gridSpacing),
                verticalArrangement = Arrangement.spacedBy(if (layout.isCompactWidth) 14.dp else 18.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(results, key = { it.id }, contentType = { "movie_card" }) { item ->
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
