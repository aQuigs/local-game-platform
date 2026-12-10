package com.sqftware.gamenight.ui

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.ui.theme.insideRail
import kotlin.math.abs

/** A screen of things to read and choose between, which scrolls when they do not all fit. Its [footer] stays in view under them. */
@Composable
fun Page(footer: (@Composable ColumnScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().insideRail()) {
        Column(Modifier.readable()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().fadingScroll().padding(horizontal = 16.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = content,
            )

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

private val Fade = 32.dp

/** Scrolls what does not fit, which fades into the cloth at an edge there is more of it past. A bar beside it stays in view, since a fade alone is easy to miss. */
@Composable
private fun Modifier.fadingScroll(): Modifier {
    val scroll = rememberScrollState()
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
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()

            fun fade(from: Float, to: Float) =
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), from, to), Offset(0f, minOf(from, to)), Size(size.width, abs(to - from)), blendMode = BlendMode.DstIn)

            if (scroll.canScrollBackward) fade(from = 0f, to = Fade.toPx())
            if (scroll.canScrollForward) fade(from = size.height, to = size.height - Fade.toPx())
        }
        .verticalScroll(scroll)
}

/** What a page is called, at the head of it, with room [beside] it for a way to something more. */
@Composable
fun PageTitle(title: String, beside: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.displaySmall)
        beside()
    }
}

/** What the part of a page under it is about. */
@Composable
fun Heading(text: String) = Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)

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

/** One of the things a page lists to pick from: what it is called, and beside that, where both fit, a few words about it. At its end is room [beside] them for something else to do with it. */
@Composable
fun Pick(title: String, detail: String, onPick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, beside: @Composable () -> Unit = {}) {
    Card(onClick = onPick, modifier.fillMaxWidth(), enabled) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FlowRow(Modifier.weight(1f).padding(horizontal = 20.dp, vertical = 16.dp), Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Caption(detail)
            }
            beside()
        }
    }
}

/** A line about something else on the page, or an [error] with it. */
@Composable
fun Caption(text: String, modifier: Modifier = Modifier, error: Boolean = false) {
    val color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant

    Text(text, modifier, color, style = MaterialTheme.typography.bodyMedium)
}
