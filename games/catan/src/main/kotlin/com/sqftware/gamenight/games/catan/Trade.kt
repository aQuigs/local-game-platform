package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.with
import com.sqftware.gamenight.table.without

/** What the mover asks for in return for the cards it has set out, and the seats that have accepted that. */
data class Trade(val asked: List<Resource> = emptyList(), val accepted: Set<Seat> = emptySet())

/** What the mover gives: the cards it has set out. */
val CatanState.given: List<Resource> get() = setOutBy(turn)

/** The cards set out and those asked for, which an acceptance answers. */
val CatanState.offer get() = given to trade.asked

/** How many of [resource] [seat] gives the bank for one: 2 at a harbor of its own for it, 3 at any other harbor of its own, and otherwise 4. */
fun CatanState.ratio(seat: Seat, resource: Resource): Int {
    val own = island.harbors.filterKeys { side -> side.ends.any { buildings[it]?.seat == seat } }.values

    return when {
        resource in own -> 2
        null in own -> 3
        else -> 4
    }
}

/** Whether it is something for something else, none of it on both sides. */
val CatanState.isOffered: Boolean get() = given.isNotEmpty() && trade.asked.isNotEmpty() && trade.asked.none { it in given }

/** Whether the bank takes it: each resource given in whole groups at the mover's [ratio], one asked for each group, and the bank has what is asked. */
val CatanState.isMaritime: Boolean get() {
    val groups = given.groupingBy { it }.eachCount()

    return isOffered && groups.all { (resource, count) -> count % ratio(turn, resource) == 0 } &&
        groups.entries.sumOf { (resource, count) -> count / ratio(turn, resource) } == trade.asked.size && trade.asked.all { asked -> trade.asked.count(asked::equals) <= bank(asked) }
}

/** Whether [seat] may accept it, holding what is asked. */
fun CatanState.mayAccept(seat: Seat) = seat != turn && isOffered && seat !in trade.accepted && trade.asked.without(hand(seat)).isEmpty()

/** With what is set out or asked changed, which no acceptance answers any longer. */
private fun CatanState.changed(asked: List<Resource> = trade.asked) = copy(trade = Trade(asked.sorted()))

/** With the cards at [positions] of [seat]'s hand set out. */
fun CatanState.settingOut(seat: Seat, positions: List<Int>): CatanState {
    val cards = positions.map(hand(seat)::get)

    return holding(seat, hand(seat).without(cards)).copy(setOut = setOut.with(seat, (setOutBy(seat) + cards).sorted())).changed()
}

fun CatanState.takingBack(positions: List<Int>): CatanState {
    val cards = positions.map(given::get)

    return holding(turn, hand(turn) + cards).copy(setOut = setOut.with(turn, given.without(cards))).changed()
}

fun CatanState.asking(resource: Resource) = changed(trade.asked + resource)

fun CatanState.unasked() = changed(emptyList())

/** With the cards set out given to the bank, or to [seat], for what was asked. */
fun CatanState.traded(seat: Seat? = null): CatanState {
    val now = holding(turn, hand(turn) + trade.asked).copy(setOut = setOut.with(turn, emptyList()), trade = Trade())
    val notice = Notice(if (seat == null) "trades with the bank" else "trades with ${seat.named}", turn)

    return (if (seat == null) now else now.holding(seat, hand(seat).without(trade.asked) + given)).copy(notice = notice)
}

/** With the cards set out back in the mover's hand and nothing asked, as before building, buying, playing a card or ending the turn. */
fun CatanState.withdrawn() = holding(turn, hand(turn) + given).copy(setOut = setOut.with(turn, emptyList()), trade = Trade())
