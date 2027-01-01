package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.ui.checkable
import com.sqftware.gamenight.ui.pieces.Ink
import com.sqftware.gamenight.ui.pieces.color
import com.sqftware.gamenight.ui.pieces.lines
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** How tall a strip is, for its width, where there is room. */
private const val TALL = 0.13f
private val Tallest = 60.dp
private val Between = 4.dp
private val Aside = 10.dp

/** A strip lower than this has what is told of its words beside them, not under them. */
private val Low = 24.dp

/** How much of any other strip is for what is told under its words. */
private const val TOLD = 0.38f

/** How long the line takes that is drawn through one that is crossed out, and how thick it is. As in the page's `style.css`. */
private const val CROSSING_MILLIS = 300
private val Crossing = 2.dp

private val Cut = RoundedCornerShape(3.dp)

/** How wide the end of a strip is that has a heart on it, and the heart. */
private val HeartRoom = 44.dp
private val HeartSize = 20.dp

/** So many strips of paper, one under another and all as tall, which leave what is drawn with them a third of the height. One word that is shown among letter dice is in large print. Those to like have a heart to touch, and once it is told how many like them, that beside one. */
internal fun paperStrips(count: Int) = Whole(aspect = TALL * count, share = 0.68f, isAsWide = true) { pile, ui, touches, modifier ->
    val isLarge = ui.view.piles.any { it.kind == PieceKind.LETTER_DIE }
    val touch = touches.piles[pile.id] as? Touch.Pieces
    val likes = touches.offers.values.flatMap { it.likes }.filter { it.pile == pile.id }.associateBy { it.position }
    val end = if (pile.liked != null || pile.likes.isNotEmpty()) HeartRoom else Aside

    BoxWithConstraints(modifier.testTag(pileTag(pile.id))) {
        // Anew for each height, since print made to fit keeps its size as its strip grows
        key(maxHeight) {
            val isLow = maxHeight / count < Low

            Column(Modifier.fillMaxSize(), Arrangement.spacedBy(Between, Alignment.CenterVertically)) {
                pile.pieces.forEachIndexed { index, piece ->
                    val isPicked = touch?.offer?.isPicked(pile.id, index) == true
                    val isOut = touch?.offer?.run { dims(pile.id) && !canPlay(pile.id, index) } == true
                    val touched = if (touch?.offer?.canTouch(pile.id, index) == true) Modifier.toPick(touch, pile, index) else Modifier
                    val ring = if (isPicked) Modifier.ringed(Ring * 2, LocalTableColors.current.playable, corner = 3.dp) else Modifier

                    if (piece is Phrase) Box(Modifier.weight(1f, fill = false).height(Tallest)) {
                        PaperStrip(piece, isLow, isLarge, end, Modifier.fillMaxSize().testTag(pieceTag(pile.id, index)).then(ring).alpha(if (isOut) 0.6f else 1f).then(touched))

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
private fun PaperStrip(phrase: Phrase, isLow: Boolean, isLarge: Boolean, end: Dp, modifier: Modifier) {
    val (lead, words) = phrase.lines()
    val style = MaterialTheme.typography.run { if (isLarge) titleLarge else bodyLarge }
    val crossed by animateFloatAsState(if (phrase.isCrossed) 1f else 0f, if (phrase.isCrossed) tween(CROSSING_MILLIS) else snap())

    @Composable
    fun Words(modifier: Modifier) = Text(
        words,
        modifier.drawWithContent {
            drawContent()
            if (crossed > 0) drawLine(Ink, Offset(0f, center.y), Offset(size.width * crossed, center.y), Crossing.toPx(), StrokeCap.Round)
        },
        style = style.copy(color = Ink, fontWeight = FontWeight.SemiBold, lineHeight = 1.1.em, textAlign = TextAlign.Center, lineBreak = LineBreak.Heading),
        maxLines = if (isLow) 1 else 2,
        autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = style.fontSize),
    )

    @Composable
    fun Told(modifier: Modifier) = Text(
        lead,
        modifier,
        style = MaterialTheme.typography.labelSmall.copy(color = Ink.copy(alpha = 0.75f), lineHeight = 1.1.em, textAlign = TextAlign.Center),
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = if (isLarge) 14.sp else 11.sp),
    )

    val paper = modifier.fillMaxWidth().shadow(2.dp, Cut).background(phrase.paper.color).padding(Aside, 1.dp, end, 1.dp).clearAndSetSemantics { contentDescription = "$lead $words".run { shown(length) } }

    if (isLow) {
        Row(paper, Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
            Words(Modifier.weight(1f, fill = false))
            if (lead.isNotEmpty()) Told(Modifier)
        }
    } else {
        Column(paper, Arrangement.Center, Alignment.CenterHorizontally) {
            Words(Modifier.weight(1 - TOLD, fill = false))
            if (lead.isNotEmpty()) Told(Modifier.weight(TOLD, fill = false))
        }
    }
}
