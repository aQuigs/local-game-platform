package com.sqftware.gamenight.table

/** The pieces of board games, as SVGs made of symbols, for whatever draws them. */
object BoardPictures {
    /** Each [ChessRole] as `MAN_` and its name, and each [Sign] as `MARK_` and its. */
    val carved: String by lazy { svg("board/carved") }

    /** Each [Person] as `FACE_` and their name. */
    val portraits: String by lazy { svg("board/portraits") }

    val all: String get() = carved + portraits
}

internal fun svg(path: String): String = checkNotNull(Piece::class.java.classLoader?.getResource("$path.svg")) { "The pictures of $path are not in the app" }.readText()
