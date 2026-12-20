package com.sqftware.gamenight.games.barrelofmonkeys

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Monkeys
import com.sqftware.gamenight.table.Monkeys.Companion.ALL
import com.sqftware.gamenight.table.Monkeys.Companion.HANGS
import com.sqftware.gamenight.table.Monkeys.Monkey
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.hooking
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.settled
import com.sqftware.gamenight.table.ticked
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

class BarrelOfMonkeysTest : GameContract<BarrelState>(BarrelOfMonkeys) {
    // Each game swings chains for thousands of ticks
    override val seeds = 1L..2L

    override fun choose(snapshot: Snapshot, random: Random) = snapshot.sensibleMove(random)

    private val ann = Seat(0)
    private val bob = Seat(1)

    /** All twelve lying in two rows. */
    private val table = Monkeys(List(ALL) { Monkey(40_000 + 24_000 * (it % 6), 30_000 + 30_000 * (it / 6)) })

    /** What a careful hand makes of them a tick at a time, as its screen has it once so many hang. */
    private fun chain(hanging: Int): Monkeys =
        generateSequence(table.ticked(table.monkeys[0].hooks[0], isNew = true)) { it.ticked(it.hooking()) }.first { toy -> toy.hanging == hanging && toy.monkeys.none { it.floor != null } }

    private val whole by lazy { chain(ALL) }

    /** A chain of so many as a jerk of its hand shakes a monkey off. */
    private fun dropped(hanging: Int): Monkeys = chain(hanging).let { held -> generateSequence(held) { it.ticked(checkNotNull(held.hand).at + Vector(100.0, 0.0)) }.first { it.hangs > 0 } }

    private fun playing(toy: Monkeys, vararg scores: Int = intArrayOf(0, 0)) = BarrelState(scores.toList(), seed = 1, toy, pour = null)

    /** Once its seat's screen has said that the toy is so. */
    private fun BarrelState.told(toy: Monkeys?) = BarrelOfMonkeys.play(this, seat, Move.Hold(BarrelOfMonkeys.pile, toy))

    /** Once the toy has gone on by itself until its chain is put down. */
    private fun BarrelState.put() = generateSequence(this, BarrelOfMonkeys::onward).first { it.toy.kept != null }

    private fun BarrelState.notice() = BarrelOfMonkeys.view(this, ann).notice?.text

    private fun BarrelState.offered() = listOf(ann, bob).filter { BarrelOfMonkeys.choices(this, it).isNotEmpty() }

    @Test
    fun theBarrelPoursAllTwelveOntoTheFeltBeforeAnyonePlays() {
        val start = BarrelOfMonkeys.start(2, Rules.DEFAULT, seed = 5)
        val poured = BarrelOfMonkeys.settled(start)
        fun BarrelState.shown() = BarrelOfMonkeys.view(this, ann).piles.single().pieces.single() as Monkeys

        assertEquals(emptyList<Seat>(), start.offered())
        assertEquals(listOf(0, Monkeys.TIPPED), listOf(start, generateSequence(start, BarrelOfMonkeys::onward).elementAt(12)).map { it.shown().tip })

        assertEquals(ALL, poured.toy.monkeys.size)
        assertTrue(poured.toy.isAtRest)
        assertEquals(0 to ALL, poured.shown().run { tip to landings })
        assertEquals(listOf(ann), poured.offered())
        assertEquals("Pick up a monkey by an arm" to "", BarrelOfMonkeys.view(poured, ann).ask to BarrelOfMonkeys.view(poured, bob).ask)
    }

    @Test
    fun theToyIsAsItsHolderSaysWhereThatCanHaveComeOfHowItWas() {
        val start = playing(table)
        val picked = table.ticked(table.monkeys[0].hooks[0], isNew = true)
        val two = picked.copy(monkeys = picked.monkeys.mapIndexed { at, each -> if (at == 1) each.copy(link = 2, floor = each.y) else each })

        assertEquals(picked, start.told(picked).toy)
        assertEquals("Lift the chain clear of the rest", BarrelOfMonkeys.view(start.told(picked), ann).ask)
        assertEquals("Bring the hook up under an arm", BarrelOfMonkeys.view(start.told(picked.copy(isClear = true)), ann).ask)
        assertEquals("two picked up at once", start, start.told(two))
        assertEquals("nothing said of it", start, start.told(null))
    }

    @Test
    fun aDropEndsTheTurnAndTheToyGoesOnByItselfForAPointEachThatTheChainKeptOnceItIsPutDown() {
        val dropped = playing(chain(4), 2, 0).told(dropped(4))
        val put = dropped.put()
        val kept = checkNotNull(put.toy.kept)
        val next = BarrelOfMonkeys.settled(put)

        assertEquals("A monkey dropped!", dropped.notice())
        assertEquals(listOf(2, 0), dropped.scores)
        assertEquals("whatever becomes of its holder's line", emptyList<Seat>(), dropped.offered())
        assertEquals("the chain hangs on for all to see", HANGS, generateSequence(dropped, BarrelOfMonkeys::onward).indexOf(put))

        assertTrue("$kept", kept in 1..3)
        assertEquals(listOf(2 + kept, 0), put.scores)
        assertEquals("A monkey dropped! ${ann.named} scores $kept", put.notice())
        assertEquals(emptyList<Seat>(), put.offered())

        assertEquals(bob to listOf(bob), next.seat to next.offered())
        assertEquals(listOf(2 + kept, 0), next.scores)
        assertTrue(next.toy.isAtRest && next.toy.isOpen)
        assertNull(BarrelOfMonkeys.outcome(next))
    }

    @Test
    fun lettingGoDropsTheWholeChainForNothing() {
        val let = playing(chain(3)).told(chain(3).ticked(null))
        val next = BarrelOfMonkeys.settled(let)

        assertEquals(listOf(0, 0), let.scores)
        assertEquals("lets go of the chain", let.notice())
        assertEquals(emptyList<Seat>(), let.offered())
        assertEquals(bob to listOf(0, 0), next.run { seat to scores })
        assertTrue(next.toy.isAtRest)
    }

    @Test
    fun onceSomeoneHasTwelvePointsEveryoneYetToPlayThatRoundGetsTheirTurnAndThenTheMostPointsWin() {
        fun last(state: BarrelState) = BarrelOfMonkeys.view(state, ann).facts.last().run { label to value }

        val all = playing(table).told(whole)
        val next = BarrelOfMonkeys.settled(all)

        assertEquals("has all 12!", all.notice())
        assertEquals("To win" to "12", last(all))
        assertEquals(listOf(ALL, 0), next.scores)
        assertNull("$bob has had no turn", BarrelOfMonkeys.outcome(next))
        assertEquals(listOf(bob), next.offered())
        assertEquals("Last round, to beat" to "12", last(next))

        val put = next.copy(toy = chain(4)).told(dropped(4)).put()
        assertNull("its monkeys still fall", BarrelOfMonkeys.outcome(put))
        val over = BarrelOfMonkeys.settled(put)
        assertEquals(listOf(setOf(ann), setOf(bob)), BarrelOfMonkeys.outcome(over)?.places)
        assertEquals(emptyList<Seat>(), over.offered())

        val beaten = BarrelOfMonkeys.settled(playing(table, ALL, 1).copy(turn = 1).told(whole))
        assertEquals(listOf(setOf(bob), setOf(ann)), BarrelOfMonkeys.outcome(beaten)?.places)
        val level = BarrelOfMonkeys.settled(playing(table, ALL, 0).copy(turn = 1).told(whole))
        assertEquals(listOf(setOf(ann, bob)), BarrelOfMonkeys.outcome(level)?.places)

        val round = generateSequence(BarrelOfMonkeys.settled(playing(table, 6, 0, 0).copy(turn = 3).told(whole))) { BarrelOfMonkeys.settled(it.copy(toy = chain(3)).told(chain(3).ticked(null))) }
        assertEquals("of three, in their second round", listOf(false, false, true), round.take(3).map { BarrelOfMonkeys.outcome(it) != null }.toList())
    }

    @Test
    fun aloneTheClockRunsThroughDropsUntilAllTwelveHangAndTheTimeIsGraded() {
        val alone = playing(table, 0)
        val waited = generateSequence(alone, BarrelOfMonkeys::timeUp).elementAt(3)
        val let = BarrelOfMonkeys.settled(playing(chain(3), 0).copy(seconds = 30).told(chain(3).ticked(null)))
        fun wholeAfter(seconds: Int) = alone.copy(seconds = seconds).told(whole)
        val won = BarrelOfMonkeys.settled(wholeAfter(100))

        assertEquals(1.seconds, BarrelOfMonkeys.timer(alone))
        assertNull("with others, nothing is timed", BarrelOfMonkeys.timer(playing(table)))
        assertEquals("0:03", BarrelOfMonkeys.view(waited, ann).facts.single().value)
        assertEquals("A monkey dropped!", playing(chain(4), 0).told(dropped(4)).put().notice())

        assertEquals(listOf(ann), let.offered())
        assertEquals(1 to 30, let.turn to let.seconds)
        assertNull(BarrelOfMonkeys.outcome(let))
        assertEquals(1.seconds, BarrelOfMonkeys.timer(let))

        assertEquals("All 12 in 1:40. Excellent!", wholeAfter(100).notice())
        assertEquals("All 12 in 1:00. Exceptional!", wholeAfter(60).notice())
        assertEquals("All 12 in 5:02.", wholeAfter(302).notice())
        assertNull("the clock stands once all twelve hang", BarrelOfMonkeys.timer(wholeAfter(100)))
        assertEquals("All 12 in 1:40. Excellent!", won.notice())
        assertEquals(listOf(setOf(ann)), BarrelOfMonkeys.outcome(won)?.places)
    }
}
