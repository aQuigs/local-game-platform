package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Deed
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.isWild
import com.sqftware.gamenight.table.svg

/** The pictures on cards, as SVGs made of symbols, for whatever draws cards. */
object CardPictures {
    /** Of each rank that has a picture, by its name. */
    val storybook: String by lazy { svg("cards/storybook") }

    /** Of half of each face card, the other half being the same upside down, by the names of its rank and suit, as `KING_HEARTS`; and of a `JESTER` for the jokers. */
    val traditional: String by lazy { svg("cards/traditional") }

    /** Of whole cards, as [symbolsOf] calls them, for each deck of [ColorCard]s that is not scanned. */
    val decks: Map<Deck, String> by lazy { (Deck.entries.filter { it.back == null } - Deck.PLAYING - Deck.CLUES - Print.sheets.keys).associateWith { svg("cards/${it.name.lowercase()}") } }

    /** Of what is on a [Deed], by what its property calls it, and of a `DEED` for its back. */
    val deeds: String by lazy { svg("cards/deeds") }

    /** Of what is flat ink on the fronts of Hanabi, as `Fireworks` calls it. */
    val hanabi: String by lazy { svg("cards/hanabi") }

    val all: String get() = storybook + traditional + decks.values.joinToString("") + deeds + hanabi
}

/** What [card], or the back of any, is drawn with, each over the one before. Only some decks have the first, which is the color that a sign is on, or the last, which tells a color by its shape. */
fun Deck.symbolsOf(card: ColorCard?): List<String> = listOfNotNull(card?.color?.let { "${name}_${it}_GROUND" }, signOf(card), card?.color?.let { "${name}_$it" })

/** What tells [card] from the others of its color, or the back of any. */
fun Deck.signOf(card: ColorCard?): String {
    if (card == null) return "${name}_BACK"

    val number = if (card.sign.counts) "_${card.number}" else ""
    val named = if (card.color != null && card.isWild) "_NAMED" else ""

    return "${name}_${card.sign}$number$named"
}
