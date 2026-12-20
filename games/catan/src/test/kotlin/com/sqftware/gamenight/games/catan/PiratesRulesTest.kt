package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.BRICK
import com.sqftware.gamenight.games.catan.Resource.GRAIN
import com.sqftware.gamenight.games.catan.Resource.LUMBER
import com.sqftware.gamenight.games.catan.Resource.ORE
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.with
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PiratesRulesTest {
    /** The Pirate Islands for 3 players as it is laid out, and the first to move, after the roll. */
    private val open = start(Scenario.PIRATES).copy(phase = Phase.Playing, hasRolled = true)

    private val CatanState.pirates get() = own as Pirates

    private val CatanState.quest get() = pirates.quests[turn.index]

    private val CatanState.line get() = shipsFrom(quest.port, turn).map { it.first }

    /** With as many ships more of the mover's on its way as there are to its fortress, or only so many. */
    private fun CatanState.sailedOn(count: Int = Int.MAX_VALUE) = generateSequence(this) { now -> now.own.course(now, turn)!!.firstOrNull()?.let { now.sailing(listOf(it), turn) } }.take(count.coerceAtMost(20) + 1).last()

    private fun CatanState.armed(count: Int) = copy(own = pirates.copy(warships = line.take(count).toSet()))

    private fun CatanState.having(vararg cards: Resource) = holding(turn, cards.toList())

    private fun CatanState.holdingKnight() = copy(held = held.with(turn, listOf(Print.KNIGHT)))

    private val knight = Move.Play(Piles.held(me), listOf(0), Piles.played(me))

    private val CatanState.attack get() = Piles.corner(quest.fortress).let { Move.Flip(it, it) }

    /** What comes of an attack whose die shows [face]. */
    private fun CatanState.attacking(face: Int) = Seafarers.onward(plays(attack).copy(dice = listOf(face)))!!

    /** Each way things lie as they happen by themselves after these dice. */
    private fun CatanState.unfolding(vararg dice: Int) = generateSequence(copy(dice = dice.toList(), phase = Phase.Rolled)) { Seafarers.onward(it) }.toList()

    /** With the fleet so many hexes before [hex]. */
    private fun CatanState.fleet(before: Int, hex: Hex) = pirates.round.let { round -> copy(pirate = round[(round.indexOf(hex) - before).mod(round.size)]) }

    /** Where the fleet comes by the mover's first settlement and nobody else's. */
    private val CatanState.raidedAt get() = pirates.round.first { builtBy(it) == listOf(turn) }

    @Test
    fun everyoneStartsWithASettlementAndAShipAndPlacesTwoMore() {
        for (players in Seafarers.players) {
            val start = start(Scenario.PIRATES, players)

            assertEquals(if (players == 3) setOf(Color.RED, Color.BLUE, Color.ORANGE) else COLORS.takeLast(players).toSet(), start.colors.toSet())
            assertNull(start.robber)
            assertTrue(start.seats.all { seat -> start.built(seat, isCity = false).keys == setOf(start.pirates.quests[seat.index].port) && start.routes.values.count { it == Laid(seat, Build.SHIP) } == 1 })
            assertTrue(start.pirates.quests.all { quest -> quest.port.hexes.any(start.island.open::contains) && listOf(quest.landing, quest.fortress).all { it.hexes.none(start.island.open::contains) } })
        }

        var state = start(Scenario.PIRATES).startedBy(other)
        val order = mutableListOf<Seat>()
        while (state.phase is Phase.Placing) {
            order += state.turn
            val corner = state.startCorners.first { corner -> corner.hexes.all(state.island.open::contains) }
            state = state.places(Build.SETTLEMENT, Piles.corner(corner))
            state = state.plays(state.moves().first())
        }

        assertEquals(listOf(1, 2, 0, 0, 2, 1).map(::Seat), order)
        assertEquals(Seat(1) to Phase.Playing, state.turn to state.phase)
        assertTrue(state.seats.all { state.built(it, isCity = false).size == 3 && state.left(it, Build.SETTLEMENT) == 1 && state.hand(it).isNotEmpty() })
    }

    @Test
    fun victoryPointCardsAreKnightsOrOutOfTheGame() {
        assertEquals(Box.BASE.developments.size - 5, start(Scenario.PIRATES, 3).deck.size)
        assertEquals(Box.BASE.developments.count { it == Print.KNIGHT } + 5, start(Scenario.PIRATES, 4).deck.count { it == Print.KNIGHT })
        assertTrue(Seafarers.players.all { players -> start(Scenario.PIRATES, players).deck.none(POINT_CARDS::contains) })
    }

    @Test
    fun eachLineIsAsLongAsTheBookHasItAndMeetsNoOther() {
        for (players in Seafarers.players) {
            val all = start(Scenario.PIRATES, players).run { seats.fold(this) { state, seat -> state.copy(turn = seat).sailedOn() } }
            val lines = all.seats.map { seat -> all.shipsFrom(all.pirates.quests[seat.index].port, seat).map { it.second } }

            assertEquals(lines.flatten().size, lines.flatten().toSet().size)
            for ((line, quest) in lines.zip(all.pirates.quests)) {
                assertEquals(if (players > 4) 10 else 9, line.size)
                assertEquals(quest.fortress, line.last())
                assertTrue(quest.landing in line)
            }
        }
    }

    @Test
    fun shipsGoOnlyOnTheShortestWayAndStay() {
        val rich = open.having(LUMBER, WOOL)

        assertTrue(rich.moves().filterIsInstance<Move.Play>().filter { it.to in rich.island.seaways.map(Piles::ship) }.map { it.to }.toSet().let { places -> places.isNotEmpty() && places == rich.own.course(rich, me)!!.map(Piles::ship).toSet() })
        assertTrue(rich.sailedOn().run { openSides(turn, Build.SHIP).isEmpty() })
        assertTrue("no ship moves", (0..9).all { rich.sailedOn(it).sailings.isEmpty() })

        val corners = open.sailedOn().shipsFrom(open.quest.port, me).map { it.second }
        val around = open.with(corners[1] to other).sailedOn().shipsFrom(open.quest.port, me).map { it.second }
        assertEquals(open.quest.fortress, around.last())
        assertFalse("around another's settlement", corners[1] in around)

        val met = open.sailedOn(1).with(corners[1] to other)
        assertEquals("on from another's settlement", met.own.course(met, me), met.copy(pirate = null).openSides(me, Build.SHIP))
        assertEquals(open.quest.fortress, met.sailedOn().shipsFrom(open.quest.port, me).last().second)

        val next = open.own.course(open, me)!!.first()
        val fleet = next.hexes.first { it in open.pirates.round }
        assertFalse("not by the fleet", next in open.copy(pirate = fleet).openSides(me, Build.SHIP))
    }

    @Test
    fun onlyItsOwnSeatSettlesWhereItsShipsLand() {
        val landed = open.sailedOn(5).having(BRICK, LUMBER, WOOL, GRAIN)
        val landing = Piles.corner(landed.quest.landing)
        val settle = landed.build(Build.SETTLEMENT, landing)

        assertEquals(landed.quest.landing, landed.shipsFrom(landed.quest.port, me).last().second)
        assertFalse(settle in open.sailedOn(4).having(BRICK, LUMBER, WOOL, GRAIN).moves())
        assertFalse(landed.copy(own = landed.pirates.copy(quests = landed.pirates.quests.with(me, landed.quest.copy(landing = open.quest.port)))).moves().contains(settle))

        val settled = landed.plays(settle)
        assertEquals(2, settled.points(me))
        assertTrue(settled.own.course(settled, me)!!.isNotEmpty())
        assertTrue(settled.settlementCorners(me).none { it.hexes.any(settled.island.barren::contains) })
        assertTrue("no road in anyone's way", settled.openSides(me, Build.ROAD).none(settled.island.sidesAt(landed.quest.landing)::contains))
        assertNull(settled.seenBy(me).pile(Piles.mark(landed.quest.landing)))
    }

    @Test
    fun aKnightMakesAWarshipOfTheFirstShipThatIsNone() {
        val sailed = open.sailedOn(2).holdingKnight()
        val first = sailed.plays(knight)

        assertEquals(setOf(sailed.line[0]), first.pirates.warships)
        assertEquals(Phase.Playing, first.phase)
        assertEquals("gets a warship", first.notice!!.text.takeLast(14))

        val second = first.holdingKnight().copy(hasPlayed = false, hasRolled = false).plays(knight)
        assertEquals(sailed.line.take(2).toSet(), second.pirates.warships)
        assertEquals(2, second.pirates.strength(second, me))
        assertFalse(second.hasRolled)

        assertTrue(knight in sailed.moves())
        assertFalse("nothing to make one of", knight in sailed.armed(3).moves())
    }

    @Test
    fun theFleetGoesAsFarAsTheLowerDieAndRobsWhoeverIsWeaker() {
        val hex = open.raidedAt
        val weak = open.fleet(before = 2, hex).having(ORE, ORE, ORE, WOOL)

        // By one 2, as nobody has a land that gives anything on a 7 to begin with
        val steps = weak.unfolding(2, 5)
        assertEquals(listOf(2, 1, 0), steps.take(3).map { weak.pirates.round.run { (indexOf(hex) - indexOf(it.pirate)).mod(size) } })
        assertEquals(listOf(4, 4, 3), steps.take(3).map { it.hand(me).size })
        assertEquals(Phase.Raiding(0), steps[2].phase)

        assertEquals("what is lost is not taken for what the lands give", listOf(Phase.Raiding(0)), weak.unfolding(1, 4).filter { it.isYielding }.map { it.phase })

        val city = weak.copy(buildings = weak.buildings + (weak.quest.port to Building(me, isCity = true)))
        assertEquals("a card more for the city", 2, city.unfolding(2, 5)[2].hand(me).size)
        assertEquals("not the one its others have", 4, weak.copy(turn = other).unfolding(1, 6).last { it.phase is Phase.Unfolding }.hand(me).size)
    }

    @Test
    fun whoeverIsStrongerTakesACardAndAsManyLeaveItAtThat() {
        val hex = open.raidedAt
        val strong = open.sailedOn(5).armed(3).fleet(before = 2, hex)
        val beaten = strong.unfolding(2, 5).last()

        assertEquals(Phase.Mining(mapOf(me to 1), then = Phase.Raiding(0)), beaten.phase)
        assertEquals("Take any card from the pirates", beaten.seenBy(me).ask)
        val taken = beaten.plays(Move.Flip(Piles.stack(ORE), Piles.hand(me)), me)
        assertEquals(listOf(ORE), taken.hand(me))
        assertEquals(Phase.Raiding(0), taken.phase)
        // The 7 goes on, with nobody to rob
        assertEquals(Phase.Playing, Seafarers.onward(taken)!!.phase)

        val even = strong.armed(2).having(WOOL).unfolding(2, 5)
        assertEquals(listOf(WOOL), even.last().hand(me))
        assertEquals(Phase.Playing, even.last().phase)
    }

    @Test
    fun nothingHappensWhereTheSeaIsCalm() {
        val large = start(Scenario.PIRATES, 5).copy(phase = Phase.Playing, hasRolled = true).having(WOOL)
        val calm = large.pirates.calm!!
        val beside = large.copy(buildings = large.buildings + (calm.corners[0] to Building(large.turn))).fleet(before = 1, calm)

        assertEquals(listOf(WOOL), beside.unfolding(1, 6).last().hand(large.turn))
        assertTrue(Seafarers.players.filter { it < 5 }.all { start(Scenario.PIRATES, it).pirates.calm == null })
    }

    @Test
    fun aSevenTakesACardFromAnyone() {
        val far = open.fleet(before = 1, open.pirates.round.first { open.builtBy(it).isEmpty() }).holding(other, listOf(ORE)).holding(Seat(2), listOf(ORE))
        val stealing = far.unfolding(1, 6).last()

        assertEquals(Phase.Stealing(setOf(other, Seat(2))), stealing.phase)
        assertEquals(listOf(ORE), stealing.plays(Move.Point(Seat(2))).hand(me))
    }

    @Test
    fun anAttackIsWonWithMoreWarshipsThanTheDieHas() {
        val ready = open.sailedOn().armed(4)

        assertFalse(open.sailedOn(7).run { attack in moves() })
        assertFalse(ready.copy(hasRolled = false).run { attack in moves() })
        assertEquals("Attack your fortress last", ready.seenBy(me).ask)

        val storming = ready.plays(ready.attack)
        assertEquals(Phase.Storming, storming.phase)
        assertEquals(1, storming.dice.size)

        val won = ready.attacking(3)
        assertEquals(2, won.pirates.quests[me.index].lairs)
        assertEquals(ready.routes, won.routes)
        assertEquals(other, won.turn)

        val even = ready.attacking(4)
        assertEquals(ready.routes.keys - ready.line.last(), even.routes.keys)
        val lost = ready.attacking(5)
        assertEquals(ready.routes.keys - ready.line.takeLast(2), lost.routes.keys)
        assertTrue(listOf(even, lost).all { it.pirates.quests == ready.pirates.quests && it.turn == other })
        assertEquals("no warship is lost", 4, lost.pirates.strength(lost, me))
    }

    @Test
    fun aFortressWithoutPiratesIsASettlementAndTheLastOfThemEndsTheFleet() {
        val last = open.sailedOn().armed(5).run { copy(own = pirates.copy(quests = pirates.quests.with(me, quest.copy(lairs = 1)))) }
        val taken = last.attacking(1)
        val fortress = last.quest.fortress

        assertEquals("one of 5 is built and one held back for the fortress", 3, last.left(me, Build.SETTLEMENT))
        assertEquals(Building(me), taken.buildings[fortress])
        assertEquals(last.left(me, Build.SETTLEMENT), taken.left(me, Build.SETTLEMENT))
        assertEquals(2, taken.points(me))
        assertNotEquals(null, taken.pirate)
        assertFalse(taken.copy(turn = me, hasRolled = true).run { attack in moves() })
        assertTrue(last.build(Build.CITY, Piles.corner(fortress)) in taken.copy(turn = me, hasRolled = true).having(GRAIN, GRAIN, ORE, ORE, ORE).moves())

        val alone = last.copy(own = last.pirates.copy(quests = last.pirates.quests.map { if (it == last.quest) it else it.copy(lairs = 0) })).attacking(1)
        assertNull(alone.pirate)
        assertEquals(Phase.Playing, Seafarers.onward(alone.copy(phase = Phase.Rolled, dice = listOf(1, 1)))!!.phase)
    }

    @Test
    fun onlyTenPointsWithItsFortressWin() {
        val cities = open.island.corners.filter { it.hexes.all(open.island.open::contains) }.take(5).associateWith { Building(me, isCity = true) }
        val rich = open.sailedOn().armed(5).run { copy(buildings = buildings + cities, own = pirates.copy(quests = pirates.quests.with(me, quest.copy(lairs = 1)))) }

        assertEquals(11, rich.points(me))
        assertFalse(rich.isOver)
        val won = rich.attacking(2)
        assertTrue(won.isOver)
        assertEquals("wins with 12 points", won.ending!!.word.text)
        assertEquals(me, won.ending!!.word.seat)
    }

    @Test
    fun aPairedPlayerMayAttackButNobodyWhileOthersOnlyBuild() {
        val ready = start(Scenario.PIRATES, 6).copy(phase = Phase.Playing, hasRolled = true).sailedOn().armed(2).copy(partIn = Seat(3))

        assertTrue(ready.attack in ready.moves())
        assertEquals(Seat(4), ready.attacking(1).turn)
        assertFalse(ready.copy(allBuild = true).run { attack in moves() })
        assertTrue(endTurn in ready.moves())
    }
}
