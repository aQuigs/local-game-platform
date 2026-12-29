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
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Piece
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
import com.sqftware.gamenight.table.after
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
    /** Whose side each disc has up. Of the balls that three play with, some may have the color of a fourth seat that nobody has. */
    val discs: Map<Square, Seat>,
    val turn: Seat = black,
    val last: Square? = null,
    /** The lines of discs that the one just placed has caught, to be flipped. */
    val caught: List<List<Square>> = emptyList(),
    /** Every seat that comes to the same, if it is a tie. */
    val winners: Set<Seat> = emptySet(),
    val said: Notice? = Notice("goes first", black),
    val players: Int = 2,
) {
    /** Whether it is played with Rolit's balls, which show one of four colors, and not with discs. */
    internal val isRolit: Boolean get() = players > 2
}

/** Reversi: a disc that is placed with others of the other color between it and one of its own flips them all. With more than two it is Rolit, which goes on until the board is full. */
object Reversi : Game<ReversiState> {
    override val name = "Reversi"
    override val overview = "Trap a line of other players' discs between two of yours, and they all flip to your color. The lead can turn around with one move."
    override val traits = Traits(Length.SHORT, Difficulty.MODERATE)
    override val serializer = ReversiState.serializer()
    override val wire = 297
    override val players = 2..4
    override val options = listOf(showMoves)
    override val category = GameCategory.BOARD
    override val inPlay get() = recorded
    override val hasHands = false

    internal fun supply(seat: Seat) = PileId("discs", seat)

    internal fun flip(square: Square, isRolit: Boolean = false) = Move.Flip(square.pile, square.pile, if (isRolit) "Roll" else "Flip")

    override fun howToPlay(rules: Rules): List<Lesson> = howToPlay

    override fun start(players: Int, rules: Rules, seed: Long): ReversiState {
        val black = seats(players).random(Random(seed))
        if (players > 2) return Rolit.start(black, players)

        val middle = listOf(Square(3, 3), Square(4, 4)).associateWith { black } + listOf(Square(3, 4), Square(4, 3)).associateWith { black.other }

        return ReversiState(black, middle)
    }

    override fun choices(state: ReversiState, seat: Seat): List<Choice<ReversiState>> = when {
        seat != state.turn -> emptyList()
        state.caught.isNotEmpty() -> state.caught.flatMap { line -> line.map { square -> flip(square, state.isRolit).then { state.flipped(line) } } }
        else -> state.open(seat).map { square -> state.placing(seat, square).then { state.placed(square) } }
    }

    override fun tries(state: ReversiState, seat: Seat): List<Try> =
        if (state.caught.isEmpty()) state.free.map { Try(state.placing(seat, it)) { if (state.catches(seat)) "That wouldn't catch any" else "It has to go beside a ball" } } else emptyList()

    /** The turn of a seat that cannot move, once everyone has seen so. */
    override fun onward(state: ReversiState): ReversiState? =
        if (state.winners.isEmpty() && state.caught.isEmpty() && state.open(state.turn).isEmpty()) state.copy(turn = state.turn.other, said = Notice("goes again", state.turn.other)) else null

    override fun outcome(state: ReversiState): Outcome? = wonBy(state.winners, state.players) { state.count(it) }

    override val resigning = Resigning<ReversiState>(room = { it.caught.isEmpty() }) { state, by -> state.copy(winners = setOf(by)) }

    override val stats: Stats<ReversiState> = Stats(
        sum("Pieces caught") { seat -> caught(seat) },
        most("Most in one turn") { seat -> caught(seat) },
        atTheEnd("Corners held") { seat -> corners.count { discs[it] == seat } },
        count("Turns skipped") { seat -> this.seat == null && before.turn == seat && after.turn != seat },
        rounds = Rounds("turn", label = "Pieces after each turn", points = { state -> seats(state.players).associate { setOf(it) to state.count(it) } }) { before.discs != after.discs && after.caught.isEmpty() },
    )

    /** How many discs [seat] catches with the one it has just placed, if it has. */
    private fun Change<ReversiState>.caught(seat: Seat): Int? = if (moveOf(seat) is Move.Play) after.caught.sumOf { it.size } else null

    override fun view(state: ReversiState, seat: Seat): TableView {
        val left = seats(state.players).map { PileView(supply(it), "", PileLayout.STACK, List(state.left(it)) { _ -> state.piece(it) }, kind = state.kind) }
        val counts = seats(state.players).map { Fact(state.word(it), "${state.count(it)}", setOf(it)) }

        return TableView(board.squares.map { state.seen(it, seat) } + left, state.said, counts)
    }

    private fun ReversiState.seen(square: Square, seat: Seat): PileView {
        val owner = discs[square]
        val glow = if (winners.isEmpty()) Glow.MOVED.takeIf { square == last } else Glow.WON.takeIf { owner != null && owner == winners.singleOrNull() }

        val cell = if (isRolit) board.cell(Rolit.seen(square, color(seat)), isTurned = false, Shade.FELT) else board.cell(square, isTurned = seat.index == 1, Shade.FELT)

        return square.holding(owner?.let { piece(it) }, kind, cell, glow)
    }

    private val ReversiState.kind get() = if (isRolit) PieceKind.BALL else PieceKind.CHECKER

    private fun ReversiState.piece(seat: Seat): Piece = if (isRolit) Rolit.ball(color(seat)) else disc(seat)

    private fun ReversiState.word(seat: Seat): String = if (isRolit) Rolit.colors[color(seat)] else disc(seat).color.word

    /** Which of the four colors of a ball is [owner]'s, as their sides of the board come clockwise. */
    private fun ReversiState.color(owner: Seat): Int = if (owner.index < players) (owner.index - black.index).mod(players) else owner.index

    private fun ReversiState.disc(seat: Seat) = if (seat == black) Checker(PieceColor.BLACK, under = PieceColor.WHITE) else Checker(PieceColor.WHITE, under = PieceColor.BLACK)

    /** How many [seat] has to place, of which the odd ones are for whoever is to place next. */
    private fun ReversiState.left(seat: Seat): Int {
        val next = if (caught.isEmpty()) turn else turn.after(players)

        return (board.squares.size - discs.size + players - 1 - (seat.index - next.index).mod(players)) / players
    }

    private fun ReversiState.placing(seat: Seat, square: Square) = Move.Play(supply(seat), listOf(left(seat) - 1), square.pile)

    private fun ReversiState.count(seat: Seat) = discs.values.count { it == seat }

    /** The lines of discs that [seat] catches with one at [square]. */
    private fun ReversiState.lines(square: Square, seat: Seat): List<List<Square>> = ways.mapNotNull { (across, up) ->
        val line = square.line(across, up).takeWhile { (discs[it] ?: seat) != seat }.toList()

        line.takeIf { it.isNotEmpty() && discs[square.toward(across, up, it.size + 1)] == seat }
    }

    private val ReversiState.free: List<Square> get() = board.squares.filter { it !in discs }

    private fun ReversiState.catches(seat: Seat): Boolean = free.any { lines(it, seat).isNotEmpty() }

    /** Where [seat] may place a disc. A ball that can't catch any goes beside any other. */
    private fun ReversiState.open(seat: Seat): List<Square> =
        free.filter { lines(it, seat).isNotEmpty() }.ifEmpty { if (isRolit) free.filter { square -> square.around.any { it in discs } } else emptyList() }

    private fun ReversiState.placed(square: Square): ReversiState = copy(discs = discs + (square to turn), last = square).catching(lines(square, turn))

    private fun ReversiState.catching(lines: List<List<Square>>): ReversiState {
        val (piece, turned) = if (isRolit) "ball" to "roll" else "disc" to "flip"
        val count = lines.flatten().size

        return if (lines.isEmpty()) copy(caught = lines).passed() else copy(caught = lines, said = Notice(if (count == 1) "has a $piece to $turned" else "has $count ${piece}s to $turned", turn))
    }

    private fun ReversiState.flipped(line: List<Square>): ReversiState = copy(discs = discs + line.associateWith { turn }).catching(caught - setOf(line))

    private fun ReversiState.passed(): ReversiState {
        val next = copy(turn = turn.after(players), said = null)

        return when {
            next.open(next.turn).isNotEmpty() -> next
            next.open(turn).isNotEmpty() -> next.copy(said = Notice("can't move", next.turn))
            else -> next.ended()
        }
    }

    private fun ReversiState.ended(): ReversiState {
        val (winners, said) = wonByCount(players) { count(it) }

        return copy(winners = winners, said = said)
    }
}
