package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.Choice
import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.platform.Seat
import org.junit.Assert.assertEquals

/** What a match would have [seat] choose from. */
fun <S> Game<S>.offered(state: S, seat: Seat): List<Choice<S>> = if (outcome(state) == null && onward(state) == null) choices(state, seat) else emptyList()

fun <S> Game<S>.legalMoves(state: S, seat: Seat): List<CardMove> = offered(state, seat).map { it.move }

/** [state] once [seat] has made [move], which it must have been offered. */
fun <S> Game<S>.play(state: S, seat: Seat, move: CardMove): S {
    val offered = offered(state, seat)
    val covering = offered.filter { it.move.covers(move) }
    assertEquals("$seat makes $move, offered ${offered.map { it.move }}: choices that cover it", 1, covering.size)

    return covering.single().effect(move)
}

/** What [move] answers, if [seat] makes it. */
fun <S> Game<S>.prompt(state: S, seat: Seat, move: CardMove): Any? = offered(state, seat).single { it.move == move }.prompt

/** As [play], once all that comes of it has happened. */
fun <S> Game<S>.making(state: S, seat: Seat, move: CardMove): S = settled(play(state, seat, move))

private tailrec fun <S> Game<S>.settled(state: S): S = settled(onward(state) ?: return state)
