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
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.nonInteractiveScrollbar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.sqftware.gamenight.R
import com.sqftware.gamenight.ui.phone.screenHeight
import com.sqftware.gamenight.ui.theme.insideRail
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * A screen of things to read and choose between, which scrolls when they do not all fit. At the head of it, staying in view, is what it is called, after
 * the way [back] from it if it has one, where the phone's own back goes too, and the picture of the [game] it is for, if any, with something more [beside]
 * it. Its [footer] stays in view under the rest. It is no wider than is easy to read, or than [widest].
 */
@Composable
fun Page(title: String, back: (() -> Unit)? = null, game: String? = null, beside: @Composable () -> Unit = {}, widest: Dp = Readable, footer: (@Composable ColumnScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val view = remember(scroll, density) { with(density) { PageView(scroll, Margin.roundToPx(), Fade.roundToPx()) } }

    if (back != null) BackHandler(onBack = back)

    BoxWithConstraints(Modifier.fillMaxSize().insideRail().imePadding()) {
        Column(Modifier.readable(widest)) {
            Box(Modifier.padding(start = 16.dp, top = Margin, end = 16.dp)) { PageTitle(title, back, game, beside) }
            Column(
                Modifier.weight(1f).fillMaxWidth().fadingScroll(scroll) { view.fading.toFloat() }.padding(horizontal = 16.dp, vertical = Margin).onPlaced { view.content = it },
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
                ) {
                    CompositionLocalProvider(LocalPageView provides view) { footer() }
                }
            }
        }
    }
}

private val Readable = 600.dp

/** As much of a wide screen as a page of games to pick from takes, which are pictures side by side more than words to read. */
val WidestOfGames = 1080.dp

/** No wider than is easy to read, or than [widest], in the middle of what is. */
fun Modifier.readable(widest: Dp = Readable): Modifier = fillMaxWidth().wrapContentWidth().widthIn(max = widest).fillMaxWidth()

private val Margin = 12.dp
private val Fade = 32.dp

/** The smallest phone that everything is drawn for, held upright, where pieces are the largest beside it. */
val SmallestPhone = DpSize(360.dp, 640.dp)

/** Less high than this, as a phone on its side is, a window has no height to spare. */
val ShortWindow = 480.dp

/** Scrolls what does not fit, with [fadingEdges]. A bar beside it stays in view, since a fade alone is easy to miss. */
@Composable
internal fun Modifier.fadingScroll(scroll: ScrollState, atStart: DrawScope.() -> Float = { Fade.toPx() }): Modifier {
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
        .fadingEdges(scroll, Orientation.Vertical, atStart = atStart)
        .verticalScroll(scroll)
}

/** How a [Page] is scrolled, for what comes last on it to change its height without moving what is above. Places on it are counted from its top [margin]. */
class PageView(private val scroll: ScrollState, private val margin: Int, private val fade: Int) {
    internal var content: LayoutCoordinates? = null

    /** Where on it what [staysInView] begins, if anything does. */
    internal var staying: Int? by mutableStateOf(null)

    /** How far in from its top edge it fades, which is never over what stays in view there. */
    internal val fading: Int by derivedStateOf { staying?.let { (margin + it - scroll.value).coerceIn(0, fade) } ?: fade }

    /** How much of it is in view at once. */
    val height: Int get() = scroll.viewportSize

    fun topOf(thing: LayoutCoordinates): Int = content?.localPositionOf(thing)?.y?.roundToInt() ?: 0

    /** How tall the last of it, from [top] on, has to be at least for the page to stay where it is. */
    fun heightToStay(top: Int): Int = scroll.value + scroll.viewportSize - 2 * margin - top

    /** How much farther it is scrolled than for what is at [top] to be the first in view. */
    fun past(top: Int): Int = (scroll.value - (margin + top)).coerceAtLeast(0)

    fun backTo(top: Int) {
        scroll.dispatchRawDelta(-past(top).toFloat())
    }

    suspend fun scrollToStart() = scroll.animateScrollTo(0)
}

val LocalPageView = staticCompositionLocalOf<PageView> { error("Not on a Page") }

/** Keeps what is at [top] of a [Page] in view once the page scrolls past it. The rest is cut away under it, for the cloth to show there. */
@Composable
fun Modifier.staysInView(top: Int): Modifier {
    val view = LocalPageView.current

    DisposableEffect(view, top) {
        view.staying = top
        onDispose { view.staying = null }
    }

    return zIndex(1f)
        .offset { IntOffset(0, view.past(top)) }
        // Or a touch between what is on it would go through to what is under it
        .pointerInput(Unit) {}
        .drawBehind { drawRect(Color.Black, blendMode = BlendMode.Clear) }
}

/** Fades what [scroll] moves at an edge there is more of it past, for so [deep] in, or [atStart] from the first, but never for more than there is. */
fun Modifier.fadingEdges(scroll: ScrollState, orientation: Orientation, deep: Dp = Fade, atStart: DrawScope.() -> Float = { deep.toPx() }): Modifier = graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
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

    if (scroll.canScrollBackward) fade(from = 0f, to = minOf(atStart(), scroll.value.toFloat()))
    if (scroll.canScrollForward) fade(from = end, to = end - minOf(deep.toPx(), (scroll.maxValue - scroll.value).toFloat()))
}

/** What a page is called, after the way [back] from it if it has one and the picture of the [game] it is for, if any, with something more [beside] it, or under it where both do not fit. */
@Composable
fun PageTitle(title: String, back: (() -> Unit)? = null, game: String? = null, beside: @Composable () -> Unit = {}) {
    FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        // The arrow itself, not the room around it to touch, lines up with the page under it, and with the first line of a title that takes two
        Row(Modifier.offset(x = if (back == null) 0.dp else (-12).dp)) {
            if (back != null) PageButton(R.string.back, R.drawable.ic_back, back)
            if (game == null) {
                Text(title, style = MaterialTheme.typography.displaySmall)
            } else {
                GamePicture(game, Modifier.padding(top = 4.dp, end = 12.dp).size(40.dp))
                // Smaller, to leave as much room beside it as without the picture, and lower, for its first line to be level with that
                Text(title, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.headlineSmall)
            }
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

/** A part of a page set apart on a raised card, under its [title]. */
@Composable
fun Panel(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Heading(title)
            content()
        }
    }
}

/** What comes up from the foot of the screen, over it, until it is swiped down, what is behind it is touched or its [content] closes it by what it is given. The [modifier] is for what is in it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(onClose: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // On a phone on its side, where a keyboard leaves room for little more than what is typed
    val isShort = screenHeight() < ShortWindow

    // Material's handle keeps more room around itself than that leaves
    val handle = if (isShort) Modifier.height(16.dp).wrapContentHeight(unbounded = true) else Modifier

    ModalBottomSheet(onClose, sheetState = state, containerColor = MaterialTheme.colorScheme.surface, dragHandle = { BottomSheetDefaults.DragHandle(handle) }) {
        Column(Modifier.readable().then(modifier).padding(start = 16.dp, end = 16.dp, bottom = if (isShort) 8.dp else 16.dp), Arrangement.spacedBy(12.dp)) {
            content { scope.launch { state.hide() }.invokeOnCompletion { onClose() } }
        }
    }
}

/** The head of a part of a page, with what can be done to all of it at its [end], if anything, or on a line of its own where that does not fit beside it. */
@Composable
fun Heading(text: String, end: @Composable RowScope.() -> Unit = {}) {
    FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically, content = end)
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
fun Caption(text: String, modifier: Modifier = Modifier, error: Boolean = false, small: Boolean = false, mostLines: Int = Int.MAX_VALUE) {
    val color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant

    Text(text, modifier, color, overflow = TextOverflow.Ellipsis, maxLines = mostLines, style = if (small) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium)
}
