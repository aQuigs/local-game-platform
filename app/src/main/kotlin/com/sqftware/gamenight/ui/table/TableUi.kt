package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.platform.Seat

/**
 * A seat as the table shows it. [here] is a seat played on this device, whose piles can be touched, and [away] one whose
 * player's device has lost its line.
 */
data class SeatUi(val seat: Seat, val name: String, val toAct: Boolean, val here: Boolean, val away: Boolean = false)

/**
 * Everything the table draws, with the [moves] each seat played on this device is offered, of which it can make those that
 * are [live], and the [peek] it takes to see its hand, if any. On [isDeal], see [Snapshot][com.sqftware.gamenight.platform.Snapshot.isDeal].
 */
data class TableUi(
    val view: TableView,
    val seats: List<SeatUi>,
    val moves: Map<Seat, List<CardMove>>,
    val holdup: Holdup? = null,
    val live: Map<Seat, List<CardMove>> = moves,
    val peek: Peek? = null,
    val isDeal: Boolean = false,
)

/** How a pile answers a touch. */
sealed interface Touch {
    /** The whole pile is touched, to make the one move that can mean, or to lift it. */
    class Whole(val lifted: Boolean = false, val onTouch: () -> Unit) : Touch

    /** Its cards are touched one by one, each picked or put back as [offer] allows. */
    class Cards(val offer: Offer, val onTouch: (position: Int) -> Unit) : Touch
}

/** What each seat played on this device is offered, how that has the piles answer a touch, and how a seat chooses a bid or a score, or makes a move. */
class Touches(val offers: Map<Seat, Offer>, val piles: Map<PileId, Touch>, val onChoose: (Seat, CardMove?) -> Unit, val onMove: (Seat, CardMove) -> Unit)

@Composable
fun rememberTouches(ui: TableUi, onMove: (Seat, CardMove) -> Unit): Touches {
    val picked = remember { mutableStateMapOf<Seat, Pick>() }
    val chosen = remember { mutableStateMapOf<Seat, CardMove>() }
    fun offer(seat: Seat) = Offer(ui.view, ui.moves[seat].orEmpty(), picked[seat], ui.live[seat].orEmpty(), chosen[seat])
    val offers = ui.seats.filter { it.here }.associate { it.seat to offer(it.seat) }

    // A pick the table has dropped stays dropped, rather than coming back should its cards be offered again. So does what
    // was chosen, but not while its hand is only hidden: its turn is not over
    SideEffect {
        offers.forEach { (seat, offer) ->
            if (offer.pick == null) picked.remove(seat)
            if (chosen[seat] !in ui.moves[seat].orEmpty() && ui.peek?.isOpen != false) chosen.remove(seat)
        }
    }

    // Worked out from what is picked as the touch lands: two may land before the table is drawn again
    fun pick(seat: Seat, touched: Offer.() -> Pick?) {
        offer(seat).touched()?.let { picked[seat] = it } ?: picked.remove(seat)
    }

    val bySeat = offers.map { (seat, offer) ->
        // Where a pick can go is touched for that alone, even before it can go there
        val picks = (offer.sources - offer.ready.keys).map { pile ->
            pile to Touch.Cards(offer) { position -> offer(seat).swap(pile, position)?.let { onMove(seat, it) } ?: pick(seat) { touch(pile, position) } }
        }
        val lifts = (offer.lifts - offer.ready.keys).map { pile -> pile to Touch.Whole(lifted = offer.pick?.from == pile) { pick(seat) { lift(pile) } } }
        val wholes = offer.touches.map { (pile, move) -> pile to Touch.Whole { onMove(seat, move) } }

        (picks + lifts + wholes).toMap()
    }

    // A touch on a pile that several seats here may touch, as each may slap it, would not say whose it was
    val piles = bySeat.flatMap { it.toList() }.groupBy({ it.first }, { it.second }).filterValues { it.size == 1 }.mapValues { it.value.single() }

    fun choose(seat: Seat, move: CardMove?) {
        if (move == null) chosen.remove(seat) else chosen[seat] = move
    }

    return Touches(offers, piles, ::choose) { seat, move ->
        // A score was chosen for the dice as they lay
        if (move is CardMove.Roll) choose(seat, null)
        onMove(seat, move)
    }
}
