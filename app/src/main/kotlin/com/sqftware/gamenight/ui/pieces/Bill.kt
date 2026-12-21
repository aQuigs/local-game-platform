package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.table.fewest
import com.sqftware.gamenight.ui.Picture

/** The paper of each bill of a classic Monopoly set, by what it is worth, the largest first. */
private val papers = mapOf(
    500 to Color(0xFFF9AE14),
    100 to Color(0xFFFBD98C),
    50 to Color(0xFF8CCBD9),
    20 to Color(0xFF9CDDB4),
    10 to Color(0xFFF5EC8E),
    5 to Color(0xFFF2BFCB),
    1 to Color(0xFFF6F5F1),
)

/** How high a bill is, for its width. */
private const val HIGH = 0.52f

/** At most so many are drawn, or pennies: a table says how much is paid in words, and another table's host could send any number. */
private const val MOST = 6

private val Number = TextStyle(Ink, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black)

/** What each bill that [amount] is paid in is worth, the largest first. */
fun bills(amount: Int): List<Int> = fewest(amount, papers.keys.toList(), MOST)

/** Each penny that is seen of the [amount] that is paid in them. */
fun pennies(amount: Int): List<Int> = fewest(amount, listOf(1), MOST)

@Composable
fun Penny(width: Dp, modifier: Modifier = Modifier) = Picture(boardPictures.getValue("PENNY"), modifier.size(width))

/** A bill that is [worth] so much: its number in an oval and in the corners of an engraved panel. */
@Composable
fun Bill(worth: Int, width: Dp, modifier: Modifier = Modifier) {
    val paper = papers.getValue(worth)
    val text = rememberTextMeasurer()

    Canvas(modifier.size(width, width * HIGH).shadow(2.dp)) {
        val wide = size.width
        val line = Stroke(wide * 0.01f)

        fun number(size: Float, at: Offset) {
            val drawn = text.measure("$worth", Number.copy(fontSize = (wide * size).toSp()))

            drawText(drawn, topLeft = at - Offset(drawn.size.width / 2f, drawn.size.height / 2f))
        }

        drawRect(paper)
        inset(wide * 0.04f) { drawRect(Ink, style = line) }
        inset(wide * 0.07f) { drawRect(lerp(paper, Ink, 0.4f)) }

        for ((x, y) in listOf(-1 to -1, 1 to -1, -1 to 1, 1 to 1)) {
            val corner = center + Offset(wide * 0.32f * x, wide * 0.11f * y)
            val box = Size(wide * 0.17f, wide * 0.11f)

            drawRect(paper, corner - Offset(box.width / 2, box.height / 2), box)
            number(0.08f, corner)
        }

        inset(wide * 0.27f, wide * 0.075f) {
            drawOval(paper)
            drawOval(Ink, style = line)
        }
        number(0.21f, center)
    }
}
