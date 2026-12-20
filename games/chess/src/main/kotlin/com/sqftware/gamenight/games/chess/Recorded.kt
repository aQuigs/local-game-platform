package com.sqftware.gamenight.games.chess

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A short game of chess up to its checkmate, for a newcomer to watch: Légal's mate. */
internal val recorded = Recording(seats = 2, seed = 1, still = 11, "Trap the other king to win. White goes first.", listOf(
    moved(0, """{"type":"play","from":{"name":"e2"},"positions":[0],"to":{"name":"e4"}}""", "Ann has the white pieces. A pawn's first move may be two squares."),
    moved(1, """{"type":"play","from":{"name":"e7"},"positions":[0],"to":{"name":"e5"}}""", "Bea's pawn does the same. Now the two are in each other's way."),
    moved(0, """{"type":"play","from":{"name":"g1"},"positions":[0],"to":{"name":"f3"}}""", "A knight goes two squares straight and one to the side. It could take the pawn next."),
    moved(1, """{"type":"play","from":{"name":"d7"},"positions":[0],"to":{"name":"d6"}}""", "So Bea guards it with another pawn, since pawns take diagonally."),
    moved(0, """{"type":"play","from":{"name":"f1"},"positions":[0],"to":{"name":"c4"}}""", "Bishops go diagonally, as far as the way is clear."),
    moved(1, """{"type":"play","from":{"name":"c8"},"positions":[0],"to":{"name":"g4"}}""", "Bea's bishop goes for the knight. If that moves, it could take Ann's queen."),
    moved(0, """{"type":"play","from":{"name":"b1"},"positions":[0],"to":{"name":"c3"}}""", "Ann brings out her other knight. Knights can jump over other pieces."),
    moved(1, """{"type":"play","from":{"name":"g7"},"positions":[0],"to":{"name":"g6"}}""", "Bea moves a pawn one square, and hasn't seen what's coming."),
    moved(0, """{"type":"play","from":{"name":"f3"},"positions":[0],"to":{"name":"e5"}}""", "Ann's knight takes the pawn anyway, which leaves her queen open."),
    moved(1, """{"type":"play","from":{"name":"g4"},"positions":[0],"to":{"name":"d1"}}""", "Bea's bishop takes the queen, the strongest piece there is."),
    moved(0, """{"type":"play","from":{"name":"c4"},"positions":[0],"to":{"name":"f7"}}""", "Ann's bishop takes a pawn. Bea's king is in check: it has to get out of it."),
    moved(1, """{"type":"play","from":{"name":"e8"},"positions":[0],"to":{"name":"e7"}}""", "The king moves away. It can only go one square."),
    moved(0, """{"type":"play","from":{"name":"c3"},"positions":[0],"to":{"name":"d5"}}""", "Checkmate! The knight attacks the king, and it has nowhere to go. Ann wins."),
))
