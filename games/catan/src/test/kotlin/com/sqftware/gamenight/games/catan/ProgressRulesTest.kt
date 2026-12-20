package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.BRICK
import com.sqftware.gamenight.games.catan.Resource.CLOTH
import com.sqftware.gamenight.games.catan.Resource.COIN
import com.sqftware.gamenight.games.catan.Resource.GRAIN
import com.sqftware.gamenight.games.catan.Resource.ORE
import com.sqftware.gamenight.games.catan.Resource.PAPER
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.with
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressRulesTest {
    /** The mover has a city and roads to the next three corners, and the next has one across from it with a road to either side. */
    private val open = realm().around(me, cities = listOf(0), roads = listOf(0, 1)).around(other, cities = listOf(4), roads = listOf(3, 4)).landed()

    private fun hand(cards: String) = open.holds(me, cards)

    private fun takes(at: Int) = Move.Play(Piles.offered, listOf(at), Piles.hand(me))

    private fun CatanState.gives(from: Seat, vararg at: Int, most: Int? = null) = Move.Play(Piles.hand(from), at.toList(), Piles.hand(turn), most = most)

    private fun named(kind: Resource) = Piles.stack(kind).touched

    @Test
    fun thereAreAsManyOfEachAsInTheBox() {
        assertEquals(listOf(18, 18, 18), Area.entries.map { it.cards.size })
        assertEquals(25, Area.entries.flatMap { it.cards }.distinct().size)
        val decks = realm().realm.decks
        assertEquals(Area.entries.associateWith { it.cards.sorted() }, decks.mapValues { it.value.sorted() })
    }

    @Test
    fun anyNumberArePlayedInATurnAfterTheRollAndGoUnderTheirStack() {
        val two = open.copy(held = open.held.with(me, listOf(Print.WARLORD, Print.CRANE))).knight(1, me, isActive = false)

        assertEquals(emptyList<Move>(), two.copy(hasRolled = false).moves().filterIsInstance<Move.Play>())
        val first = two.plays(two.card)
        assertEquals(listOf(Print.CRANE), first.heldBy(me))
        assertEquals(Print.WARLORD, first.realm.decks.getValue(Area.POLITICS).last())
        assertEquals("plays Warlord", first.notice!!.text)
        assertTrue(first.plays(first.card).heldBy(me).isEmpty())
    }

    @Test
    fun printerAndConstitutionLieOpenAsSoonAsTheyAreDrawn() {
        for ((card, area) in listOf(Print.PRINTER to Area.SCIENCE, Print.CONSTITUTION to Area.POLITICS)) {
            val drawn = open.ruled { copy(decks = decks + (area to listOf(card))) }.drawing(other, area)

            assertEquals(3, drawn.publicPoints(other))
            assertTrue(drawn.heldBy(other).isEmpty())
            assertEquals("nothing left to draw", drawn, drawn.drawing(me, area))
        }
    }

    @Test
    fun theAlchemistSetsTheNumbersBeforeTheRoll() {
        assertFalse(open.isPlayable(Print.ALCHEMIST))
        val brewing = open.copy(hasRolled = false).playing(Print.ALCHEMIST)
        assertEquals("Set the yellow die", brewing.seenBy(me).ask)
        val set = brewing.plays(Move.Say("3")).plays(Move.Say("5"))

        assertEquals(listOf(3, 5), set.dice.take(2))
        assertTrue(set.dice.size == 3 && set.dice[2] in 1..6)
        assertEquals(Phase.Rolled to true, set.phase to set.hasRolled)
        assertEquals("rolls 8", set.notice!!.text)
    }

    @Test
    fun aCraneTakesOneCardOffTheNextImprovement() {
        val built = open.playing(Print.CRANE).plays(marker(Area.TRADE))
        assertEquals("free", 1 to 0, built.level(me, Area.TRADE) to built.realm.cranes)
        assertFalse("not the one after", marker(Area.TRADE) in built.holds(me, "cloth").moves())
        assertTrue(marker(Area.TRADE) in built.playing(Print.CRANE).holds(me, "cloth").moves())
        assertEquals(0, open.playing(Print.CRANE).plays(endTurn).realm.cranes)
        assertFalse(open.copy(buildings = emptyMap()).isPlayable(Print.CRANE))
    }

    @Test
    fun theEngineerBuildsAWallForFree() {
        val one = open.playing(Print.ENGINEER)
        assertEquals("at once where there is one city", setOf(hills.corners[0]), one.realm.walls)
        assertFalse(one.isPlayable(Print.ENGINEER))

        val choosing = open.around(me, cities = listOf(2)).playing(Print.ENGINEER)
        val walled = choosing.plays(choosing.build(Build.WALL, 2))
        assertEquals(setOf(hills.corners[2]) to Phase.Playing, walled.realm.walls to walled.phase)
    }

    @Test
    fun theInventorSwapsTwoNumbersButNoneOfTheBestOrTheWorst() {
        val swapping = open.playing(Print.INVENTOR)
        val offered = swapping.moves().filterIsInstance<Move.Swap>()
        val fixed = lands.filter { open.island.numbers[it] in setOf(2, 6, 8, 12) }.map(Piles::number)

        assertTrue(offered.none { it.from in fixed || it.with in fixed })
        val swapped = swapping.plays(Move.Swap(Piles.number(lands[2]), 0, Piles.number(lands[3]), 0))
        assertEquals(3 to 5, swapped.island.numbers[lands[2]] to swapped.island.numbers[lands[3]])
        assertEquals("swaps the 5 and the 3", swapped.notice!!.text)
    }

    @Test
    fun irrigationAndMiningPayForEachLandOfTheirKind() {
        val fields = lands.filter { open.island.terrain[it] == Terrain.FIELDS }
        val farms = open.copy(buildings = mapOf(fields[0].corners[0] to Building(me), fields[0].corners[2] to Building(me, isCity = true), fields[1].corners[0] to Building(me)))
        val count = fields.count { me in farms.builtBy(it) }

        assertEquals(List(2 * count) { GRAIN }, farms.playing(Print.IRRIGATION).hand(me))
        assertEquals("what the bank has", listOf(GRAIN), farms.holding(other, List(18) { GRAIN }).playing(Print.IRRIGATION).hand(me))
        assertFalse(farms.copy(buildings = emptyMap()).isPlayable(Print.IRRIGATION))
        assertEquals("mountains beside the city", 2 * lands.count { open.island.terrain[it] == Terrain.MOUNTAINS && me in open.builtBy(it) }, open.with(Print.MINING).run { if (card in moves()) plays(card).hand(me).size else 0 })
    }

    @Test
    fun medicineMakesACityForLess() {
        val town = open.with(hills.corners[2] to me)
        assertFalse(town.holds(me, "ore grain").isPlayable(Print.MEDICINE))
        val healed = town.holds(me, "ore ore grain wool").playing(Print.MEDICINE)

        assertEquals(true, healed.buildings[hills.corners[2]]?.isCity)
        assertEquals(listOf(WOOL), healed.hand(me))
    }

    @Test
    fun roadBuildingBuildsTwoRoads() {
        val building = open.playing(Print.ROADS)
        val built = building.plays(building.moves().first()).run { plays(moves().first()) }

        assertEquals(open.routes.size + 2, built.routes.size)
        assertEquals(Phase.Playing, built.phase)
        assertEquals("shown while it is played", "Road Building", building.seenBy(other).pile(Piles.played(me))!!.pieces.single().toString())
        assertTrue("until its turn is over", built.plays(endTurn).seenBy(other).pile(Piles.played(me))!!.pieces.isEmpty())
    }

    @Test
    fun aSmithPromotesUpToTwoKnights() {
        val two = open.knight(1, me).knight(2, me, rank = 2)
        val first = two.playing(Print.SMITH)
        assertFalse("no fortress", first.moves().filterIsInstance<Move.Play>().any { it.to == corner(2) })
        val one = first.plays(first.build(Build.STRONG_KNIGHT, 1))
        assertEquals("the other needs one", Phase.Playing, one.phase)

        val strong = two.improved(me, Area.POLITICS, 3).playing(Print.SMITH).run { plays(build(Build.STRONG_KNIGHT, 1)) }
        assertEquals(Smithing(1), strong.phase)
        assertEquals(3, strong.run { plays(build(Build.MIGHTY_KNIGHT, 2)) }.knightAt(2)?.rank)
        assertEquals(Phase.Playing, strong.plays(Say.done).phase)
        assertFalse(open.isPlayable(Print.SMITH))
    }

    @Test
    fun theBishopRobsEveryoneTheRobberComesTo() {
        val rich = open.around(third, cities = listOf(2)).holds(other, "ore ore").holds(third, "wool")
        val moving = rich.playing(Print.BISHOP)
        val robbed = moving.plays(moving.moves().first { (it as Move.Play).to == Piles.number(hills) })

        assertEquals(hills, robbed.robber)
        assertEquals(cards("ore wool"), robbed.hand(me))
        assertEquals("moves the robber and takes a card from {2} and {1}", robbed.notice!!.text)
        assertEquals(Phase.Playing, robbed.phase)
    }

    @Test
    fun aDeserterCostsAnotherAKnightAndMayGiveTheMoverOneAsStrong() {
        assertFalse(open.isPlayable(Print.DESERTER))
        val one = open.knight(3, other, rank = 3).playing(Print.DESERTER)
        assertEquals(Knight(me, rank = 3, isActive = true), (one.phase as Posting).knight)
        val placed = one.plays(Move.Play(Piles.placing(me), listOf(0), corner(1)))
        assertEquals(Knight(me, rank = 3, isActive = true), placed.knightAt(1))
        assertTrue("it can act at once", placed.marching().isNotEmpty())
        assertTrue(one.plays(Say.done).realm.knights.isEmpty())

        val more = open.knight(3, other).knight(5, other, rank = 2, isActive = false).playing(Print.DESERTER)
        assertEquals(setOf(other), more.phase.due)
        val chosen = more.plays(touched(5), other)
        assertEquals(Knight(me, rank = 2), (chosen.phase as Posting).knight)
        assertEquals(setOf(hills.corners[3]), chosen.realm.knights.keys)

        val two = open.around(third, roads = listOf(5)).knight(3, other).knight(5, third).playing(Print.DESERTER)
        assertEquals(setOf<Move>(Move.Point(other), Move.Point(third)), two.moves().toSet())
        assertNull(two.plays(Move.Point(third)).knightAt(5))
        assertEquals("a basic one for one it has no more of", 1, (open.knight(1, me, rank = 3).knight(2, me, rank = 3).knight(3, other, rank = 3).around(me, roads = listOf(2)).run { copy(routes = routes + (island.sidesAt(hills.corners[2]).single { it !in hills.sides } to Laid(me, Build.ROAD))) }.playing(Print.DESERTER).phase as Posting).knight.rank)
    }

    @Test
    fun theDiplomatTakesUpAnOpenRoadAndItsOwnGoesElsewhere() {
        fun road(at: Int) = Piles.side(hills.sides[at]).touched
        val choosing = open.playing(Print.DIPLOMAT)
        assertEquals("not those between a city and more roads", setOf<Move>(road(1), road(3), road(4)), choosing.moves().toSet())
        assertEquals("nor any before a knight", setOf<Move>(road(3), road(4)), open.knight(2, me).playing(Print.DIPLOMAT).moves().toSet())
        assertEquals("another's does not close it", setOf<Move>(road(1), road(3), road(4)), open.knight(2, other).playing(Print.DIPLOMAT).moves().toSet())

        val theirs = choosing.plays(road(3))
        assertEquals(Phase.Playing to 1, theirs.phase to theirs.routes.count { it.value.seat == other })

        val mine = choosing.plays(road(1))
        assertEquals(Relaying, mine.phase)
        val spur = open.island.sidesAt(hills.corners[1]).single { it !in hills.sides }
        val laid = mine.plays(mine.build(Build.ROAD, Piles.side(spur)))
        assertEquals(setOf(hills.sides[0], spur), laid.routes.filterValues { it.seat == me }.keys)
        assertEquals(1, mine.plays(Say.done).routes.count { it.value.seat == me })

        // Around and back to where it began, either end of the ring at the city is open
        val ring = open.copy(routes = emptyMap()).around(me, roads = (0..5).toList()).copy(buildings = mapOf(hills.corners[0] to Building(me)))
        assertEquals(setOf<Move>(road(0), road(5)), ring.playing(Print.DIPLOMAT).moves().toSet())
        assertEquals(6, ring.copy(buildings = emptyMap()).playing(Print.DIPLOMAT).moves().size)
    }

    @Test
    fun intrigueDrivesAKnightOffTheMoversRoads() {
        assertFalse("not on a road of the mover's", open.knight(3, other).isPlayable(Print.INTRIGUE))
        val gone = open.knight(2, other, rank = 3).playing(Print.INTRIGUE)
        assertTrue("with no road there it has nowhere to go", gone.realm.knights.isEmpty())

        val met = open.around(me, roads = listOf(2)).knight(3, other, rank = 2).playing(Print.INTRIGUE)
        assertEquals("not past the city", emptyMap<Corner, Knight>() to Phase.Playing, met.realm.knights.filterKeys { it !in hills.corners } to met.phase)
    }

    @Test
    fun theSaboteurHalvesTheCardsOfWhoeverIsNotBehind() {
        val even = open.around(third, cities = emptyList()).holding(other, List(5) { ORE }).holding(third, List(9) { ORE }).playing(Print.SABOTEUR)
        assertEquals("not those with fewer points", mapOf(other to 2), (even.phase as Phase.Discarding).owed)
        val done = even.plays(Move.Play(Piles.hand(other), listOf(0, 1), Piles.setOut(other), most = 2), other)
        val after = CitiesKnights.onward(done)!!
        assertEquals("nobody robs anyone", Phase.Playing to 3, after.phase to after.hand(other).size)
        assertFalse(open.points(1, me).holding(other, List(5) { ORE }).isPlayable(Print.SABOTEUR))
    }

    @Test
    fun aSpySeesWhatAnotherHoldsAndMayTakeOne() {
        val held = open.copy(held = open.held.with(other, listOf(Print.WEDDING, Print.SPY)))
        val spying = held.copy(held = held.held.with(me, listOf(Print.SPY))).run { plays(card) }

        assertEquals(listOf("Wedding", "Spy"), spying.seenBy(me).pile(Piles.offered)!!.pieces.map { "$it" })
        assertEquals("nobody else does", listOf("Politics card", "Politics card"), spying.seenBy(third).pile(Piles.held(other))!!.pieces.map { "$it" })
        val taken = spying.plays(Move.Play(Piles.offered, listOf(1), Piles.held(me)))
        assertEquals(listOf(Print.SPY) to listOf(Print.WEDDING), taken.heldBy(me) to taken.heldBy(other))
        assertTrue("played at once", taken.card in taken.moves())
        assertEquals(2, spying.plays(Say.no).heldBy(other).size)
    }

    @Test
    fun aWarlordActivatesEveryKnightButThoseCannotActYet() {
        val war = open.knight(1, me, isActive = false).knight(2, me).knight(3, other, isActive = false).playing(Print.WARLORD)

        assertEquals(2 to 0, war.strength(me) to war.strength(other))
        assertEquals("only the one that was active", setOf(hills.corners[2]), war.marching().keys)
    }

    @Test
    fun thoseAheadGiveTwoCardsForAWedding() {
        val feast = open.points(1, other).points(2, third).around(third, cities = listOf(2)).holds(other, "ore").holds(third, "wool wool coin").playing(Print.WEDDING)
        assertEquals("all it has at once", listOf(ORE), feast.hand(me))
        assertEquals(Giving(mapOf(third to 2)), feast.phase)
        val given = feast.plays(feast.gives(third, 0, 2, most = 2), third)
        assertEquals(cards("ore wool coin") to Phase.Playing, given.hand(me) to given.phase)
        assertFalse("not those with as many", open.holds(other, "ore").isPlayable(Print.WEDDING))
    }

    @Test
    fun aCommercialHarborTradesAResourceForACommodity() {
        val harbor = hand("brick grain").holds(other, "cloth coin ore").holds(third, "ore").playing(Print.COMMERCIAL_HARBOR)
        val none = harbor.plays(Move.Play(Piles.hand(me), listOf(0), Piles.hand(third)))
        assertEquals("it comes back", cards("brick grain"), none.hand(me))
        assertEquals("has no commodity to give", none.notice!!.text)
        assertTrue(none.moves().none { it is Move.Play && it.to == Piles.hand(third) })

        val asked = none.plays(Move.Play(Piles.hand(me), listOf(0), Piles.hand(other)))
        assertEquals("only a commodity", 2, asked.moves(other).size)
        val done = asked.plays(asked.gives(other, 2), other)
        assertEquals(cards("grain coin") to cards("cloth brick ore"), done.hand(me) to done.hand(other))
        assertEquals("nobody is left", Phase.Playing, done.phase)
        assertEquals(Phase.Playing, harbor.plays(Say.done).phase)
        assertTrue("though all it could give is set out", open.copy(setOut = listOf(listOf(BRICK), emptyList(), emptyList())).holds(other, "ore").isPlayable(Print.COMMERCIAL_HARBOR))
    }

    @Test
    fun aMasterMerchantTakesTwoCardsOfSomeoneAhead() {
        val ahead = open.points(1, other).holds(other, "ore wool cloth")
        val picking = ahead.playing(Print.MASTER_MERCHANT)

        assertTrue(picking.seenBy(me).pile(Piles.offered)!!.pieces.none { it == null })
        assertTrue(picking.seenBy(third).pile(Piles.hand(other))!!.pieces.all { it == null })
        val second = picking.plays(takes(0))
        assertEquals("Take another card from {1}", second.seenBy(me).ask)
        val taken = second.plays(takes(1))
        assertEquals(cards("wool cloth") to listOf(ORE), taken.hand(me) to taken.hand(other))
        assertEquals("takes 2 cards from {1}", taken.notice!!.text)
        assertEquals("all there is", "takes a card from {1}", ahead.holds(other, "ore").playing(Print.MASTER_MERCHANT).notice!!.text)
        assertFalse(open.holds(other, "ore").isPlayable(Print.MASTER_MERCHANT))
    }

    @Test
    fun theMerchantTradesWhatItsLandYieldsAndIsWorthAPoint() {
        val placing = open.playing(Print.MERCHANT)
        val placed = placing.plays(placing.build(Build.MERCHANT, Piles.number(hills)))

        assertEquals(3, placed.points(me))
        assertEquals(2 to 4, placed.ratio(me, BRICK) to placed.ratio(other, BRICK))
        val taken = placed.copy(turn = other).playing(Print.MERCHANT).run { plays(build(Build.MERCHANT, Piles.number(hills))) }
        assertEquals(2 to 3, taken.points(me) to taken.points(other))
        assertTrue("only by a building of its own", placing.moves().size == hills.corners[0].hexes.size)
    }

    @Test
    fun aMerchantFleetTradesOneKindForTheTurn() {
        val fleet = open.playing(Print.MERCHANT_FLEET).plays(named(COIN))
        assertEquals(2 to 4, fleet.ratio(me, COIN) to fleet.ratio(me, CLOTH))
        assertEquals(4, fleet.plays(endTurn).ratio(me, COIN))
    }

    @Test
    fun monopoliesTakeTwoOfAResourceOrOneOfACommodity() {
        val rich = open.holds(other, "ore ore ore paper paper").holds(third, "ore")
        val ore = rich.playing(Print.RESOURCE_MONOPOLY)
        assertEquals(Resource.RAW.map(::named), ore.moves())
        assertEquals(List(3) { ORE }, ore.plays(named(ORE)).hand(me))
        val paper = rich.playing(Print.TRADE_MONOPOLY)
        assertEquals(Resource.COMMODITIES.map(::named), paper.moves())
        assertEquals(listOf(PAPER), paper.plays(named(PAPER)).hand(me))
    }

    @Test
    fun aPairedPlayerPlaysCardsAndActsButHasNoAlchemist() {
        val part = realm(5).around(me, cities = listOf(0), roads = listOf(0, 1)).knight(1, me).copy(partIn = Seat(2)).landed()

        assertTrue(part.marching().isNotEmpty())
        assertTrue(part.isPlayable(Print.INVENTOR))
        assertFalse(part.isPlayable(Print.ALCHEMIST))
        assertTrue("who keeps a fifth card until then", part.copy(turn = Seat(2), partIn = null, held = List(5) { List(5) { Print.SPY } }).returning(setOf(Seat(0), Seat(2), Seat(3))).phase.due == setOf(Seat(3)))
    }
}
