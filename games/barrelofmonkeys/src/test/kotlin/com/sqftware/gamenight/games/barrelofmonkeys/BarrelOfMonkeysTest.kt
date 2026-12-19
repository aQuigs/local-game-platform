package com.sqftware.gamenight.games.barrelofmonkeys

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Monkeys
import com.sqftware.gamenight.table.Monkeys.Companion.ALL
import com.sqftware.gamenight.table.Monkeys.Companion.BACK
import com.sqftware.gamenight.table.Monkeys.Companion.REACH
import com.sqftware.gamenight.table.Monkeys.Companion.WIDE
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.settled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

class BarrelOfMonkeysTest : GameContract<BarrelState>(BarrelOfMonkeys) {
    // Each game swings chains for thousands of ticks
    override val seeds = 1L..2L

    override fun choose(snapshot: Snapshot, random: Random) = snapshot.sensibleMove(random)

    private val ann = Seat(0)
    private val bob = Seat(1)

    private fun lying(monkeys: IntRange) = monkeys.associateWith { Lying(Vector(40.0 + 24 * (it % 6), 30.0 + 30 * (it / 6)), 0.0) }

    /** A monkey that hangs still by a hook from a [top], its weight straight under that. */
    private fun hanging(monkey: Int, by: Int, top: Vector, lip: Double, speed: Vector = Vector.NONE): Link {
        val still = Body(Vector.NONE, 0.0)

        return Link(monkey, still.hung(by, top, top - Vector(0.0, still.arm(by).length)).copy(speed = speed), by, lip, floor = null)
    }

    /** A chain of so many that hangs still, each by the same hook, over the rest in two rows on the felt. */
    private fun chain(count: Int, lip: Double = DEEP, by: Int = 0): Toy {
        val top = Vector(100.0, 100 + count * REACH)
        val links = (0 until count).fold(emptyList<Link>()) { links, monkey -> links + hanging(monkey, by, links.lastOrNull()?.free ?: top, lip) }

        return Toy(lying(count until ALL), links, hand = Hand(top, top)).after(100)
    }

    /** One monkey whose free hook is so far [off] an arm of another that lies, going so fast. */
    private fun over(off: Vector, speed: Vector = Vector.NONE): Toy {
        val lies = Lying(Vector(100.0, 30.0), 0.4)
        val top = lies.hook(1) + off - hanging(0, 0, Vector.NONE, DEEP).free

        return Toy(mapOf(1 to lies), listOf(hanging(0, 0, top, DEEP, speed)), hand = Hand(top, top))
    }

    private fun Toy.after(ticks: Int) = (1..ticks).fold(this) { toy, _ -> toy.ticked() }

    private val Toy.finger: Vector get() = checkNotNull(hand).goal

    /** With the finger gone so far aside, at so many millimeters a second, and the hand told of it only every third tick. */
    private fun Toy.carried(far: Double, speed: Double): Toy {
        val from = finger
        val ticks = (abs(far) / speed / TICK).toInt()

        return (0..ticks + 40).fold(this) { toy, tick -> toy.carried(from + Vector(far * minOf(tick / 3 * 3, ticks) / ticks, 0.0)).ticked() }
    }

    /** With the finger gone so far aside and back within a tenth of a second. */
    private fun Toy.flicked(far: Double): Toy = finger.let { from -> carried(from + Vector(far, 0.0)).after(2).carried(from).after(20) }

    private fun Toy.raised(far: Int): Toy = (1..far / 5).fold(this) { toy, _ -> toy.carried(toy.finger + Vector(0.0, 5.0)).ticked() }.after(20)

    private fun playing(toy: Toy, vararg scores: Int = intArrayOf(0, 0)) = BarrelState(scores.toList(), seed = 1, toy, pour = null, isPressed = toy.hand != null)

    private fun BarrelState.held(at: Vector, isHeld: Boolean = true) = BarrelOfMonkeys.play(this, seat, Monkeys.held(Move.Hold(BarrelOfMonkeys.pile, isHeld = isHeld), at))

    /** As far on as it gets by itself in so many ticks. */
    private fun BarrelState.after(ticks: Int) = (1..ticks).fold(this) { state, _ -> BarrelOfMonkeys.onward(state) ?: if (BarrelOfMonkeys.timer(state) != null) BarrelOfMonkeys.timeUp(state) else state }

    /** Once a monkey has dropped from a chain that was flicked. */
    private fun BarrelState.dropped(): BarrelState {
        val at = toy.finger

        return generateSequence(held(at + Vector(100.0, 0.0)).after(2).held(at)) { it.after(1) }.take(40).first { it.hangs > 0 }
    }

    private fun BarrelState.shown() = BarrelOfMonkeys.view(this, ann).piles.single().pieces.single() as Monkeys

    private fun BarrelState.notice() = BarrelOfMonkeys.view(this, ann).notice?.text

    @Test
    fun theBarrelPoursAllTwelveOntoTheFeltBeforeAnyonePlays() {
        val start = BarrelOfMonkeys.start(2, Rules.DEFAULT, seed = 5)
        val poured = BarrelOfMonkeys.settled(start)

        assertTrue(BarrelOfMonkeys.choices(start, ann).isEmpty())
        assertEquals(listOf(0, Monkeys.TIPPED), listOf(start, start.after(12)).map { it.shown().tip })

        assertNull(BarrelOfMonkeys.onward(poured))
        assertEquals(ALL, poured.toy.lying.size)
        assertTrue(poured.toy.lying.values.all { it.at.x in SIDE..WIDE - SIDE && it.at.y in EDGE..BACK })
        assertEquals(0 to ALL, poured.shown().run { tip to landings })
        assertEquals(listOf(1, 0), listOf(ann, bob).map { BarrelOfMonkeys.choices(poured, it).size })
        assertEquals("Pick up a monkey by an arm" to "", BarrelOfMonkeys.view(poured, ann).ask to BarrelOfMonkeys.view(poured, bob).ask)
    }

    @Test
    fun aPressPicksAMonkeyUpByTheNearerArmAndOneThatMissesNothingUntilTheFingerLifts() {
        val table = playing(Toy(mapOf(0 to Lying(Vector(60.0, 30.0), 0.0), 1 to Lying(Vector(140.0, 40.0), 0.5))))
        val first = table.toy.lying.getValue(0)
        val picked = table.held(first.hook(1) + Vector(2.0, 1.0))
        val missed = table.held(Vector(100.0, 70.0))

        assertEquals(listOf(0 to 1), picked.toy.chain.map { it.monkey to it.by })
        assertEquals(first.hook(1), picked.toy.hand?.at)
        assertEquals(Monkeys.Pose.HOOKED, picked.shown().monkeys.first().pose)
        assertEquals(0, table.held(first.at + Vector(3.0, 0.0)).toy.chain.single().by)

        assertNull(missed.toy.hand)
        assertEquals("sliding onto an arm picks up nothing", missed, missed.held(first.at))
        assertEquals("nor does lifting change what anyone sees", BarrelOfMonkeys.view(table, bob), BarrelOfMonkeys.view(missed.held(first.at, isHeld = false), bob))
        assertEquals(0, missed.held(first.at, isHeld = false).held(first.at).toy.chain.single().monkey)
    }

    @Test
    fun aHookCatchesAnArmItIsStillOnTheDeeperTheNearerAndNoneItSwingsPast() {
        val still = over(Vector.NONE).ticked()

        assertEquals(listOf(0 to 0, 1 to 1), still.chain.map { it.monkey to it.by })
        assertEquals(1, still.catches)
        assertEquals(DEEP, still.chain.last().lip, 1e-6)
        assertEquals((TIP + DEEP) / 2, over(Vector(CATCH / 2, 0.0)).ticked().chain.last().lip, 0.01)
        assertEquals(1, over(Vector(CATCH + 1, 0.0)).ticked().chain.size)
        assertEquals(1, over(Vector.NONE, speed = Vector(100.0, 0.0)).ticked().chain.size)
    }

    @Test
    fun aMonkeyThatWasCaughtLiesOnTheFeltUntilItIsLifted() {
        val caught = over(Vector.NONE).ticked()
        val lifted = caught.raised(80)

        assertEquals(listOf(Monkeys.Pose.HANGING, Monkeys.Pose.HOOKED), caught.shown(0).monkeys.map { it.pose })
        assertEquals(listOf(false, false), lifted.chain.map { it.rests })
        assertTrue(lifted.lying.isEmpty())
    }

    @Test
    fun aCarefulCarryNeverDropsAMonkeyHoweverLateTheHandHearsOfItOrLightlyItWasCaught() {
        for (by in 0..1) for (count in listOf(2, 4, 8, ALL)) for (speed in listOf(100.0, 200.0)) for (far in listOf(90.0, -90.0)) {
            assertEquals("$count by $by at $speed for $far", count, chain(count, TIP, by).carried(far, speed).chain.size)
        }
    }

    @Test
    fun aFlickDropsAMonkeySoonerFromALongChainOrAHookThatCaughtByItsTip() {
        assertTrue(chain(4).flicked(100.0).chain.size < 4)
        assertEquals("what a short chain bears", 2, chain(2).flicked(60.0).chain.size)
        assertTrue(chain(ALL).flicked(80.0).chain.size < ALL)
        assertTrue(chain(2, TIP).flicked(80.0).chain.size < 2)
    }

    @Test
    fun aDropEndsTheTurnForAPointEachStillOnTheChainOnceItHasHungAWhile() {
        val dropped = playing(chain(4), 2, 0).dropped()
        val put = dropped.after(HANGS)
        val left = checkNotNull(put.scored)
        val next = put.after(60)

        assertEquals("A monkey dropped!", dropped.notice())
        assertEquals(listOf(2, 0), dropped.scores)
        assertTrue("nobody moves while it hangs there", BarrelOfMonkeys.choices(dropped, ann).isEmpty())
        assertEquals(left, dropped.after(HANGS - 1).toy.chain.size)

        assertTrue(left in 1..3)
        assertEquals(listOf(2 + left, 0), put.scores)
        assertEquals("A monkey dropped! ${ann.named} scores $left", put.notice())
        assertTrue(put.toy.chain.isEmpty())

        assertEquals(bob, next.seat)
        assertEquals(ALL, next.toy.lying.size)
        assertNull(next.toy.hand)
        assertNull(BarrelOfMonkeys.outcome(next))
    }

    @Test
    fun lettingGoDropsTheWholeChainForNothing() {
        val held = playing(chain(3))
        val let = held.held(held.toy.finger, isHeld = false)

        assertEquals(listOf(0, 0), let.scores)
        assertEquals("lets go of the chain", let.notice())
        assertTrue(let.toy.chain.isEmpty())
        assertEquals(bob to ALL, let.after(60).run { seat to toy.lying.size })
    }

    @Test
    fun aMonkeyFallsToTheFeltAndComesToLieClearOfTheOthers() {
        val fallen = chain(3).letGo().after(20)
        val all = fallen.lying.values.toList()

        assertEquals(ALL, all.size)
        assertEquals(3, fallen.landings)
        assertTrue((0..2).all { fallen.lying.getValue(it).at.y in EDGE..BACK })
        assertTrue(all.indices.all { one -> (one + 1..all.lastIndex).all { (all[one].at - all[it].at).length > 5 } })
    }

    @Test
    fun theFirstToTwelvePointsWinsOnceTheChainIsDownAndAllTwelveOnAChainAtOnce() {
        val put = playing(chain(4), 11, 11).dropped().after(HANGS)
        val whole = playing(chain(ALL), 0, 11).after(1)

        assertTrue(put.scores[0] >= ALL)
        assertNull("its monkeys still fall", BarrelOfMonkeys.outcome(put))
        assertEquals(listOf(setOf(ann), setOf(bob)), BarrelOfMonkeys.outcome(put.after(60))?.places)
        assertTrue(BarrelOfMonkeys.choices(put.after(60), bob).isEmpty())

        assertEquals(listOf(ALL, 11), whole.scores)
        assertEquals("has all 12!", whole.notice())
        assertEquals(listOf(setOf(ann), setOf(bob)), BarrelOfMonkeys.outcome(whole)?.places)
        assertNull(BarrelOfMonkeys.timer(whole))
    }

    @Test
    fun aloneTheClockRunsThroughDropsUntilAllTwelveHangAndTheTimeIsGraded() {
        val table = playing(Toy(lying(0 until ALL)), 0)
        val waited = table.after(3 * SECOND)
        val dropped = playing(chain(3), 0).copy(ticks = 600).run { held(toy.finger, isHeld = false) }.after(60)

        assertEquals("0:03", BarrelOfMonkeys.view(waited, ann).facts.single().value)
        assertEquals("no part of a second is lost as a monkey is picked up", 30, table.after(15).held(table.toy.lying.getValue(0).at).after(15).ticks)
        assertEquals(ann to 0, dropped.seat to dropped.scores.single())
        assertNull(BarrelOfMonkeys.outcome(dropped))
        assertEquals("the clock runs through the fall and the next turn", 660, dropped.ticks)
        assertEquals(TICK.seconds, BarrelOfMonkeys.timer(dropped))

        assertEquals("All 12 in 1:40. Excellent!", playing(chain(ALL), 0).copy(ticks = 1_999).after(1).notice())
        assertEquals("All 12 in 1:00. Exceptional!", playing(chain(ALL), 0).copy(ticks = 1_199).after(1).notice())
        assertEquals("All 12 in 5:02.", playing(chain(ALL), 0).copy(ticks = 6_039).after(1).notice())
    }
}
