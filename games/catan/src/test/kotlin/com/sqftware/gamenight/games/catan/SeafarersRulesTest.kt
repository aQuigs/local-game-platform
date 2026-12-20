package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.LUMBER
import com.sqftware.gamenight.games.catan.Resource.ORE
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.settled
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeafarersRulesTest {
    private val voyages = Seafarers.voyages
    private val tables = (voyages - Scenario.NEW_WORLD).flatMap { voyage -> Seafarers.players.map { voyage to it } }

    /** The map of New Shores for 3 players with nothing on it, and the first to move, holding nothing, after the roll. */
    private val open = start().copy(phase = Phase.Playing, hasRolled = true)
    private val hexes = open.island.terrain.keys.toList()

    private fun sail(from: Side, to: Side) = Move.Play(Piles.ship(from), listOf(0), Piles.ship(to))

    @Test
    fun everyMapHasTheLandsAndNumbersOfItsBook() {
        // Forest, pasture, fields, hills, mountains, desert, gold, sea with the two of the frame, and fog, and then how many numbers
        val counts = mapOf(
            (Scenario.NEW_SHORES to 3) to listOf(3, 5, 4, 4, 4, 0, 2, 15, 0, 22),
            (Scenario.NEW_SHORES to 4) to listOf(5, 5, 5, 5, 5, 1, 2, 16, 0, 27),
            (Scenario.ISLANDS to 3) to listOf(4, 4, 4, 4, 4, 0, 0, 17, 0, 20),
            (Scenario.ISLANDS to 4) to listOf(5, 5, 5, 4, 4, 0, 0, 14, 0, 23),
            (Scenario.ISLANDS to 5) to listOf(7, 7, 6, 6, 6, 0, 0, 26, 0, 32),
            (Scenario.FOG to 3) to listOf(4, 4, 2, 2, 2, 0, 0, 18, 12, 14),
            (Scenario.FOG to 4) to listOf(4, 4, 3, 3, 3, 0, 0, 15, 12, 17),
            (Scenario.FOG to 5) to listOf(4, 4, 5, 5, 5, 1, 2, 14, 25, 25),
            (Scenario.DESERT to 3) to listOf(5, 4, 4, 3, 4, 3, 2, 12, 0, 22),
            (Scenario.DESERT to 4) to listOf(5, 5, 5, 5, 5, 3, 2, 14, 0, 27),
            (Scenario.DESERT to 5) to listOf(7, 7, 7, 7, 7, 5, 3, 22, 0, 38),
            (Scenario.TRIBE to 3) to listOf(5, 5, 5, 5, 5, 3, 2, 21, 0, 18),
            (Scenario.TRIBE to 5) to listOf(7, 7, 7, 7, 6, 4, 3, 24, 0, 29),
            (Scenario.CLOTH to 3) to listOf(4, 4, 5, 3, 4, 2, 2, 20, 0, 20),
            (Scenario.CLOTH to 5) to listOf(6, 5, 6, 4, 5, 4, 2, 26, 0, 26),
            (Scenario.PIRATES to 3) to listOf(5, 5, 5, 5, 5, 3, 2, 21, 0, 24),
            (Scenario.PIRATES to 5) to listOf(6, 6, 5, 4, 7, 5, 4, 28, 0, 32),
            (Scenario.WONDERS to 3) to listOf(5, 5, 5, 5, 5, 3, 2, 21, 0, 27),
            (Scenario.WONDERS to 5) to listOf(7, 7, 6, 6, 6, 4, 3, 26, 0, 35),
        )

        for ((voyage, players) in tables) {
            for (isVaried in listOf(false, true)) {
                val island = start(voyage, players, seed = 3, isVaried).island
                val told = "$voyage with $players, varied: $isVaried"

                counts[voyage to players]?.let { expected -> assertEquals(told, expected, island.counts + island.numbers.size) }
                // The book leaves a few of the pirates' lands without one
                assertTrue(told, voyage == Scenario.PIRATES || island.open.filterTo(mutableSetOf()) { island.terrain[it] != Terrain.DESERT } == island.numbers.keys)
                assertTrue(told, island.harbors.keys.all { side -> side in island.sides && side in island.seaways })
                assertTrue(told, Resource.entries.all { it in island.harbors.values })
                assertEquals(told, if (voyage == Scenario.WONDERS) null else Terrain.SEA, island.pirate?.let(island.terrain::get))
                assertTrue(told, island.robber in island.land)
            }
        }
    }

    @Test
    fun aNewWorldIsMadeOfTheWholeBoxWithItsThievesOnTheFrame() {
        val counts = mapOf(false to listOf(5, 5, 5, 4, 4, 0, 0, 21, 0, 23), true to listOf(7, 7, 7, 7, 7, 3, 4, 23, 0, 39))

        for (players in Seafarers.players) for (seed in 1L..10L) {
            val island = start(Scenario.NEW_WORLD, players, seed).island

            assertEquals(counts[players > 4], island.counts + island.numbers.size)
            assertEquals(island.land - island.deserts.toSet(), island.numbers.keys)
            assertEquals(if (players > 4) 11 else 9, island.unplaced.size)
            assertEquals(island.land, island.areas.flatten().toSet())
            assertTrue(island.robber in island.sea && island.pirate in island.sea)
        }
    }

    @Test
    fun everyoneInTurnPlacesTheHarborsOfANewWorldAndThenTheFirstSettles() {
        val start = start(Scenario.NEW_WORLD)
        val harbors = start.island.unplaced
        var state = start.startedBy(other)
        val order = mutableListOf<Seat>()

        while (state.phase is Phase.Harboring) {
            val side = state.island.openCoast.random(Random(order.size))
            val aimed = state.plays(state.build(Build.HARBOR, Piles.harbor(side)))
            assertEquals(state.island, aimed.island)

            order += state.turn
            state = aimed.plays(aimed.build(Build.HARBOR, Piles.harbor(side)))
            assertEquals(harbors[order.lastIndex], state.island.harbors[side])
        }

        assertEquals(List(9) { Seat((it + 1) % 3) }, order)
        assertEquals(other, state.turn)
        assertEquals(Build.SETTLEMENT, state.placing(other))
        assertEquals(18, state.island.harbors.keys.flatMap { it.ends }.toSet().size)
    }

    @Test
    fun theFogHidesAHexForEachOfItsPlacesAndANumberForEachLandAmongThem() {
        for (players in 3..6) {
            val start = start(Scenario.FOG, players)
            val hidden = start.island.hidden

            assertEquals(start.island.fog.size, hidden.size)
            assertTrue(hidden.all { (terrain, number) -> terrain.isLand == (number != null) })
            assertTrue(start.startCorners.none { corner -> corner.hexes.any(start.island.fog::contains) })
        }
    }

    @Test
    fun aRandomMapPutsNoSixOrEightBesideAnotherOrOnGoldAndAmongIslandsNoSeldomNumberOnForestOrPasture() {
        for ((voyage, players) in tables + Seafarers.players.map { Scenario.NEW_WORLD to it }) for (seed in 1L..10L) {
            val island = start(voyage, players, seed, isVaried = true).island
            val red = island.numbers.filterValues { it == 6 || it == 8 }.keys

            val seldom = island.numbers.filterValues { it in setOf(2, 3, 11, 12) }.keys
            val told = "$voyage with $players, seed $seed"

            assertTrue(told, red.none { hex -> hex.beside.any { it in red } })
            // Whose small islands stay as they are in the book, with some
            assertTrue(told, voyage == Scenario.WONDERS || red.none { island.terrain[it] == Terrain.GOLD })
            assertTrue(told, voyage != Scenario.ISLANDS || seldom.none { island.terrain[it] in setOf(Terrain.FOREST, Terrain.PASTURE) })
        }
    }

    @Test
    fun aRandomMapLeavesSomeSmallIslandsAsTheyAreAndSomeNumbersOffSomePlaces() {
        val spared = mapOf(
            (Scenario.TRIBE to 3) to listOf(18, 27, 35), (Scenario.TRIBE to 6) to listOf(26, 36, 47), (Scenario.CLOTH to 3) to emptyList(), (Scenario.CLOTH to 6) to emptyList(),
            (Scenario.WONDERS to 3) to listOf(18, 26), (Scenario.WONDERS to 6) to listOf(24, 35),
        )

        for ((table, places) in spared) for (seed in 1L..20L) {
            val (voyage, players) = table
            val book = start(voyage, players).island
            val island = start(voyage, players, seed, isVaried = true).island
            val hexes = island.terrain.keys.toList()
            val good = if (voyage == Scenario.TRIBE) setOf(5, 6, 8, 9) else setOf(6, 8)
            fun Island.abroad() = (book.land - book.start).map { terrain[it] to numbers[it] }

            assertEquals(book.deserts, island.deserts)
            assertEquals(book.abroad(), island.abroad())
            assertEquals(book.numbers.values.sorted(), island.numbers.values.sorted())
            assertEquals(book.numbers[book.robber], island.numbers[island.robber])
            assertTrue("$voyage with $players, seed $seed", places.none { island.numbers[hexes[it]] in good })
        }
    }

    @Test
    fun settlementsStartAtHomeAndEachAreaAbroadIsWorthPoints() {
        val areas = mapOf(Scenario.NEW_SHORES to listOf(3, 3, 4, 4), Scenario.ISLANDS to listOf(4, 4, 6, 6), Scenario.DESERT to listOf(4, 4, 6, 6), Scenario.WONDERS to listOf(2, 2, 3, 3))

        for ((voyage, players) in tables.filter { (voyage) -> voyage.reward > 0 }) {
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
        val placed = open.copy(phase = Phase.Placing(me, later = listOf(other), settlement = coast)).with(coast to me)
        val ships = placed.spots.filter { it.build == Build.SHIP }

        assertNull(placed.placing(me))
        assertTrue(ships.isNotEmpty() && placed.spots.any { it.build == Build.ROAD })
        assertEquals(placed.spots.size, placed.moves().size)

        val next = ships.first().effect()
        assertEquals(1, next.routes.size)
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
        val first = state.openSides(me, Build.SHIP).first()
        val built = state.plays(state.build(Build.SHIP, Piles.ship(first)))

        assertEquals(listOf(LUMBER, Resource.WOOL), built.hand(me))
        assertEquals(Laid(me, Build.SHIP), built.routes[first])

        val end = first.other(coast)
        assertTrue(built.island.sidesAt(end).filter { it != first && it in built.island.seaways }.all { it in built.openSides(me, Build.SHIP) })
        // A road does not go on from a ship, nor a ship from a road
        assertTrue(built.openSides(me, Build.ROAD).all { coast in it.ends })
        val road = state.openSides(me, Build.ROAD).first()
        assertTrue(state.laying(Build.ROAD, listOf(road)).openSides(me, Build.SHIP).all { coast in it.ends })
    }

    @Test
    fun aSideHoldsARoadOrAShipAndNoShipGoesBetweenTwoLands() {
        val coast = open.island.sides.first { it in open.island.seaways }
        val at = open.with(coast.ends.first() to me)

        assertTrue(coast in at.openSides(me, Build.ROAD) && coast in at.openSides(me, Build.SHIP))
        assertFalse(coast in at.sailing(listOf(coast), other).openSides(me, Build.ROAD))
        assertFalse(coast in at.laying(Build.ROAD, listOf(coast), other).openSides(me, Build.SHIP))
        assertTrue(open.island.seaways.all { side -> open.island.land.count { side in it.sides } < 2 })
    }

    /** The same with nothing but sea in the middle, for a ring of ships to lie around a hex there, and only the first two hexes land. */
    private val deep = open.copy(island = open.island.run { Island(terrain.mapValues { (hex, _) -> if (hex in hexes.take(2)) Terrain.FIELDS else Terrain.SEA }, emptyMap(), emptyMap(), robber = hexes[0]) }, pirate = null)
    private val middle = Hex(0, 0)
    private val ring = middle.sides

    @Test
    fun onlyTheShipAtTheEndOfARouteMovesAndOnlyOnceATurnAndNotTheTurnItIsBuilt() {
        val state = deep.with(middle.corners[0] to me).sailing(ring.take(3))

        assertEquals(setOf(ring[2]), state.sailings.keys)
        assertFalse(ring[2] in state.sailings.getValue(ring[2]))
        assertTrue(ring[5] in state.sailings.getValue(ring[2]))
        assertEquals(emptySet<Side>(), state.copy(launched = setOf(ring[2])).sailings.keys)

        val moved = state.plays(sail(ring[2], ring[5]))
        assertEquals(setOf(ring[0], ring[1], ring[5]), moved.routes.keys)
        assertEquals(emptySet<Side>(), moved.sailings.keys)
        assertFalse(moved.plays(endTurn).hasSailed)
    }

    @Test
    fun noShipOfARouteBetweenTwoBuildingsMovesWhoeverHasBuiltAlongIt() {
        val closed = deep.with(middle.corners[0] to me, middle.corners[3] to me).sailing(ring.take(3))

        assertEquals(emptySet<Side>(), closed.sailings.keys)
        assertEquals(emptySet<Side>(), closed.with(middle.corners[1] to other).sailings.keys)
        // Another branch of it is still loose
        val branch = closed.island.sidesAt(middle.corners[1]).single { it !in ring }
        assertEquals(setOf(branch), closed.sailing(listOf(branch)).sailings.keys)
    }

    @Test
    fun aRouteThatComesAroundMayBeOpenedBesideItsBuildingOrAnywhereWithNone() {
        assertEquals(ring.toSet(), deep.sailing(ring).sailings.keys)
        assertEquals(setOf(ring[0], ring[5]), deep.with(middle.corners[0] to me).sailing(ring).sailings.keys)
        assertEquals(emptySet<Side>(), deep.with(middle.corners[0] to me, middle.corners[2] to me).sailing(ring).sailings.keys)
    }

    @Test
    fun thePirateHoldsTheShipsAroundItAndKeepsOthersAway() {
        val state = deep.with(middle.corners[0] to me).sailing(ring.take(2)).copy(pirate = middle)

        assertEquals(emptySet<Side>(), state.sailings.keys)
        assertTrue(state.openSides(me, Build.SHIP).none { it in ring })
        assertTrue(state.openSides(me, Build.SHIP).isNotEmpty())
    }

    @Test
    fun aSevenMovesTheRobberOrThePirateWhichTakesFromAShipBesideIt() {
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
        val apart = open.laying(Build.ROAD, listOf(road)).sailing(listOf(ship))

        assertEquals(1, apart.longestRoad(me))
        assertEquals(2, apart.with(coast to me).longestRoad(me))
        assertEquals(1, apart.with(coast to other).longestRoad(me))
        assertEquals(6, deep.sailing(ring).withLongestRoad().longestRoad(me))
        assertEquals(me, deep.sailing(ring.take(5)).withLongestRoad().longest)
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

    /** The Fog Islands with a settlement of the first to move, one side away from a hex in the fog, which turns up as this. */
    private fun beforeTheFog(found: Terrain): CatanState {
        val foggy = start(Scenario.FOG).run { copy(phase = Phase.Playing, hasRolled = true, pirate = null, island = island.copy(hidden = listOf(found to 5) + island.hidden)) }
        val reaching = foggy.island.seaways.first { side -> side.ends.count { end -> end.hexes.any(foggy.island.fog::contains) } == 1 }
        val near = reaching.ends.first { end -> end.hexes.none(foggy.island.fog::contains) }

        return foggy.with(near to me).holds(me, "lumber wool")
    }

    private val CatanState.reaching get() = openSides(me, Build.SHIP).filter { it.around.any(island.fog::contains) }

    private fun CatanState.sailsIntoTheFog() = plays(build(Build.SHIP, Piles.ship(reaching.first())))

    @Test
    fun aShipThatComesToTheFogTurnsItUpAndIsPaidACardOfTheLand() {
        val before = beforeTheFog(Terrain.MOUNTAINS)
        val hex = before.reaching.first().around.single(before.island.fog::contains)
        val after = before.sailsIntoTheFog()

        assertEquals(Terrain.MOUNTAINS, after.island.terrain[hex])
        assertEquals(5, after.island.numbers[hex])
        assertEquals(listOf(ORE), after.hand(me))
        assertEquals("builds a ship and finds mountains", after.notice?.text)
        assertEquals(Phase.Playing, after.phase)
        assertEquals(before.island.fog - hex, after.island.fog)
        // It goes on along what it has found
        assertTrue(after.openSides(me, Build.SHIP).any { hex in it.hexes })
    }

    @Test
    fun goldInTheFogPaysAnyCardAndThenPlayGoesOnWhereItWas() {
        val found = beforeTheFog(Terrain.GOLD).copy(phase = Phase.RoadBuilding(2)).sailsIntoTheFog()

        assertEquals(Phase.Mining(mapOf(me to 1), then = Phase.RoadBuilding(1)), found.phase)
        // Its card lies played meanwhile
        assertTrue(found.seenBy(other).piles.any { PrintedCard(Print.ROAD_BUILDING) in it.pieces })
        val paid = found.plays(Move.Flip(Piles.stack(ORE), Piles.hand(me)))
        assertEquals(listOf(LUMBER, Resource.WOOL, ORE), paid.hand(me))
        assertEquals(Phase.RoadBuilding(1), paid.phase)
        assertTrue(paid.spots.isNotEmpty())
    }

    @Test
    fun aStartingOrAMovedShipFindsWhatIsInTheFogToo() {
        val before = beforeTheFog(Terrain.GOLD)
        val (corner, _) = before.buildings.entries.single()
        val placing = before.copy(phase = Phase.Placing(me, later = listOf(other), settlement = corner), hands = List(3) { emptyList() })
        val placed = placing.sailsIntoTheFog()

        assertEquals(Phase.Mining(mapOf(me to 1), then = Phase.Placing(me)), placed.phase)
        assertFalse(placed.isSetUp)
        assertEquals(Phase.Placing(me), placed.plays(Move.Flip(Piles.stack(ORE), Piles.hand(me)), me).phase)

        val away = before.openSides(me, Build.SHIP).first { it !in before.reaching }
        val moved = before.sailing(listOf(away)).run { plays(sail(away, reaching.first())) }
        assertTrue(moved.notice!!.text.startsWith("moves a ship and finds gold"))
        assertTrue(moved.island.fog.size < before.island.fog.size)
    }

    @Test
    fun aCardFoundWhileSettingUpIsKeptWhenTheSecondSettlementPays() {
        val before = beforeTheFog(Terrain.MOUNTAINS)
        val placing = before.copy(phase = Phase.Placing(me, settlement = before.buildings.keys.single()), hands = List(3) { emptyList() })
        val found = placing.sailsIntoTheFog()
        val second = found.copy(turn = me, phase = Phase.Placing(me))
        val corner = second.startCorners.first { second.island.yields(it).size == 3 }
        val settling = second.build(Build.SETTLEMENT, Piles.corner(corner))

        assertEquals(listOf(ORE), found.hand(me))
        assertEquals((second.island.yields(corner) + ORE).sorted(), second.plays(settling).run { plays(settling) }.hand(me).sorted())
    }

    @Test
    fun aLandInTheFogPaysWithTheCardThatTheShipWasJustBuiltWith() {
        val before = beforeTheFog(Terrain.FOREST).holding(other, List(18) { LUMBER })

        assertEquals(0, before.bank(LUMBER))
        assertEquals(listOf(LUMBER), before.sailsIntoTheFog().hand(me))
    }

    @Test
    fun thePirateNeverGoesWhereTheRobberStillWaitsAtSea() {
        val world = start(Scenario.NEW_WORLD).copy(phase = Phase.Robbing)

        assertTrue(world.robber in world.island.sea)
        assertFalse(world.robber in world.pirateTargets())
    }

    @Test
    fun nobodyPutsThePirateOrTheRobberInTheFog() {
        val foggy = start(Scenario.FOG).copy(phase = Phase.Robbing)

        assertTrue((foggy.robberTargets() + foggy.pirateTargets()).none(foggy.island.fog::contains))
        assertEquals(foggy.island.sea.size - 1, foggy.pirateTargets().size)
    }

    @Test
    fun theFirstSettlementAbroadIsWorthTwoMoreOnceForEachSeatAndArea() {
        val area = open.island.areas.first()
        val corners = open.island.corners.filter { corner -> corner.hexes.any(area::contains) }
        val first = corners.first()
        val far = corners.first { corner -> corner != first && corner !in first.beside && first.beside.none { it in corner.beside } }
        fun CatanState.settles(corner: Corner) = sailing(island.sidesAt(corner).filter { it in island.seaways && it !in routes }.take(1), turn).holds(turn, "brick lumber wool grain")
            .run { plays(build(Build.SETTLEMENT, Piles.corner(corner))) }

        val settled = open.settles(first)
        assertEquals(3, settled.publicPoints(me))
        assertEquals(4, settled.settles(far).publicPoints(me))
        assertEquals(3, settled.copy(turn = other).settles(far).publicPoints(other))

        // A city keeps what was under the settlement
        val city = settled.holds(me, "grain grain ore ore ore").run { plays(build(Build.CITY, Piles.corner(first))) }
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
        val ship = six.island.seaways.first()
        val next = six.sailing(listOf(ship), six.paired!!).with(ship.ends.first() to six.paired!!).plays(endTurn)

        assertEquals(me, next.partIn)
        assertEquals(setOf(ship), next.sailings.keys)
        assertEquals(emptySet<Side>(), next.copy(allBuild = true).sailings.keys)
    }

    @Test
    fun eachScenarioIsWonWithItsOwnPoints() {
        // Where points alone do
        for (voyage in voyages - Scenario.WONDERS - Scenario.PIRATES) {
            val state = start(voyage).copy(phase = Phase.Playing, hasRolled = true)
            val corner = state.island.corners.first()
            fun worth(points: Int) = state.copy(buildings = mapOf(corner to Building(me, chits = points - 1)))

            assertNull(worth(voyage.winning - 1).winner)
            assertEquals(me, worth(voyage.winning).winner)
        }
    }
}
