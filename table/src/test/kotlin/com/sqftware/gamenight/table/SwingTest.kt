package com.sqftware.gamenight.table

import com.sqftware.gamenight.table.Monkeys.Companion.ALL
import com.sqftware.gamenight.table.Monkeys.Companion.BACK
import com.sqftware.gamenight.table.Monkeys.Companion.FINE
import com.sqftware.gamenight.table.Monkeys.Companion.HANGS
import com.sqftware.gamenight.table.Monkeys.Companion.PARTS
import com.sqftware.gamenight.table.Monkeys.Companion.REACH
import com.sqftware.gamenight.table.Monkeys.Companion.SECOND
import com.sqftware.gamenight.table.Monkeys.Companion.TICK
import com.sqftware.gamenight.table.Monkeys.Companion.WIDE
import com.sqftware.gamenight.table.Monkeys.Companion.degrees
import com.sqftware.gamenight.table.Monkeys.Companion.fine
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SwingTest {
    private val none = Monkeys(emptyList())

    private fun lying(monkeys: IntRange) = monkeys.associateWith { Lying(Vector(40.0 + 24 * (it % 6), 30.0 + 30 * (it / 6)), 0.0) }

    /** A monkey that hangs still by a hook from a [top], its weight straight under that. */
    private fun hanging(monkey: Int, by: Int, top: Vector): Link {
        val still = Body(Vector.NONE, 0.0)

        return Link(monkey, still.hung(by, top, top - Vector(0.0, still.arm(by).length)), by)
    }

    /** A chain of so many that hangs still, each by the same hook, over the rest in two rows on the felt. */
    private fun chain(count: Int, by: Int = 0): Monkeys {
        val top = Vector(100.0, 100 + count * REACH)
        val links = (0 until count).fold(emptyList<Link>()) { links, monkey -> links + hanging(monkey, by, links.lastOrNull()?.free ?: top) }

        return Toy(lying(count until ALL), links, hand = Grip(top)).shown(none).held(top, 100)
    }

    /**
     * One monkey in hand whose free hook, which [isClear] or not, is so far from an arm of another that lies and is brought so far on from there, at
     * 50 mm a second, and then held still.
     */
    private fun brought(from: Vector, way: Vector, isClear: Boolean = true): Monkeys {
        val top = lies.hook(1) + from - hanging(0, 0, Vector.NONE).free

        return Toy(mapOf(1 to lies), listOf(hanging(0, 0, top)), hand = Grip(top), isClear = isClear).shown(none).carried(way, 50.0)
    }

    private val lies = Lying(Vector(100.0, 40.0), 0.4)

    /** How many degrees the one monkey in hand is turned from how it hangs still. */
    private val Monkeys.lean: Double get() = abs(chain.single().turn - degrees(hanging(0, 0, Vector.NONE).body.turn)) / FINE

    private val Monkeys.top: Vector get() = checkNotNull(hand).at

    private val Monkeys.chain: List<Monkeys.Monkey> get() = monkeys.filter { it.isOfChain }.sortedBy { it.link }

    /** All of them lying after a turn, and an arm of the first. */
    private val table = chain(3).held(null, 30).copy(kept = null)
    private val arm = table.monkeys.first().hooks[0]

    /** A holder's screen and its host, which shows what it is told where it [answers]. */
    private class Screen(var shows: Monkeys, val answers: Boolean = true) {
        var holding: Holding? = null
        val told = mutableListOf<Monkeys>()

        val toy: Monkeys get() = checkNotNull(holding).toy

        fun tick(finger: Vector?, ticks: Int = 1) = repeat(ticks * PARTS) { part(finger) }

        fun part(finger: Vector?) {
            val next = holding.ticked(shows, finger)

            holding = next
            if (next.isTold) told += next.toy
            if (next.isTold && answers) shows = next.toy
        }
    }

    /** With a finger there for so many ticks. */
    private fun Monkeys.held(finger: Vector?, ticks: Int = 1) = (1..ticks).fold(this) { toy, _ -> toy.ticked(finger) }

    /** Still for a tick, under the finger that has it. */
    private fun Monkeys.still() = held(top)

    /** With the finger gone so far from where the chain hangs still, at so many millimeters a second, and then still. */
    private fun Monkeys.carried(way: Vector, speed: Double = 100.0): Monkeys {
        val from = top
        val ticks = (way.length / speed / TICK).toInt()

        return (0..ticks + 40).fold(this) { toy, tick -> toy.ticked(from + way * (minOf(tick, ticks).toDouble() / ticks)) }
    }

    /** With the finger gone so far aside and back within a tenth of a second. */
    private fun Monkeys.flicked(far: Double): Monkeys = top.let { from -> held(from + Vector(far, 0.0), 2).held(from, 20) }

    @Test
    fun aNewPressPicksAMonkeyUpByTheNearerArmAndOneThatMissesOrHasLainThereNothing() {
        val first = Lying(Vector(60.0, 30.0), 0.0)
        val table = Toy(mapOf(0 to first, 1 to Lying(Vector(140.0, 40.0), 0.5))).shown(none)
        val picked = table.ticked(first.hook(1) + Vector(2.0, 1.0), isNew = true)

        assertEquals("it still lies on the felt", listOf(Triple(1, 1, true), Triple(0, 0, false)), picked.monkeys.map { Triple(it.link, it.by, it.floor != null) })
        assertTrue((picked.top - first.hook(1)).length < 3)
        assertEquals(0, table.ticked(first.at + Vector(3.0, 0.0), isNew = true).chain.single().by)

        assertSame(table, table.ticked(Vector(100.0, 70.0), isNew = true))
        assertSame("sliding onto an arm picks up nothing", table, table.ticked(first.at))
    }

    @Test
    fun aHookCatchesAnArmThatItComesUpUnderAndTellsWhichBeforeItDoes() {
        for (aside in listOf(-6.0, 0.0, 6.0)) {
            val caught = brought(Vector(aside, -15.0), Vector(0.0, 30.0))

            assertEquals("$aside aside", 1 to 2, caught.catches to caught.hanging)
            assertEquals(0.0, (checkNotNull(brought(Vector(aside, -15.0), Vector(0.0, 3.0)).reached) - lies.hook(1)).length, 0.01)
        }
        assertEquals("beside it", 0, brought(Vector(12.0, -15.0), Vector(0.0, 30.0)).catches)
        assertNull(brought(Vector(12.0, -15.0), Vector(0.0, 3.0)).reached)
    }

    @Test
    fun aHookGoesDownPastAnArmAndAlongUnderItWithoutCatchingOrTouchingIt() {
        for ((from, way) in listOf(Vector(0.0, 20.0) to Vector(0.0, -35.0), Vector(20.0, -12.0) to Vector(-40.0, 0.0))) {
            val past = brought(from, way)

            assertEquals("from $from", 0, past.catches)
            assertTrue("leans ${past.lean}", past.lean < 2)
        }
        assertEquals("down past it and up again", 1, brought(Vector(0.0, 20.0), Vector(0.0, -35.0)).carried(Vector(0.0, 30.0)).catches)
    }

    @Test
    fun aHookCatchesNoneUntilItHasBeenOverThoseAroundIt() {
        fun risen(over: Double) = brought(Vector(0.0, -15.0), Vector(0.0, 15.0 + over), isClear = false)

        assertEquals("on its way up from among them", 0 to false, risen(2.0).run { catches to isClear })
        assertNull(risen(-5.0).reached)
        assertEquals(0 to true, risen(8.0).run { catches to isClear })
    }

    /** That none of these that is hooked, lifted, dropped or down by the [next] was seen to jump or stretch, beyond how far it went at its speed: where its hands were seen, in millimeters. */
    private fun Monkeys.assertNoneJumps(next: Monkeys, most: Double) {
        fun Monkeys.Monkey.hands() = Monkeys.HOOKS.map { Monkeys.seen(sight.at, it, Monkeys.radians(turn), sight.flat) }
        fun Monkeys.Monkey.pace() = hypot(dx.toDouble(), dy.toDouble()) + 30 * abs(Monkeys.radians(spin, 1.0))

        for ((was, now) in (monkeys zip next.monkeys).filter { (was, now) -> was.link != now.link || (was.floor == null) != (now.floor == null) }) {
            val far = (was.hands() zip now.hands()).maxOf { (from, to) -> (to - from).length } - maxOf(was.pace(), now.pace()) * TICK / PARTS

            assertTrue("$far from $was to $now", far < most)
        }
    }

    /** One picked up and dragged along the felt, not lifted, until its hand is so far along it. */
    private fun aside(x: Double): Monkeys = Toy(mapOf(1 to lies)).shown(none).ticked(lies.hook(1), isNew = true).run { carried(Vector(x - top.x, 0.0)) }

    @Test
    fun allThatFallComeToRestWithinASecondApartWhereverTheyComeDown() {
        val random = Random(1)

        repeat(2_000) {
            val over = random.nextDouble(WIDE.toDouble())
            val falling = List(ALL) { Faller(it, Body(Vector(over + random.nextDouble(6.0), 30 + 50.0 * it), random.nextDouble(6.0)), random.nextDouble(EDGE, BACK.toDouble())) }
            val rested = checkNotNull(generateSequence(Toy(falling = falling, kept = 0).shown(none)) { it.ticked() }.take(SECOND).find { it.isAtRest })
            val lie = rested.monkeys.map { it.at }

            assertEquals(ALL, rested.landings)
            assertTrue("$lie", lie.indices.all { one -> lie.take(one).all { hypot(it.x - lie[one].x, (it.y - lie[one].y) / Monkeys.FLAT) > 5 } })
        }
    }

    @Test
    fun aMonkeyIsNeverSeenToJumpAsItIsHookedLiftedDroppedOrLands() {
        val caught = generateSequence(brought(Vector(0.0, -15.0), Vector(0.0, 13.0))) { it.ticked(it.top + Vector(0.0, 4.0), parts = PARTS) }.take(120).toList()
        val low = brought(Vector(0.0, 12.0), Vector(0.0, -6.0))
        // Let go high, low, and where it lies half over either side of the felt
        val fallen = listOf(chain(6), low, low.carried(Vector(-60.0, 0.0)), aside(3.0), aside(WIDE - 3.0)).map { held -> generateSequence(held) { it.ticked(null, parts = PARTS) }.take(120).toList() }

        assertEquals(1, caught.last().catches)
        assertTrue(caught.last().monkeys.all { it.isOfChain && it.floor == null })
        assertTrue(fallen.all { it.last().isAtRest })
        for (seen in fallen + listOf(caught)) seen.zipWithNext { was, now -> was.assertNoneJumps(now, most = 5.0) }
    }

    @Test
    fun aMonkeyThatWasCaughtLiesOnTheFeltUntilItIsLifted() {
        val caught = brought(Vector(0.0, -15.0), Vector(0.0, 18.0))
        val lifted = caught.carried(Vector(0.0, 90.0))

        assertEquals(listOf(false, true), caught.monkeys.map { it.floor != null })
        assertFalse("its own hook has yet to be over all that lie", caught.isClear)
        assertEquals(listOf(1 to null, 2 to null), lifted.monkeys.map { it.link to it.floor })
    }

    @Test
    fun aCarefulCarryNeverDropsAMonkey() {
        for (by in 0..1) for (count in listOf(2, 4, 8, ALL)) for (speed in listOf(100.0, 200.0)) for (far in listOf(90.0, -90.0)) {
            assertEquals("$count by $by at $speed for $far", count, chain(count, by).carried(Vector(far, 0.0), speed).hanging)
        }
    }

    @Test
    fun aFlickDropsAMonkeyAndSoonerFromALongChain() {
        assertEquals("what a long chain bears", ALL, chain(ALL).flicked(10.0).hanging)
        assertTrue(chain(ALL).flicked(16.0).hanging < ALL)
        assertEquals("what a short chain bears", 2, chain(2).flicked(16.0).hanging)
        assertTrue(chain(2).flicked(25.0).hanging < 2)
    }

    @Test
    fun aChainThatLosesAMonkeyHangsOnByItselfForAllToSeeAndIsThenPutDownWithWhatItKept() {
        val from = chain(4).top
        val dropped = generateSequence(chain(4).held(from + Vector(100.0, 0.0), 2)) { it.ticked(from) }.take(40).first { it.hangs > 0 }
        val last = dropped.held(null, HANGS - 1)
        val put = last.ticked()
        val down = put.held(null, 60)

        assertEquals(HANGS, dropped.hangs)
        assertTrue(dropped.hanging in 1..3)
        assertFalse(dropped.isOpen)
        assertEquals(listOf<Any?>(1, null, true), last.run { listOf(hangs, kept, hand != null) })

        assertEquals(listOf<Any?>(0, last.hanging, 0, null), put.run { listOf(hangs, kept, hanging, hand) })
        assertTrue(down.isAtRest)
        assertSame("no finger picks up another until what it kept is cleared", down, down.ticked(down.monkeys.first().at, isNew = true))
        assertNotNull(down.copy(kept = null).ticked(down.monkeys.first().at, isNew = true).hand)
    }

    @Test
    fun allTwelveHangOnTooAndArePutDownForTwelve() {
        val toy = chain(ALL).toy()
        // The last of them was caught, and is lifted only now
        val lifted = toy.copy(chain = toy.chain.dropLast(1) + toy.chain.last().copy(floor = 0.0)).shown(none).still()

        assertTrue(lifted.isWhole)
        assertEquals(HANGS, lifted.hangs)
        assertEquals(ALL, lifted.held(null, HANGS).kept)
    }

    @Test
    fun aFingerThatLiftsLetsGoOfTheChainForNothingAndEachFallsToLieClearOfTheOthers() {
        val let = chain(3).ticked(null)
        val fallen = let.held(null, 20)
        val all = fallen.monkeys.map { it.at }

        assertEquals(listOf<Any?>(null, 0, 3), let.run { listOf(hand, kept, monkeys.count { it.floor != null }) })
        assertTrue(fallen.isAtRest)
        assertEquals(3, fallen.landings)
        assertTrue(all.take(3).all { it.y in EDGE..BACK })
        assertTrue(all.indices.all { one -> (one + 1..all.lastIndex).all { (all[one] - all[it]).length > 5 } })
        assertSame("where nothing moves, it is the same piece", fallen, fallen.ticked(null))
    }

    @Test
    fun theBarrelPoursEachOntoTheFeltWithinReach() {
        val poured = (0 until ALL).fold(none) { toy, monkey -> toy.poured(Random(monkey)).held(null, 2) }.held(null, 40)

        assertEquals(ALL, poured.monkeys.size)
        assertTrue(poured.isAtRest)
        assertEquals(ALL, poured.landings)
        assertTrue(poured.monkeys.all { it.at.x in SIDE..WIDE - SIDE && it.at.y in EDGE..BACK })
    }

    @Test
    fun aPieceTellsAllOfATheToySoThatAnyDeviceGoesOnFromIt() {
        val swinging = chain(5).held(chain(5).top + Vector(30.0, 0.0), 3)

        assertEquals(swinging, swinging.toy().shown(none))
    }

    @Test
    fun whatItsHolderMakesOfItFollowsHoweverManyTicksWentByUntilTheyCanDoNoMore() {
        val raised = (1..16).runningFold(table.ticked(arm, isNew = true)) { toy, step -> toy.ticked(arm + Vector(0.0, 5.0 * step)) }
        val turn = listOf(table) + raised + raised.last().ticked(null)

        assertEquals(0, turn.last().kept)
        for ((at, toy) in turn.withIndex()) assertEquals("from $at", emptyList<Int>(), (0 until at).filterNot { toy.follows(turn[it]) })

        assertFalse("from there it goes on by itself", turn.last().ticked().follows(turn.last()))
        assertFalse("what was said in a turn before", turn.last().follows(turn.last().held(null, 30).copy(kept = null)))

        val tapped = table.ticked(arm, isNew = true).ticked(null)
        assertTrue(tapped.isAtRest && tapped.follows(table))
        assertFalse("said again as the next turn begins, where all lies as it left it", tapped.follows(tapped.copy(kept = null)))
    }

    @Test
    fun whatCannotHaveComeOfItDoesNotFollow() {
        val held = chain(3)
        val lies = held.monkeys.last()
        val let = held.copy(monkeys = held.monkeys.map { if (it.isOfChain) it.copy(link = 0, floor = 0) else it }, hand = null)
        fun with(change: Monkeys.Monkey.() -> Monkeys.Monkey) = held.copy(monkeys = held.monkeys.dropLast(1) + lies.change())

        assertTrue(held.still().follows(held))
        assertFalse("one fewer", held.copy(monkeys = held.monkeys.dropLast(1)).follows(held))
        assertFalse("one that lies has moved", with { copy(x = x + 1) }.follows(held))
        assertFalse("one on the chain that no hook caught", with { copy(link = 4, floor = y) }.follows(held))
        assertTrue(with { copy(link = 4, floor = y) }.copy(catches = held.catches + 1).follows(held))
        assertFalse("one neither on the chain nor off it", with { copy(link = -1) }.copy(catches = held.catches + 1).follows(held))
        assertFalse("fewer caught", held.follows(held.copy(catches = 1)))
        assertFalse("fewer landed", held.follows(held.copy(landings = 1)))
        assertFalse("one that lies elsewhere without landing", with { copy(x = x + 1) }.copy(catches = held.catches + 1).follows(held))
        assertFalse("the barrel tipped", held.copy(tip = 1).follows(held))
        assertFalse("a chain in no hand", held.copy(hand = null).follows(held))

        assertTrue(held.copy(hangs = HANGS).follows(held))
        assertFalse("a hang that has run on, which is its host's to do", held.copy(hangs = HANGS - 1).follows(held))
        assertTrue(let.copy(kept = 0).follows(held))
        assertFalse("put down for a score, which is its host's to do", let.copy(kept = 2).follows(held))
    }

    @Test
    fun aHolderPicksUpOnlyWithAFingerThatWasNotThereATickAgoAndTellsItsHostOnlyOfWhatChanges() {
        val screen = Screen(table)
        val slid = Screen(table)

        screen.tick(null, 3)
        assertEquals("nothing is told of a toy that lies still", emptyList<Monkeys>(), screen.told)
        screen.part(arm)
        assertEquals(1, screen.toy.hanging)
        assertEquals(listOf(screen.toy), screen.told)

        slid.tick(Vector(100.0, 250.0))
        slid.tick(arm, 3)
        assertNull("a finger that slid onto an arm picks up nothing", slid.toy.hand)
    }

    @Test
    fun aHolderGoesOnFromItsOwnToyAndTellsAHostThatShowsAnotherAgainEachSecond() {
        val screen = Screen(table, answers = false)

        screen.tick(arm)
        screen.tick(arm + Vector(0.0, 150.0), SECOND)
        assertEquals("its host is behind", 1 to 0, screen.toy.hanging to screen.shows.hanging)
        screen.tick(null)
        val all = screen.told.size
        screen.tick(null, 3 * SECOND)

        assertEquals(0, screen.toy.kept)
        assertEquals(List(3) { screen.toy }, screen.told.drop(all))
    }

    @Test
    fun aHolderDoesNoMoreOnceTheChainIsDownAndStartsOverWithTheNextTurnThoughItNeverSawItsHostEndThisOne() {
        val screen = Screen(table)

        screen.tick(arm)
        screen.tick(arm + Vector(0.0, 150.0), SECOND)
        screen.tick(null)
        val let = screen.toy
        val all = screen.told.size
        assertEquals(0, let.kept)
        assertEquals(1, let.monkeys.count { it.floor != null })

        screen.tick(arm, 2 * SECOND)
        assertEquals("its host has it fall from there", let, screen.toy)
        assertEquals(all, screen.told.size)

        val next = let.held(null, 30).copy(kept = null)
        screen.shows = next
        screen.tick(arm)
        assertEquals("with a finger that was there before, which picks up nothing", next, screen.toy)
        screen.tick(null)
        screen.tick(next.monkeys.last().hooks[0], 2)
        assertEquals(1, screen.toy.hanging)

        // Let go on the felt, a chain has landed by then, so the turn after it has counted no more
        screen.tick(null)
        val lain = screen.toy
        assertTrue(lain.isAtRest && lain.kept == 0)
        screen.shows = next
        screen.tick(null)
        assertEquals("its host is behind", lain, screen.toy)
        screen.shows = lain.copy(kept = null)
        screen.tick(null)
        assertEquals(screen.shows, screen.toy)
    }

    @Test
    fun aHolderStartsOverFromAHostThatIsAheadAsWithWhatWasToldItBeforeThisScreenBegan() {
        fun holding() = Screen(table).also { it.tick(arm, 2) }
        val held = holding().toy

        for (ahead in listOf(held.copy(catches = held.catches + 1), held.copy(landings = held.landings + 1), held.copy(hangs = HANGS), held.copy(kept = 2))) {
            assertEquals(ahead, holding().also { it.shows = ahead }.also { it.part(arm) }.holding?.was)
        }
        assertEquals("one in hand where its own all lie", held, Screen(table).also { it.tick(null) }.also { it.shows = held }.also { it.part(null) }.holding?.was)
        assertEquals("one behind", held, holding().also { it.shows = table }.also { it.part(arm) }.holding?.was)
    }
}
