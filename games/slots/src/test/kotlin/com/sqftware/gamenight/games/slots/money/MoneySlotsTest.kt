package com.sqftware.gamenight.games.slots.money

import com.sqftware.gamenight.games.slots.Key
import com.sqftware.gamenight.games.slots.Slots
import com.sqftware.gamenight.table.MoneyReels
import com.sqftware.gamenight.table.MoneyReels.Companion.BLANK
import com.sqftware.gamenight.table.ReelSpin.Companion.STANDS
import com.sqftware.gamenight.table.leaveToCiWhenQuick
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** That both play as the machines they are of, as far as those are known. */
class MoneySlotsTest {
    private val set = cash(reels = 3)

    private fun cash(reels: Int, from: List<Int> = List(3) { 1 }) = CashMachine.standing(CashMachine.bets[reels - 1], from, credits = 0)

    private fun window(spin: MoneyReels, at: Int = spin.spins.lastIndex) = spin.spins[at].at.mapIndexed { reel, place -> CashMachine.rings[reel][place] }.joinToString("")

    @Test
    fun whatACashMachineShowsIsReadAsOneNumber() {
        assertEquals(listOf(0, 1, 10, 25, 5, 105, 100, 1_000, 10_500, 0), listOf("---", "-1-", "T--", "2-5", "-05", "T-5", "1-Z", "T-Z", "T5Z", "-0Z").map(::read))
        assertEquals("the most that the real one says it pays", listOf("Up to 10", "Up to 105", "Up to 10,500"), CashMachine.worths.map { it.worth })
    }

    @Test
    fun aCashMachinePaysBack96PercentOfEveryBet() {
        for (bet in CashMachine.bets) {
            val back = CashMachine.odds.getValue(bet.reels).entries.sumOf { (window, often) -> read(window) * often } / 1e6 / bet.costs

            assertEquals("for ${bet.costs}", .96, back, .001)
        }
    }

    @Test
    fun itsReelsHoldEveryWindowThatItStopsOn() {
        for ((reels, windows) in CashMachine.odds) for (window in windows.keys) for (reel in 0 until reels) assertTrue("$window on reel $reel", CashMachine.places(reel, window[reel]).isNotEmpty())
    }

    @Test
    fun aGreenMachinePaysBack92PercentOfEveryBet() = assertEquals(.917, GreenMachine.often.withIndex().sumOf { (at, often) -> GreenMachine.pays(at) * often } / GreenMachine.often.sum(), .001)

    @Test
    fun aGreenMachinePaysEveryBillInSightOnTheReelsPlayed() {
        val places = listOf(0, 4, 20, 42)
        val spin = GreenMachine.spun(places, GreenMachine.standing(GreenMachine.bets[3], List(5) { 0 }, credits = 0))

        assertEquals(listOf("1-5", "F-5", "D--", "--1"), places.map(GreenMachine::window))
        assertEquals(6 + 55 + 500 + 1, spin.pays)
        assertEquals(places + 0, spin.spins.single().at)
        assertEquals(STANDS, spin.spins.single().stops.last())
    }

    @Test
    fun zerosAloneHoldWhileTheOthersSpinAgain() {
        val random = Random(1)
        val spins = List(200) { CashMachine.spun("100", set, random) }.filter { it.spins.size > 1 && !it.spins[1].isRed }

        assertTrue("${spins.size}", spins.size in 30..80)
        for (spin in spins) {
            assertEquals(listOf("-00", "100"), listOf(window(spin, 0), window(spin)))
            assertEquals(spin.spins[0].at.drop(1), spin.spins[1].at.drop(1))
            assertEquals(listOf(STANDS, STANDS), spin.spins[1].stops.drop(1))
            assertEquals(100, spin.pays)
        }
    }

    @Test
    fun zerosThatStayWorthNothingStillHaveTheOthersSpinOnce() {
        val spin = CashMachine.spun("-0-", set, Random(1))

        assertEquals(listOf("-0-", "-0-"), listOf(window(spin, 0), window(spin)))
        assertEquals("the first reel, which would make them worth something, stops last", listOf(true, true), spin.spins[1].stops.let { listOf(it[0] > it[2], it[1] == STANDS) })
        assertEquals(0, spin.pays)
    }

    @Test
    fun inRedLightItAlwaysPaysMoreThanBefore() {
        val random = Random(2)
        val red = List(20_000) { CashMachine.spun(set, random) }.filter { it.spins.last().isRed }

        assertTrue("${red.size}", red.size in 300..800)
        for (spin in red) assertTrue("${window(spin, 0)}, then ${window(spin)}", read(window(spin, 0)) in 1 until spin.pays && spin.pays == read(window(spin)))
    }

    @Test
    fun aReelThatIsNotPlayedNeverMoves() {
        val random = Random(3)
        val two = cash(reels = 2, from = listOf(4, 0, 8))

        repeat(300) { for (spin in CashMachine.spun(two, random).spins) assertEquals(8 to STANDS, spin.at[2] to spin.stops[2]) }
    }

    @Test
    fun aCashMachineWinsAsOftenAsInFilms() {
        leaveToCiWhenQuick()
        val random = Random(4)
        val spins = List(200_000) { CashMachine.spun(set, random) }
        val wins = spins.filter { it.pays > 0 }

        assertEquals("a win every so many", 2.39, spins.size.toDouble() / wins.size, .1)
        assertEquals("wins in red light", .066, wins.count { it.spins.last().isRed }.toDouble() / wins.size, .005)
        assertEquals("spins with zeros that hold", .079, spins.count { it.spins.size > 1 && !it.spins.last().isRed }.toDouble() / spins.size, .005)
    }

    /** What this seed first has a machine come to by a spin that is [wanted]. */
    private fun turning(slot: MoneySlot, random: Random = Random(5), wanted: (MoneyReels) -> Boolean) =
        generateSequence { slot.machine(random).pressed(Key.Spin, credits = 100, random) as MoneyMachine }.first { wanted(it.screen) }

    private fun MoneyMachine.ticking(times: Int) = (1..times).fold(this) { machine, _ -> machine.ticked(Random(0)) }

    private fun MoneyMachine.stopping() = pressed(Key.Stop, credits = 100, Random(0))

    @Test
    fun aStopStopsOnlyTheSpinUnderWayAndWhatHasStoppedStays() {
        val spun = turning(CashMachine) { it.spins.size > 1 }
        val (first, second) = spun.screen.spins
        // After the first reel stops, and before the second does
        val stopped = spun.ticking(Slots.ticks(first.stops[0])).stopping()
        val (now, next) = stopped.screen.spins

        assertEquals(listOf(STANDS, 0, 0), now.stops)
        assertEquals(first.at, now.at)
        assertEquals(second.at to second.rests - first.rests, next.at to next.rests)
        assertEquals("nothing turns, so that another tap does not stop what is yet to come", emptySet<Key>(), stopped.ticking(1).keys(100))

        val again = generateSequence(stopped) { it.ticking(1) }.first { Key.Stop in it.keys(100) }.stopping()
        assertEquals(second.at to 0, again.screen.spins.single().at to again.screen.rests)
        assertEquals(spun.screen.pays, again.screen.pays)
    }

    @Test
    fun onceItIsStoppedOrLostItsPlayerCanGoOn() {
        for (slot in listOf(CashMachine, GreenMachine)) for (wins in listOf(false, true)) for (isStopped in listOf(false, true)) {
            val spun = turning(slot) { it.pays > 0 == wins && it.spins.size == 1 }.let { if (isStopped) it.stopping() else it }
            val done = generateSequence(spun) { it.ticked(Random(0)) }.take(200).first { it.owed != null && !it.isRunning }

            assertEquals(spun.screen.pays, done.owed)
            assertTrue(done.paid().isIdle)
        }
    }

    @Test
    fun aCountIsNotOverBeforeItIsSeenToBe() {
        val spun = turning(CashMachine) { it.pays > 20 }
        val ticks = generateSequence(spun) { it.ticked(Random(0)) }.indexOfFirst { it.owed != null && !it.isRunning }

        assertTrue("$ticks ticks for ${spun.screen.done}", Slots.millis(ticks) >= spun.screen.done)
    }

    @Test
    fun aLongCountEndsAsItsPlayerSpinsAgainOrSetsAnotherBet() {
        val counting = generateSequence(turning(GreenMachine) { it.pays > 20 }) { it.ticked(Random(0)) }.first { it.owed != null }

        assertEquals(setOf(Key.Spin) + (0..3).map(Key::Bet), counting.keys(100))
        assertEquals(true to 2, (counting.paid().pressed(Key.Bet(1), 100, Random(0)) as MoneyMachine).let { it.isIdle to it.bet })
        assertEquals("its screen is set off anew, for the count not to be heard on", counting.rolls + 1, counting.paid().rolls)
    }

    @Test
    fun aBlankNeverHasADigitOnTheLine() {
        for (reel in 0..2) for (at in CashMachine.places(reel, BLANK)) for (near in -2..2) assertEquals(BLANK, CashMachine.rings[reel].let { it[(at + near).mod(it.length)] })
    }
}
