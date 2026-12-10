package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.ColorCard

/** The pictures on cards, as SVGs made of symbols, for whatever draws cards. */
object CardPictures {
    /** Of each rank that has a picture, by its name. */
    val storybook: String by lazy { svg("storybook") }

    /** Of half of each face card, the other half being the same upside down, by the names of its rank and suit, as `KING_HEARTS`; and of a `JESTER` for the jokers. */
    val traditional: String by lazy { svg("traditional") }

    /** Of what is printed on a [ColorCard], by the name of its sign. */
    val signs: String by lazy { svg("signs") }

    val all: String get() = storybook + traditional + signs

    private fun svg(name: String) = checkNotNull(Card::class.java.classLoader?.getResource("cards/$name.svg")) { "The $name pictures are not in the app" }.readText()
}
