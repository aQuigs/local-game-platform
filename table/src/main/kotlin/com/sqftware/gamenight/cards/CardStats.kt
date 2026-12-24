package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stat
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.sum

/** The cards that a seat played from what is its own. */
fun <S> cardsPlayed(label: String = "Cards played"): Stat<S> = sum(label) { seat ->
    (moveOf(seat) as? Move.Play)?.takeIf { it.from.seat == seat && it.to.seat != seat }?.positions?.size
}

/** Those that [seat] played by this, if it did any. */
fun <S, C : Piece> Change<S>.playedBy(seat: Seat, table: (S) -> TableOf<C>): List<C> =
    (moveOf(seat) as? Move.Play)?.run { positions.map { table(before)[from][it] } }.orEmpty()

/** The cards that left the pile [from] as a seat moved, as they do where it draws or is dealt back up. */
fun <S> cardsDrawn(from: PileId, label: String = "Cards drawn", table: (S) -> TableOf<*>): Stat<S> = sum(label) { seat ->
    if (this.seat == seat) (table(before)[from].size - table(after)[from].size).coerceAtLeast(0) else 0
}

fun <S> tricksTaken(tricks: (S) -> Tricks?): Stat<S> = count("Tricks taken") { seat -> starts { tricks(it)?.winner == seat } }

/** How many tricks [seat] took in the hand that this ends, if it ends one that it played. */
fun <S> Change<S>.takenInHand(seat: Seat, tricks: (S) -> Tricks): Int? = if (starts { tricks(it).over }) tricks(after).run { if (seat in playing) taken(seat) else null } else null
