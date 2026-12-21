package com.sqftware.gamenight.games.balderdash

import com.sqftware.gamenight.table.Foot
import com.sqftware.gamenight.table.Pawns
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare

// In two lines across a space, each a step from the last, which holds too at Start and Finish, where the board's edge moves them in
internal val PAWNS = Pawns(PrintedBoard.BALDERDASH, TokenSheet.BALDERDASHPAWNS, size = 11, spots = List(10) { it % 5 - 2 + it / 5 * 5 to 2 * (it % 5) - 4 })

/** How many of the picture's pixels a cell of the board is. */
private const val CELL = 8.0

/** The middle of Start, of each space from there, and of Finish, traced from the picture of the board. */
private val SPACES = listOf(
    46 to 175, 115 to 185, 167 to 192, 225 to 197, 282 to 200, 337 to 195, 400 to 185, 447 to 165, 497 to 137,
    547 to 110, 600 to 95, 662 to 85, 722 to 82, 782 to 85, 842 to 95, 915 to 110,
)

internal val FINISH = SPACES.lastIndex

/** With the mover's foot a little below the middle, for it to stand on the space. */
internal fun footOf(space: Int): Foot = SPACES[space].let { (x, y) -> x / CELL to y / CELL + 3 }

internal val DIE_PLACE = bare(53, 42, 14, 14)
