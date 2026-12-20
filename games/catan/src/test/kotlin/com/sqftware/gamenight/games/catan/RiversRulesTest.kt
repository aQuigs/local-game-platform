package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.BRICK
import com.sqftware.gamenight.games.catan.Resource.GOLD
import com.sqftware.gamenight.games.catan.Resource.GRAIN
import com.sqftware.gamenight.games.catan.Resource.LUMBER
import com.sqftware.gamenight.games.catan.Resource.ORE
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RiversRulesTest {
    private val rules = TradersBarbarians.rules.with(TradersBarbarians.scenario, Scenario.RIVERS.number)

    private fun river(players: Int = 3, seed: Long = 1) = Catan.start(players, rules, seed).copy(turn = me, phase = Phase.Playing, hasRolled = true)

    private val open = river()
    private val third = Seat(2)

    private val CatanState.crossings get() = own.crossings.toList()

    private fun CatanState.gold(vararg each: Int) = each.foldIndexed(this) { at, state, count -> state.holding(Seat(at), state.cards(Seat(at)) + List(count) { GOLD }) }

    private fun CatanState.isRiver(hex: Hex) = own.tile(hex) != null

    private fun CatanState.builds(piece: Build, to: Side) = plays(build(piece, Piles.route(to, piece)))

    private fun CatanState.sites(piece: Build) = moves().filterIsInstance<Move.Play>().filter { it.positions == listOf(scenario.builds.indexOf(piece)) && it.from == Piles.supply(turn) }.map { it.to }.toSet()

    /** With a settlement by this crossing, and nothing else. */
    private fun CatanState.at(crossing: Side) = with(crossing.ends.first() to me)

    private fun CatanState.asks(vararg what: Resource) = what.fold(this) { state, resource -> state.plays(Piles.stack(resource).touched) }

    private fun CatanState.pays(gold: Int) = (1..gold).fold(this) { state, _ -> state.plays(Piles.gold(state.turn).touched) }

    @Test
    fun theRiversLieAsInTheBookAndTheRestOfTheIslandIsAtRandom() {
        // By their places from the top left, from the mouth on
        val small = mapOf(3 to 'w', 4 to 'p', 5 to 'h', 6 to 'm', 12 to 'w', 13 to 'h', 14 to 'm')
        val large = mapOf(1 to 'w', 4 to 'h', 8 to 'm', 28 to 'w', 24 to 'p', 19 to 'h', 13 to 'm', 17 to 'p', 16 to 'p', 15 to 'm')

        for (players in 3..6) for (seed in 1L..30L) {
            val start = Catan.start(players, rules, seed)
            val island = start.island
            val land = if (players > 4) Box.EXTENDED.layout.land else Box.BASE.layout.land
            val swamps = land.filter { island.terrain[it] == Terrain.SWAMP }

            assertEquals(if (players > 4) large else small, land.filter { start.isRiver(it) }.associate { land.indexOf(it) to island.terrain.getValue(it).letter })
            assertEquals(if (players > 4) "ffffffggggggppphhhmm" else "ffffggggpphm", land.filterNot { start.isRiver(it) }.map { island.terrain.getValue(it).letter }.sortedBy("fgphm"::indexOf).joinToString(""))
            assertEquals(land.toSet() - swamps.toSet(), island.numbers.keys)
            assertTrue("$players players, seed $seed", island.numbers.none { (hex, number) -> number in setOf(6, 8) && hex.beside.any { island.numbers[it] in setOf(6, 8) } })
            assertTrue(start.robber in swamps)

            if (players > 4) {
                assertEquals(Box.EXTENDED.layout.letters.sorted(), island.numbers.values.sorted())
                assertEquals(emptyMap<Hex, Int>(), island.also)
            } else {
                assertEquals("the 2 lies with the 12", Box.BASE.layout.letters.sorted() - 2, island.numbers.values.sorted())
                assertEquals(mapOf(island.numbers.entries.single { it.value == 12 }.key to 2), island.also)
            }
        }

        assertEquals("the robber starts on either swamp", 2, (1L..20L).map { Catan.start(3, rules, it).robber }.distinct().size)
        assertNotEquals(river(seed = 1).island.terrain, river(seed = 2).island.terrain)
    }

    @Test
    fun aRiverIsCrossedAtItsMouthAndBetweenItsHexes() {
        fun crossed(players: Int) = river(players).run { crossings.map { side -> side.hexes.filter(island.land::contains).map(box.layout.land::indexOf).toSet() }.toSet() }

        assertEquals(setOf(setOf(3), setOf(3, 4), setOf(4, 5), setOf(5, 6), setOf(12), setOf(12, 13), setOf(13, 14)), crossed(4))
        assertEquals(setOf(setOf(1), setOf(1, 4), setOf(4, 8), setOf(28), setOf(28, 24), setOf(24, 19), setOf(19, 13), setOf(17), setOf(17, 16), setOf(16, 15)), crossed(6))
        assertTrue("at most one way on from any corner is over a river", listOf(3, 6).map(::river).all { state -> state.island.corners.all { corner -> state.island.sidesAt(corner).count(state.crossings::contains) < 2 } })
    }

    @Test
    fun theHexWithTheTwelveYieldsOnATwoToo() {
        val (hex, _) = open.island.also.entries.single()
        val settled = open.with(hex.corners.first() to me).copy(robber = null)
        val land = listOf(open.island.terrain.getValue(hex).resource)

        assertEquals(land, settled.rolls(1, 1).last().hand(me))
        assertTrue(settled.rolls(6, 6).last().hand(me).containsAll(land))
        assertEquals("not with the robber there", emptyList<Resource>(), settled.copy(robber = hex).rolls(1, 1).last().hand(me))
    }

    @Test
    fun onlyABridgeCrossesARiver() {
        val crossing = open.crossings[1]
        val rich = open.at(crossing).holding(me, List(2) { BRICK } + LUMBER)

        assertFalse(Piles.side(crossing) in rich.sites(Build.ROAD))
        assertEquals(setOf(Piles.side(crossing)), rich.sites(Build.BRIDGE))
        assertEquals("not for the cards of a road", emptySet<Any>(), rich.holding(me, listOf(BRICK, LUMBER)).sites(Build.BRIDGE))
        assertEquals("nor from nowhere", emptySet<Any>(), open.holding(me, rich.hand(me)).sites(Build.BRIDGE))

        val built = rich.builds(Build.BRIDGE, crossing)
        assertEquals(List(3) { GOLD }, built.hand(me))
        assertEquals(2, built.left(me, Build.BRIDGE))
        assertEquals(15, built.left(me, Build.ROAD))
        assertTrue("a road goes on from it", built.openSides(me, Build.ROAD).any { crossing.ends.last() in it.ends })
        assertFalse("and nobody else builds there", crossing in built.with(crossing.ends.last() to other).openSides(other, Build.BRIDGE))
    }

    @Test
    fun aSeatHasThreeBridges() {
        val built = open.laying(Build.ROAD, open.crossings.take(3)).at(open.crossings[4]).holding(me, List(2) { BRICK } + LUMBER)

        assertEquals(0, built.left(me, Build.BRIDGE))
        assertEquals(emptySet<Any>(), built.sites(Build.BRIDGE))
        assertEquals(3, built.left(other, Build.BRIDGE))
    }

    @Test
    fun aBridgeIsPartOfTheLongestRoad() {
        val crossing = open.crossings[1]
        val (one, two) = crossing.ends.toList()
        fun beyond(corner: Corner) = open.island.sidesAt(corner).first { it != crossing }
        val after = beyond(two).let { side -> open.island.sidesAt(side.other(two)).first { it != side && it !in open.crossings } }
        val roads = listOf(beyond(one), beyond(two), after)

        assertEquals(4, open.laying(Build.ROAD, roads + crossing).longestRoad(me))
        assertEquals(2, open.laying(Build.ROAD, roads).longestRoad(me))
    }

    @Test
    fun aRoadOrASettlementByARiverPaysOneGoldAndACityNone() {
        val crossing = open.crossings[1]
        val corner = crossing.ends.first()
        val along = open.island.sidesAt(corner).first { side -> side != crossing && side.hexes.any { open.isRiver(it) } }
        val rich = open.at(crossing).holding(me, listOf(BRICK, LUMBER))

        assertEquals(1, rich.builds(Build.ROAD, along).gold(me))

        val away = open.island.sides.first { side -> side.around.none { open.isRiver(it) } }
        assertEquals("away from the rivers", 0, open.with(away.ends.first() to me).holding(me, listOf(BRICK, LUMBER)).builds(Build.ROAD, away).gold(me))

        val free = open.at(crossing).with(Print.ROAD_BUILDING).run { plays(Move.Play(Piles.held(me), listOf(0), Piles.played(me))) }
        assertFalse("a free road is no bridge", Piles.side(crossing) in free.spots.map { it.to })
        assertEquals("but by a river, it pays", 1, free.plays(free.moves().first { it is Move.Play && it.to == Piles.side(along) }).gold(me))

        val road = open.laying(Build.ROAD, listOf(along)).holding(me, listOf(BRICK, LUMBER, WOOL, GRAIN))
        val settled = road.plays(road.build(Build.SETTLEMENT, Piles.corner(corner)))
        assertEquals("one, by two hexes of it too", 1, settled.gold(me))
        assertEquals(0, settled.gold(0).holding(me, Build.CITY.cost).run { plays(build(Build.CITY, Piles.corner(corner))) }.gold(me))
    }

    @Test
    fun whatIsPlacedBeforePlayPaysToo() {
        val start = Catan.start(3, rules, 1).startedBy(me)
        val corner = start.crossings[1].ends.first()
        val settled = start.places(Build.SETTLEMENT, Piles.corner(corner))
        val along = settled.moves().filterIsInstance<Move.Play>()

        assertEquals(1, settled.gold(me))
        assertEquals("no road over the river", 2, along.size)
        assertTrue(along.all { settled.plays(it).gold(me) == 2 })
        assertEquals("nobody is poor before play", listOf(1, 0, 0), start.seats.map { settled.publicPoints(it) })
    }

    @Test
    fun theBankSellsACardForTwoGoldTwiceInATurn() {
        val rich = open.gold(7)
        val once = rich.pays(2).asks(ORE)

        assertFalse("not for one", Say.bank in rich.pays(1).asks(ORE).moves())
        val bought = once.plays(Say.bank)
        assertEquals(listOf(ORE) + List(5) { GOLD }, bought.hand(me))

        val twice = bought.pays(2).asks(WOOL).plays(Say.bank)
        assertEquals(listOf(WOOL, ORE), twice.cards(me))
        assertFalse(Say.bank in twice.pays(2).asks(WOOL).moves())
        assertTrue("again in the next turn", Say.bank in twice.plays(endTurn).copy(turn = me, hasRolled = true).pays(2).asks(WOOL).moves())

        assertTrue("both at once", Say.bank in rich.pays(4).asks(ORE, ORE).moves())
        assertFalse(Say.bank in rich.pays(6).asks(ORE, ORE, ORE).moves())
        assertFalse("nor both after one", Say.bank in bought.pays(4).asks(ORE, ORE).moves())
    }

    @Test
    fun theBankPaysAGoldForCardsAsItWouldACard() {
        fun gives(harbor: Resource?, count: Int, hasHarbor: Boolean = true): Boolean {
            val side = open.island.harbors.entries.first { it.value == harbor }.key
            val there = (if (hasHarbor) open.with(side.ends.first() to me) else open).holding(me, List(count) { WOOL })

            return Say.bank in there.settingOut(me, there.cards(me).indices.toList()).asks(GOLD).moves()
        }

        assertTrue(gives(null, 4, hasHarbor = false))
        assertFalse(gives(null, 3, hasHarbor = false))
        assertTrue(gives(null, 3))
        assertTrue(gives(WOOL, 2))
        assertEquals(1, open.holding(me, List(4) { WOOL }).settingOut(me, (0..3).toList()).asks(GOLD).plays(Say.bank).gold(me))
    }

    @Test
    fun goldIsTradedWithOthersForCards() {
        val offered = open.gold(3).holding(other, listOf(GRAIN)).pays(2).asks(GRAIN)
        assertEquals("what is set out is still one's own", 3, offered.gold(me))

        val taken = offered.plays(Move.Point(other)).run { plays(Say.deal(gives = trade.asked, gets = given), other) }
        assertEquals(listOf(GRAIN, GOLD), taken.hand(me))
        assertEquals(listOf(GOLD, GOLD), taken.hand(other))
        assertEquals("a trade with another is no purchase", 0, taken.purchases)

        val asked = open.gold(0, 2).holding(me, listOf(ORE)).settingOut(me, listOf(0)).asks(GOLD, GOLD)
        assertTrue(asked.mayAccept(other))
        assertEquals("taken back as it was", emptyList<Resource>(), asked.plays(Piles.goldAsked.touched).trade.asked)
        assertEquals(open.gold(3).hand(me), offered.plays(Piles.goldOut(me).touched).plays(Piles.goldOut(me).touched).hand(me))
    }

    @Test
    fun neitherASevenNorTheRobberTouchesGold() {
        val seven = open.gold(9, 9).run { holding(me, hand(me) + List(7) { WOOL }) }.rolls(3, 4).last()
        assertEquals("7 cards are safe, however much gold there is", Phase.Robbing, seven.phase)

        val eight = open.gold(5).run { holding(me, hand(me) + List(8) { WOOL }) }.rolls(3, 4).last()
        assertEquals(Phase.Discarding(mapOf(me to 4)), eight.phase)
        assertEquals("only cards are given back", 8, eight.moves(me).filterIsInstance<Move.Play>().single().positions.size)

        val hex = open.island.numbers.keys.first()
        val robbed = open.copy(robber = null).with(hex.corners[0] to other).gold(0, 9).copy(phase = Phase.Robbing)
        val move = Move.Play(Piles.robber, listOf(0), Piles.number(hex))
        assertEquals("nothing to take", Phase.Playing, robbed.plays(move).phase)
        assertEquals(listOf(WOOL), (1L..20L).flatMap { seed -> robbed.run { holding(other, hand(other) + WOOL) }.copy(seed = seed).plays(move).hand(me) }.distinct())
    }

    @Test
    fun theLeastGoldCostsTwoPointsAndTheMostAloneIsWorthOne() {
        fun points(vararg gold: Int) = open.gold(*gold).run { seats.map(::publicPoints) }

        assertEquals("all alike are poor", listOf(-2, -2, -2), points(0, 0, 0))
        assertEquals(listOf(-2, -2, 1), points(1, 1, 2))
        assertEquals("on a tie for the most, nobody is the wealthiest", listOf(0, 0, -2), points(4, 4, 3))
        assertEquals(listOf(1, 0, -2), points(5, 2, 1))
        assertEquals("set out, it still counts", listOf(1, 0, -2), open.gold(5, 2, 1).pays(5).run { seats.map(::publicPoints) })
        assertEquals("spent, it no longer does", listOf(-2, 1, -2), open.gold(3, 2, 1).pays(2).asks(ORE).plays(Say.bank).run { seats.map(::publicPoints) })
    }

    @Test
    fun beingNoLongerPoorCanWin() {
        val cities = open.island.corners.filterIndexed { at, corner -> at % 7 == 0 && corner !in open.crossings[1].ends }.take(5).associateWith { Building(me, isCity = true) }
        val state = open.copy(buildings = cities).laying(Build.ROAD, listOf(open.crossings[1].ends.first().let { corner -> open.island.sidesAt(corner).first { it != open.crossings[1] } }))
            .gold(0, 1, 2).run { holding(me, listOf(BRICK, BRICK, LUMBER)) }

        assertEquals(8, state.points(me))
        assertFalse(state.isOver)

        val won = state.builds(Build.BRIDGE, open.crossings[1])
        assertEquals(11, won.points(me))
        assertEquals(me, won.winner)
        assertEquals(listOf(0, -2), listOf(other, third).map { won.gold(3, 2, 1).points(it) })
    }
}
