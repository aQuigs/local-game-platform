package com.sqftware.gamenight.ui.pieces

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** A die's corners are rounded to this much of its width. */
const val DIE_CORNER = 0.18f

/** As [Card.spoken][spoken]. */
fun Die?.spoken(): String = if (this == null) "Hidden die" else "Die showing $face"

/** One die [width] wide, as [PlayingCard] is one card. */
@Composable
fun DieFace(die: Die?, width: Dp, modifier: Modifier = Modifier, said: String? = die.spoken(), dimmed: Boolean = false) {
    val dice = LocalTableColors.current.dice

    SpottedPiece(dice, width, PieceKind.DIE.look, modifier, said, dimmed, draw = { die?.let { drawSpots(it.face, center, dice.spot) } }) {
        if (die == null) {
            // Sized from the die, as a card's rank is from the card
            Text("?", style = with(LocalDensity.current) { TextStyle(color = dice.spot, fontWeight = FontWeight.Bold, fontSize = (width * 0.6f).toSp()) })
        }
    }
}
