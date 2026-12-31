package com.sqftware.gamenight.games.chess

import com.sqftware.gamenight.table.Before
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
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tag
import com.sqftware.gamenight.table.Talk
import com.sqftware.gamenight.table.Teams
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.points
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.teamsAcross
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
    val taken: List<List<Chessman>> = position.board.armies.map { emptyList() },
    /** Where the last move went from and to. */
    val path: List<Square> = emptyList(),
    /** How many moves there have been since a man was taken or a pawn moved, and how often each position has come up in that time. */
    val quiet: Int = 0,
    val seen: Repeats<Position> = Repeats<Position>().and(position),
    val talk: Talk = Talk(),
    /** Every seat, if it is a draw. */
    val winners: Set<Seat> = emptySet(),
    /** What each seat has scored, where four play for points, and where the queens stand that were pawns, which are worth no more than those. */
    val points: Scores = if (position.ground == Ground.CROSS) seats(4).associate { setOf(it) to 0 } else emptyMap(),
    val crowned: Set<Square> = emptySet(),
    val said: Notice? = Notice("goes first", white),
) {
    internal val seats: List<Seat> get() = seats(position.board.armies.size)

    internal val isForPoints: Boolean get() = position.ground == Ground.CROSS

    /** The seats still in. */
    internal val standing: List<Seat> get() = position.standing.map(::seatOf)

    /** Whose turn it is, which is not over until a pawn has been promoted. */
    val turn: Seat get() = seatOf(promoting?.let { position.men.getValue(it).color } ?: position.turn)

    /** The armies take their turns as their players sit. */
    internal fun seatOf(army: PieceColor): Seat = white.after(seats.size, steps = position.board.armies.indexOf(army))
    internal fun color(seat: Seat): PieceColor = position.board.armies[(seat.index - white.index).mod(seats.size)]

    /** Where four play for points, the army that has just gone out, for everyone to see that: its king was taken, or it is to move and can't. */
    internal val fallen: PieceColor? get() =
        if (!isForPoints || winners.isNotEmpty()) null else position.standing.firstOrNull { it !in position.kings } ?: position.turn.takeIf { position.legal.isEmpty() }

    /** [seat] and its partner, if it has one. */
    internal fun side(seat: Seat): Set<Seat> = position.board.side(color(seat)).mapTo(mutableSetOf(), ::seatOf)
}

object Chess : Game<ChessState> {
    val chess960 = RuleOption.Switch("chess.960", "Chess960", default = false)
    val teamsOption = RuleOption.Switch("chess.teams", "Teams of two, with 4 players", default = false, before = Before.As(false))

    override val name = "Chess"
    override val overview = "Armies of sixteen pieces, each kind with a move of its own, and no luck at all. Trap another player's king to win."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = ChessState.serializer()
    override val wire = 294
    override val players = 2..4
    override val options = listOf(chess960, teamsOption)
    override val category = GameCategory.BOARD
    override val inPlay get() = recorded
    override val hasHands = false

    /** How many moves each seat has without anything taken. */
    private const val QUIET = 50

    /** What a king is worth, however it falls, and each who is still in at a draw gets. */
    internal const val KING = 20
    internal const val DRAW = 10

    /** What a move scores that has so many kings in check at once, by whether it was a queen's. */
    private val FORKS = mapOf(true to mapOf(2 to 1, 3 to 5), false to mapOf(2 to 5, 3 to 20))

    /** For whoever leads by more than a king, with one other left. */
    internal val claim = Move.Say("Claim the win")

    /** What a pawn may become, the likeliest last, where the button for it stands out. */
    internal val promotions = listOf(ChessRole.KNIGHT, ChessRole.BISHOP, ChessRole.ROOK, ChessRole.QUEEN).associateWith { Move.Say(it.word) }

    override fun howToPlay(rules: Rules): List<Lesson> = lessons(rules)

    override fun teams(players: Int, rules: Rules): Teams? = if (players == 4 && rules[teamsOption]) teamsAcross(2, each = 2) else null

    override fun start(players: Int, rules: Rules, seed: Long): ChessState {
        val random = Random(seed)
        val white = seats(players).random(random)
        val ground = Ground.of(players, isInTeams = teams(players, rules) != null)

        return ChessState(white, if (rules[chess960]) Position.shuffled(random, ground) else Position.on(ground))
    }

    override fun choices(state: ChessState, seat: Seat): List<Choice<ChessState>> {
        // A draw is for two to agree on
        val talk = if (state.seats.size > 2) emptyList() else state.talk.choices(seat, state.turn, said = { talk, how -> state.copy(talk = talk, said = how) }, agreed = { state.drawn("It's a draw") })

        return when {
            seat != state.turn || state.talk.isOffered -> talk
            state.promoting != null -> promotions.map { (role, say) -> say.then { state.promoted(state.promoting, role) } }
            else -> state.position.legal.map { step -> Move.Play(step.from.pile, listOf(0), step.to.pile).then { state.stepped(step) } } + talk +
                listOfNotNull(claim.then { state.won(seat, "with ${points(state.score(seat))}") }.takeIf { state.mayClaim(seat) })
        }
    }

    /** Where four play for points, a pawn becomes a queen by itself, and whoever is out has their men turn gray. */
    override fun onward(state: ChessState): ChessState? = when {
        !state.isForPoints -> null
        state.promoting != null -> state.promoted(state.promoting, ChessRole.QUEEN)
        else -> state.fallen?.let { state.out(it) }
    }

    /** A king that castles onto its rook ends elsewhere, which the host shows. */
    override fun showsAtOnce(move: Move, view: TableView): Boolean {
        fun man(pile: PileId) = view.pile(pile)?.pieces?.singleOrNull() as? Chessman

        return move !is Move.Play || man(move.to)?.color != man(move.from)?.color
    }

    override fun outcome(state: ChessState): Outcome? = when {
        state.isForPoints -> wonBy(state.winners, state.seats.size) { state.score(it) }
        else -> state.seats.map(state::side).distinct().wonBy(state.winners)
    }

    // Whoever is out may still win on points, which nobody can take from them by giving up
    override val resigning = Resigning<ChessState>(room = { it.promoting == null && !it.talk.isOffered && it.standing.containsAll(it.leading) }, stillIn = { it.standing }) { state, by -> state.copy(winners = state.side(by)) }

    override val stats: Stats<ChessState> = Stats(
        atTheEnd("Pieces taken") { seat -> taken[seat.index].size },
        count("Checks") { seat -> before.turn == seat && after.position != before.position && after.promoting == null && after.position.checkedBy(after.color(seat)).isNotEmpty() },
        count("Pawns promoted") { seat -> before.turn == seat && before.promoting != null && after.promoting == null },
    )

    override fun view(state: ChessState, seat: Seat): TableView {
        val taken = state.seats.map { PileView(PileId("taken", it), "", PileLayout.ROW, state.taken[it.index].sortedBy { man -> man.role }, kind = PieceKind.CHESSMAN) }
        val colors = state.seats.map { Fact(state.color(it).word, seats = setOf(it)) }
        val board = state.position.board

        return TableView(board.squares.map { state.seen(it, seat) } + taken, state.said, colors + state.points.facts("Points"), partners = state.side(seat) - seat, board = board.print, turned = board.turned(state.color(seat)))
    }

    private fun ChessState.seen(square: Square, seat: Seat): PileView {
        val man = position.men[square]
        val won = if (winners.size < seats.size) winners.map(::color) else emptyList()
        val glow = when {
            winners.isNotEmpty() -> Glow.WON.takeIf { man?.color in won }
            man?.role == ChessRole.KING && position.isInCheck(man.color) -> Glow.THREATENED
            else -> Glow.MOVED.takeIf { square in path }
        }
        // With more than two, only those of whoever is out or in checkmate, whose turn it would be
        val isLost = man?.role == ChessRole.KING && (man.isOut || won.isNotEmpty() && man.color !in won && (seats.size == 2 || man.color == position.turn && position.isCheckmate))

        return square.holding(man, PieceKind.CHESSMAN, position.board.cell(square, color(seat)), glow).copy(faded = if (isLost) setOf(0) else emptySet(), tags = if (square in crowned && man?.isOut == false) mapOf(0 to Tag("1")) else emptyMap())
    }

    private fun ChessState.stepped(step: Step): ChessState {
        val man = position.men.getValue(step.from)
        val at = position.taken(step)
        val gone = at?.let(position.men::getValue)
        // With more than two, a check may be found on whoever is yet to answer it
        val king = gone?.takeIf { it.role == ChessRole.KING && !it.isOut }
        val after = copy(
            position = position.after(step).settled,
            taken = taken.mapIndexed { index, men -> if (index == turn.index) men + listOfNotNull(gone) else men },
            path = position.path(step),
            quiet = if (gone != null || man.role == ChessRole.PAWN) 0 else quiet + 1,
            said = king?.let { Notice("takes ${it.color.word}'s king, for $KING points", turn) },
            points = given(turn, if (gone == null || gone.isOut) 0 else (if (at in crowned) ChessRole.PAWN else gone.role).worth),
            crowned = if (step.from in crowned) crowned - step.from + step.to else crowned - step.to,
        )

        return when {
            king != null && !isForPoints -> after.won(turn, "by taking a king")
            man.role == ChessRole.PAWN && position.board.promotes(man.color, step.to) -> after.copy(promoting = step.to, said = after.said ?: Notice("promotes a pawn", turn))
            else -> after.forked(man.color).arrived()
        }
    }

    private fun ChessState.promoted(at: Square, role: ChessRole): ChessState {
        val army = position.men.getValue(at).color

        return copy(position = position.copy(men = position.men + (at to Chessman(role, army))), promoting = null, crowned = if (isForPoints) crowned + at else crowned, said = null).forked(army).arrived()
    }

    /** Now that a move is done, or that an army is out, what it has come to. */
    private fun ChessState.arrived(): ChessState {
        val next = copy(seen = seen.and(position, isFresh = quiet == 0), talk = Talk())

        return when {
            next.fallen != null -> next
            position.isCheckmate -> next.won(mater(), "by checkmate")
            position.legal.isEmpty() && !position.ground.isWaitedOut -> next.drawn("Stalemate. It's a draw, since ${color(turn).word} can't move")
            position.isDead -> next.drawn("It's a draw, with too little left to win")
            next.seen.isDraw -> next.drawn(Repeats.DRAW)
            quiet >= QUIET * standing.size -> next.drawn("It's a draw, after $QUIET moves each with nothing taken")
            position.legal.isEmpty() -> next.passedOver()
            position.isCheck && said == null -> next.copy(said = Notice("is in check", turn))
            else -> next
        }
    }

    /** With what [army] scores by the move it just made, if that has more than one king in check. */
    private fun ChessState.forked(army: PieceColor): ChessState {
        if (!isForPoints) return this

        val kings = position.checkedBy(army).size
        val more = FORKS.getValue(position.men[path.last()]?.role == ChessRole.QUEEN)[kings] ?: return this

        return copy(points = given(seatOf(army), more), said = said ?: Notice("checks $kings kings, for ${points(more)}", seatOf(army)))
    }

    /** Without [army]. That scores for whoever has it in checkmate, or for its own player if it only can't move. A king that was taken has scored already. */
    private fun ChessState.out(army: PieceColor): ChessState {
        val scored = when {
            army !in position.kings -> this
            position.isCheck -> mater().let { copy(points = given(it, KING), said = Notice("checkmates ${army.word}, for $KING points", it)) }
            else -> copy(points = given(turn, KING), said = Notice("can't move, for $KING points", turn))
        }

        // With fewer left to count for, the moves so far could already be too many
        return scored.copy(position = position.without(army), quiet = 0).run { if (standing.size == 1) finished() else arrived() }
    }

    /** What each is worth to whoever takes it, where four play for points. */
    internal val ChessRole.worth get() = when (this) {
        ChessRole.PAWN -> 1
        ChessRole.KNIGHT -> 3
        ChessRole.BISHOP, ChessRole.ROOK -> 5
        ChessRole.QUEEN -> 9
        ChessRole.KING -> KING
    }

    private fun ChessState.score(seat: Seat): Int = points.getValue(setOf(seat))

    /** What each has scored, with so much [more] for [seat]. */
    private fun ChessState.given(seat: Seat, more: Int): Scores = points.adding { if (seat in it) more else 0 }

    /** Whoever leads by more than a king, with one other left, would win even in checkmate. */
    private fun ChessState.mayClaim(seat: Seat): Boolean =
        isForPoints && standing.size == 2 && (seats - seat).all { score(seat) > score(it) + if (it in standing) KING else 0 }

    /** Whoever has the most points, where four play for those. */
    private val ChessState.leading: Set<Seat> get() = if (isForPoints) points.outcome().places.first() else emptySet()

    private fun ChessState.finished(): ChessState {
        val most = points(points.values.max())

        return copy(winners = leading, said = leading.singleOrNull()?.let { Notice("wins with $most", it) } ?: Notice("It's a tie, at $most each"))
    }

    /** Whoever moved last of those who have the player to move in checkmate, whose turns came just before. */
    private fun ChessState.mater(): Seat = position.checking(position.turn).map(::seatOf).inTurnAfter(turn).last()

    /** With more than two, whoever can't move but is not in check waits until another's move lets them, unless nobody can move at all. */
    private fun ChessState.passedOver(): ChessState {
        val next = generateSequence(position.passedOn()) { it.passedOn() }.take(seats.size - 1).firstOrNull { it.legal.isNotEmpty() || it.isCheck }
            ?: return drawn("Stalemate. It's a draw, since nobody can move")
        val after = copy(position = next, said = Notice("can't move", turn))

        return if (next.isCheckmate) after.won(after.mater(), "by checkmate") else after
    }

    private fun ChessState.won(by: Seat, how: String) = side(by).let { copy(winners = it, said = Notice(if (it.size > 1) "and partner win $how" else "wins $how", by)) }

    private fun ChessState.drawn(how: String): ChessState {
        if (!isForPoints) return copy(winners = seats.toSet(), said = Notice(how))

        return copy(points = points.adding { if (it.single() in standing) DRAW else 0 }).run {
            val end = leading.singleOrNull()?.let { "${color(it).word} wins with ${score(it)}" } ?: "it's a tie at ${points.values.max()}"

            copy(winners = leading, said = Notice("$how. That's $DRAW points each, and $end"))
        }
    }
}
