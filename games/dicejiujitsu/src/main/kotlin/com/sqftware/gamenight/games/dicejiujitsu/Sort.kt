package com.sqftware.gamenight.games.dicejiujitsu

import com.sqftware.gamenight.table.DieColor
import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.Rank

private fun upTo(highest: Int) = (1..highest).map(Int::toString)

private val vowels = setOf("A", "E")

/** The faces of a card die, with an ace as the lowest. */
internal val ranks = listOf(Rank.ACE, Rank.NINE, Rank.TEN, Rank.JACK, Rank.QUEEN, Rank.KING).associateBy { it.symbol }

private val inks = mapOf("A" to DieColor.BLACK, "9" to DieColor.BLACK, "10" to DieColor.RED, "J" to DieColor.BLUE, "Q" to DieColor.GREEN, "K" to DieColor.RED)

/** A sort of die, with its [faces] from the lowest up, and how many of it a seat starts with among [ten] dice, and among [twenty]. */
enum class Sort(val shape: DieShape, val color: DieColor, val faces: List<String>, val ten: Int = 0, val twenty: Int = 1) {
    LARGE_RED(DieShape.LARGE, DieColor.RED, upTo(6), ten = 1),
    LARGE_WHITE(DieShape.LARGE, DieColor.WHITE, upTo(6)),
    MEDIUM_BLUE(DieShape.MEDIUM, DieColor.BLUE, upTo(6), ten = 1),
    MEDIUM_GREEN(DieShape.MEDIUM, DieColor.GREEN, upTo(6), twenty = 2),
    MEDIUM_BLACK(DieShape.MEDIUM, DieColor.BLACK, upTo(6), twenty = 2),
    SMALL_ORANGE(DieShape.SMALL, DieColor.ORANGE, upTo(6)),
    SMALL_PURPLE(DieShape.SMALL, DieColor.PURPLE, upTo(6)),
    SMALL_YELLOW(DieShape.SMALL, DieColor.YELLOW, upTo(6), ten = 1),
    DOUBLING(DieShape.CUBE, DieColor.WHITE, listOf("2", "4", "8", "16", "32", "64"), ten = 1),
    FOUR(DieShape.FOUR, DieColor.YELLOW, upTo(4)),
    EIGHT(DieShape.EIGHT, DieColor.BLUE, upTo(8), ten = 1),
    TEN(DieShape.TEN, DieColor.BLACK, upTo(9) + "0"),
    TWELVE(DieShape.TWELVE, DieColor.GREEN, upTo(12), ten = 1),
    TWENTY(DieShape.TWENTY, DieColor.RED, upTo(20), ten = 1),
    COLORS(DieShape.CUBE, DieColor.WHITE, OddDie.colors.map { it.word }, ten = 1),

    /** Of a color that no color die shows, so that the two are never a match. */
    LETTERS(DieShape.CUBE, DieColor.IVORY, listOf("N", "R", "S", "T", "A", "E"), ten = 1),
    CARDS(DieShape.CUBE, DieColor.WHITE, ranks.keys.toList(), ten = 1, twenty = 2),
    ;

    fun showing(face: String) = OddDie(shape, color, face, inks[face].takeIf { this == CARDS })

    /** As it lies in a hat, where it shows what it is. */
    val unthrown get() = showing(if (this == COLORS) OddDie.COLORS else faces.last())
}

/** A die as it was thrown. */
data class Thrown(val sort: Sort, val face: String) {
    val isCard get() = sort == Sort.CARDS
    val isAce get() = isCard && face == "A"
    val isVowel get() = sort == Sort.LETTERS && face in vowels
    val isHighest get() = face == sort.faces.last()

    /** A letter or a color counts as 0. */
    val number get() = if (sort == Sort.TEN && face == "0") 10 else if (isCard) ranks.getValue(face).aceLow else face.toIntOrNull() ?: 0

    /** What a color die has to show to match it. */
    val color get() = when (val color = if (sort == Sort.COLORS) DieColor.valueOf(face.uppercase()) else inks[face].takeIf { isCard } ?: sort.color) {
        DieColor.ORANGE -> DieColor.RED
        DieColor.PURPLE -> DieColor.BLUE
        else -> color
    }
}

/** What two dice come to, thrown against each other, and why. A die stands for the seat that threw it, since two alike are always at war. */
sealed interface Verdict {
    data class Won(val die: Thrown, val why: String) : Verdict

    data class War(val why: String) : Verdict

    /** The seat with this [die] throws another. */
    data class Again(val die: Thrown, val why: String) : Verdict
}

fun verdict(one: Thrown, two: Thrown, inSquareOff: Boolean): Verdict {
    val dice = listOf(one, two)
    // A letter goes by its own rules whatever it meets, and then a color
    val (first, second) = dice.sortedByDescending { listOf(Sort.COLORS, Sort.LETTERS).indexOf(it.sort) }
    val (low, high) = dice.sortedBy { it.number }

    return when {
        first.sort == Sort.LETTERS -> letterAgainst(first, second, inSquareOff)
        first.sort == Sort.COLORS -> colorAgainst(first, second)
        low.isAce && high.isCard && !high.isAce -> Verdict.Won(low, "wins with an ace")
        low.number != high.number -> Verdict.Won(high, "wins, ${high.number} to ${low.number}")
        dice.all { it.sort.shape.isSpotted } && one.sort.shape != two.sort.shape -> Verdict.Won(dice.maxBy { it.sort.shape }, "wins the tie with the larger die")
        else -> Verdict.War("A tie: war!")
    }
}

private fun letterAgainst(letter: Thrown, other: Thrown, inSquareOff: Boolean): Verdict = when {
    other.sort == Sort.LETTERS && (inSquareOff || letter.isVowel == other.isVowel) -> Verdict.War("Two letters: war!")
    other.sort == Sort.LETTERS -> Verdict.Won(if (letter.isVowel) letter else other, "wins with a vowel")
    letter.isVowel && inSquareOff -> Verdict.War("A vowel: both throw again")
    letter.isVowel -> Verdict.Again(letter, "has a vowel and throws another die")
    inSquareOff -> Verdict.Again(letter, "has a consonant and throws another die")
    other.sort.shape.isSpotted || other.sort == Sort.DOUBLING -> Verdict.Won(letter, "wins: a consonant beats that die")
    else -> Verdict.Won(other, "wins: that die beats a consonant")
}

private fun colorAgainst(color: Thrown, other: Thrown): Verdict = when {
    other.sort == Sort.COLORS -> Verdict.War("Two colors: war!")
    color.color == other.color -> Verdict.War("The colors match: war!")
    other.isHighest -> Verdict.Won(color, "wins: a color beats the highest face")
    else -> Verdict.Won(other, "wins: a color counts as 0")
}
