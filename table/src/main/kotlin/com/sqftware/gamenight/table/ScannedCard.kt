package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A card printed with more than its picture, such as words to read, each on a picture of its own: the [card] of a [set], called [name]. One that [isWide] is printed so. Any other lies on its side in a pile of [PieceKind.WIDE_CARD]. */
@Serializable
@SerialName("scan")
data class ScannedCard(val set: CardSet, val card: String, val name: String, val isWide: Boolean = false) : Piece {
    init {
        // It names a file, and may come from another device
        require(NAMED.matches(card)) { "No card is called $card" }
    }

    override fun toString() = name

    companion object {
        private val NAMED = Regex("[a-z0-9_-]+(/[a-z0-9_-]+)?")
    }
}

/** The cards that are scanned for a game, or for what adds to it, which its module has under `cards/` and the name of the set, in small letters. */
enum class CardSet(
    /** How many pixels wide each picture is. */
    val wide: Int = 659,
) {
    FOUR_SOULS, FOUR_SOULS_GOLD_BOX, FOUR_SOULS_PLUS, FOUR_SOULS_REQUIEM,

    /** Drawn by now, as [Deck.MERCILESS], but older apps know the name. */
    UNO_NO_MERCY,
    NETRUNNER(wide = 600),

    /** Its back alone: its fronts are put together, as [Fireworks] says. */
    HANABI(wide = 353),
    MAGICAL_ATHLETE(wide = 530),
    QUIDDLER(wide = 324),

    /** Its back alone: its fronts are each a [Phrase]. */
    WERE_DOOMED(wide = 300),
    DOMINION(wide = 493),
    MUNCHKIN(wide = 493),
    EXPLODING_KITTENS(wide = 403),

    /** Besides the characters of Eels and Escalators, its three backs: its other fronts are each a [Phrase]. */
    BIKINI_BOTTOMITES(wide = 480),
    ;

    /** Where the picture of [card] is on the class path. */
    fun picture(card: String): String = SharedPaper.file("cards/${name.lowercase()}/$card.webp")
}
