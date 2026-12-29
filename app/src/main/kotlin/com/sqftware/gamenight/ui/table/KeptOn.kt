package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.ui.now

/** How far a finger may roll off what it is kept on, as in the page's kept.js. */
private val Slack = 24.dp

/**
 * Where a finger is kept on a [pile] of a board, once whoever plays here has been offered to put one there or to let go. The other fingers go on playing meanwhile.
 */
@Composable
internal fun KeptOn(pile: PileId, touches: Touches, modifier: Modifier) {
    val (seat, offered) = touches.offers.firstNotNullOfOrNull { (seat, offer) -> offer.spots.filter { it.pile == pile }.ifEmpty { null }?.let { seat to it } } ?: (null to emptyList())
    val live = offered.filter { touches.offers.getValue(checkNotNull(seat)).isLive(it) }

    // Still there while a line is down or a game paused, for a finger that never left its place
    var ours by remember { mutableStateOf<FingerKept?>(null) }
    val kept = ours ?: FingerKept(pile, offered.firstOrNull()?.spot ?: return).also { ours = it }
    var due by remember { mutableStateOf<Long?>(null) }
    val settle by rememberUpdatedState {
        kept.move(isDown = offered.none { it.isDown }, live, now(), isHolding = seat == null)?.let { touches.onMove(checkNotNull(seat), it) }
        due = kept.due
    }
    LaunchedEffect(offered, live) { settle() }
    // Read only then, since it is another with each drawing, which would draw this again
    OnceDue(due) { settle() }
    val placed = remember { arrayOfNulls<LayoutCoordinates>(1) }

    Box(
        modifier.systemGestureExclusion().onPlaced { placed[0] = it }.pointerInput(kept) {
            awaitPointerEventScope {
                // Where it lay as the finger came down, since the board may move under one that does not
                var lay = Rect.Zero

                while (true) {
                    for (change in awaitPointerEvent().changes) {
                        val id = change.id.value
                        val here = checkNotNull(placed[0])

                        when {
                            change.changedToDown() -> {
                                lay = Rect(here.positionInRoot(), size.toSize()).inflate(Slack.toPx())
                                kept.down(id, isOn = true)
                            }
                            // The system takes it with that already heard
                            !change.pressed -> kept.letGo(id, isTaken = change.isConsumed)
                            here.localToRoot(change.position) !in lay -> kept.letGo(id)
                        }
                        change.consume()
                    }
                    settle()
                }
            }
        },
    )
}
