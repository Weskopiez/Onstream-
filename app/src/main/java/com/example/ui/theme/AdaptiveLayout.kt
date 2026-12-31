package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class WidthSizeClass {
    Compact,   // < 600.dp (phones portrait, split-screen narrow panes)
    Medium,    // 600.dp..839.dp (foldables, portrait tablets, landscape phones)
    Expanded   // >= 840.dp (tablets landscape, TVs, desktops)
}

enum class HeightSizeClass {
    Short,     // < 480.dp (phones in landscape)
    Regular,   // 480.dp..899.dp (phones portrait, TVs, foldables)
    Tall       // >= 900.dp (tablets portrait, large monitors)
}

@Immutable
data class AdaptiveLayout(
    val widthClass: WidthSizeClass = WidthSizeClass.Expanded,
    val heightClass: HeightSizeClass = HeightSizeClass.Regular,
    val maxWidth: Dp = 960.dp,
    val maxHeight: Dp = 540.dp,
    val useSideRail: Boolean = true,
    val isCompactWidth: Boolean = false,
    val isShortHeight: Boolean = false,
    val isVeryNarrow: Boolean = false,
    val contentStartPadding: Dp = 88.dp,
    val contentEndPadding: Dp = 48.dp,
    val detailHorizontalPadding: Dp = 56.dp,
    val overscanVerticalPadding: Dp = 28.dp,
    val railSpacing: Dp = 24.dp,
    val gridSpacing: Dp = 18.dp,
    val posterCardWidth: Dp = 168.dp,
    val gridMinCardWidth: Dp = 168.dp,
    val continueCardWidth: Dp = 264.dp,
    val heroBannerHeight: Dp = 360.dp,
    val catalogHeroHeight: Dp = 340.dp,
    val detailHeroHeight: Dp = 380.dp
)

val LocalAdaptiveLayout = compositionLocalOf { AdaptiveLayout() }

fun calculateAdaptiveLayout(maxWidth: Dp, maxHeight: Dp): AdaptiveLayout {
    val widthClass = when {
        maxWidth < 600.dp -> WidthSizeClass.Compact
        maxWidth < 840.dp -> WidthSizeClass.Medium
        else -> WidthSizeClass.Expanded
    }
    val heightClass = when {
        maxHeight < 480.dp -> HeightSizeClass.Short
        maxHeight < 900.dp -> HeightSizeClass.Regular
        else -> HeightSizeClass.Tall
    }

    val isCompact = widthClass == WidthSizeClass.Compact
    val isShort = heightClass == HeightSizeClass.Short
    val isVeryNarrow = maxWidth < 390.dp

    // Official Android TV overscan-safe margins: 5% horizontal (~48.dp at 960x540 mdpi)
    // and >= 27.dp vertical while cleanly clearing the 64.dp collapsed navigation rail.
    val startPad = when (widthClass) {
        WidthSizeClass.Compact -> if (isVeryNarrow) 14.dp else 18.dp
        WidthSizeClass.Medium -> 80.dp
        WidthSizeClass.Expanded -> 88.dp
    }
    val endPad = when (widthClass) {
        WidthSizeClass.Compact -> if (isVeryNarrow) 14.dp else 18.dp
        WidthSizeClass.Medium -> 32.dp
        WidthSizeClass.Expanded -> 48.dp
    }
    val detailPad = when (widthClass) {
        WidthSizeClass.Compact -> if (isVeryNarrow) 14.dp else 20.dp
        WidthSizeClass.Medium -> 36.dp
        WidthSizeClass.Expanded -> 56.dp
    }
    val overscanVertical = when {
        isShort -> 12.dp
        isCompact -> 18.dp
        else -> 28.dp
    }

    val posterWidth = when {
        isVeryNarrow -> 118.dp
        isCompact -> 134.dp
        widthClass == WidthSizeClass.Medium -> if (isShort) 130.dp else 150.dp
        else -> 170.dp
    }
    val gridMinWidth = when {
        isVeryNarrow -> 112.dp
        isCompact -> 132.dp
        widthClass == WidthSizeClass.Medium -> 150.dp
        else -> 170.dp
    }
    val cwWidth = when {
        isVeryNarrow -> 196.dp
        isCompact -> 216.dp
        widthClass == WidthSizeClass.Medium -> if (isShort) 212.dp else 248.dp
        else -> 276.dp
    }

    val heroHeight = when {
        isShort -> (maxHeight * 0.68f).coerceIn(215.dp, 285.dp)
        isCompact -> (maxHeight * 0.54f).coerceIn(300.dp, 460.dp)
        heightClass == HeightSizeClass.Tall -> (maxHeight * 0.44f).coerceIn(380.dp, 500.dp)
        else -> (maxHeight * 0.62f).coerceIn(310.dp, 430.dp)
    }
    val catalogHeroHeight = when {
        isShort -> (maxHeight * 0.62f).coerceIn(200.dp, 260.dp)
        isCompact -> (maxHeight * 0.46f).coerceIn(260.dp, 380.dp)
        heightClass == HeightSizeClass.Tall -> (maxHeight * 0.38f).coerceIn(320.dp, 440.dp)
        else -> (maxHeight * 0.54f).coerceIn(280.dp, 390.dp)
    }
    val detailHeroHeight = when {
        isShort -> (maxHeight * 0.58f).coerceIn(190.dp, 240.dp)
        isCompact -> (maxHeight * 0.38f).coerceIn(240.dp, 360.dp)
        heightClass == HeightSizeClass.Tall -> (maxHeight * 0.36f).coerceIn(340.dp, 440.dp)
        else -> (maxHeight * 0.56f).coerceIn(290.dp, 410.dp)
    }

    return AdaptiveLayout(
        widthClass = widthClass,
        heightClass = heightClass,
        maxWidth = maxWidth,
        maxHeight = maxHeight,
        useSideRail = !isCompact,
        isCompactWidth = isCompact,
        isShortHeight = isShort,
        isVeryNarrow = isVeryNarrow,
        contentStartPadding = startPad,
        contentEndPadding = endPad,
        detailHorizontalPadding = detailPad,
        overscanVerticalPadding = overscanVertical,
        railSpacing = if (isCompact || isShort) 18.dp else 26.dp,
        gridSpacing = when {
            isCompact -> 12.dp
            widthClass == WidthSizeClass.Medium -> 16.dp
            else -> 18.dp
        },
        posterCardWidth = posterWidth,
        gridMinCardWidth = gridMinWidth,
        continueCardWidth = cwWidth,
        heroBannerHeight = heroHeight,
        catalogHeroHeight = catalogHeroHeight,
        detailHeroHeight = detailHeroHeight
    )
}
