package com.sqftware.gamenight.games.eelsandescalators

import com.sqftware.gamenight.table.Vector
import kotlin.math.abs

internal const val START = 0
internal const val FINISH = 53

/** The spaces between those two, which have numbers and are what a piece can lie on. */
internal val SQUARES = START + 1 until FINISH

/** The squares with an eel, an escalator or a flower printed on them. */
private val eels = setOf(3, 11, 13, 20, 27, 34, 42, 47, 49, 50)
private val escalators = setOf(1, 6, 12, 14, 18, 24, 25, 30, 35, 40)
private val flowers = setOf(5, 16, 23, 28, 32, 38, 45, 46, 52)

/** What whoever comes to rest on [space] draws from, if anything. */
internal fun packAt(space: Int): Pack? = when (space) {
    in eels -> Pack.EELS
    in escalators -> Pack.ESCALATORS
    in flowers -> Pack.BIKINI_BOTTOM
    else -> null
}

/** How far apart the squares of a row are, and the rows, in tenths of the board's cells. */
private const val ALONG = 200
private const val UP = 388

/** The first straight square of a row, and how far in from the same side the one is that bends into the turn before it, and the turn. */
private const val STRAIGHT = 495
private const val BEND = 285
private const val TURN = 205

/** The last of the straight ones of a row, from 0. */
private const val LAST = 7

/** What each row ends with: all but the last turn to the next there. */
private val ENDS = listOf(10, 21, 32, 43, 52)

/** Which row a [square] is in, from 0. */
internal fun rowOf(square: Int): Int = ENDS.indexOfFirst { square <= it }

/** The middle of a [space] from the upper left corner, as on a photo of the board from straight above, in tenths of its cells. Rows run to the right and to the left by turns, from the bottom up. */
internal fun middle(space: Int): Vector = when (space) {
    START -> Vector(270.0, 1970.0)
    FINISH -> Vector(2115.0, 420.0)
    else -> {
        val row = rowOf(space)
        // The first row has START in place of a bend, and the last FINISH
        val at = space - if (row == 0) 1 else ENDS[row - 1] + 2
        val isTurn = space == ENDS[row] && row < ENDS.lastIndex
        val along = when {
            isTurn -> TURN.mirrored
            at < 0 -> BEND
            at > LAST -> BEND.mirrored
            else -> STRAIGHT + ALONG * at
        }

        Vector((if (row % 2 == 0) along else along.mirrored).toDouble(), (1970 - UP * row - if (isTurn) UP / 2 else 0).toDouble())
    }
}

/** On the other side of the board. */
private val Int.mirrored: Int get() = 2 * STRAIGHT + LAST * ALONG - this

/** How many spaces there are between two. */
internal fun apart(one: Int, other: Int): Int = abs(one - other)
