package com.sqftware.gamenight.games.chess

import com.sqftware.gamenight.table.ChessRole
import com.sqftware.gamenight.table.Chessman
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
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
data class ChessState(
    val white: Seat,
    val position: Position = Position.START,
    /** Where a pawn has come to the last row, for its player to say what it becomes. */
    val promoting: Square? = null,
    /** What each seat has taken. */
    val taken: List<List<Chessman>> = listOf(emptyList(), emptyList()),
    /** Where the last move went from and to. */
    val path: List<Square> = emptyList(),
    /** How many moves there have been since a man was taken or a pawn moved, and how often each position has come up in that time. */
    val quiet: Int = 0,
    val seen: Repeats<Position> = Repeats<Position>().and(position),
    val talk: Talk = Talk(),
    /** Both seats, if it is a draw. */
    val winners: Set<Seat> = emptySet(),
    val said: Notice? = Notice("goes first", white),
) {
    /** Whose turn it is, which is not over until a pawn has been promoted. */
    val turn: Seat get() = if ((position.turn == PieceColor.WHITE) == (promoting == null)) white else white.other
}

object Chess : Game<ChessState> {
    val chess960 = RuleOption.Switch("chess.960", "Chess960", default = false)

    override val name = "Chess"
    override val overview = "Two armies of sixteen pieces, each kind with a move of its own, and no luck at all. Trap the other player's king to win."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = ChessState.serializer()
    override val wire = 60
    override val players = 2..2
    override val options = listOf(chess960)
    override val category = GameCategory.BOARD
    override val inPlay get() = recorded
    override val hasHands = false

    /** Fifty for each seat. */
    private const val QUIET = 100

    /** What a pawn may become, the likeliest last, where the button for it stands out. */
    internal val promotions = listOf(ChessRole.KNIGHT, ChessRole.BISHOP, ChessRole.ROOK, ChessRole.QUEEN).associateWith { Move.Say(it.word) }

    override fun howToPlay(rules: Rules): List<Lesson> = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long): ChessState {
        val random = Random(seed)
        val white = seats(players).random(random)

        return ChessState(white, if (rules[chess960]) Position.shuffled(random) else Position.START)
    }

    override fun choices(state: ChessState, seat: Seat): List<Choice<ChessState>> {
        val talk = state.talk.choices(seat, state.turn, said = { talk, how -> state.copy(talk = talk, said = how) }, agreed = { state.drawn("It's a draw") })

        return when {
            seat != state.turn || state.talk.isOffered -> talk
            state.promoting != null -> promotions.map { (role, say) -> say.then { state.promoted(state.promoting, role) } }
            else -> state.position.legal.map { step -> Move.Play(step.from.pile, listOf(0), step.to.pile).then { state.stepped(step) } } + talk
        }
    }

    /** A king that castles onto its rook ends elsewhere, which the host shows. */
    override fun showsAtOnce(move: Move, view: TableView): Boolean {
        fun man(pile: PileId) = view.pile(pile)?.pieces?.singleOrNull() as? Chessman

        return move !is Move.Play || man(move.to)?.color != man(move.from)?.color
    }

    override fun outcome(state: ChessState): Outcome? = wonBy(state.winners)

    override val resigning = Resigning<ChessState>(room = { it.promoting == null && !it.talk.isOffered }) { state, by -> state.copy(winners = setOf(by)) }

    override val stats: Stats<ChessState> = Stats(
        atTheEnd("Pieces taken") { seat -> taken[seat.index].size },
        count("Checks") { seat -> this.seat == seat && after.position != before.position && after.promoting == null && after.position.isCheck },
        count("Pawns promoted") { seat -> this.seat == seat && before.promoting != null },
    )

    override fun view(state: ChessState, seat: Seat): TableView {
        val taken = seats(2).map { PileView(PileId("taken", it), "", PileLayout.ROW, state.taken[it.index].sortedBy { man -> man.role }, kind = PieceKind.CHESSMAN) }
        val colors = seats(2).map { Fact(state.color(it).word, seats = setOf(it)) }

        return TableView(board.squares.map { state.seen(it, seat) } + taken, state.said, colors)
    }

    private fun ChessState.seen(square: Square, seat: Seat): PileView {
        val man = position.men[square]
        val winner = winners.singleOrNull()
        val glow = when {
            winner != null -> Glow.WON.takeIf { man?.color == color(winner) }
            winners.isNotEmpty() -> null
            man == Chessman(ChessRole.KING, position.turn) && position.isCheck -> Glow.THREATENED
            else -> Glow.MOVED.takeIf { square in path }
        }
        val isLost = winner != null && man == Chessman(ChessRole.KING, color(winner.other))

        return square.holding(man, PieceKind.CHESSMAN, board.cell(square, isTurned = seat != white), glow).copy(faded = if (isLost) setOf(0) else emptySet())
    }

    private fun ChessState.color(seat: Seat) = if (seat == white) PieceColor.WHITE else PieceColor.BLACK

    private fun ChessState.stepped(step: Step): ChessState {
        val man = position.men.getValue(step.from)
        val gone = position.taken(step)?.let(position.men::getValue)
        val after = copy(
            position = position.after(step).settled,
            taken = taken.mapIndexed { index, men -> if (index == turn.index) men + listOfNotNull(gone) else men },
            path = position.path(step),
            quiet = if (gone != null || man.role == ChessRole.PAWN) 0 else quiet + 1,
        )

        return if (man.role == ChessRole.PAWN && step.to.row == man.color.lastRow) after.copy(promoting = step.to, said = Notice("promotes a pawn", turn)) else after.arrived()
    }

    private fun ChessState.promoted(at: Square, role: ChessRole): ChessState =
        copy(position = position.copy(men = position.men + (at to Chessman(role, position.turn.other))), promoting = null).arrived()

    /** Now that a move is done, what it has come to. */
    private fun ChessState.arrived(): ChessState {
        val next = copy(seen = seen.and(position, isFresh = quiet == 0), talk = Talk(), said = null)

        return when {
            position.legal.isEmpty() && position.isCheck -> next.copy(winners = setOf(turn.other), said = Notice("wins by checkmate", turn.other))
            position.legal.isEmpty() -> next.drawn("Stalemate. It's a draw, since ${color(turn).word} can't move")
            position.isDead -> next.drawn("It's a draw, with too little left to win")
            next.seen.isDraw -> next.drawn(Repeats.DRAW)
            quiet >= QUIET -> next.drawn("It's a draw, after 50 moves each with nothing taken")
            position.isCheck -> next.copy(said = Notice("is in check", turn))
            else -> next
        }
    }

    private fun ChessState.drawn(how: String) = copy(winners = seats(2).toSet(), said = Notice(how))
}
