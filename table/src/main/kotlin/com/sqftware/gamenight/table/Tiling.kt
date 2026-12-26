package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

private const val QUARTERS = 4

private val ASIDE = 0f to 0f

/**
 * Squares joined side to side, as [drawn]: rows from the top down, with a `#` for each square. A tray holds one of each of up to five of them, and is [wide] or
 * [tall] to fit where it goes: each lies there so many squares from its left and its top.
 */
enum class Polyomino(drawn: String, val wide: Pair<Float, Float> = ASIDE, val tall: Pair<Float, Float> = ASIDE) {
    I5("#####", 0f to 0f, 0f to 0f),
    L5("####/#...", 0f to 1.6f, 0f to 1.6f),
    F(".##/##./.#.", 5.8f to 0.3f, 5.7f to 0.3f),
    T5("###/.#./.#.", 9.5f to 0.3f, 12.9f to 4.5f),
    V5("#../#../###", 13.2f to 0.3f, 9.3f to 0.3f),
    W("#../##./.##", 16.9f to 0.3f, 12.9f to 0.3f),
    X(".#./###/.#.", 20.6f to 0.3f, 16.5f to 0.3f),
    Z5("##./.#./.##", 24.5f to 0.3f, 9.3f to 4.5f),
    N("##../.###", 0f to 5.8f, 0f to 5.8f),
    Y("####/.#..", 4.7f to 5.8f, 4.7f to 5.8f),
    P("##/##/#.", 13.1f to 4.6f, 0f to 8.4f),
    U("##/#./##", 15.8f to 4.6f, 3.5f to 8.4f),
    I4("####", 0f to 4.2f, 0f to 4.2f),
    O4("##/##", 9.9f to 5.8f, 17f to 5.8f),
    T4("#./##/#.", 18.5f to 4.6f, 7f to 8.4f),
    S4("#./##/.#", 21.1f to 4.6f, 10.5f to 8.4f),
    L4("#./#./##", 23.7f to 4.6f, 14f to 8.4f),
    I3("###", 9.4f to 4.2f, 16.5f to 4.2f),
    V3("#./##", 26f to 4.9f, 17.5f to 8.9f),
    I2("##", 4.7f to 4.2f, 4.7f to 4.2f),
    I1("#", 7.7f to 4.2f, 7.7f to 4.2f),
    F6("..#./####/.#.."),
    M6(".##./####"),
    P6("####/..##"),
    S6("###./.###"),
    T6("#.../####/#..."),
    U6("#..#/####"),
    W6("##./##./.##"),
    X6(".#../####/.#.."),
    Y6(".##/##./.##"),
    Z6("#.../####/...#"),
    H7("#.#/###/#.#"),
    X7("..#../#####/..#.."),
    X8(".##./####/.##."),
    ;

    val rows: List<String> = drawn.split('/')
    val size: Int = drawn.count { it == '#' }

    /** Its squares each way it can lie: turned so many quarters clockwise, and from the fifth on turned over first. */
    private val lies: List<List<Square>> = List(Laid.LIES) { lie ->
        val flat = rows.flatMapIndexed { row, squares -> squares.indices.filter { squares[it] == '#' }.map { Square(it, row) } }
        val over = if (lie < QUARTERS) flat else flat.map { it.copy(column = -it.column) }

        List(lie % QUARTERS) { it }.fold(over) { squares, _ -> squares.map { Square(-it.row, it.column) } }.cornered()
    }

    /** Those of its lies that look different. */
    val ways: List<Int> = lies.indices.distinctBy { lies[it].toSet() }

    /** From the top left corner of the least that holds them all. */
    fun squares(lie: Int): List<Square> = lies[lie]

    companion object {
        private const val MOST_IN_TRAY = 5

        /** Those that a tray holds. */
        val inTray: List<Polyomino> = entries.filter { it.size <= MOST_IN_TRAY }
    }
}

private fun List<Square>.cornered(): List<Square> = minOf { it.column }.let { left -> minOf { it.row }.let { top -> map { Square(it.column - left, it.row - top) } } }

/** A [shape] of a [set] on a board, or held over it, as it [lies][Polyomino.squares], from the square [x] from the left and [y] from the top. */
@Serializable
data class Laid(val set: Int, val shape: Polyomino, val lie: Int = 0, val x: Int = 0, val y: Int = 0) {
    init {
        require(lie in 0 until LIES) { "Nothing lies $lie" }
    }

    val squares: List<Square> get() = shape.squares(lie).map { Square(x + it.column, y + it.row) }

    val columns: Int get() = shape.squares(lie).maxOf { it.column } + 1
    val rows: Int get() = shape.squares(lie).maxOf { it.row } + 1

    fun turned(): Laid = lying(lie / QUARTERS * QUARTERS + (lie + 1) % QUARTERS)

    /** Turned over, from left to right as it lies now. */
    fun flipped(): Laid = lying((LIES - lie) % QUARTERS + if (lie < QUARTERS) QUARTERS else 0)

    /** Lying another way about the same middle, so that as many turns as there are bring it back to where it was. */
    fun lying(lie: Int) = copy(lie = lie).let { it.copy(x = x + (columns - it.columns) / 2, y = y + (rows - it.rows) / 2) }

    /** Moved no farther than onto a board of [size] squares each way. */
    fun on(size: Int): Laid = copy(x = x.coerceIn(0, size - columns), y = y.coerceIn(0, size - rows))

    /** Whether it covers only what of this [room] is not [TAKEN], and a [START]. */
    fun fits(room: List<String>): Boolean {
        val covered = squares.map { room.getOrNull(it.row)?.getOrNull(it.column) ?: return false }

        return TAKEN !in covered && START in covered
    }

    companion object {
        /** What a row of the room on a board says of each square: that no piece may cover it, that any may, and that one of these has to be. */
        const val TAKEN = '#'
        const val OPEN = '.'
        const val START = '*'

        /** How many ways a piece can lie, of which some look the same. */
        const val LIES = 2 * QUARTERS
    }
}

/** A board that shapes are laid on, each held over it first. */
@Serializable
sealed interface LayingBoard : Piece {
    /** How many squares it has each way. */
    val size: Int

    /** Whether there is a [piece] like that left to lay. */
    fun has(piece: Laid): Boolean

    /** Once this has been laid. */
    fun laying(piece: Laid): LayingBoard

    /** [piece] where it can be held, no farther than onto the board, if there is one. */
    fun holding(piece: Laid): Laid? = piece.takeIf(::has)?.on(size)
}

/**
 * A board of [size] squares each way that [sets] of polyominoes are laid on, each in a tray beside it, in the order they are played in, and what has been
 * [laid] there, the last of it last. The set numbered [turn] is to play, if any is.
 */
@Serializable
@SerialName("tiling")
data class Tiling(override val size: Int, val sets: List<TileSet>, val laid: List<Laid> = emptyList(), val turn: Int? = null) : LayingBoard {
    /** The set that one of these [seats] lays from next, if they have any that can still play. */
    fun next(seats: Set<Seat>): Int? = turn?.let { turn -> sets.indices.map { (turn + it) % sets.size }.firstOrNull { sets[it].seat in seats && !sets[it].isOut } }

    override fun has(piece: Laid): Boolean = sets.getOrNull(piece.set)?.run { !isOut && piece.shape in left } == true

    override fun laying(piece: Laid): Tiling = copy(sets = sets.mapIndexed { at, set -> if (at == piece.set) set.copy(left = set.left - piece.shape) else set }, laid = laid + piece)
}

/** What is [left] to lay of the set of one [dye], which [seat] lays next. One that [isOut] lays no more. */
@Serializable
data class TileSet(val dye: Dye, val seat: Seat, val left: List<Polyomino>, val isOut: Boolean = false)

/** The room for a piece on a board of [size] squares each way, in rows from the top down, where it may cover none of those [taken] and has to cover one of [starts]. */
fun room(size: Int, taken: Set<Square>, starts: Set<Square>): List<String> = List(size) { row ->
    List(size) { column -> Square(column, row).let { if (it in taken) Laid.TAKEN else if (it in starts) Laid.START else Laid.OPEN } }.joinToString("")
}

/** Every way to lay a piece of this shape, of [set], where there is [room]. */
fun Polyomino.placed(set: Int, room: List<String>): Sequence<Laid> {
    val starts = room.flatMapIndexed { row, squares -> squares.indices.filter { squares[it] == Laid.START }.map { Square(it, row) } }

    // Where only starts are free, the first of its squares finds every way by itself
    val anchors = if (room.any { Laid.OPEN in it }) size else 1

    return ways.asSequence().flatMap { lie -> starts.flatMap { start -> squares(lie).take(anchors).map { Laid(set, this, lie, start.column - it.column, start.row - it.row) } } }.filter { it.fits(room) }
}
