package com.sqftware.gamenight.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.nonInteractiveScrollbar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.ui.theme.insideRail
import kotlin.math.abs
import kotlin.math.roundToInt

/** A screen of things to read and choose between, which scrolls when they do not all fit. Its [footer] stays in view under them. */
@Composable
fun Page(footer: (@Composable ColumnScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    val view = remember(scroll) { PageView(scroll) }

    BoxWithConstraints(Modifier.fillMaxSize().insideRail()) {
        Column(Modifier.readable()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().fadingScroll(scroll).padding(horizontal = 16.dp, vertical = Margin).onPlaced { view.content = it },
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                CompositionLocalProvider(LocalPageView provides view) { content() }
            }

            if (footer != null) {
                HorizontalDivider()
                Column(
                    // On a phone held sideways, or in large text, it would leave no room for the rest
                    Modifier.heightIn(max = this@BoxWithConstraints.maxHeight * 2 / 3).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = footer,
                )
            }
        }
    }
}

/** No wider than is easy to read, in the middle of what is. */
fun Modifier.readable(): Modifier = fillMaxWidth().wrapContentWidth().widthIn(max = 600.dp).fillMaxWidth()

private val Margin = 24.dp
internal val Fade = 32.dp

/** Scrolls what does not fit, with [fadingEdges]. A bar beside it stays in view, since a fade alone is easy to miss. */
@Composable
private fun Modifier.fadingScroll(scroll: ScrollState): Modifier {
    val bar = MaterialTheme.colorScheme.onSurfaceVariant

    return nonInteractiveScrollbar(
        checkNotNull(scroll.scrollIndicatorState),
        Orientation.Vertical,
        thumbColor = bar,
        trackColor = bar.copy(alpha = 0.2f),
        isFadeEnabled = false,
        // Clear of the rail, and of its rounded corners
        mainAxisTrackInset = 24.dp,
        crossAxisTrackInset = 4.dp,
    )
        .fadingEdges(scroll, Orientation.Vertical)
        .verticalScroll(scroll)
}

/** What a [Page] shows through its [scroll]: its [content], without the margins. */
private class PageView(val scroll: ScrollState) {
    var content: LayoutCoordinates? = null
}

private val LocalPageView = staticCompositionLocalOf<PageView?> { null }

/** Tall enough to reach the foot of the [Page] it comes last on, however little is on it. */
@Composable
fun Modifier.fillingPage(): Modifier {
    val page = LocalPageView.current ?: return this
    var above by remember { mutableIntStateOf(0) }

    return onGloballyPositioned { mine -> page.content?.let { above = it.localPositionOf(mine).y.roundToInt() } }.layout { measurable, constraints ->
        val least = (page.scroll.viewportSize - 2 * Margin.roundToPx() - above).coerceAtLeast(constraints.minHeight)
        val filling = measurable.measure(constraints.copy(minHeight = least))

        layout(filling.width, filling.height) { filling.place(0, 0) }
    }
}

/** Fades what [scroll] moves at an edge there is more of it past. */
fun Modifier.fadingEdges(scroll: ScrollState, orientation: Orientation): Modifier = graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
    drawContent()

    val colors = listOf(Color.Transparent, Color.Black)
    val end = if (orientation == Orientation.Vertical) size.height else size.width

    fun fade(from: Float, to: Float) {
        val start = minOf(from, to)

        if (orientation == Orientation.Vertical) {
            drawRect(Brush.verticalGradient(colors, from, to), Offset(0f, start), Size(size.width, abs(to - from)), blendMode = BlendMode.DstIn)
        } else {
            drawRect(Brush.horizontalGradient(colors, from, to), Offset(start, 0f), Size(abs(to - from), size.height), blendMode = BlendMode.DstIn)
        }
    }

    if (scroll.canScrollBackward) fade(from = 0f, to = Fade.toPx())
    if (scroll.canScrollForward) fade(from = end, to = end - Fade.toPx())
}

/** What a page is called, at the head of it, with a way to something more [beside] it, or under it where both do not fit. */
@Composable
fun PageTitle(title: String, beside: @Composable () -> Unit = {}) {
    FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.displaySmall)
        beside()
    }
}

/** Buttons side by side, or on lines of their own where they do not fit on one, as on a narrow phone. */
@Composable
fun Buttons(modifier: Modifier = Modifier, alignment: Alignment.Horizontal = Alignment.Start, content: @Composable () -> Unit) {
    FlowRow(modifier, Arrangement.spacedBy(12.dp, alignment), Arrangement.spacedBy(4.dp)) { content() }
}

/** A few words alone on the screen, and what to do about them. */
@Composable
fun Message(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().insideRail().verticalScroll(rememberScrollState()).readable().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/** One of the things a page lists to pick from: what it is called, and beside that, where both fit, a few words about it. */
@Composable
fun Pick(title: String, detail: String, onPick: () -> Unit, modifier: Modifier = Modifier) {
    Card(onClick = onPick, modifier.fillMaxWidth()) {
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Caption(detail)
        }
    }
}

/** A line about something else on the page, or an [error] with it. */
@Composable
fun Caption(text: String, modifier: Modifier = Modifier, error: Boolean = false) {
    val color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant

    Text(text, modifier, color, style = MaterialTheme.typography.bodyMedium)
}
