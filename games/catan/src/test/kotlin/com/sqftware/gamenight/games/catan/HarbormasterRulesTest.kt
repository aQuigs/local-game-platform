package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Print
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HarbormasterRulesTest {
    private val rules = Alone.rules.with(Catan.harbormaster, true)
    private val open = Catan.start(3, rules, 1).copy(turn = me, phase = Phase.Playing, hasRolled = true)

    /** A corner at each harbor. */
    private val ports = open.island.harbors.keys.map { it.ends.first() }

    private fun CatanState.raises(at: Int) = holds(turn, "grain grain ore ore ore").run { plays(build(Build.CITY, Piles.corner(ports[at]))) }

    @Test
    fun aSettlementAtAHarborCountsOnceAndACityTwice() {
        val inland = open.island.corners.first { corner -> open.island.harbors.keys.none { corner in it.ends } }
        val town = open.with(ports[0] to me, inland to me)

        assertEquals(1, town.harborPoints(me))
        assertEquals(2, town.raises(0).harborPoints(me))
    }

    @Test
    fun theFirstWithThreeHasItUntilSomeoneHasMore() {
        val near = open.with(ports[0] to me, ports[1] to me, ports[3] to other, ports[4] to other)
        val first = near.raises(0)

        assertNull(near.withHarbormaster().harbormaster)
        assertEquals(me, first.harbormaster)
        assertEquals(5, first.publicPoints(me))
        assertTrue(first.seenBy(other).piles.single { it.id == Piles.played(me) }.pieces.single().toString() == Print.HARBORMASTER.word)

        val level = first.copy(turn = other).raises(3)
        assertEquals("as many are not enough", me, level.harbormaster)
        assertEquals(other, level.raises(4).harbormaster)
        assertEquals("its 2 points go with it", 3, level.raises(4).publicPoints(me))
    }

    @Test
    fun itTakesAPointMoreToWin() {
        assertEquals(listOf(10, 11), listOf(Alone.rules, rules).map { Catan.start(3, it, 1).winning })
        assertTrue(Catan.howToPlay(rules).first().says.contains("The first to 11 points"))
        assertNull("nobody has it where it is not played", open.copy(awards = Scenario.CATAN.awards).with(ports[0] to me, ports[1] to me).raises(0).harbormaster)
    }

    @Test
    fun whatIsConqueredCountsForNothing() {
        val raid = Catan.start(3, Scenario.ATTACK.told.with(Catan.harbormaster, true), 1).copy(turn = me, phase = Phase.Playing, hasRolled = true)
        val harbors = raid.island.harbors.keys.flatMap { it.ends }
        val shore = raid.invasion.barbarians.keys.first { hex -> harbors.any { it.hexes.filter(raid.island.land::contains) == listOf(hex) } }
        val port = harbors.first { it.hexes.filter(raid.island.land::contains) == listOf(shore) }
        val held = raid.with(port to me)

        assertEquals(1, held.harborPoints(me))
        assertEquals(0, held.massing(shore, HORDE - held.invasion.barbarians.getValue(shore)).harborPoints(me))
        assertEquals(13, raid.winning)
    }
}
