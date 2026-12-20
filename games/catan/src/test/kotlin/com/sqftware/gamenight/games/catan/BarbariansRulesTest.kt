package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.ORE
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.with
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BarbariansRulesTest {
    /** A city of each of the first two, and the ship a space from landing. */
    private val near = realm().around(me, cities = listOf(0)).around(other, cities = listOf(2)).ruled { copy(ship = VOYAGE - 1) }

    /** After a roll of 12, which no land here gives anything on, with a ship. */
    private fun CatanState.landing() = rolls(6, 6, 1)

    private fun CatanState.isCity(at: Int) = buildings.getValue(hills.corners[at]).isCity

    @Test
    fun theirShipComesASpaceCloserWithEachShipRolledAndLandsWithTheSeventh() {
        val start = realm()
        assertEquals(1, start.landing().last().realm.ship)
        assertEquals(0, start.rolls(6, 6, 4).last().realm.ship)
        assertEquals(0, start.realm.ship)

        val steps = near.landing()
        assertEquals(listOf(Phase.Rolled, Landed, Yielding, Phase.Playing), steps.map { it.phase })
        assertEquals("The barbarians land, 2 strong, against 0", steps[1].notice!!.text)
        assertEquals(VOYAGE, steps[1].realm.ship)
        assertEquals(0 to true, steps.last().realm.run { ship to hasLanded })
    }

    @Test
    fun whoeverGivesTheLeastLosesACity() {
        val lost = near.knight(4, me).landing().last()

        assertTrue(lost.isCity(0))
        assertFalse(lost.isCity(2))
        assertEquals("The barbarians win: {1} loses a city", lost.notice!!.text)
        assertEquals("both alike", listOf(false, false), near.landing().last().run { listOf(isCity(0), isCity(2)) })
        assertEquals("both alike", listOf(false, false), near.around(third, cities = listOf(4)).knight(1, me).knight(3, other).landing().last().run { listOf(isCity(4), !isCity(0)) })
        assertFalse(lost.realm.knights.values.any { it.isActive })
    }

    @Test
    fun aMetropolisIsNeverLostNorItsSeatCountedAmongTheWeakest() {
        val safe = near.ruled { copy(metropolises = mapOf(Area.TRADE to hills.corners[0])) }
        val lost = safe.knight(4, other).landing().last()

        assertEquals(listOf(true, false), listOf(lost.isCity(0), lost.isCity(2)))
        val all = safe.ruled { copy(metropolises = metropolises + (Area.SCIENCE to hills.corners[2])) }.landing().last()
        assertEquals(near.buildings, all.buildings)
    }

    @Test
    fun aSeatWithMoreCitiesChoosesWhichItLosesWithItsWalls() {
        val two = near.around(me, cities = listOf(0, 4)).knight(1, other).ruled { copy(walls = setOf(hills.corners[4])) }
        val choosing = two.landing().last()

        assertEquals(Pillaging(setOf(me)), choosing.phase)
        assertEquals("Choose which city you lose", choosing.seenBy(me).ask)
        assertEquals(listOf(touched(0), touched(4)), choosing.moves())
        val chosen = choosing.plays(touched(4))
        assertFalse(chosen.isCity(4))
        assertEquals(emptySet<Corner>(), chosen.realm.walls)
        assertEquals("the lands then give what they do", Yielding, chosen.phase)
    }

    @Test
    fun aCityFallsOnItsSideWhereNoSettlementIsLeftAndIsTheNextToRise() {
        val settled = near.island.corners.filter { it !in hills.corners }.take(5).associateWith { Building(me) }
        val fallen = near.copy(buildings = near.buildings + settled).knight(4, other).landing().last()
        val toppled = fallen.buildings.getValue(hills.corners[0])

        assertEquals(Building(me, isToppled = true), toppled)
        assertEquals("not a city for the barbarians", 1, fallen.barbarians)
        assertEquals(0 to 4, fallen.left(me, Build.SETTLEMENT) to fallen.left(me, Build.CITY))
        assertEquals(setOf(hills.corners[0]), fallen.cityCorners)
        val risen = fallen.copy(phase = Phase.Playing).holds(me, "grain grain ore ore ore").run { plays(build(Build.CITY, Piles.corner(hills.corners[0]))) }
        assertEquals(Building(me, isCity = true), risen.buildings[hills.corners[0]])
        assertEquals(3, risen.left(me, Build.CITY))
    }

    @Test
    fun whoeverGivesTheMostAloneDefendsCatan() {
        val held = near.knight(4, me, rank = 2).knight(3, other).landing().last()

        assertEquals("as strong is enough", 2, near.knight(4, me, rank = 2).landing().last().barbarians)
        assertEquals(listOf(listOf(Print.DEFENDER), emptyList(), emptyList()), held.realm.laid)
        assertEquals(3, held.points(me))
        assertEquals("is the Defender of Catan", held.notice!!.text)
        assertTrue("an inactive one is no help", near.knight(4, me, rank = 3, isActive = false).landing().last().realm.laid.all { it.isEmpty() })
    }

    @Test
    fun thoseWhoGiveAsMuchAsEachOtherEachDrawAnyCardInTurn() {
        val tied = near.knight(4, me).knight(3, other).copy(turn = other).landing().last()
        assertEquals(Rewarding(listOf(other, me)), tied.phase)
        assertEquals(Area.entries.map { Move.Flip(Piles.deck(it), Piles.held(other)) }, tied.moves(other))
        assertEquals(emptyList<Move>(), tied.moves(me))

        val drawn = tied.plays(Move.Flip(Piles.deck(Area.SCIENCE), Piles.held(other)), other)
        assertEquals(setOf(me), drawn.owing)
        val done = drawn.plays(Move.Flip(Piles.deck(Area.SCIENCE), Piles.held(me)), me)
        assertEquals(Yielding, done.phase)
        assertEquals(2, done.held.flatten().size + done.realm.laid.flatten().size)

        assertEquals("nobody did anything", Phase.Playing, realm().ruled { copy(ship = VOYAGE - 1) }.landing().last().phase)
    }

    @Test
    fun nobodyMovesTheRobberBeforeTheyHaveLandedOnce() {
        val seven = near.ruled { copy(ship = 0) }.holding(me, List(8) { ORE }).holds(other, "ore")
        val giving = seven.rolls(3, 4, 1).last()

        assertEquals(mapOf(me to 4), (giving.phase as Phase.Discarding).owed)
        assertEquals(Phase.Playing, CitiesKnights.onward(giving.plays(Move.Play(Piles.hand(me), listOf(0, 1, 2, 3), Piles.setOut(me), most = 4)))!!.phase)
        assertEquals("on the very turn that they do", Phase.Robbing, near.rolls(3, 4, 1).last().phase)
        assertFalse(seven.isPlayable(Print.BISHOP))
    }

    @Test
    fun aFifthCardGoesBackAtOnceOnAnothersTurnAndAtTheEndOnOnesOwn() {
        val four = near.ruled { copy(ship = 0) }.improved(other, Area.TRADE, 1).improved(me, Area.TRADE, 1).run { copy(held = held.with(other, List(4) { Print.MERCHANT }).with(me, List(4) { Print.MERCHANT })) }
        val five = four.ruled { copy(decks = decks + (Area.TRADE to List(3) { Print.MERCHANT_FLEET })) }.rolls(6, 1, 4).last()

        assertEquals(Returning(setOf(other), then = Yielding), five.phase)
        assertEquals("Put a card back: you may keep 4", five.seenBy(other).ask)
        val back = five.plays(Move.Play(Piles.held(other), listOf(0), Piles.deck(Area.TRADE)), other)
        assertEquals(listOf(Print.MERCHANT_FLEET, Print.MERCHANT), back.realm.decks[Area.TRADE])
        assertEquals(4, back.heldBy(other).size)

        val mine = CitiesKnights.onward(back)!!
        assertEquals(5, mine.heldBy(me).size)
        assertEquals("End your turn with 4 progress cards", mine.seenBy(me).ask)
        val ending = mine.plays(endTurn)
        assertEquals(me to Returning(setOf(me), then = null), ending.turn to ending.phase)
        assertEquals(other to Phase.Playing, ending.plays(Move.Play(Piles.held(me), listOf(4), Piles.deck(Area.TRADE))).run { turn to phase })
    }
}
