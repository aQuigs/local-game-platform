package com.sqftware.gamenight.table

/**
 * What a game is listed under among those to pick from, in this order. [COORDINATION] ones take a steady hand or a good aim and [SOCIAL] ones are of
 * secret sides and bluff, whatever they are played with, and [GAMBLING] ones are bet on with chips. Between devices it goes by a [medium] of its own, as
 * when games were listed by their pieces, so that an older app still lists them in groups.
 */
enum class GameCategory(val medium: PieceKind) {
    CARDS(PieceKind.CARD),
    DICE(PieceKind.DIE),
    TILES(PieceKind.DOMINO),
    BOARD(PieceKind.CHECKER),
    MARBLES(PieceKind.MARBLE),
    COORDINATION(PieceKind.BLOCK),
    WORDS(PieceKind.PAPER),
    SOCIAL(PieceKind.PHRASE),
    SHOWS(PieceKind.PANEL),
    GAMBLING(PieceKind.COIN),
}
