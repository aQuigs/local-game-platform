package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.GOLD
import com.sqftware.gamenight.games.catan.Resource.GRAIN
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.atOnce
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.named
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WagonsRulesTest {
    private fun trade(players: Int = 3, seed: Long = 1) = tale(Scenario.WAGONS, players, seed)

    private val open = trade()
    private val land = open.box.layout.land
    private val castle = land[7]

    /** Around the middle of the island, clockwise from the top, with no barbarian on its sides, of which each begins at the corner with its number. */
    private val ring = land[9].corners
    private val sides = land[9].sides

    /** Where paths go to the plaza of the castle, along its land. */
    private val ways = open.island.plazas.getValue(castle)

    private fun CatanState.at(corner: Corner, train: Train = Train.FIRST, load: Ware? = null, seat: Seat = turn) = hauling(seat, Wagon(corner, train, load))

    private fun CatanState.wagon(seat: Seat = me) = wagoning.wagons.getValue(seat)

    /** With barbarians only on these. */
    private fun CatanState.beset(vararg paths: Side) = copy(own = wagoning.copy(barbarians = paths.toSet()))

    private fun CatanState.setsOff() = plays(Say.drive)

    private val CatanState.stops get() = moves().filterIsInstance<Move.Play>().filter { it.from == Piles.stop(wagon(turn).at) }.map { it.to }.toSet()

    private fun CatanState.goes(to: Corner) = plays(Move.Play(Piles.stop(wagon(turn).at), listOf(wagoning.standing(wagon(turn).at).indexOf(turn)), Piles.stop(to)))

    private fun CatanState.shifts(from: Side, to: Side) = plays(Move.Play(Piles.path(from), listOf(0), Piles.path(to)))

    private fun CatanState.charges(side: Side, face: Int) = Catan.onward(plays(Piles.path(side).touched).copy(dice = listOf(face)))!!

    private val CatanState.left get() = (phase as Hauling).left

    private fun CatanState.purse(gold: Int, seat: Seat = me) = holding(seat, hand(seat).cards + List(gold) { GOLD })

    @Test
    fun theTradeHexesLieAsInTheBookAndTheRestAtRandom() {
        for (players in 3..6) for (seed in 1L..20L) {
            val start = Catan.start(players, Scenario.WAGONS.told, seed)
            val terrain = start.island.terrain.values.toList()
            val numbers = start.island.numbers
            val letters = terrain.map { it.letter }.sorted().joinToString("")

            if (players < 5) {
                assertEquals(listOf(2 to Terrain.QUARRY, 7 to Terrain.CASTLE, 18 to Terrain.GLASSWORKS), terrain.withIndex().filter { (_, it) -> !it.isNumbered }.map { (at, it) -> at to it })
                assertEquals("cffffggghhhkmmmpppq", letters)
                assertEquals("without the 2 and the 12", listOf(3, 3, 4, 4, 5, 5, 6, 6, 8, 8, 9, 9, 10, 10, 11, 11), numbers.values.sorted())
                assertTrue(numbers.filterValues { it == 6 || it == 8 }.keys.let { red -> red.none { hex -> hex.beside.any(red::contains) } })
            } else {
                val trade = mapOf(0 to Terrain.QUARRY, 3 to Terrain.GLASSWORKS, 15 to Terrain.GLASSWORKS, 18 to Terrain.CASTLE, 21 to Terrain.QUARRY, 33 to Terrain.QUARRY, 36 to Terrain.GLASSWORKS)
                assertEquals(trade + mapOf(5 to Terrain.DESERT, 31 to Terrain.DESERT), terrain.withIndex().filter { (_, it) -> !it.isNumbered }.associate { (at, it) -> at to it })
                assertEquals("cddffffffgggggghhhhhkkkmmmmmppppppqqq", letters)
                assertEquals(listOf(6, 10, 4, 3, 12, 8, 3, 5, 10, 5, 9, 11, 8, 12, 2, 6, 11, 9, 4, 9, 5, 3, 6, 2, 11, 4, 10, 8), numbers.values.toList())
                assertEquals(11, start.island.harbors.size)
            }

            assertEquals(3, start.wagoning.barbarians.size)
            assertEquals("5 gold each", List(players) { 5 }, start.gold)
        }

        assertNotEquals(trade(seed = 1).island.terrain, trade(seed = 2).island.terrain)
        assertEquals(setOf(setOf(1, 5), setOf(8, 12), setOf(14, 15)), open.wagoning.barbarians.map { side -> side.hexes.map(land::indexOf).toSet() }.toSet())
    }

    @Test
    fun everyoneStartsWithACityAndTheirWagonThere() {
        val start = Catan.start(3, Scenario.WAGONS.told, 1).startedBy(me)
        assertEquals(Build.SETTLEMENT, start.placing(me))

        val corner = start.startCorners.first()
        val placed = start.copy(phase = Phase.Placing(me)).places(Build.CITY, Piles.corner(corner))
        assertEquals(corner, placed.wagon().at)
        assertEquals(listOf(Print.TRAIN_1), placed.own.lasting(me))
        assertEquals("a card for each land, and the gold", corner.hexes.count(start.island.numbers::containsKey) + 5, placed.hand(me).size)
    }

    @Test
    fun aTradeHexHasFourPathsToItsPlazaAndIsShutTowardTheSea() {
        for (at in listOf(2, 7, 18)) {
            val hex = land[at]
            val corners = open.island.plazas.getValue(hex)

            assertEquals("those with other land beside them", hex.corners.filter { corner -> corner.hexes.any { it != hex && it in land } }, corners)
            assertEquals(4, corners.size)
            assertTrue(open.startCorners.none { it in hex.corners && it !in corners || it.isPlaza })
            assertEquals("4 inside and 3 along the land", 7, open.island.sides(Build.ROAD).count { hex in it.hexes })
        }

        val inner = Side(setOf(castle.plaza, ways.first()))
        val road = open.with(ways.first() to me).laying(Build.ROAD, listOf(inner))
        assertTrue(inner in open.with(ways.first() to me).openSides(me, Build.ROAD))
        assertTrue("on from the plaza", road.openSides(me, Build.ROAD).containsAll(ways.drop(1).map { Side(setOf(castle.plaza, it)) }))
        assertTrue("but nobody settles there", road.settlementCorners(me).none { it.isPlaza })
        assertTrue("and a plaza is not too near", ways.last() in road.laying(Build.ROAD, listOf(Side(setOf(castle.plaza, ways.last())))).settlementCorners(me))
    }

    @Test
    fun withFiveOrSixPlayersTheNewOnesHavePathsToEveryCorner() {
        val large = trade(5)
        val roads = large.island.plazas.map { (hex, corners) -> corners.size to large.island.sides(Build.ROAD).count { hex in it.hexes } }

        assertEquals(listOf(4 to 7, 6 to 12, 6 to 12, 6 to 12, 6 to 12, 6 to 12, 4 to 7), roads)
        assertEquals(mapOf(Terrain.CASTLE to 18, Terrain.QUARRY to 18, Terrain.GLASSWORKS to 18), large.wagoning.stocks.mapValues { it.value.size })
        assertTrue(large.island.harbors.keys.all { side -> side.ends.any(large.island.corners::contains) })
    }

    @Test
    fun aStepCostsTwoOrOneByRoadAndGoldForAnothers() {
        val mine = open.at(ring[0]).laying(Build.ROAD, sides.take(4)).setsOff()
        assertEquals(4, mine.left)
        assertEquals("four steps by its own roads", 0, mine.goes(ring[4]).left)
        assertEquals(1, mine.goes(ring[3]).left)

        val theirs = open.at(ring[0]).laying(Build.ROAD, sides.subList(1, 3), other).setsOff()
        val paid = theirs.goes(ring[3])
        assertEquals("one without a road, and two of another's", 0, paid.left)
        assertEquals(listOf(3, 7, 5), paid.gold)
        assertFalse("nor as if there were no road", Piles.stop(ring[2]) in theirs.purse(0).stops)
        assertTrue(Piles.stop(ring[1]) in theirs.purse(0).stops)

        val beset = open.at(ring[0]).laying(Build.ROAD, sides.take(2)).beset(sides[0]).setsOff()
        assertEquals("two more for a barbarian", 0, beset.goes(ring[2]).left)
        assertFalse("and four without a road", Piles.stop(ring[1]) in open.at(ring[0]).beset(sides[0]).setsOff().goes(ring[5]).stops)
    }

    @Test
    fun itGoesTheWayThatCostsTheLeastGold() {
        val both = open.at(ring[0], Train.THIRD).laying(Build.ROAD, sides.take(2), other).setsOff()
        assertEquals("around for nothing", listOf(5, 5, 5), both.copy(routes = both.routes + sides.drop(2).associateWith { Laid(me, Build.ROAD) }).goes(ring[2]).gold)

        val there = both.goes(ring[1])
        assertEquals("or the short way, corner by corner, or as far as it can without", listOf(4, 6, 5), there.gold)
        assertEquals(listOf(3, 7, 5), there.goes(ring[2]).gold)
    }

    @Test
    fun aGrainTakesItTwoPointsFartherOnce() {
        val start = open.at(ring[0])
        assertFalse(Piles.stop(ring[3]) in start.setsOff().stops)

        val fed = start.holds(me, "grain grain").setsOff().goes(ring[3])
        assertEquals(1, fed.hand(me).count(GRAIN::equals))
        assertEquals("three steps, and no second grain", emptySet<Any>(), fed.stops)

        val late = start.holds(me, "grain").setsOff().goes(ring[2])
        assertEquals("also once its own are used up", setOf(Piles.stop(ring[1]), Piles.stop(ring[3])), late.stops intersect ring.map(Piles::stop).toSet())
        assertEquals("nobody pays while it may go without", 1, late.hand(me).size)
        assertEquals("nor is anyone told whether they could", late.reach, late.holding(me, emptyList()).reach)
    }

    @Test
    fun aPlazaStopsItAndGivesItSomethingToDeliver() {
        val there = open.at(ways.first()).laying(Build.ROAD, ways.map { Side(setOf(castle.plaza, it)) }).setsOff()
        assertFalse("not even by its own roads does it go on", Piles.stop(ways.last()) in there.stops)

        val loaded = there.goes(castle.plaza)
        assertEquals(open.wagoning.stocks.getValue(Terrain.CASTLE).first(), loaded.wagon().load)
        assertTrue(loaded.wagon().load in listOf(Ware.TOOLS, Ware.SAND))
        assertEquals("for no gold or point", listOf(5, 0), listOf(loaded.gold(me), loaded.points(me)))
        assertEquals(listOf(12, 11), listOf(open, loaded).map { it.wagoning.stocks.getValue(Terrain.CASTLE).size })
        assertEquals(listOf(endTurn), loaded.moves())
    }

    @Test
    fun deliveriesArePointsAndGold() {
        assertEquals(mapOf(Ware.TOOLS to Terrain.QUARRY, Ware.SAND to Terrain.GLASSWORKS, Ware.MARBLE to Terrain.CASTLE, Ware.GLASS to Terrain.CASTLE), Ware.entries.associateWith { it.wanted })

        for ((train, gold) in Train.entries.zip(1..5)) {
            val delivered = open.at(ways.first(), train, Ware.GLASS).setsOff().goes(castle.plaza)

            assertEquals("$train", 5 + gold, delivered.gold(me))
            assertEquals(1 + if (train == Train.FIFTH) 1 else 0, delivered.points(me))
            assertEquals("and the next is loaded", open.wagoning.stocks.getValue(Terrain.CASTLE).first(), delivered.wagon().load)
        }

        val wrong = open.at(ways.first(), load = Ware.TOOLS).setsOff().goes(castle.plaza)
        assertEquals("nobody there wants it, nor has any room for more", listOf(Ware.TOOLS, 0, 5), wrong.run { listOf(wagon().load, points(me), gold(me)) })
        assertEquals(12, wrong.wagoning.stocks.getValue(Terrain.CASTLE).size)

        val last = open.at(ways.first(), load = Ware.GLASS).carted { copy(stocks = stocks + (Terrain.CASTLE to emptyList())) }
        val emptied = last.setsOff().goes(castle.plaza)
        assertEquals("there may be none left", listOf(null, 1), emptied.run { listOf(wagon().load, points(me)) })
        assertEquals("delivers glass for 1 gold and finds nothing to load", emptied.notice?.text)

        val across = last.laying(Build.ROAD, ways.map { Side(setOf(castle.plaza, it)) }, other).setsOff().goes(castle.plaza)
        assertEquals("and whom it paid is told too", "pays ${other.named} 1 gold, delivers glass for 1 gold and finds nothing to load", across.notice?.text)
    }

    @Test
    fun aBaggageTrainGetsBetterCardByCard() {
        val costs = listOf("lumber wool ore", "lumber wool ore", "lumber lumber wool ore", "lumber lumber wool ore")
        val points = listOf(4, 5, 6, 7, 7)
        val upgrade = Move.Flip(Piles.train(me), Piles.played(me))

        val best = costs.foldIndexed(open.at(ring[0])) { at, state, cost ->
            assertEquals(points[at], state.setsOff().left)
            assertFalse(upgrade in state.holds(me, cost.substringAfter(' ')).moves())

            state.holds(me, cost).plays(upgrade).also { assertEquals(emptyList<Resource>(), it.hand(me)) }
        }

        assertEquals(points.last(), best.setsOff().left)
        assertEquals("the last is a point", 1, best.points(me))
        assertFalse("and there is no more", upgrade in best.holds(me, "lumber lumber wool ore").moves())
    }

    @Test
    fun aBarbarianIsDrivenOffByTheNumbersOnTheCard() {
        val far = open.island.sides.first { it.ends.none(ring::contains) && it !in open.wagoning.barbarians }

        for ((train, least) in Train.entries.zip(listOf(7, 6, 5, 4, 3))) {
            val beset = open.at(ring[0], train).beset(sides[0]).setsOff()

            assertEquals("$train", train != Train.FIRST, Piles.path(sides[0]).touched in beset.moves())
            if (train != Train.FIRST) for (face in 1..6) {
                val rolled = beset.charges(sides[0], face)
                assertEquals("$train rolls $face", face >= least, rolled.phase is Shifting)

                if (face >= least) {
                    val gone = rolled.shifts(sides[0], far)
                    assertEquals(setOf(far), gone.wagoning.barbarians)
                    assertEquals("whose path it then takes", ring[1], gone.wagon().at)
                    assertEquals(train.points - 2, gone.left)
                } else {
                    assertFalse("once a turn", Piles.path(sides[0]).touched in rolled.moves())
                    assertEquals("and goes on past it, for more", train.points - 4, rolled.goes(ring[1]).left)
                }
            }
        }

        val tired = open.at(ring[2], Train.SECOND).beset(sides[0]).setsOff().goes(ring[1])
        assertTrue(Piles.path(sides[0]).touched in tired.moves())
        assertFalse("not where it couldn't go on", Piles.path(sides[0]).touched in tired.copy(phase = Hauling(left = 1)).moves())
    }

    @Test
    fun drivingOneOffTakesNoCard() {
        val road = open.island.sides(Build.ROAD).first { it.ends.none(ring::contains) && it !in open.wagoning.barbarians }
        val gone = open.at(ring[0], Train.FIFTH).beset(sides[0]).laying(Build.ROAD, listOf(road), other).holds(other, "wool").setsOff().charges(sides[0], 6).shifts(sides[0], road)

        assertEquals(listOf(WOOL), gone.hand(other).cards)
    }

    @Test
    fun aSevenMovesABarbarianAndTakesACardFromWhoeversRoadIsThere() {
        val from = open.wagoning.barbarians.first()
        val seven = open.laying(Build.ROAD, listOf(sides[0]), other).laying(Build.ROAD, listOf(sides[1])).holds(other, "wool").purse(5, other).rolls(3, 4).last()

        assertEquals(Shifting(), seven.phase)
        assertEquals("any of the three, to any path without one", 3 * (open.island.sides.size - 3), seven.moves().size)

        val taken = seven.shifts(from, sides[0])
        assertEquals("a card, but no gold", listOf(1, 0, 5), listOf(taken.hand(me).cards.size, taken.hand(other).cards.size, taken.gold(other)))
        assertEquals(Phase.Playing, taken.phase)
        assertEquals("then there is nothing more to take", 5, taken.rolls(3, 4).last().shifts(sides[0], sides[3]).gold(other))
        assertEquals("nor from its own road or nobody's", listOf(1, 1), listOf(sides[1], sides[2]).map { seven.shifts(from, it).hand(other).cards.size })
    }

    @Test
    fun whatNoLandHasIsRolledAgain() {
        for (dice in listOf(intArrayOf(1, 1), intArrayOf(6, 6))) {
            assertTrue(open.rolls(*dice).count { it.phase == Phase.Rolled } > 1)
            assertEquals("but with 5 or 6 players there are both", 1, trade(6).rolls(*dice).count { it.phase == Phase.Rolled })
        }
        assertEquals(1, open.rolls(2, 4).count { it.phase == Phase.Rolled })
    }

    @Test
    fun aKnightMovesOneTooAndCountsForTheLargestArmy() {
        val from = open.wagoning.barbarians.first()
        val played = (1..3).fold(open.at(ring[0]).laying(Build.ROAD, listOf(sides[0]), other).holds(other, "wool")) { state, at ->
            state.copy(hasPlayed = false).playing(Print.PATROL).run { shifts(wagoning.barbarians.first(), if (at == 1) sides[0] else open.island.sides.first { it !in wagoning.barbarians && it !in routes }) }
        }

        assertEquals(1, played.hand(me).cards.size)
        assertEquals(me, played.largest)
        assertEquals(2, played.points(me))

        val midway = open.at(ring[0]).with(Print.PATROL).setsOff().goes(ring[1])
        val cleared = midway.plays(midway.card).shifts(from, sides[3])
        assertEquals("also while its wagon moves, which then goes on", midway.phase, cleared.phase)
    }

    @Test
    fun aSwiftJourneyMovesItOnceMore() {
        val start = open.at(ways.first(), load = Ware.GLASS).with(Print.SWIFT_JOURNEY)
        assertFalse(start.card in start.moves())
        assertFalse("not before it has moved", start.card in start.setsOff().moves())

        val there = start.holds(me, "grain").setsOff().goes(castle.plaza)
        val again = there.plays(there.card)
        assertEquals("also from a plaza", 4, again.left)
        assertTrue(Piles.stop(ways.first()) in again.stops)
        assertTrue("and for another grain", again.goes(ways.first()).goes(ways.first().beside.first { it in open.island.corners }).stops.isNotEmpty())
        assertFalse("but one card a turn", there.card in again.with(Print.SWIFT_JOURNEY).moves())
    }

    @Test
    fun theDecksAreTheBooks() {
        fun counts(players: Int) = trade(players).deck.groupingBy { it }.eachCount()
        val points = CRAFTS.associateWith { 1 }

        assertEquals(mapOf(Print.PATROL to 16, Print.ROAD_BUILDING to 3, Print.SWIFT_JOURNEY to 3) + points, counts(4))
        assertEquals(mapOf(Print.PATROL to 22, Print.ROAD_BUILDING to 6, Print.SWIFT_JOURNEY to 6) + points, counts(5))
        assertEquals(1, open.with(Print.TOOLMAKING).points(me))
    }

    @Test
    fun thirteenPointsWinAndNoRoadIsTheLongest() {
        val long = open.with(ring[0] to me).laying(Build.ROAD, sides.take(5)).withLongestRoad()
        assertEquals(null, long.longest)

        val cities = open.copy(buildings = open.island.corners.take(6).associateWith { Building(me, isCity = true) }).at(ways.first(), load = Ware.MARBLE)
        assertFalse(cities.isOver)
        assertEquals("by a delivery", me, cities.setsOff().goes(castle.plaza).winner)
    }

    @Test
    fun whoeverPlaysAfterTheRollerMovesTheirWagonTooButNotWhereEveryoneOnlyBuilds() {
        val large = trade(6)
        val partner = large.copy(partIn = me, turn = large.paired!!).at(ring[0]).holds(large.paired!!, "lumber wool ore")
        val upgrade = Move.Flip(Piles.train(partner.turn), Piles.played(partner.turn))
        assertTrue(partner.moves().containsAll(listOf(Say.drive, upgrade)))

        val builder = partner.copy(allBuild = true)
        assertEquals(listOf(false, true), listOf(Say.drive, upgrade).map(builder.moves()::contains))
    }

    @Test
    fun wagonsShareACorner() {
        val both = open.at(ring[1], seat = other).at(ring[0]).setsOff().goes(ring[1])

        assertEquals("as they came", listOf(other, me), both.wagoning.standing(ring[1]))
        assertEquals(ring[2], both.goes(ring[2]).wagon().at)
    }

    @Test
    fun whatIsSeenAtOnceStaysWhereItIs() {
        fun CatanState.staysAt(pile: PileId, move: Move) =
            assertEquals(Catan.view(this, turn).atOnce(move)!!.view.pile(pile)!!.pieces, Catan.view(plays(move), turn).pile(pile)!!.pieces)

        val crowd = trade(4).at(ring[1], seat = Seat(2)).at(ring[1], seat = Seat(3)).at(ring[0]).setsOff()
        crowd.staysAt(Piles.stop(ring[1]), Move.Play(Piles.stop(ring[0]), listOf(0), Piles.stop(ring[1])))

        val general = open.at(ring[0]).copy(knights = listOf(3, 0, 0), largest = me).with(Print.PATROL)
        general.staysAt(Piles.played(me), general.card)
    }
}
