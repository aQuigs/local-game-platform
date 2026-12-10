package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.ui.LocalWording

/** How many light bulbs are along the top of a back, and along its foot. */
private const val BULBS = 4

private val BackInk = Color(0xFFDCD016)

private val PosterInk = Color(0xFF1F35C4)

/** Narrow for how fat it is. */
private val Poster = TextStyle(fontWeight = FontWeight.Black, fontFamily = Lettering, lineHeight = 1.em, letterSpacing = 0.03.em, lineBreak = LineBreak.Heading, textGeometricTransform = TextGeometricTransform(scaleX = 0.74f))

internal object PhraseLook : PieceLook(R.string.cards, aspect = 1.15f, corner = 0.04f, R.plurals.pile_described) {
    override val isAllFace get() = true
    override val inRack get() = 64.dp
    override val pick get() = R.string.table_pick_question

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val phrase = piece as? Phrase
        val said = if (phrase == null) "Face-down card" else "${phrase.lead} ${phrase.words}".trim()

        CardFrame(isBack = false, width, modifier, said.takeIf { speaks }, dimmed, aspect, corner) { if (phrase == null) MarqueeBack(width) else PhraseFace(phrase, width) }
    }
}

@Composable
private fun BoxScope.PhraseFace(phrase: Phrase, width: Dp) {
    val wording = LocalWording.current
    val longest = phrase.words.split(' ').maxOf { it.length }

    Column(Modifier.matchParentSize().background(Color.White).padding(width * 0.07f), Arrangement.Center) {
        if (phrase.lead.isNotEmpty()) Printed(wording.of(phrase.lead), width * 0.15f)
        Printed(wording.of(phrase.words), width * minOf(0.25f, 1.4f / longest))
    }
}

/** Sized from the card, as [CardIndex] is. */
@Composable
private fun Printed(words: String, size: Dp) = Fattened(size, PosterInk) { style -> Text(words.uppercase(), style = style.copy(fontSize = with(LocalDensity.current) { size.toSp() })) }

/** A line in fat letters. */
@Composable
internal fun PosterLine(words: String, size: Dp, color: Color) = Fattened(size, color) { PrintedLine(words, size, it) }

/** No font that comes with the app is as fat as it is, so its outline is drawn too. */
@Composable
private fun Fattened(size: Dp, color: Color, print: @Composable (TextStyle) -> Unit) = Box {
    print(Poster.copy(color))
    print(Poster.copy(color, drawStyle = Stroke(with(LocalDensity.current) { (size * 0.045f).toPx() }, join = StrokeJoin.Round)))
}

/** As a marquee: between two rows of light bulbs, a question mark. */
@Composable
internal fun BoxScope.MarqueeBack(width: Dp) {
    val print = Modifier.matchParentSize().background(Color.White).padding(width * 0.07f).background(BackInk, RoundedCornerShape(width * 0.1f)).drawBehind {
        for (row in listOf(0.14f, 0.86f)) {
            for (bulb in 0 until BULBS) {
                drawCircle(Color.White, size.width * 0.07f, Offset(size.width * (bulb + 0.5f) / BULBS, size.height * row))
            }

            val line = size.height * if (row < 0.5f) row + 0.12f else row - 0.12f
            drawLine(Color.White, Offset(0f, line), Offset(size.width, line), size.width * 0.02f)
        }
    }

    Box(print, Alignment.Center) { PosterLine("?", width * 0.42f, Color.White) }
}
