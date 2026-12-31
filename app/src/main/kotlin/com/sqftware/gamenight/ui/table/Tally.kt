package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.zIndex
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Tag
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.Picture
import com.sqftware.gamenight.ui.pieces.boardPictures
import com.sqftware.gamenight.ui.pieces.inkOn
import com.sqftware.gamenight.ui.pieces.look
import com.sqftware.gamenight.ui.pieces.paint
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** The height it takes over a pile. */
internal val TallyRoom = 76.dp

/** Whether the table has the height for a tally over a pile, as any has but on a phone on its side or under a printed board. */
internal val LocalTallyAbove = compositionLocalOf { false }

private const val BUMP = 1.5f

/** How large one is written on a card, in card widths, and at the least. */
private const val ON_CARD = 0.34f
private val Legible = 13.dp

/** At most, for what is beside so small a card, which is held to be read, not to be covered. */
private const val NO_WIDER = 0.75f

/** The corners of what is behind it, for how large it is written: as round as one line is high, however many it has. */
private const val ROUND = 0.7f

/** How large a word on a card is written, for how wide a letter of it may be, in card widths, and how much of its height is on the card. */
private const val WORD = 1.75f
private const val WORD_ON_CARD = 0.3f

/** How much of a sign hangs under its card. */
private const val SIGN_UNDER = 0.22f

/** The room that a word takes under its card, and that which place it is in takes over it, in card widths, and how large that is written. */
internal const val WORD_ROOM = 0.22f
internal const val PLACE_ROOM = 0.36f
internal const val HEADING_ROOM = 0.4f
private const val PLACE = 0.2f
private const val SMALL_PLACE = 0.25f
private const val HEADING = 0.24f
private const val SMALL_HEADING = 0.3f
private const val LONGEST_HEADING = 48

private val SmallestPlace = 11.dp
private val SmallestHeading = 14.dp

/** How high a line on a card is, for how large it is written. */
private const val LINE = 1.2f

/** Behind what says nothing of a color. */
private val PlainTag = Color(0xFF3B3F46)

/** Larger for a moment as it comes to say [words]. */
@Composable
fun Modifier.bumped(words: String): Modifier {
    val scale = remember { Animatable(1f) }

    LaunchedEffect(words) {
        scale.snapTo(BUMP)
        scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
    }

    return graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

/** What a pile comes to, to the right of it, or [above] it. */
@Composable
fun BoxScope.Tally(tally: String, above: Boolean) {
    if (tally.isEmpty()) return

    // No part of the pile's size, so that the pieces stay where they are as it grows, and under those that bounce
    val outside = if (above) {
        Modifier.align(Alignment.TopCenter).offset(y = -Gap * 4).height(0.dp).wrapContentSize(Alignment.BottomCenter, unbounded = true)
    } else {
        Modifier.align(Alignment.CenterEnd).offset(Gap * 2).width(0.dp).wrapContentSize(Alignment.CenterStart, unbounded = true)
    }

    Text(
        tally,
        Modifier.zIndex(-1f).then(outside).bumped(tally).semantics { liveRegion = LiveRegionMode.Polite },
        color = LocalTableColors.current.playable,
        style = MaterialTheme.typography.displayMedium,
        fontWeight = FontWeight.Bold,
        softWrap = false,
    )
}

/** How large what is told at the foot of a [card] so wide is, or by other parts of its width and a [least]. */
private fun lettering(card: Dp, part: Float = ON_CARD, least: Dp = Legible, most: Float = NO_WIDER) = max(card * part, min(least, card * most))

/** What cards come to, at their foot, since they may take all the width there is. */
@Composable
fun FootTally(tally: String, card: Dp, modifier: Modifier) {
    if (tally.isEmpty()) return
    val type = lettering(card)

    Text(
        tally,
        modifier.offset(y = Gap).wrapContentWidth(unbounded = true).bumped(tally).semantics { liveRegion = LiveRegionMode.Polite }.background(LocalTableColors.current.playable, RoundedCornerShape(type * ROUND)).padding(horizontal = min(Gap, type / 2)),
        color = MaterialTheme.colorScheme.onPrimary,
        fontSize = with(LocalDensity.current) { type.toSp() },
        lineHeight = 1.35.em,
        fontWeight = FontWeight.Bold,
        softWrap = false,
    )
}

/**
 * What everyone has been told of a [card] so wide that lies [over], in its lower left corner, which no card beside it covers and which says nothing that its upper one does not,
 * or for a word all along its foot, mostly under it. A sign is drawn in the middle of its foot, since fonts differ in what they make of one.
 */
@Composable
fun CardTag(tag: Tag, card: Dp, over: Modifier, modifier: Modifier) {
    val fill = tag.dye?.paint ?: PlainTag
    val large = lettering(card)
    boardPictures["TAG_${tag.text}"]?.let { return SignTag(it, tag.text, fill, large, over, modifier) }

    val type = if (tag.isWord) min(large, card * WORD / (tag.text.length + 1)) else large
    val (corner, lies) = if (tag.isWord) Alignment.BottomCenter to Modifier.offset(y = type * LINE * (1 - WORD_ON_CARD)).wrapContentWidth(unbounded = true) else Alignment.BottomStart to Modifier.offset(-Gap / 2, Gap / 2)
    val shape = RoundedCornerShape(type * ROUND)

    Box(over, corner) {
        Text(
            tag.text.shown(),
            // What fades it cuts it to where it lies, so only once it does
            lies.then(modifier).background(fill, shape).border(1.dp, Color.Black.copy(alpha = 0.6f), shape).padding(horizontal = type * 0.35f),
            color = inkOn(fill),
            fontSize = with(LocalDensity.current) { type.toSp() },
            lineHeight = LINE.em,
            fontWeight = FontWeight.Bold,
            softWrap = false,
        )
    }
}

@Composable
private fun SignTag(sign: Picture, said: String, fill: Color, width: Dp, over: Modifier, modifier: Modifier) = Box(over, Alignment.BottomCenter) {
    Picture(sign, Modifier.offset(y = width * SIGN_UNDER).then(modifier).size(width).background(fill, CircleShape).border(1.dp, LocalTableColors.current.cardFace, CircleShape).semantics { contentDescription = said }, inkOn(fill))
}

/** What is written over a pile of cards so wide, which may be wider than they are. */
@Composable
fun PileHeading(words: String, card: Dp, modifier: Modifier) = OverCards(LocalWording.current.of(words.shown(LONGEST_HEADING)), lettering(card, HEADING, SmallestHeading, SMALL_HEADING), modifier)

@Composable
private fun OverCards(words: String, size: Dp, modifier: Modifier) = Text(
    words,
    modifier.wrapContentSize(Alignment.TopCenter, unbounded = true),
    color = MaterialTheme.colorScheme.onBackground,
    fontSize = with(LocalDensity.current) { size.toSp() },
    lineHeight = LINE.em,
    fontWeight = FontWeight.Bold,
    softWrap = false,
)

/** Which place along the row of [pile] each is, from the [top] on over cards so wide that lie a [step] apart, with an outline where one is empty. */
@Composable
fun NumberedPlaces(pile: PileView, card: Dp, step: Dp, top: Dp) {
    val high = card * PLACE_ROOM

    for (place in 0 until pile.breadth) {
        OverCards(nth(place), lettering(card, PLACE, SmallestPlace, SMALL_PLACE), Modifier.offset(step * place, top).size(card, high))
        if (place in pile.gaps) Box(Modifier.offset(step * place, top + high).size(card, card * pile.kind.look.aspect).emptyPlace(pile, card, wide = Ring))
    }
}
