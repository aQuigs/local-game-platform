package com.sqftware.gamenight.games.slots.redhot

import com.sqftware.gamenight.games.slots.Key
import com.sqftware.gamenight.games.slots.Machine
import com.sqftware.gamenight.table.MoneyReels
import com.sqftware.gamenight.table.MoneyReels.Companion.BONUS
import com.sqftware.gamenight.table.SlotScreen.FreeGames
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripleRedHotTest {
    private val five = TripleRedHot.standing(TripleRedHot.bets.first(), at = listOf(0, 0, 0), credits = 95)

    /** Every way that its reels can stop, with how likely that is. */
    private fun stops(): Sequence<Pair<List<Int>, Double>> = sequence {
        val (first, second, third) = TripleRedHot.often.map { reel -> reel.map { it.toDouble() / reel.sum() } }
        for ((one, often) in first.withIndex()) for ((two, next) in second.withIndex()) for ((three, last) in third.withIndex()) {
            yield(listOf(one, two, three).map { (it - 1).mod(first.size) } to often * next * last)
        }
    }

    @Test
    fun itPaysBackWhatIgtStates() {
        val all = stops().map { (at, often) -> TripleRedHot.spun(at, five) to often }.toList()
        val bonus = all.filter { it.first.isBonus }.sumOf { it.second }
        val pays = all.sumOf { (spun, often) -> spun.pays * often }
        val top = all.sumOf { (spun, often) -> spun.lines.count { it.pays == TOP } * TOP * often }
        val times = TripleRedHot.times.withIndex().sumOf { (at, often) -> (at + 2) * often } / 1_000.0
        val games = FREE * bonus / (1 - FREE * bonus)
        val back = (pays + games * (top + (pays - top) * times)) / 5

        assertEquals("a bonus every so many spins", 74.3, 1 / bonus, .1)
        assertEquals("a win every so many spins", 2.61, 1 / all.filter { it.first.pays > 0 }.sumOf { it.second }, .01)
        assertEquals(.9613, back, .0005)
    }

    @Test
    fun aLinePaysAsItsPaytableSays() {
        val pays = listOf("TTT", "333", "222", "111", "bbb", "www", "3b1", "2T2", "TT3", "T-T", "T*T", "-T-", "T21", "wTT", "*T1", "***", "1-1")

        assertEquals(listOf(20_000, 150, 80, 40, 25, 20, 5, 240, 1_350, 10, 10, 2, 15, 180, 2, 0, 0), pays.map(TripleRedHot::pays))
        assertEquals("but for three wilds, all of it is worth more in a free game", listOf(20_000, 1_050, 14), listOf("TTT", "333", "-T-").map { TripleRedHot.pays(it, times = 7) })
    }

    @Test
    fun aSpinPaysEachOfItsLinesForWhatIsBetOnThem() {
        // 2 on the middle row of the first, T on that of the others, with a blank over and under each
        val at = TripleRedHot.rings.zip("2TT".toList()) { ring, letter -> ring.indexOf(letter) - 1 }
        val bet = TripleRedHot.bets.last()
        val spun = TripleRedHot.spun(at, TripleRedHot.standing(bet, at, credits = 0))

        assertEquals(720 * 5, spun.lines.first().pays)
        assertEquals("the middle one, and those from corner to corner by the one wild there", listOf(1, 4, 5), spun.lines.map { it.line })
        assertEquals(spun.lines.sumOf { it.pays }, spun.pays)
    }

    private fun Machine.ticking() = generateSequence(this) { it.ticked(Random(0)) }

    private val Machine.shown get() = screen as MoneyReels

    /** One that this seed first has a bonus on, as its reels set off. */
    private fun winning(seed: Int): Machine {
        val random = Random(seed)

        return generateSequence { TripleRedHot.machine(random).pressed(Key.Spin, credits = 100, random) }.first { it.shown.isBonus }
    }

    /** All that it shows from a spin that wins free games until it is idle, with its player quick or not. */
    private fun played(seed: Int, isQuick: Boolean): List<Machine> {
        val random = Random(seed)

        return generateSequence(winning(seed)) { machine ->
            val key = machine.keys(100).singleOrNull { it == Key.Start || isQuick }

            when {
                !machine.shown.isInBonus -> null
                key != null -> machine.pressed(key, credits = 100, random)
                machine.isRunning -> machine.ticked(random)
                else -> machine.paid()
            }
        }.toList()
    }

    private val MoneyReels.isInBonus get() = free == null || free?.isOver == false

    @Test
    fun aBonusLeadsToFreeGamesThatAreAllPaidInTheEndOnly() {
        for (seed in 1..60) for (isQuick in listOf(false, true)) {
            val steps = played(seed, isQuick)
            val total = steps.last()
            val games = steps.map { it.shown }.filter { it.spins.isNotEmpty() }.distinctBy { it.free?.played }

            assertTrue("nothing is owed before that", steps.dropLast(1).all { it.owed == null && !it.isIdle })
            assertEquals(games.sumOf { it.pays }, total.shown.pays)
            assertEquals(FreeGames(games.size - 1, games.size - 1, isOver = true, times = games.last().free!!.times), total.shown.free)
            assertEquals("each that wins more does, and so does the spin itself", FREE * games.count { it.isBonus }, games.size - 1)
            assertTrue(games.drop(1).all { it.free!!.times in 2..7 })
            assertEquals("and its credits stay as they are until then", 1, steps.distinctBy { it.shown.credits }.size)
        }
    }

    @Test
    fun itWaitsForItsPlayerToStartTheFreeGames() {
        val won = winning(seed = 1).ticking().first { it.shown.free != null }
        val waiting = won.ticking().first { !it.isRunning }

        assertEquals(FreeGames(played = 0, of = FREE), waiting.shown.free)
        assertEquals(setOf(Key.Start), waiting.keys(credits = 100))
        assertNull(waiting.owed)
        assertFalse(waiting.isIdle)

        val started = waiting.pressed(Key.Start, credits = 0, Random(1))
        assertEquals(1, started.shown.free?.played)
        assertEquals("which costs nothing", won.shown.credits, started.shown.credits)
        assertEquals(setOf(Key.Stop), started.keys(credits = 0))
    }

    @Test
    fun theLastReelIsAwaitedOnlyBehindTwoBonuses() {
        for ((at) in stops().take(4_000)) {
            val spun = TripleRedHot.spun(at, five)
            val isAwaited = (0..1).all { BONUS in spun.column(it, at[it]) }

            assertEquals(if (isAwaited) 6_500 else 2_650, spun.rests)
        }
    }

    @Test
    fun whatIsWonIsCountedForAsLongAsIsSaidAndTheFreeGameLastsUntilThen() {
        val random = Random(1)
        val inBonus = five.copy(free = FreeGames(played = 2, of = FREE, times = 5))

        for (set in listOf(five, inBonus)) for (spun in List(500) { TripleRedHot.spun(set, random) }) {
            assertTrue(spun.millis >= spun.done)
            assertEquals(spun.pays > 0, spun.counts > 0)
        }
    }
}
