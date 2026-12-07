package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.sqftware.gamenight.R
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PilePlace
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.ui.cards.CARD_ASPECT
import com.sqftware.gamenight.ui.cards.CARD_CORNER
import com.sqftware.gamenight.ui.cards.PlayingCard
import com.sqftware.gamenight.ui.cards.spoken
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** How far a picked card stands out of its pile. */
internal val Lift = 10.dp

/** The ring around what can be touched, drawn twice as heavy around a card that is picked. */
internal val Ring = 2.dp

fun pileTag(id: PileId) = "pile:${id.name}:${id.seat?.index ?: "table"}"

fun cardTag(id: PileId, position: Int) = "card:${id.name}:${id.seat?.index ?: "table"}:$position"

/** A pile in its place, with any that lies over it, and the name of one that is squared up. */
@Composable
fun SpotPiles(spot: Spot, owner: SeatUi?, touches: Map<PileId, Touch>, card: Dp, step: Dp) {
    if (spot.vacant) {
        // Still there to be read out, which takes a size
        Box(Modifier.size(1.dp).pile(spot.pile, owner, touch = null, card))
        return
    }

    val width = card * spot.firstInCards + step * (spot.places - 1)

    @Composable
    fun Cards(pile: PileView, positions: List<Int>, modifier: Modifier) {
        val touch = touches[pile.id]

        Box(modifier.size(width, card * CARD_ASPECT).pile(pile, owner, touch, card)) {
            positions.forEachIndexed { at, position -> PileCard(pile, position, card, touch, Modifier.offset(x = (if (spot.fanned) card * PEEK else step) * at)) }

            if (pile.cards.isEmpty() && pile.place == PilePlace.AtSeat) {
                Box(Modifier.fillMaxSize().border(1.dp, LocalTableColors.current.slot, RoundedCornerShape(card * CARD_CORNER)))
            }
            if ((spot.named || spot.fanned) && pile.cards.size > 1) {
                // At the corner of what shows of it, if another pile lies over it
                Count(pile.cards.size, Modifier.width(if (spot.fanned) width else min(card, step)))
            }
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.height(card * spot.heightInCards)) {
            Cards(spot.pile, spot.shown, Modifier)

            spot.over?.let { over ->
                // With no cards of its own it must not lie in the way of those under it
                val clear = over.cards.isEmpty() && over.id !in touches

                Cards(over, over.cards.indices.toList(), if (clear) Modifier.padding(top = card * CARD_ASPECT) else Modifier.padding(top = card * PEEK))
            }
        }

        if (spot.named) {
            Text(spot.pile.label, Modifier.wrapContentSize(unbounded = true).readOutWithItsPile(), style = MaterialTheme.typography.labelSmall, softWrap = false)
        }
    }
}

/** What a pile is to a touch and to a screen reader, which is told whose it is, since every seat has one of the same name. */
@Composable
fun Modifier.pile(pile: PileView, owner: SeatUi?, touch: Touch?, card: Dp): Modifier {
    val holds = pluralStringResource(R.plurals.pile_described, pile.cards.size, pile.label, pile.cards.size)
    val described = if (owner == null) holds else stringResource(R.string.pile_owned, owner.name, holds)
    val ring = LocalTableColors.current.playable

    return testTag(pileTag(pile.id))
        // Read out as one thing, with the faces it shows, unless its cards are to be picked one by one
        .semantics(mergeDescendants = touch !is Touch.Cards) { contentDescription = described }
        .then(if (touch is Touch.Whole) Modifier.ringed(Ring, ring, card * CARD_CORNER).clickable(onClick = touch.onTouch) else Modifier)
}

/** The card at [position] in [pile]. Where cards are picked, one that no play holds is dimmed. */
@Composable
fun PileCard(pile: PileView, position: Int, width: Dp, touch: Touch?, modifier: Modifier = Modifier) {
    val card = pile.cards[position]
    val offer = (touch as? Touch.Cards)?.offer
    val playable = offer?.canPlay(pile.id, position) == true
    val lift = if (offer?.isPicked(pile.id, position) == true) Lift else 0.dp

    PlayingCard(
        card,
        width,
        modifier.offset(y = -lift).testTag(cardTag(pile.id, position)).then(if (offer?.canTouch(pile.id, position) == true) Modifier.picking(touch, pile.id, position, width) else Modifier),
        // A back says nothing its pile's count does not, unless it is to be picked
        said = if (card == null && !playable) null else card.spoken(),
        dimmed = offer != null && !playable,
    )
}

@Composable
private fun Modifier.picking(cards: Touch.Cards, pile: PileId, position: Int, width: Dp): Modifier {
    val picked = cards.offer.isPicked(pile, position)
    val state = stringResource(if (picked) R.string.card_picked else R.string.card_can_be_picked)
    val touching = stringResource(if (picked) R.string.card_put_back else R.string.card_pick)

    return ringed(if (picked) Ring * 2 else Ring, LocalTableColors.current.playable, width * CARD_CORNER)
        .semantics {
            stateDescription = state
            onClick(touching, action = null)
        }
        .toggleable(value = picked, role = Role.Checkbox, onValueChange = { cards.onTouch(position) })
}

/** Drawn outside, so that it hides nothing, such as the rank in a card's corner. */
private fun Modifier.ringed(width: Dp, color: Color, corner: Dp): Modifier = drawBehind {
    val stroke = width.toPx()

    drawRoundRect(
        color,
        topLeft = Offset(-stroke / 2, -stroke / 2),
        size = Size(size.width + stroke, size.height + stroke),
        cornerRadius = CornerRadius(corner.toPx() + stroke / 2),
        style = Stroke(stroke),
    )
}

/** For words on screen that a pile's own description says too. */
private fun Modifier.readOutWithItsPile() = semantics { hideFromAccessibility() }

/** How many cards a pile holds. On cards too small for it, it stands out past them. */
@Composable
private fun Count(cards: Int, modifier: Modifier) {
    Text(
        cards.toString(),
        modifier
            .wrapContentSize(Alignment.TopEnd, unbounded = true)
            .padding(2.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(horizontal = 6.dp, vertical = 1.dp)
            .readOutWithItsPile(),
        style = MaterialTheme.typography.labelSmall,
        softWrap = false,
    )
}
