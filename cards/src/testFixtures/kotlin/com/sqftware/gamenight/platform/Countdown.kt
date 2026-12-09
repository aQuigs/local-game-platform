package com.sqftware.gamenight.platform

import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.TableView

/**
 * The smallest game that has turns, a house rule and an end, for testing without a real game's rules:
 * seats take turns removing 1 or 2 from a count, and whoever takes the last one wins.
 */
object Countdown : Game<Countdown.State> {
    data class State(val left: Int, val turn: Seat, val players: Int, val winner: Seat? = null)

    val startOption = RuleOption.Pick("countdown.start", "Count to start from", choices = listOf(5, 10, 21), default = 10)

    override val name = "Countdown"
    override val players = 2..3
    override val options = listOf(startOption)
    override val hasHands = false

    override fun howToPlay(rules: Rules) = listOf("On your turn, take 1 or 2 from the ${rules[startOption]} there are. Whoever takes the last one wins.")

    override fun start(players: Int, rules: Rules, seed: Long) = State(rules[startOption], Seat(seed.mod(players)), players)

    override fun legalMoves(state: State, seat: Seat) =
        if (seat == state.turn && state.winner == null) listOf(1, 2).filter { it <= state.left }.map(::taking) else emptyList()

    override fun play(state: State, seat: Seat, move: CardMove): State {
        val left = state.left - move.taken

        return state.copy(left = left, turn = Seat((seat.index + 1) % state.players), winner = seat.takeIf { left == 0 })
    }

    override fun view(state: State, seat: Seat) = TableView(emptyList(), Notice("${state.left}"))

    override fun outcome(state: State) = state.winner?.let { Outcome(listOf(setOf(it), (seats(state.players) - it).toSet())) }
}

/** As [Countdown], except that nobody waits their turn. */
object Scramble : Game<Countdown.State> by Countdown {
    override val players = 2..8

    override fun legalMoves(state: Countdown.State, seat: Seat) = Countdown.legalMoves(state, state.turn)
}

fun taking(count: Int): CardMove = CardMove.Say("$count")

private val CardMove.taken get() = (this as CardMove.Say).word.toInt()

val Snapshot.takes: List<Int> get() = moves.map { it.taken }

val Snapshot.left: Int get() = checkNotNull(view.notice).text.toInt()
