package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.GRAIN
import com.sqftware.gamenight.games.catan.Resource.ORE
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.endTurn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KnightsRulesTest {
    /** A city of the mover's at one corner, and roads from it to the next three. */
    private val open = realm().around(me, cities = listOf(0), roads = listOf(0, 1, 2))

    private fun CatanState.recruit(at: Int) = build(Build.KNIGHT, Piles.corner(hills.corners[at]))

    private fun act(from: Int, to: Int) = Move.Play(Piles.corner(hills.corners[from]), listOf(0), Piles.corner(hills.corners[to]))

    private val CatanState.acts get() = moves().filterIsInstance<Move.Play>().filter { Piles.isCorner(it.from) }

    @Test
    fun aKnightIsRecruitedOnAnyEmptyCornerThatARoadComesTo() {
        val rich = open.holds(me, "wool ore wool ore wool ore")
        val places = hills.corners.indices.filter { rich.recruit(it) in rich.moves() }

        assertEquals("not at the city, and next to each other as they like", listOf(1, 2, 3), places)
        val first = rich.plays(rich.recruit(1))
        assertEquals(Knight(me), first.knightAt(1))
        assertEquals("recruits a knight", first.notice!!.text)
        assertEquals("for all to see, whoever could put something there", listOf(first.token(Knight(me))), first.plays(endTurn).seenBy(other).pile(Piles.corner(hills.corners[1]))!!.pieces)
        assertEquals(4, first.hand(me).size)

        val second = first.plays(first.recruit(2))
        assertEquals(0, second.left(me, Build.KNIGHT))
        assertFalse("only 2 of each strength", second.recruit(3) in second.moves())
        assertFalse(rich.recruit(1) in rich.knight(1, other).moves())
    }

    @Test
    fun aKnightIsActivatedForAGrainAndActsFromTheNextTurnOn() {
        val idle = open.knight(1, me, isActive = false).holds(me, "grain grain")
        val active = idle.plays(touched(1))

        assertEquals(listOf(GRAIN), active.hand(me))
        assertEquals(1, active.strength(me))
        assertEquals(emptyList<Move>(), active.acts)
        assertFalse(touched(1) in idle.holds(me, "ore").moves())

        val later = active.plays(endTurn).copy(turn = me, hasRolled = true)
        assertEquals(listOf(act(1, 2), act(1, 3)), later.acts)
        assertEquals(emptyList<Move>(), later.copy(hasRolled = false).acts)

        val moved = later.plays(act(1, 3))
        assertEquals(false, moved.knightAt(3)?.isActive)
        assertNull(moved.knightAt(1))
        assertEquals("activated again, it can't act again", emptyList<Move>(), moved.plays(touched(3)).acts)
    }

    @Test
    fun aKnightGoesAlongItsOwnRoadsPastNothingOfAnyoneElses() {
        val on = open.around(me, roads = listOf(3)).knight(1, me)

        assertEquals(listOf(2, 3, 4), hills.corners.indices.filter { act(1, it) in on.acts })
        assertEquals("past its own", listOf(3, 4), hills.corners.indices.filter { act(1, it) in on.knight(2, me).copy(hasRolled = true).acts })
        assertEquals("not past another's", listOf(2), hills.corners.indices.filter { act(1, it) in on.knight(3, other).acts })
        assertEquals(listOf(2), hills.corners.indices.filter { act(1, it) in on.with(hills.corners[3] to other).acts })
    }

    @Test
    fun aStrongerKnightDrivesAWeakerOneOffToWhereItsOwnRoadsLead() {
        val met = open.knight(1, me, rank = 2).knight(3, other)

        assertFalse("no weaker one", act(1, 3) in met.knight(3, other, rank = 2).acts)
        assertNull("with nowhere to go it is gone", met.plays(act(1, 3)).run { realm.knights.values.singleOrNull { it.seat == other } })

        val one = met.around(other, roads = listOf(3)).plays(act(1, 3))
        assertEquals(Knight(other, isActive = true), one.knightAt(4))
        assertEquals(Knight(me, rank = 2), one.knightAt(3))
        assertEquals(Phase.Playing, one.phase)

        val more = met.around(other, roads = listOf(3, 4)).plays(act(1, 3))
        assertEquals(setOf(other), more.owing)
        assertEquals("Your knight is driven off: move it", more.seenBy(other).ask)
        assertEquals("", more.seenBy(me).ask)
        assertEquals(emptyList<Move>(), more.moves(me))
        assertEquals("active, as it was", more.token(Knight(other, isActive = true)), more.seenBy(other).pile(Piles.placing(other))!!.pieces.single())
        val fled = more.plays(Move.Play(Piles.placing(other), listOf(0), Piles.corner(hills.corners[5])), other)
        assertEquals(Knight(other, isActive = true), fled.knightAt(5))
        assertEquals(me to Phase.Playing, fled.turn to fled.phase)
    }

    @Test
    fun aKnightBesideTheRobberDrivesItAwayOnceTheBarbariansHaveLanded() {
        val beside = open.knight(1, me).copy(robber = hills).with(hills.corners[4] to other).holds(other, "ore")
        val drive = Move.Play(Piles.corner(hills.corners[1]), listOf(0), Piles.number(hills))

        assertFalse(drive in beside.moves())
        val driving = beside.landed().plays(drive)
        assertEquals(Phase.Robbing, driving.phase)
        assertEquals(false, driving.knightAt(1)?.isActive)

        val robbed = driving.plays(driving.moves().first { (it as Move.Play).to == Piles.number(hills.beside.first { hex -> hills.corners[4] in hex.corners }) })
        assertEquals(listOf(ORE), robbed.hand(me))
        assertFalse("only beside it", drive in beside.landed().copy(robber = hills.beside.first { hills.corners[1] !in it.corners }).moves())
    }

    @Test
    fun eachKnightIsPromotedOnceATurnAndToAMightyOneOnlyWithAFortress() {
        val rich = open.knight(1, me).holds(me, "wool ore wool ore")
        val stronger = rich.build(Build.STRONG_KNIGHT, Piles.corner(hills.corners[1]))
        val mightier = rich.build(Build.MIGHTY_KNIGHT, Piles.corner(hills.corners[1]))
        val strong = rich.plays(stronger)

        assertEquals(Knight(me, rank = 2, isActive = true, isPromoted = true), strong.knightAt(1))
        assertEquals("the basic one is back in its supply", 2 to 1, strong.left(me, Build.KNIGHT) to strong.left(me, Build.STRONG_KNIGHT))
        assertTrue("it can still act", strong.acts.isNotEmpty())
        assertFalse(mightier in strong.improved(me, Area.POLITICS, 3).moves())

        val later = rich.knight(1, me, rank = 2)
        assertFalse(mightier in later.improved(me, Area.POLITICS, 2).moves())
        assertEquals(3, later.improved(me, Area.POLITICS, 3).plays(mightier).knightAt(1)?.rank)
        assertFalse("none left", stronger in rich.knight(2, me, rank = 2).knight(3, me, rank = 2).moves())
    }

    @Test
    fun aKnightKeepsOthersFromBuildingThereAndBreaksTheirRoad() {
        val theirs = open.around(other, roads = listOf(3, 4)).copy(turn = other, buildings = emptyMap()).holds(other, "brick lumber wool grain").with(hills.corners[5] to third)

        assertTrue(hills.corners[3] in theirs.settlementCorners(other))
        assertFalse(hills.corners[3] in theirs.knight(3, me).settlementCorners(other))
        assertFalse("nor its own", hills.corners[3] in theirs.knight(3, other).settlementCorners(other))
        assertTrue("one beside it does not", hills.corners[3] in theirs.knight(4, me).settlementCorners(other))

        val beyond = hills.corners[3].let { at -> theirs.island.sidesAt(at).single { it !in hills.sides } }
        assertTrue(beyond in theirs.openSides(other, Build.ROAD))
        assertFalse(beyond in theirs.knight(3, me).openSides(other, Build.ROAD))
    }

    @Test
    fun aKnightThatComesOrGoesMayMoveTheLongestRoad() {
        val long = open.copy(routes = emptyMap()).around(other, roads = listOf(0, 1, 2, 3, 4)).copy(buildings = emptyMap()).withLongestRoad()
        assertEquals(other, long.longest)

        val broken = long.knight(2, me).withLongestRoad()
        assertNull(broken.longest)
        assertEquals(3, broken.longestRoad(other))
        val spur = broken.island.sidesAt(hills.corners[2]).single { it !in hills.sides }
        val gone = broken.copy(routes = broken.routes + (spur to Laid(me, Build.ROAD))).plays(Move.Play(Piles.corner(hills.corners[2]), listOf(0), Piles.corner(spur.other(hills.corners[2]))))
        assertEquals("whole again, on another's turn", other, gone.longest)
    }

    @Test
    fun aBuilderBetweenTurnsActivatesKnightsButDoesNotActWithThem() {
        val part = realm(5).copy(allBuild = true).around(me, cities = listOf(0), roads = listOf(0, 1, 2)).copy(partIn = third).knight(1, me).knight(2, me, isActive = false).holds(me, "grain").with(Print.WARLORD)

        assertEquals(emptyList<Move>(), part.acts)
        assertTrue(touched(2) in part.moves())
        assertFalse(part.card in part.moves())
        assertTrue("one card is enough for that", part.copy(turn = third, partIn = null).turnOver().run { hand(me).size == 1 && turn == me })
    }
}
