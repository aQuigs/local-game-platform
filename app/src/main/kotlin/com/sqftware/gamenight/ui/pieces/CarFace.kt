package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Arrow
import com.sqftware.gamenight.table.Car
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Spinner

/** Cars by their color, and then the heads of pegs in the order of [Rider][com.sqftware.gamenight.table.Rider]. */
private val colors = listOf(Dye.RED, Dye.BLUE, Dye.WHITE, Dye.GREEN, Dye.YELLOW, Dye.ORANGE)
private val sheet = PictureSheet(R.drawable.cars, columns = colors.size + 2)

/** Where the holes in its roof are, for the width of its picture, with the driver's first, and how large the head of a peg is. */
private val holes = listOf(0.51f, 0.667f, 0.813f).flatMap { down -> listOf(0.408f, 0.585f).map { Offset(it, down) } }
private const val HEAD = 0.17f

private val wheel = PictureSheet(R.drawable.wheel)
private val arrow = PictureSheet(R.drawable.arrow)

/** Which of its numbers is at the top of the picture, how far apart they are, and where the arm is that they stop at, in degrees clockwise from the top. */
private const val TOP = 6
private const val APART = 36f
private const val ARM = 165f

/** Its first few riders are seen. */
internal object CarLook : PieceLook(R.string.board, aspect = 1f, corner = 0.5f, R.plurals.pieces_described) {
    override val isCounted get() = false
    override val pick get() = R.string.table_pick_piece

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val car = piece as? Car ?: return
        val pictures = sheet.read(LocalResources.current)

        Box(
            modifier
                .size(width)
                .clearAndSetSemantics { if (speaks) contentDescription = "${car.color.title} car" }
                .rotate(car.heading.toFloat())
                .drawBehind {
                    with(sheet) {
                        draw(pictures, colors.indexOf(car.color).coerceAtLeast(0))

                        for ((rider, hole) in car.riders zip holes) {
                            val (left, top) = (hole - Offset(HEAD, HEAD) / 2f) * size.width

                            inset(left, top, size.width * (1 - HEAD) - left, size.height * (1 - HEAD) - top) { draw(pictures, colors.size + rider.ordinal) }
                        }
                    }
                },
        )
    }
}

internal object SpinnerLook : PieceLook(R.string.board, aspect = 1f, corner = 0.5f, R.plurals.pieces_described) {
    override val isCounted get() = false
    override val isBuiltIn get() = true

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val (said, turn, picture) = when (piece) {
            is Spinner -> Triple("${piece.number}", ARM - (piece.number - TOP) * APART, wheel)
            is Arrow -> Triple(piece.on.shown(), piece.degrees.toFloat(), arrow)
            else -> return
        }

        Box(modifier.size(width).clearAndSetSemantics { if (speaks) contentDescription = "Spinner at $said" }.rotate(turn).pictured(picture))
    }
}
