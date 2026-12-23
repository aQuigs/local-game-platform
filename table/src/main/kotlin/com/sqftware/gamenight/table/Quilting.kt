package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What a seat has sewn: the patches [laid] on its board, each of the set numbered as it is among all of [Patch]. It has so many [buttons] to pay with, its time token is
 * [at] that space of the [TimeBoard], and [hasTile] says whether it was the first to fill a square of seven by seven.
 */
@Serializable
data class Quilt(val buttons: Int, val laid: List<Laid> = emptyList(), val at: Int = 0, val hasTile: Boolean = false) {
    val covered: Set<Square> get() = laid.flatMapTo(mutableSetOf()) { it.squares }

    /** How many buttons are sewn on. */
    val sewnOn: Int get() = laid.sumOf { it.patch.buttons }

    /** How many squares are still bare. */
    val bare: Int get() = SIZE * SIZE - laid.sumOf { it.shape.size }

    companion object {
        /** How many squares it is wide and high. */
        const val SIZE = 9
    }
}

/** Which patch it is, on a [Quilt]. */
val Laid.patch: Patch get() = Patch.entries[set]

/** A patch as it lies where it can be picked up. */
val Patch.lying: Laid get() = Laid(ordinal, shape)

/**
 * The [quilts] of all seats, with the [ring] of patches that are yet to be sewn, clockwise from the neutral token on, and the [TimeBoard]. The seat numbered [turn]
 * is to play, whose time token lies on top of any other there. It has a leather patch to sew first if [hasLeather].
 * An example may have only some of it: one quilt by itself, the time board and no [ring], or the ring and no [quilts].
 */
@Serializable
@SerialName("quilting")
data class Quilting(val quilts: List<Quilt>, val ring: List<Patch> = emptyList(), val turn: Int? = null, val hasLeather: Boolean = false) : LayingBoard {
    /** What can be picked up: the next few of the ring, or a leather patch alone. */
    val offered: List<Patch> get() = if (hasLeather) listOf(Patch.LEATHER) else ring.take(OFFERED)

    /** The spaces with a leather patch that no token has come to yet. */
    val leathers: List<Int> get() = TimeBoard.leathers.filter { space -> quilts.all { it.at < space } }

    override val size: Int get() = Quilt.SIZE

    /** Any patch of the ring can be held, to see where it would go before it is for sale. */
    override fun has(piece: Laid): Boolean =
        turn != null && Patch.entries.getOrNull(piece.set).let { it?.shape == piece.shape && if (it == Patch.LEATHER) hasLeather else it in ring }

    /** Sewn on by whoever's turn it is, and paid for: the neutral token goes to where it was in the ring. */
    override fun laying(piece: Laid): Quilting {
        val quilt = quilts[checkNotNull(turn)]
        val from = ring.indexOf(piece.patch)

        return copy(ring = ring.drop(from + 1) + ring.take(maxOf(from, 0)), hasLeather = false).with(quilt.copy(buttons = quilt.buttons - piece.patch.price, laid = quilt.laid + piece))
    }

    /** With this as the quilt of whoever's turn it is. */
    fun with(quilt: Quilt): Quilting = copy(quilts = quilts.mapIndexed { seat, each -> if (seat == turn) quilt else each })

    companion object {
        /** How many patches after the neutral token can be bought. */
        const val OFFERED = 3
    }
}

/** The board that time runs out on: spaces in a spiral, from the start, which is 0, to its middle. */
object TimeBoard {
    const val END = 53

    /** How long a token takes to go a space, in milliseconds. */
    const val STEP = 130

    /** The spaces with a leather patch before them. */
    val leathers: List<Int> = listOf(20, 26, 32, 44, 50)

    private const val SQUARES = 8

    // The squares of the spiral after those of the start, each once around shorter by a square on every side
    private val spiral = buildList {
        var square = Square(2, 0)

        for ((at, long) in listOf(5, 7, 7, 6, 6, 5, 5, 4, 4, 3, 3, 2).withIndex()) repeat(long) {
            val (across, down) = listOf(1 to 0, 0 to 1, -1 to 0, 0 to -1)[at % 4]

            square = square.toward(across, down)
            add(square)
        }
    }

    /** The middle of each space, so much of the board's width from its left and of its height from its top. The two spaces beside a leather patch share three squares. */
    val spots: List<Pair<Float, Float>> = buildList {
        val squares = spiral.iterator()

        add(spot(1f, 0f))
        while (size < END) {
            val first = squares.next()

            if (size + 1 in leathers) {
                val middle = squares.next()

                for (end in listOf(first, squares.next())) add(spot((end.column * 3 + middle.column) / 4f, (end.row * 3 + middle.row) / 4f))
            } else {
                add(spot(first.column.toFloat(), first.row.toFloat()))
            }
        }
        add(spot(3.5f, 3.5f))
    }

    private fun spot(column: Float, row: Float) = 0.0235f + (column + 0.5f) * 0.9515f / SQUARES to 0.02f + (row + 0.5f) * 0.958f / SQUARES
}
