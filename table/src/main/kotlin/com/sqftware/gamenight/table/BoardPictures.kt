package com.sqftware.gamenight.table

/** The pieces of board games and the dice of odd makes, as SVGs made of symbols, for whatever draws them. */
object BoardPictures {
    /** Each [ChessRole] as `MAN_` and its name, each [Sign] as `MARK_` and its, each [DieShape] as `DIE_` and its, each sign of a [Tag] that is drawn as `TAG_` and itself, a `COIN` and a `SPOON`. */
    val carved: String by lazy { svg("board/carved") }

    /** Each [Person] as `FACE_` and their name. */
    val portraits: String by lazy { svg("board/portraits") }

    /** Each letter and sign of a [Move.Write] as `PEN_` and itself, and each stroke of a [Gallows] as `GALLOWS_` and its number. */
    val pen: String by lazy { svg("board/pen") }

    val all: String get() = carved + portraits + pen
}

internal fun svg(path: String): String = resource("$path.svg").decodeToString()
