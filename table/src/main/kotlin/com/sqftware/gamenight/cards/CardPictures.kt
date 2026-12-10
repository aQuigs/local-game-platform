package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Deed

/** The pictures on cards, as SVGs made of symbols, for whatever draws cards. */
object CardPictures {
    /** Of each rank that has a picture, by its name. */
    val storybook: String by lazy { svg("storybook") }

    /** Of half of each face card, the other half being the same upside down, by the names of its rank and suit, as `KING_HEARTS`; and of a `JESTER` for the jokers. */
    val traditional: String by lazy { svg("traditional") }

    /** Of whole cards, as [symbolsOf] calls them, for each deck but that of playing cards. */
    val decks: Map<Deck, String> by lazy { (Deck.entries - Deck.PLAYING).associateWith { svg(it.name.lowercase()) } }

    /** Of what is on a [Deed], by what its property calls it, and of a `DEED` for its back. */
    val deeds: String by lazy { svg("deeds") }

    val all: String get() = storybook + traditional + decks.values.joinToString("") + deeds

    private fun svg(name: String) = checkNotNull(Card::class.java.classLoader?.getResource("cards/$name.svg")) { "The $name pictures are not in the app" }.readText()
}

/** What [card], or the back of any, is drawn with, each over the one before. Only some decks have the last, which tells a color by its shape. */
fun Deck.symbolsOf(card: ColorCard?): List<String> {
    if (card == null) return listOf("${name}_BACK")

    val number = if (card.sign.counts) "_${card.number}" else ""
    val named = if (card.color != null && card.sign in listOf(CardSign.WILD, CardSign.WILD_DRAW)) "_NAMED" else ""

    return listOfNotNull("${name}_${card.sign}$number$named", card.color?.let { "${name}_$it" })
}
