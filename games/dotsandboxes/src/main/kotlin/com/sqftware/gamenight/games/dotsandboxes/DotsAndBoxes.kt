package com.sqftware.gamenight.games.dotsandboxes

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Initial
import com.sqftware.gamenight.table.Line
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Pen
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.SquareBoard
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/**
 * Where everything on the sheet is, on a lattice twice as fine as its boxes and one more: a dot where both are even, a box where both
 * are odd, and between two dots the place of a line.
 */
private val Square.isBox get() = column % 2 == 1 && row % 2 == 1
private val Square.isLine get() = (column + row) % 2 == 1

/** A dot as a player names it, from a1 at the bottom left. */
private fun dot(column: Int, row: Int) = Square(column / 2, row / 2).name

/** Each line between the dots at its ends, and each box by its bottom left corner. */
private val Square.label get() = when {
    isBox -> "Box ${dot(column - 1, row - 1)}"
    column % 2 == 1 -> "Line ${dot(column - 1, row)} to ${dot(column + 1, row)}"
    else -> "Line ${dot(column, row - 1)} to ${dot(column, row + 1)}"
}

data class DotsState(
    val boxes: Int,
    val players: Int,
    val turn: Seat,
    val lines: Set<Square> = emptySet(),
    val taken: Map<Square, Seat> = emptyMap(),
    val last: Square? = null,
    /** How many boxes the seat whose turn it is has taken in it so far. */
    val run: Int = 0,
    val said: Notice? = Notice("goes first", turn),
) {
    val lattice = SquareBoard(boxes * 2 + 1)

    /** The boxes that the last line closed, until they are written in. */
    val closed: List<Square> get() = last?.beside.orEmpty().filter { it.isBox && it in lattice && it !in taken && it.beside.all(lines::contains) }

    val open: List<Square> get() = lattice.squares.filter { it.isLine && it !in lines }

    fun count(seat: Seat) = taken.values.count { it == seat }
}

/** Dots and Boxes: players take turns joining two dots, and whoever draws the fourth side of a box takes it and goes again. */
object DotsAndBoxes : Game<DotsState> {
    val boxesOption = RuleOption.Pick("dotsandboxes.boxes", "Boxes each way", choices = listOf(3, 4, 5, 6), default = 5)

    override val name = "Dots and Boxes"
    override val wire = 114
    override val players = 2..4
    override val options = listOf(boxesOption)
    override val category = GameCategory.BOARD
    override val hasHands = false

    internal fun pen(seat: Seat) = PileId("pen", seat)

    override fun howToPlay(rules: Rules): List<String> = listOf(
        "Take turns drawing a line between two dots next to each other, across or down. The sheet has ${rules[boxesOption]} boxes each way.",
        "Draw the fourth side of a box and it's yours: your initial goes in it, and you draw again. One line can close two boxes at once.",
        "Once every line is drawn, whoever has the most boxes wins.",
    )

    override fun start(players: Int, rules: Rules, seed: Long) = DotsState(rules[boxesOption], players, seats(players).random(Random(seed)))

    override fun choices(state: DotsState, seat: Seat): List<Choice<DotsState>> {
        if (seat != state.turn) return emptyList()

        return state.open.map { line -> Move.Play(pen(seat), listOf(0), line.pile).then { _ -> state.drawn(line) } }
    }

    /** The initial of whoever closed a box goes in it once the line has been seen. */
    override fun onward(state: DotsState): DotsState? {
        val closed = state.closed.ifEmpty { return null }
        val written = state.copy(taken = state.taken + closed.associateWith { state.turn })

        return if (written.open.isEmpty()) written.copy(said = written.lastWord) else written
    }

    override fun pause(state: DotsState) = 500.milliseconds

    override fun outcome(state: DotsState): Outcome? = if (state.open.isEmpty() && state.closed.isEmpty()) state.placed else null

    override val stats: Stats<DotsState> = Stats(
        atTheEnd("Boxes") { seat -> count(seat) },
        most("Most boxes in a turn") { seat -> after.run.takeIf { this.seat == seat && it > 0 } },
    )

    override fun view(state: DotsState, seat: Seat): TableView {
        val isOver = outcome(state) != null
        // First, for the pen that goes from seat to seat to be seen to, rather than to the line it draws
        val pens = seats(state.players).map { PileView(pen(it), "", PileLayout.STACK, listOfNotNull(Pen.takeIf { _ -> it == state.turn && !isOver }), kind = PieceKind.INK) }
        val lines = state.lattice.squares.filter { it.isLine }.map { line ->
            val drawn = Line(isAcross = line.column % 2 == 1)
            val pile = state.pile(line, drawn.takeIf { line in state.lines }, Shade.BETWEEN_DOTS, Glow.MOVED.takeIf { line == state.last })

            // What the pen leaves there
            if (line in state.lines) pile else pile.copy(turned = mapOf(0 to drawn))
        }
        val boxes = state.lattice.squares.filter { it.isBox }.map { box -> state.pile(box, state.taken[box]?.let(::Initial), Shade.DOTTED, null) }
        val counts = seats(state.players).map { Fact("Boxes", "${state.count(it)}", setOf(it)) }

        return TableView(pens + lines + boxes, state.said, counts, ask = if (isOver) "" else "Tap between two dots")
    }

    /** Two cells each way around its middle, where a dot is at every other corner of them from the first. */
    private fun DotsState.pile(square: Square, piece: Piece?, shade: Shade, glow: Glow?): PileView {
        val place = PilePlace.Cell(square.column, boxes * 2 - square.row, shade, columns = 2, rows = 2)

        return PileView(square.pile, square.label, PileLayout.STACK, listOfNotNull(piece), place, kind = PieceKind.INK, glow = listOfNotNull(glow).associateBy { 0 })
    }

    private fun DotsState.drawn(line: Square): DotsState {
        val after = copy(lines = lines + line, last = line)
        val closed = after.closed.size
        if (closed == 0) return after.copy(turn = seats(players).inTurnAfter(turn).first(), run = 0, said = null)

        val run = run + closed
        val said = when {
            after.open.isEmpty() -> if (closed == 1) "takes the last box" else "takes the last 2 boxes"
            run > closed -> "takes $run boxes in a row and goes again"
            closed == 1 -> "takes a box and goes again"
            else -> "takes 2 boxes and goes again"
        }

        return after.copy(run = run, said = Notice(said, turn))
    }

    private val DotsState.placed: Outcome get() = placedByHighest(players, score = ::count)

    private val DotsState.lastWord: Notice get() {
        val winners = placed.places.first()
        val most = count(winners.first())

        return if (winners.size > 1) Notice("It's a tie, with $most boxes each") else Notice("wins with $most boxes", winners.single())
    }
}
