package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.partners
import com.sqftware.gamenight.table.teamsAcross
import kotlin.random.Random

/** Where a hand of a [TrickGame] stands. */
interface TrickState {
    val tricks: Tricks

    /** Feeds the next deal. */
    val seed: Long

    /** Whether the hand is done, as once its last trick is played. */
    val isHandOver: Boolean get() = tricks.over
}

/**
 * A game of hands played for [Tricks], by four as [partners] where it is [partnered]. What comes before the tricks, how the cards rank and what a
 * hand scores are each game's own.
 */
abstract class TrickGame<S : TrickState>(private val partnered: Boolean = false) : CardGame<S> {
    final override val hasHands = true
    final override val isSortedBySuit = true

    /** What a hand that is over came to. */
    protected abstract fun S.handWord(): Notice?

    /** What the [winner] of the trick on the table is said to do. */
    protected open fun S.trickWord(winner: Seat): String = "wins the trick"

    /** What [seat] is told while there is no trick to take, as that it is to bid. */
    protected open fun S.prompt(seat: Seat): Notice? = null

    /** The [TableView.ask] of [seat]. */
    protected open fun S.ask(seat: Seat): String = ""

    final override fun table(state: S) = state.tricks.table

    final override fun notice(state: S, seat: Seat): Notice? = outcome(state)?.lastWord() ?: when {
        state.isHandOver -> state.handWord()
        else -> state.tricks.winner?.let { Notice(state.trickWord(it), it) } ?: state.prompt(seat)
    }

    override fun view(state: S, seat: Seat): TableView = super.view(state, seat).copy(ask = state.ask(seat))

    // Kotlin gets the name of a game's super call wrong where a value class is in it, as Duration or Seat, unless this class declares the method too
    override fun pause(state: S) = super.pause(state)

    override fun teams(players: Int, rules: Rules) = if (partnered) teamsAcross(2, each = 2) else null

    override fun teams(state: S) = if (partnered) partners else emptyList()

    protected val Change<S>.isHandOver get() = starts { it.isHandOver }

    /** What [after] makes of the next hand's tricks, as [Tricks.dealt], and of the seed for the one after. */
    protected fun S.dealt(each: Int, leader: Seat, to: List<Seat> = tricks.playing, without: Set<Card> = emptySet(), after: (Tricks, Long) -> S): S {
        val random = Random(seed)

        return after(Tricks.dealt(tricks.table, to, each, leader, random, without), random.nextLong())
    }
}
