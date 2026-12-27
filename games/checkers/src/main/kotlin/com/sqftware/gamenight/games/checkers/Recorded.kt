package com.sqftware.gamenight.games.checkers

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of Checkers, up to a triple jump that ends in a king, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1, still = 10, "Jump over all of the other player's checkers to win.", listOf(
    moved(0, """{"type":"play","from":{"name":"c3"},"positions":[0],"to":{"name":"b4"}}""", "Ann has the black checkers and goes first. They move one square diagonally forward."),
    moved(1, """{"type":"play","from":{"name":"f6"},"positions":[0],"to":{"name":"g5"}}""", "Bea's red checkers come the other way."),
    moved(0, """{"type":"play","from":{"name":"b4"},"positions":[0],"to":{"name":"a5"}}""", "Ann moves to the edge, where a checker can't be jumped."),
    moved(1, """{"type":"play","from":{"name":"d6"},"positions":[0],"to":{"name":"e5"}}""", "Bea goes for the middle, where a checker has more ways to go."),
    moved(0, """{"type":"play","from":{"name":"b2"},"positions":[0],"to":{"name":"c3"}}""", "Ann fills the gap she left. A checker can't be jumped with another right behind it."),
    moved(1, """{"type":"play","from":{"name":"c7"},"positions":[0],"to":{"name":"d6"}}""", "Bea fills hers. But it's a mistake, since it opens another gap farther back."),
    moved(0, """{"type":"play","from":{"name":"a5"},"positions":[0],"to":{"name":"c7"}}""", "Ann jumps over a red checker to the empty square past it, and takes it."),
    moved(1, """{"type":"play","from":{"name":"d8"},"positions":[0],"to":{"name":"b6"}}""", "Whoever can jump has to. Bea jumps back, and leaves a hole in her last row."),
    moved(0, """{"type":"play","from":{"name":"g3"},"positions":[0],"to":{"name":"f4"}}""", "Ann moves right up to a red checker. She gives hers away, on purpose."),
    moved(1, """{"type":"play","from":{"name":"e5"},"positions":[0],"to":{"name":"g3"}}""", "Bea has to jump it."),
    moved(0, """{"type":"play","from":{"name":"f2"},"positions":[0],"to":{"name":"h4"}}""", "Now Ann can jump that one. She can jump again from there, so she has to go on."),
    moved(0, """{"type":"play","from":{"name":"h4"},"positions":[0],"to":{"name":"f6"}}""", "That's two, and there's a third to jump."),
    moved(0, """{"type":"play","from":{"name":"f6"},"positions":[0],"to":{"name":"d8"}}""", "Three in one turn! And her checker has reached the far side of the board."),
    moved(0, """{"type":"flip","from":{"name":"d8"},"to":{"name":"d8"},"word":"King me"}""", "That makes it a king, which can move and jump backward too."),
    moved(1, """{"type":"play","from":{"name":"f8"},"positions":[0],"to":{"name":"e7"}}""", "Bea gives a checker away too. The king has to jump it."),
    moved(0, """{"type":"play","from":{"name":"d8"},"positions":[0],"to":{"name":"f6"}}""", "The king jumps backward. That's five red checkers taken."),
    moved(1, """{"type":"play","from":{"name":"g7"},"positions":[0],"to":{"name":"e5"}}""", "But there Bea can jump the king. Ann still leads, with nine checkers to seven."),
))
