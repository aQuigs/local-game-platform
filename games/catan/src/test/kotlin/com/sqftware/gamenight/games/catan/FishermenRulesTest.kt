package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.with
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FishermenRulesTest {
    private fun fishing(players: Int = 3, rules: Rules = Scenario.FISHERMEN.told, seed: Long = 1) = tale(Scenario.FISHERMEN, players, seed, rules)

    private val open = fishing()

    private fun CatanState.catches(seat: Seat, vararg tokens: Int) = fished { copy(catches = catches.with(seat, tokens.toList())) }

    private fun CatanState.caught(seat: Seat = me) = fishery.catches[seat.index]

    private fun CatanState.pool(vararg tokens: Int) = fished { copy(pool = tokens.toList()) }

    private fun CatanState.notch(number: Int) = fishery.grounds.entries.first { it.value == number }.key

    private fun CatanState.city(corner: Corner, seat: Seat) = copy(buildings = buildings + (corner to Building(seat, isCity = true)))

    /** Once all that comes of these dice has. */
    private fun CatanState.rolled(one: Int, other: Int) = rolls(one, other).last()

    private val CatanState.lake get() = fishery.lakes.keys.first()

    /** A corner of the lake that no fishing ground reaches, as none ever does. */
    private val CatanState.shore get() = lake.corners.first()

    private fun ask(favor: Favor) = Piles.favor(favor).touched

    private fun swap(token: Int, seat: Seat = me) = Move.Play(Piles.fish(seat), listOf(token - 1), Piles.spent)

    private fun give(to: Seat) = Move.Play(Piles.boot(me), listOf(0), Piles.hand(to))

    @Test
    fun aLakeLiesInlandInPlaceOfEachDesertAndAFishingGroundAtEachNotchWithoutAHarbor() {
        // The two lands that meet at each, by their places from the top left. The book has the larger frame turned, with as many free
        val small = setOf(setOf(0, 1), setOf(6, 11), setOf(11, 15), setOf(16, 17), setOf(12, 16), setOf(0, 3))
        val large = setOf(setOf(0, 1), setOf(6, 11), setOf(11, 17), setOf(17, 22), setOf(27, 28), setOf(23, 27), setOf(3, 7), setOf(0, 3))

        for (players in 3..6) for (seed in 1L..20L) {
            val start = Catan.start(players, TradersBarbarians.rules, seed)
            val land = start.island.land.toList()
            val lakes = start.fishery.lakes

            assertEquals(emptyList<Any>(), start.island.deserts)
            assertEquals(LAKES.take(if (players > 4) 2 else 1), lakes.values.toList())
            assertEquals(lakes.keys, land.filterTo(mutableSetOf()) { start.island.terrain[it] == Terrain.LAKE })
            assertTrue(lakes.keys.all { lake -> lake.beside.all(land::contains) && lake !in start.island.numbers })
            assertEquals(land.size - lakes.size, start.island.numbers.size)
            assertNull("beside the board", start.robber)

            val grounds = start.fishery.grounds
            assertEquals(if (players > 4) large else small, grounds.keys.map { notch -> notch.hexes.filter(land::contains).map(land::indexOf).toSet() }.toSet())
            assertEquals(if (players > 4) listOf(4, 5, 5, 6, 8, 9, 9, 10) else listOf(4, 5, 6, 8, 9, 10), grounds.values.sorted())
            assertEquals(if (players > 4) listOf(1, 15, 15, 13) else listOf(1, 11, 10, 8), (BOOT..3).map { token -> start.fishery.pool.count(token::equals) })
        }

        assertNotEquals("their numbers are at random", fishing(seed = 1).fishery.grounds, fishing(seed = 2).fishery.grounds)
    }

    @Test
    fun aGroundsNumberGivesATokenToASettlementAtAnyOfItsThreeCornersAndTwoToACity() {
        val notch = open.notch(8)
        val (one, two) = open.island.shore(notch).map { it.other(notch) }
        val fished = open.pool(1, 2, 3, 1).with(one to me).city(two, other).rolled(4, 4)

        assertEquals("the roller draws first", listOf(1), fished.caught())
        assertEquals(listOf(2, 3), fished.caught(other))
        assertEquals(listOf(1), fished.fishery.pool)
        assertEquals(listOf(1), open.pool(1).with(notch to me).rolled(4, 4).caught())
        assertEquals(emptyList<Int>(), open.pool(1).with(notch to me).rolled(3, 3).caught())
        assertEquals("the lands give as well", fished.island.numbers.filterValues { it == 8 }.keys.sumOf { hex -> hex.corners.count { it == one } }, fished.hand(me).size)
    }

    @Test
    fun aLakeGivesFishOnItsFourNumbersUnlessTheRobberIsThere() {
        val settled = open.pool(3).with(open.shore to me)

        for ((one, two) in listOf(1 to 1, 1 to 2, 5 to 6, 6 to 6)) assertEquals(listOf(3), settled.rolled(one, two).caught())
        assertEquals(emptyList<Int>(), settled.rolled(2, 2).caught())
        assertEquals(emptyList<Int>(), settled.copy(robber = open.lake).rolled(1, 1).caught())

        val far = fishing(players = 5).run { fishery.lakes.keys.last().corners.first { corner -> lake !in corner.hexes }.let { pool(3).with(it to me) } }
        assertEquals(listOf(3), far.rolled(2, 2).caught())
        assertEquals(listOf(3), far.rolled(4, 6).caught())
        assertEquals(emptyList<Int>(), far.rolled(1, 1).caught())
    }

    @Test
    fun nobodyCatchesAnythingWhereThereAreTooFewTokensForEveryone() {
        val both = open.lake.corners.let { corners -> open.with(corners[0] to me, corners[2] to other) }
        val short = both.pool(2).rolled(1, 1)

        assertEquals(listOf(emptyList<Int>(), emptyList()), listOf(me, other).map { short.caught(it) })
        assertEquals("rolls 2 and there are too few fish for everyone", both.pool(2).copy(dice = listOf(1, 1)).lying().rolled(1, 1).notice!!.text)

        val spent = both.pool(2).fished { copy(spent = listOf(3)) }.rolled(1, 1)
        assertEquals("the spent ones are mixed again once the rest are gone", listOf(listOf(2), listOf(3)), listOf(me, other).map { spent.caught(it) })
        assertEquals(emptyList<Int>(), spent.fishery.spent)

        val last = open.with(open.shore to me).pool(3).fished { copy(spent = listOf(1, 1)) }.rolled(1, 1)
        assertEquals("before anyone spends the last of those", listOf(1, 1) to emptyList<Int>(), last.fishery.pool to last.fishery.spent)
    }

    @Test
    fun whoeverHasSevenTokensMaySwapOneForTheNextInstead() {
        val full = open.city(open.shore, me).catches(me, 1, 1, 1, 2, 2, 3, 3).pool(3, 2).rolled(1, 1)

        assertEquals(Swapping(setOf(me)), full.phase)
        assertEquals(setOf(swap(1), swap(2), swap(3), Say.no), full.moves().toSet())
        assertEquals(emptyList<Move>(), full.moves(other))

        val swapped = full.plays(swap(1))
        assertEquals("once, though a city is owed two", listOf(1, 1, 2, 2, 3, 3, 3), swapped.caught())
        assertEquals(listOf(1), swapped.fishery.spent)
        assertEquals(Phase.Playing, swapped.phase)
        assertEquals(full.caught(), full.plays(Say.no).caught())

        val nearly = open.city(open.shore, me).catches(me, 1, 1, 1, 2, 2, 3).pool(3, 2).rolled(1, 1)
        assertEquals("a city with room for one catches that, and may swap once", listOf(1, 1, 1, 2, 2, 3, 3), nearly.caught())
        assertEquals(Swapping(setOf(me)), nearly.phase)
        assertEquals("with nothing to swap for, it is over", Phase.Playing, open.with(open.shore to me).catches(me, 1, 1, 1, 1, 1, 1, 1).pool().rolled(1, 1).phase)
    }

    @Test
    fun severalWithSevenTokensSwapAtOnce() {
        val corners = open.lake.corners
        val both = open.with(corners[0] to me, corners[2] to other).catches(me, 1, 1, 1, 1, 1, 1, 1).catches(other, 2, 2, 2, 2, 2, 2, 2).pool(3, 3, 1).rolled(1, 1)

        assertEquals(setOf(me, other), both.phase.due)
        val first = both.plays(swap(2, other), other)
        assertEquals(Swapping(setOf(me)), first.phase)
        assertEquals(Phase.Playing, first.plays(Say.no).phase)
    }

    @Test
    fun fishBuyWhatTheCardSays() {
        val rich = open.catches(me, 1, 1, 2, 3).holds(other, "ore").with(open.shore to me)
        val hex = open.lake

        val without = rich.copy(robber = hex).plays(ask(Favor.ROBBER))
        assertNull(without.robber)
        assertEquals("spends 2 fish and the robber leaves", without.notice!!.text)
        assertEquals("with the fewest tokens", listOf(1, 1, 3), without.caught())
        assertEquals(listOf(2), without.fishery.spent)
        assertFalse("it is gone already", ask(Favor.ROBBER) in rich.moves())

        val robbed = rich.plays(ask(Favor.THEFT))
        assertEquals(1, robbed.hand(me).size)
        assertEquals(0, robbed.hand(other).size)
        assertEquals(setOf(other, third), rich.holds(third, "ore").plays(ask(Favor.THEFT)).moves().mapTo(mutableSetOf()) { (it as Move.Point).seat })
        assertFalse(ask(Favor.THEFT) in open.catches(me, 3).moves())

        val supplied = rich.plays(ask(Favor.SUPPLY))
        assertEquals("a card of any kind", Resource.RAW.map { Move.Flip(Piles.stack(it), Piles.hand(me)) }, supplied.moves())
        assertEquals("no card lies played for it", emptyList<Print>(), supplied.own.played(supplied, me))
        assertEquals(Phase.Playing, supplied.plays(supplied.moves().first()).phase)

        val roads = rich.plays(ask(Favor.ROAD))
        assertEquals(3, (roads.moves() - Say.done).size)
        val built = roads.plays(roads.moves().first())
        assertEquals(1, built.routes.size)
        assertEquals(Phase.Playing, built.phase)
        assertFalse("there is nowhere for one", ask(Favor.ROAD) in open.catches(me, 2, 3).moves())

        val learned = rich.plays(ask(Favor.DEVELOPMENT))
        assertEquals(listOf(rich.deck.first()), learned.heldBy(me))
        assertEquals(1, learned.bought)
        assertEquals(emptyList<Int>(), learned.caught())
    }

    @Test
    fun fishGiveNoChangeAndTheAppPaysWithWhatWastesTheLeast() {
        fun left(favor: Favor, vararg tokens: Int) = open.copy(robber = open.lake).holds(other, "ore").catches(me, *tokens).plays(ask(favor)).caught()

        assertEquals(emptyList<Int>(), left(Favor.ROBBER, 3))
        assertEquals(listOf(3), left(Favor.ROBBER, 1, 1, 3))
        assertEquals(listOf(2, 2), left(Favor.THEFT, 2, 2, 3))
        assertEquals(listOf(3), left(Favor.SUPPLY, 1, 3, 3))
        assertFalse(ask(Favor.SUPPLY) in open.catches(me, 3).moves())
    }

    @Test
    fun fishAreSpentByWhoeverMovesAndNotWhileAllBuild() {
        val rich = fishing(players = 5).catches(me, 2, 2).catches(Seat(3), 2, 2)

        assertTrue(ask(Favor.SUPPLY) in rich.moves())
        val early = rich.copy(hasRolled = false)
        assertTrue("before the roll too", early.plays(ask(Favor.SUPPLY)).run { Move.Roll(Piles.dice) in plays(moves().first()).moves() })
        val paired = rich.plays(endTurn)
        assertEquals(Seat(3), paired.turn)
        assertTrue("the paired player's part too", ask(Favor.SUPPLY) in paired.moves())

        val building = fishing(players = 5, TradersBarbarians.rules.with(Catan.allBuild, true)).catches(other, 2, 2).holds(other, "brick lumber").plays(endTurn)
        assertEquals(other, building.turn)
        assertFalse(ask(Favor.SUPPLY) in building.moves())
        assertEquals("and none looks as if it could be bought", setOf(0), building.seenBy(other).pile(Piles.favor(Favor.SUPPLY))!!.faded)
    }

    @Test
    fun whoeverHasTheOldBootNeedsAPointMore() {
        val caught = open.pool(BOOT, 1).with(open.shore to me).catches(me, 1, 1, 1, 1, 1, 1).rolled(1, 1)
        assertEquals(me, caught.fishery.boot)
        assertEquals("it takes up the draw, but is none of the seven", 6, caught.caught().size)
        assertEquals("catches the old boot", caught.notice!!.text)

        val city = open.city(open.shore, me).catches(me, 1, 1, 1, 1, 1, 1).pool(BOOT, 3, 2).rolled(1, 1)
        assertEquals("nor does it take the room of one", listOf(1, 1, 1, 1, 1, 1, 3) to Phase.Playing, city.caught() to city.phase)

        val swapped = open.with(open.shore to me).catches(me, 1, 1, 1, 1, 1, 1, 1).pool(BOOT, 3).rolled(1, 1).plays(swap(1))
        assertEquals("everyone is told, whichever way it came", "catches the old boot", swapped.notice!!.text)

        val corners = open.island.corners.toList()
        val ten = corners.take(5).fold(open) { state, corner -> state.city(corner, me) }
        assertTrue(ten.isOver)
        val booted = ten.fished { copy(boot = me) }
        assertFalse(booted.isOver)
        assertTrue(booted.with(corners[5] to me).isOver)
    }

    @Test
    fun theBootGoesToAnyoneWithAsManyPointsThatAllCanSee() {
        val corners = open.island.corners.toList()
        val booted = open.fished { copy(boot = me) }.with(corners[0] to me, corners[1] to other)

        assertEquals(listOf(give(other)), booted.moves().filterIsInstance<Move.Play>())
        assertEquals("You may give the old boot away", booted.seenBy(me).ask)
        val given = booted.plays(give(other))
        assertEquals(other, given.fishery.boot)
        assertEquals("gives {1} the old boot", given.notice!!.text)

        assertFalse("not before the roll", give(other) in booted.copy(hasRolled = false).moves())
        assertFalse("not to anyone with fewer", give(third) in booted.moves())
        assertFalse("a hidden point counts for nobody", give(other) in booted.city(corners[0], me).copy(held = booted.held.with(other, listOf(Print.LIBRARY))).moves())
    }

    @Test
    fun theLastSettlementOfASeatEarnsATokenIfThereAreFishByIt() {
        fun settled(corner: Corner, later: List<Seat> = emptyList()) = open.copy(phase = Phase.Placing(me, later)).places(Build.SETTLEMENT, Piles.corner(corner))
        val inland = open.island.corners.first { corner -> open.lake !in corner.hexes && corner.hexes.all(open.island.land::contains) }

        assertEquals(1, settled(open.notch(4)).fishery.run { catches[me.index].size + if (boot == me) 1 else 0 })
        assertEquals(1, settled(open.shore).fishery.run { catches[me.index].size + if (boot == me) 1 else 0 })
        assertEquals(open.fishery, settled(inland).fishery)
        assertEquals("not for the first", open.fishery, settled(open.notch(4), later = listOf(other, me)).fishery)
    }

    @Test
    fun theRobberComesInWithASevenOrAKnightAndMayGoToTheLake() {
        val seven = open.rolled(3, 4)
        fun moves(state: CatanState) = state.moves().filterIsInstance<Move.Play>().filter { it.from == Piles.robber }

        assertEquals(Phase.Robbing, seven.phase)
        assertEquals(open.island.land.size, moves(seven).size)
        val moved = seven.plays(Move.Play(Piles.robber, listOf(0), Piles.number(open.lake)))
        assertEquals(open.lake, moved.robber)
        assertEquals(Phase.Robbing, open.with(Print.KNIGHT).run { plays(Move.Play(Piles.held(me), listOf(0), Piles.played(me))) }.phase)

        val again = moved.copy(phase = Phase.Robbing).moves().first() as Move.Play
        assertEquals(Piles.number(open.lake), again.from)
    }

    @Test
    fun aFriendlyRobberWithNowhereToGoStaysBesideTheBoard() {
        val start = fishing(rules = TradersBarbarians.rules.with(Catan.friendly, true))
        // As many players as there are lands, for each of them to have no more than a settlement
        val poor = start.copy(buildings = start.island.land.mapIndexed { at, hex -> hex.corners.first() to Building(Seat(at)) }.toMap())

        assertEquals(Phase.Robbing, start.robbing().phase)
        assertEquals(Phase.Playing, poor.robbing().phase)
        assertNull(poor.robbing().robber)
    }

    @Test
    fun nobodyElseSeesWhatIsOnATokenButAllSeeHowManyAPlayerHas() {
        val rich = open.catches(me, 1, 3, 3)
        val own = rich.seenBy(me)
        val seen = rich.seenBy(other)

        assertEquals(listOf(1, 0, 2), own.pile(Piles.fish(me))!!.counts)
        assertNull(seen.pile(Piles.fish(me)))
        assertEquals(own.facts, seen.facts)
        assertEquals("nothing else tells them", open.catches(me, 2, 2, 2).seenBy(other), seen)
        assertEquals("3", seen.facts.single { it.label == "Tokens" && it.seats == setOf(me) }.value)

        val good = rich.with(open.shore to me).seenBy(me).run { Favor.entries.filter { pile(Piles.favor(it))!!.faded.isEmpty() } }
        assertEquals("gray where there is no robber to send away, and nobody to take a card from", listOf(Favor.SUPPLY, Favor.ROAD, Favor.DEVELOPMENT), good)
    }
}
