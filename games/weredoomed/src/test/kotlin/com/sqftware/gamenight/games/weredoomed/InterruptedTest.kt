package com.sqftware.gamenight.games.weredoomed

import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.leaveToCiWhenQuick
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cards are canceled and players eliminated at any moment, so whatever is asked, the game has to go on without either. */
class InterruptedTest {
    @Test
    fun theGameGoesOnWhateverIsCutShort() {
        leaveToCiWhenQuick()
        val cut = mutableSetOf<Any>()

        for (seed in 1L..8L) {
            val random = Random(seed)

            WereDoomed.start(4 + (seed % 7).toInt(), Rules.DEFAULT, seed).playedOn(random).forEach { state ->
                for ((what, without) in state.interruptions()) if (cut.add(what)) {
                    val after = without.goingOn().playedOn(random).take(60).onEach { it.check(what) }.last()

                    if (random.nextInt(10) == 0) assertTrue("$what: never ends", after.playedOn(random).any { it.stage is Stage.Over })
                }
            }
        }
        assertTrue("only ${cut.size} were cut short", cut.size > 300)
    }

    /** What could happen right now to what is asked, each with what it is asked about. */
    private fun DoomedState.interruptions(): List<Pair<Any, DoomedState>> {
        if (stage == Stage.Flip || stage is Stage.Over) return emptyList()
        val ask = asks.lastOrNull()
        val asked = listOf(ask?.case?.event ?: ask?.let { it::class.java.simpleName } ?: stage::class.java.simpleName, ask?.case?.step, asks.size)
        val cards = cancelable(living.firstOrNull() ?: return emptyList()).filter { it.holder == null }

        return living.map { listOf(asked, it in ask?.awaited.orEmpty(), ask?.case?.by == it, ask?.case?.answered?.contains(Option.Who(it))) to eliminating(it) } +
            cards.map { listOf(asked, if (it.event == ask?.case?.event) "itself" else it.event) to canceling(it) }
    }

    /** Each moment of the game from here on, played at random to its end. */
    private fun DoomedState.playedOn(random: Random) = generateSequence(this) { if (it.stage is Stage.Over) null else it.next(random) }.take(LONGEST)

    private fun DoomedState.next(random: Random): DoomedState {
        WereDoomed.onward(this)?.let { return it }
        val choices = everyone.flatMap { WereDoomed.choices(this, it) }

        return if (stage != Stage.Flip && (choices.isEmpty() || random.nextInt(3) == 0)) WereDoomed.timeUp(this) else choices.random(random).run { effect(move) }
    }

    private fun DoomedState.check(what: Any) {
        assertWhole("$what")
        assertTrue("$what: waits on someone who is gone in $asks", asks.all { ask -> ask.awaited.all { isIn(it) || ask.case?.event == Event.SLEEPING_GIANT } && (ask.awaited.isNotEmpty() || ask is Ask.Falling || (ask as? Ask.Pick)?.outcome != null) })
        assertTrue("$what: $stage", (stage as? Stage.Board)?.seated.orEmpty().all(::isIn))
    }

    private companion object {
        const val LONGEST = 60_000
    }
}
