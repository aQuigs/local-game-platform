package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.platform.Seat
import org.junit.Assert.assertTrue

/** [state] once [seat] has made [move], which it must have been offered, and all that comes of it has happened. */
fun <S> Game<S>.making(state: S, seat: Seat, move: CardMove): S {
    val offered = legalMoves(state, seat)
    assertTrue("$seat may not make $move, only $offered", offered.any { it.covers(move) })

    return settled(play(state, seat, move))
}

private tailrec fun <S> Game<S>.settled(state: S): S = settled(onward(state) ?: return state)
