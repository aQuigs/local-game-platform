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
    override val pick get() = R.string.table_pick_card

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
        if (phrase.lead.isNotEmpty()) PosterText(wording.of(phrase.lead), width * 0.15f, PosterInk)
        PosterText(wording.of(phrase.words), width * minOf(0.25f, 1.4f / longest), PosterInk)
    }
}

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
