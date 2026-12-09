package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.round
import com.sqftware.gamenight.R
import com.sqftware.gamenight.cards.PieceKind
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.ui.cards.CARD_ASPECT
import com.sqftware.gamenight.ui.cards.CARD_CORNER
import com.sqftware.gamenight.ui.cards.DIE_CORNER
import com.sqftware.gamenight.ui.cards.PieceFace
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** How far a picked card stands out of its pile. */
internal val Lift = 10.dp

/** The ring around what can be touched, drawn twice as heavy around a card that is picked. */
internal val Ring = 2.dp

/** How far a die turns as it comes to rest, in degrees, and how long the first of them takes. */
private const val TUMBLE = 540f
private const val TUMBLE_MILLIS = 400

fun pileTag(id: PileId) = "pile:${id.name}:${id.seat?.index ?: "table"}"

fun cardTag(id: PileId, position: Int) = "card:${id.name}:${id.seat?.index ?: "table"}:$position"

/** A pile in its place, with any that lie over it or around it, in so much [height], and the name of one that is squared up, of which so much is [showing]. */
@Composable
fun SpotPiles(spot: Spot, owner: SeatUi?, touches: Map<PileId, Touch>, card: Dp, height: Dp, step: Dp, showing: Dp) {
    if (spot.vacant && spot.pile.id !in touches) {
        // Still there to be read out, which takes a size
        Box(Modifier.size(1.dp).pile(spot.pile, owner, touch = null, card))
        return
    }

    val width = card * spot.firstInCards + step * (spot.places - 1)
    val flight = LocalFlight.current
    // What a squared-up pile shows until the card that is on its way to its top lands
    val under = if (spot.stacked && flight.isUnderWay) spot.pile.cards.indices.lastOrNull { !flight.isArriving(CardPlace(spot.pile.id, it)) } else null

    @Composable
    fun Row(pile: PileView, positions: List<Int>, modifier: Modifier) {
        val places = pile.places

        fun Density.at(index: Int) = when {
            spot.stacked || spot.heaped -> Offset.Zero
            spot.isDice -> spot.dieAt(index).let { Offset((step * it.x).toPx(), (card * (1 + DICE_APART) * it.y).toPx()) }
            else -> Offset((step * places[index]).toPx(), 0f)
        }

        PileCards(pile, positions, owner, touches[pile.id], card, modifier.size(width, card * spot.high), countedIn = showing.takeIf { spot.stacked }, at = { at(it) })
    }

    @Composable
    fun Own(modifier: Modifier = Modifier) = Row(spot.pile, (listOfNotNull(under) + spot.shown).distinct(), modifier.slot(spot.pile, card))

    if (spot.around.isNotEmpty()) {
        Box(Modifier.size(card * spot.widthInCards, card * spot.heightInCards), Alignment.Center) {
            fun at(middle: Offset) = (middle - spot.bounds.center).let { Modifier.absoluteOffset(card * it.x, card * it.y) }

            Own(at(Offset.Zero))
            for (spoke in spot.around) {
                // As long as it is, whatever room there would be for it unturned
                val column = at(spoke.middle).rotate(spoke.turn).requiredSize(card, card * spoke.length).slot(spoke.pile, card)

                PileCards(spoke.pile, spoke.pile.cards.indices.toList(), owner, touches[spoke.pile.id], card, column, countedIn = null, at = { Offset(0f, (card * spoke.start(it)).toPx()) })
            }
        }
        return
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(max(width, card * spot.widthInCards), height), if (spot.over == null) Alignment.Center else Alignment.TopStart) {
            if (spot.held) {
                Hand(spot, owner, touches[spot.pile.id], card, width)
            } else {
                Own()
            }

            spot.over?.let { over ->
                // With no cards of its own it must not lie in the way of those under it
                val clear = over.cards.isEmpty() && over.id !in touches

                Row(over, over.cards.indices.toList(), Modifier.padding(top = card * if (clear) CARD_ASPECT else spot.peek))
            }
        }

        if (spot.named) {
            // On a heap there is no telling where a count would be clear of its cards
            val count = spot.pile.cards.size.takeIf { spot.heaped && it > 1 }

            Text(listOfNotNull(spot.pile.label, count).joinToString(" "), Modifier.wrapContentSize(unbounded = true).readOutWithItsPile(), style = MaterialTheme.typography.pileName, softWrap = false)
        }
    }
}

/** The outline of a card, where there is none. */
@Composable
private fun Modifier.slot(pile: PileView, card: Dp): Modifier =
    if (pile.cards.isEmpty()) border(1.dp, LocalTableColors.current.slot, RoundedCornerShape(card * CARD_CORNER)) else this

/** A pile's cards at these [positions] in it, the first of them lying [at] 0, and so on. */
@Composable
fun PileCards(pile: PileView, positions: List<Int>, owner: SeatUi?, touch: Touch?, card: Dp, modifier: Modifier, countedIn: Dp?, at: Density.(Int) -> Offset) {
    Box(modifier.pile(pile, owner, touch, card)) {
        positions.forEachIndexed { index, position -> PileCard(pile, position, card, touch, Modifier.offset { at(index).round() }) }

        when {
            countedIn == null -> Unit
            pile.kind == PieceKind.DIE -> if (pile.cards.isNotEmpty()) DiceCount(pile.cards.size, Modifier.align(Alignment.CenterStart))
            pile.cards.size > 1 -> Count(pile.cards.size, Modifier.width(countedIn))
        }

        Stake(pile, owner, card, Modifier.align(Alignment.BottomStart))
    }
}

/** What a pile is to a touch and to a screen reader, which is told whose it is, since every seat has one of the same name. */
@Composable
fun Modifier.pile(pile: PileView, owner: SeatUi?, touch: Touch?, card: Dp): Modifier {
    // A pile whose game gives it no name is only counted
    val holds = pluralStringResource(if (pile.kind == PieceKind.DIE) R.plurals.dice_described else R.plurals.pile_described, pile.cards.size, pile.label, pile.cards.size).removePrefix(", ")
    val described = if (owner == null) holds else stringResource(R.string.pile_owned, owner.name, holds)

    return testTag(pileTag(pile.id))
        .drawnAs(pile.id)
        // Read out as one thing, with the faces it shows, unless its cards are to be picked one by one
        .semantics(mergeDescendants = touch !is Touch.Cards) { contentDescription = described }
        .then(if (touch is Touch.Whole) Modifier.touched(touch, pile, card) else Modifier)
}

@Composable
private fun Modifier.touched(whole: Touch.Whole, pile: PileView, card: Dp): Modifier {
    val picked = stringResource(R.string.card_picked)

    // A heap can be touched wherever its cards may lie, though it counts as no larger than one
    val touching = if (pile.ringedCard != null) {
        Modifier
            .requiredSize(card * HeapSize.width, card * HeapSize.height)
            .clickable(interactionSource = null, indication = null, onClick = whole.onTouch)
            .wrapContentSize()
            .size(card, card * CARD_ASPECT)
    } else {
        Modifier.clickable(onClick = whole.onTouch)
    }

    return offset(y = if (whole.lifted) -Lift else 0.dp)
        .then(if (pile.ringedCard == null) Modifier.ringed(whole, card) else Modifier)
        .semantics { if (whole.lifted) stateDescription = picked }
        .then(touching)
}

@Composable
private fun Modifier.ringed(whole: Touch.Whole, card: Dp) = ringed(if (whole.lifted) Ring * 2 else Ring, LocalTableColors.current.playable, card * CARD_CORNER)

/** The card that is ringed for the whole of its pile. A heap lies every which way, and no ring goes around it. */
private val PileView.ringedCard: Int? get() = cards.indices.lastOrNull().takeIf { layout == PileLayout.HEAP }

/** The card at [position] in [pile]. Where cards are picked, one that no play holds is dimmed. */
@Composable
fun PileCard(pile: PileView, position: Int, width: Dp, touch: Touch?, modifier: Modifier = Modifier) {
    val card = pile.cards[position]
    val offer = (touch as? Touch.Cards)?.offer
    val playable = offer?.canPlay(pile.id, position) == true
    val lift = if (offer?.isPicked(pile.id, position) == true) Lift else 0.dp
    val lean = pile.lean(position)

    PieceFace(
        card,
        pile.kind,
        width,
        modifier
            .offset(width * lean, width * lean * -0.8f - lift)
            .drawnAs(CardPlace(pile.id, position))
            .testTag(cardTag(pile.id, position))
            .then(if (offer?.canTouch(pile.id, position) == true) Modifier.picking(touch, pile, position, width) else Modifier)
            .rotate(lean * 60)
            .tumbling(pile, position)
            .then(if (touch is Touch.Whole && position == pile.ringedCard) Modifier.ringed(touch, width) else Modifier),
        // A back says nothing its pile's count does not, unless it is to be picked
        speaks = card != null || playable,
        dimmed = position in pile.faded || offer != null && !playable,
    )
}

/** A die seen once it has been rolled tumbles to rest, every other one the other way and each a little after the last. */
@Composable
private fun Modifier.tumbling(pile: PileView, position: Int): Modifier {
    val flight = LocalFlight.current
    if (CardPlace(pile.id, position) !in flight.rolled || pile.cards[position] == null) return this

    val turn = remember(flight) { Animatable(if (position % 2 == 0) TUMBLE else -TUMBLE) }
    LaunchedEffect(turn) { turn.animateTo(0f, tween(TUMBLE_MILLIS + TUMBLE_MILLIS / 4 * position, easing = LinearOutSlowInEasing)) }

    return graphicsLayer { rotationZ = turn.value }
}

@Composable
private fun Modifier.picking(cards: Touch.Cards, pile: PileView, position: Int, width: Dp): Modifier {
    val picked = cards.offer.isPicked(pile.id, position)
    val corner = width * if (pile.kind == PieceKind.DIE) DIE_CORNER else CARD_CORNER
    val state = stringResource(if (picked) R.string.card_picked else R.string.card_can_be_picked)
    val touching = stringResource(if (picked) R.string.card_put_back else R.string.card_pick)

    return ringed(if (picked) Ring * 2 else Ring, LocalTableColors.current.playable, corner)
        .semantics {
            stateDescription = state
            onClick(touching, action = null)
        }
        .toggleable(value = picked, role = Role.Checkbox, onValueChange = { cards.onTouch(position) })
}

/** Drawn outside, so that it hides nothing, such as the rank in a card's corner. */
internal fun Modifier.ringed(width: Dp, color: Color, corner: Dp): Modifier = drawBehind {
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

/** How many dice one stands for, to the left of it: a die has no corner to spare. */
@Composable
private fun DiceCount(dice: Int, modifier: Modifier) {
    val beside = Modifier.offset(-Gap).width(0.dp).wrapContentWidth(Alignment.End, unbounded = true)

    Text(stringResource(R.string.dice_count, dice), modifier.then(beside).readOutWithItsPile(), style = MaterialTheme.typography.headlineLarge, softWrap = false)
}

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
        style = MaterialTheme.typography.pileName,
        softWrap = false,
    )
}
