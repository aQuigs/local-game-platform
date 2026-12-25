package com.sqftware.gamenight.games.weredoomed

import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cards are canceled and players eliminated at any moment, so whatever is asked, the game has to go on without either. */
class InterruptedTest {
    private val cut = mutableSetOf<Any>()
    private val failures = mutableListOf<Pair<String, Throwable>>()

    @Test
    fun theGameGoesOnWhateverIsCutShort() {
        for (seed in SEEDS) {
            val random = Random(seed)

            generateSequence(WereDoomed.start(4 + (seed % 7).toInt(), Rules.DEFAULT, seed)) { it.next(random) }.take(LONGEST).takeWhile { it.stage !is Stage.Over }.forEach { state ->
                for ((what, without) in state.interruptions()) if (cut.add(what)) runCatching {
                    val after = generateSequence(without.goingOn()) { if (it.stage is Stage.Over) null else it.next(random) }.take(60).onEach { it.check(what) }.last()
                    if (random.nextInt(10) == 0) after.finished(random, what)
                }.onFailure { failures += "$what: $it" to it }
            }
        }
        failures.groupBy { (_, why) -> why.stackTrace.filter { "weredoomed" in it.className }.take(3) }.forEach { (at, each) -> println("FAILURE ${each.size}x ${each.first().first.take(420)}\n   $at") }
        assertTrue("${failures.size} failures", failures.isEmpty())
        println("FAILURE none: ${cut.size} cut short")
        assertTrue("only ${cut.size} were cut short", cut.size > 300)
    }

    /** What could happen right now to what is asked, each with what it is asked about. */
    private fun DoomedState.interruptions(): List<Pair<Any, DoomedState>> {
        if (stage == Stage.Flip) return emptyList()
        val ask = asks.lastOrNull()
        val asked = listOf(ask?.case?.event ?: ask?.let { it::class.java.simpleName } ?: stage::class.java.simpleName, ask?.case?.step, asks.size)
        val cards = cancelable(living.firstOrNull() ?: return emptyList()).filter { it.holder == null }

        return living.map { listOf(asked, it in ask?.awaited.orEmpty(), ask?.case?.by == it, ask?.case?.answered?.contains(Option.Who(it))) to eliminating(it) } +
            cards.map { listOf(asked, if (it.event == ask?.case?.event) "itself" else it.event) to canceling(it) }
    }

    private fun DoomedState.next(random: Random): DoomedState {
        WereDoomed.onward(this)?.let { return it }
        val choices = everyone.flatMap { WereDoomed.choices(this, it) }

        return if (stage != Stage.Flip && (choices.isEmpty() || random.nextInt(3) == 0)) WereDoomed.timeUp(this) else choices.random(random).run { effect(move) }
    }

    private fun DoomedState.check(what: Any) {
        assertEquals("$what: cards are lost or doubled", Event.entries, (deck + hands.flatten() + laid.map { it.event }).sorted())
        assertTrue("$what: $purses", purses.all { it.resources >= 0 && it.influence >= 0 } && project >= 0)
        assertTrue("$what: waits on someone who is gone in $asks", asks.all { ask -> ask.awaited.all { isIn(it) || ask.case?.event == Event.SLEEPING_GIANT } && (ask.awaited.isNotEmpty() || ask is Ask.Falling || (ask as? Ask.Pick)?.outcome != null) })
        assertTrue("$what: $stage", (stage as? Stage.Board)?.seated.orEmpty().all(::isIn))
    }

    private fun DoomedState.finished(random: Random, what: Any) =
        assertTrue("$what: never ends", generateSequence(this) { if (it.stage is Stage.Over) null else it.next(random) }.take(LONGEST).any { it.stage is Stage.Over })

    private companion object {
        val SEEDS = System.getenv("SEEDS")?.split("-")?.let { (from, to) -> from.toLong()..to.toLong() } ?: 1L..8L
        const val LONGEST = 60_000
    }
}
