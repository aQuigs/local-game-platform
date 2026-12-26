package com.sqftware.gamenight.games.catalog

/** A picture of each game in the [Catalog], for whatever lists them. */
object GamePictures {
    /** Made of a symbol for each game. */
    val svg: String by lazy { checkNotNull(GamePictures::class.java.classLoader?.getResource("games/pictures.svg")) { "The games' pictures are not in the app" }.readText() }

    /** What the symbol of the game called [name] is called. The browser's page works it out too. */
    fun symbolOf(name: String): String = name.filter(Char::isLetterOrDigit)
}
