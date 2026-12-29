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

    /** How far apart several of them are held, in widths of one, or none as they lay. */
    var apart: Float? = 1f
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

    /** The nearest piece to there of those [wanted], of a ground that has any beside each other. */
    fun nearest(at: Offset, wanted: (PiecePlace) -> Boolean): PiecePlace? = null

    /** Where a piece [from] its place is dropped, having been dragged so far [by]. */
    fun pileAt(at: Offset, from: PiecePlace, by: Offset): PileId?

    /** Whether a finger that has gone so far [by] on [piece] drags it, rather than scrolls what that lies in. */
    fun isDraggedOff(piece: PiecePlace, by: Offset): Boolean = true

    /** How far apart several pieces of [pile] are held, in widths of one. */
    fun apart(pile: PileId): Float = 1f

    /** What a tap was on that slid from [start] to [end] and no farther, if that is not for the piece there. */
    fun slidOn(start: Offset, end: Offset): PileId? = null

    /** These positions of a pile, as they lie. */
    fun inOrder(pile: PileId, positions: Set<Int>): List<Int> = positions.sorted()

    /** Whether a piece can be moved about its own pile, whatever its player may do. */
    fun canArrange(piece: PiecePlace): Boolean = false

    /** Moves the pieces at [positions] of such a pile, of which the one at [held] was dragged so far [by]. */
    fun arrange(positions: List<Int>, held: Int, by: Offset) = Unit
}

/** What a finger takes hold of, whether that [isPicked] already, the positions that then go [with] it, and what a touch on it does. */
private class Grasp(val isPicked: Boolean, val with: Collection<Int>, val onTouch: () -> Unit)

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
    val premoves by rememberUpdatedState(LocalPremoves.current)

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

            fun grasp(): Grasp? {
                val from = drag.under ?: return null

                return when (val touch = now[from.pile]) {
                    is Touch.Whole -> if (touch.lifts.isEmpty()) null else Grasp(touch.lifted, touch.lifts, touch.onTouch)
                    is Touch.Pieces -> touch.offer.run {
                        val isPicked = isPicked(from.pile, from.position)

                        if (!canTouch(from.pile, from.position) || !canMove(from.pile, from.position) || premoves.holds(from)) null
                        else Grasp(isPicked, (if (isPicked) pick else touch(from.pile, from.position))?.positions.orEmpty()) { touch.onTouch(from.position) }
                    }
                    null -> null
                }
            }

            // Until it can be, it may still be too soon
            var last = awaitTouchSlopOrCancellation(down.id) { change, _ ->
                if ((canArrange || grasp() != null) && lies.isDraggedOff(drag.under ?: return@awaitTouchSlopOrCancellation, change.position - down.position)) change.consume()
            } ?: return@awaitEachGesture
            var isTouched = false
            var hasPicked = false
            fun off() = (last.position - down.position).getDistance()
            var farthest = off()

            fun pick() {
                val from = drag.under
                if (isTouched || from == null) return
                val grasp = grasp() ?: return now.unpick(canGoTo = from.pile)

                isTouched = true
                // Picked alone, rather than swapped at once with what is picked: where it is dropped says what it swaps with
                if ((now[from.pile] as? Touch.Pieces)?.offer?.swap(from.pile, from.position) != null) now.unpick()
                hasPicked = !grasp.isPicked
                drag.apart = lies.apart(from.pile).takeIf { now[from.pile] is Touch.Pieces }
                drag.positions = lies.inOrder(from.pile, setOf(from.position) + grasp.with)
                if (hasPicked) grasp.onTouch()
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
                    drag.over = drag.under?.let { lies.pileAt(last.position, it, drag.by) }?.takeIf { isTouched && now.takesPick(it) }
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
            // What else is picked is not what was dragged
            val to: (() -> Unit)? = when (val found = now[on].takeIf { isTouched }) {
                is Touch.Whole -> found.onTouch.takeIf { found.takesPick }
                is Touch.Pieces -> {
                    fun swaps(piece: PiecePlace) = piece.pile == on && found.offer.swap(piece.pile, piece.position) != null

                    // Between two, it is for the nearest, but for a slip
                    val onto = listOf(end + lies.lift, end).firstNotNullOfOrNull { at -> lies.pieceAt(at)?.takeIf { it.pile == on } } ?: if (hasSlid) null else lies.nearest(end + lies.lift, ::swaps)
                    onto?.takeIf(::swaps)?.let { { found.onTouch(it.position) } }
                }
                null -> null
            }

            if (to == null) {
                val isHome = on == from.pile
                val offer = (now[from.pile] as? Touch.Pieces)?.offer
                val plays = offer?.playing(from.pile, from.position) != null
                if (canArrange && isHome) lies.arrange(drag.positions, from.position, by)
                // Only what is still picked, as others may have come or gone since
                if (hasPicked && (if (isHome) canArrange || plays && !hasSlid else offer?.isPending != true)) grasp()?.takeIf { it.isPicked }?.onTouch?.invoke()
                drag.putBack()
                // A slip does what the tap would have, which plays nothing that is still dragged
                if (isTouched && isHome && hasSlid && !canArrange && (plays || !hasPicked)) grasp()?.onTouch?.invoke()
            } else {
                drag.isDropped = true
                to()
            }
        }
    }
}
