package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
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
import com.example.data.model.MediaItem
import com.example.data.model.MediaRail
import com.example.ui.navigation.NavTab
import com.example.ui.theme.LocalAdaptiveLayout
import com.example.ui.theme.OnStreamAccent
import com.example.ui.theme.OnStreamBg
import com.example.ui.theme.OnStreamCardBg
import com.example.ui.theme.OnStreamRatingGold
import com.example.ui.theme.OnStreamSecondary
import com.example.ui.theme.OnStreamStroke
import com.example.ui.theme.OnStreamSurface
import com.example.ui.theme.OnStreamSurfaceVariant
import com.example.ui.theme.OnStreamTextGray
import com.example.ui.theme.OnStreamTextWhite
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

private val HeroHorizontalScrim = Brush.horizontalGradient(
    0.0f to OnStreamBg.copy(alpha = 0.96f),
    0.16f to OnStreamBg.copy(alpha = 0.86f),
    0.48f to OnStreamBg.copy(alpha = 0.58f),
    1.0f to OnStreamBg.copy(alpha = 0.08f)
)
private val HeroVerticalScrim = Brush.verticalGradient(
    0.0f to OnStreamBg.copy(alpha = 0.35f),
    0.45f to Color.Transparent,
    0.85f to OnStreamBg.copy(alpha = 0.88f),
    1.0f to OnStreamBg
)
private val SidebarCollapsedBrush = Brush.horizontalGradient(
    0.0f to OnStreamBg.copy(alpha = 0.94f),
    0.72f to OnStreamBg.copy(alpha = 0.72f),
    1.0f to Color.Transparent
)
private val SidebarExpandedBrush = Brush.horizontalGradient(
    0.0f to OnStreamBg.copy(alpha = 0.98f),
    0.82f to OnStreamSurface.copy(alpha = 0.96f),
    1.0f to OnStreamSurface.copy(alpha = 0.84f)
)
private val MovieCardPlaceholderBrush = Brush.linearGradient(
    listOf(OnStreamSurfaceVariant, OnStreamCardBg)
)
private val NetflixFocusSpring = spring<Float>(
    dampingRatio = 0.74f,
    stiffness = Spring.StiffnessMedium
)
private val NetflixRailSpring = spring<Dp>(
    dampingRatio = 0.86f,
    stiffness = Spring.StiffnessMediumLow
)

@Composable
fun OnStreamSidebar(
    selectedTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
    onOpenFullMenu: () -> Unit = {},
    onExpandedChange: (Boolean) -> Unit = {},
    onFocusContent: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }
    var isMenuHeaderFocused by remember { mutableStateOf(false) }

    BackHandler(enabled = isExpanded) {
        onFocusContent()
    }

    LaunchedEffect(isExpanded) {
        onExpandedChange(isExpanded)
    }

    val sidebarWidth by animateDpAsState(
        targetValue = if (isExpanded) 232.dp else 64.dp,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "sidebar_width"
    )
    val expandProgress by animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "sidebar_expand_progress"
    )

    val compactHeight = LocalAdaptiveLayout.current.isShortHeight
    val logoSize = if (compactHeight) 28.dp else 32.dp
    val logoScale by animateFloatAsState(
        targetValue = if (isMenuHeaderFocused) 1.04f else 1f,
        animationSpec = NetflixFocusSpring,
        label = "sidebar_logo_scale"
    )

    Box(
        modifier = modifier
            .width(sidebarWidth)
            .fillMaxHeight()
            .background(if (isExpanded) SidebarExpandedBrush else SidebarCollapsedBrush)
            .clipToBounds()
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .onFocusChanged { focusState ->
                isExpanded = focusState.hasFocus
            }
            .onPreviewKeyEvent { keyEvent ->
                if (
                    keyEvent.type == KeyEventType.KeyDown &&
                    keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                ) {
                    onFocusContent()
                    return@onPreviewKeyEvent true
                }
                false
            }
            .focusGroup()
    ) {

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    vertical = if (compactHeight) 8.dp else 18.dp,
                    horizontal = 8.dp
                ),
            horizontalAlignment = Alignment.Start
        ) {
            // Top Logo / Full-Screen Navigation Menu trigger
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = logoScale
                        scaleY = logoScale
                    }
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isMenuHeaderFocused) Color.White.copy(alpha = 0.14f) else Color.Transparent
                    )
                    .border(
                        width = if (isMenuHeaderFocused) 1.5.dp else 0.dp,
                        color = if (isMenuHeaderFocused) Color.White else Color.Transparent,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .onFocusChanged { isMenuHeaderFocused = it.isFocused }
                    .clickable { onOpenFullMenu() }
                    .padding(
                        start = 8.dp,
                        end = 10.dp,
                        top = if (compactHeight) 6.dp else 8.dp,
                        bottom = if (compactHeight) 6.dp else 8.dp
                    )
                    .testTag("sidebar_logo_toggle")
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_logo),
                    contentDescription = stringResource(id = R.string.menu_navigation_title),
                    modifier = Modifier.size(logoSize),
                    contentScale = ContentScale.Fit
                )
                if (expandProgress > 0.05f) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "OnStream",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer { alpha = expandProgress }
                    )
                    Icon(
                        imageVector = Icons.Filled.GridView,
                        contentDescription = stringResource(id = R.string.menu_navigation_title),
                        tint = if (isMenuHeaderFocused) Color.White else OnStreamAccent,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { alpha = expandProgress }
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (compactHeight) 8.dp else 18.dp))

            Column(
                verticalArrangement = if (compactHeight) {
                    Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                } else {
                    Arrangement.spacedBy(6.dp)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                NavTab.entries.forEach { tab ->
                    SidebarNavItem(
                        tab = tab,
                        selected = selectedTab == tab,
                        expandProgress = expandProgress,
                        compactHeight = compactHeight,
                        onClick = {
                            onSelectTab(tab)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SidebarNavItem(
    tab: NavTab,
    selected: Boolean,
    expandProgress: Float,
    compactHeight: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val itemScale by animateFloatAsState(
        targetValue = if (isFocused) 1.03f else 1f,
        animationSpec = NetflixFocusSpring,
        label = "sidebar_item_scale"
    )
    val bgColor = when {
        isFocused -> Color.White.copy(alpha = 0.16f)
        selected && expandProgress > 0.25f -> Color.White.copy(alpha = 0.08f)
        else -> Color.Transparent
    }
    val indicatorHeight = when {
        isFocused -> 24.dp
        selected -> 18.dp
        else -> 0.dp
    }
    val indicatorColor = if (isFocused) Color.White else OnStreamAccent
    val contentTint = when {
        isFocused -> Color.White
        selected -> Color.White
        else -> OnStreamTextGray.copy(alpha = 0.85f)
    }
    val iconSize = if (compactHeight) 20.dp else 22.dp

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (compactHeight) 40.dp else 48.dp)
            .graphicsLayer {
                scaleX = itemScale
                scaleY = itemScale
            }
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(
                start = 2.dp,
                end = 10.dp,
                top = if (compactHeight) 6.dp else 10.dp,
                bottom = if (compactHeight) 6.dp else 10.dp
            )
            .testTag("sidebar_tab_${tab.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(indicatorHeight)
                .background(
                    color = indicatorColor,
                    shape = RoundedCornerShape(99.dp)
                )
        )
        Spacer(modifier = Modifier.width(8.dp))
        TabIcon(
            tab = tab,
            selected = selected || isFocused,
            tint = contentTint,
            iconSize = iconSize
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = tab.label,
            style = if (compactHeight) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
            color = contentTint,
            fontWeight = if (selected || isFocused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = Modifier.graphicsLayer { alpha = expandProgress }
        )
    }
}

@Composable
fun FullScreenNavigationOverlay(
    selectedTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val focusRequesters = remember {
        NavTab.entries.associateWith { FocusRequester() }
    }

    LaunchedEffect(Unit) {
        runCatching {
            focusRequesters[selectedTab]?.requestFocus()
        }
    }

    val layout = LocalAdaptiveLayout.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OnStreamBg.copy(alpha = 0.97f))
            .statusBarsPadding()
            .displayCutoutPadding()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(
                horizontal = if (layout.isCompactWidth) 18.dp else 32.dp,
                vertical = if (layout.isShortHeight) 12.dp else 22.dp
            )
            .testTag("fullscreen_navigation_overlay")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_logo),
                        contentDescription = stringResource(id = R.string.app_name),
                        modifier = Modifier.size(40.dp),
                        contentScale = ContentScale.Fit
                    )
                    Column {
                        Text(
                            text = stringResource(id = R.string.menu_navigation_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = OnStreamTextWhite
                        )
                        Text(
                            text = "Select a destination to jump directly",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OnStreamTextGray
                        )
                    }
                }

                var closeFocused by remember { mutableStateOf(false) }
                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = if (closeFocused) OnStreamAccent else OnStreamSurfaceVariant,
                    border = BorderStroke(1.5.dp, if (closeFocused) OnStreamAccent else OnStreamStroke),
                    modifier = Modifier
                        .size(48.dp)
                        .onFocusChanged { closeFocused = it.isFocused }
                        .testTag("fullscreen_nav_close")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(id = R.string.menu_close),
                            tint = if (closeFocused) OnStreamBg else OnStreamTextWhite
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val columns = when {
                    maxWidth >= 820.dp -> 4
                    maxWidth >= 560.dp -> 3
                    else -> 2
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(NavTab.entries, key = { it.name }) { tab ->
                        FullScreenNavCard(
                            tab = tab,
                            selected = tab == selectedTab,
                            onClick = { onSelectTab(tab) },
                            modifier = Modifier
                                .let { base ->
                                    val requester = focusRequesters[tab]
                                    if (requester != null) base.focusRequester(requester) else base
                                }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FullScreenNavCard(
    tab: NavTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.06f else 1f,
        animationSpec = NetflixFocusSpring,
        label = "fullscreen_nav_card_scale"
    )
    val subtitle = when (tab) {
        NavTab.HOME -> "Featured picks & rails"
        NavTab.SEARCH -> "Search Cinemeta titles"
        NavTab.MOVIES -> "Popular & top movies"
        NavTab.TV_SERIES -> "Shows & episodes"
        NavTab.GENRES -> "Browse by genre"
        NavTab.MY_LIST -> "Saved watchlist"
        NavTab.SETTINGS -> "Language & VixSrc"
    }

    val layout = LocalAdaptiveLayout.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = when {
            isFocused -> Color.White.copy(alpha = 0.14f)
            selected -> OnStreamAccent.copy(alpha = 0.12f)
            else -> OnStreamSurface
        },
        border = BorderStroke(
            width = if (isFocused) 2.5.dp else if (selected) 1.5.dp else 1.dp,
            color = when {
                isFocused -> Color.White
                selected -> OnStreamAccent.copy(alpha = 0.8f)
                else -> OnStreamStroke
            }
        ),
        shadowElevation = if (isFocused) 14.dp else 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (layout.isShortHeight) 86.dp else 104.dp)
            .zIndex(if (isFocused) 6f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { isFocused = it.isFocused }
            .testTag("fullscreen_nav_tab_${tab.name.lowercase()}")
    ) {
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .background(
                            color = if (selected || isFocused) OnStreamAccent else OnStreamSurfaceVariant,
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    TabIcon(
                        tab = tab,
                        selected = true,
                        tint = if (selected || isFocused) OnStreamBg else OnStreamAccent,
                        iconSize = 22.dp
                    )
                }
                if (selected) {
                    Box(
                        modifier = Modifier
                            .background(OnStreamAccent, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "ACTIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnStreamBg,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = tab.label,
                style = MaterialTheme.typography.titleLarge,
                color = if (selected || isFocused) OnStreamAccent else OnStreamTextWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = OnStreamTextGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun OnStreamBottomBar(
    selectedTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val compactTabs = listOf(
        NavTab.HOME,
        NavTab.SEARCH,
        NavTab.MOVIES,
        NavTab.TV_SERIES,
        NavTab.SETTINGS
    )

    val layout = LocalAdaptiveLayout.current
    NavigationBar(
        containerColor = OnStreamSurface.copy(alpha = 0.96f),
        contentColor = OnStreamTextWhite,
        tonalElevation = 0.dp,
        modifier = modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .displayCutoutPadding()
            .border(width = 0.5.dp, color = OnStreamStroke.copy(alpha = 0.5f))
    ) {
        compactTabs.forEach { tab ->
            val selected = selectedTab == tab
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    TabIcon(
                        tab = tab,
                        selected = selected,
                        tint = if (selected) OnStreamBg else OnStreamTextGray,
                        iconSize = if (layout.isVeryNarrow) 20.dp else 22.dp
                    )
                },
                label = {
                    Text(
                        text = if (tab == NavTab.TV_SERIES) "Series" else tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = if (layout.isVeryNarrow) 10.sp else 11.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = OnStreamBg,
                    selectedTextColor = OnStreamAccent,
                    indicatorColor = OnStreamAccent,
                    unselectedIconColor = OnStreamTextGray,
                    unselectedTextColor = OnStreamTextGray
                ),
                modifier = Modifier.testTag("bottom_tab_${tab.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun TabIcon(
    tab: NavTab,
    selected: Boolean,
    tint: Color,
    iconSize: Dp = 22.dp
) {
    when (tab) {
        NavTab.HOME -> Icon(
            imageVector = if (selected) Icons.Filled.Home else Icons.Outlined.Home,
            contentDescription = tab.label,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
        NavTab.SEARCH -> Image(
            painter = painterResource(id = R.drawable.ic_search),
            contentDescription = tab.label,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier.size(iconSize)
        )
        NavTab.MOVIES -> Image(
            painter = painterResource(id = R.drawable.ic_movies),
            contentDescription = tab.label,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier.size(iconSize)
        )
        NavTab.TV_SERIES -> Image(
            painter = painterResource(id = R.drawable.ic_tv_series),
            contentDescription = tab.label,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier.size(iconSize)
        )
        NavTab.GENRES -> Image(
            painter = painterResource(id = R.drawable.ic_genres),
            contentDescription = tab.label,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier.size(iconSize)
        )
        NavTab.MY_LIST -> Icon(
            imageVector = if (selected) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
            contentDescription = tab.label,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
        NavTab.SETTINGS -> Icon(
            imageVector = if (selected) Icons.Filled.Settings else Icons.Outlined.Settings,
            contentDescription = tab.label,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HeroBanner(
    media: MediaItem,
    isInMyList: Boolean,
    isCompact: Boolean,
    onWatchNow: () -> Unit,
    onToggleMyList: () -> Unit,
    onOpenDetails: () -> Unit,
    onOpenMyList: (() -> Unit)? = null,
    bannerHeight: Dp = if (isCompact) 320.dp else 360.dp,
    modifier: Modifier = Modifier
) {
    var logoFailed by remember(media.id, media.logoUrl) { mutableStateOf(false) }
    val context = LocalContext.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(bannerHeight)
            .background(OnStreamBg)
    ) {
        Crossfade(
            targetState = media.backdropUrl,
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            label = "hero_backdrop_crossfade",
            modifier = Modifier.fillMaxSize()
        ) { backdrop ->
            val backdropRequest = remember(context, backdrop) {
                ImageRequest.Builder(context)
                    .data(backdrop)
                    .size(1280, 720)
                    .precision(Precision.INEXACT)
                    .build()
            }
            AsyncImage(
                model = backdropRequest,
                contentDescription = media.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Left-to-right and bottom-to-top cinematic scrims
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(HeroHorizontalScrim)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(HeroVerticalScrim)
        )

        // Compact top bar with logo + My List shortcut
        if (isCompact) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_logo),
                        contentDescription = stringResource(id = R.string.app_name),
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "OnStream",
                        style = MaterialTheme.typography.titleLarge,
                        color = OnStreamTextWhite
                    )
                }

                if (onOpenMyList != null) {
                    Surface(
                        onClick = onOpenMyList,
                        shape = RoundedCornerShape(20.dp),
                        color = OnStreamSurface.copy(alpha = 0.82f),
                        border = BorderStroke(1.dp, OnStreamStroke),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("top_my_list_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bookmark,
                                contentDescription = stringResource(id = R.string.tab_my_list),
                                tint = OnStreamAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(id = R.string.tab_my_list),
                                style = MaterialTheme.typography.labelLarge,
                                color = OnStreamTextWhite,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        val layout = LocalAdaptiveLayout.current
        Column(
            verticalArrangement = Arrangement.spacedBy(if (layout.isShortHeight) 6.dp else 8.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .displayCutoutPadding()
                .padding(
                    start = layout.contentStartPadding,
                    end = layout.contentEndPadding,
                    top = if (layout.isShortHeight) 10.dp else 18.dp,
                    bottom = if (layout.isShortHeight) 12.dp else 18.dp
                )
                .widthIn(max = if (layout.isCompactWidth) 520.dp else 620.dp)
        ) {
            if (!media.logoUrl.isNullOrBlank() && !logoFailed) {
                val logoRequest = remember(context, media.logoUrl) {
                    ImageRequest.Builder(context)
                        .data(media.logoUrl)
                        .size(420, 160)
                        .precision(Precision.INEXACT)
                        .build()
                }
                AsyncImage(
                    model = logoRequest,
                    contentDescription = media.title,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    onError = { logoFailed = true },
                    modifier = Modifier
                        .widthIn(max = if (layout.isCompactWidth) 220.dp else 300.dp)
                        .heightIn(max = if (layout.isShortHeight) 56.dp else 78.dp)
                )
            } else {
                Text(
                    text = media.title,
                    style = when {
                        layout.isVeryNarrow -> MaterialTheme.typography.headlineLarge
                        layout.isCompactWidth || layout.isShortHeight -> MaterialTheme.typography.displayMedium
                        else -> MaterialTheme.typography.displayLarge
                    },
                    color = OnStreamTextWhite,
                    maxLines = if (layout.isShortHeight) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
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
                            .background(
                                color = OnStreamAccent.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = OnStreamAccent.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(6.dp)
                            )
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

                if (media.sourceLabel.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .background(
                                color = OnStreamSurfaceVariant.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = OnStreamStroke,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = media.sourceLabel.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = OnStreamTextWhite,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (media.overview.isNotBlank()) {
                Text(
                    text = media.overview,
                    style = MaterialTheme.typography.bodyLarge,
                    color = OnStreamTextGray,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                var watchFocused by remember { mutableStateOf(false) }
                var listFocused by remember { mutableStateOf(false) }
                var infoFocused by remember { mutableStateOf(false) }

                val watchScale by animateFloatAsState(
                    targetValue = if (watchFocused) 1.06f else 1f,
                    animationSpec = NetflixFocusSpring,
                    label = "hero_watch_scale"
                )
                val listScale by animateFloatAsState(
                    targetValue = if (listFocused) 1.06f else 1f,
                    animationSpec = NetflixFocusSpring,
                    label = "hero_list_scale"
                )
                val infoScale by animateFloatAsState(
                    targetValue = if (infoFocused) 1.08f else 1f,
                    animationSpec = NetflixFocusSpring,
                    label = "hero_info_scale"
                )

                Button(
                    onClick = onWatchNow,
                    shape = RoundedCornerShape(12.dp),
                    border = if (watchFocused) BorderStroke(2.5.dp, Color.White) else null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (watchFocused) Color.White else OnStreamAccent,
                        contentColor = OnStreamBg
                    ),
                    contentPadding = PaddingValues(horizontal = if (isCompact) 16.dp else 22.dp, vertical = 12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .zIndex(if (watchFocused) 5f else 0f)
                        .graphicsLayer {
                            scaleX = watchScale
                            scaleY = watchScale
                        }
                        .onFocusChanged { watchFocused = it.isFocused }
                        .testTag("hero_watch_now_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(id = R.string.btn_watch_now),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                OutlinedButton(
                    onClick = onToggleMyList,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        width = if (listFocused) 2.5.dp else 1.dp,
                        color = when {
                            listFocused -> Color.White
                            isInMyList -> OnStreamAccent
                            else -> OnStreamStroke
                        }
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (listFocused) Color.White.copy(alpha = 0.22f) else OnStreamSecondary.copy(alpha = 0.85f),
                        contentColor = if (listFocused) Color.White else if (isInMyList) OnStreamAccent else OnStreamTextWhite
                    ),
                    contentPadding = PaddingValues(horizontal = if (isCompact) 14.dp else 18.dp, vertical = 12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .zIndex(if (listFocused) 5f else 0f)
                        .graphicsLayer {
                            scaleX = listScale
                            scaleY = listScale
                        }
                        .onFocusChanged { listFocused = it.isFocused }
                        .testTag("hero_my_list_button")
                ) {
                    Icon(
                        imageVector = if (isInMyList) Icons.Filled.Check else Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(id = if (isInMyList) R.string.btn_in_list else R.string.btn_add_list),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Surface(
                    onClick = onOpenDetails,
                    shape = CircleShape,
                    color = if (infoFocused) Color.White.copy(alpha = 0.24f) else OnStreamSecondary.copy(alpha = 0.85f),
                    border = BorderStroke(
                        width = if (infoFocused) 2.5.dp else 1.dp,
                        color = if (infoFocused) Color.White else OnStreamStroke
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .zIndex(if (infoFocused) 5f else 0f)
                        .graphicsLayer {
                            scaleX = infoScale
                            scaleY = infoScale
                        }
                        .onFocusChanged { infoFocused = it.isFocused }
                        .testTag("hero_info_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = "Details",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MovieCard(
    item: MediaItem,
    onClick: () -> Unit,
    onFocused: (() -> Unit)? = null,
    cardWidth: Dp = 148.dp,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val layout = LocalAdaptiveLayout.current
    val isTvMode = !layout.isCompactWidth
    // Single GPU transform-only animation for smooth 60fps focus movement on Android TV
    // (avoids per-frame dynamic shadowElevation outline rebuilds and 4 extra animators per card).
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.08f else 1f,
        animationSpec = NetflixFocusSpring,
        label = "card_scale"
    )
    val cardAlpha = if (isFocused) 1f else 0.90f
    val borderColor = if (isFocused) Color.White else OnStreamStroke.copy(alpha = 0.50f)
    val borderWidth = if (isFocused) 2.5.dp else 1.dp
    val titleColor = if (isFocused) Color.White else OnStreamTextWhite.copy(alpha = 0.90f)
    val metaParts = remember(item.year, item.genres) {
        val firstGenre = item.genres.firstOrNull().orEmpty()
        when {
            item.year.isNotBlank() && firstGenre.isNotBlank() -> "${item.year} • $firstGenre"
            item.year.isNotBlank() -> item.year
            firstGenre.isNotBlank() -> firstGenre
            else -> ""
        }
    }

    Column(
        modifier = modifier
            .width(cardWidth)
            .zIndex(if (isFocused) 10f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = cardAlpha
            }
            .onFocusChanged { focusState ->
                isFocused = focusState.isFocused
                if (focusState.isFocused) {
                    onFocused?.invoke()
                }
            }
            .clickable(onClick = onClick)
            .testTag("movie_card_${item.id}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(14.dp))
                .background(MovieCardPlaceholderBrush)
                .border(borderWidth, borderColor, RoundedCornerShape(14.dp))
        ) {
            if (item.posterUrl.isBlank()) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = OnStreamTextGray,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(12.dp)
                )
            } else {
                val context = LocalContext.current
                val posterRequest = remember(context, item.posterUrl) {
                    ImageRequest.Builder(context)
                        .data(item.posterUrl)
                        .size(360, 540)
                        .precision(Precision.INEXACT)
                        .build()
                }
                AsyncImage(
                    model = posterRequest,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (isFocused) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(0.55f)
                        .padding(bottom = 5.dp)
                        .height(3.dp)
                        .background(OnStreamAccent, RoundedCornerShape(99.dp))
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium,
            fontSize = if (isTvMode) 15.sp else 14.sp,
            fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (item.rating.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = OnStreamRatingGold,
                        modifier = Modifier.size(if (isTvMode) 13.dp else 12.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = item.rating,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = if (isTvMode) 12.sp else 11.sp,
                        color = OnStreamRatingGold,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (metaParts.isNotBlank()) {
                Text(
                    text = metaParts,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = if (isTvMode) 12.sp else 11.sp,
                    color = OnStreamTextGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun MovieRailRow(
    rail: MediaRail,
    isCompact: Boolean,
    onCardClick: (MediaItem) -> Unit,
    onCardFocused: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val layout = LocalAdaptiveLayout.current
    val startPad = layout.contentStartPadding
    val endPad = layout.contentEndPadding
    val cardWidth = layout.posterCardWidth
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = rail.title,
            style = if (isCompact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
            color = OnStreamTextWhite,
            modifier = Modifier.padding(start = startPad, end = endPad)
        )
        Spacer(modifier = Modifier.height(4.dp))
        ProvideTvPivotScrolling(enabled = !isCompact, parentFraction = 0.08f) {
            LazyRow(
                contentPadding = PaddingValues(start = startPad, end = endPad, top = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(layout.gridSpacing)
            ) {
                items(
                    items = rail.items,
                    key = { "${rail.id}_${it.id}" },
                    contentType = { "movie_card" }
                ) { item ->
                    MovieCard(
                        item = item,
                        cardWidth = cardWidth,
                        onClick = { onCardClick(item) },
                        onFocused = { onCardFocused(item) }
                    )
                }
            }
        }
    }
}

@Composable
fun GenreFilterRow(
    genres: List<String>,
    selectedGenre: String?,
    onSelectGenre: (String?) -> Unit,
    horizontalPadding: Dp = 20.dp,
    endPadding: Dp = horizontalPadding,
    includeAllChip: Boolean = true,
    modifier: Modifier = Modifier
) {
    LazyRow(
        contentPadding = PaddingValues(start = horizontalPadding, end = endPadding, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        if (includeAllChip) {
            item(key = "all") {
                GenreChip(
                    label = "All",
                    selected = selectedGenre == null,
                    onClick = { onSelectGenre(null) }
                )
            }
        }
        items(genres, key = { it }) { genre ->
            GenreChip(
                label = genre,
                selected = selectedGenre.equals(genre, ignoreCase = true),
                onClick = { onSelectGenre(genre) }
            )
        }
    }
}

@Composable
fun GenreChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.06f else 1f,
        animationSpec = NetflixFocusSpring,
        label = "genre_chip_scale"
    )
    val bgColor = when {
        selected -> OnStreamAccent
        isFocused -> Color.White.copy(alpha = 0.20f)
        else -> OnStreamSecondary
    }
    val textColor = when {
        selected -> OnStreamBg
        isFocused -> Color.White
        else -> OnStreamTextWhite
    }
    val borderColor = when {
        isFocused -> Color.White
        selected -> OnStreamAccent
        else -> OnStreamStroke
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = bgColor,
        border = BorderStroke(if (isFocused) 2.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .zIndex(if (isFocused) 5f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { isFocused = it.isFocused }
            .testTag("genre_chip_${label.lowercase()}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = textColor,
                fontSize = 13.sp
            )
        }
    }
}
