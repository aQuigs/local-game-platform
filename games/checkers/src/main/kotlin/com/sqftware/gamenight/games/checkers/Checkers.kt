package com.sqftware.gamenight.games.checkers

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Checker
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Repeats
import com.sqftware.gamenight.table.Resigning
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Talk
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** What the seat whose turn it is has to do. */
@Serializable
sealed interface Stage {
    @Serializable
    data object Moving : Stage

    /** To go on with the checker that has jumped to [at]. */
    @Serializable
    data class Jumping(val at: Square) : Stage

    /** To king the man that has come to [at]. */
    @Serializable
    data class Crowning(val at: Square) : Stage
}

@Serializable
data class CheckersState(
    /** The seat that goes first. */
    val black: Seat,
    val rules: Rules,
    val position: Map<Square, Checker>,
    val turn: Seat = black,
    val stage: Stage = Stage.Moving,
    /** What each seat has jumped. */
    val taken: List<List<Checker>> = listOf(emptyList(), emptyList()),
    /** Where the last turn went, from its first square to its last so far. */
    val path: List<Square> = emptyList(),
    /** How many turns there have been since a checker was jumped or a man moved. */
    val quiet: Int = 0,
    /** How often each position has come up since then. Each move takes a king one row on, so in the same position it is always the same seat's turn. */
    val seen: Repeats<Position> = Repeats<Position>().and(position),
    val talk: Talk = Talk(),
    /** Both seats, if it is a draw. */
    val winners: Set<Seat> = emptySet(),
    val said: Notice? = Notice("goes first", black),
)

/** Checkers, as it is played in America: two seats jump each other's checkers until one has none left that can move. */
object Checkers : Game<CheckersState> {
    val jumpOption = RuleOption.Switch("checkers.jump", "You have to jump if you can", default = true)

    override val name = "Checkers"
    override val overview = "Move diagonally, jump over the other player's checkers to take them, and get one of yours to the far side to make it a king."
    override val traits = Traits(Length.MEDIUM, Difficulty.EASY)
    override val serializer = CheckersState.serializer()
    override val wire = 60
    override val players = 2..2
    override val options = listOf(jumpOption)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(25)
    override val hasHands = false

    internal val stop = Move.Say("Stop jumping")

    /** Forty for each seat. */
    private const val QUIET = 80

    internal fun king(square: Square) = Move.Flip(square.pile, square.pile, "King me")

    override fun howToPlay(rules: Rules): List<Lesson> = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long): CheckersState {
        val black = seats(players).random(Random(seed))
        val men = board.squares.mapNotNull { square -> square.starter?.let { square to Checker(if (it == black) PieceColor.BLACK else PieceColor.RED) } }

        return CheckersState(black, rules, men.toMap())
    }

    override fun choices(state: CheckersState, seat: Seat): List<Choice<CheckersState>> {
        val talk = state.talk.choices(seat, state.turn, said = { talk, how -> state.copy(talk = talk, said = how) }, agreed = { state.drawn("It's a draw") })
        if (seat != state.turn || state.talk.isOffered) return talk

        val steps = state.steps.map { step -> Move.Play(step.from.pile, listOf(0), step.to.pile).then { state.stepped(step) } }

        return when (val stage = state.stage) {
            Stage.Moving -> steps + talk
            is Stage.Jumping -> if (state.mustJump) steps else steps + stop.then { state.passed() }
            is Stage.Crowning -> listOf(king(stage.at).then { state.crowned(stage.at) })
        }
    }

    override fun outcome(state: CheckersState): Outcome? = wonBy(state.winners)

    override val resigning = Resigning<CheckersState>(room = { it.stage == Stage.Moving && !it.talk.isOffered }) { state, by -> state.copy(winners = setOf(by)) }

    override val stats: Stats<CheckersState> = Stats(
        count("Checkers taken") { seat -> jumps(seat) },
        most("Most in one turn") { seat -> if (jumps(seat)) after.path.size - 1 else null },
        count("Kings made") { seat -> this.seat == seat && before.stage is Stage.Crowning },
        atTheEnd("Kings taken") { seat -> taken[seat.index].count { it.crowned } },
    )

    private fun Change<CheckersState>.jumps(seat: Seat): Boolean = after.taken[seat.index].size > before.taken[seat.index].size

    override fun view(state: CheckersState, seat: Seat): TableView {
        val taken = seats(2).map { PileView(PileId("taken", it), "", PileLayout.ROW, state.taken[it.index], kind = PieceKind.CHECKER) }
        val colors = seats(2).map { Fact(state.color(it).word, seats = setOf(it)) }

        return TableView(board.squares.map { state.seen(it, seat) } + taken, state.said, colors)
    }

    /** A [square] as it lies in front of [seat]. */
    private fun CheckersState.seen(square: Square, seat: Seat): PileView {
        val checker = position[square]
        val winner = winners.singleOrNull()
        val glow = if (winners.isEmpty()) Glow.MOVED.takeIf { square in path } else Glow.WON.takeIf { winner != null && checker?.color == color(winner) }

        return square.holding(checker, PieceKind.CHECKER, board.cell(square, isTurned = seat.index == 1), glow)
    }

    private fun CheckersState.color(seat: Seat) = if (seat == black) PieceColor.BLACK else PieceColor.RED

    private val CheckersState.mustJump get() = rules[jumpOption]

    /** The hops there are to choose from. */
    private val CheckersState.steps: List<Step> get() {
        val movable = (stage as? Stage.Jumping)?.let { listOf(it.at) } ?: position.filterValues { it.color == color(turn) }.keys
        val hops = movable.flatMap { position.stepsFrom(it, forward(turn)) }
        val jumps = hops.filter { it.over != null }

        return if (stage is Stage.Jumping || mustJump && jumps.isNotEmpty()) jumps else hops
    }

    private fun CheckersState.stepped(step: Step): CheckersState {
        val checker = position.getValue(step.from)
        val jumped = step.over?.let(position::getValue)
        val after = copy(
            position = position - setOfNotNull(step.from, step.over) + (step.to to checker),
            taken = taken.mapIndexed { index, pieces -> if (index == turn.index) pieces + listOfNotNull(jumped) else pieces },
            path = if (stage is Stage.Jumping) path + step.to else listOf(step.from, step.to),
            quiet = if (jumped == null && checker.crowned) quiet + 1 else 0,
            stage = Stage.Jumping(step.to),
        )

        return when {
            !checker.crowned && step.to.row == kingRow(turn) -> after.copy(stage = Stage.Crowning(step.to), said = Notice("gets a king", turn))
            jumped != null && after.steps.isNotEmpty() -> after.copy(said = Notice("can jump again", turn))
            else -> after.passed()
        }
    }

    private fun CheckersState.crowned(at: Square) = copy(position = position + (at to position.getValue(at).copy(crowned = true))).passed()

    private fun CheckersState.passed(): CheckersState {
        val next = turn.other
        val passed = copy(turn = next, stage = Stage.Moving, seen = seen.and(position, isFresh = quiet == 0), talk = Talk(), said = null)
        val steps = passed.steps

        return when {
            position.values.none { it.color == color(next) } -> passed.wonBy(turn, "takes the last checker and wins")
            steps.isEmpty() -> passed.wonBy(turn, "wins, since ${color(next).word} can't move")
            quiet >= QUIET -> passed.drawn("It's a draw, after 40 moves each without a jump")
            passed.seen.isDraw -> passed.drawn(Repeats.DRAW)
            mustJump && steps.any { it.over != null } -> passed.copy(said = Notice("has to jump", next))
            else -> passed
        }
    }

    private fun CheckersState.wonBy(seat: Seat, how: String) = copy(winners = setOf(seat), said = Notice(how, seat))

    private fun CheckersState.drawn(how: String) = copy(winners = seats(2).toSet(), said = Notice(how))
}
