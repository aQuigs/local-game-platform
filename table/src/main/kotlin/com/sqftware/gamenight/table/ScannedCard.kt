package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A card printed with more than its picture, such as words to read, each on a picture of its own: the [card] of a [set], called [name]. One that [isWide] is so wherever it lies. */
@Serializable
@SerialName("scan")
data class ScannedCard(val set: CardSet, val card: String, val name: String, val isWide: Boolean = false) : Piece {
    init {
        // It names a file, and may come from another device
        require(NAMED.matches(card)) { "No card is called $card" }
    }

    /** Whether it lies on its side, with the top of its picture to the right. */
    val isTurned: Boolean get() = isWide && set.isUpright

    override fun toString() = name

    companion object {
        private val NAMED = Regex("[a-z0-9_-]+(/[a-z0-9_-]+)?")
    }
}

/** The cards that are scanned for a game, or for what adds to it, which its module has under `cards/` and the name of the set, in small letters. */
enum class CardSet(
    /** How many pixels wide each picture is. */
    val wide: Int = 659,
    /** Whether all of them stand upright, so that a wide one is one of them on its side. */
    val isUpright: Boolean = false,
) {
    FOUR_SOULS, FOUR_SOULS_GOLD_BOX, FOUR_SOULS_PLUS, FOUR_SOULS_REQUIEM,
    UNO_NO_MERCY(wide = 353),
    NETRUNNER(wide = 600, isUpright = true),
    ;

    /** Where the picture of [card] is on the class path. */
    fun picture(card: String): String = "cards/${name.lowercase()}/$card.webp"
}
