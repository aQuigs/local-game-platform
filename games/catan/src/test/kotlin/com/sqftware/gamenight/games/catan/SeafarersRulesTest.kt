package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.LUMBER
import com.sqftware.gamenight.games.catan.Resource.ORE
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.settled
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeafarersRulesTest {
    private val me = Seat(0)
    private val other = Seat(1)
    private val voyages = Scenario.entries.filter { it.isAtSea }
    private val tables = voyages.flatMap { voyage -> Seafarers.players.map { voyage to it } }

    private fun start(voyage: Scenario = Scenario.NEW_SHORES, players: Int = 3, seed: Long = 1, isVaried: Boolean = false) =
        Seafarers.start(players, Rules.DEFAULT.with(Seafarers.scenario, voyage.ordinal).with(Seafarers.varied, isVaried), seed)

    /** The map of New Shores for 3 players with nothing on it, and the first to move, holding nothing, after the roll. */
    private val open = start().copy(phase = Phase.Playing, hasRolled = true)
    private val hexes = open.island.terrain.keys.toList()

    private fun CatanState.holds(seat: Seat, text: String) = holding(seat, text.split(' ').map { Resource.valueOf(it.uppercase()) })

    private fun CatanState.moves(seat: Seat = turn) = Seafarers.legalMoves(this, seat)

    private fun CatanState.plays(move: Move, seat: Seat = turn) = Seafarers.play(this, seat, move)

    private fun CatanState.shipping(to: Side) = Move.Play(Piles.supply(turn), listOf(supplied.indexOf(Build.SHIP)), Piles.ship(to))

    private fun sail(from: Side, to: Side) = Move.Play(Piles.ship(from), listOf(0), Piles.ship(to))

    private fun CatanState.with(vararg buildings: Pair<Corner, Seat>) = copy(buildings = this.buildings + buildings.associate { (corner, seat) -> corner to Building(seat) })

    private fun CatanState.sailing(sides: List<Side>, seat: Seat = me) = copy(ships = ships + sides.associateWith { seat })

    /** The sides of the [hex] from one of its corners to another, clockwise. */
    private fun around(hex: Hex, corners: IntRange) = corners.map { hex.sides[it % 6] }

    @Test
    fun everyMapHasTheLandsAndNumbersOfItsBook() {
        // Forest, pasture, fields, hills, mountains, desert, gold and sea with the two of the frame, and then how many numbers
        val counts = mapOf(
            (Scenario.NEW_SHORES to 3) to listOf(3, 5, 4, 4, 4, 0, 2, 15, 22),
            (Scenario.NEW_SHORES to 4) to listOf(5, 5, 5, 5, 5, 1, 2, 16, 27),
            (Scenario.ISLANDS to 3) to listOf(4, 4, 4, 4, 4, 0, 0, 17, 20),
            (Scenario.ISLANDS to 4) to listOf(5, 5, 5, 4, 4, 0, 0, 14, 23),
            (Scenario.ISLANDS to 5) to listOf(7, 7, 6, 6, 6, 0, 0, 26, 32),
            (Scenario.DESERT to 3) to listOf(5, 4, 4, 3, 4, 3, 2, 12, 22),
            (Scenario.DESERT to 4) to listOf(5, 5, 5, 5, 5, 3, 2, 14, 27),
            (Scenario.DESERT to 5) to listOf(7, 7, 7, 7, 7, 5, 3, 22, 38),
        )

        for ((voyage, players) in tables) {
            for (isVaried in listOf(false, true)) {
                val island = start(voyage, players, seed = 3, isVaried).island
                val told = "$voyage with $players, varied: $isVaried"

                counts[voyage to players]?.let { expected -> assertEquals(told, expected, Terrain.entries.map { terrain -> island.terrain.values.count(terrain::equals) } + island.numbers.size) }
                assertEquals(told, island.land.filterTo(mutableSetOf()) { island.terrain[it] != Terrain.DESERT }, island.numbers.keys)
                assertTrue(told, island.harbors.keys.all { side -> side in island.sides && side in island.seaways })
                assertTrue(told, Resource.entries.all { it in island.harbors.values })
                assertEquals(told, Terrain.SEA, island.terrain[island.pirate])
                assertTrue(told, island.robber in island.land)
            }
        }
    }

    @Test
    fun aRandomMapPutsNoSixOrEightBesideAnotherOrOnGold() {
        for ((voyage, players) in tables) for (seed in 1L..10L) {
            val island = start(voyage, players, seed, isVaried = true).island
            val red = island.numbers.filterValues { it == 6 || it == 8 }.keys

            assertTrue("$voyage with $players, seed $seed", red.none { hex -> island.terrain[hex] == Terrain.GOLD || hex.beside.any { it in red } })
        }
    }

    @Test
    fun settlementsStartAtHomeAndEachAreaAbroadIsWorthPoints() {
        val areas = mapOf(Scenario.NEW_SHORES to listOf(3, 3, 4, 4), Scenario.ISLANDS to listOf(4, 4, 6, 6), Scenario.DESERT to listOf(4, 4, 6, 6))

        for ((voyage, players) in tables) {
            val state = start(voyage, players)
            val abroad = state.island.areas.flatten().toSet()

            assertEquals("$voyage with $players", areas.getValue(voyage)[players - 3], state.island.areas.size)
            assertEquals(voyage == Scenario.ISLANDS, state.startCorners.any { corner -> corner.hexes.any(abroad::contains) })
        }
    }

    @Test
    fun aStartingSettlementOnTheCoastTakesAShipOrARoad() {
        val hex = hexes[10]
        val coast = hex.corners[0]
        val placed = open.copy(phase = Phase.Placing(me, settlement = coast)).with(coast to me)
        val ships = placed.spots.filter { it.build == Build.SHIP }

        assertNull(placed.placing(me))
        assertTrue(ships.isNotEmpty() && placed.spots.any { it.build == Build.ROAD })
        assertEquals(placed.spots.size, placed.moves().size)

        val next = ships.first().effect()
        assertEquals(1, next.ships.size)
        assertEquals(Phase.Placing(me), next.phase)
        assertEquals(other, next.turn)

        // Inland there are only roads, so one is picked already
        val inland = open.island.corners.first { corner -> corner.hexes.all { it in open.island.land } }
        assertEquals(Build.ROAD, open.copy(phase = Phase.Placing(me, settlement = inland)).with(inland to me).placing(me))
    }

    @Test
    fun aShipCostsLumberAndWoolAndGoesOnFromABuildingOrAShip() {
        val coast = open.island.corners.first { corner -> open.island.sidesAt(corner).count { it in open.island.sides && it in open.island.seaways } == 2 }
        val state = open.with(coast to me).holds(me, "lumber lumber wool wool")
        val first = state.shipSides(me).first()
        val built = state.plays(state.shipping(first))

        assertEquals(listOf(LUMBER, Resource.WOOL), built.hand(me))
        assertEquals(me, built.ships[first])

        val end = first.other(coast)
        assertTrue(built.island.sidesAt(end).filter { it != first && it in built.island.seaways }.all { it in built.shipSides(me) })
        // A road does not go on from a ship, nor a ship from a road
        assertTrue(built.roadSides(me).all { coast in it.ends })
        val road = state.roadSides(me).first()
        assertTrue(state.copy(roads = mapOf(road to me)).shipSides(me).all { coast in it.ends })
    }

    @Test
    fun aSideHoldsARoadOrAShipAndNoShipGoesBetweenTwoLands() {
        val coast = open.island.sides.first { it in open.island.seaways }
        val at = open.with(coast.ends.first() to me)

        assertTrue(coast in at.roadSides(me) && coast in at.shipSides(me))
        assertFalse(coast in at.sailing(listOf(coast), other).roadSides(me))
        assertFalse(coast in at.copy(roads = mapOf(coast to other)).shipSides(me))
        assertTrue(open.island.seaways.all { side -> open.island.land.count { side in it.sides } < 2 })
    }

    /** The same with nothing but sea in the middle, for a ring of ships to lie around a hex there, and only the first two hexes land. */
    private val deep = open.copy(island = open.island.run { Island(terrain.mapValues { (hex, _) -> if (hex in hexes.take(2)) Terrain.FIELDS else Terrain.SEA }, emptyMap(), emptyMap(), robber = hexes[0]) }, pirate = null)
    private val middle = Hex(0, 0)

    @Test
    fun onlyTheShipAtTheEndOfARouteMovesAndOnlyOnceATurnAndNotTheTurnItIsBuilt() {
        val ring = around(middle, 0..5)
        val state = deep.with(middle.corners[0] to me).sailing(ring.take(3))

        assertEquals(setOf(ring[2]), state.sailings.keys)
        assertFalse(ring[2] in state.sailings.getValue(ring[2]))
        assertTrue(ring[5] in state.sailings.getValue(ring[2]))
        assertEquals(emptySet<Side>(), state.copy(launched = setOf(ring[2])).sailings.keys)

        val moved = state.plays(sail(ring[2], ring[5]))
        assertEquals(setOf(ring[0], ring[1], ring[5]), moved.ships.keys)
        assertEquals(emptySet<Side>(), moved.sailings.keys)
        assertFalse(moved.plays(endTurn).hasSailed)
    }

    @Test
    fun noShipOfARouteBetweenTwoBuildingsMovesWhoeverHasBuiltAlongIt() {
        val ring = around(middle, 0..5)
        val closed = deep.with(middle.corners[0] to me, middle.corners[3] to me).sailing(ring.take(3))

        assertEquals(emptySet<Side>(), closed.sailings.keys)
        assertEquals(emptySet<Side>(), closed.with(middle.corners[1] to other).sailings.keys)
        // Another branch of it is still loose
        val branch = closed.island.sidesAt(middle.corners[1]).single { it !in ring }
        assertEquals(setOf(branch), closed.sailing(listOf(branch)).sailings.keys)
    }

    @Test
    fun aRouteThatComesAroundMayBeOpenedBesideItsBuildingOrAnywhereWithNone() {
        val ring = around(middle, 0..5)

        assertEquals(ring.toSet(), deep.sailing(ring).sailings.keys)
        assertEquals(setOf(ring[0], ring[5]), deep.with(middle.corners[0] to me).sailing(ring).sailings.keys)
        assertEquals(emptySet<Side>(), deep.with(middle.corners[0] to me, middle.corners[2] to me).sailing(ring).sailings.keys)
    }

    @Test
    fun thePirateHoldsTheShipsAroundItAndKeepsOthersAway() {
        val ring = around(middle, 0..5)
        val state = deep.with(middle.corners[0] to me).sailing(ring.take(2)).copy(pirate = middle)

        assertEquals(emptySet<Side>(), state.sailings.keys)
        assertTrue(state.shipSides(me).none { it in ring })
        assertTrue(state.shipSides(me).isNotEmpty())
    }

    @Test
    fun aSevenMovesTheRobberOrThePirateWhichTakesFromAShipBesideIt() {
        val ring = around(middle, 0..5)
        val state = deep.copy(phase = Phase.Robbing, pirate = hexes.last()).sailing(ring.take(3), other).with(middle.corners[5] to Seat(2)).holds(other, "ore").holds(Seat(2), "wool")
        val to = Move.Play(Piles.number(hexes.last()), listOf(0), Piles.number(middle))
        val robber = Move.Play(Piles.number(hexes[0]), listOf(0), Piles.number(hexes[1]))

        assertTrue(to in state.moves() && robber in state.moves())
        assertTrue(state.moves().none { it is Move.Play && it.from == robber.from && it.to == to.to })

        // A building on the pirate's coast is none of its business
        val raided = state.plays(to)
        assertEquals(middle, raided.pirate)
        assertEquals(listOf(ORE), raided.hand(me))
        assertEquals(Phase.Playing, raided.phase)
    }

    @Test
    fun aRoadAndAShipCountTogetherOnlyThroughABuildingOfTheirOwner() {
        val coast = open.island.corners.first { corner -> open.island.sidesAt(corner).let { sides -> sides.count { it !in open.island.seaways } == 1 } }
        val road = open.island.sidesAt(coast).single { it !in open.island.seaways }
        val ship = open.island.sidesAt(coast).first { it in open.island.seaways }
        val apart = open.copy(roads = mapOf(road to me)).sailing(listOf(ship))

        assertEquals(1, apart.longestRoad(me))
        assertEquals(2, apart.with(coast to me).longestRoad(me))
        assertEquals(1, apart.with(coast to other).longestRoad(me))
        assertEquals(6, deep.sailing(around(middle, 0..5)).withLongestRoad().longestRoad(me))
        assertEquals(me, deep.sailing(around(middle, 0..4)).withLongestRoad().longest)
    }

    @Test
    fun goldPaysCardsOfEachOnesChoiceInTurnFromTheRoller() {
        val gold = open.island.land.first { open.island.terrain[it] == Terrain.GOLD }
        val number = open.island.numbers.getValue(gold)
        val rolled = open.with(gold.corners[0] to me).copy(turn = Seat(2), dice = listOf(number - 1, 1), phase = Phase.Rolled)
            .run { copy(buildings = buildings + (gold.corners[2] to Building(other, isCity = true))) }
        val mining = Seafarers.settled(rolled)

        assertEquals(Phase.Mining(mapOf(me to 1, other to 2)), mining.phase)
        assertEquals(emptyList<Move>(), mining.moves(other) + mining.moves(Seat(2)))

        val next = mining.plays(Move.Flip(Piles.stack(ORE), Piles.hand(me)), me)
        assertEquals(listOf(ORE), next.hand(me))
        val done = listOf(LUMBER, ORE).fold(next) { now, each -> now.plays(Move.Flip(Piles.stack(each), Piles.hand(other)), other) }
        assertEquals(listOf(LUMBER, ORE), done.hand(other))
        assertEquals(Phase.Playing, done.phase)
    }

    @Test
    fun theFirstSettlementAbroadIsWorthTwoMoreOnceForEachSeatAndArea() {
        val area = open.island.areas.first()
        val corners = open.island.corners.filter { corner -> corner.hexes.any(area::contains) }
        val first = corners.first()
        val far = corners.first { corner -> corner != first && corner !in first.beside && first.beside.none { it in corner.beside } }
        fun CatanState.settles(corner: Corner) = copy(ships = island.sidesAt(corner).filter { it in island.seaways && it !in ships }.take(1).associateWith { turn } + ships).holds(turn, "brick lumber wool grain")
            .run { plays(Move.Play(Piles.supply(turn), listOf(supplied.indexOf(Build.SETTLEMENT)), Piles.corner(corner))) }

        val settled = open.settles(first)
        assertEquals(3, settled.publicPoints(me))
        assertEquals(4, settled.settles(far).publicPoints(me))
        assertEquals(3, settled.copy(turn = other).settles(far).publicPoints(other))

        // A city keeps what was under the settlement
        val city = settled.holds(me, "grain grain ore ore ore").run { plays(Move.Play(Piles.supply(me), listOf(supplied.indexOf(Build.CITY)), Piles.corner(first))) }
        assertEquals(4, city.publicPoints(me))
    }

    @Test
    fun roadBuildingGivesRoadsOrShips() {
        val coast = open.island.sides.first { it in open.island.seaways }.ends.first()
        val card = open.with(coast to me).copy(held = listOf(listOf(Print.ROAD_BUILDING), emptyList(), emptyList()))
        val playing = card.plays(Move.Play(Piles.held(me), listOf(0), Piles.played(me)))
        val ship = playing.spots.first { it.build == Build.SHIP }
        val one = ship.effect()

        assertEquals(Phase.RoadBuilding(1), one.phase)
        assertTrue(one.spots.map { it.build }.containsAll(listOf(Build.ROAD, Build.SHIP)))
        assertEquals(Phase.Playing, one.spots.first { it.build == Build.ROAD }.effect().phase)
    }

    @Test
    fun thePlayerPairedWithTheRollerMayMoveAShipToo() {
        val six = start(players = 6).copy(phase = Phase.Playing, hasRolled = true, hasSailed = true, pirate = null)
        val next = six.plays(endTurn)

        assertEquals(me, next.partIn)
        assertFalse(next.hasSailed)
        assertEquals(emptyMap<Side, List<Side>>(), next.copy(allBuild = true).sailings)
    }

    @Test
    fun eachScenarioIsWonWithItsOwnPoints() {
        for (voyage in voyages) {
            val state = start(voyage).copy(phase = Phase.Playing, hasRolled = true)
            val corner = state.island.corners.first()
            fun worth(points: Int) = state.copy(buildings = mapOf(corner to Building(me, chits = points - 1)))

            assertNull(worth(voyage.winning - 1).winner)
            assertEquals(me, worth(voyage.winning).winner)
        }
    }

    @Test
    fun numbersAreLaidAtRandomEvenWhereFewPlacesDo() {
        repeat(20) { seed ->
            val island = Scenario.ISLANDS.chart(6).dealt(Random(seed.toLong()), isVaried = true)
            val poor = island.numbers.filterValues { it in setOf(2, 3, 11, 12) }.keys

            assertTrue(poor.none { island.terrain[it] == Terrain.FOREST || island.terrain[it] == Terrain.PASTURE })
        }
    }
}
