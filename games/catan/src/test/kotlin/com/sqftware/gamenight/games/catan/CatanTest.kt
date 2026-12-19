package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.without
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

class CatanTest : GameContract<CatanState>(Catan) {
    // Games are long
    override val seeds = 1L..1L

    override fun checks(playthrough: Playthrough<CatanState>) = super.checks(playthrough) + ::nobodySeesWhatAnotherSeatHoldsUntilItIsOver

    /** Checked here, as the random nights take a row of cards for one laid down for all to see, which another seat's development cards are not. */
    private fun nobodySeesWhatAnotherSeatHoldsUntilItIsOver(match: Match<CatanState>, told: String) {
        if (match.outcome != null) return

        for (seat in match.seats) {
            val held = (match.seats - seat).flatMap { listOf(Piles.hand(it), Piles.held(it)) }
            val seen = match.snapshot(seat).view.piles.filter { it.id in held }

            assertEquals(told, held.size, seen.size)
            assertTrue("$told: $seat sees $seen", seen.all { pile -> pile.pieces.all { it == null } })
        }
    }

    /** Any move, but never more cards at once than may be given. */
    override fun choose(snapshot: Snapshot, random: Random): Move = snapshot.moves.random(random).let { move ->
        if (move is Move.Play && move.most != null) move.copy(positions = move.positions.shuffled(random).take(random.nextInt(1, move.most!! + 1)).sorted()) else move
    }

    override fun next(match: Match<CatanState>, random: Random): Pair<Seat, Move> {
        val seat = match.able.random(random)

        return seat to match.state.sensibly(seat, match.snapshot(seat).moves, random)
    }
}

/**
 * A player that comes to the end, by the island and its own cards: it builds a city before a settlement, each where the numbers come up most, then
 * buys a development card, and builds a road toward a corner it could settle once it has none. It plays what it holds, robs others, trades with the
 * bank for what it lacks, and now and then offers the others a card for one, asking one of them or trading with whoever accepts.
 */
private fun CatanState.sensibly(seat: Seat, moves: List<Move>, random: Random): Move {
    val plays = moves.filterIsInstance<Move.Play>()
    fun builds(build: Build) = plays.filter { it.from == Piles.supply(seat) && it.positions == listOf(SUPPLIED.indexOf(build)) || it.from == Piles.placing(seat) && placing(seat) == build }
    fun hexAt(pile: PileId) = land.first { Piles.number(it) == pile }
    fun pips(pile: PileId) = allCorners.first { Piles.corner(it) == pile }.hexes.sumOf { hex -> island.numbers[hex]?.let { 6 - abs(7 - it) } ?: 0 }
    fun best(those: List<Move.Play>) = those.maxBy { pips(it.to) * 10 + random.nextInt(10) }
    fun opens(road: Move.Play) = allSides.first { Piles.side(it) == road.to }.ends.any { end -> end !in buildings && end.beside.none { it in buildings } }

    val aimed = (phase as? Phase.Placing)?.aimed?.let(Piles::corner)
    val roads = builds(Build.ROAD)
    val cards = plays.filter { it.from == Piles.held(seat) }
    val roll = moves.firstOrNull { it is Move.Roll }
    val buy = Move.Flip(Piles.deck, Piles.held(seat))

    return when {
        phase is Phase.Discarding -> plays.single().let { it.copy(positions = it.positions.shuffled(random).take(it.most!!).sorted()) }
        aimed != null -> builds(Build.SETTLEMENT).first { it.to == aimed }
        builds(Build.CITY).isNotEmpty() -> best(builds(Build.CITY))
        builds(Build.SETTLEMENT).isNotEmpty() -> best(builds(Build.SETTLEMENT))
        phase == Phase.Robbing -> plays.maxBy { play -> hexAt(play.to).corners.sumOf { buildings[it]?.let { building -> if (building.seat == seat) -5 else 1 } ?: 0 } * 10 + random.nextInt(10) }
        cards.isNotEmpty() && random.nextInt(3) == 0 -> cards.random(random)
        roll != null -> roll
        buy in moves -> buy
        roads.isNotEmpty() && (phase !is Phase.Playing || settlementCorners(seat).isEmpty() && random.nextInt(2) == 0) -> roads.filter(::opens).ifEmpty { roads }.random(random)
        seat == turn && phase == Phase.Playing -> trading(seat, moves, random)
        else -> moves.random(random)
    }
}

/** Toward what it means to build next: with the bank where it has enough to spare, or with the others now and then, and otherwise it ends its turn. */
private fun CatanState.trading(seat: Seat, moves: List<Move>, random: Random): Move {
    val target = when {
        buildings.containsValue(Building(seat)) && left(seat, Build.CITY) > 0 -> Build.CITY
        settlementCorners(seat).isNotEmpty() && left(seat, Build.SETTLEMENT) > 0 -> Build.SETTLEMENT
        deck.isNotEmpty() -> Build.DEVELOPMENT
        else -> Build.ROAD
    }
    val all = hand(seat) + given
    val missing = target.cost.without(all)
    val spare = all.without(target.cost)
    val tradable = Resource.entries.firstOrNull { resource -> spare.count(resource::equals) >= ratio(seat, resource) }
    val setOut = moves.filterIsInstance<Move.Play>().firstOrNull { it.to == Piles.setOut(seat) }

    return when {
        Say.bank in moves -> Say.bank
        trade.accepted.isNotEmpty() -> Move.Point(trade.accepted.first())
        isOffered && trade.putTo == null && random.nextBoolean() -> moves.filterIsInstance<Move.Point>().random(random)
        given.isNotEmpty() && trade.asked.isEmpty() && missing.isNotEmpty() -> Move.Flip(Piles.stack(missing.first()), Piles.stack(missing.first()))
        given.isEmpty() && setOut != null && missing.isNotEmpty() && tradable != null -> setOut.copy(positions = hand(seat).indices.filter { hand(seat)[it] == tradable }.take(ratio(seat, tradable)))
        given.isEmpty() && setOut != null && missing.isNotEmpty() && spare.isNotEmpty() && random.nextInt(20) == 0 -> setOut.copy(positions = listOf(hand(seat).indexOf(spare.random(random))))
        else -> endTurn
    }
}
