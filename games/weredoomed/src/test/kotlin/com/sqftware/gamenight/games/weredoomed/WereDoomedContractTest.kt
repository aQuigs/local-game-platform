package com.sqftware.gamenight.games.weredoomed

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.MatchCheck
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Stocked
import kotlin.random.Random
import org.junit.Assert.assertTrue

/** With less time than there is, which is long enough at random to come to a rocket. */
private object Brief : Stocked<DoomedState> by WereDoomed {
    override fun start(players: Int, rules: Rules, seed: Long) = WereDoomed.start(players, rules, seed).copy(left = 150)
}

class WereDoomedContractTest : GameContract<DoomedState>(Brief) {
    override val seeds = 1L..(System.getenv("SEEDS")?.toLong() ?: 1L)

    override fun sizes(rules: Rules) = listOf(5)

    override fun choose(snapshot: Snapshot, random: Random): Move? = sensibly(snapshot, random)

    override fun checks(playthrough: Playthrough<DoomedState>): List<MatchCheck<DoomedState>> = super.checks(playthrough) + listOf(
        { match, told -> holdsTogether(match.state, told) },
        ::nothingTellsOfWhatIsHeld,
    )

    private fun holdsTogether(state: DoomedState, told: String) = with(state) {
        assertWhole(told)
        assertTrue("$told: the dead have $purses", (everyone + reptilians + ai).all { isIn(it) || this[it].total == 0 && hands.getOrElse(it.index) { emptyList() }.isEmpty() })
    }

    private fun nothingTellsOfWhatIsHeld(match: Match<DoomedState>, told: String) {
        val state = match.state
        val down = state.hands.flatten() + state.deck.filter { it.isClandestine }
        val mixed = down.shuffled(Random(match.version)).toMutableList()
        val hands = state.hands.map { held -> held.map { mixed.removeFirst() } }
        val deck = state.deck.map { if (it.isClandestine) mixed.removeFirst() else it }

        // Whoever plays one says what it is
        if (state.asks.any { it.case?.event?.isClandestine == true }) return
        assertAlikeWithoutAPeek(match, state.copy(hands = hands, deck = deck), told)
    }
}

/** A player who mostly does what the game waits for, seldom what only holds it up, and mostly points at whom everyone does, or votes would never end. */
internal fun sensibly(snapshot: Snapshot, random: Random): Move? {
    val (rare, usual) = snapshot.moves.partition { it == WereDoomed.countDown || it is Move.PointAt && (it.word in setOf("Caught!", "Caught cheating!") || it.pile == WereDoomed.box) || it is Move.Say && it.bid != null }
    val few = rare.filter { it !is Move.Say || it.bid == null || it.bid!!.count <= 6 }
    val isIdle = usual.isEmpty() && few.none { it is Move.Say && it.bid != null }
    val first = Move.Point(checkNotNull(snapshot.view.piles.firstOrNull { it.id.name == "civilization" }?.id?.seat ?: Seat(0)))

    return when {
        WereDoomed.flip in usual -> WereDoomed.flip
        random.nextInt(6) == 0 || isIdle && random.nextInt(8) > 0 -> null
        usual.isEmpty() || few.isNotEmpty() && random.nextInt(8) == 0 -> few.randomOrNull(random)
        usual.all { it is Move.Point } && random.nextInt(8) > 0 -> first.takeIf { it in usual }
        else -> usual.random(random)
    }
}
