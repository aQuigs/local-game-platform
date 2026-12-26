package com.sqftware.gamenight.games.fourinarow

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
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
data class FourInARowState(
    /** The seat that goes first. */
    val red: Seat,
    /** Whose disc is in each place of each column that is filled, from the bottom. */
    val columns: List<List<Seat>> = List(FourInARow.COLUMNS) { emptyList() },
    val turn: Seat = red,
    val last: Square? = null,
    /** The line that won, which may be longer than four. */
    val line: Set<Square> = emptySet(),
    /** Both seats, if it is a tie. */
    val winners: Set<Seat> = emptySet(),
    val said: Notice? = Notice("goes first", red),
)

/** Four in a Row: two seats drop discs into an upright board, each to get four of its own in a line. */
object FourInARow : Game<FourInARowState> {
    internal const val COLUMNS = 7
    private const val ROWS = 6
    internal const val LINE = 4

    override val name = "Four in a Row"
    override val overview = "Drop your discs into the upright grid, and be the first to get four in a line. Watch the diagonals!"
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = FourInARowState.serializer()
    override val players = 2..2
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(25)
    override val hasHands = false

    internal fun pile(column: Int) = PileId("column${column + 1}")

    internal fun discs(seat: Seat) = PileId("discs", seat)

    override fun howToPlay(rules: Rules): List<Lesson> = howToPlay

    override fun start(players: Int, rules: Rules, seed: Long) = FourInARowState(seats(players).random(Random(seed)))

    override fun choices(state: FourInARowState, seat: Seat): List<Choice<FourInARowState>> {
        if (seat != state.turn) return emptyList()

        return state.columns.indices.filter { state.columns[it].size < ROWS }.map { column -> Move.Play(discs(seat), listOf(state.left(seat) - 1), pile(column)).then { state.dropped(column) } }
    }

    override fun outcome(state: FourInARowState): Outcome? = wonBy(state.winners)

    override val stats: Stats<FourInARowState> = Stats(
        count("Threes made") { seat -> this.seat == seat && after.lines(seat, checkNotNull(after.last)).any { it.size == LINE - 1 } },
        count("Wins blocked") { seat -> this.seat == seat && before.wins(seat.other, checkNotNull(after.last)) },
        count("Wins missed") { seat -> this.seat == seat && after.line.isEmpty() && before.open.any { before.wins(seat, it) } },
    )

    /** Where a disc could come to lie. */
    private val FourInARowState.open: List<Square> get() = columns.indices.map { Square(it, columns[it].size) }.filter { it.row < ROWS }

    /** The lines of [seat]'s discs through one of them at [place]. */
    private fun FourInARowState.lines(seat: Seat, place: Square): List<List<Square>> = place.lines { it == place || this[it] == seat }

    private fun FourInARowState.wins(seat: Seat, place: Square): Boolean = lines(seat, place).any { it.size >= LINE }

    override fun view(state: FourInARowState, seat: Seat): TableView {
        val left = seats(2).map { PileView(discs(it), "", PileLayout.STACK, List(state.left(it)) { _ -> state.disc(it) }, kind = PieceKind.CHECKER) }
        val colors = seats(2).map { Fact(state.disc(it).color.word, seats = setOf(it)) }

        return TableView(state.columns.indices.map { state.column(it) } + left, state.said, colors)
    }

    private fun FourInARowState.column(column: Int): PileView {
        val places = columns[column].indices.associateWith { Square(column, it) }

        return PileView(
            pile(column),
            "Column ${column + 1}",
            PileLayout.COLUMN,
            columns[column].map { disc(it) },
            PilePlace.Cell(column, row = 0, Shade.HOLES, rows = ROWS),
            kind = PieceKind.CHECKER,
            glow = places.mapNotNull { (position, place) -> (if (place in line) Glow.WON else Glow.MOVED.takeIf { place == last && line.isEmpty() })?.let { position to it } }.toMap(),
        )
    }

    private fun FourInARowState.disc(seat: Seat) = Checker(if (seat == red) PieceColor.RED else PieceColor.YELLOW)

    /** How many discs [seat] has left. */
    private fun FourInARowState.left(seat: Seat) = COLUMNS * ROWS / 2 - columns.sumOf { column -> column.count { it == seat } }

    private operator fun FourInARowState.get(place: Square): Seat? = columns.getOrNull(place.column)?.getOrNull(place.row)

    private fun FourInARowState.dropped(column: Int): FourInARowState {
        val place = Square(column, columns[column].size)
        val after = copy(columns = columns.mapIndexed { index, discs -> if (index == column) discs + turn else discs }, turn = turn.other, last = place, said = null)
        val lines = place.lines { after[it] == after[place] }.filter { it.size >= LINE }

        return when {
            lines.isNotEmpty() -> after.copy(line = lines.flatten().toSet(), winners = setOf(turn), said = Notice("wins with ${if (lines.maxOf { it.size } == LINE) "four" else "more than four"} in a row", turn))
            after.columns.all { it.size == ROWS } -> after.copy(winners = seats(2).toSet(), said = Notice("The board is full. It's a tie"))
            else -> after
        }
    }
}
