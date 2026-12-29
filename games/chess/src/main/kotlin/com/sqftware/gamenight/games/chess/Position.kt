package com.sqftware.gamenight.games.chess

import com.sqftware.gamenight.table.ChessRole
import com.sqftware.gamenight.table.Chessman
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.Square
import kotlin.random.Random
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonTransformingSerializer

/** What a game is played on, by how many play it. */
enum class Ground(internal val board: Board) {
    SQUARE(Checkered),
    HEXAGON(Hexagon),
    ;

    /** Whose pawns go two squares over each of these, and where that takes them. */
    internal val passers: Map<Square, Pair<PieceColor, Square>> = board.files.flatMap { (army, files) -> files.map { (_, _, over, at) -> over to (army to at) } }.toMap()

    companion object {
        fun of(players: Int): Ground = entries.single { it.board.armies.size == players }
    }
}

/** A man moved from one square to another. A king that castles with a [rook] moves two, or onto that rook where the men started shuffled. */
@Serializable
internal data class Step(val from: Square, val to: Square, val rook: Square? = null)

/**
 * Where each man stands, with white's first rank as the first row, and whose [turn] it is. Of the kings and rooks, those on the squares
 * [unmoved] have yet to move, and a pawn that has gone two squares can be taken on the one it has [passed], until its army's next turn. Two alike allow the same moves.
 * Where the men behind the pawns started [shuffled][isShuffled], as in Chess960, a king castles by moving onto its rook, since it may not move two.
 */
@Serializable
data class Position(
    val men: Map<Square, Chessman>,
    val turn: PieceColor = PieceColor.WHITE,
    val unmoved: Set<Square> = emptySet(),
    @Serializable(with = Passed::class) val passed: Set<Square> = emptySet(),
    val isShuffled: Boolean = false,
    val ground: Ground = Ground.SQUARE,
) {
    internal val board get() = ground.board

    /** Every move that does not leave the mover's own king in check, or that ends the game by taking a king, as only more than two players can leave one open to that. */
    internal val legal: List<Step> by lazy { men.filterValues { it.color == turn }.keys.flatMap(::stepsFrom).filter { men[it.to]?.role == ChessRole.KING || !after(it).isInCheck(turn) } }

    val isCheck: Boolean get() = isInCheck(turn)
    internal val isCheckmate: Boolean get() = legal.isEmpty() && isCheck

    /** Whether nobody has the men for a checkmate, however badly the others play. With more than two, a lone king may still be mated with another's men in its way. */
    val isDead: Boolean get() {
        val rest = men.filterValues { it.role != ChessRole.KING }
        if (board.armies.size > 2) return rest.isEmpty()

        return rest.isEmpty() || rest.size == 1 && rest.values.single().role in setOf(ChessRole.BISHOP, ChessRole.KNIGHT) ||
            rest.values.all { it.role == ChessRole.BISHOP } && rest.keys.distinctBy { it.isDark }.size == 1
    }

    internal fun isInCheck(army: PieceColor): Boolean = checking(army).isNotEmpty()

    /** The armies that have [army]'s king in check. */
    internal fun checking(army: PieceColor): Set<PieceColor> = men.entries.firstOrNull { it.value == Chessman(ChessRole.KING, army) }?.let { attackers(it.key, army) }.orEmpty()

    /** The armies other than [army] with a man that attacks [square]. */
    private fun attackers(square: Square, army: PieceColor): Set<PieceColor> {
        // Whatever goes along a line goes back along it too, which finds these sooner
        val along = listOf(ChessRole.QUEEN, ChessRole.ROOK, ChessRole.BISHOP, ChessRole.KING).flatMap { role -> reachedBy(square, role).mapNotNull(men::get).filter { it.role == role } }
        val others = men.filter { (from, man) ->
            man.role == ChessRole.PAWN && square in board.takes(man.color, from) || man.role == ChessRole.KNIGHT && square in board.leaps.getValue(from)
        }

        return (along + others.values).mapTo(mutableSetOf()) { it.color } - army
    }

    /** Every square that a man, not a pawn, could move to or protects. */
    private fun reachedBy(from: Square, role: ChessRole): List<Square> {
        fun List<List<Square>>.slid() = flatMap { line -> line.take(line.indexOfFirst { it in men }.let { if (it < 0) line.size else it + 1 }) }

        return when (role) {
            ChessRole.QUEEN -> (board.straight.getValue(from) + board.diagonal.getValue(from)).slid()
            ChessRole.ROOK -> board.straight.getValue(from).slid()
            ChessRole.BISHOP -> board.diagonal.getValue(from).slid()
            ChessRole.KNIGHT -> board.leaps.getValue(from)
            ChessRole.KING -> (board.straight.getValue(from) + board.diagonal.getValue(from)).mapNotNull { it.firstOrNull() }
            ChessRole.PAWN -> error("A pawn is like no other")
        }
    }

    private fun stepsFrom(from: Square): List<Step> {
        val man = men.getValue(from)
        val to = if (man.role == ChessRole.PAWN) pawnSteps(from, man.color) else reachedBy(from, man.role)
        val castles = if (man.role == ChessRole.KING) castles(from, man.color) else emptyList()

        return to.filter { men[it]?.color != man.color }.map { Step(from, it) } + castles
    }

    private fun pawnSteps(from: Square, army: PieceColor): List<Square> =
        board.ahead(army, from).flatMap { way -> way.takeWhile { it !in men } } + board.takes(army, from).filter { it in men || it in passed && passerOf(it) != army }

    /** Whose pawn went two squares [over] one, as only that army's can, and where that took it. */
    private fun passerOf(over: Square): PieceColor = ground.passers.getValue(over).first
    private fun passerAt(over: Square): Square = ground.passers.getValue(over).second

    /**
     * Where the king moves to castle with each rook it may. Nothing but the two can stand where either goes or crosses, and no square the king
     * crosses or lands on can be attacked.
     */
    private fun castles(king: Square, army: PieceColor): List<Step> {
        if (king !in unmoved || isInCheck(army)) return emptyList()

        val home = board.home(army)
        fun between(one: Square, other: Square) = listOf(one, other).map(home::indexOf).sorted().let { (from, to) -> home.subList(from, to + 1) }

        return unmoved.filter { it in home && it != king }.mapNotNull { rook ->
            val (kingTo, rookTo) = castledTo(king, rook)
            val crossed = between(king, kingTo) - king
            val cleared = (crossed + between(rook, rookTo)).toSet() - king - rook

            Step(king, if (isShuffled) rook else kingTo, rook).takeIf { cleared.none { it in men } && crossed.none { attackers(it, army).isNotEmpty() } }
        }
    }

    /** Where a king and the rook it castles with end, as in standard chess: the king on its player's seventh file or third, on the rook's side, with the rook beside it toward the middle. */
    private fun castledTo(king: Square, rook: Square): Pair<Square, Square> {
        val home = board.home(men.getValue(king).color)
        val isShort = home.indexOf(rook) > home.indexOf(king)

        return home[if (isShort) 6 else 2] to home[if (isShort) 5 else 3]
    }

    /** Where the man stands that [step] takes, if it takes one. */
    internal fun taken(step: Step): Square? = when {
        step.rook != null -> null
        step.to in men -> step.to
        step.to in passed && mayTake(step.from, step.to) -> passerAt(step.to)
        else -> null
    }

    /** Whether there is a pawn on [from] that takes on [to], where it may also be able to go without taking. */
    private fun mayTake(from: Square, to: Square): Boolean = men[from]?.run { role == ChessRole.PAWN && to in board.takes(color, from) } == true

    internal fun after(step: Step): Position {
        val man = men.getValue(step.from)
        val moved = when (val rook = step.rook) {
            null -> men - setOfNotNull(step.from, taken(step)) + (step.to to man)
            else -> {
                val (kingTo, rookTo) = castledTo(step.from, rook)
                men - step.from - rook + (kingTo to man) + (rookTo to men.getValue(rook))
            }
        }
        val over = if (man.role == ChessRole.PAWN) board.ahead(man.color, step.from).firstOrNull { it.getOrNull(1) == step.to }?.first() else null

        return copy(men = moved, unmoved = (unmoved - step.from - step.to).thatMayCastle(moved), passed = passed + setOfNotNull(over)).passedOn()
    }

    /** With the turn gone on to the next army. */
    internal fun passedOn(): Position {
        val next = board.armies.run { this[(indexOf(turn) + 1) % size] }

        return copy(turn = next, passed = passed.filterTo(mutableSetOf()) { passerOf(it).let { army -> army != next && men[passerAt(it)] == Chessman(ChessRole.PAWN, army) } })
    }

    /** As if no pawn had passed, but for any that can be taken for it, by the next army or, with more than two, by one after that. */
    internal val settled: Position get() {
        if (passed.isEmpty()) return this

        return copy(
            passed = passed.filterTo(mutableSetOf()) { over ->
                legal.any { it.to == over && mayTake(it.from, over) } || men.any { (from, man) -> man.color != turn && man.color != passerOf(over) && mayTake(from, over) }
            },
        )
    }

    /** The squares that [step] is seen going from and to: where a king castles without moving, its rook's. */
    internal fun path(step: Step): List<Square> {
        val (kingTo, rookTo) = step.rook?.let { castledTo(step.from, it) } ?: return listOf(step.from, step.to)

        return if (kingTo == step.from) listOf(step.rook, rookTo) else listOf(step.from, kingTo)
    }

    /** But for a king without its rooks, and rooks without their king. */
    private fun Set<Square>.thatMayCastle(moved: Map<Square, Chessman>): Set<Square> =
        groupBy { moved[it]?.color }.values.filter { own -> own.size > 1 && own.any { moved[it]?.role == ChessRole.KING } }.flatten().toSet()

    companion object {
        val START: Position = on(Ground.SQUARE)

        fun on(ground: Ground): Position =
            lined(ground, listOf(ChessRole.ROOK, ChessRole.KNIGHT, ChessRole.BISHOP, ChessRole.QUEEN, ChessRole.KING, ChessRole.BISHOP, ChessRole.KNIGHT, ChessRole.ROOK))

        /** As in Chess960: the men behind the pawns in an order drawn at random, the same for every side, with a bishop on each color and the king between the rooks. */
        fun shuffled(random: Random, ground: Ground = Ground.SQUARE): Position {
            val rank = MutableList<ChessRole?>(FILES) { null }
            fun place(role: ChessRole, columns: IntProgression = rank.indices) {
                rank[columns.filter { rank[it] == null }.random(random)] = role
            }

            place(ChessRole.BISHOP, rank.indices step 2)
            place(ChessRole.BISHOP, 1..rank.lastIndex step 2)
            listOf(ChessRole.QUEEN, ChessRole.KNIGHT, ChessRole.KNIGHT).forEach { place(it) }
            listOf(ChessRole.ROOK, ChessRole.KING, ChessRole.ROOK).forEach { rank[rank.indexOf(null)] = it }

            return lined(ground, rank.requireNoNulls(), isShuffled = true)
        }

        /** Each army's men behind its pawns in the order of [rank], from its player's left. */
        private fun lined(ground: Ground, rank: List<ChessRole>, isShuffled: Boolean = false): Position {
            val men = ground.board.run {
                files.flatMap { (army, files) -> files.zip(rank).flatMap { (file, role) -> listOf(file[0] to Chessman(role, army), file[1] to Chessman(ChessRole.PAWN, army)) } }
            }.toMap()

            return Position(men, unmoved = men.filterValues { it.role == ChessRole.KING || it.role == ChessRole.ROOK }.keys, isShuffled = isShuffled, ground = ground)
        }
    }
}

/** Reads the one square, or none, that a state from before three could play has. */
internal object Passed : JsonTransformingSerializer<Set<Square>>(SetSerializer(Square.serializer())) {
    override fun transformDeserialize(element: JsonElement): JsonElement = element as? JsonArray ?: JsonArray(listOf(element) - JsonNull)
}
