package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** How long a piece stays where it was dropped for the host to say that it may lie there. */
private const val DROPPED_MILLIS = 1_000L

/** The pieces being dragged, if any are: those at [positions] in [pile], of which that [held] is under the finger, so far [by] now. */
class Drag {
    /** The piece that a finger came down on, wherever that lies by now, or none once it has gone. */
    var under: PiecePlace? = null
    var pile: PileId? by mutableStateOf(null)
        private set
    var held: Int = 0
        private set
    var positions: List<Int> by mutableStateOf(emptyList())
    var by: Offset by mutableStateOf(Offset.Zero)
    var isDropped: Boolean by mutableStateOf(false)

    /** Where they would go if they were dropped now. */
    var over: PileId? by mutableStateOf(null)

    fun holds(place: PiecePlace) = place.pile == pile && place.position in positions

    fun pickUp(piece: PiecePlace?) {
        pile = piece?.pile
        held = piece?.position ?: 0
        positions = listOfNotNull(piece?.position)
        by = Offset.Zero
        isDropped = false
        over = null
    }

    fun putBack() = pickUp(null)

    /** Goes on with the same pieces of [pile] as others come and go from it, each of which lies [now] at another position, or nowhere. */
    fun follow(pile: PileId, now: (position: Int) -> Int?) {
        under = under?.let { if (it.pile == pile) now(it.position)?.let { at -> PiecePlace(pile, at) } else it }
        if (this.pile != pile) return

        held = now(held) ?: return putBack()
        positions = positions.mapNotNull(now)
    }
}

/** Where pieces lie that can be dragged. */
interface DragGround {
    /** How far from the finger a piece is held, for it to be seen. */
    val lift: Offset get() = Offset.Zero

    fun pieceAt(at: Offset): PiecePlace?

    /** Where a piece [from] its place is dropped, having been dragged so far [by]. */
    fun pileAt(at: Offset, from: PiecePlace, by: Offset): PileId?

    /** What a tap was on that slid from [start] to [end] and no farther, if that is not for the piece there. */
    fun slidOn(start: Offset, end: Offset): PileId? = null

    /** These positions of a pile, as they lie. */
    fun inOrder(pile: PileId, positions: Set<Int>): List<Int> = positions.sorted()

    /** Whether a piece can be moved about its own pile, whatever its player may do. */
    fun canArrange(piece: PiecePlace): Boolean = false

    /** Moves the pieces at [positions] of such a pile, of which the one at [held] was dragged so far [by]. */
    fun arrange(positions: List<Int>, held: Int, by: Offset) = Unit
}

/** What is picked from any of these. */
private val Map<PileId, Touch>.pick get() = values.firstNotNullOfOrNull { (it as? Touch.Pieces)?.offer?.pick }

/** Lets go of what is picked, piece by piece, or where [canGoTo] is given, only if it can go to that pile, which keeps those there from being picked. */
private fun Map<PileId, Touch>.unpick(canGoTo: PileId? = null) {
    val pick = pick?.takeIf { canGoTo == null || this[canGoTo] is Touch.Whole } ?: return

    (this[pick.from] as? Touch.Pieces)?.onTouch?.invoke(pick.positions.first())
}

/** Has whatever follows strays on the table [drawn] here follow a finger that nothing on it has taken. */
internal fun Modifier.followingStrays(drawn: Drawn) = pointerInput(drawn) {
    awaitEachGesture {
        val down = awaitFirstDown()
        drawn.onStray?.let { follow -> follow(down) }
    }
}

/** Lets a piece that lies on [ground] be dragged as well as touched: it is picked as it is dragged off, and goes where it is dropped, if it can. */
@Composable
fun Modifier.dragging(drag: Drag, ground: DragGround, touches: Map<PileId, Touch>): Modifier {
    val lies by rememberUpdatedState(ground)
    val now by rememberUpdatedState(touches)

    // Not read as the table is drawn, which would be drawn anew for it
    LaunchedEffect(drag) {
        snapshotFlow { drag.isDropped }.collectLatest { isDropped ->
            if (isDropped) {
                delay(DROPPED_MILLIS)
                drag.putBack()
            }
        }
    }

    // What is refused goes back at once, though nothing on the table has changed
    val isPicked = touches.pick != null
    LaunchedEffect(drag, isPicked) { if (drag.isDropped && !isPicked) drag.putBack() }

    return pointerInput(drag) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            drag.under = lies.pieceAt(down.position)
            val canArrange = lies.canArrange(drag.under ?: return@awaitEachGesture)
            fun touch() = drag.under?.let { from -> (now[from.pile] as? Touch.Pieces)?.takeIf { it.offer.canTouch(from.pile, from.position) } }

            // Until it can be, it may still be too soon
            var last = awaitTouchSlopOrCancellation(down.id) { change, _ -> if (canArrange || touch() != null) change.consume() } ?: return@awaitEachGesture
            var isTouched = false
            var hasPicked = false
            fun off() = (last.position - down.position).getDistance()
            var farthest = off()

            fun pick() {
                val from = drag.under
                if (isTouched || from == null) return
                val touch = touch() ?: return now.unpick(canGoTo = from.pile)

                isTouched = true
                // Picked alone, rather than swapped at once with what is picked: where it is dropped says what it swaps with
                if (touch.offer.swap(from.pile, from.position) != null) now.unpick()
                hasPicked = !touch.offer.isPicked(from.pile, from.position)
                drag.positions = lies.inOrder(from.pile, setOf(from.position) + (if (hasPicked) touch.offer.touch(from.pile, from.position) else touch.offer.pick)?.positions.orEmpty())
                if (hasPicked) touch.onTouch(from.position)
            }

            drag.pickUp(drag.under ?: return@awaitEachGesture)
            drag.by = last.position - down.position + lies.lift
            pick()

            val isDropped = try {
                drag(last.id) { change ->
                    pick()
                    drag.by += change.positionChange()
                    last = change
                    farthest = maxOf(farthest, off())
                    drag.over = drag.under?.let { lies.pileAt(last.position, it, drag.by) }?.takeIf { isTouched && (now[it] as? Touch.Whole)?.takesPick == true }
                    change.consume()
                }
            } catch (cancelled: CancellationException) {
                drag.putBack()
                throw cancelled
            }
            val from = drag.under ?: return@awaitEachGesture
            // Where a finger is lifted may be well past where it was last seen to move
            val end = currentEvent.changes.firstOrNull { it.id == last.id }?.position ?: last.position
            val hasSlid = farthest < viewConfiguration.minimumTouchTargetSize.width.toPx() / 2
            val by = drag.by + end - last.position
            val on = if (isDropped) lies.slidOn(down.position, end).takeIf { hasSlid } ?: lies.pileAt(end, from, by) else null
            val onto = lies.pieceAt(end)?.takeIf { it.pile == on }?.position
            // What else is picked is not what was dragged
            val to: (() -> Unit)? = when (val found = now[on].takeIf { isTouched }) {
                is Touch.Whole -> found.onTouch.takeIf { found.takesPick }
                is Touch.Pieces if on != null && onto != null && found.offer.swap(on, onto) != null -> { { found.onTouch(onto) } }
                else -> null
            }

            if (to == null) {
                if (canArrange && on == from.pile) lies.arrange(drag.positions, from.position, by)
                // Dropped where it was, it was only touched
                if (hasPicked && (canArrange || on != from.pile)) touch()?.onTouch?.invoke(from.position)
                drag.putBack()
            } else {
                drag.isDropped = true
                to()
            }
        }
    }
}
