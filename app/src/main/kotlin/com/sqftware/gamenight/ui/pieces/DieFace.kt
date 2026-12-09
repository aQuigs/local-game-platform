package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** A die's corners are rounded to this much of its width. */
const val DIE_CORNER = 0.18f

/** How far its spots are from its middle, and how large, for its width. */
private const val SPREAD = 0.26f
private const val SPOT = 0.095f

/** As [Card.spoken][spoken]. */
fun Die?.spoken(): String = if (this == null) "Hidden die" else "Die showing $face"

/** One die [width] wide, as [PlayingCard] is one card. */
@Composable
fun DieFace(die: Die?, width: Dp, modifier: Modifier = Modifier, said: String? = die.spoken(), dimmed: Boolean = false) {
    val colors = LocalTableColors.current
    val dice = colors.dice
    val shape = RoundedCornerShape(width * DIE_CORNER)

    Box(
        modifier
            .size(width)
            .clip(shape)
            .background(Brush.linearGradient(listOf(dice.light, dice.dark)))
            .border(width * 0.03f, dice.edge, shape)
            .drawBehind { die?.spots?.forEach { drawCircle(dice.spot, size.width * SPOT, center + it * (size.width * SPREAD)) } }
            .clearAndSetSemantics { if (said != null) contentDescription = said },
        Alignment.Center,
    ) {
        if (die == null) {
            // Sized from the die, as a card's rank is from the card
            Text("?", style = with(LocalDensity.current) { TextStyle(color = dice.spot, fontWeight = FontWeight.Bold, fontSize = (width * 0.6f).toSp()) })
        }
        if (dimmed) {
            Box(Modifier.fillMaxSize().background(colors.dimmed))
        }
    }
}

/** Which way each lies from the middle. */
private val Die.spots: List<Offset> get() = buildList {
    fun pair(x: Float, y: Float) = addAll(listOf(Offset(x, y), Offset(-x, -y)))

    if (face % 2 == 1) add(Offset.Zero)
    if (face >= 2) pair(1f, -1f)
    if (face >= 4) pair(1f, 1f)
    if (face == 6) pair(1f, 0f)
}
