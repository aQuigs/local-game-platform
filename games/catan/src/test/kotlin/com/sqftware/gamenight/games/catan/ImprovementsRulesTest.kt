package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.CLOTH
import com.sqftware.gamenight.games.catan.Resource.COIN
import com.sqftware.gamenight.games.catan.Resource.GRAIN
import com.sqftware.gamenight.games.catan.Resource.LUMBER
import com.sqftware.gamenight.games.catan.Resource.ORE
import com.sqftware.gamenight.games.catan.Resource.PAPER
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.watched
import com.sqftware.gamenight.table.with
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImprovementsRulesTest {
    private val open = realm().around(me, cities = listOf(0)).around(other, cities = listOf(2))

    private fun CatanState.wealthy() = holding(me, List(12) { CLOTH } + List(12) { COIN } + List(12) { PAPER })

    /** Only a city of the mover's, at the top of this land. */
    private fun cityAt(land: Int) = realm().run { copy(buildings = mapOf(lands[land].corners[0] to Building(me, isCity = true))) }

    @Test
    fun someoneWithoutASeatSeesWhatKindsOfCardsEachHolds() {
        val state = open.with(Print.SMITH)

        assertEquals(listOf(PrintedCard(Print.SCIENCE_CARD)), watched(state.seats.map(state::seenBy), before = null).pile(Piles.held(me))!!.pieces)
    }

    @Test
    fun everyoneStartsWithASettlementThenACityWhichPaysResourcesAlone() {
        var state = CitiesKnights.start(3, Rules.DEFAULT, 1).startedBy(me)
        val order = mutableListOf<Pair<Seat, Build>>()
        while (state.phase is Phase.Placing) {
            val build = state.placing(state.turn)!!
            order += state.turn to build
            assertEquals("Place a ${build.title.lowercase()}", state.seenBy(state.turn).ask)
            state = state.places(build, Piles.corner(state.startCorners.first()))
            state = state.plays(state.moves().first())
        }

        assertEquals(listOf(0, 1, 2).map { Seat(it) to Build.SETTLEMENT } + listOf(2, 1, 0).map { Seat(it) to Build.CITY }, order)
        assertTrue(state.seats.all { state.points(it) == 3 && state.left(it, Build.CITY) == 3 && state.left(it, Build.SETTLEMENT) == 4 })
        for (seat in state.seats) assertEquals(state.island.yields(state.built(seat, isCity = true).keys.single()).sorted(), state.hand(seat))
        assertEquals(me, state.turn)
    }

    @Test
    fun theFirstMapIsThatOfItsOwnBook() {
        val island = open.island

        assertEquals(Box.BASE.layout.first.counts, island.counts)
        assertEquals(Box.BASE.layout.first.numbers.values.sorted(), island.numbers.values.sorted())
        assertEquals(Box.BASE.layout.first.harbors.values.map { it?.name.orEmpty() }.sorted(), island.harbors.values.map { it?.name.orEmpty() }.sorted())
        assertEquals(lands[5], island.robber)
    }

    @Test
    fun aCityMakesACommodityOfPasturesForestsAndMountains() {
        val given = lands.filter { it in open.island.numbers }.associate { hex -> open.island.terrain.getValue(hex) to cityAt(lands.indexOf(hex)).copy(dice = listOf(open.island.numbers.getValue(hex), 0)).produced().hand(me) }

        assertEquals(listOf(LUMBER, PAPER), given[Terrain.FOREST])
        assertEquals(listOf(WOOL, CLOTH), given[Terrain.PASTURE])
        assertEquals(listOf(ORE, COIN), given[Terrain.MOUNTAINS])
        assertEquals(listOf(GRAIN, GRAIN), given[Terrain.FIELDS])
        assertEquals("a settlement makes none", listOf(LUMBER), cityAt(3).run { copy(buildings = buildings.mapValues { Building(me) }, dice = listOf(3, 0)).produced().hand(me) })
        assertEquals("nor does the bank without any", listOf(LUMBER), cityAt(3).holding(other, List(12) { PAPER }).copy(dice = listOf(3, 0)).produced().hand(me))
    }

    @Test
    fun aLevelCostsAsManyOfItsCommodityAndTakesACity() {
        val rich = open.wealthy()
        val first = rich.plays(marker(Area.TRADE))
        assertEquals(1, first.level(me, Area.TRADE))
        assertEquals("builds the Market", first.notice!!.text)
        val third = first.plays(marker(Area.TRADE)).plays(marker(Area.TRADE))
        assertEquals("1, 2 and 3", 12 - 6, third.hand(me).count(CLOTH::equals))

        assertFalse(marker(Area.TRADE) in open.holds(me, "coin paper").moves())
        assertEquals(emptyList<Move>(), rich.copy(buildings = mapOf(hills.corners[0] to Building(me))).improving().map { it.move })
    }

    @Test
    fun theFirstAtTheFourthLevelHasTheMetropolisAndTheFirstAtTheFifthKeepsIt() {
        val near = open.around(me, cities = listOf(0, 4)).wealthy().improved(me, Area.TRADE, 3)
        val founding = near.plays(marker(Area.TRADE))
        assertEquals(Founding(Area.TRADE), founding.phase)
        val founded = founding.plays(founding.build(Build.METROPOLIS, 4))
        assertEquals(mapOf(Area.TRADE to hills.corners[4]), founded.realm.metropolises)
        assertEquals("a city each, and 2", 6, founded.points(me))

        val behind = founded.copy(turn = other).holding(other, List(9) { CLOTH }).improved(other, Area.TRADE, 3)
        val level = behind.plays(marker(Area.TRADE, other))
        assertEquals("too late for the fourth", me, level.realm.founder(level, Area.TRADE))
        val taken = level.plays(marker(Area.TRADE, other))
        assertEquals(hills.corners[2], taken.realm.metropolises[Area.TRADE])
        assertEquals(4 to 4, taken.points(me) to taken.points(other))
        assertEquals("safe for good", taken.realm.metropolises, taken.copy(turn = me).plays(marker(Area.TRADE)).realm.metropolises)
    }

    @Test
    fun nobodyGoesPastTheThirdLevelWithoutACityForAMetropolis() {
        val one = open.wealthy().improved(me, Area.TRADE, 3).improved(me, Area.SCIENCE, 3).improved(me, Area.POLITICS, 2).plays(marker(Area.TRADE))

        assertEquals("at once in its only city", hills.corners[0], one.realm.metropolises[Area.TRADE])
        assertFalse(marker(Area.SCIENCE) in one.moves())
        assertTrue(marker(Area.POLITICS) in one.moves())
        assertTrue("its own goes on", marker(Area.TRADE) in one.moves())
        assertTrue(marker(Area.SCIENCE) in one.around(me, cities = listOf(4)).moves())
        assertFalse(marker(Area.TRADE) in one.improved(me, Area.TRADE, 5).moves())
    }

    @Test
    fun theThirdLevelOfEachAreaHasAnAbility() {
        val traders = open.improved(me, Area.TRADE, 3)
        assertEquals(listOf(2, 2, 2), Resource.COMMODITIES.map { traders.ratio(me, it) })
        assertEquals(4 to 4, traders.ratio(me, ORE) to traders.ratio(other, CLOTH))
        assertEquals(4, open.improved(me, Area.TRADE, 2).ratio(me, CLOTH))
        val traded = traders.holds(me, "cloth cloth").plays(Move.Play(Piles.hand(me), listOf(0, 1), Piles.setOut(me), most = 2)).plays(Move.Flip(Piles.stack(PAPER), Piles.stack(PAPER))).plays(Say.bank)
        assertEquals(listOf(PAPER), traded.hand(me))

        // Nobody here has a land with a 12
        val dry = open.improved(me, Area.SCIENCE, 3).rolls(6, 6, 4).last()
        assertEquals(Phase.Mining(mapOf(me to 1), why = "for your aqueduct"), dry.phase)
        assertTrue("any resource, but no commodity", dry.moves().map { (it as Move.Flip).from }.toSet() == Resource.RAW.map(Piles::stack).toSet())
        assertEquals(Phase.Playing, open.improved(me, Area.SCIENCE, 2).rolls(6, 6, 4).last().phase)
        assertTrue(open.improved(me, Area.SCIENCE, 3).rolls(3, 4, 4).last().phase !is Phase.Mining)
    }

    @Test
    fun anOpenGateGivesACardToWhoeverTheRedDieIsLowEnoughFor() {
        val both = open.improved(me, Area.POLITICS, 1).improved(other, Area.POLITICS, 4)
        val top = both.realm.decks.getValue(Area.POLITICS)

        val low = both.copy(turn = other).rolls(6, 2, 5)[1]
        assertEquals("from the roller on", listOf(listOf(top[1]), listOf(top[0]), emptyList()), low.held)
        assertEquals(top.size - 2, low.realm.decks.getValue(Area.POLITICS).size)
        assertEquals("{1} and {0} draw a politics card", low.notice!!.text)
        assertEquals("the red die, not the yellow one", listOf(0, 1, 0), both.rolls(1, 5, 5).last().held.map { it.size })
        assertTrue(both.rolls(6, 6, 5).last().held.all { it.isEmpty() })
        assertTrue("not of science", both.rolls(1, 1, 6).last().held.all { it.isEmpty() })
        assertTrue("each kind looks its own to the others", low.seenBy(me).pile(Piles.held(other))!!.pieces.all { it.toString() == "Politics card" })
    }

    @Test
    fun aWallLetsItsSeatKeepTwoMoreCardsAndIsOnlyForACity() {
        val rich = open.with(hills.corners[4] to me).holds(me, "brick brick brick brick")
        val wall = rich.build(Build.WALL, 0)

        assertFalse(rich.build(Build.WALL, 4) in rich.moves())
        val walled = rich.plays(wall)
        assertEquals(2, walled.hand(me).size)
        assertFalse("one to a city", wall in walled.moves())
        assertEquals(9, walled.own.safe(walled, me))

        val nine = walled.holding(me, List(9) { ORE }).holding(other, List(8) { ORE })
        assertEquals(mapOf(other to 4), (nine.rolls(3, 4, 4).last().phase as Phase.Discarding).owed)
    }

    @Test
    fun thirteenPointsWinOnceItIsTheirTurn() {
        val near = open.points(10, me)
        assertFalse(near.isOver)
        val won = near.ruled { copy(merchant = Merchant(me, hills)) }

        assertEquals("wins with 13 points", won.ending!!.word.text)
        assertFalse(won.copy(turn = other).isOver)
    }
}
