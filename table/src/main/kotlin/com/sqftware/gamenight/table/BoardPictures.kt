package com.sqftware.gamenight.table

/** The pieces of board games, as an SVG made of symbols, for whatever draws them. */
object BoardPictures {
    /** Each [ChessRole] as `MAN_` and its name, and each [Sign] as `MARK_` and its. */
    val carved: String by lazy { checkNotNull(Piece::class.java.classLoader?.getResource("board/carved.svg")) { "The carved pieces are not in the app" }.readText() }
}
