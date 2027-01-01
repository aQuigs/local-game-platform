package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.table.Outline
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.ui.pieces.pictured

/** What all that cannot be touched is dimmed with, and what can be is washed in, or where a piece is about to be dropped, with a line of light along its edge. As in `style.css`. */
private val Dim = Color(0x5706140D)
private val Wash = Color(0x26FFD54A)
private val Aim = Color(0x66FFD54A)
private val Edge = Color(0xFFFFE9A8)
private val Behind = Color(0xB306140D)

/** The [spaces] of a board, with their outlines as it lies, on one of this [size]. */
internal class Outlines(private val spaces: Map<PileId, Outline>, private val size: Size) {
    private val scale = size.width / 1_000
    private val top = size.height - size.width

    /** How far a point of the board is from one of them. */
    fun far(space: PileId, at: Offset): Float? = spaces[space]?.run { far(at.x / scale, (at.y - top) / scale) * scale }

    fun around(some: Collection<PileId>): Path = Path().apply {
        for (outline in some.mapNotNull(spaces::get)) {
            outline.corners.forEachIndexed { index, (x, y) -> (x * scale to y * scale + top).let { (across, down) -> if (index == 0) moveTo(across, down) else lineTo(across, down) } }
            close()
        }
    }
}

/** The [print] of a board, [turned] so many of its sides, with those of its spaces that are [lit], those that the last move [moved] a piece from or to, and the one that a piece is [aimed] at. The line around each is so wide. */
@Composable
internal fun LitPrint(print: PrintedBoard, turned: Int, outlines: Outlines, lit: List<PileId>, moved: List<PileId>, aimed: () -> PileId?, line: Dp) {
    val around = remember(outlines, lit) { outlines.around(lit) }
    val last = remember(outlines, moved) { outlines.around(moved) }
    val tint = Moved.copy(alpha = 0.6f)

    Box(
        Modifier.fillMaxSize().drawWithContent {
            if (lit.isEmpty()) {
                drawContent()
                return@drawWithContent drawPath(last, tint)
            }

            drawContext.canvas.withSaveLayer(size.toRect(), Paint()) {
                drawContent()
                drawPath(last, tint)
                clipPath(around, ClipOp.Difference) { drawRect(Dim, blendMode = BlendMode.SrcAtop) }
            }
            drawPath(around, Wash)
            aimed()?.let { drawPath(outlines.around(listOf(it)), Aim) }
            drawPath(around, Edge, style = Stroke(line.toPx(), join = StrokeJoin.Round))
        },
    ) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                rotationZ = turned * 360f / print.sides
                transformOrigin = TransformOrigin(0.5f, 1 - size.width / size.height / 2)
            }.pictured(print, emptySet()),
        )
    }
}

/** Those of its spaces that are [lit] over what lies on them, each in a wider line of light with a dark one behind it, to be told from any piece. */
@Composable
internal fun LitOver(outlines: Outlines, lit: List<PileId>, line: Dp) {
    val around = remember(outlines, lit) { outlines.around(lit) }

    if (lit.isEmpty()) return
    Box(
        Modifier.fillMaxSize().drawBehind {
            drawPath(around, Aim)
            for ((color, wide) in listOf(Behind to 4, Edge to 2)) drawPath(around, color, style = Stroke(line.toPx() * wide, join = StrokeJoin.Round))
        },
    )
}

/** Has a tap do what there is [touchedAt] that place, ahead of all that stands there. */
@Composable
internal fun Modifier.tapped(touchedAt: (Offset) -> Pair<PileId, () -> Unit>?): Modifier {
    val touched by rememberUpdatedState(touchedAt)

    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial).position
            val (space) = touched(down) ?: return@awaitEachGesture
            val up = waitForUpOrCancellation(PointerEventPass.Initial) ?: return@awaitEachGesture

            touched(up.position)?.takeIf { (on) -> on == space }?.let { (_, touch) ->
                up.consume()
                touch()
            }
        }
    }
}
