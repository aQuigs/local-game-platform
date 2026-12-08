package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.Seat
import org.junit.Assert.assertTrue

/** [state] once [seat] has made [move], which it must have been offered. */
fun <S> CardGame<S>.making(state: S, seat: Seat, move: CardMove): S {
    val offered = legalMoves(state, seat)
    assertTrue("$seat may not make $move, only $offered", offered.any { covers(it, move) })

    return play(state, seat, move)
}
