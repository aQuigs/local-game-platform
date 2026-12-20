package com.sqftware.gamenight.games.checkers

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Checker
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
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
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Talk
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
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
    override val wire = 60
    override val players = 2..2
    override val options = listOf(jumpOption, showMoves)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(25)
    override val hasHands = false

    internal val stop = Move.Say("Stop jumping")

    /** Forty for each seat. */
    private const val QUIET = 80

    internal fun king(square: Square) = Move.Flip(square.pile, square.pile, "King me")

    override fun howToPlay(rules: Rules): List<Lesson> {
        val jumping = if (rules[jumpOption]) {
            "If you can jump, you have to, and you keep jumping with that checker as long as you can."
        } else {
            "You can keep jumping with that checker as long as there is another, or stop."
        }

        return paragraphs(
            "Take all of the other player's checkers, or leave them with no move.",
            "Black goes first. Move one checker a turn, forward along a diagonal to the next dark square. Tap it and then where it goes, or drag it there.",
            "Jump over one of theirs to take it, if it is next to yours with an empty square past it. $jumping",
            "A checker that reaches the far side becomes a king. Tap it to crown it. That ends your turn.",
            "Kings move and jump backward too.",
            "If you both move 40 times in a row with nothing but kings, and nothing is jumped, it's a draw. So it is if the same position comes up three times.",
        )
    }

    override fun start(players: Int, rules: Rules, seed: Long): CheckersState {
        val black = seats(players).random(Random(seed))
        val men = board.squares.mapNotNull { square -> square.starter?.let { square to Checker(if (it == black) PieceColor.BLACK else PieceColor.RED) } }

        return CheckersState(black, rules, men.toMap())
    }

    override fun choices(state: CheckersState, seat: Seat): List<Choice<CheckersState>> {
        val talk = state.talk.choices(seat, state.turn, said = { state.saying(it) }, ended = { winners, how -> state.copy(talk = Talk(), winners = winners, said = how) })
        if (seat != state.turn || state.talk.asked != null) return talk

        val steps = state.steps.map { step -> Move.Play(step.from.pile, listOf(0), step.to.pile).then { state.stepped(step) } }

        return when (val stage = state.stage) {
            Stage.Moving -> steps + talk
            is Stage.Jumping -> if (state.mustJump) steps else steps + stop.then { state.passed() }
            is Stage.Crowning -> listOf(king(stage.at).then { state.crowned(stage.at) })
        }
    }

    /** As if nothing were in the way. */
    override fun tries(state: CheckersState, seat: Seat): List<Try> {
        if (seat != state.turn || state.talk.asked != null || state.stage is Stage.Crowning) return emptyList()

        val missed = if (state.stage is Stage.Jumping && !state.mustJump) "Jump again, or stop" else "There is a jump to make"

        return state.movable.flatMap { from ->
            state.position.waysFrom(from, forward(seat)).flatMap { (across, up) -> listOf(1, 2).map { from.toward(across, up, it) } }
                .filter { it in board && it !in state.position }
                .map { to -> Try(Move.Play(from.pile, listOf(0), to.pile)) { if (state.hops.any { it.from == from && it.to == to }) missed else "That can't move there" } }
        }
    }

    override fun outcome(state: CheckersState): Outcome? = wonBy(state.winners)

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

        return TableView(board.squares.map { state.seen(it, seat) } + taken, state.talk.question(seat, state.turn) ?: state.said, colors)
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

    private val CheckersState.movable: Collection<Square> get() = (stage as? Stage.Jumping)?.let { listOf(it.at) } ?: position.filterValues { it.color == color(turn) }.keys

    private val CheckersState.hops: List<Step> get() = movable.flatMap { position.stepsFrom(it, forward(turn)) }

    /** The hops there are to choose from. */
    private val CheckersState.steps: List<Step> get() {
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

        return when {
            position.values.none { it.color == color(next) } -> passed.wonBy(turn, "takes the last checker and wins")
            passed.steps.isEmpty() -> passed.wonBy(turn, "wins, since ${color(next).word} can't move")
            quiet >= QUIET -> passed.drawn("It's a draw, after 40 moves each without a jump")
            passed.seen.isDraw -> passed.drawn(Repeats.DRAW)
            rules[showMoves] && mustJump && passed.steps.any { it.over != null } -> passed.copy(said = Notice("has to jump", next))
            else -> passed
        }
    }

    private fun CheckersState.saying(next: Talk) = copy(talk = next, said = talk.heard(next, turn) ?: said)

    private fun CheckersState.wonBy(seat: Seat, how: String) = copy(winners = setOf(seat), said = Notice(how, seat))

    private fun CheckersState.drawn(how: String) = copy(winners = seats(2).toSet(), said = Notice(how))
}
