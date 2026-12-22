package com.sqftware.gamenight.games.slots.oceanmagic

import com.sqftware.gamenight.games.slots.Key
import com.sqftware.gamenight.games.slots.Machine
import com.sqftware.gamenight.table.SlotScreen
import com.sqftware.gamenight.table.SlotScreen.Bubbles
import com.sqftware.gamenight.table.SlotScreen.Reel
import com.sqftware.gamenight.table.leaveToCiWhenQuick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** That it plays as the machine it is of, by IGT's own figures and what films of it show. */
class OceanMagicTest {
    private val plain = Wager(times = 1, isBoosted = false)
    private val boosted = Wager(times = 1, isBoosted = true)

    /** What came of many [spins] in a row, with every free game that those led to. */
    private class Tally(var spins: Int = 0, var wins: Int = 0, var bonuses: Int = 0, var paid: Long = 0)

    private fun play(wager: Wager, spins: Int, seed: Int): Tally {
        val random = Random(seed)
        val tally = Tally()
        var machine: Machine = OceanMagic.machine(random)
        if (machine.bet != wager.cost || !wager.isBoosted) machine = machine.pressed(Key.Bet(OceanMagic.wagers.indexOf(wager)), credits = 0, random)

        repeat(spins) {
            machine = machine.pressed(Key.Spin, credits = wager.cost, random)
            tally.spins++
            if (machine.screen.pays > 0) tally.wins++
            var isBonus = false
            while (machine.owed == null) {
                isBonus = isBonus || machine.screen.bonus != null
                machine = if (machine.isRunning) machine.ticked(random) else machine.pressed(Key.Bubble, credits = 0, random)
            }
            if (isBonus) tally.bonuses++
            tally.paid += checkNotNull(machine.owed)
            machine = machine.paid()
        }

        return tally
    }

    private fun check(wager: Wager, winsIn: ClosedFloatingPointRange<Double>) {
        leaveToCiWhenQuick()
        val tally = play(wager, spins = 400_000, seed = 7)
        val back = tally.paid.toDouble() / tally.spins / wager.cost

        assertTrue("a win every ${tally.spins.toDouble() / tally.wins}", tally.spins.toDouble() / tally.wins in winsIn)
        assertTrue("free games every ${tally.spins / tally.bonuses}", tally.spins / tally.bonuses in 400..560)
        // IGT's sheet has from 85% to 96%
        assertTrue("$back paid back", back in 0.86..0.95)
    }

    @Test
    fun withTheBoostItWinsAndPaysAsOftenAsTheRealOne() = check(boosted, winsIn = 2.3..2.62)

    @Test
    fun withoutTheBoostItWinsAndPaysAsOftenAsInFilms() = check(plain, winsIn = 2.4..2.7)

    private fun screen(windows: List<String>, vararg bubbles: Int, wager: Wager = plain) = OceanMagic.stopped(windows.map { Reel(it, at = 0, from = it) }, Water(bubbles.toList()), Bubbles(), wager)

    private fun SlotScreen.best() = lines.firstOrNull()?.run { Triple(line, count, pays) }

    /** Reels that nothing wins on, with a logo in the middle. */
    private val quiet = listOf("STGF", "JYLH", "FRLT", "HGSY", "TJRS")

    @Test
    fun aLineWinsWithEnoughAlikeFromTheLeft() {
        assertEquals(0, screen(quiet).pays)
        assertEquals(Triple(1, 3, 10), screen(listOf("TSGF", "JSLH", "FSRT", "HGFY", "TJRY")).best())
        assertEquals(Triple(1, 5, 100), screen(listOf("TSGF", "JSLH", "FSRT", "HSFY", "TSRY")).best())
        assertEquals(Triple(1, 2, 5), screen(listOf("TLGF", "JLFH", "FSRT", "HGSY", "TJRY")).best())
        assertEquals(0, screen(listOf("TJGF", "JSLH", "FSRT", "HSFY", "TSRY")).pays)
    }

    @Test
    fun theBoostPaysLessForTheBestAndTheLeast() {
        val logos = List(5) { "TLGF" }
        val stars = listOf("TYGF", "JYLH", "FYRT", "HGSJ", "TJRS")

        assertEquals(300 to 250, screen(logos).lines.first().pays to screen(logos, wager = boosted).lines.first().pays)
        assertEquals(5 to 0, screen(stars).pays to screen(stars, wager = boosted).pays)
        assertEquals(20 * 300, screen(logos, wager = Wager(times = 20, isBoosted = false)).lines.first().pays)
    }

    @Test
    fun aBubbleStandsForAnyThatWinButNotForAChest() {
        assertEquals(Triple(1, 3, 10), screen(listOf("TSGF", "JYRH", "FSRT", "HGFY", "TJRY"), 6).best())
        assertEquals(0, screen(listOf("TCGF", "JCRH", "FSRT", "HGFY", "TJRY"), 7).lines.count { it.line == 1 })
    }

    @Test
    fun aBubbleOnALogoTurnsAllAroundItWild() {
        val burst = screen(quiet, 12)

        assertEquals(listOf(12), burst.bubbles.bursts)
        assertEquals(listOf(6, 7, 8, 11, 12, 13, 16, 17, 18), burst.wilds)
        assertEquals("in a corner", listOf(0, 1, 5, 6), screen(listOf("LTGF", "JYSH", "FRST", "HGSY", "TJRS"), 0).wilds)
    }

    @Test
    fun bubblesRiseARowASpinAndEachBetKeepsItsOwn() {
        val random = Random(3)
        val (after, seen) = Water(bubbles = listOf(17, 6, 2), next = listOf(4)).risen(OceanMagic.tides.of(plain, isFree = false), OceanMagic.grid, random)

        assertEquals(listOf(12, 1, 19), after.bubbles)
        assertEquals(listOf(17, 6, 2) to listOf(4), seen.before to seen.rose)

        val machine = OceanMagic.machine(random)
        val dearer = machine.pressed(Key.Bet(6), credits = 1_000, random)
        assertEquals(machine.screen.bubbles, dearer.pressed(Key.Bet(5), credits = 1_000, random).screen.bubbles)
        assertEquals(100 to 200, machine.bet to dearer.bet)
    }

    @Test
    fun theReelsStopWhereTheyWouldHaveOnceTheyAreHurried() {
        val random = Random(5)
        val turning = OceanMagic.machine(random).pressed(Key.Spin, credits = 1_000, random)
        val stopped = turning.pressed(Key.Stop, credits = 900, random)

        assertEquals(turning.screen.copy(isHurried = true), stopped.screen)
        assertTrue(stopped.screen.times!!.stood < turning.screen.times!!.stood)
        assertTrue(Key.Stop !in stopped.keys(1_000))
    }
}
