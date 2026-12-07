package com.sqftware.gamenight.platform

import kotlinx.serialization.builtins.serializer

/**
 * The smallest game that has turns, a house rule and an end, for testing the platform without a real game's rules:
 * seats take turns removing 1 or 2 from a count, and whoever takes the last one wins.
 */
object Countdown : Game<Countdown.State, Int, Int> {
    data class State(val left: Int, val turn: Seat, val players: Int, val winner: Seat? = null)

    val startOption = RuleOption.Pick("countdown.start", "Count to start from", choices = listOf(5, 10, 21), default = 10)

    val wire = Wire(version = 1, Int.serializer(), Int.serializer())

    override val name = "Countdown"
    override val players = 2..3
    override val options = listOf(startOption)

    override fun howToPlay(rules: Rules) = listOf("On your turn, take 1 or 2 from the ${rules[startOption]} there are. Whoever takes the last one wins.")

    override fun start(players: Int, rules: Rules, seed: Long) = State(rules[startOption], Seat(seed.mod(players)), players)

    override fun legalMoves(state: State, seat: Seat) =
        if (seat == state.turn && state.winner == null) listOf(1, 2).filter { it <= state.left } else emptyList()

    override fun play(state: State, seat: Seat, move: Int): State {
        val left = state.left - move

        return state.copy(left = left, turn = Seat((seat.index + 1) % state.players), winner = seat.takeIf { left == 0 })
    }

    override fun view(state: State, seat: Seat) = state.left

    override fun outcome(state: State) = state.winner?.let { Outcome(listOf(setOf(it), (seats(state.players) - it).toSet())) }
}
