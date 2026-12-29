package com.sqftware.gamenight.table

import kotlin.time.Duration.Companion.minutes
import kotlinx.serialization.Serializable

/**
 * The smallest game that has turns, a house rule and an end, for testing without a real game's rules:
 * seats take turns removing 1 or 2 from a count, and whoever takes the last one wins.
 */
object Countdown : Game<Countdown.State> {
    @Serializable
    data class State(val left: Int, val turn: Seat, val players: Int, val winner: Seat? = null)

    val startOption = RuleOption.Pick("countdown.start", "Count to start from", choices = listOf(5, 10, 21), default = 10)

    override val name = "Countdown"
    override val overview = "Count down together by one or two. Whoever comes to nothing wins."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val players = 2..3
    override val options = listOf(startOption)
    override val category = GameCategory.CARDS
    override val hasHands = false
    override val serializer = State.serializer()

    override fun howToPlay(rules: Rules) = paragraphs("On your turn, take 1 or 2 from the ${rules[startOption]} there are. Whoever takes the last one wins.")

    override fun start(players: Int, rules: Rules, seed: Long) = State(rules[startOption], Seat(seed.mod(players)), players)

    override fun choices(state: State, seat: Seat) = if (seat == state.turn) takes(state, seat) else emptyList()

    fun takes(state: State, seat: Seat): List<Choice<State>> = listOf(1, 2).filter { it <= state.left }.map { count ->
        taking(count).then { state.copy(left = state.left - count, turn = Seat((seat.index + 1) % state.players), winner = seat.takeIf { count == state.left }) }
    }

    override fun view(state: State, seat: Seat) = TableView(emptyList(), Notice("${state.left}"), listOf(Fact("Left", "${state.left}")))

    override fun outcome(state: State) = state.winner?.let { wonBy(setOf(it), state.players) }

    override val inPlay = MidGame(2)

    override val stats: Stats<State> = Stats(sum("Taken") { seat -> if (this.seat == seat) before.left - after.left else 0 })
}

/** As [Countdown], except that nobody waits their turn. */
object Scramble : Game<Countdown.State> by Countdown {
    override val players = 2..8
    override val usualMost = 8

    override fun choices(state: Countdown.State, seat: Seat) = Countdown.takes(state, seat)
}

/** As [Countdown], except that there is less and less time after time, and nobody wins what that takes last. */
object Dwindling : Game<Countdown.State> by Countdown {
    override val players = 1..3

    override fun timer(state: Countdown.State) = 1.minutes

    override fun timeUp(state: Countdown.State) = state.copy(left = state.left - 1)

    override fun outcome(state: Countdown.State) = if (state.left > 0) null else drawn(state.players)
}

fun taking(count: Int): Move = Move.Say("$count")

private val Move.taken get() = (this as Move.Say).word.toInt()

val Snapshot.takes: List<Int> get() = moves.map { it.taken }

val Snapshot.left: Int get() = checkNotNull(view.notice).text.toInt()
