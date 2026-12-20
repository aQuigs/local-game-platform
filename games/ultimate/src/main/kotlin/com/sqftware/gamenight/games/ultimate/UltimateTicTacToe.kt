package com.sqftware.gamenight.games.ultimate

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Mark
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Sign
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.SquareBoard
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random

private const val SIDE = 3

/** All the squares there are, and the nine of a small board, or the nine boards. */
private val large = SquareBoard(SIDE * SIDE)
private val small = SquareBoard(SIDE)

/** Every three in a line of nine. */
private val lines: List<Set<Square>> = (0 until SIDE).flatMap { at -> listOf(small.squares.filter { it.row == at }, small.squares.filter { it.column == at }) }
    .plus(listOf(small.squares.filter { it.row == it.column }, small.squares.filter { it.row + it.column == SIDE - 1 }))
    .map { it.toSet() }

/** Which board a square is in, and which of its squares it is. */
internal val Square.board get() = Square(column / SIDE, row / SIDE)
internal val Square.within get() = Square(column % SIDE, row % SIDE)

/** Where a board is, as a player says it. */
internal val Square.place: String get() = listOf(listOf("bottom", "middle", "top")[row], listOf("left", "center", "right")[column]).joinToString(" ").let { if (it == "middle center") "center" else it }

data class UltimateState(
    /** The seat that goes first. */
    val x: Seat,
    val marks: Map<Square, Seat> = emptyMap(),
    /** Who has won each board that has been. */
    val won: Map<Square, Seat> = emptyMap(),
    val turn: Seat = x,
    val last: Square? = null,
    /** The boards that won the game. */
    val line: Set<Square> = emptySet(),
    /** Both seats, if it is a tie. */
    val winners: Set<Seat> = emptySet(),
    val said: Notice? = Notice("goes first, anywhere", x),
)

/** Ultimate Tic-Tac-Toe: nine boards of tic-tac-toe that make up a tenth, where each move says which of them the next is in. */
object UltimateTicTacToe : Game<UltimateState> {
    override val name = "Ultimate Tic-Tac-Toe"
    override val players = 2..2
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(25, deal = 3)
    override val hasHands = false

    /** As many as either seat could ever place. */
    private val most = (large.squares.size + 1) / 2

    internal fun marks(seat: Seat) = PileId("marks", seat)

    override fun howToPlay(rules: Rules): List<Lesson> = paragraphs(
        "Win three small boards in a line. Win a small board by getting three of your marks in a line in it.",
        "X goes first, anywhere. After that, the square you pick says which small board the other player goes in next. If you go in the top right square of any board, they go in the top right board.",
        "If that board is already won or full, they can go in any other.",
        "A small board that fills up with no winner counts for nobody. If every board is won or full and nobody has three in a line, it's a tie.",
    )

    override fun start(players: Int, rules: Rules, seed: Long) = UltimateState(seats(players).random(Random(seed)))

    override fun choices(state: UltimateState, seat: Seat): List<Choice<UltimateState>> {
        if (seat != state.turn) return emptyList()

        return state.open.map { square -> Move.Play(marks(seat), listOf(state.left(seat) - 1), square.pile).then { state.marked(square) } }
    }

    /** A board just won is seen with the three marks that won it before one large mark takes their place. */
    override fun onward(state: UltimateState): UltimateState? = state.claim?.let { state.copy(won = state.won + (it.first().board to state.turn.other)).judged() }

    override fun outcome(state: UltimateState): Outcome? = wonBy(state.winners)

    override val stats: Stats<UltimateState> = Stats(
        atTheEnd("Boards won") { seat -> won.values.count { it == seat } },
        // By sending the other to one that a single mark wins
        count("Boards given away") { seat -> this.seat == seat.other && after.claim != null && before.sentTo != null },
        count("Free choices") { seat -> this.seat == seat && before.last != null && before.sentTo == null },
    )

    override fun view(state: UltimateState, seat: Seat): TableView {
        val claim = state.claim.orEmpty()
        val squares = large.squares.filter { it.board !in state.won }.map { square -> state.square(square, Glow.WON.takeIf { square in claim }) }
        val boards = state.won.map { (board, owner) -> state.large(board, owner) }
        val left = seats(2).map { PileView(marks(it), "", PileLayout.STACK, List(state.left(it)) { _ -> state.mark(it) }, kind = PieceKind.MARK) }
        val signs = seats(2).map { Fact("${state.mark(it).sign}", seats = setOf(it)) }

        return TableView(squares + boards + left, state.said, signs)
    }

    /** Both seats look at it from the same side, so that what is said of where a board is holds for both. */
    private fun UltimateState.square(square: Square, won: Glow?): PileView {
        val glow = won ?: Glow.MOVED.takeIf { square == last && winners.isEmpty() }
        val place = large.cell(square, isTurned = false, Shade.LIGHT).copy(part = small.squares.indexOf(square.board))

        return square.holding(marks[square]?.let { mark(it) }, PieceKind.MARK, place, glow)
    }

    private fun UltimateState.large(board: Square, owner: Seat) = PileView(
        PileId("board ${board.name}"),
        "The ${board.place} board",
        PileLayout.STACK,
        listOf(mark(owner)),
        PilePlace.Cell(board.column * SIDE, (SIDE - 1 - board.row) * SIDE, Shade.LIGHT, columns = SIDE, rows = SIDE, part = small.squares.indexOf(board)),
        kind = PieceKind.MARK,
        glow = if (board in line) mapOf(0 to Glow.WON) else emptyMap(),
    )

    private fun UltimateState.mark(seat: Seat) = Mark(if (seat == x) Sign.X else Sign.O)

    private fun UltimateState.left(seat: Seat) = most - marks.values.count { it == seat }

    private fun UltimateState.isOpen(board: Square) = board !in won && large.squares.any { it.board == board && it !in marks }

    /** The board that the last move sends the next to, unless that is won or full. */
    private val UltimateState.sentTo: Square? get() = last?.within?.takeIf { isOpen(it) }

    private val UltimateState.open: List<Square> get() = large.squares.filter { it !in marks && (if (sentTo == null) isOpen(it.board) else it.board == sentTo) }

    /** The marks with which the last move has won its board, until that has been marked as such. */
    private val UltimateState.claim: List<Square>? get() {
        val board = last?.board?.takeIf { it !in won } ?: return null
        val mine = marks.filter { (square, owner) -> square.board == board && owner == turn.other }.keys

        return lines.firstNotNullOfOrNull { line -> mine.filter { it.within in line }.takeIf { it.size == SIDE } }
    }

    private fun UltimateState.marked(square: Square): UltimateState {
        val after = copy(marks = marks + (square to turn), turn = turn.other, last = square)

        return if (after.claim == null) after.judged() else after.copy(said = Notice("wins the ${square.board.place} board", turn))
    }

    /** With every board that has been won marked as such, what it has come to. */
    private fun UltimateState.judged(): UltimateState {
        val winner = turn.other
        val line = lines.firstOrNull { line -> line.all { won[it] == winner } }
        val where = sentTo

        return when {
            line != null -> copy(line = line, winners = setOf(winner), said = Notice("wins, with three boards in a row", winner))
            open.isEmpty() -> copy(winners = seats(2).toSet(), said = Notice("It's a tie"))
            where != null -> copy(said = Notice("must play in the ${where.place} board", turn))
            else -> copy(said = Notice("can play anywhere", turn))
        }
    }
}
