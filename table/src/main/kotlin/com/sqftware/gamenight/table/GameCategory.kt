package com.sqftware.gamenight.table

/**
 * What a game is listed under among those to pick from, in this order. [SOCIAL] ones are of talk, bluff and guessing, whatever they are
 * played with. Between devices it goes by a [medium] of its own, as when games were listed by their pieces, so that an older app still lists them in groups.
 */
enum class GameCategory(val medium: PieceKind) {
    CARDS(PieceKind.CARD),
    DICE(PieceKind.DIE),
    TILES(PieceKind.DOMINO),
    BOARD(PieceKind.CHECKER),
    WORDS(PieceKind.PAPER),
    SOCIAL(PieceKind.PHRASE),
    SHOWS(PieceKind.PANEL),
}
