package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.zIndex
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.ui.fadingEdges
import com.sqftware.gamenight.ui.theme.Inlay
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** How long the row takes to go to another seat, and how long it then stays where a finger has left it. */
private const val FOLLOW_MILLIS = 480
private const val LEFT_ALONE_MILLIS = 2_500L

private val PinShape = RoundedCornerShape(12.dp)

const val FAR_SEATS_TAG = "far seats"

/** The [seat] to look at, which [isUp] if the table waits on it alone. */
data class LookedAt(val seat: Seat, val isUp: Boolean)

/** Whoever the table waits on alone, or else whoever it tells of. */
val TableUi.lookedAt: LookedAt? get() = seats.singleOrNull { it.toAct }?.let { LookedAt(it.seat, isUp = true) } ?: view.notice?.seat?.let { LookedAt(it, isUp = false) }

/**
 * The seats of [strip] in one row that scrolls through the [margin] to the table's edges, each with what is said [over] it, so many [words] high with the gap under it. It goes to the one
 * [lookedAt], but never from under a finger. As it is scrolled on, one that is up stays at its edge, over the others.
 * `seatrow.js` does the same on the page.
 */
@Composable
fun SeatRow(strip: Strip, lookedAt: LookedAt?, touches: Map<PileId, Touch>, name: Dp, middle: Dp, words: Dp, margin: Dp, modifier: Modifier, over: @Composable (SeatUi) -> Unit) {
    val scroll = rememberScrollState()

    BoxWithConstraints(modifier) {
        val room = strip.room(maxWidth)
        val fit = strip.fit(maxWidth, maxHeight - words, name, middle)
        val places = with(LocalDensity.current) { SeatPlaces((margin - Gap).roundToPx(), (room + Gap * 2).roundToPx(), constraints.maxWidth + margin.roundToPx() * 2) }

        Following(scroll, strip, lookedAt?.seat, touches.keys.mapNotNull { it.seat }.toSet(), places)
        Row(Modifier.testTag(FAR_SEATS_TAG).reaching(margin).fadingEdges(scroll, Orientation.Horizontal, deep = margin - Gap).horizontalScroll(scroll).padding(margin - Gap)) {
            strip.groups.forEachIndexed { index, group ->
                val seat = checkNotNull(group.seat)
                val isUp = lookedAt?.isUp == true && lookedAt.seat == seat.seat

                Column(Modifier.pinned { if (isUp) places.past(index, scroll.value) else 0 }.width(room + Gap * 2).padding(Gap), Arrangement.spacedBy(Gap), Alignment.CenterHorizontally) {
                    over(seat)
                    Piles(strip, group, fit, room, touches)
                }
            }
        }
    }
}

/** Scrolls to the one of [strip]'s seats [lookedAt] as that changes, or as that is the near seat, to the only one [touched] by its move, or whoever is next. */
@Composable
private fun Following(scroll: ScrollState, strip: Strip, lookedAt: Seat?, touched: Set<Seat>, places: SeatPlaces) {
    val around = remember { TurnAround() }
    val seats = strip.groups.mapNotNull { it.seat?.seat }
    val only = if (lookedAt in seats) null else seats.singleOrNull { it in touched }

    Following(scroll, lookedAt, only, places) { lookedAt?.let { places.scrollTo(around.toSee(it, only, strip.groups)) } }
}

/** Scrolls to the [goal], if any, as what that is [about] changes, but never from under a finger. */
@Composable
fun Following(scroll: ScrollState, vararg about: Any?, goal: () -> Int?) {
    val isDragged by scroll.interactionSource.collectIsDraggedAsState()
    var isHeld by remember { mutableStateOf(false) }

    LaunchedEffect(isDragged) {
        if (isDragged) {
            isHeld = true
        } else {
            delay(LEFT_ALONE_MILLIS)
            isHeld = false
        }
    }
    LaunchedEffect(*about) {
        val to = goal() ?: return@LaunchedEffect

        snapshotFlow { isHeld }.first { !it }
        val going = launch {
            // By steps of its own, as a touch does nothing but stop a scroll in progress
            animate(scroll.value.toFloat(), to.toFloat(), animationSpec = tween(FOLLOW_MILLIS)) { at, _ -> scroll.dispatchRawDelta(at - scroll.value) }
        }
        snapshotFlow { isHeld }.first { it }
        going.cancel()
    }
}

/** Which seat of a row there is to see as the turn goes around, which it does onward unless it was last seen to go back. */
class TurnAround {
    private var last: Int? = null
    private var isBack = false

    /** The place of [seat] among the [groups], or if it has none there, of the [only] one that its move is about, or else of the next past it with anything left in front of them. */
    fun toSee(seat: Seat, only: Seat?, groups: List<Group>): Int {
        fun place(of: Seat?) = groups.indexOfFirst { it.seat?.seat == of }.takeIf { it >= 0 }
        fun isIn(group: Group) = group.spots.any { it.pile.pieces.isNotEmpty() }

        val place = place(seat)
        last?.let { if (place != null && place != it) isBack = place < it }
        last = place

        return place ?: place(only) ?: (if (isBack) groups.indexOfLast(::isIn) else groups.indexOfFirst(::isIn)).coerceAtLeast(0)
    }
}

/** Where the seats of a row are, the [first] so far in and each so [wide], as it is seen through a [window]. One is held as far from its edges. */
data class SeatPlaces(private val first: Int, private val wide: Int, private val window: Int) {
    private fun start(index: Int) = first + index * wide

    /** How far it is scrolled with that seat in the middle of it, if it goes so far. */
    fun scrollTo(index: Int): Int = (start(index) + (wide - window) / 2).coerceAtLeast(0)

    /** Which of [count] seats are in it, with one more on either side. */
    fun inView(scrolled: Int, count: Int): IntRange = maxOf((scrolled - first) / wide - 1, 0)..minOf((scrolled - first + window) / wide + 1, count - 1)

    /** How far that seat is moved to stay in it. */
    fun past(index: Int, scrolled: Int): Int = (start(index) - scrolled).let { it.coerceIn(first, window - wide - first) - it }
}

/** Moved by so much, over all it then lies on, where it is not in its place. */
@Composable
private fun Modifier.pinned(by: () -> Int): Modifier {
    val isPast by remember(by) { derivedStateOf { by() != 0 } }
    // Even by nothing, as one that has its offset taken away stays where that last had it
    val moved = zIndex(if (isPast) 1f else 0f).offset { IntOffset(by(), 0) }

    // Or a touch between its cards would go through to those under it
    return if (!isPast) moved else moved.pointerInput(Unit) {}.dropShadow(PinShape, Shadow(radius = 10.dp, spread = 2.dp, color = Color.Black, alpha = 0.5f)).background(MaterialTheme.colorScheme.surfaceVariant, PinShape).border(1.dp, Inlay, PinShape)
}

/** With so much more [around] it, which takes no room. */
internal fun Modifier.reaching(around: Dp) = layout { measurable, constraints ->
    val past = around.roundToPx()
    val placed = measurable.measure(constraints.offset(past * 2, past * 2))

    layout(placed.width - past * 2, placed.height - past * 2) { placed.place(-past, -past) }
}
