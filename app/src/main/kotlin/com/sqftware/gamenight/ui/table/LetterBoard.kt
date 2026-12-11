package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.background
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.table.Shade

/** How much of a square is in the white line around it, and how many teeth stick out over that on each side of one that counts for more. */
private const val LINE = 0.045f
private const val TEETH = 4

/** How wide a square is before there is room in it for words. */
private val Roomy = 40.dp

private val Lines = Color(0xFFF7F5EE)

internal val LetterGround = Ground(Color(0xFF5A1F2E), hides = true) { Modifier.background(Lines) }

/** What a square of a board for letter tiles is printed in, for a cell that is one. */
internal val Shade.print: Color? get() = when (this) {
    Shade.LETTERS -> Color(0xFFCBC3AB)
    Shade.DOUBLE_LETTER -> Color(0xFFB4D9E4)
    Shade.TRIPLE_LETTER -> Color(0xFF4AB9D4)
    Shade.DOUBLE_WORD, Shade.STAR -> Color(0xFFEE8C94)
    Shade.TRIPLE_WORD -> Color(0xFFE8322F)
    else -> null
}

/** The square itself. */
internal fun Modifier.printedSquare(color: Color): Modifier = drawBehind { inset(size.width * LINE) { drawRect(color) } }

/** The teeth of one that counts for more, over the squares beside it. */
internal fun Modifier.toothed(shade: Shade): Modifier {
    val color = shade.print?.takeIf { shade != Shade.LETTERS } ?: return this

    return drawBehind {
        val line = size.width * LINE
        val wide = (size.width - line * 2) / TEETH

        val teeth = Path().apply {
            for (tooth in 0 until TEETH) {
                moveTo(line + wide * tooth, line)
                relativeLineTo(wide / 2, -wide / 2)
                relativeLineTo(wide / 2, wide / 2)
            }
        }

        for (side in 0..3) rotate(side * 90f) { drawPath(teeth, color) }
    }
}

/** What is printed on one that counts for more, in a square so [wide]. */
@Composable
internal fun SquareLabel(shade: Shade, wide: Dp) {
    val words = shade.name.split('_').takeIf { it.size == 2 }
    val (text, size) = when {
        shade == Shade.STAR -> "★" to wide * 0.7f
        words == null -> return
        wide < Roomy -> words.joinToString("") { it.take(1) } to wide * 0.38f
        else -> (words + "SCORE").joinToString("\n") to wide * 0.19f
    }

    Text(text, style = with(LocalDensity.current) { TextStyle(Color.Black.copy(alpha = 0.75f), size.toSp(), FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = size.toSp()) }, softWrap = false)
}
