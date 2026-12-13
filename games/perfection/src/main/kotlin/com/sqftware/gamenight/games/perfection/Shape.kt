package com.sqftware.gamenight.games.perfection

import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.bare
import kotlin.random.Random

/** How many cells of the board a hole takes up, both across and down, and how many holes there are in a row. */
private const val CELLS = 12
private const val ACROSS = 5

/** The first of the pictures of tokens that are of these. */
private const val PICTURE = 36

/** In the order of their holes, along the rows of the real tray. */
enum class Shape(internal val word: String) {
    HALF_CIRCLE("Half circle"),
    SQUARE("Square"),
    S("S"),
    HEXAGON("Hexagon"),
    ASTERISK("Asterisk"),
    STAR("Star"),
    PILL("Pill"),
    RIGHT_TRIANGLE("Right triangle"),
    PROPELLER("Propeller"),
    RECTANGLE("Rectangle"),
    PARALLELOGRAM("Parallelogram"),
    ARCH("Arch"),
    CIRCLE("Circle"),
    CROSS("Cross"),
    BACKWARD_S("Backward S"),
    QUARTER_CIRCLE("Quarter circle"),
    TRAPEZOID("Trapezoid"),
    SIX_POINTED_STAR("Six-pointed star"),
    DIAMOND("Diamond"),
    OCTAGON("Octagon"),
    KITE("Kite"),
    PENTAGON("Pentagon"),
    OVAL("Oval"),
    X("X"),
    TRIANGLE("Triangle"),
    ;

    internal val token = Token(PICTURE + ordinal, word)

    /** Tipped over, and turned so many degrees. */
    internal fun thrown(turn: Int) = Token(token.picture + entries.size, word, turn, held = token.picture)

    internal val hole = bare(16 + ordinal % ACROSS * CELLS, 21 + ordinal / ACROSS * CELLS, CELLS, CELLS)
}

/** Where the shapes lie until they are fitted: down both sides of the case, and in front of it. */
internal val SPOTS = listOf(0, 80).flatMap { side -> List(7) { bare(side, 1 + it * CELLS, CELLS, CELLS) } } +
    List(6) { bare(it * 16, 88, CELLS, CELLS) } + List(5) { bare(8 + it * 16, 100, CELLS, CELLS) }

/** Where a shape may land that the tray throws out: on anything, and never unturned, as only what was thrown down is turned. */
internal fun anywhere(random: Random) = PrintedBoard.PERFECTION.run { bare(random.nextInt(columns - CELLS + 1), random.nextInt(rows - CELLS + 1), CELLS, CELLS) }.copy(turn = random.nextInt(1, 360))
