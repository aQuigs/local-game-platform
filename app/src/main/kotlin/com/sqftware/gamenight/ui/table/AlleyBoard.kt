package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Alley
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Move.Flick
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.pictured
import com.sqftware.gamenight.ui.pieces.put
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

// All as in the page's alley.js, in millimeters across from the rib, along from the near wall and up from the floor of the alleys

/** How far down the board is seen from, as in tools/rebound.html, which draws its pictures. */
private val Pitch = Tilt(55)

/** What alley.webp shows, as seen, and the side of a picture of alleyparts.webp, which is put at its middle. */
private val Picture = Rect(-150f, -737f, 150f, 66f)
private const val CELL = 36f

/** How high the middle of a puck is over what it lies on, how far down the pit's floor and the table are, and where those in hand lie on the table, the first at the right. */
private const val MIDDLE = 5f
private const val SUNK = -8f
private const val TABLE = -15f
private const val HAND_X = 90f
private const val HAND_Y = -46f
private const val APART = 32f

/** How far out the slides are, along the tops of the walls, how high those are, and how round their edges. */
private const val SLIDE_X = 131.5f
private const val WALL = 18f
private const val ROUNDED = 1.2f

/**
 * The opening in the walls and plates around the alleys, as seen over their rounded tops. What lies on the floor is seen only through it, as a
 * puck in the pit against the near wall shows only over it, and nothing there is ever drawn on a wall.
 */
private val Within by lazy {
    val (half, back) = mm(Alley.WIDE) / 2 to mm(Alley.BACK)
    val corners = listOf(Offset(-half, 0f), Offset(half, 0f), Offset(half, back), Offset(0f, back + half), Offset(-half, back))
    outline(corners.map { Pitch.seen(Aloft(it.x, it.y, WALL)) - Offset(0f, ROUNDED) })
}

/** The pictures of alleyparts.webp: a puck of each dye, then the slide on each wall. */
private val Dyes = listOf(Dye.RED, Dye.BLUE)

/** How long a puck let go is shown where it was until its host shows it pushed, as one it refuses never is, in milliseconds. */
private const val AHEAD = 1000L

private fun mm(meters: Double) = (meters * 1000).toFloat()

private val Foul = mm(Alley.FOUL)

/** Where the middle of a puck held keeps to across the right alley and along it short of the foul line, which is where a push may start. */
private val Across = mm(Alley.letGo(0).x)..mm(Alley.letGo(Move.Shoot.ALONG - 1).x)
private val Behind = mm(Alley.PUCK)..Foul

private val boards = PictureSheet(R.drawable.alley)
private val parts = PictureSheet(R.drawable.alleyparts, columns = 4)

internal val AlleyBoard = Whole(Picture.height / Picture.width) { pile, ui, touches, modifier -> Pushed(pile, ui, touches, modifier) }

/** Where a point of the floor is drawn, in widths of the board from its corner. */
internal fun alleyAt(x: Float, y: Float) = (Pitch.seen(Aloft(x, y, 0f)) - Picture.topLeft) / Picture.width

/** Whether [at] is on the right alley short of the foul line, where a finger picks up a puck. */
private fun isBehindFoul(at: Offset) = at.x > mm(Alley.RIB) && at.x < mm(Alley.WIDE / 2) && at.y > 0 && at.y < Foul

/** Where a finger at [at] holds a puck: inside the right alley, and short of the foul line. */
private fun holding(at: Offset) = Offset(at.x.coerceIn(Across), at.y.coerceIn(Behind))

/** How far along the foul line a puck let go so far [across] starts, and how far short of it one let go so far [along], as [Alley.letGo] has them. */
private fun along(across: Float) = thousandths(across - Across.start, Across.endInclusive - Across.start)

private fun behind(along: Float) = thousandths(Behind.endInclusive - along, Behind.endInclusive - Behind.start)

private fun thousandths(part: Float, whole: Float) = (part / whole * (Move.Shoot.ALONG - 1)).roundToInt().coerceIn(0, Move.Shoot.ALONG - 1)

/** A puck held [at] a place on the floor, or let go there on the board as it was then, [letGoOn], and shown there until its host has it pushed. */
private data class HeldPuck(val at: Offset, val letGoOn: Alley? = null)

private fun between(from: Alley, to: Alley, by: Float): Alley {
    // One pushed, or all taken up for the next round, is there at once
    if (from.pucks.size != to.pucks.size) return to

    return to.copy(pucks = from.pucks.zip(to.pucks) { was, now -> now.copy(x = lerp(was.x, now.x, by), y = lerp(was.y, now.y, by)) })
}

/**
 * The board as the newest snapshot has it. While a seat here may push, a finger that comes down on the right alley short of the foul line
 * picks up its next puck, which follows it there, and lets go of it to push it the way and as fast as it went, from where it is across the
 * alley, unless the finger reached the foul line first, which puts the puck back, as a foul.
 */
@Composable
private fun Pushed(table: PileView, ui: TableUi, touches: Touches, modifier: Modifier) {
    val pile = table.latest(ui.newest)
    val alley = pile.pieces.firstOrNull() as? Alley ?: return
    val (seat, push) = touches.offers.firstNotNullOfOrNull { (seat, offer) -> offer.shoot?.takeIf(offer::isLive)?.let { seat to it } } ?: (null to null)
    var held by remember { mutableStateOf<HeldPuck?>(null) }
    val shown = held?.takeIf { it.letGoOn == null || it.letGoOn == alley }
    val canPick by rememberUpdatedState(push != null && shown == null && alley.inHand.isNotEmpty())
    val onPush by rememberUpdatedState { at: Offset, speed: Offset ->
        val fast = (speed.getDistance() / Picture.width * 1000).roundToInt().coerceAtMost(Flick.FASTEST)
        val made = push?.let { offered -> offered.copy(toward = Move.Shoot.toward(atan2(speed.x, speed.y).toDouble()), fast = fast, from = along(at.x), behind = offered.behind?.let { behind(at.y) }).takeIf(offered::covers) }

        held = made?.let { HeldPuck(at, alley) }
        made?.let { touches.onMove(checkNotNull(seat), it) }
    }
    LaunchedEffect(held?.letGoOn) {
        val letGo = held?.takeIf { it.letGoOn != null } ?: return@LaunchedEffect
        delay(AHEAD)
        if (held === letGo) held = null
    }
    val now = gliding(alley, between = ::between)
    val sheet = parts.read(LocalResources.current)

    Box(
        modifier
            .testTag(pileTag(pile.id))
            .semantics { contentDescription = pile.label.shown() }
            .systemGestureExclusion()
            .pointerInput(Unit) {
                awaitEachGesture {
                    fun PointerInputChange.onFloor() = Pitch.onFloor(Picture.topLeft + position / size.width.toFloat() * Picture.width)

                    val down = awaitFirstDown()
                    if (!canPick || !isBehindFoul(down.onFloor())) return@awaitEachGesture

                    down.consume()
                    held = HeldPuck(holding(down.onFloor()))
                    val trail = mutableListOf(down.uptimeMillis to down.onFloor())
                    val isLifted = drag(down.id) { change ->
                        change.consume()
                        if (held == null) return@drag

                        trail += change.uptimeMillis to change.onFloor()
                        held = change.onFloor().takeIf { it.y < Foul }?.let { HeldPuck(holding(it)) }
                    }
                    val at = held?.at
                    if (!isLifted || at == null) {
                        held = null
                        return@awaitEachGesture
                    }

                    currentEvent.changes.firstOrNull { it.id == down.id }?.let { trail += it.uptimeMillis to it.onFloor() }
                    onPush(at, flicked(trail))
                }
            }
            .pictured(boards)
            // A layer of their own, so that the board is not drawn again as they move
            .graphicsLayer {}
            .drawBehind { inPicture(Picture) { pucks(now(), shown?.at, sheet) } },
    )
}

/** Each puck where it lies and the next in hand where it is [held] if it is, from the far end to the near and only through the opening [Within], then each slide on its wall and the rest of those in hand on the table in front. */
private fun DrawScope.pucks(alley: Alley, held: Offset?, sheet: ImageBitmap) {
    fun puck(x: Float, y: Float, under: Float, dye: Dye) = Aloft(x, y, under + MIDDLE) to Dyes.indexOf(dye)

    val lying = alley.pucks.map { puck(it.x / 10f, it.y / 10f, if (it.isInPit) SUNK else 0f, it.dye) }
    val lifted = held?.let { at -> alley.inHand.firstOrNull()?.let { puck(at.x, at.y, 0f, it) } }
    val hand = alley.inHand.mapIndexed { at, dye -> puck(HAND_X - APART * at, HAND_Y, TABLE, dye) }.drop(if (lifted != null) 1 else 0)
    val slides = alley.slides.mapIndexed { side, score ->
        Aloft((2 * side - 1) * SLIDE_X, Foul + minOf(score, Alley.MOST) * (mm(Alley.LONG) - Foul) / Alley.MOST, WALL) to Dyes.size + side
    }
    val inside = (lying + listOfNotNull(lifted)).sortedBy { Pitch.nearness(it.first) }

    fun putAll(all: List<Pair<Aloft, Int>>) {
        for ((at, cell) in all) put(parts, sheet, Rect(Pitch.seen(at), CELL / 2), cell)
    }
    clipPath(Within) { putAll(inside) }
    putAll(slides + hand)
}
