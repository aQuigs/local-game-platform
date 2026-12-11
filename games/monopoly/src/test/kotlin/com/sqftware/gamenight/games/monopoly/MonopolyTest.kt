package com.sqftware.gamenight.games.monopoly

import com.sqftware.gamenight.table.Deed
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Snapshot
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MonopolyTest : GameContract<MonopolyState>(Monopoly) {
    // Games are long, and there are many sizes of table
    override val seeds = 1L..1L

    // Two who get rich together may play on forever, and nearly every other game is over long before this
    override val moveLimit = 30_000

    /** Any move, but far sooner one that makes sense: to buy, to build, to raise what is owed, and to get on with the turn. Trades bring colors together, at the seats that come first. */
    override fun choose(snapshot: Snapshot, random: Random): Move {
        val upTo = snapshot.weights().runningReduce(Int::plus)
        val at = random.nextInt(upTo.last())

        return snapshot.moves[upTo.indexOfFirst { at < it }]
    }

    private fun Snapshot.weights(): List<Int> {
        val owes = view.ask.startsWith("You owe")
        val owners = view.piles.filter { it.id.name == "deeds" }.flatMap { pile -> pile.pieces.map { (it as Deed).property to checkNotNull(pile.id.seat).index } }.toMap()
        val (whole, parted) = owners.keys.filter { property -> (property.group.properties - property).map(owners::get).distinct().singleOrNull().let { it != null && it <= owners.getValue(property) } }
            .partition { property -> property.group.properties.map(owners::get).distinct().size == 1 }
        val toBuildOn = whole.mapTo(mutableSetOf(), Piles::of)
        val toAskFor = view.piles.filter { it.faded.isNotEmpty() }.map { it.id } intersect parted.map(Piles::of).toSet()

        return moves.map { move ->
            when (move) {
                is Move.Take -> if (owes || move.from in toBuildOn) 10 else 1
                is Move.Flip -> if (move.from in toAskFor) 100 else 1
                is Move.Say -> when (move.word.substringBefore(' ')) {
                    "Sell", "Mortgage" -> if (owes) 100 else 1
                    "Deeds" -> if (owes) 100 else if (whole.any { it.isStreet }) 30 else 3
                    "Trade" -> if (parted.isNotEmpty() && !owes) 30 else 3
                    "Auction", "Done", "Cancel", "Decline" -> 30
                    else -> if (move == Say.pass || move.word.startsWith("$")) 1 else 100
                }
                else -> 100
            }
        }
    }

    @Test
    fun nobodyIsOverdrawnAndNoBuildingOrCardIsLost() = everyMatch { match, told ->
        assertTrue(told, match.state.players.all { it.cash >= 0 })
        assertTrue(told, match.state.housesLeft >= 0 && match.state.hotelsLeft >= 0)
        assertEquals(told, 32, match.state.piles.values.sumOf { it.size } + match.state.pardons.size)
    }
}
