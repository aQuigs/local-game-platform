package com.sqftware.gamenight.games.catalog

import com.sqftware.gamenight.cards.CardPictures
import com.sqftware.gamenight.table.BoardPictures
import com.sqftware.gamenight.table.resource

/** A picture of each game in the [Catalog], for whatever lists them. */
object GamePictures {
    /** Made of a symbol for each game. */
    val svg: String by lazy { resource("games/pictures.svg").decodeToString() }

    /** With those of the cards and boards that the games are played with, which is all that a page draws. */
    val withPieces: String get() = CardPictures.all + BoardPictures.all + svg

    /** What the symbol of the game called [name] is called. The browser's page works it out too. */
    fun symbolOf(name: String): String = name.filter(Char::isLetterOrDigit)
}
