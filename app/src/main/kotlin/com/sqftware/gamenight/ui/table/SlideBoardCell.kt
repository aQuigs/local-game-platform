package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.SlideBoard
import com.sqftware.gamenight.table.Timer
import com.sqftware.gamenight.ui.pieces.LocalInLesson
import com.sqftware.gamenight.ui.pieces.SlideBoardFace
import com.sqftware.gamenight.ui.pieces.squareAt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * A board of slides whose light runs by the table's [timer]. A finger that comes down anywhere on it then stops it, as it was last drawn, and one
 * that comes down on a square of another picks that, where the light may go there. A game that is only watched has no timer, so there the light runs
 * from when it is first seen to.
 */
@Composable
internal fun SlideBoardCell(pile: PileView, touches: Touches, timer: Timer?, modifier: Modifier) {
    val board = pile.pieces.single() as SlideBoard
    val presses = touches.offers.flatMap { (seat, offer) -> offer.presses.filter { it.pile == pile.id }.map { Triple(seat, offer, it) } }
    val isStill = LocalInLesson.current
    val runs = timer ?: remember(board.isRunning, isStill) { SlideBoard.LONGEST.milliseconds.takeUnless { isStill }?.let { Timer(it, TimeSource.Monotonic.markNow() + it) } }
    val after by runs.running(board.isRunning)

    fun press(button: Int) = presses.firstOrNull { (_, offer, press) -> press.button == button && offer.isLive(press) }?.let { (seat, _, press) -> touches.onMove(seat, press.copy(after = if (board.isRunning) after else 0)) }
    val down by rememberUpdatedState { at: Offset -> press(if (board.isRunning) STOP else squareAt(at)?.plus(1) ?: STOP) }

    SlideBoardFace(
        board,
        { board.after ?: after },
        hasButton = board.isRunning && presses.isNotEmpty(),
        modifier
            .testTag(pileTag(pile.id))
            .semantics {
                contentDescription = pile.label.shown()
                presses.singleOrNull()?.let { (_, _, press) -> onClick { press(press.button) != null } }
                if (presses.size > 1) customActions = presses.map { (_, _, press) -> CustomAccessibilityAction("${press.button}") { press(press.button) != null } }
            }
            .onEachDown { down(it) },
    )
}

/** The button of a [Move.Press] that stops the light. Those after it are for the squares. */
private const val STOP = 0

/** How much of this is gone, in milliseconds, at each frame while the light [isRunning]. It is no animation, so it goes on even where those are off. */
@Composable
private fun Timer?.running(isRunning: Boolean): State<Int> = key(this) {
    fun now() = this?.gone?.inWholeMilliseconds?.toInt() ?: 0

    produceState(now(), isRunning) {
        while (isRunning && value < SlideBoard.LONGEST) value = withInfiniteAnimationFrameMillis { now() }
    }
}
