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

/** A point of the board, in 1060ths of its width from its upper left corner, as `tools/candyland.html` draws it. */
internal data class Point(val x: Int, val y: Int) {
    /** With its foot a little below the point, for the pawn to stand there. */
    fun place(seat: Seat) = PAWNS.place(seat, across = x * CELL, down = y * CELL + 2)
}

/** How many of the board's cells a point is wide. */
private const val CELL = 120 / 1060.0

internal val PAWNS = Pawns(PrintedBoard.CANDYLAND, TokenSheet.CANDYPAWNS, size = 12, spots = listOf(-2 to 0, 2 to 0, 0 to -2, 0 to 2))

private fun points(text: String) = text.trim().split(Regex("\\s+")).map { point -> point.split(",").map(String::toInt).let { (x, y) -> Point(x, y) } }

/** The middle of each space from the first, traced from a photo of the board of 1978. */
internal val SPACES = points(
    """
    276,964 316,964 356,961 397,952 439,938 482,923 528,913 575,915 619,927 660,945 701,962 742,972 783,971 821,957 847,929 856,892 845,858
    815,833 775,821 733,820 691,824 651,828 613,830 580,825 559,809 558,787 576,767 610,756 650,754 692,757 732,763 773,769 813,774 854,777 894,775 932,766
    962,751 983,729 994,701 994,669 984,638 962,611 928,594 890,587 851,589 815,599 780,610 746,615 712,611 679,598 647,583 613,570 576,563 538,565 502,575
    468,591 437,610 405,630 371,649 334,663 294,672 251,675 208,673 167,666 133,650 109,626 102,600 115,576 145,562 184,560 224,567 264,576 304,580 339,572
    361,550 357,519 330,487 295,459 268,428 261,397 275,371 305,357 342,358 378,372 413,394 446,419 479,444 513,466 548,481 584,492 623,501 663,507 703,511
    742,513 783,513 824,511 864,505 901,492 930,468 947,437 949,405 937,376 912,354 883,335 856,312 834,284 816,250 796,220 769,202 737,203 707,221 681,251
    658,284 635,314 608,336 576,350 540,357 501,356 461,348 420,336 378,320 333,307 287,298 238,292 189,282 145,262 115,229 104,188 114,149 142,117 183,101
    228,103 270,122 307,153 340,188 373,222
    """,
)

/** Home Sweet Home, which is past the last of the [SPACES]. */
internal val HOME = SPACES.size + 1
internal val DOOR = Point(520, 262)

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
    5 to Trail(61, "Rainbow Trail", listOf(Point(449, 828), Point(409, 723))),
    34 to Trail(47, "Mountain Pass", listOf(Point(864, 717), Point(840, 680))),
)
