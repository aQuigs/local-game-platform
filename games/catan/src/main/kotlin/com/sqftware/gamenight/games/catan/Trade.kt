package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.with
import com.sqftware.gamenight.table.without
import kotlinx.serialization.Serializable

/** The gold that the bank takes for a card, and how many it sells a player so in its part. */
private const val PRICE = 2
private const val PURCHASES = 2

/** What the mover asks for in return for the cards it has set out, the seats that have accepted that, and the one it was [putTo], which is to answer. */
@Serializable
data class Trade(val asked: List<Resource> = emptyList(), val accepted: Set<Seat> = emptySet(), val putTo: Seat? = null)

/** What the mover gives: the cards it has set out. */
val CatanState.given: List<Resource> get() = setOutBy(turn)

/** How many of [resource] [seat] gives the bank for one: 2 at a harbor of its own for it, 3 at any other harbor of its own, and otherwise 4, unless the scenario has better. Gold needs no harbor. */
fun CatanState.ratio(seat: Seat, resource: Resource): Int {
    if (resource == Resource.GOLD) return PRICE

    val harbors = harbors(seat).values

    return minOf(if (resource in harbors) 2 else if (null in harbors) 3 else 4, own.ratio(this, seat, resource))
}

/** Whether it is something for something else, none of it on both sides. */
val CatanState.isOffered: Boolean get() = given.isNotEmpty() && trade.asked.isNotEmpty() && trade.asked.none { it in given }

/** How many cards the mover has set out gold for. */
private val CatanState.buying get() = given.gold / PRICE

/** How many cards the mover has set out for a gold each. */
private val CatanState.selling get() = if (given.gold == 0 && trade.asked == given.map { Resource.GOLD }) given.size else 0

/** Whether the bank takes it: each resource given in whole groups at the mover's [ratio], one asked for each group, the bank has what is asked, and sells no more for gold than it does. Or it buys them for a gold each, if it does. */
val CatanState.isMaritime: Boolean get() {
    if (selling in 1..own.sales(turn) - sales) return true

    val groups = given.groupingBy { it }.eachCount()

    return isOffered && purchases + buying <= PURCHASES && groups.all { (resource, count) -> count % ratio(turn, resource) == 0 } &&
        groups.entries.sumOf { (resource, count) -> count / ratio(turn, resource) } == trade.asked.size && trade.asked.all { asked -> trade.asked.count(asked::equals) <= bank(asked) }
}

/** Whether the mover may trade with anyone but the bank, as only on its own turn. */
val CatanState.tradesWithAll: Boolean get() = partIn == null

/** Whether another [seat] than the mover may accept it, holding what is asked. */
fun CatanState.mayAccept(seat: Seat) = tradesWithAll && isOffered && seat !in trade.accepted && trade.asked.without(hand(seat)).isEmpty()

/** With what is set out or asked changed, which nobody has accepted or been asked yet. */
private fun CatanState.changed(asked: List<Resource> = trade.asked) = copy(trade = Trade(asked.sorted()))

/** With these [cards] of [seat]'s hand set out. */
fun CatanState.settingOut(seat: Seat, cards: List<Resource>) = holding(seat, hand(seat).without(cards)).copy(setOut = setOut.with(seat, (setOutBy(seat) + cards).sorted())).changed()

fun CatanState.takingBack(cards: List<Resource>) = gaining(turn, cards).copy(setOut = setOut.with(turn, given.without(cards))).changed()

fun CatanState.asking(resource: Resource) = changed(trade.asked + resource)

fun CatanState.unasked() = changed(emptyList())

/** With the offer put to [seat], which trades at once if it has accepted. */
fun CatanState.puttingTo(seat: Seat) = if (seat in trade.accepted) traded(seat) else copy(trade = trade.copy(putTo = seat), notice = Notice("asks ${seat.named} to trade", turn))

/** With the offer accepted by [seat], which trades at once if it was put to it. */
fun CatanState.accepting(seat: Seat) = if (seat == trade.putTo) traded(seat) else copy(trade = trade.copy(accepted = trade.accepted + seat))

fun CatanState.declining(seat: Seat) = copy(trade = trade.copy(putTo = null), notice = Notice("says no", seat))

/** The seats that trade with each other as [by] makes [move], or the one that does with the bank. */
fun CatanState.traders(by: Seat?, move: Move?): Set<Seat> = when {
    move == Say.bank -> setOf(turn)
    move is Move.Point && move.seat in trade.accepted -> setOf(turn, move.seat)
    by != null && by == trade.putTo && move != Say.no -> setOf(turn, by)
    else -> emptySet()
}

/** With the cards set out given to the bank, or to [seat], for what was asked. */
fun CatanState.traded(seat: Seat? = null): CatanState {
    val now = taking(trade.asked).copy(notice = Notice("trades with ${seat?.named ?: "the bank"}", turn))

    return if (seat == null) now.copy(purchases = purchases + buying, sales = sales + selling) else now.holding(seat, hand(seat).without(trade.asked) + given)
}

/** With the cards set out back in the mover's hand and nothing asked, as before building, buying, playing a card or ending the turn. */
fun CatanState.withdrawn() = taking(given)

/** With [cards] in the mover's hand for those it has set out, and nothing asked. */
private fun CatanState.taking(cards: List<Resource>) = gaining(turn, cards).copy(setOut = setOut.with(turn, emptyList()), trade = Trade())
