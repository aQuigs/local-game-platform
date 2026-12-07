package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.ui.cards.CARD_ASPECT
import kotlin.math.min
import kotlin.math.roundToInt

/** Cards in a hand overlap no further than this much of a card apart, and scroll once that is not enough. */
private const val CLOSEST = 0.45f

/** The near seat's hand, in rank order whatever order it came in. Each card keeps its own position, which is what a move names. */
@Composable
fun Hand(pile: PileView, owner: SeatUi, touch: Touch?, modifier: Modifier) {
    val faces = pile.cards.filterNotNull()
    val order = if (faces.size == pile.cards.size) faces.indices.sortedWith(compareBy({ faces[it].rank }, { faces[it].suit })) else pile.cards.indices.toList()

    BoxWithConstraints(modifier.fillMaxWidth(), Alignment.BottomCenter) {
        // For a moment after an empty hand is filled, this is still the room it had when empty
        val card = min(TableCard, (maxHeight - Lift) / CARD_ASPECT).coerceAtLeast(1.dp)
        val last = order.lastIndex
        val step = if (last > 0) ((maxWidth - card) / last).coerceIn(card * CLOSEST, card + Gap) else 0.dp
        val scrolls = card + step * last > maxWidth
        val scroll = rememberScrollState()
        // In whole pixels, as each card is placed: a width rounded on its own can end a pixel short of the last card
        val reach = with(LocalDensity.current) { ((step * last).roundToPx() + card.roundToPx()).toDp() }

        if (scrolls && touch is Touch.Cards) {
            val density = LocalDensity.current
            val playable = order.indices.filter { touch.offer.canPlay(pile.id, order[it]) }

            // Only as these change, so that a player who then scrolls them out of view is left to
            LaunchedEffect(pile.cards, playable) { with(density) { scroll.showOneOf(playable, last, step.toPx(), card.toPx(), maxWidth.toPx()) } }
        }

        // With room at either end for the ring of a picked card, which a scrolled row would cut off
        Box(if (scrolls) Modifier.fadedAtTheEdges(scroll, MaterialTheme.colorScheme.background).horizontalScroll(scroll).padding(horizontal = Ring * 2) else Modifier) {
            Box(Modifier.size(reach, card * CARD_ASPECT + Lift).pile(pile, owner, touch, card)) {
                order.forEachIndexed { place, position -> PileCard(pile, position, card, touch, Modifier.offset(step * place, Lift)) }
            }
        }
    }
}

/** Scrolls to the first of [places], unless one of them is in view already or the player is scrolling. */
private suspend fun ScrollState.showOneOf(places: List<Int>, last: Int, step: Float, card: Float, width: Float) {
    val inView = value.toFloat()..value + width
    val seen = places.any { it * step in inView && it * step + (if (it == last) card else step) in inView }

    if (places.isEmpty() || seen || isScrollInProgress) {
        return
    }

    // To the middle, where what can be played after it shows too
    animateScrollTo((places.first() * step - (width - card) / 2).roundToInt().coerceAtLeast(0))
}

private fun Modifier.fadedAtTheEdges(scroll: ScrollState, background: Color): Modifier = drawWithContent {
    drawContent()

    val fade = 32.dp.toPx()

    fun fadeOut(from: Float, to: Float, beyond: Int) = drawRect(
        Brush.horizontalGradient(listOf(background.copy(alpha = 0f), background.copy(alpha = min(1f, beyond / fade))), startX = from, endX = to),
        topLeft = Offset(min(from, to), -Ring.toPx() * 2),
        size = Size(fade, size.height + Ring.toPx() * 4),
    )

    fadeOut(from = fade, to = 0f, beyond = scroll.value)
    fadeOut(from = size.width - fade, to = size.width, beyond = scroll.maxValue - scroll.value)
}
