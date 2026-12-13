package com.sqftware.gamenight.games.dontwakedaddy

import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.bare

/** Of the spaces, and of the children and their beds, each at so many columns and rows of the board. */
enum class Hue(column: Int, row: Int) {
    GREEN(7, 18),
    YELLOW(17, 12),
    BLUE(30, 11),
    RED(43, 15),
    ;

    private val dye = Dye.valueOf(name)

    val word get() = dye.word
    val pawn = Token(32 + ordinal, "${dye.title} pawn")
    val bed = standing(column, row)
}

/** A space of the path. One that has a [noise] on it takes so many [presses], unless its card keeps whoever lands there safe. */
internal class Space(val hue: Hue, val noise: Print?, val presses: Int, column: Int, row: Int) {
    val label = noise?.let { "the ${it.word.lowercase()}" } ?: "a plain ${hue.word} space"
    val place = standing(column, row)
}

/** For a pawn to stand there, with its foot a little under the middle of the space. */
internal fun standing(column: Int, row: Int): PilePlace.Cell = bare((column - 8).coerceAtLeast(0), (row - 14).coerceAtLeast(0), 16, 16)

private val hues = listOf(Hue.RED, Hue.BLUE, Hue.YELLOW, Hue.GREEN)

/** The path of the board of 1997, from its first space to the last before the refrigerator. */
internal val PATH = listOf(
    Triple(Print.SKATES, 3, 31 to 25),
    Triple(Print.BASEBALL, 2, 18 to 27),
    Triple(Print.BABY, 4, 10 to 34),
    Triple(Print.TELEVISION, 6, 8 to 45),
    Triple(null, 0, 9 to 57),
    Triple(Print.DOG, 4, 17 to 65),
    Triple(Print.TRICYCLE, 4, 32 to 66),
    Triple(Print.VASE, 5, 45 to 68),
    Triple(Print.CUCKOO_CLOCK, 3, 52 to 75),
    Triple(null, 0, 60 to 82),
    Triple(Print.PARROT, 6, 72 to 83),
    Triple(null, 0, 80 to 77),
    Triple(Print.PICTURE_FRAME, 2, 89 to 74),
    Triple(Print.KEYBOARD, 6, 102 to 74),
    Triple(null, 0, 110 to 69),
    Triple(Print.FRUIT_BOWL, 4, 111 to 58),
    Triple(Print.CAT, 5, 105 to 51),
    Triple(Print.CAKE, 8, 96 to 46),
    Triple(Print.RADIO, 6, 91 to 35),
    Triple(Print.POTS, 4, 93 to 24),
).mapIndexed { index, (noise, presses, at) -> Space(hues[index % hues.size], noise, presses, at.first, at.second) }

/** At the refrigerator, past the [PATH]. */
internal val REFRIGERATOR = standing(99, 18)

/** What the arrow stops on, in degrees clockwise from straight up: a color, or the star, as none. It never stops on a line. */
internal val SPINS: Map<Int, Hue?> = listOf(
    Hue.GREEN to 313..396,
    Hue.YELLOW to 36..113,
    null to 113..154,
    Hue.RED to 154..234,
    Hue.BLUE to 234..313,
).flatMap { (hue, degrees) -> (degrees.first + 4..degrees.last - 4).map { it % 360 to hue } }.toMap()
