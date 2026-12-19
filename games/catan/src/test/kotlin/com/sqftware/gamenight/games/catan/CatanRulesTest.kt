package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.BRICK
import com.sqftware.gamenight.games.catan.Resource.GRAIN
import com.sqftware.gamenight.games.catan.Resource.LUMBER
import com.sqftware.gamenight.games.catan.Resource.ORE
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Offer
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatanRulesTest {
    private val red = Seat(0)
    private val blue = Seat(1)
    private val white = Seat(2)
    private val orange = Seat(3)

    /** The beginner map with every color's first two settlements and roads, and red to move with nobody holding a card. */
    private val beginner = Catan.start(4, Rules.DEFAULT.with(Catan.board, Catan.BEGINNER), 1)
    private val playing = beginner.copy(turn = red, phase = Phase.Playing, hands = List(4) { emptyList() })
    private val rolled = playing.copy(hasRolled = true)

    /** A random island with nothing on it yet, blue to move. */
    private val bare = Catan.start(4, Rules.DEFAULT, 1).copy(turn = blue, phase = Phase.Playing, hasRolled = true)

    private fun cards(text: String) = text.split(' ').map { Resource.valueOf(it.uppercase()) }.sorted()

    private fun CatanState.holds(seat: Seat, text: String) = holding(seat, cards(text))

    private fun holding(seat: Seat, vararg prints: Print) = List(4) { if (it == seat.index) prints.toList() else emptyList() }

    /** Where these hexes of the island meet, each by its place in reading order. */
    private fun corner(vararg hexes: Int) = hexes.map { land[it].corners.toSet() }.reduce(Set<Corner>::intersect).single()

    private fun side(one: Int, other: Int) = Side(land[one].corners.toSet() intersect land[other].corners.toSet())

    private fun trail(vararg corners: Pair<Int, Int>) = corners.map { (x, y) -> Corner(x, y) }.zipWithNext { one, other -> Side(setOf(one, other)) }.onEach { assertTrue("$it", it in allSides) }

    private fun CatanState.build(seat: Seat, build: Build, at: Corner) = Move.Play(if (placing(seat) == null) Piles.supply(seat) else Piles.placing(seat), listOf(if (placing(seat) == null) SUPPLIED.indexOf(build) else 0), Piles.corner(at))

    private fun road(seat: Seat, at: Side) = Move.Play(Piles.supply(seat), listOf(Build.ROAD.ordinal), Piles.side(at))

    /** What a seat's screen has picked up already, so that a touch on the board puts it down. */
    private fun CatanState.picked(seat: Seat) = Offer(Catan.view(this, seat), Catan.legalMoves(this, seat)).pick?.from

    private fun card(seat: Seat, at: Int = 0) = Move.Play(Piles.held(seat), listOf(at), Piles.played(seat))

    private fun CatanState.rolling(one: Int, other: Int) = Catan.settled(copy(dice = listOf(one, other), phase = Phase.Rolled, hasRolled = true))

    private fun CatanState.robbing(to: Hex) = Catan.play(this, turn, Move.Play(Piles.number(robber), listOf(if (robber in island.numbers) 1 else 0), Piles.number(to)))

    private fun CatanState.setOut(seat: Seat, vararg positions: Int) = Catan.play(this, seat, Move.Play(Piles.hand(seat), positions.toList(), Piles.setOut(seat), most = hand(seat).size))

    /** All that each seat is sent of this. */
    private fun CatanState.match() = Match.start(object : Game<CatanState> by Catan { override fun start(players: Int, rules: Rules, seed: Long) = this@match }, seats.size, Rules.DEFAULT, seed = 1)

    private fun CatanState.asking(resource: Resource) = Catan.play(this, turn, Move.Flip(Piles.stack(resource), Piles.stack(resource)))

    @Test
    fun theIslandHasItsCornersSidesAndHarborsOnTheCoast() {
        val coast = allSides.filter { side -> land.count { side in it.sides } == 1 }

        assertEquals(listOf(19, 54, 72, 30), listOf(land.size, allCorners.size, allSides.size, coast.size))
        assertTrue(Island.beginner.harbors.keys.all { it in coast })
        assertEquals(listOf(null, null, null, null) + Resource.entries, Island.beginner.harbors.values.sortedBy { it?.ordinal ?: -1 })
    }

    @Test
    fun aRandomIslandHasEveryHexAndNumberOfTheBox() {
        for (seed in 1L..20L) {
            for (shuffled in listOf(false, true)) {
                val island = Island.dealt(Random(seed), shuffled)
                val red = island.numbers.filterValues { it == 6 || it == 8 }.keys

                assertEquals(Terrain.entries.associateWith { it.count }, island.terrain.values.groupingBy { it }.eachCount())
                assertEquals(listOf(2, 3, 3, 4, 4, 5, 5, 6, 6, 8, 8, 9, 9, 10, 10, 11, 11, 12), island.numbers.values.sorted())
                assertFalse(island.desert in island.numbers)
                assertTrue(!shuffled || red.none { hex -> hex.beside.any { it in red } })
            }
        }
    }

    // A5 B2 C6 and on, the outer ring first, then the inner, then the middle, skipping the desert
    @Test
    fun theNumbersAreLaidByTheirLettersFromTheCoastTowardTheMiddle() {
        val letters = listOf(5, 2, 6, 3, 8, 10, 9, 12, 11, 4, 8, 10, 9, 4, 5, 6, 3, 11)

        for (seed in 1L..20L) {
            val island = Island.dealt(Random(seed), shuffled = false)
            val rings = listOf(2, 1, 0).map { far -> land.filter { it.distance == far && it != island.desert } }
            val laid = rings.runningFold(0) { at, ring -> at + ring.size }

            rings.forEachIndexed { at, ring -> assertEquals(letters.subList(laid[at], laid[at + 1]).sorted(), ring.map(island.numbers::getValue).sorted()) }
        }
    }

    @Test
    fun theBeginnerMapDealsTheRulebooksPiecesAndStartingCards() {
        assertEquals(cards("grain lumber lumber"), beginner.hand(red))
        assertEquals(cards("brick lumber ore"), beginner.hand(blue))
        assertEquals(cards("grain brick lumber"), beginner.hand(white))
        assertEquals(cards("ore grain grain"), beginner.hand(orange))
        assertEquals(listOf(2, 2, 2, 2), beginner.seats.map(beginner::publicPoints))

        // Nobody plays red
        val three = Catan.start(3, Rules.DEFAULT.with(Catan.board, Catan.BEGINNER), 1)
        assertEquals(cards("brick lumber ore"), three.hand(Seat(0)))
        assertEquals(6, three.buildings.size)
    }

    @Test
    fun everyoneRollsTheHighestStartsAndThoseTiedRollAgain() {
        val opening = Phase.Opening(beginner.seats.toSet(), emptySet(), listOf(listOf(6, 5), listOf(3, 2), listOf(5, 6), listOf(1, 1)), List(4) { 1 })
        val tied = beginner.openingDecided(opening).phase as Phase.Opening

        assertEquals(setOf(red, white), tied.round)
        assertEquals(setOf(red, white), tied.rolling)

        val decided = beginner.openingDecided(tied.copy(rolling = emptySet(), faces = tied.faces.mapIndexed { at, faces -> if (at == white.index) listOf(6, 6) else faces }))
        assertEquals(white, decided.turn)
        assertEquals(Phase.Playing, decided.phase)
    }

    @Test
    fun settlementsArePlacedInTurnAndBackAndTheSecondEarnsItsCards() {
        var state = Catan.start(3, Rules.DEFAULT, 5)
        while (state.phase is Phase.Opening) {
            state = Catan.settled((state.phase as Phase.Opening).rolling.fold(state) { now, seat -> Catan.play(now, seat, Move.Roll(Piles.dice(seat))) })
        }
        val first = state.turn
        val order = mutableListOf<Seat>()

        while (state.phase is Phase.Placing) {
            val seat = state.turn
            val corner = state.settlementCorners(seat, isSetUp = false).first()
            assertEquals(Piles.placing(seat), state.picked(seat))
            val aimed = Catan.play(state, seat, state.build(seat, Build.SETTLEMENT, corner))

            assertEquals(2 * order.size, aimed.buildings.size + aimed.roads.size)
            state = Catan.play(aimed, seat, aimed.build(seat, Build.SETTLEMENT, corner))
            assertEquals(if (order.size < 3) emptyList() else corner.hexes.mapNotNull { state.island.terrain.getValue(it).resource }.sorted(), state.hand(seat))
            assertEquals(Piles.placing(seat), state.picked(seat))
            state = Catan.play(state, seat, Catan.legalMoves(state, seat).first())
            order += seat
        }

        assertEquals(listOf(0, 1, 2, 2, 1, 0).map { Seat((first.index + it) % 3) }, order)
        assertEquals(first, state.turn)
        assertEquals(Phase.Playing, state.phase)
    }

    @Test
    fun allButTheFirstTapOnACornerShowsAtOnce() {
        fun CatanState.shown() = match().snapshot(turn).run { atOnce.map(moves::get) }
        val placing = Catan.start(4, Rules.DEFAULT, 1).copy(phase = Phase.Placing(red))
        val corner = placing.settlementCorners(red, isSetUp = false).first()
        val tap = placing.build(red, Build.SETTLEMENT, corner)
        val aimed = Catan.play(placing, red, tap)
        val placed = Catan.play(aimed, red, tap)

        assertEquals(emptyList<Move>(), placing.shown())
        assertEquals(listOf(tap), aimed.shown())
        assertEquals(Catan.legalMoves(placed, red), placed.shown())
    }

    @Test
    fun theBoardShowsWhereTheMoverMayBuildWhateverItHolds() {
        val rich = rolled.holds(red, "brick lumber wool grain grain grain ore ore ore")
        fun CatanState.builds() = Catan.legalMoves(this, red).count { it is Move.Play && it.from == Piles.supply(red) }
        fun CatanState.board(seat: Seat) = Catan.view(this, seat).piles.map { it.id to it.place }

        assertEquals(0, rolled.builds())
        assertTrue(rich.builds() > 0)
        rolled.seats.forEach { assertEquals(rolled.board(it), rich.board(it)) }
    }

    @Test
    fun aRollPaysEachSettlementAroundItsHexesOneAndEachCityTwo() {
        val paid = rolled.copy(buildings = rolled.buildings + (corner(7, 8, 12) to Building(red, isCity = true))).rolling(4, 4)

        assertEquals(cards("lumber lumber"), paid.hand(red))
        assertEquals(cards("lumber"), paid.hand(blue))
        assertEquals(cards("ore"), paid.hand(white))
        assertEquals(Phase.Playing, paid.phase)
    }

    @Test
    fun aResourceTheBankIsShortOfGoesToNobodyUnlessOnlyOneSeatIsOwedIt() {
        val eight = rolled.holding(orange, List(18) { LUMBER }).rolling(4, 4)

        assertEquals(emptyList<Resource>(), eight.hand(red) + eight.hand(blue))
        assertEquals(cards("ore"), eight.hand(white))

        val ten = rolled.holding(orange, List(18) { ORE }).copy(buildings = rolled.buildings + (corner(0, 1, 4) to Building(red, isCity = true))).rolling(4, 6)
        assertEquals(cards("ore"), ten.hand(red))
        assertEquals(0, ten.bank(ORE))
    }

    @Test
    fun onASevenEveryoneWithMoreThanSevenCardsGivesBackHalfOfAnyMix() {
        val full = rolled.copy(turn = orange).holds(red, "brick brick lumber wool wool grain ore ore ore").holds(blue, "lumber lumber lumber lumber grain grain grain grain")
            .holds(white, "wool wool wool wool wool wool wool")
        val seven = full.rolling(3, 4)

        assertEquals(Phase.Discarding(mapOf(red to 4, blue to 4)), seven.phase)
        assertEquals(emptyList<Move>(), Catan.legalMoves(seven, white) + Catan.legalMoves(seven, orange))
        assertEquals(setOf(red, blue), Catan.waitingOn(seven, setOf(red, blue)))

        val some = Catan.play(seven, red, Move.Play(Piles.hand(red), listOf(0, 3), Piles.setOut(red), most = 4))
        assertEquals(Phase.Discarding(mapOf(red to 2, blue to 4)), some.phase)

        val blueDone = Catan.play(some, blue, Move.Play(Piles.hand(blue), listOf(0, 1, 4, 5), Piles.setOut(blue), most = 4))
        val done = Catan.settled(Catan.play(blueDone, red, Move.Play(Piles.hand(red), listOf(4, 5), Piles.setOut(red), most = 2)))

        assertEquals(cards("brick lumber wool grain ore"), done.hand(red))
        assertEquals(cards("lumber lumber grain grain"), done.hand(blue))
        assertEquals(List(4) { emptyList<Resource>() }, done.setOut)
        assertEquals(listOf(18, 16, 11, 16, 18), Resource.entries.map(done::bank))
        assertEquals(Phase.Robbing, done.phase)
    }

    @Test
    fun theRobberMovesToAnotherHexAndTakesACardFromSomeoneBesideIt() {
        val robbing = rolled.copy(phase = Phase.Robbing).holds(blue, "brick").holds(orange, "wool wool")

        assertEquals(18, Catan.legalMoves(robbing, red).size)

        val alone = robbing.robbing(land[12])
        assertEquals(cards("brick"), alone.hand(red))
        assertEquals(emptyList<Resource>(), alone.hand(blue))
        assertEquals(Phase.Playing, alone.phase)

        val two = robbing.holds(blue, "ore").robbing(land[13])
        assertEquals(Phase.Stealing(setOf(blue, orange)), two.phase)
        val stole = Catan.play(two, red, Move.Point(orange))
        assertEquals(cards("wool"), stole.hand(red))
        assertEquals(cards("wool"), stole.hand(orange))

        val nobody = robbing.robbing(land[0])
        assertEquals(Phase.Playing, nobody.phase)
        assertEquals(emptyList<Resource>(), nobody.hand(red))
    }

    @Test
    fun theHexTheRobberIsOnYieldsNothing() {
        val paid = rolled.copy(robber = land[12]).rolling(2, 6)

        assertEquals(emptyList<Resource>(), paid.hand(red) + paid.hand(blue))
        assertEquals(cards("ore"), paid.hand(white))
    }

    @Test
    fun aSettlementKeepsItsDistanceAndARoadStopsAtAnotherSeatsBuilding() {
        val state = rolled.holds(red, "brick lumber wool grain")

        assertEquals(emptyList<Corner>(), state.settlementCorners(red))

        val reaching = state.copy(roads = state.roads + (side(4, 5) to red))
        assertEquals(listOf(corner(4, 5, 9)), reaching.settlementCorners(red))
        assertTrue(reaching.build(red, Build.SETTLEMENT, corner(4, 5, 9)) in Catan.legalMoves(reaching, red))
        assertTrue(side(4, 9) in reaching.roadSides(red))

        val blocked = reaching.copy(buildings = reaching.buildings + (corner(4, 5, 9) to Building(blue)))
        assertFalse(side(4, 9) in blocked.roadSides(red) || side(5, 9) in blocked.roadSides(red))
    }

    @Test
    fun theLongestRoadGoesToTheFirstWithFiveInARowAndARivalMustBeLonger() {
        val five = bare.copy(roads = trail(-5 to -1, -4 to -2, -3 to -1, -2 to -2, -1 to -1, 0 to -2).associateWith { red }).withLongestRoad()

        assertEquals(5, five.longestRoad(red))
        assertEquals(red, five.longest)

        val tied = five.copy(roads = five.roads + trail(-3 to 7, -2 to 8, -1 to 7, 0 to 8, 1 to 7, 2 to 8).associateWith { white }).withLongestRoad()
        assertEquals(red, tied.longest)

        val longer = tied.copy(roads = tied.roads + trail(2 to 8, 3 to 7).associateWith { white }).withLongestRoad()
        assertEquals(white, longer.longest)
        assertEquals(2, longer.publicPoints(white))
    }

    @Test
    fun aRoadBrokenByAnotherSettlementLosesTheCardOnlyWhereTheRulesSay() {
        val sevenOfRed = trail(-5 to -1, -4 to -2, -3 to -1, -2 to -2, -1 to -1, 0 to -2, 1 to -1, 2 to -2).associateWith { red }
        val fiveOfWhite = trail(-3 to 7, -2 to 8, -1 to 7, 0 to 8, 1 to 7, 2 to 8).associateWith { white }
        val fiveOfOrange = trail(-3 to -7, -2 to -8, -1 to -7, 0 to -8, 1 to -7, 2 to -8).associateWith { orange }
        val held = bare.copy(roads = sevenOfRed, buildings = mapOf(Corner(-5, -1) to Building(red)), longest = red).holds(blue, "brick lumber wool grain")

        fun CatanState.broken(at: Corner, from: Corner) = Catan.play(copy(roads = roads + (Side(setOf(at, from)) to blue)), blue, build(blue, Build.SETTLEMENT, at))

        assertEquals(7, held.longestRoad(red))
        assertNull("4 left, and nobody else has 5", held.broken(Corner(-1, -1), Corner(-1, 1)).longest)
        assertEquals("5 left, as long as white's", red, held.copy(roads = held.roads + fiveOfWhite).broken(Corner(-3, -1), Corner(-3, 1)).longest)
        assertNull("4 left, and white and orange tie", held.copy(roads = held.roads + fiveOfWhite + fiveOfOrange).broken(Corner(-1, -1), Corner(-1, 1)).longest)
        assertEquals("4 left, and white has 5", white, held.copy(roads = held.roads + fiveOfWhite).broken(Corner(-1, -1), Corner(-1, 1)).longest)
    }

    @Test
    fun aSeatsOwnSettlementNeverBreaksItsRoad() {
        val road = bare.copy(roads = trail(-5 to -1, -4 to -2, -3 to -1, -2 to -2, -1 to -1, 0 to -2).associateWith { red }, buildings = mapOf(Corner(-3, -1) to Building(red)))

        assertEquals(5, road.longestRoad(red))
    }

    @Test
    fun theFirstToPlayThreeKnightsHasTheLargestArmyUntilAnotherPlaysMore() {
        val third = Catan.play(playing.copy(knights = listOf(2, 0, 0, 0), held = holding(red, Print.KNIGHT)), red, card(red))

        assertEquals(red, third.largest)
        assertEquals(Phase.Robbing, third.phase)

        val rival = third.copy(turn = blue, phase = Phase.Playing, hasPlayed = false, held = holding(blue, Print.KNIGHT))
        assertEquals(red, Catan.play(rival.copy(knights = listOf(3, 2, 0, 0)), blue, card(blue)).largest)
        assertEquals(blue, Catan.play(rival.copy(knights = listOf(3, 3, 0, 0)), blue, card(blue)).largest)
    }

    @Test
    fun oneDevelopmentCardATurnEvenBeforeTheRollButNotOneBoughtThatTurn() {
        val holding = playing.copy(held = holding(red, Print.KNIGHT, Print.MONOPOLY)).holds(blue, "ore ore")

        assertEquals(listOf(card(red, 0), card(red, 1)), Catan.legalMoves(holding, red).filter { it is Move.Play })

        val monopoly = Catan.play(Catan.play(holding, red, card(red, 1)), red, Move.Say("Ore", listOf(Piles.stack(ORE))))
        assertEquals(cards("ore ore"), monopoly.hand(red))
        assertEquals(emptyList<Resource>(), monopoly.hand(blue))
        assertTrue(Catan.legalMoves(monopoly, red).none { it is Move.Play })

        val bought = Catan.play(rolled.copy(deck = listOf(Print.KNIGHT) + rolled.deck).holds(red, "wool grain ore"), red, Move.Flip(Piles.deck, Piles.held(red)))
        assertEquals(listOf(Print.KNIGHT), bought.heldBy(red))
        assertFalse(card(red) in Catan.legalMoves(bought, red))

        val later = (1..4).fold(bought) { state, _ -> state.turnOver() }
        assertEquals(red, later.turn)
        assertTrue(card(red) in Catan.legalMoves(later, red))
    }

    @Test
    fun aVictoryPointCardCountsAtOnceEvenTheTurnItIsBought() {
        val nine = rolled.copy(longest = red, largest = red, held = holding(red, Print.CHAPEL, Print.MARKET, Print.UNIVERSITY), deck = listOf(Print.LIBRARY) + rolled.deck)
            .holds(red, "wool grain ore")

        assertEquals(9, nine.points(red))
        assertNull(Catan.outcome(nine))

        val ten = Catan.play(nine, red, Move.Flip(Piles.deck, Piles.held(red)))
        assertEquals(red, ten.winner)
        assertNotNull(Catan.outcome(ten))
    }

    @Test
    fun aSeatWithTenPointsWinsOnlyOnItsOwnTurnAndAtItsStart() {
        val ten = rolled.copy(longest = blue, largest = blue, held = holding(blue, Print.CHAPEL, Print.MARKET, Print.UNIVERSITY, Print.LIBRARY))

        assertEquals(10, ten.points(blue))
        assertNull(ten.winner)
        assertEquals(blue, Catan.play(ten, red, endTurn).winner)
    }

    @Test
    fun aHarborTradesTwoOfItsResourceOrThreeOfAnyForOne() {
        val any = Island.beginner.harbors.entries.first { it.value == null }.key.ends.first()
        val grain = Island.beginner.harbors.entries.first { it.value == GRAIN }.key.ends.first()
        val atGrain = rolled.copy(buildings = rolled.buildings + (grain to Building(red, isCity = true)))

        assertEquals(4, rolled.ratio(red, BRICK))
        assertEquals(3, rolled.copy(buildings = rolled.buildings + (any to Building(red))).ratio(red, BRICK))
        assertEquals(listOf(2, 4), listOf(atGrain.ratio(red, GRAIN), atGrain.ratio(red, ORE)))
    }

    @Test
    fun theBankTakesWholeGroupsAtTheRatioForAsManyCardsAsItHas() {
        val bricks = rolled.holds(red, "brick brick brick brick brick brick brick brick wool")

        assertTrue(Say.bank in Catan.legalMoves(bricks.setOut(red, 0, 1, 2, 3).asking(ORE), red))
        assertFalse(Say.bank in Catan.legalMoves(bricks.setOut(red, 0, 1, 2).asking(ORE), red))
        assertFalse(Say.bank in Catan.legalMoves(bricks.setOut(red, 0, 1, 2, 3).asking(ORE).asking(GRAIN), red))
        assertTrue(Say.bank in Catan.legalMoves(bricks.setOut(red, 0, 1, 2, 3, 4, 5, 6, 7).asking(ORE).asking(GRAIN), red))
        assertFalse(Say.bank in Catan.legalMoves(bricks.setOut(red, 0, 1, 2, 3, 8).asking(ORE), red))
        assertFalse(Say.bank in Catan.legalMoves(bricks.holding(orange, List(19) { ORE }).setOut(red, 0, 1, 2, 3).asking(ORE), red))

        val traded = Catan.play(bricks.setOut(red, 0, 1, 2, 3).asking(ORE), red, Say.bank)
        assertEquals(cards("brick brick brick brick wool ore"), traded.hand(red))
        assertEquals(15, traded.bank(BRICK))
    }

    @Test
    fun othersMayTakeOnlySomethingForSomethingElseThatTheyHave() {
        val offering = rolled.holds(red, "brick brick wool").holds(blue, "ore ore").holds(white, "grain")

        assertTrue(Catan.legalMoves(playing.holds(red, "brick"), red).none { it is Move.Play && it.to == Piles.setOut(red) })
        for (offer in listOf(offering.setOut(red, 0), offering.setOut(red, 0).asking(BRICK))) {
            assertEquals(emptyList<Move>(), Catan.legalMoves(offer, blue) + Catan.legalMoves(offer, red).filterIsInstance<Move.Point>())
        }

        val asked = offering.setOut(red, 0).asking(ORE)
        val take = Move.Say("Give 1 ore for 1 brick")
        assertEquals(listOf(take), Catan.legalMoves(asked, blue))
        assertEquals(emptyList<Move>(), Catan.legalMoves(asked, white))
        assertEquals(listOf(Move.Say("Give 2 ore for 1 brick, 1 wool")), Catan.legalMoves(offering.setOut(red, 0, 2).asking(ORE).asking(ORE), blue))

        val accepted = Catan.play(asked, blue, take)
        assertEquals(setOf(blue), accepted.trade.accepted)
        assertEquals(emptyList<Move>(), Catan.legalMoves(accepted, blue))

        val traded = Catan.play(accepted, red, Move.Point(blue))
        assertEquals(cards("brick wool ore"), traded.hand(red))
        assertEquals(cards("brick ore"), traded.hand(blue))
        assertEquals(setOf(red, blue), accepted.traders(red, Move.Point(blue)))
    }

    @Test
    fun theMoverAsksAnyoneWhoThenTakesTheDealAtOnceOrSaysNo() {
        val offering = rolled.holds(red, "brick brick").holds(blue, "ore").holds(orange, "ore").setOut(red, 0).asking(ORE)
        val take = Move.Say("Give 1 ore for 1 brick")
        fun CatanState.askable() = Catan.legalMoves(this, red).filterIsInstance<Move.Point>().map { it.seat }

        // Whatever each holds
        assertEquals(listOf(blue, white, orange), offering.askable())

        val asked = Catan.play(offering, red, Move.Point(blue))
        assertEquals(emptySet<Seat>(), offering.traders(red, Move.Point(blue)))
        assertEquals(setOf(blue), Catan.waitingOn(asked, setOf(red, blue, orange)))
        assertEquals(listOf(take, Say.no), Catan.legalMoves(asked, blue))
        assertEquals(listOf(white, orange), asked.askable())
        assertTrue(endTurn in Catan.legalMoves(asked, red))

        val traded = Catan.play(asked, blue, take)
        assertEquals(cards("brick ore"), traded.hand(red))
        assertEquals(cards("brick"), traded.hand(blue))
        assertEquals(setOf(red, blue), asked.traders(blue, take))

        val declined = Catan.play(asked, blue, Say.no)
        assertEquals(offering.trade, declined.trade)
        assertEquals(setOf(red), Catan.waitingOn(declined, setOf(red, blue, orange)))
        assertEquals(emptySet<Seat>(), asked.traders(blue, Say.no))

        val empty = Catan.play(offering, red, Move.Point(white))
        assertEquals(listOf(Say.no), Catan.legalMoves(empty, white))

        // One not asked accepts as before, for the mover to point at
        val other = Catan.play(empty, orange, take)
        assertEquals(cards("brick ore"), Catan.play(other, red, Move.Point(orange)).hand(red))

        for (changed in listOf(other.setOut(red, 0), other.asking(WOOL), other.unasked())) {
            assertEquals(Trade(changed.trade.asked), changed.trade)
        }
    }

    @Test
    fun aDealTakenOnceTheOfferHasChangedDoesNothing() {
        val before = rolled.holds(red, "brick brick").holds(blue, "ore").setOut(red, 0).asking(ORE).match()
        val take = before.snapshot(blue).moves.single()
        val after = checkNotNull(before.play(red, Move.Play(Piles.hand(red), listOf(0), Piles.setOut(red)), before.version))

        assertEquals(listOf(Move.Say("Give 1 ore for 2 brick")), after.snapshot(blue).moves)
        assertNull(after.play(blue, take, before.version))
        assertNull(after.play(blue, take, after.version))
    }

    /** Whoever could take it, since everyone sees how many of each resource are out and how many cards each seat has, but not who has which. */
    @Test
    fun nothingTellsTheOthersWhoHoldsWhatIsAsked() {
        for ((one, other) in listOf(blue to white, white to orange, orange to blue)) {
            val dealt = listOf("ore ore" to "wool wool", "wool ore" to "wool ore", "wool wool" to "ore ore").map { (its, theirs) ->
                rolled.holds(red, "brick").holds(one, its).holds(other, theirs).setOut(red, 0).asking(ORE).asking(ORE).match()
            }
            val asked = dealt.map { checkNotNull(it.play(red, Move.Point(one), it.version)) }
            val declined = asked.map { checkNotNull(it.play(one, Say.no, it.version)) }

            assertEquals(listOf(true, false, false), asked.map { it.snapshot(one).moves.size == 2 })
            for (matches in listOf(dealt, asked, declined)) {
                for (seat in rolled.seats - one - other) assertEquals("$seat, of $one and $other", 1, matches.map { it.snapshot(seat) }.distinct().size)
            }
        }
    }

    @Test
    fun buildingOrEndingTheTurnTakesBackWhatWasSetOut() {
        val setOut = rolled.holds(red, "brick lumber wool").setOut(red, 1, 2).asking(ORE)
        val built = Catan.play(setOut, red, road(red, setOut.roadSides(red).first()))

        assertEquals(cards("wool"), built.hand(red))
        assertEquals(Trade(), built.trade)
        assertEquals(cards("brick lumber wool"), Catan.play(setOut, red, endTurn).hand(red))
    }

    @Test
    fun roadBuildingBuildsOnlyTheRoadsThereAreAndYearOfPlentyOnlyWhatTheBankHas() {
        val fourteen = playing.copy(roads = playing.roads + (allSides - playing.roads.keys).take(12).associateWith { red }, held = holding(red, Print.ROAD_BUILDING))
        val one = Catan.play(fourteen, red, card(red))

        assertEquals(Phase.RoadBuilding(1), one.phase)
        assertEquals(Piles.placing(red), one.picked(red))
        assertEquals(Phase.Playing, Catan.play(one, red, Move.Play(Piles.placing(red), listOf(0), Piles.side(one.roadSides(red).first()))).phase)
        assertFalse(card(red) in Catan.legalMoves(fourteen.copy(roads = fourteen.roads + fourteen.roadSides(red).take(1).associateWith { red }), red))

        val plenty = playing.copy(held = holding(red, Print.YEAR_OF_PLENTY)).holding(orange, Resource.entries.flatMap { resource -> List(19) { resource } } - WOOL)
        val last = Catan.play(plenty, red, card(red))
        assertEquals(Phase.YearOfPlenty(1), last.phase)
        assertEquals(listOf(Move.Flip(Piles.stack(WOOL), Piles.hand(red))), Catan.legalMoves(last, red))
        assertEquals(Phase.Playing, Catan.play(last, red, Move.Flip(Piles.stack(WOOL), Piles.hand(red))).phase)
        assertFalse(card(red) in Catan.legalMoves(plenty.holds(blue, "wool"), red))
    }

    @Test
    fun theFriendlyRobberSparesWhoeverHasTwoPointsThatEveryoneCanSee() {
        val friendly = rolled.copy(isFriendly = true, held = holding(blue, Print.CHAPEL, Print.LIBRARY))
            .copy(buildings = rolled.buildings + (corner(7, 8, 12) to Building(red, isCity = true)) + (corner(10, 11, 15) to Building(white, isCity = true)))
        val targets = friendly.robberTargets()

        assertEquals(4, friendly.points(blue))
        assertTrue(targets.none { hex -> hex.corners.any { friendly.buildings[it]?.seat in setOf(blue, orange) } })
        assertTrue(land[0] in targets)

        // Six settlements around the desert that touch every other hex
        val around = listOf(corner(0, 1, 4) to red, corner(12, 13, 16) to red, corner(2, 5, 6) to blue, corner(14, 17, 18) to blue, corner(10, 11, 15) to white, corner(3, 7, 8) to white)
        val nowhere = rolled.copy(isFriendly = true, buildings = around.associate { (at, seat) -> at to Building(seat) }, held = holding(red, Print.KNIGHT)).holds(blue, "ore")
        val played = Catan.play(nowhere.copy(hasRolled = false), red, card(red))

        assertEquals(emptyList<Hex>(), nowhere.robberTargets())
        assertEquals(Phase.Playing, played.phase)
        assertEquals(played.island.desert, played.robber)
        assertEquals(cards("ore"), played.hand(blue))
    }
}
