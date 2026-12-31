package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.ContinueWatchingItem
import com.example.data.model.MediaItem
import com.example.data.model.MediaRail
import com.example.ui.components.ContinueWatchingRailRow
import com.example.ui.components.HeroBanner
import com.example.ui.components.MovieRailRow
import com.example.ui.components.ProvideTvPivotScrolling
import com.example.ui.theme.LocalAdaptiveLayout
import com.example.ui.theme.OnStreamAccent
import com.example.ui.theme.OnStreamBg
import com.example.ui.theme.OnStreamSecondary
import com.example.ui.theme.OnStreamStroke
import com.example.ui.theme.OnStreamSurface
import com.example.ui.theme.OnStreamTextGray
import com.example.ui.theme.OnStreamTextWhite

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    featuredHero: MediaItem?,
    continueWatching: List<ContinueWatchingItem> = emptyList(),
    rails: List<MediaRail>,
    myListIds: Set<String>,
    isCompact: Boolean,
    isSyncingCatalogs: Boolean = false,
    syncStatusMessage: String? = null,
    onWatchNow: (MediaItem) -> Unit,
    onResumeContinueWatching: (ContinueWatchingItem) -> Unit = {},
    onRemoveContinueWatching: (String) -> Unit = {},
    onClearContinueWatching: () -> Unit = {},
    onToggleMyList: (MediaItem) -> Unit,
    onOpenDetails: (MediaItem) -> Unit,
    onCardFocused: (MediaItem) -> Unit,
    onOpenMyList: () -> Unit,
    onSyncCatalogs: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val layout = LocalAdaptiveLayout.current
    val navBottomInset = if (isCompact) 0.dp else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(OnStreamBg)
    ) {
        val adaptiveHeroHeight = layout.heroBannerHeight

        if (featuredHero == null && rails.isEmpty() && continueWatching.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(24.dp)
            ) {
                if (isSyncingCatalogs) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.testTag("home_loading_catalogs")
                    ) {
                        CircularProgressIndicator(
                            color = OnStreamAccent,
                            modifier = Modifier.size(42.dp)
                        )
                        Text(
                            text = "Loading Cinemeta posters & catalogs…",
                            style = MaterialTheme.typography.titleMedium,
                            color = OnStreamTextWhite,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OnStreamSurface,
                        border = BorderStroke(1.dp, OnStreamStroke),
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .testTag("home_empty_catalog")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = "Cinemeta Catalog Unavailable",
                                style = MaterialTheme.typography.titleLarge,
                                color = OnStreamTextWhite,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = syncStatusMessage?.takeIf { it.isNotBlank() }
                                    ?: "Unable to reach Cinemeta right now. Check your internet connection and tap Refresh.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnStreamTextGray,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onSyncCatalogs,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = OnStreamAccent,
                                        contentColor = OnStreamBg
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("home_sync_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Refresh Catalog", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onOpenSettings,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, OnStreamStroke),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = OnStreamSecondary,
                                        contentColor = OnStreamTextWhite
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("home_open_settings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Settings,
                                        contentDescription = null,
                                        tint = OnStreamAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Settings", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            ProvideTvPivotScrolling(enabled = !isCompact, parentFraction = 0.22f) {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = layout.overscanVerticalPadding + navBottomInset),
                    verticalArrangement = Arrangement.spacedBy(layout.railSpacing),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (featuredHero != null) {
                        item(key = "hero_banner", contentType = "hero") {
                            HeroBanner(
                                media = featuredHero,
                                isInMyList = myListIds.contains(featuredHero.id),
                                isCompact = isCompact,
                                bannerHeight = adaptiveHeroHeight,
                                onWatchNow = { onWatchNow(featuredHero) },
                                onToggleMyList = { onToggleMyList(featuredHero) },
                                onOpenDetails = { onOpenDetails(featuredHero) },
                                onOpenMyList = onOpenMyList
                            )
                        }
                    }

                    if (continueWatching.isNotEmpty()) {
                        item(key = "continue_watching_rail", contentType = "continue_watching") {
                            ContinueWatchingRailRow(
                                items = continueWatching,
                                isCompact = isCompact,
                                onResume = onResumeContinueWatching,
                                onRemove = onRemoveContinueWatching,
                                onClearAll = onClearContinueWatching,
                                onCardFocused = onCardFocused
                            )
                        }
                    }

                    items(
                        items = rails,
                        key = { it.id },
                        contentType = { "rail" }
                    ) { rail ->
                        MovieRailRow(
                            rail = rail,
                            isCompact = isCompact,
                            onCardClick = onOpenDetails,
                            onCardFocused = onCardFocused
                        )
                    }
                }
            }
        }
    }
}
