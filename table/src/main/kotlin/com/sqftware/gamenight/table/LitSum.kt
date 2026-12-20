package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A sum in light bulbs on a dark sign. One that [isTaken] goes dark behind a bill with a Whammy on it, which comes in from the left, laughs, and is
 * off with it to the right.
 */
@Serializable
@SerialName("litSum")
data class LitSum(val dollars: Int, val isTaken: Boolean = false) : Prop {
    init {
        require(dollars >= 0) { "No sign shows $dollars dollars" }
    }

    /** What its bulbs spell. */
    val shown: String get() = "$$dollars"

    override val millis get() = if (isTaken) COMES + LAUGHS + GOES else 0
    override val hits get() = emptyList<Int>()

    companion object {
        /** How long the Whammy takes to come, to laugh and to go, in milliseconds, as on the show. */
        const val COMES = 1_300
        const val LAUGHS = 3_100
        const val GOES = 900

        /** Which bulbs of so many across and down are lit for a character, from the top. */
        const val ACROSS = 5
        const val DOWN = 7
        val BULBS: Map<Char, List<String>> = mapOf(
            '$' to "  *  | ****|* *  | *** |  * *|**** |  *  ",
            '0' to " *** |*   *|*   *|*   *|*   *|*   *| *** ",
            '1' to "  *  | **  |  *  |  *  |  *  |  *  | *** ",
            '2' to " *** |*   *|    *|  ** | *   |*    |*****",
            '3' to " *** |*   *|    *|  ** |    *|*   *| *** ",
            '4' to "   * |  ** | * * |*  * |*****|   * |   * ",
            '5' to "*****|*    |**** |    *|    *|*   *| *** ",
            '6' to " *** |*    |*    |**** |*   *|*   *| *** ",
            '7' to "*****|    *|   * |  *  |  *  | *   | *   ",
            '8' to " *** |*   *|*   *| *** |*   *|*   *| *** ",
            '9' to " *** |*   *|*   *| ****|    *|    *| *** ",
        ).mapValues { (_, bulbs) -> bulbs.split('|') }
    }
}
