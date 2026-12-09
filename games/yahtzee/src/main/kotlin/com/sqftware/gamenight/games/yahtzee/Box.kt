package com.sqftware.gamenight.games.yahtzee

import com.sqftware.gamenight.cards.Die

/** A line of the sheet that a seat scores on once, for what its dice show. One in the upper half counts only dice that show its [face]. */
enum class Box(val label: String, val face: Int? = null) {
    ONES("Ones", 1),
    TWOS("Twos", 2),
    THREES("Threes", 3),
    FOURS("Fours", 4),
    FIVES("Fives", 5),
    SIXES("Sixes", 6),
    THREE_OF_A_KIND("3 of a kind"),
    FOUR_OF_A_KIND("4 of a kind"),
    FULL_HOUSE("Full house"),
    SMALL_STRAIGHT("Small straight"),
    LARGE_STRAIGHT("Large straight"),
    YAHTZEE("Yahtzee"),
    CHANCE("Chance"),
    ;

    /** Dice that are a [joker] make any house or straight. */
    fun points(dice: List<Die>, joker: Boolean = false): Int {
        val faces = dice.map { it.face }
        val alike = faces.groupingBy { it }.eachCount().values

        fun straight(length: Int) = Die.faces.windowed(length).any { faces.containsAll(it) }

        return when (this) {
            ONES, TWOS, THREES, FOURS, FIVES, SIXES -> faces.filter { it == face }.sum()
            THREE_OF_A_KIND -> if (alike.max() >= 3) faces.sum() else 0
            FOUR_OF_A_KIND -> if (alike.max() >= 4) faces.sum() else 0
            FULL_HOUSE -> if (joker || alike.sorted() == listOf(2, 3)) 25 else 0
            SMALL_STRAIGHT -> if (joker || straight(4)) 30 else 0
            LARGE_STRAIGHT -> if (joker || straight(5)) 40 else 0
            YAHTZEE -> if (alike.size == 1) YAHTZEE_POINTS else 0
            CHANCE -> faces.sum()
        }
    }

    companion object {
        const val YAHTZEE_POINTS = 50
    }
}
