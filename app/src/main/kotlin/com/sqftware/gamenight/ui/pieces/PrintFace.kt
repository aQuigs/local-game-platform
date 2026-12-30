package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.em
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.theme.LocalTableColors

private val sheets = mapOf(
    Deck.VILLAGE to R.raw.village,
    Deck.GOALS to R.raw.goals,
).mapValues { (deck, id) -> Print.sheet(deck).let { (across, down) -> PictureSheet(id, across, down) } }

/** The whole of a card of [deck], or with no [print] its back. */
@Composable
internal fun BoxScope.PrintFace(deck: Deck, print: Print?) {
    val prints = Print.sheets.getValue(deck)

    Box(Modifier.matchParentSize().pictured(sheets.getValue(deck), if (print == null) prints.size else prints.indexOf(print)))
}

/** The most and the least that a note is written this large on a card, for how wide that is, and the room about it. */
private const val LARGEST = 0.12f
private const val SMALLEST = 0.06f
private const val MARGIN = 0.07f

/** The back of a [print] with a [note] to read, each sentence on lines of its own, under its name as on its front, and as large as all of it fits. */
@Composable
internal fun NoteFace(print: Print, note: List<String>, width: Dp, modifier: Modifier) {
    val (least, most) = with(LocalDensity.current) { (width * SMALLEST).toSp() to (width * LARGEST).toSp() }
    val wording = LocalWording.current
    val told = note.map(wording::of)

    CardFrame(isBack = false, width, modifier, said = told.joinToString(" "), dimmed = false) {
        PrintFace(print.deck, print)
        Box(Modifier.matchParentSize().padding(top = width * CARD_ASPECT * print.deck.head).background(LocalTableColors.current.cardFace).padding(width * MARGIN), Alignment.Center) {
            Text(
                told.apart(),
                color = LocalTableColors.current.cardInk,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                style = LocalTextStyle.current.copy(lineHeight = 1.2.em, lineBreak = LineBreak.Heading),
                autoSize = TextAutoSize.StepBased(least, most),
            )
        }
    }
}

/** With half a line between each two. */
private fun List<String>.apart() = buildAnnotatedString {
    forEachIndexed { at, said ->
        if (at > 0) withStyle(ParagraphStyle(lineHeight = 0.5.em)) { withStyle(SpanStyle(fontSize = 0.4.em)) { append(" ") } }
        withStyle(ParagraphStyle()) { append(said) }
    }
}
