package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.ui.checkable
import com.sqftware.gamenight.ui.fadingScroll
import com.sqftware.gamenight.ui.pieces.Ink
import com.sqftware.gamenight.ui.pieces.color
import com.sqftware.gamenight.ui.pieces.lines
import com.sqftware.gamenight.ui.theme.LocalTableColors
import kotlin.math.ceil

/** How tall a strip is, for its width, where there is room. */
private const val TALL = 0.13f
private val Tallest = 60.dp
private val Between = 4.dp
private val Aside = 10.dp
private val Inset = 2.dp

/** Around them, for the ring of one that is picked, which would be cut off as they scroll. */
private val Edge = Ring * 4

/** The lowest one that a finger is sure of. */
private val Lowest = 36.dp

/** How long the line takes that is drawn through one that is crossed out, and how thick it is. As in the page's `style.css`. */
private const val CROSSING_MILLIS = 300
private val Crossing = 2.dp

private val Cut = RoundedCornerShape(3.dp)

/** How wide the end of a strip is that has a heart on it, and the heart. */
private val HeartRoom = 44.dp
private val HeartSize = 20.dp

/** How much wider than its letters are high a line of them is for each, or rather more, and how much higher it is. */
private const val LETTER = 0.55f
private const val LINE = 1.1f

/**
 * The strips of paper of all these [piles], one under another in a place so wide, which leave what is drawn with them a third of the height. Each is as high as its words need, or higher where there
 * is room, and where there is not they scroll if they [canScroll], as print made to fit would be too small to read. One word that is shown among letter dice is in large print. Those to like have a
 * heart to touch, and once it is told how many like them, that beside one.
 */
internal fun paperStrips(piles: List<PileView>, width: Dp, canScroll: Boolean) = Whole(aspect = piles.sumOf { it.needs(width) }.toFloat() / width.value, share = 0.68f, isAsWide = true, isList = piles.hasList) { _, ui, touches, modifier ->
    val isLarge = ui.view.piles.any { it.kind == PieceKind.LETTER_DIE }
    val scroll = rememberScrollState()
    val middles = remember { mutableListOf<Int>() }
    val scrolled = if (canScroll) Modifier.fadingScroll(scroll) else Modifier
    val phrases = piles.flatMap { it.pieces.filterIsInstance<Phrase>() }
    val were = remember { mutableStateOf(phrases) }

    // To the first of others, or to one that is on other paper now, as one that is read out is. As in the page's `strips.js`
    Following(scroll, phrases) {
        val before = were.value
        were.value = phrases
        val turned = before.zip(phrases).indexOfFirst { (was, now) -> was.words == now.words && was.paper != now.paper }

        if (areOthers(before, phrases)) 0 else middles.getOrNull(turned)?.let { (it - scroll.viewportSize / 2).coerceAtLeast(0) }
    }

    EvenStrips(middles, modifier.reaching(Edge).then(scrolled).padding(Edge)) {
        for (pile in piles) key(pile.id) {
            val touch = touches.piles[pile.id] as? Touch.Pieces
            val likes = touches.offers.values.flatMap { it.likes }.filter { it.pile == pile.id }.associateBy { it.position }

            pile.pieces.forEachIndexed { index, piece ->
                val isPicked = touch?.offer?.isPicked(pile.id, index) == true
                val isOut = touch?.offer?.run { dims(pile.id) && !canPlay(pile.id, index) } == true
                val touched = if (touch?.offer?.canTouch(pile.id, index) == true) Modifier.toPick(touch, pile, index) else Modifier
                val ring = if (isPicked) Modifier.ringed(Ring * 2, LocalTableColors.current.playable, corner = 3.dp) else Modifier

                if (piece is Phrase) Box {
                    PaperStrip(piece, isLarge, pile.end, Modifier.fillMaxSize().testTag(pieceTag(pile.id, index)).then(ring).alpha(if (isOut) 0.6f else 1f).then(touched))

                    val atEnd = Modifier.align(Alignment.CenterEnd).width(HeartRoom).fillMaxHeight()
                    likes[index]?.let { like ->
                        LikeButton(piece.words, index in pile.liked.orEmpty(), atEnd.testTag(heartTag(pile.id, index))) { isLiked -> touches.live { offer -> like.takeIf { it in offer.likes } }?.let { (seat) -> touches.onMove(seat, like.copy(isLiked = isLiked)) } }
                    }
                    pile.likes[index]?.let { Likes(it, atEnd) }
                }
            }
        }
    }
}

/** Whether there is more than one strip among these to read, one under another. */
internal val List<PileView>.hasList: Boolean get() = sumOf { if (it.kind == PieceKind.STRIP) it.pieces.size else 0 } > 1

/** How far in from the end of each the words are. */
private val PileView.end: Dp get() = if (liked != null || likes.isNotEmpty()) HeartRoom else Aside

/** How high all of them are in a place so wide, in dp, or rather more, since there is no measuring them until they are drawn. */
private fun PileView.needs(width: Dp): Double = pieces.filterIsInstance<Phrase>().sumOf { phrase ->
    fun high(text: String, size: Int) = ceil(text.length * size * LETTER / (width - Aside - end).value) * size * LINE

    maxOf(high(phrase.words, 16) + high(phrase.lead, 12) + 2 * Inset.value, TALL * width.value) + Between.value.toDouble()
}

/** Whether most of what these [phrases] say was not there [before]. Some of it may be on both, as an answer left blank. */
internal fun areOthers(before: List<Phrase>, phrases: List<Phrase>): Boolean {
    val says = phrases.map { it.words }.toSet()

    return (says - before.map { it.words }.toSet()).size * 2 >= says.size
}

/** Strips one under another, each as high as it needs and by an equal part of what room is left, up to the [Tallest]. Where the middle of each is goes to [middles]. */
@Composable
private fun EvenStrips(middles: MutableList<Int>, modifier: Modifier, content: @Composable () -> Unit) = Layout(content, modifier) { strips, room ->
    val gap = Between.roundToPx()
    val needed = strips.map { maxOf(it.minIntrinsicHeight(room.maxWidth), Lowest.roundToPx()) }
    val spare = ((room.minHeight - needed.sum() - gap * (strips.size - 1)) / strips.size.coerceAtLeast(1)).coerceAtLeast(0)
    val placed = strips.zip(needed) { strip, least -> strip.measure(Constraints.fixed(room.maxWidth, maxOf(least, minOf(least + spare, Tallest.roundToPx())))) }
    val all = placed.sumOf { it.height } + gap * (placed.size - 1)

    layout(room.maxWidth, maxOf(all, room.minHeight)) {
        middles.clear()
        placed.fold((room.minHeight - all).coerceAtLeast(0) / 2) { top, strip ->
            middles += Edge.roundToPx() + top + strip.height / 2
            strip.place(0, top)
            top + strip.height + gap
        }
    }
}

@Composable
private fun LikeButton(words: String, isLiked: Boolean, modifier: Modifier, onLike: (Boolean) -> Unit) {
    val described = stringResource(R.string.piece_like, words.run { shown(length) })

    Box(modifier.checkable(isLiked, Cut, onCheck = onLike).semantics { contentDescription = described }, Alignment.Center) { Heart(isLiked) }
}

@Composable
private fun Likes(many: Int, modifier: Modifier) {
    val described = pluralStringResource(R.plurals.piece_likes, many, many)

    Row(modifier.clearAndSetSemantics { contentDescription = described }, Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        Heart(isFull = true)
        Text("$many", style = MaterialTheme.typography.labelMedium.copy(color = Ink, fontWeight = FontWeight.SemiBold), maxLines = 1)
    }
}

@Composable
private fun Heart(isFull: Boolean) =
    Icon(painterResource(if (isFull) R.drawable.ic_heart else R.drawable.ic_heart_outline), contentDescription = null, Modifier.size(HeartSize), tint = if (isFull) LocalTableColors.current.cardRed else Ink.copy(alpha = 0.6f))

@Composable
private fun PaperStrip(phrase: Phrase, isLarge: Boolean, end: Dp, modifier: Modifier) {
    val (lead, words) = phrase.lines()
    val print = MaterialTheme.typography.run { if (isLarge) titleLarge else bodyLarge }.copy(color = Ink, fontWeight = FontWeight.SemiBold, lineHeight = 1.1.em, textAlign = TextAlign.Center, lineBreak = LineBreak.Heading)
    val crossed by animateFloatAsState(if (phrase.isCrossed) 1f else 0f, if (phrase.isCrossed) tween(CROSSING_MILLIS) else snap())

    Column(
        modifier.shadow(2.dp, Cut).background(phrase.paper.color).padding(Aside, Inset, end, Inset).clearAndSetSemantics { contentDescription = "$lead $words".run { shown(length) } },
        Arrangement.Center,
        Alignment.CenterHorizontally,
    ) {
        Text(
            words,
            Modifier.drawWithContent {
                drawContent()
                if (crossed > 0) drawLine(Ink, Offset(0f, center.y), Offset(size.width * crossed, center.y), Crossing.toPx(), StrokeCap.Round)
            },
            style = print,
        )
        if (lead.isNotEmpty()) {
            Text(lead, style = MaterialTheme.typography.run { if (isLarge) labelLarge else labelMedium }.copy(color = Ink.copy(alpha = 0.75f), lineHeight = 1.1.em, textAlign = TextAlign.Center))
        }
    }
}
