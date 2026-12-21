package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.GRAIN
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CaravansRulesTest {
    private fun desert(players: Int = 3, seed: Long = 1) = tale(Scenario.CARAVANS, players, seed)

    private val open = desert()
    private val oasis = open.box.layout.land[9]

    /** Where each caravan starts, clockwise from the upper right, and the corner of the oasis there. */
    private val starts = listOf(1, 3, 5).map { at -> oasis.corners[at] }.map { corner -> open.island.sidesAt(corner).single { oasis !in it.hexes } to corner }

    private val CatanState.places get() = caravans.places(island)

    /** With a camel on each of these paths, one after another. */
    private fun CatanState.camels(vararg on: Side) = on.fold(this) { state, side -> state.led { joined(side, places(island).getValue(side)) } }

    /** As the mover's part ends in which it has built, with these cards in every hand. */
    private fun CatanState.voting(vararg hands: String) = hands.foldIndexed(this) { at, state, cards -> state.holding(Seat(at), if (cards.isEmpty()) emptyList() else cards(cards)) }.led { copy(hasBuilt = true) }.plays(endTurn)

    /** Camels wherever chance has them, one after another until no more can come. */
    private fun led(seed: Long): Sequence<CatanState> {
        val random = Random(seed)

        return generateSequence(open) { state -> state.places.keys.randomOrNull(random)?.let { state.camels(it) } }
    }

    private val CatanState.asked get() = seats.single { moves(it).isNotEmpty() }

    /** Whoever is asked votes with so many of its cards. */
    private fun CatanState.votes(count: Int) = asked.let { seat ->
        if (count == 0) plays(Say.abstain, seat) else plays(moves(seat).filterIsInstance<Move.Play>().single().run { copy(positions = positions.take(count)) }, seat)
    }

    /** Or puts what it has to on a path. */
    private fun CatanState.points(at: Side) = asked.let { seat -> plays(Move.Play(Piles.placing(seat), listOf(0), Piles.path(at)), seat) }

    @Test
    fun theOasisLiesInTheMiddleAndTheRestAtRandom() {
        for (players in 3..6) for (seed in 1L..20L) {
            val start = Catan.start(players, Scenario.CARAVANS.told, seed)
            val land = start.box.layout.land
            val oases = if (players > 4) listOf(8, 21) else listOf(9)

            assertEquals(oases, land.indices.filter { start.island.terrain[land[it]] == Terrain.OASIS })
            assertEquals(land.size - oases.size, start.island.numbers.size)
            assertEquals(start.box.layout.first.counts.take(5), start.island.counts.take(5))
            assertEquals("no desert", 0, start.island.deserts.size)
            assertEquals(if (players > 4) 33 else 22, start.caravans.left)
            assertEquals("from each arrow", 3 * oases.size, start.places.size)
        }
    }

    @Test
    fun theRobberComesInWithTheFirstSevenAndNeverToTheOasis() {
        assertEquals(null, open.robber)
        assertEquals(open.island.land - oasis, open.robberTargets().toSet())

        val there = open.copy(robber = open.island.land.first())
        assertEquals(open.island.land - oasis - open.island.land.first(), there.robberTargets().toSet())
    }

    @Test
    fun caravansGoOnFromTheirLastCamelAndNeverBranch() {
        assertEquals(starts.associate { (side, corner) -> side to side.other(corner) }, open.places)

        val (side, corner) = starts.first()
        val one = open.camels(side)
        assertEquals("two paths on, and the other two starts", 4, one.places.size)
        assertEquals(open.island.sidesAt(side.other(corner)).toSet() - side, one.places.keys - starts.map { it.first }.toSet())

        for (seed in 1L..200L) {
            val all = led(seed).toList()

            assertTrue(all.all { it.places.size <= 6 })
            assertEquals("a camel each", all.indices.toList(), all.map { it.caravans.camels.size })
            assertTrue(all.last().run { caravans.left == 0 || places.isEmpty() })
        }

        assertTrue("one that comes back to the oasis goes along it", (1L..200L).any { seed -> led(seed).last().caravans.camels.keys.any { oasis in it.hexes } })
    }

    @Test
    fun twoCaravansThatMeetGoOnAsOne() {
        fun CatanState.meeting() = caravans.camels.values.groupingBy { it }.eachCount().filterValues { it == 2 }.keys.singleOrNull()
        val (met, on) = (1L..500L).firstNotNullOf { seed ->
            led(seed).firstNotNullOfOrNull { state -> state.meeting()?.let { corner -> state.places.keys.singleOrNull { corner in it.ends } }?.let { state to it } }
        }
        val corner = met.meeting()!!
        assertEquals("the one path left there", on.other(corner), met.places[on])

        val next = met.camels(on)
        assertTrue("and neither goes on from there", next.places.keys.none { corner in it.ends })
        assertEquals("but both from its end", met.places.keys - on + (met.island.sidesAt(on.other(corner)) - met.caravans.camels.keys - on), next.places.keys)
    }

    @Test
    fun aCamelComesOnlyOnceTheMoverHasBuiltASettlementOrACity() {
        val corner = oasis.corners[0]
        val road = open.island.sidesAt(corner).first()
        val start = open.laying(Build.ROAD, listOf(road)).holds(me, "brick lumber wool grain brick lumber")

        assertEquals("no vote without one", other, start.plays(endTurn).turn)
        assertFalse(start.plays(start.build(Build.ROAD, Piles.side(start.openSides(me, Build.ROAD).first()))).caravans.hasBuilt)

        val built = start.plays(start.build(Build.SETTLEMENT, Piles.corner(corner)))
        assertTrue(built.caravans.hasBuilt)
        assertEquals("at the end of its part", me, built.asked)

        val done = built.plays(endTurn).votes(0).points(starts.first().first)
        assertEquals(listOf(other, false, 21), listOf(done.turn, done.caravans.hasBuilt, done.caravans.left))
        assertFalse("nor in setup", Catan.start(3, Scenario.CARAVANS.told, 1).startedBy(me).run { places(Build.SETTLEMENT, Piles.corner(startCorners.first())) }.caravans.hasBuilt)
    }

    @Test
    fun everyoneVotesInTurnWithWoolAndGrain() {
        val first = open.voting("wool grain ore", "ore", "grain grain")
        assertEquals(me, first.asked)
        assertEquals("no ore", listOf(0, 1).map { listOf(WOOL, GRAIN).indexOf(first.hand(me)[first.moves(me).filterIsInstance<Move.Play>().single().positions[it]]) >= 0 }, listOf(true, true))

        val second = first.votes(1)
        assertEquals("nobody is told that it has none to vote with", other to listOf(Say.abstain), second.asked to second.moves(other))
        assertEquals(1, second.votes(me))

        val third = second.votes(0).votes(2)
        assertEquals("more than everyone else together", Seat(2), third.asked)

        val done = third.points(starts[1].first)
        assertEquals("the votes go back to the bank", listOf(2, 1, 0), done.hands.map { it.size })
        assertEquals(open.bank(GRAIN), done.bank(GRAIN) + done.hands.flatten().count(GRAIN::equals))
        assertEquals(Notice("places a camel", Seat(2)), done.notice)
        assertEquals(other, done.turn)

        assertEquals("nobody asks an empty hand", Seat(2), open.voting("", "", "ore").asked)
    }

    @Test
    fun everyoneSeesWhereTheCamelMayGoWhileTheyVoteOnIt() {
        fun CatanState.faint() = seats.map { viewer -> places.keys.filter { side -> seenBy(viewer).pile(Piles.next(side))?.faded == setOf(0) }.toSet() }.distinct().single()

        assertEquals("not before", emptySet<Side>(), open.faint())
        val bidding = open.voting("WOOL", "GRAIN", "")
        assertEquals(open.places.keys, bidding.faint())

        val (first, second) = open.places.keys.toList()
        val siding = bidding.votes(1).votes(1)
        assertEquals("but where a vote lies", open.places.keys - first, siding.points(at = first).faint())
        assertEquals("nor once it is there", emptySet<Side>(), siding.points(at = second).let { it.points(at = second) }.let(Catan::onward)!!.faint())
    }

    @Test
    fun whoeverBuiltDecidesWhereNobodyVotes() {
        val none = open.copy(turn = other).voting("ore", "ore", "ore")
        assertEquals("from whoever built", listOf(1, 2, 0).map(::Seat), generateSequence(none) { it.votes(0) }.take(3).map { it.asked }.toList())

        val decided = none.votes(0).votes(0).votes(0)
        assertEquals(other, decided.asked)
        assertTrue(decided.phase is Leading)
    }

    @Test
    fun theMostVotesForAPathPlaceTheCamel() {
        val (one, two, three) = starts.map { it.first }
        val voted = open.voting("wool wool wool", "wool wool", "grain grain").votes(3).votes(2).votes(2)
        assertTrue("3 of 7 are not the most", voted.phase is Siding)

        val both = voted.points(one).points(two).points(two)
        assertEquals("seen first", mapOf(me to one, other to two, Seat(2) to two), (both.phase as Counting).sides)
        assertEquals(two, Catan.onward(both)!!.caravans.camels.keys.single())

        val apart = voted.points(one).points(two).points(three)
        assertEquals("3 for one path are more than 2", one, Catan.onward(apart)!!.caravans.camels.keys.single())
    }

    @Test
    fun aTieGoesToTheMostVotesAndThenToWhoeverBuilt() {
        val (one, two, three) = starts.map { it.first }

        val most = Catan.onward(open.voting("grain", "wool wool", "grain").votes(1).votes(2).votes(1).points(one).points(two).points(one))!!
        assertEquals("2 votes each, and 2 of them are one player's", other, most.asked)
        assertEquals(three, most.points(three).caravans.camels.keys.single())

        val even = Catan.onward(open.copy(turn = Seat(2)).voting("grain", "wool", "ore").votes(0).votes(1).votes(1).points(one).points(two))!!
        assertEquals("even without a vote", Seat(2), even.asked)
    }

    @Test
    fun aRoadByACamelCountsTwice() {
        val (side, corner) = starts.first()
        val on = open.island.sidesAt(side.other(corner)).first { it != side }
        val roads = listOf(side, on) + generateSequence(on to on.ends.single { it !in side.ends }) { (last, at) -> open.island.sidesAt(at).first { it != last }.let { it to it.other(at) } }.drop(1).take(1).map { it.first }
        val start = open.laying(Build.ROAD, roads, other)
        assertEquals(3, start.longestRoad(other))

        val once = start.camels(side)
        assertEquals(4, once.longestRoad(other))

        val done = once.voting("ore", "ore", "ore").votes(0).votes(0).votes(0).points(on)
        assertEquals(5, done.longestRoad(other))
        assertEquals("on another's turn too", other, done.longest)
    }

    @Test
    fun aBuildingBetweenTwoCamelsIsWorthAPointMoreAndMayWin() {
        val (side, corner) = starts.first()
        val at = side.other(corner)
        val on = open.island.sidesAt(at).first { it != side }
        val start = open.camels(side).with(at to me)
        assertEquals("one camel does nothing", 1, start.publicPoints(me))

        fun CatanState.led() = voting("ore", "ore", "ore").votes(0).votes(0).votes(0).points(on)
        assertEquals(2, start.led().publicPoints(me))
        assertEquals(3, start.copy(buildings = mapOf(at to Building(me, isCity = true))).led().publicPoints(me))

        val cities = open.freeCorners.filter { it.hexes.none(at.hexes::contains) }.fold(emptyList<Corner>()) { all, each -> if (each.beside.none(all::contains)) all + each else all }.take(5)
        fun CatanState.near(seat: Seat) = copy(buildings = cities.associateWith { Building(seat, isCity = true) } + (at to Building(seat)))
        assertEquals("the vote is part of the turn", me, start.near(me).led().winner)
        assertEquals("anyone else wins once theirs comes", other, start.near(other).led().winner)
        assertEquals(null, start.near(Seat(2)).led().winner)
    }

    @Test
    fun withOnePlaceLeftNobodyVotes() {
        val single = (1L..2000L).firstNotNullOf { seed -> led(seed).firstOrNull { it.places.size == 1 } }
        val done = single.voting("wool", "wool", "wool")

        assertEquals(other, done.turn)
        assertEquals(single.caravans.left - 1, done.caravans.left)

        val none = open.led { Caravans(emptySet(), 0, emptyMap()) }.voting("wool", "wool", "wool")
        assertEquals("nor with no camel left", other, none.turn)
    }

    @Test
    fun thoseWhoPlayInTheSameTurnEachBringACamelAndThoseWhoOnlyBuildOneBetweenThem() {
        val large = desert(6).copy(hands = List(6) { cards("ore ore") })
        val partner = large.paired!!
        val played = large.led { copy(hasBuilt = true) }.plays(endTurn).run { (1..6).fold(this) { state, _ -> state.votes(0) } }.points(large.places.keys.first())
        assertEquals(partner to 32, played.turn to played.caravans.left)

        val second = played.led { copy(hasBuilt = true) }.plays(endTurn)
        assertEquals("from whoever built", partner, second.asked)

        val builders = large.copy(allBuild = true).plays(endTurn)
        val built = builders.led { copy(hasBuilt = true) }
        assertEquals("no vote while others are to build", Phase.Playing, built.plays(endTurn).phase)

        val last = generateSequence(built) { it.plays(endTurn) }.first { it.phase != Phase.Playing }
        assertEquals("from whose turn it was", me, last.asked)

        val done = (1..6).fold(last) { state, _ -> state.votes(0) }.also { assertEquals(me, it.asked) }.points(large.places.keys.first())
        assertEquals(listOf(other, null, 32), listOf(done.turn, done.partIn, done.caravans.left))
    }
}
