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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** With less time than there is, which is long enough at random to come to a rocket. */
private object Brief : Stocked<DoomedState> by WereDoomed {
    override fun start(players: Int, rules: Rules, seed: Long) = WereDoomed.start(players, rules, seed).copy(left = 150)
}

class WereDoomedContractTest : GameContract<DoomedState>(Brief) {
    override val seeds = 1L..1L

    override fun sizes(rules: Rules) = if (rules == usual) listOf(4, 5, 7, 10) else listOf(5)

    override fun choose(snapshot: Snapshot, random: Random): Move? = sensibly(snapshot, random)

    override fun checks(playthrough: Playthrough<DoomedState>): List<MatchCheck<DoomedState>> = super.checks(playthrough) + listOf(
        { match, told -> holdsTogether(match.state, told) },
        ::nothingTellsOfWhatIsHeld,
    )

    /** No card or token is ever lost or made. */
    private fun holdsTogether(state: DoomedState, told: String) = with(state) {
        val underway = asks.mapNotNull { it.case?.event }.filter { it !in deck && laid.none { card -> card.event == it } && hands.none { held -> it in held } }.distinct()
        val cards = deck + hands.flatten() + laid.map { it.event }

        assertEquals("$told: twice over, or gone, with $underway under way", Event.entries.filter { rules[WereDoomed.inRoom] || !it.isInRoom }, cards.sorted())
        for (token in Token.entries) assertTrue("$told: more $token than there are", purses.sumOf { it[token] } + (if (token == Token.RESOURCE) project else 0) <= token.many)
        assertTrue("$told: less than nothing in $purses", purses.all { it.resources >= 0 && it.influence >= 0 } && project >= 0)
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
        val other = state.copy(hands = hands, deck = deck)

        for (seat in match.seats) {
            val (shown, instead) = listOf(state, other).map { WereDoomed.view(it, seat) }

            assertEquals("$told, $seat", shown.unpeeked, instead.unpeeked)
            assertEquals("$told, $seat", moves(state, seat).filterNot(shown::isSecret), moves(other, seat).filterNot(instead::isSecret))
        }
    }

    private fun moves(state: DoomedState, seat: Seat) = WereDoomed.choices(state, seat).map { it.move }
}

/** A player who mostly does what the game waits for, and seldom what only holds it up. */
internal fun sensibly(snapshot: Snapshot, random: Random): Move? {
    val (rare, usual) = snapshot.moves.partition { it == WereDoomed.countDown || it is Move.PointAt && (it.word in setOf("Caught!", "Caught cheating!") || it.pile == WereDoomed.box) || it is Move.Say && it.bid != null }
    val few = rare.filter { it !is Move.Say || it.bid == null || it.bid!!.count <= 6 }

    return when {
        WereDoomed.flip in usual -> WereDoomed.flip
        random.nextInt(6) == 0 -> null
        usual.isEmpty() || few.isNotEmpty() && random.nextInt(8) == 0 -> few.randomOrNull(random)
        else -> usual.random(random)
    }
}
