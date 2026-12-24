package com.sqftware.gamenight.games.magicalathlete

import com.sqftware.gamenight.table.Foot
import com.sqftware.gamenight.table.PrintedBoard

internal const val START = 0
internal const val FINISH = 30

/** The second of the two corners at the far end of the track. */
internal const val SECOND_CORNER = 15

/** What is printed on a space for whoever stops there. */
internal sealed interface Mark {
    /** An arrow, which moves a racer so many [steps]. */
    data class Arrow(val steps: Int) : Mark

    data object Rock : Mark

    data object Star : Mark
}

/** Either side of the track, with the [marks] on its spaces. */
enum class Track(val title: String, val board: PrintedBoard, internal val marks: Map<Int, Mark>) {
    MILD_MILE("Mild Mile", PrintedBoard.MILDMILE, emptyMap()),
    WILD_WILDS(
        "Wild Wilds",
        PrintedBoard.WILDWILDS,
        mapOf(
            1 to Mark.Star, 5 to Mark.Rock, 7 to Mark.Arrow(3), 11 to Mark.Arrow(1), 13 to Mark.Star,
            16 to Mark.Arrow(-4), 17 to Mark.Rock, 23 to Mark.Arrow(2), 24 to Mark.Arrow(-2), 26 to Mark.Rock,
        ),
    ),
}

/** How wide a space is, in cells of the board, and how far down it the feet of whoever stands on it are. */
internal const val SPACE = 8.0
private const val DOWN = 3.0

/** Where a racer's feet are on a [space] of either side: along its top, down its far end, and back along its foot to the finish. */
internal fun footOf(space: Int): Foot = when (space) {
    START -> 15.0 to TOP
    in 1..12 -> 31.2 + (space - 1) * SPACE to TOP
    in 13..14 -> 119.2 to TOP + (space - 12) * 8.3
    in 15 until FINISH -> 119.2 - (space - 15) * SPACE to FOOT
    else -> 7.7 to 26.0
}

private const val TOP = 6 + 7.0 + DOWN
private const val FOOT = 6 + 31.8 + DOWN
