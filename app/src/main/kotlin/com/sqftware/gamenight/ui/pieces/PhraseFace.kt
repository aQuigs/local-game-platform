package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.font.FontFamily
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
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.Picture
import com.sqftware.gamenight.ui.phone.fontIn
import kotlin.math.sqrt

/** How many light bulbs are along the top of a back, and along its foot. */
private const val BULBS = 4

/** What is printed on one may be whatever another phone sends. */
private const val LONGEST = 160
private const val LONGEST_FRAMED = 240
private const val LONGEST_PAGE = 600

/** What is over its words, and those, as they are shown. */
@Composable
internal fun Phrase.lines(): List<String> = listOf(lead, words).map { LocalWording.current.of(it).cutToShow(longest) }

private val Phrase.longest get() = if (paper.isPage) LONGEST_PAGE else if (paper.isFramed) LONGEST_FRAMED else LONGEST

/** In the order of their frames, as `tools/eelsandescalators.py` draws them. */
private val Framed = Paper.entries.filter { it.isFramed }
private val frames = PictureSheet(R.drawable.slipframes, rows = Framed.size)

private val BackInk = Color(0xFFDCD016)
internal val PosterInk = Color(0xFF1F35C4)

/** Narrow for how fat it is. */
private val Poster = TextStyle(fontWeight = FontWeight.Black, fontFamily = Lettering, lineHeight = 1.em, letterSpacing = 0.03.em, lineBreak = LineBreak.Heading, textGeometricTransform = TextGeometricTransform(scaleX = 0.74f))

internal class PhraseLook(aspect: Float) : PieceLook(aspect, corner = 0.04f, R.plurals.pile_described) {
    override val isAllFace get() = true

    /** Wide enough to read the sentence or two on a framed one. */
    override fun inRack(pieces: List<Piece?>) = if (pieces.any { it is Phrase && it.paper.isFramed }) 80.dp..112.dp else Enough..64.dp
    override val pick get() = R.string.table_pick_card

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val phrase = piece as? Phrase
        val print = (piece as? PrintedCard)?.print
        val deck = print?.deck ?: LocalDeck.current
        val said = if (phrase == null) print?.word ?: "Face-down card" else LocalWording.current.of("${phrase.lead} ${phrase.words}".replace('\n', ' ')).shown(phrase.longest)

        CardFrame(isBack = false, width, modifier, said.takeIf { speaks }, dimmed, aspect, corner) {
            when {
                phrase != null -> PhraseFace(phrase, width)
                deck in Print.sheets -> PrintFace(deck, print)
                deck.back != null -> deck.back?.let { ScannedFace(it, width) }
                else -> deckPictures(deck, card = null).ifEmpty { null }?.forEach { Picture(it, Modifier.matchParentSize()) } ?: MarqueeBack(width)
            }
        }
    }
}

@Composable
private fun BoxScope.PhraseFace(phrase: Phrase, width: Dp) {
    val (lead, words) = phrase.lines()
    val card = Modifier.matchParentSize().background(phrase.paper.color)

    if (phrase.paper == Paper.RULED || phrase.paper == Paper.INKED) {
        ScrawledFace(lead, words, width, phrase.paper)
    } else if (phrase.paper.isFramed) {
        FramedFace(lead, words, width, Modifier.matchParentSize().pictured(frames, Framed.indexOf(phrase.paper)))
    } else if (phrase.paper.isPage) {
        Page(lead.lines(), words, if (phrase.paper == Paper.BLACK) Color(0xFFF4F1EA) else Ink, width, card)
    } else if (phrase.paper == Paper.POSTER) {
        Column(card.padding(width * 0.07f), Arrangement.Center) {
            if (lead.isNotEmpty()) PosterText(lead, width * 0.15f, PosterInk)
            PosterText(words, width * minOf(0.25f, 1.4f / words.split(' ').maxOf { it.length }), PosterInk)
        }
    } else {
        val isAmount = ' ' !in words

        Column(card.padding(width * 0.05f), horizontalAlignment = Alignment.CenterHorizontally) {
            if (lead.isNotEmpty()) PlainText(lead, width * if (isAmount) minOf(0.15f, 1.6f / lead.length) else minOf(0.095f, 1.3f / lead.length), FontWeight.Bold)
            // For all of them to fit
            Box(Modifier.fillMaxSize(), Alignment.Center) { PlainText(words, width * minOf(if (isAmount) 0.2f else 0.09f, 0.6f / sqrt(words.length.toFloat())), FontWeight.Medium) }
        }
    }
}

/** The typeface of a heading, and what is written under it. */
private val Heading = FontFamily(fontIn(R.font.raleway))
private val Slab = FontFamily(fontIn(R.font.solway))

/** A [heading], the last of its lines over a rule, and its [words] from the left, as large as leaves room for all of them. */
@Composable
private fun Page(heading: List<String>, words: String, ink: Color, width: Dp, modifier: Modifier) {
    val title = heading.last().uppercase()
    val style = TextStyle(ink, fontFamily = Slab, lineHeight = 1.12.em)
    val density = LocalDensity.current
    fun Dp.set(style: TextStyle) = style.copy(fontSize = with(density) { toSp() })

    Column(modifier.padding(width * 0.08f, width * 0.07f)) {
        for (line in heading.dropLast(1)) Text(line, Modifier.fillMaxWidth(), style = (width * 0.05f).set(style.copy(textAlign = TextAlign.Center)))
        Text(title, Modifier.fillMaxWidth().padding(top = width * 0.02f), style = (width * minOf(0.085f, 1.25f / title.split(' ').maxOf { it.length })).set(TextStyle(ink, fontFamily = Heading, textAlign = TextAlign.Center, lineHeight = 1.em, lineBreak = LineBreak.Heading)))
        Box(Modifier.padding(vertical = width * 0.025f).fillMaxWidth().height(width * 0.008f).background(ink))

        Column(verticalArrangement = Arrangement.spacedBy(width * 0.02f)) {
            for (paragraph in words.lines()) Text(paragraph, style = (width * minOf(0.068f, 1.32f / sqrt(words.length.toFloat()))).set(style))
        }
    }
}

internal val Paper.color get() = when (this) {
    Paper.POSTER -> Color.White
    Paper.ORANGE -> Color(0xFFF59A3E)
    Paper.YELLOW -> Color(0xFFFBE36B)
    Paper.GREEN -> Color(0xFFCFE6C0)
    Paper.BLUE -> Color(0xFF8CC9EE)
    Paper.RED -> Color(0xFFF48A7C)
    Paper.WHITE -> Color.White
    Paper.RULED -> Color(0xFFFDFBF2)
    Paper.INKED -> Color(0xFF17151A)
    Paper.CREAM -> Color(0xFFF9F0DD)
    Paper.BLACK -> Color(0xFF1D1C1C)
    Paper.FLOWERED -> Color(0xFFBFE6C4)
    Paper.SCALES -> Color(0xFFE2661D)
    Paper.KELP -> Color(0xFF54367A)
}

/** Written on with a marker. */
internal val Scrawl = FontFamily(fontIn(R.font.marker))

/** An index card written on with a marker, and between lines where its [paper] has any, as `.RULED` in style.css. */
@Composable
private fun BoxScope.ScrawledFace(lead: String, words: String, width: Dp, paper: Paper) {
    val isRuled = paper == Paper.RULED
    val ink = if (isRuled) Ink else Color.White
    val lines = Modifier.matchParentSize().background(paper.color).drawBehind {
        if (!isRuled) return@drawBehind
        val top = size.width * 0.13f

        drawLine(Color(0xFFD9534F), Offset(0f, top), Offset(size.width, top), size.width * 0.006f)
        for (line in 1..5) (top + line * size.width * 0.082f).let { drawLine(Color(0xFFB9D3E6), Offset(0f, it), Offset(size.width, it), size.width * 0.004f) }
    }

    Column(lines.padding(horizontal = width * 0.05f), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.height(width * 0.13f), Alignment.Center) { PlainText(lead, width * minOf(0.075f, 1.3f / maxOf(lead.length, 1)), FontWeight.Normal, if (isRuled) Color(0xFF5B2A86) else ink, Scrawl) }
        Box(Modifier.fillMaxSize(), Alignment.Center) { PlainText(words, width * minOf(0.085f, 0.56f / sqrt(words.length.toFloat())), FontWeight.Normal, ink, Scrawl) }
    }
}

/** With a small [note] at its foot, as the framed `.slip` in style.css. */
@Composable
private fun FramedFace(note: String, words: String, width: Dp, modifier: Modifier) {
    Column(modifier.padding(width * 0.1f, width * 0.08f), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().weight(1f), Alignment.Center) { PlainText(words, width * minOf(0.085f, 0.62f / sqrt(words.length.toFloat())), FontWeight.Medium) }
        if (note.isNotEmpty()) PlainText(note, width * 0.045f, FontWeight.Medium)
    }
}

@Composable
private fun PlainText(words: String, size: Dp, weight: FontWeight, ink: Color = Ink, letters: FontFamily = Lettering) =
    Text(words, style = TextStyle(ink, with(LocalDensity.current) { size.toSp() }, weight, fontFamily = letters, lineHeight = 1.15.em, textAlign = TextAlign.Center, lineBreak = LineBreak.Heading))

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

/** As a marquee: [words] between two rows of light bulbs. */
@Composable
internal fun BoxScope.MarqueeBack(width: Dp, words: String = "?", ink: Color = BackInk) {
    val print = Modifier.matchParentSize().background(Color.White).padding(width * 0.07f).background(ink, RoundedCornerShape(width * 0.1f)).drawBehind {
        for ((row, line) in listOf(0.14f to 0.26f, 0.86f to 0.74f)) {
            for (bulb in 0 until BULBS) {
                drawCircle(Color.White, size.width * 0.07f, Offset(size.width * (bulb + 0.5f) / BULBS, size.height * row))
            }
            drawLine(Color.White, Offset(0f, size.height * line), Offset(size.width, size.height * line), size.width * 0.02f)
        }
    }

    Box(print, Alignment.Center) { PosterText(words, width * minOf(0.42f, 1.4f / words.length), Color.White) }
}
