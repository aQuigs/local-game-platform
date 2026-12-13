package com.sqftware.gamenight.games.candyland

import com.sqftware.gamenight.table.Pawns
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TokenSheet

/** A color of the spaces, in the order that they have them, and its cards: for one space, and for two. */
internal enum class Hue(val one: Print, val two: Print) {
    PURPLE(Print.PURPLE_SINGLE, Print.PURPLE_DOUBLE),
    YELLOW(Print.YELLOW_SINGLE, Print.YELLOW_DOUBLE),
    BLUE(Print.BLUE_SINGLE, Print.BLUE_DOUBLE),
    ORANGE(Print.ORANGE_SINGLE, Print.ORANGE_DOUBLE),
    GREEN(Print.GREEN_SINGLE, Print.GREEN_DOUBLE),
    RED(Print.RED_SINGLE, Print.RED_DOUBLE),
    ;

    val word get() = name.lowercase()
}

/** A point of the board, in 1060ths of its width from its upper left corner. */
internal data class Point(val x: Int, val y: Int) {
    /** With its foot a little below the point, for the pawn to stand there. */
    fun place(seat: Seat) = PAWNS.place(seat, across = x * CELL, down = y * CELL + 2)
}

/** How many of the board's cells a point is wide. */
private const val CELL = 120 / 1060.0

internal val PAWNS = Pawns(PrintedBoard.CANDYLAND, TokenSheet.CANDYPAWNS, size = 12, spots = listOf(-2 to 0, 2 to 0, 0 to -2, 0 to 2))

private fun points(text: String) = text.trim().split(Regex("\\s+")).map { point -> point.split(",").map(String::toInt).let { (x, y) -> Point(x, y) } }

/** The middle of each space from the first, traced from the picture of the board. */
internal val SPACES = points(
    """
    264,970 307,975 349,974 391,963 433,943 477,923 525,909 574,914 619,932 660,955 701,974 742,985 784,987 824,977 860,949 879,903 864,857 827,831
    782,821 737,820 694,825 653,834 613,841 572,840 542,820 541,786 568,762 608,753 652,753 695,759 736,765 776,772 817,778 858,782 898,783 935,776
    968,760 996,737 1013,704 1014,666 1003,635 979,608 945,585 906,576 864,579 824,593 790,612 754,624 719,620 685,603 655,580 620,561 579,556
    537,559 500,572 467,593 437,617 407,639 374,658 335,672 291,679 245,682 202,680 159,674 122,659 92,635 82,600 102,570 139,553 181,556 219,571
    260,584 304,590 348,582 380,556 375,505 326,481 284,462 252,433 240,394 263,360 302,345 345,348 384,366 416,392 447,421 479,445 513,465 550,480
    588,491 628,499 667,505 708,508 749,510 791,511 831,510 872,506 914,497 951,470 975,438 977,395 961,364 928,345 894,331 862,311 839,281 826,241
    812,201 782,175 745,179 714,206 691,241 672,278 648,309 618,335 584,351 547,358 507,357 466,348 425,333 385,312 340,294 291,285 242,290 189,294
    137,275 102,234 92,182 101,134 137,95 185,80 236,85 281,108 316,143 344,182 376,216
    """,
)

/** Home Sweet Home, which is past the last of the [SPACES]. */
internal val HOME = SPACES.size + 1
internal val DOOR = Point(463, 246)

/** A picture's space, and what that place is called. */
internal class Sight(val space: Int, val place: String)

internal val SIGHTS = mapOf(
    Print.CANDY_HEART to Sight(8, "Candy Hearts"),
    Print.PEPPERMINT_STICK to Sight(16, "Peppermint Stick Forest"),
    Print.GINGERBREAD to Sight(29, "the Gingerbread Plum Tree"),
    Print.GUMDROP to Sight(43, "the Gumdrop Mountains"),
    Print.PEANUT_BRITTLE to Sight(76, "the Crooked Old Peanut Brittle House"),
    Print.LOLLIPOP to Sight(99, "Lollipop Woods"),
    Print.ICE_CREAM_FLOAT to Sight(107, "the Ice Cream Floats"),
)

/** By their number, where 1 is the first. The colors go on past a picture as if it were not there. */
internal val HUES: Map<Int, Hue> = ((1..SPACES.size) - SIGHTS.values.map { it.space }.toSet()).withIndex().associate { (index, space) -> space to Hue.entries[index % Hue.entries.size] }

/** Where a pawn is stuck until its player draws a card of that space's color. */
internal val STICKY = mapOf(48 to "Taffy Pull", 89 to "Cherry Pitfall", 124 to "Cotton Candy Corner")

/** A way [to] a space farther on for a pawn that stops where it starts, [by] some points. */
internal class Trail(val to: Int, val name: String, val by: List<Point>)

internal val TRAILS = mapOf(
    5 to Trail(59, "Rainbow Trail", listOf(Point(425, 872), Point(403, 796), Point(359, 735))),
    34 to Trail(47, "Mountain Pass", listOf(Point(883, 743), Point(922, 700), Point(867, 676), Point(804, 653))),
)
