package com.sqftware.gamenight.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.nonInteractiveScrollbar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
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
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.ui.theme.insideRail
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A screen of things to read and choose between, which scrolls when they do not all fit. At the head of it, staying in view, is what it is called, after
 * the way [back] from it if it has one, where the phone's own back goes too, with something more [beside] it. Its [footer] stays in view under the rest.
 */
@Composable
fun Page(title: String, back: (() -> Unit)? = null, beside: @Composable () -> Unit = {}, footer: (@Composable ColumnScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val view = remember(scroll, density) { with(density) { PageView(scroll, Margin.roundToPx(), Fade.roundToPx()) } }

    if (back != null) BackHandler(onBack = back)

    BoxWithConstraints(Modifier.fillMaxSize().insideRail()) {
        Column(Modifier.readable()) {
            Box(Modifier.padding(start = 16.dp, top = Margin, end = 16.dp)) { PageTitle(title, back, beside) }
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
private val Fade = 32.dp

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

/** How a [Page] is scrolled, for what comes last on it to change its height without moving what is above. Places on it are counted from its top [margin]. */
class PageView(private val scroll: ScrollState, private val margin: Int, private val fade: Int) {
    internal var content: LayoutCoordinates? = null

    /** How much of it is in view at once. */
    val height: Int get() = scroll.viewportSize

    fun topOf(thing: LayoutCoordinates): Int = content?.localPositionOf(thing)?.y?.roundToInt() ?: 0

    /** How tall the last of it, from [top] on, has to be at least for the page to stay where it is. */
    fun heightToStay(top: Int): Int = scroll.value + scroll.viewportSize - 2 * margin - top

    /** How much farther it is scrolled than for what is at [top] to be the first in view, clear of the fade. */
    fun past(top: Int): Int = (scroll.value - (margin + top - fade)).coerceAtLeast(0)

    fun backTo(top: Int) {
        scroll.dispatchRawDelta(-past(top).toFloat())
    }
}

val LocalPageView = staticCompositionLocalOf<PageView> { error("Not on a Page") }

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

/** What a page is called, after the way [back] from it if it has one, with something more [beside] it, or under it where both do not fit. */
@Composable
fun PageTitle(title: String, back: (() -> Unit)? = null, beside: @Composable () -> Unit = {}) {
    FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        // The arrow itself, not the room around it to touch, lines up with the page under it, and with the first line of a title that takes two
        Row(Modifier.offset(x = if (back == null) 0.dp else (-12).dp)) {
            if (back != null) PageButton(R.string.back, R.drawable.ic_back, back)
            Text(title, style = MaterialTheme.typography.displaySmall)
        }
        beside()
    }
}

/** Goes to the page called [title], or back, by its [icon] alone. */
@Composable
fun PageButton(@StringRes title: Int, @DrawableRes icon: Int, onClick: () -> Unit) {
    val name = stringResource(title)

    Named(name) { IconButton(onClick = onClick) { Icon(painterResource(icon), name) } }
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

/** A part of a page set apart on a raised card, under its [title] and a [button] at its end for what can be done to all of it, if anything. */
@Composable
fun Panel(title: String, modifier: Modifier = Modifier, button: String? = null, onButton: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Heading(title, button, onButton)
            content()
        }
    }
}

/** The head of a part of a page, with a [button] at its end for what can be done to all of it, if anything. */
@Composable
fun Heading(text: String, button: String? = null, onButton: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium)

        if (button != null && onButton != null) {
            TextButton(onClick = onButton) { Text(button) }
        }
    }
}

/** A part of a page under its [title], which a touch anywhere on the title folds away to that one line, and back. */
@Composable
fun Folding(title: String, isOpen: Boolean, onOpen: (Boolean) -> Unit, content: @Composable () -> Unit) {
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { onOpen(!isOpen) }
                .semantics { if (isOpen) collapse { onOpen(false); true } else expand { onOpen(true); true } },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            ExposedDropdownMenuDefaults.TrailingIcon(expanded = isOpen)
        }
        AnimatedVisibility(isOpen) { content() }
    }
}

/** A line about something else on the page, or an [error] with it, [small] where room is short. */
@Composable
fun Caption(text: String, modifier: Modifier = Modifier, error: Boolean = false, small: Boolean = false) {
    val color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant

    Text(text, modifier, color, style = if (small) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium)
}
