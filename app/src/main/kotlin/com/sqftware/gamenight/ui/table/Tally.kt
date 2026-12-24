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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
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
import com.sqftware.gamenight.table.Tag
import com.sqftware.gamenight.ui.pieces.inkOn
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

/** How large what is told at the foot of a [card] so wide is. */
private fun lettering(card: Dp) = max(card * ON_CARD, min(Legible, card * NO_WIDER))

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

/** What everyone has been told of a [card] so wide that lies [over], in its lower left corner, which no card beside it covers and which says nothing that its upper one does not. */
@Composable
fun CardTag(tag: Tag, card: Dp, over: Modifier, modifier: Modifier) {
    val type = lettering(card)
    val fill = tag.dye?.paint ?: PlainTag
    val shape = RoundedCornerShape(type * ROUND)

    Box(over, Alignment.BottomStart) {
        Text(
            tag.text.shown(),
            modifier.offset(-Gap / 2, Gap / 2).background(fill, shape).border(1.dp, Color.Black.copy(alpha = 0.6f), shape).padding(horizontal = type * 0.35f),
            color = inkOn(fill),
            fontSize = with(LocalDensity.current) { type.toSp() },
            lineHeight = 1.2.em,
            fontWeight = FontWeight.Bold,
            softWrap = false,
        )
    }
}
