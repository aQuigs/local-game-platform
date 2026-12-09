package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.Seat

/** [state] once the cards written, as in `"2C KC"`, have been played to tricks in that order, each by the seat that holds it. */
fun <S> CardGame<S>.playing(state: S, text: String): S = cards(text).fold(state) { now, card ->
    val seat = checkNotNull(table(now).ids.single { it.name == "hand" && card in table(now)[it] }.seat)

    making(now, seat, CardMove.Play(Tricks.hand(seat), listOf(table(now)[Tricks.hand(seat)].indexOf(card)), Tricks.played(seat)))
}

/** The cards of its hand that [seat] is offered to play. */
fun <S> CardGame<S>.playable(state: S, seat: Seat): Set<Card> =
    legalMoves(state, seat).filterIsInstance<CardMove.Play>().flatMap { it.positions }.map(table(state)[Tricks.hand(seat)]::get).toSet()

/** What [seat] is offered to say, in order. */
fun <S> CardGame<S>.sayable(state: S, seat: Seat): List<String> = legalMoves(state, seat).map { (it as CardMove.Say).word }
