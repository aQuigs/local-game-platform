package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A card that is all picture. */
@Serializable
@SerialName("print")
data class PrintedCard(val print: Print) : Piece {
    override fun seenAlsoAs(other: Piece?): Piece? = if (other == this) this else print.back?.let(::PrintedCard) ?: super.seenAlsoAs(other)

    override fun toString() = print.word
}

/** These as cards, face down where they are null. */
val List<Print?>.faces: List<Piece?> get() = map { it?.let(::PrintedCard) }

/** Every picture on a card, in the order that those of a [deck] are on its sheet, which ends with its back. One of several kinds in a deck has a [back] of its own, which tells anyone which it is. */
enum class Print(val deck: Deck, word: String? = null, val back: Print? = null) {
    WEREWOLF(Deck.VILLAGE),
    VILLAGER(Deck.VILLAGE),
    SEER(Deck.VILLAGE),
    DOCTOR(Deck.VILLAGE),
    HUNTER(Deck.VILLAGE),
    WITCH(Deck.VILLAGE),

    TWO_PAIR(Deck.GOALS, "Two pair"),
    THREE_OF_A_KIND(Deck.GOALS, "Three of a kind"),
    STRAIGHT(Deck.GOALS),
    FLUSH(Deck.GOALS),
    FULL_HOUSE(Deck.GOALS, "Full house"),
    STRAIGHT_OF_4(Deck.GOALS, "Straight of 4"),
    FLUSH_OF_4(Deck.GOALS, "Flush of 4"),
    THREE_PAIR(Deck.GOALS, "Three pair"),
    SUITED_21(Deck.GOALS, "Suited 21"),
    EIGHT_OF_ONE_COLOR(Deck.GOALS, "Eight of one color"),
    FOUR_FACE_CARDS(Deck.GOALS, "Four face cards"),
    SIX_EVENS(Deck.GOALS, "Six evens"),
    KICKER(Deck.GOALS),
    JUMP_AHEAD(Deck.GOALS, "Jump Ahead"),
    ;

    /** As a player says it. */
    val word = word ?: capitalized(name)

    companion object {
        /** Those of each deck that has any. */
        val sheets: Map<Deck, List<Print>> = entries.groupBy { it.deck }

        private const val MOST_ACROSS = 20

        /** How many pictures the sheet of [deck] has across and down, its back the last of them: rows as even as they go, none too long for an image to be read. */
        fun sheet(deck: Deck): Pair<Int, Int> {
            val pictures = sheets.getValue(deck).size + 1
            val rows = (pictures + MOST_ACROSS - 1) / MOST_ACROSS

            return (pictures + rows - 1) / rows to rows
        }
    }
}
