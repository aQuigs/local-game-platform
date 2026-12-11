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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.cutToShow
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Paper
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.ui.LocalWording
import kotlin.math.sqrt

/** How many light bulbs are along the top of a back, and along its foot. */
private const val BULBS = 4

/** What is printed on one may be whatever another phone sends. */
private const val LONGEST = 120

private val BackInk = Color(0xFFDCD016)
private val PosterInk = Color(0xFF1F35C4)

/** Narrow for how fat it is. */
private val Poster = TextStyle(fontWeight = FontWeight.Black, fontFamily = Lettering, lineHeight = 1.em, letterSpacing = 0.03.em, lineBreak = LineBreak.Heading, textGeometricTransform = TextGeometricTransform(scaleX = 0.74f))

internal object PhraseLook : PieceLook(R.string.cards, aspect = 1.15f, corner = 0.04f, R.plurals.pile_described) {
    override val isAllFace get() = true
    override val inRack get() = 64.dp
    override val pick get() = R.string.table_pick_card

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val phrase = piece as? Phrase
        val said = if (phrase == null) "Face-down card" else LocalWording.current.of("${phrase.lead} ${phrase.words}".trim()).shown(LONGEST)

        CardFrame(isBack = false, width, modifier, said.takeIf { speaks }, dimmed, aspect, corner) { if (phrase == null) MarqueeBack(width) else PhraseFace(phrase, width) }
    }
}

@Composable
private fun BoxScope.PhraseFace(phrase: Phrase, width: Dp) {
    val (lead, words) = listOf(phrase.lead, phrase.words).map { LocalWording.current.of(it).cutToShow(LONGEST) }
    val isPoster = phrase.paper == Paper.POSTER
    // For its longest word to fit on a line, and all of them on the card
    val size = width * minOf(if (isPoster || ' ' !in words) 0.25f else 0.15f, 1.4f / words.split(' ').maxOf { it.length }, 1 / sqrt(words.length.toFloat()))

    Column(Modifier.matchParentSize().background(phrase.paper.color).padding(width * 0.07f), Arrangement.Center, if (isPoster) Alignment.Start else Alignment.CenterHorizontally) {
        if (isPoster) {
            if (lead.isNotEmpty()) PosterText(lead, width * 0.15f, PosterInk)
            PosterText(words, size, PosterInk)
        } else {
            if (lead.isNotEmpty()) PlainText(lead, width * minOf(0.15f, 1.3f / lead.length), FontWeight.Bold)
            PlainText(words, size, FontWeight.Medium)
        }
    }
}

private val Paper.color get() = when (this) {
    Paper.POSTER -> Color.White
    Paper.ORANGE -> Color(0xFFF6A94A)
    Paper.YELLOW -> Color(0xFFFBE38B)
    Paper.GREEN -> Color(0xFFCFE6C0)
}

@Composable
private fun PlainText(words: String, size: Dp, weight: FontWeight) =
    Text(words, style = TextStyle(Ink, with(LocalDensity.current) { size.toSp() }, weight, fontFamily = Lettering, lineHeight = 1.1.em, textAlign = TextAlign.Center))

/** Sized from what it is printed on. No font that comes with the app is as fat as this, so its outline is drawn too. */
@Composable
internal fun PosterText(words: String, size: Dp, color: Color) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val outlined = Modifier.drawWithContent {
        drawContent()
        layout?.let { drawText(it, drawStyle = Stroke((size * 0.045f).toPx(), join = StrokeJoin.Round)) }
    }

    Text(words.uppercase(), outlined, onTextLayout = { layout = it }, style = Poster.copy(color, with(LocalDensity.current) { size.toSp() }))
}

/** As a marquee: between two rows of light bulbs, a question mark. */
@Composable
internal fun BoxScope.MarqueeBack(width: Dp) {
    val print = Modifier.matchParentSize().background(Color.White).padding(width * 0.07f).background(BackInk, RoundedCornerShape(width * 0.1f)).drawBehind {
        for ((row, line) in listOf(0.14f to 0.26f, 0.86f to 0.74f)) {
            for (bulb in 0 until BULBS) {
                drawCircle(Color.White, size.width * 0.07f, Offset(size.width * (bulb + 0.5f) / BULBS, size.height * row))
            }
            drawLine(Color.White, Offset(0f, size.height * line), Offset(size.width, size.height * line), size.width * 0.02f)
        }
    }

    Box(print, Alignment.Center) { PosterText("?", width * 0.42f, Color.White) }
}
