package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A card that is all picture. */
@Serializable
@SerialName("print")
data class PrintedCard(val print: Print) : Piece {
    override fun toString() = print.word
}

/** Every picture on a card, in the order that those of a [deck] are on its sheet, which ends with its back. */
enum class Print(val deck: Deck) {
    DUKE(Deck.COURT),
    ASSASSIN(Deck.COURT),
    CAPTAIN(Deck.COURT),
    AMBASSADOR(Deck.COURT),
    CONTESSA(Deck.COURT),
    ;

    /** As a player says it. */
    val word = capitalized(name)

    companion object {
        /** Those of each deck that has any. */
        val sheets: Map<Deck, List<Print>> = entries.groupBy { it.deck }
    }
}
