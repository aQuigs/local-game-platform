package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.GOLD
import com.sqftware.gamenight.games.catan.Resource.GRAIN
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InvasionRulesTest {
    private fun raid(players: Int = 3, seed: Long = 1) = tale(Scenario.ATTACK, players, seed)

    /** With no barbarian anywhere yet. */
    private val open = raid().massed()

    private val coast = open.invasion.barbarians.keys.toList()

    /** Where the island has hexes only inland and on the coast between two others with numbers, by the castle and across from it. */
    private val shore = coast[4]

    private val CatanState.invasion get() = own as Invasion

    private fun CatanState.invaded(change: Invasion.() -> Invasion) = copy(own = invasion.change())

    /** With only so many barbarians on each of these. */
    private fun CatanState.massed(vararg each: Pair<Hex, Int>) = invaded { copy(barbarians = barbarians.mapValues { 0 } + each) }

    private fun CatanState.ridden(vararg each: Pair<Side, Seat>) = invaded { copy(riders = each.associate { (side, seat) -> side to Rider(seat) }) }

    /** Each way things lie as they happen by themselves from here on. */
    private val CatanState.unfolding get() = generateSequence(this) { Catan.onward(it) }.toList()

    private fun CatanState.at(number: Int) = invasion.barbarians.filterKeys { island.numbers[it] == number }.values.toList()

    private fun CatanState.buys(card: Print) = copy(deck = listOf(card) + deck).holds(turn, "wool grain ore").plays(Move.Flip(Piles.deck, Piles.held(turn)))

    private val CatanState.targets: Set<PileId> get() = moves().filterIsInstance<Move.Play>().map { it.to }.toSet()

    private fun CatanState.rides(from: Side, to: Side) = plays(Move.Play(Piles.rider(from), listOf(0), Piles.rider(to)))

    private fun CatanState.farFrom(side: Side, paths: Int) = within(paths, side) { at -> at.ends.flatMap(island::sidesAt) }.filterValues { it == paths }.keys

    /** The first battle once the mover's part is over, with this on its die. */
    private fun CatanState.fought(face: Int) = Catan.onward(plays(endTurn).copy(dice = listOf(face)))!!

    @Test
    fun theNumbersLieAsInTheBookAndTheLandsUnderThemAtRandom() {
        for (players in 3..6) for (seed in 1L..20L) {
            val start = Catan.start(players, Scenario.ATTACK.told, seed)
            val (land, numbers) = start.box.layout.land to start.island.numbers
            val coast = land.filter { hex -> hex.beside.any { it !in land } && hex in numbers }
            fun letters(those: List<Hex>) = those.map { start.island.terrain.getValue(it).letter }.sorted().joinToString("")

            assertEquals(if (players > 4) "fffgghhhmmpp" else "ffgghhmppp", letters(coast))
            assertEquals(if (players > 4) "ffgggghhmmmppp" else "fgghmmp", letters(numbers.keys.filterNot(coast::contains)))
            assertEquals("every number is on the coast", (2..12).toSet() - 7, coast.map(numbers::getValue).toSet())
            assertEquals(if (players > 4) listOf(5, 5, 9, 9) else emptyList(), coast.map(numbers::getValue).groupBy { it }.values.filter { it.size > 1 }.flatten().sorted())
            assertEquals("clockwise from the castle", if (players > 4) listOf(5, 4, 12, 9, 3, 8, 9, 10, 11, 5, 2, 6) else listOf(4, 12, 9, 3, 8, 10, 11, 5, 2, 6), start.invasion.barbarians.keys.map(numbers::getValue))
            assertEquals(mapOf(2 to 1, 12 to 1), start.invasion.barbarians.filterValues { it > 0 }.mapKeys { numbers[it.key] })
        }

        assertNotEquals(raid(seed = 1).island.terrain, raid(seed = 2).island.terrain)
    }

    @Test
    fun everyoneStartsWithACityToo() {
        val start = Catan.start(3, Scenario.ATTACK.told, 1).startedBy(me)
        val spots = start.startCorners.filter { corner -> corner.hexes.all(start.island.numbers::containsKey) }
        var state = start

        while (state.phase is Phase.Placing) {
            val corner = state.freeCorners.first(spots::contains)
            state = state.places(state.placing(state.turn)!!, Piles.corner(corner))
            state = state.plays(state.moves().first())
        }

        assertEquals(listOf(3, 3, 3), state.seats.map(state::points))
        assertTrue(state.seats.all { state.hand(it).size == 3 && state.gold(it) == 0 })
        assertEquals("no barbarians land for those", start.invasion, state.invasion)
    }

    @Test
    fun threeBarbariansLandAtDifferentNumbersForWhateverIsBuilt() {
        val corner = open.freeCorners.first()
        val road = open.laying(Build.ROAD, listOf(open.island.sidesAt(corner).first())).holds(me, "brick lumber wool grain")

        for (seed in 1L..40L) {
            val built = road.copy(seed = seed).run { plays(build(Build.SETTLEMENT, Piles.corner(corner))) }
            assertTrue("nobody goes on before that", built.seats.all { built.moves(it).isEmpty() })

            val steps = built.unfolding
            val rolls = steps.mapNotNull { (it.phase as? Landing)?.numbers }.last()
            assertEquals(3, rolls.distinct().size)
            assertFalse(7 in rolls)
            assertEquals(Phase.Playing, steps.last().phase)
            assertEquals(rolls.toSet(), steps.last().invasion.barbarians.filterValues { it == 1 }.keys.map(open.island.numbers::getValue).toSet())
            assertEquals(3, steps.last().invasion.barbarians.values.sum())
        }

        val city = open.with(corner to me).holding(me, Build.CITY.cost).run { plays(build(Build.CITY, Piles.corner(corner))) }
        assertEquals("for a city as well", 3, city.unfolding.last().invasion.barbarians.values.sum())
    }

    @Test
    fun noneLandWhereThereAreThreeNorOnceAllHave() {
        val full = open.massed(*coast.map { it to 3 }.toTypedArray())
        assertEquals(full.invasion.barbarians, full.copy(phase = Landing()).unfolding.last().invasion.barbarians)

        val last = open.invaded { copy(prisoners = listOf(0, 34, 0)) }
        assertEquals("two are left", 2, last.copy(phase = Landing()).unfolding.last().invasion.barbarians.values.sum())
    }

    @Test
    fun aNumberThatIsOnTheCoastTwiceBringsTwo() {
        val large = raid(6).massed()

        assertEquals(listOf(1, 1), large.copy(phase = Landing(listOf(5)), dice = listOf(2, 3)).run { Catan.onward(this)!! }.at(5))
    }

    @Test
    fun aConqueredHexYieldsNothingAndNobodyBuildsThere() {
        val corner = shore.corners.first { corner -> corner.hexes.count(open.island.numbers::containsKey) > 1 }
        val number = open.island.numbers.getValue(shore)
        val settled = open.with(corner to me)
        fun paid(count: Int) = settled.massed(shore to count).rolls(1, number - 1).last().hand(me).size

        assertEquals(paid(0), paid(2))
        assertEquals("the other hex with that number still does", paid(0) - 1, paid(3))

        val side = open.island.sidesAt(corner).first { shore in it.hexes }
        assertTrue(side in settled.massed(shore to 2).openSides(me, Build.ROAD))
        assertFalse(side in settled.massed(shore to 3).openSides(me, Build.ROAD))

        val free = side.other(corner)
        val road = open.laying(Build.ROAD, listOf(side))
        assertTrue(free in road.massed(shore to 2).settlementCorners(me))
        assertFalse(free in road.massed(shore to 3).settlementCorners(me))
    }

    @Test
    fun aBuildingWithOnlyConqueredLandAroundItCountsForNothing() {
        val harbor = open.island.harbors.keys.first { side -> side.hexes.any { it == shore || it in coast } }
        val hex = harbor.hexes.first(coast::contains)
        val corner = harbor.ends.minBy { it.hexes.count(open.island.land::contains) }
        val lands = corner.hexes.filter(open.island.land::contains)
        val settled = open.with(corner to me)
        val taken = settled.massed(*lands.map { it to 3 }.toTypedArray())

        assertTrue(hex in lands)
        assertEquals(1, settled.points(me))
        assertEquals(0, taken.points(me))
        assertTrue(Resource.RAW.any { settled.ratio(me, it) < 4 })
        assertTrue("its harbor is no use", Resource.RAW.all { taken.ratio(me, it) == 4 })
        assertFalse(corner in taken.cityCorners)
        assertEquals("until any of them is free", 1, taken.massed(lands.first() to 2).points(me))

        val inland = shore.corners.first { it.hexes.count(open.island.numbers::containsKey) == 3 }
        assertEquals("land that they never come to keeps it", 1, open.with(inland to me).massed(*coast.map { it to 3 }.toTypedArray()).points(me))
    }

    @Test
    fun knighthoodPutsAKnightAtTheCastle() {
        val bought = open.buys(Print.KNIGHTHOOD)
        assertEquals(open.invasion.gates.map(Piles::rider).toSet(), bought.targets)
        assertEquals(listOf(Print.KNIGHTHOOD), bought.own.played(bought, me))
        assertEquals(6, open.invasion.gates.size)
        assertEquals(12, raid(5).invasion.gates.size)

        val gate = open.invasion.gates.first()
        val placed = bought.plays(Move.Play(Piles.placing(me), listOf(0), Piles.rider(gate)))
        assertEquals(mapOf(gate to Rider(me)), placed.invasion.riders)
        assertEquals("where there is one already, no other goes", 5, placed.buys(Print.KNIGHTHOOD).targets.size)
        assertEquals("nothing is kept", emptyList<Print>(), placed.heldBy(me))

        val all = open.ridden(*(open.island.sides - open.invasion.gates).take(6).map { it to me }.toTypedArray())
        assertEquals("with six out, it does nothing", Phase.Playing, all.buys(Print.KNIGHTHOOD).phase)
        assertEquals(6, all.invasion.riders.size)
    }

    @Test
    fun theSwiftKnightGoesOnAnyPath() {
        val taken = (open.island.sides - open.invasion.gates).first()

        assertEquals((open.island.sides - taken).map(Piles::rider).toSet(), open.ridden(taken to other).buys(Print.SWIFT_KNIGHT).targets)
    }

    @Test
    fun treasonPaysGoldAndMovesTwoBarbariansBetweenFourHexes() {
        val (a, b, c, d) = coast
        val bought = open.massed(a to 3, b to 1, c to 1, d to 3).buys(Print.TREASON)
        fun CatanState.moves(from: Hex, to: Hex) = plays(Move.Play(Piles.barbarians(from), listOf(invasion.barbarians.getValue(from) - 1), Piles.barbarians(to)))
        fun CatanState.pairs() = moves().map { it as Move.Play }.map { play -> coast.single { Piles.barbarians(it) == play.from } to coast.single { Piles.barbarians(it) == play.to } }

        assertEquals(2, bought.gold(me))
        assertTrue("never to where they are three", bought.pairs().none { it.second in setOf(a, d) })
        assertEquals(setOf(a, b, c, d), bought.pairs().map { it.first }.toSet())

        val once = bought.moves(a, coast[5])
        assertEquals(setOf(b, c, d), once.pairs().map { it.first }.toSet())
        assertTrue("four different hexes", once.pairs().none { (from, to) -> to in setOf(a, coast[5], from) })

        val twice = once.moves(d, b)
        assertEquals(listOf(2, 2, 1, 2), listOf(a, b, c, d).map(twice.invasion.barbarians::getValue))
        assertEquals(Phase.Playing, twice.phase)

        val two = open.massed(a to 1, b to 1).buys(Print.TREASON)
        assertTrue("the first leaves another to move", two.pairs().none { it.second in setOf(a, b) })
    }

    @Test
    fun treasonTakesWhatIsLackingFromThoseYetToLand() {
        fun moved(state: CatanState) = generateSequence(state.buys(Print.TREASON)) { now -> if (now.phase is Betraying) now.plays(now.moves().first()) else null }.last()

        assertEquals(2, moved(open).invasion.barbarians.values.count { it == 1 })
        val one = moved(open.massed(coast[0] to 1))
        assertEquals("one of them is moved", 0, one.invasion.barbarians.getValue(coast[0]))
        assertEquals(2, one.invasion.barbarians.values.sum())
        assertEquals("there may be none", 0, moved(open.invaded { copy(prisoners = listOf(0, 36, 0)) }).invasion.barbarians.values.sum())
    }

    @Test
    fun intrigueTakesABarbarianPrisoner() {
        val bought = open.massed(coast[0] to 3, coast[1] to 1).buys(Print.CAPTURE)
        assertEquals(setOf(coast[0], coast[1]).map { Piles.barbarians(it).touched }.toSet(), bought.moves().toSet())

        val taken = bought.plays(Piles.barbarians(coast[0]).touched)
        assertEquals(listOf(1, 0, 0), taken.invasion.prisoners)
        assertEquals(2, taken.invasion.barbarians[coast[0]])

        val none = open.copy(deck = listOf(Print.CAPTURE, Print.KNIGHTHOOD, Print.TREASON)).holds(me, "wool grain ore").plays(Move.Flip(Piles.deck, Piles.held(me)))
        assertEquals("with none to take, another card is drawn", Mustering(Print.KNIGHTHOOD), none.phase)
        assertEquals(listOf(Print.TREASON), none.deck)
    }

    @Test
    fun theCardsAreShuffledAgainOnceAllHaveBeenPlayed() {
        assertEquals(26, open.deck.size)
        assertEquals(open.deck.sorted(), open.copy(deck = emptyList()).buys(Print.TREASON).deck.sorted())
    }

    @Test
    fun aKnightRidesThreePathsAndTwoMoreForAGrain() {
        val from = (open.island.sides - open.invasion.gates).first { side -> open.farFrom(side, 3).size > 4 }
        val near = open.farFrom(from, 1).first { it !in open.invasion.gates }
        val riding = open.ridden(from to me, near to other).holds(me, "grain").plays(Say.ride)
        val reached = (1..3).flatMap { open.farFrom(from, it) }.toSet() - near - open.invasion.gates

        assertEquals("past another, but not to where it is", reached.map(Piles::rider).toSet(), riding.targets)
        assertFalse("nothing else is done after that", riding.moves().any { it !is Move.Play && it != endTurn })

        val end = open.farFrom(from, 3).first(reached::contains)
        val there = riding.rides(from, end)
        assertEquals(listOf(GRAIN), there.hand(me))
        assertTrue(there.targets.isNotEmpty())

        val next = there.farFrom(end, 1).first { Piles.rider(it) in there.targets }
        val farther = there.rides(end, next)
        assertEquals("for a grain", emptyList<Resource>(), farther.hand(me))
        assertTrue("and one more", farther.targets.isNotEmpty())
        assertEquals(emptySet<PileId>(), farther.rides(next, farther.farFrom(next, 1).first { Piles.rider(it) in farther.targets }).targets)
        assertEquals("not without", emptySet<PileId>(), there.holding(me, listOf(WOOL)).targets)

        val rested = there.plays(endTurn)
        assertTrue("again in the next turn", rested.invasion.riders.values.all { it.ridden == 0 })
    }

    @Test
    fun aKnightMayGoStepByStep() {
        val from = (open.island.sides - open.invasion.gates).first { side -> open.farFrom(side, 3).size > 4 }
        val one = open.farFrom(from, 1).first { it !in open.invasion.gates }
        val stepped = open.ridden(from to me).plays(Say.ride).rides(from, one)

        assertEquals(((1..2).flatMap { open.farFrom(one, it) }.toSet() - open.invasion.gates).map(Piles::rider).toSet(), stepped.targets)
    }

    @Test
    fun noKnightStaysAtTheCastle() {
        val gate = open.invasion.gates.first()
        val placed = open.ridden(gate to me)
        val asked = placed.plays(endTurn)

        assertEquals("the turn goes on until it has left", Riding, asked.phase)
        assertEquals(me, asked.turn)
        assertFalse(endTurn in asked.moves())
        assertTrue(asked.targets.none { it in open.invasion.gates.map(Piles::rider) })

        val left = asked.plays(asked.moves().first())
        assertEquals(other, left.plays(endTurn).turn)
    }

    @Test
    fun aKnightWithNoPathFreeNearbyRidesFartherForAGrainAtOnce() {
        val gate = open.invasion.gates.first()
        val near = (1..3).flatMap { open.farFrom(gate, it) } - open.invasion.gates
        val stuck = open.ridden(gate to me, *near.map { it to other }.toTypedArray())

        assertEquals("or stays, for want of any", other, stuck.plays(endTurn).turn)

        val riding = stuck.holds(me, "grain").plays(endTurn)
        assertEquals((4..5).flatMap { open.farFrom(gate, it) }.map(Piles::rider).toSet(), riding.targets)
        assertEquals(emptyList<Resource>(), riding.plays(riding.moves().first()).hand(me))
    }

    @Test
    fun whoeverOnlyBuildsMovesNoOtherKnights() {
        val (gate, path) = open.invasion.gates.first() to (open.island.sides - open.invasion.gates).last()
        val building = open.copy(allBuild = true, turn = other, partIn = me).ridden(gate to other, path to other).plays(endTurn)

        assertEquals(setOf(Piles.rider(gate)), building.moves().filterIsInstance<Move.Play>().map { it.from }.toSet())
        assertFalse(Say.ride in open.copy(allBuild = true, turn = other, partIn = me).ridden(path to other).moves())
    }

    @Test
    fun moreKnightsThanBarbariansFreeAHex() {
        val (ne, e, se, sw) = shore.sides
        val held = open.massed(shore to 2).ridden(ne to me, e to me)
        assertEquals("as many are too few", other, held.plays(endTurn).turn)

        val freed = held.ridden(ne to me, e to me, se to me).plays(endTurn)
        assertEquals(0, freed.invasion.barbarians[shore])
        assertEquals(listOf(2, 0, 0), freed.invasion.prisoners)
        assertEquals(1, freed.points(me))
        assertEquals(1, freed.dice.size)

        val helped = held.ridden(ne to me, e to other, sw to third).plays(endTurn)
        assertEquals("each of three has one at most", 2, helped.invasion.prisoners.sum())
        assertTrue(helped.invasion.prisoners.all { it < 2 })
        assertEquals("and whoever lost the roll gets gold", helped.invasion.prisoners.map { if (it == 0) 3 else 0 }, helped.gold)
    }

    @Test
    fun whoeverHasTheMostKnightsThereTakesTheOneLeftOver() {
        val (ne, e, se, sw, w) = shore.sides
        val three = open.massed(shore to 3)

        assertEquals(listOf(1, 2, 0), three.ridden(ne to me, e to other, se to other, sw to other).plays(endTurn).invasion.prisoners)
        assertEquals("alike, each takes one", listOf(1, 1, 1), three.ridden(ne to me, e to other, se to third, sw to third).plays(endTurn).invasion.prisoners)

        val tied = (1L..20L).map { seed -> three.copy(seed = seed).ridden(ne to me, e to me, se to other, sw to other).plays(endTurn) }
        assertEquals("or a roll says who", setOf(listOf(2, 1, 0), listOf(1, 2, 0)), tied.map { it.invasion.prisoners }.toSet())
        assertTrue(tied.all { state -> state.gold == state.invasion.prisoners.take(2).map { if (it == 1) 3 else 0 } + 0 })
        assertEquals(setOf(listOf(1, 0, 0), listOf(0, 1, 0)), (1L..20L).map { seed -> open.copy(seed = seed).massed(shore to 1).ridden(ne to me, w to other).plays(endTurn).invasion.prisoners }.toSet())
    }

    @Test
    fun theDieSaysWhichKnightsFall() {
        val (ne, e, se, sw, w) = shore.sides
        val nw = shore.sides.last()
        val all = open.massed(shore to 1).ridden(ne to me, e to me, se to me, sw to other, w to other, nw to other)
        val fallen = mapOf(1 to setOf(nw, se), 2 to setOf(ne, sw), 3 to setOf(e, w), 4 to setOf(nw, se), 5 to setOf(ne, sw), 6 to setOf(e, w))

        for ((face, sides) in fallen) {
            val after = all.fought(face)

            assertEquals("on a $face", shore.sides.toSet() - sides, after.invasion.riders.keys)
            assertEquals("each is worth 3 gold", all.plays(endTurn).gold.mapIndexed { at, gold -> gold + if (at < 2) 3 else 0 }, after.gold)
        }

        val none = open.massed(shore to 1).ridden(ne to me, e to me).fought(1)
        assertEquals(2, none.invasion.riders.size)
        assertEquals("then the turn passes", other, none.unfolding.last().turn)
    }

    @Test
    fun whoeverIsLeftFightsForTheNextHexToo() {
        val (shore, next) = coast.zipWithNext().first { (one, next) -> next in one.beside }
        val between = shore.sides.single { it in next.sides }
        val (one, two) = listOf(shore, next).map { hex -> hex.sides.first { it != between && (dieFor(hex, it) !in setOf(dieFor(shore, between), dieFor(next, between))) } }
        val both = open.massed(shore to 1, next to 1).ridden(between to me, one to me, two to me)
        val face = (1..3).first { it !in setOf(dieFor(shore, between), dieFor(shore, one)) }

        assertEquals(listOf(2, 0, 0), both.fought(face).unfolding.last().invasion.prisoners)
        assertEquals("but not one that has fallen", listOf(1, 0, 0), both.fought(dieFor(shore, between)).unfolding.last().invasion.prisoners)
    }

    /** What of a 1, a 2 and a 3 a knight there falls on. */
    private fun dieFor(hex: Hex, side: Side) = (hex.sides.indexOf(side) + 1) % 3 + 1

    @Test
    fun twoPrisonersAreAPointAndCanWinAsTheTurnEnds() {
        val (ne, e) = shore.sides
        fun points(count: Int) = open.invaded { copy(prisoners = listOf(count, 0, 0)) }.points(me)
        assertEquals(listOf(0, 0, 1, 1, 2), (0..4).map(::points))

        val corners = open.island.corners.filter { corner -> corner.hexes.none { it == shore } }.take(5)
        val nearly = open.copy(buildings = corners.associateWith { Building(me, isCity = true) }).massed(shore to 1).ridden(ne to me, e to me).invaded { copy(prisoners = listOf(3, 0, 0)) }
        assertEquals(11, nearly.points(me))

        val won = nearly.plays(endTurn)
        assertEquals(me, won.winner)
        assertTrue(won.isOver)
    }

    @Test
    fun aSevenTakesACardFromAnyone() {
        val seven = open.holds(other, "wool").holds(third, "ore").rolls(3, 4).last()

        assertEquals(Phase.Stealing(setOf(other, third)), seven.phase)
        assertEquals(null, open.robber)
        assertEquals(1, seven.plays(Move.Point(third)).hand(me).size)
    }

    @Test
    fun goldBuysAsAlongTheRivers() {
        val paid = open.holding(me, List(2) { GOLD }).plays(Piles.gold(me).touched).plays(Piles.gold(me).touched).plays(Piles.stack(WOOL).touched)

        assertEquals(listOf(WOOL), paid.plays(Say.bank).hand(me))
    }

    @Test
    fun bothPartsOfAPairedTurnEndWithBattles() {
        val large = raid(6).massed().run { massed(invasion.barbarians.keys.elementAt(4) to 1) }
        val hex = large.invasion.barbarians.keys.elementAt(4)
        val partner = large.copy(partIn = me, turn = large.paired!!)
        val (ne, e) = hex.sides

        assertEquals(1, partner.ridden(ne to partner.turn, e to partner.turn).plays(endTurn).invasion.prisoners[partner.turn.index])
    }
}
