package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.COIN
import com.sqftware.gamenight.games.catan.Resource.GOLD
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What changes for two players in each scenario and with Cities & Knights. */
class DuelScenariosRulesTest {
    private fun two(scenario: Scenario) = tale(scenario, players = 2)

    private fun CatanState.seconds(to: PileId) = plays(moves().single { (it as Move.Play).to == to })

    @Test
    fun theGuideShowsWhatEarnsTokensInEachScenario() {
        val shown = everyRules.filter { Catan.expansion(it).hasVariants }
            .associate { rules -> Catan.scenario(rules) to forTwo(rules).map { lesson -> lesson.shows!!.scenes.map { it.caption } }.drop(1).flatten() }

        assertEquals(listOf("Coast: 1", "Desert: 2"), shown[Scenario.CATAN])
        assertEquals("nobody settles by those of the tribe", listOf("Coast: 1"), shown[Scenario.TRIBE])
        assertEquals(listOf("Coast: 1", "Swamp: 2"), shown[Scenario.RIVERS])
        assertEquals(listOf("Coast: 1", "Quarry: 1", "Castle: 1", "Glassworks: 1"), shown[Scenario.WAGONS])
        assertEquals("fish in place of tokens, and not for two", setOf(Scenario.FISHERMEN, Scenario.PIRATES), shown.filterValues { it.isEmpty() }.keys)
    }

    @Test
    fun theFishermenStartWithFishInPlaceOfTokensAndWhoeverIsBehindPaysOneFewer() {
        val open = two(Scenario.FISHERMEN)
        assertEquals(List(2) { listOf(1, 1, 2, 2, 3) }, open.fishery.catches)
        assertEquals("29 and the boot in all", 20, open.fishery.pool.size)
        assertEquals(emptyList<Int>(), open.tokens)

        val shore = open.fishery.grounds.keys.first()
        assertEquals("no token for a settlement there to start with", open.fishery.pool, open.copy(phase = Phase.Placing(me)).places(Build.SETTLEMENT, Piles.corner(shore)).fishery.pool)
        assertFalse(Piles.tokens(me).touched in open.copy(robber = open.island.numbers.keys.first()).moves())

        fun CatanState.spends() = holds(other, "ore").fished { copy(catches = listOf(listOf(1, 1), listOf(2))) }.run { Piles.favor(Favor.THEFT).touched in moves() }
        val corner = open.startCorners.first()
        assertTrue("3 less 1", open.with(corner to other).spends())
        assertFalse(open.spends())
        assertFalse(open.with(corner to me).spends())
    }

    @Test
    fun byTheRiversASwampIsTheDesertAndNeutralColorsGetNoGold() {
        val open = two(Scenario.RIVERS)
        val swamp = open.island.deserts.first()
        val corner = swamp.corners.first(open.island::isInland)

        assertEquals(7, open.withBuilding(corner).tokens[me.index])
        assertEquals(swamp, open.copy(robber = open.island.numbers.keys.first()).bargains().plays(Say.banish).robber)

        val crossing = open.own.crossings.first()
        val far = open.own.crossings.last()
        val poor = open.copy(buildings = mapOf(crossing.ends.first() to Building(me), far.ends.first() to Building(white))).holds(me, "brick brick lumber")
        val built = poor.plays(poor.build(Build.BRIDGE, Piles.route(crossing, Build.BRIDGE)))
        assertEquals("a bridge of theirs too", setOf(Build.BRIDGE to white), built.spots.map { it.build to it.seat }.toSet())
        assertEquals(listOf(3, 0) to Laid(white, Build.ROAD), built.seconds(Piles.route(far, Build.BRIDGE)).run { gold to routes[far] })
    }

    @Test
    fun aVoteBringsTwoCamelsInDifferentCaravansOrOneFromEach() {
        fun voted(mine: String, theirs: String) = two(Scenario.CARAVANS).holds(me, mine).holds(other, theirs).led { copy(hasBuilt = true) }.plays(endTurn).run {
            seats.fold(this) { state, seat -> state.plays(state.moves(seat).filterIsInstance<Move.Play>().first(), seat) }
        }

        fun CatanState.places(seat: Seat) = plays(moves(seat).first(), seat)

        val won = voted("wool", "wool wool")
        assertEquals("Place 2 camels, in different caravans", won.seenBy(other).ask)
        assertEquals(3, won.moves(other).size)
        val one = won.places(other)
        assertEquals("Place another in a different caravan", one.seenBy(other).ask)
        assertEquals("not on from the first", 2, one.moves(other).size)
        assertEquals("as everyone sees", one.moves(other).map { (it as Move.Play).to }.toSet(), one.island.sides.filter { one.seenBy(me).pile(Piles.next(it)) != null }.map(Piles::path).toSet())
        val both = one.places(other)
        assertEquals(listOf(20, other, Phase.Playing, 0), both.run { listOf(caravans.left, turn, phase, setOut.flatten().size) })

        val tied = voted("wool", "grain")
        assertEquals("whoever's turn it was", 3, tied.moves(me).size)
        val then = tied.places(me)
        assertEquals("anywhere, the same caravan too", 4, then.moves(other).size)
        assertEquals(20, then.places(other).caravans.left)
    }

    @Test
    fun aTokenSendsTheRobberOffFromTheCaravans() = assertNull(two(Scenario.CARAVANS).run { copy(robber = island.numbers.keys.first()).bargains().plays(Say.banish).robber })

    private val realm = realm(players = 2).around(me, cities = listOf(0), roads = listOf(0, 1))

    @Test
    fun aKnightBringsOneForANeutralColorOrElseARoad() {
        val rich = realm.holds(me, "wool ore wool ore")
        val alone = rich.plays(rich.build(Build.KNIGHT, 1))
        assertEquals("no road of theirs for it to stand on", setOf(Build.ROAD), alone.spots.map { it.build }.toSet())

        val along = rich.around(white, roads = listOf(3)).plays(rich.build(Build.KNIGHT, 1))
        assertEquals(setOf(Build.KNIGHT to white), along.spots.map { it.build to it.seat }.toSet())
        val placed = along.seconds(corner(4))
        assertEquals(Knight(white), placed.knightAt(4))
        assertEquals("never active, nor of use against the barbarians", emptyList<Move>(), placed.moves().filter { it == touched(4) })

        val strong = placed.plays(placed.build(Build.STRONG_KNIGHT, 1))
        assertEquals("Make a knight of another color strong too", strong.seenBy(me).ask)
        assertEquals(2, strong.seconds(corner(4)).knightAt(4)?.rank)

        val mighty = realm.improved(me, Area.POLITICS, 3).knight(1, me, rank = 2).knight(4, white, rank = 2).holds(me, "wool ore")
        assertEquals("and never a mighty one", Phase.Playing, mighty.plays(mighty.build(Build.MIGHTY_KNIGHT, 1)).phase)
    }

    @Test
    fun theMoverPlacesANeutralKnightThatItDrivesOff() {
        val met = realm.around(white, roads = listOf(3, 4)).knight(1, me, rank = 2).knight(2, white, isActive = false).run { around(white, roads = listOf(2)) }
        val driven = met.plays(Move.Play(corner(1), listOf(0), corner(2)))

        assertEquals("drives off a ${met.color(white).title.lowercase()} knight", driven.notice!!.text)
        assertEquals("Place the knight that you drove off", driven.seenBy(me).ask)
        assertEquals(Knight(white), driven.plays(Move.Play(Piles.placing(me), listOf(0), corner(5))).knightAt(5))
    }

    @Test
    fun aDeserterMayBeTheWeakestOfANeutralColorAndBringsItNothing() {
        val camp = realm.knight(3, white, rank = 2, isActive = false).knight(4, white, isActive = false).knight(5, orange, rank = 2, isActive = false).playing(Print.DESERTER)

        assertEquals(setOf(touched(4), touched(5)), camp.moves().toSet())
        val gone = camp.plays(touched(5))
        assertNull(gone.knightAt(5))
        assertEquals("one as strong, at rest", Knight(me, rank = 2), (gone.phase as Posting).knight)
        assertEquals(Phase.Playing, gone.plays(Move.Play(Piles.placing(me), listOf(0), corner(1))).phase)

        val both = camp.copy(phase = Phase.Playing).knight(2, other).playing(Print.DESERTER)
        assertEquals(setOf(touched(4), touched(5), Move.Point(other)), both.moves().toSet())
    }

    @Test
    fun aDiplomatMayTakeUpARoadOfANeutralColor() {
        val open = realm.around(white, roads = listOf(3)).playing(Print.DIPLOMAT)
        val theirs = open.routes.filterValues { it.seat == white }.keys.single()

        assertTrue(Piles.side(theirs).touched in open.moves())
        val gone = open.plays(Piles.side(theirs).touched)
        assertEquals("removes a ${open.color(white).title.lowercase()} road" to Phase.Playing, gone.notice!!.text to gone.phase)
        assertFalse(theirs in gone.routes)
    }

    @Test
    fun aKnightGivenUpBringsAsManyTokensAsItsRank() {
        val giving = realm.knight(1, me, rank = 3, isActive = false).knight(2, me).bargains()

        assertEquals("Touch a knight to give it up", giving.seenBy(me).ask)
        assertEquals(setOf(touched(1), touched(2), Say.back), giving.moves().toSet())
        assertEquals(listOf(8, 5) to null, giving.plays(touched(1)).run { tokens to knightAt(1) })
    }

    @Test
    fun aForcedTradeLeavesCommoditiesOutUnlessPaidForTwice() {
        val rich = realm.holds(me, "wool wool cloth").holds(other, "coin coin ore")
        val plain = rich.bargains().plays(Say.force)
        assertEquals(cards("wool wool cloth ore"), plain.hand(me))
        assertEquals("Give {1} 2 cards, but no commodity", plain.seenBy(me).ask)
        assertEquals(listOf(WOOL, WOOL), (plain.moves().single() as Move.Play).positions.map(plain.hand(me)::get).filter(WOOL::equals))
        assertTrue((plain.moves().single() as Move.Play).positions.none { plain.hand(me)[it].isCommodity })
        assertEquals("a city is a point more, so 2 a time", 3, plain.tokens[me.index])

        val none = realm.holds(me, "wool").holds(other, "coin").bargains()
        assertTrue("nobody is told what it has", none.moves().containsAll(listOf(Say.force, Say.forceAny)))
        assertEquals("finds no resources to trade for", none.plays(Say.force).notice!!.text)
        assertEquals(listOf(3, 5) to Phase.Playing, none.plays(Say.force).run { tokens to phase })

        val any = rich.bargains().plays(Say.forceAny)
        assertEquals(1, any.tokens[me.index])
        assertTrue(any.hand(me).count(COIN::equals) > 0)
        assertEquals(any.hand(me).indices.toList(), (any.moves().single() as Move.Play).positions)
        assertFalse("not on the island alone", Say.forceAny in Catan.start(2, Alone.rules, 1).copy(turn = me, phase = Phase.Playing).holds(other, "ore").bargains().moves())
    }

    @Test
    fun theFirstKnightBringsOneThatBothMoveAfterTheirOwn() {
        val open = two(Scenario.ATTACK).holds(me, "wool grain ore grain").run { copy(deck = listOf(Print.KNIGHTHOOD) + deck) }
        val (gate, next) = open.invasion.gates.toList()
        val mustered = open.plays(Move.Flip(Piles.deck, Piles.held(me))).plays(Move.Play(Piles.placing(me), listOf(0), Piles.path(gate)))
        assertEquals("Place a knight that you both move", mustered.seenBy(me).ask)

        val both = mustered.seconds(Piles.path(next))
        assertEquals(mapOf(gate to me, next to white), both.invasion.riders.mapValues { it.value.seat })
        assertEquals(Phase.Playing, both.phase)

        fun CatanState.from() = moves().filterIsInstance<Move.Play>().map { it.from }.toSet()
        fun CatanState.rides(from: Side) = plays(moves().first { it is Move.Play && it.from == Piles.path(from) })
        val riding = both.plays(endTurn)
        assertEquals("the mover's own first", setOf(Piles.path(gate)), riding.from())
        val own = riding.rides(gate)
        assertTrue(Piles.path(next) in own.from())
        assertFalse("nobody ends with it at the castle", endTurn in own.moves())
        val done = own.rides(next)
        assertTrue("and then no more of its own", own.invasion.riders.filterValues { it.seat == me }.keys.none { Piles.path(it) in done.from() })

        val theirs = done.copy(turn = other, phase = Phase.Playing).run { invaded { copy(riders = riders.mapValues { it.value.copy(ridden = 0) }) } }
        assertEquals("the other moves it too", theirs.invasion.riders.filterValues { it.seat == white }.keys.map(Piles::path).toSet(), theirs.plays(Say.ride).from())

        val second = both.copy(deck = listOf(Print.KNIGHTHOOD)).holds(me, "wool grain ore").plays(Move.Flip(Piles.deck, Piles.held(me)))
        assertEquals("only one", Phase.Playing, second.plays(second.moves().first()).phase)
    }

    @Test
    fun aSettlementForEachBringsTheBarbariansTwiceAndATokenMovesOne() {
        val open = two(Scenario.ATTACK).run { copy(phase = Seconding(Build.SETTLEMENT, then = Landing())) }

        assertEquals(Landing(times = 2), open.own.seconded(open.past, Build.SETTLEMENT).phase)
        assertEquals("but not for a road", Landing(), open.own.seconded(open.past, Build.ROAD).phase)
        assertEquals(6, open.copy(phase = Landing(times = 2)).unfolding.count { (it.phase as? Landing)?.numbers.orEmpty().isNotEmpty() })

        val camp = two(Scenario.ATTACK).run { invaded { copy(barbarians = barbarians.mapValues { 0 } + (barbarians.keys.first() to 3)) } }
        val (from, to) = camp.invasion.barbarians.keys.toList()
        val luring = camp.bargains().plays(Say.lure)
        assertEquals(camp.invasion.barbarians.size - 1, luring.moves().size)
        val moved = luring.plays(Move.Play(Piles.barbarians(from), listOf(2), Piles.barbarians(to)))
        assertEquals(listOf(2, 1, Phase.Playing, listOf(4, 5)), moved.run { listOf(invasion.barbarians[from], invasion.barbarians[to], phase, tokens) })
    }

    @Test
    fun theNeutralKnightNeverFallsAndRollsAThreeForPrisoners() {
        val open = two(Scenario.ATTACK)
        val hex = open.invasion.barbarians.keys.toList()[4]
        fun battle(barbarians: Int, vararg riders: Pair<Int, Seat>, seed: Long = 1) =
            open.copy(seed = seed).invaded { copy(barbarians = this.barbarians.mapValues { 0 } + (hex to barbarians), riders = riders.associate { (at, seat) -> hex.sides[at] to Rider(seat) }) }.plays(endTurn)

        val fallen = Catan.onward(battle(1, 2 to me, 5 to white).copy(dice = listOf(1)))!!
        assertEquals("on two sides that lie across from each other", setOf(white), fallen.invasion.riders.values.map { it.seat }.toSet())
        assertEquals(6 to 2, battle(2, 2 to me, 5 to white, 1 to me).let { before -> Catan.onward(before.copy(dice = listOf(1)))!!.run { tokens[me.index] to gold[me.index] - before.gold[me.index] } })

        val won = (1L..600L).count { seed -> battle(1, 0 to me, 3 to white, seed = seed).invasion.prisoners[me.index] == 1 }
        assertTrue("above a 3 half the time, and again on a 3: $won of 600", won in 320..400)

        val lost = (1L..60L).map { battle(1, 0 to me, 3 to white, seed = it) }.first { it.invasion.prisoners[me.index] == 0 }
        assertEquals(listOf(6, 2, 1), lost.run { listOf(tokens[me.index], gold[me.index], invasion.prisoners.drop(2).sum()) })
        assertEquals("${lost.color(white).title} takes 1 prisoner and {0} 2 gold and a token", lost.notice!!.text)
    }

    @Test
    fun halfTheTollOfNeutralRoadsGoesToTheOpponent() {
        val open = two(Scenario.WAGONS)
        val (corners, sides) = open.box.layout.land[9].run { corners to sides }
        val clear = open.copy(own = open.wagoning.copy(barbarians = emptySet()), routes = sides.take(4).associateWith { Laid(white, Build.ROAD) }).hauling(me, Wagon(corners[0]))
        fun CatanState.goes(to: Corner) = plays(Move.Play(Piles.stop(wagoning.wagons.getValue(me).at), listOf(0), Piles.stop(to)))

        val far = clear.plays(Say.drive).goes(corners[3])
        assertEquals("the bank has the larger half", listOf(2, 6), far.gold)
        assertEquals("moves a wagon and pays {1} 1 gold and the bank 2 gold", far.notice!!.text)
        assertEquals("no more or less by single steps", listOf(2, 6), (1..3).fold(clear.plays(Say.drive)) { state, at -> state.goes(corners[at]) }.gold)
        assertEquals(listOf(1, 7), far.goes(corners[4]).gold)
    }

    @Test
    fun aTokenComesWithASettlementByATradeHexAndMovesABarbarianToWhereNoRoadIs() {
        val open = two(Scenario.WAGONS)
        val plaza = open.island.plazas.values.flatten().first { open.island.isInland(it) && it.hexes.none(open.island.deserts::contains) }
        assertEquals(6, open.withBuilding(plaza).tokens[me.index])

        val road = open.island.sides.first { it !in open.wagoning.barbarians }
        val luring = open.hauling(me, Wagon(plaza)).laying(Build.ROAD, listOf(road), white).bargains().plays(Say.lure)
        assertEquals("Move a barbarian to a path without a road", luring.seenBy(me).ask)
        assertFalse(Piles.path(road) in luring.moves().map { (it as Move.Play).to })
        val moved = luring.plays(luring.moves().first())
        assertEquals(listOf(4, 5) to Phase.Playing, moved.tokens to moved.phase)
        assertEquals(GOLD, moved.hand(me).last())
    }
}
