package com.sqftware.gamenight.games.reversi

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
import com.sqftware.gamenight.table.Resigning
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.SquareBoard
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import com.sqftware.gamenight.table.wonByCount
import kotlin.random.Random
import kotlinx.serialization.Serializable

internal val board = SquareBoard(8)
private val corners = listOf(0, 7).flatMap { column -> listOf(0, 7).map { Square(column, it) } }

private val ways = (-1..1).flatMap { across -> (-1..1).map { across to it } } - (0 to 0)

@Serializable
data class ReversiState(
    /** The seat that goes first. */
    val black: Seat,
    /** Whose side each disc has up. */
    val discs: Map<Square, Seat>,
    val turn: Seat = black,
    val last: Square? = null,
    /** The lines of discs that the one just placed has caught, to be flipped. */
    val caught: List<List<Square>> = emptyList(),
    /** Both seats, if it is a tie. */
    val winners: Set<Seat> = emptySet(),
    val said: Notice? = Notice("goes first", black),
)

/** Reversi: a disc that is placed with others of the other color between it and one of its own flips them all. */
object Reversi : Game<ReversiState> {
    override val name = "Reversi"
    override val overview = "Trap a line of the other player's discs between two of yours, and they all flip to your color. The lead can turn around with one move."
    override val traits = Traits(Length.SHORT, Difficulty.MODERATE)
    override val serializer = ReversiState.serializer()
    override val wire = 60
    override val players = 2..2
    override val options = listOf(showMoves)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(25)
    override val hasHands = false

    internal fun supply(seat: Seat) = PileId("discs", seat)

    internal fun flip(square: Square) = Move.Flip(square.pile, square.pile, "Flip")

    override fun howToPlay(rules: Rules): List<Lesson> = howToPlay

    override fun start(players: Int, rules: Rules, seed: Long): ReversiState {
        val black = seats(players).random(Random(seed))
        val middle = listOf(Square(3, 3), Square(4, 4)).associateWith { black } + listOf(Square(3, 4), Square(4, 3)).associateWith { black.other }

        return ReversiState(black, middle)
    }

    override fun choices(state: ReversiState, seat: Seat): List<Choice<ReversiState>> = when {
        seat != state.turn -> emptyList()
        state.caught.isNotEmpty() -> state.caught.flatMap { line -> line.map { square -> flip(square).then { state.flipped(line) } } }
        else -> state.open(seat).map { square -> state.placing(seat, square).then { state.placed(square) } }
    }

    override fun tries(state: ReversiState, seat: Seat): List<Try> =
        if (state.caught.isEmpty()) (board.squares - state.discs.keys).map { Try(state.placing(seat, it)) { "That wouldn't catch any" } } else emptyList()

    /** The turn of a seat that cannot move, once everyone has seen so. */
    override fun onward(state: ReversiState): ReversiState? =
        if (state.winners.isEmpty() && state.caught.isEmpty() && state.open(state.turn).isEmpty()) state.copy(turn = state.turn.other, said = Notice("goes again", state.turn.other)) else null

    override fun outcome(state: ReversiState): Outcome? = wonBy(state.winners)

    override val resigning = Resigning<ReversiState>(room = { it.caught.isEmpty() }) { state, by -> state.copy(winners = setOf(by)) }

    override val stats: Stats<ReversiState> = Stats(
        sum("Discs flipped") { seat -> caught(seat) },
        most("Most in one turn") { seat -> caught(seat) },
        atTheEnd("Corners held") { seat -> corners.count { discs[it] == seat } },
        count("Turns skipped") { seat -> this.seat == null && before.turn == seat && after.turn != seat },
        rounds = Rounds("turn", label = "Discs after each turn", points = { state -> seats(2).associate { setOf(it) to state.count(it) } }) { starts { it.caught.isEmpty() } },
    )

    /** How many discs [seat] catches with the one it has just placed, if it has. */
    private fun Change<ReversiState>.caught(seat: Seat): Int? = if (moveOf(seat) is Move.Play) after.caught.sumOf { it.size } else null

    override fun view(state: ReversiState, seat: Seat): TableView {
        val left = seats(2).map { PileView(supply(it), "", PileLayout.STACK, List(state.left(it)) { _ -> state.disc(it) }, kind = PieceKind.CHECKER) }
        val counts = seats(2).map { Fact(state.disc(it).color.word, "${state.count(it)}", setOf(it)) }

        return TableView(board.squares.map { state.seen(it, seat) } + left, state.said, counts)
    }

    private fun ReversiState.seen(square: Square, seat: Seat): PileView {
        val owner = discs[square]
        val glow = if (winners.isEmpty()) Glow.MOVED.takeIf { square == last } else Glow.WON.takeIf { owner != null && owner == winners.singleOrNull() }

        return square.holding(owner?.let { disc(it) }, PieceKind.CHECKER, board.cell(square, isTurned = seat.index == 1, Shade.FELT), glow)
    }

    private fun ReversiState.disc(seat: Seat) = if (seat == black) Checker(PieceColor.BLACK, under = PieceColor.WHITE) else Checker(PieceColor.WHITE, under = PieceColor.BLACK)

    /** How many [seat] has to place, of which the odd one is for whoever is to place next. */
    private fun ReversiState.left(seat: Seat) = (board.squares.size - discs.size + if ((seat == turn) == caught.isEmpty()) 1 else 0) / 2

    private fun ReversiState.placing(seat: Seat, square: Square) = Move.Play(supply(seat), listOf(left(seat) - 1), square.pile)

    private fun ReversiState.count(seat: Seat) = discs.values.count { it == seat }

    /** The lines of discs that [seat] catches with one at [square]. */
    private fun ReversiState.lines(square: Square, seat: Seat): List<List<Square>> = ways.mapNotNull { (across, up) ->
        val line = square.line(across, up).takeWhile { discs[it] == seat.other }.toList()

        line.takeIf { it.isNotEmpty() && discs[square.toward(across, up, it.size + 1)] == seat }
    }

    /** Where [seat] may place a disc. */
    private fun ReversiState.open(seat: Seat): List<Square> = board.squares.filter { it !in discs && lines(it, seat).isNotEmpty() }

    private fun ReversiState.placed(square: Square): ReversiState = copy(discs = discs + (square to turn), last = square).catching(lines(square, turn))

    private fun ReversiState.catching(lines: List<List<Square>>) = copy(caught = lines, said = lines.flatten().size.let { Notice(if (it == 1) "has a disc to flip" else "has $it discs to flip", turn) })

    private fun ReversiState.flipped(line: List<Square>): ReversiState {
        val after = copy(discs = discs + line.associateWith { turn }).catching(caught - setOf(line))

        return if (after.caught.isEmpty()) after.passed() else after
    }

    private fun ReversiState.passed(): ReversiState {
        val next = copy(turn = turn.other, said = null)

        return when {
            next.open(turn.other).isNotEmpty() -> next
            next.open(turn).isNotEmpty() -> next.copy(said = Notice("can't move", turn.other))
            else -> next.ended()
        }
    }

    private fun ReversiState.ended(): ReversiState {
        val (winners, said) = wonByCount { count(it) }

        return copy(winners = winners, said = said)
    }
}
