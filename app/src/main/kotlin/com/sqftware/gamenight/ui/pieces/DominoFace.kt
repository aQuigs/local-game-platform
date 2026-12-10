package com.sqftware.gamenight.ui.pieces

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.ui.theme.DiceSet
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** How much darker its back is, not to be taken for a blank. */
private const val SHADE = 0.4f

/** How far the line between its halves stops short of each side, and how thick it is, for its width. */
private const val INSET = 0.12f
private const val LINE = 0.04f

/** By how many spots there are, from one, to be told apart at a glance. They show only on ivory. */
private val Hues = listOf(0xFF1E6793, 0xFF296931, 0xFF9B2A26, 0xFF6A4725, 0xFF1F3485, 0xFF947407, 0xFF9F3A72, 0xFF14746B, 0xFF5F3482, 0xFFAB5A19, 0xFF781B3A, 0xFF57595B).map(::Color)

/** As [Card.spoken][spoken]. */
fun Domino?.spoken(): String = if (this == null) "Hidden domino" else "Domino with $first and $second"

/** One domino [width] wide, standing on its [second][Domino.second] half, as [PlayingCard] is one card. */
@Composable
fun DominoFace(domino: Domino?, width: Dp, modifier: Modifier = Modifier, said: String? = domino.spoken(), dimmed: Boolean = false) {
    val dice = LocalTableColors.current.dice

    SpottedPiece(width, PieceKind.DOMINO.look, modifier, said, dimmed, draw = {
        if (domino == null) {
            drawRect(Color.Black, alpha = SHADE)
        } else {
            val half = Offset(0f, size.height / 4)

            for ((count, middle) in listOf(domino.first to center - half, domino.second to center + half)) {
                drawSpots(count, middle, Hues.getOrNull(count - 1)?.takeIf { dice == DiceSet.IVORY } ?: dice.spot)
            }
            drawLine(dice.spot, Offset(size.width * INSET, center.y), Offset(size.width * (1 - INSET), center.y), size.width * LINE, alpha = 0.6f)
        }
    })
}
