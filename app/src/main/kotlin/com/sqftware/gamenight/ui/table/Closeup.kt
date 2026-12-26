package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.round
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.ui.LocalPopUps
import com.sqftware.gamenight.ui.OnceTip
import com.sqftware.gamenight.ui.pieces.SIDE_FROM
import com.sqftware.gamenight.ui.pieces.look
import kotlin.math.abs

/** How much of the table a piece takes up at most. */
private const val WIDE = 0.92f
private const val HIGH = 0.7f

/** How many times its size a board is, and how far over a finger that hides it what it is on is shown. */
private const val ZOOM = 2.5f
private val Above = 80.dp

private val Behind = Color.Black.copy(alpha = 0.67f)

const val CLOSEUP_TAG = "closeup"

private const val HOLD_TIP = "tip.hold"

/** What a finger is held on, to see it large: the [piece] that lies there, or a printed board about that point [on] it, unless that is a card. */
class Closeup {
    var piece: PiecePlace? by mutableStateOf(null)
    var on: Offset? by mutableStateOf(null)
}

/** The piece at this [place], if there is anything to see on it, which while seats race is only what has words to read, and a finger is not kept there for something else. */
private fun TableUi.faceAt(place: PiecePlace) = view[place]?.takeIf { it.isFaceSeen && (!isRace || it is ScannedCard) && moves.values.flatten().none { move -> move is Move.Touch && move.pile == place.pile } }

/** Whether a piece of this pile that lies as [lie] does is under [at]. The box of a triangle covers half of those beside it, and that of a hexagon their corners. */
private fun PileView.isUnder(at: Offset, lie: Lie): Boolean {
    val (x, y) = (at - lie.middle).run { abs(x) / lie.wide to y / lie.high }

    return at in lie && when ((place as? PilePlace.Cell)?.shade) {
        Shade.TRIANGLE_UP -> x * 2 <= 0.5f + y
        Shade.TRIANGLE_DOWN -> x * 2 <= 0.5f - y
        else -> !kind.look.isMeshed || abs(y) <= 0.5f - x * 2 * SIDE_FROM
    }
}

/** The piece that lies over any others [at] this point of the screen, as those of the one who is [up] do in a row that scrolls. */
private fun TableView.topmost(at: Offset, drawn: Drawn, hand: Spot?, up: Seat?): PiecePlace? {
    val piles = piles.sortedBy { it.place is PilePlace.Over }
    val under = drawn.cards.filter { (place, lie) -> piles.any { it.id == place.pile && it.isUnder(at, lie) } }.keys

    return under.maxWithOrNull(compareBy({ it.pile.seat == up }, { place -> piles.indexOfFirst { it.id == place.pile } }, { if (it.pile == hand?.pile?.id) hand.shown.indexOf(it.position) else it.position }))
}

/** The finger that went down last, whatever others are, as the one that a peek is held open with, once it has stayed where it is for as long as a long press takes. */
private suspend fun AwaitPointerEventScope.awaitHeld(): PointerInputChange {
    var down: PointerInputChange? = null
    var now = 0L

    while (true) {
        val event = down?.let { withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis - (now - it.uptimeMillis)) { awaitPointerEvent() } ?: return it } ?: awaitPointerEvent()

        now = event.changes.first().uptimeMillis
        down = event.changes.lastOrNull { it.changedToDownIgnoreConsumed() } ?: down?.takeIf { was ->
            event.changes.any { it.id == was.id && it.pressed && !it.isConsumed && (it.position - was.position).getDistance() < viewConfiguration.touchSlop }
        }
    }
}

/** Moves the [closeup] of a board with the finger that is [down], until that is let go or drags something. */
private suspend fun AwaitPointerEventScope.follow(down: PointerInputChange, closeup: Closeup) {
    while (true) {
        // Before what lies under it can take it for a touch
        val up = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: return
        if (up.changedToUp()) return up.consume()

        val moved = awaitPointerEvent().changes.first { it.id == down.id }
        if (moved.isConsumed) return
        if (closeup.on != null) closeup.on = moved.position
    }
}

/**
 * Lets a finger be held on a piece or a printed board for a [closeup] of it until it is let go, which then touches nothing. One that moves is a drag wherever it can be.
 * While seats race a touch may be slow, and nothing lies over the table but a card that is to be read before anyone can say what they do about it.
 */
@Composable
internal fun Modifier.lookingClosely(closeup: Closeup, ui: TableUi, plan: TablePlan, drawn: Drawn): Modifier {
    val table by rememberUpdatedState(ui)
    val planned by rememberUpdatedState(plan)
    fun board() = drawn.piles[purse(seat = null)]?.box?.translate(-drawn.corner)?.takeIf { planned.board?.printed != null && !table.isRace }

    return pointerInput(closeup) {
        awaitPointerEventScope {
            while (true) {
                val down = awaitHeld()
                val at = down.position

                val piece = table.view.topmost(at + drawn.corner, drawn, planned.hand, table.lookedAt?.takeIf { it.isUp }?.seat)?.takeIf { table.faceAt(it) != null }

                if (piece?.let(table.view::isCard) != true && board()?.contains(at) == true) closeup.on = at else closeup.piece = piece ?: continue

                try {
                    follow(down, closeup)
                } finally {
                    closeup.piece = null
                    closeup.on = null
                }
            }
        }
    }.drawWithContent {
        drawContent()

        val on = closeup.on ?: return@drawWithContent
        val board = board() ?: return@drawWithContent

        drawRect(Behind)
        translate(top = -Above.toPx()) {
            scale(ZOOM, on) { clipRect(board.left, board.top, board.right, board.bottom) { this@drawWithContent.drawContent() } }
        }
    }
}

private fun TableView.isCard(place: PiecePlace) = pile(place.pile)?.kind?.isCard == true

/**
 * Over the first piece that can be held for a closeup, one in the [hand] if there is any, the first time this phone has one to show, says that it can
 * be, once nothing pops up over it.
 */
@Composable
internal fun BoxScope.HoldTip(ui: TableUi, drawn: Drawn, hand: Spot?) {
    val ready = LocalPopUps.current?.currentSnackbarData == null
    // Where the piece was and whether it is a card, which stay as they were while the tip shows
    var held by remember { mutableStateOf<Pair<Rect, Boolean>?>(null) }

    LaunchedEffect(ui.view, ready) {
        if (held != null || !ready || ui.isRace) return@LaunchedEffect
        // Once the pieces are laid out where they are shown
        withFrameNanos {}

        val place = drawn.cards.keys.filter { ui.faceAt(it) != null }.minByOrNull { if (it.pile == hand?.pile?.id) 0 else 1 } ?: return@LaunchedEffect

        held = drawn.cards.getValue(place).box to ui.view.isCard(place)
    }

    held?.let { (box, isCard) ->
        val words = stringResource(if (isCard) R.string.tip_hold_card else R.string.tip_hold_piece)

        OnceTip(HOLD_TIP, words, over(box, drawn), ready) {}
    }
}

/** Where a tip lies over a [box] of the screen, on the table [drawn] there. */
@Composable
internal fun BoxScope.over(box: Rect, drawn: Drawn): Modifier {
    val size = with(LocalDensity.current) { box.size.toDpSize() }

    return Modifier.align(Alignment.TopStart).offset { box.translate(-drawn.corner).topLeft.round() }.size(size)
}

/** Draws the piece that is looked at, as it can be seen now, over the whole table. */
@Composable
internal fun PieceCloseup(closeup: Closeup, ui: TableUi) {
    val place = closeup.piece ?: return
    val piece = ui.faceAt(place) ?: return
    // One on its side is stood up to be read
    val pile = ui.view.piles.first { it.id == place.pile }.let { if (piece is ScannedCard && !piece.isWide) it.copy(kind = PieceKind.CARD) else it }

    BoxWithConstraints(Modifier.fillMaxSize().background(Behind).testTag(CLOSEUP_TAG), Alignment.Center) {
        pile.Face(piece, min(maxWidth * WIDE, maxHeight * HIGH / pile.kind.look.aspect), Modifier, speaks = false, dimmed = false, step = 0)
    }
}
