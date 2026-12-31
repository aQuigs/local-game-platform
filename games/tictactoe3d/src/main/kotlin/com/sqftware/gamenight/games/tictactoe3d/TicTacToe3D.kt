package com.sqftware.gamenight.games.tictactoe3d

import com.sqftware.gamenight.table.Before
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Orb
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import com.sqftware.gamenight.table.wonByCount
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** In the order that their seats go. */
private val marbleColors = listOf(Dye.RED, Dye.BLUE, Dye.YELLOW, Dye.GREEN)

@Serializable
data class TicTacToe3DState(
    /** The seat that goes first. */
    val red: Seat,
    /** Whether the first line wins, rather than the most. */
    val endsAtLine: Boolean = false,
    /** In the order they were placed. */
    val marbles: Map<Space, Seat> = emptyMap(),
    /** All who tie, if it is a tie. */
    val winners: Set<Seat> = emptySet(),
    val said: Notice? = Notice("starts outside the center", red),
    /** Whether it is played on three sets of shelves, for a fourth dimension. */
    val isIn4D: Boolean = false,
    val players: Int = 2,
) {
    internal val shelves: Shelves get() = if (isIn4D) Shelves.THREE_SETS else Shelves.ONE_SET

    val turn: Seat get() = red.after(players, steps = marbles.size)

    val last: Space? get() = marbles.keys.lastOrNull()

    /** The center is in more lines than any other space, so whoever could start there would win most games. */
    val open: List<Space> get() = shelves.spaces.filter { it !in marbles && (it != shelves.center || marbles.isNotEmpty()) }

    /** The lines that the last marble finished. */
    val made: List<Set<Space>> get() = last?.let { finished(marbles.getValue(it), it) }.orEmpty()

    fun lines(seat: Seat): List<Set<Space>> = shelves.lines.filter { line -> line.all { marbles[it] == seat } }

    /** The lines that are all [seat]'s with a marble of its in [space]. */
    fun finished(seat: Seat, space: Space): List<Set<Space>> = shelves.lines.filter { line -> space in line && (line - space).all { marbles[it] == seat } }

    /** How many marbles [seat] has yet to place. */
    fun left(seat: Seat): Int = (marbles.size until shelves.spaces.size).count { red.after(players, steps = it) == seat }

    // A game saved without its last state is checked against this text, as it was before there was a fourth dimension, which the house rules tell too
    override fun toString() = "TicTacToe3DState(red=$red, endsAtLine=$endsAtLine, marbles=$marbles, winners=$winners, said=$said)"
}

/**
 * 3D Tic-Tac-Toe: two or three seats fill three clear shelves with marbles, each to get three of its own in a line as often as it can, on one shelf or through them all.
 * In 4D there are three sets of those side by side, and a line may run through all of them too. Whoever starts there could always force the first line.
 * Four always play in 4D, as on three shelves they would do little but block each other: simulated, each makes about one line, and most games are a tie.
 */
object TicTacToe3D : Game<TicTacToe3DState> {
    val fourthOption = RuleOption.Switch("tictactoe3d.fourth", "4D", default = false, mostOff = 3, before = Before.As(false))
    val firstLineOption = RuleOption.Switch("tictactoe3d.firstLine", "First line wins", default = false, onlyWith = { !it[fourthOption] })

    override val name = "3D Tic-Tac-Toe"
    override val overview = "Tic-tac-toe in three layers. Drop marbles onto a tower of boards, and line up three across, up or slantwise as often as you can."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = TicTacToe3DState.serializer()
    override val wire = 289
    override val players = 2..4
    override val options = listOf(fourthOption, firstLineOption)
    override val category = GameCategory.BOARD
    override val inPlay get() = recorded
    override val hasHands = false

    internal fun supply(seat: Seat) = PileId("marbles", seat)

    override fun howToPlay(rules: Rules): List<Lesson> = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long): TicTacToe3DState {
        val red = seats(players).random(Random(seed))
        val isIn4D = rules[fourthOption]
        val said = Notice(if (isIn4D) "goes first" else "starts outside the center", red)

        return TicTacToe3DState(red, endsAtLine = !isIn4D && rules[firstLineOption], said = said, isIn4D = isIn4D, players = players)
    }

    override fun choices(state: TicTacToe3DState, seat: Seat): List<Choice<TicTacToe3DState>> {
        if (seat != state.turn) return emptyList()

        val top = state.left(seat) - 1

        return state.open.map { space -> Move.Play(supply(seat), listOf(top), space.pile).then { state.placed(space) } }
    }

    override fun outcome(state: TicTacToe3DState): Outcome? = wonBy(state.winners, state.players) { state.lines(it).size }

    override val stats: Stats<TicTacToe3DState> = Stats(
        most("Most lines at once") { seat -> after.made.size.takeIf { this.seat == seat && it > 0 } },
        sum("Lines blocked") { seat -> if (this.seat == seat) (seats(before.players) - seat).sumOf { before.finished(it, checkNotNull(after.last)).size } else 0 },
        count("Lines missed") { seat -> this.seat == seat && after.made.isEmpty() && before.open.any { before.finished(seat, it).isNotEmpty() } },
    )

    /** All seats look at it from the same side, so that what they say of where a space is holds for all. */
    override fun view(state: TicTacToe3DState, seat: Seat): TableView {
        // Once it is over, every line that won it
        val lit = (state.winners.singleOrNull()?.let(state::lines) ?: state.made).flatten().toSet()
        val board = state.shelves.all.map { space ->
            val glow = if (space in lit) Glow.WON else Glow.MOVED.takeIf { space == state.last }
            val marble = state.marbles[space]?.let { state.marble(it) }

            PileView(space.pile, state.shelves.title(space), PileLayout.STACK, listOfNotNull(marble), state.shelves.cell(space), kind = PieceKind.MARBLE, glow = listOfNotNull(glow).associateBy { 0 })
        }
        val seats = seats(state.players)
        val left = seats.map { PileView(supply(it), "", PileLayout.STACK, List(state.left(it)) { _ -> state.marble(it) }, kind = PieceKind.MARBLE) }
        val colors = seats.map { Fact(state.marble(it).color.title, seats = setOf(it)) }
        val counts = if (state.endsAtLine) emptyList() else seats.map { Fact("Lines", "${state.lines(it).size}", setOf(it)) }

        return TableView(board + left, state.said, colors + counts, board = state.shelves.print)
    }

    private fun TicTacToe3DState.marble(seat: Seat) = Orb(marbleColors[(seat.index - red.index).mod(players)])

    private fun TicTacToe3DState.placed(space: Space): TicTacToe3DState {
        val after = copy(marbles = marbles + (space to turn), said = null)
        val made = after.made.size

        return when {
            endsAtLine && made > 0 -> after.copy(winners = setOf(turn), said = Notice("wins with three in a line", turn))
            endsAtLine && after.open.isEmpty() -> after.copy(winners = seats(players).toSet(), said = Notice("It's a tie"))
            after.open.isEmpty() -> wonByCount(players) { after.lines(it).size }.let { (winners, said) -> after.copy(winners = winners, said = said) }
            made > 0 -> after.copy(said = Notice(if (made == 1) "makes a line" else "makes $made lines", turn))
            else -> after
        }
    }
}
