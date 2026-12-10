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

private val BackInk = Color(0xFFD6D010)

/** Fat, and narrow for it. */
internal val Poster = TextStyle(Color(0xFF2138C0), fontWeight = FontWeight.Black, fontFamily = Lettering, lineHeight = 1.em, letterSpacing = 0.em, lineBreak = LineBreak.Heading, textGeometricTransform = TextGeometricTransform(scaleX = 0.8f))

internal object PhraseLook : PieceLook(R.string.cards, aspect = 1.15f, corner = 0.04f, R.plurals.pile_described) {
    override val isAllFace get() = true
    override val inRack get() = 64.dp
    override val pick get() = R.string.table_pick_question

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val phrase = piece as? Phrase
        val said = if (phrase == null) "Face-down card" else "${phrase.lead} ${phrase.words}".trim()

        CardFrame(isBack = false, width, modifier, said.takeIf { speaks }, dimmed, aspect, corner) { if (phrase == null) PhraseBack(width) else PhraseFace(phrase, width) }
    }
}

@Composable
private fun BoxScope.PhraseFace(phrase: Phrase, width: Dp) {
    val wording = LocalWording.current
    val longest = phrase.words.split(' ').maxOf { it.length }

    Column(Modifier.matchParentSize().background(Color.White).padding(width * 0.07f), Arrangement.Center) {
        if (phrase.lead.isNotEmpty()) Printed(wording.of(phrase.lead), width * 0.14f)
        Printed(wording.of(phrase.words), width * minOf(0.25f, 1.4f / longest))
    }
}

/** Sized from the card, as [CardIndex] is. */
@Composable
private fun Printed(words: String, size: Dp) = Text(words.uppercase(), style = Poster.copy(fontSize = with(LocalDensity.current) { size.toSp() }))

/** As a marquee: between two rows of light bulbs, a question mark. */
@Composable
private fun BoxScope.PhraseBack(width: Dp) {
    val print = Modifier.matchParentSize().background(Color.White).padding(width * 0.07f).background(BackInk, RoundedCornerShape(width * 0.1f)).drawBehind {
        for (row in listOf(0.14f, 0.86f)) {
            for (bulb in 0 until BULBS) {
                drawCircle(Color.White, size.width * 0.07f, Offset(size.width * (bulb + 0.5f) / BULBS, size.height * row))
            }

            val line = size.height * if (row < 0.5f) row + 0.12f else row - 0.12f
            drawLine(Color.White, Offset(0f, line), Offset(size.width, line), size.width * 0.02f)
        }
    }

    Box(print, Alignment.Center) { PrintedLine("?", width * 0.42f, Poster.copy(Color.White)) }
}
