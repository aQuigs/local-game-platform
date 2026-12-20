package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.with
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WondersRulesTest {
    /** The Wonders of Catan for 3 players with nothing built, and the first to move, after the roll. */
    private val open = start(Scenario.WONDERS).copy(phase = Phase.Playing, hasRolled = true)

    private val CatanState.wonders get() = own as Wonders

    private val CatanState.starts get() = Seafarers.legalMoves(this, turn).filterIsInstance<Move.Play>().filter { it.to.name.startsWith("builder") }

    private fun CatanState.at(wonder: Wonder) = wonders.works.indexOfFirst { it.wonder == wonder }

    /** The wonders the mover may start. */
    private val CatanState.startable get() = starts.map { start -> wonders.works[wonders.works.indices.single { Piles.builder(it) == start.to }].wonder }.toSet()

    private fun CatanState.starting(wonder: Wonder) = plays(starts.single { it.to == Piles.builder(at(wonder)) })

    private fun CatanState.raising(wonder: Wonder) = plays(Piles.wonder(at(wonder)).let { Move.Flip(it, it) })

    private fun CatanState.working(vararg levels: Pair<Seat, Int>) = copy(own = wonders.copy(works = wonders.works.zip(levels.toList() + List(wonders.works.size - levels.size) { null }) { work, one -> if (one == null) work else work.copy(builder = one.first, levels = one.second) }))

    private fun CatanState.cities(count: Int, seat: Seat = me) = copy(buildings = buildings + inland.take(count).associateWith { Building(seat, isCity = true) })

    /** Corners apart from each other, on no coast and with no mark. */
    private val inland = open.island.corners.filter { corner -> corner.hexes.all(open.island.land::contains) && corner !in open.own.closed }
        .fold(emptyList<Corner>()) { apart, corner -> if (corner.beside.any(apart::contains)) apart else apart + corner }

    @Test
    fun thereAreFiveWondersOrSevenAndNobodyStartsAtAMark() {
        for ((players, cards) in mapOf(3 to 5, 4 to 5, 5 to 7, 6 to 7)) {
            val state = start(Scenario.WONDERS, players)

            assertEquals(cards, state.wonders.works.size)
            assertEquals(Wonder.entries.toSet(), state.wonders.works.map { it.wonder }.toSet())
            assertTrue(state.startCorners.none(state.wonders.closed::contains))
            assertEquals(if (players > 4) 4 + 5 + 8 else 2 + 5 + 4, state.wonders.closed.size)
            assertTrue((state.wonders.strait + state.wonders.wasteland).all { corner -> corner.hexes.any(state.island.start::contains) })
            assertNull(state.pirate)
        }
    }

    @Test
    fun eachWonderHasItsNeed() {
        assertEquals(emptySet<Wonder>(), open.startable)

        assertEquals(setOf(Wonder.BRIDGE), open.with(open.wonders.strait.first() to me).startable)
        assertEquals(emptySet<Wonder>(), open.with(open.wonders.strait.first() to other).startable)
        assertEquals(setOf(Wonder.WALL), open.with(open.wonders.wasteland.first() to me).startable)
        assertEquals(setOf(Wonder.THEATER), open.cities(2).startable)
        assertEquals(setOf(Wonder.THEATER, Wonder.CATHEDRAL), open.cities(3).startable)
        assertEquals("a point only its player knows of counts", setOf(Wonder.THEATER, Wonder.CATHEDRAL), open.cities(2).run { copy(held = held.with(me, listOf(Print.CHAPEL, Print.MARKET))) }.startable)
        assertEquals("not without a city", emptySet<Wonder>(), open.run { copy(largest = me, held = held.with(me, POINT_CARDS.toList())) }.startable)
    }

    @Test
    fun aMonumentTakesACityOnAHarborAndARouteOfFive() {
        val harbor = open.island.harbors.keys.first().ends.first()
        val route = generateSequence(listOf(harbor)) { way -> way + open.island.sidesAt(way.last()).first { it in open.island.sides && it.other(way.last()) !in way }.other(way.last()) }.first { it.size == 6 }
        val roads = route.zipWithNext { one, next -> Side(setOf(one, next)) }
        val ready = open.copy(buildings = mapOf(harbor to Building(me, isCity = true))).laying(Build.ROAD, roads)

        assertEquals(setOf(Wonder.MONUMENT), ready.startable)
        assertEquals(emptySet<Wonder>(), ready.copy(buildings = mapOf(harbor to Building(me))).startable)
        assertEquals(emptySet<Wonder>(), ready.copy(routes = ready.routes - roads.last()).startable)
        assertEquals(emptySet<Wonder>(), ready.copy(buildings = mapOf(inland.first() to Building(me, isCity = true))).startable)
    }

    @Test
    fun aShipOnItsCardMakesAWonderOneSeatsAlone() {
        val started = open.cities(2).starting(Wonder.THEATER)

        assertEquals(me, started.wonders.works[started.at(Wonder.THEATER)].builder)
        assertEquals(14, started.left(me, Build.SHIP))
        assertEquals("starts the Theater", started.notice?.text)
        assertEquals("only one each", emptySet<Wonder>(), started.with(started.wonders.strait.first() to me).startable)

        val theirs = started.copy(turn = other, buildings = started.buildings.mapValues { it.value.copy(seat = other) })
        assertEquals("and never another's", emptySet<Wonder>(), theirs.startable)
    }

    @Test
    fun eachLevelIsPaidForAndSeveralMayBeInATurn() {
        val started = open.cities(2).starting(Wonder.THEATER)
        val cost = "lumber brick wool wool wool"
        assertFalse(Seafarers.legalMoves(started.holds(me, "lumber brick wool wool"), me).any { it is Move.Flip && it.from == Piles.wonder(started.at(Wonder.THEATER)) })

        val rich = started.holds(me, "$cost $cost ore")
        val once = rich.raising(Wonder.THEATER)
        val twice = once.raising(Wonder.THEATER)

        assertEquals(listOf(1, 2), listOf(once, twice).map { it.wonders.of(me)!!.levels })
        assertEquals(listOf(Resource.ORE), twice.hand(me))
        assertEquals("builds level 2 of the Theater", twice.notice?.text)
    }

    @Test
    fun whoeverFinishesAWonderWins() {
        val nearly = open.cities(2).working(me to 3, other to 3).run { holds(me, wonders.works[0].wonder.cost.joinToString(" ")) }
        assertNull(nearly.winner)

        val done = nearly.raising(nearly.wonders.works[0].wonder)
        assertEquals(me, done.winner)
        assertEquals("finishes the Cathedral and wins", done.seenBy(me).notice?.text)
        assertNull("not in another's turn", done.copy(turn = other).winner)
    }

    @Test
    fun tenPointsWinOnlyWithMoreLevelsThanAnyoneElse() {
        val ten = open.cities(5)

        assertNull(ten.winner)
        assertNull(ten.working(me to 0).winner)
        assertNull(ten.working(me to 2, other to 2).winner)
        assertEquals(me, ten.working(me to 2, other to 1).winner)
        assertNull(open.cities(4).working(me to 2, other to 1).winner)
    }

    @Test
    fun aRandomMapLeavesTheSmallIslandsAndTheDesertsAndPutsNoRedNumberBesideThem() {
        for ((players, spared) in mapOf(3 to listOf(18, 26), 6 to listOf(24, 35))) for (seed in 1L..20L) {
            val book = start(Scenario.WONDERS, players).island
            val island = start(Scenario.WONDERS, players, seed, isVaried = true).island
            val hexes = island.terrain.keys.toList()

            assertTrue(spared.none { island.numbers[hexes[it]] in setOf(6, 8) })
            assertEquals(book.deserts, island.deserts)
            for (area in book.areas.flatten()) assertEquals(book.terrain[area] to book.numbers[area], island.terrain[area] to island.numbers[area])
            assertEquals(book.numbers.values.sorted(), island.numbers.values.sorted())
        }
    }
}
