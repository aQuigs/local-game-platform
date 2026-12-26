package com.sqftware.gamenight.games.dotsandboxes

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Initial
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Line
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Pen
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.SquareBoard
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Where everything on the sheet is, on a lattice twice as fine as its boxes and one more: a dot where both are even, a box where both
 * are odd, and between two dots the place of a line.
 */
private val Square.isBox get() = column % 2 == 1 && row % 2 == 1
private val Square.isLine get() = (column + row) % 2 == 1
private val Square.isAcross get() = column % 2 == 1

/** A dot as a player names it, from a1 at the bottom left. */
private fun dot(column: Int, row: Int) = Square(column / 2, row / 2).name

/** Each line between the dots at its ends, and each box by its bottom left corner. */
private val Square.label get() = when {
    isBox -> "Box ${dot(column - 1, row - 1)}"
    isAcross -> "Line ${dot(column - 1, row)} to ${dot(column + 1, row)}"
    else -> "Line ${dot(column, row - 1)} to ${dot(column, row + 1)}"
}

/** The most boxes each way whose lines are far enough apart on a phone to draw with one tap, and the most piles on such a sheet. */
internal const val ONE_TAP = 6
private const val ONE_TAP_PILES = ONE_TAP * ONE_TAP + 2 * ONE_TAP * (ONE_TAP + 1) + 4

@Serializable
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
    /** Where a line of a larger sheet goes once its place is tapped again. */
    val aimed: Square? = null,
) {
    @Transient
    val lattice = SquareBoard(boxes * 2 + 1)

    /** The boxes that are closed, until the initial of whoever closed them is written in. */
    val closed: List<Square> get() = lattice.squares.filter { it.isBox && it !in taken && it.beside.all(lines::contains) }

    val open: List<Square> get() = lattice.squares.filter { it.isLine && it !in lines }

    fun count(seat: Seat) = taken.values.count { it == seat }

    // A saved game is checked against its state's text, and some were saved before any line was aimed
    override fun toString() = "DotsState(boxes=$boxes, players=$players, turn=$turn, lines=$lines, taken=$taken, last=$last, run=$run, said=$said)"
}

/** Dots and Boxes: players take turns joining two dots, and whoever draws the fourth side of a box takes it and goes again. */
object DotsAndBoxes : Game<DotsState> {
    val boxesOption = RuleOption.Pick("dotsandboxes.boxes", "Boxes each way", choices = listOf(3, 4, 5, 6, 8, 10), default = 5)

    override val name = "Dots and Boxes"
    override val overview = "The pencil-and-paper game. Take turns drawing lines between dots, and when you close a box, it's yours and you go again."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = DotsState.serializer()
    override val wire = 114
    override val players = 2..4
    override val options = listOf(boxesOption)
    override val category = GameCategory.BOARD
    // Which has a few boxes closed, though most of the taps on a larger sheet draw nothing
    override val inPlay = MidGame { rules -> rules[boxesOption].let { if (it > ONE_TAP) 3 * it * it else 50 } }
    override val hasHands = false

    internal fun pen(seat: Seat) = PileId("pen", seat)

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long) = DotsState(rules[boxesOption], players, seats(players).random(Random(seed)))

    override fun choices(state: DotsState, seat: Seat): List<Choice<DotsState>> {
        if (seat != state.turn) return emptyList()

        return state.open.map { line -> Move.Play(pen(seat), listOf(0), line.pile).then { if (state.boxes <= ONE_TAP || line == state.aimed) state.drawn(line) else state.copy(aimed = line) } }
    }

    /** All but the first tap on a line of a larger sheet, which only aims there. */
    override fun showsAtOnce(move: Move, view: TableView) = move !is Move.Play || view.piles.size <= ONE_TAP_PILES || view.pile(move.to)?.glow?.isNotEmpty() == true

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
        val pens = seats(state.players).map { each -> PileView(pen(each), "", PileLayout.STACK, listOfNotNull(Pen.takeIf { each == state.turn && !isOver }), kind = PieceKind.INK) }
        val lines = state.lattice.squares.filter { it.isLine }.map { line ->
            val drawn = Line(line.isAcross)

            // What the pen leaves there
            if (line in state.lines) state.pile(line, drawn) else state.pile(line, null).copy(turned = mapOf(0 to drawn))
        }
        val boxes = state.lattice.squares.filter { it.isBox }.map { state.pile(it, state.taken[it]?.let(::Initial)) }
        val counts = seats(state.players).map { Fact("Boxes", "${state.count(it)}", setOf(it)) }

        return TableView(pens + lines + boxes, state.said, counts, ask = if (isOver) "" else if (state.aimed != null) "Tap there again to draw it" else "Tap between two dots")
    }

    /** Two cells each way around its middle, where a dot is at every other corner of them from the first. */
    private fun DotsState.pile(square: Square, piece: Piece?): PileView {
        val place = lattice.cell(square, isTurned = false, if (square.isBox) Shade.DOTTED else Shade.BETWEEN_DOTS).copy(columns = 2, rows = 2)

        return square.holding(piece, PieceKind.INK, place, Glow.MOVED.takeIf { square == (aimed ?: last) }).copy(label = square.label)
    }

    private fun DotsState.drawn(line: Square): DotsState {
        val after = copy(lines = lines + line, last = line, aimed = null)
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
