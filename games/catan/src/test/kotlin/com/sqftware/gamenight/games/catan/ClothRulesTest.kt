package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.with
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClothRulesTest {
    /** Cloth for Catan for 3 players with nothing built, and the first to move, after the roll. */
    private val open = start(Scenario.CLOTH).copy(phase = Phase.Playing, hasRolled = true)

    private val CatanState.cloth get() = own as Cloth

    private val village = open.cloth.villages.keys.first { open.cloth.villages.getValue(it).number == 8 }

    /** The fewest sides at sea from where a settlement may start to the [village], in order. */
    private fun CatanState.wayTo(village: Corner): List<Side> = generateSequence(listOf(village to emptyList<Side>())) { ways ->
        ways.flatMap { (at, way) -> island.sidesAt(at).filter { it in island.seaways && it !in way }.map { it.other(at) to listOf(it) + way } }.distinctBy { it.first }
    }.firstNotNullOf { ways -> ways.firstOrNull { it.first in startCorners }?.second }

    /** With a settlement of [seat]'s, and ships of its on the way from there to the [village] but for the last [left]. */
    private fun CatanState.trading(seat: Seat = me, village: Corner = this@ClothRulesTest.village, left: Int = 0): CatanState {
        val way = wayTo(village)

        return with(way.first().ends.first { it in startCorners } to seat).sailing(way.dropLast(left), seat)
    }

    private fun CatanState.stocked(village: Corner, cloth: Int) = copy(own = this.cloth.run { copy(villages = villages + (village to villages.getValue(village).copy(cloth = cloth))) })

    private fun CatanState.rolling(vararg faces: Int) = Seafarers.onward(copy(dice = faces.toList(), phase = Phase.Rolled))!!

    private fun CatanState.bolts() = cloth.bolts

    @Test
    fun eachVillageHasCloth() {
        for ((players, villages) in mapOf(3 to 8, 4 to 8, 5 to 12, 6 to 12)) {
            val state = start(Scenario.CLOTH, players)

            assertEquals(villages, state.cloth.villages.size)
            assertTrue(state.cloth.villages.values.all { it.cloth == 5 })
            assertEquals(10, state.cloth.supply)
            assertTrue(state.cloth.villages.keys.all { corner -> corner.hexes.any(state.island.barren::contains) })
        }
    }

    @Test
    fun everyoneStartsWithThreeSettlementsAndTheCardsOfTheThird() {
        var state = start(Scenario.CLOTH).copy(phase = Phase.Placing(Seat(1)), turn = Seat(1))
        val movers = mutableListOf<Int>()

        while (state.phase is Phase.Placing) {
            movers += state.turn.index
            val before = state
            val corner = state.startCorners.first()
            state = state.places(Build.SETTLEMENT, Piles.corner(corner))
            assertEquals(if (movers.size > 6) state.island.yields(corner).sorted() else emptyList<Resource>(), state.hand(before.turn))
            state = state.plays(state.spots.first { it.build == Build.ROAD }.let { state.build(Build.ROAD, it.to) })
        }

        assertEquals(listOf(1, 2, 0, 0, 2, 1, 1, 2, 0), movers)
        assertEquals(Seat(1), state.turn)
        assertEquals(9, state.buildings.size)
    }

    @Test
    fun shipsThatComeToAVillageGetAClothAtOnceAndThenByItsNumber() {
        val near = open.trading(left = 1).holds(me, "lumber wool")
        val joined = near.plays(near.build(Build.SHIP, Piles.ship(open.wayTo(village).last())))

        assertEquals(listOf(0, 0, 0), near.rolling(4, 4).bolts())
        assertEquals(listOf(1, 0, 0), joined.bolts())
        assertEquals(4, joined.cloth.villages.getValue(village).cloth)
        assertEquals("builds a ship and gets cloth", joined.notice?.text)
        assertEquals(listOf(2, 0, 0), joined.rolling(4, 4).bolts())
        assertEquals(listOf(1, 0, 0), joined.rolling(4, 5).bolts())
    }

    @Test
    fun aFirstShipGetsItsClothToo() {
        val corner = open.startCorners.first { corner -> open.island.sidesAt(corner).any { it.other(corner) in open.cloth.villages } }
        val way = open.island.sidesAt(corner).first { it.other(corner) in open.cloth.villages }
        val placed = open.copy(phase = Phase.Placing(me)).places(Build.SETTLEMENT, Piles.corner(corner)).run { plays(build(Build.SHIP, Piles.ship(way))) }

        assertEquals(other, placed.turn)
        assertEquals(listOf(1, 0, 0), placed.bolts())
    }

    @Test
    fun aSettlementOnTheWayJoinsShipsToAVillage() {
        val way = open.wayTo(village)
        val corner = way.first().ends.first { it in open.startCorners }
        val road = open.island.sidesAt(corner).first { it in open.island.sides && it != way.first() }
        val ready = open.sailing(way).laying(Build.ROAD, listOf(road)).holds(me, "brick lumber wool grain")

        assertEquals(listOf(1, 0, 0), ready.plays(ready.build(Build.SETTLEMENT, Piles.corner(corner))).bolts())
    }

    @Test
    fun theSupplyMakesUpForAVillageThatIsShort() {
        val everyone = open.trading(other).trading(me)
        val one = everyone.stocked(village, 1).rolling(4, 4)

        assertEquals(listOf(1, 1, 0), one.bolts())
        assertEquals(0, one.cloth.villages.getValue(village).cloth)
        assertEquals(9, one.cloth.supply)
        assertEquals(listOf(1, 1, 0), one.rolling(4, 4).bolts())
        assertEquals(9, one.rolling(4, 4).cloth.supply)
    }

    @Test
    fun twoClothAreAPointAndNoRoadIsTheLongest() {
        val rich = open.trading().copy(own = open.cloth.copy(bolts = listOf(5, 1, 0)))

        assertEquals(1 + 2, rich.publicPoints(me))
        assertEquals(0, rich.publicPoints(other))
        assertNull(rich.sailing(rich.island.seaways.take(20)).withLongestRoad().longest)
        assertNull(rich.seenBy(me).pile(Piles.longest))
        assertFalse(rich.seenBy(me).pile(Piles.largest)!!.pieces.isEmpty())
    }

    @Test
    fun theShipsBetweenABuildingAndAVillageStay() {
        val joined = open.trading()
        val branch = joined.island.sidesAt(village).first { it in joined.island.seaways && it !in joined.routes }

        assertTrue(joined.sailings.isEmpty())
        assertEquals(setOf(branch), joined.sailing(listOf(branch)).sailings.keys)
        assertEquals(setOf(open.wayTo(village).dropLast(1).last()), open.trading(left = 1).sailings.keys)
        // Nor does another's settlement on the way open it
        val interrupted = joined.with(joined.wayTo(village).last().other(village) to other)
        assertTrue(interrupted.sailings.isEmpty())
        assertEquals(listOf(1, 0, 0), interrupted.rolling(4, 4).bolts())
    }

    @Test
    fun onlyWhoeverTradesMayMoveThePirate() {
        val robbing = open.copy(phase = Phase.Robbing)

        assertTrue(robbing.pirateTargets().isEmpty())
        assertFalse(robbing.trading().pirateTargets().isEmpty())
        assertEquals("Move the robber", robbing.seenBy(me).ask)
        assertTrue(robbing.trading(other).pirateTargets().isEmpty())
    }

    @Test
    fun thePirateTakesACardOrACloth() {
        val theirs = open.cloth.villages.keys.last()
        val robbing = open.trading().trading(other, theirs).copy(phase = Phase.Robbing)
        val sea = open.wayTo(theirs).last().hexes.first { it in robbing.pirateTargets() }
        fun CatanState.raids() = plays(Move.Play(Piles.number(pirate!!), listOf(0), Piles.number(sea)))
        fun CatanState.having(cloth: Int) = copy(own = this.cloth.copy(bolts = this.cloth.bolts.with(other, cloth)))

        val both = robbing.holds(other, "ore").having(1).raids()
        assertEquals(Phase.Plundering(other), both.phase)
        assertEquals(listOf(Say.card, Say.cloth), both.moves())
        assertEquals(listOf(1, 0, 0), both.plays(Say.cloth).bolts())
        assertEquals(listOf(Resource.ORE), both.plays(Say.cloth).hand(other))
        assertEquals(listOf(Resource.ORE), both.plays(Say.card).hand(me))

        assertEquals(listOf(Resource.ORE), robbing.holds(other, "ore").raids().hand(me))
        assertEquals(listOf(1, 0, 0), robbing.having(1).raids().bolts())
        assertEquals(Phase.Playing, robbing.raids().phase)

        // The robber takes only cards
        val land = robbing.buildings.entries.single { it.value.seat == other }.key.hexes.first { it in robbing.robberTargets() }
        assertEquals(Phase.Playing, robbing.having(1).plays(Move.Play(Piles.number(robbing.robber), listOf(1), Piles.number(land))).phase)
    }

    @Test
    fun theGameEndsOnceThreeVillagesHaveClothLeft() {
        val four = open.cloth.villages.keys.drop(4).fold(open.trading()) { state, empty -> state.stocked(empty, 0) }
        val three = four.stocked(four.cloth.villages.keys.first(), 0)
        fun ended(vararg bolts: Int) = three.copy(own = three.cloth.copy(bolts = bolts.toList()), buildings = emptyMap())

        assertNull(Seafarers.outcome(four))
        assertEquals(listOf(setOf(Seat(1)), setOf(Seat(0)), setOf(Seat(2))), Seafarers.outcome(ended(4, 6, 2))!!.places)
        assertEquals("wins with 3 points, as only 3 villages have cloth left", ended(4, 6, 2).seenBy(me).notice?.text)
        assertEquals(mapOf(0 to "more cloth"), Seafarers.outcome(ended(6, 7, 0))!!.tiebreaks)
        assertEquals(setOf(0), Seafarers.outcome(ended(6, 6, 0))!!.tied)
        assertTrue(ended(4, 6, 2).moves(me).isEmpty())
        // Points that were hidden count too
        assertEquals(setOf(me), Seafarers.outcome(ended(4, 6, 0).run { copy(held = held.with(me, listOf(Print.CHAPEL, Print.LIBRARY))) })!!.places.first())
    }
}
