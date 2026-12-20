package com.sqftware.gamenight.games.labyrinth

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.clock
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private val TICK = 50.milliseconds
private const val SECOND = 20

/** How many seconds there are to count down before each round. */
private const val COUNT = 3

/** How many ticks a round lasts at most. */
internal const val LONGEST = 120 * SECOND

/** How long the scores of a round show before the next starts. */
private val SCORES = 4.seconds

/**
 * Where everyone is in the [round] being played: so many seconds into the [count] before it starts, or so many [ticks] into it, with a [board] each.
 * Each round's [scores] are added once it is over.
 */
data class LabyrinthState(val rounds: Int, val boards: List<Board>, val round: Int = 0, val count: Int = COUNT, val ticks: Int = 0, val scores: List<List<Int>> = emptyList()) {
    val isRolling: Boolean get() = count == 0 && scores.size == round

    /** The seats whose balls are yet to fall in or reach the end. */
    val unfinished: List<Seat> get() = boards.indices.filterNot { boards[it].isDone }.map(::Seat)

    val totals: Scores get() = boards.indices.associate { seat -> setOf(Seat(seat)) to scores.sumOf { it[seat] } }
}

/** BRIO's Labyrinth: everyone tilts a board of their own at once, to roll a steel ball along a line past the holes, for the number by the hole it falls into. */
object Labyrinth : Game<LabyrinthState> {
    val rounds = RuleOption.Pick("labyrinth.rounds", "Rounds", listOf(1, 3, 5), default = 3)

    override val name = "Labyrinth"
    override val wire = 128
    override val players = 1..6
    override val options = listOf(rounds)
    override val category = GameCategory.MARBLES
    override val inPlay = MidGame(150, deal = 2)
    override val hasHands = false
    override val takesTurns = false
    override val hasChoices = false

    fun pile(seat: Seat) = PileId("board", seat)

    override fun howToPlay(rules: Rules) = paragraphs(
        "Tilt your phone to roll your steel ball along the line, from the arrow to ✱ 60, past the holes. Everyone plays the same board at once, each on their own phone. In a browser, press and hold your board to tilt it toward your finger.",
        "However you hold your phone as the count ends, that is level.",
        "If your ball falls into a hole, your round is over and you score the number by that hole. Where a hole has two numbers, it's the one for how far along the line you'd got. Reach ✱ to score 60.",
        "A round ends once every ball has fallen in or reached the end, or after 2 minutes, when a ball still rolling scores the last number it passed.",
        if (rules[rounds] == 1) "The highest score wins." else "After ${rules[rounds]} rounds, the highest total wins.",
    )

    override fun start(players: Int, rules: Rules, seed: Long) = LabyrinthState(rules[rounds], List(players) { Board() })

    /** The count, then the scores of a round, through which nobody can tilt. */
    override fun onward(state: LabyrinthState): LabyrinthState? = when {
        state.count > 0 -> state.copy(count = state.count - 1)
        state.isRolling || state.scores.size == state.rounds -> null
        else -> LabyrinthState(state.rounds, state.boards.map { Board() }, state.round + 1, scores = state.scores)
    }

    override fun pause(state: LabyrinthState): Duration = if (state.count > 0) 1.seconds else SCORES

    override fun timer(state: LabyrinthState): Duration? = TICK.takeIf { state.isRolling }

    override fun showsTimer(state: LabyrinthState) = false

    /** Even with its ball fallen in, a board leans as its player tilts it, so what is offered never changes in a round. */
    override fun choices(state: LabyrinthState, seat: Seat): List<Choice<LabyrinthState>> =
        if (!state.isRolling) emptyList() else listOf(Move.Tilt(pile(seat)).then { made -> state.copy(boards = state.boards.with(seat, state.boards[seat.index].tilted(made))) })

    // Time that only goes by, which a move does as well just after
    override fun isDeadline(state: LabyrinthState) = false

    override fun timeUp(state: LabyrinthState): LabyrinthState {
        val boards = state.boards.map { it.rolled(TICK.inWholeMilliseconds / 1000.0) }
        val ticks = state.ticks + 1
        val isOver = boards.all { it.isDone } || ticks >= LONGEST

        return state.copy(boards = boards, ticks = ticks, scores = if (isOver) state.scores + listOf(boards.map { it.score }) else state.scores)
    }

    override fun view(state: LabyrinthState, seat: Seat): TableView {
        val piles = state.boards.mapIndexed { at, board -> PileView(pile(Seat(at)), board.label, PileLayout.STACK, listOf(board.maze.copy(round = state.round)), kind = PieceKind.MAZE) }
        val left = (LONGEST - state.ticks + SECOND - 1) / SECOND
        val scored = state.scores.getOrNull(state.round)

        return TableView(
            piles,
            notice = when {
                state.count > 0 -> Notice("${state.count}", isPassing = true)
                scored != null -> Notice("Round ${state.round + 1}: " + scored.withIndex().joinToString(", ") { (at, score) -> "${Seat(at).named} $score" }, sound = Sound.TIME_UP.takeIf { state.ticks >= LONGEST })
                state.ticks < SECOND -> Notice("Go!", isPassing = true)
                else -> null
            },
            facts = listOfNotNull(Fact("Round", "${state.round + 1} of ${state.rounds}"), Fact("Time", clock(left)).takeIf { state.isRolling }) + state.totals.facts("Points"),
            holdsTaps = false,
            // While its ball rolls, each screen says how it tilts the board
            ask = if (state.isRolling && state.boards[seat.index].isDone) "Waiting on ${state.unfinished.named}" else "",
        )
    }

    override fun outcome(state: LabyrinthState): Outcome? = if (state.scores.size < state.rounds) null else placedByHighest(state.boards.size) { seat -> state.totals.getValue(setOf(seat)) }

    override val stats: Stats<LabyrinthState> = Stats(
        most("Best round") { seat -> ended()?.get(seat.index) },
        count("Finishes") { seat -> starts { it.boards[seat.index].isHome } },
        rounds = Rounds("round", points = LabyrinthState::totals) { ended() != null },
    )

    /** The scores of the round this ended, if it did. */
    private fun Change<LabyrinthState>.ended(): List<Int>? = after.scores.lastOrNull().takeIf { after.scores.size > before.scores.size }

    private val Board.label: String get() = when {
        isHome -> "made it to $FINISH"
        hole != null -> "fell in at $score"
        score == 0 -> "at the start"
        else -> "at $score"
    }
}
