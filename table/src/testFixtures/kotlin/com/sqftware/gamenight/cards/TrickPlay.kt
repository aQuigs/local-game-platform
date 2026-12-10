package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making

/** [state] once the cards written, as in `"2C KC"`, have been played to tricks in that order, each by the seat that holds it. A trick is collected before the next is led. */
fun <S> CardGame<S>.playing(state: S, text: String): S = cards(text).fold(state) { before, card ->
    val now = collecting(before)
    val seat = checkNotNull(table(now).ids.single { it.name == "hand" && card in table(now)[it] }.seat)

    making(now, seat, Move.Play(Tricks.hand(seat), listOf(table(now)[Tricks.hand(seat)].indexOf(card)), Tricks.played(seat)))
}

/** [state] once its winner has collected the trick on the table, if it has one. */
private fun <S> CardGame<S>.collecting(state: S): S {
    val winner = table(state).ids.mapNotNull { it.seat }.firstOrNull { seat -> legalMoves(state, seat).any { it.collects } }

    return if (winner == null) state else making(state, winner, legalMoves(state, winner).single { it.collects })
}

val Move.collects: Boolean get() = this == (this as? Move.Say)?.let { collect(it.at) }

/** The cards of its hand that [seat] is offered to play, once any trick that has been won is collected. */
fun <S> CardGame<S>.playable(state: S, seat: Seat): Set<Card> =
    legalMoves(collecting(state), seat).filterIsInstance<Move.Play>().flatMap { it.positions }.map(table(state)[Tricks.hand(seat)]::get).toSet()

/** What [seat] is offered to say, in order. */
fun <S> CardGame<S>.sayable(state: S, seat: Seat): List<String> = legalMoves(state, seat).map { (it as Move.Say).word }
