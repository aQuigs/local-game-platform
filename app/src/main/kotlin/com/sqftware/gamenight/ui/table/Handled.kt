package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.node.Ref
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.round
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Handling
import com.sqftware.gamenight.table.PileView
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/** How long a card takes to where it is put in a hand, for everyone to see it go. The page's `handling.js` has these the same. */
internal const val HANDLED_MILLIS = 300

/** How far one that is up stands out, in widths of it, to be made out in a small hand across the table. */
internal const val UP = 0.35f

/** How much closer to its middle the cards of a fan lie that is closed. */
private const val CLOSED = 0.65f

/** The cards of a [pile] that is handled, as it [lies], each on its way to where that has it. A touch that does nothing else with one here is to [onLift] it. */
@Composable
internal fun HandledPieces(pile: PileView, lies: Handling, touch: Touch?, card: Dp, onLift: ((position: Int) -> Unit)?, at: Density.(Int) -> Offset) {
    val offer = (touch as? Touch.Pieces)?.offer
    val before = remember { Ref<Handling>() }
    val moved = remember(lies.order) { before.value?.let(lies::movedSince).orEmpty().also { before.value = lies } }

    lies.order.zip(lies.positions).forEachIndexed { index, (number, position) ->
        key(number) {
            val isUp = number in lies.up
            val way = Modifier.handled(index, lies.order.lastIndex, isUp && offer?.isPicked(pile.id, position) != true, number in moved, lies.isClosed, isOwn = onLift != null, card, at)

            PilePiece(pile, position, card, touch, if (onLift == null || pile.playsAtTouch || offer?.canTouch(pile.id, position) == true) way else way.lifting(isUp) { onLift(position) })
        }
    }
}

/**
 * The card at [index] of a hand that is handled, up to its [last], on its way to where it lies [at] that. One that was lifted gets all the way up, however soon
 * it is down again, and one that [isMoved] goes over the rest, which would otherwise hardly be told from its back. In a player's [own][isOwn] hand, what
 * their finger does is there at once, and one is up only as far as where it is picked.
 */
@Composable
private fun Modifier.handled(index: Int, last: Int, isUp: Boolean, isMoved: Boolean, isClosed: Boolean, isOwn: Boolean, card: Dp, at: Density.(Int) -> Offset): Modifier {
    val goes = tween<Float>(HANDLED_MILLIS)
    val lifts = if (isOwn) snap() else goes
    val high = if (isOwn) liftOf(card) else card * UP
    val slot by animateFloatAsState(index.toFloat(), if (isMoved) lifts else goes)
    val closed by animateFloatAsState(if (isClosed) CLOSED else 0f, goes)
    val up = remember { Animatable(if (isUp) 1f else 0f) }
    val over = remember { Animatable(0f) }

    LaunchedEffect(isUp) {
        if (!isUp && up.value > 0) up.animateTo(1f, lifts)
        up.animateTo(if (isUp) 1f else 0f, lifts)
    }
    LaunchedEffect(index) {
        if (isMoved && !isOwn) over.animateTo(1f, tween(HANDLED_MILLIS / 2))
        over.animateTo(0f, tween(HANDLED_MILLIS / 2))
    }

    return offset {
        // The hand may have fewer cards than as it set off
        val along = slot.coerceIn(0f, last.toFloat())
        val open = lerp(at(floor(along).toInt()), at(ceil(along).toInt()), along % 1)

        (lerp(open, (at(0) + at(last)) / 2f, closed) - Offset(0f, high.toPx() * max(up.value, over.value))).round()
    }
}

/** Touched to lift a card, or to put it down where it [isUp]. */
@Composable
private fun Modifier.lifting(isUp: Boolean, onLift: () -> Unit): Modifier {
    val state = stringResource(if (isUp) R.string.card_up else R.string.card_down)
    val touching = stringResource(if (isUp) R.string.piece_put_back else R.string.card_lift)

    return semantics {
        stateDescription = state
        onClick(touching, action = null)
    }.toggleable(isUp, interactionSource = null, indication = null) { onLift() }
}

/** What is [picked] of the hand that is handled here, by number, is up for everyone to see for as long as it is picked. */
@Composable
internal fun LiftPicked(picked: Set<Int>, onHandle: (change: (Handling) -> Handling) -> Unit) {
    var last by remember { mutableStateOf(emptySet<Int>()) }

    LaunchedEffect(picked) {
        if (picked != last) onHandle { it.put(up = it.up - last + picked) }
        last = picked
    }
}
