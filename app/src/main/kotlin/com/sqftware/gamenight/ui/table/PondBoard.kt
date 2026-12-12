package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Pond
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.ui.pieces.OrbSheet
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.pictured
import kotlinx.coroutines.delay

/** How long everything takes to get to where it is now, which is as long as until it is somewhere else. */
private const val GLIDE_MILLIS = 66

/** The longest a head is out before its host has said so. */
private const val AHEAD_MILLIS = 250L

/** The size of a board, from whose middle all that is on it is measured, as in the page's pond.js. */
private const val SIDE = 1000f
private const val MARBLE = 18f
private const val NOSE = 145f
private val Hippo = Size(200f, 280f)

private val boards = PictureSheet(R.drawable.pond)
private val hippos = PictureSheet(R.drawable.hippos, columns = 4, rows = 2)

internal val PondBoard = Whole(aspect = 1f) { pile, ui, touches, modifier ->
    Ponded(pile, ui.newest, ui.seats.firstOrNull { it.here }?.seat, touches.piles[pile.id] as? Touch.Whole, modifier)
}

/** A pond as [seat] sits at it, as the [newest] snapshot has it, all of which is touched to chomp, as the finger comes down. */
@Composable
private fun Ponded(table: PileView, newest: State<Snapshot?>?, seat: Seat?, touch: Touch.Whole?, modifier: Modifier) {
    val pile = newest?.value?.view?.piles?.firstOrNull { it.id == table.id } ?: table
    val pond = pile.pieces.firstOrNull() as? Pond ?: return
    val side = maxOf(pond.heads.indexOfFirst { it.seat == seat }, 0)
    val own = pond.heads.getOrNull(side)
    var isAhead by remember(own) { mutableStateOf(false) }
    val onChomp by rememberUpdatedState {
        // Nothing comes of one while its head is on its way out, so none is sent to everyone
        if (touch != null && own?.isUp != true) {
            isAhead = own?.reach == 0
            touch.onTouch()
        }
    }
    LaunchedEffect(isAhead) {
        delay(AHEAD_MILLIS)
        isAhead = false
    }

    @Composable
    fun gliding(x: Float, y: Float) = animateOffsetAsState(Offset(x, y), tween(GLIDE_MILLIS, easing = LinearEasing), label = "in pond")

    val marbles = pond.marbles.map { (if (it.isGold) Dye.YELLOW else Dye.WHITE) to gliding(it.x.toFloat(), it.y.toFloat()) }
    val heads = pond.heads.mapIndexed { at, head -> (if (at == side && isAhead) Pond.Head(seat, reach = 50, isUp = true) else head).run { gliding(NOSE - reach, if (isUp) 1.15f else 1f) } }
    val (hippo, orb) = listOf(hippos, OrbSheet).map { it.read(LocalResources.current) }

    Box(
        modifier
            .testTag(pileTag(pile.id))
            .semantics { contentDescription = pile.label.shown() }
            .systemGestureExclusion()
            .pointerInput(Unit) { awaitPointerEventScope { while (true) if (awaitPointerEvent().changes.any { it.changedToDown() }) onChomp() } }
            .rotate(-90f * side)
            .pictured(boards)
            // A layer of their own, so that the board is not drawn again as they move
            .graphicsLayer {}
            .drawBehind {
                withTransform({
                    scale(size.width / SIDE, size.width / SIDE, Offset.Zero)
                    translate(SIDE / 2, SIDE / 2)
                }) {
                    for ((dye, at) in marbles) put(OrbSheet, orb, Rect(at.value, MARBLE), dye.ordinal, row = 1)
                    heads.forEachIndexed { at, head ->
                        val (nose, larger) = head.value
                        // Of which the first is at the top
                        val column = (at + 2) % 4

                        rotate(90f * at, Offset.Zero) {
                            scale(larger, Offset(0f, nose)) { put(hippos, hippo, Rect(Offset(-Hippo.width / 2, nose - 10), Hippo), column, row = 0) }
                            put(hippos, hippo, Rect(Offset(-Hippo.width / 2, 283f), Hippo), column, row = 1)
                        }
                    }
                }
            },
    )
}

private fun DrawScope.put(sheet: PictureSheet, image: ImageBitmap, at: Rect, column: Int, row: Int) =
    inset(at.left, at.top, size.width - at.right, size.height - at.bottom) { with(sheet) { draw(image, column, row) } }
