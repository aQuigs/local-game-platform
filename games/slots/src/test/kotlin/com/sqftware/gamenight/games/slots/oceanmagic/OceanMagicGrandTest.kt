package com.sqftware.gamenight.games.slots.oceanmagic

import com.sqftware.gamenight.games.slots.Key
import com.sqftware.gamenight.games.slots.Machine
import com.sqftware.gamenight.table.leaveToCiWhenQuick
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** That it plays as films of the machine show, but for where it was made to pay back as Ocean Magic does, as [OceanMagicGrand] tells. */
class OceanMagicGrandTest {
    private fun check(wager: Wager): Tally {
        leaveToCiWhenQuick()
        val tally = OceanMagicGrand.played(wager, spins = 400_000, seed = 7)
        val back = tally.paid.toDouble() / tally.spins / wager.cost

        assertTrue("$back paid back", back in 0.86..0.95)
        // Twice in some 580 spins in films, and three chests once in 631
        assertTrue("free games every ${tally.every(tally.bonuses)}", tally.every(tally.bonuses) in 450.0..800.0)

        return tally
    }

    @Test
    fun withTheBoostItBlowsAndPaysAsInFilms() {
        val tally = check(Wager(times = 1, isBoosted = true))

        assertEquals("bubbles on the screen", 2.72, tally.bubbles.toDouble() / tally.spins, 0.3)
        assertEquals("the horn every so often", 0.19, tally.horns.toDouble() / tally.spins, 0.03)
        assertEquals("big bubbles in a spin", 0.015, tally.big.toDouble() / tally.spins, 0.004)
    }

    @Test
    fun withoutTheBoostItPaysAsWithIt() {
        val tally = check(Wager(times = 1, isBoosted = false))

        assertEquals(0 to 0, tally.horns to tally.big)
    }

    @Test
    fun theFirstFreeGameStartsWithBubblesUnderTwoReels() {
        val random = Random(1)
        var machine: Machine = OceanMagicGrand.machine(random)
        while (machine.screen.free == null) {
            machine = if (machine.isRunning) machine.ticked(random) else machine.pressed(if (machine.screen.bonus != null) Key.Bubble else Key.Spin, credits = 1_000_000, random)
            if (machine.owed != null) machine = machine.paid()
        }

        assertEquals(2, machine.screen.bubbles.rose.size)
    }
}
