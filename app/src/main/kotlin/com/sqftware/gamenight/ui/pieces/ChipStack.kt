package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.min
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.CasinoChip
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.short
import kotlin.math.PI

private class ChipColors(val body: Color, val marks: Color = Color(0xFFFBF7EC))

/** As casinos color them, by what each is worth. */
private val colors = mapOf(
    5 to ChipColors(Color(0xFFB8322A)),
    25 to ChipColors(Color(0xFF23784A)),
    100 to ChipColors(Color(0xFF26262B)),
    500 to ChipColors(Color(0xFF663A99)),
    1_000 to ChipColors(Color(0xFFE3B21C), marks = Color(0xFF26262B)),
    5_000 to ChipColors(Color(0xFFD9621E)),
    25_000 to ChipColors(Color(0xFF1B8A9E)),
    100_000 to ChipColors(Color(0xFFC2397B)),
)
private val plain = ChipColors(Color(0xFFE9E4D6), marks = Color(0xFF2B3A67))

/** How thick a chip is, for its width. */
private const val THICK = 0.12f

/** How many marks there are around its edge, and how much of the edge they take. */
private const val MARKS = 6
private const val MARKED = 0.35f

/** At most so many stacks of this many are drawn: a table says how much is bet in words, and another table's host could send any number. */
private const val MOST = 10
private const val MOST_STACKS = 4

/** How large a number on one is at most, for its width, and how wide all of its figures may be. */
private const val FIGURE = 0.6f
private const val FIGURES = 1.4f

/** [chips] in a stack [width] wide, the first of them lowest, with any [number] there is on the top one. */
@Composable
fun ChipStack(chips: List<Int>, width: Dp, modifier: Modifier = Modifier, number: Int? = null) {
    val drawn = chips.take(MOST)

    Box(modifier.size(width, width * (1 + THICK * drawn.size)), Alignment.TopCenter) {
        Canvas(Modifier.matchParentSize()) {
            drawn.forEachIndexed { under, chip ->
                translate(top = size.width * THICK * (drawn.lastIndex - under)) { chip(colors[chip] ?: plain) }
            }
        }
        if (number != null) Box(Modifier.size(width).wrapContentSize(unbounded = true)) { OutlinedLine(number.short, width * minOf(FIGURE, FIGURES / number.short.length)) }
    }
}

/** [chips] in stacks by color side by side, none wider than [widest] and no more than [room] all told. */
@Composable
fun ChipStacks(chips: List<Int>, widest: Dp, room: Dp, modifier: Modifier = Modifier) {
    val stacks = chips.groupBy { it }.values.flatMap { it.chunked(MOST) }.take(MOST_STACKS)

    Row(modifier, verticalAlignment = Alignment.Bottom) {
        stacks.forEach { ChipStack(it, min(widest, room / stacks.size)) }
    }
}

internal object CasinoChipLook : PieceLook(aspect = 1 + THICK, corner = 0.5f, R.plurals.panels_described) {
    override val rise get() = THICK
    override val isCounted get() = false
    override val pick get() = R.string.table_pick_chip

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val (worth) = piece as? CasinoChip ?: return

        ChipStack(listOf(worth), width, modifier.alpha(if (dimmed) 0.45f else 1f).clearAndSetSemantics { if (speaks) contentDescription = "${worth.dollars} chip" }, number = worth)
    }
}

private fun DrawScope.chip(colors: ChipColors) {
    val radius = size.width / 2
    val middle = Offset(radius, radius)

    // What shows of its underside is its edge, in shade
    disc(lerp(colors.body, Color.Black, 0.3f), lerp(colors.marks, Color.Black, 0.3f), middle + Offset(0f, size.width * THICK))
    disc(colors.body, colors.marks, middle)
    drawCircle(colors.marks, radius * 0.58f, middle, style = Stroke(radius * 0.07f))
}

/** A round of [body], with [marks] around its rim. */
private fun DrawScope.disc(body: Color, marks: Color, middle: Offset) {
    val radius = size.width / 2
    val rim = radius * 0.3f
    val mark = 2 * PI.toFloat() * (radius - rim / 2) / MARKS

    drawCircle(body, radius, middle)
    drawCircle(marks, radius - rim / 2, middle, style = Stroke(rim, pathEffect = PathEffect.dashPathEffect(floatArrayOf(mark * MARKED, mark * (1 - MARKED)))))
    drawCircle(Color.Black, radius, middle, alpha = 0.5f, style = Stroke(radius * 0.06f))
}
