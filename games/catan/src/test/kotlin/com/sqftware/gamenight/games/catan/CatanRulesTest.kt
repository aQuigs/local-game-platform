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
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Offer
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.matchFrom
import com.sqftware.gamenight.table.mayResign
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.resigning
import com.sqftware.gamenight.table.settled
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

internal fun cards(text: String) = text.split(' ').map { Resource.valueOf(it.uppercase()) }.sorted()

internal fun CatanState.holds(seat: Seat, text: String) = holding(seat, cards(text))

/** How many hexes there are of each terrain, in order. */
internal val Island.counts get() = Terrain.entries.takeWhile { it != Terrain.LAKE }.map { each -> terrain.values.count(each::equals) }

/** The mover's, from its supply or as the one piece it must place now. */
internal fun CatanState.build(build: Build, to: PileId) =
    if (placing(turn) == null) Move.Play(Piles.supply(turn), listOf(scenario.builds.indexOf(build)), to) else Move.Play(Piles.placing(turn), listOf(0), to)

class CatanRulesTest {
    private val red = Seat(0)
    private val blue = Seat(1)
    private val white = Seat(2)
    private val orange = Seat(3)

    /** The beginner map with every color's first two settlements and roads, and red to move with nobody holding a card. */
    private val beginner = first(4)
    private val rolled = rolled(4)
    private val playing = rolled.copy(hasRolled = false)

    private val land = Box.BASE.layout.first.land.toList()

    /** Where the rulebook has a first game of so many start, and then with nobody holding a card and the first seat having rolled. */
    private fun first(players: Int, seed: Long = 1) = Catan.start(players, Rules.DEFAULT.with(Catan.board, Catan.BEGINNER), seed)

    private fun rolled(players: Int) = first(players).copy(turn = Seat(0), phase = Phase.Playing, hasRolled = true, hands = List(players) { emptyList() })

    /** A random island with nothing on it yet, blue to move. */
    private val bare = Catan.start(4, Rules.DEFAULT, 1).copy(turn = blue, phase = Phase.Playing, hasRolled = true)

    private fun holding(seat: Seat, vararg prints: Print, players: Int = 4) = List(players) { if (it == seat.index) prints.toList() else emptyList() }

    /** Where these hexes of the island meet, each by its place in reading order. */
    private fun corner(vararg hexes: Int) = hexes.map { land[it].corners.toSet() }.reduce(Set<Corner>::intersect).single()

    private fun side(one: Int, other: Int) = Side(land[one].corners.toSet() intersect land[other].corners.toSet())

    private fun trail(vararg corners: Pair<Int, Int>) = corners.map { (x, y) -> Corner(x, y) }.zipWithNext { one, other -> Side(setOf(one, other)) }.onEach { assertTrue("$it", it in bare.island.sides) }

    private fun Iterable<Side>.of(seat: Seat) = associateWith { Laid(seat, Build.ROAD) }

    private val fiveOfRed = trail(-5 to -1, -4 to -2, -3 to -1, -2 to -2, -1 to -1, 0 to -2).of(red)
    private val fiveOfWhite = trail(-3 to 7, -2 to 8, -1 to 7, 0 to 8, 1 to 7, 2 to 8).of(white)

    /** What a seat's screen has picked up already, so that a touch on the board puts it down. */
    private fun CatanState.picked(seat: Seat) = Offer(Catan.view(this, seat), Catan.legalMoves(this, seat)).pick?.from

    private fun card(seat: Seat, at: Int = 0) = Move.Play(Piles.held(seat), listOf(at), Piles.played(seat))

    private fun CatanState.rolling(one: Int, other: Int) = Catan.settled(copy(dice = listOf(one, other), phase = Phase.Rolled, hasRolled = true))

    private fun CatanState.robbing(to: Hex) = Catan.play(this, turn, Move.Play(Piles.number(robber!!), listOf(if (robber in island.numbers) 1 else 0), Piles.number(to)))

    private fun CatanState.setOut(seat: Seat, vararg positions: Int) = Catan.play(this, seat, Move.Play(Piles.hand(seat), positions.toList(), Piles.setOut(seat), most = hand(seat).size))

    /** All that each seat is sent of this. */
    private fun CatanState.match() = Match.start(object : Game<CatanState> by Catan { override fun start(players: Int, rules: Rules, seed: Long) = this@match }, seats.size, Rules.DEFAULT, seed = 1)

    private fun CatanState.asking(resource: Resource) = Catan.play(this, turn, Move.Flip(Piles.stack(resource), Piles.stack(resource)))

    @Test
    fun theIslandHasItsCornersSidesAndHarborsOnTheCoast() {
        val counts = mapOf(Box.BASE to listOf(19, 54, 72, 30), Box.EXTENDED to listOf(30, 80, 109, 38))
        val harbors = mapOf(Box.BASE to List(4) { null } + Resource.RAW, Box.EXTENDED to List(5) { null } + listOf(BRICK, LUMBER, WOOL, WOOL, GRAIN, ORE))

        for (box in Box.entries) {
            val island = box.layout.first
            val coast = island.sides.filter { side -> island.land.count { side in it.sides } == 1 }

            assertEquals(counts[box], listOf(island.land.size, island.corners.size, island.sides.size, coast.size))
            assertTrue(island.harbors.keys.all { it in coast })
            assertEquals(harbors[box], island.harbors.values.sortedBy { it?.ordinal ?: -1 })
            assertTrue(island.sides.all { side -> side.ends.all { side in island.sidesAt(it) } })
            assertTrue(island.land.all { hex -> hex.corners.all { hex in it.hexes } } && island.corners.all { corner -> corner.hexes.all { corner in it.corners } })
        }
    }

    @Test
    fun aRandomIslandHasEveryHexAndNumberOfTheBox() {
        val hexes = mapOf(Box.BASE to listOf(4, 4, 4, 3, 3, 1, 0, 0, 0), Box.EXTENDED to listOf(6, 6, 6, 5, 5, 2, 0, 0, 0))
        val numbers = mapOf(Box.BASE to 2, Box.EXTENDED to 3).mapValues { (_, each) -> ((2..12) - 7).flatMap { number -> List(if (number == 2 || number == 12) each - 1 else each) { number } } }

        for (box in Box.entries) {
            for (seed in 1L..20L) {
                for (shuffled in listOf(false, true)) {
                    val island = box.layout.dealt(Random(seed), shuffled)
                    val red = island.numbers.filterValues { it == 6 || it == 8 }.keys

                    assertEquals(hexes[box], island.counts)
                    assertEquals(numbers[box], island.numbers.values.sorted())
                    assertTrue(island.deserts.none { it in island.numbers })
                    assertTrue(!shuffled || red.none { hex -> hex.beside.any { it in red } })
                }
            }
        }
    }

    // A5 B2 C6 and on, the outer ring first, then the inner, then the middle, skipping the desert
    @Test
    fun theNumbersAreLaidByTheirLettersFromTheCoastTowardTheMiddle() {
        val letters = listOf(5, 2, 6, 3, 8, 10, 9, 12, 11, 4, 8, 10, 9, 4, 5, 6, 3, 11)

        for (seed in 1L..20L) Box.BASE.layout.dealt(Random(seed), shuffled = false).assertLaid(letters, listOf(2, 1, 0).map { far -> land.filter { it.distance == far } })
    }

    /** With the first of the [letters] on the first of these [rings], in whatever order, and the next on each after it. */
    private fun Island.assertLaid(letters: List<Int>, rings: List<List<Hex>>) {
        val left = rings.map { it.mapNotNull(numbers::get) }.fold(letters) { left, laid ->
            assertEquals(left.take(laid.size).sorted(), laid.sorted())
            left.drop(laid.size)
        }

        assertEquals(emptyList<Int>(), left)
    }

    @Test
    fun theBeginnerMapDealsTheRulebooksPiecesAndStartingCards() {
        assertEquals(cards("grain lumber lumber"), beginner.hand(red))
        assertEquals(cards("brick lumber ore"), beginner.hand(blue))
        assertEquals(cards("grain brick lumber"), beginner.hand(white))
        assertEquals(cards("ore grain grain"), beginner.hand(orange))
        assertEquals(listOf(2, 2, 2, 2), beginner.seats.map(beginner::publicPoints))

        // Nobody plays red
        val three = first(3)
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
            val corner = state.freeCorners.first()
            assertEquals(Piles.placing(seat), state.picked(seat))
            val aimed = Catan.play(state, seat, state.build(Build.SETTLEMENT, Piles.corner(corner)))

            assertEquals(2 * order.size, aimed.buildings.size + aimed.routes.size)
            state = Catan.play(aimed, seat, aimed.build(Build.SETTLEMENT, Piles.corner(corner)))
            assertEquals(if (order.size < 3) emptyList() else state.island.yields(corner).sorted(), state.hand(seat))
            assertEquals(Piles.placing(seat), state.picked(seat))
            assertEquals(Notice("places a settlement", seat), state.notice)
            state = Catan.play(state, seat, Catan.legalMoves(state, seat).first())
            assertEquals(Notice("places a road", seat), state.notice)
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
        val tap = placing.build(Build.SETTLEMENT, Piles.corner(placing.freeCorners.first()))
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
        val done = Catan.making(blueDone, red, Move.Play(Piles.hand(red), listOf(4, 5), Piles.setOut(red), most = 2))

        assertEquals(cards("brick lumber wool grain ore"), done.hand(red))
        assertEquals(cards("lumber lumber grain grain"), done.hand(blue))
        assertEquals(List(4) { emptyList<Resource>() }, done.setOut)
        assertEquals(listOf(18, 16, 11, 16, 18), Resource.RAW.map(done::bank))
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

        val reaching = state.copy(routes = state.routes + listOf(side(4, 5)).of(red))
        assertEquals(listOf(corner(4, 5, 9)), reaching.settlementCorners(red))
        assertTrue(reaching.build(Build.SETTLEMENT, Piles.corner(corner(4, 5, 9))) in Catan.legalMoves(reaching, red))
        assertTrue(side(4, 9) in reaching.openSides(red, Build.ROAD))

        val blocked = reaching.copy(buildings = reaching.buildings + (corner(4, 5, 9) to Building(blue)))
        assertFalse(side(4, 9) in blocked.openSides(red, Build.ROAD) || side(5, 9) in blocked.openSides(red, Build.ROAD))
    }

    @Test
    fun theLongestRoadGoesToTheFirstWithFiveInARowAndARivalMustBeLonger() {
        val five = bare.copy(routes = fiveOfRed).withLongestRoad()

        assertEquals(5, five.longestRoad(red))
        assertEquals(red, five.longest)

        val tied = five.copy(routes = five.routes + fiveOfWhite).withLongestRoad()
        assertEquals(red, tied.longest)

        val longer = tied.copy(routes = tied.routes + trail(2 to 8, 3 to 7).of(white)).withLongestRoad()
        assertEquals(white, longer.longest)
        assertEquals(2, longer.publicPoints(white))
    }

    @Test
    fun aRoadBrokenByAnotherSettlementLosesTheCardOnlyWhereTheRulesSay() {
        val sevenOfRed = fiveOfRed + trail(0 to -2, 1 to -1, 2 to -2).of(red)
        val fiveOfOrange = trail(-3 to -7, -2 to -8, -1 to -7, 0 to -8, 1 to -7, 2 to -8).of(orange)
        val held = bare.copy(routes = sevenOfRed, buildings = mapOf(Corner(-5, -1) to Building(red)), longest = red).holds(blue, "brick lumber wool grain")

        fun CatanState.broken(at: Corner, from: Corner) = Catan.play(copy(routes = routes + listOf(Side(setOf(at, from))).of(blue)), blue, build(Build.SETTLEMENT, Piles.corner(at)))

        assertEquals(7, held.longestRoad(red))
        assertNull("4 left, and nobody else has 5", held.broken(Corner(-1, -1), Corner(-1, 1)).longest)
        assertEquals("5 left, as long as white's", red, held.copy(routes = held.routes + fiveOfWhite).broken(Corner(-3, -1), Corner(-3, 1)).longest)
        assertNull("4 left, and white and orange tie", held.copy(routes = held.routes + fiveOfWhite + fiveOfOrange).broken(Corner(-1, -1), Corner(-1, 1)).longest)
        assertEquals("4 left, and white has 5", white, held.copy(routes = held.routes + fiveOfWhite).broken(Corner(-1, -1), Corner(-1, 1)).longest)
    }

    @Test
    fun aSeatsOwnSettlementNeverBreaksItsRoad() {
        assertEquals(5, bare.copy(routes = fiveOfRed, buildings = mapOf(Corner(-3, -1) to Building(red))).longestRoad(red))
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
        val any = beginner.island.harbors.entries.first { it.value == null }.key.ends.first()
        val grain = beginner.island.harbors.entries.first { it.value == GRAIN }.key.ends.first()
        val atGrain = rolled.copy(buildings = rolled.buildings + (grain to Building(red, isCity = true)))

        assertEquals(4, rolled.ratio(red, BRICK))
        assertEquals(3, rolled.copy(buildings = rolled.buildings + (any to Building(red))).ratio(red, BRICK))
        assertEquals(listOf(2, 4), listOf(atGrain.ratio(red, GRAIN), atGrain.ratio(red, ORE)))
    }

    @Test
    fun theBankTakesWholeGroupsAtTheRatioForAsManyCardsAsItHas() {
        val bricks = rolled.holds(red, "brick brick brick brick brick brick brick brick wool")

        assertTrue(Say.bank in Catan.legalMoves(bricks.setOut(red, 0, 1, 2, 3).asking(ORE), red))
        assertFalse(bricks.setOut(red, 0, 1, 2).asking(ORE).isMaritime)
        assertFalse(bricks.setOut(red, 0, 1, 2, 3).asking(ORE).asking(GRAIN).isMaritime)
        assertTrue(bricks.setOut(red, 0, 1, 2, 3, 4, 5, 6, 7).asking(ORE).asking(GRAIN).isMaritime)
        assertFalse(bricks.setOut(red, 0, 1, 2, 3, 8).asking(ORE).isMaritime)
        assertFalse(bricks.holding(orange, List(19) { ORE }).setOut(red, 0, 1, 2, 3).asking(ORE).isMaritime)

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
        val take = Move.Say("Give ore for brick")
        assertEquals(listOf(take), Catan.legalMoves(asked, blue))
        assertEquals(emptyList<Move>(), Catan.legalMoves(asked, white))
        assertEquals(listOf(Move.Say("Give 2 ore for brick, wool")), Catan.legalMoves(offering.setOut(red, 0, 2).asking(ORE).asking(ORE), blue))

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
        val take = Move.Say("Give ore for brick")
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

        assertEquals(listOf(Move.Say("Give ore for 2 brick")), after.snapshot(blue).moves)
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
        val built = Catan.play(setOut, red, setOut.build(Build.ROAD, Piles.side(setOut.openSides(red, Build.ROAD).first())))

        assertEquals(cards("wool"), built.hand(red))
        assertEquals(Trade(), built.trade)
        assertEquals(cards("brick lumber wool"), Catan.play(setOut, red, endTurn).hand(red))
    }

    @Test
    fun roadBuildingMayStopAfterOneRoad() {
        val building = Catan.play(playing.copy(held = holding(red, Print.ROAD_BUILDING)), red, card(red))
        val one = Catan.play(building, red, building.build(Build.ROAD, Piles.side(building.openSides(red, Build.ROAD).first())))
        assertEquals(Phase.RoadBuilding(1), one.phase)

        assertEquals(Phase.Playing to one.routes, Catan.play(one, red, Say.done).run { phase to routes })
    }

    @Test
    fun roadBuildingBuildsOnlyTheRoadsThereAreAndYearOfPlentyOnlyWhatTheBankHas() {
        val fourteen = playing.copy(routes = playing.routes + (playing.island.sides - playing.routes.keys).take(12).of(red), held = holding(red, Print.ROAD_BUILDING))
        val one = Catan.play(fourteen, red, card(red))

        assertEquals(Phase.RoadBuilding(1), one.phase)
        assertEquals(Piles.placing(red), one.picked(red))
        assertEquals(Phase.Playing, Catan.play(one, red, one.build(Build.ROAD, Piles.side(one.openSides(red, Build.ROAD).first()))).phase)
        assertFalse(card(red) in Catan.legalMoves(fourteen.copy(routes = fourteen.routes + fourteen.openSides(red, Build.ROAD).take(1).of(red)), red))

        val plenty = playing.copy(held = holding(red, Print.YEAR_OF_PLENTY)).holding(orange, Resource.RAW.flatMap { resource -> List(19) { resource } } - WOOL)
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
        assertEquals(played.island.deserts.single(), played.robber)
        assertEquals(cards("ore"), played.hand(blue))
    }

    @Test
    fun fiveAndSixPlayersHaveTheExtensionsCardsAsWell() {
        val (four, five, six) = listOf(4, 5, 6).map { Catan.start(it, Rules.DEFAULT, 1) }

        assertEquals(listOf(19, 24, 24), listOf(four, five, six).map { it.bank(ORE) })
        assertEquals(listOf(25, 34, 34), listOf(four, five, six).map { it.deck.size })
        assertEquals(
            mapOf(Print.KNIGHT to 20, Print.ROAD_BUILDING to 3, Print.YEAR_OF_PLENTY to 3, Print.MONOPOLY to 3) + POINT_CARDS.associateWith { 1 },
            six.deck.groupingBy { it }.eachCount(),
        )
    }

    @Test
    fun theFirstGameOfSixDealsTheRulebooksPiecesAndStartingCards() {
        val dealt = mapOf(
            Color.GREEN to "ore lumber grain", Color.RED to "wool grain ore", Color.WHITE to "lumber grain ore",
            Color.BLUE to "ore wool brick", Color.ORANGE to "grain ore wool", Color.BROWN to "wool brick lumber",
        )
        val start = first(6)

        assertEquals(dealt.mapValues { (_, text) -> cards(text) }, start.seats.associate { start.color(it) to start.hand(it) })
        assertEquals(List(6) { 2 }, start.seats.map(start::publicPoints))
        assertEquals(12, start.routes.size)
        assertTrue(start.robber in start.island.deserts)
    }

    @Test
    fun theColorThatSitsOutAFirstGameOfFiveLeavesItsSettlementsThere() {
        val starts = (1L..30L).map { first(5, it) }

        assertEquals("any of them may", Color.entries.toSet(), starts.map { it.color(it.neutrals.single()) }.toSet())

        for (start in starts) {
            val nobody = start.neutrals.single()
            val idle = start.buildings.filterValues { it.seat == nobody }.keys
            val its = Box.EXTENDED.layout.starts.getValue(start.color(nobody))

            assertEquals(its.map { it.first }.toSet(), idle)
            assertTrue(its.none { it.second in start.routes })
            assertEquals(12, start.buildings.size)

            // It is owed nothing, robbed of nothing and in the way
            val hex = idle.last().hexes.first { it in start.island.numbers }
            val produced = Catan.settled(start.copy(phase = Phase.Rolled, dice = listOf(start.island.numbers.getValue(hex)), hasRolled = true))
            assertEquals(Phase.Playing, produced.phase)
            assertTrue(idle.flatMap { it.beside }.none { it in start.freeCorners })
        }
    }

    /** As the rulebook draws it from the upper right corner, each hex by its place in reading order. */
    @Test
    fun theLargerIslandsNumbersAreLaidAsTheRulebookDrawsThem() {
        val drawn = listOf(2, 1, 0, 3, 7, 12, 18, 23, 27, 28, 29, 26, 22, 17, 11, 6, 5, 4, 8, 13, 19, 24, 25, 21, 16, 10, 9, 14, 20, 15).map(Box.EXTENDED.layout.first.land::elementAt)
        val letters = listOf(2, 5, 4, 6, 3, 9, 8, 11, 11, 10, 6, 3, 8, 4, 8, 10, 11, 12, 10, 5, 4, 9, 5, 9, 12, 3, 2, 6)
        val islands = (1L..60L).map { Box.EXTENDED.layout.dealt(Random(it), shuffled = false) }

        assertTrue(islands.any { island -> drawn.mapNotNull(island.numbers::get) == letters })

        // From any corner, the coast has the first of them, the next hexes in the next, and the middle the last
        for (island in islands) island.assertLaid(letters, listOf(drawn.take(16), drawn.subList(16, 26), drawn.drop(26)))
    }

    @Test
    fun theThirdToTheLeftOfTheRollerHasAPartInItsTurn() {
        for ((players, roller, other) in listOf(Triple(6, 0, 3), Triple(6, 4, 1), Triple(5, 0, 3), Triple(5, 4, 2))) {
            val turn = first(players).copy(turn = Seat(roller), phase = Phase.Playing, hasRolled = true, hasPlayed = true, bought = 1)
            val part = Catan.play(turn, Seat(roller), endTurn)

            assertEquals(Seat(other), turn.paired)
            assertEquals(listOf(Seat(other), Seat(roller)), listOf(part.turn, part.roller))
            assertTrue(part.hasRolled && !part.hasPlayed && part.bought == 0)

            val next = Catan.play(part, Seat(other), endTurn)
            assertEquals(Seat((roller + 1) % players), next.turn)
            assertEquals(next.turn, next.roller)
            assertFalse(next.hasRolled)
        }

        assertNull("four take turns alone", rolled.paired)
        assertEquals(blue, Catan.play(rolled, red, endTurn).run { turn.takeIf { partIn == null } })
    }

    @Test
    fun thePairedPlayerTradesWithTheBankAloneAndBuildsAndPlaysACard() {
        val (roller, other) = Seat(0) to Seat(3)
        val part = rolled(6).holds(other, "brick brick brick brick lumber").holds(Seat(1), "ore")
            .copy(held = holding(other, Print.KNIGHT, players = 6)).let { Catan.play(it, roller, endTurn) }
        val offer = part.setOut(other, 0, 1, 2, 3).asking(ORE)

        assertTrue(Say.bank in Catan.legalMoves(offer, other))
        assertEquals(emptyList<Move>(), Catan.legalMoves(offer, other).filterIsInstance<Move.Point>() + Catan.legalMoves(offer, Seat(1)))
        assertEquals(cards("lumber ore"), Catan.play(offer, other, Say.bank).hand(other))
        assertTrue(card(other) in Catan.legalMoves(part, other))
        assertTrue(Catan.legalMoves(part, other).any { it is Move.Play && it.from == Piles.supply(other) })
        assertTrue(Catan.legalMoves(part, other).none { it is Move.Roll })
    }

    @Test
    fun eitherOfThePairWinsAndTheRollerFirst() {
        val nearly = rolled(6).copy(longest = Seat(3), largest = Seat(3), held = holding(Seat(3), Print.CHAPEL, Print.MARKET, Print.UNIVERSITY, Print.LIBRARY, players = 6))

        assertEquals(10, nearly.points(Seat(3)))
        assertNull(nearly.winner)
        val part = Catan.play(nearly, Seat(0), endTurn)
        assertEquals(Seat(3), part.winner)

        // As when what the other builds breaks a longer road than the roller's
        val both = part.copy(longest = Seat(0), largest = Seat(0), held = List(6) { listOf(Print.CHAPEL, Print.MARKET, Print.UNIVERSITY, Print.LIBRARY) + List(if (it == 3) 4 else 0) { Print.GREAT_HALL } })
        assertEquals(listOf(10, 10), listOf(Seat(0), Seat(3)).map(both::points))
        assertEquals(Seat(0), both.winner)
    }

    @Test
    fun aRollIsSetAsideOnlyByWhoeverHasNoPartInATurnBeforeTheirOwn() {
        fun CatanState.setAside() = seats.filter { Catan.premoves(this, it).isNotEmpty() }.map { it.index }

        assertEquals(listOf(1, 2, 3), rolled(4).setAside())
        assertEquals(listOf(1, 2), rolled(5).setAside())
        assertEquals(listOf(1, 2), rolled(6).setAside())
        assertEquals(listOf(1, 2), Catan.play(rolled(6), Seat(0), endTurn).setAside())

        // The next to roll builds first, so only once that is done
        val allBuild = rolled(6).copy(allBuild = true).holds(Seat(1), "brick lumber").holds(Seat(4), "ore ore")
        assertEquals(emptyList<Int>(), allBuild.setAside())
        assertEquals(listOf(1), Catan.play(Catan.play(allBuild, Seat(0), endTurn), Seat(1), endTurn).setAside())
    }

    @Test
    fun inTheSpecialBuildingPhaseEveryoneWithTwoCardsBuildsInTurnAndNobodyWins() {
        val held = holding(Seat(2), Print.CHAPEL, Print.MARKET, Print.UNIVERSITY, Print.LIBRARY, Print.KNIGHT, players = 6)
        val turn = rolled(6).copy(turn = Seat(1), allBuild = true, longest = Seat(2), largest = Seat(2), held = held)
            .holds(Seat(0), "brick lumber").holds(Seat(2), "brick brick brick brick lumber").holds(Seat(3), "ore").holds(Seat(5), "wool grain ore")
        val building = generateSequence(Catan.play(turn, Seat(1), endTurn)) { state -> if (state.partIn == null) null else Catan.play(state, state.turn, endTurn) }.toList()

        assertEquals(listOf(2, 5, 0, 2).map(::Seat), building.map { it.turn })
        assertEquals(listOf(null, null, null, Seat(2)), building.map { it.winner })
        assertTrue(building.dropLast(1).all { it.roller == Seat(1) && it.paired == null })

        // Roads and no more: no trade, and no card played
        val moves = Catan.legalMoves(building.first(), Seat(2))
        assertTrue(moves.any { it is Move.Play } && moves.all { it is Move.Play && it.from == Piles.supply(Seat(2)) || it == endTurn })
        assertTrue(Move.Flip(Piles.deck, Piles.held(Seat(5))) in Catan.legalMoves(building[1], Seat(5)))
    }

    @Test
    fun theStonesLieBeforeThePairedPlayers() {
        fun CatanState.marked() = Catan.view(this, Seat(0)).piles.filter { it.id.name == "stones" }.associate { it.id.seat to (it.pieces.single() as Token).name }

        assertEquals(mapOf(Seat(0) to "Player 1", Seat(3) to "Player 2"), rolled(6).marked())
        assertEquals(rolled(6).marked(), Catan.play(rolled(6), Seat(0), endTurn).marked())
        assertEquals(emptyMap<Seat, String>(), rolled.marked())
        assertEquals(emptyMap<Seat, String>(), rolled(6).copy(allBuild = true).marked())
    }

    @Test
    fun aSeatResignsBeforeItRollsAndWhoeverIsLeftWins() {
        assertEquals(listOf(red), Catan.matchFrom(playing, players = 4).mayResign)
        assertEquals(emptyList<Seat>(), Catan.matchFrom(rolled, players = 4).mayResign)

        val left = Catan.matchFrom(playing, players = 4).resigning(listOf(red, blue))
        assertNull(left.outcome)
        assertEquals(wonBy(setOf(white), players = 4), left.resigning(listOf(orange)).outcome)
    }
}
