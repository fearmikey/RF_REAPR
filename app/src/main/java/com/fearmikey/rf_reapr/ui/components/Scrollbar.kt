package com.fearmikey.rf_reapr.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/*
 * Compose has no built-in scrollbar on Android, so the app draws its own: a thin thumb on the
 * trailing edge that appears while the content is being scrolled and fades out afterwards, like
 * the platform one. Use ScrollbarLazyColumn / ScrollbarLazyVerticalGrid / verticalScrollWithScrollbar
 * instead of the plain foundation versions so every screen gets it.
 */

private val ThumbWidth = 4.dp
private val ThumbInset = 2.dp
private val MinThumbHeight = 32.dp

/** Position of the scrollbar thumb, both as fractions of the viewport height. */
private class ThumbMetrics(val sizeFraction: Float, val offsetFraction: Float)

@Composable
private fun Modifier.scrollbar(isScrollInProgress: Boolean, metrics: () -> ThumbMetrics?): Modifier {
    val alpha by animateFloatAsState(
        targetValue = if (isScrollInProgress) 1f else 0f,
        animationSpec = if (isScrollInProgress) tween(durationMillis = 100) else tween(durationMillis = 400, delayMillis = 700),
        label = "scrollbarAlpha"
    )
    val color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
    return drawWithContent {
        drawContent()
        if (alpha > 0f) metrics()?.let { drawThumb(it, color, alpha) }
    }
}

private fun ContentDrawScope.drawThumb(metrics: ThumbMetrics, color: Color, alpha: Float) {
    val width = ThumbWidth.toPx()
    val inset = ThumbInset.toPx()
    val height = (metrics.sizeFraction * size.height).coerceAtLeast(MinThumbHeight.toPx()).coerceAtMost(size.height)
    val top = (size.height - height) * metrics.offsetFraction
    val left = if (layoutDirection == LayoutDirection.Rtl) inset else size.width - width - inset
    drawRoundRect(
        color = color,
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = CornerRadius(width / 2),
        alpha = alpha
    )
}

/**
 * Thumb for a lazy layout, where only the sizes of the lines (rows of a list or grid) currently
 * on screen are known.
 *
 * Estimating the content height from just the visible lines makes the thumb grow and shrink as
 * tall and short items scroll past. So this remembers the size of every line it has seen, uses
 * those for the position, and keeps the thumb length fixed once it has been computed: it is only
 * recomputed when the number of items or the viewport changes.
 */
private class LazyThumbEstimator {
    private val lineSizes = HashMap<Int, Int>()
    private var knownSize = 0L
    private var itemCount = -1
    private var viewport = -1
    private var sizeFraction = 0f

    /** Records the size of a line that is currently laid out. */
    fun record(line: Int, size: Int) {
        knownSize += size - (lineSizes.put(line, size) ?: 0)
    }

    /** Call before [record]: forgets everything when the list content or viewport changed. */
    fun prepare(itemCount: Int, viewportSize: Int) {
        if (itemCount != this.itemCount) {
            lineSizes.clear()
            knownSize = 0L
            sizeFraction = 0f
            this.itemCount = itemCount
        }
        if (viewportSize != viewport) {
            sizeFraction = 0f
            viewport = viewportSize
        }
    }

    fun metrics(
        totalLines: Int,
        firstLine: Int,
        firstLineOffset: Int,
        contentPadding: Int,
        canScrollForward: Boolean,
        canScrollBackward: Boolean,
        reverseLayout: Boolean
    ): ThumbMetrics? {
        if (lineSizes.isEmpty() || viewport <= 0 || !(canScrollForward || canScrollBackward)) return null
        val averageLine = knownSize.toFloat() / lineSizes.size
        val unknownLines = (totalLines - lineSizes.size).coerceAtLeast(0)
        val total = knownSize + averageLine * unknownLines + contentPadding
        if (total <= viewport) return null
        if (sizeFraction == 0f) sizeFraction = viewport / total

        var scrolled = firstLineOffset.toFloat()
        for (line in 0 until firstLine) scrolled += lineSizes[line]?.toFloat() ?: averageLine
        val offset = when {
            !canScrollForward -> 1f
            !canScrollBackward -> 0f
            else -> (scrolled / (total - viewport)).coerceIn(0f, 1f)
        }
        return ThumbMetrics(sizeFraction, if (reverseLayout) 1f - offset else offset)
    }
}

/** Scrollbar for a [LazyColumn]; prefer [ScrollbarLazyColumn]. */
@Composable
fun Modifier.verticalScrollbar(state: LazyListState): Modifier {
    val estimator = remember(state) { LazyThumbEstimator() }
    return scrollbar(state.isScrollInProgress) {
        val info = state.layoutInfo
        estimator.prepare(info.totalItemsCount, info.viewportEndOffset - info.viewportStartOffset)
        info.visibleItemsInfo.forEach { estimator.record(it.index, it.size + info.mainAxisItemSpacing) }
        estimator.metrics(
            totalLines = info.totalItemsCount,
            firstLine = state.firstVisibleItemIndex,
            firstLineOffset = state.firstVisibleItemScrollOffset,
            contentPadding = info.beforeContentPadding + info.afterContentPadding,
            canScrollForward = state.canScrollForward,
            canScrollBackward = state.canScrollBackward,
            reverseLayout = info.reverseLayout
        )
    }
}

/** Scrollbar for a [LazyVerticalGrid]; prefer [ScrollbarLazyVerticalGrid]. */
@Composable
fun Modifier.verticalScrollbar(state: LazyGridState): Modifier {
    val estimator = remember(state) { LazyThumbEstimator() }
    return scrollbar(state.isScrollInProgress) {
        val info = state.layoutInfo
        val visible = info.visibleItemsInfo
        // A grid scrolls by rows: measure rows (the tallest cell in each), not cells.
        val rows = visible.groupBy { it.row }
        val columns = (visible.size.toFloat() / rows.size.coerceAtLeast(1)).coerceAtLeast(1f)
        estimator.prepare(info.totalItemsCount, info.viewportEndOffset - info.viewportStartOffset)
        rows.forEach { (row, cells) -> estimator.record(row, cells.maxOf { it.size.height } + info.mainAxisItemSpacing) }
        estimator.metrics(
            totalLines = kotlin.math.ceil(info.totalItemsCount / columns).toInt(),
            firstLine = visible.firstOrNull()?.row ?: 0,
            firstLineOffset = state.firstVisibleItemScrollOffset,
            contentPadding = info.beforeContentPadding + info.afterContentPadding,
            canScrollForward = state.canScrollForward,
            canScrollBackward = state.canScrollBackward,
            reverseLayout = info.reverseLayout
        )
    }
}

/** Scrollbar for a `verticalScroll` container; prefer [verticalScrollWithScrollbar]. */
@Composable
fun Modifier.verticalScrollbar(state: ScrollState, reverseScrolling: Boolean = false): Modifier =
    scrollbar(state.isScrollInProgress) {
        val max = state.maxValue
        val viewport = state.viewportSize
        if (max <= 0 || max == Int.MAX_VALUE || viewport <= 0) {
            null
        } else {
            val offset = state.value.toFloat() / max
            ThumbMetrics(viewport.toFloat() / (viewport + max), if (reverseScrolling) 1f - offset else offset)
        }
    }

/** Drop-in replacement for `Modifier.verticalScroll` that also shows a scrollbar. */
@Composable
fun Modifier.verticalScrollWithScrollbar(
    state: ScrollState,
    enabled: Boolean = true,
    flingBehavior: FlingBehavior? = null,
    reverseScrolling: Boolean = false
): Modifier = this
    // Before verticalScroll, so the thumb is drawn over the viewport and does not scroll away.
    .verticalScrollbar(state, reverseScrolling)
    .verticalScroll(state, enabled, flingBehavior, reverseScrolling)

/** Drop-in replacement for [LazyColumn] that also shows a scrollbar. */
@Composable
fun ScrollbarLazyColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    reverseLayout: Boolean = false,
    verticalArrangement: Arrangement.Vertical = if (!reverseLayout) Arrangement.Top else Arrangement.Bottom,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    flingBehavior: FlingBehavior = ScrollableDefaults.flingBehavior(),
    userScrollEnabled: Boolean = true,
    content: LazyListScope.() -> Unit
) {
    LazyColumn(
        modifier = modifier.verticalScrollbar(state),
        state = state,
        contentPadding = contentPadding,
        reverseLayout = reverseLayout,
        verticalArrangement = verticalArrangement,
        horizontalAlignment = horizontalAlignment,
        flingBehavior = flingBehavior,
        userScrollEnabled = userScrollEnabled,
        content = content
    )
}

/** Drop-in replacement for [LazyVerticalGrid] that also shows a scrollbar. */
@Composable
fun ScrollbarLazyVerticalGrid(
    columns: GridCells,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    reverseLayout: Boolean = false,
    verticalArrangement: Arrangement.Vertical = if (!reverseLayout) Arrangement.Top else Arrangement.Bottom,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    flingBehavior: FlingBehavior = ScrollableDefaults.flingBehavior(),
    userScrollEnabled: Boolean = true,
    content: LazyGridScope.() -> Unit
) {
    LazyVerticalGrid(
        columns = columns,
        modifier = modifier.verticalScrollbar(state),
        state = state,
        contentPadding = contentPadding,
        reverseLayout = reverseLayout,
        verticalArrangement = verticalArrangement,
        horizontalArrangement = horizontalArrangement,
        flingBehavior = flingBehavior,
        userScrollEnabled = userScrollEnabled,
        content = content
    )
}
