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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.DpSize
import com.sqftware.gamenight.table.PileId
import kotlinx.coroutines.delay

/** How long a piece stays where it was dropped for the host to say that it may lie there. */
private const val DROPPED_MILLIS = 1_000L

/** The piece being dragged, if one is: the top one of [pile], so far [by] now. */
class Drag {
    var pile: PileId? by mutableStateOf(null)
    var by: Offset by mutableStateOf(Offset.Zero)
    var isDropped: Boolean by mutableStateOf(false)

    fun putBack() {
        pile = null
        by = Offset.Zero
        isDropped = false
    }
}

/** Lets a piece be dragged as well as touched: it is picked as it is dragged off, and goes where it is dropped, if it can. */
@Composable
fun Modifier.dragging(drag: Drag, board: Board, cell: DpSize, touches: Map<PileId, Touch>): Modifier {
    val now by rememberUpdatedState(touches)

    LaunchedEffect(drag.isDropped) {
        if (drag.isDropped) {
            delay(DROPPED_MILLIS)
            drag.putBack()
        }
    }

    return pointerInput(drag, cell) {
        fun under(at: Offset) = board.at((at.x / cell.width.toPx()).toInt(), (at.y / cell.height.toPx()).toInt())

        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val pile = under(down.position) ?: return@awaitEachGesture
            val top = pile.pieces.lastIndex
            fun touch() = (now[pile.id] as? Touch.Pieces)?.takeIf { it.offer.canTouch(pile.id, top) }

            // Until it can be, it may still be too soon
            var last = awaitTouchSlopOrCancellation(down.id) { change, _ -> if (touch() != null) change.consume() } ?: return@awaitEachGesture
            val picked = touch()?.takeUnless { it.offer.isPicked(pile.id, top) }
            picked?.onTouch?.invoke(top)
            drag.putBack()
            drag.pile = pile.id
            drag.by = last.position - down.position

            val isDropped = drag(last.id) { change ->
                drag.by += change.positionChange()
                last = change
                change.consume()
            }
            val on = if (isDropped) under(last.position) else null
            val to = now[on?.id] as? Touch.Whole

            if (to == null) {
                drag.putBack()
                // Dropped where it was, it was only touched
                if (picked != null && on != pile) touch()?.onTouch?.invoke(top)
            } else {
                drag.isDropped = true
                to.onTouch()
            }
        }
    }
}
