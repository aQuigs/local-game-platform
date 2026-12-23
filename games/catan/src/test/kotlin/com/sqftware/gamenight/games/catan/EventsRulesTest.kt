package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.BRICK
import com.sqftware.gamenight.games.catan.Resource.CLOTH
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.with
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EventsRulesTest {
    /** The beginner map with everyone's first two settlements and roads, nobody holding a card, and the first player to begin a turn. */
    private val open = Catan.start(3, Alone.rules.with(Catan.board, Catan.BEGINNER).with(Catan.events, true), 1).begun()

    private fun CatanState.begun() = copy(turn = me, phase = Phase.Playing, hands = hands.map { emptyList() })

    /** And with a card of its own for each. */
    private val rich = open.holds(me, "ore").holds(other, "wool").holds(third, "brick")

    private fun Scenario.begun() = Catan.start(3, told.with(Catan.events, true), 1).begun()

    /** The mover turns over this [card], and all that comes of it by itself happens. */
    private fun CatanState.turns(card: Print) = copy(events = Events(listOf(card) + events!!.deck), hasRolled = false).plays(start).unfolding.last()

    private fun CatanState.gives(seat: Seat, at: Int = 0, to: PileId = Piles.setOut(seat)) = plays(Move.Play(Piles.hand(seat), listOf(at), to), seat)

    private fun CatanState.took(seat: Seat, card: Resource) = plays(Move.Flip(Piles.stack(card), Piles.hand(seat)), seat).unfolding.last()

    private fun CatanState.robs(seat: Seat, victim: Seat) = plays(Move.Point(victim), seat).unfolding.last()

    /** With so many knights played by each seat. */
    private fun CatanState.armed(vararg each: Int) = copy(knights = each.toList())

    private val CatanState.isSettled get() = phase == Phase.Playing && hasRolled

    @Test
    fun theCardsHaveTheOddsOfTwoDiceAndTheNewYearComesBeforeTheLastFive() {
        for (seed in 1L..20L) {
            val deck = Events.shuffled(Random(seed)).deck
            val cards = deck - Print.NEW_YEAR

            assertEquals(37, deck.size)
            assertEquals(Print.NEW_YEAR, deck[31])
            assertEquals((2..12).associateWith { 6 - abs(7 - it) }, cards.groupingBy { EVENTS.getValue(it).number }.eachCount())
            assertEquals("those with an event", 20, cards.count { !it.name.startsWith("LABOR") })
        }

        assertNotEquals(Events.shuffled(Random(1)), Events.shuffled(Random(2)))
    }

    @Test
    fun aCardIsTurnedOverInPlaceOfTheRollAndTheLandsGoByItsNumber() {
        val eight = open.copy(events = Events(listOf(Print.LABOR_8, Print.LABOR_4))).plays(open.start)
        val dice = open.copy(events = null).rolls(4, 4).last()

        assertFalse(Move.Roll(Piles.dice) in open.moves())
        assertEquals("turns over 8", eight.notice?.text)
        assertEquals(listOf(Print.LABOR_4) to listOf(Print.LABOR_8), eight.events!!.run { deck to turned })
        assertEquals(8, eight.roll)
        assertEquals("no die is rolled", 0, eight.seenBy(me).piles.count { it.kind == PieceKind.DIE })
        assertEquals(dice.hands, eight.unfolding.last().hands)
        assertTrue(eight.unfolding.last().isSettled && open.start !in eight.unfolding.last().moves())
        assertEquals("and may be set aside beforehand", listOf(open.start), Catan.premoves(open, other).flatMap { it.moves })
    }

    @Test
    fun aSevenIsAnyOther() = assertEquals(Phase.Discarding(mapOf(other to 4)), open.holds(other, "wool wool wool wool ore ore ore ore").turns(Print.ROBBER_ATTACKS).phase)

    @Test
    fun withTheNewYearAllAreShuffledAndTheNextIsTurnedOver() {
        val year = open.copy(events = Events(listOf(Print.NEW_YEAR, Print.LABOR_4), turned = listOf(Print.LABOR_8))).plays(open.start)
        val next = Catan.onward(year)!!

        assertEquals(Turned, year.phase)
        assertEquals(36 to 1, next.events!!.run { deck.size to turned.size })
        assertNotEquals(Print.NEW_YEAR, next.events.turned.single())
        assertNotEquals(year.seed, next.seed)
    }

    @Test
    fun inAPlentifulYearEveryoneTakesAResourceBeforeTheLandsGive() {
        val year = open.copy(turn = other).turns(Print.PLENTIFUL_YEAR)

        assertEquals("in turn", listOf(emptyList<Move>(), emptyList()), listOf(me, third).map(year::moves))
        assertEquals("Take any card for the plentiful year", year.seenBy(other).ask)

        val taken = year.took(other, WOOL).took(third, WOOL).took(me, WOOL)
        assertEquals(List(3) { listOf(WOOL) }, taken.hands)
        assertTrue(taken.isSettled)
    }

    @Test
    fun inATournamentAllWhoHavePlayedTheMostKnightsTakeAResource() {
        assertEquals(setOf(me, third), open.armed(2, 1, 2).turns(Print.TOURNAMENT).phase.due)
        assertTrue("nobody has any", open.turns(Print.TOURNAMENT).isSettled)
    }

    @Test
    fun aConflictLetsWhoeverHasTheLargestArmyOrAloneTheMostKnightsRobAnyone() {
        val won = rich.armed(3, 3, 0).copy(largest = other).turns(Print.CONFLICT)

        assertEquals(setOf(other), won.phase.due)
        assertEquals(setOf(Move.Point(me), Move.Point(third)), won.moves(other).toSet())
        assertEquals(emptyList<Move>(), won.moves(me))
        assertEquals(listOf(true, false), listOf(other, third).map { BRICK in won.robs(other, third).hand(it) })

        assertEquals(setOf(third), rich.armed(1, 0, 2).turns(Print.CONFLICT).phase.due)
        assertTrue("a tie", rich.armed(2, 0, 2).turns(Print.CONFLICT).isSettled)
        assertTrue("only one to rob", WOOL in open.holds(other, "wool").armed(1, 0, 0).turns(Print.CONFLICT).hand(me))
    }

    @Test
    fun aTradeAdvantageDoesSoForTheLongestRoadOrTheMostRoads() {
        val road = open.openSides(third, Build.ROAD).first()

        assertTrue("all have two", rich.turns(Print.TRADE_ADVANTAGE).isSettled)
        assertEquals(setOf(third), rich.laying(Build.ROAD, listOf(road), third).turns(Print.TRADE_ADVANTAGE).phase.due)
        assertTrue("a ship is no road", rich.copy(routes = rich.routes + (road to Laid(third, Build.SHIP))).turns(Print.TRADE_ADVANTAGE).isSettled)
        assertEquals(setOf(me), rich.laying(Build.ROAD, listOf(road), third).copy(longest = me).turns(Print.TRADE_ADVANTAGE).phase.due)
    }

    @Test
    fun calmSeasPayWhoeverHasBuiltAtTheMostHarbors() {
        val coast = open.island.harbors.keys.map { it.ends.first() }

        assertEquals(setOf(me, other), open.bare.with(coast[0] to me, coast[2] to me, coast[4] to other, coast[6] to other, coast[8] to third).turns(Print.CALM_SEAS_9).phase.due)
        assertTrue(open.bare.turns(Print.CALM_SEAS_12).isSettled)
    }

    @Test
    fun goodNeighborsAllGiveACardToTheirLeftAtOnce() {
        val giving = open.holds(me, "ore wool").holds(third, "brick").turns(Print.GOOD_NEIGHBORS)

        assertEquals(setOf(me, third), giving.phase.due)

        val one = giving.gives(me)
        fun shown(viewer: Seat) = one.seenBy(viewer).piles.single { it.id == Piles.setOut(me) }.pieces
        assertEquals("nobody else sees it", listOf(1 to null, 1 to null), listOf(other, third).map { viewer -> shown(viewer).run { size to single() } })
        assertEquals(WOOL.card, shown(me).single())

        val both = one.gives(third)
        assertEquals(Given, both.phase)
        val passed = Catan.onward(both)!!
        assertEquals(listOf(cards("brick ore"), listOf(WOOL), emptyList()), passed.hands)
        assertEquals(emptyList<Resource>(), passed.setOut.flatten())
        assertTrue(passed.unfolding.last().isSettled)
    }

    @Test
    fun whoeverHasTheMostPointsGivesACardToSomeoneWithFewer() {
        val rich = open.holds(me, "ore wool").holds(other, "brick").holds(third, "grain")
        val giving = rich.copy(largest = me).turns(Print.NEIGHBORLY_ASSISTANCE_10)

        assertEquals(setOf(me), giving.phase.due)
        assertEquals(setOf(Piles.hand(other), Piles.hand(third)), giving.moves(me).map { (it as Move.Play).to }.toSet())
        assertEquals(cards("ore grain"), giving.gives(me, at = 1, to = Piles.hand(third)).hand(third))

        assertEquals("each of two", setOf(me, other), rich.copy(largest = me, longest = other).turns(Print.NEIGHBORLY_ASSISTANCE_11).phase.due)
        assertTrue("all are level that anyone can see", rich.with(Print.CHAPEL).turns(Print.NEIGHBORLY_ASSISTANCE_10).isSettled)
        assertTrue("nothing to give", open.copy(largest = me).turns(Print.NEIGHBORLY_ASSISTANCE_10).isSettled)
    }

    @Test
    fun theRobberFleesToTheDesertOrBesideTheBoard() {
        val desert = open.island.deserts.single()
        val fled = open.copy(robber = lands[9]).holds(other, "wool").turns(Print.ROBBER_FLEES)

        assertEquals(desert, fled.robber)
        assertFalse("and robs nobody", WOOL in fled.hand(me))

        val fishing = Scenario.FISHERMEN.begun()
        assertNull(fishing.copy(robber = fishing.island.land.first()).turns(Print.ROBBER_FLEES).robber)
        val river = Scenario.RIVERS.begun()
        assertNull("a swamp is no desert", river.turns(Print.ROBBER_FLEES).robber)
        assertTrue("there is none", Scenario.ATTACK.begun().turns(Print.ROBBER_FLEES).isSettled)
    }

    @Test
    fun anEpidemicHasACityGiveNoMoreThanASettlement() {
        val city = open.copy(buildings = open.buildings.mapValues { (_, it) -> it.copy(isCity = true) })
        val town = open.turns(Print.LABOR_8)

        assertNotEquals(town.hands, city.turns(Print.LABOR_8).hands)
        assertEquals(town.hands, city.turns(Print.EPIDEMIC_8).hands)
    }

    /** With a road of the first player's damaged, where it has two that meet. */
    private val quake = open.laying(Build.ROAD, open.openSides(me, Build.ROAD).take(1)).turns(Print.EARTHQUAKE).run {
        seats.fold(this) { state, seat -> state.plays(state.moves(seat).first(), seat) }.unfolding.last()
    }

    @Test
    fun inAnEarthquakeEveryoneChoosesARoadOfTheirsAndHasNoMoreThanOneDamaged() {
        val quaking = open.turns(Print.EARTHQUAKE)

        assertEquals(setOf(me, other, third), quaking.phase.due)
        assertEquals(open.sidesOf(me, Build.ROAD).map { Piles.side(it).touched }.toSet(), quaking.moves(me).toSet())
        assertTrue(quake.isSettled && quake.seats.all { quake.damaged(it) != null })
        assertTrue(quake.turns(Print.EARTHQUAKE).isSettled)
        assertEquals("it still counts", 3, quake.sidesOf(me, Build.ROAD).size)
        assertTrue(quake.seenBy(me).piles.single { it.id == Piles.side(quake.damaged(me)!!) }.pieces.single().let { it as Token }.name.startsWith("Damaged"))
    }

    @Test
    fun nobodyBuildsARoadUntilTheirDamagedOneIsRepairedForAsMuch() {
        val broken = quake.damaged(me)!!
        val repair = repair(broken)
        val rich = quake.holds(me, "brick lumber wool grain")

        assertEquals(emptyList<Side>(), rich.openSides(me, Build.ROAD))
        assertFalse("not for nothing", repair in quake.moves())

        val whole = rich.plays(repair)
        assertNull(whole.damaged(me))
        assertEquals(cards("wool grain"), whole.hand(me))
        assertTrue(whole.openSides(me, Build.ROAD).isNotEmpty())
    }

    @Test
    fun nobodySettlesWhereOnlyADamagedRoadLeads() {
        val (one, two) = lands[9].sides
        val corner = one.ends.intersect(two.ends).single()
        val broken = open.bare.copy(routes = mapOf(one to Laid(me, Build.ROAD, isDamaged = true)))

        assertFalse(corner in broken.settlementCorners(me))
        assertTrue(corner in broken.copy(routes = broken.routes + (two to Laid(me, Build.ROAD))).settlementCorners(me))
    }

    @Test
    fun aRoadBuildingCardRepairsOneOfItsTwoRoads() {
        val free = quake.holding(me, emptyList()).playing(Print.ROAD_BUILDING)

        assertEquals(listOf(repair(quake.damaged(me)!!), Say.done), free.moves())

        val one = free.plays(free.moves().first())
        assertEquals(Phase.RoadBuilding(1), one.phase)
        assertEquals(Phase.Playing, one.plays(one.moves().first()).phase)
    }

    @Test
    fun withCitiesAndKnightsTheRedDieAndTheEventDieStillRoll() {
        val realm = Catan.start(3, CitiesKnights.rules.with(Catan.board, Catan.BEGINNER).with(Catan.events, true), 1).begun().landed()
        val turned = realm.turns(Print.LABOR_4)
        val dice = turned.seenBy(me).piles.single { it.id == Piles.dice }.pieces.map { it.toString() }

        assertEquals("not the yellow one", 2, dice.size)
        assertEquals(4, turned.roll)
        assertEquals("the knights that are active", setOf(other), realm.knight(0, other, rank = 2).knight(2, me, rank = 3, isActive = false).turns(Print.TOURNAMENT).phase.due)

        val pasture = lands.first { realm.island.terrain[it] == Terrain.PASTURE }
        val city = realm.copy(buildings = mapOf(pasture.corners[0] to Building(me, isCity = true)), island = realm.island.copy(numbers = mapOf(pasture to 8)))
        assertEquals(listOf(WOOL, CLOTH), city.turns(Print.LABOR_8).hand(me))
        assertEquals("no goods", listOf(WOOL), city.turns(Print.EPIDEMIC_8).hand(me))

        val brewed = turned.copy(phase = Phase.Playing, hasRolled = false).playing(Print.ALCHEMIST).plays(Move.Say("6")).plays(Move.Say("5"))
        assertEquals("the Alchemist takes the place of a card", 11 to turned.events, brewed.run { roll to events!!.copy(open = Print.LABOR_4) })
        assertEquals("rolls 11" to true, brewed.run { notice!!.text to hasRolled })
    }

    @Test
    fun theDiplomatLeavesTheMoversRoadsWhileOneIsDamagedAsNoneCouldBePutBack() {
        val realm = Catan.start(3, CitiesKnights.rules.with(Catan.board, Catan.BEGINNER), 1).begun().copy(hasRolled = true)
        val hex = lands[9]
        fun touch(at: Int) = Piles.side(hex.sides[at]).touched
        fun roads(isDamaged: Boolean) = realm.bare.copy(routes = mapOf(hex.sides[0] to Laid(me, Build.ROAD), hex.sides[2] to Laid(me, Build.ROAD, isDamaged), hex.sides[4] to Laid(other, Build.ROAD, isDamaged)))

        assertEquals(listOf(0, 2, 4).map(::touch).toSet(), roads(isDamaged = false).playing(Print.DIPLOMAT).moves().toSet())
        assertEquals(listOf(touch(4)), roads(isDamaged = true).playing(Print.DIPLOMAT).moves())
    }

    @Test
    fun whatElseGoesByDiceStillDoes() {
        val fleet = Catan.start(3, Seafarers.rules.with(Seafarers.scenario, Scenario.PIRATES.number).with(Catan.events, true), 1).begun()
        val sailed = fleet.copy(events = Events(listOf(Print.LABOR_4))).plays(fleet.start)

        assertEquals(4 to 2, sailed.run { roll to dice.size })

        val raid = Scenario.ATTACK.begun()
        val landing = raid.turns(Print.LABOR_4).copy(phase = Landing()).unfolding
        assertTrue("barbarians land by the dice and not the card", landing.last().isSettled && landing.any { it.phase is Landing && it.dice.size == 2 })
        assertEquals(4, landing.last().roll)
    }

    @Test
    fun aNumberThatNoLandHasTurnsOverAnother() {
        val trade = Scenario.WAGONS.begun()
        val next = trade.copy(events = Events(listOf(Print.CALM_SEAS_12, Print.LABOR_4)), hasRolled = false).plays(trade.start).unfolding.last()

        assertEquals(listOf(Print.CALM_SEAS_12, Print.LABOR_4), next.events!!.turned)
    }

    @Test
    fun aDamagedRoadTakesAWagonAsLongAsNoRoad() {
        val trade = Scenario.WAGONS.begun()
        val side = lands[9].sides[0]
        val clear = trade.copy(own = trade.wagoning.copy(barbarians = emptySet()))

        assertEquals(1, clear.laying(Build.ROAD, listOf(side)).step(side).points)
        assertEquals(2, clear.copy(routes = mapOf(side to Laid(me, Build.ROAD, isDamaged = true))).step(side).points)
    }

    @Test
    fun aBridgeIsStillBuiltFromAnIntactRoad() {
        val river = Scenario.RIVERS.begun().copy(hasRolled = true)
        val bank = river.own.crossings.first()
        val roads = bank.ends.map { end -> river.island.sidesAt(end).first { it != bank && it !in river.own.crossings } }
        val broken = river.copy(routes = mapOf(roads[0] to Laid(me, Build.ROAD, isDamaged = true)))

        assertFalse(bank in broken.openSides(me, Build.BRIDGE))
        assertTrue(bank in broken.copy(routes = broken.routes + (roads[1] to Laid(me, Build.ROAD))).openSides(me, Build.BRIDGE))
        assertEquals("and never falls", setOf(Piles.side(roads[1]).touched), river.copy(routes = mapOf(roads[1] to Laid(me, Build.ROAD), bank to Laid(me, Build.ROAD))).turns(Print.EARTHQUAKE).moves(me).toSet())
    }
}
