package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember

/**
 * Android TV pivot-scrolling spec implementing the 10-foot UI carousel guideline from
 * developer.android.com/design/ui/tv. Keeps focused cards framed near a predictable leading
 * anchor rather than slamming against the viewport edge, while avoiding redundant micro-scrolls.
 */
@OptIn(ExperimentalFoundationApi::class)
@Immutable
class TvPivotBringIntoViewSpec(
    private val parentFraction: Float = 0.08f,
    private val childFraction: Float = 0f
) : BringIntoViewSpec {

    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float
    ): Float {
        if (containerSize <= 0f) return 0f
        val leadingEdge = offset
        val trailingEdge = offset + size
        val targetOffset = containerSize * parentFraction - size * childFraction

        // Avoid jittery micro-scrolls or reverse jumps when the focused item is already visible.
        if (size <= containerSize) {
            val safeEnd = containerSize * 0.94f
            if (leadingEdge >= 0f && trailingEdge <= safeEnd) {
                return 0f
            }
            val desired = leadingEdge - targetOffset
            return if (leadingEdge >= 0f && desired < 0f && trailingEdge <= containerSize) {
                0f
            } else {
                desired
            }
        }
        if (leadingEdge <= 0f && trailingEdge >= containerSize) {
            return 0f
        }
        return leadingEdge - targetOffset
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProvideTvPivotScrolling(
    enabled: Boolean,
    parentFraction: Float = 0.08f,
    childFraction: Float = 0f,
    content: @Composable () -> Unit
) {
    if (!enabled) {
        content()
        return
    }
    val spec = remember(parentFraction, childFraction) {
        TvPivotBringIntoViewSpec(
            parentFraction = parentFraction,
            childFraction = childFraction
        )
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
        content()
    }
}
