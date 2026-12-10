package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class CardColor {
    RED,
    YELLOW,
    GREEN,
    BLUE,
    ;

    /** As a player says it. */
    val word = name.lowercase().replaceFirstChar(Char::titlecase)
}

/** What a [ColorCard] is, as a player [says] it. One that [counts] has a number, with what is [printed] before that. A hand is sorted in this order. */
enum class CardSign(val says: String, val printed: String? = null) {
    NUMBER("", printed = ""),
    LUCKY("lucky ", printed = ""),
    UNLUCKY("unlucky ", printed = ""),
    PLUS("+", printed = "+"),
    TIMES("×", printed = "×"),
    MINUS("−", printed = "−"),
    DIVIDE("÷", printed = "÷"),
    SKIP("skip"),
    REVERSE("reverse"),
    WILD("wild"),
    WILD_DRAW("wild +", printed = "+"),
    FREEZE("freeze"),
    FLIP("flip ", printed = ""),
    HEART("second chance"),
    ONE_MORE("just one more"),
    SWAP("swap"),
    STEAL("steal"),
    DISCARD("discard"),
    ;

    val counts: Boolean get() = printed != null
}

/** A card of a deck made for one game, with no suits or ranks: a [sign], and a [number] where that counts, in a [color] or in none. */
@Serializable
@SerialName("colorcard")
data class ColorCard(val sign: CardSign, val number: Int = 0, val color: CardColor? = null) : Piece {
    init {
        require(if (sign.counts) number in numbers else number == 0) { "No card is $sign $number" }
    }

    /** As a player says it: "red 7", "wild", "+4". */
    override fun toString() = listOfNotNull(color?.word?.lowercase(), if (sign.counts) "${sign.says}$number" else sign.says).joinToString(" ")

    /** Its number as it is printed, if it has one. */
    val printed: String? get() = sign.printed?.let { "$it$number" }

    companion object {
        val numbers = 0..20
    }
}
