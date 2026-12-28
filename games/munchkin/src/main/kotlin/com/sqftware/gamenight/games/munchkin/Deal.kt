package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Seat
import kotlin.random.Random

/** The table with [DEALT] cards of each deck in every hand, before anyone has laid any. */
fun dealt(players: Int, seed: Long, seconds: Int? = null, listens: Boolean = false, sharesWins: Boolean = false): Table {
    val random = Random(seed)
    val (doors, treasures) = listOf(true, false).map { Stock(Card.deck(areDoors = it).shuffled(random)) }
    val empty = Table(List(players) { Player() }, doors, treasures, Turn(Seat(0)), random.nextLong(), seconds, listens, sharesWins, Opening())

    return Doing(empty, emptyList()).apply { for (seat in empty.around()) dealTo(seat) }.table
}

/** A Hoard! is played as soon as its hand is picked up, and Divine Intervention is shown, for anyone to become a Cleric before it takes effect. */
private fun Doing.dealTo(seat: Seat) {
    val hand = (draw(areDoors = true, DEALT) + draw(areDoors = false, DEALT)).toMutableList()
    while (true) {
        val hoard = hand.firstOrNull { it.card == Card.HOARD } ?: break
        hand -= hoard
        hand += draw(areDoors = false, many = 3)
        discard(listOf(hoard))
    }

    val shown = hand.filter { it.card == Card.DIVINE_INTERVENTION }
    change(seat) { copy(hand = hand - shown.toSet()) }
    if (shown.isNotEmpty()) show(*shown.toTypedArray())
}
