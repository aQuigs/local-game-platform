package com.sqftware.gamenight.platform

import kotlin.math.ceil
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.DurationUnit
import kotlin.time.TestTimeSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PacingTest {
    /**
     * When each view is shown that the host made when it says, if it does, and that comes at so many milliseconds, as a guest shows them:
     * each once those before it are, and once it is due, which it waits for by the whole millisecond. Its seat [canAct] on each, or none.
     */
    private fun shown(views: List<Pair<Long?, Long>>, canAct: Boolean = false): List<Long> {
        val clock = TestTimeSource()
        val origin = clock.markNow()
        val pacing = Pacing(clock)
        var now = 0L

        fun waitFor(milliseconds: Long) {
            clock += milliseconds.coerceAtLeast(0).milliseconds
            now += milliseconds.coerceAtLeast(0)
        }

        return views.map { (made, comes) ->
            waitFor(comes - now)
            waitFor(ceil(pacing.wait(made, origin + comes.milliseconds, canAct).toDouble(DurationUnit.MILLISECONDS)).toLong())
            now
        }
    }

    /** Views made a tick apart, each coming so much [later], but never before the one before, as over a socket. */
    private fun ticks(vararg later: Long) = later.toList().mapIndexed { view, late -> view * TICK + late }.runningReduce(::maxOf).mapIndexed { view, comes -> view * TICK to comes }

    @Test
    fun viewsThatComeEvenlyAreShownAsTheyCome() {
        val views = ticks(40, 40, 40, 40, 40, 40)

        assertEquals(views.map { it.second }, shown(views))
    }

    @Test
    fun viewsHeldUpTogetherAreShownAtThePaceTheyWereMadeAndSoAreThoseHeldUpAsLongAfter() {
        // Three times the line stops, as when a lost packet holds up those after it, and the views it held come all at once
        val stalls = (0 until 30).map { view -> if (view % 10 in 3..6) 40L + (7 - view % 10) * TICK else 40L }

        val gaps = shown(ticks(*stalls.toLongArray())).zipWithNext { was, now -> now - was }

        assertEquals("held the first time as long as the line was, and after it as made", listOf(TICK, TICK, 5 * TICK) + List(6) { TICK }, gaps.take(9))
        assertEquals("as made from then on", List(20) { TICK }, gaps.drop(9))
    }

    @Test
    fun aViewOfWhatSomeoneCanActOnIsShownOnceThoseBeforeItAre() {
        assertEquals(listOf(40L, 106, 432, 498, 498), shown(ticks(40, 40, 300, 40) + (null to 432L)))
    }

    @Test
    fun onceTheLineIsQuickerWhatIsHeldCatchesUpTooLittleAtATimeToBeSeenToHurry() {
        val shown = shown(ticks(340, *LongArray(240) { 40 }))
        val gaps = shown.zipWithNext { was, now -> now - was }

        assertTrue("never much less than a tick apart, not ${gaps.min()}", gaps.all { it >= 62 })
        assertEquals("caught up", 240 * TICK + 40, shown.last())
    }

    @Test
    fun viewsItsSeatCanActOnAreHeldOnlyToTheGapTheyWereMadeAfterTheOneBefore() {
        assertEquals("kept a tick apart when early", listOf(40L, 106, 200), shown(listOf(0L to 40L, 66L to 60L, 132L to 200L), canAct = true))
        assertEquals("caught up as soon as the line is back", listOf(40L, 106, 432, 498, 498), shown(ticks(40, 40, 300, 40, 40), canAct = true))
    }

    @Test
    fun aViewItsSeatCanActOnAfterOneTheHostDoesNotSayWhenItMadeIsShownAsItComes() {
        assertEquals(5_040L, shown(listOf(0L to 340L, null to 1_000L, 5_000L to 5_040L), canAct = true).last())
    }

    @Test
    fun aSlowViewAfterAQuietSpellHoldsThoseAfterItNoLongerThanHalfASecondMore() {
        assertEquals(listOf(3_000L, 3_540), shown(listOf(0L to 3_000L, 3_000L to 3_040L)))
    }

    private companion object {
        const val TICK = 66L
    }
}
