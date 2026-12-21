package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.BRICK
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.with
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DuelRulesTest {
    /** The beginner map as two players find it. */
    private val start = Catan.start(2, Alone.rules.with(Catan.board, Catan.BEGINNER), 1)

    /** With nobody holding a card, and the first player having rolled twice. */
    private val open = start.copy(turn = me, phase = Phase.Playing, hasRolled = true)
    private val fresh = open.copy(hasRolled = false)

    private val desert = open.island.deserts.single()

    /** Inland and away from the desert. */
    private val plain = open.startCorners.first { open.island.isInland(it) && desert !in it.hexes }

    private fun CatanState.having(vararg tokens: Int) = copy(duel = duel!!.copy(tokens = tokens.toList()))

    private fun CatanState.seconds(at: Side, by: Int = 0) = plays(Move.Play(Piles.neutral(turn), listOf(by), Piles.side(at)))

    private fun CatanState.lays(side: Side) = holds(turn, "brick lumber").run { plays(build(Build.ROAD, Piles.side(side))) }

    @Test
    fun twoColorsThatNobodyPlaysHaveASettlementEach() {
        assertEquals(mapOf(Corner(0, -4) to white, Corner(0, 4) to orange), start.buildings.mapValues { it.value.seat })
        assertEquals(2 to 4, start.run { seats.size to colors.distinct().size })
        assertEquals(listOf(5, 5), start.tokens)
        assertNull("nobody else has any", Catan.start(3, Alone.rules, 1).duel)

        for (rules in everyRules.filter { Catan.expansion(it).hasVariants }) for (seed in 1L..5L) Catan.start(2, rules, seed).run {
            val (one, two) = buildings.filterValues { it.seat in neutrals }.keys.toList()
            assertFalse("${scenario.title}, seed $seed: $one and $two", two in one.beside || one == two)
        }
    }

    @Test
    fun aSettlementByTheDesertOrOnTheCoastEarnsTokens() {
        val coast = open.island.corners.first { corner -> corner.hexes.count(open.island.land::contains) == 1 }
        val both = tokens(open.copy(phase = Phase.Placing(me)).places(Build.SETTLEMENT, Piles.corner(coast)))

        assertEquals("on the coast, as everyone sets up too", 6, both)
        assertEquals("by the desert", 7, tokens(open.withBuilding(desert.corners.first(open.island::isInland))))
        assertEquals("neither", 5, tokens(open.withBuilding(plain)))
        assertEquals("no more than the 20 there are", listOf(listOf(12, 8), listOf(11, 9)), listOf(11, 10).map { open.having(it, 19 - it).withBuilding(coast).withBuilding(coast).tokens })
    }

    private fun tokens(state: CatanState) = state.tokens[me.index]

    @Test
    fun aTurnStartsWithTwoRollsThatAreNeverTheSame() {
        for (seed in 1L..60L) {
            val one = fresh.copy(seed = seed).plays(fresh.start).unfolding.last { it.phase != Phase.Rolled }
            if (one.phase != Phase.Playing) continue

            assertFalse(one.hasRolled)
            assertEquals("Roll again", one.seenBy(me).ask)

            val two = one.plays(one.start)
            assertNotEquals("seed $seed", one.roll, two.roll)
            assertTrue(two.hasRolled && two.unfolding.last().start !in two.unfolding.last().moves())
        }

        val next = fresh.copy(duel = Duel(earlier = 8), hasRolled = true).turnOver()
        assertEquals(Duel() to false, next.duel to next.hasRolled)
    }

    @Test
    fun eachRollIsSettledBeforeTheNextAndACardMayComeBetween() {
        val seven = fresh.holds(other, "wool wool wool wool ore ore ore ore").rolls(3, 4).last()

        assertEquals(Phase.Discarding(mapOf(other to 4)), seven.phase)
        assertTrue("a knight before the second", fresh.rolls(1, 1).last().with(Print.KNIGHT).run { card in moves() && start in moves() })
    }

    @Test
    fun aRoadBringsOneForANeutralColorOfTheMoversChoice() {
        val mine = open.with(plain to me)
        val side = mine.openSides(me, Build.ROAD).first()
        val laid = mine.lays(side)

        assertEquals("Place a road for another color too", laid.seenBy(me).ask)
        assertEquals(laid.neutrals.flatMap { seat -> laid.openSides(seat, Build.ROAD).map(Piles::side) }.toSet(), laid.moves().map { (it as Move.Play).to }.toSet())
        assertEquals(setOf(Piles.neutral(me)), laid.moves().map { (it as Move.Play).from }.toSet())
        assertEquals("the other player waits", emptyList<Move>(), laid.moves(other))

        val theirs = laid.openSides(orange, Build.ROAD).first()
        val done = laid.seconds(theirs, by = 1)
        assertEquals(Laid(orange, Build.ROAD), done.routes[theirs])
        assertEquals("builds a road for ${done.color(orange).title.lowercase()}", done.notice?.text)
        assertEquals(Phase.Playing, done.phase)
        assertTrue("and pays for nothing", done.hand(me).isEmpty())
    }

    @Test
    fun aSettlementBringsOneTooOrElseARoad() {
        val mine = open.with(plain to me).laying(Build.ROAD, open.with(plain to me).openSides(me, Build.ROAD).take(1))
        val far = mine.openSides(me, Build.ROAD).first { side -> side.ends.any { it in mine.laying(Build.ROAD, listOf(side)).settlementCorners(me) } }
        val ready = mine.laying(Build.ROAD, listOf(far)).holds(me, "brick lumber wool grain")
        val corner = ready.settlementCorners(me).first()
        fun CatanState.settles() = plays(build(Build.SETTLEMENT, Piles.corner(corner)))

        assertTrue("no road of theirs leads anywhere", ready.settles().spots.all { it.build == Build.ROAD })

        val way = ready.copy(buildings = ready.buildings - Corner(0, 4)).laying(Build.ROAD, desert.sides, white)
        val settled = way.settles()
        assertEquals(setOf(Build.SETTLEMENT to white), settled.spots.map { it.build to it.seat }.toSet())
        val theirs = settled.plays(settled.moves().first())
        assertEquals(white, theirs.buildings.getValue(way.settlementCorners(white).first { it in settled.settlementCorners(white) }).seat)
        assertEquals("only the mover's earns any", settled.tokens, theirs.tokens)
    }

    @Test
    fun nothingElseBringsAnyAndEachFreeRoadDoes() {
        val mine = open.with(plain to me)

        assertEquals("a city", Phase.Playing, mine.holds(me, "grain grain ore ore ore").run { plays(build(Build.CITY, Piles.corner(plain))) }.phase)

        val free = mine.playing(Print.ROAD_BUILDING)
        val one = free.plays(free.moves().first())
        assertEquals(Seconding(Build.ROAD, then = Phase.RoadBuilding(1)), one.phase)
        assertEquals(Phase.RoadBuilding(1), one.plays(one.moves().first()).phase)

        val spent = mine.copy(buildings = mapOf(plain to Building(me)))
        assertEquals("nowhere for one", Phase.Playing, spent.lays(spent.openSides(me, Build.ROAD).first()).phase)
    }

    @Test
    fun freeRoadsEndWhereTheOtherColorTakesTheLastPlace() {
        val one = open.island.sidesAt(plain).first()
        val middle = one.other(plain)
        val next = open.island.sidesAt(middle).first { it != one }
        val far = next.other(middle)
        val around = listOf(plain, middle, far).flatMap(open.island::sidesAt).toSet() - one - next
        val full = open.copy(buildings = mapOf(plain to Building(me), far to Building(white)), routes = around.associateWith { Laid(other, Build.ROAD) })

        val first = full.playing(Print.ROAD_BUILDING).run { plays(moves().single()) }
        assertEquals(Seconding(Build.ROAD, then = Phase.RoadBuilding(1)), first.phase)
        assertEquals(Phase.Playing, first.seconds(next).phase)

        val finding = first.copy(phase = Seconding(Build.ROAD, then = Phase.Mining(mapOf(me to 1), then = Phase.RoadBuilding(1)))).seconds(next)
        assertEquals("nor once a card is taken that the first one found", Phase.Playing, finding.plays(finding.moves().first()).phase)
    }

    @Test
    fun neutralColorsGetNothingAndAreNeverRobbed() {
        val number = open.island.numbers.getValue(Corner(0, -4).hexes.first(open.island.numbers::contains))

        assertEquals(open.hands, open.rolls(minOf(6, number - 1), number - minOf(6, number - 1)).last().hands)

        val hex = Corner(0, -4).hexes.first { it != open.robber }
        val robbing = open.copy(phase = Phase.Robbing).run { plays(moves().first { (it as Move.Play).to == Piles.number(hex) }) }
        assertEquals(Phase.Playing, robbing.phase)
    }

    @Test
    fun aNeutralColorCanTakeTheLongestRoadForNobody() {
        val sides = lands[0].sides
        val mine = open.copy(buildings = emptyMap()).laying(Build.ROAD, sides.take(5)).withLongestRoad()
        assertEquals(me to 2, mine.run { longest to publicPoints(me) })

        val ring = desert.sides + desert.corners.first().let { corner -> open.island.sidesAt(corner).filter { it !in desert.sides } }
        val theirs = mine.copy(routes = mine.routes - ring.toSet()).laying(Build.ROAD, ring, white).withLongestRoad()
        assertEquals(white, theirs.longest)
        assertEquals(listOf(0, 0), theirs.seats.map(theirs::publicPoints))
    }

    @Test
    fun aForcedTradeTakesTwoCardsAtRandomForTwoOfTheMovers() {
        val rich = fresh.holds(me, "ore ore ore").holds(other, "brick brick brick")
        val taken = rich.bargains().plays(Say.force)

        assertEquals("even before the roll", listOf(4, 5), taken.tokens)
        assertEquals(cards("brick brick ore ore ore"), taken.hand(me))
        assertEquals("Give {1} 2 cards", taken.seenBy(me).ask)

        val given = taken.plays(Move.Play(Piles.hand(me), listOf(2, 3), Piles.hand(other)))
        assertEquals(listOf(cards("brick brick ore"), cards("brick ore ore")), given.hands)
        assertEquals(Phase.Playing, given.phase)
        assertFalse("one action a turn", Piles.tokens(me).touched in given.moves())

        val one = taken.plays(Move.Play(Piles.hand(me), listOf(2), Piles.hand(other)))
        assertEquals("still another", "Give {1} a card", one.seenBy(me).ask)
        assertEquals(given.hands to Phase.Playing, one.plays(Move.Play(Piles.hand(me), listOf(2), Piles.hand(other))).run { hands to phase })
        assertEquals("all it has", Phase.Playing, fresh.holds(other, "brick").bargains().plays(Say.force).run { plays(moves().single()) }.phase)

        assertEquals("the only one it has", listOf(BRICK), rich.holds(other, "brick").bargains().plays(Say.force).hand(me).filter(BRICK::equals))
        assertFalse("nothing to take", Say.force in rich.holding(other, emptyList()).copy(robber = lands[0]).bargains().moves())
    }

    @Test
    fun anActionTakesASecondTokenFromWhoeverIsAhead() {
        val away = open.copy(robber = lands[0])

        assertEquals(listOf(4, 5), away.with(plain to me, lands[18].corners[0] to other).bargains().plays(Say.banish).tokens)
        assertEquals(listOf(3, 5), away.with(plain to me).bargains().plays(Say.banish).tokens)
        assertFalse("too few", Piles.tokens(me).touched in away.with(plain to me).having(1, 5).moves())
        assertEquals("only points that all can see", listOf(0, 5), away.with(Print.CHAPEL).having(1, 5).bargains().plays(Say.banish).tokens)
    }

    @Test
    fun aTokenSendsTheRobberToTheDesertAndTakesNothing() {
        val home = open.copy(robber = lands[0]).with(desert.corners[0] to other).holds(other, "wool").bargains().plays(Say.banish)

        assertEquals(desert to Phase.Playing, home.robber to home.phase)
        assertEquals(emptyList<Resource>() to listOf(WOOL), home.run { hand(me) to hand(other) })
        assertFalse("it is there", Piles.tokens(me).touched in open.moves())
        assertEquals("nothing done", open.copy(robber = lands[0]), open.copy(robber = lands[0]).bargains().plays(Say.back))
    }

    @Test
    fun aKnightGivenUpBringsTwoTokensAndMayCostTheLargestArmy() {
        fun armed(mine: Int, theirs: Int) = open.copy(knights = listOf(mine, theirs)).withLargestArmy().bargains().plays(Say.part)

        val still = armed(4, 2)
        assertEquals(listOf(7, 5) to me, still.run { tokens to largest })
        assertFalse("once a turn", Piles.tokens(me).touched in still.moves())

        assertNull("only two left", armed(3, 0).largest)
        assertNull("a tie", armed(4, 3).largest)
        assertEquals("the other alone has three", other, open.copy(knights = listOf(3, 3), largest = me).bargains().plays(Say.part).largest)
    }

    @Test
    fun aNeutralColorMayHaveNothingButTheLongestRoad() {
        val harbors = open.island.harbors.keys.take(3).map { it.ends.first() }
        val theirs = open.copy(awards = open.awards + Print.HARBORMASTER).with(*harbors.map { it to white }.toTypedArray())

        assertNull(theirs.withHarbormaster().harbormaster)
        assertEquals(white, open.laying(Build.ROAD, desert.sides.take(5), white).withLongestRoad().longest)
    }

    @Test
    fun withEventCardsTwoAreTurnedOverAndTheSameNumberStands() {
        val cards = fresh.copy(events = Events(listOf(Print.LABOR_8, Print.LABOR_8, Print.LABOR_4)))
        val one = cards.plays(cards.start).unfolding.last()
        val two = one.plays(one.start).unfolding.last()

        assertEquals("Turn over another", one.seenBy(me).ask)
        assertEquals(listOf(Print.LABOR_4) to true, two.run { events!!.deck to hasRolled })
    }

    @Test
    fun theAlchemistComesBeforeTheFirstRollOnly() {
        val realm = Catan.start(2, CitiesKnights.rules, 1).copy(turn = me, phase = Phase.Playing, held = List(2) { emptyList<Print>() }.with(me, listOf(Print.ALCHEMIST)))
        val brewed = realm.plays(realm.card).plays(Move.Say("6")).plays(Move.Say("5")).unfolding.last()

        assertEquals("one roll is left", false to 11, brewed.run { hasRolled to duel!!.earlier })
        assertFalse(realm.copy(duel = Duel(earlier = 5)).run { card in moves() })
    }
}
