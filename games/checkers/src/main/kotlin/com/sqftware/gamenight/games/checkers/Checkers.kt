package com.sqftware.gamenight.games.checkers

import com.sqftware.gamenight.table.Checker
import com.sqftware.gamenight.table.CheckerColor
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.EarlyEnd
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Talk
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random

/** What the seat whose turn it is has to do. */
sealed interface Stage {
    data object Moving : Stage

    /** To go on with the checker that has jumped to [at]. */
    data class Jumping(val at: Square) : Stage

    /** To king the man that has come to [at]. */
    data class Crowning(val at: Square) : Stage
}

data class CheckersState(
    /** The seat that goes first. */
    val black: Seat,
    val mustJump: Boolean,
    val position: Map<Square, Checker>,
    val turn: Seat = black,
    val stage: Stage = Stage.Moving,
    /** What each seat has jumped. */
    val taken: List<List<Checker>> = listOf(emptyList(), emptyList()),
    /** Where the last turn went, from its first square to its last so far. */
    val path: List<Square> = emptyList(),
    /** How many turns there have been since a checker was jumped or a man moved. */
    val quiet: Int = 0,
    val talk: Talk = Talk(),
    /** Both seats, if it is a draw. */
    val winners: Set<Seat> = emptySet(),
    val said: Notice? = Notice("goes first", black),
)

/** Checkers, as it is played in America: two seats jump each other's checkers until one has none left that can move. */
object Checkers : Game<CheckersState> {
    val jumpOption = RuleOption.Switch("checkers.jump", "You have to jump if you can", default = true)

    override val name = "Checkers"
    override val players = 2..2
    override val options = listOf(jumpOption)
    override val medium = PieceKind.CHECKER
    override val hasHands = false

    internal val stop = Move.Say("Stop jumping")

    /** Forty for each seat. */
    private const val QUIET = 80

    internal fun king(square: Square) = Move.Flip(square.pile, square.pile, "King me")

    override fun howToPlay(rules: Rules): List<String> {
        val jumping = if (rules[jumpOption]) {
            "If you can jump, you have to, and you keep jumping with that checker as long as you can."
        } else {
            "You can keep jumping with that checker as long as there is another, or stop."
        }

        return listOf(
            "Take all of the other player's checkers, or leave them with no move.",
            "Black goes first. Move one checker a turn, forward along a diagonal to the next dark square. Tap it and then where it goes, or drag it there.",
            "Jump over one of theirs to take it, if it is next to yours with an empty square past it. $jumping",
            "A checker that reaches the far side becomes a king. Tap it to crown it. That ends your turn.",
            "Kings move and jump backward too.",
            "If you both move 40 times in a row with nothing but kings, and nothing is jumped, it's a draw.",
        )
    }

    override fun start(players: Int, rules: Rules, seed: Long): CheckersState {
        val black = seats(players).random(Random(seed))
        val men = board.squares.mapNotNull { square -> square.starter?.let { square to Checker(if (it == black) CheckerColor.BLACK else CheckerColor.RED) } }

        return CheckersState(black, rules[jumpOption], men.toMap())
    }

    override fun choices(state: CheckersState, seat: Seat): List<Choice<CheckersState>> {
        val talk = state.talk.choices(seat, state.turn, said = { state.saying(it) }, ended = { state.copy(talk = Talk()).endedBy(it) })
        if (seat != state.turn || state.talk.asked != null) return talk

        val steps = state.steps.map { step -> Move.Play(step.from.pile, listOf(0), step.to.pile).then { state.stepped(step) } }

        return when (val stage = state.stage) {
            Stage.Moving -> steps + talk
            is Stage.Jumping -> if (state.mustJump) steps else steps + stop.then { state.passed() }
            is Stage.Crowning -> listOf(king(stage.at).then { state.crowned(stage.at) })
        }
    }

    override fun outcome(state: CheckersState): Outcome? = wonBy(state.winners)

    override fun view(state: CheckersState, seat: Seat): TableView {
        val taken = seats(2).map { PileView(PileId("taken", it), "", PileLayout.ROW, state.taken[it.index], kind = PieceKind.CHECKER) }
        val colors = seats(2).map { Fact(state.color(it).word, seats = setOf(it)) }

        return TableView(board.squares.map { state.seen(it, seat) } + taken, state.talk.question(seat, state.turn) ?: state.said, colors)
    }

    /** A [square] as it lies in front of [seat]. */
    private fun CheckersState.seen(square: Square, seat: Seat): PileView {
        val checker = position[square]
        val winner = winners.singleOrNull()
        val glow = if (winners.isEmpty()) Glow.MOVED.takeIf { square in path } else Glow.WON.takeIf { winner != null && checker?.color == color(winner) }

        return PileView(
            square.pile,
            square.name,
            PileLayout.STACK,
            listOfNotNull(checker),
            board.cell(square, isTurned = seat.index == 1),
            kind = PieceKind.CHECKER,
            glow = listOfNotNull(glow).associateBy { 0 },
        )
    }

    private fun CheckersState.color(seat: Seat) = if (seat == black) CheckerColor.BLACK else CheckerColor.RED

    /** The hops there are to choose from. */
    private val CheckersState.steps: List<Step> get() {
        val movable = (stage as? Stage.Jumping)?.let { listOf(it.at) } ?: position.filterValues { it.color == color(turn) }.keys
        val all = movable.flatMap { position.stepsFrom(it, forward(turn)) }
        val jumps = all.filter { it.over != null }

        return if (stage is Stage.Jumping || mustJump && jumps.isNotEmpty()) jumps else all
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
        val passed = copy(turn = next, stage = Stage.Moving, talk = Talk(), said = null)

        return when {
            position.values.none { it.color == color(next) } -> passed.wonBy(turn, "takes the last checker and wins")
            passed.steps.isEmpty() -> passed.wonBy(turn, "wins, since ${color(next).word} can't move")
            quiet >= QUIET -> passed.drawn("It's a draw, after 40 moves each without a jump")
            mustJump && passed.steps.any { it.over != null } -> passed.copy(said = Notice("has to jump", next))
            else -> passed
        }
    }

    private fun CheckersState.saying(next: Talk) = copy(talk = next, said = talk.heard(next, turn) ?: said)

    private fun CheckersState.endedBy(end: EarlyEnd) = when (end) {
        EarlyEnd.DRAW -> drawn("It's a draw")
        EarlyEnd.RESIGNING -> copy(winners = setOf(turn.other), said = Notice("resigns", turn))
    }

    private fun CheckersState.wonBy(seat: Seat, how: String) = copy(winners = setOf(seat), said = Notice(how, seat))

    private fun CheckersState.drawn(how: String) = copy(winners = seats(2).toSet(), said = Notice(how))
}
